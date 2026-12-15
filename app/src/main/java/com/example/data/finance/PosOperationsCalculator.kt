package com.example.data.finance

import com.example.data.model.BusinessUnit
import com.example.data.model.CashMovementType
import com.example.data.model.DailyCashLedgerEntity
import com.example.data.model.DiscountPresetEntity
import com.example.data.model.IngredientEntity
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuRecipeLineEntity
import com.example.data.model.PosCartLine
import com.example.data.model.PosManagementSummary
import com.example.data.model.PosMenuStockAvailability
import com.example.data.model.PosOrderStatus
import com.example.data.model.PosPaymentMethod
import com.example.data.model.PosPaymentRecord
import com.example.data.model.PosTransactionEntity
import com.example.data.model.PosTransactionItem
import com.example.data.model.PosUnitDetailSummary
import com.example.data.model.PosUnitSummaryRow
import com.example.data.model.PosUnitTopMenuRow
import com.example.data.model.ShiftCashMovementEntity
import com.example.data.model.ShiftSalaryRow
import com.example.data.model.ShiftSessionEntity
import com.example.data.model.StorePosSettingsEntity
import com.example.data.model.PosJsonCodec
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong

object PosOperationsCalculator {

    fun encodeItemsJson(items: List<PosTransactionItem>): String = PosJsonCodec.encodeItems(items)

    fun encodePaymentsJson(payments: List<PosPaymentRecord>): String = PosJsonCodec.encodePayments(payments)

    fun computeMenuUnitHpp(
        menu: MasterMenuItemEntity,
        recipesByMenuId: Map<String, List<MenuRecipeLineEntity>>,
        ingredientsById: Map<String, IngredientEntity>
    ): Pair<Double, Boolean> {
        val unit = BusinessUnit.fromRaw(menu.resolvedBusinessUnit())
        if (unit != BusinessUnit.BAR) {
            return menu.manualHpp.toDouble() to false
        }
        val recipeLines = recipesByMenuId[menu.id].orEmpty().filter { it.dosage > 0.0 }
        if (recipeLines.isEmpty()) {
            return if (menu.manualHpp > 0L) menu.manualHpp.toDouble() to false else 0.0 to true
        }
        var totalCost = 0.0
        var missing = false
        for (line in recipeLines) {
            val ing = ingredientsById[line.ingredientId]
            if (ing == null || ing.costPerUnit <= 0.0) {
                missing = true
            } else {
                totalCost += line.dosage * ing.costPerUnit
            }
        }
        return totalCost to missing
    }

    fun evaluateMenuStockAvailability(
        menu: MasterMenuItemEntity,
        recipesByMenuId: Map<String, List<MenuRecipeLineEntity>>,
        ingredientsById: Map<String, IngredientEntity>
    ): PosMenuStockAvailability {
        val unit = BusinessUnit.fromRaw(menu.resolvedBusinessUnit())
        if (unit != BusinessUnit.BAR) {
            return PosMenuStockAvailability(isOutOfStock = false, isLowStock = false, estimatedMaxPortions = null)
        }
        val recipeLines = recipesByMenuId[menu.id].orEmpty().filter { it.dosage > 0.0 }
        if (recipeLines.isEmpty()) {
            return PosMenuStockAvailability(isOutOfStock = false, isLowStock = false, estimatedMaxPortions = null)
        }
        var minPortions = Int.MAX_VALUE
        var lowFlag = false
        var limitingName: String? = null
        for (line in recipeLines) {
            val ing = ingredientsById[line.ingredientId] ?: continue
            val portions = floor(ing.stockQty / line.dosage).toInt().coerceAtLeast(0)
            if (portions < minPortions) {
                minPortions = portions
                limitingName = ing.name
            }
            if (ing.isLowStock || portions in 1..10) {
                lowFlag = true
            }
        }
        if (minPortions == Int.MAX_VALUE) {
            return PosMenuStockAvailability(false, false, null)
        }
        return PosMenuStockAvailability(
            isOutOfStock = minPortions <= 0,
            isLowStock = minPortions > 0 && lowFlag,
            estimatedMaxPortions = minPortions,
            limitingIngredientName = limitingName
        )
    }

    fun computeWeightedAverageCost(
        currentStockQty: Double,
        currentCostPerUnit: Double,
        addedQty: Double,
        addedTotalPrice: Long
    ): Double {
        if (addedQty <= 0.0) return currentCostPerUnit
        val safeStock = currentStockQty.coerceAtLeast(0.0)
        val totalQty = safeStock + addedQty
        if (totalQty <= 0.0) return 0.0
        val existingValue = safeStock * currentCostPerUnit.coerceAtLeast(0.0)
        val incomingValue = addedTotalPrice.coerceAtLeast(0L).toDouble()
        return (existingValue + incomingValue) / totalQty
    }

    fun computeDiscountAmount(subtotal: Long, preset: DiscountPresetEntity?): Long {
        if (preset == null || subtotal <= 0L) return 0L
        val raw = if (preset.isPercent) {
            (subtotal.toDouble() * preset.value / 100.0).roundToLong()
        } else {
            preset.value.roundToLong()
        }
        return raw.coerceIn(0L, subtotal)
    }

    fun discountRequiresManagementPin(
        subtotal: Long,
        preset: DiscountPresetEntity?,
        maxCashierDiscountPercent: Double
    ): Boolean {
        if (preset == null || subtotal <= 0L) return false
        if (preset.requiresPin) return true
        val effectivePct = if (preset.isPercent) preset.value else {
            (preset.value / subtotal.toDouble()) * 100.0
        }
        return effectivePct > maxCashierDiscountPercent + 0.0001
    }

    fun buildCartTransactionItems(
        cartLines: List<PosCartLine>,
        recipesByMenuId: Map<String, List<MenuRecipeLineEntity>>,
        ingredientsById: Map<String, IngredientEntity>
    ): List<PosTransactionItem> = cartLines.map { line ->
        val (hppUnit, missing) = computeMenuUnitHpp(line.menuItem, recipesByMenuId, ingredientsById)
        PosTransactionItem(
            menuId = line.menuItem.id,
            menuName = line.menuItem.name,
            businessUnit = line.menuItem.resolvedBusinessUnit(),
            posCategory = line.menuItem.resolvedPosCategory(),
            qty = line.qty,
            unitPrice = line.menuItem.price,
            hppUnit = hppUnit,
            hppMissing = missing,
            note = line.note.trim()
        )
    }

    fun buildQuickCashNominals(total: Long): List<Long> {
        if (total <= 0L) return listOf(50_000L, 100_000L)
        val candidates = linkedSetOf<Long>()
        val round10k = ceil(total / 10_000.0).toLong() * 10_000L
        if (round10k > total) candidates.add(round10k)
        val round50k = ceil(total / 50_000.0).toLong() * 50_000L
        if (round50k > total) candidates.add(round50k)
        if (total < 100_000L) candidates.add(100_000L)
        if (total in 100_001L..199_999L) candidates.add(200_000L)
        return candidates.take(2)
    }

    fun computeUnitBreakdownForTx(
        tx: PosTransactionEntity,
        items: List<PosTransactionItem> = tx.parsedItems()
    ): Map<BusinessUnit, Long> {
        val gross = items.sumOf { it.lineSubtotal }
        if (gross <= 0L) return emptyMap()
        val netTotal = tx.total
        val rawByUnit = items.groupBy { it.businessUnitEnum() }
            .mapValues { (_, list) -> list.sumOf { it.lineSubtotal } }
        if (rawByUnit.size == 1) {
            return mapOf(rawByUnit.keys.first() to netTotal)
        }
        val result = mutableMapOf<BusinessUnit, Long>()
        var allocated = 0L
        val entries = rawByUnit.entries.toList()
        entries.forEachIndexed { index, (unit, rawAmt) ->
            val part = if (index == entries.lastIndex) {
                (netTotal - allocated).coerceAtLeast(0L)
            } else {
                ((netTotal.toDouble() * rawAmt.toDouble()) / gross.toDouble()).roundToLong()
            }
            allocated += part
            result[unit] = part
        }
        return result
    }

    fun computePosManagementSummary(
        periodLabel: String,
        transactions: List<PosTransactionEntity>,
        previousPeriodTransactions: List<PosTransactionEntity>,
        cashMovements: List<ShiftCashMovementEntity>,
        shiftSessions: List<ShiftSessionEntity>,
        settings: StorePosSettingsEntity,
        fallbackLedgers: List<DailyCashLedgerEntity> = emptyList(),
        unitFilter: BusinessUnit? = null
    ): PosManagementSummary {
        val activeTxs = transactions.filter { it.statusEnum() != PosOrderStatus.VOID }
        val voidTxs = transactions.filter { it.statusEnum() == PosOrderStatus.VOID }

        val unitAccum = BusinessUnit.entries.associateWith {
            MutableUnitAccum(it)
        }.toMutableMap()

        val menuStats = mutableMapOf<Pair<String, BusinessUnit>, MutableMenuStat>()
        var hppIncompleteCount = 0
        var openBonCount = 0
        var openBonTotal = 0L

        for (tx in activeTxs) {
            val items = tx.parsedItems()
            if (tx.hppIncomplete || items.any { it.hppMissing }) {
                hppIncompleteCount++
            }
            if (tx.statusEnum() == PosOrderStatus.BON && tx.remainingBon > 0L) {
                openBonCount++
                openBonTotal += tx.remainingBon
            }
            val unitShares = computeUnitBreakdownForTx(tx, items)
            val payments = tx.parsedPayments()
            val paidSum = payments.sumOf { it.amount }.coerceAtLeast(tx.paidAmount)
            val unpaid = (tx.total - paidSum).coerceAtLeast(0L)

            val paidRatio = if (tx.total > 0L) paidSum.toDouble() / tx.total.toDouble() else 0.0
            val cashPaid = payments.filter { it.method == PosPaymentMethod.CASH.name }.sumOf { it.amount }
            val qrisPaid = payments.filter { it.method == PosPaymentMethod.QRIS.name }.sumOf { it.amount }
            val debitPaid = payments.filter { it.method == PosPaymentMethod.DEBIT.name }.sumOf { it.amount }
            val onlinePaid = payments.filter { it.method == PosPaymentMethod.ONLINE.name }.sumOf { it.amount }

            val sumMethods = (cashPaid + qrisPaid + debitPaid + onlinePaid).coerceAtLeast(1L)

            for ((unit, unitSales) in unitShares) {
                val acc = unitAccum.getValue(unit)
                acc.totalSales += unitSales
                val unitHpp = items.filter { it.businessUnitEnum() == unit }.sumOf { it.lineHppTotal }
                acc.hppTotal += unitHpp

                val shareRatio = if (tx.total > 0L) unitSales.toDouble() / tx.total.toDouble() else 0.0
                if (unpaid > 0L) {
                    acc.bonUnpaidAmount += (unpaid.toDouble() * shareRatio).roundToLong()
                }
                if (paidSum > 0L) {
                    val paidForUnit = (tx.total.toDouble() * paidRatio * shareRatio).roundToLong()
                    acc.cashAmount += (paidForUnit.toDouble() * (cashPaid.toDouble() / sumMethods)).roundToLong()
                    acc.qrisAmount += (paidForUnit.toDouble() * (qrisPaid.toDouble() / sumMethods)).roundToLong()
                    acc.debitAmount += (paidForUnit.toDouble() * (debitPaid.toDouble() / sumMethods)).roundToLong()
                    acc.onlineAmount += (paidForUnit.toDouble() * (onlinePaid.toDouble() / sumMethods)).roundToLong()
                }
            }

            // Item stats
            val txGross = items.sumOf { it.lineSubtotal }.coerceAtLeast(1L)
            for (item in items) {
                val unit = item.businessUnitEnum()
                val key = item.menuName to unit
                val stat = menuStats.getOrPut(key) { MutableMenuStat(item.menuName, unit) }
                stat.qty += item.qty
                val netLine = ((item.lineSubtotal.toDouble() / txGross.toDouble()) * tx.total.toDouble()).roundToLong()
                stat.revenue += netLine
                stat.hpp += item.lineHppTotal
            }
        }

        // If no POS transactions exist in this period yet, fallback gracefully to DailyCashLedgerEntity (migration continuity)
        if (activeTxs.isEmpty() && fallbackLedgers.isNotEmpty()) {
            for (l in fallbackLedgers) {
                unitAccum.getValue(BusinessUnit.BAR).apply {
                    cashAmount += l.minumanCash
                    qrisAmount += l.minumanBank
                    onlineAmount += l.onlineAmount
                    totalSales += l.barTotal
                }
                unitAccum.getValue(BusinessUnit.BILLIARD).apply {
                    cashAmount += l.billiardCash
                    qrisAmount += l.billiardBank
                    totalSales += l.billiardTotal
                }
                unitAccum.getValue(BusinessUnit.GOR).apply {
                    cashAmount += l.gorCash
                    qrisAmount += l.gorBank
                    totalSales += l.gorTotal
                }
            }
        }

        val unitRowsBase = BusinessUnit.entries.map { unit ->
            val a = unitAccum.getValue(unit)
            val gp = a.totalSales - a.hppTotal
            val margin = if (a.totalSales > 0L) (gp.toDouble() / a.totalSales.toDouble()) * 100.0 else 0.0
            PosUnitSummaryRow(
                unit = unit,
                label = unit.label,
                cashAmount = a.cashAmount,
                qrisAmount = a.qrisAmount,
                debitAmount = a.debitAmount,
                onlineAmount = a.onlineAmount,
                bonUnpaidAmount = a.bonUnpaidAmount,
                totalSales = a.totalSales,
                hppTotal = a.hppTotal,
                grossProfit = gp,
                grossMarginPercent = margin
            )
        }

        val filteredUnitRows = if (unitFilter == null) unitRowsBase else unitRowsBase.filter { it.unit == unitFilter }
        val totalSalesSum = filteredUnitRows.sumOf { it.totalSales }
        val totalHppSum = filteredUnitRows.sumOf { it.hppTotal }
        val totalGpSum = totalSalesSum - totalHppSum
        val totalMargin = if (totalSalesSum > 0L) (totalGpSum.toDouble() / totalSalesSum.toDouble()) * 100.0 else 0.0
        val totalRow = PosUnitSummaryRow(
            unit = null,
            label = "Total",
            cashAmount = filteredUnitRows.sumOf { it.cashAmount },
            qrisAmount = filteredUnitRows.sumOf { it.qrisAmount },
            debitAmount = filteredUnitRows.sumOf { it.debitAmount },
            onlineAmount = filteredUnitRows.sumOf { it.onlineAmount },
            bonUnpaidAmount = filteredUnitRows.sumOf { it.bonUnpaidAmount },
            totalSales = totalSalesSum,
            hppTotal = totalHppSum,
            grossProfit = totalGpSum,
            grossMarginPercent = totalMargin
        )

        val grossSales = if (unitFilter == null) {
            if (activeTxs.isNotEmpty()) activeTxs.sumOf { it.subtotal } else totalSalesSum
        } else totalSalesSum
        val discountTotal = if (unitFilter == null) activeTxs.sumOf { it.discountAmount } else 0L
        val cashOutTotal = if (cashMovements.isNotEmpty()) {
            cashMovements.filter { it.typeEnum() == CashMovementType.KELUAR }.sumOf { it.amount }
        } else {
            fallbackLedgers.sumOf { it.totalPengeluaranHarian }
        }
        val cashInTotal = cashMovements.filter { it.typeEnum() == CashMovementType.MASUK }.sumOf { it.amount }

        val prevTotalSales = previousPeriodTransactions
            .filter { it.statusEnum() != PosOrderStatus.VOID }
            .sumOf { tx ->
                if (unitFilter == null) tx.total
                else computeUnitBreakdownForTx(tx)[unitFilter] ?: 0L
            }
        val growthPct = FinancialRecapCalculator.computeGrowth(totalSalesSum.toDouble(), prevTotalSales.toDouble())

        val topMenus = menuStats.values
            .filter { unitFilter == null || it.unit == unitFilter }
            .sortedByDescending { it.revenue }
            .map {
                val gp = it.revenue - it.hpp
                val margin = if (it.revenue > 0L) (gp.toDouble() / it.revenue.toDouble()) * 100.0 else 0.0
                PosUnitTopMenuRow(
                    menuName = it.menuName,
                    unit = it.unit,
                    qty = it.qty,
                    revenue = it.revenue,
                    hpp = it.hpp,
                    grossProfit = gp,
                    marginPercent = margin
                )
            }

        val salaryByStaff = shiftSessions.groupBy { it.userId.ifBlank { it.userName } }
            .map { (staffKey, list) ->
                val s1 = list.count { it.shiftNumber == 1 }
                val s2 = list.count { it.shiftNumber == 2 }
                val s3 = list.count { it.shiftNumber == 3 }
                val allowance = (s1 + s2).toLong() * settings.shift12Allowance + s3.toLong() * settings.shift3Allowance
                ShiftSalaryRow(
                    staffId = staffKey,
                    staffName = list.firstOrNull()?.userName ?: staffKey,
                    shift1Count = s1,
                    shift2Count = s2,
                    shift3Count = s3,
                    totalAllowance = allowance
                )
            }
            .sortedByDescending { it.totalAllowance }

        return PosManagementSummary(
            periodLabel = periodLabel,
            grossSales = grossSales,
            discountTotal = discountTotal,
            netSales = totalSalesSum,
            hppTotal = totalHppSum,
            hppIncompleteCount = hppIncompleteCount,
            grossProfit = totalGpSum,
            grossMarginPercent = totalMargin,
            cashOutTotal = cashOutTotal,
            cashInTotal = cashInTotal,
            openBonCount = openBonCount,
            openBonTotal = openBonTotal,
            unitRows = filteredUnitRows + totalRow,
            hasDebitColumn = totalRow.debitAmount > 0L,
            hasOnlineColumn = totalRow.onlineAmount > 0L,
            hasBonColumn = totalRow.bonUnpaidAmount > 0L,
            topMenus = topMenus,
            samePeriodPrevSales = prevTotalSales,
            samePeriodGrowthPercent = growthPct,
            voidCount = voidTxs.size,
            voidTotal = voidTxs.sumOf { it.total },
            shiftSalaryRows = salaryByStaff,
            filteredUnitFilter = unitFilter
        )
    }

    fun computeUnitDetailSummary(
        unit: BusinessUnit,
        transactions: List<PosTransactionEntity>,
        previousSamePeriodTransactions: List<PosTransactionEntity>,
        cashMovements: List<ShiftCashMovementEntity>,
        fallbackLedgers: List<DailyCashLedgerEntity> = emptyList()
    ): PosUnitDetailSummary {
        val summary = computePosManagementSummary(
            periodLabel = unit.label,
            transactions = transactions,
            previousPeriodTransactions = previousSamePeriodTransactions,
            cashMovements = cashMovements,
            shiftSessions = emptyList(),
            settings = StorePosSettingsEntity(),
            fallbackLedgers = fallbackLedgers,
            unitFilter = unit
        )
        val unitRow = summary.unitRows.firstOrNull { it.unit == unit }
        val activeTxs = transactions.filter { it.statusEnum() != PosOrderStatus.VOID }
        val recordedDays = activeTxs.map { it.dateKey }.distinct().size
            .coerceAtLeast(fallbackLedgers.count {
                when (unit) {
                    BusinessUnit.BAR -> it.barTotal > 0L
                    BusinessUnit.BILLIARD -> it.billiardTotal > 0L
                    BusinessUnit.GOR -> it.gorTotal > 0L
                }
            })
        val avgPerDay = (unitRow?.totalSales ?: 0L) / recordedDays.coerceAtLeast(1)
        val totalRevAll = computePosManagementSummary(
            periodLabel = "All",
            transactions = transactions,
            previousPeriodTransactions = emptyList(),
            cashMovements = cashMovements,
            shiftSessions = emptyList(),
            settings = StorePosSettingsEntity(),
            fallbackLedgers = fallbackLedgers
        ).netSales.coerceAtLeast(1L)
        val unitShare = (unitRow?.totalSales ?: 0L).toDouble() / totalRevAll.toDouble()
        val allocatedOut = (summary.cashOutTotal.toDouble() * unitShare).roundToLong()

        return PosUnitDetailSummary(
            unit = unit,
            totalRevenue = unitRow?.totalSales ?: 0L,
            totalHpp = unitRow?.hppTotal ?: 0L,
            grossProfit = unitRow?.grossProfit ?: 0L,
            grossMarginPercent = unitRow?.grossMarginPercent ?: 0.0,
            averagePerDay = avgPerDay,
            recordedDays = recordedDays,
            cashOutAllocated = allocatedOut,
            previousSamePeriodRevenue = summary.samePeriodPrevSales,
            samePeriodGrowthPercent = summary.samePeriodGrowthPercent,
            topMenus = summary.topMenus
        )
    }

    fun formatReceiptText(
        tx: PosTransactionEntity,
        settings: StorePosSettingsEntity,
        isCopy: Boolean
    ): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date(tx.createdAtMillis))
        val items = tx.parsedItems()
        val sb = StringBuilder()
        sb.appendLine(settings.receiptHeader)
        sb.appendLine(settings.receiptSubHeader)
        if (isCopy) {
            sb.appendLine("*** SALINAN ***")
        }
        sb.appendLine("--------------------------------")
        sb.appendLine("No      : ${tx.receiptNo}")
        sb.appendLine("Tanggal : $dateStr")
        sb.appendLine("Kasir   : ${tx.cashierName} · Shift ${tx.shiftNumber}")
        if (tx.customerName.isNotBlank()) {
            sb.appendLine("Pelanggan: ${tx.customerName}")
        }
        sb.appendLine("--------------------------------")
        for (item in items) {
            sb.appendLine("${item.qty} ${item.menuName} : ${formatIdr(item.lineSubtotal)}")
            if (item.note.isNotBlank()) {
                sb.appendLine("   (${item.note})")
            }
        }
        sb.appendLine("--------------------------------")
        if (tx.discountAmount > 0L) {
            sb.appendLine("Subtotal: ${formatIdr(tx.subtotal)}")
            sb.appendLine("Diskon  : -${formatIdr(tx.discountAmount)} (${tx.discountLabel})")
        }
        sb.appendLine("TOTAL   : ${formatIdr(tx.total)}")
        when {
            tx.statusEnum() == PosOrderStatus.VOID -> {
                sb.appendLine("STATUS  : VOID (${tx.voidReason})")
            }
            tx.statusEnum() == PosOrderStatus.BON -> {
                if (tx.paidAmount > 0L) sb.appendLine("Dibayar : ${formatIdr(tx.paidAmount)}")
                sb.appendLine("Sisa Bon: ${formatIdr(tx.remainingBon)}")
                sb.appendLine("STATUS  : BELUM LUNAS (BON)")
            }
            else -> {
                val methodLabel = if (tx.onlinePlatform.isNotBlank()) "${tx.primaryMethod} (${tx.onlinePlatform})" else tx.primaryMethod
                sb.appendLine("Metode  : $methodLabel")
                if (tx.cashTendered > 0L) {
                    sb.appendLine("Tunai   : ${formatIdr(tx.cashTendered)}")
                    sb.appendLine("Kembali : ${formatIdr(tx.cashChange)}")
                }
                sb.appendLine("STATUS  : LUNAS")
            }
        }
        sb.appendLine("--------------------------------")
        sb.appendLine(settings.receiptFooter)
        return sb.toString()
    }

    fun buildReceiptHtml(
        tx: PosTransactionEntity,
        settings: StorePosSettingsEntity,
        isCopy: Boolean
    ): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date(tx.createdAtMillis))
        val itemsHtml = tx.parsedItems().joinToString("\n") { item ->
            val noteHtml = if (item.note.isNotBlank()) "<div class='note'>(${escapeHtml(item.note)})</div>" else ""
            "<div class='row'><span>${item.qty} ${escapeHtml(item.menuName)}</span><span>${formatIdrPlain(item.lineSubtotal)}</span></div>$noteHtml"
        }
        val copyHtml = if (isCopy) "<div class='copy'>*** SALINAN ***</div>" else ""
        val statusColor = when (tx.statusEnum()) {
            PosOrderStatus.LUNAS -> "#2E7D32"
            PosOrderStatus.BON -> "#B26A00"
            PosOrderStatus.VOID -> "#C62828"
        }
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <style>
                body { font-family: monospace; width: 280px; margin: 0 auto; color: #1E1915; font-size: 12px; }
                .center { text-align: center; }
                .bold { font-weight: bold; }
                .sub { color: #666; font-size: 11px; }
                .copy { text-align: center; font-weight: bold; border: 1px dashed #333; padding: 3px; margin: 6px 0; }
                hr { border: none; border-top: 1px dashed #999; margin: 8px 0; }
                .row { display: flex; justify-content: space-between; margin: 3px 0; }
                .note { color: #666; font-size: 10px; padding-left: 12px; }
                .status { text-align: center; font-weight: bold; color: $statusColor; margin-top: 8px; }
              </style>
            </head>
            <body>
              <div class="center bold">${escapeHtml(settings.receiptHeader)}</div>
              <div class="center sub">${escapeHtml(settings.receiptSubHeader)}</div>
              $copyHtml
              <hr/>
              <div class="row"><span>No</span><span>${escapeHtml(tx.receiptNo)}</span></div>
              <div class="row"><span>Tanggal</span><span>$dateStr</span></div>
              <div class="row"><span>Kasir</span><span>${escapeHtml(tx.cashierName)} · Shift ${tx.shiftNumber}</span></div>
              ${if (tx.customerName.isNotBlank()) "<div class='row'><span>Pelanggan</span><span>${escapeHtml(tx.customerName)}</span></div>" else ""}
              <hr/>
              $itemsHtml
              <hr/>
              ${if (tx.discountAmount > 0L) "<div class='row'><span>Subtotal</span><span>${formatIdr(tx.subtotal)}</span></div><div class='row'><span>Diskon (${escapeHtml(tx.discountLabel)})</span><span>-${formatIdr(tx.discountAmount)}</span></div>" else ""}
              <div class="row bold"><span>TOTAL</span><span>${formatIdr(tx.total)}</span></div>
              <div class="row"><span>Metode</span><span>${escapeHtml(tx.primaryMethod)}</span></div>
              ${if (tx.cashTendered > 0L) "<div class='row'><span>Cash</span><span>${formatIdr(tx.cashTendered)}</span></div><div class='row'><span>Kembali</span><span>${formatIdr(tx.cashChange)}</span></div>" else ""}
              ${if (tx.remainingBon > 0L) "<div class='row'><span>Sisa Bon</span><span>${formatIdr(tx.remainingBon)}</span></div>" else ""}
              <div class="status">${tx.statusEnum().label}</div>
              <div class="center sub" style="margin-top:8px;">${escapeHtml(settings.receiptFooter)}</div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(input: String): String =
        input.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun formatIdr(amount: Long): String = "Rp${formatIdrPlain(amount)}"

    private fun formatIdrPlain(amount: Long): String {
        val nf = NumberFormat.getIntegerInstance(Locale("id", "ID"))
        return nf.format(abs(amount)).let { if (amount < 0L) "-$it" else it }
    }

    private data class MutableUnitAccum(
        val unit: BusinessUnit,
        var cashAmount: Long = 0L,
        var qrisAmount: Long = 0L,
        var debitAmount: Long = 0L,
        var onlineAmount: Long = 0L,
        var bonUnpaidAmount: Long = 0L,
        var totalSales: Long = 0L,
        var hppTotal: Long = 0L
    )

    private data class MutableMenuStat(
        val menuName: String,
        val unit: BusinessUnit,
        var qty: Int = 0,
        var revenue: Long = 0L,
        var hpp: Long = 0L
    )

    // --- Stock Opname & Purchase Requisition Pure Helpers (FR-S1..S4) ---

    data class ReceivedRequisitionInput(
        val ingredientId: String,
        val actualBaseQty: Double,
        val actualTotalCost: Long
    )

    fun encodeOpnameItemsJson(items: List<com.example.data.model.IngredientStockOpnameItem>): String =
        PosJsonCodec.encodeOpnameItems(items)

    fun encodeRequisitionItemsJson(items: List<com.example.data.model.PurchaseRequisitionItem>): String =
        PosJsonCodec.encodeRequisitionItems(items)

    fun evaluateIngredientOpnameBelowStandard(
        physicalQty: Double,
        minStockQty: Double
    ): Boolean = physicalQty <= minStockQty + 0.0001

    fun computeReplenishmentPackQty(
        targetStockQty: Double,
        physicalQty: Double,
        packSizeQty: Double
    ): Int {
        val safePack = packSizeQty.coerceAtLeast(1.0)
        val deficit = (targetStockQty - physicalQty).coerceAtLeast(1.0)
        return ceil(deficit / safePack).toInt().coerceAtLeast(1)
    }

    fun buildAutoRequisitionItem(
        ingredient: IngredientEntity,
        physicalQty: Double
    ): com.example.data.model.PurchaseRequisitionItem {
        val target = ingredient.resolvedTargetStockQty()
        val packQty = computeReplenishmentPackQty(target, physicalQty, ingredient.packSizeQty)
        return com.example.data.model.PurchaseRequisitionItem(
            ingredientId = ingredient.id,
            ingredientName = ingredient.name,
            unit = ingredient.unit,
            systemStockQty = ingredient.stockQty,
            physicalStockQty = physicalQty.coerceAtLeast(0.0),
            minStockQty = ingredient.minStockQty,
            targetStockQty = target,
            packSizeQty = ingredient.packSizeQty.coerceAtLeast(1.0),
            packLabel = ingredient.formattedPackLabel(),
            requestedPackQty = packQty,
            approvedPackQty = packQty,
            estimatedPackPrice = ingredient.resolvedEstimatedPackPrice(),
            manualAdded = false,
            qtyAdjustedByManagement = false
        )
    }

    fun buildManualRequisitionItem(
        ingredient: IngredientEntity,
        packQty: Int = 1
    ): com.example.data.model.PurchaseRequisitionItem {
        val safePack = packQty.coerceAtLeast(1)
        return com.example.data.model.PurchaseRequisitionItem(
            ingredientId = ingredient.id,
            ingredientName = ingredient.name,
            unit = ingredient.unit,
            systemStockQty = ingredient.stockQty,
            physicalStockQty = ingredient.stockQty,
            minStockQty = ingredient.minStockQty,
            targetStockQty = ingredient.resolvedTargetStockQty(),
            packSizeQty = ingredient.packSizeQty.coerceAtLeast(1.0),
            packLabel = ingredient.formattedPackLabel(),
            requestedPackQty = safePack,
            approvedPackQty = safePack,
            estimatedPackPrice = ingredient.resolvedEstimatedPackPrice(),
            manualAdded = true,
            qtyAdjustedByManagement = false
        )
    }

    fun mergeDraftRequisitionItems(
        existingItems: List<com.example.data.model.PurchaseRequisitionItem>,
        incomingBelowStandard: List<com.example.data.model.PurchaseRequisitionItem>
    ): List<com.example.data.model.PurchaseRequisitionItem> {
        val byId = linkedMapOf<String, com.example.data.model.PurchaseRequisitionItem>()
        existingItems.forEach { byId[it.ingredientId] = it }
        incomingBelowStandard.forEach { fresh ->
            byId[fresh.ingredientId] = fresh
        }
        return byId.values.toList()
    }

    fun computeRequisitionEstimatedTotal(
        items: List<com.example.data.model.PurchaseRequisitionItem>,
        status: com.example.data.model.RequisitionStatus = com.example.data.model.RequisitionStatus.DRAFT
    ): Long = items.sumOf { it.lineEstimatedTotal(status) }

    fun buildDefaultRequisitionReason(
        belowItems: List<com.example.data.model.PurchaseRequisitionItem>,
        sourceSummary: String
    ): String {
        if (belowItems.isEmpty()) return "Pengajuan pembelian manual Gudang ($sourceSummary)."
        val first = belowItems.first()
        val stokStr = formatQtyPlain(first.physicalStockQty)
        val minStr = formatQtyPlain(first.minStockQty)
        val detail = if (belowItems.size == 1) {
            "stok fisik ${stokStr} ${first.unit} di bawah standar ${minStr} ${first.unit}."
        } else {
            "${belowItems.size} bahan di bawah standar minimum (antara lain ${first.ingredientName} ${stokStr} ${first.unit})."
        }
        return "Alasan: $detail Sumber: $sourceSummary."
    }

    fun formatQtyPlain(qty: Double): String {
        val nf = NumberFormat.getIntegerInstance(Locale("id", "ID"))
        return nf.format(qty.roundToLong())
    }
}
