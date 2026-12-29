package com.example.game

import androidx.compose.runtime.Immutable

enum class GamePhase {
  MENU,
  PLAYING,
  DROPPING,
  GAME_OVER,
}

@Immutable
data class TowerBlock(
  val index: Int,
  val leftX: Float, // World X coordinate in [-50, 50] range
  val width: Float, // World width
  val colorHue: Float, // Base hue [0, 360)
  val flashAlpha: Float = 0f, // White-gold highlight pulse on perfect drop
) {
  val rightX: Float
    get() = leftX + width

  val centerX: Float
    get() = leftX + width * 0.5f
}

@Immutable
data class ActiveBlock(
  val index: Int,
  val leftX: Float,
  val width: Float,
  val direction: Float, // +1 moving right, -1 moving left
  val colorHue: Float,
  val dropProgress: Float = 0f, // 0 = hovering above tower, 1 = landed
) {
  val rightX: Float
    get() = leftX + width

  val centerX: Float
    get() = leftX + width * 0.5f
}

@Immutable
data class FallingSlice(
  val id: Long,
  val leftX: Float,
  val y: Float, // World Y (in layer units from base 0)
  val width: Float,
  val colorHue: Float,
  val vx: Float,
  val vy: Float,
  val angleDeg: Float,
  val angularVelocity: Float,
  val alpha: Float = 1f,
)

@Immutable
data class RippleEffect(
  val id: Long,
  val centerX: Float,
  val y: Float, // World Y (in layer units)
  val baseWidth: Float,
  val progress: Float = 0f, // 0..1
  val colorHue: Float,
)

@Immutable
data class SparkParticle(
  val id: Long,
  val x: Float,
  val y: Float, // World Y (in layer units)
  val vx: Float,
  val vy: Float,
  val radius: Float,
  val alpha: Float,
  val colorHue: Float,
  val age: Float = 0f,
  val maxAge: Float = 0.65f,
)

@Immutable
data class FloatingCallout(
  val id: Long,
  val centerX: Float,
  val y: Float, // World Y (in layer units)
  val text: String,
  val progress: Float = 0f, // 0..1
)

@Immutable
data class AmbientStar(
  val xFraction: Float, // 0..1 across viewport width
  val yFraction: Float, // 0..1 across viewport height
  val radiusDp: Float,
  val twinklePhase: Float,
  val twinkleSpeed: Float,
  val baseAlpha: Float,
)

sealed interface GameEvent {
  data object BlockDropped : GameEvent

  data object BlockSliced : GameEvent

  data class PerfectDrop(val comboStreak: Int) : GameEvent

  data class GameOver(val finalScore: Int) : GameEvent
}

@Immutable
data class GameState(
  val phase: GamePhase = GamePhase.MENU,
  val blocks: List<TowerBlock> = emptyList(),
  val activeBlock: ActiveBlock? = null,
  val fallingSlices: List<FallingSlice> = emptyList(),
  val ripples: List<RippleEffect> = emptyList(),
  val sparks: List<SparkParticle> = emptyList(),
  val callouts: List<FloatingCallout> = emptyList(),
  val score: Int = 0,
  val comboStreak: Int = 0,
  val maxCombo: Int = 0,
  val cameraY: Float = 0f, // World Y offset in layer units
  val shakeAmplitude: Float = 0f,
  val colorShiftProgress: Float = 0f, // Smoothly follows score for sky gradient
  val elapsedSec: Float = 0f,
  val showGameOverOverlay: Boolean = false,
  val isNewBest: Boolean = false,
  val highScore: Int = 0,
  val isMuted: Boolean = false,
)
