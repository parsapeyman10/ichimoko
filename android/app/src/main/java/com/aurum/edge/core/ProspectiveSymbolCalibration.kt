package com.aurum.edge.core

import java.time.Instant
import java.time.ZoneOffset

/** Opt-in historical routing, not neural learning, not a guarantee or an independent final test. */
object ProspectiveSymbolCalibration {
    private const val DAY = 86_400_000L
    data class Candidate(val strategyId: String, val startHourUtc: Int, val trainDays: Int, val validationDays: Int,
                         val trainMeanR: Double, val validationMeanR: Double)
    /** Earliest eligible transaction per UTC day/group prevents repeated clustered fills inflating sample size. */
    fun select(trades: List<PaperTrade>, symbol: String, now: Long): Candidate? {
        if (now <= 90 * DAY) return null
        val split = now - 30 * DAY
        val sym = V1Universe.normalize(symbol)
        val eligible = trades.asSequence().filter { t ->
            !t.isOpen && !t.isBacktest && V1Universe.normalize(t.symbol) == sym && t.strategyId.isNotBlank() &&
                t.openedAt >= now - 120 * DAY && t.openedAt < now && (t.closedAt ?: now) <= now &&
                t.fixedRiskUsd.isFinite() && t.fixedRiskUsd > 0 && t.pnlUsd?.isFinite() == true &&
                t.neuralEntryObservation?.let { it.isUsableFor(t.openedAt) && it.signalBarTime == t.signalBarTime } == true
        }.sortedBy { it.openedAt }.toList()
        fun key(t: PaperTrade): Pair<String, Int> = t.strategyId to (Instant.ofEpochMilli(t.openedAt).atZone(ZoneOffset.UTC).hour / 4 * 4)
        fun daily(items: List<PaperTrade>): List<PaperTrade> = items.distinctBy { Instant.ofEpochMilli(it.openedAt).atZone(ZoneOffset.UTC).toLocalDate() }
        val training = eligible.filter { (it.closedAt ?: now) < split }.groupBy(::key)
        val top = training.mapNotNull { (k,v) ->
            val days = daily(v)
            if (days.size < 12) null else Triple(k, days, days.map { it.pnlUsd!! / it.fixedRiskUsd }.average())
        }.filter { it.third > 0.0 }.sortedWith(compareByDescending<Triple<Pair<String,Int>, List<PaperTrade>, Double>> { it.third }.thenBy { it.first.first }.thenBy { it.first.second }).firstOrNull() ?: return null
        // A position opened before the split is excluded from validation to avoid period leakage.
        val validation = daily(eligible.filter { it.openedAt >= split && key(it) == top.first })
        if (validation.size < 6) return null
        val mean = validation.map { it.pnlUsd!! / it.fixedRiskUsd }.average()
        if (!mean.isFinite() || mean <= 0.0) return null
        return Candidate(top.first.first, top.first.second, top.second.size, validation.size, top.third, mean)
    }
    fun allows(candidate: Candidate?, strategy: String, now: Long): Boolean {
        if (candidate == null) return true
        val hour = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).hour
        return candidate.strategyId == strategy && hour in candidate.startHourUtc until candidate.startHourUtc + 4
    }
}
