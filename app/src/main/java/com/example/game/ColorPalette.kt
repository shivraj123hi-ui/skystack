package com.example.game

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Curated sky gradients and harmonious architectural block color ramps.
 * Colors shift gradually as the tower climbs through dawn, dusk, aurora, and midnight skies.
 */
object ColorPalette {
  data class SkyGradient(
    val top: Color,
    val middle: Color,
    val bottom: Color,
    val horizonGlow: Color,
  )

  private val skyStops =
    listOf(
      // Twilight Indigo -> Royal Periwinkle
      SkyGradient(
        top = Color(0xFF0C1226),
        middle = Color(0xFF1A254E),
        bottom = Color(0xFF394985),
        horizonGlow = Color(0xFF6B8AFF),
      ),
      // Dusk Violet -> Soft Rose Coral
      SkyGradient(
        top = Color(0xFF1A1434),
        middle = Color(0xFF3E265B),
        bottom = Color(0xFF9E4D6E),
        horizonGlow = Color(0xFFFF8E7A),
      ),
      // Sunset Plum -> Warm Golden Amber
      SkyGradient(
        top = Color(0xFF23183A),
        middle = Color(0xFF692F59),
        bottom = Color(0xFFD97254),
        horizonGlow = Color(0xFFFFD07B),
      ),
      // Aurora Deep Teal -> Luminous Aqua
      SkyGradient(
        top = Color(0xFF071A26),
        middle = Color(0xFF0F3B4D),
        bottom = Color(0xFF22797D),
        horizonGlow = Color(0xFF6EF0DC),
      ),
      // Cosmic Cobalt -> Electric Orchid
      SkyGradient(
        top = Color(0xFF0E1431),
        middle = Color(0xFF272C6E),
        bottom = Color(0xFF64439B),
        horizonGlow = Color(0xFFC58BFF),
      ),
    )

  /**
   * Computes smoothly interpolated sky colors based on current tower height/score.
   * Each gradient transition spans 12 layers.
   */
  fun skyGradientFor(progress: Float): SkyGradient {
    val layersPerStop = 12f
    val normalized = (progress.coerceAtLeast(0f) / layersPerStop) % skyStops.size
    val indexA = normalized.toInt() % skyStops.size
    val indexB = (indexA + 1) % skyStops.size
    val rawT = normalized - normalized.toInt()
    // Smoothstep easing for dreamy transitions
    val t = rawT * rawT * (3f - 2f * rawT)
    val a = skyStops[indexA]
    val b = skyStops[indexB]
    return SkyGradient(
      top = lerp(a.top, b.top, t),
      middle = lerp(a.middle, b.middle, t),
      bottom = lerp(a.bottom, b.bottom, t),
      horizonGlow = lerp(a.horizonGlow, b.horizonGlow, t),
    )
  }

  /**
   * Harmonious starting hue that gently rotates across the spectrum as layers rise.
   */
  fun hueForLayer(layerIndex: Int, baseHueOffset: Float = 258f): Float {
    val step = 11.5f
    return ((baseHueOffset + layerIndex * step) % 360f + 360f) % 360f
  }

  /** Front vertical face color (vibrant, crisp mid-value). */
  fun blockFrontColor(hue: Float): Color = Color.hsv(hue, 0.56f, 0.90f)

  /** Deeper bottom shade for subtle vertical gradient on the front face. */
  fun blockFrontDeepColor(hue: Float): Color = Color.hsv((hue + 6f) % 360f, 0.66f, 0.66f)

  /** Lighter illuminated top bevel edge. */
  fun blockTopColor(hue: Float): Color = Color.hsv((hue - 8f + 360f) % 360f, 0.34f, 1.0f)

  /** Side shadow tint for subtle architectural depth. */
  fun blockSideColor(hue: Float): Color = Color.hsv((hue + 10f) % 360f, 0.68f, 0.48f)

  /** Luminous glow accent for perfect ripples and spark bursts. */
  fun blockGlowColor(hue: Float): Color = Color.hsv(hue, 0.28f, 1.0f)
}
