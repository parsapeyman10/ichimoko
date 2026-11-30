package com.aurum.edge.core

import com.aurum.edge.domain.Interval
import org.junit.Assert.*
import org.junit.Test

class EntryTimingEvidenceTest {
    @Test fun `time is measured from candle close and invalid times remain unknown`() {
        val start = 1_700_000_000_000L
        assertEquals(123_291L, EntryTimingEvidence.delayAfterBarCloseMs(start + Interval.M15.millis + 123_291, start, Interval.M15))
        assertEquals(0L, EntryTimingEvidence.delayAfterBarCloseMs(start + Interval.M15.millis, start, Interval.M15))
        assertNull(EntryTimingEvidence.delayAfterBarCloseMs(start + Interval.M15.millis - 1, start, Interval.M15))
        assertNull(EntryTimingEvidence.delayAfterBarCloseMs(start, null, Interval.M5))
        assertNull(EntryTimingEvidence.delayAfterBarCloseMs(start, 0, Interval.M5))
        assertNull(EntryTimingEvidence.delayAfterBarCloseMs(start, Long.MAX_VALUE, Interval.M5))
    }
}
