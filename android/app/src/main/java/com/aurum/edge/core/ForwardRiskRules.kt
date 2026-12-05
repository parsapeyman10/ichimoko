package com.aurum.edge.core

import java.time.Instant
import java.time.ZoneOffset

/** Pure research policy. Not connected to order execution or persisted preferences yet. */
object ForwardRiskRules {
    data class Preferences(
        val enabled: Boolean = false,
        val positionLimitEnabled: Boolean = false,
        val symbolLimit: Int = 1,
        val totalLimit: Int = 3,
        val cooldownEnabled: Boolean = false,
        val consecutiveStops: Int = 2,
        val cooldownMillis: Long = 60 * 60_000L,
        val dailyLossEnabled: Boolean = false,
        val dailyLossR: Double = 3.0,
        val symbolTiersEnabled: Boolean = false,
        val tiers: Map<String, Double> = mapOf("XAU/USD" to 1.0, "XAG/USD" to 1.0, "USD/CHF" to 1.0, "EUR/USD" to 0.5),
        val blockedSymbols: Set<String> = setOf("GBP/USD", "AUD/USD", "BNB/USDT", "GBP/JPY", "SOL/USDT", "XRP/USDT"),
        val timeEnabled: Boolean = false,
        val startHourUtc: Int = 9,
        val endHourUtcExclusive: Int = 15,
        val strategyEnabled: Boolean = false,
        val blockedStrategies: Set<String> = setOf("DRIVE_BOOKS_1_TO_9", "HIDDEN_CROSS", "COMBO_PATEL_TUTTLE_HOSODA"),
        val maxTargetREnabled: Boolean = false,
        val maxTargetR: Double = 2.3,
    )
    /** Records must be already settled. Null isStop or realizedR means unknown, never inferred. */
    data class Closed(val symbol: String, val closedAt: Long, val isStop: Boolean?, val realizedR: Double?)
    data class Signal(val symbol: String, val strategyId: String, val at: Long, val targetR: Double?)
    data class Decision(val allowed: Boolean, val reason: String, val riskMultiplier: Double?)

    fun evaluate(p: Preferences, signal: Signal, openSymbols: List<String>, history: List<Closed>): Decision {
        if (!p.enabled) return Decision(true, "FEATURE_DISABLED", 1.0)
        if (signal.at <= 0 || p.symbolLimit < 1 || p.totalLimit < 1 || p.consecutiveStops < 1 || p.cooldownMillis < 0 ||
            !p.dailyLossR.isFinite() || p.dailyLossR <= 0 || p.startHourUtc !in 0..23 || p.endHourUtcExclusive !in 1..24 ||
            p.startHourUtc >= p.endHourUtcExclusive || !p.maxTargetR.isFinite() || p.maxTargetR <= 0)
            return Decision(false, "INVALID_CONFIGURATION", null)
        val symbol = V1Universe.normalize(signal.symbol)
        if (symbol.isBlank()) return Decision(false, "UNKNOWN_SYMBOL", null)
        if (p.positionLimitEnabled) {
            if (openSymbols.count { V1Universe.normalize(it) == symbol } >= p.symbolLimit) return Decision(false, "SYMBOL_LIMIT", null)
            if (openSymbols.size >= p.totalLimit) return Decision(false, "TOTAL_LIMIT", null)
        }
        val previous = history.filter { it.closedAt in 1..signal.at && V1Universe.normalize(it.symbol) == symbol }
            .sortedByDescending { it.closedAt }
        if (p.cooldownEnabled && previous.size >= p.consecutiveStops && previous.take(p.consecutiveStops).all { it.isStop == true } &&
            signal.at - previous.first().closedAt < p.cooldownMillis) return Decision(false, "STOP_COOLDOWN", null)
        val day = Instant.ofEpochMilli(signal.at).atZone(ZoneOffset.UTC).toLocalDate()
        val today = history.filter { it.closedAt in 1..signal.at && Instant.ofEpochMilli(it.closedAt).atZone(ZoneOffset.UTC).toLocalDate() == day }
        if (p.dailyLossEnabled) {
            if (today.any { it.realizedR == null || !it.realizedR.isFinite() }) return Decision(false, "DAILY_R_UNKNOWN", null)
            if (today.sumOf { it.realizedR!! } <= -p.dailyLossR) return Decision(false, "DAILY_LOSS", null)
        }
        val multiplier = if (!p.symbolTiersEnabled) 1.0 else {
            if (p.blockedSymbols.any { V1Universe.normalize(it) == symbol }) return Decision(false, "SYMBOL_BLOCKED", null)
            p.tiers.entries.firstOrNull { V1Universe.normalize(it.key) == symbol }?.value
                ?: return Decision(false, "SCAN_ONLY", null)
        }
        if (!multiplier.isFinite() || multiplier <= 0.0 || multiplier > 1.0) return Decision(false, "INVALID_TIER", null)
        val hour = Instant.ofEpochMilli(signal.at).atZone(ZoneOffset.UTC).hour
        if (p.timeEnabled && hour !in p.startHourUtc until p.endHourUtcExclusive) return Decision(false, "OUTSIDE_UTC_WINDOW", null)
        if (p.strategyEnabled && signal.strategyId in p.blockedStrategies) return Decision(false, "STRATEGY_BLOCKED", null)
        if (p.maxTargetREnabled && (signal.targetR == null || !signal.targetR.isFinite() || signal.targetR > p.maxTargetR))
            return Decision(false, "TARGET_R_UNAVAILABLE_OR_ABOVE_CAP", null)
        return Decision(true, "FORWARD_PROFILE_ALLOW", multiplier)
    }
}
