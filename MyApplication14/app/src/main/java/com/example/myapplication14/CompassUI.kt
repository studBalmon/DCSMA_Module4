package com.example.myapplication14

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CompassUI(azimuth: Float) {
    val animatedAngle by animateFloatAsState(
        targetValue = azimuth,
        animationSpec = tween(durationMillis = 500, easing = LinearEasing),
        label = "compass_rotation"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Компас",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black,
            modifier = Modifier.padding(top = 32.dp)
        )

        Spacer(modifier = Modifier.weight(1f))

        Box(
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            CompassNeedle(angle = animatedAngle)

            Text(
                text = "N",
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Red,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-48).dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Азимут: ${azimuth.toInt()}°",
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
fun CompassNeedle(angle: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val radius = size.minDimension / 2
        val center = Offset(radius, radius)

        drawCircle(
            color = Color.DarkGray,
            radius = radius,
            center = center
        )

        val arrowLength = radius * 0.8f
        val arrowWidth = arrowLength * 0.2f

        val northPath = Path().apply {
            moveTo(center.x, center.y - arrowLength)
            lineTo(center.x - arrowWidth / 2, center.y)
            lineTo(center.x + arrowWidth / 2, center.y)
            close()
        }

        val southPath = Path().apply {
            moveTo(center.x, center.y + arrowLength)
            lineTo(center.x - arrowWidth / 2, center.y)
            lineTo(center.x + arrowWidth / 2, center.y)
            close()
        }

        rotate(degrees = -angle, pivot = center) {
            drawPath(northPath, color = Color.Red)
            drawPath(southPath, color = Color.White)
        }

        drawCircle(
            color = Color.Red,
            radius = arrowWidth / 2,
            center = center
        )
    }
}