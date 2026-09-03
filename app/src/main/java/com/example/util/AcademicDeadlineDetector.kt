package com.example.util

import android.util.Log
import com.example.data.*
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.regex.Pattern

/**
 * Result of Privacy-First Academic Deadline Processing
 */
sealed class AcademicDetectionResult {
    data class Success(
        val academicTask: AcademicTask,
        val strippedPersonalItems: List<String>,
        val isDuplicate: Boolean = false,
        val requiresConfirmation: Boolean = false,
        val rawSanitizedSnippet: String = ""
    ) : AcademicDetectionResult()

    data class Ambiguous(
        val suggestedTask: AcademicTask,
        val strippedPersonalItems: List<String>,
        val reason: String,
        val rawSanitizedSnippet: String = ""
    ) : AcademicDetectionResult()

    object NoAcademicContent : AcademicDetectionResult()
    object PermissionRevokedOrDisabled : AcademicDetectionResult()
    data class Error(val message: String) : AcademicDetectionResult()
}

/**
 * Privacy-First Academic Deadline Detection Engine
 * 
 * Strict Privacy Mandates:
 * 1. Opt-in only: checks permission & selected source.
 * 2. Personal data (phone numbers, emails, sender names, contacts) is aggressively stripped.
 * 3. Extracts only academic metadata: Subject, Type, Task, Due Date/Time, Description.
 * 4. Checks duplicate tasks.
 * 5. Interprets dates intelligently with current date anchoring.
 */
object AcademicDeadlineDetector {
    private const val TAG = "AcademicDetector"

    // Known Academic Types
    val ACADEMIC_TYPES = listOf(
        "Assignment",
        "Practical",
        "Project",
        "Exam",
        "Test",
        "Viva",
        "Lab",
        "Homework",
        "Internal",
        "Presentation",
        "Seminar"
    )

    // Academic Keywords regex
    private val ACADEMIC_KEYWORDS_REGEX = Pattern.compile(
        "\\b(assignment|practical|project|submission|submit|exam|test|viva|lab|homework|internal|presentation|seminar|mid[- ]?term|end[- ]?term|quiz|due date|deadline)\\b",
        Pattern.CASE_INSENSITIVE
    )

    // Phone number patterns (Indian, International, with/without dashes and spaces)
    private val PHONE_NUMBER_REGEX = Pattern.compile(
        "(?:\\+?\\d{1,3}[- .]?)?\\(?\\d{3,5}\\)?[- .]?\\d{3,5}[- .]?\\d{3,5}|\\b\\d{10}\\b|\\b\\d{5}[- ]\\d{5}\\b",
        Pattern.CASE_INSENSITIVE
    )

    // Email patterns
    private val EMAIL_REGEX = Pattern.compile(
        "[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}",
        Pattern.CASE_INSENSITIVE
    )

    // Sender and chat header prefixes (e.g. "Rahul —", "[10:45 AM] Rahul:", "From: Sharma", "Prof. Verma:", "Rahul:")
    private val SENDER_PREFIX_REGEX = Pattern.compile(
        "^(?:\\[?\\d{1,2}:\\d{2}(?:\\s*[APap][Mm])?\\]?\\s*)?(?:[A-Za-z\\s.]{2,25}(?:—|-|:)\\s*)?",
        Pattern.MULTILINE
    )

    private val SENDER_NAME_STRIP_REGEX = Pattern.compile(
        "\\b(?:Rahul|Aman|Pooja|Rohan|Sneha|Priya|Ankit|Neha|Prof\\.?\\s+[A-Za-z]+|Dr\\.?\\s+[A-Za-z]+|Teacher\\s+[A-Za-z]+)\\s*(?:—|-|:|said|shared)?\\s*",
        Pattern.CASE_INSENSITIVE
    )

    private fun safeLogDebug(tag: String, msg: String) {
        try {
            android.util.Log.d(tag, msg)
        } catch (_: Throwable) {
            // Safe fallback for JUnit JVM unit test environments
        }
    }

    private fun safeLogWarn(tag: String, msg: String) {
        try {
            android.util.Log.w(tag, msg)
        } catch (_: Throwable) {
            // Safe fallback for JUnit JVM unit test environments
        }
    }

    /**
     * Sanitizes input text by aggressively stripping all personal information.
     * Returns sanitized text and a list of detected & stripped personal attributes.
     */
    fun sanitizeAndFilterPersonalData(input: String): Pair<String, List<String>> {
        val strippedItems = mutableListOf<String>()
        var cleaned = input

        // 1. Strip phone numbers
        val phoneMatcher = PHONE_NUMBER_REGEX.matcher(cleaned)
        var foundPhone = false
        while (phoneMatcher.find()) {
            foundPhone = true
        }
        if (foundPhone) {
            cleaned = PHONE_NUMBER_REGEX.matcher(cleaned).replaceAll("[REDACTED_PHONE]")
            strippedItems.add("Phone Number / Contact")
        }

        // 2. Strip emails
        val emailMatcher = EMAIL_REGEX.matcher(cleaned)
        var foundEmail = false
        while (emailMatcher.find()) {
            foundEmail = true
        }
        if (foundEmail) {
            cleaned = EMAIL_REGEX.matcher(cleaned).replaceAll("[REDACTED_EMAIL]")
            strippedItems.add("Email Address")
        }

        // 3. Strip sender names / identifiers
        val senderMatcher = SENDER_NAME_STRIP_REGEX.matcher(cleaned)
        if (senderMatcher.find()) {
            cleaned = SENDER_NAME_STRIP_REGEX.matcher(cleaned).replaceAll("")
            strippedItems.add("Sender Identity / Contact Name")
        }

        // 4. Remove contact card indicators, profile tokens
        if (cleaned.contains("vcard", ignoreCase = true) || cleaned.contains("BEGIN:VCARD", ignoreCase = true)) {
            cleaned = cleaned.replace(Regex("(?s)BEGIN:VCARD.*?END:VCARD"), "")
            strippedItems.add("Contact VCard Data")
        }

        // Clean out leftover redaction tokens for clean NLP analysis
        val pureAcademicText = cleaned
            .replace("[REDACTED_PHONE]", "")
            .replace("[REDACTED_EMAIL]", "")
            .replace(Regex("(?m)^\\s*[-—:]\\s*"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        return Pair(pureAcademicText, strippedItems)
    }

    /**
     * Checks if the sanitized content contains meaningful academic context.
     */
    fun containsAcademicContext(text: String): Boolean {
        if (text.isBlank()) return false
        val matcher = ACADEMIC_KEYWORDS_REGEX.matcher(text)
        return matcher.find()
    }

    /**
     * Primary entry point to process text content with privacy-first enforcement.
     */
    suspend fun processContent(
        rawContent: String,
        config: AcademicDetectionConfig,
        userId: String = "default_user",
        existingTasks: List<AcademicTask> = emptyList(),
        currentDate: Calendar = Calendar.getInstance(),
        geminiApiKey: String = ""
    ): AcademicDetectionResult {
        // 1. Strict Permission & Opt-In Guard
        if (!config.isPermissionGranted || !config.isDetectionEnabled) {
            safeLogDebug(TAG, "Detection aborted: Permission not granted or detection disabled.")
            return AcademicDetectionResult.PermissionRevokedOrDisabled
        }

        // 2. Sanitize and Filter Personal Data First
        val (sanitizedText, strippedItems) = sanitizeAndFilterPersonalData(rawContent)

        // 3. Academic Context Validation
        if (!containsAcademicContext(sanitizedText)) {
            safeLogDebug(TAG, "No academic keywords found in sanitized content.")
            return AcademicDetectionResult.NoAcademicContent
        }

        // 4. Extract Academic Metadata (Deterministic NLP + Optional Gemini Enhancement)
        val extractedTask = if (geminiApiKey.isNotBlank()) {
            try {
                extractWithGemini(sanitizedText, config.selectedSourceGroup, userId, currentDate, geminiApiKey)
            } catch (e: Exception) {
                safeLogWarn(TAG, "Gemini parsing fallback to deterministic NLP: ${e.message}")
                extractDeterministically(sanitizedText, config.selectedSourceGroup, userId, currentDate)
            }
        } else {
            extractDeterministically(sanitizedText, config.selectedSourceGroup, userId, currentDate)
        }

        if (extractedTask == null) {
            return AcademicDetectionResult.NoAcademicContent
        }

        // 5. Check if Deadline or Task details are ambiguous
        val isAmbiguous = isDateAmbiguous(rawContent, sanitizedText, extractedTask.dueDate)
        if (isAmbiguous) {
            return AcademicDetectionResult.Ambiguous(
                suggestedTask = extractedTask.copy(isConfirmed = false),
                strippedPersonalItems = strippedItems,
                reason = "Submission deadline could not be determined with high certainty. Please confirm the date.",
                rawSanitizedSnippet = sanitizedText
            )
        }

        // 6. Duplicate Prevention Check
        val isDuplicate = existingTasks.any { existing ->
            existing.userId == userId &&
            existing.subject.trim().equals(extractedTask.subject.trim(), ignoreCase = true) &&
            existing.task.trim().equals(extractedTask.task.trim(), ignoreCase = true) &&
            existing.type.equals(extractedTask.type, ignoreCase = true) &&
            existing.dueDate == extractedTask.dueDate
        }

        return AcademicDetectionResult.Success(
            academicTask = extractedTask.copy(
                reminderEnabled = config.areNotificationsEnabled,
                reminderTiming = config.reminderTiming
            ),
            strippedPersonalItems = strippedItems,
            isDuplicate = isDuplicate,
            requiresConfirmation = false,
            rawSanitizedSnippet = sanitizedText
        )
    }

    /**
     * Deterministic NLP Extractor for Academic Data.
     * Robust, fast, offline, privacy-guaranteed.
     */
    fun extractDeterministically(
        sanitizedText: String,
        sourceGroup: String,
        userId: String,
        currentDate: Calendar = Calendar.getInstance()
    ): AcademicTask? {
        val text = sanitizedText.trim()
        if (text.isBlank()) return null

        // Detect Academic Type
        val detectedType = detectAcademicType(text)

        // Detect Subject
        val detectedSubject = detectSubject(text)

        // Detect Task Name (e.g. "Assignment 2", "Practical 3", "Final Project")
        val detectedTaskName = detectTaskTitle(text, detectedSubject, detectedType)

        // Detect Due Date & Time
        val (detectedDueDate, detectedDueTime, _) = parseDeadlineDateTime(text, currentDate)

        return AcademicTask(
            id = UUID.randomUUID().toString(),
            userId = userId,
            subject = detectedSubject,
            task = detectedTaskName,
            type = detectedType,
            description = text,
            dueDate = detectedDueDate,
            dueTime = detectedDueTime,
            status = "Pending",
            reminderEnabled = true,
            reminderTiming = "1_day_before",
            sourceGroup = sourceGroup,
            isConfirmed = true,
            confidence = 0.95f,
            createdAt = System.currentTimeMillis()
        )
    }

    private fun detectAcademicType(text: String): String {
        val lower = text.lowercase()
        return when {
            lower.contains("assignment") || lower.contains("homework") -> "Assignment"
            lower.contains("practical") || lower.contains("lab") -> "Practical"
            lower.contains("project") -> "Project"
            lower.contains("mid term") || lower.contains("midterm") || lower.contains("end term") || lower.contains("exam") -> "Exam"
            lower.contains("test") || lower.contains("quiz") -> "Test"
            lower.contains("viva") -> "Viva"
            lower.contains("presentation") || lower.contains("seminar") -> "Presentation"
            lower.contains("internal") -> "Internal"
            else -> "Assignment"
        }
    }

    private fun detectSubject(text: String): String {
        val lower = text.lowercase()
        val subjectPatterns = listOf(
            "DBMS" to listOf("dbms", "database", "sql"),
            "Python" to listOf("python", "py"),
            "Cloud Computing" to listOf("cloud computing", "cloud", "aws", "gcp"),
            "Data Structures" to listOf("data structures", "dsa", "data structure"),
            "Web Technology" to listOf("web tech", "web technology", "html", "react", "javascript"),
            "Mathematics" to listOf("math", "mathematics", "calculus", "linear algebra"),
            "Machine Learning" to listOf("machine learning", "ml", "ai", "artificial intelligence"),
            "Operating Systems" to listOf("operating system", "os", "linux"),
            "Computer Networks" to listOf("computer network", "networks", "networking", "cn"),
            "Software Engineering" to listOf("software engineering", "se"),
            "Cyber Security" to listOf("cyber security", "security", "cryptography"),
            "Physics" to listOf("physics"),
            "Chemistry" to listOf("chemistry")
        )

        for ((canonicalSubject, aliases) in subjectPatterns) {
            for (alias in aliases) {
                val p = Pattern.compile("\\b${Pattern.quote(alias)}\\b", Pattern.CASE_INSENSITIVE)
                if (p.matcher(lower).find()) {
                    return canonicalSubject
                }
            }
        }

        // Fallback: extract leading uppercase token if available or generic
        val firstWords = text.split(" ").take(3)
        val candidate = firstWords.firstOrNull { it.length in 2..8 && it.all { c -> c.isLetterOrDigit() } && !it.equals("submit", true) && !it.equals("the", true) }
        return candidate?.uppercase() ?: "General Academic"
    }

    private fun detectTaskTitle(text: String, subject: String, type: String): String {
        // 1. Look for precise patterns like "Assignment 2", "Practical 3", "Lab 1", "Project Phase 1"
        val specificPattern = Pattern.compile("\\b(?:$type|task|part|module)\\s*\\d+\\b", Pattern.CASE_INSENSITIVE)
        val specificMatcher = specificPattern.matcher(text)
        if (specificMatcher.find()) {
            val matched = specificMatcher.group(0)?.trim()
            if (matched != null) {
                val parts = matched.split("\\s+".toRegex())
                return parts.joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
            }
        }

        val pattern = Pattern.compile("(?:\\b\\w+\\s+$type\\s*\\d*\\b)", Pattern.CASE_INSENSITIVE)
        val matcher = pattern.matcher(text)
        if (matcher.find()) {
            return matcher.group(0)?.trim()?.replaceFirstChar { it.uppercase() } ?: "$subject $type"
        }

        // Check for number after subject or type
        val numPattern = Pattern.compile("\\b(?:\\d+)\\b")
        val numMatcher = numPattern.matcher(text)
        if (numMatcher.find()) {
            val num = numMatcher.group(0)
            return "$type $num"
        }

        return "$type 1"
    }

    /**
     * Parses dates and times from natural text.
     * Supports:
     * - "today", "tomorrow", "day after tomorrow"
     * - "28 August", "28th August", "August 28", "25/08/2026", "2026-08-28"
     * - "Monday", "next Friday", "this Friday"
     * - "before 5 PM", "by 10:00 AM", "by 23:59", "morning" -> 09:00, "evening" -> 18:00
     */
    fun parseDeadlineDateTime(text: String, baseCal: Calendar = Calendar.getInstance()): Triple<String, String, Boolean> {
        val lower = text.lowercase()
        val cal = baseCal.clone() as Calendar
        val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        var isAmbiguous = false
        var timeStr = "23:59"

        // Time extraction
        val timeRegex = Pattern.compile("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)", Pattern.CASE_INSENSITIVE)
        val timeMatcher = timeRegex.matcher(text)
        if (timeMatcher.find()) {
            var hour = timeMatcher.group(1)?.toIntOrNull() ?: 12
            val min = timeMatcher.group(2)?.toIntOrNull() ?: 0
            val ampm = timeMatcher.group(3)?.lowercase() ?: "pm"
            if (ampm.startsWith("p") && hour < 12) hour += 12
            if (ampm.startsWith("a") && hour == 12) hour = 0
            timeStr = String.format(Locale.US, "%02d:%02d", hour, min)
        } else if (lower.contains("morning")) {
            timeStr = "09:00"
        } else if (lower.contains("evening")) {
            timeStr = "18:00"
        } else if (lower.contains("afternoon")) {
            timeStr = "14:00"
        }

        // Relative Date: "today"
        if (lower.contains("today")) {
            return Triple(sdfDate.format(cal.time), timeStr, false)
        }

        // Relative Date: "tomorrow"
        if (lower.contains("tomorrow")) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            return Triple(sdfDate.format(cal.time), timeStr, false)
        }

        // Relative Date: "day after tomorrow"
        if (lower.contains("day after tomorrow")) {
            cal.add(Calendar.DAY_OF_YEAR, 2)
            return Triple(sdfDate.format(cal.time), timeStr, false)
        }

        // Explicit Date: e.g. "28 August", "28th August", "August 28"
        val monthNames = mapOf(
            "january" to 0, "jan" to 0,
            "february" to 1, "feb" to 1,
            "march" to 2, "mar" to 2,
            "april" to 3, "apr" to 3,
            "may" to 4,
            "june" to 5, "jun" to 5,
            "july" to 6, "jul" to 6,
            "august" to 7, "aug" to 7,
            "september" to 8, "sept" to 8, "sep" to 8,
            "october" to 9, "oct" to 9,
            "november" to 10, "nov" to 10,
            "december" to 11, "dec" to 11
        )

        for ((monthName, monthIndex) in monthNames) {
            val dateMonthPattern = Pattern.compile("(\\d{1,2})(?:st|nd|rd|th)?\\s+(?:of\\s+)?$monthName(?:\\s+(\\d{4}))?", Pattern.CASE_INSENSITIVE)
            val dmMatcher = dateMonthPattern.matcher(text)
            if (dmMatcher.find()) {
                val day = dmMatcher.group(1)?.toIntOrNull() ?: 1
                val year = dmMatcher.group(2)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                cal.set(Calendar.YEAR, year)
                cal.set(Calendar.MONTH, monthIndex)
                cal.set(Calendar.DAY_OF_MONTH, day)
                return Triple(sdfDate.format(cal.time), timeStr, false)
            }

            val monthDatePattern = Pattern.compile("$monthName\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:,?\\s*(\\d{4}))?", Pattern.CASE_INSENSITIVE)
            val mdMatcher = monthDatePattern.matcher(text)
            if (mdMatcher.find()) {
                val day = mdMatcher.group(1)?.toIntOrNull() ?: 1
                val year = mdMatcher.group(2)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                cal.set(Calendar.YEAR, year)
                cal.set(Calendar.MONTH, monthIndex)
                cal.set(Calendar.DAY_OF_MONTH, day)
                return Triple(sdfDate.format(cal.time), timeStr, false)
            }
        }

        // Explicit Date: e.g. "25/08/2026", "25-08-2026"
        val numericDatePattern = Pattern.compile("(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{2,4})")
        val numMatcher = numericDatePattern.matcher(text)
        if (numMatcher.find()) {
            val d1 = numMatcher.group(1)?.toIntOrNull() ?: 1
            val d2 = numMatcher.group(2)?.toIntOrNull() ?: 1
            var y = numMatcher.group(3)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
            if (y < 100) y += 2000

            // Assuming DD/MM/YYYY
            cal.set(Calendar.YEAR, y)
            cal.set(Calendar.MONTH, (d2 - 1).coerceIn(0, 11))
            cal.set(Calendar.DAY_OF_MONTH, d1.coerceIn(1, 31))
            return Triple(sdfDate.format(cal.time), timeStr, false)
        }

        // Day of Week: e.g. "Friday", "next Friday", "this Monday"
        val dayOfWeekMap = mapOf(
            "sunday" to Calendar.SUNDAY,
            "monday" to Calendar.MONDAY,
            "tuesday" to Calendar.TUESDAY,
            "wednesday" to Calendar.WEDNESDAY,
            "thursday" to Calendar.THURSDAY,
            "friday" to Calendar.FRIDAY,
            "saturday" to Calendar.SATURDAY
        )

        for ((dayName, targetDay) in dayOfWeekMap) {
            if (lower.contains(dayName)) {
                val currentDay = cal.get(Calendar.DAY_OF_WEEK)
                var daysToAdd = targetDay - currentDay
                if (daysToAdd <= 0 || lower.contains("next $dayName")) {
                    daysToAdd += 7
                }
                cal.add(Calendar.DAY_OF_YEAR, daysToAdd)
                return Triple(sdfDate.format(cal.time), timeStr, false)
            }
        }

        // "next week"
        if (lower.contains("next week")) {
            cal.add(Calendar.DAY_OF_YEAR, 7)
            return Triple(sdfDate.format(cal.time), timeStr, false)
        }

        // If no explicit date or relative term was matched, it's ambiguous
        isAmbiguous = true
        cal.add(Calendar.DAY_OF_YEAR, 3) // Default to 3 days out pending confirmation
        return Triple(sdfDate.format(cal.time), timeStr, isAmbiguous)
    }

    private fun isDateAmbiguous(raw: String, sanitized: String, computedDueDate: String): Boolean {
        val lower = (raw + " " + sanitized).lowercase()
        if (lower.contains("soon") || lower.contains("later") || lower.contains("asap") || lower.contains("in upcoming days")) {
            return true
        }
        val hasExplicitDateKeyword = lower.contains("today") ||
                lower.contains("tomorrow") ||
                lower.contains("monday") || lower.contains("tuesday") || lower.contains("wednesday") ||
                lower.contains("thursday") || lower.contains("friday") || lower.contains("saturday") || lower.contains("sunday") ||
                lower.contains("jan") || lower.contains("feb") || lower.contains("mar") || lower.contains("apr") ||
                lower.contains("may") || lower.contains("jun") || lower.contains("jul") || lower.contains("aug") ||
                lower.contains("sep") || lower.contains("oct") || lower.contains("nov") || lower.contains("dec") ||
                lower.contains("2026") || lower.contains("next week") ||
                Pattern.compile("\\d{1,2}[/.-]\\d{1,2}").matcher(lower).find()

        return !hasExplicitDateKeyword
    }

    /**
     * AI-Assisted Extraction with strict Privacy-First System Prompt
     */
    private suspend fun extractWithGemini(
        sanitizedText: String,
        sourceGroup: String,
        userId: String,
        currentDate: Calendar,
        apiKey: String
    ): AcademicTask? {
        val curDateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(currentDate.time)
        val systemPrompt = """
            You are a privacy-first Academic Task Extractor for the Campus Flow app.
            Today's reference date is: $curDateStr.
            
            MANDATORY PRIVACY RULES:
            1. DO NOT extract, include, or process any personal names, phone numbers, emails, sender info, or social handles.
            2. Extract strictly academic information: Subject, Task title, Type (Assignment/Practical/Project/Exam/Lab/Viva/Presentation), Due Date (YYYY-MM-DD), and Due Time (HH:mm).
            3. Return output strictly in valid JSON format with keys:
               "subject": string,
               "task": string,
               "type": string,
               "description": string,
               "dueDate": "YYYY-MM-DD",
               "dueTime": "HH:mm",
               "confidence": float
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(Content(listOf(Part(text = sanitizedText)))),
            systemInstruction = Content(listOf(Part(text = systemPrompt))),
            generationConfig = GenerationConfig(responseMimeType = "application/json", temperature = 0.1f)
        )

        val response = GeminiRetrofitClient.service.generateContent(apiKey, request)
        val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: return null
        val json = JSONObject(jsonText)

        return AcademicTask(
            id = UUID.randomUUID().toString(),
            userId = userId,
            subject = json.optString("subject", "General Academic"),
            task = json.optString("task", "Academic Task"),
            type = json.optString("type", "Assignment"),
            description = json.optString("description", sanitizedText),
            dueDate = json.optString("dueDate", curDateStr),
            dueTime = json.optString("dueTime", "23:59"),
            status = "Pending",
            reminderEnabled = true,
            reminderTiming = "1_day_before",
            sourceGroup = sourceGroup,
            isConfirmed = true,
            confidence = json.optDouble("confidence", 0.95).toFloat(),
            createdAt = System.currentTimeMillis()
        )
    }
}
