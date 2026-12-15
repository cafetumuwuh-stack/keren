package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLogEntity
import com.example.data.model.BreakdownRow
import com.example.data.model.BusinessUnit
import com.example.data.model.IngredientEntity
import com.example.data.model.IngredientStockOpnameRecord
import com.example.data.model.LoginHistoryEntity
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuRecipeLineEntity
import com.example.data.model.MonthlyGrowthPoint
import com.example.data.model.PosManagementSummary
import com.example.data.model.PosPeriodFilter
import com.example.data.model.PosTransactionEntity
import com.example.data.model.PosUnitDetailSummary
import com.example.data.model.ProcurementOrderEntity
import com.example.data.model.ProcurementStatus
import com.example.data.model.ProductEntity
import com.example.data.model.PurchaseRequisitionEntity
import com.example.data.model.PurchaseRequisitionItem
import com.example.data.model.RequisitionStatus
import com.example.data.model.ShiftSessionEntity
import com.example.data.model.StaffAccountEntity
import com.example.data.model.StorePosSettingsEntity
import com.example.data.model.UserRole
import com.example.ui.AnalyticsSummary
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LowStockAlertBanner
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatRupiah
import com.example.ui.theme.CopperContainerDark
import com.example.ui.theme.CopperOnContainer
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SageContainerDark
import com.example.ui.theme.SageOnContainer
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManagementDashboardScreen(
    analytics: AnalyticsSummary,
    posSummary: PosManagementSummary,
    posPeriodFilter: PosPeriodFilter,
    posCustomStartDate: String,
    posCustomEndDate: String,
    posUnitFilter: BusinessUnit?,
    selectedPosUnitDetail: PosUnitDetailSummary?,
    masterMenu: List<MasterMenuItemEntity>,
    ingredients: List<IngredientEntity>,
    menuRecipes: List<MenuRecipeLineEntity>,
    shiftSessions: List<ShiftSessionEntity>,
    posTransactions: List<PosTransactionEntity>,
    posSettings: StorePosSettingsEntity,
    products: List<ProductEntity>,
    lowStockProducts: List<ProductEntity>,
    procurements: List<ProcurementOrderEntity>,
    staffAccounts: List<StaffAccountEntity>,
    loginHistory: List<LoginHistoryEntity>,
    auditLogs: List<AuditLogEntity>,
    needsNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onNavigateToWarehouse: () -> Unit,
    onSelectPosPeriod: (PosPeriodFilter) -> Unit,
    onSelectPosCustomRange: (String, String) -> Unit,
    onSelectPosUnitFilter: (BusinessUnit?) -> Unit,
    onSelectPosUnitDetail: (BusinessUnit?) -> Unit,
    onVoidPosTransaction: (txId: String, pin: String, reason: String) -> Unit,
    onSaveMenuWithRecipes: (MasterMenuItemEntity, List<MenuRecipeLineEntity>) -> Unit,
    onToggleMenuActive: (String, Boolean) -> Unit,
    onSavePosSettings: (StorePosSettingsEntity, String?) -> Unit,
    onExportXlsx: () -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onImportLoyverseCsv: () -> Unit,
    onExportBackupJson: () -> Unit,
    onRestoreBackupJson: () -> Unit,
    onShareExcel: () -> Unit,
    onSaveStaffAccount: (staffId: String, fullName: String, role: UserRole, newPassword: String?, isActive: Boolean) -> Unit,
    purchaseRequisitions: List<PurchaseRequisitionEntity> = emptyList(),
    ingredientOpnames: List<IngredientStockOpnameRecord> = emptyList(),
    onApproveRequisition: (reqId: String, adjustedItems: List<PurchaseRequisitionItem>?, note: String) -> Unit = { _, _, _ -> },
    onRejectRequisition: (reqId: String, reasonNote: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    // 0 = POS Manajemen, 1 = Pengajuan Masuk, 2 = Barang & Menu, 3 = Ringkas, 4 = Laporan, 5 = Backup, 6 = Akun&Log
    var subTab by remember { mutableIntStateOf(0) }
    var editingStaff by remember { mutableStateOf<StaffAccountEntity?>(null) }
    var showCreateStaffDialog by remember { mutableStateOf(false) }

    val pendingApprovals = procurements.count { it.statusEnum() == ProcurementStatus.MENUNGGU_APPROVAL }
    val incomingRequisitionsCount = remember(purchaseRequisitions) {
        purchaseRequisitions.count { it.statusEnum() == RequisitionStatus.DIAJUKAN }
    }
    val growthSubtitle = analytics.monthGrowthPercent?.let { g ->
        val sign = if (g >= 0) "+" else ""
        "$sign${String.format(Locale.US, "%.1f", g)}% vs bulan lalu"
    } ?: "Data bulan perdana"

    val tabs = listOf(
        0 to "POS Unit",
        1 to if (incomingRequisitionsCount > 0) "Pengajuan ($incomingRequisitionsCount)" else "Pengajuan",
        2 to "Barang & Resep",
        3 to "Ringkas",
        4 to "Laporan",
        5 to "Backup",
        6 to "Akun & Log"
    )

    Column(modifier = modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs, key = { it.first }) { (idx, label) ->
                FilterChip(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag(
                            when (idx) {
                                0 -> "mgmt_tab_pos"
                                1 -> "mgmt_tab_approvals"
                                2 -> "mgmt_tab_menu"
                                3 -> "mgmt_tab_overview"
                                4 -> "mgmt_tab_reports"
                                5 -> "mgmt_tab_backup"
                                else -> "mgmt_tab_accounts"
                            }
                        )
                )
            }
        }

        if (incomingRequisitionsCount > 0 && subTab != 1) {
            Surface(
                onClick = { subTab = 1 },
                shape = MaterialTheme.shapes.medium,
                color = CopperContainerDark,
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("mgmt_incoming_req_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$incomingRequisitionsCount pengajuan pembelian baru dari Gudang menunggu persetujuan",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = CopperOnContainer,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Buka",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = GoldPrimary
                    )
                }
            }
        }

        when (subTab) {
            0 -> {
                ManagementPosSummaryTab(
                    summary = posSummary,
                    periodFilter = posPeriodFilter,
                    customStartDate = posCustomStartDate,
                    customEndDate = posCustomEndDate,
                    unitFilter = posUnitFilter,
                    selectedUnitDetail = selectedPosUnitDetail,
                    ingredients = ingredients,
                    shiftSessions = shiftSessions,
                    posTransactions = posTransactions,
                    auditLogs = auditLogs,
                    onSelectPeriod = onSelectPosPeriod,
                    onSelectCustomRange = onSelectPosCustomRange,
                    onSelectUnitFilter = onSelectPosUnitFilter,
                    onSelectUnitDetail = onSelectPosUnitDetail,
                    onVoidTransaction = onVoidPosTransaction,
                    onOpenAccountsAndLogTab = { subTab = 6 },
                    modifier = Modifier.weight(1f)
                )
            }

            1 -> {
                ManagementApprovalsTab(
                    requisitions = purchaseRequisitions,
                    ingredientOpnames = ingredientOpnames,
                    onApprove = onApproveRequisition,
                    onReject = onRejectRequisition,
                    modifier = Modifier.weight(1f)
                )
            }

            2 -> {
                ManagementMenuAndSettingsTab(
                    masterMenu = masterMenu,
                    ingredients = ingredients,
                    menuRecipes = menuRecipes,
                    posSettings = posSettings,
                    onSaveMenuWithRecipes = onSaveMenuWithRecipes,
                    onToggleMenuActive = onToggleMenuActive,
                    onSavePosSettings = onSavePosSettings,
                    modifier = Modifier.weight(1f)
                )
            }

            3 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        LowStockAlertBanner(
                            lowStockProducts = lowStockProducts,
                            needsNotificationPermission = needsNotificationPermission,
                            onRequestPermission = onRequestNotificationPermission,
                            onActionClick = onNavigateToWarehouse,
                            actionLabel = "Buka Gudang"
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MetricKpiCard(
                                    title = "Omzet Hari Ini",
                                    value = formatRupiah(analytics.todayRevenue),
                                    subtitle = "${analytics.todayTransactions} transaksi hari ini",
                                    icon = Icons.Default.Payments,
                                    modifier = Modifier.weight(1f),
                                    accentColor = MaterialTheme.colorScheme.primary
                                )
                                MetricKpiCard(
                                    title = "Omzet Bulan Ini",
                                    value = formatRupiah(analytics.currentMonthRevenue),
                                    subtitle = growthSubtitle,
                                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                                    modifier = Modifier.weight(1f),
                                    accentColor = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MetricKpiCard(
                                    title = "Total Profit",
                                    value = formatRupiah(analytics.totalProfitAllTime),
                                    subtitle = "Dari ${analytics.totalTransactionsAllTime} transaksi",
                                    icon = Icons.Default.AccountBalanceWallet,
                                    modifier = Modifier.weight(1f),
                                    accentColor = MaterialTheme.colorScheme.primary
                                )
                                MetricKpiCard(
                                    title = "Equity Gudang",
                                    value = formatRupiah(analytics.warehouseEquity),
                                    subtitle = "${products.size} SKU • ${lowStockProducts.size} kritis • $pendingApprovals PO",
                                    icon = Icons.Default.AccountBalance,
                                    modifier = Modifier.weight(1f),
                                    accentColor = if (lowStockProducts.isNotEmpty()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    item {
                        MonthlyGrowthChartCard(monthlyGrowth = analytics.monthlyGrowth)
                    }

                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Top Produk Tumuwuh", style = MaterialTheme.typography.titleMedium)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                if (analytics.topProducts.isEmpty()) {
                                    Text(
                                        text = "Belum ada penjualan produk tercatat.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    analytics.topProducts.forEachIndexed { idx, prod ->
                                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${idx + 1}. ${prod.name}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${prod.unitsSold} terjual • ${formatRupiah(prod.revenueEstimate)}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            4 -> {
                // Laporan Detail: Per Pusat Pendapatan, Metode Bayar, Shift, Rekap Harian
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        BreakdownSectionCard(
                            title = "Omzet per Pusat Pendapatan",
                            subtitle = "Bar, GOR, Billiard & Tenant Luar",
                            rows = analytics.byRevenueCenter,
                            emptyHint = "Belum ada penjualan di pusat pendapatan."
                        )
                    }
                    item {
                        BreakdownSectionCard(
                            title = "Omzet per Metode Pembayaran",
                            subtitle = "QRIS, Cash & Debit",
                            rows = analytics.byPaymentMethod,
                            emptyHint = "Belum ada pembayaran tercatat."
                        )
                    }
                    item {
                        BreakdownSectionCard(
                            title = "Omzet per Shift Operasional",
                            subtitle = "Shift 1 (Pagi), Shift 2 (Sore), Shift 3 (Malam)",
                            rows = analytics.byShift,
                            emptyHint = "Belum ada penjualan per shift."
                        )
                    }
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Rekapitulasi Harian", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Akumulasi: ${formatRupiah(analytics.totalRevenueAllTime)} (Profit ${formatRupiah(analytics.totalProfitAllTime)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                if (analytics.dailyRecap.isEmpty()) {
                                    Text(
                                        text = "Belum ada transaksi tercatat.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    analytics.dailyRecap.forEachIndexed { idx, row ->
                                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(row.dateLabel, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    text = "${row.transactionCount} transaksi • ${row.totalItemsSold} item",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = formatRupiah(row.revenue),
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                )
                                                Text(
                                                    text = "Laba ${formatRupiah(row.profit)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            5 -> {
                // Excel (.xlsx 7 sheet, CSV Stok, Loyverse POS CSV) & JSON Backup/Restore
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("Koneksi Excel & Impor Loyverse POS", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "Ekspor laporan 7-sheet .xlsx (Inventaris, Penjualan, Rekap Pusat/Shift, Growth, PO, Opname, Audit Log).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = onExportXlsx,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("export_xlsx_button")
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Ekspor .xlsx", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    FilledTonalButton(
                                        onClick = onShareExcel,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("share_xlsx_button")
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Bagikan", maxLines = 1)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = onExportCsv,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("export_csv_button")
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("CSV Stok", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = onImportCsv,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("import_csv_button")
                                    ) {
                                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Impor Stok", maxLines = 1)
                                    }
                                }

                                FilledTonalButton(
                                    onClick = onImportLoyverseCsv,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("import_loyverse_csv_button")
                                ) {
                                    Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Impor CSV Penjualan Loyverse POS")
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("Backup & Restore Memori Data (.json)", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "Cadangkan seluruh inventaris, penjualan, PO, stock opname, dan pusat pendapatan ke file .json.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = onExportBackupJson,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("export_backup_json_button")
                                    ) {
                                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Backup .json", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = onRestoreBackupJson,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("restore_backup_json_button")
                                    ) {
                                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Restore .json", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                // Akun, Riwayat Login Semua Akun, dan Audit Log (Khusus Manajemen)
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Kelola Akun ID & Password", style = MaterialTheme.typography.titleMedium)
                            }
                            FilledTonalButton(
                                onClick = { showCreateStaffDialog = true },
                                modifier = Modifier.testTag("add_staff_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Tambah")
                            }
                        }
                    }

                    items(staffAccounts, key = { it.staffId }) { staff ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = staff.staffId,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = if (staff.active) SageContainerDark else CoralContainerDark
                                        ) {
                                            Text(
                                                text = "${staff.roleEnum().label}${if (staff.active) "" else " • Nonaktif"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (staff.active) SageOnContainer else CoralOnContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(staff.fullName, style = MaterialTheme.typography.titleSmall)
                                }
                                IconButton(
                                    onClick = { editingStaff = staff },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("edit_staff_${staff.staffId}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Ubah atau nonaktifkan ${staff.staffId}")
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Riwayat Login Semua Akun", style = MaterialTheme.typography.titleMedium)
                        }
                    }

                    if (loginHistory.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.History,
                                title = "Belum Ada Riwayat Login",
                                subtitle = "Aktivitas login dan auto-logout 15 menit dari seluruh perangkat akan dicatat di sini."
                            )
                        }
                    } else {
                        items(loginHistory.take(15), key = { it.id }) { log ->
                            val (bg, fg) = when (log.status) {
                                "SUCCESS" -> SageContainerDark to SageOnContainer
                                "AUTO_LOGOUT" -> CopperContainerDark to CopperOnContainer
                                else -> CoralContainerDark to CoralOnContainer
                            }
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
                                        Text(
                                            text = "${log.staffId} (${log.role}) • ${log.fullName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${log.deviceName} • ${formatDateTime(log.createdAtMillis)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(shape = MaterialTheme.shapes.small, color = bg) {
                                        Text(
                                            text = log.status,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Audit Log Perubahan Data", style = MaterialTheme.typography.titleMedium)
                        }
                    }

                    if (auditLogs.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Security,
                                title = "Audit Log Masih Kosong",
                                subtitle = "Setiap perubahan stok, opname, PO, transaksi, dan akun tercatat otomatis untuk Manajemen."
                            )
                        }
                    } else {
                        items(auditLogs.take(25), key = { it.id }) { audit ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${audit.action} • ${audit.targetType}:${audit.targetId}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = formatDateTime(audit.createdAtMillis),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(audit.summary, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = "Oleh ${audit.actorName} (${audit.actorId} • ${audit.actorRole}) • ${audit.deviceName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateStaffDialog) {
        StaffAccountDialog(
            initial = null,
            onDismiss = { showCreateStaffDialog = false },
            onSave = { id, name, role, pw, active ->
                onSaveStaffAccount(id, name, role, pw, active)
                showCreateStaffDialog = false
            }
        )
    }

    editingStaff?.let { target ->
        StaffAccountDialog(
            initial = target,
            onDismiss = { editingStaff = null },
            onSave = { id, name, role, pw, active ->
                onSaveStaffAccount(id, name, role, pw, active)
                editingStaff = null
            }
        )
    }
}

@Composable
private fun BreakdownSectionCard(
    title: String,
    subtitle: String,
    rows: List<BreakdownRow>,
    emptyHint: String
) {
    val totalRev = rows.sumOf { it.revenue }.coerceAtLeast(1L)

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (rows.isEmpty()) {
                Text(emptyHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                rows.forEachIndexed { idx, row ->
                    if (idx > 0) Spacer(modifier = Modifier.height(10.dp))
                    val share = (row.revenue.toFloat() / totalRev.toFloat()).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${row.label} (${row.transactionCount}x)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formatRupiah(row.revenue),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { share },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyGrowthChartCard(monthlyGrowth: List<MonthlyGrowthPoint>) {
    val barColor = MaterialTheme.colorScheme.primary
    val profitColor = MaterialTheme.colorScheme.tertiary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Grafik Growth Bulanan", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Omzet (emas) vs estimasi profit (hijau) 6 bulan terakhir",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (monthlyGrowth.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada data bulanan untuk ditampilkan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val maxRev = (monthlyGrowth.maxOfOrNull { it.revenue } ?: 1L).coerceAtLeast(1L)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    val slotWidth = size.width / monthlyGrowth.size.coerceAtLeast(1)
                    val barWidth = (slotWidth * 0.42f).coerceAtMost(48.dp.toPx())
                    val maxBarHeight = size.height - 12.dp.toPx()

                    monthlyGrowth.forEachIndexed { idx, point ->
                        val centerX = slotWidth * idx + slotWidth / 2f
                        val revRatio = point.revenue.toFloat() / maxRev.toFloat()
                        val profitRatio = point.profit.toFloat() / maxRev.toFloat()

                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(centerX - barWidth / 2f, 6.dp.toPx()),
                            size = Size(barWidth, maxBarHeight),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                        val revHeight = (maxBarHeight * revRatio).coerceAtLeast(8f)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(centerX - barWidth / 2f, size.height - revHeight),
                            size = Size(barWidth, revHeight),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                        val profitHeight = (maxBarHeight * profitRatio).coerceAtLeast(4f)
                        drawRoundRect(
                            color = profitColor,
                            topLeft = Offset(centerX - barWidth * 0.25f, size.height - profitHeight),
                            size = Size(barWidth * 0.5f, profitHeight),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    monthlyGrowth.forEach { point ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = point.monthLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = point.growthPercent?.let {
                                    val sign = if (it >= 0) "+" else ""
                                    "$sign${String.format(Locale.US, "%.0f%%", it)}"
                                } ?: "Base",
                                style = MaterialTheme.typography.labelSmall,
                                color = if ((point.growthPercent ?: 0.0) >= 0.0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StaffAccountDialog(
    initial: StaffAccountEntity?,
    onDismiss: () -> Unit,
    onSave: (staffId: String, fullName: String, role: UserRole, newPassword: String?, isActive: Boolean) -> Unit
) {
    val isNew = initial == null
    var staffId by remember { mutableStateOf(initial?.staffId ?: "") }
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var selectedRole by remember { mutableStateOf(initial?.roleEnum() ?: UserRole.KARYAWAN) }
    var password by remember { mutableStateOf("") }
    var isActive by remember { mutableStateOf(initial?.active ?: true) }
    var roleExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isNew) "Buat ID & Password Staf" else "Edit Akun ${initial?.staffId}")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = staffId,
                    onValueChange = { if (isNew) staffId = it.uppercase() },
                    enabled = isNew,
                    label = { Text("ID Pengguna (mis. KRY02)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Nama Lengkap") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = roleExpanded,
                    onExpandedChange = { roleExpanded = !roleExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedRole.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Hak Akses") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = roleExpanded,
                        onDismissRequest = { roleExpanded = false }
                    ) {
                        UserRole.entries.forEach { role ->
                            DropdownMenuItem(
                                text = { Text("${role.label} — ${role.shortLabel}") },
                                onClick = {
                                    selectedRole = role
                                    roleExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = {
                        Text(if (isNew) "Password (min 6 karakter)" else "Password Baru (kosongkan jika tetap)")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Status Akun Aktif", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(staffId, fullName, selectedRole, password.ifBlank { null }, isActive)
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
