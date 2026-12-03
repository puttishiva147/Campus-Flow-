package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Assignment
import com.example.data.Exam
import com.example.ui.CampusFlowSpacing
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamAssignmentScreen(
    viewModel: CampusFlowViewModel,
    modifier: Modifier = Modifier
) {
    val examsList by viewModel.exams.collectAsState()
    val assignmentsList by viewModel.assignments.collectAsState()
    val timetableList by viewModel.timetable.collectAsState()
    val communicationStyle by viewModel.communicationStyle.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current

    val enrolledCourses = remember(timetableList) {
        timetableList.map { it.subject.trim() }.filter { it.isNotBlank() }.distinct()
    }

    var activeTab by remember { mutableStateOf(0) } // 0 = Assignments, 1 = Exams
    var showAddDialog by remember { mutableStateOf(false) }
    var showLottieFeedback by remember { mutableStateOf(false) }
    var lottieTitle by remember { mutableStateOf("") }
    var lottieSub by remember { mutableStateOf("") }
    var animatingAssignmentId by remember { mutableStateOf<Int?>(null) }

    // Date defaults
    val todayFormatted = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val tomorrowFormatted = remember {
        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
    }

    // Form states
    var assignmentTitle by remember { mutableStateOf("") }
    var assignmentSubject by remember { mutableStateOf("") }
    var assignmentDesc by remember { mutableStateOf("") }
    var assignmentDueDate by remember { mutableStateOf("") }
    var assignmentPriority by remember { mutableStateOf("Medium") }
    var assignmentReminderMode by remember { mutableStateOf("Notification") }
    var assignmentType by remember { mutableStateOf("Homework") }

    var examSubject by remember { mutableStateOf("") }
    var examDate by remember { mutableStateOf("") }
    var examTime by remember { mutableStateOf("10:00") }
    var examVenue by remember { mutableStateOf("") }
    var examNotes by remember { mutableStateOf("") }
    var examReminderMode by remember { mutableStateOf("Alarm") }
    var examType by remember { mutableStateOf("Midterm") }

    // Edit states
    var editingExam by remember { mutableStateOf<Exam?>(null) }
    var showEditExamDialog by remember { mutableStateOf(false) }

    var editingAssignment by remember { mutableStateOf<Assignment?>(null) }
    var showEditAssignmentDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Tabs Row
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = DarkSurface,
                contentColor = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Assignments", fontWeight = FontWeight.Bold) },
                    selectedContentColor = DarkPrimary,
                    unselectedContentColor = DarkTextSecondary
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Exams Schedule", fontWeight = FontWeight.Bold) },
                    selectedContentColor = DarkTertiary,
                    unselectedContentColor = DarkTextSecondary
                )
            }

            // List Content
            if (activeTab == 0) {
                // Assignments Tab
                if (assignmentsList.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateCard(
                            icon = Icons.Default.AssignmentTurnedIn,
                            title = "No Pending Assignments",
                            description = "You're all caught up on coursework! Log upcoming homework, lab reports, or project deadlines to keep track.",
                            primaryCtaText = "Add New Assignment",
                            primaryCtaIcon = Icons.Default.Add,
                            onPrimaryCtaClick = { showAddDialog = true },
                            accentColor = ApplePrimary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                             .padding(CampusFlowSpacing.PageHorizontal),
                        contentPadding = PaddingValues(bottom = CampusFlowSpacing.ScrollBottomClearance),
                        verticalArrangement = Arrangement.spacedBy(CampusFlowSpacing.CardGap)
                    ) {
                        items(assignmentsList) { item ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.fillMaxWidth().testTag("assignment_card")
                            ) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        // Interactive Lottie Checkbox for Completed
                                        LottieTaskCompletionCheckbox(
                                            checked = item.isCompleted,
                                            onCheckedChange = { isChecked ->
                                                viewModel.toggleAssignmentCompleted(item)
                                                if (isChecked) {
                                                    animatingAssignmentId = item.id
                                                    com.example.ui.components.PremiumFeedback.playChime(context, com.example.ui.components.ChimeType.SUCCESS)
                                                    com.example.ui.components.PremiumFeedback.triggerHaptic(context, 20)
                                                    lottieTitle = if (communicationStyle == com.example.util.CommunicationStyle.HERO) "Clean! Huge W. ✅" else "Task Completed! 🎉"
                                                    lottieSub = if (communicationStyle == com.example.util.CommunicationStyle.HERO) "Assignment dropped successfully: \"${item.title}\"" else "\"${item.title}\" has been completed."
                                                    showLottieFeedback = true
                                                }
                                            },
                                            modifier = Modifier.testTag("assignment_checkbox")
                                        )

                                        // Content details
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    editingAssignment = item
                                                    showEditAssignmentDialog = true
                                                }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = item.title,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 16.sp,
                                                    color = if (item.isCompleted) DarkTextSecondary else Color.White,
                                                    style = LocalTextStyle.current.copy(
                                                        textDecoration = if (item.isCompleted) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                                                    )
                                                )

                                                // Priority Tag
                                                val priorityColor = when (item.priority) {
                                                    "High" -> ColorError
                                                    "Medium" -> ColorWarning
                                                    else -> ColorSuccess
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(priorityColor.copy(alpha = 0.2f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = item.priority,
                                                        color = priorityColor,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }

                                                // Reminder Mode Badge
                                                val isAlarmMode = item.reminderMode.equals("Alarm", ignoreCase = true)
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(if (isAlarmMode) Color(0xFFFF3B30).copy(alpha = 0.2f) else DarkPrimary.copy(alpha = 0.2f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isAlarmMode) Icons.Default.Alarm else Icons.Default.Notifications,
                                                            contentDescription = null,
                                                            tint = if (isAlarmMode) Color(0xFFFF453A) else DarkPrimary,
                                                            modifier = Modifier.size(10.dp)
                                                        )
                                                        Text(
                                                            text = if (isAlarmMode) "Alarm" else "Notify",
                                                            color = if (isAlarmMode) Color(0xFFFF453A) else DarkPrimary,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }

                                                // Course Synced Badge
                                                val isSyncedCourse = enrolledCourses.any { it.equals(item.subject.trim(), ignoreCase = true) }
                                                if (isSyncedCourse) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(Color(0xFF34D399).copy(alpha = 0.15f))
                                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Sync,
                                                                contentDescription = null,
                                                                tint = Color(0xFF34D399),
                                                                modifier = Modifier.size(10.dp)
                                                            )
                                                            Text(
                                                                text = "Course Synced",
                                                                color = Color(0xFF34D399),
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Text(
                                                text = "${item.subject} • Due: ${item.dueDateString}",
                                                fontSize = 12.sp,
                                                color = DarkTextSecondary
                                            )

                                            if (item.description.isNotEmpty()) {
                                                Text(
                                                    text = item.description,
                                                    fontSize = 12.sp,
                                                    color = DarkTextSecondary,
                                                    modifier = Modifier.padding(top = 4.dp)
                                                )
                                            }
                                        }

                                        // Action buttons: Edit & Delete
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    editingAssignment = item
                                                    showEditAssignmentDialog = true
                                                },
                                                modifier = Modifier.testTag("edit_assignment_button")
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit Assignment", tint = DarkPrimary)
                                            }
                                            IconButton(onClick = { viewModel.deleteAssignment(item) }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = ColorError)
                                            }
                                        }
                                    }

                                    // In-Item Lottie Celebration Burst Animation
                                    LottieItemCelebrationBurst(
                                        trigger = animatingAssignmentId == item.id,
                                        modifier = Modifier
                                            .matchParentSize()
                                            .padding(4.dp),
                                        onAnimationEnd = {
                                            if (animatingAssignmentId == item.id) {
                                                animatingAssignmentId = null
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Exams Tab
                if (examsList.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateCard(
                            icon = Icons.Default.Event,
                            title = "No Scheduled Exams",
                            description = "No upcoming midterms, finals, or practical exams scheduled. Log exam dates early to stay prepared.",
                            primaryCtaText = "Add Exam Schedule",
                            primaryCtaIcon = Icons.Default.Add,
                            onPrimaryCtaClick = { showAddDialog = true },
                            accentColor = ApplePrimary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                             .padding(CampusFlowSpacing.PageHorizontal),
                        contentPadding = PaddingValues(bottom = CampusFlowSpacing.ScrollBottomClearance),
                        verticalArrangement = Arrangement.spacedBy(CampusFlowSpacing.CardGap)
                    ) {
                        items(examsList) { exam ->
                            // Calculate days left
                            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                            val daysLeft = try {
                                val examDate = sdf.parse(exam.dateString)
                                val today = sdf.parse(sdf.format(Date()))
                                val diff = (examDate?.time ?: 0L) - (today?.time ?: 0L)
                                (diff / (1000 * 60 * 60 * 24)).toInt()
                            } catch (e: Exception) {
                                0
                            }

                            Card(
                                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.fillMaxWidth().testTag("exam_card")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    // Countdown layout
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (daysLeft > 0) Color(0xFF1E1B4B) else Color(0x1FEF4444)
                                            )
                                            .padding(8.dp)
                                            .width(54.dp)
                                    ) {
                                        Text(
                                            text = if (daysLeft >= 0) "$daysLeft" else "0",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 20.sp,
                                            color = if (daysLeft > 0) DarkTertiary else ColorError
                                        )
                                        Text(
                                            text = "days",
                                            fontSize = 9.sp,
                                            color = Color.White
                                        )
                                    }

                                    // Content details
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                editingExam = exam
                                                showEditExamDialog = true
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = exam.subject,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                color = Color.White
                                            )

                                            val isExamAlarm = exam.reminderMode.equals("Alarm", ignoreCase = true)
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(if (isExamAlarm) Color(0xFFFF3B30).copy(alpha = 0.2f) else DarkTertiary.copy(alpha = 0.2f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isExamAlarm) Icons.Default.Alarm else Icons.Default.Notifications,
                                                        contentDescription = null,
                                                        tint = if (isExamAlarm) Color(0xFFFF453A) else DarkTertiary,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                    Text(
                                                        text = if (isExamAlarm) "Alarm" else "Notify",
                                                        color = if (isExamAlarm) Color(0xFFFF453A) else DarkTertiary,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Date: ${exam.dateString} • Time: ${exam.timeString}",
                                            fontSize = 12.sp,
                                            color = DarkTextSecondary
                                        )
                                        Text(
                                            text = "Venue: ${exam.venue}",
                                            fontSize = 12.sp,
                                            color = DarkTextSecondary
                                        )
                                        if (exam.notes.isNotEmpty()) {
                                            Text(
                                                text = "Syllabus: ${exam.notes}",
                                                fontSize = 11.sp,
                                                color = DarkTextSecondary,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }

                                    // Action buttons: Edit & Delete
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                editingExam = exam
                                                showEditExamDialog = true
                                            },
                                            modifier = Modifier.testTag("edit_exam_button")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit Exam", tint = DarkTertiary)
                                        }
                                        IconButton(onClick = { viewModel.deleteExam(exam) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = ColorError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Add FAB & Calendar Export
            if (activeTab == 0) {
                if (assignmentsList.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppleSystemGray,
                                contentColor = AppleTextPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("add_item_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Add Assignment",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    softWrap = true,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Button(
                            onClick = {
                                com.example.ui.components.PremiumFeedback.triggerHaptic(context, 15)
                                com.example.receiver.AssignmentDeadlineReminderWorker.enqueueImmediateCheck(context)
                                android.widget.Toast.makeText(
                                    context,
                                    "Synced assignment deadlines with enrolled courses!",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DarkPrimary,
                                contentColor = Color(0xFF0C0C0E)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("sync_deadlines_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Sync Deadlines",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    softWrap = true,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                if (examsList.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppleSystemGray,
                                contentColor = AppleTextPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("add_item_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Add Exam",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    softWrap = true,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Button(
                            onClick = {
                                com.example.ui.components.PremiumFeedback.triggerHaptic(context, 15)
                                com.example.ui.components.PremiumFeedback.playChime(context, com.example.ui.components.ChimeType.SUCCESS)
                                com.example.ui.components.CalendarExporter.exportToCalendar(context, timetableList, examsList)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DarkPrimary,
                                contentColor = Color(0xFF0C0C0E)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("export_calendar_exams_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Export Cal",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    softWrap = true,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // Add Dialog
        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                containerColor = DarkSurface,
                title = {
                    Text(
                        text = if (activeTab == 0) "New Assignment" else "New Exam Schedule",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (activeTab == 0) {
                            OutlinedTextField(
                                value = assignmentTitle,
                                onValueChange = { assignmentTitle = it },
                                label = { Text("Assignment Title", color = DarkTextSecondary) },
                                placeholder = { Text("e.g. Unit 3 Lab Report", color = DarkTextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("form_title_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkPrimary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            // Quick Enrolled Course Chips
                            OneTapSubjectChips(
                                selectedSubject = assignmentSubject,
                                onSubjectSelected = { assignmentSubject = it },
                                courses = enrolledCourses,
                                accentColor = DarkPrimary
                            )

                            OutlinedTextField(
                                value = assignmentSubject,
                                onValueChange = { assignmentSubject = it },
                                label = { Text("Subject (e.g. DBMS, AI)", color = DarkTextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkPrimary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            // 1-Tap Category Selector
                            OneTapTypeSelector(
                                selectedType = assignmentType,
                                onTypeSelected = { assignmentType = it },
                                types = listOf("Homework", "Lab Report", "Project", "Assignment", "Term Paper", "Presentation", "Code Review"),
                                label = "Category / Type:",
                                accentColor = DarkPrimary
                            )

                            // 1-Tap Date Selector
                            OneTapDateSelector(
                                selectedDateString = if (assignmentDueDate.isBlank()) tomorrowFormatted else assignmentDueDate,
                                onDateSelected = { assignmentDueDate = it },
                                label = "Due Date (Tap or 1-Tap Presets):",
                                accentColor = DarkPrimary
                            )

                            OutlinedTextField(
                                value = assignmentDesc,
                                onValueChange = { assignmentDesc = it },
                                label = { Text("Details / Notes", color = DarkTextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkPrimary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            // Priority Selector
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Priority:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                listOf("High", "Medium", "Low").forEach { level ->
                                    ElevatedFilterChip(
                                        selected = assignmentPriority == level,
                                        onClick = { assignmentPriority = level },
                                        label = { Text(level, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.elevatedFilterChipColors(
                                            selectedContainerColor = DarkPrimary,
                                            selectedLabelColor = Color(0xFF0C0C0E)
                                        )
                                    )
                                }
                            }

                            // Assignment Reminder Type Selector
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Alert Type:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ElevatedFilterChip(
                                        selected = assignmentReminderMode == "Notification",
                                        onClick = { assignmentReminderMode = "Notification" },
                                        label = { Text("Push Notification", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.elevatedFilterChipColors(
                                            selectedContainerColor = DarkPrimary,
                                            selectedLabelColor = Color(0xFF0C0C0E)
                                        )
                                    )
                                    ElevatedFilterChip(
                                        selected = assignmentReminderMode == "Alarm",
                                        onClick = { assignmentReminderMode = "Alarm" },
                                        label = { Text("Loud Alarm", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.elevatedFilterChipColors(
                                            selectedContainerColor = DarkPrimary,
                                            selectedLabelColor = Color(0xFF0C0C0E)
                                        )
                                    )
                                }
                            }
                        } else {
                            // Exam Form
                            OneTapSubjectChips(
                                selectedSubject = examSubject,
                                onSubjectSelected = { examSubject = it },
                                courses = enrolledCourses,
                                accentColor = DarkTertiary
                            )

                            OutlinedTextField(
                                value = examSubject,
                                onValueChange = { examSubject = it },
                                label = { Text("Exam Subject / Title", color = DarkTextSecondary) },
                                placeholder = { Text("e.g. Distributed Systems", color = DarkTextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("form_title_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkTertiary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            // 1-Tap Exam Type Selector
                            OneTapTypeSelector(
                                selectedType = examType,
                                onTypeSelected = { examType = it },
                                types = listOf("Midterm", "Final Exam", "Quiz", "Viva / Oral", "Lab Exam", "Practical Exam", "Unit Test", "Presentation"),
                                label = "Exam Type / Category:",
                                accentColor = DarkTertiary
                            )

                            // 1-Tap Date Selector
                            OneTapDateSelector(
                                selectedDateString = if (examDate.isBlank()) todayFormatted else examDate,
                                onDateSelected = { examDate = it },
                                label = "Exam Date (Tap or 1-Tap Presets):",
                                accentColor = DarkTertiary
                            )

                            // 1-Tap Time Selector
                            OneTapTimeSelector(
                                selectedTimeString = if (examTime.isBlank()) "10:00" else examTime,
                                onTimeSelected = { examTime = it },
                                label = "Exam Time (Tap or 1-Tap Presets):",
                                accentColor = DarkTertiary
                            )

                            OutlinedTextField(
                                value = examVenue,
                                onValueChange = { examVenue = it },
                                label = { Text("Venue / Room", color = DarkTextSecondary) },
                                placeholder = { Text("e.g. Hall B, Lab 201", color = DarkTextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkTertiary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            // Quick venue chips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Exam Hall A", "Hall B", "Auditorium", "Lab 201", "Online").forEach { v ->
                                    AssistChip(
                                        onClick = { examVenue = v },
                                        label = { Text(v, fontSize = 10.sp) },
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = AppleSystemGray,
                                            labelColor = Color.White
                                        )
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = examNotes,
                                onValueChange = { examNotes = it },
                                label = { Text("Syllabus / Important Notes", color = DarkTextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkTertiary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            // Exam Reminder Type Selector
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Alert Type:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ElevatedFilterChip(
                                        selected = examReminderMode == "Notification",
                                        onClick = { examReminderMode = "Notification" },
                                        label = { Text("Push Notification", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.elevatedFilterChipColors(
                                            selectedContainerColor = DarkTertiary,
                                            selectedLabelColor = Color(0xFF0C0C0E)
                                        )
                                    )
                                    ElevatedFilterChip(
                                        selected = examReminderMode == "Alarm",
                                        onClick = { examReminderMode = "Alarm" },
                                        label = { Text("Loud Alarm", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.elevatedFilterChipColors(
                                            selectedContainerColor = DarkTertiary,
                                            selectedLabelColor = Color(0xFF0C0C0E)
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
                            if (activeTab == 0) {
                                if (assignmentTitle.isNotBlank() && assignmentSubject.isNotBlank()) {
                                    viewModel.addAssignment(
                                        Assignment(
                                            title = assignmentTitle.trim(),
                                            subject = assignmentSubject.trim(),
                                            description = if (assignmentDesc.isNotBlank()) "[$assignmentType] ${assignmentDesc.trim()}" else "[$assignmentType]",
                                            dueDateString = if (assignmentDueDate.isBlank()) tomorrowFormatted else assignmentDueDate,
                                            priority = assignmentPriority,
                                            reminderMode = assignmentReminderMode
                                        )
                                    )
                                    // Reset form
                                    assignmentTitle = ""
                                    assignmentSubject = ""
                                    assignmentDesc = ""
                                    assignmentDueDate = ""
                                    assignmentPriority = "Medium"
                                    assignmentReminderMode = "Notification"
                                    showAddDialog = false
                                }
                            } else {
                                if (examSubject.isNotBlank()) {
                                    viewModel.addExam(
                                        Exam(
                                            subject = if (!examSubject.contains(examType, ignoreCase = true)) "[$examType] ${examSubject.trim()}" else examSubject.trim(),
                                            dateString = if (examDate.isBlank()) todayFormatted else examDate,
                                            timeString = if (examTime.isBlank()) "10:00" else examTime,
                                            venue = if (examVenue.isBlank()) "Main Exam Hall" else examVenue.trim(),
                                            notes = examNotes.trim(),
                                            reminderMode = examReminderMode
                                        )
                                    )
                                    // Reset form
                                    examSubject = ""
                                    examDate = ""
                                    examTime = "10:00"
                                    examVenue = ""
                                    examNotes = ""
                                    examReminderMode = "Alarm"
                                    showAddDialog = false
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (activeTab == 0) DarkPrimary else DarkTertiary,
                            contentColor = Color(0xFF0C0C0E)
                        )
                    ) {
                        Text(if (activeTab == 0) "Add Assignment" else "Add Exam", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) {
                        Text("Cancel", color = DarkTextSecondary)
                    }
                }
            )
        }

        // Edit Assignment Dialog
        if (showEditAssignmentDialog && editingAssignment != null) {
            val currentAssign = editingAssignment!!
            var editTitle by remember(currentAssign) { mutableStateOf(currentAssign.title) }
            var editSubject by remember(currentAssign) { mutableStateOf(currentAssign.subject) }
            var editDueDate by remember(currentAssign) { mutableStateOf(currentAssign.dueDateString) }
            var editDesc by remember(currentAssign) { mutableStateOf(currentAssign.description) }
            var editPriority by remember(currentAssign) { mutableStateOf(currentAssign.priority) }
            var editReminder by remember(currentAssign) { mutableStateOf(currentAssign.reminderMode) }
            var editType by remember(currentAssign) {
                mutableStateOf(
                    when {
                        currentAssign.description.contains("Lab Report", ignoreCase = true) -> "Lab Report"
                        currentAssign.description.contains("Project", ignoreCase = true) -> "Project"
                        currentAssign.description.contains("Quiz", ignoreCase = true) -> "Quiz"
                        currentAssign.description.contains("Term Paper", ignoreCase = true) -> "Term Paper"
                        currentAssign.description.contains("Presentation", ignoreCase = true) -> "Presentation"
                        else -> "Homework"
                    }
                )
            }

            AlertDialog(
                onDismissRequest = { showEditAssignmentDialog = false },
                containerColor = DarkSurface,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = DarkPrimary)
                        Text("Edit Assignment", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = editTitle,
                            onValueChange = { editTitle = it },
                            label = { Text("Assignment Title", color = DarkTextSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("edit_form_title_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DarkPrimary,
                                unfocusedBorderColor = GlassBorderDark,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        OneTapSubjectChips(
                            selectedSubject = editSubject,
                            onSubjectSelected = { editSubject = it },
                            courses = enrolledCourses,
                            accentColor = DarkPrimary
                        )

                        OutlinedTextField(
                            value = editSubject,
                            onValueChange = { editSubject = it },
                            label = { Text("Subject (e.g. DBMS, AI)", color = DarkTextSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DarkPrimary,
                                unfocusedBorderColor = GlassBorderDark,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        OneTapTypeSelector(
                            selectedType = editType,
                            onTypeSelected = { editType = it },
                            types = listOf("Homework", "Lab Report", "Project", "Assignment", "Term Paper", "Presentation", "Code Review"),
                            label = "Category / Type:",
                            accentColor = DarkPrimary
                        )

                        OneTapDateSelector(
                            selectedDateString = editDueDate,
                            onDateSelected = { editDueDate = it },
                            label = "Due Date (Tap or 1-Tap Presets):",
                            accentColor = DarkPrimary
                        )

                        OutlinedTextField(
                            value = editDesc,
                            onValueChange = { editDesc = it },
                            label = { Text("Details / Notes", color = DarkTextSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DarkPrimary,
                                unfocusedBorderColor = GlassBorderDark,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Priority:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            listOf("High", "Medium", "Low").forEach { level ->
                                ElevatedFilterChip(
                                    selected = editPriority == level,
                                    onClick = { editPriority = level },
                                    label = { Text(level, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.elevatedFilterChipColors(
                                        selectedContainerColor = DarkPrimary,
                                        selectedLabelColor = Color(0xFF0C0C0E)
                                    )
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Alert Type:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ElevatedFilterChip(
                                    selected = editReminder == "Notification",
                                    onClick = { editReminder = "Notification" },
                                    label = { Text("Push Notification", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.elevatedFilterChipColors(
                                        selectedContainerColor = DarkPrimary,
                                        selectedLabelColor = Color(0xFF0C0C0E)
                                    )
                                )
                                ElevatedFilterChip(
                                    selected = editReminder == "Alarm",
                                    onClick = { editReminder = "Alarm" },
                                    label = { Text("Loud Alarm", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.elevatedFilterChipColors(
                                        selectedContainerColor = DarkPrimary,
                                        selectedLabelColor = Color(0xFF0C0C0E)
                                    )
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = editTitle.isNotBlank() && editSubject.isNotBlank(),
                        onClick = {
                            viewModel.updateAssignment(
                                currentAssign.copy(
                                    title = editTitle.trim(),
                                    subject = editSubject.trim(),
                                    dueDateString = if (editDueDate.isBlank()) tomorrowFormatted else editDueDate,
                                    description = editDesc.trim(),
                                    priority = editPriority,
                                    reminderMode = editReminder
                                )
                            )
                            showEditAssignmentDialog = false
                            editingAssignment = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary, contentColor = Color(0xFF0C0C0E))
                    ) {
                        Text("Save Changes", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showEditAssignmentDialog = false
                        editingAssignment = null
                    }) {
                        Text("Cancel", color = DarkTextSecondary)
                    }
                }
            )
        }

        // Edit Exam Dialog
        if (showEditExamDialog && editingExam != null) {
            val currentExam = editingExam!!
            var editSubject by remember(currentExam) { mutableStateOf(currentExam.subject) }
            var editDate by remember(currentExam) { mutableStateOf(currentExam.dateString) }
            var editTime by remember(currentExam) { mutableStateOf(currentExam.timeString) }
            var editVenue by remember(currentExam) { mutableStateOf(currentExam.venue) }
            var editNotes by remember(currentExam) { mutableStateOf(currentExam.notes) }
            var editReminder by remember(currentExam) { mutableStateOf(currentExam.reminderMode) }
            var editType by remember(currentExam) {
                mutableStateOf(
                    when {
                        currentExam.subject.contains("Final", ignoreCase = true) -> "Final Exam"
                        currentExam.subject.contains("Quiz", ignoreCase = true) -> "Quiz"
                        currentExam.subject.contains("Viva", ignoreCase = true) -> "Viva / Oral"
                        currentExam.subject.contains("Lab", ignoreCase = true) -> "Lab Exam"
                        currentExam.subject.contains("Practical", ignoreCase = true) -> "Practical Exam"
                        currentExam.subject.contains("Unit", ignoreCase = true) -> "Unit Test"
                        else -> "Midterm"
                    }
                )
            }

            AlertDialog(
                onDismissRequest = { showEditExamDialog = false },
                containerColor = DarkSurface,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = DarkTertiary)
                        Text("Edit Exam Schedule", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OneTapSubjectChips(
                            selectedSubject = editSubject,
                            onSubjectSelected = { editSubject = it },
                            courses = enrolledCourses,
                            accentColor = DarkTertiary
                        )

                        OutlinedTextField(
                            value = editSubject,
                            onValueChange = { editSubject = it },
                            label = { Text("Exam Subject / Title", color = DarkTextSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("edit_form_title_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DarkTertiary,
                                unfocusedBorderColor = GlassBorderDark,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        OneTapTypeSelector(
                            selectedType = editType,
                            onTypeSelected = { editType = it },
                            types = listOf("Midterm", "Final Exam", "Quiz", "Viva / Oral", "Lab Exam", "Practical Exam", "Unit Test", "Presentation"),
                            label = "Exam Type / Category:",
                            accentColor = DarkTertiary
                        )

                        OneTapDateSelector(
                            selectedDateString = editDate,
                            onDateSelected = { editDate = it },
                            label = "Exam Date (Tap or 1-Tap Presets):",
                            accentColor = DarkTertiary
                        )

                        OneTapTimeSelector(
                            selectedTimeString = editTime,
                            onTimeSelected = { editTime = it },
                            label = "Exam Time (Tap or 1-Tap Presets):",
                            accentColor = DarkTertiary
                        )

                        OutlinedTextField(
                            value = editVenue,
                            onValueChange = { editVenue = it },
                            label = { Text("Venue / Room", color = DarkTextSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DarkTertiary,
                                unfocusedBorderColor = GlassBorderDark,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Exam Hall A", "Hall B", "Auditorium", "Lab 201", "Online").forEach { v ->
                                AssistChip(
                                    onClick = { editVenue = v },
                                    label = { Text(v, fontSize = 10.sp) },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = AppleSystemGray,
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = editNotes,
                            onValueChange = { editNotes = it },
                            label = { Text("Syllabus / Important Notes", color = DarkTextSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DarkTertiary,
                                unfocusedBorderColor = GlassBorderDark,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Alert Type:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ElevatedFilterChip(
                                    selected = editReminder == "Notification",
                                    onClick = { editReminder = "Notification" },
                                    label = { Text("Push Notification", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.elevatedFilterChipColors(
                                        selectedContainerColor = DarkTertiary,
                                        selectedLabelColor = Color(0xFF0C0C0E)
                                    )
                                )
                                ElevatedFilterChip(
                                    selected = editReminder == "Alarm",
                                    onClick = { editReminder = "Alarm" },
                                    label = { Text("Loud Alarm", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.elevatedFilterChipColors(
                                        selectedContainerColor = DarkTertiary,
                                        selectedLabelColor = Color(0xFF0C0C0E)
                                    )
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = editSubject.isNotBlank(),
                        onClick = {
                            viewModel.updateExam(
                                currentExam.copy(
                                    subject = editSubject.trim(),
                                    dateString = if (editDate.isBlank()) todayFormatted else editDate,
                                    timeString = if (editTime.isBlank()) "10:00" else editTime,
                                    venue = if (editVenue.isBlank()) "Main Exam Hall" else editVenue.trim(),
                                    notes = editNotes.trim(),
                                    reminderMode = editReminder
                                )
                            )
                            showEditExamDialog = false
                            editingExam = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkTertiary, contentColor = Color(0xFF0C0C0E))
                    ) {
                        Text("Save Changes", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showEditExamDialog = false
                        editingExam = null
                    }) {
                        Text("Cancel", color = DarkTextSecondary)
                    }
                }
            )
        }

        // Lottie Positive Visual Feedback Overlay for Task Completion
        com.example.ui.components.LottieFeedbackOverlay(
            visible = showLottieFeedback,
            title = lottieTitle,
            message = lottieSub,
            type = com.example.ui.components.LottieFeedbackType.TASK_SUCCESS,
            onDismiss = { showLottieFeedback = false }
        )
    }
}
