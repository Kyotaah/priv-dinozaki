package com.kyotaah.dinozaki.service

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioDeviceInfo
import android.media.AudioRecordingConfiguration
import android.content.Intent
import android.location.GnssStatus
import android.location.LocationManager
import android.Manifest
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.ui.graphics.Color
import com.kyotaah.dinozaki.core.IslandBus
import com.kyotaah.dinozaki.core.Notice
import com.kyotaah.dinozaki.core.NoticeStyle
import com.kyotaah.dinozaki.core.tr
import com.kyotaah.dinozaki.data.SettingsRepo

/**
 * What other apps are using right now. Camera and microphone come from public system callbacks; the GPS engine
 * (optional, needs the location permission) shows when any app is getting a satellite fix.
 * Each kind remembers which app started it, and the microphone also says what it is being used for.
 */
data class PrivacyUse(
    val camera: Boolean,
    val microphone: Boolean,
    val app: String?,
    val location: Boolean = false,
    val cameraApp: String? = null,
    val micApp: String? = null,
    /** "Voice call", "Voice recognition" … and the headset in use, when the system tells us */
    val micDetail: String? = null,
    val since: Long = 0L,
) {
    val active get() = camera || microphone || location
    val label: String get() = listOfNotNull(
        tr("Камера", "Camera").takeIf { camera },
        tr("Микрофон", "Microphone").takeIf { microphone },
        tr("Геолокация", "Location").takeIf { location },
    ).joinToString(" · ")
    /** Green for the camera, orange for the microphone, blue for location: all in use at once show side by side. */
    val tint: Color get() = when { camera -> PRIVACY_GREEN; microphone -> PRIVACY_ORANGE; else -> PRIVACY_BLUE }
    val tints: List<Color> get() = listOfNotNull(
        PRIVACY_GREEN.takeIf { camera }, PRIVACY_ORANGE.takeIf { microphone }, PRIVACY_BLUE.takeIf { location },
    )

    companion object {
        val PRIVACY_GREEN = Color(0xFF30D158)
        val PRIVACY_ORANGE = Color(0xFFFF9F0A)
        val PRIVACY_BLUE = Color(0xFF0A84FF)
    }
}

/** One finished use, kept so you can look back at what touched the camera or microphone and for how long. */
data class PrivacyEntry(val kind: String, val app: String?, val startedAt: Long, val durationMs: Long, val detail: String?)

object PrivacyLog {
    private const val FILE = "privacy_log"
    private const val MAX = 40

    fun read(context: Context): List<PrivacyEntry> = runCatching {
        val arr = JSONArray(context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("entries", "[]"))
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PrivacyEntry(o.getString("k"), o.optString("a").ifBlank { null }, o.getLong("s"), o.getLong("d"), o.optString("x").ifBlank { null })
        }
    }.getOrDefault(emptyList())

    fun add(context: Context, entry: PrivacyEntry) {
        if (entry.durationMs < 800) return
        val all = (listOf(entry) + read(context)).take(MAX)
        val arr = JSONArray()
        all.forEach { arr.put(JSONObject().put("k", it.kind).put("a", it.app ?: "").put("s", it.startedAt).put("d", it.durationMs).put("x", it.detail ?: "")) }
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("entries", arr.toString()).apply()
    }

    fun clear(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().clear().apply()
}

class PrivacyMonitor(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val cameras = HashSet<String>()
    private val systemCameras = HashSet<String>()
    private val keyguard by lazy { context.getSystemService(android.app.KeyguardManager::class.java) }
    private val startedAt = SystemClock.elapsedRealtime()
    private var mic = false
    private var gps = false
    private var micDetail: String? = null
    private var lastNotified: PrivacyUse? = null
    private var camera: CameraManager? = null
    private var audio: AudioManager? = null
    private var location: LocationManager? = null

    // Who started each use, and when: locked in at the start so a later app switch never renames it.
    private var cameraApp: String? = null
    private var micApp: String? = null
    private var cameraSince = 0L
    private var micSince = 0L
    private var gpsSince = 0L
    private val ignored: Set<String> by lazy {
        val home = context.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        setOfNotNull(context.packageName, home, "com.android.systemui", "android")
    }

    private val cameraCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraUnavailable(cameraId: String) {
            main.post {
                cameras += cameraId
                // Face unlock and the lock screen open the camera too. That is the system, not an app watching you:
                // remember that this open belongs to it and keep it out of the indicator until it closes.
                if (systemUsingCamera()) systemCameras += cameraId
                publish()
            }
        }
        override fun onCameraAvailable(cameraId: String) { main.post { cameras -= cameraId; systemCameras -= cameraId; publish() } }
    }

    private val micCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>) {
            // Not silenced, and not the always-on hotword listener ("Ok Google") that every phone runs.
            val real = configs.filter {
                !(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && it.isClientSilenced) && it.clientAudioSource != HOTWORD_SOURCE
            }
            mic = real.isNotEmpty()
            micDetail = real.firstOrNull()?.let { describeMic(it) }
            publish()
        }
    }

    private val gnssCallback = object : GnssStatus.Callback() {
        override fun onStarted() { main.post { gps = true; publish() } }
        override fun onStopped() { main.post { gps = false; publish() } }
    }

    private fun describeMic(c: AudioRecordingConfiguration): String? {
        val purpose = when (c.clientAudioSource) {
            android.media.MediaRecorder.AudioSource.VOICE_COMMUNICATION -> tr("Звонок или голосовой чат", "Call or voice chat")
            android.media.MediaRecorder.AudioSource.VOICE_RECOGNITION -> tr("Распознавание речи", "Voice recognition")
            android.media.MediaRecorder.AudioSource.CAMCORDER -> tr("Запись видео", "Video recording")
            else -> null
        }
        val device = c.audioDevice?.takeIf {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET || it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }?.productName?.toString()?.takeIf { it.isNotBlank() }
        return listOfNotNull(purpose, device?.let { tr("через ", "via ") + it }).joinToString(" · ").ifBlank { null }
    }

    fun start() {
        camera = context.getSystemService(CameraManager::class.java)
        audio = context.getSystemService(AudioManager::class.java)
        location = context.getSystemService(LocationManager::class.java)
        runCatching { camera?.registerAvailabilityCallback(cameraCallback, main) }
        runCatching { audio?.registerAudioRecordingCallback(micCallback, main) }
        registerLocation()
        // Something may already be recording when the island starts; the callback only reports changes.
        runCatching { micCallback.onRecordingConfigChanged(audio?.activeRecordingConfigurations ?: mutableListOf()) }
    }

    /** Called again when the setting or the permission changes. */
    fun registerLocation() {
        runCatching { location?.unregisterGnssStatusCallback(gnssCallback) }
        gps = false
        if (SettingsRepo.current.privacyLocation && ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            runCatching { location?.registerGnssStatusCallback(gnssCallback, main) }
        }
    }

    fun stop() {
        runCatching { camera?.unregisterAvailabilityCallback(cameraCallback) }
        runCatching { audio?.unregisterAudioRecordingCallback(micCallback) }
        runCatching { location?.unregisterGnssStatusCallback(gnssCallback) }
        main.removeCallbacks(clear)
        main.removeCallbacks(retryName)
        IslandBus.privacy.value = null
    }

    private val clear = Runnable {
        finishUse("camera"); finishUse("mic"); finishUse("location")
        IslandBus.privacy.value = null
        lastNotified = null
    }

    private var nameTries = 0
    private val retryName: Runnable = Runnable { retryNameNow() }
    private fun retryNameNow() {
        val name = foregroundLabel()
        if (name != null) {
            if (cameras.isNotEmpty() && cameraApp == null) cameraApp = name
            if (mic && micApp == null) micApp = name
            nameTries = 0
            IslandBus.privacy.value = IslandBus.privacy.value?.copy(app = cameraApp ?: micApp, cameraApp = cameraApp, micApp = micApp)
        } else if (++nameTries < 4) {
            main.postDelayed(retryName, 300L)
        } else nameTries = 0
    }

    private fun foregroundLabel(): String? = appLabel(IslandBus.foregroundPackage.value?.takeUnless { it in ignored })

    private fun finishUse(kind: String) {
        val now = SystemClock.elapsedRealtime()
        when (kind) {
            "camera" -> if (cameraSince != 0L) { PrivacyLog.add(context, PrivacyEntry(kind, cameraApp, System.currentTimeMillis() - (now - cameraSince), now - cameraSince, null)); cameraSince = 0L; cameraApp = null }
            "mic" -> if (micSince != 0L) { PrivacyLog.add(context, PrivacyEntry(kind, micApp, System.currentTimeMillis() - (now - micSince), now - micSince, micDetail)); micSince = 0L; micApp = null }
            else -> if (gpsSince != 0L) { PrivacyLog.add(context, PrivacyEntry(kind, null, System.currentTimeMillis() - (now - gpsSince), now - gpsSince, null)); gpsSince = 0L }
        }
    }

    /** True while face unlock is working, or the lock screen (not an app over it) is what's in front. */
    private fun systemUsingCamera(): Boolean {
        if (com.kyotaah.dinozaki.face.FaceUnlockState.phase.value != com.kyotaah.dinozaki.face.FacePhase.HIDDEN) return true
        val front = IslandBus.foregroundPackage.value
        return keyguard?.isKeyguardLocked == true && (front == null || front in ignored)
    }

    private fun publish() {
        val s = SettingsRepo.current
        // The flashlight holds the camera too, and that is us: it is not another app watching.
        val cameraBusy = (cameras - systemCameras).isNotEmpty() && !IslandBus.torch.value.on
        if (!s.enabled || !s.privacyIndicators) {
            main.removeCallbacks(clear)
            IslandBus.privacy.value = null
            lastNotified = null
            return
        }
        val gpsBusy = gps && s.privacyLocation
        if (!cameraBusy && !mic && !gpsBusy) {
            // Cameras flap while an app switches lenses: hold the dot briefly so it never flickers.
            // Only a camera can flap that way; a microphone or GPS that stops is gone at once.
            if (IslandBus.privacy.value != null) { main.removeCallbacks(clear); main.postDelayed(clear, if (cameras.isNotEmpty() || cameraSince != 0L) 600L else 0L) }
            return
        }
        main.removeCallbacks(clear)
        val now = SystemClock.elapsedRealtime()
        if (cameraBusy) { if (cameraSince == 0L) cameraSince = now; if (cameraApp == null) cameraApp = foregroundLabel() } else finishUse("camera")
        if (mic) { if (micSince == 0L) micSince = now; if (micApp == null) micApp = foregroundLabel() } else finishUse("mic")
        if (gpsBusy) { if (gpsSince == 0L) gpsSince = now } else finishUse("location")
        val use = PrivacyUse(
            cameraBusy, mic, cameraApp ?: micApp, gpsBusy, cameraApp, micApp, micDetail,
            since = listOf(cameraSince, micSince, gpsSince).filter { it != 0L }.minOrNull() ?: now,
        )
        IslandBus.privacy.value = use
        // The foreground app is sometimes not known yet at the very first instant: ask again shortly, and name the use then.
        if ((cameraBusy && cameraApp == null) || (mic && micApp == null)) {
            main.removeCallbacks(retryName)
            main.postDelayed(retryName, 250L)
        }
        // One cue when a new kind of use starts, never on the initial baseline right after start-up.
        val last = lastNotified
        val isNew = last == null || (use.camera && !last.camera) || (use.microphone && !last.microphone) || (use.location && !last.location)
        lastNotified = use
        if (isNew && now - startedAt > 3_000) {
            val detail = when {
                use.microphone && !use.camera -> use.micDetail
                else -> null
            }
            IslandBus.post(
                Notice(
                    title = use.app ?: use.label,
                    state = listOfNotNull(use.label.takeIf { use.app != null }, detail).joinToString(" · ").ifBlank { tr("Используется", "In use") },
                    icon = when { use.camera -> Icons.Rounded.Videocam; use.microphone -> Icons.Rounded.Mic; else -> Icons.Rounded.LocationOn },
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

    private companion object {
        const val HOTWORD_SOURCE = 1999
    }
}
