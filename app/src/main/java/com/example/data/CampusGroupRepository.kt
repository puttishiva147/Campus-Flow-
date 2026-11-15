package com.example.data

import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.UUID

data class CampusUserSummary(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val avatarColorHex: Long = 0xFF007AFF
)

class CampusGroupRepository(
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    private val groupsRef = database.reference.child("groups")
    private val groupMembersRef = database.reference.child("groupMembers")
    private val groupInvitesRef = database.reference.child("groupInvites")
    private val userGroupsRef = database.reference.child("userGroups")
    private val usersRef = database.reference.child("users")

    /**
     * Generates an uppercase, URL-safe 6-character alphanumeric invite token.
     */
    fun generateInviteToken(): String {
        val allowedChars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        val random = SecureRandom()
        return (1..6)
            .map { allowedChars[random.nextInt(allowedChars.length)] }
            .joinToString("")
    }

    /**
     * Streams all groups in real-time from Firebase Realtime Database.
     */
    fun observeAllGroups(): Flow<List<CampusGroup>> = callbackFlow {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<CampusGroup>()
                for (child in snapshot.children) {
                    val group = parseGroup(child)
                    if (group != null) {
                        list.add(group)
                    }
                }
                trySend(list.sortedByDescending { it.createdAt })
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("CampusGroupRepo", "observeAllGroups cancelled: ${error.message}")
            }
        }
        groupsRef.addValueEventListener(listener)
        awaitClose { groupsRef.removeEventListener(listener) }
    }

    /**
     * Streams group members for a specific group in real time.
     */
    fun observeGroupMembers(groupId: String): Flow<List<CampusGroupMember>> = callbackFlow {
        val groupMemRef = groupMembersRef.child(groupId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val members = mutableListOf<CampusGroupMember>()
                for (child in snapshot.children) {
                    val userId = child.key ?: child.child("userId").getValue(String::class.java) ?: ""
                    val userName = child.child("userName").getValue(String::class.java)
                        ?: child.child("name").getValue(String::class.java)
                        ?: "Campus Member"
                    val userEmail = child.child("userEmail").getValue(String::class.java)
                        ?: child.child("email").getValue(String::class.java)
                        ?: ""
                    val role = child.child("role").getValue(String::class.java) ?: "Member"
                    val joinedAt = (child.child("joinedAt").value as? Number)?.toLong() ?: System.currentTimeMillis()
                    val addedBy = child.child("addedBy").getValue(String::class.java) ?: ""
                    val avatarColorHex = (child.child("avatarColorHex").value as? Number)?.toLong() ?: 0xFF007AFF

                    if (userId.isNotBlank()) {
                        members.add(
                            CampusGroupMember(
                                userId = userId,
                                userName = userName,
                                userEmail = userEmail,
                                role = role,
                                joinedAt = joinedAt,
                                addedBy = addedBy,
                                avatarColorHex = avatarColorHex
                            )
                        )
                    }
                }
                // Sort Creator first, then by joinedAt
                trySend(members.sortedWith(compareByDescending<CampusGroupMember> { it.role == "Creator" }.thenBy { it.joinedAt }))
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("CampusGroupRepo", "observeGroupMembers cancelled: ${error.message}")
            }
        }
        groupMemRef.addValueEventListener(listener)
        awaitClose { groupMemRef.removeEventListener(listener) }
    }

    /**
     * Creates a new group, stores it permanently in Firebase, adds creator as first member,
     * and generates a unique invite token.
     */
    suspend fun createGroup(
        name: String,
        description: String,
        image: String,
        creatorId: String,
        creatorName: String,
        creatorEmail: String
    ): Result<CampusGroup> = runCatching {
        val groupId = groupsRef.push().key ?: UUID.randomUUID().toString()
        val inviteToken = generateInviteToken()
        val now = System.currentTimeMillis()

        val group = CampusGroup(
            id = groupId,
            name = name.trim(),
            description = description.trim(),
            image = image.ifBlank { "📚" },
            creatorId = creatorId,
            creatorName = creatorName.ifBlank { creatorEmail.substringBefore("@") },
            creatorEmail = creatorEmail,
            createdAt = now,
            inviteToken = inviteToken,
            memberCount = 1
        )

        // 1. Save group
        groupsRef.child(groupId).setValue(group).await()

        // 2. Save creator as group member
        val creatorMember = CampusGroupMember(
            userId = creatorId,
            userName = creatorName.ifBlank { creatorEmail.substringBefore("@") },
            userEmail = creatorEmail,
            role = "Creator",
            joinedAt = now,
            addedBy = creatorId
        )
        groupMembersRef.child(groupId).child(creatorId).setValue(creatorMember).await()

        // 3. Save invite record
        val invite = CampusGroupInvite(
            inviteToken = inviteToken,
            groupId = groupId,
            groupName = name.trim(),
            createdAt = now,
            createdBy = creatorId,
            active = true
        )
        groupInvitesRef.child(inviteToken).setValue(invite).await()

        // 4. Save to user's groups index
        userGroupsRef.child(creatorId).child(groupId).setValue(true).await()

        group
    }

    /**
     * Resolves an invite token to its corresponding group.
     */
    suspend fun resolveInvite(inviteToken: String): Result<Pair<CampusGroupInvite, CampusGroup>> = runCatching {
        val tokenClean = inviteToken.trim().uppercase()
        val inviteSnap = groupInvitesRef.child(tokenClean).get().await()
        if (!inviteSnap.exists()) {
            throw IllegalArgumentException("Invalid invite link. This invite code does not exist.")
        }

        val active = inviteSnap.child("active").getValue(Boolean::class.java) ?: true
        if (!active) {
            throw IllegalStateException("This invite link has been revoked or expired.")
        }

        val groupId = inviteSnap.child("groupId").getValue(String::class.java)
            ?: throw IllegalStateException("Group identifier missing from invite.")
        val groupName = inviteSnap.child("groupName").getValue(String::class.java) ?: ""
        val createdAt = (inviteSnap.child("createdAt").value as? Number)?.toLong() ?: System.currentTimeMillis()
        val createdBy = inviteSnap.child("createdBy").getValue(String::class.java) ?: ""

        val invite = CampusGroupInvite(
            inviteToken = tokenClean,
            groupId = groupId,
            groupName = groupName,
            createdAt = createdAt,
            createdBy = createdBy,
            active = active
        )

        val groupSnap = groupsRef.child(groupId).get().await()
        if (!groupSnap.exists()) {
            throw IllegalStateException("The group associated with this invite no longer exists.")
        }

        val group = parseGroup(groupSnap) ?: throw IllegalStateException("Unable to parse group details.")
        Pair(invite, group)
    }

    /**
     * Joins a user into the group. Prevents duplicate membership.
     */
    suspend fun joinGroup(groupId: String, member: CampusGroupMember): Result<Unit> = runCatching {
        val existingMemberSnap = groupMembersRef.child(groupId).child(member.userId).get().await()
        if (existingMemberSnap.exists()) {
            // Already a member, do nothing to prevent duplicates
            return@runCatching
        }

        // Add member
        groupMembersRef.child(groupId).child(member.userId).setValue(member).await()

        // Update user's joined groups index
        userGroupsRef.child(member.userId).child(groupId).setValue(true).await()

        // Update member count
        val groupSnap = groupsRef.child(groupId).get().await()
        val currentCount = (groupSnap.child("memberCount").value as? Number)?.toInt() ?: 1
        groupsRef.child(groupId).child("memberCount").setValue(currentCount + 1).await()
    }

    /**
     * Member leaves the group.
     */
    suspend fun leaveGroup(groupId: String, userId: String): Result<Unit> = runCatching {
        // Update the member count while the caller is still a member; rules permit only
        // this single-field change for ordinary members.
        val groupSnap = groupsRef.child(groupId).get().await()
        val currentCount = (groupSnap.child("memberCount").value as? Number)?.toInt() ?: 1
        val newCount = (currentCount - 1).coerceAtLeast(0)
        groupsRef.child(groupId).child("memberCount").setValue(newCount).await()

        groupMembersRef.child(groupId).child(userId).removeValue().await()
        userGroupsRef.child(userId).child(groupId).removeValue().await()
    }

    /**
     * Deletes a group and clean up references (Creator/Admin only).
     */
    suspend fun deleteGroup(groupId: String, inviteToken: String): Result<Unit> = runCatching {
        groupsRef.child(groupId).removeValue().await()
        groupMembersRef.child(groupId).removeValue().await()
        if (inviteToken.isNotBlank()) {
            groupInvitesRef.child(inviteToken).removeValue().await()
        }
    }

    /**
     * Searches registered campus users from Firebase RTDB `users` node.
     */
    suspend fun searchCampusUsers(query: String, currentUserId: String): List<CampusUserSummary> = runCatching {
        val snapshot = usersRef.get().await()
        val users = mutableListOf<CampusUserSummary>()
        val q = query.trim().lowercase()

        for (child in snapshot.children) {
            val uid = child.key ?: ""
            if (uid == currentUserId) continue

            val name = child.child("name").getValue(String::class.java)
                ?: child.child("displayName").getValue(String::class.java)
                ?: child.child("email").getValue(String::class.java)?.substringBefore("@")
                ?: "Campus Student"
            val email = child.child("email").getValue(String::class.java)
                ?: child.child("linkedGmail").getValue(String::class.java)
                ?: ""

            val matches = q.isBlank() || name.lowercase().contains(q) || email.lowercase().contains(q)
            if (matches) {
                val colorHex = when (Math.abs(uid.hashCode() % 5)) {
                    0 -> 0xFF007AFF
                    1 -> 0xFF34C759
                    2 -> 0xFFAF52DE
                    3 -> 0xFFFF9500
                    else -> 0xFFFF2D55
                }
                users.add(CampusUserSummary(uid = uid, name = name, email = email, avatarColorHex = colorHex))
            }
        }
        users.take(20)
    }.getOrElse { emptyList() }

    private fun parseGroup(snapshot: DataSnapshot): CampusGroup? {
        val id = snapshot.key ?: snapshot.child("id").getValue(String::class.java) ?: return null
        val name = snapshot.child("name").getValue(String::class.java)
            ?: snapshot.child("title").getValue(String::class.java) ?: "Unnamed Group"
        val description = snapshot.child("description").getValue(String::class.java) ?: ""
        val image = snapshot.child("image").getValue(String::class.java) ?: "📚"
        val creatorId = snapshot.child("creatorId").getValue(String::class.java) ?: ""
        val creatorName = snapshot.child("creatorName").getValue(String::class.java) ?: ""
        val creatorEmail = snapshot.child("creatorEmail").getValue(String::class.java) ?: ""
        val createdAt = (snapshot.child("createdAt").value as? Number)?.toLong() ?: System.currentTimeMillis()
        val inviteToken = snapshot.child("inviteToken").getValue(String::class.java) ?: ""
        val memberCount = (snapshot.child("memberCount").value as? Number)?.toInt() ?: 1

        return CampusGroup(
            id = id,
            name = name,
            description = description,
            image = image,
            creatorId = creatorId,
            creatorName = creatorName,
            creatorEmail = creatorEmail,
            createdAt = createdAt,
            inviteToken = inviteToken,
            memberCount = memberCount
        )
    }
}
