package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R

class CampusFlowWidgetUpdateWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, CampusFlowWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)

            if (appWidgetIds == null || appWidgetIds.isEmpty()) {
                return Result.success()
            }

            val data = WidgetDataLoader.loadRealData(context)

            for (widgetId in appWidgetIds) {
                val options = appWidgetManager.getAppWidgetOptions(widgetId)
                val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 200)
                val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 150)

                val views = buildRemoteViews(context, widgetId, data, minWidth, minHeight)
                appWidgetManager.updateAppWidget(widgetId, views)
            }

            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.retry()
        }
    }

    private fun buildRemoteViews(
        context: Context,
        widgetId: Int,
        data: CampusFlowWidgetData,
        widthDp: Int,
        heightDp: Int
    ): RemoteViews {
        // Choose layout size based on dimensions
        val layoutRes = when {
            widthDp >= 250 && heightDp >= 220 -> R.layout.widget_large
            widthDp >= 220 -> R.layout.widget_medium
            else -> R.layout.widget_small
        }

        val views = RemoteViews(context.packageName, layoutRes)

        // Setup Navigation Deep Links
        setupNavigationIntents(context, views, layoutRes)

        // Bind data according to layout
        when (layoutRes) {
            R.layout.widget_small -> bindSmallWidget(views, data)
            R.layout.widget_medium -> bindMediumWidget(views, data)
            R.layout.widget_large -> bindLargeWidget(views, data)
        }

        return views
    }

    private fun setupNavigationIntents(context: Context, views: RemoteViews, layoutRes: Int) {
        // Intent generator helper
        fun createNavPendingIntent(route: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("navigate_to", route)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun createRefreshPendingIntent(requestCode: Int): PendingIntent {
            val intent = Intent(context, CampusFlowWidgetProvider::class.java).apply {
                action = CampusFlowWidgetProvider.ACTION_REFRESH_WIDGET
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        when (layoutRes) {
            R.layout.widget_small -> {
                views.setOnClickPendingIntent(R.id.widget_small_root, createNavPendingIntent("timetable", 101))
                views.setOnClickPendingIntent(R.id.widget_small_action, createNavPendingIntent("timetable", 102))
            }
            R.layout.widget_medium -> {
                views.setOnClickPendingIntent(R.id.widget_medium_title, createNavPendingIntent("dashboard", 201))
                views.setOnClickPendingIntent(R.id.widget_medium_refresh_btn, createRefreshPendingIntent(202))
                views.setOnClickPendingIntent(R.id.widget_medium_next_lecture_card, createNavPendingIntent("timetable", 203))
                views.setOnClickPendingIntent(R.id.widget_medium_attendance_card, createNavPendingIntent("attendance", 204))
                views.setOnClickPendingIntent(R.id.widget_medium_exam_card, createNavPendingIntent("exams", 205))
            }
            R.layout.widget_large -> {
                views.setOnClickPendingIntent(R.id.widget_large_refresh_btn, createRefreshPendingIntent(301))
                views.setOnClickPendingIntent(R.id.widget_large_ai_btn, createNavPendingIntent("chat", 302))
                views.setOnClickPendingIntent(R.id.widget_large_hero_card, createNavPendingIntent("timetable", 303))
                views.setOnClickPendingIntent(R.id.widget_large_schedule_container, createNavPendingIntent("timetable", 304))
                views.setOnClickPendingIntent(R.id.widget_large_attendance_btn, createNavPendingIntent("attendance", 305))
                views.setOnClickPendingIntent(R.id.widget_large_exam_btn, createNavPendingIntent("exams", 306))

                // Bottom Nav Bar
                views.setOnClickPendingIntent(R.id.widget_large_nav_timetable, createNavPendingIntent("timetable", 307))
                views.setOnClickPendingIntent(R.id.widget_large_nav_exams, createNavPendingIntent("exams", 308))
                views.setOnClickPendingIntent(R.id.widget_large_nav_chat, createNavPendingIntent("chat", 309))
                views.setOnClickPendingIntent(R.id.widget_large_nav_profile, createNavPendingIntent("profile", 310))
            }
        }
    }

    private fun bindSmallWidget(views: RemoteViews, data: CampusFlowWidgetData) {
        val next = data.nextLecture
        if (next != null) {
            views.setTextViewText(R.id.widget_small_subject, next.subject)
            views.setTextViewText(R.id.widget_small_time, next.timeRange)
            views.setTextViewText(R.id.widget_small_location, next.classroom)
            views.setTextViewText(R.id.widget_small_badge, if (next.isOngoing) "LIVE" else "NEXT")
        } else {
            views.setTextViewText(R.id.widget_small_subject, "No Classes Scheduled")
            views.setTextViewText(R.id.widget_small_time, "All caught up!")
            views.setTextViewText(R.id.widget_small_location, "Free Time")
            views.setTextViewText(R.id.widget_small_badge, "DONE")
        }
    }

    private fun bindMediumWidget(views: RemoteViews, data: CampusFlowWidgetData) {
        val firstName = data.userName.split(" ").firstOrNull() ?: "Student"
        views.setTextViewText(R.id.widget_medium_greeting, "• Hi, $firstName")

        val next = data.nextLecture
        if (next != null) {
            views.setTextViewText(R.id.widget_medium_subject_name, next.subject)
            views.setTextViewText(R.id.widget_medium_lecture_time, next.timeRange)
            views.setTextViewText(R.id.widget_medium_lecture_room, next.classroom)
            views.setTextViewText(R.id.widget_medium_lecture_status_pill, next.statusText)
        } else {
            views.setTextViewText(R.id.widget_medium_subject_name, "No More Classes Today")
            views.setTextViewText(R.id.widget_medium_lecture_time, "Rest & Revision Time")
            views.setTextViewText(R.id.widget_medium_lecture_room, "Campus Flow")
            views.setTextViewText(R.id.widget_medium_lecture_status_pill, "Free")
        }

        // Attendance Card
        views.setTextViewText(R.id.widget_medium_attendance_pct, "${data.attendancePercentage}%")
        views.setTextViewText(R.id.widget_medium_attendance_status, data.attendanceStatus)

        // Exam Card
        views.setTextViewText(R.id.widget_medium_exam_title, data.upcomingExamTitle ?: "No Exams")
        views.setTextViewText(R.id.widget_medium_exam_countdown, data.upcomingExamCountdown ?: "Clear")
    }

    private fun bindLargeWidget(views: RemoteViews, data: CampusFlowWidgetData) {
        views.setTextViewText(R.id.widget_large_user_name, data.userName)
        views.setTextViewText(R.id.widget_large_user_info, data.userInfo)

        // Hero Lecture
        val next = data.nextLecture
        if (next != null) {
            views.setTextViewText(R.id.widget_large_hero_subject, next.subject)
            views.setTextViewText(R.id.widget_large_hero_time, next.timeRange)
            views.setTextViewText(R.id.widget_large_hero_room, next.classroom)
            views.setTextViewText(R.id.widget_large_hero_status, next.statusText)
            views.setTextViewText(R.id.widget_large_hero_tag, if (next.isOngoing) "CURRENT LECTURE" else "UPCOMING LECTURE")
        } else {
            views.setTextViewText(R.id.widget_large_hero_subject, "Schedule Clear for Today")
            views.setTextViewText(R.id.widget_large_hero_time, "All lectures completed or no classes")
            views.setTextViewText(R.id.widget_large_hero_room, "Enjoy Your Day")
            views.setTextViewText(R.id.widget_large_hero_status, "Free")
            views.setTextViewText(R.id.widget_large_hero_tag, "CAMPUS SCHEDULE")
        }

        // Today's Schedule List items
        val schedule = data.todayScheduleList
        if (schedule.isNotEmpty()) {
            views.setViewVisibility(R.id.widget_large_empty_state, View.GONE)

            // Item 1
            if (schedule.size >= 1) {
                views.setViewVisibility(R.id.widget_large_item1, View.VISIBLE)
                views.setTextViewText(R.id.widget_large_item1_subject, schedule[0].subject)
                views.setTextViewText(R.id.widget_large_item1_time, schedule[0].timeRange)
                views.setTextViewText(R.id.widget_large_item1_room, schedule[0].classroom)
            } else {
                views.setViewVisibility(R.id.widget_large_item1, View.GONE)
            }

            // Item 2
            if (schedule.size >= 2) {
                views.setViewVisibility(R.id.widget_large_item2, View.VISIBLE)
                views.setTextViewText(R.id.widget_large_item2_subject, schedule[1].subject)
                views.setTextViewText(R.id.widget_large_item2_time, schedule[1].timeRange)
                views.setTextViewText(R.id.widget_large_item2_room, schedule[1].classroom)
            } else {
                views.setViewVisibility(R.id.widget_large_item2, View.GONE)
            }

            // Item 3
            if (schedule.size >= 3) {
                views.setViewVisibility(R.id.widget_large_item3, View.VISIBLE)
                views.setTextViewText(R.id.widget_large_item3_subject, schedule[2].subject)
                views.setTextViewText(R.id.widget_large_item3_time, schedule[2].timeRange)
                views.setTextViewText(R.id.widget_large_item3_room, schedule[2].classroom)
            } else {
                views.setViewVisibility(R.id.widget_large_item3, View.GONE)
            }
        } else {
            views.setViewVisibility(R.id.widget_large_item1, View.GONE)
            views.setViewVisibility(R.id.widget_large_item2, View.GONE)
            views.setViewVisibility(R.id.widget_large_item3, View.GONE)
            views.setViewVisibility(R.id.widget_large_empty_state, View.VISIBLE)
        }

        // Insights Bar
        views.setTextViewText(R.id.widget_large_attendance_val, "${data.attendancePercentage}% • ${data.attendanceStatus}")
        views.setTextViewText(R.id.widget_large_exam_val, "${data.upcomingExamTitle ?: "Exams"} (${data.upcomingExamCountdown ?: "Clear"})")
    }
}
