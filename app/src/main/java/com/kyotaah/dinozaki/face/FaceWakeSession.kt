package com.kyotaah.dinozaki.face

/** Keeps a fresh secure-screen-off boundary even when face unlock beats the wake broadcast. */
internal class FaceWakeSession {
    val session = FaceSession()
    private var hasEpoch = false

    fun refresh(enabled: Boolean, knownLocked: Boolean, now: Long) {
        if (!enabled) clear()
        else if (!hasEpoch && knownLocked) begin(now)
    }

    /**
     * XOS can complete its wake/keyguard transition before our SCREEN_ON callback is handled.
     * A pinned SystemUI face-scan-start event is itself a trusted boundary for that session.
     * It may only recover a missing epoch; it never resets an existing lock session.
     */
    fun beginFromTrustedScan(enabled: Boolean, at: Long, now: Long): Boolean {
        if (!enabled || hasEpoch || at < 0 || at > now + 100 ||
            now - at > FaceSession.MAX_SIGNAL_AGE_MS) return false
        hasEpoch = true
        session.lock(at)
        session.signal(FaceSignal.START, at, now)
        return true
    }

    fun screenOff(enabled: Boolean, secure: Boolean, now: Long) {
        clear()
        if (enabled && secure) begin(now)
    }

    fun clear() {
        hasEpoch = false
        session.clear()
    }

    private fun begin(now: Long) {
        hasEpoch = true
        session.lock(now)
    }
}
