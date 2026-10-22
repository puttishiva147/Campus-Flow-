package com.example.data

import java.util.UUID

/**
 * Data models for CampusFlow's Study Group Finder & AI Matchmaking System.
 */
data class StudyGroup(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: String = "Subject", // "Subject" or "Exam Preparation"
    val targetSubjectOrExam: String = "",
    val description: String = "",
    val declaredInterests: List<String> = emptyList(),
    val academicPace: String = "Balanced Study Group", // "High Mastery / Honors", "Concept Fundamentals", "Balanced Study Group"
    val meetingFormat: String = "In-Person (Campus Library)", // "In-Person (Campus Library)", "Virtual (Meet/Discord)", "Hybrid"
    val meetingSchedule: String = "Tuesdays & Thursdays 4:00 PM",
    val maxMembers: Int = 10,
    val creatorId: String = "",
    val creatorEmail: String,
    val creatorName: String,
    val members: List<StudyGroupMember> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val inviteToken: String = "",
    val image: String = "📚"
) {
    val memberCount: Int
        get() = members.size.coerceAtLeast(1)

    fun isMember(emailOrUid: String?): Boolean {
        if (emailOrUid.isNullOrBlank()) return false
        return members.any {
            it.email.equals(emailOrUid, ignoreCase = true) ||
            it.id.equals(emailOrUid, ignoreCase = true)
        }
    }

    fun getInviteUrl(): String {
        return "https://campusflow.app/join/group/$inviteToken"
    }
}

data class StudyGroupMember(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val email: String,
    val role: String = "Member", // "Creator", "Member"
    val enrolledCourses: List<String> = emptyList(),
    val declaredInterests: List<String> = emptyList(),
    val sharePerformance: Boolean = false, // Critical Opt-in requirement
    val performanceGpaOrTier: String? = null, // e.g. "3.85 GPA" or "Top 5% Honors", only visible if sharePerformance is true
    val avatarColorHex: Long = 0xFF007AFF
)

data class StudyGroupChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val groupId: String,
    val senderEmail: String,
    val senderName: String,
    val messageText: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isAiAssistant: Boolean = false,
    val actionTag: String? = null, // "SCHEDULE_MEET", "SET_GOAL", "AI_QUIZ", "AI_SUMMARY"
    val actionData: String? = null // Optional extra metadata (e.g. location, deadline)
)

data class StudyGroupAiSuggestion(
    val candidate: StudyGroupMember,
    val matchPercentage: Int, // 0 - 100
    val overlappingCourses: List<String>,
    val sharedInterests: List<String>,
    val performanceMatchSummary: String, // e.g., "Mutual Honors Pace (Opted-in)" or "Privacy Preserved (Performance Hidden)"
    val aiRationale: String,
    val isInvited: Boolean = false
)

data class UserStudyPreference(
    val optInShareAcademicPerformance: Boolean = false,
    val academicPerformanceGrade: String = "3.8 GPA (Dean's List)",
    val declaredStudyInterests: List<String> = listOf("Past Exam Cramming", "Problem Sets", "Concept Discussions"),
    val preferredMeetingFormat: String = "Hybrid",
    val preferredPace: String = "Balanced Study Group"
)

data class GroupMeetingSchedule(
    val id: String = UUID.randomUUID().toString(),
    val groupId: String,
    val title: String,
    val dateString: String,
    val timeString: String,
    val locationOrLink: String,
    val agenda: String,
    val confirmedAttendees: List<String> = emptyList()
)

data class GroupStudyGoal(
    val id: String = UUID.randomUUID().toString(),
    val groupId: String,
    val title: String,
    val targetDate: String,
    val isCompleted: Boolean = false,
    val completedByMembers: List<String> = emptyList()
)
