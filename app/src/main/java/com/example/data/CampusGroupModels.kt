package com.example.data

import androidx.compose.ui.graphics.Color

data class CampusGroup(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val image: String = "📚", // Default emoji icon or image URL
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorEmail: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val inviteToken: String = "",
    val memberCount: Int = 1
) {
    fun getInviteUrl(): String = "https://campusflow.app/join/group/$inviteToken"
}

data class CampusGroupMember(
    val userId: String = "",
    val userName: String = "Campus Member",
    val userEmail: String = "",
    val role: String = "Member", // "Creator" or "Member"
    val joinedAt: Long = System.currentTimeMillis(),
    val addedBy: String = "",
    val avatarColorHex: Long = 0xFF007AFF
)

data class CampusGroupInvite(
    val inviteToken: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val createdBy: String = "",
    val active: Boolean = true
)

sealed class JoinGroupState {
    object Idle : JoinGroupState()
    object ResolvingInvite : JoinGroupState()
    data class Preview(val group: CampusGroup, val isAlreadyMember: Boolean) : JoinGroupState()
    object Joining : JoinGroupState()
    data class Success(val group: CampusGroup) : JoinGroupState()
    data class Error(val message: String) : JoinGroupState()
}
