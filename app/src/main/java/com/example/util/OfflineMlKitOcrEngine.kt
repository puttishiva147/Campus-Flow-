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
     * Spatial Grid parsing using bounding boxes of text blocks/lines in ML Kit OCR output.
     */
    private fun parseSpatialGridTable(visionText: Text): List<ParsedTimetableEntry> {
        val entries = mutableListOf<ParsedTimetableEntry>()

        // Collect all lines with bounding boxes
        val allLines = mutableListOf<TextLineItem>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox ?: continue
                allLines.add(TextLineItem(text = line.text.trim(), top = box.top, left = box.left, bottom = box.bottom, right = box.right))
            }
        }

        if (allLines.isEmpty()) return emptyList()

        // Group lines by vertical proximity (rows)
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
        val timeRegex = Regex("(\\d{1,2}[:.]\\d{2}\\s*(?:AM|PM)?)\\s*[-–~to]+\\s*(\\d{1,2}[:.]\\d{2}\\s*(?:AM|PM)?)", RegexOption.IGNORE_CASE)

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
                val endTime = formatTimeString(timeMatch.groupValues[2])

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
                            type = type
                        )
                    )
                }
            }
        }

        return entries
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
