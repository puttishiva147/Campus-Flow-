package com.example.service

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging

object InstitutionPushRegistration {
    fun registerCurrentDevice() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                FirebaseFirestore.getInstance()
                    .collectionGroup("members")
                    .whereEqualTo("uid", uid)
                    .get()
                    .addOnSuccessListener { snapshot ->
                        val member = snapshot.documents.firstOrNull { it.getString("status") == "active" }
                        val institutionId = member?.reference?.parent?.parent?.id
                        if (institutionId.isNullOrBlank()) return@addOnSuccessListener
                        FirebaseFunctions.getInstance()
                            .getHttpsCallable("registerInstitutionFcmToken")
                            .call(mapOf("institutionId" to institutionId, "token" to token))
                            .addOnSuccessListener {
                                Log.d("CampusFlowFCM", "Institution device notification token registered.")
                            }
                            .addOnFailureListener { error ->
                                Log.w("CampusFlowFCM", "Institution device token registration unavailable: ${error.localizedMessage}")
                            }
                    }
                    .addOnFailureListener { error ->
                        Log.w("CampusFlowFCM", "Could not resolve institutional membership for push registration: ${error.localizedMessage}")
                    }
            }
            .addOnFailureListener { error ->
                Log.w("CampusFlowFCM", "Could not obtain FCM registration token: ${error.localizedMessage}")
            }
    }
}
