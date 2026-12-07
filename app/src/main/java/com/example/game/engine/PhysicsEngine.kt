package com.example.game.engine

import androidx.compose.ui.graphics.Color
import com.example.game.levels.BoardSpec
import com.example.game.levels.LevelGenerator
import com.example.game.model.BallEntity
import com.example.game.model.BallType
import com.example.game.model.BrickEntity
import com.example.game.model.BrickKind
import com.example.game.model.BrickShape
import com.example.game.model.FloatingText
import com.example.game.model.GameHudState
import com.example.game.model.GameMode
import com.example.game.model.GamePhase
import com.example.game.model.LaserEffect
import com.example.game.model.Particle
import com.example.game.model.PendingShot
import com.example.game.model.PickupEntity
import com.example.game.model.PowerUpType
import com.example.game.model.ShockwaveEffect
import com.example.game.model.Vec2
import com.example.ui.theme.BrickAmber
import com.example.ui.theme.BrickBlue
import com.example.ui.theme.BrickCoral
import com.example.ui.theme.BrickCyan
import com.example.ui.theme.BrickEmerald
import com.example.ui.theme.BrickMagenta
import com.example.ui.theme.BrickSteel
import com.example.ui.theme.BrickViolet
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

interface AudioCallbacks {
  fun onShoot()

  fun onHit(combo: Int)

  fun onBrickDestroyed(isBomb: Boolean)

  fun onPowerUp()

  fun onLaser()

  fun onVictory()

  fun onGameOver()
}

class PhysicsEngine(private val audio: AudioCallbacks? = null) {
  val balls = mutableListOf<BallEntity>()
  val bricks = mutableListOf<BrickEntity>()
  val pickups = mutableListOf<PickupEntity>()
  val particles = mutableListOf<Particle>()
  val lasers = mutableListOf<LaserEffect>()
  val shockwaves = mutableListOf<ShockwaveEffect>()
  val floatingTexts = mutableListOf<FloatingText>()

  var launcherX: Float = BoardSpec.WORLD_WIDTH * 0.5f
  var launcherY: Float = BoardSpec.LAUNCHER_Y
  var nextReturnX: Float? = null
  var aimAngleRad: Float = -PI.toFloat() / 2f
  var isAiming: Boolean = false
  var shakeIntensity: Float = 0f

  var hudState = GameHudState()
    private set

  private var pendingShot: PendingShot? = null
  private var nextEntityId = 10000
  private var starThresholds = Triple(1000, 2500, 5000)
  private var turnElapsed = 0f
  private var extraBallsEarnedThisTurn = 0
  private val rng = Random(42)

  fun startLevel(mode: GameMode, levelNumber: Int, highScore: Int) {
    balls.clear()
    bricks.clear()
    pickups.clear()
    particles.clear()
    lasers.clear()
    shockwaves.clear()
    floatingTexts.clear()
    pendingShot = null

    val generated = LevelGenerator.generate(mode, levelNumber)
    bricks.addAll(generated.bricks)
    pickups.addAll(generated.pickups)
    starThresholds = generated.starThresholds
    nextEntityId = 10000

    launcherX = BoardSpec.WORLD_WIDTH * 0.5f
    launcherY = BoardSpec.LAUNCHER_Y
    nextReturnX = null
    aimAngleRad = -PI.toFloat() / 2f
    isAiming = false
    shakeIntensity = 0f
    turnElapsed = 0f
    extraBallsEarnedThisTurn = 0

    hudState =
      GameHudState(
        mode = mode,
        levelNumber = levelNumber,
        wave = 1,
        score = 0,
        highScore = highScore,
        ballCount = generated.initialBalls,
        ballsInFlight = 0,
        shotsRemaining = generated.maxShots,
        rescueTotal = generated.rescueTarget,
        rescueFreed = 0,
        phase = GamePhase.AIMING,
        fastForward = false,
        selectedBallType = BallType.STANDARD,
        specialCharges =
          mapOf(
            BallType.MULTI to 2,
            BallType.LASER to 2,
            BallType.FIRE to 2,
            BallType.EXPLOSIVE to 2,
            BallType.RAINBOW to 1,
          ),
        earnedStars = 0,
        progressFraction = 0f,
        comboCount = 0,
      )
  }

  fun selectBallType(type: BallType) {
    if (hudState.phase != GamePhase.AIMING) return
    if (type != BallType.STANDARD && (hudState.specialCharges[type] ?: 0) <= 0) return
    hudState = hudState.copy(selectedBallType = type)
  }

  fun toggleFastForward() {
    hudState = hudState.copy(fastForward = !hudState.fastForward)
  }

  fun pauseGame() {
    if (hudState.phase == GamePhase.AIMING || hudState.phase == GamePhase.SHOOTING) {
      hudState = hudState.copy(phase = GamePhase.PAUSED)
    }
  }

  fun resumeGame() {
    if (hudState.phase == GamePhase.PAUSED) {
      val resumedPhase =
        if (balls.isNotEmpty() || pendingShot != null) GamePhase.SHOOTING else GamePhase.AIMING
      hudState = hudState.copy(phase = resumedPhase)
    }
  }

  fun recallBalls() {
    if (hudState.phase != GamePhase.SHOOTING) return
    pendingShot = null
    val targetX = nextReturnX ?: launcherX
    balls.forEach { ball ->
      ball.active = false
      ball.x = targetX
      ball.y = launcherY
    }
    balls.clear()
    finishTurn()
  }

  fun updateAimFromWorld(worldX: Float, worldY: Float) {
    if (hudState.phase != GamePhase.AIMING) return
    val dx = worldX - launcherX
    val dy = worldY - launcherY
    if (dy >= -24f) return
    var angle = atan2(dy, dx)
    val minAngle = -PI.toFloat() + 0.14f
    val maxAngle = -0.14f
    angle = angle.coerceIn(minAngle, maxAngle)
    aimAngleRad = angle
    isAiming = true
  }

  fun launchShot() {
    if (hudState.phase != GamePhase.AIMING || !isAiming) return
    isAiming = false

    val chosenType = hudState.selectedBallType
    val updatedCharges = hudState.specialCharges.toMutableMap()
    if (chosenType != BallType.STANDARD) {
      val curr = updatedCharges[chosenType] ?: 0
      if (curr > 0) updatedCharges[chosenType] = curr - 1
    }

    val dirX = cos(aimAngleRad)
    val dirY = sin(aimAngleRad)

    pendingShot =
      PendingShot(
        remainingBalls = hudState.ballCount,
        cooldown = 0f,
        dirX = dirX,
        dirY = dirY,
        startX = launcherX,
        startY = launcherY,
        activeType = chosenType,
      )
    nextReturnX = null
    turnElapsed = 0f
    extraBallsEarnedThisTurn = 0

    val nextShots = hudState.shotsRemaining?.let { max(0, it - 1) }
    hudState =
      hudState.copy(
        phase = GamePhase.SHOOTING,
        shotsRemaining = nextShots,
        specialCharges = updatedCharges,
        selectedBallType = BallType.STANDARD,
        comboCount = 0,
      )
  }

  fun computeAimTrajectory(extended: Boolean): List<Vec2> {
    val points = mutableListOf<Vec2>()
    var x = launcherX
    var y = launcherY
    var vx = cos(aimAngleRad)
    var vy = sin(aimAngleRad)
    points.add(Vec2(x, y))

    val step = 6f
    val maxSteps = if (extended) 260 else 150
    var bounces = 0
    val maxBounces = if (extended) 2 else 1

    for (i in 0 until maxSteps) {
      x += vx * step
      y += vy * step

      if (x - BoardSpec.BALL_RADIUS <= 0f) {
        x = BoardSpec.BALL_RADIUS
        vx = abs(vx)
        points.add(Vec2(x, y))
        bounces++
        if (bounces > maxBounces) break
      } else if (x + BoardSpec.BALL_RADIUS >= BoardSpec.WORLD_WIDTH) {
        x = BoardSpec.WORLD_WIDTH - BoardSpec.BALL_RADIUS
        vx = -abs(vx)
        points.add(Vec2(x, y))
        bounces++
        if (bounces > maxBounces) break
      }

      if (y - BoardSpec.BALL_RADIUS <= BoardSpec.TOP_MARGIN) {
        y = BoardSpec.TOP_MARGIN + BoardSpec.BALL_RADIUS
        vy = abs(vy)
        points.add(Vec2(x, y))
        bounces++
        if (bounces > maxBounces) break
      }

      var hitBrick = false
      for (brick in bricks) {
        val normal = detectBrickCollision(x, y, BoardSpec.BALL_RADIUS, brick)
        if (normal != null) {
          points.add(Vec2(x, y))
          if (bounces < maxBounces) {
            val dot = vx * normal.x + vy * normal.y
            vx -= 2f * dot * normal.x
            vy -= 2f * dot * normal.y
            bounces++
          } else {
            hitBrick = true
          }
          break
        }
      }
      if (hitBrick) break
      if (y > launcherY) break
    }
    points.add(Vec2(x, y))
    return points
  }

  fun step(rawDt: Float) {
    val dt = rawDt.coerceIn(0f, 0.033f)

    // Update particles, lasers, shockwaves, floating texts, and shake even in victory/aiming
    updateEffects(dt)

    if (hudState.phase != GamePhase.SHOOTING) return

    val simSpeed = if (hudState.fastForward) 2.1f else 1f
    val totalDt = dt * simSpeed
    turnElapsed += totalDt

    // Spawn pending balls
    pendingShot?.let { shot ->
      shot.cooldown -= totalDt
      while (shot.remainingBalls > 0 && shot.cooldown <= 0f) {
        val isFirstSpecial =
          shot.activeType != BallType.STANDARD && shot.remainingBalls == hudState.ballCount
        val ballType =
          if (isFirstSpecial || (shot.activeType != BallType.STANDARD && shot.remainingBalls % 4 == 0)) {
            shot.activeType
          } else {
            BallType.STANDARD
          }
        balls.add(
          BallEntity(
            id = nextEntityId++,
            x = shot.startX,
            y = shot.startY,
            vx = shot.dirX * BoardSpec.BALL_SPEED,
            vy = shot.dirY * BoardSpec.BALL_SPEED,
            radius = BoardSpec.BALL_RADIUS,
            type = ballType,
          )
        )
        audio?.onShoot()
        shot.remainingBalls--
        shot.cooldown += 0.055f
      }
      if (shot.remainingBalls <= 0) {
        pendingShot = null
      }
    }

    // Sub-step balls for rock-solid collision detection
    val maxStepDist = BoardSpec.BALL_RADIUS * 0.42f
    val moveDist = BoardSpec.BALL_SPEED * totalDt
    val subSteps = max(1, (moveDist / maxStepDist).toInt() + 1)
    val subDt = totalDt / subSteps

    val newlySpawnedBalls = mutableListOf<BallEntity>()

    for (stepIdx in 0 until subSteps) {
      val iterator = balls.iterator()
      while (iterator.hasNext()) {
        val ball = iterator.next()
        if (!ball.active) {
          iterator.remove()
          continue
        }

        if (ball.type == BallType.RAINBOW) {
          ball.rainbowPhase = (ball.rainbowPhase + subDt * 6f) % 6f
        }

        if (stepIdx == 0) {
          ball.trail.addLast(Vec2(ball.x, ball.y))
          if (ball.trail.size > 7) ball.trail.removeFirst()
        }

        ball.x += ball.vx * subDt
        ball.y += ball.vy * subDt

        // Wall collisions
        if (ball.x - ball.radius < 0f) {
          ball.x = ball.radius
          ball.vx = abs(ball.vx)
          ensureMinimumVerticalVelocity(ball)
        } else if (ball.x + ball.radius > BoardSpec.WORLD_WIDTH) {
          ball.x = BoardSpec.WORLD_WIDTH - ball.radius
          ball.vx = -abs(ball.vx)
          ensureMinimumVerticalVelocity(ball)
        }

        if (ball.y - ball.radius < BoardSpec.TOP_MARGIN) {
          ball.y = BoardSpec.TOP_MARGIN + ball.radius
          ball.vy = abs(ball.vy)
        }

        // Return to floor
        if (ball.y + ball.radius >= launcherY && ball.vy > 0f) {
          ball.active = false
          if (nextReturnX == null) {
            nextReturnX = ball.x.coerceIn(32f, BoardSpec.WORLD_WIDTH - 32f)
          }
          iterator.remove()
          continue
        }

        // Pickup collisions
        for (pickup in pickups) {
          if (pickup.collected) continue
          val dist = hypot(ball.x - pickup.x, ball.y - pickup.y)
          if (dist <= ball.radius + pickup.radius) {
            pickup.collected = true
            handlePickup(pickup, ball, newlySpawnedBalls)
          }
        }

        // Brick collisions
        for (i in bricks.indices) {
          val brick = bricks[i]
          if (brick.hp <= 0) continue
          val normal = detectBrickCollision(ball.x, ball.y, ball.radius, brick) ?: continue

          // Reflect & push out slightly
          val dot = ball.vx * normal.x + ball.vy * normal.y
          if (dot < 0f) {
            ball.vx -= 2f * dot * normal.x
            ball.vy -= 2f * dot * normal.y
          }
          ball.x += normal.x * 2.2f
          ball.y += normal.y * 2.2f
          ball.bounceCount++

          if (abs(ball.vy) < BoardSpec.BALL_SPEED * 0.14f) {
            ball.flatBounceCount++
            ensureMinimumVerticalVelocity(ball, stronger = ball.flatBounceCount > 4)
          } else {
            ball.flatBounceCount = 0
          }

          // Anti-infinite loop safety
          if (turnElapsed > 35f && ball.vy < 0f) {
            ball.vy = abs(ball.vy)
          }

          // Special ball abilities on hit
          applyBallImpact(ball, brick, newlySpawnedBalls)
          break
        }
      }

      if (newlySpawnedBalls.isNotEmpty()) {
        if (balls.size + newlySpawnedBalls.size <= 260) {
          balls.addAll(newlySpawnedBalls)
        }
        newlySpawnedBalls.clear()
      }
    }

    // Remove destroyed bricks & pickups
    pickups.removeAll { it.collected }
    processDestroyedBricks()

    hudState = hudState.copy(ballsInFlight = balls.size + (pendingShot?.remainingBalls ?: 0))

    // Check early victory in Classic/Challenge/Rescue
    if (checkVictoryCondition()) return

    // Check if turn finished
    if (balls.isEmpty() && pendingShot == null) {
      finishTurn()
    }
  }

  private fun applyBallImpact(
    ball: BallEntity,
    brick: BrickEntity,
    newlySpawnedBalls: MutableList<BallEntity>,
  ) {
    val effectiveType =
      if (ball.type == BallType.RAINBOW) {
        when ((ball.bounceCount) % 4) {
          0 -> BallType.FIRE
          1 -> BallType.EXPLOSIVE
          2 -> BallType.LASER
          else -> BallType.MULTI
        }
      } else {
        ball.type
      }

    val damage =
      when (effectiveType) {
        BallType.FIRE -> 3
        BallType.EXPLOSIVE -> 2
        else -> 1
      }

    damageBrick(brick, damage, ball.x, ball.y)

    when (effectiveType) {
      BallType.MULTI -> {
        if (!ball.splitUsed && balls.size + newlySpawnedBalls.size < 180) {
          ball.splitUsed = true
          val angle = atan2(ball.vy, ball.vx)
          val speed = hypot(ball.vx, ball.vy).coerceAtLeast(BoardSpec.BALL_SPEED)
          listOf(-0.28f, 0.28f).forEach { offset ->
            newlySpawnedBalls.add(
              BallEntity(
                id = nextEntityId++,
                x = ball.x,
                y = ball.y,
                vx = cos(angle + offset) * speed,
                vy = sin(angle + offset) * speed,
                radius = ball.radius * 0.9f,
                type = BallType.STANDARD,
                splitUsed = true,
              )
            )
          }
          spawnBurst(ball.x, ball.y, NeonEmerald, 8)
        }
      }
      BallType.LASER -> {
        if (ball.bounceCount % 2 == 1) {
          fireCrossLaser(brick.centerX, brick.centerY, horizontal = true, vertical = false)
        }
      }
      BallType.EXPLOSIVE -> {
        triggerExplosion(brick.centerX, brick.centerY, radius = 145f, damage = 2)
      }
      BallType.FIRE -> {
        spawnBurst(brick.centerX, brick.centerY, NeonCoral, 6)
      }
      else -> Unit
    }
  }

  private fun handlePickup(
    pickup: PickupEntity,
    ball: BallEntity,
    newlySpawnedBalls: MutableList<BallEntity>,
  ) {
    audio?.onPowerUp()
    val charges = hudState.specialCharges.toMutableMap()
    when (pickup.type) {
      PowerUpType.EXTRA_BALL -> {
        extraBallsEarnedThisTurn++
        floatingTexts.add(FloatingText(pickup.x, pickup.y - 10f, "+1 BALL", NeonEmerald))
        spawnBurst(pickup.x, pickup.y, NeonEmerald, 10)
      }
      PowerUpType.MULTI_SPLIT -> {
        charges[BallType.MULTI] = (charges[BallType.MULTI] ?: 0) + 1
        val angle = atan2(ball.vy, ball.vx)
        val speed = hypot(ball.vx, ball.vy).coerceAtLeast(BoardSpec.BALL_SPEED)
        if (balls.size + newlySpawnedBalls.size < 180) {
          listOf(-0.35f, 0.35f).forEach { delta ->
            newlySpawnedBalls.add(
              BallEntity(
                id = nextEntityId++,
                x = pickup.x,
                y = pickup.y,
                vx = cos(angle + delta) * speed,
                vy = sin(angle + delta) * speed,
                radius = ball.radius,
                type = BallType.MULTI,
                splitUsed = true,
              )
            )
          }
        }
        floatingTexts.add(FloatingText(pickup.x, pickup.y - 10f, "MULTI x3!", NeonEmerald))
        spawnBurst(pickup.x, pickup.y, NeonEmerald, 12)
      }
      PowerUpType.LASER_BEAM -> {
        charges[BallType.LASER] = (charges[BallType.LASER] ?: 0) + 1
        fireCrossLaser(pickup.x, pickup.y, horizontal = true, vertical = true)
        floatingTexts.add(FloatingText(pickup.x, pickup.y - 10f, "LASER!", NeonCyan))
      }
      PowerUpType.FIRE_CHARGE -> {
        charges[BallType.FIRE] = (charges[BallType.FIRE] ?: 0) + 1
        ball.type = BallType.FIRE
        floatingTexts.add(FloatingText(pickup.x, pickup.y - 10f, "FIRE ORB!", NeonCoral))
        spawnBurst(pickup.x, pickup.y, NeonCoral, 12)
      }
      PowerUpType.EXPLOSIVE_PULSE -> {
        charges[BallType.EXPLOSIVE] = (charges[BallType.EXPLOSIVE] ?: 0) + 1
        ball.type = BallType.EXPLOSIVE
        floatingTexts.add(FloatingText(pickup.x, pickup.y - 10f, "BLAST ORB!", NeonAmber))
        spawnBurst(pickup.x, pickup.y, NeonAmber, 12)
      }
      PowerUpType.RAINBOW_SURGE -> {
        charges[BallType.RAINBOW] = (charges[BallType.RAINBOW] ?: 0) + 1
        ball.type = BallType.RAINBOW
        floatingTexts.add(FloatingText(pickup.x, pickup.y - 10f, "RAINBOW!", NeonMagenta))
        spawnBurst(pickup.x, pickup.y, NeonMagenta, 14)
      }
    }
    hudState = hudState.copy(specialCharges = charges, score = hudState.score + 25)
  }

  private fun damageBrick(brick: BrickEntity, damage: Int, hitX: Float, hitY: Float) {
    if (!brick.isDestructible) {
      brick.hitFlash = 0.14f
      spawnBurst(hitX, hitY, BrickSteel, 4)
      audio?.onHit(0)
      return
    }

    val applied = min(brick.hp, damage)
    brick.hp -= applied
    brick.hitFlash = 0.18f

    val combo = hudState.comboCount + 1
    val points = applied * 10 + min(combo, 25)
    val newScore = hudState.score + points
    hudState =
      hudState.copy(
        score = newScore,
        highScore = max(hudState.highScore, newScore),
        comboCount = combo,
      )

    if (brick.kind == BrickKind.LASER_H) {
      fireCrossLaser(brick.centerX, brick.centerY, horizontal = true, vertical = false)
    } else if (brick.kind == BrickKind.LASER_V) {
      fireCrossLaser(brick.centerX, brick.centerY, horizontal = false, vertical = true)
    }

    if (brick.hp <= 0) {
      audio?.onBrickDestroyed(brick.kind == BrickKind.BOMB)
      spawnBurst(brick.centerX, brick.centerY, brickColor(brick), 14)
      shakeIntensity = max(shakeIntensity, if (brick.kind == BrickKind.BOMB) 10f else 3.5f)
    } else {
      audio?.onHit(combo)
      spawnBurst(hitX, hitY, brickColor(brick), 4)
    }
  }

  private fun fireCrossLaser(cx: Float, cy: Float, horizontal: Boolean, vertical: Boolean) {
    audio?.onLaser()
    if (horizontal) {
      lasers.add(LaserEffect(0f, cy, BoardSpec.WORLD_WIDTH, cy, NeonCyan))
      bricks.forEach { b ->
        if (b.isDestructible && b.hp > 0 && abs(b.centerY - cy) < BoardSpec.CELL_SIZE * 0.45f) {
          b.hp -= 2
          b.hitFlash = 0.22f
          hudState = hudState.copy(score = hudState.score + 20)
        }
      }
    }
    if (vertical) {
      lasers.add(LaserEffect(cx, BoardSpec.TOP_MARGIN, cx, BoardSpec.DANGER_LINE_Y, NeonMagenta))
      bricks.forEach { b ->
        if (b.isDestructible && b.hp > 0 && abs(b.centerX - cx) < BoardSpec.CELL_SIZE * 0.45f) {
          b.hp -= 2
          b.hitFlash = 0.22f
          hudState = hudState.copy(score = hudState.score + 20)
        }
      }
    }
  }

  private fun triggerExplosion(cx: Float, cy: Float, radius: Float, damage: Int) {
    audio?.onBrickDestroyed(isBomb = true)
    shakeIntensity = max(shakeIntensity, 11f)
    shockwaves.add(ShockwaveEffect(cx, cy, maxRadius = radius, color = NeonAmber))
    spawnBurst(cx, cy, NeonAmber, 18)

    bricks.forEach { b ->
      if (b.isDestructible && b.hp > 0) {
        val d = hypot(b.centerX - cx, b.centerY - cy)
        if (d <= radius) {
          b.hp -= damage
          b.hitFlash = 0.24f
          hudState = hudState.copy(score = hudState.score + 15)
        }
      }
    }
  }

  private fun processDestroyedBricks() {
    val deadBombs = bricks.filter { it.hp <= 0 && it.kind == BrickKind.BOMB }
    val deadCores = bricks.count { it.hp <= 0 && it.kind == BrickKind.RESCUE_CORE }
    bricks.removeAll { it.hp <= 0 }

    if (deadCores > 0) {
      val freed = hudState.rescueFreed + deadCores
      hudState = hudState.copy(rescueFreed = freed, score = hudState.score + deadCores * 250)
      floatingTexts.add(FloatingText(BoardSpec.WORLD_WIDTH * 0.5f, 340f, "CORE RESCUED!", NeonCyan))
    }

    deadBombs.forEach { bomb ->
      triggerExplosion(bomb.centerX, bomb.centerY, radius = 165f, damage = 4)
      bricks.removeAll { it.hp <= 0 }
    }
  }

  private fun checkVictoryCondition(): Boolean {
    return when (hudState.mode) {
      GameMode.RESCUE -> {
        if (hudState.rescueTotal > 0 && hudState.rescueFreed >= hudState.rescueTotal) {
          triggerVictory()
          true
        } else {
          false
        }
      }
      GameMode.CLASSIC, GameMode.CHALLENGE -> {
        if (bricks.none { it.isDestructible }) {
          triggerVictory()
          true
        } else {
          false
        }
      }
      GameMode.ENDLESS -> false
    }
  }

  private fun triggerVictory() {
    pendingShot = null
    balls.clear()
    val bonus = (hudState.shotsRemaining ?: 0) * 150 + hudState.ballCount * 20
    val finalScore = hudState.score + bonus
    val stars =
      when {
        finalScore >= starThresholds.third -> 3
        finalScore >= starThresholds.second -> 2
        else -> 1
      }
    hudState =
      hudState.copy(
        phase = GamePhase.VICTORY,
        score = finalScore,
        highScore = max(hudState.highScore, finalScore),
        earnedStars = stars,
        ballsInFlight = 0,
      )
    audio?.onVictory()
  }

  private fun finishTurn() {
    if (checkVictoryCondition()) return

    if (hudState.mode == GameMode.CHALLENGE && hudState.shotsRemaining == 0) {
      hudState = hudState.copy(phase = GamePhase.GAME_OVER, ballsInFlight = 0)
      audio?.onGameOver()
      return
    }

    // Move launcher to first returned ball position
    nextReturnX?.let { launcherX = it }
    nextReturnX = null

    // Advance all bricks & pickups down by 1 row
    bricks.forEach { brick ->
      brick.row += 1
      brick.y += BoardSpec.CELL_SIZE
    }
    pickups.forEach { pickup ->
      pickup.row += 1
      pickup.y += BoardSpec.CELL_SIZE
    }

    // Remove pickups that drop below danger line
    pickups.removeAll { it.y + it.radius >= BoardSpec.DANGER_LINE_Y }

    // Check danger line breach (only destructible bricks cause breach; indestructible above danger line remove cleanly)
    bricks.removeAll { !it.isDestructible && it.y + it.height >= BoardSpec.DANGER_LINE_Y }
    val breached = bricks.any { it.isDestructible && it.y + it.height >= BoardSpec.DANGER_LINE_Y }

    if (breached) {
      hudState =
        hudState.copy(
          phase = GamePhase.GAME_OVER,
          ballCount = hudState.ballCount + extraBallsEarnedThisTurn,
          ballsInFlight = 0,
        )
      audio?.onGameOver()
      return
    }

    // In Endless mode, spawn a new top wave row!
    var nextWave = hudState.wave
    if (hudState.mode == GameMode.ENDLESS) {
      nextWave++
      val (newBricks, newPickups) = LevelGenerator.generateEndlessWave(nextWave, nextEntityId)
      nextEntityId += 20
      bricks.addAll(newBricks)
      pickups.addAll(newPickups)
    }

    hudState =
      hudState.copy(
        phase = GamePhase.AIMING,
        wave = nextWave,
        ballCount = hudState.ballCount + extraBallsEarnedThisTurn,
        ballsInFlight = 0,
      )
    extraBallsEarnedThisTurn = 0
  }

  private fun updateEffects(dt: Float) {
    if (shakeIntensity > 0f) {
      shakeIntensity = max(0f, shakeIntensity - dt * 28f)
    }

    bricks.forEach { b ->
      if (b.hitFlash > 0f) b.hitFlash = max(0f, b.hitFlash - dt)
    }
    pickups.forEach { p -> p.pulse = (p.pulse + dt * 4f) % (2f * PI.toFloat()) }

    val pIter = particles.iterator()
    while (pIter.hasNext()) {
      val p = pIter.next()
      p.life -= dt
      if (p.life <= 0f) {
        pIter.remove()
      } else {
        p.x += p.vx * dt
        p.y += p.vy * dt
        p.vy += 260f * dt
        p.rotation += p.vRot * dt
      }
    }

    val lIter = lasers.iterator()
    while (lIter.hasNext()) {
      val l = lIter.next()
      l.life -= dt
      if (l.life <= 0f) lIter.remove()
    }

    val sIter = shockwaves.iterator()
    while (sIter.hasNext()) {
      val s = sIter.next()
      s.life -= dt
      if (s.life <= 0f) {
        sIter.remove()
      } else {
        val t = 1f - (s.life / s.maxLife)
        s.radius = 12f + (s.maxRadius - 12f) * t
      }
    }

    val fIter = floatingTexts.iterator()
    while (fIter.hasNext()) {
      val f = fIter.next()
      f.life -= dt
      if (f.life <= 0f) fIter.remove() else f.y -= 42f * dt
    }
  }

  private fun spawnBurst(x: Float, y: Float, color: Color, count: Int) {
    if (particles.size > 220) return
    for (i in 0 until count) {
      val angle = rng.nextFloat() * 2f * PI.toFloat()
      val speed = 90f + rng.nextFloat() * 290f
      particles.add(
        Particle(
          x = x,
          y = y,
          vx = cos(angle) * speed,
          vy = sin(angle) * speed - 60f,
          size = 4f + rng.nextFloat() * 6f,
          color = color,
          life = 0.35f + rng.nextFloat() * 0.25f,
          maxLife = 0.6f,
          rotation = rng.nextFloat() * 360f,
          vRot = (rng.nextFloat() - 0.5f) * 360f,
        )
      )
    }
  }

  private fun ensureMinimumVerticalVelocity(ball: BallEntity, stronger: Boolean = false) {
    val minVy = BoardSpec.BALL_SPEED * (if (stronger) 0.28f else 0.16f)
    if (abs(ball.vy) < minVy) {
      val signY = if (ball.vy >= 0f) 1f else -1f
      val speed = hypot(ball.vx, ball.vy).coerceAtLeast(BoardSpec.BALL_SPEED)
      ball.vy = signY * minVy
      val newVxMag = kotlin.math.sqrt(max(1f, speed * speed - ball.vy * ball.vy))
      ball.vx = (if (ball.vx >= 0f) 1f else -1f) * newVxMag
    }
  }

  private fun detectBrickCollision(
    cx: Float,
    cy: Float,
    radius: Float,
    brick: BrickEntity,
  ): Vec2? {
    val left = brick.x
    val top = brick.y
    val right = brick.x + brick.width
    val bottom = brick.y + brick.height

    if (cx + radius < left || cx - radius > right || cy + radius < top || cy - radius > bottom) {
      return null
    }

    return when (brick.shape) {
      BrickShape.RECTANGLE -> circleVsAabbNormal(cx, cy, radius, left, top, right, bottom)
      BrickShape.TRIANGLE_TL ->
        circleVsPolygonNormal(
          cx,
          cy,
          radius,
          listOf(Vec2(left, top), Vec2(right, top), Vec2(left, bottom)),
        )
      BrickShape.TRIANGLE_TR ->
        circleVsPolygonNormal(
          cx,
          cy,
          radius,
          listOf(Vec2(left, top), Vec2(right, top), Vec2(right, bottom)),
        )
      BrickShape.TRIANGLE_BL ->
        circleVsPolygonNormal(
          cx,
          cy,
          radius,
          listOf(Vec2(left, top), Vec2(right, bottom), Vec2(left, bottom)),
        )
      BrickShape.TRIANGLE_BR ->
        circleVsPolygonNormal(
          cx,
          cy,
          radius,
          listOf(Vec2(right, top), Vec2(right, bottom), Vec2(left, bottom)),
        )
      BrickShape.DIAMOND -> {
        val mx = (left + right) * 0.5f
        val my = (top + bottom) * 0.5f
        circleVsPolygonNormal(
          cx,
          cy,
          radius,
          listOf(Vec2(mx, top), Vec2(right, my), Vec2(mx, bottom), Vec2(left, my)),
        )
      }
    }
  }

  private fun circleVsAabbNormal(
    cx: Float,
    cy: Float,
    radius: Float,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
  ): Vec2? {
    val closestX = cx.coerceIn(left, right)
    val closestY = cy.coerceIn(top, bottom)
    val dx = cx - closestX
    val dy = cy - closestY
    val distSq = dx * dx + dy * dy
    if (distSq > radius * radius) return null

    if (distSq > 0.0001f) {
      val dist = kotlin.math.sqrt(distSq)
      return Vec2(dx / dist, dy / dist)
    }

    val penLeft = cx - left
    val penRight = right - cx
    val penTop = cy - top
    val penBottom = bottom - cy
    val minPen = minOf(penLeft, penRight, penTop, penBottom)
    return when (minPen) {
      penLeft -> Vec2(-1f, 0f)
      penRight -> Vec2(1f, 0f)
      penTop -> Vec2(0f, -1f)
      else -> Vec2(0f, 1f)
    }
  }

  private fun circleVsPolygonNormal(
    cx: Float,
    cy: Float,
    radius: Float,
    vertices: List<Vec2>,
  ): Vec2? {
    var minDistSq = Float.MAX_VALUE
    var bestDx = 0f
    var bestDy = 0f

    for (i in vertices.indices) {
      val a = vertices[i]
      val b = vertices[(i + 1) % vertices.size]
      val abx = b.x - a.x
      val aby = b.y - a.y
      val lenSq = abx * abx + aby * aby
      val t = if (lenSq > 0f) (((cx - a.x) * abx + (cy - a.y) * aby) / lenSq).coerceIn(0f, 1f) else 0f
      val px = a.x + t * abx
      val py = a.y + t * aby
      val dx = cx - px
      val dy = cy - py
      val dSq = dx * dx + dy * dy
      if (dSq < minDistSq) {
        minDistSq = dSq
        bestDx = dx
        bestDy = dy
      }
    }

    if (minDistSq > radius * radius) return null
    val dist = kotlin.math.sqrt(max(0.0001f, minDistSq))
    return Vec2(bestDx / dist, bestDy / dist)
  }

  companion object {
    fun brickColor(brick: BrickEntity): Color {
      return when (brick.kind) {
        BrickKind.INDESTRUCTIBLE -> BrickSteel
        BrickKind.BOMB -> NeonAmber
        BrickKind.LASER_H, BrickKind.LASER_V -> NeonCyan
        BrickKind.RESCUE_CORE -> NeonViolet
        else -> {
          val hp = brick.hp
          when {
            hp <= 5 -> BrickCyan
            hp <= 15 -> BrickEmerald
            hp <= 30 -> BrickBlue
            hp <= 55 -> BrickViolet
            hp <= 90 -> BrickAmber
            hp <= 140 -> BrickCoral
            else -> BrickMagenta
          }
        }
      }
    }
  }
}
