package com.example.service

import android.util.Log
import com.example.receiver.ReminderNotificationService
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class CampusFlowMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        try {
            super.onNewToken(token)
            Log.d("CampusFlowFCM", "Refreshed FCM Registration Token: $token")
            // Store FCM token locally or sync to Firebase Firestore for user notifications
            val prefs = getSharedPreferences("campusflow_fcm", MODE_PRIVATE)
            prefs.edit().putString("fcm_token", token).apply()
        } catch (e: Exception) {
            Log.w("CampusFlowFCM", "FCM Token update exception handled: ${e.localizedMessage}")
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        try {
            super.onMessageReceived(remoteMessage)
            Log.d("CampusFlowFCM", "FCM Message Received from: ${remoteMessage.from}")

            // Check if message contains a notification payload or data payload
            val title = remoteMessage.notification?.title
                ?: remoteMessage.data["title"]
                ?: "CampusFlow Smart Reminder"

            val body = remoteMessage.notification?.body
                ?: remoteMessage.data["body"]
                ?: "You have an upcoming class or assignment deadline!"

            val type = remoteMessage.data["type"] ?: "fcm_reminder"
            val subject = remoteMessage.data["subject"] ?: "Class & Assignment Alert"

            Log.d("CampusFlowFCM", "Triggering smart reminder notification: $title - $body")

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
