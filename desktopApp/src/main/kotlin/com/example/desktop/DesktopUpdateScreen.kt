package com.example.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.SaidText as Text
import com.example.core.uikit.AuroraFlowBackground
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveSectionHeader
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.ExpressiveWaveProgressBar
import com.example.core.uikit.LiquidGlassCard
import com.example.data.prefs.UiStyle
import com.example.shared.AppBuildInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Path

/** Asked for by the app itself: waits until it is closed, puts the new version in its place and opens it. */
@Composable
fun DesktopUpdateScreen(
    sourceDir: Path,
    installDir: Path,
    onExit: () -> Unit,
    waitMs: Long = 60_000,
    open: (Path) -> Unit = DesktopUpdater::launch
) {
    val prefs = remember { DesktopStorage.readExisting()?.prefs }
    var progress by remember { mutableFloatStateOf(0f) }
    var problem by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        problem = null
        progress = 0f
        try {
            withContext(Dispatchers.IO) {
                val bytes = DesktopInstallerOps.replaceInstalled(sourceDir, installDir, waitMs) { percent, _ -> progress = percent / 100f }
                // The list of installed programs says the new number; a copy that was only unpacked is not in it.
                if (DesktopInstallerOps.registeredDir() == installDir) {
                    DesktopInstallerOps.registerWindowsIntegration(
                        installDir = installDir,
                        createDesktopShortcut = false,
                        createStartMenuShortcut = false,
                        registerUninstall = true,
                        estKb = bytes / 1024L,
                        version = AppBuildInfo.APP_VERSION_NAME
                    )
                }
                open(installDir)
            }
            onExit()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            problem = e.message ?: e.javaClass.simpleName
        }
    }

    FamilyTravelExpressiveTheme(
        themeId = prefs?.themeId ?: com.example.data.prefs.ExpressiveThemeId.SAKURA_INDIGO,
        isDark = prefs?.isDarkMode ?: false,
        oledBlack = prefs?.oledBlack ?: false,
        uiStyle = UiStyle.fromCode(prefs?.uiStyleCode.orEmpty()),
        fontScale = 1f,
        appLanguage = AppLanguage.fromCode(prefs?.appLanguageCode.orEmpty())
    ) {
        AuroraFlowBackground {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                LiquidGlassCard(cornerRadius = 28.dp, strong = true, modifier = Modifier.widthIn(max = 560.dp).testTag("desktop_update")) {
                    ExpressiveSectionHeader(title = "${AppBuildInfo.APP_VERSION_NAME} に更新しています", emoji = "sparkles")
                    Spacer(Modifier.height(10.dp))
                    val failed = problem
                    if (failed == null) {
                        ExpressiveWaveProgressBar(progress = progress, height = 12.dp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (progress == 0f) "アプリが閉じるのを待っています" else "予定や写真はそのまま残ります。終わるとアプリが開きます",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Text(failed, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExpressiveTonalButton(text = "閉じる", onClick = onExit)
                            ExpressiveGradientButton(text = "もう一度試す", icon = Icons.Default.Refresh, onClick = { attempt++ })
                        }
                    }
                }
            }
        }
    }
}
