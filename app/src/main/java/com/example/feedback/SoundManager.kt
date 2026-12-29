package com.example.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Zero-asset synthesized sound engine generating crisp 16-bit PCM WAV tones loaded into SoundPool.
 * Supports ascending harmonic combo chime playback via SoundPool rate shifting.
 */
class SoundManager(private val context: Context) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val audioAttributes =
    AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_GAME)
      .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
      .build()

  private val soundPool: SoundPool =
    SoundPool.Builder().setMaxStreams(6).setAudioAttributes(audioAttributes).build()

  @Volatile private var dropSoundId: Int = 0
  @Volatile private var sliceSoundId: Int = 0
  @Volatile private var perfectSoundId: Int = 0
  @Volatile private var gameOverSoundId: Int = 0
  @Volatile private var isMuted: Boolean = false
  @Volatile private var released: Boolean = false

  init {
    scope.launch {
      try {
        val dir = File(context.cacheDir, "sfx").apply { mkdirs() }
        dropSoundId = loadWav(File(dir, "drop.wav"), synthesizeDrop())
        sliceSoundId = loadWav(File(dir, "slice.wav"), synthesizeSlice())
        perfectSoundId = loadWav(File(dir, "perfect.wav"), synthesizePerfectChime())
        gameOverSoundId = loadWav(File(dir, "gameover.wav"), synthesizeGameOver())
      } catch (_: Exception) {
        // Ignore audio synthesis failure on restricted devices; gameplay stays uninterrupted.
      }
    }
  }

  fun setMuted(muted: Boolean) {
    isMuted = muted
  }

  fun playDrop() {
    if (isMuted || released || dropSoundId == 0) return
    soundPool.play(dropSoundId, 0.55f, 0.55f, 1, 0, 1.0f)
  }

  fun playSlice() {
    if (isMuted || released || sliceSoundId == 0) return
    soundPool.play(sliceSoundId, 0.45f, 0.45f, 1, 0, 1.0f)
  }

  fun playPerfect(comboStreak: Int) {
    if (isMuted || released || perfectSoundId == 0) return
    val idx = (comboStreak - 1).coerceIn(0, PENTATONIC_RATIOS.lastIndex)
    val rate = PENTATONIC_RATIOS[idx]
    soundPool.play(perfectSoundId, 0.72f, 0.72f, 2, 0, rate)
  }

  fun playGameOver() {
    if (isMuted || released || gameOverSoundId == 0) return
    soundPool.play(gameOverSoundId, 0.65f, 0.65f, 3, 0, 1.0f)
  }

  fun release() {
    released = true
    soundPool.release()
  }

  private fun loadWav(file: File, pcmData: ByteArray): Int {
    if (released) return 0
    FileOutputStream(file).use { out -> out.write(wrapWav(pcmData, SAMPLE_RATE)) }
    return soundPool.load(file.absolutePath, 1)
  }

  private fun synthesizeDrop(): ByteArray {
    // Crisp soft marimba/wood thud
    val durationSec = 0.095
    val samples = (SAMPLE_RATE * durationSec).toInt()
    val buf = ByteBuffer.allocate(samples * 2).order(ByteOrder.LITTLE_ENDIAN)
    var phase = 0.0
    for (i in 0 until samples) {
      val t = i.toDouble() / SAMPLE_RATE
      val freq = 230.0 * exp(-t * 14.0) + 110.0
      phase += 2.0 * PI * freq / SAMPLE_RATE
      val env = (1.0 - exp(-t * 280.0)) * exp(-t * 36.0)
      val wave = sin(phase) * 0.8 + sin(phase * 2.0) * 0.2
      val pcm = (wave * env * 28000.0).toInt().coerceIn(-32767, 32767)
      buf.putShort(pcm.toShort())
    }
    return buf.array()
  }

  private fun synthesizeSlice(): ByteArray {
    // Subtle crisp snap + quick downward sheen
    val durationSec = 0.14
    val samples = (SAMPLE_RATE * durationSec).toInt()
    val buf = ByteBuffer.allocate(samples * 2).order(ByteOrder.LITTLE_ENDIAN)
    var phase = 0.0
    for (i in 0 until samples) {
      val t = i.toDouble() / SAMPLE_RATE
      val freq = 520.0 * exp(-t * 9.0) + 180.0
      phase += 2.0 * PI * freq / SAMPLE_RATE
      val env = (1.0 - exp(-t * 220.0)) * exp(-t * 24.0)
      val wave = sin(phase) * 0.65 + sin(phase * 1.5) * 0.35
      val pcm = (wave * env * 20000.0).toInt().coerceIn(-32767, 32767)
      buf.putShort(pcm.toShort())
    }
    return buf.array()
  }

  private fun synthesizePerfectChime(): ByteArray {
    // Shimmering glassy harmonic chime (fundamental + octave + soft fifth)
    val durationSec = 0.42
    val samples = (SAMPLE_RATE * durationSec).toInt()
    val buf = ByteBuffer.allocate(samples * 2).order(ByteOrder.LITTLE_ENDIAN)
    val baseFreq = 523.25 // C5
    for (i in 0 until samples) {
      val t = i.toDouble() / SAMPLE_RATE
      val envMain = (1.0 - exp(-t * 300.0)) * exp(-t * 7.8)
      val envHarm = (1.0 - exp(-t * 300.0)) * exp(-t * 13.0)
      val wave =
        sin(2.0 * PI * baseFreq * t) * 0.56 * envMain +
          sin(2.0 * PI * baseFreq * 1.5 * t) * 0.24 * envHarm +
          sin(2.0 * PI * baseFreq * 2.0 * t) * 0.28 * envHarm
      val pcm = (wave * 27000.0).toInt().coerceIn(-32767, 32767)
      buf.putShort(pcm.toShort())
    }
    return buf.array()
  }

  private fun synthesizeGameOver(): ByteArray {
    // Smooth muted descending two-note tone
    val durationSec = 0.52
    val samples = (SAMPLE_RATE * durationSec).toInt()
    val buf = ByteBuffer.allocate(samples * 2).order(ByteOrder.LITTLE_ENDIAN)
    var phase = 0.0
    for (i in 0 until samples) {
      val t = i.toDouble() / SAMPLE_RATE
      val freq = if (t < 0.19) 261.63 else 196.0
      val localT = if (t < 0.19) t else t - 0.19
      val env = (1.0 - exp(-localT * 140.0)) * exp(-localT * if (t < 0.19) 8.5 else 5.2)
      phase += 2.0 * PI * freq / SAMPLE_RATE
      val wave = sin(phase) * 0.72 + sin(phase * 2.0) * 0.18 + sin(phase * 0.5) * 0.1
      val pcm = (wave * env * 24000.0).toInt().coerceIn(-32767, 32767)
      buf.putShort(pcm.toShort())
    }
    return buf.array()
  }

  private fun wrapWav(pcm: ByteArray, sampleRate: Int): ByteArray {
    val channels = 1
    val bitsPerSample = 16
    val byteRate = sampleRate * channels * bitsPerSample / 8
    val blockAlign = channels * bitsPerSample / 8
    val out = ByteArrayOutputStream(44 + pcm.size)
    val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
    header.put("RIFF".toByteArray(Charsets.US_ASCII))
    header.putInt(36 + pcm.size)
    header.put("WAVE".toByteArray(Charsets.US_ASCII))
    header.put("fmt ".toByteArray(Charsets.US_ASCII))
    header.putInt(16)
    header.putShort(1) // PCM
    header.putShort(channels.toShort())
    header.putInt(sampleRate)
    header.putInt(byteRate)
    header.putShort(blockAlign.toShort())
    header.putShort(bitsPerSample.toShort())
    header.put("data".toByteArray(Charsets.US_ASCII))
    header.putInt(pcm.size)
    out.write(header.array())
    out.write(pcm)
    return out.toByteArray()
  }

  companion object {
    private const val SAMPLE_RATE = 22050
    // Ascending pentatonic scale ratios (C, D, E, G, A, C6, D6, E6)
    private val PENTATONIC_RATIOS =
      floatArrayOf(1.0f, 1.1225f, 1.2599f, 1.4983f, 1.6818f, 2.0f, 2.2449f, 2.5198f)
  }
}
