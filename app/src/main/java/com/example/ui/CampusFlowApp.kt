package com.example.ui

// Rebuild trigger for the floating bottom navigation update.

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import com.example.ui.viewmodel.AppLaunchState
import com.example.util.LocalCommunicationStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampusFlowApp(
    viewModel: CampusFlowViewModel,
    modifier: Modifier = Modifier
) {
    val communicationStyle by viewModel.communicationStyle.collectAsState()

    CompositionLocalProvider(LocalCommunicationStyle provides communicationStyle) {
        val launchState by viewModel.launchState.collectAsState()
        val user by viewModel.currentUser.collectAsState()

        // 1. App Loading Animation
        if (launchState == AppLaunchState.Loading || launchState == AppLaunchState.Splash) {
            AppLoadingScreen(
                onLoadingFinished = { viewModel.finishLoading() }
            )
            return@CompositionLocalProvider
        }

        // 2. “From EZflexz” Screen
        if (launchState == AppLaunchState.FromEzflexz) {
            FromEzflexzScreen(
                onFromEzflexzFinished = { viewModel.finishFromEzflexz() }
            )
            return@CompositionLocalProvider
        }

        // 3. Existing Welcome Message
        if ((launchState == AppLaunchState.Welcome || launchState == AppLaunchState.Onboarding) && user == null) {
            OnboardingScreen(
                onOnboardingFinished = { viewModel.finishOnboarding() }
            )
            return@CompositionLocalProvider
        }

        // Unauthenticated State
        if (user == null) {
            AuthScreen(viewModel = viewModel)
            return@CompositionLocalProvider
        }

        val userRole by viewModel.currentUserRole.collectAsState()
        val isUserSuspended by viewModel.isUserSuspended.collectAsState()
        val appSettings by viewModel.appSettingsState.collectAsState()
        val context = androidx.compose.ui.platform.LocalContext.current

        // Admin navigation is granted only after the ViewModel verifies the Firebase admin UID.
        val isAdmin = viewModel.isAdmin

        // Administrative Suspension Guard overlay
        if (isUserSuspended) {
            SuspensionScreen(onLogout = { viewModel.logout() })
            return@CompositionLocalProvider
        }

        // System Maintenance Guard overlay
        if (appSettings.maintenanceMode && !isAdmin) {
            MaintenanceScreen(onLogout = { viewModel.logout() })
            return@CompositionLocalProvider
        }

    // Authenticated Main App State
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            Log.d("CampusFlowApp", "Notification permission granted for class & exam reminders")
        }
    }

    LaunchedEffect(user) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "dashboard"

    val targetNavigationRoute by viewModel.targetNavigationRoute.collectAsState()

    LaunchedEffect(targetNavigationRoute) {
        val target = targetNavigationRoute
        if (!target.isNullOrBlank()) {
            try {
                navController.navigate(target) {
                    popUpTo("dashboard") { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            } catch (e: Exception) {
                // Fallback if route string differs slightly
                navController.navigate("dashboard")
            } finally {
                viewModel.clearTargetNavigationRoute()
            }
        }
    }

    val showBottomBar = currentRoute in listOf("dashboard", "timetable", "exams", "chat", "profile")

    Scaffold(
        containerColor = AppleBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    val pageTitle = when {
                        currentRoute.startsWith("study_group_chat") -> "Group Chat"
                        else -> when (currentRoute) {
                            "timetable" -> "Schedule"
                            "exams" -> "Calendar"
                            "chat" -> "AI Assistant"
                            "profile" -> "Profile"
                            "mail" -> "Messages"
                            "admin" -> "Admin"
                            "store" -> "Store Vault"
                            "attendance" -> "Attendance"
                            "planner" -> "Notes & Tasks"
                            "academic_privacy" -> "Privacy Shield"
                            "study_groups" -> "Study Groups"
                            else -> ""
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp)
                    ) {
                        if (currentRoute == "dashboard") {
                            com.example.ui.components.CampusFlowPrimaryBrandLogo(
                                iconSize = 32.dp,
                                fontSize = 19.sp,
                                textColor = Color.White,
                                hasContainerForIcon = false,
                                spacing = 8.dp
                            )
                        } else {
                            com.example.ui.components.CampusFlowIcon(
                                size = 30.dp,
                                hasContainer = false,
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pageTitle,
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = AppleTextSecondary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isAdmin) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = ApplePrimary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "ADMIN",
                                    color = ApplePrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    if (currentRoute in listOf("mail", "store", "attendance", "planner", "academic_privacy", "study_groups") || currentRoute.startsWith("study_group_chat")) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                tint = ApplePrimary
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (currentRoute == "study_groups") {
                                navController.popBackStack()
                            } else {
                                navController.navigate("study_groups")
                            }
                        },
                        modifier = Modifier.testTag("top_app_bar_study_groups_button")
                    ) {
                        Icon(
                            imageVector = if (currentRoute == "study_groups") Icons.Default.Groups else Icons.Outlined.Groups,
                            contentDescription = "Study Groups",
                            tint = ApplePrimary
                        )
                    }

                    IconButton(
                        onClick = {
                            if (currentRoute == "store") {
                                navController.popBackStack()
                            } else {
                                navController.navigate("store")
                            }
                        },
                        modifier = Modifier.testTag("top_app_bar_store_button")
                    ) {
                        Icon(
                            imageVector = if (currentRoute == "store") Icons.Default.FolderOpen else Icons.Outlined.FolderSpecial,
                            contentDescription = "Private Store Vault",
                            tint = ApplePrimary
                        )
                    }

                    if (isAdmin) {
                        IconButton(
                            onClick = {
                                if (currentRoute == "admin") {
                                    navController.navigate("dashboard") {
                                        popUpTo("dashboard") { inclusive = false }
                                    }
                                } else {
                                    navController.navigate("admin")
                                }
                            },
                            modifier = Modifier.testTag("admin_portal_button")
                        ) {
                            Icon(
                                imageVector = if (currentRoute == "admin") Icons.Default.Dashboard else Icons.Default.AdminPanelSettings,
                                contentDescription = "Admin Portal",
                                tint = ApplePrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppleBackground,
                    titleContentColor = AppleTextPrimary
                ),
                modifier = Modifier
                    .testTag("top_app_bar")
                    .background(AppleBackground)
            )
        },
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                modifier = Modifier.fillMaxWidth(),
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(animationSpec = tween(300)),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(animationSpec = tween(300))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color(0xFF1C1C26),
                        shadowElevation = 20.dp,
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, Color(0xFF2F2F3A)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .height(56.dp)
                            .testTag("floating_bottom_nav_container")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("bottom_nav_bar")
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val navItems = listOf(
                                Triple("dashboard", "Home", Pair(Icons.Filled.Home, Icons.Outlined.Home)),
                                Triple("timetable", "Timetable", Pair(Icons.Filled.Schedule, Icons.Outlined.Schedule)),
                                Triple("exams", "Calendar", Pair(Icons.Filled.DateRange, Icons.Outlined.DateRange)),
                                Triple("chat", "AI", Pair(Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)),
                                Triple("profile", "Profile", Pair(Icons.Filled.Person, Icons.Outlined.Person))
                            )

                            navItems.forEach { (route, label, icons) ->
                                val selected = currentRoute == route
                                val itemInteraction = remember { MutableInteractionSource() }

                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .clickable(
                                            interactionSource = itemInteraction,
                                            indication = null
                                        ) {
                                            com.example.ui.components.PremiumFeedback.triggerHaptic(context, 10)
                                            if (currentRoute != route) {
                                                navController.navigate(route) { launchSingleTop = true }
                                            }
                                        }
                                        .testTag("nav_$route"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(if (selected) Color(0xFF2C2C38) else Color.Transparent)
                                            .animateContentSize(
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMedium
                                                )
                                            )
                                            .padding(horizontal = if (selected) 12.dp else 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        if (route == "chat") {
                                            // Keep the existing logo asset and its native amber/orange artwork.
                                            com.example.ui.components.CampusFlowIcon(
                                                size = 22.dp,
                                                hasContainer = false,
                                                tint = Color.Unspecified
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (selected) icons.first else icons.second,
                                                contentDescription = label,
                                                tint = if (selected) Color(0xFFF3F1EA) else Color(0xFF8B8B99),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = selected,
                                            enter = expandHorizontally(
                                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                                expandFrom = Alignment.Start
                                            ) + fadeIn(animationSpec = tween(160)),
                                            exit = shrinkHorizontally(
                                                animationSpec = tween(180, easing = FastOutSlowInEasing),
                                                shrinkTowards = Alignment.Start
                                            ) + fadeOut(animationSpec = tween(100))
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = label,
                                                    color = Color(0xFFF3F1EA),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false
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
        },
        modifier = modifier
            .fillMaxSize()
            .background(AppleBackground)
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            enterTransition = { fadeIn(animationSpec = com.example.ui.theme.AppleMotion.TweenPage) + slideInHorizontally(initialOffsetX = { 40 }, animationSpec = com.example.ui.theme.AppleMotion.SpringPageOffset) },
            exitTransition = { fadeOut(animationSpec = com.example.ui.theme.AppleMotion.TweenFast) + slideOutHorizontally(targetOffsetX = { -40 }, animationSpec = com.example.ui.theme.AppleMotion.SpringPageOffset) },
            popEnterTransition = { fadeIn(animationSpec = com.example.ui.theme.AppleMotion.TweenPage) + slideInHorizontally(initialOffsetX = { -40 }, animationSpec = com.example.ui.theme.AppleMotion.SpringPageOffset) },
            popExitTransition = { fadeOut(animationSpec = com.example.ui.theme.AppleMotion.TweenFast) + slideOutHorizontally(targetOffsetX = { 40 }, animationSpec = com.example.ui.theme.AppleMotion.SpringPageOffset) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable("dashboard") {
                DashboardScreen(
                    viewModel = viewModel,
                    onNavigateToChat = { navController.navigate("chat") },
                    onNavigateToTimetable = { navController.navigate("timetable") },
                    onNavigateToExams = { navController.navigate("exams") },
                    onNavigateToAttendance = { navController.navigate("attendance") },
                    onNavigateToMail = { navController.navigate("mail") },
                    onNavigateToStore = { navController.navigate("store") },
                    onNavigateToAcademicPrivacy = { navController.navigate("academic_privacy") },
                    onNavigateToStudyGroups = { navController.navigate("study_groups") }
                )
            }
            composable("study_groups") {
                com.example.ui.screens.StudyGroupFinderScreen(
                    viewModel = viewModel,
                    onNavigateToGroupChat = { groupId ->
                        navController.navigate("study_group_chat/$groupId")
                    },
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToInvite = { token -> navController.navigate("join/group/$token") }
                )
            }
            composable(
                route = "study_group_chat/{groupId}",
                arguments = listOf(androidx.navigation.navArgument("groupId") { type = androidx.navigation.NavType.StringType })
            ) { backStackEntry ->
                val groupId = backStackEntry.arguments?.getString("groupId") ?: ""
                com.example.ui.screens.StudyGroupChatScreen(
                    groupId = groupId,
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(
                route = "join/group/{inviteToken}",
                arguments = listOf(androidx.navigation.navArgument("inviteToken") { type = androidx.navigation.NavType.StringType }),
                deepLinks = listOf(
                    androidx.navigation.navDeepLink { uriPattern = "https://campusflow.app/join/group/{inviteToken}" },
                    androidx.navigation.navDeepLink { uriPattern = "campusflow://join/group/{inviteToken}" }
                )
            ) { backStackEntry ->
                val inviteToken = backStackEntry.arguments?.getString("inviteToken") ?: ""
                com.example.ui.screens.JoinGroupScreen(
                    inviteToken = inviteToken,
                    viewModel = viewModel,
                    onNavigateToGroupChat = { groupId ->
                        navController.navigate("study_group_chat/$groupId") {
                            popUpTo("dashboard") { inclusive = false }
                        }
                    },
                    onNavigateBack = {
                        if (!navController.popBackStack()) {
                            navController.navigate("dashboard")
                        }
                    },
                    onRequireAuth = {
                        navController.navigate("profile")
                    }
                )
            }
            composable("academic_privacy") {
                AcademicPrivacyDashboardScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable("store") {
                com.example.ui.screens.StoreScreen(
                    viewModel = viewModel,
                )
            }
            composable("attendance") {
                com.example.ui.screens.AttendanceScreen(viewModel = viewModel)
            }
            composable("timetable") {
                TimetableScreen(viewModel = viewModel)
            }
            composable("exams") {
                ExamAssignmentScreen(viewModel = viewModel)
            }
            composable("chat") {
                ChatScreen(viewModel = viewModel)
            }
            composable("profile") {
                ProfileScreen(
                    viewModel = viewModel,
                    onNavigateToAcademicPrivacy = { navController.navigate("academic_privacy") }
                )
            }
            composable("planner") {
                NotesPlannerScreen(
                    viewModel = viewModel,
                )
            }
            composable("mail") {
                CampusMailScreen(viewModel = viewModel)
            }
            composable("admin") {
                if (isAdmin) {
                    com.example.ui.screens.AdminDashboardScreen(
                        viewModel = viewModel,
                        onNavigateBack = {
                            navController.navigate("dashboard") {
                                popUpTo("dashboard") { inclusive = false }
                            }
                        }
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Access Denied", color = ColorError, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }


    }
}
}
}
