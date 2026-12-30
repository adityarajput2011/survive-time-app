package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DeepNeonBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.TextSecondary

@Composable
fun PulseReticleLogo(
  modifier: Modifier = Modifier,
  reticleSize: Dp = 36.dp,
  showTitle: Boolean = true,
  subtitle: String? = null,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "reticle_pulse")
  val pulseScale by infiniteTransition.animateFloat(
    initialValue = 0.72f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulse_scale",
  )
  val pulseAlpha by infiniteTransition.animateFloat(
    initialValue = 0.3f,
    targetValue = 0.9f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulse_alpha",
  )

  Row(
    modifier = modifier.semantics { contentDescription = "Survive Time Pulse Reticle Logo" },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Canvas(modifier = Modifier.size(reticleSize)) {
      val center = Offset(size.width / 2f, size.height / 2f)
      val outerRadius = size.minDimension * 0.44f
      val midRadius = size.minDimension * 0.28f
      val stroke = size.minDimension * 0.065f

      drawCircle(
        color = ElectricCyan.copy(alpha = pulseAlpha * 0.4f),
        radius = outerRadius * (0.92f + 0.1f * pulseScale),
        center = center,
        style = Stroke(width = stroke * 0.75f),
      )

      drawCircle(
        color = DeepNeonBlue,
        radius = outerRadius * 0.84f,
        center = center,
        style = Stroke(width = stroke),
      )

      val tickInner = outerRadius * 0.56f
      val tickOuter = outerRadius * 1.02f
      listOf(
        Offset(center.x, center.y - tickOuter) to Offset(center.x, center.y - tickInner),
        Offset(center.x, center.y + tickInner) to Offset(center.x, center.y + tickOuter),
        Offset(center.x - tickOuter, center.y) to Offset(center.x - tickInner, center.y),
        Offset(center.x + tickInner, center.y) to Offset(center.x + tickOuter, center.y),
      ).forEach { (start, end) ->
        drawLine(
          color = ElectricCyan,
          start = start,
          end = end,
          strokeWidth = stroke * 0.85f,
          cap = StrokeCap.Round,
        )
      }

      drawCircle(
        color = ElectricCyan.copy(alpha = 0.25f * pulseAlpha),
        radius = midRadius * (0.85f + 0.28f * pulseScale),
        center = center,
      )
      drawCircle(
        color = ElectricCyanBright,
        radius = size.minDimension * 0.11f,
        center = center,
      )
    }

    if (showTitle) {
      Column {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "SURVIVE",
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.Bold,
              color = Color.White,
            ),
          )
          Text(
            text = "TIME",
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.Bold,
              color = ElectricCyan,
            ),
          )
        }
        if (subtitle != null) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
          )
        }
      }
    }
  }
}
