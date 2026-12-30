package com.example.data.ai

import com.example.data.model.AiMarketScanReport
import com.example.data.model.AiStockReport
import com.example.data.model.IndexQuote
import com.example.data.model.StockQuote

interface AiAnalysisRepository {
    suspend fun analyzeStock(quote: StockQuote): AiStockReport

    suspend fun scanMarket(
        indices: List<IndexQuote>,
        quotes: List<StockQuote>
    ): AiMarketScanReport

    suspend fun streamAnswerQuestion(
        question: String,
        indices: List<IndexQuote>,
        quotes: List<StockQuote>,
        onChunk: (accumulatedText: String) -> Unit
    ): String
}
