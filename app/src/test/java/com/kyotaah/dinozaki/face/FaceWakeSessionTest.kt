package com.kyotaah.dinozaki.face

import org.junit.Assert.*
import org.junit.Test

class FaceWakeSessionTest {
    private fun asleep() = FaceWakeSession().apply { screenOff(enabled=true,secure=true,now=100) }

    @Test fun fastUnlockSurvivesScreenOnBeforePresentAndDelayedCallbacks() {
        val wake=asleep();val s=wake.session
        wake.refresh(enabled=true,knownLocked=false,now=300)
        s.userPresent(350,true)
        // A refresh immediately before binding must keep both the epoch and USER_PRESENT.
        wake.refresh(enabled=true,knownLocked=false,now=400)
        s.signal(FaceSignal.ACCEPTED,200,450);s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,250,500)
        s.tick(900);assertEquals(FacePhase.SUCCESS,s.phase)
    }
    @Test fun presentAndCallbackBeforeScreenOnKeepTheSameCandidateEpoch() {
        val wake=asleep();val s=wake.session
        s.userPresent(300,true)
        s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,250,350);s.signal(FaceSignal.ACCEPTED,200,400)
        wake.refresh(enabled=true,knownLocked=false,now=450)
        s.tick(800);assertEquals(FacePhase.SUCCESS,s.phase)
    }
    @Test fun callbackBeforeWakeAndPresentIsAlsoPairedWithTheSameLock() {
        val wake=asleep();val s=wake.session
        s.signal(FaceSignal.ACCEPTED,200,200);s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,250,250)
        wake.refresh(enabled=true,knownLocked=false,now=300)
        s.userPresent(350,true);s.tick(750);assertEquals(FacePhase.SUCCESS,s.phase)
    }
    @Test fun repeatedLockedRefreshDoesNotResetAPendingFaceOrEntryProof() {
        val wake=FaceWakeSession();val s=wake.session
        wake.refresh(enabled=true,knownLocked=true,now=100)
        s.signal(FaceSignal.ACCEPTED,200,200);s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,250,250)
        wake.refresh(enabled=true,knownLocked=true,now=300)
        s.userPresent(350,true);s.tick(750);assertEquals(FacePhase.SUCCESS,s.phase)
    }
    @Test fun wakeAndPresentWithEitherMissingPositiveProofNeverBecomeSuccessOrScanning() {
        for(missing in listOf(FaceSignal.ACCEPTED,FaceSignal.NON_CREDENTIAL_ENTRY)) {
            val wake=asleep();val s=wake.session
            wake.refresh(enabled=true,knownLocked=false,now=300);s.userPresent(350,true)
            if(missing!=FaceSignal.ACCEPTED)s.signal(FaceSignal.ACCEPTED,200,400)
            if(missing!=FaceSignal.NON_CREDENTIAL_ENTRY)s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,250,450)
            s.tick(1700)
            assertEquals(FacePhase.HIDDEN,s.phase)
            assertNull(s.deadline)
        }
    }    @Test fun aNewScreenOffDropsOldGreenPendingProofsAndPreviousEpochCallbacks() {
        val wake=asleep();val s=wake.session
        s.signal(FaceSignal.ACCEPTED,200,200);s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,250,250)
        s.userPresent(300,true);s.tick(700);assertEquals(FacePhase.SUCCESS,s.phase)
        wake.screenOff(enabled=true,secure=true,now=1000)
        assertEquals(FacePhase.WAITING_FOR_UNLOCK,s.phase)
        wake.refresh(enabled=true,knownLocked=false,now=1100)
        s.signal(FaceSignal.ACCEPTED,200,1150);s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,250,1150)
        s.userPresent(1200,true)
        assertEquals(FacePhase.UNLOCKED,s.phase)
        s.tick(2400)
        assertEquals(FacePhase.HIDDEN,s.phase)
    }
    @Test fun disablingThenEnablingAfterUnlockCannotReplayTheOldCandidate() {
        val wake=asleep();val s=wake.session
        s.signal(FaceSignal.ACCEPTED,200,200);s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,250,250)
        wake.refresh(enabled=false,knownLocked=false,now=300)
        wake.refresh(enabled=true,knownLocked=false,now=350)
        s.signal(FaceSignal.ACCEPTED,200,400);s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,250,400)
        s.userPresent(450,true);s.tick(850)
        assertEquals(FacePhase.HIDDEN,s.phase);assertNull(s.deadline)
    }
    @Test fun sourceLossOrStopClearsTheCandidateBeforeAReconnectionAfterUnlock() {
        val wake=asleep();val s=wake.session
        s.signal(FaceSignal.ACCEPTED,200,200);s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,250,250)
        wake.clear();wake.refresh(enabled=true,knownLocked=false,now=300)
        s.userPresent(350,true);s.signal(FaceSignal.ACCEPTED,200,400)
        s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,250,400);s.tick(800)
        assertEquals(FacePhase.HIDDEN,s.phase);assertNull(s.deadline)
    }
    @Test fun trustedXosScanStartRecoversAMissedWakeBoundaryImmediately() {
        val wake=FaceWakeSession();val s=wake.session
        assertTrue(wake.beginFromTrustedScan(enabled=true,at=100,now=110))
        assertEquals(FacePhase.SCANNING,s.phase)
        s.signal(FaceSignal.ACCEPTED,150,150)
        s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,180,180)
        s.userPresent(220,true)
        s.tick(620)
        assertEquals(FacePhase.SUCCESS,s.phase)
    }
    @Test fun trustedScanRecoveryIsFreshEnabledAndNeverResetsAnExistingEpoch() {
        val disabled=FaceWakeSession()
        assertFalse(disabled.beginFromTrustedScan(enabled=false,at=100,now=100))
        assertFalse(disabled.beginFromTrustedScan(enabled=true,at=100,now=FaceSession.MAX_SIGNAL_AGE_MS+101))
        assertEquals(FacePhase.HIDDEN,disabled.session.phase)

        val existing=FaceWakeSession()
        existing.refresh(enabled=true,knownLocked=true,now=100)
        assertFalse(existing.beginFromTrustedScan(enabled=true,at=150,now=150))
        assertEquals(FacePhase.WAITING_FOR_UNLOCK,existing.session.phase)
    }
    @Test fun anInsecureOrDisabledScreenOffDoesNotCreateACandidate() {
        for((enabled,secure) in listOf(false to true,true to false)) {
            val wake=FaceWakeSession();val s=wake.session
            wake.screenOff(enabled,secure,100)
            wake.refresh(enabled=true,knownLocked=false,now=300)
            s.signal(FaceSignal.ACCEPTED,200,400);s.signal(FaceSignal.NON_CREDENTIAL_ENTRY,250,400)
            s.userPresent(450,true);s.tick(850)
            assertEquals(FacePhase.HIDDEN,s.phase);assertNull(s.deadline)
        }
    }
}
