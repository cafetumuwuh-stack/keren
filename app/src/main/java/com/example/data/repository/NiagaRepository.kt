package com.example.data.repository

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.R
import com.example.data.backup.BackupPayload
import com.example.data.excel.ParsedFinancialWorkbook
import com.example.data.excel.ParsedLoyverseReceipt
import com.example.data.finance.FinancialRecapCalculator
import com.example.data.local.LocalAuditLogRow
import com.example.data.local.LocalDailyCashLedgerRow
import com.example.data.local.LocalDailyMenuSaleRow
import com.example.data.local.LocalLoginHistoryRow
import com.example.data.local.LocalMasterMenuRow
import com.example.data.local.LocalMonthlyFinanceRow
import com.example.data.local.LocalOpnameRow
import com.example.data.local.LocalProcurementRow
import com.example.data.local.LocalProductRow
import com.example.data.local.LocalRevenueCenterRow
import com.example.data.local.LocalSaleRow
import com.example.data.local.LocalStaffAccountRow
import com.example.data.local.NiagaLocalDatabase
import com.example.data.local.RememberedAccountRow
import com.example.data.local.toLocalRow
import com.example.data.model.AuditLogEntity
import com.example.data.model.BackupRestoreResult
import com.example.data.model.BusinessUnit
import com.example.data.model.CartLineItem
import com.example.data.model.CashMovementType
import com.example.data.model.DailyCashLedgerEntity
import com.example.data.model.DailyMenuSaleEntity
import com.example.data.model.ExcelImportResult
import com.example.data.model.FinancialExcelImportResult
import com.example.data.model.IngredientEntity
import com.example.data.model.IngredientStockOpnameRecord
import com.example.data.model.LoginHistoryEntity
import com.example.data.model.LoyverseImportResult
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuRecipeLineEntity
import com.example.data.model.MenuSegment
import com.example.data.model.MonthlyFinanceInputEntity
import com.example.data.model.PosCartLine
import com.example.data.model.PosPaymentMethod
import com.example.data.model.PosTransactionEntity
import com.example.data.model.ProcurementOrderEntity
import com.example.data.model.ProcurementStatus
import com.example.data.model.ProductEntity
import com.example.data.model.PurchaseRequisitionEntity
import com.example.data.model.PurchaseRequisitionItem
import com.example.data.model.RememberedAccountInfo
import com.example.data.model.RevenueCenterEntity
import com.example.data.model.RevenueCenterType
import com.example.data.model.RoleCredentialPreset
import com.example.data.model.SaleTransactionEntity
import com.example.data.model.ShiftCashMovementEntity
import com.example.data.model.ShiftSessionEntity
import com.example.data.model.StaffAccountEntity
import com.example.data.model.StockMutationEntity
import com.example.data.model.StockOpnameEntity
import com.example.data.model.StorePosSettingsEntity
import com.example.data.model.UserRole
import com.example.data.network.NetworkMonitor
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import java.security.MessageDigest
import java.util.Calendar
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class NiagaRepository(
    context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    )
) {
    private val appContext = context.applicationContext
    private val localDb = NiagaLocalDatabase.getInstance(appContext)
    private val dao = localDb.niagaLocalDao()
    val networkMonitor = NetworkMonitor(appContext)
    private val auth = Firebase.auth

    init {
        runCatching {
            db.firestoreSettings = firestoreSettings {
                setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                        .build()
                )
            }
        }
    }

    val defaultCredentialPresets: List<RoleCredentialPreset> = listOf(
        RoleCredentialPreset(
            role = UserRole.MANAJEMEN,
            staffId = "MGR01",
            defaultPassword = "Mgt#2026",
            displayName = "Rendra Wijaya (Manajer Tumuwuh)"
        ),
        RoleCredentialPreset(
            role = UserRole.PERGUDANGAN,
            staffId = "GDG01",
            defaultPassword = "Wrh#2026",
            displayName = "Budi Santoso (Kepala Gudang)"
        ),
        RoleCredentialPreset(
            role = UserRole.KARYAWAN,
            staffId = "KRY01",
            defaultPassword = "Pos#2026",
            displayName = "Sinta Maharani (Kasir Bar & GOR)"
        )
    )

    val deviceName: String
        get() = listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "Android Device" }
            .take(80)

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Sesi Google Workspace diperlukan.")

    private fun userRoot(userId: String) = db.collection("users").document(userId)

    private val posDelegate: PosOperationsDelegate by lazy {
        PosOperationsDelegate(
            db = db,
            auth = auth,
            dao = dao,
            networkMonitor = networkMonitor,
            deviceName = deviceName,
            recordAudit = { uid, actor, action, targetType, targetId, summary ->
                recordAuditLog(uid, actor, action, targetType, targetId, summary)
            },
            masterMenuMapFn = ::masterMenuMap,
            dailyMenuSaleMapFn = ::dailyMenuSaleMap,
            dailyCashLedgerMapFn = ::dailyCashLedgerMap
        )
    }

    // --- Reactive Local Memory Flows (Always Available Offline & Instant) ---

    fun observeRememberedAccounts(userId: String): Flow<List<RememberedAccountInfo>> =
        dao.observeRememberedAccounts(userId).map { list -> list.map { it.toDomain() } }

    fun observeProducts(userId: String): Flow<List<ProductEntity>> =
        dao.observeProducts(userId).map { list -> list.map { it.toDomain() } }

    fun observeSales(userId: String): Flow<List<SaleTransactionEntity>> =
        dao.observeSales(userId).map { list -> list.map { it.toDomain() } }

    fun observeProcurements(userId: String): Flow<List<ProcurementOrderEntity>> =
        dao.observeProcurements(userId).map { list -> list.map { it.toDomain() } }

    fun observeStaffAccounts(userId: String): Flow<List<StaffAccountEntity>> =
        dao.observeStaffAccounts(userId).map { list -> list.map { it.toDomain() } }

    fun observeOpnames(userId: String): Flow<List<StockOpnameEntity>> =
        dao.observeOpnames(userId).map { list -> list.map { it.toDomain() } }

    fun observeLoginHistory(userId: String): Flow<List<LoginHistoryEntity>> =
        dao.observeLoginHistory(userId).map { list -> list.map { it.toDomain() } }

    fun observeAuditLogs(userId: String): Flow<List<AuditLogEntity>> =
        dao.observeAuditLogs(userId).map { list -> list.map { it.toDomain() } }

    fun observeRevenueCenters(userId: String): Flow<List<RevenueCenterEntity>> =
        dao.observeRevenueCenters(userId).map { list -> list.map { it.toDomain() } }

    fun observeMasterMenu(userId: String): Flow<List<MasterMenuItemEntity>> =
        dao.observeMasterMenu(userId).map { list -> list.map { it.toDomain() } }

    fun observeDailyMenuSales(userId: String): Flow<List<DailyMenuSaleEntity>> =
        dao.observeDailyMenuSales(userId).map { list -> list.map { it.toDomain() } }

    fun observeDailyCashLedgers(userId: String): Flow<List<DailyCashLedgerEntity>> =
        dao.observeDailyCashLedgers(userId).map { list -> list.map { it.toDomain() } }

    fun observeMonthlyFinanceInputs(userId: String): Flow<List<MonthlyFinanceInputEntity>> =
        dao.observeMonthlyFinanceInputs(userId).map { list -> list.map { it.toDomain() } }

    fun observeIngredients(userId: String): Flow<List<IngredientEntity>> =
        posDelegate.observeIngredients(userId)

    fun observeMenuRecipes(userId: String): Flow<List<MenuRecipeLineEntity>> =
        posDelegate.observeMenuRecipes(userId)

    fun observeShiftSessions(userId: String): Flow<List<ShiftSessionEntity>> =
        posDelegate.observeShiftSessions(userId)

    fun observeShiftCashMovements(userId: String): Flow<List<ShiftCashMovementEntity>> =
        posDelegate.observeShiftCashMovements(userId)

    fun observePosTransactions(userId: String): Flow<List<PosTransactionEntity>> =
        posDelegate.observePosTransactions(userId)

    fun observeStockMutations(userId: String): Flow<List<StockMutationEntity>> =
        posDelegate.observeStockMutations(userId)

    fun observePosSettings(userId: String): Flow<StorePosSettingsEntity> =
        posDelegate.observePosSettings(userId)

    fun observeIngredientOpnames(userId: String): Flow<List<IngredientStockOpnameRecord>> =
        posDelegate.observeIngredientOpnames(userId)

    fun observePurchaseRequisitions(userId: String): Flow<List<PurchaseRequisitionEntity>> =
        posDelegate.observePurchaseRequisitions(userId)

    fun observePendingSyncCount(userId: String): Flow<Int> =
        dao.observePendingSyncCount(userId)

    // --- Real-Time Firestore -> Room Sync Listeners ---

    fun startRealtimeCloudSync(
        userId: String,
        scope: CoroutineScope,
        onSyncError: (String) -> Unit
    ) {
        fun handleListenError(label: String, path: String, err: Throwable) {
            val fsErr = generateSequence(err) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && err is CancellationException) return
            val root = fsErr ?: (err as? Exception)
            if (root != null && auth.currentUser?.uid == userId) {
                handleFirestoreError(root, OperationType.LIST, path)
                onSyncError(root.localizedMessage ?: "Sinkronisasi $label tertunda.")
            }
        }

        scope.launch {
            userRoot(userId).collection("staff_accounts")
                .snapshots()
                .catch { handleListenError("akun staf", "users/$userId/staff_accounts", it) }
                .collect { snap ->
                    val items = snap.toObjects(StaffAccountEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pendingIds = dao.getPendingStaffAccounts(userId).map { it.staffId }.toSet()
                        val toUpsert = items.filter { it.staffId !in pendingIds }.map { it.toLocalRow(userId, pendingSync = false) }
                        if (toUpsert.isNotEmpty()) dao.upsertStaffAccounts(toUpsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("products")
                .snapshots()
                .catch { handleListenError("inventaris", "users/$userId/products", it) }
                .collect { snap ->
                    val items = snap.toObjects(ProductEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pendingIds = dao.getPendingProducts(userId).map { it.id }.toSet()
                        val toUpsert = items.filter { it.id !in pendingIds }.map { it.toLocalRow(userId, pendingSync = false) }
                        if (toUpsert.isNotEmpty()) dao.upsertProducts(toUpsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("sales")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .catch { handleListenError("penjualan", "users/$userId/sales", it) }
                .collect { snap ->
                    val items = snap.toObjects(SaleTransactionEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pendingIds = dao.getPendingSales(userId).map { it.id }.toSet()
                        val toUpsert = items.filter { it.id !in pendingIds }.map { it.toLocalRow(userId, pendingSync = false) }
                        if (toUpsert.isNotEmpty()) dao.upsertSales(toUpsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("procurements")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .catch { handleListenError("pengadaan", "users/$userId/procurements", it) }
                .collect { snap ->
                    val items = snap.toObjects(ProcurementOrderEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pendingIds = dao.getPendingProcurements(userId).map { it.id }.toSet()
                        val toUpsert = items.filter { it.id !in pendingIds }.map { it.toLocalRow(userId, pendingSync = false) }
                        if (toUpsert.isNotEmpty()) dao.upsertProcurements(toUpsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("stock_opnames")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .catch { handleListenError("stock opname", "users/$userId/stock_opnames", it) }
                .collect { snap ->
                    val items = snap.toObjects(StockOpnameEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pendingIds = dao.getPendingOpnames(userId).map { it.id }.toSet()
                        val toUpsert = items.filter { it.id !in pendingIds }.map { it.toLocalRow(userId, pendingSync = false) }
                        if (toUpsert.isNotEmpty()) dao.upsertOpnames(toUpsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("login_history")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(120)
                .snapshots()
                .catch { handleListenError("riwayat login", "users/$userId/login_history", it) }
                .collect { snap ->
                    val items = snap.toObjects(LoginHistoryEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pendingIds = dao.getPendingLoginHistory(userId).map { it.id }.toSet()
                        val toUpsert = items.filter { it.id !in pendingIds }.map { it.toLocalRow(userId, pendingSync = false) }
                        if (toUpsert.isNotEmpty()) dao.upsertLoginHistory(toUpsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("audit_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200)
                .snapshots()
                .catch { handleListenError("audit log", "users/$userId/audit_logs", it) }
                .collect { snap ->
                    val items = snap.toObjects(AuditLogEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pendingIds = dao.getPendingAuditLogs(userId).map { it.id }.toSet()
                        val toUpsert = items.filter { it.id !in pendingIds }.map { it.toLocalRow(userId, pendingSync = false) }
                        if (toUpsert.isNotEmpty()) dao.upsertAuditLogs(toUpsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("revenue_centers")
                .snapshots()
                .catch { handleListenError("pusat pendapatan", "users/$userId/revenue_centers", it) }
                .collect { snap ->
                    val items = snap.toObjects(RevenueCenterEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pendingIds = dao.getPendingRevenueCenters(userId).map { it.id }.toSet()
                        val toUpsert = items.filter { it.id !in pendingIds }.map { it.toLocalRow(userId, pendingSync = false) }
                        if (toUpsert.isNotEmpty()) dao.upsertRevenueCenters(toUpsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("master_menu")
                .snapshots()
                .catch { handleListenError("master menu", "users/$userId/master_menu", it) }
                .collect { snap ->
                    val items = snap.toObjects(MasterMenuItemEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pendingIds = dao.getPendingMasterMenu(userId).map { it.id }.toSet()
                        val toUpsert = items.filter { it.id !in pendingIds }.map { it.toLocalRow(userId, pendingSync = false) }
                        if (toUpsert.isNotEmpty()) dao.upsertMasterMenu(toUpsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("daily_menu_sales")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .snapshots()
                .catch { handleListenError("penjualan menu harian", "users/$userId/daily_menu_sales", it) }
                .collect { snap ->
                    val items = snap.toObjects(DailyMenuSaleEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pendingIds = dao.getPendingDailyMenuSales(userId).map { it.id }.toSet()
                        val toUpsert = items.filter { it.id !in pendingIds }.map { it.toLocalRow(userId, pendingSync = false) }
                        if (toUpsert.isNotEmpty()) dao.upsertDailyMenuSales(toUpsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("daily_cash_ledger")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .snapshots()
                .catch { handleListenError("data cash harian", "users/$userId/daily_cash_ledger", it) }
                .collect { snap ->
                    val items = snap.toObjects(DailyCashLedgerEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pendingIds = dao.getPendingDailyCashLedgers(userId).map { it.id }.toSet()
                        val toUpsert = items.filter { it.id !in pendingIds }.map { it.toLocalRow(userId, pendingSync = false) }
                        if (toUpsert.isNotEmpty()) dao.upsertDailyCashLedgers(toUpsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("monthly_finance_inputs")
                .orderBy("monthKey", Query.Direction.DESCENDING)
                .snapshots()
                .catch { handleListenError("input bulanan", "users/$userId/monthly_finance_inputs", it) }
                .collect { snap ->
                    val items = snap.toObjects(MonthlyFinanceInputEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pendingIds = dao.getPendingMonthlyFinanceInputs(userId).map { it.id }.toSet()
                        val toUpsert = items.filter { it.id !in pendingIds }.map { it.toLocalRow(userId, pendingSync = false) }
                        if (toUpsert.isNotEmpty()) dao.upsertMonthlyFinanceInputs(toUpsert)
                    }
                }
        }

        posDelegate.startRealtimePosListeners(userId, scope, onSyncError)
    }

    suspend fun syncPendingToCloud(userId: String): Int = withContext(Dispatchers.IO) {
        if (!networkMonitor.isCurrentlyOnline()) return@withContext 0
        val uid = auth.currentUser?.uid ?: return@withContext 0
        if (uid != userId) return@withContext 0

        var synced = 0

        dao.getPendingRevenueCenters(uid).forEach { row ->
            runCatching {
                val ts = Timestamp(Date(row.createdAtMillis))
                userRoot(uid).collection("revenue_centers").document(row.id)
                    .set(revenueCenterMap(row.name, row.type, row.locationNote, row.active, ts, ts))
                    .await()
                dao.upsertRevenueCenters(listOf(row.copy(pendingSync = false)))
                synced++
            }
        }

        dao.getPendingStaffAccounts(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("staff_accounts").document(row.staffId)
                    .set(
                        mapOf(
                            "staffId" to row.staffId,
                            "fullName" to row.fullName,
                            "role" to row.role,
                            "passwordHash" to row.passwordHash,
                            "active" to row.active,
                            "createdAt" to createdTs,
                            "updatedAt" to updatedTs
                        )
                    ).await()
                dao.upsertStaffAccounts(listOf(row.copy(pendingSync = false)))
                synced++
            }
        }

        dao.getPendingProducts(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("products").document(row.id)
                    .set(productMap(row.toDomain(), createdTs, updatedTs))
                    .await()
                syncLowStockAlertOnlineOnly(uid, row.toDomain())
                dao.upsertProducts(listOf(row.copy(pendingSync = false)))
                synced++
            }
        }

        dao.getPendingSales(uid).forEach { row ->
            runCatching {
                val ts = Timestamp(Date(row.createdAtMillis))
                userRoot(uid).collection("sales").document(row.id)
                    .set(saleMap(row.toDomain(), ts, ts))
                    .await()
                dao.upsertSales(listOf(row.copy(pendingSync = false)))
                synced++
            }
        }

        dao.getPendingProcurements(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("procurements").document(row.id)
                    .set(procurementMap(row.toDomain(), createdTs, updatedTs))
                    .await()
                dao.upsertProcurements(listOf(row.copy(pendingSync = false)))
                synced++
            }
        }

        dao.getPendingOpnames(uid).forEach { row ->
            runCatching {
                val ts = Timestamp(Date(row.createdAtMillis))
                userRoot(uid).collection("stock_opnames").document(row.id)
                    .set(opnameMap(row.toDomain(), ts, ts))
                    .await()
                dao.upsertOpnames(listOf(row.copy(pendingSync = false)))
                synced++
            }
        }

        dao.getPendingLoginHistory(uid).forEach { row ->
            runCatching {
                val ts = Timestamp(Date(row.createdAtMillis))
                userRoot(uid).collection("login_history").document(row.id)
                    .set(loginHistoryMap(row.staffId, row.fullName, row.role, row.deviceName, row.status, ts, ts))
                    .await()
                dao.upsertLoginHistory(listOf(row.copy(pendingSync = false)))
                synced++
            }
        }

        dao.getPendingAuditLogs(uid).forEach { row ->
            runCatching {
                val ts = Timestamp(Date(row.createdAtMillis))
                userRoot(uid).collection("audit_logs").document(row.id)
                    .set(auditLogMap(row.toDomain(), ts, ts))
                    .await()
                dao.upsertAuditLogs(listOf(row.copy(pendingSync = false)))
                synced++
            }
        }

        dao.getPendingMasterMenu(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("master_menu").document(row.id)
                    .set(masterMenuMap(row.toDomain(), createdTs, updatedTs))
                    .await()
                dao.upsertMasterMenu(listOf(row.copy(pendingSync = false)))
                synced++
            }
        }

        dao.getPendingDailyMenuSales(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("daily_menu_sales").document(row.id)
                    .set(dailyMenuSaleMap(row.toDomain(), createdTs, updatedTs))
                    .await()
                dao.upsertDailyMenuSales(listOf(row.copy(pendingSync = false)))
                synced++
            }
        }

        dao.getPendingDailyCashLedgers(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("daily_cash_ledger").document(row.id)
                    .set(dailyCashLedgerMap(row.toDomain(), createdTs, updatedTs))
                    .await()
                dao.upsertDailyCashLedgers(listOf(row.copy(pendingSync = false)))
                synced++
            }
        }

        dao.getPendingMonthlyFinanceInputs(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("monthly_finance_inputs").document(row.id)
                    .set(monthlyFinanceMap(row.toDomain(), createdTs, updatedTs))
                    .await()
                dao.upsertMonthlyFinanceInputs(listOf(row.copy(pendingSync = false)))
                synced++
            }
        }

        synced += posDelegate.syncPendingPosToCloud(uid)

        synced
    }

    // --- Initial Seeding (Local Room First + Cloud Firestore Sync) ---

    suspend fun ensureSeeded(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val rootPath = "users/$userId/staff_accounts"
        try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi Google Workspace berubah." }

            val localStaffCount = dao.countStaffAccounts(uid)
            val localProdCount = dao.getProductsSnapshot(uid).size
            if (localStaffCount > 0 && localProdCount > 0) {
                ensureFinancialSeeded(uid)
                posDelegate.ensurePosModuleSeeded(uid)
                if (networkMonitor.isCurrentlyOnline()) {
                    syncPendingToCloud(uid)
                }
                return@withContext Result.success(Unit)
            }

            // Check cloud first if online
            if (networkMonitor.isCurrentlyOnline()) {
                val cloudStaff = withTimeoutOrNull(4500L) {
                    userRoot(uid).collection("staff_accounts").limit(1).get().await()
                }
                if (cloudStaff != null && !cloudStaff.isEmpty) {
                    ensureFinancialSeeded(uid)
                    posDelegate.ensurePosModuleSeeded(uid)
                    syncPendingToCloud(uid)
                    return@withContext Result.success(Unit)
                }
            }

            val now = System.currentTimeMillis()
            val staffRows = defaultCredentialPresets.map { preset ->
                LocalStaffAccountRow(
                    compositeId = "${uid}_${preset.staffId}",
                    userId = uid,
                    staffId = preset.staffId,
                    fullName = preset.displayName,
                    role = preset.role.name,
                    passwordHash = hashPassword(preset.staffId, preset.defaultPassword),
                    active = true,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    pendingSync = true
                )
            }

            val productSeeds = listOf(
                ProductEntity("prod_001", "BRG-001", "Kopi Susu Tumuwuh", "Bar & Kopi", "Cup", 28_000L, 11_000L, 45, 10, "BAR-01", "Bar", 0, 0, "UNIT"),
                ProductEntity("prod_002", "BRG-002", "Susu UHT Barista 1L", "Bahan Baku Bar", "Karton", 34_000L, 22_000L, 6, 12, "B-02", "Bar", 1000, 100, "UNIT"),
                ProductEntity("prod_003", "BRG-003", "Biji Kopi House Blend 1kg", "Bahan Baku Bar", "Bag", 245_000L, 165_000L, 14, 5, "A-01", "Bar", 1000, 18, "UNIT"),
                ProductEntity("prod_004", "BRG-004", "Matcha Uji Ceremonial 500g", "Bahan Baku Bar", "Pack", 195_000L, 128_000L, 4, 6, "A-03", "Bar", 500, 15, "UNIT"),
                ProductEntity("prod_005", "BRG-005", "Sirup Karamel Artisan 750ml", "Bahan Baku Bar", "Botol", 92_000L, 58_000L, 12, 5, "B-01", "Bar", 750, 25, "UNIT"),
                ProductEntity("prod_006", "GOR-001", "Sewa Lapangan GOR Badminton", "GOR Olahraga", "Jam", 75_000L, 15_000L, 99, 5, "GOR-A", "GOR", 0, 0, "PER_JAM"),
                ProductEntity("prod_007", "BIL-001", "Meja Billiard VIP (Per Jam)", "Billiard Lounge", "Jam", 55_000L, 12_000L, 99, 5, "BIL-01", "Billiard", 0, 0, "PER_JAM"),
                ProductEntity("prod_008", "BIL-002", "Paket Member Billiard Bulanan", "Billiard Lounge", "Paket", 650_000L, 120_000L, 40, 5, "BIL-VIP", "Billiard", 0, 0, "PAKET_BULANAN"),
                ProductEntity("prod_009", "TNT-001", "Sewa Booth Tenant Luar Harian", "Tenant Outdoor", "Slot", 150_000L, 25_000L, 20, 2, "OUT-01", "Tenant Luar: Teras Depan", 0, 0, "SEWA_TENANT"),
                ProductEntity("prod_010", "BRG-010", "Cup Kertas 12oz + Lid (50 pcs)", "Kemasan Bar", "Slop", 38_000L, 24_000L, 7, 10, "C-01", "Bar", 0, 0, "UNIT")
            )
            val productRows = productSeeds.map {
                it.copy(
                    createdAt = Timestamp(Date(now)),
                    updatedAt = Timestamp(Date(now))
                ).toLocalRow(uid, pendingSync = true)
            }

            val centerSeeds = listOf(
                LocalRevenueCenterRow("rc_bar", uid, "Bar", RevenueCenterType.BAR.name, "Tumuwuh Main Espresso Bar", true, now, pendingSync = true),
                LocalRevenueCenterRow("rc_gor", uid, "GOR", RevenueCenterType.GOR.name, "GOR Badminton Tumuwuh", true, now, pendingSync = true),
                LocalRevenueCenterRow("rc_billiard", uid, "Billiard", RevenueCenterType.BILLIARD.name, "Billiard Lounge Lt. 2", true, now, pendingSync = true),
                LocalRevenueCenterRow("rc_tenant_teras", uid, "Tenant Luar: Teras Depan", RevenueCenterType.TENANT.name, "Area Teras Outdoor", true, now, pendingSync = true),
                LocalRevenueCenterRow("rc_tenant_parkir", uid, "Tenant Luar: Area Parkir", RevenueCenterType.TENANT.name, "Zona Parkir Timur", true, now, pendingSync = true)
            )

            data class SeedSale(val daysAgo: Int, val hour: Int, val id: String, val inv: String, val cust: String, val method: String, val center: String, val shift: Int, val total: Long, val cost: Long, val count: Int, val summary: String)
            val saleSeeds = listOf(
                SeedSale(0, 9, "sale_001", "INV-2612-001", "Meja Bar 2", "QRIS", "Bar", 1, 280_000L, 110_000L, 10, "Kopi Susu Tumuwuh x10"),
                SeedSale(0, 11, "sale_002", "INV-2612-002", "Komunitas PB Jaya", "Cash", "GOR", 1, 225_000L, 45_000L, 3, "Sewa Lapangan GOR Badminton x3"),
                SeedSale(0, 15, "sale_003", "INV-2612-003", "Mas Dimas", "Debit", "Billiard", 2, 650_000L, 120_000L, 1, "Paket Member Billiard Bulanan x1"),
                SeedSale(0, 16, "sale_004", "INV-2612-004", "Stand Dimsum Teras", "QRIS", "Tenant Luar: Teras Depan", 2, 150_000L, 25_000L, 1, "Sewa Booth Tenant Luar Harian x1"),
                SeedSale(0, 20, "sale_005", "INV-2612-005", "Meja Billiard 3", "QRIS", "Billiard", 3, 165_000L, 36_000L, 3, "Meja Billiard VIP (Per Jam) x3"),
                SeedSale(1, 14, "sale_006", "INV-2612-006", "Cafe Pelanggan", "QRIS", "Bar", 2, 560_000L, 220_000L, 20, "Kopi Susu Tumuwuh x20"),
                SeedSale(2, 19, "sale_007", "INV-2612-007", "Regu GOR Malam", "Cash", "GOR", 2, 300_000L, 60_000L, 4, "Sewa Lapangan GOR Badminton x4"),
                SeedSale(32, 11, "sale_008", "INV-2611-011", "Rekap Bar Nov", "QRIS", "Bar", 1, 1_450_000L, 620_000L, 50, "Kopi Susu Tumuwuh x50"),
                SeedSale(35, 17, "sale_009", "INV-2611-012", "Member Billiard Nov", "Debit", "Billiard", 2, 1_300_000L, 240_000L, 2, "Paket Member Billiard Bulanan x2"),
                SeedSale(64, 15, "sale_010", "INV-2610-021", "Event GOR Okt", "Cash", "GOR", 2, 1_650_000L, 330_000L, 22, "Sewa Lapangan GOR Badminton x22")
            )
            val saleRows = saleSeeds.map { s ->
                val cal = Calendar.getInstance().apply {
                    timeInMillis = now
                    add(Calendar.DAY_OF_YEAR, -s.daysAgo)
                    set(Calendar.HOUR_OF_DAY, s.hour)
                    set(Calendar.MINUTE, 15)
                }
                val tsMillis = if (s.daysAgo == 0) now - ((18 - s.hour).coerceAtLeast(1) * 60_000L) else cal.timeInMillis
                LocalSaleRow(
                    id = s.id,
                    userId = uid,
                    invoiceNo = s.inv,
                    cashierId = "KRY01",
                    cashierName = "Sinta Maharani",
                    customerName = s.cust,
                    paymentMethod = s.method,
                    revenueCenter = s.center,
                    shift = s.shift,
                    source = "POS",
                    totalAmount = s.total,
                    totalCost = s.cost,
                    itemCount = s.count,
                    itemsSummary = s.summary,
                    createdAtMillis = tsMillis,
                    updatedAtMillis = tsMillis,
                    pendingSync = true
                )
            }

            data class SeedPo(val id: String, val poNo: String, val sup: String, val prod: ProductEntity, val qty: Int, val status: ProcurementStatus, val approvedBy: String, val resi: String, val notes: String)
            val poSeeds = listOf(
                SeedPo("po_081", "PO-2026-081", "PT Dairy Segar Nusantara", productSeeds[1], 24, ProcurementStatus.MENUNGGU_APPROVAL, "", "", "Stok Susu UHT sisa 6 karton (60 cup), butuh restock."),
                SeedPo("po_082", "PO-2026-082", "Roastery Gayo Mandiri", productSeeds[3], 15, ProcurementStatus.DISETUJUI, "MGR01", "", "Disetujui Manajemen, siap dibelanjakan."),
                SeedPo("po_083", "PO-2026-083", "Sentra Kemasan Cafe", productSeeds[9], 30, ProcurementStatus.BELANJA_PROSES, "MGR01", "", "Pembayaran QRIS supplier selesai, menunggu resi."),
                SeedPo("po_084", "PO-2026-084", "PT Dairy Segar Nusantara", productSeeds[4], 12, ProcurementStatus.DALAM_PENGIRIMAN, "MGR01", "LALAMOVE-88412", "Kurir sedang menuju Tumuwuh Cafe & Bar."),
                SeedPo("po_079", "PO-2026-079", "Roastery Gayo Mandiri", productSeeds[2], 10, ProcurementStatus.DITERIMA, "MGR01", "JNE-CARGO-7721", "Sudah diterima di Rak A-01.")
            )
            val poRows = poSeeds.map { po ->
                LocalProcurementRow(
                    id = po.id,
                    userId = uid,
                    poNumber = po.poNo,
                    supplierName = po.sup,
                    productId = po.prod.id,
                    productName = po.prod.name,
                    sku = po.prod.sku,
                    quantity = po.qty,
                    unitCost = po.prod.costPrice,
                    totalCost = po.prod.costPrice * po.qty,
                    status = po.status.name,
                    requestedBy = "GDG01",
                    approvedBy = po.approvedBy,
                    shippingTracking = po.resi,
                    notes = po.notes,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    pendingSync = true
                )
            }

            dao.upsertStaffAccounts(staffRows)
            dao.upsertProducts(productRows)
            dao.upsertRevenueCenters(centerSeeds)
            dao.upsertSales(saleRows)
            dao.upsertProcurements(poRows)

            ensureFinancialSeeded(uid)
            posDelegate.ensurePosModuleSeeded(uid)

            if (networkMonitor.isCurrentlyOnline()) {
                syncPendingToCloud(uid)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, rootPath)
            Result.failure(e)
        }
    }

    // --- 1. Memory Akun & Authentication ---

    suspend fun authenticateStaff(
        userId: String,
        staffId: String,
        password: String
    ): Result<StaffAccountEntity> = withContext(Dispatchers.IO) {
        val cleanId = staffId.trim().uppercase()
        if (cleanId.isBlank() || password.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("ID dan Password wajib diisi."))
        }
        val path = "users/$userId/staff_accounts/$cleanId"
        try {
            val uid = requireUserId()
            ensureSeeded(uid).getOrThrow()

            // Try fresh cloud account first if online, fallback to Room offline memory
            var account: StaffAccountEntity? = null
            if (networkMonitor.isCurrentlyOnline()) {
                val snap = withTimeoutOrNull(4000L) {
                    userRoot(uid).collection("staff_accounts").document(cleanId).get().await()
                }
                if (snap != null && snap.exists()) {
                    account = snap.toObject(StaffAccountEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    account?.let { dao.upsertStaffAccounts(listOf(it.toLocalRow(uid, pendingSync = false))) }
                }
            }
            if (account == null) {
                account = dao.getStaffAccount(uid, cleanId)?.toDomain()
            }

            if (account == null) {
                recordLoginHistory(uid, cleanId, cleanId, "-", "FAILED")
                return@withContext Result.failure(IllegalArgumentException("ID Pengguna '$cleanId' tidak ditemukan."))
            }
            if (!account.active) {
                recordLoginHistory(uid, account.staffId, account.fullName, account.role, "DISABLED_BLOCKED")
                return@withContext Result.failure(IllegalStateException("Akun '${account.staffId}' sedang dinonaktifkan oleh Manajemen."))
            }

            val inputHash = hashPassword(cleanId, password)
            if (account.passwordHash != inputHash) {
                recordLoginHistory(uid, account.staffId, account.fullName, account.role, "FAILED")
                return@withContext Result.failure(IllegalArgumentException("Password salah untuk ID '$cleanId'."))
            }

            val now = System.currentTimeMillis()
            dao.upsertRememberedAccount(
                RememberedAccountRow(
                    staffId = account.staffId,
                    workspaceUid = uid,
                    fullName = account.fullName,
                    role = account.role,
                    lastLoginMillis = now,
                    deviceName = deviceName,
                    passwordHash = account.passwordHash
                )
            )
            recordLoginHistory(uid, account.staffId, account.fullName, account.role, "SUCCESS")
            recordAuditLog(
                userId = uid,
                actor = account,
                action = "LOGIN",
                targetType = "STAFF_SESSION",
                targetId = account.staffId,
                summary = "${account.fullName} masuk sebagai ${account.roleEnum().label} dari $deviceName"
            )
            Result.success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun quickLoginRemembered(
        userId: String,
        remembered: RememberedAccountInfo
    ): Result<StaffAccountEntity> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            ensureSeeded(uid).getOrThrow()

            var latestAccount: StaffAccountEntity? = null
            if (networkMonitor.isCurrentlyOnline()) {
                val snap = withTimeoutOrNull(4000L) {
                    userRoot(uid).collection("staff_accounts").document(remembered.staffId).get().await()
                }
                if (snap != null && snap.exists()) {
                    latestAccount = snap.toObject(StaffAccountEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    latestAccount?.let { dao.upsertStaffAccounts(listOf(it.toLocalRow(uid, pendingSync = false))) }
                }
            }
            if (latestAccount == null) {
                latestAccount = dao.getStaffAccount(uid, remembered.staffId)?.toDomain()
            }

            if (latestAccount == null) {
                dao.deleteRememberedAccount(remembered.staffId)
                return@withContext Result.failure(IllegalStateException("Akun ${remembered.staffId} tidak lagi tersedia."))
            }
            if (!latestAccount.active) {
                recordLoginHistory(uid, latestAccount.staffId, latestAccount.fullName, latestAccount.role, "DISABLED_BLOCKED")
                return@withContext Result.failure(IllegalStateException("Akun '${latestAccount.staffId}' dinonaktifkan oleh Manajemen."))
            }
            if (latestAccount.passwordHash != remembered.passwordHash) {
                dao.deleteRememberedAccount(remembered.staffId)
                return@withContext Result.failure(IllegalStateException("Password akun telah diubah. Silakan masukkan password baru."))
            }

            val now = System.currentTimeMillis()
            dao.upsertRememberedAccount(
                RememberedAccountRow(
                    staffId = latestAccount.staffId,
                    workspaceUid = uid,
                    fullName = latestAccount.fullName,
                    role = latestAccount.role,
                    lastLoginMillis = now,
                    deviceName = deviceName,
                    passwordHash = latestAccount.passwordHash
                )
            )
            recordLoginHistory(uid, latestAccount.staffId, latestAccount.fullName, latestAccount.role, "QUICK_LOGIN")
            recordAuditLog(
                userId = uid,
                actor = latestAccount,
                action = "QUICK_LOGIN",
                targetType = "STAFF_SESSION",
                targetId = latestAccount.staffId,
                summary = "Login cepat ${latestAccount.staffId} (${latestAccount.roleEnum().label}) di $deviceName"
            )
            Result.success(latestAccount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun forgetRememberedAccount(staffId: String) = withContext(Dispatchers.IO) {
        dao.deleteRememberedAccount(staffId)
    }

    suspend fun recordAutoLogout(userId: String, actor: StaffAccountEntity) = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            if (uid != userId) return@runCatching
            recordLoginHistory(uid, actor.staffId, actor.fullName, actor.role, "AUTO_LOGOUT")
            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "AUTO_LOGOUT",
                targetType = "STAFF_SESSION",
                targetId = actor.staffId,
                summary = "Auto-logout otomatis setelah 15 menit tidak aktif."
            )
        }
    }

    suspend fun saveStaffAccount(
        userId: String,
        actor: StaffAccountEntity,
        staffId: String,
        fullName: String,
        role: UserRole,
        newPassword: String?,
        active: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanId = staffId.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "")
        if (cleanId.length < 3 || cleanId.length > 30) {
            return@withContext Result.failure(IllegalArgumentException("ID harus 3–30 karakter (huruf/angka)."))
        }
        if (fullName.trim().isEmpty() || fullName.trim().length > 100) {
            return@withContext Result.failure(IllegalArgumentException("Nama lengkap wajib diisi."))
        }
        val path = "users/$userId/staff_accounts/$cleanId"
        try {
            val uid = requireUserId()
            val existingLocal = dao.getStaffAccount(uid, cleanId)
            val now = System.currentTimeMillis()
            val passwordHash = if (!newPassword.isNullOrBlank()) {
                require(newPassword.length >= 6) { "Password minimal 6 karakter." }
                hashPassword(cleanId, newPassword)
            } else {
                existingLocal?.passwordHash
                    ?: throw IllegalArgumentException("Password minimal 6 karakter untuk akun baru.")
            }

            val createdMillis = existingLocal?.createdAtMillis ?: now
            val row = LocalStaffAccountRow(
                compositeId = "${uid}_$cleanId",
                userId = uid,
                staffId = cleanId,
                fullName = fullName.trim(),
                role = role.name,
                passwordHash = passwordHash,
                active = active,
                createdAtMillis = createdMillis,
                updatedAtMillis = now,
                pendingSync = true
            )
            dao.upsertStaffAccounts(listOf(row))

            val pushed = pushDocIfOnline {
                val createdTs = Timestamp(Date(createdMillis))
                val updatedTs = Timestamp(Date(now))
                userRoot(uid).collection("staff_accounts").document(cleanId)
                    .set(
                        mapOf(
                            "staffId" to cleanId,
                            "fullName" to row.fullName,
                            "role" to row.role,
                            "passwordHash" to row.passwordHash,
                            "active" to row.active,
                            "createdAt" to createdTs,
                            "updatedAt" to updatedTs
                        )
                    ).await()
            }
            if (pushed) {
                dao.upsertStaffAccounts(listOf(row.copy(pendingSync = false)))
            }

            recordAuditLog(
                userId = uid,
                actor = actor,
                action = if (existingLocal == null) "STAFF_CREATE" else "STAFF_UPDATE",
                targetType = "STAFF_ACCOUNT",
                targetId = cleanId,
                summary = "${if (existingLocal == null) "Buat" else "Ubah"} akun $cleanId (${role.label}, aktif=$active)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- 2. Tumuwuh Revenue Centers ---

    suspend fun addRevenueCenter(
        userId: String,
        actor: StaffAccountEntity,
        name: String,
        locationNote: String
    ): Result<RevenueCenterEntity> = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Nama lokasi tenant wajib diisi."))
        }
        val formattedName = if (cleanName.startsWith("Tenant Luar", ignoreCase = true)) {
            cleanName.take(80)
        } else {
            "Tenant Luar: $cleanName".take(80)
        }
        try {
            val uid = requireUserId()
            val id = "rc_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val now = System.currentTimeMillis()
            val row = LocalRevenueCenterRow(
                id = id,
                userId = uid,
                name = formattedName,
                type = RevenueCenterType.TENANT.name,
                locationNote = locationNote.trim().ifBlank { "Lokasi Tenant Tumuwuh" }.take(160),
                active = true,
                createdAtMillis = now,
                pendingSync = true
            )
            dao.upsertRevenueCenters(listOf(row))
            val pushed = pushDocIfOnline {
                val ts = Timestamp(Date(now))
                userRoot(uid).collection("revenue_centers").document(id)
                    .set(revenueCenterMap(row.name, row.type, row.locationNote, true, ts, ts))
                    .await()
            }
            if (pushed) dao.upsertRevenueCenters(listOf(row.copy(pendingSync = false)))
            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "CENTER_ADD",
                targetType = "REVENUE_CENTER",
                targetId = id,
                summary = "Tambah pusat pendapatan $formattedName"
            )
            Result.success(row.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- 3. Inventory & Stock Opname ---

    suspend fun saveProduct(
        userId: String,
        actor: StaffAccountEntity,
        product: ProductEntity
    ): Result<ProductEntity> = withContext(Dispatchers.IO) {
        val sku = product.sku.trim().uppercase().take(40)
        val name = product.name.trim().take(120)
        if (sku.isBlank() || name.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("SKU dan Nama Barang wajib diisi."))
        }
        try {
            val uid = requireUserId()
            val existing = if (product.id.isNotBlank()) dao.getProductById(uid, product.id) else null
            val docId = existing?.id ?: "prod_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val now = System.currentTimeMillis()
            val createdMillis = existing?.createdAtMillis ?: now

            val clean = product.copy(
                id = docId,
                sku = sku,
                name = name,
                category = product.category.trim().ifBlank { "Umum" }.take(60),
                unit = product.unit.trim().ifBlank { "Pcs" }.take(30),
                sellPrice = product.sellPrice.coerceAtLeast(0L),
                costPrice = product.costPrice.coerceAtLeast(0L),
                stock = product.stock.coerceAtLeast(0),
                minStock = product.minStock.coerceAtLeast(1),
                warehouseRack = product.warehouseRack.trim().ifBlank { "A-01" }.take(40),
                revenueCenter = product.revenueCenter.trim().ifBlank { "Bar" }.take(80),
                unitVolumeMl = product.unitVolumeMl.coerceAtLeast(0),
                cupDoseMl = product.cupDoseMl.coerceAtLeast(0),
                billingMode = product.billingMode.trim().ifBlank { "UNIT" }.take(30),
                createdAt = Timestamp(Date(createdMillis)),
                updatedAt = Timestamp(Date(now))
            )

            val row = clean.toLocalRow(uid, pendingSync = true)
            dao.upsertProducts(listOf(row))

            val pushed = pushDocIfOnline {
                val createdTs = Timestamp(Date(createdMillis))
                val updatedTs = Timestamp(Date(now))
                userRoot(uid).collection("products").document(docId)
                    .set(productMap(clean, createdTs, updatedTs))
                    .await()
                syncLowStockAlertOnlineOnly(uid, clean)
            }
            if (pushed) dao.upsertProducts(listOf(row.copy(pendingSync = false)))

            recordAuditLog(
                userId = uid,
                actor = actor,
                action = if (existing == null) "PRODUCT_CREATE" else "PRODUCT_UPDATE",
                targetType = "PRODUCT",
                targetId = docId,
                summary = "${if (existing == null) "Tambah" else "Ubah"} SKU $sku ($name) • Stok ${clean.stock} • Jual Rp${clean.sellPrice}"
            )
            Result.success(clean)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordStockOpname(
        userId: String,
        actor: StaffAccountEntity,
        product: ProductEntity,
        physicalStock: Int,
        notes: String,
        applyAdjustment: Boolean
    ): Result<StockOpnameEntity> = withContext(Dispatchers.IO) {
        if (physicalStock < 0) {
            return@withContext Result.failure(IllegalArgumentException("Stok fisik tidak boleh negatif."))
        }
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val opId = "op_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val variance = physicalStock - product.stock
            val varianceValue = variance.toLong() * product.costPrice

            val opRow = LocalOpnameRow(
                id = opId,
                userId = uid,
                productId = product.id,
                sku = product.sku,
                productName = product.name,
                unit = product.unit,
                systemStock = product.stock,
                physicalStock = physicalStock,
                variance = variance,
                unitCost = product.costPrice,
                varianceValue = varianceValue,
                adjustmentApplied = applyAdjustment,
                notes = notes.trim().take(500),
                performedBy = "${actor.staffId} (${actor.fullName})".take(40),
                createdAtMillis = now,
                pendingSync = true
            )
            dao.upsertOpnames(listOf(opRow))

            var updatedProdRow: LocalProductRow? = null
            if (applyAdjustment) {
                val existingProd = dao.getProductById(uid, product.id)
                if (existingProd != null) {
                    updatedProdRow = existingProd.copy(
                        stock = physicalStock,
                        updatedAtMillis = now,
                        pendingSync = true
                    )
                    dao.upsertProducts(listOf(updatedProdRow))
                }
            }

            val pushed = pushDocIfOnline {
                val ts = Timestamp(Date(now))
                userRoot(uid).collection("stock_opnames").document(opId)
                    .set(opnameMap(opRow.toDomain(), ts, ts))
                    .await()
                if (updatedProdRow != null) {
                    userRoot(uid).collection("products").document(updatedProdRow.id)
                        .set(productMap(updatedProdRow.toDomain(), Timestamp(Date(updatedProdRow.createdAtMillis)), ts))
                        .await()
                    syncLowStockAlertOnlineOnly(uid, updatedProdRow.toDomain())
                }
            }
            if (pushed) {
                dao.upsertOpnames(listOf(opRow.copy(pendingSync = false)))
                updatedProdRow?.let { dao.upsertProducts(listOf(it.copy(pendingSync = false))) }
            }

            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "OPNAME_RECORD",
                targetType = "PRODUCT",
                targetId = product.id,
                summary = "Stock Opname ${product.sku}: sistem=${product.stock}, fisik=$physicalStock (selisih=${if (variance >= 0) "+$variance" else variance})"
            )
            Result.success(opRow.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- 4. POS Sales (Offline-Capable + Shift + Revenue Center) ---

    suspend fun recordSale(
        userId: String,
        cashier: StaffAccountEntity,
        customerName: String,
        paymentMethod: String,
        revenueCenter: String,
        shift: Int,
        cartItems: List<CartLineItem>
    ): Result<Pair<SaleTransactionEntity, List<ProductEntity>>> = withContext(Dispatchers.IO) {
        if (cartItems.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Keranjang masih kosong."))
        }
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val saleId = "sale_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val invoiceNo = "TMW-${(now / 1000L) % 100000L}"
            val safeCustomer = customerName.trim().ifBlank { "Pelanggan Umum" }.take(100)
            val safeMethod = paymentMethod.trim().ifBlank { "QRIS" }.take(30)
            val safeCenter = revenueCenter.trim().ifBlank { "Bar" }.take(80)
            val safeShift = shift.coerceIn(1, 3)

            val totalAmount = cartItems.sumOf { it.subtotal }
            val totalCost = cartItems.sumOf { it.subtotalCost }
            val itemCount = cartItems.sumOf { it.quantity }.coerceAtLeast(1)
            val summary = cartItems.joinToString(", ") { "${it.product.name} x${it.quantity}" }.take(1000)

            val saleRow = LocalSaleRow(
                id = saleId,
                userId = uid,
                invoiceNo = invoiceNo,
                cashierId = cashier.staffId,
                cashierName = cashier.fullName.take(100),
                customerName = safeCustomer,
                paymentMethod = safeMethod,
                revenueCenter = safeCenter,
                shift = safeShift,
                source = "POS",
                totalAmount = totalAmount,
                totalCost = totalCost,
                itemCount = itemCount,
                itemsSummary = summary,
                createdAtMillis = now,
                updatedAtMillis = now,
                pendingSync = true
            )

            val newlyLowStock = mutableListOf<ProductEntity>()
            val updatedProdRows = mutableListOf<LocalProductRow>()

            cartItems.forEach { line ->
                val localProd = dao.getProductById(uid, line.product.id)
                if (localProd != null) {
                    val nextStock = (localProd.stock - line.quantity).coerceAtLeast(0)
                    val updated = localProd.copy(stock = nextStock, updatedAtMillis = now, pendingSync = true)
                    updatedProdRows.add(updated)
                    val domainProd = updated.toDomain()
                    if (domainProd.isLowStock) {
                        newlyLowStock.add(domainProd)
                    }
                }
            }

            dao.upsertSales(listOf(saleRow))
            if (updatedProdRows.isNotEmpty()) {
                dao.upsertProducts(updatedProdRows)
            }

            val pushed = pushDocIfOnline {
                val ts = Timestamp(Date(now))
                userRoot(uid).collection("sales").document(saleId)
                    .set(saleMap(saleRow.toDomain(), ts, ts))
                    .await()
                updatedProdRows.forEach { prodRow ->
                    userRoot(uid).collection("products").document(prodRow.id)
                        .set(productMap(prodRow.toDomain(), Timestamp(Date(prodRow.createdAtMillis)), ts))
                        .await()
                    syncLowStockAlertOnlineOnly(uid, prodRow.toDomain())
                }
            }
            if (pushed) {
                dao.upsertSales(listOf(saleRow.copy(pendingSync = false)))
                if (updatedProdRows.isNotEmpty()) {
                    dao.upsertProducts(updatedProdRows.map { it.copy(pendingSync = false) })
                }
            }

            recordAuditLog(
                userId = uid,
                actor = cashier,
                action = "SALE_CREATE",
                targetType = "SALE",
                targetId = saleId,
                summary = "$invoiceNo [$safeCenter | Shift $safeShift | $safeMethod] Rp$totalAmount"
            )
            Result.success(saleRow.toDomain() to newlyLowStock)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- 5. Procurement Workflow ---

    suspend fun createProcurementRequest(
        userId: String,
        actor: StaffAccountEntity,
        product: ProductEntity,
        quantity: Int,
        supplierName: String,
        notes: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (quantity <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Jumlah belanja harus lebih dari 0."))
        }
        if (supplierName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Nama supplier wajib diisi."))
        }
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val id = "po_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val poNumber = "PO-${(now / 1000L) % 100000L}"
            val row = LocalProcurementRow(
                id = id,
                userId = uid,
                poNumber = poNumber,
                supplierName = supplierName.trim().take(120),
                productId = product.id,
                productName = product.name.take(120),
                sku = product.sku.take(40),
                quantity = quantity,
                unitCost = product.costPrice.coerceAtLeast(0L),
                totalCost = product.costPrice.coerceAtLeast(0L) * quantity,
                status = ProcurementStatus.MENUNGGU_APPROVAL.name,
                requestedBy = actor.staffId.take(30),
                approvedBy = "",
                shippingTracking = "",
                notes = notes.trim().take(500),
                createdAtMillis = now,
                updatedAtMillis = now,
                pendingSync = true
            )
            dao.upsertProcurements(listOf(row))
            val pushed = pushDocIfOnline {
                val ts = Timestamp(Date(now))
                userRoot(uid).collection("procurements").document(id)
                    .set(procurementMap(row.toDomain(), ts, ts))
                    .await()
            }
            if (pushed) dao.upsertProcurements(listOf(row.copy(pendingSync = false)))

            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "PROCUREMENT_CREATE",
                targetType = "PROCUREMENT",
                targetId = id,
                summary = "Ajukan $poNumber untuk ${product.name} x$quantity ke ${row.supplierName}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProcurementStage(
        userId: String,
        actor: StaffAccountEntity,
        order: ProcurementOrderEntity,
        nextStatus: ProcurementStatus,
        shippingTracking: String = order.shippingTracking
    ): Result<ProductEntity?> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val approvedBy = if (nextStatus == ProcurementStatus.DISETUJUI && order.approvedBy.isBlank()) {
                actor.staffId.take(30)
            } else {
                order.approvedBy.take(30)
            }

            val existingPo = dao.getProcurementsSnapshot(uid).firstOrNull { it.id == order.id }
            val createdMillis = existingPo?.createdAtMillis ?: now
            val updatedPo = LocalProcurementRow(
                id = order.id,
                userId = uid,
                poNumber = order.poNumber,
                supplierName = order.supplierName,
                productId = order.productId,
                productName = order.productName,
                sku = order.sku,
                quantity = order.quantity,
                unitCost = order.unitCost,
                totalCost = order.totalCost,
                status = nextStatus.name,
                requestedBy = order.requestedBy,
                approvedBy = approvedBy,
                shippingTracking = shippingTracking.trim().take(80),
                notes = order.notes.take(500),
                createdAtMillis = createdMillis,
                updatedAtMillis = now,
                pendingSync = true
            )
            dao.upsertProcurements(listOf(updatedPo))

            var restockedRow: LocalProductRow? = null
            if (nextStatus == ProcurementStatus.DITERIMA) {
                val prod = dao.getProductById(uid, order.productId)
                if (prod != null) {
                    restockedRow = prod.copy(
                        stock = prod.stock + order.quantity,
                        updatedAtMillis = now,
                        pendingSync = true
                    )
                    dao.upsertProducts(listOf(restockedRow))
                }
            }

            val pushed = pushDocIfOnline {
                val createdTs = Timestamp(Date(createdMillis))
                val updatedTs = Timestamp(Date(now))
                userRoot(uid).collection("procurements").document(order.id)
                    .set(procurementMap(updatedPo.toDomain(), createdTs, updatedTs))
                    .await()
                if (restockedRow != null) {
                    userRoot(uid).collection("products").document(restockedRow.id)
                        .set(productMap(restockedRow.toDomain(), Timestamp(Date(restockedRow.createdAtMillis)), updatedTs))
                        .await()
                    syncLowStockAlertOnlineOnly(uid, restockedRow.toDomain())
                }
            }
            if (pushed) {
                dao.upsertProcurements(listOf(updatedPo.copy(pendingSync = false)))
                restockedRow?.let { dao.upsertProducts(listOf(it.copy(pendingSync = false))) }
            }

            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "PROCUREMENT_STAGE",
                targetType = "PROCUREMENT",
                targetId = order.id,
                summary = "${order.poNumber} -> ${nextStatus.label} (${order.productName})"
            )
            Result.success(restockedRow?.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- 6. CSV / Loyverse / JSON Backup & Restore ---

    suspend fun importProductsFromCsvRows(
        userId: String,
        actor: StaffAccountEntity,
        rows: List<List<String>>
    ): Result<ExcelImportResult> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val bySku = dao.getProductsSnapshot(uid).associateBy { it.sku.uppercase() }

            var added = 0
            var updated = 0
            var skipped = 0
            val lowStock = mutableListOf<ProductEntity>()

            rows.drop(1).forEach { cols ->
                if (cols.size < 6) {
                    skipped++
                    return@forEach
                }
                val sku = cols[0].trim().uppercase()
                val name = cols[1].trim()
                if (sku.isBlank() || name.isBlank()) {
                    skipped++
                    return@forEach
                }
                val category = cols.getOrNull(2)?.trim().orEmpty().ifBlank { "Umum" }
                val rack = cols.getOrNull(3)?.trim().orEmpty().ifBlank { "A-01" }
                val unit = cols.getOrNull(4)?.trim().orEmpty().ifBlank { "Pcs" }
                val stock = (cols.getOrNull(5)?.trim()?.toIntOrNull() ?: 0).coerceAtLeast(0)
                val minStock = (cols.getOrNull(6)?.trim()?.toIntOrNull() ?: 10).coerceAtLeast(1)
                val costPrice = (cols.getOrNull(7)?.trim()?.replace(".", "")?.replace(",", "")?.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                val sellPrice = (cols.getOrNull(8)?.trim()?.replace(".", "")?.replace(",", "")?.toLongOrNull() ?: costPrice).coerceAtLeast(0L)
                val center = cols.getOrNull(9)?.trim().orEmpty().ifBlank { "Bar" }
                val volMl = (cols.getOrNull(10)?.trim()?.toIntOrNull() ?: 0).coerceAtLeast(0)
                val doseMl = (cols.getOrNull(11)?.trim()?.toIntOrNull() ?: 0).coerceAtLeast(0)

                val existing = bySku[sku]
                val candidate = ProductEntity(
                    id = existing?.id ?: "",
                    sku = sku,
                    name = name,
                    category = category,
                    warehouseRack = rack,
                    unit = unit,
                    stock = stock,
                    minStock = minStock,
                    costPrice = if (costPrice > 0) costPrice else (existing?.costPrice ?: 0L),
                    sellPrice = if (sellPrice > 0) sellPrice else (existing?.sellPrice ?: 0L),
                    revenueCenter = center,
                    unitVolumeMl = if (volMl > 0) volMl else (existing?.unitVolumeMl ?: 0),
                    cupDoseMl = if (doseMl > 0) doseMl else (existing?.cupDoseMl ?: 0)
                )
                val saved = saveProduct(uid, actor, candidate).getOrThrow()
                if (existing != null) updated++ else added++
                if (saved.isLowStock) lowStock.add(saved)
            }

            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "CSV_IMPORT",
                targetType = "PRODUCT",
                targetId = "BATCH",
                summary = "Impor CSV inventaris: $added baru, $updated diperbarui"
            )
            Result.success(ExcelImportResult(added, updated, skipped, lowStock))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importLoyverseSales(
        userId: String,
        actor: StaffAccountEntity,
        receipts: List<ParsedLoyverseReceipt>
    ): Result<LoyverseImportResult> = withContext(Dispatchers.IO) {
        if (receipts.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Tidak ada baris transaksi Loyverse yang valid."))
        }
        try {
            val uid = requireUserId()
            val existingInvoices = dao.getSalesSnapshot(uid).map { it.invoiceNo.uppercase() }.toSet()
            var imported = 0
            var skipped = 0
            var totalRevenue = 0L

            val newRows = mutableListOf<LocalSaleRow>()
            receipts.forEach { rec ->
                if (rec.invoiceNo.uppercase() in existingInvoices) {
                    skipped++
                    return@forEach
                }
                val id = "loy_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                val row = LocalSaleRow(
                    id = id,
                    userId = uid,
                    invoiceNo = rec.invoiceNo,
                    cashierId = actor.staffId,
                    cashierName = "Loyverse Sync (${actor.staffId})",
                    customerName = rec.customerName,
                    paymentMethod = rec.paymentMethod,
                    revenueCenter = rec.revenueCenter,
                    shift = rec.shift,
                    source = "LOYVERSE_CSV",
                    totalAmount = rec.totalAmount,
                    totalCost = rec.totalCost,
                    itemCount = rec.itemCount,
                    itemsSummary = rec.itemsSummary,
                    createdAtMillis = rec.createdAtMillis,
                    updatedAtMillis = rec.createdAtMillis,
                    pendingSync = true
                )
                newRows.add(row)
                imported++
                totalRevenue += rec.totalAmount
            }

            if (newRows.isNotEmpty()) {
                dao.upsertSales(newRows)
                if (networkMonitor.isCurrentlyOnline()) {
                    syncPendingToCloud(uid)
                }
            }

            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "LOYVERSE_IMPORT",
                targetType = "SALE",
                targetId = "LOYVERSE",
                summary = "Impor CSV Loyverse: $imported transaksi (Rp$totalRevenue), $skipped duplikat"
            )
            Result.success(LoyverseImportResult(imported, skipped, totalRevenue))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreFromBackupPayload(
        userId: String,
        actor: StaffAccountEntity,
        payload: BackupPayload
    ): Result<BackupRestoreResult> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()

            val prodRows = payload.products.map {
                it.toDomain().copy(
                    createdAt = Timestamp(Date(now)),
                    updatedAt = Timestamp(Date(now))
                ).toLocalRow(uid, pendingSync = true)
            }
            val saleRows = payload.sales.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val poRows = payload.procurements.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val opRows = payload.opnames.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val centerRows = payload.revenueCenters.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val masterMenuRows = payload.masterMenu.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val menuSaleRows = payload.dailyMenuSales.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val cashLedgerRows = payload.dailyCashLedgers.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val monthlyRows = payload.monthlyFinanceInputs.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val ingredientRows = payload.ingredients.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val recipeRows = payload.menuRecipes.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val shiftRows = payload.shiftSessions.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val movementRows = payload.shiftCashMovements.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val posTxRows = payload.posTransactions.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val mutationRows = payload.stockMutations.map { it.toDomain().toLocalRow(uid, pendingSync = true) }
            val posSettingsRow = payload.posSettings?.toDomain()?.toLocalRow(uid, pendingSync = true)

            if (prodRows.isNotEmpty()) dao.upsertProducts(prodRows)
            if (saleRows.isNotEmpty()) dao.upsertSales(saleRows)
            if (poRows.isNotEmpty()) dao.upsertProcurements(poRows)
            if (opRows.isNotEmpty()) dao.upsertOpnames(opRows)
            if (centerRows.isNotEmpty()) dao.upsertRevenueCenters(centerRows)
            if (masterMenuRows.isNotEmpty()) dao.upsertMasterMenu(masterMenuRows)
            if (menuSaleRows.isNotEmpty()) dao.upsertDailyMenuSales(menuSaleRows)
            if (cashLedgerRows.isNotEmpty()) dao.upsertDailyCashLedgers(cashLedgerRows)
            if (monthlyRows.isNotEmpty()) dao.upsertMonthlyFinanceInputs(monthlyRows)
            if (ingredientRows.isNotEmpty()) dao.upsertIngredients(ingredientRows)
            if (recipeRows.isNotEmpty()) dao.upsertMenuRecipes(recipeRows)
            if (shiftRows.isNotEmpty()) dao.upsertShiftSessions(shiftRows)
            if (movementRows.isNotEmpty()) dao.upsertShiftCashMovements(movementRows)
            if (posTxRows.isNotEmpty()) dao.upsertPosTransactions(posTxRows)
            if (mutationRows.isNotEmpty()) dao.upsertStockMutations(mutationRows)
            if (posSettingsRow != null) dao.upsertPosSettings(posSettingsRow)

            if (networkMonitor.isCurrentlyOnline()) {
                syncPendingToCloud(uid)
            }

            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "BACKUP_RESTORE",
                targetType = "SYSTEM",
                targetId = "BACKUP_V${payload.version}",
                summary = "Restore JSON: ${prodRows.size} produk, ${saleRows.size} POS, ${menuSaleRows.size} penjualan menu, ${cashLedgerRows.size} ledger"
            )

            Result.success(
                BackupRestoreResult(
                    productsCount = prodRows.size,
                    salesCount = saleRows.size,
                    procurementsCount = poRows.size,
                    opnamesCount = opRows.size,
                    centersCount = centerRows.size
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- 7. Rekapitulasi Keuangan & Penjualan Harian Per Menu ---

    private suspend fun ensureFinancialSeeded(uid: String) {
        if (dao.getMasterMenuSnapshot(uid).isNotEmpty()) return
        if (networkMonitor.isCurrentlyOnline()) {
            val cloudMenu = withTimeoutOrNull(4000L) {
                userRoot(uid).collection("master_menu").limit(1).get().await()
            }
            if (cloudMenu != null && !cloudMenu.isEmpty) return
        }

        val now = System.currentTimeMillis()
        val masterRows = FinancialRecapCalculator.defaultTumuwuhMasterMenu.map {
            it.copy(createdAt = Timestamp(Date(now)), updatedAt = Timestamp(Date(now)))
                .toLocalRow(uid, pendingSync = true)
        }

        val priceLookup = FinancialRecapCalculator.defaultTumuwuhMasterMenu.associateBy { it.name }
        val seededSales = mutableListOf<DailyMenuSaleEntity>()

        fun addMenuLine(dateKey: String, menuName: String, cashQty: Int, qrisQty: Int) {
            val master = priceLookup[menuName] ?: return
            val id = "dms_${dateKey}_${master.id.removePrefix("menu_")}"
            seededSales += DailyMenuSaleEntity(
                id = id,
                dateKey = dateKey,
                monthKey = dateKey.take(7),
                menuName = master.name,
                segment = master.segment,
                unitPrice = master.price,
                cashQty = cashQty,
                qrisQty = qrisQty,
                cashierId = "KRY01",
                cashierName = "Sinta Maharani",
                createdAt = Timestamp(Date(now)),
                updatedAt = Timestamp(Date(now))
            )
        }

        // Data November 2026 (10 hari representatif lengkap s.d. akhir bulan)
        val novDays = listOf(
            "2026-11-02", "2026-11-05", "2026-11-08", "2026-11-11", "2026-11-14",
            "2026-11-17", "2026-11-20", "2026-11-23", "2026-11-27", "2026-11-30"
        )
        novDays.forEachIndexed { idx, dKey ->
            addMenuLine(dKey, "Tumuwuh Signature", 6 + (idx % 3), 12 + (idx % 4))
            addMenuLine(dKey, "Kopi Gula Aren", 8 + (idx % 4), 14 + (idx % 5))
            addMenuLine(dKey, "Matcha Latte", 3 + (idx % 2), 6 + (idx % 3))
            addMenuLine(dKey, "ButterBeer", 2 + (idx % 2), 5 + (idx % 2))
            addMenuLine(dKey, "Americano", 4 + (idx % 2), 7 + (idx % 3))
            addMenuLine(dKey, "Creamy Matcha", 2 + (idx % 2), 4 + (idx % 3))
            addMenuLine(dKey, "Latte", 3, 5 + (idx % 2))
            addMenuLine(dKey, "Billiard Malam", 4 + (idx % 2), 7 + (idx % 3))
            addMenuLine(dKey, "Billiard Malam 1 Set Jam", 2 + (idx % 2), 4 + (idx % 2))
            addMenuLine(dKey, "Billiard Siang", 3 + (idx % 2), 5 + (idx % 2))
        }

        // Data Desember 2026 (periode berjalan 1–9 Des 2026)
        val decDays = listOf(
            "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05",
            "2026-12-06", "2026-12-07", "2026-12-08", "2026-12-09"
        )
        decDays.forEachIndexed { idx, dKey ->
            addMenuLine(dKey, "Tumuwuh Signature", 7 + (idx % 3), 15 + (idx % 4))
            addMenuLine(dKey, "Kopi Gula Aren", 9 + (idx % 4), 16 + (idx % 5))
            addMenuLine(dKey, "Matcha Berry", 3 + (idx % 2), 7 + (idx % 3))
            addMenuLine(dKey, "Penny Lane", 2 + (idx % 2), 5 + (idx % 2))
            addMenuLine(dKey, "Butterscoth", 3 + (idx % 2), 6 + (idx % 3))
            addMenuLine(dKey, "Americano", 4 + (idx % 2), 8 + (idx % 2))
            addMenuLine(dKey, "Add Shot", 5, 6)
            addMenuLine(dKey, "Billiard Malam", 5 + (idx % 2), 8 + (idx % 3))
            addMenuLine(dKey, "Billiard Malam 1 Set Jam", 3, 5 + (idx % 2))
            addMenuLine(dKey, "Billiard Siang Setjam", 4, 4)
        }

        val salesByDate = seededSales.groupBy { it.dateKey }
        val ledgerRows = salesByDate.entries.sortedBy { it.key }.mapIndexed { idx, (dKey, lines) ->
            val minCash = lines.filter { it.segmentEnum() == MenuSegment.MINUMAN }.sumOf { it.cashTotal }
            val minBank = lines.filter { it.segmentEnum() == MenuSegment.MINUMAN }.sumOf { it.qrisTotal }
            val bilCash = lines.filter { it.segmentEnum() == MenuSegment.BILLIARD }.sumOf { it.cashTotal }
            val bilBank = lines.filter { it.segmentEnum() == MenuSegment.BILLIARD }.sumOf { it.qrisTotal }
            val onlineAmt = if (dKey.startsWith("2026-12")) 240_000L + (idx % 3) * 35_000L else 195_000L + (idx % 3) * 30_000L
            val feeAmt = ((onlineAmt * 18L) / 100L) + (((minBank + bilBank) * 7L) / 1000L)
            val bahanAmt = if (idx % 2 == 0) 420_000L else 285_000L
            val lainAmt = if (idx % 3 == 0) 75_000L else 35_000L

            DailyCashLedgerEntity(
                id = dKey,
                dateKey = dKey,
                monthKey = dKey.take(7),
                onlineAmount = onlineAmt,
                minumanCash = minCash,
                minumanBank = minBank,
                billiardCash = bilCash,
                billiardBank = bilBank,
                expenseFee = feeAmt,
                expenseBahan = bahanAmt,
                expenseLainnya = lainAmt,
                notes = "Sinkron otomatis POS & Data Kas (${dKey})",
                recordedBy = "MGR01",
                createdAt = Timestamp(Date(now)),
                updatedAt = Timestamp(Date(now))
            ).toLocalRow(uid, pendingSync = true)
        }

        val monthlySeeds = listOf(
            MonthlyFinanceInputEntity(
                id = "2026-11",
                monthKey = "2026-11",
                gajiInsentif = 5_200_000L,
                sewa = 3_000_000L,
                listrikAirInternet = 1_250_000L,
                pemasaranPromosi = 550_000L,
                perawatanPerlengkapan = 420_000L,
                biayaOperasionalLain = 280_000L,
                penyesuaianBilliardManual = 250_000L,
                penyusutanAset = 350_000L,
                pajakPersen = 0.5,
                perubahanModalKerja = 150_000L,
                capex = 400_000L,
                bagiHasilPersen = 20.0,
                updatedBy = "MGR01",
                createdAt = Timestamp(Date(now)),
                updatedAt = Timestamp(Date(now))
            ),
            MonthlyFinanceInputEntity(
                id = "2026-12",
                monthKey = "2026-12",
                gajiInsentif = 5_400_000L,
                sewa = 3_000_000L,
                listrikAirInternet = 1_180_000L,
                pemasaranPromosi = 650_000L,
                perawatanPerlengkapan = 380_000L,
                biayaOperasionalLain = 240_000L,
                penyesuaianBilliardManual = 180_000L,
                penyusutanAset = 350_000L,
                pajakPersen = 0.5,
                perubahanModalKerja = 100_000L,
                capex = 600_000L,
                bagiHasilPersen = 20.0,
                updatedBy = "MGR01",
                createdAt = Timestamp(Date(now)),
                updatedAt = Timestamp(Date(now))
            )
        ).map { it.toLocalRow(uid, pendingSync = true) }

        dao.upsertMasterMenu(masterRows)
        dao.upsertDailyMenuSales(seededSales.map { it.toLocalRow(uid, pendingSync = true) })
        dao.upsertDailyCashLedgers(ledgerRows)
        dao.upsertMonthlyFinanceInputs(monthlySeeds)
    }

    suspend fun saveMasterMenuItem(
        userId: String,
        actor: StaffAccountEntity,
        item: MasterMenuItemEntity
    ): Result<MasterMenuItemEntity> = withContext(Dispatchers.IO) {
        val cleanName = item.name.trim().take(100)
        if (cleanName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Nama menu wajib diisi."))
        }
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val id = item.id.ifBlank {
                "menu_${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(40)}"
            }
            val existing = dao.getMasterMenuSnapshot(uid).firstOrNull { it.id == id }
            val createdMillis = existing?.createdAtMillis ?: now
            val clean = item.copy(
                id = id,
                name = cleanName,
                price = item.price.coerceAtLeast(0L),
                createdAt = Timestamp(Date(createdMillis)),
                updatedAt = Timestamp(Date(now))
            )
            val row = clean.toLocalRow(uid, pendingSync = true)
            dao.upsertMasterMenu(listOf(row))
            val pushed = pushDocIfOnline {
                userRoot(uid).collection("master_menu").document(id)
                    .set(masterMenuMap(clean, Timestamp(Date(createdMillis)), Timestamp(Date(now))))
                    .await()
            }
            if (pushed) dao.upsertMasterMenu(listOf(row.copy(pendingSync = false)))
            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "MENU_PRICE_UPDATE",
                targetType = "MASTER_MENU",
                targetId = id,
                summary = "Master Menu $cleanName (${clean.segmentEnum().label}): harga Rp${clean.price}"
            )
            Result.success(clean)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordDailyMenuSale(
        userId: String,
        actor: StaffAccountEntity,
        dateKey: String,
        menu: MasterMenuItemEntity,
        cashQty: Int,
        qrisQty: Int
    ): Result<DailyMenuSaleEntity> = withContext(Dispatchers.IO) {
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dateKey)) {
            return@withContext Result.failure(IllegalArgumentException("Format tanggal harus yyyy-MM-dd."))
        }
        if (cashQty < 0 || qrisQty < 0 || (cashQty + qrisQty) <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Jumlah order Cash atau QRIS minimal 1."))
        }
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val saleId = "dms_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val clean = DailyMenuSaleEntity(
                id = saleId,
                dateKey = dateKey,
                monthKey = dateKey.take(7),
                menuName = menu.name,
                segment = menu.segment,
                unitPrice = menu.price,
                cashQty = cashQty,
                qrisQty = qrisQty,
                cashierId = actor.staffId,
                cashierName = actor.fullName.take(100),
                createdAt = Timestamp(Date(now)),
                updatedAt = Timestamp(Date(now))
            )
            val saleRow = clean.toLocalRow(uid, pendingSync = true)
            dao.upsertDailyMenuSales(listOf(saleRow))

            val ledgerRow = recomputeLedgerFromMenuSales(uid, dateKey, actor.staffId, now)

            val pushed = pushDocIfOnline {
                val ts = Timestamp(Date(now))
                userRoot(uid).collection("daily_menu_sales").document(saleId)
                    .set(dailyMenuSaleMap(clean, ts, ts))
                    .await()
                userRoot(uid).collection("daily_cash_ledger").document(dateKey)
                    .set(dailyCashLedgerMap(ledgerRow.toDomain(), Timestamp(Date(ledgerRow.createdAtMillis)), ts))
                    .await()
            }
            if (pushed) {
                dao.upsertDailyMenuSales(listOf(saleRow.copy(pendingSync = false)))
                dao.upsertDailyCashLedgers(listOf(ledgerRow.copy(pendingSync = false)))
            }

            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "DAILY_MENU_SALE",
                targetType = "DAILY_MENU_SALE",
                targetId = saleId,
                summary = "[$dateKey] ${menu.name}: Cash x$cashQty, QRIS x$qrisQty (Omset Rp${clean.dailyTurnover})"
            )
            Result.success(clean)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordDailyCashLedgerEntry(
        userId: String,
        actor: StaffAccountEntity,
        dateKey: String,
        onlineAmount: Long,
        expenseFee: Long,
        expenseBahan: Long,
        expenseLainnya: Long,
        notes: String
    ): Result<DailyCashLedgerEntity> = withContext(Dispatchers.IO) {
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dateKey)) {
            return@withContext Result.failure(IllegalArgumentException("Format tanggal harus yyyy-MM-dd."))
        }
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val existing = dao.getDailyCashByDate(uid, dateKey)
            val daySales = dao.getDailyMenuSalesByDate(uid, dateKey).map { it.toDomain() }
            val minCash = if (daySales.isNotEmpty()) daySales.filter { it.segmentEnum() == MenuSegment.MINUMAN }.sumOf { it.cashTotal } else (existing?.minumanCash ?: 0L)
            val minBank = if (daySales.isNotEmpty()) daySales.filter { it.segmentEnum() == MenuSegment.MINUMAN }.sumOf { it.qrisTotal } else (existing?.minumanBank ?: 0L)
            val bilCash = if (daySales.isNotEmpty()) daySales.filter { it.segmentEnum() == MenuSegment.BILLIARD }.sumOf { it.cashTotal } else (existing?.billiardCash ?: 0L)
            val bilBank = if (daySales.isNotEmpty()) daySales.filter { it.segmentEnum() == MenuSegment.BILLIARD }.sumOf { it.qrisTotal } else (existing?.billiardBank ?: 0L)

            val createdMillis = existing?.createdAtMillis ?: now
            val updated = LocalDailyCashLedgerRow(
                id = dateKey,
                userId = uid,
                dateKey = dateKey,
                monthKey = dateKey.take(7),
                onlineAmount = onlineAmount.coerceAtLeast(0L),
                minumanCash = minCash,
                minumanBank = minBank,
                billiardCash = bilCash,
                billiardBank = bilBank,
                expenseFee = expenseFee.coerceAtLeast(0L),
                expenseBahan = expenseBahan.coerceAtLeast(0L),
                expenseLainnya = expenseLainnya.coerceAtLeast(0L),
                notes = notes.trim().take(300),
                recordedBy = actor.staffId.take(40),
                createdAtMillis = createdMillis,
                updatedAtMillis = now,
                pendingSync = true
            )
            dao.upsertDailyCashLedgers(listOf(updated))
            val pushed = pushDocIfOnline {
                userRoot(uid).collection("daily_cash_ledger").document(dateKey)
                    .set(dailyCashLedgerMap(updated.toDomain(), Timestamp(Date(createdMillis)), Timestamp(Date(now))))
                    .await()
            }
            if (pushed) dao.upsertDailyCashLedgers(listOf(updated.copy(pendingSync = false)))

            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "CASH_LEDGER_UPDATE",
                targetType = "DAILY_CASH_LEDGER",
                targetId = dateKey,
                summary = "Kas [$dateKey] Online Rp${updated.onlineAmount} • Biaya Rp${updated.expenseFee + updated.expenseBahan + updated.expenseLainnya}"
            )
            Result.success(updated.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveMonthlyFinanceInput(
        userId: String,
        actor: StaffAccountEntity,
        input: MonthlyFinanceInputEntity
    ): Result<MonthlyFinanceInputEntity> = withContext(Dispatchers.IO) {
        if (!Regex("^\\d{4}-\\d{2}$").matches(input.monthKey)) {
            return@withContext Result.failure(IllegalArgumentException("Format bulan harus yyyy-MM."))
        }
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val existing = dao.getMonthlyFinanceByMonth(uid, input.monthKey)
            val createdMillis = existing?.createdAtMillis ?: now
            val clean = input.copy(
                id = input.monthKey,
                gajiInsentif = input.gajiInsentif.coerceAtLeast(0L),
                sewa = input.sewa.coerceAtLeast(0L),
                listrikAirInternet = input.listrikAirInternet.coerceAtLeast(0L),
                pemasaranPromosi = input.pemasaranPromosi.coerceAtLeast(0L),
                perawatanPerlengkapan = input.perawatanPerlengkapan.coerceAtLeast(0L),
                biayaOperasionalLain = input.biayaOperasionalLain.coerceAtLeast(0L),
                penyusutanAset = input.penyusutanAset.coerceAtLeast(0L),
                pajakPersen = input.pajakPersen.coerceIn(0.0, 100.0),
                capex = input.capex.coerceAtLeast(0L),
                bagiHasilPersen = input.bagiHasilPersen.coerceIn(0.0, 100.0),
                updatedBy = actor.staffId.take(40),
                createdAt = Timestamp(Date(createdMillis)),
                updatedAt = Timestamp(Date(now))
            )
            val row = clean.toLocalRow(uid, pendingSync = true)
            dao.upsertMonthlyFinanceInputs(listOf(row))
            val pushed = pushDocIfOnline {
                userRoot(uid).collection("monthly_finance_inputs").document(clean.monthKey)
                    .set(monthlyFinanceMap(clean, Timestamp(Date(createdMillis)), Timestamp(Date(now))))
                    .await()
            }
            if (pushed) dao.upsertMonthlyFinanceInputs(listOf(row.copy(pendingSync = false)))

            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "MONTHLY_FINANCE_SAVE",
                targetType = "MONTHLY_FINANCE_INPUT",
                targetId = clean.monthKey,
                summary = "Simpan Parameter Bulanan ${clean.monthKey}: Opex Rp${clean.totalBiayaOperasional}, Pajak ${clean.pajakPersen}%"
            )
            Result.success(clean)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importFinancialWorkbook(
        userId: String,
        actor: StaffAccountEntity,
        parsed: ParsedFinancialWorkbook
    ): Result<FinancialExcelImportResult> = withContext(Dispatchers.IO) {
        if (parsed.menuSales.isEmpty() && parsed.dailyCashLedgers.isEmpty() && parsed.monthlyInputs.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("File .xlsx tidak memiliki data REKAPITULASI/DATA CASH/PENJUALAN HARIAN yang valid."))
        }
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val menuRows = parsed.menuSales.map { it.toLocalRow(uid, pendingSync = true) }
            val ledgerRows = parsed.dailyCashLedgers.map {
                val existing = dao.getDailyCashByDate(uid, it.dateKey)
                it.copy(
                    recordedBy = actor.staffId.take(40),
                    createdAt = Timestamp(Date(existing?.createdAtMillis ?: now)),
                    updatedAt = Timestamp(Date(now))
                ).toLocalRow(uid, pendingSync = true)
            }
            val monthlyRows = parsed.monthlyInputs.map {
                val existing = dao.getMonthlyFinanceByMonth(uid, it.monthKey)
                it.copy(
                    updatedBy = actor.staffId.take(40),
                    createdAt = Timestamp(Date(existing?.createdAtMillis ?: now)),
                    updatedAt = Timestamp(Date(now))
                ).toLocalRow(uid, pendingSync = true)
            }

            if (menuRows.isNotEmpty()) dao.upsertDailyMenuSales(menuRows)
            if (ledgerRows.isNotEmpty()) dao.upsertDailyCashLedgers(ledgerRows)
            if (monthlyRows.isNotEmpty()) dao.upsertMonthlyFinanceInputs(monthlyRows)

            // Ensure ledger totals for dates present only in menuSales also get computed
            val importedLedgerDates = ledgerRows.map { it.dateKey }.toSet()
            menuRows.map { it.dateKey }.distinct().filter { it !in importedLedgerDates }.forEach { dKey ->
                recomputeLedgerFromMenuSales(uid, dKey, actor.staffId, now)
            }

            if (networkMonitor.isCurrentlyOnline()) {
                syncPendingToCloud(uid)
            }

            val monthsTouched = (parsed.menuSales.map { it.monthKey } + parsed.dailyCashLedgers.map { it.monthKey } + parsed.monthlyInputs.map { it.monthKey }).toSet()
            recordAuditLog(
                userId = uid,
                actor = actor,
                action = "FINANCE_XLSX_IMPORT",
                targetType = "FINANCIAL_WORKBOOK",
                targetId = monthsTouched.joinToString(",").take(120).ifBlank { "XLSX" },
                summary = "Impor Excel Keuangan: ${menuRows.size} baris menu, ${ledgerRows.size} hari kas, ${monthlyRows.size} parameter bulanan"
            )
            Result.success(
                FinancialExcelImportResult(
                    menuEntriesImported = menuRows.size,
                    dailyCashImported = ledgerRows.size,
                    monthlyInputsImported = monthlyRows.size,
                    monthsTouched = monthsTouched
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun recomputeLedgerFromMenuSales(
        uid: String,
        dateKey: String,
        actorStaffId: String,
        now: Long
    ): LocalDailyCashLedgerRow {
        val existing = dao.getDailyCashByDate(uid, dateKey)
        val daySales = dao.getDailyMenuSalesByDate(uid, dateKey).map { it.toDomain() }
        val minCash = daySales.filter { it.segmentEnum() == MenuSegment.MINUMAN }.sumOf { it.cashTotal }
        val minBank = daySales.filter { it.segmentEnum() == MenuSegment.MINUMAN }.sumOf { it.qrisTotal }
        val bilCash = daySales.filter { it.segmentEnum() == MenuSegment.BILLIARD }.sumOf { it.cashTotal }
        val bilBank = daySales.filter { it.segmentEnum() == MenuSegment.BILLIARD }.sumOf { it.qrisTotal }

        val updated = LocalDailyCashLedgerRow(
            id = dateKey,
            userId = uid,
            dateKey = dateKey,
            monthKey = dateKey.take(7),
            onlineAmount = existing?.onlineAmount ?: 0L,
            minumanCash = minCash,
            minumanBank = minBank,
            billiardCash = bilCash,
            billiardBank = bilBank,
            expenseFee = existing?.expenseFee ?: 0L,
            expenseBahan = existing?.expenseBahan ?: 0L,
            expenseLainnya = existing?.expenseLainnya ?: 0L,
            notes = existing?.notes ?: "Otomatis dari Penjualan Harian",
            recordedBy = existing?.recordedBy?.ifBlank { actorStaffId } ?: actorStaffId.take(40),
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
            pendingSync = true
        )
        dao.upsertDailyCashLedgers(listOf(updated))
        return updated
    }

    // --- 8. POS Terintegrasi, Shift, Bon, Kas, Resep BOM & Bahan Baku ---

    fun verifyManagementPin(pin: String, settings: StorePosSettingsEntity): Boolean =
        posDelegate.hashPin(pin) == settings.managementPinHash

    suspend fun openShift(
        userId: String,
        actor: StaffAccountEntity,
        shiftNumber: Int,
        openingCash: Long
    ): Result<ShiftSessionEntity> = posDelegate.openShift(userId, actor, shiftNumber, openingCash)

    suspend fun closeShift(
        userId: String,
        actor: StaffAccountEntity,
        shiftId: String,
        closingPhysicalCash: Long,
        notes: String
    ): Result<ShiftSessionEntity> = posDelegate.closeShift(userId, actor, shiftId, closingPhysicalCash, notes)

    suspend fun checkoutPosTransaction(
        userId: String,
        actor: StaffAccountEntity,
        cartLines: List<PosCartLine>,
        customerName: String,
        discountLabel: String,
        discountAmount: Long,
        discountRequiresPin: Boolean,
        managementPinInput: String,
        paymentMethod: PosPaymentMethod,
        cashTendered: Long,
        splitCashAmount: Long,
        onlinePlatform: String,
        onlineCommissionPct: Double
    ): Result<PosTransactionEntity> = posDelegate.checkoutPosTransaction(
        userId, actor, cartLines, customerName, discountLabel, discountAmount,
        discountRequiresPin, managementPinInput, paymentMethod, cashTendered,
        splitCashAmount, onlinePlatform, onlineCommissionPct
    )

    suspend fun settleBonPayment(
        userId: String,
        actor: StaffAccountEntity,
        txId: String,
        method: PosPaymentMethod,
        payAmount: Long,
        cashTendered: Long
    ): Result<PosTransactionEntity> = posDelegate.settleBonPayment(userId, actor, txId, method, payAmount, cashTendered)

    suspend fun recordShiftCashMovement(
        userId: String,
        actor: StaffAccountEntity,
        type: CashMovementType,
        category: String,
        amount: Long,
        notes: String
    ): Result<ShiftCashMovementEntity> = posDelegate.recordShiftCashMovement(userId, actor, type, category, amount, notes)

    suspend fun voidPosTransaction(
        userId: String,
        actor: StaffAccountEntity,
        txId: String,
        pin: String,
        reason: String
    ): Result<PosTransactionEntity> = posDelegate.voidPosTransaction(userId, actor, txId, pin, reason)

    suspend fun saveIngredient(
        userId: String,
        actor: StaffAccountEntity,
        ingredient: IngredientEntity
    ): Result<IngredientEntity> = posDelegate.saveIngredient(userId, actor, ingredient)

    suspend fun recordIngredientStockIn(
        userId: String,
        actor: StaffAccountEntity,
        ingredientId: String,
        supplierName: String,
        addedQty: Double,
        totalPrice: Long,
        notes: String
    ): Result<IngredientEntity> = posDelegate.recordIngredientStockIn(userId, actor, ingredientId, supplierName, addedQty, totalPrice, notes)

    suspend fun recordIngredientOpname(
        userId: String,
        actor: StaffAccountEntity,
        ingredientId: String,
        physicalQty: Double,
        applyAdjustment: Boolean,
        notes: String
    ): Result<StockMutationEntity> = posDelegate.recordIngredientOpname(userId, actor, ingredientId, physicalQty, applyAdjustment, notes)

    suspend fun saveMasterMenuAndRecipes(
        userId: String,
        actor: StaffAccountEntity,
        menu: MasterMenuItemEntity,
        recipeLines: List<MenuRecipeLineEntity>
    ): Result<MasterMenuItemEntity> = posDelegate.saveMasterMenuAndRecipes(userId, actor, menu, recipeLines)

    suspend fun toggleMasterMenuActive(
        userId: String,
        actor: StaffAccountEntity,
        menuId: String,
        active: Boolean
    ): Result<Unit> = posDelegate.toggleMasterMenuActive(userId, actor, menuId, active)

    suspend fun savePosSettings(
        userId: String,
        actor: StaffAccountEntity,
        settings: StorePosSettingsEntity,
        newManagementPin: String? = null
    ): Result<StorePosSettingsEntity> = posDelegate.savePosSettings(userId, actor, settings, newManagementPin)

    suspend fun submitIngredientStockOpname(
        userId: String,
        actor: StaffAccountEntity,
        shiftId: String,
        shiftNumber: Int,
        countsByIngredientId: Map<String, Double>,
        notes: String
    ): Result<Pair<IngredientStockOpnameRecord, PurchaseRequisitionEntity?>> =
        posDelegate.submitIngredientStockOpname(userId, actor, shiftId, shiftNumber, countsByIngredientId, notes)

    suspend fun saveRequisitionDraft(
        userId: String,
        actor: StaffAccountEntity,
        reqId: String?,
        updatedItems: List<PurchaseRequisitionItem>,
        reasonNote: String? = null
    ): Result<PurchaseRequisitionEntity> =
        posDelegate.saveRequisitionDraft(userId, actor, reqId, updatedItems, reasonNote)

    suspend fun submitRequisitionToManagement(
        userId: String,
        actor: StaffAccountEntity,
        reqId: String,
        reason: String
    ): Result<PurchaseRequisitionEntity> =
        posDelegate.submitRequisitionToManagement(userId, actor, reqId, reason)

    suspend fun decidePurchaseRequisition(
        userId: String,
        actor: StaffAccountEntity,
        reqId: String,
        approve: Boolean,
        adjustedItems: List<PurchaseRequisitionItem>? = null,
        decisionNote: String = ""
    ): Result<PurchaseRequisitionEntity> =
        posDelegate.decidePurchaseRequisition(userId, actor, reqId, approve, adjustedItems, decisionNote)

    suspend fun receiveApprovedRequisitionStock(
        userId: String,
        actor: StaffAccountEntity,
        reqId: String,
        receivedInputs: List<com.example.data.finance.PosOperationsCalculator.ReceivedRequisitionInput>,
        supplierName: String,
        receiptNotes: String
    ): Result<PurchaseRequisitionEntity> =
        posDelegate.receiveApprovedRequisitionStock(userId, actor, reqId, receivedInputs, supplierName, receiptNotes)

    // --- Internal Helpers ---

    private suspend fun recordLoginHistory(
        userId: String,
        staffId: String,
        fullName: String,
        role: String,
        status: String
    ) {
        val id = "lh_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val now = System.currentTimeMillis()
        val row = LocalLoginHistoryRow(
            id = id,
            userId = userId,
            staffId = staffId.take(30),
            fullName = fullName.take(100),
            role = role.take(30),
            deviceName = deviceName,
            status = status,
            createdAtMillis = now,
            pendingSync = true
        )
        dao.upsertLoginHistory(listOf(row))
        val pushed = pushDocIfOnline {
            val ts = Timestamp(Date(now))
            userRoot(userId).collection("login_history").document(id)
                .set(loginHistoryMap(row.staffId, row.fullName, row.role, row.deviceName, row.status, ts, ts))
                .await()
        }
        if (pushed) dao.upsertLoginHistory(listOf(row.copy(pendingSync = false)))
    }

    private suspend fun recordAuditLog(
        userId: String,
        actor: StaffAccountEntity,
        action: String,
        targetType: String,
        targetId: String,
        summary: String
    ) {
        val id = "log_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val now = System.currentTimeMillis()
        val row = LocalAuditLogRow(
            id = id,
            userId = userId,
            actorId = actor.staffId.take(30),
            actorName = actor.fullName.take(100),
            actorRole = actor.role.take(30),
            action = action.take(60),
            targetType = targetType.take(60),
            targetId = targetId.take(128),
            summary = summary.take(500),
            deviceName = deviceName,
            createdAtMillis = now,
            pendingSync = true
        )
        dao.upsertAuditLogs(listOf(row))
        val pushed = pushDocIfOnline {
            val ts = Timestamp(Date(now))
            userRoot(userId).collection("audit_logs").document(id)
                .set(auditLogMap(row.toDomain(), ts, ts))
                .await()
        }
        if (pushed) dao.upsertAuditLogs(listOf(row.copy(pendingSync = false)))
    }

    private suspend inline fun pushDocIfOnline(crossinline block: suspend () -> Unit): Boolean {
        if (!networkMonitor.isCurrentlyOnline()) return false
        return try {
            withTimeoutOrNull(4500L) {
                block()
                true
            } ?: false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Cloud write queued offline: ${e.message}")
            false
        }
    }

    private suspend fun syncLowStockAlertOnlineOnly(uid: String, product: ProductEntity) {
        val alertRef = userRoot(uid).collection("stock_alerts").document("alert_${product.id}")
        val existing = alertRef.get().await()
        if (product.isLowStock) {
            if (existing.exists()) {
                alertRef.update(
                    mapOf(
                        "currentStock" to product.stock,
                        "resolved" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                alertRef.set(
                    mapOf(
                        "productId" to product.id,
                        "productName" to product.name.take(120),
                        "sku" to product.sku.take(40),
                        "currentStock" to product.stock,
                        "minStock" to product.minStock.coerceAtLeast(1),
                        "resolved" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } else if (existing.exists()) {
            alertRef.update(
                mapOf(
                    "currentStock" to product.stock,
                    "resolved" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private fun productMap(p: ProductEntity, createdTs: Timestamp, updatedTs: Timestamp) = mapOf(
        "sku" to p.sku.take(40),
        "name" to p.name.take(120),
        "category" to p.category.take(60),
        "unit" to p.unit.take(30),
        "sellPrice" to p.sellPrice.coerceAtLeast(0L),
        "costPrice" to p.costPrice.coerceAtLeast(0L),
        "stock" to p.stock.coerceAtLeast(0),
        "minStock" to p.minStock.coerceAtLeast(1),
        "warehouseRack" to p.warehouseRack.take(40),
        "revenueCenter" to p.revenueCenter.take(80),
        "unitVolumeMl" to p.unitVolumeMl.coerceAtLeast(0),
        "cupDoseMl" to p.cupDoseMl.coerceAtLeast(0),
        "billingMode" to p.billingMode.take(30),
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun saleMap(s: SaleTransactionEntity, createdTs: Timestamp, updatedTs: Timestamp) = mapOf(
        "invoiceNo" to s.invoiceNo.take(60),
        "cashierId" to s.cashierId.take(30),
        "cashierName" to s.cashierName.take(100),
        "customerName" to s.customerName.take(100),
        "paymentMethod" to s.paymentMethod.take(30),
        "revenueCenter" to s.revenueCenter.take(80),
        "shift" to s.shift.coerceIn(1, 3),
        "source" to s.source.take(20),
        "totalAmount" to s.totalAmount.coerceAtLeast(0L),
        "totalCost" to s.totalCost.coerceAtLeast(0L),
        "itemCount" to s.itemCount.coerceAtLeast(1),
        "itemsSummary" to s.itemsSummary.take(1000),
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun procurementMap(po: ProcurementOrderEntity, createdTs: Timestamp, updatedTs: Timestamp) = mapOf(
        "poNumber" to po.poNumber.take(40),
        "supplierName" to po.supplierName.take(120),
        "productId" to po.productId.take(128),
        "productName" to po.productName.take(120),
        "sku" to po.sku.take(40),
        "quantity" to po.quantity.coerceAtLeast(1),
        "unitCost" to po.unitCost.coerceAtLeast(0L),
        "totalCost" to po.totalCost.coerceAtLeast(0L),
        "status" to po.status,
        "requestedBy" to po.requestedBy.take(30),
        "approvedBy" to po.approvedBy.take(30),
        "shippingTracking" to po.shippingTracking.take(80),
        "notes" to po.notes.take(500),
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun opnameMap(op: StockOpnameEntity, createdTs: Timestamp, updatedTs: Timestamp) = mapOf(
        "productId" to op.productId.take(128),
        "sku" to op.sku.take(40),
        "productName" to op.productName.take(120),
        "unit" to op.unit.take(30),
        "systemStock" to op.systemStock.coerceAtLeast(0),
        "physicalStock" to op.physicalStock.coerceAtLeast(0),
        "variance" to op.variance,
        "unitCost" to op.unitCost.coerceAtLeast(0L),
        "varianceValue" to op.varianceValue,
        "adjustmentApplied" to op.adjustmentApplied,
        "notes" to op.notes.take(500),
        "performedBy" to op.performedBy.take(40),
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun loginHistoryMap(
        staffId: String,
        fullName: String,
        role: String,
        deviceName: String,
        status: String,
        createdTs: Timestamp,
        updatedTs: Timestamp
    ) = mapOf(
        "staffId" to staffId,
        "fullName" to fullName,
        "role" to role,
        "deviceName" to deviceName,
        "status" to status,
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun auditLogMap(log: AuditLogEntity, createdTs: Timestamp, updatedTs: Timestamp) = mapOf(
        "actorId" to log.actorId,
        "actorName" to log.actorName,
        "actorRole" to log.actorRole,
        "action" to log.action,
        "targetType" to log.targetType,
        "targetId" to log.targetId,
        "summary" to log.summary,
        "deviceName" to log.deviceName,
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun revenueCenterMap(
        name: String,
        type: String,
        locationNote: String,
        active: Boolean,
        createdTs: Timestamp,
        updatedTs: Timestamp
    ) = mapOf(
        "name" to name,
        "type" to type,
        "locationNote" to locationNote,
        "active" to active,
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun masterMenuMap(m: MasterMenuItemEntity, createdTs: Timestamp, updatedTs: Timestamp) = mapOf(
        "name" to m.name.take(100),
        "segment" to m.segmentEnum().name,
        "businessUnit" to m.resolvedBusinessUnit(),
        "posCategory" to m.resolvedPosCategory(),
        "price" to m.price.coerceAtLeast(0L),
        "manualHpp" to m.manualHpp.coerceAtLeast(0L),
        "active" to m.active,
        "everSold" to m.everSold,
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun dailyMenuSaleMap(s: DailyMenuSaleEntity, createdTs: Timestamp, updatedTs: Timestamp) = mapOf(
        "dateKey" to s.dateKey,
        "monthKey" to s.monthKey,
        "menuName" to s.menuName.take(100),
        "segment" to s.segmentEnum().name,
        "unitPrice" to s.unitPrice.coerceAtLeast(0L),
        "cashQty" to s.cashQty.coerceAtLeast(0),
        "qrisQty" to s.qrisQty.coerceAtLeast(0),
        "cashierId" to s.cashierId.take(30),
        "cashierName" to s.cashierName.take(100),
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun dailyCashLedgerMap(d: DailyCashLedgerEntity, createdTs: Timestamp, updatedTs: Timestamp) = mapOf(
        "dateKey" to d.dateKey,
        "monthKey" to d.monthKey,
        "onlineAmount" to d.onlineAmount.coerceAtLeast(0L),
        "minumanCash" to d.minumanCash.coerceAtLeast(0L),
        "minumanBank" to d.minumanBank.coerceAtLeast(0L),
        "billiardCash" to d.billiardCash.coerceAtLeast(0L),
        "billiardBank" to d.billiardBank.coerceAtLeast(0L),
        "gorCash" to d.gorCash.coerceAtLeast(0L),
        "gorBank" to d.gorBank.coerceAtLeast(0L),
        "debitTotal" to d.debitTotal.coerceAtLeast(0L),
        "expenseFee" to d.expenseFee.coerceAtLeast(0L),
        "expenseBahan" to d.expenseBahan.coerceAtLeast(0L),
        "expenseLainnya" to d.expenseLainnya.coerceAtLeast(0L),
        "notes" to d.notes.take(300),
        "recordedBy" to d.recordedBy.take(40),
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun monthlyFinanceMap(m: MonthlyFinanceInputEntity, createdTs: Timestamp, updatedTs: Timestamp) = mapOf(
        "monthKey" to m.monthKey,
        "gajiInsentif" to m.gajiInsentif.coerceAtLeast(0L),
        "sewa" to m.sewa.coerceAtLeast(0L),
        "listrikAirInternet" to m.listrikAirInternet.coerceAtLeast(0L),
        "pemasaranPromosi" to m.pemasaranPromosi.coerceAtLeast(0L),
        "perawatanPerlengkapan" to m.perawatanPerlengkapan.coerceAtLeast(0L),
        "biayaOperasionalLain" to m.biayaOperasionalLain.coerceAtLeast(0L),
        "penyesuaianBilliardManual" to m.penyesuaianBilliardManual,
        "penyusutanAset" to m.penyusutanAset.coerceAtLeast(0L),
        "pajakPersen" to m.pajakPersen.coerceIn(0.0, 100.0),
        "perubahanModalKerja" to m.perubahanModalKerja,
        "capex" to m.capex.coerceAtLeast(0L),
        "bagiHasilPersen" to m.bagiHasilPersen.coerceIn(0.0, 100.0),
        "updatedBy" to m.updatedBy.take(40),
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun hashPassword(staffId: String, password: String): String {
        val raw = "NIAGAFLOW_SALT_${staffId.uppercase()}_$password"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val TAG = "NiagaRepository"
    }
}
