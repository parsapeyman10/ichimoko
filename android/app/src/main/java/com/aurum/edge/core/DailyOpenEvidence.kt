package com.aurum.edge.core

import com.aurum.edge.domain.Candle
import com.aurum.edge.domain.Interval
import com.aurum.edge.domain.SignalAction
import java.time.Instant
import java.time.ZoneId

/** Research definitions using closed bars only. Not a signal, proof of liquidity, or a profit guarantee. */
object DailyOpenEvidence {
    data class Evidence(val status: String, val textFa: String)
    fun describe(candles: List<Candle>, interval: Interval, now: Long, direction: SignalAction): String =
        evaluate(candles, interval, now, direction).textFa

    fun evaluate(candles: List<Candle>, interval: Interval, now: Long, direction: SignalAction): Evidence {
        fun unknown(reason: String) = Evidence("UNKNOWN", "AMD نامعلوم: $reason")
        if (direction != SignalAction.BUY && direction != SignalAction.SELL) return unknown("جهت ندارد")
        if (now <= 0) return unknown("زمان نامعتبر")
        val zone = ZoneId.of("America/New_York")
        val start = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        val bars = candles.filter { it.closed && it.time >= start && it.time <= now - interval.millis }.sortedBy { it.time }
        if (bars.isEmpty() || bars.first().time != start || bars.last().time + interval.millis < now - interval.millis * 2 ||
            bars.zipWithNext().any { (a,b) -> b.time - a.time != interval.millis } ||
            bars.any { !it.open.isFinite() || !it.low.isFinite() || !it.high.isFinite() || !it.close.isFinite() ||
                it.low <= 0 || it.high < it.low || it.open !in it.low..it.high || it.close !in it.low..it.high })
            return unknown("کندل آغاز نیویورک، تازگی یا پیوستگی دادهٔ بسته موجود نیست")
        val open = bars.first().open
        val buy = direction == SignalAction.BUY
        val sweep = bars.indexOfFirst { if (buy) it.low < open else it.high > open }
        val recovered = if (buy) bars.last().close > open else bars.last().close < open
        val prefix = "آغاز نیویورک $open · کلوز ${bars.last().close} · عبور خلاف جهت ${if (sweep >= 0) "بله" else "خیر"} · بازگشت ${if (recovered) "بله" else "خیر"}"
        if (sweep < 0) return Evidence("NO_SWEEP", "$prefix · عبور مشاهده نشد")
        // Break only after the sweep bar. Prior three bars include the sweep; no intrabar ordering is inferred.
        val breakIndex = ((sweep + 1).coerceAtLeast(3) until bars.size).firstOrNull { i ->
            val previous = bars.subList(i - 3, i)
            if (buy) bars[i].close > previous.maxOf { it.high } else bars[i].close < previous.minOf { it.low }
        } ?: return Evidence("WAIT_BREAK", "$prefix · شکست کلوز سه کندل پس از عبور مشاهده نشد")
        // Classical three-candle gap, with its final bar at or after the break. No price threshold inferred.
        val gapIndex = (breakIndex.coerceAtLeast(2) until bars.size).firstOrNull { i ->
            if (buy) bars[i].low > bars[i-2].high else bars[i].high < bars[i-2].low
        } ?: return Evidence("WAIT_FVG", "$prefix · شکست بسته ثبت شد؛ شکاف سه‌کندلی پس از آن مشاهده نشد")
        val lower = if (buy) bars[gapIndex-2].high else bars[gapIndex].high
        val upper = if (buy) bars[gapIndex].low else bars[gapIndex-2].low
        // Retest must be a later closed bar; same-bar paths are ambiguous.
        val touched = (gapIndex + 1 until bars.size).any { i -> bars[i].low <= upper && bars[i].high >= lower }
        val status = if (touched) "OBSERVED_RETEST" else "WAIT_RETEST"
        return Evidence(status, "$prefix · شکست بسته ${bars[breakIndex].time} · FVG سه‌کندلی [$lower, $upper] · لمس بعدی ${if (touched) "بله" else "خیر"}؛ شواهد پژوهشی، نه تضمین یا مجوز ورود")
    }
}
