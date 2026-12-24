package com.aurum.edge.data

import android.content.Context
import com.aurum.edge.core.PaperTrade
import com.aurum.edge.core.SessionPerformanceReport
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.serialization.json.Json
import org.json.JSONObject

/** Date scope applies to entry timestamps, never to unfilterable raw archives or current neural state. */
object DatedJournalExport {
    fun create(context: Context, trades: List<PaperTrade>, from: LocalDate, through: LocalDate, currentOnly: Boolean): File {
        val folder = File(context.cacheDir, "exports").apply { mkdirs() }
        val now = System.currentTimeMillis()
        val report = File.createTempFile("dated_report_", ".zip", folder)
        val output = File(folder, "Aurum_Dated_Journal_${now}.zip")
        try {
            ZipOutputStream(report.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("strategy_experiment_report.json"))
                val json = Json { encodeDefaults = true }
                zip.write(json.encodeToString(SessionPerformanceReport.Report.serializer(), SessionPerformanceReport.build(trades)).toByteArray())
                zip.closeEntry()
            }
            val temp = File.createTempFile("dated_session_", ".zip", folder)
            try {
                SessionResearchExport.writeBundle(temp, trades, report, now)
                java.util.zip.ZipFile(temp).use { source ->
                    ZipOutputStream(output.outputStream().buffered()).use { zip ->
                        for (name in listOf("journal_trades.csv", "journal_trades.jsonl", "strategy_experiment_report.json")) {
                            val entry = source.getEntry(name) ?: error("missing $name")
                            zip.putNextEntry(ZipEntry(name)); source.getInputStream(entry).use { it.copyTo(zip) }; zip.closeEntry()
                        }
                        zip.putNextEntry(ZipEntry("neural_trace_audit.json"))
                        val audit = com.aurum.edge.core.NeuralTraceReport.build(trades)
                        val auditJson = Json { prettyPrint = true; encodeDefaults = true }
                        zip.write(auditJson.encodeToString(com.aurum.edge.core.NeuralTraceReport.Report.serializer(), audit).toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                        zip.putNextEntry(ZipEntry("symbol_calibration_preview.json"))
                        val preview = org.json.JSONArray()
                        for (symbol in com.aurum.edge.core.V1Universe.allSymbols) {
                            val c = com.aurum.edge.core.ProspectiveSymbolCalibration.select(trades, symbol, now)
                            preview.put(JSONObject().put("symbol", symbol).put("status", if (c == null) "INSUFFICIENT_OR_UNVALIDATED" else "VALIDATED_HISTORICAL_CANDIDATE")
                                .put("strategy", c?.strategyId ?: JSONObject.NULL).put("startHourUtc", c?.startHourUtc ?: JSONObject.NULL)
                                .put("endHourUtcExclusive", c?.startHourUtc?.plus(4) ?: JSONObject.NULL)
                                .put("trainDays", c?.trainDays ?: JSONObject.NULL).put("validationDays", c?.validationDays ?: JSONObject.NULL)
                                .put("trainMeanR", c?.trainMeanR ?: JSONObject.NULL).put("validationMeanR", c?.validationMeanR ?: JSONObject.NULL))
                        }
                        zip.write(JSONObject().put("asOfUtcMs", now)
                            .put("featureEnabled", SymbolCalibrationPreferences.enabled(context))
                            .put("scope", "selected journal only, not necessarily current execution state")
                            .put("warningFa", "پیش‌نمایش صرفاً بر مبنای معاملات انتخاب‌شده در این خروجی است؛ تصمیم واقعی از کل ژورنال در لحظه ورود استفاده می‌کند. اعتبارسنجی تکراری مستقل نهایی نیست، سود تضمین نمی‌شود.")
                            .put("candidates", preview).toString(2).toByteArray(Charsets.UTF_8)); zip.closeEntry()
                        zip.putNextEntry(ZipEntry("entry_decisions.jsonl"))
                        val fromMs = from.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
                        val untilMs = through.plusDays(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
                        val decisions = EntryDecisionTrace.export(context, fromMs, untilMs)
                        zip.write(decisions.toByteArray(Charsets.UTF_8)); zip.closeEntry()
                        zip.putNextEntry(ZipEntry("entry_decision_summary.json"))
                        zip.write(EntryDecisionTrace.summarize(decisions).toByteArray(Charsets.UTF_8)); zip.closeEntry()
                        zip.putNextEntry(ZipEntry("scope.json"))
                        zip.write(JSONObject().put("fromUtc", from.toString()).put("throughUtcInclusive", through.toString())
                            .put("dateField", "openedAt").put("currentStrategiesOnly", currentOnly).put("tradeCount", trades.size)
                            .put("warningsFa", "فقط معاملات با تاریخ ورود در بازه UTC؛ اطلاعات شبکه، حافظه و آرشیو خام که تاریخ و استراتژی قابل تفکیک ندارند حذف شده‌اند. رویدادهای تصمیم بر اساس زمان رویداد UTC، برای همهٔ استراتژی‌ها هستند و محدود به فیلتر معامله نیستند؛ ثبتشان بهترین‌تلاش، محدود و ناقص است. اطلاعات ثبت‌نشده بازسازی نمی‌شود. فایل بدون رمز است.")
                            .toString(2).toByteArray()); zip.closeEntry()
                    }
                }
            } finally { temp.delete() }
        } catch (e: Exception) { output.delete(); throw e } finally { report.delete() }
        return output
    }
}
