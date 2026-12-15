package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLogEntity
import com.example.data.model.BusinessUnit
import com.example.data.model.IngredientEntity
import com.example.data.model.PosManagementSummary
import com.example.data.model.PosOrderStatus
import com.example.data.model.PosPeriodFilter
import com.example.data.model.PosTransactionEntity
import com.example.data.model.PosUnitDetailSummary
import com.example.data.model.ShiftSessionEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatRupiah
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.CopperContainerDark
import com.example.ui.theme.CopperOnContainer
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralError
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.GoldContainerDark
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
fun ManagementPosSummaryTab(
    summary: PosManagementSummary,
    periodFilter: PosPeriodFilter,
    customStartDate: String,
    customEndDate: String,
    unitFilter: BusinessUnit?,
    selectedUnitDetail: PosUnitDetailSummary?,
    ingredients: List<IngredientEntity>,
    shiftSessions: List<ShiftSessionEntity>,
    posTransactions: List<PosTransactionEntity>,
    auditLogs: List<AuditLogEntity>,
    onSelectPeriod: (PosPeriodFilter) -> Unit,
    onSelectCustomRange: (startDateKey: String, endDateKey: String) -> Unit,
    onSelectUnitFilter: (BusinessUnit?) -> Unit,
    onSelectUnitDetail: (BusinessUnit?) -> Unit,
    onVoidTransaction: (txId: String, pin: String, reason: String) -> Unit,
    onOpenAccountsAndLogTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }
    var voidTargetTx by remember { mutableStateOf<PosTransactionEntity?>(null) }

    val voidTxs = remember(posTransactions) {
        posTransactions.filter { it.statusEnum() == PosOrderStatus.VOID }.take(15)
    }
    val recentShifts = remember(shiftSessions) { shiftSessions.take(15) }
    val lowIngredients = remember(ingredients) { ingredients.filter { it.isLowStock } }
    val growthLabel = summary.samePeriodGrowthPercent?.let { g ->
        val sign = if (g >= 0.0) "+" else ""
        "$sign${String.format(Locale.US, "%.1f", g)}% vs periode sama bulan lalu"
    } ?: "Periode perbandingan dasar"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Period & Unit Filter Strip
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Periode POS • ${summary.periodLabel}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = GoldPrimary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PosPeriodFilter.entries) { pf ->
                            FilterChip(
                                selected = periodFilter == pf,
                                onClick = { onSelectPeriod(pf) },
                                label = { Text(pf.label) },
                                modifier = Modifier.testTag("pos_period_${pf.name.lowercase()}")
                            )
                        }
                    }

                    if (periodFilter == PosPeriodFilter.CUSTOM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { pickingStartDate = true },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.CalendarMonth, null, Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Dari: $customStartDate", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { pickingEndDate = true },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.CalendarMonth, null, Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("S.d: $customEndDate", maxLines = 1)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = unitFilter == null,
                            onClick = { onSelectUnitFilter(null) },
                            label = { Text("Semua Unit") }
                        )
                        BusinessUnit.entries.forEach { u ->
                            FilterChip(
                                selected = unitFilter == u,
                                onClick = { onSelectUnitFilter(u) },
                                label = { Text(u.label) },
                                modifier = Modifier.testTag("pos_unit_filter_${u.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // 5 KPI Cards + Same-period growth note
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricKpiCard(
                        title = "Penjualan Bersih",
                        value = formatRupiah(summary.netSales),
                        subtitle = growthLabel,
                        icon = Icons.Default.Payments,
                        modifier = Modifier.weight(1f),
                        accentColor = GoldPrimary
                    )
                    MetricKpiCard(
                        title = "HPP dari Resep",
                        value = formatRupiah(summary.hppTotal),
                        subtitle = if (summary.hppIncompleteCount > 0) "sebagian belum lengkap (${summary.hppIncompleteCount})" else "Lengkap dari BOM",
                        icon = Icons.Default.Inventory2,
                        modifier = Modifier.weight(1f),
                        accentColor = if (summary.hppIncompleteCount > 0) CopperAmber else InfoOnContainer
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricKpiCard(
                        title = "Laba Kotor",
                        value = formatRupiah(summary.grossProfit),
                        subtitle = "Margin ${summary.grossMarginFormatted}",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        modifier = Modifier.weight(1f),
                        accentColor = SageEmerald
                    )
                    MetricKpiCard(
                        title = "Piutang Bon",
                        value = formatRupiah(summary.openBonTotal),
                        subtitle = "${summary.openBonCount} bon belum lunas",
                        icon = Icons.Default.ReceiptLong,
                        modifier = Modifier.weight(1f),
                        accentColor = if (summary.openBonCount > 0) CopperAmber else SageEmerald
                    )
                }
            }
        }

        // Alur Penjualan ke Laba
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Alur Penjualan ke Laba", style = MaterialTheme.typography.titleMedium)
                    FlowMetricLine("Penjualan kotor", summary.grossSales)
                    if (summary.discountTotal > 0L) {
                        FlowMetricLine("(−) Diskon", -summary.discountTotal)
                    }
                    FlowMetricLine("Penjualan bersih", summary.netSales, highlight = GoldPrimary)
                    FlowMetricLine(
                        if (summary.hppIncompleteCount > 0) "(−) HPP resep (sebagian belum lengkap)" else "(−) HPP dari resep",
                        -summary.hppTotal
                    )
                    HorizontalDivider()
                    FlowMetricLine("= Laba Kotor (${summary.grossMarginFormatted})", summary.grossProfit, highlight = SageEmerald)
                    FlowMetricLine("(−) Kas Keluar Shift (Fee, Bahan, Lain)", -summary.cashOutTotal)
                    FlowMetricLine("= Neraca Dagang POS", summary.grossProfit - summary.cashOutTotal, highlight = GoldPrimary)
                }
            }
        }

        // Tabel Unit Usaha: Bar / Billiard / GOR / Total (Clickable rows!)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Pendapatan & Laba per Unit Usaha", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Ketuk baris unit usaha (Bar, Billiard, GOR) untuk melihat menu terlaris & growth periode sama.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    summary.unitRows.forEach { row ->
                        val isTotal = row.unit == null
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (isTotal) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .let { m ->
                                    if (row.unit != null) {
                                        m.clickable { onSelectUnitDetail(row.unit) }
                                            .testTag("unit_row_${row.unit.name.lowercase()}")
                                    } else m
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = row.label,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (isTotal) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = if (isTotal) GoldPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = formatRupiah(row.totalSales),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = GoldPrimary
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text("Cash: ${formatRupiah(row.cashAmount)}", style = MaterialTheme.typography.labelSmall)
                                    Text("QRIS: ${formatRupiah(row.qrisAmount)}", style = MaterialTheme.typography.labelSmall)
                                    if (summary.hasDebitColumn) {
                                        Text("Debit: ${formatRupiah(row.debitAmount)}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (summary.hasOnlineColumn) {
                                        Text("Online: ${formatRupiah(row.onlineAmount)}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (summary.hasBonColumn) {
                                        Text(
                                            "Bon: ${formatRupiah(row.bonUnpaidAmount)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CopperAmber
                                        )
                                    }
                                }
                                Text(
                                    text = "HPP: ${formatRupiah(row.hppTotal)} • Laba Kotor: ${formatRupiah(row.grossProfit)} (${String.format(Locale.US, "%.1f", row.grossMarginPercent)}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SageEmerald
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Menu POS
        if (summary.topMenus.isNotEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Menu Terlaris POS", style = MaterialTheme.typography.titleMedium)
                        summary.topMenus.take(8).forEachIndexed { idx, item ->
                            if (idx > 0) HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${idx + 1}. ${item.menuName} (${item.unit.label})",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.qty} terjual • Laba ${formatRupiah(item.grossProfit)} (${String.format(Locale.US, "%.1f", item.marginPercent)}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SageEmerald
                                    )
                                }
                                Text(
                                    text = formatRupiah(item.revenue),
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
        }

        // Stok Gudang (turun otomatis saat jual)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                        Text("Stok Gudang (Turun Otomatis Saat Jual)", style = MaterialTheme.typography.titleMedium)
                        if (lowIngredients.isNotEmpty()) {
                            Icon(Icons.Default.Warning, null, tint = CopperAmber, modifier = Modifier.size(20.dp))
                        }
                    }
                    ingredients.take(6).forEach { ing ->
                        val ratio = if (ing.minStockQty > 0.0) {
                            (ing.stockQty / (ing.minStockQty * 3.0)).toFloat().coerceIn(0f, 1f)
                        } else 0.7f
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(ing.name, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "${ing.stockQty.toInt()} ${ing.unit}" +
                                        (ing.estimatedCups?.let { " (≈ $it cup)" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = if (ing.isLowStock) CopperAmber else GoldPrimary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth().height(5.dp),
                                color = if (ing.isOutOfStock) CoralError else if (ing.isLowStock) CopperAmber else SageEmerald,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Laporan Shift & Gaji Shift
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Groups, null, tint = GoldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Laporan Shift & Slip Tunjangan Shift", style = MaterialTheme.typography.titleMedium)
                    }
                    if (summary.shiftSalaryRows.isNotEmpty()) {
                        summary.shiftSalaryRows.forEach { sr ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = GoldContainerDark.copy(alpha = 0.4f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("${sr.staffName} (${sr.staffId})", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "S1: ${sr.shift1Count}x • S2: ${sr.shift2Count}x • S3: ${sr.shift3Count}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GoldOnContainer
                                        )
                                    }
                                    Text(
                                        text = formatRupiah(sr.totalAllowance),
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

                    if (recentShifts.isEmpty()) {
                        Text(
                            text = "Belum ada shift tercatat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        recentShifts.take(6).forEach { sh ->
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Shift ${sh.shiftNumber} • ${sh.userName} (${if (sh.isOpen) "TERBUKA" else "TUTUP"})",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "${formatDateTime(sh.openedAtMillis)} • QRIS/Debit ${formatRupiah(sh.qrisDebitBankTotal)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!sh.isOpen && sh.notes.isNotBlank()) {
                                        Text(
                                            text = "Catatan: ${sh.notes}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CopperAmber
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatRupiah(sh.kasSeharusnya),
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                        color = GoldPrimary
                                    )
                                    if (!sh.isOpen) {
                                        Text(
                                            text = "Selisih ${formatRupiah(sh.cashVariance)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (sh.cashVariance == 0L) SageEmerald else CoralError
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Riwayat Void & Transaksi Terbaru + Audit Shortcut
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Block, null, tint = CoralError)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Riwayat Void (${summary.voidCount})", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = onOpenAccountsAndLogTab) {
                            Icon(Icons.Default.Security, null, Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Audit (${auditLogs.size})")
                        }
                    }
                    if (voidTxs.isEmpty()) {
                        Text(
                            text = "Tidak ada transaksi yang di-void.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        voidTxs.forEach { v ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = CoralContainerDark.copy(alpha = 0.5f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${v.receiptNo} • ${v.voidReason}", style = MaterialTheme.typography.bodySmall, color = CoralOnContainer)
                                        Text(
                                            text = "Void oleh ${v.voidedBy} • ${formatDateTime(v.voidedAtMillis ?: v.createdAtMillis)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CoralOnContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    Text(
                                        text = formatRupiah(v.total),
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                        color = CoralError
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedUnitDetail?.let { detail ->
        PosUnitDetailDialog(
            detail = detail,
            onDismiss = { onSelectUnitDetail(null) }
        )
    }

    voidTargetTx?.let { tx ->
        VoidTransactionPinDialog(
            tx = tx,
            onDismiss = { voidTargetTx = null },
            onConfirmVoid = { pin, reason ->
                onVoidTransaction(tx.id, pin, reason)
                voidTargetTx = null
            }
        )
    }

    if (pickingStartDate) {
        DatePickerDialogHelper(
            initialDateKey = customStartDate,
            onDismiss = { pickingStartDate = false },
            onPicked = { picked ->
                pickingStartDate = false
                onSelectCustomRange(picked, customEndDate)
            }
        )
    }

    if (pickingEndDate) {
        DatePickerDialogHelper(
            initialDateKey = customEndDate,
            onDismiss = { pickingEndDate = false },
            onPicked = { picked ->
                pickingEndDate = false
                onSelectCustomRange(customStartDate, picked)
            }
        )
    }
}

@Composable
private fun PosUnitDetailDialog(
    detail: PosUnitDetailSummary,
    onDismiss: () -> Unit
) {
    val growthText = detail.samePeriodGrowthPercent?.let { g ->
        val sign = if (g >= 0.0) "+" else ""
        "$sign${String.format(Locale.US, "%.1f", g)}% vs periode sama bulan lalu"
    } ?: "Belum ada pembanding bulan lalu"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rincian Unit • ${detail.unit.label}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FlowMetricLine("Total Pendapatan", detail.totalRevenue, highlight = GoldPrimary)
                        FlowMetricLine("HPP", -detail.totalHpp)
                        FlowMetricLine("Laba Kotor", detail.grossProfit, highlight = SageEmerald)
                        FlowMetricLine("Alokasi Kas Keluar", -detail.cashOutAllocated)
                        FlowMetricLine("Rata-rata / hari (${detail.recordedDays} hr)", detail.averagePerDay)
                        Text(
                            text = growthText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if ((detail.samePeriodGrowthPercent ?: 0.0) >= 0.0) SageEmerald else CoralError
                        )
                    }
                }

                Text("Item Terlaris ${detail.unit.label}", style = MaterialTheme.typography.titleSmall)
                if (detail.topMenus.isEmpty()) {
                    Text(
                        text = "Belum ada penjualan tercatat pada unit ${detail.unit.label}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    detail.topMenus.take(10).forEach { m ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${m.qty}x ${m.menuName}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatRupiah(m.revenue),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = GoldPrimary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun FlowMetricLine(
    label: String,
    amount: Long,
    highlight: androidx.compose.ui.graphics.Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (highlight != null) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (amount < 0L) "-${formatRupiah(-amount)}" else formatRupiah(amount),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = if (highlight != null) FontWeight.Bold else FontWeight.Medium
            ),
            color = highlight ?: if (amount < 0L) CoralError else MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerDialogHelper(
    initialDateKey: String,
    onDismiss: () -> Unit,
    onPicked: (String) -> Unit
) {
    val initialMillis = remember(initialDateKey) {
        runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.parse(initialDateKey)?.time
        }.getOrNull() ?: System.currentTimeMillis()
    }
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { ms ->
                    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    onPicked(fmt.format(Date(ms)))
                } ?: onDismiss()
            }) { Text("Pilih") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    ) {
        DatePicker(state = state)
    }
}
