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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.MarketFilter
import com.example.data.model.TrendSignal
import com.example.ui.components.FinancialDisclaimerCard
import com.example.ui.components.IndexTickerCard
import com.example.ui.components.PriceFormatter
import com.example.ui.components.StockListRow
import com.example.ui.theme.LocalMarketColors
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.MarketLoadState

@Composable
fun MarketScreen(
    uiState: MainUiState,
    onRefresh: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onFilterChange: (MarketFilter) -> Unit,
    onStockClick: (String) -> Unit,
    onOpenThemeDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mc = LocalMarketColors.current
    val filteredStocks = remember(uiState.stocks, uiState.searchQuery, uiState.marketFilter) {
        val q = uiState.searchQuery.trim().lowercase()
        uiState.stocks.filter { stock ->
            val matchesQuery = q.isEmpty() ||
                stock.meta.symbol.lowercase().contains(q) ||
                stock.meta.companyName.lowercase().contains(q) ||
                stock.meta.sector.lowercase().contains(q)
            val matchesFilter = when (uiState.marketFilter) {
                MarketFilter.ALL -> true
                MarketFilter.VN30 -> stock.meta.isVn30
                MarketFilter.UPTREND ->
                    stock.indicators.trendSignal == TrendSignal.UP ||
                        stock.indicators.trendSignal == TrendSignal.STRONG_UP
                MarketFilter.OVERSOLD -> (stock.indicators.rsi14 ?: 50.0) < 35.0
                MarketFilter.OVERBOUGHT -> (stock.indicators.rsi14 ?: 50.0) > 70.0
            }
            matchesQuery && matchesFilter
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_market_hero)
    } else null

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Header Card
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2.35f)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, mc.border.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                ) {
                    AsyncImage(
                        model = R.drawable.img_market_hero,
                        contentDescription = stringResource(R.string.cd_market_hero),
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
                                    colors = listOf(
                                        Color(0xE60A0E14),
                                        Color(0xAA0A0E14),
                                        Color(0x400A0E14)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Color(0x4038BDF8))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(mc.up)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Entrade X • DNSE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFE0F2FE)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.testTag("refresh_market_button")
                                ) {
                                    if (uiState.isRefreshing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = stringResource(R.string.cd_refresh_market),
                                            tint = Color.White
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onOpenThemeDialog,
                                    modifier = Modifier.testTag("theme_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Palette,
                                        contentDescription = stringResource(R.string.cd_toggle_theme),
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        Column {
                            Text(
                                text = "Entrade AI",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = if (uiState.lastSyncMs != null) {
                                    "Cập nhật lúc ${PriceFormatter.formatDateTime(uiState.lastSyncMs)} • ${uiState.stocks.size} mã"
                                } else {
                                    "Theo dõi & phân tích xu hướng cổ phiếu VN"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }

            // Indices Horizontal Strip
            if (uiState.indices.isNotEmpty()) {
                item(key = "indices_label") {
                    Text(
                        text = "Chỉ số thị trường",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                item(key = "indices_row") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(uiState.indices, key = { it.symbol }) { idx ->
                            IndexTickerCard(index = idx)
                        }
                    }
                }
            }

            // Warning banner (cached fallback)
            if (uiState.marketLoadState is MarketLoadState.Ready && !uiState.marketLoadState.warning.isNullOrBlank()) {
                item(key = "warning") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(mc.referenceContainer)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = mc.reference,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.marketLoadState.warning,
                            style = MaterialTheme.typography.bodySmall,
                            color = mc.reference
                        )
                    }
                }
            }

            // Search bar
            item(key = "search") {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.action_search_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (uiState.isSearchingRemote) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            val q = uiState.searchQuery.trim()
                            if (q.isNotEmpty() && filteredStocks.isEmpty()) {
                                onSearchSubmit(q)
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = mc.aiAccent,
                        unfocusedBorderColor = mc.border,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("market_search_input")
                )
            }

            // Remote search feedback or fetch button when ticker not yet in list
            if (uiState.searchQuery.trim().length in 3..5 && filteredStocks.isEmpty()) {
                item(key = "remote_fetch") {
                    OutlinedButton(
                        onClick = { onSearchSubmit(uiState.searchQuery.trim()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fetch_custom_ticker_button"),
                        enabled = !uiState.isSearchingRemote
                    ) {
                        Icon(Icons.Rounded.ShowChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tra cứu mã \"${uiState.searchQuery.trim().uppercase()}\" trên Entrade X")
                    }
                }
            }
            if (!uiState.searchFeedback.isNullOrBlank()) {
                item(key = "search_feedback") {
                    Text(
                        text = uiState.searchFeedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = mc.aiAccent,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // Filter Chips
            item(key = "filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MarketFilter.entries.forEach { filter ->
                        val selected = uiState.marketFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = mc.aiContainer,
                                selectedLabelColor = mc.aiAccent
                            ),
                            modifier = Modifier.testTag("market_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            // Content State Handling
            when (val load = uiState.marketLoadState) {
                MarketLoadState.Loading -> {
                    item(key = "loading") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = mc.aiAccent)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Đang đồng bộ dữ liệu thị trường từ Entrade X...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                is MarketLoadState.Error -> {
                    item(key = "error") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(1.dp, mc.down.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = mc.down,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = load.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("retry_market_button")
                            ) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    }
                }
                is MarketLoadState.Ready -> {
                    item(key = "stocks_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Bảng giá & Xu hướng (${filteredStocks.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Xếp theo điểm xu hướng",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (filteredStocks.isEmpty()) {
                        item(key = "empty_filter") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Không có cổ phiếu phù hợp bộ lọc hiện tại.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(filteredStocks, key = { it.meta.symbol }) { quote ->
                            StockListRow(
                                quote = quote,
                                onClick = { onStockClick(quote.meta.symbol) }
                            )
                        }
                    }
                }
            }

            item(key = "disclaimer") {
                Spacer(modifier = Modifier.height(4.dp))
                FinancialDisclaimerCard()
            }
        }
    }
}
