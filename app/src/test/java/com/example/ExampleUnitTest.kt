package com.example

import com.example.data.ai.DocumentAttachmentHelper
import com.example.data.ai.SupportedDocumentFormat
import com.example.data.backup.BackupJsonEngine
import com.example.data.excel.ExcelWorkbookEngine
import com.example.data.excel.FinancialExcelEngine
import com.example.data.finance.FinancialRecapCalculator
import com.example.data.finance.PosOperationsCalculator
import com.example.data.model.BusinessUnit
import com.example.data.model.DailyCashLedgerEntity
import com.example.data.model.DailyMenuSaleEntity
import com.example.data.model.IngredientEntity
import com.example.data.model.MasterMenuItemEntity
import com.example.data.model.MenuRecipeLineEntity
import com.example.data.model.MenuSegment
import com.example.data.model.MonthlyFinanceInputEntity
import com.example.data.model.MonthlyGrowthPoint
import com.example.data.model.PosCategory
import com.example.data.model.PosOrderStatus
import com.example.data.model.PosPaymentMethod
import com.example.data.model.PosPaymentRecord
import com.example.data.model.PosTransactionEntity
import com.example.data.model.PosTransactionItem
import com.example.data.model.ProductEntity
import com.example.data.model.ShiftCashMovementEntity
import com.example.data.model.ShiftSessionEntity
import com.example.data.model.StorePosSettingsEntity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun productEntity_calculatesWarehouseEquityAndEstimatedCups() {
        val milk = ProductEntity(
            id = "milk_1",
            sku = "BAR-MILK",
            name = "Susu Fresh Milk 1L",
            category = "Bahan Bar",
            unit = "Karton",
            sellPrice = 28_000L,
            costPrice = 19_000L,
            stock = 12,
            minStock = 8,
            warehouseRack = "BAR-01",
            revenueCenter = "Bar",
            unitVolumeMl = 1000,
            cupDoseMl = 100,
            billingMode = "UNIT"
        )
        assertEquals(228_000L, milk.equityValue)
        assertEquals(120, milk.estimatedCups)
    }

    @Test
    fun excelEngine_exportsValid7SheetXlsxAndRoundTripsCsv() {
        val products = listOf(
            ProductEntity(
                id = "1",
                sku = "BRG-001",
                name = "Kopi Gayo",
                category = "Minuman",
                unit = "Kg",
                sellPrice = 100_000L,
                costPrice = 70_000L,
                stock = 5,
                minStock = 10,
                warehouseRack = "A-01",
                revenueCenter = "Bar",
                unitVolumeMl = 1000,
                cupDoseMl = 18
            )
        )
        val xlsxOut = ByteArrayOutputStream()
        ExcelWorkbookEngine.writeFullXlsxWorkbook(
            outputStream = xlsxOut,
            products = products,
            sales = emptyList(),
            monthlyGrowth = listOf(MonthlyGrowthPoint("Des 26", "2026-12", 100_000L, 30_000L, 1, null)),
            procurements = emptyList()
        )
        val entries = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(xlsxOut.toByteArray())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entries.add(entry.name)
                entry = zip.nextEntry
            }
        }
        assertTrue(entries.contains("xl/workbook.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet1.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet7.xml"))

        val csvOut = ByteArrayOutputStream()
        ExcelWorkbookEngine.writeInventoryCsv(csvOut, products)
        val parsed = ExcelWorkbookEngine.parseCsvInput(ByteArrayInputStream(csvOut.toByteArray()))
        assertEquals(2, parsed.size)
        assertEquals("BRG-001", parsed[1][0])
        assertEquals("Bar", parsed[1][9])
    }

    @Test
    fun excelEngine_parsesLoyverseSalesCsvAndGroupsReceipts() {
        val sampleCsv = """
            Date,Receipt number,Receipt type,Category,Item,Quantity,Net sales,Cost of goods,Payment type,Customer
            2026-12-09 09:15:00,R-1001,Sale,Signature Bar,Es Kopi Tumuwuh,2,56000,20000,QRIS,Budi
            2026-12-09 09:15:00,R-1001,Sale,Signature Bar,Croissant Butter,1,24000,10000,QRIS,Budi
            2026-12-09 16:30:00,R-1002,Sale,GOR,Sewa Lapangan Badminton,2,140000,40000,Debit,Tim Andika
        """.trimIndent()

        val receipts = ExcelWorkbookEngine.parseLoyverseSalesCsv(ByteArrayInputStream(sampleCsv.toByteArray()))
        assertEquals(2, receipts.size)

        val r1 = receipts.first { it.invoiceNo == "LOY-R-1001" }
        assertEquals("Bar", r1.revenueCenter)
        assertEquals(1, r1.shift)
        assertEquals("QRIS", r1.paymentMethod)
        assertEquals(80_000L, r1.totalAmount)
        assertEquals(3, r1.itemCount)

        val r2 = receipts.first { it.invoiceNo == "LOY-R-1002" }
        assertEquals("GOR", r2.revenueCenter)
        assertEquals(2, r2.shift)
        assertEquals("Debit", r2.paymentMethod)
        assertEquals(140_000L, r2.totalAmount)
    }

    @Test
    fun backupJsonEngine_roundTripsAllCollections() {
        val products = listOf(
            ProductEntity(
                id = "p1",
                sku = "BAR-01",
                name = "Kopi Susu Tumuwuh",
                category = "Bar",
                unit = "Botol",
                sellPrice = 28_000L,
                costPrice = 12_000L,
                stock = 15,
                minStock = 5,
                warehouseRack = "BAR-01",
                revenueCenter = "Bar",
                unitVolumeMl = 1000,
                cupDoseMl = 100
            )
        )
        val out = ByteArrayOutputStream()
        BackupJsonEngine.writeBackupJson(
            outputStream = out,
            products = products,
            sales = emptyList(),
            procurements = emptyList(),
            opnames = emptyList(),
            revenueCenters = emptyList(),
            staffAccounts = emptyList(),
            auditLogs = emptyList()
        )
        val parsed = BackupJsonEngine.parseBackupJson(ByteArrayInputStream(out.toByteArray()))
        assertEquals("NiagaFlow-Tumuwuh", parsed.app)
        assertEquals(1, parsed.products.size)
        assertEquals("BAR-01", parsed.products.first().sku)
        assertEquals(100, parsed.products.first().cupDoseMl)
    }

    @Test
    fun financialRecapCalculator_hasExact27Menus_andComputesBalancedDebitCreditAndFcf() {
        val master = FinancialRecapCalculator.defaultTumuwuhMasterMenu
        val barMenus = master.filter { it.segmentEnum() == MenuSegment.MINUMAN }
        val billiardMenus = master.filter { it.segmentEnum() == MenuSegment.BILLIARD }
        assertEquals(22, barMenus.size)
        assertEquals(5, billiardMenus.size)
        assertEquals(32_000L, billiardMenus.first { it.name == "Billiard Malam" }.price)
        assertEquals(45_000L, billiardMenus.first { it.name == "Billiard Malam 1 Set Jam" }.price)
        assertEquals(16_000L, billiardMenus.first { it.name == "Billiard Malam Setjam" }.price)
        assertEquals(25_000L, billiardMenus.first { it.name == "Billiard Siang" }.price)
        assertEquals(12_500L, billiardMenus.first { it.name == "Billiard Siang Setjam" }.price)

        val menuSales = listOf(
            DailyMenuSaleEntity("s1", "2026-11-05", "2026-11", "Kopi Gula Aren", MenuSegment.MINUMAN.name, 22_000L, 10, 15, "MGR01", "Manajemen"),
            DailyMenuSaleEntity("s2", "2026-12-03", "2026-12", "Tumuwuh Signature", MenuSegment.MINUMAN.name, 28_000L, 10, 20, "KRY01", "Kasir"),
            DailyMenuSaleEntity("s3", "2026-12-03", "2026-12", "Billiard Malam", MenuSegment.BILLIARD.name, 32_000L, 5, 5, "KRY01", "Kasir")
        )
        val ledgers = listOf(
            DailyCashLedgerEntity(
                id = "2026-11-05",
                dateKey = "2026-11-05",
                monthKey = "2026-11",
                onlineAmount = 150_000L,
                minumanCash = 220_000L,
                minumanBank = 330_000L,
                billiardCash = 0L,
                billiardBank = 0L,
                expenseFee = 20_000L,
                expenseBahan = 180_000L,
                expenseLainnya = 30_000L
            ),
            DailyCashLedgerEntity(
                id = "2026-12-03",
                dateKey = "2026-12-03",
                monthKey = "2026-12",
                onlineAmount = 200_000L,
                minumanCash = 280_000L,
                minumanBank = 560_000L,
                billiardCash = 160_000L,
                billiardBank = 160_000L,
                expenseFee = 40_000L,
                expenseBahan = 300_000L,
                expenseLainnya = 60_000L
            )
        )
        val monthly = listOf(
            MonthlyFinanceInputEntity(
                id = "2026-11",
                monthKey = "2026-11",
                gajiInsentif = 200_000L,
                sewa = 100_000L
            ),
            MonthlyFinanceInputEntity(
                id = "2026-12",
                monthKey = "2026-12",
                gajiInsentif = 300_000L,
                sewa = 100_000L,
                penyesuaianBilliardManual = 50_000L,
                penyusutanAset = 40_000L,
                pajakPersen = 10.0,
                perubahanModalKerja = 20_000L,
                capex = 50_000L,
                bagiHasilPersen = 20.0
            )
        )

        val dec = FinancialRecapCalculator.computeMonthSummary("2026-12", ledgers, menuSales, monthly, master)
        // Total pendapatan = (200k + 280k + 560k) + (160k + 160k) + 50k manual = 1,410,000
        assertEquals(1_410_000L, dec.totalPendapatan)
        // Total pengeluaran dagang = 40k + 300k + 60k = 400,000
        assertEquals(400_000L, dec.totalPengeluaran)
        assertEquals(1_010_000L, dec.neracaDagangBersih)
        assertTrue(dec.isSurplus)
        // Debit/Kredit final running balance MUST match Net Profit ("Seimbang")
        assertTrue(dec.isBalancedWithNetProfit)
        assertEquals(dec.netProfit, dec.debitCreditRows.last().runningBalance)
        assertEquals(12, dec.debitCreditRows.size)
        // FCF check: Net Profit + penyusutan (40k) - perubahanModalKerja (20k) - capex (50k)
        assertEquals(dec.netProfit + 40_000L - 20_000L - 50_000L, dec.fcfWaterfall.freeCashFlow)
        // Growth MoM edge case with zero base returns null (handled safely)
        assertNull(FinancialRecapCalculator.computeGrowth(100.0, 0.0))

        val comp = FinancialRecapCalculator.compareMonths("2026-11", "2026-12", true, 5, ledgers, menuSales, monthly, master)
        assertEquals(5, comp.cutoffDay)
        assertNull(comp.partialMonthWarning)
        assertTrue(comp.projectedFullMonthB > 0L)

        val compFull = FinancialRecapCalculator.compareMonths("2026-11", "2026-12", false, 5, ledgers, menuSales, monthly, master)
        assertNotNull(compFull.partialMonthWarning)
    }

    @Test
    fun financialExcelEngine_exportsMultiSheetWithFormulasAndRoundTrips() {
        val master = FinancialRecapCalculator.defaultTumuwuhMasterMenu
        val menuSales = listOf(
            DailyMenuSaleEntity("s_nov", "2026-11-05", "2026-11", "Americano", MenuSegment.MINUMAN.name, 18_000L, 5, 5, "MGR01", "Manajemen"),
            DailyMenuSaleEntity("s_dec", "2026-12-03", "2026-12", "Billiard Siang", MenuSegment.BILLIARD.name, 25_000L, 4, 2, "KRY01", "Kasir")
        )
        val ledgers = listOf(
            DailyCashLedgerEntity(
                id = "2026-11-05",
                dateKey = "2026-11-05",
                monthKey = "2026-11",
                onlineAmount = 50_000L,
                minumanCash = 90_000L,
                minumanBank = 90_000L,
                billiardCash = 0L,
                billiardBank = 0L,
                expenseFee = 10_000L,
                expenseBahan = 40_000L,
                expenseLainnya = 10_000L,
                notes = "Nov test",
                recordedBy = "MGR01"
            ),
            DailyCashLedgerEntity(
                id = "2026-12-03",
                dateKey = "2026-12-03",
                monthKey = "2026-12",
                onlineAmount = 80_000L,
                minumanCash = 0L,
                minumanBank = 0L,
                billiardCash = 100_000L,
                billiardBank = 50_000L,
                expenseFee = 15_000L,
                expenseBahan = 60_000L,
                expenseLainnya = 20_000L,
                notes = "Des test",
                recordedBy = "MGR01"
            )
        )
        val monthly = listOf(
            MonthlyFinanceInputEntity("2026-11", "2026-11", gajiInsentif = 100_000L, sewa = 50_000L),
            MonthlyFinanceInputEntity("2026-12", "2026-12", gajiInsentif = 120_000L, sewa = 50_000L, pajakPersen = 5.0)
        )
        val recap = FinancialRecapCalculator.computeMonthSummary("2026-12", ledgers, menuSales, monthly, master)
        val comp = FinancialRecapCalculator.compareMonths("2026-11", "2026-12", true, 3, ledgers, menuSales, monthly, master)

        val out = ByteArrayOutputStream()
        FinancialExcelEngine.exportRekapitulasiXlsx(
            outputStream = out,
            activeMonthKey = "2026-12",
            recap = recap,
            comparison = comp,
            masterMenu = master,
            menuSales = menuSales,
            dailyLedgers = ledgers,
            monthlyInputs = monthly
        )

        val xmlByEntry = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                xmlByEntry[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                entry = zip.nextEntry
            }
        }

        val workbookXml = xmlByEntry["xl/workbook.xml"].orEmpty()
        assertTrue(workbookXml.contains("REKAPITULASI"))
        assertTrue(workbookXml.contains("RINGKASAN UNIT"))
        assertTrue(workbookXml.contains("UNIT BAR"))
        assertTrue(workbookXml.contains("UNIT BILLIARD"))
        assertTrue(workbookXml.contains("UNIT GOR"))
        assertTrue(workbookXml.contains("INPUT BULANAN"))
        assertTrue(workbookXml.contains("PERBANDINGAN"))
        assertTrue(workbookXml.contains("PENJUALAN HARIAN"))
        assertTrue(workbookXml.contains("DATA CASH"))
        assertTrue(workbookXml.contains("DATA NOVEMBER"))

        // Verify real OpenXML <f> formulas and yellow #FFF3B0 input fill style exist
        val stylesXml = xmlByEntry["xl/styles.xml"].orEmpty()
        assertTrue(stylesXml.contains("FFFFF3B0"))
        val sheet1Xml = xmlByEntry["xl/worksheets/sheet1.xml"].orEmpty()
        // Notice: RINGKASAN UNIT, UNIT BAR, UNIT BILLIARD, UNIT GOR shift sheet indices by +4
        val inputBulananXml = xmlByEntry["xl/worksheets/sheet6.xml"].orEmpty()
        val dataCashXml = xmlByEntry["xl/worksheets/sheet9.xml"].orEmpty()
        assertTrue(sheet1Xml.contains("<f>SUMIFS("))
        assertTrue(inputBulananXml.contains("s=\"6\"") || inputBulananXml.contains("s=\"7\""))
        assertTrue(dataCashXml.contains("<f>SUMIFS(") && dataCashXml.contains("PENJUALAN HARIAN"))

        // Round-trip import verification
        val parsed = FinancialExcelEngine.parseFinancialWorkbook(
            inputStream = ByteArrayInputStream(out.toByteArray()),
            masterMenu = master,
            defaultCashierId = "MGR01",
            defaultCashierName = "Manajemen"
        )
        assertEquals(2, parsed.menuSales.size)
        assertEquals(2, parsed.dailyCashLedgers.size)
        assertTrue(parsed.monthlyInputs.any { it.monthKey == "2026-12" && it.gajiInsentif == 120_000L })
    }

    @Test
    fun posOperationsCalculator_computesBomHpp_missingCost_andManualUnitHpp() {
        val latte = MasterMenuItemEntity(
            id = "menu_latte",
            name = "Latte",
            segment = MenuSegment.MINUMAN.name,
            businessUnit = BusinessUnit.BAR.name,
            posCategory = PosCategory.MINUMAN.label,
            price = 25_000L
        )
        val americanoNoRecipe = MasterMenuItemEntity(
            id = "menu_americano",
            name = "Americano",
            segment = MenuSegment.MINUMAN.name,
            businessUnit = BusinessUnit.BAR.name,
            posCategory = PosCategory.MINUMAN.label,
            price = 18_000L
        )
        val gorCourt = MasterMenuItemEntity(
            id = "menu_gor_1",
            name = "Sewa Lapangan 1 Jam",
            segment = MenuSegment.GOR.name,
            businessUnit = BusinessUnit.GOR.name,
            posCategory = PosCategory.GOR.label,
            price = 75_000L,
            manualHpp = 5_000L
        )
        val ingredients = mapOf(
            "ing_milk" to IngredientEntity(id = "ing_milk", name = "Susu UHT", unit = "ml", costPerUnit = 18.0, stockQty = 2000.0),
            "ing_bean" to IngredientEntity(id = "ing_bean", name = "Espresso Bean", unit = "g", costPerUnit = 250.0, stockQty = 1000.0),
            "ing_zero" to IngredientEntity(id = "ing_zero", name = "Gula Cair", unit = "ml", costPerUnit = 0.0, stockQty = 500.0)
        )
        val recipes = mapOf(
            "menu_latte" to listOf(
                MenuRecipeLineEntity("r1", "menu_latte", "Latte", "ing_milk", "Susu UHT", "ml", 150.0),
                MenuRecipeLineEntity("r2", "menu_latte", "Latte", "ing_bean", "Espresso Bean", "g", 18.0)
            )
        )

        val (latteHpp, latteIncomplete) = PosOperationsCalculator.computeMenuUnitHpp(latte, recipes, ingredients)
        assertFalse(latteIncomplete)
        assertEquals(7_200.0, latteHpp, 0.01)

        // Bar item without BOM lines and without manual HPP -> hppIncomplete = true (FR-B2 / section 10)
        val (noBomHpp, noBomIncomplete) = PosOperationsCalculator.computeMenuUnitHpp(americanoNoRecipe, recipes, ingredients)
        assertTrue(noBomIncomplete)
        assertEquals(0.0, noBomHpp, 0.01)

        // Bar item referencing an ingredient whose costPerUnit is 0 -> hppIncomplete = true
        val incompleteRecipes = mapOf(
            "menu_latte" to listOf(
                MenuRecipeLineEntity("r1", "menu_latte", "Latte", "ing_milk", "Susu UHT", "ml", 150.0),
                MenuRecipeLineEntity("r3", "menu_latte", "Latte", "ing_zero", "Gula Cair", "ml", 15.0)
            )
        )
        val (partialHpp, partialIncomplete) = PosOperationsCalculator.computeMenuUnitHpp(latte, incompleteRecipes, ingredients)
        assertTrue(partialIncomplete)
        assertEquals(2_700.0, partialHpp, 0.01)

        // GOR / Billiard without recipe uses manualHpp without marking incomplete
        val (gorHpp, gorIncomplete) = PosOperationsCalculator.computeMenuUnitHpp(gorCourt, recipes, ingredients)
        assertFalse(gorIncomplete)
        assertEquals(5_000.0, gorHpp, 0.01)
    }

    @Test
    fun posOperationsCalculator_computesWeightedAverageCost_andShiftKasSeharusnya() {
        // Existing 1000 ml @ Rp20/ml = 20,000; add 2000 ml for Rp34,000 => total 3000 ml, Rp54,000 => Rp18/ml
        val avg = PosOperationsCalculator.computeWeightedAverageCost(
            currentStockQty = 1000.0,
            currentCostPerUnit = 20.0,
            addedQty = 2000.0,
            addedTotalPrice = 34_000L
        )
        assertEquals(18.0, avg, 0.001)

        // Shift expected drawer cash & bank reconciliation check (FR-K1)
        val shift = ShiftSessionEntity(
            id = "sh_1",
            userId = "KRY01",
            userName = "Sinta",
            shiftNumber = 2,
            openingCash = 200_000L,
            cashSalesTotal = 350_000L,
            qrisSalesTotal = 180_000L,
            debitSalesTotal = 75_000L,
            bonCashCollectedTotal = 50_000L,
            bonNonCashCollectedTotal = 25_000L,
            cashInTotal = 100_000L,
            cashOutTotal = 40_000L
        )
        // Expected cash = 200k + 350k + 50k + 100k - 40k = 660,000
        assertEquals(660_000L, shift.kasSeharusnya)
        // Bank transfer total (QRIS + Debit + non-cash Bon settlement) = 180k + 75k + 25k = 280,000
        assertEquals(280_000L, shift.qrisDebitBankTotal)
    }

    @Test
    fun posOperationsCalculator_splitsMixedReceiptUnits_tracksBonTiming_andExcludesVoid() {
        val mixedItems = listOf(
            PosTransactionItem(
                menuId = "m_bar",
                menuName = "Tumuwuh Signature",
                businessUnit = BusinessUnit.BAR.name,
                posCategory = PosCategory.MINUMAN.label,
                qty = 2,
                unitPrice = 30_000L, // 60,000 gross
                hppUnit = 9_000.0
            ),
            PosTransactionItem(
                menuId = "m_billiard",
                menuName = "Billiard Malam",
                businessUnit = BusinessUnit.BILLIARD.name,
                posCategory = PosCategory.BILLIARD.label,
                qty = 1,
                unitPrice = 40_000L, // 40,000 gross
                hppUnit = 0.0
            ),
            PosTransactionItem(
                menuId = "m_gor",
                menuName = "Sewa Lapangan 1 Jam",
                businessUnit = BusinessUnit.GOR.name,
                posCategory = PosCategory.GOR.label,
                qty = 1,
                unitPrice = 100_000L, // 100,000 gross
                hppUnit = 0.0
            )
        )
        // Gross = 200,000, Discount = 20,000 (10%) => Net = 180,000
        // Bar = 30% -> 54,000, Billiard = 20% -> 36,000, GOR = 50% -> 90,000
        val txMixed = PosTransactionEntity(
            id = "tx_1",
            receiptNo = "#0001-POS",
            dateKey = "2026-12-10",
            monthKey = "2026-12",
            subtotal = 200_000L,
            discountLabel = "Member 10%",
            discountAmount = 20_000L,
            total = 180_000L,
            hppTotal = 18_000L,
            grossProfit = 162_000L,
            status = PosOrderStatus.LUNAS.name,
            primaryMethod = PosPaymentMethod.CASH.name,
            paidAmount = 180_000L,
            remainingBon = 0L,
            itemsJson = PosOperationsCalculator.encodeItemsJson(mixedItems),
            paymentsJson = PosOperationsCalculator.encodePaymentsJson(
                listOf(PosPaymentRecord("pay_1", PosPaymentMethod.CASH.name, amount = 180_000L))
            )
        )

        val split = PosOperationsCalculator.computeUnitBreakdownForTx(txMixed)
        assertEquals(54_000L, split[BusinessUnit.BAR])
        assertEquals(36_000L, split[BusinessUnit.BILLIARD])
        assertEquals(90_000L, split[BusinessUnit.GOR])

        // Open Bon transaction (revenue recognized immediately, Bon receivable tracked separately from cash)
        val txBon = PosTransactionEntity(
            id = "tx_2",
            receiptNo = "#0002-POS",
            dateKey = "2026-12-10",
            monthKey = "2026-12",
            subtotal = 50_000L,
            total = 50_000L,
            hppTotal = 15_000L,
            grossProfit = 35_000L,
            status = PosOrderStatus.BON.name,
            primaryMethod = PosPaymentMethod.BON.name,
            paidAmount = 20_000L,
            remainingBon = 30_000L,
            itemsJson = PosOperationsCalculator.encodeItemsJson(
                listOf(
                    PosTransactionItem("m_bar2", "Latte", BusinessUnit.BAR.name, "Minuman", 2, 25_000L, 7_500.0)
                )
            ),
            paymentsJson = PosOperationsCalculator.encodePaymentsJson(
                listOf(PosPaymentRecord("pay_2", PosPaymentMethod.QRIS.name, amount = 20_000L))
            )
        )

        // Void transaction MUST be excluded from net sales & HPP, while counted in void KPI
        val txVoid = PosTransactionEntity(
            id = "tx_3",
            receiptNo = "#0003-POS",
            dateKey = "2026-12-10",
            monthKey = "2026-12",
            subtotal = 40_000L,
            total = 40_000L,
            hppTotal = 10_000L,
            status = PosOrderStatus.VOID.name,
            itemsJson = PosOperationsCalculator.encodeItemsJson(
                listOf(PosTransactionItem("m_bar", "Latte", BusinessUnit.BAR.name, "Minuman", 1, 40_000L, 10_000.0))
            )
        )

        val prevTx = PosTransactionEntity(
            id = "tx_prev",
            receiptNo = "#0000-POS",
            dateKey = "2026-11-10",
            monthKey = "2026-11",
            subtotal = 115_000L,
            total = 115_000L,
            status = PosOrderStatus.LUNAS.name
        )

        val summary = PosOperationsCalculator.computePosManagementSummary(
            periodLabel = "10 Des 2026",
            transactions = listOf(txMixed, txBon, txVoid),
            previousPeriodTransactions = listOf(prevTx),
            cashMovements = listOf(
                ShiftCashMovementEntity(id = "cm1", type = "KELUAR", category = "Fee & Komisi", amount = 10_000L)
            ),
            shiftSessions = listOf(
                ShiftSessionEntity(id = "s1", userId = "KRY01", userName = "Sinta", shiftNumber = 1),
                ShiftSessionEntity(id = "s2", userId = "KRY01", userName = "Sinta", shiftNumber = 3)
            ),
            settings = StorePosSettingsEntity()
        )

        // Active sales = 180,000 + 50,000 = 230,000 (void 40,000 excluded!)
        assertEquals(230_000L, summary.netSales)
        assertEquals(33_000L, summary.hppTotal)
        assertEquals(197_000L, summary.grossProfit)
        assertEquals(1, summary.openBonCount)
        assertEquals(30_000L, summary.openBonTotal)
        assertEquals(1, summary.voidCount)
        assertEquals(40_000L, summary.voidTotal)
        assertEquals(10_000L, summary.cashOutTotal)
        assertTrue(summary.hasBonColumn)
        // Growth vs 115,000 = +100%
        assertEquals(100.0, summary.samePeriodGrowthPercent ?: 0.0, 0.01)
        // Shift allowance: 1x Shift 1 (40k) + 1x Shift 3 (50k) = 90k
        assertEquals(90_000L, summary.shiftSalaryRows.first().totalAllowance)

        val gorDetail = PosOperationsCalculator.computeUnitDetailSummary(
            unit = BusinessUnit.GOR,
            transactions = listOf(txMixed, txBon, txVoid),
            previousSamePeriodTransactions = emptyList(),
            cashMovements = listOf(
                ShiftCashMovementEntity(id = "cm1", type = "KELUAR", category = "Fee & Komisi", amount = 10_000L)
            )
        )
        assertEquals(90_000L, gorDetail.totalRevenue)
        assertEquals(1, gorDetail.recordedDays)
        assertEquals("Sewa Lapangan 1 Jam", gorDetail.topMenus.first().menuName)
    }

    @Test
    fun stockOpnameAndRequisition_detectBelowStandard_computePackQty_andMergeDraft() {
        val milk = IngredientEntity(
            id = "ing_susu",
            name = "Susu",
            unit = "ml",
            packSizeQty = 12_000.0,
            packPrice = 220_000L,
            costPerUnit = 18.33,
            stockQty = 2_200.0,
            minStockQty = 3_000.0,
            targetStockQty = 12_000.0
        )
        val beans = IngredientEntity(
            id = "ing_kopi",
            name = "Biji kopi",
            unit = "g",
            packSizeQty = 1_000.0,
            packPrice = 185_000L,
            costPerUnit = 185.0,
            stockQty = 1_280.0,
            minStockQty = 500.0,
            targetStockQty = 2_000.0
        )

        // FR-S1: physical <= minStockQty -> Di bawah standar
        assertTrue(PosOperationsCalculator.evaluateIngredientOpnameBelowStandard(1_700.0, milk.minStockQty))
        assertTrue(PosOperationsCalculator.evaluateIngredientOpnameBelowStandard(3_000.0, milk.minStockQty))
        assertFalse(PosOperationsCalculator.evaluateIngredientOpnameBelowStandard(1_250.0, beans.minStockQty))

        // FR-S2: target 12000 - fisik 1700 = 10300 ml / 12000 ml -> ceil = 1 karton (12 × 1 L) Rp220.000
        val autoMilk = PosOperationsCalculator.buildAutoRequisitionItem(milk, physicalQty = 1_700.0)
        assertEquals(1, autoMilk.requestedPackQty)
        assertEquals(220_000L, autoMilk.lineEstimatedTotal(com.example.data.model.RequisitionStatus.DRAFT))

        // Manual item added by Gudang
        val manualBeans = PosOperationsCalculator.buildManualRequisitionItem(beans, packQty = 2)
        val merged = PosOperationsCalculator.mergeDraftRequisitionItems(
            existingItems = listOf(manualBeans),
            incomingBelowStandard = listOf(autoMilk)
        )
        assertEquals(2, merged.size)
        assertEquals(
            220_000L + 370_000L,
            PosOperationsCalculator.computeRequisitionEstimatedTotal(merged, com.example.data.model.RequisitionStatus.DRAFT)
        )

        // FR-S3: Management changes approved qty of Milk from 1 -> 2 karton
        val approvedItems = merged.map {
            if (it.ingredientId == milk.id) it.copy(approvedPackQty = 2, qtyAdjustedByManagement = true) else it
        }
        assertEquals(
            440_000L + 370_000L,
            PosOperationsCalculator.computeRequisitionEstimatedTotal(approvedItems, com.example.data.model.RequisitionStatus.DISETUJUI)
        )

        // FR-S4: Weighted average update when 12000 ml arrives at actual price Rp216.000
        val newAvgCost = PosOperationsCalculator.computeWeightedAverageCost(
            currentStockQty = 1_700.0,
            currentCostPerUnit = 18.0,
            addedQty = 12_000.0,
            addedTotalPrice = 216_000L
        )
        assertTrue(newAvgCost > 17.9 && newAvgCost < 18.1)
    }

    @Test
    fun documentAttachmentHelper_extractsDocxXlsxPptx_andResolvesFormats() {
        assertEquals(
            SupportedDocumentFormat.PDF,
            SupportedDocumentFormat.resolve("application/pdf", "file.bin")
        )
        assertEquals(
            SupportedDocumentFormat.DOCX,
            SupportedDocumentFormat.resolve("application/octet-stream", "Laporan_Shift.DOCX")
        )
        assertEquals(
            SupportedDocumentFormat.XLSX,
            SupportedDocumentFormat.resolve(null, "stok_opname.xlsx")
        )
        assertEquals(
            SupportedDocumentFormat.PPTX,
            SupportedDocumentFormat.resolve(null, "deck.pptx")
        )

        // Synthetic .docx with paragraph + table
        val docxBytes = buildZipBytes(
            "word/document.xml" to """
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                  <w:body>
                    <w:p><w:r><w:t>Ringkasan Penjualan Mingguan</w:t></w:r></w:p>
                    <w:tbl>
                      <w:tr>
                        <w:tc><w:p><w:r><w:t>Unit</w:t></w:r></w:p></w:tc>
                        <w:tc><w:p><w:r><w:t>Omzet</w:t></w:r></w:p></w:tc>
                      </w:tr>
                      <w:tr>
                        <w:tc><w:p><w:r><w:t>Bar</w:t></w:r></w:p></w:tc>
                        <w:tc><w:p><w:r><w:t>Rp 4.500.000</w:t></w:r></w:p></w:tc>
                      </w:tr>
                    </w:tbl>
                  </w:body>
                </w:document>
            """.trimIndent()
        )
        val docxText = DocumentAttachmentHelper.extractOfficeDocumentText(
            ByteArrayInputStream(docxBytes),
            SupportedDocumentFormat.DOCX,
            "ringkasan.docx"
        )
        assertTrue(docxText.contains("Ringkasan Penjualan Mingguan"))
        assertTrue(docxText.contains("| Unit | Omzet |"))
        assertTrue(docxText.contains("| Bar | Rp 4.500.000 |"))

        // Generated .xlsx via ExcelWorkbookEngine
        val xlsxOut = ByteArrayOutputStream()
        ExcelWorkbookEngine.writeFullXlsxWorkbook(
            outputStream = xlsxOut,
            products = listOf(
                ProductEntity(
                    id = "p_doc",
                    sku = "BAR-099",
                    name = "Sirup Hazelnut",
                    category = "Sirup",
                    unit = "Botol",
                    sellPrice = 95_000L,
                    costPrice = 65_000L,
                    stock = 8,
                    minStock = 3,
                    warehouseRack = "A-02",
                    revenueCenter = "Bar"
                )
            ),
            sales = emptyList(),
            monthlyGrowth = emptyList(),
            procurements = emptyList()
        )
        val xlsxText = DocumentAttachmentHelper.extractOfficeDocumentText(
            ByteArrayInputStream(xlsxOut.toByteArray()),
            SupportedDocumentFormat.XLSX,
            "laporan.xlsx"
        )
        assertTrue(xlsxText.contains("### Sheet:"))
        assertTrue(xlsxText.contains("BAR-099"))
        assertTrue(xlsxText.contains("Sirup Hazelnut"))

        // Synthetic .pptx with two slides + speaker notes
        val pptxBytes = buildZipBytes(
            "ppt/slides/slide2.xml" to """
                <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                  <p:cSld><p:spTree><p:sp><p:txBody>
                    <a:p><a:r><a:t>Target Margin Bar 68%</a:t></a:r></a:p>
                  </p:txBody></p:sp></p:spTree></p:cSld>
                </p:sld>
            """.trimIndent(),
            "ppt/slides/slide1.xml" to """
                <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                  <p:cSld><p:spTree><p:sp><p:txBody>
                    <a:p><a:r><a:t>Evaluasi Operasional Tumuwuh</a:t></a:r></a:p>
                  </p:txBody></p:sp></p:spTree></p:cSld>
                </p:sld>
            """.trimIndent(),
            "ppt/notesSlides/notesSlide1.xml" to """
                <p:notes xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                  <p:cSld><p:spTree><p:sp><p:txBody>
                    <a:p><a:r><a:t>Fokus efisiensi bahan susu</a:t></a:r></a:p>
                  </p:txBody></p:sp></p:spTree></p:cSld>
                </p:notes>
            """.trimIndent()
        )
        val pptxText = DocumentAttachmentHelper.extractOfficeDocumentText(
            ByteArrayInputStream(pptxBytes),
            SupportedDocumentFormat.PPTX,
            "presentasi.pptx"
        )
        assertTrue(pptxText.indexOf("### Slide 1") < pptxText.indexOf("### Slide 2"))
        assertTrue(pptxText.contains("Evaluasi Operasional Tumuwuh"))
        assertTrue(pptxText.contains("Fokus efisiensi bahan susu"))
        assertTrue(pptxText.contains("Target Margin Bar 68%"))
    }

    private fun buildZipBytes(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (path, content) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}


