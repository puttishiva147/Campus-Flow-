package com.example.ui.screens

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Email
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.GmailMessageDetails
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampusMailScreen(
    viewModel: CampusFlowViewModel,
    modifier: Modifier = Modifier
) {
    val accessToken by viewModel.gmailAccessToken.collectAsState()
    val gmailEmail by viewModel.gmailEmail.collectAsState()
    val messages by viewModel.gmailMessages.collectAsState()
    val isLoading by viewModel.isGmailLoading.collectAsState()
    val error by viewModel.gmailError.collectAsState()
    val selectedLabel by viewModel.gmailSelectedLabel.collectAsState()
    val searchQuery by viewModel.gmailSearchQuery.collectAsState()

    var showOAuthDialog by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<GmailMessageDetails?>(null) }
    var showComposeDialog by remember { mutableStateOf(false) }
    
    // Compose fields
    var composeTo by remember { mutableStateOf("") }
    var composeSubject by remember { mutableStateOf("") }
    var composeBody by remember { mutableStateOf("") }
    var replyToId by remember { mutableStateOf<String?>(null) }
    var replyReferences by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Automatically trigger messages fetch if authenticated
    LaunchedEffect(accessToken) {
        if (accessToken != null) {
            viewModel.fetchGmailMessages()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppleBackground)
    ) {
        if (accessToken == null) {
            // Unauthenticated State: Clean Apple Onboarding Layout
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(ApplePrimary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudQueue,
                        contentDescription = "Inbox Icon",
                        tint = ApplePrimary,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Campus Mail Center",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ApplePrimary,
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Securely integrate your university Gmail account to read and reply to bulletins, assignments notifications, and professor queries direct from CampusFlow.",
                    fontSize = 14.sp,
                    color = AppleSecondary,
                    fontWeight = FontWeight.Medium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(32.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                    shape = RoundedCornerShape(18.dp),
                    border = CardDefaults.outlinedCardBorder().copy(brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(18.dp))
                            Text("Standard Google OAuth 2.0 Only", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ApplePrimary)
                        }
                        Text(
                            text = "CampusFlow never views or stores your password. Authorization happens strictly inside a secure Google login container, granting modify access to sync inbox details safely.",
                            fontSize = 12.sp,
                            color = AppleSecondary,
                            lineHeight = 16.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                Button(
                    onClick = { showOAuthDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApplePrimary,
                        contentColor = Color(0xFF0C0C0E)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("connect_gmail_button")
                ) {
                    Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color(0xFF0C0C0E), modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Connect Google Inbox", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF0C0C0E))
                }
            }
        } else {
            // Authenticated Dashboard Layout
            Column(modifier = Modifier.fillMaxSize()) {
                // Folder / Labels pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf("INBOX" to Icons.Default.Inbox, "SENT" to Icons.Default.Send, "TRASH" to Icons.Default.Delete).forEach { (label, icon) ->
                        val isSelected = selectedLabel == label
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) ApplePrimary else AppleCardBg)
                                .border(1.dp, if (isSelected) Color.Transparent else AppleBorderLight, RoundedCornerShape(20.dp))
                                .clickable { viewModel.setGmailLabel(label) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isSelected) Color(0xFF0C0C0E) else AppleSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = label,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (isSelected) Color(0xFF0C0C0E) else ApplePrimary
                                )
                            }
                        }
                    }
                }

                // Search Bar
                var localSearchText by remember { mutableStateOf(searchQuery) }
                OutlinedTextField(
                    value = localSearchText,
                    onValueChange = {
                        localSearchText = it
                        viewModel.setGmailSearchQuery(it)
                    },
                    placeholder = { Text("Search campus bulletins or mails...", color = AppleSecondary, fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AppleSecondary) },
                    trailingIcon = {
                        if (localSearchText.isNotEmpty()) {
                            IconButton(onClick = {
                                localSearchText = ""
                                viewModel.setGmailSearchQuery("")
                            }) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = AppleSecondary)
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = AppleCardBg,
                        unfocusedContainerColor = AppleCardBg,
                        focusedBorderColor = ApplePrimary,
                        unfocusedBorderColor = AppleBorderLight
                    ),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("gmail_search_input")
                )

                if (error != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ColorError.copy(alpha = 0.15f))
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = ColorError)
                            Text(text = error ?: "Unknown error occurred", color = ColorError, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (isLoading) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ApplePrimary)
                    }
                } else if (messages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateCard(
                            icon = Icons.Outlined.Email,
                            title = "Your Campus Mailbox is Empty",
                            description = "No messages or announcements found in '$selectedLabel'. Sync with Gmail or write a new email to get started.",
                            primaryCtaText = "Refresh Inbox",
                            primaryCtaIcon = Icons.Default.Refresh,
                            onPrimaryCtaClick = { viewModel.fetchGmailMessages() },
                            secondaryCtaText = "Compose Mail",
                            secondaryCtaIcon = Icons.Default.Edit,
                            onSecondaryCtaClick = { showComposeDialog = true },
                            accentColor = ApplePrimary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(messages) { msg ->
                            val headers = msg.payload?.headers
                            val subject = headers?.find { it.name.equals("subject", ignoreCase = true) }?.value ?: "(No Subject)"
                            val from = headers?.find { it.name.equals("from", ignoreCase = true) }?.value ?: "Unknown Sender"
                            val dateStr = headers?.find { it.name.equals("date", ignoreCase = true) }?.value ?: ""
                            
                            val senderName = parseSenderName(from)
                            val senderEmail = parseSenderEmail(from)
                            val formattedDate = try {
                                val parser = SimpleDateFormat("EEE, d MMM yyyy HH:mm:ss Z", Locale.US)
                                val date = parser.parse(dateStr)
                                SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(date!!)
                            } catch (e: Exception) {
                                dateStr.substringBefore("+").substringBefore("-").trim()
                            }

                            val isUnread = msg.labelIds?.contains("UNREAD") ?: false

                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (isUnread) AppleCardBg.copy(alpha = 0.9f) else AppleCardBg),
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isUnread) ApplePrimary.copy(alpha = 0.4f) else AppleBorderLight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedMessage = msg }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .padding(16.dp)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Circular Initial Placeholder
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(if (isUnread) ApplePrimary else AppleSystemGray),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = senderName.take(1).uppercase(),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = if (isUnread) Color.White else AppleTextPrimary
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = senderName,
                                                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = if (isUnread) Color.White else ApplePrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (isUnread) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(ApplePrimary)
                                                    )
                                                }
                                                Text(
                                                    text = formattedDate,
                                                    fontSize = 11.sp,
                                                    color = AppleSecondary
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = subject,
                                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.sp,
                                            color = if (isUnread) ApplePrimary else Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = msg.snippet ?: "",
                                            fontSize = 12.sp,
                                            color = AppleSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        
                                        Spacer(modifier = Modifier.height(8.dp))
                                        
                                        // Inbox Action Buttons
                                        Row(
                                            horizontalArrangement = Arrangement.End,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            IconButton(
                                                onClick = { viewModel.toggleEmailReadStatus(msg.id, msg.labelIds) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isUnread) Icons.Default.MarkEmailRead else Icons.Default.MarkEmailUnread,
                                                    contentDescription = "Toggle Read Status",
                                                    tint = AppleSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.archiveEmail(msg.id) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Archive,
                                                    contentDescription = "Archive",
                                                    tint = AppleSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.deleteEmail(msg.id) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete",
                                                    tint = ColorError,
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

                // Compose Floating Action Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    FloatingActionButton(
                        onClick = {
                            composeTo = ""
                            composeSubject = ""
                            composeBody = ""
                            replyToId = null
                            replyReferences = null
                            showComposeDialog = true
                        },
                        containerColor = ApplePrimary,
                        contentColor = Color(0xFF0C0C0E),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Compose Mail", tint = Color(0xFF0C0C0E))
                    }
                }
            }
        }
    }

    // Google OAuth WebView Secure Dialog
    if (showOAuthDialog) {
        val oAuthClientId = com.example.BuildConfig.GOOGLE_OAUTH_CLIENT_ID
        GoogleOAuthWebView(
            clientId = oAuthClientId,
            onTokenAcquired = { token ->
                viewModel.connectGmail(token, null) { success, message ->
                    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                }
                showOAuthDialog = false
            },
            onDismiss = { showOAuthDialog = false }
        )
    }

    // Compose / Reply / Forward Dialog
    if (showComposeDialog) {
        Dialog(
            onDismissRequest = { showComposeDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppleBackground),
                color = AppleBackground
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showComposeDialog = false }) {
                            Icon(Icons.AutoMirrored.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Text(
                            text = if (replyToId != null) "Reply to Mail" else "Compose Mail",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = ApplePrimary
                        )
                        IconButton(
                            onClick = {
                                if (composeTo.isBlank() || composeSubject.isBlank() || composeBody.isBlank()) {
                                    return@IconButton
                                }
                                viewModel.sendEmail(
                                    to = composeTo,
                                    subject = composeSubject,
                                    body = composeBody,
                                    replyToMessageId = replyToId,
                                    references = replyReferences
                                ) { success, msg ->
                                    if (success) {
                                        showComposeDialog = false
                                    }
                                }
                            },
                            enabled = composeTo.isNotBlank() && composeSubject.isNotBlank() && composeBody.isNotBlank()
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Send", tint = ApplePrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    OutlinedTextField(
                        value = composeTo,
                        onValueChange = { composeTo = it },
                        label = { Text("To", color = AppleSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = composeSubject,
                        onValueChange = { composeSubject = it },
                        label = { Text("Subject", color = AppleSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = composeBody,
                        onValueChange = { composeBody = it },
                        label = { Text("Compose mail...", color = AppleSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }

    // Email Reader Dialog
    selectedMessage?.let { msg ->
        val headers = msg.payload?.headers
        val subject = headers?.find { it.name.equals("subject", ignoreCase = true) }?.value ?: "(No Subject)"
        val from = headers?.find { it.name.equals("from", ignoreCase = true) }?.value ?: "Unknown Sender"
        val dateStr = headers?.find { it.name.equals("date", ignoreCase = true) }?.value ?: ""
        val messageIdHeader = headers?.find { it.name.equals("message-id", ignoreCase = true) }?.value

        val senderName = parseSenderName(from)
        val senderEmail = parseSenderEmail(from)
        val bodyContent = viewModel.getEmailBodyText(msg)

        Dialog(
            onDismissRequest = { selectedMessage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppleBackground),
                color = AppleBackground
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    // Header Action Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedMessage = null }) {
                            Icon(Icons.AutoMirrored.Default.ArrowBack, contentDescription = "Close", tint = Color.White)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(onClick = {
                                viewModel.archiveEmail(msg.id)
                                selectedMessage = null
                            }) {
                                Icon(Icons.Default.Archive, contentDescription = "Archive", tint = ApplePrimary)
                            }
                            IconButton(onClick = {
                                viewModel.deleteEmail(msg.id)
                                selectedMessage = null
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ColorError)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Subject Header
                    Text(
                        text = subject,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        lineHeight = 26.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Sender Card Details
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(ApplePrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = senderName.take(1).uppercase(),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = senderName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                            Text(text = senderEmail, fontSize = 11.sp, color = AppleSecondary)
                        }

                        Text(text = dateStr.substringBefore("+").trim(), fontSize = 11.sp, color = AppleSecondary)
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    HorizontalDivider(color = AppleBorderLight)

                    Spacer(modifier = Modifier.height(16.dp))

                    // Render Html Body beautifully
                    Box(modifier = Modifier.weight(1f)) {
                        HtmlMailViewer(htmlContent = bodyContent, modifier = Modifier.fillMaxSize())
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    HorizontalDivider(color = AppleBorderLight)

                    Spacer(modifier = Modifier.height(12.dp))

                    // Action Controls: Reply, Forward
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Button(
                            onClick = {
                                composeTo = senderEmail
                                composeSubject = if (subject.startsWith("Re:", ignoreCase = true)) subject else "Re: $subject"
                                composeBody = "\n\nOn $dateStr, $senderName wrote:\n" + msg.snippet
                                replyToId = messageIdHeader
                                replyReferences = messageIdHeader
                                showComposeDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AppleCardBg, contentColor = ApplePrimary),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Default.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reply", fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                composeTo = ""
                                composeSubject = if (subject.startsWith("Fwd:", ignoreCase = true)) subject else "Fwd: $subject"
                                composeBody = "\n\n---------- Forwarded message ---------\n" +
                                        "From: $from\n" +
                                        "Date: $dateStr\n" +
                                        "Subject: $subject\n\n" + msg.snippet
                                replyToId = null
                                replyReferences = null
                                showComposeDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AppleCardBg, contentColor = ApplePrimary),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Icon(Icons.Default.Forward, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Forward", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GoogleOAuthWebView(
    clientId: String,
    onTokenAcquired: (token: String) -> Unit,
    onDismiss: () -> Unit
) {
    val redirectUri = "http://localhost"
    val scope = "https://www.googleapis.com/auth/gmail.modify"
    val authUrl = "https://accounts.google.com/o/oauth2/v2/auth?" +
            "client_id=$clientId" +
            "&redirect_uri=$redirectUri" +
            "&response_type=token" +
            "&scope=$scope"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = AppleBackground
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sign in with Google", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = ApplePrimary)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                AndroidView(
                    modifier = Modifier.weight(1f),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val url = request?.url?.toString() ?: return false
                                    if (url.startsWith(redirectUri)) {
                                        val hash = request.url.fragment
                                        if (!hash.isNullOrBlank()) {
                                            val params = hash.split("&")
                                            val tokenParam = params.find { it.startsWith("access_token=") }
                                            if (tokenParam != null) {
                                                val token = tokenParam.substringAfter("access_token=")
                                                onTokenAcquired(token)
                                                return true
                                            }
                                        }
                                    }
                                    return false
                                }
                            }
                            if (clientId.isNotBlank()) {
                                loadUrl(authUrl)
                            } else {
                                loadDataWithBaseURL(null, "<html><body style='background:#121212;color:white;font-family:sans-serif;padding:24px'><h3>Google OAuth is not configured</h3><p>Set your own GOOGLE_OAUTH_CLIENT_ID in Gradle properties or the build environment.</p></body></html>", "text/html", "utf-8", null)
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun HtmlMailViewer(htmlContent: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = false
                    domStorageEnabled = false
                    defaultTextEncodingName = "utf-8"
                }
                webViewClient = WebViewClient()
            }
        },
        update = { webView ->
            val styledHtml = """
                <html>
                <head>
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <style>
                    body {
                        font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
                        color: #ffffff;
                        background-color: #121212;
                        line-height: 1.6;
                        margin: 8px;
                        word-break: break-word;
                    }
                    a { color: #30d158; }
                    img { max-width: 100%; height: auto; }
                </style>
                </head>
                <body>
                    $htmlContent
                </body>
                </html>
            """.trimIndent()
            webView.loadDataWithBaseURL(null, styledHtml, "text/html", "utf-8", null)
        }
    )
}

fun parseSenderEmail(fromHeader: String?): String {
    if (fromHeader == null) return ""
    val match = Regex("<([^>]+)>").find(fromHeader)
    return match?.groupValues?.get(1) ?: fromHeader
}

fun parseSenderName(fromHeader: String?): String {
    if (fromHeader == null) return ""
    if (fromHeader.contains("<")) {
        return fromHeader.substringBefore("<").trim().trim('"')
    }
    return fromHeader
}
