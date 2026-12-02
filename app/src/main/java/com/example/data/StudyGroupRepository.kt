package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.UUID

class StudyGroupRepository(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("campusflow_study_groups_prefs", Context.MODE_PRIVATE)

    private val _studyGroupsFlow = MutableStateFlow<List<StudyGroup>>(emptyList())
    val studyGroupsFlow: StateFlow<List<StudyGroup>> = _studyGroupsFlow.asStateFlow()

    private val _groupMessagesMap = mutableMapOf<String, MutableStateFlow<List<StudyGroupChatMessage>>>()

    private val _userPreferencesFlow = MutableStateFlow(loadUserPreference())
    val userPreferencesFlow: StateFlow<UserStudyPreference> = _userPreferencesFlow.asStateFlow()

    // Primary Cloud Firestore reference for authentic, real-time study groups & chats
    private val firestore: FirebaseFirestore? = try {
        FirebaseFirestore.getInstance()
    } catch (e: Exception) {
        null
    }
    private val groupsCollection = firestore?.collection("study_groups")
    private val usersCollection = firestore?.collection("users")

    // Optional RTDB references for backwards-compatible sync
    private val rtdb: FirebaseDatabase? = try {
        FirebaseDatabase.getInstance()
    } catch (e: Exception) {
        null
    }
    private val groupsRef = rtdb?.reference?.child("groups")
    private val groupInvitesRef = rtdb?.reference?.child("groupInvites")
    private val userGroupsRef = rtdb?.reference?.child("userGroups")

    fun generateInviteToken(): String {
        val allowedChars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        val random = SecureRandom()
        return (1..6)
            .map { allowedChars[random.nextInt(allowedChars.length)] }
            .joinToString("")
    }

    init {
        loadStudyGroupsFromPrefs()
        attachFirestoreGroupsListener()
    }

    // ==========================================
    // 1. REAL-TIME FIRESTORE GROUPS SYNC
    // ==========================================

    private fun attachFirestoreGroupsListener() {
        groupsCollection?.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w("StudyGroupRepo", "Firestore study groups listener error: ${error.message}")
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val remoteGroups = snapshot.documents.mapNotNull { doc ->
                    parseGroupFromDoc(doc)
                }
                // Apply the complete server snapshot, including an intentionally empty list.
                // This keeps the cached group list aligned with the signed-in account's cloud data.
                _studyGroupsFlow.value = remoteGroups.sortedByDescending { it.createdAt }
                saveGroupsToPrefs(remoteGroups)
            }
        }
    }

    private fun loadStudyGroupsFromPrefs() {
        val json = prefs.getString("study_groups_list_json", null)
        if (!json.isNullOrBlank()) {
            try {
                val array = JSONArray(json)
                val list = mutableListOf<StudyGroup>()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    list.add(parseGroupJson(obj))
                }
                _studyGroupsFlow.value = list
            } catch (e: Exception) {
                Log.e("StudyGroupRepo", "Failed to parse cached study groups", e)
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
                obj.put("creatorId", group.creatorId)
                obj.put("createdAt", group.createdAt)
                obj.put("inviteToken", group.inviteToken)
                obj.put("image", group.image)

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

    private fun groupToMap(group: StudyGroup): Map<String, Any> {
        val membersList = group.members.map { m ->
            mapOf(
                "id" to m.id,
                "name" to m.name,
                "email" to m.email,
                "role" to m.role,
                "enrolledCourses" to m.enrolledCourses,
                "declaredInterests" to m.declaredInterests,
                "sharePerformance" to m.sharePerformance,
                "performanceGpaOrTier" to (m.performanceGpaOrTier ?: ""),
                "avatarColorHex" to m.avatarColorHex
            )
        }
        return mapOf(
            "id" to group.id,
            "title" to group.title,
            "category" to group.category,
            "targetSubjectOrExam" to group.targetSubjectOrExam,
            "description" to group.description,
            "declaredInterests" to group.declaredInterests,
            "academicPace" to group.academicPace,
            "meetingFormat" to group.meetingFormat,
            "meetingSchedule" to group.meetingSchedule,
            "maxMembers" to group.maxMembers,
            "creatorEmail" to group.creatorEmail,
            "creatorName" to group.creatorName,
            "creatorId" to group.creatorId,
            "createdAt" to group.createdAt,
            "inviteToken" to group.inviteToken,
            "image" to group.image,
            "members" to membersList,
            "memberCount" to group.members.size.coerceAtLeast(1)
        )
    }

    private fun parseGroupFromDoc(doc: DocumentSnapshot): StudyGroup? {
        return try {
            val id = doc.getString("id") ?: doc.id
            val title = doc.getString("title") ?: return null
            val category = doc.getString("category") ?: "Subject"
            val targetSubjectOrExam = doc.getString("targetSubjectOrExam") ?: ""
            val description = doc.getString("description") ?: ""
            @Suppress("UNCHECKED_CAST")
            val declaredInterests = (doc.get("declaredInterests") as? List<String>) ?: emptyList()
            val academicPace = doc.getString("academicPace") ?: "Balanced Study Group"
            val meetingFormat = doc.getString("meetingFormat") ?: "In-Person (Campus Library)"
            val meetingSchedule = doc.getString("meetingSchedule") ?: "TBD"
            val maxMembers = (doc.getLong("maxMembers") ?: 10L).toInt()
            val creatorEmail = doc.getString("creatorEmail") ?: ""
            val creatorName = doc.getString("creatorName") ?: "Campus Student"
            val creatorId = doc.getString("creatorId") ?: ""
            val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
            val inviteToken = doc.getString("inviteToken") ?: ""
            val image = doc.getString("image") ?: "📚"

            val rawMembers = doc.get("members") as? List<Map<String, Any>>
            val membersList = rawMembers?.mapNotNull { mMap ->
                try {
                    @Suppress("UNCHECKED_CAST")
                    val enrolled = (mMap["enrolledCourses"] as? List<String>) ?: emptyList()
                    @Suppress("UNCHECKED_CAST")
                    val interests = (mMap["declaredInterests"] as? List<String>) ?: emptyList()
                    StudyGroupMember(
                        id = mMap["id"] as? String ?: UUID.randomUUID().toString(),
                        name = mMap["name"] as? String ?: "Student",
                        email = mMap["email"] as? String ?: "",
                        role = mMap["role"] as? String ?: "Member",
                        enrolledCourses = enrolled,
                        declaredInterests = interests,
                        sharePerformance = mMap["sharePerformance"] as? Boolean ?: false,
                        performanceGpaOrTier = (mMap["performanceGpaOrTier"] as? String)?.takeIf { it.isNotBlank() },
                        avatarColorHex = (mMap["avatarColorHex"] as? Number)?.toLong() ?: 0xFF007AFF
                    )
                } catch (e: Exception) {
                    null
                }
            } ?: emptyList()

            StudyGroup(
                id = id,
                title = title,
                category = category,
                targetSubjectOrExam = targetSubjectOrExam,
                description = description,
                declaredInterests = declaredInterests,
                academicPace = academicPace,
                meetingFormat = meetingFormat,
                meetingSchedule = meetingSchedule,
                maxMembers = maxMembers,
                creatorId = creatorId,
                creatorEmail = creatorEmail,
                creatorName = creatorName,
                members = membersList,
                createdAt = createdAt,
                inviteToken = inviteToken,
                image = image
            )
        } catch (e: Exception) {
            Log.e("StudyGroupRepo", "Error parsing group doc", e)
            null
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
            maxMembers = obj.optInt("maxMembers", 10),
            creatorId = obj.optString("creatorId", ""),
            creatorEmail = obj.optString("creatorEmail", ""),
            creatorName = obj.optString("creatorName", "Student"),
            members = membersList,
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            inviteToken = obj.optString("inviteToken", ""),
            image = obj.optString("image", "📚")
        )
    }

    suspend fun createStudyGroup(group: StudyGroup) = withContext(Dispatchers.IO) {
        val inviteToken = if (group.inviteToken.isNotBlank()) group.inviteToken else generateInviteToken()
        val enriched = group.copy(inviteToken = inviteToken)

        val current = _studyGroupsFlow.value.toMutableList()
        current.removeAll { it.id == enriched.id }
        current.add(0, enriched)
        _studyGroupsFlow.value = current
        saveGroupsToPrefs(current)

        // Sync to Cloud Firestore
        try {
            val groupData = groupToMap(enriched)
            groupsCollection?.document(enriched.id)?.set(groupData)?.await()
        } catch (e: Exception) {
            Log.e("StudyGroupRepo", "Failed to sync created group to Firestore", e)
        }

        // Post an authentic initial welcome announcement in chat
        seedInitialMessages(enriched.id, enriched.title, enriched.targetSubjectOrExam)
    }

    suspend fun joinStudyGroup(groupId: String, newMember: StudyGroupMember) = withContext(Dispatchers.IO) {
        val existingGroup = _studyGroupsFlow.value.find { it.id == groupId }
        if (existingGroup != null && existingGroup.isMember(newMember.email)) {
            return@withContext
        }

        val updated = _studyGroupsFlow.value.map { group ->
            if (group.id == groupId) {
                if (!group.members.any { it.email.equals(newMember.email, ignoreCase = true) }) {
                    group.copy(members = group.members + newMember)
                } else group
            } else group
        }
        _studyGroupsFlow.value = updated
        saveGroupsToPrefs(updated)

        // Sync to Cloud Firestore
        try {
            val target = updated.find { it.id == groupId }
            if (target != null) {
                val groupData = groupToMap(target)
                groupsCollection?.document(groupId)?.set(groupData)?.await()
            }
        } catch (e: Exception) {
            Log.e("StudyGroupRepo", "Failed to sync join to Firestore", e)
        }

        // Post authentic join announcement in chat
        sendChatMessage(
            StudyGroupChatMessage(
                groupId = groupId,
                senderEmail = "system@campusflow.ai",
                senderName = "Study Group Hub",
                messageText = "👋 ${newMember.name} joined the study group.",
                isAiAssistant = false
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

        try {
            val target = updated.find { it.id == groupId }
            if (target != null) {
                val groupData = groupToMap(target)
                groupsCollection?.document(groupId)?.set(groupData)?.await()
            }
        } catch (e: Exception) {
            Log.e("StudyGroupRepo", "Failed to sync leave to Firestore", e)
        }
    }

    suspend fun resolveInviteToken(token: String): Result<StudyGroup> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanToken = token.trim().uppercase()
            // First check memory/prefs
            val localMatch = _studyGroupsFlow.value.find { it.inviteToken.equals(cleanToken, ignoreCase = true) }
            if (localMatch != null) return@runCatching localMatch

            // Query Firestore
            val querySnapshot = groupsCollection?.whereEqualTo("inviteToken", cleanToken)?.get()?.await()
            if (querySnapshot != null && !querySnapshot.isEmpty) {
                val doc = querySnapshot.documents.first()
                val parsed = parseGroupFromDoc(doc)
                if (parsed != null) return@runCatching parsed
            }

            throw IllegalArgumentException("Invalid invite link. The study group code was not found.")
        }
    }

    suspend fun searchCampusUsers(query: String, currentUserId: String = ""): List<CampusUserSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val result = mutableListOf<CampusUserSummary>()
            val q = query.trim().lowercase()

            val snapshot = usersCollection?.get()?.await()
            if (snapshot != null) {
                for (doc in snapshot.documents) {
                    val uid = doc.id
                    if (uid.isNotBlank() && uid == currentUserId) continue

                    val name = doc.getString("name")
                        ?: doc.getString("displayName")
                        ?: doc.getString("email")?.substringBefore("@")
                        ?: "Campus Student"
                    val email = doc.getString("email")
                        ?: doc.getString("linkedGmail")
                        ?: ""

                    val matches = q.isBlank() || name.lowercase().contains(q) || email.lowercase().contains(q)
                    if (matches && (name.isNotBlank() || email.isNotBlank())) {
                        val colorHex = when (Math.abs(uid.hashCode() % 5)) {
                            0 -> 0xFF007AFF
                            1 -> 0xFF34C759
                            2 -> 0xFFAF52DE
                            3 -> 0xFFFF9500
                            else -> 0xFFFF2D55
                        }
                        result.add(CampusUserSummary(uid = uid, name = name, email = email, avatarColorHex = colorHex))
                    }
                }
            }
            result.take(20)
        }.getOrElse { emptyList() }
    }

    // ==========================================
    // 2. REAL-TIME CHAT FOR STUDY GROUPS
    // ==========================================

    fun getGroupMessagesFlow(groupId: String): StateFlow<List<StudyGroupChatMessage>> {
        if (!_groupMessagesMap.containsKey(groupId)) {
            val initial = loadGroupMessages(groupId)
            val flow = MutableStateFlow(initial)
            _groupMessagesMap[groupId] = flow

            // Attach Firestore real-time listener for this group's messages
            groupsCollection?.document(groupId)?.collection("messages")
                ?.orderBy("timestamp", Query.Direction.ASCENDING)
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w("StudyGroupRepo", "Firestore messages listener error for $groupId: ${error.message}")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val msgs = snapshot.documents.mapNotNull { doc ->
                            parseMessageFromDoc(doc)
                        }
                        if (msgs.isNotEmpty()) {
                            flow.value = msgs
                            saveMessagesToPrefs(groupId, msgs)
                        }
                    }
                }
        }
        return _groupMessagesMap[groupId]!!.asStateFlow()
    }

    private fun parseMessageFromDoc(doc: DocumentSnapshot): StudyGroupChatMessage? {
        return try {
            val id = doc.getString("id") ?: doc.id
            val groupId = doc.getString("groupId") ?: return null
            val senderEmail = doc.getString("senderEmail") ?: ""
            val senderName = doc.getString("senderName") ?: "Student"
            val messageText = doc.getString("messageText") ?: ""
            val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
            val isAiAssistant = doc.getBoolean("isAiAssistant") ?: false
            val actionTag = doc.getString("actionTag")?.takeIf { it.isNotBlank() }
            val actionData = doc.getString("actionData")?.takeIf { it.isNotBlank() }

            StudyGroupChatMessage(
                id = id,
                groupId = groupId,
                senderEmail = senderEmail,
                senderName = senderName,
                messageText = messageText,
                timestamp = timestamp,
                isAiAssistant = isAiAssistant,
                actionTag = actionTag,
                actionData = actionData
            )
        } catch (e: Exception) {
            Log.e("StudyGroupRepo", "Error parsing message doc", e)
            null
        }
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

    private fun saveMessagesToPrefs(groupId: String, msgs: List<StudyGroupChatMessage>) {
        try {
            val array = JSONArray()
            msgs.forEach { m ->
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
            Log.e("StudyGroupRepo", "Error saving messages to prefs", e)
        }
    }

    suspend fun sendChatMessage(message: StudyGroupChatMessage) = withContext(Dispatchers.IO) {
        val groupId = message.groupId
        val flow = _groupMessagesMap.getOrPut(groupId) {
            MutableStateFlow(loadGroupMessages(groupId))
        }
        val current = flow.value.toMutableList()
        if (!current.any { it.id == message.id }) {
            current.add(message)
            flow.value = current
        }

        // Cache locally for instantaneous offline availability
        saveMessagesToPrefs(groupId, current)

        // Persist to Cloud Firestore real-time collection
        try {
            val msgData = mapOf(
                "id" to message.id,
                "groupId" to message.groupId,
                "senderEmail" to message.senderEmail,
                "senderName" to message.senderName,
                "messageText" to message.messageText,
                "timestamp" to message.timestamp,
                "isAiAssistant" to message.isAiAssistant,
                "actionTag" to (message.actionTag ?: ""),
                "actionData" to (message.actionData ?: "")
            )
            groupsCollection?.document(groupId)?.collection("messages")?.document(message.id)?.set(msgData)?.await()
        } catch (e: Exception) {
            Log.e("StudyGroupRepo", "Error saving message to Firestore", e)
        }
    }

    private fun seedInitialMessages(groupId: String, groupTitle: String, subject: String) {
        val initialMsgs = listOf(
            StudyGroupChatMessage(
                groupId = groupId,
                senderEmail = "system@campusflow.ai",
                senderName = "CampusFlow Study Hub",
                messageText = "Welcome to $groupTitle! 🎓 This is your group chat for $subject. Use this chat to coordinate study sessions, share problem sets, and prepare for exams.",
                isAiAssistant = true
            )
        )

        val flow = _groupMessagesMap.getOrPut(groupId) { MutableStateFlow(initialMsgs) }
        flow.value = initialMsgs
        saveMessagesToPrefs(groupId, initialMsgs)

        // Save to Firestore
        initialMsgs.forEach { msg ->
            try {
                val msgData = mapOf(
                    "id" to msg.id,
                    "groupId" to msg.groupId,
                    "senderEmail" to msg.senderEmail,
                    "senderName" to msg.senderName,
                    "messageText" to msg.messageText,
                    "timestamp" to msg.timestamp,
                    "isAiAssistant" to msg.isAiAssistant,
                    "actionTag" to (msg.actionTag ?: ""),
                    "actionData" to (msg.actionData ?: "")
                )
                groupsCollection?.document(groupId)?.collection("messages")?.document(msg.id)?.set(msgData)
            } catch (e: Exception) {
                Log.e("StudyGroupRepo", "Error setting initial message in Firestore", e)
            }
        }
    }

    // ==========================================
    // 3. AI STUDY GROUP MEMBER SUGGESTIONS
    // ==========================================

    suspend fun generateAiMemberSuggestions(
        group: StudyGroup,
        userEnrolledCourses: List<String>,
        userPreference: UserStudyPreference
    ): List<StudyGroupAiSuggestion> = withContext(Dispatchers.Default) {
        val existingMemberEmails = group.members.map { it.email.lowercase() }.toSet()
        val targetSubject = group.targetSubjectOrExam.lowercase()
        val targetInterests = group.declaredInterests.map { it.lowercase() }

        // Fetch real registered campus users from Firestore or memory
        val registeredUsers = runCatching {
            usersCollection?.get()?.await()?.documents?.mapNotNull { doc ->
                val email = doc.getString("email") ?: ""
                val name = doc.getString("name") ?: doc.getString("displayName") ?: email.substringBefore("@")
                if (email.isNotBlank()) {
                    StudyGroupMember(
                        id = doc.id,
                        name = name,
                        email = email,
                        role = "Member",
                        enrolledCourses = listOf(group.targetSubjectOrExam),
                        declaredInterests = userPreference.declaredStudyInterests,
                        sharePerformance = false,
                        performanceGpaOrTier = null
                    )
                } else null
            }
        }.getOrNull() ?: emptyList()

        val suggestions = mutableListOf<StudyGroupAiSuggestion>()

        registeredUsers.filterNot { existingMemberEmails.contains(it.email.lowercase()) }.forEach { candidate ->
            val candidateCourses = candidate.enrolledCourses.map { it.lowercase() }
            val candidateInterests = candidate.declaredInterests.map { it.lowercase() }

            val courseOverlap = candidateCourses.filter { c ->
                c.contains(targetSubject) || targetSubject.contains(c) || userEnrolledCourses.any { it.lowercase().contains(c) }
            }

            val interestOverlap = candidateInterests.filter { i ->
                targetInterests.any { it.contains(i) || i.contains(it) }
            }

            var score = 40
            if (courseOverlap.isNotEmpty()) score += 35
            if (interestOverlap.isNotEmpty()) score += 15
            if (group.academicPace == "High Mastery / Honors") score += 10

            val matchPercent = score.coerceIn(50, 98)

            suggestions.add(
                StudyGroupAiSuggestion(
                    candidate = candidate,
                    matchPercentage = matchPercent,
                    overlappingCourses = courseOverlap.ifEmpty { listOf(group.targetSubjectOrExam) },
                    sharedInterests = interestOverlap.ifEmpty { listOf("Group Discussions") },
                    performanceMatchSummary = "Active Campus Student",
                    aiRationale = "Enrolled in similar courses and aligned with ${group.academicPace} pace."
                )
            )
        }

        suggestions.sortedByDescending { it.matchPercentage }
    }

    // ==========================================
    // 4. USER STUDY PREFERENCES
    // ==========================================

    private fun loadUserPreference(): UserStudyPreference {
        return UserStudyPreference(
            optInShareAcademicPerformance = prefs.getBoolean("user_study_opt_in_perf", false),
            academicPerformanceGrade = prefs.getString("user_study_perf_grade", "3.8 GPA (Dean's List)") ?: "3.8 GPA",
            declaredStudyInterests = prefs.getStringSet("user_study_interests", setOf("Past Exam Cramming", "Problem Sets", "Concept Discussions"))?.toList()
                ?: listOf("Past Exam Cramming", "Problem Sets", "Concept Discussions"),
            preferredMeetingFormat = prefs.getString("user_study_meet_fmt", "Hybrid") ?: "Hybrid",
            preferredPace = prefs.getString("user_study_pace", "Balanced Study Group") ?: "Balanced Study Group"
        )
    }

    suspend fun updatePreferences(pref: UserStudyPreference) = withContext(Dispatchers.IO) {
        _userPreferencesFlow.value = pref
        prefs.edit()
            .putBoolean("user_study_opt_in_perf", pref.optInShareAcademicPerformance)
            .putString("user_study_perf_grade", pref.academicPerformanceGrade)
            .putStringSet("user_study_interests", pref.declaredStudyInterests.toSet())
            .putString("user_study_meet_fmt", pref.preferredMeetingFormat)
            .putString("user_study_pace", pref.preferredPace)
            .apply()
    }
}
