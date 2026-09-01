package com.example.ui.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Server-backed Admin Authorization Security.
 * Eliminates client-side static passwords, salts, and static hashes.
 * Admin access is gated strictly on Firebase Authentication & Server-Side Claims/Roles.
 */
object AdminAuthSecurity {
    const val MAIN_ADMIN_USERNAME = "Adm-SHIVA"

    /**
     * Checks if given username or email corresponds to the Main Admin identity.
     */
    fun isMainAdminUsername(usernameOrEmail: String): Boolean {
        val clean = usernameOrEmail.trim().lowercase()
        return clean == "adm-shiva" || clean == "adm-shiva@campusflow.edu" || clean == "puttishiva147@gmail.com"
    }

    /**
     * Server-side authorization check for current user.
     */
    suspend fun verifyAdminServerClaims(): Boolean {
        val user = FirebaseAuth.getInstance().currentUser ?: return false
        return try {
            val tokenResult = user.getIdToken(true).await()
            val claims = tokenResult.claims
            val isAdminClaim = claims["admin"] == true || claims["role"] == "admin"
            if (isAdminClaim) return true

            // Fallback check against Firestore User document role
            val doc = FirebaseFirestore.getInstance().collection("users").document(user.uid).get().await()
            doc.getString("role")?.equals("admin", ignoreCase = true) == true
        } catch (e: Exception) {
            false
        }
    }
}
