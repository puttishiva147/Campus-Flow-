package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.*
import kotlinx.coroutines.delay

enum class LottieFeedbackType {
    TASK_SUCCESS,
    ATTENDANCE,
    SCANNING,
    SCAN_SUCCESS,
    CELEBRATION
}

/**
 * Embedded Lottie JSON specs for instant, offline, zero-network positive animations.
 */
private const val LOTTIE_SUCCESS_JSON = """
{
  "v": "5.5.2",
  "fr": 60,
  "ip": 0,
  "op": 60,
  "w": 200,
  "h": 200,
  "nm": "Success Checkmark",
  "ddd": 0,
  "assets": [],
  "layers": [
    {
      "ddd": 0,
      "ind": 1,
      "ty": 4,
      "nm": "Checkmark",
      "sr": 1,
      "ks": {
        "o": { "a": 0, "k": 100 },
        "r": { "a": 0, "k": 0 },
        "p": { "a": 0, "k": [100, 100, 0] },
        "a": { "a": 0, "k": [0, 0, 0] },
        "s": {
          "a": 1,
          "k": [
            { "t": 0, "s": [0, 0, 100], "e": [120, 120, 100] },
            { "t": 20, "s": [120, 120, 100], "e": [100, 100, 100] },
            { "t": 35, "s": [100, 100, 100] }
          ]
        }
      },
      "ao": 0,
      "shapes": [
        {
          "ty": "gr",
          "it": [
            {
              "ind": 0,
              "ty": "sh",
              "ks": {
                "a": 1,
                "k": [
                  {
                    "t": 0,
                    "s": [{ "i": [[0,0],[0,0],[0,0]], "o": [[0,0],[0,0],[0,0]], "v": [[-28,0],[-28,0],[-28,0]], "c": false }],
                    "e": [{ "i": [[0,0],[0,0],[0,0]], "o": [[0,0],[0,0],[0,0]], "v": [[-28,0],[-8,20],[28,-18]], "c": false }]
                  },
                  { "t": 25, "s": [{ "i": [[0,0],[0,0],[0,0]], "o": [[0,0],[0,0],[0,0]], "v": [[-28,0],[-8,20],[28,-18]], "c": false }] }
                ]
              }
            },
            {
              "ty": "st",
              "c": { "a": 0, "k": [0.2, 0.85, 0.45, 1] },
              "o": { "a": 0, "k": 100 },
              "w": { "a": 0, "k": 12 },
              "lc": 2,
              "lj": 2
            },
            { "ty": "tr", "p": { "a": 0, "k": [0, 0] }, "a": { "a": 0, "k": [0, 0] }, "s": { "a": 0, "k": [100, 100] }, "r": { "a": 0, "k": 0 }, "o": { "a": 0, "k": 100 } }
          ]
        }
      ]
    },
    {
      "ddd": 0,
      "ind": 2,
      "ty": 4,
      "nm": "Circle Background",
      "sr": 1,
      "ks": {
        "o": { "a": 0, "k": 100 },
        "r": { "a": 0, "k": 0 },
        "p": { "a": 0, "k": [100, 100, 0] },
        "a": { "a": 0, "k": [0, 0, 0] },
        "s": {
          "a": 1,
          "k": [
            { "t": 0, "s": [0, 0, 100], "e": [110, 110, 100] },
            { "t": 15, "s": [110, 110, 100], "e": [100, 100, 100] },
            { "t": 30, "s": [100, 100, 100] }
          ]
        }
      },
      "ao": 0,
      "shapes": [
        {
          "ty": "gr",
          "it": [
            {
              "ty": "el",
              "p": { "a": 0, "k": [0, 0] },
              "s": { "a": 0, "k": [140, 140] }
            },
            {
              "ty": "fl",
              "c": { "a": 0, "k": [0.08, 0.22, 0.12, 1] },
              "o": { "a": 0, "k": 100 }
            },
            {
              "ty": "st",
              "c": { "a": 0, "k": [0.2, 0.85, 0.45, 1] },
              "o": { "a": 0, "k": 100 },
              "w": { "a": 0, "k": 6 }
            },
            { "ty": "tr", "p": { "a": 0, "k": [0, 0] }, "a": { "a": 0, "k": [0, 0] }, "s": { "a": 0, "k": [100, 100] }, "r": { "a": 0, "k": 0 }, "o": { "a": 0, "k": 100 } }
          ]
        }
      ]
    }
  ]
}
"""

private const val LOTTIE_SCANNING_JSON = """
{
  "v": "5.5.2",
  "fr": 60,
  "ip": 0,
  "op": 120,
  "w": 200,
  "h": 200,
  "nm": "AI Radar Scanner",
  "ddd": 0,
  "assets": [],
  "layers": [
    {
      "ddd": 0,
      "ind": 1,
      "ty": 4,
      "nm": "Scanner Beam",
      "sr": 1,
      "ks": {
        "o": { "a": 0, "k": 90 },
        "r": {
          "a": 1,
          "k": [
            { "t": 0, "s": [0], "e": [360] },
            { "t": 120, "s": [360] }
          ]
        },
        "p": { "a": 0, "k": [100, 100, 0] },
        "a": { "a": 0, "k": [0, 0, 0] },
        "s": { "a": 0, "k": [100, 100, 100] }
      },
      "ao": 0,
      "shapes": [
        {
          "ty": "gr",
          "it": [
            {
              "ind": 0,
              "ty": "sh",
              "ks": {
                "a": 0,
                "k": {
                  "i": [[0,0],[0,0]],
                  "o": [[0,0],[0,0]],
                  "v": [[0,0],[0,-65]],
                  "c": false
                }
              }
            },
            {
              "ty": "st",
              "c": { "a": 0, "k": [0.38, 0.76, 0.98, 1] },
              "o": { "a": 0, "k": 100 },
              "w": { "a": 0, "k": 4 },
              "lc": 2
            },
            { "ty": "tr", "p": { "a": 0, "k": [0, 0] }, "a": { "a": 0, "k": [0, 0] }, "s": { "a": 0, "k": [100, 100] }, "r": { "a": 0, "k": 0 }, "o": { "a": 0, "k": 100 } }
          ]
        }
      ]
    },
    {
      "ddd": 0,
      "ind": 2,
      "ty": 4,
      "nm": "Pulse Ring Outer",
      "sr": 1,
      "ks": {
        "o": {
          "a": 1,
          "k": [
            { "t": 0, "s": [100], "e": [0] },
            { "t": 60, "s": [0], "e": [100] },
            { "t": 120, "s": [100] }
          ]
        },
        "r": { "a": 0, "k": 0 },
        "p": { "a": 0, "k": [100, 100, 0] },
        "a": { "a": 0, "k": [0, 0, 0] },
        "s": {
          "a": 1,
          "k": [
            { "t": 0, "s": [40, 40, 100], "e": [115, 115, 100] },
            { "t": 60, "s": [115, 115, 100], "e": [40, 40, 100] },
            { "t": 120, "s": [40, 40, 100] }
          ]
        }
      },
      "ao": 0,
      "shapes": [
        {
          "ty": "gr",
          "it": [
            {
              "ty": "el",
              "p": { "a": 0, "k": [0, 0] },
              "s": { "a": 0, "k": [130, 130] }
            },
            {
              "ty": "st",
              "c": { "a": 0, "k": [0.38, 0.76, 0.98, 1] },
              "o": { "a": 0, "k": 70 },
              "w": { "a": 0, "k": 3 }
            },
            { "ty": "tr", "p": { "a": 0, "k": [0, 0] }, "a": { "a": 0, "k": [0, 0] }, "s": { "a": 0, "k": [100, 100] }, "r": { "a": 0, "k": 0 }, "o": { "a": 0, "k": 100 } }
          ]
        }
      ]
    },
    {
      "ddd": 0,
      "ind": 3,
      "ty": 4,
      "nm": "Center Glowing Core",
      "sr": 1,
      "ks": {
        "o": { "a": 0, "k": 100 },
        "r": { "a": 0, "k": 0 },
        "p": { "a": 0, "k": [100, 100, 0] },
        "a": { "a": 0, "k": [0, 0, 0] },
        "s": {
          "a": 1,
          "k": [
            { "t": 0, "s": [90, 90, 100], "e": [110, 110, 100] },
            { "t": 30, "s": [110, 110, 100], "e": [90, 90, 100] },
            { "t": 60, "s": [90, 90, 100] },
            { "t": 90, "s": [110, 110, 100] },
            { "t": 120, "s": [90, 90, 100] }
          ]
        }
      },
      "ao": 0,
      "shapes": [
        {
          "ty": "gr",
          "it": [
            {
              "ty": "el",
              "p": { "a": 0, "k": [0, 0] },
              "s": { "a": 0, "k": [36, 36] }
            },
            {
              "ty": "fl",
              "c": { "a": 0, "k": [0.38, 0.76, 0.98, 1] },
              "o": { "a": 0, "k": 100 }
            },
            { "ty": "tr", "p": { "a": 0, "k": [0, 0] }, "a": { "a": 0, "k": [0, 0] }, "s": { "a": 0, "k": [100, 100] }, "r": { "a": 0, "k": 0 }, "o": { "a": 0, "k": 100 } }
          ]
        }
      ]
    }
  ]
}
"""

private const val LOTTIE_ATTENDANCE_JSON = """
{
  "v": "5.5.2",
  "fr": 60,
  "ip": 0,
  "op": 60,
  "w": 200,
  "h": 200,
  "nm": "Attendance Star",
  "ddd": 0,
  "assets": [],
  "layers": [
    {
      "ddd": 0,
      "ind": 1,
      "ty": 4,
      "nm": "Star",
      "sr": 1,
      "ks": {
        "o": { "a": 0, "k": 100 },
        "r": {
          "a": 1,
          "k": [
            { "t": 0, "s": [-30], "e": [10] },
            { "t": 20, "s": [10], "e": [0] },
            { "t": 40, "s": [0] }
          ]
        },
        "p": { "a": 0, "k": [100, 100, 0] },
        "a": { "a": 0, "k": [0, 0, 0] },
        "s": {
          "a": 1,
          "k": [
            { "t": 0, "s": [0, 0, 100], "e": [130, 130, 100] },
            { "t": 18, "s": [130, 130, 100], "e": [100, 100, 100] },
            { "t": 35, "s": [100, 100, 100] }
          ]
        }
      },
      "ao": 0,
      "shapes": [
        {
          "ty": "gr",
          "it": [
            {
              "ty": "sr",
              "sy": 1,
              "pt": { "a": 0, "k": 5 },
              "p": { "a": 0, "k": [0, 0] },
              "r": { "a": 0, "k": 0 },
              "ir": { "a": 0, "k": 25 },
              "is": { "a": 0, "k": 0 },
              "or": { "a": 0, "k": 55 },
              "os": { "a": 0, "k": 0 }
            },
            {
              "ty": "fl",
              "c": { "a": 0, "k": [1.0, 0.76, 0.03, 1] },
              "o": { "a": 0, "k": 100 }
            },
            {
              "ty": "st",
              "c": { "a": 0, "k": [0.95, 0.55, 0.0, 1] },
              "o": { "a": 0, "k": 100 },
              "w": { "a": 0, "k": 4 }
            },
            { "ty": "tr", "p": { "a": 0, "k": [0, 0] }, "a": { "a": 0, "k": [0, 0] }, "s": { "a": 0, "k": [100, 100] }, "r": { "a": 0, "k": 0 }, "o": { "a": 0, "k": 100 } }
          ]
        }
      ]
    }
  ]
}
"""

private const val LOTTIE_CELEBRATION_JSON = """
{
  "v": "5.5.2",
  "fr": 60,
  "ip": 0,
  "op": 60,
  "w": 200,
  "h": 200,
  "nm": "Celebration",
  "ddd": 0,
  "assets": [],
  "layers": [
    {
      "ddd": 0,
      "ind": 1,
      "ty": 4,
      "nm": "Confetti 1",
      "sr": 1,
      "ks": {
        "o": { "a": 1, "k": [{ "t": 0, "s": [100], "e": [0] }, { "t": 55, "s": [0] }] },
        "r": { "a": 1, "k": [{ "t": 0, "s": [0], "e": [180] }, { "t": 55, "s": [180] }] },
        "p": { "a": 1, "k": [{ "t": 0, "s": [100, 100, 0], "e": [50, 40, 0] }, { "t": 55, "s": [50, 40, 0] }] },
        "a": { "a": 0, "k": [0, 0, 0] },
        "s": { "a": 1, "k": [{ "t": 0, "s": [0, 0, 100], "e": [100, 100, 100] }, { "t": 20, "s": [100, 100, 100] }] }
      },
      "ao": 0,
      "shapes": [
        {
          "ty": "gr",
          "it": [
            { "ty": "el", "p": { "a": 0, "k": [0, 0] }, "s": { "a": 0, "k": [16, 16] } },
            { "ty": "fl", "c": { "a": 0, "k": [0.98, 0.4, 0.5, 1] }, "o": { "a": 0, "k": 100 } },
            { "ty": "tr", "p": { "a": 0, "k": [0, 0] }, "a": { "a": 0, "k": [0, 0] }, "s": { "a": 0, "k": [100, 100] }, "r": { "a": 0, "k": 0 }, "o": { "a": 0, "k": 100 } }
          ]
        }
      ]
    },
    {
      "ddd": 0,
      "ind": 2,
      "ty": 4,
      "nm": "Confetti 2",
      "sr": 1,
      "ks": {
        "o": { "a": 1, "k": [{ "t": 0, "s": [100], "e": [0] }, { "t": 55, "s": [0] }] },
        "r": { "a": 1, "k": [{ "t": 0, "s": [0], "e": [-180] }, { "t": 55, "s": [-180] }] },
        "p": { "a": 1, "k": [{ "t": 0, "s": [100, 100, 0], "e": [150, 45, 0] }, { "t": 55, "s": [150, 45, 0] }] },
        "a": { "a": 0, "k": [0, 0, 0] },
        "s": { "a": 1, "k": [{ "t": 0, "s": [0, 0, 100], "e": [100, 100, 100] }, { "t": 20, "s": [100, 100, 100] }] }
      },
      "ao": 0,
      "shapes": [
        {
          "ty": "gr",
          "it": [
            { "ty": "el", "p": { "a": 0, "k": [0, 0] }, "s": { "a": 0, "k": [16, 16] } },
            { "ty": "fl", "c": { "a": 0, "k": [0.38, 0.76, 0.98, 1] }, "o": { "a": 0, "k": 100 } },
            { "ty": "tr", "p": { "a": 0, "k": [0, 0] }, "a": { "a": 0, "k": [0, 0] }, "s": { "a": 0, "k": [100, 100] }, "r": { "a": 0, "k": 0 }, "o": { "a": 0, "k": 100 } }
          ]
        }
      ]
    },
    {
      "ddd": 0,
      "ind": 3,
      "ty": 4,
      "nm": "Central Badge",
      "sr": 1,
      "ks": {
        "o": { "a": 0, "k": 100 },
        "r": { "a": 0, "k": 0 },
        "p": { "a": 0, "k": [100, 100, 0] },
        "a": { "a": 0, "k": [0, 0, 0] },
        "s": { "a": 1, "k": [{ "t": 0, "s": [0, 0, 100], "e": [120, 120, 100] }, { "t": 25, "s": [120, 120, 100], "e": [100, 100, 100] }, { "t": 40, "s": [100, 100, 100] }] }
      },
      "ao": 0,
      "shapes": [
        {
          "ty": "gr",
          "it": [
            { "ty": "el", "p": { "a": 0, "k": [0, 0] }, "s": { "a": 0, "k": [80, 80] } },
            { "ty": "fl", "c": { "a": 0, "k": [1.0, 0.85, 0.2, 1] }, "o": { "a": 0, "k": 100 } },
            { "ty": "tr", "p": { "a": 0, "k": [0, 0] }, "a": { "a": 0, "k": [0, 0] }, "s": { "a": 0, "k": [100, 100] }, "r": { "a": 0, "k": 0 }, "o": { "a": 0, "k": 100 } }
          ]
        }
      ]
    }
  ]
}
"""

/**
 * Positive visual feedback overlay using Lottie Compose animations.
 * Triggers when a user completes a task, scans an item, or updates attendance.
 */
@Composable
fun LottieFeedbackOverlay(
    visible: Boolean,
    title: String,
    message: String,
    type: LottieFeedbackType = LottieFeedbackType.TASK_SUCCESS,
    onDismiss: () -> Unit
) {
    LaunchedEffect(visible) {
        if (visible) {
            delay(2800)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(300)) + slideInVertically(initialOffsetY = { -it }),
        exit = fadeOut(animationSpec = tween(300)) + slideOutVertically(targetOffsetY = { -it })
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 48.dp, start = 16.dp, end = 16.dp)
                .testTag("lottie_feedback_overlay"),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .shadow(12.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onDismiss() },
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val jsonString = when (type) {
                        LottieFeedbackType.ATTENDANCE -> LOTTIE_ATTENDANCE_JSON
                        LottieFeedbackType.SCANNING -> LOTTIE_SCANNING_JSON
                        LottieFeedbackType.CELEBRATION -> LOTTIE_CELEBRATION_JSON
                        LottieFeedbackType.SCAN_SUCCESS -> LOTTIE_SUCCESS_JSON
                        LottieFeedbackType.TASK_SUCCESS -> LOTTIE_SUCCESS_JSON
                    }
                    val composition by rememberLottieComposition(LottieCompositionSpec.JsonString(jsonString))
                    val progress by animateLottieCompositionAsState(
                        composition = composition,
                        iterations = if (type == LottieFeedbackType.SCANNING) LottieConstants.IterateForever else 1,
                        isPlaying = visible
                    )

                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(
                                when (type) {
                                    LottieFeedbackType.SCANNING -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                                    LottieFeedbackType.ATTENDANCE -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                                    else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (composition != null) {
                            LottieAnimation(
                                composition = composition,
                                progress = { progress },
                                modifier = Modifier.size(56.dp)
                            )
                        } else {
                            Icon(
                                imageVector = when (type) {
                                    LottieFeedbackType.ATTENDANCE -> Icons.Default.Star
                                    LottieFeedbackType.SCANNING -> Icons.Default.CheckCircle
                                    else -> Icons.Default.CheckCircle
                                },
                                contentDescription = "Success",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dedicated Lottie Scanning Animation indicator for OCR, camera, and schedule extraction processes.
 */
@Composable
fun LottieScanningIndicator(
    modifier: Modifier = Modifier,
    title: String = "CampusFlow AI is scanning...",
    subtitle: String = "Extracting timetables, days, and room locations with multimodal OCR",
    size: Int = 120
) {
    val composition by rememberLottieComposition(LottieCompositionSpec.JsonString(LOTTIE_SCANNING_JSON))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever,
        isPlaying = true
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("lottie_scanning_indicator"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size((size + 16).dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            if (composition != null) {
                LottieAnimation(
                    composition = composition,
                    progress = { progress },
                    modifier = Modifier.size(size.dp)
                )
            } else {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

/**
 * Interactive success confirmation dialog with animated Lottie checkmark & celebration.
 */
@Composable
fun LottieSuccessConfirmationDialog(
    visible: Boolean,
    title: String,
    message: String,
    confirmText: String = "Awesome, Got It!",
    secondaryText: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    if (!visible) return

    val composition by rememberLottieComposition(LottieCompositionSpec.JsonString(LOTTIE_SUCCESS_JSON))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = 1,
        isPlaying = visible
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("lottie_success_confirmation_dialog"),
        shape = RoundedCornerShape(24.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                if (composition != null) {
                    LottieAnimation(
                        composition = composition,
                        progress = { progress },
                        modifier = Modifier.size(80.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("lottie_success_confirm_btn"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(confirmText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = if (secondaryText != null && onSecondaryClick != null) {
            {
                TextButton(
                    onClick = {
                        onSecondaryClick()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(secondaryText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else null
    )
}

/**
 * In-item interactive Lottie checkmark component for assignments and task list items.
 * Triggers a rich Lottie animation when checked, complete with checkmark stroke drawing,
 * circle scaling, and vibrant emerald glow.
 */
@Composable
fun LottieTaskCompletionCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    testTag: String = "assignment_checkbox"
) {
    val composition by rememberLottieComposition(LottieCompositionSpec.JsonString(LOTTIE_SUCCESS_JSON))
    var isPlaying by remember { mutableStateOf(false) }

    LaunchedEffect(checked) {
        if (checked) {
            isPlaying = true
        }
    }

    val progress by animateLottieCompositionAsState(
        composition = composition,
        isPlaying = isPlaying && checked,
        iterations = 1,
        speed = 1.3f
    )

    Box(
        modifier = modifier
            .size(48.dp) // Accessibility min touch target
            .clip(CircleShape)
            .clickable {
                onCheckedChange(!checked)
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color(0xFF34D399).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                if (composition != null) {
                    LottieAnimation(
                        composition = composition,
                        progress = { if (isPlaying) progress else 1f },
                        modifier = Modifier.size(size)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Completed",
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(size * 0.8f)
                    )
                }
            }
        } else {
            // Unchecked modern outline state
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(
                        width = 1.5.dp,
                        color = Color.White.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(7.dp)
                    )
            )
        }
    }
}

/**
 * In-item Lottie celebration burst overlay that triggers right on the assignment card
 * when marked completed by a student.
 */
@Composable
fun LottieItemCelebrationBurst(
    trigger: Boolean,
    modifier: Modifier = Modifier,
    onAnimationEnd: () -> Unit = {}
) {
    val composition by rememberLottieComposition(LottieCompositionSpec.JsonString(LOTTIE_CELEBRATION_JSON))
    var isPlaying by remember { mutableStateOf(false) }

    LaunchedEffect(trigger) {
        if (trigger) {
            isPlaying = true
            delay(1300)
            isPlaying = false
            onAnimationEnd()
        }
    }

    AnimatedVisibility(
        visible = trigger && isPlaying,
        enter = fadeIn(animationSpec = tween(200)) + scaleIn(initialScale = 0.6f),
        exit = fadeOut(animationSpec = tween(300)) + scaleOut(targetScale = 1.2f),
        modifier = modifier
    ) {
        if (composition != null) {
            LottieAnimation(
                composition = composition,
                iterations = 1,
                speed = 1.4f,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

