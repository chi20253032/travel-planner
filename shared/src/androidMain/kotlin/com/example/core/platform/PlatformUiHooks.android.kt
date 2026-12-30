package com.example.core.platform

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.Uri
import android.os.BatteryManager
import android.os.Debug
import android.os.Environment
import android.os.StatFs
import android.speech.tts.TextToSpeech
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.bcp47Locale
import com.example.service.RealDeviceTelemetry
import com.example.service.shiori.ShioriHtmlSanitizer
import com.example.service.shiori.ShioriPaperSize
import com.example.ui.state.TravelPlannerController
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * Callback registry populated by `:app`'s MainActivity so shared Compose Multiplatform
 * screens in `:shared/commonMain` can trigger Android resources, Jetpack Activity launchers,
 * Coil/Lottie, PrintManager, Shizuku UI, and Bluetooth SPP without coupling `:shared` to `:app`.
 */
object PlatformAndroidUiBridge {
    var backHandlerProvider: (@Composable (enabled: Boolean, onProgress: ((Float?) -> Unit)?, onBack: () -> Unit) -> Unit)? = null
    var splashEmblemProvider: (@Composable (Modifier) -> Unit)? = null
    var heroBannerProvider: (@Composable (String, Modifier) -> Unit)? = null
    var imagePickerProvider: (@Composable (Int, Boolean, (List<PickedMediaResult>) -> Unit) -> () -> Unit)? = null
    var voiceInputProvider: (@Composable (onHeard: (String) -> Unit, onUnavailable: () -> Unit) -> () -> Unit)? = null
    var photoImageProvider: (@Composable (String, String?, Modifier, whole: Boolean) -> Unit)? = null
    var jsonExporterProvider: (@Composable ((Boolean, String?) -> Unit) -> (String, String) -> Unit)? = null
    var jsonImporterProvider: (@Composable ((String) -> Unit, (String) -> Unit) -> () -> Unit)? = null
    var bluetoothSectionProvider: (@Composable (TravelPlannerController, List<Int>, Modifier) -> Unit)? = null
    var keepAndroidOpenBannerProvider: (@Composable ((String) -> Unit, Modifier) -> Unit)? = null
    var keepAndroidOpenCardProvider: (@Composable ((String) -> Unit, Modifier) -> Unit)? = null
    var shizukuSectionProvider: (@Composable (TravelPlannerController, Modifier) -> Unit)? = null
    var printShioriHandler: ((Context, String, String, ShioriPaperSize, Boolean, AppLanguage, (String) -> Unit) -> Unit)? = null
    var shareShioriHandler: ((Context, String, String, AppLanguage, (String) -> Unit) -> Unit)? = null
    var isPromotedLiveUpdatesSupportedProvider: (() -> Boolean)? = null
    var openPromotedNotificationSettingsHandler: ((Context) -> Unit)? = null
    var pinTripWidgetHandler: ((Context) -> Boolean)? = null
    var bathNoticeHandler: ((Context, atMs: Long?, title: String, body: String, AppLanguage) -> Boolean)? = null
    var genericFileExporterProvider: (@Composable (mimeType: String, onResult: (Boolean, String?) -> Unit) -> (String, String) -> Unit)? = null
    var genericFileImporterProvider: (@Composable (onLoaded: (String, String?, String?) -> Unit, onError: (String) -> Unit) -> () -> Unit)? = null
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onProgress: ((Float?) -> Unit)?, onBack: () -> Unit) {
    PlatformAndroidUiBridge.backHandlerProvider?.invoke(enabled, onProgress, onBack)
}

@Composable
actual fun PlatformSplashEmblem(modifier: Modifier) {
    PlatformAndroidUiBridge.splashEmblemProvider?.invoke(modifier)
}

@Composable
actual fun PlatformHeroBannerImage(contentDescription: String, modifier: Modifier) {
    PlatformAndroidUiBridge.heroBannerProvider?.invoke(contentDescription, modifier)
}

@Composable
actual fun rememberPlatformImagePicker(
    maxItems: Int,
    includeBase64: Boolean,
    onPicked: (List<PickedMediaResult>) -> Unit
): () -> Unit {
    return PlatformAndroidUiBridge.imagePickerProvider?.invoke(maxItems, includeBase64, onPicked) ?: {}
}

@Composable
actual fun rememberPlatformVoiceInput(onHeard: (String) -> Unit, onUnavailable: () -> Unit): (() -> Unit)? =
    PlatformAndroidUiBridge.voiceInputProvider?.invoke(onHeard, onUnavailable)

@Composable
actual fun PlatformPhotoImage(
    uriString: String,
    contentDescription: String?,
    modifier: Modifier,
    whole: Boolean
) {
    val renderer = PlatformAndroidUiBridge.photoImageProvider
    if (renderer != null) {
        renderer(uriString, contentDescription, modifier, whole)
    } else {
        Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

/** Not in the cache of the system, which is emptied just when storage is short, as on a trip full of photos. */
private val mapTiles by lazy { PlatformAndroidBridge.contextOrNull()?.let { MapTiles(java.io.File(it.noBackupFilesDir, "map_tiles")) } }

@Composable
actual fun PlatformOsmTileImage(
    x: Int,
    y: Int,
    z: Int,
    contentDescription: String,
    modifier: Modifier
) {
    StoredTile(mapTiles, x, y, z, contentDescription, modifier) { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
}

@Composable
actual fun PlatformHtmlPreviewBox(
    html: String,
    unavailableMessage: String,
    language: AppLanguage,
    modifier: Modifier
) {
    val safeHtml = remember(html, language) {
        ShioriHtmlSanitizer.sanitize(html, language = language)
    }
    var initError by remember { mutableStateOf<String?>(null) }

    if (initError != null) {
        Box(
            modifier = modifier
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = unavailableMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        AndroidView(
            factory = { ctx ->
                runCatching {
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.blockNetworkLoads = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                        }
                    }
                }.getOrElse { err ->
                    initError = err.localizedMessage ?: unavailableMessage
                    android.widget.FrameLayout(ctx)
                }
            },
            update = { view ->
                val webView = view as? WebView ?: return@AndroidView
                if (webView.tag != safeHtml) {
                    webView.tag = safeHtml
                    webView.loadDataWithBaseURL("https://shiori.local/", safeHtml, "text/html", "UTF-8", null)
                }
            },
            onRelease = { view ->
                (view as? WebView)?.let { webView ->
                    runCatching {
                        webView.stopLoading()
                        webView.destroy()
                    }
                }
            },
            modifier = modifier
        )
    }
}

private fun isAllowedBrowserUrl(rawUrl: String): Boolean {
    val scheme = runCatching { Uri.parse(rawUrl).scheme?.lowercase() }.getOrNull()
    return scheme == "https" || scheme == "http"
}

@Composable
actual fun PlatformWebBrowserContent(
    url: String,
    fallbackMessage: String,
    modifier: Modifier
) {
    val context = LocalContext.current
    val isSafeUrl = remember(url) { isAllowedBrowserUrl(url) }
    var webViewError by remember(url) {
        mutableStateOf(if (isSafeUrl) null else fallbackMessage)
    }
    if (webViewError != null) {
        Text(
            text = "$webViewError ($fallbackMessage)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = modifier
        )
    } else {
        var canGoBack by remember(url) { mutableStateOf(false) }
        val createdWebView = remember(url) {
            runCatching {
                WebView(context).apply {
                    @Suppress("SetJavaScriptEnabled")
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    // Many pages stay blank without a place to remember things in.
                    settings.domStorageEnabled = true
                    webViewClient = object : WebViewClient() {
                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                            canGoBack = view?.canGoBack() == true
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            return !isAllowedBrowserUrl(target)
                        }
                    }
                    loadUrl(url)
                }
            }.getOrElse { err ->
                webViewError = err.localizedMessage ?: fallbackMessage
                null
            }
        }
        if (createdWebView != null) {
            // Back goes to the page before, and only from the first one out of the window.
            PlatformBackHandler(enabled = canGoBack) { createdWebView.goBack() }
            AndroidView(
                factory = { createdWebView },
                onRelease = { webView ->
                    runCatching {
                        webView.stopLoading()
                        webView.destroy()
                    }
                },
                modifier = modifier.clip(RoundedCornerShape(22.dp))
            )
        }
    }
}

@Composable
actual fun rememberPlatformTtsPlayer(
    language: AppLanguage,
    onError: (String) -> Unit
): PlatformTtsPlayer {
    val context = LocalContext.current
    val locale = AppLocalization.stringsFor(language).bcp47Locale()
    val currentOnError by rememberUpdatedState(onError)
    var ttsReady by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        var disposed = false
        var localEngine: TextToSpeech? = null
        runCatching {
            localEngine = TextToSpeech(context.applicationContext) { status ->
                if (!disposed && status == TextToSpeech.SUCCESS) {
                    runCatching { localEngine?.language = locale }
                    ttsReady = true
                }
            }
            ttsEngine = localEngine
        }
        onDispose {
            disposed = true
            ttsReady = false
            runCatching {
                localEngine?.stop()
                localEngine?.shutdown()
            }
            if (ttsEngine === localEngine) ttsEngine = null
        }
    }

    LaunchedEffect(locale, ttsReady) {
        if (ttsReady) {
            runCatching { ttsEngine?.language = locale }
        }
    }

    return remember(ttsReady, locale) {
        PlatformTtsPlayer(
            isReady = ttsReady,
            speak = { text, rate ->
                val engine = ttsEngine
                if (ttsReady && engine != null) {
                    runCatching {
                        if (engine.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) {
                            currentOnError(com.example.core.i18n.SaidText.say("スマホに日本語の声が入っていません。設定の「テキスト読み上げ」で入れられます", language))
                            return@runCatching false
                        }
                        engine.setSpeechRate(rate)
                        com.example.domain.PlaceGuide.pieces(text).mapIndexed { i, piece ->
                            engine.speak(piece, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "travel_tts_$i")
                        }.all { it == TextToSpeech.SUCCESS }
                    }.getOrElse {
                        currentOnError(it.localizedMessage ?: "TTS")
                        false
                    }
                } else {
                    false
                }
            },
            stop = { runCatching { ttsEngine?.stop() } }
        )
    }
}

@Composable
actual fun rememberPlatformRotationSensor(highRate: Boolean): Pair<Pair<Float, Float>, Boolean> {
    val context = LocalContext.current
    var yawDeg by remember { mutableFloatStateOf(0f) }
    var pitchDeg by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(true) }

    DisposableEffect(context, highRate) {
        val sm = runCatching { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }.getOrNull()
        val rot = runCatching { sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }.getOrNull()
        if (sm == null || rot == null) {
            hasSensor = false
            onDispose { }
        } else {
            val listener = object : SensorEventListener {
                val rMat = FloatArray(9)
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                        runCatching {
                            SensorManager.getRotationMatrixFromVector(rMat, event.values)
                            // The columns of the matrix are the sides of the phone: its right, its top edge, and what looks
                            // out of the screen. Whoever looks around sees what lies behind the phone. A compass goes by the
                            // top edge while it lies in the hand and by what is behind it once it is held up; both together
                            // never lose their direction, as the usual angles do when the phone stands upright.
                            val (east, north, up) = if (highRate) Triple(-rMat[2], -rMat[5], -rMat[8]) else Triple(rMat[1] - rMat[2], rMat[4] - rMat[5], 0f)
                            yawDeg = ((atan2(east, north) * 180.0 / PI).toFloat() + 360f) % 360f
                            pitchDeg = (asin(up.coerceIn(-1f, 1f)) * 180.0 / PI).toFloat()
                        }
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            val delay = if (highRate) SensorManager.SENSOR_DELAY_GAME else SensorManager.SENSOR_DELAY_UI
            runCatching { sm.registerListener(listener, rot, delay) }
                .onFailure { hasSensor = false }
            onDispose { runCatching { sm.unregisterListener(listener) } }
        }
    }

    return (yawDeg to pitchDeg) to hasSensor
}

@Composable
actual fun PlatformEmergencyToneEffect(active: Boolean) {
    DisposableEffect(active) {
        val sound = if (active) runCatching(::whistle).getOrNull() else null
        onDispose {
            runCatching {
                sound?.stop()
                sound?.release()
            }
        }
    }
}

/** Goes on until it is stopped. The tone of the system that was used before fell silent after four and a half seconds. */
private fun whistle(): AudioTrack {
    val samples = com.example.domain.Whistle.samples()
    return AudioTrack.Builder()
        // As an alarm it is heard with the phone on silent too.
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .setAudioFormat(
            AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(com.example.domain.Whistle.RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
        )
        .setBufferSizeInBytes(samples.size * 2)
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build().apply {
            write(samples, 0, samples.size)
            setLoopPoints(0, samples.size, -1)
            play()
        }
}

actual fun platformCheckNetworkStatus(language: AppLanguage): Triple<String, String, String> {
    val strings = AppLocalization.stringsFor(language)
    val ctx = PlatformAndroidBridge.contextOrNull() ?: return Triple(strings.extra.netOfflineChip, "alert_red", "danger")
    val cap = runCatching {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        cm?.getNetworkCapabilities(cm.activeNetwork)
    }.getOrNull()
    return when {
        cap == null -> Triple(strings.extra.netOfflineChip, "alert_red", "danger")
        !cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> Triple(strings.extra.netCellularSlowChip, "warn_amber", "warn")
        else -> Triple(strings.extra.netCellularOkChip, "check_green", "success")
    }
}

actual fun platformCollectDeviceTelemetry(language: AppLanguage): RealDeviceTelemetry {
    val strings = AppLocalization.stringsFor(language)
    val ctx = PlatformAndroidBridge.contextOrNull()
    val batteryIntent = ctx?.let {
        runCatching { it.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
    }
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val batteryPct = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt().coerceIn(0, 100) else 0
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val tempC = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f

    val cap = ctx?.let {
        runCatching {
            val cm = it.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            cm?.getNetworkCapabilities(cm.activeNetwork)
        }.getOrNull()
    }
    val networkLabel = when {
        cap == null -> strings.extra.netOfflineChip
        cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> strings.extra.netWifiChip
        cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
            if (cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) strings.extra.netCellularOkChip else strings.extra.netCellularSlowChip
        }
        cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> strings.extra.netEthernetChip
        else -> strings.extra.netOtherChip
    }
    val downstreamMbps = (cap?.linkDownstreamBandwidthKbps ?: 0) / 1000f

    val runtime = Runtime.getRuntime()
    val jvmUsedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024f * 1024f)
    val jvmMaxMb = runtime.maxMemory() / (1024f * 1024f)
    val nativeHeapMb = runCatching { Debug.getNativeHeapAllocatedSize() / (1024f * 1024f) }.getOrDefault(0f)
    val freeGb = runCatching {
        val statFs = StatFs(Environment.getDataDirectory().path)
        (statFs.availableBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
    }.getOrDefault(0f)
    val uid = ctx?.applicationInfo?.uid ?: 0
    val rxBytes = if (uid > 0) runCatching { TrafficStats.getUidRxBytes(uid).let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0L else it } }.getOrDefault(0L) else 0L
    val txBytes = if (uid > 0) runCatching { TrafficStats.getUidTxBytes(uid).let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0L else it } }.getOrDefault(0L) else 0L

    return RealDeviceTelemetry(
        batteryPercent = batteryPct,
        isCharging = isCharging,
        batteryTempCelsius = tempC,
        networkLabel = networkLabel,
        networkDownstreamMbps = downstreamMbps,
        jvmUsedMb = jvmUsedMb,
        jvmMaxMb = jvmMaxMb,
        nativeHeapMb = nativeHeapMb,
        internalFreeGb = freeGb,
        rxTotalMb = rxBytes / (1024f * 1024f),
        txTotalMb = txBytes / (1024f * 1024f)
    )
}

actual fun platformShareMarkdownText(
    title: String,
    markdown: String,
    chooserTitle: String,
    onDone: () -> Unit,
    onError: () -> Unit
) {
    val ctx = PlatformAndroidBridge.contextOrNull()
    if (ctx == null) {
        onError()
        return
    }
    runCatching {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, markdown)
        }
        ctx.startActivity(Intent.createChooser(sendIntent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        onDone()
    }.onFailure { onError() }
}

@Composable
actual fun rememberPlatformJsonExporter(
    onResult: (ok: Boolean, errorMessage: String?) -> Unit
): (defaultFileName: String, jsonContent: String) -> Unit {
    return PlatformAndroidUiBridge.jsonExporterProvider?.invoke(onResult) ?: { _, _ -> onResult(false, "Unavailable") }
}

@Composable
actual fun rememberPlatformJsonImporter(
    onLoaded: (String) -> Unit,
    onError: (String) -> Unit
): () -> Unit {
    return PlatformAndroidUiBridge.jsonImporterProvider?.invoke(onLoaded, onError) ?: {}
}

actual fun platformPrintShioriHtml(
    jobName: String,
    rawHtml: String,
    paperSize: ShioriPaperSize,
    monochrome: Boolean,
    language: AppLanguage,
    onStatus: (String) -> Unit
) {
    val ctx = PlatformAndroidBridge.contextOrNull() ?: return
    PlatformAndroidUiBridge.printShioriHandler?.invoke(ctx, jobName, rawHtml, paperSize, monochrome, language, onStatus)
}

actual fun platformShareShioriHtml(
    title: String,
    rawHtml: String,
    language: AppLanguage,
    onStatus: (String) -> Unit
) {
    val ctx = PlatformAndroidBridge.contextOrNull() ?: return
    PlatformAndroidUiBridge.shareShioriHandler?.invoke(ctx, title, rawHtml, language, onStatus)
}

actual fun platformCallEmergencyPhone(phoneNumber: String, onUnavailable: () -> Unit) {
    val ctx = PlatformAndroidBridge.contextOrNull()
    if (ctx == null) {
        onUnavailable()
        return
    }
    runCatching {
        ctx.startActivity(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneNumber")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure { onUnavailable() }
}

@Composable
actual fun PlatformBluetoothSyncSection(
    controller: TravelPlannerController,
    selectedPlanIds: List<Int>,
    modifier: Modifier
) {
    PlatformAndroidUiBridge.bluetoothSectionProvider?.invoke(controller, selectedPlanIds, modifier)
}

@Composable
actual fun PlatformKeepAndroidOpenBanner(
    onShowToast: (String) -> Unit,
    modifier: Modifier
) {
    PlatformAndroidUiBridge.keepAndroidOpenBannerProvider?.invoke(onShowToast, modifier)
}

@Composable
actual fun PlatformKeepAndroidOpenCard(
    onShowToast: (String) -> Unit,
    modifier: Modifier
) {
    PlatformAndroidUiBridge.keepAndroidOpenCardProvider?.invoke(onShowToast, modifier)
}

@Composable
actual fun PlatformShizukuUpdaterSection(
    controller: TravelPlannerController,
    modifier: Modifier
) {
    PlatformAndroidUiBridge.shizukuSectionProvider?.invoke(controller, modifier)
}

actual fun platformIsPromotedLiveUpdatesSupported(): Boolean =
    PlatformAndroidUiBridge.isPromotedLiveUpdatesSupportedProvider?.invoke() ?: false

actual fun platformOpenPromotedNotificationSettings() {
    val ctx = PlatformAndroidBridge.contextOrNull() ?: return
    PlatformAndroidUiBridge.openPromotedNotificationSettingsHandler?.invoke(ctx)
}

actual fun platformPinTripWidget(): Boolean {
    val ctx = PlatformAndroidBridge.contextOrNull() ?: return false
    return runCatching { PlatformAndroidUiBridge.pinTripWidgetHandler?.invoke(ctx) }.getOrNull() ?: false
}

actual fun platformBathNotice(atMs: Long?, title: String, body: String, language: AppLanguage): Boolean {
    val ctx = PlatformAndroidBridge.contextOrNull() ?: return false
    return PlatformAndroidUiBridge.bathNoticeHandler?.invoke(ctx, atMs, title, body, language) ?: false
}

actual fun platformDeviceName(): String =
    "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} / Android ${android.os.Build.VERSION.RELEASE}"

@Composable
actual fun Modifier.platformClickableCursor(enabled: Boolean): Modifier = this

@Composable
actual fun PlatformLazyVerticalScrollbar(
    state: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier
) {
    // Touch scrolling on Android uses native edge-glow and fast-scroll gestures.
}

@Composable
actual fun PlatformVerticalScrollbar(
    state: androidx.compose.foundation.ScrollState,
    modifier: Modifier
) {
    // Touch scrolling on Android uses native edge-glow.
}

actual fun platformIsDesktopTarget(): Boolean = false

actual fun platformOpenDetachedWindow(featureKey: String): Boolean = false

@Composable
actual fun rememberPlatformFileExporter(
    mimeType: String,
    dialogTitle: String,
    onResult: (ok: Boolean, errorMessage: String?) -> Unit
): (defaultFileName: String, content: String) -> Unit {
    return PlatformAndroidUiBridge.genericFileExporterProvider?.invoke(mimeType, onResult)
        ?: { _, _ -> onResult(false, "Unavailable") }
}

@Composable
actual fun rememberPlatformGenericFileImporter(
    onLoaded: (fileName: String, textContent: String?, imageBase64: String?) -> Unit,
    onError: (String) -> Unit
): () -> Unit {
    return PlatformAndroidUiBridge.genericFileImporterProvider?.invoke(onLoaded, onError) ?: {}
}


actual val isWallpaperColorAvailable: Boolean = true
