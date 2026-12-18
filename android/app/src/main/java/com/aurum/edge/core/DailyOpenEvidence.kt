package com.aurum.edge.core

import com.aurum.edge.domain.Candle
import com.aurum.edge.domain.Interval
import com.aurum.edge.domain.SignalAction
import java.time.Instant
import java.time.ZoneId

/** Closed-bar observation only: this is not confirmation of ICT AMD, FVG, or a trade signal. */
object DailyOpenEvidence {
    fun describe(candles: List<Candle>, interval: Interval, now: Long, direction: SignalAction): String {
        val start = Instant.ofEpochMilli(now).atZone(ZoneId.of("America/New_York")).toLocalDate()
            .atStartOfDay(ZoneId.of("America/New_York")).toInstant().toEpochMilli()
        val bars = candles.filter { it.closed && it.time >= start && it.time <= now - interval.millis }.sortedBy { it.time }
        if (bars.isEmpty() || bars.first().time != start || bars.last().time + interval.millis < now - interval.millis * 2 ||
            bars.zipWithNext().any { (a,b) -> b.time - a.time != interval.millis } ||
            bars.any { !it.open.isFinite() || !it.low.isFinite() || !it.high.isFinite() || !it.close.isFinite() || it.low <= 0 || it.high < it.low })
            return "AMD نامعلوم: کندل بازشدن نیویورک یا پیوستگی دادهٔ بسته موجود نیست"
        val open = bars.first().open
        if (open <= 0) return "AMD نامعلوم: قیمت آغاز نامعتبر"
        val sweep = when (direction) { SignalAction.BUY -> bars.any { it.low < open }; SignalAction.SELL -> bars.any { it.high > open }; else -> return "AMD نامعلوم: جهت ندارد" }
        val latest = bars.last().close
        val recovered = if (direction == SignalAction.BUY) latest > open else latest < open
        return "مشاهدهٔ روز نیویورک: آغاز $open، کلوز بسته $latest، عبور خلاف جهت ${if (sweep) "بله" else "خیر"}، بازگشت ${if (recovered) "بله" else "خیر"}؛ شکست ساختار/FVG بررسی نشده و تأیید AMD نیست"
    }
}
