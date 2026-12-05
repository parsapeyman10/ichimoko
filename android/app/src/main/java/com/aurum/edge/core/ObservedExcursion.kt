package com.aurum.edge.core

/** Observed ticks only, not a complete market path; missing quotes and process outages create gaps. */
object ObservedExcursion {
    fun update(trade: PaperTrade, tick: PriceTick, now: Long): PaperTrade {
        if (!trade.isOpen || tick.at <= trade.openedAt || tick.at > now || !TradeQuotePolicy.accepts(tick, now) ||
            !trade.fixedRiskUsd.isFinite() || trade.fixedRiskUsd <= 0.0 ||
            (trade.excursionLastQuoteAt != null && tick.at < trade.excursionLastQuoteAt)) return trade
        val pnl = RiskAndCalendarEngine.computeExitPnlUsd(trade, tick.price).second
        val r = pnl / trade.fixedRiskUsd
        if (!r.isFinite()) return trade
        return trade.copy(
            observedMfeR = maxOf(trade.observedMfeR ?: 0.0, r, 0.0),
            observedMaeR = maxOf(trade.observedMaeR ?: 0.0, -r, 0.0),
            excursionLastQuoteAt = tick.at,
            excursionFirstQuoteAt = trade.excursionFirstQuoteAt ?: tick.at,
        )
    }
}
