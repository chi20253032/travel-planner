package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.firebase.configureAppCheck
import com.example.core.i18n.AppLanguage
import com.example.service.AppUpdateManager
import com.example.service.LiveUpdatesManager
import com.example.service.ShizukuManager
import com.example.ui.foldable.rememberDevicePosture
import com.example.ui.screens.AnimatedIntroSplash
import com.example.ui.screens.MainShellScreen
import com.example.ui.screens.UnifiedOnboardingScreen
import com.example.ui.viewmodel.TravelViewModel

class MainActivity : ComponentActivity() {

    @Volatile
    private var activeAppLanguage: AppLanguage = AppLanguage.SYSTEM

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        ShizukuManager.initialize(this, activeAppLanguage)
        LiveUpdatesManager.refreshPromotedPermissionState(this)
        enableEdgeToEdge()

        setContent {
            val viewModel: TravelViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val obtainiumStatus by viewModel.obtainiumStatus.collectAsStateWithLifecycle()
            val widthSizeClass = calculateWindowSizeClass(this).widthSizeClass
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
                        viewModel = viewModel,
                        widthSizeClass = widthSizeClass,
                        posture = posture
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ShizukuManager.refreshStatus(this, activeAppLanguage)
        AppUpdateManager.syncLockState(this, activeAppLanguage)
        LiveUpdatesManager.refreshPromotedPermissionState(this)
    }
}
