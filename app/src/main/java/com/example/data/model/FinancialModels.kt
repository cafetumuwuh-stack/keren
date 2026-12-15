package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MenuSegment(val label: String) {
    MINUMAN("Minuman"),
    BILLIARD("Billiard"),
    TAMBAHAN("Tambahan"),
    GOR("GOR");

    fun defaultBusinessUnit(): String = when (this) {
        MINUMAN, TAMBAHAN -> "BAR"
        BILLIARD -> "BILLIARD"
        GOR -> "GOR"
    }
}

@Keep
@IgnoreExtraProperties
data class MasterMenuItemEntity(
    @DocumentId val id: String = "",
    val name: String = "",
    val segment: String = MenuSegment.MINUMAN.name,
    val price: Long = 0L,
    val active: Boolean = true,
    val businessUnit: String = "",
    val posCategory: String = "",
    val manualHpp: Long = 0L,
    val everSold: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun segmentEnum(): MenuSegment =
        MenuSegment.entries.firstOrNull {
            it.name.equals(segment, ignoreCase = true) || it.label.equals(segment, ignoreCase = true)
        } ?: MenuSegment.MINUMAN

    fun resolvedBusinessUnit(): String {
        val raw = businessUnit.trim().uppercase()
        return when (raw) {
            "BAR", "MINUMAN" -> "BAR"
            "BILLIARD" -> "BILLIARD"
            "GOR" -> "GOR"
            else -> segmentEnum().defaultBusinessUnit()
        }
    }

    fun resolvedPosCategory(): String {
        val raw = posCategory.trim()
        return if (raw.isNotEmpty()) raw else segmentEnum().label
    }
}

@Keep
@IgnoreExtraProperties
data class DailyMenuSaleEntity(
    @DocumentId val id: String = "",
    val dateKey: String = "",   // yyyy-MM-dd
    val monthKey: String = "",  // yyyy-MM
    val menuName: String = "",
    val segment: String = MenuSegment.MINUMAN.name,
    val unitPrice: Long = 0L,
    val cashQty: Int = 0,
    val qrisQty: Int = 0,
    val cashierId: String = "",
    val cashierName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalQty: Int get() = cashQty + qrisQty
    val cashTotal: Long get() = cashQty.toLong() * unitPrice
    val qrisTotal: Long get() = qrisQty.toLong() * unitPrice
    val dailyTurnover: Long get() = cashTotal + qrisTotal
    val createdAtMillis: Long get() = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    fun segmentEnum(): MenuSegment =
        MenuSegment.entries.firstOrNull {
            it.name.equals(segment, ignoreCase = true) || it.label.equals(segment, ignoreCase = true)
        } ?: MenuSegment.MINUMAN
}

@Keep
@IgnoreExtraProperties
data class DailyCashLedgerEntity(
    @DocumentId val id: String = "", // same as dateKey yyyy-MM-dd
    val dateKey: String = "",
    val monthKey: String = "",
    val onlineAmount: Long = 0L,
    val minumanCash: Long = 0L,
    val minumanBank: Long = 0L,
    val billiardCash: Long = 0L,
    val billiardBank: Long = 0L,
    val gorCash: Long = 0L,
    val gorBank: Long = 0L,
    val debitTotal: Long = 0L,
    val expenseFee: Long = 0L,
    val expenseBahan: Long = 0L,
    val expenseLainnya: Long = 0L,
    val notes: String = "",
    val recordedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val barTotal: Long get() = onlineAmount + minumanCash + minumanBank
    val billiardTotal: Long get() = billiardCash + billiardBank
    val gorTotal: Long get() = gorCash + gorBank
    val totalPendapatanHarian: Long get() = barTotal + billiardTotal + gorTotal
    val totalPengeluaranHarian: Long get() = expenseFee + expenseBahan + expenseLainnya
    val neracaDagangHarian: Long get() = totalPendapatanHarian - totalPengeluaranHarian
}

@Keep
@IgnoreExtraProperties
data class MonthlyFinanceInputEntity(
    @DocumentId val id: String = "", // yyyy-MM
    val monthKey: String = "",
    val gajiInsentif: Long = 0L,
    val sewa: Long = 0L,
    val listrikAirInternet: Long = 0L,
    val pemasaranPromosi: Long = 0L,
    val perawatanPerlengkapan: Long = 0L,
    val biayaOperasionalLain: Long = 0L,
    val penyesuaianBilliardManual: Long = 0L,
    val penyusutanAset: Long = 0L,
    val pajakPersen: Double = 0.0,
    val perubahanModalKerja: Long = 0L,
    val capex: Long = 0L,
    val bagiHasilPersen: Double = 0.0,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalBiayaOperasional: Long
        get() = gajiInsentif + sewa + listrikAirInternet + pemasaranPromosi + perawatanPerlengkapan + biayaOperasionalLain

    val hasMonthlyCostsEntered: Boolean
        get() = totalBiayaOperasional > 0L || penyusutanAset > 0L || pajakPersen > 0.0
}

// --- Computed Financial Recap & Comparison Models ---

data class ChannelLineRow(
    val label: String,
    val amount: Long,
    val sharePercent: Double
)

data class DebitCreditRow(
    val accountName: String,
    val debit: Long,
    val credit: Long,
    val runningBalance: Long
)

data class SegmentPerformanceSummary(
    val segmentLabel: String,
    val cashAmount: Long,
    val bankQrisAmount: Long,
    val onlineAmount: Long,
    val manualAdjustmentAmount: Long,
    val totalAmount: Long,
    val contributionPercent: Double,
    val averagePerDay: Long,
    val recordedDays: Int,
    val totalUnitsOrSessions: Int,
    val topItemName: String,
    val topItemRevenue: Long
)

data class MenuPerformanceRow(
    val menuName: String,
    val segment: MenuSegment,
    val unitPrice: Long,
    val cashQty: Int,
    val qrisQty: Int,
    val totalQty: Int,
    val cashRevenue: Long,
    val qrisRevenue: Long,
    val totalRevenue: Long,
    val contributionPercent: Double
)

data class FcfWaterfallSummary(
    val neracaDagangBersih: Long,
    val biayaOperasional: Long,
    val ebitda: Long,
    val penyusutanAset: Long,
    val pajakAmount: Long,
    val pajakPersen: Double,
    val netProfit: Long,
    val perubahanModalKerja: Long,
    val arusKasOperasi: Long,
    val capex: Long,
    val freeCashFlow: Long,
    val bagiHasilPersen: Double,
    val bagiHasilMemo: Long,
    val sisaFcfSetelahBagiHasil: Long,
    val netMarginPercent: Double
)

data class HasilPembukuanRow(
    val label: String,
    val currentMonthValue: Double,
    val prevMonthValue: Double,
    val differenceValue: Double,
    val growthMomPercent: Double?,
    val isPercentage: Boolean = false
)

data class MonthlyBookRow(
    val monthKey: String,
    val monthLabel: String,
    val pendapatan: Long,
    val pengeluaran: Long,
    val neracaDagangBersih: Long,
    val biayaOperasional: Long,
    val netProfit: Long,
    val freeCashFlow: Long,
    val netMarginPercent: Double,
    val hasData: Boolean
)

data class DailyTrendPoint(
    val dayOfMonth: Int,
    val dateKey: String,
    val barRevenue: Long,
    val billiardRevenue: Long,
    val totalRevenue: Long,
    val totalExpense: Long,
    val neracaHarian: Long,
    val gorRevenue: Long = 0L
)

data class FinancialRecapSummary(
    val monthKey: String,
    val monthLabel: String,
    val totalPendapatan: Long,
    val totalPengeluaran: Long,
    val neracaDagangBersih: Long,
    val isSurplus: Boolean,
    val netProfit: Long,
    val freeCashFlow: Long,
    val netMarginPercent: Double,
    val revenueChannels: List<ChannelLineRow>,
    val expenseChannels: List<ChannelLineRow>,
    val debitCreditRows: List<DebitCreditRow>,
    val isBalancedWithNetProfit: Boolean,
    val minumanSummary: SegmentPerformanceSummary,
    val billiardSummary: SegmentPerformanceSummary,
    val menuRows: List<MenuPerformanceRow>,
    val menuTotalRevenue: Long,
    val ledgerMenuConsistent: Boolean,
    val menuVsLedgerDiff: Long,
    val monthlyCostsMissingWarning: Boolean,
    val fcfWaterfall: FcfWaterfallSummary,
    val hasilPembukuan: List<HasilPembukuanRow>,
    val monthlyBook2026: List<MonthlyBookRow>,
    val ytdPendapatan: Long,
    val ytdPengeluaran: Long,
    val ytdNeracaDagang: Long,
    val ytdNetProfit: Long,
    val ytdFreeCashFlow: Long,
    val ytdGrowthPendapatan: Double?,
    val ytdGrowthNeraca: Double?,
    val ytdGrowthNetProfit: Double?,
    val dailyTrend: List<DailyTrendPoint>,
    val gorSummary: SegmentPerformanceSummary = SegmentPerformanceSummary(
        segmentLabel = "GOR",
        cashAmount = 0L,
        bankQrisAmount = 0L,
        onlineAmount = 0L,
        manualAdjustmentAmount = 0L,
        totalAmount = 0L,
        contributionPercent = 0.0,
        averagePerDay = 0L,
        recordedDays = 0,
        totalUnitsOrSessions = 0,
        topItemName = "-",
        topItemRevenue = 0L
    ),
    val debitTotal: Long = 0L
)

data class ComparisonIndicatorRow(
    val label: String,
    val monthAValue: Long,
    val monthBValue: Long,
    val diffValue: Long,
    val growthPercent: Double?
)

data class ComparisonMenuRow(
    val menuName: String,
    val segment: MenuSegment,
    val qtyA: Int,
    val qtyB: Int,
    val qtyPerDayA: Double,
    val qtyPerDayB: Double,
    val revA: Long,
    val revB: Long
)

data class MonthComparisonSummary(
    val monthAKey: String,
    val monthBKey: String,
    val monthALabel: String,
    val monthBLabel: String,
    val samePeriodMode: Boolean,
    val cutoffDay: Int,
    val recordedDaysA: Int,
    val recordedDaysB: Int,
    val partialMonthWarning: String?,
    val indicators: List<ComparisonIndicatorRow>,
    val channelComparisons: List<ComparisonIndicatorRow>,
    val projectedFullMonthA: Long,
    val projectedFullMonthB: Long,
    val daysInMonthA: Int,
    val daysInMonthB: Int,
    val menuComparisons: List<ComparisonMenuRow>,
    val trendA: List<DailyTrendPoint>,
    val trendB: List<DailyTrendPoint>
)

data class FinancialExcelImportResult(
    val menuEntriesImported: Int,
    val dailyCashImported: Int,
    val monthlyInputsImported: Int,
    val monthsTouched: Set<String>
)
