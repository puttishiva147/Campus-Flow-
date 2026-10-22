package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.util.Log
import com.example.ui.viewmodel.ParsedTimetableEntry
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

object OfflineMlKitOcrEngine {

    private const val TAG = "OfflineMlKitOcrEngine"

    /**
     * Process bitmap using ML Kit OCR completely offline.
     * Returns extracted raw text and structured timetable entries.
     */
    suspend fun processTimetableImage(
        bitmap: Bitmap,
        rotationDegrees: Int = 0
    ): Result {
        return withContext(Dispatchers.IO) {
            try {
                // 1. Image Enhancement
                val enhancedBitmap = enhanceImageForOcr(bitmap)

                // 2. ML Kit OCR Text Recognition
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                val inputImage = InputImage.fromBitmap(enhancedBitmap, rotationDegrees)

                val visionText: Text = Tasks.await(recognizer.process(inputImage))
                val rawText = visionText.text

                Log.d(TAG, "ML Kit OCR Extracted Text:\n$rawText")

                if (rawText.isBlank()) {
                    return@withContext Result(
                        success = false,
                        rawText = "",
                        entries = emptyList(),
                        errorMessage = "No text could be recognized in the image. Please ensure good lighting and clear text focus."
                    )
                }

                // 3. Parse timetable structure from VisionText blocks & lines
                val rawEntries = parseTimetableFromVisionText(visionText)

                // 4. Validate and Clean Extracted Timetable Entries
                val validation = TimetableValidationHelper.validateAndClean(rawEntries, rawText)

                Result(
                    success = validation.isValid,
                    rawText = rawText,
                    entries = validation.cleanEntries,
                    errorMessage = if (!validation.isValid) validation.feedbackMessage else null
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error performing offline OCR", e)
                Result(
                    success = false,
                    rawText = "",
                    entries = emptyList(),
                    errorMessage = "OCR Processing Failed: ${e.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    /**
     * Image Preprocessing: Enhances contrast and sharpness for better ML Kit OCR accuracy.
     */
    fun enhanceImageForOcr(src: Bitmap): Bitmap {
        try {
            val width = src.width
            val height = src.height

            // Scale down if image is excessively large to speed up processing
            val maxDim = 1920
            val scaledBitmap = if (width > maxDim || height > maxDim) {
                val scale = maxDim.toFloat() / maxOf(width, height)
                Bitmap.createScaledBitmap(src, (width * scale).toInt(), (height * scale).toInt(), true)
            } else {
                src
            }

            val bmpMonochrome = Bitmap.createBitmap(
                scaledBitmap.width,
                scaledBitmap.height,
                Bitmap.Config.ARGB_8888
            )

            val canvas = Canvas(bmpMonochrome)
            val paint = Paint()

            // High contrast grayscale filter
            val cm = ColorMatrix()
            cm.setSaturation(0f)

            // Increase contrast by 1.3x
            val contrast = 1.3f
            val translate = (-0.5f * contrast + 0.5f) * 255f
            val contrastMatrix = floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
            cm.postConcat(ColorMatrix(contrastMatrix))

            paint.colorFilter = ColorMatrixColorFilter(cm)
            canvas.drawBitmap(scaledBitmap, 0f, 0f, paint)

            return bmpMonochrome
        } catch (e: Exception) {
            Log.e(TAG, "Failed image enhancement, fallback to original", e)
            return src
        }
    }

    /**
     * Parses ML Kit VisionText output into structured Timetable entries.
     */
    private fun parseTimetableFromVisionText(visionText: Text): List<ParsedTimetableEntry> {
        val entries = mutableListOf<ParsedTimetableEntry>()

        // Strategy 1: Grid / Bounding Box Spatial Parsing for tabular timetables
        val spatialEntries = parseSpatialGridTable(visionText)
        if (spatialEntries.isNotEmpty()) {
            return spatialEntries
        }

        // Strategy 2: Line-by-line Pattern Parsing
        return parseLineByLineText(visionText.text)
    }

    /**
     * Spatial Grid parsing using 2D matrix alignment (Day Columns x Time Slot Rows)
     * of bounding boxes of text blocks/lines in ML Kit OCR output.
     */
    private fun parseSpatialGridTable(visionText: Text): List<ParsedTimetableEntry> {
        val entries = mutableListOf<ParsedTimetableEntry>()

        // Collect all lines with bounding boxes
        val allLines = mutableListOf<TextLineItem>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox ?: continue
                val txt = line.text.trim()
                if (txt.isNotBlank()) {
                    allLines.add(TextLineItem(text = txt, top = box.top, left = box.left, bottom = box.bottom, right = box.right))
                }
            }
        }

        if (allLines.isEmpty()) return emptyList()

        // 1. Detect Day Column Headers
        val dayHeaders = mutableListOf<DayColumnHeader>()
        val timeRegex = Regex("(\\d{1,2}[:.]\\d{2}\\s*(?:AM|PM)?)(?:\\s*[-–~to]+\\s*(\\d{1,2}[:.]\\d{2}\\s*(?:AM|PM)?))?", RegexOption.IGNORE_CASE)

        for (line in allLines) {
            val detectedDay = detectDayOfWeek(line.text)
            if (detectedDay != null && !timeRegex.containsMatchIn(line.text)) {
                // Ensure not duplicate
                val existing = dayHeaders.find { it.day == detectedDay }
                if (existing == null) {
                    dayHeaders.add(
                        DayColumnHeader(
                            day = detectedDay,
                            left = line.left,
                            right = line.right,
                            centerX = (line.left + line.right) / 2,
                            top = line.top,
                            bottom = line.bottom
                        )
                    )
                }
            }
        }

        // Sort day headers horizontally
        dayHeaders.sortBy { it.centerX }

        // 2. Detect Time Slot Rows
        val timeSlotRows = mutableListOf<TimeSlotRow>()
        for (line in allLines) {
            val match = timeRegex.find(line.text)
            if (match != null && detectDayOfWeek(line.text) == null) {
                val start = formatTimeString(match.groupValues[1])
                val end = if (match.groupValues[2].isNotBlank()) {
                    formatTimeString(match.groupValues[2])
                } else {
                    // Default to +50 minutes if only start time is written in timetable row header
                    calculateEndTime(start, 50)
                }
                val centerY = (line.top + line.bottom) / 2
                // Avoid near duplicates on same Y level
                val existing = timeSlotRows.find { abs(it.centerY - centerY) < 20 }
                if (existing == null) {
                    timeSlotRows.add(
                        TimeSlotRow(
                            startTime = start,
                            endTime = end,
                            top = line.top,
                            bottom = line.bottom,
                            centerY = centerY
                        )
                    )
                }
            }
        }

        // Sort time rows vertically
        timeSlotRows.sortBy { it.centerY }

        // 3. If we detected at least 2 days and at least 2 time slots, perform 2D Grid Assignment
        if (dayHeaders.size >= 2 && timeSlotRows.size >= 2) {
            // Find cell items
            val cellItems = mutableMapOf<Pair<Int, Int>, MutableList<TextLineItem>>() // (day, timeRowIndex) -> items

            for (line in allLines) {
                // Skip if this line is itself one of the day or time headers
                val isDayHeader = dayHeaders.any { it.day == detectDayOfWeek(line.text) && abs(it.top - line.top) < 20 }
                val isTimeHeader = timeSlotRows.any { abs(it.centerY - (line.top + line.bottom) / 2) < 15 && it.startTime == formatTimeString(line.text) }
                if (isDayHeader || isTimeHeader) continue

                val itemCenterX = (line.left + line.right) / 2
                val itemCenterY = (line.top + line.bottom) / 2

                // Find closest day column horizontally
                val closestDay = dayHeaders.minByOrNull { abs(it.centerX - itemCenterX) }
                // Find closest time row vertically
                val closestTimeIndex = timeSlotRows.indices.minByOrNull { abs(timeSlotRows[it].centerY - itemCenterY) }

                if (closestDay != null && closestTimeIndex != null) {
                    // Check if within reasonable proximity
                    val key = Pair(closestDay.day, closestTimeIndex)
                    cellItems.getOrPut(key) { mutableListOf() }.add(line)
                }
            }

            for ((key, items) in cellItems) {
                val day = key.first
                val timeRow = timeSlotRows[key.second]
                val combinedText = items.joinToString(" ") { it.text }.trim()

                if (combinedText.isNotBlank() && combinedText.length >= 2) {
                    val (subject, classroom, teacher, type) = extractClassMetaData(combinedText)
                    val isNeedsReview = subject.length < 3 || subject.all { it.isDigit() }
                    entries.add(
                        ParsedTimetableEntry(
                            subject = subject,
                            dayOfWeek = day,
                            startTime = timeRow.startTime,
                            endTime = timeRow.endTime,
                            classroom = classroom,
                            teacher = teacher,
                            type = type,
                            day = detectDayName(day),
                            needsReview = isNeedsReview
                        )
                    )
                }
            }

            if (entries.isNotEmpty()) {
                return entries
            }
        }

        // Fallback: Group lines by vertical proximity (rows)
        allLines.sortBy { it.top }
        val rows = mutableListOf<MutableList<TextLineItem>>()
        var currentGroup = mutableListOf<TextLineItem>()

        for (line in allLines) {
            if (currentGroup.isEmpty()) {
                currentGroup.add(line)
            } else {
                val avgTop = currentGroup.map { it.top }.average()
                if (abs(line.top - avgTop) < 25) { // within 25px height tolerance
                    currentGroup.add(line)
                } else {
                    currentGroup.sortBy { it.left }
                    rows.add(currentGroup)
                    currentGroup = mutableListOf(line)
                }
            }
        }
        if (currentGroup.isNotEmpty()) {
            currentGroup.sortBy { it.left }
            rows.add(currentGroup)
        }

        var currentDayOfWeek = 1
        for (row in rows) {
            val rowText = row.joinToString(" ") { it.text }

            // Check if row contains day header
            val dayDetected = detectDayOfWeek(rowText)
            if (dayDetected != null) {
                currentDayOfWeek = dayDetected
            }

            // Look for time slot in the row
            val timeMatch = timeRegex.find(rowText)
            if (timeMatch != null) {
                val startTime = formatTimeString(timeMatch.groupValues[1])
                val endTime = if (timeMatch.groupValues[2].isNotBlank()) {
                    formatTimeString(timeMatch.groupValues[2])
                } else {
                    calculateEndTime(startTime, 50)
                }

                val remainingText = rowText.replace(timeMatch.value, "")
                    .replace(Regex("(?i)monday|tuesday|wednesday|thursday|friday|saturday|sunday|mon|tue|wed|thu|fri|sat|sun"), "")
                    .trim()

                if (remainingText.isNotBlank()) {
                    val (subject, classroom, teacher, type) = extractClassMetaData(remainingText)

                    entries.add(
                        ParsedTimetableEntry(
                            subject = subject,
                            dayOfWeek = currentDayOfWeek,
                            startTime = startTime,
                            endTime = endTime,
                            classroom = classroom,
                            teacher = teacher,
                            type = type,
                            day = detectDayName(currentDayOfWeek),
                            needsReview = false
                        )
                    )
                }
            }
        }

        return entries
    }

    private data class DayColumnHeader(
        val day: Int,
        val left: Int,
        val right: Int,
        val centerX: Int,
        val top: Int,
        val bottom: Int
    )

    private data class TimeSlotRow(
        val startTime: String,
        val endTime: String,
        val top: Int,
        val bottom: Int,
        val centerY: Int
    )

    private fun detectDayName(dayOfWeek: Int): String {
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

    private fun calculateEndTime(startTime: String, durationMinutes: Int): String {
        return try {
            val parts = startTime.split(":")
            val h = parts[0].toInt()
            val m = parts[1].toInt()
            val total = (h * 60 + m + durationMinutes) % (24 * 60)
            String.format(Locale.ROOT, "%02d:%02d", total / 60, total % 60)
        } catch (e: Exception) {
            "10:00"
        }
    }

    /**
     * Line-by-line regex parsing as a robust fallback.
     */
    private fun parseLineByLineText(rawText: String): List<ParsedTimetableEntry> {
        val entries = mutableListOf<ParsedTimetableEntry>()
        val lines = rawText.lines()

        var currentDay = 1
        val timeRegex = Regex("(\\d{1,2}[:.]\\d{2}\\s*(?:AM|PM)?)\\s*[-–~to]+\\s*(\\d{1,2}[:.]\\d{2}\\s*(?:AM|PM)?)", RegexOption.IGNORE_CASE)

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue

            val dayMatch = detectDayOfWeek(trimmed)
            if (dayMatch != null) {
                currentDay = dayMatch
            }

            val timeMatch = timeRegex.find(trimmed)
            if (timeMatch != null) {
                val startTime = formatTimeString(timeMatch.groupValues[1])
                val endTime = formatTimeString(timeMatch.groupValues[2])

                val lineWithoutTime = trimmed.replace(timeMatch.value, "")
                    .replace(Regex("(?i)monday|tuesday|wednesday|thursday|friday|saturday|sunday|mon|tue|wed|thu|fri|sat|sun"), "")
                    .trim()

                if (lineWithoutTime.isNotBlank()) {
                    val (subject, classroom, teacher, type) = extractClassMetaData(lineWithoutTime)

                    entries.add(
                        ParsedTimetableEntry(
                            subject = subject,
                            dayOfWeek = currentDay,
                            startTime = startTime,
                            endTime = endTime,
                            classroom = classroom,
                            teacher = teacher,
                            type = type
                        )
                    )
                }
            }
        }

        return entries
    }

    private fun detectDayOfWeek(text: String): Int? {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("monday") || lower.contains("mon") -> 1
            lower.contains("tuesday") || lower.contains("tue") -> 2
            lower.contains("wednesday") || lower.contains("wed") -> 3
            lower.contains("thursday") || lower.contains("thu") -> 4
            lower.contains("friday") || lower.contains("fri") -> 5
            lower.contains("saturday") || lower.contains("sat") -> 6
            lower.contains("sunday") || lower.contains("sun") -> 7
            lower.contains("day 1") -> 1
            lower.contains("day 2") -> 2
            lower.contains("day 3") -> 3
            lower.contains("day 4") -> 4
            lower.contains("day 5") -> 5
            lower.contains("day 6") -> 6
            else -> null
        }
    }

    private fun extractClassMetaData(text: String): Quadruple<String, String, String, String> {
        val parts = text.split(Regex("by|in|@|-|\\||\t|,"), limit = 4)

        var subject = parts.getOrNull(0)?.trim()?.replace(Regex("^[^a-zA-Z0-9]+|[^a-zA-Z0-9]+$"), "")
            ?: "Lecture"
        if (subject.isBlank()) subject = "General Class"

        val classroomPattern = Regex("(?i)(room|lab|hall|lh|cr|auditorium|block|bldg|rm)\\s*[-:#]?\\s*([a-z0-9]+)")
        val classMatch = classroomPattern.find(text)
        val classroom = classMatch?.value?.uppercase(Locale.ROOT)
            ?: parts.find { it.contains("room", ignoreCase = true) || it.contains("lab", ignoreCase = true) }?.trim().orEmpty()

        val facultyPattern = Regex("(?i)(dr\\.|prof\\.|mr\\.|mrs\\.|ms\\.)\\s*([a-z\\s]+)")
        val facMatch = facultyPattern.find(text)
        val teacher = facMatch?.value
            ?: parts.find { it.contains("dr.", ignoreCase = true) || it.contains("prof.", ignoreCase = true) }?.trim().orEmpty()

        val type = when {
            text.contains("practical", ignoreCase = true) || text.contains("lab", ignoreCase = true) -> "Practical"
            text.contains("break", ignoreCase = true) || text.contains("lunch", ignoreCase = true) -> "Break"
            else -> "Lecture"
        }

        return Quadruple(subject, classroom, teacher, type)
    }

    private fun formatTimeString(rawTime: String): String {
        val clean = rawTime.replace(".", ":").trim()
        val isPm = clean.contains("pm", ignoreCase = true)
        val digitsOnly = clean.replace(Regex("[^0-9:]"), "")
        val parts = digitsOnly.split(":")

        return try {
            var hour = parts.getOrNull(0)?.toIntOrNull() ?: 9
            val min = parts.getOrNull(1)?.padStart(2, '0')?.take(2) ?: "00"

            if (isPm && hour < 12) hour += 12
            if (!isPm && hour == 12 && clean.contains("am", ignoreCase = true)) hour = 0

            String.format(Locale.ROOT, "%02d:%s", hour, min)
        } catch (e: Exception) {
            "09:00"
        }
    }

    private data class TextLineItem(
        val text: String,
        val top: Int,
        val left: Int,
        val bottom: Int,
        val right: Int
    )

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )

    /**
     * General offline text recognition on bitmap using Google ML Kit on-device.
     */
    suspend fun recognizeTextFromBitmap(
        bitmap: Bitmap,
        rotationDegrees: Int = 0
    ): String = withContext(Dispatchers.IO) {
        try {
            val enhancedBitmap = enhanceImageForOcr(bitmap)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val inputImage = InputImage.fromBitmap(enhancedBitmap, rotationDegrees)
            val visionText: Text = Tasks.await(recognizer.process(inputImage))
            visionText.text
        } catch (e: Exception) {
            Log.e(TAG, "Error in recognizeTextFromBitmap", e)
            ""
        }
    }

    data class Result(
        val success: Boolean,
        val rawText: String,
        val entries: List<ParsedTimetableEntry>,
        val errorMessage: String? = null
    )
}
