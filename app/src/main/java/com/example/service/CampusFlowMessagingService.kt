package com.example.service

import android.util.Log
import com.example.receiver.ReminderNotificationService
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class CampusFlowMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        try {
            super.onNewToken(token)
            Log.d("CampusFlowFCM", "FCM registration token refreshed.")
            val prefs = getSharedPreferences("campusflow_fcm", MODE_PRIVATE)
            prefs.edit().putString("fcm_token", token).apply()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    if (FirebaseAuth.getInstance().currentUser == null) return@launch
                    val result = FirebaseFunctions.getInstance().getHttpsCallable("getMyInstitutionMembership").call().await()
                    val payload = result.data as? Map<*, *>
                    val membership = payload?.get("membership") as? Map<*, *> ?: return@launch
                    val institutionId = membership["institutionId"]?.toString().orEmpty()
                    if (institutionId.isNotBlank()) {
                        FirebaseFunctions.getInstance().getHttpsCallable("registerInstitutionFcmToken")
                            .call(mapOf("institutionId" to institutionId, "token" to token)).await()
                    }
                } catch (e: Exception) {
                    Log.w("CampusFlowFCM", "Could not register refreshed institution notification token.", e)
                }
            }
        } catch (e: Exception) {
            Log.w("CampusFlowFCM", "FCM Token update exception handled: ${e.localizedMessage}")
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        try {
            super.onMessageReceived(remoteMessage)
            Log.d("CampusFlowFCM", "FCM message received.")

            // Check if message contains a notification payload or data payload
            val title = remoteMessage.notification?.title
                ?: remoteMessage.data["title"]
                ?: "CampusFlow Smart Reminder"

            val body = remoteMessage.notification?.body
                ?: remoteMessage.data["body"]
                ?: "You have an upcoming class or assignment deadline!"

            val type = remoteMessage.data["type"] ?: "fcm_reminder"
            val subject = remoteMessage.data["subject"] ?: "Class & Assignment Alert"

            Log.d("CampusFlowFCM", "Triggering smart reminder notification.")

            // Trigger local notification banner & sound
            ReminderNotificationService.showNotification(
                context = applicationContext,
                id = System.currentTimeMillis().toInt(),
                title = title,
                message = body,
                type = type,
                subject = subject
            )
        } catch (e: Exception) {
            Log.w("CampusFlowFCM", "Error handling received FCM message: ${e.localizedMessage}")
        }
    }
}
