package com.aurum.edge.core

import com.aurum.edge.domain.Interval
import com.aurum.edge.domain.SignalAction
import org.junit.Assert.*
import org.junit.Test

class NeuralTraceReportTest {
    private fun trade(id: String, pnl: Double?, probability: Double) = PaperTrade(id = id, symbol = "XAU/USD", interval = Interval.M5,
        action = SignalAction.BUY, entry = 100.0, stopLoss = 90.0, takeProfit = 120.0, confidence = 80.0, riskReward = 2.0,
        openedAt = 2000L, closedAt = 3000L, pnlUsd = pnl, fixedRiskUsd = 5.0, signalBarTime = 1000L,
        neuralEntryObservation = NeuralEntryObservation(schema = 1, evaluatedAt = 2000L, signalBarTime = 1000L,
            features = List(24) { 0.0 }, conditionKey = "test", predictedWinProbability = probability, expectedR = 1.0))
    @Test fun `audit uses valid pre-entry predictions and excludes zero outcomes`() {
        val win = trade("w", 10.0, 0.8); val loss = trade("l", -5.0, 0.4); val zero = trade("z", 0.0, 0.7)
        val invalid = trade("i", 10.0, 0.8).copy(signalBarTime = 999L)
        val result = NeuralTraceReport.build(listOf(win, loss, zero, invalid))
        assertEquals(4, result.entryObservationPresent); assertEquals(3, result.entryObservationValid); assertEquals(2, result.closedDecisiveValid)
        assertEquals(0.5, result.winRate!!, 1e-9); assertEquals(0.1, result.brierScore!!, 1e-9)
        assertEquals(0.5, result.meanRealizedR!!, 1e-9); assertEquals(2, result.buckets.sumOf { it.count })
    }
    @Test fun `empty evidence remains unknown`() {
        val report = NeuralTraceReport.build(emptyList()); assertNull(report.winRate); assertNull(report.brierScore); assertEquals(0, report.rSampleCount)
    }
}
