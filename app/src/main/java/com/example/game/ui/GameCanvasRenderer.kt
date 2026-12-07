package com.example.game.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.game.engine.PhysicsEngine
import com.example.game.levels.BoardSpec
import com.example.game.model.BallEntity
import com.example.game.model.BallType
import com.example.game.model.BrickEntity
import com.example.game.model.BrickKind
import com.example.game.model.BrickShape
import com.example.game.model.PickupEntity
import com.example.game.model.PowerUpType
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.SpaceBorder
import com.example.ui.theme.SpaceNavy
import com.example.ui.theme.SpaceVoid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val brickHpPaint =
  Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.White.toArgb()
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
  }

private val floatingPaint =
  Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
  }

fun DrawScope.renderGameWorld(
  engine: PhysicsEngine,
  extendedAimGuide: Boolean,
) {
  val scaleX = size.width / BoardSpec.WORLD_WIDTH
  val scaleY = size.height / BoardSpec.WORLD_HEIGHT
  val scale = minOf(scaleX, scaleY)
  val offsetX = (size.width - BoardSpec.WORLD_WIDTH * scale) * 0.5f
  val offsetY = (size.height - BoardSpec.WORLD_HEIGHT * scale) * 0.5f

  val shakeX =
    if (engine.shakeIntensity > 0.2f) (Random.nextFloat() - 0.5f) * engine.shakeIntensity * 2f else 0f
  val shakeY =
    if (engine.shakeIntensity > 0.2f) (Random.nextFloat() - 0.5f) * engine.shakeIntensity * 2f else 0f

  withTransform({
    translate(offsetX + shakeX * scale, offsetY + shakeY * scale)
    scale(scale, scale, pivot = Offset.Zero)
  }) {
    // 1. Arena backdrop & subtle geometric grid
    drawRect(
      brush =
        Brush.verticalGradient(
          colors = listOf(SpaceNavy, SpaceVoid),
          startY = 0f,
          endY = BoardSpec.WORLD_HEIGHT,
        ),
      topLeft = Offset.Zero,
      size = Size(BoardSpec.WORLD_WIDTH, BoardSpec.WORLD_HEIGHT),
    )

    for (c in 1 until BoardSpec.COLS) {
      val gx = c * BoardSpec.CELL_SIZE
      drawLine(
        color = SpaceBorder.copy(alpha = 0.22f),
        start = Offset(gx, BoardSpec.TOP_MARGIN),
        end = Offset(gx, BoardSpec.DANGER_LINE_Y),
        strokeWidth = 1.5f,
      )
    }
    for (r in 0..BoardSpec.VISIBLE_ROWS) {
      val gy = BoardSpec.TOP_MARGIN + r * BoardSpec.CELL_SIZE
      drawLine(
        color = SpaceBorder.copy(alpha = 0.18f),
        start = Offset(0f, gy),
        end = Offset(BoardSpec.WORLD_WIDTH, gy),
        strokeWidth = 1.5f,
      )
    }

    // Arena boundary frame
    drawLine(
      color = NeonCyan.copy(alpha = 0.35f),
      start = Offset(0f, BoardSpec.TOP_MARGIN),
      end = Offset(BoardSpec.WORLD_WIDTH, BoardSpec.TOP_MARGIN),
      strokeWidth = 3f,
    )

    // Danger line
    drawLine(
      color = NeonCoral.copy(alpha = 0.65f),
      start = Offset(10f, BoardSpec.DANGER_LINE_Y),
      end = Offset(BoardSpec.WORLD_WIDTH - 10f, BoardSpec.DANGER_LINE_Y),
      strokeWidth = 3f,
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f),
    )

    // 2. Shockwaves
    engine.shockwaves.forEach { sw ->
      val alpha = (sw.life / sw.maxLife).coerceIn(0f, 1f)
      drawCircle(
        color = sw.color.copy(alpha = alpha * 0.65f),
        radius = sw.radius,
        center = Offset(sw.x, sw.y),
        style = Stroke(width = 7f * alpha + 2f),
      )
    }

    // 3. Bricks
    engine.bricks.forEach { brick -> drawBrick(brick) }

    // 4. Power-up Pickups
    engine.pickups.forEach { pickup -> drawPickup(pickup) }

    // 5. Laser Effects
    engine.lasers.forEach { laser ->
      val alpha = (laser.life / laser.maxLife).coerceIn(0f, 1f)
      drawLine(
        color = laser.color.copy(alpha = alpha * 0.35f),
        start = Offset(laser.x1, laser.y1),
        end = Offset(laser.x2, laser.y2),
        strokeWidth = 24f * alpha,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = Color.White.copy(alpha = alpha),
        start = Offset(laser.x1, laser.y1),
        end = Offset(laser.x2, laser.y2),
        strokeWidth = 7f * alpha,
        cap = StrokeCap.Round,
      )
    }

    // 6. Aiming dotted trajectory
    if (engine.isAiming) {
      val pathPoints = engine.computeAimTrajectory(extendedAimGuide)
      val guideColor = ballTypeColor(engine.hudState.selectedBallType, 0f)
      for (i in 0 until pathPoints.size - 1) {
        val a = pathPoints[i]
        val b = pathPoints[i + 1]
        drawLine(
          color = guideColor.copy(alpha = 0.78f),
          start = Offset(a.x, a.y),
          end = Offset(b.x, b.y),
          strokeWidth = 5f,
          cap = StrokeCap.Round,
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 14f), 0f),
        )
      }
      pathPoints.lastOrNull()?.let { endPt ->
        drawCircle(
          color = guideColor.copy(alpha = 0.45f),
          radius = 16f,
          center = Offset(endPt.x, endPt.y),
          style = Stroke(width = 3f),
        )
      }
    }

    // 7. Launcher Turret
    drawLauncher(engine)

    // 8. Balls & Trails
    engine.balls.forEach { ball -> drawBall(ball) }

    // 9. Shatter Particles
    engine.particles.forEach { p ->
      val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
      rotate(p.rotation, pivot = Offset(p.x, p.y)) {
        drawRoundRect(
          color = p.color.copy(alpha = alpha),
          topLeft = Offset(p.x - p.size * 0.5f, p.y - p.size * 0.5f),
          size = Size(p.size, p.size),
          cornerRadius = CornerRadius(2f, 2f),
        )
      }
    }

    // 10. Floating Texts
    engine.floatingTexts.forEach { ft ->
      val alpha = (ft.life / ft.maxLife).coerceIn(0f, 1f)
      floatingPaint.color = ft.color.copy(alpha = alpha).toArgb()
      floatingPaint.textSize = 26f
      drawContext.canvas.nativeCanvas.drawText(ft.text, ft.x, ft.y, floatingPaint)
    }
  }
}

private fun DrawScope.drawBrick(brick: BrickEntity) {
  val baseColor = PhysicsEngine.brickColor(brick)
  val fillColor =
    if (brick.hitFlash > 0f) {
      Color.White.copy(alpha = 0.92f)
    } else {
      baseColor
    }

  val left = brick.x
  val top = brick.y
  val w = brick.width
  val h = brick.height
  val right = left + w
  val bottom = top + h

  when (brick.shape) {
    BrickShape.RECTANGLE -> {
      // Soft outer glow
      drawRoundRect(
        color = baseColor.copy(alpha = 0.22f),
        topLeft = Offset(left - 3f, top - 3f),
        size = Size(w + 6f, h + 6f),
        cornerRadius = CornerRadius(14f, 14f),
      )
      drawRoundRect(
        brush =
          Brush.linearGradient(
            colors = listOf(fillColor, fillColor.copy(alpha = 0.72f)),
            start = Offset(left, top),
            end = Offset(right, bottom),
          ),
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(12f, 12f),
      )
      drawRoundRect(
        color = Color.White.copy(alpha = if (brick.kind == BrickKind.ARMORED) 0.55f else 0.25f),
        topLeft = Offset(left + 1.5f, top + 1.5f),
        size = Size(w - 3f, h - 3f),
        cornerRadius = CornerRadius(11f, 11f),
        style = Stroke(width = if (brick.kind == BrickKind.ARMORED) 4.5f else 2f),
      )
    }
    else -> {
      val path =
        Path().apply {
          when (brick.shape) {
            BrickShape.TRIANGLE_TL -> {
              moveTo(left, top)
              lineTo(right, top)
              lineTo(left, bottom)
              close()
            }
            BrickShape.TRIANGLE_TR -> {
              moveTo(left, top)
              lineTo(right, top)
              lineTo(right, bottom)
              close()
            }
            BrickShape.TRIANGLE_BL -> {
              moveTo(left, top)
              lineTo(right, bottom)
              lineTo(left, bottom)
              close()
            }
            BrickShape.TRIANGLE_BR -> {
              moveTo(right, top)
              lineTo(right, bottom)
              lineTo(left, bottom)
              close()
            }
            BrickShape.DIAMOND -> {
              val mx = (left + right) * 0.5f
              val my = (top + bottom) * 0.5f
              moveTo(mx, top)
              lineTo(right, my)
              lineTo(mx, bottom)
              lineTo(left, my)
              close()
            }
            BrickShape.RECTANGLE -> Unit
          }
        }
      drawPath(path, color = fillColor)
      drawPath(
        path,
        color = Color.White.copy(alpha = 0.45f),
        style = Stroke(width = 2.5f),
      )
    }
  }

  // Special Kind Badge or HP Text
  val label =
    when (brick.kind) {
      BrickKind.INDESTRUCTIBLE -> "◆"
      BrickKind.RESCUE_CORE -> "★ ${brick.hp}"
      BrickKind.BOMB -> "✹ ${brick.hp}"
      BrickKind.LASER_H -> "↔ ${brick.hp}"
      BrickKind.LASER_V -> "↕ ${brick.hp}"
      else -> brick.hp.toString()
    }

  val textX =
    when (brick.shape) {
      BrickShape.TRIANGLE_TL, BrickShape.TRIANGLE_BL -> left + w * 0.34f
      BrickShape.TRIANGLE_TR, BrickShape.TRIANGLE_BR -> left + w * 0.66f
      else -> brick.centerX
    }
  val textY =
    when (brick.shape) {
      BrickShape.TRIANGLE_TL, BrickShape.TRIANGLE_TR -> top + h * 0.42f
      BrickShape.TRIANGLE_BL, BrickShape.TRIANGLE_BR -> top + h * 0.74f
      else -> brick.centerY + 9f
    }

  brickHpPaint.textSize = if (label.length >= 4) 22f else 26f
  brickHpPaint.color =
    if (brick.hitFlash > 0f) SpaceVoid.toArgb() else Color.White.toArgb()
  drawContext.canvas.nativeCanvas.drawText(label, textX, textY, brickHpPaint)
}

private fun DrawScope.drawPickup(pickup: PickupEntity) {
  val color =
    when (pickup.type) {
      PowerUpType.EXTRA_BALL -> NeonEmerald
      PowerUpType.MULTI_SPLIT -> NeonEmerald
      PowerUpType.LASER_BEAM -> NeonCyan
      PowerUpType.FIRE_CHARGE -> NeonCoral
      PowerUpType.EXPLOSIVE_PULSE -> NeonAmber
      PowerUpType.RAINBOW_SURGE -> NeonMagenta
    }
  val pulseScale = 1f + 0.14f * sin(pickup.pulse)
  drawCircle(
    color = color.copy(alpha = 0.28f),
    radius = pickup.radius * 1.38f * pulseScale,
    center = Offset(pickup.x, pickup.y),
  )
  drawCircle(
    color = SpaceNavy,
    radius = pickup.radius,
    center = Offset(pickup.x, pickup.y),
  )
  drawCircle(
    color = color,
    radius = pickup.radius,
    center = Offset(pickup.x, pickup.y),
    style = Stroke(width = 3.5f),
  )
  val symbol =
    when (pickup.type) {
      PowerUpType.EXTRA_BALL -> "+1"
      PowerUpType.MULTI_SPLIT -> "x3"
      PowerUpType.LASER_BEAM -> "⚡"
      PowerUpType.FIRE_CHARGE -> "🔥"
      PowerUpType.EXPLOSIVE_PULSE -> "💥"
      PowerUpType.RAINBOW_SURGE -> "✦"
    }
  floatingPaint.color = color.toArgb()
  floatingPaint.textSize = 19f
  drawContext.canvas.nativeCanvas.drawText(symbol, pickup.x, pickup.y + 7f, floatingPaint)
}

private fun DrawScope.drawLauncher(engine: PhysicsEngine) {
  val lx = engine.launcherX
  val ly = engine.launcherY
  val activeColor = ballTypeColor(engine.hudState.selectedBallType, 0f)

  // Turret ring
  drawCircle(
    color = activeColor.copy(alpha = 0.25f),
    radius = 28f,
    center = Offset(lx, ly),
  )
  drawCircle(
    color = SpaceNavy,
    radius = 18f,
    center = Offset(lx, ly),
  )
  drawCircle(
    color = activeColor,
    radius = 18f,
    center = Offset(lx, ly),
    style = Stroke(width = 3.5f),
  )

  // Barrel direction indicator
  val barrelLen = 30f
  val bx = lx + cos(engine.aimAngleRad) * barrelLen
  val by = ly + sin(engine.aimAngleRad) * barrelLen
  drawLine(
    color = activeColor,
    start = Offset(lx, ly),
    end = Offset(bx, by),
    strokeWidth = 6f,
    cap = StrokeCap.Round,
  )

  // Ball count label next to launcher
  floatingPaint.color = Color.White.toArgb()
  floatingPaint.textSize = 21f
  drawContext.canvas.nativeCanvas.drawText(
    "x${engine.hudState.ballCount}",
    lx + 40f,
    ly + 7f,
    floatingPaint,
  )
}

private fun DrawScope.drawBall(ball: BallEntity) {
  val color = ballTypeColor(ball.type, ball.rainbowPhase)
  val trailList = ball.trail.toList()
  trailList.forEachIndexed { idx, pt ->
    val frac = (idx + 1).toFloat() / (trailList.size + 1)
    drawCircle(
      color = color.copy(alpha = frac * 0.35f),
      radius = ball.radius * (0.4f + frac * 0.45f),
      center = Offset(pt.x, pt.y),
    )
  }

  drawCircle(
    color = color.copy(alpha = 0.38f),
    radius = ball.radius * 1.45f,
    center = Offset(ball.x, ball.y),
  )
  drawCircle(
    color = color,
    radius = ball.radius,
    center = Offset(ball.x, ball.y),
  )
  drawCircle(
    color = Color.White.copy(alpha = 0.85f),
    radius = ball.radius * 0.42f,
    center = Offset(ball.x - ball.radius * 0.22f, ball.y - ball.radius * 0.22f),
  )
}

fun ballTypeColor(type: BallType, rainbowPhase: Float): Color {
  return when (type) {
    BallType.STANDARD -> NeonCyan
    BallType.MULTI -> NeonEmerald
    BallType.LASER -> NeonBlue
    BallType.FIRE -> NeonCoral
    BallType.EXPLOSIVE -> NeonAmber
    BallType.RAINBOW -> {
      val palette = listOf(NeonCyan, NeonEmerald, NeonAmber, NeonCoral, NeonMagenta, NeonViolet)
      palette[rainbowPhase.toInt().coerceIn(0, palette.lastIndex)]
    }
  }
}
