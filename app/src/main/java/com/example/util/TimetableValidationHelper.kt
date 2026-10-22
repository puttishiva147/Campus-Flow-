package com.example.util

import com.example.ui.viewmodel.ParsedTimetableEntry
import java.util.Locale

object TimetableValidationHelper {

    data class ValidationResult(
        val isValid: Boolean,
        val confidenceScore: Float, // 0.0f to 1.0f
        val cleanEntries: List<ParsedTimetableEntry>,
        val feedbackMessage: String,
        val requiresRecapturing: Boolean
    )

    fun validateAndClean(
        rawEntries: List<ParsedTimetableEntry>,
        rawText: String = ""
    ): ValidationResult {
        if (rawEntries.isEmpty()) {
            return ValidationResult(
                isValid = false,
                confidenceScore = 0.0f,
                cleanEntries = emptyList(),
                feedbackMessage = "No schedule entries detected in image. Please ensure the timetable image is clear, well-lit, and uncropped.",
                requiresRecapturing = true
            )
        }

        val cleanedList = mutableListOf<ParsedTimetableEntry>()
        var validFieldCount = 0
        var totalFieldCount = 0

        for (raw in rawEntries) {
            val subjectClean = cleanSubject(raw.subject)
            val dayOfWeekClean = sanitizeDayOfWeek(raw.dayOfWeek ?: raw.day)
            val (startTimeClean, endTimeClean) = sanitizeTimes(raw.startTime, raw.endTime)
            val classroomClean = raw.classroom?.trim()?.take(40).orEmpty()
            val teacherClean = raw.teacher?.trim()?.take(50).orEmpty()
            val typeClean = sanitizeType(raw.type ?: raw.subject)

            var entryConfidence = true

            // Evaluate field quality
            if (subjectClean.isNotBlank() && subjectClean.length >= 2 && !subjectClean.equals("Class", ignoreCase = true)) {
                validFieldCount += 2
            } else {
                entryConfidence = false
            }
            totalFieldCount += 2

            if (dayOfWeekClean in 1..7) validFieldCount += 2
            else entryConfidence = false
            totalFieldCount += 2

            if (startTimeClean.matches(Regex("\\d{2}:\\d{2}")) && endTimeClean.matches(Regex("\\d{2}:\\d{2}"))) {
                validFieldCount += 2
            } else {
                entryConfidence = false
            }
            totalFieldCount += 2

            val isNeedsReview = raw.needsReview || !entryConfidence

            if (subjectClean.isNotBlank()) {
                cleanedList.add(
                    ParsedTimetableEntry(
                        subject = subjectClean,
                        dayOfWeek = dayOfWeekClean,
                        startTime = startTimeClean,
                        endTime = endTimeClean,
                        classroom = classroomClean,
                        teacher = teacherClean,
                        type = typeClean,
                        day = getDayName(dayOfWeekClean),
                        needsReview = isNeedsReview
                    )
                )
            }
        }

        // Deduplicate
        val deduplicated = cleanedList.distinctBy {
            "${it.dayOfWeek}_${it.startTime}_${it.subject?.lowercase(Locale.ROOT)}"
        }.sortedWith(compareBy({ it.getEffectiveDayOfWeek() }, { it.startTime.orEmpty() }))

        val confidenceScore = if (totalFieldCount > 0) validFieldCount.toFloat() / totalFieldCount.toFloat() else 0.0f

        if (deduplicated.isEmpty()) {
            return ValidationResult(
                isValid = false,
                confidenceScore = 0.0f,
                cleanEntries = emptyList(),
                feedbackMessage = "Entries were detected, but subject names or timings were unreadable. Please recapture or adjust image crop.",
                requiresRecapturing = true
            )
        }

        val message = when {
            confidenceScore < 0.50f -> "Extracted ${deduplicated.size} class entries. Some items marked with 'Needs Review' for your verification."
            confidenceScore < 0.80f -> "Successfully extracted ${deduplicated.size} class entries. Please review before saving."
            else -> "High-confidence extraction! Verified ${deduplicated.size} class slots across schedule."
        }

        return ValidationResult(
            isValid = true,
            confidenceScore = confidenceScore,
            cleanEntries = deduplicated,
            feedbackMessage = message,
            requiresRecapturing = false
        )
    }

    fun getDayName(dayOfWeek: Int): String {
        return when (dayOfWeek) {
            1 -> "Monday"
            2 -> "Tuesday"
            3 -> "Wednesday"
            4 -> "Thursday"
            5 -> "Friday"
            6 -> "Saturday"
            7 -> "Sunday"
            else -> "Monday"
        }
    }

    private fun cleanSubject(raw: String?): String {
        if (raw.isNullOrBlank()) return "Class"
        return raw.trim()
            .replace(Regex("^[^a-zA-Z0-9]+|[^a-zA-Z0-9]+$"), "")
            .replace(Regex("\\s+"), " ")
    }

    private fun sanitizeDayOfWeek(day: Any?): Int {
        return when (day) {
            is Int -> day.coerceIn(1, 7)
            is Number -> day.toInt().coerceIn(1, 7)
            is String -> {
                val d = day.trim().lowercase(Locale.ROOT)
                when {
                    d.contains("mon") -> 1
                    d.contains("tue") -> 2
                    d.contains("wed") -> 3
                    d.contains("thu") -> 4
                    d.contains("fri") -> 5
                    d.contains("sat") -> 6
                    d.contains("sun") -> 7
                    else -> d.toIntOrNull()?.coerceIn(1, 7) ?: 1
                }
            }
            else -> 1
        }
    }

    private fun sanitizeTimes(start: String?, end: String?): Pair<String, String> {
        val cleanStart = formatTime(start ?: "09:00")
        var cleanEnd = formatTime(end ?: "10:00")

        // Validation: if end time <= start time, set end time to start time + 50 min
        val startMins = timeToMinutes(cleanStart)
        val endMins = timeToMinutes(cleanEnd)

        if (endMins <= startMins) {
            val adjustedEndMins = (startMins + 50).coerceAtMost(23 * 60 + 59)
            cleanEnd = String.format(Locale.ROOT, "%02d:%02d", adjustedEndMins / 60, adjustedEndMins % 60)
        }

        return Pair(cleanStart, cleanEnd)
    }

    private fun formatTime(raw: String): String {
        val clean = raw.replace(".", ":").trim()
        val isPm = clean.contains("pm", ignoreCase = true)
        val isAm = clean.contains("am", ignoreCase = true)
        val digitsOnly = clean.replace(Regex("[^0-9:]"), "")
        val parts = digitsOnly.split(":")

        return try {
            var hour = parts.getOrNull(0)?.toIntOrNull() ?: 9
            val min = parts.getOrNull(1)?.padStart(2, '0')?.take(2) ?: "00"

            if (isPm && hour < 12) hour += 12
            if (isAm && hour == 12) hour = 0

            String.format(Locale.ROOT, "%02d:%s", hour.coerceIn(0, 23), min)
        } catch (e: Exception) {
            "09:00"
        }
    }

    private fun timeToMinutes(time: String): Int {
        val parts = time.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return h * 60 + m
    }

    private fun sanitizeType(type: String?): String {
        val lower = type.orEmpty().lowercase(Locale.ROOT)
        return when {
            lower.contains("practical") || lower.contains("lab") || lower.contains(" pr") || lower == "pr" || lower.endsWith("pr") -> "Practical"
            lower.contains("break") || lower.contains("lunch") || lower.contains("recess") || lower.contains("tea") -> "Break"
            lower.contains("free") -> "Free Period"
            lower.contains("seminar") || lower.contains("tutorial") -> "Tutorial"
            else -> "Lecture"
        }
    }
}
