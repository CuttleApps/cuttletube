package io.github.shoalapps.swordfish.player

import org.junit.Assert.assertEquals
import org.junit.Test

class InterruptionLogTest {
    private var now = 0L
    private val log = InterruptionLog { now }

    @Test fun repeatsWithinASecondAreCountedTogether() {
        log.add(Interruption.LATE)
        now = 500
        log.add(Interruption.LATE)
        now = 5000
        log.add(Interruption.LATE)
        assertEquals(listOf(1, 2), log.entries.map { it.times })
    }

    @Test fun theCopyReadsFromFirstToLast() {
        log.add(Interruption.PAUSED_ELSEWHERE)
        now = 10
        log.add(Interruption.LATE)
        log.add(Interruption.LATE)
        assertEquals("0  ${Interruption.PAUSED_ELSEWHERE.label}\n10  ${Interruption.LATE.label} (×2)", log.text { it.toString() })
    }

    @Test fun onlyTheLatestAreKept() {
        repeat(InterruptionLog.MOST + 20) { now += 2000; log.add(Interruption.LOADING) }
        assertEquals(InterruptionLog.MOST, log.entries.size)
        assertEquals(now, log.entries.first().atMs)
    }
}
