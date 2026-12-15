package com.example.data.repository

import android.util.Log
import com.example.data.finance.PosOperationsCalculator
import com.example.data.local.LocalDailyCashLedgerRow
import com.example.data.local.LocalDailyMenuSaleRow
import com.example.data.local.NiagaLocalDao
import com.example.data.local.toLocalRow
import com.example.data.model.BusinessUnit
import com.example.data.model.CashMovementType
import com.example.data.model.DailyCashLedgerEntity
import com.example.data.model.IngredientEntity
import com.example.data.model.IngredientStockOpnameItem
import com.example.data.model.IngredientStockOpnameRecord
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuRecipeLineEntity
import com.example.data.model.MenuSegment
import com.example.data.model.PosCartLine
import com.example.data.model.PosOrderStatus
import com.example.data.model.PosPaymentMethod
import com.example.data.model.PosPaymentRecord
import com.example.data.model.PosTransactionEntity
import com.example.data.model.PosTransactionItem
import com.example.data.model.PurchaseRequisitionEntity
import com.example.data.model.PurchaseRequisitionItem
import com.example.data.model.RequisitionStatus
import com.example.data.model.ShiftCashMovementEntity
import com.example.data.model.ShiftSessionEntity
import com.example.data.model.StaffAccountEntity
import com.example.data.model.StockMutationEntity
import com.example.data.model.StockMutationType
import com.example.data.model.StorePosSettingsEntity
import com.example.data.model.UserRole
import com.example.data.network.NetworkMonitor
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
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
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToLong

class PosOperationsDelegate(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val dao: NiagaLocalDao,
    private val networkMonitor: NetworkMonitor,
    private val deviceName: String,
    private val recordAudit: suspend (
        userId: String,
        actor: StaffAccountEntity,
        action: String,
        targetType: String,
        targetId: String,
        summary: String
    ) -> Unit,
    private val masterMenuMapFn: (MasterMenuItemEntity, Timestamp, Timestamp) -> Map<String, Any>,
    private val dailyMenuSaleMapFn: (com.example.data.model.DailyMenuSaleEntity, Timestamp, Timestamp) -> Map<String, Any>,
    private val dailyCashLedgerMapFn: (DailyCashLedgerEntity, Timestamp, Timestamp) -> Map<String, Any>
) {
    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Sesi Google Workspace diperlukan.")

    private fun deviceTag(): String =
        deviceName.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").take(4).ifBlank { "POS1" }

    fun hashPin(pin: String): String {
        val raw = "NIAGAFLOW_MGMT_PIN_V1_${pin.trim()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    // --- Reactive Local Flows ---

    fun observeIngredients(uid: String): Flow<List<IngredientEntity>> =
        dao.observeIngredients(uid).map { list -> list.map { it.toDomain() } }

    fun observeMenuRecipes(uid: String): Flow<List<MenuRecipeLineEntity>> =
        dao.observeMenuRecipes(uid).map { list -> list.map { it.toDomain() } }

    fun observeShiftSessions(uid: String): Flow<List<ShiftSessionEntity>> =
        dao.observeShiftSessions(uid).map { list -> list.map { it.toDomain() } }

    fun observeShiftCashMovements(uid: String): Flow<List<ShiftCashMovementEntity>> =
        dao.observeShiftCashMovements(uid).map { list -> list.map { it.toDomain() } }

    fun observePosTransactions(uid: String): Flow<List<PosTransactionEntity>> =
        dao.observePosTransactions(uid).map { list -> list.map { it.toDomain() } }

    fun observeStockMutations(uid: String): Flow<List<StockMutationEntity>> =
        dao.observeStockMutations(uid).map { list -> list.map { it.toDomain() } }

    fun observePosSettings(uid: String): Flow<StorePosSettingsEntity> =
        dao.observePosSettings(uid).map { it?.toDomain() ?: defaultSettings() }

    fun observeIngredientOpnames(uid: String): Flow<List<IngredientStockOpnameRecord>> =
        dao.observeIngredientOpnames(uid).map { list -> list.map { it.toDomain() } }

    fun observePurchaseRequisitions(uid: String): Flow<List<PurchaseRequisitionEntity>> =
        dao.observePurchaseRequisitions(uid).map { list -> list.map { it.toDomain() } }

    private fun defaultSettings(): StorePosSettingsEntity = StorePosSettingsEntity(
        id = "pos_settings",
        managementPinHash = hashPin("2026"),
        blockOutOfStock = true,
        maxCashierDiscountPercent = 10.0,
        shift12Allowance = 40_000L,
        shift3Allowance = 50_000L,
        gofoodCommissionPct = 20.0,
        grabfoodCommissionPct = 20.0,
        shopeefoodCommissionPct = 20.0,
        discountPresetsJson = StorePosSettingsEntity.encodePresets(StorePosSettingsEntity.defaultPresets()),
        receiptHeader = "TUMUWUH CAFE & BAR",
        receiptSubHeader = "Bandung",
        receiptFooter = "Terima kasih, sampai ketemu lagi",
        updatedBy = "MGR01"
    )

    // --- Real-Time Listeners ---

    fun startRealtimePosListeners(
        userId: String,
        scope: CoroutineScope,
        onSyncError: (String) -> Unit
    ) {
        fun handleErr(label: String, path: String, err: Throwable) {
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
            userRoot(userId).collection("ingredients").snapshots()
                .catch { handleErr("bahan baku", "users/$userId/ingredients", it) }
                .collect { snap ->
                    val items = snap.toObjects(IngredientEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pending = dao.getPendingIngredients(userId).map { it.id }.toSet()
                        val upsert = items.filter { it.id !in pending }.map { it.toLocalRow(userId, false) }
                        if (upsert.isNotEmpty()) dao.upsertIngredients(upsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("menu_recipes").snapshots()
                .catch { handleErr("resep BOM", "users/$userId/menu_recipes", it) }
                .collect { snap ->
                    val items = snap.toObjects(MenuRecipeLineEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pending = dao.getPendingMenuRecipes(userId).map { it.id }.toSet()
                        val upsert = items.filter { it.id !in pending }.map { it.toLocalRow(userId, false) }
                        if (upsert.isNotEmpty()) dao.upsertMenuRecipes(upsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("shift_sessions")
                .orderBy("openedAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .catch { handleErr("shift kasir", "users/$userId/shift_sessions", it) }
                .collect { snap ->
                    val items = snap.documents.mapNotNull { doc ->
                        doc.toObject(ShiftSessionEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let {
                            val staffField = doc.getString("staffId")
                            if (!staffField.isNullOrBlank()) it.copy(userId = staffField) else it
                        }
                    }
                    if (items.isNotEmpty()) {
                        val pending = dao.getPendingShiftSessions(userId).map { it.id }.toSet()
                        val upsert = items.filter { it.id !in pending }.map { it.toLocalRow(userId, false) }
                        if (upsert.isNotEmpty()) dao.upsertShiftSessions(upsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("shift_cash_movements")
                .orderBy("recordedAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .catch { handleErr("kas shift", "users/$userId/shift_cash_movements", it) }
                .collect { snap ->
                    val items = snap.toObjects(ShiftCashMovementEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pending = dao.getPendingShiftCashMovements(userId).map { it.id }.toSet()
                        val upsert = items.filter { it.id !in pending }.map { it.toLocalRow(userId, false) }
                        if (upsert.isNotEmpty()) dao.upsertShiftCashMovements(upsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("pos_transactions")
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .catch { handleErr("transaksi POS", "users/$userId/pos_transactions", it) }
                .collect { snap ->
                    val items = snap.toObjects(PosTransactionEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pending = dao.getPendingPosTransactions(userId).map { it.id }.toSet()
                        val upsert = items.filter { it.id !in pending }.map { it.toLocalRow(userId, false) }
                        if (upsert.isNotEmpty()) dao.upsertPosTransactions(upsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("stock_mutations")
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .limit(250)
                .snapshots()
                .catch { handleErr("mutasi stok", "users/$userId/stock_mutations", it) }
                .collect { snap ->
                    val items = snap.toObjects(StockMutationEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pending = dao.getPendingStockMutations(userId).map { it.id }.toSet()
                        val upsert = items.filter { it.id !in pending }.map { it.toLocalRow(userId, false) }
                        if (upsert.isNotEmpty()) dao.upsertStockMutations(upsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("pos_settings").document("pos_settings").snapshots()
                .catch { handleErr("pengaturan POS", "users/$userId/pos_settings", it) }
                .collect { snap ->
                    if (snap.exists()) {
                        val s = snap.toObject(StorePosSettingsEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        val pending = dao.getPendingPosSettings(userId)
                        if (s != null && pending.isEmpty()) {
                            dao.upsertPosSettings(s.toLocalRow(userId, false))
                        }
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("ingredient_stock_opnames")
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .limit(120)
                .snapshots()
                .catch { handleErr("stock opname bahan", "users/$userId/ingredient_stock_opnames", it) }
                .collect { snap ->
                    val items = snap.toObjects(IngredientStockOpnameRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pending = dao.getPendingIngredientOpnames(userId).map { it.id }.toSet()
                        val upsert = items.filter { it.id !in pending }.map { it.toLocalRow(userId, false) }
                        if (upsert.isNotEmpty()) dao.upsertIngredientOpnames(upsert)
                    }
                }
        }

        scope.launch {
            userRoot(userId).collection("purchase_requisitions")
                .orderBy("updatedAtMillis", Query.Direction.DESCENDING)
                .limit(150)
                .snapshots()
                .catch { handleErr("pengajuan pembelian", "users/$userId/purchase_requisitions", it) }
                .collect { snap ->
                    val items = snap.toObjects(PurchaseRequisitionEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (items.isNotEmpty()) {
                        val pending = dao.getPendingPurchaseRequisitions(userId).map { it.id }.toSet()
                        val upsert = items.filter { it.id !in pending }.map { it.toLocalRow(userId, false) }
                        if (upsert.isNotEmpty()) dao.upsertPurchaseRequisitions(upsert)
                    }
                }
        }
    }

    suspend fun syncPendingPosToCloud(uid: String): Int {
        var synced = 0
        dao.getPendingIngredients(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("ingredients").document(row.id)
                    .set(ingredientMap(row.toDomain(), createdTs, updatedTs)).await()
                dao.upsertIngredients(listOf(row.copy(pendingSync = false)))
                synced++
            }.onFailure { Log.w("PosOperations", "Sync ingredient ${row.id} failed: ${it.message}") }
        }
        dao.getPendingMenuRecipes(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("menu_recipes").document(row.id)
                    .set(recipeMap(row.toDomain(), createdTs, updatedTs)).await()
                dao.upsertMenuRecipes(listOf(row.copy(pendingSync = false)))
                synced++
            }.onFailure { Log.w("PosOperations", "Sync recipe ${row.id} failed: ${it.message}") }
        }
        dao.getPendingShiftSessions(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("shift_sessions").document(row.id)
                    .set(shiftMap(row.toDomain(), createdTs, updatedTs)).await()
                dao.upsertShiftSessions(listOf(row.copy(pendingSync = false)))
                synced++
            }.onFailure { Log.w("PosOperations", "Sync shift ${row.id} failed: ${it.message}") }
        }
        dao.getPendingShiftCashMovements(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("shift_cash_movements").document(row.id)
                    .set(cashMovementMap(row.toDomain(), createdTs, updatedTs)).await()
                dao.upsertShiftCashMovements(listOf(row.copy(pendingSync = false)))
                synced++
            }.onFailure { Log.w("PosOperations", "Sync cash movement ${row.id} failed: ${it.message}") }
        }
        dao.getPendingPosTransactions(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("pos_transactions").document(row.id)
                    .set(posTxMap(row.toDomain(), createdTs, updatedTs)).await()
                dao.upsertPosTransactions(listOf(row.copy(pendingSync = false)))
                synced++
            }.onFailure { Log.w("PosOperations", "Sync POS tx ${row.id} failed: ${it.message}") }
        }
        dao.getPendingStockMutations(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("stock_mutations").document(row.id)
                    .set(stockMutationMap(row.toDomain(), createdTs, updatedTs)).await()
                dao.upsertStockMutations(listOf(row.copy(pendingSync = false)))
                synced++
            }.onFailure { Log.w("PosOperations", "Sync stock mutation ${row.id} failed: ${it.message}") }
        }
        dao.getPendingPosSettings(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("pos_settings").document(row.id)
                    .set(settingsMap(row.toDomain(), createdTs, updatedTs)).await()
                dao.upsertPosSettings(row.copy(pendingSync = false))
                synced++
            }.onFailure { Log.w("PosOperations", "Sync POS settings failed: ${it.message}") }
        }
        dao.getPendingIngredientOpnames(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("ingredient_stock_opnames").document(row.id)
                    .set(ingredientOpnameMap(row.toDomain(), createdTs, updatedTs)).await()
                dao.upsertIngredientOpnames(listOf(row.copy(pendingSync = false)))
                synced++
            }.onFailure { Log.w("PosOperations", "Sync ingredient opname ${row.id} failed: ${it.message}") }
        }
        dao.getPendingPurchaseRequisitions(uid).forEach { row ->
            runCatching {
                val createdTs = Timestamp(Date(row.createdAtMillis))
                val updatedTs = Timestamp(Date(row.updatedAtMillis))
                userRoot(uid).collection("purchase_requisitions").document(row.id)
                    .set(purchaseRequisitionMap(row.toDomain(), createdTs, updatedTs)).await()
                dao.upsertPurchaseRequisitions(listOf(row.copy(pendingSync = false)))
                synced++
            }.onFailure { Log.w("PosOperations", "Sync requisition ${row.id} failed: ${it.message}") }
        }
        return synced
    }

    // --- Seeding POS Bahan, Resep, Settings, & Sample Open Bons/Shifts ---

    suspend fun ensurePosModuleSeeded(uid: String) {
        val now = System.currentTimeMillis()
        if (dao.getPosSettingsSnapshot(uid) == null) {
            val s = defaultSettings().copy(createdAt = Timestamp(Date(now)), updatedAt = Timestamp(Date(now)))
            dao.upsertPosSettings(s.toLocalRow(uid, pendingSync = true))
        }

        if (dao.getIngredientsSnapshot(uid).isEmpty()) {
            val ts = Timestamp(Date(now))
            val ingSusu = IngredientEntity(
                id = "ing_susu",
                name = "Susu UHT Barista",
                unit = "ml",
                packSizeQty = 12_000.0, // 12 x 1L
                packPrice = 220_000L,
                costPerUnit = 220_000.0 / 12_000.0, // ~18.33/ml
                stockQty = 2_200.0, // low stock (~22 cup) matching PDF Page 4!
                minStockQty = 3_000.0,
                cupDose = 100.0,
                category = "Dairy",
                active = true,
                createdAt = ts,
                updatedAt = ts
            )
            val ingKopi = IngredientEntity(
                id = "ing_kopi",
                name = "Biji Kopi House Blend",
                unit = "g",
                packSizeQty = 1_000.0,
                packPrice = 165_000L,
                costPerUnit = 165.0,
                stockQty = 1_280.0,
                minStockQty = 500.0,
                cupDose = 18.0,
                category = "Kopi",
                active = true,
                createdAt = ts,
                updatedAt = ts
            )
            val ingMatcha = IngredientEntity(
                id = "ing_matcha",
                name = "Matcha Uji Ceremonial",
                unit = "g",
                packSizeQty = 500.0,
                packPrice = 195_000L,
                costPerUnit = 390.0,
                stockQty = 205.0,
                minStockQty = 120.0,
                cupDose = 8.0,
                category = "Teh & Matcha",
                active = true,
                createdAt = ts,
                updatedAt = ts
            )
            val ingGula = IngredientEntity(
                id = "ing_gula",
                name = "Gula Aren / Sirup Artisan",
                unit = "ml",
                packSizeQty = 1_000.0,
                packPrice = 58_000L,
                costPerUnit = 58.0,
                stockQty = 2_160.0,
                minStockQty = 600.0,
                cupDose = 30.0,
                category = "Sirup & Gula",
                active = true,
                createdAt = ts,
                updatedAt = ts
            )
            val ingCup = IngredientEntity(
                id = "ing_cup",
                name = "Cup 12oz + Lid + Sedotan",
                unit = "pcs",
                packSizeQty = 50.0,
                packPrice = 38_000L,
                costPerUnit = 760.0,
                stockQty = 83.0,
                minStockQty = 50.0,
                cupDose = 1.0,
                category = "Kemasan",
                active = true,
                createdAt = ts,
                updatedAt = ts
            )
            val ingButter = IngredientEntity(
                id = "ing_butter",
                name = "Butterscotch & Cream Cheese Foam",
                unit = "ml",
                packSizeQty = 1_000.0,
                packPrice = 85_000L,
                costPerUnit = 85.0,
                stockQty = 950.0,
                minStockQty = 300.0,
                cupDose = 20.0,
                category = "Sirup & Cream",
                active = true,
                createdAt = ts,
                updatedAt = ts
            )
            val ingBerry = IngredientEntity(
                id = "ing_berry",
                name = "Strawberry Puree Syrup",
                unit = "ml",
                packSizeQty = 1_000.0,
                packPrice = 92_000L,
                costPerUnit = 92.0,
                stockQty = 820.0,
                minStockQty = 250.0,
                cupDose = 25.0,
                category = "Sirup & Buah",
                active = true,
                createdAt = ts,
                updatedAt = ts
            )
            val ingredients = listOf(ingSusu, ingKopi, ingMatcha, ingGula, ingCup, ingButter, ingBerry)
            dao.upsertIngredients(ingredients.map { it.toLocalRow(uid, pendingSync = true) })

            val byId = ingredients.associateBy { it.id }
            val recipes = mutableListOf<MenuRecipeLineEntity>()
            fun r(menuId: String, menuName: String, ingId: String, dosage: Double) {
                val ing = byId[ingId] ?: return
                recipes += MenuRecipeLineEntity(
                    id = "${menuId}__${ingId}",
                    menuId = menuId,
                    menuName = menuName,
                    ingredientId = ing.id,
                    ingredientName = ing.name,
                    ingredientUnit = ing.unit,
                    dosage = dosage,
                    createdAt = ts,
                    updatedAt = ts
                )
            }

            // Seed recipes for Bar menu items
            r("menu_add_shot", "Add Shot", "ing_kopi", 9.0)
            listOf(
                Triple("menu_americano", "Americano", listOf("ing_kopi" to 18.0, "ing_cup" to 1.0)),
                Triple("menu_espresso", "Espresso", listOf("ing_kopi" to 18.0, "ing_cup" to 1.0)),
                Triple("menu_filter", "Filter", listOf("ing_kopi" to 16.0, "ing_cup" to 1.0)),
                Triple("menu_long_black", "Long Black", listOf("ing_kopi" to 18.0, "ing_cup" to 1.0)),
                Triple("menu_latte", "Latte", listOf("ing_kopi" to 18.0, "ing_susu" to 140.0, "ing_cup" to 1.0)),
                Triple("menu_kopi_gula_aren", "Kopi Gula Aren", listOf("ing_kopi" to 18.0, "ing_susu" to 110.0, "ing_gula" to 30.0, "ing_cup" to 1.0)),
                Triple("menu_kosu", "Kosu", listOf("ing_kopi" to 18.0, "ing_susu" to 110.0, "ing_gula" to 25.0, "ing_cup" to 1.0)),
                Triple("menu_butterbeer", "ButterBeer", listOf("ing_butter" to 30.0, "ing_susu" to 100.0, "ing_gula" to 20.0, "ing_cup" to 1.0)),
                Triple("menu_butterscoth", "Butterscoth", listOf("ing_kopi" to 18.0, "ing_susu" to 100.0, "ing_butter" to 25.0, "ing_cup" to 1.0)),
                Triple("menu_tumuwuh_signature", "Tumuwuh Signature", listOf("ing_kopi" to 18.0, "ing_susu" to 100.0, "ing_butter" to 25.0, "ing_gula" to 20.0, "ing_cup" to 1.0)),
                Triple("menu_creamy_matcha", "Creamy Matcha", listOf("ing_matcha" to 8.0, "ing_susu" to 120.0, "ing_butter" to 20.0, "ing_cup" to 1.0)),
                Triple("menu_matcha_latte", "Matcha Latte", listOf("ing_matcha" to 8.0, "ing_susu" to 120.0, "ing_gula" to 20.0, "ing_cup" to 1.0)),
                Triple("menu_milky_matcha", "Milky Matcha", listOf("ing_matcha" to 8.0, "ing_susu" to 140.0, "ing_gula" to 20.0, "ing_cup" to 1.0)),
                Triple("menu_matcha_berry", "Matcha Berry", listOf("ing_matcha" to 8.0, "ing_susu" to 100.0, "ing_berry" to 30.0, "ing_cup" to 1.0)),
                Triple("menu_matcha_buttersalt", "Matcha Buttersalt", listOf("ing_matcha" to 8.0, "ing_susu" to 110.0, "ing_butter" to 25.0, "ing_cup" to 1.0)),
                Triple("menu_fruits_coffee", "Fruits Coffee", listOf("ing_kopi" to 18.0, "ing_berry" to 30.0, "ing_cup" to 1.0)),
                Triple("menu_manoaberries", "ManoaBerries", listOf("ing_susu" to 120.0, "ing_berry" to 35.0, "ing_cup" to 1.0)),
                Triple("menu_ngopak", "Ngopak", listOf("ing_kopi" to 18.0, "ing_susu" to 100.0, "ing_gula" to 25.0, "ing_cup" to 1.0)),
                Triple("menu_ngopang", "Ngopang", listOf("ing_kopi" to 18.0, "ing_susu" to 100.0, "ing_gula" to 25.0, "ing_cup" to 1.0)),
                Triple("menu_penny_lane", "Penny Lane", listOf("ing_kopi" to 18.0, "ing_susu" to 110.0, "ing_butter" to 20.0, "ing_cup" to 1.0)),
                Triple("menu_super_shy", "Super Shy", listOf("ing_susu" to 120.0, "ing_berry" to 25.0, "ing_gula" to 20.0, "ing_cup" to 1.0))
            ).forEach { (id, name, lines) ->
                lines.forEach { (ingId, dose) -> r(id, name, ingId, dose) }
            }
            dao.upsertMenuRecipes(recipes.map { it.toLocalRow(uid, pendingSync = true) })
        }

        if (dao.getShiftSessionsSnapshot(uid).isEmpty()) {
            val ts = Timestamp(Date(now))
            val earlier = now - 6 * 3600_000L
            val closedShift = ShiftSessionEntity(
                id = "shift_seed_1",
                userId = "KRY01",
                userName = "Sinta Maharani",
                userRole = UserRole.KARYAWAN.name,
                shiftNumber = 1,
                openedAtMillis = earlier,
                closedAtMillis = earlier + 4 * 3600_000L,
                openingCash = 150_000L,
                closingPhysicalCash = 335_000L,
                expectedCash = 335_000L,
                cashVariance = 0L,
                cashSalesTotal = 185_000L,
                qrisSalesTotal = 260_000L,
                debitSalesTotal = 0L,
                onlineSalesTotal = 0L,
                bonCreatedTotal = 84_000L,
                bonCashCollectedTotal = 0L,
                bonNonCashCollectedTotal = 0L,
                cashInTotal = 0L,
                cashOutTotal = 0L,
                transactionCount = 4,
                notes = "Shift 1 cocok sempurna",
                status = "CLOSED",
                deviceTag = deviceTag(),
                createdAt = ts,
                updatedAt = ts
            )
            dao.upsertShiftSessions(listOf(closedShift.toLocalRow(uid, pendingSync = true)))

            // 2 Open Bon transactions matching Page 4 ("Rp84.000 · 2 bon belum lunas") so Bon (2) works immediately!
            val dateToday = dateKeyFromMillis(now)
            val monthToday = dateToday.take(7)
            val bon1Items = listOf(
                PosTransactionItem("menu_butterscoth", "Butterscoth", BusinessUnit.BAR.name, "Minuman", 1, 25_000L, 6750.0, false, "Less sugar"),
                PosTransactionItem("menu_latte", "Latte", BusinessUnit.BAR.name, "Minuman", 1, 23_000L, 6300.0, false, "")
            )
            val bon2Items = listOf(
                PosTransactionItem("menu_bil_malam", "Billiard Malam", BusinessUnit.BILLIARD.name, "Billiard", 1, 32_000L, 0.0, false, "Meja 2"),
                PosTransactionItem("menu_add_shot", "Add Shot", BusinessUnit.BAR.name, "Minuman", 1, 6_000L, 1485.0, false, "")
            )
            val bon1 = PosTransactionEntity(
                id = "pos_seed_bon_1",
                receiptNo = "#0010-SEED",
                dateKey = dateToday,
                monthKey = monthToday,
                shiftId = "shift_seed_1",
                shiftNumber = 1,
                cashierId = "KRY01",
                cashierName = "Sinta Maharani",
                customerName = "Meja VIP 1 (Mas Riko)",
                subtotal = 48_000L,
                discountLabel = "",
                discountAmount = 0L,
                total = 48_000L,
                hppTotal = 13_050L,
                hppIncomplete = false,
                grossProfit = 34_950L,
                status = PosOrderStatus.BON.name,
                primaryMethod = PosPaymentMethod.BON.name,
                onlinePlatform = "",
                onlineCommission = 0L,
                paidAmount = 0L,
                remainingBon = 48_000L,
                cashTendered = 0L,
                cashChange = 0L,
                itemsJson = PosOperationsCalculator.encodeItemsJson(bon1Items),
                paymentsJson = "[]",
                createdAtMillis = now - 3 * 3600_000L,
                deviceTag = deviceTag(),
                createdAt = ts,
                updatedAt = ts
            )
            val bon2 = PosTransactionEntity(
                id = "pos_seed_bon_2",
                receiptNo = "#0011-SEED",
                dateKey = dateToday,
                monthKey = monthToday,
                shiftId = "shift_seed_1",
                shiftNumber = 1,
                cashierId = "KRY01",
                cashierName = "Sinta Maharani",
                customerName = "Meja Billiard 2 (Raka)",
                subtotal = 38_000L,
                discountLabel = "",
                discountAmount = 0L,
                total = 38_000L,
                hppTotal = 1_485L,
                hppIncomplete = false,
                grossProfit = 36_515L,
                status = PosOrderStatus.BON.name,
                primaryMethod = PosPaymentMethod.BON.name,
                onlinePlatform = "",
                onlineCommission = 0L,
                paidAmount = 2_000L,
                remainingBon = 36_000L,
                cashTendered = 0L,
                cashChange = 0L,
                itemsJson = PosOperationsCalculator.encodeItemsJson(bon2Items),
                paymentsJson = PosOperationsCalculator.encodePaymentsJson(
                    listOf(PosPaymentRecord("pay_seed_dp", PosPaymentMethod.CASH.name, "", 2_000L, 2_000L, 0L, 0L, "shift_seed_1", 1, "KRY01", "Sinta Maharani", now - 2 * 3600_000L))
                ),
                createdAtMillis = now - 2 * 3600_000L,
                deviceTag = deviceTag(),
                createdAt = ts,
                updatedAt = ts
            )
            dao.upsertPosTransactions(listOf(bon1.toLocalRow(uid, true), bon2.toLocalRow(uid, true)))
        }
    }

    // --- Shift Open & Close (FR-K1) ---

    suspend fun openShift(
        userId: String,
        actor: StaffAccountEntity,
        shiftNumber: Int,
        openingCash: Long
    ): Result<ShiftSessionEntity> = withContext(Dispatchers.IO) {
        if (shiftNumber !in 1..3) return@withContext Result.failure(IllegalArgumentException("Pilih Shift 1, 2, atau 3."))
        if (openingCash < 0L) return@withContext Result.failure(IllegalArgumentException("Modal awal tidak boleh negatif."))
        try {
            val uid = requireUserId()
            val openExisting = dao.getShiftSessionsSnapshot(uid)
                .firstOrNull { it.staffId == actor.staffId && it.status.equals("OPEN", true) }
            if (openExisting != null) {
                return@withContext Result.failure(IllegalStateException("Shift ${openExisting.shiftNumber} Anda masih terbuka."))
            }
            val now = System.currentTimeMillis()
            val id = "shift_${dateKeyFromMillis(now)}_${actor.staffId}_${UUID.randomUUID().toString().replace("-", "").take(6)}"
            val ts = Timestamp(Date(now))
            val session = ShiftSessionEntity(
                id = id,
                userId = actor.staffId,
                userName = actor.fullName.take(100),
                userRole = actor.role,
                shiftNumber = shiftNumber,
                openedAtMillis = now,
                closedAtMillis = null,
                openingCash = openingCash,
                closingPhysicalCash = null,
                expectedCash = openingCash,
                cashVariance = 0L,
                status = "OPEN",
                deviceTag = deviceTag(),
                createdAt = ts,
                updatedAt = ts
            )
            val row = session.toLocalRow(uid, pendingSync = true)
            dao.upsertShiftSessions(listOf(row))
            val pushed = pushDocIfOnline {
                userRoot(uid).collection("shift_sessions").document(id)
                    .set(shiftMap(session, ts, ts)).await()
            }
            if (pushed) dao.upsertShiftSessions(listOf(row.copy(pendingSync = false)))
            recordAudit(uid, actor, "SHIFT_OPEN", "SHIFT", id, "Buka Shift $shiftNumber dengan modal awal Rp$openingCash")
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun closeShift(
        userId: String,
        actor: StaffAccountEntity,
        shiftId: String,
        closingPhysicalCash: Long,
        notes: String
    ): Result<ShiftSessionEntity> = withContext(Dispatchers.IO) {
        if (closingPhysicalCash < 0L) {
            return@withContext Result.failure(IllegalArgumentException("Uang fisik tidak boleh negatif."))
        }
        try {
            val uid = requireUserId()
            val existingRow = dao.getShiftSessionById(uid, shiftId)
                ?: return@withContext Result.failure(IllegalArgumentException("Sesi shift tidak ditemukan."))
            val existing = existingRow.toDomain()
            if (!existing.isOpen) {
                return@withContext Result.failure(IllegalStateException("Shift sudah ditutup."))
            }
            val settings = dao.getPosSettingsSnapshot(uid)?.toDomain() ?: defaultSettings()
            if (settings.requireSoBeforeCloseShift) {
                val shiftHasSo = dao.getIngredientOpnamesSnapshot(uid).any { it.shiftId == shiftId }
                if (!shiftHasSo) {
                    return@withContext Result.failure(
                        IllegalStateException("Manajemen mewajibkan Stock Opname sebelum tutup shift. Silakan isi dan kirim tab SO terlebih dahulu.")
                    )
                }
            }
            val expected = existing.kasSeharusnya
            val variance = closingPhysicalCash - expected
            if (variance != 0L && notes.trim().isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Catatan wajib diisi karena terdapat selisih kas Rp$variance."))
            }
            val now = System.currentTimeMillis()
            val updated = existing.copy(
                closedAtMillis = now,
                closingPhysicalCash = closingPhysicalCash,
                expectedCash = expected,
                cashVariance = variance,
                notes = notes.trim().take(500),
                status = "CLOSED",
                updatedAt = Timestamp(Date(now))
            )
            val row = updated.toLocalRow(uid, pendingSync = true)
            dao.upsertShiftSessions(listOf(row))
            val pushed = pushDocIfOnline {
                userRoot(uid).collection("shift_sessions").document(shiftId)
                    .set(shiftMap(updated, Timestamp(Date(existingRow.createdAtMillis)), Timestamp(Date(now)))).await()
            }
            if (pushed) dao.upsertShiftSessions(listOf(row.copy(pendingSync = false)))
            recordAudit(
                uid, actor, "SHIFT_CLOSE", "SHIFT", shiftId,
                "Tutup Shift ${updated.shiftNumber}: Kas seharusnya Rp$expected, Fisik Rp$closingPhysicalCash, Selisih Rp$variance"
            )
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- POS Checkout (FR-K2, FR-K3, FR-K4, FR-B2) ---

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
    ): Result<PosTransactionEntity> = withContext(Dispatchers.IO) {
        if (cartLines.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Keranjang masih kosong."))
        }
        val cleanCustomer = customerName.trim().take(100)
        if (paymentMethod == PosPaymentMethod.BON && cleanCustomer.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Nama pelanggan wajib diisi untuk transaksi Bayar Nanti (Bon)."))
        }
        try {
            val uid = requireUserId()
            val shiftRow = dao.getShiftSessionsSnapshot(uid)
                .firstOrNull { it.staffId == actor.staffId && it.status.equals("OPEN", true) }
                ?: return@withContext Result.failure(IllegalStateException("Buka Shift terlebih dahulu sebelum melakukan transaksi."))
            val settings = dao.getPosSettingsSnapshot(uid)?.toDomain() ?: defaultSettings()

            if (discountRequiresPin) {
                if (hashPin(managementPinInput) != settings.managementPinHash) {
                    return@withContext Result.failure(IllegalArgumentException("PIN Manajemen diperlukan dan harus valid untuk diskon di atas batas."))
                }
            }

            val allIngredients = dao.getIngredientsSnapshot(uid).map { it.toDomain() }.associateBy { it.id }.toMutableMap()
            val allRecipes = dao.getMenuRecipesSnapshot(uid).map { it.toDomain() }.groupBy { it.menuId }

            // Compute ingredient consumption & check stock availability
            val usageMap = mutableMapOf<String, Double>()
            for (line in cartLines) {
                val unit = BusinessUnit.fromRaw(line.menuItem.resolvedBusinessUnit())
                if (unit == BusinessUnit.BAR) {
                    for (rec in allRecipes[line.menuItem.id].orEmpty()) {
                        usageMap[rec.ingredientId] = (usageMap[rec.ingredientId] ?: 0.0) + (rec.dosage * line.qty)
                    }
                }
            }
            if (settings.blockOutOfStock) {
                for ((ingId, needQty) in usageMap) {
                    val ing = allIngredients[ingId] ?: continue
                    if (ing.stockQty + 0.0001 < needQty) {
                        return@withContext Result.failure(
                            IllegalStateException("Stok ${ing.name} tidak mencukupi (tersisa ${"%.0f".format(ing.stockQty)} ${ing.unit}, butuh ${"%.0f".format(needQty)} ${ing.unit}).")
                        )
                    }
                }
            }

            val txItems = PosOperationsCalculator.buildCartTransactionItems(cartLines, allRecipes, allIngredients)
            val subtotal = txItems.sumOf { it.lineSubtotal }
            val safeDiscount = discountAmount.coerceIn(0L, subtotal)
            val total = (subtotal - safeDiscount).coerceAtLeast(0L)
            val hppTotal = txItems.sumOf { it.lineHppTotal }
            val hppIncomplete = txItems.any { it.hppMissing }
            val grossProfit = total - hppTotal

            val now = System.currentTimeMillis()
            val dateKey = dateKeyFromMillis(now)
            val monthKey = dateKey.take(7)
            val seq = (dao.getPosTransactionsSnapshot(uid).size + 1)
            val receiptNo = String.format(Locale.US, "#%04d-%s", seq, deviceTag())
            val txId = "pos_${now}_${UUID.randomUUID().toString().replace("-", "").take(6)}"
            val ts = Timestamp(Date(now))

            val payments = mutableListOf<PosPaymentRecord>()
            var paidAmount = 0L
            var remainingBon = 0L
            var finalCashTendered = 0L
            var finalCashChange = 0L
            var onlineComm = 0L
            var finalStatus = PosOrderStatus.LUNAS

            when (paymentMethod) {
                PosPaymentMethod.CASH -> {
                    val tendered = if (cashTendered <= 0L) total else cashTendered
                    if (tendered < total) {
                        return@withContext Result.failure(IllegalArgumentException("Uang tunai diterima kurang dari total tagihan Rp$total."))
                    }
                    finalCashTendered = tendered
                    finalCashChange = tendered - total
                    paidAmount = total
                    payments += PosPaymentRecord(
                        id = "pay_${txId}_1",
                        method = PosPaymentMethod.CASH.name,
                        amount = total,
                        tendered = tendered,
                        change = finalCashChange,
                        shiftId = shiftRow.id,
                        shiftNumber = shiftRow.shiftNumber,
                        paidByStaffId = actor.staffId,
                        paidByStaffName = actor.fullName,
                        paidAtMillis = now
                    )
                }
                PosPaymentMethod.QRIS, PosPaymentMethod.DEBIT -> {
                    paidAmount = total
                    payments += PosPaymentRecord(
                        id = "pay_${txId}_1",
                        method = paymentMethod.name,
                        amount = total,
                        shiftId = shiftRow.id,
                        shiftNumber = shiftRow.shiftNumber,
                        paidByStaffId = actor.staffId,
                        paidByStaffName = actor.fullName,
                        paidAtMillis = now
                    )
                }
                PosPaymentMethod.ONLINE -> {
                    onlineComm = ((total.toDouble() * onlineCommissionPct.coerceIn(0.0, 100.0)) / 100.0).roundToLong()
                    paidAmount = total
                    payments += PosPaymentRecord(
                        id = "pay_${txId}_1",
                        method = PosPaymentMethod.ONLINE.name,
                        platform = onlinePlatform,
                        amount = total,
                        platformCommission = onlineComm,
                        shiftId = shiftRow.id,
                        shiftNumber = shiftRow.shiftNumber,
                        paidByStaffId = actor.staffId,
                        paidByStaffName = actor.fullName,
                        paidAtMillis = now
                    )
                }
                PosPaymentMethod.SPLIT -> {
                    val cashPart = splitCashAmount.coerceIn(0L, total)
                    val qrisPart = (total - cashPart).coerceAtLeast(0L)
                    if (cashPart <= 0L || qrisPart <= 0L) {
                        return@withContext Result.failure(IllegalArgumentException("Nominal Split Cash dan QRIS harus lebih dari Rp0."))
                    }
                    paidAmount = total
                    finalCashTendered = cashPart
                    payments += PosPaymentRecord(
                        id = "pay_${txId}_cash",
                        method = PosPaymentMethod.CASH.name,
                        amount = cashPart,
                        tendered = cashPart,
                        shiftId = shiftRow.id,
                        shiftNumber = shiftRow.shiftNumber,
                        paidByStaffId = actor.staffId,
                        paidByStaffName = actor.fullName,
                        paidAtMillis = now
                    )
                    payments += PosPaymentRecord(
                        id = "pay_${txId}_qris",
                        method = PosPaymentMethod.QRIS.name,
                        amount = qrisPart,
                        shiftId = shiftRow.id,
                        shiftNumber = shiftRow.shiftNumber,
                        paidByStaffId = actor.staffId,
                        paidByStaffName = actor.fullName,
                        paidAtMillis = now
                    )
                }
                PosPaymentMethod.BON -> {
                    finalStatus = PosOrderStatus.BON
                    paidAmount = 0L
                    remainingBon = total
                }
            }

            val tx = PosTransactionEntity(
                id = txId,
                receiptNo = receiptNo,
                dateKey = dateKey,
                monthKey = monthKey,
                shiftId = shiftRow.id,
                shiftNumber = shiftRow.shiftNumber,
                cashierId = actor.staffId,
                cashierName = actor.fullName.take(100),
                customerName = cleanCustomer,
                subtotal = subtotal,
                discountLabel = discountLabel.take(80),
                discountAmount = safeDiscount,
                total = total,
                hppTotal = hppTotal,
                hppIncomplete = hppIncomplete,
                grossProfit = grossProfit,
                status = finalStatus.name,
                primaryMethod = paymentMethod.name,
                onlinePlatform = if (paymentMethod == PosPaymentMethod.ONLINE) onlinePlatform else "",
                onlineCommission = onlineComm,
                paidAmount = paidAmount,
                remainingBon = remainingBon,
                cashTendered = finalCashTendered,
                cashChange = finalCashChange,
                itemsJson = PosOperationsCalculator.encodeItemsJson(txItems),
                paymentsJson = PosOperationsCalculator.encodePaymentsJson(payments),
                createdAtMillis = now,
                deviceTag = deviceTag(),
                createdAt = ts,
                updatedAt = ts
            )

            // 1. Save Transaction
            val txRow = tx.toLocalRow(uid, pendingSync = true)
            dao.upsertPosTransactions(listOf(txRow))

            // 2. Deduct Ingredients & Log Stock Mutations
            val updatedIngRows = mutableListOf<com.example.data.local.LocalIngredientRow>()
            val mutationRows = mutableListOf<com.example.data.local.LocalStockMutationRow>()
            for ((ingId, usedQty) in usageMap) {
                val ing = allIngredients[ingId] ?: continue
                val afterQty = (ing.stockQty - usedQty).coerceAtLeast(0.0)
                val mutCost = (usedQty * ing.costPerUnit).roundToLong()
                val updatedIng = ing.copy(stockQty = afterQty, updatedAt = ts)
                updatedIngRows += updatedIng.toLocalRow(uid, pendingSync = true)
                mutationRows += StockMutationEntity(
                    id = "mut_${txId}_${ingId}",
                    ingredientId = ing.id,
                    ingredientName = ing.name,
                    unit = ing.unit,
                    type = StockMutationType.JUAL.name,
                    qtyDelta = -usedQty,
                    stockBefore = ing.stockQty,
                    stockAfter = afterQty,
                    unitCostSnapshot = ing.costPerUnit,
                    totalCostValue = mutCost,
                    referenceId = receiptNo,
                    notes = "Penjualan POS $receiptNo",
                    actorName = actor.fullName,
                    createdAtMillis = now,
                    createdAt = ts,
                    updatedAt = ts
                ).toLocalRow(uid, pendingSync = true)
            }
            if (updatedIngRows.isNotEmpty()) dao.upsertIngredients(updatedIngRows)
            if (mutationRows.isNotEmpty()) dao.upsertStockMutations(mutationRows)

            // 3. Mark sold menu items with everSold = true (FR-B1)
            val soldMenuIds = cartLines.map { it.menuItem.id }.toSet()
            val menuUpdates = dao.getMasterMenuSnapshot(uid)
                .filter { it.id in soldMenuIds && !it.everSold }
                .map { it.copy(everSold = true, updatedAtMillis = now, pendingSync = true) }
            if (menuUpdates.isNotEmpty()) dao.upsertMasterMenu(menuUpdates)

            // 4. Update Open Shift Totals
            val curShift = shiftRow.toDomain()
            val cashPaid = payments.filter { it.method == PosPaymentMethod.CASH.name }.sumOf { it.amount }
            val qrisPaid = payments.filter { it.method == PosPaymentMethod.QRIS.name }.sumOf { it.amount }
            val debitPaid = payments.filter { it.method == PosPaymentMethod.DEBIT.name }.sumOf { it.amount }
            val onlinePaid = payments.filter { it.method == PosPaymentMethod.ONLINE.name }.sumOf { it.amount }
            val newShift = curShift.copy(
                cashSalesTotal = curShift.cashSalesTotal + cashPaid,
                qrisSalesTotal = curShift.qrisSalesTotal + qrisPaid,
                debitSalesTotal = curShift.debitSalesTotal + debitPaid,
                onlineSalesTotal = curShift.onlineSalesTotal + onlinePaid,
                bonCreatedTotal = curShift.bonCreatedTotal + remainingBon,
                expectedCash = curShift.openingCash + curShift.cashSalesTotal + cashPaid + curShift.bonCashCollectedTotal + curShift.cashInTotal - curShift.cashOutTotal,
                transactionCount = curShift.transactionCount + 1,
                updatedAt = ts
            )
            dao.upsertShiftSessions(listOf(newShift.toLocalRow(uid, pendingSync = true)))

            // 5. Sync paid revenue into DailyCashLedger + DailyMenuSale (if paid immediately; BON syncs upon payment)
            if (paidAmount > 0L) {
                applyPaidRevenueToLedgerAndMenuSales(uid, actor, dateKey, tx, payments, deltaSign = 1, now = now)
            }

            if (safeDiscount > 0L && discountRequiresPin) {
                recordAudit(
                    uid, actor, "POS_DISCOUNT_PIN", "POS_TRANSACTION", txId,
                    "Diskon $discountLabel (Rp$safeDiscount) pada $receiptNo disetujui via PIN Manajemen"
                )
            }

            if (networkMonitor.isCurrentlyOnline()) {
                syncPendingPosToCloud(uid)
            }

            Result.success(tx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Settle Bayar Nanti / Bon (FR-K4) ---

    suspend fun settleBonPayment(
        userId: String,
        actor: StaffAccountEntity,
        txId: String,
        method: PosPaymentMethod,
        payAmount: Long,
        cashTendered: Long
    ): Result<PosTransactionEntity> = withContext(Dispatchers.IO) {
        if (method != PosPaymentMethod.CASH && method != PosPaymentMethod.QRIS && method != PosPaymentMethod.DEBIT) {
            return@withContext Result.failure(IllegalArgumentException("Pelunasan bon hanya mendukung Cash, QRIS, atau Debit."))
        }
        try {
            val uid = requireUserId()
            val shiftRow = dao.getShiftSessionsSnapshot(uid)
                .firstOrNull { it.staffId == actor.staffId && it.status.equals("OPEN", true) }
                ?: return@withContext Result.failure(IllegalStateException("Buka Shift terlebih dahulu untuk menerima pelunasan bon."))

            val txRow = dao.getPosTransactionById(uid, txId)
                ?: return@withContext Result.failure(IllegalArgumentException("Transaksi bon tidak ditemukan."))
            val tx = txRow.toDomain()
            if (tx.statusEnum() != PosOrderStatus.BON || tx.remainingBon <= 0L) {
                return@withContext Result.failure(IllegalStateException("Transaksi ini sudah lunas atau di-void."))
            }
            val safePay = payAmount.coerceIn(1L, tx.remainingBon)
            if (method == PosPaymentMethod.CASH && cashTendered in 1L until safePay) {
                return@withContext Result.failure(IllegalArgumentException("Uang tunai kurang dari nominal pelunasan."))
            }

            val now = System.currentTimeMillis()
            val ts = Timestamp(Date(now))
            val newPay = PosPaymentRecord(
                id = "pay_${txId}_${now}",
                method = method.name,
                amount = safePay,
                tendered = if (method == PosPaymentMethod.CASH) cashTendered.coerceAtLeast(safePay) else 0L,
                change = if (method == PosPaymentMethod.CASH) (cashTendered - safePay).coerceAtLeast(0L) else 0L,
                shiftId = shiftRow.id,
                shiftNumber = shiftRow.shiftNumber,
                paidByStaffId = actor.staffId,
                paidByStaffName = actor.fullName,
                paidAtMillis = now
            )
            val allPayments = tx.parsedPayments() + newPay
            val newPaidTotal = tx.paidAmount + safePay
            val newRemaining = (tx.total - newPaidTotal).coerceAtLeast(0L)
            val newStatus = if (newRemaining == 0L) PosOrderStatus.LUNAS else PosOrderStatus.BON

            val updatedTx = tx.copy(
                status = newStatus.name,
                paidAmount = newPaidTotal,
                remainingBon = newRemaining,
                primaryMethod = if (newStatus == PosOrderStatus.LUNAS) method.name else tx.primaryMethod,
                paymentsJson = PosOperationsCalculator.encodePaymentsJson(allPayments),
                updatedAt = ts
            )
            dao.upsertPosTransactions(listOf(updatedTx.toLocalRow(uid, pendingSync = true)))

            // Credit collector's active shift
            val curShift = shiftRow.toDomain()
            val updatedShift = if (method == PosPaymentMethod.CASH) {
                curShift.copy(
                    bonCashCollectedTotal = curShift.bonCashCollectedTotal + safePay,
                    expectedCash = curShift.openingCash + curShift.cashSalesTotal + curShift.bonCashCollectedTotal + safePay + curShift.cashInTotal - curShift.cashOutTotal,
                    updatedAt = ts
                )
            } else {
                curShift.copy(
                    bonNonCashCollectedTotal = curShift.bonNonCashCollectedTotal + safePay,
                    updatedAt = ts
                )
            }
            dao.upsertShiftSessions(listOf(updatedShift.toLocalRow(uid, pendingSync = true)))

            // Recognize cash received on settlement date in DailyCashLedger
            val settlementDateKey = dateKeyFromMillis(now)
            applyPaidRevenueToLedgerAndMenuSales(uid, actor, settlementDateKey, updatedTx, listOf(newPay), deltaSign = 1, now = now)

            recordAudit(
                uid, actor, "BON_SETTLE", "POS_TRANSACTION", txId,
                "Pelunasan Bon ${tx.receiptNo} (${tx.customerName}) via ${method.label}: Rp$safePay (sisa Rp$newRemaining)"
            )
            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(updatedTx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Kas Masuk / Keluar (FR-K5) ---

    suspend fun recordShiftCashMovement(
        userId: String,
        actor: StaffAccountEntity,
        type: CashMovementType,
        category: String,
        amount: Long,
        notes: String
    ): Result<ShiftCashMovementEntity> = withContext(Dispatchers.IO) {
        if (amount <= 0L) return@withContext Result.failure(IllegalArgumentException("Nominal kas wajib lebih dari Rp0."))
        if (notes.trim().isBlank()) return@withContext Result.failure(IllegalArgumentException("Catatan transaksi kas wajib diisi."))
        try {
            val uid = requireUserId()
            val shiftRow = dao.getShiftSessionsSnapshot(uid)
                .firstOrNull { it.staffId == actor.staffId && it.status.equals("OPEN", true) }
                ?: return@withContext Result.failure(IllegalStateException("Buka Shift terlebih dahulu sebelum mencatat Kas Masuk/Keluar."))
            val now = System.currentTimeMillis()
            val dateKey = dateKeyFromMillis(now)
            val ts = Timestamp(Date(now))
            val id = "kas_${now}_${UUID.randomUUID().toString().replace("-", "").take(6)}"
            val movement = ShiftCashMovementEntity(
                id = id,
                shiftId = shiftRow.id,
                dateKey = dateKey,
                monthKey = dateKey.take(7),
                type = type.name,
                category = category.trim().take(60),
                amount = amount,
                notes = notes.trim().take(300),
                staffId = actor.staffId,
                staffName = actor.fullName.take(100),
                shiftNumber = shiftRow.shiftNumber,
                recordedAtMillis = now,
                createdAt = ts,
                updatedAt = ts
            )
            dao.upsertShiftCashMovements(listOf(movement.toLocalRow(uid, pendingSync = true)))

            val curShift = shiftRow.toDomain()
            val updatedShift = if (type == CashMovementType.MASUK) {
                curShift.copy(cashInTotal = curShift.cashInTotal + amount, updatedAt = ts)
            } else {
                curShift.copy(cashOutTotal = curShift.cashOutTotal + amount, updatedAt = ts)
            }.let { s -> s.copy(expectedCash = s.kasSeharusnya) }
            dao.upsertShiftSessions(listOf(updatedShift.toLocalRow(uid, pendingSync = true)))

            // Sync Kas Keluar directly into DailyCashLedgerEntity so Finance & Recap match automatically
            if (type == CashMovementType.KELUAR) {
                val existingLedger = dao.getDailyCashByDate(uid, dateKey)
                val base = existingLedger?.toDomain() ?: DailyCashLedgerEntity(
                    id = dateKey,
                    dateKey = dateKey,
                    monthKey = dateKey.take(7),
                    recordedBy = actor.staffId.take(40),
                    createdAt = ts,
                    updatedAt = ts
                )
                val catLower = category.lowercase(Locale.ROOT)
                val updatedLedger = when {
                    catLower.contains("fee") || catLower.contains("komisi") -> base.copy(expenseFee = base.expenseFee + amount, updatedAt = ts)
                    catLower.contains("bahan") -> base.copy(expenseBahan = base.expenseBahan + amount, updatedAt = ts)
                    else -> base.copy(expenseLainnya = base.expenseLainnya + amount, updatedAt = ts)
                }
                dao.upsertDailyCashLedgers(listOf(updatedLedger.toLocalRow(uid, pendingSync = true)))
            }

            recordAudit(uid, actor, "SHIFT_CASH_${type.name}", "CASH_MOVEMENT", id, "${type.label} [$category] Rp$amount: $notes")
            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(movement)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Void Transaction with PIN & Auto Stock Restoration (FR-K7) ---

    suspend fun voidPosTransaction(
        userId: String,
        actor: StaffAccountEntity,
        txId: String,
        pin: String,
        reason: String
    ): Result<PosTransactionEntity> = withContext(Dispatchers.IO) {
        if (reason.trim().isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Alasan void wajib diisi."))
        }
        try {
            val uid = requireUserId()
            val settings = dao.getPosSettingsSnapshot(uid)?.toDomain() ?: defaultSettings()
            if (hashPin(pin) != settings.managementPinHash) {
                return@withContext Result.failure(IllegalArgumentException("PIN Manajemen salah. Void dibatalkan."))
            }

            val txRow = dao.getPosTransactionById(uid, txId)
                ?: return@withContext Result.failure(IllegalArgumentException("Transaksi tidak ditemukan."))
            val tx = txRow.toDomain()
            if (tx.statusEnum() == PosOrderStatus.VOID) {
                return@withContext Result.failure(IllegalStateException("Transaksi ini sudah di-void."))
            }

            val now = System.currentTimeMillis()
            val ts = Timestamp(Date(now))
            val voidedTx = tx.copy(
                status = PosOrderStatus.VOID.name,
                voidReason = reason.trim().take(300),
                voidedBy = "${actor.staffId} (${actor.fullName})".take(60),
                voidedAtMillis = now,
                updatedAt = ts
            )
            dao.upsertPosTransactions(listOf(voidedTx.toLocalRow(uid, pendingSync = true)))

            // 1. Restore Ingredients
            val allIngredients = dao.getIngredientsSnapshot(uid).map { it.toDomain() }.associateBy { it.id }.toMutableMap()
            val allRecipes = dao.getMenuRecipesSnapshot(uid).map { it.toDomain() }.groupBy { it.menuId }
            val restoreMap = mutableMapOf<String, Double>()
            for (item in tx.parsedItems()) {
                if (item.businessUnitEnum() == BusinessUnit.BAR) {
                    for (rec in allRecipes[item.menuId].orEmpty()) {
                        restoreMap[rec.ingredientId] = (restoreMap[rec.ingredientId] ?: 0.0) + (rec.dosage * item.qty)
                    }
                }
            }
            val updatedIngRows = mutableListOf<com.example.data.local.LocalIngredientRow>()
            val mutationRows = mutableListOf<com.example.data.local.LocalStockMutationRow>()
            for ((ingId, restoreQty) in restoreMap) {
                val ing = allIngredients[ingId] ?: continue
                val afterQty = ing.stockQty + restoreQty
                val updatedIng = ing.copy(stockQty = afterQty, updatedAt = ts)
                updatedIngRows += updatedIng.toLocalRow(uid, pendingSync = true)
                mutationRows += StockMutationEntity(
                    id = "mut_void_${txId}_${ingId}",
                    ingredientId = ing.id,
                    ingredientName = ing.name,
                    unit = ing.unit,
                    type = StockMutationType.VOID.name,
                    qtyDelta = restoreQty,
                    stockBefore = ing.stockQty,
                    stockAfter = afterQty,
                    unitCostSnapshot = ing.costPerUnit,
                    totalCostValue = (restoreQty * ing.costPerUnit).roundToLong(),
                    referenceId = tx.receiptNo,
                    notes = "Void ${tx.receiptNo}: ${reason.trim()}",
                    actorName = actor.fullName,
                    createdAtMillis = now,
                    createdAt = ts,
                    updatedAt = ts
                ).toLocalRow(uid, pendingSync = true)
            }
            if (updatedIngRows.isNotEmpty()) dao.upsertIngredients(updatedIngRows)
            if (mutationRows.isNotEmpty()) dao.upsertStockMutations(mutationRows)

            // 2. If original shift is still OPEN, adjust drawer totals (closed shifts stay locked per FR-K1/Section 8!)
            val origShift = dao.getShiftSessionById(uid, tx.shiftId)?.toDomain()
            val payments = tx.parsedPayments()
            if (origShift != null && origShift.isOpen) {
                val cashPaidOrig = payments.filter { it.shiftId == origShift.id && it.method == PosPaymentMethod.CASH.name && tx.statusEnum() == PosOrderStatus.LUNAS }.sumOf { it.amount }
                val qrisPaidOrig = payments.filter { it.shiftId == origShift.id && it.method == PosPaymentMethod.QRIS.name }.sumOf { it.amount }
                val debitPaidOrig = payments.filter { it.shiftId == origShift.id && it.method == PosPaymentMethod.DEBIT.name }.sumOf { it.amount }
                val onlinePaidOrig = payments.filter { it.shiftId == origShift.id && it.method == PosPaymentMethod.ONLINE.name }.sumOf { it.amount }
                val updatedShift = origShift.copy(
                    cashSalesTotal = (origShift.cashSalesTotal - cashPaidOrig).coerceAtLeast(0L),
                    qrisSalesTotal = (origShift.qrisSalesTotal - qrisPaidOrig).coerceAtLeast(0L),
                    debitSalesTotal = (origShift.debitSalesTotal - debitPaidOrig).coerceAtLeast(0L),
                    onlineSalesTotal = (origShift.onlineSalesTotal - onlinePaidOrig).coerceAtLeast(0L),
                    bonCreatedTotal = (origShift.bonCreatedTotal - tx.remainingBon).coerceAtLeast(0L),
                    updatedAt = ts
                ).let { it.copy(expectedCash = it.kasSeharusnya) }
                dao.upsertShiftSessions(listOf(updatedShift.toLocalRow(uid, pendingSync = true)))
            }

            // 3. Reverse paid revenue from DailyCashLedger
            if (payments.isNotEmpty()) {
                applyPaidRevenueToLedgerAndMenuSales(uid, actor, tx.dateKey, tx, payments, deltaSign = -1, now = now)
            }

            recordAudit(uid, actor, "POS_VOID", "POS_TRANSACTION", txId, "VOID ${tx.receiptNo} (Rp${tx.total}): $reason")
            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(voidedTx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Warehouse Ingredients, Stok Masuk, Opname, Resep (Section 6) ---

    suspend fun saveIngredient(
        userId: String,
        actor: StaffAccountEntity,
        ingredient: IngredientEntity
    ): Result<IngredientEntity> = withContext(Dispatchers.IO) {
        val cleanName = ingredient.name.trim().take(120)
        if (cleanName.isBlank()) return@withContext Result.failure(IllegalArgumentException("Nama bahan wajib diisi."))
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val ts = Timestamp(Date(now))
            val id = ingredient.id.ifBlank {
                "ing_${cleanName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_').take(36)}_${now % 1000}"
            }
            val existing = dao.getIngredientById(uid, id)
            val safePackSize = ingredient.packSizeQty.coerceAtLeast(1.0)
            val computedUnitCost = if (ingredient.costPerUnit > 0.0) ingredient.costPerUnit
            else ingredient.packPrice.toDouble() / safePackSize
            val clean = ingredient.copy(
                id = id,
                name = cleanName,
                packSizeQty = safePackSize,
                costPerUnit = computedUnitCost,
                stockQty = ingredient.stockQty.coerceAtLeast(0.0),
                minStockQty = ingredient.minStockQty.coerceAtLeast(0.0),
                cupDose = ingredient.cupDose.coerceAtLeast(0.0),
                createdAt = Timestamp(Date(existing?.createdAtMillis ?: now)),
                updatedAt = ts
            )
            dao.upsertIngredients(listOf(clean.toLocalRow(uid, pendingSync = true)))
            recordAudit(uid, actor, if (existing == null) "INGREDIENT_CREATE" else "INGREDIENT_UPDATE", "INGREDIENT", id, "Bahan $cleanName (${clean.unit}) stok ${clean.stockQty}")
            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(clean)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordIngredientStockIn(
        userId: String,
        actor: StaffAccountEntity,
        ingredientId: String,
        supplierName: String,
        addedQty: Double,
        totalPrice: Long,
        notes: String
    ): Result<IngredientEntity> = withContext(Dispatchers.IO) {
        if (addedQty <= 0.0) return@withContext Result.failure(IllegalArgumentException("Jumlah stok masuk harus > 0."))
        try {
            val uid = requireUserId()
            val existingRow = dao.getIngredientById(uid, ingredientId)
                ?: return@withContext Result.failure(IllegalArgumentException("Bahan tidak ditemukan."))
            val existing = existingRow.toDomain()
            val now = System.currentTimeMillis()
            val ts = Timestamp(Date(now))
            val newCostPerUnit = PosOperationsCalculator.computeWeightedAverageCost(
                currentStockQty = existing.stockQty,
                currentCostPerUnit = existing.costPerUnit,
                addedQty = addedQty,
                addedTotalPrice = totalPrice
            )
            val newStock = existing.stockQty + addedQty
            val updated = existing.copy(
                stockQty = newStock,
                costPerUnit = newCostPerUnit,
                updatedAt = ts
            )
            val mut = StockMutationEntity(
                id = "mut_in_${now}_${ingredientId.take(12)}",
                ingredientId = existing.id,
                ingredientName = existing.name,
                unit = existing.unit,
                type = StockMutationType.MASUK.name,
                qtyDelta = addedQty,
                stockBefore = existing.stockQty,
                stockAfter = newStock,
                unitCostSnapshot = newCostPerUnit,
                totalCostValue = totalPrice.coerceAtLeast(0L),
                supplierName = supplierName.trim().take(120),
                referenceId = "STOK_MASUK",
                notes = notes.trim().take(300),
                actorName = actor.fullName,
                createdAtMillis = now,
                createdAt = ts,
                updatedAt = ts
            )
            dao.upsertIngredients(listOf(updated.toLocalRow(uid, pendingSync = true)))
            dao.upsertStockMutations(listOf(mut.toLocalRow(uid, pendingSync = true)))
            recordAudit(
                uid, actor, "INGREDIENT_STOCK_IN", "INGREDIENT", ingredientId,
                "Stok masuk ${existing.name} +${addedQty} ${existing.unit} (Rp$totalPrice, rata-rata baru Rp${"%.2f".format(newCostPerUnit)}/${existing.unit})"
            )
            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordIngredientOpname(
        userId: String,
        actor: StaffAccountEntity,
        ingredientId: String,
        physicalQty: Double,
        applyAdjustment: Boolean,
        notes: String
    ): Result<StockMutationEntity> = withContext(Dispatchers.IO) {
        if (physicalQty < 0.0) return@withContext Result.failure(IllegalArgumentException("Stok fisik tidak boleh negatif."))
        try {
            val uid = requireUserId()
            val existingRow = dao.getIngredientById(uid, ingredientId)
                ?: return@withContext Result.failure(IllegalArgumentException("Bahan tidak ditemukan."))
            val existing = existingRow.toDomain()
            val now = System.currentTimeMillis()
            val ts = Timestamp(Date(now))
            val variance = physicalQty - existing.stockQty
            val varianceValue = (variance * existing.costPerUnit).roundToLong()

            if (applyAdjustment) {
                val updatedIng = existing.copy(stockQty = physicalQty, updatedAt = ts)
                dao.upsertIngredients(listOf(updatedIng.toLocalRow(uid, pendingSync = true)))
            }
            val mut = StockMutationEntity(
                id = "mut_op_${now}_${ingredientId.take(12)}",
                ingredientId = existing.id,
                ingredientName = existing.name,
                unit = existing.unit,
                type = StockMutationType.OPNAME.name,
                qtyDelta = variance,
                stockBefore = existing.stockQty,
                stockAfter = if (applyAdjustment) physicalQty else existing.stockQty,
                unitCostSnapshot = existing.costPerUnit,
                totalCostValue = varianceValue,
                referenceId = "OPNAME",
                notes = notes.trim().ifBlank { "Opname fisik: ${physicalQty} ${existing.unit}" }.take(300),
                actorName = actor.fullName,
                createdAtMillis = now,
                createdAt = ts,
                updatedAt = ts
            )
            dao.upsertStockMutations(listOf(mut.toLocalRow(uid, pendingSync = true)))
            recordAudit(
                uid, actor, "INGREDIENT_OPNAME", "INGREDIENT", ingredientId,
                "Opname ${existing.name}: Sistem ${existing.stockQty}, Fisik $physicalQty, Selisih $variance ${existing.unit} (Rp$varianceValue)"
            )
            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(mut)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Menu, Barang (Bar/Billiard/GOR), BOM Resep, Settings (FR-B1, Page 5) ---

    suspend fun saveMasterMenuAndRecipes(
        userId: String,
        actor: StaffAccountEntity,
        menu: MasterMenuItemEntity,
        recipeLines: List<MenuRecipeLineEntity>
    ): Result<MasterMenuItemEntity> = withContext(Dispatchers.IO) {
        val cleanName = menu.name.trim().take(100)
        if (cleanName.isBlank()) return@withContext Result.failure(IllegalArgumentException("Nama barang/menu wajib diisi."))
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val ts = Timestamp(Date(now))
            val id = menu.id.ifBlank {
                "menu_${cleanName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_').take(36)}_${now % 1000}"
            }
            val existing = dao.getMasterMenuSnapshot(uid).firstOrNull { it.id == id }
            val unit = BusinessUnit.fromRaw(menu.resolvedBusinessUnit())
            val resolvedSegment = when (unit) {
                BusinessUnit.BILLIARD -> MenuSegment.BILLIARD.name
                BusinessUnit.GOR -> MenuSegment.GOR.name
                BusinessUnit.BAR -> if (menu.posCategory.equals("Tambahan", true)) MenuSegment.TAMBAHAN.name else MenuSegment.MINUMAN.name
            }
            val cleanMenu = menu.copy(
                id = id,
                name = cleanName,
                segment = resolvedSegment,
                businessUnit = unit.name,
                posCategory = when (unit) {
                    BusinessUnit.BILLIARD -> "Billiard"
                    BusinessUnit.GOR -> "GOR"
                    BusinessUnit.BAR -> if (menu.posCategory.equals("Tambahan", true)) "Tambahan" else "Minuman"
                },
                price = menu.price.coerceAtLeast(0L),
                manualHpp = menu.manualHpp.coerceAtLeast(0L),
                everSold = existing?.everSold ?: menu.everSold,
                createdAt = Timestamp(Date(existing?.createdAtMillis ?: now)),
                updatedAt = ts
            )
            dao.upsertMasterMenu(listOf(cleanMenu.toLocalRow(uid, pendingSync = true)))

            // Replace BOM recipes in Room + Firestore
            val oldRecipes = dao.getMenuRecipesSnapshot(uid).filter { it.menuId == id }
            dao.deleteRecipesForMenu(uid, id)
            val cleanRecipes = if (unit == BusinessUnit.BAR) {
                recipeLines.filter { it.dosage > 0.0 }.map {
                    it.copy(
                        id = "${id}__${it.ingredientId}",
                        menuId = id,
                        menuName = cleanName,
                        createdAt = ts,
                        updatedAt = ts
                    )
                }
            } else emptyList()
            if (cleanRecipes.isNotEmpty()) {
                dao.upsertMenuRecipes(cleanRecipes.map { it.toLocalRow(uid, pendingSync = true) })
            }
            if (networkMonitor.isCurrentlyOnline()) {
                val newIds = cleanRecipes.map { it.id }.toSet()
                oldRecipes.filter { it.id !in newIds }.forEach { old ->
                    runCatching { userRoot(uid).collection("menu_recipes").document(old.id).delete().await() }
                }
                syncPendingPosToCloud(uid)
            }
            recordAudit(
                uid, actor, "MENU_MASTER_SAVE", "MASTER_MENU", id,
                "Simpan ${cleanMenu.name} [${unit.label}] Rp${cleanMenu.price}, aktif=${cleanMenu.active}, resep=${cleanRecipes.size} bahan"
            )
            Result.success(cleanMenu)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleMasterMenuActive(
        userId: String,
        actor: StaffAccountEntity,
        menuId: String,
        active: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val row = dao.getMasterMenuSnapshot(uid).firstOrNull { it.id == menuId }
                ?: return@withContext Result.failure(IllegalArgumentException("Barang tidak ditemukan."))
            val now = System.currentTimeMillis()
            val updated = row.copy(active = active, updatedAtMillis = now, pendingSync = true)
            dao.upsertMasterMenu(listOf(updated))
            recordAudit(uid, actor, "MENU_ACTIVE_TOGGLE", "MASTER_MENU", menuId, "${row.name} di-${if (active) "aktifkan" else "nonaktifkan"}")
            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun savePosSettings(
        userId: String,
        actor: StaffAccountEntity,
        settings: StorePosSettingsEntity,
        newManagementPin: String? = null
    ): Result<StorePosSettingsEntity> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val ts = Timestamp(Date(now))
            val existing = dao.getPosSettingsSnapshot(uid)?.toDomain() ?: defaultSettings()
            val pinHash = if (!newManagementPin.isNullOrBlank()) {
                require(newManagementPin.trim().length >= 4) { "PIN Manajemen minimal 4 digit." }
                hashPin(newManagementPin)
            } else {
                existing.managementPinHash.ifBlank { hashPin("2026") }
            }
            val clean = settings.copy(
                id = "pos_settings",
                managementPinHash = pinHash,
                updatedBy = actor.staffId.take(60),
                createdAt = existing.createdAt ?: ts,
                updatedAt = ts
            )
            dao.upsertPosSettings(clean.toLocalRow(uid, pendingSync = true))
            recordAudit(
                uid, actor, "POS_SETTINGS_UPDATE", "POS_SETTINGS", "pos_settings",
                "Update pengaturan POS (Shift1/2=Rp${clean.shift12Allowance}, Shift3=Rp${clean.shift3Allowance}, BlockOOS=${clean.blockOutOfStock})"
            )
            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(clean)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Stock Opname Batch & Pengajuan Pembelian Workflow (FR-S1..S4) ---

    suspend fun submitIngredientStockOpname(
        userId: String,
        actor: StaffAccountEntity,
        shiftId: String,
        shiftNumber: Int,
        countsByIngredientId: Map<String, Double>,
        notes: String
    ): Result<Pair<IngredientStockOpnameRecord, PurchaseRequisitionEntity?>> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val allIngredients = dao.getIngredientsSnapshot(uid)
                .map { it.toDomain() }
                .filter { it.active }
            if (allIngredients.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Daftar bahan baku masih kosong."))
            }
            val now = System.currentTimeMillis()
            val dateKey = dateKeyFromMillis(now)
            val ts = Timestamp(Date(now))
            val soId = "so_${now}_${UUID.randomUUID().toString().replace("-", "").take(6)}"
            val safeShiftNumber = shiftNumber.coerceIn(1, 3)

            val opnameItems = mutableListOf<IngredientStockOpnameItem>()
            val updatedIngRows = mutableListOf<com.example.data.local.LocalIngredientRow>()
            val mutationRows = mutableListOf<com.example.data.local.LocalStockMutationRow>()
            val ingById = allIngredients.associateBy { it.id }

            for (ing in allIngredients) {
                val physical = (countsByIngredientId[ing.id] ?: ing.stockQty).coerceAtLeast(0.0)
                val variance = physical - ing.stockQty
                val isBelow = PosOperationsCalculator.evaluateIngredientOpnameBelowStandard(
                    physicalQty = physical,
                    minStockQty = ing.minStockQty
                )
                opnameItems += IngredientStockOpnameItem(
                    ingredientId = ing.id,
                    ingredientName = ing.name,
                    unit = ing.unit,
                    systemStockQty = ing.stockQty,
                    physicalStockQty = physical,
                    minStockQty = ing.minStockQty,
                    varianceQty = variance,
                    belowStandard = isBelow
                )

                if (abs(variance) > 0.0001) {
                    val updatedIng = ing.copy(stockQty = physical, updatedAt = ts)
                    updatedIngRows += updatedIng.toLocalRow(uid, pendingSync = true)
                    mutationRows += StockMutationEntity(
                        id = "mut_${soId}_${ing.id.take(12)}",
                        ingredientId = ing.id,
                        ingredientName = ing.name,
                        unit = ing.unit,
                        type = StockMutationType.OPNAME.name,
                        qtyDelta = variance,
                        stockBefore = ing.stockQty,
                        stockAfter = physical,
                        unitCostSnapshot = ing.costPerUnit,
                        totalCostValue = (variance * ing.costPerUnit).roundToLong(),
                        referenceId = soId,
                        notes = "Stock Opname Shift $safeShiftNumber (${actor.fullName}): fisik ${PosOperationsCalculator.formatQtyPlain(physical)} ${ing.unit}",
                        actorName = actor.fullName,
                        createdAtMillis = now,
                        createdAt = ts,
                        updatedAt = ts
                    ).toLocalRow(uid, pendingSync = true)
                }
            }

            if (updatedIngRows.isNotEmpty()) dao.upsertIngredients(updatedIngRows)
            if (mutationRows.isNotEmpty()) dao.upsertStockMutations(mutationRows)

            val belowItems = opnameItems.filter { it.belowStandard }
            val record = IngredientStockOpnameRecord(
                id = soId,
                shiftId = shiftId.take(128),
                shiftNumber = safeShiftNumber,
                dateKey = dateKey,
                monthKey = dateKey.take(7),
                staffId = actor.staffId.take(40),
                staffName = actor.fullName.take(100),
                staffRole = actor.role,
                totalItems = opnameItems.size,
                belowStandardCount = belowItems.size,
                itemsJson = PosOperationsCalculator.encodeOpnameItemsJson(opnameItems),
                notes = notes.trim().take(400),
                createdAtMillis = now,
                createdAt = ts,
                updatedAt = ts
            )
            dao.upsertIngredientOpnames(listOf(record.toLocalRow(uid, pendingSync = true)))

            recordAudit(
                uid, actor, "INGREDIENT_OPNAME_BATCH", "STOCK_OPNAME", soId,
                "Stock Opname Shift $safeShiftNumber oleh ${actor.fullName}: ${opnameItems.size} bahan diperiksa, ${belowItems.size} di bawah standar"
            )

            var resultingDraft: PurchaseRequisitionEntity? = null
            if (belowItems.isNotEmpty()) {
                val autoItems = belowItems.mapNotNull { item ->
                    ingById[item.ingredientId]?.let { ing ->
                        PosOperationsCalculator.buildAutoRequisitionItem(ing, item.physicalStockQty)
                    }
                }
                val existingDraft = dao.getPurchaseRequisitionsSnapshot(uid)
                    .firstOrNull { it.status == RequisitionStatus.DRAFT.name }
                    ?.toDomain()
                val roleLabel = actor.roleEnum().label
                val soSourceSummary = "Stock Opname Shift $safeShiftNumber oleh $roleLabel"

                resultingDraft = if (existingDraft != null) {
                    val merged = PosOperationsCalculator.mergeDraftRequisitionItems(
                        existingItems = existingDraft.parsedItems(),
                        incomingBelowStandard = autoItems
                    )
                    existingDraft.copy(
                        sourceType = "STOCK_OPNAME",
                        sourceSoId = soId,
                        sourceSummary = "Draft otomatis dari Stock Opname Shift $safeShiftNumber",
                        reason = PosOperationsCalculator.buildDefaultRequisitionReason(merged, soSourceSummary),
                        itemsJson = PosOperationsCalculator.encodeRequisitionItemsJson(merged),
                        totalEstimatedCost = PosOperationsCalculator.computeRequisitionEstimatedTotal(merged, RequisitionStatus.DRAFT),
                        updatedAtMillis = now,
                        updatedAt = ts
                    )
                } else {
                    PurchaseRequisitionEntity(
                        id = "req_${now}_${UUID.randomUUID().toString().replace("-", "").take(6)}",
                        requestNumber = "DRAFT",
                        status = RequisitionStatus.DRAFT.name,
                        sourceType = "STOCK_OPNAME",
                        sourceSoId = soId,
                        sourceSummary = "Draft otomatis dari Stock Opname Shift $safeShiftNumber",
                        reason = PosOperationsCalculator.buildDefaultRequisitionReason(autoItems, soSourceSummary),
                        itemsJson = PosOperationsCalculator.encodeRequisitionItemsJson(autoItems),
                        totalEstimatedCost = PosOperationsCalculator.computeRequisitionEstimatedTotal(autoItems, RequisitionStatus.DRAFT),
                        createdByStaffId = actor.staffId.take(40),
                        createdByName = actor.fullName.take(100),
                        createdAtMillis = now,
                        updatedAtMillis = now,
                        createdAt = ts,
                        updatedAt = ts
                    )
                }
                dao.upsertPurchaseRequisitions(listOf(resultingDraft.toLocalRow(uid, pendingSync = true)))
                recordAudit(
                    uid, actor, "REQUISITION_AUTO_DRAFT", "PURCHASE_REQUISITION", resultingDraft.id,
                    "Draft pengajuan otomatis dari SO (${belowItems.size} bahan di bawah standar, estimasi Rp${resultingDraft.totalEstimatedCost})"
                )
            }

            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(record to resultingDraft)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveRequisitionDraft(
        userId: String,
        actor: StaffAccountEntity,
        reqId: String?,
        updatedItems: List<PurchaseRequisitionItem>,
        reasonNote: String? = null
    ): Result<PurchaseRequisitionEntity> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val ts = Timestamp(Date(now))
            val sanitizedItems = updatedItems.map { item ->
                val qty = item.requestedPackQty.coerceAtLeast(1)
                item.copy(requestedPackQty = qty, approvedPackQty = qty)
            }
            val totalEst = PosOperationsCalculator.computeRequisitionEstimatedTotal(sanitizedItems, RequisitionStatus.DRAFT)
            val existing = if (!reqId.isNullOrBlank()) {
                dao.getPurchaseRequisitionById(uid, reqId)?.toDomain()
            } else {
                dao.getPurchaseRequisitionsSnapshot(uid)
                    .firstOrNull { it.status == RequisitionStatus.DRAFT.name }
                    ?.toDomain()
            }

            if (existing != null && existing.statusEnum() != RequisitionStatus.DRAFT) {
                return@withContext Result.failure(IllegalStateException("Hanya pengajuan berstatus Draft yang bisa diubah oleh Gudang."))
            }

            val updated = if (existing != null) {
                existing.copy(
                    itemsJson = PosOperationsCalculator.encodeRequisitionItemsJson(sanitizedItems),
                    totalEstimatedCost = totalEst,
                    reason = reasonNote?.trim()?.take(500) ?: existing.reason,
                    updatedAtMillis = now,
                    updatedAt = ts
                )
            } else {
                PurchaseRequisitionEntity(
                    id = "req_${now}_${UUID.randomUUID().toString().replace("-", "").take(6)}",
                    requestNumber = "DRAFT",
                    status = RequisitionStatus.DRAFT.name,
                    sourceType = "MANUAL",
                    sourceSoId = "",
                    sourceSummary = "Draft pengajuan manual dari POS Gudang",
                    reason = reasonNote?.trim()?.take(500)
                        ?: "Pengajuan pembelian manual oleh ${actor.fullName} (Gudang).",
                    itemsJson = PosOperationsCalculator.encodeRequisitionItemsJson(sanitizedItems),
                    totalEstimatedCost = totalEst,
                    createdByStaffId = actor.staffId.take(40),
                    createdByName = actor.fullName.take(100),
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    createdAt = ts,
                    updatedAt = ts
                )
            }

            dao.upsertPurchaseRequisitions(listOf(updated.toLocalRow(uid, pendingSync = true)))
            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitRequisitionToManagement(
        userId: String,
        actor: StaffAccountEntity,
        reqId: String,
        reason: String
    ): Result<PurchaseRequisitionEntity> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val existing = dao.getPurchaseRequisitionById(uid, reqId)?.toDomain()
                ?: return@withContext Result.failure(IllegalArgumentException("Draft pengajuan tidak ditemukan."))
            if (existing.statusEnum() != RequisitionStatus.DRAFT) {
                return@withContext Result.failure(IllegalStateException("Pengajuan ini sudah dikirim ke Manajemen."))
            }
            val items = existing.parsedItems()
            if (items.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Tambahkan minimal 1 barang sebelum mengajukan ke Manajemen."))
            }
            val allReqs = dao.getPurchaseRequisitionsSnapshot(uid)
            val maxNum = allReqs.mapNotNull { row ->
                Regex("^#?(\\d+)$").find(row.requestNumber.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
            }.maxOrNull() ?: 0
            val nextNumber = String.format(Locale.US, "#%02d", maxNum + 1)

            val now = System.currentTimeMillis()
            val ts = Timestamp(Date(now))
            val normalizedItems = items.map { it.copy(approvedPackQty = it.requestedPackQty.coerceAtLeast(1)) }
            val updated = existing.copy(
                requestNumber = nextNumber,
                status = RequisitionStatus.DIAJUKAN.name,
                reason = reason.trim().ifBlank { existing.reason }.take(500),
                itemsJson = PosOperationsCalculator.encodeRequisitionItemsJson(normalizedItems),
                totalEstimatedCost = PosOperationsCalculator.computeRequisitionEstimatedTotal(normalizedItems, RequisitionStatus.DIAJUKAN),
                submittedByStaffId = actor.staffId.take(40),
                submittedByName = actor.fullName.take(100),
                submittedAtMillis = now,
                updatedAtMillis = now,
                updatedAt = ts
            )
            dao.upsertPurchaseRequisitions(listOf(updated.toLocalRow(uid, pendingSync = true)))
            recordAudit(
                uid, actor, "REQUISITION_SUBMIT", "PURCHASE_REQUISITION", reqId,
                "Gudang mengajukan pembelian $nextNumber (${normalizedItems.size} item, estimasi Rp${updated.totalEstimatedCost})"
            )
            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun decidePurchaseRequisition(
        userId: String,
        actor: StaffAccountEntity,
        reqId: String,
        approve: Boolean,
        adjustedItems: List<PurchaseRequisitionItem>? = null,
        decisionNote: String = ""
    ): Result<PurchaseRequisitionEntity> = withContext(Dispatchers.IO) {
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            return@withContext Result.failure(IllegalAccessException("Hanya Manajemen yang berhak menyetujui atau menolak pengajuan."))
        }
        val cleanNote = decisionNote.trim().take(500)
        if (!approve && cleanNote.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Alasan penolakan wajib diisi."))
        }
        try {
            val uid = requireUserId()
            val existing = dao.getPurchaseRequisitionById(uid, reqId)?.toDomain()
                ?: return@withContext Result.failure(IllegalArgumentException("Pengajuan pembelian tidak ditemukan."))
            if (existing.statusEnum() != RequisitionStatus.DIAJUKAN) {
                return@withContext Result.failure(IllegalStateException("Pengajuan ${existing.requestNumber} sudah diproses sebelumnya."))
            }

            val now = System.currentTimeMillis()
            val ts = Timestamp(Date(now))
            val finalStatus = if (approve) RequisitionStatus.DISETUJUI else RequisitionStatus.DITOLAK
            val finalItems = if (approve && !adjustedItems.isNullOrEmpty()) {
                adjustedItems.map { item ->
                    val safeApproved = item.approvedPackQty.coerceAtLeast(1)
                    item.copy(
                        approvedPackQty = safeApproved,
                        qtyAdjustedByManagement = item.qtyAdjustedByManagement || (safeApproved != item.requestedPackQty)
                    )
                }
            } else {
                existing.parsedItems()
            }
            val totalEst = PosOperationsCalculator.computeRequisitionEstimatedTotal(finalItems, finalStatus)
            val updated = existing.copy(
                status = finalStatus.name,
                itemsJson = PosOperationsCalculator.encodeRequisitionItemsJson(finalItems),
                totalEstimatedCost = totalEst,
                decidedByStaffId = actor.staffId.take(40),
                decidedByName = actor.fullName.take(100),
                decidedAtMillis = now,
                decisionNote = cleanNote,
                updatedAtMillis = now,
                updatedAt = ts
            )
            dao.upsertPurchaseRequisitions(listOf(updated.toLocalRow(uid, pendingSync = true)))
            recordAudit(
                uid,
                actor,
                if (approve) "REQUISITION_APPROVE" else "REQUISITION_REJECT",
                "PURCHASE_REQUISITION",
                reqId,
                if (approve) {
                    "Manajemen menyetujui ${existing.requestNumber} (estimasi Rp$totalEst)"
                } else {
                    "Manajemen menolak ${existing.requestNumber}: $cleanNote"
                }
            )
            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun receiveApprovedRequisitionStock(
        userId: String,
        actor: StaffAccountEntity,
        reqId: String,
        receivedInputs: List<PosOperationsCalculator.ReceivedRequisitionInput>,
        supplierName: String,
        receiptNotes: String
    ): Result<PurchaseRequisitionEntity> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUserId()
            val existing = dao.getPurchaseRequisitionById(uid, reqId)?.toDomain()
                ?: return@withContext Result.failure(IllegalArgumentException("Pengajuan pembelian tidak ditemukan."))
            if (existing.statusEnum() != RequisitionStatus.DISETUJUI) {
                return@withContext Result.failure(IllegalStateException("Hanya pengajuan berstatus Disetujui yang dapat dicatat sebagai Stok Masuk."))
            }
            val inputByIngId = receivedInputs.associateBy { it.ingredientId }
            val existingItems = existing.parsedItems()
            if (existingItems.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Daftar barang pada pengajuan kosong."))
            }

            val now = System.currentTimeMillis()
            val dateKey = dateKeyFromMillis(now)
            val ts = Timestamp(Date(now))
            val cleanSupplier = supplierName.trim().ifBlank { "Supplier Bahan Baku" }.take(120)
            val cleanNotes = receiptNotes.trim().take(400)

            val updatedIngRows = mutableListOf<com.example.data.local.LocalIngredientRow>()
            val mutationRows = mutableListOf<com.example.data.local.LocalStockMutationRow>()
            val updatedReqItems = mutableListOf<PurchaseRequisitionItem>()
            var totalActualCost = 0L

            for (item in existingItems) {
                val input = inputByIngId[item.ingredientId]
                val actualQty = (input?.actualBaseQty ?: item.activeBaseQty(RequisitionStatus.DISETUJUI)).coerceAtLeast(0.0)
                val actualCost = (input?.actualTotalCost ?: item.lineEstimatedTotal(RequisitionStatus.DISETUJUI)).coerceAtLeast(0L)
                totalActualCost += actualCost

                val ingRow = dao.getIngredientById(uid, item.ingredientId)
                if (ingRow != null && actualQty > 0.0) {
                    val ing = ingRow.toDomain()
                    val newCostPerUnit = PosOperationsCalculator.computeWeightedAverageCost(
                        currentStockQty = ing.stockQty,
                        currentCostPerUnit = ing.costPerUnit,
                        addedQty = actualQty,
                        addedTotalPrice = actualCost
                    )
                    val newStock = ing.stockQty + actualQty
                    val updatedIng = ing.copy(
                        stockQty = newStock,
                        costPerUnit = newCostPerUnit,
                        updatedAt = ts
                    )
                    updatedIngRows += updatedIng.toLocalRow(uid, pendingSync = true)
                    mutationRows += StockMutationEntity(
                        id = "mut_req_${now}_${ing.id.take(12)}",
                        ingredientId = ing.id,
                        ingredientName = ing.name,
                        unit = ing.unit,
                        type = StockMutationType.MASUK.name,
                        qtyDelta = actualQty,
                        stockBefore = ing.stockQty,
                        stockAfter = newStock,
                        unitCostSnapshot = newCostPerUnit,
                        totalCostValue = actualCost,
                        supplierName = cleanSupplier,
                        referenceId = existing.requestNumber,
                        notes = cleanNotes.ifBlank { "Stok masuk dari pengajuan ${existing.requestNumber}" }.take(400),
                        actorName = actor.fullName,
                        createdAtMillis = now,
                        createdAt = ts,
                        updatedAt = ts
                    ).toLocalRow(uid, pendingSync = true)
                }
                val packsReceived = if (item.packSizeQty > 0.0) {
                    kotlin.math.ceil(actualQty / item.packSizeQty).toInt().coerceAtLeast(1)
                } else {
                    item.activePackQty(RequisitionStatus.DISETUJUI)
                }
                updatedReqItems += item.copy(
                    receivedPackQty = packsReceived,
                    actualUnitQtyReceived = actualQty,
                    actualTotalPrice = actualCost
                )
            }

            if (updatedIngRows.isNotEmpty()) dao.upsertIngredients(updatedIngRows)
            if (mutationRows.isNotEmpty()) dao.upsertStockMutations(mutationRows)

            // Record Kas Keluar kategori "Bahan Baku" + update DailyCashLedger.expenseBahan (zero double-counting!)
            var kasId = ""
            if (totalActualCost > 0L) {
                kasId = "kas_req_${now}_${UUID.randomUUID().toString().replace("-", "").take(6)}"
                val openShift = dao.getShiftSessionsSnapshot(uid)
                    .firstOrNull { it.status.equals("OPEN", true) }
                    ?.toDomain()
                val movement = ShiftCashMovementEntity(
                    id = kasId,
                    shiftId = openShift?.id ?: "GUDANG_DIRECT",
                    dateKey = dateKey,
                    monthKey = dateKey.take(7),
                    type = CashMovementType.KELUAR.name,
                    category = "Bahan Baku",
                    amount = totalActualCost,
                    notes = "Pembelian ${existing.requestNumber} ($cleanSupplier)".take(300),
                    staffId = actor.staffId.take(40),
                    staffName = actor.fullName.take(100),
                    shiftNumber = openShift?.shiftNumber ?: 1,
                    recordedAtMillis = now,
                    createdAt = ts,
                    updatedAt = ts
                )
                dao.upsertShiftCashMovements(listOf(movement.toLocalRow(uid, pendingSync = true)))

                if (openShift != null) {
                    val updatedShift = openShift.copy(
                        cashOutTotal = openShift.cashOutTotal + totalActualCost,
                        updatedAt = ts
                    ).let { it.copy(expectedCash = it.kasSeharusnya) }
                    dao.upsertShiftSessions(listOf(updatedShift.toLocalRow(uid, pendingSync = true)))
                }

                val existingLedger = dao.getDailyCashByDate(uid, dateKey)
                val baseLedger = existingLedger?.toDomain() ?: DailyCashLedgerEntity(
                    id = dateKey,
                    dateKey = dateKey,
                    monthKey = dateKey.take(7),
                    recordedBy = actor.staffId.take(40),
                    createdAt = ts,
                    updatedAt = ts
                )
                val updatedLedger = baseLedger.copy(
                    expenseBahan = baseLedger.expenseBahan + totalActualCost,
                    updatedAt = ts
                )
                dao.upsertDailyCashLedgers(listOf(updatedLedger.toLocalRow(uid, pendingSync = true)))
            }

            val updatedReq = existing.copy(
                status = RequisitionStatus.BARANG_DITERIMA.name,
                itemsJson = PosOperationsCalculator.encodeRequisitionItemsJson(updatedReqItems),
                totalActualCost = totalActualCost,
                receivedByStaffId = actor.staffId.take(40),
                receivedByName = actor.fullName.take(100),
                receivedAtMillis = now,
                supplierName = cleanSupplier,
                receiptNotes = cleanNotes,
                cashMovementId = kasId,
                updatedAtMillis = now,
                updatedAt = ts
            )
            dao.upsertPurchaseRequisitions(listOf(updatedReq.toLocalRow(uid, pendingSync = true)))

            recordAudit(
                uid, actor, "REQUISITION_STOCK_RECEIVED", "PURCHASE_REQUISITION", reqId,
                "Barang datang ${existing.requestNumber} ($cleanSupplier): aktual Rp$totalActualCost masuk Kas Keluar Bahan Baku"
            )
            if (networkMonitor.isCurrentlyOnline()) syncPendingPosToCloud(uid)
            Result.success(updatedReq)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Ledger & Menu Sale Sync Helper ---

    private suspend fun applyPaidRevenueToLedgerAndMenuSales(
        uid: String,
        actor: StaffAccountEntity,
        dateKey: String,
        tx: PosTransactionEntity,
        paymentsToApply: List<PosPaymentRecord>,
        deltaSign: Int,
        now: Long
    ) {
        val ts = Timestamp(Date(now))
        val items = tx.parsedItems()
        val unitBreakdown = PosOperationsCalculator.computeUnitBreakdownForTx(tx, items)
        val totalTx = tx.total.coerceAtLeast(1L)

        val paidTotal = paymentsToApply.sumOf { it.amount }
        if (paidTotal <= 0L) return

        val cashPaid = paymentsToApply.filter { it.method == PosPaymentMethod.CASH.name }.sumOf { it.amount }
        val qrisPaid = paymentsToApply.filter { it.method == PosPaymentMethod.QRIS.name }.sumOf { it.amount }
        val debitPaid = paymentsToApply.filter { it.method == PosPaymentMethod.DEBIT.name }.sumOf { it.amount }
        val onlinePaid = paymentsToApply.filter { it.method == PosPaymentMethod.ONLINE.name }.sumOf { it.amount }
        val bankPaid = qrisPaid + debitPaid

        val paidRatio = paidTotal.toDouble() / totalTx.toDouble()
        val cashShare = cashPaid.toDouble() / paidTotal.toDouble()
        val bankShare = bankPaid.toDouble() / paidTotal.toDouble()
        val onlineShare = onlinePaid.toDouble() / paidTotal.toDouble()

        val barTotal = (unitBreakdown[BusinessUnit.BAR] ?: 0L).toDouble() * paidRatio
        val bilTotal = (unitBreakdown[BusinessUnit.BILLIARD] ?: 0L).toDouble() * paidRatio
        val gorTotal = (unitBreakdown[BusinessUnit.GOR] ?: 0L).toDouble() * paidRatio

        val dMinCash = (barTotal * cashShare).roundToLong() * deltaSign
        val dMinBank = (barTotal * bankShare).roundToLong() * deltaSign
        val dOnline = ((barTotal * onlineShare) + ((bilTotal + gorTotal) * onlineShare)).roundToLong() * deltaSign
        val dBilCash = (bilTotal * cashShare).roundToLong() * deltaSign
        val dBilBank = (bilTotal * bankShare).roundToLong() * deltaSign
        val dGorCash = (gorTotal * cashShare).roundToLong() * deltaSign
        val dGorBank = (gorTotal * bankShare).roundToLong() * deltaSign
        val dDebit = debitPaid * deltaSign

        val existingLedger = dao.getDailyCashByDate(uid, dateKey)
        val base = existingLedger?.toDomain() ?: DailyCashLedgerEntity(
            id = dateKey,
            dateKey = dateKey,
            monthKey = dateKey.take(7),
            notes = "Otomatis dari POS Terintegrasi",
            recordedBy = actor.staffId.take(40),
            createdAt = ts,
            updatedAt = ts
        )
        val updatedLedger = base.copy(
            onlineAmount = (base.onlineAmount + dOnline).coerceAtLeast(0L),
            minumanCash = (base.minumanCash + dMinCash).coerceAtLeast(0L),
            minumanBank = (base.minumanBank + dMinBank).coerceAtLeast(0L),
            billiardCash = (base.billiardCash + dBilCash).coerceAtLeast(0L),
            billiardBank = (base.billiardBank + dBilBank).coerceAtLeast(0L),
            gorCash = (base.gorCash + dGorCash).coerceAtLeast(0L),
            gorBank = (base.gorBank + dGorBank).coerceAtLeast(0L),
            debitTotal = (base.debitTotal + dDebit).coerceAtLeast(0L),
            updatedAt = ts
        )
        dao.upsertDailyCashLedgers(listOf(updatedLedger.toLocalRow(uid, pendingSync = true)))

        // Also update DailyMenuSale rows for non-online Cash/QRIS/Debit sales (so Rekap Menu matches)
        if (cashPaid + bankPaid > 0L && (tx.statusEnum() == PosOrderStatus.LUNAS || deltaSign < 0)) {
            val isMostlyCash = cashPaid >= bankPaid
            val existingDaySales = dao.getDailyMenuSalesByDate(uid, dateKey).associateBy { "${it.menuName}__${it.segment}" }.toMutableMap()
            val newMenuRows = mutableListOf<LocalDailyMenuSaleRow>()
            for (item in items) {
                val segName = when (item.businessUnitEnum()) {
                    BusinessUnit.BILLIARD -> MenuSegment.BILLIARD.name
                    BusinessUnit.GOR -> MenuSegment.GOR.name
                    BusinessUnit.BAR -> if (item.posCategory.equals("Tambahan", true)) MenuSegment.TAMBAHAN.name else MenuSegment.MINUMAN.name
                }
                val key = "${item.menuName}__${segName}"
                val cur = existingDaySales[key]?.toDomain()
                val addCash = if (isMostlyCash) item.qty * deltaSign else 0
                val addQris = if (!isMostlyCash) item.qty * deltaSign else 0
                val updatedSale = if (cur != null) {
                    cur.copy(
                        cashQty = (cur.cashQty + addCash).coerceAtLeast(0),
                        qrisQty = (cur.qrisQty + addQris).coerceAtLeast(0),
                        updatedAt = ts
                    )
                } else if (deltaSign > 0) {
                    com.example.data.model.DailyMenuSaleEntity(
                        id = "dms_${dateKey}_${item.menuId.ifBlank { item.menuName.take(12) }}_${now % 1000}",
                        dateKey = dateKey,
                        monthKey = dateKey.take(7),
                        menuName = item.menuName,
                        segment = segName,
                        unitPrice = item.unitPrice,
                        cashQty = addCash.coerceAtLeast(0),
                        qrisQty = addQris.coerceAtLeast(0),
                        cashierId = actor.staffId,
                        cashierName = actor.fullName,
                        createdAt = ts,
                        updatedAt = ts
                    )
                } else null
                if (updatedSale != null) {
                    val row = updatedSale.toLocalRow(uid, pendingSync = true)
                    existingDaySales[key] = row
                    newMenuRows += row
                }
            }
            if (newMenuRows.isNotEmpty()) dao.upsertDailyMenuSales(newMenuRows)
        }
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
        } catch (_: Exception) {
            false
        }
    }

    private fun dateKeyFromMillis(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

    // --- Firestore Document Maps (1:1 Parity with firestore.rules) ---

    private fun ingredientMap(i: IngredientEntity, createdTs: Timestamp, updatedTs: Timestamp): Map<String, Any> = mapOf(
        "name" to i.name.take(120),
        "unit" to i.unit.lowercase(Locale.US).take(10),
        "packSizeQty" to i.packSizeQty,
        "packPrice" to i.packPrice.coerceAtLeast(0L),
        "costPerUnit" to i.costPerUnit.coerceAtLeast(0.0),
        "stockQty" to i.stockQty,
        "minStockQty" to i.minStockQty.coerceAtLeast(0.0),
        "targetStockQty" to i.targetStockQty.coerceAtLeast(0.0),
        "cupDose" to i.cupDose.coerceAtLeast(0.0),
        "category" to i.category.take(60),
        "active" to i.active,
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun recipeMap(r: MenuRecipeLineEntity, createdTs: Timestamp, updatedTs: Timestamp): Map<String, Any> = mapOf(
        "menuId" to r.menuId.take(128),
        "menuName" to r.menuName.take(120),
        "ingredientId" to r.ingredientId.take(128),
        "ingredientName" to r.ingredientName.take(120),
        "ingredientUnit" to r.ingredientUnit.lowercase(Locale.US).take(10),
        "dosage" to r.dosage,
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun shiftMap(s: ShiftSessionEntity, createdTs: Timestamp, updatedTs: Timestamp): Map<String, Any> = buildMap {
        put("staffId", s.userId.take(40))
        put("userName", s.userName.take(100))
        put("userRole", s.userRole.take(30))
        put("shiftNumber", s.shiftNumber.coerceIn(1, 3))
        put("openedAtMillis", s.openedAtMillis)
        s.closedAtMillis?.let { put("closedAtMillis", it) }
        put("openingCash", s.openingCash.coerceAtLeast(0L))
        s.closingPhysicalCash?.let { put("closingPhysicalCash", it.coerceAtLeast(0L)) }
        put("expectedCash", s.expectedCash)
        put("cashVariance", s.cashVariance)
        put("cashSalesTotal", s.cashSalesTotal.coerceAtLeast(0L))
        put("qrisSalesTotal", s.qrisSalesTotal.coerceAtLeast(0L))
        put("debitSalesTotal", s.debitSalesTotal.coerceAtLeast(0L))
        put("onlineSalesTotal", s.onlineSalesTotal.coerceAtLeast(0L))
        put("bonCreatedTotal", s.bonCreatedTotal.coerceAtLeast(0L))
        put("bonCashCollectedTotal", s.bonCashCollectedTotal.coerceAtLeast(0L))
        put("bonNonCashCollectedTotal", s.bonNonCashCollectedTotal.coerceAtLeast(0L))
        put("cashInTotal", s.cashInTotal.coerceAtLeast(0L))
        put("cashOutTotal", s.cashOutTotal.coerceAtLeast(0L))
        put("transactionCount", s.transactionCount.coerceAtLeast(0))
        put("notes", s.notes.take(500))
        put("status", s.status)
        put("deviceTag", s.deviceTag.take(40))
        put("createdAt", createdTs)
        put("updatedAt", updatedTs)
    }

    private fun cashMovementMap(m: ShiftCashMovementEntity, createdTs: Timestamp, updatedTs: Timestamp): Map<String, Any> = mapOf(
        "shiftId" to m.shiftId.take(128),
        "dateKey" to m.dateKey,
        "monthKey" to m.monthKey,
        "type" to m.type,
        "category" to m.category.take(60),
        "amount" to m.amount.coerceAtLeast(1L),
        "notes" to m.notes.take(300),
        "staffId" to m.staffId.take(40),
        "staffName" to m.staffName.take(100),
        "shiftNumber" to m.shiftNumber.coerceIn(1, 3),
        "recordedAtMillis" to m.recordedAtMillis,
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun posTxMap(t: PosTransactionEntity, createdTs: Timestamp, updatedTs: Timestamp): Map<String, Any> = buildMap {
        put("receiptNo", t.receiptNo.take(60))
        put("dateKey", t.dateKey)
        put("monthKey", t.monthKey)
        put("shiftId", t.shiftId.take(128))
        put("shiftNumber", t.shiftNumber.coerceIn(1, 3))
        put("cashierId", t.cashierId.take(40))
        put("cashierName", t.cashierName.take(100))
        put("customerName", t.customerName.take(100))
        put("subtotal", t.subtotal.coerceAtLeast(0L))
        put("discountLabel", t.discountLabel.take(80))
        put("discountAmount", t.discountAmount.coerceAtLeast(0L))
        put("total", t.total.coerceAtLeast(0L))
        put("hppTotal", t.hppTotal.coerceAtLeast(0L))
        put("hppIncomplete", t.hppIncomplete)
        put("grossProfit", t.grossProfit)
        put("status", t.status)
        put("primaryMethod", t.primaryMethod.take(30))
        put("onlinePlatform", t.onlinePlatform.take(40))
        put("onlineCommission", t.onlineCommission.coerceAtLeast(0L))
        put("paidAmount", t.paidAmount.coerceAtLeast(0L))
        put("remainingBon", t.remainingBon.coerceAtLeast(0L))
        put("cashTendered", t.cashTendered.coerceAtLeast(0L))
        put("cashChange", t.cashChange.coerceAtLeast(0L))
        put("itemsJson", t.itemsJson.take(20_000))
        put("paymentsJson", t.paymentsJson.take(20_000))
        put("voidReason", t.voidReason.take(300))
        put("voidedBy", t.voidedBy.take(60))
        t.voidedAtMillis?.let { put("voidedAtMillis", it) }
        put("createdAtMillis", t.createdAtMillis)
        put("deviceTag", t.deviceTag.take(40))
        put("createdAt", createdTs)
        put("updatedAt", updatedTs)
    }

    private fun stockMutationMap(m: StockMutationEntity, createdTs: Timestamp, updatedTs: Timestamp): Map<String, Any> = mapOf(
        "ingredientId" to m.ingredientId.take(128),
        "ingredientName" to m.ingredientName.take(120),
        "unit" to m.unit.lowercase(Locale.US).take(10),
        "type" to m.type,
        "qtyDelta" to m.qtyDelta,
        "stockBefore" to m.stockBefore,
        "stockAfter" to m.stockAfter,
        "unitCostSnapshot" to m.unitCostSnapshot.coerceAtLeast(0.0),
        "totalCostValue" to m.totalCostValue,
        "supplierName" to m.supplierName.take(120),
        "referenceId" to m.referenceId.take(128),
        "notes" to m.notes.take(400),
        "actorName" to m.actorName.take(100),
        "createdAtMillis" to m.createdAtMillis,
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun settingsMap(s: StorePosSettingsEntity, createdTs: Timestamp, updatedTs: Timestamp): Map<String, Any> = mapOf(
        "managementPinHash" to s.managementPinHash,
        "blockOutOfStock" to s.blockOutOfStock,
        "maxCashierDiscountPercent" to s.maxCashierDiscountPercent.coerceIn(0.0, 100.0),
        "shift12Allowance" to s.shift12Allowance.coerceAtLeast(0L),
        "shift3Allowance" to s.shift3Allowance.coerceAtLeast(0L),
        "gofoodCommissionPct" to s.gofoodCommissionPct.coerceIn(0.0, 100.0),
        "grabfoodCommissionPct" to s.grabfoodCommissionPct.coerceIn(0.0, 100.0),
        "shopeefoodCommissionPct" to s.shopeefoodCommissionPct.coerceIn(0.0, 100.0),
        "discountPresetsJson" to s.discountPresetsJson.take(10_000),
        "receiptHeader" to s.receiptHeader.take(100),
        "receiptSubHeader" to s.receiptSubHeader.take(100),
        "receiptFooter" to s.receiptFooter.take(200),
        "requireSoBeforeCloseShift" to s.requireSoBeforeCloseShift,
        "updatedBy" to s.updatedBy.take(60),
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun ingredientOpnameMap(
        o: IngredientStockOpnameRecord,
        createdTs: Timestamp,
        updatedTs: Timestamp
    ): Map<String, Any> = mapOf(
        "shiftId" to o.shiftId.take(128),
        "shiftNumber" to o.shiftNumber.coerceIn(1, 3),
        "dateKey" to o.dateKey,
        "monthKey" to o.monthKey,
        "staffId" to o.staffId.take(40),
        "staffName" to o.staffName.take(100),
        "staffRole" to o.staffRole.take(30),
        "totalItems" to o.totalItems.coerceAtLeast(0),
        "belowStandardCount" to o.belowStandardCount.coerceAtLeast(0),
        "itemsJson" to o.itemsJson.take(50_000),
        "notes" to o.notes.take(400),
        "createdAtMillis" to o.createdAtMillis,
        "createdAt" to createdTs,
        "updatedAt" to updatedTs
    )

    private fun purchaseRequisitionMap(
        r: PurchaseRequisitionEntity,
        createdTs: Timestamp,
        updatedTs: Timestamp
    ): Map<String, Any> = buildMap {
        put("requestNumber", r.requestNumber.take(30))
        put("status", r.status)
        put("sourceType", r.sourceType)
        put("sourceSoId", r.sourceSoId.take(128))
        put("sourceSummary", r.sourceSummary.take(300))
        put("reason", r.reason.take(500))
        put("itemsJson", r.itemsJson.take(50_000))
        put("totalEstimatedCost", r.totalEstimatedCost.coerceAtLeast(0L))
        put("totalActualCost", r.totalActualCost.coerceAtLeast(0L))
        put("createdByStaffId", r.createdByStaffId.take(40))
        put("createdByName", r.createdByName.take(100))
        put("submittedByStaffId", r.submittedByStaffId.take(40))
        put("submittedByName", r.submittedByName.take(100))
        r.submittedAtMillis?.let { put("submittedAtMillis", it) }
        put("decidedByStaffId", r.decidedByStaffId.take(40))
        put("decidedByName", r.decidedByName.take(100))
        r.decidedAtMillis?.let { put("decidedAtMillis", it) }
        put("decisionNote", r.decisionNote.take(500))
        put("receivedByStaffId", r.receivedByStaffId.take(40))
        put("receivedByName", r.receivedByName.take(100))
        r.receivedAtMillis?.let { put("receivedAtMillis", it) }
        put("supplierName", r.supplierName.take(120))
        put("receiptNotes", r.receiptNotes.take(400))
        put("cashMovementId", r.cashMovementId.take(128))
        put("createdAtMillis", r.createdAtMillis)
        put("updatedAtMillis", r.updatedAtMillis)
        put("createdAt", createdTs)
        put("updatedAt", updatedTs)
    }
}
