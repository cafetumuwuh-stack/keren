package com.example.data.backup

import com.example.data.model.AuditLogEntity
import com.example.data.model.DailyCashLedgerEntity
import com.example.data.model.DailyMenuSaleEntity
import com.example.data.model.IngredientEntity
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuRecipeLineEntity
import com.example.data.model.MonthlyFinanceInputEntity
import com.example.data.model.PosTransactionEntity
import com.example.data.model.ProcurementOrderEntity
import com.example.data.model.ProductEntity
import com.example.data.model.RevenueCenterEntity
import com.example.data.model.SaleTransactionEntity
import com.example.data.model.ShiftCashMovementEntity
import com.example.data.model.ShiftSessionEntity
import com.example.data.model.StaffAccountEntity
import com.example.data.model.StockMutationEntity
import com.example.data.model.StockOpnameEntity
import com.example.data.model.StorePosSettingsEntity
import com.google.firebase.Timestamp
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.InputStream
import java.io.OutputStream
import java.util.Date

data class BackupProductDto(
    val id: String,
    val sku: String,
    val name: String,
    val category: String,
    val unit: String,
    val sellPrice: Long,
    val costPrice: Long,
    val stock: Int,
    val minStock: Int,
    val warehouseRack: String,
    val revenueCenter: String = "Bar",
    val unitVolumeMl: Int = 0,
    val cupDoseMl: Int = 0,
    val billingMode: String = "UNIT"
) {
    fun toDomain(): ProductEntity = ProductEntity(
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
        billingMode = billingMode
    )
}

data class BackupSaleDto(
    val id: String,
    val invoiceNo: String,
    val cashierId: String,
    val cashierName: String,
    val customerName: String,
    val paymentMethod: String,
    val revenueCenter: String = "Bar",
    val shift: Int = 1,
    val source: String = "BACKUP",
    val totalAmount: Long,
    val totalCost: Long,
    val itemCount: Int,
    val itemsSummary: String,
    val createdAtMillis: Long
) {
    fun toDomain(): SaleTransactionEntity {
        val ts = Timestamp(Date(createdAtMillis))
        return SaleTransactionEntity(
            id = id,
            invoiceNo = invoiceNo,
            cashierId = cashierId,
            cashierName = cashierName,
            customerName = customerName,
            paymentMethod = paymentMethod,
            revenueCenter = revenueCenter,
            shift = shift.coerceIn(1, 3),
            source = source,
            totalAmount = totalAmount,
            totalCost = totalCost,
            itemCount = itemCount.coerceAtLeast(1),
            itemsSummary = itemsSummary,
            createdAt = ts,
            updatedAt = ts
        )
    }
}

data class BackupProcurementDto(
    val id: String,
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
    val updatedAtMillis: Long
) {
    fun toDomain(): ProcurementOrderEntity {
        val ts = Timestamp(Date(updatedAtMillis))
        return ProcurementOrderEntity(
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
            createdAt = ts,
            updatedAt = ts
        )
    }
}

data class BackupOpnameDto(
    val id: String,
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
    val createdAtMillis: Long
) {
    fun toDomain(): StockOpnameEntity {
        val ts = Timestamp(Date(createdAtMillis))
        return StockOpnameEntity(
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
            createdAt = ts,
            updatedAt = ts
        )
    }
}

data class BackupRevenueCenterDto(
    val id: String,
    val name: String,
    val type: String,
    val locationNote: String,
    val active: Boolean
) {
    fun toDomain(): RevenueCenterEntity = RevenueCenterEntity(
        id = id,
        name = name,
        type = type,
        locationNote = locationNote,
        active = active
    )
}

data class BackupMasterMenuDto(
    val id: String,
    val name: String,
    val segment: String,
    val price: Long,
    val active: Boolean = true,
    val businessUnit: String = "",
    val posCategory: String = "",
    val manualHpp: Long = 0L,
    val everSold: Boolean = false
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
        everSold = everSold
    )
}

data class BackupDailyMenuSaleDto(
    val id: String,
    val dateKey: String,
    val monthKey: String,
    val menuName: String,
    val segment: String,
    val unitPrice: Long,
    val cashQty: Int,
    val qrisQty: Int,
    val cashierId: String,
    val cashierName: String,
    val createdAtMillis: Long
) {
    fun toDomain(): DailyMenuSaleEntity {
        val ts = Timestamp(Date(createdAtMillis))
        return DailyMenuSaleEntity(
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
            createdAt = ts,
            updatedAt = ts
        )
    }
}

data class BackupDailyCashLedgerDto(
    val id: String,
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
    val notes: String = "",
    val recordedBy: String = "MGR01"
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
        recordedBy = recordedBy
    )
}

data class BackupMonthlyFinanceDto(
    val id: String,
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
    val updatedBy: String = "MGR01"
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
        updatedBy = updatedBy
    )
}

data class BackupIngredientDto(
    val id: String,
    val name: String,
    val unit: String,
    val packSizeQty: Double,
    val packPrice: Long,
    val costPerUnit: Double,
    val stockQty: Double,
    val minStockQty: Double,
    val cupDose: Double,
    val category: String = "Bahan Bar",
    val active: Boolean = true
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
        cupDose = cupDose,
        category = category,
        active = active
    )
}

data class BackupMenuRecipeDto(
    val id: String,
    val menuId: String,
    val menuName: String,
    val ingredientId: String,
    val ingredientName: String,
    val ingredientUnit: String,
    val dosage: Double
) {
    fun toDomain() = MenuRecipeLineEntity(
        id = id,
        menuId = menuId,
        menuName = menuName,
        ingredientId = ingredientId,
        ingredientName = ingredientName,
        ingredientUnit = ingredientUnit,
        dosage = dosage
    )
}

data class BackupShiftSessionDto(
    val id: String,
    val userId: String,
    val userName: String,
    val userRole: String,
    val shiftNumber: Int,
    val openedAtMillis: Long,
    val closedAtMillis: Long? = null,
    val openingCash: Long,
    val closingPhysicalCash: Long? = null,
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
    val deviceTag: String = ""
) {
    fun toDomain() = ShiftSessionEntity(
        id = id,
        userId = userId,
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
        deviceTag = deviceTag
    )
}

data class BackupShiftCashMovementDto(
    val id: String,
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
    val recordedAtMillis: Long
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
        recordedAtMillis = recordedAtMillis
    )
}

data class BackupPosTransactionDto(
    val id: String,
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
    val voidReason: String = "",
    val voidedBy: String = "",
    val voidedAtMillis: Long? = null,
    val createdAtMillis: Long,
    val deviceTag: String = ""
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
        deviceTag = deviceTag
    )
}

data class BackupStockMutationDto(
    val id: String,
    val ingredientId: String,
    val ingredientName: String,
    val unit: String,
    val type: String,
    val qtyDelta: Double,
    val stockBefore: Double,
    val stockAfter: Double,
    val unitCostSnapshot: Double,
    val totalCostValue: Long,
    val supplierName: String = "",
    val referenceId: String = "",
    val notes: String = "",
    val actorName: String = "",
    val createdAtMillis: Long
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
        createdAtMillis = createdAtMillis
    )
}

data class BackupPosSettingsDto(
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
    val updatedBy: String = ""
) {
    fun toDomain() = StorePosSettingsEntity(
        id = "pos_settings",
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
        updatedBy = updatedBy
    )
}

data class BackupPayload(
    val app: String = "NiagaFlow-Tumuwuh",
    val version: Int = 4,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val products: List<BackupProductDto> = emptyList(),
    val sales: List<BackupSaleDto> = emptyList(),
    val procurements: List<BackupProcurementDto> = emptyList(),
    val opnames: List<BackupOpnameDto> = emptyList(),
    val revenueCenters: List<BackupRevenueCenterDto> = emptyList(),
    val masterMenu: List<BackupMasterMenuDto> = emptyList(),
    val dailyMenuSales: List<BackupDailyMenuSaleDto> = emptyList(),
    val dailyCashLedgers: List<BackupDailyCashLedgerDto> = emptyList(),
    val monthlyFinanceInputs: List<BackupMonthlyFinanceDto> = emptyList(),
    val ingredients: List<BackupIngredientDto> = emptyList(),
    val menuRecipes: List<BackupMenuRecipeDto> = emptyList(),
    val shiftSessions: List<BackupShiftSessionDto> = emptyList(),
    val shiftCashMovements: List<BackupShiftCashMovementDto> = emptyList(),
    val posTransactions: List<BackupPosTransactionDto> = emptyList(),
    val stockMutations: List<BackupStockMutationDto> = emptyList(),
    val posSettings: BackupPosSettingsDto? = null,
    val staffDirectoryCount: Int = 0,
    val auditCount: Int = 0
)

object BackupJsonEngine {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(BackupPayload::class.java).indent("  ")

    fun writeBackupJson(
        outputStream: OutputStream,
        products: List<ProductEntity>,
        sales: List<SaleTransactionEntity>,
        procurements: List<ProcurementOrderEntity>,
        opnames: List<StockOpnameEntity>,
        revenueCenters: List<RevenueCenterEntity>,
        staffAccounts: List<StaffAccountEntity>,
        auditLogs: List<AuditLogEntity>,
        masterMenu: List<MasterMenuItemEntity> = emptyList(),
        dailyMenuSales: List<DailyMenuSaleEntity> = emptyList(),
        dailyCashLedgers: List<DailyCashLedgerEntity> = emptyList(),
        monthlyFinanceInputs: List<MonthlyFinanceInputEntity> = emptyList(),
        ingredients: List<IngredientEntity> = emptyList(),
        menuRecipes: List<MenuRecipeLineEntity> = emptyList(),
        shiftSessions: List<ShiftSessionEntity> = emptyList(),
        shiftCashMovements: List<ShiftCashMovementEntity> = emptyList(),
        posTransactions: List<PosTransactionEntity> = emptyList(),
        stockMutations: List<StockMutationEntity> = emptyList(),
        posSettings: StorePosSettingsEntity? = null
    ) {
        val payload = BackupPayload(
            products = products.map {
                BackupProductDto(
                    id = it.id,
                    sku = it.sku,
                    name = it.name,
                    category = it.category,
                    unit = it.unit,
                    sellPrice = it.sellPrice,
                    costPrice = it.costPrice,
                    stock = it.stock,
                    minStock = it.minStock,
                    warehouseRack = it.warehouseRack,
                    revenueCenter = it.revenueCenter,
                    unitVolumeMl = it.unitVolumeMl,
                    cupDoseMl = it.cupDoseMl,
                    billingMode = it.billingMode
                )
            },
            sales = sales.map {
                BackupSaleDto(
                    id = it.id,
                    invoiceNo = it.invoiceNo,
                    cashierId = it.cashierId,
                    cashierName = it.cashierName,
                    customerName = it.customerName,
                    paymentMethod = it.paymentMethod,
                    revenueCenter = it.revenueCenter,
                    shift = it.shift,
                    source = it.source,
                    totalAmount = it.totalAmount,
                    totalCost = it.totalCost,
                    itemCount = it.itemCount,
                    itemsSummary = it.itemsSummary,
                    createdAtMillis = it.createdAtMillis
                )
            },
            procurements = procurements.map {
                BackupProcurementDto(
                    id = it.id,
                    poNumber = it.poNumber,
                    supplierName = it.supplierName,
                    productId = it.productId,
                    productName = it.productName,
                    sku = it.sku,
                    quantity = it.quantity,
                    unitCost = it.unitCost,
                    totalCost = it.totalCost,
                    status = it.status,
                    requestedBy = it.requestedBy,
                    approvedBy = it.approvedBy,
                    shippingTracking = it.shippingTracking,
                    notes = it.notes,
                    updatedAtMillis = it.updatedAtMillis
                )
            },
            opnames = opnames.map {
                BackupOpnameDto(
                    id = it.id,
                    productId = it.productId,
                    sku = it.sku,
                    productName = it.productName,
                    unit = it.unit,
                    systemStock = it.systemStock,
                    physicalStock = it.physicalStock,
                    variance = it.variance,
                    unitCost = it.unitCost,
                    varianceValue = it.varianceValue,
                    adjustmentApplied = it.adjustmentApplied,
                    notes = it.notes,
                    performedBy = it.performedBy,
                    createdAtMillis = it.createdAtMillis
                )
            },
            revenueCenters = revenueCenters.map {
                BackupRevenueCenterDto(
                    id = it.id,
                    name = it.name,
                    type = it.type,
                    locationNote = it.locationNote,
                    active = it.active
                )
            },
            masterMenu = masterMenu.map {
                BackupMasterMenuDto(
                    id = it.id,
                    name = it.name,
                    segment = it.segment,
                    price = it.price,
                    active = it.active,
                    businessUnit = it.businessUnit,
                    posCategory = it.posCategory,
                    manualHpp = it.manualHpp,
                    everSold = it.everSold
                )
            },
            dailyMenuSales = dailyMenuSales.map {
                BackupDailyMenuSaleDto(
                    id = it.id,
                    dateKey = it.dateKey,
                    monthKey = it.monthKey,
                    menuName = it.menuName,
                    segment = it.segment,
                    unitPrice = it.unitPrice,
                    cashQty = it.cashQty,
                    qrisQty = it.qrisQty,
                    cashierId = it.cashierId,
                    cashierName = it.cashierName,
                    createdAtMillis = it.createdAtMillis
                )
            },
            dailyCashLedgers = dailyCashLedgers.map {
                BackupDailyCashLedgerDto(
                    id = it.id,
                    dateKey = it.dateKey,
                    monthKey = it.monthKey,
                    onlineAmount = it.onlineAmount,
                    minumanCash = it.minumanCash,
                    minumanBank = it.minumanBank,
                    billiardCash = it.billiardCash,
                    billiardBank = it.billiardBank,
                    gorCash = it.gorCash,
                    gorBank = it.gorBank,
                    debitTotal = it.debitTotal,
                    expenseFee = it.expenseFee,
                    expenseBahan = it.expenseBahan,
                    expenseLainnya = it.expenseLainnya,
                    notes = it.notes,
                    recordedBy = it.recordedBy
                )
            },
            monthlyFinanceInputs = monthlyFinanceInputs.map {
                BackupMonthlyFinanceDto(
                    id = it.id,
                    monthKey = it.monthKey,
                    gajiInsentif = it.gajiInsentif,
                    sewa = it.sewa,
                    listrikAirInternet = it.listrikAirInternet,
                    pemasaranPromosi = it.pemasaranPromosi,
                    perawatanPerlengkapan = it.perawatanPerlengkapan,
                    biayaOperasionalLain = it.biayaOperasionalLain,
                    penyesuaianBilliardManual = it.penyesuaianBilliardManual,
                    penyusutanAset = it.penyusutanAset,
                    pajakPersen = it.pajakPersen,
                    perubahanModalKerja = it.perubahanModalKerja,
                    capex = it.capex,
                    bagiHasilPersen = it.bagiHasilPersen,
                    updatedBy = it.updatedBy
                )
            },
            ingredients = ingredients.map {
                BackupIngredientDto(
                    id = it.id,
                    name = it.name,
                    unit = it.unit,
                    packSizeQty = it.packSizeQty,
                    packPrice = it.packPrice,
                    costPerUnit = it.costPerUnit,
                    stockQty = it.stockQty,
                    minStockQty = it.minStockQty,
                    cupDose = it.cupDose,
                    category = it.category,
                    active = it.active
                )
            },
            menuRecipes = menuRecipes.map {
                BackupMenuRecipeDto(
                    id = it.id,
                    menuId = it.menuId,
                    menuName = it.menuName,
                    ingredientId = it.ingredientId,
                    ingredientName = it.ingredientName,
                    ingredientUnit = it.ingredientUnit,
                    dosage = it.dosage
                )
            },
            shiftSessions = shiftSessions.map {
                BackupShiftSessionDto(
                    id = it.id,
                    userId = it.userId,
                    userName = it.userName,
                    userRole = it.userRole,
                    shiftNumber = it.shiftNumber,
                    openedAtMillis = it.openedAtMillis,
                    closedAtMillis = it.closedAtMillis,
                    openingCash = it.openingCash,
                    closingPhysicalCash = it.closingPhysicalCash,
                    expectedCash = it.expectedCash,
                    cashVariance = it.cashVariance,
                    cashSalesTotal = it.cashSalesTotal,
                    qrisSalesTotal = it.qrisSalesTotal,
                    debitSalesTotal = it.debitSalesTotal,
                    onlineSalesTotal = it.onlineSalesTotal,
                    bonCreatedTotal = it.bonCreatedTotal,
                    bonCashCollectedTotal = it.bonCashCollectedTotal,
                    bonNonCashCollectedTotal = it.bonNonCashCollectedTotal,
                    cashInTotal = it.cashInTotal,
                    cashOutTotal = it.cashOutTotal,
                    transactionCount = it.transactionCount,
                    notes = it.notes,
                    status = it.status,
                    deviceTag = it.deviceTag
                )
            },
            shiftCashMovements = shiftCashMovements.map {
                BackupShiftCashMovementDto(
                    id = it.id,
                    shiftId = it.shiftId,
                    dateKey = it.dateKey,
                    monthKey = it.monthKey,
                    type = it.type,
                    category = it.category,
                    amount = it.amount,
                    notes = it.notes,
                    staffId = it.staffId,
                    staffName = it.staffName,
                    shiftNumber = it.shiftNumber,
                    recordedAtMillis = it.recordedAtMillis
                )
            },
            posTransactions = posTransactions.map {
                BackupPosTransactionDto(
                    id = it.id,
                    receiptNo = it.receiptNo,
                    dateKey = it.dateKey,
                    monthKey = it.monthKey,
                    shiftId = it.shiftId,
                    shiftNumber = it.shiftNumber,
                    cashierId = it.cashierId,
                    cashierName = it.cashierName,
                    customerName = it.customerName,
                    subtotal = it.subtotal,
                    discountLabel = it.discountLabel,
                    discountAmount = it.discountAmount,
                    total = it.total,
                    hppTotal = it.hppTotal,
                    hppIncomplete = it.hppIncomplete,
                    grossProfit = it.grossProfit,
                    status = it.status,
                    primaryMethod = it.primaryMethod,
                    onlinePlatform = it.onlinePlatform,
                    onlineCommission = it.onlineCommission,
                    paidAmount = it.paidAmount,
                    remainingBon = it.remainingBon,
                    cashTendered = it.cashTendered,
                    cashChange = it.cashChange,
                    itemsJson = it.itemsJson,
                    paymentsJson = it.paymentsJson,
                    voidReason = it.voidReason,
                    voidedBy = it.voidedBy,
                    voidedAtMillis = it.voidedAtMillis,
                    createdAtMillis = it.createdAtMillis,
                    deviceTag = it.deviceTag
                )
            },
            stockMutations = stockMutations.map {
                BackupStockMutationDto(
                    id = it.id,
                    ingredientId = it.ingredientId,
                    ingredientName = it.ingredientName,
                    unit = it.unit,
                    type = it.type,
                    qtyDelta = it.qtyDelta,
                    stockBefore = it.stockBefore,
                    stockAfter = it.stockAfter,
                    unitCostSnapshot = it.unitCostSnapshot,
                    totalCostValue = it.totalCostValue,
                    supplierName = it.supplierName,
                    referenceId = it.referenceId,
                    notes = it.notes,
                    actorName = it.actorName,
                    createdAtMillis = it.createdAtMillis
                )
            },
            posSettings = posSettings?.let {
                BackupPosSettingsDto(
                    managementPinHash = it.managementPinHash,
                    blockOutOfStock = it.blockOutOfStock,
                    maxCashierDiscountPercent = it.maxCashierDiscountPercent,
                    shift12Allowance = it.shift12Allowance,
                    shift3Allowance = it.shift3Allowance,
                    gofoodCommissionPct = it.gofoodCommissionPct,
                    grabfoodCommissionPct = it.grabfoodCommissionPct,
                    shopeefoodCommissionPct = it.shopeefoodCommissionPct,
                    discountPresetsJson = it.discountPresetsJson,
                    receiptHeader = it.receiptHeader,
                    receiptSubHeader = it.receiptSubHeader,
                    receiptFooter = it.receiptFooter,
                    updatedBy = it.updatedBy
                )
            },
            staffDirectoryCount = staffAccounts.size,
            auditCount = auditLogs.size
        )

        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(adapter.toJson(payload))
        }
    }

    fun parseBackupJson(inputStream: InputStream): BackupPayload {
        val text = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return adapter.fromJson(text) ?: error("Format file backup JSON tidak valid.")
    }
}
