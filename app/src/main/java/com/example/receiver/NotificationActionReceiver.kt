package com.example.receiver

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import com.example.data.CampusFlowDatabaseHelper
import com.example.data.SubjectAttendance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val id = intent.getIntExtra("id", 0)
        
        Log.d("NotificationActionReceiver", "Processing notification action: $action for id: $id")

        // Dismiss the primary active notification
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(id)

        when (action) {
            "ACTION_MARK_ATTENDED" -> {
                val subject = intent.getStringExtra("subject") ?: ""
                if (subject.isNotEmpty()) {
                    val dbHelper = CampusFlowDatabaseHelper(context.applicationContext)
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val attendanceList = dbHelper.getAllAttendanceList()
                            val record = attendanceList.find { it.subject.equals(subject, ignoreCase = true) }
                            
                            if (record != null) {
                                val updated = record.copy(
                                    totalLectures = record.totalLectures + 1,
                                    attended = record.attended + 1
                                )
                                dbHelper.insertAttendance(updated)
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, "Marked as attended for $subject! ", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                // Create new subject attendance
                                val newRecord = SubjectAttendance(
                                    subject = subject,
                                    totalLectures = 1,
                                    attended = 1,
                                    missed = 0
                                )
                                dbHelper.insertAttendance(newRecord)
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, "Logged attendance for $subject! ", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("NotificationActionReceiver", "Failed to log attendance", e)
                        }
                    }
                }
            }
            "ACTION_SNOOZE" -> {
                val title = intent.getStringExtra("title") ?: "Reminder"
                val message = intent.getStringExtra("message") ?: ""
                val type = intent.getStringExtra("type") ?: "general"
                val reminderMode = intent.getStringExtra("reminderMode") ?: "Notification"

                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val snoozeTime = System.currentTimeMillis() + 5 * 60 * 1000 // Snooze for 5 minutes

                val alarmIntent = Intent(context, ReminderReceiver::class.java).apply {
                    putExtra("title", "[Snoozed] $title")
                    putExtra("message", message)
                    putExtra("type", type)
                    putExtra("id", id)
                    putExtra("reminderMode", reminderMode)
                }

                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    id,
                    alarmIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                try {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, snoozeTime, pendingIntent)
                    Toast.makeText(context, "Snoozed for 5 minutes", Toast.LENGTH_SHORT).show()
                } catch (e: SecurityException) {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, snoozeTime, pendingIntent)
                    Toast.makeText(context, "Snoozed for 5 minutes", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
