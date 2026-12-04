package com.example.service

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

object GoogleAuthAndCredHelper {

    private const val TAG = "GoogleAuthHelper"

    fun isFirebaseAvailable(context: Context): Boolean {
        return runCatching {
            FirebaseApp.getApps(context.applicationContext).isNotEmpty() ||
                FirebaseApp.initializeApp(context.applicationContext) != null
        }.getOrDefault(false)
    }

    /**
     * Interactive Google Sign-In using Jetpack Credential Manager with GetSignInWithGoogleOption
     * in its own single-option GetCredentialRequest (Android API 36 responsive sheet compliant).
     */
    suspend fun signInInteractiveWithGoogle(
        activityContext: Context,
        language: AppLanguage = AppLanguage.JA
    ): Result<FirebaseUser> {
        val extra = AppLocalization.stringsFor(language).extra
        if (!isFirebaseAvailable(activityContext)) {
            return Result.failure(IllegalStateException(extra.authErrNotInit))
        }
        val webClientId = runCatching {
            activityContext.getString(R.string.default_web_client_id)
        }.getOrElse {
            return Result.failure(IllegalStateException(extra.authErrNoClientId))
        }
        if (webClientId.isBlank()) {
            return Result.failure(IllegalStateException(extra.authErrNoClientId))
        }

        val credentialManager = CredentialManager.create(activityContext)
        val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            val cred = result.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdCred = GoogleIdTokenCredential.createFrom(cred.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdCred.idToken, null)
                val authResult = FirebaseAuth.getInstance().signInWithCredential(firebaseCred).await()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException(extra.authErrNoAccount))
                Result.success(user)
            } else {
                Result.failure(IllegalStateException(extra.authErrFailedFmt.format(cred.type)))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            Result.failure(IllegalStateException(extra.authErrCancelled))
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available on device: ${e.message}", e)
            Result.failure(IllegalStateException(extra.authErrNoAccount))
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager error: ${e.message}", e)
            Result.failure(IllegalStateException(extra.authErrFailedFmt.format(e.localizedMessage ?: "CredentialError")))
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected Firebase Google Sign-In failure", e)
            Result.failure(e)
        }
    }

    /**
     * Separate single-option silent credential check using GetGoogleIdOption.
     */
    suspend fun trySilentGoogleSignIn(activityContext: Context): FirebaseUser? {
        if (!isFirebaseAvailable(activityContext)) return null
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) return auth.currentUser
        val webClientId = runCatching {
            activityContext.getString(R.string.default_web_client_id)
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null

        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = CredentialManager.create(activityContext).getCredential(
                request = request,
                context = activityContext
            )
            val cred = result.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdCred = GoogleIdTokenCredential.createFrom(cred.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdCred.idToken, null)
                auth.signInWithCredential(firebaseCred).await().user
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Silent Google Sign-In skipped: ${e.message}")
            null
        }
    }

    suspend fun signOut(context: Context) {
        runCatching {
            if (isFirebaseAvailable(context)) {
                FirebaseAuth.getInstance().signOut()
            }
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
