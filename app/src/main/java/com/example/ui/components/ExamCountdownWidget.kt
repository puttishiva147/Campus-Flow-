package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Assignment
import com.example.data.Exam
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

enum class CountdownFilter { ALL, EXAMS, ASSIGNMENTS }

data class UnifiedCountdownItem(
    val id: String,
    val isExam: Boolean,
    val subject: String,
    val title: String,
    val dateString: String,
    val timeString: String,
    val venueOrDesc: String,
    val notes: String,
    val isCompleted: Boolean,
    val priority: String,
    val rawExam: Exam? = null,
    val rawAssignment: Assignment? = null
)

@Composable
fun ExamCountdownWidget(
    examsList: List<Exam>,
    assignmentsList: List<Assignment> = emptyList(),
    onNavigateToExams: () -> Unit,
    onToggleAssignmentCompleted: ((Assignment) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    // Ticker state to force recomposition every second for live countdown timer
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L) // Update every second
            currentTimeMillis = System.currentTimeMillis()
        }
    }

    var activeFilter by remember { mutableStateOf(CountdownFilter.ALL) }

    // Sort exams and assignments by date/time ascending
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    val unifiedItems = remember(examsList, assignmentsList, activeFilter, currentTimeMillis) {
        val examItems = examsList.map { exam ->
            UnifiedCountdownItem(
                id = "exam_${exam.id}",
                isExam = true,
                subject = exam.subject,
                title = "Exam: ${exam.subject}",
                dateString = exam.dateString,
                timeString = if (exam.timeString.isBlank()) "09:00" else exam.timeString,
                venueOrDesc = exam.venue.ifBlank { "Campus Hall" },
                notes = exam.notes,
                isCompleted = false,
                priority = "High",
                rawExam = exam
            )
        }

        val assignmentItems = assignmentsList.filter { !it.isCompleted }.map { asgn ->
            UnifiedCountdownItem(
                id = "asgn_${asgn.id}",
                isExam = false,
                subject = asgn.subject,
                title = asgn.title,
                dateString = asgn.dueDateString,
                timeString = "23:59",
                venueOrDesc = asgn.description.ifBlank { "Due via Portal" },
                notes = asgn.description,
                isCompleted = asgn.isCompleted,
                priority = asgn.priority,
                rawAssignment = asgn
            )
        }

        val combined = when (activeFilter) {
            CountdownFilter.ALL -> examItems + assignmentItems
            CountdownFilter.EXAMS -> examItems
            CountdownFilter.ASSIGNMENTS -> assignmentItems
        }

        combined.sortedBy { item ->
            try {
                val fullString = "${item.dateString} ${item.timeString}"
                dateFormat.parse(fullString)?.time ?: Long.MAX_VALUE
            } catch (e: Exception) {
                Long.MAX_VALUE
            }
        }
    }

    var expandedItemId by remember { mutableStateOf<String?>(null) }

    Card(
        colors = CardDefaults.cardColors(containerColor = AppleSurface),
        shape = RoundedCornerShape(24.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
        modifier = modifier
            .fillMaxWidth()
            .testTag("exam_countdown_widget")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFFF5252), Color(0xFFFF7A00)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column {
                        Text(
                            text = "FIRESTORE DEADLINE COUNTDOWNS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleTextTertiary,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "Exams & Assignments",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleTextPrimary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppleCardBg)
                        .clickable { onNavigateToExams() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("view_all_exams_button")
                ) {
                    Text(
                        text = "Manage (${examsList.size + assignmentsList.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ApplePrimary
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = ApplePrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Filter Chips (All, Exams, Assignments)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CountdownFilterChip(
                    label = "All (${examsList.size + assignmentsList.filter { !it.isCompleted }.size})",
                    selected = activeFilter == CountdownFilter.ALL,
                    onClick = { activeFilter = CountdownFilter.ALL }
                )
                CountdownFilterChip(
                    label = "Exams (${examsList.size})",
                    selected = activeFilter == CountdownFilter.EXAMS,
                    onClick = { activeFilter = CountdownFilter.EXAMS }
                )
                CountdownFilterChip(
                    label = "Assignments (${assignmentsList.filter { !it.isCompleted }.size})",
                    selected = activeFilter == CountdownFilter.ASSIGNMENTS,
                    onClick = { activeFilter = CountdownFilter.ASSIGNMENTS }
                )
            }

            Divider(color = AppleBorderLight.copy(alpha = 0.6f))

            if (unifiedItems.isEmpty()) {
                // Empty State
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EventAvailable,
                            contentDescription = null,
                            tint = AppleTextTertiary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = if (activeFilter == CountdownFilter.EXAMS) "No Upcoming Exams Scheduled"
                            else if (activeFilter == CountdownFilter.ASSIGNMENTS) "No Pending Assignments"
                            else "No Upcoming Deadlines Scheduled",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleTextPrimary
                        )
                        Text(
                            text = "Dates synced from Firestore collections.",
                            fontSize = 12.sp,
                            color = AppleTextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onNavigateToExams,
                            colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Schedule / Exam", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                // List of Countdown Cards
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    unifiedItems.take(5).forEach { item ->
                        val targetTimeMillis = remember(item.dateString, item.timeString) {
                            try {
                                val fullString = "${item.dateString} ${item.timeString}"
                                dateFormat.parse(fullString)?.time ?: 0L
                            } catch (e: Exception) {
                                0L
                            }
                        }

                        val diffMillis = targetTimeMillis - currentTimeMillis

                        val isPast = diffMillis <= 0
                        val totalSeconds = if (diffMillis > 0) diffMillis / 1000 else 0
                        val days = totalSeconds / (24 * 3600)
                        val hours = (totalSeconds % (24 * 3600)) / 3600
                        val minutes = (totalSeconds % 3600) / 60
                        val seconds = totalSeconds % 60

                        val isUrgent = !isPast && days < 3

                        Surface(
                            color = if (isUrgent) Color(0xFFFFF1F0) else AppleCardBg,
                            shape = RoundedCornerShape(16.dp),
                            border = CardDefaults.outlinedCardBorder().copy(
                                brush = Brush.verticalGradient(
                                    listOf(
                                        if (isUrgent) Color(0xFFFFCCC7) else AppleBorderLight,
                                        if (isUrgent) Color(0xFFFFA39E) else Color.White
                                    )
                                )
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("countdown_item_${item.id}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            // Badge for Exam vs Assignment
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        if (item.isExam) Brush.horizontalGradient(listOf(Color(0xFFFF5252), Color(0xFFFF7A00)))
                                                        else Brush.horizontalGradient(listOf(Color(0xFFFFFFFF), Color(0xFF86868B)))
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = if (item.isExam) "EXAM" else "ASSIGNMENT",
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Black
                                                )
                                            }

                                            Text(
                                                text = if (item.isExam) item.subject else item.title,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = AppleTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            if (isUrgent) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(ColorError)
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = "URGENT",
                                                        color = Color.White,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(2.dp))

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (item.isExam) Icons.Default.Place else Icons.Default.Assignment,
                                                    contentDescription = null,
                                                    tint = AppleTextSecondary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = if (item.isExam) item.venueOrDesc else item.subject,
                                                    fontSize = 12.sp,
                                                    color = AppleTextSecondary
                                                )
                                            }

                                            Text("•", fontSize = 12.sp, color = AppleTextSecondary)

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Schedule,
                                                    contentDescription = null,
                                                    tint = AppleTextSecondary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "${item.dateString} @ ${item.timeString}",
                                                    fontSize = 12.sp,
                                                    color = AppleTextSecondary,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }

                                    // Checkbox for assignments
                                    if (!item.isExam && item.rawAssignment != null && onToggleAssignmentCompleted != null) {
                                        IconButton(
                                            onClick = { onToggleAssignmentCompleted(item.rawAssignment) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (item.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                contentDescription = "Mark Complete",
                                                tint = if (item.isCompleted) ColorSuccess else AppleTextTertiary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }

                                // Countdown Timer Display
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isUrgent) Color(0xFFFF4D4F).copy(alpha = 0.1f) else AppleSurface)
                                        .border(
                                            1.dp,
                                            if (isUrgent) Color(0xFFFF4D4F).copy(alpha = 0.3f) else AppleBorderLight,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isPast) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ColorSuccess, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = if (item.isExam) "Exam Session Completed / In Progress" else "Assignment Deadline Reached",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ColorSuccess
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "TIME REMAINING",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isUrgent) ColorError else AppleTextTertiary,
                                            letterSpacing = 0.5.sp
                                        )

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CountdownUnitBox(value = days.toInt(), label = "DAYS", isUrgent = isUrgent)
                                            Text(":", fontWeight = FontWeight.Black, color = AppleTextSecondary, fontSize = 14.sp)
                                            CountdownUnitBox(value = hours.toInt(), label = "HRS", isUrgent = isUrgent)
                                            Text(":", fontWeight = FontWeight.Black, color = AppleTextSecondary, fontSize = 14.sp)
                                            CountdownUnitBox(value = minutes.toInt(), label = "MINS", isUrgent = isUrgent)
                                            Text(":", fontWeight = FontWeight.Black, color = AppleTextSecondary, fontSize = 14.sp)
                                            CountdownUnitBox(value = seconds.toInt(), label = "SECS", isUrgent = isUrgent)
                                        }
                                    }
                                }

                                // Notes / Syllabus / Description Toggle
                                if (item.notes.isNotBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                expandedItemId = if (expandedItemId == item.id) null else item.id
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MenuBook,
                                                contentDescription = null,
                                                tint = ApplePrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (expandedItemId == item.id) "Hide Details" else "View Details & Notes",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ApplePrimary
                                            )
                                        }
                                        Icon(
                                            imageVector = if (expandedItemId == item.id) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null,
                                            tint = ApplePrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    AnimatedVisibility(visible = expandedItemId == item.id) {
                                        Surface(
                                            color = AppleSurface,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                        ) {
                                            Text(
                                                text = item.notes,
                                                fontSize = 12.sp,
                                                color = AppleTextPrimary,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) ApplePrimary else AppleCardBg,
        shape = RoundedCornerShape(20.dp),
        border = if (selected) null else BorderStroke(1.dp, AppleBorderLight),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color(0xFF0C0C0E) else AppleTextSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun CountdownUnitBox(
    value: Int,
    label: String,
    isUrgent: Boolean
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (isUrgent) Color(0xFFFF4D4F) else ApplePrimary)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = String.format("%02d", value),
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
        }
        Text(
            text = label,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = if (isUrgent) ColorError else AppleTextTertiary
        )
    }
}
