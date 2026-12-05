package com.aurum.edge.core

import com.aurum.edge.domain.Interval
import com.aurum.edge.domain.SignalAction
import org.junit.Assert.*
import org.junit.Test

class ObservedExcursionTest {
    private fun trade(action: SignalAction) = PaperTrade(id = "x", symbol = "BTC/USDT", interval = Interval.M5,
        action = action, entry = 100.0, stopLoss = if (action == SignalAction.BUY) 90.0 else 110.0,
        takeProfit = if (action == SignalAction.BUY) 130.0 else 70.0, confidence = 80.0, riskReward = 3.0,
        openedAt = 1000, positionOz = 1.0, fixedRiskUsd = 10.0, netSettlementEnabled = true, settlementFeeUsd = 2.0)
    @Test fun `records observed net extrema for long and short and keeps peaks`() {
        for (action in listOf(SignalAction.BUY, SignalAction.SELL)) {
            val sign = if (action == SignalAction.BUY) 1 else -1
            val t = trade(action)
            val a = ObservedExcursion.update(t, PriceTick(100.0 + sign * 12, 2000), 2000)
            val b = ObservedExcursion.update(a, PriceTick(100.0 - sign * 3, 3000), 3000)
            assertEquals(1.0, b.observedMfeR!!, 0.001)
            assertEquals(0.5, b.observedMaeR!!, 0.001)
            assertEquals(2000L, b.excursionFirstQuoteAt)
            assertEquals(3000L, b.excursionLastQuoteAt)
        }
    }
    @Test fun `unknown missing and stale quotes never fabricate extrema`() {
        val t = trade(SignalAction.BUY)
        assertNull(t.observedMfeR)
        assertEquals(t, ObservedExcursion.update(t, PriceTick(110.0, 2000, isTradeTick = false), 2000))
        assertEquals(t, ObservedExcursion.update(t, PriceTick(110.0, 2000), 60_000))
        assertEquals(t, ObservedExcursion.update(t, PriceTick(110.0, 2000), 1999))
        val next = ObservedExcursion.update(t, PriceTick(110.0, 3000), 3000)
        assertEquals(next, ObservedExcursion.update(next, PriceTick(150.0, 2000), 3000))
    }
}
