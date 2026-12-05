package com.aurum.edge.core

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class ForwardRiskRulesTest {
    private val now = Instant.parse("2026-12-01T10:00:00Z").toEpochMilli()
    private val signal = ForwardRiskRules.Signal("XAU/USD", "BASE_ICHIMOKU", now, 2.3)
    private val p = ForwardRiskRules.Preferences(enabled = true, positionLimitEnabled = true, cooldownEnabled = true,
        dailyLossEnabled = true, symbolTiersEnabled = true, timeEnabled = true, strategyEnabled = true, maxTargetREnabled = true)
    private fun run(s: ForwardRiskRules.Signal = signal, open: List<String> = emptyList(), history: List<ForwardRiskRules.Closed> = emptyList()) =
        ForwardRiskRules.evaluate(p, s, open, history)
    @Test fun positionsAndFeatureOff() {
        assertEquals("SYMBOL_LIMIT", run(open = listOf("XAU/USD")).reason)
        assertEquals("TOTAL_LIMIT", run(open = listOf("EUR/USD", "XAG/USD", "USD/CHF")).reason)
        assertTrue(ForwardRiskRules.evaluate(p.copy(enabled = false), signal, listOf("XAU/USD"), emptyList()).allowed)
    }
    @Test fun cooldownStopsNotLossesAndBoundary() {
        val history = listOf(ForwardRiskRules.Closed("XAU/USD", now - 1000, true, -1.0), ForwardRiskRules.Closed("XAU/USD", now - 2000, true, -1.0))
        assertEquals("STOP_COOLDOWN", run(history = history).reason)
        assertTrue(run(history = history.map { it.copy(closedAt = it.closedAt - 3_600_000) }).allowed)
        assertTrue(run(history = listOf(history[0], history[1].copy(isStop = false))).allowed)
    }
    @Test fun dailyLossAndUnknownAndFuture() {
        val h = listOf(ForwardRiskRules.Closed("XAG/USD", now - 1, true, -3.0))
        assertEquals("DAILY_LOSS", run(history = h).reason)
        assertEquals("DAILY_R_UNKNOWN", run(history = h.map { it.copy(realizedR = null) }).reason)
        assertTrue(run(history = h.map { it.copy(closedAt = now + 1) }).allowed)
    }
    @Test fun tierWindowStrategyAndTarget() {
        assertEquals(0.5, run(s = signal.copy(symbol = "EUR/USD")).riskMultiplier!!, 0.0)
        assertEquals("SYMBOL_BLOCKED", run(s = signal.copy(symbol = "GBP/USD")).reason)
        assertEquals("SCAN_ONLY", run(s = signal.copy(symbol = "BTC/USDT")).reason)
        assertEquals("OUTSIDE_UTC_WINDOW", run(s = signal.copy(at = Instant.parse("2026-12-01T23:00:00Z").toEpochMilli())).reason)
        assertEquals("STRATEGY_BLOCKED", run(s = signal.copy(strategyId = "HIDDEN_CROSS")).reason)
        assertEquals("TARGET_R_UNAVAILABLE_OR_ABOVE_CAP", run(s = signal.copy(targetR = 2.31)).reason)
        assertTrue(run().allowed)
    }
}
