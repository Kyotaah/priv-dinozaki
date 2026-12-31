package com.kyotaah.dinozaki.face

import org.junit.Assert.*
import org.junit.Test

class FaceSourcePidTest {
    @Test fun acceptsASinglePositivePid() {
        assertEquals(123, parsePidofOutput("123"))
    }

    @Test fun handlesMultipleOemProcessIdsByUsingTheFirstReportedPid() {
        assertEquals(123, parsePidofOutput("123 456 789"))
    }

    @Test fun rejectsEmptyMalformedAndNonPositiveOutput() {
        assertEquals(-1, parsePidofOutput(""))
        assertEquals(-1, parsePidofOutput("system_server"))
        assertEquals(-1, parsePidofOutput("0 -4"))
    }
}
