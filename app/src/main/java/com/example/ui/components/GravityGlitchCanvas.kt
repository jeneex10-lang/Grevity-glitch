package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.example.game.CollectibleKind
import com.example.game.ObstacleKind
import com.example.game.RenderWorldSnapshot
import com.example.ui.theme.CyberDeep
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NeonYellow
import com.example.ui.theme.VoidBlack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun GravityGlitchCanvas(
  snapshot: RenderWorldSnapshot,
  renderTick: Long,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.fillMaxSize()) {
    // Read renderTick so Compose invalidates the draw phase at 60-120Hz
    @Suppress("UNUSED_VARIABLE")
    val tick = renderTick

    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@Canvas

    val shakePx = snapshot.shakeIntensity * h * 0.016f
    val shakeX = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f
    val shakeY = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f

    translate(left = shakeX, top = shakeY) {
      drawBackdrop(w, h, snapshot)
      drawMagneticRails(w, h, snapshot)
      drawTrail(h, snapshot)
      drawCollectibles(h, snapshot)
      drawObstacles(h, snapshot)
      drawPlayerCore(h, snapshot)
      drawParticles(h, snapshot)
      drawScanlinesAndGlitchBars(w, h, snapshot)
    }
  }
}

private fun DrawScope.drawBackdrop(w: Float, h: Float, snapshot: RenderWorldSnapshot) {
  val accent = snapshot.activeGlitch?.accentColor ?: NeonCyan
  drawRect(
    brush = Brush.verticalGradient(
      colors = listOf(VoidBlack, CyberDeep, VoidBlack),
    ),
    size = Size(w, h),
  )

  // Subtle radial horizon aura
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(accent.copy(alpha = 0.10f), Color.Transparent),
      center = Offset(w * 0.5f, h * 0.5f),
      radius = maxOf(w, h) * 0.6f,
    ),
    radius = maxOf(w, h) * 0.6f,
    center = Offset(w * 0.5f, h * 0.5f),
  )

  // Scrolling cyber grid
  val stepPx = h * 0.16f
  val scrollPx = snapshot.gridScroll * h
  val gridColor = accent.copy(alpha = 0.08f)

  var gx = -scrollPx
  while (gx < w + stepPx) {
    drawLine(
      color = gridColor,
      start = Offset(gx, h * 0.085f),
      end = Offset(gx, h * 0.915f),
      strokeWidth = 1.5f,
    )
    gx += stepPx
  }

  var gy = h * 0.085f + stepPx * 0.5f
  while (gy < h * 0.915f) {
    drawLine(
      color = gridColor,
      start = Offset(0f, gy),
      end = Offset(w, gy),
      strokeWidth = 1.2f,
    )
    gy += stepPx
  }
}

private fun DrawScope.drawMagneticRails(w: Float, h: Float, snapshot: RenderWorldSnapshot) {
  val topY = h * 0.085f
  val bottomY = h * 0.915f
  val glitchAccent = snapshot.activeGlitch?.accentColor
  val topActive = snapshot.gravityDir < 0
  val topColor = glitchAccent ?: if (topActive) NeonCyan else NeonViolet.copy(alpha = 0.55f)
  val bottomColor = glitchAccent ?: if (!topActive) NeonCyan else NeonViolet.copy(alpha = 0.55f)

  // Top zone tint
  drawRect(
    brush = Brush.verticalGradient(
      colors = listOf(topColor.copy(alpha = 0.18f), Color.Transparent),
      startY = 0f,
      endY = topY,
    ),
    topLeft = Offset.Zero,
    size = Size(w, topY),
  )

  // Bottom zone tint
  drawRect(
    brush = Brush.verticalGradient(
      colors = listOf(Color.Transparent, bottomColor.copy(alpha = 0.18f)),
      startY = bottomY,
      endY = h,
    ),
    topLeft = Offset(0f, bottomY),
    size = Size(w, h - bottomY),
  )

  // Neon rail beams
  drawLine(
    color = topColor.copy(alpha = 0.35f),
    start = Offset(0f, topY),
    end = Offset(w, topY),
    strokeWidth = 10f,
  )
  drawLine(
    color = topColor,
    start = Offset(0f, topY),
    end = Offset(w, topY),
    strokeWidth = 3.5f,
  )

  drawLine(
    color = bottomColor.copy(alpha = 0.35f),
    start = Offset(0f, bottomY),
    end = Offset(w, bottomY),
    strokeWidth = 10f,
  )
  drawLine(
    color = bottomColor,
    start = Offset(0f, bottomY),
    end = Offset(w, bottomY),
    strokeWidth = 3.5f,
  )
}

private fun DrawScope.drawTrail(h: Float, snapshot: RenderWorldSnapshot) {
  val trail = snapshot.trail
  if (trail.size < 2) return
  val baseColor = snapshot.skin.trailColor
  val radiusBase = snapshot.playerSize * h * 0.34f

  for (i in trail.indices) {
    val pt = trail[i]
    val t = (i + 1).toFloat() / trail.size
    val alpha = (t * 0.5f).coerceIn(0f, 0.5f)
    val r = radiusBase * t
    drawCircle(
      color = baseColor.copy(alpha = alpha),
      radius = r,
      center = Offset(pt.x * h, pt.y * h),
    )
  }
}

private fun DrawScope.drawObstacles(h: Float, snapshot: RenderWorldSnapshot) {
  val glitchPx = snapshot.glitchOffset * h
  for (obs in snapshot.obstacles) {
    val left = obs.x * h
    val top = obs.y * h
    val width = obs.width * h
    val height = obs.height * h
    val primaryColor = when (obs.kind) {
      ObstacleKind.OSCILLATING_DRONE -> NeonYellow
      ObstacleKind.FLOATING_BAR -> NeonViolet
      else -> NeonMagenta
    }

    // Chromatic aberration layers during glitch warning or active glitch
    if (kotlin.math.abs(glitchPx) > 0.5f) {
      drawRoundRect(
        color = NeonCyan.copy(alpha = 0.55f),
        topLeft = Offset(left + glitchPx, top - glitchPx * 0.4f),
        size = Size(width, height),
        cornerRadius = CornerRadius(6f, 6f),
      )
      drawRoundRect(
        color = NeonYellow.copy(alpha = 0.45f),
        topLeft = Offset(left - glitchPx, top + glitchPx * 0.4f),
        size = Size(width, height),
        cornerRadius = CornerRadius(6f, 6f),
      )
    }

    // Outer neon glow
    drawRoundRect(
      color = primaryColor.copy(alpha = 0.28f),
      topLeft = Offset(left - 4f, top - 4f),
      size = Size(width + 8f, height + 8f),
      cornerRadius = CornerRadius(10f, 10f),
    )

    // Core dark interior + crisp neon border
    drawRoundRect(
      color = CyberDeep,
      topLeft = Offset(left, top),
      size = Size(width, height),
      cornerRadius = CornerRadius(6f, 6f),
    )
    drawRoundRect(
      brush = Brush.verticalGradient(
        colors = listOf(primaryColor, primaryColor.copy(alpha = 0.65f)),
        startY = top,
        endY = top + height,
      ),
      topLeft = Offset(left, top),
      size = Size(width, height),
      cornerRadius = CornerRadius(6f, 6f),
      style = Stroke(width = 3.5f),
    )

    // Inner energy spine
    drawLine(
      color = Color.White.copy(alpha = 0.7f),
      start = Offset(left + width * 0.5f, top + 8f),
      end = Offset(left + width * 0.5f, (top + height - 8f).coerceAtLeast(top + 8f)),
      strokeWidth = 2f,
      cap = StrokeCap.Round,
    )
  }
}

private fun DrawScope.drawCollectibles(h: Float, snapshot: RenderWorldSnapshot) {
  for (col in snapshot.collectibles) {
    val cx = col.x * h
    val cy = col.y * h + sin(col.phase) * h * 0.008f
    val r = col.radius * h

    if (col.kind == CollectibleKind.SHIELD) {
      drawCircle(
        color = NeonCyan.copy(alpha = 0.22f),
        radius = r * 1.45f,
        center = Offset(cx, cy),
      )
      drawCircle(
        color = NeonCyan,
        radius = r,
        center = Offset(cx, cy),
        style = Stroke(width = 3.5f),
      )
      drawCircle(
        color = Color.White,
        radius = r * 0.35f,
        center = Offset(cx, cy),
      )
    } else {
      val path = Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + r * 0.78f, cy)
        lineTo(cx, cy + r)
        lineTo(cx - r * 0.78f, cy)
        close()
      }
      drawCircle(
        color = NeonYellow.copy(alpha = 0.25f),
        radius = r * 1.4f,
        center = Offset(cx, cy),
      )
      drawPath(path = path, color = NeonYellow)
      drawPath(path = path, color = Color.White.copy(alpha = 0.8f), style = Stroke(width = 2f))
    }
  }
}

private fun DrawScope.drawPlayerCore(h: Float, snapshot: RenderWorldSnapshot) {
  if (snapshot.invulnerableTimer > 0f && (snapshot.frameCounter / 4L) % 2L == 0L) {
    return
  }

  val cx = snapshot.playerX * h
  val cy = snapshot.playerY * h
  val sz = snapshot.playerSize * h
  val half = sz * 0.5f
  val skin = snapshot.skin
  val glitchPx = snapshot.glitchOffset * h

  // Outer aura
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(skin.primaryColor.copy(alpha = 0.45f), Color.Transparent),
      center = Offset(cx, cy),
      radius = sz * 1.35f,
    ),
    radius = sz * 1.35f,
    center = Offset(cx, cy),
  )

  if (snapshot.hasShield) {
    val shieldR = sz * 0.86f
    drawCircle(
      color = NeonCyan.copy(alpha = 0.16f),
      radius = shieldR,
      center = Offset(cx, cy),
    )
    drawCircle(
      color = NeonCyan,
      radius = shieldR,
      center = Offset(cx, cy),
      style = Stroke(width = 3f),
    )
  }

  if (kotlin.math.abs(glitchPx) > 0.5f) {
    rotate(degrees = snapshot.playerRotation, pivot = Offset(cx + glitchPx, cy)) {
      drawRoundRect(
        color = NeonMagenta.copy(alpha = 0.65f),
        topLeft = Offset(cx + glitchPx - half, cy - half),
        size = Size(sz, sz),
        cornerRadius = CornerRadius(sz * 0.22f, sz * 0.22f),
      )
    }
  }

  rotate(degrees = snapshot.playerRotation, pivot = Offset(cx, cy)) {
    drawRoundRect(
      color = CyberDeep,
      topLeft = Offset(cx - half, cy - half),
      size = Size(sz, sz),
      cornerRadius = CornerRadius(sz * 0.22f, sz * 0.22f),
    )
    drawRoundRect(
      color = skin.primaryColor,
      topLeft = Offset(cx - half, cy - half),
      size = Size(sz, sz),
      cornerRadius = CornerRadius(sz * 0.22f, sz * 0.22f),
      style = Stroke(width = 4f),
    )
  }

  // Polarity chevron indicator (non-rotated so player always reads gravity direction!)
  val dir = snapshot.gravityDir.toFloat()
  val arrowPath = Path().apply {
    moveTo(cx, cy + dir * half * 0.45f)
    lineTo(cx - half * 0.36f, cy - dir * half * 0.22f)
    lineTo(cx + half * 0.36f, cy - dir * half * 0.22f)
    close()
  }
  drawPath(path = arrowPath, color = Color.White)
}

private fun DrawScope.drawParticles(h: Float, snapshot: RenderWorldSnapshot) {
  for (p in snapshot.particles) {
    val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
    drawCircle(
      color = p.color.copy(alpha = alpha),
      radius = p.size * h * (0.5f + alpha * 0.7f),
      center = Offset(p.x * h, p.y * h),
    )
  }
}

private fun DrawScope.drawScanlinesAndGlitchBars(w: Float, h: Float, snapshot: RenderWorldSnapshot) {
  if (snapshot.activeGlitch == null && snapshot.warningGlitch == null) return

  val accent = snapshot.activeGlitch?.accentColor ?: snapshot.warningGlitch?.accentColor ?: NeonMagenta
  // Subtle horizontal glitch slice flashes
  if (snapshot.frameCounter % 5L == 0L) {
    val barY = ((snapshot.frameCounter * 73L) % 85L + 8L) / 100f * h
    drawRect(
      color = accent.copy(alpha = 0.14f),
      topLeft = Offset(0f, barY),
      size = Size(w, h * 0.012f),
    )
  }
}
