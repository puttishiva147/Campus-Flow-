package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlin.math.max
import kotlin.math.min

private enum class DragHandle {
    NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CENTER
}

/**
 * Interactive Cropping UI Component for Camera & Photo Scanner
 * Allows users to adjust image boundaries before sending to AI schedule scanner.
 */
@Composable
fun ImageCropView(
    bitmap: Bitmap,
    onCropConfirmed: (Bitmap) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentBitmap by remember(bitmap) { mutableStateOf(bitmap) }
    
    // Crop box coordinates normalized between 0.0f and 1.0f relative to image
    var cropRectNormalized by remember {
        mutableStateOf(Rect(0.05f, 0.05f, 0.95f, 0.95f))
    }
    
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var activeHandle by remember { mutableStateOf(DragHandle.NONE) }
    var selectedAspectPreset by remember { mutableStateOf("Free") }

    Surface(
        color = Color(0xFF121212),
        modifier = modifier
            .fillMaxSize()
            .testTag("image_crop_view")
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top Toolbar Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Cancel or Retake",
                        tint = Color.White
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Adjust Boundaries",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Crop schedule area for AI scan",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    )
                }

                IconButton(
                    onClick = {
                        // Rotate 90 degrees clockwise
                        val matrix = Matrix().apply { postRotate(90f) }
                        currentBitmap = Bitmap.createBitmap(
                            currentBitmap, 0, 0,
                            currentBitmap.width, currentBitmap.height,
                            matrix, true
                        )
                        // Reset crop box on rotation
                        cropRectNormalized = Rect(0.05f, 0.05f, 0.95f, 0.95f)
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Icon(
                        imageVector = Icons.Default.RotateRight,
                        contentDescription = "Rotate 90 degrees",
                        tint = Color.White
                    )
                }
            }

            // Main Interactive Canvas Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp)
                    .onGloballyPositioned { containerSize = it.size },
                contentAlignment = Alignment.Center
            ) {
                if (containerSize.width > 0 && containerSize.height > 0) {
                    val imgW = currentBitmap.width.toFloat()
                    val imgH = currentBitmap.height.toFloat()
                    val contW = containerSize.width.toFloat()
                    val contH = containerSize.height.toFloat()

                    val scale = min(contW / imgW, contH / imgH)
                    val displayedW = imgW * scale
                    val displayedH = imgH * scale
                    val offsetX = (contW - displayedW) / 2f
                    val offsetY = (contH - displayedH) / 2f

                    val imageBitmap = remember(currentBitmap) { currentBitmap.asImageBitmap() }

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(currentBitmap, containerSize) {
                                detectDragGestures(
                                    onDragStart = { touchOffset ->
                                        val screenLeft = offsetX + cropRectNormalized.left * displayedW
                                        val screenTop = offsetY + cropRectNormalized.top * displayedH
                                        val screenRight = offsetX + cropRectNormalized.right * displayedW
                                        val screenBottom = offsetY + cropRectNormalized.bottom * displayedH

                                        val handleRadius = 48.dp.toPx()

                                        activeHandle = when {
                                            Offset(screenLeft, screenTop).minus(touchOffset).getDistance() <= handleRadius -> DragHandle.TOP_LEFT
                                            Offset(screenRight, screenTop).minus(touchOffset).getDistance() <= handleRadius -> DragHandle.TOP_RIGHT
                                            Offset(screenLeft, screenBottom).minus(touchOffset).getDistance() <= handleRadius -> DragHandle.BOTTOM_LEFT
                                            Offset(screenRight, screenBottom).minus(touchOffset).getDistance() <= handleRadius -> DragHandle.BOTTOM_RIGHT
                                            touchOffset.x in screenLeft..screenRight && touchOffset.y in screenTop..screenBottom -> DragHandle.CENTER
                                            else -> DragHandle.NONE
                                        }
                                    },
                                    onDragEnd = { activeHandle = DragHandle.NONE },
                                    onDragCancel = { activeHandle = DragHandle.NONE },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val dxNorm = dragAmount.x / displayedW
                                        val dyNorm = dragAmount.y / displayedH

                                        val minSize = 0.12f // minimum 12% width/height crop limit

                                        when (activeHandle) {
                                            DragHandle.TOP_LEFT -> {
                                                val newLeft = (cropRectNormalized.left + dxNorm).coerceIn(0f, cropRectNormalized.right - minSize)
                                                val newTop = (cropRectNormalized.top + dyNorm).coerceIn(0f, cropRectNormalized.bottom - minSize)
                                                cropRectNormalized = Rect(newLeft, newTop, cropRectNormalized.right, cropRectNormalized.bottom)
                                            }
                                            DragHandle.TOP_RIGHT -> {
                                                val newRight = (cropRectNormalized.right + dxNorm).coerceIn(cropRectNormalized.left + minSize, 1f)
                                                val newTop = (cropRectNormalized.top + dyNorm).coerceIn(0f, cropRectNormalized.bottom - minSize)
                                                cropRectNormalized = Rect(cropRectNormalized.left, newTop, newRight, cropRectNormalized.bottom)
                                            }
                                            DragHandle.BOTTOM_LEFT -> {
                                                val newLeft = (cropRectNormalized.left + dxNorm).coerceIn(0f, cropRectNormalized.right - minSize)
                                                val newBottom = (cropRectNormalized.bottom + dyNorm).coerceIn(cropRectNormalized.top + minSize, 1f)
                                                cropRectNormalized = Rect(newLeft, cropRectNormalized.top, cropRectNormalized.right, newBottom)
                                            }
                                            DragHandle.BOTTOM_RIGHT -> {
                                                val newRight = (cropRectNormalized.right + dxNorm).coerceIn(cropRectNormalized.left + minSize, 1f)
                                                val newBottom = (cropRectNormalized.bottom + dyNorm).coerceIn(cropRectNormalized.top + minSize, 1f)
                                                cropRectNormalized = Rect(cropRectNormalized.left, cropRectNormalized.top, newRight, newBottom)
                                            }
                                            DragHandle.CENTER -> {
                                                val width = cropRectNormalized.width
                                                val height = cropRectNormalized.height
                                                var newLeft = cropRectNormalized.left + dxNorm
                                                var newTop = cropRectNormalized.top + dyNorm

                                                if (newLeft < 0f) newLeft = 0f
                                                if (newLeft + width > 1f) newLeft = 1f - width
                                                if (newTop < 0f) newTop = 0f
                                                if (newTop + height > 1f) newTop = 1f - height

                                                cropRectNormalized = Rect(newLeft, newTop, newLeft + width, newTop + height)
                                            }
                                            DragHandle.NONE -> {}
                                        }
                                    }
                                )
                            }
                    ) {
                        // 1. Draw Image
                        drawImage(
                            image = imageBitmap,
                            dstOffset = androidx.compose.ui.unit.IntOffset(offsetX.toInt(), offsetY.toInt()),
                            dstSize = androidx.compose.ui.unit.IntSize(displayedW.toInt(), displayedH.toInt())
                        )

                        // Screen coordinates of crop box
                        val cropLeft = offsetX + cropRectNormalized.left * displayedW
                        val cropTop = offsetY + cropRectNormalized.top * displayedH
                        val cropRight = offsetX + cropRectNormalized.right * displayedW
                        val cropBottom = offsetY + cropRectNormalized.bottom * displayedH
                        val cropWidth = cropRight - cropLeft
                        val cropHeight = cropBottom - cropTop

                        // 2. Draw Dark Overlay Outside Crop Area
                        val overlayColor = Color.Black.copy(alpha = 0.65f)
                        // Top rectangle
                        drawRect(
                            color = overlayColor,
                            topLeft = Offset(0f, 0f),
                            size = Size(contW, cropTop)
                        )
                        // Bottom rectangle
                        drawRect(
                            color = overlayColor,
                            topLeft = Offset(0f, cropBottom),
                            size = Size(contW, contH - cropBottom)
                        )
                        // Left rectangle
                        drawRect(
                            color = overlayColor,
                            topLeft = Offset(0f, cropTop),
                            size = Size(cropLeft, cropHeight)
                        )
                        // Right rectangle
                        drawRect(
                            color = overlayColor,
                            topLeft = Offset(cropRight, cropTop),
                            size = Size(contW - cropRight, cropHeight)
                        )

                        // 3. Draw Active Crop Border
                        drawRect(
                            color = ApplePrimary,
                            topLeft = Offset(cropLeft, cropTop),
                            size = Size(cropWidth, cropHeight),
                            style = Stroke(width = 2.dp.toPx())
                        )

                        // 4. Draw 3x3 Rule of Thirds Grid Lines
                        val gridColor = Color.White.copy(alpha = 0.4f)
                        val strokeWidth = 1.dp.toPx()
                        // Vertical grid lines
                        drawLine(
                            color = gridColor,
                            start = Offset(cropLeft + cropWidth / 3f, cropTop),
                            end = Offset(cropLeft + cropWidth / 3f, cropBottom),
                            strokeWidth = strokeWidth
                        )
                        drawLine(
                            color = gridColor,
                            start = Offset(cropLeft + 2 * cropWidth / 3f, cropTop),
                            end = Offset(cropLeft + 2 * cropWidth / 3f, cropBottom),
                            strokeWidth = strokeWidth
                        )
                        // Horizontal grid lines
                        drawLine(
                            color = gridColor,
                            start = Offset(cropLeft, cropTop + cropHeight / 3f),
                            end = Offset(cropRight, cropTop + cropHeight / 3f),
                            strokeWidth = strokeWidth
                        )
                        drawLine(
                            color = gridColor,
                            start = Offset(cropLeft, cropTop + 2 * cropHeight / 3f),
                            end = Offset(cropRight, cropTop + 2 * cropHeight / 3f),
                            strokeWidth = strokeWidth
                        )

                        // 5. Draw 4 Thick Corner Handles
                        val handleLength = 22.dp.toPx()
                        val handleThick = 4.dp.toPx()
                        val handleColor = ApplePrimary

                        // Top-Left Corner
                        drawLine(handleColor, Offset(cropLeft - handleThick / 2, cropTop), Offset(cropLeft + handleLength, cropTop), handleThick)
                        drawLine(handleColor, Offset(cropLeft, cropTop - handleThick / 2), Offset(cropLeft, cropTop + handleLength), handleThick)

                        // Top-Right Corner
                        drawLine(handleColor, Offset(cropRight + handleThick / 2, cropTop), Offset(cropRight - handleLength, cropTop), handleThick)
                        drawLine(handleColor, Offset(cropRight, cropTop - handleThick / 2), Offset(cropRight, cropTop + handleLength), handleThick)

                        // Bottom-Left Corner
                        drawLine(handleColor, Offset(cropLeft - handleThick / 2, cropBottom), Offset(cropLeft + handleLength, cropBottom), handleThick)
                        drawLine(handleColor, Offset(cropLeft, cropBottom + handleThick / 2), Offset(cropLeft, cropBottom - handleLength), handleThick)

                        // Bottom-Right Corner
                        drawLine(handleColor, Offset(cropRight + handleThick / 2, cropBottom), Offset(cropRight - handleLength, cropBottom), handleThick)
                        drawLine(handleColor, Offset(cropRight, cropBottom + handleThick / 2), Offset(cropRight, cropBottom - handleLength), handleThick)
                    }
                }
            }

            // Bottom Control Toolbar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Preset Ratio Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val presets = listOf("Full", "Free", "4:3", "16:9", "1:1")
                    presets.forEach { preset ->
                        val isSelected = selectedAspectPreset == preset
                        Surface(
                            onClick = {
                                selectedAspectPreset = preset
                                cropRectNormalized = when (preset) {
                                    "Full" -> Rect(0f, 0f, 1f, 1f)
                                    "4:3" -> Rect(0.1f, 0.15f, 0.9f, 0.75f)
                                    "16:9" -> Rect(0.05f, 0.25f, 0.95f, 0.75f)
                                    "1:1" -> Rect(0.15f, 0.15f, 0.85f, 0.85f)
                                    else -> Rect(0.05f, 0.05f, 0.95f, 0.95f)
                                }
                            },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) ApplePrimary else Color.White.copy(alpha = 0.12f),
                            contentColor = if (isSelected) Color(0xFF121212) else Color.White
                        ) {
                            Text(
                                text = preset,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Reset Button
                    IconButton(
                        onClick = {
                            selectedAspectPreset = "Free"
                            cropRectNormalized = Rect(0.05f, 0.05f, 0.95f, 0.95f)
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset Crop Box",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Confirm Crop Action Button
                Button(
                    onClick = {
                        val cropped = performBitmapCrop(currentBitmap, cropRectNormalized)
                        onCropConfirmed(cropped)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("confirm_crop_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan Now", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

/**
 * Utility function to perform pixel-accurate bitmap cropping based on normalized coordinates.
 */
fun performBitmapCrop(source: Bitmap, cropNormalized: Rect): Bitmap {
    return try {
        val srcW = source.width
        val srcH = source.height

        val startX = (cropNormalized.left * srcW).toInt().coerceIn(0, srcW - 1)
        val startY = (cropNormalized.top * srcH).toInt().coerceIn(0, srcH - 1)
        
        var cropW = (cropNormalized.width * srcW).toInt().coerceIn(1, srcW - startX)
        var cropH = (cropNormalized.height * srcH).toInt().coerceIn(1, srcH - startY)

        if (startX + cropW > srcW) cropW = srcW - startX
        if (startY + cropH > srcH) cropH = srcH - startY

        Bitmap.createBitmap(source, startX, startY, cropW, cropH)
    } catch (e: Exception) {
        source
    }
}
