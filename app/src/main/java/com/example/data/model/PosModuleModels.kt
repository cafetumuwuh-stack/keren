package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class BusinessUnit(val label: String) {
    BAR("Bar"),
    BILLIARD("Billiard"),
    GOR("GOR");

    companion object {
        fun fromRaw(raw: String?): BusinessUnit = when (raw?.trim()?.uppercase()) {
            "BAR", "MINUMAN", "TAMBAHAN" -> BAR
            "BILLIARD" -> BILLIARD
            "GOR" -> GOR
            else -> BAR
        }
    }
}

enum class PosCategory(val label: String, val unit: BusinessUnit) {
    MINUMAN("Minuman", BusinessUnit.BAR),
    BILLIARD("Billiard", BusinessUnit.BILLIARD),
    TAMBAHAN("Tambahan", BusinessUnit.BAR),
    GOR("GOR", BusinessUnit.GOR);

    companion object {
        fun fromRaw(raw: String?): PosCategory = when (raw?.trim()?.uppercase()) {
            "MINUMAN", "BAR" -> MINUMAN
            "BILLIARD" -> BILLIARD
            "TAMBAHAN" -> TAMBAHAN
            "GOR" -> GOR
            else -> MINUMAN
        }
    }
}

enum class PosPaymentMethod(val label: String) {
    CASH("Cash"),
    QRIS("QRIS"),
    DEBIT("Debit"),
    ONLINE("Online"),
    SPLIT("Split"),
    BON("Bayar Nanti");

    companion object {
        fun fromRaw(raw: String?): PosPaymentMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: CASH
    }
}

enum class OnlinePlatform(val label: String, val defaultCommissionPct: Double) {
    GOFOOD("GoFood", 20.0),
    GRABFOOD("GrabFood", 20.0),
    SHOPEEFOOD("ShopeeFood", 20.0);

    companion object {
        fun fromRaw(raw: String?): OnlinePlatform =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: GOFOOD
    }
}

enum class PosOrderStatus(val label: String) {
    LUNAS("LUNAS"),
    BON("BELUM LUNAS"),
    VOID("VOID");

    companion object {
        fun fromRaw(raw: String?): PosOrderStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: LUNAS
    }
}

enum class CashMovementType(val label: String) {
    MASUK("Kas Masuk"),
    KELUAR("Kas Keluar");

    companion object {
        fun fromRaw(raw: String?): CashMovementType =
            if (raw.equals("MASUK", ignoreCase = true) || raw.equals("Kas Masuk", ignoreCase = true)) MASUK else KELUAR
    }
}

enum class StockMutationType(val label: String) {
    JUAL("Penjualan POS"),
    MASUK("Stok Masuk"),
    OPNAME("Stok Opname"),
    VOID("Void Transaksi");

    companion object {
        fun fromRaw(raw: String?): StockMutationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPNAME
    }
}

@Keep
@IgnoreExtraProperties
data class IngredientEntity(
    @DocumentId val id: String = "",
    val name: String = "",
    val unit: String = "ml", // ml, g, pcs
    val packSizeQty: Double = 1000.0,
    val packPrice: Long = 0L,
    val costPerUnit: Double = 0.0, // Harga rata-rata per 1 ml / 1 g / 1 pcs
    val stockQty: Double = 0.0,
    val minStockQty: Double = 500.0,
    val cupDose: Double = 0.0,
    val targetStockQty: Double = 0.0,
    val category: String = "Bahan Bar",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isLowStock: Boolean get() = active && stockQty <= minStockQty
    val isOutOfStock: Boolean get() = active && stockQty <= 0.0001
    val estimatedCups: Int?
        get() = if (cupDose > 0.0) (stockQty / cupDose).toInt().coerceAtLeast(0) else null
    val equityValue: Long get() = (stockQty.coerceAtLeast(0.0) * costPerUnit).roundToLong()

    fun resolvedTargetStockQty(): Double =
        if (targetStockQty > 0.0) targetStockQty else maxOf(minStockQty * 2.0, packSizeQty)

    fun resolvedEstimatedPackPrice(): Long =
        if (packPrice > 0L) packPrice else (packSizeQty.coerceAtLeast(1.0) * costPerUnit).roundToLong()

    fun formattedPackLabel(): String {
        val safeUnit = unit.lowercase()
        return when {
            safeUnit == "ml" && packSizeQty >= 1000.0 && (packSizeQty % 1000.0) == 0.0 -> {
                val liters = (packSizeQty / 1000.0).toInt()
                if (liters == 12) "karton (12 × 1 L)" else "kemasan ($liters × 1 L)"
            }
            safeUnit == "g" && packSizeQty >= 1000.0 && (packSizeQty % 1000.0) == 0.0 -> {
                val kgs = (packSizeQty / 1000.0).toInt()
                "kemasan ($kgs kg)"
            }
            else -> "kemasan (${packSizeQty.roundToInt()} $unit)"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class MenuRecipeLineEntity(
    @DocumentId val id: String = "", // "${menuId}__${ingredientId}"
    val menuId: String = "",
    val menuName: String = "",
    val ingredientId: String = "",
    val ingredientName: String = "",
    val ingredientUnit: String = "ml",
    val dosage: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShiftSessionEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userRole: String = UserRole.KARYAWAN.name,
    val shiftNumber: Int = 1,
    val openedAtMillis: Long = System.currentTimeMillis(),
    val closedAtMillis: Long? = null,
    val openingCash: Long = 0L,
    val closingPhysicalCash: Long? = null,
    val expectedCash: Long = 0L,
    val cashVariance: Long = 0L,
    val cashSalesTotal: Long = 0L,
    val qrisSalesTotal: Long = 0L,
    val debitSalesTotal: Long = 0L,
    val onlineSalesTotal: Long = 0L,
    val bonCreatedTotal: Long = 0L,
    val bonCashCollectedTotal: Long = 0L,
    val bonNonCashCollectedTotal: Long = 0L,
    val cashInTotal: Long = 0L,
    val cashOutTotal: Long = 0L,
    val transactionCount: Int = 0,
    val notes: String = "",
    val status: String = "OPEN", // OPEN, CLOSED
    val deviceTag: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isOpen: Boolean get() = status.equals("OPEN", ignoreCase = true)
    val kasSeharusnya: Long
        get() = openingCash + cashSalesTotal + bonCashCollectedTotal + cashInTotal - cashOutTotal
    val qrisDebitBankTotal: Long
        get() = qrisSalesTotal + debitSalesTotal + bonNonCashCollectedTotal
}

@Keep
@IgnoreExtraProperties
data class ShiftCashMovementEntity(
    @DocumentId val id: String = "",
    val shiftId: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val type: String = CashMovementType.KELUAR.name, // MASUK | KELUAR
    val category: String = "Lain-lain",
    val amount: Long = 0L,
    val notes: String = "",
    val staffId: String = "",
    val staffName: String = "",
    val shiftNumber: Int = 1,
    val recordedAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): CashMovementType = CashMovementType.fromRaw(type)
}

data class PosTransactionItem(
    val menuId: String = "",
    val menuName: String = "",
    val businessUnit: String = BusinessUnit.BAR.name, // FR-B2 snapshot!
    val posCategory: String = PosCategory.MINUMAN.label,
    val qty: Int = 1,
    val unitPrice: Long = 0L,
    val hppUnit: Double = 0.0,
    val hppMissing: Boolean = false,
    val note: String = ""
) {
    val lineSubtotal: Long get() = qty.toLong() * unitPrice
    val lineHppTotal: Long get() = (hppUnit * qty.toDouble()).roundToLong()
    fun businessUnitEnum(): BusinessUnit = BusinessUnit.fromRaw(businessUnit)
}

data class PosPaymentRecord(
    val id: String = "",
    val method: String = PosPaymentMethod.CASH.name,
    val platform: String = "",
    val amount: Long = 0L,
    val tendered: Long = 0L,
    val change: Long = 0L,
    val platformCommission: Long = 0L,
    val shiftId: String = "",
    val shiftNumber: Int = 1,
    val paidByStaffId: String = "",
    val paidByStaffName: String = "",
    val paidAtMillis: Long = System.currentTimeMillis()
)

internal object PosJsonCodec {
    private val moshi: Moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }
    private val itemsAdapter by lazy {
        moshi.adapter<List<PosTransactionItem>>(
            Types.newParameterizedType(List::class.java, PosTransactionItem::class.java)
        )
    }
    private val paymentsAdapter by lazy {
        moshi.adapter<List<PosPaymentRecord>>(
            Types.newParameterizedType(List::class.java, PosPaymentRecord::class.java)
        )
    }
    private val discountsAdapter by lazy {
        moshi.adapter<List<DiscountPresetEntity>>(
            Types.newParameterizedType(List::class.java, DiscountPresetEntity::class.java)
        )
    }
    private val opnameItemsAdapter by lazy {
        moshi.adapter<List<IngredientStockOpnameItem>>(
            Types.newParameterizedType(List::class.java, IngredientStockOpnameItem::class.java)
        )
    }
    private val requisitionItemsAdapter by lazy {
        moshi.adapter<List<PurchaseRequisitionItem>>(
            Types.newParameterizedType(List::class.java, PurchaseRequisitionItem::class.java)
        )
    }

    fun encodeItems(list: List<PosTransactionItem>): String = itemsAdapter.toJson(list)
    fun decodeItems(json: String): List<PosTransactionItem> =
        if (json.isBlank()) emptyList() else itemsAdapter.fromJson(json).orEmpty()

    fun encodePayments(list: List<PosPaymentRecord>): String = paymentsAdapter.toJson(list)
    fun decodePayments(json: String): List<PosPaymentRecord> =
        if (json.isBlank()) emptyList() else paymentsAdapter.fromJson(json).orEmpty()

    fun encodeDiscounts(list: List<DiscountPresetEntity>): String = discountsAdapter.toJson(list)
    fun decodeDiscounts(json: String): List<DiscountPresetEntity> =
        if (json.isBlank() || json == "[]") emptyList() else discountsAdapter.fromJson(json).orEmpty()

    fun encodeOpnameItems(list: List<IngredientStockOpnameItem>): String = opnameItemsAdapter.toJson(list)
    fun decodeOpnameItems(json: String): List<IngredientStockOpnameItem> =
        if (json.isBlank() || json == "[]") emptyList() else opnameItemsAdapter.fromJson(json).orEmpty()

    fun encodeRequisitionItems(list: List<PurchaseRequisitionItem>): String = requisitionItemsAdapter.toJson(list)
    fun decodeRequisitionItems(json: String): List<PurchaseRequisitionItem> =
        if (json.isBlank() || json == "[]") emptyList() else requisitionItemsAdapter.fromJson(json).orEmpty()
}

@Keep
@IgnoreExtraProperties
data class PosTransactionEntity(
    @DocumentId val id: String = "",
    val receiptNo: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val shiftId: String = "",
    val shiftNumber: Int = 1,
    val cashierId: String = "",
    val cashierName: String = "",
    val customerName: String = "",
    val subtotal: Long = 0L,
    val discountLabel: String = "",
    val discountAmount: Long = 0L,
    val total: Long = 0L,
    val hppTotal: Long = 0L,
    val hppIncomplete: Boolean = false,
    val grossProfit: Long = 0L,
    val status: String = PosOrderStatus.LUNAS.name, // LUNAS | BON | VOID
    val primaryMethod: String = PosPaymentMethod.CASH.name,
    val onlinePlatform: String = "",
    val onlineCommission: Long = 0L,
    val paidAmount: Long = 0L,
    val remainingBon: Long = 0L,
    val cashTendered: Long = 0L,
    val cashChange: Long = 0L,
    val itemsJson: String = "[]",
    val paymentsJson: String = "[]",
    val voidReason: String = "",
    val voidedBy: String = "",
    val voidedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val deviceTag: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): PosOrderStatus = PosOrderStatus.fromRaw(status)
    fun primaryMethodEnum(): PosPaymentMethod = PosPaymentMethod.fromRaw(primaryMethod)

    fun parsedItems(): List<PosTransactionItem> = runCatching {
        PosJsonCodec.decodeItems(itemsJson)
    }.getOrDefault(emptyList())

    fun parsedPayments(): List<PosPaymentRecord> = runCatching {
        PosJsonCodec.decodePayments(paymentsJson)
    }.getOrDefault(emptyList())

    fun bonAgeDays(nowMillis: Long = System.currentTimeMillis()): Int {
        val diff = (nowMillis - createdAtMillis).coerceAtLeast(0L)
        return (diff / (24L * 60L * 60L * 1000L)).toInt()
    }
}

@Keep
@IgnoreExtraProperties
data class StockMutationEntity(
    @DocumentId val id: String = "",
    val ingredientId: String = "",
    val ingredientName: String = "",
    val unit: String = "ml",
    val type: String = StockMutationType.JUAL.name,
    val qtyDelta: Double = 0.0,
    val stockBefore: Double = 0.0,
    val stockAfter: Double = 0.0,
    val unitCostSnapshot: Double = 0.0,
    val totalCostValue: Long = 0L,
    val supplierName: String = "",
    val referenceId: String = "",
    val notes: String = "",
    val actorName: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): StockMutationType = StockMutationType.fromRaw(type)
}

data class DiscountPresetEntity(
    val id: String = "",
    val label: String = "",
    val isPercent: Boolean = true,
    val value: Double = 0.0,
    val requiresPin: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class StorePosSettingsEntity(
    @DocumentId val id: String = "pos_settings",
    val managementPinHash: String = "",
    val blockOutOfStock: Boolean = true,
    val maxCashierDiscountPercent: Double = 10.0,
    val shift12Allowance: Long = 40_000L,
    val shift3Allowance: Long = 50_000L,
    val gofoodCommissionPct: Double = 20.0,
    val grabfoodCommissionPct: Double = 20.0,
    val shopeefoodCommissionPct: Double = 20.0,
    val discountPresetsJson: String = "[]",
    val receiptHeader: String = "TUMUWUH CAFE & BAR",
    val receiptSubHeader: String = "Bandung",
    val receiptFooter: String = "Terima kasih, sampai ketemu lagi",
    val requireSoBeforeCloseShift: Boolean = false,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedDiscounts(): List<DiscountPresetEntity> = runCatching {
        PosJsonCodec.decodeDiscounts(discountPresetsJson).ifEmpty { defaultPresets() }
    }.getOrElse { defaultPresets() }

    companion object {
        fun defaultPresets(): List<DiscountPresetEntity> = listOf(
            DiscountPresetEntity("disc_member_10", "Member 10%", true, 10.0, false),
            DiscountPresetEntity("disc_promo_10k", "Voucher Rp10.000", false, 10_000.0, false),
            DiscountPresetEntity("disc_staff_25", "Karyawan 25%", true, 25.0, true),
            DiscountPresetEntity("disc_comp_50", "Komplimen 50%", true, 50.0, true)
        )

        fun encodePresets(list: List<DiscountPresetEntity>): String = PosJsonCodec.encodeDiscounts(list)
    }
}

// --- Stock Opname & Purchase Requisition Workflow Models (FR-S1..S4) ---

enum class RequisitionStatus(val label: String) {
    DRAFT("Draft"),
    DIAJUKAN("Menunggu persetujuan"),
    DISETUJUI("Disetujui"),
    DITOLAK("Ditolak"),
    BARANG_DITERIMA("Barang Diterima");

    companion object {
        fun fromRaw(raw: String?): RequisitionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: DRAFT
    }
}

data class IngredientStockOpnameItem(
    val ingredientId: String = "",
    val ingredientName: String = "",
    val unit: String = "ml",
    val systemStockQty: Double = 0.0,
    val physicalStockQty: Double = 0.0,
    val minStockQty: Double = 0.0,
    val varianceQty: Double = 0.0,
    val belowStandard: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class IngredientStockOpnameRecord(
    @DocumentId val id: String = "",
    val shiftId: String = "",
    val shiftNumber: Int = 1,
    val dateKey: String = "",
    val monthKey: String = "",
    val staffId: String = "",
    val staffName: String = "",
    val staffRole: String = UserRole.KARYAWAN.name,
    val totalItems: Int = 0,
    val belowStandardCount: Int = 0,
    val itemsJson: String = "[]",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedItems(): List<IngredientStockOpnameItem> = runCatching {
        PosJsonCodec.decodeOpnameItems(itemsJson)
    }.getOrDefault(emptyList())
}

data class PurchaseRequisitionItem(
    val ingredientId: String = "",
    val ingredientName: String = "",
    val unit: String = "ml",
    val systemStockQty: Double = 0.0,
    val physicalStockQty: Double = 0.0,
    val minStockQty: Double = 0.0,
    val targetStockQty: Double = 0.0,
    val packSizeQty: Double = 1.0,
    val packLabel: String = "",
    val requestedPackQty: Int = 1,
    val approvedPackQty: Int = 1,
    val receivedPackQty: Int = 0,
    val actualUnitQtyReceived: Double = 0.0,
    val estimatedPackPrice: Long = 0L,
    val actualTotalPrice: Long = 0L,
    val manualAdded: Boolean = false,
    val qtyAdjustedByManagement: Boolean = false
) {
    fun activePackQty(status: RequisitionStatus): Int = when (status) {
        RequisitionStatus.DISETUJUI, RequisitionStatus.BARANG_DITERIMA -> approvedPackQty.coerceAtLeast(1)
        else -> requestedPackQty.coerceAtLeast(1)
    }

    fun lineEstimatedTotal(status: RequisitionStatus = RequisitionStatus.DRAFT): Long =
        activePackQty(status).toLong() * estimatedPackPrice.coerceAtLeast(0L)

    fun activeBaseQty(status: RequisitionStatus): Double =
        activePackQty(status).toDouble() * packSizeQty.coerceAtLeast(1.0)
}

@Keep
@IgnoreExtraProperties
data class PurchaseRequisitionEntity(
    @DocumentId val id: String = "",
    val requestNumber: String = "DRAFT",
    val status: String = RequisitionStatus.DRAFT.name,
    val sourceType: String = "STOCK_OPNAME", // STOCK_OPNAME | MANUAL
    val sourceSoId: String = "",
    val sourceSummary: String = "",
    val reason: String = "",
    val itemsJson: String = "[]",
    val totalEstimatedCost: Long = 0L,
    val totalActualCost: Long = 0L,
    val createdByStaffId: String = "",
    val createdByName: String = "",
    val submittedByStaffId: String = "",
    val submittedByName: String = "",
    val submittedAtMillis: Long? = null,
    val decidedByStaffId: String = "",
    val decidedByName: String = "",
    val decidedAtMillis: Long? = null,
    val decisionNote: String = "",
    val receivedByStaffId: String = "",
    val receivedByName: String = "",
    val receivedAtMillis: Long? = null,
    val supplierName: String = "",
    val receiptNotes: String = "",
    val cashMovementId: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): RequisitionStatus = RequisitionStatus.fromRaw(status)

    fun parsedItems(): List<PurchaseRequisitionItem> = runCatching {
        PosJsonCodec.decodeRequisitionItems(itemsJson)
    }.getOrDefault(emptyList())
}

// --- POS UI & Analytics Helper Models ---

enum class PosPeriodFilter(val label: String) {
    TODAY("Hari Ini"),
    SEVEN_DAYS("7 Hari"),
    MONTH("Bulan Ini"),
    CUSTOM("Rentang Bebas")
}

data class PosCartLine(
    val menuItem: MasterMenuItemEntity,
    val qty: Int,
    val note: String = ""
) {
    val lineSubtotal: Long get() = menuItem.price * qty
}

data class PosMenuStockAvailability(
    val isOutOfStock: Boolean,
    val isLowStock: Boolean,
    val estimatedMaxPortions: Int?,
    val limitingIngredientName: String? = null
)

data class PosUnitSummaryRow(
    val unit: BusinessUnit?, // null represents TOTAL row
    val label: String,
    val cashAmount: Long,
    val qrisAmount: Long,
    val debitAmount: Long,
    val onlineAmount: Long,
    val bonUnpaidAmount: Long,
    val totalSales: Long,
    val hppTotal: Long,
    val grossProfit: Long,
    val grossMarginPercent: Double
)

data class PosUnitTopMenuRow(
    val menuName: String,
    val unit: BusinessUnit,
    val qty: Int,
    val revenue: Long,
    val hpp: Long,
    val grossProfit: Long,
    val marginPercent: Double
)

data class PosUnitDetailSummary(
    val unit: BusinessUnit,
    val totalRevenue: Long,
    val totalHpp: Long,
    val grossProfit: Long,
    val grossMarginPercent: Double,
    val averagePerDay: Long,
    val recordedDays: Int,
    val cashOutAllocated: Long,
    val previousSamePeriodRevenue: Long,
    val samePeriodGrowthPercent: Double?,
    val topMenus: List<PosUnitTopMenuRow>
)

data class ShiftSalaryRow(
    val staffId: String,
    val staffName: String,
    val shift1Count: Int,
    val shift2Count: Int,
    val shift3Count: Int,
    val totalAllowance: Long
)

data class PosManagementSummary(
    val periodLabel: String,
    val grossSales: Long,
    val discountTotal: Long,
    val netSales: Long,
    val hppTotal: Long,
    val hppIncompleteCount: Int,
    val grossProfit: Long,
    val grossMarginPercent: Double,
    val cashOutTotal: Long,
    val cashInTotal: Long,
    val openBonCount: Int,
    val openBonTotal: Long,
    val unitRows: List<PosUnitSummaryRow>,
    val hasDebitColumn: Boolean,
    val hasOnlineColumn: Boolean,
    val hasBonColumn: Boolean,
    val topMenus: List<PosUnitTopMenuRow>,
    val samePeriodPrevSales: Long,
    val samePeriodGrowthPercent: Double?,
    val voidCount: Int,
    val voidTotal: Long,
    val shiftSalaryRows: List<ShiftSalaryRow>,
    val filteredUnitFilter: BusinessUnit? = null
) {
    val grossMarginFormatted: String
        get() = "${((grossMarginPercent * 10.0).roundToInt() / 10.0).toString().replace('.', ',')}%"
}
