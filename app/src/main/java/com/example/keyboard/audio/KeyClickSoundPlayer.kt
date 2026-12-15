package com.example.keyboard.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class KeyClickKind {
  STANDARD,
  MODIFIER,
}

class KeyClickSoundPlayer private constructor(context: Context) {

  private val appContext = context.applicationContext
  private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

  @Volatile private var soundPool: SoundPool? = null
  @Volatile private var standardSoundId: Int = 0
  @Volatile private var modifierSoundId: Int = 0
  @Volatile private var standardLoaded: Boolean = false
  @Volatile private var modifierLoaded: Boolean = false
  @Volatile private var lastPlayedMs: Long = 0L

  init {
    runCatching {
      val attrs =
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()
      val pool =
        SoundPool.Builder()
          .setMaxStreams(4)
          .setAudioAttributes(attrs)
          .build()

      pool.setOnLoadCompleteListener { _, sampleId, status ->
        if (status == 0) {
          if (sampleId == standardSoundId) standardLoaded = true
          if (sampleId == modifierSoundId) modifierLoaded = true
        }
      }

      val dir = File(appContext.cacheDir, "glidekey_sfx").apply { mkdirs() }
      val standardFile = File(dir, "ios_tap_standard_v1.wav")
      val modifierFile = File(dir, "ios_tap_modifier_v1.wav")

      ensureWavFile(standardFile, KeyClickWavSynth.generateStandardClickPcm())
      ensureWavFile(modifierFile, KeyClickWavSynth.generateModifierClickPcm())

      soundPool = pool
      standardSoundId = pool.load(standardFile.absolutePath, 1)
      modifierSoundId = pool.load(modifierFile.absolutePath, 1)
    }
  }

  fun play(
    kind: KeyClickKind = KeyClickKind.STANDARD,
    volume: Float = 0.45f,
    isRepeat: Boolean = false,
  ) {
    val pool = soundPool ?: return
    val ringer = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
    if (ringer != AudioManager.RINGER_MODE_NORMAL) return

    val now = android.os.SystemClock.uptimeMillis()
    val minGapMs = if (isRepeat) 52L else 24L
    if (now - lastPlayedMs < minGapMs) return
    lastPlayedMs = now

    val sampleId =
      when (kind) {
        KeyClickKind.STANDARD -> if (standardLoaded) standardSoundId else 0
        KeyClickKind.MODIFIER -> if (modifierLoaded) modifierSoundId else 0
      }
    if (sampleId == 0) return

    // Cap gain conservatively so clicks feel soft and crisp like iOS, never loud or harsh.
    val clampedVol = (volume.coerceIn(0.1f, 1f) * 0.42f * (if (isRepeat) 0.72f else 1f)).coerceIn(0.03f, 0.45f)
    pool.play(sampleId, clampedVol, clampedVol, 1, 0, 1f)
  }

  private fun ensureWavFile(target: File, pcm16: ShortArray) {
    if (target.exists() && target.length() == 44L + pcm16.size * 2L) return
    val header = buildWavHeader(pcmBytes = pcm16.size * 2, sampleRate = KeyClickWavSynth.SAMPLE_RATE)
    val pcmBytes = ByteBuffer.allocate(pcm16.size * 2).order(ByteOrder.LITTLE_ENDIAN)
    pcm16.forEach { pcmBytes.putShort(it) }
    FileOutputStream(target).use { out ->
      out.write(header)
      out.write(pcmBytes.array())
    }
  }

  private fun buildWavHeader(pcmBytes: Int, sampleRate: Int): ByteArray {
    val totalDataLen = pcmBytes + 36
    val byteRate = sampleRate * 2
    return ByteBuffer.allocate(44)
      .order(ByteOrder.LITTLE_ENDIAN)
      .apply {
        put("RIFF".toByteArray(Charsets.US_ASCII))
        putInt(totalDataLen)
        put("WAVE".toByteArray(Charsets.US_ASCII))
        put("fmt ".toByteArray(Charsets.US_ASCII))
        putInt(16) // PCM chunk size
        putShort(1) // PCM format
        putShort(1) // Mono
        putInt(sampleRate)
        putInt(byteRate)
        putShort(2) // Block align
        putShort(16) // Bits per sample
        put("data".toByteArray(Charsets.US_ASCII))
        putInt(pcmBytes)
      }
      .array()
  }

  companion object {
    @Volatile private var instance: KeyClickSoundPlayer? = null

    fun getInstance(context: Context): KeyClickSoundPlayer {
      return instance
        ?: synchronized(this) {
          instance ?: KeyClickSoundPlayer(context).also { instance = it }
        }
    }
  }
}

object KeyClickWavSynth {
  const val SAMPLE_RATE = 44100

  fun generateStandardClickPcm(): ShortArray {
    val durationMs = 14
    val count = (SAMPLE_RATE * durationMs) / 1000
    val out = ShortArray(count)
    val attackSec = 0.00045
    val mainTauSec = 0.0021
    val transientTauSec = 0.00075

    for (i in 0 until count) {
      val t = i.toDouble() / SAMPLE_RATE
      val attack = if (t < attackSec) 0.5 * (1.0 - kotlin.math.cos(PI * t / attackSec)) else 1.0
      val mainEnv = exp(-t / mainTauSec)
      val transEnv = exp(-t / transientTauSec)

      // Soft matte polymer thock (~480Hz body + ~1320Hz wood/matte partial + ultra-brief 2250Hz micro-tap)
      val body = 0.56 * sin(2.0 * PI * 480.0 * t)
      val tap = 0.30 * sin(2.0 * PI * 1320.0 * t + 0.3)
      val transient = 0.14 * sin(2.0 * PI * 2250.0 * t) * transEnv

      val sample = ((body + tap) * mainEnv + transient) * attack * 0.40
      out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
    }
    return out
  }

  fun generateModifierClickPcm(): ShortArray {
    val durationMs = 16
    val count = (SAMPLE_RATE * durationMs) / 1000
    val out = ShortArray(count)
    val attackSec = 0.00055
    val mainTauSec = 0.0026
    val transientTauSec = 0.00085

    for (i in 0 until count) {
      val t = i.toDouble() / SAMPLE_RATE
      val attack = if (t < attackSec) 0.5 * (1.0 - kotlin.math.cos(PI * t / attackSec)) else 1.0
      val mainEnv = exp(-t / mainTauSec)
      val transEnv = exp(-t / transientTauSec)

      // Slightly deeper iOS modifier / spacebar tock (~320Hz body + ~900Hz tap)
      val body = 0.66 * sin(2.0 * PI * 320.0 * t)
      val tap = 0.24 * sin(2.0 * PI * 900.0 * t + 0.25)
      val transient = 0.10 * sin(2.0 * PI * 1650.0 * t) * transEnv

      val sample = ((body + tap) * mainEnv + transient) * attack * 0.38
      out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
    }
    return out
  }
}
