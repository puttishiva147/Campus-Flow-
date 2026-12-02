package com.example.receiver

import android.content.Context
import android.util.Log
import androidx.work.*
import com.example.data.CampusFlowRepository
import com.example.data.Holiday
import java.util.concurrent.TimeUnit

class RegionalHolidaySyncWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        Log.d("RegionalHolidaySync", "Executing background regional college holiday sync task...")
        return try {
            val prefs = appContext.getSharedPreferences("campusflow_holiday_prefs", Context.MODE_PRIVATE)
            val selectedRegion = prefs.getString("selected_holiday_region", "India Regional Academic") ?: "India Regional Academic"
            
            val repository = CampusFlowRepository(appContext)
            val regionalHolidays = getRegionalHolidaysFor(selectedRegion)

            val existingList = repository.dao.getHolidaysList()
            val existingKeys = existingList.map { "${it.name.lowercase().trim()}_${it.dateString}" }.toSet()

            val toInsert = regionalHolidays.filter { 
                "${it.name.lowercase().trim()}_${it.dateString}" !in existingKeys
            }

            if (toInsert.isNotEmpty()) {
                repository.dao.insertHolidays(toInsert)
                Log.d("RegionalHolidaySync", "Synced ${toInsert.size} new regional holidays for $selectedRegion")
            }

            prefs.edit()
                .putLong("last_regional_holiday_sync", System.currentTimeMillis())
                .putString("last_synced_region", selectedRegion)
                .apply()

            Result.success()
        } catch (e: Exception) {
            Log.e("RegionalHolidaySync", "Error syncing regional college holidays", e)
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "campusflow_regional_holiday_sync"

        /**
         * No calendar dates are bundled in the APK. College holidays differ by institution
         * and year, so this returns no fabricated/static dates until an official calendar
         * feed is configured. Students can still add their own holidays in the app.
         */
        fun getRegionalHolidaysFor(region: String): List<Holiday> = emptyList()

        fun enqueuePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                .build()

            val syncRequest = PeriodicWorkRequestBuilder<RegionalHolidaySyncWorker>(12, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                syncRequest
            )
            Log.d("RegionalHolidaySync", "WorkManager periodic regional holiday sync enqueued (12h cycle).")
        }

        fun triggerImmediateSync(context: Context, region: String? = null) {
            if (region != null) {
                val prefs = context.getSharedPreferences("campusflow_holiday_prefs", Context.MODE_PRIVATE)
                prefs.edit().putString("selected_holiday_region", region).apply()
            }
            val oneTimeRequest = OneTimeWorkRequestBuilder<RegionalHolidaySyncWorker>().build()
            WorkManager.getInstance(context).enqueue(oneTimeRequest)
            Log.d("RegionalHolidaySync", "WorkManager immediate regional holiday sync enqueued for region: $region")
        }
    }
}
