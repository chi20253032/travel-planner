package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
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
import com.example.core.uikit.BluetoothSyncSectionUi
import com.example.service.AppUpdateManager
import com.example.service.LiveUpdatesManager
import com.example.service.ShizukuManager
import com.example.service.shiori.ShioriPrintManager
import com.example.ui.features.KeepAndroidOpenBanner
import com.example.ui.features.KeepAndroidOpenCard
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

        configureAppCheck(this, intent)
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

            var showSplash by rememberSaveable { mutableStateOf(true) }

            val runtimePermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                viewModel.refreshLocation()
            }

            LaunchedEffect(state.prefs.onboardingCompleted, showSplash) {
                if (!showSplash && state.prefs.onboardingCompleted) {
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
            FamilyTravelExpressiveTheme(
                themeId = state.prefs.themeId,
                isDark = state.prefs.isDarkMode,
                oledBlack = state.prefs.oledBlack,
                fontScale = state.prefs.fontScale,
                flowingGradientsEnabled = state.prefs.flowingGradientsEnabled,
                gradientFlowSpeed = state.prefs.gradientFlowSpeed,
                appLanguage = appLanguage
            ) {
                when {
                    showSplash -> AnimatedIntroSplash(onFinished = { showSplash = false })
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
                    else -> MainShellScreen(
                        controller = viewModel,
                        widthClass = plannerWidthClass,
                        isBookPosture = posture == DevicePosture.BOOK
                    )
                }
            }
        }
    }

    private fun bindPlatformUiBridge() {
        PlatformAndroidUiBridge.backHandlerProvider = { enabled, onBack ->
            BackHandler(enabled = enabled, onBack = onBack)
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
        PlatformAndroidUiBridge.photoImageProvider = { uriString, contentDescription, modifier ->
            AsyncImage(
                model = uriString,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
        PlatformAndroidUiBridge.osmTileImageProvider = { x, y, z, contentDescription, modifier ->
            val ctx = LocalContext.current
            AsyncImage(
                model = ImageRequest.Builder(ctx)
                    .data("https://tile.openstreetmap.org/$z/$x/$y.png")
                    .addHeader("User-Agent", "FamilyTravelPlanner/7.0.0")
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
        PlatformAndroidUiBridge.imagePickerProvider = { maxItems, includeBase64, onPicked ->
            val ctx = LocalContext.current
            val currentOnPicked by rememberUpdatedState(onPicked)
            if (maxItems <= 1) {
                val singleLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        val b64 = if (includeBase64) {
                            runCatching {
                                ctx.contentResolver.openInputStream(uri)?.use { stream ->
                                    val bytes = stream.readBytes()
                                    if (bytes.size <= 6 * 1024 * 1024) {
                                        Base64.encodeToString(bytes, Base64.NO_WRAP)
                                    } else null
                                }
                            }.getOrNull()
                        } else null
                        currentOnPicked(listOf(PickedMediaResult(uri.toString(), b64)))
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
            val currentOnResult by rememberUpdatedState(onResult)
            var pendingJson by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                val payload = pendingJson
                pendingJson = null
                if (uri != null && payload != null) {
                    runCatching {
                        ctx.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                            it.write(payload)
                        } ?: error("OutputStream unavailable")
                        currentOnResult(true, null)
                    }.onFailure { err ->
                        currentOnResult(false, err.localizedMessage)
                    }
                }
            }
            val launchExport: (String, String) -> Unit = { defaultFileName, jsonContent ->
                pendingJson = jsonContent
                launcher.launch(defaultFileName)
            }
            launchExport
        }
        PlatformAndroidUiBridge.jsonImporterProvider = { onLoaded, onError ->
            val ctx = LocalContext.current
            val currentOnLoaded by rememberUpdatedState(onLoaded)
            val currentOnError by rememberUpdatedState(onError)
            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    runCatching {
                        val text = ctx.contentResolver.openInputStream(uri)
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                            .orEmpty()
                        currentOnLoaded(text)
                    }.onFailure { err ->
                        currentOnError(err.localizedMessage ?: "Import error")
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
            val currentOnResult by rememberUpdatedState(onResult)
            var pendingContent by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument(mimeType)
            ) { uri ->
                val payload = pendingContent
                pendingContent = null
                if (uri != null && payload != null) {
                    runCatching {
                        ctx.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                            it.write(payload)
                        } ?: error("OutputStream unavailable")
                        currentOnResult(true, null)
                    }.onFailure { err ->
                        currentOnResult(false, err.localizedMessage)
                    }
                }
            }
            val launchExport: (String, String) -> Unit = { defaultFileName, content ->
                pendingContent = content
                launcher.launch(defaultFileName)
            }
            launchExport
        }
        PlatformAndroidUiBridge.genericFileImporterProvider = { onLoaded, onError ->
            val ctx = LocalContext.current
            val currentOnLoaded by rememberUpdatedState(onLoaded)
            val currentOnError by rememberUpdatedState(onError)
            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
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
                            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                            val prefix = if (mime.contains("png") || displayName.endsWith(".png", true)) "data:image/png;base64," else "data:image/jpeg;base64,"
                            currentOnLoaded(displayName, null, "$prefix$b64")
                        } else {
                            val text = ctx.contentResolver.openInputStream(uri)
                                ?.bufferedReader(Charsets.UTF_8)
                                ?.use { it.readText() }
                                .orEmpty()
                            currentOnLoaded(displayName, text, null)
                        }
                    }.onFailure { err ->
                        currentOnError(err.localizedMessage ?: "Import error")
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
            ShioriPrintManager.printHtmlBooklet(
                context = ctx,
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
    }

    override fun onResume() {
        super.onResume()
        ShizukuManager.refreshStatus(this, activeAppLanguage)
        AppUpdateManager.syncLockState(this, activeAppLanguage)
        LiveUpdatesManager.refreshPromotedPermissionState(this)
    }
}
