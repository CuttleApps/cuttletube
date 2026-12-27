package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietHoursTest {
    private fun quiet(from: Int, until: Int) = (0..23).filter { QuietHours.covers(from, until, it) }

    @Test fun hoursCanRunPastMidnight() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 22, 23), quiet(22, 7))
        assertEquals(listOf(9, 10, 11), quiet(9, 12))
        assertEquals(listOf(22, 23), quiet(22, 0))
        assertEquals(emptyList<Int>(), quiet(8, 8))
    }

    @Test fun onlyWhenTurnedOn() {
        assertFalse(QuietHours.now(Settings(), 23))
        assertTrue(QuietHours.now(Settings(quietHours = true), 23))
        assertFalse(QuietHours.now(Settings(quietHours = true), 12))
    }
}
