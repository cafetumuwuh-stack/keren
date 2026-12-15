package com.example.data.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node

enum class SupportedDocumentFormat(
    val badgeLabel: String,
    val mimeType: String,
    val extension: String
) {
    PDF(
        badgeLabel = "PDF",
        mimeType = "application/pdf",
        extension = "pdf"
    ),
    DOCX(
        badgeLabel = "DOCX",
        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        extension = "docx"
    ),
    XLSX(
        badgeLabel = "XLSX",
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        extension = "xlsx"
    ),
    PPTX(
        badgeLabel = "PPTX",
        mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        extension = "pptx"
    );

    companion object {
        val supportedMimeTypes: Array<String> = entries.map { it.mimeType }.toTypedArray()

        fun resolve(mimeType: String?, fileName: String): SupportedDocumentFormat? {
            val cleanMime = mimeType?.trim()?.lowercase(Locale.US).orEmpty()
            entries.firstOrNull { it.mimeType == cleanMime }?.let { return it }
            val ext = fileName.substringAfterLast('.', "").trim().lowercase(Locale.US)
            return entries.firstOrNull { it.extension == ext }
        }
    }
}

data class AttachedDocument(
    val fileName: String,
    val mimeType: String,
    val format: SupportedDocumentFormat,
    val sizeBytes: Long,
    val pdfBytes: ByteArray? = null,
    val extractedText: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AttachedDocument) return false
        if (fileName != other.fileName) return false
        if (mimeType != other.mimeType) return false
        if (format != other.format) return false
        if (sizeBytes != other.sizeBytes) return false
        if (pdfBytes != null) {
            if (other.pdfBytes == null) return false
            if (!pdfBytes.contentEquals(other.pdfBytes)) return false
        } else if (other.pdfBytes != null) return false
        if (extractedText != other.extractedText) return false
        return true
    }

    override fun hashCode(): Int {
        var result = fileName.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + format.hashCode()
        result = 31 * result + sizeBytes.hashCode()
        result = 31 * result + (pdfBytes?.contentHashCode() ?: 0)
        result = 31 * result + (extractedText?.hashCode() ?: 0)
        return result
    }
}

object DocumentAttachmentHelper {
    private const val MAX_PDF_BYTES = 18L * 1024L * 1024L // Stay safely under Gemini inlineData 20 MB cap
    private const val MAX_OFFICE_FILE_BYTES = 25L * 1024L * 1024L
    private const val MAX_XML_ENTRY_BYTES = 8 * 1024 * 1024
    private const val MAX_TOTAL_XML_BYTES = 24 * 1024 * 1024
    private const val MAX_EXTRACTED_CHARS = 160_000

    suspend fun loadDocumentFromUri(context: Context, uri: Uri): Result<AttachedDocument> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val (displayName, queriedSize) = queryDisplayNameAndSize(context, uri)
                val resolvedMime = resolver.getType(uri)
                val format = SupportedDocumentFormat.resolve(resolvedMime, displayName)
                    ?: throw IllegalArgumentException(
                        "Format berkas tidak didukung. Pilih PDF (.pdf), Word (.docx), Excel (.xlsx), atau PowerPoint (.pptx)."
                    )

                val maxAllowed = if (format == SupportedDocumentFormat.PDF) MAX_PDF_BYTES else MAX_OFFICE_FILE_BYTES
                if (queriedSize > maxAllowed) {
                    val maxMb = maxAllowed / (1024L * 1024L)
                    throw IllegalArgumentException(
                        "Ukuran berkas ${formatFileSize(queriedSize)} melebihi batas maksimum $maxMb MB."
                    )
                }

                when (format) {
                    SupportedDocumentFormat.PDF -> {
                        val rawBytes = resolver.openInputStream(uri)?.use { stream ->
                            readBoundedBytes(stream, MAX_PDF_BYTES)
                        } ?: throw IllegalStateException("Tidak dapat membaca berkas PDF.")

                        if (rawBytes.isEmpty()) {
                            throw IllegalArgumentException("Berkas PDF kosong.")
                        }
                        val header = rawBytes.take(5).toByteArray().toString(Charsets.US_ASCII)
                        if (!header.startsWith("%PDF")) {
                            throw IllegalArgumentException("Berkas bukan dokumen PDF yang valid.")
                        }

                        AttachedDocument(
                            fileName = displayName,
                            mimeType = format.mimeType,
                            format = format,
                            sizeBytes = rawBytes.size.toLong(),
                            pdfBytes = rawBytes,
                            extractedText = null
                        )
                    }

                    SupportedDocumentFormat.DOCX,
                    SupportedDocumentFormat.XLSX,
                    SupportedDocumentFormat.PPTX -> {
                        val rawBytes = resolver.openInputStream(uri)?.use { stream ->
                            readBoundedBytes(stream, MAX_OFFICE_FILE_BYTES)
                        } ?: throw IllegalStateException("Tidak dapat membaca dokumen ${format.badgeLabel}.")

                        if (rawBytes.isEmpty()) {
                            throw IllegalArgumentException("Dokumen ${format.badgeLabel} kosong.")
                        }

                        val extracted = extractOfficeDocumentText(
                            inputStream = ByteArrayInputStream(rawBytes),
                            format = format,
                            fileName = displayName
                        )
                        if (extracted.isBlank()) {
                            throw IllegalArgumentException(
                                "Tidak ada teks atau tabel yang dapat diekstrak dari ${format.badgeLabel}."
                            )
                        }

                        AttachedDocument(
                            fileName = displayName,
                            mimeType = format.mimeType,
                            format = format,
                            sizeBytes = rawBytes.size.toLong(),
                            pdfBytes = null,
                            extractedText = extracted
                        )
                    }
                }
            }
        }

    fun extractOfficeDocumentText(
        inputStream: InputStream,
        format: SupportedDocumentFormat,
        fileName: String
    ): String {
        val xmlEntries = readXmlEntries(inputStream)
        if (xmlEntries.isEmpty()) {
            throw IllegalArgumentException("Berkas $fileName bukan arsip ${format.badgeLabel} yang valid.")
        }

        val rawExtracted = when (format) {
            SupportedDocumentFormat.DOCX -> extractDocxText(xmlEntries)
            SupportedDocumentFormat.XLSX -> extractXlsxText(xmlEntries)
            SupportedDocumentFormat.PPTX -> extractPptxText(xmlEntries)
            SupportedDocumentFormat.PDF -> ""
        }.trim()

        if (rawExtracted.length <= MAX_EXTRACTED_CHARS) {
            return rawExtracted
        }
        return rawExtracted.take(MAX_EXTRACTED_CHARS) +
            "\n\n[Catatan: Konten dokumen dipotong pada $MAX_EXTRACTED_CHARS karakter karena ukuran berkas sangat besar.]"
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }

    private fun queryDisplayNameAndSize(context: Context, uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "dokumen"
        var size = -1L
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }

    private fun readBoundedBytes(stream: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                val maxMb = maxBytes / (1024L * 1024L)
                throw IllegalArgumentException("Ukuran berkas melebihi batas maksimum $maxMb MB.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun readXmlEntries(inputStream: InputStream): Map<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        var totalRead = 0
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                val lower = name.lowercase(Locale.US)
                if (!entry.isDirectory && (lower.endsWith(".xml") || lower.endsWith(".rels"))) {
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8 * 1024)
                    var entryBytes = 0
                    while (true) {
                        val read = zip.read(buffer)
                        if (read <= 0) break
                        entryBytes += read
                        totalRead += read
                        if (entryBytes > MAX_XML_ENTRY_BYTES || totalRead > MAX_TOTAL_XML_BYTES) {
                            throw IllegalArgumentException("Struktur XML di dalam dokumen terlalu besar untuk diproses.")
                        }
                        out.write(buffer, 0, read)
                    }
                    entries[name] = out.toByteArray()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return entries
    }

    private fun parseXmlDoc(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    // --- DOCX Parser ---

    private fun extractDocxText(entries: Map<String, ByteArray>): String {
        val docBytes = entries["word/document.xml"]
            ?: throw IllegalArgumentException("Berkas Word (.docx) tidak memiliki word/document.xml.")
        val sb = StringBuilder()

        val doc = parseXmlDoc(docBytes)
        val bodyNodes = doc.getElementsByTagName("w:body")
        val rootNode: Node = if (bodyNodes.length > 0) bodyNodes.item(0) else doc.documentElement

        val children = rootNode.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            when (node.tagName) {
                "w:p" -> {
                    val paraText = extractWordParagraphText(node)
                    if (paraText.isNotBlank()) {
                        sb.appendLine(paraText)
                    }
                }
                "w:tbl" -> {
                    val tableText = extractWordTable(node)
                    if (tableText.isNotBlank()) {
                        sb.appendLine()
                        sb.appendLine(tableText)
                    }
                }
            }
        }

        // Include optional headers/footers if body missed them or for metadata completeness
        val extraEntries = entries.keys
            .filter { (it.startsWith("word/header") || it.startsWith("word/footer")) && it.endsWith(".xml") }
            .sorted()
        if (extraEntries.isNotEmpty()) {
            val extraLines = mutableListOf<String>()
            extraEntries.forEach { name ->
                val extraDoc = parseXmlDoc(entries.getValue(name))
                val pNodes = extraDoc.getElementsByTagName("w:p")
                for (i in 0 until pNodes.length) {
                    val el = pNodes.item(i) as? Element ?: continue
                    val line = extractWordParagraphText(el)
                    if (line.isNotBlank()) extraLines += line
                }
            }
            if (extraLines.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("[Header/Footer Dokumen]")
                extraLines.distinct().forEach { sb.appendLine(it) }
            }
        }

        return sb.toString().trim()
    }

    private fun extractWordParagraphText(paragraph: Element): String {
        val sb = StringBuilder()
        collectWordTextNodes(paragraph, sb)
        return sb.toString().trim()
    }

    private fun collectWordTextNodes(node: Node, sb: StringBuilder) {
        if (node is Element) {
            when (node.tagName) {
                "w:t", "w:delText" -> sb.append(node.textContent.orEmpty())
                "w:tab" -> sb.append('\t')
                "w:br", "w:cr" -> sb.append('\n')
                else -> {
                    val children = node.childNodes
                    for (i in 0 until children.length) {
                        collectWordTextNodes(children.item(i), sb)
                    }
                }
            }
        } else {
            val children = node.childNodes
            for (i in 0 until children.length) {
                collectWordTextNodes(children.item(i), sb)
            }
        }
    }

    private fun extractWordTable(table: Element): String {
        val rows = table.getElementsByTagName("w:tr")
        if (rows.length == 0) return ""
        val sb = StringBuilder()
        sb.appendLine("[Tabel]")
        for (r in 0 until rows.length) {
            val rowEl = rows.item(r) as? Element ?: continue
            // Only direct tc children of this tr to handle nested cleanly
            val cells = mutableListOf<String>()
            val rowChildren = rowEl.childNodes
            for (c in 0 until rowChildren.length) {
                val cellEl = rowChildren.item(c) as? Element ?: continue
                if (cellEl.tagName == "w:tc") {
                    val cellParts = mutableListOf<String>()
                    val pNodes = cellEl.getElementsByTagName("w:p")
                    for (p in 0 until pNodes.length) {
                        val pEl = pNodes.item(p) as? Element ?: continue
                        val txt = extractWordParagraphText(pEl).replace("\n", " ").trim()
                        if (txt.isNotEmpty()) cellParts += txt
                    }
                    cells += cellParts.joinToString(" ")
                }
            }
            if (cells.any { it.isNotBlank() }) {
                sb.appendLine("| ${cells.joinToString(" | ")} |")
            }
        }
        return sb.toString().trim()
    }

    // --- XLSX Parser ---

    private fun extractXlsxText(entries: Map<String, ByteArray>): String {
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val rels = entries["xl/_rels/workbook.xml.rels"]?.let { parseWorkbookRels(it) } ?: emptyMap()
        val sheetTargets = entries["xl/workbook.xml"]?.let { parseWorkbookSheets(it, rels) } ?: emptyMap()

        val orderedSheets: List<Pair<String, ByteArray>> = if (sheetTargets.isNotEmpty()) {
            sheetTargets.mapNotNull { (sheetName, path) ->
                val normalizedPath = path.trimStart('/')
                entries[normalizedPath]?.let { sheetName to it }
            }
        } else {
            entries.keys
                .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
                .sortedBy { extractTrailingNumber(it) }
                .mapIndexed { idx, key -> "Sheet ${idx + 1}" to entries.getValue(key) }
        }

        val sb = StringBuilder()
        orderedSheets.forEach { (sheetName, sheetBytes) ->
            val rows = parseWorksheetRows(sheetBytes, sharedStrings)
            sb.appendLine("### Sheet: $sheetName")
            if (rows.isEmpty()) {
                sb.appendLine("(Kosong)")
            } else {
                rows.forEach { row ->
                    sb.appendLine("| ${row.joinToString(" | ")} |")
                }
            }
            sb.appendLine()
        }
        return sb.toString().trim()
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
            val name = sheet.getAttribute("name").ifBlank { "Sheet${i + 1}" }
            val rId = sheet.getAttribute("r:id").ifBlank { sheet.getAttribute("id") }
            val target = rels[rId] ?: "xl/worksheets/sheet${i + 1}.xml"
            map[name] = target
        }
        return map
    }

    private fun parseWorksheetRows(sheetBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val doc = parseXmlDoc(sheetBytes)
        val rowNodes = doc.getElementsByTagName("row")
        val rows = mutableListOf<List<String>>()
        for (r in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(r) as? Element ?: continue
            val cellNodes = rowEl.getElementsByTagName("c")
            if (cellNodes.length == 0) continue

            val indexedCells = sortedMapOf<Int, String>()
            var fallbackIndex = 0
            for (c in 0 until cellNodes.length) {
                val cell = cellNodes.item(c) as? Element ?: continue
                val ref = cell.getAttribute("r")
                val colIndex = if (ref.isNotBlank()) columnIndexFromRef(ref) else fallbackIndex
                fallbackIndex = colIndex + 1

                val value = extractCellValue(cell, sharedStrings)
                    .replace("|", "/")
                    .replace("\n", " ")
                    .trim()
                if (value.isNotEmpty()) {
                    indexedCells[colIndex] = value
                }
            }
            if (indexedCells.isNotEmpty()) {
                val maxCol = indexedCells.lastKey().coerceAtMost(60)
                val rowValues = (0..maxCol).map { idx -> indexedCells[idx].orEmpty() }
                rows += rowValues
            }
        }
        return rows
    }

    private fun extractCellValue(cell: Element, sharedStrings: List<String>): String {
        val cellType = cell.getAttribute("t")
        if (cellType == "inlineStr") {
            val isNodes = cell.getElementsByTagName("t")
            val sb = StringBuilder()
            for (i in 0 until isNodes.length) {
                sb.append(isNodes.item(i).textContent.orEmpty())
            }
            return sb.toString()
        }
        val vNodes = cell.getElementsByTagName("v")
        val raw = if (vNodes.length > 0) vNodes.item(0).textContent.orEmpty() else ""
        return when (cellType) {
            "s" -> raw.toIntOrNull()?.let { idx -> sharedStrings.getOrNull(idx) }.orEmpty()
            "b" -> if (raw == "1") "TRUE" else "FALSE"
            else -> raw
        }
    }

    private fun columnIndexFromRef(ref: String): Int {
        var idx = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                idx = idx * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (idx - 1).coerceAtLeast(0)
    }

    // --- PPTX Parser ---

    private fun extractPptxText(entries: Map<String, ByteArray>): String {
        val slideKeys = entries.keys
            .filter { it.matches(Regex("ppt/slides/slide\\d+\\.xml")) }
            .sortedBy { extractTrailingNumber(it) }

        if (slideKeys.isEmpty()) {
            throw IllegalArgumentException("Berkas PowerPoint (.pptx) tidak memiliki slide.")
        }

        val sb = StringBuilder()
        slideKeys.forEach { slideKey ->
            val slideNum = extractTrailingNumber(slideKey)
            val slideLines = extractDrawingTextParagraphs(entries.getValue(slideKey))
            sb.appendLine("### Slide $slideNum")
            if (slideLines.isEmpty()) {
                sb.appendLine("(Tidak ada teks pada slide ini)")
            } else {
                slideLines.forEach { line -> sb.appendLine("- $line") }
            }

            val notesKey = "ppt/notesSlides/notesSlide$slideNum.xml"
            entries[notesKey]?.let { notesBytes ->
                val noteLines = extractDrawingTextParagraphs(notesBytes)
                    .filterNot { it == slideNum.toString() }
                if (noteLines.isNotEmpty()) {
                    sb.appendLine("Catatan Pembicara:")
                    noteLines.forEach { note -> sb.appendLine("  $note") }
                }
            }
            sb.appendLine()
        }
        return sb.toString().trim()
    }

    private fun extractDrawingTextParagraphs(bytes: ByteArray): List<String> {
        val doc = parseXmlDoc(bytes)
        val pNodes = doc.getElementsByTagName("a:p")
        val lines = mutableListOf<String>()
        for (i in 0 until pNodes.length) {
            val pEl = pNodes.item(i) as? Element ?: continue
            val tNodes = pEl.getElementsByTagName("a:t")
            val sb = StringBuilder()
            for (j in 0 until tNodes.length) {
                sb.append(tNodes.item(j).textContent.orEmpty())
            }
            val line = sb.toString().trim()
            if (line.isNotEmpty()) {
                lines += line
            }
        }
        return lines
    }

    private fun extractTrailingNumber(path: String): Int {
        val match = Regex("(\\d+)(?=\\.xml$)").find(path)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
    }
}
