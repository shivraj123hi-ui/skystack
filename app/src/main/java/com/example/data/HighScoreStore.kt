package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight local persistence using SharedPreferences for high score and sound preference.
 */
class HighScoreStore(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _highScore = MutableStateFlow(prefs.getInt(KEY_HIGH_SCORE, 0))
  val highScore: StateFlow<Int> = _highScore.asStateFlow()

  private val _isMuted = MutableStateFlow(prefs.getBoolean(KEY_MUTED, false))
  val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

  fun updateHighScoreIfHigher(score: Int): Boolean {
    if (score > _highScore.value) {
      _highScore.value = score
      prefs.edit().putInt(KEY_HIGH_SCORE, score).apply()
      return true
    }
    return false
  }

  fun toggleMuted() {
    val next = !_isMuted.value
    _isMuted.value = next
    prefs.edit().putBoolean(KEY_MUTED, next).apply()
  }

  companion object {
    private const val PREFS_NAME = "skystack_prefs"
    private const val KEY_HIGH_SCORE = "high_score"
    private const val KEY_MUTED = "sound_muted"
  }
}
