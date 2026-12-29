package com.example.feedback

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Provides subtle tactile haptics tailored for block drops, perfect alignments, and game over.
 */
class HapticManager(context: Context) {
  private val vibrator: Vibrator? =
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      }
    } catch (_: Exception) {
      null
    }

  fun onBlockDrop() {
    vibrateOneShot(durationMs = 14L, amplitude = 75)
  }

  fun onPerfectDrop(comboStreak: Int) {
    if (vibrator == null || !vibrator.hasVibrator()) return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val amp = (115 + comboStreak * 18).coerceAtMost(210)
        val timings = longArrayOf(0, 16, 36, 22)
        val amplitudes = intArrayOf(0, amp / 2, 0, amp)
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
      } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(longArrayOf(0, 16, 36, 22), -1)
      }
    } catch (_: Exception) {
      // Safe no-op on restricted hardware
    }
  }

  fun onGameOver() {
    if (vibrator == null || !vibrator.hasVibrator()) return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val timings = longArrayOf(0, 45, 50, 75)
        val amplitudes = intArrayOf(0, 170, 0, 130)
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
      } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(longArrayOf(0, 45, 50, 75), -1)
      }
    } catch (_: Exception) {
      // Safe no-op on restricted hardware
    }
  }

  private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
    if (vibrator == null || !vibrator.hasVibrator()) return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
      } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(durationMs)
      }
    } catch (_: Exception) {
      // Safe no-op on restricted hardware
    }
  }
}
