package com.example.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit

/**
 * HErO Language System for Campus Flow.
 * Allows switching between DEFAULT and HERO communication styles.
 *
 * HErO style characteristics:
 * - Modern, fun, confident, friendly, student-focused, energetic, easy to understand.
 * - Balanced mix of modern internet expressions, Gen Z vocabulary, and light emojis.
 * - Always retains crisp readability and clarity across all screens and components.
 */
enum class CommunicationStyle {
    DEFAULT,
    HERO,
    HINGLISH
}

val LocalCommunicationStyle = staticCompositionLocalOf { CommunicationStyle.DEFAULT }

object HeroLanguageSystem {

    /**
     * Transforms any user-facing text dynamically into HErO communication style if style is HERO.
     * Keeps readability first while making messages energetic, witty, and student-focused.
     */
    fun transform(text: String, style: CommunicationStyle = CommunicationStyle.HERO): String {
        if (style == CommunicationStyle.DEFAULT || text.isBlank()) return text

        val trimmed = text.trim()

        if (style == CommunicationStyle.HINGLISH) {
            val exact = mapOf(
                "Welcome" to "Swagat hai!",
                "Home" to "Home",
                "Timetable" to "Time-table",
                "Calendar" to "Calendar",
                "Profile" to "Profile",
                "AI Assistant" to "AI Assistant",
                "Today's Schedule" to "Aaj ka Schedule",
                "Upcoming Classes" to "Aane wali Classes",
                "Next Class" to "Next Class",
                "No classes today." to "Aaj koi class nahi hai.",
                "No exams scheduled" to "Abhi koi exam scheduled nahi hai.",
                "No upcoming exams" to "Koi upcoming exam nahi hai.",
                "Quick Actions" to "Quick Actions",
                "Notes & Planner" to "Notes aur Planner",
                "Messages" to "Messages",
                "Save Changes" to "Changes Save Karo",
                "Save" to "Save Karo",
                "Cancel" to "Cancel",
                "Submit" to "Submit Karo",
                "Loading..." to "Load ho raha hai...",
                "Something went wrong." to "Kuch issue aa gaya. Please try again.",
                "Saved successfully." to "Successfully save ho gaya."
            )
            exact[trimmed]?.let { return it }
            if (trimmed.startsWith("Welcome back,", ignoreCase = true)) {
                val name = trimmed.substringAfter("Welcome back,").trim().trimEnd('!', ',')
                return if (name.isBlank()) "Welcome back!" else "Welcome back, $name! Kaise ho?"
            }
            if (trimmed.contains("Your attendance is", ignoreCase = true)) {
                val percentage = Regex("""\\d+""").find(trimmed)?.value
                return if (percentage != null) "Tumhari attendance $percentage% hai." else "Tumhari attendance update ho gayi."
            }
            if (trimmed.contains("due today", ignoreCase = true)) return "Aaj deadline hai. Time par submit kar dena!"
            if (trimmed.contains("submitted successfully", ignoreCase = true)) return "Successfully submit ho gaya!"
            if (trimmed.contains("No assignments", ignoreCase = true)) return "Abhi koi pending assignment nahi hai."
            if (trimmed.contains("No results found", ignoreCase = true)) return "Koi result nahi mila. Dusra search try karo."
            if (trimmed.contains("Offline Mode", ignoreCase = true) || trimmed.contains("You are offline", ignoreCase = true)) return "Abhi offline ho. Data locally save hai."
            return text
        }

        // 1. Direct Pattern Translations for Welcome & Greetings
        if (trimmed.startsWith("Welcome back", ignoreCase = true)) {
            val name = trimmed.substringAfter("Welcome back,", "").substringAfter("Welcome back", "").trim().trim(',', '!')
            return if (name.isNotBlank()) "Yo $name! Ready to cook today's schedule? 🔥" else "Yo! Ready to cook today's schedule? 🔥"
        }
        if (trimmed.equals("Welcome", ignoreCase = true) || trimmed.startsWith("Hello", ignoreCase = true) || trimmed.startsWith("Hi ", ignoreCase = true)) {
            return "Yo! Ready to cook today's schedule? 🔥"
        }

        // 2. Attendance & Analytics
        if (trimmed.contains("Your attendance is", ignoreCase = true) || trimmed.contains("attendance is", ignoreCase = true)) {
            val pct = Regex("""\d+""").find(trimmed)?.value?.toIntOrNull()
            return if (pct != null && pct >= 75) {
                "Massive W! You're rocking $pct% attendance. Keep it up. 🔥"
            } else if (pct != null) {
                "No cap... your attendance is at $pct%. Time to lock in. 📚"
            } else {
                "No cap... your attendance needs some love. Time to lock in. 📚"
            }
        }
        if (trimmed.contains("attendance is below", ignoreCase = true) || trimmed.contains("Below Threshold", ignoreCase = true)) {
            return "No cap... your attendance needs some love. Time to lock in. 📚"
        }
        if (trimmed.contains("On Track (≥75% Required)", ignoreCase = true) || trimmed.contains("On Track", ignoreCase = true)) {
            return "Massive W! Attendance on track. Keep it up 🔥"
        }

        // 3. Assignments & Submissions & Tasks
        if (trimmed.equals("Assignment submitted successfully.", ignoreCase = true) || trimmed.contains("submitted successfully", ignoreCase = true)) {
            return "Clean! Assignment dropped successfully. Massive W. ✅"
        }
        if (trimmed.contains("due today", ignoreCase = true) || trimmed.contains("is due today", ignoreCase = true)) {
            return "Today's deadline day—don't get cooked. Submit it on time! ⏳"
        }
        if (trimmed.contains("No assignments", ignoreCase = true) || trimmed.contains("All assignment deadlines completed", ignoreCase = true)) {
            return "Zero pending tasks! Absolute W. 😎"
        }
        if (trimmed.contains("No upcoming assignments", ignoreCase = true)) {
            return "All clear on assignments! You're chilling. 😎"
        }
        if (trimmed.equals("Task Completed!", ignoreCase = true) || trimmed.contains("completed successfully", ignoreCase = true)) {
            return "Task crushed! Clean W. ✅"
        }

        // 4. Timetable & Classes & Schedule
        if (trimmed.equals("No classes today.", ignoreCase = true) ||
            trimmed.contains("No Lectures Scheduled", ignoreCase = true) ||
            trimmed.contains("No classes scheduled", ignoreCase = true) ||
            (trimmed.contains("timetable for", ignoreCase = true) && trimmed.contains("clear", ignoreCase = true))
        ) {
            return "Free day unlocked! Enjoy the vibe. 😎"
        }
        if (trimmed.equals("Today's Schedule", ignoreCase = true) || trimmed.equals("Today's Classes", ignoreCase = true) || trimmed.equals("Timetable", ignoreCase = true)) {
            return "TODAY'S LINEUP ⚡"
        }
        if (trimmed.equals("Upcoming Classes", ignoreCase = true) || trimmed.equals("Next Class", ignoreCase = true)) {
            return "NEXT UP 🕒"
        }

        // 5. Exams & Results & Grades
        if (trimmed.contains("exam starts tomorrow", ignoreCase = true) || trimmed.contains("exam tomorrow", ignoreCase = true) || trimmed.contains("Tomorrow's Exam", ignoreCase = true)) {
            return "Tomorrow's game day. Lock in and dominate! 💪"
        }
        if (trimmed.contains("Your exam", ignoreCase = true)) {
            return "Tomorrow's game day. Lock in! 💪"
        }
        if (trimmed.contains("No exams scheduled", ignoreCase = true) || trimmed.contains("No upcoming exams", ignoreCase = true)) {
            return "No exams in sight! Relax and chill. 🥳"
        }
        if (trimmed.contains("results are available", ignoreCase = true) || trimmed.contains("results published", ignoreCase = true) || trimmed.contains("results just dropped", ignoreCase = true)) {
            return "Your grades just dropped. Let's see those Ws! 🎉"
        }

        // 6. AI Features (Chat, Notes, Scan, Tutor, Assignment AI, Quiz)
        if (trimmed.equals("AI Assistant", ignoreCase = true) || trimmed.equals("Ask AI", ignoreCase = true) || trimmed.equals("AI Tutor", ignoreCase = true)) {
            return "AI Vibe Check & Study Buddy 🤖"
        }
        if (trimmed.equals("AI Scan", ignoreCase = true) || trimmed.equals("Scan Document", ignoreCase = true) || trimmed.contains("Scan Timetable", ignoreCase = true)) {
            return "Instant AI Scanner 📸"
        }
        if (trimmed.equals("AI Notes", ignoreCase = true) || trimmed.equals("AI Summariser", ignoreCase = true)) {
            return "AI Smart Brain Dump 🧠"
        }
        if (trimmed.equals("Analyzing with AI...", ignoreCase = true) || trimmed.contains("Generating response", ignoreCase = true) || trimmed.contains("AI is thinking", ignoreCase = true)) {
            return "AI is cooking up something awesome... 🍳"
        }

        // 7. System, Network, Sync & Action Feedback
        if (trimmed.equals("Loading...", ignoreCase = true) || trimmed.equals("Loading", ignoreCase = true)) {
            return "Loading the vibe... ⚡"
        }
        if (trimmed.contains("Something went wrong", ignoreCase = true) || trimmed.equals("Error", ignoreCase = true) || trimmed.contains("Failed to save", ignoreCase = true)) {
            return "Oops... that wasn't the vibe. Let me try again! 🔄"
        }
        if (trimmed.contains("Saved successfully", ignoreCase = true) || trimmed.equals("Success", ignoreCase = true) || trimmed.equals("Saved", ignoreCase = true)) {
            return "All saved & locked in! 🔒"
        }
        if (trimmed.contains("Syncing", ignoreCase = true)) {
            return "Syncing in real-time... 🔄"
        }
        if (trimmed.contains("Offline Mode", ignoreCase = true) || trimmed.contains("You are offline", ignoreCase = true)) {
            return "Offline mode! Saved locally. 📡"
        }

        // 8. General UI Headings & Empty States & Messaging
        if (trimmed.equals("Quick Actions", ignoreCase = true)) {
            return "Power Moves ⚡"
        }
        if (trimmed.equals("Notes & Planner", ignoreCase = true) || trimmed.equals("My Notes", ignoreCase = true)) {
            return "Brain Dump & Quick Notes 📝"
        }
        if (trimmed.contains("No notes found", ignoreCase = true) || trimmed.contains("No notes yet", ignoreCase = true)) {
            return "No brain dumps yet. Jot down your thoughts! 💡"
        }
        if (trimmed.contains("No messages", ignoreCase = true) || trimmed.contains("No campus mail", ignoreCase = true) || trimmed.contains("No mail", ignoreCase = true)) {
            return "Inbox clear! Absolute W. 📬"
        }
        if (trimmed.contains("Campus Mail", ignoreCase = true) || trimmed.equals("Messages", ignoreCase = true)) {
            return "Campus Signals & Messages 📬"
        }
        if (trimmed.contains("No results found", ignoreCase = true) || trimmed.contains("No search results", ignoreCase = true)) {
            return "No matches found... try another query! 🔍"
        }
        if (trimmed.contains("No data available", ignoreCase = true)) {
            return "Nothing here yet! Start by adding something. ✨"
        }

        // 9. Common Action Buttons & Dialog CTAs
        if (trimmed.equals("Save Changes", ignoreCase = true) || trimmed.equals("Save", ignoreCase = true)) {
            return "Lock It In 🔒"
        }
        if (trimmed.equals("Submit", ignoreCase = true)) {
            return "Send It ⚡"
        }
        if (trimmed.equals("Cancel", ignoreCase = true)) {
            return "Nevermind"
        }
        if (trimmed.equals("Retry", ignoreCase = true) || trimmed.equals("Try Again", ignoreCase = true)) {
            return "Try Again ⚡"
        }

        return text
    }

    fun getWelcomeMessage(style: CommunicationStyle, name: String): String {
        return transform("Welcome back, $name", style)
    }

    fun getAttendanceMessage(style: CommunicationStyle, percentage: Int): String {
        return transform("Your attendance is $percentage%.", style)
    }

    fun getLowAttendanceMessage(style: CommunicationStyle): String {
        return transform("Your attendance is below the required percentage.", style)
    }

    fun getAssignmentSubmittedMessage(style: CommunicationStyle): String {
        return transform("Assignment submitted successfully.", style)
    }

    fun getAssignmentDueMessage(style: CommunicationStyle): String {
        return transform("Assignment is due today.", style)
    }

    fun getNoClassesMessage(style: CommunicationStyle): String {
        return transform("No classes today.", style)
    }

    fun getExamTomorrowMessage(style: CommunicationStyle): String {
        return transform("Your exam starts tomorrow.", style)
    }

    fun getResultsMessage(style: CommunicationStyle): String {
        return transform("Your results are available.", style)
    }

    fun getLoadingText(style: CommunicationStyle): String {
        return transform("Loading...", style)
    }

    fun getErrorText(style: CommunicationStyle): String {
        return transform("Something went wrong.", style)
    }

    fun getSuccessText(style: CommunicationStyle): String {
        return transform("Saved successfully.", style)
    }

    fun getText(key: String, style: CommunicationStyle, defaultText: String): String {
        return transform(defaultText, style)
    }
}

/**
 * A drop-in Composable Text replacement that automatically applies HErO communication style
 * when enabled in the global CompositionLocalProvider.
 */
@Composable
fun HeroText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    style: TextStyle = TextStyle.Default,
    maxLines: Int = Int.MAX_VALUE
) {
    val currentStyle = LocalCommunicationStyle.current
    val transformedText = HeroLanguageSystem.transform(text, currentStyle)
    Text(
        text = transformedText,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        textAlign = textAlign,
        style = style,
        maxLines = maxLines
    )
}

