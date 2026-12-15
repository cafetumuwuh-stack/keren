package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val label: String, val shortLabel: String, val accessSummary: String) {
    MANAJEMEN(
        label = "Manajemen",
        shortLabel = "Manajemen",
        accessSummary = "Akses penuh: Laporan Lengkap, Kasir, Gudang, Opname, Audit Log, Akun & Backup"
    ),
    PERGUDANGAN(
        label = "Pergudangan",
        shortLabel = "Gudang",
        accessSummary = "Khusus Gudang: Stok, PO, Approval, Belanja, Pengiriman, Stock Opname & Excel"
    ),
    KARYAWAN(
        label = "Karyawan",
        shortLabel = "Kasir",
        accessSummary = "Khusus Kasir: Input Penjualan Harian (Bar/GOR/Billiard/Tenant) & Riwayat Sendiri"
    )
}

enum class RevenueCenterType(val label: String, val defaultBillingHint: String) {
    BAR("Bar", "Minuman, kopi, & makanan"),
    GOR("GOR", "Sewa lapangan per jam"),
    BILLIARD("Billiard", "Per jam & paket bulanan"),
    TENANT("Tenant Luar", "Sewa booth / lokasi luar")
}

enum class ProcurementStatus(val label: String) {
    MENUNGGU_APPROVAL("Menunggu Approval"),
    DISETUJUI("Disetujui Manajemen"),
    BELANJA_PROSES("Belanja Diproses"),
    DALAM_PENGIRIMAN("Dalam Pengiriman"),
    DITERIMA("Diterima di Gudang"),
    DITOLAK("Ditolak")
}

@Keep
@IgnoreExtraProperties
data class StaffAccountEntity(
    @DocumentId val id: String = "",
    val staffId: String = "",
    val fullName: String = "",
    val role: String = UserRole.KARYAWAN.name,
    val passwordHash: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole =
        UserRole.entries.firstOrNull { it.name == role } ?: UserRole.KARYAWAN
}

@Keep
@IgnoreExtraProperties
data class ProductEntity(
    @DocumentId val id: String = "",
    val sku: String = "",
    val name: String = "",
    val category: String = "Umum",
    val unit: String = "Pcs",
    val sellPrice: Long = 0L,
    val costPrice: Long = 0L,
    val stock: Int = 0,
    val minStock: Int = 5,
    val warehouseRack: String = "A-01",
    val revenueCenter: String = "Bar",
    val unitVolumeMl: Int = 0,
    val cupDoseMl: Int = 0,
    val billingMode: String = "UNIT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isLowStock: Boolean get() = stock <= minStock
    val isOutOfStock: Boolean get() = stock <= 0
    val equityValue: Long get() = stock.toLong() * costPrice
    val estimatedCups: Int?
        get() = if (unitVolumeMl > 0 && cupDoseMl > 0) (stock * unitVolumeMl) / cupDoseMl else null
}

@Keep
@IgnoreExtraProperties
data class SaleTransactionEntity(
    @DocumentId val id: String = "",
    val invoiceNo: String = "",
    val cashierId: String = "",
    val cashierName: String = "",
    val customerName: String = "Pelanggan Umum",
    val paymentMethod: String = "QRIS",
    val revenueCenter: String = "Bar",
    val shift: Int = 1,
    val source: String = "POS",
    val totalAmount: Long = 0L,
    val totalCost: Long = 0L,
    val itemCount: Int = 1,
    val itemsSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val profit: Long get() = totalAmount - totalCost
    val createdAtMillis: Long get() = createdAt?.toDate()?.time ?: System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class ProcurementOrderEntity(
    @DocumentId val id: String = "",
    val poNumber: String = "",
    val supplierName: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val quantity: Int = 1,
    val unitCost: Long = 0L,
    val totalCost: Long = 0L,
    val status: String = ProcurementStatus.MENUNGGU_APPROVAL.name,
    val requestedBy: String = "",
    val approvedBy: String = "",
    val shippingTracking: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): ProcurementStatus =
        ProcurementStatus.entries.firstOrNull { it.name == status }
            ?: ProcurementStatus.MENUNGGU_APPROVAL

    val updatedAtMillis: Long
        get() = (updatedAt ?: createdAt)?.toDate()?.time ?: System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class StockAlertEntity(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val currentStock: Int = 0,
    val minStock: Int = 1,
    val resolved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockOpnameEntity(
    @DocumentId val id: String = "",
    val productId: String = "",
    val sku: String = "",
    val productName: String = "",
    val unit: String = "Pcs",
    val systemStock: Int = 0,
    val physicalStock: Int = 0,
    val variance: Int = 0,
    val unitCost: Long = 0L,
    val varianceValue: Long = 0L,
    val adjustmentApplied: Boolean = true,
    val notes: String = "",
    val performedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val createdAtMillis: Long get() = createdAt?.toDate()?.time ?: System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class LoginHistoryEntity(
    @DocumentId val id: String = "",
    val staffId: String = "",
    val fullName: String = "",
    val role: String = "",
    val deviceName: String = "",
    val status: String = "SUCCESS",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val createdAtMillis: Long get() = createdAt?.toDate()?.time ?: System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntity(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    val deviceName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val createdAtMillis: Long get() = createdAt?.toDate()?.time ?: System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class RevenueCenterEntity(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = RevenueCenterType.TENANT.name,
    val locationNote: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class RememberedAccountInfo(
    val staffId: String,
    val fullName: String,
    val role: String,
    val lastLoginMillis: Long,
    val deviceName: String,
    val passwordHash: String
) {
    fun roleEnum(): UserRole =
        UserRole.entries.firstOrNull { it.name == role } ?: UserRole.KARYAWAN
}

data class CartLineItem(
    val product: ProductEntity,
    val quantity: Int
) {
    val subtotal: Long get() = product.sellPrice * quantity
    val subtotalCost: Long get() = product.costPrice * quantity
}

data class DailyRecapRow(
    val dateLabel: String,
    val dayKey: String,
    val transactionCount: Int,
    val totalItemsSold: Int,
    val revenue: Long,
    val profit: Long
)

data class MonthlyGrowthPoint(
    val monthLabel: String,
    val yearMonthKey: String,
    val revenue: Long,
    val profit: Long,
    val transactionCount: Int,
    val growthPercent: Double?
)

data class BreakdownRow(
    val label: String,
    val transactionCount: Int,
    val revenue: Long,
    val profit: Long
)

data class TopProductRow(
    val name: String,
    val unitsSold: Int,
    val revenueEstimate: Long
)

data class RoleCredentialPreset(
    val role: UserRole,
    val staffId: String,
    val defaultPassword: String,
    val displayName: String
)

data class ExcelImportResult(
    val addedCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
    val triggeredLowStock: List<ProductEntity>
)

data class LoyverseImportResult(
    val importedTransactions: Int,
    val skippedDuplicates: Int,
    val totalRevenueImported: Long
)

data class BackupRestoreResult(
    val productsCount: Int,
    val salesCount: Int,
    val procurementsCount: Int,
    val opnamesCount: Int,
    val centersCount: Int
)
