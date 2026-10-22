package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.example.data.StudyGroup
import com.example.data.StudyGroupChatMessage
import com.example.data.StudyGroupMember
import com.example.ui.components.AddGroupMemberSheet
import com.example.ui.components.GroupQrCodeDialog
import com.example.ui.components.PremiumFeedback
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyGroupChatScreen(
    groupId: String,
    viewModel: CampusFlowViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val studyGroups by viewModel.studyGroups.collectAsState()
    val group = studyGroups.find { it.id == groupId }

    val groupMessages by viewModel.getGroupMessages(groupId).collectAsState()
    val currentUserEmail by viewModel.currentUser.collectAsState()
    val currentUserName by viewModel.profileName.collectAsState()

    var messageInput by remember { mutableStateOf("") }
    var showMembersSheet by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showAiHelperDialog by remember { mutableStateOf(false) }
    var showAiSuggestionsSheet by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var showAddMemberSheet by remember { mutableStateOf(false) }

    // Scroll to bottom when messages update
    LaunchedEffect(groupMessages.size) {
        if (groupMessages.isNotEmpty()) {
            listState.animateScrollToItem(groupMessages.size - 1)
        }
    }

    if (group == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(AppleBackground),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Study Group not found", color = AppleTextPrimary, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onNavigateBack) {
                    Text("Return to Groups")
                }
            }
        }
        return
    }

    Scaffold(
        containerColor = AppleBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column(
                        modifier = Modifier
                            .clickable { showMembersSheet = true }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = group.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = group.targetSubjectOrExam,
                                fontSize = 12.sp,
                                color = ApplePrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "• ${group.members.size} members",
                                fontSize = 12.sp,
                                color = AppleTextTertiary
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = ApplePrimary)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showQrDialog = true },
                        modifier = Modifier.testTag("chat_top_bar_qr_invite")
                    ) {
                        Icon(
                            Icons.Default.QrCode,
                            contentDescription = "Share Invite QR",
                            tint = ApplePrimary
                        )
                    }
                    IconButton(
                        onClick = { showAiSuggestionsSheet = true },
                        modifier = Modifier.testTag("chat_top_bar_ai_suggestions")
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "AI Member Suggestions",
                            tint = Color(0xFFF59E0B)
                        )
                    }
                    IconButton(
                        onClick = { showMembersSheet = true },
                        modifier = Modifier.testTag("chat_top_bar_roster")
                    ) {
                        Icon(
                            Icons.Default.People,
                            contentDescription = "Group Members",
                            tint = ApplePrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppleSurface,
                    titleContentColor = AppleTextPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(AppleBackground)
        ) {
            // Group Banner Info Bar
            Surface(
                color = AppleCardBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (group.meetingFormat.contains("Virtual")) Icons.Outlined.Videocam else Icons.Outlined.Place,
                            contentDescription = null,
                            tint = AppleTextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = group.meetingFormat,
                            fontSize = 11.sp,
                            color = AppleTextSecondary
                        )
                    }
                    Text(
                        text = "Pace: ${group.academicPace}",
                        fontSize = 11.sp,
                        color = AppleTextTertiary
                    )
                }
            }

            // Chat Messages Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(groupMessages, key = { it.id }) { msg ->
                    StudyChatMessageItem(
                        message = msg,
                        isCurrentUser = msg.senderEmail.equals(currentUserEmail, ignoreCase = true)
                    )
                }
            }

            // Quick Study Coordination Bar
            Surface(
                color = AppleSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showScheduleDialog = true },
                                label = { Text("📅 Propose Meet", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = AppleCardBg,
                                    labelColor = AppleTextPrimary
                                )
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showGoalDialog = true },
                                label = { Text("🎯 Post Goal", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = AppleCardBg,
                                    labelColor = AppleTextPrimary
                                )
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showAiHelperDialog = true },
                                label = { Text("✨ Ask AI Study Bot", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0xFF2E2612),
                                    labelColor = Color(0xFFFDE047)
                                )
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showAiSuggestionsSheet = true },
                                label = { Text("👥 Invite AI Peers", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = AppleCardBg,
                                    labelColor = AppleTextPrimary
                                )
                            )
                        }
                    }

                    // Message Input Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = messageInput,
                            onValueChange = { messageInput = it },
                            placeholder = {
                                Text("Message group...", color = AppleTextTertiary, fontSize = 14.sp)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("study_group_chat_input"),
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = AppleCardBg,
                                unfocusedContainerColor = AppleCardBg,
                                focusedBorderColor = ApplePrimary,
                                unfocusedBorderColor = AppleBorderLight,
                                focusedTextColor = AppleTextPrimary,
                                unfocusedTextColor = AppleTextPrimary
                            ),
                            maxLines = 4
                        )

                        IconButton(
                            onClick = {
                                if (messageInput.isNotBlank()) {
                                    val textToSend = messageInput.trim()
                                    messageInput = ""
                                    viewModel.sendGroupChatMessage(
                                        groupId = groupId,
                                        messageText = textToSend
                                    )
                                    PremiumFeedback.triggerHaptic(context, 20)
                                }
                            },
                            enabled = messageInput.isNotBlank(),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (messageInput.isNotBlank()) ApplePrimary else AppleSystemGray)
                                .testTag("study_group_chat_send_btn")
                        ) {
                            Icon(
                                Icons.Default.Send,
                                contentDescription = "Send",
                                tint = if (messageInput.isNotBlank()) Color(0xFF16161C) else AppleTextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Propose Meeting Dialog
    if (showScheduleDialog) {
        var meetDate by remember { mutableStateOf("Tomorrow") }
        var meetTime by remember { mutableStateOf("4:30 PM") }
        var meetPlace by remember { mutableStateOf(group.meetingFormat) }
        var meetAgenda by remember { mutableStateOf("Review problem set & discuss mock exam questions") }

        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            containerColor = AppleSurface,
            title = {
                Text("Schedule Study Session", fontWeight = FontWeight.Bold, color = AppleTextPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Date & Time", fontSize = 12.sp, color = AppleTextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = meetDate,
                            onValueChange = { meetDate = it },
                            label = { Text("Date") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = meetTime,
                            onValueChange = { meetTime = it },
                            label = { Text("Time") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = meetPlace,
                        onValueChange = { meetPlace = it },
                        label = { Text("Location / Meet Link") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = meetAgenda,
                        onValueChange = { meetAgenda = it },
                        label = { Text("Agenda / Target Topics") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.scheduleGroupMeeting(
                            groupId = groupId,
                            date = meetDate,
                            time = meetTime,
                            location = meetPlace,
                            agenda = meetAgenda
                        )
                        showScheduleDialog = false
                        Toast.makeText(context, "Study meeting scheduled!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary)
                ) {
                    Text("Post to Group", color = Color(0xFF16161C))
                }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleDialog = false }) {
                    Text("Cancel", color = AppleTextSecondary)
                }
            }
        )
    }

    // Set Group Goal Dialog
    if (showGoalDialog) {
        var goalTitle by remember { mutableStateOf("") }
        var targetDate by remember { mutableStateOf("This Friday") }

        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            containerColor = AppleSurface,
            title = {
                Text("Set Group Study Goal", fontWeight = FontWeight.Bold, color = AppleTextPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Share a collective study milestone with the group.", fontSize = 13.sp, color = AppleTextSecondary)
                    OutlinedTextField(
                        value = goalTitle,
                        onValueChange = { goalTitle = it },
                        label = { Text("Goal / Milestone") },
                        placeholder = { Text("e.g. Complete Chapters 4-6 & review past exams") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = targetDate,
                        onValueChange = { targetDate = it },
                        label = { Text("Target Deadline") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (goalTitle.isNotBlank()) {
                            viewModel.setGroupGoal(groupId, goalTitle, targetDate)
                            showGoalDialog = false
                            Toast.makeText(context, "Group goal posted!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = goalTitle.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary)
                ) {
                    Text("Publish Goal", color = Color(0xFF16161C))
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) {
                    Text("Cancel", color = AppleTextSecondary)
                }
            }
        )
    }

    // AI Study Helper Dialog
    if (showAiHelperDialog) {
        AlertDialog(
            onDismissRequest = { showAiHelperDialog = false },
            containerColor = AppleSurface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFFF59E0B))
                    Text("CampusFlow Study AI", fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Ask the study bot to assist this group with interactive academic drills or session coordination:",
                        fontSize = 13.sp,
                        color = AppleTextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedButton(
                        onClick = {
                            viewModel.askAiStudyAssistant(
                                groupId = groupId,
                                promptType = "QUIZ",
                                subject = group.targetSubjectOrExam
                            )
                            showAiHelperDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ApplePrimary)
                    ) {
                        Text("💡 Generate 2 Practice Quiz Questions")
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.askAiStudyAssistant(
                                groupId = groupId,
                                promptType = "AGENDA",
                                subject = group.targetSubjectOrExam
                            )
                            showAiHelperDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ApplePrimary)
                    ) {
                        Text("📋 Suggest 45-Min Study Session Agenda")
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.askAiStudyAssistant(
                                groupId = groupId,
                                promptType = "TIPS",
                                subject = group.targetSubjectOrExam
                            )
                            showAiHelperDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ApplePrimary)
                    ) {
                        Text("⚡ Exam Preparation Tips & Pitfalls")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAiHelperDialog = false }) {
                    Text("Close", color = AppleTextSecondary)
                }
            }
        )
    }

    // Group Members Roster Sheet
    if (showMembersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMembersSheet = false },
            containerColor = AppleSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Group Members (${group.members.size}/${group.maxMembers})",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppleTextPrimary
                    )
                    TextButton(onClick = {
                        showMembersSheet = false
                        showAiSuggestionsSheet = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Invite AI Peers", color = ApplePrimary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            showMembersSheet = false
                            showQrDialog = true
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Invite QR", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            showMembersSheet = false
                            showAddMemberSheet = true
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, tint = Color(0xFF16161C), modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Student", color = Color(0xFF16161C), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 350.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(group.members) { member ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = AppleCardBg,
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(member.avatarColorHex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = member.name.take(1).uppercase(),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = member.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = AppleTextPrimary
                                        )
                                        if (member.role == "Creator") {
                                            Surface(
                                                color = Color(0xFF2E2612),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "Creator",
                                                    fontSize = 10.sp,
                                                    color = Color(0xFFFDE047),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Enrolled Courses preview
                                    if (member.enrolledCourses.isNotEmpty()) {
                                        Text(
                                            text = "Courses: ${member.enrolledCourses.joinToString(", ")}",
                                            fontSize = 11.sp,
                                            color = AppleTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Academic Performance (opt-in badge)
                                    if (member.sharePerformance && member.performanceGpaOrTier != null) {
                                        Text(
                                            text = "🎓 Academic Standing: ${member.performanceGpaOrTier}",
                                            fontSize = 11.sp,
                                            color = Color(0xFF10B981),
                                            fontWeight = FontWeight.Medium
                                        )
                                    } else {
                                        Text(
                                            text = "🔒 Academic Performance: Private (Opted Out)",
                                            fontSize = 11.sp,
                                            color = AppleTextTertiary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Leave Group action
                if (group.isMember(currentUserEmail)) {
                    OutlinedButton(
                        onClick = {
                            currentUserEmail?.let { email ->
                                viewModel.leaveStudyGroup(group.id, email)
                                showMembersSheet = false
                                onNavigateBack()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ColorError)
                    ) {
                        Text("Leave Study Group")
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // AI Suggestions Bottom Sheet for this group
    if (showAiSuggestionsSheet) {
        val userPref by viewModel.userStudyPreference.collectAsState()
        val timetableList by viewModel.timetable.collectAsState()
        val currentCourses = remember(timetableList) {
            timetableList.map { it.subject }.distinct().ifEmpty { listOf(group.targetSubjectOrExam) }
        }

        var aiSuggestions by remember { mutableStateOf<List<com.example.data.StudyGroupAiSuggestion>>(emptyList()) }
        var isLoadingSuggestions by remember { mutableStateOf(true) }

        LaunchedEffect(group.id) {
            isLoadingSuggestions = true
            aiSuggestions = viewModel.generateAiMemberSuggestions(group, currentCourses, userPref)
            isLoadingSuggestions = false
        }

        ModalBottomSheet(
            onDismissRequest = { showAiSuggestionsSheet = false },
            containerColor = AppleSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFFF59E0B))
                    Text(
                        text = "AI Suggested Peers for Group",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppleTextPrimary
                    )
                }

                Text(
                    text = "Recommended members based on overlapping courses, academic performance (if opted-in), and declared study interests.",
                    fontSize = 12.sp,
                    color = AppleTextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                )

                if (isLoadingSuggestions) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ApplePrimary)
                    }
                } else if (aiSuggestions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("All compatible campus peers are already in this group!", color = AppleTextSecondary, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(aiSuggestions) { suggestion ->
                            AiSuggestionCard(
                                suggestion = suggestion,
                                onInvite = {
                                    viewModel.inviteMemberToGroup(group.id, suggestion.candidate)
                                    PremiumFeedback.triggerHaptic(context, 30)
                                    Toast.makeText(context, "${suggestion.candidate.name} added to group!", Toast.LENGTH_SHORT).show()
                                    // Refresh suggestions
                                    coroutineScope.launch {
                                        aiSuggestions = viewModel.generateAiMemberSuggestions(group, currentCourses, userPref)
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // QR Code Dialog
    if (showQrDialog) {
        GroupQrCodeDialog(
            group = group,
            onDismiss = { showQrDialog = false }
        )
    }

    // Add Member Sheet
    if (showAddMemberSheet) {
        AddGroupMemberSheet(
            group = group,
            viewModel = viewModel,
            onDismiss = { showAddMemberSheet = false },
            onShowQrCode = {
                showAddMemberSheet = false
                showQrDialog = true
            }
        )
    }
}

@Composable
fun StudyChatMessageItem(
    message: StudyGroupChatMessage,
    isCurrentUser: Boolean
) {
    val sdf = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val timeFormatted = remember(message.timestamp) { sdf.format(Date(message.timestamp)) }

    if (message.isAiAssistant) {
        // AI Assistant Message Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF1E1E28),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF3B3B52)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = message.senderName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color(0xFFF59E0B)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = timeFormatted,
                        fontSize = 10.sp,
                        color = AppleTextTertiary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message.messageText,
                    fontSize = 13.sp,
                    color = AppleTextPrimary,
                    lineHeight = 18.sp
                )

                if (message.actionData != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = Color(0x33F59E0B),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "📌 ${message.actionData}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFFDE047),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    } else {
        // Human Member Message Bubble
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isCurrentUser) Arrangement.End else Arrangement.Start
        ) {
            if (!isCurrentUser) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(AppleSystemGray),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = message.senderName.take(1).uppercase(),
                        color = ApplePrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            Column(
                horizontalAlignment = if (isCurrentUser) Alignment.End else Alignment.Start,
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                if (!isCurrentUser) {
                    Text(
                        text = message.senderName,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppleTextSecondary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isCurrentUser) 16.dp else 4.dp,
                        bottomEnd = if (isCurrentUser) 4.dp else 16.dp
                    ),
                    color = if (isCurrentUser) ApplePrimary else AppleCardBg,
                    border = if (isCurrentUser) null else androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = message.messageText,
                            fontSize = 13.sp,
                            color = if (isCurrentUser) Color(0xFF16161C) else AppleTextPrimary,
                            lineHeight = 18.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = timeFormatted,
                            fontSize = 9.sp,
                            color = if (isCurrentUser) Color(0x9916161C) else AppleTextTertiary,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AiSuggestionCard(
    suggestion: com.example.data.StudyGroupAiSuggestion,
    onInvite: () -> Unit
) {
    val candidate = suggestion.candidate

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = AppleCardBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(candidate.avatarColorHex)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = candidate.name.take(1).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Column {
                        Text(
                            text = candidate.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = AppleTextPrimary
                        )
                        Text(
                            text = candidate.email,
                            fontSize = 11.sp,
                            color = AppleTextTertiary
                        )
                    }
                }

                // AI Match Score Badge
                Surface(
                    color = Color(0xFF1E3A2F),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(12.dp))
                        Text(
                            text = "${suggestion.matchPercentage}% Match",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF10B981)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Overlapping Courses
            if (suggestion.overlappingCourses.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("📚 Overlapping Courses:", fontSize = 11.sp, color = AppleTextSecondary, fontWeight = FontWeight.Medium)
                    Text(
                        text = suggestion.overlappingCourses.joinToString(", "),
                        fontSize = 11.sp,
                        color = ApplePrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Shared Study Interests
            if (suggestion.sharedInterests.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text("🎯 Shared Interests:", fontSize = 11.sp, color = AppleTextSecondary, fontWeight = FontWeight.Medium)
                    Text(
                        text = suggestion.sharedInterests.joinToString(", "),
                        fontSize = 11.sp,
                        color = AppleTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Academic Performance Compatibility status
            Text(
                text = suggestion.performanceMatchSummary,
                fontSize = 11.sp,
                color = if (candidate.sharePerformance) Color(0xFF10B981) else AppleTextTertiary,
                modifier = Modifier.padding(top = 4.dp)
            )

            // AI Synergy Rationale
            Surface(
                color = AppleSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = "🤖 AI Rationale: ${suggestion.aiRationale}",
                    fontSize = 12.sp,
                    color = AppleTextSecondary,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }

            // Invite Action
            Button(
                onClick = onInvite,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary)
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, tint = Color(0xFF16161C), modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Invite to Group", color = Color(0xFF16161C), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
