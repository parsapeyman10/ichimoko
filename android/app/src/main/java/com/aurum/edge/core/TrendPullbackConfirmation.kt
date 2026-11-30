package com.aurum.edge.core

import com.aurum.edge.domain.Candle
import com.aurum.edge.domain.Interval
import com.aurum.edge.domain.SignalAction

/** Experimental, unvalidated confirmation for a base signal. Never creates a signal by itself. */
object TrendPullbackConfirmation {
    fun fresh(candles: List<Candle>, interval: Interval, now: Long): Boolean {
        val bar = candles.filter { it.closed }.maxByOrNull { it.time } ?: return false
        if (bar.time < 0 || now < interval.millis || bar.time > now - interval.millis) return false
        return now - (bar.time + interval.millis) < interval.millis * 2
    }

    fun passes(candles: List<Candle>, interval: Interval, now: Long, direction: SignalAction, macroAligned: Boolean): Boolean {
        if (!macroAligned || direction !in listOf(SignalAction.BUY, SignalAction.SELL)) return false
        val bars = candles.filter { it.closed }.sortedBy { it.time }.takeLast(4)
        if (bars.size != 4 || now <= 0 || bars.any {
                it.time < 0 || !it.open.isFinite() || !it.high.isFinite() || !it.low.isFinite() || !it.close.isFinite() ||
                    it.low <= 0 || it.high < maxOf(it.open, it.close) || it.low > minOf(it.open, it.close)
            }) return false
        if (bars.zipWithNext().any { (a, b) -> b.time - a.time != interval.millis }) return false
        val last = bars.last()
        val closeAt = last.time + interval.millis
        if (closeAt > now || now - closeAt >= interval.millis * 2) return false
        val prior = bars.dropLast(1)
        return when (direction) {
            SignalAction.BUY -> prior.any { it.close < it.open } && last.close > prior.maxOf { it.high } && last.close > last.open
            SignalAction.SELL -> prior.any { it.close > it.open } && last.close < prior.minOf { it.low } && last.close < last.open
            else -> false
        }
    }
}
