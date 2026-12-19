package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.model.WeaponType
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural low-latency PCM audio synthesizer producing crisp, distinct gunshots,
 * metallic headshots, reloads, footsteps, loot chimes, and Victory Royale fanfare
 * with zero external audio assets required.
 */
class GunSoundEngine {
    private val sampleRate = 22050
    private val executor = Executors.newFixedThreadPool(4)
    private val cache = HashMap<String, ShortArray>()

    @Volatile
    var enabled: Boolean = true

    init {
        WeaponType.entries.forEach { weapon ->
            cache["shot_${weapon.name}"] = synthesizeShot(weapon)
        }
        cache["hit"] = synthesizeHitmarker(false)
        cache["headshot"] = synthesizeHitmarker(true)
        cache["reload"] = synthesizeReload()
        cache["loot"] = synthesizeChime(520f, 880f, 0.14f)
        cache["heal"] = synthesizeChime(440f, 660f, 0.25f)
        cache["chute"] = synthesizeChuteOpen()
        cache["shield"] = synthesizeShieldDeploy()
        cache["victory"] = synthesizeVictoryFanfare()
        cache["defeat"] = synthesizeDefeatTone()
    }

    fun playShot(weapon: WeaponType, volumeScale: Float = 1f) {
        if (!enabled) return
        val pcm = cache["shot_${weapon.name}"] ?: return
        playAsync(pcm, volumeScale)
    }

    fun playHit(headshot: Boolean) {
        if (!enabled) return
        val pcm = cache[if (headshot) "headshot" else "hit"] ?: return
        playAsync(pcm, if (headshot) 0.95f else 0.72f)
    }

    fun playReload() {
        if (!enabled) return
        cache["reload"]?.let { playAsync(it, 0.65f) }
    }

    fun playLoot() {
        if (!enabled) return
        cache["loot"]?.let { playAsync(it, 0.55f) }
    }

    fun playHeal() {
        if (!enabled) return
        cache["heal"]?.let { playAsync(it, 0.65f) }
    }

    fun playChuteOpen() {
        if (!enabled) return
        cache["chute"]?.let { playAsync(it, 0.8f) }
    }

    fun playShieldDeploy() {
        if (!enabled) return
        cache["shield"]?.let { playAsync(it, 0.75f) }
    }

    fun playVictory() {
        if (!enabled) return
        cache["victory"]?.let { playAsync(it, 0.9f) }
    }

    fun playDefeat() {
        if (!enabled) return
        cache["defeat"]?.let { playAsync(it, 0.75f) }
    }

    fun release() {
        executor.shutdownNow()
    }

    private fun playAsync(pcm: ShortArray, volume: Float) {
        val clamped = volume.coerceIn(0.05f, 1.0f)
        try {
            executor.execute {
                var track: AudioTrack? = null
                try {
                    val byteLen = pcm.size * 2
                    track = AudioTrack.Builder()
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
                        .setBufferSizeInBytes(byteLen.coerceAtLeast(2048))
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                    track.setVolume(clamped)
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    val sleepMs = (pcm.size * 1000L / sampleRate) + 35L
                    Thread.sleep(sleepMs)
                } catch (_: Throwable) {
                    // Ignore transient audio focus or shutdown errors
                } finally {
                    try {
                        track?.stop()
                        track?.release()
                    } catch (_: Throwable) {
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun synthesizeShot(weapon: WeaponType): ShortArray {
        val rng = Random(weapon.ordinal * 997 + 17)
        val durationSec = when (weapon) {
            WeaponType.AWM -> 0.44f
            WeaponType.M1887 -> 0.34f
            WeaponType.AK47 -> 0.21f
            WeaponType.M4A1 -> 0.16f
            WeaponType.MP40 -> 0.10f
        }
        val len = (sampleRate * durationSec).toInt()
        val out = ShortArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            lp += (noise - lp) * when (weapon) {
                WeaponType.AWM -> 0.25f
                WeaponType.M1887 -> 0.32f
                WeaponType.AK47 -> 0.38f
                WeaponType.M4A1 -> 0.50f
                WeaponType.MP40 -> 0.60f
            }
            val s = when (weapon) {
                WeaponType.AK47 -> {
                    val body = sin(2.0 * PI * (125.0 * exp(-t * 14.0) + 52.0) * t).toFloat() * exp(-t * 17f)
                    val crack = noise * exp(-t * 38f) * 0.75f + lp * exp(-t * 14f) * 0.6f
                    body * 0.72f + crack
                }
                WeaponType.M4A1 -> {
                    val body = sin(2.0 * PI * (190.0 * exp(-t * 22.0) + 70.0) * t).toFloat() * exp(-t * 24f)
                    val crack = noise * exp(-t * 48f) * 0.72f + lp * exp(-t * 18f) * 0.42f
                    body * 0.55f + crack
                }
                WeaponType.AWM -> {
                    val boom = sin(2.0 * PI * (95.0 * exp(-t * 8.0) + 38.0) * t).toFloat() * exp(-t * 7.5f)
                    val supersonic = noise * exp(-t * 22f) * 0.9f + lp * exp(-t * 6.5f) * 0.7f
                    val tail = sin(2.0 * PI * 320.0 * t).toFloat() * exp(-t * 11f) * 0.14f
                    boom * 0.85f + supersonic + tail
                }
                WeaponType.MP40 -> {
                    val pop = sin(2.0 * PI * (240.0 * exp(-t * 32.0) + 90.0) * t).toFloat() * exp(-t * 32f)
                    val snap = noise * exp(-t * 60f) * 0.68f
                    pop * 0.5f + snap
                }
                WeaponType.M1887 -> {
                    val thump = sin(2.0 * PI * (82.0 * exp(-t * 11.0) + 34.0) * t).toFloat() * exp(-t * 9.5f)
                    val blast = (noise * 0.7f + lp * 0.9f) * exp(-t * 12f)
                    thump * 0.9f + blast * 0.85f
                }
            }
            val clipped = (s * 0.82f).coerceIn(-0.98f, 0.98f)
            out[i] = (clipped * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeHitmarker(headshot: Boolean): ShortArray {
        val dur = if (headshot) 0.18f else 0.055f
        val len = (sampleRate * dur).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val s = if (headshot) {
                (sin(2.0 * PI * 1480.0 * t).toFloat() * 0.6f +
                    sin(2.0 * PI * 2210.0 * t).toFloat() * 0.4f) * exp(-t * 22f)
            } else {
                sin(2.0 * PI * 980.0 * t).toFloat() * exp(-t * 65f) * 0.8f
            }
            out[i] = (s.coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeReload(): ShortArray {
        val dur = 0.30f
        val len = (sampleRate * dur).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val click1 = if (t < 0.06f) sin(2.0 * PI * 640.0 * t).toFloat() * exp(-t * 90f) else 0f
            val click2 = if (t > 0.14f) {
                val dt = t - 0.14f
                sin(2.0 * PI * 1120.0 * dt).toFloat() * exp(-dt * 85f)
            } else 0f
            val s = (click1 + click2) * 0.7f
            out[i] = (s.coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeChime(fStart: Float, fEnd: Float, dur: Float): ShortArray {
        val len = (sampleRate * dur).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val p = i.toFloat() / len
            val t = i.toFloat() / sampleRate
            val freq = fStart + (fEnd - fStart) * p
            val env = sin(PI * p).toFloat()
            val s = sin(2.0 * PI * freq * t).toFloat() * env * 0.55f
            out[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeChuteOpen(): ShortArray {
        val rng = Random(42)
        val dur = 0.38f
        val len = (sampleRate * dur).toInt()
        val out = ShortArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / len
            val noise = rng.nextFloat() * 2f - 1f
            lp += (noise - lp) * 0.18f
            val env = sin(PI * p).toFloat() * (1f - p * 0.5f)
            val thump = sin(2.0 * PI * 75.0 * t).toFloat() * exp(-t * 14f) * 0.5f
            val s = (lp * env * 0.85f + thump).coerceIn(-0.95f, 0.95f)
            out[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeShieldDeploy(): ShortArray {
        val dur = 0.28f
        val len = (sampleRate * dur).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val freq = 220f + 520f * (t / dur)
            val s = (sin(2.0 * PI * freq * t).toFloat() * 0.45f +
                sin(2.0 * PI * freq * 1.5 * t).toFloat() * 0.25f) * exp(-t * 6f)
            out[i] = (s.coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeVictoryFanfare(): ShortArray {
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f)
        val segLen = (sampleRate * 0.16f).toInt()
        val total = segLen * notes.size + (sampleRate * 0.45f).toInt()
        val out = ShortArray(total)
        notes.forEachIndexed { idx, freq ->
            val start = idx * segLen
            val dur = if (idx == notes.lastIndex) (total - start) else (segLen + 2000).coerceAtMost(total - start)
            for (j in 0 until dur) {
                val t = j.toFloat() / sampleRate
                val env = exp(-t * if (idx == notes.lastIndex) 3.2f else 6.0f)
                val s = (sin(2.0 * PI * freq * t).toFloat() * 0.55f +
                    sin(2.0 * PI * freq * 2.0 * t).toFloat() * 0.18f) * env
                val pos = start + j
                val mixed = (out[pos].toFloat() / Short.MAX_VALUE + s * 0.7f).coerceIn(-0.95f, 0.95f)
                out[pos] = (mixed * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return out
    }

    private fun synthesizeDefeatTone(): ShortArray {
        val dur = 0.55f
        val len = (sampleRate * dur).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val freq = 260f - 125f * (t / dur)
            val s = sin(2.0 * PI * freq * t).toFloat() * exp(-t * 3.8f) * 0.55f
            out[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
