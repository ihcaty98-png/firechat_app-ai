package com.example.core

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Base64
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.model.SharedAdminConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val AUTH_TAG = "Auth"
private const val PREFS_AUTH_SESSION = "firechat_auth_session"
private const val KEY_UID = "signed_in_uid"
private const val KEY_EMAIL = "signed_in_email"
private const val KEY_MANUAL_SIGNED_OUT = "manual_signed_out"

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun setManualSignedOut(context: Context?, value: Boolean) {
    context?.applicationContext
        ?.getSharedPreferences(PREFS_AUTH_SESSION, Context.MODE_PRIVATE)
        ?.edit()
        ?.putBoolean(KEY_MANUAL_SIGNED_OUT, value)
        ?.apply()
}

fun isManualSignedOut(context: Context?): Boolean =
    context?.applicationContext
        ?.getSharedPreferences(PREFS_AUTH_SESSION, Context.MODE_PRIVATE)
        ?.getBoolean(KEY_MANUAL_SIGNED_OUT, false) == true

fun saveSignedInSessionEmail(context: Context?, uid: String?, email: String?) {
    val cleanUid = uid?.trim().orEmpty()
    val cleanEmail = email?.trim()?.lowercase().orEmpty()
    if (context == null || cleanUid.isEmpty() || cleanEmail.isEmpty() || "@" !in cleanEmail) return
    context.applicationContext
        .getSharedPreferences(PREFS_AUTH_SESSION, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_UID, cleanUid)
        .putString(KEY_EMAIL, cleanEmail)
        .putBoolean(KEY_MANUAL_SIGNED_OUT, false)
        .apply()
}

fun getSavedSignedInSessionEmail(context: Context?, uid: String?): String? {
    if (context == null) return null
    val prefs = context.applicationContext.getSharedPreferences(PREFS_AUTH_SESSION, Context.MODE_PRIVATE)
    val savedUid = prefs.getString(KEY_UID, null)?.trim().orEmpty()
    val savedEmail = prefs.getString(KEY_EMAIL, null)?.trim()?.lowercase().orEmpty()
    if (savedEmail.isEmpty()) return null
    val targetUid = uid?.trim().orEmpty()
    return if (targetUid.isEmpty() || savedUid == targetUid) savedEmail else null
}

fun clearSavedSignedInSessionEmail(context: Context?) {
    context?.applicationContext
        ?.getSharedPreferences(PREFS_AUTH_SESSION, Context.MODE_PRIVATE)
        ?.edit()
        ?.remove(KEY_UID)
        ?.remove(KEY_EMAIL)
        ?.apply()
}

fun extractEmailFromGoogleIdToken(idToken: String?): String? {
    val parts = idToken?.split(".") ?: return null
    if (parts.size < 2) return null
    return runCatching {
        val decoded = String(Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))
        JSONObject(decoded).optString("email").trim().takeIf { "@" in it }
    }.getOrNull()
}

fun resolveAllUserEmails(
    context: Context?,
    user: FirebaseUser?,
    explicitEmail: String = ""
): List<String> {
    if (user == null) return emptyList()
    return buildList {
        user.email?.let { add(it) }
        user.providerData.mapNotNull { it.email }.forEach { add(it) }
        if (explicitEmail.isNotBlank()) add(explicitEmail)
        getSavedSignedInSessionEmail(context, user.uid)?.let { add(it) }
    }.map { it.trim().lowercase() }
        .filter { it.isNotBlank() && "@" in it }
        .distinct()
}

fun resolvePrimaryUserEmail(
    context: Context?,
    user: FirebaseUser?,
    explicitEmail: String = ""
): String = resolveAllUserEmails(context, user, explicitEmail).firstOrNull().orEmpty()

fun isStrictAdminUser(
    context: Context?,
    user: FirebaseUser?,
    explicitEmail: String = ""
): Boolean {
    if (user == null || user.uid == "local_guest") return false
    return resolveAllUserEmails(context, user, explicitEmail).any { SharedAdminConfig.isAdminEmail(it) }
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val existing = Firebase.auth.currentUser
    if (existing != null) {
        val existingEmail = resolvePrimaryUserEmail(context, existing)
        if (existingEmail.isNotBlank()) {
            saveSignedInSessionEmail(context, existing.uid, existingEmail)
        }
        onAuthSuccess()
        return
    }
    if (isManualSignedOut(context)) {
        onUnauthenticated()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val token = googleCred.idToken
                val credEmail = googleCred.id.takeIf { "@" in it }
                    ?: extractEmailFromGoogleIdToken(token)
                val result = Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                val signedUser = result.user ?: Firebase.auth.currentUser
                val tokenClaimEmail = runCatching {
                    signedUser?.getIdToken(false)?.await()?.claims?.get("email") as? String
                }.getOrNull()
                val verifiedEmail = credEmail
                    ?: tokenClaimEmail
                    ?: resolvePrimaryUserEmail(context, signedUser)
                saveSignedInSessionEmail(context, signedUser?.uid, verifiedEmail)
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    val activityContext = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    scope.launch {
        try {
            runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
            val cred = try {
                credentialManager.getCredential(activityContext, request).credential
            } catch (primaryErr: Exception) {
                if (primaryErr is GetCredentialCancellationException || primaryErr is CancellationException) {
                    throw primaryErr
                }
                Log.w(AUTH_TAG, "Primary SignInWithGoogle failed, trying GetGoogleIdOption fallback", primaryErr)
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activityContext, fallbackRequest).credential
            }
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val token = googleCred.idToken
                val credEmail = googleCred.id.takeIf { "@" in it }
                    ?: extractEmailFromGoogleIdToken(token)
                val result = Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                val signedUser = result.user ?: Firebase.auth.currentUser
                val tokenClaimEmail = runCatching {
                    signedUser?.getIdToken(false)?.await()?.claims?.get("email") as? String
                }.getOrNull()
                val verifiedEmail = credEmail
                    ?: tokenClaimEmail
                    ?: resolvePrimaryUserEmail(context, signedUser)
                saveSignedInSessionEmail(context, signedUser?.uid, verifiedEmail)
                setManualSignedOut(context, false)
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned from Google Sign-In.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
    context: Context? = null,
    onResetAppState: () -> Unit = {}
) {
    setManualSignedOut(context, true)
    clearSavedSignedInSessionEmail(context)
    com.example.data.repository.ApiKeyPoolScheduler.clearAllCooldowns()
    onResetAppState()
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${SecretRedactor.sanitize(e.message)}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
