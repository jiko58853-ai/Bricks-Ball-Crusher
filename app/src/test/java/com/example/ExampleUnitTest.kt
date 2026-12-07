package com.example

import com.example.game.engine.PhysicsEngine
import com.example.game.levels.BoardSpec
import com.example.game.levels.LevelGenerator
import com.example.game.model.BallType
import com.example.game.model.GameMode
import com.example.game.model.GamePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun all120LevelsGenerateValidDestructibleBricks() {
    for (lvl in 1..LevelGenerator.TOTAL_LEVELS) {
      val classic = LevelGenerator.generate(GameMode.CLASSIC, lvl)
      assertTrue("Level $lvl should have destructible bricks", classic.bricks.any { it.isDestructible })
      assertTrue("Level $lvl should start with >= 6 balls", classic.initialBalls >= 6)

      val rescue = LevelGenerator.generate(GameMode.RESCUE, lvl)
      assertTrue("Rescue level $lvl should have rescue target >= 2", rescue.rescueTarget >= 2)

      val challenge = LevelGenerator.generate(GameMode.CHALLENGE, lvl)
      assertTrue("Challenge level $lvl should have shot limit", (challenge.maxShots ?: 0) >= 5)
    }
  }

  @Test
  fun physicsEngineAimShootCollisionAndTurnProgression() {
    val engine = PhysicsEngine()
    engine.startLevel(GameMode.CLASSIC, 1, 0)
    assertEquals(GamePhase.AIMING, engine.hudState.phase)

    // Aim straight toward center bricks and launch
    engine.updateAimFromWorld(BoardSpec.WORLD_WIDTH * 0.5f, 300f)
    assertTrue(engine.isAiming)
    val trajectory = engine.computeAimTrajectory(extended = true)
    assertTrue(trajectory.size >= 2)

    engine.selectBallType(BallType.MULTI)
    engine.launchShot()
    assertEquals(GamePhase.SHOOTING, engine.hudState.phase)

    // Simulate up to 20 seconds of 60fps steps until turn finishes or victory
    var steps = 0
    while (engine.hudState.phase == GamePhase.SHOOTING && steps < 1200) {
      engine.step(1f / 60f)
      steps++
    }

    assertTrue("Turn should complete cleanly without hanging", engine.hudState.phase != GamePhase.SHOOTING)
    assertTrue("Score should increase from hitting bricks", engine.hudState.score > 0)
  }

  @Test
  fun endlessModeAdvancesWavesAndSpawnsNewRows() {
    val engine = PhysicsEngine()
    engine.startLevel(GameMode.ENDLESS, 1, 0)
    assertEquals(1, engine.hudState.wave)

    engine.updateAimFromWorld(BoardSpec.WORLD_WIDTH * 0.5f, 250f)
    engine.launchShot()
    engine.recallBalls()

    assertEquals(2, engine.hudState.wave)
    assertEquals(GamePhase.AIMING, engine.hudState.phase)
  }
}
