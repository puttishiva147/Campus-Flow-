package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AcademicTask
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LottieScanningIndicator
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import com.example.util.AcademicDetectionResult
import java.io.InputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcademicPrivacyDashboardScreen(
    viewModel: CampusFlowViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config by viewModel.detectionConfig.collectAsState()
    val academicTasks by viewModel.academicTasks.collectAsState()
    val isProcessing by viewModel.isProcessingAcademicDetection.collectAsState()
    val lastResult by viewModel.lastDetectionResult.collectAsState()
    val pendingAmbiguousTask by viewModel.ambiguousTaskPendingConfirmation.collectAsState()
    val detectionLogs by viewModel.academicDetectionLogs.collectAsState()

    var showChangeGroupDialog by remember { mutableStateOf(false) }
    var showRevokeConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteAllTasksConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteAllDataConfirmDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var showTestSimulatorDialog by remember { mutableStateOf(false) }

    var testTextInput by remember { mutableStateOf("DBMS Assignment 2 submit by 28 August.") }
    var customGroupNameInput by remember { mutableStateOf(config.selectedSourceGroup) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                viewModel.processImageOrPdfForAcademicDetection(
                    bitmap = bitmap,
                    pdfText = null,
                    onComplete = { res ->
                        when (res) {
                            is AcademicDetectionResult.Success -> {
                                Toast.makeText(context, "Academic deadline detected successfully!", Toast.LENGTH_SHORT).show()
                            }
                            is AcademicDetectionResult.Ambiguous -> {
                                Toast.makeText(context, "Deadline requires confirmation.", Toast.LENGTH_SHORT).show()
                            }
                            is AcademicDetectionResult.NoAcademicContent -> {
                                Toast.makeText(context, "No academic information found in screenshot.", Toast.LENGTH_SHORT).show()
                            }
                            is AcademicDetectionResult.PermissionRevokedOrDisabled -> {
                                Toast.makeText(context, "Permission is OFF. Enable detection first.", Toast.LENGTH_SHORT).show()
                            }
                            is AcademicDetectionResult.Error -> {
                                Toast.makeText(context, "Processing error: ${res.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to load image: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = ApplePrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Academic Detection & Privacy",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleTextPrimary
                            )
                            Text(
                                text = "Privacy-First Smart Deadline Organizer",
                                fontSize = 11.sp,
                                color = AppleTextTertiary
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("privacy_dashboard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = ApplePrimary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showPrivacyPolicyDialog = true },
                        modifier = Modifier.testTag("privacy_policy_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Policy,
                            contentDescription = "Privacy Policy",
                            tint = ApplePrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppleBackground,
                    titleContentColor = AppleTextPrimary
                )
            )
        },
        containerColor = AppleBackground
    ) { paddingValues ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 40.dp)
        ) {
            // 1. Mandatory Privacy Assurance Banner
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = ApplePrimary.copy(alpha = 0.08f)
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ApplePrimary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(ApplePrimary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = "Privacy Shield",
                                    tint = ApplePrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Privacy Commitment",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleTextPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // EXACT prompt mandatory notice
                        Text(
                            text = "“Campus Flow only detects academic information such as subjects, assignments, practicals, projects, exams and submission dates. Personal information is not collected or stored.”",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = AppleTextSecondary,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ColorSuccess.copy(alpha = 0.15f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("✓ What is Processed", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ColorSuccess)
                                    Text("Subjects, Due Dates, Tasks, Practicals, Exams", fontSize = 10.sp, color = AppleTextSecondary)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ColorError.copy(alpha = 0.15f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("✕ Never Collected", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ColorError)
                                    Text("Phone numbers, Senders, Private chats, Contacts", fontSize = 10.sp, color = AppleTextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Connected Source & Master Opt-In Controls
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Connected Academic Source",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleTextPrimary
                            )
                            IconButton(
                                onClick = {
                                    customGroupNameInput = config.selectedSourceGroup
                                    showChangeGroupDialog = true
                                },
                                modifier = Modifier.testTag("change_group_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Change Group", tint = ApplePrimary)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AppleGlassBg,
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Groups,
                                        contentDescription = null,
                                        tint = ApplePrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Selected Group",
                                            fontSize = 11.sp,
                                            color = AppleTextTertiary
                                        )
                                        Text(
                                            text = config.selectedSourceGroup,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = AppleTextPrimary
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (config.isPermissionGranted) ColorSuccess.copy(alpha = 0.2f) else ColorError.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = if (config.isPermissionGranted) "Permission: ON" else "Permission: OFF",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (config.isPermissionGranted) ColorSuccess else ColorError,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Controls List
                        // 1. Master Allow Academic Detection Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Allow Academic Detection",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppleTextPrimary
                                )
                                Text(
                                    text = "Opt-in to process academic deadlines from ${config.selectedSourceGroup}",
                                    fontSize = 12.sp,
                                    color = AppleTextSecondary
                                )
                            }
                            Switch(
                                checked = config.isPermissionGranted,
                                onCheckedChange = { granted ->
                                    viewModel.setAcademicDetectionPermission(granted)
                                    if (granted) {
                                        viewModel.setAcademicDetectionEnabled(true)
                                    }
                                },
                                modifier = Modifier.testTag("allow_academic_detection_switch")
                            )
                        }

                        Divider(modifier = Modifier.padding(vertical = 10.dp), color = AppleBorderGlass)

                        // 2. Detection ON/OFF
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Academic Detection Active",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppleTextPrimary
                                )
                                Text(
                                    text = "Analyze latest content for assignments and exams",
                                    fontSize = 12.sp,
                                    color = AppleTextSecondary
                                )
                            }
                            Switch(
                                checked = config.isDetectionEnabled && config.isPermissionGranted,
                                enabled = config.isPermissionGranted,
                                onCheckedChange = { enabled ->
                                    viewModel.setAcademicDetectionEnabled(enabled)
                                },
                                modifier = Modifier.testTag("academic_detection_active_switch")
                            )
                        }

                        Divider(modifier = Modifier.padding(vertical = 10.dp), color = AppleBorderGlass)

                        // 3. Notifications ON/OFF
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Deadline Notifications",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppleTextPrimary
                                )
                                Text(
                                    text = "Receive reminders before detected deadlines",
                                    fontSize = 12.sp,
                                    color = AppleTextSecondary
                                )
                            }
                            Switch(
                                checked = config.areNotificationsEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.setAcademicNotificationsEnabled(enabled)
                                },
                                modifier = Modifier.testTag("deadline_notifications_switch")
                            )
                        }

                        if (config.areNotificationsEnabled) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Reminder Timing",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AppleTextTertiary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "3_days_before" to "3 Days Before",
                                    "1_day_before" to "1 Day Before",
                                    "on_due_date" to "On Due Date"
                                ).forEach { (timingKey, label) ->
                                    val isSelected = config.reminderTiming == timingKey
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { viewModel.setAcademicReminderTiming(timingKey) },
                                        label = { Text(label, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ApplePrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Test & Ingestion Actions (Process latest message, screenshot, or PDF)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Test & Analyze Academic Content",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleTextPrimary
                        )
                        Text(
                            text = "Test the privacy pipeline on sample messages, screenshots, or PDFs from ${config.selectedSourceGroup}.",
                            fontSize = 12.sp,
                            color = AppleTextSecondary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showTestSimulatorDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("test_message_detection_button")
                            ) {
                                Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test Message", fontSize = 12.sp)
                            }

                            OutlinedButton(
                                onClick = { imagePickerLauncher.launch("image/*") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("upload_screenshot_detection_button")
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Screenshot/PDF", fontSize = 12.sp)
                            }
                        }

                        if (isProcessing) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AppleGlassBg,
                                border = androidx.compose.foundation.BorderStroke(1.dp, ApplePrimary.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                LottieScanningIndicator(
                                    title = "CampusFlow On-Device Detection Running",
                                    subtitle = "Scanning academic terms, stripping personal information, extracting deadlines",
                                    size = 90
                                )
                            }
                        }

                        // Display Last Detection Verification Result if present
                        lastResult?.let { res ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AppleGlassBg,
                                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    when (res) {
                                        is AcademicDetectionResult.Success -> {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ColorSuccess, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Academic Task Extracted", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ColorSuccess)
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text("Subject: ${res.academicTask.subject}", fontSize = 12.sp, color = AppleTextPrimary)
                                            Text("Task: ${res.academicTask.task} (${res.academicTask.type})", fontSize = 12.sp, color = AppleTextPrimary)
                                            Text("Due Date: ${res.academicTask.dueDate} at ${res.academicTask.dueTime}", fontSize = 12.sp, color = AppleTextPrimary)

                                            if (res.strippedPersonalItems.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = ColorError.copy(alpha = 0.15f)
                                                ) {
                                                    Text(
                                                        text = "Stripped & Discarded: ${res.strippedPersonalItems.joinToString(", ")}",
                                                        fontSize = 11.sp,
                                                        color = ColorError,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        is AcademicDetectionResult.Ambiguous -> {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Warning, contentDescription = null, tint = ColorWarning, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Ambiguous Deadline Detected", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ColorWarning)
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text("Task: ${res.suggestedTask.subject} - ${res.suggestedTask.task}", fontSize = 12.sp, color = AppleTextPrimary)
                                            Text("Reason: ${res.reason}", fontSize = 11.sp, color = AppleTextSecondary)
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Button(
                                                onClick = { viewModel.confirmAndSaveAcademicTask(res.suggestedTask) },
                                                colors = ButtonDefaults.buttonColors(containerColor = ColorWarning)
                                            ) {
                                                Text("Confirm and Save Task", fontSize = 12.sp)
                                            }
                                        }
                                        is AcademicDetectionResult.NoAcademicContent -> {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Info, contentDescription = null, tint = AppleTextTertiary, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("No Academic Content Found (Nothing Saved)", fontSize = 12.sp, color = AppleTextTertiary)
                                            }
                                        }
                                        is AcademicDetectionResult.PermissionRevokedOrDisabled -> {
                                            Text("Detection skipped: Permission is currently OFF.", fontSize = 12.sp, color = ColorError)
                                        }
                                        is AcademicDetectionResult.Error -> {
                                            Text("Error: ${res.message}", fontSize = 12.sp, color = ColorError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Detected Academic Tasks Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Detected Academic Tasks (${academicTasks.size})",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppleTextPrimary
                    )
                    if (academicTasks.isNotEmpty()) {
                        TextButton(
                            onClick = { showDeleteAllTasksConfirmDialog = true },
                            modifier = Modifier.testTag("delete_detected_tasks_button")
                        ) {
                            Text("Delete Tasks", color = ColorError, fontSize = 12.sp)
                        }
                    }
                }
            }

            // 5. Detected Academic Tasks List Items
            if (academicTasks.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.EventNote,
                        title = "No Academic Tasks Detected",
                        description = "Academic deadlines detected from ${config.selectedSourceGroup} will be neatly listed here with automatic reminders."
                    )
                }
            } else {
                items(academicTasks, key = { it.id }) { task ->
                    AcademicTaskItemCard(
                        task = task,
                        onDelete = { viewModel.deleteAcademicTask(task) }
                    )
                }
            }

            // 6. Data Hygiene & Revocation Actions
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Privacy & Data Hygiene",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleTextPrimary
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        // Revoke Permission Button
                        OutlinedButton(
                            onClick = { showRevokeConfirmDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ColorWarning),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ColorWarning),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("revoke_permission_button")
                        ) {
                            Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Revoke Permission & Stop Detection", fontWeight = FontWeight.SemiBold)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Delete All Detection Data Button
                        Button(
                            onClick = { showDeleteAllDataConfirmDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = ColorError),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("delete_all_detection_data_button")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Delete All Detection Data", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    // --- DIALOGS ---

    // 1. Change Selected Group Dialog
    if (showChangeGroupDialog) {
        AlertDialog(
            onDismissRequest = { showChangeGroupDialog = false },
            title = { Text("Change Selected Group") },
            text = {
                Column {
                    Text(
                        text = "Campus Flow will only process academic content from this specific source.",
                        fontSize = 13.sp,
                        color = AppleTextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val presets = listOf("FY B.Sc. CS", "SY B.Sc. CS", "Batch A WhatsApp", "Academic Telegram", "Class CS Channel")
                    Text("Select Preset:", fontSize = 11.sp, color = AppleTextTertiary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.take(3).forEach { preset ->
                            FilterChip(
                                selected = customGroupNameInput == preset,
                                onClick = { customGroupNameInput = preset },
                                label = { Text(preset, fontSize = 10.sp) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = customGroupNameInput,
                        onValueChange = { customGroupNameInput = it },
                        label = { Text("Group / Source Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("group_name_input_field")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (customGroupNameInput.isNotBlank()) {
                            viewModel.setSelectedDetectionSourceGroup(customGroupNameInput.trim())
                            showChangeGroupDialog = false
                            Toast.makeText(context, "Selected group updated", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.testTag("save_group_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangeGroupDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 2. Revoke Permission Confirmation Dialog
    if (showRevokeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRevokeConfirmDialog = false },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = ColorWarning) },
            title = { Text("Revoke Permission?") },
            text = {
                Text("Campus Flow will immediately stop processing messages or files from ${config.selectedSourceGroup}. No background or new content will be inspected.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.revokeAcademicDetectionAccess()
                        showRevokeConfirmDialog = false
                        Toast.makeText(context, "Permission revoked. Detection stopped.", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ColorWarning),
                    modifier = Modifier.testTag("confirm_revoke_button")
                ) {
                    Text("Revoke")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevokeConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 3. Delete All Tasks Confirmation Dialog
    if (showDeleteAllTasksConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllTasksConfirmDialog = false },
            title = { Text("Delete All Detected Tasks?") },
            text = { Text("This will permanently remove all auto-detected tasks from the database.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAllDetectedAcademicTasks()
                        showDeleteAllTasksConfirmDialog = false
                        Toast.makeText(context, "All detected tasks deleted", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ColorError),
                    modifier = Modifier.testTag("confirm_delete_tasks_button")
                ) {
                    Text("Delete Tasks")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllTasksConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 4. Delete All Detection Data Confirmation Dialog
    if (showDeleteAllDataConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDataConfirmDialog = false },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = ColorError) },
            title = { Text("Delete All Detection Data?") },
            text = {
                Text("This will purge all detected tasks, reset connected source permissions, and delete all logs. You will need to grant permission again to use academic detection.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAllDetectionDataAndConfig()
                        showDeleteAllDataConfirmDialog = false
                        Toast.makeText(context, "All detection data purged completely", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ColorError),
                    modifier = Modifier.testTag("confirm_delete_all_data_button")
                ) {
                    Text("Purge Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDataConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 5. Test Message Simulator Dialog
    if (showTestSimulatorDialog) {
        AlertDialog(
            onDismissRequest = { showTestSimulatorDialog = false },
            title = { Text("Test Academic Deadline Detection") },
            text = {
                Column {
                    Text(
                        text = "Enter sample academic content (you can include fake phone numbers or sender names to test automatic scrubbing):",
                        fontSize = 12.sp,
                        color = AppleTextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val sampleSuggestions = listOf(
                        "DBMS Assignment 2 submit by 28 August.",
                        "Python Practical 3 submit tomorrow.",
                        "Cloud Computing Project submit by 15 Sept 5 PM.",
                        "Call Rahul at 9876543210 - submit Math Lab 1 by Friday."
                    )

                    Text("Sample Presets:", fontSize = 11.sp, color = AppleTextTertiary)
                    sampleSuggestions.forEach { sample ->
                        Text(
                            text = "• $sample",
                            fontSize = 11.sp,
                            color = ApplePrimary,
                            modifier = Modifier
                                .clickable { testTextInput = sample }
                                .padding(vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = testTextInput,
                        onValueChange = { testTextInput = it },
                        label = { Text("Raw Message Content") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .testTag("test_message_input_field")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (testTextInput.isNotBlank()) {
                            viewModel.processContentForAcademicDeadlines(
                                rawContent = testTextInput,
                                onComplete = { res ->
                                    showTestSimulatorDialog = false
                                    when (res) {
                                        is AcademicDetectionResult.Success -> {
                                            Toast.makeText(context, "Detected: ${res.academicTask.subject} - ${res.academicTask.task}", Toast.LENGTH_SHORT).show()
                                        }
                                        is AcademicDetectionResult.Ambiguous -> {
                                            Toast.makeText(context, "Ambiguous date: Confirmation requested", Toast.LENGTH_SHORT).show()
                                        }
                                        is AcademicDetectionResult.NoAcademicContent -> {
                                            Toast.makeText(context, "No academic keywords found (Not saved)", Toast.LENGTH_SHORT).show()
                                        }
                                        is AcademicDetectionResult.PermissionRevokedOrDisabled -> {
                                            Toast.makeText(context, "Permission is OFF. Please enable it first.", Toast.LENGTH_SHORT).show()
                                        }
                                        is AcademicDetectionResult.Error -> {
                                            Toast.makeText(context, "Error: ${res.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            )
                        }
                    },
                    modifier = Modifier.testTag("run_test_detection_button")
                ) {
                    Text("Run Pipeline")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTestSimulatorDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 6. Comprehensive Privacy Policy Dialog
    if (showPrivacyPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyPolicyDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Policy, contentDescription = null, tint = ApplePrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Campus Flow Privacy Policy")
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = "Academic Deadline Detection Privacy Policy",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = AppleTextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "1. What is Processed:\n" +
                                "Only authorized academic content required to identify assignments, practicals, projects, exams, and submission deadlines from the user-selected source.\n\n" +
                                "2. What is NOT Collected:\n" +
                                "Phone numbers, contacts, personal chats, sender identities, profile pictures, passwords, authentication credentials, payment details, or unrelated personal information.\n\n" +
                                "3. Why it is Processed:\n" +
                                "To automatically organize academic schedules, generate calendar entries, and provide timely deadline reminders.\n\n" +
                                "4. User Control & Data Minimization:\n" +
                                "This feature is strictly opt-in. Users can revoke access, toggle detection on/off, delete individual tasks, or purge all detection data at any time.",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = AppleTextSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showPrivacyPolicyDialog = false },
                    modifier = Modifier.testTag("close_privacy_policy_button")
                ) {
                    Text("I Understand")
                }
            }
        )
    }
}

@Composable
fun AcademicTaskItemCard(
    task: AcademicTask,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AppleCardBg),
        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when (task.type.lowercase()) {
                            "exam", "test" -> ColorError.copy(alpha = 0.2f)
                            "project" -> ColorWarning.copy(alpha = 0.2f)
                            "practical", "lab" -> Color(0xFF9D4EDD).copy(alpha = 0.2f)
                            else -> ApplePrimary.copy(alpha = 0.2f)
                        }
                    ) {
                        Text(
                            text = task.type,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = when (task.type.lowercase()) {
                                "exam", "test" -> ColorError
                                "project" -> ColorWarning
                                "practical", "lab" -> Color(0xFF9D4EDD)
                                else -> ApplePrimary
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = task.subject,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppleTextPrimary
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = task.task,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppleTextPrimary
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Event,
                        contentDescription = null,
                        tint = AppleTextTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Due: ${task.dueDate} (${task.dueTime})",
                        fontSize = 12.sp,
                        color = AppleTextSecondary
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                        text = "• Source: ${task.sourceGroup}",
                        fontSize = 11.sp,
                        color = AppleTextTertiary
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_task_${task.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete Task",
                    tint = ColorError.copy(alpha = 0.8f)
                )
            }
        }
    }
}
