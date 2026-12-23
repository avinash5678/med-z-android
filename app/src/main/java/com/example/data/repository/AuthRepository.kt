package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "AuthRepository"

class AuthRepository(context: Context) {
    private val auth: FirebaseAuth = Firebase.auth
    private val credentialManager: CredentialManager = CredentialManager.create(context)

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    fun observeAuthState(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose {
            auth.removeAuthStateListener(listener)
        }
    }

    fun signInWithGoogle(
        activity: Activity,
        scope: CoroutineScope,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onCancelled: () -> Unit
    ) {
        val clientId = try {
            activity.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            onError("Google Sign-In configuration missing: default_web_client_id not found")
            return
        }

        scope.launch {
            try {
                auth.signInWithCredential(googleCredential(activity, clientId)).await()
                onSuccess()
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In was cancelled or dismissed")
                onCancelled()
            } catch (e: NoCredentialException) {
                onError("Add a Google account to this device and try again.")
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed")
                onError(e.localizedMessage ?: "Google sign-in failed. Please try again.")
            }
        }
    }

    private suspend fun googleCredential(activity: Activity, clientId: String): AuthCredential {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId = clientId).build())
            .build()
        val credential = credentialManager.getCredential(activity, request).credential
        check(credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Unexpected credential format received."
        }
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        return GoogleAuthProvider.getCredential(token, null)
    }

    suspend fun passwordAction(action: PasswordAction, email: String, password: String) {
        check(auth.currentUser == null)
        when (action) {
            PasswordAction.Login -> auth.signInWithEmailAndPassword(email, password).await()
            PasswordAction.Create -> auth.createUserWithEmailAndPassword(email, password).await()
            PasswordAction.Reset -> auth.sendPasswordResetEmail(email).await()
        }
    }

    suspend fun refreshVerification(user: FirebaseUser): Boolean {
        user.reload().await()
        if (!user.isEmailVerified || auth.currentUser?.uid != user.uid) return false
        return user.getIdToken(true).await().claims["email_verified"] == true &&
            auth.currentUser?.uid == user.uid
    }

    suspend fun signInWithEmail(credential: AuthCredential) {
        check(auth.currentUser == null)
        auth.signInWithCredential(credential).await()
    }

    suspend fun reauthenticate(activity: Activity, uid: String, emailCredential: AuthCredential?): FirebaseUser {
        val user = checkNotNull(auth.currentUser?.takeIf { it.uid == uid }) { "Sign in again to delete your account." }
        val credential = emailCredential ?: googleCredential(activity, activity.getString(R.string.default_web_client_id))
        user.reauthenticate(credential).await()
        check(auth.currentUser?.uid == uid) { "Account changed. Please try again." }
        return user
    }

    fun signOut(scope: CoroutineScope, onComplete: () -> Unit = {}) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state")
                } finally {
                    auth.signOut()
                    onComplete()
                }
            }
        }
    }
}

enum class PasswordAction { Login, Create, Reset }
