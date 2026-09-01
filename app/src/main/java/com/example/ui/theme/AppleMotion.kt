package com.example.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.example.ui.components.AppleHapticFeedback
import com.example.ui.components.HapticImpact

object AppleMotion {
    // Ultra-smooth Apple Physics-based Springs
    val SpringSnappy = spring<Float>(
        stiffness = 600f,
        dampingRatio = 0.72f
    )

    val SpringSoft = spring<Float>(
        stiffness = 320f,
        dampingRatio = 0.82f
    )

    val SpringOvershoot = spring<Float>(
        stiffness = 420f,
        dampingRatio = 0.62f
    )

    val SpringPage = spring<Float>(
        stiffness = 380f,
        dampingRatio = 0.85f
    )

    val SpringPageOffset = spring<androidx.compose.ui.unit.IntOffset>(
        stiffness = 380f,
        dampingRatio = 0.85f
    )

    // Standard Apple HIG Easings
    val SystemEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
    val AccelerationEasing = CubicBezierEasing(0.42f, 0.0f, 1.0f, 1.0f)
    val DecelerationEasing = CubicBezierEasing(0.0f, 0.0f, 0.58f, 1.0f)

    // Standard Apple Animation Durations (ms)
    const val DurationFastMs = 200
    const val DurationMediumMs = 300
    const val DurationPageMs = 420

    val TweenFast = tween<Float>(durationMillis = DurationFastMs, easing = SystemEasing)
    val TweenPage = tween<Float>(durationMillis = DurationPageMs, easing = SystemEasing)
}

/**
 * Applies Apple-style spring press scale effect and triggers tactile haptic feedback on press.
 */
fun Modifier.applePressEffect(
    pressedScale: Float = 0.96f,
    hapticImpact: HapticImpact = HapticImpact.LIGHT
): Modifier = composed {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = AppleMotion.SpringSnappy,
        label = "apple_press_scale"
    )

    if (isPressed) {
        AppleHapticFeedback.impact(context, hapticImpact)
    }

    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Complete Apple-style interactive clickable modifier with spring press feedback and native tactile haptics.
 */
fun Modifier.appleClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    hapticImpact: HapticImpact = HapticImpact.LIGHT,
    onClick: () -> Unit
): Modifier = composed {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = AppleMotion.SpringSnappy,
        label = "apple_clickable_scale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                AppleHapticFeedback.impact(context, hapticImpact)
                onClick()
            }
        )
}
