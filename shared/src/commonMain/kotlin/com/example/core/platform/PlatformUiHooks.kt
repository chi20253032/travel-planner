package com.example.core.platform

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.core.i18n.AppLanguage
import com.example.service.RealDeviceTelemetry
import com.example.service.shiori.ShioriPaperSize
import com.example.ui.state.TravelPlannerController

data class PickedMediaResult(
    val uriString: String,
    val base64Data: String? = null
)

data class PlatformTtsPlayer(
    val isReady: Boolean,
    val speak: (text: String, rate: Float) -> Boolean,
    val stop: () -> Unit
)

/** [onProgress] follows a back swipe from 0 to 1, and gets null when it is called off. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean = true, onProgress: ((Float?) -> Unit)? = null, onBack: () -> Unit)

@Composable
expect fun PlatformSplashEmblem(modifier: Modifier = Modifier)

@Composable
expect fun PlatformHeroBannerImage(
    contentDescription: String,
    modifier: Modifier = Modifier
)

@Composable
expect fun rememberPlatformImagePicker(
    maxItems: Int = 8,
    includeBase64: Boolean = false,
    onPicked: (List<PickedMediaResult>) -> Unit
): () -> Unit

/** Asks for one spoken sentence, or null where the device cannot listen. */
@Composable
expect fun rememberPlatformVoiceInput(onHeard: (String) -> Unit, onUnavailable: () -> Unit): (() -> Unit)?

@Composable
expect fun PlatformPhotoImage(
    uriString: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    /** Shows all of the picture instead of filling the space with its middle. */
    whole: Boolean = false
)

@Composable
expect fun PlatformOsmTileImage(
    x: Int,
    y: Int,
    z: Int,
    contentDescription: String,
    modifier: Modifier = Modifier
)

@Composable
expect fun PlatformHtmlPreviewBox(
    html: String,
    unavailableMessage: String,
    language: AppLanguage,
    modifier: Modifier = Modifier
)

@Composable
expect fun PlatformWebBrowserContent(
    url: String,
    fallbackMessage: String,
    modifier: Modifier = Modifier
)

@Composable
expect fun rememberPlatformTtsPlayer(
    language: AppLanguage,
    onError: (String) -> Unit
): PlatformTtsPlayer

@Composable
expect fun rememberPlatformRotationSensor(
    highRate: Boolean = false
): Pair<Pair<Float, Float>, Boolean>

@Composable
expect fun PlatformEmergencyToneEffect(active: Boolean)

expect fun platformCheckNetworkStatus(language: AppLanguage): Triple<String, String, String>

expect fun platformCollectDeviceTelemetry(language: AppLanguage): RealDeviceTelemetry

expect fun platformShareMarkdownText(
    title: String,
    markdown: String,
    chooserTitle: String,
    onDone: () -> Unit,
    onError: () -> Unit
)

@Composable
expect fun rememberPlatformJsonExporter(
    onResult: (ok: Boolean, errorMessage: String?) -> Unit
): (defaultFileName: String, jsonContent: String) -> Unit

@Composable
expect fun rememberPlatformJsonImporter(
    onLoaded: (String) -> Unit,
    onError: (String) -> Unit
): () -> Unit

expect fun platformPrintShioriHtml(
    jobName: String,
    rawHtml: String,
    paperSize: ShioriPaperSize,
    monochrome: Boolean,
    language: AppLanguage,
    onStatus: (String) -> Unit
)

expect fun platformShareShioriHtml(
    title: String,
    rawHtml: String,
    language: AppLanguage,
    onStatus: (String) -> Unit
)

expect fun platformCallEmergencyPhone(
    phoneNumber: String,
    onUnavailable: () -> Unit
)

@Composable
expect fun PlatformBluetoothSyncSection(
    controller: TravelPlannerController,
    selectedPlanIds: List<Int>,
    modifier: Modifier = Modifier
)

@Composable
expect fun PlatformKeepAndroidOpenBanner(
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
)

@Composable
expect fun PlatformKeepAndroidOpenCard(
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
)

@Composable
expect fun PlatformShizukuUpdaterSection(
    controller: TravelPlannerController,
    modifier: Modifier = Modifier
)

expect fun platformIsPromotedLiveUpdatesSupported(): Boolean

expect fun platformOpenPromotedNotificationSettings()

/** Asks the home screen to take the widget of the trip. False where it cannot be asked. */
expect fun platformPinTripWidget(): Boolean

/**
 * One notice at [atMs], with the phone locked or the app closed too; null takes it back.
 * False when notices are not allowed, so that none would come.
 */
expect fun platformBathNotice(atMs: Long?, title: String, body: String, language: AppLanguage): Boolean

/** Maker, model and version of what this runs on. */
expect fun platformDeviceName(): String

@Composable
expect fun Modifier.platformClickableCursor(enabled: Boolean = true): Modifier

@Composable
expect fun PlatformLazyVerticalScrollbar(
    state: LazyListState,
    modifier: Modifier = Modifier
)

@Composable
expect fun PlatformVerticalScrollbar(
    state: ScrollState,
    modifier: Modifier = Modifier
)

expect fun platformIsDesktopTarget(): Boolean

expect fun platformOpenDetachedWindow(featureKey: String): Boolean

@Composable
expect fun rememberPlatformFileExporter(
    mimeType: String,
    dialogTitle: String,
    onResult: (ok: Boolean, errorMessage: String?) -> Unit
): (defaultFileName: String, content: String) -> Unit

@Composable
expect fun rememberPlatformGenericFileImporter(
    onLoaded: (fileName: String, textContent: String?, imageBase64: String?) -> Unit,
    onError: (String) -> Unit
): () -> Unit


/** Whether the system can hand out colors made from the wallpaper. */
expect val isWallpaperColorAvailable: Boolean
