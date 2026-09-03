package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class StudyGroupRepository(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("campusflow_study_groups_prefs", Context.MODE_PRIVATE)

    private val _studyGroupsFlow = MutableStateFlow<List<StudyGroup>>(emptyList())
    val studyGroupsFlow: StateFlow<List<StudyGroup>> = _studyGroupsFlow.asStateFlow()

    private val _groupMessagesMap = mutableMapOf<String, MutableStateFlow<List<StudyGroupChatMessage>>>()

    private val _userPreferencesFlow = MutableStateFlow(loadUserPreference())
    val userPreferencesFlow: StateFlow<UserStudyPreference> = _userPreferencesFlow.asStateFlow()

    // Pre-seeded peer student directory for campus AI matching
    private val campusPeerPool: List<StudyGroupMember> = listOf(
        StudyGroupMember(
            id = "peer_alex_chen",
            name = "Alex Chen",
            email = "alex.chen@campus.edu",
            role = "Member",
            enrolledCourses = listOf("Algorithms & Data Structures", "Calculus II", "Computer Networks"),
            declaredInterests = listOf("Problem Sets", "Past Exam Cramming", "Mock Coding Interviews"),
            sharePerformance = true,
            performanceGpaOrTier = "3.92 GPA (Top Honors)",
            avatarColorHex = 0xFF4F46E5
        ),
        StudyGroupMember(
            id = "peer_maya_patel",
            name = "Maya Patel",
            email = "maya.patel@campus.edu",
            role = "Member",
            enrolledCourses = listOf("Calculus II", "Linear Algebra", "Physics Mechanics"),
            declaredInterests = listOf("Concept Discussions", "Past Exam Cramming", "Formula Derivations"),
            sharePerformance = true,
            performanceGpaOrTier = "3.88 GPA (Dean's List)",
            avatarColorHex = 0xFF10B981
        ),
        StudyGroupMember(
            id = "peer_jordan_lee",
            name = "Jordan Lee",
            email = "jordan.lee@campus.edu",
            role = "Member",
            enrolledCourses = listOf("Algorithms & Data Structures", "Database Systems", "Operating Systems"),
            declaredInterests = listOf("Step-by-Step Problem Solving", "Active Recall & Quizzes", "Night Owl Study"),
            sharePerformance = false, // Opted out of sharing performance
            performanceGpaOrTier = null,
            avatarColorHex = 0xFFF59E0B
        ),
        StudyGroupMember(
            id = "peer_sarah_connor",
            name = "Sarah Connor",
            email = "sarah.c@campus.edu",
            role = "Member",
            enrolledCourses = listOf("Organic Chemistry", "Cell Biology", "Biochemistry"),
            declaredInterests = listOf("Flashcards & Quizzes", "Lab Report Review", "Past Exam Cramming"),
            sharePerformance = true,
            performanceGpaOrTier = "3.75 GPA (High Distinction)",
            avatarColorHex = 0xFFEC4899
        ),
        StudyGroupMember(
            id = "peer_david_kim",
            name = "David Kim",
            email = "david.kim@campus.edu",
            role = "Member",
            enrolledCourses = listOf("Microeconomics", "Business Analytics", "Calculus II"),
            declaredInterests = listOf("Case Study Discussion", "Problem Sets", "Concept Discussions"),
            sharePerformance = false, // Opted out of sharing performance
            performanceGpaOrTier = null,
            avatarColorHex = 0xFF3B82F6
        ),
        StudyGroupMember(
            id = "peer_elena_rostova",
            name = "Elena Rostova",
            email = "elena.r@campus.edu",
            role = "Member",
            enrolledCourses = listOf("Operating Systems", "Artificial Intelligence", "Linear Algebra"),
            declaredInterests = listOf("Research Paper Reviews", "Coding Practice", "Theoretical Deep Dives"),
            sharePerformance = true,
            performanceGpaOrTier = "3.95 GPA (Mastery Level)",
            avatarColorHex = 0xFF8B5CF6
        ),
        StudyGroupMember(
            id = "peer_marcus_vance",
            name = "Marcus Vance",
            email = "marcus.vance@campus.edu",
            role = "Member",
            enrolledCourses = listOf("Database Systems", "Web Engineering", "Computer Networks"),
            declaredInterests = listOf("Project Sprints", "Past Exam Cramming", "Step-by-Step Problem Solving"),
            sharePerformance = true,
            performanceGpaOrTier = "3.60 GPA (Consistent Performer)",
            avatarColorHex = 0xFF14B8A6
        ),
        StudyGroupMember(
            id = "peer_zoe_taylor",
            name = "Zoe Taylor",
            email = "zoe.taylor@campus.edu",
            role = "Member",
            enrolledCourses = listOf("Artificial Intelligence", "Calculus II", "Data Science"),
            declaredInterests = listOf("Active Recall & Quizzes", "Problem Sets", "Group Discussions"),
            sharePerformance = false, // Opted out of sharing performance
            performanceGpaOrTier = null,
            avatarColorHex = 0xFFEF4444
        )
    )

    init {
        loadStudyGroups()
    }

    // ==========================================
    // 1. PREFERENCES & PRIVACY OPT-IN
    // ==========================================

    private fun loadUserPreference(): UserStudyPreference {
        val optIn = prefs.getBoolean("user_opt_in_performance", false)
        val grade = prefs.getString("user_academic_grade", "3.8 GPA (Dean's List)") ?: "3.8 GPA (Dean's List)"
        val rawInterests = prefs.getString("user_declared_interests", null)
        val interests = if (rawInterests.isNullOrBlank()) {
            listOf("Past Exam Cramming", "Problem Sets", "Concept Discussions")
        } else {
            rawInterests.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }
        val format = prefs.getString("user_meeting_format", "Hybrid") ?: "Hybrid"
        val pace = prefs.getString("user_study_pace", "Balanced Study Group") ?: "Balanced Study Group"

        return UserStudyPreference(
            optInShareAcademicPerformance = optIn,
            academicPerformanceGrade = grade,
            declaredStudyInterests = interests,
            preferredMeetingFormat = format,
            preferredPace = pace
        )
    }

    suspend fun updatePreferences(newPref: UserStudyPreference) = withContext(Dispatchers.IO) {
        prefs.edit()
            .putBoolean("user_opt_in_performance", newPref.optInShareAcademicPerformance)
            .putString("user_academic_grade", newPref.academicPerformanceGrade)
            .putString("user_declared_interests", newPref.declaredStudyInterests.joinToString(","))
            .putString("user_meeting_format", newPref.preferredMeetingFormat)
            .putString("user_study_pace", newPref.preferredPace)
            .apply()

        _userPreferencesFlow.value = newPref
    }

    // ==========================================
    // 2. STUDY GROUPS CRUD & PERSISTENCE
    // ==========================================

    private fun loadStudyGroups() {
        val rawJson = prefs.getString("study_groups_list_json", null)
        if (rawJson.isNullOrBlank()) {
            // Seed initial campus study groups
            val initialGroups = generateInitialStudyGroups()
            saveGroupsToPrefs(initialGroups)
            _studyGroupsFlow.value = initialGroups
            initialGroups.forEach { group ->
                seedInitialMessages(group.id, group.title, group.targetSubjectOrExam)
            }
        } else {
            try {
                val array = JSONArray(rawJson)
                val list = mutableListOf<StudyGroup>()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    list.add(parseGroupJson(obj))
                }
                _studyGroupsFlow.value = list
                list.forEach { group ->
                    loadGroupMessages(group.id)
                }
            } catch (e: Exception) {
                Log.e("StudyGroupRepo", "Failed to parse study groups json", e)
                val initialGroups = generateInitialStudyGroups()
                saveGroupsToPrefs(initialGroups)
                _studyGroupsFlow.value = initialGroups
            }
        }
    }

    private fun saveGroupsToPrefs(groups: List<StudyGroup>) {
        try {
            val array = JSONArray()
            groups.forEach { group ->
                val obj = JSONObject()
                obj.put("id", group.id)
                obj.put("title", group.title)
                obj.put("category", group.category)
                obj.put("targetSubjectOrExam", group.targetSubjectOrExam)
                obj.put("description", group.description)
                obj.put("declaredInterests", JSONArray(group.declaredInterests))
                obj.put("academicPace", group.academicPace)
                obj.put("meetingFormat", group.meetingFormat)
                obj.put("meetingSchedule", group.meetingSchedule)
                obj.put("maxMembers", group.maxMembers)
                obj.put("creatorEmail", group.creatorEmail)
                obj.put("creatorName", group.creatorName)
                obj.put("createdAt", group.createdAt)

                val membersArray = JSONArray()
                group.members.forEach { m ->
                    val mObj = JSONObject()
                    mObj.put("id", m.id)
                    mObj.put("name", m.name)
                    mObj.put("email", m.email)
                    mObj.put("role", m.role)
                    mObj.put("enrolledCourses", JSONArray(m.enrolledCourses))
                    mObj.put("declaredInterests", JSONArray(m.declaredInterests))
                    mObj.put("sharePerformance", m.sharePerformance)
                    mObj.put("performanceGpaOrTier", m.performanceGpaOrTier ?: "")
                    mObj.put("avatarColorHex", m.avatarColorHex)
                    membersArray.put(mObj)
                }
                obj.put("members", membersArray)
                array.put(obj)
            }
            prefs.edit().putString("study_groups_list_json", array.toString()).apply()
        } catch (e: Exception) {
            Log.e("StudyGroupRepo", "Error saving groups to prefs", e)
        }
    }

    private fun parseGroupJson(obj: JSONObject): StudyGroup {
        val declaredInterestsList = mutableListOf<String>()
        val diArray = obj.optJSONArray("declaredInterests")
        if (diArray != null) {
            for (j in 0 until diArray.length()) declaredInterestsList.add(diArray.getString(j))
        }

        val membersList = mutableListOf<StudyGroupMember>()
        val membersArray = obj.optJSONArray("members")
        if (membersArray != null) {
            for (j in 0 until membersArray.length()) {
                val mObj = membersArray.getJSONObject(j)
                val cList = mutableListOf<String>()
                val cArray = mObj.optJSONArray("enrolledCourses")
                if (cArray != null) {
                    for (k in 0 until cArray.length()) cList.add(cArray.getString(k))
                }
                val iList = mutableListOf<String>()
                val iArray = mObj.optJSONArray("declaredInterests")
                if (iArray != null) {
                    for (k in 0 until iArray.length()) iList.add(iArray.getString(k))
                }
                val perf = mObj.optString("performanceGpaOrTier").takeIf { it.isNotBlank() }
                membersList.add(
                    StudyGroupMember(
                        id = mObj.optString("id", UUID.randomUUID().toString()),
                        name = mObj.optString("name", "Student"),
                        email = mObj.optString("email", ""),
                        role = mObj.optString("role", "Member"),
                        enrolledCourses = cList,
                        declaredInterests = iList,
                        sharePerformance = mObj.optBoolean("sharePerformance", false),
                        performanceGpaOrTier = perf,
                        avatarColorHex = mObj.optLong("avatarColorHex", 0xFF007AFF)
                    )
                )
            }
        }

        return StudyGroup(
            id = obj.getString("id"),
            title = obj.getString("title"),
            category = obj.optString("category", "Subject"),
            targetSubjectOrExam = obj.optString("targetSubjectOrExam", "General Academic"),
            description = obj.optString("description", ""),
            declaredInterests = declaredInterestsList,
            academicPace = obj.optString("academicPace", "Balanced Study Group"),
            meetingFormat = obj.optString("meetingFormat", "In-Person (Campus Library)"),
            meetingSchedule = obj.optString("meetingSchedule", "TBD"),
            maxMembers = obj.optInt("maxMembers", 6),
            creatorEmail = obj.optString("creatorEmail", ""),
            creatorName = obj.optString("creatorName", "Campus Admin"),
            members = membersList,
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
    }

    suspend fun createStudyGroup(group: StudyGroup) = withContext(Dispatchers.IO) {
        val current = _studyGroupsFlow.value.toMutableList()
        current.add(0, group)
        _studyGroupsFlow.value = current
        saveGroupsToPrefs(current)

        // Seed initial AI welcome message in group chat
        seedInitialMessages(group.id, group.title, group.targetSubjectOrExam)
    }

    suspend fun joinStudyGroup(groupId: String, newMember: StudyGroupMember) = withContext(Dispatchers.IO) {
        val updated = _studyGroupsFlow.value.map { group ->
            if (group.id == groupId) {
                if (!group.members.any { it.email.equals(newMember.email, ignoreCase = true) }) {
                    group.copy(members = group.members + newMember)
                } else group
            } else group
        }
        _studyGroupsFlow.value = updated
        saveGroupsToPrefs(updated)

        // Post join notice in chat
        sendChatMessage(
            StudyGroupChatMessage(
                groupId = groupId,
                senderEmail = "system@campusflow.ai",
                senderName = "CampusFlow System",
                messageText = "${newMember.name} joined the study group! 🚀",
                isAiAssistant = true
            )
        )
    }

    suspend fun leaveStudyGroup(groupId: String, userEmail: String) = withContext(Dispatchers.IO) {
        val updated = _studyGroupsFlow.value.map { group ->
            if (group.id == groupId) {
                group.copy(members = group.members.filterNot { it.email.equals(userEmail, ignoreCase = true) })
            } else group
        }
        _studyGroupsFlow.value = updated
        saveGroupsToPrefs(updated)
    }

    // ==========================================
    // 3. IN-APP CHAT FOR GROUP COORDINATION
    // ==========================================

    fun getGroupMessagesFlow(groupId: String): StateFlow<List<StudyGroupChatMessage>> {
        if (!_groupMessagesMap.containsKey(groupId)) {
            _groupMessagesMap[groupId] = MutableStateFlow(loadGroupMessages(groupId))
        }
        return _groupMessagesMap[groupId]!!.asStateFlow()
    }

    private fun loadGroupMessages(groupId: String): List<StudyGroupChatMessage> {
        val raw = prefs.getString("group_chat_msgs_$groupId", null)
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<StudyGroupChatMessage>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    StudyGroupChatMessage(
                        id = obj.getString("id"),
                        groupId = obj.getString("groupId"),
                        senderEmail = obj.getString("senderEmail"),
                        senderName = obj.getString("senderName"),
                        messageText = obj.getString("messageText"),
                        timestamp = obj.getLong("timestamp"),
                        isAiAssistant = obj.optBoolean("isAiAssistant", false),
                        actionTag = obj.optString("actionTag").takeIf { it.isNotBlank() },
                        actionData = obj.optString("actionData").takeIf { it.isNotBlank() }
                    )
                )
            }
            list
        } catch (e: Exception) {
            Log.e("StudyGroupRepo", "Error parsing group messages", e)
            emptyList()
        }
    }

    suspend fun sendChatMessage(message: StudyGroupChatMessage) = withContext(Dispatchers.IO) {
        val groupId = message.groupId
        val flow = _groupMessagesMap.getOrPut(groupId) {
            MutableStateFlow(loadGroupMessages(groupId))
        }
        val current = flow.value.toMutableList()
        current.add(message)
        flow.value = current

        // Persist
        try {
            val array = JSONArray()
            current.forEach { m ->
                val obj = JSONObject()
                obj.put("id", m.id)
                obj.put("groupId", m.groupId)
                obj.put("senderEmail", m.senderEmail)
                obj.put("senderName", m.senderName)
                obj.put("messageText", m.messageText)
                obj.put("timestamp", m.timestamp)
                obj.put("isAiAssistant", m.isAiAssistant)
                obj.put("actionTag", m.actionTag ?: "")
                obj.put("actionData", m.actionData ?: "")
                array.put(obj)
            }
            prefs.edit().putString("group_chat_msgs_$groupId", array.toString()).apply()
        } catch (e: Exception) {
            Log.e("StudyGroupRepo", "Error saving group messages", e)
        }
    }

    // ==========================================
    // 4. AI STUDY GROUP MEMBER SUGGESTIONS
    // ==========================================

    /**
     * AI-driven matching algorithm that considers:
     * 1. Overlapping courses (e.g. taking the group's subject or similar courses)
     * 2. Academic performance ONLY IF opted in to share (ensures privacy compliance)
     * 3. Declared study interests (e.g. past exams, problem sets, flashcards)
     */
    suspend fun generateAiMemberSuggestions(
        group: StudyGroup,
        userEnrolledCourses: List<String>,
        userPreference: UserStudyPreference
    ): List<StudyGroupAiSuggestion> = withContext(Dispatchers.Default) {
        val existingMemberEmails = group.members.map { it.email.lowercase() }.toSet()
        val targetSubject = group.targetSubjectOrExam.lowercase()
        val targetInterests = group.declaredInterests.map { it.lowercase() }

        val suggestions = mutableListOf<StudyGroupAiSuggestion>()

        campusPeerPool.filterNot { existingMemberEmails.contains(it.email.lowercase()) }.forEach { candidate ->
            val candidateCourses = candidate.enrolledCourses.map { it.lowercase() }
            val candidateInterests = candidate.declaredInterests.map { it.lowercase() }

            // 1. Overlapping courses check
            val hasExactCourse = candidateCourses.any { it.contains(targetSubject) || targetSubject.contains(it) }
            val sharedUserCourses = candidate.enrolledCourses.filter { c ->
                userEnrolledCourses.any { u -> u.equals(c, ignoreCase = true) || u.contains(c, ignoreCase = true) || c.contains(u, ignoreCase = true) }
            }
            val courseOverlapList = mutableListOf<String>()
            if (hasExactCourse) {
                courseOverlapList.add(group.targetSubjectOrExam)
            }
            courseOverlapList.addAll(sharedUserCourses.filterNot { it.equals(group.targetSubjectOrExam, ignoreCase = true) })

            // 2. Declared study interests overlap
            val sharedInterestsList = candidate.declaredInterests.filter { candInt ->
                targetInterests.any { it.contains(candInt.lowercase()) || candInt.lowercase().contains(it) } ||
                userPreference.declaredStudyInterests.any { it.equals(candInt, ignoreCase = true) }
            }

            // 3. Academic performance matching (CRITICAL: Respect opt-in on BOTH sides)
            val bothOptedIn = userPreference.optInShareAcademicPerformance && candidate.sharePerformance
            val performanceSummary: String
            val performanceBonus: Int

            if (bothOptedIn) {
                // Compatible academic performance evaluation
                val candTier = candidate.performanceGpaOrTier ?: "Good Standing"
                val userTier = userPreference.academicPerformanceGrade
                performanceSummary = "Verified Synergy: Both opted in ($candTier ↔ $userTier)"
                performanceBonus = 25
            } else if (!userPreference.optInShareAcademicPerformance && !candidate.sharePerformance) {
                performanceSummary = "Privacy Shield Active • Performance hidden by both parties (Course & Interest match only)"
                performanceBonus = 10
            } else if (!userPreference.optInShareAcademicPerformance) {
                performanceSummary = "Your Performance Private • Matching exclusively on courses & declared interests"
                performanceBonus = 10
            } else {
                performanceSummary = "Peer Performance Private • Student opted out of grade sharing"
                performanceBonus = 10
            }

            // Calculate Base Match Score
            var score = 45 // Base score
            if (hasExactCourse) score += 25
            if (courseOverlapList.size > 1) score += 10
            if (sharedInterestsList.isNotEmpty()) score += minOf(20, sharedInterestsList.size * 8)
            score += performanceBonus

            val finalScore = score.coerceIn(55, 98)

            // Generate contextual AI rationale
            val rationale = buildString {
                if (hasExactCourse) {
                    append("Currently enrolled in ${group.targetSubjectOrExam}. ")
                } else if (courseOverlapList.isNotEmpty()) {
                    append("Shares core background in ${courseOverlapList.first()}. ")
                }

                if (sharedInterestsList.isNotEmpty()) {
                    append("Both prioritize ${sharedInterestsList.take(2).joinToString(" & ")} for study sessions. ")
                }

                if (bothOptedIn) {
                    append("Strong academic alignment: complements your target pace of ${group.academicPace}.")
                } else {
                    append("High synergy match based on course schedule and collaborative study habits.")
                }
            }

            suggestions.add(
                StudyGroupAiSuggestion(
                    candidate = candidate,
                    matchPercentage = finalScore,
                    overlappingCourses = courseOverlapList.distinct(),
                    sharedInterests = sharedInterestsList.distinct(),
                    performanceMatchSummary = performanceSummary,
                    aiRationale = rationale,
                    isInvited = false
                )
            )
        }

        // Sort highest match first
        suggestions.sortedByDescending { it.matchPercentage }
    }

    // ==========================================
    // 5. SEEDING INITIAL MOCK DATA
    // ==========================================

    private fun generateInitialStudyGroups(): List<StudyGroup> {
        return listOf(
            StudyGroup(
                id = "group_algo_prep",
                title = "Algorithms & Data Structures Prep Squad",
                category = "Subject",
                targetSubjectOrExam = "Algorithms & Data Structures",
                description = "Focused weekly problem-solving circles, LeetCode style drills, and past paper reviews for CS majors.",
                declaredInterests = listOf("Problem Sets", "Past Exam Cramming", "Mock Coding Interviews"),
                academicPace = "High Mastery / Honors",
                meetingFormat = "Campus Library (Room 3B)",
                meetingSchedule = "Wednesdays & Fridays 5:00 PM",
                maxMembers = 6,
                creatorEmail = "alex.chen@campus.edu",
                creatorName = "Alex Chen",
                members = listOf(
                    StudyGroupMember(
                        id = "peer_alex_chen",
                        name = "Alex Chen",
                        email = "alex.chen@campus.edu",
                        role = "Creator",
                        enrolledCourses = listOf("Algorithms & Data Structures", "Calculus II"),
                        declaredInterests = listOf("Problem Sets", "Past Exam Cramming"),
                        sharePerformance = true,
                        performanceGpaOrTier = "3.92 GPA (Top Honors)",
                        avatarColorHex = 0xFF4F46E5
                    ),
                    StudyGroupMember(
                        id = "peer_jordan_lee",
                        name = "Jordan Lee",
                        email = "jordan.lee@campus.edu",
                        role = "Member",
                        enrolledCourses = listOf("Algorithms & Data Structures", "Database Systems"),
                        declaredInterests = listOf("Step-by-Step Problem Solving"),
                        sharePerformance = false,
                        performanceGpaOrTier = null,
                        avatarColorHex = 0xFFF59E0B
                    )
                )
            ),
            StudyGroup(
                id = "group_calc_midterm",
                title = "Calculus II Midterm Exam Crunch",
                category = "Exam Preparation",
                targetSubjectOrExam = "Calculus II Final Exam",
                description = "Mastering integration techniques, series convergence tests, and vector calculus prior to the upcoming exam.",
                declaredInterests = listOf("Past Exam Cramming", "Formula Derivations", "Active Recall & Quizzes"),
                academicPace = "Concept Mastery & Fundamentals",
                meetingFormat = "Virtual (Discord / Meet)",
                meetingSchedule = "Tuesdays & Thursdays 7:30 PM",
                maxMembers = 8,
                creatorEmail = "maya.patel@campus.edu",
                creatorName = "Maya Patel",
                members = listOf(
                    StudyGroupMember(
                        id = "peer_maya_patel",
                        name = "Maya Patel",
                        email = "maya.patel@campus.edu",
                        role = "Creator",
                        enrolledCourses = listOf("Calculus II", "Linear Algebra"),
                        declaredInterests = listOf("Concept Discussions", "Past Exam Cramming"),
                        sharePerformance = true,
                        performanceGpaOrTier = "3.88 GPA (Dean's List)",
                        avatarColorHex = 0xFF10B981
                    )
                )
            ),
            StudyGroup(
                id = "group_os_systems",
                title = "Operating Systems & Concurrency Circle",
                category = "Subject",
                targetSubjectOrExam = "Operating Systems",
                description = "Deep dive into thread synchronization, virtual memory paging, and kernel scheduling algorithms.",
                declaredInterests = listOf("Step-by-Step Problem Solving", "Coding Practice", "Theoretical Deep Dives"),
                academicPace = "Balanced Study Group",
                meetingFormat = "Hybrid (Library Lab + Discord)",
                meetingSchedule = "Mondays 4:00 PM",
                maxMembers = 5,
                creatorEmail = "elena.r@campus.edu",
                creatorName = "Elena Rostova",
                members = listOf(
                    StudyGroupMember(
                        id = "peer_elena_rostova",
                        name = "Elena Rostova",
                        email = "elena.r@campus.edu",
                        role = "Creator",
                        enrolledCourses = listOf("Operating Systems", "Artificial Intelligence"),
                        declaredInterests = listOf("Coding Practice", "Theoretical Deep Dives"),
                        sharePerformance = true,
                        performanceGpaOrTier = "3.95 GPA",
                        avatarColorHex = 0xFF8B5CF6
                    ),
                    StudyGroupMember(
                        id = "peer_marcus_vance",
                        name = "Marcus Vance",
                        email = "marcus.vance@campus.edu",
                        role = "Member",
                        enrolledCourses = listOf("Operating Systems", "Database Systems"),
                        declaredInterests = listOf("Past Exam Cramming"),
                        sharePerformance = true,
                        performanceGpaOrTier = "3.60 GPA",
                        avatarColorHex = 0xFF14B8A6
                    )
                )
            )
        )
    }

    private fun seedInitialMessages(groupId: String, groupTitle: String, subject: String) {
        val initialMsgs = listOf(
            StudyGroupChatMessage(
                groupId = groupId,
                senderEmail = "ai_study_assistant@campusflow.ai",
                senderName = "CampusFlow Study AI",
                messageText = "Welcome to $groupTitle! 🎓 Use this in-app group chat to coordinate study sessions, share practice questions, and plan agendas.",
                isAiAssistant = true
            ),
            StudyGroupChatMessage(
                groupId = groupId,
                senderEmail = "peer_alex_chen@campus.edu",
                senderName = "Alex Chen",
                messageText = "Hey everyone! Let's conquer $subject this semester. Who has already started working on the latest problem set?",
                isAiAssistant = false
            ),
            StudyGroupChatMessage(
                groupId = groupId,
                senderEmail = "ai_study_assistant@campusflow.ai",
                senderName = "CampusFlow Study AI",
                messageText = "📅 Study Session Proposed: In-person session scheduled at Campus Library Room 3B this Wednesday at 5:00 PM.",
                isAiAssistant = true,
                actionTag = "SCHEDULE_MEET",
                actionData = "Library Room 3B • Wednesday 5:00 PM"
            )
        )

        val flow = _groupMessagesMap.getOrPut(groupId) { MutableStateFlow(initialMsgs) }
        flow.value = initialMsgs

        try {
            val array = JSONArray()
            initialMsgs.forEach { m ->
                val obj = JSONObject()
                obj.put("id", m.id)
                obj.put("groupId", m.groupId)
                obj.put("senderEmail", m.senderEmail)
                obj.put("senderName", m.senderName)
                obj.put("messageText", m.messageText)
                obj.put("timestamp", m.timestamp)
                obj.put("isAiAssistant", m.isAiAssistant)
                obj.put("actionTag", m.actionTag ?: "")
                obj.put("actionData", m.actionData ?: "")
                array.put(obj)
            }
            prefs.edit().putString("group_chat_msgs_$groupId", array.toString()).apply()
        } catch (e: Exception) {
            Log.e("StudyGroupRepo", "Error saving initial messages", e)
        }
    }
}
