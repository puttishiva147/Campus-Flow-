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

        fun getRegionalHolidaysFor(region: String): List<Holiday> {
            return when (region) {
                "US Academic" -> listOf(
                    Holiday(name = "New Year's Day (Academic Recess)", dateString = "2026-01-01", isCustom = false),
                    Holiday(name = "Martin Luther King Jr. Day", dateString = "2026-01-19", isCustom = false),
                    Holiday(name = "Presidents' Day (College Holiday)", dateString = "2026-02-16", isCustom = false),
                    Holiday(name = "Spring Recess / Break", dateString = "2026-03-16", isCustom = false),
                    Holiday(name = "Good Friday Holiday", dateString = "2026-04-03", isCustom = false),
                    Holiday(name = "Memorial Day", dateString = "2026-05-25", isCustom = false),
                    Holiday(name = "Juneteenth National Holiday", dateString = "2026-06-19", isCustom = false),
                    Holiday(name = "Independence Day Recess", dateString = "2026-07-04", isCustom = false),
                    Holiday(name = "Labor Day Break", dateString = "2026-09-07", isCustom = false),
                    Holiday(name = "Indigenous Peoples' Day", dateString = "2026-10-12", isCustom = false),
                    Holiday(name = "Veterans Day Holiday", dateString = "2026-11-11", isCustom = false),
                    Holiday(name = "Thanksgiving University Recess", dateString = "2026-11-26", isCustom = false),
                    Holiday(name = "Winter Vacation Break", dateString = "2026-12-24", isCustom = false)
                )
                "UK & European Academic" -> listOf(
                    Holiday(name = "New Year's Day Recess", dateString = "2026-01-01", isCustom = false),
                    Holiday(name = "Epiphany Academic Holiday", dateString = "2026-01-06", isCustom = false),
                    Holiday(name = "Good Friday University Break", dateString = "2026-04-03", isCustom = false),
                    Holiday(name = "Easter Monday Recess", dateString = "2026-04-06", isCustom = false),
                    Holiday(name = "Early May Bank Holiday", dateString = "2026-05-04", isCustom = false),
                    Holiday(name = "Spring Bank Holiday Break", dateString = "2026-05-25", isCustom = false),
                    Holiday(name = "Summer Academic Vacation", dateString = "2026-07-20", isCustom = false),
                    Holiday(name = "Autumn Mid-Term Break", dateString = "2026-10-26", isCustom = false),
                    Holiday(name = "St Andrew's Day Holiday", dateString = "2026-11-30", isCustom = false),
                    Holiday(name = "Christmas & Boxing Day Recess", dateString = "2026-12-25", isCustom = false)
                )
                else -> listOf( // "India Regional Academic"
                    Holiday(name = "New Year's Day", dateString = "2026-01-01", isCustom = false),
                    Holiday(name = "Republic Day (College Assembly)", dateString = "2026-01-26", isCustom = false),
                    Holiday(name = "Maha Shivratri", dateString = "2026-02-15", isCustom = false),
                    Holiday(name = "Holi Spring Festival Break", dateString = "2026-03-25", isCustom = false),
                    Holiday(name = "Good Friday", dateString = "2026-04-10", isCustom = false),
                    Holiday(name = "Ambedkar Jayanti", dateString = "2026-04-14", isCustom = false),
                    Holiday(name = "Eid-ul-Fitr Festival", dateString = "2026-05-18", isCustom = false),
                    Holiday(name = "Summer University Vacation", dateString = "2026-06-01", isCustom = false),
                    Holiday(name = "Independence Day (National Holiday)", dateString = "2026-08-15", isCustom = false),
                    Holiday(name = "Ganesh Chaturthi Holiday", dateString = "2026-09-14", isCustom = false),
                    Holiday(name = "Gandhi Jayanti", dateString = "2026-10-02", isCustom = false),
                    Holiday(name = "Dussehra Cultural Break", dateString = "2026-10-19", isCustom = false),
                    Holiday(name = "Diwali Festive Break", dateString = "2026-11-08", isCustom = false),
                    Holiday(name = "Guru Nanak Jayanti", dateString = "2026-11-24", isCustom = false),
                    Holiday(name = "Christmas & Winter Break", dateString = "2026-12-25", isCustom = false)
                )
            }
        }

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
