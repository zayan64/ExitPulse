package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalExitPulseStatusColors

@Composable
fun CoordinateRadarCanvas(
  latitude: Double,
  longitude: Double,
  isVpnActive: Boolean,
  isScanning: Boolean,
  modifier: Modifier = Modifier,
) {
  val statusColors = LocalExitPulseStatusColors.current
  val beaconColor = if (isVpnActive) statusColors.vpnSecure else statusColors.directWarning
  val gridColor = statusColors.radarGrid.copy(alpha = 0.45f)
  val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLow

  val transition = rememberInfiniteTransition(label = "radar_pulse")
  val pulseProgress by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = if (isScanning) 1100 else 2400, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "pulse_ring",
  )

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(148.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(surfaceBg),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height

      // Meridian & parallel grid lines
      val verticalSteps = 8
      for (i in 1 until verticalSteps) {
        val x = w * (i / verticalSteps.toFloat())
        drawLine(
          color = gridColor,
          start = Offset(x, 0f),
          end = Offset(x, h),
          strokeWidth = 1.dp.toPx(),
        )
      }
      val horizontalSteps = 4
      for (j in 1 until horizontalSteps) {
        val y = h * (j / horizontalSteps.toFloat())
        drawLine(
          color = gridColor,
          start = Offset(0f, y),
          end = Offset(w, y),
          strokeWidth = 1.dp.toPx(),
        )
      }

      // Equator & Prime Meridian dashed highlights
      val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
      drawLine(
        color = beaconColor.copy(alpha = 0.25f),
        start = Offset(0f, h / 2f),
        end = Offset(w, h / 2f),
        strokeWidth = 1.2.dp.toPx(),
        pathEffect = dashEffect,
      )
      drawLine(
        color = beaconColor.copy(alpha = 0.25f),
        start = Offset(w / 2f, 0f),
        end = Offset(w / 2f, h),
        strokeWidth = 1.2.dp.toPx(),
        pathEffect = dashEffect,
      )

      // Map (lon: -180..180, lat: 90..-90) onto canvas with safe margin
      val normalizedX = ((longitude + 180.0) / 360.0).coerceIn(0.08, 0.92).toFloat()
      val normalizedY = ((90.0 - latitude) / 180.0).coerceIn(0.14, 0.86).toFloat()
      val pinCenter = Offset(x = w * normalizedX, y = h * normalizedY)

      // Radial glow behind exit pin
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(beaconColor.copy(alpha = 0.30f), Color.Transparent),
          center = pinCenter,
          radius = 64.dp.toPx(),
        ),
        radius = 64.dp.toPx(),
        center = pinCenter,
      )

      // Crosshair lines locking onto exit coordinate
      drawLine(
        color = beaconColor.copy(alpha = 0.35f),
        start = Offset(0f, pinCenter.y),
        end = Offset(w, pinCenter.y),
        strokeWidth = 1.dp.toPx(),
      )
      drawLine(
        color = beaconColor.copy(alpha = 0.35f),
        start = Offset(pinCenter.x, 0f),
        end = Offset(pinCenter.x, h),
        strokeWidth = 1.dp.toPx(),
      )

      // Animated pulse rings
      val ringRadius = (10.dp.toPx()) + (38.dp.toPx() * pulseProgress)
      drawCircle(
        color = beaconColor.copy(alpha = (1f - pulseProgress) * 0.65f),
        radius = ringRadius,
        center = pinCenter,
        style = Stroke(width = 2.dp.toPx()),
      )

      // Inner target ring + core dot
      drawCircle(
        color = beaconColor.copy(alpha = 0.5f),
        radius = 12.dp.toPx(),
        center = pinCenter,
        style = Stroke(width = 1.5.dp.toPx()),
      )
      drawCircle(
        color = beaconColor,
        radius = 5.dp.toPx(),
        center = pinCenter,
      )
    }
  }
}
