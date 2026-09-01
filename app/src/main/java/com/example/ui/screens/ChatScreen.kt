package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: CampusFlowViewModel,
    modifier: Modifier = Modifier
) {
    val chatMessages by viewModel.chatMessages.collectAsState()
    val isAiLoading by viewModel.isAiLoading.collectAsState()

    var textInput by remember { mutableStateOf("") }

    val lazyListState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // Scroll to bottom when new messages arrive
    LaunchedEffect(chatMessages.size) {
        if (chatMessages.isNotEmpty()) {
            scope.launch {
                lazyListState.animateScrollToItem(chatMessages.size - 1)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Screen Header Banner
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(0.dp, 0.dp, 16.dp, 16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(AppleCardBg)
                            .border(1.dp, AppleBorderGlass, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Assistant",
                            tint = AppleTertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column {
                        Text(
                            text = "College Assistant",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Knows your live timetable & exams",
                            fontSize = 11.sp,
                            color = DarkTextSecondary
                        )
                    }
                }
            }

            // Message List
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp)
            ) {
                if (chatMessages.isEmpty() && !isAiLoading) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // AI Spark Icon
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "AI Assistant",
                                tint = AppleTertiary,
                                modifier = Modifier.size(48.dp)
                            )

                            Text(
                                text = "How can I help your campus life today?",
                                fontWeight = FontWeight.Bold,
                                color = AppleTextPrimary,
                                fontSize = 20.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )

                            Text(
                                text = "I am synced with your live timetable, attendance records, exam schedules, and notes. Ask me anything!",
                                fontSize = 13.sp,
                                color = AppleTextSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            // Feature Capabilities Cards
                            val capabilities = listOf(
                                Pair("Schedule & Classes", "What class do I have next and in which room?"),
                                Pair("Attendance Guard", "Can I skip my next lecture without dropping below 75%?"),
                                Pair("Exams & Prep", "Summarize my upcoming assignments and test dates."),
                                Pair("Smart Campus Advice", "Give me a study plan for my exams next week.")
                            )

                            capabilities.forEach { (title, query) ->
                                Card(
                                    onClick = {
                                        viewModel.sendChatMessage(query)
                                    },
                                    colors = CardDefaults.cardColors(containerColor = AppleCardBg),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = title,
                                                fontWeight = FontWeight.Bold,
                                                color = AppleSecondary,
                                                fontSize = 14.sp
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = query,
                                                fontSize = 12.sp,
                                                color = AppleTextSecondary
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = AppleTertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                items(chatMessages) { message ->
                    val isAi = message.sender == "ai"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isAi) Arrangement.Start else Arrangement.End,
                        verticalAlignment = Alignment.Top
                    ) {
                        if (isAi) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 8.dp, top = 2.dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(DarkSurface)
                                    .border(1.dp, AppleBorderGlass, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "AI",
                                    tint = AppleTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isAi) DarkSurface else AppleSystemGray
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.dp,
                                color = if (isAi) AppleBorderLight else AppleBorderGlass
                            ),
                            shape = RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomStart = if (isAi) 4.dp else 16.dp,
                                bottomEnd = if (isAi) 16.dp else 4.dp
                            ),
                            modifier = Modifier
                                .fillMaxWidth(0.82f)
                                .testTag(if (isAi) "ai_chat_bubble" else "user_chat_bubble")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = if (isAi) "CampusFlow AI" else "You",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAi) AppleSecondary else AppleSecondary,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )

                                Text(
                                    text = message.text.replace("**", ""),
                                    fontSize = 14.sp,
                                    color = AppleTextPrimary
                                )
                            }
                        }
                    }
                }

                // AI is loading indicator bubble
                if (isAiLoading) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(DarkSurface)
                                    .border(1.dp, AppleBorderGlass, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "AI",
                                    tint = AppleTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                                shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                                modifier = Modifier.fillMaxWidth(0.55f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = DarkPrimary,
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "AI is typing...",
                                        fontSize = 13.sp,
                                        color = DarkTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Suggestions Chips
            val suggestions = listOf(
                "When is my next class?",
                "Check my low attendance",
                "Any upcoming exams?",
                "Show pending assignments",
                "Upcoming holidays"
            )
            
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DarkSurface)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(suggestions) { prompt ->
                    Card(
                        onClick = {
                            if (!isAiLoading) {
                                viewModel.sendChatMessage(prompt)
                            }
                        },
                        colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("suggestion_chip_${prompt.take(10)}")
                    ) {
                        Text(
                            text = prompt,
                            fontSize = 12.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Input Panel
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DarkSurface)
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    placeholder = { Text("Ask: 'When is my next class?'", color = DarkTextSecondary) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DarkPrimary,
                        unfocusedBorderColor = GlassBorderDark,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field")
                )

                IconButton(
                    onClick = {
                        val trimmed = textInput.trim()
                        if (trimmed.isNotEmpty()) {
                            viewModel.sendChatMessage(trimmed)
                            textInput = ""
                        }
                    },
                    enabled = textInput.isNotBlank() && !isAiLoading,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (textInput.isNotBlank() && !isAiLoading) DarkPrimary else GlassBorderDark)
                        .size(48.dp)
                        .testTag("send_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = "Send message",
                        tint = if (textInput.isNotBlank() && !isAiLoading) Color.White else DarkTextSecondary
                    )
                }
            }
        }
    }
}
