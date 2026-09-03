package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun GoogleLogoIcon(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    val bluePath = remember {
        PathParser().parsePathString("M23.49,12.27 C23.49,11.48 23.42,10.73 23.3,10 L12,10 L12,14.51 L18.47,14.51 C18.18,15.99 17.31,17.24 16.02,18.08 L16.02,21.09 L19.95,21.09 C22.25,18.97 23.49,15.89 23.49,12.27 Z").toPath()
    }
    val greenPath = remember {
        PathParser().parsePathString("M12,24 C15.24,24 17.96,22.92 19.95,21.09 L16.02,18.08 C14.94,18.8 13.58,19.24 12,19.24 C8.87,19.24 6.22,17.13 5.27,14.29 L1.22,14.29 L1.22,17.43 C3.22,21.4 7.31,24 12,24 Z").toPath()
    }
    val yellowPath = remember {
        PathParser().parsePathString("M5.27,14.29 C5.02,13.54 4.88,12.74 4.88,11.91 C4.88,11.08 5.02,10.28 5.27,9.53 L5.27,6.39 L1.22,6.39 C0.44,7.94 0,9.68 0,11.91 C0,14.14 0.44,15.88 1.22,17.43 L5.27,14.29 Z").toPath()
    }
    val redPath = remember {
        PathParser().parsePathString("M12,4.75 C13.77,4.75 15.35,5.36 16.6,6.55 L20.03,3.12 C17.95,1.19 15.24,0 12,0 C7.31,0 3.22,2.6 1.22,6.39 L5.27,9.53 C6.22,6.69 8.87,4.75 12,4.75 Z").toPath()
    }

    Canvas(modifier = modifier.size(size)) {
        val scaleX = this.size.width / 24f
        val scaleY = this.size.height / 24f

        scale(scaleX, scaleY, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(path = redPath, color = Color(0xFFEA4335))
            drawPath(path = yellowPath, color = Color(0xFFFBBC05))
            drawPath(path = greenPath, color = Color(0xFF34A853))
            drawPath(path = bluePath, color = Color(0xFF4285F4))
        }
    }
}
