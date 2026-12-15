package com.example.ui.screens

import android.app.DatePickerDialog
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.finance.FinancialRecapCalculator
import com.example.data.model.DailyCashLedgerEntity
import com.example.data.model.FinancialRecapSummary
import com.example.data.model.MonthlyFinanceInputEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatCompactRupiah
import com.example.ui.components.formatRupiah
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralError
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SageContainerDark
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.SageOnContainer
import java.util.Calendar
import java.util.Locale

@Composable
fun InputBulananTabContent(
    monthKey: String,
    currentInput: MonthlyFinanceInputEntity?,
    recap: FinancialRecapSummary,
    onSaveMonthlyInput: (MonthlyFinanceInputEntity) -> Unit
) {
    val src = currentInput ?: MonthlyFinanceInputEntity(id = monthKey, monthKey = monthKey)

    var gaji by remember(monthKey, src.gajiInsentif) { mutableStateOf(src.gajiInsentif.toString()) }
    var sewa by remember(monthKey, src.sewa) { mutableStateOf(src.sewa.toString()) }
    var listrik by remember(monthKey, src.listrikAirInternet) { mutableStateOf(src.listrikAirInternet.toString()) }
    var promosi by remember(monthKey, src.pemasaranPromosi) { mutableStateOf(src.pemasaranPromosi.toString()) }
    var perawatan by remember(monthKey, src.perawatanPerlengkapan) { mutableStateOf(src.perawatanPerlengkapan.toString()) }
    var opsLain by remember(monthKey, src.biayaOperasionalLain) { mutableStateOf(src.biayaOperasionalLain.toString()) }
    var adjBilliard by remember(monthKey, src.penyesuaianBilliardManual) { mutableStateOf(src.penyesuaianBilliardManual.toString()) }
    var penyusutan by remember(monthKey, src.penyusutanAset) { mutableStateOf(src.penyusutanAset.toString()) }
    var pajakPct by remember(monthKey, src.pajakPersen) { mutableStateOf(src.pajakPersen.toString()) }
    var modalKerja by remember(monthKey, src.perubahanModalKerja) { mutableStateOf(src.perubahanModalKerja.toString()) }
    var capex by remember(monthKey, src.capex) { mutableStateOf(src.capex.toString()) }
    var bagiHasilPct by remember(monthKey, src.bagiHasilPersen) { mutableStateOf(src.bagiHasilPersen.toString()) }

    val totalOpexPreview = (gaji.toLongOrNull() ?: 0L) +
        (sewa.toLongOrNull() ?: 0L) +
        (listrik.toLongOrNull() ?: 0L) +
        (promosi.toLongOrNull() ?: 0L) +
        (perawatan.toLongOrNull() ?: 0L) +
        (opsLain.toLongOrNull() ?: 0L)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    text = "Biaya & Parameter Bulanan (${FinancialRecapCalculator.formatMonthLabel(monthKey)})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Semua angka di bawah otomatis membentuk Net Profit, Free Cash Flow, Neraca & sheet INPUT BULANAN di Excel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FinanceNumField("Gaji & Insentif (Rp)", gaji) { gaji = it }
                FinanceNumField("Sewa Tempat (Rp)", sewa) { sewa = it }
                FinanceNumField("Listrik, Air & Internet (Rp)", listrik) { listrik = it }
                FinanceNumField("Pemasaran & Promosi (Rp)", promosi) { promosi = it }
                FinanceNumField("Perawatan & Perlengkapan (Rp)", perawatan) { perawatan = it }
                FinanceNumField("Biaya Operasional Lain (Rp)", opsLain) { opsLain = it }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = GoldContainerDark
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Biaya Operasional",
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldOnContainer
                        )
                        Text(
                            text = formatRupiah(totalOpexPreview),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = GoldPrimary
                        )
                    }
                }

                FinanceNumField("Penyesuaian Billiard Manual (Rp)", adjBilliard, allowNegative = true) { adjBilliard = it }
                FinanceNumField("Penyusutan Aset Non-Kas (Rp)", penyusutan) { penyusutan = it }
                FinanceNumField("Pajak (% dari Pendapatan)", pajakPct, decimal = true) { pajakPct = it }
                FinanceNumField("Perubahan Modal Kerja (Rp)", modalKerja, allowNegative = true) { modalKerja = it }
                FinanceNumField("Belanja Modal / Capex (Rp)", capex) { capex = it }
                FinanceNumField("Bagi Hasil (% dari Net Profit)", bagiHasilPct, decimal = true) { bagiHasilPct = it }

                Button(
                    onClick = {
                        onSaveMonthlyInput(
                            MonthlyFinanceInputEntity(
                                id = monthKey,
                                monthKey = monthKey,
                                gajiInsentif = gaji.toLongOrNull() ?: 0L,
                                sewa = sewa.toLongOrNull() ?: 0L,
                                listrikAirInternet = listrik.toLongOrNull() ?: 0L,
                                pemasaranPromosi = promosi.toLongOrNull() ?: 0L,
                                perawatanPerlengkapan = perawatan.toLongOrNull() ?: 0L,
                                biayaOperasionalLain = opsLain.toLongOrNull() ?: 0L,
                                penyesuaianBilliardManual = adjBilliard.toLongOrNull() ?: 0L,
                                penyusutanAset = penyusutan.toLongOrNull() ?: 0L,
                                pajakPersen = pajakPct.replace(",", ".").toDoubleOrNull() ?: 0.0,
                                perubahanModalKerja = modalKerja.toLongOrNull() ?: 0L,
                                capex = capex.toLongOrNull() ?: 0L,
                                bagiHasilPersen = bagiHasilPct.replace(",", ".").toDoubleOrNull() ?: 0.0
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_monthly_finance_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Simpan Parameter ${FinancialRecapCalculator.formatMonthLabel(monthKey)}")
                }
            }
        }

        // Tabel Hasil Pembukuan (Bulan Ini vs Bulan Lalu vs Selisih vs Growth MoM)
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
                    text = "Hasil Pembukuan (MoM)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                recap.hasilPembukuan.forEach { row ->
                    val growthText = row.growthMomPercent?.let {
                        val sign = if (it >= 0) "+" else ""
                        "$sign${String.format(Locale.US, "%.1f%%", it)}"
                    } ?: "-"
                    val currFmt = if (row.isPercentage) {
                        String.format(Locale.US, "%.1f%%", row.currentMonthValue)
                    } else formatCompactRupiah(row.currentMonthValue.toLong())
                    val prevFmt = if (row.isPercentage) {
                        String.format(Locale.US, "%.1f%%", row.prevMonthValue)
                    } else formatCompactRupiah(row.prevMonthValue.toLong())

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = "Bulan lalu: $prevFmt",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = currFmt,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldPrimary
                            )
                            Text(
                                text = "MoM: $growthText",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = if ((row.growthMomPercent ?: 0.0) >= 0.0) SageEmerald else CoralError
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }
        }

        // Pembukuan Bulanan 2026 (Jan-Des + Total YTD)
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
                    text = "Pembukuan Bulanan 2026 & Total YTD",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Surface(shape = MaterialTheme.shapes.medium, color = GoldContainerDark) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("YTD Pendapatan", style = MaterialTheme.typography.labelMedium, color = GoldOnContainer)
                            Text(formatRupiah(recap.ytdPendapatan), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily), color = GoldPrimary)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("YTD Neraca Dagang", style = MaterialTheme.typography.labelMedium, color = GoldOnContainer)
                            Text(formatRupiah(recap.ytdNeracaDagang), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily), color = GoldOnContainer)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("YTD Net Profit", style = MaterialTheme.typography.labelMedium, color = GoldOnContainer)
                            Text(formatRupiah(recap.ytdNetProfit), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily), color = SageEmerald)
                        }
                    }
                }

                recap.monthlyBook2026.forEach { mb ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mb.monthLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (mb.hasData) FontWeight.Bold else FontWeight.Normal,
                                color = if (mb.hasData) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (mb.hasData) {
                                Text(
                                    text = "Omset ${formatCompactRupiah(mb.pendapatan)} • Neraca ${formatCompactRupiah(mb.neracaDagangBersih)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = if (mb.hasData) "NP ${formatCompactRupiah(mb.netProfit)}" else "-",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = if (!mb.hasData) MaterialTheme.colorScheme.onSurfaceVariant else if (mb.netProfit >= 0L) SageEmerald else CoralError
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DailyCashLedgerTabContent(
    monthKey: String,
    ledgers: List<DailyCashLedgerEntity>,
    isManagement: Boolean,
    onSaveCashEntry: (dateKey: String, onlineAmount: Long, fee: Long, bahan: Long, lainnya: Long, notes: String) -> Unit
) {
    var editingLedger by remember { mutableStateOf<DailyCashLedgerEntity?>(null) }
    var showNewEntryDialog by remember { mutableStateOf(false) }

    val filtered = remember(ledgers, monthKey) {
        ledgers.filter { it.monthKey == monthKey }.sortedByDescending { it.dateKey }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        text = "Data Cash Harian (${FinancialRecapCalculator.formatMonthLabel(monthKey)})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = if (isManagement) {
                            "Omset Bar & Billiard otomatis dari Penjualan Harian. Tambah Online & pengeluaran harian."
                        } else {
                            "Input pengeluaran Bahan Baku & Lainnya harian. Laporan Net Profit tetap khusus Manajemen."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { showNewEntryDialog = true },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Catat")
                }
            }
        }

        if (filtered.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.CalendarMonth,
                title = "Belum Ada Catatan Kas di Bulan Ini",
                subtitle = "Input Penjualan Harian di Kasir atau tekan Catat untuk mulai mengisi Data Cash harian."
            )
        } else {
            filtered.forEach { row ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.dateKey,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldPrimary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (row.neracaDagangHarian >= 0L) SageContainerDark else CoralContainerDark
                                ) {
                                    Text(
                                        text = if (isManagement) "Neraca ${formatCompactRupiah(row.neracaDagangHarian)}" else "Biaya ${formatCompactRupiah(row.totalPengeluaranHarian)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = if (row.neracaDagangHarian >= 0L) SageOnContainer else CoralOnContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { editingLedger = row },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit kas tanggal ${row.dateKey}")
                                }
                            }
                        }

                        if (isManagement) {
                            Text(
                                text = "Minuman: Cash ${formatCompactRupiah(row.minumanCash)} • Bank ${formatCompactRupiah(row.minumanBank)} • Online ${formatCompactRupiah(row.onlineAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Billiard: Cash ${formatCompactRupiah(row.billiardCash)} • Bank ${formatCompactRupiah(row.billiardBank)} • Total Masuk ${formatRupiah(row.totalPendapatanHarian)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (isManagement) {
                                "Pengeluaran: Fee ${formatCompactRupiah(row.expenseFee)} • Bahan ${formatCompactRupiah(row.expenseBahan)} • Lainnya ${formatCompactRupiah(row.expenseLainnya)}"
                            } else {
                                "Pengeluaran Gudang: Bahan Baku ${formatRupiah(row.expenseBahan)} • Lainnya ${formatRupiah(row.expenseLainnya)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (row.notes.isNotBlank()) {
                            Text(
                                text = row.notes,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewEntryDialog) {
        CashLedgerEditDialog(
            initial = null,
            defaultMonthKey = monthKey,
            isManagement = isManagement,
            onDismiss = { showNewEntryDialog = false },
            onSave = { dKey, online, fee, bahan, lain, notes ->
                onSaveCashEntry(dKey, online, fee, bahan, lain, notes)
                showNewEntryDialog = false
            }
        )
    }

    editingLedger?.let { existing ->
        CashLedgerEditDialog(
            initial = existing,
            defaultMonthKey = monthKey,
            isManagement = isManagement,
            onDismiss = { editingLedger = null },
            onSave = { dKey, online, fee, bahan, lain, notes ->
                onSaveCashEntry(dKey, online, fee, bahan, lain, notes)
                editingLedger = null
            }
        )
    }
}

@Composable
private fun CashLedgerEditDialog(
    initial: DailyCashLedgerEntity?,
    defaultMonthKey: String,
    isManagement: Boolean,
    onDismiss: () -> Unit,
    onSave: (dateKey: String, online: Long, fee: Long, bahan: Long, lainnya: Long, notes: String) -> Unit
) {
    val context = LocalContext.current
    var dateKey by remember {
        mutableStateOf(
            initial?.dateKey ?: "${defaultMonthKey}-09"
        )
    }
    var online by remember { mutableStateOf((initial?.onlineAmount ?: 0L).toString()) }
    var fee by remember { mutableStateOf((initial?.expenseFee ?: 0L).toString()) }
    var bahan by remember { mutableStateOf((initial?.expenseBahan ?: 0L).toString()) }
    var lainnya by remember { mutableStateOf((initial?.expenseLainnya ?: 0L).toString()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Catat Kas & Pengeluaran" else "Edit Kas ${initial.dateKey}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (initial == null) {
                    OutlinedButton(
                        onClick = {
                            val parts = dateKey.split("-")
                            val cal = Calendar.getInstance()
                            val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                            val m = (parts.getOrNull(1)?.toIntOrNull()?.minus(1)) ?: cal.get(Calendar.MONTH)
                            val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                            DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                                },
                                y, m, d
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tanggal: $dateKey")
                    }
                }
                if (isManagement) {
                    FinanceNumField("Pemasukan Online / GoFood / Grab (Rp)", online) { online = it }
                    FinanceNumField("Pengeluaran Fee & Komisi (Rp)", fee) { fee = it }
                }
                FinanceNumField("Pengeluaran Bahan Baku (Rp)", bahan) { bahan = it }
                FinanceNumField("Pengeluaran Lainnya (Rp)", lainnya) { lainnya = it }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        dateKey,
                        online.toLongOrNull() ?: 0L,
                        fee.toLongOrNull() ?: 0L,
                        bahan.toLongOrNull() ?: 0L,
                        lainnya.toLongOrNull() ?: 0L,
                        notes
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
private fun FinanceNumField(
    label: String,
    value: String,
    allowNegative: Boolean = false,
    decimal: Boolean = false,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            val filtered = raw.filter { ch ->
                ch.isDigit() || (allowNegative && ch == '-') || (decimal && (ch == '.' || ch == ','))
            }
            onChange(filtered)
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
