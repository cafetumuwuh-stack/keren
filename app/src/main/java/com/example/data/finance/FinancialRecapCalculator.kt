package com.example.data.finance

import com.example.data.model.ChannelLineRow
import com.example.data.model.ComparisonIndicatorRow
import com.example.data.model.ComparisonMenuRow
import com.example.data.model.DailyCashLedgerEntity
import com.example.data.model.DailyMenuSaleEntity
import com.example.data.model.DailyTrendPoint
import com.example.data.model.DebitCreditRow
import com.example.data.model.FcfWaterfallSummary
import com.example.data.model.FinancialRecapSummary
import com.example.data.model.HasilPembukuanRow
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuPerformanceRow
import com.example.data.model.MenuSegment
import com.example.data.model.MonthComparisonSummary
import com.example.data.model.MonthlyBookRow
import com.example.data.model.MonthlyFinanceInputEntity
import com.example.data.model.SegmentPerformanceSummary
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object FinancialRecapCalculator {

    private val indonesianMonths = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    val defaultTumuwuhMasterMenu: List<MasterMenuItemEntity> = listOf(
        // Minuman (Bar) - 22 menu sesuai spesifikasi Excel
        MasterMenuItemEntity("menu_add_shot", "Add Shot", MenuSegment.MINUMAN.name, 6_000L),
        MasterMenuItemEntity("menu_americano", "Americano", MenuSegment.MINUMAN.name, 18_000L),
        MasterMenuItemEntity("menu_butterbeer", "ButterBeer", MenuSegment.MINUMAN.name, 26_000L),
        MasterMenuItemEntity("menu_butterscoth", "Butterscoth", MenuSegment.MINUMAN.name, 25_000L),
        MasterMenuItemEntity("menu_creamy_matcha", "Creamy Matcha", MenuSegment.MINUMAN.name, 26_000L),
        MasterMenuItemEntity("menu_espresso", "Espresso", MenuSegment.MINUMAN.name, 15_000L),
        MasterMenuItemEntity("menu_filter", "Filter", MenuSegment.MINUMAN.name, 24_000L),
        MasterMenuItemEntity("menu_fruits_coffee", "Fruits Coffee", MenuSegment.MINUMAN.name, 25_000L),
        MasterMenuItemEntity("menu_kopi_gula_aren", "Kopi Gula Aren", MenuSegment.MINUMAN.name, 22_000L),
        MasterMenuItemEntity("menu_kosu", "Kosu", MenuSegment.MINUMAN.name, 20_000L),
        MasterMenuItemEntity("menu_latte", "Latte", MenuSegment.MINUMAN.name, 23_000L),
        MasterMenuItemEntity("menu_long_black", "Long Black", MenuSegment.MINUMAN.name, 19_000L),
        MasterMenuItemEntity("menu_manoaberries", "ManoaBerries", MenuSegment.MINUMAN.name, 26_000L),
        MasterMenuItemEntity("menu_matcha_berry", "Matcha Berry", MenuSegment.MINUMAN.name, 27_000L),
        MasterMenuItemEntity("menu_matcha_buttersalt", "Matcha Buttersalt", MenuSegment.MINUMAN.name, 27_000L),
        MasterMenuItemEntity("menu_matcha_latte", "Matcha Latte", MenuSegment.MINUMAN.name, 24_000L),
        MasterMenuItemEntity("menu_milky_matcha", "Milky Matcha", MenuSegment.MINUMAN.name, 25_000L),
        MasterMenuItemEntity("menu_ngopak", "Ngopak", MenuSegment.MINUMAN.name, 21_000L),
        MasterMenuItemEntity("menu_ngopang", "Ngopang", MenuSegment.MINUMAN.name, 21_000L),
        MasterMenuItemEntity("menu_penny_lane", "Penny Lane", MenuSegment.MINUMAN.name, 26_000L),
        MasterMenuItemEntity("menu_super_shy", "Super Shy", MenuSegment.MINUMAN.name, 25_000L),
        MasterMenuItemEntity("menu_tumuwuh_signature", "Tumuwuh Signature", MenuSegment.MINUMAN.name, 28_000L),
        // Paket Billiard - 5 paket persis spesifikasi
        MasterMenuItemEntity("menu_bil_malam", "Billiard Malam", MenuSegment.BILLIARD.name, 32_000L),
        MasterMenuItemEntity("menu_bil_malam_1set", "Billiard Malam 1 Set Jam", MenuSegment.BILLIARD.name, 45_000L),
        MasterMenuItemEntity("menu_bil_malam_setjam", "Billiard Malam Setjam", MenuSegment.BILLIARD.name, 16_000L),
        MasterMenuItemEntity("menu_bil_siang", "Billiard Siang", MenuSegment.BILLIARD.name, 25_000L),
        MasterMenuItemEntity("menu_bil_siang_setjam", "Billiard Siang Setjam", MenuSegment.BILLIARD.name, 12_500L)
    )

    fun formatMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0) ?: "2026"
        val monthIdx = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12) - 1
        return "${indonesianMonths[monthIdx]} $year"
    }

    fun previousMonthKey(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = parts.getOrNull(1)?.toIntOrNull() ?: 1
        return if (month == 1) {
            String.format(Locale.US, "%04d-%02d", year - 1, 12)
        } else {
            String.format(Locale.US, "%04d-%02d", year, month - 1)
        }
    }

    fun daysInMonth(monthKey: String): Int {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12)
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month - 1)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun computeGrowth(current: Double, previous: Double): Double? {
        if (abs(previous) < 0.0001) return null
        return ((current - previous) / abs(previous)) * 100.0
    }

    fun computeMonthSummary(
        monthKey: String,
        dailyLedgers: List<DailyCashLedgerEntity>,
        menuSales: List<DailyMenuSaleEntity>,
        monthlyInputs: List<MonthlyFinanceInputEntity>,
        masterMenu: List<MasterMenuItemEntity>,
        maxDayOfMonth: Int? = null
    ): FinancialRecapSummary {
        val monthLedgers = dailyLedgers
            .filter { it.monthKey == monthKey }
            .filter { row ->
                if (maxDayOfMonth == null) true
                else (extractDay(row.dateKey) ?: 31) <= maxDayOfMonth
            }
            .sortedBy { it.dateKey }

        val monthSales = menuSales
            .filter { it.monthKey == monthKey }
            .filter { row ->
                if (maxDayOfMonth == null) true
                else (extractDay(row.dateKey) ?: 31) <= maxDayOfMonth
            }

        val input = monthlyInputs.firstOrNull { it.monthKey == monthKey }
            ?: MonthlyFinanceInputEntity(id = monthKey, monthKey = monthKey)

        val onlineTotal = monthLedgers.sumOf { it.onlineAmount }
        val minCashTotal = monthLedgers.sumOf { it.minumanCash }
        val minBankTotal = monthLedgers.sumOf { it.minumanBank }
        val bilCashTotal = monthLedgers.sumOf { it.billiardCash }
        val bilBankTotal = monthLedgers.sumOf { it.billiardBank }
        val gorCashTotal = monthLedgers.sumOf { it.gorCash }
        val gorBankTotal = monthLedgers.sumOf { it.gorBank }
        val debitTotal = monthLedgers.sumOf { it.debitTotal }
        val bilManualAdj = input.penyesuaianBilliardManual

        val totalBar = onlineTotal + minCashTotal + minBankTotal
        val totalBilliard = bilCashTotal + bilBankTotal + bilManualAdj
        val totalGor = gorCashTotal + gorBankTotal
        val totalPendapatan = totalBar + totalBilliard + totalGor

        val feeTotal = monthLedgers.sumOf { it.expenseFee }
        val bahanTotal = monthLedgers.sumOf { it.expenseBahan }
        val lainTotal = monthLedgers.sumOf { it.expenseLainnya }
        val totalPengeluaran = feeTotal + bahanTotal + lainTotal

        val neracaDagangBersih = totalPendapatan - totalPengeluaran
        val biayaOperasional = input.totalBiayaOperasional
        val ebitda = neracaDagangBersih - biayaOperasional
        val penyusutan = input.penyusutanAset
        val pajakAmount = ((totalPendapatan.toDouble() * input.pajakPersen) / 100.0).roundToLong()
        val netProfit = ebitda - penyusutan - pajakAmount
        val arusKasOperasi = netProfit + penyusutan - input.perubahanModalKerja
        val freeCashFlow = arusKasOperasi - input.capex
        val bagiHasilMemo = ((netProfit.toDouble() * input.bagiHasilPersen) / 100.0).roundToLong()
        val sisaFcfSetelahBagiHasil = freeCashFlow - bagiHasilMemo
        val netMarginPercent = if (totalPendapatan > 0L) {
            (netProfit.toDouble() / totalPendapatan.toDouble()) * 100.0
        } else 0.0

        fun shareOf(part: Long, total: Long): Double =
            if (total > 0L) (part.toDouble() / total.toDouble()) * 100.0 else 0.0

        val revenueChannels = buildList {
            add(ChannelLineRow("Bar Cash", minCashTotal, shareOf(minCashTotal, totalPendapatan)))
            add(ChannelLineRow("Bar Bank/QRIS", minBankTotal, shareOf(minBankTotal, totalPendapatan)))
            add(ChannelLineRow("Bar Online", onlineTotal, shareOf(onlineTotal, totalPendapatan)))
            add(ChannelLineRow("Billiard Cash", bilCashTotal, shareOf(bilCashTotal, totalPendapatan)))
            add(ChannelLineRow("Billiard Bank/QRIS", bilBankTotal, shareOf(bilBankTotal, totalPendapatan)))
            if (totalGor > 0L) {
                add(ChannelLineRow("GOR Cash", gorCashTotal, shareOf(gorCashTotal, totalPendapatan)))
                add(ChannelLineRow("GOR Bank/QRIS", gorBankTotal, shareOf(gorBankTotal, totalPendapatan)))
            }
            add(ChannelLineRow("Penyesuaian Billiard Manual", bilManualAdj, shareOf(bilManualAdj, totalPendapatan)))
        }

        val expenseChannels = listOf(
            ChannelLineRow("Fee & Komisi", feeTotal, shareOf(feeTotal, totalPengeluaran)),
            ChannelLineRow("Bahan Baku", bahanTotal, shareOf(bahanTotal, totalPengeluaran)),
            ChannelLineRow("Lain-lain", lainTotal, shareOf(lainTotal, totalPengeluaran))
        )

        // Pembukuan Debit / Kredit (akun wajib dengan saldo berjalan = Net Profit)
        val rawAccounts = buildList {
            add(Triple("Kas Bar", 0L, minCashTotal))
            add(Triple("Bank/QRIS Bar", 0L, minBankTotal))
            add(Triple("Penjualan Online", 0L, onlineTotal))
            add(Triple("Kas Billiard", 0L, bilCashTotal))
            add(Triple("Bank/QRIS Billiard", 0L, bilBankTotal))
            if (gorCashTotal > 0L) add(Triple("Kas GOR", 0L, gorCashTotal))
            if (gorBankTotal > 0L) add(Triple("Bank/QRIS GOR", 0L, gorBankTotal))
            add(Triple("Penyesuaian Billiard Manual", if (bilManualAdj < 0L) abs(bilManualAdj) else 0L, if (bilManualAdj >= 0L) bilManualAdj else 0L))
            add(Triple("Beban Fee", feeTotal, 0L))
            add(Triple("Beban Bahan Baku", bahanTotal, 0L))
            add(Triple("Beban Lain-lain", lainTotal, 0L))
            add(Triple("Beban Operasional", biayaOperasional, 0L))
            add(Triple("Beban Penyusutan", penyusutan, 0L))
            add(Triple("Beban Pajak", pajakAmount, 0L))
        }
        var running = 0L
        val debitCreditRows = rawAccounts.map { (name, dr, cr) ->
            running += (cr - dr)
            DebitCreditRow(accountName = name, debit = dr, credit = cr, runningBalance = running)
        }

        // Menu Breakdown sorted by highest revenue
        val masterByName = masterMenu.associateBy { it.name.lowercase() }
        val groupedSales = monthSales.groupBy { it.menuName }
        val allMenuNames = (masterMenu.map { it.name } + groupedSales.keys).distinct()
        val rawMenuRows = allMenuNames.mapNotNull { menuName ->
            val lines = groupedSales[menuName].orEmpty()
            val master = masterByName[menuName.lowercase()]
            if (lines.isEmpty() && master == null) return@mapNotNull null

            val seg = lines.firstOrNull()?.segmentEnum() ?: master?.segmentEnum() ?: MenuSegment.MINUMAN
            val unitPrice = lines.lastOrNull()?.unitPrice ?: master?.price ?: 0L
            val cashQty = lines.sumOf { it.cashQty }
            val qrisQty = lines.sumOf { it.qrisQty }
            val cashRev = lines.sumOf { it.cashTotal }
            val qrisRev = lines.sumOf { it.qrisTotal }
            val totalRev = cashRev + qrisRev

            MenuPerformanceRow(
                menuName = menuName,
                segment = seg,
                unitPrice = unitPrice,
                cashQty = cashQty,
                qrisQty = qrisQty,
                totalQty = cashQty + qrisQty,
                cashRevenue = cashRev,
                qrisRevenue = qrisRev,
                totalRevenue = totalRev,
                contributionPercent = 0.0
            )
        }
        val menuTotalRevenue = rawMenuRows.sumOf { it.totalRevenue }
        val menuRows = rawMenuRows
            .map {
                it.copy(
                    contributionPercent = if (menuTotalRevenue > 0L) {
                        (it.totalRevenue.toDouble() / menuTotalRevenue.toDouble()) * 100.0
                    } else 0.0
                )
            }
            .sortedWith(compareByDescending<MenuPerformanceRow> { it.totalRevenue }.thenBy { it.menuName })

        // Rekap Minuman vs Billiard vs GOR
        val recordedDays = monthLedgers.count { it.totalPendapatanHarian > 0L || it.totalPengeluaranHarian > 0L }
            .coerceAtLeast(monthSales.map { it.dateKey }.distinct().size)
        val divDays = recordedDays.coerceAtLeast(1)

        val barMenus = menuRows.filter { it.segment == MenuSegment.MINUMAN || it.segment == MenuSegment.TAMBAHAN }
        val topBarMenu = barMenus.maxByOrNull { it.totalRevenue }
        val totalCupsSold = barMenus.sumOf { it.totalQty }

        val billiardMenus = menuRows.filter { it.segment == MenuSegment.BILLIARD }
        val topBilMenu = billiardMenus.maxByOrNull { it.totalRevenue }
        val totalBilliardSessions = billiardMenus.sumOf { it.totalQty }

        val gorMenus = menuRows.filter { it.segment == MenuSegment.GOR }
        val topGorMenu = gorMenus.maxByOrNull { it.totalRevenue }
        val totalGorSessions = gorMenus.sumOf { it.totalQty }

        val minumanSummary = SegmentPerformanceSummary(
            segmentLabel = "Minuman (Bar)",
            cashAmount = minCashTotal,
            bankQrisAmount = minBankTotal,
            onlineAmount = onlineTotal,
            manualAdjustmentAmount = 0L,
            totalAmount = totalBar,
            contributionPercent = shareOf(totalBar, totalPendapatan),
            averagePerDay = totalBar / divDays,
            recordedDays = recordedDays,
            totalUnitsOrSessions = totalCupsSold,
            topItemName = if ((topBarMenu?.totalRevenue ?: 0L) > 0L) topBarMenu!!.menuName else "-",
            topItemRevenue = topBarMenu?.totalRevenue ?: 0L
        )

        val billiardSummary = SegmentPerformanceSummary(
            segmentLabel = "Billiard",
            cashAmount = bilCashTotal,
            bankQrisAmount = bilBankTotal,
            onlineAmount = 0L,
            manualAdjustmentAmount = bilManualAdj,
            totalAmount = totalBilliard,
            contributionPercent = shareOf(totalBilliard, totalPendapatan),
            averagePerDay = totalBilliard / divDays,
            recordedDays = recordedDays,
            totalUnitsOrSessions = totalBilliardSessions,
            topItemName = if ((topBilMenu?.totalRevenue ?: 0L) > 0L) topBilMenu!!.menuName else "-",
            topItemRevenue = topBilMenu?.totalRevenue ?: 0L
        )

        val gorSummary = SegmentPerformanceSummary(
            segmentLabel = "GOR",
            cashAmount = gorCashTotal,
            bankQrisAmount = gorBankTotal,
            onlineAmount = 0L,
            manualAdjustmentAmount = 0L,
            totalAmount = totalGor,
            contributionPercent = shareOf(totalGor, totalPendapatan),
            averagePerDay = totalGor / divDays,
            recordedDays = recordedDays,
            totalUnitsOrSessions = totalGorSessions,
            topItemName = if ((topGorMenu?.totalRevenue ?: 0L) > 0L) topGorMenu!!.menuName else "-",
            topItemRevenue = topGorMenu?.totalRevenue ?: 0L
        )

        // Reconciliation validation: Menu Cash+QRIS totals should match Ledger Cash+Bank (Online & Manual Adj excluded from menu POS input)
        val ledgerMenuCashBankTotal = minCashTotal + minBankTotal + bilCashTotal + bilBankTotal + gorCashTotal + gorBankTotal
        val menuVsLedgerDiff = menuTotalRevenue - ledgerMenuCashBankTotal
        val ledgerMenuConsistent = abs(menuVsLedgerDiff) == 0L

        val fcfWaterfall = FcfWaterfallSummary(
            neracaDagangBersih = neracaDagangBersih,
            biayaOperasional = biayaOperasional,
            ebitda = ebitda,
            penyusutanAset = penyusutan,
            pajakAmount = pajakAmount,
            pajakPersen = input.pajakPersen,
            netProfit = netProfit,
            perubahanModalKerja = input.perubahanModalKerja,
            arusKasOperasi = arusKasOperasi,
            capex = input.capex,
            freeCashFlow = freeCashFlow,
            bagiHasilPersen = input.bagiHasilPersen,
            bagiHasilMemo = bagiHasilMemo,
            sisaFcfSetelahBagiHasil = sisaFcfSetelahBagiHasil,
            netMarginPercent = netMarginPercent
        )

        // Pembukuan Bulanan 2026 (Jan..Des 2026)
        val yearPrefix = monthKey.substringBefore("-").ifBlank { "2026" }
        val monthlyBook2026 = (1..12).map { m ->
            val mKey = String.format(Locale.US, "%s-%02d", yearPrefix, m)
            computeSingleMonthBookRow(mKey, dailyLedgers, monthlyInputs)
        }
        val prevKey = previousMonthKey(monthKey)
        val prevBook = computeSingleMonthBookRow(prevKey, dailyLedgers, monthlyInputs)

        val hasilPembukuan = listOf(
            buildHasilRow("Total Pendapatan", totalPendapatan.toDouble(), prevBook.pendapatan.toDouble(), false),
            buildHasilRow("Total Pengeluaran", totalPengeluaran.toDouble(), prevBook.pengeluaran.toDouble(), false),
            buildHasilRow("Neraca Dagang Bersih", neracaDagangBersih.toDouble(), prevBook.neracaDagangBersih.toDouble(), false),
            buildHasilRow("Net Profit", netProfit.toDouble(), prevBook.netProfit.toDouble(), false),
            buildHasilRow("Free Cash Flow", freeCashFlow.toDouble(), prevBook.freeCashFlow.toDouble(), false),
            buildHasilRow("Net Margin (%)", netMarginPercent, prevBook.netMarginPercent, true)
        )

        val ytdPendapatan = monthlyBook2026.sumOf { it.pendapatan }
        val ytdPengeluaran = monthlyBook2026.sumOf { it.pengeluaran }
        val ytdNeraca = monthlyBook2026.sumOf { it.neracaDagangBersih }
        val ytdNetProfit = monthlyBook2026.sumOf { it.netProfit }
        val ytdFcf = monthlyBook2026.sumOf { it.freeCashFlow }

        val activeMonths = monthlyBook2026.filter { it.hasData }
        val ytdGrowthRev = if (activeMonths.size >= 2) {
            val prev = activeMonths[activeMonths.size - 2]
            val curr = activeMonths.last()
            computeGrowth(curr.pendapatan.toDouble(), prev.pendapatan.toDouble())
        } else null
        val ytdGrowthNeraca = if (activeMonths.size >= 2) {
            val prev = activeMonths[activeMonths.size - 2]
            val curr = activeMonths.last()
            computeGrowth(curr.neracaDagangBersih.toDouble(), prev.neracaDagangBersih.toDouble())
        } else null
        val ytdGrowthNet = if (activeMonths.size >= 2) {
            val prev = activeMonths[activeMonths.size - 2]
            val curr = activeMonths.last()
            computeGrowth(curr.netProfit.toDouble(), prev.netProfit.toDouble())
        } else null

        val dailyTrend = monthLedgers.mapNotNull { row ->
            val day = extractDay(row.dateKey) ?: return@mapNotNull null
            DailyTrendPoint(
                dayOfMonth = day,
                dateKey = row.dateKey,
                barRevenue = row.barTotal,
                billiardRevenue = row.billiardTotal,
                totalRevenue = row.totalPendapatanHarian,
                totalExpense = row.totalPengeluaranHarian,
                neracaHarian = row.neracaDagangHarian,
                gorRevenue = row.gorTotal
            )
        }

        return FinancialRecapSummary(
            monthKey = monthKey,
            monthLabel = formatMonthLabel(monthKey),
            totalPendapatan = totalPendapatan,
            totalPengeluaran = totalPengeluaran,
            neracaDagangBersih = neracaDagangBersih,
            isSurplus = neracaDagangBersih >= 0L,
            netProfit = netProfit,
            freeCashFlow = freeCashFlow,
            netMarginPercent = netMarginPercent,
            revenueChannels = revenueChannels,
            expenseChannels = expenseChannels,
            debitCreditRows = debitCreditRows,
            isBalancedWithNetProfit = running == netProfit,
            minumanSummary = minumanSummary,
            billiardSummary = billiardSummary,
            menuRows = menuRows,
            menuTotalRevenue = menuTotalRevenue,
            ledgerMenuConsistent = ledgerMenuConsistent,
            menuVsLedgerDiff = menuVsLedgerDiff,
            monthlyCostsMissingWarning = totalPendapatan > 0L && !input.hasMonthlyCostsEntered,
            fcfWaterfall = fcfWaterfall,
            hasilPembukuan = hasilPembukuan,
            monthlyBook2026 = monthlyBook2026,
            ytdPendapatan = ytdPendapatan,
            ytdPengeluaran = ytdPengeluaran,
            ytdNeracaDagang = ytdNeraca,
            ytdNetProfit = ytdNetProfit,
            ytdFreeCashFlow = ytdFcf,
            ytdGrowthPendapatan = ytdGrowthRev,
            ytdGrowthNeraca = ytdGrowthNeraca,
            ytdGrowthNetProfit = ytdGrowthNet,
            dailyTrend = dailyTrend,
            gorSummary = gorSummary,
            debitTotal = debitTotal
        )
    }

    fun compareMonths(
        monthAKey: String,
        monthBKey: String,
        samePeriodMode: Boolean,
        cutoffDayInput: Int,
        dailyLedgers: List<DailyCashLedgerEntity>,
        menuSales: List<DailyMenuSaleEntity>,
        monthlyInputs: List<MonthlyFinanceInputEntity>,
        masterMenu: List<MasterMenuItemEntity>
    ): MonthComparisonSummary {
        val daysInA = daysInMonth(monthAKey)
        val daysInB = daysInMonth(monthBKey)
        val maxRecordedB = dailyLedgers.filter { it.monthKey == monthBKey }
            .mapNotNull { extractDay(it.dateKey) }.maxOrNull() ?: daysInB
        val cutoffDay = cutoffDayInput.coerceIn(1, minOf(daysInA, daysInB).coerceAtLeast(1))
        val limitDay = if (samePeriodMode) cutoffDay else null

        val sumA = computeMonthSummary(monthAKey, dailyLedgers, menuSales, monthlyInputs, masterMenu, maxDayOfMonth = limitDay)
        val sumB = computeMonthSummary(monthBKey, dailyLedgers, menuSales, monthlyInputs, masterMenu, maxDayOfMonth = limitDay)

        val recDaysA = sumA.dailyTrend.size
        val recDaysB = sumB.dailyTrend.size
        val divA = recDaysA.coerceAtLeast(1)
        val divB = recDaysB.coerceAtLeast(1)

        val avgDayA = sumA.totalPendapatan / divA
        val avgDayB = sumB.totalPendapatan / divB

        val fullMaxDayA = dailyLedgers.filter { it.monthKey == monthAKey }.mapNotNull { extractDay(it.dateKey) }.maxOrNull() ?: 0
        val partialWarning = if (!samePeriodMode && ((recDaysA in 1 until daysInA - 2) || (recDaysB in 1 until daysInB - 2) || (maxRecordedB < daysInB && fullMaxDayA > maxRecordedB))) {
            "Perhatian: ${formatMonthLabel(monthBKey)} baru mencatat data s.d. tanggal $maxRecordedB/$daysInB. Aktifkan mode \"Periode sama\" agar perbandingan lebih adil."
        } else null

        fun ind(label: String, a: Long, b: Long) = ComparisonIndicatorRow(
            label = label,
            monthAValue = a,
            monthBValue = b,
            diffValue = b - a,
            growthPercent = computeGrowth(b.toDouble(), a.toDouble())
        )

        val indicators = listOf(
            ind("Minuman / Bar (incl. Online)", sumA.minumanSummary.totalAmount, sumB.minumanSummary.totalAmount),
            ind("Billiard (incl. Penyesuaian)", sumA.billiardSummary.totalAmount, sumB.billiardSummary.totalAmount),
            ind("Total Pendapatan", sumA.totalPendapatan, sumB.totalPendapatan),
            ind("Total Pengeluaran", sumA.totalPengeluaran, sumB.totalPengeluaran),
            ind("Neraca Dagang Bersih", sumA.neracaDagangBersih, sumB.neracaDagangBersih),
            ind("Rata-rata Pendapatan / Hari", avgDayA, avgDayB)
        )

        val channelsA = sumA.revenueChannels.associateBy { it.label }
        val channelsB = sumB.revenueChannels.associateBy { it.label }
        val channelComparisons = sumA.revenueChannels.map { ch ->
            val aVal = channelsA[ch.label]?.amount ?: 0L
            val bVal = channelsB[ch.label]?.amount ?: 0L
            ind(ch.label, aVal, bVal)
        }

        val menuMapA = sumA.menuRows.associateBy { it.menuName }
        val menuMapB = sumB.menuRows.associateBy { it.menuName }
        val allNames = (sumA.menuRows.map { it.menuName } + sumB.menuRows.map { it.menuName }).distinct()
        val menuComparisons = allNames.mapNotNull { name ->
            val a = menuMapA[name]
            val b = menuMapB[name]
            val seg = a?.segment ?: b?.segment ?: MenuSegment.MINUMAN
            val qtyA = a?.totalQty ?: 0
            val qtyB = b?.totalQty ?: 0
            val revA = a?.totalRevenue ?: 0L
            val revB = b?.totalRevenue ?: 0L
            if (qtyA == 0 && qtyB == 0) return@mapNotNull null
            ComparisonMenuRow(
                menuName = name,
                segment = seg,
                qtyA = qtyA,
                qtyB = qtyB,
                qtyPerDayA = (qtyA.toDouble() / divA * 10.0).roundToInt() / 10.0,
                qtyPerDayB = (qtyB.toDouble() / divB * 10.0).roundToInt() / 10.0,
                revA = revA,
                revB = revB
            )
        }.sortedByDescending { maxOf(it.revA, it.revB) }

        return MonthComparisonSummary(
            monthAKey = monthAKey,
            monthBKey = monthBKey,
            monthALabel = formatMonthLabel(monthAKey),
            monthBLabel = formatMonthLabel(monthBKey),
            samePeriodMode = samePeriodMode,
            cutoffDay = cutoffDay,
            recordedDaysA = recDaysA,
            recordedDaysB = recDaysB,
            partialMonthWarning = partialWarning,
            indicators = indicators,
            channelComparisons = channelComparisons,
            projectedFullMonthA = avgDayA * daysInA,
            projectedFullMonthB = avgDayB * daysInB,
            daysInMonthA = daysInA,
            daysInMonthB = daysInB,
            menuComparisons = menuComparisons,
            trendA = sumA.dailyTrend,
            trendB = sumB.dailyTrend
        )
    }

    private fun computeSingleMonthBookRow(
        monthKey: String,
        dailyLedgers: List<DailyCashLedgerEntity>,
        monthlyInputs: List<MonthlyFinanceInputEntity>
    ): MonthlyBookRow {
        val monthLedgers = dailyLedgers.filter { it.monthKey == monthKey }
        val input = monthlyInputs.firstOrNull { it.monthKey == monthKey }
        val totalRev = monthLedgers.sumOf { it.totalPendapatanHarian } + (input?.penyesuaianBilliardManual ?: 0L)
        val totalExp = monthLedgers.sumOf { it.totalPengeluaranHarian }
        val neraca = totalRev - totalExp
        val opex = input?.totalBiayaOperasional ?: 0L
        val dep = input?.penyusutanAset ?: 0L
        val tax = (((totalRev.toDouble() * (input?.pajakPersen ?: 0.0)) / 100.0)).roundToLong()
        val netProfit = neraca - opex - dep - tax
        val ocf = netProfit + dep - (input?.perubahanModalKerja ?: 0L)
        val fcf = ocf - (input?.capex ?: 0L)
        val margin = if (totalRev > 0L) (netProfit.toDouble() / totalRev.toDouble()) * 100.0 else 0.0
        val hasData = monthLedgers.isNotEmpty() || (input?.hasMonthlyCostsEntered == true)

        return MonthlyBookRow(
            monthKey = monthKey,
            monthLabel = formatMonthLabel(monthKey),
            pendapatan = totalRev,
            pengeluaran = totalExp,
            neracaDagangBersih = neraca,
            biayaOperasional = opex,
            netProfit = netProfit,
            freeCashFlow = fcf,
            netMarginPercent = margin,
            hasData = hasData
        )
    }

    private fun buildHasilRow(
        label: String,
        currentVal: Double,
        prevVal: Double,
        isPercentage: Boolean
    ): HasilPembukuanRow = HasilPembukuanRow(
        label = label,
        currentMonthValue = currentVal,
        prevMonthValue = prevVal,
        differenceValue = currentVal - prevVal,
        growthMomPercent = if (isPercentage) null else computeGrowth(currentVal, prevVal),
        isPercentage = isPercentage
    )

    private fun extractDay(dateKey: String): Int? =
        dateKey.split("-").getOrNull(2)?.toIntOrNull()
}
