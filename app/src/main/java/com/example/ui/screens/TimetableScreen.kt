package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TimetableEntry
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.rememberHapticHelper
import com.example.ui.viewmodel.CampusFlowViewModel
import com.example.ui.viewmodel.ParsedTimetableEntry
import kotlinx.coroutines.launch
import java.util.Calendar

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import android.util.Base64
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import java.io.ByteArrayOutputStream

private fun getSystemDayOfWeek(): Int {
    val cal = Calendar.getInstance()
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 1
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
    viewModel: CampusFlowViewModel,
    modifier: Modifier = Modifier
) {
    val timetableList by viewModel.timetable.collectAsState()
    val isScannerLoading by viewModel.isScannerLoading.collectAsState()
    val communicationStyle by viewModel.communicationStyle.collectAsState()
    val currentUserRole by viewModel.currentUserRole.collectAsState()
    val currentUserEmail by viewModel.currentUser.collectAsState()
    val isAdmin = viewModel.isAdmin
    val haptic = rememberHapticHelper()

    val todayDayNumber = remember { getSystemDayOfWeek() }
    var selectedDay by remember { mutableStateOf(getSystemDayOfWeek()) } // Automatically select today's weekday
    var showScanDialog by remember { mutableStateOf(false) }
    var showSetupModeChoiceDialog by remember { mutableStateOf(false) }
    var reviewEntriesList by remember { mutableStateOf<List<ParsedTimetableEntry>>(emptyList()) }
    var showWeeklyReviewDialog by remember { mutableStateOf(false) }
    var showOnboardingGuide by remember { mutableStateOf(!viewModel.hasSeenTimetableOnboarding()) }
    var rawScannerText by remember { mutableStateOf("") }
    var scannerFeedbackMessage by remember { mutableStateOf("") }
    var isFeedbackSuccess by remember { mutableStateOf(true) }
    var showNotificationRequestDialog by remember { mutableStateOf(false) }

    // Manual Editing & Addition States
    var showManualDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<TimetableEntry?>(null) }
    var subjectText by remember { mutableStateOf("") }
    var dayOfWeekSelect by remember { mutableStateOf(selectedDay) }
    var startHour by remember { mutableIntStateOf(9) }
    var startMinute by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(9) }
    var endMinute by remember { mutableIntStateOf(50) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var classroomText by remember { mutableStateOf("") }
    var teacherText by remember { mutableStateOf("") }
    var typeSelect by remember { mutableStateOf("Lecture") }

    val daysOfWeekNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val is24HourFormat = android.text.format.DateFormat.is24HourFormat(context)

    LaunchedEffect(editingEntry, showManualDialog) {
        if (showManualDialog) {
            if (editingEntry != null) {
                subjectText = editingEntry!!.subject
                dayOfWeekSelect = editingEntry!!.dayOfWeek
                val (sh, sm) = parseTimeToHourMinute(editingEntry!!.startTime)
                val (eh, em) = parseTimeToHourMinute(editingEntry!!.endTime)
                startHour = sh
                startMinute = sm
                endHour = eh
                endMinute = em
                classroomText = editingEntry!!.classroom
                teacherText = editingEntry!!.teacher
                typeSelect = editingEntry!!.type
            } else {
                subjectText = ""
                dayOfWeekSelect = selectedDay
                startHour = 9
                startMinute = 0
                endHour = 9
                endMinute = 50
                classroomText = ""
                teacherText = ""
                typeSelect = "Lecture"
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            android.widget.Toast.makeText(
                context,
                "Notifications Enabled Successfully!",
                android.widget.Toast.LENGTH_LONG
            ).apply {
                setGravity(android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL, 0, 120)
            }.show()
        } else {
            android.widget.Toast.makeText(
                context,
                "Notification permission is required for class reminders.",
                android.widget.Toast.LENGTH_LONG
            ).apply {
                setGravity(android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL, 0, 120)
            }.show()
        }
    }

    // Filter current day's classes
    val currentDayClasses = timetableList.filter { it.dayOfWeek == selectedDay }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp,
                    bottom = 0.dp
                )
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = DarkPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "Class Timetable",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (selectedDay == todayDayNumber) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(ColorSuccess)
                                )
                                Text(
                                    text = "Today's Schedule (${daysOfWeekNames[selectedDay - 1]})",
                                    fontSize = 11.sp,
                                    color = ColorSuccess,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            Text(
                                text = "${daysOfWeekNames[selectedDay - 1]}'s Schedule",
                                fontSize = 11.sp,
                                color = DarkTextSecondary
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (selectedDay != todayDayNumber) {
                        Surface(
                            onClick = {
                                haptic.click()
                                selectedDay = todayDayNumber
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = ColorSuccess.copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ColorSuccess.copy(alpha = 0.4f)),
                            modifier = Modifier.testTag("jump_to_today_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Today,
                                    contentDescription = null,
                                    tint = ColorSuccess,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Today",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ColorSuccess
                                )
                            }
                        }
                    }

                    // Create / Setup Timetable Mode Button
                    FilledTonalButton(
                        onClick = {
                            haptic.click()
                            showSetupModeChoiceDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = DarkPrimary.copy(alpha = 0.15f),
                            contentColor = DarkPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(34.dp).testTag("setup_timetable_modes_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Create Timetable", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    // Onboarding Guide Button
                    IconButton(
                        onClick = { showOnboardingGuide = true },
                        modifier = Modifier.size(34.dp).testTag("open_timetable_guide_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.HelpOutline,
                            contentDescription = "Onboarding Guide",
                            tint = DarkPrimary
                        )
                    }
                }
            }

            // Day selection row
            ScrollableTabRow(
                selectedTabIndex = selectedDay - 1,
                containerColor = DarkSurface,
                contentColor = Color.White,
                edgePadding = 16.dp,
                modifier = Modifier.fillMaxWidth().testTag("day_tabs")
            ) {
                daysOfWeekNames.forEachIndexed { index, name ->
                    val isToday = index + 1 == todayDayNumber
                    Tab(
                        selected = selectedDay == index + 1,
                        onClick = { haptic.click(); selectedDay = index + 1 },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = name.substring(0, 3), // e.g. "Mon"
                                    fontWeight = if (selectedDay == index + 1) FontWeight.Bold else FontWeight.Normal
                                )
                                if (isToday) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(ColorSuccess)
                                    )
                                }
                            }
                        },
                        selectedContentColor = DarkPrimary,
                        unselectedContentColor = DarkTextSecondary
                    )
                }
            }

            // Lectures List / Setup Flow
            if (timetableList.isEmpty()) {
                // Whole Timetable Empty: Prominently Show Two Setup Modes
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(DarkPrimary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = DarkPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Create Timetable",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Choose how you want to set up your timetable:",
                                    fontSize = 13.sp,
                                    color = DarkTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }

                            // OPTION 1 — WHOLE WEEK ONCE
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.click()
                                        showScanDialog = true
                                    }
                                    .testTag("whole_week_setup_card"),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, DarkPrimary.copy(alpha = 0.6f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "📅 Whole Week — One Time",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = DarkPrimary.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "AI Powered",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DarkPrimary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Scan/import your complete timetable and automatically create all days.",
                                        fontSize = 12.sp,
                                        color = DarkTextSecondary
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("Mon-Sun in 1 pass", "Maps time slots", "Review before saving").forEach { tag ->
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0x1AFFFFFF)
                                            ) {
                                                Text(
                                                    text = "✓ $tag",
                                                    fontSize = 10.sp,
                                                    color = DarkTextSecondary,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            haptic.click()
                                            showScanDialog = true
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary, contentColor = Color(0xFF0C0C0E)),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Scan / Import Whole Week", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }

                            // OPTION 2 — EVERY DAY MANUALLY
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.click()
                                        editingEntry = null
                                        showManualDialog = true
                                    }
                                    .testTag("manual_setup_card"),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "📝 Add Days Manually",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0x26FFFFFF)
                                        ) {
                                            Text(
                                                text = "Manual Mode",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Create or edit individual days yourself. Add classes day-by-day without configuring every day.",
                                        fontSize = 12.sp,
                                        color = DarkTextSecondary
                                    )

                                    OutlinedButton(
                                        onClick = {
                                            haptic.click()
                                            editingEntry = null
                                            showManualDialog = true
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x44FFFFFF)),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Add Classes Manually", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (currentDayClasses.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val daysOfWeekStr = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
                    val dayName = daysOfWeekStr.getOrElse(selectedDay - 1) { "This Day" }
                    
                    EmptyStateCard(
                        icon = Icons.Default.EventBusy,
                        title = if (communicationStyle == com.example.util.CommunicationStyle.HERO) "Free day unlocked for $dayName! 😎" else "No Lectures Scheduled for $dayName",
                        description = if (communicationStyle == com.example.util.CommunicationStyle.HERO) "No classes today on $dayName. Enjoy the vibe!" else "Your timetable for $dayName is completely clear. You can manually log your classes or extract them automatically with AI.",
                        primaryCtaText = "Add Class to $dayName",
                        primaryCtaIcon = Icons.Default.Add,
                        onPrimaryCtaClick = {
                            editingEntry = null
                            showManualDialog = true
                        },
                        secondaryCtaText = "Scan Whole Week with AI",
                        secondaryCtaIcon = Icons.Default.AutoAwesome,
                        onSecondaryCtaClick = {
                            showScanDialog = true
                        },
                        accentColor = DarkPrimary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(currentDayClasses) { lecture ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (lecture.type == "Break") Color(0x1CE5E5EA) else DarkSurface
                            ),
                            shape = RoundedCornerShape(16.dp),
                            border = if (lecture.type == "Practical") CardDefaults.outlinedCardBorder().copy(
                                brush = Brush.linearGradient(listOf(DarkSecondary, Color.Transparent))
                            ) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    haptic.click()
                                    editingEntry = lecture
                                    showManualDialog = true
                                }
                                .testTag("timetable_entry_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Time Column
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = formatDisplayTime(lecture.startTime, is24HourFormat),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "to ${formatDisplayTime(lecture.endTime, is24HourFormat)}",
                                        fontSize = 11.sp,
                                        color = DarkTextSecondary
                                    )
                                }

                                // Class Info
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = lecture.subject,
                                            modifier = Modifier.weight(1f),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        // Tag
                                        val tagColor = when (lecture.type) {
                                            "Practical" -> DarkSecondary
                                            "Break" -> DarkTertiary
                                            else -> DarkPrimary
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(tagColor.copy(alpha = 0.2f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = lecture.type,
                                                color = tagColor,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    if (lecture.classroom.isNotEmpty() || lecture.teacher.isNotEmpty()) {
                                        Text(
                                            text = buildString {
                                                if (lecture.classroom.isNotEmpty()) append(lecture.classroom)
                                                if (lecture.classroom.isNotEmpty() && lecture.teacher.isNotEmpty()) append(" • ")
                                                if (lecture.teacher.isNotEmpty()) append(lecture.teacher)
                                            },
                                            fontSize = 12.sp,
                                            color = DarkTextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                // Edit & Delete Action Buttons
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    // Edit Button
                                    IconButton(
                                        onClick = {
                                            editingEntry = lecture
                                            showManualDialog = true
                                        },
                                        modifier = Modifier.testTag("edit_lecture_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit lecture",
                                            tint = DarkPrimary
                                        )
                                    }

                                    // Delete Button
                                    IconButton(
                                        onClick = {
                                            haptic.click()
                                            viewModel.deleteTimetableEntry(lecture)
                                        },
                                        modifier = Modifier.testTag("delete_lecture_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete lecture",
                                            tint = ColorError
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // AI Scanner & Calendar Export Buttons at bottom
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 64.dp + 14.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 12.dp
                    ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // AI Scanner Button
                Button(
                    onClick = {
                        haptic.click()
                        showScanDialog = true
                        scannerFeedbackMessage = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary, contentColor = Color(0xFF0C0C0E)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .testTag("ai_scanner_launch_button"),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "AI Scan",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Download PDF Button
                Button(
                    onClick = {
                        com.example.ui.components.PremiumFeedback.triggerHaptic(context, 20)
                        com.example.ui.components.PremiumFeedback.playChime(context, com.example.ui.components.ChimeType.SUCCESS)
                        com.example.ui.components.TimetablePdfExporter.exportTimetableToPdf(context, timetableList)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppleSystemGray, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .testTag("download_pdf_button"),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "PDF",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White,
                            maxLines = 2,
                            softWrap = true,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Export Calendar Button
                val examsList by viewModel.exams.collectAsState()
                Button(
                    onClick = {
                        com.example.ui.components.PremiumFeedback.triggerHaptic(context, 15)
                        com.example.ui.components.PremiumFeedback.playChime(context, com.example.ui.components.ChimeType.SUCCESS)
                        com.example.ui.components.CalendarExporter.exportToCalendar(context, timetableList, examsList)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DarkTertiary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .testTag("export_calendar_button"),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Sync Cal",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 2,
                            softWrap = true,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }        // AI Scanner Dialog
        if (showScanDialog) {
            val context = LocalContext.current
            var scannerTab by remember { mutableStateOf(0) } // 0 = Text, 1 = Image/Camera
            
            // Store selected/captured image details
            var selectedImageBase64 by remember { mutableStateOf<String?>(null) }
            var selectedImageName by remember { mutableStateOf<String?>(null) }
            var selectedImageMimeType by remember { mutableStateOf("image/jpeg") }

            // Launcher for Gallery
            val galleryLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri: Uri? ->
                if (uri != null) {
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    selectedImageMimeType = mime
                    val base64 = uriToBase64(context, uri)
                    if (base64 != null) {
                        selectedImageBase64 = base64
                        selectedImageName = "timetable_gallery.jpg"
                        scannerFeedbackMessage = "Image selected from gallery!"
                        isFeedbackSuccess = true
                    } else {
                        scannerFeedbackMessage = "Failed to process image."
                        isFeedbackSuccess = false
                    }
                }
            }

            // Launcher for Camera
            val cameraLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.TakePicturePreview()
            ) { bitmap: Bitmap? ->
                if (bitmap != null) {
                    selectedImageMimeType = "image/jpeg"
                    val base64 = bitmapToBase64(bitmap)
                    if (base64 != null) {
                        selectedImageBase64 = base64
                        selectedImageName = "timetable_camera.jpg"
                        scannerFeedbackMessage = "Captured image with camera!"
                        isFeedbackSuccess = true
                    } else {
                        scannerFeedbackMessage = "Failed to process captured image."
                        isFeedbackSuccess = false
                    }
                }
            }

            AlertDialog(
                onDismissRequest = { if (!isScannerLoading) showScanDialog = false },
                containerColor = DarkSurface,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = DarkPrimary)
                        Text("AI Schedule Scanner", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Custom segment selector tab row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppleSurface)
                                .padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (scannerTab == 0) DarkPrimary else Color.Transparent)
                                    .clickable { 
                                        scannerTab = 0 
                                        scannerFeedbackMessage = ""
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Text Prompt", color = if (scannerTab == 0) Color(0xFF0C0C0E) else DarkTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (scannerTab == 1) DarkPrimary else Color.Transparent)
                                    .clickable { 
                                        scannerTab = 1 
                                        scannerFeedbackMessage = ""
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Image/Camera Scan", color = if (scannerTab == 1) Color(0xFF0C0C0E) else DarkTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (scannerTab == 0) {
                            // Text Input Flow
                            Text(
                                text = "Paste your raw class list or syllabus timetable description. CampusFlow's AI automatically structures it into clean days, timings, labs, and teachers!",
                                fontSize = 13.sp,
                                color = DarkTextSecondary
                            )

                            // Sample Timetable presets
                            Text(
                                text = "Try Presets:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkTertiary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                listOf("CS Sem 4", "EE Sem 2").forEach { preset ->
                                    SuggestionChip(
                                        onClick = {
                                            rawScannerText = when(preset) {
                                                "CS Sem 4" -> """
                                                    Monday:
                                                    9:00 AM - 10:30 AM: DBMS by Dr. Turing in Room 302
                                                    11:00 AM - 12:30 PM: AI Lab by Dr. Hopper in Lab 3 (Practical)
                                                    
                                                    Wednesday:
                                                    10:00 AM - 11:30 AM: Software Eng by Prof. Hamilton in Room 105
                                                    1:00 PM - 2:00 PM: Lunch Break
                                                """.trimIndent()
                                                else -> """
                                                    Tuesday:
                                                    09:00 - 10:50: Basic Electrical by Dr. Tesla in Room 101
                                                    11:00 - 12:30: Engineering Mathematics in Room 402
                                                """.trimIndent()
                                            }
                                        },
                                        label = { Text(preset, color = Color.White) },
                                        colors = SuggestionChipDefaults.suggestionChipColors(
                                            containerColor = AppleSystemGray
                                        )
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = rawScannerText,
                                onValueChange = { rawScannerText = it },
                                placeholder = { Text("Enter weekly timetable schedule here...", color = DarkTextSecondary) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .testTag("scanner_input_field"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DarkPrimary,
                                    unfocusedBorderColor = GlassBorderDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                textStyle = TextStyle(fontSize = 14.sp)
                            )
                        } else {
                            // Image File Input Component interfacing with Gemini API
                            TimetableFileInputComponent(
                                isLoading = isScannerLoading,
                                onParseImageRequested = { mimeType, base64Data, onResult ->
                                    viewModel.parseTimetableImageToJson(mimeType, base64Data) { success, msg, jsonResult, entries ->
                                        onResult(success, msg, jsonResult, entries)
                                        if (success && entries.isNotEmpty()) {
                                            reviewEntriesList = entries
                                            showWeeklyReviewDialog = true
                                        }
                                    }
                                },
                                onImportRequested = { parsedEntries, onComplete ->
                                    reviewEntriesList = parsedEntries
                                    showWeeklyReviewDialog = true
                                    onComplete(true, "Opening Weekly Review...")
                                }
                            )
                        }

                        if (isScannerLoading) {
                            Surface(
                                color = DarkBackground,
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, DarkPrimary.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                LottieScanningIndicator(
                                    title = if (scannerTab == 0) "CampusFlow AI is parsing..." else "Multimodal OCR Scanning Active...",
                                    subtitle = "Structuring schedules, room allocations, and weekly recurrence",
                                    size = 90
                                )
                            }
                        }

                        if (scannerFeedbackMessage.isNotEmpty()) {
                            Surface(
                                color = if (isFeedbackSuccess) ColorSuccess.copy(alpha = 0.12f) else ColorError.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isFeedbackSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = if (isFeedbackSuccess) ColorSuccess else ColorError,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = scannerFeedbackMessage,
                                        color = if (isFeedbackSuccess) ColorSuccess else ColorError,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    if (scannerTab == 0) {
                        Button(
                            onClick = {
                                haptic.click()
                                viewModel.scanTimetableText(rawScannerText) { success, msg ->
                                    isFeedbackSuccess = success
                                    scannerFeedbackMessage = msg
                                    if (success) {
                                        haptic.success()
                                        scope.launch {
                                            kotlinx.coroutines.delay(1200)
                                            showScanDialog = false
                                            selectedDay = getSystemDayOfWeek()
                                            showNotificationRequestDialog = true
                                        }
                                    } else {
                                        haptic.error()
                                    }
                                }
                            },
                            enabled = !isScannerLoading && rawScannerText.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary, contentColor = Color(0xFF0C0C0E))
                        ) {
                            Text("Extract Schedule")
                        }
                    } else {
                        Button(
                            onClick = { showScanDialog = false },
                            colors = ButtonDefaults.buttonColors(containerColor = DarkSurface)
                        ) {
                            Text("Close", color = Color.White)
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showScanDialog = false },
                        enabled = !isScannerLoading
                    ) {
                        Text("Cancel", color = DarkTextSecondary)
                    }
                }
            )
        }

        // Weekly Timetable Review Screen / Dialog
        if (showWeeklyReviewDialog && reviewEntriesList.isNotEmpty()) {
            WeeklyTimetableReviewDialog(
                initialEntries = reviewEntriesList,
                onDismiss = { showWeeklyReviewDialog = false },
                onSaveConfirmed = { reviewed, clearExisting ->
                    viewModel.saveWeeklyTimetable(reviewed, clearExisting) { success, msg ->
                        if (success) {
                            selectedDay = getSystemDayOfWeek() // Automatically show today's schedule!
                            showWeeklyReviewDialog = false
                            showScanDialog = false
                            showNotificationRequestDialog = true
                        }
                    }
                },
                onRescanRequested = {
                    showWeeklyReviewDialog = false
                    showScanDialog = true
                }
            )
        }

        // Setup Modes Choice Dialog (Modal for Create Timetable)
        if (showSetupModeChoiceDialog) {
            AlertDialog(
                onDismissRequest = { showSetupModeChoiceDialog = false },
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Create Timetable", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 20.sp)
                        Text("Choose how you want to set up your timetable:", color = DarkTextSecondary, fontSize = 13.sp)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // OPTION 1 — WHOLE WEEK ONCE
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptic.click()
                                    showSetupModeChoiceDialog = false
                                    showScanDialog = true
                                }
                                .testTag("modal_whole_week_option"),
                            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, DarkPrimary.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("📅 Whole Week — One Time", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                                    Surface(color = DarkPrimary.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                        Text("AI Powered", color = DarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                                Text("Scan/import your complete timetable and automatically create all days.", color = DarkTextSecondary, fontSize = 12.sp)
                            }
                        }

                        // OPTION 2 — EVERY DAY MANUALLY
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptic.click()
                                    showSetupModeChoiceDialog = false
                                    editingEntry = null
                                    showManualDialog = true
                                }
                                .testTag("modal_manual_day_option"),
                            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("📝 Add Days Manually", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                                    Surface(color = Color(0x26FFFFFF), shape = RoundedCornerShape(6.dp)) {
                                        Text("Manual", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                                Text("Create or edit individual days yourself. Add classes for any day independently.", color = DarkTextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showSetupModeChoiceDialog = false }) {
                        Text("Cancel", color = DarkTextSecondary)
                    }
                },
                containerColor = AppleSurface
            )
        }

        // Floating Action Button for manual entry creation (visible when classes exist; when empty, the card CTA provides the add action)
        if (currentDayClasses.isNotEmpty()) {
            FloatingActionButton(
                onClick = {
                    editingEntry = null
                    showManualDialog = true
                },
                containerColor = DarkPrimary,
                contentColor = Color.Black,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .testTag("add_lecture_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Lecture Manually")
            }
        }

        // Manual Add/Edit Dialog
        if (showManualDialog) {
            val startTotalMinutes = startHour * 60 + startMinute
            val endTotalMinutes = endHour * 60 + endMinute
            val isTimeValid = endTotalMinutes > startTotalMinutes
            val durationMins = endTotalMinutes - startTotalMinutes

            AlertDialog(
                onDismissRequest = { showManualDialog = false },
                containerColor = DarkSurface,
                title = {
                    Text(
                        text = if (editingEntry != null) "Edit Class" else "Add New Class",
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
                        // Quick Enrolled Subject Chips
                        val existingSubjects = remember(timetableList) {
                            timetableList.map { it.subject.trim() }.filter { it.isNotBlank() }.distinct()
                        }
                        OneTapSubjectChips(
                            selectedSubject = subjectText,
                            onSubjectSelected = { subjectText = it },
                            courses = existingSubjects,
                            accentColor = DarkPrimary
                        )

                        OutlinedTextField(
                            value = subjectText,
                            onValueChange = { subjectText = it },
                            label = { Text("Subject (e.g. Mathematics, AI)", color = DarkTextSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("timetable_subject_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DarkPrimary,
                                unfocusedBorderColor = GlassBorderDark,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        // 1-Tap Day of week chips
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Day of Week (1-Tap):", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                daysOfWeekNames.forEachIndexed { idx, name ->
                                    val dayNum = idx + 1
                                    val isSelected = dayOfWeekSelect == dayNum
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { dayOfWeekSelect = dayNum },
                                        label = { Text(name.take(3), fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = DarkPrimary,
                                            selectedLabelColor = Color(0xFF0C0C0E),
                                            containerColor = AppleSystemGray,
                                            labelColor = Color.White
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            borderColor = if (isSelected) DarkPrimary else AppleBorderLight,
                                            selectedBorderColor = DarkPrimary,
                                            enabled = true,
                                            selected = isSelected
                                        )
                                    )
                                }
                            }
                        }

                        // Time Selection Pickers & 1-Tap Presets
                        Text("Class Timing", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)

                        // 1-Tap Quick Period Presets
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val timePresets = listOf(
                                "08:00 - 09:00" to (8 to 9),
                                "09:00 - 10:00" to (9 to 10),
                                "10:15 - 11:15" to (10 to 11),
                                "11:15 - 12:15" to (11 to 12),
                                "01:00 - 02:00" to (13 to 14),
                                "02:00 - 03:00" to (14 to 15),
                                "03:00 - 04:00" to (15 to 16),
                                "04:00 - 05:00" to (16 to 17)
                            )
                            timePresets.forEach { (chipLabel, hours) ->
                                val (sH, eH) = hours
                                val isSelected = startHour == sH && endHour == eH
                                AssistChip(
                                    onClick = {
                                        startHour = sH
                                        startMinute = if (sH == 10 || sH == 11) 15 else 0
                                        endHour = eH
                                        endMinute = if (sH == 10 || sH == 11) 15 else 0
                                    },
                                    label = { Text(chipLabel, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = if (isSelected) DarkPrimary else AppleSystemGray,
                                        labelColor = if (isSelected) Color(0xFF0C0C0E) else Color.White
                                    ),
                                    border = AssistChipDefaults.assistChipBorder(
                                        borderColor = if (isSelected) DarkPrimary else AppleBorderLight,
                                        enabled = true
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Start Time interactive field
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { showStartTimePicker = true }
                                    .border(1.dp, GlassBorderDark, RoundedCornerShape(12.dp)),
                                shape = RoundedCornerShape(12.dp),
                                color = DarkBackground
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.Schedule, contentDescription = null, tint = DarkPrimary, modifier = Modifier.size(16.dp))
                                        Text("Start Time", color = DarkTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = formatTimeForDisplay(startHour, startMinute, is24HourFormat),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text("Tap to edit", color = DarkTextSecondary.copy(alpha = 0.7f), fontSize = 10.sp)
                                }
                            }

                            // End Time interactive field
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { showEndTimePicker = true }
                                    .border(
                                        1.dp,
                                        if (!isTimeValid) Color(0xFFFF453A) else GlassBorderDark,
                                        RoundedCornerShape(12.dp)
                                    ),
                                shape = RoundedCornerShape(12.dp),
                                color = DarkBackground
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = if (!isTimeValid) Color(0xFFFF453A) else DarkPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            "End Time",
                                            color = if (!isTimeValid) Color(0xFFFF453A) else DarkTextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = formatTimeForDisplay(endHour, endMinute, is24HourFormat),
                                        color = if (!isTimeValid) Color(0xFFFF453A) else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text("Tap to edit", color = DarkTextSecondary.copy(alpha = 0.7f), fontSize = 10.sp)
                                }
                            }
                        }

                        // Time Range validation / summary banner
                        if (!isTimeValid) {
                            Surface(
                                color = Color(0xFFFF453A).copy(alpha = 0.15f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFFFF453A).copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color(0xFFFF453A), modifier = Modifier.size(18.dp))
                                    Text("End time must be later than start time.", color = Color(0xFFFF453A), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else {
                            Surface(
                                color = DarkPrimary.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, DarkPrimary.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Slot: ${formatTimeForDisplay(startHour, startMinute, is24HourFormat)} – ${formatTimeForDisplay(endHour, endMinute, is24HourFormat)}",
                                        color = DarkPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "$durationMins mins",
                                        color = DarkPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // 1-Tap Class Type Selector
                        OneTapTypeSelector(
                            selectedType = typeSelect,
                            onTypeSelected = { typeSelect = it },
                            types = listOf("Lecture", "Practical", "Lab", "Tutorial", "Seminar", "Workshop", "Break", "Self Study", "Project Work", "Viva", "Revision"),
                            label = "Class Type / Category (1-Tap):",
                            accentColor = DarkPrimary,
                            allowCustom = true
                        )

                        OutlinedTextField(
                            value = classroomText,
                            onValueChange = { classroomText = it },
                            label = { Text("Classroom (e.g. Room 402, Lab 2)", color = DarkTextSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DarkPrimary,
                                unfocusedBorderColor = GlassBorderDark,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        // Quick Room chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Room 101", "Room 202", "Hall A", "Lab 1", "Lab 2", "Seminar Hall", "Online").forEach { r ->
                                AssistChip(
                                    onClick = { classroomText = r },
                                    label = { Text(r, fontSize = 10.sp) },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = AppleSystemGray,
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = teacherText,
                            onValueChange = { teacherText = it },
                            label = { Text("Teacher / Professor Name", color = DarkTextSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DarkPrimary,
                                unfocusedBorderColor = GlassBorderDark,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = isTimeValid && subjectText.isNotBlank(),
                        onClick = {
                            if (subjectText.isNotBlank() && isTimeValid) {
                                haptic.success()
                                val savedStartTime = formatTimeForStorage(startHour, startMinute, is24HourFormat)
                                val savedEndTime = formatTimeForStorage(endHour, endMinute, is24HourFormat)

                                val entry = TimetableEntry(
                                    id = editingEntry?.id ?: 0,
                                    subject = subjectText.trim(),
                                    dayOfWeek = dayOfWeekSelect,
                                    startTime = savedStartTime,
                                    endTime = savedEndTime,
                                    classroom = classroomText.trim(),
                                    teacher = teacherText.trim(),
                                    type = typeSelect
                                )
                                viewModel.addTimetableEntry(entry)
                                showManualDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DarkPrimary,
                            disabledContainerColor = DarkPrimary.copy(alpha = 0.3f)
                        )
                    ) {
                        Text(
                            "Save",
                            color = if (isTimeValid && subjectText.isNotBlank()) Color.Black else Color.White.copy(alpha = 0.5f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showManualDialog = false }) {
                        Text("Cancel", color = Color.White)
                    }
                }
            )
        }

        // Native M3 Time Picker Dialogs
        if (showStartTimePicker) {
            val pickerState = rememberTimePickerState(
                initialHour = startHour,
                initialMinute = startMinute,
                is24Hour = is24HourFormat
            )
            AlertDialog(
                onDismissRequest = { showStartTimePicker = false },
                containerColor = DarkSurface,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = DarkPrimary)
                        Text("Select Start Time", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                },
                text = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TimePicker(
                            state = pickerState,
                            colors = TimePickerDefaults.colors(
                                clockDialColor = DarkBackground,
                                selectorColor = DarkPrimary,
                                periodSelectorSelectedContainerColor = DarkPrimary,
                                periodSelectorSelectedContentColor = Color.Black,
                                periodSelectorUnselectedContainerColor = DarkBackground,
                                periodSelectorUnselectedContentColor = Color.White,
                                timeSelectorSelectedContainerColor = DarkPrimary,
                                timeSelectorSelectedContentColor = Color.Black,
                                timeSelectorUnselectedContainerColor = DarkBackground,
                                timeSelectorUnselectedContentColor = Color.White
                            )
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            startHour = pickerState.hour
                            startMinute = pickerState.minute
                            showStartTimePicker = false
                            // Auto-adjust end time if end <= start
                            if (endHour * 60 + endMinute <= pickerState.hour * 60 + pickerState.minute) {
                                val nextMins = (pickerState.hour * 60 + pickerState.minute + 50) % 1440
                                endHour = nextMins / 60
                                endMinute = nextMins % 60
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary, contentColor = Color(0xFF0C0C0E))
                    ) {
                        Text("Set Start Time", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showStartTimePicker = false }) {
                        Text("Cancel", color = Color.White)
                    }
                }
            )
        }

        if (showEndTimePicker) {
            val pickerState = rememberTimePickerState(
                initialHour = endHour,
                initialMinute = endMinute,
                is24Hour = is24HourFormat
            )
            AlertDialog(
                onDismissRequest = { showEndTimePicker = false },
                containerColor = DarkSurface,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = DarkPrimary)
                        Text("Select End Time", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                },
                text = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TimePicker(
                            state = pickerState,
                            colors = TimePickerDefaults.colors(
                                clockDialColor = DarkBackground,
                                selectorColor = DarkPrimary,
                                periodSelectorSelectedContainerColor = DarkPrimary,
                                periodSelectorSelectedContentColor = Color.Black,
                                periodSelectorUnselectedContainerColor = DarkBackground,
                                periodSelectorUnselectedContentColor = Color.White,
                                timeSelectorSelectedContainerColor = DarkBackground,
                                timeSelectorSelectedContentColor = Color.White,
                                timeSelectorUnselectedContainerColor = DarkBackground,
                                timeSelectorUnselectedContentColor = Color.White
                            )
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            endHour = pickerState.hour
                            endMinute = pickerState.minute
                            showEndTimePicker = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary, contentColor = Color(0xFF0C0C0E))
                    ) {
                        Text("Set End Time", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEndTimePicker = false }) {
                        Text("Cancel", color = Color.White)
                    }
                }
            )
        }
    }

    if (showNotificationRequestDialog) {
        val context = LocalContext.current
        AlertDialog(
            onDismissRequest = { showNotificationRequestDialog = false },
            containerColor = AppleSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    "“CampusFlow” Would Like to Send You Notifications",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center,
                    color = ApplePrimary,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Text(
                    "Reminders, class alarms, and syllabus alerts depend on notifications. Enable them to keep your college schedule automatically synchronized.",
                    fontSize = 13.sp,
                    color = AppleTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotificationRequestDialog = false
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            android.widget.Toast.makeText(
                                context,
                                "Notifications Enabled Successfully! Customize in Profile anytime.",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Allow", fontWeight = FontWeight.Bold, color = ApplePrimary, fontSize = 16.sp)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showNotificationRequestDialog = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Don't Allow", color = AppleTextTertiary, fontSize = 14.sp)
                }
            }
        )
    }

    // Onboarding Guide Modal Overlay
    if (showOnboardingGuide) {
        com.example.ui.components.TimetableOnboardingOverlay(
            onDismiss = {
                viewModel.markTimetableOnboardingSeen()
                showOnboardingGuide = false
            },
            onOpenScanner = {
                viewModel.markTimetableOnboardingSeen()
                showOnboardingGuide = false
                showScanDialog = true
                scannerFeedbackMessage = ""
            },
            onOpenManualAdd = {
                viewModel.markTimetableOnboardingSeen()
                showOnboardingGuide = false
                editingEntry = null
                showManualDialog = true
            }
        )
    }
}

// --- Image processing helpers for Multimodal Timetable scan ---

fun uriToBase64(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            val bytes = inputStream.readBytes()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
    } catch (e: Exception) {
        null
    }
}

fun bitmapToBase64(bitmap: Bitmap): String? {
    return try {
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
        val bytes = outputStream.toByteArray()
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (e: Exception) {
        null
    }
}

fun createDemoTimetableBitmap(): Bitmap {
    val bitmap = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint()
    
    // Draw background
    paint.color = AndroidColor.DKGRAY
    canvas.drawRect(0f, 0f, 800f, 600f, paint)
    
    // Draw Title
    paint.color = AndroidColor.WHITE
    paint.textSize = 32f
    paint.isAntiAlias = true
    canvas.drawText("UNIVERSITY CLASS SCHEDULE - SEMESTER 4", 50f, 60f, paint)
    
    // Draw table headers
    paint.textSize = 24f
    paint.color = AndroidColor.CYAN
    canvas.drawText("Day", 50f, 130f, paint)
    canvas.drawText("Time", 200f, 130f, paint)
    canvas.drawText("Subject", 400f, 130f, paint)
    canvas.drawText("Teacher", 650f, 130f, paint)
    
    // Draw line
    paint.color = AndroidColor.GRAY
    canvas.drawLine(40f, 150f, 760f, 150f, paint)
    
    // Rows
    paint.color = AndroidColor.WHITE
    paint.textSize = 20f
    
    // Row 1
    canvas.drawText("Monday", 50f, 200f, paint)
    canvas.drawText("09:00 - 10:30", 200f, 200f, paint)
    canvas.drawText("Machine Learning", 400f, 200f, paint)
    canvas.drawText("Dr. Turing", 650f, 200f, paint)
    
    // Row 2
    canvas.drawText("Monday", 50f, 260f, paint)
    canvas.drawText("11:00 - 12:30", 200f, 260f, paint)
    canvas.drawText("Computer Networks", 400f, 260f, paint)
    canvas.drawText("Prof. Kleinrock", 650f, 260f, paint)
    
    // Row 3
    canvas.drawText("Wednesday", 50f, 320f, paint)
    canvas.drawText("10:00 - 11:30", 200f, 320f, paint)
    canvas.drawText("Database Systems", 400f, 320f, paint)
    canvas.drawText("Dr. Codd", 650f, 320f, paint)
    
    // Row 4
    canvas.drawText("Friday", 50f, 380f, paint)
    canvas.drawText("14:00 - 15:30", 200f, 380f, paint)
    canvas.drawText("Cyber Security", 400f, 380f, paint)
    canvas.drawText("Prof. Shamir", 650f, 380f, paint)
    
    return bitmap
}

// --- Time formatting & parsing helpers ---

fun parseTimeToHourMinute(timeStr: String): Pair<Int, Int> {
    val trimmed = timeStr.trim().uppercase()
    try {
        val isPm = trimmed.contains("PM")
        val isAm = trimmed.contains("AM")
        val clean = trimmed.replace("AM", "").replace("PM", "").trim()
        val parts = clean.split(":")
        if (parts.size >= 2) {
            var hour = parts[0].trim().toIntOrNull() ?: 9
            val min = parts[1].trim().toIntOrNull() ?: 0
            if (isPm && hour < 12) hour += 12
            if (isAm && hour == 12) hour = 0
            return Pair(hour.coerceIn(0, 23), min.coerceIn(0, 59))
        }
    } catch (e: Exception) {
        // Fallback
    }
    return Pair(9, 0)
}

fun formatTimeForDisplay(hour: Int, minute: Int, is24Hour: Boolean): String {
    val cal = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, hour)
        set(java.util.Calendar.MINUTE, minute)
    }
    val pattern = if (is24Hour) "HH:mm" else "hh:mm a"
    val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault())
    return sdf.format(cal.time)
}

fun formatTimeForStorage(hour: Int, minute: Int, is24Hour: Boolean): String {
    return formatTimeForDisplay(hour, minute, is24Hour)
}

fun formatDisplayTime(timeStr: String, is24Hour: Boolean): String {
    val (h, m) = parseTimeToHourMinute(timeStr)
    return formatTimeForDisplay(h, m, is24Hour)
}

