package com.example.data.auth

import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface AdminCloudAuthState {
    data object Unverified : AdminCloudAuthState
    data class VerifiedAdmin(val uid: String, val email: String) : AdminCloudAuthState
    data class UnauthorizedAccount(val email: String) : AdminCloudAuthState
}

sealed interface AccountDeletionResult {
    data object Success : AccountDeletionResult
    data object RequiresRecentLogin : AccountDeletionResult
    data class Failure(val message: String) : AccountDeletionResult
}

class FirebaseAuthManager {
    private val tag = "FirebaseAuthManager"

    companion object {
        const val AUTHORIZED_ADMIN_EMAIL = "shravanchute68@gmail.com"
    }

    private fun safeLogW(message: String, error: Throwable? = null) {
        try {
            if (error != null) Log.w(tag, message, error) else Log.w(tag, message)
        } catch (_: Throwable) {
            // Ignored on pure JVM unit tests where android.util.Log is unmocked
        }
    }

    private fun safeLogE(message: String, error: Throwable? = null) {
        try {
            if (error != null) Log.e(tag, message, error) else Log.e(tag, message)
        } catch (_: Throwable) {
            // Ignored on pure JVM unit tests where android.util.Log is unmocked
        }
    }

    private fun getAuth(): FirebaseAuth? {
        return try {
            FirebaseApp.getInstance()
            FirebaseAuth.getInstance()
        } catch (e: Throwable) {
            safeLogW("FirebaseApp initialization notice: ${e.message}")
            null
        }
    }

    val currentUserId: String?
        get() = getAuth()?.currentUser?.uid

    val currentUserEmail: String?
        get() = getAuth()?.currentUser?.email

    val isUserLoggedIn: Boolean
        get() = getAuth()?.currentUser != null

    fun evaluateAdminAuthState(
        email: String?,
        isEmailVerified: Boolean,
        uid: String?
    ): AdminCloudAuthState {
        if (uid.isNullOrBlank() || email.isNullOrBlank()) {
            return AdminCloudAuthState.Unverified
        }
        val normalizedEmail = email.trim().lowercase(Locale.ROOT)
        return if (normalizedEmail == AUTHORIZED_ADMIN_EMAIL && isEmailVerified) {
            AdminCloudAuthState.VerifiedAdmin(uid = uid, email = normalizedEmail)
        } else {
            AdminCloudAuthState.UnauthorizedAccount(email = email.trim())
        }
    }

    fun getCurrentAdminCloudAuthState(): AdminCloudAuthState {
        val user = getAuth()?.currentUser
        return evaluateAdminAuthState(
            email = user?.email,
            isEmailVerified = user?.isEmailVerified == true,
            uid = user?.uid
        )
    }

    fun observeAdminAuthState(): Flow<AdminCloudAuthState> = callbackFlow {
        val auth = getAuth()
        if (auth == null) {
            trySend(AdminCloudAuthState.Unverified)
            close()
            return@callbackFlow
        }
        trySend(getCurrentAdminCloudAuthState())
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            trySend(
                evaluateAdminAuthState(
                    email = user?.email,
                    isEmailVerified = user?.isEmailVerified == true,
                    uid = user?.uid
                )
            )
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signInAdminWithGoogleIdToken(idToken: String): Result<AdminCloudAuthState> =
        withContext(Dispatchers.IO) {
            if (idToken.isBlank()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Google ID token cannot be blank.")
                )
            }
            val auth = getAuth()
                ?: return@withContext Result.failure(
                    IllegalStateException("Firebase Auth is not initialized.")
                )
            try {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                val authResult = suspendCancellableCoroutine { continuation ->
                    auth.signInWithCredential(credential)
                        .addOnSuccessListener { result ->
                            if (continuation.isActive) continuation.resume(result)
                        }
                        .addOnFailureListener { error ->
                            if (continuation.isActive) continuation.resumeWithException(error)
                        }
                        .addOnCanceledListener {
                            if (continuation.isActive) continuation.cancel()
                        }
                }
                val user = authResult.user ?: auth.currentUser
                Result.success(
                    evaluateAdminAuthState(
                        email = user?.email,
                        isEmailVerified = user?.isEmailVerified == true,
                        uid = user?.uid
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                safeLogE("Google ID token Firebase sign-in failed", e)
                Result.failure(e)
            }
        }

    suspend fun deleteCurrentFirebaseAccount(): AccountDeletionResult =
        withContext(Dispatchers.IO) {
            val user = getAuth()?.currentUser ?: return@withContext AccountDeletionResult.Success
            try {
                suspendCancellableCoroutine<Unit> { continuation ->
                    user.delete()
                        .addOnSuccessListener {
                            if (continuation.isActive) continuation.resume(Unit)
                        }
                        .addOnFailureListener { error ->
                            if (continuation.isActive) continuation.resumeWithException(error)
                        }
                        .addOnCanceledListener {
                            if (continuation.isActive) continuation.cancel()
                        }
                }
                AccountDeletionResult.Success
            } catch (e: CancellationException) {
                throw e
            } catch (_: FirebaseAuthRecentLoginRequiredException) {
                AccountDeletionResult.RequiresRecentLogin
            } catch (e: Exception) {
                safeLogE("Firebase account deletion failed", e)
                AccountDeletionResult.Failure(e.localizedMessage ?: "Account deletion failed.")
            }
        }

    fun signOut() {
        getAuth()?.signOut()
    }
}
