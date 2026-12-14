package com.aurum.edge.core

import kotlinx.serialization.Serializable

/** Audit of observations in the selected journal only, never claims model training or counterfactual outcomes. */
object NeuralTraceReport {
    @Serializable data class Bucket(val label: String, val count: Int, val wins: Int, val meanPredicted: Double?, val actualWinRate: Double?)
    @Serializable data class Report(
        val schema: String = "aurum.neural.trace.audit.v1",
        val total: Int, val closed: Int, val entryObservationPresent: Int, val entryObservationValid: Int,
        val closedDecisiveValid: Int, val signalBarPresent: Int, val observedExcursions: Int,
        val recordedStopEvents: Int, val gaugeRebuilt: Int, val marketStateKnown: Int,
        val meanProbability: Double?, val winRate: Double?, val brierScore: Double?,
        val meanPredictedR: Double?, val meanRealizedR: Double?, val rSampleCount: Int,
        val buckets: List<Bucket>, val warningsFa: List<String>,
    )
    fun build(trades: List<PaperTrade>): Report {
        val valid = trades.filter { t -> t.neuralEntryObservation?.let { it.isUsableFor(t.openedAt) && it.signalBarTime == t.signalBarTime } == true }
        val decisive = valid.filter { !it.isOpen && it.pnlUsd?.isFinite() == true && it.pnlUsd != 0.0 }
        fun mean(xs: List<Double>) = xs.takeIf { it.isNotEmpty() }?.average()
        val r = decisive.filter { it.fixedRiskUsd.isFinite() && it.fixedRiskUsd > 0.0 }
        val buckets = (0..4).map { i ->
            val list = decisive.filter { t -> val p = t.neuralEntryObservation!!.predictedWinProbability; p >= i * 0.2 && (p < (i+1) * 0.2 || (i == 4 && p == 1.0)) }
            val wins = list.count { it.pnlUsd!! > 0 }
            Bucket("${i*20}-${(i+1)*20}%", list.size, wins, mean(list.map { it.neuralEntryObservation!!.predictedWinProbability }),
                if (list.isEmpty()) null else wins.toDouble() / list.size)
        }
        return Report(total = trades.size, closed = trades.count { !it.isOpen },
            entryObservationPresent = trades.count { it.neuralEntryObservation != null }, entryObservationValid = valid.size,
            closedDecisiveValid = decisive.size, signalBarPresent = trades.count { (it.signalBarTime ?: 0) > 0 },
            observedExcursions = trades.count { it.observedMfeR != null && it.observedMaeR != null },
            recordedStopEvents = trades.count { it.stopObservations.isNotEmpty() }, gaugeRebuilt = trades.count { it.techSnapshotRebuilt },
            marketStateKnown = trades.count { it.stateEr14 >= 0 && it.stateEr14.isFinite() },
            meanProbability = mean(decisive.map { it.neuralEntryObservation!!.predictedWinProbability }),
            winRate = if (decisive.isEmpty()) null else decisive.count { it.pnlUsd!! > 0 }.toDouble()/decisive.size,
            brierScore = mean(decisive.map { t -> val e = t.neuralEntryObservation!!.predictedWinProbability - if (t.pnlUsd!! > 0) 1.0 else 0.0; e * e }),
            meanPredictedR = mean(r.map { it.neuralEntryObservation!!.expectedR }),
            meanRealizedR = mean(r.map { it.pnlUsd!! / it.fixedRiskUsd }), rSampleCount = r.size, buckets = buckets,
            warningsFa = listOf("فقط معاملات خروجی؛ سیگنال‌های ردشده و وزن‌ها و وضعیت فعلی شبکه در این گزارش نیستند.",
                "صحت ساختاری پیش‌بینی اثبات ثبت یا یادگیری در دفتر شبکه نیست؛ بدون نسخهٔ مدل نمی‌توان استقلال آزمون را ثابت کرد.",
                "بازه بر اساس تاریخ ورود UTC است؛ معاملات صفر از آمار برد/باخت و R این گزارش حذف شده‌اند.",
                "تیک‌های مشاهده‌شده ممکن است ناقص باشند؛ سنجش بازسازی‌شده معادل ثبت زمان ورود نیست.",
                "آمار توصیفی است، انتخاب‌شدگی و هم‌پوشانی دارند و مجوز تغییر رفتار یا تضمین سود نیست."))
    }
}
