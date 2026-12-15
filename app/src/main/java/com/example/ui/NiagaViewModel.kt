package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiPersona
import com.example.data.ai.AiRepository
import com.example.data.ai.AttachedDocument
import com.example.data.ai.ChatMessage
import com.example.data.ai.FirebaseAiRepository
import com.example.data.ai.StoreAiContext
import com.example.data.backup.BackupJsonEngine
import com.example.data.excel.ExcelWorkbookEngine
import com.example.data.excel.FinancialExcelEngine
import com.example.data.finance.FinancialRecapCalculator
import com.example.data.finance.PosOperationsCalculator
import com.example.data.model.AuditLogEntity
import com.example.data.model.BreakdownRow
import com.example.data.model.BusinessUnit
import com.example.data.model.CartLineItem
import com.example.data.model.CashMovementType
import com.example.data.model.DailyCashLedgerEntity
import com.example.data.model.DailyMenuSaleEntity
import com.example.data.model.DailyRecapRow
import com.example.data.model.FinancialRecapSummary
import com.example.data.model.IngredientEntity
import com.example.data.model.IngredientStockOpnameRecord
import com.example.data.model.LoginHistoryEntity
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuRecipeLineEntity
import com.example.data.model.MonthComparisonSummary
import com.example.data.model.MonthlyFinanceInputEntity
import com.example.data.model.MonthlyGrowthPoint
import com.example.data.model.PosCartLine
import com.example.data.model.PosManagementSummary
import com.example.data.model.PosMenuStockAvailability
import com.example.data.model.PosOrderStatus
import com.example.data.model.PosPaymentMethod
import com.example.data.model.PosPeriodFilter
import com.example.data.model.PosTransactionEntity
import com.example.data.model.PosUnitDetailSummary
import com.example.data.model.ProcurementOrderEntity
import com.example.data.model.ProcurementStatus
import com.example.data.model.ProductEntity
import com.example.data.model.PurchaseRequisitionEntity
import com.example.data.model.PurchaseRequisitionItem
import com.example.data.model.RememberedAccountInfo
import com.example.data.model.RequisitionStatus
import com.example.data.model.RevenueCenterEntity
import com.example.data.model.SaleTransactionEntity
import com.example.data.model.ShiftCashMovementEntity
import com.example.data.model.ShiftSessionEntity
import com.example.data.model.StaffAccountEntity
import com.example.data.model.StockMutationEntity
import com.example.data.model.StockOpnameEntity
import com.example.data.model.StorePosSettingsEntity
import com.example.data.model.TopProductRow
import com.example.data.model.UserRole
import com.example.data.repository.NiagaRepository
import com.example.notifications.LowStockNotifier
import com.example.ui.components.ReceiptPrintHelper
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab(val label: String) {
    FINANCE("Keuangan"),
    DASHBOARD("Laporan"),
    POS("Kasir"),
    WAREHOUSE("Gudang"),
    AI_BOT("AI Bot")
}

data class AnalyticsSummary(
    val todayRevenue: Long = 0L,
    val todayProfit: Long = 0L,
    val todayTransactions: Int = 0,
    val currentMonthRevenue: Long = 0L,
    val currentMonthProfit: Long = 0L,
    val previousMonthRevenue: Long = 0L,
    val monthGrowthPercent: Double? = null,
    val totalRevenueAllTime: Long = 0L,
    val totalProfitAllTime: Long = 0L,
    val totalTransactionsAllTime: Int = 0,
    val warehouseEquity: Long = 0L,
    val dailyRecap: List<DailyRecapRow> = emptyList(),
    val monthlyGrowth: List<MonthlyGrowthPoint> = emptyList(),
    val byRevenueCenter: List<BreakdownRow> = emptyList(),
    val byPaymentMethod: List<BreakdownRow> = emptyList(),
    val byShift: List<BreakdownRow> = emptyList(),
    val topProducts: List<TopProductRow> = emptyList()
)

class NiagaViewModel(
    private val appContext: Context,
    private val repository: NiagaRepository,
    private val currentUserId: String
) : ViewModel() {

    private val aiRepository: AiRepository = FirebaseAiRepository()
    private val idrFmt = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
    }

    val isAiFirebaseConnected: Boolean = aiRepository.isFirebaseConnected

    private val _currentUser = MutableStateFlow<StaffAccountEntity?>(null)
    val currentUser: StateFlow<StaffAccountEntity?> = _currentUser.asStateFlow()

    private val _selectedTab = MutableStateFlow(AppTab.DASHBOARD)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    private val _isAuthenticating = MutableStateFlow(false)
    val isAuthenticating: StateFlow<Boolean> = _isAuthenticating.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _cartItems = MutableStateFlow<Map<String, Int>>(emptyMap())

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private val _lastActivityMillis = MutableStateFlow(System.currentTimeMillis())

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                id = "welcome",
                isFromUser = false,
                text = "Halo! Saya Asisten Gemini AI Tumuwuh Cafe & Bar yang membaca memori aplikasi (Room lokal & Cloud Firestore) sesuai hak akses peran Anda. Tanyakan omzet hari ini, stok menipis, estimasi cup, atau lampirkan foto nota/rak."
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _selectedAiPersona = MutableStateFlow(AiPersona.ANALIS_MANAJEMEN)
    val selectedAiPersona: StateFlow<AiPersona> = _selectedAiPersona.asStateFlow()

    private val _isAiThinking = MutableStateFlow(false)
    val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()

    // --- Connectivity & Pending Sync Memory ---
    val isOnline: StateFlow<Boolean> = repository.networkMonitor.isOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), repository.networkMonitor.isCurrentlyOnline())

    val pendingSyncCount: StateFlow<Int> = repository.observePendingSyncCount(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    // --- Persistent Local Memory + Cloud Synced Flows ---
    val rememberedAccounts: StateFlow<List<RememberedAccountInfo>> =
        repository.observeRememberedAccounts(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val products: StateFlow<List<ProductEntity>> =
        repository.observeProducts(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lowStockProducts: StateFlow<List<ProductEntity>> =
        products.map { list -> list.filter { it.isLowStock }.sortedBy { it.stock } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val salesTransactions: StateFlow<List<SaleTransactionEntity>> =
        repository.observeSales(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val procurements: StateFlow<List<ProcurementOrderEntity>> =
        repository.observeProcurements(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val staffAccounts: StateFlow<List<StaffAccountEntity>> =
        repository.observeStaffAccounts(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val opnames: StateFlow<List<StockOpnameEntity>> =
        repository.observeOpnames(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val loginHistory: StateFlow<List<LoginHistoryEntity>> =
        repository.observeLoginHistory(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> =
        repository.observeAuditLogs(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val revenueCenters: StateFlow<List<RevenueCenterEntity>> =
        repository.observeRevenueCenters(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- Rekapitulasi Keuangan State & Memory Flows ---
    val masterMenu: StateFlow<List<MasterMenuItemEntity>> =
        repository.observeMasterMenu(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dailyMenuSales: StateFlow<List<DailyMenuSaleEntity>> =
        repository.observeDailyMenuSales(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dailyCashLedgers: StateFlow<List<DailyCashLedgerEntity>> =
        repository.observeDailyCashLedgers(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val monthlyFinanceInputs: StateFlow<List<MonthlyFinanceInputEntity>> =
        repository.observeMonthlyFinanceInputs(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedFinanceMonth = MutableStateFlow("2026-12")
    val selectedFinanceMonth: StateFlow<String> = _selectedFinanceMonth.asStateFlow()

    private val _compareMonthA = MutableStateFlow("2026-11")
    val compareMonthA: StateFlow<String> = _compareMonthA.asStateFlow()

    private val _compareMonthB = MutableStateFlow("2026-12")
    val compareMonthB: StateFlow<String> = _compareMonthB.asStateFlow()

    private val _compareSamePeriodMode = MutableStateFlow(true)
    val compareSamePeriodMode: StateFlow<Boolean> = _compareSamePeriodMode.asStateFlow()

    private val _compareCutoffDay = MutableStateFlow(9)
    val compareCutoffDay: StateFlow<Int> = _compareCutoffDay.asStateFlow()

    val financialRecapSummary: StateFlow<FinancialRecapSummary> = combine(
        _selectedFinanceMonth,
        dailyCashLedgers,
        dailyMenuSales,
        monthlyFinanceInputs,
        masterMenu
    ) { monthKey, ledgers, menuSalesList, monthlyList, master ->
        FinancialRecapCalculator.computeMonthSummary(
            monthKey = monthKey,
            dailyLedgers = ledgers,
            menuSales = menuSalesList,
            monthlyInputs = monthlyList,
            masterMenu = master
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        FinancialRecapCalculator.computeMonthSummary("2026-12", emptyList(), emptyList(), emptyList(), emptyList())
    )

    val monthComparisonSummary: StateFlow<MonthComparisonSummary> = combine(
        combine(_compareMonthA, _compareMonthB, _compareSamePeriodMode, _compareCutoffDay) { a, b, same, day ->
            ComparisonConfig(a, b, same, day)
        },
        dailyCashLedgers,
        dailyMenuSales,
        monthlyFinanceInputs,
        masterMenu
    ) { cfg, ledgers, menuSalesList, monthlyList, master ->
        FinancialRecapCalculator.compareMonths(
            monthAKey = cfg.monthA,
            monthBKey = cfg.monthB,
            samePeriodMode = cfg.samePeriod,
            cutoffDayInput = cfg.cutoffDay,
            dailyLedgers = ledgers,
            menuSales = menuSalesList,
            monthlyInputs = monthlyList,
            masterMenu = master
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        FinancialRecapCalculator.compareMonths("2026-11", "2026-12", true, 9, emptyList(), emptyList(), emptyList(), emptyList())
    )

    // --- Integrated POS, Shift, Bon, Kas, Ingredient BOM & Settings Flows ---
    val ingredients: StateFlow<List<IngredientEntity>> =
        repository.observeIngredients(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val menuRecipes: StateFlow<List<MenuRecipeLineEntity>> =
        repository.observeMenuRecipes(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val shiftSessions: StateFlow<List<ShiftSessionEntity>> =
        repository.observeShiftSessions(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeOpenShift: StateFlow<ShiftSessionEntity?> = combine(
        _currentUser,
        shiftSessions
    ) { user, sessions ->
        if (user == null) null
        else sessions.firstOrNull { it.userId.equals(user.staffId, ignoreCase = true) && it.isOpen }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val shiftCashMovements: StateFlow<List<ShiftCashMovementEntity>> =
        repository.observeShiftCashMovements(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val posTransactions: StateFlow<List<PosTransactionEntity>> =
        repository.observePosTransactions(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val openBonTransactions: StateFlow<List<PosTransactionEntity>> =
        posTransactions.map { list ->
            list.filter { it.statusEnum() == PosOrderStatus.BON && it.remainingBon > 0L }
                .sortedBy { it.createdAtMillis }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val stockMutations: StateFlow<List<StockMutationEntity>> =
        repository.observeStockMutations(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val posSettings: StateFlow<StorePosSettingsEntity> =
        repository.observePosSettings(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StorePosSettingsEntity())

    val ingredientOpnames: StateFlow<List<IngredientStockOpnameRecord>> =
        repository.observeIngredientOpnames(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val purchaseRequisitions: StateFlow<List<PurchaseRequisitionEntity>> =
        repository.observePurchaseRequisitions(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val draftRequisitions: StateFlow<List<PurchaseRequisitionEntity>> =
        purchaseRequisitions.map { list ->
            list.filter { it.statusEnum() == RequisitionStatus.DRAFT }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val incomingApprovalRequisitions: StateFlow<List<PurchaseRequisitionEntity>> =
        purchaseRequisitions.map { list ->
            list.filter { it.statusEnum() == RequisitionStatus.DIAJUKAN }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val approvedAwaitingReceiptCount: StateFlow<Int> =
        purchaseRequisitions.map { list ->
            list.count { it.statusEnum() == RequisitionStatus.DISETUJUI }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val hasSubmittedSoForCurrentShift: StateFlow<Boolean> = combine(
        activeOpenShift,
        ingredientOpnames
    ) { shift, records ->
        shift != null && records.any { it.shiftId == shift.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private val _posCartQuantities = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val _posCartNotes = MutableStateFlow<Map<String, String>>(emptyMap())

    val posCartLines: StateFlow<List<PosCartLine>> = combine(
        masterMenu,
        _posCartQuantities,
        _posCartNotes
    ) { menuList, qtyMap, noteMap ->
        val byId = menuList.associateBy { it.id }
        qtyMap.mapNotNull { (menuId, qty) ->
            val menu = byId[menuId]
            if (menu != null && qty > 0) {
                PosCartLine(menuItem = menu, qty = qty, note = noteMap[menuId].orEmpty())
            } else null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _posPeriodFilter = MutableStateFlow(PosPeriodFilter.TODAY)
    val posPeriodFilter: StateFlow<PosPeriodFilter> = _posPeriodFilter.asStateFlow()

    private val _posCustomStartDate = MutableStateFlow(todayDateKey())
    val posCustomStartDate: StateFlow<String> = _posCustomStartDate.asStateFlow()

    private val _posCustomEndDate = MutableStateFlow(todayDateKey())
    val posCustomEndDate: StateFlow<String> = _posCustomEndDate.asStateFlow()

    private val _posUnitFilter = MutableStateFlow<BusinessUnit?>(null)
    val posUnitFilter: StateFlow<BusinessUnit?> = _posUnitFilter.asStateFlow()

    private val _selectedPosUnitForDetail = MutableStateFlow<BusinessUnit?>(null)

    private val _lastReceiptTransaction = MutableStateFlow<PosTransactionEntity?>(null)
    val lastReceiptTransaction: StateFlow<PosTransactionEntity?> = _lastReceiptTransaction.asStateFlow()

    private val _isReceiptCopy = MutableStateFlow(false)
    val isReceiptCopy: StateFlow<Boolean> = _isReceiptCopy.asStateFlow()

    private val _posSubTabIndex = MutableStateFlow(0)
    val posSubTabIndex: StateFlow<Int> = _posSubTabIndex.asStateFlow()

    private val _showCloseShiftDialog = MutableStateFlow(false)
    val showCloseShiftDialog: StateFlow<Boolean> = _showCloseShiftDialog.asStateFlow()

    private val _showShiftMustCloseForLogoutDialog = MutableStateFlow(false)
    val showShiftMustCloseForLogoutDialog: StateFlow<Boolean> = _showShiftMustCloseForLogoutDialog.asStateFlow()

    private val _pendingLogoutAfterClose = MutableStateFlow(false)
    val pendingLogoutAfterClose: StateFlow<Boolean> = _pendingLogoutAfterClose.asStateFlow()

    val posManagementSummary: StateFlow<PosManagementSummary> = combine(
        combine(_posPeriodFilter, _posCustomStartDate, _posCustomEndDate, _posUnitFilter) { p, s, e, u ->
            PosFilterConfig(p, s, e, u)
        },
        posTransactions,
        shiftCashMovements,
        shiftSessions,
        combine(posSettings, dailyCashLedgers) { st, dl -> st to dl }
    ) { cfg, allTxs, allMovements, allShifts, (settings, ledgers) ->
        computeFilteredPosSummary(cfg, allTxs, allMovements, allShifts, settings, ledgers)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        PosOperationsCalculator.computePosManagementSummary(
            periodLabel = "Hari Ini",
            transactions = emptyList(),
            previousPeriodTransactions = emptyList(),
            cashMovements = emptyList(),
            shiftSessions = emptyList(),
            settings = StorePosSettingsEntity()
        )
    )

    val selectedPosUnitDetail: StateFlow<PosUnitDetailSummary?> = combine(
        _selectedPosUnitForDetail,
        combine(_posPeriodFilter, _posCustomStartDate, _posCustomEndDate) { p, s, e -> Triple(p, s, e) },
        posTransactions,
        shiftCashMovements,
        dailyCashLedgers
    ) { unit, (period, start, end), allTxs, allMovements, ledgers ->
        if (unit == null) return@combine null
        val (_, curTxs, prevTxs, curMov, curLedgers) = filterPosPeriodData(
            PosFilterConfig(period, start, end, unit),
            allTxs,
            allMovements,
            ledgers
        )
        PosOperationsCalculator.computeUnitDetailSummary(
            unit = unit,
            transactions = curTxs,
            previousSamePeriodTransactions = prevTxs,
            cashMovements = curMov,
            fallbackLedgers = curLedgers
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val cartLineItems: StateFlow<List<CartLineItem>> = combine(
        products,
        _cartItems
    ) { productList, qtyMap ->
        qtyMap.mapNotNull { (productId, qty) ->
            val prod = productList.firstOrNull { it.id == productId }
            if (prod != null && qty > 0) CartLineItem(prod, qty.coerceAtMost(prod.stock)) else null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val analytics: StateFlow<AnalyticsSummary> = combine(
        salesTransactions,
        products
    ) { txList, prodList ->
        computeAnalytics(txList, prodList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AnalyticsSummary())

    init {
        repository.startRealtimeCloudSync(currentUserId, viewModelScope) { err ->
            _syncError.value = err
        }

        viewModelScope.launch {
            repository.ensureSeeded(currentUserId)
                .onSuccess {
                    if (isOnline.value) {
                        repository.syncPendingToCloud(currentUserId)
                    }
                }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Gagal menginisialisasi memori."
                }
        }

        // Auto-sync queued offline changes whenever internet reconnects
        viewModelScope.launch {
            isOnline.collect { online ->
                if (online) {
                    val synced = repository.syncPendingToCloud(currentUserId)
                    if (synced > 0) {
                        _snackbarMessage.tryEmit("$synced data berhasil disinkronkan real-time ke Cloud!")
                    }
                }
            }
        }

        // Periodic background retry for any pending real-time cloud writes
        viewModelScope.launch {
            while (true) {
                delay(12_000L)
                if (isOnline.value && pendingSyncCount.value > 0) {
                    repository.syncPendingToCloud(currentUserId)
                }
            }
        }

        // Real-time requisition decision / incoming approval notifications
        viewModelScope.launch {
            var knownReqStatuses: Map<String, RequisitionStatus>? = null
            combine(purchaseRequisitions, _currentUser) { list, user -> list to user }
                .collect { (list, user) ->
                    val currentMap = list.associate { it.id to it.statusEnum() }
                    val prev = knownReqStatuses
                    if (prev == null) {
                        knownReqStatuses = currentMap
                    } else {
                        val role = user?.roleEnum()
                        for (req in list) {
                            val newStatus = req.statusEnum()
                            val oldStatus = prev[req.id]
                            if (oldStatus != newStatus) {
                                if (role == UserRole.MANAJEMEN && newStatus == RequisitionStatus.DIAJUKAN) {
                                    LowStockNotifier.notifyNewPurchaseRequisition(appContext, req)
                                    _snackbarMessage.tryEmit("Pengajuan pembelian ${req.requestNumber} masuk dari Gudang.")
                                } else if (role == UserRole.PERGUDANGAN &&
                                    oldStatus == RequisitionStatus.DIAJUKAN &&
                                    (newStatus == RequisitionStatus.DISETUJUI || newStatus == RequisitionStatus.DITOLAK)
                                ) {
                                    LowStockNotifier.notifyRequisitionDecision(appContext, req)
                                    val verdict = if (newStatus == RequisitionStatus.DISETUJUI) "disetujui" else "ditolak"
                                    _snackbarMessage.tryEmit("Pengajuan ${req.requestNumber} $verdict oleh Manajemen.")
                                }
                            }
                        }
                        knownReqStatuses = currentMap
                    }
                }
        }

        // 15-minute inactivity auto-logout watcher
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                val user = _currentUser.value
                if (user != null) {
                    val idleMs = System.currentTimeMillis() - _lastActivityMillis.value
                    if (idleMs >= INACTIVITY_TIMEOUT_MS) {
                        repository.recordAutoLogout(currentUserId, user)
                        _currentUser.value = null
                        _cartItems.value = emptyMap()
                        _loginError.value = "Sesi ${user.staffId} berakhir otomatis setelah 15 menit tidak aktif."
                    }
                }
            }
        }
    }

    fun recordUserActivity() {
        _lastActivityMillis.value = System.currentTimeMillis()
    }

    fun dismissSyncError() {
        _syncError.value = null
    }

    fun allowedTabsFor(role: UserRole): List<AppTab> = when (role) {
        UserRole.MANAJEMEN -> listOf(AppTab.FINANCE, AppTab.DASHBOARD, AppTab.POS, AppTab.WAREHOUSE, AppTab.AI_BOT)
        UserRole.PERGUDANGAN -> listOf(AppTab.WAREHOUSE, AppTab.AI_BOT)
        UserRole.KARYAWAN -> listOf(AppTab.POS, AppTab.AI_BOT)
    }

    fun selectTab(tab: AppTab) {
        recordUserActivity()
        val user = _currentUser.value ?: return
        if (tab in allowedTabsFor(user.roleEnum())) {
            _selectedTab.value = tab
        } else {
            _snackbarMessage.tryEmit("Akses ditolak untuk peran ${user.roleEnum().label}.")
        }
    }

    fun triggerManualSync() {
        recordUserActivity()
        viewModelScope.launch {
            if (!isOnline.value) {
                _snackbarMessage.tryEmit("Perangkat sedang offline. Data tetap aman di memori lokal.")
                return@launch
            }
            val synced = repository.syncPendingToCloud(currentUserId)
            _snackbarMessage.tryEmit(
                if (synced > 0) "$synced perubahan tersinkronisasi ke Cloud Firestore."
                else "Semua data sudah tersinkronisasi dengan Cloud Firestore."
            )
        }
    }

    // --- Login & Account Memory ---

    fun loginStaff(staffId: String, password: String) {
        viewModelScope.launch {
            _isAuthenticating.value = true
            _loginError.value = null
            val result = repository.authenticateStaff(currentUserId, staffId, password)
            _isAuthenticating.value = false
            applyAuthResult(result)
        }
    }

    fun quickLoginRemembered(remembered: RememberedAccountInfo) {
        viewModelScope.launch {
            _isAuthenticating.value = true
            _loginError.value = null
            val result = repository.quickLoginRemembered(currentUserId, remembered)
            _isAuthenticating.value = false
            applyAuthResult(result)
        }
    }

    fun forgetRememberedAccount(staffId: String) {
        viewModelScope.launch {
            repository.forgetRememberedAccount(staffId)
            _snackbarMessage.tryEmit("Akun $staffId dihapus dari memori cepat perangkat ini.")
        }
    }

    private fun applyAuthResult(result: Result<StaffAccountEntity>) {
        result.fold(
            onSuccess = { account ->
                recordUserActivity()
                _currentUser.value = account
                val role = account.roleEnum()
                _selectedTab.value = allowedTabsFor(role).first()
                _selectedAiPersona.value = when (role) {
                    UserRole.MANAJEMEN -> AiPersona.ANALIS_MANAJEMEN
                    UserRole.PERGUDANGAN -> AiPersona.ASISTEN_GUDANG
                    UserRole.KARYAWAN -> AiPersona.KASIR_PINTAR
                }
                _cartItems.value = emptyMap()
                _posCartQuantities.value = emptyMap()
                _posCartNotes.value = emptyMap()
                _lastReceiptTransaction.value = null
                _posSubTabIndex.value = 0
                _showCloseShiftDialog.value = false
                _showShiftMustCloseForLogoutDialog.value = false
                _pendingLogoutAfterClose.value = false
            },
            onFailure = { err ->
                _loginError.value = err.message ?: "Gagal masuk."
            }
        )
    }

    fun clearLoginError() {
        _loginError.value = null
    }

    fun selectPosSubTab(index: Int) {
        recordUserActivity()
        val maxIdx = if (_currentUser.value?.roleEnum() == UserRole.MANAJEMEN) 5 else 4
        _posSubTabIndex.value = index.coerceIn(0, maxIdx)
    }

    fun openCloseShiftDialog() {
        recordUserActivity()
        _showCloseShiftDialog.value = true
    }

    fun dismissCloseShiftDialog() {
        recordUserActivity()
        _showCloseShiftDialog.value = false
        _pendingLogoutAfterClose.value = false
    }

    fun dismissShiftMustCloseDialog() {
        recordUserActivity()
        _showShiftMustCloseForLogoutDialog.value = false
    }

    fun proceedToCloseShiftForLogout() {
        recordUserActivity()
        _showShiftMustCloseForLogoutDialog.value = false
        _pendingLogoutAfterClose.value = true
        _selectedTab.value = AppTab.POS
        _posSubTabIndex.value = 4
        _showCloseShiftDialog.value = true
    }

    fun requestLogoutStaffRole() {
        recordUserActivity()
        val user = _currentUser.value ?: return
        val openShift = activeOpenShift.value
        if (openShift != null) {
            _showShiftMustCloseForLogoutDialog.value = true
            if (user.roleEnum() == UserRole.KARYAWAN) {
                _snackbarMessage.tryEmit("Shift ${openShift.shiftNumber} masih terbuka. Tutup shift dulu baru bisa keluar.")
            }
            return
        }
        logoutStaffRole(force = true)
    }

    fun logoutStaffRole(force: Boolean = false) {
        val user = _currentUser.value
        val openShift = activeOpenShift.value
        if (!force && user?.roleEnum() == UserRole.KARYAWAN && openShift != null) {
            _showShiftMustCloseForLogoutDialog.value = true
            _snackbarMessage.tryEmit("Shift ${openShift.shiftNumber} masih terbuka. Tutup shift dulu baru bisa keluar.")
            return
        }
        _currentUser.value = null
        _cartItems.value = emptyMap()
        _posCartQuantities.value = emptyMap()
        _posCartNotes.value = emptyMap()
        _lastReceiptTransaction.value = null
        _loginError.value = null
        _posSubTabIndex.value = 0
        _showCloseShiftDialog.value = false
        _showShiftMustCloseForLogoutDialog.value = false
        _pendingLogoutAfterClose.value = false
    }

    // --- POS Cart & Checkout (Manajemen & Karyawan Only) ---

    fun addToCart(product: ProductEntity) {
        recordUserActivity()
        val role = _currentUser.value?.roleEnum() ?: return
        if (role == UserRole.PERGUDANGAN) {
            _snackbarMessage.tryEmit("Peran Pergudangan tidak memiliki akses kasir.")
            return
        }
        if (product.stock <= 0) {
            _snackbarMessage.tryEmit("Stok ${product.name} habis!")
            return
        }
        val current = _cartItems.value.toMutableMap()
        val existing = current[product.id] ?: 0
        if (existing < product.stock) {
            current[product.id] = existing + 1
            _cartItems.value = current
        } else {
            _snackbarMessage.tryEmit("Maksimum stok tersedia (${product.stock} ${product.unit}) tercapai.")
        }
    }

    fun updateCartQuantity(productId: String, delta: Int) {
        recordUserActivity()
        val product = products.value.firstOrNull { it.id == productId } ?: return
        val current = _cartItems.value.toMutableMap()
        val next = (current[productId] ?: 0) + delta
        if (next <= 0) {
            current.remove(productId)
        } else {
            current[productId] = next.coerceAtMost(product.stock)
        }
        _cartItems.value = current
    }

    fun clearCart() {
        recordUserActivity()
        _cartItems.value = emptyMap()
    }

    fun checkoutSale(
        customerName: String,
        paymentMethod: String,
        revenueCenter: String,
        shift: Int
    ) {
        recordUserActivity()
        val cashier = _currentUser.value ?: return
        if (cashier.roleEnum() == UserRole.PERGUDANGAN) {
            _snackbarMessage.tryEmit("Akses ditolak: Pergudangan tidak boleh input penjualan.")
            return
        }
        val lines = cartLineItems.value
        if (lines.isEmpty()) {
            _snackbarMessage.tryEmit("Pilih minimal 1 item sebelum checkout.")
            return
        }
        viewModelScope.launch {
            repository.recordSale(
                userId = currentUserId,
                cashier = cashier,
                customerName = customerName,
                paymentMethod = paymentMethod,
                revenueCenter = revenueCenter,
                shift = shift,
                cartItems = lines
            ).fold(
                onSuccess = { (tx, newlyLowStock) ->
                    _cartItems.value = emptyMap()
                    val statusSuffix = if (isOnline.value) "tersinkron ke Cloud" else "tersimpan di Memori Offline"
                    _snackbarMessage.tryEmit("Transaksi ${tx.invoiceNo} ($revenueCenter • Shift $shift) $statusSuffix!")
                    if (newlyLowStock.isNotEmpty()) {
                        LowStockNotifier.notifyLowStock(appContext, newlyLowStock)
                        _snackbarMessage.tryEmit(
                            "Peringatan Stok Menipis: ${newlyLowStock.joinToString { it.name }}"
                        )
                    }
                },
                onFailure = { err ->
                    _snackbarMessage.tryEmit(err.message ?: "Gagal menyimpan transaksi.")
                }
            )
        }
    }

    fun addTenantLocation(name: String, locationNote: String) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.PERGUDANGAN) return
        viewModelScope.launch {
            repository.addRevenueCenter(currentUserId, actor, name, locationNote).fold(
                onSuccess = { _snackbarMessage.tryEmit("Lokasi '${it.name}' berhasil ditambahkan.") },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menambah lokasi.") }
            )
        }
    }

    // --- Inventory, Warehouse & Stock Opname (Manajemen & Pergudangan Only) ---

    fun saveProduct(
        existingId: String,
        sku: String,
        name: String,
        category: String,
        unit: String,
        sellPrice: Long,
        costPrice: Long,
        stock: Int,
        minStock: Int,
        rack: String,
        revenueCenter: String,
        unitVolumeMl: Int,
        cupDoseMl: Int,
        billingMode: String
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ditolak: Karyawan tidak dapat mengubah inventaris.")
            return
        }
        viewModelScope.launch {
            val product = ProductEntity(
                id = existingId,
                sku = sku.trim().uppercase(),
                name = name.trim(),
                category = category.trim().ifBlank { "Umum" },
                unit = unit.trim().ifBlank { "Pcs" },
                sellPrice = sellPrice.coerceAtLeast(0L),
                costPrice = costPrice.coerceAtLeast(0L),
                stock = stock.coerceAtLeast(0),
                minStock = minStock.coerceAtLeast(1),
                warehouseRack = rack.trim().ifBlank { "A-01" },
                revenueCenter = revenueCenter.trim().ifBlank { "Bar" },
                unitVolumeMl = unitVolumeMl.coerceAtLeast(0),
                cupDoseMl = cupDoseMl.coerceAtLeast(0),
                billingMode = billingMode.trim().ifBlank { "UNIT" }
            )
            repository.saveProduct(currentUserId, actor, product).fold(
                onSuccess = { saved ->
                    if (saved.isLowStock) {
                        LowStockNotifier.notifyLowStock(appContext, listOf(saved))
                    }
                    _snackbarMessage.tryEmit("Barang ${saved.name} disimpan ke memori & cloud.")
                },
                onFailure = { err ->
                    _snackbarMessage.tryEmit(err.message ?: "Gagal menyimpan barang.")
                }
            )
        }
    }

    fun recordStockOpname(
        product: ProductEntity,
        physicalStock: Int,
        notes: String,
        applyAdjustment: Boolean
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ditolak.")
            return
        }
        viewModelScope.launch {
            repository.recordStockOpname(
                userId = currentUserId,
                actor = actor,
                product = product,
                physicalStock = physicalStock,
                notes = notes,
                applyAdjustment = applyAdjustment
            ).fold(
                onSuccess = { op ->
                    if (applyAdjustment && physicalStock <= product.minStock) {
                        LowStockNotifier.notifyLowStock(appContext, listOf(product.copy(stock = physicalStock)))
                    }
                    val sign = if (op.variance > 0) "+${op.variance}" else op.variance.toString()
                    _snackbarMessage.tryEmit("Opname ${op.sku} tercatat (Selisih: $sign ${op.unit}).")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal mencatat opname.") }
            )
        }
    }

    fun createProcurementRequest(
        product: ProductEntity,
        quantity: Int,
        supplierName: String,
        notes: String
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ditolak.")
            return
        }
        viewModelScope.launch {
            repository.createProcurementRequest(
                userId = currentUserId,
                actor = actor,
                product = product,
                quantity = quantity,
                supplierName = supplierName,
                notes = notes
            ).fold(
                onSuccess = { _snackbarMessage.tryEmit("Pengadaan PO untuk ${product.name} berhasil diajukan.") },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal membuat pengadaan.") }
            )
        }
    }

    fun advanceProcurementStage(
        order: ProcurementOrderEntity,
        nextStatus: ProcurementStatus,
        trackingNumber: String = order.shippingTracking
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ditolak.")
            return
        }
        viewModelScope.launch {
            repository.updateProcurementStage(
                userId = currentUserId,
                actor = actor,
                order = order,
                nextStatus = nextStatus,
                shippingTracking = trackingNumber
            ).fold(
                onSuccess = { restocked ->
                    val msg = if (restocked != null) {
                        "${order.poNumber} diterima! Stok ${restocked.name} sekarang ${restocked.stock} ${restocked.unit}."
                    } else {
                        "Status ${order.poNumber} diperbarui ke ${nextStatus.label}."
                    }
                    _snackbarMessage.tryEmit(msg)
                },
                onFailure = { err ->
                    _snackbarMessage.tryEmit(err.message ?: "Gagal memperbarui PO.")
                }
            )
        }
    }

    // --- Staff Credential Management (Manajemen Only) ---

    fun saveStaffAccount(
        staffId: String,
        fullName: String,
        role: UserRole,
        newPassword: String?,
        active: Boolean
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            _snackbarMessage.tryEmit("Hanya Manajemen yang dapat mengelola akun.")
            return
        }
        viewModelScope.launch {
            repository.saveStaffAccount(
                userId = currentUserId,
                actor = actor,
                staffId = staffId,
                fullName = fullName,
                role = role,
                newPassword = newPassword,
                active = active
            ).fold(
                onSuccess = { _snackbarMessage.tryEmit("Akun ${staffId.uppercase()} tersimpan.") },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menyimpan akun.") }
            )
        }
    }

    // --- Excel / Loyverse / JSON Backup & Restore ---

    fun exportXlsxToUri(uri: Uri) {
        recordUserActivity()
        val role = _currentUser.value?.roleEnum() ?: return
        if (role == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ekspor Excel dibatasi.")
            return
        }
        viewModelScope.launch {
            runCatching {
                val prod = products.value
                val sales = if (role == UserRole.MANAJEMEN) salesTransactions.value else emptyList()
                val po = procurements.value
                val ops = opnames.value
                val stats = analytics.value
                val logs = if (role == UserRole.MANAJEMEN) auditLogs.value else emptyList()
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        ExcelWorkbookEngine.writeFullXlsxWorkbook(
                            outputStream = out,
                            products = prod,
                            sales = sales,
                            monthlyGrowth = if (role == UserRole.MANAJEMEN) stats.monthlyGrowth else emptyList(),
                            procurements = po,
                            opnames = ops,
                            centerBreakdown = if (role == UserRole.MANAJEMEN) stats.byRevenueCenter else emptyList(),
                            paymentBreakdown = if (role == UserRole.MANAJEMEN) stats.byPaymentMethod else emptyList(),
                            shiftBreakdown = if (role == UserRole.MANAJEMEN) stats.byShift else emptyList(),
                            auditLogs = logs
                        )
                    } ?: error("Tidak dapat menulis file tujuan.")
                }
            }.fold(
                onSuccess = { _snackbarMessage.tryEmit("Workbook Excel (.xlsx) multi-sheet berhasil diekspor!") },
                onFailure = { _snackbarMessage.tryEmit("Ekspor Excel gagal: ${it.localizedMessage}") }
            )
        }
    }

    fun exportCsvToUri(uri: Uri) {
        recordUserActivity()
        viewModelScope.launch {
            runCatching {
                val prod = products.value
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        ExcelWorkbookEngine.writeInventoryCsv(out, prod)
                    } ?: error("Tidak dapat menulis file CSV.")
                }
            }.fold(
                onSuccess = { _snackbarMessage.tryEmit("File CSV stok berhasil diekspor!") },
                onFailure = { _snackbarMessage.tryEmit("Ekspor CSV gagal: ${it.localizedMessage}") }
            )
        }
    }

    fun importCsvFromUri(uri: Uri) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) return
        viewModelScope.launch {
            runCatching {
                val rows = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        ExcelWorkbookEngine.parseCsvInput(input)
                    } ?: emptyList()
                }
                if (rows.size <= 1) error("File CSV kosong atau hanya berisi header.")
                repository.importProductsFromCsvRows(currentUserId, actor, rows).getOrThrow()
            }.fold(
                onSuccess = { res ->
                    if (res.triggeredLowStock.isNotEmpty()) {
                        LowStockNotifier.notifyLowStock(appContext, res.triggeredLowStock)
                    }
                    _snackbarMessage.tryEmit("Impor CSV selesai: ${res.addedCount} baru, ${res.updatedCount} diperbarui.")
                },
                onFailure = { _snackbarMessage.tryEmit("Impor gagal: ${it.localizedMessage}") }
            )
        }
    }

    fun importLoyverseSalesCsv(uri: Uri) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            _snackbarMessage.tryEmit("Impor CSV Loyverse hanya tersedia untuk Manajemen.")
            return
        }
        viewModelScope.launch {
            runCatching {
                val receipts = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        ExcelWorkbookEngine.parseLoyverseSalesCsv(input)
                    } ?: emptyList()
                }
                repository.importLoyverseSales(currentUserId, actor, receipts).getOrThrow()
            }.fold(
                onSuccess = { res ->
                    _snackbarMessage.tryEmit(
                        "Loyverse CSV: ${res.importedTransactions} transaksi diimpor (${idrFmt.format(res.totalRevenueImported)}), ${res.skippedDuplicates} duplikat dilewati."
                    )
                },
                onFailure = { _snackbarMessage.tryEmit("Impor Loyverse gagal: ${it.localizedMessage}") }
            )
        }
    }

    fun exportBackupJsonToUri(uri: Uri) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            _snackbarMessage.tryEmit("Backup penuh hanya tersedia untuk Manajemen.")
            return
        }
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        BackupJsonEngine.writeBackupJson(
                            outputStream = out,
                            products = products.value,
                            sales = salesTransactions.value,
                            procurements = procurements.value,
                            opnames = opnames.value,
                            revenueCenters = revenueCenters.value,
                            staffAccounts = staffAccounts.value,
                            auditLogs = auditLogs.value,
                            masterMenu = masterMenu.value,
                            dailyMenuSales = dailyMenuSales.value,
                            dailyCashLedgers = dailyCashLedgers.value,
                            monthlyFinanceInputs = monthlyFinanceInputs.value,
                            ingredients = ingredients.value,
                            menuRecipes = menuRecipes.value,
                            shiftSessions = shiftSessions.value,
                            shiftCashMovements = shiftCashMovements.value,
                            posTransactions = posTransactions.value,
                            stockMutations = stockMutations.value,
                            posSettings = posSettings.value
                        )
                    } ?: error("Tidak dapat menulis file JSON.")
                }
            }.fold(
                onSuccess = { _snackbarMessage.tryEmit("Backup penuh JSON Tumuwuh berhasil disimpan!") },
                onFailure = { _snackbarMessage.tryEmit("Backup gagal: ${it.localizedMessage}") }
            )
        }
    }

    fun restoreBackupJsonFromUri(uri: Uri) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            _snackbarMessage.tryEmit("Restore data hanya tersedia untuk Manajemen.")
            return
        }
        viewModelScope.launch {
            runCatching {
                val payload = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        BackupJsonEngine.parseBackupJson(input)
                    } ?: error("Tidak dapat membaca file backup JSON.")
                }
                repository.restoreFromBackupPayload(currentUserId, actor, payload).getOrThrow()
            }.fold(
                onSuccess = { res ->
                    _snackbarMessage.tryEmit(
                        "Restore selesai: ${res.productsCount} produk, ${res.salesCount} transaksi, ${res.procurementsCount} PO."
                    )
                },
                onFailure = { _snackbarMessage.tryEmit("Restore gagal: ${it.localizedMessage}") }
            )
        }
    }

    fun createShareExcelIntent(onReady: (Intent) -> Unit) {
        recordUserActivity()
        val role = _currentUser.value?.roleEnum() ?: return
        viewModelScope.launch {
            runCatching {
                val prod = products.value
                val sales = if (role == UserRole.MANAJEMEN) salesTransactions.value else emptyList()
                val po = procurements.value
                val ops = opnames.value
                val stats = analytics.value
                withContext(Dispatchers.IO) {
                    val exportDir = File(appContext.cacheDir, "exports").apply { mkdirs() }
                    val file = File(exportDir, "Tumuwuh_NiagaFlow_Laporan.xlsx")
                    file.outputStream().use { out ->
                        ExcelWorkbookEngine.writeFullXlsxWorkbook(
                            outputStream = out,
                            products = prod,
                            sales = sales,
                            monthlyGrowth = if (role == UserRole.MANAJEMEN) stats.monthlyGrowth else emptyList(),
                            procurements = po,
                            opnames = ops,
                            centerBreakdown = if (role == UserRole.MANAJEMEN) stats.byRevenueCenter else emptyList(),
                            paymentBreakdown = if (role == UserRole.MANAJEMEN) stats.byPaymentMethod else emptyList(),
                            shiftBreakdown = if (role == UserRole.MANAJEMEN) stats.byShift else emptyList(),
                            auditLogs = if (role == UserRole.MANAJEMEN) auditLogs.value else emptyList()
                        )
                    }
                    val contentUri = FileProvider.getUriForFile(
                        appContext,
                        "${appContext.packageName}.fileprovider",
                        file
                    )
                    Intent(Intent.ACTION_SEND).apply {
                        type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        putExtra(Intent.EXTRA_STREAM, contentUri)
                        putExtra(Intent.EXTRA_SUBJECT, "Laporan Operasional Tumuwuh Cafe & Bar (.xlsx)")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
            }.fold(
                onSuccess = { intent -> onReady(Intent.createChooser(intent, "Bagikan File Excel")) },
                onFailure = { _snackbarMessage.tryEmit("Gagal menyiapkan Excel: ${it.localizedMessage}") }
            )
        }
    }

    // --- Role-Aware Gemini AI Chatbot ---

    fun selectAiPersona(persona: AiPersona) {
        recordUserActivity()
        _selectedAiPersona.value = persona
    }

    fun sendChatMessage(
        prompt: String,
        attachedImage: Bitmap? = null,
        attachedDocument: AttachedDocument? = null
    ) {
        recordUserActivity()
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank() && attachedImage == null && attachedDocument == null) return
        val effectivePrompt = when {
            cleanPrompt.isNotBlank() -> cleanPrompt
            attachedDocument != null ->
                "Tolong ringkas poin utama, ekstrak data atau angka penting, dan soroti temuan kunci dari dokumen ${attachedDocument.fileName}."
            else -> "Tolong analisis foto nota atau rak barang ini."
        }

        val userMsg = ChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isFromUser = true,
            text = effectivePrompt,
            attachedImage = attachedImage,
            attachedDocName = attachedDocument?.fileName,
            attachedDocMime = attachedDocument?.mimeType,
            attachedDocFormat = attachedDocument?.format,
            attachedDocSizeBytes = attachedDocument?.sizeBytes
        )
        val priorHistory = _chatMessages.value
        val assistantMsgId = "a_${System.currentTimeMillis()}"
        _chatMessages.value = priorHistory + userMsg

        val user = _currentUser.value
        val role = user?.roleEnum() ?: UserRole.KARYAWAN
        val stats = analytics.value

        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayKey = dayFmt.format(Date())
        val personalTodayTxs = if (role == UserRole.KARYAWAN && user != null) {
            salesTransactions.value.filter {
                it.cashierId == user.staffId && dayFmt.format(Date(it.createdAtMillis)) == todayKey
            }
        } else {
            emptyList()
        }

        val personalTodayPosTxs = if (role == UserRole.KARYAWAN && user != null) {
            posTransactions.value.filter {
                it.cashierId.equals(user.staffId, ignoreCase = true) &&
                    it.dateKey == todayKey &&
                    it.statusEnum() != PosOrderStatus.VOID
            }
        } else emptyList()

        val cupSummary = ingredients.value
            .mapNotNull { ing -> ing.estimatedCups?.let { cups -> "${ing.name}=$cups cup (${ing.stockQty.toInt()} ${ing.unit})" } }
            .ifEmpty {
                products.value.mapNotNull { p -> p.estimatedCups?.let { cups -> "${p.name}=$cups cup (${p.stock} ${p.unit})" } }
            }
            .take(6)
            .joinToString("; ")

        val lowIngSummary = ingredients.value
            .filter { it.isLowStock }
            .take(6)
            .joinToString("; ") { "${it.name} sisa ${it.stockQty.toInt()} ${it.unit} (est ${it.estimatedCups ?: 0} cup)" }

        val activeShift = activeOpenShift.value
        val openShiftText = if (activeShift != null) {
            "Shift ${activeShift.shiftNumber} TERBUKA oleh ${activeShift.userName} (Modal ${idrFmt.format(activeShift.openingCash)}, Transaksi ${activeShift.transactionCount})"
        } else {
            "Belum ada shift terbuka"
        }

        val openBons = openBonTransactions.value
        val openBonText = if (openBons.isEmpty()) "" else {
            "${openBons.size} bon belum lunas total ${idrFmt.format(openBons.sumOf { it.remainingBon })}: " +
                openBons.take(4).joinToString("; ") { "${it.customerName} (${idrFmt.format(it.remainingBon)})" }
        }

        val opSummary = opnames.value.take(3).joinToString("; ") {
            "${it.sku} selisih ${if (it.variance > 0) "+${it.variance}" else it.variance}"
        }.ifBlank { "Belum ada opname" }

        val recap = financialRecapSummary.value
        val recapSummaryText = if (role == UserRole.MANAJEMEN) {
            "Periode ${recap.monthLabel}: Total Pendapatan=${idrFmt.format(recap.totalPendapatan)}, " +
                "Total Pengeluaran=${idrFmt.format(recap.totalPengeluaran)}, " +
                "Neraca Dagang Bersih=${idrFmt.format(recap.neracaDagangBersih)} (${if (recap.isSurplus) "SURPLUS" else "DEFISIT"}), " +
                "Net Profit=${idrFmt.format(recap.netProfit)} (Debit/Kredit=${if (recap.isBalancedWithNetProfit) "Seimbang" else "Selisih"}), " +
                "Free Cash Flow=${idrFmt.format(recap.freeCashFlow)}, " +
                "Minuman=${idrFmt.format(recap.minumanSummary.totalAmount)} (Top: ${recap.minumanSummary.topItemName}), " +
                "Billiard=${idrFmt.format(recap.billiardSummary.totalAmount)} (Top: ${recap.billiardSummary.topItemName})."
        } else ""

        val posSummary = posManagementSummary.value
        val posSummaryText = if (role == UserRole.MANAJEMEN) {
            "Periode ${posSummary.periodLabel}: Penjualan Bersih=${idrFmt.format(posSummary.netSales)}, " +
                "HPP Resep=${idrFmt.format(posSummary.hppTotal)}${if (posSummary.hppIncompleteCount > 0) " (sebagian belum lengkap)" else ""}, " +
                "Laba Kotor=${idrFmt.format(posSummary.grossProfit)} (${posSummary.grossMarginFormatted}), " +
                "Piutang Bon=${idrFmt.format(posSummary.openBonTotal)} (${posSummary.openBonCount} bon), " +
                "Per Unit=${posSummary.unitRows.filter { it.unit != null }.joinToString(", ") { "${it.label} ${idrFmt.format(it.totalSales)}" }}."
        } else ""

        val soReqSummary = when (role) {
            UserRole.KARYAWAN -> {
                if (activeShift != null) {
                    if (hasSubmittedSoForCurrentShift.value) {
                        "Shift ${activeShift.shiftNumber} sudah mengirim Stock Opname"
                    } else {
                        "Shift ${activeShift.shiftNumber} belum mengirim Stock Opname"
                    }
                } else "Belum ada shift terbuka"
            }
            UserRole.PERGUDANGAN, UserRole.MANAJEMEN -> {
                val allReqs = purchaseRequisitions.value
                val drafts = allReqs.count { it.statusEnum() == RequisitionStatus.DRAFT }
                val waitingApproval = allReqs.count { it.statusEnum() == RequisitionStatus.DIAJUKAN }
                val approved = allReqs.count { it.statusEnum() == RequisitionStatus.DISETUJUI }
                val latestSo = ingredientOpnames.value.firstOrNull()
                val soInfo = latestSo?.let { "SO terbaru Shift ${it.shiftNumber} (${it.belowStandardCount} di bawah standar)" } ?: "Belum ada SO bahan"
                "$soInfo | Draft Gudang=$drafts, Menunggu Approval=$waitingApproval, Disetujui siap masuk=$approved"
            }
        }

        val context = StoreAiContext(
            activeRole = role,
            staffName = user?.fullName ?: "Pengguna",
            staffId = user?.staffId ?: "-",
            isOnline = isOnline.value,
            pendingSyncCount = pendingSyncCount.value,
            todayRevenue = when (role) {
                UserRole.MANAJEMEN -> stats.todayRevenue.coerceAtLeast(posSummary.netSales)
                UserRole.KARYAWAN -> if (personalTodayPosTxs.isNotEmpty()) personalTodayPosTxs.sumOf { it.total } else personalTodayTxs.sumOf { it.totalAmount }
                UserRole.PERGUDANGAN -> 0L
            },
            todayTransactions = when (role) {
                UserRole.MANAJEMEN -> stats.todayTransactions.coerceAtLeast(posTransactions.value.count { it.dateKey == todayKey && it.statusEnum() != PosOrderStatus.VOID })
                UserRole.KARYAWAN -> personalTodayPosTxs.size + personalTodayTxs.size
                UserRole.PERGUDANGAN -> 0
            },
            monthGrowthPercent = if (role == UserRole.MANAJEMEN) stats.monthGrowthPercent else null,
            warehouseEquity = if (role == UserRole.KARYAWAN) 0L else (stats.warehouseEquity + ingredients.value.sumOf { it.equityValue }),
            centerBreakdownSummary = stats.byRevenueCenter.joinToString(", ") { "${it.label}: ${idrFmt.format(it.revenue)}" },
            paymentBreakdownSummary = stats.byPaymentMethod.joinToString(", ") { "${it.label}: ${idrFmt.format(it.revenue)}" },
            shiftBreakdownSummary = stats.byShift.joinToString(", ") { "${it.label}: ${idrFmt.format(it.revenue)}" },
            topProductsSummary = if (posSummary.topMenus.isNotEmpty()) {
                posSummary.topMenus.take(5).joinToString(", ") { "${it.menuName} (${it.qty}x)" }
            } else {
                stats.topProducts.take(5).joinToString(", ") { "${it.name} (${it.unitsSold}x)" }
            },
            lowStockProducts = lowStockProducts.value,
            cupEstimatesSummary = cupSummary,
            pendingOrders = procurements.value.filter {
                it.statusEnum() == ProcurementStatus.MENUNGGU_APPROVAL
            },
            recentOpnameSummary = opSummary,
            totalProductsCount = products.value.size + masterMenu.value.size,
            financialRecapSummaryText = recapSummaryText,
            openShiftInfo = openShiftText,
            openBonSummary = openBonText,
            lowStockIngredientsSummary = lowIngSummary,
            posManagementSummaryText = posSummaryText,
            recentSoAndRequisitionsSummary = soReqSummary
        )

        viewModelScope.launch {
            _isAiThinking.value = true
            var addedStreamingBubble = false

            val result = aiRepository.sendMessageStream(
                prompt = effectivePrompt,
                persona = _selectedAiPersona.value,
                history = priorHistory,
                context = context,
                attachedImage = attachedImage,
                attachedDocument = attachedDocument,
                onPartialUpdate = { partial ->
                    if (!addedStreamingBubble) {
                        addedStreamingBubble = true
                        _chatMessages.value = _chatMessages.value + ChatMessage(
                            id = assistantMsgId,
                            isFromUser = false,
                            text = partial
                        )
                    } else {
                        _chatMessages.value = _chatMessages.value.map { msg ->
                            if (msg.id == assistantMsgId) msg.copy(text = partial) else msg
                        }
                    }
                }
            )
            _isAiThinking.value = false

            result.fold(
                onSuccess = { finalText ->
                    if (!addedStreamingBubble) {
                        _chatMessages.value = _chatMessages.value + ChatMessage(
                            id = assistantMsgId,
                            isFromUser = false,
                            text = finalText
                        )
                    }
                },
                onFailure = { err ->
                    val errText = err.localizedMessage ?: "Gagal menghubungi Gemini AI."
                    if (addedStreamingBubble) {
                        _chatMessages.value = _chatMessages.value.map { msg ->
                            if (msg.id == assistantMsgId) msg.copy(text = errText, isError = true) else msg
                        }
                    } else {
                        _chatMessages.value = _chatMessages.value + ChatMessage(
                            id = assistantMsgId,
                            isFromUser = false,
                            text = errText,
                            isError = true
                        )
                    }
                }
            )
        }
    }

    // --- Analytics Computation ---

    private fun computeAnalytics(
        transactions: List<SaleTransactionEntity>,
        productList: List<ProductEntity>
    ): AnalyticsSummary {
        val equity = productList.sumOf { it.equityValue }
        if (transactions.isEmpty()) return AnalyticsSummary(warehouseEquity = equity)

        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayDisplayFmt = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID"))
        val monthKeyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val monthDisplayFmt = SimpleDateFormat("MMM yy", Locale.forLanguageTag("id-ID"))

        val now = Calendar.getInstance()
        val todayKey = dayFmt.format(now.time)
        val currentMonthKey = monthKeyFmt.format(now.time)

        val prevCal = Calendar.getInstance().apply { add(Calendar.MONTH, -1) }
        val prevMonthKey = monthKeyFmt.format(prevCal.time)

        val todayTxs = transactions.filter { dayFmt.format(Date(it.createdAtMillis)) == todayKey }
        val currentMonthTxs = transactions.filter { monthKeyFmt.format(Date(it.createdAtMillis)) == currentMonthKey }
        val prevMonthTxs = transactions.filter { monthKeyFmt.format(Date(it.createdAtMillis)) == prevMonthKey }

        val currentMonthRev = currentMonthTxs.sumOf { it.totalAmount }
        val prevMonthRev = prevMonthTxs.sumOf { it.totalAmount }
        val growthPct = if (prevMonthRev > 0L) {
            ((currentMonthRev - prevMonthRev).toDouble() / prevMonthRev.toDouble()) * 100.0
        } else null

        val dailyRecap = transactions
            .groupBy { dayFmt.format(Date(it.createdAtMillis)) }
            .entries
            .sortedByDescending { it.key }
            .take(10)
            .map { (dayKey, txs) ->
                DailyRecapRow(
                    dateLabel = dayDisplayFmt.format(Date(txs.first().createdAtMillis)),
                    dayKey = dayKey,
                    transactionCount = txs.size,
                    totalItemsSold = txs.sumOf { it.itemCount },
                    revenue = txs.sumOf { it.totalAmount },
                    profit = txs.sumOf { it.profit }
                )
            }

        val monthlyGrouped = transactions.groupBy { monthKeyFmt.format(Date(it.createdAtMillis)) }
        val sortedMonthKeys = monthlyGrouped.keys.sorted().takeLast(6)
        val monthlyPoints = sortedMonthKeys.mapIndexed { idx, key ->
            val txs = monthlyGrouped[key].orEmpty()
            val rev = txs.sumOf { it.totalAmount }
            val prof = txs.sumOf { it.profit }
            val prevRev = if (idx > 0) {
                monthlyGrouped[sortedMonthKeys[idx - 1]].orEmpty().sumOf { it.totalAmount }
            } else 0L
            val g = if (prevRev > 0L) ((rev - prevRev).toDouble() / prevRev.toDouble()) * 100.0 else null
            MonthlyGrowthPoint(
                monthLabel = monthDisplayFmt.format(Date(txs.first().createdAtMillis)),
                yearMonthKey = key,
                revenue = rev,
                profit = prof,
                transactionCount = txs.size,
                growthPercent = g
            )
        }

        val byCenter = transactions
            .groupBy {
                when {
                    it.revenueCenter.startsWith("Tenant Luar", ignoreCase = true) -> "Tenant Luar"
                    else -> it.revenueCenter.ifBlank { "Bar" }
                }
            }
            .map { (label, txs) ->
                BreakdownRow(
                    label = label,
                    transactionCount = txs.size,
                    revenue = txs.sumOf { it.totalAmount },
                    profit = txs.sumOf { it.profit }
                )
            }
            .sortedByDescending { it.revenue }

        val byPayment = transactions
            .groupBy { it.paymentMethod.ifBlank { "QRIS" } }
            .map { (label, txs) ->
                BreakdownRow(
                    label = label,
                    transactionCount = txs.size,
                    revenue = txs.sumOf { it.totalAmount },
                    profit = txs.sumOf { it.profit }
                )
            }
            .sortedByDescending { it.revenue }

        val byShift = listOf(1, 2, 3).map { s ->
            val txs = transactions.filter { it.shift == s }
            BreakdownRow(
                label = "Shift $s",
                transactionCount = txs.size,
                revenue = txs.sumOf { it.totalAmount },
                profit = txs.sumOf { it.profit }
            )
        }

        // Parse top products from itemsSummary ("Item A x2, Item B x1")
        val itemQtyMap = mutableMapOf<String, Int>()
        val itemRevMap = mutableMapOf<String, Long>()
        val priceByName = productList.associateBy({ it.name.lowercase() }, { it.sellPrice })
        transactions.forEach { tx ->
            tx.itemsSummary.split(",").forEach { part ->
                val trimmed = part.trim()
                val match = Regex("""^(.+?)\s+x(\d+)$""", RegexOption.IGNORE_CASE).find(trimmed)
                if (match != null) {
                    val itemName = match.groupValues[1].trim()
                    val qty = match.groupValues[2].toIntOrNull() ?: 1
                    itemQtyMap[itemName] = (itemQtyMap[itemName] ?: 0) + qty
                    val unitPrice = priceByName[itemName.lowercase()] ?: (tx.totalAmount / tx.itemCount.coerceAtLeast(1))
                    itemRevMap[itemName] = (itemRevMap[itemName] ?: 0L) + (unitPrice * qty)
                }
            }
        }
        val topProducts = itemQtyMap.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (name, qty) ->
                TopProductRow(
                    name = name,
                    unitsSold = qty,
                    revenueEstimate = itemRevMap[name] ?: 0L
                )
            }

        return AnalyticsSummary(
            todayRevenue = todayTxs.sumOf { it.totalAmount },
            todayProfit = todayTxs.sumOf { it.profit },
            todayTransactions = todayTxs.size,
            currentMonthRevenue = currentMonthRev,
            currentMonthProfit = currentMonthTxs.sumOf { it.profit },
            previousMonthRevenue = prevMonthRev,
            monthGrowthPercent = growthPct,
            totalRevenueAllTime = transactions.sumOf { it.totalAmount },
            totalProfitAllTime = transactions.sumOf { it.profit },
            totalTransactionsAllTime = transactions.size,
            warehouseEquity = equity,
            dailyRecap = dailyRecap,
            monthlyGrowth = monthlyPoints,
            byRevenueCenter = byCenter,
            byPaymentMethod = byPayment,
            byShift = byShift,
            topProducts = topProducts
        )
    }

    // --- Rekapitulasi Keuangan & Penjualan Harian Per Menu ---

    fun selectFinanceMonth(monthKey: String) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) return
        _selectedFinanceMonth.value = monthKey
    }

    fun updateComparisonConfig(
        monthAKey: String,
        monthBKey: String,
        samePeriodMode: Boolean,
        cutoffDay: Int
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) return
        _compareMonthA.value = monthAKey
        _compareMonthB.value = monthBKey
        _compareSamePeriodMode.value = samePeriodMode
        _compareCutoffDay.value = cutoffDay.coerceIn(1, 31)
    }

    fun saveMasterMenuPrice(item: MasterMenuItemEntity, newPrice: Long) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            _snackbarMessage.tryEmit("Hanya Manajemen yang dapat mengubah harga master menu.")
            return
        }
        viewModelScope.launch {
            repository.saveMasterMenuItem(currentUserId, actor, item.copy(price = newPrice.coerceAtLeast(0L))).fold(
                onSuccess = { _snackbarMessage.tryEmit("Harga '${it.name}' diperbarui ke ${idrFmt.format(it.price)}.") },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal memperbarui harga.") }
            )
        }
    }

    fun recordDailyMenuSale(
        dateKey: String,
        menu: MasterMenuItemEntity,
        cashQty: Int,
        qrisQty: Int
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.PERGUDANGAN) {
            _snackbarMessage.tryEmit("Akses ditolak: Pergudangan tidak dapat mengisi penjualan harian.")
            return
        }
        viewModelScope.launch {
            repository.recordDailyMenuSale(currentUserId, actor, dateKey, menu, cashQty, qrisQty).fold(
                onSuccess = { saved ->
                    _snackbarMessage.tryEmit("[$dateKey] ${saved.menuName} (Cash $cashQty, QRIS $qrisQty = ${idrFmt.format(saved.dailyTurnover)}) masuk ke Data Cash!")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal mencatat penjualan menu.") }
            )
        }
    }

    fun saveDailyCashLedger(
        dateKey: String,
        onlineAmount: Long,
        expenseFee: Long,
        expenseBahan: Long,
        expenseLainnya: Long,
        notes: String
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        val role = actor.roleEnum()
        if (role == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ditolak: Karyawan tidak dapat mengubah Data Cash atau Pengeluaran.")
            return
        }
        val existing = dailyCashLedgers.value.firstOrNull { it.dateKey == dateKey }
        val safeOnline = if (role == UserRole.MANAJEMEN) onlineAmount else (existing?.onlineAmount ?: 0L)
        val safeFee = if (role == UserRole.MANAJEMEN) expenseFee else (existing?.expenseFee ?: 0L)
        viewModelScope.launch {
            repository.recordDailyCashLedgerEntry(
                userId = currentUserId,
                actor = actor,
                dateKey = dateKey,
                onlineAmount = safeOnline,
                expenseFee = safeFee,
                expenseBahan = expenseBahan,
                expenseLainnya = expenseLainnya,
                notes = notes
            ).fold(
                onSuccess = {
                    val label = if (role == UserRole.PERGUDANGAN) "Pengeluaran Bahan/Lainnya [$dateKey]" else "Data Cash [$dateKey]"
                    _snackbarMessage.tryEmit("$label tersimpan ke memori & sinkron cloud.")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menyimpan kas harian.") }
            )
        }
    }

    fun saveWarehouseDailyExpense(
        dateKey: String,
        expenseBahan: Long,
        expenseLainnya: Long,
        notes: String
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ditolak: Karyawan tidak dapat mengubah pengeluaran kas.")
            return
        }
        val existing = dailyCashLedgers.value.firstOrNull { it.dateKey == dateKey }
        viewModelScope.launch {
            repository.recordDailyCashLedgerEntry(
                userId = currentUserId,
                actor = actor,
                dateKey = dateKey,
                onlineAmount = existing?.onlineAmount ?: 0L,
                expenseFee = existing?.expenseFee ?: 0L,
                expenseBahan = expenseBahan,
                expenseLainnya = expenseLainnya,
                notes = notes
            ).fold(
                onSuccess = {
                    _snackbarMessage.tryEmit("Pengeluaran Bahan/Lainnya [$dateKey] tersimpan ke memori & sinkron cloud.")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menyimpan pengeluaran gudang.") }
            )
        }
    }

    fun saveMonthlyFinanceInput(input: MonthlyFinanceInputEntity) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            _snackbarMessage.tryEmit("Hanya Manajemen yang dapat menyimpan Biaya & Parameter Bulanan.")
            return
        }
        viewModelScope.launch {
            repository.saveMonthlyFinanceInput(currentUserId, actor, input).fold(
                onSuccess = { _snackbarMessage.tryEmit("Parameter Bulanan ${FinancialRecapCalculator.formatMonthLabel(it.monthKey)} disimpan!") },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menyimpan parameter bulanan.") }
            )
        }
    }

    fun exportFinancialXlsxToUri(uri: Uri) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            _snackbarMessage.tryEmit("Ekspor Rekapitulasi Keuangan hanya untuk Manajemen.")
            return
        }
        viewModelScope.launch {
            runCatching {
                val monthKey = _selectedFinanceMonth.value
                val recap = financialRecapSummary.value
                val comp = monthComparisonSummary.value
                val menu = masterMenu.value
                val menuSalesList = dailyMenuSales.value
                val ledgers = dailyCashLedgers.value
                val monthly = monthlyFinanceInputs.value
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        FinancialExcelEngine.exportRekapitulasiXlsx(
                            outputStream = out,
                            activeMonthKey = monthKey,
                            recap = recap,
                            comparison = comp,
                            masterMenu = menu,
                            menuSales = menuSalesList,
                            dailyLedgers = ledgers,
                            monthlyInputs = monthly,
                            posTransactions = posTransactions.value,
                            cashMovements = shiftCashMovements.value,
                            shiftSessions = shiftSessions.value,
                            posSettings = posSettings.value
                        )
                    } ?: error("Tidak dapat menulis file .xlsx tujuan.")
                }
            }.fold(
                onSuccess = { _snackbarMessage.tryEmit("Workbook Rekapitulasi (.xlsx dengan rumus Excel aktif + sheet Unit Bar/Billiard/GOR) berhasil diekspor!") },
                onFailure = { _snackbarMessage.tryEmit("Ekspor Excel Keuangan gagal: ${it.localizedMessage}") }
            )
        }
    }

    fun createShareFinancialExcelIntent(onReady: (Intent) -> Unit) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) return
        viewModelScope.launch {
            runCatching {
                val monthKey = _selectedFinanceMonth.value
                val recap = financialRecapSummary.value
                val comp = monthComparisonSummary.value
                val menu = masterMenu.value
                val menuSalesList = dailyMenuSales.value
                val ledgers = dailyCashLedgers.value
                val monthly = monthlyFinanceInputs.value
                withContext(Dispatchers.IO) {
                    val exportDir = File(appContext.cacheDir, "exports").apply { mkdirs() }
                    val file = File(exportDir, "Rekapitulasi_Tumuwuh_${monthKey}.xlsx")
                    file.outputStream().use { out ->
                        FinancialExcelEngine.exportRekapitulasiXlsx(
                            outputStream = out,
                            activeMonthKey = monthKey,
                            recap = recap,
                            comparison = comp,
                            masterMenu = menu,
                            menuSales = menuSalesList,
                            dailyLedgers = ledgers,
                            monthlyInputs = monthly,
                            posTransactions = posTransactions.value,
                            cashMovements = shiftCashMovements.value,
                            shiftSessions = shiftSessions.value,
                            posSettings = posSettings.value
                        )
                    }
                    val contentUri = FileProvider.getUriForFile(
                        appContext,
                        "${appContext.packageName}.fileprovider",
                        file
                    )
                    Intent(Intent.ACTION_SEND).apply {
                        type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        putExtra(Intent.EXTRA_STREAM, contentUri)
                        putExtra(Intent.EXTRA_SUBJECT, "Rekapitulasi Keuangan Tumuwuh ($monthKey)")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
            }.fold(
                onSuccess = { intent -> onReady(Intent.createChooser(intent, "Bagikan Rekapitulasi .xlsx")) },
                onFailure = { _snackbarMessage.tryEmit("Gagal membuat file bagikan: ${it.localizedMessage}") }
            )
        }
    }

    fun importFinancialXlsxFromUri(uri: Uri) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            _snackbarMessage.tryEmit("Impor Workbook Rekapitulasi hanya untuk Manajemen.")
            return
        }
        viewModelScope.launch {
            runCatching {
                val menu = masterMenu.value
                val parsed = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        FinancialExcelEngine.parseFinancialWorkbook(
                            inputStream = input,
                            masterMenu = menu,
                            defaultCashierId = actor.staffId,
                            defaultCashierName = actor.fullName
                        )
                    } ?: error("Tidak dapat membuka file Excel.")
                }
                repository.importFinancialWorkbook(currentUserId, actor, parsed).getOrThrow()
            }.fold(
                onSuccess = { res ->
                    res.monthsTouched.maxOrNull()?.let { _selectedFinanceMonth.value = it }
                    _snackbarMessage.tryEmit(
                        "Impor Excel sukses: ${res.menuEntriesImported} menu, ${res.dailyCashImported} hari kas, ${res.monthlyInputsImported} parameter bulanan!"
                    )
                },
                onFailure = { _snackbarMessage.tryEmit("Impor Excel gagal: ${it.localizedMessage}") }
            )
        }
    }

    // --- POS Terintegrasi (Shift, Kasir, Bon, Kas, Struk, Void, Bahan BOM, Barang & Pengaturan) ---

    fun menuStockAvailability(menu: MasterMenuItemEntity): PosMenuStockAvailability {
        val recipesByMenu = menuRecipes.value.groupBy { it.menuId }
        val ingById = ingredients.value.associateBy { it.id }
        return PosOperationsCalculator.evaluateMenuStockAvailability(menu, recipesByMenu, ingById)
    }

    fun addMenuToPosCart(menu: MasterMenuItemEntity) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.PERGUDANGAN) {
            _snackbarMessage.tryEmit("Akses ditolak: Pergudangan tidak dapat menggunakan kasir.")
            return
        }
        if (activeOpenShift.value == null) {
            _snackbarMessage.tryEmit("Buka Shift terlebih dahulu sebelum memilih menu.")
            return
        }
        val avail = menuStockAvailability(menu)
        if (posSettings.value.blockOutOfStock && avail.isOutOfStock) {
            _snackbarMessage.tryEmit("Stok bahan untuk ${menu.name} habis (${avail.limitingIngredientName ?: "Gudang"}). Silakan isi stok masuk dulu.")
            return
        }
        val current = _posCartQuantities.value.toMutableMap()
        val nextQty = (current[menu.id] ?: 0) + 1
        val maxCap = avail.estimatedMaxPortions
        if (posSettings.value.blockOutOfStock && maxCap != null && nextQty > maxCap) {
            _snackbarMessage.tryEmit("Stok ${avail.limitingIngredientName ?: menu.name} cukup untuk maksimal $maxCap porsi.")
            return
        }
        current[menu.id] = nextQty
        _posCartQuantities.value = current
    }

    fun updatePosCartQty(menuId: String, delta: Int) {
        recordUserActivity()
        val current = _posCartQuantities.value.toMutableMap()
        val next = (current[menuId] ?: 0) + delta
        if (next <= 0) {
            current.remove(menuId)
            val notes = _posCartNotes.value.toMutableMap()
            notes.remove(menuId)
            _posCartNotes.value = notes
        } else {
            val menu = masterMenu.value.firstOrNull { it.id == menuId }
            val avail = menu?.let { menuStockAvailability(it) }
            val maxCap = avail?.estimatedMaxPortions
            if (delta > 0 && posSettings.value.blockOutOfStock && maxCap != null && next > maxCap) {
                _snackbarMessage.tryEmit("Maksimal $maxCap porsi sesuai stok bahan saat ini.")
                return
            }
            current[menuId] = next
        }
        _posCartQuantities.value = current
    }

    fun updatePosCartNote(menuId: String, note: String) {
        recordUserActivity()
        val map = _posCartNotes.value.toMutableMap()
        if (note.isBlank()) map.remove(menuId) else map[menuId] = note.trim().take(80)
        _posCartNotes.value = map
    }

    fun clearPosCart() {
        recordUserActivity()
        _posCartQuantities.value = emptyMap()
        _posCartNotes.value = emptyMap()
    }

    fun openShift(shiftNumber: Int, openingCash: Long) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.PERGUDANGAN) return
        viewModelScope.launch {
            repository.openShift(currentUserId, actor, shiftNumber, openingCash).fold(
                onSuccess = { s ->
                    _snackbarMessage.tryEmit("Shift ${s.shiftNumber} dibuka dengan modal ${idrFmt.format(s.openingCash)}.")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal membuka shift.") }
            )
        }
    }

    fun closeShift(shiftId: String, closingPhysicalCash: Long, notes: String) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        val logoutAfterClose = _pendingLogoutAfterClose.value
        viewModelScope.launch {
            repository.closeShift(currentUserId, actor, shiftId, closingPhysicalCash, notes).fold(
                onSuccess = { closed ->
                    _showCloseShiftDialog.value = false
                    _pendingLogoutAfterClose.value = false
                    _posCartQuantities.value = emptyMap()
                    _posCartNotes.value = emptyMap()
                    val selisihStr = idrFmt.format(closed.cashVariance)
                    if (logoutAfterClose) {
                        _snackbarMessage.tryEmit("Shift ${closed.shiftNumber} ditutup (Selisih kas: $selisihStr). Akun keluar.")
                        logoutStaffRole(force = true)
                    } else {
                        _snackbarMessage.tryEmit("Shift ${closed.shiftNumber} ditutup! Selisih kas: $selisihStr")
                    }
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menutup shift.") }
            )
        }
    }

    fun submitPosCheckout(
        customerName: String,
        discountLabel: String,
        discountAmount: Long,
        discountRequiresPin: Boolean,
        managementPinInput: String,
        paymentMethod: PosPaymentMethod,
        cashTendered: Long,
        splitCashAmount: Long,
        onlinePlatform: String,
        onlineCommissionPct: Double,
        onSuccess: (PosTransactionEntity) -> Unit = {}
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.PERGUDANGAN) return
        val lines = posCartLines.value
        if (lines.isEmpty()) {
            _snackbarMessage.tryEmit("Keranjang POS masih kosong.")
            return
        }
        viewModelScope.launch {
            repository.checkoutPosTransaction(
                userId = currentUserId,
                actor = actor,
                cartLines = lines,
                customerName = customerName,
                discountLabel = discountLabel,
                discountAmount = discountAmount,
                discountRequiresPin = discountRequiresPin,
                managementPinInput = managementPinInput,
                paymentMethod = paymentMethod,
                cashTendered = cashTendered,
                splitCashAmount = splitCashAmount,
                onlinePlatform = onlinePlatform,
                onlineCommissionPct = onlineCommissionPct
            ).fold(
                onSuccess = { tx ->
                    _posCartQuantities.value = emptyMap()
                    _posCartNotes.value = emptyMap()
                    _isReceiptCopy.value = false
                    _lastReceiptTransaction.value = tx
                    onSuccess(tx)
                    val lowIngs = ingredients.value.filter { it.isLowStock }
                    if (lowIngs.isNotEmpty()) {
                        _snackbarMessage.tryEmit("Transaksi ${tx.receiptNo} tersimpan! Perhatian: ${lowIngs.first().name} menipis.")
                    } else {
                        _snackbarMessage.tryEmit("Transaksi ${tx.receiptNo} (${tx.statusEnum().label}) tersimpan!")
                    }
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal memproses pembayaran.") }
            )
        }
    }

    fun settleBon(
        txId: String,
        method: PosPaymentMethod,
        payAmount: Long,
        cashTendered: Long
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.PERGUDANGAN) return
        viewModelScope.launch {
            repository.settleBonPayment(currentUserId, actor, txId, method, payAmount, cashTendered).fold(
                onSuccess = { updated ->
                    _isReceiptCopy.value = false
                    _lastReceiptTransaction.value = updated
                    val msg = if (updated.statusEnum() == PosOrderStatus.LUNAS) {
                        "Bon ${updated.receiptNo} (${updated.customerName}) LUNAS!"
                    } else {
                        "Cicilan ${updated.receiptNo} diterima, sisa ${idrFmt.format(updated.remainingBon)}."
                    }
                    _snackbarMessage.tryEmit(msg)
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal melunasi bon.") }
            )
        }
    }

    fun recordShiftCashMovement(
        type: CashMovementType,
        category: String,
        amount: Long,
        notes: String
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.PERGUDANGAN) return
        viewModelScope.launch {
            repository.recordShiftCashMovement(currentUserId, actor, type, category, amount, notes).fold(
                onSuccess = { mov ->
                    _snackbarMessage.tryEmit("${mov.typeEnum().label} [${mov.category}] ${idrFmt.format(mov.amount)} dicatat ke shift.")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal mencatat kas shift.") }
            )
        }
    }

    fun voidPosTransaction(txId: String, pin: String, reason: String) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.voidPosTransaction(currentUserId, actor, txId, pin, reason).fold(
                onSuccess = { voided ->
                    _snackbarMessage.tryEmit("Transaksi ${voided.receiptNo} di-VOID & stok bahan dikembalikan otomatis.")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal melakukan void transaksi.") }
            )
        }
    }

    fun openReceiptPreview(tx: PosTransactionEntity, isCopy: Boolean) {
        recordUserActivity()
        _isReceiptCopy.value = isCopy
        _lastReceiptTransaction.value = tx
    }

    fun dismissReceiptPreview() {
        _lastReceiptTransaction.value = null
    }

    fun printReceipt(tx: PosTransactionEntity, isCopy: Boolean) {
        recordUserActivity()
        val html = PosOperationsCalculator.buildReceiptHtml(tx, posSettings.value, isCopy)
        ReceiptPrintHelper.printReceiptHtml(appContext, html, "Struk_${tx.receiptNo}") { err ->
            _snackbarMessage.tryEmit(err)
        }
    }

    fun shareReceiptText(tx: PosTransactionEntity, isCopy: Boolean, onLaunchIntent: (Intent) -> Unit) {
        recordUserActivity()
        val text = PosOperationsCalculator.formatReceiptText(tx, posSettings.value, isCopy)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Struk Tumuwuh Cafe & Bar ${tx.receiptNo}")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        onLaunchIntent(Intent.createChooser(sendIntent, "Bagikan Struk"))
    }

    fun saveIngredient(ingredient: IngredientEntity) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ditolak: Karyawan tidak dapat mengelola bahan gudang.")
            return
        }
        viewModelScope.launch {
            repository.saveIngredient(currentUserId, actor, ingredient).fold(
                onSuccess = { saved ->
                    _snackbarMessage.tryEmit("Bahan '${saved.name}' (${saved.unit}) disimpan ke gudang.")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menyimpan bahan.") }
            )
        }
    }

    fun recordIngredientStockIn(
        ingredientId: String,
        supplierName: String,
        addedQty: Double,
        totalPrice: Long,
        notes: String
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ditolak.")
            return
        }
        viewModelScope.launch {
            repository.recordIngredientStockIn(currentUserId, actor, ingredientId, supplierName, addedQty, totalPrice, notes).fold(
                onSuccess = { updated ->
                    _snackbarMessage.tryEmit("Stok masuk '${updated.name}' berhasil! Stok kini ${updated.stockQty.toInt()} ${updated.unit}.")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal mencatat stok masuk.") }
            )
        }
    }

    fun recordIngredientOpname(
        ingredientId: String,
        physicalQty: Double,
        applyAdjustment: Boolean,
        notes: String
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ditolak.")
            return
        }
        viewModelScope.launch {
            repository.recordIngredientOpname(currentUserId, actor, ingredientId, physicalQty, applyAdjustment, notes).fold(
                onSuccess = { mut ->
                    val sign = if (mut.qtyDelta > 0) "+" else ""
                    _snackbarMessage.tryEmit("Opname ${mut.ingredientName}: selisih $sign${mut.qtyDelta.toInt()} ${mut.unit}.")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal mencatat opname bahan.") }
            )
        }
    }

    fun saveMenuWithRecipes(menu: MasterMenuItemEntity, recipeLines: List<MenuRecipeLineEntity>) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            _snackbarMessage.tryEmit("Hanya Manajemen yang dapat mengubah barang, harga, dan resep BOM.")
            return
        }
        viewModelScope.launch {
            repository.saveMasterMenuAndRecipes(currentUserId, actor, menu, recipeLines).fold(
                onSuccess = { saved ->
                    _snackbarMessage.tryEmit("Barang '${saved.name}' (${saved.resolvedBusinessUnit()}) & resep disimpan!")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menyimpan barang & resep.") }
            )
        }
    }

    fun toggleMenuActive(menuId: String, active: Boolean) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) return
        viewModelScope.launch {
            repository.toggleMasterMenuActive(currentUserId, actor, menuId, active).fold(
                onSuccess = { _snackbarMessage.tryEmit("Status aktif barang diperbarui.") },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal memperbarui status barang.") }
            )
        }
    }

    fun savePosSettings(settings: StorePosSettingsEntity, newManagementPin: String? = null) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            _snackbarMessage.tryEmit("Hanya Manajemen yang dapat mengubah pengaturan POS & PIN.")
            return
        }
        viewModelScope.launch {
            repository.savePosSettings(currentUserId, actor, settings, newManagementPin).fold(
                onSuccess = { _snackbarMessage.tryEmit("Pengaturan POS & PIN Manajemen tersimpan!") },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menyimpan pengaturan POS.") }
            )
        }
    }

    // --- Flow Stock Opname -> Gudang -> Pengajuan Manajemen -> Stok Masuk (FR-S1..S4) ---

    fun submitIngredientStockOpname(
        countsByIngredientId: Map<String, Double>,
        notes: String
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        val shift = activeOpenShift.value
        val shiftId = shift?.id ?: "SO_DIRECT_${todayDateKey()}"
        val shiftNumber = shift?.shiftNumber ?: 1
        viewModelScope.launch {
            repository.submitIngredientStockOpname(
                userId = currentUserId,
                actor = actor,
                shiftId = shiftId,
                shiftNumber = shiftNumber,
                countsByIngredientId = countsByIngredientId,
                notes = notes
            ).fold(
                onSuccess = { (record, draft) ->
                    val msg = if (draft != null && record.belowStandardCount > 0) {
                        if (actor.roleEnum() == UserRole.KARYAWAN) {
                            "Hasil SO tersimpan (${record.belowStandardCount} bahan di bawah standar diteruskan ke POS Gudang)."
                        } else {
                            "Hasil SO tersimpan! ${record.belowStandardCount} bahan masuk draft pengajuan POS Gudang."
                        }
                    } else {
                        "Hasil SO tersimpan! Semua ${record.totalItems} bahan dalam kondisi aman."
                    }
                    _snackbarMessage.tryEmit(msg)
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal mengirim hasil Stock Opname.") }
            )
        }
    }

    fun saveRequisitionDraftItems(
        reqId: String?,
        items: List<PurchaseRequisitionItem>,
        reasonNote: String? = null
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ditolak: Karyawan tidak dapat mengelola pengajuan gudang.")
            return
        }
        viewModelScope.launch {
            repository.saveRequisitionDraft(currentUserId, actor, reqId, items, reasonNote).fold(
                onSuccess = { _snackbarMessage.tryEmit("Draft pengajuan pembelian diperbarui.") },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menyimpan draft pengajuan.") }
            )
        }
    }

    fun addManualIngredientToDraft(
        reqId: String?,
        ingredient: IngredientEntity,
        packQty: Int
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) return
        val existingDraft = if (!reqId.isNullOrBlank()) {
            purchaseRequisitions.value.firstOrNull { it.id == reqId }
        } else {
            draftRequisitions.value.firstOrNull()
        }
        val currentItems = existingDraft?.parsedItems().orEmpty()
        val newItem = PosOperationsCalculator.buildManualRequisitionItem(ingredient, packQty)
        val merged = PosOperationsCalculator.mergeDraftRequisitionItems(currentItems, listOf(newItem))
        viewModelScope.launch {
            repository.saveRequisitionDraft(
                userId = currentUserId,
                actor = actor,
                reqId = existingDraft?.id,
                updatedItems = merged,
                reasonNote = existingDraft?.reason
            ).fold(
                onSuccess = { _snackbarMessage.tryEmit("${ingredient.name} ditambahkan ke draft pengajuan.") },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menambah barang ke draft.") }
            )
        }
    }

    fun removeItemFromRequisitionDraft(reqId: String, ingredientId: String) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) return
        val existing = purchaseRequisitions.value.firstOrNull { it.id == reqId } ?: return
        val remaining = existing.parsedItems().filterNot { it.ingredientId == ingredientId }
        viewModelScope.launch {
            repository.saveRequisitionDraft(currentUserId, actor, reqId, remaining, existing.reason).fold(
                onSuccess = { _snackbarMessage.tryEmit("Barang dihapus dari draft pengajuan.") },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menghapus barang dari draft.") }
            )
        }
    }

    fun submitRequisitionToManagement(reqId: String, reason: String) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ditolak.")
            return
        }
        viewModelScope.launch {
            repository.submitRequisitionToManagement(currentUserId, actor, reqId, reason).fold(
                onSuccess = { submitted ->
                    _snackbarMessage.tryEmit("Pengajuan ${submitted.requestNumber} dikirim ke Manajemen!")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal mengajukan ke Manajemen.") }
            )
        }
    }

    fun approveRequisition(
        reqId: String,
        adjustedItems: List<PurchaseRequisitionItem>? = null,
        note: String = ""
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            _snackbarMessage.tryEmit("Hanya Manajemen yang dapat menyetujui pengajuan.")
            return
        }
        viewModelScope.launch {
            repository.decidePurchaseRequisition(
                userId = currentUserId,
                actor = actor,
                reqId = reqId,
                approve = true,
                adjustedItems = adjustedItems,
                decisionNote = note
            ).fold(
                onSuccess = { approved ->
                    _snackbarMessage.tryEmit("Pengajuan ${approved.requestNumber} disetujui! Gudang siap mencatat Stok Masuk.")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menyetujui pengajuan.") }
            )
        }
    }

    fun rejectRequisition(reqId: String, reasonNote: String) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() != UserRole.MANAJEMEN) {
            _snackbarMessage.tryEmit("Hanya Manajemen yang dapat menolak pengajuan.")
            return
        }
        viewModelScope.launch {
            repository.decidePurchaseRequisition(
                userId = currentUserId,
                actor = actor,
                reqId = reqId,
                approve = false,
                adjustedItems = null,
                decisionNote = reasonNote
            ).fold(
                onSuccess = { rejected ->
                    _snackbarMessage.tryEmit("Pengajuan ${rejected.requestNumber} ditolak dan diberitahukan ke Gudang.")
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal menolak pengajuan.") }
            )
        }
    }

    fun receiveApprovedRequisitionStock(
        reqId: String,
        receivedInputs: List<PosOperationsCalculator.ReceivedRequisitionInput>,
        supplierName: String,
        receiptNotes: String
    ) {
        recordUserActivity()
        val actor = _currentUser.value ?: return
        if (actor.roleEnum() == UserRole.KARYAWAN) {
            _snackbarMessage.tryEmit("Akses ditolak.")
            return
        }
        viewModelScope.launch {
            repository.receiveApprovedRequisitionStock(
                userId = currentUserId,
                actor = actor,
                reqId = reqId,
                receivedInputs = receivedInputs,
                supplierName = supplierName,
                receiptNotes = receiptNotes
            ).fold(
                onSuccess = { done ->
                    _snackbarMessage.tryEmit(
                        "Stok masuk ${done.requestNumber} tercatat! Kas Keluar Bahan Baku ${idrFmt.format(done.totalActualCost)} otomatis masuk pembukuan."
                    )
                },
                onFailure = { _snackbarMessage.tryEmit(it.message ?: "Gagal mencatat stok masuk barang datang.") }
            )
        }
    }

    fun setPosPeriodFilter(filter: PosPeriodFilter) {
        recordUserActivity()
        _posPeriodFilter.value = filter
    }

    fun setPosCustomDateRange(startDateKey: String, endDateKey: String) {
        recordUserActivity()
        _posCustomStartDate.value = startDateKey
        _posCustomEndDate.value = endDateKey
        _posPeriodFilter.value = PosPeriodFilter.CUSTOM
    }

    fun setPosUnitFilter(unit: BusinessUnit?) {
        recordUserActivity()
        _posUnitFilter.value = unit
    }

    fun selectPosUnitDetail(unit: BusinessUnit?) {
        recordUserActivity()
        _selectedPosUnitForDetail.value = unit
    }

    private fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun computeFilteredPosSummary(
        cfg: PosFilterConfig,
        allTxs: List<PosTransactionEntity>,
        allMovements: List<ShiftCashMovementEntity>,
        allShifts: List<ShiftSessionEntity>,
        settings: StorePosSettingsEntity,
        ledgers: List<DailyCashLedgerEntity>
    ): PosManagementSummary {
        val (label, curTxs, prevTxs, curMov, curLedgers) = filterPosPeriodData(cfg, allTxs, allMovements, ledgers)
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val curShifts = allShifts.filter { sh ->
            val shDate = dayFmt.format(Date(sh.openedAtMillis))
            when (cfg.period) {
                PosPeriodFilter.TODAY -> shDate == todayDateKey()
                PosPeriodFilter.SEVEN_DAYS -> {
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }
                    shDate >= dayFmt.format(cal.time)
                }
                PosPeriodFilter.MONTH -> shDate.startsWith(todayDateKey().take(7))
                PosPeriodFilter.CUSTOM -> shDate in cfg.startDate..cfg.endDate
            }
        }
        return PosOperationsCalculator.computePosManagementSummary(
            periodLabel = label,
            transactions = curTxs,
            previousPeriodTransactions = prevTxs,
            cashMovements = curMov,
            shiftSessions = curShifts,
            settings = settings,
            fallbackLedgers = curLedgers,
            unitFilter = cfg.unitFilter
        )
    }

    private fun filterPosPeriodData(
        cfg: PosFilterConfig,
        allTxs: List<PosTransactionEntity>,
        allMovements: List<ShiftCashMovementEntity>,
        ledgers: List<DailyCashLedgerEntity>
    ): FilteredPosPeriodBundle {
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val nowCal = Calendar.getInstance()
        val today = dayFmt.format(nowCal.time)
        val curMonth = today.take(7)
        val prevMonth = FinancialRecapCalculator.previousMonthKey(curMonth)

        return when (cfg.period) {
            PosPeriodFilter.TODAY -> {
                val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.let { dayFmt.format(it.time) }
                FilteredPosPeriodBundle(
                    label = "Hari Ini ($today)",
                    curTxs = allTxs.filter { it.dateKey == today },
                    prevTxs = allTxs.filter { it.dateKey == yesterday },
                    curMovements = allMovements.filter { it.dateKey == today },
                    curLedgers = ledgers.filter { it.dateKey == today }
                )
            }
            PosPeriodFilter.SEVEN_DAYS -> {
                val startCur = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }.let { dayFmt.format(it.time) }
                val startPrev = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -13) }.let { dayFmt.format(it.time) }
                val endPrev = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7) }.let { dayFmt.format(it.time) }
                FilteredPosPeriodBundle(
                    label = "7 Hari Terakhir",
                    curTxs = allTxs.filter { it.dateKey in startCur..today },
                    prevTxs = allTxs.filter { it.dateKey in startPrev..endPrev },
                    curMovements = allMovements.filter { it.dateKey in startCur..today },
                    curLedgers = ledgers.filter { it.dateKey in startCur..today }
                )
            }
            PosPeriodFilter.MONTH -> {
                val curDayNum = nowCal.get(Calendar.DAY_OF_MONTH)
                val maxPrevDay = "$prevMonth-${curDayNum.toString().padStart(2, '0')}"
                FilteredPosPeriodBundle(
                    label = "${FinancialRecapCalculator.formatMonthLabel(curMonth)} (s.d. tgl $curDayNum)",
                    curTxs = allTxs.filter { it.monthKey == curMonth },
                    prevTxs = allTxs.filter { it.monthKey == prevMonth && it.dateKey <= maxPrevDay },
                    curMovements = allMovements.filter { it.monthKey == curMonth },
                    curLedgers = ledgers.filter { it.monthKey == curMonth }
                )
            }
            PosPeriodFilter.CUSTOM -> {
                val s = if (cfg.startDate <= cfg.endDate) cfg.startDate else cfg.endDate
                val e = if (cfg.startDate <= cfg.endDate) cfg.endDate else cfg.startDate
                FilteredPosPeriodBundle(
                    label = "$s s.d. $e",
                    curTxs = allTxs.filter { it.dateKey in s..e },
                    prevTxs = emptyList(),
                    curMovements = allMovements.filter { it.dateKey in s..e },
                    curLedgers = ledgers.filter { it.dateKey in s..e }
                )
            }
        }
    }

    private data class PosFilterConfig(
        val period: PosPeriodFilter,
        val startDate: String,
        val endDate: String,
        val unitFilter: BusinessUnit?
    )

    private data class FilteredPosPeriodBundle(
        val label: String,
        val curTxs: List<PosTransactionEntity>,
        val prevTxs: List<PosTransactionEntity>,
        val curMovements: List<ShiftCashMovementEntity>,
        val curLedgers: List<DailyCashLedgerEntity>
    )

    private data class ComparisonConfig(
        val monthA: String,
        val monthB: String,
        val samePeriod: Boolean,
        val cutoffDay: Int
    )

    companion object {
        const val INACTIVITY_TIMEOUT_MS = 15 * 60 * 1000L
    }
}
