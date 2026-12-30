package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ChartTimeframe
import com.example.data.model.WatchlistItem
import com.example.ui.components.AiPlaceholderNoticeBanner
import com.example.ui.components.ConfidenceRingGauge
import com.example.ui.components.FinancialDisclaimerCard
import com.example.ui.components.InteractiveStockChart
import com.example.ui.components.MetricTile
import com.example.ui.components.PriceFormatter
import com.example.ui.components.SignalBadge
import com.example.ui.components.changeColors
import com.example.ui.components.recommendationColors
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.NumericTextStyle
import com.example.ui.viewmodel.MainUiState
import java.util.Locale

@Composable
fun DetailScreen(
    uiState: MainUiState,
    watchlistItem: WatchlistItem?,
    onBack: () -> Unit,
    onSelectTimeframe: (ChartTimeframe) -> Unit,
    onGenerateAiReport: () -> Unit,
    onSaveReport: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onUpdateAlert: (symbol: String, buy: Double?, sell: Double?, note: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val mc = LocalMarketColors.current
    val quote = uiState.detailQuote
    val symbol = uiState.detailSymbol.orEmpty()

    var showCandles by remember { mutableStateOf(true) }
    var showMa by remember { mutableStateOf(true) }
    var showAlertDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            item(key = "top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = symbol,
                                style = NumericTextStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = quote?.let { "${it.meta.companyName} • ${it.meta.exchange}" } ?: "Đang tải từ Entrade X...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showAlertDialog = true },
                            modifier = Modifier.testTag("detail_alert_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = stringResource(R.string.action_set_alert),
                                tint = if (watchlistItem?.targetBuyPrice != null || watchlistItem?.targetSellPrice != null) {
                                    mc.aiAccent
                                } else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onToggleWatchlist,
                            modifier = Modifier.testTag("detail_watchlist_toggle")
                        ) {
                            Icon(
                                imageVector = if (watchlistItem != null) Icons.Outlined.BookmarkAdded else Icons.Outlined.BookmarkAdd,
                                contentDescription = if (watchlistItem != null) {
                                    stringResource(R.string.action_remove_watchlist)
                                } else stringResource(R.string.action_add_watchlist),
                                tint = if (watchlistItem != null) mc.up else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (quote == null) {
                item(key = "detail_loading_or_err") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (uiState.detailLoading) {
                            CircularProgressIndicator(color = mc.aiAccent)
                        } else {
                            Text(
                                text = uiState.detailError ?: "Không có dữ liệu mã $symbol.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = mc.down
                            )
                        }
                    }
                }
            } else {
                val ind = quote.indicators

                // Price Header Card
                item(key = "price_header") {
                    val (pctFg, pctBg) = changeColors(quote.changePct)
                    val (recFg, _) = recommendationColors(ind.recommendation)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, mc.border.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = PriceFormatter.formatVnd(quote.lastPrice),
                                    style = NumericTextStyle.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
                                    color = pctFg
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${PriceFormatter.formatSignedChange(quote.change)} (${PriceFormatter.formatSignedPct(quote.changePct)})",
                                        style = NumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                        color = pctFg,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(pctBg)
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    SignalBadge(recommendation = ind.recommendation)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "KL: ${PriceFormatter.formatVolume(quote.volume)} • ${ind.trendSignal.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                ConfidenceRingGauge(score = ind.trendScore, color = recFg, size = 60.dp)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Điểm xu hướng",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Timeframe & Chart Mode Controls
                item(key = "chart_controls") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChartTimeframe.entries.forEach { tf ->
                            FilterChip(
                                selected = uiState.detailTimeframe == tf,
                                onClick = { onSelectTimeframe(tf) },
                                label = { Text(tf.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = mc.aiContainer,
                                    selectedLabelColor = mc.aiAccent
                                ),
                                modifier = Modifier.testTag("timeframe_${tf.name.lowercase()}")
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        FilterChip(
                            selected = showCandles,
                            onClick = { showCandles = !showCandles },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (showCandles) Icons.Rounded.CandlestickChart else Icons.Rounded.ShowChart,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(if (showCandles) "Nến" else "Đường", style = MaterialTheme.typography.labelMedium) }
                        )
                        FilterChip(
                            selected = showMa,
                            onClick = { showMa = !showMa },
                            label = { Text("MA20/50", style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                // Chart
                item(key = "chart") {
                    Box {
                        InteractiveStockChart(
                            candles = quote.candles,
                            showCandlesticks = showCandles,
                            showMovingAverages = showMa
                        )
                        if (uiState.detailLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(28.dp),
                                color = mc.aiAccent,
                                strokeWidth = 2.5.dp
                            )
                        }
                    }
                }

                if (!uiState.detailError.isNullOrBlank()) {
                    item(key = "detail_warn") {
                        Text(
                            text = uiState.detailError,
                            style = MaterialTheme.typography.bodySmall,
                            color = mc.reference
                        )
                    }
                }

                // Technical Indicators Grid
                item(key = "indicators_title") {
                    Text(
                        text = "Chỉ báo kỹ thuật thực (Entrade X)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                item(key = "indicators_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricTile(
                                label = "RSI (14)",
                                value = ind.rsi14?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                                accentColor = when {
                                    (ind.rsi14 ?: 50.0) > 70 -> mc.down
                                    (ind.rsi14 ?: 50.0) < 35 -> mc.up
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                subtitle = when {
                                    (ind.rsi14 ?: 50.0) > 70 -> "Quá mua"
                                    (ind.rsi14 ?: 50.0) < 35 -> "Quá bán"
                                    else -> "Trung tính"
                                },
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "MACD (12,26,9)",
                                value = ind.macdHistogram?.let { String.format(Locale.US, "%+.0f", it) } ?: "--",
                                accentColor = if ((ind.macdHistogram ?: 0.0) >= 0) mc.up else mc.down,
                                subtitle = if ((ind.macdHistogram ?: 0.0) >= 0) "Động lượng tăng" else "Động lượng giảm",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricTile(
                                label = "MA20 / MA50",
                                value = "${ind.ma20?.let { PriceFormatter.shortPrice(it) } ?: "--"} / ${ind.ma50?.let { PriceFormatter.shortPrice(it) } ?: "--"}",
                                accentColor = mc.ma20Line,
                                subtitle = if (ind.ma20 != null && quote.lastPrice >= ind.ma20) "Giá trên MA20" else "Giá dưới MA20",
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "KL / TB 20 phiên",
                                value = ind.volumeRatio?.let { String.format(Locale.US, "x%.2f", it) } ?: "--",
                                accentColor = if ((ind.volumeRatio ?: 0.0) >= 1.2) mc.aiAccent else MaterialTheme.colorScheme.onSurface,
                                subtitle = if ((ind.volumeRatio ?: 0.0) >= 1.2) "Dòng tiền mạnh" else "Bình thường",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricTile(
                                label = "Hỗ trợ 20 phiên",
                                value = ind.support20?.let { PriceFormatter.formatVnd(it) } ?: "--",
                                accentColor = mc.up,
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "Kháng cự 20 phiên",
                                value = ind.resistance20?.let { PriceFormatter.formatVnd(it) } ?: "--",
                                accentColor = mc.down,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // AI Analysis CTA & Notice
                item(key = "ai_notice") {
                    AiPlaceholderNoticeBanner()
                }

                item(key = "ai_cta") {
                    Button(
                        onClick = onGenerateAiReport,
                        enabled = !uiState.detailReportLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("generate_ai_report_button")
                    ) {
                        if (uiState.detailReportLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_analyze_ai))
                    }
                }

                if (!uiState.detailReportError.isNullOrBlank()) {
                    item(key = "ai_report_error") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(mc.downContainer)
                                .border(1.dp, mc.down.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.detailReportError,
                                style = MaterialTheme.typography.bodySmall,
                                color = mc.down,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Generated AI Report Card
                uiState.detailReport?.let { report ->
                    item(key = "ai_report_card") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, mc.aiAccent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = report.headline,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    SignalBadge(recommendation = report.recommendation)
                                }

                                Text(
                                    text = report.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MetricTile("Vùng mua", report.entryRange, mc.aiAccent, modifier = Modifier.weight(1f))
                                    MetricTile("Cắt lỗ", report.stopLoss, mc.down, modifier = Modifier.weight(1f))
                                }
                                MetricTile("Mục tiêu chốt lời (TP1 / TP2)", report.takeProfitRange, mc.up, modifier = Modifier.fillMaxWidth())

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "Thời điểm & Quản trị rủi ro (${report.riskLevel})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = mc.aiAccent
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = report.timingAdvice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Luận điểm kỹ thuật",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    report.keyFactors.forEach { factor ->
                                        Row(verticalAlignment = Alignment.Top) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircleOutline,
                                                contentDescription = null,
                                                tint = mc.up,
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = factor,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = report.cautionNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = mc.noticeText,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(mc.noticeBg)
                                        .padding(10.dp)
                                )

                                OutlinedButton(
                                    onClick = onSaveReport,
                                    enabled = !uiState.detailReportSaved,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("save_ai_report_button")
                                ) {
                                    Text(
                                        if (uiState.detailReportSaved) "Đã lưu vào mục Theo dõi"
                                        else stringResource(R.string.action_save_report)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "disclaimer") {
                FinancialDisclaimerCard()
            }
        }
    }

    if (showAlertDialog && symbol.isNotBlank()) {
        WatchlistAlertDialog(
            initialSymbol = symbol,
            initialBuy = watchlistItem?.targetBuyPrice ?: quote?.indicators?.suggestedEntryLow,
            initialSell = watchlistItem?.targetSellPrice ?: quote?.indicators?.targetPrice1,
            initialNote = watchlistItem?.note.orEmpty(),
            isSymbolEditable = false,
            onDismiss = { showAlertDialog = false },
            onSave = { s, buy, sell, note ->
                onUpdateAlert(s, buy, sell, note)
                showAlertDialog = false
            }
        )
    }
}
