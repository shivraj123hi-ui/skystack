package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HighScoreStore
import com.example.feedback.HapticManager
import com.example.feedback.SoundManager
import com.example.game.GameEngine
import com.example.game.GameEvent
import com.example.game.GameState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {
  private val highScoreStore = HighScoreStore(application)
  private val soundManager = SoundManager(application)
  private val hapticManager = HapticManager(application)
  private val engine = GameEngine()

  private val _gameState = MutableStateFlow(engine.currentState())
  val gameState: StateFlow<GameState> = _gameState.asStateFlow()

  init {
    val initialHigh = highScoreStore.highScore.value
    val initialMuted = highScoreStore.isMuted.value
    soundManager.setMuted(initialMuted)
    engine.syncExternalPrefs(highScore = initialHigh, isMuted = initialMuted)
    _gameState.value = engine.currentState()

    viewModelScope.launch {
      highScoreStore.highScore.collect { best ->
        engine.syncExternalPrefs(highScore = best, isMuted = highScoreStore.isMuted.value)
        _gameState.value = engine.currentState()
      }
    }
    viewModelScope.launch {
      highScoreStore.isMuted.collect { muted ->
        soundManager.setMuted(muted)
        engine.syncExternalPrefs(highScore = highScoreStore.highScore.value, isMuted = muted)
        _gameState.value = engine.currentState()
      }
    }
  }

  fun onFrame(dtSec: Float) {
    val events = engine.step(dtSec)
    if (events.isNotEmpty()) {
      handleEvents(events)
    }
    _gameState.value = engine.currentState()
  }

  fun onStartGame() {
    engine.startGame()
    _gameState.value = engine.currentState()
    hapticManager.onBlockDrop()
  }

  fun onTapToDrop() {
    engine.requestDrop()
    _gameState.value = engine.currentState()
  }

  fun onToggleMute() {
    highScoreStore.toggleMuted()
  }

  fun onReturnToMenu() {
    engine.returnToMenu()
    _gameState.value = engine.currentState()
  }

  private fun handleEvents(events: List<GameEvent>) {
    for (event in events) {
      when (event) {
        GameEvent.BlockDropped -> {
          soundManager.playDrop()
          hapticManager.onBlockDrop()
        }
        GameEvent.BlockSliced -> {
          soundManager.playSlice()
        }
        is GameEvent.PerfectDrop -> {
          soundManager.playPerfect(event.comboStreak)
          hapticManager.onPerfectDrop(event.comboStreak)
        }
        is GameEvent.GameOver -> {
          highScoreStore.updateHighScoreIfHigher(event.finalScore)
          soundManager.playGameOver()
          hapticManager.onGameOver()
        }
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    soundManager.release()
  }
}
