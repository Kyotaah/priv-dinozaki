package com.kyotaah.dinozaki.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.SystemClock
import android.view.Display
import androidx.core.content.ContextCompat
import com.kyotaah.dinozaki.core.IslandBus
import com.kyotaah.dinozaki.data.SettingsRepo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow

/**
 * Beats and spectrum from the sound that is actually playing, so every song works — no catalogue lookup.
 * It listens to the output mix with the platform Visualizer (needs the microphone-class permission the system
 * asks for it; nothing is recorded or stored, only the level of eight frequency bands is kept).
 */
internal object LiveBeat {
    const val BANDS = 8
    private val running = MutableStateFlow(false)
    val active = running.asStateFlow()

    /** Smoothed 0..1 level of each band, low to high. Written from the capture thread, read while drawing. */
    val bands = FloatArray(BANDS)
    @Volatile private var overall = 0f
    @Volatile private var lastBeatAt = 0L
    @Volatile private var beatPower = 0f

    private var visualizer: Visualizer? = null
    private val peaks = FloatArray(BANDS) { 1f }
    private var bassMean = 0f
    private var prevBass = 0f

    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** 1 right on a beat, then melting away; 0 when nothing is playing. */
    fun pulse(now: Long = SystemClock.uptimeMillis()): Float {
        val t = now - lastBeatAt
        if (lastBeatAt == 0L || t < 0) return 0f
        val attack = (t / 35f).coerceIn(0f, 1f)
        return beatPower * attack * exp(-t / 170f)
    }

    fun level(): Float = overall

    suspend fun monitor(context: Context) {
        val wanted = combine(SettingsRepo.state, IslandBus.powerSave) { settings, saving ->
            val effective = settings.forPowerSave(saving)
            settings.liveAudioBeats && (effective.liveEqualizer || effective.glowBooster || effective.glowPulse)
        }
        val shown = combine(IslandBus.overlayVisible, IslandBus.screenOn, IslandBus.displayState, IslandBus.keyguard) {
            overlay, screen, display, keyguard -> overlay && screen && display != Display.STATE_OFF && !keyguard
        }
        val playing = combine(IslandBus.media, running) { media, _ -> media?.playing == true && media.loading.not() }
        combine(wanted, shown, playing) { a, b, c -> a && b && c }.distinctUntilChanged().collectLatest { on ->
            if (on && hasPermission(context)) start() else stop()
        }
    }

    private fun start() {
        if (visualizer != null) return
        try {
            val v = Visualizer(0)
            v.enabled = false
            v.captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
            v.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(visualizer: Visualizer?, waveform: ByteArray?, samplingRate: Int) = Unit
                override fun onFftDataCapture(visualizer: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                    if (fft != null) analyse(fft, samplingRate)
                }
            }, Visualizer.getMaxCaptureRate(), false, true)
            v.enabled = true
            visualizer = v
            running.value = true
        } catch (_: Throwable) {
            // Some devices refuse the output mix: the bars simply keep their usual animation.
            stop()
        }
    }

    private fun stop() {
        runCatching { visualizer?.enabled = false; visualizer?.release() }
        visualizer = null
        running.value = false
        bands.fill(0f)
        overall = 0f
        lastBeatAt = 0L
    }

    private val edgesHz = floatArrayOf(40f, 80f, 150f, 300f, 600f, 1200f, 2500f, 5000f, 12000f)

    private fun analyse(fft: ByteArray, samplingRateMilliHz: Int) {
        val n = fft.size
        val binHz = samplingRateMilliHz / 1000f / n
        if (binHz <= 0f) return
        val sums = FloatArray(BANDS)
        for (k in 1 until n / 2) {
            val re = fft[2 * k].toInt().toFloat()
            val im = fft[2 * k + 1].toInt().toFloat()
            val hz = k * binHz
            if (hz < edgesHz.first() || hz >= edgesHz.last()) continue
            var b = 0
            while (b < BANDS - 1 && hz >= edgesHz[b + 1]) b++
            sums[b] += hypot(re, im)
        }
        var total = 0f
        for (b in 0 until BANDS) {
            // A slowly falling per-band peak keeps quiet and loud songs on the same scale.
            peaks[b] = maxOf(sums[b], peaks[b] * 0.995f, 8f)
            val level = (sums[b] / peaks[b]).pow(1.4f).coerceIn(0f, 1f)
            // Instant attack, quick release.
            bands[b] = if (level > bands[b]) level else bands[b] + (level - bands[b]) * 0.35f
            total += bands[b]
        }
        overall = total / BANDS
        // Beat = the low end jumping clearly above its recent average, with a short refractory period.
        val bass = (sums[0] + sums[1] + sums[2] * 0.6f)
        val now = SystemClock.uptimeMillis()
        val jump = bass > bassMean * 1.38f + 18f && bass > prevBass * 1.08f
        if (jump && now - lastBeatAt > 230L) {
            lastBeatAt = now
            beatPower = (0.55f + 0.45f * ((bass / (bassMean + 1f) - 1.3f) / 1.2f)).coerceIn(0.55f, 1f)
        }
        bassMean += (bass - bassMean) * 0.08f
        prevBass = bass
    }
}
