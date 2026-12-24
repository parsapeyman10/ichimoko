package com.aurum.edge.data

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.json.JSONObject
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class EntryDecisionTraceTest {
    @Test fun `export filters by time and summary counts events`() {
        val context = RuntimeEnvironment.getApplication()
        File(context.filesDir, "entry_decisions.jsonl").delete()
        File(context.filesDir, "entry_decisions.previous.jsonl").delete()
        EntryDecisionTrace.record(context, 1000, "XAU/USD", "base", "5m", 500, "ENTRY_SAFETY", "test")
        EntryDecisionTrace.record(context, 2000, "XAU/USD", "base", "5m", 500, "OPENED", "tradeId=1")
        val result = EntryDecisionTrace.export(context, 1000, 2000)
        assertEquals(1, result.lines().count { it.isNotBlank() })
        val counts = JSONObject(EntryDecisionTrace.summarize(result)).getJSONObject("eventCounts")
        assertEquals(1, counts.getInt("ENTRY_SAFETY")); assertFalse(counts.has("OPENED"))
    }
}
