package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AiStockReport
import com.example.data.model.StockQuote
import com.example.data.model.WatchlistItem
import com.example.ui.components.PriceFormatter
import com.example.ui.components.SignalBadge
import com.example.ui.components.StockListRow
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.NumericTextStyle

@Composable
fun WatchlistScreen(
    watchlist: List<WatchlistItem>,
    allStocks: List<StockQuote>,
    savedReports: List<AiStockReport>,
    onStockClick: (String) -> Unit,
    onSaveAlert: (symbol: String, buyPrice: Double?, sellPrice: Double?, note: String) -> Unit,
    onRemoveWatchlist: (String) -> Unit,
    onDeleteReport: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val mc = LocalMarketColors.current
    val stockMap = remember(allStocks) { allStocks.associateBy { it.meta.symbol } }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<WatchlistItem?>(null) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Danh mục theo dõi",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Đặt vùng giá cảnh báo mua/bán lưu trên máy",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("add_watchlist_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Thêm mã")
                    }
                }
            }

            if (watchlist.isEmpty()) {
                item(key = "empty_watchlist") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Chưa có mã cổ phiếu theo dõi. Nhấn \"Thêm mã\" để bắt đầu.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(watchlist, key = { "wl_${it.symbol}" }) { item ->
                    val quote = stockMap[item.symbol]
                    val alertStatus = buildAlertText(item, quote?.lastPrice)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (quote != null) {
                            StockListRow(
                                quote = quote,
                                onClick = { onStockClick(item.symbol) },
                                alertNote = alertStatus
                            )
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onStockClick(item.symbol) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .border(1.dp, mc.border.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = item.symbol,
                                            style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Nhấn để tải dữ liệu Entrade X",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!alertStatus.isNullOrBlank()) {
                                        Text(
                                            text = alertStatus,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = mc.aiAccent
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { editingItem = item },
                                modifier = Modifier.testTag("edit_alert_${item.symbol}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cảnh báo giá", style = MaterialTheme.typography.labelMedium)
                            }
                            IconButton(
                                onClick = { onRemoveWatchlist(item.symbol) },
                                modifier = Modifier.testTag("delete_watchlist_${item.symbol}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_remove_watchlist),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Saved AI Reports Section
            item(key = "saved_reports_header") {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Báo cáo phân tích đã lưu (${savedReports.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (savedReports.isEmpty()) {
                item(key = "empty_reports") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Mở chi tiết một cổ phiếu và nhấn \"Lưu báo cáo\" để lưu phân tích tại đây.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(savedReports, key = { "rep_${it.id}" }) { report ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onStockClick(report.symbol) }
                    ) {
                        Column(
                            modifier = Modifier
                                .border(1.dp, mc.border.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = report.symbol,
                                        style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    SignalBadge(recommendation = report.recommendation)
                                    if (report.isPlaceholder) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.ai_placeholder_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = mc.noticeText,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(mc.noticeBg)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteReport(report.id) },
                                    modifier = Modifier.testTag("delete_report_${report.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_report),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = report.headline,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Mua: ${report.entryRange}  •  TP: ${report.takeProfitRange}  •  SL: ${report.stopLoss}",
                                style = NumericTextStyle.copy(fontSize = 11.sp),
                                color = mc.aiAccent
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = PriceFormatter.formatDateTime(report.generatedAtMs),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        WatchlistAlertDialog(
            initialSymbol = "",
            initialBuy = null,
            initialSell = null,
            initialNote = "",
            isSymbolEditable = true,
            onDismiss = { showAddDialog = false },
            onSave = { symbol, buy, sell, note ->
                onSaveAlert(symbol, buy, sell, note)
                showAddDialog = false
            }
        )
    }

    editingItem?.let { current ->
        WatchlistAlertDialog(
            initialSymbol = current.symbol,
            initialBuy = current.targetBuyPrice,
            initialSell = current.targetSellPrice,
            initialNote = current.note,
            isSymbolEditable = false,
            onDismiss = { editingItem = null },
            onSave = { symbol, buy, sell, note ->
                onSaveAlert(symbol, buy, sell, note)
                editingItem = null
            }
        )
    }
}

private fun buildAlertText(item: WatchlistItem, livePrice: Double?): String? {
    val parts = mutableListOf<String>()
    item.targetBuyPrice?.let { buy ->
        val hit = livePrice != null && livePrice <= buy
        parts += if (hit) "CHẠM VÙNG MUA (${PriceFormatter.formatVnd(buy)})"
        else "Canh mua ≤ ${PriceFormatter.formatVnd(buy)}"
    }
    item.targetSellPrice?.let { sell ->
        val hit = livePrice != null && livePrice >= sell
        parts += if (hit) "CHẠM VÙNG BÁN (${PriceFormatter.formatVnd(sell)})"
        else "Canh bán ≥ ${PriceFormatter.formatVnd(sell)}"
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
}

@Composable
fun WatchlistAlertDialog(
    initialSymbol: String,
    initialBuy: Double?,
    initialSell: Double?,
    initialNote: String,
    isSymbolEditable: Boolean,
    onDismiss: () -> Unit,
    onSave: (symbol: String, buyPrice: Double?, sellPrice: Double?, note: String) -> Unit
) {
    var symbol by remember { mutableStateOf(initialSymbol) }
    var buyText by remember { mutableStateOf(initialBuy?.toLong()?.toString().orEmpty()) }
    var sellText by remember { mutableStateOf(initialSell?.toLong()?.toString().orEmpty()) }
    var note by remember { mutableStateOf(initialNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isSymbolEditable) "Thêm mã theo dõi" else "Cảnh báo giá $initialSymbol")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isSymbolEditable) {
                    OutlinedTextField(
                        value = symbol,
                        onValueChange = { symbol = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(5) },
                        label = { Text("Mã cổ phiếu (VD: FPT)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = buyText,
                    onValueChange = { buyText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Giá mục tiêu mua (VNĐ, tùy chọn)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sellText,
                    onValueChange = { sellText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Giá mục tiêu bán (VNĐ, tùy chọn)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(100) },
                    label = { Text("Ghi chú cá nhân") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanSym = symbol.trim().uppercase()
                    if (cleanSym.length >= 3) {
                        onSave(
                            cleanSym,
                            buyText.toDoubleOrNull()?.takeIf { it > 0 },
                            sellText.toDoubleOrNull()?.takeIf { it > 0 },
                            note.trim()
                        )
                    }
                },
                enabled = symbol.trim().length >= 3
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
