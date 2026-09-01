package com.example.widget

import android.content.Context

data class WidgetLectureInfo(
    val subject: String,
    val timeRange: String,
    val classroom: String,
    val teacher: String,
    val statusText: String, // e.g. "Ongoing", "Next Class", "Today"
    val isOngoing: Boolean
)

data class CampusFlowWidgetData(
    val userName: String,
    val userInfo: String,
    val nextLecture: WidgetLectureInfo?,
    val todayScheduleList: List<WidgetLectureInfo>,
    val totalClassesTodayCount: Int,
    val attendancePercentage: Int,
    val attendanceStatus: String, // "On Track" or "Low Attendance"
    val upcomingExamTitle: String?,
    val upcomingExamCountdown: String?
)

object WidgetDataLoader {

    suspend fun loadRealData(context: Context): CampusFlowWidgetData {
        val db = androidx.room.Room.databaseBuilder(
            context.applicationContext,
            com.example.data.CampusFlowDatabase::class.java,
            "campusflow_db"
        ).fallbackToDestructiveMigration().build()

        val dao = db.dao()

        // 1. Load User Profile from SharedPreferences
        val prefs = context.getSharedPreferences("campusflow_secure_prefs", Context.MODE_PRIVATE)
        val name = prefs.getString("profile_name", "CampusFlow Student") ?: "CampusFlow Student"
        val course = prefs.getString("profile_course", "B.Tech Computer Science") ?: "B.Tech Computer Science"
        val yearSem = prefs.getString("profile_year_semester", "Year 3") ?: "Year 3"
        val userInfo = "$course • $yearSem"

        // 2. Load Schedule & Next Lecture
        val calendar = java.util.Calendar.getInstance()
        val currentDayOfWeek = when (calendar.get(java.util.Calendar.DAY_OF_WEEK)) {
            java.util.Calendar.MONDAY -> 1
            java.util.Calendar.TUESDAY -> 2
            java.util.Calendar.WEDNESDAY -> 3
            java.util.Calendar.THURSDAY -> 4
            java.util.Calendar.FRIDAY -> 5
            java.util.Calendar.SATURDAY -> 6
            java.util.Calendar.SUNDAY -> 7
            else -> 1
        }

        val nowHour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        val nowMinute = calendar.get(java.util.Calendar.MINUTE)
        val currentMinutesFromMidnight = nowHour * 60 + nowMinute

        val fullTimetable = try { dao.getTimetableList() } catch (e: Exception) { emptyList() }
        val todayEntries = fullTimetable.filter { it.dayOfWeek == currentDayOfWeek }
            .sortedBy { parseMinutes(it.startTime) }

        var nextLecture: WidgetLectureInfo? = null
        val todayScheduleList = mutableListOf<WidgetLectureInfo>()

        for (entry in todayEntries) {
            val startMin = parseMinutes(entry.startTime)
            val endMin = parseMinutes(entry.endTime)

            val statusText = when {
                currentMinutesFromMidnight in startMin..endMin -> "Ongoing"
                currentMinutesFromMidnight < startMin -> "Upcoming"
                else -> "Finished"
            }

            val lectureInfo = WidgetLectureInfo(
                subject = entry.subject,
                timeRange = "${formatDisplayTime(entry.startTime)} - ${formatDisplayTime(entry.endTime)}",
                classroom = if (entry.classroom.isNotBlank()) entry.classroom else "Classroom TBD",
                teacher = if (entry.teacher.isNotBlank()) entry.teacher else "Faculty",
                statusText = statusText,
                isOngoing = statusText == "Ongoing"
            )

            if (statusText != "Finished") {
                todayScheduleList.add(lectureInfo)
            }

            if (nextLecture == null && (statusText == "Ongoing" || statusText == "Upcoming")) {
                nextLecture = lectureInfo
            }
        }

        // Fallback: If no upcoming lectures today, check tomorrow or next available day in schedule
        if (nextLecture == null && fullTimetable.isNotEmpty()) {
            val upcomingEntries = fullTimetable.sortedWith(
                compareBy<com.example.data.TimetableEntry> {
                    val dayDiff = (it.dayOfWeek - currentDayOfWeek + 7) % 7
                    if (dayDiff == 0 && parseMinutes(it.startTime) < currentMinutesFromMidnight) 7 else dayDiff
                }.thenBy { parseMinutes(it.startTime) }
            )

            val firstAvailable = upcomingEntries.firstOrNull()
            if (firstAvailable != null) {
                val dayName = when (firstAvailable.dayOfWeek) {
                    1 -> "Mon"
                    2 -> "Tue"
                    3 -> "Wed"
                    4 -> "Thu"
                    5 -> "Fri"
                    6 -> "Sat"
                    7 -> "Sun"
                    else -> "Upcoming"
                }
                nextLecture = WidgetLectureInfo(
                    subject = firstAvailable.subject,
                    timeRange = "$dayName ${formatDisplayTime(firstAvailable.startTime)}",
                    classroom = if (firstAvailable.classroom.isNotBlank()) firstAvailable.classroom else "Classroom TBD",
                    teacher = firstAvailable.teacher,
                    statusText = dayName,
                    isOngoing = false
                )
            }
        }

        // 3. Load Attendance Summary
        val attendanceList = try { dao.getAttendanceList() } catch (e: Exception) { emptyList() }
        var attendancePct = 85
        var attStatus = "On Track"

        if (attendanceList.isNotEmpty()) {
            val totalAttended = attendanceList.sumOf { it.attended }
            val totalLectures = attendanceList.sumOf { it.totalLectures }
            if (totalLectures > 0) {
                attendancePct = (totalAttended * 100) / totalLectures
            }
            attStatus = if (attendancePct >= 75) "On Track" else "Low (<75%)"
        }

        // 4. Load Next Upcoming Exam or Assignment
        val exams = try { dao.getExamsList() } catch (e: Exception) { emptyList() }
        val assignments = try { dao.getAssignmentsList() } catch (e: Exception) { emptyList() }

        val todayDateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(calendar.time)

        val nextExam = exams.filter { it.dateString >= todayDateStr }
            .minByOrNull { it.dateString }

        val nextAssignment = assignments.filter { !it.isCompleted && it.dueDateString >= todayDateStr }
            .minByOrNull { it.dueDateString }

        var upcomingExamTitle: String? = null
        var upcomingExamCountdown: String? = null

        if (nextExam != null && (nextAssignment == null || nextExam.dateString <= nextAssignment.dueDateString)) {
            upcomingExamTitle = "${nextExam.subject} Exam"
            val daysDiff = calculateDaysDifference(todayDateStr, nextExam.dateString)
            upcomingExamCountdown = if (daysDiff <= 0) "Today" else if (daysDiff == 1) "Tomorrow" else "In ${daysDiff}d"
        } else if (nextAssignment != null) {
            upcomingExamTitle = nextAssignment.title
            val daysDiff = calculateDaysDifference(todayDateStr, nextAssignment.dueDateString)
            upcomingExamCountdown = if (daysDiff <= 0) "Due Today" else if (daysDiff == 1) "Due Tomw" else "Due in ${daysDiff}d"
        } else {
            upcomingExamTitle = "No upcoming exams"
            upcomingExamCountdown = "All Clear"
        }

        return CampusFlowWidgetData(
            userName = name,
            userInfo = userInfo,
            nextLecture = nextLecture,
            todayScheduleList = todayScheduleList,
            totalClassesTodayCount = todayEntries.size,
            attendancePercentage = attendancePct,
            attendanceStatus = attStatus,
            upcomingExamTitle = upcomingExamTitle,
            upcomingExamCountdown = upcomingExamCountdown
        )
    }

    private fun parseMinutes(timeStr: String): Int {
        return try {
            val parts = timeStr.trim().split(":")
            if (parts.size >= 2) {
                parts[0].trim().toInt() * 60 + parts[1].trim().take(2).toInt()
            } else 0
        } catch (e: Exception) { 0 }
    }

    private fun formatDisplayTime(timeStr: String): String {
        return try {
            val parts = timeStr.split(":")
            if (parts.size < 2) return timeStr
            val h = parts[0].toInt()
            val m = parts[1].take(2)
            val ampm = if (h >= 12) "PM" else "AM"
            val displayH = if (h % 12 == 0) 12 else h % 12
            String.format("%02d:%s %s", displayH, m, ampm)
        } catch (e: Exception) { timeStr }
    }

    private fun calculateDaysDifference(startStr: String, endStr: String): Int {
        return try {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            val d1 = sdf.parse(startStr)
            val d2 = sdf.parse(endStr)
            if (d1 != null && d2 != null) {
                val diffMs = d2.time - d1.time
                (diffMs / (1000 * 60 * 60 * 24)).toInt()
            } else 0
        } catch (e: Exception) { 0 }
    }
}
