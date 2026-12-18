package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonYellow
import com.example.ui.theme.VoidBlack

@Composable
fun ChromaticGlitchText(
  text: String,
  style: TextStyle,
  modifier: Modifier = Modifier,
  coreColor: Color = NeonMagenta,
  leftColor: Color = NeonCyan,
  rightColor: Color = NeonYellow,
  blink: Boolean = false,
  offsetDp: Dp = 2.dp,
  textAlign: TextAlign = TextAlign.Center,
) {
  val alpha = if (blink) {
    val transition = rememberInfiniteTransition(label = "glitch_blink")
    val anim by transition.animateFloat(
      initialValue = 1f,
      targetValue = 0.28f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 150),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "glitch_blink_alpha",
    )
    anim
  } else {
    1f
  }

  Box(
    modifier = modifier.alpha(alpha),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = style,
      color = leftColor.copy(alpha = 0.85f),
      textAlign = textAlign,
      modifier = Modifier.offset {
        val px = offsetDp.roundToPx()
        IntOffset(px, px)
      },
    )
    Text(
      text = text,
      style = style,
      color = rightColor.copy(alpha = 0.85f),
      textAlign = textAlign,
      modifier = Modifier.offset {
        val px = offsetDp.roundToPx()
        IntOffset(-px, -px)
      },
    )
    Text(
      text = text,
      style = style,
      color = coreColor,
      textAlign = textAlign,
    )
  }
}

@Composable
fun CyberPrimaryButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = NeonCyan,
  contentColor: Color = VoidBlack,
  testTag: String,
  content: @Composable RowScope.() -> Unit,
) {
  Button(
    onClick = onClick,
    modifier = modifier
      .defaultMinSize(minHeight = 52.dp)
      .testTag(testTag),
    shape = MaterialTheme.shapes.medium,
    colors = ButtonDefaults.buttonColors(
      containerColor = containerColor,
      contentColor = contentColor,
    ),
    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
    content = content,
  )
}

@Composable
fun CyberSecondaryButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  borderColor: Color = NeonCyan.copy(alpha = 0.7f),
  contentColor: Color = NeonCyan,
  testTag: String,
  content: @Composable RowScope.() -> Unit,
) {
  OutlinedButton(
    onClick = onClick,
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .testTag(testTag),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.5.dp, borderColor),
    colors = ButtonDefaults.outlinedButtonColors(
      containerColor = CyberSurface.copy(alpha = 0.85f),
      contentColor = contentColor,
    ),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content = content,
  )
}

@Composable
fun CyberHudIconButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
  tint: Color = NeonCyan,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.small,
    color = CyberSurface.copy(alpha = 0.85f),
    border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
  ) {
    IconButton(
      onClick = onClick,
      modifier = Modifier.testTag(testTag),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = tint,
      )
    }
  }
}
