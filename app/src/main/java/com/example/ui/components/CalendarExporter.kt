package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.Exam
import com.example.data.TimetableEntry
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object CalendarExporter {

    fun generateICS(timetable: List<TimetableEntry>, exams: List<Exam>): String {
        val sb = StringBuilder()
        sb.append("BEGIN:VCALENDAR\n")
        sb.append("VERSION:2.0\n")
        sb.append("PRODID:-//CampusFlow//Schedule Exporter//EN\n")
        sb.append("CALSCALE:GREGORIAN\n")
        sb.append("METHOD:PUBLISH\n")

        val sdf = SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US)

        // Export Timetable Classes (Weekly Recurring)
        timetable.forEach { entry ->
            val nextOccurrenceStart = getNextOccurrence(entry.dayOfWeek, entry.startTime)
            val nextOccurrenceEnd = getNextOccurrence(entry.dayOfWeek, entry.endTime)

            val startStr = sdf.format(nextOccurrenceStart.time)
            val endStr = sdf.format(nextOccurrenceEnd.time)

            val rruleDay = when (entry.dayOfWeek) {
                1 -> "MO"
                2 -> "TU"
                3 -> "WE"
                4 -> "TH"
                5 -> "FR"
                6 -> "SA"
                7 -> "SU"
                else -> "MO"
            }

            sb.append("BEGIN:VEVENT\n")
            sb.append("UID:class-${entry.id}-${entry.subject.hashCode()}\n")
            sb.append("DTSTART:$startStr\n")
            sb.append("DTEND:$endStr\n")
            sb.append("RRULE:FREQ=WEEKLY;BYDAY=$rruleDay\n")
            sb.append("SUMMARY:[${entry.type}] ${entry.subject}\n")
            if (entry.classroom.isNotEmpty()) {
                sb.append("LOCATION:${entry.classroom}\n")
            }
            if (entry.teacher.isNotEmpty()) {
                sb.append("DESCRIPTION:Instructor: ${entry.teacher}\n")
            }
            sb.append("END:VEVENT\n")
        }

        // Export Exams (Single Events)
        exams.forEach { exam ->
            try {
                val examStart = getExamTime(exam.dateString, exam.timeString)
                val examEnd = (examStart.clone() as Calendar).apply {
                    add(Calendar.HOUR_OF_DAY, 2) // Default exam duration of 2 hours
                }

                val startStr = sdf.format(examStart.time)
                val endStr = sdf.format(examEnd.time)

                sb.append("BEGIN:VEVENT\n")
                sb.append("UID:exam-${exam.id}-${exam.subject.hashCode()}\n")
                sb.append("DTSTART:$startStr\n")
                sb.append("DTEND:$endStr\n")
                sb.append("SUMMARY:[Exam] ${exam.subject}\n")
                if (exam.venue.isNotEmpty()) {
                    sb.append("LOCATION:${exam.venue}\n")
                }
                if (exam.notes.isNotEmpty()) {
                    sb.append("DESCRIPTION:${exam.notes}\n")
                }
                sb.append("END:VEVENT\n")
            } catch (e: Exception) {
                // Skip malformed exams gracefully
            }
        }

        sb.append("END:VCALENDAR\n")
        return sb.toString()
    }

    private fun getNextOccurrence(dayOfWeek: Int, timeString: String): Calendar {
        val targetDay = when (dayOfWeek) {
            1 -> Calendar.MONDAY
            2 -> Calendar.TUESDAY
            3 -> Calendar.WEDNESDAY
            4 -> Calendar.THURSDAY
            5 -> Calendar.FRIDAY
            6 -> Calendar.SATURDAY
            7 -> Calendar.SUNDAY
            else -> Calendar.MONDAY
        }

        val cal = Calendar.getInstance()
        val parts = timeString.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 9
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0

        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        val currentDay = cal.get(Calendar.DAY_OF_WEEK)
        var daysDiff = targetDay - currentDay
        if (daysDiff < 0) {
            daysDiff += 7
        }
        cal.add(Calendar.DAY_OF_YEAR, daysDiff)
        return cal
    }

    private fun getExamTime(dateString: String, timeString: String): Calendar {
        val cal = Calendar.getInstance()
        val dateParts = dateString.split("-")
        val timeParts = timeString.split(":")

        val year = dateParts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
        val month = (dateParts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
        val day = dateParts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)

        val hour = timeParts.getOrNull(0)?.toIntOrNull() ?: 10
        val minute = timeParts.getOrNull(1)?.toIntOrNull() ?: 0

        cal.set(year, month, day, hour, minute, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    fun exportToCalendar(context: Context, timetable: List<TimetableEntry>, exams: List<Exam>) {
        try {
            val icsContent = generateICS(timetable, exams)
            val cacheFile = File(context.cacheDir, "campusflow_schedule.ics")
            cacheFile.writeText(icsContent)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cacheFile
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/calendar"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "My CampusFlow Schedule")
                putExtra(Intent.EXTRA_TEXT, "Here is my updated class and exam schedule exported from CampusFlow!")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(intent, "Export Schedule to Calendar")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)

            Toast.makeText(context, "Exporting schedule as iCal...", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Failed to export schedule: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }
}
