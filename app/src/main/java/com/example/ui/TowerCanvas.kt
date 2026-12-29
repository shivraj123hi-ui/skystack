package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.example.game.AmbientStar
import com.example.game.ColorPalette
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.GameState
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full-bleed responsive Jetpack Compose Canvas renderer for SkyStack.
 * Scales seamlessly across compact phones, foldables, and tablets.
 */
@Composable
fun TowerCanvas(state: GameState, modifier: Modifier = Modifier) {
  val stars = remember {
    val rng = Random(4207)
    List(52) {
      AmbientStar(
        xFraction = rng.nextFloat(),
        yFraction = rng.nextFloat() * 0.85f,
        radiusDp = 0.9f + rng.nextFloat() * 1.9f,
        twinklePhase = rng.nextFloat() * 6.283f,
        twinkleSpeed = 0.9f + rng.nextFloat() * 1.8f,
        baseAlpha = 0.22f + rng.nextFloat() * 0.58f,
      )
    }
  }

  val skylineSilhouette = remember {
    // Normalized (xStart, width, height) architectural spires at the horizon
    listOf(
      Triple(0.00f, 0.09f, 0.14f),
      Triple(0.08f, 0.07f, 0.21f),
      Triple(0.14f, 0.11f, 0.11f),
      Triple(0.24f, 0.06f, 0.18f),
      Triple(0.68f, 0.08f, 0.16f),
      Triple(0.75f, 0.07f, 0.24f),
      Triple(0.81f, 0.10f, 0.13f),
      Triple(0.90f, 0.11f, 0.19f),
    )
  }

  Canvas(modifier = modifier.fillMaxSize()) {
    val sky = ColorPalette.skyGradientFor(state.colorShiftProgress)

    // 1. Dynamic shifting multi-stop sky gradient
    drawRect(
      brush =
        Brush.verticalGradient(
          colorStops =
            arrayOf(
              0.0f to sky.top,
              0.52f to sky.middle,
              1.0f to sky.bottom,
            )
        )
    )

    // 2. Twinkling stars in upper sky
    for (star in stars) {
      val twinkle = 0.65f + 0.35f * sin(state.elapsedSec * star.twinkleSpeed + star.twinklePhase)
      val fadeByY = (1f - star.yFraction * 0.95f).coerceIn(0f, 1f)
      drawCircle(
        color = Color.White.copy(alpha = star.baseAlpha * twinkle * fadeByY),
        radius = star.radiusDp.dp.toPx(),
        center = Offset(star.xFraction * size.width, star.yFraction * size.height),
      )
    }

    // Compute responsive playfield metrics
    val playfieldWidth = minOf(size.width, size.height * 0.64f)
    val unitPx = playfieldWidth / (GameEngine.WORLD_HALF_WIDTH * 2f)
    val centerX = size.width * 0.5f
    val layerHeightPx = (playfieldWidth * 0.095f).coerceIn(18.dp.toPx(), 42.dp.toPx())
    val baseScreenY =
      when (state.phase) {
        GamePhase.MENU -> size.height * 0.80f
        else -> size.height * 0.78f
      }

    // Subtle atmospheric horizon glow behind top of tower
    val activeTopWorldY = (state.blocks.lastOrNull()?.index ?: 0) + 1f
    val glowScreenY = (baseScreenY - (activeTopWorldY - state.cameraY) * layerHeightPx).coerceIn(size.height * 0.2f, size.height * 0.95f)
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(sky.horizonGlow.copy(alpha = 0.24f), Color.Transparent),
          center = Offset(centerX, glowScreenY),
          radius = playfieldWidth * 0.95f,
        ),
      center = Offset(centerX, glowScreenY),
      radius = playfieldWidth * 0.95f,
    )

    // 3. Distant receding skyline spires for strong sense of vertical climb
    val skylineDropOffset = (state.cameraY * layerHeightPx * 0.42f)
    val horizonBaseY = size.height + skylineDropOffset
    if (horizonBaseY - size.height * 0.30f < size.height) {
      val spireColor = sky.top.copy(alpha = 0.36f)
      for ((xFrac, wFrac, hFrac) in skylineSilhouette) {
        val sx = xFrac * size.width
        val sw = wFrac * size.width
        val sh = hFrac * size.height
        drawRect(
          color = spireColor,
          topLeft = Offset(sx, horizonBaseY - sh),
          size = Size(sw + 1f, sh + size.height * 0.2f),
        )
      }
    }

    // Screen micro-shake offset on impact / game over
    val shakeX =
      if (state.shakeAmplitude > 0f) {
        sin(state.elapsedSec * 72f) * state.shakeAmplitude * 4.5.dp.toPx()
      } else {
        0f
      }
    val shakeY =
      if (state.shakeAmplitude > 0f) {
        sin(state.elapsedSec * 96f + 1.2f) * state.shakeAmplitude * 3.0.dp.toPx()
      } else {
        0f
      }

    translate(left = shakeX, top = shakeY) {
      // Helper to map world coords to pixel coords
      fun worldXToPx(wx: Float): Float = centerX + wx * unitPx
      fun worldYTopToPx(layerIndex: Float): Float =
        baseScreenY - (layerIndex - state.cameraY) * layerHeightPx

      // 4. Anchored pedestal column extending beneath base block (layer 0)
      val baseBlock = state.blocks.firstOrNull { it.index == 0 }
      if (baseBlock != null) {
        val pedLeft = worldXToPx(baseBlock.leftX)
        val pedWidth = baseBlock.width * unitPx
        val pedTop = worldYTopToPx(0f) + layerHeightPx * 0.5f
        if (pedTop < size.height + 60f) {
          val pedHeight = (size.height - pedTop + 80f).coerceAtLeast(0f)
          drawRect(
            brush =
              Brush.verticalGradient(
                colors =
                  listOf(
                    ColorPalette.blockFrontDeepColor(baseBlock.colorHue).copy(alpha = 0.85f),
                    sky.top.copy(alpha = 0.92f),
                  ),
                startY = pedTop,
                endY = pedTop + pedHeight.coerceAtLeast(1f),
              ),
            topLeft = Offset(pedLeft, pedTop),
            size = Size(pedWidth, pedHeight),
          )
        }
      }

      // 5. Render landed tower blocks from bottom to top
      val cornerPx = 4.dp.toPx()
      val bevelPx = (layerHeightPx * 0.22f).coerceIn(5.dp.toPx(), 10.dp.toPx())
      for (block in state.blocks) {
        val topY = worldYTopToPx(block.index.toFloat())
        if (topY > size.height + layerHeightPx * 2f) continue
        if (topY + layerHeightPx < -layerHeightPx * 2f) continue

        drawArchitecturalBlock(
          left = worldXToPx(block.leftX),
          top = topY,
          width = block.width * unitPx,
          height = layerHeightPx,
          bevelHeight = bevelPx,
          cornerRadius = cornerPx,
          hue = block.colorHue,
          flashAlpha = block.flashAlpha,
          alpha = 1f,
        )
      }

      // 6. Subtle vertical drop guide directly onto top block when actively playing
      val active = state.activeBlock
      val topBlock = state.blocks.lastOrNull()
      if (active != null && topBlock != null && state.phase == GamePhase.PLAYING) {
        val activeLeft = worldXToPx(active.leftX)
        val activeWidth = active.width * unitPx
        val guideTop = worldYTopToPx(active.index.toFloat() + 0.82f) + layerHeightPx
        val guideBottom = worldYTopToPx(topBlock.index.toFloat())
        if (guideBottom > guideTop) {
          drawRect(
            brush =
              Brush.verticalGradient(
                colors =
                  listOf(
                    ColorPalette.blockGlowColor(active.colorHue).copy(alpha = 0.16f),
                    Color.Transparent,
                  ),
                startY = guideTop,
                endY = guideBottom,
              ),
            topLeft = Offset(activeLeft, guideTop),
            size = Size(activeWidth, guideBottom - guideTop),
          )
        }
      }

      // 7. Render perfect-drop glow ripples
      for (ripple in state.ripples) {
        val t = ripple.progress.coerceIn(0f, 1f)
        val easeOut = 1f - (1f - t) * (1f - t) * (1f - t)
        val expandX = easeOut * 44.dp.toPx()
        val expandY = easeOut * 16.dp.toPx()
        val left = worldXToPx(ripple.centerX - ripple.baseWidth * 0.5f) - expandX
        val width = ripple.baseWidth * unitPx + expandX * 2f
        val top = worldYTopToPx(ripple.y) - expandY
        val height = layerHeightPx + expandY * 2f
        val alpha = (1f - t) * 0.85f
        val rippleColor = ColorPalette.blockGlowColor(ripple.colorHue)

        drawRoundRect(
          color = rippleColor.copy(alpha = alpha * 0.25f),
          topLeft = Offset(left, top),
          size = Size(width, height),
          cornerRadius = CornerRadius(cornerPx + expandY * 0.4f),
        )
        drawRoundRect(
          color = Color.White.copy(alpha = alpha),
          topLeft = Offset(left, top),
          size = Size(width, height),
          cornerRadius = CornerRadius(cornerPx + expandY * 0.4f),
          style = Stroke(width = (3.5f * (1f - t * 0.7f)).dp.toPx()),
        )
      }

      // 8. Render active sliding / dropping block
      if (active != null) {
        val hoverGap = if (state.phase == GamePhase.MENU) 0.55f else 0.85f
        val dropEase = active.dropProgress * active.dropProgress
        val visualLayerY = active.index.toFloat() + hoverGap * (1f - dropEase)
        val topY = worldYTopToPx(visualLayerY)
        val activeLeft = worldXToPx(active.leftX)
        val activeWidth = active.width * unitPx

        // Soft glowing aura around active block
        drawRoundRect(
          color = ColorPalette.blockGlowColor(active.colorHue).copy(alpha = 0.20f),
          topLeft = Offset(activeLeft - 5.dp.toPx(), topY - 4.dp.toPx()),
          size = Size(activeWidth + 10.dp.toPx(), layerHeightPx + 8.dp.toPx()),
          cornerRadius = CornerRadius(cornerPx + 4.dp.toPx()),
        )

        drawArchitecturalBlock(
          left = activeLeft,
          top = topY,
          width = activeWidth,
          height = layerHeightPx,
          bevelHeight = bevelPx,
          cornerRadius = cornerPx,
          hue = active.colorHue,
          flashAlpha = if (state.phase == GamePhase.DROPPING) 0.28f else 0.08f,
          alpha = if (state.phase == GamePhase.MENU) 0.94f else 1f,
        )
      }

      // 9. Render falling sliced overhang pieces with rotation & fade
      for (slice in state.fallingSlices) {
        val left = worldXToPx(slice.leftX)
        val top = worldYTopToPx(slice.y)
        val width = slice.width * unitPx
        val pivot = Offset(left + width * 0.5f, top + layerHeightPx * 0.5f)
        rotate(degrees = slice.angleDeg, pivot = pivot) {
          drawArchitecturalBlock(
            left = left,
            top = top,
            width = width,
            height = layerHeightPx,
            bevelHeight = bevelPx,
            cornerRadius = cornerPx,
            hue = slice.colorHue,
            flashAlpha = 0f,
            alpha = slice.alpha,
          )
        }
      }

      // 10. Render celebratory spark particles
      for (spark in state.sparks) {
        val sx = worldXToPx(spark.x)
        val sy = worldYTopToPx(spark.y)
        drawCircle(
          color = Color.White.copy(alpha = spark.alpha),
          radius = spark.radius.dp.toPx(),
          center = Offset(sx, sy),
        )
        drawCircle(
          color = ColorPalette.blockGlowColor(spark.colorHue).copy(alpha = spark.alpha * 0.45f),
          radius = (spark.radius * 2.1f).dp.toPx(),
          center = Offset(sx, sy),
        )
      }
    }
  }
}

private fun DrawScope.drawArchitecturalBlock(
  left: Float,
  top: Float,
  width: Float,
  height: Float,
  bevelHeight: Float,
  cornerRadius: Float,
  hue: Float,
  flashAlpha: Float,
  alpha: Float,
) {
  if (width <= 0.5f) return
  val frontTop = ColorPalette.blockFrontColor(hue).copy(alpha = alpha)
  val frontBottom = ColorPalette.blockFrontDeepColor(hue).copy(alpha = alpha)
  val topColor = ColorPalette.blockTopColor(hue).copy(alpha = alpha)
  val sideShadow = ColorPalette.blockSideColor(hue).copy(alpha = alpha * 0.55f)

  // Subtle underside grounding shadow
  drawRoundRect(
    color = Color.Black.copy(alpha = 0.22f * alpha),
    topLeft = Offset(left + 1.dp.toPx(), top + height - 2.dp.toPx()),
    size = Size(width, 4.dp.toPx()),
    cornerRadius = CornerRadius(cornerRadius),
  )

  // Main front architectural face
  drawRoundRect(
    brush =
      Brush.verticalGradient(
        colors = listOf(frontTop, frontBottom),
        startY = top,
        endY = top + height,
      ),
    topLeft = Offset(left, top),
    size = Size(width, height),
    cornerRadius = CornerRadius(cornerRadius),
  )

  // Right-edge depth bevel accent
  val sideWidth = minOf(width * 0.10f, 8.dp.toPx())
  if (sideWidth > 1.5f) {
    drawRoundRect(
      color = sideShadow,
      topLeft = Offset(left + width - sideWidth, top),
      size = Size(sideWidth, height),
      cornerRadius = CornerRadius(cornerRadius),
    )
  }

  // Illuminated top ledge giving sleek crisp 3D polish
  val topPath =
    Path().apply {
      moveTo(left + cornerRadius * 0.5f, top + 0.5f)
      lineTo(left + width - cornerRadius * 0.5f, top + 0.5f)
      lineTo(left + width - 0.5f, top + bevelHeight)
      lineTo(left + 0.5f, top + bevelHeight)
      close()
    }
  drawPath(path = topPath, color = topColor.copy(alpha = alpha * 0.85f))

  // Hairline specular top rim highlight
  drawLine(
    color = Color.White.copy(alpha = 0.62f * alpha),
    start = Offset(left + cornerRadius, top + 1.dp.toPx()),
    end = Offset(left + width - cornerRadius, top + 1.dp.toPx()),
    strokeWidth = 1.2.dp.toPx(),
  )

  // Perfect-drop white-gold flash overlay
  if (flashAlpha > 0.01f) {
    drawRoundRect(
      color = Color.White.copy(alpha = flashAlpha.coerceIn(0f, 1f)),
      topLeft = Offset(left, top),
      size = Size(width, height),
      cornerRadius = CornerRadius(cornerRadius),
    )
  }
}
