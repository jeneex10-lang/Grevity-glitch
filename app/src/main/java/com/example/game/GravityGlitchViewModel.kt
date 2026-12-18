package com.example.game

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.CyberSynthEngine
import com.example.data.GamePreferencesRepository
import com.example.data.PlayerStats
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonYellow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class GravityGlitchViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = GamePreferencesRepository(application.applicationContext)
  private val synth = CyberSynthEngine()

  val playerStats: StateFlow<PlayerStats> = repository.playerStats.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = PlayerStats(),
  )

  private val _hudState = MutableStateFlow(HudState())
  val hudState: StateFlow<HudState> = _hudState.asStateFlow()

  // Event triggers for Compose haptics
  private val _hapticPulse = MutableStateFlow(0L)
  val hapticPulse: StateFlow<Long> = _hapticPulse.asStateFlow()

  private val _crashHapticPulse = MutableStateFlow(0L)
  val crashHapticPulse: StateFlow<Long> = _crashHapticPulse.asStateFlow()

  val worldSnapshot = RenderWorldSnapshot()
  var renderTick by mutableLongStateOf(0L)
    private set

  // Physics constants (normalized arena height = 1.0f, rails at 0.08f and 0.92f)
  private val railTop = 0.085f
  private val railBottom = 0.915f
  private val baseGravity = 2.65f
  private val maxFallSpeed = 1.45f
  private val flipImpulse = 0.34f
  private val baseScrollSpeed = 0.48f

  // Internal simulation state
  private var playerVy = 0f
  private var spawnTimer = 0.6f
  private var collectibleTimer = 1.2f
  private var nextEntityId = 1
  private var runTime = 0f
  private var glitchCooldown = 8.5f
  private var warningTimer = 0f
  private var pendingGlitch: GlitchType? = null
  private var activeGlitchTimer = 0f
  private var pulseTimer = 0f
  private var trailTimer = 0f
  private var comboTimer = 0f
  private var scoreAccumulator = 0f
  private val rng = Random(System.currentTimeMillis())

  init {
    viewModelScope.launch {
      playerStats.collect { stats ->
        synth.enabled = stats.soundEnabled
        worldSnapshot.skin = CoreSkin.byId(stats.selectedSkinId)
      }
    }
    resetWorldForTitle()
  }

  private fun resetWorldForTitle() {
    worldSnapshot.apply {
      playerX = 0.24f
      playerY = 0.5f
      playerRotation = 0f
      gravityDir = 1
      hasShield = false
      invulnerableTimer = 0f
      shakeIntensity = 0f
      glitchOffset = 0f
      speedRatio = 1f
      activeGlitch = null
      warningGlitch = null
      obstacles.clear()
      collectibles.clear()
      particles.clear()
      trail.clear()
    }
    playerVy = 0f
    _hudState.value = HudState(phase = GamePhase.TITLE)
    renderTick++
  }

  fun startGame() {
    val skin = CoreSkin.byId(playerStats.value.selectedSkinId)
    worldSnapshot.apply {
      playerX = 0.24f
      playerY = 0.5f
      playerRotation = 0f
      gravityDir = 1
      hasShield = false
      invulnerableTimer = 0f
      shakeIntensity = 0f
      glitchOffset = 0f
      speedRatio = 1f
      activeGlitch = null
      warningGlitch = null
      this.skin = skin
      obstacles.clear()
      collectibles.clear()
      particles.clear()
      trail.clear()
    }
    playerVy = 0f
    spawnTimer = 0.75f
    collectibleTimer = 1.4f
    runTime = 0f
    glitchCooldown = 7.5f
    warningTimer = 0f
    pendingGlitch = null
    activeGlitchTimer = 0f
    pulseTimer = 0f
    comboTimer = 0f
    scoreAccumulator = 0f

    _hudState.value = HudState(
      phase = GamePhase.PLAYING,
      score = 0,
      multiplier = 1,
      gravityDir = 1,
    )
    synth.playFlip(gravityDown = false)
    spawnFlipBurst(worldSnapshot.playerX, worldSnapshot.playerY, skin.primaryColor)
    triggerHaptic()
    renderTick++
  }

  fun flipGravity() {
    if (_hudState.value.phase != GamePhase.PLAYING) return

    val newDir = -worldSnapshot.gravityDir
    worldSnapshot.gravityDir = newDir
    // Immediate snappy kick in the new direction so taps feel ultra-responsive
    playerVy = newDir * flipImpulse
    _hudState.update { it.copy(gravityDir = newDir) }

    synth.playFlip(gravityDown = newDir > 0)
    spawnFlipBurst(
      x = worldSnapshot.playerX,
      y = worldSnapshot.playerY,
      color = worldSnapshot.skin.primaryColor,
    )
    triggerHaptic()
  }

  fun pauseGame() {
    if (_hudState.value.phase == GamePhase.PLAYING) {
      _hudState.update { it.copy(phase = GamePhase.PAUSED) }
    }
  }

  fun resumeGame() {
    if (_hudState.value.phase == GamePhase.PAUSED) {
      _hudState.update { it.copy(phase = GamePhase.PLAYING) }
    }
  }

  fun returnToTitle() {
    resetWorldForTitle()
  }

  fun selectSkin(skin: CoreSkin) {
    if (playerStats.value.bestScore >= skin.unlockScore) {
      viewModelScope.launch {
        repository.selectSkin(skin.id)
      }
      worldSnapshot.skin = skin
      renderTick++
    }
  }

  fun toggleSound() {
    val next = !playerStats.value.soundEnabled
    synth.enabled = next
    viewModelScope.launch {
      repository.setSoundEnabled(next)
    }
  }

  fun toggleHaptics() {
    val next = !playerStats.value.hapticsEnabled
    viewModelScope.launch {
      repository.setHapticsEnabled(next)
    }
  }

  fun stepFrame(dtRaw: Float, aspectWidth: Float) {
    val dt = dtRaw.coerceIn(0.001f, 0.045f)
    val clampedAspect = aspectWidth.coerceAtLeast(0.45f)
    worldSnapshot.worldWidth = clampedAspect
    worldSnapshot.playerX = (clampedAspect * 0.22f).coerceIn(0.11f, 0.24f)
    val currentPhase = _hudState.value.phase

    if (currentPhase == GamePhase.TITLE) {
      stepTitleIdle(dt)
      return
    }
    if (currentPhase != GamePhase.PLAYING) {
      // Decay particles smoothly even during crash screen
      if (currentPhase == GamePhase.GAME_OVER) {
        updateParticles(dt)
        worldSnapshot.shakeIntensity = (worldSnapshot.shakeIntensity - dt * 2.5f).coerceAtLeast(0f)
        worldSnapshot.frameCounter++
        renderTick++
      }
      return
    }

    runTime += dt
    val glitch = worldSnapshot.activeGlitch

    // Speed scales gently with survival time + Overdrive glitch boost
    val progressionFactor = 1f + (runTime / 45f).coerceAtMost(0.85f)
    val glitchSpeedBoost = if (glitch == GlitchType.OVERDRIVE) 1.35f else 1f
    val speedRatio = progressionFactor * glitchSpeedBoost
    val scrollSpeed = baseScrollSpeed * speedRatio
    worldSnapshot.speedRatio = speedRatio
    worldSnapshot.gridScroll = (worldSnapshot.gridScroll + scrollSpeed * dt) % 0.16f

    // Gravity calculation
    val gravityScale = when (glitch) {
      GlitchType.ZERO_G -> 0.42f
      GlitchType.HYPER_GRAVITY -> 1.72f
      else -> 1f
    }
    playerVy += worldSnapshot.gravityDir * baseGravity * gravityScale * dt
    playerVy = playerVy.coerceIn(-maxFallSpeed, maxFallSpeed)
    worldSnapshot.playerY += playerVy * dt

    val halfSize = worldSnapshot.playerSize * 0.5f
    val minY = railTop + halfSize
    val maxY = railBottom - halfSize
    if (worldSnapshot.playerY <= minY) {
      worldSnapshot.playerY = minY
      if (playerVy < 0f) playerVy = 0f
    } else if (worldSnapshot.playerY >= maxY) {
      worldSnapshot.playerY = maxY
      if (playerVy > 0f) playerVy = 0f
    }

    worldSnapshot.playerRotation = (worldSnapshot.playerRotation + dt * 160f * worldSnapshot.gravityDir) % 360f

    if (worldSnapshot.invulnerableTimer > 0f) {
      worldSnapshot.invulnerableTimer = (worldSnapshot.invulnerableTimer - dt).coerceAtLeast(0f)
    }
    if (worldSnapshot.shakeIntensity > 0f) {
      worldSnapshot.shakeIntensity = (worldSnapshot.shakeIntensity - dt * 2.8f).coerceAtLeast(0f)
    }

    // Combo decay
    if (comboTimer > 0f) {
      comboTimer -= dt
      if (comboTimer <= 0f && _hudState.value.multiplier > 1 && glitch == null) {
        _hudState.update { it.copy(multiplier = 1) }
      }
    }

    // Trail emission
    trailTimer += dt
    if (trailTimer >= 0.022f) {
      trailTimer = 0f
      worldSnapshot.trail.add(TrailPoint(worldSnapshot.playerX, worldSnapshot.playerY, 0f))
      if (worldSnapshot.trail.size > 24) {
        worldSnapshot.trail.removeAt(0)
      }
    }
    for (i in worldSnapshot.trail.indices) {
      val tp = worldSnapshot.trail[i]
      worldSnapshot.trail[i] = TrailPoint(tp.x - scrollSpeed * dt, tp.y, tp.age + dt)
    }

    // Glitch scheduler (warning -> active glitch -> cooldown)
    stepGlitchScheduler(dt)

    // Chromatic glitch offset jitter during warning or active glitch
    worldSnapshot.glitchOffset = when {
      worldSnapshot.activeGlitch != null -> (sin(runTime * 48f) * 0.008f) + if (rng.nextFloat() < 0.15f) rng.nextFloat() * 0.015f - 0.0075f else 0f
      pendingGlitch != null -> if (rng.nextFloat() < 0.25f) rng.nextFloat() * 0.012f - 0.006f else 0f
      else -> 0f
    }

    // Spawn obstacles
    spawnTimer -= dt
    if (spawnTimer <= 0f) {
      spawnObstaclePattern(aspectWidth, speedRatio)
      val baseGap = (1.35f / speedRatio).coerceAtLeast(0.72f)
      spawnTimer = baseGap + rng.nextFloat() * 0.35f
    }

    // Spawn collectibles (shards & rare shield)
    collectibleTimer -= dt
    if (collectibleTimer <= 0f) {
      spawnCollectible(aspectWidth)
      collectibleTimer = 1.6f + rng.nextFloat() * 1.3f
    }

    // Update obstacles & check scoring/collisions
    var scoreDelta = 0
    val pLeft = worldSnapshot.playerX - halfSize * 0.72f
    val pRight = worldSnapshot.playerX + halfSize * 0.72f
    val pTop = worldSnapshot.playerY - halfSize * 0.72f
    val pBottom = worldSnapshot.playerY + halfSize * 0.72f

    val obsIter = worldSnapshot.obstacles.listIterator()
    while (obsIter.hasNext()) {
      val obs = obsIter.next()
      val newX = obs.x - scrollSpeed * dt
      val newPhase = obs.oscPhase + obs.oscSpeed * dt
      val newY = if (obs.kind == ObstacleKind.OSCILLATING_DRONE) {
        (obs.baseY + sin(newPhase) * obs.oscAmp).coerceIn(railTop + 0.02f, railBottom - obs.height - 0.02f)
      } else {
        obs.y
      }
      var scored = obs.scored
      if (!scored && newX + obs.width < worldSnapshot.playerX) {
        scored = true
        val activeMult = computeEffectiveMultiplier()
        scoreDelta += activeMult
        synth.playScore()
      }

      if (newX + obs.width < -0.15f) {
        obsIter.remove()
      } else {
        val updated = obs.copy(x = newX, y = newY, oscPhase = newPhase, scored = scored)
        obsIter.set(updated)

        // AABB collision check
        if (worldSnapshot.invulnerableTimer <= 0f &&
          pRight > updated.x &&
          pLeft < updated.x + updated.width &&
          pBottom > updated.y &&
          pTop < updated.y + updated.height
        ) {
          if (worldSnapshot.hasShield) {
            worldSnapshot.hasShield = false
            worldSnapshot.invulnerableTimer = 1.15f
            worldSnapshot.shakeIntensity = 0.65f
            _hudState.update { it.copy(hasShield = false) }
            synth.playShieldBreak()
            spawnBurst(worldSnapshot.playerX, worldSnapshot.playerY, NeonCyan, 24)
            triggerHaptic()
          } else {
            handleCrash()
            return
          }
        }
      }
    }

    // Update collectibles
    val colIter = worldSnapshot.collectibles.listIterator()
    while (colIter.hasNext()) {
      val col = colIter.next()
      val newX = col.x - scrollSpeed * dt
      val newPhase = col.phase + dt * 4.5f
      if (newX + col.radius < -0.1f) {
        colIter.remove()
      } else {
        val updated = col.copy(x = newX, phase = newPhase)
        colIter.set(updated)
        val dx = worldSnapshot.playerX - updated.x
        val dy = worldSnapshot.playerY - updated.y
        val hitDist = halfSize + updated.radius * 1.15f
        if (dx * dx + dy * dy <= hitDist * hitDist) {
          colIter.remove()
          if (updated.kind == CollectibleKind.SHIELD) {
            worldSnapshot.hasShield = true
            _hudState.update { it.copy(hasShield = true) }
            synth.playShieldPickup()
            spawnBurst(updated.x, updated.y, NeonCyan, 18)
          } else {
            val nextMult = (_hudState.value.multiplier + 1).coerceAtMost(5)
            comboTimer = 5.5f
            scoreDelta += 3 * nextMult
            _hudState.update { state ->
              state.copy(
                multiplier = nextMult,
                shardsThisRun = state.shardsThisRun + 1,
                maxMultiplierThisRun = maxOf(state.maxMultiplierThisRun, nextMult),
              )
            }
            synth.playShard()
            spawnBurst(updated.x, updated.y, NeonYellow, 16)
          }
          triggerHaptic()
        }
      }
    }

    if (scoreDelta > 0) {
      _hudState.update { state ->
        state.copy(score = state.score + scoreDelta)
      }
    }

    updateParticles(dt)
    worldSnapshot.frameCounter++
    renderTick++
  }

  private fun stepTitleIdle(dt: Float) {
    runTime += dt
    worldSnapshot.gridScroll = (worldSnapshot.gridScroll + 0.22f * dt) % 0.16f
    worldSnapshot.playerY = 0.5f + sin(runTime * 2.4f) * 0.12f
    worldSnapshot.playerRotation = (worldSnapshot.playerRotation + dt * 90f) % 360f
    worldSnapshot.glitchOffset = if (rng.nextFloat() < 0.06f) rng.nextFloat() * 0.01f - 0.005f else 0f

    trailTimer += dt
    if (trailTimer >= 0.03f) {
      trailTimer = 0f
      worldSnapshot.trail.add(TrailPoint(worldSnapshot.playerX, worldSnapshot.playerY, 0f))
      if (worldSnapshot.trail.size > 20) worldSnapshot.trail.removeAt(0)
    }
    for (i in worldSnapshot.trail.indices) {
      val tp = worldSnapshot.trail[i]
      worldSnapshot.trail[i] = TrailPoint(tp.x - 0.26f * dt, tp.y, tp.age + dt)
    }
    updateParticles(dt)
    worldSnapshot.frameCounter++
    renderTick++
  }

  private fun stepGlitchScheduler(dt: Float) {
    val active = worldSnapshot.activeGlitch
    if (active != null) {
      activeGlitchTimer -= dt
      if (active == GlitchType.PHASE_PULSE) {
        pulseTimer += dt
        val pulseInterval = 2.0f
        if (pulseTimer >= pulseInterval) {
          pulseTimer = 0f
          val flipped = -worldSnapshot.gravityDir
          worldSnapshot.gravityDir = flipped
          playerVy = flipped * 0.25f
          synth.playFlip(gravityDown = flipped > 0)
          spawnBurst(worldSnapshot.playerX, worldSnapshot.playerY, NeonMagenta, 14)
          triggerHaptic()
        }
        _hudState.update {
          it.copy(
            activeGlitchRemaining = activeGlitchTimer.coerceAtLeast(0f),
            pulseProgress = (pulseTimer / pulseInterval).coerceIn(0f, 1f),
            gravityDir = worldSnapshot.gravityDir,
          )
        }
      } else {
        _hudState.update { it.copy(activeGlitchRemaining = activeGlitchTimer.coerceAtLeast(0f)) }
      }

      if (activeGlitchTimer <= 0f) {
        worldSnapshot.activeGlitch = null
        glitchCooldown = (7.0f - (runTime / 40f)).coerceAtLeast(4.5f)
        _hudState.update { state ->
          state.copy(
            activeGlitch = null,
            activeGlitchRemaining = 0f,
            pulseProgress = 0f,
            glitchesSurvived = state.glitchesSurvived + 1,
          )
        }
      }
      return
    }

    val pending = pendingGlitch
    if (pending != null) {
      warningTimer -= dt
      _hudState.update {
        it.copy(
          warningGlitch = pending,
          warningProgress = (1f - (warningTimer / 1.8f)).coerceIn(0f, 1f),
        )
      }
      if (warningTimer <= 0f) {
        pendingGlitch = null
        worldSnapshot.warningGlitch = null
        worldSnapshot.activeGlitch = pending
        activeGlitchTimer = 6.2f
        pulseTimer = 0f
        worldSnapshot.shakeIntensity = 0.55f
        synth.playGlitchStart()
        triggerHaptic()
        _hudState.update { state ->
          val mult = maxOf(state.multiplier, pending.bonusMultiplier)
          state.copy(
            warningGlitch = null,
            warningProgress = 0f,
            activeGlitch = pending,
            activeGlitchRemaining = activeGlitchTimer,
            maxMultiplierThisRun = maxOf(state.maxMultiplierThisRun, mult),
          )
        }
      }
      return
    }

    glitchCooldown -= dt
    if (glitchCooldown <= 0f) {
      val next = GlitchType.entries[rng.nextInt(GlitchType.entries.size)]
      pendingGlitch = next
      worldSnapshot.warningGlitch = next
      warningTimer = 1.8f
      synth.playGlitchWarning()
      _hudState.update { it.copy(warningGlitch = next, warningProgress = 0f) }
    }
  }

  private fun computeEffectiveMultiplier(): Int {
    val base = _hudState.value.multiplier
    val glitchBonus = worldSnapshot.activeGlitch?.bonusMultiplier ?: 1
    return maxOf(base, glitchBonus)
  }

  private fun spawnObstaclePattern(aspectWidth: Float, speedRatio: Float) {
    val spawnX = aspectWidth + 0.12f
    val pattern = rng.nextInt(5)
    val obsWidth = 0.055f + rng.nextFloat() * 0.02f

    when (pattern) {
      0 -> {
        // Floor spire
        val h = 0.24f + rng.nextFloat() * 0.22f
        worldSnapshot.obstacles.add(
          Obstacle(
            id = nextEntityId++,
            x = spawnX,
            y = railBottom - h,
            width = obsWidth,
            height = h,
            kind = ObstacleKind.FLOOR_SPIRE,
          )
        )
      }
      1 -> {
        // Ceiling spire
        val h = 0.24f + rng.nextFloat() * 0.22f
        worldSnapshot.obstacles.add(
          Obstacle(
            id = nextEntityId++,
            x = spawnX,
            y = railTop,
            width = obsWidth,
            height = h,
            kind = ObstacleKind.CEILING_SPIRE,
          )
        )
      }
      2 -> {
        // Split gate with safe generous gap
        val gapSize = (0.31f - (speedRatio - 1f) * 0.04f).coerceAtLeast(0.24f)
        val playableHeight = railBottom - railTop
        val gapTop = railTop + 0.08f + rng.nextFloat() * (playableHeight - gapSize - 0.16f)
        val topHeight = gapTop - railTop
        val bottomY = gapTop + gapSize
        val bottomHeight = railBottom - bottomY
        worldSnapshot.obstacles.add(
          Obstacle(
            id = nextEntityId++,
            x = spawnX,
            y = railTop,
            width = obsWidth,
            height = topHeight,
            kind = ObstacleKind.CEILING_SPIRE,
          )
        )
        worldSnapshot.obstacles.add(
          Obstacle(
            id = nextEntityId++,
            x = spawnX,
            y = bottomY,
            width = obsWidth,
            height = bottomHeight,
            kind = ObstacleKind.FLOOR_SPIRE,
            scored = true, // Score once per gate pair
          )
        )
      }
      3 -> {
        // Floating central barrier
        val h = 0.19f + rng.nextFloat() * 0.10f
        val y = 0.34f + rng.nextFloat() * (0.32f - h)
        worldSnapshot.obstacles.add(
          Obstacle(
            id = nextEntityId++,
            x = spawnX,
            y = y,
            width = obsWidth * 1.25f,
            height = h,
            kind = ObstacleKind.FLOATING_BAR,
          )
        )
      }
      else -> {
        // Oscillating neon drone
        val h = 0.13f
        val baseY = 0.32f + rng.nextFloat() * 0.24f
        worldSnapshot.obstacles.add(
          Obstacle(
            id = nextEntityId++,
            x = spawnX,
            y = baseY,
            width = obsWidth * 1.1f,
            height = h,
            kind = ObstacleKind.OSCILLATING_DRONE,
            baseY = baseY,
            oscAmp = 0.15f,
            oscSpeed = 3.2f,
            oscPhase = rng.nextFloat() * (2f * PI.toFloat()),
          )
        )
      }
    }
  }

  private fun spawnCollectible(aspectWidth: Float) {
    val spawnX = aspectWidth + 0.18f
    val y = railTop + 0.14f + rng.nextFloat() * (railBottom - railTop - 0.28f)
    val isShield = !worldSnapshot.hasShield && rng.nextFloat() < 0.18f
    worldSnapshot.collectibles.add(
      Collectible(
        id = nextEntityId++,
        x = spawnX,
        y = y,
        radius = if (isShield) 0.032f else 0.025f,
        kind = if (isShield) CollectibleKind.SHIELD else CollectibleKind.SHARD,
      )
    )
  }

  private fun handleCrash() {
    worldSnapshot.shakeIntensity = 1.0f
    worldSnapshot.activeGlitch = null
    worldSnapshot.warningGlitch = null
    pendingGlitch = null

    synth.playCrash()
    spawnBurst(worldSnapshot.playerX, worldSnapshot.playerY, NeonMagenta, 32)
    spawnBurst(worldSnapshot.playerX, worldSnapshot.playerY, NeonYellow, 18)
    triggerCrashHaptic()

    val finalState = _hudState.value
    val prevBest = playerStats.value.bestScore
    val isNewRecord = finalState.score > prevBest && finalState.score > 0

    _hudState.update {
      it.copy(
        phase = GamePhase.GAME_OVER,
        isNewRecord = isNewRecord,
        warningGlitch = null,
        activeGlitch = null,
      )
    }

    viewModelScope.launch {
      repository.recordRunResult(
        score = finalState.score,
        shardsCollected = finalState.shardsThisRun,
        maxMultiplier = maxOf(finalState.maxMultiplierThisRun, finalState.multiplier),
      )
    }
    renderTick++
  }

  private fun spawnFlipBurst(x: Float, y: Float, color: androidx.compose.ui.graphics.Color) {
    repeat(8) { i ->
      val angle = (i / 8f) * 2f * PI.toFloat() + rng.nextFloat() * 0.4f
      val speed = 0.25f + rng.nextFloat() * 0.35f
      worldSnapshot.particles.add(
        Particle(
          x = x,
          y = y,
          vx = cos(angle) * speed - 0.18f,
          vy = sin(angle) * speed,
          life = 0.32f,
          maxLife = 0.32f,
          color = color,
          size = 0.008f + rng.nextFloat() * 0.006f,
        )
      )
    }
  }

  private fun spawnBurst(x: Float, y: Float, color: androidx.compose.ui.graphics.Color, count: Int) {
    repeat(count) {
      val angle = rng.nextFloat() * 2f * PI.toFloat()
      val speed = 0.2f + rng.nextFloat() * 0.75f
      val life = 0.38f + rng.nextFloat() * 0.35f
      worldSnapshot.particles.add(
        Particle(
          x = x,
          y = y,
          vx = cos(angle) * speed,
          vy = sin(angle) * speed,
          life = life,
          maxLife = life,
          color = color,
          size = 0.007f + rng.nextFloat() * 0.011f,
        )
      )
    }
  }

  private fun updateParticles(dt: Float) {
    val iter = worldSnapshot.particles.listIterator()
    while (iter.hasNext()) {
      val p = iter.next()
      p.life -= dt
      if (p.life <= 0f) {
        iter.remove()
      } else {
        p.x += p.vx * dt
        p.y += p.vy * dt
        p.vx *= 0.96f
        p.vy *= 0.96f
      }
    }
  }

  private fun triggerHaptic() {
    if (playerStats.value.hapticsEnabled) {
      _hapticPulse.value = System.nanoTime()
    }
  }

  private fun triggerCrashHaptic() {
    if (playerStats.value.hapticsEnabled) {
      _crashHapticPulse.value = System.nanoTime()
    }
  }

  override fun onCleared() {
    super.onCleared()
    synth.release()
  }
}
