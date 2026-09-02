package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.example.data.SubjectAttendance
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    viewModel: CampusFlowViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val attendanceList by viewModel.attendance.collectAsState()
    val timetableList by viewModel.timetable.collectAsState()
    val communicationStyle by viewModel.communicationStyle.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var newSubjectName by remember { mutableStateOf("") }
    var feedbackMessage by remember { mutableStateOf("") }
    var showLottieFeedback by remember { mutableStateOf(false) }
    var lottieTitle by remember { mutableStateOf("") }
    var lottieSub by remember { mutableStateOf("") }

    // Semester percentage calculations
    val totalAtt = attendanceList.sumOf { it.attended }
    val totalLec = attendanceList.sumOf { it.totalLectures }
    val totalMissed = attendanceList.sumOf { it.missed }
    val semesterPct = if (totalLec > 0) (totalAtt * 100) / totalLec else 0

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header / Semester Summary Banner
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .border(1.dp, GlassBorderDark, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (semesterPct >= 75) ColorSuccess else ColorError)
                                )
                                Text(
                                    text = "SEMESTER ATTENDANCE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkTextSecondary,
                                    letterSpacing = 1.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$semesterPct%",
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Black,
                                color = if (semesterPct >= 75) ColorSuccess else ColorError
                            )
                            Text(
                                text = if (communicationStyle == com.example.util.CommunicationStyle.HERO) {
                                    if (semesterPct >= 75) {
                                        "Massive W! You're rocking $semesterPct% attendance. Keep it up. 🔥"
                                    } else {
                                        "No cap... your attendance needs some love. Time to lock in. 📚"
                                    }
                                } else {
                                    if (semesterPct >= 75) "On Track (≥75% Required)" else "Below Threshold (<75% Required)"
                                },
                                fontSize = 12.sp,
                                color = if (semesterPct >= 75) ColorSuccess else ColorError,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (semesterPct >= 75) ColorSuccess.copy(alpha = 0.15f) else ColorError.copy(alpha = 0.15f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (semesterPct >= 75) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (semesterPct >= 75) ColorSuccess else ColorError,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    Divider(color = GlassBorderDark)

                    // Stats Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("TOTAL CLASSES", fontSize = 10.sp, color = DarkTextSecondary, fontWeight = FontWeight.Bold)
                            Text("$totalLec", fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("PRESENT", fontSize = 10.sp, color = ColorSuccess, fontWeight = FontWeight.Bold)
                            Text("$totalAtt", fontSize = 16.sp, color = ColorSuccess, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("ABSENT", fontSize = 10.sp, color = ColorError, fontWeight = FontWeight.Bold)
                            Text("$totalMissed", fontSize = 16.sp, color = ColorError, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (feedbackMessage.isNotEmpty()) {
                Surface(
                    color = DarkPrimary.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = DarkPrimary, modifier = Modifier.size(18.dp))
                        Text(feedbackMessage, color = Color.White, fontSize = 13.sp)
                    }
                }
            }

            // Subject list
            if (attendanceList.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.Default.Checklist,
                        title = "No Courses Tracked Yet",
                        description = "Keep your attendance above 75% automatically! Add your enrolled subjects to start logging attended and missed lectures.",
                        primaryCtaText = "Add Subject to Track",
                        primaryCtaIcon = Icons.Default.Add,
                        onPrimaryCtaClick = { showAddDialog = true },
                        accentColor = DarkPrimary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Text(
                            text = "CLASS SESSION ATTENDANCE TRACKER",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkTextSecondary,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                        )
                    }

                    items(attendanceList) { item ->
                        val pct = if (item.totalLectures > 0) (item.attended * 100) / item.totalLectures else 0
                        val isBelowThreshold = pct < 75 && item.totalLectures > 0

                        Card(
                            colors = CardDefaults.cardColors(containerColor = DarkSurface),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("attendance_card")
                                .border(1.dp, GlassBorderDark, RoundedCornerShape(20.dp))
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.subject,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 18.sp,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Attended: ${item.attended} / Total: ${item.totalLectures} • Missed: ${item.missed}",
                                            fontSize = 12.sp,
                                            color = DarkTextSecondary
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "$pct%",
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (pct >= 75) ColorSuccess else ColorError
                                        )
                                        Text(
                                            text = if (pct >= 75) "Safe" else "Low Attendance",
                                            fontSize = 10.sp,
                                            color = if (pct >= 75) ColorSuccess else ColorError,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Linear Progress Bar
                                LinearProgressIndicator(
                                    progress = { if (item.totalLectures > 0) item.attended.toFloat() / item.totalLectures.toFloat() else 0f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = if (pct >= 75) ColorSuccess else ColorError,
                                    trackColor = AppleSurface
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = "MARK CLASS SESSION:",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkTextSecondary
                                )
                                Spacer(modifier = Modifier.height(6.dp))

                                // Present / Absent Toggle Buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        // Present Button
                                        Button(
                                            onClick = {
                                                com.example.ui.components.PremiumFeedback.playChime(context, com.example.ui.components.ChimeType.CLICK)
                                                com.example.ui.components.PremiumFeedback.triggerHaptic(context, 16)
                                                viewModel.updateAttendance(item, 1, 0)
                                                feedbackMessage = "Marked PRESENT for ${item.subject}"
                                                lottieTitle = "Attendance Recorded! 🌟"
                                                lottieSub = "Marked PRESENT for ${item.subject}"
                                                showLottieFeedback = true
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = ColorSuccess.copy(alpha = 0.25f)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .heightIn(min = 36.dp)
                                                .testTag("attend_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = ColorSuccess, modifier = Modifier.size(16.dp))
                                                Text("Present", color = ColorSuccess, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        // Absent Button
                                        Button(
                                            onClick = {
                                                com.example.ui.components.PremiumFeedback.playChime(context, com.example.ui.components.ChimeType.CLICK)
                                                com.example.ui.components.PremiumFeedback.triggerHaptic(context, 16)
                                                viewModel.updateAttendance(item, 0, 1)
                                                feedbackMessage = "Marked ABSENT for ${item.subject}"
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = ColorError.copy(alpha = 0.25f)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .heightIn(min = 36.dp)
                                                .testTag("miss_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, tint = ColorError, modifier = Modifier.size(16.dp))
                                                Text("Absent", color = ColorError, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    // Delete Subject Button
                                    IconButton(
                                        onClick = { viewModel.deleteSubjectAttendance(item) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete subject", tint = ColorError.copy(alpha = 0.7f))
                                    }
                                }

                                // Warning if below threshold
                                if (isBelowThreshold) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ColorError.copy(alpha = 0.15f))
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = ColorError, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "Attendance below 75%! Mark 'Present' for upcoming class sessions to raise your semester average.",
                                            color = ColorError,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Add Custom Subject Button
            Button(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp)
                    .heightIn(min = 48.dp)
                    .testTag("add_subject_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add Course for Attendance Tracking",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 2,
                        softWrap = true,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Add Subject Dialog
        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                containerColor = DarkSurface,
                title = { Text("Add Course Tracker", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = newSubjectName,
                        onValueChange = { newSubjectName = it },
                        label = { Text("Course / Subject Name", color = DarkTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("subject_input_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DarkPrimary,
                            unfocusedBorderColor = GlassBorderDark,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (newSubjectName.isNotBlank()) {
                                viewModel.addSubjectAttendance(newSubjectName.trim())
                                newSubjectName = ""
                                showAddDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary)
                    ) {
                        Text("Add Course", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) {
                        Text("Cancel", color = DarkTextSecondary)
                    }
                }
            )
        }

        // Lottie Positive Visual Feedback Overlay
        com.example.ui.components.LottieFeedbackOverlay(
            visible = showLottieFeedback,
            title = lottieTitle,
            message = lottieSub,
            type = com.example.ui.components.LottieFeedbackType.ATTENDANCE,
            onDismiss = { showLottieFeedback = false }
        )
    }
}

