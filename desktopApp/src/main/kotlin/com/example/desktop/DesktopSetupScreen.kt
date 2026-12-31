package com.example.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.CatalogTranslations
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.SaidText
import com.example.core.platform.PlatformVerticalScrollbar
import com.example.core.uikit.AuroraFlowBackground
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveGlassSwitch
import com.example.core.uikit.ExpressiveGlassTextField
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveSegmentedGroup
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.ExpressiveWaveProgressBar
import com.example.core.uikit.LanguageSelectorCard
import com.example.core.uikit.LiquidGlassCard
import com.example.data.prefs.ExpressiveThemeId
import com.example.shared.AppBuildInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.file.Path
import javax.swing.JFileChooser
import kotlin.system.exitProcess

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopSetupScreen(
    uninstallMode: Boolean,
    sourceDir: Path,
    onExit: () -> Unit
) {
    // Installed over a version that is in use already, nothing of the family's own choices is asked or changed.
    val known = remember { DesktopStorage.readExisting()?.prefs }
    var language by remember { mutableStateOf(known?.let { AppLanguage.fromCode(it.appLanguageCode) } ?: AppLanguage.SYSTEM) }
    var themeId by remember { mutableStateOf(known?.themeId ?: ExpressiveThemeId.SAKURA_INDIGO) }
    var darkMode by remember { mutableStateOf(known?.isDarkMode ?: false) }
    var ownerName by remember { mutableStateOf("") }
    var includeStarterTrip by remember { mutableStateOf(true) }
    var installDirText by remember { mutableStateOf((DesktopInstallerOps.installedDir() ?: DesktopInstallerOps.defaultInstallDir()).toString()) }
    var createDesktopShortcut by remember { mutableStateOf(true) }
    var createStartMenuShortcut by remember { mutableStateOf(true) }
    var registerUninstall by remember { mutableStateOf(true) }
    var launchAfterFinish by remember { mutableStateOf(true) }

    var step by remember { mutableIntStateOf(0) } // 0=Welcome, 1=InitialConfig, 2=Location, 3=Installing, 4=Done
    var progressPercent by remember { mutableIntStateOf(0) }
    var currentFile by remember { mutableStateOf("") }
    var installError by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val setupStrings = remember(language) { DesktopSetupI18n.stringsFor(language) }

    FamilyTravelExpressiveTheme(
        themeId = themeId,
        isDark = darkMode,
        oledBlack = false,
        fontScale = 1.0f,
        appLanguage = language
    ) {
        val strings = LocalAppStrings.current
        AuroraFlowBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassCard(cornerRadius = 24.dp, strong = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (uninstallMode) setupStrings.uninstallTitle else setupStrings.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = AppBuildInfo.ENGINE_LABEL,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            ExpressiveBadgeChip(
                                text = "v${AppBuildInfo.APP_VERSION_NAME}",
                                selected = true
                            )
                        }
                    }

                    if (!uninstallMode) {
                        val labels = listOf(
                            setupStrings.stepWelcome,
                            setupStrings.stepConfig,
                            setupStrings.stepLocation,
                            setupStrings.stepInstalling,
                            setupStrings.stepDone
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            labels.withIndex().filterNot { known != null && it.index == 1 }.forEachIndexed { place, (idx, lbl) ->
                                ExpressiveBadgeChip(
                                    text = "${place + 1}. $lbl",
                                    selected = idx == step,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    LiquidGlassCard(
                        cornerRadius = 28.dp,
                        strong = true,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        val setupScroll = rememberScrollState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(setupScroll),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                            if (uninstallMode) {
                                Text(
                                    setupStrings.uninstallTitle,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${setupStrings.uninstallPrompt}\n\n${sourceDir.toAbsolutePath()}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            } else {
                                when (step) {
                                    0 -> {
                                        Text(
                                            setupStrings.heroHeading,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            setupStrings.heroDesc,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        LanguageSelectorCard(
                                            selectedCode = language.code,
                                            onSelectLanguage = { language = it }
                                        )
                                    }
                                    1 -> {
                                        Text(
                                            setupStrings.initialHeading,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        ExpressiveGlassTextField(
                                            value = ownerName,
                                            onValueChange = { ownerName = it },
                                            label = { Text(setupStrings.ownerLabel) },
                                            placeholder = { Text(strings.services.defaultRoleLeader) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth().testTag("setup_owner_input")
                                        )
                                        ExpressiveSegmentedGroup(
                                            options = listOf(setupStrings.glassLight, setupStrings.glassDark),
                                            selectedIndex = if (darkMode) 1 else 0,
                                            onSelect = { darkMode = it == 1 },
                                            scrollable = false
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ExpressiveThemeId.entries.forEach { tid ->
                                                ExpressiveBadgeChip(
                                                    text = CatalogTranslations.localizedThemeName(tid, language),
                                                    selected = themeId == tid,
                                                    onClick = { themeId = tid }
                                                )
                                            }
                                        }
                                        SetupToggleRow(setupStrings.starterTripOpt, includeStarterTrip) {
                                            includeStarterTrip = it
                                        }
                                        Text(
                                            setupStrings.configSavedHint,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    2 -> {
                                        Text(
                                            setupStrings.stepLocation,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            ExpressiveGlassTextField(
                                                value = installDirText,
                                                onValueChange = { installDirText = it },
                                                label = { Text(setupStrings.stepLocation) },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            ExpressiveTonalButton(
                                                text = setupStrings.btnBrowse,
                                                icon = Icons.Default.FolderOpen,
                                                onClick = {
                                                    val chooser = JFileChooser(DesktopInstallerOps.defaultInstallDir().toFile())
                                                    chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                                                    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                                        installDirText = chooser.selectedFile.toPath().resolve("FamilyTravelPlanner").toString()
                                                    }
                                                }
                                            )
                                        }
                                        SetupToggleRow(setupStrings.optDesktopIcon, createDesktopShortcut) { createDesktopShortcut = it }
                                        SetupToggleRow(setupStrings.optStartMenu, createStartMenuShortcut) { createStartMenuShortcut = it }
                                        SetupToggleRow(setupStrings.optRegistryUninstall, registerUninstall) { registerUninstall = it }
                                        SetupToggleRow(setupStrings.optLaunchAfter, launchAfterFinish) { launchAfterFinish = it }
                                    }
                                    3 -> {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ExpressiveBadgeChip(text = "$progressPercent%", selected = true)
                                            Text(
                                                setupStrings.stepInstalling,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            ExpressiveWaveProgressBar(
                                                progress = (progressPercent / 100f).coerceIn(0f, 1f),
                                                height = 14.dp
                                            )
                                            Text(
                                                currentFile.ifBlank { installDirText },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    else -> {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ExpressiveBadgeChip(
                                                text = if (installError == null) "100% OK" else "ERROR",
                                                selected = true
                                            )
                                            Text(
                                                text = installError?.let { SaidText.say(it, language) } ?: setupStrings.doneHeading,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (installError == null) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.error
                                                }
                                            )
                                            Text(installDirText, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                            }
                            PlatformVerticalScrollbar(
                                state = setupScroll,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }

                    LiquidGlassCard(cornerRadius = 22.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExpressiveBadgeChip(
                                text = strings.appTitle,
                                glyph = "sparkles"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (uninstallMode) {
                                    ExpressiveTonalButton(text = setupStrings.btnClose, onClick = onExit)
                                    ExpressiveGradientButton(
                                        text = setupStrings.uninstallTitle,
                                        onClick = {
                                            DesktopInstallerOps.performUninstall(sourceDir)
                                            exitProcess(0)
                                        }
                                    )
                                } else when (step) {
                                    0 -> ExpressiveGradientButton(
                                        text = setupStrings.btnNext,
                                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                                        onClick = { step = if (known == null) 1 else 2 }
                                    )
                                    1 -> {
                                        ExpressiveTonalButton(
                                            text = setupStrings.btnBack,
                                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                                            onClick = { step = 0 }
                                        )
                                        ExpressiveGradientButton(
                                            text = setupStrings.btnNext,
                                            icon = Icons.AutoMirrored.Filled.ArrowForward,
                                            onClick = { step = 2 }
                                        )
                                    }
                                    2 -> {
                                        ExpressiveTonalButton(
                                            text = setupStrings.btnBack,
                                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                                            onClick = { step = if (known == null) 1 else 0 }
                                        )
                                        ExpressiveGradientButton(
                                            text = setupStrings.btnInstallNow,
                                            icon = Icons.Default.Download,
                                            onClick = {
                                                step = 3
                                                installError = null
                                                scope.launch {
                                                    runCatching {
                                                        withContext(Dispatchers.IO) {
                                                            val target = Path.of(installDirText)
                                                            val bytes = DesktopInstallerOps.replaceInstalled(sourceDir, target, waitMs = 2_000) { pct, rel ->
                                                                progressPercent = (pct * 0.85f).toInt().coerceIn(0, 85)
                                                                currentFile = rel
                                                            }
                                                            progressPercent = 92
                                                            if (known == null) DesktopStorage.writePreInstallConfig(
                                                                language = language,
                                                                themeId = themeId,
                                                                darkMode = darkMode,
                                                                oledBlack = false,
                                                                ownerName = ownerName,
                                                                includeStarterTrip = includeStarterTrip
                                                            )
                                                            progressPercent = 97
                                                            DesktopInstallerOps.registerWindowsIntegration(
                                                                installDir = target,
                                                                createDesktopShortcut = createDesktopShortcut,
                                                                createStartMenuShortcut = createStartMenuShortcut,
                                                                registerUninstall = registerUninstall,
                                                                estKb = maxOf(1024L, bytes / 1024L),
                                                                version = AppBuildInfo.APP_VERSION_NAME
                                                            )
                                                            progressPercent = 100
                                                        }
                                                    }.onFailure { err ->
                                                        installError = err.message ?: "Install error"
                                                    }
                                                    step = 4
                                                }
                                            }
                                        )
                                    }
                                    4 -> if (installError != null) ExpressiveTonalButton(
                                        text = setupStrings.btnBack,
                                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                                        onClick = { step = 2 }
                                    ) else ExpressiveGradientButton(
                                        text = if (launchAfterFinish && installError == null) {
                                            setupStrings.btnLaunchFinish
                                        } else {
                                            setupStrings.btnClose
                                        },
                                        icon = Icons.Default.CheckCircle,
                                        onClick = {
                                            if (launchAfterFinish && installError == null) {
                                                runCatching {
                                                    val exe = Path.of(installDirText).resolve("FamilyTravelPlanner.exe").toFile()
                                                    if (exe.exists()) {
                                                        ProcessBuilder(exe.absolutePath).directory(exe.parentFile).start()
                                                    }
                                                }
                                            }
                                            onExit()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        ExpressiveGlassSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
