package com.example.domain

import com.example.data.model.ActionRecommendation
import com.example.data.model.OhlcCandle
import com.example.data.model.TechnicalIndicators
import com.example.data.model.TrendSignal
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object TechnicalAnalyzer {

    fun analyze(candles: List<OhlcCandle>): TechnicalIndicators {
        if (candles.isEmpty()) {
            return TechnicalIndicators(
                ma20 = null,
                ma50 = null,
                rsi14 = null,
                macdLine = null,
                macdSignal = null,
                macdHistogram = null,
                bbUpper = null,
                bbMiddle = null,
                bbLower = null,
                atr14 = null,
                volumeRatio = null,
                support20 = null,
                resistance20 = null,
                trendScore = 50,
                trendSignal = TrendSignal.NEUTRAL,
                recommendation = ActionRecommendation.HOLD_WATCH,
                suggestedEntryLow = 0.0,
                suggestedEntryHigh = 0.0,
                targetPrice1 = 0.0,
                targetPrice2 = 0.0,
                stopLossPrice = 0.0,
                potentialUpsidePct = 0.0,
                riskDownsidePct = 0.0,
                reasoningBullets = listOf("Chưa đủ dữ liệu nến từ Entrade X để tính chỉ báo kỹ thuật.")
            )
        }

        val closes = candles.map { it.close }
        val last = closes.last()
        val prev = if (closes.size >= 2) closes[closes.size - 2] else last

        val ma20 = sma(closes, 20)
        val ma50 = sma(closes, 50)
        val rsi14 = rsi(closes, 14)
        val (macdLine, macdSignal, macdHist) = macd(closes)
        val (bbUpper, bbMiddle, bbLower) = bollingerBands(closes, 20, 2.0)
        val atr14 = atr(candles, 14) ?: (last * 0.025)
        val volRatio = volumeRatio(candles, 20)

        val recent20 = candles.takeLast(min(20, candles.size))
        val support20 = recent20.minOfOrNull { it.low } ?: (last * 0.95)
        val resistance20 = recent20.maxOfOrNull { it.high } ?: (last * 1.05)

        val reasons = mutableListOf<String>()
        var score = 50

        // 1. Price vs MA20 & MA50
        if (ma20 != null) {
            if (last > ma20) {
                score += 12
                reasons += "Giá (${fmtPrice(last)}) đang nằm trên MA20 (${fmtPrice(ma20)}), giữ động lượng ngắn hạn tích cực."
            } else {
                score -= 10
                reasons += "Giá (${fmtPrice(last)}) đang dưới MA20 (${fmtPrice(ma20)}), cần theo dõi áp lực cung ngắn hạn."
            }
        }
        if (ma50 != null && ma20 != null) {
            if (ma20 > ma50) {
                score += 10
                reasons += "Đường MA20 nằm trên MA50 (${fmtPrice(ma50)}) xác nhận cấu trúc xu hướng tăng trung hạn."
            } else {
                score -= 8
                reasons += "Đường MA20 nằm dưới MA50 (${fmtPrice(ma50)}), xu hướng trung hạn chưa bứt phá."
            }
        }

        // 2. RSI(14)
        if (rsi14 != null) {
            when {
                rsi14 < 30 -> {
                    score += 8
                    reasons += "RSI(14) = ${fmt1(rsi14)} rơi vào vùng quá bán (<30), khả năng xuất hiện nhịp hồi kỹ thuật."
                }
                rsi14 in 45.0..68.0 -> {
                    score += 9
                    reasons += "RSI(14) = ${fmt1(rsi14)} ở vùng khỏe mạnh, còn dư địa tăng trước khi chạm quá mua."
                }
                rsi14 > 72 -> {
                    score -= 10
                    reasons += "RSI(14) = ${fmt1(rsi14)} ở vùng quá mua (>70), rủi ro điều chỉnh ngắn hạn tăng cao."
                }
                rsi14 in 30.0..45.0 -> {
                    score -= 2
                    reasons += "RSI(14) = ${fmt1(rsi14)} còn yếu, nên chờ tín hiệu xác nhận dòng tiền quay lại."
                }
            }
        }

        // 3. MACD momentum
        if (macdLine != null && macdSignal != null && macdHist != null) {
            if (macdLine > macdSignal && macdHist > 0) {
                score += 11
                reasons += "MACD cắt lên đường Signal với Histogram dương, phe mua đang kiểm soát."
            } else if (macdLine < macdSignal && macdHist < 0) {
                score -= 9
                reasons += "MACD nằm dưới Signal, động lượng tăng đang suy yếu."
            }
        }

        // 4. Volume confirmation
        if (volRatio != null) {
            val isGreen = last >= prev
            if (volRatio >= 1.25 && isGreen) {
                score += 10
                reasons += "Khối lượng bùng nổ x${fmt2(volRatio)} so với TB 20 phiên kèm giá xanh."
            } else if (volRatio >= 1.35 && !isGreen) {
                score -= 10
                reasons += "Áp lực bán gia tăng với khối lượng x${fmt2(volRatio)} TB 20 phiên."
            }
        }

        // 5. Short-term breakout
        if (last >= resistance20 * 0.99 && resistance20 > support20) {
            score += 6
            reasons += "Giá đang tiệm cận vùng kháng cự 20 phiên (${fmtPrice(resistance20)})."
        }

        val clampedScore = score.coerceIn(5, 96)
        val trendSignal = when {
            clampedScore >= 75 -> TrendSignal.STRONG_UP
            clampedScore >= 60 -> TrendSignal.UP
            clampedScore >= 40 -> TrendSignal.NEUTRAL
            clampedScore >= 25 -> TrendSignal.DOWN
            else -> TrendSignal.STRONG_DOWN
        }

        val recommendation = when {
            rsi14 != null && rsi14 > 74 -> ActionRecommendation.TAKE_PROFIT
            clampedScore >= 74 && (rsi14 == null || rsi14 <= 70) -> ActionRecommendation.BUY_ZONE
            clampedScore >= 60 -> ActionRecommendation.ACCUMULATE
            rsi14 != null && rsi14 < 30 -> ActionRecommendation.ACCUMULATE
            clampedScore >= 40 -> ActionRecommendation.HOLD_WATCH
            else -> ActionRecommendation.AVOID_SELL
        }

        // Compute realistic reference zones using ATR & 20-day S/R
        val safeBase = if (last > 0) last else 1.0
        val entryLow = roundTick(max(support20, safeBase - atr14 * 0.65))
        val entryHigh = roundTick(min(safeBase + atr14 * 0.25, max(entryLow * 1.01, safeBase)))
        val stopLoss = roundTick(max(safeBase * 0.85, min(entryLow - atr14 * 1.05, safeBase - atr14 * 1.4)))
        val target1 = roundTick(max(resistance20, safeBase + atr14 * 2.0))
        val target2 = roundTick(max(target1 * 1.05, safeBase + atr14 * 3.4))

        val upsidePct = ((target1 - safeBase) / safeBase) * 100.0
        val riskPct = ((safeBase - stopLoss) / safeBase) * 100.0

        return TechnicalIndicators(
            ma20 = ma20,
            ma50 = ma50,
            rsi14 = rsi14,
            macdLine = macdLine,
            macdSignal = macdSignal,
            macdHistogram = macdHist,
            bbUpper = bbUpper,
            bbMiddle = bbMiddle,
            bbLower = bbLower,
            atr14 = atr14,
            volumeRatio = volRatio,
            support20 = support20,
            resistance20 = resistance20,
            trendScore = clampedScore,
            trendSignal = trendSignal,
            recommendation = recommendation,
            suggestedEntryLow = entryLow,
            suggestedEntryHigh = entryHigh,
            targetPrice1 = target1,
            targetPrice2 = target2,
            stopLossPrice = stopLoss,
            potentialUpsidePct = upsidePct,
            riskDownsidePct = max(0.0, riskPct),
            reasoningBullets = reasons.ifEmpty {
                listOf("Biến động giá đang ở trạng thái cân bằng giữa cung và cầu.")
            }
        )
    }

    fun smaSeries(values: List<Double>, period: Int): List<Double?> {
        if (values.isEmpty() || period <= 0) return emptyList()
        var runningSum = 0.0
        return values.mapIndexed { index, value ->
            runningSum += value
            if (index >= period) {
                runningSum -= values[index - period]
            }
            if (index >= period - 1) runningSum / period else null
        }
    }

    private fun sma(values: List<Double>, period: Int): Double? {
        if (values.size < period || period <= 0) return null
        return values.takeLast(period).average()
    }

    private fun emaSeries(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty()) return emptyList()
        val k = 2.0 / (period + 1)
        val result = ArrayList<Double>(values.size)
        var ema = values.first()
        result.add(ema)
        for (i in 1 until values.size) {
            ema = values[i] * k + ema * (1.0 - k)
            result.add(ema)
        }
        return result
    }

    private fun rsi(closes: List<Double>, period: Int): Double? {
        if (closes.size <= period) return null
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff >= 0) gainSum += diff else lossSum += -diff
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        for (i in (period + 1) until closes.size) {
            val diff = closes[i] - closes[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
        }
        if (avgLoss == 0.0) return 100.0
        val rs = avgGain / avgLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    private fun macd(closes: List<Double>): Triple<Double?, Double?, Double?> {
        if (closes.size < 35) return Triple(null, null, null)
        val ema12 = emaSeries(closes, 12)
        val ema26 = emaSeries(closes, 26)
        val macdSeries = closes.indices.map { ema12[it] - ema26[it] }
        val signalSeries = emaSeries(macdSeries, 9)
        val m = macdSeries.last()
        val s = signalSeries.last()
        return Triple(m, s, m - s)
    }

    private fun bollingerBands(closes: List<Double>, period: Int, mult: Double): Triple<Double?, Double?, Double?> {
        if (closes.size < period) return Triple(null, null, null)
        val window = closes.takeLast(period)
        val mean = window.average()
        val variance = window.sumOf { (it - mean) * (it - mean) } / period
        val std = sqrt(variance)
        return Triple(mean + mult * std, mean, mean - mult * std)
    }

    private fun atr(candles: List<OhlcCandle>, period: Int): Double? {
        if (candles.size < 2) return null
        val trs = ArrayList<Double>(candles.size - 1)
        for (i in 1 until candles.size) {
            val cur = candles[i]
            val prevClose = candles[i - 1].close
            val tr = max(
                cur.high - cur.low,
                max(abs(cur.high - prevClose), abs(cur.low - prevClose))
            )
            trs.add(tr)
        }
        val slice = if (trs.size >= period) trs.takeLast(period) else trs
        return slice.average()
    }

    private fun volumeRatio(candles: List<OhlcCandle>, period: Int): Double? {
        if (candles.size < 2) return null
        val lastVol = candles.last().volume
        val prevSlice = candles.dropLast(1).takeLast(min(period, candles.size - 1))
        val avg = prevSlice.map { it.volume }.average()
        if (avg <= 0.0) return null
        return lastVol / avg
    }

    private fun roundTick(price: Double): Double {
        return when {
            price >= 50000 -> kotlin.math.round(price / 100.0) * 100.0
            price >= 10000 -> kotlin.math.round(price / 50.0) * 50.0
            else -> kotlin.math.round(price / 10.0) * 10.0
        }
    }

    private fun fmtPrice(vnd: Double): String {
        return String.format(Locale.US, "%,.0fđ", vnd)
    }

    private fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v)
    private fun fmt2(v: Double): String = String.format(Locale.US, "%.2f", v)
}
