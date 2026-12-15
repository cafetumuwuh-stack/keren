package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.finance.PosOperationsCalculator
import com.example.data.model.CashMovementType
import com.example.data.model.DailyMenuSaleEntity
import com.example.data.model.IngredientEntity
import com.example.data.model.IngredientStockOpnameRecord
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuRecipeLineEntity
import com.example.data.model.MenuSegment
import com.example.data.model.PosCartLine
import com.example.data.model.PosCategory
import com.example.data.model.PosPaymentMethod
import com.example.data.model.PosTransactionEntity
import com.example.data.model.ProductEntity
import com.example.data.model.ShiftCashMovementEntity
import com.example.data.model.ShiftSessionEntity
import com.example.data.model.StorePosSettingsEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LowStockAlertBanner
import com.example.ui.components.formatRupiah
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.CopperContainerDark
import com.example.ui.theme.CopperOnContainer
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.InfoContainerDark
import com.example.ui.theme.InfoOnContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SageContainerDark
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.SageOnContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PosSalesScreen(
    currentStaffId: String,
    currentStaffName: String,
    isManagement: Boolean,
    canOpenWarehouse: Boolean,
    masterMenu: List<MasterMenuItemEntity>,
    ingredients: List<IngredientEntity>,
    menuRecipes: List<MenuRecipeLineEntity>,
    activeOpenShift: ShiftSessionEntity?,
    shiftSessions: List<ShiftSessionEntity>,
    shiftCashMovements: List<ShiftCashMovementEntity>,
    posTransactions: List<PosTransactionEntity>,
    openBonTransactions: List<PosTransactionEntity>,
    posCartLines: List<PosCartLine>,
    posSettings: StorePosSettingsEntity,
    lastReceiptTransaction: PosTransactionEntity?,
    isReceiptCopy: Boolean,
    lowStockProducts: List<ProductEntity>,
    dailyMenuSales: List<DailyMenuSaleEntity>,
    needsNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onNavigateToWarehouse: () -> Unit,
    subTabIndex: Int,
    onSelectSubTab: (Int) -> Unit,
    showCloseShiftDialog: Boolean,
    pendingLogoutAfterClose: Boolean,
    onOpenCloseShiftDialog: () -> Unit,
    onDismissCloseShiftDialog: () -> Unit,
    onOpenShift: (shiftNumber: Int, openingCash: Long) -> Unit,
    onCloseShift: (shiftId: String, physicalCash: Long, notes: String) -> Unit,
    onAddMenuToCart: (MasterMenuItemEntity) -> Unit,
    onUpdateCartQty: (menuId: String, delta: Int) -> Unit,
    onUpdateCartNote: (menuId: String, note: String) -> Unit,
    onClearCart: () -> Unit,
    onSubmitCheckout: (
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
    ) -> Unit,
    onSettleBon: (txId: String, method: PosPaymentMethod, payAmount: Long, cashTendered: Long) -> Unit,
    onRecordCashMovement: (type: CashMovementType, category: String, amount: Long, notes: String) -> Unit,
    onVoidTransaction: (txId: String, pin: String, reason: String) -> Unit,
    onOpenReceiptPreview: (PosTransactionEntity, isCopy: Boolean) -> Unit,
    onDismissReceiptPreview: () -> Unit,
    onPrintReceipt: (PosTransactionEntity, isCopy: Boolean) -> Unit,
    onShareReceipt: (PosTransactionEntity, isCopy: Boolean) -> Unit,
    onRecordDailyMenuSale: (dateKey: String, menu: MasterMenuItemEntity, cashQty: Int, qrisQty: Int) -> Unit,
    ingredientOpnames: List<IngredientStockOpnameRecord> = emptyList(),
    hasSubmittedSoForCurrentShift: Boolean = false,
    onSubmitIngredientSo: (countsByIngredientId: Map<String, Double>, notes: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    // 0 = Kasir, 1 = Bon, 2 = Kas, 3 = SO, 4 = Shift, 5 = Rekap Harian (Manajemen saja)
    BackHandler(enabled = subTabIndex != 0) {
        onSelectSubTab(0)
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Semua") }
    var customerName by remember { mutableStateOf("") }
    var paymentDialogInitialMethod by remember { mutableStateOf<PosPaymentMethod?>(null) }
    var showMobileCartDialog by remember { mutableStateOf(false) }

    val recipesByMenuId = remember(menuRecipes) { menuRecipes.groupBy { it.menuId } }
    val ingredientsById = remember(ingredients) { ingredients.associateBy { it.id } }

    val activeMenus = remember(masterMenu) {
        masterMenu.filter { it.active }
    }
    val hasGorItems = remember(activeMenus) {
        activeMenus.any { it.resolvedPosCategory().equals(PosCategory.GOR.label, ignoreCase = true) }
    }
    val categoryTabs = remember(hasGorItems) {
        if (hasGorItems) listOf("Semua", "Minuman", "Billiard", "Tambahan", "GOR")
        else listOf("Semua", "Minuman", "Billiard", "Tambahan")
    }

    val filteredMenus = remember(activeMenus, selectedCategory, searchQuery) {
        activeMenus.filter { item ->
            val matchCat = selectedCategory == "Semua" ||
                item.resolvedPosCategory().equals(selectedCategory, ignoreCase = true)
            val matchQuery = searchQuery.isBlank() ||
                item.name.contains(searchQuery, ignoreCase = true) ||
                item.resolvedBusinessUnit().contains(searchQuery, ignoreCase = true)
            matchCat && matchQuery
        }
    }

    val lowStockIngredients = remember(ingredients) {
        ingredients.filter { it.isLowStock }
    }

    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val cartQtyById = remember(posCartLines) { posCartLines.associate { it.menuItem.id to it.qty } }
    val cartTotal = remember(posCartLines) { posCartLines.sumOf { it.lineSubtotal } }
    val cartCount = remember(posCartLines) { posCartLines.sumOf { it.qty } }

    val posSubTabs = buildList {
        add(0 to "Kasir")
        add(1 to "Bon (${openBonTransactions.size})")
        add(2 to "Kas")
        val soLabel = when {
            hasSubmittedSoForCurrentShift -> "SO ✓"
            posSettings.requireSoBeforeCloseShift && activeOpenShift != null -> "SO •"
            else -> "SO"
        }
        add(3 to soLabel)
        add(4 to "Shift")
        if (isManagement) {
            add(5 to "Rekap")
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(posSubTabs, key = { it.first }) { (idx, label) ->
                FilterChip(
                    selected = subTabIndex == idx,
                    onClick = { onSelectSubTab(idx) },
                    label = { Text(label, maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag(
                            when (idx) {
                                0 -> "pos_subtab_kasir"
                                1 -> "pos_subtab_bon"
                                2 -> "pos_subtab_kas"
                                3 -> "pos_subtab_so"
                                4 -> "pos_subtab_shift"
                                else -> "pos_subtab_rekap"
                            }
                        )
                )
            }
        }

        when (subTabIndex) {
            0 -> {
                if (activeOpenShift == null) {
                    ShiftGateCard(
                        staffName = currentStaffName,
                        onOpenShift = onOpenShift,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    BoxWithConstraints(modifier = Modifier.weight(1f)) {
                        val isTabletLandscape = maxWidth >= 700.dp

                        Column(modifier = Modifier.fillMaxSize()) {
                            // Compact active shift strip
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, SageEmerald.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = SageEmerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Shift ${activeOpenShift.shiftNumber} · $currentStaffName · ${activeOpenShift.transactionCount} trx",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    TextButton(
                                        onClick = { onSelectSubTab(4) },
                                        modifier = Modifier.testTag("pos_quick_shift_btn")
                                    ) {
                                        Text("Rincian / Tutup")
                                    }
                                }
                            }

                            if (lowStockIngredients.isNotEmpty()) {
                                Surface(
                                    color = CopperContainerDark.copy(alpha = 0.7f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Bahan menipis: ${lowStockIngredients.take(3).joinToString { it.name }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CopperOnContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            if (isTabletLandscape) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    PosMenuBrowserPane(
                                        searchQuery = searchQuery,
                                        onSearchChange = { searchQuery = it },
                                        categoryTabs = categoryTabs,
                                        selectedCategory = selectedCategory,
                                        onSelectCategory = { selectedCategory = it },
                                        menus = filteredMenus,
                                        recipesByMenuId = recipesByMenuId,
                                        ingredientsById = ingredientsById,
                                        cartQtyById = cartQtyById,
                                        blockOutOfStock = posSettings.blockOutOfStock,
                                        onAddMenu = onAddMenuToCart,
                                        onUpdateQty = onUpdateCartQty,
                                        columns = 3,
                                        modifier = Modifier
                                            .weight(1.45f)
                                            .fillMaxHeight()
                                    )

                                    PosCartSummaryPanel(
                                        cartLines = posCartLines,
                                        customerName = customerName,
                                        onCustomerNameChange = { customerName = it },
                                        onUpdateQty = onUpdateCartQty,
                                        onUpdateNote = onUpdateCartNote,
                                        onClearCart = onClearCart,
                                        onOpenPayment = { method -> paymentDialogInitialMethod = method },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                            } else {
                                PosMenuBrowserPane(
                                    searchQuery = searchQuery,
                                    onSearchChange = { searchQuery = it },
                                    categoryTabs = categoryTabs,
                                    selectedCategory = selectedCategory,
                                    onSelectCategory = { selectedCategory = it },
                                    menus = filteredMenus,
                                    recipesByMenuId = recipesByMenuId,
                                    ingredientsById = ingredientsById,
                                    cartQtyById = cartQtyById,
                                    blockOutOfStock = posSettings.blockOutOfStock,
                                    onAddMenu = onAddMenuToCart,
                                    onUpdateQty = onUpdateCartQty,
                                    columns = 2,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp)
                                )

                                AnimatedVisibility(
                                    visible = posCartLines.isNotEmpty(),
                                    enter = slideInVertically { it } + fadeIn(),
                                    exit = fadeOut()
                                ) {
                                    Surface(
                                        tonalElevation = 8.dp,
                                        shadowElevation = 12.dp,
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { showMobileCartDialog = true },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("pos_open_cart_sheet_button")
                                            ) {
                                                Icon(Icons.Default.ShoppingCart, null, Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("$cartCount")
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = formatRupiah(cartTotal),
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = GoldPrimary
                                                )
                                                Text(
                                                    text = if (customerName.isNotBlank()) customerName else "Shift ${activeOpenShift.shiftNumber}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { paymentDialogInitialMethod = PosPaymentMethod.BON },
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CopperAmber),
                                                border = BorderStroke(1.dp, CopperAmber.copy(alpha = 0.65f)),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("pos_mobile_bon_button")
                                            ) {
                                                Text("Bon", fontWeight = FontWeight.Bold)
                                            }
                                            Button(
                                                onClick = { paymentDialogInitialMethod = PosPaymentMethod.CASH },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = GoldPrimary,
                                                    contentColor = GoldDarkText
                                                ),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("pos_checkout_button")
                                            ) {
                                                Icon(Icons.Default.Payments, null, Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Bayar", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                PosBonTab(
                    activeShift = activeOpenShift,
                    openBons = openBonTransactions,
                    onSettleBon = onSettleBon,
                    onViewReceipt = { tx -> onOpenReceiptPreview(tx, true) },
                    onOpenShiftClick = { onSelectSubTab(0) },
                    modifier = Modifier.weight(1f)
                )
            }

            2 -> {
                PosKasTab(
                    activeShift = activeOpenShift,
                    cashMovements = shiftCashMovements,
                    onRecordMovement = onRecordCashMovement,
                    onOpenShiftClick = { onSelectSubTab(0) },
                    modifier = Modifier.weight(1f)
                )
            }

            3 -> {
                PosStockOpnameTab(
                    activeShift = activeOpenShift,
                    currentStaffName = currentStaffName,
                    ingredients = ingredients,
                    ingredientOpnames = ingredientOpnames,
                    requireSoBeforeCloseShift = posSettings.requireSoBeforeCloseShift,
                    hasSubmittedSoForCurrentShift = hasSubmittedSoForCurrentShift,
                    onSubmitOpname = onSubmitIngredientSo,
                    modifier = Modifier.weight(1f)
                )
            }

            4 -> {
                PosShiftAndHistoryTab(
                    activeShift = activeOpenShift,
                    shiftSessions = shiftSessions,
                    posTransactions = posTransactions,
                    currentStaffId = currentStaffId,
                    isManagement = isManagement,
                    showCloseDialog = showCloseShiftDialog,
                    pendingLogoutAfterClose = pendingLogoutAfterClose,
                    onOpenCloseDialog = onOpenCloseShiftDialog,
                    onDismissCloseDialog = onDismissCloseShiftDialog,
                    onOpenShift = onOpenShift,
                    onCloseShift = onCloseShift,
                    onViewReceiptCopy = { tx -> onOpenReceiptPreview(tx, true) },
                    onVoidTransaction = onVoidTransaction,
                    requireSoBeforeCloseShift = posSettings.requireSoBeforeCloseShift,
                    hasSubmittedSoForCurrentShift = hasSubmittedSoForCurrentShift,
                    onNavigateToSoTab = { onSelectSubTab(3) },
                    modifier = Modifier.weight(1f)
                )
            }

            else -> {
                DailyMenuSalesInputTab(
                    currentStaffId = currentStaffId,
                    isManagement = isManagement,
                    defaultDateKey = todayKey,
                    masterMenu = masterMenu,
                    dailyMenuSales = dailyMenuSales,
                    lowStockProducts = lowStockProducts,
                    needsNotificationPermission = needsNotificationPermission,
                    canOpenWarehouse = canOpenWarehouse,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onNavigateToWarehouse = onNavigateToWarehouse,
                    onRecordDailyMenuSale = onRecordDailyMenuSale,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showMobileCartDialog) {
        AlertDialog(
            onDismissRequest = { showMobileCartDialog = false },
            title = { Text("Detail Keranjang") },
            text = {
                PosCartSummaryPanel(
                    cartLines = posCartLines,
                    customerName = customerName,
                    onCustomerNameChange = { customerName = it },
                    onUpdateQty = onUpdateCartQty,
                    onUpdateNote = onUpdateCartNote,
                    onClearCart = {
                        onClearCart()
                        showMobileCartDialog = false
                    },
                    onOpenPayment = { method ->
                        showMobileCartDialog = false
                        paymentDialogInitialMethod = method
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showMobileCartDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }

    paymentDialogInitialMethod?.let { initialMethod ->
        PosPaymentDialog(
            cartLines = posCartLines,
            initialMethod = initialMethod,
            initialCustomerName = customerName,
            settings = posSettings,
            onDismiss = { paymentDialogInitialMethod = null },
            onSubmitCheckout = { custName, discLabel, discAmt, discPinReq, pinInput, method, cashTendered, splitCash, platform, commPct ->
                onSubmitCheckout(
                    custName,
                    discLabel,
                    discAmt,
                    discPinReq,
                    pinInput,
                    method,
                    cashTendered,
                    splitCash,
                    platform,
                    commPct
                )
                customerName = ""
                paymentDialogInitialMethod = null
            }
        )
    }

    lastReceiptTransaction?.let { receiptTx ->
        PosReceiptDialog(
            tx = receiptTx,
            settings = posSettings,
            isCopy = isReceiptCopy,
            onPrint = { onPrintReceipt(receiptTx, isReceiptCopy) },
            onShare = { onShareReceipt(receiptTx, isReceiptCopy) },
            onDismiss = onDismissReceiptPreview
        )
    }
}

@Composable
private fun PosMenuBrowserPane(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    categoryTabs: List<String>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    menus: List<MasterMenuItemEntity>,
    recipesByMenuId: Map<String, List<MenuRecipeLineEntity>>,
    ingredientsById: Map<String, IngredientEntity>,
    cartQtyById: Map<String, Int>,
    blockOutOfStock: Boolean,
    onAddMenu: (MasterMenuItemEntity) -> Unit,
    onUpdateQty: (menuId: String, delta: Int) -> Unit,
    columns: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Cari menu bar, paket billiard, GOR...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pos_search_input")
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categoryTabs) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(cat, maxLines = 1) },
                    modifier = Modifier.testTag("pos_cat_${cat.lowercase()}")
                )
            }
        }

        if (menus.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.PointOfSale,
                title = "Menu Tidak Ditemukan",
                subtitle = "Coba kata kunci atau kategori lain."
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (columns >= 3) 152.dp else 156.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(menus, key = { it.id }) { menu ->
                    val avail = remember(menu, recipesByMenuId, ingredientsById) {
                        PosOperationsCalculator.evaluateMenuStockAvailability(menu, recipesByMenuId, ingredientsById)
                    }
                    val inCartQty = cartQtyById[menu.id] ?: 0
                    val blocked = blockOutOfStock && avail.isOutOfStock

                    PosMenuGridCard(
                        menu = menu,
                        inCartQty = inCartQty,
                        isOutOfStock = avail.isOutOfStock,
                        isLowStock = avail.isLowStock,
                        blocked = blocked,
                        onAdd = { onAddMenu(menu) },
                        onDecrement = { onUpdateQty(menu.id, -1) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PosMenuGridCard(
    menu: MasterMenuItemEntity,
    inCartQty: Int,
    isOutOfStock: Boolean,
    isLowStock: Boolean,
    blocked: Boolean,
    onAdd: () -> Unit,
    onDecrement: () -> Unit
) {
    val unitLabel = menu.resolvedBusinessUnit()
    Card(
        onClick = { if (!blocked) onAdd() },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (inCartQty > 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (inCartQty > 0) 1.5.dp else 1.dp,
            color = if (inCartQty > 0) GoldPrimary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmallTagPill(
                    label = unitLabel,
                    containerColor = when (unitLabel) {
                        "Bar" -> GoldContainerDark
                        "GOR" -> SageContainerDark
                        else -> InfoContainerDark
                    },
                    contentColor = when (unitLabel) {
                        "Bar" -> GoldOnContainer
                        "GOR" -> SageOnContainer
                        else -> InfoOnContainer
                    }
                )
                if (isOutOfStock) {
                    SmallTagPill("Habis", CoralContainerDark, CoralOnContainer)
                } else if (isLowStock) {
                    SmallTagPill("Stok tipis", CopperContainerDark, CopperOnContainer)
                }
            }

            Text(
                text = menu.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(40.dp)
            )

            Text(
                text = formatRupiah(menu.price),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (blocked) MaterialTheme.colorScheme.onSurfaceVariant else GoldPrimary
            )

            if (inCartQty == 0) {
                Button(
                    onClick = onAdd,
                    enabled = !blocked,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_menu_${menu.id}")
                ) {
                    Icon(Icons.Default.Add, null, Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (blocked) "Habis" else "Tambah")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDecrement,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Kurangi ${menu.name}")
                    }
                    Text(
                        text = "$inCartQty",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = GoldPrimary
                    )
                    IconButton(
                        onClick = onAdd,
                        enabled = !blocked,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Tambah ${menu.name}")
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallTagPill(
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = containerColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyMenuSalesInputTab(
    currentStaffId: String,
    isManagement: Boolean,
    defaultDateKey: String,
    masterMenu: List<MasterMenuItemEntity>,
    dailyMenuSales: List<DailyMenuSaleEntity>,
    lowStockProducts: List<ProductEntity>,
    needsNotificationPermission: Boolean,
    canOpenWarehouse: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onNavigateToWarehouse: () -> Unit,
    onRecordDailyMenuSale: (dateKey: String, menu: MasterMenuItemEntity, cashQty: Int, qrisQty: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDateKey by remember { mutableStateOf(defaultDateKey) }
    var showDatePicker by remember { mutableStateOf(false) }
    var segmentFilter by remember { mutableStateOf("Semua") }
    var menuSearch by remember { mutableStateOf("") }
    var selectedMenuId by remember { mutableStateOf<String?>(null) }
    var cashQtyText by remember { mutableStateOf("1") }
    var qrisQtyText by remember { mutableStateOf("0") }

    val activeMasterMenus = remember(masterMenu) {
        masterMenu.filter { it.active }
    }

    val filteredMenus = remember(activeMasterMenus, segmentFilter, menuSearch) {
        activeMasterMenus.filter { item ->
            val matchSeg = when (segmentFilter) {
                "Minuman" -> item.segmentEnum() == MenuSegment.MINUMAN
                "Billiard" -> item.segmentEnum() == MenuSegment.BILLIARD
                else -> true
            }
            val matchQuery = menuSearch.isBlank() || item.name.contains(menuSearch, ignoreCase = true)
            matchSeg && matchQuery
        }
    }

    val selectedMenu = remember(activeMasterMenus, filteredMenus, selectedMenuId) {
        activeMasterMenus.firstOrNull { it.id == selectedMenuId }
            ?: filteredMenus.firstOrNull()
            ?: activeMasterMenus.firstOrNull()
    }

    val cashQty = cashQtyText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val qrisQty = qrisQtyText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val unitPrice = selectedMenu?.price ?: 0L
    val previewCashTotal = cashQty.toLong() * unitPrice
    val previewQrisTotal = qrisQty.toLong() * unitPrice
    val previewDailyTurnover = previewCashTotal + previewQrisTotal

    val entriesForSelectedDate = remember(dailyMenuSales, selectedDateKey, isManagement, currentStaffId) {
        dailyMenuSales.filter { sale ->
            sale.dateKey == selectedDateKey &&
                (isManagement || sale.cashierId.equals(currentStaffId, ignoreCase = true))
        }
    }
    val dateCashSum = entriesForSelectedDate.sumOf { it.cashTotal }
    val dateQrisSum = entriesForSelectedDate.sumOf { it.qrisTotal }
    val dateTotalSum = entriesForSelectedDate.sumOf { it.dailyTurnover }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LowStockAlertBanner(
                lowStockProducts = lowStockProducts,
                needsNotificationPermission = needsNotificationPermission,
                onRequestPermission = onRequestNotificationPermission,
                onActionClick = if (canOpenWarehouse) onNavigateToWarehouse else null,
                actionLabel = "Cek Gudang"
            )
        }

        // Date & Daily Summary Header Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Penjualan Harian Menu ($selectedDateKey)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Otomatis memperbarui Data Cash Minuman & Billiard",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("daily_menu_date_button")
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = "Pilih Tanggal", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(selectedDateKey.takeLast(5), fontFamily = JetBrainsMonoFamily)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Cash", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                formatRupiah(dateCashSum),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                color = GoldPrimary
                            )
                        }
                        Column {
                            Text("QRIS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                formatRupiah(dateQrisSum),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                color = SageEmerald
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Omset Harian", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                formatRupiah(dateTotalSum),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Selected Menu Input & Auto Calculation Card
        if (selectedMenu != null) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                SmallTagPill(
                                    label = selectedMenu.segmentEnum().label,
                                    containerColor = if (selectedMenu.segmentEnum() == MenuSegment.MINUMAN) GoldContainerDark else InfoContainerDark,
                                    contentColor = if (selectedMenu.segmentEnum() == MenuSegment.MINUMAN) GoldOnContainer else InfoOnContainer
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = selectedMenu.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Harga Satuan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = formatRupiah(unitPrice),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = GoldPrimary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QtyStepperField(
                                label = "Order Cash",
                                qtyText = cashQtyText,
                                onQtyTextChange = { cashQtyText = it.filter(Char::isDigit) },
                                onDecrement = { cashQtyText = (cashQty - 1).coerceAtLeast(0).toString() },
                                onIncrement = { cashQtyText = (cashQty + 1).toString() },
                                testTagPrefix = "daily_cash_qty",
                                modifier = Modifier.weight(1f)
                            )
                            QtyStepperField(
                                label = "Order QRIS",
                                qtyText = qrisQtyText,
                                onQtyTextChange = { qrisQtyText = it.filter(Char::isDigit) },
                                onDecrement = { qrisQtyText = (qrisQty - 1).coerceAtLeast(0).toString() },
                                onIncrement = { qrisQtyText = (qrisQty + 1).toString() },
                                testTagPrefix = "daily_qris_qty",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Total Cash: ${formatRupiah(previewCashTotal)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
                                    )
                                    Text(
                                        text = "Total QRIS: ${formatRupiah(previewQrisTotal)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Omset Harian", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        text = formatRupiah(previewDailyTurnover),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = GoldPrimary
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onRecordDailyMenuSale(selectedDateKey, selectedMenu, cashQty, qrisQty)
                                cashQtyText = "1"
                                qrisQtyText = "0"
                            },
                            enabled = (cashQty + qrisQty) > 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_daily_menu_sale_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Simpan ke Data Cash", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Segment Filter & Search
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = menuSearch,
                    onValueChange = { menuSearch = it },
                    placeholder = { Text("Cari 22 menu Bar atau 5 paket Billiard...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_menu_search_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Semua", "Minuman", "Billiard").forEach { seg ->
                        FilterChip(
                            selected = segmentFilter == seg,
                            onClick = { segmentFilter = seg },
                            label = { Text(seg) }
                        )
                    }
                }
            }
        }

        // Master Menu Quick Picker Grid
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredMenus, key = { it.id }) { menu ->
                    val isSelected = selectedMenu?.id == menu.id
                    Card(
                        onClick = { selectedMenuId = menu.id },
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) GoldPrimary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.width(165.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = menu.segmentEnum().label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (menu.segmentEnum() == MenuSegment.MINUMAN) GoldPrimary else InfoOnContainer
                            )
                            Text(
                                text = menu.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatRupiah(menu.price),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldPrimary
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Input Tercatat Tanggal $selectedDateKey (${entriesForSelectedDate.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (entriesForSelectedDate.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.LocalCafe,
                    title = "Belum Ada Input Menu Tanggal Ini",
                    subtitle = "Pilih menu di atas, isi order Cash & QRIS, lalu tekan Simpan ke Data Cash."
                )
            }
        } else {
            items(entriesForSelectedDate, key = { it.id }) { sale ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SmallTagPill(
                                    label = sale.segmentEnum().label,
                                    containerColor = if (sale.segmentEnum() == MenuSegment.MINUMAN) GoldContainerDark else InfoContainerDark,
                                    contentColor = if (sale.segmentEnum() == MenuSegment.MINUMAN) GoldOnContainer else InfoOnContainer
                                )
                                Text(
                                    text = sale.menuName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Cash ${sale.cashQty} (${formatRupiah(sale.cashTotal)}) • QRIS ${sale.qrisQty} (${formatRupiah(sale.qrisTotal)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Oleh: ${sale.cashierName} (${sale.cashierId})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatRupiah(sale.dailyTurnover),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = GoldPrimary
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(selectedDateKey) {
            runCatching {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(selectedDateKey)?.time
            }.getOrNull() ?: System.currentTimeMillis()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            selectedDateKey = fmt.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun QtyStepperField(
    label: String,
    qtyText: String,
    onQtyTextChange: (String) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onDecrement,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("${testTagPrefix}_dec")
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Kurangi $label")
            }
            OutlinedTextField(
                value = qtyText,
                onValueChange = onQtyTextChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("${testTagPrefix}_input")
            )
            IconButton(
                onClick = onIncrement,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("${testTagPrefix}_inc")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah $label")
            }
        }
    }
}

