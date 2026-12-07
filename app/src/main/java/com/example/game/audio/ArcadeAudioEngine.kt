package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import com.example.game.engine.AudioCallbacks
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ArcadeAudioEngine(private val context: Context) : AudioCallbacks {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var soundPool: SoundPool? = null
  private var sfxLoaded = false

  private var shootId = 0
  private var hitId = 0
  private var breakId = 0
  private var bombId = 0
  private var powerUpId = 0
  private var laserId = 0
  private var victoryId = 0
  private var gameOverId = 0

  @Volatile var sfxEnabled: Boolean = true
  @Volatile var musicEnabled: Boolean = true

  private var lastHitMs = 0L
  private var lastShootMs = 0L
  private var musicJob: Job? = null
  private var musicTrack: AudioTrack? = null

  init {
    scope.launch { initSoundPool() }
  }

  private fun initSoundPool() {
    try {
      val attrs =
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_GAME)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()
      val pool = SoundPool.Builder().setMaxStreams(10).setAudioAttributes(attrs).build()
      soundPool = pool

      val cache = context.cacheDir
      shootId = loadSynth(pool, File(cache, "sfx_shoot.wav"), synthSweep(520.0, 960.0, 0.085, 0.35))
      hitId = loadSynth(pool, File(cache, "sfx_hit.wav"), synthTone(740.0, 0.06, 0.35))
      breakId = loadSynth(pool, File(cache, "sfx_break.wav"), synthChordBreak())
      bombId = loadSynth(pool, File(cache, "sfx_bomb.wav"), synthExplosion())
      powerUpId = loadSynth(pool, File(cache, "sfx_power.wav"), synthArpeggio(listOf(523.25, 659.25, 783.99, 1046.5), 0.055))
      laserId = loadSynth(pool, File(cache, "sfx_laser.wav"), synthSweep(1280.0, 260.0, 0.16, 0.4))
      victoryId = loadSynth(pool, File(cache, "sfx_victory.wav"), synthArpeggio(listOf(523.25, 659.25, 783.99, 1046.5, 1318.5), 0.11))
      gameOverId = loadSynth(pool, File(cache, "sfx_gameover.wav"), synthArpeggio(listOf(392.0, 349.23, 311.13, 261.63), 0.14))
      sfxLoaded = true
    } catch (_: Throwable) {
      sfxLoaded = false
    }
  }

  fun startMusicIfNeeded() {
    if (!musicEnabled || musicJob?.isActive == true) return
    musicJob =
      scope.launch {
        try {
          val sampleRate = 22050
          val minBuf =
            AudioTrack.getMinBufferSize(
              sampleRate,
              AudioFormat.CHANNEL_OUT_MONO,
              AudioFormat.ENCODING_PCM_16BIT,
            )
          val bufSize = maxOf(minBuf, sampleRate / 2)
          val track =
            AudioTrack.Builder()
              .setAudioAttributes(
                AudioAttributes.Builder()
                  .setUsage(AudioAttributes.USAGE_GAME)
                  .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                  .build()
              )
              .setAudioFormat(
                AudioFormat.Builder()
                  .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                  .setSampleRate(sampleRate)
                  .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                  .build()
              )
              .setBufferSizeInBytes(bufSize)
              .setTransferMode(AudioTrack.MODE_STREAM)
              .build()
          musicTrack = track
          track.play()

          // 8-bar looping chill synthwave arpeggio
          val notes =
            doubleArrayOf(
              220.0, 261.63, 329.63, 392.0, 440.0, 392.0, 329.63, 261.63,
              174.61, 220.0, 261.63, 349.23, 392.0, 349.23, 261.63, 220.0,
              196.0, 246.94, 293.66, 392.0, 440.0, 392.0, 293.66, 246.94,
              164.81, 196.0, 246.94, 329.63, 392.0, 329.63, 246.94, 196.0,
            )
          val stepDur = 0.21
          val stepSamples = (sampleRate * stepDur).toInt()
          val chunk = ShortArray(stepSamples)
          var stepIdx = 0

          while (isActive && musicEnabled) {
            val freq = notes[stepIdx % notes.size]
            val bassFreq = freq * 0.5
            for (i in 0 until stepSamples) {
              val t = i.toDouble() / sampleRate
              val env = exp(-t * 9.0)
              val arp = sin(2.0 * PI * freq * t) * 0.55 + sin(4.0 * PI * freq * t) * 0.15
              val bass = sin(2.0 * PI * bassFreq * t) * 0.45 * exp(-t * 4.5)
              val sample = ((arp * env + bass) * 0.14 * Short.MAX_VALUE).toInt()
              chunk[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            track.write(chunk, 0, chunk.size)
            stepIdx++
          }
          track.stop()
          track.release()
          musicTrack = null
        } catch (_: Throwable) {
          musicTrack = null
        }
      }
  }

  fun stopMusic() {
    musicJob?.cancel()
    musicJob = null
    try {
      musicTrack?.pause()
      musicTrack?.flush()
      musicTrack?.release()
    } catch (_: Throwable) {
    }
    musicTrack = null
  }

  fun setMusicState(enabled: Boolean) {
    musicEnabled = enabled
    if (enabled) startMusicIfNeeded() else stopMusic()
  }

  override fun onShoot() {
    if (!sfxEnabled || !sfxLoaded) return
    val now = System.currentTimeMillis()
    if (now - lastShootMs < 45L) return
    lastShootMs = now
    soundPool?.play(shootId, 0.35f, 0.35f, 1, 0, 1.0f)
  }

  override fun onHit(combo: Int) {
    if (!sfxEnabled || !sfxLoaded) return
    val now = System.currentTimeMillis()
    if (now - lastHitMs < 28L) return
    lastHitMs = now
    val pitch = (1.0f + (combo.coerceAtMost(14) * 0.035f)).coerceIn(0.95f, 1.6f)
    soundPool?.play(hitId, 0.45f, 0.45f, 1, 0, pitch)
  }

  override fun onBrickDestroyed(isBomb: Boolean) {
    if (!sfxEnabled || !sfxLoaded) return
    if (isBomb) {
      soundPool?.play(bombId, 0.7f, 0.7f, 2, 0, 1.0f)
    } else {
      soundPool?.play(breakId, 0.55f, 0.55f, 2, 0, 1.0f)
    }
  }

  override fun onPowerUp() {
    if (!sfxEnabled || !sfxLoaded) return
    soundPool?.play(powerUpId, 0.65f, 0.65f, 2, 0, 1.0f)
  }

  override fun onLaser() {
    if (!sfxEnabled || !sfxLoaded) return
    soundPool?.play(laserId, 0.55f, 0.55f, 2, 0, 1.0f)
  }

  override fun onVictory() {
    if (!sfxEnabled || !sfxLoaded) return
    soundPool?.play(victoryId, 0.75f, 0.75f, 3, 0, 1.0f)
  }

  override fun onGameOver() {
    if (!sfxEnabled || !sfxLoaded) return
    soundPool?.play(gameOverId, 0.7f, 0.7f, 3, 0, 1.0f)
  }

  fun release() {
    stopMusic()
    soundPool?.release()
    soundPool = null
    scope.cancel()
  }

  private fun loadSynth(pool: SoundPool, file: File, samples: ShortArray): Int {
    writeWav(file, samples, 22050)
    return pool.load(file.absolutePath, 1)
  }

  private fun synthTone(freq: Double, duration: Double, volume: Double): ShortArray {
    val sr = 22050
    val count = (sr * duration).toInt()
    return ShortArray(count) { i ->
      val t = i.toDouble() / sr
      val env = exp(-t * 38.0)
      val wave = sin(2.0 * PI * freq * t) + 0.3 * sin(4.0 * PI * freq * t)
      (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
    }
  }

  private fun synthSweep(f0: Double, f1: Double, duration: Double, volume: Double): ShortArray {
    val sr = 22050
    val count = (sr * duration).toInt()
    var phase = 0.0
    return ShortArray(count) { i ->
      val progress = i.toDouble() / count
      val freq = f0 + (f1 - f0) * progress
      phase += 2.0 * PI * freq / sr
      val env = (1.0 - progress).pow(1.4)
      (sin(phase) * env * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
    }
  }

  private fun synthChordBreak(): ShortArray {
    val sr = 22050
    val duration = 0.14
    val count = (sr * duration).toInt()
    val rng = Random(12)
    return ShortArray(count) { i ->
      val t = i.toDouble() / sr
      val env = exp(-t * 22.0)
      val c = sin(2.0 * PI * 523.25 * t) * 0.4 + sin(2.0 * PI * 783.99 * t) * 0.35
      val noise = (rng.nextDouble() * 2.0 - 1.0) * 0.25 * exp(-t * 35.0)
      ((c + noise) * env * 0.45 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
    }
  }

  private fun synthExplosion(): ShortArray {
    val sr = 22050
    val duration = 0.28
    val count = (sr * duration).toInt()
    val rng = Random(99)
    return ShortArray(count) { i ->
      val t = i.toDouble() / sr
      val env = exp(-t * 11.0)
      val sub = sin(2.0 * PI * (110.0 * exp(-t * 6.0)) * t) * 0.65
      val crackle = (rng.nextDouble() * 2.0 - 1.0) * 0.45 * exp(-t * 14.0)
      ((sub + crackle) * env * 0.55 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
    }
  }

  private fun synthArpeggio(notes: List<Double>, noteDur: Double): ShortArray {
    val sr = 22050
    val samplesPerNote = (sr * noteDur).toInt()
    val out = ShortArray(samplesPerNote * notes.size)
    notes.forEachIndexed { idx, freq ->
      for (i in 0 until samplesPerNote) {
        val t = i.toDouble() / sr
        val env = exp(-t * 16.0)
        val valWave = sin(2.0 * PI * freq * t) * 0.7 + sin(4.0 * PI * freq * t) * 0.2
        out[idx * samplesPerNote + i] =
          (valWave * env * 0.42 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
      }
    }
    return out
  }

  private fun writeWav(file: File, pcm: ShortArray, sampleRate: Int) {
    val dataSize = pcm.size * 2
    val out = ByteArrayOutputStream(44 + dataSize)
    fun writeInt(v: Int) {
      out.write(v and 0xFF)
      out.write((v shr 8) and 0xFF)
      out.write((v shr 16) and 0xFF)
      out.write((v shr 24) and 0xFF)
    }
    fun writeShort(v: Int) {
      out.write(v and 0xFF)
      out.write((v shr 8) and 0xFF)
    }
    out.write("RIFF".toByteArray())
    writeInt(36 + dataSize)
    out.write("WAVEfmt ".toByteArray())
    writeInt(16)
    writeShort(1)
    writeShort(1)
    writeInt(sampleRate)
    writeInt(sampleRate * 2)
    writeShort(2)
    writeShort(16)
    out.write("data".toByteArray())
    writeInt(dataSize)
    pcm.forEach { s -> writeShort(s.toInt()) }
    FileOutputStream(file).use { it.write(out.toByteArray()) }
  }
}
