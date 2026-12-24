package com.aurum.edge.core

import com.aurum.edge.domain.Candle
import com.aurum.edge.domain.Interval
import com.aurum.edge.domain.SignalAction
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class DailyOpenEvidenceTest {
    private val step = 300_000L
    @Test fun `new york boundary handles daylight time and incomplete series`() {
        val winter = Instant.parse("2026-12-01T05:00:00Z").toEpochMilli()
        val bars = listOf(Candle(winter, 100.0, 102.0, 99.0, 101.0))
        val result = DailyOpenEvidence.evaluate(bars, Interval.M5, winter + step, SignalAction.BUY)
        assertEquals("WAIT_BREAK", result.status); assertTrue(result.textFa.contains("عبور خلاف جهت بله"))
        assertEquals("UNKNOWN", DailyOpenEvidence.evaluate(bars, Interval.M5, winter + step * 4, SignalAction.BUY).status)
        val summer = Instant.parse("2026-07-01T04:00:00Z").toEpochMilli()
        assertEquals("WAIT_BREAK", DailyOpenEvidence.evaluate(listOf(Candle(summer, 100.0, 102.0, 99.0, 101.0)), Interval.M5, summer + step, SignalAction.BUY).status)
    }
    @Test fun `break gap and subsequent retest only on closed bars`() {
        val t = Instant.parse("2026-12-01T05:00:00Z").toEpochMilli()
        val bars = listOf(Candle(t,100.0,101.0,99.0,100.0), Candle(t+step,100.0,101.0,99.5,100.0),
            Candle(t+2*step,100.0,101.0,99.5,100.0), Candle(t+3*step,102.0,104.0,102.0,103.0),
            Candle(t+4*step,103.0,104.0,100.5,102.0))
        assertEquals("WAIT_BREAK", DailyOpenEvidence.evaluate(bars.take(3), Interval.M5, t+3*step, SignalAction.BUY).status)
        assertEquals("WAIT_RETEST", DailyOpenEvidence.evaluate(bars.take(4), Interval.M5, t+4*step, SignalAction.BUY).status)
        assertEquals("OBSERVED_RETEST", DailyOpenEvidence.evaluate(bars, Interval.M5, t+5*step, SignalAction.BUY).status)
        assertEquals("WAIT_RETEST", DailyOpenEvidence.evaluate(bars.dropLast(1) + bars.last().copy(closed=false), Interval.M5, t+5*step, SignalAction.BUY).status)
    }
}
