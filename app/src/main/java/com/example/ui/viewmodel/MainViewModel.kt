package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiAnalysisRepository
import com.example.data.ai.FirebaseAiAnalysisRepository
import com.example.data.local.AppDatabase
import com.example.data.model.AiChatMessage
import com.example.data.model.AiMarketScanReport
import com.example.data.model.AiStockReport
import com.example.data.model.ChartTimeframe
import com.example.data.model.IndexQuote
import com.example.data.model.MarketFilter
import com.example.data.model.ScannerFilter
import com.example.data.model.StockCatalog
import com.example.data.model.StockQuote
import com.example.data.model.ThemeMode
import com.example.data.model.WatchlistItem
import com.example.data.remote.EntradeNetworkClient
import com.example.data.repository.DataResult
import com.example.data.repository.MarketRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "MainViewModel"

sealed interface MarketLoadState {
    data object Loading : MarketLoadState
    data class Ready(val warning: String? = null) : MarketLoadState
    data class Error(val message: String) : MarketLoadState
}

data class MainUiState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val marketLoadState: MarketLoadState = MarketLoadState.Loading,
    val indices: List<IndexQuote> = emptyList(),
    val stocks: List<StockQuote> = emptyList(),
    val lastSyncMs: Long? = null,
    val isRefreshing: Boolean = false,
    val searchQuery: String = "",
    val isSearchingRemote: Boolean = false,
    val searchFeedback: String? = null,
    val marketFilter: MarketFilter = MarketFilter.ALL,
    val scannerFilter: ScannerFilter = ScannerFilter.ALL,
    val isScanning: Boolean = false,
    val scanReport: AiMarketScanReport? = null,
    val scanError: String? = null,
    val detailSymbol: String? = null,
    val detailTimeframe: ChartTimeframe = ChartTimeframe.D1_6M,
    val detailLoading: Boolean = false,
    val detailQuote: StockQuote? = null,
    val detailError: String? = null,
    val detailReport: AiStockReport? = null,
    val detailReportLoading: Boolean = false,
    val detailReportError: String? = null,
    val detailReportSaved: Boolean = false,
    val chatMessages: List<AiChatMessage> = listOf(
        AiChatMessage(
            id = "welcome",
            isUser = false,
            text = "Xin chào! Mình là trợ lý phân tích Gemini AI của Entrade AI, kết nối dữ liệu thị trường thực từ Entrade X (DNSE). Bạn muốn phân tích xu hướng mã nào hoặc tìm cổ phiếu có điểm mua tiềm năng?",
            timestampMs = System.currentTimeMillis(),
            isPlaceholder = false
        )
    ),
    val isChatLoading: Boolean = false,
    val userNotice: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val marketRepo = MarketRepository(EntradeNetworkClient.apiService, db)
    private val aiRepo: AiAnalysisRepository = FirebaseAiAnalysisRepository()

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val watchlist: StateFlow<List<WatchlistItem>> = marketRepo.observeWatchlist()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedReports: StateFlow<List<AiStockReport>> = marketRepo.observeSavedReports()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            marketRepo.ensureDefaultWatchlistSeeded()
            refreshMarket()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun clearUserNotice() {
        _uiState.update { it.copy(userNotice = null) }
    }

    fun refreshMarket() {
        viewModelScope.launch {
            val hasExisting = _uiState.value.stocks.isNotEmpty()
            _uiState.update {
                it.copy(
                    marketLoadState = if (hasExisting) it.marketLoadState else MarketLoadState.Loading,
                    isRefreshing = true,
                    searchFeedback = null
                )
            }
            try {
                val watchedSymbols = watchlist.value.map { it.symbol }
                val catalogSymbols = StockCatalog.defaultStocks.map { it.symbol }
                val allSymbols = (watchedSymbols + catalogSymbols).distinct()

                val indexResult = marketRepo.fetchIndices()
                val stockResult = marketRepo.fetchMarketStocks(allSymbols)

                val newIndices = if (indexResult is DataResult.Success) indexResult.data else _uiState.value.indices
                val warning = listOfNotNull(
                    (indexResult as? DataResult.Success)?.warningMessage,
                    (stockResult as? DataResult.Success)?.warningMessage
                ).joinToString(" ").ifBlank { null }

                when (stockResult) {
                    is DataResult.Success -> {
                        _uiState.update {
                            it.copy(
                                indices = newIndices,
                                stocks = stockResult.data.sortedByDescending { q -> q.indicators.trendScore },
                                marketLoadState = MarketLoadState.Ready(warning = warning),
                                lastSyncMs = System.currentTimeMillis(),
                                isRefreshing = false
                            )
                        }
                    }
                    is DataResult.Error -> {
                        _uiState.update {
                            it.copy(
                                indices = newIndices,
                                marketLoadState = if (it.stocks.isEmpty()) {
                                    MarketLoadState.Error(stockResult.message)
                                } else {
                                    MarketLoadState.Ready(warning = stockResult.message)
                                },
                                isRefreshing = false
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to refresh Entrade X market data", e)
                _uiState.update {
                    it.copy(
                        marketLoadState = if (it.stocks.isEmpty()) {
                            MarketLoadState.Error("Lỗi tải dữ liệu Entrade X: ${e.localizedMessage ?: "Không xác định"}")
                        } else {
                            MarketLoadState.Ready(warning = "Không thể làm mới dữ liệu lúc này.")
                        },
                        isRefreshing = false
                    )
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query, searchFeedback = null) }
    }

    fun setMarketFilter(filter: MarketFilter) {
        _uiState.update { it.copy(marketFilter = filter) }
    }

    fun setScannerFilter(filter: ScannerFilter) {
        _uiState.update { it.copy(scannerFilter = filter) }
    }

    fun fetchCustomSymbolAndAdd(rawSymbol: String, onSuccessNavigate: ((String) -> Unit)? = null) {
        val clean = rawSymbol.trim().uppercase().filter { it.isLetterOrDigit() }
        if (clean.length < 3 || clean.length > 5) {
            _uiState.update { it.copy(searchFeedback = "Mã cổ phiếu hợp lệ gồm 3–5 ký tự (VD: FPT, SSI, VND).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingRemote = true, searchFeedback = null) }
            try {
                when (val result = marketRepo.fetchStockDetail(clean, ChartTimeframe.D1_6M)) {
                    is DataResult.Success -> {
                        val updatedList = (_uiState.value.stocks.filterNot { it.meta.symbol == clean } + result.data)
                            .sortedByDescending { it.indicators.trendScore }
                        _uiState.update {
                            it.copy(
                                stocks = updatedList,
                                isSearchingRemote = false,
                                searchFeedback = "Đã tải mã $clean từ Entrade X."
                            )
                        }
                        onSuccessNavigate?.invoke(clean)
                    }
                    is DataResult.Error -> {
                        _uiState.update {
                            it.copy(
                                isSearchingRemote = false,
                                searchFeedback = result.message
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to fetch custom symbol $clean", e)
                _uiState.update {
                    it.copy(
                        isSearchingRemote = false,
                        searchFeedback = "Không tải được mã $clean: ${e.localizedMessage ?: "Lỗi mạng"}"
                    )
                }
            }
        }
    }

    fun runMarketScan() {
        val currentStocks = _uiState.value.stocks
        if (currentStocks.isEmpty()) {
            _uiState.update { it.copy(scanError = "Chưa có dữ liệu thị trường để quét. Hãy làm mới tab Thị trường.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, scanError = null) }
            try {
                val report = aiRepo.scanMarket(_uiState.value.indices, currentStocks)
                _uiState.update { it.copy(isScanning = false, scanReport = report) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Market scan timed out", e)
                _uiState.update {
                    it.copy(isScanning = false, scanError = "Phân tích Gemini AI quá thời gian chờ. Vui lòng thử lại.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Market scan failed", e)
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanError = "Lỗi Gemini AI: ${e.localizedMessage ?: "Không xác định"}"
                    )
                }
            }
        }
    }

    fun openStockDetail(symbol: String) {
        val clean = symbol.trim().uppercase()
        val existing = _uiState.value.stocks.firstOrNull { it.meta.symbol == clean }
        _uiState.update {
            it.copy(
                detailSymbol = clean,
                detailTimeframe = ChartTimeframe.D1_6M,
                detailQuote = existing,
                detailError = null,
                detailReport = null,
                detailReportError = null,
                detailReportSaved = false
            )
        }
        loadStockDetail(clean, ChartTimeframe.D1_6M)
    }

    fun selectDetailTimeframe(timeframe: ChartTimeframe) {
        val symbol = _uiState.value.detailSymbol ?: return
        _uiState.update { it.copy(detailTimeframe = timeframe) }
        loadStockDetail(symbol, timeframe)
    }

    private fun loadStockDetail(symbol: String, timeframe: ChartTimeframe) {
        viewModelScope.launch {
            _uiState.update { it.copy(detailLoading = true, detailError = null) }
            try {
                when (val result = marketRepo.fetchStockDetail(symbol, timeframe)) {
                    is DataResult.Success -> {
                        _uiState.update {
                            it.copy(
                                detailLoading = false,
                                detailQuote = result.data,
                                detailError = result.warningMessage
                            )
                        }
                    }
                    is DataResult.Error -> {
                        _uiState.update {
                            it.copy(
                                detailLoading = false,
                                detailError = result.message
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load stock detail for $symbol", e)
                _uiState.update {
                    it.copy(
                        detailLoading = false,
                        detailError = e.localizedMessage ?: "Không thể tải biểu đồ chi tiết."
                    )
                }
            }
        }
    }

    fun generateDetailAiReport() {
        val quote = _uiState.value.detailQuote ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    detailReportLoading = true,
                    detailReportError = null,
                    detailReportSaved = false
                )
            }
            try {
                val report = aiRepo.analyzeStock(quote)
                _uiState.update { it.copy(detailReport = report, detailReportLoading = false) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Stock AI report timed out for ${quote.meta.symbol}", e)
                _uiState.update {
                    it.copy(
                        detailReportLoading = false,
                        detailReportError = "Gemini AI phản hồi quá thời gian chờ. Vui lòng thử lại."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Stock AI report failed for ${quote.meta.symbol}", e)
                _uiState.update {
                    it.copy(
                        detailReportLoading = false,
                        detailReportError = "Lỗi phân tích Gemini AI: ${e.localizedMessage ?: "Không xác định"}"
                    )
                }
            }
        }
    }

    fun saveCurrentDetailReport() {
        val report = _uiState.value.detailReport ?: return
        viewModelScope.launch {
            marketRepo.saveReport(report)
            _uiState.update {
                it.copy(
                    detailReportSaved = true,
                    userNotice = "Đã lưu báo cáo phân tích ${report.symbol} vào mục Theo dõi."
                )
            }
        }
    }

    fun deleteSavedReport(id: Long) {
        viewModelScope.launch {
            marketRepo.deleteReport(id)
        }
    }

    fun toggleWatchlist(symbol: String) {
        val clean = symbol.trim().uppercase()
        viewModelScope.launch {
            val exists = watchlist.value.any { it.symbol == clean }
            if (exists) {
                marketRepo.removeFromWatchlist(clean)
                _uiState.update { it.copy(userNotice = "Đã bỏ $clean khỏi danh sách theo dõi.") }
            } else {
                marketRepo.addToWatchlist(clean)
                _uiState.update { it.copy(userNotice = "Đã thêm $clean vào danh sách theo dõi.") }
            }
        }
    }

    fun saveWatchlistSymbolAndAlerts(
        symbol: String,
        targetBuy: Double?,
        targetSell: Double?,
        note: String = ""
    ) {
        val clean = symbol.trim().uppercase()
        viewModelScope.launch {
            marketRepo.addToWatchlist(clean, targetBuy, targetSell, note)
            if (_uiState.value.stocks.none { it.meta.symbol == clean }) {
                fetchCustomSymbolAndAdd(clean)
            }
            _uiState.update { it.copy(userNotice = "Đã cập nhật cảnh báo giá cho $clean.") }
        }
    }

    fun removeFromWatchlist(symbol: String) {
        viewModelScope.launch {
            marketRepo.removeFromWatchlist(symbol)
            _uiState.update { it.copy(userNotice = "Đã xóa ${symbol.uppercase()} khỏi theo dõi.") }
        }
    }

    fun sendChatMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _uiState.value.isChatLoading) return

        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = text,
            timestampMs = System.currentTimeMillis()
        )
        val streamingId = UUID.randomUUID().toString()
        _uiState.update {
            it.copy(chatMessages = it.chatMessages + userMsg, isChatLoading = true)
        }

        viewModelScope.launch {
            var insertedStreamBubble = false
            try {
                val finalReply = aiRepo.streamAnswerQuestion(
                    question = text,
                    indices = _uiState.value.indices,
                    quotes = _uiState.value.stocks
                ) { accumulated ->
                    _uiState.update { state ->
                        val updatedList = if (!insertedStreamBubble) {
                            insertedStreamBubble = true
                            state.chatMessages + AiChatMessage(
                                id = streamingId,
                                isUser = false,
                                text = accumulated,
                                timestampMs = System.currentTimeMillis(),
                                isPlaceholder = false
                            )
                        } else {
                            state.chatMessages.map { msg ->
                                if (msg.id == streamingId) msg.copy(text = accumulated) else msg
                            }
                        }
                        state.copy(chatMessages = updatedList, isChatLoading = false)
                    }
                }
                if (!insertedStreamBubble) {
                    _uiState.update {
                        it.copy(
                            chatMessages = it.chatMessages + AiChatMessage(
                                id = streamingId,
                                isUser = false,
                                text = finalReply,
                                timestampMs = System.currentTimeMillis(),
                                isPlaceholder = false
                            ),
                            isChatLoading = false
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat request timed out", e)
                appendChatError(streamingId, insertedStreamBubble, "Gemini AI phản hồi quá thời gian chờ. Vui lòng thử lại.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat request failed", e)
                appendChatError(streamingId, insertedStreamBubble, "Lỗi kết nối Gemini AI: ${e.localizedMessage ?: "Không xác định"}")
            }
        }
    }

    private fun appendChatError(streamingId: String, alreadyInserted: Boolean, message: String) {
        _uiState.update { state ->
            val list = if (alreadyInserted) {
                state.chatMessages.map { if (it.id == streamingId) it.copy(text = message) else it }
            } else {
                state.chatMessages + AiChatMessage(
                    id = streamingId,
                    isUser = false,
                    text = message,
                    timestampMs = System.currentTimeMillis(),
                    isPlaceholder = false
                )
            }
            state.copy(chatMessages = list, isChatLoading = false)
        }
    }
}
