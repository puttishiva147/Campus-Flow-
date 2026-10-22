package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CampusUserSummary
import com.example.data.StudyGroup
import com.example.data.StudyGroupMember
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import com.example.util.QrCodeGenerator
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddGroupMemberSheet(
    group: StudyGroup,
    viewModel: CampusFlowViewModel,
    onDismiss: () -> Unit,
    onShowQrCode: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<CampusUserSummary>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery) {
        isSearching = true
        searchResults = viewModel.searchCampusUsers(searchQuery)
        isSearching = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AppleSurface,
        modifier = Modifier.testTag("add_group_member_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ApplePrimary.copy(alpha = 0.15f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                    Column {
                        Text(
                            text = "Add to ${group.title}",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleTextPrimary
                        )
                        Text(
                            text = "Invite campus students or share group link",
                            fontSize = 12.sp,
                            color = AppleTextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Actions: Share Link & Show QR
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AppleCardBg,
                    border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            QrCodeGenerator.shareInviteLink(context, group.title, group.getInviteUrl())
                        }
                        .testTag("quick_share_invite_link_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(16.dp))
                        Text("Share Link", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AppleTextPrimary)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AppleCardBg,
                    border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            onDismiss()
                            onShowQrCode()
                        }
                        .testTag("quick_show_qr_code_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.QrCode, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                        Text("Show QR", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AppleTextPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search campus students by name or email...", fontSize = 13.sp, color = AppleTextTertiary) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AppleTextTertiary) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = AppleTextTertiary)
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = AppleCardBg,
                    unfocusedContainerColor = AppleCardBg,
                    focusedBorderColor = ApplePrimary,
                    unfocusedBorderColor = AppleBorderLight,
                    focusedTextColor = AppleTextPrimary,
                    unfocusedTextColor = AppleTextPrimary
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_campus_users_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "CAMPUS STUDENTS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AppleTextTertiary,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (isSearching) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ApplePrimary, modifier = Modifier.size(28.dp))
                }
            } else if (searchResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) "No students registered yet. Share the invite link or QR code!" else "No campus students found matching \"$searchQuery\"",
                        color = AppleTextSecondary,
                        fontSize = 12.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(searchResults, key = { it.uid.ifBlank { it.email } }) { user ->
                        val isAlreadyMember = group.isMember(user.email) || group.isMember(user.uid)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AppleCardBg,
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(user.avatarColorHex),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = user.name.take(1).uppercase(),
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                        }
                                    }

                                    Column {
                                        Text(
                                            text = user.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = AppleTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = user.email,
                                            fontSize = 12.sp,
                                            color = AppleTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (isAlreadyMember) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = AppleSystemGray
                                    ) {
                                        Text(
                                            text = "Member",
                                            fontSize = 11.sp,
                                            color = AppleTextTertiary,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            val newMember = StudyGroupMember(
                                                id = user.uid,
                                                name = user.name,
                                                email = user.email,
                                                role = "Member",
                                                avatarColorHex = user.avatarColorHex
                                            )
                                            viewModel.joinStudyGroup(group.id, newMember)
                                            PremiumFeedback.triggerHaptic(context, 20)
                                            Toast.makeText(context, "${user.name} added to group!", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ApplePrimary,
                                            contentColor = Color(0xFF16161C)
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("add_user_${user.uid}_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
