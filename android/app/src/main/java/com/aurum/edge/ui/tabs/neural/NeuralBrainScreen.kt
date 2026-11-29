package com.aurum.edge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurum.edge.core.BitcoinStrategyModel
import com.aurum.edge.core.ImprovementNotePriority
import com.aurum.edge.core.MasterIchimokuTradingAssistant
import com.aurum.edge.core.V1Universe
import com.aurum.edge.domain.Interval
import com.aurum.edge.domain.SignalAction
import com.aurum.edge.ui.components.Pill
import com.aurum.edge.ui.components.SectionCard
import com.aurum.edge.ui.components.StatTile
import com.aurum.edge.ui.components.formatDateTime
import com.aurum.edge.ui.theme.AurumColors
import java.util.Locale

@Composable
fun NeuralBrainScreen(
    viewModel: AurumViewModel,
) {
    val neuralState by viewModel.neuralState.collectAsStateWithLifecycle()
    val assistantEvidence by viewModel.assistantEvidenceFa.collectAsStateWithLifecycle()
    val allStrategyLearningFa by viewModel.allStrategyLearningFa.collectAsStateWithLifecycle()
    val neuralJournalCalibrationFa by viewModel.neuralJournalCalibrationFa.collectAsStateWithLifecycle()
    val dualReports by viewModel.dualSymbolStrategyReports.collectAsStateWithLifecycle()
    val trades by viewModel.trades.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val pinnedNotes by MasterIchimokuTradingAssistant.pinnedNotes.collectAsStateWithLifecycle()

    var neuralPage by rememberSaveable { mutableStateOf("یادگیری") }
    var assistantSymbol by rememberSaveable { mutableStateOf(V1Universe.allSymbols.first()) }
    var assistantTfLabel by rememberSaveable { mutableStateOf(Interval.M15.label) }

    val assistantInterval = if (assistantTfLabel == Interval.M5.label) Interval.M5 else Interval.M15

    // This tab derives live coaching and post-trade lessons from large candle/trade histories.
    // In particular, generating improvement notes reads the on-device CandleVault. Never run
    // either calculation from composition: on mid-range devices this used to freeze the UI.
    val coaching by produceState<com.aurum.edge.core.MasterIchimokuSymbolCoaching?>(
        initialValue = null,
        assistantSymbol,
        assistantInterval,
        dualReports,
    ) {
        delay(120L) // coalesce bursts of live report updates before starting CPU work
        value = withContext(Dispatchers.Default) {
            MasterIchimokuTradingAssistant.analyzeSymbolWithMasterMethod(
                symbol = assistantSymbol,
                dualReport = dualReports[assistantSymbol],
                focusedInterval = assistantInterval,
            )
        }
    }
    val improvementNotes by produceState<List<com.aurum.edge.core.IchimokuImprovementNote>?>(
        initialValue = null,
        trades,
        dualReports,
        settings.baseStrategyConfig,
        pinnedNotes,
    ) {
        delay(250L) // debounce frequent journal/live-state emissions
        value = withContext(Dispatchers.IO) {
            MasterIchimokuTradingAssistant.generateActionableImprovementNotes(
                trades = trades,
                dualReports = dualReports,
                currentConfig = settings.baseStrategyConfig,
            )
        }
    }

    val visibleImprovementNotes = improvementNotes.orEmpty()
    val coachingResult = coaching

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val rateReview = remember(trades) { com.aurum.edge.core.WinRateReview.calculate(trades) }
        val riskNow = com.aurum.edge.core.ProfitRiskPolicy.riskUsd(trades, settings.accountBalance)
        val rateText = rateReview.ratePct?.let { String.format(Locale.US, "%.1f٪", it) } ?: "نامعلوم"
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp)).background(AurumColors.SurfaceAlt).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("🧠 خروجی مدیریت و پایش", color = AurumColors.Gold, fontWeight = FontWeight.SemiBold)
            Text("معاملات آموخته‌شده: ${neuralState.totalLearnedTrades} · گیت عصبی: ${if (neuralState.isGateActive) "فعال" else "غیرفعال"}", color = AurumColors.TextPrimary, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("اجازهٔ منع ورود خودکار توسط شبکه", modifier = Modifier.weight(1f), color = AurumColors.TextPrimary, fontSize = 11.sp)
                Switch(checked = neuralState.gateUserActivationEnabled,
                    onCheckedChange = { viewModel.setNeuralGateUserActivation(it) })
            }
            Text("یادگیری مستقل است؛ ورود دستی و روش‌های مستثنا تحت این گیت نیستند. گیت ممکن است فرصت سودده را هم رد کند.", color = AurumColors.TextSecondary, fontSize = 10.sp)
            Text(neuralState.gatePolicySummaryFa, color = AurumColors.TextSecondary, fontSize = 10.sp)
            Text("ریسک محاسبه‌شدهٔ معاملهٔ بعدی: ${String.format(Locale.US, "%.2f", riskNow)} دلار؛ فرمول مستقل از گیت عصبی است.", color = AurumColors.TextSecondary, fontSize = 11.sp)
            Text("نرخ برد: $rateText · ${rateReview.wins} برد، ${rateReview.losses} باخت، ${rateReview.flat} سربه‌سر · خالص ${String.format(Locale.US, "%+.2f", rateReview.netUsd)} دلار", color = AurumColors.TextPrimary, fontSize = 11.sp)
            Text(when {
                rateReview.samples < 30 -> "برای بازنگری حداقل ۳۰ برد یا باخت بسته لازم است."
                rateReview.needsReview -> "نرخ برد زیر هدف ۶۵٪ است؛ بازنگری پیشنهاد می‌شود، بدون تغییر خودکار."
                else -> "نرخ نمونه به ۶۵٪ رسیده؛ عملکرد آینده تضمین نمی‌شود."
            }, color = if (rateReview.needsReview) Color(0xFFFF8A80) else AurumColors.TextSecondary, fontSize = 11.sp)
            Text("معاملات باز و بک‌تست و سربه‌سر در نرخ برد شمارش نمی‌شوند؛ این آمار ژورنال، اثبات اثر گیت عصبی نیست.", color = AurumColors.TextSecondary, fontSize = 10.sp)
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(listOf("یادگیری", "دستیار"), listOf("تحلیل پیشرفته", "خروجی")).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { label ->
                        OutlinedButton(onClick = { neuralPage = label }, modifier = Modifier.weight(1f)) {
                            Text(if (neuralPage == label) "✓ $label" else label, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }
            Text(when (neuralPage) {
                "یادگیری" -> "وضعیت شبکه، یادگیری و درس‌های معاملات"
                "دستیار" -> "تحلیل نمادها، پیشنهادها و کنترل دستیار"
                "تحلیل پیشرفته" -> "جزئیات فنی شبکه و تحلیل‌ها"
                else -> "دریافت و کپی گزارش‌های شبکه"
            }, color = AurumColors.TextSecondary, fontSize = 10.sp)
        }

        if (neuralPage == "یادگیری") {
        // 🧠 عمق یادگیری: شبکهٔ ۱۸۰حالتی (فاز × سشن × نوسان × دالان R) از معامله‌های واقعی
        NeuralDepthCard(trades = trades, settings = settings)

        // 🧾 «دلیل برد و دلیل باخت»: کدام حالت‌های بازار با برد و کدام‌ها با باخت همراه بوده‌اند.
        TradeOutcomeReasonCard(trades = trades)

        }
        if (neuralPage == "خروجی") {
        // ── نوار خروجی فوری PDF تمام دیتاهای هوش مصنوعی و رگرسیون پارامترها ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AurumColors.SurfaceAlt)
                .border(1.dp, AurumColors.Gold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                    text = "📄 مرکز خروجی PDF کامل هوش مصنوعی و رگرسیون",
                    style = MaterialTheme.typography.labelMedium,
                    color = AurumColors.Gold,
                    fontWeight = FontWeight.Bold,
                )
                Pill(
                    text = "هدف خالص: ۲ تا ۳R",
                    color = AurumColors.Green,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { viewModel.exportFullAiAndNeuralDataPdf(shareAfterExport = true) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AurumColors.Gold,
                        contentColor = Color.Black,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "🧠📄 خروجی PDF کامل تمام دیتاهای هوش مصنوعی",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                // فقط یک خروجی PDF: داده‌های هوش مصنوعی و رگرسیون.
            }
            // ── کپی تمام توضیحات هوش عصبی در کلیپ‌بورد ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { viewModel.copyNeuralBrainFullReport() },
                    modifier = Modifier.weight(1f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AurumColors.Gold.copy(alpha = 0.6f)),
                ) {
                    Text(
                        text = "📋 کپی کل توضیحات",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AurumColors.Gold,
                        maxLines = 1,
                    )
                }
                OutlinedButton(
                    onClick = { viewModel.copyNeuralBrainQuickSummary() },
                    modifier = Modifier.weight(1f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AurumColors.Cyan.copy(alpha = 0.6f)),
                ) {
                    Text(
                        text = "📋 کپی خلاصهٔ وضعیت",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AurumColors.Cyan,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = "هر کارت دکمهٔ «📋 کپی» دارد؛ با آن، متن توضیح همان بخش در کلیپ‌بورد ذخیره می‌شود و می‌توانید در پیام‌رسان یا یادداشت بچسبانید.",
                style = MaterialTheme.typography.labelSmall,
                color = AurumColors.TextSecondary,
                lineHeight = 16.sp,
            )
        }

        }
        if (neuralPage == "دستیار") {
        // ── معامله‌گر هوشمند: پیش‌بینی شرایط + خودترمیمی + ماتریس برتری (اول از همه) ──
        com.aurum.edge.ui.components.AiTraderDashboardSection(
            viewModel = viewModel,
            initiallyExpanded = false,
        )

        // ── پنل «زمان‌بندی سشن و خروج هوشمند» — یادگیری چقدر زودتر بستن ──────────────
        SectionCard(
            title = "🕒 زمان‌بندی سشن و یادگیری زمان خروج (چقدر زودتر ببندیم؟)",
            onCopy = { viewModel.copyNeuralBrainSection("sessionexit") },
            subtitle = "باندیت چندبازویی ε-greedy روی گزینه‌های ۰ تا ۴۵ دقیقه؛ پاداش = دلار نجات‌یافته نسبت به نگه‌داشتن پوزیشن تا بازگشایی بازار",
            initiallyExpanded = false,
        ) {
            val sessionEstimates by viewModel.sessionExitEstimates.collectAsStateWithLifecycle()
            val sessionNote by viewModel.sessionExitLearningNote.collectAsStateWithLifecycle()
            com.aurum.edge.ui.components.SessionExitPanel(
                estimates = sessionEstimates,
                lastLearningNote = sessionNote,
            )
        }

        }
        if (neuralPage == "تحلیل پیشرفته") {
        // ── پنل رگرسیون ماتریسی پارامترها با بهترین متود روز دنیا (Ridge L2 + Huber Robust IRLS + Walk-Forward CV) ──
        SectionCard(
            title = "📐 پنل تحلیل اکتشافی پارامترها",
            onCopy = { viewModel.copyNeuralBrainSection("regression") },
            subtitle = "محاسبهٔ اکتشافی روی نمونه‌های حافظه؛ آزمون مستقل نیست و تنظیمات را تغییر نمی‌دهد.",
            initiallyExpanded = false,
        ) {
            val regReport = neuralState.autoTunedParameters.latestRegressionReport
            var regStrategyId by rememberSaveable { mutableStateOf("ALL") }
            var selectedLambda by rememberSaveable { mutableStateOf(0.25) }
            var selectedHuberDelta by rememberSaveable { mutableStateOf(1.35) }
            var showRegParamsTable by rememberSaveable { mutableStateOf(false) }
            var showRegSlopesTable by rememberSaveable { mutableStateOf(false) }
            var showSlAuditDrawer by rememberSaveable { mutableStateOf(false) }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "۱. انتخاب استراتژی هدف برای رگرسیون ماتریسی:",
                    style = MaterialTheme.typography.labelSmall,
                    color = AurumColors.Gold,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val isAllSel = regStrategyId == "ALL"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isAllSel) AurumColors.Gold else AurumColors.SurfaceAlt)
                            .border(1.dp, if (isAllSel) AurumColors.Gold else AurumColors.Border, RoundedCornerShape(8.dp))
                            .clickable { regStrategyId = "ALL" }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "🌐 تمام استراتژی‌های مشمول یادگیری (جامع)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isAllSel) Color.Black else AurumColors.TextPrimary,
                        )
                    }
                    BitcoinStrategyModel.neuralLearningModels.forEach { model ->
                        val isSel = regStrategyId == model.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSel) AurumColors.Gold else AurumColors.SurfaceAlt)
                                .border(1.dp, if (isSel) AurumColors.Gold else AurumColors.Border, RoundedCornerShape(8.dp))
                                .clickable { regStrategyId = model.id }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = model.badgeFa,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) Color.Black else AurumColors.TextPrimary,
                            )
                        }
                    }
                }

                // تنظیم ابرپارامترهای رگرسیون Ridge L2 و Huber IRLS
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "ضریب منظم‌سازی Ridge L2 (λ):",
                        style = MaterialTheme.typography.labelSmall,
                        color = AurumColors.TextSecondary,
                    )
                    listOf(0.10, 0.25, 0.50).forEach { lam ->
                        Pill(
                            text = "λ=$lam",
                            color = if (kotlin.math.abs(selectedLambda - lam) < 0.01) AurumColors.Cyan else AurumColors.TextMuted,
                            modifier = Modifier.clickable { selectedLambda = lam },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "آستانه مقاوم Huber (δ):",
                        style = MaterialTheme.typography.labelSmall,
                        color = AurumColors.TextSecondary,
                    )
                    listOf(1.00, 1.35, 1.75).forEach { del ->
                        Pill(
                            text = "δ=$del",
                            color = if (kotlin.math.abs(selectedHuberDelta - del) < 0.01) AurumColors.Gold else AurumColors.TextMuted,
                            modifier = Modifier.clickable { selectedHuberDelta = del },
                        )
                    }
                }

                // کارت شاخص‌های آماری رگرسیون
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AurumColors.SurfaceAlt)
                        .border(1.dp, AurumColors.Cyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Pill(text = regReport.regressionMethodFa, color = AurumColors.Cyan)
                        // R² ممکن است «نامعلوم» باشد (نمونهٔ ناکافی) و منفی هم می‌تواند باشد؛
                        // چاپ «0.00» یا «NaN» هر دو گمراه‌کننده بود.
                        val r2Txt = if (regReport.rSquared.isFinite()) {
                            String.format(Locale.US, "%.3f", regReport.rSquared)
                        } else {
                            "—"
                        }
                        val r2Color = when {
                            !regReport.rSquared.isFinite() -> AurumColors.TextMuted
                            regReport.rSquared > 0.02 -> AurumColors.Green
                            else -> AurumColors.Orange
                        }
                        Pill(text = "R² = $r2Txt", color = r2Color)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatTile(
                            label = "ضریب تعیین (Adj R²)",
                            value = if (regReport.adjustedRSquared.isFinite()) {
                                String.format(Locale.US, "%.3f", regReport.adjustedRSquared)
                            } else {
                                "—"
                            },
                            valueColor = AurumColors.Green,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = "خطای برازش RMSE",
                            value = String.format(Locale.US, "%.2fR", regReport.walkForwardRmse),
                            valueColor = AurumColors.Cyan,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = "بهبود خارج نمونه",
                            value = "سنجیده نشده",

                            valueColor = AurumColors.Gold,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = "🛡️ ${regReport.optimalStopLossCorridorFa}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AurumColors.Green,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "🎯 ${regReport.optimalRrCorridorFa}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AurumColors.Gold,
                        fontWeight = FontWeight.Bold,
                    )
                    Button(
                        onClick = {
                            viewModel.runNeuralParameterRegressionNow(
                                strategyId = regStrategyId,
                                ridgeLambda = selectedLambda,
                                huberDelta = selectedHuberDelta,
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AurumColors.Gold,
                            contentColor = Color.Black,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "📐 اجرای تحلیل اکتشافی (بدون اعمال تنظیمات)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // کشویی ۱: جدول ۱۰ پارامتر رگرسیون‌شده و بازه اطمینان ۹۵٪ (پیش‌فرض بسته)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(AurumColors.SurfaceAlt)
                        .border(0.8.dp, AurumColors.Gold.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRegParamsTable = !showRegParamsTable },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                            text = "📊 جدول ۱۰ پارامتر رگرسیون‌شده ساختاری، حد ضرر و R:R (${regReport.parameterRows.size} پارامتر)",
                            style = MaterialTheme.typography.labelMedium,
                            color = AurumColors.Gold,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (showRegParamsTable) "▲ بستن" else "▼ باز کردن",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.Cyan,
                        )
                    }
                    if (showRegParamsTable) {
                        regReport.parameterRows.forEach { row ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AurumColors.Bg)
                                    .border(0.8.dp, AurumColors.Border, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = row.paramTitleFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AurumColors.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Pill(
                                        text = "رگرسیون: ${row.regressedValue} ${row.unitLabel}",
                                        color = AurumColors.Green,
                                    )
                                }
                                Text(
                                    text = "مقدار قبلی: ${row.priorValue} ← رگرسیون‌شده: ${row.regressedValue} · شیب β=${String.format(Locale.US, "%+.2f", row.slopeBeta)} · آماره t=${String.format(Locale.US, "%+.2f", row.tStat)} · بازه ۹۵٪: ${row.confidenceIntervalLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AurumColors.Cyan,
                                )
                                Text(
                                    text = row.impactVerdictFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AurumColors.TextSecondary,
                                )
                            }
                        }
                    }
                }

                // کشویی ۲: شیب رگرسیونی تک‌تک ۲۸ ویژگی ورودی شبکه عصبی (پیش‌فرض بسته)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(AurumColors.SurfaceAlt)
                        .border(0.8.dp, AurumColors.Cyan.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRegSlopesTable = !showRegSlopesTable },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                            text = "🧬 شیب رگرسیونی ۲۸ ویژگی ورودی (Huber β_R & Ridge β_Win)",
                            style = MaterialTheme.typography.labelMedium,
                            color = AurumColors.Cyan,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (showRegSlopesTable) "▲ بستن" else "▼ باز کردن (۲۸ ویژگی)",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.Gold,
                        )
                    }
                    if (showRegSlopesTable) {
                        regReport.featureSlopes.forEach { fs ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(AurumColors.Bg)
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "#${fs.featureIndex + 1} ${fs.featureTitleFa}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AurumColors.TextPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "β_R=${String.format(Locale.US, "%+.2f", fs.huberBetaR)} · β_W=${String.format(Locale.US, "%+.2f", fs.ridgeBetaWin)} · سهم=${String.format(Locale.US, "%.1f%%", fs.importancePct)} · t=${String.format(Locale.US, "%+.1f", fs.tStat)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (fs.huberBetaR >= 0.0) AurumColors.Green else AurumColors.Gold,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // کشویی ۳: کالبدشکافی مهندسی محل قرارگیری حد ضرر (چرا قبلی‌ها بی‌فایده بودند و متود ۵ سنگری جدید چطور کار می‌کند)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(AurumColors.SurfaceAlt)
                        .border(0.8.dp, AurumColors.Green.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showSlAuditDrawer = !showSlAuditDrawer },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                            text = "🛡️ کالبدشکافی مهندسی حد ضرر (چرا قبلی‌ها بی‌فایده بودند + متود ۵ سنگری روز دنیا)",
                            style = MaterialTheme.typography.labelMedium,
                            color = AurumColors.Green,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (showSlAuditDrawer) "▲ بستن" else "▼ باز کردن",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.Cyan,
                        )
                    }
                    if (showSlAuditDrawer) {
                        regReport.regressionDiagnosticNotesFa.forEach { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextPrimary,
                            )
                        }
                    }
                }
            }
        }

        }
        if (neuralPage == "دستیار") {
        // ── ۰. دستیار ترید با بهترین متود ایچیموکو جهان (گوایچی هوسودا + ۹ لایهٔ ساختاری) ──────
        SectionCard(
            title = "🧭 تحلیل دستیار ایچیموکو",
            onCopy = { viewModel.copyTextToClipboard("دستیار ایچیموکو", buildAssistantCopyText(coachingResult), "📋 توضیحات دستیار ایچیموکو کپی شد") },
            subtitle = "تحلیل ۴ ستون اصیل گوایچی هوسودا (تعادل، امواج I/V/N/P/S، چرخه زمان 9/17/26/33 و اهداف V/N/E/NT) + تله‌متری زنده ۹ لایهٔ ساختاری",
            initiallyExpanded = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // انتخاب نماد و تایم‌فریم دستیار
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    V1Universe.allSymbols.forEach { sym ->
                        Pill(
                            text = sym,
                            color = if (sym == assistantSymbol) AurumColors.Gold else AurumColors.TextMuted,
                            modifier = Modifier.clickable { assistantSymbol = sym },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Pill(
                        text = "⏱ تحلیل دستیار در تایم 15m",
                        color = if (assistantTfLabel == Interval.M15.label) AurumColors.Cyan else AurumColors.TextMuted,
                        modifier = Modifier.clickable { assistantTfLabel = Interval.M15.label },
                    )
                    Pill(
                        text = "⏱ تحلیل دستیار در تایم 5m",
                        color = if (assistantTfLabel == Interval.M5.label) AurumColors.Cyan else AurumColors.TextMuted,
                        modifier = Modifier.clickable { assistantTfLabel = Interval.M5.label },
                    )
                }

                if (coachingResult == null) {
                    Text(
                        text = "در حال دریافت کندل‌های $assistantSymbol برای تحلیل دستیار استاد ایچیموکو...",
                        style = MaterialTheme.typography.bodySmall,
                        color = AurumColors.TextMuted,
                    )
                } else {
                    val gradeColor = when {
                        coachingResult.worldClassIchimokuScore >= 76 -> AurumColors.Green
                        coachingResult.worldClassIchimokuScore >= 60 -> AurumColors.Gold
                        else -> AurumColors.Red
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AurumColors.SurfaceAlt)
                            .border(1.dp, gradeColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Pill(
                                text = "${coachingResult.symbol} [${coachingResult.timeframeLabel}] · ${if (coachingResult.direction == SignalAction.BUY) "سوگیری خرید (LONG)" else "سوگیری فروش (SHORT)"}",
                                color = if (coachingResult.direction == SignalAction.BUY) AurumColors.Green else AurumColors.Red,
                            )
                            Pill(
                                text = "امتیاز متود جهانی: ${coachingResult.worldClassIchimokuScore}/100",
                                color = gradeColor,
                            )
                        }
                        Text(
                            text = coachingResult.masterGradeFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = gradeColor,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = coachingResult.masterVerdictFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = AurumColors.TextPrimary,
                        )
                        Text(
                            text = "🌊 نظریه امواج هوسودا (Hado Ron): ${coachingResult.hosodaWaveTypeFa}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.Cyan,
                        )
                        Text(
                            text = "⏳ نظریه زمان هوسودا (Kihon Suchi): ${coachingResult.hosodaTimeCycleStatusFa}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.Gold,
                        )
                        Text(
                            text = "🎯 نظریه اهداف قیمتی (Keisanchi): ${coachingResult.keisanchiTargetsSummaryFa}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.Green,
                        )
                        Text(
                            text = "🤝 ${coachingResult.multiStrategyAgreementSummaryFa}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.TextSecondary,
                        )

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "📐 برنامه عملیاتی ۵ گامی ترید بر اساس متود استاد ایچیموکو:",
                            style = MaterialTheme.typography.labelMedium,
                            color = AurumColors.Gold,
                            fontWeight = FontWeight.Bold,
                        )
                        coachingResult.executionPlanStepsFa.forEach { step ->
                            Text(
                                text = "• $step",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextPrimary,
                            )
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "⚠️ هشدارها و نکات احتیاطی فعلی روی این چارت:",
                            style = MaterialTheme.typography.labelMedium,
                            color = AurumColors.Red,
                            fontWeight = FontWeight.Bold,
                        )
                        coachingResult.activePitfallsFa.forEach { p ->
                            Text(
                                text = "• $p",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextSecondary,
                            )
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "📚 خلاصه تله‌متری زندهٔ لایه‌های ساختاری روی ${coachingResult.symbol}:",
                            style = MaterialTheme.typography.labelMedium,
                            color = AurumColors.Cyan,
                            fontWeight = FontWeight.Bold,
                        )
                        coachingResult.driveBooksTelemetryFa.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        }

        // ── ۰-ب. لیست نکات قابل اصلاح و ارتقاء بعدی دستیار ایچیموکو ("بتونه نکاتی بگه که بشه بعدا درستش کرد") ──
        SectionCard(
            title = "🛠️ نکات قابل اصلاح و ارتقاء بعدی از نگاه دستیار ایچیموکو (${visibleImprovementNotes.size} نکته)",
            onCopy = { viewModel.copyAssistantImprovementNotes(visibleImprovementNotes) },
            subtitle = "عیب‌یابی خودکار معاملات، استاپ‌ها و گلوگاه‌های مدل‌های فعال به همراه دستور دقیق اصلاح برای آپدیت‌های بعدی یا اعمال فوری",
            initiallyExpanded = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { viewModel.copyAssistantImprovementNotes(visibleImprovementNotes) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AurumColors.Gold,
                            contentColor = Color.Black,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("📋 کپی و ذخیره همه نکات برای اصلاح بعدی", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (improvementNotes == null) {
                    Text(
                        text = "⏳ در حال کالبدشکافی معاملات و خواندن خزانهٔ کندل‌ها در پس‌زمینه…",
                        style = MaterialTheme.typography.bodySmall,
                        color = AurumColors.TextMuted,
                    )
                } else if (visibleImprovementNotes.isEmpty()) {
                    Text(
                        text = "✅ در داده‌های فعلی نکتهٔ اصلاحی تازه‌ای پیدا نشد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AurumColors.TextSecondary,
                    )
                }
                visibleImprovementNotes.forEach { note ->
                    val prColor = when (note.priority) {
                        ImprovementNotePriority.CRITICAL -> AurumColors.Red
                        ImprovementNotePriority.HIGH -> AurumColors.Gold
                        ImprovementNotePriority.OPTIMIZATION -> AurumColors.Cyan
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AurumColors.SurfaceAlt)
                            .border(1.dp, prColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Pill(text = note.priority.badgeFa, color = prColor)
                            Pill(
                                text = if (note.isPinnedForNextUpdate) "📌 پین‌شده برای اصلاح بعدی" else "📌 پین کردن",
                                color = if (note.isPinnedForNextUpdate) AurumColors.Green else AurumColors.TextMuted,
                                modifier = Modifier.clickable { viewModel.togglePinAssistantImprovementNote(note) },
                            )
                        }
                        Text(
                            text = "${note.categoryFa} · ${note.targetStrategyTitleFa}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AurumColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "🎯 دامنه هدف: ${note.targetScopeFa}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.Cyan,
                        )
                        Text(
                            text = "🔍 مشکل/گلوگاه شناسایی‌شده: ${note.problemDetectedFa}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.TextPrimary,
                        )
                        Text(
                            text = "📘 علت بر اساس متود استاد ایچیموکو: ${note.ichimokuMasterReasonFa}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.TextSecondary,
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AurumColors.Bg)
                                .border(0.8.dp, AurumColors.Green.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "🛠️ پیشنهاد بررسی‌نشده (اثربخشی هنوز ثابت نیست):",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.Green,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = note.exactFixInstructionFa,
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextPrimary,
                            )
                            if (note.suggestedSlBufferAtr != null || note.suggestedMaxKijunExtAtr != null || note.suggestedMinRr != null) {
                                OutlinedButton(
                                    onClick = { viewModel.applyAssistantNoteConfigPatch(note) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "⚠️ اعمال دستی پیشنهادِ ارزیابی‌نشده",
                                        fontSize = 11.sp,
                                        color = AurumColors.Gold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        SectionCard(title = "🧪 دستیار بهبود: ارزیابی و کنترل", initiallyExpanded = false) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(assistantEvidence, style = MaterialTheme.typography.bodySmall, color = AurumColors.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.runAiTraderCycleNow() }) { Text("ارزیابی اکنون") }
                    OutlinedButton(onClick = { viewModel.resetAssistantDiagnosticChoice() }) { Text("بازگشت به پایه") }
                }
                OutlinedButton(onClick = { viewModel.enableAssistantDiagnosticChoice() }) { Text("فعال‌سازی انتخاب خودکار گزارش") }
                Text("تغییر تنظیمات معامله با این انتخاب انجام نمی‌شود؛ گزارش تغییر انتخاب روی گوشی ثبت می‌شود.", style = MaterialTheme.typography.labelSmall)
            }
        }

        }
        if (neuralPage == "یادگیری") {
        // ── ۱. کارت وضعیت کلی و بلوغ ۱۰,۰۰۰ معامله + ذخیره/بازخوانی از گوشی ──────
        SectionCard(
            title = "🧠 وضعیت و ذخیرهٔ شبکه",
            onCopy = { viewModel.copyNeuralBrainSection("brain") },
            subtitle = "سیستم هوش عصبی اختصاصی ترید ایچیموکو: یادگیری الگوهای سودده، تله‌های استاپ‌هانت، بهترین استراتژی هر نماد و سشن‌های طلایی",
            initiallyExpanded = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatTile(
                        label = "معاملات یادگرفته‌شده",
                        value = String.format(Locale.US, "%,d / %,d", neuralState.totalLearnedTrades, neuralState.warmupTargetTrades),
                        valueColor = AurumColors.Gold,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "ضریب سود (Profit Factor)",
                        value = String.format(Locale.US, "%.2f", neuralState.tradeForensics.profitFactor),
                        valueColor = AurumColors.Green,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "امید ریاضی هر ترید",
                        value = String.format(Locale.US, "%+.2fR", neuralState.tradeForensics.expectancyPerTradeR),
                        valueColor = if (neuralState.tradeForensics.expectancyPerTradeR >= 0.0) AurumColors.Cyan else AurumColors.Red,
                        modifier = Modifier.weight(1f),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AurumColors.SurfaceAlt)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                            text = if (neuralState.isGateActive) "منع شبکه برای ورود خودکار روشن است؛ ممکن است فرصت سودده را هم رد کند." else "شبکه یاد می‌گیرد و هشدار می‌دهد؛ منع پیش‌بینی در مدار نیست.",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (neuralState.isGateActive) AurumColors.Green else AurumColors.Gold,
                            fontWeight = FontWeight.Bold,
                        )
                        Pill(
                            text = "دقت آنلاین: ${String.format(Locale.US, "%.1f%%", neuralState.runningAccuracyPct)}",
                            color = AurumColors.Cyan,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (neuralState.warmupProgressPercent / 100.0).toFloat().coerceIn(0.02f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (neuralState.isGateActive) AurumColors.Green else AurumColors.Gold,
                        trackColor = AurumColors.Bg,
                    )
                    Text(
                        text = neuralState.gatePolicySummaryFa,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (neuralState.isGateActive) AurumColors.Green else AurumColors.TextSecondary,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { viewModel.backupNeuralBrainToPhoneNow() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AurumColors.Gold,
                            contentColor = Color.Black,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("💾 ذخیره دانش شبکه در گوشی", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { viewModel.restoreAllDataAndSnapshotsFromPhone() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("📂 بازخوانی دیتا و آرشیو از گوشی", fontSize = 11.sp, color = AurumColors.Cyan)
                    }
                }
            }
        }

        // ── ۱-ب. دفتر یادگیری، دو شرط فعال‌سازی گیت و انتقال دانش بین نسخه‌ها ──────
        SectionCard(
            title = "🧾 دفتر یادگیری و انتقال دانش بین نسخه‌ها",
            onCopy = { viewModel.copyNeuralBrainSection("ledger") },
            subtitle = "عدد یادگیری از دفتر معامله‌های یکتا محاسبه می‌شود (نه شمارندهٔ افزایشی)؛ هر اصلاح شبکه با متن فارسی ثبت و همراه «بستهٔ دانش» برای نسخه‌های بعدی ذخیره می‌شود",
            initiallyExpanded = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatTile(
                        label = "معامله‌های ژورنال",
                        value = String.format(Locale.US, "%,d", neuralState.journalClosedTradesSeen),
                        valueColor = AurumColors.Cyan,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "ردیف دفتر یادگیری",
                        value = String.format(Locale.US, "%,d", neuralState.learnedLedgerRows),
                        valueColor = AurumColors.Gold,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "یادگیری تکراری حذف‌شده",
                        value = String.format(Locale.US, "%,d", neuralState.duplicatesRepairedCount),
                        valueColor = if (neuralState.duplicatesRepairedCount > 0) AurumColors.Red else AurumColors.Green,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = neuralState.ledgerReconciliationSummaryFa.ifBlank {
                        "برای تطبیق دفتر با ژورنال، دکمهٔ «بازبینی دفتر یادگیری» را بزنید."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = AurumColors.TextSecondary,
                )
                Text(
                    text = "نسخهٔ طرح داده: ${neuralState.learnedSchemaVersion} · " +
                        "ردیف هرس‌شده: ${String.format(Locale.US, "%,d", neuralState.learnedLedgerPrunedCount)} · " +
                        "بازبینی دانش: #${neuralState.knowledgeRevision}",
                    fontSize = 10.sp,
                    color = AurumColors.TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.auditNeuralLearningLedgerNow() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("🔍 بازبینی دفتر یادگیری", fontSize = 10.sp, color = AurumColors.Cyan)
                    }
                    Button(
                        onClick = { viewModel.exportNeuralKnowledgeBundleNow() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AurumColors.Gold,
                            contentColor = Color.Black,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("🧾 ذخیرهٔ بستهٔ دانش", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = { viewModel.restoreNeuralKnowledgeBundleFromPhoneNow() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "📥 بازخوانی بستهٔ دانش از گوشی (انتقال آموخته‌ها به این نسخه)",
                        fontSize = 10.sp,
                        color = AurumColors.Gold,
                    )
                }
                if (neuralState.knowledgeChangeLog.isEmpty()) {
                    Text(
                        text = "هنوز اصلاحی ثبت نشده است؛ پس از چند معامله، تیونینگ‌ها و شرایط ممنوعهٔ کشف‌شده اینجا فهرست می‌شوند.",
                        fontSize = 10.sp,
                        color = AurumColors.TextSecondary,
                    )
                } else {
                    Text(
                        text = "🗂️ آخرین اصلاحات ثبت‌شدهٔ شبکه (قابل فهم در نسخهٔ بعدی):",
                        fontSize = 11.sp,
                        color = AurumColors.Gold,
                        fontWeight = FontWeight.Bold,
                    )
                    neuralState.knowledgeChangeLog.take(8).forEach { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AurumColors.SurfaceAlt)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "${entry.titleFa} · ${entry.kindCode} · در ${String.format(Locale.US, "%,d", entry.learnedCountAtChange)} معاملهٔ آموخته‌شده",
                                fontSize = 10.sp,
                                color = AurumColors.Cyan,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = entry.detailFa,
                                fontSize = 10.sp,
                                color = AurumColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        }

        }
        if (neuralPage == "تحلیل پیشرفته") {
        // ── ۱-الف. درک زنده وضعیت هر بازار و تشخیص علت وقوع حرکت فعلی (Causal Market Attribution) ──
        SectionCard(
            title = "🌍 درک زندهٔ وضعیت بیت‌کوین و علت حرکت فعلی (Causal Market Attribution)",
            onCopy = { viewModel.copyNeuralBrainSection("market") },
            subtitle = "این بخش طبق درخواست کاربر فقط برای بیت‌کوین ساخته می‌شود و زمانی پر می‌شود که موتور در حال بررسی/معاملهٔ بیت‌کوین است",
            initiallyExpanded = false,
        ) {
            val focusedReport = dualReports[assistantSymbol]?.primaryReport
            val liveAttr = remember(assistantSymbol, focusedReport, neuralState.liveMarketAttributions) {
                neuralState.liveMarketAttributions.firstOrNull { it.symbol == assistantSymbol }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Pill(text = "🟠 BTC/USDT", color = AurumColors.Gold)
                    Text(
                        text = "فقط بیت‌کوین — علیت هر نماد دیگر داخل کارت همان نماد نمایش داده می‌شود.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AurumColors.TextMuted,
                    )
                }

                val attributionsToShow = neuralState.liveMarketAttributions
                    .filter { it.symbol == "BTC/USDT" }

                if (attributionsToShow.isEmpty()) {
                    Text(
                        text = "در حال حاضر بررسی معاملهٔ بیت‌کوین فعال نیست؛ به‌محض اسکن بیت‌کوین این بخش پر می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AurumColors.TextMuted,
                    )
                } else {
                    val orderedList = attributionsToShow.sortedByDescending { it.symbol == assistantSymbol }
                    orderedList.forEach { attr ->
                        val isSelected = attr.symbol == assistantSymbol
                        val borderColor = if (isSelected) AurumColors.Gold else AurumColors.Cyan.copy(alpha = 0.35f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(AurumColors.SurfaceAlt)
                                .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Pill(
                                    text = "${attr.symbol} [${attr.timeframeLabel}] · ${attr.categoryTitleFa}",
                                    color = AurumColors.Gold,
                                )
                                Pill(
                                    text = "اطمینان علیت: ${String.format(Locale.US, "%.1f%%", attr.causalConfidencePct)}",
                                    color = AurumColors.Green,
                                )
                            }
                            Text(
                                text = "🔍 علت اصلی اتفاق فعلی: ${attr.primaryCauseBadgeFa}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AurumColors.Cyan,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "📊 وضعیت فعلی بازار: ${attr.marketRegimeStateFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextPrimary,
                            )
                            Text(
                                text = "📌 چه اتفاقی در حال رخ دادن است: ${attr.whatIsHappeningFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextPrimary,
                            )
                            Text(
                                text = "🧠 این اتفاق مربوط به چیه: ${attr.whyItIsHappeningFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.Gold,
                            )
                            Text(
                                text = "📰 اثر اخبار روی این بازار: ${attr.newsImpactSummaryFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextSecondary,
                            )
                            Text(
                                text = "📚 متود جامع ۹ لایهٔ ساختاری: ${attr.unified9BookSummaryFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.Green,
                            )
                            Text(
                                text = "🎯 دستور تاکتیکی شبکه عصبی: ${attr.recommendedTacticalActionFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.Cyan,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        // ── ۱-ب. هوش خبری کلان و تقویم اقتصادی متصل به شبکه عصبی (Live Macro & News Intelligence) ──
        SectionCard(
            title = "📰 هوش خبری کلان و تقویم اقتصادی متصل به شبکه عصبی",
            onCopy = { viewModel.copyNeuralBrainSection("news") },
            subtitle = "پایش شوک‌های خبری نرخ بهره، تورم (CPI)، اشتغال (NFP)، تقاضای پناهگاه امن طلا و جریان ETF کریپتو",
            initiallyExpanded = false,
        ) {
            val news = neuralState.latestNewsSnapshot
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Pill(
                        text = if (news.isHighImpactNewsWindow) "⚠️ پنجره خبر مهم فعال" else "✅ وضعیت خبری پایدار",
                        color = if (news.isHighImpactNewsWindow) AurumColors.Red else AurumColors.Green,
                    )
                    Pill(
                        text = "شدت شوک خبری: ${(news.shockIntensity * 100).toInt()}%",
                        color = AurumColors.Gold,
                    )
                }
                Text(
                    text = news.activeMacroCatalystFa,
                    style = MaterialTheme.typography.bodySmall,
                    color = AurumColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                news.categoryNewsSummaryFa.values.forEach { catSum ->
                    Text(
                        text = "• $catSum",
                        style = MaterialTheme.typography.labelSmall,
                        color = AurumColors.TextSecondary,
                    )
                }
                news.headlines.forEach { h ->
                    val sentColor = when {
                        h.sentimentScore >= 0.10 -> AurumColors.Green
                        h.sentimentScore <= -0.10 -> AurumColors.Red
                        else -> AurumColors.Gold
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AurumColors.SurfaceAlt)
                            .border(0.8.dp, sentColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Pill(text = "${h.source} · ${h.impactLevel}", color = sentColor)
                            Pill(text = h.causeTagFa, color = AurumColors.Cyan)
                        }
                        Text(
                            text = h.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.TextPrimary,
                        )
                    }
                }
                Button(
                    onClick = { viewModel.refreshNeuralMacroNewsNow() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AurumColors.Cyan,
                        contentColor = Color.Black,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("🔄 به‌روزرسانی اخبار و علیت بازار", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // ── ۱-پ. فاز تیونینگ خودکار پارامترها پس از آموزش (Post-Training Parameter Auto-Tuning Phase) ──
        SectionCard(
            title = "🎛️ مرحله تیونینگ خودکار پارامترها پس از آموزش (CEM + Bayesian Auto-Tuner)",
            onCopy = { viewModel.copyNeuralBrainSection("autotune") },
            subtitle = "کالیبراسیون خودکار پارامترهای استراتژی و گیت شبکه عصبی در پایان هر سیکل آموزشی برای شکار دقیق‌ترین معاملات سودده",
            initiallyExpanded = false,
        ) {
            val tuned = neuralState.autoTunedParameters
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(
                    text = neuralState.currentTrainingPhaseBadgeFa,
                    color = AurumColors.Gold,
                )
                Text(
                    text = "🔬 متود تیونینگ روز: ${tuned.methodBadgeFa} (نسل #${tuned.tuningGeneration})",
                    style = MaterialTheme.typography.bodySmall,
                    color = AurumColors.Cyan,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatTile(
                        label = "حداقل R:R تیون‌شده",
                        value = String.format(Locale.US, "1:%.2f", tuned.minRiskReward),
                        valueColor = AurumColors.Green,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "سقف کشیدگی کیجون",
                        value = String.format(Locale.US, "%.2f ATR", tuned.maxKijunExtensionAtr),
                        valueColor = AurumColors.Gold,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "اجماع ۹ لایهٔ ساختاری",
                        value = "${tuned.minDriveBooksConsensus}/9 لایه",
                        valueColor = AurumColors.Cyan,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatTile(
                        label = "بافر امن استاپ",
                        value = String.format(Locale.US, "%.2f ATR", tuned.slBufferAtr),
                        valueColor = AurumColors.Gold,
                        modifier = Modifier.weight(1f),
                    )
                    // پیش از این حتی با صفر نمونه «نرخ برد ۶۸.۵٪» و «کاهش خطای ۳۶.۵٪» نمایش داده
                    // می‌شد؛ حالا تا رسیدن اولین نمونه، «اندازه‌گیری‌نشده» نوشته می‌شود.
                    val measuredSamples = neuralState.totalLearnedTrades
                    val measured = measuredSamples > 0
                    StatTile(
                        label = if (measured) "نرخ برد اندازه‌گیری‌شده" else "نرخ برد مورد انتظار",
                        value = if (measured) {
                            String.format(Locale.US, "%.1f%%", tuned.expectedWinRatePct)
                        } else {
                            com.aurum.edge.core.NeuralReportText.NOT_MEASURED
                        },
                        valueColor = if (measured) AurumColors.Green else AurumColors.TextMuted,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "سهم نمونه‌های ممنوعه",
                        value = if (measured) {
                            String.format(Locale.US, "%.1f%%", tuned.falsePositiveReductionPct)
                        } else {
                            com.aurum.edge.core.NeuralReportText.NOT_MEASURED
                        },
                        valueColor = if (measured) AurumColors.Cyan else AurumColors.TextMuted,
                        modifier = Modifier.weight(1f),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(AurumColors.SurfaceAlt)
                        .border(0.8.dp, AurumColors.Gold.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "📐 گزارش کالیبراسیون پارامترها توسط شبکه عصبی:",
                        style = MaterialTheme.typography.labelMedium,
                        color = AurumColors.Gold,
                        fontWeight = FontWeight.Bold,
                    )
                    tuned.parameterChangeLogFa.forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.TextPrimary,
                        )
                    }
                }
                Button(
                    onClick = { viewModel.runNeuralParameterAutoTuningNow() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AurumColors.Green,
                        contentColor = Color.Black,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "🎛️ تیونینگ ${com.aurum.edge.core.BitcoinStrategyModel.neuralLearningModels.size} مدلِ مشمول یادگیری عصبی",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Button(
                    onClick = { viewModel.trainNeuralOnAllStrategies() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AurumColors.Purple,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "🧠 آموزش روی ${com.aurum.edge.core.BitcoinStrategyModel.neuralLearningModels.size} مدلِ مشمول یادگیری و ${com.aurum.edge.core.V1Universe.allSymbols.size} نماد",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = "هر روشِ مشمول یادگیری عصبی و هر نماد از معاملات خودش یاد می‌گیرد؛ اگر دادهٔ خودش کم باشد، تجربهٔ " +
                        "بقیهٔ استراتژی‌ها و نمادهای هم‌دسته هم به آموزشش اضافه می‌شود. شخصیت هر نماد " +
                        "(روندسواری، نویز شدوی، اعتبار شکست و حد ضرر مناسبش) جداگانه آموخته و در تصمیم‌گیری اعمال می‌شود. " +
                        "با هر معاملهٔ بسته‌شده، این آموزش خودکار تکرار می‌شود. هر مدلی که در فهرست استراتژی‌های فعال باشد مشمول یادگیری عصبی است؛ " +
                        "اگر مدلی بعداً از دامنهٔ یادگیری بیرون گذاشته شود، شمارش‌ها خودشان با آن هم‌تراز می‌شوند (عدد دستی نیست).",
                    style = MaterialTheme.typography.labelSmall,
                    color = AurumColors.TextMuted,
                )
                Button(
                    onClick = { viewModel.trainNeuralFromJournalNow() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AurumColors.Cyan,
                        contentColor = Color.Black,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "📓 آموزش از ژورنال واقعی (برد و باخت + حالت بازار) و سنجش صادقانه",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = "این دکمه فقط از معامله‌های واقعیِ بسته‌شدهٔ خودتان یاد می‌گیرد: هر برد و هر باخت یک نمونه است، " +
                        "همراه با ۸ حالت بازار (فاز روند، ER، رژیم نوسان، فاصله از کیجون، ضخامت ابر، نسبت حجم، سشن، R:R پلن). " +
                        "بعد شبکه‌ای از صفر فقط روی ۷۰٪ اولِ زمانی آموزش می‌بیند و روی ۳۰٪ آخر سنجیده می‌شود؛ " +
                        "اگر Brier آن از «همیشه نرخ برد پایه» بهتر نباشد، همان را صریح می‌نویسد. اعداد درون‌نمونه به‌تنهایی دلیل بر یادگیری نیستند.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AurumColors.TextMuted,
                )
                if (neuralJournalCalibrationFa.isNotBlank()) {
                    Text(
                        text = neuralJournalCalibrationFa,
                        style = MaterialTheme.typography.labelSmall,
                        color = AurumColors.Cyan,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    // بعد از بستن و باز کردن اپ، متن اجرای آخر در حافظهٔ صفحه نیست؛ ولی عدد سنجش
                    // در حافظهٔ شبکه پایدار شده است. نمایشش بهتر از «هیچ» است، به شرط برچسب صریح.
                    val saved = neuralState.lastJournalCalibration
                    if (saved.isMeasured) {
                        val brierText = if (saved.brierOrNaN.isFinite()) {
                            String.format(Locale.US, "%.3f", saved.brier)
                        } else {
                            "—"
                        }
                        val baseText = if (saved.brierOrNaN.isFinite()) {
                            String.format(Locale.US, "%.3f", saved.brierBaseline)
                        } else {
                            "—"
                        }
                        Text(
                            text = "🧾 آخرین سنجش ذخیره‌شدهٔ ژورنال: ${saved.samples} نمونه " +
                                "(${saved.wins} برد) · Brier $brierText در برابر پایه $baseText · " +
                                "گام‌به‌گام: ${saved.walkForwardVerdictFa.ifBlank { "—" }} · ${saved.verdictFa}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.Cyan,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (allStrategyLearningFa.isNotBlank()) {
                    Text(
                        text = allStrategyLearningFa,
                        style = MaterialTheme.typography.labelSmall,
                        color = AurumColors.Green,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // ── ۱-پ-۲. تیونینگ اختصاصی تمام ۲۸ ویژگی یادگرفته‌شده شبکه عصبی به تفکیک هر استراتژی ──
        SectionCard(
            title = "🧬 شخصیت آموخته‌شدهٔ هر نماد بازار (۱۵ نماد)",
            onCopy = { viewModel.copyNeuralBrainSection("persymbol") },
            subtitle = "شبکه عصبی برای هر نماد جداگانه یاد می‌گیرد: پیوستگی روند، نویز شدوی، اعتبار شکست، سازگارترین استراتژی و پارامترهای حد ضرر/کیجونِ مخصوص همان نماد",
            initiallyExpanded = false,
        ) {
            val symbolProfiles = neuralState.autoTunedParameters.perSymbolProfiles.values
                .sortedWith(
                    compareByDescending<com.aurum.edge.core.PerSymbolNeuralTuningProfile> { it.ownSamples }
                        .thenByDescending { it.samplesAnalyzed },
                )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "نمادهایی که دادهٔ اختصاصی دارند: ${symbolProfiles.count { it.ownSamples > 0 }} از ${symbolProfiles.size} — " +
                        "نمادهای کم‌داده با تجربهٔ نمادهای هم‌دسته و سپس کل بازار آموزش می‌بینند (یادگیری انتقالی).",
                    style = MaterialTheme.typography.labelMedium,
                    color = AurumColors.Gold,
                    fontWeight = FontWeight.Bold,
                )
                if (symbolProfiles.isEmpty()) {
                    Text(
                        text = "هنوز پروفایل نمادی ساخته نشده است؛ با یک‌بار آموزش روی همهٔ استراتژی‌ها (دکمهٔ بالا) ساخته می‌شود.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AurumColors.TextMuted,
                    )
                }
                symbolProfiles.forEach { p ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AurumColors.SurfaceAlt)
                            .border(
                                0.8.dp,
                                if (p.ownSamples > 0) AurumColors.Green else AurumColors.Gold,
                                RoundedCornerShape(10.dp),
                            )
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "🪙 ${p.symbolTitleFa} (${p.symbol})",
                                style = MaterialTheme.typography.labelMedium,
                                color = AurumColors.Gold,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "${p.ownSamples} معاملهٔ خودش",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (p.ownSamples > 0) AurumColors.Green else AurumColors.TextMuted,
                            )
                        }
                        Text(
                            text = "سبک: ${p.decisionStyleFa} · نمونهٔ آموزشی: ${p.samplesAnalyzed}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.Cyan,
                        )
                        if (p.samplesAnalyzed > 0) {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "نرخ برد %.1f%% · PF %.2f · میانگین %+.2fR · روند %.0f%% · نویز شدوی %.0f%% · اعتبار شکست %.0f%%",
                                    p.winRatePct,
                                    p.expectedProfitFactor,
                                    p.avgRMultiple,
                                    p.trendPersistencePct,
                                    p.wickNoisePct,
                                    p.breakoutReliabilityPct,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextPrimary,
                            )
                            if (p.ownSamples == 0) {
                                Text(
                                    text = "این اعداد از نمونهٔ کلی یادگیری آمده‌اند، نه از معامله‌های خودِ این نماد.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AurumColors.TextMuted,
                                )
                            }
                        }
                        Text(
                            text = String.format(
                                Locale.US,
                                "بافر SL %.2fATR · سقف کیجون %.2fATR · بافر شکست %.2fATR · حداقل کارایی %.2f · اجماع %d/9",
                                p.slBufferAtr,
                                p.maxKijunExtensionAtr,
                                p.breakoutBufferAtr,
                                p.minEfficiencyRatio,
                                p.minDriveBooksConsensus,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.TextMuted,
                        )
                        if (p.bestStrategyTitleFa.isNotBlank()) {
                            Text(
                                text = "سازگارترین استراتژی: ${p.bestStrategyTitleFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.Green,
                            )
                        }
                        if (p.personalityFa.isNotBlank()) {
                            Text(
                                text = p.personalityFa,
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextMuted,
                            )
                        }
                    }
                }
            }
        }

        SectionCard(
            title = "🧬 جزئیات شبکه برای هر روش",
            onCopy = { viewModel.copyNeuralBrainSection("perstrategy") },
            subtitle = "تنظیم مستقل وزن، ضریب اهمیت و آستانه هر ۲۸ ویژگی یادگرفته‌شده شبکه عصبی + پارامترهای ساختاری مختص هر یک از استراتژی‌های مشمول یادگیری",
            initiallyExpanded = false,
        ) {
            var selectedStratId by rememberSaveable {
                mutableStateOf(BitcoinStrategyModel.BASE_ICHIMOKU.id)
            }
            var showParamsDrawer by rememberSaveable { mutableStateOf(false) }
            var showFeaturesDrawer by rememberSaveable { mutableStateOf(false) }

            val allStrategies = BitcoinStrategyModel.neuralLearningModels
            val selectedModel = BitcoinStrategyModel.fromId(selectedStratId)
            val stratProfile = neuralState.autoTunedParameters.perStrategyProfiles[selectedModel.id]

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "انتخاب استراتژی جهت مشاهده و تیونینگ اختصاصی ۲۸ ویژگی شبکه عصبی:",
                    style = MaterialTheme.typography.labelMedium,
                    color = AurumColors.Gold,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    allStrategies.forEach { model ->
                        val isSel = model.id == selectedModel.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSel) AurumColors.Gold else AurumColors.SurfaceAlt)
                                .border(
                                    0.8.dp,
                                    if (isSel) AurumColors.Gold else AurumColors.Border,
                                    RoundedCornerShape(8.dp),
                                )
                                .clickable { selectedStratId = model.id }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = model.badgeFa,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) Color.Black else AurumColors.TextPrimary,
                            )
                        }
                    }
                }

                if (stratProfile != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(AurumColors.SurfaceAlt)
                            .border(0.8.dp, AurumColors.Cyan.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Pill(text = stratProfile.strategyBadgeFa, color = AurumColors.Gold)
                            Pill(
                                text = "نسل تیونینگ #${stratProfile.tuningGeneration} · ${stratProfile.featureTunings.size} ویژگی فعال",
                                color = AurumColors.Cyan,
                            )
                        }
                        Text(
                            text = stratProfile.strategyTitleFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = AurumColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stratProfile.tuningSummaryFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.Green,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StatTile(
                                label = "حداقل R:R استراتژی",
                                value = String.format(Locale.US, "1:%.2f", stratProfile.minRiskReward),
                                valueColor = AurumColors.Green,
                                modifier = Modifier.weight(1f),
                            )
                            StatTile(
                                label = "سقف کیجون",
                                value = String.format(Locale.US, "%.2f ATR", stratProfile.maxKijunExtensionAtr),
                                valueColor = AurumColors.Gold,
                                modifier = Modifier.weight(1f),
                            )
                            StatTile(
                                label = "گیت برد عصبی",
                                value = String.format(Locale.US, "%.0f%%", stratProfile.neuralWinProbGatePct),
                                valueColor = AurumColors.Cyan,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Button(
                            onClick = { viewModel.runSingleStrategyAutoTuningNow(selectedModel.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AurumColors.Gold,
                                contentColor = Color.Black,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "⚡ تیونینگ خودکار اختصاصی «${selectedModel.badgeFa}» (هر ۲۸ ویژگی + پارامترها)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    // کشویی ۱: تیونینگ پارامترهای ساختاری اختصاصی همین استراتژی (پیش‌فرض بسته)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(AurumColors.SurfaceAlt)
                            .border(0.8.dp, AurumColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showParamsDrawer = !showParamsDrawer },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                modifier = Modifier.weight(1f).padding(end = 6.dp),
                                text = "🛠️ تیونینگ پارامترهای ساختاری اختصاصی «${selectedModel.badgeFa}»",
                                style = MaterialTheme.typography.labelMedium,
                                color = AurumColors.Gold,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (showParamsDrawer) "▲ بستن" else "▼ باز کردن",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.Cyan,
                            )
                        }
                        if (showParamsDrawer) {
                            PerStrategyParamTuneRow(
                                labelFa = "حداقل R:R مجاز (قانون پایه ≥ 1:1.5)",
                                valueText = String.format(Locale.US, "1:%.2f", stratProfile.minRiskReward),
                                onMinus = {
                                    viewModel.tuneStrategyParametersNow(
                                        strategyId = selectedModel.id,
                                        minRiskReward = (stratProfile.minRiskReward - 0.10).coerceAtLeast(1.50),
                                    )
                                },
                                onPlus = {
                                    viewModel.tuneStrategyParametersNow(
                                        strategyId = selectedModel.id,
                                        minRiskReward = (stratProfile.minRiskReward + 0.10).coerceAtMost(3.00),
                                    )
                                },
                            )
                            PerStrategyParamTuneRow(
                                labelFa = "سقف فاصله مجاز از کیجون (ضد C-Clamp)",
                                valueText = String.format(Locale.US, "%.2f ATR", stratProfile.maxKijunExtensionAtr),
                                onMinus = {
                                    viewModel.tuneStrategyParametersNow(
                                        strategyId = selectedModel.id,
                                        maxKijunExtensionAtr = (stratProfile.maxKijunExtensionAtr - 0.05).coerceAtLeast(1.30),
                                    )
                                },
                                onPlus = {
                                    viewModel.tuneStrategyParametersNow(
                                        strategyId = selectedModel.id,
                                        maxKijunExtensionAtr = (stratProfile.maxKijunExtensionAtr + 0.05).coerceAtMost(2.30),
                                    )
                                },
                            )
                            PerStrategyParamTuneRow(
                                labelFa = "بافر امن حد ضرر ساختاری (SL Buffer)",
                                valueText = String.format(Locale.US, "%.2f ATR", stratProfile.slBufferAtr),
                                onMinus = {
                                    viewModel.tuneStrategyParametersNow(
                                        strategyId = selectedModel.id,
                                        slBufferAtr = (stratProfile.slBufferAtr - 0.02).coerceAtLeast(0.16),
                                    )
                                },
                                onPlus = {
                                    viewModel.tuneStrategyParametersNow(
                                        strategyId = selectedModel.id,
                                        slBufferAtr = (stratProfile.slBufferAtr + 0.02).coerceAtMost(0.45),
                                    )
                                },
                            )
                            PerStrategyParamTuneRow(
                                labelFa = "حداقل کارایی روند کافمن (ER14)",
                                valueText = String.format(Locale.US, "%.0f%%", stratProfile.minEfficiencyRatio * 100.0),
                                onMinus = {
                                    viewModel.tuneStrategyParametersNow(
                                        strategyId = selectedModel.id,
                                        minEfficiencyRatio = (stratProfile.minEfficiencyRatio - 0.02).coerceAtLeast(0.15),
                                    )
                                },
                                onPlus = {
                                    viewModel.tuneStrategyParametersNow(
                                        strategyId = selectedModel.id,
                                        minEfficiencyRatio = (stratProfile.minEfficiencyRatio + 0.02).coerceAtMost(0.40),
                                    )
                                },
                            )
                            PerStrategyParamTuneRow(
                                labelFa = "حداکثر نسبت شدوی مخالف کندل ورود",
                                valueText = String.format(Locale.US, "%.0f%%", stratProfile.maxAdverseWickRatio * 100.0),
                                onMinus = {
                                    viewModel.tuneStrategyParametersNow(
                                        strategyId = selectedModel.id,
                                        maxAdverseWickRatio = (stratProfile.maxAdverseWickRatio - 0.03).coerceAtLeast(0.28),
                                    )
                                },
                                onPlus = {
                                    viewModel.tuneStrategyParametersNow(
                                        strategyId = selectedModel.id,
                                        maxAdverseWickRatio = (stratProfile.maxAdverseWickRatio + 0.03).coerceAtMost(0.55),
                                    )
                                },
                            )
                            PerStrategyParamTuneRow(
                                labelFa = "گیت احتمال برد شبکه عصبی برای این استراتژی",
                                valueText = String.format(Locale.US, "%.0f%%", stratProfile.neuralWinProbGatePct),
                                onMinus = {
                                    viewModel.tuneStrategyParametersNow(
                                        strategyId = selectedModel.id,
                                        neuralWinProbGatePct = (stratProfile.neuralWinProbGatePct - 2.0).coerceAtLeast(45.0),
                                    )
                                },
                                onPlus = {
                                    viewModel.tuneStrategyParametersNow(
                                        strategyId = selectedModel.id,
                                        neuralWinProbGatePct = (stratProfile.neuralWinProbGatePct + 2.0).coerceAtMost(75.0),
                                    )
                                },
                            )
                        }
                    }

                    // کشویی ۲: تیونینگ تک‌تک ۲۸ ویژگی یادگرفته‌شده شبکه عصبی مختص همین استراتژی (پیش‌فرض بسته)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(AurumColors.SurfaceAlt)
                            .border(0.8.dp, AurumColors.Green.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showFeaturesDrawer = !showFeaturesDrawer },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                modifier = Modifier.weight(1f).padding(end = 6.dp),
                                text = "🧠 تیونینگ تک‌تک ۲۸ ویژگی یادگرفته‌شده در «${selectedModel.badgeFa}»",
                                style = MaterialTheme.typography.labelMedium,
                                color = AurumColors.Green,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (showFeaturesDrawer) "▲ بستن" else "▼ باز کردن (۲۸ ویژگی)",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.Cyan,
                            )
                        }
                        if (showFeaturesDrawer) {
                            stratProfile.featureTunings.forEach { feat ->
                                var expandedFeat by rememberSaveable(selectedModel.id, feat.featureIndex) {
                                    mutableStateOf(false)
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AurumColors.Bg)
                                        .border(
                                            0.8.dp,
                                            if (feat.isManuallyTuned) AurumColors.Gold.copy(alpha = 0.6f) else AurumColors.Border,
                                            RoundedCornerShape(8.dp),
                                        )
                                        .padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { expandedFeat = !expandedFeat },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "#${feat.featureIndex + 1} ${feat.featureTitleFa}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AurumColors.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Pill(
                                            text = "ضریب ${String.format(Locale.US, "%.2fx", feat.tuningMultiplier)} · وزن ${String.format(Locale.US, "%+.2f", feat.learnedWeight)}",
                                            color = if (feat.learnedWeight >= 0.0) AurumColors.Green else AurumColors.Gold,
                                        )
                                    }
                                    if (expandedFeat) {
                                        Text(
                                            text = feat.featureDescriptionFa,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AurumColors.TextSecondary,
                                        )
                                        PerStrategyParamTuneRow(
                                            labelFa = "ضریب تاثیر ویژگی در ${selectedModel.badgeFa}",
                                            valueText = String.format(Locale.US, "%.2fx (توجه %.1f%%)", feat.tuningMultiplier, feat.attentionSharePct),
                                            onMinus = {
                                                viewModel.tuneStrategyFeatureNow(
                                                    strategyId = selectedModel.id,
                                                    featureIndex = feat.featureIndex,
                                                    tuningMultiplier = (feat.tuningMultiplier - 0.10).coerceAtLeast(0.20),
                                                )
                                            },
                                            onPlus = {
                                                viewModel.tuneStrategyFeatureNow(
                                                    strategyId = selectedModel.id,
                                                    featureIndex = feat.featureIndex,
                                                    tuningMultiplier = (feat.tuningMultiplier + 0.10).coerceAtMost(2.50),
                                                )
                                            },
                                        )
                                        PerStrategyParamTuneRow(
                                            labelFa = "وزن یادگرفته‌شده شبکه عصبی (Learned Weight)",
                                            valueText = String.format(Locale.US, "%+.2f", feat.learnedWeight),
                                            onMinus = {
                                                viewModel.tuneStrategyFeatureNow(
                                                    strategyId = selectedModel.id,
                                                    featureIndex = feat.featureIndex,
                                                    learnedWeight = (feat.learnedWeight - 0.08).coerceAtLeast(-3.50),
                                                )
                                            },
                                            onPlus = {
                                                viewModel.tuneStrategyFeatureNow(
                                                    strategyId = selectedModel.id,
                                                    featureIndex = feat.featureIndex,
                                                    learnedWeight = (feat.learnedWeight + 0.08).coerceAtMost(3.50),
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── ۱-ت. کالبدشکافی تریدی علل تارگت و استاپ (Trade Outcome Forensics) ──
        SectionCard(
            title = "🔬 کالبدشکافی تریدی علل تارگت (TP) و استاپ (SL) توسط هوش عصبی",
            onCopy = { viewModel.copyNeuralBrainSection("forensics") },
            subtitle = "تحلیل آماری عوامل اصلی موفقیت معاملات، دلایل اصلی استاپ خوردن و قوانین طلایی استخراج‌شده برای ترید",
            initiallyExpanded = false,
        ) {
            val tf = neuralState.tradeForensics
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "⏱ مقایسه عملکرد تایم‌فریم‌ها: ${tf.bestTimeframeSummaryFa}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AurumColors.Cyan,
                    fontWeight = FontWeight.Bold,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(AurumColors.SurfaceAlt)
                        .border(0.8.dp, AurumColors.Green.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "✅ ۴ عامل اصلی معاملات برنده (TP Drivers):",
                        style = MaterialTheme.typography.labelMedium,
                        color = AurumColors.Green,
                        fontWeight = FontWeight.Bold,
                    )
                    tf.topWinDriversFa.forEach { d ->
                        Text(text = "• $d", style = MaterialTheme.typography.labelSmall, color = AurumColors.TextPrimary)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(AurumColors.SurfaceAlt)
                        .border(0.8.dp, AurumColors.Red.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "⛔ ۴ علت اصلی استاپ خوردن معاملات (SL Forensics):",
                        style = MaterialTheme.typography.labelMedium,
                        color = AurumColors.Red,
                        fontWeight = FontWeight.Bold,
                    )
                    tf.topLossCausesFa.forEach { c ->
                        Text(text = "• $c", style = MaterialTheme.typography.labelSmall, color = AurumColors.TextPrimary)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(AurumColors.SurfaceAlt)
                        .border(0.8.dp, AurumColors.Gold.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "📌 قوانین عملیاتی ترید استخراج‌شده توسط شبکه عصبی:",
                        style = MaterialTheme.typography.labelMedium,
                        color = AurumColors.Gold,
                        fontWeight = FontWeight.Bold,
                    )
                    tf.actionableTradingRulesFa.forEach { r ->
                        Text(text = r, style = MaterialTheme.typography.labelSmall, color = AurumColors.TextPrimary)
                    }
                }
            }
        }

        // ── ۱-ج. ماتریس برتری ترید به تفکیک ۵ مدل باقی‌مانده (بیس + چهار تک‌مدل) ──
        SectionCard(
            title = "🏆 ماتریس برتری ترید ${neuralState.strategyEdgeMatrix.size} مدل (نرخ برد، Profit Factor و امید ریاضی E[R])",
            onCopy = { viewModel.copyNeuralBrainSection("matrix") },
            subtitle = "رتبه‌بندی تریدی مدل‌های ایچیموکو (بیس + چهار تک‌مدل) بر اساس بازدهی واقعی و امتیاز لبه ترید",
            initiallyExpanded = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val filteredMatrix = remember(neuralState.strategyEdgeMatrix) {
                    neuralState.strategyEdgeMatrix
                }

                filteredMatrix.forEach { item ->
                    val scoreColor = when {
                        item.edgeScore >= 75 -> AurumColors.Green
                        item.edgeScore >= 55 -> AurumColors.Gold
                        else -> AurumColors.Red
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(AurumColors.SurfaceAlt)
                            .border(0.8.dp, scoreColor.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                modifier = Modifier.weight(1f).padding(end = 6.dp),
                                text = item.strategyBadgeFa,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.isDriveBookStrategy) AurumColors.Cyan else AurumColors.Gold,
                                fontWeight = FontWeight.Bold,
                            )
                            Pill(
                                text = "Edge: ${item.edgeScore}/100 · E[R]=${String.format(Locale.US, "%+.2fR", item.expectancyR)}",
                                color = scoreColor,
                            )
                        }
                        Text(
                            text = item.strategyTitleFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.TextPrimary,
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "معاملات: %d · برد: %.1f%% · PF: %.2f · بهترین تایم: %s · بهترین نماد: %s",
                                item.tradesCount,
                                item.winRatePercent,
                                item.profitFactor,
                                item.bestTimeframeLabel,
                                item.bestSymbol,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.TextSecondary,
                        )
                        Text(
                            text = item.tradingVerdictFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = scoreColor,
                        )
                    }
                }
            }
        }

        }
        if (neuralPage == "یادگیری") {
        // ── ۱-د. هیچ کارت سشنی نمایش داده نمی‌شود؛ یادگیری ساعت‌محور نیست ────────────
        // کاربر خواست زمان‌بندی سشن‌ها اصلاً در یادگیری نباشد. تنها بازدارندهٔ زمانی که می‌ماند
        // «بازار بسته» است و در کارت ایمنی ورود نشان داده می‌شود.

        SectionCard(
            title = "💡 خلاصه آموخته‌ها و برداشت‌های شبکه عصبی به زبان ساده",
            onCopy = { viewModel.copyNeuralBrainSection("insights") },
            subtitle = "توضیح کامل قواعدی که هوش عصبی از رفتار کندل‌ها، ایچیموکو و نتایج معاملات استخراج کرده است",
            initiallyExpanded = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                neuralState.learnedInsightsFeedFa.forEach { insight ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(AurumColors.SurfaceAlt)
                            .border(0.7.dp, AurumColors.Line, RoundedCornerShape(9.dp))
                            .padding(9.dp),
                    ) {
                        Text(
                            text = insight,
                            style = MaterialTheme.typography.bodySmall,
                            color = AurumColors.TextPrimary,
                            lineHeight = 19.sp,
                        )
                    }
                }
            }
        }

        }
        if (neuralPage == "تحلیل پیشرفته") {
        // ── ۳. وضعیت یادگیری به تفکیک ۴ دسته بازار (رمزارز، طلا/نقره، فارکس، شاخص) ──
        SectionCard(
            title = "📊 دانش شبکه به تفکیک ۴ دسته بازار (Crypto / Gold-Silver / Forex / Dow)",
            onCopy = { viewModel.copyNeuralBrainSection("categories") },
            subtitle = "بهترین رژیم سودده و بدترین تله ممنوعه کشف‌شده در هر دسته دارایی",
            initiallyExpanded = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                neuralState.categoryStats.forEach { cat ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AurumColors.SurfaceAlt)
                            .border(0.8.dp, AurumColors.Line, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                modifier = Modifier.weight(1f).padding(end = 6.dp),
                                text = cat.categoryTitleFa,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AurumColors.Gold,
                                fontWeight = FontWeight.Bold,
                            )
                            Pill(
                                text = "${cat.learnedTrades} معامله · برد ${String.format(Locale.US, "%.1f%%", cat.winRatePercent)}",
                                color = if (cat.winRatePercent >= 50.0) AurumColors.Green else AurumColors.Cyan,
                            )
                        }
                        Text(
                            text = "✅ بهترین رژیم سودده: ${cat.bestConditionSummaryFa}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.Green,
                        )
                        Text(
                            text = "⛔ پرخطرترین تله (No-Trade): ${cat.worstNoTradeConditionSummaryFa}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cat.noTradeConditionCount > 0) AurumColors.Red else AurumColors.TextSecondary,
                        )
                    }
                }
            }
        }

        // ── ۴. رژیم‌های ممنوعه ورود (No-Trade Regimes) و الگوهای طلایی سودده ──────
        SectionCard(
            title = "🛑 تله‌های ممنوعه (No-Trade) و 🎯 الگوهای طلایی کشف‌شده",
            onCopy = { viewModel.copyNeuralBrainSection("clusters") },
            subtitle = "خوشه‌های شرایطی که شبکه با آمار بیزین (Thompson Beta Posterior) دسته‌بندی کرده است",
            initiallyExpanded = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "⛔ رژیم‌های ممنوعه ورود (${neuralState.noTradeClusters.size} مورد):",
                    style = MaterialTheme.typography.labelMedium,
                    color = AurumColors.Red,
                    fontWeight = FontWeight.Bold,
                )
                if (neuralState.noTradeClusters.isEmpty()) {
                    Text(
                        text = "هنوز خوشه ضررده پرتکراری ثبت نشده است؛ با بسته شدن معاملات، تله‌های بازار اینجا فهرست می‌شوند.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AurumColors.TextMuted,
                    )
                } else {
                    neuralState.noTradeClusters.forEach { cl ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AurumColors.Red.copy(alpha = 0.10f))
                                .border(0.8.dp, AurumColors.Red.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(8.dp),
                        ) {
                            Text(
                                text = "⛔ ${cl.conditionDescriptionFa}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AurumColors.Red,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "تعداد: %d معامله (%d برد / %d باخت) · احتمال برد بیزین: %.0f%% · میانگین بازده: %+.2fR",
                                    cl.totalCount,
                                    cl.winCount,
                                    cl.lossCount,
                                    cl.posteriorWinProb * 100.0,
                                    cl.avgR,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextPrimary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "🎯 الگوهای طلایی سودده (${neuralState.winningClusters.size} مورد):",
                    style = MaterialTheme.typography.labelMedium,
                    color = AurumColors.Green,
                    fontWeight = FontWeight.Bold,
                )
                if (neuralState.winningClusters.isEmpty()) {
                    Text(
                        text = "در انتظار ثبت اولین معاملات برنده برای استخراج الگوهای طلایی.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AurumColors.TextMuted,
                    )
                } else {
                    neuralState.winningClusters.forEach { cl ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AurumColors.Green.copy(alpha = 0.10f))
                                .border(0.8.dp, AurumColors.Green.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(8.dp),
                        ) {
                            Text(
                                text = "✅ ${cl.conditionDescriptionFa}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AurumColors.Green,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "تعداد: %d معامله (%d برد / %d باخت) · احتمال برد بیزین: %.0f%% · میانگین بازده: %+.2fR",
                                    cl.totalCount,
                                    cl.winCount,
                                    cl.lossCount,
                                    cl.posteriorWinProb * 100.0,
                                    cl.avgR,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextPrimary,
                            )
                        }
                    }
                }
            }
        }

        // ── ۵. وزن و اهمیت ۲۸ ویژگی ورودی شبکه (FT-Transformer Self-Attention) ──
        SectionCard(
            title = "⚖️ کالبدشکافی ۲۸ ویژگی ایچیموکو در مغز شبکه (FT-Attention Weights)",
            onCopy = { viewModel.copyNeuralBrainSection("features") },
            subtitle = "چهار ورودی سنجش ۱H/۴H در مسیر جداگانه‌اند و سهم توجه ندارند؛ اعداد دیگر وزن‌های خام، نه اثر علّی هستند.",
            initiallyExpanded = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                neuralState.featureInsights.forEach { feat ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AurumColors.SurfaceAlt)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = feat.titleFa,
                                style = MaterialTheme.typography.bodySmall,
                                color = AurumColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Pill(
                                text = if (feat.index >= 25) "بدون سهم توجه" else "شاخص وزن خام: ${feat.attentionPercent}%",
                                color = AurumColors.Gold,
                            )
                        }
                        Text(
                            text = feat.impactLabelFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (feat.netWeightImpact >= 0.0) AurumColors.Green else AurumColors.Red,
                        )
                        Text(
                            text = feat.explanationFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = AurumColors.TextSecondary,
                        )
                    }
                }
            }
        }

        // ── ۶. ارزیابی زنده ۱۵ نماد توسط شبکه عصبی در همین لحظه ──────────────────
        SectionCard(
            title = "📡 ارزیابی لحظه‌ای ۱۵ نماد از نگاه شبکه عصبی (15m + 5m)",
            onCopy = { viewModel.copyNeuralBrainSection("live15") },
            subtitle = "پیش‌بینی احتمال برد، امید ریاضی R و تشخیص تله ممنوعه برای شرایط فعلی هر نماد",
            initiallyExpanded = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                V1Universe.allSymbols.forEach { sym ->
                    val dual = dualReports[sym]
                    val rep15 = dual?.report15m
                    val rep5 = dual?.report5m
                    val eval15 = rep15?.let { viewModel.evaluateReportWithNeuralEngine(it) }
                    val eval5 = rep5?.let { viewModel.evaluateReportWithNeuralEngine(it) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AurumColors.SurfaceAlt)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                modifier = Modifier.weight(1f).padding(end = 6.dp),
                                text = sym,
                                style = MaterialTheme.typography.bodySmall,
                                color = AurumColors.Gold,
                                fontWeight = FontWeight.Bold,
                            )
                            val bad = (eval15?.isNoTradeCondition == true) || (eval5?.isNoTradeCondition == true)
                            Pill(
                                text = if (bad) "⛔ هشدار رژیم پرخطر" else "🟢 رژیم مجاز",
                                color = if (bad) AurumColors.Red else AurumColors.Green,
                            )
                        }
                        if (eval15 != null) {
                            Text(
                                text = "⏱ 15m: ${eval15.summaryFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextPrimary,
                            )
                        }
                        if (eval5 != null) {
                            Text(
                                text = "⏱ 5m: ${eval5.summaryFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        }

        }
        if (neuralPage == "یادگیری") {
        // ── ۷. دفترچه درس‌های اخیر که شبکه از تک‌تک معاملات یاد گرفته است ─────────
        SectionCard(
            title = "📖 تاریخچه درس‌های استخراج‌شده از معاملات (${neuralState.recentLessons.size} درس اخیر)",
            onCopy = { viewModel.copyNeuralBrainSection("lessons") },
            subtitle = "هر معامله بسته‌شده چه درسی به شبکه عصبی داده و کدام وزن‌ها را تغییر داده است",
            initiallyExpanded = false,
        ) {
            if (neuralState.recentLessons.isEmpty()) {
                Text(
                    text = "هنوز معامله بسته‌شده‌ای در حافظه تجربه شبکه ثبت نشده است. به محض بسته شدن هر معامله (با سود یا ضرر)، درس استخراج‌شده در اینجا شرح داده می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AurumColors.TextMuted,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    neuralState.recentLessons.forEach { lesson ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AurumColors.SurfaceAlt)
                                .border(
                                    0.8.dp,
                                    if (lesson.won) AurumColors.Green.copy(alpha = 0.4f) else AurumColors.Red.copy(alpha = 0.4f),
                                    RoundedCornerShape(8.dp),
                                )
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                                    text = "${lesson.symbol} [${lesson.timeframeLabel}] · ${if (lesson.won) "برد ✅" else "باخت ❌"} (${String.format(Locale.US, "%+.2fR", lesson.achievedR)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (lesson.won) AurumColors.Green else AurumColors.Red,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = formatDateTime(lesson.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AurumColors.TextMuted,
                                )
                            }
                            Text(
                                text = lesson.lessonLearnedFa,
                                style = MaterialTheme.typography.labelSmall,
                                color = AurumColors.TextPrimary,
                            )
                        }
                    }
                }
            }
        }

        }
        // گالری تصویری در این صفحه وجود ندارد.
    }
}

/** متن قابل‌کپی توضیحات دستیار ایچیموکو برای نماد انتخاب‌شده. */
private fun buildAssistantCopyText(coaching: com.aurum.edge.core.MasterIchimokuSymbolCoaching?): String {
    if (coaching == null) {
        return "توضیحات دستیار ایچیموکو برای این نماد هنوز آماده نیست؛ ابتدا گزارش دو تایم‌فریم ساخته شود."
    }
    val r = com.aurum.edge.core.NeuralReportText
    return r.renderSection(
        titleFa = "دستیار ترید ایچیموکو — ${coaching.symbol} (${coaching.timeframeLabel})",
        lines = buildList {
            add(r.label("جهت", if (coaching.direction == SignalAction.BUY) "خرید" else "فروش"))
            add(r.label("امتیاز ایچیموکوی جهانی", coaching.worldClassIchimokuScore.toString()))
            add(r.label("درجهٔ استاد", coaching.masterGradeFa))
            add(r.label("نوع موج هوسودا", coaching.hosodaWaveTypeFa))
            add(r.label("چرخهٔ زمان هوسودا", coaching.hosodaTimeCycleStatusFa))
            add(r.label("اهداف کیسانچی", coaching.keisanchiTargetsSummaryFa))
            add(r.label("توافق چند استراتژی", coaching.multiStrategyAgreementSummaryFa))
            add("")
            add(coaching.masterVerdictFa)
            if (coaching.executionPlanStepsFa.isNotEmpty()) {
                add("")
                add("مراحل اجرا:")
                coaching.executionPlanStepsFa.forEach { add("• $it") }
            }
            if (coaching.activePitfallsFa.isNotEmpty()) {
                add("")
                add("تله‌های فعال:")
                coaching.activePitfallsFa.forEach { add("• $it") }
            }
            if (coaching.driveBooksTelemetryFa.isNotEmpty()) {
                add("")
                add("تله‌متری ۹ لایهٔ ساختاری:")
                coaching.driveBooksTelemetryFa.forEach { add("• $it") }
            }
        },
    )
}

@Composable
private fun PerStrategyParamTuneRow(
    labelFa: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(AurumColors.Bg)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = labelFa,
            style = MaterialTheme.typography.labelSmall,
            color = AurumColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(AurumColors.SurfaceAlt)
                    .border(0.8.dp, AurumColors.Border, RoundedCornerShape(6.dp))
                    .clickable { onMinus() }
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(text = "−", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AurumColors.Gold)
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = AurumColors.Cyan,
                fontWeight = FontWeight.Bold,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(AurumColors.SurfaceAlt)
                    .border(0.8.dp, AurumColors.Border, RoundedCornerShape(6.dp))
                    .clickable { onPlus() }
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(text = "+", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AurumColors.Green)
            }
        }
    }
}


/**
 * کارت «دلیل برد/باخت» در صفحهٔ هوش عصبی.
 *
 * هر معاملهٔ بسته در لحظهٔ بسته شدن یک متن دلیل می‌گیرد (`PaperTrade.outcomeReasonFa`) و چند
 * برچسب قابل شمارش (`outcomeTags`). این کارت همان برچسب‌ها را می‌شمارد و می‌گوید کدام حالت
 * بازار بیشترین همراهی را با باخت (و با برد) داشته است — بدون حدس، فقط از آمار معامله‌های خودتان.
 */
@Composable
private fun TradeOutcomeReasonCard(trades: List<com.aurum.edge.core.PaperTrade>) {
    val closed = remember(trades) {
        trades.filter { !it.isOpen && !it.isBacktest && it.pnlUsd != null }
    }
    if (closed.isEmpty()) return
    val explained = remember(closed) { closed.count { it.outcomeReasonFa.isNotBlank() } }
    val summary = remember(closed) { com.aurum.edge.core.TradeOutcomeExplainer.summaryFa(closed) }
    val stats = remember(closed) { com.aurum.edge.core.TradeOutcomeExplainer.aggregate(closed) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(AurumColors.SurfaceAlt)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "🧾 دلیل برد و باخت",
            color = AurumColors.Gold,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "از ${closed.size} معاملهٔ بسته، برای $explained معامله دلیل نوشته شده است.",
            color = AurumColors.TextSecondary,
            fontSize = 10.sp,
        )
        Text(
            text = summary,
            color = AurumColors.TextPrimary,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )
        stats.take(5).forEach { stat ->
            Text(
                text = "• ${stat.titleFa}: ${stat.wins} برد / ${stat.losses} باخت · " +
                    "نرخ برد ${"%.0f".format(java.util.Locale.US, stat.winRatePct)}٪ · " +
                    "خالص ${"%+.2f".format(java.util.Locale.US, stat.netPnlUsd)} دلار",
                color = if (stat.losses > stat.wins) Color(0xFFFF8A80) else AurumColors.TextSecondary,
                fontSize = 10.sp,
                lineHeight = 14.sp,
            )
        }
    }
}
