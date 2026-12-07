package com.example.game.viewmodel

import android.app.Application
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.ArcadeAudioEngine
import com.example.game.data.GameStorage
import com.example.game.engine.AudioCallbacks
import com.example.game.engine.PhysicsEngine
import com.example.game.levels.LevelGenerator
import com.example.game.model.AppScreen
import com.example.game.model.BallType
import com.example.game.model.GameHudState
import com.example.game.model.GameMode
import com.example.game.model.GamePhase
import com.example.game.model.GameSettings
import com.example.game.model.PlayerProgress
import kotlin.math.max
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {
  private val storage = GameStorage(application)
  private val audioEngine = ArcadeAudioEngine(application)
  private val vibrator: Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      application.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      application.getSystemService(Vibrator::class.java)
    }

  private val audioCallbacks =
    object : AudioCallbacks {
      override fun onShoot() = audioEngine.onShoot()

      override fun onHit(combo: Int) = audioEngine.onHit(combo)

      override fun onBrickDestroyed(isBomb: Boolean) {
        audioEngine.onBrickDestroyed(isBomb)
        if (isBomb) triggerHaptic(32L) else triggerHaptic(10L)
      }

      override fun onPowerUp() {
        audioEngine.onPowerUp()
        triggerHaptic(16L)
      }

      override fun onLaser() = audioEngine.onLaser()

      override fun onVictory() = audioEngine.onVictory()

      override fun onGameOver() = audioEngine.onGameOver()
    }

  val engine = PhysicsEngine(audioCallbacks)

  var progress by mutableStateOf(PlayerProgress())
    private set

  var currentScreen by mutableStateOf(AppScreen.MENU)
    private set

  var levelSelectMode by mutableStateOf(GameMode.CLASSIC)
    private set

  var hudState by mutableStateOf(GameHudState())
    private set

  var frameTick by mutableLongStateOf(0L)
    private set

  private var outcomeRecorded = false

  init {
    viewModelScope.launch {
      storage.progressFlow.collect { loaded ->
        progress = loaded
        audioEngine.sfxEnabled = loaded.settings.sfxEnabled
        audioEngine.setMusicState(loaded.settings.musicEnabled)
      }
    }
  }

  fun openMenu() {
    engine.pauseGame()
    currentScreen = AppScreen.MENU
  }

  fun openLevelSelect(mode: GameMode = GameMode.CLASSIC) {
    levelSelectMode = if (mode == GameMode.ENDLESS) GameMode.CLASSIC else mode
    currentScreen = AppScreen.LEVEL_SELECT
  }

  fun setLevelSelectTab(mode: GameMode) {
    levelSelectMode = mode
  }

  fun openSettings() {
    currentScreen = AppScreen.SETTINGS
  }

  fun startGame(mode: GameMode, levelNumber: Int = 1) {
    val best =
      when (mode) {
        GameMode.CLASSIC -> progress.highScoreClassic
        GameMode.ENDLESS -> progress.highScoreEndless
        GameMode.CHALLENGE -> progress.highScoreChallenge
        GameMode.RESCUE -> progress.highScoreRescue
      }
    outcomeRecorded = false
    engine.startLevel(mode, levelNumber, best)
    hudState = engine.hudState
    currentScreen = AppScreen.GAME
    frameTick++
  }

  fun restartCurrentLevel() {
    startGame(hudState.mode, hudState.levelNumber)
  }

  fun startNextLevel() {
    val next = (hudState.levelNumber + 1).coerceAtMost(LevelGenerator.TOTAL_LEVELS)
    startGame(hudState.mode, next)
  }

  fun stepFrame(dtSeconds: Float) {
    if (currentScreen != AppScreen.GAME) return
    engine.step(dtSeconds)
    val updated = engine.hudState
    hudState = updated
    frameTick++

    if (!outcomeRecorded && (updated.phase == GamePhase.VICTORY || updated.phase == GamePhase.GAME_OVER)) {
      outcomeRecorded = true
      recordOutcome(updated)
    }
  }

  fun onAimDrag(worldX: Float, worldY: Float) {
    engine.updateAimFromWorld(worldX, worldY)
    frameTick++
  }

  fun onAimRelease() {
    engine.launchShot()
    hudState = engine.hudState
    frameTick++
  }

  fun selectBallType(type: BallType) {
    engine.selectBallType(type)
    hudState = engine.hudState
    frameTick++
  }

  fun toggleFastForward() {
    engine.toggleFastForward()
    hudState = engine.hudState
  }

  fun recallBalls() {
    engine.recallBalls()
    hudState = engine.hudState
    frameTick++
  }

  fun pauseGame() {
    engine.pauseGame()
    hudState = engine.hudState
  }

  fun resumeGame() {
    engine.resumeGame()
    hudState = engine.hudState
  }

  fun toggleSfx(enabled: Boolean) {
    updateSettings(progress.settings.copy(sfxEnabled = enabled))
  }

  fun toggleMusic(enabled: Boolean) {
    updateSettings(progress.settings.copy(musicEnabled = enabled))
  }

  fun toggleHaptics(enabled: Boolean) {
    updateSettings(progress.settings.copy(hapticsEnabled = enabled))
  }

  fun toggleAimGuide(enabled: Boolean) {
    updateSettings(progress.settings.copy(extendedAimGuide = enabled))
  }

  fun resetAllProgress() {
    viewModelScope.launch {
      storage.resetProgress(progress.settings)
    }
  }

  fun onLifecyclePause() {
    audioEngine.stopMusic()
    if (currentScreen == AppScreen.GAME && hudState.phase == GamePhase.SHOOTING) {
      pauseGame()
    }
  }

  fun onLifecycleResume() {
    if (progress.settings.musicEnabled) {
      audioEngine.startMusicIfNeeded()
    }
  }

  private fun updateSettings(newSettings: GameSettings) {
    audioEngine.sfxEnabled = newSettings.sfxEnabled
    audioEngine.setMusicState(newSettings.musicEnabled)
    val updated = progress.copy(settings = newSettings)
    progress = updated
    viewModelScope.launch { storage.saveProgress(updated) }
  }

  private fun recordOutcome(state: GameHudState) {
    var next = progress
    when (state.mode) {
      GameMode.CLASSIC -> {
        val prevStars = next.levelStars[state.levelNumber] ?: 0
        val newStars =
          if (state.phase == GamePhase.VICTORY) max(prevStars, state.earnedStars) else prevStars
        val starsMap = next.levelStars.toMutableMap()
        if (newStars > 0) starsMap[state.levelNumber] = newStars
        val unlocked =
          if (state.phase == GamePhase.VICTORY) {
            max(next.highestUnlockedLevel, (state.levelNumber + 1).coerceAtMost(LevelGenerator.TOTAL_LEVELS))
          } else {
            next.highestUnlockedLevel
          }
        next =
          next.copy(
            highestUnlockedLevel = unlocked,
            levelStars = starsMap,
            highScoreClassic = max(next.highScoreClassic, state.score),
          )
      }
      GameMode.ENDLESS -> {
        next =
          next.copy(
            highScoreEndless = max(next.highScoreEndless, state.score),
            bestEndlessWave = max(next.bestEndlessWave, state.wave),
          )
      }
      GameMode.CHALLENGE -> {
        val cleared = next.clearedChallengeLevels.toMutableSet()
        if (state.phase == GamePhase.VICTORY) cleared.add(state.levelNumber)
        next =
          next.copy(
            clearedChallengeLevels = cleared,
            highScoreChallenge = max(next.highScoreChallenge, state.score),
          )
      }
      GameMode.RESCUE -> {
        val cleared = next.clearedRescueLevels.toMutableSet()
        if (state.phase == GamePhase.VICTORY) cleared.add(state.levelNumber)
        next =
          next.copy(
            clearedRescueLevels = cleared,
            highScoreRescue = max(next.highScoreRescue, state.score),
          )
      }
    }
    progress = next
    viewModelScope.launch { storage.saveProgress(next) }
  }

  private fun triggerHaptic(durationMs: Long) {
    if (!progress.settings.hapticsEnabled) return
    try {
      val v = vibrator ?: return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
      } else {
        @Suppress("DEPRECATION")
        v.vibrate(durationMs)
      }
    } catch (_: Throwable) {
    }
  }

  override fun onCleared() {
    super.onCleared()
    audioEngine.release()
  }
}
