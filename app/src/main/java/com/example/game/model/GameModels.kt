package com.example.game.model

import androidx.compose.ui.graphics.Color

enum class GameMode {
  CLASSIC,
  ENDLESS,
  CHALLENGE,
  RESCUE,
}

enum class BallType(val label: String) {
  STANDARD("Prism"),
  MULTI("Multi"),
  LASER("Laser"),
  FIRE("Fire"),
  EXPLOSIVE("Blast"),
  RAINBOW("Rainbow"),
}

enum class BrickShape {
  RECTANGLE,
  TRIANGLE_TL,
  TRIANGLE_TR,
  TRIANGLE_BL,
  TRIANGLE_BR,
  DIAMOND,
}

enum class BrickKind {
  NORMAL,
  ARMORED,
  BOMB,
  LASER_H,
  LASER_V,
  INDESTRUCTIBLE,
  RESCUE_CORE,
}

enum class PowerUpType {
  EXTRA_BALL,
  MULTI_SPLIT,
  LASER_BEAM,
  FIRE_CHARGE,
  EXPLOSIVE_PULSE,
  RAINBOW_SURGE,
}

enum class GamePhase {
  AIMING,
  SHOOTING,
  PAUSED,
  VICTORY,
  GAME_OVER,
}

enum class AppScreen {
  MENU,
  LEVEL_SELECT,
  GAME,
  SETTINGS,
}

data class Vec2(val x: Float, val y: Float)

data class BallEntity(
  val id: Int,
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  val radius: Float = 13f,
  var type: BallType = BallType.STANDARD,
  var active: Boolean = true,
  var splitUsed: Boolean = false,
  var bounceCount: Int = 0,
  var flatBounceCount: Int = 0,
  var rainbowPhase: Float = 0f,
  val trail: ArrayDeque<Vec2> = ArrayDeque(8),
)

data class BrickEntity(
  val id: Int,
  val col: Int,
  var row: Int,
  val x: Float,
  var y: Float,
  val width: Float,
  val height: Float,
  var hp: Int,
  val maxHp: Int,
  val shape: BrickShape = BrickShape.RECTANGLE,
  val kind: BrickKind = BrickKind.NORMAL,
  var hitFlash: Float = 0f,
) {
  val isDestructible: Boolean
    get() = kind != BrickKind.INDESTRUCTIBLE

  val centerX: Float
    get() = x + width * 0.5f

  val centerY: Float
    get() = y + height * 0.5f
}

data class PickupEntity(
  val id: Int,
  val col: Int,
  var row: Int,
  val x: Float,
  var y: Float,
  val radius: Float = 18f,
  val type: PowerUpType,
  var collected: Boolean = false,
  var pulse: Float = 0f,
)

data class Particle(
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  var size: Float,
  val color: Color,
  var life: Float,
  val maxLife: Float,
  var rotation: Float = 0f,
  var vRot: Float = 0f,
)

data class LaserEffect(
  val x1: Float,
  val y1: Float,
  val x2: Float,
  val y2: Float,
  val color: Color,
  var life: Float = 0.28f,
  val maxLife: Float = 0.28f,
)

data class ShockwaveEffect(
  val x: Float,
  val y: Float,
  var radius: Float = 10f,
  val maxRadius: Float = 160f,
  val color: Color,
  var life: Float = 0.34f,
  val maxLife: Float = 0.34f,
)

data class FloatingText(
  var x: Float,
  var y: Float,
  val text: String,
  val color: Color,
  var life: Float = 0.7f,
  val maxLife: Float = 0.7f,
)

data class PendingShot(
  var remainingBalls: Int,
  var cooldown: Float,
  val dirX: Float,
  val dirY: Float,
  val startX: Float,
  val startY: Float,
  val activeType: BallType,
)

data class GameSettings(
  val sfxEnabled: Boolean = true,
  val musicEnabled: Boolean = true,
  val hapticsEnabled: Boolean = true,
  val extendedAimGuide: Boolean = true,
)

data class PlayerProgress(
  val highestUnlockedLevel: Int = 1,
  val levelStars: Map<Int, Int> = emptyMap(),
  val highScoreClassic: Int = 0,
  val highScoreEndless: Int = 0,
  val bestEndlessWave: Int = 1,
  val highScoreChallenge: Int = 0,
  val clearedChallengeLevels: Set<Int> = emptySet(),
  val highScoreRescue: Int = 0,
  val clearedRescueLevels: Set<Int> = emptySet(),
  val settings: GameSettings = GameSettings(),
) {
  val totalStars: Int
    get() = levelStars.values.sum()
}

data class GameHudState(
  val mode: GameMode = GameMode.CLASSIC,
  val levelNumber: Int = 1,
  val wave: Int = 1,
  val score: Int = 0,
  val highScore: Int = 0,
  val ballCount: Int = 8,
  val ballsInFlight: Int = 0,
  val shotsRemaining: Int? = null,
  val rescueTotal: Int = 0,
  val rescueFreed: Int = 0,
  val phase: GamePhase = GamePhase.AIMING,
  val fastForward: Boolean = false,
  val selectedBallType: BallType = BallType.STANDARD,
  val specialCharges: Map<BallType, Int> =
    mapOf(
      BallType.MULTI to 2,
      BallType.LASER to 2,
      BallType.FIRE to 2,
      BallType.EXPLOSIVE to 2,
      BallType.RAINBOW to 1,
    ),
  val earnedStars: Int = 0,
  val progressFraction: Float = 0f,
  val comboCount: Int = 0,
)
