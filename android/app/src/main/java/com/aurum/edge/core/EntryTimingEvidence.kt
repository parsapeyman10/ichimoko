package com.aurum.edge.core

import com.aurum.edge.domain.Interval
import java.util.Locale

/** Descriptive only: signalBarTime is a candle open, not a signal publication time. */
object EntryTimingEvidence {
    fun delayAfterBarCloseMs(openedAt: Long, signalBarTime: Long?, interval: Interval): Long? {
        val start = signalBarTime ?: return null
        if (start <= 0 || openedAt <= 0 || start > Long.MAX_VALUE - interval.millis) return null
        val close = start + interval.millis
        return if (openedAt >= close) openedAt - close else null
    }
    fun describe(trade: PaperTrade): String {
        val delay = delayAfterBarCloseMs(trade.openedAt, trade.signalBarTime, trade.interval)
            ?: return "زمان ورود نسبت به بسته‌شدن کندل سیگنال نامعلوم است."
        return "ورود ${String.format(Locale.US, "%.1f", delay / 1000.0)} ثانیه پس از بسته‌شدن کندل سیگنال؛ زمان صدور و سن روند مشخص نیست."
    }
}
