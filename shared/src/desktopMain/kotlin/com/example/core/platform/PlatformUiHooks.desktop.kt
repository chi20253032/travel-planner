package com.example.core.platform

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.LocalAppStrings
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.LiquidGlassCard
import com.example.service.RealDeviceTelemetry
import com.example.service.shiori.ShioriHtmlSanitizer
import com.example.service.shiori.ShioriPaperSize
import com.example.shared.AppBuildInfo
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.util.Base64
import java.util.Locale
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import com.example.core.i18n.bcp47Locale
import kotlin.math.roundToInt
import kotlin.concurrent.thread

private object DesktopResourceHelper

object PlatformDesktopUiBridge {
    @Volatile
    var openDetachedWindowHandler: ((featureKey: String) -> Boolean)? = null
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onProgress: ((Float?) -> Unit)?, onBack: () -> Unit) {
    // Desktop window navigation relies on top bar/ESC/modals rather than Android system back gesture.
}

@Composable
actual fun PlatformSplashEmblem(modifier: Modifier) {
    val tokens = LocalLiquidGlassTokens.current
    val inf = rememberInfiniteTransition(label = "desktop_splash_emblem")
    val spin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing), RepeatMode.Restart),
        label = "desktop_compass_spin"
    )
    val pulse by inf.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "desktop_compass_pulse"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.minDimension <= 2f) return@Canvas
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.36f * pulse
            drawCircle(
                brush = Brush.radialGradient(tokens.accentGradient.map { it.copy(alpha = 0.25f) } + Color.Transparent),
                radius = size.minDimension * 0.45f,
                center = center
            )
            rotate(spin, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(tokens.accentGradient + tokens.accentGradient.first()),
                    startAngle = 0f,
                    sweepAngle = 290f,
                    useCenter = false,
                    style = Stroke(width = 6f, cap = StrokeCap.Round),
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f)
                )
            }
        }
        CustomGlyphIcon(glyph = "travel_plane", size = 46.dp, tintOverride = Color.White)
    }
}

@Composable
actual fun PlatformHeroBannerImage(
    contentDescription: String,
    modifier: Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    val heroBitmap = remember {
        runCatching {
            val cl = Thread.currentThread().contextClassLoader ?: DesktopResourceHelper::class.java.classLoader
            cl?.getResourceAsStream("drawable/img_travel_banner.jpg")?.use { stream ->
                SkiaImage.makeFromEncoded(stream.readBytes()).toComposeImageBitmap()
            }
        }.getOrNull()
    }
    if (heroBitmap != null) {
        Image(
            bitmap = heroBitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(
                Brush.linearGradient(tokens.accentGradient)
            )
        )
    }
}

/** A picture for the AI to read: as it is while it is small, else drawn smaller, still sharp enough for small print. */
fun pictureToRead(file: File): ByteArray? = runCatching {
    if (file.length() <= 4L * 1024L * 1024L) return file.readBytes()
    val picture = javax.imageio.ImageIO.read(file) ?: return if (file.length() <= 12L * 1024L * 1024L) file.readBytes() else null
    val k = minOf(1.0, 2600.0 / maxOf(picture.width, picture.height))
    val small = java.awt.image.BufferedImage((picture.width * k).toInt().coerceAtLeast(1), (picture.height * k).toInt().coerceAtLeast(1), java.awt.image.BufferedImage.TYPE_INT_RGB)
    small.createGraphics().run {
        setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        drawImage(picture, 0, 0, small.width, small.height, java.awt.Color.WHITE, null)
        dispose()
    }
    java.io.ByteArrayOutputStream().also { javax.imageio.ImageIO.write(small, "jpg", it) }.toByteArray()
}.getOrNull()

private const val PICTURES = "*.png;*.jpg;*.jpeg;*.webp"

/**
 * The window of the system for choosing a file, in front of ours and in the words of the app. Windows ignores the
 * filter that Java offers, but takes a pattern in place of a name; elsewhere it is the other way round.
 */
fun fileWindow(title: String, language: AppLanguage, save: String? = null, only: String? = null, several: Boolean = false): FileDialog {
    val ours = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow as? Frame
    val windows = System.getProperty("os.name").orEmpty().startsWith("Windows")
    return FileDialog(ours, com.example.core.i18n.SaidText.say(title, language), if (save != null) FileDialog.SAVE else FileDialog.LOAD).apply {
        isMultipleMode = several
        when {
            save != null -> file = save
            only != null && windows -> file = only
            only != null -> only.split(";").map { it.removePrefix("*") }.let { ends ->
                setFilenameFilter { _, name -> ends.any { name.endsWith(it, ignoreCase = true) } }
            }
        }
        isVisible = true
    }
}

@Composable
actual fun rememberPlatformImagePicker(
    maxItems: Int,
    includeBase64: Boolean,
    onPicked: (List<PickedMediaResult>) -> Unit
): () -> Unit {
    val scope = rememberCoroutineScope()
    val language = LocalAppStrings.current.language
    return remember(maxItems, includeBase64, language) {
        {
            scope.launch(Dispatchers.IO) {
                val results = runCatching {
                    val dialog = fileWindow("写真を選ぶ", language, only = PICTURES, several = maxItems > 1)
                    dialog.files.take(maxItems).mapNotNull { file ->
                        val b64 = if (includeBase64) {
                            pictureToRead(file)?.let { Base64.getEncoder().encodeToString(it) }
                        } else null
                        PickedMediaResult(file.toURI().toString(), b64)
                    }
                }.getOrDefault(emptyList())
                if (results.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        onPicked(results)
                    }
                }
            }
        }
    }
}

@Composable
actual fun rememberPlatformVoiceInput(onHeard: (String) -> Unit, onUnavailable: () -> Unit): (() -> Unit)? = null

@Composable
actual fun PlatformPhotoImage(
    uriString: String,
    contentDescription: String?,
    modifier: Modifier,
    whole: Boolean
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, uriString) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = when {
                    uriString.startsWith("http://") || uriString.startsWith("https://") -> {
                        val conn = (URI(uriString).toURL().openConnection() as HttpURLConnection).apply {
                            connectTimeout = 8000
                            readTimeout = 8000
                            setRequestProperty("User-Agent", "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}")
                        }
                        try {
                            conn.inputStream.use { it.readNBytes(8 * 1024 * 1024) }
                        } finally {
                            conn.disconnect()
                        }
                    }
                    uriString.startsWith("file:") -> {
                        val f = File(URI(uriString))
                        if (f.length() > 16L * 1024L * 1024L) ByteArray(0) else f.readBytes()
                    }
                    else -> {
                        val f = File(uriString)
                        if (f.length() > 16L * 1024L * 1024L) ByteArray(0) else f.readBytes()
                    }
                }
                if (bytes.isEmpty()) null else SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
            }.getOrNull()
        }
    }

    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = contentDescription,
            contentScale = if (whole) ContentScale.Fit else ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            CustomGlyphIcon(glyph = "camera", size = 28.dp)
        }
    }
}

private val mapTiles by lazy {
    val home = System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }?.let { File(it, "FamilyTravelPlanner") }
        ?: File(System.getProperty("user.home", "."), ".family_travel_planner")
    MapTiles(File(home, "map_tiles"))
}

@Composable
actual fun PlatformOsmTileImage(
    x: Int,
    y: Int,
    z: Int,
    contentDescription: String,
    modifier: Modifier
) {
    StoredTile(mapTiles, x, y, z, contentDescription, modifier) { SkiaImage.makeFromEncoded(it).toComposeImageBitmap() }
}

@Composable
actual fun PlatformHtmlPreviewBox(
    html: String,
    unavailableMessage: String,
    language: AppLanguage,
    modifier: Modifier
) {
    val strings = LocalAppStrings.current
    val tokens = LocalLiquidGlassTokens.current
    val safeHtml = remember(html, language) { ShioriHtmlSanitizer.sanitize(html, language = language) }
    val extractedTitle = remember(safeHtml) {
        Regex("""<title>(.*?)</title>""", RegexOption.IGNORE_CASE).find(safeHtml)?.groupValues?.getOrNull(1)
            ?.ifBlank { strings.modals.shioriStudioTitle } ?: strings.modals.shioriStudioTitle
    }
    val plainExcerpt = remember(safeHtml) {
        safeHtml
            .replace(Regex("""<style[\s\S]*?</style>""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""<svg[\s\S]*?</svg>""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""<[^>]+>"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(500)
    }

    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        strong = true,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = extractedTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                ExpressiveBadgeChip(
                    text = com.example.core.i18n.said("文章の下見"),
                    selected = true
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = if (tokens.isDark) 0.08f else 0.72f))
                    .border(1.dp, tokens.glassBorderStart.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = plainExcerpt.ifBlank { unavailableMessage },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            ExpressiveGradientButton(
                text = strings.modals.shioriPrintBtn,
                icon = Icons.Default.Print,
                onClick = {
                    val temp = File(System.getProperty("java.io.tmpdir"), "family_shiori_preview.html")
                    runCatching {
                        temp.writeText(safeHtml, Charsets.UTF_8)
                        platformOpenExternalUrl(temp.toURI().toString())
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
actual fun PlatformWebBrowserContent(
    url: String,
    fallbackMessage: String,
    modifier: Modifier
) {
    val strings = LocalAppStrings.current
    LiquidGlassCard(modifier = modifier, cornerRadius = 22.dp, strong = true) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CustomGlyphIcon(glyph = "globe", size = 40.dp)
            Spacer(Modifier.height(10.dp))
            Text(url, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
            ExpressiveGradientButton(
                text = strings.modals.browserOpenExternalBtn,
                icon = Icons.Default.OpenInBrowser,
                onClick = { platformOpenExternalUrl(url) }
            )
        }
    }
}

/**
 * The command that reads [file] aloud. The text goes by a file, never inside the command: PowerShell takes the curly
 * quotes of an article for its own, and would run what stands behind them.
 */
fun spokenBy(isWindows: Boolean, file: File, rate: Float, languageTag: String): List<String> {
    if (!isWindows) return listOf("say", "-r", (180 * rate).toInt().toString(), "-f", file.absolutePath)
    val speed = ((rate - 1.0f) * 10f).roundToInt().coerceIn(-6, 6)
    val script = "Add-Type -AssemblyName System.Speech; " +
        "\$s=New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
        "try { \$s.SelectVoiceByHints('NotSet','NotSet',0,[Globalization.CultureInfo]'$languageTag') } catch {}; " +
        "\$s.Rate=$speed; \$s.Speak([IO.File]::ReadAllText([Text.Encoding]::UTF8.GetString([Convert]::FromBase64String('" +
        Base64.getEncoder().encodeToString(file.absolutePath.toByteArray()) + "'))))"
    return listOf("powershell.exe", "-NoProfile", "-EncodedCommand", Base64.getEncoder().encodeToString(script.toByteArray(Charsets.UTF_16LE)))
}

@Composable
actual fun rememberPlatformTtsPlayer(
    language: AppLanguage,
    onError: (String) -> Unit
): PlatformTtsPlayer {
    val speechHolder = remember { arrayOfNulls<Process>(1) }
    DisposableEffect(Unit) {
        onDispose { runCatching { speechHolder[0]?.destroyForcibly() } }
    }
    val isWindows = remember { System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT).contains("win") }
    return remember(language, isWindows) {
        PlatformTtsPlayer(
            isReady = true,
            speak = { text, rate ->
                runCatching {
                    speechHolder[0]?.destroyForcibly()
                    val file = File.createTempFile("guide", ".txt").apply { deleteOnExit(); writeText(text) }
                    speechHolder[0] = ProcessBuilder(spokenBy(isWindows, file, rate, AppLocalization.stringsFor(language).bcp47Locale().toLanguageTag())).start()
                    true
                }.getOrElse {
                    onError(com.example.core.i18n.SaidText.say("このパソコンでは声を出せませんでした", language))
                    false
                }
            },
            stop = {
                runCatching { speechHolder[0]?.destroyForcibly() }
                speechHolder[0] = null
            }
        )
    }
}

@Composable
actual fun rememberPlatformRotationSensor(highRate: Boolean): Pair<Pair<Float, Float>, Boolean> {
    return (0f to 0f) to false
}

@Composable
actual fun PlatformEmergencyToneEffect(active: Boolean) {
    DisposableEffect(active) {
        val running = AtomicBoolean(active)
        var bgThread: Thread? = null
        if (active) {
            bgThread = thread(isDaemon = true, name = "sos-tone-desktop") {
                runCatching {
                    val format = AudioFormat(com.example.domain.Whistle.RATE.toFloat(), 16, 1, true, false)
                    val line = AudioSystem.getSourceDataLine(format)
                    line.open(format, 8_192)
                    line.start()
                    val sound = com.example.domain.Whistle.samples().let { heard -> ByteArray(heard.size * 2) { i -> (heard[i / 2].toInt() shr (8 * (i % 2))).toByte() } }
                    var at = 0
                    while (running.get()) {
                        val piece = minOf(2_048, sound.size - at)
                        line.write(sound, at, piece)
                        at = (at + piece) % sound.size
                    }
                    line.stop()
                    line.close()
                }
            }
        }
        onDispose {
            running.set(false)
            bgThread?.interrupt()
        }
    }
}

actual fun platformCheckNetworkStatus(language: AppLanguage): Triple<String, String, String> {
    val strings = AppLocalization.stringsFor(language)
    val online = runCatching { InetAddress.getByName("open-meteo.com") != null }.getOrDefault(true)
    return if (online) {
        Triple(strings.extra.netOtherChip, "check_green", "success")
    } else {
        Triple(strings.extra.netOfflineChip, "alert_red", "danger")
    }
}

actual fun platformCollectDeviceTelemetry(language: AppLanguage): RealDeviceTelemetry {
    val strings = AppLocalization.stringsFor(language)
    val rt = Runtime.getRuntime()
    val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024f * 1024f)
    val maxMb = rt.maxMemory() / (1024f * 1024f)
    val homeDir = File(System.getProperty("user.home", "."))
    val freeGb = (homeDir.usableSpace.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
    return RealDeviceTelemetry(
        // Not known here, and therefore not shown.
        batteryPercent = -1,
        isCharging = false,
        batteryTempCelsius = 0f,
        networkLabel = strings.extra.netOtherChip,
        networkDownstreamMbps = 0f,
        jvmUsedMb = usedMb,
        jvmMaxMb = maxMb,
        nativeHeapMb = 0f,
        internalFreeGb = freeGb,
        rxTotalMb = 0f,
        txTotalMb = 0f
    )
}

actual fun platformShareMarkdownText(
    title: String,
    markdown: String,
    chooserTitle: String,
    onDone: () -> Unit,
    onError: () -> Unit
) {
    platformCopyToClipboard(title, markdown)
    onDone()
}

@Composable
actual fun rememberPlatformJsonExporter(
    onResult: (ok: Boolean, errorMessage: String?) -> Unit
): (defaultFileName: String, jsonContent: String) -> Unit {
    val scope = rememberCoroutineScope()
    val language = LocalAppStrings.current.language
    return remember(language) {
        { defaultFileName, jsonContent ->
            scope.launch(Dispatchers.IO) {
                val res = runCatching {
                    val dialog = fileWindow("ファイルに保存する", language, save = defaultFileName)
                    val chosen = dialog.file ?: return@runCatching false
                    val outFile = File(dialog.directory, chosen)
                    outFile.writeText(jsonContent, Charsets.UTF_8)
                    true
                }
                withContext(Dispatchers.Main) {
                    res.onSuccess { if (it) onResult(true, null) }
                        .onFailure { onResult(false, it.localizedMessage) }
                }
            }
        }
    }
}

@Composable
actual fun rememberPlatformJsonImporter(
    onLoaded: (String) -> Unit,
    onError: (String) -> Unit
): () -> Unit {
    val scope = rememberCoroutineScope()
    val language = LocalAppStrings.current.language
    return remember(language) {
        {
            scope.launch(Dispatchers.IO) {
                val res = runCatching {
                    val dialog = fileWindow("旅行のファイルを選ぶ", language, only = "*.json")
                    val chosen = dialog.file ?: return@runCatching null
                    val file = File(dialog.directory, chosen)
                    require(file.length() <= 6L * 1024L * 1024L) { "File exceeds 6MB limit" }
                    file.readText(Charsets.UTF_8)
                }
                withContext(Dispatchers.Main) {
                    res.onSuccess { text -> if (text != null) onLoaded(text) }
                        .onFailure { onError(it.localizedMessage ?: "読みこめませんでした") }
                }
            }
        }
    }
}

/**
 * The booklet with one line of our own that opens the print window, with "save as PDF" in it, as soon as the page is
 * there. The page allows no script; the fingerprint lets this one through and nothing else.
 */
fun thatPrintsItself(safeHtml: String): String {
    val script = "addEventListener('load',function(){setTimeout(function(){print()},400)})"
    val print = Base64.getEncoder().encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(script.toByteArray()))
    val allowed = safeHtml.replaceFirst("default-src 'none';", "default-src 'none'; script-src 'sha256-$print';")
    val end = allowed.lastIndexOf("</body>", ignoreCase = true).takeIf { it >= 0 } ?: allowed.length
    return allowed.substring(0, end) + "<script>$script</script>" + allowed.substring(end)
}

actual fun platformPrintShioriHtml(
    jobName: String,
    rawHtml: String,
    paperSize: ShioriPaperSize,
    monochrome: Boolean,
    language: AppLanguage,
    onStatus: (String) -> Unit
) {
    val strings = AppLocalization.stringsFor(language)
    val safeHtml = ShioriHtmlSanitizer.sanitize(rawHtml, jobName, language)
    runCatching {
        val dir = File(System.getProperty("java.home").let { System.getProperty("user.home") }, ".family_travel_planner/exports").apply { mkdirs() }
        val safeName = jobName.replace(Regex("""[^\p{L}\p{N}_-]+"""), "_").trim('_').ifBlank { "travel_shiori" }.take(40)
        val outFile = File(dir, "$safeName.html")
        outFile.writeText(thatPrintsItself(safeHtml), Charsets.UTF_8)
        platformOpenExternalUrl(outFile.toURI().toString())
        onStatus(strings.extra.modalShioriPrintedToast)
    }.onFailure { err ->
        onStatus(strings.extra.modalShioriPrintErrorFmt.fmt(err.localizedMessage ?: "Print"))
    }
}

actual fun platformShareShioriHtml(
    title: String,
    rawHtml: String,
    language: AppLanguage,
    onStatus: (String) -> Unit
) {
    val strings = AppLocalization.stringsFor(language)
    val safeHtml = ShioriHtmlSanitizer.sanitize(rawHtml, title, language)
    runCatching {
        val dir = File(System.getProperty("user.home"), ".family_travel_planner/exports").apply { mkdirs() }
        val safeName = title.replace(Regex("""[^\p{L}\p{N}_-]+"""), "_").trim('_').ifBlank { "travel_shiori" }.take(40)
        val outFile = File(dir, "$safeName.html")
        outFile.writeText(safeHtml, Charsets.UTF_8)
        platformCopyToClipboard(title, outFile.absolutePath)
        platformOpenExternalUrl(dir.toURI().toString())
        onStatus(strings.extra.modalShioriSavedToast)
    }.onFailure { err ->
        onStatus(strings.extra.modalShioriPrintErrorFmt.fmt(err.localizedMessage ?: "Export"))
    }
}

actual fun platformCallEmergencyPhone(phoneNumber: String, onUnavailable: () -> Unit) {
    platformCopyToClipboard("Emergency $phoneNumber", phoneNumber)
    onUnavailable()
}

@Composable
actual fun PlatformBluetoothSyncSection(
    controller: TravelPlannerController,
    selectedPlanIds: List<Int>,
    modifier: Modifier
) {
    val strings = LocalAppStrings.current
    LiquidGlassCard(cornerRadius = 24.dp, strong = true, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CustomGlyphIcon(glyph = "globe", size = 20.dp)
            Text(strings.collab.lanServerTitle, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = strings.collab.lanServerSub,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        ExpressiveTonalButton(
            text = if (controller.isShioriServerRunning.collectAsState().value) strings.collab.stopServerBtn else strings.collab.startServerBtn,
            onClick = { controller.toggleShioriServer() },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
actual fun PlatformKeepAndroidOpenBanner(
    onShowToast: (String) -> Unit,
    modifier: Modifier
) {
    val strings = LocalAppStrings.current
    LiquidGlassCard(
        cornerRadius = 24.dp,
        modifier = modifier,
        onClick = { platformOpenExternalUrl("https://keepandroidopen.org") }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                CustomGlyphIcon(glyph = "globe", size = 20.dp)
                Text(strings.kaoTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            ExpressiveBadgeChip("keepandroidopen.org", selected = true)
        }
    }
}

@Composable
actual fun PlatformKeepAndroidOpenCard(
    onShowToast: (String) -> Unit,
    modifier: Modifier
) {
    val strings = LocalAppStrings.current
    LiquidGlassCard(cornerRadius = 26.dp, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CustomGlyphIcon(glyph = "globe", size = 22.dp)
            Text(strings.kaoCardTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Text(strings.kaoBannerBody, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text(strings.kaoWhyBody, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        ExpressiveTonalButton(
            text = strings.kaoOpenSiteBtn,
            icon = Icons.Default.OpenInBrowser,
            onClick = { platformOpenExternalUrl("https://keepandroidopen.org") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
actual fun PlatformShizukuUpdaterSection(
    controller: TravelPlannerController,
    modifier: Modifier
) {
    // Desktop updates use GitHub Releases via standard Windows installer/UberJar instead of Android Shizuku binder.
}

actual fun platformIsPromotedLiveUpdatesSupported(): Boolean = false

actual fun platformOpenPromotedNotificationSettings() {
    // Promoted Live Updates are Android 16+ specific.
}

actual fun platformPinTripWidget(): Boolean = false

/** Shows a notice of the system; set while the app has its window. */
@Volatile
var desktopNotice: ((title: String, body: String) -> Unit)? = null
private var bathNotice: java.util.Timer? = null

actual fun platformBathNotice(atMs: Long?, title: String, body: String, language: AppLanguage): Boolean {
    bathNotice?.cancel()
    bathNotice = atMs?.let { at ->
        java.util.Timer("bath", true).apply {
            schedule(object : java.util.TimerTask() {
                override fun run() {
                    runCatching { desktopNotice?.invoke(title, body) }
                    cancel()
                }
            }, (at - System.currentTimeMillis()).coerceAtLeast(0L))
        }
    }
    return true
}

actual fun platformDeviceName(): String = "${System.getProperty("os.name")} ${System.getProperty("os.version")}"

@Composable
actual fun Modifier.platformClickableCursor(enabled: Boolean): Modifier {
    return if (enabled) {
        this.pointerHoverIcon(PointerIcon.Hand)
    } else {
        this
    }
}

@Composable
actual fun PlatformLazyVerticalScrollbar(
    state: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier
) {
    val style = androidx.compose.foundation.ScrollbarStyle(
        minimalHeight = 28.dp,
        thickness = 8.dp,
        shape = RoundedCornerShape(4.dp),
        hoverDurationMillis = 250,
        unhoverColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
        hoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
    )
    androidx.compose.foundation.VerticalScrollbar(
        adapter = androidx.compose.foundation.rememberScrollbarAdapter(scrollState = state),
        style = style,
        modifier = modifier.padding(end = 2.dp, top = 4.dp, bottom = 4.dp)
    )
}

@Composable
actual fun PlatformVerticalScrollbar(
    state: androidx.compose.foundation.ScrollState,
    modifier: Modifier
) {
    val style = androidx.compose.foundation.ScrollbarStyle(
        minimalHeight = 28.dp,
        thickness = 8.dp,
        shape = RoundedCornerShape(4.dp),
        hoverDurationMillis = 250,
        unhoverColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
        hoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
    )
    androidx.compose.foundation.VerticalScrollbar(
        adapter = androidx.compose.foundation.rememberScrollbarAdapter(scrollState = state),
        style = style,
        modifier = modifier.padding(end = 2.dp, top = 4.dp, bottom = 4.dp)
    )
}

actual fun platformIsDesktopTarget(): Boolean = true

actual fun platformOpenDetachedWindow(featureKey: String): Boolean =
    PlatformDesktopUiBridge.openDetachedWindowHandler?.invoke(featureKey) ?: false

@Composable
actual fun rememberPlatformFileExporter(
    mimeType: String,
    dialogTitle: String,
    onResult: (ok: Boolean, errorMessage: String?) -> Unit
): (defaultFileName: String, content: String) -> Unit {
    val scope = rememberCoroutineScope()
    val language = LocalAppStrings.current.language
    return remember(mimeType, dialogTitle, language) {
        { defaultFileName, content ->
            scope.launch(Dispatchers.IO) {
                val res = runCatching {
                    val dialog = fileWindow(dialogTitle, language, save = defaultFileName)
                    val chosen = dialog.file ?: return@runCatching false
                    val outFile = File(dialog.directory, chosen)
                    outFile.writeText(content, Charsets.UTF_8)
                    true
                }
                withContext(Dispatchers.Main) {
                    res.onSuccess { if (it) onResult(true, null) }
                        .onFailure { onResult(false, it.localizedMessage) }
                }
            }
        }
    }
}

@Composable
actual fun rememberPlatformGenericFileImporter(
    onLoaded: (fileName: String, textContent: String?, imageBase64: String?) -> Unit,
    onError: (String) -> Unit
): () -> Unit {
    val scope = rememberCoroutineScope()
    val language = LocalAppStrings.current.language
    return remember(language) {
        {
            scope.launch(Dispatchers.IO) {
                val res = runCatching {
                    val dialog = fileWindow("旅行のファイルか写真を選ぶ", language, only = "*.json;*.ics;$PICTURES")
                    val chosen = dialog.file ?: return@runCatching null
                    val file = File(dialog.directory, chosen)
                    val lower = chosen.lowercase()
                    if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp")) {
                        val bytes = requireNotNull(pictureToRead(file)) { "この写真は開けませんでした。別の写真で試してください" }
                        val b64 = Base64.getEncoder().encodeToString(bytes)
                        val prefix = if (bytes[0] == 0x89.toByte()) "data:image/png;base64," else "data:image/jpeg;base64,"
                        Triple(chosen, null, "$prefix$b64")
                    } else {
                        require(file.length() <= 4L * 1024L * 1024L) { "Text file exceeds 4MB limit" }
                        Triple(chosen, file.readText(Charsets.UTF_8), null)
                    }
                }
                withContext(Dispatchers.Main) {
                    res.onSuccess { triple ->
                        if (triple != null) onLoaded(triple.first, triple.second, triple.third)
                    }.onFailure {
                        onError(it.localizedMessage ?: "読みこめませんでした")
                    }
                }
            }
        }
    }
}


actual val isWallpaperColorAvailable: Boolean = false
