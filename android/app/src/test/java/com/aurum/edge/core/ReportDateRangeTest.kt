package com.aurum.edge.core

import com.aurum.edge.domain.Interval
import com.aurum.edge.domain.SignalAction
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ReportDateRangeTest {
    private fun trade(id: String, at: String, strategy: String) = PaperTrade(id = id, symbol = "XAU/USD", interval = Interval.M5,
        action = SignalAction.BUY, entry = 100.0, stopLoss = 90.0, takeProfit = 120.0, confidence = 80.0,
        riskReward = 2.0, openedAt = Instant.parse(at).toEpochMilli(), strategyId = strategy)
    @Test fun `calendar dates include boundaries and optionally filter strategies`() {
        val list = listOf(trade("a", "2026-01-01T00:00:00Z", "a"), trade("b", "2026-01-02T23:59:59Z", "b"), trade("c", "2026-01-03T00:00:00Z", "a"))
        val from = LocalDate.parse("2026-01-01"); val end = LocalDate.parse("2026-01-02")
        assertEquals(listOf("a", "b"), ReportDateRange.select(list, from, end).map { it.id })
        assertEquals(listOf("a"), ReportDateRange.select(list, from, end, setOf("a")).map { it.id })
        assertTrue(runCatching { ReportDateRange.select(list, end, from) }.isFailure)
    }
}
