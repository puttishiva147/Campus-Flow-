package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SplashIntroScreen(
    onIntroFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var animateContent by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(Unit) {
        // Trigger ascending chord sound and premium haptic pulse on open
        com.example.ui.components.PremiumFeedback.playChime(context, com.example.ui.components.ChimeType.INTRO)
        com.example.ui.components.PremiumFeedback.triggerHaptic(context, 40)

        animateContent = true
        delay(1800)
        onIntroFinished()
    }

    // Infinite transition for fluid, subtle loading motion around the logo
    val infiniteTransition = rememberInfiniteTransition(label = "splash_loading")

    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val counterRotationAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "counter_rotation"
    )

    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathing_scale"
    )

    val auraAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_alpha"
    )

    // Entrance animations
    val contentScale by animateFloatAsState(
        targetValue = if (animateContent) 1.0f else 0.88f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "content_scale"
    )

    val contentAlpha by animateFloatAsState(
        targetValue = if (animateContent) 1f else 0f,
        animationSpec = tween(durationMillis = 900, easing = EaseOutCubic),
        label = "content_alpha"
    )

    val taglineAlpha by animateFloatAsState(
        targetValue = if (animateContent) 0.75f else 0f,
        animationSpec = tween(durationMillis = 1200, delayMillis = 400, easing = EaseOutCubic),
        label = "tagline_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                onIntroFinished()
            }
            .background(Color(0xFF0A0A0C)) // Ultra-sleek Apple/Nothing dark matte canvas
            .drawBehind {
                // Subtle ambient radial glow in screen center
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x22FFFFFF),
                            Color(0x0AFFFFFF),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.width * 0.75f
                    )
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Centered Content (Logo + Animation Ring + App Name)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .graphicsLayer(
                    scaleX = contentScale,
                    scaleY = contentScale,
                    alpha = contentAlpha
                )
        ) {
            // Container with surrounding loading motion around official logo
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(160.dp)
            ) {
                // Layer 1: Soft breathing radial aura behind logo
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .graphicsLayer(
                            scaleX = breathingScale,
                            scaleY = breathingScale,
                            alpha = auraAlpha
                        )
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0x33FFFFFF),
                                    Color(0x10FFFFFF),
                                    Color.Transparent
                                )
                            ),
                            shape = CircleShape
                        )
                )

                // Layer 2: Canvas with sleek rotating arcs and orbiting dot (No progress bar)
                Canvas(
                    modifier = Modifier.size(148.dp)
                ) {
                    val strokeWidthPx = 2.dp.toPx()
                    val diameter = size.minDimension - strokeWidthPx
                    val radius = diameter / 2f
                    val centerPx = Offset(size.width / 2f, size.height / 2f)

                    // Background minimal track ring
                    drawCircle(
                        color = Color(0x1AFFFFFF),
                        radius = radius,
                        center = centerPx,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Primary sweeping arc (Rotating clockwise)
                    rotate(rotationAngle, pivot = centerPx) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0x22FFFFFF),
                                    Color(0x88FFFFFF),
                                    Color.White
                                )
                            ),
                            startAngle = 0f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f),
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                        )
                    }

                    // Secondary subtle counter-rotating accent arc
                    rotate(counterRotationAngle, pivot = centerPx) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0x44FFFFFF),
                                    Color.Transparent
                                )
                            ),
                            startAngle = 180f,
                            sweepAngle = 70f,
                            useCenter = false,
                            topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f),
                            size = Size(diameter, diameter),
                            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Orbiting luminous dot traversing the perimeter smoothly
                    val angleRad = Math.toRadians(rotationAngle.toDouble())
                    val dotX = centerPx.x + radius * cos(angleRad).toFloat()
                    val dotY = centerPx.y + radius * sin(angleRad).toFloat()

                    // Glowing dot halo
                    drawCircle(
                        color = Color(0x44FFFFFF),
                        radius = 4.dp.toPx(),
                        center = Offset(dotX, dotY)
                    )
                    // Core dot
                    drawCircle(
                        color = Color.White,
                        radius = 2.dp.toPx(),
                        center = Offset(dotX, dotY)
                    )
                }

                // Layer 3: Official App Logo centered
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF1C1C1E),
                                    Color(0xFF121214)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x40FFFFFF),
                                    Color(0x10FFFFFF)
                                )
                            ),
                            shape = RoundedCornerShape(22.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    com.example.ui.components.CampusFlowMarkCanvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // App Name directly below logo
            Text(
                text = "Campus Flow",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF9F6F0),
                letterSpacing = 0.5.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Subtle gradient accent divider line under name
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x88FFFFFF),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Subtly at the bottom: "from EZflexz"
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp)
                .graphicsLayer(alpha = taglineAlpha)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "from ",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color(0x66FFFFFF),
                    letterSpacing = 1.sp
                )
                Text(
                    text = "EZflexz",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xB3FFFFFF),
                    letterSpacing = 1.2.sp
                )
            }
        }
    }
}

data class OnboardingStep(
    val emoji: String,
    val title: String,
    val description: String,
    var isSelected: Boolean = false
)

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun OnboardingScreen(
    onOnboardingFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppleBackground)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(32.dp),
            modifier = Modifier.widthIn(max = 480.dp)
        ) {
            // Primary Brand Logo
            com.example.ui.components.CampusFlowPrimaryBrandLogo(
                iconSize = 64.dp,
                fontSize = 28.sp,
                textColor = ApplePrimary,
                isVertical = true,
                spacing = 12.dp
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Welcome to Campus Flow",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = ApplePrimary,
                    textAlign = TextAlign.Center,
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "A beautifully structured workspace tailored to streamline your college life. Effortlessly organize your timetable, track attendance, manage exams, and communicate with ease.",
                    fontSize = 14.sp,
                    color = AppleTextSecondary.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onOnboardingFinished,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text(
                    "Get Started",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
fun borderStroke(width: androidx.compose.ui.unit.Dp, color: Color) = 
    androidx.compose.foundation.BorderStroke(width, color)
