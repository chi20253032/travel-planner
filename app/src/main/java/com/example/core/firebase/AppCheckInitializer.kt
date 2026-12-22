package com.example.core.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.tasks.await
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

enum class AppCheckMode {
    UNINITIALIZED,
    DEBUG_WITH_TOKEN,
    DEBUG_MISSING_TOKEN,
    RELEASE_RECAPTCHA,
    RELEASE_MISSING_KEY,
    FAILED
}

@Volatile
var currentAppCheckMode: AppCheckMode = AppCheckMode.UNINITIALIZED
    private set

@Volatile
var lastAppCheckInitError: String? = null
    private set

private val providerInstalled = AtomicBoolean(false)

/**
 * Configures Firebase App Check before Compose UI, ViewModels, or any Firebase call.
 * Uses synchronous commit() for debug tokens and reCAPTCHA Enterprise in release builds.
 * Safe to invoke again from onNewIntent when a fresh debug token extra arrives.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val appCheck = FirebaseAppCheck.getInstance()
        appCheck.setTokenAutoRefreshEnabled(true)

        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val intentToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
            val storedToken = prefs.getString(DEBUG_SECRET_KEY, null)?.trim()
            var tokenChanged = false

            if (!intentToken.isNullOrEmpty()) {
                if (intentToken != storedToken) {
                    // Synchronous commit() avoids racing DebugAppCheckProviderFactory initialization.
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, intentToken)
                        .commit()
                    tokenChanged = true
                    Log.d(TAG, "App Check debug secret configured synchronously from Intent extra.")
                }
                currentAppCheckMode = AppCheckMode.DEBUG_WITH_TOKEN
            } else if (!storedToken.isNullOrEmpty()) {
                currentAppCheckMode = AppCheckMode.DEBUG_WITH_TOKEN
                Log.d(TAG, "Using persisted App Check debug secret.")
            } else {
                currentAppCheckMode = AppCheckMode.DEBUG_MISSING_TOKEN
                Log.w(
                    TAG,
                    "No FIREBASE_APPCHECK_DEBUG_TOKEN in Intent extra or SharedPreferences. " +
                        "Sideloaded debug builds require registering the generated debug token in Firebase Console."
                )
            }

            if (providerInstalled.compareAndSet(false, true)) {
                appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            } else if (tokenChanged) {
                appCheck.getAppCheckToken(true)
                Log.d(TAG, "Requested forced App Check token refresh after debug secret update.")
            }
            lastAppCheckInitError = null
        } else {
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId).trim()
                val isPlaceholder = siteKey.contains("pending-publish", ignoreCase = true) ||
                    siteKey.contains("YOUR_RECAPTCHA", ignoreCase = true)
                if (siteKey.isNotBlank() && !isPlaceholder) {
                    if (providerInstalled.compareAndSet(false, true)) {
                        appCheck.installAppCheckProviderFactory(
                            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                        )
                        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                    }
                    currentAppCheckMode = AppCheckMode.RELEASE_RECAPTCHA
                    lastAppCheckInitError = null
                } else {
                    currentAppCheckMode = AppCheckMode.RELEASE_MISSING_KEY
                    lastAppCheckInitError = "recaptcha_site_key is blank or placeholder."
                    Log.e(TAG, lastAppCheckInitError!!)
                }
            } else {
                currentAppCheckMode = AppCheckMode.RELEASE_MISSING_KEY
                lastAppCheckInitError = "recaptcha_site_key string resource not found in package."
                Log.e(TAG, lastAppCheckInitError!!)
            }
        }
    } catch (e: Exception) {
        currentAppCheckMode = AppCheckMode.FAILED
        lastAppCheckInitError = e.localizedMessage ?: e.javaClass.simpleName
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Forces a fresh App Check token exchange (used once on invalid/expired token errors).
 */
suspend fun refreshAppCheckTokenOrNull(forceRefresh: Boolean = true): String? = try {
    val result = FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh).await()
    result.token.takeIf { it.isNotBlank() }
} catch (e: Exception) {
    Log.w(TAG, "Forced App Check token refresh failed: ${e.localizedMessage}", e)
    null
}

fun appCheckFailureHint(isJapanese: Boolean): String = when (currentAppCheckMode) {
    AppCheckMode.DEBUG_MISSING_TOKEN -> if (isJapanese) {
        "Firebase App Check デバッグトークンが未設定です。AI Studio プレビューから起動するか、sideload デバッグAPKの場合はログcatの Debug token を Firebase Console (App Check > デバッグトークン管理) に登録してください。"
    } else {
        "Firebase App Check debug token is missing. Launch from AI Studio preview, or register this debug build's token in Firebase Console > App Check."
    }
    AppCheckMode.RELEASE_MISSING_KEY -> if (isJapanese) {
        "リリース版用の recaptcha_site_key が未設定です。Firebase Console / Google Cloud で Android 用 reCAPTCHA Enterprise キーを確認してください。"
    } else {
        "recaptcha_site_key is missing or placeholder for this release build. Verify your Android reCAPTCHA Enterprise key in Google Cloud / Firebase Console."
    }
    AppCheckMode.RELEASE_RECAPTCHA -> if (isJapanese) {
        "Firebase App Check トークンが無効と判定されました。Google Cloud の reCAPTCHA Enterprise キーがパッケージ名 (com.aistudio.familytravelplanner.pvmkyb) と現在の署名鍵に対応しているか確認してください。"
    } else {
        "Firebase App Check token was rejected. Confirm your reCAPTCHA Enterprise key matches package com.aistudio.familytravelplanner.pvmkyb and this build's signing key."
    }
    else -> if (isJapanese) {
        "Firebase App Check トークンが無効または期限切れです。アプリを再起動するか、AI Studio プレビューの Firebase 設定（App Check）を確認してください。"
    } else {
        "Firebase App Check token is invalid or expired. Restart the app or verify Firebase App Check configuration."
    }
}
