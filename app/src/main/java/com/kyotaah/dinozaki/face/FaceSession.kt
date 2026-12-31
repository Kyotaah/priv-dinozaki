package com.kyotaah.dinozaki.face

/** Only semantic events leave the read-only shell process. No log text or biometric IDs. */
internal enum class FaceSignal { START, ACCEPTED, REJECTED, STOPPED, OTHER_UNLOCK, NON_CREDENTIAL_ENTRY }
enum class FacePhase { HIDDEN, WAITING_FOR_UNLOCK, SCANNING, AUTHENTICATED, UNLOCKED, SUCCESS, FAILURE }

/** Face authentication, positive non-credential entry and verified device presence must agree. */
internal class FaceSession {
    var phase = FacePhase.HIDDEN
        private set
    private var began = -1L
    private var present = -1L
    private var accepted = -1L
    private var acceptedReceived = -1L
    private var entry = -1L
    private var entryReceived = -1L
    private var blocked = false
    private var finished = false
    private var expires = -1L
    val deadline: Long? get() = when {
        blocked -> expires.takeIf { phase == FacePhase.UNLOCKED && it >= 0 }
        finished -> expires.takeIf { phase != FacePhase.HIDDEN }
        complete -> maxOf(acceptedReceived, entryReceived, present) + SETTLE_MS
        firstEvidenceReceived != null -> firstEvidenceReceived!! + PAIR_MS
        phase == FacePhase.WAITING_FOR_UNLOCK -> null
        phase != FacePhase.HIDDEN -> expires.takeIf { it >= 0 }
        else -> null
    }
    private val complete get() = accepted >= 0 && entry >= 0 && present >= 0
    private val firstEvidence get() = listOf(accepted, entry, present).filter { it >= 0 }.minOrNull()
    private val firstEvidenceReceived get() = acceptedReceived.takeIf { it >= 0 }

    fun lock(now: Long) {
        clear()
        began = now
        // The lock screen is active. Show a generic waiting/scan animation until
        // a real biometric event refines it or Android confirms the unlock.
        phase = FacePhase.WAITING_FOR_UNLOCK
    }

    fun clear() {
        phase = FacePhase.HIDDEN
        began = -1; present = -1; accepted = -1; acceptedReceived = -1; expires = -1
        entry = -1; entryReceived = -1
        blocked = false; finished = false
    }

    fun signal(signal: FaceSignal, at: Long, now: Long) {
        if (began < 0 || at < began || at > now + 100) return
        if (signal == FaceSignal.OTHER_UNLOCK) {
            // A competing method vetoes face attribution, but generic unlock feedback still works.
            blocked = true; accepted = -1
            if (present >= 0 && now < present + UNLOCKED_MS) {
                phase = FacePhase.UNLOCKED
                expires = present + UNLOCKED_MS
            } else {
                phase = if (present >= 0) FacePhase.HIDDEN else FacePhase.WAITING_FOR_UNLOCK
                expires = -1
            }
            return
        }
        if (now - at > MAX_SIGNAL_AGE_MS || blocked || finished) return
        when (signal) {
            FaceSignal.START -> if (present < 0 && accepted < 0) {
                phase = FacePhase.SCANNING; expires = now + 3_200
            }
            FaceSignal.ACCEPTED -> {
                if (blocked || accepted < 0) {
                    acceptedReceived = now
                    accepted = at
                    // Authentication is visible immediately; SUCCESS remains reserved for
                    // the separately verified non-credential entry and keyguard dismissal.
                    phase = FacePhase.AUTHENTICATED
                    expires = now + AUTHENTICATED_MS
                }
            }
            FaceSignal.NON_CREDENTIAL_ENTRY -> if (entry < 0) {
                entry = at
                entryReceived = now
                if (accepted >= 0 && present >= 0) {
                    phase = FacePhase.AUTHENTICATED
                    expires = now + AUTHENTICATED_MS
                }
            }
            FaceSignal.REJECTED -> {
                accepted = -1; acceptedReceived = -1
                phase = if (present < 0) FacePhase.FAILURE else FacePhase.HIDDEN
                expires = now + FAILED_MS
            }
            FaceSignal.STOPPED -> if (accepted < 0 && phase != FacePhase.FAILURE) { phase = FacePhase.WAITING_FOR_UNLOCK; expires = -1 }
            FaceSignal.OTHER_UNLOCK -> Unit
        }
        tick(now)
    }

    fun userPresent(now: Long, unlocked: Boolean) {
        if (began < 0 || now < began || finished || !unlocked) return
        if (present < 0) present = now
        if (blocked) {
            if (now < present + UNLOCKED_MS) {
                phase = FacePhase.UNLOCKED
                expires = present + UNLOCKED_MS
            } else {
                phase = FacePhase.HIDDEN
                expires = -1
            }
        } else if (!complete) {
            // Only the fully paired face + entry + presence path can claim face success.
            phase = FacePhase.UNLOCKED
            expires = present + UNLOCKED_MS
        }
        tick(now)
    }

    fun tick(now: Long) {
        if (blocked) {
            if (phase == FacePhase.UNLOCKED && expires >= 0 && now >= expires) {
                phase = FacePhase.HIDDEN
                expires = -1
            }
            return
        }
        if (phase != FacePhase.HIDDEN && phase != FacePhase.WAITING_FOR_UNLOCK &&
            expires >= 0 && now >= expires) {
            phase = when (phase) {
                FacePhase.SCANNING, FacePhase.AUTHENTICATED -> FacePhase.WAITING_FOR_UNLOCK
                // A failed scan says so, then fades away; a retry brings the card back with START.
                FacePhase.FAILURE -> FacePhase.HIDDEN
                else -> FacePhase.HIDDEN
            }
            expires = -1
        }
        if (finished) return
        if (complete) {
            if (maxOf(accepted, entry, present) - minOf(accepted, entry, present) > PAIR_MS) {
                blocked = true
                if (present >= 0 && now < present + UNLOCKED_MS) {
                    phase = FacePhase.UNLOCKED
                    expires = present + UNLOCKED_MS
                } else if (present >= 0) {
                    phase = FacePhase.HIDDEN
                    expires = -1
                } else {
                    phase = FacePhase.WAITING_FOR_UNLOCK
                    expires = -1
                }
            } else if (now >= maxOf(acceptedReceived, entryReceived, present) + SETTLE_MS) {
                phase = FacePhase.SUCCESS; expires = now + 1_200; finished = true
            }
        } else if (firstEvidenceReceived?.let { now >= it + PAIR_MS } == true) {
            blocked = true
            if (present >= 0 && now < present + UNLOCKED_MS) {
                phase = FacePhase.UNLOCKED
                expires = present + UNLOCKED_MS
            } else if (present >= 0) {
                phase = FacePhase.HIDDEN
                expires = -1
            } else {
                phase = FacePhase.WAITING_FOR_UNLOCK
                expires = -1
            }
        }
    }

    companion object {
        const val PAIR_MS = 1_200L
        const val MAX_SIGNAL_AGE_MS = 5_000L
        const val AUTHENTICATED_MS = 1_200L
        const val UNLOCKED_MS = 1_200L
        const val SETTLE_MS = 400L
        const val FAILED_MS = 1_300L
    }
}
