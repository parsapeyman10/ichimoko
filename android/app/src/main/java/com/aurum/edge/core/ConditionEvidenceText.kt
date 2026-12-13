package com.aurum.edge.core

import java.util.Locale

/** Describes existing comparisons; never participates in trading decisions. */
object ConditionEvidenceText {
    fun cloud(label: String, close: Double, bottom: Double, top: Double): String {
        val position = if (close > top) "بالای ابر" else if (close < bottom) "زیر ابر" else "داخل ابر"
        return "$label: $position · کلوز $close · کف $bottom · سقف $top"
    }
    fun order(label: String, buy: Boolean, close: Double, tenkan: Double, kijun: Double, bottom: Double, top: Double, atr: Double): String {
        val priceCheck = if (buy) "کلوز $close > سقف $top" else "کلوز $close < کف $bottom"
        val tkCheck = if (buy) "تنکان $tenkan ≥ کیجون $kijun − ۰٫۰۵ ATR" else "تنکان $tenkan ≤ کیجون $kijun + ۰٫۰۵ ATR"
        val cloudCheck = if (buy) "کیجون $kijun ≥ کف $bottom − ۰٫۱۰ ATR" else "کیجون $kijun ≤ سقف $top + ۰٫۱۰ ATR"
        return "$label: $priceCheck؛ $tkCheck؛ $cloudCheck (ATR=$atr). این آزمون الزام قیمت نسبت به تنکان ندارد."
    }
    fun ratio(rr: Double, reward: Double, risk: Double, obstacleClear: Boolean, usable: Boolean): String {
        val fraction = if (risk > 0 && risk.isFinite() && reward.isFinite()) String.format(Locale.US, "%.2f", reward / risk) else "نامعلوم"
        val obstacle = if (obstacleClear) "فضای مانع: کافی یا مانع شناسایی نشد" else "فضای مانع: ناکافی"
        val plan = if (usable) "پلن نگهبان قابل استفاده" else "پلن خام/غیرقابل استفاده؛ عدد R:R پیشنهادی است"
        return "R:R گزارش‌شده 1:$rr؛ فاصله هدف $reward تقسیم بر فاصله ریسک $risk = $fraction؛ $obstacle؛ $plan"
    }
}
