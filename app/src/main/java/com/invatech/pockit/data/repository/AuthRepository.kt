
package com.invatech.pockit.data.repository

/*
 * Firebase session operations and user-profile persistence after Google sign-in.
 * The Google token is exchanged for a Firebase credential; the client does not collect a Google password.
 */

import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    val currentUser
        get() = firebaseAuth.currentUser

    fun isUserLoggedIn(): Boolean {
        return firebaseAuth.currentUser != null
    }

    suspend fun signInWithGoogleCredential(
        credential: AuthCredential
    ): Result<Unit> {
        return try {
            val authResult = firebaseAuth
                .signInWithCredential(credential)
                .await()

            val user = authResult.user
                ?: throw IllegalStateException(
                    "Firebase did not return a user."
                )

            val userDocument = firestore
                .collection("users")
                .document(user.uid)

            // Create the profile only if it doesn't exist.
            firestore.runTransaction { transaction ->
                val snapshot = transaction[userDocument]

                if (!snapshot.exists()) {
                    val profile = hashMapOf<String, Any>(
                        "uid" to user.uid,
                        "name" to (user.displayName ?: ""),
                        "email" to (user.email ?: ""),
                        "photoUrl" to (user.photoUrl?.toString() ?: ""),
                        "createdAt" to FieldValue.serverTimestamp()
                    )

                    transaction.set(userDocument, profile)
                }
            }.await()

            // Display-only fields live separately so friends never need read access to the
            // private user document (which also stores email and delivery tokens).
            // Best effort: display data must never block sign-in (e.g. rules not yet deployed,
            // offline); it is rewritten on every sign-in.
            try {
                firestore.collection("publicProfiles").document(user.uid).set(
                    mapOf("uid" to user.uid, "name" to (user.displayName ?: ""), "photoUrl" to (user.photoUrl?.toString() ?: "")),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            } catch (exception: Exception) {
                if (exception is kotlinx.coroutines.CancellationException) throw exception
                android.util.Log.w("AuthRepository", "Public profile not saved", exception)
            }


            Result.success(Unit)

        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }

    fun createGoogleCredential(
        idToken: String
    ): AuthCredential {
        return com.google.firebase.auth.GoogleAuthProvider
            .getCredential(idToken, null)
    }

    fun signOut() {
        firebaseAuth.signOut()
    }
}
