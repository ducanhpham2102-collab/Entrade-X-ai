package com.example.data.model

data class OhlcCandle(
    val timestampSec: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
)

enum class TrendSignal(val label: String, val scoreRange: String) {
    STRONG_UP("Tăng mạnh", "75–100"),
    UP("Xu hướng tăng", "60–74"),
    NEUTRAL("Đi ngang", "40–59"),
    DOWN("Xu hướng giảm", "25–39"),
    STRONG_DOWN("Giảm mạnh", "0–24")
}

enum class ActionRecommendation(val label: String, val shortLabel: String) {
    BUY_ZONE("CANH MUA", "MUA"),
    ACCUMULATE("MUA THĂM DÒ", "THĂM DÒ"),
    HOLD_WATCH("THEO DÕI", "GIỮ"),
    TAKE_PROFIT("CANH CHỐT LỜI", "CHỐT LỜI"),
    AVOID_SELL("HẠ TỶ TRỌNG", "BÁN")
}

enum class ChartTimeframe(val label: String, val resolution: String, val lookbackDays: Int) {
    M15("15P", "15", 5),
    H1("1H", "1H", 25),
    D1_3M("3T", "1D", 100),
    D1_6M("6T", "1D", 190),
    D1_1Y("1N", "1D", 365)
}

enum class MarketFilter(val label: String) {
    ALL("Tất cả"),
    VN30("VN30"),
    UPTREND("Xu hướng tăng"),
    OVERSOLD("Quá bán (RSI<35)"),
    OVERBOUGHT("Quá mua (RSI>70)")
}

enum class ScannerFilter(val label: String) {
    ALL("Tất cả"),
    BUY("Điểm mua"),
    UPTREND("Xu hướng tăng"),
    SELL("Canh bán")
}

enum class ThemeMode(val label: String) {
    DARK("Tối"),
    LIGHT("Sáng"),
    SYSTEM("Hệ thống")
}

data class TechnicalIndicators(
    val ma20: Double?,
    val ma50: Double?,
    val rsi14: Double?,
    val macdLine: Double?,
    val macdSignal: Double?,
    val macdHistogram: Double?,
    val bbUpper: Double?,
    val bbMiddle: Double?,
    val bbLower: Double?,
    val atr14: Double?,
    val volumeRatio: Double?,
    val support20: Double?,
    val resistance20: Double?,
    val trendScore: Int,
    val trendSignal: TrendSignal,
    val recommendation: ActionRecommendation,
    val suggestedEntryLow: Double,
    val suggestedEntryHigh: Double,
    val targetPrice1: Double,
    val targetPrice2: Double,
    val stopLossPrice: Double,
    val potentialUpsidePct: Double,
    val riskDownsidePct: Double,
    val reasoningBullets: List<String>
)

data class StockMeta(
    val symbol: String,
    val companyName: String,
    val sector: String,
    val exchange: String,
    val isVn30: Boolean
)

data class StockQuote(
    val meta: StockMeta,
    val lastPrice: Double,       // VND (e.g., 134500.0 or 32.5 -> normalized to VND x1000)
    val prevClose: Double,
    val change: Double,
    val changePct: Double,
    val open: Double,
    val high: Double,
    val low: Double,
    val volume: Double,
    val updatedAtSec: Long,
    val candles: List<OhlcCandle>,
    val indicators: TechnicalIndicators,
    val isCached: Boolean = false
)

data class IndexQuote(
    val symbol: String,
    val displayName: String,
    val lastValue: Double,
    val prevClose: Double,
    val change: Double,
    val changePct: Double,
    val sparkline: List<Double>,
    val updatedAtSec: Long
)

data class AiStockReport(
    val id: Long = 0L,
    val symbol: String,
    val companyName: String,
    val headline: String,
    val recommendation: ActionRecommendation,
    val confidenceScore: Int,
    val summary: String,
    val timingAdvice: String,
    val riskLevel: String,
    val entryRange: String,
    val takeProfitRange: String,
    val stopLoss: String,
    val keyFactors: List<String>,
    val cautionNote: String,
    val generatedAtMs: Long,
    val isPlaceholder: Boolean = true
)

data class AiMarketScanItem(
    val quote: StockQuote,
    val score: Int,
    val signalTag: String,
    val thesis: String
)

data class AiMarketScanReport(
    val marketMood: String,
    val summary: String,
    val opportunities: List<AiMarketScanItem>,
    val cautionTickers: List<AiMarketScanItem>,
    val generatedAtMs: Long,
    val isPlaceholder: Boolean = true
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long,
    val isPlaceholder: Boolean = false
)

data class WatchlistItem(
    val symbol: String,
    val targetBuyPrice: Double? = null,
    val targetSellPrice: Double? = null,
    val note: String = "",
    val addedAtMs: Long = System.currentTimeMillis()
)

object StockCatalog {
    val indices = listOf(
        "VNINDEX" to "VN-Index",
        "VN30" to "VN30",
        "HNX" to "HNX-Index",
        "UPCOM" to "UPCoM"
    )

    val defaultStocks: List<StockMeta> = listOf(
        StockMeta("FPT", "CTCP FPT", "Công nghệ", "HOSE", true),
        StockMeta("VCB", "Vietcombank", "Ngân hàng", "HOSE", true),
        StockMeta("HPG", "Hòa Phát", "Thép & Vật liệu", "HOSE", true),
        StockMeta("SSI", "Chứng khoán SSI", "Chứng khoán", "HOSE", true),
        StockMeta("MBB", "MB Bank", "Ngân hàng", "HOSE", true),
        StockMeta("TCB", "Techcombank", "Ngân hàng", "HOSE", true),
        StockMeta("MWG", "Thế Giới Di Động", "Bán lẻ", "HOSE", true),
        StockMeta("VNM", "Vinamilk", "Tiêu dùng", "HOSE", true),
        StockMeta("ACB", "ACB Bank", "Ngân hàng", "HOSE", true),
        StockMeta("CTG", "VietinBank", "Ngân hàng", "HOSE", true),
        StockMeta("BID", "BIDV", "Ngân hàng", "HOSE", true),
        StockMeta("STB", "Sacombank", "Ngân hàng", "HOSE", true),
        StockMeta("GAS", "PV GAS", "Dầu khí", "HOSE", true),
        StockMeta("VHM", "Vinhomes", "Bất động sản", "HOSE", true),
        StockMeta("VIC", "Vingroup", "Bất động sản", "HOSE", true),
        StockMeta("VND", "VNDirect", "Chứng khoán", "HOSE", false),
        StockMeta("DGC", "Hóa chất Đức Giang", "Hóa chất", "HOSE", false),
        StockMeta("PNJ", "Vàng bạc Phú Nhuận", "Bán lẻ", "HOSE", false),
        StockMeta("REE", "Cơ điện lạnh REE", "Năng lượng", "HOSE", false),
        StockMeta("PVD", "PV Drilling", "Dầu khí", "HOSE", false)
    )

    val defaultWatchlist = listOf("FPT", "SSI", "HPG", "VCB", "MBB", "MWG")

    fun metaFor(symbol: String): StockMeta {
        val clean = symbol.trim().uppercase()
        return defaultStocks.firstOrNull { it.symbol == clean }
            ?: StockMeta(clean, "Cổ phiếu $clean", "Khác", "HOSE", false)
    }
}
