package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.JoinGroupState
import com.example.data.StudyGroup
import com.example.data.StudyGroupMember
import com.example.ui.components.PremiumFeedback
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinGroupScreen(
    inviteToken: String,
    viewModel: CampusFlowViewModel,
    onNavigateToGroupChat: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onRequireAuth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val currentUserEmail by viewModel.currentUser.collectAsState()
    val currentUserName by viewModel.profileName.collectAsState()
    val userPreference by viewModel.userStudyPreference.collectAsState()
    val timetableList by viewModel.timetable.collectAsState()

    var resolveState by remember { mutableStateOf<JoinGroupState>(JoinGroupState.ResolvingInvite) }
    var resolvedGroup by remember { mutableStateOf<StudyGroup?>(null) }
    var isJoining by remember { mutableStateOf(false) }

    // Resolve invite token on launch
    LaunchedEffect(inviteToken) {
        resolveState = JoinGroupState.ResolvingInvite
        viewModel.resolveGroupInvite(inviteToken) { result ->
            result.onSuccess { group ->
                resolvedGroup = group
                val isMember = group.isMember(currentUserEmail)
                resolveState = JoinGroupState.Preview(
                    group = com.example.data.CampusGroup(
                        id = group.id,
                        name = group.title,
                        description = group.description,
                        image = group.image,
                        creatorName = group.creatorName,
                        memberCount = group.members.size
                    ),
                    isAlreadyMember = isMember
                )
            }.onFailure { error ->
                resolveState = JoinGroupState.Error(error.localizedMessage ?: "Invalid or expired invite link.")
            }
        }
    }

    Scaffold(
        containerColor = AppleBackground,
        topBar = {
            TopAppBar(
                title = { Text("Group Invitation", fontWeight = FontWeight.Bold, color = AppleTextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = ApplePrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AppleSurface)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(AppleBackground)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            when (val state = resolveState) {
                is JoinGroupState.ResolvingInvite -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(
                            color = ApplePrimary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Validating campus group invite...",
                            color = AppleTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                }

                is JoinGroupState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = AppleSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF7F1D1D)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF450A0A),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Unable to Join Group",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleTextPrimary
                            )

                            Text(
                                text = state.message,
                                fontSize = 13.sp,
                                color = AppleTextSecondary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Button(
                                onClick = onNavigateBack,
                                colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Return to Groups", color = Color(0xFF16161C), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                is JoinGroupState.Preview -> {
                    val group = resolvedGroup
                    if (group != null) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = AppleSurface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .wrapContentHeight()
                                .testTag("join_group_preview_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Group Icon
                                Surface(
                                    shape = CircleShape,
                                    color = ApplePrimary.copy(alpha = 0.15f),
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = group.image.ifBlank { "📚" },
                                            fontSize = 32.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = group.title,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AppleTextPrimary,
                                    textAlign = TextAlign.Center
                                )

                                if (group.targetSubjectOrExam.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = group.targetSubjectOrExam,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ApplePrimary
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Description
                                if (group.description.isNotBlank()) {
                                    Text(
                                        text = group.description,
                                        fontSize = 13.sp,
                                        color = AppleTextSecondary,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 18.sp
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                }

                                // Details chips
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = AppleCardBg
                                    ) {
                                        Text(
                                            text = "👥 ${group.members.size.coerceAtLeast(1)} members",
                                            fontSize = 12.sp,
                                            color = AppleTextSecondary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = AppleCardBg
                                    ) {
                                        Text(
                                            text = "👤 By ${group.creatorName}",
                                            fontSize = 12.sp,
                                            color = AppleTextSecondary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(24.dp))

                                // Auth or Member Status Handling
                                if (currentUserEmail.isNullOrBlank()) {
                                    // User not logged in
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF2E2612),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Please log in to your Campus Flow account to join this group.",
                                            fontSize = 12.sp,
                                            color = Color(0xFFFDE047),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    Button(
                                        onClick = {
                                            viewModel.setPendingInviteToken(inviteToken)
                                            onRequireAuth()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("sign_in_to_join_button")
                                    ) {
                                        Text("Sign In to Join", color = Color(0xFF16161C), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                } else if (state.isAlreadyMember) {
                                    // Already member
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF1E3A2F),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF10B981)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "You are already a member of this group!",
                                                fontSize = 12.sp,
                                                color = Color(0xFF10B981),
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    Button(
                                        onClick = { onNavigateToGroupChat(group.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("open_existing_group_button")
                                    ) {
                                        Text("Open Group Chat", color = Color(0xFF16161C), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                } else {
                                    // Logged in and can join
                                    Button(
                                        onClick = {
                                            isJoining = true
                                            val member = StudyGroupMember(
                                                id = currentUserEmail ?: "",
                                                name = currentUserName ?: currentUserEmail?.substringBefore("@") ?: "Student",
                                                email = currentUserEmail ?: "",
                                                role = "Member",
                                                enrolledCourses = timetableList.map { it.subject }.distinct(),
                                                declaredInterests = userPreference.declaredStudyInterests,
                                                sharePerformance = userPreference.optInShareAcademicPerformance,
                                                performanceGpaOrTier = if (userPreference.optInShareAcademicPerformance) userPreference.academicPerformanceGrade else null
                                            )
                                            viewModel.joinStudyGroup(group.id, member)
                                            PremiumFeedback.triggerHaptic(context, 30)
                                            Toast.makeText(context, "Successfully joined ${group.title}!", Toast.LENGTH_SHORT).show()
                                            onNavigateToGroupChat(group.id)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary),
                                        shape = RoundedCornerShape(12.dp),
                                        enabled = !isJoining,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("join_group_cta_button")
                                    ) {
                                        if (isJoining) {
                                            CircularProgressIndicator(
                                                color = Color(0xFF16161C),
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else {
                                            Icon(Icons.Default.GroupAdd, contentDescription = null, tint = Color(0xFF16161C))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Join Group", color = Color(0xFF16161C), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {}
            }
        }
    }
}
