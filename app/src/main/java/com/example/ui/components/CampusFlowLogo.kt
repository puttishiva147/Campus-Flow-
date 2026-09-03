package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

enum class LogoVariant {
    PrimaryBrand, // Standalone abstract icon on left + Campus Flow wordmark on right
    IconOnly      // Standalone abstract mark inside rounded squircle icon container
}

/**
 * Premium abstract geometric icon mark representing smooth flow, movement, and seamless connection.
 * Rendered directly from the vector resource for pixel-perfect fidelity.
 */
@Composable
fun CampusFlowMarkCanvas(
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    Icon(
        painter = painterResource(id = R.drawable.ic_campus_flow_mark),
        contentDescription = "Campus Flow Logo Mark",
        tint = tint,
        modifier = modifier.fillMaxSize()
    )
}

/**
 * Deliverable 2: App Icon Version
 * Clean rounded-square squircle app icon container with the abstract logo mark inside.
 * No text inside the app icon.
 */
@Composable
fun CampusFlowIcon(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    hasContainer: Boolean = false,
    containerShape: RoundedCornerShape = RoundedCornerShape(12.dp),
    containerColor: Color = Color.Transparent,
    tint: Color = Color.White
) {
    if (hasContainer) {
        Surface(
            color = containerColor,
            shape = containerShape,
            modifier = modifier.size(size)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(size * 0.1f),
                contentAlignment = Alignment.Center
            ) {
                CampusFlowMarkCanvas(tint = tint)
            }
        }
    } else {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            CampusFlowMarkCanvas(tint = tint)
        }
    }
}

/**
 * Deliverable 1: Primary Brand Logo
 * Standalone abstract icon on the left + "Campus Flow" wordmark on the right.
 */
@Composable
fun CampusFlowPrimaryBrandLogo(
    modifier: Modifier = Modifier,
    iconSize: Dp = 32.dp,
    fontSize: TextUnit = 20.sp,
    textColor: Color = Color.White,
    iconTint: Color = Color.White,
    hasContainerForIcon: Boolean = false,
    isVertical: Boolean = false,
    spacing: Dp = 10.dp
) {
    if (isVertical) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = modifier
        ) {
            CampusFlowIcon(
                size = iconSize,
                hasContainer = hasContainerForIcon,
                tint = iconTint
            )
            Spacer(modifier = Modifier.height(spacing))
            Text(
                text = "Campus Flow",
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.SansSerif,
                color = textColor,
                letterSpacing = (-0.3).sp
            )
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
            modifier = modifier
        ) {
            CampusFlowIcon(
                size = iconSize,
                hasContainer = hasContainerForIcon,
                tint = iconTint
            )
            Spacer(modifier = Modifier.width(spacing))
            Text(
                text = "Campus Flow",
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.SansSerif,
                color = textColor,
                letterSpacing = (-0.3).sp
            )
        }
    }
}

/**
 * Reusable Global Campus Flow Logo component.
 */
@Composable
fun CampusFlowLogo(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    variant: LogoVariant = LogoVariant.PrimaryBrand,
    containerShape: RoundedCornerShape = RoundedCornerShape(12.dp),
    hasContainer: Boolean = false,
    textColor: Color = Color.White,
    iconTint: Color = Color.White,
    isVertical: Boolean = false
) {
    when (variant) {
        LogoVariant.PrimaryBrand -> {
            CampusFlowPrimaryBrandLogo(
                modifier = modifier,
                iconSize = size,
                fontSize = (size.value * 0.5f).sp,
                textColor = textColor,
                iconTint = iconTint,
                hasContainerForIcon = hasContainer,
                isVertical = isVertical
            )
        }
        LogoVariant.IconOnly -> {
            CampusFlowIcon(
                modifier = modifier,
                size = size,
                hasContainer = hasContainer,
                containerShape = containerShape,
                tint = iconTint
            )
        }
    }
}

@Composable
fun AppLogo(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    variant: LogoVariant = LogoVariant.PrimaryBrand,
    hasContainer: Boolean = false
) {
    CampusFlowLogo(
        modifier = modifier,
        size = size,
        variant = variant,
        hasContainer = hasContainer
    )
}


