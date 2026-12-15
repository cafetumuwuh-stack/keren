package com.example.data.excel

import com.example.data.model.AuditLogEntity
import com.example.data.model.BreakdownRow
import com.example.data.model.MonthlyGrowthPoint
import com.example.data.model.ProcurementOrderEntity
import com.example.data.model.ProductEntity
import com.example.data.model.SaleTransactionEntity
import com.example.data.model.StockOpnameEntity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ParsedLoyverseReceipt(
    val invoiceNo: String,
    val createdAtMillis: Long,
    val shift: Int,
    val revenueCenter: String,
    val paymentMethod: String,
    val customerName: String,
    val totalAmount: Long,
    val totalCost: Long,
    val itemCount: Int,
    val itemsSummary: String
)

/**
 * Pure-Kotlin Excel (.xlsx OpenXML multi-sheet workbook + UTF-8 BOM .csv) & Loyverse CSV engine.
 */
object ExcelWorkbookEngine {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.forLanguageTag("id-ID"))

    fun writeFullXlsxWorkbook(
        outputStream: OutputStream,
        products: List<ProductEntity>,
        sales: List<SaleTransactionEntity>,
        monthlyGrowth: List<MonthlyGrowthPoint>,
        procurements: List<ProcurementOrderEntity>,
        opnames: List<StockOpnameEntity> = emptyList(),
        centerBreakdown: List<BreakdownRow> = emptyList(),
        paymentBreakdown: List<BreakdownRow> = emptyList(),
        shiftBreakdown: List<BreakdownRow> = emptyList(),
        auditLogs: List<AuditLogEntity> = emptyList()
    ) {
        val sheet1Rows = buildList {
            add(
                listOf(
                    "SKU", "Nama Barang", "Pusat", "Kategori", "Rak", "Satuan",
                    "Stok", "Stok Min", "Harga Modal", "Harga Jual",
                    "Equity Gudang (Rp)", "Vol/Unit (ml/gr)", "Takaran/Cup", "Est. Cup Bisa Dijual", "Status Stok"
                )
            )
            products.forEach { p ->
                add(
                    listOf(
                        p.sku,
                        p.name,
                        p.revenueCenter,
                        p.category,
                        p.warehouseRack,
                        p.unit,
                        p.stock.toString(),
                        p.minStock.toString(),
                        p.costPrice.toString(),
                        p.sellPrice.toString(),
                        p.equityValue.toString(),
                        p.unitVolumeMl.toString(),
                        p.cupDoseMl.toString(),
                        (p.estimatedCups?.toString() ?: "-"),
                        if (p.isLowStock) "MENIPIS" else "AMAN"
                    )
                )
            }
        }

        val sheet2Rows = buildList {
            add(
                listOf(
                    "No Invoice", "Tanggal", "Pusat Pendapatan", "Shift", "Kasir",
                    "Pelanggan", "Metode Bayar", "Jml Item", "Ringkasan Barang",
                    "Omzet (Rp)", "Estimasi Profit (Rp)", "Sumber"
                )
            )
            sales.forEach { s ->
                add(
                    listOf(
                        s.invoiceNo,
                        dateFormat.format(Date(s.createdAtMillis)),
                        s.revenueCenter,
                        "Shift ${s.shift}",
                        "${s.cashierName} (${s.cashierId})",
                        s.customerName,
                        s.paymentMethod,
                        s.itemCount.toString(),
                        s.itemsSummary,
                        s.totalAmount.toString(),
                        s.profit.toString(),
                        s.source
                    )
                )
            }
        }

        val sheet3Rows = buildList {
            add(listOf("Dimensi", "Segmen", "Jumlah Transaksi", "Total Omzet (Rp)", "Total Profit (Rp)"))
            centerBreakdown.forEach { b ->
                add(listOf("Pusat Pendapatan", b.label, b.transactionCount.toString(), b.revenue.toString(), b.profit.toString()))
            }
            paymentBreakdown.forEach { b ->
                add(listOf("Metode Bayar", b.label, b.transactionCount.toString(), b.revenue.toString(), b.profit.toString()))
            }
            shiftBreakdown.forEach { b ->
                add(listOf("Shift", b.label, b.transactionCount.toString(), b.revenue.toString(), b.profit.toString()))
            }
        }

        val sheet4Rows = buildList {
            add(listOf("Bulan", "Periode", "Jumlah Transaksi", "Total Omzet (Rp)", "Total Profit (Rp)", "Growth Bulanan (%)"))
            monthlyGrowth.forEach { m ->
                add(
                    listOf(
                        m.monthLabel,
                        m.yearMonthKey,
                        m.transactionCount.toString(),
                        m.revenue.toString(),
                        m.profit.toString(),
                        m.growthPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "-"
                    )
                )
            }
        }

        val sheet5Rows = buildList {
            add(listOf("No PO", "Tanggal", "Supplier", "SKU", "Nama Barang", "Qty", "Total Biaya (Rp)", "Status", "Approved By", "No Resi"))
            procurements.forEach { po ->
                add(
                    listOf(
                        po.poNumber,
                        dateFormat.format(Date(po.updatedAtMillis)),
                        po.supplierName,
                        po.sku,
                        po.productName,
                        po.quantity.toString(),
                        po.totalCost.toString(),
                        po.statusEnum().label,
                        po.approvedBy.ifBlank { "-" },
                        po.shippingTracking.ifBlank { "-" }
                    )
                )
            }
        }

        val sheet6Rows = buildList {
            add(listOf("Tanggal", "SKU", "Nama Barang", "Stok Sistem", "Stok Fisik", "Selisih", "Nilai Selisih (Rp)", "Disesuaikan", "Petugas", "Catatan"))
            opnames.forEach { op ->
                add(
                    listOf(
                        dateFormat.format(Date(op.createdAtMillis)),
                        op.sku,
                        op.productName,
                        op.systemStock.toString(),
                        op.physicalStock.toString(),
                        op.variance.toString(),
                        op.varianceValue.toString(),
                        if (op.adjustmentApplied) "YA" else "TIDAK",
                        op.performedBy,
                        op.notes
                    )
                )
            }
        }

        val sheet7Rows = buildList {
            add(listOf("Waktu", "Aktor", "Peran", "Aksi", "Target", "Ringkasan", "Perangkat"))
            auditLogs.forEach { log ->
                add(
                    listOf(
                        dateFormat.format(Date(log.createdAtMillis)),
                        "${log.actorName} (${log.actorId})",
                        log.actorRole,
                        log.action,
                        "${log.targetType}:${log.targetId}",
                        log.summary,
                        log.deviceName
                    )
                )
            }
        }

        val sheets = listOf(
            "Inventaris_Tumuwuh" to sheet1Rows,
            "Penjualan" to sheet2Rows,
            "Rekap_Pusat_Shift" to sheet3Rows,
            "Growth_Bulanan" to sheet4Rows,
            "Pergudangan_PO" to sheet5Rows,
            "Stock_Opname" to sheet6Rows,
            "Audit_Log" to sheet7Rows
        )

        ZipOutputStream(outputStream).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypesXml(sheets.size))
            writeZipEntry(zip, "_rels/.rels", rootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", workbookXml(sheets.map { it.first }))
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml(sheets.size))
            writeZipEntry(zip, "xl/styles.xml", stylesXml())
            sheets.forEachIndexed { idx, (_, rows) ->
                val numericCols = when (idx) {
                    0 -> setOf(6, 7, 8, 9, 10, 11, 12)
                    1 -> setOf(7, 9, 10)
                    2 -> setOf(2, 3, 4)
                    3 -> setOf(2, 3, 4)
                    4 -> setOf(5, 6)
                    5 -> setOf(3, 4, 5, 6)
                    else -> emptySet()
                }
                writeZipEntry(zip, "xl/worksheets/sheet${idx + 1}.xml", worksheetXml(rows, numericCols))
            }
        }
    }

    fun writeInventoryCsv(outputStream: OutputStream, products: List<ProductEntity>) {
        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write("\uFEFF")
            writer.write("SKU,Nama Barang,Kategori,Rak Gudang,Satuan,Stok,Stok Min,Harga Modal,Harga Jual,Pusat Pendapatan,VolPerUnitMl,TakaranCupMl\r\n")
            products.forEach { p ->
                val cols = listOf(
                    p.sku,
                    p.name,
                    p.category,
                    p.warehouseRack,
                    p.unit,
                    p.stock.toString(),
                    p.minStock.toString(),
                    p.costPrice.toString(),
                    p.sellPrice.toString(),
                    p.revenueCenter,
                    p.unitVolumeMl.toString(),
                    p.cupDoseMl.toString()
                )
                writer.write(cols.joinToString(",") { escapeCsv(it) })
                writer.write("\r\n")
            }
        }
    }

    fun parseCsvInput(inputStream: InputStream): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
            var firstLine = true
            reader.forEachLine { rawLine ->
                val line = if (firstLine) {
                    firstLine = false
                    rawLine.removePrefix("\uFEFF")
                } else {
                    rawLine
                }
                if (line.isBlank()) return@forEachLine
                val delimiter = if (line.count { it == ';' } > line.count { it == ',' }) ';' else ','
                rows.add(splitCsvLine(line, delimiter))
            }
        }
        return rows
    }

    /**
     * Parses Loyverse POS sales CSV exports (English or Indonesian headers) and groups line items by receipt number.
     */
    fun parseLoyverseSalesCsv(inputStream: InputStream): List<ParsedLoyverseReceipt> {
        val rows = parseCsvInput(inputStream)
        if (rows.size <= 1) return emptyList()

        val header = rows.first().map { it.trim().lowercase() }
        fun findCol(vararg candidates: String): Int {
            return header.indexOfFirst { h -> candidates.any { c -> h.contains(c) } }
        }

        val colDate = findCol("date", "tanggal", "waktu")
        val colReceipt = findCol("receipt number", "receipt #", "nomor struk", "no struk", "invoice")
        val colType = findCol("receipt type", "jenis struk")
        val colCategory = findCol("category", "kategori")
        val colItem = findCol("item", "nama barang", "nama item", "description")
        val colQty = findCol("quantity", "qty", "jumlah")
        val colNet = findCol("net sales", "penjualan bersih", "total")
        val colGross = findCol("gross sales", "penjualan kotor")
        val colCost = findCol("cost of goods", "hpp", "modal")
        val colPayment = findCol("payment type", "metode pembayaran", "pembayaran")
        val colCustomer = findCol("customer", "pelanggan")
        val colStore = findCol("pos", "store", "outlet")

        data class LineTmp(
            val invoice: String,
            val millis: Long,
            val center: String,
            val payment: String,
            val customer: String,
            val itemName: String,
            val qty: Int,
            val amount: Long,
            val cost: Long
        )

        val parsedLines = mutableListOf<LineTmp>()
        rows.drop(1).forEachIndexed { idx, cols ->
            if (cols.isEmpty()) return@forEachIndexed
            val typeStr = if (colType >= 0) cols.getOrNull(colType).orEmpty().trim().lowercase() else ""
            if (typeStr.contains("refund")) return@forEachIndexed

            val rawReceipt = if (colReceipt >= 0) cols.getOrNull(colReceipt).orEmpty().trim() else ""
            val invoice = if (rawReceipt.isNotBlank()) "LOY-$rawReceipt" else "LOY-CSV-${idx + 1}"

            val itemName = (if (colItem >= 0) cols.getOrNull(colItem).orEmpty().trim() else "")
                .ifBlank { "Item Loyverse" }
            val qty = (if (colQty >= 0) parseNumberLong(cols.getOrNull(colQty)).toInt() else 1).coerceAtLeast(1)
            val netVal = if (colNet >= 0) parseNumberLong(cols.getOrNull(colNet)) else 0L
            val grossVal = if (colGross >= 0) parseNumberLong(cols.getOrNull(colGross)) else 0L
            val amount = if (netVal > 0L) netVal else grossVal
            if (amount <= 0L) return@forEachIndexed

            val rawCost = if (colCost >= 0) parseNumberLong(cols.getOrNull(colCost)) else 0L
            val cost = if (rawCost > 0L) rawCost else (amount * 45L / 100L)

            val catStr = if (colCategory >= 0) cols.getOrNull(colCategory).orEmpty() else ""
            val storeStr = if (colStore >= 0) cols.getOrNull(colStore).orEmpty() else ""
            val combinedHint = "$catStr $storeStr $itemName".lowercase()
            val center = when {
                "gor" in combinedHint || "lapangan" in combinedHint -> "GOR"
                "billiard" in combinedHint || "biliard" in combinedHint -> "Billiard"
                "tenant" in combinedHint -> "Tenant Luar"
                else -> "Bar"
            }

            val rawPay = if (colPayment >= 0) cols.getOrNull(colPayment).orEmpty().trim() else ""
            val pay = when {
                "qris" in rawPay.lowercase() -> "QRIS"
                "debit" in rawPay.lowercase() || "card" in rawPay.lowercase() || "kartu" in rawPay.lowercase() -> "Debit"
                "cash" in rawPay.lowercase() || "tunai" in rawPay.lowercase() -> "Cash"
                rawPay.isNotBlank() -> rawPay.take(25)
                else -> "Cash"
            }

            val customer = (if (colCustomer >= 0) cols.getOrNull(colCustomer).orEmpty().trim() else "")
                .ifBlank { "Pelanggan Loyverse" }
            val millis = parseFlexibleDateMillis(if (colDate >= 0) cols.getOrNull(colDate) else null)

            parsedLines.add(LineTmp(invoice, millis, center, pay, customer, itemName, qty, amount, cost))
        }

        return parsedLines.groupBy { it.invoice }.map { (invoice, lines) ->
            val first = lines.first()
            val cal = Calendar.getInstance().apply { timeInMillis = first.millis }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val shift = when (hour) {
                in 6..13 -> 1
                in 14..21 -> 2
                else -> 3
            }
            ParsedLoyverseReceipt(
                invoiceNo = invoice.take(60),
                createdAtMillis = first.millis,
                shift = shift,
                revenueCenter = first.center,
                paymentMethod = first.payment,
                customerName = first.customer.take(100),
                totalAmount = lines.sumOf { it.amount },
                totalCost = lines.sumOf { it.cost },
                itemCount = lines.sumOf { it.qty }.coerceAtLeast(1),
                itemsSummary = lines.joinToString(", ") { "${it.itemName} x${it.qty}" }.take(1000)
            )
        }
    }

    private fun parseNumberLong(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim().replace("Rp", "", ignoreCase = true)
            .replace(" ", "")
        // Support "25000.00" or "25.000"
        val dotDecimal = cleaned.toDoubleOrNull()
        if (dotDecimal != null) return dotDecimal.toLong().coerceAtLeast(0L)
        return cleaned.replace(".", "").replace(",", "").toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    }

    private fun parseFlexibleDateMillis(raw: String?): Long {
        if (raw.isNullOrBlank()) return System.currentTimeMillis()
        val patterns = listOf(
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "dd/MM/yyyy HH:mm",
            "dd/MM/yy HH:mm",
            "MM/dd/yyyy HH:mm",
            "MM/dd/yy HH:mm",
            "yyyy-MM-dd",
            "dd/MM/yyyy"
        )
        val trimmed = raw.trim()
        for (p in patterns) {
            runCatching {
                SimpleDateFormat(p, Locale.US).parse(trimmed)?.time
            }.getOrNull()?.let { return it }
        }
        return System.currentTimeMillis()
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return if (clean.contains(',') || clean.contains('"') || clean.contains('\n')) {
            "\"$clean\""
        } else {
            clean
        }
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun rootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun workbookXml(sheetNames: List<String>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("""<sheets>""")
        sheetNames.forEachIndexed { idx, name ->
            val safeName = xmlEscape(name).take(31)
            append("""<sheet name="$safeName" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("""</sheets>""")
        append("""</workbook>""")
    }

    private fun workbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""</Relationships>""")
    }

    private fun stylesXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="2">""" +
            """<font><sz val="11"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="11"/><color rgb="FF2B1B04"/><name val="Calibri"/></font>""" +
            """</fonts>""" +
            """<fills count="3">""" +
            """<fill><patternFill patternType="none"/></fill>""" +
            """<fill><patternFill patternType="gray125"/></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FFE5B54F"/></patternFill></fill>""" +
            """</fills>""" +
            """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="2">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
            """<xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>""" +
            """</cellXfs>""" +
            """</styleSheet>"""

    private fun worksheetXml(rows: List<List<String>>, numericColumns: Set<Int>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetData>""")
        rows.forEachIndexed { rowIdx, cols ->
            val rNum = rowIdx + 1
            append("""<row r="$rNum">""")
            cols.forEachIndexed { colIdx, value ->
                val cellRef = "${colLetter(colIdx)}$rNum"
                val styleAttr = if (rowIdx == 0) """ s="1"""" else ""
                val numericVal = if (rowIdx > 0 && colIdx in numericColumns) value.toLongOrNull() else null
                if (numericVal != null) {
                    append("""<c r="$cellRef"$styleAttr><v>$numericVal</v></c>""")
                } else {
                    append("""<c r="$cellRef" t="inlineStr"$styleAttr><is><t>${xmlEscape(value)}</t></is></c>""")
                }
            }
            append("""</row>""")
        }
        append("""</sheetData>""")
        append("""</worksheet>""")
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
