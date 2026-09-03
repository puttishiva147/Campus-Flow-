package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
import com.example.ui.theme.*
import com.example.util.HeroLanguageSystem
import com.example.util.LocalCommunicationStyle

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    primaryCtaText: String? = null,
    onPrimaryCtaClick: (() -> Unit)? = null,
    primaryCtaIcon: ImageVector? = null,
    secondaryCtaText: String? = null,
    onSecondaryCtaClick: (() -> Unit)? = null,
    secondaryCtaIcon: ImageVector? = null,
    accentColor: Color = ApplePrimary
) {
    val style = LocalCommunicationStyle.current
    val displayTitle = HeroLanguageSystem.transform(title, style)
    val displayDescription = HeroLanguageSystem.transform(description, style)
    val displayPrimaryCta = primaryCtaText?.let { HeroLanguageSystem.transform(it, style) }
    val displaySecondaryCta = secondaryCtaText?.let { HeroLanguageSystem.transform(it, style) }

    Card(
        colors = CardDefaults.cardColors(containerColor = AppleSurface),
        shape = RoundedCornerShape(24.dp),
        border = CardDefaults.outlinedCardBorder().copy(brush = Brush.linearGradient(listOf(AppleBorderLight, Color.Transparent))),
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("empty_state_card")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
            // Glowing Icon Halo
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.25f),
                                AppleCardBg
                            )
                        )
                    )
                    .border(1.dp, accentColor.copy(alpha = 0.3f), CircleShape)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(38.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Title
            Text(
                text = displayTitle,
                color = AppleTextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                letterSpacing = (-0.3).sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Description
            Text(
                text = displayDescription,
                color = AppleTextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            if (!displayPrimaryCta.isNullOrBlank() || !displaySecondaryCta.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(22.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Primary CTA
                    if (!displayPrimaryCta.isNullOrBlank() && onPrimaryCtaClick != null) {
                        val isLightAccent = (accentColor.red * 0.299f + accentColor.green * 0.587f + accentColor.blue * 0.114f) > 0.5f
                        val primaryContentColor = if (isLightAccent) Color(0xFF0C0C0E) else Color.White
                        Button(
                            onClick = onPrimaryCtaClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = primaryContentColor
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("empty_state_primary_cta")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (primaryCtaIcon != null) {
                                    Icon(
                                        imageVector = primaryCtaIcon,
                                        contentDescription = null,
                                        tint = primaryContentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = displayPrimaryCta,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = primaryContentColor
                                )
                            }
                        }
                    }

                    // Secondary CTA
                    if (!displaySecondaryCta.isNullOrBlank() && onSecondaryCtaClick != null) {
                        OutlinedButton(
                            onClick = onSecondaryCtaClick,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = AppleTextPrimary
                            ),
                            border = ButtonDefaults.outlinedButtonBorder().copy(
                                brush = Brush.linearGradient(listOf(AppleBorderLight, AppleBorderLight))
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("empty_state_secondary_cta")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (secondaryCtaIcon != null) {
                                    Icon(
                                        imageVector = secondaryCtaIcon,
                                        contentDescription = null,
                                        tint = AppleTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = displaySecondaryCta,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = AppleTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
