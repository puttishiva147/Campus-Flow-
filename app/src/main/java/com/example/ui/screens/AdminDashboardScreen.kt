package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.data.*
import android.widget.Toast
import kotlinx.coroutines.launch
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.FloatingOverlayService
import com.example.ui.theme.*
import com.example.ui.viewmodel.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: CampusFlowViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val currentUserRole by viewModel.currentUserRole.collectAsState()
    val currentUserEmail by viewModel.currentUser.collectAsState()
    val isMainAdmin by viewModel.isMainAdmin.collectAsState()
    val adminUsers by viewModel.adminUsers.collectAsState()
    val isAdmin = viewModel.isAdmin || isMainAdmin || currentUserRole?.equals("admin", ignoreCase = true) == true || currentUserEmail?.lowercase() == "puttishiva147@gmail.com" || com.example.ui.auth.AdminAuthSecurity.isMainAdminUsername(currentUserEmail ?: "")

    var showSwitchAccountDialog by remember { mutableStateOf(false) }
    var customTargetAdminEmail by remember { mutableStateOf("") }
    var switchAdminPin by remember { mutableStateOf("") }
    var switchErrorMsg by remember { mutableStateOf("") }

    var isPinUnlocked by remember { mutableStateOf(false) }
    var enteredAdminPin by remember { mutableStateOf("") }
    var pinErrorMessage by remember { mutableStateOf("") }
    var pinRemainingSeconds by remember { mutableStateOf(0L) }
    var isPinHidden by remember { mutableStateOf(true) }

    if (!isAdmin) {
        Box(
            modifier = Modifier.fillMaxSize().background(AppleBackground).padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = ColorError, modifier = Modifier.size(48.dp))
                    Text("Access Restricted", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color.White)
                    Text(
                        "Administrator privileges are required to access this portal.",
                        color = AppleTextSecondary,
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp
                    )
                    Button(
                        onClick = onNavigateBack,
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E))
                    ) {
                        Text("Return to Dashboard", color = Color(0xFF0C0C0E), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    if (!isPinUnlocked) {
        val (rateLimited, remainingSec) = com.example.ui.auth.AdminAuthSecurity.checkPinRateLimit(context)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppleBackground)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = ApplePrimary.copy(alpha = 0.15f),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Security,
                                contentDescription = null,
                                tint = ApplePrimary,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Text(
                        "Admin Security Gate",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Color.White
                    )

                    Text(
                        "Enter the Master Admin Security PIN to access the administrative control center.",
                        color = AppleTextSecondary,
                        textAlign = TextAlign.Center,
                        fontSize = 13.sp
                    )

                    if (rateLimited || pinRemainingSeconds > 0) {
                        Surface(
                            color = ColorError.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Security Lockout: Too many failed attempts. Try again in ${if (pinRemainingSeconds > 0) pinRemainingSeconds else remainingSec}s.",
                                color = ColorError,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(8.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    } else if (pinErrorMessage.isNotBlank()) {
                        Surface(
                            color = ColorError.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                pinErrorMessage,
                                color = ColorError,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(8.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    OutlinedTextField(
                        value = enteredAdminPin,
                        onValueChange = { enteredAdminPin = it },
                        label = { Text("Master Admin PIN") },
                        placeholder = { Text("Enter PIN") },
                        singleLine = true,
                        visualTransformation = if (isPinHidden) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
                        ),
                        trailingIcon = {
                            IconButton(onClick = { isPinHidden = !isPinHidden }) {
                                Icon(
                                    if (isPinHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle PIN",
                                    tint = AppleSecondary
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AppleSecondary)
                        ) {
                            Text("Cancel")
                        }

                        Button(
                            onClick = {
                                val (isLimited, sec) = com.example.ui.auth.AdminAuthSecurity.checkPinRateLimit(context)
                                if (isLimited) {
                                    pinRemainingSeconds = sec
                                    pinErrorMessage = "Security lockout active. Please wait."
                                    return@Button
                                }
                                if (enteredAdminPin.isBlank()) {
                                    pinErrorMessage = "Please enter the Admin Security PIN."
                                    return@Button
                                }
                                val isCorrect = com.example.ui.auth.AdminAuthSecurity.verifyAdminPin(context, enteredAdminPin)
                                if (isCorrect) {
                                    com.example.ui.auth.AdminAuthSecurity.resetPinAttempts(context)
                                    isPinUnlocked = true
                                    pinErrorMessage = ""
                                } else {
                                    val lock = com.example.ui.auth.AdminAuthSecurity.recordFailedPinAttempt(context)
                                    if (lock > 0) {
                                        pinRemainingSeconds = lock
                                        pinErrorMessage = "Too many failed attempts. Locked for $lock seconds."
                                    } else {
                                        pinErrorMessage = "Incorrect Admin Security PIN. Access denied."
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E))
                        ) {
                            Text("Unlock", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        return
    }

    var selectedCategory by remember { mutableStateOf("analytics") }

    // Categories definition
    val categories = listOf(
        CategoryTab("analytics", "Analytics", Icons.Default.Analytics),
        CategoryTab("apk_releases", "Universal APK Updates", Icons.Default.SystemUpdate),
        CategoryTab("subscriptions", "Subscriptions & Revenue", Icons.Default.CardMembership),
        CategoryTab("notifications", "Registration Alerts", Icons.Default.NotificationsActive),
        CategoryTab("broadcasts", "Broadcast Hub", Icons.Default.Campaign),
        CategoryTab("users", "Users Management", Icons.Default.People),
        CategoryTab("academics", "Academics & Content", Icons.Default.School),
        CategoryTab("tickets", "Support & Feedback", Icons.Default.SupportAgent),
        CategoryTab("explorer", "Firebase Engine", Icons.Default.Storage)
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AppleBackground)
    ) {
        val isWideScreen = maxWidth > 680.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Adaptive Navigation Drawer for Desktop/Tablet
            if (isWideScreen) {
                Column(
                    modifier = Modifier
                        .width(240.dp)
                        .fillMaxHeight()
                        .background(AppleSurface)
                        .border(1.dp, AppleSystemGray, RoundedCornerShape(0.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Admin Portal",
                        color = ApplePrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )

                    categories.forEach { tab ->
                        val isSelected = selectedCategory == tab.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) AppleSystemGray else Color.Transparent)
                                .border(
                                    1.dp,
                                    if (isSelected) AppleBorderLight else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedCategory = tab.id }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (isSelected) ApplePrimary else AppleSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = tab.label,
                                color = if (isSelected) AppleTextPrimary else AppleTextSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // Exit Dashboard Button
                    Button(
                        onClick = onNavigateBack,
                        colors = ButtonDefaults.buttonColors(containerColor = AppleSystemGray),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, AppleBorderLight, RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = ApplePrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exit Portal", color = ApplePrimary)
                    }
                }
            }

            // Main Content Area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // Horizontal navigation on Mobile screens
                if (!isWideScreen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AppleSurface)
                            .border(1.dp, AppleSystemGray)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = ApplePrimary)
                        }
                        categories.forEach { tab ->
                            val isSelected = selectedCategory == tab.id
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSelected) AppleSystemGray else Color.Transparent,
                                border = BorderStroke(1.dp, if (isSelected) ApplePrimary else AppleBorderLight),
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .clickable { selectedCategory = tab.id }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(tab.icon, contentDescription = tab.label, tint = if (isSelected) ApplePrimary else AppleSecondary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(tab.label, color = if (isSelected) AppleTextPrimary else AppleTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Main Admin Security & Session Control Header Bar (Compact & Responsive)
                Surface(
                    color = AppleSurface,
                    border = BorderStroke(1.dp, AppleSystemGray),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Surface(
                                color = ApplePrimary.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = "Security Status",
                                    tint = ApplePrimary,
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(16.dp)
                                )
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (isMainAdmin || com.example.ui.auth.AdminAuthSecurity.isMainAdminUsername(currentUserEmail ?: "")) "Main Admin (Adm-SHIVA)" else "Admin: ${currentUserEmail?.substringBefore("@") ?: "System"}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = AppleTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        color = ColorSuccess.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = "SHA-256 SECURE",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ColorSuccess,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showSwitchAccountDialog = true },
                                border = BorderStroke(1.dp, AppleBorderLight),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = "Switch Account", tint = ApplePrimary, modifier = Modifier.size(14.dp))
                                if (isWideScreen) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Switch", fontSize = 11.sp, color = ApplePrimary, fontWeight = FontWeight.Bold)
                                }
                            }

                            Button(
                                onClick = { viewModel.logout() },
                                colors = ButtonDefaults.buttonColors(containerColor = ColorError.copy(alpha = 0.85f)),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Icon(Icons.Default.ExitToApp, contentDescription = "Log Out", tint = Color.White, modifier = Modifier.size(14.dp))
                                if (isWideScreen) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Log Out", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Inner View Swapper
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    when (selectedCategory) {
                        "analytics" -> AnalyticsTab(viewModel = viewModel)
                        "apk_releases" -> UniversalApkDistributionTab(viewModel = viewModel)
                        "subscriptions" -> SubscriptionsAdminTab(viewModel = viewModel)
                        "notifications" -> RegistrationAlertsTab(viewModel = viewModel)
                        "broadcasts" -> BroadcastsTab(viewModel = viewModel)
                        "users" -> UsersTab(viewModel = viewModel)
                        "academics" -> AcademicsTab(viewModel = viewModel)
                        "tickets" -> TicketsTab(viewModel = viewModel)
                        "explorer" -> ExplorerTab(viewModel = viewModel)
                    }
                }
            }
        }
    }

    if (showSwitchAccountDialog) {
        val adminList = adminUsers.filter { it.role.equals("admin", true) || com.example.ui.auth.AdminAuthSecurity.isMainAdminUsername(it.email) }
        var selectedTarget by remember { mutableStateOf(com.example.ui.auth.AdminAuthSecurity.MAIN_ADMIN_USERNAME) }
        var isSwitchPinHidden by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { 
                showSwitchAccountDialog = false 
                switchAdminPin = ""
                switchErrorMsg = ""
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = ApplePrimary)
                    Text("Switch Admin Session", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Select an admin account and enter your Master Admin PIN to verify identity:", fontSize = 12.sp, color = AppleSecondary)
                    
                    if (switchErrorMsg.isNotBlank()) {
                        Surface(
                            color = ColorError.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                switchErrorMsg,
                                color = ColorError,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(6.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Main Admin Option
                    Surface(
                        color = if (selectedTarget == com.example.ui.auth.AdminAuthSecurity.MAIN_ADMIN_USERNAME) ApplePrimary.copy(alpha = 0.2f) else AppleCardBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ApplePrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedTarget = com.example.ui.auth.AdminAuthSecurity.MAIN_ADMIN_USERNAME
                                customTargetAdminEmail = ""
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Main Admin (Adm-SHIVA)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AppleTextPrimary)
                                Text("Highest permissions & system control", fontSize = 11.sp, color = ApplePrimary)
                            }
                            if (selectedTarget == com.example.ui.auth.AdminAuthSecurity.MAIN_ADMIN_USERNAME) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = ApplePrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (adminList.isNotEmpty()) {
                        Text("Other Registered Admins:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AppleSecondary)
                        adminList.filter { !com.example.ui.auth.AdminAuthSecurity.isMainAdminUsername(it.email) }.forEach { adminUser ->
                            val isSelected = selectedTarget.equals(adminUser.email, true)
                            Surface(
                                color = if (isSelected) ApplePrimary.copy(alpha = 0.2f) else AppleCardBg,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, AppleBorderLight),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedTarget = adminUser.email
                                        customTargetAdminEmail = ""
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(adminUser.name.ifBlank { adminUser.email }, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AppleTextPrimary)
                                        Text(adminUser.email, fontSize = 11.sp, color = AppleSecondary)
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = ApplePrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customTargetAdminEmail,
                        onValueChange = { 
                            customTargetAdminEmail = it
                            if (it.isNotBlank()) selectedTarget = it.trim()
                        },
                        label = { Text("Or Custom Admin Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = switchAdminPin,
                        onValueChange = { switchAdminPin = it },
                        label = { Text("Master Admin PIN (Required)") },
                        placeholder = { Text("Enter PIN to verify") },
                        singleLine = true,
                        visualTransformation = if (isSwitchPinHidden) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
                        ),
                        trailingIcon = {
                            IconButton(onClick = { isSwitchPinHidden = !isSwitchPinHidden }) {
                                Icon(
                                    if (isSwitchPinHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle PIN",
                                    tint = AppleSecondary
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = if (customTargetAdminEmail.isNotBlank()) customTargetAdminEmail.trim() else selectedTarget
                        if (switchAdminPin.isBlank()) {
                            switchErrorMsg = "Please enter your Admin PIN."
                            return@Button
                        }
                        val success = viewModel.switchAdminAccount(target, switchAdminPin)
                        if (success) {
                            showSwitchAccountDialog = false
                            switchAdminPin = ""
                            switchErrorMsg = ""
                            Toast.makeText(context, "Switched active admin session to: $target", Toast.LENGTH_SHORT).show()
                        } else {
                            switchErrorMsg = "Invalid Admin PIN. Switch denied."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E))
                ) {
                    Text("Verify & Switch", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { 
                    showSwitchAccountDialog = false
                    switchAdminPin = ""
                    switchErrorMsg = ""
                }) {
                    Text("Cancel", color = AppleSecondary)
                }
            }
        )
    }
}

// -------------------------------------------------------------------------------------------------
// --- MODULE 1: ANALYTICS & APP SYSTEM CONFIGS ----------------------------------------------------
// -------------------------------------------------------------------------------------------------
@Composable
fun AnalyticsTab(viewModel: CampusFlowViewModel) {
    val users by viewModel.adminUsers.collectAsState()
    val settings by viewModel.appSettingsState.collectAsState()
    val auditLogs by viewModel.adminAuditLogs.collectAsState()
    val secLogs by viewModel.adminSecurityLogs.collectAsState()
    val notifications by viewModel.adminNotifications.collectAsState()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var brandingText by remember { mutableStateOf(settings.brandingTitle) }
    var maintenanceMode by remember { mutableStateOf(settings.maintenanceMode) }
    var restoreJson by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Text("System Telemetry & Controls", color = ApplePrimary, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, modifier = Modifier.padding(bottom = 16.dp))

        // Grid Analytics cards
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isNarrow = maxWidth < 550.dp
            if (isNarrow) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnalyticsStatCard(
                            title = "Total Registers",
                            value = users.size.toString(),
                            subtitle = "Active accounts",
                            icon = Icons.Default.People,
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsStatCard(
                            title = "Registration Alerts",
                            value = notifications.size.toString(),
                            subtitle = "Real-time signups",
                            icon = Icons.Default.NotificationsActive,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AnalyticsStatCard(
                        title = "Audit Logs",
                        value = auditLogs.size.toString(),
                        subtitle = "Registered actions",
                        icon = Icons.Default.Shield,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AnalyticsStatCard(
                        title = "Total Registers",
                        value = users.size.toString(),
                        subtitle = "Active student accounts",
                        icon = Icons.Default.People,
                        modifier = Modifier.weight(1f)
                    )
                    AnalyticsStatCard(
                        title = "Registration Alerts",
                        value = notifications.size.toString(),
                        subtitle = "Real-time user signups",
                        icon = Icons.Default.NotificationsActive,
                        modifier = Modifier.weight(1f)
                    )
                    AnalyticsStatCard(
                        title = "Audit Logs",
                        value = auditLogs.size.toString(),
                        subtitle = "Registered actions",
                        icon = Icons.Default.Shield,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Real-Time Registration Feed Preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF34C759))
                )
                Text("Live Firebase Registration Feed", color = AppleTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Surface(
                color = ApplePrimary.copy(alpha = 0.15f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "${notifications.size} Real-time Alerts",
                    color = ApplePrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (notifications.isEmpty()) {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Text("No registration alerts received yet. New registrations will automatically appear here in real time.", fontSize = 12.sp, color = AppleSecondary)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                notifications.take(5).forEach { notif ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = AppleSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = ApplePrimary.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (notif.registrationMethod.equals("Google", true)) Icons.Default.GTranslate else Icons.Default.PersonAdd,
                                            contentDescription = null,
                                            tint = ApplePrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(notif.userName, fontWeight = FontWeight.Bold, color = AppleTextPrimary, fontSize = 13.sp)
                                        Surface(
                                            color = Color(0xFF34C759).copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = notif.eventType,
                                                color = Color(0xFF34C759),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(notif.email, fontSize = 11.sp, color = AppleSecondary)
                                    Text("UID: ${notif.uid} • Via ${notif.registrationMethod}", fontSize = 10.sp, color = AppleSecondary.copy(alpha = 0.8f))
                                }
                            }

                            Text(
                                text = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(notif.timestamp)),
                                fontSize = 11.sp,
                                color = AppleSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Custom Canvas Line Chart for user growth (Dynamic real-time data)
        val chartPointsData = remember(notifications, users) {
            val timestamps = notifications.map { it.timestamp }.filter { it > 0 }
            if (timestamps.isEmpty()) {
                listOf(0f, 0f, 0f, 0f, 0f, 0f)
            } else {
                val now = System.currentTimeMillis()
                val minTime = timestamps.minOrNull() ?: (now - 3600000L * 24)
                val range = maxOf(now - minTime, 1L)
                val buckets = IntArray(6) { 0 }
                timestamps.forEach { ts ->
                    val fraction = ((ts - minTime).toDouble() / range).coerceIn(0.0, 0.999)
                    val idx = (fraction * 6).toInt()
                    buckets[idx]++
                }
                buckets.map { it.toFloat() }
            }
        }

        Text("Active Session & Registration Spikes (${notifications.size} total event(s))", color = AppleTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = AppleSurface),
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val linePath = Path()
                val width = size.width
                val height = size.height

                val maxVal = maxOf(chartPointsData.maxOrNull() ?: 1f, 1f)
                val isZeroData = chartPointsData.all { it == 0f }

                val points = chartPointsData.mapIndexed { idx, value ->
                    val x = width * (idx / 5f)
                    val y = if (isZeroData) height * 0.9f else height * 0.9f - (value / maxVal) * (height * 0.75f)
                    Offset(x, y)
                }

                linePath.moveTo(points[0].x, points[0].y)
                for (i in 1 until points.size) {
                    linePath.lineTo(points[i].x, points[i].y)
                }

                // Draw gradient path
                drawPath(
                    path = linePath,
                    color = if (isZeroData) AppleSecondary.copy(alpha = 0.5f) else ApplePrimary,
                    style = Stroke(width = 3.dp.toPx())
                )

                // Fill gradient under the curve
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf((if (isZeroData) AppleSecondary else ApplePrimary).copy(alpha = 0.2f), Color.Transparent)
                    )
                )

                // Draw dots on peak values
                points.forEach { point ->
                    drawCircle(
                        color = if (isZeroData) AppleSecondary else ApplePrimary,
                        radius = 4.dp.toPx(),
                        center = point
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // System Maintenance Toggles
        Text("Central Config & Branding", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(bottom = 8.dp))
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = AppleSurface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Column {
                OutlinedTextField(
                    value = brandingText,
                    onValueChange = { brandingText = it },
                    label = { Text("App Branding Title") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = AppleTextPrimary,
                        unfocusedTextColor = AppleTextSecondary,
                        focusedBorderColor = ApplePrimary,
                        unfocusedBorderColor = AppleBorderLight
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Maintenance Mode", color = AppleTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Redirect normal students to maintenance screen", color = AppleTextSecondary, fontSize = 11.sp)
                    }
                    Switch(
                        checked = maintenanceMode,
                        onCheckedChange = { maintenanceMode = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF0C0C0E),
                            checkedTrackColor = ApplePrimary,
                            uncheckedThumbColor = AppleTertiary,
                            uncheckedTrackColor = AppleSystemGray
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        viewModel.updateAppSettings(brandingText, "dark", maintenanceMode, settings.featureToggles)
                        Toast.makeText(context, "Settings updated successfully!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Apply Configurations", color = Color(0xFF0C0C0E), fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // System Backup & Restore Section
        Text("System Backup & Restore Engine", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(bottom = 8.dp))
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = AppleSurface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Column {
                Text(
                    text = "Generate and export full system configurations and data as encrypted/JSON backups to clipboard.",
                    color = AppleTextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val backup = viewModel.exportDatabaseBackup()
                            clipboardManager.setText(AnnotatedString(backup))
                            Toast.makeText(context, "Full Backup Copied to Clipboard!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AppleSystemGray),
                        modifier = Modifier.weight(1f).border(1.dp, AppleBorderLight, RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = ApplePrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Config JSON", color = ApplePrimary, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text("Import & Restore", color = AppleTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                OutlinedTextField(
                    value = restoreJson,
                    onValueChange = { restoreJson = it },
                    label = { Text("Paste JSON Payload") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = AppleTextPrimary,
                        unfocusedTextColor = AppleTextSecondary,
                        focusedBorderColor = ApplePrimary,
                        unfocusedBorderColor = AppleBorderLight
                    ),
                    modifier = Modifier.fillMaxWidth().height(80.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        if (restoreJson.isNotBlank()) {
                            val success = viewModel.restoreDatabaseBackup(restoreJson)
                            if (success) {
                                Toast.makeText(context, "System Restore Successful!", Toast.LENGTH_SHORT).show()
                                restoreJson = ""
                            } else {
                                Toast.makeText(context, "Failed to parse JSON. Please verify syntax.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ColorError),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Execute Backup Restore", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
fun AnalyticsStatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = AppleSurface),
        border = BorderStroke(1.dp, AppleBorderLight),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = AppleTextSecondary, fontSize = 11.sp, maxLines = 1)
                Icon(icon, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, color = ApplePrimary, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, color = AppleTextTertiary, fontSize = 10.sp, maxLines = 1)
        }
    }
}


// -------------------------------------------------------------------------------------------------
// --- MODULE 2: USER MANAGEMENT & NOTIFICATION BROADCASTS -----------------------------------------
// -------------------------------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsersTab(viewModel: CampusFlowViewModel) {
    val users by viewModel.adminUsers.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf("All") }
    var selectedUser by remember { mutableStateOf<AdminUser?>(null) }
    val context = LocalContext.current

    var notifTitle by remember { mutableStateOf("") }
    var notifBody by remember { mutableStateOf("") }
    var notifTarget by remember { mutableStateOf("All Users") }

    val filteredUsers = users.filter {
        (it.email.contains(searchQuery, ignoreCase = true) || it.name.contains(searchQuery, ignoreCase = true)) &&
                (roleFilter == "All" || it.role == roleFilter)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Text("User Management Directory", color = ApplePrimary, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        }

        // Search & Filter Box
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search by name or email...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AppleSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextSecondary,
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("All", "Admin", "User").forEach { filter ->
                            FilterChip(
                                selected = roleFilter == filter,
                                onClick = { roleFilter = filter },
                                label = { Text(filter) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppleSystemGray,
                                    selectedLabelColor = ApplePrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Directory List
        items(filteredUsers) { user ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (user.status == "suspended") ColorError.copy(alpha = 0.5f) else AppleBorderLight,
                        RoundedCornerShape(12.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.name, color = AppleTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(user.email, color = AppleTextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (user.role == "Admin") ApplePrimary.copy(alpha = 0.15f) else AppleSystemGray,
                                modifier = Modifier.border(1.dp, if (user.role == "Admin") ApplePrimary else Color.Transparent, RoundedCornerShape(4.dp))
                            ) {
                                Text(user.role, color = if (user.role == "Admin") ApplePrimary else AppleTextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }

                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (user.status == "active") ColorSuccess.copy(alpha = 0.15f) else ColorError.copy(alpha = 0.15f)
                            ) {
                                Text(user.status.uppercase(), color = if (user.status == "active") ColorSuccess else ColorError, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                    }

                    // Administrative Actions Trigger
                    IconButton(onClick = { selectedUser = user }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Manage", tint = ApplePrimary)
                    }
                }
            }
        }

        // Real-Time Push Notification Broadcaster
        item {
            Text("Broadcast Push Notifications", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(top = 16.dp))
        }

        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = notifTitle,
                        onValueChange = { notifTitle = it },
                        label = { Text("Notification Title") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextSecondary,
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notifBody,
                        onValueChange = { notifBody = it },
                        label = { Text("Notification Content Description") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextSecondary,
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notifTarget,
                        onValueChange = { notifTarget = it },
                        label = { Text("Target Audiences / Specific User Email") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextSecondary,
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            if (notifTitle.isNotBlank() && notifBody.isNotBlank()) {
                                viewModel.sendBroadcastNotification(notifTitle, notifBody, if (notifTarget.equals("All Users", true)) null else notifTarget)
                                
                                // Trigger real-time floating pop-up overlay card
                                FloatingOverlayService.triggerOverlay(
                                    context = context,
                                    title = notifTitle,
                                    message = notifBody,
                                    category = "BROADCAST",
                                    route = "dashboard"
                                )

                                Toast.makeText(context, "Broadcast Notification & Floating Pop-up Sent!", Toast.LENGTH_SHORT).show()
                                notifTitle = ""
                                notifBody = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Send", tint = Color(0xFF0C0C0E), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Broadcast Notification & Floating Alert", color = Color(0xFF0C0C0E), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Modal Sheet for managing individual users
    selectedUser?.let { user ->
        AlertDialog(
            onDismissRequest = { selectedUser = null },
            title = { Text("Configure User Status", color = ApplePrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Email: ${user.email}", color = AppleTextPrimary, fontSize = 13.sp)
                    Text("Current Status: ${user.status.uppercase()}", color = AppleTextSecondary, fontSize = 12.sp)
                    Text("Current Role: ${user.role}", color = AppleTextSecondary, fontSize = 12.sp)

                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Switch Role:", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.updateUserRole(user.email, "Admin")
                                selectedUser = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AppleSystemGray),
                            modifier = Modifier.weight(1f).border(1.dp, AppleBorderLight, RoundedCornerShape(8.dp))
                        ) {
                            Text("Promote Admin", color = ApplePrimary, fontSize = 11.sp)
                        }
                        Button(
                            onClick = {
                                viewModel.updateUserRole(user.email, "User")
                                selectedUser = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AppleSystemGray),
                            modifier = Modifier.weight(1f).border(1.dp, AppleBorderLight, RoundedCornerShape(8.dp))
                        ) {
                            Text("Demote User", color = ApplePrimary, fontSize = 11.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            viewModel.toggleUserSuspension(user.email, user.status == "active")
                            selectedUser = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (user.status == "active") ColorError else ColorSuccess)
                    ) {
                        Text(if (user.status == "active") "Suspend" else "Activate")
                    }

                    Button(
                        onClick = {
                            viewModel.deleteUserAccount(user.email)
                            selectedUser = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ColorError)
                    ) {
                        Text("Delete Account", color = Color.White)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedUser = null }) {
                    Text("Dismiss", color = AppleSecondary)
                }
            },
            containerColor = AppleSurface
        )
    }
}


// -------------------------------------------------------------------------------------------------
// --- MODULE 3: ACADEMICS, CONTENT & ANNOUNCEMENTS ------------------------------------------------
// -------------------------------------------------------------------------------------------------
@Composable
fun AcademicsTab(viewModel: CampusFlowViewModel) {
    val announcements by viewModel.adminAnnouncements.collectAsState()
    val notices by viewModel.adminNotices.collectAsState()
    val content by viewModel.adminContent.collectAsState()
    val context = LocalContext.current

    var tabState by remember { mutableStateOf(0) }

    // State form announcements
    var annTitle by remember { mutableStateOf("") }
    var annContent by remember { mutableStateOf("") }

    // State form Notices
    var noticeTitle by remember { mutableStateOf("") }
    var noticeDesc by remember { mutableStateOf("") }
    var noticeDate by remember { mutableStateOf("") }
    var noticeType by remember { mutableStateOf("Notice") }

    // State form Academic Resource
    var resTitle by remember { mutableStateOf("") }
    var resDesc by remember { mutableStateOf("") }
    var resSubject by remember { mutableStateOf("") }
    var resLink by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = tabState,
            containerColor = AppleSurface,
            contentColor = ApplePrimary,
            edgePadding = 0.dp
        ) {
            Tab(selected = tabState == 0, onClick = { tabState = 0 }, text = { Text("Announcements", fontSize = 12.sp) })
            Tab(selected = tabState == 1, onClick = { tabState = 1 }, text = { Text("College Notices", fontSize = 12.sp) })
            Tab(selected = tabState == 2, onClick = { tabState = 2 }, text = { Text("Syllabus & Material", fontSize = 12.sp) })
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (tabState) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Add New Announcement", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                OutlinedTextField(
                                    value = annTitle,
                                    onValueChange = { annTitle = it },
                                    label = { Text("Title") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = annContent,
                                    onValueChange = { annContent = it },
                                    label = { Text("Content") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        if (annTitle.isNotBlank() && annContent.isNotBlank()) {
                                            viewModel.createAnnouncement(annTitle, annContent)
                                            Toast.makeText(context, "Announcement Added!", Toast.LENGTH_SHORT).show()
                                            annTitle = ""
                                            annContent = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Publish Announcement", color = Color(0xFF0C0C0E), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    items(announcements) { ann ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(ann.title, color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    IconButton(onClick = { viewModel.deleteAnnouncement(ann.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ColorError, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(ann.content, color = AppleTextSecondary, fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Published: ${ann.dateString} by ${ann.author}", color = AppleTextTertiary, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Post Notice or Event", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                OutlinedTextField(
                                    value = noticeTitle,
                                    onValueChange = { noticeTitle = it },
                                    label = { Text("Headline Title") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = noticeDesc,
                                    onValueChange = { noticeDesc = it },
                                    label = { Text("Detailed Description") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = noticeDate,
                                        onValueChange = { noticeDate = it },
                                        label = { Text("Date (YYYY-MM-DD)") },
                                        trailingIcon = {
                                            IconButton(onClick = {
                                                val cal = java.util.Calendar.getInstance()
                                                android.app.DatePickerDialog(context, { _, y, m, d ->
                                                    noticeDate = String.format(java.util.Locale.US, "%04d-%02d-%02d", y, m + 1, d)
                                                }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH), cal.get(java.util.Calendar.DAY_OF_MONTH)).show()
                                            }) {
                                                Icon(Icons.Default.CalendarToday, contentDescription = "Pick Date", tint = ApplePrimary)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = noticeType,
                                        onValueChange = { noticeType = it },
                                        label = { Text("Type (Notice/Event)") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (noticeTitle.isNotBlank() && noticeDesc.isNotBlank() && noticeDate.isNotBlank()) {
                                            viewModel.addNoticeEvent(noticeTitle, noticeDesc, noticeDate, noticeType)
                                            Toast.makeText(context, "College Notice Added!", Toast.LENGTH_SHORT).show()
                                            noticeTitle = ""
                                            noticeDesc = ""
                                            noticeDate = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Publish College Notice", color = Color(0xFF0C0C0E), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    items(notices) { notice ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (notice.type.equals("Event", true)) Icons.Default.Event else Icons.Default.NotificationImportant,
                                            contentDescription = null,
                                            tint = if (notice.type.equals("Event", true)) ColorSuccess else ApplePrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(notice.title, color = AppleTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                    IconButton(onClick = { viewModel.deleteNoticeEvent(notice.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ColorError, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(notice.description, color = AppleTextSecondary, fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Scheduled: ${notice.dateString}", color = ApplePrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Add Lecture Materials & Syllabus", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                OutlinedTextField(
                                    value = resTitle,
                                    onValueChange = { resTitle = it },
                                    label = { Text("Resource Title") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = resDesc,
                                    onValueChange = { resDesc = it },
                                    label = { Text("Resource Description") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = resSubject,
                                    onValueChange = { resSubject = it },
                                    label = { Text("Subject (e.g., DBMS, AI, Math)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = resLink,
                                    onValueChange = { resLink = it },
                                    label = { Text("Document Drive URL") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        if (resTitle.isNotBlank() && resSubject.isNotBlank() && resLink.isNotBlank()) {
                                            viewModel.addAcademicContent(resTitle, resDesc, resSubject, resLink)
                                            Toast.makeText(context, "Academic Resource Added!", Toast.LENGTH_SHORT).show()
                                            resTitle = ""
                                            resDesc = ""
                                            resSubject = ""
                                            resLink = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Add Academic Resource", color = Color(0xFF0C0C0E), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    items(content) { item ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(item.title, color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    IconButton(onClick = { viewModel.deleteAcademicContent(item.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ColorError, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(item.description, color = AppleTextSecondary, fontSize = 11.sp)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(shape = RoundedCornerShape(4.dp), color = AppleSystemGray) {
                                        Text(item.subject, color = ApplePrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                    }
                                    Text(
                                        text = item.linkUrl,
                                        color = ColorSuccess,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(180.dp)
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


// -------------------------------------------------------------------------------------------------
// --- MODULE 4: SUPPORT TICKETS & STUDENT COMPLAINTS ----------------------------------------------
// -------------------------------------------------------------------------------------------------
@Composable
fun TicketsTab(viewModel: CampusFlowViewModel) {
    val tickets by viewModel.adminTickets.collectAsState()
    val complaints by viewModel.adminComplaints.collectAsState()
    val context = LocalContext.current

    var supportState by remember { mutableStateOf(0) }
    var selectedTicket by remember { mutableStateOf<SupportTicket?>(null) }
    var replyMessage by remember { mutableStateOf("") }
    var selectedComplaint by remember { mutableStateOf<AdminComplaint?>(null) }
    var resolutionText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = supportState,
            containerColor = AppleSurface,
            contentColor = ApplePrimary
        ) {
            Tab(selected = supportState == 0, onClick = { supportState = 0 }, text = { Text("Support Tickets", fontSize = 12.sp) })
            Tab(selected = supportState == 1, onClick = { supportState = 1 }, text = { Text("Student Complaints", fontSize = 12.sp) })
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (supportState) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    items(tickets) { ticket ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                                .clickable { selectedTicket = ticket }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(ticket.title, color = AppleTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (ticket.status == "open") ColorSuccess.copy(alpha = 0.15f) else AppleSystemGray
                                    ) {
                                        Text(ticket.status.uppercase(), color = if (ticket.status == "open") ColorSuccess else AppleTextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(ticket.description, color = AppleTextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = RoundedCornerShape(4.dp), color = AppleSystemGray) {
                                        Text(ticket.category, color = ApplePrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = when (ticket.priority.lowercase()) {
                                            "high" -> ColorError.copy(alpha = 0.15f)
                                            "medium" -> ColorWarning.copy(alpha = 0.15f)
                                            else -> AppleSystemGray
                                        }
                                    ) {
                                        Text(
                                            text = "${ticket.priority.uppercase()} PRIORITY",
                                            color = when (ticket.priority.lowercase()) {
                                                "high" -> ColorError
                                                "medium" -> ColorWarning
                                                else -> AppleTextSecondary
                                            },
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (ticket.serviceNumber.isNotBlank()) {
                                        Surface(shape = RoundedCornerShape(4.dp), color = ColorSuccess.copy(alpha = 0.15f)) {
                                            Text("SRV NO: ${ticket.serviceNumber}", color = ColorSuccess, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    } else if (ticket.serviceNumberRequested) {
                                        Surface(shape = RoundedCornerShape(4.dp), color = ColorWarning.copy(alpha = 0.15f)) {
                                            Text("SRV REQUESTED", color = ColorWarning, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    items(complaints) { comp ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedComplaint = comp
                                    resolutionText = comp.resolution
                                }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(comp.title, color = AppleTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (comp.status == "pending") ColorWarning.copy(alpha = 0.15f) else ColorSuccess.copy(alpha = 0.15f)
                                    ) {
                                        Text(comp.status.uppercase(), color = if (comp.status == "pending") ColorWarning else ColorSuccess, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(comp.description, color = AppleTextSecondary, fontSize = 12.sp)
                                if (comp.resolution.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Resolution: ${comp.resolution}", color = ColorSuccess, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Sheet for Support Ticket threaded replies
    selectedTicket?.let { ticket ->
        var adminServiceNoInput by remember(ticket) {
            mutableStateOf(ticket.serviceNumber.ifBlank { "SRV-${System.currentTimeMillis().toString().takeLast(6)}" })
        }

        AlertDialog(
            onDismissRequest = { selectedTicket = null },
            title = {
                Column {
                    Text(ticket.title, color = ApplePrimary, fontWeight = FontWeight.Bold)
                    if (ticket.serviceNumber.isNotBlank()) {
                        Text("Service No: ${ticket.serviceNumber}", color = ColorSuccess, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    } else if (ticket.serviceNumberRequested) {
                        Text("User requested a Service Tracking Number", color = ColorWarning, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Original Query: ${ticket.description}", color = AppleTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.05f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Service Tracking Number:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                            OutlinedTextField(
                                value = adminServiceNoInput,
                                onValueChange = { adminServiceNoInput = it },
                                label = { Text("Assign Service No") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    HorizontalDivider(color = AppleBorderLight)

                    Text("Replies History:", color = ApplePrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    ticket.replies.forEach { reply ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (reply.sender == "Admin") AppleSystemGray else AppleCardBg
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(reply.sender.uppercase(), color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 9.sp)
                                Text(reply.message, color = AppleTextPrimary, fontSize = 11.sp)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = replyMessage,
                        onValueChange = { replyMessage = it },
                        label = { Text("Your Response Reply") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            viewModel.assignServiceNumberToTicket(ticket.id, adminServiceNoInput, replyMessage)
                            Toast.makeText(context, "Assigned Service No & sent reply!", Toast.LENGTH_SHORT).show()
                            replyMessage = ""
                            selectedTicket = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E))
                    ) {
                        Text("Send Service No", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            },
            dismissButton = {
                Row {
                    Button(
                        onClick = {
                            viewModel.updateTicketStatus(ticket.id, "closed")
                            Toast.makeText(context, "Ticket closed", Toast.LENGTH_SHORT).show()
                            selectedTicket = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ColorError)
                    ) {
                        Text("Close", fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = { selectedTicket = null }) {
                        Text("Cancel", color = AppleSecondary, fontSize = 12.sp)
                    }
                }
            },
            containerColor = AppleSurface
        )
    }

    // Modal Alert for Resolving Student Complaints
    selectedComplaint?.let { comp ->
        AlertDialog(
            onDismissRequest = { selectedComplaint = null },
            title = { Text("Resolve Complaint", color = ApplePrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Headline: ${comp.title}", color = AppleTextPrimary, fontSize = 13.sp)
                    Text("Description: ${comp.description}", color = AppleTextSecondary, fontSize = 12.sp)

                    OutlinedTextField(
                        value = resolutionText,
                        onValueChange = { resolutionText = it },
                        label = { Text("Resolution Remarks") },
                        modifier = Modifier.fillMaxWidth().height(100.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resolveComplaint(comp.id, resolutionText)
                        Toast.makeText(context, "Complaint Resolved!", Toast.LENGTH_SHORT).show()
                        selectedComplaint = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ColorSuccess)
                ) {
                    Text("Mark Resolved")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedComplaint = null }) {
                    Text("Cancel", color = AppleSecondary)
                }
            },
            containerColor = AppleSurface
        )
    }
}


// -------------------------------------------------------------------------------------------------
// --- MODULE 5: FIREBASE DYNAMIC DATABASE VIEWER & STORAGE ----------------------------------------
// -------------------------------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplorerTab(viewModel: CampusFlowViewModel) {
    val context = LocalContext.current
    var explorerState by remember { mutableStateOf(0) }

    // Database Viewer state
    var selectedCollection by remember { mutableStateOf("users") }
    val documents by viewModel.dynamicDocuments.collectAsState()
    var editDocId by remember { mutableStateOf("") }
    var editDocJson by remember { mutableStateOf("") }
    var showEditDialog by remember { mutableStateOf(false) }

    // Storage file state
    val storageFiles by viewModel.storageFiles.collectAsState()
    var uploadFileName by remember { mutableStateOf("") }
    var uploadFileUrl by remember { mutableStateOf("") }

    // Logs trails
    val auditLogs by viewModel.adminAuditLogs.collectAsState()
    val securityLogs by viewModel.adminSecurityLogs.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = explorerState,
            containerColor = AppleSurface,
            contentColor = ApplePrimary
        ) {
            Tab(selected = explorerState == 0, onClick = { explorerState = 0 }, text = { Text("Firestore DB", fontSize = 11.sp) })
            Tab(selected = explorerState == 1, onClick = { explorerState = 1 }, text = { Text("Storage Manager", fontSize = 11.sp) })
            Tab(selected = explorerState == 2, onClick = { explorerState = 2 }, text = { Text("Security Trails", fontSize = 11.sp) })
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (explorerState) {
            0 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text("Firestore Collection Dynamic Registry", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    // Collection Picker dropdown chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("users", "announcements", "support_tickets", "complaints", "audit_logs", "security_logs").forEach { coll ->
                            val isSelected = selectedCollection == coll
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSelected) AppleSystemGray else Color.Transparent,
                                border = BorderStroke(1.dp, if (isSelected) ApplePrimary else AppleBorderLight),
                                modifier = Modifier.clickable {
                                    selectedCollection = coll
                                    viewModel.fetchCollectionDocuments(coll)
                                }
                            ) {
                                Text(coll, color = if (isSelected) ApplePrimary else AppleTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Sync collection trigger button
                    Button(
                        onClick = { viewModel.fetchCollectionDocuments(selectedCollection) },
                        colors = ButtonDefaults.buttonColors(containerColor = AppleSystemGray),
                        modifier = Modifier.fillMaxWidth().border(1.dp, AppleBorderLight, RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Sync", tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Query Collection Documents", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 32.dp)
                    ) {
                        items(documents) { doc ->
                            val docId = doc["__id__"]?.toString() ?: "unknown"
                            Card(
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, AppleBorderLight, RoundedCornerShape(8.dp))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("ID: $docId", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    editDocId = docId
                                                    val cleanMap = doc.toMutableMap().apply { remove("__id__") }
                                                    editDocJson = cleanMap.entries.joinToString(",\n") { "  \"${it.key}\": \"${it.value}\"" }
                                                    showEditDialog = true
                                                }
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = ApplePrimary, modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(onClick = { viewModel.deleteDynamicDocument(selectedCollection, docId) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ColorError, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }

                                    // Display raw document properties nicely formatted
                                    doc.entries.filter { it.key != "__id__" }.forEach { entry ->
                                        Text("${entry.key}: ${entry.value}", color = AppleTextSecondary, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Register & Upload New Document Notice", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                OutlinedTextField(
                                    value = uploadFileName,
                                    onValueChange = { uploadFileName = it },
                                    label = { Text("Filename (e.g. syllabus_database.pdf)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = uploadFileUrl,
                                    onValueChange = { uploadFileUrl = it },
                                    label = { Text("Simulated Download URL") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        if (uploadFileName.isNotBlank() && uploadFileUrl.isNotBlank()) {
                                            viewModel.uploadStorageFile(uploadFileName, 1024L * 512, uploadFileUrl)
                                            Toast.makeText(context, "Storage entry uploaded!", Toast.LENGTH_SHORT).show()
                                            uploadFileName = ""
                                            uploadFileUrl = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Register Storage Asset", color = Color(0xFF0C0C0E), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    items(storageFiles) { file ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AppleBorderLight, RoundedCornerShape(12.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.name, color = AppleTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Size: ${file.sizeBytes / 1024} KB", color = AppleTextSecondary, fontSize = 11.sp)
                                    Text("URL: ${file.url}", color = ColorSuccess, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { viewModel.deleteStorageFile(file.name) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ColorError, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    item {
                        Text("Live Auditing & Security Dashboard", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }

                    item {
                        Text("Security Failures & Logins", color = ColorError, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    items(securityLogs) { sec ->
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ColorError.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(sec.eventType.uppercase(), color = ColorError, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text(
                                        text = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(sec.timestamp)),
                                        color = AppleTextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Student: ${sec.email}", color = AppleTextPrimary, fontSize = 11.sp)
                                Text(sec.details, color = AppleTextSecondary, fontSize = 11.sp)
                            }
                        }
                    }

                    item {
                        Text("Administrative Audit Trail", color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
                    }

                    items(auditLogs) { audit ->
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AppleBorderLight, RoundedCornerShape(8.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(audit.action.uppercase(), color = ApplePrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text(
                                        text = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(audit.timestamp)),
                                        color = AppleTextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("By Admin: ${audit.adminEmail}", color = AppleTextPrimary, fontSize = 11.sp)
                                Text(audit.details, color = AppleTextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    // JSON Document Editor dialog
    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Firestore Document JSON", color = ApplePrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Document ID: $editDocId", color = AppleTextPrimary, fontSize = 12.sp)
                    Text("Direct field values (formatted key: value):", color = AppleTextSecondary, fontSize = 11.sp)

                    OutlinedTextField(
                        value = editDocJson,
                        onValueChange = { editDocJson = it },
                        label = { Text("Fields values") },
                        modifier = Modifier.fillMaxWidth().height(200.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val lines = editDocJson.split(",")
                        val map = mutableMapOf<String, Any>()
                        lines.forEach { line ->
                            val parts = line.split(":")
                            if (parts.size >= 2) {
                                val key = parts[0].trim().replace("\"", "")
                                val value = parts[1].trim().replace("\"", "")
                                if (key.isNotBlank()) {
                                    map[key] = value
                                }
                            }
                        }
                        viewModel.saveDynamicDocument(selectedCollection, editDocId, map)
                        Toast.makeText(context, "Document Saved!", Toast.LENGTH_SHORT).show()
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E))
                ) {
                    Text("Save Document", color = Color(0xFF0C0C0E), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel", color = AppleSecondary)
                }
            },
            containerColor = AppleSurface
        )
    }
}

data class CategoryTab(
    val id: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

// -------------------------------------------------------------------------------------------------
// --- MODULE 6: ADMIN REAL-TIME BROADCAST HUB ----------------------------------------------------
// -------------------------------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BroadcastsTab(viewModel: CampusFlowViewModel) {
    val context = LocalContext.current
    val currentUserRole by viewModel.currentUserRole.collectAsState()
    val allBroadcasts by viewModel.adminBroadcasts.collectAsState()

    // Form inputs state
    var titleInput by remember { mutableStateOf("") }
    var descriptionInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Announcement") }
    var selectedAudience by remember { mutableStateOf("All Users") }
    var customImageUrl by remember { mutableStateOf("") }
    var selectedImagePreset by remember { mutableStateOf<String?>(null) }
    var actionButtonTextInput by remember { mutableStateOf("") }
    var actionLinkUrlInput by remember { mutableStateOf("") }
    var scheduleOption by remember { mutableStateOf("Send Immediately") }

    var filterStatus by remember { mutableStateOf("All") }

    val presetImages = remember {
        listOf(
            "Campus Hackathon" to "https://images.unsplash.com/photo-1504384308090-c894fdcc538d?w=800&q=80",
            "Exams & Hall Ticket" to "https://images.unsplash.com/photo-1434030216411-0b793f4b4173?w=800&q=80",
            "Career Placement" to "https://images.unsplash.com/photo-1521737711867-e3b97375f902?w=800&q=80",
            "Sports & Festival" to "https://images.unsplash.com/photo-1511578314322-379afb476865?w=800&q=80",
            "Library & Seminars" to "https://images.unsplash.com/photo-1524995997946-a1c2e315a42f?w=800&q=80"
        )
    }

    val activeImage = selectedImagePreset ?: customImageUrl

    val filteredBroadcasts = remember(allBroadcasts, filterStatus) {
        when (filterStatus) {
            "Active" -> allBroadcasts.filter { it.status == "active" }
            "Scheduled" -> allBroadcasts.filter { it.status == "scheduled" || it.isScheduled }
            "Archived" -> allBroadcasts.filter { it.status == "archived" }
            else -> allBroadcasts
        }
    }

    val currentUserEmail by viewModel.currentUser.collectAsState()
    val isAdmin = viewModel.isAdmin || currentUserRole?.equals("admin", ignoreCase = true) == true || currentUserRole?.equals("Admin", ignoreCase = true) == true || currentUserEmail?.lowercase() == "puttishiva147@gmail.com"

    if (!isAdmin) {
        Box(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = ColorError, modifier = Modifier.size(48.dp))
                    Text("Access Denied", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                    Text("This real-time broadcast engine is strictly restricted to administrator accounts.", fontSize = 13.sp, color = AppleSecondary)
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Admin Security Header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ApplePrimary.copy(alpha = 0.08f)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ApplePrimary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth().testTag("broadcast_admin_security_header")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).background(ApplePrimary, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ADMIN BROADCAST CONTROL CENTER", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = ApplePrimary)
                        Text("Send real-time announcements, advertisements, & promotions to all mobile devices instantly.", fontSize = 12.sp, color = AppleSecondary)
                    }
                    Surface(color = ApplePrimary, shape = RoundedCornerShape(12.dp)) {
                        Text("ADMIN ONLY", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
        }

        // New Rich Broadcast Form
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier.fillMaxWidth().testTag("create_broadcast_card")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AddComment, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                            Text("Create & Dispatch New Broadcast", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ApplePrimary)
                        }
                        Text("Rich Content Support", fontSize = 11.sp, color = AppleSecondary)
                    }

                    HorizontalDivider(color = AppleBorderLight.copy(alpha = 0.6f))

                    // Title Input
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Broadcast Title *") },
                        placeholder = { Text("e.g. Annual Campus Coding Hackathon 2026") },
                        modifier = Modifier.fillMaxWidth().testTag("broadcast_title_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary,
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight
                        )
                    )

                    // Description Input
                    OutlinedTextField(
                        value = descriptionInput,
                        onValueChange = { descriptionInput = it },
                        label = { Text("Content / Description Body *") },
                        placeholder = { Text("Describe the announcement, promotion, or event details...") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("broadcast_description_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary,
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight
                        )
                    )

                    // Category Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Broadcast Category Type:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppleSecondary)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        ) {
                            listOf("Announcement", "Promotion", "Advertisement", "Important Update").forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat, fontSize = 12.sp) },
                                    leadingIcon = {
                                        val icon = when (cat) {
                                            "Promotion" -> Icons.Default.CardGiftcard
                                            "Advertisement" -> Icons.Default.RocketLaunch
                                            "Important Update" -> Icons.Default.Warning
                                            else -> Icons.Default.Campaign
                                        }
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ApplePrimary,
                                        selectedLabelColor = Color(0xFF0C0C0E),
                                        containerColor = AppleSystemGray,
                                        labelColor = ApplePrimary
                                    )
                                )
                            }
                        }
                    }

                    // Target Audience
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Target Audience:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppleSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("All Users", "Students", "Faculty").forEach { aud ->
                                FilterChip(
                                    selected = selectedAudience == aud,
                                    onClick = { selectedAudience = aud },
                                    label = { Text(aud, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ApplePrimary,
                                        selectedLabelColor = Color(0xFF0C0C0E),
                                        containerColor = AppleSystemGray,
                                        labelColor = ApplePrimary
                                    )
                                )
                            }
                        }
                    }

                    // Rich Media Image Presets or Custom URL
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Banner Image Attachment (Optional):", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppleSecondary)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        ) {
                            presetImages.forEach { (label, url) ->
                                val isSelected = selectedImagePreset == url
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) {
                                            selectedImagePreset = null
                                        } else {
                                            selectedImagePreset = url
                                            customImageUrl = ""
                                        }
                                    },
                                    label = { Text(label, fontSize = 11.sp) },
                                    leadingIcon = { Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(12.dp)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ApplePrimary,
                                        selectedLabelColor = Color(0xFF0C0C0E),
                                        containerColor = AppleSystemGray,
                                        labelColor = ApplePrimary
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = customImageUrl,
                            onValueChange = {
                                customImageUrl = it
                                if (it.isNotBlank()) selectedImagePreset = null
                            },
                            label = { Text("Or Paste Custom Image URL (https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("broadcast_image_url_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = AppleTextPrimary,
                                unfocusedTextColor = AppleTextPrimary,
                                focusedBorderColor = ApplePrimary,
                                unfocusedBorderColor = AppleBorderLight
                            )
                        )
                    }

                    // Call-To-Action Button & Clickable Link Configuration
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = actionButtonTextInput,
                            onValueChange = { actionButtonTextInput = it },
                            label = { Text("Action Button Text") },
                            placeholder = { Text("e.g. Register Now") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("broadcast_btn_text_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = AppleTextPrimary,
                                unfocusedTextColor = AppleTextPrimary,
                                focusedBorderColor = ApplePrimary,
                                unfocusedBorderColor = AppleBorderLight
                            )
                        )

                        OutlinedTextField(
                            value = actionLinkUrlInput,
                            onValueChange = { actionLinkUrlInput = it },
                            label = { Text("Link / Route") },
                            placeholder = { Text("https://... or 'exams'") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("broadcast_btn_link_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = AppleTextPrimary,
                                unfocusedTextColor = AppleTextPrimary,
                                focusedBorderColor = ApplePrimary,
                                unfocusedBorderColor = AppleBorderLight
                            )
                        )
                    }

                    // Delivery Scheduling Options
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Delivery Schedule Option:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppleSecondary)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        ) {
                            listOf("Send Immediately", "In 1 Hour", "Tomorrow 9 AM", "In 24 Hours").forEach { option ->
                                FilterChip(
                                    selected = scheduleOption == option,
                                    onClick = { scheduleOption = option },
                                    label = { Text(option, fontSize = 11.sp) },
                                    leadingIcon = { Icon(if (option == "Send Immediately") Icons.Default.FlashOn else Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(12.dp)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ApplePrimary,
                                        selectedLabelColor = Color(0xFF0C0C0E),
                                        containerColor = AppleSystemGray,
                                        labelColor = ApplePrimary
                                    )
                                )
                            }
                        }
                    }

                    // Live Card Preview
                    if (titleInput.isNotBlank() || descriptionInput.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Student Live Feed Preview:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppleSecondary)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, AppleBorderLight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (activeImage.isNotBlank()) {
                                        AsyncImage(
                                            model = activeImage,
                                            contentDescription = "Preview Image",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Surface(
                                            color = when (selectedCategory) {
                                                "Promotion" -> Color(0xFF10B981)
                                                "Advertisement" -> Color(0xFF8B5CF6)
                                                "Important Update" -> Color(0xFFEF4444)
                                                else -> ApplePrimary
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(selectedCategory, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                        }
                                        Text("Target: $selectedAudience", fontSize = 10.sp, color = AppleSecondary)
                                    }
                                    Text(titleInput.ifBlank { "Broadcast Title Preview" }, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                                    Text(descriptionInput.ifBlank { "Broadcast body description preview..." }, fontSize = 12.sp, color = AppleTextPrimary, maxLines = 3)

                                    if (actionButtonTextInput.isNotBlank()) {
                                        Button(
                                            onClick = {},
                                            colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(actionButtonTextInput, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Dispatch Button
                    Button(
                        onClick = {
                            if (titleInput.isNotBlank() && descriptionInput.isNotBlank()) {
                                val now = System.currentTimeMillis()
                                val scheduledTime = when (scheduleOption) {
                                    "In 1 Hour" -> now + 3600000L
                                    "Tomorrow 9 AM" -> now + 86400000L
                                    "In 24 Hours" -> now + 86400000L
                                    else -> 0L
                                }

                                viewModel.sendBroadcast(
                                    context = context,
                                    title = titleInput.trim(),
                                    description = descriptionInput.trim(),
                                    imageUrl = activeImage.trim(),
                                    category = selectedCategory,
                                    targetAudience = selectedAudience,
                                    actionButtonText = actionButtonTextInput.trim(),
                                    actionLinkUrl = actionLinkUrlInput.trim(),
                                    scheduledTime = scheduledTime
                                )

                                Toast.makeText(
                                    context,
                                    if (scheduledTime > now) "Broadcast Scheduled Successfully!" else "Broadcast Published Real-Time!",
                                    Toast.LENGTH_SHORT
                                ).show()

                                // Reset form inputs
                                titleInput = ""
                                descriptionInput = ""
                                customImageUrl = ""
                                selectedImagePreset = null
                                actionButtonTextInput = ""
                                actionLinkUrlInput = ""
                                scheduleOption = "Send Immediately"
                            } else {
                                Toast.makeText(context, "Please enter both Title and Description", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dispatch_broadcast_button")
                    ) {
                        Icon(if (scheduleOption == "Send Immediately") Icons.Default.Send else Icons.Default.ScheduleSend, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (scheduleOption == "Send Immediately") "Dispatch Real-Time Broadcast Now" else "Schedule Broadcast ($scheduleOption)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        // Broadcast History & Management Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Broadcast Management History", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ApplePrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("All", "Active", "Scheduled", "Archived").forEach { st ->
                        FilterChip(
                            selected = filterStatus == st,
                            onClick = { filterStatus = st },
                            label = { Text(st, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ApplePrimary,
                                selectedLabelColor = Color(0xFF0C0C0E),
                                containerColor = AppleSystemGray,
                                labelColor = ApplePrimary
                            )
                        )
                    }
                }
            }
        }

        // Broadcast List Items
        if (filteredBroadcasts.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AppleSurface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No $filterStatus broadcasts found.", fontSize = 13.sp, color = AppleSecondary)
                    }
                }
            }
        } else {
            items(filteredBroadcasts, key = { it.id }) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = AppleSurface),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, AppleBorderLight),
                    modifier = Modifier.fillMaxWidth().testTag("broadcast_management_item_${item.id}")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (item.imageUrl.isNotBlank()) {
                            AsyncImage(
                                model = item.imageUrl,
                                contentDescription = "Broadcast Image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(12.dp))
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = when (item.category) {
                                        "Promotion" -> Color(0xFF10B981)
                                        "Advertisement" -> Color(0xFF8B5CF6)
                                        "Important Update" -> Color(0xFFEF4444)
                                        else -> ApplePrimary
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(item.category, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                }

                                Surface(
                                    color = when (item.status) {
                                        "active" -> Color(0xFF10B981).copy(alpha = 0.15f)
                                        "scheduled" -> Color(0xFFF59E0B).copy(alpha = 0.15f)
                                        else -> AppleSecondary.copy(alpha = 0.15f)
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = item.status.uppercase(),
                                        color = when (item.status) {
                                            "active" -> Color(0xFF10B981)
                                            "scheduled" -> Color(0xFFF59E0B)
                                            else -> AppleSecondary
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Text("Audience: ${item.targetAudience}", fontSize = 11.sp, color = AppleSecondary)
                        }

                        Text(item.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ApplePrimary)
                        Text(item.description, fontSize = 13.sp, color = AppleTextPrimary, lineHeight = 18.sp)

                        if (item.actionButtonText.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Link, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(16.dp))
                                Text("CTA: '${item.actionButtonText}' -> ${item.actionLinkUrl}", fontSize = 12.sp, color = ApplePrimary, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        HorizontalDivider(color = AppleBorderLight.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("By: ${item.createdBy}", fontSize = 11.sp, color = AppleSecondary)

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (item.status == "scheduled") {
                                    Button(
                                        onClick = {
                                            viewModel.updateBroadcastStatus(item.id, "active")
                                            Toast.makeText(context, "Broadcast Published Now!", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Publish Now", fontSize = 11.sp)
                                    }
                                }

                                if (item.status == "active") {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.updateBroadcastStatus(item.id, "archived")
                                            Toast.makeText(context, "Broadcast Archived", Toast.LENGTH_SHORT).show()
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Archive", fontSize = 11.sp, color = AppleSecondary)
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        viewModel.deleteBroadcast(item.id)
                                        Toast.makeText(context, "Broadcast Deleted", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Broadcast", tint = ColorError, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RegistrationAlertsTab(viewModel: CampusFlowViewModel) {
    val notifications by viewModel.adminNotifications.collectAsState()
    val context = LocalContext.current

    val totalCount = notifications.size
    val googleCount = notifications.count { it.registrationMethod.equals("Google", ignoreCase = true) }
    val emailCount = notifications.count { it.registrationMethod.equals("Email", ignoreCase = true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Real-Time Registration Feed", color = ApplePrimary, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                Text("Firebase snapshot listener active • Auto-delivers on account creation", color = AppleSecondary, fontSize = 12.sp)
            }
            Surface(
                color = Color(0xFF34C759).copy(alpha = 0.15f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF34C759)))
                    Text("ONLINE LIVE", color = Color(0xFF34C759), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }

        // Summary metric cards
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isNarrow = maxWidth < 550.dp
            if (isNarrow) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnalyticsStatCard(
                            title = "Total Alerts",
                            value = totalCount.toString(),
                            subtitle = "Account events",
                            icon = Icons.Default.NotificationsActive,
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsStatCard(
                            title = "Google Sign-Ins",
                            value = googleCount.toString(),
                            subtitle = "OAuth signups",
                            icon = Icons.Default.GTranslate,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AnalyticsStatCard(
                        title = "Email Sign-Ups",
                        value = emailCount.toString(),
                        subtitle = "Password signups",
                        icon = Icons.Default.Email,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnalyticsStatCard(
                        title = "Total Alerts",
                        value = totalCount.toString(),
                        subtitle = "New account events",
                        icon = Icons.Default.NotificationsActive,
                        modifier = Modifier.weight(1f)
                    )
                    AnalyticsStatCard(
                        title = "Google Sign-Ins",
                        value = googleCount.toString(),
                        subtitle = "OAuth user signups",
                        icon = Icons.Default.GTranslate,
                        modifier = Modifier.weight(1f)
                    )
                    AnalyticsStatCard(
                        title = "Email Sign-Ups",
                        value = emailCount.toString(),
                        subtitle = "Password user signups",
                        icon = Icons.Default.Email,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        HorizontalDivider(color = AppleBorderLight)

        if (notifications.isEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AppleSurface),
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(32.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.NotificationsOff, contentDescription = null, tint = AppleSecondary, modifier = Modifier.size(48.dp))
                    Text("No Registration Alerts Yet", fontWeight = FontWeight.Bold, color = AppleTextPrimary, fontSize = 16.sp)
                    Text(
                        "When a student creates a brand-new account (via Email or Google), real-time notifications with UID, registration method, and timestamp will instantly trigger here.",
                        color = AppleSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                notifications.forEach { notif ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = AppleSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, AppleBorderLight, RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = Color(0xFF34C759).copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = notif.eventType,
                                            color = Color(0xFF34C759),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }

                                    Surface(
                                        color = ApplePrimary.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "Via ${notif.registrationMethod}",
                                            color = ApplePrimary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault()).format(Date(notif.timestamp)),
                                    fontSize = 11.sp,
                                    color = AppleSecondary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = notif.userName,
                                        fontWeight = FontWeight.Bold,
                                        color = AppleTextPrimary,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = notif.email,
                                        color = AppleSecondary,
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(
                                        color = AppleBackground,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.border(1.dp, AppleBorderLight, RoundedCornerShape(8.dp))
                                    ) {
                                        Text(
                                            text = "UID: ${notif.uid}",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            color = AppleTextSecondary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        viewModel.clearAdminNotification(notif.id)
                                        Toast.makeText(context, "Alert dismissed", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Dismiss", tint = Color(0xFF34C759))
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

// --- SUBSCRIPTIONS & REVENUE ADMIN TAB ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsAdminTab(viewModel: CampusFlowViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val plans by viewModel.subscriptionPlans.collectAsState()
    val coupons by viewModel.activeCoupons.collectAsState()
    val studentVerifications by viewModel.allStudentVerifications.collectAsState()
    val allInvoicesList by viewModel.allInvoices.collectAsState()
    val users by viewModel.adminUsers.collectAsState()
    val paymentConfig by viewModel.paymentGatewayConfig.collectAsState()

    val currencySymbol = paymentConfig?.currency?.ifBlank { "₹" } ?: "₹"

    // Real-Time Dynamic Analytics Calculated from Live Records
    val successfulInvoices = remember(allInvoicesList) {
        allInvoicesList.filter {
            it.status.equals("SUCCESS", ignoreCase = true) ||
            it.status.equals("PAID", ignoreCase = true) ||
            it.status.equals("COMPLETED", ignoreCase = true)
        }
    }

    val totalRevenueVal = remember(successfulInvoices) { successfulInvoices.sumOf { it.amount } }
    val formattedTotalRevenue = "$currencySymbol${String.format("%.2f", totalRevenueVal)}"

    val uniquePaidUsers = remember(successfulInvoices) {
        successfulInvoices.map { it.userEmail.lowercase().trim() }.filter { it.isNotBlank() }.distinct().size
    }

    val mrrVal = remember(successfulInvoices) {
        successfulInvoices.filter {
            !it.planName.contains("Yearly", ignoreCase = true) && !it.planName.contains("Lifetime", ignoreCase = true)
        }.sumOf { it.amount }
    }
    val formattedMrr = "$currencySymbol${String.format("%.2f", mrrVal)}"

    val totalUsersCount = users.size
    val conversionRateVal = if (totalUsersCount > 0) (uniquePaidUsers.toDouble() / totalUsersCount) * 100.0 else 0.0
    val formattedConversionRate = "${String.format("%.1f", conversionRateVal)}%"

    var subTabState by remember { mutableStateOf(0) } // 0 = Plans Config, 1 = Coupons Engine, 2 = Student Approvals

    var showAddPlanDialog by remember { mutableStateOf(false) }
    var editingPlan by remember { mutableStateOf<SubscriptionPlan?>(null) }
    var planIdState by remember { mutableStateOf("") }
    var planNameState by remember { mutableStateOf("") }
    var planDescState by remember { mutableStateOf("") }
    var planCurrencyState by remember { mutableStateOf("") }
    var planMonthlyPriceState by remember { mutableStateOf("") }
    var planYearlyPriceState by remember { mutableStateOf("") }
    var planTrialDaysState by remember { mutableStateOf("0") }
    var planBadgeTagState by remember { mutableStateOf("") }
    var planIsFeaturedState by remember { mutableStateOf(false) }
    var planIsStudentOnlyState by remember { mutableStateOf(false) }
    var planAiLimitState by remember { mutableStateOf("50") }
    var planStorageMbState by remember { mutableStateOf("5000") }
    var planDownloadLimitState by remember { mutableStateOf("25") }
    var planUploadMbState by remember { mutableStateOf("50") }
    var planDeviceLimitState by remember { mutableStateOf("2") }
    var planFeaturesState by remember { mutableStateOf(setOf("ai_planner", "ai_chat", "cloud_backup")) }
    var planIsActiveState by remember { mutableStateOf(true) }

    fun openCreatePlan() {
        editingPlan = null
        planIdState = ""
        planNameState = ""
        planDescState = ""
        planCurrencyState = try { java.util.Currency.getInstance(java.util.Locale.getDefault()).symbol } catch(e: Exception) { "₹" }
        planMonthlyPriceState = "239"
        planYearlyPriceState = "2390"
        planTrialDaysState = "0"
        planBadgeTagState = ""
        planIsFeaturedState = false
        planIsStudentOnlyState = false
        planAiLimitState = "50"
        planStorageMbState = "5000"
        planDownloadLimitState = "25"
        planUploadMbState = "50"
        planDeviceLimitState = "2"
        planFeaturesState = setOf("ai_planner", "ai_chat", "cloud_backup")
        planIsActiveState = true
        showAddPlanDialog = true
    }

    fun openEditPlan(plan: SubscriptionPlan) {
        editingPlan = plan
        planIdState = plan.id
        planNameState = plan.name
        planDescState = plan.description
        planCurrencyState = if (plan.currency.isBlank()) "₹" else plan.currency
        planMonthlyPriceState = if (plan.monthlyPrice % 1.0 == 0.0) plan.monthlyPrice.toInt().toString() else plan.monthlyPrice.toString()
        planYearlyPriceState = if (plan.yearlyPrice % 1.0 == 0.0) plan.yearlyPrice.toInt().toString() else plan.yearlyPrice.toString()
        planTrialDaysState = plan.trialDays.toString()
        planBadgeTagState = plan.badgeTag
        planIsFeaturedState = plan.isFeatured
        planIsStudentOnlyState = plan.isStudentOnly
        planAiLimitState = plan.aiDailyLimit.toString()
        planStorageMbState = plan.storageMbLimit.toString()
        planDownloadLimitState = plan.downloadDailyLimit.toString()
        planUploadMbState = plan.fileUploadMbLimit.toString()
        planDeviceLimitState = plan.deviceLimit.toString()
        val parsedFeatures = try {
            val jsonArr = org.json.JSONArray(plan.featuresJson)
            val set = mutableSetOf<String>()
            for (i in 0 until jsonArr.length()) {
                set.add(jsonArr.getString(i))
            }
            if (set.isEmpty()) setOf("ai_planner", "ai_chat", "cloud_backup") else set
        } catch(e: Exception) {
            setOf("ai_planner", "ai_chat", "cloud_backup")
        }
        planFeaturesState = parsedFeatures
        planIsActiveState = plan.isActive
        showAddPlanDialog = true
    }

    var showAddCouponDialog by remember { mutableStateOf(false) }
    var newCouponCode by remember { mutableStateOf("") }
    var newCouponDiscountPercent by remember { mutableStateOf("25") }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Revenue KPI Summary Cards - 100% Live Real-time Backend Data
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isNarrow = maxWidth < 550.dp
            if (isNarrow) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = AppleCardBg,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Total Revenue", fontSize = 10.sp, color = AppleSecondary)
                                Text(formattedTotalRevenue, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                                Text("${successfulInvoices.size} paid order(s)", fontSize = 9.sp, color = Color(0xFF34C759))
                            }
                        }

                        Surface(
                            color = AppleCardBg,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Monthly Recurring", fontSize = 10.sp, color = AppleSecondary)
                                Text(formattedMrr, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                                Text("$uniquePaidUsers Paid Member(s)", fontSize = 9.sp, color = AppleSecondary)
                            }
                        }
                    }

                    Surface(
                        color = AppleCardBg,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Conversion Rate", fontSize = 10.sp, color = AppleSecondary)
                            Text(formattedConversionRate, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF34C759))
                            Text("$uniquePaidUsers of $totalUsersCount user(s)", fontSize = 9.sp, color = AppleSecondary)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = AppleCardBg,
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Total Revenue", fontSize = 11.sp, color = AppleSecondary)
                            Text(formattedTotalRevenue, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                            Text("${successfulInvoices.size} successful transaction(s)", fontSize = 10.sp, color = Color(0xFF34C759))
                        }
                    }

                    Surface(
                        color = AppleCardBg,
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Monthly Recurring (MRR)", fontSize = 11.sp, color = AppleSecondary)
                            Text(formattedMrr, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                            Text("$uniquePaidUsers Active Paid Member(s)", fontSize = 10.sp, color = AppleSecondary)
                        }
                    }

                    Surface(
                        color = AppleCardBg,
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Conversion Rate", fontSize = 11.sp, color = AppleSecondary)
                            Text(formattedConversionRate, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF34C759))
                            Text("$uniquePaidUsers of $totalUsersCount registered user(s)", fontSize = 10.sp, color = AppleSecondary)
                        }
                    }
                }
            }
        }

        // Sub Tabs
        ScrollableTabRow(
            selectedTabIndex = subTabState,
            containerColor = AppleSurface,
            contentColor = ApplePrimary,
            edgePadding = 0.dp
        ) {
            Tab(selected = subTabState == 0, onClick = { subTabState = 0 }, text = { Text("Plans", fontSize = 11.sp) })
            Tab(selected = subTabState == 1, onClick = { subTabState = 1 }, text = { Text("Coupons", fontSize = 11.sp) })
            Tab(selected = subTabState == 2, onClick = { subTabState = 2 }, text = { Text("Approvals (${studentVerifications.size})", fontSize = 11.sp) })
            Tab(selected = subTabState == 3, onClick = { subTabState = 3 }, text = { Text("Directory", fontSize = 11.sp) })
            Tab(selected = subTabState == 4, onClick = { subTabState = 4 }, text = { Text("Payment Config", fontSize = 11.sp) })
        }

        when (subTabState) {
            0 -> {
                // Plans Manager
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Configured Subscription Plans (${plans.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AppleTextPrimary)
                    Button(
                        onClick = { openCreatePlan() },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add New Plan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    items(plans) { plan ->
                        Surface(
                            color = AppleCardBg,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(plan.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AppleTextPrimary)
                                        if (plan.badgeTag.isNotEmpty()) {
                                            Surface(
                                                color = ApplePrimary.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(plan.badgeTag, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = ApplePrimary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                    }
                                    Text("${plan.description} • AI: ${if (plan.aiDailyLimit == -1) "Unlimited" else "${plan.aiDailyLimit}/day"} • ${if (plan.trialDays > 0) "${plan.trialDays}d Trial" else "No Trial"}", fontSize = 11.sp, color = AppleSecondary)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    val curr = if (plan.currency.isBlank()) "₹" else plan.currency
                                    Text("${curr}${if (plan.monthlyPrice % 1.0 == 0.0) plan.monthlyPrice.toInt() else plan.monthlyPrice}/mo", fontWeight = FontWeight.Bold, color = ApplePrimary, fontSize = 13.sp)
                                    Text("${curr}${if (plan.yearlyPrice % 1.0 == 0.0) plan.yearlyPrice.toInt() else plan.yearlyPrice}/yr", fontSize = 11.sp, color = AppleSecondary)
                                }
                                IconButton(onClick = { openEditPlan(plan) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Plan", tint = ApplePrimary, modifier = Modifier.size(20.dp))
                                }
                                Switch(
                                    checked = plan.isActive,
                                    onCheckedChange = { active ->
                                        viewModel.adminCreateOrUpdatePlan(plan.copy(isActive = active))
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFF0C0C0E),
                                        checkedTrackColor = ApplePrimary,
                                        uncheckedThumbColor = AppleTertiary,
                                        uncheckedTrackColor = AppleSystemGray
                                    )
                                )
                                IconButton(onClick = { viewModel.adminDeletePlan(plan.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ColorError, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                // Coupon Engine
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Active Discount Coupons (${coupons.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AppleTextPrimary)
                    Button(
                        onClick = { showAddCouponDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Create Coupon", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    items(coupons) { cpn ->
                        Surface(
                            color = AppleCardBg,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("CODE: ${cpn.code}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                                    Text("Discount: ${if (cpn.discountPercent > 0) "${cpn.discountPercent}% OFF" else "$${cpn.flatDiscountAmount} OFF"} • Used ${cpn.usedCount}/${cpn.maxUsageLimit} times", fontSize = 12.sp, color = AppleSecondary)
                                }
                                Surface(
                                    color = if (cpn.isActive) Color(0xFF34C759).copy(alpha = 0.2f) else ColorError.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        if (cpn.isActive) "ACTIVE" else "EXPIRED",
                                        color = if (cpn.isActive) Color(0xFF34C759) else ColorError,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                // Student Verifications Queue
                Text("Pending Student Verification Claims", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AppleTextPrimary)

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    items(studentVerifications) { verif ->
                        Surface(
                            color = AppleCardBg,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(verif.studentEmail, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AppleTextPrimary)
                                    Text("${verif.collegeName} • Document: ${verif.documentUri}", fontSize = 12.sp, color = AppleSecondary)
                                }
                                Surface(
                                    color = Color(0xFF34C759).copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        "VERIFIED",
                                        color = Color(0xFF34C759),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            3 -> {
                // Subscribers Directory
                val currentSub by viewModel.currentUserSubscription.collectAsState()
                var filterStatus by remember { mutableStateOf("ALL") }
                var searchQuery by remember { mutableStateOf("") }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Subscriber Management & Audit Log", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AppleTextPrimary)
                        Button(
                            onClick = {
                                Toast.makeText(context, "Exporting Subscriber Directory CSV...", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AppleSystemGray, contentColor = AppleTextPrimary),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AppleBorderGlass)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = ApplePrimary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export CSV", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search by email...", color = AppleTextSecondary, fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AppleSecondary, modifier = Modifier.size(18.dp)) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ApplePrimary,
                                unfocusedBorderColor = AppleBorderLight,
                                focusedTextColor = AppleTextPrimary,
                                unfocusedTextColor = AppleTextPrimary,
                                focusedContainerColor = AppleSurface,
                                unfocusedContainerColor = AppleSurface
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )

                        listOf("ALL", "ACTIVE", "TRIAL", "EXPIRED").forEach { st ->
                            FilterChip(
                                selected = filterStatus == st,
                                onClick = { filterStatus = st },
                                label = { Text(st, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ApplePrimary,
                                    selectedLabelColor = Color(0xFF0C0C0E),
                                    containerColor = AppleSurface,
                                    labelColor = AppleTextSecondary
                                )
                            )
                        }
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 32.dp)
                    ) {
                        item {
                            val sub = currentSub
                            val userEmail = viewModel.currentUser.collectAsState().value ?: "student@university.edu"
                            Surface(
                                color = AppleCardBg,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, AppleBorderGlass),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(userEmail, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AppleTextPrimary)
                                            Text("Plan: ${sub?.planName ?: "Free Tier"}", fontSize = 12.sp, color = AppleSecondary)
                                        }
                                        Surface(
                                            color = when (sub?.status) {
                                                "ACTIVE" -> Color(0xFF34C759).copy(alpha = 0.2f)
                                                "TRIAL" -> Color(0xFF007AFF).copy(alpha = 0.2f)
                                                else -> ColorError.copy(alpha = 0.2f)
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = sub?.status ?: "FREE",
                                                color = when (sub?.status) {
                                                    "ACTIVE" -> Color(0xFF34C759)
                                                    "TRIAL" -> Color(0xFF007AFF)
                                                    else -> ColorError
                                                },
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Billing: ${sub?.billingCycle ?: "N/A"}", fontSize = 11.sp, color = AppleTextTertiary)
                                        Text("Method: ${sub?.paymentMethod ?: "Promo (₹0)"}", fontSize = 11.sp, color = AppleTextTertiary)
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    viewModel.activateFreeTrial(60)
                                                }
                                                Toast.makeText(context, "Granted 60-Day Free Trial to $userEmail", Toast.LENGTH_SHORT).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = AppleSystemGray, contentColor = AppleTextPrimary),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, AppleBorderGlass),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Grant Free Trial (+60d)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }

                                        Button(
                                            onClick = {
                                                viewModel.resumeUserSubscription()
                                                Toast.makeText(context, "Activated subscription for $userEmail", Toast.LENGTH_SHORT).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34C759).copy(alpha = 0.2f), contentColor = Color(0xFF34C759)),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Activate Plan", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            4 -> {
                val payConfig by viewModel.paymentGatewayConfig.collectAsState()
                val allInvoicesList by viewModel.allInvoices.collectAsState()
                val activeConfig = payConfig ?: PaymentGatewayConfig()

                var providerInput by remember(activeConfig.provider) { mutableStateOf(activeConfig.provider) }
                var merchantIdInput by remember(activeConfig.merchantId) { mutableStateOf(activeConfig.merchantId) }
                var merchantNameInput by remember(activeConfig.merchantName) { mutableStateOf(activeConfig.merchantName) }
                var upiVpaInput by remember(activeConfig.upiVpa) { mutableStateOf(activeConfig.upiVpa) }
                var apiKeyIdInput by remember(activeConfig.apiKeyId) { mutableStateOf(activeConfig.apiKeyId) }
                var apiSecretKeyInput by remember(activeConfig.apiSecretKey) { mutableStateOf(activeConfig.apiSecretKey) }
                var webhookSecretInput by remember(activeConfig.webhookSecret) { mutableStateOf(activeConfig.webhookSecret) }
                var bankNameInput by remember(activeConfig.bankName) { mutableStateOf(activeConfig.bankName) }
                var bankAccountNoInput by remember(activeConfig.bankAccountNo) { mutableStateOf(activeConfig.bankAccountNo) }
                var bankIfscInput by remember(activeConfig.bankIfsc) { mutableStateOf(activeConfig.bankIfsc) }
                var currencyInput by remember(activeConfig.currency) { mutableStateOf(activeConfig.currency) }

                var isUpiEnabledState by remember(activeConfig.isUpiEnabled) { mutableStateOf(activeConfig.isUpiEnabled) }
                var isGPayEnabledState by remember(activeConfig.isGooglePayEnabled) { mutableStateOf(activeConfig.isGooglePayEnabled) }
                var isPhonePeEnabledState by remember(activeConfig.isPhonePeEnabled) { mutableStateOf(activeConfig.isPhonePeEnabled) }
                var isPaytmEnabledState by remember(activeConfig.isPaytmEnabled) { mutableStateOf(activeConfig.isPaytmEnabled) }
                var isCardsEnabledState by remember(activeConfig.isCardsEnabled) { mutableStateOf(activeConfig.isCardsEnabled) }
                var isNetBankingEnabledState by remember(activeConfig.isNetBankingEnabled) { mutableStateOf(activeConfig.isNetBankingEnabled) }

                var refundDialogInvoiceId by remember { mutableStateOf<String?>(null) }
                var refundReasonInput by remember { mutableStateOf("") }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    item {
                        Surface(
                            color = AppleCardBg,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, AppleBorderGlass),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.Settings, contentDescription = null, tint = ApplePrimary)
                                    Text("Gateway Credentials & Merchant Config", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AppleTextPrimary)
                                }
                                Text("Changes made here sync immediately to all users without app update", fontSize = 11.sp, color = AppleSecondary)

                                OutlinedTextField(value = providerInput, onValueChange = { providerInput = it }, label = { Text("Payment Gateway Provider (e.g. Custom / Direct / Gateway)") }, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(value = merchantIdInput, onValueChange = { merchantIdInput = it }, label = { Text("Merchant ID (MID)") }, modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = currencyInput, onValueChange = { currencyInput = it }, label = { Text("Currency (₹)") }, modifier = Modifier.weight(0.5f))
                                }
                                OutlinedTextField(value = merchantNameInput, onValueChange = { merchantNameInput = it }, label = { Text("Merchant Business Name") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = upiVpaInput, onValueChange = { upiVpaInput = it }, label = { Text("UPI VPA (e.g. merchant@upi)") }, modifier = Modifier.fillMaxWidth())

                                HorizontalDivider(color = AppleBorderLight)
                                Text("API Keys & Webhooks", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ApplePrimary)
                                OutlinedTextField(value = apiKeyIdInput, onValueChange = { apiKeyIdInput = it }, label = { Text("API Key ID") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = apiSecretKeyInput, onValueChange = { apiSecretKeyInput = it }, label = { Text("API Secret Key") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = webhookSecretInput, onValueChange = { webhookSecretInput = it }, label = { Text("Webhook Secret") }, modifier = Modifier.fillMaxWidth())

                                HorizontalDivider(color = AppleBorderLight)
                                Text("Settlement Bank Account Details", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ApplePrimary)
                                OutlinedTextField(value = bankNameInput, onValueChange = { bankNameInput = it }, label = { Text("Bank Name") }, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(value = bankAccountNoInput, onValueChange = { bankAccountNoInput = it }, label = { Text("Account No") }, modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = bankIfscInput, onValueChange = { bankIfscInput = it }, label = { Text("IFSC Code") }, modifier = Modifier.weight(1f))
                                }

                                HorizontalDivider(color = AppleBorderLight)
                                Text("Enable / Disable Payment Methods", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ApplePrimary)
                                
                                val toggleList = listOf(
                                    ("UPI General" to isUpiEnabledState) to { v: Boolean -> isUpiEnabledState = v },
                                    ("Google Pay" to isGPayEnabledState) to { v: Boolean -> isGPayEnabledState = v },
                                    ("PhonePe" to isPhonePeEnabledState) to { v: Boolean -> isPhonePeEnabledState = v },
                                    ("Paytm" to isPaytmEnabledState) to { v: Boolean -> isPaytmEnabledState = v },
                                    ("Credit / Debit Cards" to isCardsEnabledState) to { v: Boolean -> isCardsEnabledState = v },
                                    ("Net Banking" to isNetBankingEnabledState) to { v: Boolean -> isNetBankingEnabledState = v }
                                )

                                toggleList.forEach { (pair, setter) ->
                                    val (name, enabled) = pair
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(name, fontSize = 13.sp, color = AppleTextPrimary)
                                        Switch(
                                            checked = enabled,
                                            onCheckedChange = setter,
                                            colors = SwitchDefaults.colors(checkedThumbColor = ApplePrimary)
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        val updatedConfig = PaymentGatewayConfig(
                                            id = "primary_config",
                                            provider = providerInput,
                                            merchantId = merchantIdInput,
                                            merchantName = merchantNameInput,
                                            upiVpa = upiVpaInput,
                                            apiKeyId = apiKeyIdInput,
                                            apiSecretKey = apiSecretKeyInput,
                                            webhookSecret = webhookSecretInput,
                                            bankName = bankNameInput,
                                            bankAccountNo = bankAccountNoInput,
                                            bankIfsc = bankIfscInput,
                                            currency = currencyInput,
                                            isUpiEnabled = isUpiEnabledState,
                                            isGooglePayEnabled = isGPayEnabledState,
                                            isPhonePeEnabled = isPhonePeEnabledState,
                                            isPaytmEnabled = isPaytmEnabledState,
                                            isCardsEnabled = isCardsEnabledState,
                                            isNetBankingEnabled = isNetBankingEnabledState,
                                            updatedAt = System.currentTimeMillis()
                                        )
                                        viewModel.adminSavePaymentGatewayConfig(updatedConfig)
                                        Toast.makeText(context, "Payment Gateway configuration saved & synced!", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth().testTag("save_payment_config_button")
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save Payment Gateway Configuration", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Real-Time Transaction Ledger (${allInvoicesList.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AppleTextPrimary)
                            Button(
                                onClick = {
                                    val csvContent = StringBuilder("InvoiceID,UserEmail,PlanName,Amount,Currency,Status,PaymentMethod,TransactionRef,Date\n")
                                    allInvoicesList.forEach { inv ->
                                        csvContent.append("${inv.invoiceId},${inv.userEmail},\"${inv.planName}\",${inv.amount},${inv.currency},${inv.status},\"${inv.paymentMethod}\",${inv.transactionRef},${inv.timestamp}\n")
                                    }
                                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    val clip = android.content.ClipData.newPlainText("Transaction CSV", csvContent.toString())
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, "Transaction ledger CSV copied to clipboard!", Toast.LENGTH_LONG).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AppleSurface, contentColor = ApplePrimary),
                                border = BorderStroke(1.dp, AppleBorderLight)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Export History", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    items(allInvoicesList) { inv ->
                        Surface(
                            color = AppleCardBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AppleBorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(inv.invoiceId, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ApplePrimary)
                                    Surface(
                                        color = if (inv.status == "SUCCESS") Color(0xFF34C759).copy(alpha = 0.2f) else MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(inv.status, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (inv.status == "SUCCESS") Color(0xFF34C759) else MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                                Text("User: ${inv.userEmail}", fontSize = 12.sp, color = AppleTextPrimary)
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("${inv.planName} (${inv.paymentMethod})", fontSize = 11.sp, color = AppleSecondary)
                                    Text("${inv.currency}${String.format("%.2f", inv.amount)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AppleTextPrimary)
                                }
                                if (inv.transactionRef.isNotBlank()) {
                                    Text("Ref/UTR: ${inv.transactionRef}", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = ApplePrimary)
                                }
                                if (inv.refundReason.isNotBlank()) {
                                    Text("Refund Reason: ${inv.refundReason}", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                                }

                                if (inv.status == "PENDING") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.rejectPendingPayment(inv.invoiceId)
                                                Toast.makeText(context, "Payment rejected", Toast.LENGTH_SHORT).show()
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                                        ) {
                                            Text("Reject Payment", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = {
                                                viewModel.approvePendingPayment(inv.invoiceId)
                                                Toast.makeText(context, "Payment approved & membership activated!", Toast.LENGTH_SHORT).show()
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34C759), contentColor = Color.White)
                                        ) {
                                            Text("Approve Payment", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else if (inv.status == "SUCCESS") {
                                    OutlinedButton(
                                        onClick = { refundDialogInvoiceId = inv.invoiceId },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Text("Issue Refund", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                if (refundDialogInvoiceId != null) {
                    val targetInvId = refundDialogInvoiceId!!
                    AlertDialog(
                        onDismissRequest = { refundDialogInvoiceId = null },
                        title = { Text("Issue Refund for $targetInvId", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Please enter the reason for issuing this refund:", fontSize = 12.sp)
                                OutlinedTextField(
                                    value = refundReasonInput,
                                    onValueChange = { refundReasonInput = it },
                                    placeholder = { Text("e.g. Duplicate payment / Student request") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    viewModel.adminIssueRefund(targetInvId, refundReasonInput)
                                    Toast.makeText(context, "Refund processed for $targetInvId", Toast.LENGTH_SHORT).show()
                                    refundDialogInvoiceId = null
                                    refundReasonInput = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.White)
                            ) {
                                Text("Confirm Refund", fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { refundDialogInvoiceId = null }) { Text("Cancel") }
                        }
                    )
                }
            }
        }
    }

    // Add / Edit Plan Modal
    if (showAddPlanDialog) {
        AlertDialog(
            onDismissRequest = { showAddPlanDialog = false },
            title = {
                Text(
                    if (editingPlan != null) "Edit Subscription Plan" else "Create Subscription Plan",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppleTextPrimary
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (editingPlan == null) {
                        OutlinedTextField(
                            value = planIdState,
                            onValueChange = { planIdState = it.lowercase().replace(" ", "_") },
                            label = { Text("Plan Unique ID (e.g. pro_tier)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = planNameState,
                        onValueChange = { planNameState = it },
                        label = { Text("Plan Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = planDescState,
                        onValueChange = { planDescState = it },
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = planCurrencyState,
                            onValueChange = { planCurrencyState = it },
                            label = { Text("Currency (e.g. ₹, $)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = planMonthlyPriceState,
                            onValueChange = { planMonthlyPriceState = it },
                            label = { Text("Monthly Price") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = planYearlyPriceState,
                            onValueChange = { planYearlyPriceState = it },
                            label = { Text("Yearly Price") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Currency shortcuts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Quick Currency:", fontSize = 11.sp, color = AppleSecondary)
                        listOf("₹", "$", "€", "£", "INR", "USD").forEach { curr ->
                            Surface(
                                color = if (planCurrencyState == curr) ApplePrimary else AppleCardBg,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, AppleBorderLight),
                                modifier = Modifier.clickable { planCurrencyState = curr }
                            ) {
                                Text(
                                    curr,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (planCurrencyState == curr) Color(0xFF0C0C0E) else AppleTextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = planTrialDaysState,
                            onValueChange = { planTrialDaysState = it },
                            label = { Text("Trial Days (Duration)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = planBadgeTagState,
                            onValueChange = { planBadgeTagState = it },
                            label = { Text("Badge Tag (e.g. Popular)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Featured Card", fontSize = 12.sp, color = AppleTextPrimary)
                        Switch(
                            checked = planIsFeaturedState,
                            onCheckedChange = { planIsFeaturedState = it }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Student Only Plan", fontSize = 12.sp, color = AppleTextPrimary)
                        Switch(
                            checked = planIsStudentOnlyState,
                            onCheckedChange = { planIsStudentOnlyState = it }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Plan Enabled/Active", fontSize = 12.sp, color = AppleTextPrimary)
                        Switch(
                            checked = planIsActiveState,
                            onCheckedChange = { planIsActiveState = it }
                        )
                    }

                    Text("Quotas & Resource Limits", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = planAiLimitState,
                            onValueChange = { planAiLimitState = it },
                            label = { Text("Daily AI (-1 = ∞)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = planStorageMbState,
                            onValueChange = { planStorageMbState = it },
                            label = { Text("Storage (MB)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = planDownloadLimitState,
                            onValueChange = { planDownloadLimitState = it },
                            label = { Text("Downloads (-1 = ∞)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = planDeviceLimitState,
                            onValueChange = { planDeviceLimitState = it },
                            label = { Text("Max Devices") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Features Included:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppleSecondary)
                    
                    val availableFeatures = listOf(
                        "ai_planner" to "AI Planner",
                        "ai_chat" to "AI Tutor",
                        "cloud_backup" to "Cloud Sync",
                        "resume_builder" to "Resume Builder",
                        "internship_portal" to "Internship Portal",
                        "exam_alarm" to "Exam Alarms",
                        "offline_export" to "Offline Export",
                        "priority_support" to "Priority Support"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        availableFeatures.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { (key, label) ->
                                    val isSelected = planFeaturesState.contains(key)
                                    Surface(
                                        color = if (isSelected) ApplePrimary.copy(alpha = 0.2f) else AppleCardBg,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, if (isSelected) ApplePrimary else AppleBorderLight),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                planFeaturesState = if (isSelected) {
                                                    planFeaturesState - key
                                                } else {
                                                    planFeaturesState + key
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.Add,
                                                contentDescription = null,
                                                tint = if (isSelected) ApplePrimary else AppleSecondary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(label, fontSize = 11.sp, color = if (isSelected) ApplePrimary else AppleTextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = if (editingPlan != null) editingPlan!!.id else (if (planIdState.isNotBlank()) planIdState else planNameState.lowercase().replace(" ", "_"))
                        val jsonArr = org.json.JSONArray()
                        planFeaturesState.forEach { jsonArr.put(it) }
                        val jsonFeatures = jsonArr.toString()
                        val planToSave = SubscriptionPlan(
                            id = id,
                            name = planNameState.ifBlank { "New Plan" },
                            description = planDescState,
                            monthlyPrice = planMonthlyPriceState.toDoubleOrNull() ?: 0.0,
                            yearlyPrice = planYearlyPriceState.toDoubleOrNull() ?: 0.0,
                            currency = planCurrencyState.ifBlank { "₹" },
                            isFeatured = planIsFeaturedState,
                            badgeTag = planBadgeTagState,
                            isStudentOnly = planIsStudentOnlyState,
                            trialDays = planTrialDaysState.toIntOrNull() ?: 0,
                            aiDailyLimit = planAiLimitState.toIntOrNull() ?: 50,
                            storageMbLimit = planStorageMbState.toIntOrNull() ?: 5000,
                            downloadDailyLimit = planDownloadLimitState.toIntOrNull() ?: 25,
                            fileUploadMbLimit = planUploadMbState.toIntOrNull() ?: 50,
                            deviceLimit = planDeviceLimitState.toIntOrNull() ?: 2,
                            featuresJson = jsonFeatures,
                            isActive = planIsActiveState
                        )
                        viewModel.adminCreateOrUpdatePlan(planToSave)
                        showAddPlanDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E))
                ) {
                    Text(if (editingPlan != null) "Update Plan" else "Save Plan", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPlanDialog = false }) { Text("Cancel") }
            },
            containerColor = AppleCardBg
        )
    }

    // Add Coupon Modal
    if (showAddCouponDialog) {
        AlertDialog(
            onDismissRequest = { showAddCouponDialog = false },
            title = { Text("Create Promotional Coupon", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newCouponCode, onValueChange = { newCouponCode = it.uppercase() }, label = { Text("Coupon Code (e.g. FALL2026)") }, singleLine = true)
                    OutlinedTextField(value = newCouponDiscountPercent, onValueChange = { newCouponDiscountPercent = it }, label = { Text("Discount Percentage (%)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val disc = newCouponDiscountPercent.toIntOrNull() ?: 25
                        if (newCouponCode.isNotBlank()) {
                            viewModel.adminCreateCoupon(Coupon(code = newCouponCode, discountPercent = disc, isActive = true))
                        }
                        showAddCouponDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E))
                ) {
                    Text("Create Coupon", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCouponDialog = false }) { Text("Cancel") }
            },
            containerColor = AppleCardBg
        )
    }
}

// ======================================================================================
// --- MODULE 9: ADMIN UNIVERSAL APK DISTRIBUTION & REAL-TIME RELEASES ENGINE ------------
// ======================================================================================

@Composable
fun UniversalApkDistributionTab(viewModel: CampusFlowViewModel) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val latestRelease by viewModel.latestAppRelease.collectAsState()
    val isChecking by viewModel.isCheckingForUpdates.collectAsState()
    val apkDownloadUrl by viewModel.apkDownloadUrl.collectAsState()
    val websiteDownloadUrl by viewModel.websiteDownloadUrl.collectAsState()

    var versionNameInput by remember { mutableStateOf(latestRelease?.versionName ?: "1.2.0") }
    var versionCodeInput by remember { mutableStateOf((latestRelease?.versionCode ?: 1).plus(1).toString()) }
    var titleInput by remember { mutableStateOf(latestRelease?.title ?: "CampusFlow Major Feature & Polish Update") }
    var releaseNotesInput by remember {
        mutableStateOf(
            latestRelease?.releaseNotes.takeIf { !it.isNullOrBlank() }
                ?: "• Added real-time schedule synchronization\n• Improved app startup and smooth navigation\n• Enhanced AI Smart Scan performance\n• Bug fixes and battery life improvements"
        )
    }
    var apkUrlInput by remember { mutableStateOf(latestRelease?.apkUrl.takeIf { !it.isNullOrBlank() } ?: apkDownloadUrl) }
    var fileSizeBytesInput by remember { mutableStateOf((latestRelease?.fileSizeBytes ?: 18_450_000L).toString()) }
    var isMandatoryInput by remember { mutableStateOf(latestRelease?.isMandatory ?: false) }
    var sendBroadcastAlertInput by remember { mutableStateOf(true) }
    var isPublishing by remember { mutableStateOf(false) }
    var selectedApkFileName by remember { mutableStateOf<String?>(null) }

    // APK File Picker Launcher for Unlimited Admin Upload Capability
    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            try {
                var name = "CampusFlow_v${versionNameInput.trim().removePrefix("v")}.apk"
                var size = 0L
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx != -1) name = cursor.getString(nameIdx) ?: name
                        if (sizeIdx != -1) size = cursor.getLong(sizeIdx)
                    }
                }
                if (size <= 0L) {
                    val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    size = pfd?.statSize ?: 18_450_000L
                    pfd?.close()
                }
                selectedApkFileName = name
                fileSizeBytesInput = size.toString()
                Toast.makeText(context, "Selected APK: $name (${String.format(Locale.US, "%.1f", size / (1024.0 * 1024.0))} MB)", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Could not inspect selected file: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("universal_apk_distribution_hub"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // --- Admin Security Banner ---
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier.fillMaxWidth().testTag("apk_admin_security_header")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ApplePrimary.copy(alpha = 0.15f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(26.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("UNIVERSAL APK DISTRIBUTION HUB", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = ApplePrimary)
                            Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFF34C759).copy(alpha = 0.2f)) {
                                Text("ADMIN MASTER", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF34C759), modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                            }
                        }
                        Text(
                            "Distribute real-time Android APK updates to all universal users. Changes sync instantly across all user devices.",
                            fontSize = 12.sp,
                            color = AppleSecondary
                        )
                    }
                }
            }
        }

        // --- Current Live Universal Release Status Card ---
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier.fillMaxWidth().testTag("active_apk_release_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                            Text("Active Universal Release Status", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                        }

                        Button(
                            onClick = {
                                viewModel.checkForUpdates(forceRefresh = true) { isAvail, rel ->
                                    Toast.makeText(context, if (rel != null) "Universal release v${rel.versionName} is live!" else "No universal release found.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AppleSystemGray, contentColor = AppleTextPrimary),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            enabled = !isChecking
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = ApplePrimary)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sync Check", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    val release = latestRelease
                    if (release != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.04f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(release.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AppleTextPrimary)
                                        Text("Version: v${release.versionName} (Build ${release.versionCode})", fontSize = 12.sp, color = AppleSecondary)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF34C759).copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            "LIVE UNIVERSAL",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF34C759),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                if (release.releaseNotes.isNotBlank()) {
                                    Text(
                                        "Release Notes:\n${release.releaseNotes}",
                                        fontSize = 12.sp,
                                        color = AppleSecondary,
                                        lineHeight = 16.sp
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val sizeMb = if (release.fileSizeBytes > 0) String.format(Locale.US, "%.1f MB", release.fileSizeBytes / (1024.0 * 1024.0)) else "18.5 MB"
                                    val dateStr = if (release.publishedAt > 0) SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()).format(Date(release.publishedAt)) else "Recent"
                                    Text("Size: $sizeMb • Published: $dateStr", fontSize = 11.sp, color = AppleSecondary)

                                    if (release.isMandatory) {
                                        Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFFF9500).copy(alpha = 0.2f)) {
                                            Text("MANDATORY", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF9500), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }

                                HorizontalDivider(color = AppleBorderLight, modifier = Modifier.padding(vertical = 4.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(release.apkUrl))
                                            Toast.makeText(context, "APK URL copied to clipboard!", Toast.LENGTH_SHORT).show()
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Copy APK URL", fontSize = 11.sp)
                                    }

                                    Button(
                                        onClick = { viewModel.openDownloadPageInBrowser(context) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Test Download", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.04f),
                            modifier = Modifier.fillMaxWidth().padding(8.dp)
                        ) {
                            Text(
                                "No universal APK release published yet. Use the form below to publish your first release.",
                                fontSize = 12.sp,
                                color = AppleSecondary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // --- Publish New Universal APK Release Form ---
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier.fillMaxWidth().testTag("publish_universal_apk_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AddCircle, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                        Text("Publish New Universal APK Release", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                    }
                    Text("Admin has unlimited upload capacity and storage capabilities. Normal users will see a clean 'Update Available' prompt.", fontSize = 12.sp, color = AppleSecondary)

                    // Pick File from Device Button
                    OutlinedButton(
                        onClick = { apkPickerLauncher.launch("application/vnd.android.package-archive") },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("apk_file_picker_button")
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (selectedApkFileName != null) "Selected: $selectedApkFileName" else "Select .APK File from Device (Unlimited Size)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = ApplePrimary
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = versionNameInput,
                            onValueChange = { versionNameInput = it },
                            label = { Text("Version Name *") },
                            placeholder = { Text("e.g. 1.2.0") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("apk_version_name_input")
                        )

                        OutlinedTextField(
                            value = versionCodeInput,
                            onValueChange = { versionCodeInput = it },
                            label = { Text("Build Code *") },
                            placeholder = { Text("e.g. 2") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("apk_version_code_input")
                        )
                    }

                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Release Title *") },
                        placeholder = { Text("e.g. CampusFlow Feature & Performance Update") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("apk_release_title_input")
                    )

                    OutlinedTextField(
                        value = apkUrlInput,
                        onValueChange = { apkUrlInput = it },
                        label = { Text("Direct HTTPS APK Hosting URL *") },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("apk_url_input")
                    )

                    OutlinedTextField(
                        value = releaseNotesInput,
                        onValueChange = { releaseNotesInput = it },
                        label = { Text("What's New / Release Notes") },
                        placeholder = { Text("List new features, fixes, and improvements...") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("apk_release_notes_input")
                    )

                    // Mandatory Update Switch
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.04f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Mandatory Update", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AppleTextPrimary)
                                Text("Require users to update before accessing the app", fontSize = 11.sp, color = AppleSecondary)
                            }
                            Switch(
                                checked = isMandatoryInput,
                                onCheckedChange = { isMandatoryInput = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0C0C0E), checkedTrackColor = ApplePrimary)
                            )
                        }
                    }

                    // Push Broadcast Alert Switch
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.04f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Real-Time Push & Floating Pop-Up Alert", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AppleTextPrimary)
                                Text("Instantly notify all users that a new version is ready", fontSize = 11.sp, color = AppleSecondary)
                            }
                            Switch(
                                checked = sendBroadcastAlertInput,
                                onCheckedChange = { sendBroadcastAlertInput = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0C0C0E), checkedTrackColor = ApplePrimary)
                            )
                        }
                    }

                    // Publish Button
                    Button(
                        onClick = {
                            val vCode = versionCodeInput.toIntOrNull() ?: 1
                            val sizeBytes = fileSizeBytesInput.toLongOrNull() ?: 18_450_000L
                            if (versionNameInput.isBlank()) {
                                Toast.makeText(context, "Please enter a version name (e.g. 1.2.0)", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (apkUrlInput.isBlank() || !apkUrlInput.startsWith("http")) {
                                Toast.makeText(context, "Please enter a valid HTTPS APK URL", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isPublishing = true
                            viewModel.publishUniversalApkRelease(
                                versionCode = vCode,
                                versionName = versionNameInput,
                                title = titleInput,
                                releaseNotes = releaseNotesInput,
                                apkUrl = apkUrlInput,
                                fileSizeBytes = sizeBytes,
                                isMandatory = isMandatoryInput,
                                sendBroadcastAlert = sendBroadcastAlertInput
                            ) { success, msg ->
                                isPublishing = false
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !isPublishing,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("publish_universal_apk_button")
                    ) {
                        if (isPublishing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF0C0C0E))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Publishing Real-Time Release...", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        } else {
                            Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Dispatch Universal APK Release to All Users", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // --- All-in-One Universal Distribution Links Config ---
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier.fillMaxWidth().testTag("universal_links_config_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(20.dp))
                        Text("Universal Portal & Web Hosting Settings", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ApplePrimary)
                    }

                    var tempWeb by remember { mutableStateOf(websiteDownloadUrl) }
                    var tempApk by remember { mutableStateOf(apkDownloadUrl) }

                    OutlinedTextField(
                        value = tempWeb,
                        onValueChange = { tempWeb = it },
                        label = { Text("Official Web Portal URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = tempApk,
                        onValueChange = { tempApk = it },
                        label = { Text("Default Direct APK Download URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.resetShareUrlToDefault()
                                tempWeb = viewModel.websiteDownloadUrl.value
                                tempApk = viewModel.apkDownloadUrl.value
                                Toast.makeText(context, "Reset to official default URLs", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Reset Defaults", fontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                viewModel.updateDownloadUrls(tempWeb, tempApk)
                                Toast.makeText(context, "Universal portal links saved!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Portal Links", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

