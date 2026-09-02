package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.*

data class GuideStepData(
    val stepIndex: Int,
    val badgeTitle: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val primaryIcon: ImageVector,
    val gradientColors: List<Color>,
    val highlights: List<Pair<ImageVector, String>>
)

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun TimetableOnboardingOverlay(
    onDismiss: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenManualAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentStep by remember { mutableIntStateOf(0) }

    val steps = remember {
        listOf(
            GuideStepData(
                stepIndex = 0,
                badgeTitle = "STEP 1 OF 3 • AI SCANNER",
                title = "AI Timetable Scanning",
                subtitle = "Scan Syllabus or Upload Photos",
                description = "Effortlessly import your schedule in seconds. Upload a photo of your timetable, scan a syllabus document, or paste text — our AI automatically extracts class names, classrooms, instructors, and times.",
                primaryIcon = Icons.Default.DocumentScanner,
                gradientColors = listOf(Color(0xFFFFFFFF), Color(0xFF86868B)),
                highlights = listOf(
                    Icons.Default.CameraAlt to "Photo & Document OCR Scanning",
                    Icons.Default.TextFields to "Plain Text & Syllabus Parsing",
                    Icons.Default.AutoAwesome to "Automatic Day & Time Extraction"
                )
            ),
            GuideStepData(
                stepIndex = 1,
                badgeTitle = "STEP 2 OF 3 • EDITING",
                title = "Manual Edit & Customization",
                subtitle = "Fine-tune Any Schedule Entry",
                description = "Take full control of your academic calendar. Tap the '+' button to add new entries manually, or tap any class entry card to update subjects, instructors, classrooms, and color tags.",
                primaryIcon = Icons.Default.EditCalendar,
                gradientColors = listOf(Color(0xFFFFFFFF), Color(0xFF86868B)),
                highlights = listOf(
                    Icons.Default.AddBox to "Tap '+' FAB for Instant Manual Add",
                    Icons.Default.TouchApp to "Tap Any Class Card to Edit Details",
                    Icons.Default.Palette to "Custom Subject Colors & Tagging"
                )
            ),
            GuideStepData(
                stepIndex = 2,
                badgeTitle = "STEP 3 OF 3 • CLOUD & ALERTS",
                title = "Live Sync & Reminders",
                subtitle = "Real-time Backups & Timely Notifications",
                description = "Never miss a class or exam deadline again! Your timetable syncs automatically with Firebase Firestore, and background reminders notify you 15 minutes prior to every scheduled class.",
                primaryIcon = Icons.Default.NotificationsActive,
                gradientColors = listOf(Color(0xFFFFFFFF), Color(0xFF86868B)),
                highlights = listOf(
                    Icons.Default.Alarm to "Automatic Class & Exam Reminders",
                    Icons.Default.CloudSync to "Real-Time Cloud Persistence",
                    Icons.Default.HowToReg to "Dashboard Daily Attendance Toggles"
                )
            )
        )
    }

    val activeStepData = steps[currentStep]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.75f))
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = AppleSurface,
                shape = RoundedCornerShape(28.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.verticalGradient(
                        listOf(AppleBorderLight, Color.White.copy(alpha = 0.5f))
                    )
                ),
                tonalElevation = 8.dp,
                shadowElevation = 16.dp,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .testTag("timetable_onboarding_overlay")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Badge Indicator
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(activeStepData.gradientColors.first().copy(alpha = 0.12f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = activeStepData.badgeTitle,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = activeStepData.gradientColors.first(),
                                letterSpacing = 0.8.sp
                            )
                        }

                        // Close / Skip Button
                        TextButton(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("timetable_guide_skip_btn")
                        ) {
                            Text(
                                text = "Skip",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AppleTextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Animated Slide Content
                    AnimatedContent(
                        targetState = activeStepData,
                        transitionSpec = {
                            if (targetState.stepIndex > initialState.stepIndex) {
                                slideInHorizontally(animationSpec = tween(300)) { width -> width } togetherWith
                                        slideOutHorizontally(animationSpec = tween(300)) { width -> -width }
                            } else {
                                slideInHorizontally(animationSpec = tween(300)) { width -> -width } togetherWith
                                        slideOutHorizontally(animationSpec = tween(300)) { width -> width }
                            }
                        },
                        label = "guide_step_transition"
                    ) { step ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Visual Hero Illustration Box
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(step.gradientColors)
                                    )
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = step.primaryIcon,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Text(
                                text = step.title,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AppleTextPrimary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = step.subtitle,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = step.gradientColors.first(),
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = step.description,
                                fontSize = 13.sp,
                                color = AppleTextSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            // Highlighted Feature Cards
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                step.highlights.forEach { (icon, featureText) ->
                                    Surface(
                                        color = AppleCardBg,
                                        shape = RoundedCornerShape(14.dp),
                                        border = CardDefaults.outlinedCardBorder().copy(
                                            brush = Brush.horizontalGradient(
                                                listOf(AppleBorderLight, Color.White)
                                            )
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(step.gradientColors.first().copy(alpha = 0.12f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = null,
                                                    tint = step.gradientColors.first(),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }

                                            Text(
                                                text = featureText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = AppleTextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    HorizontalDivider(color = AppleBorderLight.copy(alpha = 0.6f))

                    Spacer(modifier = Modifier.height(16.dp))

                    // Step Indicator Dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        steps.forEachIndexed { idx, _ ->
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(if (idx == currentStep) 24.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (idx == currentStep) activeStepData.gradientColors.first()
                                        else AppleTextTertiary.copy(alpha = 0.3f)
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Bottom Navigation Buttons
                    if (currentStep < steps.size - 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (currentStep > 0) {
                                OutlinedButton(
                                    onClick = { currentStep-- },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("timetable_guide_prev_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ChevronLeft,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Back", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Button(
                                onClick = { currentStep++ },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = activeStepData.gradientColors.first(),
                                    contentColor = Color(0xFF0C0C0E)
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(if (currentStep > 0) 1f else 2f)
                                    .heightIn(min = 44.dp)
                                    .testTag("timetable_guide_next_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text("Next Step", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        // Final Step Actions: Try AI Scanner or Add Class Manually
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenScanner,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ApplePrimary,
                                    contentColor = Color(0xFF0C0C0E)
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 46.dp)
                                    .testTag("timetable_guide_try_scan_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DocumentScanner,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Try AI Schedule Scanner",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        softWrap = true,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onOpenManualAdd,
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("timetable_guide_manual_add_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add Manually", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }

                                TextButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("timetable_guide_got_it_btn")
                                ) {
                                    Text("Got It!", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
