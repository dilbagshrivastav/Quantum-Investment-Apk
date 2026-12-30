package com.example.data.auth

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.CustomCredential
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.UUID

sealed class AuthResult {
    data class Success(val user: FirebaseUser?, val email: String, val displayName: String?) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

class FirebaseAuthManager {

    private val TAG = "FirebaseAuthManager"

    fun getAuthSafe(): FirebaseAuth? {
        return try {
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            Log.w(TAG, "Firebase Auth initialization warning: ${e.message}")
            null
        }
    }

    val currentUser: FirebaseUser?
        get() = getAuthSafe()?.currentUser

    suspend fun signInWithEmail(email: String, pass: String): AuthResult {
        val auth = getAuthSafe() ?: return AuthResult.Error("Firebase Auth is not initialized. Please ensure google-services.json is configured.")
        return try {
            val res = auth.signInWithEmailAndPassword(email, pass).await()
            val user = res.user
            AuthResult.Success(user, user?.email ?: email, user?.displayName)
        } catch (e: Exception) {
            Log.e(TAG, "Email Sign In Error", e)
            AuthResult.Error(e.localizedMessage ?: "Firebase Sign In Failed")
        }
    }

    suspend fun signUpWithEmail(email: String, pass: String): AuthResult {
        val auth = getAuthSafe() ?: return AuthResult.Error("Firebase Auth is not initialized. Please ensure google-services.json is configured.")
        return try {
            val res = auth.createUserWithEmailAndPassword(email, pass).await()
            val user = res.user
            AuthResult.Success(user, user?.email ?: email, user?.displayName)
        } catch (e: Exception) {
            Log.e(TAG, "Email Sign Up Error", e)
            AuthResult.Error(e.localizedMessage ?: "Firebase Sign Up Failed")
        }
    }

    suspend fun signInWithCredentialManager(context: Context, webClientId: String? = null): AuthResult {
        return try {
            val credentialManager = CredentialManager.create(context)

            val rawNonce = UUID.randomUUID().toString()
            val bytes = rawNonce.toByteArray()
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(bytes)
            val hashedNonce = digest.fold("") { str, it -> str + "%02x".format(it) }

            val clientId = webClientId?.trim().orEmpty()
            if (clientId.isBlank()) {
                return AuthResult.Error("Google Sign-In is not configured. Use the verified Google Sheets member login.")
            }

            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setNonce(hashedNonce)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = context
            )

            val credential = result.credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val idToken = googleIdTokenCredential.idToken

                val auth = getAuthSafe()
                if (auth != null) {
                    val authCredential = GoogleAuthProvider.getCredential(idToken, null)
                    val authResult = auth.signInWithCredential(authCredential).await()
                    val fbUser = authResult.user
                    AuthResult.Success(fbUser, fbUser?.email ?: googleIdTokenCredential.id, googleIdTokenCredential.displayName)
                } else {
                    AuthResult.Error("Firebase Auth is not initialized. Please configure the Firebase app before using Google Sign-In.")
                }
            } else {
                AuthResult.Error("Unsupported credential type")
            }
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager Exception", e)
            AuthResult.Error("Google Sign-In cancelled or unavailable: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Google Auth Error", e)
            AuthResult.Error(e.localizedMessage ?: "Google Sign-In failed")
        }
    }

    fun signOut() {
        try {
            getAuthSafe()?.signOut()
        } catch (e: Exception) {
            Log.w(TAG, "Sign out error", e)
        }
    }

}
