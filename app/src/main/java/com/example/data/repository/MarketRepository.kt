package com.example.data.repository

import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.CachedCandleEntity
import com.example.data.local.SavedReportEntity
import com.example.data.local.WatchlistEntity
import com.example.data.model.ActionRecommendation
import com.example.data.model.AiStockReport
import com.example.data.model.ChartTimeframe
import com.example.data.model.IndexQuote
import com.example.data.model.OhlcCandle
import com.example.data.model.StockCatalog
import com.example.data.model.StockQuote
import com.example.data.model.WatchlistItem
import com.example.data.remote.EntradeApiService
import com.example.data.remote.EntradeOhlcResponse
import com.example.domain.TechnicalAnalyzer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private const val TAG = "MarketRepository"

sealed interface DataResult<out T> {
    data class Success<T>(val data: T, val isFromCache: Boolean = false, val warningMessage: String? = null) : DataResult<T>
    data class Error(val message: String) : DataResult<Nothing>
}

class MarketRepository(
    private val api: EntradeApiService,
    private val db: AppDatabase
) {
    private val watchlistDao = db.watchlistDao()
    private val cacheDao = db.candleCacheDao()
    private val reportDao = db.savedReportDao()

    fun observeWatchlist(): Flow<List<WatchlistItem>> =
        watchlistDao.observeAll().map { entities ->
            entities.map {
                WatchlistItem(
                    symbol = it.symbol,
                    targetBuyPrice = it.targetBuyPrice,
                    targetSellPrice = it.targetSellPrice,
                    note = it.note,
                    addedAtMs = it.addedAtMs
                )
            }
        }

    fun observeSavedReports(): Flow<List<AiStockReport>> =
        reportDao.observeAll().map { entities ->
            entities.map { entity ->
                val rec = runCatching { ActionRecommendation.valueOf(entity.recommendationName) }
                    .getOrDefault(ActionRecommendation.HOLD_WATCH)
                AiStockReport(
                    id = entity.id,
                    symbol = entity.symbol,
                    companyName = entity.companyName,
                    headline = entity.headline,
                    recommendation = rec,
                    confidenceScore = entity.confidenceScore,
                    summary = entity.summary,
                    timingAdvice = entity.timingAdvice,
                    riskLevel = entity.riskLevel,
                    entryRange = entity.entryRange,
                    takeProfitRange = entity.takeProfitRange,
                    stopLoss = entity.stopLoss,
                    keyFactors = entity.keyFactorsJoined.split("||").filter { it.isNotBlank() },
                    cautionNote = entity.cautionNote,
                    generatedAtMs = entity.generatedAtMs,
                    isPlaceholder = entity.isPlaceholder
                )
            }
        }

    suspend fun ensureDefaultWatchlistSeeded() = withContext(Dispatchers.IO) {
        val existing = watchlistDao.getAll()
        if (existing.isEmpty()) {
            val now = System.currentTimeMillis()
            val defaults = StockCatalog.defaultWatchlist.mapIndexed { idx, symbol ->
                WatchlistEntity(symbol = symbol, addedAtMs = now - idx * 1000L)
            }
            watchlistDao.insertAllIgnore(defaults)
        }
    }

    suspend fun addToWatchlist(symbol: String, targetBuy: Double? = null, targetSell: Double? = null, note: String = "") =
        withContext(Dispatchers.IO) {
            val clean = symbol.trim().uppercase()
            if (clean.isNotEmpty()) {
                watchlistDao.upsert(
                    WatchlistEntity(
                        symbol = clean,
                        targetBuyPrice = targetBuy,
                        targetSellPrice = targetSell,
                        note = note,
                        addedAtMs = System.currentTimeMillis()
                    )
                )
            }
        }

    suspend fun removeFromWatchlist(symbol: String) = withContext(Dispatchers.IO) {
        watchlistDao.deleteBySymbol(symbol.trim().uppercase())
    }

    suspend fun saveReport(report: AiStockReport): Long = withContext(Dispatchers.IO) {
        reportDao.insert(
            SavedReportEntity(
                symbol = report.symbol,
                companyName = report.companyName,
                headline = report.headline,
                recommendationName = report.recommendation.name,
                confidenceScore = report.confidenceScore,
                summary = report.summary,
                timingAdvice = report.timingAdvice,
                riskLevel = report.riskLevel,
                entryRange = report.entryRange,
                takeProfitRange = report.takeProfitRange,
                stopLoss = report.stopLoss,
                keyFactorsJoined = report.keyFactors.joinToString("||"),
                cautionNote = report.cautionNote,
                generatedAtMs = report.generatedAtMs,
                isPlaceholder = report.isPlaceholder
            )
        )
    }

    suspend fun deleteReport(id: Long) = withContext(Dispatchers.IO) {
        reportDao.deleteById(id)
    }

    suspend fun fetchIndices(): DataResult<List<IndexQuote>> = withContext(Dispatchers.IO) {
        val toSec = System.currentTimeMillis() / 1000L
        val fromSec = toSec - 90L * 86_400L
        val quotes = mutableListOf<IndexQuote>()
        var cacheFallbackCount = 0

        coroutineScope {
            val deferred = StockCatalog.indices.map { (symbol, label) ->
                async {
                    fetchIndexSingle(symbol, label, fromSec, toSec)
                }
            }
            deferred.awaitAll().forEach { (quote, fromCache) ->
                if (quote != null) {
                    quotes.add(quote)
                    if (fromCache) cacheFallbackCount++
                }
            }
        }

        if (quotes.isEmpty()) {
            DataResult.Error("Không thể kết nối máy chủ dữ liệu chỉ số Entrade X (DNSE). Vui lòng kiểm tra mạng.")
        } else {
            val warning = if (cacheFallbackCount > 0) {
                "Đang hiển thị dữ liệu chỉ số đã lưu gần nhất ($cacheFallbackCount/${quotes.size})."
            } else null
            DataResult.Success(quotes, isFromCache = cacheFallbackCount == quotes.size, warningMessage = warning)
        }
    }

    suspend fun fetchMarketStocks(symbols: List<String>): DataResult<List<StockQuote>> = withContext(Dispatchers.IO) {
        val cleanSymbols = symbols.map { it.trim().uppercase() }.distinct().filter { it.isNotEmpty() }
        val results = mutableListOf<StockQuote>()
        var cacheCount = 0

        // Fetch in small parallel batches to stay respectful of Entrade X rate limits
        for (batch in cleanSymbols.chunked(5)) {
            coroutineScope {
                val deferred = batch.map { symbol ->
                    async {
                        fetchStockInternal(symbol, ChartTimeframe.D1_6M)
                    }
                }
                deferred.awaitAll().forEach { quote ->
                    if (quote != null) {
                        results.add(quote)
                        if (quote.isCached) cacheCount++
                    }
                }
            }
        }

        if (results.isEmpty()) {
            DataResult.Error("Không tải được dữ liệu cổ phiếu từ Entrade X (DNSE). Kiểm tra kết nối internet rồi bấm Thử lại.")
        } else {
            val warning = if (cacheCount > 0) {
                "Một số mã ($cacheCount/${results.size}) đang dùng dữ liệu bộ nhớ đệm gần nhất."
            } else null
            DataResult.Success(
                data = results,
                isFromCache = cacheCount == results.size,
                warningMessage = warning
            )
        }
    }

    suspend fun fetchStockDetail(symbol: String, timeframe: ChartTimeframe): DataResult<StockQuote> =
        withContext(Dispatchers.IO) {
            val clean = symbol.trim().uppercase()
            val quote = fetchStockInternal(clean, timeframe)
            if (quote != null) {
                val warning = if (quote.isCached) "Đang hiển thị dữ liệu nến đã lưu gần nhất từ bộ nhớ máy." else null
                DataResult.Success(quote, isFromCache = quote.isCached, warningMessage = warning)
            } else {
                DataResult.Error("Không tìm thấy dữ liệu mã $clean trên Entrade X (DNSE). Hãy kiểm tra lại mã cổ phiếu.")
            }
        }

    private suspend fun fetchIndexSingle(
        symbol: String,
        displayName: String,
        fromSec: Long,
        toSec: Long
    ): Pair<IndexQuote?, Boolean> {
        val cacheKey = "INDEX_${symbol}_1D"
        return try {
            val response = api.getIndexOhlcs(
                fromSec = fromSec,
                toSec = toSec,
                symbol = symbol,
                resolution = "1D"
            )
            val candles = parseCandles(response, isStock = false)
            if (candles.isNotEmpty()) {
                saveCache(cacheKey, symbol, isIndex = true, resolution = "1D", candles = candles)
                toIndexQuote(symbol, displayName, candles) to false
            } else {
                loadCacheCandles(cacheKey)?.let { toIndexQuote(symbol, displayName, it) to true } ?: (null to false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Index fetch failed for $symbol: ${e.message}")
            loadCacheCandles(cacheKey)?.let { toIndexQuote(symbol, displayName, it) to true } ?: (null to false)
        }
    }

    private suspend fun fetchStockInternal(symbol: String, timeframe: ChartTimeframe): StockQuote? {
        val toSec = System.currentTimeMillis() / 1000L
        val fromSec = toSec - timeframe.lookbackDays.toLong() * 86_400L
        val cacheKey = "STOCK_${symbol}_${timeframe.resolution}"

        return try {
            val response = api.getStockOhlcs(
                fromSec = fromSec,
                toSec = toSec,
                symbol = symbol,
                resolution = timeframe.resolution
            )
            val candles = parseCandles(response, isStock = true)
            if (candles.isNotEmpty()) {
                saveCache(cacheKey, symbol, isIndex = false, resolution = timeframe.resolution, candles = candles)
                toStockQuote(symbol, candles, isCached = false)
            } else {
                loadCacheCandles(cacheKey)?.let { toStockQuote(symbol, it, isCached = true) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Stock fetch failed for $symbol (${timeframe.resolution}): ${e.message}")
            loadCacheCandles(cacheKey)?.let { toStockQuote(symbol, it, isCached = true) }
        }
    }

    private fun parseCandles(response: EntradeOhlcResponse, isStock: Boolean): List<OhlcCandle> {
        val ts = response.t ?: return emptyList()
        val os = response.o ?: return emptyList()
        val hs = response.h ?: return emptyList()
        val ls = response.l ?: return emptyList()
        val cs = response.c ?: return emptyList()
        val vs = response.v ?: emptyList()

        val count = listOf(ts.size, os.size, hs.size, ls.size, cs.size).minOrNull() ?: 0
        if (count == 0) return emptyList()

        // Entrade X chart-api returns Vietnamese stock prices in thousands of VND (e.g., 32.5 -> 32,500 đ)
        // Guard safely in case an endpoint returns raw VND (> 1000)
        val result = ArrayList<OhlcCandle>(count)
        for (i in 0 until count) {
            val rawC = cs[i]
            val factor = if (isStock && rawC < 1000.0) 1000.0 else 1.0
            val vol = if (i < vs.size) vs[i] else 0.0
            result.add(
                OhlcCandle(
                    timestampSec = ts[i],
                    open = os[i] * factor,
                    high = hs[i] * factor,
                    low = ls[i] * factor,
                    close = rawC * factor,
                    volume = vol
                )
            )
        }
        return result.sortedBy { it.timestampSec }
    }

    private fun toStockQuote(symbol: String, candles: List<OhlcCandle>, isCached: Boolean): StockQuote {
        val last = candles.last()
        val prev = if (candles.size >= 2) candles[candles.size - 2] else last
        val change = last.close - prev.close
        val changePct = if (prev.close > 0.0) (change / prev.close) * 100.0 else 0.0
        val indicators = TechnicalAnalyzer.analyze(candles)
        return StockQuote(
            meta = StockCatalog.metaFor(symbol),
            lastPrice = last.close,
            prevClose = prev.close,
            change = change,
            changePct = changePct,
            open = last.open,
            high = last.high,
            low = last.low,
            volume = last.volume,
            updatedAtSec = last.timestampSec,
            candles = candles,
            indicators = indicators,
            isCached = isCached
        )
    }

    private fun toIndexQuote(symbol: String, displayName: String, candles: List<OhlcCandle>): IndexQuote {
        val last = candles.last()
        val prev = if (candles.size >= 2) candles[candles.size - 2] else last
        val change = last.close - prev.close
        val changePct = if (prev.close > 0.0) (change / prev.close) * 100.0 else 0.0
        return IndexQuote(
            symbol = symbol,
            displayName = displayName,
            lastValue = last.close,
            prevClose = prev.close,
            change = change,
            changePct = changePct,
            sparkline = candles.takeLast(25).map { it.close },
            updatedAtSec = last.timestampSec
        )
    }

    private suspend fun saveCache(
        cacheKey: String,
        symbol: String,
        isIndex: Boolean,
        resolution: String,
        candles: List<OhlcCandle>
    ) {
        val csv = candles.takeLast(260).joinToString("\n") {
            "${it.timestampSec},${it.open},${it.high},${it.low},${it.close},${it.volume}"
        }
        cacheDao.upsert(
            CachedCandleEntity(
                cacheKey = cacheKey,
                symbol = symbol,
                isIndex = isIndex,
                resolution = resolution,
                payloadCsv = csv,
                savedAtMs = System.currentTimeMillis()
            )
        )
    }

    private suspend fun loadCacheCandles(cacheKey: String): List<OhlcCandle>? {
        val entity = cacheDao.get(cacheKey) ?: return null
        val rows = entity.payloadCsv.lines().mapNotNull { line ->
            val parts = line.split(",")
            if (parts.size < 6) return@mapNotNull null
            val t = parts[0].toLongOrNull() ?: return@mapNotNull null
            val o = parts[1].toDoubleOrNull() ?: return@mapNotNull null
            val h = parts[2].toDoubleOrNull() ?: return@mapNotNull null
            val l = parts[3].toDoubleOrNull() ?: return@mapNotNull null
            val c = parts[4].toDoubleOrNull() ?: return@mapNotNull null
            val v = parts[5].toDoubleOrNull() ?: return@mapNotNull null
            OhlcCandle(t, o, h, l, c, v)
        }
        return rows.takeIf { it.isNotEmpty() }
    }
}
