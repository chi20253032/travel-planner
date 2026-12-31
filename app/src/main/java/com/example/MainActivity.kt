package com.example

import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import com.example.data.prefs.UiStyle
import android.Manifest
import android.content.Intent
import android.speech.RecognizerIntent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.UUID
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.firebase.configureAppCheck
import com.example.core.haptics.AppHapticsManager
import com.example.core.haptics.HapticPattern
import com.example.core.i18n.AppLanguage
import com.example.core.platform.PickedMediaResult
import com.example.core.platform.PlatformAndroidBridge
import com.example.core.platform.PlatformAndroidUiBridge
import com.example.core.uikit.BehindSplash
import com.example.core.uikit.BluetoothSyncSectionUi
import com.example.domain.withTripAppUi
import com.example.service.AppUpdateManager
import com.example.service.LiveUpdatesManager
import com.example.service.ShioriServerService
import com.example.service.ShizukuManager
import com.example.service.shiori.ShioriPrintManager
import com.example.ui.features.KeepAndroidOpenBanner
import com.example.ui.features.KeepAndroidOpenCard
import com.example.optimize.rememberOptimization
import com.example.ui.navigation.MainTab
import com.example.ui.features.QuickDataUpdateStartupOverlay
import com.example.ui.features.ShizukuUpdaterCard
import com.example.ui.foldable.DevicePosture
import com.example.ui.foldable.rememberDevicePosture
import com.example.ui.screens.AnimatedIntroSplash
import com.example.ui.screens.MainShellScreen
import com.example.ui.screens.UnifiedOnboardingScreen
import com.example.ui.state.PlannerWidthClass
import com.example.ui.viewmodel.TravelViewModel

class MainActivity : ComponentActivity() {

    @Volatile
    private var activeAppLanguage: AppLanguage = AppLanguage.SYSTEM

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)

        PlatformAndroidBridge.bindContext(this)
        PlatformAndroidBridge.roundedFontFamilyProvider = {
            FontFamily(
                Font(R.font.m_plus_rounded_1c, FontWeight.Normal),
                Font(R.font.m_plus_rounded_1c, FontWeight.Medium),
                Font(R.font.m_plus_rounded_1c, FontWeight.Bold)
            )
        }
        PlatformAndroidBridge.displayFontFamilyProvider = {
            FontFamily(
                Font(R.font.plus_jakarta_sans, FontWeight.Normal),
                Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
                Font(R.font.plus_jakarta_sans, FontWeight.Bold)
            )
        }
        PlatformAndroidBridge.hapticCallback = { key ->
            val pattern = runCatching { HapticPattern.valueOf(key) }.getOrNull() ?: HapticPattern.CLICK
            AppHapticsManager.play(this@MainActivity, pattern)
        }

        bindPlatformUiBridge()

        ShizukuManager.initialize(this, activeAppLanguage)
        LiveUpdatesManager.refreshPromotedPermissionState(this)
        enableEdgeToEdge()

        setContent {
            val viewModel: TravelViewModel = viewModel()
            PlatformAndroidBridge.googleSignInHandler = {
                viewModel.signInWithGoogle(this@MainActivity)
            }

            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val obtainiumStatus by viewModel.obtainiumStatus.collectAsStateWithLifecycle()
            val widthSizeClass = calculateWindowSizeClass(this).widthSizeClass
            val plannerWidthClass = when (widthSizeClass) {
                WindowWidthSizeClass.Expanded -> PlannerWidthClass.EXPANDED
                WindowWidthSizeClass.Medium -> PlannerWidthClass.MEDIUM
                else -> PlannerWidthClass.COMPACT
            }
            val posture by rememberDevicePosture()

            // After the restart that follows the optimization the app is simply back where it was.
            val returnTo = remember { intent.getStringExtra(EXTRA_RETURN_TO_TAB) }
            var showSplash by rememberSaveable { mutableStateOf(returnTo == null) }
            val restartNotice = rememberOptimization(
                viewModel,
                ready = !showSplash && state.prefs.onboardingCompleted
            )
            var didRunStartupDataCheck by rememberSaveable { mutableStateOf(false) }
            val quickDataUpdatePhase by viewModel.quickDataUpdatePhase.collectAsStateWithLifecycle()

            LifecycleStartEffect(viewModel) {
                viewModel.appOnScreen(true)
                onStopOrDispose { viewModel.appOnScreen(false) }
            }

            val runtimePermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                viewModel.refreshLocation()
            }

            // Asked only once the page is switched on, when it is plain what it is for.
            val pageIsOn by ShioriServerService.isServiceRunning.collectAsStateWithLifecycle()
            val nearbyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
                if (!allowed) viewModel.showToast("許可がないため、ほかのスマホからはこのページを開けません。スマホの設定で「付近のデバイス」を許可してください")
            }
            val computerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
                if (allowed) viewModel.signInComputer(this@MainActivity)
                else viewModel.showToast("許可がないため、パソコンに届きません。スマホの設定で「付近のデバイス」を許可してください")
            }
            PlatformAndroidBridge.computerSignInHandler = {
                if (Build.VERSION.SDK_INT >= 37 && ContextCompat.checkSelfPermission(this@MainActivity, NEARBY_NETWORK) != PackageManager.PERMISSION_GRANTED) {
                    computerLauncher.launch(NEARBY_NETWORK)
                } else viewModel.signInComputer(this@MainActivity)
            }
            LaunchedEffect(pageIsOn) {
                if (pageIsOn && Build.VERSION.SDK_INT >= 37 &&
                    ContextCompat.checkSelfPermission(this@MainActivity, NEARBY_NETWORK) != PackageManager.PERMISSION_GRANTED
                ) runCatching { nearbyLauncher.launch(NEARBY_NETWORK) }
            }

            LaunchedEffect(state.prefs.onboardingCompleted, showSplash) {
                if (!showSplash && state.prefs.onboardingCompleted) {
                    if (!didRunStartupDataCheck) {
                        didRunStartupDataCheck = true
                        viewModel.runQuickDataUpdate(manual = false)
                    }
                    val missing = buildList {
                        if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    if (missing.isNotEmpty()) {
                        runCatching { runtimePermLauncher.launch(missing.toTypedArray()) }
                    }
                }
            }

            val appLanguage = AppLanguage.fromCode(state.prefs.appLanguageCode)
            LaunchedEffect(appLanguage) {
                activeAppLanguage = appLanguage
                ShizukuManager.refreshStatus(this@MainActivity, appLanguage)
            }
            val keepScreenOn = state.prefs.tripModeEnabled && state.prefs.tripKeepScreenOn
            LaunchedEffect(keepScreenOn) {
                if (keepScreenOn) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            val look = state.prefs.withTripAppUi()
            // The clock and the buttons of the phone follow the app's own light or dark, not the phone's: with a dark
            // phone and a light app they were white on white.
            val glassOnly = UiStyle.fromCode(state.prefs.uiStyleCode).let { it.liquid && !it.m3e && !it.original }
            LaunchedEffect(look.isDarkMode, glassOnly) {
                WindowCompat.getInsetsController(window, window.decorView).run {
                    isAppearanceLightStatusBars = !look.isDarkMode
                    isAppearanceLightNavigationBars = !look.isDarkMode
                }
                // The grey veil the phone lays under its three buttons would cover the glass and the wallpaper.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = !glassOnly
            }
            // While trip mode recolors the app, its color wins over the wallpaper's.
            val useWallpaper = state.prefs.useDynamicColor && look.themeId == state.prefs.themeId
            val wallpaperScheme = if (useWallpaper) {
                if (look.isDarkMode) dynamicDarkColorScheme(this@MainActivity) else dynamicLightColorScheme(this@MainActivity)
            } else null
            FamilyTravelExpressiveTheme(
                useDynamicColor = useWallpaper,
                dynamicSchemeOverride = wallpaperScheme,
                uiStyle = UiStyle.fromCode(state.prefs.uiStyleCode),
                themeId = look.themeId,
                isDark = look.isDarkMode,
                oledBlack = state.prefs.oledBlack,
                fontScale = look.fontScale,
                flowingGradientsEnabled = state.prefs.flowingGradientsEnabled && !state.prefs.expLowPowerGlass,
                gradientFlowSpeed = state.prefs.gradientFlowSpeed,
                appLanguage = appLanguage
            ) {
                BehindSplash(showSplash, known = state.prefs.onboardingCompleted, splash = { AnimatedIntroSplash(onFinished = { showSplash = false }) }) {
                    when {
                        !state.prefs.onboardingCompleted -> UnifiedOnboardingScreen(
                            currentThemeId = state.prefs.themeId,
                            isDarkMode = state.prefs.isDarkMode,
                            isOledBlack = state.prefs.oledBlack,
                            autoCheckUpdates = state.prefs.shizukuAutoCheckUpdates,
                            obtainiumInstalled = obtainiumStatus.isInstalled,
                            selectedLanguageCode = state.prefs.appLanguageCode,
                            onSelectLanguage = { viewModel.setAppLanguage(it) },
                            onSelectTheme = { viewModel.setTheme(it) },
                            onToggleDarkMode = { viewModel.setDarkMode(it) },
                            onToggleOledBlack = { viewModel.setOledBlack(it) },
                            onToggleAutoCheckUpdates = { viewModel.setShizukuAutoCheckUpdates(it) },
                            uiStyle = com.example.data.prefs.UiStyle.fromCode(state.prefs.uiStyleCode),
                            onSelectStyle = { viewModel.setUiStyle(it) },
                            onComplete = { name, role, avatar, prefs, tripTitle, tripDest, importCode ->
                                viewModel.completeOnboarding(
                                    name = name,
                                    familyRole = role,
                                    avatar = avatar,
                                    preferences = prefs,
                                    firstTripTitle = tripTitle,
                                    firstTripDest = tripDest,
                                    importShareCode = importCode
                                )
                            }
                        )
                        else -> {
                            MainShellScreen(
                                controller = viewModel,
                                widthClass = plannerWidthClass,
                                isBookPosture = posture == DevicePosture.BOOK,
                                startTab = MainTab.entries.firstOrNull { it.route == returnTo } ?: MainTab.HOME,
                                notice = restartNotice
                            )
                            QuickDataUpdateStartupOverlay(
                                phase = quickDataUpdatePhase,
                                currentRevision = state.prefs.dataRevision,
                                onDismiss = { viewModel.dismissQuickDataUpdate() },
                                sduiTheme = androidx.compose.runtime.remember(state.prefs.dataUpdateSduiJson) {
                                    com.example.service.DataUpdateCodec.decodeTheme(state.prefs.dataUpdateSduiJson)
                                },
                                useDefaultTheme = state.prefs.useDefaultUpdateScreen
                            )
                        }
                    }
                }
            }
        }
    }

    private fun bindPlatformUiBridge() {
        val screen = java.lang.ref.WeakReference(this)
        PlatformAndroidUiBridge.backHandlerProvider = { enabled, onProgress, onBack ->
            if (onProgress == null) BackHandler(enabled = enabled, onBack = onBack)
            else PredictiveBackHandler(enabled = enabled) { swipe ->
                try {
                    swipe.collect { onProgress(it.progress) }
                } catch (called: kotlinx.coroutines.CancellationException) {
                    onProgress(null)
                    throw called
                }
                onBack()
            }
        }
        PlatformAndroidUiBridge.splashEmblemProvider = { modifier ->
            val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.splash_animation))
            LottieAnimation(
                composition = composition,
                iterations = LottieConstants.IterateForever,
                modifier = modifier
            )
        }
        PlatformAndroidUiBridge.heroBannerProvider = { contentDescription, modifier ->
            Image(
                painter = painterResource(id = R.drawable.img_travel_banner),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
        PlatformAndroidUiBridge.photoImageProvider = { uriString, contentDescription, modifier, whole ->
            AsyncImage(
                model = uriString,
                contentDescription = contentDescription,
                contentScale = if (whole) ContentScale.Fit else ContentScale.Crop,
                modifier = modifier
            )
        }
        PlatformAndroidUiBridge.imagePickerProvider = { maxItems, includeBase64, onPicked ->
            val ctx = LocalContext.current
            val scope = rememberCoroutineScope()
            val currentOnPicked by rememberUpdatedState(onPicked)
            if (maxItems <= 1) {
                val singleLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        scope.launch {
                            val b64 = if (includeBase64) {
                                withContext(Dispatchers.IO) {
                                    com.example.service.PictureToRead.jpeg(ctx, uri)?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
                                }
                            } else null
                            currentOnPicked(listOf(PickedMediaResult(uri.toString(), b64)))
                        }
                    }
                }
                val launchSingle: () -> Unit = {
                    singleLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                launchSingle
            } else {
                val multiLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = maxItems)
                ) { uris ->
                    val list = uris.map { uri ->
                        runCatching {
                            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        PickedMediaResult(uri.toString(), null)
                    }
                    if (list.isNotEmpty()) currentOnPicked(list)
                }
                val launchMulti: () -> Unit = {
                    multiLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                launchMulti
            }
        }
        PlatformAndroidUiBridge.jsonExporterProvider = { onResult ->
            val ctx = LocalContext.current
            val scope = rememberCoroutineScope()
            val currentOnResult by rememberUpdatedState(onResult)
            var pendingExportId by rememberSaveable { mutableStateOf<String?>(null) }
            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                val exportId = pendingExportId
                pendingExportId = null
                if (exportId != null) {
                    scope.launch {
                        val payload = withContext(Dispatchers.IO) { consumePendingExportText(ctx, exportId) }
                        if (uri != null && payload != null) {
                            val writeResult = withContext(Dispatchers.IO) {
                                runCatching {
                                    ctx.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                                        it.write(payload)
                                    } ?: error("OutputStream unavailable")
                                }
                            }
                            writeResult.onSuccess { currentOnResult(true, null) }
                                .onFailure { err -> currentOnResult(false, err.localizedMessage) }
                        }
                    }
                }
            }
            val launchExport: (String, String) -> Unit = { defaultFileName, jsonContent ->
                val exportId = storePendingExportText(ctx, jsonContent)
                pendingExportId = exportId
                launcher.launch(defaultFileName)
            }
            launchExport
        }
        PlatformAndroidUiBridge.voiceInputProvider = { onHeard, onUnavailable ->
            val heard by rememberUpdatedState(onHeard)
            val unavailable by rememberUpdatedState(onUnavailable)
            val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(heard)
            }
            val listen: () -> Unit = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "「3時にカフェ」のように話してください")
                runCatching { launcher.launch(intent) }.onFailure { unavailable() }
            }
            listen
        }
        PlatformAndroidUiBridge.jsonImporterProvider = { onLoaded, onError ->
            val ctx = LocalContext.current
            val scope = rememberCoroutineScope()
            val currentOnLoaded by rememberUpdatedState(onLoaded)
            val currentOnError by rememberUpdatedState(onError)
            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                ctx.contentResolver.openInputStream(uri)?.use { stream ->
                                    val bytes = readBoundedBytes(stream, 8 * 1024 * 1024)
                                        ?: error("ファイルが大きすぎます。8MBまで読めます")
                                    String(bytes, Charsets.UTF_8)
                                } ?: error("このファイルは開けませんでした")
                            }
                        }
                        result.onSuccess { currentOnLoaded(it) }
                            .onFailure { err -> currentOnError(err.localizedMessage ?: "Import error") }
                    }
                }
            }
            val launchImport: () -> Unit = {
                launcher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
            launchImport
        }
        PlatformAndroidUiBridge.genericFileExporterProvider = { mimeType, onResult ->
            val ctx = LocalContext.current
            val scope = rememberCoroutineScope()
            val currentOnResult by rememberUpdatedState(onResult)
            var pendingExportId by rememberSaveable { mutableStateOf<String?>(null) }
            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument(mimeType)
            ) { uri ->
                val exportId = pendingExportId
                pendingExportId = null
                if (exportId != null) {
                    scope.launch {
                        val payload = withContext(Dispatchers.IO) { consumePendingExportText(ctx, exportId) }
                        if (uri != null && payload != null) {
                            val writeResult = withContext(Dispatchers.IO) {
                                runCatching {
                                    ctx.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                                        it.write(payload)
                                    } ?: error("OutputStream unavailable")
                                }
                            }
                            writeResult.onSuccess { currentOnResult(true, null) }
                                .onFailure { err -> currentOnResult(false, err.localizedMessage) }
                        }
                    }
                }
            }
            val launchExport: (String, String) -> Unit = { defaultFileName, content ->
                val exportId = storePendingExportText(ctx, content)
                pendingExportId = exportId
                launcher.launch(defaultFileName)
            }
            launchExport
        }
        PlatformAndroidUiBridge.genericFileImporterProvider = { onLoaded, onError ->
            val ctx = LocalContext.current
            val scope = rememberCoroutineScope()
            val currentOnLoaded by rememberUpdatedState(onLoaded)
            val currentOnError by rememberUpdatedState(onError)
            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                val mime = ctx.contentResolver.getType(uri).orEmpty().lowercase()
                                var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "imported_file"
                                ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                                    if (c.moveToFirst()) {
                                        val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                                        if (idx >= 0) displayName = c.getString(idx) ?: displayName
                                    }
                                }
                                if (mime.startsWith("image/") || displayName.lowercase().let { it.endsWith(".png") || it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".webp") }) {
                                    val bytes = com.example.service.PictureToRead.jpeg(ctx, uri) ?: error("この写真は開けませんでした。別の写真で試してください")
                                    Triple(displayName, null as String?, "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP))
                                } else {
                                    val bytes = ctx.contentResolver.openInputStream(uri)?.use { stream ->
                                        readBoundedBytes(stream, 8 * 1024 * 1024) ?: error("ファイルが大きすぎます。8MBまで読めます")
                                    } ?: ByteArray(0)
                                    val text = String(bytes, Charsets.UTF_8)
                                    Triple(displayName, text, null as String?)
                                }
                            }
                        }
                        result.onSuccess { (displayName, text, imageUrl) ->
                            currentOnLoaded(displayName, text, imageUrl)
                        }.onFailure { err ->
                            currentOnError(err.localizedMessage ?: "Import error")
                        }
                    }
                }
            }
            val launchImport: () -> Unit = {
                launcher.launch(arrayOf("application/json", "text/calendar", "text/plain", "image/*", "*/*"))
            }
            launchImport
        }
        PlatformAndroidUiBridge.bluetoothSectionProvider = { ctrl, selectedIds, modifier ->
            BluetoothSyncSectionUi(
                controller = ctrl,
                selectedPlanIds = selectedIds,
                modifier = modifier
            )
        }
        PlatformAndroidUiBridge.keepAndroidOpenBannerProvider = { onShowToast, modifier ->
            KeepAndroidOpenBanner(
                onShowToast = onShowToast,
                modifier = modifier
            )
        }
        PlatformAndroidUiBridge.keepAndroidOpenCardProvider = { onShowToast, modifier ->
            KeepAndroidOpenCard(
                onShowToast = onShowToast,
                modifier = modifier
            )
        }
        PlatformAndroidUiBridge.shizukuSectionProvider = { ctrl, modifier ->
            (ctrl as? TravelViewModel)?.let { vm ->
                ShizukuUpdaterCard(
                    viewModel = vm,
                    modifier = modifier
                )
            }
        }
        PlatformAndroidUiBridge.printShioriHandler = { ctx, jobName, rawHtml, paperSize, monochrome, language, onStatus ->
            // Android prints only from a screen of the app; asked by the app as a whole it refuses.
            ShioriPrintManager.printHtmlBooklet(
                context = screen.get() ?: ctx,
                jobName = jobName,
                rawHtml = rawHtml,
                paperSize = paperSize,
                monochrome = monochrome,
                language = language,
                onStatus = onStatus
            )
        }
        PlatformAndroidUiBridge.shareShioriHandler = { ctx, title, rawHtml, language, onStatus ->
            ShioriPrintManager.shareHtmlBookletFile(
                context = ctx,
                title = title,
                rawHtml = rawHtml,
                language = language,
                onStatus = onStatus
            )
        }
        PlatformAndroidUiBridge.isPromotedLiveUpdatesSupportedProvider = {
            LiveUpdatesManager.isAndroid16LiveUpdatesSupported()
        }
        PlatformAndroidUiBridge.openPromotedNotificationSettingsHandler = { ctx ->
            LiveUpdatesManager.openPromotedNotificationSettings(ctx)
        }
        PlatformAndroidUiBridge.bathNoticeHandler = { ctx, atMs, title, body, language ->
            if (atMs == null) com.example.receiver.BathTimerReceiver.cancel(ctx)
            else com.example.receiver.BathTimerReceiver.schedule(ctx, atMs, title, body, language)
            com.example.service.AppNotificationHelper.hasNotificationPermission(ctx)
        }
        PlatformAndroidUiBridge.pinTripWidgetHandler = { ctx ->
            val widgets = android.appwidget.AppWidgetManager.getInstance(ctx)
            widgets.isRequestPinAppWidgetSupported &&
                widgets.requestPinAppWidget(android.content.ComponentName(ctx, com.example.widget.TripWidget::class.java), null, null)
        }
    }

    companion object {
        const val EXTRA_RETURN_TO_TAB = "return_to_tab"
        private const val NEARBY_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }

    override fun onResume() {
        super.onResume()
        ShizukuManager.refreshStatus(this, activeAppLanguage)
        AppUpdateManager.syncLockState(this, activeAppLanguage)
        LiveUpdatesManager.refreshPromotedPermissionState(this)
    }

    private fun readBoundedBytes(stream: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun storePendingExportText(context: android.content.Context, content: String): String {
        val id = UUID.randomUUID().toString()
        val dir = File(context.cacheDir, "pending_exports").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - 60L * 60L * 1000L
        dir.listFiles()?.forEach { old -> if (old.lastModified() < cutoff) runCatching { old.delete() } }
        runCatching { File(dir, "$id.tmp").writeText(content, Charsets.UTF_8) }
        return id
    }

    private fun consumePendingExportText(context: android.content.Context, id: String): String? {
        val file = File(File(context.cacheDir, "pending_exports"), "$id.tmp")
        if (!file.isFile) return null
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
        runCatching { file.delete() }
        return text
    }
}
