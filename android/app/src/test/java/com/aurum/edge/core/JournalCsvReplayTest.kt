package com.aurum.edge.core

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class JournalCsvReplayTest {
    @Test fun `parse quotes and compare a chronological descriptive subset`() {
        val time = Instant.parse("2026-01-01T10:00:00Z").toEpochMilli()
        val csv = "symbol,strategy_id,entry_time_ms,exit_time_ms,pnl_usd,risk_usd_model,origin,extra\n" +
            "XAU/USD,BASE_ICHIMOKU,$time,${time+1000},10,5,LIVE,\"a,\"\"b\"\"\"\n" +
            "GBP/USD,x,${time+2000},${time+3000},-5,5,LIVE,z\n" +
            "XAU/USD,x,${time+4000},${time+5000},99,5,BACKTEST,z\n"
        val rows = JournalCsvReplay.parse(csv); assertEquals(2, rows.size)
        val r = JournalCsvReplay.compare(rows)
        assertEquals(2, r.before.count); assertEquals(1, r.after.count); assertEquals(1, r.rejected)
        assertEquals(2.0, r.before.pf!!, 0.001); assertEquals(0.5, r.before.meanR!!, 0.001)
        assertEquals(1.0, r.before.drawdownR, 0.001)
    }
    @Test fun `invalid and incomplete csv are rejected`() {
        assertTrue(runCatching { JournalCsvReplay.parse("symbol\n\"unfinished") }.isFailure)
        assertTrue(runCatching { JournalCsvReplay.parse("symbol\nXAU/USD") }.isFailure)
    }
}
