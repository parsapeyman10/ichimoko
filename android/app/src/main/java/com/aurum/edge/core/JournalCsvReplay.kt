package com.aurum.edge.core

import java.time.Instant
import java.time.ZoneOffset

/** Descriptive selection of observed trades, not a counterfactual simulator. */
object JournalCsvReplay {
    data class Row(val symbol: String, val strategy: String, val opened: Long, val closed: Long, val pnl: Double, val risk: Double)
    data class Metrics(val count: Int, val wins: Int, val losses: Int, val pf: Double?, val meanR: Double?, val drawdownR: Double)
    data class Result(val before: Metrics, val after: Metrics, val rejected: Int, val skipped: Int)

    // Supports quoted commas, escaped quotes and embedded line breaks. Invalid quoting is rejected.
    fun parse(text: String): List<Row> {
        require(text.length <= 20_000_000) { "فایل بیش از حد بزرگ است" }
        val records = mutableListOf<List<String>>()
        var row = mutableListOf<String>(); val cell = StringBuilder(); var quoted = false; var afterQuote = false; var i = 0
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c == '"') { if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ } else { quoted = false; afterQuote = true } }
                else cell.append(c)
            } else when (c) {
                '"' -> { require(cell.isEmpty() && !afterQuote) { "ساختار CSV نامعتبر است" }; quoted = true }
                ',' -> { row.add(cell.toString()); cell.setLength(0); afterQuote = false }
                '\r', '\n' -> { row.add(cell.toString()); cell.setLength(0); if (row.any { it.isNotEmpty() }) records.add(row); row = mutableListOf(); afterQuote = false; if (c == '\r' && i + 1 < text.length && text[i+1] == '\n') i++ }
                else -> { require(!afterQuote) { "ساختار CSV نامعتبر است" }; cell.append(c) }
            }
            i++
        }
        require(!quoted) { "نقل‌قول CSV بسته نشده است" }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); records.add(row) }
        require(records.isNotEmpty()) { "فایل خالی است" }
        val h = records.first().map { it.removePrefix("\uFEFF").trim().lowercase() }
        fun index(name: String): Int = h.indexOf(name).also { require(it >= 0) { "ستون $name موجود نیست" } }
        val sy = index("symbol"); val st = index("strategy_id"); val op = index("entry_time_ms"); val cl = index("exit_time_ms")
        val pnl = index("pnl_usd"); val risk = index("risk_usd_model"); val origin = index("origin")
        return records.drop(1).mapNotNull { r ->
            fun get(i: Int) = r.getOrNull(i).orEmpty().trim()
            if (get(origin).contains("BACKTEST", ignoreCase = true)) return@mapNotNull null
            val opened = get(op).toLongOrNull() ?: return@mapNotNull null
            val closed = get(cl).toLongOrNull() ?: return@mapNotNull null
            val p = get(pnl).toDoubleOrNull() ?: return@mapNotNull null
            val k = get(risk).toDoubleOrNull() ?: return@mapNotNull null
            if (opened <= 0 || closed < opened || !p.isFinite() || !k.isFinite() || k <= 0 || get(sy).isBlank()) return@mapNotNull null
            Row(get(sy), get(st), opened, closed, p, k)
        }
    }
    private fun metrics(rows: List<Row>): Metrics {
        val sorted = rows.sortedWith(compareBy<Row> { it.closed }.thenBy { it.opened })
        val positive = sorted.sumOf { maxOf(it.pnl, 0.0) }; val negative = -sorted.sumOf { minOf(it.pnl, 0.0) }
        var cumulative = 0.0; var peak = 0.0; var drawdown = 0.0
        sorted.forEach { cumulative += it.pnl / it.risk; peak = maxOf(peak, cumulative); drawdown = maxOf(drawdown, peak - cumulative) }
        return Metrics(sorted.size, sorted.count { it.pnl > 0 }, sorted.count { it.pnl < 0 },
            if (negative > 0) positive / negative else null, sorted.takeIf { it.isNotEmpty() }?.map { it.pnl / it.risk }?.average(), drawdown)
    }
    fun compare(rows: List<Row>): Result {
        val allowed = setOf("XAU/USD", "XAG/USD", "USD/CHF", "EUR/USD")
        val accepted = mutableListOf<Row>()
        rows.sortedWith(compareBy<Row> { it.opened }.thenBy { it.symbol }.thenBy { it.strategy }).forEach { row ->
            val symbol = V1Universe.normalize(row.symbol)
            val hour = Instant.ofEpochMilli(row.opened).atZone(ZoneOffset.UTC).hour
            val live = accepted.filter { it.closed > row.opened }
            if (symbol in allowed && hour in 9 until 15 && live.size < 3 && live.none { V1Universe.normalize(it.symbol) == symbol }) accepted.add(row)
        }
        return Result(metrics(rows), metrics(accepted), rows.size - accepted.size, 0)
    }
}
