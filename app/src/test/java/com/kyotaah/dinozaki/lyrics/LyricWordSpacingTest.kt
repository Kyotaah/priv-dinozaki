package com.kyotaah.dinozaki.lyrics

import org.junit.Assert.*
import org.junit.Test

class LyricWordSpacingTest {
    @Test fun bareLatinWordsGetASpace() {
        assertTrue(needsLyricSpace('m', 'q'))
        assertTrue(needsLyricSpace('!', 'A'))
    }

    @Test fun noSpaceWhereOneExistsOrWouldBeWrong() {
        assertFalse(needsLyricSpace(' ', 'a'))
        assertFalse(needsLyricSpace('a', ' '))
        assertFalse(needsLyricSpace('a', ','))
        assertFalse(needsLyricSpace('a', '\u2019'))
        assertFalse(needsLyricSpace('(', 'a'))
        assertFalse(needsLyricSpace(null, 'a'))
        assertFalse(needsLyricSpace('a', null))
    }

    @Test fun spacelessScriptsStayTogether() {
        assertFalse(needsLyricSpace('你', '好'))
        assertFalse(needsLyricSpace('あ', 'い'))
        assertFalse(needsLyricSpace('한', '국'))
    }
}
