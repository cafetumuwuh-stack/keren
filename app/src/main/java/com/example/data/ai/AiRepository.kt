package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.ProcurementOrderEntity
import com.example.data.model.ProductEntity
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class AiPersona(val label: String, val roleHint: String) {
    ANALIS_MANAJEMEN("Analis Tumuwuh", "Laporan omzet, shift, pusat pendapatan, growth & audit"),
    ASISTEN_GUDANG("Asisten Gudang", "Stok menipis, takaran cup, PO, pengiriman & opname"),
    KASIR_PINTAR("Asisten Kasir", "Stok menu Bar/GOR/Billiard/Tenant & transaksi pribadi")
}

data class ChatMessage(
    val id: String,
    val isFromUser: Boolean,
    val text: String,
    val attachedImage: Bitmap? = null,
    val attachedDocName: String? = null,
    val attachedDocMime: String? = null,
    val attachedDocFormat: SupportedDocumentFormat? = null,
    val attachedDocSizeBytes: Long? = null,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class StoreAiContext(
    val activeRole: UserRole,
    val staffName: String,
    val staffId: String,
    val isOnline: Boolean,
    val pendingSyncCount: Int,
    val todayRevenue: Long,
    val todayTransactions: Int,
    val monthGrowthPercent: Double?,
    val warehouseEquity: Long,
    val centerBreakdownSummary: String,
    val paymentBreakdownSummary: String,
    val shiftBreakdownSummary: String,
    val topProductsSummary: String,
    val lowStockProducts: List<ProductEntity>,
    val cupEstimatesSummary: String,
    val pendingOrders: List<ProcurementOrderEntity>,
    val recentOpnameSummary: String,
    val totalProductsCount: Int,
    val financialRecapSummaryText: String = "",
    val openShiftInfo: String = "",
    val openBonSummary: String = "",
    val lowStockIngredientsSummary: String = "",
    val posManagementSummaryText: String = "",
    val recentSoAndRequisitionsSummary: String = ""
)

interface AiRepository {
    val isFirebaseConnected: Boolean

    suspend fun sendMessageStream(
        prompt: String,
        persona: AiPersona,
        history: List<ChatMessage>,
        context: StoreAiContext,
        attachedImage: Bitmap? = null,
        attachedDocument: AttachedDocument? = null,
        onPartialUpdate: (String) -> Unit
    ): Result<String>
}

class FirebaseAiRepository : AiRepository {
    override val isFirebaseConnected: Boolean = true

    private val rupiah = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
    }

    private fun buildSystemInstruction(): Content = content {
        text(
            "Anda adalah Asisten AI resmi Tumuwuh Cafe & Bar (aplikasi NiagaFlow). " +
                "Anda memiliki akses ke data memori aplikasi (penyimpanan lokal Room + sinkronisasi Cloud Firestore). " +
                "ATURAN HAK AKSES WAJIB:\n" +
                "- Jika peran = KARYAWAN: hanya boleh melihat katalog menu/stok jual, estimasi cup, shift aktif pribadi, daftar bon, dan transaksi kasir miliknya sendiri hari ini. DILARANG membocorkan total omzet toko keseluruhan, harga modal/HPP, laba kotor, equity gudang, net profit, free cash flow, audit log, atau penjualan kasir lain.\n" +
                "- Jika peran = PERGUDANGAN: fokus pada bahan baku (ml/g/pcs), estimasi cup dari resep, stok menipis, stok masuk, mutasi stok, PO pengadaan/pengiriman, stock opname, dan resep BOM (hanya baca). DILARANG membocorkan audit log, net profit, FCF, atau laporan penjualan kasir.\n" +
                "- Jika peran = MANAJEMEN: akses penuh termasuk POS Manajemen (Penjualan bersih, HPP dari resep, Laba Kotor, Gross Margin %, Piutang Bon, rincian Bar/Billiard/GOR, laporan shift & selisih kas, void), Rekapitulasi Keuangan (Neraca Dagang, Net Profit, Free Cash Flow, Pembukuan Bulanan 2026), growth bulanan, equity gudang, PO, dan opname.\n" +
                "Jawab selalu dalam bahasa Indonesia yang ringkas, jelas, dan berbasis angka dari konteks data saat ini. " +
                "Jika ada foto nota, menu, atau rak gudang, analisis secara akurat. " +
                "Jika pengguna melampirkan berkas dokumen (PDF, Word .docx, Excel .xlsx, atau PowerPoint .pptx), " +
                "ringkas poin utama, ekstrak data/tabel terstruktur dengan rapi, dan jawab pertanyaan secara akurat berdasarkan isi dokumen tersebut tanpa mengarang fakta di luar dokumen."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = buildSystemInstruction()
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires LOW/MEDIUM/HIGH (MINIMAL fails with HTTP 400).
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    override suspend fun sendMessageStream(
        prompt: String,
        persona: AiPersona,
        history: List<ChatMessage>,
        context: StoreAiContext,
        attachedImage: Bitmap?,
        attachedDocument: AttachedDocument?,
        onPartialUpdate: (String) -> Unit
    ): Result<String> {
        return try {
            val chatHistory = history
                .filter { !it.isError && it.id != "welcome" && it.text.isNotBlank() }
                .takeLast(12)
                .map { msg ->
                    val historyText = if (msg.isFromUser && !msg.attachedDocName.isNullOrBlank()) {
                        "[Dokumen terlampir sebelumnya: ${msg.attachedDocName}]\n${msg.text}"
                    } else {
                        msg.text
                    }
                    content(role = if (msg.isFromUser) "user" else "model") {
                        text(historyText)
                    }
                }

            val lowStockText = if (context.lowStockProducts.isEmpty()) {
                "Semua stok aman."
            } else {
                context.lowStockProducts.take(10).joinToString("; ") {
                    val cupInfo = it.estimatedCups?.let { cups -> ", est. $cups cup" } ?: ""
                    "${it.name} (${it.sku}, sisa ${it.stock} ${it.unit}, min ${it.minStock}$cupInfo)"
                }
            }

            val roleScopedMemory = buildString {
                appendLine("[Memori Tumuwuh Cafe & Bar | Persona: ${persona.label}]")
                appendLine("Pengguna Aktif: ${context.staffName} (${context.staffId}) | Hak Akses: ${context.activeRole.label}")
                appendLine("Status Koneksi: ${if (context.isOnline) "Online (Cloud Firestore)" else "Mode Offline (Room Lokal)"} | Antrean Sync: ${context.pendingSyncCount}")
                appendLine("Total SKU Terdaftar: ${context.totalProductsCount}")
                appendLine("Stok Produk Menipis (${context.lowStockProducts.size}): $lowStockText")
                if (context.lowStockIngredientsSummary.isNotBlank()) {
                    appendLine("Bahan Baku Menipis: ${context.lowStockIngredientsSummary}")
                }
                if (context.cupEstimatesSummary.isNotBlank()) {
                    appendLine("Estimasi Cup Bahan Bar: ${context.cupEstimatesSummary}")
                }
                if (context.openShiftInfo.isNotBlank()) {
                    appendLine("Status Shift: ${context.openShiftInfo}")
                }
                when (context.activeRole) {
                    UserRole.MANAJEMEN -> {
                        val growthText = context.monthGrowthPercent?.let {
                            String.format(Locale.US, "%.1f%%", it)
                        } ?: "belum tersedia"
                        appendLine("Omzet Hari Ini (Semua Pusat): ${rupiah.format(context.todayRevenue)} (${context.todayTransactions} transaksi)")
                        appendLine("Growth Bulanan: $growthText | Nilai Equity Gudang: ${rupiah.format(context.warehouseEquity)}")
                        appendLine("Per Pusat Pendapatan: ${context.centerBreakdownSummary}")
                        appendLine("Per Metode Bayar: ${context.paymentBreakdownSummary}")
                        appendLine("Per Shift: ${context.shiftBreakdownSummary}")
                        appendLine("Top Produk: ${context.topProductsSummary}")
                        appendLine("PO Menunggu Approval: ${context.pendingOrders.size}")
                        appendLine("Opname Terbaru: ${context.recentOpnameSummary}")
                        if (context.openBonSummary.isNotBlank()) {
                            appendLine("Piutang Bon Aktif: ${context.openBonSummary}")
                        }
                        if (context.posManagementSummaryText.isNotBlank()) {
                            appendLine("Ringkasan POS Manajemen (BOM & Unit Usaha): ${context.posManagementSummaryText}")
                        }
                        if (context.financialRecapSummaryText.isNotBlank()) {
                            appendLine("Rekapitulasi Keuangan Aktif: ${context.financialRecapSummaryText}")
                        }
                        if (context.recentSoAndRequisitionsSummary.isNotBlank()) {
                            appendLine("Alur Stock Opname & Pengajuan: ${context.recentSoAndRequisitionsSummary}")
                        }
                    }
                    UserRole.PERGUDANGAN -> {
                        appendLine("Nilai Equity Gudang: ${rupiah.format(context.warehouseEquity)}")
                        appendLine("PO Menunggu Approval/Proses: ${context.pendingOrders.size}")
                        appendLine("Opname Terbaru: ${context.recentOpnameSummary}")
                        if (context.recentSoAndRequisitionsSummary.isNotBlank()) {
                            appendLine("Alur Stock Opname & Pengajuan: ${context.recentSoAndRequisitionsSummary}")
                        }
                        appendLine("(Data omzet kasir, laba kotor, & audit log dibatasi khusus Manajemen)")
                    }
                    UserRole.KARYAWAN -> {
                        appendLine("Penjualan Pribadi Anda Hari Ini: ${rupiah.format(context.todayRevenue)} (${context.todayTransactions} transaksi)")
                        if (context.openBonSummary.isNotBlank()) {
                            appendLine("Bon Pelanggan Belum Lunas: ${context.openBonSummary}")
                        }
                        if (context.recentSoAndRequisitionsSummary.isNotBlank()) {
                            appendLine("Status Stock Opname Shift: ${context.recentSoAndRequisitionsSummary}")
                        }
                        appendLine("Menu Populer: ${context.topProductsSummary}")
                        appendLine("(Data HPP, laba kotor, harga beli bahan, equity gudang, omzet total toko & audit log dibatasi khusus Manajemen)")
                    }
                }
            }

            val documentMetaNote = attachedDocument?.let { doc ->
                "\n[Dokumen Terlampir: ${doc.fileName} | Format: ${doc.format.badgeLabel} (${doc.mimeType}) | Ukuran: ${DocumentAttachmentHelper.formatFileSize(doc.sizeBytes)}]"
            }.orEmpty()

            val contextualMessage = content("user") {
                if (attachedImage != null) {
                    image(attachedImage)
                }
                if (attachedDocument != null) {
                    val pdfBytes = attachedDocument.pdfBytes
                    val docText = attachedDocument.extractedText
                    if (pdfBytes != null) {
                        inlineData(pdfBytes, SupportedDocumentFormat.PDF.mimeType)
                    } else if (!docText.isNullOrBlank()) {
                        val headerText = buildString {
                            appendLine("Dokumen: ${attachedDocument.fileName} (${attachedDocument.format.badgeLabel})")
                            appendLine("---")
                            append(docText)
                        }
                        inlineData(headerText.toByteArray(Charsets.UTF_8), "text/plain")
                    }
                }
                text("$roleScopedMemory$documentMetaNote\nPertanyaan pengguna: $prompt")
            }

            val fullReply = runWithFallback { model ->
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(contextualMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartialUpdate(buffer.toString())
                    }
                }
                buffer.toString()
            }

            if (fullReply.isBlank()) {
                Result.failure(IllegalStateException("Model mengembalikan respons kosong."))
            } else {
                Result.success(fullReply)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI request timed out after fallback", e)
            Result.failure(Exception("Permintaan AI melebihi batas waktu. Silakan coba lagi.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI chat failed", e)
            Result.failure(e)
        }
    }
}
