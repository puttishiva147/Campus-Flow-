package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LottieItemCelebrationBurst
import com.example.ui.components.LottieTaskCompletionCheckbox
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

    // Form states
    var assignmentTitle by remember { mutableStateOf("") }
    var assignmentSubject by remember { mutableStateOf("") }
    var assignmentDesc by remember { mutableStateOf("") }
    var assignmentDueDate by remember { mutableStateOf("") }
    var assignmentPriority by remember { mutableStateOf("Medium") }
    var assignmentReminderMode by remember { mutableStateOf("Notification") }

    var examSubject by remember { mutableStateOf("") }
    var examDate by remember { mutableStateOf("") }
    var examTime by remember { mutableStateOf("") }
    var examVenue by remember { mutableStateOf("") }
    var examNotes by remember { mutableStateOf("") }
    var examReminderMode by remember { mutableStateOf("Alarm") }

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
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                        Column(modifier = Modifier.weight(1f)) {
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

                                        // Trash icon
                                        IconButton(onClick = { viewModel.deleteAssignment(item) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = ColorError)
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
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    Column(modifier = Modifier.weight(1f)) {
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

                                    // Delete
                                    IconButton(onClick = { viewModel.deleteExam(exam) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = ColorError)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Add FAB & Calendar Export
            if (activeTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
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
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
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
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (activeTab == 0) {
                            OutlinedTextField(
                                value = assignmentTitle,
                                onValueChange = { assignmentTitle = it },
                                label = { Text("Assignment Title", color = DarkTextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("form_title_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkPrimary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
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

                            if (enrolledCourses.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Enrolled Courses:", color = DarkTextSecondary, fontSize = 11.sp)
                                    enrolledCourses.take(4).forEach { course ->
                                        AssistChip(
                                            onClick = { assignmentSubject = course },
                                            label = { Text(course, fontSize = 10.sp) },
                                            colors = AssistChipDefaults.assistChipColors(
                                                containerColor = if (assignmentSubject.equals(course, ignoreCase = true)) DarkPrimary else AppleSystemGray,
                                                labelColor = if (assignmentSubject.equals(course, ignoreCase = true)) Color(0xFF0C0C0E) else Color.White
                                            )
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = assignmentDueDate,
                                onValueChange = { assignmentDueDate = it },
                                label = { Text("Due Date (YYYY-MM-DD)", color = DarkTextSecondary) },
                                placeholder = { Text("2026-07-25", color = DarkTextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkPrimary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            OutlinedTextField(
                                value = assignmentDesc,
                                onValueChange = { assignmentDesc = it },
                                label = { Text("Short Details", color = DarkTextSecondary) },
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
                                Text("Priority:", color = Color.White, fontSize = 13.sp)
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
                            OutlinedTextField(
                                value = examSubject,
                                onValueChange = { examSubject = it },
                                label = { Text("Exam Subject/Title", color = DarkTextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("form_title_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkTertiary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            OutlinedTextField(
                                value = examDate,
                                onValueChange = { examDate = it },
                                label = { Text("Date (YYYY-MM-DD)", color = DarkTextSecondary) },
                                placeholder = { Text("2026-07-28", color = DarkTextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkTertiary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            OutlinedTextField(
                                value = examTime,
                                onValueChange = { examTime = it },
                                label = { Text("Time (HH:MM)", color = DarkTextSecondary) },
                                placeholder = { Text("10:00", color = DarkTextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkTertiary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            OutlinedTextField(
                                value = examVenue,
                                onValueChange = { examVenue = it },
                                label = { Text("Venue / Room", color = DarkTextSecondary) },
                                placeholder = { Text("Hall B", color = DarkTextSecondary) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkTertiary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            OutlinedTextField(
                                value = examNotes,
                                onValueChange = { examNotes = it },
                                label = { Text("Syllabus Notes", color = DarkTextSecondary) },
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
                                            title = assignmentTitle,
                                            subject = assignmentSubject,
                                            description = assignmentDesc,
                                            dueDateString = if (assignmentDueDate.isBlank()) "2026-07-30" else assignmentDueDate,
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
                                            subject = examSubject,
                                            dateString = if (examDate.isBlank()) "2026-08-01" else examDate,
                                            timeString = if (examTime.isBlank()) "09:30" else examTime,
                                            venue = if (examVenue.isBlank()) "Hall A" else examVenue,
                                            notes = examNotes,
                                            reminderMode = examReminderMode
                                        )
                                    )
                                    // Reset form
                                    examSubject = ""
                                    examDate = ""
                                    examTime = ""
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
                        Text("Add")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) {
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
