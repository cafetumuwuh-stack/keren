package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AuditLogEntity
import com.example.data.model.DailyCashLedgerEntity
import com.example.data.model.DailyMenuSaleEntity
import com.example.data.model.IngredientEntity
import com.example.data.model.IngredientStockOpnameRecord
import com.example.data.model.LoginHistoryEntity
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuRecipeLineEntity
import com.example.data.model.MonthlyFinanceInputEntity
import com.example.data.model.PosTransactionEntity
import com.example.data.model.ProcurementOrderEntity
import com.example.data.model.ProductEntity
import com.example.data.model.PurchaseRequisitionEntity
import com.example.data.model.RememberedAccountInfo
import com.example.data.model.RevenueCenterEntity
import com.example.data.model.SaleTransactionEntity
import com.example.data.model.ShiftCashMovementEntity
import com.example.data.model.ShiftSessionEntity
import com.example.data.model.StaffAccountEntity
import com.example.data.model.StockMutationEntity
import com.example.data.model.StockOpnameEntity
import com.example.data.model.StorePosSettingsEntity
import com.google.firebase.Timestamp
import java.util.Date

@Entity(tableName = "remembered_accounts")
data class RememberedAccountRow(
    @PrimaryKey val staffId: String,
    val workspaceUid: String,
    val fullName: String,
    val role: String,
    val lastLoginMillis: Long,
    val deviceName: String,
    val passwordHash: String
) {
    fun toDomain() = RememberedAccountInfo(
        staffId = staffId,
        fullName = fullName,
        role = role,
        lastLoginMillis = lastLoginMillis,
        deviceName = deviceName,
        passwordHash = passwordHash
    )
}

@Entity(tableName = "local_staff_accounts")
data class LocalStaffAccountRow(
    @PrimaryKey val compositeId: String,
    val userId: String,
    val staffId: String,
    val fullName: String,
    val role: String,
    val passwordHash: String,
    val active: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = StaffAccountEntity(
        id = staffId,
        staffId = staffId,
        fullName = fullName,
        role = role,
        passwordHash = passwordHash,
        active = active,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_products")
data class LocalProductRow(
    @PrimaryKey val id: String,
    val userId: String,
    val sku: String,
    val name: String,
    val category: String,
    val unit: String,
    val sellPrice: Long,
    val costPrice: Long,
    val stock: Int,
    val minStock: Int,
    val warehouseRack: String,
    val revenueCenter: String,
    val unitVolumeMl: Int,
    val cupDoseMl: Int,
    val billingMode: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = ProductEntity(
        id = id,
        sku = sku,
        name = name,
        category = category,
        unit = unit,
        sellPrice = sellPrice,
        costPrice = costPrice,
        stock = stock,
        minStock = minStock,
        warehouseRack = warehouseRack,
        revenueCenter = revenueCenter,
        unitVolumeMl = unitVolumeMl,
        cupDoseMl = cupDoseMl,
        billingMode = billingMode,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_sales")
data class LocalSaleRow(
    @PrimaryKey val id: String,
    val userId: String,
    val invoiceNo: String,
    val cashierId: String,
    val cashierName: String,
    val customerName: String,
    val paymentMethod: String,
    val revenueCenter: String,
    val shift: Int,
    val source: String,
    val totalAmount: Long,
    val totalCost: Long,
    val itemCount: Int,
    val itemsSummary: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = SaleTransactionEntity(
        id = id,
        invoiceNo = invoiceNo,
        cashierId = cashierId,
        cashierName = cashierName,
        customerName = customerName,
        paymentMethod = paymentMethod,
        revenueCenter = revenueCenter,
        shift = shift,
        source = source,
        totalAmount = totalAmount,
        totalCost = totalCost,
        itemCount = itemCount,
        itemsSummary = itemsSummary,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_procurements")
data class LocalProcurementRow(
    @PrimaryKey val id: String,
    val userId: String,
    val poNumber: String,
    val supplierName: String,
    val productId: String,
    val productName: String,
    val sku: String,
    val quantity: Int,
    val unitCost: Long,
    val totalCost: Long,
    val status: String,
    val requestedBy: String,
    val approvedBy: String,
    val shippingTracking: String,
    val notes: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = ProcurementOrderEntity(
        id = id,
        poNumber = poNumber,
        supplierName = supplierName,
        productId = productId,
        productName = productName,
        sku = sku,
        quantity = quantity,
        unitCost = unitCost,
        totalCost = totalCost,
        status = status,
        requestedBy = requestedBy,
        approvedBy = approvedBy,
        shippingTracking = shippingTracking,
        notes = notes,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_opnames")
data class LocalOpnameRow(
    @PrimaryKey val id: String,
    val userId: String,
    val productId: String,
    val sku: String,
    val productName: String,
    val unit: String,
    val systemStock: Int,
    val physicalStock: Int,
    val variance: Int,
    val unitCost: Long,
    val varianceValue: Long,
    val adjustmentApplied: Boolean,
    val notes: String,
    val performedBy: String,
    val createdAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = StockOpnameEntity(
        id = id,
        productId = productId,
        sku = sku,
        productName = productName,
        unit = unit,
        systemStock = systemStock,
        physicalStock = physicalStock,
        variance = variance,
        unitCost = unitCost,
        varianceValue = varianceValue,
        adjustmentApplied = adjustmentApplied,
        notes = notes,
        performedBy = performedBy,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(createdAtMillis))
    )
}

@Entity(tableName = "local_login_history")
data class LocalLoginHistoryRow(
    @PrimaryKey val id: String,
    val userId: String,
    val staffId: String,
    val fullName: String,
    val role: String,
    val deviceName: String,
    val status: String,
    val createdAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = LoginHistoryEntity(
        id = id,
        staffId = staffId,
        fullName = fullName,
        role = role,
        deviceName = deviceName,
        status = status,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(createdAtMillis))
    )
}

@Entity(tableName = "local_audit_logs")
data class LocalAuditLogRow(
    @PrimaryKey val id: String,
    val userId: String,
    val actorId: String,
    val actorName: String,
    val actorRole: String,
    val action: String,
    val targetType: String,
    val targetId: String,
    val summary: String,
    val deviceName: String,
    val createdAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = AuditLogEntity(
        id = id,
        actorId = actorId,
        actorName = actorName,
        actorRole = actorRole,
        action = action,
        targetType = targetType,
        targetId = targetId,
        summary = summary,
        deviceName = deviceName,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(createdAtMillis))
    )
}

@Entity(tableName = "local_revenue_centers")
data class LocalRevenueCenterRow(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val type: String,
    val locationNote: String,
    val active: Boolean,
    val createdAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = RevenueCenterEntity(
        id = id,
        name = name,
        type = type,
        locationNote = locationNote,
        active = active,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(createdAtMillis))
    )
}

@Entity(tableName = "local_master_menu")
data class LocalMasterMenuRow(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val segment: String,
    val price: Long,
    val active: Boolean,
    val businessUnit: String = "",
    val posCategory: String = "",
    val manualHpp: Long = 0L,
    val everSold: Boolean = false,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = MasterMenuItemEntity(
        id = id,
        name = name,
        segment = segment,
        price = price,
        active = active,
        businessUnit = businessUnit,
        posCategory = posCategory,
        manualHpp = manualHpp,
        everSold = everSold,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_daily_menu_sales")
data class LocalDailyMenuSaleRow(
    @PrimaryKey val id: String,
    val userId: String,
    val dateKey: String,
    val monthKey: String,
    val menuName: String,
    val segment: String,
    val unitPrice: Long,
    val cashQty: Int,
    val qrisQty: Int,
    val cashierId: String,
    val cashierName: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = DailyMenuSaleEntity(
        id = id,
        dateKey = dateKey,
        monthKey = monthKey,
        menuName = menuName,
        segment = segment,
        unitPrice = unitPrice,
        cashQty = cashQty,
        qrisQty = qrisQty,
        cashierId = cashierId,
        cashierName = cashierName,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_daily_cash_ledger")
data class LocalDailyCashLedgerRow(
    @PrimaryKey val id: String,
    val userId: String,
    val dateKey: String,
    val monthKey: String,
    val onlineAmount: Long,
    val minumanCash: Long,
    val minumanBank: Long,
    val billiardCash: Long,
    val billiardBank: Long,
    val gorCash: Long = 0L,
    val gorBank: Long = 0L,
    val debitTotal: Long = 0L,
    val expenseFee: Long,
    val expenseBahan: Long,
    val expenseLainnya: Long,
    val notes: String,
    val recordedBy: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = DailyCashLedgerEntity(
        id = id,
        dateKey = dateKey,
        monthKey = monthKey,
        onlineAmount = onlineAmount,
        minumanCash = minumanCash,
        minumanBank = minumanBank,
        billiardCash = billiardCash,
        billiardBank = billiardBank,
        gorCash = gorCash,
        gorBank = gorBank,
        debitTotal = debitTotal,
        expenseFee = expenseFee,
        expenseBahan = expenseBahan,
        expenseLainnya = expenseLainnya,
        notes = notes,
        recordedBy = recordedBy,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_monthly_finance_inputs")
data class LocalMonthlyFinanceRow(
    @PrimaryKey val id: String,
    val userId: String,
    val monthKey: String,
    val gajiInsentif: Long,
    val sewa: Long,
    val listrikAirInternet: Long,
    val pemasaranPromosi: Long,
    val perawatanPerlengkapan: Long,
    val biayaOperasionalLain: Long,
    val penyesuaianBilliardManual: Long,
    val penyusutanAset: Long,
    val pajakPersen: Double,
    val perubahanModalKerja: Long,
    val capex: Long,
    val bagiHasilPersen: Double,
    val updatedBy: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = MonthlyFinanceInputEntity(
        id = id,
        monthKey = monthKey,
        gajiInsentif = gajiInsentif,
        sewa = sewa,
        listrikAirInternet = listrikAirInternet,
        pemasaranPromosi = pemasaranPromosi,
        perawatanPerlengkapan = perawatanPerlengkapan,
        biayaOperasionalLain = biayaOperasionalLain,
        penyesuaianBilliardManual = penyesuaianBilliardManual,
        penyusutanAset = penyusutanAset,
        pajakPersen = pajakPersen,
        perubahanModalKerja = perubahanModalKerja,
        capex = capex,
        bagiHasilPersen = bagiHasilPersen,
        updatedBy = updatedBy,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

fun ProductEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalProductRow(
    id = id,
    userId = userId,
    sku = sku,
    name = name,
    category = category,
    unit = unit,
    sellPrice = sellPrice,
    costPrice = costPrice,
    stock = stock,
    minStock = minStock,
    warehouseRack = warehouseRack,
    revenueCenter = revenueCenter,
    unitVolumeMl = unitVolumeMl,
    cupDoseMl = cupDoseMl,
    billingMode = billingMode,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun SaleTransactionEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalSaleRow(
    id = id,
    userId = userId,
    invoiceNo = invoiceNo,
    cashierId = cashierId,
    cashierName = cashierName,
    customerName = customerName,
    paymentMethod = paymentMethod,
    revenueCenter = revenueCenter,
    shift = shift,
    source = source,
    totalAmount = totalAmount,
    totalCost = totalCost,
    itemCount = itemCount,
    itemsSummary = itemsSummary,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun ProcurementOrderEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalProcurementRow(
    id = id,
    userId = userId,
    poNumber = poNumber,
    supplierName = supplierName,
    productId = productId,
    productName = productName,
    sku = sku,
    quantity = quantity,
    unitCost = unitCost,
    totalCost = totalCost,
    status = status,
    requestedBy = requestedBy,
    approvedBy = approvedBy,
    shippingTracking = shippingTracking,
    notes = notes,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    updatedAtMillis = (updatedAt ?: createdAt)?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun StaffAccountEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalStaffAccountRow(
    compositeId = "${userId}_$staffId",
    userId = userId,
    staffId = staffId,
    fullName = fullName,
    role = role,
    passwordHash = passwordHash,
    active = active,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun StockOpnameEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalOpnameRow(
    id = id,
    userId = userId,
    productId = productId,
    sku = sku,
    productName = productName,
    unit = unit,
    systemStock = systemStock,
    physicalStock = physicalStock,
    variance = variance,
    unitCost = unitCost,
    varianceValue = varianceValue,
    adjustmentApplied = adjustmentApplied,
    notes = notes,
    performedBy = performedBy,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun LoginHistoryEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalLoginHistoryRow(
    id = id,
    userId = userId,
    staffId = staffId,
    fullName = fullName,
    role = role,
    deviceName = deviceName,
    status = status,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun AuditLogEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalAuditLogRow(
    id = id,
    userId = userId,
    actorId = actorId,
    actorName = actorName,
    actorRole = actorRole,
    action = action,
    targetType = targetType,
    targetId = targetId,
    summary = summary,
    deviceName = deviceName,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun RevenueCenterEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalRevenueCenterRow(
    id = id,
    userId = userId,
    name = name,
    type = type,
    locationNote = locationNote,
    active = active,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun MasterMenuItemEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalMasterMenuRow(
    id = id,
    userId = userId,
    name = name,
    segment = segment,
    price = price,
    active = active,
    businessUnit = businessUnit,
    posCategory = posCategory,
    manualHpp = manualHpp,
    everSold = everSold,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun DailyMenuSaleEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalDailyMenuSaleRow(
    id = id,
    userId = userId,
    dateKey = dateKey,
    monthKey = monthKey,
    menuName = menuName,
    segment = segment,
    unitPrice = unitPrice,
    cashQty = cashQty,
    qrisQty = qrisQty,
    cashierId = cashierId,
    cashierName = cashierName,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun DailyCashLedgerEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalDailyCashLedgerRow(
    id = id,
    userId = userId,
    dateKey = dateKey,
    monthKey = monthKey,
    onlineAmount = onlineAmount,
    minumanCash = minumanCash,
    minumanBank = minumanBank,
    billiardCash = billiardCash,
    billiardBank = billiardBank,
    gorCash = gorCash,
    gorBank = gorBank,
    debitTotal = debitTotal,
    expenseFee = expenseFee,
    expenseBahan = expenseBahan,
    expenseLainnya = expenseLainnya,
    notes = notes,
    recordedBy = recordedBy,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun MonthlyFinanceInputEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalMonthlyFinanceRow(
    id = id,
    userId = userId,
    monthKey = monthKey,
    gajiInsentif = gajiInsentif,
    sewa = sewa,
    listrikAirInternet = listrikAirInternet,
    pemasaranPromosi = pemasaranPromosi,
    perawatanPerlengkapan = perawatanPerlengkapan,
    biayaOperasionalLain = biayaOperasionalLain,
    penyesuaianBilliardManual = penyesuaianBilliardManual,
    penyusutanAset = penyusutanAset,
    pajakPersen = pajakPersen,
    perubahanModalKerja = perubahanModalKerja,
    capex = capex,
    bagiHasilPersen = bagiHasilPersen,
    updatedBy = updatedBy,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

// --- Unified POS Module Room Entities ---

@Entity(tableName = "local_ingredients")
data class LocalIngredientRow(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val unit: String,
    val packSizeQty: Double,
    val packPrice: Long,
    val costPerUnit: Double,
    val stockQty: Double,
    val minStockQty: Double,
    val targetStockQty: Double = 0.0,
    val cupDose: Double,
    val category: String,
    val active: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = IngredientEntity(
        id = id,
        name = name,
        unit = unit,
        packSizeQty = packSizeQty,
        packPrice = packPrice,
        costPerUnit = costPerUnit,
        stockQty = stockQty,
        minStockQty = minStockQty,
        targetStockQty = targetStockQty,
        cupDose = cupDose,
        category = category,
        active = active,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_menu_recipes")
data class LocalMenuRecipeRow(
    @PrimaryKey val id: String,
    val userId: String,
    val menuId: String,
    val menuName: String,
    val ingredientId: String,
    val ingredientName: String,
    val ingredientUnit: String,
    val dosage: Double,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = MenuRecipeLineEntity(
        id = id,
        menuId = menuId,
        menuName = menuName,
        ingredientId = ingredientId,
        ingredientName = ingredientName,
        ingredientUnit = ingredientUnit,
        dosage = dosage,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_shift_sessions")
data class LocalShiftSessionRow(
    @PrimaryKey val id: String,
    val userId: String,
    val staffId: String,
    val userName: String,
    val userRole: String,
    val shiftNumber: Int,
    val openedAtMillis: Long,
    val closedAtMillis: Long?,
    val openingCash: Long,
    val closingPhysicalCash: Long?,
    val expectedCash: Long,
    val cashVariance: Long,
    val cashSalesTotal: Long,
    val qrisSalesTotal: Long,
    val debitSalesTotal: Long,
    val onlineSalesTotal: Long,
    val bonCreatedTotal: Long,
    val bonCashCollectedTotal: Long,
    val bonNonCashCollectedTotal: Long,
    val cashInTotal: Long,
    val cashOutTotal: Long,
    val transactionCount: Int,
    val notes: String,
    val status: String,
    val deviceTag: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = ShiftSessionEntity(
        id = id,
        userId = staffId,
        userName = userName,
        userRole = userRole,
        shiftNumber = shiftNumber,
        openedAtMillis = openedAtMillis,
        closedAtMillis = closedAtMillis,
        openingCash = openingCash,
        closingPhysicalCash = closingPhysicalCash,
        expectedCash = expectedCash,
        cashVariance = cashVariance,
        cashSalesTotal = cashSalesTotal,
        qrisSalesTotal = qrisSalesTotal,
        debitSalesTotal = debitSalesTotal,
        onlineSalesTotal = onlineSalesTotal,
        bonCreatedTotal = bonCreatedTotal,
        bonCashCollectedTotal = bonCashCollectedTotal,
        bonNonCashCollectedTotal = bonNonCashCollectedTotal,
        cashInTotal = cashInTotal,
        cashOutTotal = cashOutTotal,
        transactionCount = transactionCount,
        notes = notes,
        status = status,
        deviceTag = deviceTag,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_shift_cash_movements")
data class LocalShiftCashMovementRow(
    @PrimaryKey val id: String,
    val userId: String,
    val shiftId: String,
    val dateKey: String,
    val monthKey: String,
    val type: String,
    val category: String,
    val amount: Long,
    val notes: String,
    val staffId: String,
    val staffName: String,
    val shiftNumber: Int,
    val recordedAtMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = ShiftCashMovementEntity(
        id = id,
        shiftId = shiftId,
        dateKey = dateKey,
        monthKey = monthKey,
        type = type,
        category = category,
        amount = amount,
        notes = notes,
        staffId = staffId,
        staffName = staffName,
        shiftNumber = shiftNumber,
        recordedAtMillis = recordedAtMillis,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_pos_transactions")
data class LocalPosTransactionRow(
    @PrimaryKey val id: String,
    val userId: String,
    val receiptNo: String,
    val dateKey: String,
    val monthKey: String,
    val shiftId: String,
    val shiftNumber: Int,
    val cashierId: String,
    val cashierName: String,
    val customerName: String,
    val subtotal: Long,
    val discountLabel: String,
    val discountAmount: Long,
    val total: Long,
    val hppTotal: Long,
    val hppIncomplete: Boolean,
    val grossProfit: Long,
    val status: String,
    val primaryMethod: String,
    val onlinePlatform: String,
    val onlineCommission: Long,
    val paidAmount: Long,
    val remainingBon: Long,
    val cashTendered: Long,
    val cashChange: Long,
    val itemsJson: String,
    val paymentsJson: String,
    val voidReason: String,
    val voidedBy: String,
    val voidedAtMillis: Long?,
    val createdAtMillis: Long,
    val deviceTag: String,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = PosTransactionEntity(
        id = id,
        receiptNo = receiptNo,
        dateKey = dateKey,
        monthKey = monthKey,
        shiftId = shiftId,
        shiftNumber = shiftNumber,
        cashierId = cashierId,
        cashierName = cashierName,
        customerName = customerName,
        subtotal = subtotal,
        discountLabel = discountLabel,
        discountAmount = discountAmount,
        total = total,
        hppTotal = hppTotal,
        hppIncomplete = hppIncomplete,
        grossProfit = grossProfit,
        status = status,
        primaryMethod = primaryMethod,
        onlinePlatform = onlinePlatform,
        onlineCommission = onlineCommission,
        paidAmount = paidAmount,
        remainingBon = remainingBon,
        cashTendered = cashTendered,
        cashChange = cashChange,
        itemsJson = itemsJson,
        paymentsJson = paymentsJson,
        voidReason = voidReason,
        voidedBy = voidedBy,
        voidedAtMillis = voidedAtMillis,
        createdAtMillis = createdAtMillis,
        deviceTag = deviceTag,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_stock_mutations")
data class LocalStockMutationRow(
    @PrimaryKey val id: String,
    val userId: String,
    val ingredientId: String,
    val ingredientName: String,
    val unit: String,
    val type: String,
    val qtyDelta: Double,
    val stockBefore: Double,
    val stockAfter: Double,
    val unitCostSnapshot: Double,
    val totalCostValue: Long,
    val supplierName: String,
    val referenceId: String,
    val notes: String,
    val actorName: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = StockMutationEntity(
        id = id,
        ingredientId = ingredientId,
        ingredientName = ingredientName,
        unit = unit,
        type = type,
        qtyDelta = qtyDelta,
        stockBefore = stockBefore,
        stockAfter = stockAfter,
        unitCostSnapshot = unitCostSnapshot,
        totalCostValue = totalCostValue,
        supplierName = supplierName,
        referenceId = referenceId,
        notes = notes,
        actorName = actorName,
        createdAtMillis = createdAtMillis,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(tableName = "local_pos_settings")
data class LocalStorePosSettingsRow(
    @PrimaryKey val compositeId: String,
    val userId: String,
    val id: String,
    val managementPinHash: String,
    val blockOutOfStock: Boolean,
    val maxCashierDiscountPercent: Double,
    val shift12Allowance: Long,
    val shift3Allowance: Long,
    val gofoodCommissionPct: Double,
    val grabfoodCommissionPct: Double,
    val shopeefoodCommissionPct: Double,
    val discountPresetsJson: String,
    val receiptHeader: String,
    val receiptSubHeader: String,
    val receiptFooter: String,
    val requireSoBeforeCloseShift: Boolean = false,
    val updatedBy: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = StorePosSettingsEntity(
        id = id,
        managementPinHash = managementPinHash,
        blockOutOfStock = blockOutOfStock,
        maxCashierDiscountPercent = maxCashierDiscountPercent,
        shift12Allowance = shift12Allowance,
        shift3Allowance = shift3Allowance,
        gofoodCommissionPct = gofoodCommissionPct,
        grabfoodCommissionPct = grabfoodCommissionPct,
        shopeefoodCommissionPct = shopeefoodCommissionPct,
        discountPresetsJson = discountPresetsJson,
        receiptHeader = receiptHeader,
        receiptSubHeader = receiptSubHeader,
        receiptFooter = receiptFooter,
        requireSoBeforeCloseShift = requireSoBeforeCloseShift,
        updatedBy = updatedBy,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

fun IngredientEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalIngredientRow(
    id = id,
    userId = userId,
    name = name,
    unit = unit,
    packSizeQty = packSizeQty,
    packPrice = packPrice,
    costPerUnit = costPerUnit,
    stockQty = stockQty,
    minStockQty = minStockQty,
    targetStockQty = targetStockQty,
    cupDose = cupDose,
    category = category,
    active = active,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun MenuRecipeLineEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalMenuRecipeRow(
    id = id,
    userId = userId,
    menuId = menuId,
    menuName = menuName,
    ingredientId = ingredientId,
    ingredientName = ingredientName,
    ingredientUnit = ingredientUnit,
    dosage = dosage,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun ShiftSessionEntity.toLocalRow(workspaceUid: String, pendingSync: Boolean = false) = LocalShiftSessionRow(
    id = id,
    userId = workspaceUid,
    staffId = userId,
    userName = userName,
    userRole = userRole,
    shiftNumber = shiftNumber,
    openedAtMillis = openedAtMillis,
    closedAtMillis = closedAtMillis,
    openingCash = openingCash,
    closingPhysicalCash = closingPhysicalCash,
    expectedCash = expectedCash,
    cashVariance = cashVariance,
    cashSalesTotal = cashSalesTotal,
    qrisSalesTotal = qrisSalesTotal,
    debitSalesTotal = debitSalesTotal,
    onlineSalesTotal = onlineSalesTotal,
    bonCreatedTotal = bonCreatedTotal,
    bonCashCollectedTotal = bonCashCollectedTotal,
    bonNonCashCollectedTotal = bonNonCashCollectedTotal,
    cashInTotal = cashInTotal,
    cashOutTotal = cashOutTotal,
    transactionCount = transactionCount,
    notes = notes,
    status = status,
    deviceTag = deviceTag,
    createdAtMillis = createdAt?.toDate()?.time ?: openedAtMillis,
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun ShiftCashMovementEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalShiftCashMovementRow(
    id = id,
    userId = userId,
    shiftId = shiftId,
    dateKey = dateKey,
    monthKey = monthKey,
    type = type,
    category = category,
    amount = amount,
    notes = notes,
    staffId = staffId,
    staffName = staffName,
    shiftNumber = shiftNumber,
    recordedAtMillis = recordedAtMillis,
    createdAtMillis = createdAt?.toDate()?.time ?: recordedAtMillis,
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun PosTransactionEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalPosTransactionRow(
    id = id,
    userId = userId,
    receiptNo = receiptNo,
    dateKey = dateKey,
    monthKey = monthKey,
    shiftId = shiftId,
    shiftNumber = shiftNumber,
    cashierId = cashierId,
    cashierName = cashierName,
    customerName = customerName,
    subtotal = subtotal,
    discountLabel = discountLabel,
    discountAmount = discountAmount,
    total = total,
    hppTotal = hppTotal,
    hppIncomplete = hppIncomplete,
    grossProfit = grossProfit,
    status = status,
    primaryMethod = primaryMethod,
    onlinePlatform = onlinePlatform,
    onlineCommission = onlineCommission,
    paidAmount = paidAmount,
    remainingBon = remainingBon,
    cashTendered = cashTendered,
    cashChange = cashChange,
    itemsJson = itemsJson,
    paymentsJson = paymentsJson,
    voidReason = voidReason,
    voidedBy = voidedBy,
    voidedAtMillis = voidedAtMillis,
    createdAtMillis = createdAtMillis,
    deviceTag = deviceTag,
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun StockMutationEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalStockMutationRow(
    id = id,
    userId = userId,
    ingredientId = ingredientId,
    ingredientName = ingredientName,
    unit = unit,
    type = type,
    qtyDelta = qtyDelta,
    stockBefore = stockBefore,
    stockAfter = stockAfter,
    unitCostSnapshot = unitCostSnapshot,
    totalCostValue = totalCostValue,
    supplierName = supplierName,
    referenceId = referenceId,
    notes = notes,
    actorName = actorName,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun StorePosSettingsEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalStorePosSettingsRow(
    compositeId = "${userId}_${id}",
    userId = userId,
    id = id,
    managementPinHash = managementPinHash,
    blockOutOfStock = blockOutOfStock,
    maxCashierDiscountPercent = maxCashierDiscountPercent,
    shift12Allowance = shift12Allowance,
    shift3Allowance = shift3Allowance,
    gofoodCommissionPct = gofoodCommissionPct,
    grabfoodCommissionPct = grabfoodCommissionPct,
    shopeefoodCommissionPct = shopeefoodCommissionPct,
    discountPresetsJson = discountPresetsJson,
    receiptHeader = receiptHeader,
    receiptSubHeader = receiptSubHeader,
    receiptFooter = receiptFooter,
    requireSoBeforeCloseShift = requireSoBeforeCloseShift,
    updatedBy = updatedBy,
    createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

@Entity(tableName = "local_ingredient_opnames")
data class LocalIngredientOpnameRow(
    @PrimaryKey val id: String,
    val userId: String,
    val shiftId: String,
    val shiftNumber: Int,
    val dateKey: String,
    val monthKey: String,
    val staffId: String,
    val staffName: String,
    val staffRole: String,
    val totalItems: Int,
    val belowStandardCount: Int,
    val itemsJson: String,
    val notes: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = IngredientStockOpnameRecord(
        id = id,
        shiftId = shiftId,
        shiftNumber = shiftNumber,
        dateKey = dateKey,
        monthKey = monthKey,
        staffId = staffId,
        staffName = staffName,
        staffRole = staffRole,
        totalItems = totalItems,
        belowStandardCount = belowStandardCount,
        itemsJson = itemsJson,
        notes = notes,
        createdAtMillis = createdAtMillis,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

fun IngredientStockOpnameRecord.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalIngredientOpnameRow(
    id = id,
    userId = userId,
    shiftId = shiftId,
    shiftNumber = shiftNumber,
    dateKey = dateKey,
    monthKey = monthKey,
    staffId = staffId,
    staffName = staffName,
    staffRole = staffRole,
    totalItems = totalItems,
    belowStandardCount = belowStandardCount,
    itemsJson = itemsJson,
    notes = notes,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

@Entity(tableName = "local_purchase_requisitions")
data class LocalPurchaseRequisitionRow(
    @PrimaryKey val id: String,
    val userId: String,
    val requestNumber: String,
    val status: String,
    val sourceType: String,
    val sourceSoId: String,
    val sourceSummary: String,
    val reason: String,
    val itemsJson: String,
    val totalEstimatedCost: Long,
    val totalActualCost: Long,
    val createdByStaffId: String,
    val createdByName: String,
    val submittedByStaffId: String,
    val submittedByName: String,
    val submittedAtMillis: Long?,
    val decidedByStaffId: String,
    val decidedByName: String,
    val decidedAtMillis: Long?,
    val decisionNote: String,
    val receivedByStaffId: String,
    val receivedByName: String,
    val receivedAtMillis: Long?,
    val supplierName: String,
    val receiptNotes: String,
    val cashMovementId: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val pendingSync: Boolean = false
) {
    fun toDomain() = PurchaseRequisitionEntity(
        id = id,
        requestNumber = requestNumber,
        status = status,
        sourceType = sourceType,
        sourceSoId = sourceSoId,
        sourceSummary = sourceSummary,
        reason = reason,
        itemsJson = itemsJson,
        totalEstimatedCost = totalEstimatedCost,
        totalActualCost = totalActualCost,
        createdByStaffId = createdByStaffId,
        createdByName = createdByName,
        submittedByStaffId = submittedByStaffId,
        submittedByName = submittedByName,
        submittedAtMillis = submittedAtMillis,
        decidedByStaffId = decidedByStaffId,
        decidedByName = decidedByName,
        decidedAtMillis = decidedAtMillis,
        decisionNote = decisionNote,
        receivedByStaffId = receivedByStaffId,
        receivedByName = receivedByName,
        receivedAtMillis = receivedAtMillis,
        supplierName = supplierName,
        receiptNotes = receiptNotes,
        cashMovementId = cashMovementId,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

fun PurchaseRequisitionEntity.toLocalRow(userId: String, pendingSync: Boolean = false) = LocalPurchaseRequisitionRow(
    id = id,
    userId = userId,
    requestNumber = requestNumber,
    status = status,
    sourceType = sourceType,
    sourceSoId = sourceSoId,
    sourceSummary = sourceSummary,
    reason = reason,
    itemsJson = itemsJson,
    totalEstimatedCost = totalEstimatedCost,
    totalActualCost = totalActualCost,
    createdByStaffId = createdByStaffId,
    createdByName = createdByName,
    submittedByStaffId = submittedByStaffId,
    submittedByName = submittedByName,
    submittedAtMillis = submittedAtMillis,
    decidedByStaffId = decidedByStaffId,
    decidedByName = decidedByName,
    decidedAtMillis = decidedAtMillis,
    decisionNote = decisionNote,
    receivedByStaffId = receivedByStaffId,
    receivedByName = receivedByName,
    receivedAtMillis = receivedAtMillis,
    supplierName = supplierName,
    receiptNotes = receiptNotes,
    cashMovementId = cashMovementId,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
    pendingSync = pendingSync
)
