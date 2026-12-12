package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

@Composable
fun IntervalDial(
  totalSeconds: Int,
  onIntervalCommitted: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val clampedInitial = totalSeconds.coerceIn(10, 1800)
  var mins by remember(clampedInitial) { mutableIntStateOf(clampedInitial / 60) }
  var secs by remember(clampedInitial) { mutableIntStateOf(clampedInitial % 60) }

  val currentTotal = (mins * 60 + secs).coerceIn(10, 1800)

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Digital mm : ss inset readout
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerLow)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
        .padding(vertical = 12.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = "LIVE POLLING DIAL (10s – 30m)",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = (currentTotal / 60).toString().padStart(2, '0'),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "m",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp),
          )
          Text(
            text = ":",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = (currentTotal % 60).toString().padStart(2, '0'),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "s",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp),
          )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "Checks every ${formatIntervalLabel(currentTotal)}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }

    TickDialSlider(
      label = "Minutes",
      value = mins,
      minVal = 0,
      maxVal = 30,
      scaleLabels = listOf(0, 10, 20, 30),
      enabled = true,
      onValueChange = { nextMins ->
        mins = nextMins
        if (nextMins == 30) {
          secs = 0
        } else if (nextMins == 0 && secs < 10) {
          secs = 10
        }
      },
      onValueChangeFinished = {
        val nextTotal = (mins * 60 + secs).coerceIn(10, 1800)
        onIntervalCommitted(nextTotal)
      },
    )

    val secMin = if (mins == 0) 10 else 0
    val secMax = if (mins == 30) 0 else 59
    val secLabels = when {
      mins == 30 -> listOf(0)
      mins == 0 -> listOf(10, 20, 35, 50, 59)
      else -> listOf(0, 15, 30, 45, 59)
    }

    TickDialSlider(
      label = "Seconds",
      value = secs.coerceIn(secMin, secMax.coerceAtLeast(secMin)),
      minVal = secMin,
      maxVal = secMax.coerceAtLeast(secMin),
      scaleLabels = secLabels,
      enabled = mins < 30,
      onValueChange = { nextSecs ->
        secs = if (mins == 0) nextSecs.coerceAtLeast(10) else nextSecs
      },
      onValueChangeFinished = {
        val nextTotal = (mins * 60 + secs).coerceIn(10, 1800)
        onIntervalCommitted(nextTotal)
      },
    )
  }
}

@Composable
private fun TickDialSlider(
  label: String,
  value: Int,
  minVal: Int,
  maxVal: Int,
  scaleLabels: List<Int>,
  enabled: Boolean,
  onValueChange: (Int) -> Unit,
  onValueChangeFinished: () -> Unit,
) {
  val curOnChange by rememberUpdatedState(onValueChange)
  val curOnFinished by rememberUpdatedState(onValueChangeFinished)
  var trackWidthPx by remember { mutableIntStateOf(1) }
  val density = LocalDensity.current
  val thumbRadiusPx = with(density) { 11.dp.toPx() }
  val range = (maxVal - minVal).coerceAtLeast(1)
  val frac = ((value - minVal).toFloat() / range).coerceIn(0f, 1f)

  val primaryColor = MaterialTheme.colorScheme.primary
  val trackBg = MaterialTheme.colorScheme.surfaceContainerLow
  val outlineColor = MaterialTheme.colorScheme.outline
  val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
  val thumbSurface = MaterialTheme.colorScheme.onPrimaryContainer

  fun updateFromX(x: Float) {
    if (!enabled) return
    val usable = (trackWidthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
    val f = ((x - thumbRadiusPx) / usable).coerceIn(0f, 1f)
    val next = (minVal + (f * (maxVal - minVal)).roundToInt()).coerceIn(minVal, maxVal)
    if (next != value) curOnChange(next)
  }

  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Bottom,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
      )
      val usablePx = (trackWidthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
      val thumbCenterX = thumbRadiusPx + frac * usablePx
      val badgeWidthPx = with(density) { 40.dp.toPx() }
      val badgeOffsetX = (thumbCenterX - badgeWidthPx / 2f).coerceIn(0f, (trackWidthPx - badgeWidthPx).coerceAtLeast(0f))
      Box(
        modifier = Modifier
          .weight(1f)
          .padding(start = 12.dp),
      ) {
        Box(
          modifier = Modifier
            .offset { IntOffset(badgeOffsetX.roundToInt(), 0) }
            .width(40.dp)
            .shadow(2.dp, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
            .padding(vertical = 2.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = value.toString().padStart(2, '0'),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }

    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(34.dp)
        .onSizeChanged { trackWidthPx = it.width }
        .pointerInput(enabled, minVal, maxVal) {
          detectTapGestures {
            updateFromX(it.x)
            curOnFinished()
          }
        }
        .pointerInput(enabled, minVal, maxVal) {
          detectHorizontalDragGestures(
            onDragEnd = { if (enabled) curOnFinished() },
            onDragCancel = { if (enabled) curOnFinished() },
          ) { change, _ ->
            change.consume()
            updateFromX(change.position.x)
          }
        },
    ) {
      val r = thumbRadiusPx
      val usable = (size.width - r * 2f).coerceAtLeast(1f)
      val centerY = size.height * 0.44f
      val trackH = 10.dp.toPx()
      val trackTop = centerY - trackH / 2f
      val cx = r + frac * usable

      drawRoundRect(
        color = trackBg,
        topLeft = Offset(r / 2f, trackTop),
        size = Size(size.width - r, trackH),
        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
      )
      drawRoundRect(
        color = outlineColor.copy(alpha = 0.6f),
        topLeft = Offset(r / 2f, trackTop),
        size = Size(size.width - r, trackH),
        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
        style = Stroke(1.dp.toPx()),
      )

      val fillW = (cx - r / 2f).coerceAtLeast(0f)
      if (fillW > 2f && enabled) {
        drawRoundRect(
          brush = Brush.horizontalGradient(listOf(primaryColor.copy(alpha = 0.7f), primaryColor)),
          topLeft = Offset(r / 2f, trackTop + 1.dp.toPx()),
          size = Size(fillW, (trackH - 2.dp.toPx()).coerceAtLeast(1f)),
          cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
        )
      }

      val tickTop = centerY + trackH / 2f + 4.dp.toPx()
      for (i in 0..24) {
        val tx = r + (i / 24f) * usable
        val major = i % 6 == 0
        drawLine(
          color = tickColor,
          start = Offset(tx, tickTop),
          end = Offset(tx, tickTop + if (major) 6.dp.toPx() else 3.dp.toPx()),
          strokeWidth = if (major) 1.3.dp.toPx() else 1.dp.toPx(),
        )
      }

      drawCircle(Color.Black.copy(alpha = 0.25f), r, Offset(cx, centerY + 1.5.dp.toPx()))
      drawCircle(
        color = if (enabled) thumbSurface else outlineColor,
        radius = r,
        center = Offset(cx, centerY),
      )
      drawCircle(
        color = primaryColor.copy(alpha = if (enabled) 0.9f else 0.4f),
        radius = r,
        center = Offset(cx, centerY),
        style = Stroke(1.5.dp.toPx()),
      )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      scaleLabels.forEach {
        Text(
          text = it.toString(),
          fontSize = 11.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

private fun formatIntervalLabel(totalSeconds: Int): String {
  val m = totalSeconds / 60
  val s = totalSeconds % 60
  return buildList {
    if (m > 0) add("${m}m")
    if (s > 0 || m == 0) add("${s}s")
  }.joinToString(" ")
}
