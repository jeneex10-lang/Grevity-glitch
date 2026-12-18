package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NeonYellow

enum class GamePhase {
  TITLE,
  PLAYING,
  PAUSED,
  GAME_OVER,
}

enum class GlitchType(
  val title: String,
  val subtitle: String,
  val accentColor: Color,
  val bonusMultiplier: Int,
) {
  ZERO_G(
    title = "GLITCH: ZERO-G DRIFT",
    subtitle = "LOW GRAVITY FIELD",
    accentColor = NeonCyan,
    bonusMultiplier = 2,
  ),
  HYPER_GRAVITY(
    title = "GLITCH: HYPER GRAVITY",
    subtitle = "2X MASS PULL // +2X SCORE",
    accentColor = NeonMagenta,
    bonusMultiplier = 2,
  ),
  OVERDRIVE(
    title = "GLITCH: TIME OVERDRIVE",
    subtitle = "VELOCITY SURGE // +3X SCORE",
    accentColor = NeonYellow,
    bonusMultiplier = 3,
  ),
  PHASE_PULSE(
    title = "GLITCH: POLARITY PULSE",
    subtitle = "AUTO-INVERT IMMINENT",
    accentColor = NeonViolet,
    bonusMultiplier = 2,
  ),
}

enum class ObstacleKind {
  FLOOR_SPIRE,
  CEILING_SPIRE,
  FLOATING_BAR,
  OSCILLATING_DRONE,
}

enum class CollectibleKind {
  SHARD,
  SHIELD,
}

data class CoreSkin(
  val id: String,
  val name: String,
  val primaryColor: Color,
  val trailColor: Color,
  val glowColor: Color,
  val unlockScore: Int,
) {
  companion object {
    val ALL: List<CoreSkin> = listOf(
      CoreSkin(
        id = "cyan_pulse",
        name = "CYAN PULSE",
        primaryColor = NeonCyan,
        trailColor = NeonCyan,
        glowColor = NeonViolet,
        unlockScore = 0,
      ),
      CoreSkin(
        id = "magenta_glitch",
        name = "NEON VEX",
        primaryColor = NeonMagenta,
        trailColor = NeonYellow,
        glowColor = NeonMagenta,
        unlockScore = 0,
      ),
      CoreSkin(
        id = "solar_volt",
        name = "SOLAR VOLT",
        primaryColor = NeonYellow,
        trailColor = NeonGreen,
        glowColor = NeonYellow,
        unlockScore = 12,
      ),
      CoreSkin(
        id = "void_prism",
        name = "VOID PRISM",
        primaryColor = NeonGreen,
        trailColor = NeonCyan,
        glowColor = NeonViolet,
        unlockScore = 25,
      ),
    )

    fun byId(id: String): CoreSkin = ALL.firstOrNull { it.id == id } ?: ALL.first()
  }
}

data class Obstacle(
  val id: Int,
  val x: Float,
  val y: Float,
  val width: Float,
  val height: Float,
  val kind: ObstacleKind,
  val baseY: Float = y,
  val oscAmp: Float = 0f,
  val oscSpeed: Float = 0f,
  val oscPhase: Float = 0f,
  val scored: Boolean = false,
)

data class Collectible(
  val id: Int,
  val x: Float,
  val y: Float,
  val radius: Float,
  val kind: CollectibleKind,
  val phase: Float = 0f,
)

data class Particle(
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  var life: Float,
  var maxLife: Float,
  var color: Color,
  var size: Float,
)

data class TrailPoint(
  val x: Float,
  val y: Float,
  val age: Float,
)

data class HudState(
  val phase: GamePhase = GamePhase.TITLE,
  val score: Int = 0,
  val multiplier: Int = 1,
  val shardsThisRun: Int = 0,
  val glitchesSurvived: Int = 0,
  val maxMultiplierThisRun: Int = 1,
  val isNewRecord: Boolean = false,
  val hasShield: Boolean = false,
  val warningGlitch: GlitchType? = null,
  val warningProgress: Float = 0f,
  val activeGlitch: GlitchType? = null,
  val activeGlitchRemaining: Float = 0f,
  val pulseProgress: Float = 0f,
  val gravityDir: Int = 1, // 1 = down, -1 = up
)

class RenderWorldSnapshot {
  var worldWidth: Float = 1f
  var playerX: Float = 0.24f
  var playerY: Float = 0.5f
  var playerSize: Float = 0.048f
  var playerRotation: Float = 0f
  var gravityDir: Int = 1
  var hasShield: Boolean = false
  var invulnerableTimer: Float = 0f
  var shakeIntensity: Float = 0f
  var glitchOffset: Float = 0f
  var gridScroll: Float = 0f
  var speedRatio: Float = 1f
  var activeGlitch: GlitchType? = null
  var warningGlitch: GlitchType? = null
  var skin: CoreSkin = CoreSkin.ALL.first()
  val obstacles: MutableList<Obstacle> = mutableListOf()
  val collectibles: MutableList<Collectible> = mutableListOf()
  val particles: MutableList<Particle> = mutableListOf()
  val trail: MutableList<TrailPoint> = mutableListOf()
  var frameCounter: Long = 0L
}
