package com.aurum.edge.core

import com.aurum.edge.domain.Candle
import com.aurum.edge.domain.Interval
import com.aurum.edge.domain.SignalAction
import org.junit.Assert.*
import org.junit.Test

class TrendPullbackConfirmationTest {
    private val tf = Interval.M5
    private val t = 1_000_000L
    private fun c(i: Int, o: Double, h: Double, l: Double, cl: Double, closed: Boolean = true) = Candle(t + i * tf.millis, o, h, l, cl, closed = closed)
    private val long = listOf(c(0, 10.0, 11.0, 9.0, 10.5), c(1, 10.5, 11.0, 9.5, 10.0), c(2, 10.0, 10.5, 9.5, 10.2), c(3, 10.4, 12.0, 10.0, 11.5))
    private val now = t + 4 * tf.millis
    @Test fun `long confirmation requires trend pullback and closed breakout`() {
        assertTrue(TrendPullbackConfirmation.passes(long, tf, now, SignalAction.BUY, true))
        assertTrue(TrendPullbackConfirmation.fresh(long, tf, now))
        assertFalse(TrendPullbackConfirmation.fresh(long, tf, now + 2 * tf.millis))
        assertFalse(TrendPullbackConfirmation.passes(long, tf, now, SignalAction.BUY, false))
        assertFalse(TrendPullbackConfirmation.passes(long.dropLast(1) + long.last().copy(closed = false), tf, now, SignalAction.BUY, true))
        assertFalse(TrendPullbackConfirmation.passes(long, tf, now - 1, SignalAction.BUY, true))
        assertFalse(TrendPullbackConfirmation.passes(long, tf, now + 2 * tf.millis, SignalAction.BUY, true))
        assertFalse(TrendPullbackConfirmation.passes(long, tf, now, SignalAction.SELL, true))
        assertFalse(TrendPullbackConfirmation.passes(long.map { it.copy(open = it.close) }, tf, now, SignalAction.BUY, true))
        assertFalse(TrendPullbackConfirmation.passes(long.take(2) + long.last(), tf, now, SignalAction.BUY, true))
        assertFalse(TrendPullbackConfirmation.passes(long.dropLast(1) + long.last().copy(close = Double.NaN), tf, now, SignalAction.BUY, true))
    }
    @Test fun `short mirror and default opt in`() {
        val short = listOf(c(0, 10.0, 11.0, 9.0, 9.5), c(1, 9.5, 10.0, 9.0, 9.8), c(2, 9.8, 10.0, 9.0, 9.5), c(3, 9.4, 9.5, 8.0, 8.5))
        assertTrue(TrendPullbackConfirmation.passes(short, tf, now, SignalAction.SELL, true))
        assertTrue(BitcoinStrategyModel.TREND_PULLBACK_CONFIRMATION.requiresExplicitOptIn)
        assertFalse(BitcoinStrategyModel.TREND_PULLBACK_CONFIRMATION.id in BitcoinStrategyModel.activeStrategyIds)
        assertTrue(BitcoinStrategyModel.TREND_PULLBACK_CONFIRMATION.neuralLearningEnabled)
    }
    @Test fun `empty inputs cannot generate a trade or pending entry`() {
        val report = IchimokuStrategyEngine.evaluateBitcoinStrategy(
            activeModel = BitcoinStrategyModel.TREND_PULLBACK_CONFIRMATION,
            config = BaseStrategyConfig(), macroCandles = emptyList(), strategyCandles = emptyList(),
            triggerCandles = emptyList(), nowMillis = now,
        )
        assertEquals(StrategyReadinessState.INSUFFICIENT_DATA, report.readiness)
        assertEquals(SignalAction.NO_TRADE, report.action)
        assertFalse(report.isSniperArmedPendingRetest)
        assertEquals(BitcoinStrategyModel.TREND_PULLBACK_CONFIRMATION.id, report.strategyId)
    }
}
