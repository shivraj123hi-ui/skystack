package com.example

import com.example.game.GameEngine
import com.example.game.GameEvent
import com.example.game.GamePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

  @Test
  fun startGameInitializesBaseAndActiveBlock() {
    val engine = GameEngine()
    engine.startGame()
    val state = engine.currentState()

    assertEquals(GamePhase.PLAYING, state.phase)
    assertEquals(0, state.score)
    assertEquals(1, state.blocks.size)
    assertEquals(GameEngine.BASE_WIDTH, state.blocks.first().width, 0.001f)
    assertTrue(state.activeBlock != null)
  }

  @Test
  fun perfectDropPreservesWidthAndIncrementsCombo() {
    val engine = GameEngine()
    engine.startGame()

    // Step until active block slides straight over center
    var aligned = false
    for (i in 0 until 200) {
      engine.step(0.016f)
      val active = engine.currentState().activeBlock ?: break
      val base = engine.currentState().blocks.last()
      if (kotlin.math.abs(active.centerX - base.centerX) <= GameEngine.PERFECT_TOLERANCE * 0.5f) {
        aligned = true
        break
      }
    }
    assertTrue("Expected active block to cross center", aligned)
    assertTrue(engine.requestDrop())

    val events = mutableListOf<GameEvent>()
    repeat(10) { events += engine.step(0.02f) }

    val state = engine.currentState()
    assertEquals(1, state.score)
    assertEquals(1, state.comboStreak)
    assertEquals(GameEngine.BASE_WIDTH, state.blocks.last().width, 0.001f)
    assertTrue(events.any { it is GameEvent.PerfectDrop })
  }

  @Test
  fun speedIncreasesEverySixLayersAndCaps() {
    val s1 = GameEngine.blockSpeedForLayer(1)
    val s7 = GameEngine.blockSpeedForLayer(7)
    val s13 = GameEngine.blockSpeedForLayer(13)
    val s200 = GameEngine.blockSpeedForLayer(200)

    assertEquals(GameEngine.BASE_SPEED, s1, 0.001f)
    assertTrue(s7 > s1)
    assertTrue(s13 > s7)
    assertEquals(GameEngine.MAX_SPEED, s200, 0.001f)
  }

  @Test
  fun completeMissTriggersGameOver() {
    val engine = GameEngine()
    engine.startGame()

    // Drop immediately from the far left spawn edge (complete miss)
    assertTrue(engine.requestDrop())
    val events = mutableListOf<GameEvent>()
    repeat(10) { events += engine.step(0.02f) }

    val state = engine.currentState()
    assertEquals(GamePhase.GAME_OVER, state.phase)
    assertTrue(events.any { it is GameEvent.GameOver })
    assertEquals(null, state.activeBlock)
    assertTrue(state.fallingSlices.isNotEmpty())
  }

  @Test
  fun partialOverlapSlicesOverhangAndResetsCombo() {
    val engine = GameEngine()
    engine.startGame()

    // Step until active block partially overlaps left edge of base block
    var partial = false
    for (i in 0 until 200) {
      engine.step(0.016f)
      val active = engine.currentState().activeBlock ?: break
      val base = engine.currentState().blocks.last()
      val overlap = minOf(active.rightX, base.rightX) - maxOf(active.leftX, base.leftX)
      val delta = kotlin.math.abs(active.centerX - base.centerX)
      if (overlap > 8f && overlap < base.width - 8f && delta > GameEngine.PERFECT_TOLERANCE) {
        partial = true
        break
      }
    }
    assertTrue("Expected partial overlap state", partial)
    assertTrue(engine.requestDrop())

    val events = mutableListOf<GameEvent>()
    repeat(10) { events += engine.step(0.02f) }

    val state = engine.currentState()
    assertEquals(GamePhase.PLAYING, state.phase)
    assertEquals(1, state.score)
    assertEquals(0, state.comboStreak)
    assertTrue(state.blocks.last().width < GameEngine.BASE_WIDTH)
    assertTrue(state.fallingSlices.isNotEmpty())
    assertTrue(events.any { it is GameEvent.BlockSliced })
  }
}
