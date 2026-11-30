package com.droid.whaly.ghost

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.sin

/**
 * Ultrasonic prank tone.
 *
 * A phone speaker rolls off hard above 20 kHz, but most units still put usable energy at
 * 17-19 kHz. That band is inaudible to most adults and clearly audible to children and
 * teenagers, which is the whole trick. No identity, no radio, no pairing — the sound is
 * the entire payload.
 *
 * The tone is windowed at the block edges so the start and stop do not click.
 */
object UltrasonicTroll {

    enum class Mode(val label: String, val low: Double, val high: Double, val pulse: Boolean) {
        STEADY("17.7 kHz", 17700.0, 17700.0, false),
        SWEEP("17-20 kHz sweep", 17000.0, 20000.0, false),
        PULSE("17.7 kHz pulse", 17700.0, 17700.0, true),
    }

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()
    private val _mode = MutableStateFlow(Mode.STEADY)
    val mode: StateFlow<Mode> = _mode.asStateFlow()
    private val _status = MutableStateFlow("Idle")
    val status: StateFlow<String> = _status.asStateFlow()

    private val active = AtomicBoolean(false)
    private var worker: Thread? = null

    private const val RATE = 48000
    private const val BLOCK = 960

    fun stop() {
        active.set(false)
        worker?.interrupt()
        worker = null
        _running.value = false
        _status.value = "Stopped"
    }

    fun start(mode: Mode) {
        if (!active.compareAndSet(false, true)) return
        _mode.value = mode
        val min = AudioTrack.getMinBufferSize(
            RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(maxOf(min, BLOCK * 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull()
        if (track == null) {
            active.set(false)
            _status.value = "No audio output"
            return
        }

        _running.value = true
        _status.value = "${mode.label} running"

        worker = Thread({
            try {
                track.play()
                val buffer = ShortArray(BLOCK)
                var phase = 0.0
                var pulsePhase = 0.0
                while (active.get()) {
                    for (index in 0 until BLOCK) {
                        val frequency = when {
                            mode.low == mode.high -> mode.low
                            else -> {
                                // 4-second triangle sweep across the band.
                                val t = ((pulsePhase % 4.0) / 4.0)
                                val triangle = if (t < 0.5) t * 2 else 2 - t * 2
                                mode.low + (mode.high - mode.low) * triangle
                            }
                        }
                        phase += 2.0 * PI * frequency / RATE
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                        pulsePhase += 1.0 / RATE
                        val gate = if (mode.pulse) {
                            val cycle = pulsePhase % 1.0
                            if (cycle < 0.35) 1.0 else 0.0
                        } else {
                            1.0
                        }
                        // 5 ms raised-cosine window at each block edge.
                        val edge = 0.005 * RATE
                        val window = when {
                            index < edge -> 0.5 - 0.5 * kotlin.math.cos(PI * index / edge)
                            index > BLOCK - edge -> 0.5 - 0.5 * kotlin.math.cos(PI * (BLOCK - index) / edge)
                            else -> 1.0
                        }
                        val sample = sin(phase) * 0.55 * gate * window
                        buffer[index] = (sample * 32767.0).toInt().toShort()
                    }
                    val written = runCatching { track.write(buffer, 0, BLOCK) }.getOrDefault(-1)
                    if (written < 0) break
                }
            } catch (_: Exception) {
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
                active.set(false)
                _running.value = false
                if (_status.value != "Stopped") _status.value = "Finished"
            }
        }, "whaly-ultrasonic-troll").apply { isDaemon = true; start() }
    }
}
