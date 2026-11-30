package com.aurum.edge.core

/** UI scope only. No stored trade, risk calculation, learning or export source is modified. */
object JournalVisibleTrades {
    fun currentIds(customIds: Collection<String>): Set<String> =
        BitcoinStrategyModel.entries.map { it.id }.toSet() + customIds.filter { it.isNotBlank() }

    fun visible(trades: List<PaperTrade>, currentIds: Set<String>, includeHistorical: Boolean): List<PaperTrade> =
        if (includeHistorical) trades else trades.filter { it.isOpen || it.strategyId in currentIds }

    fun hiddenClosedCount(trades: List<PaperTrade>, currentIds: Set<String>): Int =
        trades.count { !it.isOpen && it.strategyId !in currentIds }
}
