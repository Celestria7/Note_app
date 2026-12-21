package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface AuthAttemptResult {
    data class Success(val user: FirebaseUser) : AuthAttemptResult
    data object Cancelled : AuthAttemptResult
    data object NoCredential : AuthAttemptResult
    data class Failure(val message: String) : AuthAttemptResult
}

object GoogleAuthHelper {
    private const val TAG = "GoogleAuthHelper"

    /**
     * Explicit interactive Google Sign-In button flow using GetSignInWithGoogleOption.
     */
    suspend fun signInInteractive(context: Context): AuthAttemptResult {
        val activity = context.findActivity()
            ?: return AuthAttemptResult.Failure(context.getString(R.string.auth_error_generic))

        val serverClientId = context.getString(R.string.default_web_client_id)
        val credentialManager = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return executeCredentialRequest(activity, credentialManager, request)
    }

    /**
     * Silent startup check using GetGoogleIdOption with filterByAuthorizedAccounts = true.
     * Never throws or disrupts the UI when no authorized credential exists.
     */
    suspend fun trySilentSignIn(context: Context): FirebaseUser? {
        val activity = context.findActivity() ?: return null
        val serverClientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
            ?: return null
        val credentialManager = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .setServerClientId(serverClientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return when (val result = executeCredentialRequest(activity, credentialManager, request)) {
            is AuthAttemptResult.Success -> result.user
            else -> null
        }
    }

    private suspend fun executeCredentialRequest(
        activity: Activity,
        credentialManager: CredentialManager,
        request: GetCredentialRequest
    ): AuthAttemptResult {
        return try {
            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential =
                    GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = Firebase.auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                if (user != null) {
                    AuthAttemptResult.Success(user)
                } else {
                    AuthAttemptResult.Failure(activity.getString(R.string.auth_error_generic))
                }
            } else {
                AuthAttemptResult.Failure(activity.getString(R.string.auth_error_generic))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            AuthAttemptResult.Cancelled
        } catch (_: NoCredentialException) {
            AuthAttemptResult.NoCredential
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential retrieval failed", e)
            AuthAttemptResult.Failure(activity.getString(R.string.auth_error_generic))
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google sign-in failed", e)
            AuthAttemptResult.Failure(activity.getString(R.string.auth_error_generic))
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                Firebase.auth.signOut()
            } catch (e: Exception) {
                Log.w(TAG, "Firebase signOut error", e)
            }
            try {
                val credentialManager = CredentialManager.create(context.applicationContext)
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "ClearCredentialState error", e)
            }
            withContext(Dispatchers.Main) { Unit }
        }
    }
}
