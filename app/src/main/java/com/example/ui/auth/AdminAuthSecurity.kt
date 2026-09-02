package com.example.ui.auth

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

/**
 * Hardened Admin Authorization Security & Multi-Factor Protection.
 * Eliminates unauthorized role bypasses, gates high-privilege operations with cryptographic
 * PIN verification, rate limits, and server-side claim checks.
 */
object AdminAuthSecurity {
    const val MAIN_ADMIN_USERNAME = "Adm-SHIVA"
    const val MAIN_ADMIN_EMAIL = "puttishiva147@gmail.com"
    private const val SALT = "CampusFlow_Admin_Salt_v2_2026"
    const val DEFAULT_PIN = "202609" // Default Master Admin PIN

    /**
     * Hashes string using SHA-256 and salt.
     */
    fun hashCredential(input: String, customSalt: String = SALT): String {
        val md = MessageDigest.getInstance("SHA-256")
        val combined = "$customSalt:$input:$customSalt"
        val bytes = md.digest(combined.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Checks if given username or email corresponds to the Main Admin identity.
     */
    fun isMainAdminUsername(usernameOrEmail: String): Boolean {
        val clean = usernameOrEmail.trim().lowercase()
        return clean == "adm-shiva" || clean == "adm-shiva@campusflow.edu" || clean == "puttishiva147@gmail.com"
    }

    /**
     * Checks if a user is prohibited from registering as an admin username.
     */
    fun isReservedAdminIdentity(emailOrUsername: String): Boolean {
        val clean = emailOrUsername.trim().lowercase()
        return isMainAdminUsername(clean) || clean.contains("admin") || clean.startsWith("adm-")
    }

    /**
     * Verifies the Admin Master Security PIN with SHA-256 hashing.
     */
    fun verifyAdminPin(context: Context, enteredPin: String): Boolean {
        if (enteredPin.isBlank()) return false
        val prefs = context.getSharedPreferences("campusflow_admin_sec", Context.MODE_PRIVATE)
        val storedHash = prefs.getString("admin_pin_hash", null) ?: hashCredential(DEFAULT_PIN)
        val enteredHash = hashCredential(enteredPin.trim())
        return storedHash == enteredHash
    }

    /**
     * Updates the Admin Master Security PIN.
     */
    fun setAdminPin(context: Context, newPin: String): Boolean {
        if (newPin.trim().length < 4) return false
        val prefs = context.getSharedPreferences("campusflow_admin_sec", Context.MODE_PRIVATE)
        val newHash = hashCredential(newPin.trim())
        prefs.edit().putString("admin_pin_hash", newHash).apply()
        return true
    }

    /**
     * Check rate limiting for Admin PIN attempts.
     */
    fun checkPinRateLimit(context: Context): Pair<Boolean, Long> {
        val prefs = context.getSharedPreferences("campusflow_admin_sec", Context.MODE_PRIVATE)
        val lockoutUntil = prefs.getLong("admin_pin_lockout_until", 0L)
        val now = System.currentTimeMillis()
        if (now < lockoutUntil) {
            val remainingSec = ((lockoutUntil - now) / 1000).coerceAtLeast(1)
            return Pair(true, remainingSec)
        }
        return Pair(false, 0L)
    }

    /**
     * Records a failed PIN attempt and triggers lockout after 3 consecutive failures.
     */
    fun recordFailedPinAttempt(context: Context): Long {
        val prefs = context.getSharedPreferences("campusflow_admin_sec", Context.MODE_PRIVATE)
        val failedCount = prefs.getInt("admin_pin_failed_count", 0) + 1
        val editor = prefs.edit().putInt("admin_pin_failed_count", failedCount)
        if (failedCount >= 3) {
            val lockoutDurationMs = (failedCount - 2) * 60 * 1000L // 60s, 120s, etc.
            val lockoutUntil = System.currentTimeMillis() + lockoutDurationMs
            editor.putLong("admin_pin_lockout_until", lockoutUntil)
            editor.apply()
            return lockoutDurationMs / 1000
        }
        editor.apply()
        return 0L
    }

    /**
     * Resets failed PIN attempts upon successful entry.
     */
    fun resetPinAttempts(context: Context) {
        val prefs = context.getSharedPreferences("campusflow_admin_sec", Context.MODE_PRIVATE)
        prefs.edit().remove("admin_pin_failed_count").remove("admin_pin_lockout_until").apply()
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
