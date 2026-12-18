package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class CyberSynthEngine {

  private val sampleRate = 22050
  private val executor: ExecutorService = Executors.newSingleThreadExecutor()

  @Volatile
  var enabled: Boolean = true

  private val flipUpSamples: ShortArray by lazy {
    generateSweep(startFreq = 320f, endFreq = 760f, durationMs = 95, volume = 0.35f, squareMix = 0.3f)
  }
  private val flipDownSamples: ShortArray by lazy {
    generateSweep(startFreq = 680f, endFreq = 280f, durationMs = 95, volume = 0.35f, squareMix = 0.3f)
  }
  private val scoreSamples: ShortArray by lazy {
    generateSweep(startFreq = 880f, endFreq = 1120f, durationMs = 70, volume = 0.22f, squareMix = 0.1f)
  }
  private val shardSamples: ShortArray by lazy {
    generateTwoTone(f1 = 740f, f2 = 1180f, durationMs = 130, volume = 0.35f)
  }
  private val shieldSamples: ShortArray by lazy {
    generateTwoTone(f1 = 520f, f2 = 1040f, durationMs = 180, volume = 0.38f)
  }
  private val shieldBreakSamples: ShortArray by lazy {
    generateNoiseSweep(startFreq = 480f, endFreq = 140f, durationMs = 200, volume = 0.42f)
  }
  private val glitchWarnSamples: ShortArray by lazy {
    generatePulseWarning(freq = 620f, durationMs = 180, volume = 0.30f)
  }
  private val glitchTriggerSamples: ShortArray by lazy {
    generateNoiseSweep(startFreq = 220f, endFreq = 980f, durationMs = 220, volume = 0.38f)
  }
  private val crashSamples: ShortArray by lazy {
    generateNoiseSweep(startFreq = 360f, endFreq = 55f, durationMs = 340, volume = 0.50f)
  }

  fun playFlip(gravityDown: Boolean) {
    playBuffer(if (gravityDown) flipDownSamples else flipUpSamples)
  }

  fun playScore() = playBuffer(scoreSamples)

  fun playShard() = playBuffer(shardSamples)

  fun playShieldPickup() = playBuffer(shieldSamples)

  fun playShieldBreak() = playBuffer(shieldBreakSamples)

  fun playGlitchWarning() = playBuffer(glitchWarnSamples)

  fun playGlitchStart() = playBuffer(glitchTriggerSamples)

  fun playCrash() = playBuffer(crashSamples)

  private fun playBuffer(samples: ShortArray) {
    if (!enabled) return
    executor.execute {
      try {
        val minBuf = AudioTrack.getMinBufferSize(
          sampleRate,
          AudioFormat.CHANNEL_OUT_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
        )
        val byteLen = samples.size * 2
        val track = AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_GAME)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(sampleRate)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setBufferSizeInBytes(maxOf(minBuf, byteLen))
          .setTransferMode(AudioTrack.MODE_STATIC)
          .build()

        track.write(samples, 0, samples.size)
        track.play()
        Thread.sleep((samples.size * 1000L / sampleRate) + 30L)
        track.stop()
        track.release()
      } catch (_: Throwable) {
        // Ignore audio hardware failures on emulators or test environments
      }
    }
  }

  fun release() {
    executor.shutdownNow()
  }

  private fun generateSweep(
    startFreq: Float,
    endFreq: Float,
    durationMs: Int,
    volume: Float,
    squareMix: Float,
  ): ShortArray {
    val count = (sampleRate * durationMs) / 1000
    val out = ShortArray(count)
    var phase = 0.0
    for (i in 0 until count) {
      val t = i.toFloat() / count
      val freq = startFreq + (endFreq - startFreq) * t
      phase += 2.0 * PI * freq / sampleRate
      val sine = sin(phase)
      val square = if (sine >= 0.0) 1.0 else -1.0
      val wave = sine * (1f - squareMix) + square * squareMix
      val env = exp(-3.5 * t) * (1.0 - t)
      out[i] = (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun generateTwoTone(f1: Float, f2: Float, durationMs: Int, volume: Float): ShortArray {
    val count = (sampleRate * durationMs) / 1000
    val out = ShortArray(count)
    var phase = 0.0
    for (i in 0 until count) {
      val t = i.toFloat() / count
      val freq = if (t < 0.45f) f1 else f2
      phase += 2.0 * PI * freq / sampleRate
      val env = (1.0 - t).coerceAtLeast(0.0)
      out[i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun generatePulseWarning(freq: Float, durationMs: Int, volume: Float): ShortArray {
    val count = (sampleRate * durationMs) / 1000
    val out = ShortArray(count)
    for (i in 0 until count) {
      val t = i.toFloat() / count
      val mod = if ((t * 4f).toInt() % 2 == 0) 1f else 0.3f
      val wave = sin(2.0 * PI * freq * i / sampleRate)
      val env = (1.0 - t) * mod
      out[i] = (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun generateNoiseSweep(
    startFreq: Float,
    endFreq: Float,
    durationMs: Int,
    volume: Float,
  ): ShortArray {
    val count = (sampleRate * durationMs) / 1000
    val out = ShortArray(count)
    var phase = 0.0
    val rng = Random(42)
    for (i in 0 until count) {
      val t = i.toFloat() / count
      val freq = startFreq + (endFreq - startFreq) * t
      phase += 2.0 * PI * freq / sampleRate
      val tone = sin(phase)
      val noise = rng.nextDouble(-1.0, 1.0)
      val wave = tone * 0.55 + noise * 0.45
      val env = exp(-2.8 * t)
      out[i] = (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }
}
