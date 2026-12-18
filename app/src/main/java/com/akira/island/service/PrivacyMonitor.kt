package com.akira.island.service

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.ui.graphics.Color
import com.akira.island.core.IslandBus
import com.akira.island.core.Notice
import com.akira.island.core.NoticeStyle
import com.akira.island.core.tr
import com.akira.island.data.SettingsRepo

/** What another app is using right now. Android only lets us see the camera and microphone, not location. */
data class PrivacyUse(val camera: Boolean, val microphone: Boolean, val app: String?) {
    val active get() = camera || microphone
    val label: String get() = when {
        camera && microphone -> tr("Камера и микрофон", "Camera & microphone")
        camera -> tr("Камера", "Camera")
        else -> tr("Микрофон", "Microphone")
    }
    /** Green for the camera, orange for the microphone: the same colours iOS uses for its indicators. */
    val tint: Color get() = if (camera) PRIVACY_GREEN else PRIVACY_ORANGE

    companion object {
        val PRIVACY_GREEN = Color(0xFF30D158)
        val PRIVACY_ORANGE = Color(0xFFFF9F0A)
    }
}

/**
 * Watches the camera and the microphone through public callbacks only (no extra permissions): any camera
 * another app opens, and any recording that is not silenced. The app name is the foreground app at that
 * moment, which is who the camera or microphone belongs to nearly every time.
 */
class PrivacyMonitor(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val cameras = HashSet<String>()
    private val startedAt = SystemClock.elapsedRealtime()
    private var mic = false
    private var lastNotified: PrivacyUse? = null
    private var camera: CameraManager? = null
    private var audio: AudioManager? = null

    private val cameraCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraUnavailable(cameraId: String) { main.post { cameras += cameraId; publish() } }
        override fun onCameraAvailable(cameraId: String) { main.post { cameras -= cameraId; publish() } }
    }

    private val micCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>) {
            mic = configs.any { !(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && it.isClientSilenced) }
            publish()
        }
    }

    fun start() {
        camera = context.getSystemService(CameraManager::class.java)
        audio = context.getSystemService(AudioManager::class.java)
        runCatching { camera?.registerAvailabilityCallback(cameraCallback, main) }
        runCatching { audio?.registerAudioRecordingCallback(micCallback, main) }
    }

    fun stop() {
        runCatching { camera?.unregisterAvailabilityCallback(cameraCallback) }
        runCatching { audio?.unregisterAudioRecordingCallback(micCallback) }
        main.removeCallbacks(clear)
        IslandBus.privacy.value = null
    }

    private val clear = Runnable {
        IslandBus.privacy.value = null
        lastNotified = null
    }

    private fun publish() {
        val s = SettingsRepo.current
        // The flashlight holds the camera too, and that is us: it is not another app watching.
        val cameraBusy = cameras.isNotEmpty() && !IslandBus.torch.value.on
        if (!s.enabled || !s.privacyIndicators) {
            main.removeCallbacks(clear)
            IslandBus.privacy.value = null
            lastNotified = null
            return
        }
        if (!cameraBusy && !mic) {
            // Cameras flap while an app switches lenses: hold the dot briefly so it never flickers.
            if (IslandBus.privacy.value != null) main.postDelayed(clear, 1_500L)
            return
        }
        main.removeCallbacks(clear)
        val previous = IslandBus.privacy.value
        val use = PrivacyUse(cameraBusy, mic, previous?.app ?: appLabel(IslandBus.foregroundPackage.value))
        IslandBus.privacy.value = use
        // One cue when a new kind of use starts, never on the initial baseline right after start-up.
        val isNew = lastNotified == null || (use.camera && !lastNotified!!.camera) || (use.microphone && !lastNotified!!.microphone)
        lastNotified = use
        if (isNew && SystemClock.elapsedRealtime() - startedAt > 3_000) {
            IslandBus.post(
                Notice(
                    title = use.app ?: use.label,
                    state = if (use.app != null) use.label else tr("Используется", "In use"),
                    icon = if (use.camera) Icons.Rounded.Videocam else Icons.Rounded.Mic,
                    tint = use.tint,
                    style = NoticeStyle.WIDE,
                ),
            )
        }
    }

    private fun appLabel(pkg: String?): String? {
        if (pkg == null || pkg == context.packageName) return null
        return runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrNull()
    }
}
