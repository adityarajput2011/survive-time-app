package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerGlow
import com.example.ui.theme.ElectricBlueCta
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.NeonCtaGlow
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.NeonInputFocusBorder
import com.example.ui.theme.NeonInputFocusGlow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Renders a tight, thin outer neon edge glow (`0 0 8px` / `0 0 10px` equivalent)
 * without wide cloudy halos.
 */
fun Modifier.neonOuterGlow(
  glowColor: Color,
  cornerRadius: Dp = 18.dp,
  spread: Dp = 4.dp,
  layers: Int = 3,
): Modifier {
  if (glowColor.alpha <= 0.001f || spread <= 0.dp) return this
  return drawBehind {
    val baseCornerPx = cornerRadius.toPx()
    val spreadPx = spread.toPx()
    val steps = layers.coerceAtLeast(1)
    for (i in steps downTo 1) {
      val fraction = i.toFloat() / steps.toFloat()
      val expand = spreadPx * fraction
      val layerAlpha = glowColor.alpha * (1f - fraction * 0.65f) * 0.45f
      drawRoundRect(
        color = glowColor.copy(alpha = layerAlpha.coerceIn(0f, 1f)),
        topLeft = Offset(-expand, -expand),
        size = Size(size.width + expand * 2f, size.height + expand * 2f),
        cornerRadius = CornerRadius(baseCornerPx + expand, baseCornerPx + expand),
      )
    }
  }
}

/**
 * Sharp thin neon card container:
 * - Surface: #050d18
 * - Border: 1.dp rgba(45, 195, 255, 0.35)
 * - Very subtle tight outer glow: 0 0 8px rgba(14, 165, 233, 0.14)
 * - No thick inset blur
 */
@Composable
fun NeonGlowCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 18.dp,
  containerColor: Color = NeonCard,
  borderColor: Color = NeonCardBorder,
  borderWidth: Dp = 1.dp,
  outerGlowColor: Color = NeonCardOuterGlow,
  @Suppress("UNUSED_PARAMETER") innerGlowColor: Color = Color.Transparent,
  onClick: (() -> Unit)? = null,
  enabled: Boolean = true,
  content: @Composable () -> Unit,
) {
  val shape = RoundedCornerShape(cornerRadius)
  val styledModifier = modifier.neonOuterGlow(
    glowColor = outerGlowColor,
    cornerRadius = cornerRadius,
    spread = 4.dp,
    layers = 3,
  )

  if (onClick != null) {
    Surface(
      onClick = onClick,
      enabled = enabled,
      shape = shape,
      color = containerColor,
      border = BorderStroke(borderWidth, borderColor),
      modifier = styledModifier,
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        content()
      }
    }
  } else {
    Surface(
      shape = shape,
      color = containerColor,
      border = BorderStroke(borderWidth, borderColor),
      modifier = styledModifier,
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        content()
      }
    }
  }
}

/**
 * Primary CTA button:
 * - Smooth gradient: #38bdf8 to #2563eb
 * - Tight 0 0 10px rgba(56, 189, 248, 0.25) shadow, no thick bloom
 */
@Composable
fun NeonPrimaryCtaButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  isLoading: Boolean = false,
  cornerRadius: Dp = 14.dp,
  contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
  content: @Composable RowScope.() -> Unit,
) {
  val shape = RoundedCornerShape(cornerRadius)
  val activeBrush = Brush.horizontalGradient(
    colors = if (enabled && !isLoading) {
      listOf(ElectricCyanBright, ElectricBlueCta)
    } else {
      listOf(ElectricCyanBright.copy(alpha = 0.4f), ElectricBlueCta.copy(alpha = 0.4f))
    }
  )

  Surface(
    onClick = onClick,
    enabled = enabled && !isLoading,
    shape = shape,
    color = Color.Transparent,
    border = BorderStroke(
      width = 1.dp,
      color = if (enabled && !isLoading) ElectricCyanBright.copy(alpha = 0.65f) else ElectricCyanBright.copy(alpha = 0.25f),
    ),
    modifier = modifier
      .heightIn(min = 50.dp)
      .then(
        if (enabled && !isLoading) {
          Modifier
            .neonOuterGlow(
              glowColor = NeonCtaGlow,
              cornerRadius = cornerRadius,
              spread = 5.dp,
              layers = 3,
            )
            .shadow(
              elevation = 4.dp,
              shape = shape,
              ambientColor = NeonCtaGlow,
              spotColor = NeonCtaGlow,
            )
        } else {
          Modifier
        }
      ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 50.dp)
        .clip(shape)
        .background(activeBrush)
        .padding(contentPadding),
      contentAlignment = Alignment.Center,
    ) {
      if (isLoading) {
        CircularProgressIndicator(
          modifier = Modifier.size(22.dp),
          color = Color.White,
          strokeWidth = 2.4.dp,
        )
      } else {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          content = content,
        )
      }
    }
  }
}

/**
 * Danger / Logout button:
 * - Dark maroon fill: #180709
 * - Crisp 1px red border: rgba(239, 68, 68, 0.55)
 * - No wide red blur
 */
@Composable
fun NeonDangerButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  cornerRadius: Dp = 14.dp,
  content: @Composable RowScope.() -> Unit,
) {
  val shape = RoundedCornerShape(cornerRadius)
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = shape,
    color = DangerBg,
    border = BorderStroke(1.dp, DangerBorder),
    modifier = modifier
      .heightIn(min = 50.dp)
      .neonOuterGlow(
        glowColor = DangerGlow,
        cornerRadius = cornerRadius,
        spread = 3.5.dp,
        layers = 2,
      ),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 50.dp)
        .padding(horizontal = 20.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      content = content,
    )
  }
}

@Composable
fun neonInputFieldColors(
  focusedContainerColor: Color = NeonInputFill,
  unfocusedContainerColor: Color = NeonInputFill,
): TextFieldColors = OutlinedTextFieldDefaults.colors(
  focusedBorderColor = NeonInputFocusBorder,
  unfocusedBorderColor = NeonCardBorder,
  focusedLabelColor = ElectricCyanBright,
  unfocusedLabelColor = TextSecondary,
  focusedTextColor = TextPrimary,
  unfocusedTextColor = TextPrimary,
  cursorColor = ElectricCyanBright,
  focusedContainerColor = focusedContainerColor,
  unfocusedContainerColor = unfocusedContainerColor,
)

/**
 * Dark-filled input (#06101c) with thin 1px border and subtle cyan focus ring only on focus.
 */
@Composable
fun NeonOutlinedTextField(
  value: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  singleLine: Boolean = true,
  label: (@Composable () -> Unit)? = null,
  placeholder: (@Composable () -> Unit)? = null,
  leadingIcon: (@Composable () -> Unit)? = null,
  trailingIcon: (@Composable () -> Unit)? = null,
  visualTransformation: VisualTransformation = VisualTransformation.None,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  keyboardActions: KeyboardActions = KeyboardActions.Default,
  cornerRadius: Dp = 14.dp,
  colors: TextFieldColors = neonInputFieldColors(),
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()
  val shape: Shape = RoundedCornerShape(cornerRadius)

  Box(
    modifier = modifier.then(
      if (isFocused) {
        Modifier.neonOuterGlow(
          glowColor = NeonInputFocusGlow,
          cornerRadius = cornerRadius,
          spread = 3.5.dp,
          layers = 2,
        )
      } else {
        Modifier
      }
    )
  ) {
    OutlinedTextField(
      value = value,
      onValueChange = onValueChange,
      enabled = enabled,
      singleLine = singleLine,
      label = label,
      placeholder = placeholder,
      leadingIcon = leadingIcon,
      trailingIcon = trailingIcon,
      visualTransformation = visualTransformation,
      keyboardOptions = keyboardOptions,
      keyboardActions = keyboardActions,
      interactionSource = interactionSource,
      shape = shape,
      colors = colors,
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

/**
 * Fetch-only refresh button with in-flight disable guard and smooth spin animation.
 * Preserves the standard 48.dp Material IconButton touch target.
 */
@Composable
fun SpinningRefreshIconButton(
  isRefreshing: Boolean,
  onClick: () -> Unit,
  contentDescription: String,
  tint: Color = ElectricCyanBright,
  modifier: Modifier = Modifier,
  boxed: Boolean = false,
  boxColor: Color = NeonInputFill,
  boxBorderColor: Color = NeonCardBorder,
  iconPadding: Dp = 8.dp,
  cornerRadius: Dp = 10.dp,
) {
  val rotation = if (isRefreshing) {
    val infiniteTransition = rememberInfiniteTransition(label = "refresh_spin")
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 750, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "refresh_rotation",
    ).value
  } else {
    0f
  }

  IconButton(
    onClick = onClick,
    enabled = !isRefreshing,
    modifier = modifier,
  ) {
    val effectiveTint = if (isRefreshing) tint.copy(alpha = 0.72f) else tint
    if (boxed) {
      Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = boxColor,
        border = BorderStroke(1.dp, boxBorderColor),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = contentDescription,
          tint = effectiveTint,
          modifier = Modifier
            .padding(iconPadding)
            .rotate(rotation),
        )
      }
    } else {
      Icon(
        imageVector = Icons.Filled.Refresh,
        contentDescription = contentDescription,
        tint = effectiveTint,
        modifier = Modifier.rotate(rotation),
      )
    }
  }
}
