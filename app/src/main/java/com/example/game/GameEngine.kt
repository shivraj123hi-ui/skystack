package com.example.game

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin deterministic simulation engine for SkyStack.
 * Uses normalized horizontal world coordinates [-50, 50] and vertical layer units (0 = base).
 */
class GameEngine(private val random: Random = Random.Default) {
  private var state: GameState = createMenuPreviewState()
  private var nextEntityId: Long = 1L
  private var baseHueOffset: Float = INITIAL_HUE_OFFSET
  private var gameOverDelaySec: Float = 0f
  private var menuDropTimer: Float = 0f

  fun currentState(): GameState = state

  fun syncExternalPrefs(highScore: Int, isMuted: Boolean) {
    state = state.copy(highScore = highScore, isMuted = isMuted)
  }

  fun startGame() {
    baseHueOffset = INITIAL_HUE_OFFSET
    gameOverDelaySec = 0f
    val baseBlock =
      TowerBlock(
        index = 0,
        leftX = -BASE_WIDTH * 0.5f,
        width = BASE_WIDTH,
        colorHue = ColorPalette.hueForLayer(0, baseHueOffset),
      )
    val firstActive = spawnNextActiveBlock(baseBlock, nextIndex = 1)
    state =
      state.copy(
        phase = GamePhase.PLAYING,
        blocks = listOf(baseBlock),
        activeBlock = firstActive,
        fallingSlices = emptyList(),
        ripples = emptyList(),
        sparks = emptyList(),
        callouts = emptyList(),
        score = 0,
        comboStreak = 0,
        maxCombo = 0,
        cameraY = 0f,
        shakeAmplitude = 0f,
        colorShiftProgress = 0f,
        showGameOverOverlay = false,
        isNewBest = false,
      )
  }

  fun returnToMenu() {
    val highScore = state.highScore
    val isMuted = state.isMuted
    state = createMenuPreviewState().copy(highScore = highScore, isMuted = isMuted)
  }

  /**
   * Initiates a straight-down block drop if currently playing.
   * Returns true if the drop started.
   */
  fun requestDrop(): Boolean {
    if (state.phase != GamePhase.PLAYING || state.activeBlock == null) return false
    state = state.copy(phase = GamePhase.DROPPING)
    return true
  }

  /**
   * Advances simulation by [rawDtSec] seconds and returns discrete events for audio/haptics.
   */
  fun step(rawDtSec: Float): List<GameEvent> {
    val dt = rawDtSec.coerceIn(0f, MAX_DT_SEC)
    if (dt <= 0f) return emptyList()

    val events = mutableListOf<GameEvent>()
    val elapsed = state.elapsedSec + dt

    when (state.phase) {
      GamePhase.MENU -> {
        stepMenuPreview(dt, elapsed)
      }
      GamePhase.PLAYING -> {
        val active = state.activeBlock
        if (active != null) {
          val speed = blockSpeedForLayer(active.index)
          var nextX = active.leftX + active.direction * speed * dt
          var nextDir = active.direction
          val minX = -SLIDE_BOUND
          val maxX = SLIDE_BOUND - active.width
          if (nextX <= minX) {
            nextX = minX
            nextDir = 1f
          } else if (nextX >= maxX) {
            nextX = maxX
            nextDir = -1f
          }
          state = state.copy(activeBlock = active.copy(leftX = nextX, direction = nextDir))
        }
        stepCommonEffects(dt, elapsed)
      }
      GamePhase.DROPPING -> {
        val active = state.activeBlock
        if (active != null) {
          val nextProgress = (active.dropProgress + dt / DROP_DURATION_SEC).coerceAtMost(1f)
          if (nextProgress >= 1f) {
            resolveDrop(active, events)
          } else {
            state = state.copy(activeBlock = active.copy(dropProgress = nextProgress))
          }
        }
        stepCommonEffects(dt, elapsed)
      }
      GamePhase.GAME_OVER -> {
        if (!state.showGameOverOverlay) {
          gameOverDelaySec += dt
          if (gameOverDelaySec >= GAME_OVER_OVERLAY_DELAY_SEC) {
            state = state.copy(showGameOverOverlay = true)
          }
        }
        stepCommonEffects(dt, elapsed)
      }
    }

    return events
  }

  private fun resolveDrop(active: ActiveBlock, events: MutableList<GameEvent>) {
    val base = state.blocks.lastOrNull() ?: return
    val deltaX = active.centerX - base.centerX
    val absDelta = abs(deltaX)

    // Case 1: Perfect alignment within tolerance -> keep full width, bonus ripple + combo streak!
    if (absDelta <= PERFECT_TOLERANCE) {
      val nextCombo = state.comboStreak + 1
      val nextScore = state.score + 1
      val landed =
        TowerBlock(
          index = active.index,
          leftX = base.leftX,
          width = base.width,
          colorHue = active.colorHue,
          flashAlpha = 1f,
        )
      val nextBlocks = trimVisibleTower(state.blocks + landed)
      val ripple =
        RippleEffect(
          id = nextEntityId++,
          centerX = landed.centerX,
          y = landed.index.toFloat(),
          baseWidth = landed.width,
          progress = 0f,
          colorHue = landed.colorHue,
        )
      val calloutText = if (nextCombo >= 2) "PERFECT x$nextCombo" else "PERFECT"
      val callout =
        FloatingCallout(
          id = nextEntityId++,
          centerX = landed.centerX,
          y = landed.index.toFloat() + 1.1f,
          text = calloutText,
          progress = 0f,
        )
      val burstSparks = spawnPerfectSparks(landed.centerX, landed.index.toFloat(), landed.width, landed.colorHue, nextCombo)
      val nextActive = spawnNextActiveBlock(landed, active.index + 1)

      state =
        state.copy(
          phase = GamePhase.PLAYING,
          blocks = nextBlocks,
          activeBlock = nextActive,
          ripples = state.ripples + ripple,
          sparks = state.sparks + burstSparks,
          callouts = state.callouts + callout,
          score = nextScore,
          comboStreak = nextCombo,
          maxCombo = maxOf(state.maxCombo, nextCombo),
          shakeAmplitude = (0.35f + nextCombo * 0.08f).coerceAtMost(0.9f),
        )
      events += GameEvent.PerfectDrop(nextCombo)
      return
    }

    // Compute horizontal overlap interval
    val overlapLeft = maxOf(active.leftX, base.leftX)
    val overlapRight = minOf(active.rightX, base.rightX)
    val overlapWidth = overlapRight - overlapLeft

    // Case 2: Complete miss -> entire active block falls away, Game Over!
    if (overlapWidth <= MIN_PLAYABLE_WIDTH) {
      val missDir = if (active.centerX >= base.centerX) 1f else -1f
      val missedSlice =
        FallingSlice(
          id = nextEntityId++,
          leftX = active.leftX,
          y = active.index.toFloat(),
          width = active.width,
          colorHue = active.colorHue,
          vx = missDir * 14f,
          vy = -2f,
          angleDeg = 0f,
          angularVelocity = missDir * 95f,
        )
      val finalScore = state.score
      val newBest = finalScore > state.highScore && finalScore > 0
      gameOverDelaySec = 0f
      state =
        state.copy(
          phase = GamePhase.GAME_OVER,
          activeBlock = null,
          fallingSlices = state.fallingSlices + missedSlice,
          comboStreak = 0,
          shakeAmplitude = 1.65f,
          showGameOverOverlay = false,
          isNewBest = newBest,
          highScore = if (newBest) finalScore else state.highScore,
        )
      events += GameEvent.GameOver(finalScore)
      return
    }

    // Case 3: Partial overlap -> slice overhang off, land overlapping base!
    val landed =
      TowerBlock(
        index = active.index,
        leftX = overlapLeft,
        width = overlapWidth,
        colorHue = active.colorHue,
        flashAlpha = 0.25f,
      )
    val overhangSlice =
      if (active.leftX < base.leftX) {
        // Overhanging on the left side
        FallingSlice(
          id = nextEntityId++,
          leftX = active.leftX,
          y = active.index.toFloat(),
          width = base.leftX - active.leftX,
          colorHue = active.colorHue,
          vx = -12f - random.nextFloat() * 6f,
          vy = 1.5f,
          angleDeg = 0f,
          angularVelocity = -(68f + random.nextFloat() * 32f),
        )
      } else {
        // Overhanging on the right side
        FallingSlice(
          id = nextEntityId++,
          leftX = base.rightX,
          y = active.index.toFloat(),
          width = active.rightX - base.rightX,
          colorHue = active.colorHue,
          vx = 12f + random.nextFloat() * 6f,
          vy = 1.5f,
          angleDeg = 0f,
          angularVelocity = 68f + random.nextFloat() * 32f,
        )
      }

    val nextScore = state.score + 1
    val nextBlocks = trimVisibleTower(state.blocks + landed)
    val nextActive = spawnNextActiveBlock(landed, active.index + 1)
    state =
      state.copy(
        phase = GamePhase.PLAYING,
        blocks = nextBlocks,
        activeBlock = nextActive,
        fallingSlices = state.fallingSlices + overhangSlice,
        score = nextScore,
        comboStreak = 0,
        shakeAmplitude = 0.22f,
      )
    events += GameEvent.BlockDropped
    events += GameEvent.BlockSliced
  }

  private fun stepMenuPreview(dt: Float, elapsed: Float) {
    // Subtle living preview tower with a gently sliding ghost top block
    val active = state.activeBlock
    if (active != null) {
      val speed = 28f
      var nextX = active.leftX + active.direction * speed * dt
      var nextDir = active.direction
      val swayBound = 18f
      val minX = -active.width * 0.5f - swayBound
      val maxX = -active.width * 0.5f + swayBound
      if (nextX <= minX) {
        nextX = minX
        nextDir = 1f
      } else if (nextX >= maxX) {
        nextX = maxX
        nextDir = -1f
      }
      state = state.copy(activeBlock = active.copy(leftX = nextX, direction = nextDir))
    }

    // Periodically pulse a soft shimmer ripple at the top of the preview tower
    menuDropTimer += dt
    if (menuDropTimer >= 2.8f) {
      menuDropTimer = 0f
      val top = state.blocks.lastOrNull()
      if (top != null) {
        val ripple =
          RippleEffect(
            id = nextEntityId++,
            centerX = top.centerX,
            y = top.index.toFloat(),
            baseWidth = top.width,
            progress = 0f,
            colorHue = top.colorHue,
          )
        state = state.copy(ripples = state.ripples + ripple)
      }
    }

    stepCommonEffects(dt, elapsed)
  }

  private fun stepCommonEffects(dt: Float, elapsed: Float) {
    // Smoothly chase target camera Y once tower grows above threshold
    val topIndex = state.blocks.lastOrNull()?.index ?: 0
    val targetCameraY =
      when (state.phase) {
        GamePhase.MENU -> 0f
        GamePhase.GAME_OVER -> maxOf(0f, topIndex - 5.5f)
        else -> maxOf(0f, topIndex - CAMERA_ANCHOR_LAYER)
      }
    val camLerp = 1f - exp(-CAMERA_SMOOTHING * dt)
    val nextCameraY = state.cameraY + (targetCameraY - state.cameraY) * camLerp

    val targetColorShift =
      if (state.phase == GamePhase.MENU) {
        elapsed * 1.1f // Dreamy slow sky cycle on start screen
      } else {
        state.score.toFloat()
      }
    val colorLerp = 1f - exp(-COLOR_SMOOTHING * dt)
    val nextColorShift =
      if (state.phase == GamePhase.MENU) targetColorShift
      else state.colorShiftProgress + (targetColorShift - state.colorShiftProgress) * colorLerp

    // Decay block flash highlights
    val updatedBlocks =
      if (state.blocks.any { it.flashAlpha > 0.005f }) {
        state.blocks.map { block ->
          if (block.flashAlpha > 0.005f) {
            block.copy(flashAlpha = (block.flashAlpha - dt * 2.8f).coerceAtLeast(0f))
          } else {
            block
          }
        }
      } else {
        state.blocks
      }

    // Update falling slices with gravity & spin
    val updatedSlices =
      state.fallingSlices
        .map { slice ->
          val nextVy = slice.vy - GRAVITY * dt
          slice.copy(
            leftX = slice.leftX + slice.vx * dt,
            y = slice.y + nextVy * dt,
            vy = nextVy,
            angleDeg = slice.angleDeg + slice.angularVelocity * dt,
            alpha = (slice.alpha - dt * 0.72f).coerceAtLeast(0f),
          )
        }
        .filter { it.alpha > 0.01f && it.y > nextCameraY - 18f }

    // Update ripples
    val updatedRipples =
      state.ripples
        .map { r -> r.copy(progress = r.progress + dt / RIPPLE_DURATION_SEC) }
        .filter { it.progress < 1f }

    // Update spark particles
    val updatedSparks =
      state.sparks
        .map { s ->
          val nextAge = s.age + dt
          val nextVy = s.vy - SPARK_GRAVITY * dt
          s.copy(
            x = s.x + s.vx * dt,
            y = s.y + nextVy * dt,
            vy = nextVy,
            age = nextAge,
            alpha = (1f - nextAge / s.maxAge).coerceAtLeast(0f),
          )
        }
        .filter { it.age < it.maxAge }

    // Update floating callouts
    val updatedCallouts =
      state.callouts
        .map { c -> c.copy(progress = c.progress + dt / CALLOUT_DURATION_SEC) }
        .filter { it.progress < 1f }

    val nextShake = (state.shakeAmplitude * exp(-14f * dt)).let { if (it < 0.01f) 0f else it }

    state =
      state.copy(
        blocks = updatedBlocks,
        fallingSlices = updatedSlices,
        ripples = updatedRipples,
        sparks = updatedSparks,
        callouts = updatedCallouts,
        cameraY = nextCameraY,
        colorShiftProgress = nextColorShift,
        shakeAmplitude = nextShake,
        elapsedSec = elapsed,
      )
  }

  private fun spawnNextActiveBlock(base: TowerBlock, nextIndex: Int): ActiveBlock {
    val fromLeft = nextIndex % 2 == 1
    val startLeftX = if (fromLeft) -SLIDE_BOUND else SLIDE_BOUND - base.width
    val direction = if (fromLeft) 1f else -1f
    return ActiveBlock(
      index = nextIndex,
      leftX = startLeftX,
      width = base.width,
      direction = direction,
      colorHue = ColorPalette.hueForLayer(nextIndex, baseHueOffset),
      dropProgress = 0f,
    )
  }

  private fun spawnPerfectSparks(
    centerX: Float,
    y: Float,
    width: Float,
    hue: Float,
    combo: Int,
  ): List<SparkParticle> {
    val count = (12 + combo * 2).coerceAtMost(24)
    return List(count) { i ->
      val spreadT = (i.toFloat() / (count - 1).coerceAtLeast(1)) - 0.5f
      val angle = (random.nextFloat() * 140f - 70f) * (Math.PI.toFloat() / 180f)
      val speed = 6f + random.nextFloat() * 16f
      SparkParticle(
        id = nextEntityId++,
        x = centerX + spreadT * width * 0.92f,
        y = y + 0.5f,
        vx = sin(angle) * speed * 1.4f,
        vy = abs(cos(angle)) * speed * 0.36f + 2.8f,
        radius = 2.2f + random.nextFloat() * 3.0f,
        alpha = 1f,
        colorHue = (hue + (random.nextFloat() - 0.5f) * 28f + 360f) % 360f,
        maxAge = 0.52f + random.nextFloat() * 0.32f,
      )
    }
  }

  private fun trimVisibleTower(blocks: List<TowerBlock>): List<TowerBlock> {
    return if (blocks.size > MAX_RETAINED_BLOCKS) {
      blocks.takeLast(MAX_RETAINED_BLOCKS)
    } else {
      blocks
    }
  }

  private fun createMenuPreviewState(): GameState {
    val previewCount = 7
    var width = BASE_WIDTH
    val blocks =
      List(previewCount) { i ->
        if (i >= 2) width = (width - 2.4f).coerceAtLeast(28f)
        val offset = if (i % 2 == 0) 0f else (if (i == 3) -1.8f else 1.4f)
        TowerBlock(
          index = i,
          leftX = -width * 0.5f + offset,
          width = width,
          colorHue = ColorPalette.hueForLayer(i, INITIAL_HUE_OFFSET),
        )
      }
    val top = blocks.last()
    val previewActive =
      ActiveBlock(
        index = previewCount,
        leftX = -top.width * 0.5f - 8f,
        width = top.width,
        direction = 1f,
        colorHue = ColorPalette.hueForLayer(previewCount, INITIAL_HUE_OFFSET),
      )
    return GameState(
      phase = GamePhase.MENU,
      blocks = blocks,
      activeBlock = previewActive,
    )
  }

  companion object {
    const val WORLD_HALF_WIDTH = 58f
    const val SLIDE_BOUND = 68f
    const val BASE_WIDTH = 44f
    const val PERFECT_TOLERANCE = 2.4f
    const val MIN_PLAYABLE_WIDTH = 0.8f
    const val BASE_SPEED = 62f
    const val SPEED_STEP_LAYERS = 6
    const val SPEED_STEP_AMOUNT = 6.5f
    const val MAX_SPEED = 132f
    const val DROP_DURATION_SEC = 0.085f
    const val GRAVITY = 28f
    const val SPARK_GRAVITY = 10f
    const val CAMERA_ANCHOR_LAYER = 5.0f
    const val CAMERA_SMOOTHING = 6.5f
    const val COLOR_SMOOTHING = 1.8f
    const val RIPPLE_DURATION_SEC = 0.55f
    const val CALLOUT_DURATION_SEC = 0.95f
    const val GAME_OVER_OVERLAY_DELAY_SEC = 0.45f
    const val MAX_RETAINED_BLOCKS = 48
    const val MAX_DT_SEC = 0.05f
    const val INITIAL_HUE_OFFSET = 252f

    fun blockSpeedForLayer(layerIndex: Int): Float {
      val tier = (layerIndex.coerceAtLeast(1) - 1) / SPEED_STEP_LAYERS
      return (BASE_SPEED + tier * SPEED_STEP_AMOUNT).coerceAtMost(MAX_SPEED)
    }
  }
}
