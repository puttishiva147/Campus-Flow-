package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesPlannerScreen(
    viewModel: CampusFlowViewModel,
    onNavigateToSubscription: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val userRole by viewModel.currentUserRole.collectAsState()
    val currentUserEmail by viewModel.currentUser.collectAsState()
    val isAdmin = viewModel.isAdmin || userRole?.equals("admin", ignoreCase = true) == true || userRole?.equals("Admin", ignoreCase = true) == true || currentUserEmail?.lowercase() == "puttishiva147@gmail.com"

    val notesList by viewModel.notes.collectAsState()
    val holidaysList by viewModel.holidays.collectAsState()
    val attendanceList by viewModel.attendance.collectAsState()
    val assignmentsList by viewModel.assignments.collectAsState()
    val examsList by viewModel.exams.collectAsState()
    val selectedHolidayRegion by viewModel.selectedHolidayRegion.collectAsState()
    val lastHolidaySyncTime by viewModel.lastHolidaySyncTime.collectAsState()
    val isSyncingHolidays by viewModel.isSyncingHolidays.collectAsState()

    var activeTab by remember { mutableStateOf(0) } // 0 = Notes & Files, 1 = Holiday, 2 = AI Planner
    var selectedCategoryFilter by remember { mutableStateOf("All") } // "All", "PDF", "Image", "Document", "Text", "Shared"

    // Dialog state
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var noteSubject by remember { mutableStateOf("") }
    var noteTitle by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }
    var noteType by remember { mutableStateOf("Text") } // Text, PDF, Image, Document, Link, Voice
    var isSharedOption by remember { mutableStateOf(true) }

    // Upload attachment state
    var attachedFileName by remember { mutableStateOf<String?>(null) }
    var attachedFilePath by remember { mutableStateOf<String?>(null) }
    var attachedFileSize by remember { mutableStateOf<String?>(null) }
    var attachedMimeType by remember { mutableStateOf<String?>(null) }

    // Preview Note/File state
    var previewNote by remember { mutableStateOf<SubjectNote?>(null) }

    var showAddHolidayDialog by remember { mutableStateOf(false) }
    var holidayName by remember { mutableStateOf("") }
    var holidayDate by remember { mutableStateOf("") }

    // AI study plan generation state
    var studyPlanText by remember { mutableStateOf("") }
    var isGeneratingPlan by remember { mutableStateOf(false) }

    var showPaywall by remember { mutableStateOf(false) }
    var paywallTitle by remember { mutableStateOf("") }
    var paywallDesc by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()

    // File Picker Launcher for photos, PDFs, documents, notes
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { selectedUri ->
            val name = getFileNameFromUri(context, selectedUri) ?: "Uploaded_File_${System.currentTimeMillis()}"
            val mime = context.contentResolver.getType(selectedUri) ?: "application/octet-stream"

            try {
                val notesDir = File(context.filesDir, "uploaded_notes").apply { if (!exists()) mkdirs() }
                val destFile = File(notesDir, "${System.currentTimeMillis()}_$name")

                context.contentResolver.openInputStream(selectedUri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }

                val sizeStr = formatFileSize(destFile.length())
                val detectedType = determineNoteType(mime, name)

                attachedFileName = name
                attachedFilePath = destFile.absolutePath
                attachedFileSize = sizeStr
                attachedMimeType = mime
                noteType = detectedType
                if (noteTitle.isBlank()) {
                    noteTitle = name.substringBeforeLast(".")
                }
                Toast.makeText(context, "Attached: $name ($sizeStr)", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                attachedFileName = name
                attachedFileSize = "Attached File"
                attachedMimeType = mime
                noteType = determineNoteType(mime, name)
                if (noteTitle.isBlank()) {
                    noteTitle = name
                }
                Toast.makeText(context, "Attached: $name", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Screen tabs
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = DarkSurface,
                contentColor = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Notes & Files", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    selectedContentColor = DarkPrimary,
                    unselectedContentColor = DarkTextSecondary
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Holidays", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    selectedContentColor = DarkTertiary,
                    unselectedContentColor = DarkTextSecondary
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("Study Planner", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    selectedContentColor = DarkSecondary,
                    unselectedContentColor = DarkTextSecondary
                )
            }

            // Tabs Content
            when (activeTab) {
                0 -> {
                    // Notes & Shared Files Tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        // Category Filters & Upload Banner
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Quick Stats & Upload Header
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Class Notes & File Repository",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${notesList.size} resources • Upload & share notes, PDFs, photos",
                                        fontSize = 11.sp,
                                        color = DarkTextSecondary
                                    )
                                }

                                if (isAdmin) {
                                    Button(
                                        onClick = { showAddNoteDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.testTag("upload_file_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Text("Upload / Share", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    Surface(
                                        color = DarkCardBg,
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.Lock, contentDescription = null, tint = DarkTextSecondary, modifier = Modifier.size(14.dp))
                                            Text("Read-Only View", fontSize = 11.sp, color = DarkTextSecondary, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }

                            // Filter Chips Row
                            val filterOptions = listOf("All", "PDF", "Image", "Document", "Text", "Shared")
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(filterOptions) { category ->
                                    val isSelected = selectedCategoryFilter.equals(category, ignoreCase = true)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { selectedCategoryFilter = category },
                                        label = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                when (category) {
                                                    "PDF" -> Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFFFF453A))
                                                    "Image" -> Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFFBF5AF2))
                                                    "Document" -> Icon(Icons.Default.Article, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFFFF9500))
                                                    "Text" -> Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFFFFD60A))
                                                    "Shared" -> Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFF30D158))
                                                }
                                                Text(category, fontSize = 12.sp)
                                            }
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = DarkPrimary,
                                            selectedLabelColor = Color(0xFF0C0C0E),
                                            containerColor = DarkSurface,
                                            labelColor = DarkTextSecondary
                                        ),
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                }
                            }
                        }

                        val filteredNotes = remember(notesList, selectedCategoryFilter) {
                            if (selectedCategoryFilter == "All") {
                                notesList
                            } else if (selectedCategoryFilter == "Shared") {
                                notesList.filter { it.isShared }
                            } else {
                                notesList.filter { it.type.equals(selectedCategoryFilter, ignoreCase = true) }
                            }
                        }

                        if (filteredNotes.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyStateCard(
                                    icon = Icons.Default.FolderOpen,
                                    title = "No Notes in '$selectedCategoryFilter'",
                                    description = "Upload syllabus PDFs, lecture slides, or typed study notes to store them locally for offline revision.",
                                    primaryCtaText = "Upload Note / PDF",
                                    primaryCtaIcon = Icons.Default.UploadFile,
                                    onPrimaryCtaClick = { showAddNoteDialog = true },
                                    accentColor = DarkPrimary
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filteredNotes, key = { it.id }) { note ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { previewNote = note }
                                            .testTag("note_card")
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    val (icon, tintColor) = when (note.type) {
                                                        "PDF" -> Icons.Default.PictureAsPdf to Color(0xFFFF453A)
                                                        "Image" -> Icons.Default.Image to Color(0xFFBF5AF2)
                                                        "Document" -> Icons.Default.Article to Color(0xFFFF9500)
                                                        "Voice" -> Icons.Default.Mic to Color(0xFF30D158)
                                                        "Link" -> Icons.Default.Link to DarkPrimary
                                                        else -> Icons.Default.Description to Color(0xFFFFD60A)
                                                    }
                                                    
                                                    Box(
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(tintColor.copy(alpha = 0.15f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(icon, contentDescription = null, tint = tintColor, modifier = Modifier.size(22.dp))
                                                    }

                                                    Column {
                                                        Text(
                                                            text = note.title,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 15.sp,
                                                            color = Color.White,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${note.subject} • ${note.type}" +
                                                                    if (!note.fileSize.isNullOrBlank()) " (${note.fileSize})" else "",
                                                            fontSize = 11.sp,
                                                            color = DarkTextSecondary
                                                        )
                                                    }
                                                }

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (note.isShared) {
                                                        Surface(
                                                            color = Color(0xFF30D158).copy(alpha = 0.18f),
                                                            shape = RoundedCornerShape(12.dp)
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                            ) {
                                                                Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF30D158), modifier = Modifier.size(10.dp))
                                                                Text("Shared", fontSize = 10.sp, color = Color(0xFF30D158), fontWeight = FontWeight.Bold)
                                                            }
                                                        }
                                                    }

                                                    IconButton(
                                                        onClick = { shareNoteOrFile(context, note) },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(Icons.Default.Share, contentDescription = "Share", tint = DarkPrimary, modifier = Modifier.size(18.dp))
                                                    }

                                                    if (isAdmin) {
                                                        IconButton(
                                                            onClick = { viewModel.deleteNote(note) },
                                                            modifier = Modifier.size(32.dp)
                                                        ) {
                                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = ColorError, modifier = Modifier.size(18.dp))
                                                        }
                                                    }
                                                }
                                            }

                                            if (!note.fileName.isNullOrBlank()) {
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Surface(
                                                    color = DarkBackground.copy(alpha = 0.6f),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                                            .fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Icon(Icons.Default.AttachFile, contentDescription = null, tint = DarkTextSecondary, modifier = Modifier.size(14.dp))
                                                        Text(
                                                            text = note.fileName,
                                                            fontSize = 11.sp,
                                                            color = DarkTextSecondary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Text("TAP TO VIEW", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = DarkPrimary)
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(8.dp))

                                            Text(
                                                text = note.content,
                                                fontSize = 13.sp,
                                                color = Color.White.copy(alpha = 0.9f),
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    // Holidays Tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DarkSurface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.NotificationsOff, contentDescription = null, tint = DarkTertiary)
                                        Column {
                                            Text("Holiday & Vacation Mode", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                                            Text("Silences academic alarms during breaks", fontSize = 11.sp, color = DarkTextSecondary)
                                        }
                                    }
                                    var holidayModeActive by remember { mutableStateOf(true) }
                                    Switch(
                                        checked = holidayModeActive,
                                        onCheckedChange = { holidayModeActive = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color(0xFF0C0C0E),
                                            checkedTrackColor = ApplePrimary,
                                            uncheckedThumbColor = AppleTertiary,
                                            uncheckedTrackColor = AppleSystemGray
                                        )
                                    )
                                }
                            }
                        }

                        // Regional College Holiday Background Sync Control Card
                        Surface(
                            color = Color(0xFF161824),
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ApplePrimary.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth().testTag("regional_holiday_sync_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.Sync, contentDescription = null, tint = ApplePrimary)
                                        Column {
                                            Text("Regional College Holidays Sync", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                                            Text("Auto-fetches & marks holidays in personal calendar", fontSize = 11.sp, color = DarkTextSecondary)
                                        }
                                    }

                                    Surface(
                                        color = Color(0xFF34C759).copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(50.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF34C759).copy(alpha = 0.3f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF34C759)))
                                            Text("Background Worker Active (12h)", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF34C759))
                                        }
                                    }
                                }

                                Text("Select Academic Region Calendar:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DarkTextSecondary)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val regions = listOf("India Regional Academic", "US Academic", "UK & European Academic")
                                    regions.forEach { reg ->
                                        val isSelected = selectedHolidayRegion == reg
                                        Surface(
                                            onClick = { viewModel.syncRegionalHolidays(context, reg) },
                                            color = if (isSelected) ApplePrimary else DarkSurface,
                                            shape = RoundedCornerShape(20.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) ApplePrimary else Color.White.copy(alpha = 0.1f)),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = when (reg) {
                                                        "India Regional Academic" -> "India"
                                                        "US Academic" -> "US"
                                                        else -> "UK/EU"
                                                    },
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) Color(0xFF0C0C0E) else Color.White
                                                )
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = { viewModel.syncRegionalHolidays(context, selectedHolidayRegion) },
                                    enabled = !isSyncingHolidays,
                                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(42.dp)
                                ) {
                                    if (isSyncingHolidays) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF0C0C0E), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Syncing Regional Holidays...", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Fetch & Mark Regional Holidays Now", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Text("Active Holidays / Non-Lecture Days (${holidaysList.size})", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)

                        if (holidaysList.isEmpty()) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("No holidays registered!", color = DarkTextSecondary)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(holidaysList) { hol ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("holiday_card")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.BeachAccess, contentDescription = null, tint = DarkTertiary)
                                                Column {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Text(hol.name, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                                                        Surface(
                                                            color = if (hol.isCustom) DarkTertiary.copy(alpha = 0.2f) else ApplePrimary.copy(alpha = 0.2f),
                                                            shape = RoundedCornerShape(4.dp)
                                                        ) {
                                                            Text(
                                                                text = if (hol.isCustom) "Custom" else "Regional Sync",
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (hol.isCustom) DarkTertiary else ApplePrimary,
                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(hol.dateString, fontSize = 12.sp, color = DarkTextSecondary)
                                                }
                                            }

                                            IconButton(onClick = { viewModel.deleteHoliday(hol) }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = ColorError)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { showAddHolidayDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = DarkTertiary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("add_holiday_button")
                        ) {
                            Text("Add Custom Holiday", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                2 -> {
                    // AI Planner Tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DarkSurface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = DarkSecondary)
                                    Column {
                                        Text("AI Automated Study Schedule", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                                        Text("Generates tailored revision plans based on pending exams and assignments", fontSize = 11.sp, color = DarkTextSecondary)
                                    }
                                }

                                Button(
                                    onClick = {
                                        scope.launch {
                                            if (!viewModel.isFeatureUnlocked(FeatureKeys.AI_PLANNER)) {
                                                paywallTitle = "AI Study Planner Locked"
                                                paywallDesc = "Upgrade your CampusFlow membership to access AI-powered schedule optimization."
                                                showPaywall = true
                                                return@launch
                                            }
                                            if (!viewModel.incrementAiUsage()) {
                                                paywallTitle = "Daily AI Limit Reached"
                                                paywallDesc = "You have exhausted your daily AI request quota on your current plan. Upgrade to increase or unlock unlimited usage."
                                                showPaywall = true
                                                return@launch
                                            }
                                            isGeneratingPlan = true
                                            withContext(Dispatchers.IO) {
                                                val prompt = "Create a detailed 3-day campus study schedule balancing exams (${examsList.size}) and assignments (${assignmentsList.size})."
                                                val response = viewModel.askAiAssistant(prompt)
                                                withContext(Dispatchers.Main) {
                                                    studyPlanText = response
                                                    isGeneratingPlan = false
                                                }
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DarkSecondary),
                                    shape = RoundedCornerShape(12.dp),
                                    enabled = !isGeneratingPlan,
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    if (isGeneratingPlan) {
                                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Analyzing Academic Load...")
                                    } else {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Generate Smart Study Schedule", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (studyPlanText.isNotBlank()) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Recommended Plan:", fontWeight = FontWeight.Bold, color = DarkSecondary, fontSize = 14.sp)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(studyPlanText, color = Color.White, fontSize = 13.sp, lineHeight = 18.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Add Note / Upload File Dialog
        if (showAddNoteDialog) {
            AlertDialog(
                onDismissRequest = {
                    showAddNoteDialog = false
                    attachedFileName = null
                    attachedFilePath = null
                    attachedFileSize = null
                    attachedMimeType = null
                },
                containerColor = DarkSurface,
                title = { Text("Upload Note, Document, or Photo", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // File Attachment Box
                        Surface(
                            color = DarkBackground,
                            shape = RoundedCornerShape(12.dp),
                            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.linearGradient(listOf(DarkPrimary, DarkSecondary))),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { filePickerLauncher.launch("*/*") }
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(14.dp)
                                    .fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (attachedFileName != null) Icons.Default.CheckCircle else Icons.Default.CloudUpload,
                                    contentDescription = null,
                                    tint = DarkPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = attachedFileName ?: "Tap to choose Photo, PDF, or Document",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (attachedFileName != null) Color.White else DarkPrimary
                                    )
                                    Text(
                                        text = if (attachedFileName != null) "Size: ${attachedFileSize ?: "Ready"}" else "Supports PDF, DOCX, PNG, JPG, TXT",
                                        fontSize = 11.sp,
                                        color = DarkTextSecondary
                                    )
                                }
                                if (attachedFileName != null) {
                                    IconButton(
                                        onClick = {
                                            attachedFileName = null
                                            attachedFilePath = null
                                            attachedFileSize = null
                                            attachedMimeType = null
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove", tint = ColorError)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = noteSubject,
                            onValueChange = { noteSubject = it },
                            label = { Text("Subject / Course Name", color = DarkTextSecondary) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = DarkPrimary, unfocusedBorderColor = GlassBorderDark, focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                            modifier = Modifier.fillMaxWidth().testTag("form_title_input")
                        )

                        OutlinedTextField(
                            value = noteTitle,
                            onValueChange = { noteTitle = it },
                            label = { Text("Note / Resource Title", color = DarkTextSecondary) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = DarkPrimary, unfocusedBorderColor = GlassBorderDark, focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = noteContent,
                            onValueChange = { noteContent = it },
                            label = { Text("Description / Notes / Link URL", color = DarkTextSecondary) },
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = DarkPrimary, unfocusedBorderColor = GlassBorderDark, focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(90.dp)
                        )

                        // Type selector chips
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Resource Category:", color = DarkTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            val typeOptions = listOf("Text", "PDF", "Image", "Document", "Voice", "Link")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(typeOptions) { type ->
                                    FilterChip(
                                        selected = noteType == type,
                                        onClick = { noteType = type },
                                        label = { Text(type, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }

                        // Share toggle option
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Share with Classmates", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                                Text("Visible in class file repository", fontSize = 11.sp, color = DarkTextSecondary)
                            }
                            Switch(
                                checked = isSharedOption,
                                onCheckedChange = { isSharedOption = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF0C0C0E),
                                    checkedTrackColor = ApplePrimary,
                                    uncheckedThumbColor = AppleTertiary,
                                    uncheckedTrackColor = AppleSystemGray
                                )
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (noteSubject.isNotBlank() && noteTitle.isNotBlank()) {
                                viewModel.addNote(
                                    SubjectNote(
                                        subject = noteSubject,
                                        title = noteTitle,
                                        content = noteContent.ifBlank { "Uploaded file resource for $noteSubject" },
                                        type = noteType,
                                        filePath = attachedFilePath,
                                        fileName = attachedFileName,
                                        fileSize = attachedFileSize,
                                        mimeType = attachedMimeType,
                                        isShared = isSharedOption
                                    )
                                )
                                noteSubject = ""
                                noteTitle = ""
                                noteContent = ""
                                noteType = "Text"
                                attachedFileName = null
                                attachedFilePath = null
                                attachedFileSize = null
                                attachedMimeType = null
                                showAddNoteDialog = false
                                Toast.makeText(context, "Note/File saved successfully!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary)
                    ) {
                        Text("Save & Upload")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showAddNoteDialog = false
                            attachedFileName = null
                            attachedFilePath = null
                            attachedFileSize = null
                            attachedMimeType = null
                        }
                    ) {
                        Text("Cancel", color = DarkTextSecondary)
                    }
                }
            )
        }

        // Preview Note / File Dialog
        previewNote?.let { note ->
            AlertDialog(
                onDismissRequest = { previewNote = null },
                containerColor = DarkSurface,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val (icon, tint) = when (note.type) {
                            "PDF" -> Icons.Default.PictureAsPdf to Color(0xFFFF453A)
                            "Image" -> Icons.Default.Image to Color(0xFFBF5AF2)
                            "Document" -> Icons.Default.Article to Color(0xFFFF9500)
                            else -> Icons.Default.Description to DarkPrimary
                        }
                        Icon(icon, contentDescription = null, tint = tint)
                        Text(note.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = DarkBackground, shape = RoundedCornerShape(6.dp)) {
                                Text("Subject: ${note.subject}", fontSize = 11.sp, color = DarkTextSecondary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                            Surface(color = DarkBackground, shape = RoundedCornerShape(6.dp)) {
                                Text("Type: ${note.type}", fontSize = 11.sp, color = DarkTextSecondary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }

                        if (!note.fileName.isNullOrBlank()) {
                            Surface(
                                color = DarkBackground,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.AttachFile, contentDescription = null, tint = DarkPrimary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(note.fileName, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 12.sp)
                                        if (!note.fileSize.isNullOrBlank()) {
                                            Text(note.fileSize, fontSize = 10.sp, color = DarkTextSecondary)
                                        }
                                    }
                                }
                            }
                        }

                        Text("Content / Details:", fontWeight = FontWeight.Bold, color = DarkPrimary, fontSize = 12.sp)
                        Text(note.content, fontSize = 13.sp, color = Color.White)
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                shareNoteOrFile(context, note)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share File")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { previewNote = null }) {
                        Text("Close", color = DarkTextSecondary)
                    }
                }
            )
        }

        // Add Holiday Dialog
        if (showAddHolidayDialog) {
            AlertDialog(
                onDismissRequest = { showAddHolidayDialog = false },
                containerColor = DarkSurface,
                title = { Text("Add Custom Holiday", color = Color.White) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = holidayName,
                            onValueChange = { holidayName = it },
                            label = { Text("Holiday Name (e.g. Semester Break)", color = DarkTextSecondary) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = DarkTertiary, unfocusedBorderColor = GlassBorderDark, focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                            modifier = Modifier.fillMaxWidth().testTag("form_title_input")
                        )

                        // Quick holiday name chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Semester Break", "Midterm Break", "College Fest", "Sports Day", "National Holiday", "Study Leave").forEach { h ->
                                AssistChip(
                                    onClick = { holidayName = h },
                                    label = { Text(h, fontSize = 10.sp) },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = AppleSystemGray,
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }

                        // 1-Tap Date Selector
                        val todayStr = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()) }
                        OneTapDateSelector(
                            selectedDateString = if (holidayDate.isBlank()) todayStr else holidayDate,
                            onDateSelected = { holidayDate = it },
                            label = "Holiday Date (Tap or 1-Tap Presets):",
                            accentColor = DarkTertiary
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (holidayName.isNotBlank() && holidayDate.isNotBlank()) {
                                viewModel.addHoliday(
                                    Holiday(
                                        name = holidayName,
                                        dateString = holidayDate,
                                        isCustom = true
                                    )
                                )
                                holidayName = ""
                                holidayDate = ""
                                showAddHolidayDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkTertiary)
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddHolidayDialog = false }) {
                        Text("Cancel", color = DarkTextSecondary)
                    }
                }
            )
        }

        if (showPaywall) {
            PaywallBottomSheet(
                featureTitle = paywallTitle,
                featureDescription = paywallDesc,
                onDismiss = { showPaywall = false },
                onNavigateToSubscription = {
                    showPaywall = false
                    onNavigateToSubscription()
                }
            )
        }
    }
}

// --- Helper Functions for File Operations & Sharing ---

fun getFileNameFromUri(context: Context, uri: Uri): String? {
    var name: String? = null
    if (uri.scheme == "content") {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index != -1) {
                    name = it.getString(index)
                }
            }
        }
    }
    if (name == null) {
        name = uri.path
        val cut = name?.lastIndexOf('/')
        if (cut != null && cut != -1) {
            name = name?.substring(cut + 1)
        }
    }
    return name
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format("%.1f MB", mb)
        kb >= 1.0 -> String.format("%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun determineNoteType(mimeType: String?, fileName: String?): String {
    val mime = mimeType?.lowercase() ?: ""
    val name = fileName?.lowercase() ?: ""
    return when {
        mime.contains("pdf") || name.endsWith(".pdf") -> "PDF"
        mime.contains("image") || name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".webp") -> "Image"
        mime.contains("word") || mime.contains("document") || name.endsWith(".doc") || name.endsWith(".docx") || name.endsWith(".txt") -> "Document"
        mime.contains("audio") || name.endsWith(".mp3") || name.endsWith(".wav") || name.endsWith(".m4a") -> "Voice"
        else -> "File"
    }
}

fun shareNoteOrFile(context: Context, note: SubjectNote) {
    try {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            val shareText = "Shared Resource from CampusFlow:\n" +
                    "Title: ${note.title}\n" +
                    "Subject: ${note.subject}\n" +
                    "Category: ${note.type}\n" +
                    (if (!note.fileName.isNullOrBlank()) "File: ${note.fileName}\n" else "") +
                    "\nDetails:\n${note.content}"

            putExtra(Intent.EXTRA_SUBJECT, note.title)
            putExtra(Intent.EXTRA_TEXT, shareText)

            if (!note.filePath.isNullOrBlank()) {
                val file = File(note.filePath)
                if (file.exists()) {
                    val fileUri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    putExtra(Intent.EXTRA_STREAM, fileUri)
                    type = note.mimeType ?: "*/*"
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } else {
                    type = "text/plain"
                }
            } else {
                type = "text/plain"
            }
        }
        val chooser = Intent.createChooser(shareIntent, "Share '${note.title}' via")
        context.startActivity(chooser)
    } catch (e: Exception) {
        Toast.makeText(context, "Note info copied to share intent!", Toast.LENGTH_SHORT).show()
    }
}
