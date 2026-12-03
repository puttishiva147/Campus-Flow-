package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import com.example.data.*
import com.example.ui.CampusFlowSpacing
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.*
import java.io.File
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures

@Composable
fun DashboardScreen(
    viewModel: CampusFlowViewModel,
    onNavigateToChat: () -> Unit,
    onNavigateToTimetable: () -> Unit,
    onNavigateToExams: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToMail: () -> Unit,
    onNavigateToStore: () -> Unit = {},
    onNavigateToAcademicPrivacy: () -> Unit = {},
    onNavigateToStudyGroups: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val user by viewModel.currentUser.collectAsState()
    val isGuest by viewModel.isGuest.collectAsState()
    val storeFiles by viewModel.userStoreFiles.collectAsState()
    val timetableList by viewModel.timetable.collectAsState()
    val examsList by viewModel.exams.collectAsState()
    val assignmentsList by viewModel.assignments.collectAsState()
    val attendanceList by viewModel.attendance.collectAsState()
    val notesList by viewModel.notes.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val communicationStyle by viewModel.communicationStyle.collectAsState()
    val context = LocalContext.current

    val profileName by viewModel.profileName.collectAsState()
    val profileDepartment by viewModel.profileDepartment.collectAsState()
    val profileCourse by viewModel.profileCourse.collectAsState()
    val profilePictureUri by viewModel.profilePictureUri.collectAsState()

    val activeBroadcasts by viewModel.activeBroadcasts.collectAsState()
    val adminAnnouncements by viewModel.adminAnnouncements.collectAsState()

    var popupBroadcast by remember { mutableStateOf<BroadcastItem?>(null) }
    LaunchedEffect(activeBroadcasts, user) {
        val signedIn = user?.lowercase().orEmpty()
        if (signedIn.isNotBlank()) {
            val prefs = context.getSharedPreferences("campusflow_broadcast_seen", android.content.Context.MODE_PRIVATE)
            popupBroadcast = activeBroadcasts.firstOrNull { item ->
                val audienceMatches = item.targetAudience.equals("All Users", true) ||
                    item.targetAudience.equals("Students", true)
                audienceMatches && !prefs.getBoolean("${signedIn}_${item.id}", false)
            }
        }
    }
    popupBroadcast?.let { item ->
        AlertDialog(
            onDismissRequest = {
                context.getSharedPreferences("campusflow_broadcast_seen", android.content.Context.MODE_PRIVATE)
                    .edit().putBoolean("${user?.lowercase()}_${item.id}", true).apply()
                popupBroadcast = null
            },
            title = { Text(item.title, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (item.videoUrl.isNotBlank()) {
                        androidx.compose.ui.viewinterop.AndroidView(
                            factory = { viewContext ->
                                android.widget.VideoView(viewContext).apply {
                                    setVideoURI(android.net.Uri.parse(item.videoUrl))
                                    setOnPreparedListener { player -> player.isLooping = true; start() }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp))
                        )
                    } else if (item.imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = item.imageUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Text(item.description)
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.actionLinkUrl.startsWith("https://") || item.actionLinkUrl.startsWith("http://")) {
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(item.actionLinkUrl)))
                            }
                        }) { Text(item.actionButtonText.ifBlank { "Open link" }) }
                    }
                    TextButton(onClick = {
                        context.getSharedPreferences("campusflow_broadcast_seen", android.content.Context.MODE_PRIVATE)
                            .edit().putBoolean("${user?.lowercase()}_${item.id}", true).apply()
                        popupBroadcast = null
                    }) { Text("Dismiss") }
                }
            }
        )
    }

    val availableSubjects = remember(timetableList) {
        timetableList.map { it.subject }.distinct().ifEmpty { listOf("General") }
    }

    var dashboardSearchQuery by remember { mutableStateOf("") }
    var selectedSubjectFilter by remember { mutableStateOf<String?>(null) }

    if (timetableList.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(AppleBackground)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Friendly Illustration / Icon Panel
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(AppleSystemGray),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "AI Setup",
                        tint = ApplePrimary,
                        modifier = Modifier.size(48.dp)
                    )
                }

                // Apple Display Typography Headers
                Text(
                    text = "Let's get your college organized.",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ApplePrimary,
                    textAlign = TextAlign.Center,
                    letterSpacing = (-0.5).sp
                )

                Text(
                    text = "Your digital space is currently blank. Upload your materials once, and let AI structure your complete academic routine.",
                    fontSize = 14.sp,
                    color = AppleSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Beautiful interactive action cards
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Card 1: Upload Timetable
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToTimetable() },
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(AppleSystemGray),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null, tint = ApplePrimary)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Upload Timetable", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                                Text("Scan image, document, or paste text schedule", fontSize = 12.sp, color = AppleSecondary)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AppleTertiary)
                        }
                    }

                    // Card 2: Upload Exam Schedule
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToExams() },
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(AppleSystemGray),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.DateRange, contentDescription = null, tint = ApplePrimary)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Upload Exam Schedule", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                                Text("Keep track of midterms, tests and due dates", fontSize = 12.sp, color = AppleSecondary)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AppleTertiary)
                        }
                    }

                    // Card 3: Add Subjects
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToExams() }, // Managed under Calendar tab
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(AppleSystemGray),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Book, contentDescription = null, tint = ApplePrimary)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Add Subjects", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                                Text("Track specific courses and grade markers", fontSize = 12.sp, color = AppleSecondary)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AppleTertiary)
                        }
                    }

                    // Card 4: Enable Notifications
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToAttendance() }, // Mapped to Profile screen settings
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(AppleSystemGray),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = ApplePrimary)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enable Notifications", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                                Text("Get class reminders and critical alert bells", fontSize = 12.sp, color = AppleSecondary)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AppleTertiary)
                        }
                    }
                }
            }

        }
        return
    }

    // 2. POPULATED STATE (If timetable exists)
    val dayNames = remember { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") }

    val filteredDashboardClasses = remember(timetableList, dashboardSearchQuery, selectedSubjectFilter) {
        timetableList.filter { entry ->
            val dayStr = if (entry.dayOfWeek in 1..7) dayNames[entry.dayOfWeek - 1] else "Day ${entry.dayOfWeek}"
            val matchesQuery = dashboardSearchQuery.isBlank() ||
                    entry.subject.contains(dashboardSearchQuery, ignoreCase = true) ||
                    entry.teacher.contains(dashboardSearchQuery, ignoreCase = true) ||
                    entry.classroom.contains(dashboardSearchQuery, ignoreCase = true) ||
                    entry.type.contains(dashboardSearchQuery, ignoreCase = true) ||
                    dayStr.contains(dashboardSearchQuery, ignoreCase = true)

            val matchesSubject = selectedSubjectFilter == null || entry.subject.equals(selectedSubjectFilter, ignoreCase = true)
            matchesQuery && matchesSubject
        }
    }

    val filteredDashboardAssignments = remember(assignmentsList, dashboardSearchQuery, selectedSubjectFilter) {
        assignmentsList.filter { asgn ->
            val matchesQuery = dashboardSearchQuery.isBlank() ||
                    asgn.subject.contains(dashboardSearchQuery, ignoreCase = true) ||
                    asgn.title.contains(dashboardSearchQuery, ignoreCase = true) ||
                    asgn.description.contains(dashboardSearchQuery, ignoreCase = true) ||
                    asgn.priority.contains(dashboardSearchQuery, ignoreCase = true)

            val matchesSubject = selectedSubjectFilter == null || asgn.subject.equals(selectedSubjectFilter, ignoreCase = true)
            matchesQuery && matchesSubject
        }
    }

    val motivationalQuote = remember {
        val quotes = listOf(
            "“The secret of getting ahead is getting started.” – Mark Twain",
            "“Success is the sum of small efforts, repeated day-in and day-out.”",
            "“Believe you can and you're halfway there.” – Theodore Roosevelt",
            "“Your education is a dress rehearsal for a life that is yours to lead.”",
            "“Focus on progress, not perfection. Every lecture counts!”"
        )
        quotes[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % quotes.size]
    }

    // Real-time automatic tick updater
    var currentTimeTicks by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(5000)
            currentTimeTicks = System.currentTimeMillis()
        }
    }

    val calendar = remember(currentTimeTicks) { Calendar.getInstance().apply { timeInMillis = currentTimeTicks } }
    val rawDay = calendar.get(Calendar.DAY_OF_WEEK)
    val currentDayOfWeek = if (rawDay == Calendar.SUNDAY) 7 else rawDay - 1
    val currentHour = calendar.get(Calendar.HOUR_OF_DAY)
    val currentMinute = calendar.get(Calendar.MINUTE)
    val currentTimeMinutes = currentHour * 60 + currentMinute

    val todaysClasses = remember(timetableList, currentDayOfWeek) {
        timetableList.filter { it.dayOfWeek == currentDayOfWeek }
    }

    val activeClass = remember(todaysClasses, currentTimeMinutes) {
        todaysClasses.find {
            val startParts = it.startTime.split(":")
            val endParts = it.endTime.split(":")
            if (startParts.size == 2 && endParts.size == 2) {
                val startMin = startParts[0].toInt() * 60 + startParts[1].toInt()
                val endMin = endParts[0].toInt() * 60 + endParts[1].toInt()
                currentTimeMinutes in startMin..endMin
            } else false
        }
    }

    val nextClass = remember(todaysClasses, currentTimeMinutes) {
        todaysClasses
            .filter {
                val startParts = it.startTime.split(":")
                if (startParts.size == 2) {
                    val startMin = startParts[0].toInt() * 60 + startParts[1].toInt()
                    startMin > currentTimeMinutes
                } else false
            }
            .minByOrNull {
                val startParts = it.startTime.split(":")
                startParts[0].toInt() * 60 + startParts[1].toInt()
            }
    }

    val remainingLectures = remember(todaysClasses, currentTimeMinutes) {
        todaysClasses.filter {
            val startParts = it.startTime.split(":")
            if (startParts.size == 2) {
                val startMin = startParts[0].toInt() * 60 + startParts[1].toInt()
                startMin > currentTimeMinutes
            } else false
        }.size
    }

    val nextClassOverall = remember(timetableList, currentDayOfWeek, currentTimeMinutes) {
        if (timetableList.isEmpty()) null
        else {
            val remainingToday = timetableList.filter { it.dayOfWeek == currentDayOfWeek }
                .filter {
                    val startParts = it.startTime.split(":")
                    if (startParts.size == 2) {
                        val startMin = startParts[0].toInt() * 60 + startParts[1].toInt()
                        startMin > currentTimeMinutes
                    } else false
                }
                .minByOrNull {
                    val startParts = it.startTime.split(":")
                    startParts[0].toInt() * 60 + startParts[1].toInt()
                }

            if (remainingToday != null) {
                remainingToday to 0
            } else {
                var foundClass: TimetableEntry? = null
                var daysDiff = 0
                for (d in 1..7) {
                    val targetDay = (currentDayOfWeek + d - 1) % 7 + 1
                    val classesOnTargetDay = timetableList.filter { it.dayOfWeek == targetDay }
                    if (classesOnTargetDay.isNotEmpty()) {
                        foundClass = classesOnTargetDay.minByOrNull {
                            val startParts = it.startTime.split(":")
                            startParts[0].toInt() * 60 + startParts[1].toInt()
                        }
                        daysDiff = d
                        break
                    }
                }
                if (foundClass != null) {
                    foundClass to daysDiff
                } else null
            }
        }
    }

    var isCountdownBannerDismissed by remember { mutableStateOf(false) }

    val reminderInteractionSource = remember { MutableInteractionSource() }
    val reminderHovered by reminderInteractionSource.collectIsHoveredAsState()
    val reminderScale by animateFloatAsState(
        targetValue = if (reminderHovered) 1.025f else 1f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "reminder_scale"
    )
    val reminderTranslationY by animateFloatAsState(
        targetValue = if (reminderHovered) -4f else 0f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "reminder_trans"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    // Hover states and smooth transition animations for dashboard cards
    val nextClassInteractionSource = remember { MutableInteractionSource() }
    val nextClassHovered by nextClassInteractionSource.collectIsHoveredAsState()
    val nextClassScale by animateFloatAsState(
        targetValue = if (nextClassHovered) 1.025f else 1f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "next_class_scale"
    )
    val nextClassTranslationY by animateFloatAsState(
        targetValue = if (nextClassHovered) -4f else 0f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "next_class_trans"
    )
    val nextClassBorderColor by animateColorAsState(
        targetValue = if (nextClassHovered) ApplePrimary else AppleBorderLight,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "next_class_border"
    )

    val attendanceInteractionSource = remember { MutableInteractionSource() }
    val attendanceHovered by attendanceInteractionSource.collectIsHoveredAsState()
    val attendanceScale by animateFloatAsState(
        targetValue = if (attendanceHovered) 1.025f else 1f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "attendance_scale"
    )
    val attendanceTranslationY by animateFloatAsState(
        targetValue = if (attendanceHovered) -4f else 0f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "attendance_trans"
    )
    val attendanceBorderColor by animateColorAsState(
        targetValue = if (attendanceHovered) ApplePrimary else AppleBorderLight,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "attendance_border"
    )

    val assignmentsInteractionSource = remember { MutableInteractionSource() }
    val assignmentsHovered by assignmentsInteractionSource.collectIsHoveredAsState()
    val assignmentsScale by animateFloatAsState(
        targetValue = if (assignmentsHovered) 1.025f else 1f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "assignments_scale"
    )
    val assignmentsTranslationY by animateFloatAsState(
        targetValue = if (assignmentsHovered) -4f else 0f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "assignments_trans"
    )
    val assignmentsBorderColor by animateColorAsState(
        targetValue = if (assignmentsHovered) ApplePrimary else AppleBorderLight,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "assignments_border"
    )

    val countdownInteractionSource = remember { MutableInteractionSource() }
    val countdownHovered by countdownInteractionSource.collectIsHoveredAsState()
    val countdownScale by animateFloatAsState(
        targetValue = if (countdownHovered) 1.025f else 1f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "countdown_scale"
    )
    val countdownTranslationY by animateFloatAsState(
        targetValue = if (countdownHovered) -4f else 0f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "countdown_trans"
    )
    val countdownBorderColor by animateColorAsState(
        targetValue = if (countdownHovered) ApplePrimary else AppleBorderLight,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "countdown_border"
    )

    val aiInteractionSource = remember { MutableInteractionSource() }
    val aiHovered by aiInteractionSource.collectIsHoveredAsState()
    val aiScale by animateFloatAsState(
        targetValue = if (aiHovered) 1.025f else 1f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "ai_scale"
    )
    val aiTranslationY by animateFloatAsState(
        targetValue = if (aiHovered) -4f else 0f,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "ai_trans"
    )

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(AppleBackground)
                .padding(horizontal = CampusFlowSpacing.PageHorizontal, vertical = CampusFlowSpacing.PageVertical),
            contentPadding = PaddingValues(bottom = CampusFlowSpacing.ScrollBottomClearance),
            verticalArrangement = Arrangement.spacedBy(CampusFlowSpacing.SectionGap)
        ) {
        // Welcome Header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(28.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(AppleGradientPrimary)),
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
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Column {
                                if (communicationStyle == com.example.util.CommunicationStyle.HERO) {
                                    val name = profileName.ifBlank { user?.substringBefore("@") ?: "Shiva" }
                                    Text(
                                        text = com.example.util.HeroLanguageSystem.getWelcomeMessage(communicationStyle, name),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ApplePrimary,
                                        modifier = Modifier.testTag("dashboard_welcome_text")
                                    )
                                } else {
                                    Text(
                                        text = "Welcome back,",
                                        fontSize = 12.sp,
                                        color = AppleTextSecondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = profileName.ifBlank { user?.substringBefore("@") ?: "Student" },
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ApplePrimary,
                                        modifier = Modifier.testTag("dashboard_welcome_text")
                                    )
                                }
                                val courseDeptSubtitle = listOf(profileCourse, profileDepartment).filter { it.isNotBlank() }.joinToString(" • ")
                                if (courseDeptSubtitle.isNotBlank()) {
                                    Text(
                                        text = courseDeptSubtitle,
                                        fontSize = 11.sp,
                                        color = AppleSecondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        // Master white Campus Flow brand symbol in header
                        com.example.ui.components.CampusFlowLogo(
                            size = 48.dp,
                            hasContainer = false,
                            iconTint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = motivationalQuote,
                        fontSize = 13.sp,
                        color = AppleTextSecondary,
                        fontWeight = FontWeight.Light
                    )
                }
            }
        }

        // Smart Academic Deadline Detection & Privacy Card
        item {
            val detectionConfig by viewModel.detectionConfig.collectAsState()
            val detectedTasks by viewModel.academicTasks.collectAsState()
            val pendingAmbiguous by viewModel.ambiguousTaskPendingConfirmation.collectAsState()

            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(22.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ApplePrimary.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToAcademicPrivacy() }
                    .testTag("dashboard_academic_privacy_banner")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(ApplePrimary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = "Academic Privacy",
                                    tint = ApplePrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Smart Academic Deadlines",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = AppleTextPrimary
                                )
                                Text(
                                    text = "Privacy-First Source: ${detectionConfig.selectedSourceGroup}",
                                    fontSize = 11.sp,
                                    color = AppleTextSecondary
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (detectionConfig.isPermissionGranted) ColorSuccess.copy(alpha = 0.15f) else AppleSystemGray
                        ) {
                            Text(
                                text = if (detectionConfig.isPermissionGranted) "PROTECTED" else "OFF",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (detectionConfig.isPermissionGranted) ColorSuccess else AppleTextTertiary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = "“Campus Flow only detects academic information such as subjects, assignments, practicals, projects, exams and submission dates. Personal information is not collected or stored.”",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = AppleTextSecondary
                    )

                    pendingAmbiguous?.let { amb ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ColorWarning.copy(alpha = 0.15f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Action Required: Confirm Detected Deadline", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ColorWarning)
                                    Text("${amb.subject}: ${amb.task} (${amb.dueDate})", fontSize = 11.sp, color = AppleTextPrimary)
                                }
                                Button(
                                    onClick = { viewModel.confirmAndSaveAcademicTask(amb) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ColorWarning),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Confirm", fontSize = 10.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${detectedTasks.size} tasks organized • Reminders active",
                            fontSize = 11.sp,
                            color = AppleTextTertiary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Manage", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Daily Academic Overview Card (Fetched live from Room database)
        item {
            val pendingAssignments = remember(assignmentsList) {
                assignmentsList
                    .filter { !it.isCompleted }
                    .sortedWith(compareBy<Assignment> {
                        when (it.priority) {
                            "High" -> 0
                            "Medium" -> 1
                            else -> 2
                        }
                    }.thenBy { it.dueDateString })
            }

            val upcomingClassEntry = activeClass ?: nextClass ?: nextClassOverall?.first

            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(26.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, ApplePrimary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_overview_card")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Daily Card Header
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
                                    .clip(CircleShape)
                                    .background(ApplePrimary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Today,
                                    contentDescription = "Daily Overview",
                                    tint = ApplePrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "DAILY ACADEMIC OVERVIEW",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ApplePrimary,
                                    letterSpacing = 1.2.sp
                                )
                                Text(
                                    text = SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(currentTimeTicks)),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppleTextPrimary
                                )
                            }
                        }

                        Surface(
                            color = ApplePrimary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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
                                    text = "ROOM DB",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ApplePrimary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = AppleBorderLight.copy(alpha = 0.6f))

                    // Section 1: Upcoming or Active Class
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (activeClass != null) "CURRENT ACTIVE CLASS" else "UPCOMING CLASS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleSecondary,
                                letterSpacing = 0.8.sp
                            )
                            TextButton(
                                onClick = { onNavigateToTimetable() },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Full Schedule", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                                Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(14.dp), tint = ApplePrimary)
                            }
                        }

                        if (upcomingClassEntry != null) {
                            val isActive = activeClass != null
                            Surface(
                                color = if (isActive) ColorError.copy(alpha = 0.08f) else AppleCardBg,
                                shape = RoundedCornerShape(18.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isActive) ColorError.copy(alpha = 0.3f) else AppleBorderLight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigateToTimetable() }
                                    .testTag("daily_overview_upcoming_class")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isActive) ColorError.copy(alpha = 0.18f) else ApplePrimary.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isActive) Icons.Default.PlayCircleFilled else Icons.Default.Class,
                                            contentDescription = null,
                                            tint = if (isActive) ColorError else ApplePrimary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = upcomingClassEntry.subject,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AppleTextPrimary
                                            )
                                            if (upcomingClassEntry.type.isNotBlank()) {
                                                Surface(
                                                    color = ApplePrimary.copy(alpha = 0.12f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = upcomingClassEntry.type,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = ApplePrimary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(2.dp))

                                        val dayLabel = if (upcomingClassEntry.dayOfWeek in 1..7) dayNames[upcomingClassEntry.dayOfWeek - 1] else "Day ${upcomingClassEntry.dayOfWeek}"
                                        Text(
                                            text = "$dayLabel • ${upcomingClassEntry.startTime} - ${upcomingClassEntry.endTime} • Room ${upcomingClassEntry.classroom.ifBlank { "TBD" }}",
                                            fontSize = 12.sp,
                                            color = AppleTextSecondary
                                        )

                                        if (upcomingClassEntry.teacher.isNotBlank()) {
                                            Text(
                                                text = "Prof. ${upcomingClassEntry.teacher}",
                                                fontSize = 11.sp,
                                                color = AppleTextTertiary
                                            )
                                        }
                                    }

                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Schedule Details",
                                        tint = AppleTextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        } else {
                            Surface(
                                color = AppleCardBg,
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ColorSuccess, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = "No upcoming classes scheduled.",
                                        fontSize = 13.sp,
                                        color = AppleTextSecondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // Section 2: Immediate Assignment Deadlines
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "IMMEDIATE ASSIGNMENT DEADLINES (${pendingAssignments.size})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleSecondary,
                                letterSpacing = 0.8.sp
                            )
                            TextButton(
                                onClick = { onNavigateToExams() },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Manage All", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                                Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(14.dp), tint = ApplePrimary)
                            }
                        }

                        if (pendingAssignments.isNotEmpty()) {
                            pendingAssignments.take(3).forEach { asgn ->
                                Surface(
                                    color = AppleCardBg,
                                    shape = RoundedCornerShape(16.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("daily_overview_assignment_${asgn.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        IconButton(
                                            onClick = { viewModel.toggleAssignmentCompleted(asgn) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.RadioButtonUnchecked,
                                                contentDescription = "Mark completed",
                                                tint = ApplePrimary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = asgn.title,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AppleTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )

                                                Surface(
                                                    color = if (asgn.priority == "High") ColorError.copy(alpha = 0.15f) else AppleSecondary.copy(alpha = 0.15f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = asgn.priority,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (asgn.priority == "High") ColorError else AppleTextSecondary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(2.dp))

                                            Text(
                                                text = "${asgn.subject} • Due: ${asgn.dueDateString}",
                                                fontSize = 12.sp,
                                                color = AppleTextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
                                color = AppleCardBg,
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ColorSuccess, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = "All assignment deadlines completed!",
                                        fontSize = 13.sp,
                                        color = AppleTextSecondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Real-Time Campus Broadcasts & Announcements Feed
        if (activeBroadcasts.isNotEmpty() || adminAnnouncements.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AppleSurface),
                    shape = RoundedCornerShape(24.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_active_broadcasts_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ApplePrimary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Campaign,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Campus Broadcasts & Announcements",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = ApplePrimary
                                    )
                                    Text(
                                        text = "Official updates from administration",
                                        fontSize = 11.sp,
                                        color = AppleSecondary
                                    )
                                }
                            }

                            Surface(
                                color = ApplePrimary.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "${activeBroadcasts.size + adminAnnouncements.size} ACTIVE",
                                    color = ApplePrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = AppleBorderLight.copy(alpha = 0.6f))

                        adminAnnouncements.take(3).forEach { ann ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ApplePrimary.copy(alpha = 0.2f)),
                                modifier = Modifier.fillMaxWidth().testTag("user_announcement_card_${ann.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = ApplePrimary,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "ANNOUNCEMENT",
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }

                                        Text(
                                            text = ann.dateString.ifBlank { "Today" },
                                            fontSize = 11.sp,
                                            color = AppleSecondary
                                        )
                                    }

                                    Text(
                                        text = ann.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = ApplePrimary
                                    )

                                    Text(
                                        text = ann.content,
                                        fontSize = 13.sp,
                                        color = AppleSecondary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        activeBroadcasts.take(5).forEach { broadcast ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight.copy(alpha = 0.8f)),
                                modifier = Modifier.fillMaxWidth().testTag("user_broadcast_card_${broadcast.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (broadcast.videoUrl.isNotBlank()) {
                                        androidx.compose.ui.viewinterop.AndroidView(
                                            factory = { viewContext ->
                                                android.widget.VideoView(viewContext).apply {
                                                    setVideoURI(android.net.Uri.parse(broadcast.videoUrl))
                                                    setOnPreparedListener { player ->
                                                        player.isLooping = true
                                                        start()
                                                    }
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp))
                                        )
                                    }

                                    if (broadcast.imageUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = broadcast.imageUrl,
                                            contentDescription = "Broadcast Banner",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(130.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = when (broadcast.category) {
                                                "Promotion" -> Color(0xFF10B981)
                                                "Advertisement" -> Color(0xFF8B5CF6)
                                                "Important Update" -> Color(0xFFEF4444)
                                                else -> ApplePrimary
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = broadcast.category.uppercase(),
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }

                                        Text(
                                            text = SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()).format(Date(broadcast.timestamp)),
                                            fontSize = 11.sp,
                                            color = AppleSecondary
                                        )
                                    }

                                    Text(
                                        text = broadcast.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = ApplePrimary
                                    )

                                    Text(
                                        text = broadcast.description,
                                        fontSize = 13.sp,
                                        color = AppleTextPrimary,
                                        lineHeight = 18.sp
                                    )

                                    if (broadcast.actionButtonText.isNotBlank()) {
                                        val context = LocalContext.current
                                        Button(
                                            onClick = {
                                                val url = broadcast.actionLinkUrl.trim()
                                                if (url.startsWith("http://") || url.startsWith("https://")) {
                                                    try {
                                                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                                        context.startActivity(intent)
                                                    } catch (e: Exception) {
                                                        Toast.makeText(context, "Could not open link: $url", Toast.LENGTH_SHORT).show()
                                                    }
                                                } else if (url.isNotBlank()) {
                                                    when (url.lowercase()) {
                                                        "exams" -> onNavigateToExams()
                                                        "timetable" -> onNavigateToTimetable()
                                                        "chat" -> onNavigateToChat()
                                                        "attendance" -> onNavigateToAttendance()
                                                        else -> {
                                                            Toast.makeText(context, "Navigating: ${broadcast.actionButtonText}", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 44.dp)
                                                .testTag("user_broadcast_action_btn_${broadcast.id}")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = broadcast.actionButtonText,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF0C0C0E),
                                                    maxLines = 2,
                                                    softWrap = true,
                                                    textAlign = TextAlign.Center
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Icon(
                                                    imageVector = Icons.Default.OpenInNew,
                                                    contentDescription = null,
                                                    tint = Color(0xFF0C0C0E),
                                                    modifier = Modifier.size(16.dp)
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

        // Quick Search & Filter Bar for Class Schedule & Assignments
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_search_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = dashboardSearchQuery,
                        onValueChange = { dashboardSearchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_search_input"),
                        placeholder = {
                            Text(
                                text = "Search schedule, subjects, assignments, rooms...",
                                fontSize = 13.sp,
                                color = AppleTextTertiary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = ApplePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (dashboardSearchQuery.isNotEmpty() || selectedSubjectFilter != null) {
                                IconButton(onClick = {
                                    dashboardSearchQuery = ""
                                    selectedSubjectFilter = null
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear search",
                                        tint = AppleTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedContainerColor = AppleBackground,
                            unfocusedContainerColor = AppleBackground
                        ),
                        singleLine = true
                    )

                    // Quick Filter Chips by Subject/Course
                    val allSubjects = remember(timetableList, assignmentsList) {
                        (timetableList.map { it.subject } + assignmentsList.map { it.subject })
                            .filter { it.isNotBlank() }
                            .distinct()
                    }

                    if (allSubjects.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedSubjectFilter == null && dashboardSearchQuery.isBlank(),
                                onClick = {
                                    selectedSubjectFilter = null
                                    dashboardSearchQuery = ""
                                },
                                label = {
                                    Text(
                                        text = "All Courses",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                shape = RoundedCornerShape(20.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ApplePrimary,
                                    selectedLabelColor = Color(0xFF0C0C0E),
                                    containerColor = AppleCardBg,
                                    labelColor = AppleTextSecondary
                                )
                            )

                            allSubjects.forEach { subj ->
                                val isSelected = selectedSubjectFilter.equals(subj, ignoreCase = true)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedSubjectFilter = if (isSelected) null else subj
                                    },
                                    label = {
                                        Text(
                                            text = subj,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ApplePrimary,
                                        selectedLabelColor = Color(0xFF0C0C0E),
                                        containerColor = AppleCardBg,
                                        labelColor = AppleTextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Search Results View (Active when search query or filter chip is selected)
        if (dashboardSearchQuery.isNotBlank() || selectedSubjectFilter != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AppleSurface),
                    shape = RoundedCornerShape(24.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, ApplePrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_search_results_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                Icon(
                                    imageVector = Icons.Default.FilterList,
                                    contentDescription = null,
                                    tint = ApplePrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Filtered Course Results",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppleTextPrimary
                                )
                            }
                            Text(
                                text = "${filteredDashboardClasses.size} Classes • ${filteredDashboardAssignments.size} Assignments",
                                fontSize = 12.sp,
                                color = ApplePrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (filteredDashboardClasses.isEmpty() && filteredDashboardAssignments.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyStateCard(
                                    icon = Icons.Default.SearchOff,
                                    title = "No Matches Found",
                                    description = "No classes or assignments match '$dashboardSearchQuery'. Try clearing your filter or searching for another subject.",
                                    primaryCtaText = "Clear Search & Filters",
                                    primaryCtaIcon = Icons.Default.FilterAltOff,
                                    onPrimaryCtaClick = {
                                        dashboardSearchQuery = ""
                                        selectedSubjectFilter = null
                                    },
                                    accentColor = ApplePrimary
                                )
                            }
                        } else {
                            // 1. Filtered Classes Section
                            if (filteredDashboardClasses.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "MATCHING CLASS SCHEDULE (${filteredDashboardClasses.size})",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppleTextTertiary,
                                        letterSpacing = 0.8.sp
                                    )

                                    filteredDashboardClasses.take(6).forEach { entry ->
                                        Surface(
                                            color = AppleCardBg,
                                            shape = RoundedCornerShape(14.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onNavigateToTimetable() }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = entry.subject,
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = AppleTextPrimary
                                                        )
                                                        if (entry.type.isNotBlank()) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(6.dp))
                                                                    .background(ApplePrimary.copy(alpha = 0.15f))
                                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                            ) {
                                                                Text(
                                                                    text = entry.type,
                                                                    fontSize = 9.sp,
                                                                    color = ApplePrimary,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    val dayLabel = if (entry.dayOfWeek in 1..7) dayNames[entry.dayOfWeek - 1] else "Day ${entry.dayOfWeek}"
                                                    Text(
                                                        text = "$dayLabel • ${entry.startTime} - ${entry.endTime} • Room: ${entry.classroom.ifBlank { "N/A" }}",
                                                        fontSize = 11.sp,
                                                        color = AppleTextSecondary
                                                    )
                                                    if (entry.teacher.isNotBlank()) {
                                                        Text(
                                                            text = "Instructor: ${entry.teacher}",
                                                            fontSize = 10.sp,
                                                            color = AppleTextTertiary
                                                        )
                                                    }
                                                }

                                                Icon(
                                                    imageVector = Icons.Default.ChevronRight,
                                                    contentDescription = "View",
                                                    tint = AppleTextSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (filteredDashboardClasses.isNotEmpty() && filteredDashboardAssignments.isNotEmpty()) {
                                Divider(color = AppleBorderLight.copy(alpha = 0.5f))
                            }

                            // 2. Filtered Assignments Section
                            if (filteredDashboardAssignments.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "MATCHING ASSIGNMENTS (${filteredDashboardAssignments.size})",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppleTextTertiary,
                                        letterSpacing = 0.8.sp
                                    )

                                    filteredDashboardAssignments.take(6).forEach { asgn ->
                                        Surface(
                                            color = AppleCardBg,
                                            shape = RoundedCornerShape(14.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = asgn.title,
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = AppleTextPrimary
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(
                                                                    if (asgn.priority == "High") ColorError.copy(alpha = 0.2f)
                                                                    else AppleSecondary.copy(alpha = 0.2f)
                                                                )
                                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                                        ) {
                                                            Text(
                                                                text = asgn.priority,
                                                                fontSize = 9.sp,
                                                                color = if (asgn.priority == "High") ColorError else AppleTextSecondary,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = "Course: ${asgn.subject} • Due: ${asgn.dueDateString}",
                                                        fontSize = 11.sp,
                                                        color = AppleTextSecondary
                                                    )
                                                    if (asgn.description.isNotBlank()) {
                                                        Text(
                                                            text = asgn.description,
                                                            fontSize = 10.sp,
                                                            color = AppleTextTertiary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }

                                                IconButton(
                                                    onClick = { viewModel.toggleAssignmentCompleted(asgn) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (asgn.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                        contentDescription = "Toggle Complete",
                                                        tint = if (asgn.isCompleted) ColorSuccess else AppleTextTertiary,
                                                        modifier = Modifier.size(22.dp)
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

        if (!isOnline) {
            item {
                Surface(
                    color = Color(0xFF231C10),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE5A93C).copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF3D2F17)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.WifiOff,
                                contentDescription = "Offline Cache",
                                tint = Color(0xFFFFD580),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Offline Cache Active • Schedule Available",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFD580)
                            )
                            Text(
                                text = "All schedules and notes are cached locally in SQLite.",
                                fontSize = 11.sp,
                                color = AppleSecondary
                            )
                        }
                    }
                }
            }
        }

        // Live/Upcoming Class Countdown Notification Banner
        if (!isCountdownBannerDismissed && (activeClass != null || nextClassOverall != null)) {
            item {
                val active = activeClass
                val upcoming = nextClassOverall
                
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (active != null) ColorError.copy(alpha = 0.1f) else AppleSurface
                    ),
                    shape = RoundedCornerShape(24.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        width = 1.dp,
                        color = if (active != null) ColorError.copy(alpha = 0.4f) else ApplePrimary.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .hoverable(reminderInteractionSource)
                        .graphicsLayer {
                            scaleX = reminderScale
                            scaleY = reminderScale
                            translationY = reminderTranslationY * density
                        }
                        .clickable { onNavigateToTimetable() }
                        .testTag("class_countdown_notification_banner")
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
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(if (active != null) ColorError.copy(alpha = pulseAlpha) else ApplePrimary.copy(alpha = pulseAlpha * 0.2f + 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (active != null) Icons.Default.Campaign else Icons.Default.NotificationsActive,
                                        contentDescription = "Notification Bell",
                                        tint = if (active != null) ColorError else ApplePrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = if (active != null) "LIVE CLASS REMINDER" else "UPCOMING CLASS COUNTDOWN",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (active != null) ColorError else ApplePrimary,
                                    letterSpacing = 1.sp
                                )
                            }
                            
                            IconButton(
                                onClick = { isCountdownBannerDismissed = true },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss Reminder",
                                    tint = AppleTextTertiary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(10.dp))
                        
                        if (active != null) {
                            val endParts = active.endTime.split(":")
                            val endMin = if (endParts.size == 2) (endParts[0].toIntOrNull() ?: 0) * 60 + (endParts[1].toIntOrNull() ?: 0) else 0
                            val minsRemaining = endMin - currentTimeMinutes
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = active.subject,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppleTextPrimary
                                    )
                                    Text(
                                        text = "In progress • Room ${active.classroom} • Ends at ${active.endTime}",
                                        fontSize = 12.sp,
                                        color = AppleTextSecondary
                                    )
                                }
                                
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ColorError.copy(alpha = 0.15f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "${minsRemaining}m left",
                                        fontSize = 13.sp,
                                        color = ColorError,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else if (upcoming != null) {
                            val (entry, daysDiff) = upcoming
                            val startParts = entry.startTime.split(":")
                            val startMin = if (startParts.size == 2) (startParts[0].toIntOrNull() ?: 0) * 60 + (startParts[1].toIntOrNull() ?: 0) else 0
                            
                            val countdownText = if (daysDiff == 0) {
                                val minsUntil = startMin - currentTimeMinutes
                                val hrs = minsUntil / 60
                                val mins = minsUntil % 60
                                if (hrs > 0) "starts in ${hrs}h ${mins}m" else "starts in ${mins}m"
                            } else {
                                val daysOfWeekNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
                                val dayName = daysOfWeekNames.getOrElse(entry.dayOfWeek - 1) { "Upcoming" }
                                "starts on $dayName in $daysDiff day${if (daysDiff > 1) "s" else ""}"
                            }
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.subject,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppleTextPrimary
                                    )
                                    Text(
                                        text = "Room ${entry.classroom} • ${entry.startTime} • ${if (entry.teacher.isNotEmpty()) "Instructor: ${entry.teacher}" else "Lecture"}",
                                        fontSize = 12.sp,
                                        color = AppleTextSecondary
                                    )
                                }
                                
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ApplePrimary.copy(alpha = 0.15f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = countdownText,
                                        fontSize = 12.sp,
                                        color = ApplePrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // GRID CARD 1: Next Class Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, nextClassBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .hoverable(nextClassInteractionSource)
                    .graphicsLayer {
                        scaleX = nextClassScale
                        scaleY = nextClassScale
                        translationY = nextClassTranslationY * density
                    }
                    .clickable { onNavigateToTimetable() }
                    .testTag("timetable_overview_card")
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    val isCurrent = activeClass != null
                    val classToShow = activeClass ?: nextClass

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isCurrent) Icons.Default.PlayCircleFilled else Icons.Default.Schedule,
                                contentDescription = null,
                                tint = ApplePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isCurrent) "ACTIVE LECTURE" else "NEXT UPCOMING CLASS",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = ApplePrimary,
                                letterSpacing = 1.sp
                            )
                        }
                        
                        if (isCurrent && classToShow != null) {
                            val endParts = classToShow.endTime.split(":")
                            val endMin = if (endParts.size == 2) (endParts[0].toIntOrNull() ?: 0) * 60 + (endParts[1].toIntOrNull() ?: 0) else 0
                            val minsRemaining = endMin - currentTimeMinutes
                            if (minsRemaining > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ColorError.copy(alpha = 0.15f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${minsRemaining}m left",
                                        fontSize = 11.sp,
                                        color = ColorError,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else if (!isCurrent && classToShow != null) {
                            val startParts = classToShow.startTime.split(":")
                            val startMin = if (startParts.size == 2) (startParts[0].toIntOrNull() ?: 0) * 60 + (startParts[1].toIntOrNull() ?: 0) else 0
                            val minsUntil = startMin - currentTimeMinutes
                            if (minsUntil > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ApplePrimary.copy(alpha = 0.15f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "in ${minsUntil}m",
                                        fontSize = 11.sp,
                                        color = ApplePrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (classToShow != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = classToShow.subject,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AppleTextPrimary
                            )
                            
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = null,
                                    tint = AppleTextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${classToShow.classroom}  •  ${classToShow.startTime} - ${classToShow.endTime}",
                                    fontSize = 13.sp,
                                    color = AppleTextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            
                            if (classToShow.teacher.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = AppleTextTertiary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Instructor: ${classToShow.teacher}",
                                        fontSize = 12.sp,
                                        color = AppleTextSecondary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Premium Gold progress bar indicating session completion
                            val progress = if (isCurrent) {
                                val startParts = classToShow.startTime.split(":")
                                val endParts = classToShow.endTime.split(":")
                                val startMin = if (startParts.size == 2) (startParts[0].toIntOrNull() ?: 0) * 60 + (startParts[1].toIntOrNull() ?: 0) else 0
                                val endMin = if (endParts.size == 2) (endParts[0].toIntOrNull() ?: 0) * 60 + (endParts[1].toIntOrNull() ?: 0) else 0
                                if (endMin > startMin) {
                                    val elapsed = currentTimeMinutes - startMin
                                    (elapsed.toFloat() / (endMin - startMin).toFloat()).coerceIn(0f, 1f)
                                } else 0f
                            } else 0f

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LinearProgressIndicator(
                                    progress = { if (isCurrent) progress else 0f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = ApplePrimary,
                                    trackColor = AppleSystemGray
                                )
                                if (isCurrent) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Session Progress", fontSize = 10.sp, color = AppleTextTertiary)
                                        Text("${(progress * 100).toInt()}% Completed", fontSize = 10.sp, color = ApplePrimary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = ColorSuccess,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "All lectures completed today!",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleTextPrimary
                            )
                            Text(
                                text = "Enjoy your free time or review today's notes.",
                                fontSize = 12.sp,
                                color = AppleTextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // TODAY'S CLASSES & DAILY ATTENDANCE TRACKER
        item {
            com.example.ui.components.TodayClassesAttendanceWidget(
                todaysClasses = todaysClasses,
                attendanceList = attendanceList,
                onMarkAttendance = { subject, attendedInc, missedInc ->
                    val existing = attendanceList.find { it.subject.equals(subject, ignoreCase = true) }
                    if (existing != null) {
                        viewModel.updateAttendance(existing, attendedInc, missedInc)
                    } else {
                        viewModel.updateAttendance(
                            com.example.data.SubjectAttendance(subject = subject),
                            attendedInc,
                            missedInc
                        )
                    }
                },
                onNavigateToTimetable = onNavigateToTimetable,
                onNavigateToAttendance = onNavigateToAttendance
            )
        }

        // QUICK SUBJECT NOTES & REMINDERS WIDGET
        item {
            com.example.ui.components.QuickNotesWidget(
                notesList = notesList,
                availableSubjects = availableSubjects,
                onAddNote = { subject, title, content ->
                    viewModel.addNote(
                        com.example.data.SubjectNote(
                            subject = subject,
                            title = title,
                            content = content,
                            type = "Text"
                        )
                    )
                },
                onDeleteNote = { note ->
                    viewModel.deleteNote(note)
                }
            )
        }

        // GRID ROW: Attendance Overview (Canvas Chart) & Due Today (List)
        item {
            val overallAttended = attendanceList.sumOf { it.attended }
            val overallTotal = attendanceList.sumOf { it.totalLectures }
            val overallPct = if (overallTotal > 0) (overallAttended * 100) / overallTotal else 0

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Column 1: Attendance Overview Chart Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = AppleSurface),
                    shape = RoundedCornerShape(24.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, attendanceBorderColor),
                    modifier = Modifier
                        .weight(1f)
                        .hoverable(attendanceInteractionSource)
                        .graphicsLayer {
                            scaleX = attendanceScale
                            scaleY = attendanceScale
                            translationY = attendanceTranslationY * density
                        }
                        .clickable { onNavigateToAttendance() }
                        .testTag("attendance_overview_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DonutLarge,
                                contentDescription = null,
                                tint = ApplePrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Attendance",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleTextPrimary
                            )
                        }

                        // Circular Progress Donut Chart using custom Canvas
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(90.dp)
                                .padding(4.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 8.dp.toPx()
                                val radius = (size.minDimension - strokeWidth) / 2f
                                
                                // Background Arc (very soft monochromatic ring)
                                drawCircle(
                                    color = Color(0x1AFFFFFF),
                                    radius = radius,
                                    style = Stroke(width = strokeWidth)
                                )
                                
                                // Active Arc (Monochromatic Silver/White)
                                drawArc(
                                    color = if (overallPct >= 75) ApplePrimary else ColorError,
                                    startAngle = -90f,
                                    sweepAngle = (overallPct.toFloat() / 100f) * 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                            }
                            
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$overallPct%",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (overallPct >= 75) ColorSuccess else ColorError
                                )
                                Text(
                                    text = "OVERALL",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppleTextTertiary,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }

                        // Attendance Stats
                        val totalAttended = attendanceList.sumOf { it.attended }
                        val totalMissed = attendanceList.sumOf { it.missed }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                                    Text("Attended", fontSize = 10.sp, color = AppleTextSecondary)
                                }
                                Text("$totalAttended", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                            }
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(ColorError)
                                    )
                                    Text("Missed", fontSize = 10.sp, color = AppleTextSecondary)
                                }
                                Text("$totalMissed", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (overallPct >= 75) ColorSuccess.copy(alpha = 0.1f) else ColorError.copy(alpha = 0.1f))
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (overallPct >= 75) "Status: Safe" else "Below 75% limit!",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (overallPct >= 75) ColorSuccess else ColorError
                                )
                            }
                        }
                    }
                }

                // Column 2: Due Today / Upcoming Assignments List Card
                val currentFormattedDate = remember(currentTimeTicks) {
                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    sdf.format(Date(currentTimeTicks))
                }
                val assignmentsDueToday = remember(assignmentsList, currentFormattedDate) {
                    assignmentsList.filter { it.dueDateString == currentFormattedDate && !it.isCompleted }
                }
                val upcomingAssignments = remember(assignmentsList, currentFormattedDate) {
                    assignmentsList.filter { it.dueDateString > currentFormattedDate && !it.isCompleted }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = AppleSurface),
                    shape = RoundedCornerShape(24.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, assignmentsBorderColor),
                    modifier = Modifier
                        .weight(1f)
                        .hoverable(assignmentsInteractionSource)
                        .graphicsLayer {
                            scaleX = assignmentsScale
                            scaleY = assignmentsScale
                            translationY = assignmentsTranslationY * density
                        }
                        .clickable { onNavigateToExams() }
                        .testTag("assignments_overview_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AssignmentLate,
                                    contentDescription = null,
                                    tint = ApplePrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Due Today",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppleTextPrimary
                                )
                            }

                            val count = assignmentsDueToday.size
                            if (count > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(ApplePrimary)
                                        .size(18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$count",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF070709)
                                    )
                                }
                            }
                        }

                        if (assignmentsDueToday.isNotEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                assignmentsDueToday.take(2).forEach { assignment ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.toggleAssignmentCompleted(assignment) }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        // Custom luxurious rounded checkbox
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .border(
                                                    width = 1.dp,
                                                    color = ApplePrimary,
                                                    shape = CircleShape
                                                )
                                                .clip(CircleShape)
                                                .background(if (assignment.isCompleted) ApplePrimary else Color.Transparent),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (assignment.isCompleted) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Completed",
                                                    tint = Color(0xFF070709),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = assignment.title,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AppleTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = assignment.subject,
                                                fontSize = 9.sp,
                                                color = AppleTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // If nothing is due today, show premium caught up card and upcoming task preview
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DoneAll,
                                    contentDescription = "No tasks due",
                                    tint = ColorSuccess,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "All Caught Up!",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppleTextPrimary
                                )
                                Text(
                                    text = "No tasks due today",
                                    fontSize = 9.sp,
                                    color = AppleTextTertiary,
                                    textAlign = TextAlign.Center
                                )

                                if (upcomingAssignments.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    val nextTask = upcomingAssignments.first()
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(AppleSystemGray)
                                            .padding(6.dp)
                                    ) {
                                        Column {
                                            Text("NEXT UP", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                                            Text(nextTask.title, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("Due: ${nextTask.dueDateString}", fontSize = 8.sp, color = AppleTextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            DashboardCourseProgressWidget(
                attendanceList = attendanceList,
                viewModel = viewModel
            )
        }

        item {
            AttendanceTrendsWidget(
                attendanceList = attendanceList,
                isSyncing = isSyncing,
                onRefresh = { viewModel.fetchFromFirestore() }
            )
        }

        // Upcoming Exam & Assignment Countdown Component (Synced with Firestore)
        item {
            com.example.ui.components.ExamCountdownWidget(
                examsList = examsList,
                assignmentsList = assignmentsList,
                onNavigateToExams = onNavigateToExams,
                onToggleAssignmentCompleted = { viewModel.toggleAssignmentCompleted(it) }
            )
        }

        // Campus Mail Center Card
        item {
            val mailInteractionSource = remember { MutableInteractionSource() }
            val mailHovered by mailInteractionSource.collectIsHoveredAsState()
            val mailScale by animateFloatAsState(
                targetValue = if (mailHovered) 1.025f else 1f,
                animationSpec = tween(250, easing = FastOutSlowInEasing),
                label = "mail_scale"
            )
            val mailTranslationY by animateFloatAsState(
                targetValue = if (mailHovered) -4f else 0f,
                animationSpec = tween(250, easing = FastOutSlowInEasing),
                label = "mail_trans"
            )
            val mailBorderColor by animateColorAsState(
                targetValue = if (mailHovered) ApplePrimary else AppleBorderLight,
                animationSpec = tween(250, easing = FastOutSlowInEasing),
                label = "mail_border"
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, mailBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .hoverable(mailInteractionSource)
                    .graphicsLayer {
                        scaleX = mailScale
                        scaleY = mailScale
                        translationY = mailTranslationY * density
                    }
                    .clickable { onNavigateToMail() }
                    .testTag("dashboard_mail_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AppleSystemGray),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Mail, contentDescription = null, tint = ApplePrimary)
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Campus Mail Center",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = AppleTextPrimary
                        )
                        Text(
                            text = "Sync Google Inbox, read bulletins & reply",
                            fontSize = 12.sp,
                            color = AppleTextSecondary
                        )
                    }

                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AppleTextTertiary)
                }
            }
        }

        // Study Group Finder Card
        item {
            val studyGroupsList by viewModel.studyGroups.collectAsState()

            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToStudyGroups() }
                    .testTag("dashboard_study_group_finder_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF4F46E5), Color(0xFF06B6D4))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Study Group Finder",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = AppleTextPrimary
                            )
                            Surface(
                                color = Color(0xFF1E283A),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "AI Matched",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF60A5FA),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${studyGroupsList.size} active groups • Subject circles & exam cramming",
                            fontSize = 12.sp,
                            color = AppleTextSecondary
                        )
                    }

                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AppleTextTertiary)
                }
            }
        }

        // Private Vault & Store Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToStore() }
                    .testTag("dashboard_store_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(ApplePrimary, Color(0xFF0055B8))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderSpecial,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Private Store Vault",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = AppleTextPrimary
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = AppleSystemGray
                            ) {
                                Text(
                                    text = "10 GB",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ApplePrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${storeFiles.size} files • Upload & manage PDFs & images",
                            fontSize = 12.sp,
                            color = AppleTextSecondary
                        )
                    }

                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AppleTextTertiary)
                }
            }
        }

        // Ask CampusFlow AI Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
                modifier = Modifier
                    .fillMaxWidth()
                    .hoverable(aiInteractionSource)
                    .graphicsLayer {
                        scaleX = aiScale
                        scaleY = aiScale
                        translationY = aiTranslationY * density
                    }
                    .clickable { onNavigateToChat() }
                    .testTag("ask_ai_assistant_banner")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF2C2440),
                                    Color(0xFF1E1E26)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF8B5CF6), Color(0xFF6366F1))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "AI Assistant",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ask CampusFlow AI Assistant",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = AppleTextPrimary
                            )
                            Text(
                                text = "“When is my next lecture?” or “Check attendance”",
                                fontSize = 12.sp,
                                color = AppleTextSecondary
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = ApplePrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

}
}

@Composable
fun AttendanceTrendsWidget(
    attendanceList: List<SubjectAttendance>,
    isSyncing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubject by remember { mutableStateOf<String?>(null) }
    
    // Automatically select the first subject if none is selected
    LaunchedEffect(attendanceList) {
        if (selectedSubject == null && attendanceList.isNotEmpty()) {
            selectedSubject = attendanceList.first().subject
        }
    }
    
    Card(
        colors = CardDefaults.cardColors(containerColor = AppleSurface),
        shape = RoundedCornerShape(24.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
        modifier = modifier
            .fillMaxWidth()
            .testTag("attendance_trends_widget_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isSyncing) ApplePrimary else ColorSuccess)
                        )
                        Text(
                            text = "ATTENDANCE TRENDS",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ApplePrimary,
                            letterSpacing = 1.sp
                        )
                    }
                    Text(
                        text = "Real-time course fluctuation",
                        fontSize = 14.sp,
                        color = AppleTextSecondary
                    )
                }
                
                // Refresh/Fetch Button
                IconButton(
                    onClick = onRefresh,
                    enabled = !isSyncing,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(AppleSystemGray)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            color = ApplePrimary,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sync with Firestore",
                            tint = ApplePrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            
            if (attendanceList.isEmpty()) {
                // Empty state
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = null,
                            tint = AppleTextTertiary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "No course attendance data found",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = AppleTextPrimary
                        )
                        Text(
                            text = "Add courses under Attendance tab to track trends.",
                            fontSize = 12.sp,
                            color = AppleTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Course Selectors (Capsules)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    attendanceList.forEach { item ->
                        val isSelected = item.subject == selectedSubject
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) ApplePrimary else AppleSystemGray)
                                .clickable { selectedSubject = item.subject }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = item.subject,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color(0xFF070709) else AppleTextPrimary
                            )
                        }
                    }
                }
                
                val currentAttendance = attendanceList.find { it.subject == selectedSubject }
                if (currentAttendance != null) {
                    // Calculate trend points mathematically!
                    val total = currentAttendance.totalLectures
                    val attended = currentAttendance.attended
                    val missed = currentAttendance.missed
                    
                    if (total == 0) {
                        // Empty state for this course
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = AppleTextTertiary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "0 lectures recorded for ${currentAttendance.subject}",
                                    fontSize = 13.sp,
                                    color = AppleTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Use Quick Increments to record lectures.",
                                    fontSize = 11.sp,
                                    color = AppleTextSecondary
                                )
                            }
                        }
                    } else {
                        val currentPct = if (total > 0) (attended * 100) / total else 0
                        // Build stable sequence based on hash seed
                        val attendanceSequence = remember(selectedSubject, attended, missed) {
                            val seq = ArrayList<Boolean>()
                            repeat(attended) { seq.add(true) }
                            repeat(missed) { seq.add(false) }
                            val seed = (selectedSubject ?: "").hashCode().toLong()
                            val rand = java.util.Random(seed)
                            seq.shuffle(rand)
                            seq
                        }
                        
                        // Compute running percentages
                        val trendPoints = remember(attendanceSequence) {
                            val points = ArrayList<Float>()
                            var cumulativeAttended = 0
                            for (i in 0 until attendanceSequence.size) {
                                if (attendanceSequence[i]) {
                                    cumulativeAttended++
                                }
                                val percentage = (cumulativeAttended.toFloat() / (i + 1).toFloat()) * 100f
                                points.add(percentage)
                            }
                            points
                        }
                        
                        // Interactive touch tracking state for tooltip
                        var activeTouchIndex by remember { mutableStateOf<Int?>(null) }
                        
                        // We will render the Canvas Trend Chart
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                        ) {
                            // Native Line Chart with Canvas
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(vertical = 12.dp)
                                    .pointerInput(trendPoints, selectedSubject) {
                                        detectTapGestures(
                                            onPress = { offset ->
                                                if (trendPoints.isNotEmpty()) {
                                                    val paddingLeft = 32.dp.toPx()
                                                    val paddingRight = 8.dp.toPx()
                                                    val chartWidth = size.width - paddingLeft - paddingRight
                                                    val stepX = if (trendPoints.size > 1) chartWidth / (trendPoints.size - 1) else chartWidth
                                                    val relativeX = offset.x - paddingLeft
                                                    val idx = (relativeX / stepX).roundToInt().coerceIn(0, trendPoints.size - 1)
                                                    activeTouchIndex = idx
                                                }
                                            },
                                            onTap = { offset ->
                                                if (trendPoints.isNotEmpty()) {
                                                    val paddingLeft = 32.dp.toPx()
                                                    val paddingRight = 8.dp.toPx()
                                                    val chartWidth = size.width - paddingLeft - paddingRight
                                                    val stepX = if (trendPoints.size > 1) chartWidth / (trendPoints.size - 1) else chartWidth
                                                    val relativeX = offset.x - paddingLeft
                                                    val idx = (relativeX / stepX).roundToInt().coerceIn(0, trendPoints.size - 1)
                                                    activeTouchIndex = idx
                                                }
                                            }
                                        )
                                    }
                                    .pointerInput(trendPoints, selectedSubject) {
                                        detectDragGestures(
                                            onDragStart = { offset ->
                                                if (trendPoints.isNotEmpty()) {
                                                    val paddingLeft = 32.dp.toPx()
                                                    val paddingRight = 8.dp.toPx()
                                                    val chartWidth = size.width - paddingLeft - paddingRight
                                                    val stepX = if (trendPoints.size > 1) chartWidth / (trendPoints.size - 1) else chartWidth
                                                    val relativeX = offset.x - paddingLeft
                                                    val idx = (relativeX / stepX).roundToInt().coerceIn(0, trendPoints.size - 1)
                                                    activeTouchIndex = idx
                                                }
                                            },
                                            onDragEnd = {
                                                activeTouchIndex = null
                                            },
                                            onDragCancel = {
                                                activeTouchIndex = null
                                            },
                                            onDrag = { change, _ ->
                                                if (trendPoints.isNotEmpty()) {
                                                    val paddingLeft = 32.dp.toPx()
                                                    val paddingRight = 8.dp.toPx()
                                                    val chartWidth = size.width - paddingLeft - paddingRight
                                                    val stepX = if (trendPoints.size > 1) chartWidth / (trendPoints.size - 1) else chartWidth
                                                    val relativeX = change.position.x - paddingLeft
                                                    val idx = (relativeX / stepX).roundToInt().coerceIn(0, trendPoints.size - 1)
                                                    activeTouchIndex = idx
                                                }
                                            }
                                        )
                                    }
                            ) {
                                val width = size.width
                                val height = size.height
                                val paddingLeft = 32.dp.toPx()
                                val paddingRight = 8.dp.toPx()
                                val paddingTop = 8.dp.toPx()
                                val paddingBottom = 16.dp.toPx()
                                
                                val chartWidth = width - paddingLeft - paddingRight
                                val chartHeight = height - paddingTop - paddingBottom
                                
                                // 1. Draw horizontal gridlines (0, 25, 50, 75, 100)
                                val gridLines = listOf(0f, 25f, 50f, 75f, 100f)
                                gridLines.forEach { value ->
                                    val y = paddingTop + chartHeight * (1f - value / 100f)
                                    
                                    // Dotted horizontal line
                                    val pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                                    
                                    drawLine(
                                        color = if (value == 75f) ColorError.copy(alpha = 0.5f) else AppleBorderLight.copy(alpha = 0.4f),
                                        start = androidx.compose.ui.geometry.Offset(paddingLeft, y),
                                        end = androidx.compose.ui.geometry.Offset(paddingLeft + chartWidth, y),
                                        strokeWidth = if (value == 75f) 1.5.dp.toPx() else 1.dp.toPx(),
                                        pathEffect = if (value == 75f) null else pathEffect
                                    )
                                    
                                    // Draw text label on Y Axis
                                    drawContext.canvas.nativeCanvas.apply {
                                        val paint = android.graphics.Paint().apply {
                                            color = (if (value == 75f) ColorError else AppleTextTertiary).toArgb()
                                            textSize = 9.sp.toPx()
                                            textAlign = android.graphics.Paint.Align.RIGHT
                                            isAntiAlias = true
                                        }
                                        drawText(
                                            "${value.toInt()}%",
                                            paddingLeft - 6.dp.toPx(),
                                            y + 3.dp.toPx(),
                                            paint
                                        )
                                    }
                                }
                                
                                // Draw horizontal 75% labels
                                drawContext.canvas.nativeCanvas.apply {
                                    val paint = android.graphics.Paint().apply {
                                        color = ColorError.toArgb()
                                        textSize = 8.sp.toPx()
                                        textAlign = android.graphics.Paint.Align.LEFT
                                        isAntiAlias = true
                                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                                    }
                                    drawText(
                                        "75% CUTOFF",
                                        paddingLeft + 10.dp.toPx(),
                                        paddingTop + chartHeight * (1f - 75f / 100f) - 4.dp.toPx(),
                                        paint
                                    )
                                }
                                
                                // 2. Draw Trend Line & Area
                                if (trendPoints.isNotEmpty()) {
                                    val pointsCount = trendPoints.size
                                    val stepX = if (pointsCount > 1) chartWidth / (pointsCount - 1) else chartWidth
                                    
                                    val linePath = androidx.compose.ui.graphics.Path()
                                    val areaPath = androidx.compose.ui.graphics.Path()
                                    
                                    trendPoints.forEachIndexed { idx, pct ->
                                        val x = paddingLeft + idx * stepX
                                        val y = paddingTop + chartHeight * (1f - pct / 100f)
                                        
                                        if (idx == 0) {
                                            linePath.moveTo(x, y)
                                            areaPath.moveTo(x, paddingTop + chartHeight) // bottom boundary
                                            areaPath.lineTo(x, y)
                                        } else {
                                            linePath.lineTo(x, y)
                                            areaPath.lineTo(x, y)
                                        }
                                        
                                        if (idx == pointsCount - 1) {
                                            areaPath.lineTo(x, paddingTop + chartHeight)
                                            areaPath.close()
                                        }
                                    }
                                    
                                    // Draw background area gradient (Recharts styled area fill!)
                                    drawPath(
                                        path = areaPath,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                ApplePrimary.copy(alpha = 0.25f),
                                                ApplePrimary.copy(alpha = 0.0f)
                                            ),
                                            startY = paddingTop,
                                            endY = paddingTop + chartHeight
                                        )
                                    )
                                    
                                    // Draw the main spline line
                                    drawPath(
                                        path = linePath,
                                        color = ApplePrimary,
                                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                    
                                    // 3. Draw Points
                                    trendPoints.forEachIndexed { idx, pct ->
                                        val x = paddingLeft + idx * stepX
                                        val y = paddingTop + chartHeight * (1f - pct / 100f)
                                        
                                        // Outer white glow or silver ring
                                        val isHighlighted = idx == activeTouchIndex
                                        
                                        drawCircle(
                                            color = if (isHighlighted) Color.White else ApplePrimary,
                                            radius = if (isHighlighted) 6.dp.toPx() else 4.dp.toPx(),
                                            center = androidx.compose.ui.geometry.Offset(x, y)
                                        )
                                        
                                        drawCircle(
                                            color = if (pct >= 75) ColorSuccess else ColorError,
                                            radius = if (isHighlighted) 3.5.dp.toPx() else 2.dp.toPx(),
                                            center = androidx.compose.ui.geometry.Offset(x, y)
                                        )
                                        
                                        // Draw subtle X-axis index labels (L1, L2, L3...)
                                        // To avoid overcrowding, we can step label prints
                                        val labelStep = when {
                                            pointsCount <= 10 -> 1
                                            pointsCount <= 20 -> 2
                                            else -> 4
                                        }
                                        
                                        if (idx % labelStep == 0 || idx == pointsCount - 1) {
                                            drawContext.canvas.nativeCanvas.apply {
                                                val paint = android.graphics.Paint().apply {
                                                    color = AppleTextTertiary.toArgb()
                                                    textSize = 8.sp.toPx()
                                                    textAlign = android.graphics.Paint.Align.CENTER
                                                    isAntiAlias = true
                                                }
                                                drawText(
                                                    "L${idx + 1}",
                                                    x,
                                                    paddingTop + chartHeight + 12.dp.toPx(),
                                                    paint
                                                )
                                            }
                                        }
                                    }
                                    
                                    // 4. Draw Highlight Guide line if touch/drag is active
                                    activeTouchIndex?.let { touchIdx ->
                                        if (touchIdx in 0 until pointsCount) {
                                            val x = paddingLeft + touchIdx * stepX
                                            
                                            // Vertical dotted slider guide line
                                            drawLine(
                                                color = Color.White.copy(alpha = 0.3f),
                                                start = androidx.compose.ui.geometry.Offset(x, paddingTop),
                                                end = androidx.compose.ui.geometry.Offset(x, paddingTop + chartHeight),
                                                strokeWidth = 1.dp.toPx(),
                                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                                            )
                                        }
                                    }
                                }
                            }
                            
                            // 5. Floating Interactive Tooltip overlay! (Elegant Compose Box)
                            activeTouchIndex?.let { touchIdx ->
                                if (touchIdx in 0 until trendPoints.size) {
                                    val pointsCount = trendPoints.size
                                    val isLeftHalf = touchIdx < pointsCount / 2
                                    
                                    val pct = trendPoints[touchIdx]
                                    val attendedSoFar = attendanceSequence.take(touchIdx + 1).count { it }
                                    
                                    Box(
                                        modifier = Modifier
                                            .align(if (isLeftHalf) Alignment.TopEnd else Alignment.TopStart)
                                            .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                                    ) {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                                            shape = RoundedCornerShape(12.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                                            modifier = Modifier
                                                .width(130.dp)
                                                .shadow(8.dp, RoundedCornerShape(12.dp))
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "Lecture #${touchIdx + 1}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    color = ApplePrimary
                                                )
                                                
                                                Row(
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text("Attendance:", fontSize = 9.sp, color = AppleTextSecondary)
                                                    Text(
                                                        text = "${"%.1f".format(pct)}%",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (pct >= 75) ColorSuccess else ColorError
                                                    )
                                                }
                                                
                                                Row(
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text("Record:", fontSize = 9.sp, color = AppleTextSecondary)
                                                    Text("$attendedSoFar/${touchIdx + 1}", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                                                }
                                                
                                                Row(
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text("Result:", fontSize = 9.sp, color = AppleTextSecondary)
                                                    Text(
                                                        text = if (attendanceSequence[touchIdx]) "Attended" else "Missed",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (attendanceSequence[touchIdx]) ColorSuccess else ColorError
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        
                        // Summary Stats footer
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (currentPct >= 75) ColorSuccess.copy(alpha = 0.15f) else ColorError.copy(alpha = 0.15f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (currentPct >= 75) "Safe" else "Warning",
                                        color = if (currentPct >= 75) ColorSuccess else ColorError,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Current: $attended/$total Lectures ($currentPct%)",
                                    fontSize = 11.sp,
                                    color = AppleTextSecondary
                                )
                            }
                            
                            Text(
                                text = "Drag graph to inspect lectures",
                                fontSize = 10.sp,
                                color = AppleTextTertiary,
                                fontWeight = FontWeight.Light
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardCourseProgressWidget(
    attendanceList: List<SubjectAttendance>,
    viewModel: CampusFlowViewModel,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AppleSurface),
        shape = RoundedCornerShape(24.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ApplePrimary)
                        )
                        Text(
                            text = "COURSE ATTENDANCE PERCENTAGE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ApplePrimary,
                            letterSpacing = 1.sp
                        )
                    }
                    Text(
                        text = "Dynamic course status & attendance progress",
                        fontSize = 13.sp,
                        color = AppleTextSecondary
                    )
                }
            }

            if (attendanceList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No course attendance recorded.",
                        fontSize = 13.sp,
                        color = AppleTextSecondary
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    attendanceList.forEach { item ->
                        val pct = if (item.totalLectures > 0) (item.attended * 100) / item.totalLectures else 0
                        val isSafe = pct >= 75
                        val barColor = if (isSafe) ColorSuccess else ColorError

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Book,
                                        contentDescription = null,
                                        tint = AppleTextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = item.subject,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = Color.White
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "$pct%",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = barColor
                                    )
                                    Text(
                                        text = "(${item.attended}/${item.totalLectures})",
                                        fontSize = 11.sp,
                                        color = AppleTextSecondary
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x1AFFFFFF))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(pct.toFloat() / 100f)
                                        .clip(CircleShape)
                                        .background(barColor)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { viewModel.updateAttendance(item, 1, 0) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Attended",
                                        tint = ColorSuccess,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Attended", fontSize = 11.sp, color = ColorSuccess)
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                TextButton(
                                    onClick = { viewModel.updateAttendance(item, 0, 1) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Missed",
                                        tint = ColorError,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Missed", fontSize = 11.sp, color = ColorError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

