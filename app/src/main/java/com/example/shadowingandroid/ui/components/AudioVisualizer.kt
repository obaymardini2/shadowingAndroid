package com.example.shadowingandroid.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Composable
fun AudioComparisonGraph(
    referenceData: List<Float>,
    userData: List<Float>,
    modifier: Modifier = Modifier,
    referenceColor: Color = Color.Gray.copy(alpha = 0.5f),
    userColor: Color = Color.Red,
    strokeWidth: Float = 4f
) {
    // Normalize data to fit 0..1 range for drawing
    // We need a common scale for both to compare them accurately
    val allPoints = referenceData + userData
    val maxVal = allPoints.maxOrNull() ?: 1f
    val minVal = 0f // Pitch is usually positive. For visualization, 0 baseline is fine.

    Canvas(modifier = modifier.background(Color.Black.copy(alpha = 0.05f))) {
        val width = size.width
        val height = size.height
        
        // Determine the maximum length to scale X axis
        val maxLen = maxOf(referenceData.size, userData.size).coerceAtLeast(1)
        val stepX = width / maxLen

        fun drawCurve(data: List<Float>, color: Color) {
            if (data.isEmpty()) return

            val path = Path()
            var isFirst = true

            data.forEachIndexed { index, value ->
                val x = index * stepX
                // Invert Y because canvas 0 is top
                // Normalize value: (value - min) / (max - min)
                val normalizedValue = if (maxVal > minVal) (value - minVal) / (maxVal - minVal) else 0f
                val y = height - (normalizedValue * height)

                if (isFirst) {
                    path.moveTo(x, y)
                    isFirst = false
                } else {
                    path.lineTo(x, y)
                }
            }

            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        // Draw Reference (Ghost)
        drawCurve(referenceData, referenceColor)

        // Draw User (Active)
        drawCurve(userData, userColor)
    }
}

@Preview
@Composable
fun PreviewAudioComparisonGraph() {
    MaterialTheme {
        Box(modifier = Modifier.fillMaxWidth().height(200.dp)) {
            AudioComparisonGraph(
                referenceData = listOf(100f, 200f, 150f, 300f, 250f, 100f),
                userData = listOf(100f, 180f, 160f, 280f, 250f, 120f, 100f) // Slightly different
            )
        }
    }
}


