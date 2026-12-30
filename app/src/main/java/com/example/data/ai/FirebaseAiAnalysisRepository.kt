package com.example.data.ai

import android.util.Log
import com.example.data.model.ActionRecommendation
import com.example.data.model.AiMarketScanItem
import com.example.data.model.AiMarketScanReport
import com.example.data.model.AiStockReport
import com.example.data.model.IndexQuote
import com.example.data.model.StockQuote
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

private const val TAG = "FirebaseAiRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val SHARED_SYSTEM_INSTRUCTION = content {
    text(
        """
        Bạn là chuyên gia phân tích kỹ thuật chứng khoán Việt Nam trên ứng dụng Entrade AI (dữ liệu từ Entrade X / DNSE).
        Nhiệm vụ:
        - Phân tích hoàn toàn dựa trên dữ liệu giá, khối lượng và chỉ báo kỹ thuật (MA20, MA50, RSI14, MACD, Bollinger Bands, Hỗ trợ/Kháng cự) được cung cấp trong prompt.
        - Trả lời súc tích, rõ ràng, thực tế bằng tiếng Việt.
        - Không tự bịa tin tức doanh nghiệp chưa có trong dữ liệu; nêu rõ khi nào nên canh mua thăm dò, chốt lời hoặc hạ tỷ trọng/cắt lỗ để quản trị rủi ro.
        - Luôn giữ thái độ khách quan, nhắc rằng phân tích chỉ mang tính tham khảo/giáo dục, không phải cam kết lợi nhuận hay lệnh giao dịch.
        """.trimIndent()
    )
}

class FirebaseAiAnalysisRepository : AiAnalysisRepository {

    private val stockReportSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Tiêu đề ngắn gọn (tối đa 12 từ) nêu xu hướng chính của cổ phiếu"),
            "recommendation" to Schema.enumeration(
                values = listOf("BUY_ZONE", "ACCUMULATE", "HOLD_WATCH", "TAKE_PROFIT", "AVOID_SELL"),
                description = "Khuyến nghị kỹ thuật tham khảo"
            ),
            "confidenceScore" to Schema.integer(description = "Điểm tin cậy kỹ thuật từ 1 đến 100"),
            "summary" to Schema.string(description = "Tóm tắt nhận định xu hướng ngắn hạn và trung hạn (2-3 câu)"),
            "timingAdvice" to Schema.string(description = "Gợi ý cụ thể thời điểm nên mua/giữ/bán và cách chia tỷ trọng vốn"),
            "riskLevel" to Schema.string(description = "Mức độ rủi ro, ví dụ: Thấp, Trung bình, Cao (Quá mua)"),
            "entryRange" to Schema.string(description = "Vùng giá mua tham khảo theo VNĐ, ví dụ: 120,000đ – 123,500đ"),
            "takeProfitRange" to Schema.string(description = "Mục tiêu chốt lời TP1 / TP2 theo VNĐ"),
            "stopLoss" to Schema.string(description = "Mức cắt lỗ đề xuất theo VNĐ"),
            "keyFactors" to Schema.array(
                items = Schema.string(),
                description = "3 đến 5 luận điểm kỹ thuật quan trọng nhất từ chỉ báo"
            ),
            "cautionNote" to Schema.string(description = "Một câu lưu ý rủi ro và nhắc chỉ mang tính tham khảo")
        )
    )

    private val marketScanSchema = Schema.obj(
        properties = mapOf(
            "marketMood" to Schema.string(description = "Trạng thái tâm lý thị trường ngắn gọn (3-6 từ)"),
            "summary" to Schema.string(description = "Tóm tắt tổng quan thị trường VN-Index và nhóm cổ phiếu khỏe (2-3 câu)"),
            "opportunities" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "symbol" to Schema.string(description = "Mã cổ phiếu đúng như trong dữ liệu"),
                        "score" to Schema.integer(description = "Điểm ưu tiên xu hướng 1-100"),
                        "signalTag" to Schema.string(description = "Nhãn ngắn: VD ĐIỂM MUA TỐT, CANH TÍCH LŨY, XU HƯỚNG KHỎE"),
                        "thesis" to Schema.string(description = "Lý do ngắn gọn 1 câu vì sao cổ phiếu này đáng chú ý")
                    )
                ),
                description = "Tối đa 5 mã có xu hướng tăng và tiềm năng lợi nhuận tốt nhất"
            ),
            "cautionTickers" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "symbol" to Schema.string(description = "Mã cổ phiếu cần thận trọng"),
                        "score" to Schema.integer(description = "Điểm kỹ thuật 1-100"),
                        "signalTag" to Schema.string(description = "Nhãn ngắn: VD QUÁ MUA, SUY YẾU, CANH CHỐT LỜI"),
                        "thesis" to Schema.string(description = "Lý do ngắn gọn 1 câu cần thận trọng")
                    )
                ),
                description = "Tối đa 3 mã quá mua hoặc suy yếu cần thận trọng"
            )
        )
    )

    private fun structuredConfig(schema: Schema, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    // Lazy initialization so Firebase.ai is only evaluated upon first request after App Check init
    private val primaryStockModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(stockReportSchema, ThinkingLevel.LOW),
            systemInstruction = SHARED_SYSTEM_INSTRUCTION
        )
    }

    private val fallbackStockModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(stockReportSchema, ThinkingLevel.MINIMAL),
            systemInstruction = SHARED_SYSTEM_INSTRUCTION
        )
    }

    private val primaryScanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(marketScanSchema, ThinkingLevel.LOW),
            systemInstruction = SHARED_SYSTEM_INSTRUCTION
        )
    }

    private val fallbackScanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(marketScanSchema, ThinkingLevel.MINIMAL),
            systemInstruction = SHARED_SYSTEM_INSTRUCTION
        )
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = chatConfig(ThinkingLevel.LOW),
            systemInstruction = SHARED_SYSTEM_INSTRUCTION
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = SHARED_SYSTEM_INSTRUCTION
        )
    }

    private val chatHistory = mutableListOf<Content>()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override suspend fun analyzeStock(quote: StockQuote): AiStockReport {
        val ind = quote.indicators
        val prompt = buildString {
            appendLine("Phân tích chi tiết cổ phiếu ${quote.meta.symbol} (${quote.meta.companyName}, ngành ${quote.meta.sector}, sàn ${quote.meta.exchange}).")
            appendLine("Dữ liệu giá thực từ Entrade X (DNSE):")
            appendLine("- Giá đóng cửa gần nhất: ${fmtVnd(quote.lastPrice)} (${fmtPct(quote.changePct)})")
            appendLine("- Mở cửa / Cao / Thấp: ${fmtVnd(quote.open)} / ${fmtVnd(quote.high)} / ${fmtVnd(quote.low)}")
            appendLine("- Khối lượng: ${String.format(Locale.US, "%,.0f", quote.volume)} (Tỷ lệ so với TB20: ${ind.volumeRatio?.let { String.format(Locale.US, "x%.2f", it) } ?: "N/A"})")
            appendLine("- MA20: ${ind.ma20?.let { fmtVnd(it) } ?: "N/A"} | MA50: ${ind.ma50?.let { fmtVnd(it) } ?: "N/A"}")
            appendLine("- RSI(14): ${ind.rsi14?.let { String.format(Locale.US, "%.1f", it) } ?: "N/A"}")
            appendLine("- MACD Line/Signal/Histogram: ${ind.macdLine?.let { String.format(Locale.US, "%.0f", it) } ?: "N/A"} / ${ind.macdSignal?.let { String.format(Locale.US, "%.0f", it) } ?: "N/A"} / ${ind.macdHistogram?.let { String.format(Locale.US, "%+.0f", it) } ?: "N/A"}")
            appendLine("- Bollinger Bands (20,2): Thấp ${ind.bbLower?.let { fmtVnd(it) } ?: "N/A"} / Giữa ${ind.bbMiddle?.let { fmtVnd(it) } ?: "N/A"} / Cao ${ind.bbUpper?.let { fmtVnd(it) } ?: "N/A"}")
            appendLine("- Hỗ trợ 20 phiên: ${ind.support20?.let { fmtVnd(it) } ?: "N/A"} | Kháng cự 20 phiên: ${ind.resistance20?.let { fmtVnd(it) } ?: "N/A"}")
            appendLine("- Điểm xu hướng định lượng nội bộ: ${ind.trendScore}/100 (${ind.trendSignal.label})")
            appendLine("- Vùng tham khảo theo ATR: Mua ${fmtVnd(ind.suggestedEntryLow)}–${fmtVnd(ind.suggestedEntryHigh)}, TP1 ${fmtVnd(ind.targetPrice1)}, TP2 ${fmtVnd(ind.targetPrice2)}, SL ${fmtVnd(ind.stopLossPrice)}")
            val last5 = quote.candles.takeLast(5).joinToString(", ") { fmtVnd(it.close) }
            appendLine("- 5 phiên gần nhất (giá đóng cửa): $last5")
            appendLine("Hãy trả về báo cáo phân tích cấu trúc JSON đầy đủ theo schema.")
        }

        val jsonString = runWithFallback(primaryStockModel, fallbackStockModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini trả về phản hồi rỗng. Vui lòng thử lại.")
        }

        val json = JSONObject(jsonString)
        val rec = runCatching {
            ActionRecommendation.valueOf(json.optString("recommendation", ind.recommendation.name))
        }.getOrDefault(ind.recommendation)
        val factorsArr = json.optJSONArray("keyFactors")
        val factors = if (factorsArr != null) {
            (0 until factorsArr.length()).mapNotNull { i -> factorsArr.optString(i).takeIf { it.isNotBlank() } }
        } else emptyList()

        return AiStockReport(
            symbol = quote.meta.symbol,
            companyName = quote.meta.companyName,
            headline = json.optString("headline", "${quote.meta.symbol} • ${ind.trendSignal.label}"),
            recommendation = rec,
            confidenceScore = json.optInt("confidenceScore", ind.trendScore).coerceIn(1, 100),
            summary = json.optString("summary", ""),
            timingAdvice = json.optString("timingAdvice", ""),
            riskLevel = json.optString("riskLevel", "Trung bình"),
            entryRange = json.optString("entryRange", "${fmtVnd(ind.suggestedEntryLow)} – ${fmtVnd(ind.suggestedEntryHigh)}"),
            takeProfitRange = json.optString("takeProfitRange", "${fmtVnd(ind.targetPrice1)} / ${fmtVnd(ind.targetPrice2)}"),
            stopLoss = json.optString("stopLoss", fmtVnd(ind.stopLossPrice)),
            keyFactors = factors.ifEmpty { ind.reasoningBullets },
            cautionNote = json.optString(
                "cautionNote",
                "Phân tích AI chỉ mang tính chất tham khảo dựa trên dữ liệu kỹ thuật từ Entrade X, không phải khuyến nghị đầu tư."
            ),
            generatedAtMs = System.currentTimeMillis(),
            isPlaceholder = false
        )
    }

    override suspend fun scanMarket(
        indices: List<IndexQuote>,
        quotes: List<StockQuote>
    ): AiMarketScanReport {
        val quoteMap = quotes.associateBy { it.meta.symbol }
        val prompt = buildString {
            appendLine("Đánh giá toàn cảnh thị trường chứng khoán Việt Nam và lọc cơ hội theo xu hướng tăng từ dữ liệu Entrade X (DNSE).")
            if (indices.isNotEmpty()) {
                appendLine("Chỉ số thị trường:")
                indices.forEach {
                    appendLine("- ${it.displayName}: ${String.format(Locale.US, "%,.2f", it.lastValue)} (${fmtPct(it.changePct)})")
                }
            }
            appendLine("Danh sách cổ phiếu (Mã | Giá | % | Điểm | RSI | MACD Hist | KL/TB20 | MA20 | Hỗ trợ | Kháng cự):")
            quotes.sortedByDescending { it.indicators.trendScore }.forEach { q ->
                val ind = q.indicators
                appendLine(
                    "- ${q.meta.symbol} (${q.meta.sector}) | ${fmtVnd(q.lastPrice)} | ${fmtPct(q.changePct)} | " +
                        "Điểm:${ind.trendScore} | RSI:${ind.rsi14?.let { String.format(Locale.US, "%.1f", it) } ?: "N/A"} | " +
                        "Hist:${ind.macdHistogram?.let { String.format(Locale.US, "%+.0f", it) } ?: "N/A"} | " +
                        "VolR:${ind.volumeRatio?.let { String.format(Locale.US, "%.2f", it) } ?: "N/A"} | " +
                        "MA20:${ind.ma20?.let { fmtVnd(it) } ?: "N/A"} | " +
                        "HT:${ind.support20?.let { fmtVnd(it) } ?: "N/A"} | " +
                        "KC:${ind.resistance20?.let { fmtVnd(it) } ?: "N/A"}"
                )
            }
            appendLine("Chỉ chọn đúng các mã có trong danh sách trên. Trả về JSON theo schema.")
        }

        val jsonString = runWithFallback(primaryScanModel, fallbackScanModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini trả về phản hồi rỗng khi quét thị trường.")
        }

        val json = JSONObject(jsonString)

        fun parseItems(key: String): List<AiMarketScanItem> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            val list = mutableListOf<AiMarketScanItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val sym = obj.optString("symbol").trim().uppercase()
                val quote = quoteMap[sym] ?: continue
                list.add(
                    AiMarketScanItem(
                        quote = quote,
                        score = obj.optInt("score", quote.indicators.trendScore).coerceIn(1, 100),
                        signalTag = obj.optString("signalTag", quote.indicators.recommendation.shortLabel),
                        thesis = obj.optString("thesis", "")
                    )
                )
            }
            return list
        }

        return AiMarketScanReport(
            marketMood = json.optString("marketMood", "Phân hóa • Chọn lọc cổ phiếu"),
            summary = json.optString("summary", ""),
            opportunities = parseItems("opportunities"),
            cautionTickers = parseItems("cautionTickers"),
            generatedAtMs = System.currentTimeMillis(),
            isPlaceholder = false
        )
    }

    override suspend fun streamAnswerQuestion(
        question: String,
        indices: List<IndexQuote>,
        quotes: List<StockQuote>,
        onChunk: (accumulatedText: String) -> Unit
    ): String {
        val contextSnapshot = buildString {
            appendLine("[Ngữ cảnh thị trường thực từ Entrade X]")
            if (indices.isNotEmpty()) {
                append("Chỉ số: ")
                appendLine(indices.joinToString(" | ") {
                    "${it.displayName} ${String.format(Locale.US, "%,.2f", it.lastValue)} (${fmtPct(it.changePct)})"
                })
            }
            val topQuotes = quotes.sortedByDescending { it.indicators.trendScore }.take(15)
            if (topQuotes.isNotEmpty()) {
                appendLine("Cổ phiếu tiêu biểu:")
                topQuotes.forEach { q ->
                    val ind = q.indicators
                    appendLine(
                        "${q.meta.symbol}: ${fmtVnd(q.lastPrice)} (${fmtPct(q.changePct)}), " +
                            "Điểm ${ind.trendScore}, RSI ${ind.rsi14?.let { String.format(Locale.US, "%.1f", it) } ?: "N/A"}, " +
                            "MA20 ${ind.ma20?.let { fmtVnd(it) } ?: "N/A"}, " +
                            "HT ${ind.support20?.let { fmtVnd(it) } ?: "N/A"}, " +
                            "KC ${ind.resistance20?.let { fmtVnd(it) } ?: "N/A"}, " +
                            "KN: ${ind.recommendation.label}"
                    )
                }
            }
            appendLine()
            appendLine("Câu hỏi của người dùng: $question")
        }

        val reply = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = chatHistory.toList())
            val buffer = StringBuilder()
            chat.sendMessageStream(contextSnapshot).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (reply.isBlank()) {
            throw IllegalStateException("Gemini trả về nội dung trống. Vui lòng thử lại.")
        }

        chatHistory.add(content("user") { text(question) })
        chatHistory.add(content("model") { text(reply) })
        // Keep history concise for fast subsequent turns
        if (chatHistory.size > 12) {
            chatHistory.removeAt(0)
            chatHistory.removeAt(0)
        }

        return reply
    }

    private fun fmtVnd(price: Double): String = String.format(Locale.US, "%,.0fđ", price)
    private fun fmtPct(pct: Double): String = String.format(Locale.US, "%+.2f%%", pct)
}
