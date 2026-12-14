package com.aurum.edge.core

import com.aurum.edge.domain.Interval
import com.aurum.edge.domain.SignalAction
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class ProspectiveSymbolCalibrationTest {
    private val now = Instant.parse("2026-12-01T12:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private fun trade(id: String, daysAgo: Int, pnl: Double = 5.0, strategy: String = "BASE_ICHIMOKU"): PaperTrade {
        val at = now - daysAgo * day
        return PaperTrade(id = id, symbol = "XAU/USD", interval = Interval.M5, action = SignalAction.BUY, entry = 100.0,
            stopLoss = 90.0, takeProfit = 120.0, confidence = 80.0, riskReward = 2.0, openedAt = at, closedAt = at + 1000L,
            pnlUsd = pnl, fixedRiskUsd = 5.0, signalBarTime = at - 1000L,
            neuralEntryObservation = NeuralEntryObservation(schema = 1, evaluatedAt = at, signalBarTime = at-1000L,
                features = List(24) { 0.0 }, conditionKey = "known", predictedWinProbability = 0.5, expectedR = 1.0))
    }
    @Test fun `validated candidate restricts only matching strategy and four hour window`() {
        val rows = (40..51).map { trade("t$it", it) } + (1..6).map { trade("v$it", it) }
        val c = ProspectiveSymbolCalibration.select(rows, "XAU/USD", now)!!
        assertEquals(12, c.trainDays); assertEquals(6, c.validationDays); assertEquals(12, c.startHourUtc)
        assertTrue(ProspectiveSymbolCalibration.allows(c, "BASE_ICHIMOKU", now))
        assertFalse(ProspectiveSymbolCalibration.allows(c, "other", now))
        assertFalse(ProspectiveSymbolCalibration.allows(c, "BASE_ICHIMOKU", now + 4 * 3_600_000L))
    }
    @Test fun `unknown, repeated day, failed validation and backtest do not activate`() {
        val training = (40..51).map { trade("t$it", it) }
        val validation = (1..6).map { trade("v$it", it, -5.0) }
        assertNull(ProspectiveSymbolCalibration.select(training + validation, "XAU/USD", now))
        assertNull(ProspectiveSymbolCalibration.select(List(40) { trade("$it", 50) }, "XAU/USD", now))
        assertTrue(ProspectiveSymbolCalibration.allows(null, "anything", now))
        assertNull(ProspectiveSymbolCalibration.select(training + validation, "USD/JPY", now))
    }
}
