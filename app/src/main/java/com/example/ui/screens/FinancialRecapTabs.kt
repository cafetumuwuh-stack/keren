package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.finance.FinancialRecapCalculator
import com.example.data.model.FcfWaterfallSummary
import com.example.data.model.FinancialRecapSummary
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuSegment
import com.example.data.model.MonthComparisonSummary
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
import com.example.ui.theme.InfoContainerDark
import com.example.ui.theme.InfoOnContainer
import com.example.ui.theme.InfoSteel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SageContainerDark
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.SageOnContainer
import java.util.Locale

@Composable
fun NeracaAndDebitCreditTabContent(recap: FinancialRecapSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 2. Neraca Dagang
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Neraca Dagang (${recap.monthLabel})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (recap.isSurplus) SageContainerDark else CoralContainerDark
                    ) {
                        Text(
                            text = if (recap.isSurplus) "SURPLUS" else "DEFISIT",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (recap.isSurplus) SageOnContainer else CoralOnContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text("Pemasukan per Kanal", style = MaterialTheme.typography.labelMedium, color = GoldPrimary)
                recap.revenueChannels.forEach { ch ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(ch.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(
                            text = "${formatRupiah(ch.amount)} (${String.format(Locale.US, "%.1f%%", ch.sharePercent)})",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                HorizontalDivider()
                Text("Pengeluaran Langsung", style = MaterialTheme.typography.labelMedium, color = CoralError)
                recap.expenseChannels.forEach { ch ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(ch.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(
                            text = "${formatRupiah(ch.amount)} (${String.format(Locale.US, "%.1f%%", ch.sharePercent)})",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = CoralError
                        )
                    }
                }
                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Neraca Dagang Bersih", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text(
                        text = formatRupiah(recap.neracaDagangBersih),
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                        color = if (recap.isSurplus) SageEmerald else CoralError
                    )
                }
            }
        }

        // 3. Pembukuan Debit/Kredit
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Balance, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pembukuan Debit / Kredit", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (recap.isBalancedWithNetProfit) SageContainerDark else CoralContainerDark
                    ) {
                        Text(
                            text = if (recap.isBalancedWithNetProfit) "Seimbang" else "Selisih",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (recap.isBalancedWithNetProfit) SageOnContainer else CoralOnContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                recap.debitCreditRows.forEach { dk ->
                    val isCredit = dk.credit > 0L && dk.debit == 0L
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dk.accountName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (isCredit) "Kredit +${formatCompactRupiah(dk.credit)}" else "Debit -${formatCompactRupiah(dk.debit)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = if (isCredit) SageEmerald else CoralError
                            )
                        }
                        Text(
                            text = formatRupiah(dk.runningBalance),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.SemiBold),
                            color = GoldPrimary
                        )
                    }
                    HorizontalDivider()
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Saldo Akhir vs Net Profit", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "${formatRupiah(recap.debitCreditRows.lastOrNull()?.runningBalance ?: 0L)} = ${formatRupiah(recap.netProfit)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                        color = if (recap.isBalancedWithNetProfit) SageEmerald else CoralError
                    )
                }
            }
        }
    }
}

@Composable
fun MenuBreakdownTabContent(
    recap: FinancialRecapSummary,
    masterMenu: List<MasterMenuItemEntity>,
    onUpdateMenuPrice: (MasterMenuItemEntity, Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var segmentFilter by remember { mutableStateOf("Semua") }
    var editingMenu by remember { mutableStateOf<MasterMenuItemEntity?>(null) }

    val masterByName = remember(masterMenu) { masterMenu.associateBy { it.name.lowercase() } }
    val filteredRows = remember(recap.menuRows, searchQuery, segmentFilter) {
        recap.menuRows.filter { row ->
            val matchSeg = when (segmentFilter) {
                "Minuman" -> row.segment == MenuSegment.MINUMAN
                "Billiard" -> row.segment == MenuSegment.BILLIARD
                else -> true
            }
            val matchQuery = searchQuery.isBlank() || row.menuName.contains(searchQuery, ignoreCase = true)
            matchSeg && matchQuery
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TopMenuBarChart(menuRows = recap.menuRows)

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Cari 22 menu Bar atau 5 paket Billiard...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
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

        filteredRows.forEach { row ->
            val master = masterByName[row.menuName.lowercase()]
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = row.menuName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (row.segment == MenuSegment.MINUMAN) GoldContainerDark else InfoContainerDark
                            ) {
                                Text(
                                    text = row.segment.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (row.segment == MenuSegment.MINUMAN) GoldOnContainer else InfoOnContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Harga ${formatRupiah(row.unitPrice)} • Cash ${row.cashQty} (${formatCompactRupiah(row.cashRevenue)}) • QRIS ${row.qrisQty} (${formatCompactRupiah(row.qrisRevenue)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Total ${row.totalQty} order = ${formatRupiah(row.totalRevenue)} (${String.format(Locale.US, "%.1f%%", row.contributionPercent)})",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (row.segment == MenuSegment.MINUMAN) GoldPrimary else InfoSteel
                        )
                    }
                    if (master != null) {
                        IconButton(
                            onClick = { editingMenu = master },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("edit_menu_price_${master.id}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit harga ${master.name}")
                        }
                    }
                }
            }
        }
    }

    editingMenu?.let { menuItem ->
        var priceInput by remember(menuItem.id) { mutableStateOf(menuItem.price.toString()) }
        AlertDialog(
            onDismissRequest = { editingMenu = null },
            title = { Text("Ubah Harga Master Menu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${menuItem.name} (${menuItem.segmentEnum().label})", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = priceInput,
                        onValueChange = { priceInput = it.filter(Char::isDigit) },
                        label = { Text("Harga Satuan Baru (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = priceInput.toLongOrNull() ?: menuItem.price
                    onUpdateMenuPrice(menuItem, p)
                    editingMenu = null
                }) {
                    Text("Simpan Harga")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMenu = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
fun FcfWaterfallTabContent(waterfall: FcfWaterfallSummary) {
    val steps = listOf(
        Triple("1. Neraca Dagang Bersih", waterfall.neracaDagangBersih, false),
        Triple("2. (-) Biaya Operasional", -waterfall.biayaOperasional, true),
        Triple("3. EBITDA", waterfall.ebitda, false),
        Triple("4. (-) Penyusutan Non-Kas", -waterfall.penyusutanAset, true),
        Triple("5. (-) Pajak (${String.format(Locale.US, "%.1f%%", waterfall.pajakPersen)})", -waterfall.pajakAmount, true),
        Triple("6. Net Profit (Net Margin ${String.format(Locale.US, "%.1f%%", waterfall.netMarginPercent)})", waterfall.netProfit, false),
        Triple("7. (+) Penyusutan Kembali", waterfall.penyusutanAset, false),
        Triple("8. (-) Perubahan Modal Kerja", -waterfall.perubahanModalKerja, true),
        Triple("9. Arus Kas Operasi", waterfall.arusKasOperasi, false),
        Triple("10. (-) Belanja Modal (Capex)", -waterfall.capex, true),
        Triple("11. Free Cash Flow (FCF)", waterfall.freeCashFlow, false),
        Triple("12. Memo Bagi Hasil (${String.format(Locale.US, "%.1f%%", waterfall.bagiHasilPersen)} Net Profit)", -waterfall.bagiHasilMemo, true),
        Triple("13. Sisa FCF Setelah Bagi Hasil", waterfall.sisaFcfSetelahBagiHasil, false)
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Waterfall Arus Kas & Free Cash Flow (FCF)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            steps.forEach { (label, value, isDeduction) ->
                val highlight = label.startsWith("3.") || label.startsWith("6.") || label.startsWith("9.") || label.startsWith("11.") || label.startsWith("13.")
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (highlight) GoldContainerDark else MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (highlight) 10.dp else 2.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = if (highlight) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
                            color = if (highlight) GoldOnContainer else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatRupiah(value),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = when {
                                value < 0L || isDeduction && value < 0L -> CoralError
                                highlight -> GoldPrimary
                                else -> SageEmerald
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ComparisonTabContent(
    comparison: MonthComparisonSummary,
    availableMonths: List<String>,
    onConfigChange: (monthA: String, monthB: String, samePeriod: Boolean, cutoffDay: Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Bandingkan Antar Bulan", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text("Bulan A (Pembanding)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableMonths) { m ->
                        FilterChip(
                            selected = comparison.monthAKey == m,
                            onClick = { onConfigChange(m, comparison.monthBKey, comparison.samePeriodMode, comparison.cutoffDay) },
                            label = { Text(FinancialRecapCalculator.formatMonthLabel(m)) }
                        )
                    }
                }

                Text("Bulan B (Periode Utama)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableMonths) { m ->
                        FilterChip(
                            selected = comparison.monthBKey == m,
                            onClick = { onConfigChange(comparison.monthAKey, m, comparison.samePeriodMode, comparison.cutoffDay) },
                            label = { Text(FinancialRecapCalculator.formatMonthLabel(m)) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mode Periode Sama (Tgl 1–${comparison.cutoffDay})", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "Membandingkan hari 1 s.d. N agar bulan berjalan tetap adil.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = comparison.samePeriodMode,
                        onCheckedChange = { onConfigChange(comparison.monthAKey, comparison.monthBKey, it, comparison.cutoffDay) },
                        modifier = Modifier.testTag("comparison_same_period_switch")
                    )
                }

                if (comparison.samePeriodMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Batas Tanggal (N)", style = MaterialTheme.typography.labelMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    onConfigChange(
                                        comparison.monthAKey,
                                        comparison.monthBKey,
                                        true,
                                        (comparison.cutoffDay - 1).coerceAtLeast(1)
                                    )
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Kurangi tanggal batas")
                            }
                            Text(
                                text = "Tgl ${comparison.cutoffDay}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                color = GoldPrimary
                            )
                            IconButton(
                                onClick = {
                                    onConfigChange(
                                        comparison.monthAKey,
                                        comparison.monthBKey,
                                        true,
                                        (comparison.cutoffDay + 1).coerceAtMost(31)
                                    )
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Tambah tanggal batas")
                            }
                        }
                    }
                }
            }
        }

        comparison.partialMonthWarning?.let { warning ->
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
                    Text(warning, style = MaterialTheme.typography.bodySmall, color = CopperOnContainer)
                }
            }
        }

        ComparisonGroupedBarChart(comparison = comparison)

        DailyTrendLineChart(
            title = "Tren Harian: ${comparison.monthALabel} vs ${comparison.monthBLabel}",
            seriesA = comparison.trendA.map { it.dayOfMonth to it.totalRevenue },
            seriesB = comparison.trendB.map { it.dayOfMonth to it.totalRevenue },
            labelA = comparison.monthALabel,
            labelB = comparison.monthBLabel,
            colorA = MaterialTheme.colorScheme.secondary,
            colorB = SageEmerald
        )

        // Indicator & Projection Card
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Indikator Kinerja & Proyeksi Kasar", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                comparison.indicators.forEach { ind ->
                    val growthFmt = ind.growthPercent?.let {
                        val s = if (it >= 0) "+" else ""
                        "$s${String.format(Locale.US, "%.1f%%", it)}"
                    } ?: "-"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ind.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "A: ${formatCompactRupiah(ind.monthAValue)} → B: ${formatCompactRupiah(ind.monthBValue)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = growthFmt,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                            color = if ((ind.growthPercent ?: 0.0) >= 0.0) SageEmerald else CoralError
                        )
                    }
                    HorizontalDivider()
                }
                Surface(shape = MaterialTheme.shapes.medium, color = GoldContainerDark) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Proyeksi Penuh ${comparison.monthALabel}", style = MaterialTheme.typography.labelSmall, color = GoldOnContainer)
                            Text(formatCompactRupiah(comparison.projectedFullMonthA), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold), color = GoldOnContainer)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Proyeksi Penuh ${comparison.monthBLabel}", style = MaterialTheme.typography.labelSmall, color = GoldOnContainer)
                            Text(formatCompactRupiah(comparison.projectedFullMonthB), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold), color = GoldPrimary)
                        }
                    }
                }
            }
        }

        // Menu Comparison (qty/hari)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Perbandingan Penjualan Menu (Qty / Hari)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                comparison.menuComparisons.take(15).forEach { m ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.menuName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text(
                                text = "A: ${m.qtyA} (${m.qtyPerDayA}/hr) • B: ${m.qtyB} (${m.qtyPerDayB}/hr)",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${formatCompactRupiah(m.revA)} → ${formatCompactRupiah(m.revB)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = if (m.revB >= m.revA) SageEmerald else CoralError
                        )
                    }
                }
            }
        }
    }
}
