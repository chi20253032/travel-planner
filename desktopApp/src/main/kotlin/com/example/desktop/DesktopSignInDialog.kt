package com.example.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveDialogShell
import com.example.core.uikit.ExpressiveGlassTextField
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveLoadingPulse
import com.example.core.uikit.ExpressiveSegmentedGroup
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.LiquidGlassCard

@Composable
fun DesktopSignInDialog(
    controller: DesktopPlannerController,
    isBusy: Boolean,
    authError: String?,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isJa = AppLanguage.resolveEffective(strings.language) == AppLanguage.JA

    var authTab by remember { mutableIntStateOf(0) } // 0=Google Browser OAuth, 1=Email/Password, 2=Google ID Token
    var showAdvancedClientConfig by remember { mutableStateOf(false) }
    var customClientId by remember { mutableStateOf("") }
    var customClientSecret by remember { mutableStateOf("") }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var createAccount by remember { mutableStateOf(false) }

    var rawIdToken by remember { mutableStateOf("") }

    ExpressiveDialogShell(
        title = if (isJa) "PC版クラウドサインイン" else "PC Cloud Sign-In",
        subtitle = if (isJa) "Android版と同じFirebase家族グループと同期" else "Syncs with the same Firebase Family Group as Android",
        emoji = "globe",
        onDismiss = { if (!isBusy) onDismiss() },
        modifier = Modifier.widthIn(max = 560.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExpressiveSegmentedGroup(
                options = if (isJa) {
                    listOf("Googleブラウザー", "メール / パスワード", "IDトークン")
                } else {
                    listOf("Google Browser", "Email & Password", "ID Token")
                },
                selectedIndex = authTab,
                onSelect = { authTab = it },
                scrollable = false
            )

            if (isBusy) {
                ExpressiveLoadingPulse(
                    label = if (isJa) "クラウド認証処理中..." else "Authenticating..."
                )
            }

            if (!authError.isNullOrBlank()) {
                LiquidGlassCard(cornerRadius = 18.dp, strong = false) {
                    Text(
                        text = authError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            when (authTab) {
                0 -> {
                    Text(
                        text = if (isJa) {
                            "既定のブラウザーでGoogleアカウント認証を開きます (PKCEループバック方式)。認証完了後は自動でアプリに戻ります。"
                        } else {
                            "Opens Google authentication in your system browser via local loopback PKCE. Returns automatically after approval."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExpressiveBadgeChip(
                            text = if (isJa) "Desktop OAuth設定" else "Desktop OAuth Client",
                            glyph = "settings",
                            selected = showAdvancedClientConfig,
                            onClick = { showAdvancedClientConfig = !showAdvancedClientConfig }
                        )
                    }
                    if (showAdvancedClientConfig) {
                        ExpressiveGlassTextField(
                            value = customClientId,
                            onValueChange = { customClientId = it },
                            label = { Text(if (isJa) "Desktop OAuth Client ID (任意)" else "Desktop OAuth Client ID (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ExpressiveGlassTextField(
                            value = customClientSecret,
                            onValueChange = { customClientSecret = it },
                            label = { Text(if (isJa) "Desktop Client Secret (任意)" else "Desktop Client Secret (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ExpressiveGradientButton(
                        text = if (isJa) "Googleでブラウザー認証を開く" else "Continue with Google in Browser",
                        icon = Icons.AutoMirrored.Filled.Login,
                        enabled = !isBusy,
                        onClick = {
                            controller.signInWithGoogleBrowser(customClientId, customClientSecret)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                1 -> {
                    ExpressiveSegmentedGroup(
                        options = if (isJa) listOf("サインイン", "新規作成") else listOf("Sign In", "Create Account"),
                        selectedIndex = if (createAccount) 1 else 0,
                        onSelect = { createAccount = it == 1 },
                        scrollable = false
                    )
                    if (createAccount) {
                        ExpressiveGlassTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text(if (isJa) "表示名 (任意)" else "Display Name (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ExpressiveGlassTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text(if (isJa) "メールアドレス" else "Email address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExpressiveGlassTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(if (isJa) "パスワード (6文字以上)" else "Password (6+ chars)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExpressiveGradientButton(
                        text = if (createAccount) {
                            if (isJa) "クラウドアカウントを作成" else "Create Cloud Account"
                        } else {
                            if (isJa) "メールアドレスでサインイン" else "Sign In with Email"
                        },
                        icon = Icons.Default.Email,
                        enabled = !isBusy,
                        onClick = {
                            controller.signInWithEmail(email, password, createAccount, displayName)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                else -> {
                    Text(
                        text = if (isJa) {
                            "取得済みのGoogle IDトークン(JWT)を貼り付けてFirebaseにサインインできます。"
                        } else {
                            "Paste a Google OAuth ID token (JWT) to authenticate directly with Firebase."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExpressiveGlassTextField(
                        value = rawIdToken,
                        onValueChange = { rawIdToken = it },
                        label = { Text("Google ID Token (eyJ...)") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExpressiveGradientButton(
                        text = if (isJa) "トークンでサインイン" else "Sign In with Token",
                        icon = Icons.Default.Key,
                        enabled = !isBusy,
                        onClick = { controller.signInWithGoogleIdToken(rawIdToken) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                ExpressiveTonalButton(
                    text = strings.cancel,
                    enabled = !isBusy,
                    onClick = onDismiss
                )
            }
        }
    }
}
