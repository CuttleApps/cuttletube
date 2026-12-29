package io.github.shoalapps.swordfish.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AheadTest {
    @Test fun aFewAtOnceThenOneAtATime() {
        val allowance = Ahead.Allowance(4, 10_000)
        assertEquals(4, (1..10).count { allowance.take(1_000_000) })
        assertFalse(allowance.take(1_009_000))
        assertTrue(allowance.take(1_011_000))
        assertFalse(allowance.take(1_011_000))
        // An hour later it's back to a few, however long it was left.
        assertEquals(4, (1..10).count { allowance.take(4_600_000) })
    }

    @Test fun mobileDataGetsFewerAtOnce() {
        val allowance = Ahead.Allowance(4, 10_000)
        assertEquals(1, (1..10).count { allowance.take(1_000_000, limit = 1) })
        assertTrue(allowance.take(1_010_000, limit = 1))
    }

    @Test fun beginningsAreAboutThreeSeconds() {
        assertEquals(1_157_768, SkipAware.startBytes(3_000_000, 50_000_000))
        // Sound is small, and the index has to fit; a 4K video stops somewhere sensible.
        assertEquals(96L * 1024, SkipAware.startBytes(128_000, 50_000_000))
        assertEquals(1536L * 1024, SkipAware.startBytes(40_000_000, 900_000_000))
        // A short video is only as long as it is, and an unknown length is no obstacle.
        assertEquals(50_000, SkipAware.startBytes(3_000_000, 50_000))
        assertEquals(1_157_768, SkipAware.startBytes(3_000_000, -1))
    }

    @Test fun startsAreTimedFromTheTap() {
        var now = 100L
        val times = StartTimes { now }
        times.shown()
        times.tapped(); now += 300; times.found(); now += 500; times.shown()
        assertEquals(listOf(StartTimes.Start(300, 800)), times.recent.value)
        // A second picture, a failed video and one that waited for the screen don't count.
        times.shown()
        times.tapped(); times.shown()
        times.tapped(); times.found(); now += 60_000; times.shown()
        assertEquals(1, times.recent.value.size)
        times.tapped(); now += 100; times.found(); now += 100; times.shown()
        assertEquals(StartTimes.Start(100, 200), times.recent.value.first())
    }
}
