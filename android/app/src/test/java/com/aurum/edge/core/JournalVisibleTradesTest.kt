package com.aurum.edge.core

import com.aurum.edge.domain.Interval
import com.aurum.edge.domain.SignalAction
import org.junit.Assert.*
import org.junit.Test

class JournalVisibleTradesTest {
    private fun trade(id: String, strategy: String, open: Boolean, origin: String = PaperTrade.ORIGIN_LIVE) = PaperTrade(
        id = id, symbol = "EUR/USD", interval = Interval.M5, action = SignalAction.BUY,
        entry = 1.0, stopLoss = 0.9, takeProfit = 1.2, confidence = 80.0, riskReward = 2.0,
        openedAt = 1000, closedAt = if (open) null else 2000, pnlUsd = if (open) null else 5.0,
        strategyId = strategy, origin = origin,
    )

    @Test fun `retired closed trades are only hidden in default view and open positions remain visible`() {
        val current = BitcoinStrategyModel.BASE_ICHIMOKU.id
        val data = listOf(trade("a", current, false), trade("b", "OLD_COMBINATION", false),
            trade("c", "OLD_COMBINATION", true), trade("d", "custom-1", false),
            trade("e", "", false), trade("f", BitcoinStrategyModel.KANE_ML_FIB_SYNERGY.id, false))
        val ids = JournalVisibleTrades.currentIds(listOf("custom-1"))
        val shown = JournalVisibleTrades.visible(data, ids, false)
        assertEquals(listOf("a", "c", "d", "f"), shown.map { it.id })
        assertEquals(2, JournalVisibleTrades.hiddenClosedCount(data, ids))
        assertEquals(data, JournalVisibleTrades.visible(data, ids, true))
        assertEquals(6, data.size) // no deletion or modification of underlying trades
    }
    @Test fun `configured strategies count even if temporarily disabled and removed customs are archived`() {
        val trade = trade("a", "custom-1", false)
        assertEquals(listOf(trade), JournalVisibleTrades.visible(listOf(trade), JournalVisibleTrades.currentIds(listOf("custom-1")), false))
        assertTrue(JournalVisibleTrades.visible(listOf(trade), JournalVisibleTrades.currentIds(emptyList()), false).isEmpty())
        assertEquals(listOf(trade), JournalVisibleTrades.visible(listOf(trade), JournalVisibleTrades.currentIds(emptyList()), true))
    }
}
