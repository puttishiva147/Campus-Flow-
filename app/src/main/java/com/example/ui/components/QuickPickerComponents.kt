package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

/**
 * High-precision, one-tap Date Selector component.
 * Allows instant selection via preset chips (Today, Tomorrow, In 3 Days, Next Week, etc.)
 * or an interactive visual Calendar DatePicker dialog in a single tap.
 */
@Composable
fun OneTapDateSelector(
    selectedDateString: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Select Date",
    accentColor: Color = ApplePrimary
) {
    val context = LocalContext.current
    val sdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val displayFormat = remember { SimpleDateFormat("EEE, MMM d, yyyy", Locale.US) }

    // Parse current date to set calendar picker defaults
    val calendar = remember(selectedDateString) {
        Calendar.getInstance().apply {
            if (selectedDateString.isNotBlank()) {
                try {
                    val parsed = sdf.parse(selectedDateString)
                    if (parsed != null) time = parsed
                } catch (_: Exception) {}
            }
        }
    }

    // Relative days calculation (e.g. "Today", "Tomorrow", "In 4 days")
    val relativeLabel = remember(selectedDateString) {
        if (selectedDateString.isBlank()) ""
        else {
            try {
                val targetDate = sdf.parse(selectedDateString)
                val todayDate = sdf.parse(sdf.format(Date()))
                if (targetDate != null && todayDate != null) {
                    val diffDays = ((targetDate.time - todayDate.time) / (1000 * 60 * 60 * 24)).toInt()
                    when (diffDays) {
                        0 -> "Today"
                        1 -> "Tomorrow"
                        in 2..365 -> "In $diffDays days"
                        -1 -> "Yesterday"
                        else -> "$diffDays days ago"
                    }
                } else ""
            } catch (_: Exception) {
                ""
            }
        }
    }

    val formattedDisplayDate = remember(selectedDateString) {
        if (selectedDateString.isBlank()) "Tap to select date"
        else {
            try {
                val d = sdf.parse(selectedDateString)
                if (d != null) displayFormat.format(d) else selectedDateString
            } catch (_: Exception) {
                selectedDateString
            }
        }
    }

    fun openDatePicker() {
        val y = calendar.get(Calendar.YEAR)
        val m = calendar.get(Calendar.MONTH)
        val d = calendar.get(Calendar.DAY_OF_MONTH)
        DatePickerDialog(context, { _, year, month, dayOfMonth ->
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, dayOfMonth)
            }
            onDateSelected(sdf.format(cal.time))
        }, y, m, d).show()
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Label with relative badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (relativeLabel.isNotBlank()) {
                Surface(
                    color = accentColor.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = relativeLabel,
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Primary interactive card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { openDatePicker() }
                .border(1.dp, if (selectedDateString.isNotBlank()) accentColor.copy(alpha = 0.5f) else AppleBorderLight, RoundedCornerShape(14.dp)),
            shape = RoundedCornerShape(14.dp),
            color = AppleSurface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = "Pick Date",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = formattedDisplayDate,
                            color = if (selectedDateString.isNotBlank()) Color.White else DarkTextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (selectedDateString.isNotBlank()) selectedDateString else "No date selected",
                            color = DarkTextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AppleSystemGray
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.EditCalendar, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
                        Text("Calendar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // One-Tap Quick Date Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val presets = listOf(
                "Today" to 0,
                "Tomorrow" to 1,
                "+3 Days" to 3,
                "+1 Week" to 7,
                "+2 Weeks" to 14,
                "+1 Month" to 30
            )

            presets.forEach { (chipTitle, daysToAdd) ->
                val presetCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, daysToAdd) }
                val presetDateStr = sdf.format(presetCal.time)
                val isSelected = selectedDateString == presetDateStr

                FilterChip(
                    selected = isSelected,
                    onClick = { onDateSelected(presetDateStr) },
                    label = {
                        Text(
                            text = chipTitle,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor,
                        selectedLabelColor = Color(0xFF0C0C0E),
                        containerColor = AppleSystemGray,
                        labelColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        borderColor = if (isSelected) accentColor else AppleBorderLight,
                        selectedBorderColor = accentColor,
                        enabled = true,
                        selected = isSelected
                    )
                )
            }

            // Quick Calendar Picker Chip
            AssistChip(
                onClick = { openDatePicker() },
                label = { Text("Pick 📅", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = AppleSystemGray,
                    labelColor = accentColor
                ),
                border = AssistChipDefaults.assistChipBorder(borderColor = accentColor.copy(alpha = 0.5f), enabled = true)
            )
        }
    }
}

/**
 * High-precision, one-tap Time Selector component.
 * Allows instant selection via preset chips (08:00, 09:00, 10:00, 01:30 PM, etc.)
 * or an interactive visual TimePickerDialog in a single tap.
 */
@Composable
fun OneTapTimeSelector(
    selectedTimeString: String,
    onTimeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Select Time",
    accentColor: Color = ApplePrimary
) {
    val context = LocalContext.current

    val initialHour = remember(selectedTimeString) {
        if (selectedTimeString.contains(":")) {
            selectedTimeString.split(":").getOrNull(0)?.toIntOrNull() ?: 10
        } else 10
    }
    val initialMinute = remember(selectedTimeString) {
        if (selectedTimeString.contains(":")) {
            selectedTimeString.split(":").getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        } else 0
    }

    fun openTimePicker() {
        TimePickerDialog(context, { _, hourOfDay, minute ->
            val formatted = String.format(Locale.US, "%02d:%02d", hourOfDay, minute)
            onTimeSelected(formatted)
        }, initialHour, initialMinute, false).show()
    }

    val displayTime = remember(selectedTimeString) {
        if (selectedTimeString.isBlank()) "Tap to select time"
        else {
            try {
                val parts = selectedTimeString.split(":")
                val h = parts[0].toInt()
                val m = parts[1].toInt()
                val period = if (h >= 12) "PM" else "AM"
                val h12 = if (h == 0) 12 else if (h > 12) h - 12 else h
                String.format(Locale.US, "%02d:%02d %s", h12, m, period)
            } catch (_: Exception) {
                selectedTimeString
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )

        // Primary interactive card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { openTimePicker() }
                .border(1.dp, if (selectedTimeString.isNotBlank()) accentColor.copy(alpha = 0.5f) else AppleBorderLight, RoundedCornerShape(14.dp)),
            shape = RoundedCornerShape(14.dp),
            color = AppleSurface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Pick Time",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = displayTime,
                            color = if (selectedTimeString.isNotBlank()) Color.White else DarkTextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (selectedTimeString.isNotBlank()) "24-hr: $selectedTimeString" else "No time set",
                            color = DarkTextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AppleSystemGray
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.AccessTime, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
                        Text("Clock", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Quick Preset Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val presets = listOf(
                "08:00 AM" to "08:00",
                "09:00 AM" to "09:00",
                "10:00 AM" to "10:00",
                "11:30 AM" to "11:30",
                "01:30 PM" to "13:30",
                "02:00 PM" to "14:00",
                "03:30 PM" to "15:30",
                "05:00 PM" to "17:00"
            )

            presets.forEach { (chipTitle, timeVal) ->
                val isSelected = selectedTimeString == timeVal
                FilterChip(
                    selected = isSelected,
                    onClick = { onTimeSelected(timeVal) },
                    label = {
                        Text(
                            text = chipTitle,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor,
                        selectedLabelColor = Color(0xFF0C0C0E),
                        containerColor = AppleSystemGray,
                        labelColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        borderColor = if (isSelected) accentColor else AppleBorderLight,
                        selectedBorderColor = accentColor,
                        enabled = true,
                        selected = isSelected
                    )
                )
            }

            AssistChip(
                onClick = { openTimePicker() },
                label = { Text("Clock ⏰", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = AppleSystemGray,
                    labelColor = accentColor
                ),
                border = AssistChipDefaults.assistChipBorder(borderColor = accentColor.copy(alpha = 0.5f), enabled = true)
            )
        }
    }
}

/**
 * One-Tap Category / Type Selector component.
 * Allows quick one-tap selection of category (e.g. Midterm, Quiz, Final, Homework, Lab)
 * or typing a custom category if requested.
 */
@Composable
fun OneTapTypeSelector(
    selectedType: String,
    onTypeSelected: (String) -> Unit,
    types: List<String>,
    modifier: Modifier = Modifier,
    label: String = "Select Type",
    accentColor: Color = ApplePrimary,
    allowCustom: Boolean = true
) {
    var showCustomInput by remember { mutableStateOf(false) }
    var customText by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (selectedType.isNotBlank()) {
                Text(
                    text = "Selected: $selectedType",
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            types.forEach { typeOption ->
                val isSelected = selectedType.equals(typeOption, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        showCustomInput = false
                        onTypeSelected(typeOption)
                    },
                    label = {
                        Text(
                            text = typeOption,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor,
                        selectedLabelColor = Color(0xFF0C0C0E),
                        containerColor = AppleSystemGray,
                        labelColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        borderColor = if (isSelected) accentColor else AppleBorderLight,
                        selectedBorderColor = accentColor,
                        enabled = true,
                        selected = isSelected
                    )
                )
            }

            if (allowCustom) {
                FilterChip(
                    selected = showCustomInput || (!types.contains(selectedType) && selectedType.isNotBlank()),
                    onClick = { showCustomInput = true },
                    label = { Text("+ Custom", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor,
                        selectedLabelColor = Color(0xFF0C0C0E),
                        containerColor = AppleSystemGray,
                        labelColor = accentColor
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        borderColor = accentColor.copy(alpha = 0.5f),
                        selectedBorderColor = accentColor,
                        enabled = true,
                        selected = showCustomInput
                    )
                )
            }
        }

        if (showCustomInput) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customText,
                    onValueChange = {
                        customText = it
                        if (it.isNotBlank()) onTypeSelected(it.trim())
                    },
                    placeholder = { Text("Enter custom type...", color = DarkTextSecondary, fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = AppleBorderLight,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
                IconButton(
                    onClick = { showCustomInput = false },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Done", tint = accentColor)
                }
            }
        }
    }
}

/**
 * One-Tap Subject/Course quick selector chips.
 * Populates chips from enrolled / existing courses so users don't have to manually type names.
 */
@Composable
fun OneTapSubjectChips(
    selectedSubject: String,
    onSubjectSelected: (String) -> Unit,
    courses: List<String>,
    modifier: Modifier = Modifier,
    accentColor: Color = ApplePrimary
) {
    if (courses.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Quick Select Enrolled Subject:",
            color = DarkTextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            courses.forEach { course ->
                val isSelected = selectedSubject.equals(course, ignoreCase = true)
                AssistChip(
                    onClick = { onSubjectSelected(course) },
                    label = {
                        Text(
                            text = course,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (isSelected) accentColor else AppleSystemGray,
                        labelColor = if (isSelected) Color(0xFF0C0C0E) else Color.White
                    ),
                    border = AssistChipDefaults.assistChipBorder(
                        borderColor = if (isSelected) accentColor else AppleBorderLight,
                        enabled = true
                    )
                )
            }
        }
    }
}
