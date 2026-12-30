package com.example.service.shiori

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.PlainErrors
import com.example.core.i18n.SaidText
import java.io.File

/**
 * Handles native Android printing (Save as PDF / physical printers via PrintManager)
 * and zero-permission HTML booklet export sharing via scoped FileProvider.
 */
object ShioriPrintManager {

    private val activePrintWebViews = java.util.Collections.synchronizedSet(mutableSetOf<WebView>())

    private fun cleanupWebView(view: WebView) {
        if (activePrintWebViews.remove(view)) {
            runCatching {
                view.stopLoading()
                view.destroy()
            }
        }
    }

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
        language: AppLanguage = AppLanguage.JA,
        onStatus: (String) -> Unit
    ) {
        val strings = AppLocalization.stringsFor(language)
        val safeHtml = ShioriHtmlSanitizer.sanitize(rawHtml, jobName, language)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null || context !is Activity) {
            onStatus(strings.extra.modalShioriPrintErrorFmt.format(SaidText.say("このスマホでは印刷を開けませんでした", language)))
            return
        }

        // What is posted to a view that is on no screen, as this one, never runs.
        val main = Handler(Looper.getMainLooper())
        val triggered = java.util.concurrent.atomic.AtomicBoolean(false)
        runCatching {
            val webView = WebView(context).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = true
                settings.loadsImagesAutomatically = true
            }
            val timeoutFallback = Runnable {
                if (triggered.compareAndSet(false, true)) {
                    cleanupWebView(webView)
                    onStatus(PlainErrors.plain(strings.extra.modalShioriPrintErrorFmt.format("Timeout"), language))
                }
            }
            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true

                override fun onPageFinished(view: WebView, url: String?) {
                    main.removeCallbacks(timeoutFallback)
                    if (!triggered.compareAndSet(false, true)) return
                    runCatching {
                        val safeJob = jobName.ifBlank { strings.appTitle }.take(48)
                        val delegate = view.createPrintDocumentAdapter(safeJob)
                        val adapter = object : android.print.PrintDocumentAdapter() {
                            override fun onStart() {
                                delegate.onStart()
                            }

                            override fun onLayout(
                                oldAttributes: PrintAttributes?,
                                newAttributes: PrintAttributes?,
                                cancellationSignal: android.os.CancellationSignal?,
                                callback: LayoutResultCallback?,
                                extras: android.os.Bundle?
                            ) {
                                delegate.onLayout(oldAttributes, newAttributes, cancellationSignal, callback, extras)
                            }

                            override fun onWrite(
                                pages: Array<out android.print.PageRange>?,
                                destination: android.os.ParcelFileDescriptor?,
                                cancellationSignal: android.os.CancellationSignal?,
                                callback: WriteResultCallback?
                            ) {
                                delegate.onWrite(pages, destination, cancellationSignal, callback)
                            }

                            override fun onFinish() {
                                runCatching { delegate.onFinish() }
                                main.post { cleanupWebView(view) }
                            }
                        }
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
                        onStatus(strings.extra.modalShioriPrintedToast)
                    }.onFailure { err ->
                        cleanupWebView(view)
                        onStatus(strings.extra.modalShioriPrintErrorFmt.format(err.localizedMessage ?: "Print"))
                    }
                }
            }
            activePrintWebViews.add(webView)
            main.postDelayed(timeoutFallback, 20_000L)
            webView.loadDataWithBaseURL("https://shiori.local/", safeHtml, "text/html", "UTF-8", null)
        }.onFailure { err ->
            onStatus(strings.extra.modalShioriPrintErrorFmt.format(err.localizedMessage ?: "WebView"))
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
        language: AppLanguage = AppLanguage.JA,
        onStatus: (String) -> Unit
    ) {
        val strings = AppLocalization.stringsFor(language)
        val safeHtml = ShioriHtmlSanitizer.sanitize(rawHtml, title, language)
        runCatching {
            val exportDir = File(context.cacheDir, "shiori_exports").apply { mkdirs() }
            val cutoffMs = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            exportDir.listFiles()?.forEach { old ->
                if (old.lastModified() < cutoffMs) runCatching { old.delete() }
            }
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
                putExtra(Intent.EXTRA_SUBJECT, "$title (${strings.modals.shioriStudioTitle})")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, strings.modals.shioriShareHtmlBtn).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            onStatus(strings.extra.modalShioriSavedToast)
        }.onFailure { err ->
            onStatus(strings.extra.modalShioriPrintErrorFmt.format(err.localizedMessage ?: "Export"))
        }
    }
}
