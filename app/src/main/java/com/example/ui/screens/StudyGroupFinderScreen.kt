@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.example.data.StudyGroup
import com.example.data.StudyGroupMember
import com.example.data.UserStudyPreference
import com.example.ui.components.AddGroupMemberSheet
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GroupQrCodeDialog
import com.example.ui.components.PremiumFeedback
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import kotlinx.coroutines.launch
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import android.net.Uri

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun StudyGroupFinderScreen(
    viewModel: CampusFlowViewModel,
    onNavigateToGroupChat: (String) -> Unit,
    onNavigateBack: () -> Unit = {},
    onNavigateToInvite: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val studyGroups by viewModel.studyGroups.collectAsState()
    val userPreference by viewModel.userStudyPreference.collectAsState()
    val currentUserEmail by viewModel.currentUser.collectAsState()
    val currentUserName by viewModel.profileName.collectAsState()

    val timetableList by viewModel.timetable.collectAsState()
    val examsList by viewModel.exams.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf("All") } // "All", "Subject", "Exam Prep", "My Groups"
    var showCreateDialog by remember { mutableStateOf(false) }
    var showPreferencesDialog by remember { mutableStateOf(false) }
    var activeGroupForAiSuggestions by remember { mutableStateOf<StudyGroup?>(null) }
    var selectedGroupForQr by remember { mutableStateOf<StudyGroup?>(null) }
    var selectedGroupForAddMember by remember { mutableStateOf<StudyGroup?>(null) }

    // Filtered study groups
    val filteredGroups = remember(studyGroups, searchQuery, selectedCategoryFilter, currentUserEmail) {
        studyGroups.filter { group ->
            val matchesCategory = when (selectedCategoryFilter) {
                "Subject" -> group.category.equals("Subject", ignoreCase = true)
                "Exam Prep" -> group.category.equals("Exam Preparation", ignoreCase = true)
                "My Groups" -> group.isMember(currentUserEmail)
                else -> true
            }
            val matchesSearch = if (searchQuery.isBlank()) true else {
                group.title.contains(searchQuery, ignoreCase = true) ||
                group.targetSubjectOrExam.contains(searchQuery, ignoreCase = true) ||
                group.description.contains(searchQuery, ignoreCase = true) ||
                group.declaredInterests.any { it.contains(searchQuery, ignoreCase = true) }
            }
            matchesCategory && matchesSearch
        }
    }

    Scaffold(
        containerColor = AppleBackground,
        // The parent app scaffold already positions this destination below its toolbar.
        // Avoid applying status/navigation insets a second time on this nested screen.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            // The empty-state card already owns the create action; avoid stacking a FAB over it.
            if (filteredGroups.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = ApplePrimary,
                    contentColor = Color(0xFF16161C),
                    modifier = Modifier
                        .navigationBarsPadding()
                        .testTag("create_study_group_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create Study Group", fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                // The shell toolbar is an overlay; reserve its status-bar + toolbar height here.
                .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp)
                .background(AppleBackground)
        ) {
            // Header Banner & AI Preferences trigger
            Surface(
                color = AppleSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Study Group Finder",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AppleTextPrimary
                            )
                            Text(
                                text = "Subject circles, exam prep & AI peer suggestions",
                                fontSize = 13.sp,
                                color = AppleTextSecondary
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    GmsBarcodeScanning.getClient(context).startScan()
                                        .addOnSuccessListener { barcode ->
                                            val raw = barcode.rawValue.orEmpty().trim()
                                            val token = runCatching {
                                                val uri = Uri.parse(raw)
                                                uri.lastPathSegment?.takeIf { it.isNotBlank() }
                                                    ?: raw.substringAfterLast("/").takeIf { it.isNotBlank() }
                                            }.getOrNull()?.uppercase().orEmpty()
                                            if (token.matches(Regex("[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{6}"))) {
                                                onNavigateToInvite(token)
                                            } else {
                                                Toast.makeText(context, "This QR code is not a valid Campus Flow group invite.", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                        .addOnFailureListener {
                                            Toast.makeText(context, "QR scanning could not start. Please update Google Play services and try again.", Toast.LENGTH_LONG).show()
                                        }
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(AppleCardBg)
                                    .testTag("scan_group_qr_button")
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan group invite QR", tint = ApplePrimary)
                            }
                            IconButton(
                                onClick = { showPreferencesDialog = true },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(AppleCardBg)
                                    .testTag("study_pairing_preferences_button")
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = "Study Pairing Preferences", tint = ApplePrimary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // AI Pairing Status Pill / Opt-In Badge
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (userPreference.optInShareAcademicPerformance) Color(0xFF1E3A2F) else AppleCardBg,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (userPreference.optInShareAcademicPerformance) Color(0xFF10B981) else AppleBorderLight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPreferencesDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (userPreference.optInShareAcademicPerformance) Icons.Default.VerifiedUser else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (userPreference.optInShareAcademicPerformance) Color(0xFF10B981) else AppleTextTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (userPreference.optInShareAcademicPerformance)
                                        "AI Performance Matching: Enabled (${userPreference.academicPerformanceGrade})"
                                    else
                                        "Academic Privacy: Opted Out (Course & Interest matching only)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (userPreference.optInShareAcademicPerformance) Color(0xFF10B981) else AppleTextSecondary
                                )
                                Text(
                                    text = "Interests: ${userPreference.declaredStudyInterests.joinToString(", ")}",
                                    fontSize = 10.sp,
                                    color = AppleTextTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AppleTextTertiary, modifier = Modifier.size(16.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Search Field
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search by subject, exam, or topic...", fontSize = 13.sp, color = AppleTextTertiary) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AppleTextTertiary) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = AppleTextTertiary)
                                }
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("study_group_search_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = AppleCardBg,
                            unfocusedContainerColor = AppleCardBg,
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Category Filter Chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val filters = listOf("All", "Subject", "Exam Prep", "My Groups")
                        items(filters) { filter ->
                            val isSelected = selectedCategoryFilter == filter
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedCategoryFilter = filter
                                    PremiumFeedback.triggerHaptic(context, 10)
                                },
                                label = { Text(filter, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ApplePrimary,
                                    selectedLabelColor = Color(0xFF16161C),
                                    containerColor = AppleCardBg,
                                    labelColor = AppleTextSecondary
                                )
                            )
                        }
                    }
                }
            }

            // Study Groups List
            if (filteredGroups.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.Default.Groups,
                        modifier = Modifier.fillMaxWidth(),
                        title = "No Study Groups Found",
                        description = if (searchQuery.isNotBlank()) "No groups match \"$searchQuery\". Try another term or create one!" else "No study groups match this category filter. Tap below to create one for your class!",
                        primaryCtaText = "Create Study Group",
                        onPrimaryCtaClick = { showCreateDialog = true }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredGroups, key = { it.id }) { group ->
                        StudyGroupCard(
                            group = group,
                            isMember = group.isMember(currentUserEmail),
                            onOpenChat = { onNavigateToGroupChat(group.id) },
                            onJoin = {
                                currentUserEmail?.let { email ->
                                    val member = StudyGroupMember(
                                        name = currentUserName ?: email.substringBefore("@"),
                                        email = email,
                                        role = "Member",
                                        enrolledCourses = timetableList.map { it.subject }.distinct(),
                                        declaredInterests = userPreference.declaredStudyInterests,
                                        sharePerformance = userPreference.optInShareAcademicPerformance,
                                        performanceGpaOrTier = if (userPreference.optInShareAcademicPerformance) userPreference.academicPerformanceGrade else null
                                    )
                                    viewModel.joinStudyGroup(group.id, member)
                                    PremiumFeedback.triggerHaptic(context, 20)
                                    Toast.makeText(context, "Joined ${group.title}!", Toast.LENGTH_SHORT).show()
                                    onNavigateToGroupChat(group.id)
                                }
                            },
                            onShowAiSuggestions = {
                                activeGroupForAiSuggestions = group
                            },
                            onShareInvite = {
                                selectedGroupForQr = group
                            },
                            onAddMember = {
                                selectedGroupForAddMember = group
                            }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(88.dp))
                    }
                }
            }
        }
    }

    // AI Study Pairing Preferences Dialog
    if (showPreferencesDialog) {
        var optInState by remember { mutableStateOf(userPreference.optInShareAcademicPerformance) }
        var academicGradeState by remember { mutableStateOf(userPreference.academicPerformanceGrade) }
        var selectedInterests by remember { mutableStateOf(userPreference.declaredStudyInterests.toSet()) }

        val availableInterests = listOf(
            "Past Exam Cramming",
            "Problem Sets",
            "Concept Discussions",
            "Active Recall & Quizzes",
            "Formula Derivations",
            "Step-by-Step Problem Solving",
            "Night Owl Study",
            "Mock Coding Interviews",
            "Case Study Discussion"
        )

        AlertDialog(
            onDismissRequest = { showPreferencesDialog = false },
            containerColor = AppleSurface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = ApplePrimary)
                    Text("AI Pairing Preferences", fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Customize how the AI suggests study group members for your courses and exams.",
                        fontSize = 12.sp,
                        color = AppleTextSecondary
                    )

                    // Opt-in Academic Performance Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = AppleCardBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Share Academic Performance",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = AppleTextPrimary
                                    )
                                    Text(
                                        text = "Opt-in to allow AI to pair you based on compatible or complementary academic standings.",
                                        fontSize = 11.sp,
                                        color = AppleTextTertiary,
                                        lineHeight = 15.sp
                                    )
                                }
                                Switch(
                                    checked = optInState,
                                    onCheckedChange = { optInState = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFF16161C),
                                        checkedTrackColor = ApplePrimary
                                    )
                                )
                            }

                            if (optInState) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Your Target / Academic Standing:", fontSize = 11.sp, color = AppleTextSecondary)
                                val gradeTiers = listOf(
                                    "3.9+ GPA (Honors / Mastery)",
                                    "3.7 - 3.8 GPA (Dean's List)",
                                    "3.4 - 3.6 GPA (Consistent)",
                                    "Targeting Passing / Improvement"
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    items(gradeTiers) { tier ->
                                        val isSelected = academicGradeState == tier
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { academicGradeState = tier },
                                            label = { Text(tier, fontSize = 10.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Color(0xFF1E3A2F),
                                                selectedLabelColor = Color(0xFF10B981),
                                                containerColor = AppleSystemGray,
                                                labelColor = AppleTextSecondary
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Declared Study Interests Multi-Select
                    Column {
                        Text(
                            text = "Declared Study Interests & Habits:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = AppleTextPrimary
                        )
                        Text(
                            text = "AI uses these to match study habits with potential group members.",
                            fontSize = 11.sp,
                            color = AppleTextTertiary
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            availableInterests.forEach { interest ->
                                val isSelected = selectedInterests.contains(interest)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedInterests = if (isSelected) {
                                            selectedInterests - interest
                                        } else {
                                            selectedInterests + interest
                                        }
                                    },
                                    label = { Text(interest, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ApplePrimary,
                                        selectedLabelColor = Color(0xFF16161C),
                                        containerColor = AppleCardBg,
                                        labelColor = AppleTextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = userPreference.copy(
                            optInShareAcademicPerformance = optInState,
                            academicPerformanceGrade = academicGradeState,
                            declaredStudyInterests = selectedInterests.toList().ifEmpty { listOf("Problem Sets", "Past Exam Cramming") }
                        )
                        viewModel.updateStudyPreferences(updated)
                        showPreferencesDialog = false
                        Toast.makeText(context, "Pairing preferences saved!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary)
                ) {
                    Text("Save Preferences", color = Color(0xFF16161C))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPreferencesDialog = false }) {
                    Text("Cancel", color = AppleTextSecondary)
                }
            }
        )
    }

    // Create Study Group Dialog / Modal
    if (showCreateDialog) {
        var groupTitle by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Subject") } // "Subject" or "Exam Preparation"
        var targetSubjectOrExam by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var academicPace by remember { mutableStateOf("Balanced Study Group") }
        var meetingFormat by remember { mutableStateOf("In-Person (Campus Library)") }
        var meetingSchedule by remember { mutableStateOf("Tuesdays & Thursdays 5:00 PM") }
        var maxMembers by remember { mutableIntStateOf(6) }

        val enrolledSubjects = remember(timetableList) {
            timetableList.map { it.subject }.distinct().ifEmpty { listOf("Algorithms & Data Structures", "Calculus II") }
        }
        val upcomingExams = remember(examsList) {
            examsList.map { it.subject }.distinct().ifEmpty { listOf("Midterm Exam", "Final Exam") }
        }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = AppleSurface,
            title = {
                Text("Create Study Group", fontWeight = FontWeight.Bold, color = AppleTextPrimary)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Category selector (Subject vs Exam Prep)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = category == "Subject",
                            onClick = { category = "Subject" },
                            label = { Text("Subject Group") },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ApplePrimary,
                                selectedLabelColor = Color(0xFF16161C)
                            )
                        )
                        FilterChip(
                            selected = category == "Exam Preparation",
                            onClick = { category = "Exam Preparation" },
                            label = { Text("Exam Prep") },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ApplePrimary,
                                selectedLabelColor = Color(0xFF16161C)
                            )
                        )
                    }

                    OutlinedTextField(
                        value = groupTitle,
                        onValueChange = { groupTitle = it },
                        label = { Text("Group Name") },
                        placeholder = { Text(if (category == "Subject") "e.g. Calculus II Study Circle" else "e.g. Midterm Cramming Squad") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Target Subject / Exam picker chips
                    Column {
                        Text(
                            text = if (category == "Subject") "Select Course or Subject:" else "Select Exam Focus:",
                            fontSize = 11.sp,
                            color = AppleTextSecondary
                        )
                        val chipOptions = if (category == "Subject") enrolledSubjects else upcomingExams
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            items(chipOptions) { item ->
                                val isSelected = targetSubjectOrExam.equals(item, ignoreCase = true)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { targetSubjectOrExam = item },
                                    label = { Text(item, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF2E2612),
                                        selectedLabelColor = Color(0xFFFDE047),
                                        containerColor = AppleCardBg,
                                        labelColor = AppleTextSecondary
                                    )
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = targetSubjectOrExam,
                        onValueChange = { targetSubjectOrExam = it },
                        label = { Text("Course / Exam Name") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description & Goals") },
                        placeholder = { Text("Weekly problem sets, sharing study guides, past exams...") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = meetingFormat,
                            onValueChange = { meetingFormat = it },
                            label = { Text("Meeting Mode") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = meetingSchedule,
                            onValueChange = { meetingSchedule = it },
                            label = { Text("Meeting Days/Time") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Member Cap
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Member Capacity: $maxMembers members", fontSize = 12.sp, color = AppleTextSecondary)
                        Row {
                            IconButton(onClick = { if (maxMembers > 2) maxMembers-- }) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = ApplePrimary)
                            }
                            IconButton(onClick = { if (maxMembers < 15) maxMembers++ }) {
                                Icon(Icons.Default.Add, contentDescription = "Increase", tint = ApplePrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (groupTitle.isNotBlank() && targetSubjectOrExam.isNotBlank()) {
                            val newGroup = StudyGroup(
                                title = groupTitle.trim(),
                                category = category,
                                targetSubjectOrExam = targetSubjectOrExam.trim(),
                                description = description.trim(),
                                declaredInterests = userPreference.declaredStudyInterests,
                                academicPace = academicPace,
                                meetingFormat = meetingFormat,
                                meetingSchedule = meetingSchedule,
                                maxMembers = maxMembers,
                                creatorEmail = currentUserEmail ?: "user@campus.edu",
                                creatorName = currentUserName ?: "Student",
                                members = listOf(
                                    StudyGroupMember(
                                        name = currentUserName ?: "Student",
                                        email = currentUserEmail ?: "user@campus.edu",
                                        role = "Creator",
                                        enrolledCourses = timetableList.map { it.subject }.distinct(),
                                        declaredInterests = userPreference.declaredStudyInterests,
                                        sharePerformance = userPreference.optInShareAcademicPerformance,
                                        performanceGpaOrTier = if (userPreference.optInShareAcademicPerformance) userPreference.academicPerformanceGrade else null
                                    )
                                )
                            )
                            viewModel.createStudyGroup(newGroup)
                            showCreateDialog = false
                            Toast.makeText(context, "Group created! Opening chat...", Toast.LENGTH_SHORT).show()
                            onNavigateToGroupChat(newGroup.id)
                        }
                    },
                    enabled = groupTitle.isNotBlank() && targetSubjectOrExam.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary)
                ) {
                    Text("Create & Open Chat", color = Color(0xFF16161C))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel", color = AppleTextSecondary)
                }
            }
        )
    }

    // AI Member Suggestions Bottom Sheet
    if (activeGroupForAiSuggestions != null) {
        val group = activeGroupForAiSuggestions!!
        val currentCourses = remember(timetableList) {
            timetableList.map { it.subject }.distinct().ifEmpty { listOf(group.targetSubjectOrExam) }
        }

        var aiSuggestions by remember { mutableStateOf<List<com.example.data.StudyGroupAiSuggestion>>(emptyList()) }
        var isLoadingSuggestions by remember { mutableStateOf(true) }

        LaunchedEffect(group.id) {
            isLoadingSuggestions = true
            aiSuggestions = viewModel.generateAiMemberSuggestions(group, currentCourses, userPreference)
            isLoadingSuggestions = false
        }

        ModalBottomSheet(
            onDismissRequest = { activeGroupForAiSuggestions = null },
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
                        text = "AI Suggested Members",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppleTextPrimary
                    )
                }

                Text(
                    text = "AI matching based on overlapping courses, academic performance (if opted-in), and declared study interests for ${group.title}.",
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
                                        aiSuggestions = viewModel.generateAiMemberSuggestions(group, currentCourses, userPreference)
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
    selectedGroupForQr?.let { group ->
        GroupQrCodeDialog(
            group = group,
            onDismiss = { selectedGroupForQr = null }
        )
    }

    // Add Member Sheet
    selectedGroupForAddMember?.let { group ->
        AddGroupMemberSheet(
            group = group,
            viewModel = viewModel,
            onDismiss = { selectedGroupForAddMember = null },
            onShowQrCode = {
                val g = group
                selectedGroupForAddMember = null
                selectedGroupForQr = g
            }
        )
    }
}

@Composable
fun StudyGroupCard(
    group: StudyGroup,
    isMember: Boolean,
    onOpenChat: () -> Unit,
    onJoin: () -> Unit,
    onShowAiSuggestions: () -> Unit,
    onShareInvite: () -> Unit = {},
    onAddMember: () -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = AppleCardBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("study_group_card_${group.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Category & Target Subject Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = if (group.category == "Exam Preparation") Color(0xFF3B1E28) else Color(0xFF1E283A),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (group.category == "Exam Preparation") "⚡ Exam Prep" else "📚 Subject Group",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (group.category == "Exam Preparation") Color(0xFFF87171) else Color(0xFF60A5FA),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = onShareInvite,
                            modifier = Modifier.size(34.dp).clip(CircleShape).background(AppleSystemGray)
                                .testTag("share_group_qr_${group.id}")
                        ) {
                            Icon(Icons.Default.QrCode, contentDescription = "Share Invite QR", tint = ApplePrimary, modifier = Modifier.size(17.dp))
                        }
                        if (isMember) {
                            IconButton(
                                onClick = onAddMember,
                                modifier = Modifier.size(34.dp).clip(CircleShape).background(AppleSystemGray)
                                    .testTag("add_group_member_${group.id}")
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = "Add Members", tint = ApplePrimary, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                    Text(
                        text = "${group.members.size}/${group.maxMembers} members",
                        fontSize = 11.sp,
                        color = AppleTextTertiary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Title & Subject
            Text(
                text = group.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = AppleTextPrimary
            )
            Text(
                text = "Target: ${group.targetSubjectOrExam}",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = ApplePrimary,
                modifier = Modifier.padding(top = 2.dp)
            )

            // Description
            if (group.description.isNotBlank()) {
                Text(
                    text = group.description,
                    fontSize = 12.sp,
                    color = AppleTextSecondary,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Schedule & Meeting Format Chips
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(color = AppleSystemGray, shape = RoundedCornerShape(8.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Outlined.Place, contentDescription = null, tint = AppleTextSecondary, modifier = Modifier.size(12.dp))
                        Text(group.meetingFormat, fontSize = 11.sp, color = AppleTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Surface(color = AppleSystemGray, shape = RoundedCornerShape(8.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = AppleTextSecondary, modifier = Modifier.size(12.dp))
                        Text(group.meetingSchedule, fontSize = 11.sp, color = AppleTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Declared study interest tags
            if (group.declaredInterests.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 10.dp)
                ) {
                    items(group.declaredInterests) { interest ->
                        Surface(
                            color = Color(0x22FFFFFF),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "#$interest",
                                fontSize = 10.sp,
                                color = AppleTextTertiary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // AI Suggestions Button
                OutlinedButton(
                    onClick = onShowAiSuggestions,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                    shape = RoundedCornerShape(19.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF59E0B)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B))
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("AI Suggestions", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                // Chat / Join Button
                if (isMember) {
                    Button(
                        onClick = onOpenChat,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("open_group_chat_${group.id}"),
                        shape = RoundedCornerShape(19.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary)
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, tint = Color(0xFF16161C), modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Open Chat", color = Color(0xFF16161C), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onJoin,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("join_group_${group.id}"),
                        shape = RoundedCornerShape(19.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                    ) {
                        Icon(Icons.Default.GroupAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Join & Chat", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
