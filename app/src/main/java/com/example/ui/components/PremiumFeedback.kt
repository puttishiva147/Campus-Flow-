package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.PI
import kotlin.math.sin

enum class ChimeType {
    INTRO, SUCCESS, CLICK
}

enum class HapticImpact {
    LIGHT,   // Taps, toggles, selections, tab switches (8ms / TICK)
    MEDIUM,  // Card clicks, button taps, list selections (15ms / CLICK)
    HEAVY    // Primary CTA, FAB press, modals, long-press, delete (25ms / HEAVY_CLICK)
}

enum class HapticNotification {
    SUCCESS, // Task finished, sync complete, scan saved (Double pulse)
    WARNING, // Limit reached, caution prompt (Triple light pulse)
    ERROR    // Action failed, error state (Triple pulse)
}

object AppleHapticFeedback {

    fun impact(context: Context, impact: HapticImpact = HapticImpact.LIGHT) {
        try {
            val vibrator = getVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val effectId = when (impact) {
                    HapticImpact.LIGHT -> VibrationEffect.EFFECT_TICK
                    HapticImpact.MEDIUM -> VibrationEffect.EFFECT_CLICK
                    HapticImpact.HEAVY -> VibrationEffect.EFFECT_HEAVY_CLICK
                }
                vibrator.vibrate(VibrationEffect.createPredefined(effectId))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val durationMs = when (impact) {
                    HapticImpact.LIGHT -> 8L
                    HapticImpact.MEDIUM -> 15L
                    HapticImpact.HEAVY -> 25L
                }
                val amplitude = when (impact) {
                    HapticImpact.LIGHT -> 80
                    HapticImpact.MEDIUM -> 160
                    HapticImpact.HEAVY -> 255
                }
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                @Suppress("DEPRECATION")
                val durationMs = when (impact) {
                    HapticImpact.LIGHT -> 8L
                    HapticImpact.MEDIUM -> 15L
                    HapticImpact.HEAVY -> 25L
                }
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (e: Exception) {
            // Quiet, safe fallback
        }
    }

    fun notification(context: Context, notification: HapticNotification) {
        try {
            val vibrator = getVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val pattern = when (notification) {
                    HapticNotification.SUCCESS -> longArrayOf(0, 12, 40, 18)
                    HapticNotification.WARNING -> longArrayOf(0, 15, 30, 15)
                    HapticNotification.ERROR -> longArrayOf(0, 20, 30, 20, 30, 20)
                }
                val amplitudes = when (notification) {
                    HapticNotification.SUCCESS -> intArrayOf(0, 100, 0, 220)
                    HapticNotification.WARNING -> intArrayOf(0, 120, 0, 180)
                    HapticNotification.ERROR -> intArrayOf(0, 200, 0, 200, 0, 200)
                }
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                val pattern = when (notification) {
                    HapticNotification.SUCCESS -> longArrayOf(0, 12, 40, 18)
                    HapticNotification.WARNING -> longArrayOf(0, 15, 30, 15)
                    HapticNotification.ERROR -> longArrayOf(0, 20, 30, 20, 30, 20)
                }
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        } catch (e: Exception) {
            // Quiet fallback
        }
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}

object PremiumFeedback {

    // Safely triggers a short, elegant custom-tailored haptic pulse
    fun triggerHaptic(context: Context, durationMs: Long = 18) {
        AppleHapticFeedback.impact(context, if (durationMs <= 10) HapticImpact.LIGHT else if (durationMs <= 20) HapticImpact.MEDIUM else HapticImpact.HEAVY)
    }

    // Synthesizes a high-fidelity pure sine-wave tone with smooth exponential decay on-the-fly
    // Absolutely respects the device's ringer mode (silent/vibrate check)
    fun playChime(context: Context, type: ChimeType) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            return // Strict respect for silent mode
        }

        Thread {
            try {
                val sampleRate = 44100
                val durationSec = when (type) {
                    ChimeType.INTRO -> 0.8
                    ChimeType.SUCCESS -> 0.3
                    ChimeType.CLICK -> 0.08
                }
                val numSamples = (sampleRate * durationSec).toInt()
                val buffer = FloatArray(numSamples)

                when (type) {
                    ChimeType.INTRO -> {
                        // High-tech luxury ascending chord (C5 [523.25Hz], E5 [659.25Hz], G5 [783.99Hz])
                        for (i in 0 until numSamples) {
                            val t = i.toFloat() / sampleRate
                            val envelope = kotlin.math.exp(-3.5f * t)
                            val tone1 = sin(2.0 * PI * 523.25 * t)
                            val tone2 = if (t > 0.08) sin(2.0 * PI * 659.25 * (t - 0.08)) else 0.0
                            val tone3 = if (t > 0.16) sin(2.0 * PI * 783.99 * (t - 0.16)) else 0.0
                            buffer[i] = ((tone1 * 0.35 + tone2 * 0.35 + tone3 * 0.3) * envelope).toFloat()
                        }
                    }
                    ChimeType.SUCCESS -> {
                        // High-end positive chime (E6 [1318.51Hz] quickly transitioning to G6 [1567.98Hz])
                        for (i in 0 until numSamples) {
                            val t = i.toFloat() / sampleRate
                            val envelope = kotlin.math.exp(-6.0f * t)
                            val tone = if (t < 0.08) {
                                sin(2.0 * PI * 1318.51 * t)
                            } else {
                                sin(2.0 * PI * 1567.98 * (t - 0.08))
                            }
                            buffer[i] = (tone * 0.45f * envelope).toFloat()
                        }
                    }
                    ChimeType.CLICK -> {
                        // Micro round pop sound (880.0Hz high clean tap)
                        for (i in 0 until numSamples) {
                            val t = i.toFloat() / sampleRate
                            val envelope = kotlin.math.exp(-40.0f * t)
                            val tone = sin(2.0 * PI * 880.0 * t)
                            buffer[i] = (tone * 0.25f * envelope).toFloat()
                        }
                    }
                }

                // Convert float buffer to 16-bit PCM shorts
                val shortBuffer = ShortArray(numSamples)
                for (i in 0 until numSamples) {
                    val sample = (buffer[i] * 32767).toInt().coerceIn(-32768, 32767)
                    shortBuffer[i] = sample.toShort()
                }

                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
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
                    .setBufferSizeInBytes(shortBuffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack.write(shortBuffer, 0, shortBuffer.size)
                audioTrack.play()

                // Wait for playback completion, then stop and clean up
                Thread.sleep((durationSec * 1000).toLong() + 50)
                audioTrack.stop()
                audioTrack.release()
            } catch (e: Exception) {
                // Quiet, safe fallback
            }
        }.start()
    }
}
