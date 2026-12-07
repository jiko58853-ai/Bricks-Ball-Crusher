package com.example.game.levels

import com.example.game.model.BrickEntity
import com.example.game.model.BrickKind
import com.example.game.model.BrickShape
import com.example.game.model.GameMode
import com.example.game.model.PickupEntity
import com.example.game.model.PowerUpType
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

object BoardSpec {
  const val WORLD_WIDTH = 700f
  const val WORLD_HEIGHT = 1050f
  const val COLS = 7
  const val VISIBLE_ROWS = 9
  const val CELL_SIZE = WORLD_WIDTH / COLS // 100f
  const val TOP_MARGIN = 70f
  const val BRICK_PAD = 5f
  const val DANGER_LINE_Y = TOP_MARGIN + VISIBLE_ROWS * CELL_SIZE // 970f
  const val LAUNCHER_Y = 1018f
  const val BALL_RADIUS = 13f
  const val BALL_SPEED = 1120f
}

data class GeneratedLevel(
  val bricks: List<BrickEntity>,
  val pickups: List<PickupEntity>,
  val initialBalls: Int,
  val maxShots: Int?,
  val rescueTarget: Int,
  val starThresholds: Triple<Int, Int, Int>,
)

object LevelGenerator {
  const val TOTAL_LEVELS = 120

  fun generate(mode: GameMode, levelNumber: Int): GeneratedLevel {
    return when (mode) {
      GameMode.CLASSIC -> generateClassic(levelNumber.coerceIn(1, TOTAL_LEVELS))
      GameMode.ENDLESS -> generateEndlessInitial()
      GameMode.CHALLENGE -> generateChallenge(levelNumber.coerceIn(1, TOTAL_LEVELS))
      GameMode.RESCUE -> generateRescue(levelNumber.coerceIn(1, TOTAL_LEVELS))
    }
  }

  private fun generateClassic(level: Int): GeneratedLevel {
    val rng = Random(level * 7919L + 104729L)
    val bricks = mutableListOf<BrickEntity>()
    val pickups = mutableListOf<PickupEntity>()
    var nextId = 1

    val baseHp = 4 + (level * 2.4f).toInt() + (level / 12) * 3
    val rowCount = (4 + (level / 18)).coerceIn(4, 7)
    val pattern = level % 8
    val initialBalls = (6 + level / 5).coerceIn(6, 36)

    for (r in 0 until rowCount) {
      for (c in 0 until BoardSpec.COLS) {
        val place =
          when (pattern) {
            0 -> true // Full wall with gaps
            1 -> (r + c) % 2 == 0 // Checkerboard
            2 -> abs(c - 3) <= r || r == rowCount - 1 // Pyramid / Chevron
            3 -> c == 0 || c == 6 || r == 0 || r == rowCount - 1 || (c == 3 && r % 2 == 0) // Fortress
            4 -> abs(c - 3) + abs(r - rowCount / 2) <= rowCount / 2 + 1 // Diamond
            5 -> c % 2 == 0 || r == 1 || r == rowCount - 2 // Twin Pillars
            6 -> (c + r) % 3 != 0 // Diagonal weave
            else -> rng.nextFloat() < 0.72f
          }

        if (!place) {
          if (r in 1 until rowCount && rng.nextFloat() < 0.22f && pickups.size < 4) {
            pickups.add(createPickup(nextId++, c, r, rng, level))
          }
          continue
        }

        // Occasional pickup inside pattern
        if (r >= 1 && c == 3 && r == rowCount - 1 && pickups.none { it.row == r && it.col == c }) {
          pickups.add(createPickup(nextId++, c, r, rng, level, PowerUpType.EXTRA_BALL))
          continue
        }

        val kind =
          when {
            level >= 15 && rng.nextFloat() < 0.06f && r > 0 && r < rowCount - 1 ->
              BrickKind.INDESTRUCTIBLE
            level >= 6 && rng.nextFloat() < 0.08f -> BrickKind.BOMB
            level >= 8 && rng.nextFloat() < 0.07f ->
              if (rng.nextBoolean()) BrickKind.LASER_H else BrickKind.LASER_V
            level >= 4 && (r == 0 || rng.nextFloat() < 0.16f) -> BrickKind.ARMORED
            else -> BrickKind.NORMAL
          }

        val shape =
          when {
            kind == BrickKind.INDESTRUCTIBLE -> BrickShape.DIAMOND
            level >= 3 && r == rowCount - 1 && c == 0 -> BrickShape.TRIANGLE_TR
            level >= 3 && r == rowCount - 1 && c == BoardSpec.COLS - 1 -> BrickShape.TRIANGLE_TL
            level >= 5 && rng.nextFloat() < 0.18f ->
              listOf(
                  BrickShape.TRIANGLE_TL,
                  BrickShape.TRIANGLE_TR,
                  BrickShape.TRIANGLE_BL,
                  BrickShape.TRIANGLE_BR,
                )[rng.nextInt(4)]
            else -> BrickShape.RECTANGLE
          }

        val hpMultiplier =
          when (kind) {
            BrickKind.ARMORED -> 1.75f
            BrickKind.BOMB -> 0.75f
            BrickKind.LASER_H, BrickKind.LASER_V -> 0.85f
            BrickKind.INDESTRUCTIBLE -> 9999f
            else -> 1f
          }
        val variance = 0.75f + rng.nextFloat() * 0.55f
        val hp =
          if (kind == BrickKind.INDESTRUCTIBLE) 9999
          else max(1, (baseHp * hpMultiplier * variance).toInt())

        bricks.add(createBrick(nextId++, c, r, hp, shape, kind))
      }
    }

    // Ensure at least one extra-ball pickup exists
    if (pickups.isEmpty()) {
      pickups.add(createPickup(nextId++, 3, rowCount, rng, level, PowerUpType.EXTRA_BALL))
    }

    // Ensure not all bricks are indestructible
    if (bricks.none { it.isDestructible }) {
      bricks.add(createBrick(nextId++, 3, 2, baseHp, BrickShape.RECTANGLE, BrickKind.NORMAL))
    }

    val totalHp = bricks.filter { it.isDestructible }.sumOf { it.hp }
    val s1 = max(100, totalHp * 6)
    val s2 = max(250, totalHp * 11)
    val s3 = max(500, totalHp * 16)
    return GeneratedLevel(
      bricks = bricks,
      pickups = pickups,
      initialBalls = initialBalls,
      maxShots = null,
      rescueTarget = 0,
      starThresholds = Triple(s1, s2, s3),
    )
  }

  private fun generateChallenge(level: Int): GeneratedLevel {
    val rng = Random(level * 12347L + 551L)
    val bricks = mutableListOf<BrickEntity>()
    val pickups = mutableListOf<PickupEntity>()
    var nextId = 1

    val rows = (4 + level / 20).coerceIn(4, 6)
    val baseHp = 8 + level * 3
    val initialBalls = (10 + level / 4).coerceIn(10, 40)

    for (r in 0 until rows) {
      for (c in 0 until BoardSpec.COLS) {
        if ((r + c) % 2 == 0 || r == 1 || c == 3) {
          val kind =
            when {
              (c == 1 || c == 5) && r == rows - 1 && level >= 3 -> BrickKind.INDESTRUCTIBLE
              r == 1 && (c == 2 || c == 4) -> BrickKind.BOMB
              r % 2 == 0 -> BrickKind.ARMORED
              else -> BrickKind.NORMAL
            }
          val shape =
            if (kind == BrickKind.INDESTRUCTIBLE) BrickShape.DIAMOND
            else if (rng.nextFloat() < 0.25f) BrickShape.TRIANGLE_TR
            else BrickShape.RECTANGLE
          val hp =
            if (kind == BrickKind.INDESTRUCTIBLE) 9999
            else max(2, (baseHp * if (kind == BrickKind.ARMORED) 1.5f else 0.9f).toInt())
          bricks.add(createBrick(nextId++, c, r, hp, shape, kind))
        } else if (rng.nextFloat() < 0.28f && pickups.size < 4) {
          pickups.add(createPickup(nextId++, c, r, rng, level))
        }
      }
    }

    val maxShots = (5 + (rows - 4) + (level / 30)).coerceIn(5, 8)
    val totalHp = bricks.filter { it.isDestructible }.sumOf { it.hp }
    return GeneratedLevel(
      bricks = bricks,
      pickups = pickups,
      initialBalls = initialBalls,
      maxShots = maxShots,
      rescueTarget = 0,
      starThresholds = Triple(totalHp * 8, totalHp * 13, totalHp * 19),
    )
  }

  private fun generateRescue(level: Int): GeneratedLevel {
    val rng = Random(level * 9973L + 313L)
    val bricks = mutableListOf<BrickEntity>()
    val pickups = mutableListOf<PickupEntity>()
    var nextId = 1

    val coreCount = (2 + level / 20).coerceIn(2, 4)
    val corePositions =
      when (coreCount) {
        2 -> listOf(1 to 1, 5 to 1)
        3 -> listOf(1 to 1, 3 to 2, 5 to 1)
        else -> listOf(1 to 1, 5 to 1, 2 to 3, 4 to 3)
      }

    val baseHp = 6 + level * 2
    for (r in 0..5) {
      for (c in 0 until BoardSpec.COLS) {
        val isCore = corePositions.any { it.first == c && it.second == r }
        if (isCore) {
          bricks.add(
            createBrick(
              id = nextId++,
              col = c,
              row = r,
              hp = max(3, baseHp / 2),
              shape = BrickShape.DIAMOND,
              kind = BrickKind.RESCUE_CORE,
            )
          )
        } else if (r <= 4 && (c in 1..5 || r >= 2)) {
          val nearCore = corePositions.any { abs(it.first - c) <= 1 && abs(it.second - r) <= 1 }
          val kind =
            when {
              nearCore -> BrickKind.ARMORED
              rng.nextFloat() < 0.1f -> BrickKind.BOMB
              else -> BrickKind.NORMAL
            }
          val hp = max(2, (baseHp * if (nearCore) 1.35f else 0.85f).toInt())
          val shape =
            if (r == 4 && (c == 0 || c == 6)) BrickShape.TRIANGLE_TL else BrickShape.RECTANGLE
          bricks.add(createBrick(nextId++, c, r, hp, shape, kind))
        }
      }
    }

    pickups.add(createPickup(nextId++, 3, 5, rng, level, PowerUpType.MULTI_SPLIT))
    pickups.add(createPickup(nextId++, 0, 5, rng, level, PowerUpType.EXTRA_BALL))

    val totalHp = bricks.sumOf { it.hp }
    return GeneratedLevel(
      bricks = bricks,
      pickups = pickups,
      initialBalls = (8 + level / 6).coerceIn(8, 28),
      maxShots = null,
      rescueTarget = coreCount,
      starThresholds = Triple(totalHp * 7, totalHp * 12, totalHp * 18),
    )
  }

  private fun generateEndlessInitial(): GeneratedLevel {
    val (bricks, pickups) = generateEndlessWave(wave = 1, startId = 1)
    return GeneratedLevel(
      bricks = bricks,
      pickups = pickups,
      initialBalls = 5,
      maxShots = null,
      rescueTarget = 0,
      starThresholds = Triple(1000, 3000, 7500),
    )
  }

  fun generateEndlessWave(wave: Int, startId: Int): Pair<List<BrickEntity>, List<PickupEntity>> {
    val rng = Random(System.nanoTime() + wave * 31L)
    val bricks = mutableListOf<BrickEntity>()
    val pickups = mutableListOf<PickupEntity>()
    var nextId = startId

    val pickupCol = rng.nextInt(BoardSpec.COLS)
    pickups.add(createPickup(nextId++, pickupCol, 0, rng, wave))

    val brickCount = rng.nextInt(3, 7)
    val cols = (0 until BoardSpec.COLS).filter { it != pickupCol }.shuffled(rng).take(brickCount)
    for (c in cols) {
      val roll = rng.nextFloat()
      val kind =
        when {
          wave >= 5 && roll < 0.08f -> BrickKind.BOMB
          wave >= 7 && roll < 0.14f ->
            if (rng.nextBoolean()) BrickKind.LASER_H else BrickKind.LASER_V
          wave >= 4 && roll < 0.25f -> BrickKind.ARMORED
          else -> BrickKind.NORMAL
        }
      val shape =
        if (wave >= 3 && rng.nextFloat() < 0.2f) {
          listOf(
              BrickShape.TRIANGLE_TL,
              BrickShape.TRIANGLE_TR,
              BrickShape.TRIANGLE_BL,
              BrickShape.TRIANGLE_BR,
            )[rng.nextInt(4)]
        } else {
          BrickShape.RECTANGLE
        }
      val hp =
        max(1, (wave * (if (kind == BrickKind.ARMORED) 1.6f else 1f) * (0.8f + rng.nextFloat() * 0.5f)).toInt())
      bricks.add(createBrick(nextId++, c, 0, hp, shape, kind))
    }

    return bricks to pickups
  }

  fun createBrick(
    id: Int,
    col: Int,
    row: Int,
    hp: Int,
    shape: BrickShape,
    kind: BrickKind,
  ): BrickEntity {
    val x = col * BoardSpec.CELL_SIZE + BoardSpec.BRICK_PAD
    val y = BoardSpec.TOP_MARGIN + row * BoardSpec.CELL_SIZE + BoardSpec.BRICK_PAD
    val size = BoardSpec.CELL_SIZE - BoardSpec.BRICK_PAD * 2f
    return BrickEntity(
      id = id,
      col = col,
      row = row,
      x = x,
      y = y,
      width = size,
      height = size,
      hp = hp,
      maxHp = hp,
      shape = shape,
      kind = kind,
    )
  }

  private fun createPickup(
    id: Int,
    col: Int,
    row: Int,
    rng: Random,
    level: Int,
    forcedType: PowerUpType? = null,
  ): PickupEntity {
    val type =
      forcedType
        ?: run {
          val roll = rng.nextFloat()
          when {
            roll < 0.45f -> PowerUpType.EXTRA_BALL
            roll < 0.60f -> PowerUpType.MULTI_SPLIT
            roll < 0.74f -> PowerUpType.LASER_BEAM
            roll < 0.86f -> PowerUpType.FIRE_CHARGE
            roll < 0.95f && level >= 2 -> PowerUpType.EXPLOSIVE_PULSE
            else -> PowerUpType.RAINBOW_SURGE
          }
        }
    val x = col * BoardSpec.CELL_SIZE + BoardSpec.CELL_SIZE * 0.5f
    val y = BoardSpec.TOP_MARGIN + row * BoardSpec.CELL_SIZE + BoardSpec.CELL_SIZE * 0.5f
    return PickupEntity(id = id, col = col, row = row, x = x, y = y, type = type)
  }
}
