package com.example.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.PlainErrors
import com.example.core.i18n.SaidText
import com.example.core.i18n.SaidText as Text
import com.example.core.i18n.said
import com.example.core.platform.platformTicketDots
import com.example.core.uikit.ExpressiveDialogShell
import com.example.core.uikit.ExpressiveGlassTextField
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveLoadingPulse
import com.example.core.uikit.ExpressiveSegmentedGroup
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.LiquidGlassCard
import com.example.domain.TicketCode
import kotlin.math.floor

@Composable
fun DesktopSignInDialog(
    controller: DesktopPlannerController,
    isBusy: Boolean,
    authError: String?,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var way by remember { mutableIntStateOf(0) }
    ExpressiveDialogShell(
        title = said("パソコンでサインイン"),
        subtitle = said("スマホと同じ旅行が、パソコンでも見られます"),
        emoji = "globe",
        onDismiss = onDismiss,
        modifier = Modifier.widthIn(max = 560.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ExpressiveSegmentedGroup(
                options = listOf(said("スマホで"), said("メールで"), said("そのほか")),
                selectedIndex = way,
                onSelect = { way = it },
                scrollable = false
            )
            if (isBusy) ExpressiveLoadingPulse(label = said("サインインしています"))
            if (!authError.isNullOrBlank()) {
                LiquidGlassCard(cornerRadius = 18.dp, strong = false) {
                    Text(
                        SaidText.say(PlainErrors.plain(authError, strings.language), strings.language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            when (way) {
                0 -> WithThePhone(controller)
                1 -> WithMail(controller, isBusy)
                else -> OtherWays(controller, isBusy)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                ExpressiveTonalButton(text = strings.cancel, onClick = onDismiss)
            }
        }
    }
}

/** The code is good for as long as it is on the screen. */
@Composable
private fun WithThePhone(controller: DesktopPlannerController) {
    val host = remember { runCatching { controller.hostPhoneSignIn() }.getOrNull() }
    DisposableEffect(host) { onDispose { host?.close() } }
    if (host == null || host.invitation.places.isEmpty()) {
        Text("このパソコンはWi-Fiにつながっていません。スマホと同じWi-Fiにつないでから、もう一度開いてください", style = MaterialTheme.typography.bodyMedium)
        return
    }
    val dots = remember(host) { platformTicketDots(TicketCode("QR_CODE", host.invitation.code())) }
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        if (dots != null) {
            val label = said("スマホで読むQRコード")
            Box(
                Modifier.background(Color.White, RoundedCornerShape(16.dp)).padding(16.dp).size(196.dp).testTag("pc_sign_in_code")
                    .semantics { contentDescription = label }
                    .drawBehind {
                        val cell = floor(minOf(size.width / dots.width, size.height / dots.height)).coerceAtLeast(1f)
                        val from = Offset(floor((size.width - cell * dots.width) / 2f), floor((size.height - cell * dots.height) / 2f))
                        for (y in 0 until dots.height) for (x in 0 until dots.width) {
                            if (dots[x, y]) drawRect(Color.Black, from + Offset(x * cell, y * cell), Size(cell, cell))
                        }
                    }
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("1. スマホをこのパソコンと同じWi-Fiにつなぎます", style = MaterialTheme.typography.bodyMedium)
            Text("2. スマホのアプリの「共有」のタブで「パソコンもサインインする」を押します", style = MaterialTheme.typography.bodyMedium)
            Text("3. このQRコードを読んで、アカウントを選びます", style = MaterialTheme.typography.bodyMedium)
        }
    }
    Text(
        "Windowsが通信を許可するか聞いたら、「許可」を押してください。パスワードはどこにも入れません",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ColumnScope.WithMail(controller: DesktopPlannerController, isBusy: Boolean) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var createAccount by remember { mutableStateOf(false) }
    Text(
        "スマホのGoogleアカウントとは別のアカウントになります。サインインしたあと、家族コードで参加してください",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    ExpressiveSegmentedGroup(
        options = listOf(said("サインイン"), said("新しく作る")),
        selectedIndex = if (createAccount) 1 else 0,
        onSelect = { createAccount = it == 1 },
        scrollable = false
    )
    if (createAccount) {
        ExpressiveGlassTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("名前（なくてもよい）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
    ExpressiveGlassTextField(value = email, onValueChange = { email = it }, label = { Text("メールアドレス") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    ExpressiveGlassTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("パスワード（6文字以上）") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth()
    )
    ExpressiveGradientButton(
        text = said(if (createAccount) "アカウントを作る" else "メールでサインイン"),
        icon = Icons.Default.Email,
        enabled = !isBusy && email.isNotBlank() && password.isNotBlank(),
        onClick = { controller.signInWithEmail(email, password, createAccount, displayName) },
        modifier = Modifier.fillMaxWidth()
    )
}

/** For those who run the family's cloud themselves. */
@Composable
private fun ColumnScope.OtherWays(controller: DesktopPlannerController, isBusy: Boolean) {
    var clientId by remember { mutableStateOf("") }
    var clientSecret by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    Text(
        "Google Cloudで「デスクトップ アプリ」のクライアントIDを作った人は、ブラウザーでもサインインできます",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    ExpressiveGlassTextField(value = clientId, onValueChange = { clientId = it }, label = { Text("クライアントID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    ExpressiveGlassTextField(
        value = clientSecret,
        onValueChange = { clientSecret = it },
        label = { Text("クライアント シークレット") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth()
    )
    ExpressiveGradientButton(
        text = said("ブラウザーでサインイン"),
        icon = Icons.AutoMirrored.Filled.Login,
        enabled = !isBusy && (clientId.isNotBlank() || controller.canSignInWithBrowser),
        onClick = { controller.signInWithGoogleBrowser(clientId, clientSecret) },
        modifier = Modifier.fillMaxWidth()
    )
    ExpressiveGlassTextField(value = token, onValueChange = { token = it }, label = { Text("Google IDトークン") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
    ExpressiveTonalButton(
        text = said("トークンでサインイン"),
        icon = Icons.Default.Key,
        enabled = !isBusy && token.isNotBlank(),
        onClick = { controller.signInWithGoogleIdToken(token) }
    )
}
