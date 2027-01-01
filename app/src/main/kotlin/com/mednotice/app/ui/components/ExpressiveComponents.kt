package com.mednotice.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.mednotice.app.ui.theme.MedNoticeExpressiveMotion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Material 3 Expressive organic scalloped/cookie polygon shape (soft radial waves)
 * used for expressive badges, celebratory checkmarks, and subtle hero surface motifs.
 */
fun ExpressiveScallopShape(
  lobes: Int = 8,
  amplitudeFraction: Float = 0.085f,
): GenericShape = GenericShape { size, _ ->
  val cx = size.width / 2f
  val cy = size.height / 2f
  val baseRadius = (minOf(size.width, size.height) / 2f) * (1f - amplitudeFraction)
  val amp = (minOf(size.width, size.height) / 2f) * amplitudeFraction
  val steps = lobes * 16
  for (i in 0..steps) {
    val angle = (2.0 * PI * i) / steps
    val r = baseRadius + amp * cos(lobes * angle).toFloat()
    val x = cx + r * cos(angle).toFloat()
    val y = cy + r * sin(angle).toFloat()
    if (i == 0) moveTo(x, y) else lineTo(x, y)
  }
  close()
}

/**
 * Material 3 Expressive connected button group with spring-morphing corner radii
 * powered by [MaterialTheme.motionScheme].
 */
data class ExpressiveSegmentOption<T>(
  val value: T,
  val label: String,
  val icon: ImageVector? = null,
)

@Composable
fun <T> ExpressiveConnectedButtonGroup(
  options: List<ExpressiveSegmentOption<T>>,
  selected: T,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
  fillMaxWidth: Boolean = false,
) {
  val spatialSpec = MedNoticeExpressiveMotion.fastSpatialSpec<Dp>()
  val colorSpec = MedNoticeExpressiveMotion.fastEffectsSpec<Color>()

  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    options.forEachIndexed { index, option ->
      val isSelected = option.value == selected
      val isFirst = index == 0
      val isLast = index == options.lastIndex

      val startRadius by animateDpAsState(
        targetValue = if (isFirst || isSelected) 20.dp else 8.dp,
        animationSpec = spatialSpec,
        label = "seg_start_$index",
      )
      val endRadius by animateDpAsState(
        targetValue = if (isLast || isSelected) 20.dp else 8.dp,
        animationSpec = spatialSpec,
        label = "seg_end_$index",
      )
      val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = colorSpec,
        label = "seg_bg_$index",
      )
      val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
          MaterialTheme.colorScheme.onPrimary
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = colorSpec,
        label = "seg_fg_$index",
      )

      val shape = RoundedCornerShape(
        topStart = startRadius,
        bottomStart = startRadius,
        topEnd = endRadius,
        bottomEnd = endRadius,
      )

      Surface(
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        modifier = (if (fillMaxWidth) Modifier.weight(1f) else Modifier)
          .clip(shape)
          .clickable { onSelect(option.value) },
      ) {
        Row(
          modifier = Modifier.padding(
            horizontal = if (fillMaxWidth) 10.dp else 14.dp,
            vertical = 9.dp,
          ),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
          if (option.icon != null) {
            Icon(
              imageVector = option.icon,
              contentDescription = null,
              tint = contentColor,
              modifier = Modifier.size(16.dp),
            )
          }
          Text(
            text = option.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

/**
 * Expressive thick-stroke progress ring with spring-driven progress fill and soft scalloped
 * center emblem when complete.
 */
@Composable
fun ExpressiveProgressRing(
  progress: Float,
  isComplete: Boolean,
  indicatorColor: Color,
  trackColor: Color,
  completeEmblemColor: Color,
  modifier: Modifier = Modifier,
  strokeWidth: Dp = 8.dp,
  centerContent: @Composable BoxScope.() -> Unit,
) {
  val animatedProgress by animateFloatAsState(
    targetValue = progress.coerceIn(0f, 1f),
    animationSpec = MedNoticeExpressiveMotion.defaultSpatialSpec(),
    label = "expressive_ring_progress",
  )

  Box(
    modifier = modifier,
    contentAlignment = Alignment.Center,
  ) {
    if (isComplete) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(2.dp)
          .clip(ExpressiveScallopShape(lobes = 10, amplitudeFraction = 0.08f))
          .background(completeEmblemColor),
      )
    } else {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(size.width - strokePx, size.height - strokePx)
        val topLeft = Offset(inset, inset)

        drawArc(
          color = trackColor,
          startAngle = 0f,
          sweepAngle = 360f,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )

        val sweep = (animatedProgress * 360f).coerceIn(0f, 360f)
        if (sweep > 0.5f) {
          drawArc(
            color = indicatorColor,
            startAngle = -90f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
          )
        }
      }
    }
    centerContent()
  }
}
