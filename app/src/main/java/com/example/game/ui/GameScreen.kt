package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.levels.BoardSpec
import com.example.game.levels.LevelGenerator
import com.example.game.model.BallType
import com.example.game.model.GameHudState
import com.example.game.model.GameMode
import com.example.game.model.GamePhase
import com.example.game.viewmodel.GameViewModel
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SpaceBorder
import com.example.ui.theme.SpaceNavy
import com.example.ui.theme.SpaceSurface
import com.example.ui.theme.SpaceSurfaceElevated
import com.example.ui.theme.SpaceVoid
import com.example.ui.theme.TextSecondary

@Composable
fun GameScreen(viewModel: GameViewModel) {
  val hud = viewModel.hudState
  val settings = viewModel.progress.settings
  val tick = viewModel.frameTick

  BackHandler {
    when (hud.phase) {
      GamePhase.PAUSED -> viewModel.resumeGame()
      GamePhase.VICTORY, GamePhase.GAME_OVER -> viewModel.openMenu()
      else -> viewModel.pauseGame()
    }
  }

  // 60 FPS frame ticker
  LaunchedEffect(Unit) {
    var lastNanos = 0L
    while (true) {
      withFrameNanos { frameNanos ->
        if (lastNanos != 0L) {
          val dt = (frameNanos - lastNanos) / 1_000_000_000f
          viewModel.stepFrame(dt)
        }
        lastNanos = frameNanos
      }
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(SpaceNavy, SpaceVoid)))
        .statusBarsPadding()
        .navigationBarsPadding()
  ) {
    Column(
      modifier = Modifier.fillMaxSize().widthIn(max = 560.dp).align(Alignment.Center),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      GameTopHud(
        hud = hud,
        sfxEnabled = settings.sfxEnabled,
        onToggleSfx = { viewModel.toggleSfx(!settings.sfxEnabled) },
        onPause = { viewModel.pauseGame() },
      )

      // Responsive 9:16 Playfield Arena
      BoxWithConstraints(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
      ) {
        val boardAspect = BoardSpec.WORLD_WIDTH / BoardSpec.WORLD_HEIGHT
        Box(
          modifier =
            Modifier.fillMaxHeight()
              .aspectRatio(boardAspect, matchHeightConstraintsFirst = true)
              .clip(RoundedCornerShape(18.dp))
              .border(1.5.dp, SpaceBorder, RoundedCornerShape(18.dp))
              .pointerInput(hud.phase) {
                if (hud.phase != GamePhase.AIMING) return@pointerInput
                detectDragGestures(
                  onDragStart = { offset ->
                    val worldPt = screenToWorld(offset.x, offset.y, size.width.toFloat(), size.height.toFloat())
                    viewModel.onAimDrag(worldPt.first, worldPt.second)
                  },
                  onDrag = { change, _ ->
                    change.consume()
                    val pos = change.position
                    val worldPt = screenToWorld(pos.x, pos.y, size.width.toFloat(), size.height.toFloat())
                    viewModel.onAimDrag(worldPt.first, worldPt.second)
                  },
                  onDragEnd = { viewModel.onAimRelease() },
                  onDragCancel = { viewModel.onAimRelease() },
                )
              }
              .pointerInput(hud.phase) {
                if (hud.phase != GamePhase.AIMING) return@pointerInput
                detectTapGestures { offset ->
                  val worldPt = screenToWorld(offset.x, offset.y, size.width.toFloat(), size.height.toFloat())
                  viewModel.onAimDrag(worldPt.first, worldPt.second)
                  viewModel.onAimRelease()
                }
              }
        ) {
          Canvas(modifier = Modifier.fillMaxSize().testTag("game_playfield_canvas")) {
            @Suppress("UNUSED_VARIABLE")
            val redrawTrigger = tick
            renderGameWorld(viewModel.engine, settings.extendedAimGuide)
          }

          if (hud.phase == GamePhase.AIMING && !viewModel.engine.isAiming) {
            Surface(
              color = SpaceSurface.copy(alpha = 0.85f),
              shape = RoundedCornerShape(20.dp),
              border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
              modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 52.dp),
            ) {
              Text(
                text = stringResource(R.string.drag_to_aim),
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
              )
            }
          }
        }
      }

      // Bottom Special Orb & Flight Controls
      GameBottomDock(
        hud = hud,
        onSelectBallType = { viewModel.selectBallType(it) },
        onToggleFastForward = { viewModel.toggleFastForward() },
        onRecallBalls = { viewModel.recallBalls() },
      )
    }

    // Overlays
    AnimatedVisibility(
      visible = hud.phase == GamePhase.PAUSED,
      enter = fadeIn() + scaleIn(initialScale = 0.92f),
      exit = fadeOut(),
    ) {
      PauseOverlay(
        onResume = { viewModel.resumeGame() },
        onRestart = { viewModel.restartCurrentLevel() },
        onMenu = { viewModel.openMenu() },
      )
    }

    AnimatedVisibility(
      visible = hud.phase == GamePhase.VICTORY,
      enter = fadeIn() + scaleIn(initialScale = 0.9f),
      exit = fadeOut(),
    ) {
      VictoryOverlay(
        hud = hud,
        onNextLevel = { viewModel.startNextLevel() },
        onReplay = { viewModel.restartCurrentLevel() },
        onMenu = { viewModel.openMenu() },
      )
    }

    AnimatedVisibility(
      visible = hud.phase == GamePhase.GAME_OVER,
      enter = fadeIn() + scaleIn(initialScale = 0.9f),
      exit = fadeOut(),
    ) {
      GameOverOverlay(
        hud = hud,
        onRetry = { viewModel.restartCurrentLevel() },
        onMenu = { viewModel.openMenu() },
      )
    }
  }
}

private fun screenToWorld(sx: Float, sy: Float, width: Float, height: Float): Pair<Float, Float> {
  val scale = minOf(width / BoardSpec.WORLD_WIDTH, height / BoardSpec.WORLD_HEIGHT)
  val offsetX = (width - BoardSpec.WORLD_WIDTH * scale) * 0.5f
  val offsetY = (height - BoardSpec.WORLD_HEIGHT * scale) * 0.5f
  val wx = (sx - offsetX) / scale
  var wy = (sy - offsetY) / scale

  // Support slingshot pull-down below launcher seamlessly
  if (wy > BoardSpec.LAUNCHER_Y - 12f) {
    val dx = BoardSpec.WORLD_WIDTH * 0.5f - wx
    val dy = wy - BoardSpec.LAUNCHER_Y
    return (BoardSpec.WORLD_WIDTH * 0.5f + dx) to (BoardSpec.LAUNCHER_Y - maxOf(80f, dy))
  }
  return wx to wy
}

@Composable
private fun GameTopHud(
  hud: GameHudState,
  sfxEnabled: Boolean,
  onToggleSfx: () -> Unit,
  onPause: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      IconButton(
        onClick = onPause,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("pause_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Pause,
          contentDescription = stringResource(R.string.paused_title),
          tint = Color.White,
        )
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val badgeText =
          when (hud.mode) {
            GameMode.ENDLESS -> stringResource(R.string.wave_label, hud.wave)
            else -> stringResource(R.string.level_label, hud.levelNumber)
          }
        Text(
          text = "${hud.mode.name} • $badgeText",
          style = MaterialTheme.typography.labelLarge,
          color = NeonCyan,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
          Text(
            text = "${stringResource(R.string.score_label)} ${hud.score}",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
          )
          Text(
            text = "${stringResource(R.string.best_label)} ${hud.highScore}",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
      }

      IconButton(
        onClick = onToggleSfx,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("hud_sound_toggle"),
      ) {
        Icon(
          imageVector =
            if (sfxEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
          contentDescription = stringResource(R.string.sfx_label),
          tint = if (sfxEnabled) NeonCyan else TextSecondary,
        )
      }
    }

    // Mode-specific sub-status bar
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "ORBS ${stringResource(R.string.balls_count_fmt, hud.ballCount)}",
        style = MaterialTheme.typography.labelSmall,
        color = NeonEmerald,
      )
      when {
        hud.shotsRemaining != null ->
          Text(
            text = stringResource(R.string.shots_left_label, hud.shotsRemaining),
            style = MaterialTheme.typography.labelSmall,
            color = if (hud.shotsRemaining <= 2) NeonCoral else NeonAmber,
          )
        hud.rescueTotal > 0 ->
          Text(
            text = stringResource(R.string.rescued_label, hud.rescueFreed, hud.rescueTotal),
            style = MaterialTheme.typography.labelSmall,
            color = NeonMagenta,
          )
        else ->
          Text(
            text =
              if (hud.ballsInFlight > 0) "IN FLIGHT: ${hud.ballsInFlight}"
              else "STAGE ${hud.levelNumber}/${LevelGenerator.TOTAL_LEVELS}",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
          )
      }
    }

    if (hud.mode == GameMode.RESCUE && hud.rescueTotal > 0) {
      LinearProgressIndicator(
        progress = { (hud.rescueFreed.toFloat() / hud.rescueTotal).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(4.dp).padding(horizontal = 8.dp).clip(CircleShape),
        color = NeonMagenta,
        trackColor = SpaceSurfaceElevated,
      )
    }
  }
}

@Composable
private fun GameBottomDock(
  hud: GameHudState,
  onSelectBallType: (BallType) -> Unit,
  onToggleFastForward: () -> Unit,
  onRecallBalls: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    LazyRow(
      modifier = Modifier.weight(1f),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      items(BallType.entries) { type ->
        val count = if (type == BallType.STANDARD) null else (hud.specialCharges[type] ?: 0)
        val enabled = hud.phase == GamePhase.AIMING && (count == null || count > 0)
        val selected = hud.selectedBallType == type
        val accent = ballTypeColor(type, 0f)

        Surface(
          color = if (selected) accent.copy(alpha = 0.24f) else SpaceSurface,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.5.dp, if (selected) accent else SpaceBorder),
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(12.dp))
              .clickable(enabled = enabled) { onSelectBallType(type) }
              .testTag("ball_chip_${type.name.lowercase()}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = ballIcon(type),
              contentDescription = type.label,
              tint = if (enabled || selected) accent else TextSecondary.copy(alpha = 0.4f),
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = if (count != null) "${type.label} ($count)" else type.label,
              style = MaterialTheme.typography.labelSmall,
              color = if (enabled || selected) Color.White else TextSecondary.copy(alpha = 0.4f),
            )
          }
        }
      }
    }

    if (hud.phase == GamePhase.SHOOTING) {
      Surface(
        color = if (hud.fastForward) NeonAmber.copy(alpha = 0.25f) else SpaceSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (hud.fastForward) NeonAmber else SpaceBorder),
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggleFastForward() }
            .testTag("speed_2x_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.FastForward,
            contentDescription = stringResource(R.string.speed_2x),
            tint = if (hud.fastForward) NeonAmber else Color.White,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(2.dp))
          Text(
            text = stringResource(R.string.speed_2x),
            style = MaterialTheme.typography.labelSmall,
            color = if (hud.fastForward) NeonAmber else Color.White,
          )
        }
      }

      Surface(
        color = NeonCoral.copy(alpha = 0.2f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NeonCoral),
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onRecallBalls() }
            .testTag("recall_balls_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.KeyboardDoubleArrowDown,
          contentDescription = stringResource(R.string.recall_balls),
          tint = NeonCoral,
          modifier = Modifier.padding(10.dp).size(20.dp),
        )
      }
    }
  }
}

private fun ballIcon(type: BallType): ImageVector {
  return when (type) {
    BallType.STANDARD -> Icons.Rounded.AutoAwesome
    BallType.MULTI -> Icons.Rounded.CallSplit
    BallType.LASER -> Icons.Rounded.Bolt
    BallType.FIRE -> Icons.Rounded.LocalFireDepartment
    BallType.EXPLOSIVE -> Icons.Rounded.Whatshot
    BallType.RAINBOW -> Icons.Rounded.Star
  }
}

@Composable
private fun PauseOverlay(
  onResume: () -> Unit,
  onRestart: () -> Unit,
  onMenu: () -> Unit,
) {
  OverlayBackdrop {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(R.string.paused_title),
        style = MaterialTheme.typography.headlineMedium,
        color = NeonCyan,
      )
      Spacer(Modifier.height(4.dp))
      Button(
        onClick = onResume,
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("resume_button"),
        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = SpaceVoid),
      ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.resume), style = MaterialTheme.typography.labelLarge)
      }
      OutlinedButton(
        onClick = onRestart,
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pause_restart_button"),
        border = BorderStroke(1.dp, SpaceBorder),
      ) {
        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.restart), color = Color.White)
      }
      OutlinedButton(
        onClick = onMenu,
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pause_menu_button"),
        border = BorderStroke(1.dp, SpaceBorder),
      ) {
        Icon(Icons.Rounded.Home, contentDescription = null, tint = TextSecondary)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.main_menu), color = TextSecondary)
      }
    }
  }
}

@Composable
private fun VictoryOverlay(
  hud: GameHudState,
  onNextLevel: () -> Unit,
  onReplay: () -> Unit,
  onMenu: () -> Unit,
) {
  OverlayBackdrop {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(R.string.victory_title),
        style = MaterialTheme.typography.headlineMedium,
        color = NeonEmerald,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (i in 1..3) {
          val earned = i <= hud.earnedStars
          Icon(
            imageVector = if (earned) Icons.Rounded.Star else Icons.Rounded.StarOutline,
            contentDescription = "Star $i",
            tint = if (earned) NeonAmber else SpaceBorder,
            modifier = Modifier.size(40.dp),
          )
        }
      }
      Text(
        text = "${stringResource(R.string.score_label)}: ${hud.score}",
        style = MaterialTheme.typography.titleLarge,
        color = Color.White,
      )
      if (hud.levelNumber < LevelGenerator.TOTAL_LEVELS) {
        Button(
          onClick = onNextLevel,
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("next_level_button"),
          colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = SpaceVoid),
        ) {
          Text(stringResource(R.string.next_level), style = MaterialTheme.typography.labelLarge)
        }
      }
      OutlinedButton(
        onClick = onReplay,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("victory_replay_button"),
        border = BorderStroke(1.dp, SpaceBorder),
      ) {
        Text(stringResource(R.string.restart), color = Color.White)
      }
      OutlinedButton(
        onClick = onMenu,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("victory_menu_button"),
        border = BorderStroke(1.dp, SpaceBorder),
      ) {
        Text(stringResource(R.string.main_menu), color = TextSecondary)
      }
    }
  }
}

@Composable
private fun GameOverOverlay(
  hud: GameHudState,
  onRetry: () -> Unit,
  onMenu: () -> Unit,
) {
  OverlayBackdrop {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(R.string.game_over_title),
        style = MaterialTheme.typography.headlineMedium,
        color = NeonCoral,
      )
      Text(
        text =
          if (hud.mode == GameMode.CHALLENGE && hud.shotsRemaining == 0) {
            stringResource(R.string.challenge_over_subtitle)
          } else {
            stringResource(R.string.game_over_subtitle)
          },
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
        textAlign = TextAlign.Center,
      )
      Text(
        text = "${stringResource(R.string.score_label)}: ${hud.score}",
        style = MaterialTheme.typography.titleLarge,
        color = Color.White,
      )
      Button(
        onClick = onRetry,
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("try_again_button"),
        colors = ButtonDefaults.buttonColors(containerColor = NeonCoral, contentColor = Color.White),
      ) {
        Icon(Icons.Rounded.Refresh, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.try_again), style = MaterialTheme.typography.labelLarge)
      }
      OutlinedButton(
        onClick = onMenu,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("gameover_menu_button"),
        border = BorderStroke(1.dp, SpaceBorder),
      ) {
        Text(stringResource(R.string.main_menu), color = TextSecondary)
      }
    }
  }
}

@Composable
private fun OverlayBackdrop(content: @Composable () -> Unit) {
  Box(
    modifier = Modifier.fillMaxSize().background(SpaceVoid.copy(alpha = 0.8f)),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = SpaceSurface),
      border = BorderStroke(1.5.dp, SpaceBorder),
      modifier = Modifier.padding(24.dp).widthIn(max = 360.dp).fillMaxWidth(),
    ) {
      Box(modifier = Modifier.padding(24.dp)) { content() }
    }
  }
}
