package com.example.service.shiori

import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import java.io.File

/**
 * Handles native Android printing (Save as PDF / physical printers via PrintManager)
 * and zero-permission HTML booklet export sharing via scoped FileProvider.
 */
object ShioriPrintManager {

    private val activePrintWebViews = java.util.Collections.synchronizedSet(mutableSetOf<WebView>())

    /**
     * Launches Android's native Print / Save-as-PDF spooler for the given sanitized HTML booklet.
     * Uses a locked-down offscreen WebView (no JS, no file/network access) to paginate cleanly.
     */
    fun printHtmlBooklet(
        context: Context,
        jobName: String,
        rawHtml: String,
        paperSize: ShioriPaperSize = ShioriPaperSize.A4_PORTRAIT,
        monochrome: Boolean = false,
        onStatus: (String) -> Unit
    ) {
        val safeHtml = ShioriHtmlSanitizer.sanitize(rawHtml, jobName)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            onStatus("この端末ではAndroid印刷サービスを利用できません")
            return
        }

        val triggered = java.util.concurrent.atomic.AtomicBoolean(false)
        runCatching {
            val webView = WebView(context).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = true
                settings.loadsImagesAutomatically = true
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true

                    override fun onPageFinished(view: WebView, url: String?) {
                        if (!triggered.compareAndSet(false, true)) return
                        runCatching {
                            val safeJob = jobName.ifBlank { "旅のしおり" }.take(48)
                            val adapter = view.createPrintDocumentAdapter(safeJob)
                            val mediaSize = when (paperSize) {
                                ShioriPaperSize.A4_PORTRAIT -> PrintAttributes.MediaSize.ISO_A4
                                ShioriPaperSize.A4_LANDSCAPE -> PrintAttributes.MediaSize.ISO_A4.asLandscape()
                                ShioriPaperSize.A5_BOOKLET -> PrintAttributes.MediaSize.ISO_A5
                            }
                            val attrs = PrintAttributes.Builder()
                                .setMediaSize(mediaSize)
                                .setColorMode(
                                    if (monochrome) PrintAttributes.COLOR_MODE_MONOCHROME
                                    else PrintAttributes.COLOR_MODE_COLOR
                                )
                                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                                .build()
                            printManager.print(safeJob, adapter, attrs)
                            onStatus("印刷 / PDF保存ダイアログを開きました")
                        }.onFailure { err ->
                            onStatus("印刷ジョブの作成に失敗しました: ${err.localizedMessage ?: "不明なエラー"}")
                        }
                        view.postDelayed({
                            activePrintWebViews.remove(view)
                        }, 15_000L)
                    }
                }
            }
            activePrintWebViews.add(webView)
            webView.loadDataWithBaseURL("https://shiori.local/", safeHtml, "text/html", "UTF-8", null)
        }.onFailure { err ->
            onStatus("印刷プレビューの初期化に失敗しました: ${err.localizedMessage ?: "不明なエラー"}")
        }
    }

    /**
     * Exports the sanitized self-contained HTML booklet into the app cache directory and shares it
     * using FileProvider (zero storage permissions required).
     */
    fun shareHtmlBookletFile(
        context: Context,
        title: String,
        rawHtml: String,
        onStatus: (String) -> Unit
    ) {
        val safeHtml = ShioriHtmlSanitizer.sanitize(rawHtml, title)
        runCatching {
            val exportDir = File(context.cacheDir, "shiori_exports").apply { mkdirs() }
            val safeFileBase = title
                .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
                .trim('_')
                .ifBlank { "travel_shiori" }
                .take(40)
            val file = File(exportDir, "${safeFileBase}.html")
            file.writeText(safeHtml, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/html"
                putExtra(Intent.EXTRA_SUBJECT, "$title (旅のしおり HTML)")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "しおりHTMLを共有・保存").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            onStatus("HTMLしおりファイルを共有メニューへ送りました")
        }.onFailure { err ->
            onStatus("HTMLファイルの書き出しに失敗しました: ${err.localizedMessage ?: "不明なエラー"}")
        }
    }
}
