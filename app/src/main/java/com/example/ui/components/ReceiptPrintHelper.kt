package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

object ReceiptPrintHelper {

    fun printReceiptHtml(
        context: Context,
        html: String,
        jobName: String,
        onError: (String) -> Unit = {}
    ) {
        runCatching {
            val webView = WebView(context)
            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

                override fun onPageFinished(view: WebView?, url: String?) {
                    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    if (printManager == null || view == null) {
                        onError("Layanan cetak tidak tersedia pada perangkat ini.")
                        return
                    }
                    val adapter = view.createPrintDocumentAdapter(jobName)
                    printManager.print(
                        jobName,
                        adapter,
                        PrintAttributes.Builder()
                            .setMediaSize(PrintAttributes.MediaSize.ISO_A6)
                            .build()
                    )
                }
            }
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        }.onFailure { err ->
            onError(err.localizedMessage ?: "Gagal membuka dialog cetak.")
        }
    }

    fun shareReceiptText(context: Context, receiptText: String, receiptNo: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Struk Tumuwuh Cafe & Bar $receiptNo")
            putExtra(Intent.EXTRA_TEXT, receiptText)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Bagikan Struk"))
    }
}
