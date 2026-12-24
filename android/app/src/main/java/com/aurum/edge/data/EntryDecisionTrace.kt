package com.aurum.edge.data

import android.content.Context
import java.io.File
import org.json.JSONObject

/** Best-effort bounded diagnostics, not an exhaustive record of all signals or execution proof. */
object EntryDecisionTrace {
    private const val LIMIT = 2_000_000L
    private fun file(context: Context) = File(context.filesDir, "entry_decisions.jsonl")
    @Synchronized fun record(context: Context, at: Long, symbol: String, strategy: String, timeframe: String,
                             signalAt: Long?, stage: String, detail: String) {
        runCatching {
            val f = file(context)
            if (f.exists() && f.length() > LIMIT) {
                val old = File(context.filesDir, "entry_decisions.previous.jsonl")
                f.copyTo(old, overwrite = true); f.writeText("")
            }
            val row = JSONObject().put("atUtcMs", at).put("symbol", symbol.take(40)).put("strategyId", strategy.take(120))
                .put("timeframe", timeframe.take(16)).put("signalBarTime", signalAt ?: JSONObject.NULL)
                .put("stage", stage.take(80)).put("detail", detail.take(500))
            f.appendText(row.toString() + "\n", Charsets.UTF_8)
        }
    }
    fun summarize(jsonl: String): String {
        val stages = sortedMapOf<String, Int>()
        var invalid = 0
        jsonl.lineSequence().filter { it.isNotBlank() }.forEach { line ->
            val stage = runCatching { JSONObject(line).getString("stage") }.getOrNull()
            if (stage.isNullOrBlank()) invalid++ else stages[stage] = (stages[stage] ?: 0) + 1
        }
        val counts = JSONObject()
        stages.forEach { (stage, count) -> counts.put(stage, count) }
        return JSONObject().put("schema", "aurum.entry.trace.summary.v1").put("eventCounts", counts)
            .put("invalidRecords", invalid).put("warningFa", "شمارش رویداد است نه سیگنال یکتا؛ ثبت محدود و ناقص است و فقط اولین گیت طی‌شده یا گزارش‌شده را نشان می‌دهد.")
            .toString(2)
    }
    @Synchronized fun export(context: Context, fromMs: Long, untilMs: Long): String = buildString {
        listOf(File(context.filesDir, "entry_decisions.previous.jsonl"), file(context)).forEach { f ->
            if (f.isFile) f.forEachLine { line ->
                val timestamp = runCatching { JSONObject(line).getLong("atUtcMs") }.getOrNull()
                if (timestamp != null && timestamp in fromMs until untilMs) append(line).append('\n')
            }
        }
    }
}
