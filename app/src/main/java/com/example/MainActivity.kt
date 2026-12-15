package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.UserRole
import com.example.data.repository.NiagaRepository
import com.example.firebase.configureAppCheck
import com.example.notifications.LowStockNotifier
import com.example.ui.AppTab
import com.example.ui.NiagaViewModel
import com.example.ui.auth.GoogleAuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutGoogle
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.formatRupiah
import com.example.ui.screens.AiChatbotScreen
import com.example.ui.screens.FinancialRecapScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.ManagementDashboardScreen
import com.example.ui.screens.PosSalesScreen
import com.example.ui.screens.WarehouseScreen
import com.example.ui.theme.NiagaFlowTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)
        LowStockNotifier.ensureChannel(this)
        setContent {
            NiagaFlowTheme {
                NiagaFlowRoot()
            }
        }
    }
}

@Composable
fun NiagaFlowRoot() {
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentFirebaseUser by authFlow.collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser
    )

    val fbUser = currentFirebaseUser
    if (fbUser == null) {
        GoogleAuthScreen(onAuthSuccess = { /* authStateFlow switches to authenticated store */ })
    } else {
        key(fbUser.uid) {
            val appContext = LocalContext.current.applicationContext
            val viewModel: NiagaViewModel = viewModel(
                key = fbUser.uid,
                factory = viewModelFactory {
                    initializer {
                        NiagaViewModel(
                            appContext = appContext,
                            repository = NiagaRepository(appContext),
                            currentUserId = fbUser.uid
                        )
                    }
                }
            )
            NiagaFlowApp(
                firebaseUser = fbUser,
                viewModel = viewModel
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NiagaFlowApp(
    firebaseUser: FirebaseUser,
    viewModel: NiagaViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val loginError by viewModel.loginError.collectAsStateWithLifecycle()
    val isAuthenticating by viewModel.isAuthenticating.collectAsStateWithLifecycle()
    val syncError by viewModel.syncError.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val rememberedAccounts by viewModel.rememberedAccounts.collectAsStateWithLifecycle()

    val products by viewModel.products.collectAsStateWithLifecycle()
    val lowStockProducts by viewModel.lowStockProducts.collectAsStateWithLifecycle()
    val salesTransactions by viewModel.salesTransactions.collectAsStateWithLifecycle()
    val procurements by viewModel.procurements.collectAsStateWithLifecycle()
    val staffAccounts by viewModel.staffAccounts.collectAsStateWithLifecycle()
    val opnames by viewModel.opnames.collectAsStateWithLifecycle()
    val loginHistory by viewModel.loginHistory.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val revenueCenters by viewModel.revenueCenters.collectAsStateWithLifecycle()
    val cartLineItems by viewModel.cartLineItems.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()

    val masterMenu by viewModel.masterMenu.collectAsStateWithLifecycle()
    val dailyMenuSales by viewModel.dailyMenuSales.collectAsStateWithLifecycle()
    val dailyCashLedgers by viewModel.dailyCashLedgers.collectAsStateWithLifecycle()
    val monthlyFinanceInputs by viewModel.monthlyFinanceInputs.collectAsStateWithLifecycle()
    val selectedFinanceMonth by viewModel.selectedFinanceMonth.collectAsStateWithLifecycle()
    val financialRecapSummary by viewModel.financialRecapSummary.collectAsStateWithLifecycle()
    val monthComparisonSummary by viewModel.monthComparisonSummary.collectAsStateWithLifecycle()

    val ingredients by viewModel.ingredients.collectAsStateWithLifecycle()
    val menuRecipes by viewModel.menuRecipes.collectAsStateWithLifecycle()
    val shiftSessions by viewModel.shiftSessions.collectAsStateWithLifecycle()
    val activeOpenShift by viewModel.activeOpenShift.collectAsStateWithLifecycle()
    val shiftCashMovements by viewModel.shiftCashMovements.collectAsStateWithLifecycle()
    val posTransactions by viewModel.posTransactions.collectAsStateWithLifecycle()
    val openBonTransactions by viewModel.openBonTransactions.collectAsStateWithLifecycle()
    val stockMutations by viewModel.stockMutations.collectAsStateWithLifecycle()
    val posSettings by viewModel.posSettings.collectAsStateWithLifecycle()
    val posCartLines by viewModel.posCartLines.collectAsStateWithLifecycle()
    val posPeriodFilter by viewModel.posPeriodFilter.collectAsStateWithLifecycle()
    val posCustomStartDate by viewModel.posCustomStartDate.collectAsStateWithLifecycle()
    val posCustomEndDate by viewModel.posCustomEndDate.collectAsStateWithLifecycle()
    val posUnitFilter by viewModel.posUnitFilter.collectAsStateWithLifecycle()
    val posManagementSummary by viewModel.posManagementSummary.collectAsStateWithLifecycle()
    val selectedPosUnitDetail by viewModel.selectedPosUnitDetail.collectAsStateWithLifecycle()
    val lastReceiptTransaction by viewModel.lastReceiptTransaction.collectAsStateWithLifecycle()
    val isReceiptCopy by viewModel.isReceiptCopy.collectAsStateWithLifecycle()
    val posSubTabIndex by viewModel.posSubTabIndex.collectAsStateWithLifecycle()
    val showCloseShiftDialog by viewModel.showCloseShiftDialog.collectAsStateWithLifecycle()
    val showShiftMustCloseForLogoutDialog by viewModel.showShiftMustCloseForLogoutDialog.collectAsStateWithLifecycle()
    val pendingLogoutAfterClose by viewModel.pendingLogoutAfterClose.collectAsStateWithLifecycle()

    val ingredientOpnames by viewModel.ingredientOpnames.collectAsStateWithLifecycle()
    val purchaseRequisitions by viewModel.purchaseRequisitions.collectAsStateWithLifecycle()
    val draftRequisitions by viewModel.draftRequisitions.collectAsStateWithLifecycle()
    val incomingApprovalRequisitions by viewModel.incomingApprovalRequisitions.collectAsStateWithLifecycle()
    val approvedAwaitingReceiptCount by viewModel.approvedAwaitingReceiptCount.collectAsStateWithLifecycle()
    val hasSubmittedSoForCurrentShift by viewModel.hasSubmittedSoForCurrentShift.collectAsStateWithLifecycle()
    val warehouseBadgeCount = lowStockProducts.size + draftRequisitions.size + approvedAwaitingReceiptCount
    val dashboardBadgeCount = incomingApprovalRequisitions.size

    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val selectedAiPersona by viewModel.selectedAiPersona.collectAsStateWithLifecycle()
    val isAiThinking by viewModel.isAiThinking.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var hasNotifPermission by remember {
        mutableStateOf(LowStockNotifier.hasNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted && lowStockProducts.isNotEmpty()) {
            LowStockNotifier.notifyLowStock(context, lowStockProducts)
        }
    }

    val exportXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        uri?.let { viewModel.exportXlsxToUri(it) }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let { viewModel.exportCsvToUri(it) }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importCsvFromUri(it) }
    }

    val importLoyverseLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importLoyverseSalesCsv(it) }
    }

    val exportBackupJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportBackupJsonToUri(it) }
    }

    val restoreBackupJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.restoreBackupJsonFromUri(it) }
    }

    val exportFinancialXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        uri?.let { viewModel.exportFinancialXlsxToUri(it) }
    }

    val importFinancialXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importFinancialXlsxFromUri(it) }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(syncError) {
        val err = syncError
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar("Sinkronisasi Cloud: $err")
            viewModel.dismissSyncError()
        }
    }

    val activeUser = currentUser
    if (activeUser == null) {
        LoginScreen(
            googleEmail = firebaseUser.email ?: firebaseUser.displayName,
            isOnline = isOnline,
            pendingSyncCount = pendingSyncCount,
            rememberedAccounts = rememberedAccounts,
            isLoading = isAuthenticating,
            errorMessage = loginError,
            onLogin = { id, pw -> viewModel.loginStaff(id, pw) },
            onQuickLogin = { acc -> viewModel.quickLoginRemembered(acc) },
            onForgetRemembered = { id -> viewModel.forgetRememberedAccount(id) },
            onClearError = { viewModel.clearLoginError() },
            onSwitchGoogleAccount = {
                viewModel.logoutStaffRole(force = true)
                signOutGoogle(credentialManager = credentialManager, scope = scope)
            }
        )
        return
    }

    val role = activeUser.roleEnum()
    val allowedTabs = viewModel.allowedTabsFor(role)
    val defaultTab = allowedTabs.first()

    BackHandler(enabled = selectedTab != defaultTab) {
        viewModel.selectTab(defaultTab)
    }

    BackHandler(
        enabled = selectedTab == defaultTab &&
            role == UserRole.KARYAWAN &&
            activeOpenShift != null &&
            posSubTabIndex == 0
    ) {
        viewModel.requestLogoutStaffRole()
    }

    val requestNotifPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val launchExportXlsx: () -> Unit = {
        exportXlsxLauncher.launch("Tumuwuh_NiagaFlow_${System.currentTimeMillis() / 1000}.xlsx")
    }
    val launchExportCsv: () -> Unit = {
        exportCsvLauncher.launch("Tumuwuh_Stok_${System.currentTimeMillis() / 1000}.csv")
    }
    val launchImportCsv: () -> Unit = {
        importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "application/csv", "*/*"))
    }
    val launchImportLoyverseCsv: () -> Unit = {
        importLoyverseLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "application/csv", "*/*"))
    }
    val launchExportBackupJson: () -> Unit = {
        exportBackupJsonLauncher.launch("Tumuwuh_Backup_${System.currentTimeMillis() / 1000}.json")
    }
    val launchRestoreBackupJson: () -> Unit = {
        restoreBackupJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }
    val launchShareExcel: () -> Unit = {
        viewModel.createShareExcelIntent { intent ->
            context.startActivity(intent)
        }
    }
    val launchExportFinancialXlsx: () -> Unit = {
        exportFinancialXlsxLauncher.launch("Rekapitulasi_Tumuwuh_${selectedFinanceMonth}.xlsx")
    }
    val launchShareFinancialXlsx: () -> Unit = {
        viewModel.createShareFinancialExcelIntent { intent ->
            context.startActivity(intent)
        }
    }
    val launchImportFinancialXlsx: () -> Unit = {
        importFinancialXlsxLauncher.launch(
            arrayOf(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/octet-stream",
                "*/*"
            )
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(activeUser.staffId) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                        viewModel.recordUserActivity()
                    }
                }
            }
    ) {
        val useNavigationRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Column {
                            Text(
                                text = "Tumuwuh • ${selectedTab.label}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${activeUser.fullName} (${activeUser.staffId})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = role.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        SyncStatusPill(
                            isOnline = isOnline,
                            pendingCount = pendingSyncCount,
                            onClick = { viewModel.triggerManualSync() },
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        IconButton(
                            onClick = { viewModel.requestLogoutStaffRole() },
                            modifier = Modifier.testTag("logout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Ganti peran atau keluar akun"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        allowedTabs.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        warehouseBadgeCount = warehouseBadgeCount,
                                        dashboardBadgeCount = dashboardBadgeCount
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        allowedTabs.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        warehouseBadgeCount = warehouseBadgeCount,
                                        dashboardBadgeCount = dashboardBadgeCount
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 980.dp).fillMaxSize()) {
                        when (selectedTab) {
                            AppTab.FINANCE -> {
                                FinancialRecapScreen(
                                    selectedMonthKey = selectedFinanceMonth,
                                    recap = financialRecapSummary,
                                    comparison = monthComparisonSummary,
                                    masterMenu = masterMenu,
                                    dailyLedgers = dailyCashLedgers,
                                    monthlyInputs = monthlyFinanceInputs,
                                    onSelectMonth = { viewModel.selectFinanceMonth(it) },
                                    onUpdateComparisonConfig = { mA, mB, same, cutoff ->
                                        viewModel.updateComparisonConfig(mA, mB, same, cutoff)
                                    },
                                    onUpdateMenuPrice = { item, newPrice ->
                                        viewModel.saveMasterMenuPrice(item, newPrice)
                                    },
                                    onSaveMonthlyInput = { input ->
                                        viewModel.saveMonthlyFinanceInput(input)
                                    },
                                    onSaveCashEntry = { dateKey, online, fee, bahan, lainnya, notes ->
                                        viewModel.saveDailyCashLedger(dateKey, online, fee, bahan, lainnya, notes)
                                    },
                                    onExportFinancialXlsx = launchExportFinancialXlsx,
                                    onShareFinancialXlsx = launchShareFinancialXlsx,
                                    onImportFinancialXlsx = launchImportFinancialXlsx
                                )
                            }

                            AppTab.DASHBOARD -> {
                                ManagementDashboardScreen(
                                    analytics = analytics,
                                    posSummary = posManagementSummary,
                                    posPeriodFilter = posPeriodFilter,
                                    posCustomStartDate = posCustomStartDate,
                                    posCustomEndDate = posCustomEndDate,
                                    posUnitFilter = posUnitFilter,
                                    selectedPosUnitDetail = selectedPosUnitDetail,
                                    masterMenu = masterMenu,
                                    ingredients = ingredients,
                                    menuRecipes = menuRecipes,
                                    shiftSessions = shiftSessions,
                                    posTransactions = posTransactions,
                                    posSettings = posSettings,
                                    products = products,
                                    lowStockProducts = lowStockProducts,
                                    procurements = procurements,
                                    staffAccounts = staffAccounts,
                                    loginHistory = loginHistory,
                                    auditLogs = auditLogs,
                                    needsNotificationPermission = !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                                    onRequestNotificationPermission = requestNotifPermission,
                                    onNavigateToWarehouse = { viewModel.selectTab(AppTab.WAREHOUSE) },
                                    onSelectPosPeriod = { viewModel.setPosPeriodFilter(it) },
                                    onSelectPosCustomRange = { s, e -> viewModel.setPosCustomDateRange(s, e) },
                                    onSelectPosUnitFilter = { viewModel.setPosUnitFilter(it) },
                                    onSelectPosUnitDetail = { viewModel.selectPosUnitDetail(it) },
                                    onVoidPosTransaction = { id, pin, reason -> viewModel.voidPosTransaction(id, pin, reason) },
                                    onSaveMenuWithRecipes = { menu, lines -> viewModel.saveMenuWithRecipes(menu, lines) },
                                    onToggleMenuActive = { id, act -> viewModel.toggleMenuActive(id, act) },
                                    onSavePosSettings = { st, newPin -> viewModel.savePosSettings(st, newPin) },
                                    onExportXlsx = launchExportXlsx,
                                    onExportCsv = launchExportCsv,
                                    onImportCsv = launchImportCsv,
                                    onImportLoyverseCsv = launchImportLoyverseCsv,
                                    onExportBackupJson = launchExportBackupJson,
                                    onRestoreBackupJson = launchRestoreBackupJson,
                                    onShareExcel = launchShareExcel,
                                    onSaveStaffAccount = { id, name, staffRole, pw, active ->
                                        viewModel.saveStaffAccount(id, name, staffRole, pw, active)
                                    },
                                    purchaseRequisitions = purchaseRequisitions,
                                    ingredientOpnames = ingredientOpnames,
                                    onApproveRequisition = { reqId, adjustedItems, note ->
                                        viewModel.approveRequisition(reqId, adjustedItems, note)
                                    },
                                    onRejectRequisition = { reqId, reasonNote ->
                                        viewModel.rejectRequisition(reqId, reasonNote)
                                    }
                                )
                            }

                            AppTab.POS -> {
                                PosSalesScreen(
                                    currentStaffId = activeUser.staffId,
                                    currentStaffName = activeUser.fullName,
                                    isManagement = role == UserRole.MANAJEMEN,
                                    canOpenWarehouse = role == UserRole.MANAJEMEN,
                                    masterMenu = masterMenu,
                                    ingredients = ingredients,
                                    menuRecipes = menuRecipes,
                                    activeOpenShift = activeOpenShift,
                                    shiftSessions = shiftSessions,
                                    shiftCashMovements = shiftCashMovements,
                                    posTransactions = posTransactions,
                                    openBonTransactions = openBonTransactions,
                                    posCartLines = posCartLines,
                                    posSettings = posSettings,
                                    lastReceiptTransaction = lastReceiptTransaction,
                                    isReceiptCopy = isReceiptCopy,
                                    lowStockProducts = lowStockProducts,
                                    dailyMenuSales = dailyMenuSales,
                                    needsNotificationPermission = !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                                    onRequestNotificationPermission = requestNotifPermission,
                                    onNavigateToWarehouse = { viewModel.selectTab(AppTab.WAREHOUSE) },
                                    subTabIndex = posSubTabIndex,
                                    onSelectSubTab = { viewModel.selectPosSubTab(it) },
                                    showCloseShiftDialog = showCloseShiftDialog,
                                    pendingLogoutAfterClose = pendingLogoutAfterClose,
                                    onOpenCloseShiftDialog = { viewModel.openCloseShiftDialog() },
                                    onDismissCloseShiftDialog = { viewModel.dismissCloseShiftDialog() },
                                    onOpenShift = { shiftNo, openCash -> viewModel.openShift(shiftNo, openCash) },
                                    onCloseShift = { shiftId, physCash, notes -> viewModel.closeShift(shiftId, physCash, notes) },
                                    onAddMenuToCart = { viewModel.addMenuToPosCart(it) },
                                    onUpdateCartQty = { id, delta -> viewModel.updatePosCartQty(id, delta) },
                                    onUpdateCartNote = { id, note -> viewModel.updatePosCartNote(id, note) },
                                    onClearCart = { viewModel.clearPosCart() },
                                    onSubmitCheckout = { custName, discLabel, discAmt, discPin, pinIn, method, cashIn, splitCash, plat, commPct ->
                                        viewModel.submitPosCheckout(
                                            customerName = custName,
                                            discountLabel = discLabel,
                                            discountAmount = discAmt,
                                            discountRequiresPin = discPin,
                                            managementPinInput = pinIn,
                                            paymentMethod = method,
                                            cashTendered = cashIn,
                                            splitCashAmount = splitCash,
                                            onlinePlatform = plat,
                                            onlineCommissionPct = commPct
                                        )
                                    },
                                    onSettleBon = { txId, method, payAmt, cashIn ->
                                        viewModel.settleBon(txId, method, payAmt, cashIn)
                                    },
                                    onRecordCashMovement = { type, cat, amt, notes ->
                                        viewModel.recordShiftCashMovement(type, cat, amt, notes)
                                    },
                                    onVoidTransaction = { txId, pin, reason ->
                                        viewModel.voidPosTransaction(txId, pin, reason)
                                    },
                                    onOpenReceiptPreview = { tx, copy ->
                                        viewModel.openReceiptPreview(tx, copy)
                                    },
                                    onDismissReceiptPreview = { viewModel.dismissReceiptPreview() },
                                    onPrintReceipt = { tx, copy -> viewModel.printReceipt(tx, copy) },
                                    onShareReceipt = { tx, copy ->
                                        viewModel.shareReceiptText(tx, copy) { intent ->
                                            context.startActivity(intent)
                                        }
                                    },
                                    onRecordDailyMenuSale = { dateKey, menuItem, cashQty, qrisQty ->
                                        viewModel.recordDailyMenuSale(dateKey, menuItem, cashQty, qrisQty)
                                    },
                                    ingredientOpnames = ingredientOpnames,
                                    hasSubmittedSoForCurrentShift = hasSubmittedSoForCurrentShift,
                                    onSubmitIngredientSo = { countsByIngId, notes ->
                                        viewModel.submitIngredientStockOpname(countsByIngId, notes)
                                    }
                                )
                            }

                            AppTab.WAREHOUSE -> {
                                WarehouseScreen(
                                    products = products,
                                    lowStockProducts = lowStockProducts,
                                    procurements = procurements,
                                    opnames = opnames,
                                    dailyCashLedgers = dailyCashLedgers,
                                    ingredients = ingredients,
                                    menuRecipes = menuRecipes,
                                    masterMenu = masterMenu,
                                    stockMutations = stockMutations,
                                    needsNotificationPermission = !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                                    onRequestNotificationPermission = requestNotifPermission,
                                    onSaveIngredient = { viewModel.saveIngredient(it) },
                                    onRecordIngredientStockIn = { id, sup, qty, price, notes ->
                                        viewModel.recordIngredientStockIn(id, sup, qty, price, notes)
                                    },
                                    onRecordIngredientOpname = { id, phys, applyAdj, notes ->
                                        viewModel.recordIngredientOpname(id, phys, applyAdj, notes)
                                    },
                                    onSaveProduct = { id, sku, name, cat, unit, sell, cost, stock, min, rack, center, volMl, doseMl, billing ->
                                        viewModel.saveProduct(id, sku, name, cat, unit, sell, cost, stock, min, rack, center, volMl, doseMl, billing)
                                    },
                                    onRecordOpname = { prod, physical, notes, applyAdj ->
                                        viewModel.recordStockOpname(prod, physical, notes, applyAdj)
                                    },
                                    onCreateProcurement = { prod, qty, supplier, notes ->
                                        viewModel.createProcurementRequest(prod, qty, supplier, notes)
                                    },
                                    onAdvanceProcurement = { order, nextStatus, resi ->
                                        viewModel.advanceProcurementStage(order, nextStatus, resi)
                                    },
                                    onSaveCashExpense = { dateKey, bahan, lainnya, notes ->
                                        viewModel.saveWarehouseDailyExpense(dateKey, bahan, lainnya, notes)
                                    },
                                    onExportXlsx = launchExportXlsx,
                                    onExportCsv = launchExportCsv,
                                    onImportCsv = launchImportCsv,
                                    purchaseRequisitions = purchaseRequisitions,
                                    onSaveRequisitionDraftItems = { reqId, items, reasonNote ->
                                        viewModel.saveRequisitionDraftItems(reqId, items, reasonNote)
                                    },
                                    onAddManualIngredientToDraft = { reqId, ing, packQty ->
                                        viewModel.addManualIngredientToDraft(reqId, ing, packQty)
                                    },
                                    onRemoveItemFromRequisitionDraft = { reqId, ingId ->
                                        viewModel.removeItemFromRequisitionDraft(reqId, ingId)
                                    },
                                    onSubmitRequisitionToManagement = { reqId, reason ->
                                        viewModel.submitRequisitionToManagement(reqId, reason)
                                    },
                                    onReceiveApprovedRequisitionStock = { reqId, inputs, supplier, notes ->
                                        viewModel.receiveApprovedRequisitionStock(reqId, inputs, supplier, notes)
                                    }
                                )
                            }

                            AppTab.AI_BOT -> {
                                AiChatbotScreen(
                                    activeRole = role,
                                    isOnline = isOnline,
                                    pendingSyncCount = pendingSyncCount,
                                    messages = chatMessages,
                                    selectedPersona = selectedAiPersona,
                                    isThinking = isAiThinking,
                                    isFirebaseConnected = viewModel.isAiFirebaseConnected,
                                    onSelectPersona = { viewModel.selectAiPersona(it) },
                                    onSendMessage = { prompt, bmp, doc ->
                                        viewModel.sendChatMessage(prompt, bmp, doc)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val openShift = activeOpenShift
    if (showShiftMustCloseForLogoutDialog && openShift != null) {
        val isKaryawan = role == UserRole.KARYAWAN
        AlertDialog(
            onDismissRequest = { viewModel.dismissShiftMustCloseDialog() },
            icon = {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = if (isKaryawan) "Wajib Tutup Shift Sebelum Keluar" else "Shift ${openShift.shiftNumber} Masih Terbuka"
                )
            },
            text = {
                Text(
                    text = if (isKaryawan) {
                        "Shift ${openShift.shiftNumber} masih aktif (${openShift.transactionCount} transaksi • Kas seharusnya ${formatRupiah(openShift.kasSeharusnya)}).\n\nKaryawan wajib menutup shift dan menghitung uang laci terlebih dahulu sebelum keluar dari akun."
                    } else {
                        "Anda masih memiliki Shift ${openShift.shiftNumber} yang terbuka (${openShift.transactionCount} transaksi). Tutup shift sekarang sebelum keluar atau keluar sementara?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.proceedToCloseShiftForLogout() },
                    modifier = Modifier.testTag("confirm_go_to_close_shift_button")
                ) {
                    Text("Tutup Shift Sekarang")
                }
            },
            dismissButton = {
                if (isKaryawan) {
                    TextButton(
                        onClick = { viewModel.dismissShiftMustCloseDialog() },
                        modifier = Modifier.testTag("dismiss_shift_must_close_button")
                    ) {
                        Text("Batal")
                    }
                } else {
                    TextButton(
                        onClick = { viewModel.logoutStaffRole(force = true) },
                        modifier = Modifier.testTag("force_logout_mgmt_button")
                    ) {
                        Text("Keluar Sementara")
                    }
                }
            }
        )
    }
}

@Composable
private fun TabIconWithBadge(
    tab: AppTab,
    selected: Boolean,
    warehouseBadgeCount: Int,
    dashboardBadgeCount: Int
) {
    val icon = when (tab) {
        AppTab.FINANCE -> if (selected) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
        AppTab.DASHBOARD -> if (selected) Icons.Filled.Analytics else Icons.Outlined.Analytics
        AppTab.POS -> if (selected) Icons.Filled.PointOfSale else Icons.Outlined.PointOfSale
        AppTab.WAREHOUSE -> if (selected) Icons.Filled.Warehouse else Icons.Outlined.Warehouse
        AppTab.AI_BOT -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
    }

    val badgeCount = when (tab) {
        AppTab.WAREHOUSE -> warehouseBadgeCount
        AppTab.DASHBOARD -> dashboardBadgeCount
        else -> 0
    }

    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
