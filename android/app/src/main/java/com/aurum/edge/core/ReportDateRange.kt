package com.aurum.edge.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Inclusive UTC calendar days of entry; open and backtest rows are retained. */
object ReportDateRange {
    fun select(trades: List<PaperTrade>, from: LocalDate, through: LocalDate, currentIds: Set<String>? = null): List<PaperTrade> {
        require(!through.isBefore(from)) { "تاریخ پایان پیش از شروع است" }
        val start = from.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val end = through.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        return trades.filter { it.openedAt in start until end && (currentIds == null || it.strategyId in currentIds) }
    }
}
