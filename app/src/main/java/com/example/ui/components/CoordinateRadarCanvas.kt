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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalExitPulseStatusColors

/**
 * Simplified offline equirectangular world continent polygons in (lon, lat) degrees.
 * Uses the exact same (lon: -180..180, lat: 90..-90) projection as the exit coordinate pin.
 */
private val WorldContinents: List<List<Pair<Float, Float>>> = listOf(
  // North America + Central America
  listOf(
    -168f to 66f, -162f to 70f, -140f to 70f, -125f to 72f, -95f to 74f, -80f to 70f,
    -64f to 62f, -55f to 52f, -66f to 45f, -75f to 36f, -81f to 25f, -83f to 30f,
    -90f to 29f, -97f to 26f, -96f to 19f, -88f to 21f, -84f to 10f, -78f to 8f,
    -83f to 8f, -92f to 14f, -105f to 20f, -112f to 28f, -117f to 32f, -124f to 40f,
    -125f to 49f, -135f to 57f, -152f to 60f, -165f to 55f,
  ),
  // Greenland
  listOf(
    -52f to 60f, -43f to 60f, -20f to 70f, -18f to 81f, -35f to 83f, -60f to 81f,
    -70f to 76f, -56f to 68f,
  ),
  // South America
  listOf(
    -78f to 9f, -72f to 12f, -62f to 10f, -50f to 1f, -35f to -6f, -38f to -14f,
    -41f to -22f, -49f to -28f, -54f to -34f, -62f to -41f, -67f to -50f, -69f to -55f,
    -75f to -52f, -73f to -40f, -71f to -30f, -70f to -18f, -77f to -12f, -81f to -5f,
    -79f to 2f,
  ),
  // Europe
  listOf(
    -9f to 37f, -9f to 43f, -2f to 43f, -4f to 48f, 2f to 51f, 8f to 54f, 8f to 57f,
    5f to 61f, 15f to 69f, 28f to 71f, 42f to 68f, 60f to 68f, 58f to 52f, 46f to 44f,
    38f to 45f, 29f to 41f, 23f to 37f, 16f to 38f, 12f to 44f, 5f to 43f, 0f to 38f,
    -5f to 36f,
  ),
  // UK & Ireland
  listOf(
    -6f to 50f, 1f to 51f, -2f to 58f, -7f to 57f,
  ),
  // Africa
  listOf(
    -17f to 15f, -13f to 28f, -6f to 36f, 10f to 37f, 25f to 32f, 33f to 31f,
    38f to 21f, 43f to 12f, 51f to 12f, 49f to 4f, 41f to -2f, 40f to -11f,
    35f to -20f, 33f to -26f, 26f to -34f, 18f to -35f, 15f to -26f, 12f to -16f,
    9f to -1f, 8f to 4f, 2f to 6f, -8f to 5f, -15f to 10f,
  ),
  // Madagascar
  listOf(
    44f to -25f, 47f to -25f, 50f to -15f, 49f to -12f, 44f to -17f,
  ),
  // Asia (including Middle East, India, Southeast Asia, East Asia, Siberia)
  listOf(
    29f to 41f, 36f to 37f, 35f to 30f, 43f to 13f, 54f to 17f, 60f to 22f,
    56f to 26f, 62f to 25f, 68f to 23f, 72f to 20f, 75f to 12f, 77f to 8f,
    80f to 13f, 86f to 20f, 91f to 22f, 97f to 16f, 100f to 13f, 103f to 2f,
    105f to 9f, 109f to 13f, 107f to 20f, 114f to 22f, 121f to 25f, 122f to 31f,
    119f to 37f, 126f to 35f, 129f to 35f, 131f to 42f, 140f to 48f, 142f to 55f,
    155f to 59f, 162f to 60f, 178f to 66f, 170f to 70f, 140f to 73f, 105f to 76f,
    72f to 72f, 60f to 68f, 58f to 52f, 46f to 44f, 38f to 45f,
  ),
  // Japan
  listOf(
    130f to 31f, 136f to 34f, 141f to 38f, 145f to 44f, 141f to 45f, 139f to 40f,
    133f to 35f,
  ),
  // Sumatra / Java / Borneo (Maritime SE Asia)
  listOf(
    96f to 5f, 105f to -6f, 114f to -8f, 118f to -4f, 118f to 4f, 109f to 2f, 104f to -2f,
  ),
  // Australia
  listOf(
    114f to -22f, 122f to -17f, 131f to -12f, 136f to -12f, 142f to -11f,
    146f to -18f, 153f to -26f, 151f to -34f, 145f to -38f, 138f to -35f,
    130f to -32f, 122f to -34f, 115f to -34f, 114f to -28f,
  ),
  // New Zealand
  listOf(
    167f to -46f, 173f to -41f, 178f to -37f, 175f to -35f, 171f to -42f, 166f to -45f,
  ),
)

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
  val gridColor = statusColors.radarGrid.copy(alpha = 0.35f)
  val landFillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
  val landStrokeColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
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
      .aspectRatio(2f)
      .heightIn(min = 160.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(surfaceBg),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val padX = w * 0.03f
      val padY = h * 0.05f
      val mapW = w - (padX * 2f)
      val mapH = h - (padY * 2f)

      fun project(lon: Double, lat: Double): Offset {
        val clampedLon = lon.coerceIn(-180.0, 180.0)
        val clampedLat = lat.coerceIn(-85.0, 85.0)
        val x = padX + (((clampedLon + 180.0) / 360.0) * mapW).toFloat()
        val y = padY + (((90.0 - clampedLat) / 180.0) * mapH).toFloat()
        return Offset(x, y)
      }

      // Meridian & parallel grid lines (every 45° lon, 45° lat)
      val verticalSteps = 8
      for (i in 0..verticalSteps) {
        val x = padX + mapW * (i / verticalSteps.toFloat())
        drawLine(
          color = gridColor,
          start = Offset(x, padY),
          end = Offset(x, h - padY),
          strokeWidth = 0.8.dp.toPx(),
        )
      }
      val horizontalSteps = 4
      for (j in 0..horizontalSteps) {
        val y = padY + mapH * (j / horizontalSteps.toFloat())
        drawLine(
          color = gridColor,
          start = Offset(padX, y),
          end = Offset(w - padX, y),
          strokeWidth = 0.8.dp.toPx(),
        )
      }

      // Equator & Prime Meridian dashed highlights
      val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
      val origin = project(0.0, 0.0)
      drawLine(
        color = beaconColor.copy(alpha = 0.22f),
        start = Offset(padX, origin.y),
        end = Offset(w - padX, origin.y),
        strokeWidth = 1.dp.toPx(),
        pathEffect = dashEffect,
      )
      drawLine(
        color = beaconColor.copy(alpha = 0.22f),
        start = Offset(origin.x, padY),
        end = Offset(origin.x, h - padY),
        strokeWidth = 1.dp.toPx(),
        pathEffect = dashEffect,
      )

      // Offline vector world map silhouettes aligned 1:1 with (lon, lat)
      WorldContinents.forEach { polygon ->
        if (polygon.isNotEmpty()) {
          val path = Path().apply {
            val first = project(polygon.first().first.toDouble(), polygon.first().second.toDouble())
            moveTo(first.x, first.y)
            for (k in 1 until polygon.size) {
              val pt = project(polygon[k].first.toDouble(), polygon[k].second.toDouble())
              lineTo(pt.x, pt.y)
            }
            close()
          }
          drawPath(path = path, color = landFillColor, style = Fill)
          drawPath(path = path, color = landStrokeColor, style = Stroke(width = 1.dp.toPx()))
        }
      }

      // Exact projected exit coordinate pin
      val pinCenter = project(longitude, latitude)

      // Radial glow behind exit pin
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(beaconColor.copy(alpha = 0.34f), Color.Transparent),
          center = pinCenter,
          radius = 54.dp.toPx(),
        ),
        radius = 54.dp.toPx(),
        center = pinCenter,
      )

      // Crosshair lines locking onto exit coordinate
      drawLine(
        color = beaconColor.copy(alpha = 0.38f),
        start = Offset(padX, pinCenter.y),
        end = Offset(w - padX, pinCenter.y),
        strokeWidth = 1.dp.toPx(),
      )
      drawLine(
        color = beaconColor.copy(alpha = 0.38f),
        start = Offset(pinCenter.x, padY),
        end = Offset(pinCenter.x, h - padY),
        strokeWidth = 1.dp.toPx(),
      )

      // Animated pulse rings
      val ringRadius = (8.dp.toPx()) + (32.dp.toPx() * pulseProgress)
      drawCircle(
        color = beaconColor.copy(alpha = (1f - pulseProgress) * 0.65f),
        radius = ringRadius,
        center = pinCenter,
        style = Stroke(width = 1.8.dp.toPx()),
      )

      // Inner target ring + core dot
      drawCircle(
        color = beaconColor.copy(alpha = 0.55f),
        radius = 10.dp.toPx(),
        center = pinCenter,
        style = Stroke(width = 1.5.dp.toPx()),
      )
      drawCircle(
        color = beaconColor,
        radius = 4.5.dp.toPx(),
        center = pinCenter,
      )
    }
  }
}
