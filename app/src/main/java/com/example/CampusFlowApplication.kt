package com.example

import android.app.Application
import android.content.Context
import android.os.Build
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings

class CampusFlowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            val firebaseApp = FirebaseApp.getApps(this)
                .firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                ?: FirebaseApp.initializeApp(this)
                ?: throw IllegalStateException(
                    "Firebase configuration is missing. Verify app/google-services.json and the Android package registration."
                )
            Log.i(
                "CampusFlowApplication",
                "Firebase initialized: projectId=${firebaseApp.options.projectId}, appId=${firebaseApp.options.applicationId}"
            )

            // Safely handle Firebase Messaging token / auto-init in emulator environments
            try {
                com.google.firebase.messaging.FirebaseMessaging.getInstance().isAutoInitEnabled = false
            } catch (e: Exception) {
                Log.w("CampusFlowApplication", "Firebase Messaging initialization skipped: ${e.localizedMessage}")
            }

            // Configure Firestore settings for persistent local disk caching
            try {
                val db = FirebaseFirestore.getInstance()
                val settings = FirebaseFirestoreSettings.Builder()
                    .setPersistenceEnabled(true)
                    .build()
                db.firestoreSettings = settings
                Log.d("CampusFlowApplication", "Firestore offline persistence enabled.")
            } catch (e: Exception) {
                Log.e("CampusFlowApplication", "Firestore settings configuration error", e)
            }

            // Enqueue WorkManager periodic background worker for timetable, assignment deadlines, holiday sync & home screen widget
            try {
                com.example.receiver.TimetableReminderWorker.enqueuePeriodicCheck(this)
                com.example.receiver.AssignmentDeadlineReminderWorker.enqueuePeriodicCheck(this)
                com.example.receiver.ReminderSyncWorker.enqueuePeriodicSync(this)
                com.example.receiver.RegionalHolidaySyncWorker.enqueuePeriodicSync(this)
                com.example.widget.CampusFlowWidgetProvider.schedulePeriodicUpdates(this)
                com.example.widget.CampusFlowWidgetProvider.updateAllWidgets(this)
            } catch (e: Exception) {
                Log.e("CampusFlowApplication", "Failed to enqueue WorkManager periodic reminder/assignment/holiday/widget sync", e)
            }
        } catch (e: Exception) {
            Log.e("CampusFlowApplication", "Failed to manually initialize FirebaseApp", e)
        }
    }
}

