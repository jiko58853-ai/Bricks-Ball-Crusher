package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.levels.LevelGenerator
import com.example.game.model.GameMode
import com.example.game.viewmodel.GameViewModel
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.SpaceBorder
import com.example.ui.theme.SpaceNavy
import com.example.ui.theme.SpaceSurface
import com.example.ui.theme.SpaceSurfaceElevated
import com.example.ui.theme.SpaceVoid
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MainMenuScreen(viewModel: GameViewModel) {
  val progress = viewModel.progress
  val settings = progress.settings

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(SpaceNavy, SpaceVoid)))
  ) {
    AnimatedMenuBackdrop()

    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .widthIn(max = 540.dp)
          .align(Alignment.Center)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top Quick Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(
            onClick = { viewModel.toggleSfx(!settings.sfxEnabled) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("menu_sfx_toggle"),
          ) {
            Icon(
              imageVector =
                if (settings.sfxEnabled) Icons.AutoMirrored.Rounded.VolumeUp
                else Icons.AutoMirrored.Rounded.VolumeOff,
              contentDescription = stringResource(R.string.sfx_label),
              tint = if (settings.sfxEnabled) NeonCyan else TextSecondary,
            )
          }
          IconButton(
            onClick = { viewModel.toggleMusic(!settings.musicEnabled) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("menu_music_toggle"),
          ) {
            Icon(
              imageVector =
                if (settings.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
              contentDescription = stringResource(R.string.music_label),
              tint = if (settings.musicEnabled) NeonMagenta else TextSecondary,
            )
          }
        }

        IconButton(
          onClick = { viewModel.openSettings() },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("menu_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = stringResource(R.string.settings_title),
            tint = Color.White,
          )
        }
      }

      Spacer(Modifier.height(8.dp))

      // Emblem & Hero Title
      Image(
        painter = painterResource(id = R.drawable.app_src_main_res_drawable_img_launcher_art_1796628684748),
        contentDescription = stringResource(R.string.app_name),
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.size(92.dp)
            .clip(RoundedCornerShape(24.dp)),
      )
      Spacer(Modifier.height(12.dp))
      Text(
        text = stringResource(R.string.app_name).uppercase(),
        style = MaterialTheme.typography.displayMedium,
        color = Color.White,
        textAlign = TextAlign.Center,
      )
      Text(
        text = stringResource(R.string.tagline),
        style = MaterialTheme.typography.labelLarge,
        color = NeonCyan,
        textAlign = TextAlign.Center,
      )

      Spacer(Modifier.height(16.dp))

      // Player Stats Summary Ribbon
      Surface(
        color = SpaceSurface.copy(alpha = 0.9f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SpaceBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          StatPill(stringResource(R.string.stats_stars), "${progress.totalStars}", NeonAmber)
          StatPill(
            stringResource(R.string.stats_unlocked),
            "${progress.highestUnlockedLevel}/${LevelGenerator.TOTAL_LEVELS}",
            NeonCyan,
          )
          StatPill(
            stringResource(R.string.stats_high_score),
            "${maxOf(progress.highScoreClassic, progress.highScoreEndless)}",
            NeonMagenta,
          )
        }
      }

      Spacer(Modifier.height(18.dp))

      // Primary Hero Play CTA
      Button(
        onClick = { viewModel.startGame(GameMode.CLASSIC, progress.highestUnlockedLevel) },
        modifier = Modifier.fillMaxWidth().height(58.dp).testTag("play_button"),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = SpaceVoid),
      ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(8.dp))
        Text(
          text =
            if (progress.highestUnlockedLevel > 1) {
              stringResource(R.string.continue_level, progress.highestUnlockedLevel)
            } else {
              stringResource(R.string.play_classic)
            },
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
      }

      Spacer(Modifier.height(10.dp))

      OutlinedButton(
        onClick = { viewModel.openLevelSelect(GameMode.CLASSIC) },
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("level_select_button"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SpaceBorder),
      ) {
        Icon(Icons.Rounded.GridView, contentDescription = null, tint = NeonCyan)
        Spacer(Modifier.width(8.dp))
        Text(
          text = "${stringResource(R.string.levels_title)} (120)",
          style = MaterialTheme.typography.labelLarge,
          color = Color.White,
        )
      }

      Spacer(Modifier.height(20.dp))

      Text(
        text = stringResource(R.string.game_modes),
        style = MaterialTheme.typography.labelLarge,
        color = TextSecondary,
        modifier = Modifier.align(Alignment.Start),
      )
      Spacer(Modifier.height(10.dp))

      ModeCard(
        title = stringResource(R.string.mode_classic_title),
        subtitle = stringResource(R.string.mode_classic_desc),
        badge = "BEST ${progress.highScoreClassic}",
        accent = NeonCyan,
        icon = Icons.Rounded.Bolt,
        testTag = "mode_card_classic",
        onClick = { viewModel.startGame(GameMode.CLASSIC, progress.highestUnlockedLevel) },
      )
      Spacer(Modifier.height(10.dp))
      ModeCard(
        title = stringResource(R.string.mode_endless_title),
        subtitle = stringResource(R.string.mode_endless_desc),
        badge = "WAVE ${progress.bestEndlessWave} • ${progress.highScoreEndless}",
        accent = NeonMagenta,
        icon = Icons.Rounded.AllInclusive,
        testTag = "mode_card_endless",
        onClick = { viewModel.startGame(GameMode.ENDLESS, 1) },
      )
      Spacer(Modifier.height(10.dp))
      ModeCard(
        title = stringResource(R.string.mode_challenge_title),
        subtitle = stringResource(R.string.mode_challenge_desc),
        badge = "${progress.clearedChallengeLevels.size} CLEARED",
        accent = NeonAmber,
        icon = Icons.Rounded.Timer,
        testTag = "mode_card_challenge",
        onClick = { viewModel.openLevelSelect(GameMode.CHALLENGE) },
      )
      Spacer(Modifier.height(10.dp))
      ModeCard(
        title = stringResource(R.string.mode_rescue_title),
        subtitle = stringResource(R.string.mode_rescue_desc),
        badge = "${progress.clearedRescueLevels.size} CLEARED",
        accent = NeonEmerald,
        icon = Icons.Rounded.Shield,
        testTag = "mode_card_rescue",
        onClick = { viewModel.openLevelSelect(GameMode.RESCUE) },
      )
      Spacer(Modifier.height(20.dp))
    }
  }
}

@Composable
private fun StatPill(label: String, value: String, color: Color) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(text = value, style = MaterialTheme.typography.titleLarge, color = color)
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
  }
}

@Composable
private fun ModeCard(
  title: String,
  subtitle: String,
  badge: String,
  accent: Color,
  icon: ImageVector,
  testTag: String,
  onClick: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = SpaceSurface),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        color = accent.copy(alpha = 0.18f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.size(48.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(imageVector = icon, contentDescription = title, tint = accent)
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(text = title, style = MaterialTheme.typography.titleMedium, color = Color.White)
          Text(text = badge, style = MaterialTheme.typography.labelSmall, color = accent)
        }
        Spacer(Modifier.height(3.dp))
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
      }
    }
  }
}

@Composable
fun LevelSelectScreen(viewModel: GameViewModel) {
  BackHandler { viewModel.openMenu() }

  val progress = viewModel.progress
  val activeMode = viewModel.levelSelectMode
  val selectableModes = listOf(GameMode.CLASSIC, GameMode.CHALLENGE, GameMode.RESCUE)

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(SpaceNavy, SpaceVoid)))
        .statusBarsPadding()
        .navigationBarsPadding()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = { viewModel.openMenu() },
        modifier = Modifier.minimumInteractiveComponentSize().testTag("level_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = stringResource(R.string.main_menu),
          tint = Color.White,
        )
      }
      Text(
        text = stringResource(R.string.levels_title),
        style = MaterialTheme.typography.headlineMedium,
        color = Color.White,
      )
    }

    TabRow(
      selectedTabIndex = selectableModes.indexOf(activeMode).coerceAtLeast(0),
      containerColor = SpaceSurface,
      contentColor = NeonCyan,
    ) {
      selectableModes.forEach { mode ->
        Tab(
          selected = mode == activeMode,
          onClick = { viewModel.setLevelSelectTab(mode) },
          text = { Text(mode.name, style = MaterialTheme.typography.labelLarge) },
          modifier = Modifier.testTag("level_tab_${mode.name.lowercase()}"),
        )
      }
    }

    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 66.dp),
      contentPadding = PaddingValues(16.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      items(LevelGenerator.TOTAL_LEVELS) { index ->
        val lvl = index + 1
        val unlocked =
          when (activeMode) {
            GameMode.CLASSIC -> lvl <= progress.highestUnlockedLevel
            else -> true
          }
        val stars =
          when (activeMode) {
            GameMode.CLASSIC -> progress.levelStars[lvl] ?: 0
            GameMode.CHALLENGE -> if (progress.clearedChallengeLevels.contains(lvl)) 3 else 0
            GameMode.RESCUE -> if (progress.clearedRescueLevels.contains(lvl)) 3 else 0
            GameMode.ENDLESS -> 0
          }

        Surface(
          color = if (unlocked) SpaceSurfaceElevated else SpaceSurface.copy(alpha = 0.45f),
          shape = RoundedCornerShape(14.dp),
          border =
            BorderStroke(
              1.dp,
              when {
                stars == 3 -> NeonAmber.copy(alpha = 0.7f)
                unlocked -> NeonCyan.copy(alpha = 0.4f)
                else -> SpaceBorder.copy(alpha = 0.4f)
              },
            ),
          modifier =
            Modifier.aspectRatio(1f)
              .clip(RoundedCornerShape(14.dp))
              .clickable(enabled = unlocked) { viewModel.startGame(activeMode, lvl) }
              .testTag("level_tile_$lvl"),
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            if (!unlocked) {
              Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Locked",
                tint = TextSecondary.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp),
              )
            } else {
              Text(
                text = lvl.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
              )
              Row {
                for (s in 1..3) {
                  Icon(
                    imageVector = if (s <= stars) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = null,
                    tint = if (s <= stars) NeonAmber else SpaceBorder,
                    modifier = Modifier.size(12.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun SettingsScreen(viewModel: GameViewModel) {
  BackHandler { viewModel.openMenu() }

  val settings = viewModel.progress.settings
  var showResetDialog by remember { mutableStateOf(false) }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(SpaceNavy, SpaceVoid)))
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { viewModel.openMenu() },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.main_menu),
            tint = Color.White,
          )
        }
        Text(
          text = stringResource(R.string.settings_title),
          style = MaterialTheme.typography.headlineMedium,
          color = Color.White,
        )
      }

      Spacer(Modifier.height(12.dp))

      SettingsToggleRow(
        label = stringResource(R.string.sfx_label),
        checked = settings.sfxEnabled,
        testTag = "setting_sfx_switch",
        onCheckedChange = { viewModel.toggleSfx(it) },
      )
      SettingsToggleRow(
        label = stringResource(R.string.music_label),
        checked = settings.musicEnabled,
        testTag = "setting_music_switch",
        onCheckedChange = { viewModel.toggleMusic(it) },
      )
      SettingsToggleRow(
        label = stringResource(R.string.haptics_label),
        checked = settings.hapticsEnabled,
        testTag = "setting_haptics_switch",
        onCheckedChange = { viewModel.toggleHaptics(it) },
      )
      SettingsToggleRow(
        label = stringResource(R.string.aim_guide_label),
        checked = settings.extendedAimGuide,
        testTag = "setting_aim_guide_switch",
        onCheckedChange = { viewModel.toggleAimGuide(it) },
      )

      Spacer(Modifier.height(24.dp))

      OutlinedButton(
        onClick = { showResetDialog = true },
        border = BorderStroke(1.dp, NeonCoral.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("reset_progress_button"),
      ) {
        Text(text = stringResource(R.string.reset_progress), color = NeonCoral)
      }
    }
  }

  if (showResetDialog) {
    AlertDialog(
      onDismissRequest = { showResetDialog = false },
      containerColor = SpaceSurface,
      title = { Text(stringResource(R.string.reset_confirm_title), color = Color.White) },
      text = { Text(stringResource(R.string.reset_confirm_body), color = TextSecondary) },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.resetAllProgress()
            showResetDialog = false
          },
          modifier = Modifier.testTag("confirm_reset_button"),
        ) {
          Text(stringResource(R.string.confirm), color = NeonCoral)
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetDialog = false }) {
          Text(stringResource(R.string.cancel), color = TextSecondary)
        }
      },
    )
  }
}

@Composable
private fun SettingsToggleRow(
  label: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Surface(
    color = SpaceSurface,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, SpaceBorder),
    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(text = label, style = MaterialTheme.typography.titleMedium, color = Color.White)
      Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.testTag(testTag),
        colors =
          SwitchDefaults.colors(
            checkedThumbColor = SpaceVoid,
            checkedTrackColor = NeonCyan,
            uncheckedTrackColor = SpaceSurfaceElevated,
          ),
      )
    }
  }
}

@Composable
private fun AnimatedMenuBackdrop() {
  val transition = rememberInfiniteTransition(label = "menu_bg")
  val phase by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 6.28318f,
      animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
      label = "phase",
    )

  Canvas(modifier = Modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    drawCircle(
      color = NeonCyan.copy(alpha = 0.08f),
      radius = w * 0.48f,
      center = Offset(w * 0.2f + cos(phase) * 32f, h * 0.18f + sin(phase) * 24f),
    )
    drawCircle(
      color = NeonMagenta.copy(alpha = 0.08f),
      radius = w * 0.42f,
      center = Offset(w * 0.85f + sin(phase) * 28f, h * 0.65f + cos(phase) * 30f),
    )
    drawCircle(
      color = NeonViolet.copy(alpha = 0.07f),
      radius = w * 0.35f,
      center = Offset(w * 0.45f + cos(phase * 0.7f) * 24f, h * 0.88f),
    )
  }
}
