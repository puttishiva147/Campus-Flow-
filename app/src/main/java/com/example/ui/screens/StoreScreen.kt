package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.rememberAsyncImagePainter
import com.example.data.UserStoreFile
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreScreen(
    viewModel: CampusFlowViewModel,
    onNavigateToSubscription: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isPremium by viewModel.isPremiumUser.collectAsState()
    val currentSub by viewModel.currentUserSubscription.collectAsState()
    val plans by viewModel.subscriptionPlans.collectAsState()
    val files by viewModel.userStoreFiles.collectAsState()
    val uploadProgress by viewModel.storeUploadProgress.collectAsState()
    val uploadStatusMessage by viewModel.storeUploadStatusMessage.collectAsState()
    val errorMessage by viewModel.storeErrorMessage.collectAsState()

    val activePlan = remember(plans, currentSub) {
        plans.find { it.id.equals(currentSub?.planId, ignoreCase = true) && it.isActive }
            ?: plans.firstOrNull { it.isActive }
            ?: plans.firstOrNull()
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, PDF, IMAGE, DOC, PPT, TXT
    var selectedSort by remember { mutableStateOf("NEWEST") } // NEWEST, OLDEST, SIZE_DESC, SIZE_ASC, NAME
    var showSortMenu by remember { mutableStateOf(false) }
    var showSampleDialog by remember { mutableStateOf(false) }

    // Dialog state for viewing/renaming/deleting files
    var previewFile by remember { mutableStateOf<UserStoreFile?>(null) }
    var renameFile by remember { mutableStateOf<UserStoreFile?>(null) }
    var newFileNameInput by remember { mutableStateOf("") }
    var deleteConfirmFile by remember { mutableStateOf<UserStoreFile?>(null) }

    // Multi-file launcher for academic document uploads
    val multiFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.uploadStoreFiles(context, uris)
        }
    }

    // Quota limits calculations based on active subscription plan
    val maxStorageBytes = (activePlan?.storageMbLimit?.toLong() ?: 10240L) * 1024L * 1024L
    val maxSingleFileSize = (activePlan?.fileUploadMbLimit?.toLong() ?: 100L) * 1024L * 1024L
    val maxFileSizeFormatted = viewModel.formatStoreFileSize(maxSingleFileSize)
    val maxFileCount = 500

    val currentStorageBytes = remember(files) { files.sumOf { it.sizeBytes } }
    val currentFileCount = remember(files) { files.size }

    val storageFraction = (currentStorageBytes.toFloat() / maxStorageBytes.toFloat()).coerceIn(0f, 1f)
    val storagePercentStr = String.format(Locale.US, "%.1f%%", storageFraction * 100)

    val formattedUsedStorage = viewModel.formatStoreFileSize(currentStorageBytes)
    val formattedTotalStorage = viewModel.formatStoreFileSize(maxStorageBytes)

    // Filter and sort files
    val filteredFiles = remember(files, searchQuery, selectedFilter, selectedSort) {
        files.filter { file ->
            val matchesSearch = searchQuery.isBlank() || file.fileName.contains(searchQuery, ignoreCase = true) || file.subjectCategory.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
                "PDF" -> file.fileType.equals("PDF", ignoreCase = true)
                "IMAGE" -> file.fileType.equals("IMAGE", ignoreCase = true)
                "DOC" -> file.fileType.equals("DOC", ignoreCase = true)
                "PPT" -> file.fileType.equals("PPT", ignoreCase = true)
                "TXT" -> file.fileType.equals("TXT", ignoreCase = true)
                else -> true
            }
            matchesSearch && matchesFilter
        }.sortedWith { a, b ->
            when (selectedSort) {
                "OLDEST" -> a.uploadTimestamp.compareTo(b.uploadTimestamp)
                "SIZE_DESC" -> b.sizeBytes.compareTo(a.sizeBytes)
                "SIZE_ASC" -> a.sizeBytes.compareTo(b.sizeBytes)
                "NAME" -> a.fileName.compareTo(b.fileName, ignoreCase = true)
                else -> b.uploadTimestamp.compareTo(a.uploadTimestamp) // NEWEST
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppleBackground)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 1: Top Storage Quota Dashboard Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = AppleSurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_quota_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Header row: Title & Plan Badge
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
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                colors = if (isPremium) listOf(Color(0xFFFFD700), Color(0xFFFF8C00))
                                                else listOf(ApplePrimary, Color(0xFF0055B8))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isPremium) Icons.Default.WorkspacePremium else Icons.Default.CloudQueue,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Private Store Vault",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppleTextPrimary
                                    )
                                    Text(
                                        text = if (isPremium) "Premium Storage Plan" else "Free Storage Plan",
                                        fontSize = 12.sp,
                                        color = AppleTextSecondary
                                    )
                                }
                            }

                            // Plan badge with upgrade CTA
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isPremium) Color(0xFFFFF3CD) else AppleSystemGray,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onNavigateToSubscription() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPremium) Icons.Default.Star else Icons.Default.ArrowUpward,
                                        contentDescription = null,
                                        tint = if (isPremium) Color(0xFF856404) else ApplePrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isPremium) "10 GB Premium" else "Upgrade Plan",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPremium) Color(0xFF856404) else ApplePrimary
                                    )
                                }
                            }
                        }

                        // Storage Usage Meter
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$formattedUsedStorage / $formattedTotalStorage",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppleTextPrimary
                                )
                                Text(
                                    text = "$storagePercentStr used",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (storageFraction > 0.9f) ColorError else AppleTextSecondary
                                )
                            }

                            // Animated Progress Bar
                            LinearProgressIndicator(
                                progress = { storageFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp)),
                                color = when {
                                    storageFraction > 0.9f -> ColorError
                                    storageFraction > 0.75f -> Color(0xFFFF9500)
                                    else -> ApplePrimary
                                },
                                trackColor = AppleSystemGray
                            )
                        }

                        // Metrics Summary Grid
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AppleCardBg, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Total Files", fontSize = 11.sp, color = AppleTextTertiary)
                                Text(
                                    text = "$currentFileCount / $maxFileCount",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppleTextPrimary
                                )
                            }
                            Divider(
                                modifier = Modifier
                                    .height(30.dp)
                                    .width(1.dp),
                                color = AppleBorderLight
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Max File Size", fontSize = 11.sp, color = AppleTextTertiary)
                                Text(
                                    text = maxFileSizeFormatted,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppleTextPrimary
                                )
                            }
                            Divider(
                                modifier = Modifier
                                    .height(30.dp)
                                    .width(1.dp),
                                color = AppleBorderLight
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Upload Type", fontSize = 11.sp, color = AppleTextTertiary)
                                Text(
                                    text = if (isPremium) "Multi-File" else "Single-File",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ApplePrimary
                                )
                            }
                        }

                        // Upload Action Buttons Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    multiFileLauncher.launch("*/*")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("upload_files_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FileUpload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Upload Files",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        softWrap = true,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            // Quick option menu for image / demo file
                            OutlinedButton(
                                onClick = { showSampleDialog = true },
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("sample_upload_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Quick Sample",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Demo", fontSize = 13.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Uploading Progress Bar Banner
            if (uploadProgress != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = ApplePrimary.copy(alpha = 0.12f)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ApplePrimary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                progress = { uploadProgress ?: 0f },
                                modifier = Modifier.size(28.dp),
                                color = ApplePrimary,
                                strokeWidth = 3.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = uploadStatusMessage ?: "Uploading file...",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppleTextPrimary
                                )
                                LinearProgressIndicator(
                                    progress = { uploadProgress ?: 0f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = ApplePrimary
                                )
                            }
                        }
                    }
                }
            }

            // Section 3: Search Bar, Filters & Sort
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search PDFs & images...", fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = AppleTextTertiary)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = AppleTextTertiary)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = AppleSurface,
                            unfocusedContainerColor = AppleSurface,
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("store_search_input")
                    )

                    // Filter Chips & Sort Button Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = selectedFilter == "ALL",
                                onClick = { selectedFilter = "ALL" },
                                label = { Text("All (${files.size})", fontSize = 12.sp) },
                                shape = CircleShape
                            )
                            FilterChip(
                                selected = selectedFilter == "PDF",
                                onClick = { selectedFilter = "PDF" },
                                label = { Text("PDFs", fontSize = 12.sp) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                shape = CircleShape
                            )
                            FilterChip(
                                selected = selectedFilter == "IMAGE",
                                onClick = { selectedFilter = "IMAGE" },
                                label = { Text("Images", fontSize = 12.sp) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Image,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                shape = CircleShape
                            )
                        }

                        // Sort Dropdown
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(Icons.Default.Sort, contentDescription = "Sort", tint = ApplePrimary)
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Newest First") },
                                    onClick = { selectedSort = "NEWEST"; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Oldest First") },
                                    onClick = { selectedSort = "OLDEST"; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Size: Large to Small") },
                                    onClick = { selectedSort = "SIZE_DESC"; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Size: Small to Large") },
                                    onClick = { selectedSort = "SIZE_ASC"; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Name: A-Z") },
                                    onClick = { selectedSort = "NAME"; showSortMenu = false }
                                )
                            }
                        }
                    }
                }
            }

            // Section 4: File List / Empty State
            if (filteredFiles.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = AppleSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(AppleSystemGray),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    tint = AppleTextTertiary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Text(
                                text = if (searchQuery.isNotBlank()) "No files match '$searchQuery'" else "Your Private Vault is Empty",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleTextPrimary
                            )
                            Text(
                                text = if (searchQuery.isNotBlank()) "Try clearing search or filter chips" else "Safely upload and store your PDFs, assignments and campus diagrams.",
                                fontSize = 13.sp,
                                color = AppleTextSecondary
                            )
                            if (searchQuery.isBlank()) {
                                Button(
                                    onClick = {
                                        multiFileLauncher.launch("*/*")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Upload First File", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else {
                items(filteredFiles, key = { it.id }) { file ->
                    StoreFileCard(
                        file = file,
                        formattedSize = viewModel.formatStoreFileSize(file.sizeBytes),
                        onViewClick = { previewFile = file },
                        onDownloadClick = { downloadOrExportFile(context, file) },
                        onRenameClick = {
                            renameFile = file
                            newFileNameInput = file.fileName
                        },
                        onDeleteClick = { deleteConfirmFile = file }
                    )
                }
            }
        }

        // Section 5: Dialogs (Error/Quota Prompt, File Preview, Rename, Delete, Sample Generator)

        // Error Quota Dialog with Upgrade Prompt
        if (errorMessage != null) {
            AlertDialog(
                onDismissRequest = { viewModel.clearStoreError() },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = ColorError)
                        Text("Upload Quota Notice", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                },
                text = {
                    Text(
                        text = errorMessage ?: "Storage limit exceeded.",
                        fontSize = 14.sp,
                        color = AppleTextPrimary
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.clearStoreError()
                            onNavigateToSubscription()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Upgrade to Premium")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.clearStoreError() }) {
                        Text("Dismiss")
                    }
                },
                shape = RoundedCornerShape(20.dp),
                containerColor = AppleSurface
            )
        }

        // Demo/Sample File Generator Dialog
        if (showSampleDialog) {
            AlertDialog(
                onDismissRequest = { showSampleDialog = false },
                title = { Text("Generate Demo Store File", fontWeight = FontWeight.Bold) },
                text = { Text("Select file type to generate a sample file in your private vault:", fontSize = 14.sp) },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                showSampleDialog = false
                                viewModel.generateSampleStoreFile(context, "PDF")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                        ) {
                            Text("Sample PDF")
                        }
                        Button(
                            onClick = {
                                showSampleDialog = false
                                viewModel.generateSampleStoreFile(context, "IMAGE")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary)
                        ) {
                            Text("Sample Image")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSampleDialog = false }) { Text("Cancel") }
                },
                shape = RoundedCornerShape(20.dp),
                containerColor = AppleSurface
            )
        }

        // Full-screen / Modal File Preview
        if (previewFile != null) {
            val file = previewFile!!
            FilePreviewModalDialog(
                file = file,
                formattedSize = viewModel.formatStoreFileSize(file.sizeBytes),
                onDismiss = { previewFile = null },
                onExport = { downloadOrExportFile(context, file) }
            )
        }

        // Rename Dialog
        if (renameFile != null) {
            AlertDialog(
                onDismissRequest = { renameFile = null },
                title = { Text("Rename File", fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = newFileNameInput,
                        onValueChange = { newFileNameInput = it },
                        label = { Text("Filename") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (newFileNameInput.isNotBlank()) {
                                viewModel.renameStoreFile(renameFile!!.id, newFileNameInput)
                            }
                            renameFile = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary)
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { renameFile = null }) { Text("Cancel") }
                },
                shape = RoundedCornerShape(20.dp),
                containerColor = AppleSurface
            )
        }

        // Delete Confirmation Dialog
        if (deleteConfirmFile != null) {
            val file = deleteConfirmFile!!
            AlertDialog(
                onDismissRequest = { deleteConfirmFile = null },
                title = { Text("Delete File", fontWeight = FontWeight.Bold) },
                text = { Text("Are you sure you want to permanently delete '${file.fileName}'? This will free up ${viewModel.formatStoreFileSize(file.sizeBytes)} of storage.") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteStoreFile(context, file)
                            deleteConfirmFile = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ColorError)
                    ) {
                        Text("Delete Permanently")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteConfirmFile = null }) { Text("Cancel") }
                },
                shape = RoundedCornerShape(20.dp),
                containerColor = AppleSurface
            )
        }
    }
}

@Composable
fun StoreFileCard(
    file: UserStoreFile,
    formattedSize: String,
    onViewClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPdf = file.fileType.equals("PDF", ignoreCase = true)
    val dateStr = remember(file.uploadTimestamp) {
        val sdf = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
        sdf.format(Date(file.uploadTimestamp))
    }

    var showMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppleSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onViewClick() }
            .testTag("store_file_card_${file.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // File Icon / Thumbnail Preview
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isPdf) Color(0xFFFDE8E8) else Color(0xFFE8F2FF)),
                contentAlignment = Alignment.Center
            ) {
                if (!isPdf && file.localPath.isNotBlank() && File(file.localPath).exists()) {
                    Image(
                        painter = rememberAsyncImagePainter(File(file.localPath)),
                        contentDescription = file.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.Image,
                        contentDescription = null,
                        tint = if (isPdf) Color(0xFFD32F2F) else ApplePrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // File Info Details
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = file.fileName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppleTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (isPdf) Color(0xFFFFEBEE) else Color(0xFFE3F2FD)
                    ) {
                        Text(
                            text = if (isPdf) "PDF" else "IMAGE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isPdf) Color(0xFFC62828) else Color(0xFF1565C0),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = formattedSize,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = AppleTextSecondary
                    )
                }
                Text(
                    text = dateStr,
                    fontSize = 11.sp,
                    color = AppleTextTertiary
                )
            }

            // Quick Actions Dropdown Menu
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Options", tint = AppleTextSecondary)
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("View / Open") },
                        leadingIcon = { Icon(Icons.Default.Visibility, contentDescription = null) },
                        onClick = { showMenu = false; onViewClick() }
                    )
                    DropdownMenuItem(
                        text = { Text("Download / Export") },
                        leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                        onClick = { showMenu = false; onDownloadClick() }
                    )
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = { showMenu = false; onRenameClick() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = ColorError) },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = ColorError) },
                        onClick = { showMenu = false; onDeleteClick() }
                    )
                }
            }
        }
    }
}

@Composable
fun FilePreviewModalDialog(
    file: UserStoreFile,
    formattedSize: String,
    onDismiss: () -> Unit,
    onExport: () -> Unit
) {
    val isPdf = file.fileType.equals("PDF", ignoreCase = true)
    val diskFileExists = file.localPath.isNotBlank() && File(file.localPath).exists()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = file.fileName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!isPdf && diskFileExists) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = rememberAsyncImagePainter(File(file.localPath)),
                            contentDescription = file.fileName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isPdf) Color(0xFFFFF0F0) else AppleSystemGray),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.InsertDriveFile,
                                contentDescription = null,
                                tint = if (isPdf) Color(0xFFD32F2F) else ApplePrimary,
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = if (isPdf) "PDF Document Viewer" else "Image File",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = AppleTextPrimary
                            )
                            Text(
                                text = "Size: $formattedSize • ${file.mimeType}",
                                fontSize = 12.sp,
                                color = AppleTextSecondary
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AppleCardBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Storage Path: ${file.localPath}", fontSize = 11.sp, color = AppleTextTertiary, maxLines = 2)
                        Text("Uploaded: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(file.uploadTimestamp))}", fontSize = 11.sp, color = AppleTextTertiary)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onExport()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary)
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export / Share")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        shape = RoundedCornerShape(24.dp),
        containerColor = AppleSurface
    )
}

fun downloadOrExportFile(context: Context, file: UserStoreFile) {
    try {
        val diskFile = File(file.localPath)
        if (!diskFile.exists()) {
            Toast.makeText(context, "File path not found on device", Toast.LENGTH_SHORT).show()
            return
        }

        // Use FileProvider to share/export
        val uri = try {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                diskFile
            )
        } catch (_: Exception) {
            Uri.fromFile(diskFile)
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = file.mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(shareIntent, "Share or Save '${file.fileName}'"))
        Toast.makeText(context, "Exporting '${file.fileName}'...", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Failed to export file: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}
