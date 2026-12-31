package com.example.ui.features

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.PlainErrors
import com.example.core.i18n.SaidText as Text
import com.example.core.platform.isDesktopPlatform
import com.example.core.platform.platformOpenExternalUrl
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.ExpressiveWaveProgressBar
import com.example.domain.ReleaseNotes
import com.example.service.AppUpdateUiState
import com.example.service.GitHubReleaseInfo
import com.example.ui.state.TravelPlannerController

/** The version that an update is about, from the moment it is found until it is installed. */
val AppUpdateUiState.release: GitHubReleaseInfo?
    get() = when (this) {
        is AppUpdateUiState.UpdateAvailable -> release
        is AppUpdateUiState.Downloading -> release
        is AppUpdateUiState.Verifying -> release
        is AppUpdateUiState.InstallingViaShizuku -> release
        is AppUpdateUiState.AskingToInstall -> release
        is AppUpdateUiState.Installed -> release
        is AppUpdateUiState.Error -> release
        else -> null
    }

private fun megabytes(bytes: Long): String {
    val tenths = bytes * 10 / (1024 * 1024)
    return "${tenths / 10}.${tenths % 10}"
}

/**
 * An update from beginning to end in one place: what is new, the button, how far it is, and what to do when it
 * did not work. The home screen and the settings show the same.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppUpdateSteps(state: AppUpdateUiState, controller: TravelPlannerController, modifier: Modifier = Modifier) {
    val release = state.release ?: return
    val tokens = LocalLiquidGlassTokens.current
    val language = LocalAppStrings.current.language
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val small = MaterialTheme.typography.bodySmall
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (state) {
            is AppUpdateUiState.UpdateAvailable -> {
                Text(
                    "いまは ${state.currentVersion} です。予定や写真はそのまま残ります",
                    style = small,
                    color = quiet
                )
                WhatIsNew(remember(release.releaseNotes, language) { ReleaseNotes.changes(release.releaseNotes, language) })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveGradientButton(
                        text = "更新する",
                        icon = Icons.Default.SystemUpdate,
                        onClick = { controller.installAppUpdate(release) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("app_update_install")
                    )
                    ExpressiveTonalButton(
                        text = "公開ページを見る",
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = { controller.openUpdateReleasePage(release) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("app_update_page")
                    )
                }
            }
            is AppUpdateUiState.Downloading -> {
                ExpressiveWaveProgressBar(progress = state.progress.coerceIn(0f, 1f), height = 8.dp)
                val whole = if (release.apkSizeBytes > 0) "（全部で${megabytes(release.apkSizeBytes)}MB）" else ""
                Text("受け取っています：${(state.progress * 100).toInt()}%$whole", style = small)
            }
            is AppUpdateUiState.Verifying -> Text("届いたファイルが本物か確かめています", style = small)
            is AppUpdateUiState.InstallingViaShizuku -> Text(
                if (isDesktopPlatform) "アプリをいったん閉じて入れ替えます。終わるとひとりでに開きます" else "入れています。アプリが閉じたら、もう一度開いてください",
                style = small
            )
            is AppUpdateUiState.AskingToInstall -> {
                Text(
                    "スマホの確認の画面で「更新」を押してください。初めてのときは、先に「この提供元のアプリを許可」をオンにします",
                    style = small
                )
                ExpressiveGradientButton(
                    text = "確認の画面をもう一度出す",
                    icon = Icons.Default.SystemUpdate,
                    onClick = { controller.installAppUpdate(release) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("app_update_ask_again")
                )
            }
            is AppUpdateUiState.Installed -> Text(
                "${release.versionName} になりました",
                style = small,
                color = tokens.successColor,
                fontWeight = FontWeight.SemiBold
            )
            is AppUpdateUiState.Error -> {
                Text(PlainErrors.plain(state.message, language), style = small, color = tokens.dangerColor)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveGradientButton(
                        text = "もう一度試す",
                        icon = Icons.Default.Refresh,
                        onClick = { controller.installAppUpdate(release) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("app_update_again")
                    )
                    ExpressiveTonalButton(
                        text = "ブラウザで受け取る",
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = { platformOpenExternalUrl(release.apkDownloadUrl.ifBlank { release.htmlUrl }) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("app_update_browser")
                    )
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun WhatIsNew(changes: List<String>) {
    if (changes.isEmpty()) return
    var all by remember(changes) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("新しくなったこと", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        changes.take(if (all) changes.size else 3).forEach {
            androidx.compose.material3.Text("・$it", style = MaterialTheme.typography.bodySmall)
        }
        if (changes.size > 3) {
            ExpressiveTonalButton(
                text = if (all) "たたむ" else "ほかの${changes.size - 3}件も見る",
                onClick = { all = !all },
                modifier = Modifier.heightIn(min = 40.dp).testTag("app_update_more")
            )
        }
    }
}
