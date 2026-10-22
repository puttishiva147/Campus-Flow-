package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.*
import com.example.ui.util.rememberHapticHelper
import com.example.ui.viewmodel.ParsedTimetableEntry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyTimetableReviewDialog(
    initialEntries: List<ParsedTimetableEntry>,
    onDismiss: () -> Unit,
    onSaveConfirmed: (List<ParsedTimetableEntry>, Boolean) -> Unit,
    onRescanRequested: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticHelper()
    val daysOfWeekNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    // Working state: list of mutable entries
    var entriesList by remember(initialEntries) {
        mutableStateOf(initialEntries.map { it.copy() })
    }

    var selectedDayIndex by remember { mutableIntStateOf(0) } // 0 = Mon, ..., 6 = Sun
    var clearExistingSchedule by remember { mutableStateOf(true) }

    // Dialog state for adding or editing an entry manually in this review
    var editingEntryIndex by remember { mutableStateOf<Int?>(null) }
    var isAddingNewToDay by remember { mutableStateOf(false) }

    val currentDayNumber = selectedDayIndex + 1
    val currentDayClasses = entriesList.filter { it.getEffectiveDayOfWeek() == currentDayNumber }
    val totalClassesCount = entriesList.size
    val daysWithClassesCount = daysOfWeekNames.indices.count { idx ->
        entriesList.any { it.getEffectiveDayOfWeek() == idx + 1 }
    }
    val needsReviewCount = entriesList.count { it.needsReview }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .testTag("weekly_timetable_review_dialog"),
            shape = RoundedCornerShape(20.dp),
            color = AppleSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header Bar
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
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(DarkPrimary.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FactCheck,
                                contentDescription = null,
                                tint = DarkPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column {
                            Text(
                                text = "Review Weekly Timetable",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "$totalClassesCount classes detected across $daysWithClassesCount days",
                                fontSize = 12.sp,
                                color = DarkTextSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_review_dialog_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = DarkTextSecondary
                        )
                    }
                }

                if (needsReviewCount > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = Color(0x26F59E0B),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66F59E0B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "$needsReviewCount class slots need your review. Verify subject or timings below before saving.",
                                color = Color(0xFFF59E0B),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Day Selection Tabs with Class Counts
                ScrollableTabRow(
                    selectedTabIndex = selectedDayIndex,
                    containerColor = AppleCardBg,
                    contentColor = Color.White,
                    edgePadding = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .testTag("review_day_tabs")
                ) {
                    daysOfWeekNames.forEachIndexed { idx, name ->
                        val count = entriesList.count { it.getEffectiveDayOfWeek() == idx + 1 }
                        val hasReview = entriesList.any { it.getEffectiveDayOfWeek() == idx + 1 && it.needsReview }
                        Tab(
                            selected = selectedDayIndex == idx,
                            onClick = {
                                haptic.click()
                                selectedDayIndex = idx
                            },
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = name.substring(0, 3),
                                        fontWeight = if (selectedDayIndex == idx) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 13.sp
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selectedDayIndex == idx) DarkPrimary else Color(0x33FFFFFF)
                                    ) {
                                        Text(
                                            text = "$count",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selectedDayIndex == idx) Color(0xFF0C0C0E) else Color.White,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                    if (hasReview) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFF59E0B))
                                        )
                                    }
                                }
                            },
                            selectedContentColor = DarkPrimary,
                            unselectedContentColor = DarkTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Classes List for the selected day
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (currentDayClasses.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventAvailable,
                                contentDescription = null,
                                tint = DarkTextSecondary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No classes detected for ${daysOfWeekNames[selectedDayIndex]}",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "If you have lectures on this day, tap below to add them.",
                                color = DarkTextSecondary,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = {
                                    haptic.click()
                                    isAddingNewToDay = true
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkPrimary),
                                border = androidx.compose.foundation.BorderStroke(1.dp, DarkPrimary.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Class to ${daysOfWeekNames[selectedDayIndex]}")
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(currentDayClasses) { _, classItem ->
                                ReviewClassCard(
                                    entry = classItem,
                                    onUpdate = { updated ->
                                        entriesList = entriesList.map {
                                            if (it == classItem) updated else it
                                        }
                                    },
                                    onDelete = {
                                        haptic.click()
                                        entriesList = entriesList.filter { it != classItem }
                                    }
                                )
                            }

                            item {
                                OutlinedButton(
                                    onClick = {
                                        haptic.click()
                                        isAddingNewToDay = true
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkPrimary),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, DarkPrimary.copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Another Class to ${daysOfWeekNames[selectedDayIndex]}")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom Controls: Clear Existing Toggle & Save Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { clearExistingSchedule = !clearExistingSchedule }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = clearExistingSchedule,
                        onCheckedChange = { clearExistingSchedule = it },
                        colors = CheckboxDefaults.colors(checkedColor = DarkPrimary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Replace existing timetable with this weekly schedule",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            haptic.click()
                            onRescanRequested()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rescan", fontSize = 13.sp)
                    }

                    Button(
                        onClick = {
                            haptic.success()
                            onSaveConfirmed(entriesList, clearExistingSchedule)
                        },
                        enabled = entriesList.isNotEmpty(),
                        modifier = Modifier
                            .weight(1.8f)
                            .height(48.dp)
                            .testTag("confirm_save_weekly_timetable_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DarkPrimary,
                            contentColor = Color(0xFF0C0C0E)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Save Weekly Timetable",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }

    // Modal to add a new class directly to current day
    if (isAddingNewToDay) {
        AddClassReviewSubDialog(
            dayName = daysOfWeekNames[selectedDayIndex],
            dayOfWeek = currentDayNumber,
            onDismiss = { isAddingNewToDay = false },
            onAdd = { newEntry ->
                entriesList = entriesList + newEntry
                isAddingNewToDay = false
            }
        )
    }
}

@Composable
private fun ReviewClassCard(
    entry: ParsedTimetableEntry,
    onUpdate: (ParsedTimetableEntry) -> Unit,
    onDelete: () -> Unit
) {
    var subject by remember(entry.subject) { mutableStateOf(entry.subject ?: "") }
    var startTime by remember(entry.startTime) { mutableStateOf(entry.startTime ?: "09:00") }
    var endTime by remember(entry.endTime) { mutableStateOf(entry.endTime ?: "09:50") }
    var classroom by remember(entry.classroom) { mutableStateOf(entry.classroom ?: "") }
    var teacher by remember(entry.teacher) { mutableStateOf(entry.teacher ?: "") }
    var type by remember(entry.type) { mutableStateOf(entry.type ?: "Lecture") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AppleCardBg),
        shape = RoundedCornerShape(14.dp),
        border = if (entry.needsReview) androidx.compose.foundation.BorderStroke(1.dp, Color(0x80F59E0B)) else CardDefaults.outlinedCardBorder()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header Row: Time badge, Type tag, and Delete Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = Color(0x33FFFFFF),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "$startTime – $endTime",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    val typeColor = when (type) {
                        "Practical" -> DarkSecondary
                        "Break" -> DarkTertiary
                        "Free Period" -> Color(0xFF10B981)
                        else -> DarkPrimary
                    }
                    Surface(
                        color = typeColor.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = type,
                            color = typeColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    if (entry.needsReview) {
                        Surface(
                            color = Color(0x33F59E0B),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "⚠️ Review",
                                color = Color(0xFFF59E0B),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remove class",
                        tint = ColorError,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Subject TextField
            OutlinedTextField(
                value = subject,
                onValueChange = {
                    subject = it
                    onUpdate(entry.copy(subject = it, needsReview = false))
                },
                label = { Text("Subject / Course Name", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = Color.White),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = DarkPrimary,
                    unfocusedBorderColor = Color(0x33FFFFFF)
                )
            )

            // Start & End Time Inputs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = startTime,
                    onValueChange = {
                        startTime = it
                        onUpdate(entry.copy(startTime = it, needsReview = false))
                    },
                    label = { Text("Start Time", fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DarkPrimary,
                        unfocusedBorderColor = Color(0x33FFFFFF)
                    )
                )

                OutlinedTextField(
                    value = endTime,
                    onValueChange = {
                        endTime = it
                        onUpdate(entry.copy(endTime = it, needsReview = false))
                    },
                    label = { Text("End Time", fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DarkPrimary,
                        unfocusedBorderColor = Color(0x33FFFFFF)
                    )
                )
            }

            // Room and Teacher Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = classroom,
                    onValueChange = {
                        classroom = it
                        onUpdate(entry.copy(classroom = it))
                    },
                    label = { Text("Room / Lab", fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DarkPrimary,
                        unfocusedBorderColor = Color(0x33FFFFFF)
                    )
                )

                OutlinedTextField(
                    value = teacher,
                    onValueChange = {
                        teacher = it
                        onUpdate(entry.copy(teacher = it))
                    },
                    label = { Text("Instructor", fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DarkPrimary,
                        unfocusedBorderColor = Color(0x33FFFFFF)
                    )
                )
            }

            // Class Type Selector Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val types = listOf("Lecture", "Practical", "Break", "Free Period")
                types.forEach { t ->
                    FilterChip(
                        selected = type.equals(t, ignoreCase = true),
                        onClick = {
                            type = t
                            onUpdate(entry.copy(type = t))
                        },
                        label = { Text(t, fontSize = 10.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DarkPrimary,
                            selectedLabelColor = Color(0xFF0C0C0E),
                            labelColor = DarkTextSecondary
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun AddClassReviewSubDialog(
    dayName: String,
    dayOfWeek: Int,
    onDismiss: () -> Unit,
    onAdd: (ParsedTimetableEntry) -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("09:00") }
    var endTime by remember { mutableStateOf("09:50") }
    var classroom by remember { mutableStateOf("") }
    var teacher by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("Lecture") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add Class to $dayName", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DarkPrimary,
                        unfocusedBorderColor = Color(0x33FFFFFF)
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("Start (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DarkPrimary,
                            unfocusedBorderColor = Color(0x33FFFFFF)
                        )
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("End (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DarkPrimary,
                            unfocusedBorderColor = Color(0x33FFFFFF)
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = classroom,
                        onValueChange = { classroom = it },
                        label = { Text("Room") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DarkPrimary,
                            unfocusedBorderColor = Color(0x33FFFFFF)
                        )
                    )
                    OutlinedTextField(
                        value = teacher,
                        onValueChange = { teacher = it },
                        label = { Text("Teacher") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DarkPrimary,
                            unfocusedBorderColor = Color(0x33FFFFFF)
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Lecture", "Practical", "Break", "Free Period").forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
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
                onClick = {
                    if (subject.isNotBlank()) {
                        onAdd(
                            ParsedTimetableEntry(
                                subject = subject.trim(),
                                dayOfWeek = dayOfWeek,
                                startTime = startTime.trim(),
                                endTime = endTime.trim(),
                                classroom = classroom.trim(),
                                teacher = teacher.trim(),
                                type = type,
                                day = dayName,
                                needsReview = false
                            )
                        )
                    }
                },
                enabled = subject.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary, contentColor = Color(0xFF0C0C0E))
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = DarkTextSecondary)
            }
        },
        containerColor = AppleSurface
    )
}
