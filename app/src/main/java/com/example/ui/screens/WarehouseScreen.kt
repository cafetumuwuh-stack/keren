package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.data.finance.PosOperationsCalculator
import com.example.data.model.DailyCashLedgerEntity
import com.example.data.model.IngredientEntity
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuRecipeLineEntity
import com.example.data.model.ProcurementOrderEntity
import com.example.data.model.ProcurementStatus
import com.example.data.model.ProductEntity
import com.example.data.model.PurchaseRequisitionEntity
import com.example.data.model.PurchaseRequisitionItem
import com.example.data.model.RequisitionStatus
import com.example.data.model.StockMutationEntity
import com.example.data.model.StockOpnameEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LowStockAlertBanner
import com.example.ui.components.ProcurementStatusChip
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatRupiah
import com.example.ui.theme.CopperContainerDark
import com.example.ui.theme.CopperOnContainer
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SageContainerDark
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.SageOnContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarehouseScreen(
    products: List<ProductEntity>,
    lowStockProducts: List<ProductEntity>,
    procurements: List<ProcurementOrderEntity>,
    opnames: List<StockOpnameEntity>,
    dailyCashLedgers: List<DailyCashLedgerEntity>,
    ingredients: List<IngredientEntity>,
    menuRecipes: List<MenuRecipeLineEntity>,
    masterMenu: List<MasterMenuItemEntity>,
    stockMutations: List<StockMutationEntity>,
    needsNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onSaveIngredient: (IngredientEntity) -> Unit,
    onRecordIngredientStockIn: (ingredientId: String, supplier: String, addedQty: Double, totalPrice: Long, notes: String) -> Unit,
    onRecordIngredientOpname: (ingredientId: String, physicalQty: Double, applyAdjustment: Boolean, notes: String) -> Unit,
    onSaveProduct: (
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
    ) -> Unit,
    onRecordOpname: (
        product: ProductEntity,
        physicalStock: Int,
        notes: String,
        applyAdjustment: Boolean
    ) -> Unit,
    onCreateProcurement: (ProductEntity, quantity: Int, supplier: String, notes: String) -> Unit,
    onAdvanceProcurement: (ProcurementOrderEntity, ProcurementStatus, trackingNumber: String) -> Unit,
    onSaveCashExpense: (dateKey: String, expenseBahan: Long, expenseLainnya: Long, notes: String) -> Unit,
    onExportXlsx: () -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    purchaseRequisitions: List<PurchaseRequisitionEntity> = emptyList(),
    onSaveRequisitionDraftItems: (reqId: String?, items: List<PurchaseRequisitionItem>, reasonNote: String?) -> Unit = { _, _, _ -> },
    onAddManualIngredientToDraft: (reqId: String?, ingredient: IngredientEntity, packQty: Int) -> Unit = { _, _, _ -> },
    onRemoveItemFromRequisitionDraft: (reqId: String, ingredientId: String) -> Unit = { _, _ -> },
    onSubmitRequisitionToManagement: (reqId: String, reason: String) -> Unit = { _, _ -> },
    onReceiveApprovedRequisitionStock: (
        reqId: String,
        inputs: List<PosOperationsCalculator.ReceivedRequisitionInput>,
        supplierName: String,
        receiptNotes: String
    ) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    // 0 = Bahan BOM, 1 = Pengajuan Pembelian, 2 = Resep (Baca Saja), 3 = Stok Produk, 4 = PO, 5 = Kirim, 6 = Opname Produk, 7 = Kas
    var subTab by remember { mutableIntStateOf(0) }
    var selectedCashMonth by remember { mutableStateOf("2026-12") }
    var showLowStockOnly by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showAddProductDialog by remember { mutableStateOf(false) }
    var requestPoForProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var shippingDialogOrder by remember { mutableStateOf<ProcurementOrderEntity?>(null) }
    var opnameTargetProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showOpnamePickerDialog by remember { mutableStateOf(false) }

    val approvalAndShoppingList = remember(procurements) {
        procurements.filter {
            it.statusEnum() in listOf(
                ProcurementStatus.MENUNGGU_APPROVAL,
                ProcurementStatus.DISETUJUI,
                ProcurementStatus.BELANJA_PROSES,
                ProcurementStatus.DITOLAK
            )
        }
    }

    val shippingList = remember(procurements) {
        procurements.filter {
            it.statusEnum() in listOf(
                ProcurementStatus.DALAM_PENGIRIMAN,
                ProcurementStatus.DITERIMA
            )
        }
    }

    val visibleProducts = remember(products, showLowStockOnly) {
        if (showLowStockOnly) products.filter { it.isLowStock } else products
    }

    val totalWarehouseEquity = remember(products) { products.sumOf { it.equityValue } }
    val totalEstimatedCups = remember(products) { products.sumOf { it.estimatedCups ?: 0 } }
    val lowIngredientsCount = remember(ingredients) { ingredients.count { it.isLowStock } }
    val actionableRequisitionsCount = remember(purchaseRequisitions) {
        purchaseRequisitions.count {
            it.statusEnum() == RequisitionStatus.DRAFT || it.statusEnum() == RequisitionStatus.DISETUJUI
        }
    }

    val tabDefs = listOf(
        0 to if (lowIngredientsCount > 0) "Bahan BOM ($lowIngredientsCount)" else "Bahan BOM",
        1 to if (actionableRequisitionsCount > 0) "Pengajuan ($actionableRequisitionsCount)" else "Pengajuan",
        2 to "Resep (BOM)",
        3 to "Produk",
        4 to "PO",
        5 to "Kirim",
        6 to "Opname",
        7 to "Kas"
    )

    Column(modifier = modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabDefs, key = { it.first }) { (idx, label) ->
                FilterChip(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag(
                            when (idx) {
                                0 -> "warehouse_tab_ingredients"
                                1 -> "warehouse_tab_requisitions"
                                2 -> "warehouse_tab_recipes"
                                3 -> "warehouse_tab_inventory"
                                4 -> "warehouse_tab_procurement"
                                5 -> "warehouse_tab_shipping"
                                6 -> "warehouse_tab_opname"
                                else -> "warehouse_tab_cash"
                            }
                        )
                )
            }
        }

        when (subTab) {
            0 -> {
                WarehouseIngredientsTab(
                    ingredients = ingredients,
                    stockMutations = stockMutations,
                    onSaveIngredient = onSaveIngredient,
                    onRecordStockIn = onRecordIngredientStockIn,
                    onRecordOpname = onRecordIngredientOpname,
                    modifier = Modifier.weight(1f)
                )
            }

            1 -> {
                WarehouseRequisitionTab(
                    ingredients = ingredients,
                    requisitions = purchaseRequisitions,
                    onSaveDraftItems = onSaveRequisitionDraftItems,
                    onAddManualToDraft = onAddManualIngredientToDraft,
                    onRemoveItemFromDraft = onRemoveItemFromRequisitionDraft,
                    onSubmitToManagement = onSubmitRequisitionToManagement,
                    onReceiveApprovedStock = onReceiveApprovedRequisitionStock,
                    modifier = Modifier.weight(1f)
                )
            }

            2 -> {
                WarehouseReadOnlyRecipeTab(
                    masterMenu = masterMenu,
                    recipes = menuRecipes,
                    ingredients = ingredients,
                    modifier = Modifier.weight(1f)
                )
            }

            3 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        LowStockAlertBanner(
                            lowStockProducts = lowStockProducts,
                            needsNotificationPermission = needsNotificationPermission,
                            onRequestPermission = onRequestNotificationPermission,
                            onActionClick = { showLowStockOnly = true },
                            actionLabel = "Filter Menipis"
                        )
                    }

                    // Warehouse Equity & Cup Yield Card
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Nilai Equity Gudang Tumuwuh",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = formatRupiah(totalWarehouseEquity),
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${products.size} SKU aktif • Est. $totalEstimatedCups cup bahan bar siap saji",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = showLowStockOnly,
                                onClick = { showLowStockOnly = !showLowStockOnly },
                                label = { Text("Menipis (${lowStockProducts.size})") },
                                modifier = Modifier.testTag("warehouse_low_stock_filter")
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            FilledTonalButton(
                                onClick = { showAddProductDialog = true },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("warehouse_add_product_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Barang")
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onExportXlsx,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(".xlsx", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onExportCsv,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("CSV", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onImportCsv,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Impor", maxLines = 1)
                            }
                        }
                    }

                    if (visibleProducts.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Inventory,
                                title = "Tidak Ada Barang Ditampilkan",
                                subtitle = if (showLowStockOnly) {
                                    "Semua stok barang saat ini berada di atas batas minimum."
                                } else {
                                    "Tekan tombol + Barang untuk menambahkan inventaris baru."
                                }
                            )
                        }
                    } else {
                        items(visibleProducts, key = { it.id }) { product ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (product.isLowStock) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "${product.sku} • Rak ${product.warehouseRack}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Surface(
                                                    shape = MaterialTheme.shapes.small,
                                                    color = GoldContainerDark
                                                ) {
                                                    Text(
                                                        text = product.revenueCenter,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = GoldOnContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = product.name,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                        }
                                        IconButton(
                                            onClick = { editingProduct = product },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("edit_product_${product.sku}")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit harga & stok ${product.name}")
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    product.estimatedCups?.let { cups ->
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = SageContainerDark,
                                            modifier = Modifier.padding(bottom = 6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.LocalCafe,
                                                    contentDescription = null,
                                                    tint = SageOnContainer,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Est. $cups cup bisa dijual (${product.unitVolumeMl}ml/unit ÷ ${product.cupDoseMl}ml/cup)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SageOnContainer
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Stok: ${product.stock} ${product.unit} (Min: ${product.minStock})",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = if (product.isLowStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Modal ${formatRupiah(product.costPrice)} • Jual ${formatRupiah(product.sellPrice)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Equity: ${formatRupiah(product.equityValue)}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            horizontalAlignment = Alignment.End
                                        ) {
                                            FilledTonalButton(
                                                onClick = { requestPoForProduct = product },
                                                modifier = Modifier.testTag("request_po_${product.sku}")
                                            ) {
                                                Text("Ajukan PO")
                                            }
                                            OutlinedButton(
                                                onClick = { opnameTargetProduct = product }
                                            ) {
                                                Text("Opname")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            4 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (approvalAndShoppingList.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.ShoppingBag,
                                title = "Belum Ada PO Aktif",
                                subtitle = "Ajukan pengadaan stok dari tab Stok untuk memulai alur Approval Manajemen hingga Pengiriman."
                            )
                        }
                    } else {
                        items(approvalAndShoppingList, key = { it.id }) { order ->
                            val status = order.statusEnum()
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = order.poNumber,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        ProcurementStatusChip(status)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "${order.productName} (${order.quantity} unit)",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Supplier: ${order.supplierName} • Total ${formatRupiah(order.totalCost)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (order.notes.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = order.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))

                                    when (status) {
                                        ProcurementStatus.MENUNGGU_APPROVAL -> {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = {
                                                        onAdvanceProcurement(order, ProcurementStatus.DISETUJUI, "")
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .testTag("approve_po_${order.poNumber}")
                                                ) {
                                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Approve")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        onAdvanceProcurement(order, ProcurementStatus.DITOLAK, "")
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                ) {
                                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Tolak")
                                                }
                                            }
                                        }

                                        ProcurementStatus.DISETUJUI -> {
                                            Button(
                                                onClick = {
                                                    onAdvanceProcurement(order, ProcurementStatus.BELANJA_PROSES, "")
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("shop_po_${order.poNumber}")
                                            ) {
                                                Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Mulai Belanja ke Supplier")
                                            }
                                        }

                                        ProcurementStatus.BELANJA_PROSES -> {
                                            Button(
                                                onClick = { shippingDialogOrder = order },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("ship_po_${order.poNumber}")
                                            ) {
                                                Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Input Resi & Kirim ke Gudang")
                                            }
                                        }

                                        else -> Unit
                                    }
                                }
                            }
                        }
                    }
                }
            }

            5 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (shippingList.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.LocalShipping,
                                title = "Belum Ada Pengiriman",
                                subtitle = "PO yang sudah dibelanjakan dan dikirim akan tampil di sini dengan status berwarna."
                            )
                        }
                    } else {
                        items(shippingList, key = { it.id }) { order ->
                            val status = order.statusEnum()
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${order.poNumber} • Resi: ${order.shippingTracking.ifBlank { "-" }}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        ProcurementStatusChip(status)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "${order.productName} (+${order.quantity} stok)",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Supplier: ${order.supplierName} • ${formatDateTime(order.updatedAtMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    if (status == ProcurementStatus.DALAM_PENGIRIMAN) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Button(
                                            onClick = {
                                                onAdvanceProcurement(order, ProcurementStatus.DITERIMA, order.shippingTracking)
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("receive_po_${order.poNumber}")
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Konfirmasi Diterima (Tambah Stok)")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            6 -> {
                // Stock Opname Tab
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Stock Opname Gudang",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Bandingkan stok sistem vs stok fisik dan catat nilai selisih otomatis.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { showOpnamePickerDialog = true },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("new_opname_button")
                                ) {
                                    Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Opname")
                                }
                            }
                        }
                    }

                    if (opnames.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.FactCheck,
                                title = "Belum Ada Catatan Stock Opname",
                                subtitle = "Tekan tombol Opname atau pilih tombol Opname di kartu barang untuk mengecek selisih stok fisik."
                            )
                        }
                    } else {
                        items(opnames, key = { it.id }) { op ->
                            val (varBg, varFg) = when {
                                op.variance < 0 -> CoralContainerDark to CoralOnContainer
                                op.variance > 0 -> SageContainerDark to SageOnContainer
                                else -> GoldContainerDark to GoldOnContainer
                            }
                            val sign = if (op.variance > 0) "+${op.variance}" else op.variance.toString()

                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${op.sku} • ${formatDateTime(op.createdAtMillis)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Surface(shape = MaterialTheme.shapes.small, color = varBg) {
                                            Text(
                                                text = "Selisih: $sign ${op.unit}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = varFg,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(text = op.productName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Sistem: ${op.systemStock} ${op.unit} → Fisik: ${op.physicalStock} ${op.unit} • Nilai selisih: ${formatRupiah(op.varianceValue)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (op.notes.isNotBlank()) {
                                        Text(
                                            text = "Catatan: ${op.notes}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "Petugas: ${op.performedBy} • ${if (op.adjustmentApplied) "Stok disesuaikan" else "Audit saja"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (op.adjustmentApplied) SageEmerald else CopperOnContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                // Pengeluaran Bahan Baku & Lainnya Harian (Pergudangan)
                val availableMonths = remember(dailyCashLedgers, selectedCashMonth) {
                    (dailyCashLedgers.map { it.monthKey } + listOf("2026-12", "2026-11", selectedCashMonth))
                        .filter { Regex("^\\d{4}-\\d{2}$").matches(it) }
                        .distinct()
                        .sortedDescending()
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        androidx.compose.foundation.lazy.LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(availableMonths.size) { idx ->
                                val mKey = availableMonths[idx]
                                FilterChip(
                                    selected = selectedCashMonth == mKey,
                                    onClick = { selectedCashMonth = mKey },
                                    label = {
                                        Text(com.example.data.finance.FinancialRecapCalculator.formatMonthLabel(mKey))
                                    }
                                )
                            }
                        }
                    }
                    item {
                        DailyCashLedgerTabContent(
                            monthKey = selectedCashMonth,
                            ledgers = dailyCashLedgers,
                            isManagement = false,
                            onSaveCashEntry = { dateKey, _, _, bahan, lainnya, notes ->
                                onSaveCashExpense(dateKey, bahan, lainnya, notes)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddProductDialog) {
        ProductEditorDialog(
            initial = null,
            onDismiss = { showAddProductDialog = false },
            onSave = { id, sku, name, cat, unit, sell, cost, stock, min, rack, center, volMl, doseMl, billing ->
                onSaveProduct(id, sku, name, cat, unit, sell, cost, stock, min, rack, center, volMl, doseMl, billing)
                showAddProductDialog = false
            }
        )
    }

    editingProduct?.let { prod ->
        ProductEditorDialog(
            initial = prod,
            onDismiss = { editingProduct = null },
            onSave = { id, sku, name, cat, unit, sell, cost, stock, min, rack, center, volMl, doseMl, billing ->
                onSaveProduct(id, sku, name, cat, unit, sell, cost, stock, min, rack, center, volMl, doseMl, billing)
                editingProduct = null
            }
        )
    }

    requestPoForProduct?.let { prod ->
        CreateProcurementDialog(
            product = prod,
            onDismiss = { requestPoForProduct = null },
            onSubmit = { qty, supplier, notes ->
                onCreateProcurement(prod, qty, supplier, notes)
                requestPoForProduct = null
                subTab = 4
            }
        )
    }

    shippingDialogOrder?.let { order ->
        ShippingTrackingDialog(
            order = order,
            onDismiss = { shippingDialogOrder = null },
            onSubmit = { resi ->
                onAdvanceProcurement(order, ProcurementStatus.DALAM_PENGIRIMAN, resi)
                shippingDialogOrder = null
                subTab = 5
            }
        )
    }

    if (showOpnamePickerDialog) {
        OpnameProductPickerDialog(
            products = products,
            onDismiss = { showOpnamePickerDialog = false },
            onPick = { prod ->
                showOpnamePickerDialog = false
                opnameTargetProduct = prod
            }
        )
    }

    opnameTargetProduct?.let { prod ->
        StockOpnameDialog(
            product = prod,
            onDismiss = { opnameTargetProduct = null },
            onSubmit = { physical, notes, applyAdj ->
                onRecordOpname(prod, physical, notes, applyAdj)
                opnameTargetProduct = null
                subTab = 6
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorDialog(
    initial: ProductEntity?,
    onDismiss: () -> Unit,
    onSave: (
        id: String,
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
    ) -> Unit
) {
    var sku by remember { mutableStateOf(initial?.sku ?: "TMW-NEW") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Signature Bar") }
    var unit by remember { mutableStateOf(initial?.unit ?: "Pcs") }
    var rack by remember { mutableStateOf(initial?.warehouseRack ?: "BAR-A1") }
    var stockText by remember { mutableStateOf((initial?.stock ?: 20).toString()) }
    var minStockText by remember { mutableStateOf((initial?.minStock ?: 8).toString()) }
    var costText by remember { mutableStateOf((initial?.costPrice ?: 15_000L).toString()) }
    var sellText by remember { mutableStateOf((initial?.sellPrice ?: 28_000L).toString()) }
    var revenueCenter by remember { mutableStateOf(initial?.revenueCenter ?: "Bar") }
    var billingMode by remember { mutableStateOf(initial?.billingMode ?: "UNIT") }
    var unitVolText by remember { mutableStateOf((initial?.unitVolumeMl ?: 0).toString()) }
    var cupDoseText by remember { mutableStateOf((initial?.cupDoseMl ?: 0).toString()) }

    val centers = listOf("Bar", "GOR", "Billiard", "Tenant Luar")
    val billingModes = listOf("UNIT", "PER_JAM", "PAKET")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Barang Tumuwuh" else "Edit ${initial.sku}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it.uppercase() },
                        label = { Text("SKU") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rack,
                        onValueChange = { rack = it.uppercase() },
                        label = { Text("Rak") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Barang / Layanan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Kategori") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Satuan") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Text("Pusat Pendapatan", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    centers.forEach { c ->
                        FilterChip(
                            selected = revenueCenter == c,
                            onClick = { revenueCenter = c },
                            label = { Text(c) }
                        )
                    }
                }
                Text("Mode Penagihan", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    billingModes.forEach { mode ->
                        FilterChip(
                            selected = billingMode == mode,
                            onClick = { billingMode = mode },
                            label = { Text(mode) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.filter(Char::isDigit) },
                        label = { Text("Stok") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minStockText,
                        onValueChange = { minStockText = it.filter(Char::isDigit) },
                        label = { Text("Stok Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it.filter(Char::isDigit) },
                        label = { Text("Harga Modal/Unit") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sellText,
                        onValueChange = { sellText = it.filter(Char::isDigit) },
                        label = { Text("Harga Jual/Unit") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = unitVolText,
                        onValueChange = { unitVolText = it.filter(Char::isDigit) },
                        label = { Text("Isi/Unit (ml/gr)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cupDoseText,
                        onValueChange = { cupDoseText = it.filter(Char::isDigit) },
                        label = { Text("Takaran/Cup") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial?.id ?: "",
                        sku,
                        name,
                        category,
                        unit,
                        sellText.toLongOrNull() ?: 0L,
                        costText.toLongOrNull() ?: 0L,
                        stockText.toIntOrNull() ?: 0,
                        minStockText.toIntOrNull() ?: 5,
                        rack,
                        revenueCenter,
                        unitVolText.toIntOrNull() ?: 0,
                        cupDoseText.toIntOrNull() ?: 0,
                        billingMode
                    )
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun OpnameProductPickerDialog(
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onPick: (ProductEntity) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Barang untuk Opname") },
        text = {
            LazyColumn(
                modifier = Modifier.height(300.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(products, key = { it.id }) { prod ->
                    Card(
                        onClick = { onPick(prod) },
                        shape = MaterialTheme.shapes.small,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prod.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${prod.sku} • Rak ${prod.warehouseRack}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${prod.stock} ${prod.unit}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun StockOpnameDialog(
    product: ProductEntity,
    onDismiss: () -> Unit,
    onSubmit: (physicalStock: Int, notes: String, applyAdjustment: Boolean) -> Unit
) {
    var physicalText by remember { mutableStateOf(product.stock.toString()) }
    var notes by remember { mutableStateOf("Pengecekan fisik gudang Tumuwuh") }
    var applyAdjustment by remember { mutableStateOf(true) }

    val physical = physicalText.toIntOrNull() ?: product.stock
    val variance = physical - product.stock
    val varianceValue = variance.toLong() * product.costPrice

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stock Opname • ${product.sku}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Stok di Sistem: ${product.stock} ${product.unit}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily)
                )
                OutlinedTextField(
                    value = physicalText,
                    onValueChange = { physicalText = it.filter(Char::isDigit) },
                    label = { Text("Stok Fisik Hasil Hitung (${product.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = when {
                        variance < 0 -> CoralContainerDark
                        variance > 0 -> SageContainerDark
                        else -> CopperContainerDark
                    }
                ) {
                    val sign = if (variance > 0) "+$variance" else variance.toString()
                    Text(
                        text = "Selisih: $sign ${product.unit} (${formatRupiah(varianceValue)})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            variance < 0 -> CoralOnContainer
                            variance > 0 -> SageOnContainer
                            else -> CopperOnContainer
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Selisih / Penyebab") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = applyAdjustment, onCheckedChange = { applyAdjustment = it })
                    Text(
                        text = "Sesuaikan stok sistem ke stok fisik",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(physical, notes, applyAdjustment) },
                modifier = Modifier.testTag("confirm_opname_button")
            ) {
                Text("Simpan Opname")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun CreateProcurementDialog(
    product: ProductEntity,
    onDismiss: () -> Unit,
    onSubmit: (qty: Int, supplier: String, notes: String) -> Unit
) {
    var qtyText by remember { mutableStateOf("20") }
    var supplier by remember { mutableStateOf("CV Roastery & Dairy Nusantara") }
    var notes by remember { mutableStateOf("Restock stok ${product.stock} ${product.unit}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajukan Pengadaan (PO)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${product.name} (${product.sku})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter(Char::isDigit) },
                    label = { Text("Jumlah Belanja (${product.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = supplier,
                    onValueChange = { supplier = it },
                    label = { Text("Nama Supplier") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Gudang") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(qtyText.toIntOrNull() ?: 0, supplier, notes) }) {
                Text("Kirim Pengajuan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun ShippingTrackingDialog(
    order: ProcurementOrderEntity,
    onDismiss: () -> Unit,
    onSubmit: (trackingNumber: String) -> Unit
) {
    var resi by remember { mutableStateOf("TMW-CARGO-${order.poNumber.takeLast(3)}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kirim & Input Nomor Resi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${order.poNumber} — ${order.productName}")
                OutlinedTextField(
                    value = resi,
                    onValueChange = { resi = it.uppercase() },
                    label = { Text("Nomor Resi Pengiriman") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(resi) }) {
                Text("Konfirmasi Pengiriman")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
