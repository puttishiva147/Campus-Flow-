package com.example.receiver

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.CampusFlowRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == "android.intent.action.QUICKBOOT_POWERON") {
            Log.d("BootReceiver", "Device rebooted. Rescheduling all CampusFlow reminders...")
            
            val app = context.applicationContext as? Application ?: return
            
            // Re-schedule in background coroutine scope
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val repository = CampusFlowRepository(app)
                    val timetable = repository.dao.getTimetableList()
                    val exams = repository.dao.getExamsList()
                    val assignments = repository.dao.getAssignmentsList()
                    
                    ReminderScheduler.scheduleAllReminders(
                        context = context,
                        timetable = timetable,
                        exams = exams,
                        assignments = assignments
                    )
                    
                    // Re-enqueue WorkManager periodic sync & immediate deadline checks
                    TimetableReminderWorker.enqueuePeriodicCheck(context)
                    AssignmentDeadlineReminderWorker.enqueuePeriodicCheck(context)
                    AssignmentDeadlineReminderWorker.enqueueImmediateCheck(context)
                    ReminderSyncWorker.enqueuePeriodicSync(context)

                    Log.d("BootReceiver", "Successfully rescheduled ${timetable.size} classes, ${exams.size} exams, and ${assignments.size} assignments after reboot.")
                } catch (e: Exception) {
                    Log.e("BootReceiver", "Error rescheduling reminders after reboot", e)
                }
            }
        }
    }
}
