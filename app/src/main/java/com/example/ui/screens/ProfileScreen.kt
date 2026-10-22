package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.service.FloatingOverlayService
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import com.example.util.OverlayPermissionHelper
import com.example.util.OverlayPermissionRationaleDialog
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: CampusFlowViewModel,
    onNavigateToSubscription: () -> Unit = {},
    onNavigateToAcademicPrivacy: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val user by viewModel.currentUser.collectAsState()
    val timetableList by viewModel.timetable.collectAsState()
    val assignmentList by viewModel.assignments.collectAsState()

    val profileName by viewModel.profileName.collectAsState()
    val profileCollege by viewModel.profileCollege.collectAsState()
    val profileCourse by viewModel.profileCourse.collectAsState()
    val profileDepartment by viewModel.profileDepartment.collectAsState()
    val profileYearSemester by viewModel.profileYearSemester.collectAsState()
    val profileRollNumber by viewModel.profileRollNumber.collectAsState()
    val profileEducationalDetails by viewModel.profileEducationalDetails.collectAsState()
    val profileBio by viewModel.profileBio.collectAsState()
    val profilePictureUri by viewModel.profilePictureUri.collectAsState()
    val profileCoverUri by viewModel.profileCoverUri.collectAsState()
    val profileLinkedin by viewModel.profileLinkedin.collectAsState()
    val profileGithub by viewModel.profileGithub.collectAsState()
    val profileWebsite by viewModel.profileWebsite.collectAsState()
    val profileTwitter by viewModel.profileTwitter.collectAsState()
    val defaultReminderMode by viewModel.defaultReminderMode.collectAsState()
    val communicationStyle by viewModel.communicationStyle.collectAsState()

    var smartNotificationsEnabled by remember { mutableStateOf(true) }
    var overlayNotificationsEnabled by remember { mutableStateOf(OverlayPermissionHelper.canDrawOverlays(context)) }
    var showOverlayRationaleDialog by remember { mutableStateOf(false) }

    // Re-check overlay permission when screen comes into focus
    LaunchedEffect(Unit) {
        overlayNotificationsEnabled = OverlayPermissionHelper.canDrawOverlays(context)
    }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showProfileOAuthDialog by remember { mutableStateOf(false) }
    var savedGoal by remember { mutableStateOf("Maintain a 3.8 GPA & 85% attendance") }
    var currentGoalInput by remember { mutableStateOf(savedGoal) }

    // Profile Edit Input State
    var editNameInput by remember { mutableStateOf(profileName) }
    var editCollegeInput by remember { mutableStateOf(profileCollege) }
    var editCourseInput by remember { mutableStateOf(profileCourse) }
    var editDepartmentInput by remember { mutableStateOf(profileDepartment) }
    var editYearSemesterInput by remember { mutableStateOf(profileYearSemester) }
    var editRollNumberInput by remember { mutableStateOf(profileRollNumber) }
    var editEducationalDetailsInput by remember { mutableStateOf(profileEducationalDetails) }
    var editBioInput by remember { mutableStateOf(profileBio) }
    var editLinkedinInput by remember { mutableStateOf(profileLinkedin) }
    var editGithubInput by remember { mutableStateOf(profileGithub) }
    var editWebsiteInput by remember { mutableStateOf(profileWebsite) }
    var editTwitterInput by remember { mutableStateOf(profileTwitter) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val file = File(context.filesDir, "profile_avatar.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                viewModel.updateStudentProfile(
                    name = profileName,
                    college = profileCollege,
                    course = profileCourse,
                    department = profileDepartment,
                    yearSemester = profileYearSemester,
                    rollNumber = profileRollNumber,
                    educationalDetails = profileEducationalDetails,
                    bio = profileBio,
                    pictureUri = file.absolutePath,
                    coverUri = profileCoverUri,
                    linkedin = profileLinkedin,
                    github = profileGithub,
                    website = profileWebsite,
                    twitter = profileTwitter
                ) { success ->
                    if (success) {
                        Toast.makeText(context, "Profile picture updated in Realtime Database!", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to load image: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val file = File(context.filesDir, "profile_cover.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                viewModel.updateStudentProfile(
                    name = profileName,
                    college = profileCollege,
                    course = profileCourse,
                    department = profileDepartment,
                    yearSemester = profileYearSemester,
                    rollNumber = profileRollNumber,
                    educationalDetails = profileEducationalDetails,
                    bio = profileBio,
                    pictureUri = profilePictureUri,
                    coverUri = file.absolutePath,
                    linkedin = profileLinkedin,
                    github = profileGithub,
                    website = profileWebsite,
                    twitter = profileTwitter
                ) { success ->
                    if (success) {
                        Toast.makeText(context, "Cover photo updated in Realtime Database!", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to load cover image: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppleBackground)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Cover Photo Banner with Overlay Avatar Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            // Cover Photo Banner Box (160dp height, clipped)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1C1C1E), Color(0xFF2C2C2E))))
                    .border(1.dp, AppleBorderLight, RoundedCornerShape(20.dp))
                    .testTag("cover_banner_box")
            ) {
                if (!profileCoverUri.isNullOrEmpty() && File(profileCoverUri!!).exists()) {
                    AsyncImage(
                        model = File(profileCoverUri!!),
                        contentDescription = "Cover Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF1B2030),
                                        Color(0xFF10121A),
                                        Color(0xFF261D36)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "EZflexz Default Banner",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.85f),
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Tap camera icon to customize",
                                fontSize = 10.sp,
                                color = AppleTextTertiary
                            )
                        }
                    }
                }

                // Cover Change Button
                IconButton(
                    onClick = { coverPickerLauncher.launch("image/*") },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .testTag("change_cover_button")
                ) {
                    Icon(Icons.Default.AddAPhoto, contentDescription = "Change Cover", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            // User Avatar Container Overlaid on Cover Banner
            // Total avatar size: 100.dp.
            // Top of avatar at 120.dp (120dp to 160dp = 40dp [40%] overlaps cover banner bottom).
            // 160dp to 220dp = 60dp [60%] extends cleanly below cover banner without clipping.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size(100.dp),
                contentAlignment = Alignment.Center
            ) {
                // Circular Profile Avatar Image
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(Brush.linearGradient(AppleGradientPrimary))
                        .border(3.5.dp, AppleBackground, CircleShape)
                        .clickable { photoPickerLauncher.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    if (!profilePictureUri.isNullOrEmpty() && File(profilePictureUri!!).exists()) {
                        AsyncImage(
                            model = File(profilePictureUri!!),
                            contentDescription = "Profile Picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = profileName.take(1).uppercase(),
                            color = Color.White,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Camera Badge Button aligned to bottom-right, fully visible inside avatar
                IconButton(
                    onClick = { photoPickerLauncher.launch("image/*") },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 2.dp, bottom = 2.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(ApplePrimary)
                        .border(1.5.dp, AppleBackground, CircleShape)
                        .testTag("change_avatar_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Change Profile Picture",
                        tint = Color(0xFF0C0C0E),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = profileName,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = ApplePrimary
            )
            
            val courseDeptText = listOf(profileCourse, profileDepartment).filter { it.isNotBlank() }.joinToString(" • ")
            if (courseDeptText.isNotBlank()) {
                Surface(
                    color = ApplePrimary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.padding(vertical = 2.dp)
                ) {
                    Text(
                        text = courseDeptText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ApplePrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            val collegeSemText = listOf(profileCollege, profileYearSemester).filter { it.isNotBlank() }.joinToString(" • ")
            if (collegeSemText.isNotBlank()) {
                Text(
                    text = collegeSemText,
                    fontSize = 12.sp,
                    color = AppleSecondary,
                    fontWeight = FontWeight.Medium
                )
            }

            if (profileRollNumber.isNotBlank()) {
                Text(
                    text = "Roll / Student ID: $profileRollNumber",
                    fontSize = 11.sp,
                    color = AppleSecondary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    editNameInput = profileName
                    editCollegeInput = profileCollege
                    editCourseInput = profileCourse
                    editDepartmentInput = profileDepartment
                    editYearSemesterInput = profileYearSemester
                    editRollNumberInput = profileRollNumber
                    editEducationalDetailsInput = profileEducationalDetails
                    editBioInput = profileBio
                    editLinkedinInput = profileLinkedin
                    editGithubInput = profileGithub
                    editWebsiteInput = profileWebsite
                    editTwitterInput = profileTwitter
                    showEditProfileDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                modifier = Modifier.testTag("edit_profile_info_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Edit Student Profile", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Section: Active Subscription & Membership Card
        val subscriptionState by viewModel.currentUserSubscription.collectAsState()
        Surface(
            onClick = onNavigateToSubscription,
            color = AppleCardBg,
            shape = RoundedCornerShape(18.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, ApplePrimary.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("subscription_membership_card")
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = ApplePrimary.copy(alpha = 0.15f),
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(24.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(subscriptionState?.planName ?: "Campus Free Tier", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AppleTextPrimary)
                        Surface(color = Color(0xFF34C759).copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                            Text(subscriptionState?.status ?: "ACTIVE", color = Color(0xFF34C759), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                    Text("Manage plans, AI quotas, invoices & student discounts", fontSize = 12.sp, color = AppleSecondary)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = "Manage", tint = AppleSecondary)
            }
        }

        // Section: Personal & Academic Profile Card
        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
            modifier = Modifier.fillMaxWidth().testTag("academic_profile_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.School, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                        Text("Academic Profile", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ApplePrimary)
                    }
                    IconButton(onClick = {
                        editNameInput = profileName
                        editCollegeInput = profileCollege
                        editCourseInput = profileCourse
                        editDepartmentInput = profileDepartment
                        editYearSemesterInput = profileYearSemester
                        editRollNumberInput = profileRollNumber
                        editEducationalDetailsInput = profileEducationalDetails
                        editBioInput = profileBio
                        editLinkedinInput = profileLinkedin
                        editGithubInput = profileGithub
                        editWebsiteInput = profileWebsite
                        editTwitterInput = profileTwitter
                        showEditProfileDialog = true
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Academic Profile", tint = AppleSecondary, modifier = Modifier.size(16.dp))
                    }
                }

                HorizontalDivider(color = AppleBorderLight.copy(alpha = 0.5f))

                ProfileDetailRow(icon = Icons.Default.AccountBalance, label = "College / University", value = profileCollege)
                ProfileDetailRow(icon = Icons.Default.Class, label = "Course / Program", value = profileCourse)
                ProfileDetailRow(icon = Icons.Default.Category, label = "Department / Branch", value = profileDepartment)
                ProfileDetailRow(icon = Icons.Default.DateRange, label = "Year & Semester", value = profileYearSemester)
                ProfileDetailRow(icon = Icons.Default.Badge, label = "Roll Number / ID", value = profileRollNumber.ifBlank { "Not Specified" })
            }
        }

        // Section: Educational Background
        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
            modifier = Modifier.fillMaxWidth().testTag("educational_details_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.MenuBook, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                    Text("Educational Details", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ApplePrimary)
                }
                Text(
                    text = profileEducationalDetails.ifBlank { "No educational details provided yet. Tap 'Edit Student Profile' to update your background." },
                    fontSize = 13.sp,
                    color = AppleTextPrimary,
                    lineHeight = 18.sp
                )
            }
        }

        // Section: Short Bio / About Me
        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
            modifier = Modifier.fillMaxWidth().testTag("short_bio_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                    Text("About Me", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ApplePrimary)
                }
                Text(
                    text = profileBio.ifBlank { "No short bio added yet. Tap 'Edit Student Profile' to share a brief introduction about yourself." },
                    fontSize = 13.sp,
                    color = AppleTextPrimary,
                    lineHeight = 18.sp
                )
            }
        }

        // Section: Social & Professional Profiles
        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
            modifier = Modifier.fillMaxWidth().testTag("social_links_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                    Text("Social & Professional Profiles", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ApplePrimary)
                }

                HorizontalDivider(color = AppleBorderLight.copy(alpha = 0.5f))

                if (profileLinkedin.isNotBlank()) {
                    ProfileSocialLinkRow(icon = Icons.Default.Work, label = "LinkedIn", url = profileLinkedin)
                }
                if (profileGithub.isNotBlank()) {
                    ProfileSocialLinkRow(icon = Icons.Default.Code, label = "GitHub", url = profileGithub)
                }
                if (profileWebsite.isNotBlank()) {
                    ProfileSocialLinkRow(icon = Icons.Default.Language, label = "Website / Portfolio", url = profileWebsite)
                }
                if (profileTwitter.isNotBlank()) {
                    ProfileSocialLinkRow(icon = Icons.Default.AlternateEmail, label = "Twitter / X", url = profileTwitter)
                }

                if (profileLinkedin.isBlank() && profileGithub.isBlank() && profileWebsite.isBlank() && profileTwitter.isBlank()) {
                    Text(
                        text = "No social profiles added yet. Tap 'Edit Student Profile' to connect your LinkedIn, GitHub, portfolio, or X handles.",
                        fontSize = 12.sp,
                        color = AppleSecondary
                    )
                }
            }
        }

        // Section: Campus Mail Connection (Gmail OAuth 2.0)
        val gmailToken by viewModel.gmailAccessToken.collectAsState()
        val gmailEmail by viewModel.gmailEmail.collectAsState()

        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Mail, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                        Text("Campus Mail Connection", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (gmailToken != null) ColorSuccess.copy(alpha = 0.15f) else AppleSystemGray)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (gmailToken != null) "Linked" else "Not Linked",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (gmailToken != null) ColorSuccess else AppleSecondary
                        )
                    }
                }
                Text(
                    text = if (gmailToken != null) {
                        "Linked to: $gmailEmail. Realtime synchronization enabled with instant database backup and mail notifications."
                    } else {
                        "Not connected to Google Mail. Connect using Google Sign-In below to store your linked inbox and receive confirmation emails."
                    },
                    fontSize = 12.sp,
                    color = AppleSecondary
                )
                
                if (gmailToken != null) {
                    Button(
                        onClick = { viewModel.disconnectGmail() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ColorError.copy(alpha = 0.15f),
                            contentColor = ColorError
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Disconnect Google Inbox", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                } else {
                    Button(
                        onClick = { showProfileOAuthDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApplePrimary,
                            contentColor = Color(0xFF0C0C0E)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("connect_gmail_profile_button")
                    ) {
                        Icon(Icons.Default.Mail, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Connect Gmail Account", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Section: Smart Notification Permission
        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                        Text("Smart Lecture Reminders", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                    }
                    Switch(
                        checked = smartNotificationsEnabled,
                        onCheckedChange = { isChecked ->
                            if (isChecked && timetableList.isEmpty()) {
                                smartNotificationsEnabled = false
                                Toast.makeText(context, "Add timetable entries first to enable lecture alarms!", Toast.LENGTH_SHORT).show()
                            } else {
                                smartNotificationsEnabled = isChecked
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF0C0C0E),
                            checkedTrackColor = ApplePrimary,
                            uncheckedThumbColor = AppleTertiary,
                            uncheckedTrackColor = AppleSystemGray
                        )
                    )
                }
                
                Text(
                    text = if (timetableList.isEmpty()) {
                        "Please add your Class Timetable on the Schedule screen first. Lecture reminders depend on your active timetable!"
                    } else {
                        "Enable personalized notifications. Receive exact alarms 15 minutes prior to lectures, exam reminders, and assignment deadline alerts via AlarmManager & WorkManager."
                    },
                    fontSize = 12.sp,
                    color = if (timetableList.isEmpty()) ColorWarning else AppleSecondary,
                    fontWeight = if (timetableList.isEmpty()) FontWeight.Bold else FontWeight.Normal
                )

                if (smartNotificationsEnabled || timetableList.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        // Default Reminder Style Preference Selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Default Lecture Reminder Style",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = ApplePrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = defaultReminderMode == "Notification",
                                    onClick = { viewModel.setDefaultReminderMode("Notification") },
                                    label = { Text("Task Notification", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ApplePrimary,
                                        selectedLabelColor = Color(0xFF0C0C0E),
                                        containerColor = Color.White.copy(alpha = 0.08f),
                                        labelColor = AppleSecondary
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = defaultReminderMode == "Alarm",
                                    onClick = { viewModel.setDefaultReminderMode("Alarm") },
                                    label = { Text("Loud Alarm", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ApplePrimary,
                                        selectedLabelColor = Color(0xFF0C0C0E),
                                        containerColor = Color.White.copy(alpha = 0.08f),
                                        labelColor = AppleSecondary
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val nextSubject = timetableList.firstOrNull()?.subject ?: "Computer Science"
                                    val room = timetableList.firstOrNull()?.classroom ?: "Room 101"
                                    com.example.receiver.ReminderNotificationService.showNotification(
                                        context = context,
                                        id = (System.currentTimeMillis() % 10000).toInt(),
                                        title = "Upcoming Class in 15m: $nextSubject",
                                        message = "Lecture in $room starts soon. Don't forget your notes!",
                                        type = "lecture",
                                        subject = nextSubject,
                                        reminderMode = "Notification"
                                    )
                                    Toast.makeText(context, "Test Task Notification sent!", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AppleSecondary),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppleSecondary),
                                modifier = Modifier.weight(1f).testTag("test_class_notification_button")
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = null, tint = AppleSecondary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Test Notification", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AppleSecondary)
                            }

                            OutlinedButton(
                                onClick = {
                                    val nextAssignment = assignmentList.firstOrNull()?.title ?: "Lab Report Submission"
                                    val subjectName = assignmentList.firstOrNull()?.subject ?: "Physics"
                                    com.example.receiver.ReminderNotificationService.showNotification(
                                        context = context,
                                        id = (System.currentTimeMillis() % 10000).toInt() + 100,
                                        title = "Assignment Deadline Alert",
                                        message = "\"$nextAssignment\" for $subjectName is due tomorrow!",
                                        type = "assignment",
                                        subject = subjectName,
                                        reminderMode = "Alarm"
                                    )
                                    Toast.makeText(context, "Test Loud Alarm sent!", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AppleSecondary),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppleSecondary),
                                modifier = Modifier.weight(1f).testTag("test_assignment_notification_button")
                            ) {
                                Icon(Icons.Default.Alarm, contentDescription = null, tint = AppleSecondary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Test Loud Alarm", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AppleSecondary)
                            }
                        }

                        Button(
                            onClick = {
                                com.example.receiver.ReminderSyncWorker.triggerImmediateSync(context)
                                viewModel.timetable.value.let { tt ->
                                    com.example.receiver.ReminderScheduler.scheduleAllReminders(
                                        context = context,
                                        timetable = tt,
                                        exams = viewModel.exams.value,
                                        assignments = viewModel.assignments.value
                                    )
                                }
                                Toast.makeText(context, "AlarmManager & WorkManager sync complete! Scheduled ${timetableList.size} classes & ${assignmentList.size} assignments.", Toast.LENGTH_LONG).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("sync_reminders_now_button")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Resync AlarmManager & WorkManager Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Section: Communication Style (HErO System)
        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
            modifier = Modifier.fillMaxWidth().testTag("hero_communication_style_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                        Text("App Communication Style", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (communicationStyle == com.example.util.CommunicationStyle.HERO) Color(0xFFFF9500).copy(alpha = 0.2f) else AppleSystemGray)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (communicationStyle == com.example.util.CommunicationStyle.HERO) "HErO Active 🔥" else "Default",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (communicationStyle == com.example.util.CommunicationStyle.HERO) Color(0xFFFF9500) else AppleSecondary
                        )
                    }
                }

                Text(
                    text = "Choose your preferred vibe across Campus Flow. HErO brings a modern, energetic, student-focused communication style with instant feedback.",
                    fontSize = 12.sp,
                    color = AppleSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = communicationStyle == com.example.util.CommunicationStyle.DEFAULT,
                        onClick = { viewModel.setCommunicationStyle(com.example.util.CommunicationStyle.DEFAULT) },
                        label = {
                            Text("Default", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ApplePrimary,
                            selectedLabelColor = Color(0xFF0C0C0E),
                            containerColor = Color.White.copy(alpha = 0.08f),
                            labelColor = AppleSecondary
                        ),
                        modifier = Modifier.weight(1f).testTag("select_default_style_button")
                    )

                    FilterChip(
                        selected = communicationStyle == com.example.util.CommunicationStyle.HERO,
                        onClick = { viewModel.setCommunicationStyle(com.example.util.CommunicationStyle.HERO) },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text("HErO 🔥", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFFF9500),
                            selectedLabelColor = Color.Black,
                            containerColor = Color.White.copy(alpha = 0.08f),
                            labelColor = AppleSecondary
                        ),
                        modifier = Modifier.weight(1f).testTag("select_hero_style_button")
                    )
                }
            }
        }

        // Section: Floating Pop-up Notifications (Display Over Other Apps)
        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("floating_overlay_settings_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = ApplePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Floating Pop-up Alerts",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = ApplePrimary
                            )
                            Text(
                                text = "Display Over Other Apps",
                                fontSize = 11.sp,
                                color = AppleSecondary
                            )
                        }
                    }

                    Switch(
                        checked = overlayNotificationsEnabled,
                        onCheckedChange = { isChecked ->
                            if (isChecked) {
                                if (OverlayPermissionHelper.canDrawOverlays(context)) {
                                    overlayNotificationsEnabled = true
                                    Toast.makeText(context, "Floating Pop-up Alerts Enabled!", Toast.LENGTH_SHORT).show()
                                } else {
                                    showOverlayRationaleDialog = true
                                }
                            } else {
                                overlayNotificationsEnabled = false
                                Toast.makeText(context, "Floating Pop-up Alerts Disabled.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF0C0C0E),
                            checkedTrackColor = ApplePrimary,
                            uncheckedThumbColor = AppleTertiary,
                            uncheckedTrackColor = AppleSystemGray
                        )
                    )
                }

                Text(
                    text = "Receive lightweight floating pop-up cards for urgent exam countdowns, timetable room changes, and campus announcements on top of other apps.",
                    fontSize = 12.sp,
                    color = AppleSecondary
                )

                if (overlayNotificationsEnabled) {
                    Button(
                        onClick = {
                            FloatingOverlayService.triggerOverlay(
                                context = context,
                                title = "Physics Midterm Moved to Room 302",
                                message = "Exam starts in 15 minutes! Tap to view full details and study materials.",
                                category = "EXAM",
                                route = "exams"
                            )
                            Toast.makeText(context, "Showing floating pop-up overlay...", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApplePrimary,
                            contentColor = Color(0xFF0C0C0E)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_floating_overlay_button")
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Floating Pop-up Card", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                } else {
                    OutlinedButton(
                        onClick = { showOverlayRationaleDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp), tint = ApplePrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Grant System Overlay Permission", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ApplePrimary)
                    }
                }
            }
        }

        if (showOverlayRationaleDialog) {
            OverlayPermissionRationaleDialog(
                onConfirm = {
                    showOverlayRationaleDialog = false
                    OverlayPermissionHelper.openOverlaySettings(context)
                },
                onDismiss = {
                    showOverlayRationaleDialog = false
                }
            )
        }

        // Section: Study Goals
        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.TrendingUp, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                        Text("Personal Study Goal", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                    }
                    IconButton(onClick = {
                        currentGoalInput = savedGoal
                        showGoalDialog = true
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Goal", tint = AppleSecondary, modifier = Modifier.size(18.dp))
                    }
                }
                Text(
                    text = savedGoal,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ApplePrimary
                )
            }
        }

        // --- SECTION: Universal App Updates & Version Management ---
        val currentUserRole by viewModel.currentUserRole.collectAsState()
        val currentUserEmail by viewModel.currentUser.collectAsState()
        val isUserAdmin = currentUserRole.equals("admin", true) || com.example.ui.auth.AdminAuthSecurity.isMainAdminUsername(currentUserEmail ?: "")
        val isUpdateAvailable by viewModel.isUpdateAvailable.collectAsState()
        val latestRelease by viewModel.latestAppRelease.collectAsState()
        val isCheckingForUpdates by viewModel.isCheckingForUpdates.collectAsState()
        val isDownloadingUpdate by viewModel.isDownloadingUpdate.collectAsState()
        var showAdminReleaseDialog by remember { mutableStateOf(false) }

        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = CardDefaults.outlinedCardBorder().copy(
                brush = Brush.verticalGradient(
                    if (isUpdateAvailable) listOf(ApplePrimary, ApplePrimary.copy(alpha = 0.3f))
                    else listOf(AppleBorderLight, Color.White.copy(alpha = 0.5f))
                )
            ),
            modifier = Modifier.fillMaxWidth().testTag("app_version_updates_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (isUpdateAvailable) Icons.Default.SystemUpdate else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (isUpdateAvailable) ApplePrimary else Color(0xFF34C759),
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text("App Version & Updates", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                            Text(
                                text = if (isUpdateAvailable) "New official release ready to install" else "CampusFlow is on the latest version",
                                fontSize = 11.sp,
                                color = AppleSecondary
                            )
                        }
                    }

                    if (isUpdateAvailable) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ApplePrimary.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "UPDATE AVAILABLE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ApplePrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF34C759).copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "UP TO DATE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF34C759),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (isUpdateAvailable && latestRelease != null) {
                    val rel = latestRelease!!
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.05f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = rel.title.ifBlank { "Version ${rel.versionName} Release" },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = AppleTextPrimary
                                )
                                Text(
                                    text = "v${rel.versionName}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    color = ApplePrimary
                                )
                            }

                            if (rel.releaseNotes.isNotBlank()) {
                                Text(
                                    text = rel.releaseNotes,
                                    fontSize = 12.sp,
                                    color = AppleSecondary,
                                    lineHeight = 16.sp
                                )
                            }

                            val sizeMb = if (rel.fileSizeBytes > 0) String.format(Locale.US, "%.1f MB", rel.fileSizeBytes / (1024.0 * 1024.0)) else "18.5 MB"
                            Text(
                                text = "Package Size: $sizeMb • Released by verified Admin",
                                fontSize = 10.sp,
                                color = AppleSecondary
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.startApkDownloadAndUpdate(context, rel) },
                            colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                            shape = RoundedCornerShape(12.dp),
                            enabled = !isDownloadingUpdate,
                            modifier = Modifier.weight(1f).testTag("update_now_button")
                        ) {
                            if (isDownloadingUpdate) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF0C0C0E))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Downloading Update...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Update Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedButton(
                            onClick = { viewModel.openDownloadPageInBrowser(context) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("direct_download_link_button")
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Web Link", fontSize = 12.sp, color = ApplePrimary)
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.04f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Installed: v${viewModel.currentAppVersionName}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AppleTextPrimary)
                                Text("Build code ${viewModel.currentAppVersionCode} • Production Release", fontSize = 11.sp, color = AppleSecondary)
                            }

                            Button(
                                onClick = {
                                    viewModel.checkForUpdates(forceRefresh = true) { isAvail, release ->
                                        if (isAvail && release != null) {
                                            Toast.makeText(context, "New update v${release.versionName} is available!", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "You are using the latest version of CampusFlow.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AppleSystemGray, contentColor = AppleTextPrimary),
                                shape = RoundedCornerShape(10.dp),
                                enabled = !isCheckingForUpdates,
                                modifier = Modifier.testTag("check_for_updates_button")
                            ) {
                                if (isCheckingForUpdates) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = ApplePrimary)
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Check for Updates", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Dedicated Admin Universal APK Manager Trigger (Only visible to verified Admins)
                if (isUserAdmin) {
                    HorizontalDivider(color = AppleBorderLight.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(16.dp))
                            Text("Admin Mode: Universal Distribution", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                        }

                        TextButton(
                            onClick = { showAdminReleaseDialog = true },
                            modifier = Modifier.testTag("admin_manage_releases_button")
                        ) {
                            Icon(Icons.Default.Publish, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Publish New APK", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                        }
                    }
                }
            }
        }

        // Admin Quick Publish Modal Dialog from Profile
        if (showAdminReleaseDialog && isUserAdmin) {
            var quickVerName by remember { mutableStateOf("1.2.0") }
            var quickVerCode by remember { mutableStateOf("3") }
            var quickTitle by remember { mutableStateOf("CampusFlow Official Universal Update") }
            var quickNotes by remember { mutableStateOf("• One-tap quick date & time selectors\n• Full editing support for schedules, exams, and assignments\n• Performance optimizations") }
            var quickApkUrl by remember { mutableStateOf(viewModel.apkDownloadUrl.value) }
            var quickMandatory by remember { mutableStateOf(false) }
            var quickSendAlert by remember { mutableStateOf(true) }
            var isQuickPublishing by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { showAdminReleaseDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, tint = ApplePrimary)
                        Text("Publish Universal APK Update", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    ) {
                        Text("Publish a new APK release to all universal users in real time. Normal users will see an instant 'Update Available' banner.", fontSize = 12.sp, color = AppleSecondary)

                        OutlinedTextField(
                            value = quickVerName,
                            onValueChange = { quickVerName = it },
                            label = { Text("Version Name (e.g. 1.2.0)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = quickVerCode,
                            onValueChange = { quickVerCode = it },
                            label = { Text("Build Code (e.g. 2)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = quickTitle,
                            onValueChange = { quickTitle = it },
                            label = { Text("Release Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = quickApkUrl,
                            onValueChange = { quickApkUrl = it },
                            label = { Text("Direct HTTPS APK URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = quickNotes,
                            onValueChange = { quickNotes = it },
                            label = { Text("Release Notes") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Mandatory Update", fontSize = 12.sp, color = AppleTextPrimary)
                            Switch(
                                checked = quickMandatory,
                                onCheckedChange = { quickMandatory = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0C0C0E), checkedTrackColor = ApplePrimary)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val code = quickVerCode.toIntOrNull() ?: 2
                            isQuickPublishing = true
                            viewModel.publishUniversalApkRelease(
                                versionCode = code,
                                versionName = quickVerName,
                                title = quickTitle,
                                releaseNotes = quickNotes,
                                apkUrl = quickApkUrl,
                                fileSizeBytes = 18_450_000L,
                                isMandatory = quickMandatory,
                                sendBroadcastAlert = quickSendAlert
                            ) { success, msg ->
                                isQuickPublishing = false
                                showAdminReleaseDialog = false
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                        enabled = !isQuickPublishing
                    ) {
                        if (isQuickPublishing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF0C0C0E))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Publishing...", fontSize = 12.sp)
                        } else {
                            Text("Publish Real-Time", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAdminReleaseDialog = false }) {
                        Text("Cancel", color = AppleSecondary)
                    }
                },
                containerColor = AppleCardBg
            )
        }

        // --- SECTION: Share App & Configurable Download Links ---
        val shareDownloadMode by viewModel.shareDownloadMode.collectAsState()
        val websiteDownloadUrl by viewModel.websiteDownloadUrl.collectAsState()
        val apkDownloadUrl by viewModel.apkDownloadUrl.collectAsState()
        var showShareConfigDialog by remember { mutableStateOf(false) }

        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
            modifier = Modifier.fillMaxWidth().testTag("share_app_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                        Column {
                            Text("Share Campus Flow", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                            Text("Spread the word with classmates", fontSize = 11.sp, color = AppleSecondary)
                        }
                    }
                    IconButton(onClick = { showShareConfigDialog = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Share Settings", tint = AppleSecondary, modifier = Modifier.size(18.dp))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.05f),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Active Download Option:", fontSize = 11.sp, color = AppleSecondary)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ApplePrimary.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (shareDownloadMode == "APK") "Direct APK Download" else "Official Website Download",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ApplePrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = viewModel.getShareAppMessage(),
                            fontSize = 12.sp,
                            color = AppleTextPrimary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.shareApp(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("share_app_primary_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share App Now", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Button(
                        onClick = { viewModel.openDownloadPageInBrowser(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2C2C2E), contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("open_download_link_button")
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Open Link", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { showShareConfigDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("configure_share_link_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (showShareConfigDialog) {
            var tempMode by remember { mutableStateOf(shareDownloadMode) }
            var tempWebsite by remember { mutableStateOf(websiteDownloadUrl) }
            var tempApk by remember { mutableStateOf(apkDownloadUrl) }

            AlertDialog(
                onDismissRequest = { showShareConfigDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = ApplePrimary)
                        Text("Share App Download Link Settings", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    ) {
                        Text("Select which official HTTPS download link to include when sharing Campus Flow with friends and classmates:", fontSize = 12.sp, color = AppleSecondary)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = tempMode == "WEBSITE",
                                onClick = { tempMode = "WEBSITE" },
                                label = { Text("Official Web Portal", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                leadingIcon = { Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = tempMode == "APK",
                                onClick = { tempMode = "APK" },
                                label = { Text("Direct APK URL", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                leadingIcon = { Icon(Icons.Default.GetApp, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = tempWebsite,
                            onValueChange = { tempWebsite = it },
                            label = { Text("Official Web Download Page (HTTPS)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = tempApk,
                            onValueChange = { tempApk = it },
                            label = { Text("Direct APK Hosting URL (HTTPS)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        TextButton(
                            onClick = {
                                viewModel.resetShareUrlToDefault()
                                tempWebsite = viewModel.websiteDownloadUrl.value
                                tempApk = viewModel.apkDownloadUrl.value
                                Toast.makeText(context, "Reset to official hosting URL", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(14.dp), tint = ApplePrimary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset to Official Hosting URL", fontSize = 11.sp, color = ApplePrimary, fontWeight = FontWeight.Bold)
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.06f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Live Shared Message Preview:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AppleSecondary)
                                val previewLink = if (tempMode == "APK") tempApk else tempWebsite
                                Text(
                                    text = "Download Campus Flow — manage your college schedule, attendance, and notes:\n\n$previewLink",
                                    fontSize = 11.sp,
                                    color = AppleTextPrimary
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.setShareDownloadMode(tempMode)
                            viewModel.updateDownloadUrls(tempWebsite, tempApk)
                            showShareConfigDialog = false
                            Toast.makeText(context, "Share link configuration saved!", Toast.LENGTH_SHORT).show()
                            viewModel.shareApp(context)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E))
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save & Share", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showShareConfigDialog = false }) {
                        Text("Cancel", color = AppleSecondary)
                    }
                },
                containerColor = AppleSurface
            )
        }

        // --- SECTION: Support Queries & Service Number Request ---
        val adminTickets by viewModel.adminTickets.collectAsState()
        val userEmail by viewModel.currentUser.collectAsState()
        val myTickets = remember(adminTickets, userEmail) {
            adminTickets.filter { it.userId.equals(userEmail, ignoreCase = true) || it.userId.isBlank() }
        }

        var showQuerySupportDialog by remember { mutableStateOf(false) }
        var queryTitleInput by remember { mutableStateOf("") }
        var queryDescInput by remember { mutableStateOf("") }
        var queryCategoryInput by remember { mutableStateOf("Academic") }
        var requestServiceNoCheck by remember { mutableStateOf(true) }

        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
            modifier = Modifier.fillMaxWidth().testTag("support_queries_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.SupportAgent, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                        Column {
                            Text("Queries & Support Service", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                            Text("Request & track official service numbers", fontSize = 11.sp, color = AppleSecondary)
                        }
                    }

                    Button(
                        onClick = { showQuerySupportDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Query", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (myTickets.isEmpty()) {
                    Text(
                        text = "No support queries submitted yet. Need help with timetable, exams, or fee receipts? Submit a query and request an official Service Number for tracking.",
                        fontSize = 12.sp,
                        color = AppleSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        myTickets.take(3).forEach { ticket ->
                            val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(ticket.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AppleTextPrimary)
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = when {
                                                ticket.serviceNumber.isNotBlank() -> ColorSuccess.copy(alpha = 0.15f)
                                                ticket.serviceNumberRequested -> ColorWarning.copy(alpha = 0.15f)
                                                else -> AppleSystemGray
                                            }
                                        ) {
                                            Text(
                                                text = when {
                                                    ticket.serviceNumber.isNotBlank() -> "SERVICE NO ISSUED"
                                                    ticket.serviceNumberRequested -> "SRV NUMBER REQUESTED"
                                                    else -> ticket.status.uppercase()
                                                },
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = when {
                                                    ticket.serviceNumber.isNotBlank() -> ColorSuccess
                                                    ticket.serviceNumberRequested -> ColorWarning
                                                    else -> AppleSecondary
                                                },
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(ticket.description, fontSize = 11.sp, color = AppleSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)

                                    if (ticket.serviceNumber.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(Icons.Default.ConfirmationNumber, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(14.dp))
                                                Text("Service No: ${ticket.serviceNumber}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ApplePrimary)
                                            }
                                            TextButton(
                                                onClick = {
                                                    clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(ticket.serviceNumber))
                                                    Toast.makeText(context, "Copied Service No: ${ticket.serviceNumber}", Toast.LENGTH_SHORT).show()
                                                },
                                                contentPadding = PaddingValues(0.dp)
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(12.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Copy", fontSize = 11.sp, color = ApplePrimary, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    } else if (!ticket.serviceNumberRequested) {
                                        TextButton(
                                            onClick = {
                                                viewModel.requestServiceNumberForTicket(ticket.id)
                                                Toast.makeText(context, "Requested service number from admin!", Toast.LENGTH_SHORT).show()
                                            },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Icon(Icons.Default.ConfirmationNumber, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(12.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Request Service Number", fontSize = 11.sp, color = ApplePrimary, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    if (ticket.replies.isNotEmpty()) {
                                        HorizontalDivider(color = AppleBorderLight.copy(alpha = 0.4f))
                                        Text("Latest Update:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                                        val lastReply = ticket.replies.last()
                                        Text("${lastReply.sender}: ${lastReply.message}", fontSize = 11.sp, color = AppleTextPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showQuerySupportDialog) {
            AlertDialog(
                onDismissRequest = { showQuerySupportDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.SupportAgent, contentDescription = null, tint = ApplePrimary)
                        Text("Submit Query Support Ticket", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = queryTitleInput,
                            onValueChange = { queryTitleInput = it },
                            label = { Text("Query Subject / Title") },
                            placeholder = { Text("e.g., Timetable conflict in CS201") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = queryDescInput,
                            onValueChange = { queryDescInput = it },
                            label = { Text("Description of Query") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { requestServiceNoCheck = !requestServiceNoCheck }) {
                            Checkbox(
                                checked = requestServiceNoCheck,
                                onCheckedChange = { requestServiceNoCheck = it }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Request Official Service Tracking Number", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ApplePrimary)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (queryTitleInput.isNotBlank() && queryDescInput.isNotBlank()) {
                                viewModel.sendUserMessage(
                                    title = queryTitleInput,
                                    description = queryDescInput,
                                    category = queryCategoryInput,
                                    priority = "Medium",
                                    requestServiceNumber = requestServiceNoCheck
                                )
                                Toast.makeText(context, "Query submitted! " + if (requestServiceNoCheck) "Service number requested." else "", Toast.LENGTH_SHORT).show()
                                queryTitleInput = ""
                                queryDescInput = ""
                                showQuerySupportDialog = false
                            } else {
                                Toast.makeText(context, "Please enter title and description", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E))
                    ) {
                        Text("Submit Query", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showQuerySupportDialog = false }) {
                        Text("Cancel", color = AppleSecondary)
                    }
                },
                containerColor = AppleSurface
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // --- SECTION: Privacy & Academic Detection Settings ---
        val detectionConfig by viewModel.detectionConfig.collectAsState()
        Card(
            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
            shape = RoundedCornerShape(18.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("academic_privacy_settings_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(22.dp))
                        Column {
                            Text("Academic Detection & Privacy", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                            Text("Connected source & privacy controls", fontSize = 11.sp, color = AppleSecondary)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (detectionConfig.isPermissionGranted) ColorSuccess.copy(alpha = 0.15f) else ColorError.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = if (detectionConfig.isPermissionGranted) "PERMISSION ON" else "PERMISSION OFF",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (detectionConfig.isPermissionGranted) ColorSuccess else ColorError,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = "“Campus Flow only detects academic information such as subjects, assignments, practicals, projects, exams and submission dates. Personal information is not collected or stored.”",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = AppleTextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Source: ${detectionConfig.selectedSourceGroup}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppleTextPrimary
                    )

                    Button(
                        onClick = onNavigateToAcademicPrivacy,
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("manage_privacy_detection_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Manage", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Log out button
        Button(
            onClick = { viewModel.logout() },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3B30)),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("logout_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.ExitToApp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Log Out Account", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White, textAlign = TextAlign.Center)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // --- Bottom Section for Normal User Profile: The EZflexz ---
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("the_ezflexz_profile_bottom_section")
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                AppleBorderLight,
                                Color.Transparent
                            )
                        )
                    )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "The EZflexz",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = ApplePrimary,
                letterSpacing = 1.4.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Campus Flow Experience",
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                color = AppleTextTertiary,
                letterSpacing = 0.6.sp,
                textAlign = TextAlign.Center
            )
        }
    }

    // Edit Profile Details Dialog
    if (showEditProfileDialog) {
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = AppleSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.EditNote, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(24.dp))
                    Text("Edit Student Profile", fontWeight = FontWeight.Bold, color = ApplePrimary, fontSize = 18.sp)
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = editNameInput,
                        onValueChange = { editNameInput = it },
                        label = { Text("Full Name *", color = AppleTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_name_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = editCollegeInput,
                        onValueChange = { editCollegeInput = it },
                        label = { Text("College / University Name *", color = AppleTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_college_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = editCourseInput,
                        onValueChange = { editCourseInput = it },
                        label = { Text("Course / Program Name *", color = AppleTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_course_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = editDepartmentInput,
                        onValueChange = { editDepartmentInput = it },
                        label = { Text("Department / Branch *", color = AppleTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_dept_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = editYearSemesterInput,
                        onValueChange = { editYearSemesterInput = it },
                        label = { Text("Year & Semester *", color = AppleTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_year_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = editRollNumberInput,
                        onValueChange = { editRollNumberInput = it },
                        label = { Text("Roll Number / ID (Optional)", color = AppleTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_roll_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = editEducationalDetailsInput,
                        onValueChange = { editEducationalDetailsInput = it },
                        label = { Text("Educational Background / Qualifications", color = AppleTextSecondary) },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_edu_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = editBioInput,
                        onValueChange = { editBioInput = it },
                        label = { Text("Short Bio / About Me (Optional)", color = AppleTextSecondary) },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_bio_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = editLinkedinInput,
                        onValueChange = { editLinkedinInput = it },
                        label = { Text("LinkedIn Profile URL (Optional)", color = AppleTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_linkedin_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = editGithubInput,
                        onValueChange = { editGithubInput = it },
                        label = { Text("GitHub Profile URL (Optional)", color = AppleTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_github_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = editWebsiteInput,
                        onValueChange = { editWebsiteInput = it },
                        label = { Text("Personal Website / Portfolio (Optional)", color = AppleTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_website_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = editTwitterInput,
                        onValueChange = { editTwitterInput = it },
                        label = { Text("Twitter / X Handle or URL (Optional)", color = AppleTextSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_twitter_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary
                        )
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { photoPickerLauncher.launch("image/*") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Avatar", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { coverPickerLauncher.launch("image/*") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cover", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editNameInput.isNotBlank()) {
                            viewModel.updateStudentProfile(
                                name = editNameInput.trim(),
                                college = editCollegeInput.trim(),
                                course = editCourseInput.trim(),
                                department = editDepartmentInput.trim(),
                                yearSemester = editYearSemesterInput.trim(),
                                rollNumber = editRollNumberInput.trim(),
                                educationalDetails = editEducationalDetailsInput.trim(),
                                bio = editBioInput.trim(),
                                pictureUri = profilePictureUri,
                                coverUri = profileCoverUri,
                                linkedin = editLinkedinInput.trim(),
                                github = editGithubInput.trim(),
                                website = editWebsiteInput.trim(),
                                twitter = editTwitterInput.trim()
                            ) { success ->
                                showEditProfileDialog = false
                                if (success) {
                                    Toast.makeText(context, "Profile updated & saved to Realtime Database!", Toast.LENGTH_LONG).show()
                                } else {
                                    Toast.makeText(context, "Profile updated locally.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            Toast.makeText(context, "Please enter your name", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save Changes", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("Cancel", color = AppleTextSecondary)
                }
            }
        )
    }

    if (showProfileOAuthDialog) {
        val oAuthClientId = "1048848953955-o1fgt3gjqesg548g69sj0qhn2mq949os.apps.googleusercontent.com"
        GoogleOAuthWebView(
            clientId = oAuthClientId,
            onTokenAcquired = { token ->
                showProfileOAuthDialog = false
                Toast.makeText(context, "Connecting Google account & sending confirmation email...", Toast.LENGTH_SHORT).show()
                viewModel.connectGmail(token, null) { success, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            },
            onDismiss = { showProfileOAuthDialog = false }
        )
    }

    // Goal Edit Dialog
    if (showGoalDialog) {
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            containerColor = AppleSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Update Study Goal", fontWeight = FontWeight.Bold, color = ApplePrimary, fontSize = 18.sp) },
            text = {
                OutlinedTextField(
                    value = currentGoalInput,
                    onValueChange = { currentGoalInput = it },
                    placeholder = { Text("Describe your GPA or study milestone...", color = AppleTextTertiary) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApplePrimary,
                        unfocusedBorderColor = AppleBorderLight,
                        focusedTextColor = AppleTextPrimary,
                        unfocusedTextColor = AppleTextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        savedGoal = currentGoalInput
                        showGoalDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) {
                    Text("Cancel", color = AppleTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ProfileDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(ApplePrimary.copy(alpha = 0.08f), shape = RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ApplePrimary,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = AppleSecondary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = value,
                fontSize = 13.sp,
                color = AppleTextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ProfileSocialLinkRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    url: String
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                try {
                    val uri = if (url.startsWith("http://") || url.startsWith("https://")) {
                        android.net.Uri.parse(url)
                    } else {
                        android.net.Uri.parse("https://$url")
                    }
                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
                    context.startActivity(intent)
                } catch (e: Exception) {
                    Toast.makeText(context, "Invalid link: $url", Toast.LENGTH_SHORT).show()
                }
            }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(16.dp))
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = AppleTextPrimary)
        }
        Text(url, fontSize = 12.sp, color = ApplePrimary, maxLines = 1, fontWeight = FontWeight.Medium)
    }
}
