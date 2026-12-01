package com.example.core.uikit

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalAppStrings
import com.example.service.ExternalBrowserHelper

object KeepAndroidOpenCampaign {
    const val OFFICIAL_URL = "https://keepandroidopen.org"
    const val HASHTAG = "#KeepAndroidOpen"

    fun buildShareMessage(language: AppLanguage = AppLanguage.EN): String = when (language) {
        AppLanguage.JA -> buildString {
            appendLine("Androidの自由なアプリ導入（サイドロード・GitHub Releases・Obtainium・Shizuku連携等の独立配布）を守ろう。")
            appendLine("端末の所有者が自分で選んだアプリを自由にインストールできるオープンなAndroidの未来を支持します。")
            appendLine()
            appendLine("詳細・賛同はこちら: $OFFICIAL_URL")
            append("$HASHTAG #Android")
        }
        else -> buildString {
            appendLine("Keep Android Open: protect open APK distribution, sideloading, GitHub Releases, Obtainium, and Shizuku tools.")
            appendLine("Device owners should always be free to install software of their choice.")
            appendLine()
            appendLine("Learn more: $OFFICIAL_URL")
            append("$HASHTAG #Android")
        }
    }

    fun openCampaignSite(context: Context): Boolean =
        ExternalBrowserHelper.launchSystemBrowser(context, OFFICIAL_URL)

    fun shareCampaign(context: Context, strings: AppStrings? = null): Boolean {
        val lang = strings?.language ?: AppLanguage.EN
        val subject = strings?.kaoTitle ?: "Keep Android Open"
        val chooserTitle = strings?.kaoShareBtn ?: "Share Keep Android Open"
        return runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "$subject — $HASHTAG")
                putExtra(Intent.EXTRA_TEXT, buildShareMessage(lang))
            }
            val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}

/**
 * Compact Liquid Glass awareness & share banner for the Home Dashboard.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeepAndroidOpenBanner(
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current

    LiquidGlassCard(
        cornerRadius = 26.dp,
        strong = true,
        glowAccent = true,
        modifier = modifier.testTag("keep_android_open_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                tokens.successColor.copy(alpha = 0.28f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Public,
                    contentDescription = strings.kaoTitle,
                    tint = tokens.successColor
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.kaoTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    ExpressiveBadgeChip(
                        text = KeepAndroidOpenCampaign.HASHTAG,
                        color = tokens.successColor,
                        selected = true
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = strings.kaoBannerBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpressiveGradientButton(
                text = strings.kaoShareBtn,
                icon = Icons.Default.Share,
                onClick = {
                    val ok = KeepAndroidOpenCampaign.shareCampaign(context, strings)
                    if (!ok) {
                        onShowToast("Share sheet unavailable")
                    }
                },
                modifier = Modifier.testTag("kao_banner_share_button")
            )
            ExpressiveTonalButton(
                text = strings.kaoOpenSiteBtn,
                icon = Icons.Default.OpenInBrowser,
                tint = tokens.successColor,
                onClick = { KeepAndroidOpenCampaign.openCampaignSite(context) },
                modifier = Modifier.testTag("kao_banner_open_site_button")
            )
            ExpressiveTonalButton(
                text = strings.kaoCopyBtn,
                icon = Icons.Default.ContentCopy,
                onClick = {
                    ClipboardUtils.copyText(
                        context,
                        strings.kaoTitle,
                        KeepAndroidOpenCampaign.buildShareMessage(strings.language)
                    )
                    onShowToast(strings.kaoCopiedToast)
                },
                modifier = Modifier.testTag("kao_banner_copy_button")
            )
        }
    }
}

/**
 * Full advocacy & open-distribution card for Lab/Tools and Settings.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeepAndroidOpenCard(
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current

    LiquidGlassCard(
        cornerRadius = 26.dp,
        strong = true,
        glowAccent = true,
        modifier = modifier.testTag("keep_android_open_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(tokens.successColor.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = strings.kaoCardTitle,
                        tint = tokens.successColor
                    )
                }
                Column {
                    Text(
                        text = strings.kaoCardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = KeepAndroidOpenCampaign.OFFICIAL_URL,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.successColor
                    )
                }
            }
            ExpressiveBadgeChip(
                text = "OPEN APK",
                color = tokens.successColor,
                selected = true
            )
        }

        Spacer(Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, tokens.successColor.copy(alpha = 0.30f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = strings.kaoWhyTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.kaoWhyBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpressiveGradientButton(
                text = strings.kaoShareBtn,
                icon = Icons.Default.Share,
                onClick = {
                    if (!KeepAndroidOpenCampaign.shareCampaign(context, strings)) {
                        onShowToast("Share sheet unavailable")
                    }
                },
                modifier = Modifier.testTag("kao_card_share_button")
            )
            ExpressiveTonalButton(
                text = strings.kaoOpenSiteBtn,
                icon = Icons.Default.OpenInBrowser,
                tint = tokens.successColor,
                onClick = { KeepAndroidOpenCampaign.openCampaignSite(context) },
                modifier = Modifier.testTag("kao_card_open_site_button")
            )
            ExpressiveTonalButton(
                text = strings.kaoCopyBtn,
                icon = Icons.Default.ContentCopy,
                onClick = {
                    ClipboardUtils.copyText(
                        context,
                        strings.kaoTitle,
                        KeepAndroidOpenCampaign.buildShareMessage(strings.language)
                    )
                    onShowToast(strings.kaoCopiedToast)
                },
                modifier = Modifier.testTag("kao_card_copy_button")
            )
        }
    }
}
