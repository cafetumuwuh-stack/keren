package com.example.data.excel

import com.example.data.finance.FinancialRecapCalculator
import com.example.data.finance.PosOperationsCalculator
import com.example.data.model.BusinessUnit
import com.example.data.model.DailyCashLedgerEntity
import com.example.data.model.DailyMenuSaleEntity
import com.example.data.model.FinancialRecapSummary
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuSegment
import com.example.data.model.MonthComparisonSummary
import com.example.data.model.MonthlyFinanceInputEntity
import com.example.data.model.PosManagementSummary
import com.example.data.model.PosTransactionEntity
import com.example.data.model.ShiftCashMovementEntity
import com.example.data.model.ShiftSessionEntity
import com.example.data.model.StorePosSettingsEntity
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Document
import org.w3c.dom.Element

data class ParsedFinancialWorkbook(
    val menuSales: List<DailyMenuSaleEntity>,
    val dailyCashLedgers: List<DailyCashLedgerEntity>,
    val monthlyInputs: List<MonthlyFinanceInputEntity>
)

object FinancialExcelEngine {

    private val archiveMonthNames = mapOf(
        "01" to "JANUARI",
        "02" to "FEBRUARI",
        "03" to "MARET",
        "04" to "APRIL",
        "05" to "MEI",
        "06" to "JUNI",
        "07" to "JULI",
        "08" to "AGUSTUS",
        "09" to "SEPTEMBER",
        "10" to "OKTOBER",
        "11" to "NOVEMBER",
        "12" to "DESEMBER"
    )

    fun archiveSheetTitleForMonth(monthKey: String): String {
        val m = monthKey.split("-").getOrNull(1) ?: "11"
        val name = archiveMonthNames[m] ?: monthKey
        return "DATA $name"
    }

    fun exportRekapitulasiXlsx(
        outputStream: OutputStream,
        activeMonthKey: String,
        recap: FinancialRecapSummary,
        comparison: MonthComparisonSummary,
        masterMenu: List<MasterMenuItemEntity>,
        menuSales: List<DailyMenuSaleEntity>,
        dailyLedgers: List<DailyCashLedgerEntity>,
        monthlyInputs: List<MonthlyFinanceInputEntity>,
        posTransactions: List<PosTransactionEntity> = emptyList(),
        cashMovements: List<ShiftCashMovementEntity> = emptyList(),
        shiftSessions: List<ShiftSessionEntity> = emptyList(),
        posSettings: StorePosSettingsEntity = StorePosSettingsEntity()
    ) {
        val activeLedgers = dailyLedgers.filter { it.monthKey == activeMonthKey }.sortedBy { it.dateKey }
        val otherMonths = dailyLedgers.map { it.monthKey }
            .distinct()
            .filter { it.isNotBlank() && it != activeMonthKey }
            .sortedDescending()

        val monthPosTxs = posTransactions.filter { it.monthKey == activeMonthKey }
        val prevPosTxs = posTransactions.filter { it.monthKey == FinancialRecapCalculator.previousMonthKey(activeMonthKey) }
        val monthCashMovements = cashMovements.filter { it.monthKey == activeMonthKey }
        val posSummary = PosOperationsCalculator.computePosManagementSummary(
            periodLabel = recap.monthLabel,
            transactions = monthPosTxs,
            previousPeriodTransactions = prevPosTxs,
            cashMovements = monthCashMovements,
            shiftSessions = shiftSessions,
            settings = posSettings,
            fallbackLedgers = activeLedgers
        )

        val sheets = mutableListOf<Pair<String, String>>()

        sheets += "REKAPITULASI" to buildRekapitulasiSheetXml(recap, activeLedgers.size, menuSales.size)
        sheets += "RINGKASAN UNIT" to buildRingkasanUnitSheetXml(recap.monthLabel, posSummary)
        sheets += "UNIT BAR" to buildUnitDetailSheetXml(BusinessUnit.BAR, recap.monthLabel, monthPosTxs, prevPosTxs, monthCashMovements, activeLedgers)
        sheets += "UNIT BILLIARD" to buildUnitDetailSheetXml(BusinessUnit.BILLIARD, recap.monthLabel, monthPosTxs, prevPosTxs, monthCashMovements, activeLedgers)
        sheets += "UNIT GOR" to buildUnitDetailSheetXml(BusinessUnit.GOR, recap.monthLabel, monthPosTxs, prevPosTxs, monthCashMovements, activeLedgers)
        sheets += "INPUT BULANAN" to buildInputBulananSheetXml(activeMonthKey, recap, monthlyInputs)
        sheets += "PERBANDINGAN" to buildPerbandinganSheetXml(comparison)
        sheets += "PENJUALAN HARIAN" to buildPenjualanHarianSheetXml(
            menuSales.sortedWith(compareByDescending<DailyMenuSaleEntity> { it.dateKey }.thenBy { it.menuName }),
            masterMenu
        )
        sheets += "DATA CASH" to buildDataCashSheetXml(
            title = "DATA CASH - ${FinancialRecapCalculator.formatMonthLabel(activeMonthKey).uppercase(Locale.ROOT)}",
            monthKey = activeMonthKey,
            rowsList = activeLedgers,
            useFormulaLinksToPenjualan = true
        )

        otherMonths.forEach { mKey ->
            val archiveRows = dailyLedgers.filter { it.monthKey == mKey }.sortedBy { it.dateKey }
            val sheetName = archiveSheetTitleForMonth(mKey).take(31)
            sheets += sheetName to buildDataCashSheetXml(
                title = "$sheetName (${mKey})",
                monthKey = mKey,
                rowsList = archiveRows,
                useFormulaLinksToPenjualan = true
            )
        }

        ZipOutputStream(outputStream).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", buildContentTypesXml(sheets.size))
            writeZipEntry(zip, "_rels/.rels", rootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", buildWorkbookXml(sheets.map { it.first }))
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheets.size))
            writeZipEntry(zip, "xl/styles.xml", buildStylesXml())
            sheets.forEachIndexed { index, (_, xml) ->
                writeZipEntry(zip, "xl/worksheets/sheet${index + 1}.xml", xml)
            }
        }
    }

    private fun buildRingkasanUnitSheetXml(
        monthLabel: String,
        posSummary: PosManagementSummary
    ): String {
        val rows = mutableListOf<String>()
        rows += rowXml(1, listOf(strCell("A1", "RINGKASAN UNIT USAHA — ${monthLabel.uppercase(Locale.ROOT)}", 1)))
        rows += rowXml(2, listOf(strCell("A2", "Total gabungan Bar, Billiard, dan GOR otomatis dari transaksi POS & Ledger.")))
        rows += rowXml(
            4,
            listOf(
                strCell("A4", "Unit Usaha", 1),
                strCell("B4", "Cash", 1),
                strCell("C4", "QRIS", 1),
                strCell("D4", "Debit", 1),
                strCell("E4", "Online", 1),
                strCell("F4", "Piutang Bon", 1),
                strCell("G4", "Total Penjualan", 1),
                strCell("H4", "HPP", 1),
                strCell("I4", "Laba Kotor", 1),
                strCell("J4", "Gross Margin %", 1)
            )
        )
        val unitSheetRefs = mapOf(
            BusinessUnit.BAR to "UNIT BAR",
            BusinessUnit.BILLIARD to "UNIT BILLIARD",
            BusinessUnit.GOR to "UNIT GOR"
        )
        posSummary.unitRows.filter { it.unit != null }.forEachIndexed { idx, row ->
            val r = 5 + idx
            val uSheet = unitSheetRefs[row.unit] ?: "UNIT BAR"
            rows += rowXml(
                r,
                listOf(
                    strCell("A$r", row.label, 4),
                    formulaNumCell("B$r", "'$uSheet'!B5", row.cashAmount.toDouble(), 3),
                    formulaNumCell("C$r", "'$uSheet'!C5", row.qrisAmount.toDouble(), 3),
                    formulaNumCell("D$r", "'$uSheet'!D5", row.debitAmount.toDouble(), 3),
                    formulaNumCell("E$r", "'$uSheet'!E5", row.onlineAmount.toDouble(), 3),
                    formulaNumCell("F$r", "'$uSheet'!F5", row.bonUnpaidAmount.toDouble(), 3),
                    formulaNumCell("G$r", "SUM(B$r:F$r)", row.totalSales.toDouble(), 4),
                    formulaNumCell("H$r", "'$uSheet'!H5", row.hppTotal.toDouble(), 3),
                    formulaNumCell("I$r", "G$r-H$r", row.grossProfit.toDouble(), 4),
                    formulaNumCell("J$r", "IF(G$r>0,I$r/G$r,0)", row.grossMarginPercent / 100.0, 5)
                )
            )
        }
        val tot = posSummary.unitRows.lastOrNull()
        rows += rowXml(
            8,
            listOf(
                strCell("A8", "TOTAL SEMUA UNIT", 1),
                formulaNumCell("B8", "SUM(B5:B7)", (tot?.cashAmount ?: 0L).toDouble(), 4),
                formulaNumCell("C8", "SUM(C5:C7)", (tot?.qrisAmount ?: 0L).toDouble(), 4),
                formulaNumCell("D8", "SUM(D5:D7)", (tot?.debitAmount ?: 0L).toDouble(), 4),
                formulaNumCell("E8", "SUM(E5:E7)", (tot?.onlineAmount ?: 0L).toDouble(), 4),
                formulaNumCell("F8", "SUM(F5:F7)", (tot?.bonUnpaidAmount ?: 0L).toDouble(), 4),
                formulaNumCell("G8", "SUM(G5:G7)", (tot?.totalSales ?: 0L).toDouble(), 4),
                formulaNumCell("H8", "SUM(H5:H7)", (tot?.hppTotal ?: 0L).toDouble(), 4),
                formulaNumCell("I8", "G8-H8", (tot?.grossProfit ?: 0L).toDouble(), 4),
                formulaNumCell("J8", "IF(G8>0,I8/G8,0)", (tot?.grossMarginPercent ?: 0.0) / 100.0, 5)
            )
        )
        return wrapWorksheet(rows, colWidths = listOf(18, 16, 16, 16, 16, 16, 18, 16, 18, 14))
    }

    private fun buildUnitDetailSheetXml(
        unit: BusinessUnit,
        monthLabel: String,
        posTxs: List<PosTransactionEntity>,
        prevTxs: List<PosTransactionEntity>,
        cashMovements: List<ShiftCashMovementEntity>,
        fallbackLedgers: List<DailyCashLedgerEntity>
    ): String {
        val unitSummary = PosOperationsCalculator.computePosManagementSummary(
            periodLabel = monthLabel,
            transactions = posTxs,
            previousPeriodTransactions = prevTxs,
            cashMovements = cashMovements,
            shiftSessions = emptyList(),
            settings = StorePosSettingsEntity(),
            fallbackLedgers = fallbackLedgers,
            unitFilter = unit
        )
        val unitRow = unitSummary.unitRows.firstOrNull { it.unit == unit }
        val detail = PosOperationsCalculator.computeUnitDetailSummary(
            unit = unit,
            transactions = posTxs,
            previousSamePeriodTransactions = prevTxs,
            cashMovements = cashMovements,
            fallbackLedgers = fallbackLedgers
        )
        val rows = mutableListOf<String>()
        rows += rowXml(1, listOf(strCell("A1", "LAPORAN UNIT ${unit.label.uppercase(Locale.ROOT)} — ${monthLabel.uppercase(Locale.ROOT)}", 1)))
        rows += rowXml(
            4,
            listOf(
                strCell("A4", "Unit", 1),
                strCell("B4", "Cash", 1),
                strCell("C4", "QRIS", 1),
                strCell("D4", "Debit", 1),
                strCell("E4", "Online", 1),
                strCell("F4", "Bon Belum Lunas", 1),
                strCell("G4", "Total Omzet", 1),
                strCell("H4", "HPP", 1),
                strCell("I4", "Laba Kotor", 1)
            )
        )
        rows += rowXml(
            5,
            listOf(
                strCell("A5", unit.label, 4),
                numCell("B5", (unitRow?.cashAmount ?: 0L).toDouble(), 3),
                numCell("C5", (unitRow?.qrisAmount ?: 0L).toDouble(), 3),
                numCell("D5", (unitRow?.debitAmount ?: 0L).toDouble(), 3),
                numCell("E5", (unitRow?.onlineAmount ?: 0L).toDouble(), 3),
                numCell("F5", (unitRow?.bonUnpaidAmount ?: 0L).toDouble(), 3),
                formulaNumCell("G5", "SUM(B5:F5)", detail.totalRevenue.toDouble(), 4),
                numCell("H5", detail.totalHpp.toDouble(), 3),
                formulaNumCell("I5", "G5-H5", detail.grossProfit.toDouble(), 4)
            )
        )
        rows += rowXml(7, listOf(strCell("A7", "Rata-rata / Hari"), numCell("B7", detail.averagePerDay.toDouble(), 3)))
        rows += rowXml(
            9,
            listOf(
                strCell("A9", "Menu / Item", 1),
                strCell("B9", "Qty", 1),
                strCell("C9", "Omzet", 1),
                strCell("D9", "HPP", 1),
                strCell("E9", "Laba Kotor", 1),
                strCell("F9", "Margin %", 1)
            )
        )
        detail.topMenus.forEachIndexed { idx, m ->
            val r = 10 + idx
            rows += rowXml(
                r,
                listOf(
                    strCell("A$r", m.menuName),
                    numCell("B$r", m.qty.toDouble(), 3),
                    numCell("C$r", m.revenue.toDouble(), 3),
                    numCell("D$r", m.hpp.toDouble(), 3),
                    formulaNumCell("E$r", "C$r-D$r", m.grossProfit.toDouble(), 3),
                    formulaNumCell("F$r", "IF(C$r>0,E$r/C$r,0)", m.marginPercent / 100.0, 5)
                )
            )
        }
        return wrapWorksheet(rows, colWidths = listOf(26, 16, 16, 16, 16, 16, 18, 16, 18))
    }

    private fun buildRekapitulasiSheetXml(
        recap: FinancialRecapSummary,
        activeLedgerCount: Int,
        activeMenuSalesCount: Int
    ): String {
        val cashLastRow = (4 + activeLedgerCount).coerceAtLeast(5)
        val salesLastRow = (4 + activeMenuSalesCount).coerceAtLeast(5)
        val rows = mutableListOf<String>()

        rows += rowXml(1, listOf(strCell("A1", "REKAPITULASI KEUANGAN TUMUWUH CAFE & BAR — ${recap.monthLabel.uppercase(Locale.ROOT)}", 1)))
        rows += rowXml(2, listOf(strCell("A2", "Ringkasan Otomatis (Rumus Excel Aktif)")))

        // KPI Header
        rows += rowXml(
            4,
            listOf(
                strCell("A4", "Total Pendapatan", 1),
                strCell("B4", "Total Pengeluaran", 1),
                strCell("C4", "Neraca Dagang Bersih", 1),
                strCell("D4", "Net Profit", 1),
                strCell("E4", "Free Cash Flow", 1),
                strCell("F4", "Status", 1)
            )
        )
        rows += rowXml(
            5,
            listOf(
                formulaNumCell("A5", "SUM(B10:B15)", recap.totalPendapatan.toDouble(), 4),
                formulaNumCell("B5", "SUM(E10:E12)", recap.totalPengeluaran.toDouble(), 4),
                formulaNumCell("C5", "A5-B5", recap.neracaDagangBersih.toDouble(), 4),
                formulaNumCell("D5", "'INPUT BULANAN'!C23", recap.netProfit.toDouble(), 4),
                formulaNumCell("E5", "'INPUT BULANAN'!C24", recap.freeCashFlow.toDouble(), 4),
                formulaStrCell("F5", "IF(C5>=0,\"SURPLUS\",\"DEFISIT\")", if (recap.isSurplus) "SURPLUS" else "DEFISIT", if (recap.isSurplus) 8 else 9)
            )
        )

        // Section 2: Neraca Dagang
        rows += rowXml(8, listOf(strCell("A8", "NERACA DAGANG", 1), strCell("B8", "Pendapatan (Rp)", 1), strCell("C8", "% Share", 1), strCell("D8", "Pengeluaran", 1), strCell("E8", "Jumlah (Rp)", 1), strCell("F8", "% Biaya", 1)))
        val revFormulas = listOf(
            "Bar Cash" to ("SUM('DATA CASH'!C5:C$cashLastRow)" to (recap.revenueChannels.getOrNull(0)?.amount ?: 0L)),
            "Bar Bank/QRIS" to ("SUM('DATA CASH'!D5:D$cashLastRow)" to (recap.revenueChannels.getOrNull(1)?.amount ?: 0L)),
            "Bar Online" to ("SUM('DATA CASH'!B5:B$cashLastRow)" to (recap.revenueChannels.getOrNull(2)?.amount ?: 0L)),
            "Billiard Cash" to ("SUM('DATA CASH'!E5:E$cashLastRow)" to (recap.revenueChannels.getOrNull(3)?.amount ?: 0L)),
            "Billiard Bank/QRIS" to ("SUM('DATA CASH'!F5:F$cashLastRow)" to (recap.revenueChannels.getOrNull(4)?.amount ?: 0L)),
            "Penyesuaian Billiard Manual" to ("'INPUT BULANAN'!B12" to (recap.revenueChannels.getOrNull(5)?.amount ?: 0L))
        )
        val expFormulas = listOf(
            "Fee & Komisi" to ("SUM('DATA CASH'!G5:G$cashLastRow)" to (recap.expenseChannels.getOrNull(0)?.amount ?: 0L)),
            "Bahan Baku" to ("SUM('DATA CASH'!H5:H$cashLastRow)" to (recap.expenseChannels.getOrNull(1)?.amount ?: 0L)),
            "Lain-lain" to ("SUM('DATA CASH'!I5:I$cashLastRow)" to (recap.expenseChannels.getOrNull(2)?.amount ?: 0L))
        )
        for (i in 0 until 6) {
            val r = 10 + i
            val (revName, revPair) = revFormulas[i]
            val cells = mutableListOf(
                strCell("A$r", revName),
                formulaNumCell("B$r", revPair.first, revPair.second.toDouble(), 3),
                formulaNumCell("C$r", "IF(\$A\$5>0,B$r/\$A\$5,0)", if (recap.totalPendapatan > 0) revPair.second.toDouble() / recap.totalPendapatan.toDouble() else 0.0, 5)
            )
            if (i < expFormulas.size) {
                val (expName, expPair) = expFormulas[i]
                cells += strCell("D$r", expName)
                cells += formulaNumCell("E$r", expPair.first, expPair.second.toDouble(), 3)
                cells += formulaNumCell("F$r", "IF(\$B\$5>0,E$r/\$B\$5,0)", if (recap.totalPengeluaran > 0) expPair.second.toDouble() / recap.totalPengeluaran.toDouble() else 0.0, 5)
            }
            rows += rowXml(r, cells)
        }

        // Section 3: Pembukuan Debit / Kredit (Rows 18..31)
        rows += rowXml(18, listOf(strCell("A18", "PEMBUKUAN DEBIT / KREDIT", 1), strCell("B18", "Debit (Rp)", 1), strCell("C18", "Kredit (Rp)", 1), strCell("D18", "Saldo Berjalan (Rp)", 1)))
        val dkAccountFormulas = listOf(
            Triple("Kas Bar", "0", "B10"),
            Triple("Bank/QRIS Bar", "0", "B11"),
            Triple("Penjualan Online", "0", "B12"),
            Triple("Kas Billiard", "0", "B13"),
            Triple("Bank/QRIS Billiard", "0", "B14"),
            Triple("Penyesuaian Billiard Manual", "IF(B15<0,ABS(B15),0)", "IF(B15>=0,B15,0)"),
            Triple("Beban Fee", "E10", "0"),
            Triple("Beban Bahan Baku", "E11", "0"),
            Triple("Beban Lain-lain", "E12", "0"),
            Triple("Beban Operasional", "'INPUT BULANAN'!B11", "0"),
            Triple("Beban Penyusutan", "'INPUT BULANAN'!B13", "0"),
            Triple("Beban Pajak", "ROUND(A5*'INPUT BULANAN'!B14/100,0)", "0")
        )
        recap.debitCreditRows.forEachIndexed { idx, dk ->
            val r = 19 + idx
            val fSpec = dkAccountFormulas.getOrNull(idx)
            val saldoFormula = if (idx == 0) "C$r-B$r" else "D${r - 1}+C$r-B$r"
            rows += rowXml(
                r,
                listOf(
                    strCell("A$r", dk.accountName),
                    formulaNumCell("B$r", fSpec?.second ?: "0", dk.debit.toDouble(), 3),
                    formulaNumCell("C$r", fSpec?.third ?: "0", dk.credit.toDouble(), 3),
                    formulaNumCell("D$r", saldoFormula, dk.runningBalance.toDouble(), 4)
                )
            )
        }
        rows += rowXml(
            31,
            listOf(
                strCell("A31", "Cek Keseimbangan Saldo = Net Profit", 4),
                formulaStrCell("B31", "IF(ROUND(D30,0)=ROUND(D5,0),\"SEIMBANG\",\"SELISIH\")", if (recap.isBalancedWithNetProfit) "SEIMBANG" else "SELISIH", if (recap.isBalancedWithNetProfit) 8 else 9)
            )
        )

        // Section 4: Rekap Minuman vs Billiard (Rows 34..37)
        rows += rowXml(34, listOf(strCell("A34", "REKAP SEGMEN", 1), strCell("B34", "Total Omset (Rp)", 1), strCell("C34", "% Kontribusi", 1), strCell("D34", "Rata-rata/Hari", 1), strCell("E34", "Qty / Sesi", 1), strCell("F34", "Menu Terlaris", 1)))
        rows += rowXml(
            35,
            listOf(
                strCell("A35", recap.minumanSummary.segmentLabel),
                formulaNumCell("B35", "B10+B11+B12", recap.minumanSummary.totalAmount.toDouble(), 3),
                formulaNumCell("C35", "IF(\$A\$5>0,B35/\$A\$5,0)", recap.minumanSummary.contributionPercent / 100.0, 5),
                numCell("D35", recap.minumanSummary.averagePerDay.toDouble(), 3),
                numCell("E35", recap.minumanSummary.totalUnitsOrSessions.toDouble(), 3),
                strCell("F35", recap.minumanSummary.topItemName)
            )
        )
        rows += rowXml(
            36,
            listOf(
                strCell("A36", recap.billiardSummary.segmentLabel),
                formulaNumCell("B36", "B13+B14+B15", recap.billiardSummary.totalAmount.toDouble(), 3),
                formulaNumCell("C36", "IF(\$A\$5>0,B36/\$A\$5,0)", recap.billiardSummary.contributionPercent / 100.0, 5),
                numCell("D36", recap.billiardSummary.averagePerDay.toDouble(), 3),
                numCell("E36", recap.billiardSummary.totalUnitsOrSessions.toDouble(), 3),
                strCell("F36", recap.billiardSummary.topItemName)
            )
        )

        // Section 5: Rincian Menu (Rows 39+)
        rows += rowXml(
            39,
            listOf(
                strCell("A39", "MENU", 1),
                strCell("B39", "Segmen", 1),
                strCell("C39", "Qty Cash", 1),
                strCell("D39", "Qty QRIS", 1),
                strCell("E39", "Total Qty", 1),
                strCell("F39", "Cash (Rp)", 1),
                strCell("G39", "QRIS (Rp)", 1),
                strCell("H39", "Total Omset (Rp)", 1)
            )
        )
        val mStart = "${recap.monthKey}-01"
        val mEnd = "${recap.monthKey}-31"
        recap.menuRows.forEachIndexed { idx, m ->
            val r = 40 + idx
            rows += rowXml(
                r,
                listOf(
                    strCell("A$r", m.menuName),
                    strCell("B$r", m.segment.label),
                    formulaNumCell("C$r", "SUMIFS('PENJUALAN HARIAN'!\$D\$5:\$D\$$salesLastRow,'PENJUALAN HARIAN'!\$B\$5:\$B\$$salesLastRow,A$r,'PENJUALAN HARIAN'!\$A\$5:\$A\$$salesLastRow,\">=$mStart\",'PENJUALAN HARIAN'!\$A\$5:\$A\$$salesLastRow,\"<=$mEnd\")", m.cashQty.toDouble(), 3),
                    formulaNumCell("D$r", "SUMIFS('PENJUALAN HARIAN'!\$E\$5:\$E\$$salesLastRow,'PENJUALAN HARIAN'!\$B\$5:\$B\$$salesLastRow,A$r,'PENJUALAN HARIAN'!\$A\$5:\$A\$$salesLastRow,\">=$mStart\",'PENJUALAN HARIAN'!\$A\$5:\$A\$$salesLastRow,\"<=$mEnd\")", m.qrisQty.toDouble(), 3),
                    formulaNumCell("E$r", "C$r+D$r", m.totalQty.toDouble(), 3),
                    formulaNumCell("F$r", "SUMIFS('PENJUALAN HARIAN'!\$G\$5:\$G\$$salesLastRow,'PENJUALAN HARIAN'!\$B\$5:\$B\$$salesLastRow,A$r,'PENJUALAN HARIAN'!\$A\$5:\$A\$$salesLastRow,\">=$mStart\",'PENJUALAN HARIAN'!\$A\$5:\$A\$$salesLastRow,\"<=$mEnd\")", m.cashRevenue.toDouble(), 3),
                    formulaNumCell("G$r", "SUMIFS('PENJUALAN HARIAN'!\$H\$5:\$H\$$salesLastRow,'PENJUALAN HARIAN'!\$B\$5:\$B\$$salesLastRow,A$r,'PENJUALAN HARIAN'!\$A\$5:\$A\$$salesLastRow,\">=$mStart\",'PENJUALAN HARIAN'!\$A\$5:\$A\$$salesLastRow,\"<=$mEnd\")", m.qrisRevenue.toDouble(), 3),
                    formulaNumCell("H$r", "F$r+G$r", m.totalRevenue.toDouble(), 4)
                )
            )
        }

        return wrapWorksheet(rows, colWidths = listOf(28, 18, 18, 18, 16, 18, 18, 20))
    }

    private fun buildInputBulananSheetXml(
        activeMonthKey: String,
        recap: FinancialRecapSummary,
        monthlyInputs: List<MonthlyFinanceInputEntity>
    ): String {
        val current = monthlyInputs.firstOrNull { it.monthKey == activeMonthKey }
            ?: MonthlyFinanceInputEntity(id = activeMonthKey, monthKey = activeMonthKey)
        val rows = mutableListOf<String>()

        rows += rowXml(1, listOf(strCell("A1", "INPUT BULANAN & PEMBUKUAN 2026", 1), strCell("B1", activeMonthKey, 2)))
        rows += rowXml(2, listOf(strCell("A2", "Sel kuning adalah sel input manual yang dapat diedit dan diimpor kembali.")))

        rows += rowXml(4, listOf(strCell("A4", "Parameter Biaya Bulanan", 1), strCell("B4", "Nilai Input", 1)))
        rows += rowXml(5, listOf(strCell("A5", "Gaji & Insentif (Rp)"), numCell("B5", current.gajiInsentif.toDouble(), 6)))
        rows += rowXml(6, listOf(strCell("A6", "Sewa Tempat (Rp)"), numCell("B6", current.sewa.toDouble(), 6)))
        rows += rowXml(7, listOf(strCell("A7", "Listrik, Air & Internet (Rp)"), numCell("B7", current.listrikAirInternet.toDouble(), 6)))
        rows += rowXml(8, listOf(strCell("A8", "Pemasaran & Promosi (Rp)"), numCell("B8", current.pemasaranPromosi.toDouble(), 6)))
        rows += rowXml(9, listOf(strCell("A9", "Perawatan & Perlengkapan (Rp)"), numCell("B9", current.perawatanPerlengkapan.toDouble(), 6)))
        rows += rowXml(10, listOf(strCell("A10", "Biaya Operasional Lain (Rp)"), numCell("B10", current.biayaOperasionalLain.toDouble(), 6)))
        rows += rowXml(11, listOf(strCell("A11", "Total Biaya Operasional (Otomatis)", 4), formulaNumCell("B11", "SUM(B5:B10)", current.totalBiayaOperasional.toDouble(), 4)))
        rows += rowXml(12, listOf(strCell("A12", "Penyesuaian Billiard Manual (Rp)"), numCell("B12", current.penyesuaianBilliardManual.toDouble(), 6)))
        rows += rowXml(13, listOf(strCell("A13", "Penyusutan Aset Non-Kas (Rp)"), numCell("B13", current.penyusutanAset.toDouble(), 6)))
        rows += rowXml(14, listOf(strCell("A14", "Pajak (% dari Pendapatan)"), numCell("B14", current.pajakPersen, 7)))
        rows += rowXml(15, listOf(strCell("A15", "Perubahan Modal Kerja (Rp)"), numCell("B15", current.perubahanModalKerja.toDouble(), 6)))
        rows += rowXml(16, listOf(strCell("A16", "Belanja Modal / Capex (Rp)"), numCell("B16", current.capex.toDouble(), 6)))
        rows += rowXml(17, listOf(strCell("A17", "Bagi Hasil (% dari Net Profit)"), numCell("B17", current.bagiHasilPersen, 7)))

        // Hasil Pembukuan Bulan Ini vs Bulan Lalu (Rows 19..26)
        rows += rowXml(
            19,
            listOf(
                strCell("A19", "HASIL PEMBUKUAN", 1),
                strCell("B19", "Bulan Lalu", 1),
                strCell("C19", "Bulan Ini (${recap.monthLabel})", 1),
                strCell("D19", "Selisih", 1),
                strCell("E19", "Growth MoM", 1)
            )
        )
        val hasilFormulas = listOf(
            "REKAPITULASI!A5",
            "REKAPITULASI!B5",
            "C20-C21",
            "C22-B11-B13-ROUND(C20*B14/100,0)",
            "C23+B13-B15-B16",
            "IF(C20>0,C23/C20,0)"
        )
        recap.hasilPembukuan.forEachIndexed { idx, row ->
            val r = 20 + idx
            val styleNum = if (row.isPercentage) 5 else 3
            val currCellValue = if (row.isPercentage) row.currentMonthValue / 100.0 else row.currentMonthValue
            val prevCellValue = if (row.isPercentage) row.prevMonthValue / 100.0 else row.prevMonthValue
            val diffCellValue = if (row.isPercentage) row.differenceValue / 100.0 else row.differenceValue
            rows += rowXml(
                r,
                listOf(
                    strCell("A$r", row.label, 4),
                    numCell("B$r", prevCellValue, styleNum),
                    formulaNumCell("C$r", hasilFormulas[idx], currCellValue, styleNum),
                    formulaNumCell("D$r", "C$r-B$r", diffCellValue, styleNum),
                    if (!row.isPercentage) {
                        formulaNumCell("E$r", "IF(ABS(B$r)>0,(C$r-B$r)/ABS(B$r),0)", (row.growthMomPercent ?: 0.0) / 100.0, 5)
                    } else {
                        strCell("E$r", "-")
                    }
                )
            )
        }

        // Pembukuan Bulanan 2026 (Rows 29..42)
        rows += rowXml(
            29,
            listOf(
                strCell("A29", "PEMBUKUAN BULANAN 2026", 1),
                strCell("B29", "Pendapatan", 1),
                strCell("C29", "Pengeluaran", 1),
                strCell("D29", "Neraca Dagang", 1),
                strCell("E29", "Biaya Ops", 1),
                strCell("F29", "Net Profit", 1),
                strCell("G29", "Free Cash Flow", 1),
                strCell("H29", "Margin", 1)
            )
        )
        recap.monthlyBook2026.forEachIndexed { idx, mb ->
            val r = 30 + idx
            rows += rowXml(
                r,
                listOf(
                    strCell("A$r", mb.monthLabel),
                    numCell("B$r", mb.pendapatan.toDouble(), 3),
                    numCell("C$r", mb.pengeluaran.toDouble(), 3),
                    formulaNumCell("D$r", "B$r-C$r", mb.neracaDagangBersih.toDouble(), 3),
                    numCell("E$r", mb.biayaOperasional.toDouble(), 3),
                    numCell("F$r", mb.netProfit.toDouble(), 3),
                    numCell("G$r", mb.freeCashFlow.toDouble(), 3),
                    formulaNumCell("H$r", "IF(B$r>0,F$r/B$r,0)", mb.netMarginPercent / 100.0, 5)
                )
            )
        }
        rows += rowXml(
            42,
            listOf(
                strCell("A42", "TOTAL YTD 2026", 4),
                formulaNumCell("B42", "SUM(B30:B41)", recap.ytdPendapatan.toDouble(), 4),
                formulaNumCell("C42", "SUM(C30:C41)", recap.ytdPengeluaran.toDouble(), 4),
                formulaNumCell("D42", "SUM(D30:D41)", recap.ytdNeracaDagang.toDouble(), 4),
                formulaNumCell("E42", "SUM(E30:E41)", recap.monthlyBook2026.sumOf { it.biayaOperasional }.toDouble(), 4),
                formulaNumCell("F42", "SUM(F30:F41)", recap.ytdNetProfit.toDouble(), 4),
                formulaNumCell("G42", "SUM(G30:G41)", recap.ytdFreeCashFlow.toDouble(), 4),
                formulaNumCell("H42", "IF(B42>0,F42/B42,0)", if (recap.ytdPendapatan > 0) recap.ytdNetProfit.toDouble() / recap.ytdPendapatan.toDouble() else 0.0, 5)
            )
        )

        return wrapWorksheet(rows, colWidths = listOf(34, 18, 22, 18, 16, 18, 18, 12))
    }

    private fun buildPerbandinganSheetXml(comparison: MonthComparisonSummary): String {
        val rows = mutableListOf<String>()
        rows += rowXml(1, listOf(strCell("A1", "PERBANDINGAN ANTAR BULAN", 1), strCell("B1", comparison.monthALabel, 2), strCell("C1", comparison.monthBLabel, 2)))
        rows += rowXml(2, listOf(strCell("A2", "Mode Periode Sama"), strCell("B2", if (comparison.samePeriodMode) "YA (Tgl 1..${comparison.cutoffDay})" else "TIDAK (Bulan Penuh)", 2)))

        rows += rowXml(4, listOf(strCell("A4", "Indikator", 1), strCell("B4", comparison.monthALabel, 1), strCell("C4", comparison.monthBLabel, 1), strCell("D4", "Selisih", 1), strCell("E4", "Growth %", 1)))
        comparison.indicators.forEachIndexed { idx, row ->
            val r = 5 + idx
            rows += rowXml(
                r,
                listOf(
                    strCell("A$r", row.label, 4),
                    numCell("B$r", row.monthAValue.toDouble(), 3),
                    numCell("C$r", row.monthBValue.toDouble(), 3),
                    formulaNumCell("D$r", "C$r-B$r", row.diffValue.toDouble(), 3),
                    formulaNumCell("E$r", "IF(ABS(B$r)>0,(C$r-B$r)/ABS(B$r),0)", (row.growthPercent ?: 0.0) / 100.0, 5)
                )
            )
        }

        // Proyeksi penuh
        rows += rowXml(12, listOf(strCell("A12", "Proyeksi Kasar Bulan Penuh", 4), numCell("B12", comparison.projectedFullMonthA.toDouble(), 4), numCell("C12", comparison.projectedFullMonthB.toDouble(), 4), formulaNumCell("D12", "C12-B12", (comparison.projectedFullMonthB - comparison.projectedFullMonthA).toDouble(), 4)))

        // Perbandingan Menu
        rows += rowXml(15, listOf(strCell("A15", "MENU", 1), strCell("B15", "Segmen", 1), strCell("C15", "Qty A", 1), strCell("D15", "Qty B", 1), strCell("E15", "Qty/Hari A", 1), strCell("F15", "Qty/Hari B", 1), strCell("G15", "Omset A", 1), strCell("H15", "Omset B", 1)))
        comparison.menuComparisons.forEachIndexed { idx, m ->
            val r = 16 + idx
            rows += rowXml(
                r,
                listOf(
                    strCell("A$r", m.menuName),
                    strCell("B$r", m.segment.label),
                    numCell("C$r", m.qtyA.toDouble(), 3),
                    numCell("D$r", m.qtyB.toDouble(), 3),
                    numCell("E$r", m.qtyPerDayA),
                    numCell("F$r", m.qtyPerDayB),
                    numCell("G$r", m.revA.toDouble(), 3),
                    numCell("H$r", m.revB.toDouble(), 3)
                )
            )
        }
        return wrapWorksheet(rows, colWidths = listOf(30, 18, 18, 18, 14, 14, 18, 18))
    }

    private fun buildPenjualanHarianSheetXml(
        sales: List<DailyMenuSaleEntity>,
        masterMenu: List<MasterMenuItemEntity>
    ): String {
        val rows = mutableListOf<String>()
        rows += rowXml(1, listOf(strCell("A1", "PENJUALAN HARIAN PER MENU (INPUT KASIR)", 1)))
        rows += rowXml(2, listOf(strCell("A2", "Tanggal (yyyy-MM-dd), Menu, Qty Cash, dan Qty QRIS dapat diinput pada sel kuning.")))
        rows += rowXml(
            4,
            listOf(
                strCell("A4", "Tanggal", 1),
                strCell("B4", "Menu", 1),
                strCell("C4", "Segmen", 1),
                strCell("D4", "Order Cash", 1),
                strCell("E4", "Order QRIS", 1),
                strCell("F4", "Harga Satuan", 1),
                strCell("G4", "Total Cash", 1),
                strCell("H4", "Total QRIS", 1),
                strCell("I4", "Omset Harian", 1),
                strCell("J4", "Kasir", 1)
            )
        )
        sales.forEachIndexed { idx, s ->
            val r = 5 + idx
            rows += rowXml(
                r,
                listOf(
                    strCell("A$r", s.dateKey, 2),
                    strCell("B$r", s.menuName, 2),
                    strCell("C$r", s.segmentEnum().label),
                    numCell("D$r", s.cashQty.toDouble(), 6),
                    numCell("E$r", s.qrisQty.toDouble(), 6),
                    numCell("F$r", s.unitPrice.toDouble(), 6),
                    formulaNumCell("G$r", "D$r*F$r", s.cashTotal.toDouble(), 3),
                    formulaNumCell("H$r", "E$r*F$r", s.qrisTotal.toDouble(), 3),
                    formulaNumCell("I$r", "G$r+H$r", s.dailyTurnover.toDouble(), 4),
                    strCell("J$r", s.cashierId)
                )
            )
        }
        return wrapWorksheet(rows, colWidths = listOf(14, 24, 12, 12, 12, 16, 16, 16, 18, 12))
    }

    private fun buildDataCashSheetXml(
        title: String,
        monthKey: String,
        rowsList: List<DailyCashLedgerEntity>,
        useFormulaLinksToPenjualan: Boolean
    ): String {
        val rows = mutableListOf<String>()
        rows += rowXml(1, listOf(strCell("A1", title, 1), strCell("B1", monthKey)))
        rows += rowXml(2, listOf(strCell("A2", "Pencatatan kas harian non-kumulatif. Hanya tanggal yang tercatat.")))
        rows += rowXml(
            4,
            listOf(
                strCell("A4", "Tanggal", 1),
                strCell("B4", "Online", 1),
                strCell("C4", "Minuman Cash", 1),
                strCell("D4", "Minuman Bank/QRIS", 1),
                strCell("E4", "Billiard Cash", 1),
                strCell("F4", "Billiard Bank/QRIS", 1),
                strCell("G4", "Pengeluaran Fee", 1),
                strCell("H4", "Pengeluaran Bahan", 1),
                strCell("I4", "Pengeluaran Lainnya", 1),
                strCell("J4", "Pendapatan Harian", 1),
                strCell("K4", "Pengeluaran Harian", 1),
                strCell("L4", "Neraca Dagang Harian", 1),
                strCell("M4", "Catatan", 1)
            )
        )
        rowsList.forEachIndexed { idx, row ->
            val r = 5 + idx
            val minCashCell = if (useFormulaLinksToPenjualan) {
                formulaNumCell("C$r", "SUMIFS('PENJUALAN HARIAN'!\$G\$5:\$G\$5000,'PENJUALAN HARIAN'!\$A\$5:\$A\$5000,A$r,'PENJUALAN HARIAN'!\$C\$5:\$C\$5000,\"Minuman\")", row.minumanCash.toDouble(), 3)
            } else {
                numCell("C$r", row.minumanCash.toDouble(), 3)
            }
            val minBankCell = if (useFormulaLinksToPenjualan) {
                formulaNumCell("D$r", "SUMIFS('PENJUALAN HARIAN'!\$H\$5:\$H\$5000,'PENJUALAN HARIAN'!\$A\$5:\$A\$5000,A$r,'PENJUALAN HARIAN'!\$C\$5:\$C\$5000,\"Minuman\")", row.minumanBank.toDouble(), 3)
            } else {
                numCell("D$r", row.minumanBank.toDouble(), 3)
            }
            val bilCashCell = if (useFormulaLinksToPenjualan) {
                formulaNumCell("E$r", "SUMIFS('PENJUALAN HARIAN'!\$G\$5:\$G\$5000,'PENJUALAN HARIAN'!\$A\$5:\$A\$5000,A$r,'PENJUALAN HARIAN'!\$C\$5:\$C\$5000,\"Billiard\")", row.billiardCash.toDouble(), 3)
            } else {
                numCell("E$r", row.billiardCash.toDouble(), 3)
            }
            val bilBankCell = if (useFormulaLinksToPenjualan) {
                formulaNumCell("F$r", "SUMIFS('PENJUALAN HARIAN'!\$H\$5:\$H\$5000,'PENJUALAN HARIAN'!\$A\$5:\$A\$5000,A$r,'PENJUALAN HARIAN'!\$C\$5:\$C\$5000,\"Billiard\")", row.billiardBank.toDouble(), 3)
            } else {
                numCell("F$r", row.billiardBank.toDouble(), 3)
            }

            rows += rowXml(
                r,
                listOf(
                    strCell("A$r", row.dateKey, 2),
                    numCell("B$r", row.onlineAmount.toDouble(), 6),
                    minCashCell,
                    minBankCell,
                    bilCashCell,
                    bilBankCell,
                    numCell("G$r", row.expenseFee.toDouble(), 6),
                    numCell("H$r", row.expenseBahan.toDouble(), 6),
                    numCell("I$r", row.expenseLainnya.toDouble(), 6),
                    formulaNumCell("J$r", "SUM(B$r:F$r)", row.totalPendapatanHarian.toDouble(), 4),
                    formulaNumCell("K$r", "SUM(G$r:I$r)", row.totalPengeluaranHarian.toDouble(), 3),
                    formulaNumCell("L$r", "J$r-K$r", row.neracaDagangHarian.toDouble(), 4),
                    strCell("M$r", row.notes)
                )
            )
        }
        return wrapWorksheet(rows, colWidths = listOf(14, 15, 16, 18, 16, 18, 16, 16, 18, 18, 18, 20, 24))
    }

    // --- XLSX Reader / Importer ---

    fun parseFinancialWorkbook(
        inputStream: InputStream,
        masterMenu: List<MasterMenuItemEntity>,
        defaultCashierId: String,
        defaultCashierName: String
    ): ParsedFinancialWorkbook {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) }.orEmpty()
        val rels = entries["xl/_rels/workbook.xml.rels"]?.let { parseWorkbookRels(it) }.orEmpty()
        val sheetPathsByName = entries["xl/workbook.xml"]?.let { parseWorkbookSheets(it, rels) }.orEmpty()

        val masterSegmentByName = masterMenu.associate { it.name.lowercase() to it.segmentEnum() }

        val parsedMenuSales = mutableListOf<DailyMenuSaleEntity>()
        val parsedLedgers = mutableListOf<DailyCashLedgerEntity>()
        val parsedMonthlyInputs = mutableListOf<MonthlyFinanceInputEntity>()

        sheetPathsByName.forEach { (sheetName, path) ->
            val xmlBytes = entries[path] ?: return@forEach
            val grid = parseSheetRows(xmlBytes, sharedStrings)
            val upperName = sheetName.uppercase(Locale.ROOT).trim()

            when {
                upperName.contains("PENJUALAN") -> {
                    grid.forEach { (_, rowCells) ->
                        val dateKey = normalizeExcelDate(rowCells["A"]) ?: return@forEach
                        val menuName = rowCells["B"]?.trim().orEmpty()
                        if (menuName.isBlank() || menuName.equals("Menu", ignoreCase = true)) return@forEach
                        val segRaw = rowCells["C"]?.trim().orEmpty()
                        val segment = when {
                            segRaw.contains("billiard", ignoreCase = true) -> MenuSegment.BILLIARD
                            segRaw.contains("gor", ignoreCase = true) -> MenuSegment.GOR
                            segRaw.contains("tambahan", ignoreCase = true) -> MenuSegment.TAMBAHAN
                            segRaw.contains("minum", ignoreCase = true) -> MenuSegment.MINUMAN
                            else -> masterSegmentByName[menuName.lowercase()] ?: MenuSegment.MINUMAN
                        }
                        val cashQty = parseNumLong(rowCells["D"]).toInt().coerceAtLeast(0)
                        val qrisQty = parseNumLong(rowCells["E"]).toInt().coerceAtLeast(0)
                        val unitPrice = parseNumLong(rowCells["F"]).coerceAtLeast(0L)
                        val cashier = rowCells["J"]?.trim()?.takeIf { it.isNotBlank() } ?: defaultCashierId
                        if (cashQty == 0 && qrisQty == 0) return@forEach
                        parsedMenuSales += DailyMenuSaleEntity(
                            id = "dms_${dateKey}_${menuName.lowercase().replace(Regex("[^a-z0-9]"), "").take(16)}_${cashier.lowercase().take(8)}",
                            dateKey = dateKey,
                            monthKey = dateKey.take(7),
                            menuName = menuName.take(100),
                            segment = segment.name,
                            unitPrice = unitPrice,
                            cashQty = cashQty,
                            qrisQty = qrisQty,
                            cashierId = cashier.take(30),
                            cashierName = defaultCashierName.take(100)
                        )
                    }
                }

                upperName.startsWith("DATA ") -> {
                    grid.forEach { (_, rowCells) ->
                        val dateKey = normalizeExcelDate(rowCells["A"]) ?: return@forEach
                        val online = parseNumLong(rowCells["B"]).coerceAtLeast(0L)
                        val minCash = parseNumLong(rowCells["C"]).coerceAtLeast(0L)
                        val minBank = parseNumLong(rowCells["D"]).coerceAtLeast(0L)
                        val bilCash = parseNumLong(rowCells["E"]).coerceAtLeast(0L)
                        val bilBank = parseNumLong(rowCells["F"]).coerceAtLeast(0L)
                        val fee = parseNumLong(rowCells["G"]).coerceAtLeast(0L)
                        val bahan = parseNumLong(rowCells["H"]).coerceAtLeast(0L)
                        val lainnya = parseNumLong(rowCells["I"]).coerceAtLeast(0L)
                        val notes = rowCells["M"]?.trim().orEmpty().take(300)
                        parsedLedgers += DailyCashLedgerEntity(
                            id = dateKey,
                            dateKey = dateKey,
                            monthKey = dateKey.take(7),
                            onlineAmount = online,
                            minumanCash = minCash,
                            minumanBank = minBank,
                            billiardCash = bilCash,
                            billiardBank = bilBank,
                            expenseFee = fee,
                            expenseBahan = bahan,
                            expenseLainnya = lainnya,
                            notes = notes,
                            recordedBy = defaultCashierId.take(40)
                        )
                    }
                }

                upperName.contains("INPUT BULANAN") -> {
                    val monthKeyRaw = grid[1]?.get("B")?.trim().orEmpty()
                    val monthKey = if (Regex("^\\d{4}-\\d{2}$").matches(monthKeyRaw)) monthKeyRaw else null
                    if (monthKey != null) {
                        val gaji = parseNumLong(grid[5]?.get("B")).coerceAtLeast(0L)
                        val sewa = parseNumLong(grid[6]?.get("B")).coerceAtLeast(0L)
                        val listrik = parseNumLong(grid[7]?.get("B")).coerceAtLeast(0L)
                        val promosi = parseNumLong(grid[8]?.get("B")).coerceAtLeast(0L)
                        val perawatan = parseNumLong(grid[9]?.get("B")).coerceAtLeast(0L)
                        val opsLain = parseNumLong(grid[10]?.get("B")).coerceAtLeast(0L)
                        val adjBilliard = parseNumLong(grid[12]?.get("B"))
                        val penyusutan = parseNumLong(grid[13]?.get("B")).coerceAtLeast(0L)
                        val pajakPersen = parseNumDouble(grid[14]?.get("B")).coerceIn(0.0, 100.0)
                        val modalKerja = parseNumLong(grid[15]?.get("B"))
                        val capex = parseNumLong(grid[16]?.get("B")).coerceAtLeast(0L)
                        val bagiHasil = parseNumDouble(grid[17]?.get("B")).coerceIn(0.0, 100.0)
                        parsedMonthlyInputs += MonthlyFinanceInputEntity(
                            id = monthKey,
                            monthKey = monthKey,
                            gajiInsentif = gaji,
                            sewa = sewa,
                            listrikAirInternet = listrik,
                            pemasaranPromosi = promosi,
                            perawatanPerlengkapan = perawatan,
                            biayaOperasionalLain = opsLain,
                            penyesuaianBilliardManual = adjBilliard,
                            penyusutanAset = penyusutan,
                            pajakPersen = pajakPersen,
                            perubahanModalKerja = modalKerja,
                            capex = capex,
                            bagiHasilPersen = bagiHasil,
                            updatedBy = defaultCashierId.take(40)
                        )
                    }
                }
            }
        }

        return ParsedFinancialWorkbook(
            menuSales = parsedMenuSales,
            dailyCashLedgers = parsedLedgers,
            monthlyInputs = parsedMonthlyInputs
        )
    }

    // --- OpenXML Helpers ---

    private fun parseNumLong(raw: String?): Long =
        raw?.trim()?.replace(",", "")?.toDoubleOrNull()?.toLong() ?: 0L

    private fun parseNumDouble(raw: String?): Double =
        raw?.trim()?.replace(",", "")?.toDoubleOrNull() ?: 0.0

    private fun normalizeExcelDate(raw: String?): String? {
        val text = raw?.trim() ?: return null
        if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(text)) return text
        // Handle yyyy/MM/dd or dd/MM/yyyy
        val slashParts = text.split("/", "-")
        if (slashParts.size == 3) {
            val a = slashParts[0].toIntOrNull()
            val b = slashParts[1].toIntOrNull()
            val c = slashParts[2].toIntOrNull()
            if (a != null && b != null && c != null) {
                if (a in 2020..2099 && b in 1..12 && c in 1..31) {
                    return String.format(Locale.US, "%04d-%02d-%02d", a, b, c)
                }
                if (a in 1..31 && b in 1..12 && c in 2020..2099) {
                    return String.format(Locale.US, "%04d-%02d-%02d", c, b, a)
                }
            }
        }
        // Handle Excel serial day number (e.g., 46331 -> 2026-11-05)
        val serial = text.toDoubleOrNull()?.toInt()
        if (serial != null && serial in 40000..60000) {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, serial)
            }
            return String.format(
                Locale.US,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }
        return null
    }

    private fun parseXmlDoc(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val doc = parseXmlDoc(bytes)
        val siNodes = doc.getElementsByTagName("si")
        val list = ArrayList<String>(siNodes.length)
        for (i in 0 until siNodes.length) {
            val si = siNodes.item(i) as? Element ?: continue
            val tNodes = si.getElementsByTagName("t")
            val sb = StringBuilder()
            for (j in 0 until tNodes.length) {
                sb.append(tNodes.item(j).textContent.orEmpty())
            }
            list += sb.toString()
        }
        return list
    }

    private fun parseWorkbookRels(bytes: ByteArray): Map<String, String> {
        val doc = parseXmlDoc(bytes)
        val relNodes = doc.getElementsByTagName("Relationship")
        val map = mutableMapOf<String, String>()
        for (i in 0 until relNodes.length) {
            val rel = relNodes.item(i) as? Element ?: continue
            val id = rel.getAttribute("Id")
            val target = rel.getAttribute("Target")
            if (id.isNotBlank() && target.isNotBlank()) {
                val normalized = if (target.startsWith("xl/")) target else "xl/${target.trimStart('/')}"
                map[id] = normalized
            }
        }
        return map
    }

    private fun parseWorkbookSheets(bytes: ByteArray, rels: Map<String, String>): Map<String, String> {
        val doc = parseXmlDoc(bytes)
        val sheetNodes = doc.getElementsByTagName("sheet")
        val map = linkedMapOf<String, String>()
        for (i in 0 until sheetNodes.length) {
            val sheet = sheetNodes.item(i) as? Element ?: continue
            val name = sheet.getAttribute("name")
            val rid = sheet.getAttribute("r:id")
            val path = rels[rid]
            if (name.isNotBlank() && !path.isNullOrBlank()) {
                map[name] = path
            }
        }
        return map
    }

    private fun parseSheetRows(bytes: ByteArray, sharedStrings: List<String>): Map<Int, Map<String, String>> {
        val doc = parseXmlDoc(bytes)
        val cellNodes = doc.getElementsByTagName("c")
        val rows = linkedMapOf<Int, MutableMap<String, String>>()
        for (i in 0 until cellNodes.length) {
            val cell = cellNodes.item(i) as? Element ?: continue
            val ref = cell.getAttribute("r")
            if (ref.isBlank()) continue
            val col = ref.takeWhile { it.isLetter() }
            val rowNum = ref.dropWhile { it.isLetter() }.toIntOrNull() ?: continue
            if (col.isBlank()) continue

            val type = cell.getAttribute("t")
            val rawText = if (type == "inlineStr") {
                val tNodes = cell.getElementsByTagName("t")
                if (tNodes.length > 0) tNodes.item(0).textContent.orEmpty() else ""
            } else {
                val vNodes = cell.getElementsByTagName("v")
                if (vNodes.length > 0) vNodes.item(0).textContent.orEmpty() else ""
            }
            val resolved = if (type == "s") {
                sharedStrings.getOrNull(rawText.toIntOrNull() ?: -1) ?: ""
            } else rawText
            rows.getOrPut(rowNum) { linkedMapOf() }[col] = resolved
        }
        return rows
    }

    private fun strCell(ref: String, value: String, style: Int = 0): String =
        """<c r="$ref" t="inlineStr" s="$style"><is><t>${escapeXml(value)}</t></is></c>"""

    private fun numCell(ref: String, value: Double, style: Int = 0): String =
        """<c r="$ref" s="$style"><v>${formatNum(value)}</v></c>"""

    private fun formulaNumCell(ref: String, formula: String, cachedValue: Double, style: Int = 0): String =
        """<c r="$ref" s="$style"><f>${escapeXml(formula)}</f><v>${formatNum(cachedValue)}</v></c>"""

    private fun formulaStrCell(ref: String, formula: String, cachedValue: String, style: Int = 0): String =
        """<c r="$ref" t="str" s="$style"><f>${escapeXml(formula)}</f><v>${escapeXml(cachedValue)}</v></c>"""

    private fun formatNum(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString()
        else String.format(Locale.US, "%.4f", value)

    private fun rowXml(rowNum: Int, cells: List<String>): String =
        """<row r="$rowNum">${cells.joinToString("")}</row>"""

    private fun wrapWorksheet(rows: List<String>, colWidths: List<Int>): String {
        val colsXml = colWidths.mapIndexed { idx, width ->
            """<col min="${idx + 1}" max="${idx + 1}" width="$width" customWidth="1"/>"""
        }.joinToString("")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<cols>$colsXml</cols>
<sheetData>${rows.joinToString("")}</sheetData>
</worksheet>"""
    }

    private fun buildWorkbookXml(sheetNames: List<String>): String {
        val sheetTags = sheetNames.mapIndexed { idx, name ->
            """<sheet name="${escapeXml(name.take(31))}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
        }.joinToString("")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets>$sheetTags</sheets>
</workbook>"""
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String {
        val relTags = (1..sheetCount).joinToString("") { idx ->
            """<Relationship Id="rId$idx" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$idx.xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
$relTags
<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
    }

    private fun buildContentTypesXml(sheetCount: Int): String {
        val overrides = (1..sheetCount).joinToString("") { idx ->
            """<Override PartName="/xl/worksheets/sheet$idx.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
$overrides
</Types>"""
    }

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun buildStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<numFmts count="2">
  <numFmt numFmtId="164" formatCode="#,##0"/>
  <numFmt numFmtId="165" formatCode="0.0%"/>
</numFmts>
<fonts count="3">
  <font><sz val="11"/><color rgb="FF120C09"/><name val="Calibri"/></font>
  <font><b/><sz val="11"/><color rgb="FFE5B54F"/><name val="Calibri"/></font>
  <font><b/><sz val="11"/><color rgb="FF120C09"/><name val="Calibri"/></font>
</fonts>
<fills count="7">
  <fill><patternFill patternType="none"/></fill>
  <fill><patternFill patternType="gray125"/></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FF231712"/></patternFill></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FFFFF3B0"/></patternFill></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FFF3EDE7"/></patternFill></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FFDCFCE7"/></patternFill></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FFFEE2E2"/></patternFill></fill>
</fills>
<borders count="1">
  <border><left/><right/><top/><bottom/><diagonal/></border>
</borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="10">
  <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
  <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  <xf numFmtId="0" fontId="0" fillId="3" borderId="0" xfId="0" applyFill="1"/>
  <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
  <xf numFmtId="164" fontId="2" fillId="4" borderId="0" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1"/>
  <xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
  <xf numFmtId="164" fontId="0" fillId="3" borderId="0" xfId="0" applyNumberFormat="1" applyFill="1"/>
  <xf numFmtId="0" fontId="0" fillId="3" borderId="0" xfId="0" applyFill="1"/>
  <xf numFmtId="0" fontId="2" fillId="5" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  <xf numFmtId="0" fontId="2" fillId="6" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
</cellXfs>
</styleSheet>"""

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun escapeXml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
