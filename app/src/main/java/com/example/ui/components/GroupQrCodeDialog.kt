package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.StudyGroup
import com.example.ui.theme.*
import com.example.util.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun GroupQrCodeDialog(
    group: StudyGroup,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val inviteUrl = group.getInviteUrl()
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoadingQr by remember { mutableStateOf(true) }

    LaunchedEffect(inviteUrl) {
        isLoadingQr = true
        withContext(Dispatchers.IO) {
            qrBitmap = QrCodeGenerator.generateQrBitmap(inviteUrl, sizePx = 600)
        }
        isLoadingQr = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = AppleSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .testTag("group_qr_code_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header with close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ApplePrimary.copy(alpha = 0.15f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = group.image.ifBlank { "📚" },
                                    fontSize = 20.sp
                                )
                            }
                        }

                        Column {
                            Text(
                                text = group.title,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${group.members.size.coerceAtLeast(1)} members • Scan to Join",
                                fontSize = 12.sp,
                                color = AppleTextSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(AppleCardBg)
                            .testTag("close_qr_dialog_button")
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close",
                            tint = AppleTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // High-contrast clean white container for the real QR code
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(240.dp)
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoadingQr) {
                            CircularProgressIndicator(
                                color = Color(0xFF16161C),
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(36.dp)
                            )
                        } else if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap!!.asImageBitmap(),
                                contentDescription = "QR Code for ${group.title}",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("group_qr_image")
                            )
                        } else {
                            Text(
                                text = "Unable to generate QR code",
                                color = Color.Red,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Real Invite URL Pill with Click-to-Copy
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AppleCardBg,
                    border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            QrCodeGenerator.copyToClipboard(context, inviteUrl, "Group Invite Link")
                        }
                        .testTag("invite_url_copy_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Link,
                                contentDescription = null,
                                tint = ApplePrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = inviteUrl,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = AppleTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = "Copy Link",
                            tint = AppleTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Primary Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            QrCodeGenerator.copyToClipboard(context, inviteUrl, "Group Invite Link")
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApplePrimary,
                            contentColor = Color(0xFF16161C)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_invite_link_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Link", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            QrCodeGenerator.shareInviteLink(context, group.title, inviteUrl)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppleTextPrimary),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_invite_link_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = ApplePrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Link", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Secondary Actions: Share QR Image & Download QR
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = {
                            qrBitmap?.let { bitmap ->
                                QrCodeGenerator.shareQrCodeBitmap(context, group.title, bitmap, inviteUrl)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = AppleTextSecondary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_qr_image_button")
                    ) {
                        Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share QR Image", fontSize = 12.sp)
                    }

                    TextButton(
                        onClick = {
                            qrBitmap?.let { bitmap ->
                                QrCodeGenerator.downloadQrCodeBitmap(context, group.title, bitmap)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = AppleTextSecondary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("download_qr_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Download QR", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
