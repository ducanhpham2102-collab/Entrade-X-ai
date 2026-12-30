package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ActionRecommendation
import com.example.data.model.AiMarketScanItem
import com.example.data.model.ScannerFilter
import com.example.data.model.TrendSignal
import com.example.ui.components.AiPlaceholderNoticeBanner
import com.example.ui.components.ConfidenceRingGauge
import com.example.ui.components.FinancialDisclaimerCard
import com.example.ui.components.PriceFormatter
import com.example.ui.components.SignalBadge
import com.example.ui.components.changeColors
import com.example.ui.components.recommendationColors
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.NumericTextStyle
import com.example.ui.viewmodel.MainUiState

@Composable
fun ScannerScreen(
    uiState: MainUiState,
    onRunScan: () -> Unit,
    onFilterChange: (ScannerFilter) -> Unit,
    onStockClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val mc = LocalMarketColors.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_ai_scanner_banner)
    } else null

    val filteredItems = remember(uiState.stocks, uiState.scannerFilter) {
        val sorted = uiState.stocks.sortedByDescending { it.indicators.trendScore }
        when (uiState.scannerFilter) {
            ScannerFilter.ALL -> sorted
            ScannerFilter.BUY -> sorted.filter {
                it.indicators.recommendation == ActionRecommendation.BUY_ZONE ||
                    it.indicators.recommendation == ActionRecommendation.ACCUMULATE
            }
            ScannerFilter.UPTREND -> sorted.filter {
                it.indicators.trendSignal == TrendSignal.STRONG_UP ||
                    it.indicators.trendSignal == TrendSignal.UP
            }
            ScannerFilter.SELL -> sorted.filter {
                it.indicators.recommendation == ActionRecommendation.TAKE_PROFIT ||
                    it.indicators.recommendation == ActionRecommendation.AVOID_SELL ||
                    (it.indicators.rsi14 ?: 50.0) > 70.0
            }.sortedBy { it.indicators.trendScore }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Banner
            item(key = "scanner_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2.25f)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, mc.border.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                ) {
                    AsyncImage(
                        model = R.drawable.img_ai_scanner_banner,
                        contentDescription = stringResource(R.string.cd_scanner_hero),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xEB0B1220), Color(0xB80B1220), Color(0x330B1220))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Radar,
                                contentDescription = null,
                                tint = mc.aiAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Bộ lọc Xu hướng & Điểm Mua/Bán",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFBAE6FD)
                            )
                        }
                        Column {
                            Text(
                                text = uiState.scanReport?.marketMood ?: "Radar cổ phiếu tăng trưởng",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = onRunScan,
                                enabled = !uiState.isScanning && uiState.stocks.isNotEmpty(),
                                modifier = Modifier.testTag("run_scan_button")
                            ) {
                                if (uiState.isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_scan_uptrend))
                            }
                        }
                    }
                }
            }

            // Explicit Firebase AI placeholder notice
            item(key = "ai_notice") {
                AiPlaceholderNoticeBanner()
            }

            // Market summary card
            uiState.scanReport?.let { report ->
                item(key = "scan_summary") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, mc.border.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Nhận định tổng quan",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = mc.aiAccent
                                )
                                Text(
                                    text = stringResource(
                                        if (report.isPlaceholder) R.string.ai_placeholder_badge else R.string.ai_live_badge
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mc.aiAccent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(mc.aiContainer)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = report.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (report.opportunities.isNotEmpty()) {
                    item(key = "gemini_top_picks_header") {
                        Text(
                            text = "Cơ hội nổi bật từ Gemini AI (${report.opportunities.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = mc.up
                        )
                    }
                    items(report.opportunities, key = { "ai_opp_${it.quote.meta.symbol}" }) { item ->
                        ScannerOpportunityCard(
                            item = item,
                            onClick = { onStockClick(item.quote.meta.symbol) }
                        )
                    }
                }

                if (report.cautionTickers.isNotEmpty()) {
                    item(key = "gemini_caution_header") {
                        Text(
                            text = "Cần thận trọng / Canh chốt lời (${report.cautionTickers.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = mc.down
                        )
                    }
                    items(report.cautionTickers, key = { "ai_caut_${it.quote.meta.symbol}" }) { item ->
                        ScannerOpportunityCard(
                            item = item,
                            onClick = { onStockClick(item.quote.meta.symbol) }
                        )
                    }
                }
            }

            if (!uiState.scanError.isNullOrBlank()) {
                item(key = "scan_error") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(mc.downContainer)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = mc.down)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.scanError,
                            style = MaterialTheme.typography.bodySmall,
                            color = mc.down,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = onRunScan) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }

            // Filter Chips
            item(key = "scanner_filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScannerFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = uiState.scannerFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = mc.aiContainer,
                                selectedLabelColor = mc.aiAccent
                            ),
                            modifier = Modifier.testTag("scanner_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            item(key = "all_screener_heading") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Bảng lọc kỹ thuật (${filteredItems.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (filteredItems.isEmpty()) {
                item(key = "empty_scanner") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Chưa có mã cổ phiếu khớp nhóm tín hiệu này.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredItems, key = { it.meta.symbol }) { q ->
                    ScannerOpportunityCard(
                        item = AiMarketScanItem(
                            quote = q,
                            score = q.indicators.trendScore,
                            signalTag = q.indicators.recommendation.label,
                            thesis = q.indicators.reasoningBullets.firstOrNull().orEmpty()
                        ),
                        onClick = { onStockClick(q.meta.symbol) }
                    )
                }
            }

            item(key = "disclaimer") {
                FinancialDisclaimerCard()
            }
        }
    }
}

@Composable
private fun ScannerOpportunityCard(
    item: AiMarketScanItem,
    onClick: () -> Unit
) {
    val mc = LocalMarketColors.current
    val q = item.quote
    val ind = q.indicators
    val (recFg, _) = recommendationColors(ind.recommendation)
    val (pctFg, pctBg) = changeColors(q.changePct)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scanner_card_${q.meta.symbol}")
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, mc.border.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConfidenceRingGauge(score = item.score, color = recFg, size = 50.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = q.meta.symbol,
                            style = NumericTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SignalBadge(recommendation = ind.recommendation)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${q.meta.companyName} • ${q.meta.sector}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = PriceFormatter.formatVnd(q.lastPrice),
                        style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        color = pctFg
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = PriceFormatter.formatSignedPct(q.changePct),
                        style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = pctFg,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(pctBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Entry / Target / Stop Loss mini strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ZoneMiniStat(
                    label = "Vùng mua",
                    value = PriceFormatter.shortPrice(ind.suggestedEntryLow) + "–" + PriceFormatter.shortPrice(ind.suggestedEntryHigh),
                    color = mc.aiAccent
                )
                ZoneMiniStat(
                    label = "Mục tiêu TP1",
                    value = "${PriceFormatter.shortPrice(ind.targetPrice1)} (${PriceFormatter.formatSignedPct(ind.potentialUpsidePct)})",
                    color = mc.up
                )
                ZoneMiniStat(
                    label = "Cắt lỗ",
                    value = PriceFormatter.shortPrice(ind.stopLossPrice),
                    color = mc.down
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = item.thesis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ZoneMiniStat(
    label: String,
    value: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            color = color
        )
    }
}
