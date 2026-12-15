package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.finance.FinancialRecapCalculator
import com.example.data.model.DailyCashLedgerEntity
import com.example.data.model.FinancialRecapSummary
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MonthComparisonSummary
import com.example.data.model.MonthlyFinanceInputEntity
import com.example.ui.components.formatCompactRupiah
import com.example.ui.components.formatRupiah
import com.example.ui.theme.CopperContainerDark
import com.example.ui.theme.CopperOnContainer
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralError
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.InfoSteel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SageEmerald
import java.util.Locale

@Composable
fun FinancialRecapScreen(
    selectedMonthKey: String,
    recap: FinancialRecapSummary,
    comparison: MonthComparisonSummary,
    masterMenu: List<MasterMenuItemEntity>,
    dailyLedgers: List<DailyCashLedgerEntity>,
    monthlyInputs: List<MonthlyFinanceInputEntity>,
    onSelectMonth: (String) -> Unit,
    onUpdateComparisonConfig: (monthA: String, monthB: String, samePeriod: Boolean, cutoffDay: Int) -> Unit,
    onUpdateMenuPrice: (MasterMenuItemEntity, Long) -> Unit,
    onSaveMonthlyInput: (MonthlyFinanceInputEntity) -> Unit,
    onSaveCashEntry: (dateKey: String, onlineAmount: Long, fee: Long, bahan: Long, lainnya: Long, notes: String) -> Unit,
    onExportFinancialXlsx: () -> Unit,
    onShareFinancialXlsx: () -> Unit,
    onImportFinancialXlsx: () -> Unit,
    modifier: Modifier = Modifier
) {
    var subTab by remember { mutableIntStateOf(0) }
    val subTabs = remember {
        listOf("Ringkasan", "Neraca", "Menu", "FCF", "Perbandingan", "Input Bulanan", "Data Kas")
    }

    val availableMonths = remember(dailyLedgers, monthlyInputs, selectedMonthKey) {
        (dailyLedgers.map { it.monthKey } + monthlyInputs.map { it.monthKey } + listOf(selectedMonthKey, "2026-12", "2026-11"))
            .filter { Regex("^\\d{4}-\\d{2}$").matches(it) }
            .distinct()
            .sortedDescending()
    }

    val currentMonthlyInput = remember(monthlyInputs, selectedMonthKey) {
        monthlyInputs.firstOrNull { it.monthKey == selectedMonthKey }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Scrollable sub-navigation pills matching Excel workbook tabs
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(subTabs) { idx, label ->
                FilterChip(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    label = { Text(label) },
                    modifier = Modifier.testTag("finance_subtab_$idx")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Month picker & Excel actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Pilih periode bulan",
                                tint = GoldPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        items(availableMonths) { mKey ->
                            FilterChip(
                                selected = selectedMonthKey == mKey,
                                onClick = { onSelectMonth(mKey) },
                                label = { Text(FinancialRecapCalculator.formatMonthLabel(mKey)) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportFinancialXlsx,
                            modifier = Modifier.weight(1f).testTag("finance_export_xlsx")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ekspor .xlsx", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onImportFinancialXlsx,
                            modifier = Modifier.weight(1f).testTag("finance_import_xlsx")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Impor .xlsx", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onShareFinancialXlsx,
                            modifier = Modifier.weight(0.9f).testTag("finance_share_xlsx")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Kirim", maxLines = 1)
                        }
                    }
                }
            }

            // Validation Banners
            if (!recap.ledgerMenuConsistent) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = CoralContainerDark),
                        border = BorderStroke(1.dp, CoralError)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = CoralOnContainer)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Peringatan Rekonsiliasi: Total Rincian Menu berbeda ${formatRupiah(kotlin.math.abs(recap.menuVsLedgerDiff))} dari Data Cash/Bank.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralOnContainer
                            )
                        }
                    }
                }
            }

            if (recap.monthlyCostsMissingWarning) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = CopperContainerDark),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = CopperOnContainer)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Biaya Bulanan (Gaji/Sewa/Pajak) untuk ${recap.monthLabel} belum diisi di tab Input Bulanan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CopperOnContainer
                            )
                        }
                    }
                }
            }

            // 1. Kartu Atas: Total Pendapatan, Neraca Dagang Bersih, Net Profit, Free Cash Flow
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FinanceGoldKpiCard(
                            title = "Total Pendapatan",
                            value = formatCompactRupiah(recap.totalPendapatan),
                            subtitle = recap.monthLabel,
                            valueColor = GoldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        FinanceGoldKpiCard(
                            title = "Neraca Dagang Bersih",
                            value = formatCompactRupiah(recap.neracaDagangBersih),
                            subtitle = if (recap.isSurplus) "SURPLUS" else "DEFISIT",
                            valueColor = if (recap.isSurplus) SageEmerald else CoralError,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FinanceGoldKpiCard(
                            title = "Net Profit",
                            value = formatCompactRupiah(recap.netProfit),
                            subtitle = "Margin ${String.format(Locale.US, "%.1f%%", recap.netMarginPercent)}",
                            valueColor = if (recap.netProfit >= 0L) SageEmerald else CoralError,
                            modifier = Modifier.weight(1f)
                        )
                        FinanceGoldKpiCard(
                            title = "Free Cash Flow",
                            value = formatCompactRupiah(recap.freeCashFlow),
                            subtitle = if (recap.isBalancedWithNetProfit) "Debit/Kredit Seimbang" else "Cek Penyesuaian",
                            valueColor = if (recap.freeCashFlow >= 0L) GoldPrimary else CoralError,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Active Sub-tab Body
            item {
                when (subTab) {
                    0 -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SegmentDonutChart(
                                minumanAmount = recap.minumanSummary.totalAmount,
                                billiardAmount = recap.billiardSummary.totalAmount
                            )
                            SegmentSummaryCard(
                                title = "Rekap ${recap.minumanSummary.segmentLabel}",
                                summary = recap.minumanSummary,
                                accentColor = GoldPrimary,
                                unitLabel = "cup terjual"
                            )
                            SegmentSummaryCard(
                                title = "Rekap ${recap.billiardSummary.segmentLabel}",
                                summary = recap.billiardSummary,
                                accentColor = InfoSteel,
                                unitLabel = "sesi bermain"
                            )
                            DailyTrendLineChart(
                                title = "Tren Harian ${recap.monthLabel}: Bar vs Billiard",
                                seriesA = recap.dailyTrend.map { it.dayOfMonth to it.barRevenue },
                                seriesB = recap.dailyTrend.map { it.dayOfMonth to it.billiardRevenue },
                                labelA = "Minuman / Bar",
                                labelB = "Billiard"
                            )
                        }
                    }

                    1 -> NeracaAndDebitCreditTabContent(recap = recap)

                    2 -> MenuBreakdownTabContent(
                        recap = recap,
                        masterMenu = masterMenu,
                        onUpdateMenuPrice = onUpdateMenuPrice
                    )

                    3 -> FcfWaterfallTabContent(waterfall = recap.fcfWaterfall)

                    4 -> ComparisonTabContent(
                        comparison = comparison,
                        availableMonths = availableMonths,
                        onConfigChange = onUpdateComparisonConfig
                    )

                    5 -> InputBulananTabContent(
                        monthKey = selectedMonthKey,
                        currentInput = currentMonthlyInput,
                        recap = recap,
                        onSaveMonthlyInput = onSaveMonthlyInput
                    )

                    else -> DailyCashLedgerTabContent(
                        monthKey = selectedMonthKey,
                        ledgers = dailyLedgers,
                        isManagement = true,
                        onSaveCashEntry = onSaveCashEntry
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun FinanceGoldKpiCard(
    title: String,
    value: String,
    subtitle: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = GoldContainerDark),
        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = GoldOnContainer.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = GoldOnContainer
            )
        }
    }
}

@Composable
private fun SegmentSummaryCard(
    title: String,
    summary: com.example.data.model.SegmentPerformanceSummary,
    accentColor: androidx.compose.ui.graphics.Color,
    unitLabel: String
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = accentColor)
                Surface(shape = MaterialTheme.shapes.small, color = GoldContainerDark) {
                    Text(
                        text = "${String.format(Locale.US, "%.1f%%", summary.contributionPercent)} kontribusi",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldOnContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "Total ${formatRupiah(summary.totalAmount)} • Rata-rata ${formatRupiah(summary.averagePerDay)}/hari (${summary.recordedDays} hari)",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Cash ${formatCompactRupiah(summary.cashAmount)} • Bank/QRIS ${formatCompactRupiah(summary.bankQrisAmount)}" +
                    (if (summary.onlineAmount > 0L) " • Online ${formatCompactRupiah(summary.onlineAmount)}" else "") +
                    (if (summary.manualAdjustmentAmount != 0L) " • Adj ${formatCompactRupiah(summary.manualAdjustmentAmount)}" else ""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Volume: ${summary.totalUnitsOrSessions} $unitLabel • Terlaris: ${summary.topItemName} (${formatCompactRupiah(summary.topItemRevenue)})",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
