package com.example.ui.components

import androidx.compose.animation.*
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
import com.example.data.SubjectAttendance
import com.example.data.TimetableEntry
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TodayClassesAttendanceWidget(
    todaysClasses: List<TimetableEntry>,
    attendanceList: List<SubjectAttendance>,
    onMarkAttendance: (subject: String, attendedInc: Int, missedInc: Int) -> Unit,
    onNavigateToTimetable: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    modifier: Modifier = Modifier
) {
    var lastRecordedSubject by remember { mutableStateOf<String?>(null) }
    var lastRecordedStatus by remember { mutableStateOf<String?>(null) } // "Present" or "Absent"
    val scope = rememberCoroutineScope()

    Card(
        colors = CardDefaults.cardColors(containerColor = AppleSurface),
        shape = RoundedCornerShape(24.dp),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("today_classes_attendance_widget")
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
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFFFFFFFF), Color(0xFF86868B))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.HowToReg,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "DAILY CLASS ATTENDANCE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleTextTertiary,
                                letterSpacing = 0.8.sp
                            )

                            // Cloud Sync Indicator Chip
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ApplePrimary.copy(alpha = 0.12f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudSync,
                                        contentDescription = null,
                                        tint = ApplePrimary,
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Text(
                                        text = "Firestore Sync",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ApplePrimary
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Today's Schedule & Attendance",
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
                        .clickable { onNavigateToAttendance() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("view_attendance_analytics")
                ) {
                    Text(
                        text = "Analytics",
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

            HorizontalDivider(color = AppleBorderLight.copy(alpha = 0.6f))

            // Feedback Toast if recently recorded
            AnimatedVisibility(visible = lastRecordedSubject != null) {
                Surface(
                    color = ColorSuccess.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = Brush.horizontalGradient(
                            listOf(ColorSuccess.copy(alpha = 0.3f), ColorSuccess.copy(alpha = 0.1f))
                        )
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = ColorSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Marked $lastRecordedStatus for $lastRecordedSubject • Firestore updated",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AppleTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = ColorSuccess,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (todaysClasses.isEmpty()) {
                // Empty state for today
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
                            imageVector = Icons.Default.EventNote,
                            contentDescription = null,
                            tint = AppleTextTertiary,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "No Classes Scheduled for Today",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleTextPrimary
                        )
                        Text(
                            text = "Enjoy your free day or view your full timetable",
                            fontSize = 12.sp,
                            color = AppleTextSecondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        OutlinedButton(
                            onClick = onNavigateToTimetable,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                Icons.Default.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Timetable", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                // List of today's classes with real-time attendance toggle buttons
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    todaysClasses.forEach { classEntry ->
                        val subjectAttendance = attendanceList.find {
                            it.subject.equals(classEntry.subject, ignoreCase = true)
                        }

                        val total = subjectAttendance?.totalLectures ?: 0
                        val attended = subjectAttendance?.attended ?: 0
                        val pct = if (total > 0) (attended * 100) / total else 0

                        Surface(
                            color = AppleCardBg,
                            shape = RoundedCornerShape(16.dp),
                            border = CardDefaults.outlinedCardBorder().copy(
                                brush = Brush.verticalGradient(
                                    listOf(AppleBorderLight, Color.White)
                                )
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("today_class_item_${classEntry.id}")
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
                                        Text(
                                            text = classEntry.subject,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = AppleTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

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
                                                    imageVector = Icons.Default.Schedule,
                                                    contentDescription = null,
                                                    tint = AppleTextSecondary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "${classEntry.startTime} - ${classEntry.endTime}",
                                                    fontSize = 12.sp,
                                                    color = AppleTextSecondary,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }

                                            Text("•", fontSize = 12.sp, color = AppleTextSecondary)

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Place,
                                                    contentDescription = null,
                                                    tint = AppleTextSecondary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "Room ${classEntry.classroom.ifBlank { "TBA" }}",
                                                    fontSize = 12.sp,
                                                    color = AppleTextSecondary
                                                )
                                            }
                                        }
                                    }

                                    // Attendance Stat Badge
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (pct >= 75 || total == 0) ColorSuccess.copy(alpha = 0.12f)
                                                else ColorError.copy(alpha = 0.12f)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (total == 0) "No stats" else "$pct% ($attended/$total)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (pct >= 75 || total == 0) ColorSuccess else ColorError
                                        )
                                    }
                                }

                                // Quick Attendance Actions (Present / Absent Toggles)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Present Button
                                    Button(
                                        onClick = {
                                            onMarkAttendance(classEntry.subject, 1, 0)
                                            lastRecordedSubject = classEntry.subject
                                            lastRecordedStatus = "Present"
                                            scope.launch {
                                                delay(2500L)
                                                if (lastRecordedSubject == classEntry.subject) {
                                                    lastRecordedSubject = null
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ColorSuccess,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 36.dp)
                                            .testTag("mark_present_${classEntry.id}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Attended",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    // Absent Button
                                    OutlinedButton(
                                        onClick = {
                                            onMarkAttendance(classEntry.subject, 0, 1)
                                            lastRecordedSubject = classEntry.subject
                                            lastRecordedStatus = "Absent"
                                            scope.launch {
                                                delay(2500L)
                                                if (lastRecordedSubject == classEntry.subject) {
                                                    lastRecordedSubject = null
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = ColorError
                                        ),
                                        border = ButtonDefaults.outlinedButtonBorder().copy(
                                            brush = Brush.horizontalGradient(
                                                listOf(ColorError.copy(alpha = 0.5f), ColorError)
                                            )
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 36.dp)
                                            .testTag("mark_absent_${classEntry.id}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Missed",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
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
