package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.*
import com.example.ui.util.rememberHapticHelper
import com.example.ui.viewmodel.ParsedTimetableEntry
import java.io.ByteArrayOutputStream
import java.io.InputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableFileInputComponent(
    isLoading: Boolean,
    onParseImageRequested: (mimeType: String, base64Data: String, onResult: (Boolean, String, String, List<ParsedTimetableEntry>) -> Unit) -> Unit,
    onImportRequested: (List<ParsedTimetableEntry>, onComplete: (Boolean, String) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val haptic = rememberHapticHelper()

    // File Selection State
    var showCameraXScanner by remember { mutableStateOf(false) }
    var showCropDialog by remember { mutableStateOf(false) }
    var showFullScreenPreview by remember { mutableStateOf(false) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedBase64 by remember { mutableStateOf<String?>(null) }
    var selectedFileName by remember { mutableStateOf<String?>(null) }
    var selectedMimeType by remember { mutableStateOf("image/jpeg") }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Parsing Output State
    var parsedJsonResponse by remember { mutableStateOf("") }
    var parsedEntriesList by remember { mutableStateOf<List<ParsedTimetableEntry>>(emptyList()) }
    var statusMessage by remember { mutableStateOf("") }
    var isSuccessStatus by remember { mutableStateOf(false) }
    var activeOutputTab by remember { mutableStateOf(0) } // 0 = JSON Code, 1 = Extracted Items Table
    var showSuccessDialog by remember { mutableStateOf(false) }
    var successDialogTitle by remember { mutableStateOf("") }
    var successDialogMessage by remember { mutableStateOf("") }
    var showImportToast by remember { mutableStateOf(false) }

    // Activity Launchers
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            selectedMimeType = mime
            val name = getFileNameFromUri(context, uri) ?: "timetable_upload.${mime.substringAfter('/')}"
            selectedFileName = name

            val (base64, bitmap) = processUriToDetails(context, uri)
            if (base64 != null) {
                selectedBase64 = base64
                previewBitmap = bitmap
                statusMessage = "Image selected: $name. Ready to parse with AI!"
                isSuccessStatus = true
            } else {
                statusMessage = "Failed to load selected image file."
                isSuccessStatus = false
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            previewBitmap = bitmap
            selectedMimeType = "image/jpeg"
            selectedFileName = "camera_captured_timetable.jpg"
            val base64 = bitmapToBase64(bitmap)
            if (base64 != null) {
                selectedBase64 = base64
                statusMessage = "Photo captured successfully! Click 'Scan Now'."
                isSuccessStatus = true
            } else {
                statusMessage = "Failed to encode photo."
                isSuccessStatus = false
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("timetable_file_input_component"),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBg))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Title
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
                        imageVector = Icons.Default.FileUpload,
                        contentDescription = null,
                        tint = DarkPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Timetable Image File Input",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Upload schedule poster, paper timetable image or PDF screenshot",
                        fontSize = 12.sp,
                        color = DarkTextSecondary
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DarkTertiary.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = "AI Vision OCR",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkTertiary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Dropzone / File Picker Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppleCardBg)
                    .border(
                        width = 1.5.dp,
                        color = if (selectedBase64 != null) ColorSuccess.copy(alpha = 0.5f) else DarkPrimary.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { filePickerLauncher.launch("image/*") }
                    .padding(16.dp)
            ) {
                if (selectedBase64 != null && previewBitmap != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Header Row with File Details & Action Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(ColorSuccess)
                                )
                                Column {
                                    Text(
                                        text = selectedFileName ?: "scanned_timetable.jpg",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${previewBitmap!!.width} x ${previewBitmap!!.height} px • Ready for AI OCR",
                                        fontSize = 11.sp,
                                        color = DarkTextSecondary
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showFullScreenPreview = true },
                                    modifier = Modifier.testTag("fullscreen_preview_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ZoomIn,
                                        contentDescription = "Full Screen Zoom",
                                        tint = ApplePrimary
                                    )
                                }

                                IconButton(
                                    onClick = { showCropDialog = true },
                                    modifier = Modifier.testTag("crop_preview_image_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Crop,
                                        contentDescription = "Crop and adjust image bounds",
                                        tint = DarkPrimary
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        selectedBase64 = null
                                        selectedImageUri = null
                                        previewBitmap = null
                                        selectedFileName = null
                                        parsedJsonResponse = ""
                                        parsedEntriesList = emptyList()
                                        statusMessage = ""
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Clear file",
                                        tint = ColorError
                                    )
                                }
                            }
                        }

                        // High Quality Uncompressed Aspect Ratio Viewport
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 180.dp, max = 260.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF09090C))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                .clickable { showFullScreenPreview = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = previewBitmap!!.asImageBitmap(),
                                contentDescription = "Uploaded Timetable Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp)
                            )

                            Surface(
                                color = Color.Black.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Fullscreen, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Text("Tap to Zoom & Pan", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = DarkPrimary,
                            modifier = Modifier.size(36.dp)
                        )

                        Text(
                            text = "Tap to choose image file or drop timetable screenshot",
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            fontSize = 13.sp
                        )

                        Text(
                            text = "Supports PNG, JPG, WEBP, and Camera snapshot",
                            fontSize = 11.sp,
                            color = DarkTextSecondary
                        )
                    }
                }
            }

            // Quick Selection Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { filePickerLauncher.launch("image/*") },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(40.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gallery", fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = { showCameraXScanner = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkPrimary),
                    border = androidx.compose.foundation.BorderStroke(1.dp, DarkPrimary.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1.2f).height(40.dp).testTag("camerax_launch_button"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CameraX Live", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        val demoBitmap = generateSampleTimetableBitmap()
                        val base64 = bitmapToBase64(demoBitmap)
                        if (base64 != null) {
                            previewBitmap = demoBitmap
                            selectedBase64 = base64
                            selectedFileName = "sample_college_timetable.jpg"
                            selectedMimeType = "image/jpeg"
                            statusMessage = "Loaded sample timetable graphic! Click 'Scan Now'."
                            isSuccessStatus = true
                        }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkTertiary),
                    modifier = Modifier.weight(1.2f).height(40.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Use Sample", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Main Trigger Button for Gemini API Parsing
            Button(
                onClick = {
                    haptic.click()
                    val base64 = selectedBase64
                    if (base64 != null) {
                        onParseImageRequested(selectedMimeType, base64) { success, msg, jsonResult, entries ->
                            isSuccessStatus = success
                            statusMessage = msg
                            if (success) {
                                haptic.success()
                                parsedJsonResponse = jsonResult
                                parsedEntriesList = entries
                                successDialogTitle = "Schedule Extracted Successfully! 🎉"
                                successDialogMessage = "CampusFlow AI Vision OCR recognized ${entries.size} classes, labs, and schedule timings with full accuracy."
                                showSuccessDialog = true
                            } else {
                                haptic.error()
                            }
                        }
                    }
                },
                enabled = !isLoading && selectedBase64 != null,
                colors = ButtonDefaults.buttonColors(containerColor = DarkPrimary, contentColor = Color(0xFF0C0C0E)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("parse_timetable_gemini_button"),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color(0xFF0C0C0E),
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("AI Multimodal Vision OCR is Scanning...", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan Now", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }

            // Animated Lottie Scanning Visualizer
            AnimatedVisibility(
                visible = isLoading,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    color = AppleCardBg,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, DarkPrimary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    LottieScanningIndicator(
                        title = "CampusFlow AI Multimodal OCR Active",
                        subtitle = "Scanning layout columns, timings, lecture halls & teacher tags...",
                        size = 110
                    )
                }
            }

            // Feedback Status Message
            if (statusMessage.isNotEmpty()) {
                Surface(
                    color = if (isSuccessStatus) ColorSuccess.copy(alpha = 0.15f) else ColorError.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isSuccessStatus) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = if (isSuccessStatus) ColorSuccess else ColorError,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = statusMessage,
                            color = if (isSuccessStatus) ColorSuccess else ColorError,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Structured JSON Result Container
            AnimatedVisibility(
                visible = parsedJsonResponse.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppleSurface)
                        .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Output Tabs Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = activeOutputTab == 0,
                                onClick = { activeOutputTab = 0 },
                                label = { Text("Structured JSON", fontSize = 11.sp) },
                                leadingIcon = {
                                    Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DarkPrimary,
                                    selectedLabelColor = Color(0xFF0C0C0E),
                                    selectedLeadingIconColor = Color(0xFF0C0C0E)
                                )
                            )

                            FilterChip(
                                selected = activeOutputTab == 1,
                                onClick = { activeOutputTab = 1 },
                                label = { Text("Parsed Table (${parsedEntriesList.size})", fontSize = 11.sp) },
                                leadingIcon = {
                                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DarkPrimary,
                                    selectedLabelColor = Color(0xFF0C0C0E),
                                    selectedLeadingIconColor = Color(0xFF0C0C0E)
                                )
                            )
                        }

                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(parsedJsonResponse))
                                Toast.makeText(context, "Copied JSON to clipboard!", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy JSON",
                                tint = DarkTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (activeOutputTab == 0) {
                        // Formatted Code Block View
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppleCardBg)
                                .padding(12.dp)
                        ) {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                item {
                                    Text(
                                        text = parsedJsonResponse,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = Color(0xFF7EE787), // High-contrast green code styling
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    } else {
                        // Parsed Table Cards View
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val daysMap = mapOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(parsedEntriesList) { entry ->
                                    val dayName = daysMap[entry.dayOfWeek as? Int ?: 1] ?: "Day"
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = entry.subject ?: "Class",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = Color.White
                                                )
                                                Text(
                                                    text = "$dayName ${entry.startTime ?: "09:00"} - ${entry.endTime ?: "10:00"} • ${entry.classroom ?: "Room N/A"}",
                                                    fontSize = 11.sp,
                                                    color = DarkTextSecondary
                                                )
                                            }
                                            Surface(
                                                color = DarkPrimary.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = entry.type ?: "Lecture",
                                                    fontSize = 10.sp,
                                                    color = DarkPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Confirm Import Button
                    Button(
                        onClick = {
                            haptic.click()
                            val count = parsedEntriesList.size
                            onImportRequested(parsedEntriesList) { success, msg ->
                                isSuccessStatus = success
                                statusMessage = msg
                                if (success) {
                                    haptic.success()
                                    parsedJsonResponse = ""
                                    parsedEntriesList = emptyList()
                                    selectedBase64 = null
                                    previewBitmap = null
                                    showImportToast = true
                                } else {
                                    haptic.error()
                                }
                            }
                        },
                        enabled = parsedEntriesList.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = ColorSuccess),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .testTag("import_parsed_json_button"),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Import ${parsedEntriesList.size} Structured Entries to Schedule",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }

    // Success State Confirmation Dialog
    LottieSuccessConfirmationDialog(
        visible = showSuccessDialog,
        title = successDialogTitle,
        message = successDialogMessage,
        confirmText = "Review Parsed Schedule",
        onDismiss = { showSuccessDialog = false }
    )

    // Lottie Feedback Overlay for Import Celebration
    LottieFeedbackOverlay(
        visible = showImportToast,
        title = "Schedule Imported! 🎓",
        message = "Classes successfully synced with alarms and notifications.",
        type = LottieFeedbackType.CELEBRATION,
        onDismiss = { showImportToast = false }
    )

    if (showCameraXScanner) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showCameraXScanner = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false
            )
        ) {
            CameraXTimetableScanner(
                onImageCaptured = { bitmap ->
                    showCameraXScanner = false
                    previewBitmap = bitmap
                    selectedMimeType = "image/jpeg"
                    selectedFileName = "camerax_timetable_scan.jpg"
                    val base64 = bitmapToBase64(bitmap)
                    if (base64 != null) {
                        selectedBase64 = base64
                        statusMessage = "Physical timetable photo captured! Tap 'Scan Now' to process with AI."
                        isSuccessStatus = true
                    } else {
                        statusMessage = "Failed to encode photo captured by CameraX."
                        isSuccessStatus = false
                    }
                },
                onDismiss = { showCameraXScanner = false }
            )
        }
    }

    if (showCropDialog && previewBitmap != null) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showCropDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false
            )
        ) {
            ImageCropView(
                bitmap = previewBitmap!!,
                onCropConfirmed = { cropped ->
                    showCropDialog = false
                    previewBitmap = cropped
                    val base64 = bitmapToBase64(cropped)
                    if (base64 != null) {
                        selectedBase64 = base64
                        statusMessage = "Image boundaries cropped successfully! Click 'Scan Now' to scan with AI."
                        isSuccessStatus = true
                    }
                },
                onCancel = { showCropDialog = false }
            )
        }
    }

    if (showFullScreenPreview && previewBitmap != null) {
        FullScreenZoomableImageDialog(
            bitmap = previewBitmap!!,
            fileName = selectedFileName,
            onDismiss = { showFullScreenPreview = false },
            onCropRequested = {
                showFullScreenPreview = false
                showCropDialog = true
            }
        )
    }
}

@Composable
private fun FullScreenZoomableImageDialog(
    bitmap: Bitmap,
    fileName: String?,
    onDismiss: () -> Unit,
    onCropRequested: () -> Unit
) {
    var scale by remember { mutableStateOf(1f) }
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Interactive Zoom and Pan Image View
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offsetX = 0f
                                        offsetY = 0f
                                    } else {
                                        scale = 2.5f
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(0.8f, 5.0f)
                                if (scale > 1f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Full Screen Timetable Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offsetX,
                                translationY = offsetY
                            )
                    )
                }

                // Top Floating Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close Preview", tint = Color.White)
                        }
                        Column {
                            Text(
                                text = fileName ?: "Full Screen Timetable",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${bitmap.width} x ${bitmap.height} px • Multi-touch Pinch & Pan",
                                color = DarkTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        }) {
                            Icon(Icons.Default.RestartAlt, contentDescription = "Reset Zoom", tint = Color.White)
                        }

                        IconButton(onClick = onCropRequested) {
                            Icon(Icons.Default.Crop, contentDescription = "Crop Image", tint = DarkPrimary)
                        }
                    }
                }

                // Bottom Gesture Tip Overlay
                Surface(
                    color = Color.Black.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 28.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Pinch to Zoom • Drag to Pan • Double-tap 2.5x",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

// Helpers for Uri & Bitmap Processing
private fun getFileNameFromUri(context: Context, uri: Uri): String? {
    var name: String? = null
    val cursor = context.contentResolver.query(uri, null, null, null, null)
    cursor?.use {
        if (it.moveToFirst()) {
            val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (nameIndex != -1) {
                name = it.getString(nameIndex)
            }
        }
    }
    return name
}

private fun processUriToDetails(context: Context, uri: Uri): Pair<String?, Bitmap?> {
    return try {
        val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
        val bitmap = BitmapFactory.decodeStream(inputStream)
        inputStream?.close()

        if (bitmap != null) {
            val base64 = bitmapToBase64(bitmap)
            Pair(base64, bitmap)
        } else {
            Pair(null, null)
        }
    } catch (e: Exception) {
        Pair(null, null)
    }
}

private fun bitmapToBase64(bitmap: Bitmap): String? {
    return try {
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
        val byteArray = outputStream.toByteArray()
        Base64.encodeToString(byteArray, Base64.NO_WRAP)
    } catch (e: Exception) {
        null
    }
}

private fun generateSampleTimetableBitmap(): Bitmap {
    val width = 900
    val height = 560
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
    }

    // Background
    paint.color = android.graphics.Color.rgb(15, 23, 42)
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

    // Header Title
    paint.color = android.graphics.Color.WHITE
    paint.textSize = 22f
    paint.isFakeBoldText = true
    canvas.drawText("CAMPUSFLOW ENGINEERING COLLEGE — WEEKLY CLASS TIMETABLE", 30f, 40f, paint)

    val colWidths = floatArrayOf(130f, 150f, 150f, 150f, 150f, 150f)
    val colHeaders = listOf("TIME", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY")

    // Draw Column Headers
    var curX = 30f
    val headerY = 65f
    val headerH = 35f

    paint.color = android.graphics.Color.rgb(30, 41, 59)
    canvas.drawRect(30f, headerY, 30f + 880f, headerY + headerH, paint)

    paint.color = android.graphics.Color.CYAN
    paint.textSize = 13f
    paint.isFakeBoldText = true

    for (i in colHeaders.indices) {
        canvas.drawText(colHeaders[i], curX + 10f, headerY + 22f, paint)
        curX += colWidths[i]
    }

    val rows = listOf(
        listOf("07:40 - 08:30", "Digital Systems", "IKS", "Communication", "Digital Systems", "Python PR"),
        listOf("08:30 - 09:20", "Communication", "Environment", "Commerce", "Operating Systems", "Python PR"),
        listOf("09:20 - 09:40", "Break", "Break", "Break", "Break", "Break"),
        listOf("09:40 - 10:30", "Free Period", "Free Period", "Database", "Web Development", "Mathematics"),
        listOf("10:30 - 11:20", "Python PR", "DSA Module 1", "Statistics PR", "Database Lab", "Statistics PR"),
        listOf("11:20 - 12:10", "Python PR", "DSA Module 1", "Statistics PR", "Database Lab", "Free Period"),
        listOf("12:10 - 13:00", "Lunch Break", "Lunch Break", "Lunch Break", "Lunch Break", "Lunch Break"),
        listOf("13:00 - 14:00", "Computer Networks", "Cloud Computing", "AI Ethics", "Soft Skills", "Sports")
    )

    var curY = headerY + headerH + 5f
    val rowH = 46f

    rows.forEachIndexed { rIdx, rowData ->
        val isBreak = rowData[1].contains("Break", ignoreCase = true)
        val rowBg = if (isBreak) {
            android.graphics.Color.rgb(39, 39, 42)
        } else if (rIdx % 2 == 0) {
            android.graphics.Color.rgb(24, 24, 27)
        } else {
            android.graphics.Color.rgb(18, 18, 20)
        }

        paint.color = rowBg
        canvas.drawRect(30f, curY, 30f + 880f, curY + rowH, paint)

        // Draw border
        paint.color = android.graphics.Color.rgb(51, 65, 85)
        paint.style = android.graphics.Paint.Style.STROKE
        paint.strokeWidth = 1f
        canvas.drawRect(30f, curY, 30f + 880f, curY + rowH, paint)
        paint.style = android.graphics.Paint.Style.FILL

        var cellX = 30f
        for (cIdx in rowData.indices) {
            val cellText = rowData[cIdx]
            paint.isFakeBoldText = cIdx == 0 || isBreak
            paint.textSize = if (cIdx == 0) 11f else 11.5f
            paint.color = when {
                cIdx == 0 -> android.graphics.Color.rgb(203, 213, 225)
                isBreak -> android.graphics.Color.rgb(251, 191, 36)
                cellText.contains("PR") || cellText.contains("Lab") -> android.graphics.Color.rgb(167, 139, 250)
                cellText.contains("Free") -> android.graphics.Color.rgb(52, 211, 153)
                else -> android.graphics.Color.WHITE
            }
            val textToDraw = if (cellText.length > 18) cellText.substring(0, 16) + ".." else cellText
            canvas.drawText(textToDraw, cellX + 8f, curY + 28f, paint)
            cellX += colWidths[cIdx]
        }

        curY += rowH + 2f
    }

    return bitmap
}
