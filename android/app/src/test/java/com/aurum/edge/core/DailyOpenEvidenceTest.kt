package com.aurum.edge.core

import com.aurum.edge.domain.Candle
import com.aurum.edge.domain.Interval
import com.aurum.edge.domain.SignalAction
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class DailyOpenEvidenceTest {
    @Test fun `new york boundary handles daylight time and incomplete series`() {
        val winter = Instant.parse("2026-12-01T05:00:00Z").toEpochMilli()
        val bars = listOf(Candle(winter, 100.0, 102.0, 99.0, 101.0))
        val txt = DailyOpenEvidence.describe(bars, Interval.M5, winter + 300_000L, SignalAction.BUY)
        assertTrue(txt.contains("عبور خلاف جهت بله")); assertTrue(txt.contains("تأیید AMD نیست"))
        assertTrue(DailyOpenEvidence.describe(bars, Interval.M5, winter + 900_001L, SignalAction.BUY).contains("نامعلوم"))
        val summer = Instant.parse("2026-07-01T04:00:00Z").toEpochMilli()
        assertFalse(DailyOpenEvidence.describe(listOf(Candle(summer, 100.0, 102.0, 99.0, 101.0)), Interval.M5, summer + 300_000L, SignalAction.BUY).contains("نامعلوم"))
    }
}
