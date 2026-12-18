package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.PlayerStats
import com.example.game.CoreSkin
import com.example.game.GamePhase
import com.example.game.GlitchType
import com.example.game.GravityGlitchViewModel
import com.example.game.HudState
import com.example.ui.components.ChromaticGlitchText
import com.example.ui.components.CyberHudIconButton
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.CyberSecondaryButton
import com.example.ui.components.GravityGlitchCanvas
import com.example.ui.theme.CyberDeep
import com.example.ui.theme.CyberOutline
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceVariant
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonYellow
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.ScoreGhost
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun GravityGlitchScreen(
  viewModel: GravityGlitchViewModel,
  modifier: Modifier = Modifier,
) {
  val hudState by viewModel.hudState.collectAsStateWithLifecycle()
  val stats by viewModel.playerStats.collectAsStateWithLifecycle()
  val hapticPulse by viewModel.hapticPulse.collectAsStateWithLifecycle()
  val crashHapticPulse by viewModel.crashHapticPulse.collectAsStateWithLifecycle()
  val view = LocalView.current

  LaunchedEffect(hapticPulse) {
    if (hapticPulse > 0L) {
      view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
  }
  LaunchedEffect(crashHapticPulse) {
    if (crashHapticPulse > 0L) {
      view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
  }

  // Handle back presses inside secondary states
  BackHandler(enabled = hudState.phase != GamePhase.TITLE) {
    when (hudState.phase) {
      GamePhase.PLAYING -> viewModel.pauseGame()
      GamePhase.PAUSED -> viewModel.resumeGame()
      GamePhase.GAME_OVER -> viewModel.returnToTitle()
      GamePhase.TITLE -> Unit
    }
  }

  var aspectWidth by remember { mutableFloatStateOf(0.56f) }

  LaunchedEffect(Unit) {
    var lastFrameNanos = 0L
    while (true) {
      withFrameNanos { frameNanos ->
        if (lastFrameNanos != 0L) {
          val dt = (frameNanos - lastFrameNanos) / 1_000_000_000f
          viewModel.stepFrame(dt, aspectWidth)
        }
        lastFrameNanos = frameNanos
      }
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(VoidBlack),
    contentAlignment = Alignment.Center,
  ) {
    // Framed mobile/shorts-friendly vertical arena on tablets, full-bleed on phones
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxHeight()
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .background(CyberDeep)
        .onSizeChanged { size ->
          if (size.height > 0) {
            aspectWidth = size.width.toFloat() / size.height.toFloat()
          }
        }
        .pointerInput(hudState.phase) {
          if (hudState.phase == GamePhase.PLAYING) {
            detectTapGestures(
              onPress = {
                viewModel.flipGravity()
              },
            )
          }
        },
    ) {
      val arenaBorderColor = when {
        hudState.activeGlitch != null -> hudState.activeGlitch!!.accentColor.copy(alpha = 0.45f)
        hudState.warningGlitch != null -> NeonMagenta.copy(alpha = 0.45f)
        else -> NeonCyan.copy(alpha = 0.22f)
      }

      Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent,
        border = if (maxWidth >= 520.dp) BorderStroke(1.5.dp, arenaBorderColor) else null,
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          // 1. Live 60-120fps Neon Canvas
          GravityGlitchCanvas(
            snapshot = viewModel.worldSnapshot,
            renderTick = viewModel.renderTick,
            modifier = Modifier.fillMaxSize(),
          )

          // 2. Giant Translucent Background Score (#scoreBg aesthetic)
          if (hudState.phase == GamePhase.PLAYING || hudState.phase == GamePhase.PAUSED) {
            Box(
              modifier = Modifier.fillMaxSize(),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = hudState.score.toString(),
                fontFamily = OrbitronFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 132.sp,
                color = ScoreGhost,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.testTag("background_score_text"),
              )
            }
          }

          // 3. Top Gameplay HUD Bar
          if (hudState.phase == GamePhase.PLAYING || hudState.phase == GamePhase.PAUSED) {
            GameplayHudOverlay(
              hudState = hudState,
              soundEnabled = stats.soundEnabled,
              onToggleSound = viewModel::toggleSound,
              onPauseClick = viewModel::pauseGame,
              modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            )
          }

          // 4. Flashing #glitchWarning / Active Glitch Banner
          val bannerGlitch = hudState.warningGlitch ?: hudState.activeGlitch
          AnimatedVisibility(
            visible = hudState.phase == GamePhase.PLAYING && bannerGlitch != null,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.95f),
            modifier = Modifier
              .align(Alignment.TopCenter)
              .statusBarsPadding()
              .padding(top = 74.dp, start = 20.dp, end = 20.dp),
          ) {
            if (bannerGlitch != null) {
              GlitchBanner(
                glitch = bannerGlitch,
                isWarning = hudState.warningGlitch != null,
                progress = if (hudState.warningGlitch != null) {
                  hudState.warningProgress
                } else {
                  (hudState.activeGlitchRemaining / 6.2f).coerceIn(0f, 1f)
                },
                pulseProgress = hudState.pulseProgress,
              )
            }
          }

          // 5. Bottom Tap Hint during initial seconds of run
          if (hudState.phase == GamePhase.PLAYING && hudState.score < 2) {
            Text(
              text = stringResource(R.string.label_tap_to_flip),
              style = MaterialTheme.typography.labelMedium,
              color = TextSecondary.copy(alpha = 0.78f),
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
            )
          }

          // 6. Title Overlay
          AnimatedVisibility(
            visible = hudState.phase == GamePhase.TITLE,
            enter = fadeIn(),
            exit = fadeOut(),
          ) {
            TitleOverlay(
              stats = stats,
              onStartClick = viewModel::startGame,
              onSelectSkin = viewModel::selectSkin,
              onToggleSound = viewModel::toggleSound,
              onToggleHaptics = viewModel::toggleHaptics,
            )
          }

          // 7. Pause Overlay
          AnimatedVisibility(
            visible = hudState.phase == GamePhase.PAUSED,
            enter = fadeIn() + scaleIn(initialScale = 0.94f),
            exit = fadeOut() + scaleOut(targetScale = 0.94f),
          ) {
            PauseOverlay(
              soundEnabled = stats.soundEnabled,
              hapticsEnabled = stats.hapticsEnabled,
              onResume = viewModel::resumeGame,
              onRestart = viewModel::startGame,
              onToggleSound = viewModel::toggleSound,
              onToggleHaptics = viewModel::toggleHaptics,
              onMainMenu = viewModel::returnToTitle,
            )
          }

          // 8. Crash / Game Over Overlay
          AnimatedVisibility(
            visible = hudState.phase == GamePhase.GAME_OVER,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut(),
          ) {
            GameOverOverlay(
              hudState = hudState,
              bestScore = maxOf(stats.bestScore, hudState.score),
              onRetry = viewModel::startGame,
              onMainMenu = viewModel::returnToTitle,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun GameplayHudOverlay(
  hudState: HudState,
  soundEnabled: Boolean,
  onToggleSound: () -> Unit,
  onPauseClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Score & Multiplier pill
      Surface(
        shape = MaterialTheme.shapes.small,
        color = CyberSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "${hudState.score}",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            modifier = Modifier.testTag("hud_score_value"),
          )
          if (hudState.multiplier > 1 || hudState.activeGlitch != null) {
            val effectiveMult = maxOf(
              hudState.multiplier,
              hudState.activeGlitch?.bonusMultiplier ?: 1,
            )
            Surface(
              shape = MaterialTheme.shapes.extraSmall,
              color = NeonYellow.copy(alpha = 0.18f),
              border = BorderStroke(1.dp, NeonYellow),
            ) {
              Text(
                text = "x$effectiveMult",
                style = MaterialTheme.typography.labelMedium,
                color = NeonYellow,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }
      }

      if (hudState.hasShield) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color = NeonCyan.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, NeonCyan),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Default.Shield,
              contentDescription = stringResource(R.string.cd_shield_active),
              tint = NeonCyan,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      CyberHudIconButton(
        icon = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
        contentDescription = stringResource(
          if (soundEnabled) R.string.cd_sound_on else R.string.cd_sound_off,
        ),
        onClick = onToggleSound,
        testTag = "hud_sound_toggle",
        tint = if (soundEnabled) NeonCyan else TextSecondary,
      )
      CyberHudIconButton(
        icon = Icons.Default.Pause,
        contentDescription = stringResource(R.string.cd_pause),
        onClick = onPauseClick,
        testTag = "hud_pause_button",
        tint = NeonMagenta,
      )
    }
  }
}

@Composable
private fun GlitchBanner(
  glitch: GlitchType,
  isWarning: Boolean,
  progress: Float,
  pulseProgress: Float,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier.fillMaxWidth(),
  ) {
    ChromaticGlitchText(
      text = if (isWarning) "⚠ GLITCH IMMINENT ⚠" else glitch.title,
      style = MaterialTheme.typography.headlineMedium,
      coreColor = if (isWarning) NeonMagenta else glitch.accentColor,
      leftColor = NeonCyan,
      rightColor = NeonYellow,
      blink = isWarning,
      offsetDp = 2.dp,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = if (isWarning) glitch.title else glitch.subtitle,
      style = MaterialTheme.typography.labelMedium,
      color = TextPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    LinearProgressIndicator(
      progress = { progress },
      modifier = Modifier
        .width(180.dp)
        .height(4.dp)
        .clip(MaterialTheme.shapes.extraSmall),
      color = if (isWarning) NeonMagenta else glitch.accentColor,
      trackColor = CyberSurfaceVariant,
    )
    if (!isWarning && glitch == GlitchType.PHASE_PULSE) {
      Spacer(modifier = Modifier.height(4.dp))
      LinearProgressIndicator(
        progress = { pulseProgress },
        modifier = Modifier
          .width(120.dp)
          .height(3.dp)
          .clip(MaterialTheme.shapes.extraSmall),
        color = NeonYellow,
        trackColor = CyberSurfaceVariant,
      )
    }
  }
}

@Composable
private fun TitleOverlay(
  stats: PlayerStats,
  onStartClick: () -> Unit,
  onSelectSkin: (CoreSkin) -> Unit,
  onToggleSound: () -> Unit,
  onToggleHaptics: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(VoidBlack.copy(alpha = 0.56f))
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(horizontal = 24.dp, vertical = 20.dp),
  ) {
    // Top-right Audio & Haptic toggles
    Row(
      modifier = Modifier.align(Alignment.TopEnd),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      CyberHudIconButton(
        icon = if (stats.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
        contentDescription = stringResource(
          if (stats.soundEnabled) R.string.cd_sound_on else R.string.cd_sound_off,
        ),
        onClick = onToggleSound,
        testTag = "title_sound_toggle",
        tint = if (stats.soundEnabled) NeonCyan else TextSecondary,
      )
      CyberHudIconButton(
        icon = Icons.Default.Vibration,
        contentDescription = stringResource(
          if (stats.hapticsEnabled) R.string.cd_haptics_on else R.string.cd_haptics_off,
        ),
        onClick = onToggleHaptics,
        testTag = "title_haptics_toggle",
        tint = if (stats.hapticsEnabled) NeonYellow else TextSecondary,
      )
    }

    Column(
      modifier = Modifier
        .align(Alignment.Center)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      ChromaticGlitchText(
        text = stringResource(R.string.title_gravity),
        style = MaterialTheme.typography.displayLarge,
        coreColor = TextPrimary,
        leftColor = NeonCyan,
        rightColor = NeonMagenta,
        offsetDp = 2.5.dp,
      )
      ChromaticGlitchText(
        text = stringResource(R.string.title_glitch),
        style = MaterialTheme.typography.displayLarge,
        coreColor = NeonMagenta,
        leftColor = NeonCyan,
        rightColor = NeonYellow,
        offsetDp = 3.dp,
      )
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = stringResource(R.string.subtitle_tagline),
        style = MaterialTheme.typography.labelMedium,
        color = NeonCyan,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(24.dp))

      // Stats Strip
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        StatBox(
          label = stringResource(R.string.label_best_score),
          value = stats.bestScore.toString(),
          accentColor = NeonYellow,
          modifier = Modifier.weight(1f),
        )
        StatBox(
          label = stringResource(R.string.label_runs),
          value = stats.totalRuns.toString(),
          accentColor = NeonCyan,
          modifier = Modifier.weight(1f),
        )
        StatBox(
          label = "MAX MULT",
          value = "x${stats.bestMultiplier}",
          accentColor = NeonMagenta,
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(20.dp))

      // Core Skin Selector
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CyberSurface.copy(alpha = 0.88f)),
        border = BorderStroke(1.dp, CyberOutline),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "SELECT CORE MATRIX",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            CoreSkin.ALL.forEach { skin ->
              val unlocked = stats.bestScore >= skin.unlockScore
              val selected = stats.selectedSkinId == skin.id
              Surface(
                modifier = Modifier
                  .weight(1f)
                  .clip(MaterialTheme.shapes.small)
                  .clickable(enabled = unlocked) { onSelectSkin(skin) }
                  .testTag("skin_${skin.id}"),
                shape = MaterialTheme.shapes.small,
                color = if (selected) skin.primaryColor.copy(alpha = 0.2f) else CyberSurfaceVariant,
                border = BorderStroke(
                  width = if (selected) 2.dp else 1.dp,
                  color = if (selected) skin.primaryColor else CyberOutline,
                ),
              ) {
                Column(
                  modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(20.dp)
                      .clip(CircleShape)
                      .background(if (unlocked) skin.primaryColor else TextSecondary.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (!unlocked) {
                      Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(12.dp),
                      )
                    }
                  }
                  Text(
                    text = if (unlocked) skin.name.split(" ").first() else "${skin.unlockScore}+",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) skin.primaryColor else TextSecondary,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(28.dp))

      CyberPrimaryButton(
        onClick = onStartClick,
        modifier = Modifier.fillMaxWidth(),
        containerColor = NeonCyan,
        contentColor = VoidBlack,
        testTag = "start_game_button",
      ) {
        Icon(imageVector = Icons.Default.Bolt, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.action_initialize),
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }
  }
}

@Composable
private fun PauseOverlay(
  soundEnabled: Boolean,
  hapticsEnabled: Boolean,
  onResume: () -> Unit,
  onRestart: () -> Unit,
  onToggleSound: () -> Unit,
  onToggleHaptics: () -> Unit,
  onMainMenu: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(VoidBlack.copy(alpha = 0.78f))
      .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = CyberSurface),
      border = BorderStroke(1.5.dp, NeonCyan.copy(alpha = 0.65f)),
      shape = MaterialTheme.shapes.large,
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = stringResource(R.string.label_paused),
          style = MaterialTheme.typography.headlineMedium,
          color = NeonCyan,
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CyberHudIconButton(
            icon = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
            contentDescription = stringResource(
              if (soundEnabled) R.string.cd_sound_on else R.string.cd_sound_off,
            ),
            onClick = onToggleSound,
            testTag = "pause_sound_toggle",
            tint = if (soundEnabled) NeonCyan else TextSecondary,
          )
          CyberHudIconButton(
            icon = Icons.Default.Vibration,
            contentDescription = stringResource(
              if (hapticsEnabled) R.string.cd_haptics_on else R.string.cd_haptics_off,
            ),
            onClick = onToggleHaptics,
            testTag = "pause_haptics_toggle",
            tint = if (hapticsEnabled) NeonYellow else TextSecondary,
          )
        }

        CyberPrimaryButton(
          onClick = onResume,
          modifier = Modifier.fillMaxWidth(),
          testTag = "resume_button",
        ) {
          Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.action_resume),
            style = MaterialTheme.typography.labelLarge,
          )
        }

        CyberSecondaryButton(
          onClick = onRestart,
          modifier = Modifier.fillMaxWidth(),
          borderColor = NeonYellow.copy(alpha = 0.7f),
          contentColor = NeonYellow,
          testTag = "pause_restart_button",
        ) {
          Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.action_restart),
            style = MaterialTheme.typography.labelLarge,
          )
        }

        CyberSecondaryButton(
          onClick = onMainMenu,
          modifier = Modifier.fillMaxWidth(),
          borderColor = NeonMagenta.copy(alpha = 0.7f),
          contentColor = NeonMagenta,
          testTag = "pause_menu_button",
        ) {
          Text(
            text = stringResource(R.string.action_menu),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

@Composable
private fun GameOverOverlay(
  hudState: HudState,
  bestScore: Int,
  onRetry: () -> Unit,
  onMainMenu: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(VoidBlack.copy(alpha = 0.78f))
      .navigationBarsPadding()
      .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = CyberSurface),
      border = BorderStroke(1.5.dp, NeonMagenta.copy(alpha = 0.75f)),
      shape = MaterialTheme.shapes.large,
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        ChromaticGlitchText(
          text = stringResource(R.string.label_system_crash),
          style = MaterialTheme.typography.headlineLarge,
          coreColor = NeonMagenta,
          leftColor = NeonCyan,
          rightColor = NeonYellow,
          offsetDp = 2.dp,
        )

        if (hudState.isNewRecord) {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = NeonGreen.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, NeonGreen),
          ) {
            Text(
              text = stringResource(R.string.label_new_record),
              style = MaterialTheme.typography.labelMedium,
              color = NeonGreen,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
          text = hudState.score.toString(),
          style = MaterialTheme.typography.displayLarge,
          color = TextPrimary,
          modifier = Modifier.testTag("gameover_score_text"),
        )
        Text(
          text = "${stringResource(R.string.label_best_score)}: $bestScore",
          style = MaterialTheme.typography.labelMedium,
          color = NeonYellow,
        )

        Spacer(modifier = Modifier.height(20.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          StatBox(
            label = "SHARDS",
            value = hudState.shardsThisRun.toString(),
            accentColor = NeonYellow,
            modifier = Modifier.weight(1f),
          )
          StatBox(
            label = "GLITCHES",
            value = hudState.glitchesSurvived.toString(),
            accentColor = NeonCyan,
            modifier = Modifier.weight(1f),
          )
          StatBox(
            label = "PEAK",
            value = "x${hudState.maxMultiplierThisRun}",
            accentColor = NeonMagenta,
            modifier = Modifier.weight(1f),
          )
        }

        Spacer(modifier = Modifier.height(24.dp))
        CyberPrimaryButton(
          onClick = onRetry,
          modifier = Modifier.fillMaxWidth(),
          containerColor = NeonCyan,
          contentColor = VoidBlack,
          testTag = "retry_button",
        ) {
          Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.action_retry),
            style = MaterialTheme.typography.labelLarge,
          )
        }

        Spacer(modifier = Modifier.height(10.dp))
        CyberSecondaryButton(
          onClick = onMainMenu,
          modifier = Modifier.fillMaxWidth(),
          borderColor = CyberOutline,
          contentColor = TextSecondary,
          testTag = "gameover_menu_button",
        ) {
          Text(
            text = stringResource(R.string.action_menu),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

@Composable
private fun StatBox(
  label: String,
  value: String,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = CyberSurfaceVariant,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        color = accentColor,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary,
      )
    }
  }
}
