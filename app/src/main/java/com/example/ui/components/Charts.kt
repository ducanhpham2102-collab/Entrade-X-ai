package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OhlcCandle
import com.example.domain.TechnicalAnalyzer
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.NumericTextStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun SparklineChart(
    values: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minVal = values.minOrNull() ?: return@Canvas
        val maxVal = values.maxOrNull() ?: return@Canvas
        val range = (maxVal - minVal).takeIf { it > 1e-6 } ?: 1.0
        val padY = size.height * 0.12f
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()

        values.forEachIndexed { i, v ->
            val x = i * stepX
            val y = padY + ((maxVal - v) / range).toFloat() * usableH
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.01f))
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun ConfidenceRingGauge(
    score: Int,
    color: Color,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = 135f,
                sweepAngle = 270f * (score.coerceIn(0, 100) / 100f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = score.toString(),
                style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = color
            )
        }
    }
}

@Composable
fun InteractiveStockChart(
    candles: List<OhlcCandle>,
    showCandlesticks: Boolean,
    showMovingAverages: Boolean,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val crosshairColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    val labelMuted = MaterialTheme.colorScheme.onSurfaceVariant

    val visibleCandles = remember(candles) {
        if (candles.size > 90) candles.takeLast(90) else candles
    }
    val allCloses = remember(candles) { candles.map { it.close } }
    val ma20Full = remember(allCloses) { TechnicalAnalyzer.smaSeries(allCloses, 20) }
    val ma50Full = remember(allCloses) { TechnicalAnalyzer.smaSeries(allCloses, 50) }
    val offsetStart = (candles.size - visibleCandles.size).coerceAtLeast(0)
    val ma20Visible = remember(ma20Full, offsetStart) {
        if (offsetStart < ma20Full.size) ma20Full.subList(offsetStart, ma20Full.size) else emptyList()
    }
    val ma50Visible = remember(ma50Full, offsetStart) {
        if (offsetStart < ma50Full.size) ma50Full.subList(offsetStart, ma50Full.size) else emptyList()
    }

    var selectedIndex by remember(visibleCandles) { mutableStateOf<Int?>(null) }
    val activeCandle = selectedIndex?.let { visibleCandles.getOrNull(it) } ?: visibleCandles.lastOrNull()
    val dateFmt = remember { SimpleDateFormat("dd/MM/yy", Locale.US) }

    Column(modifier = modifier) {
        // Crosshair readout header
        if (activeCandle != null) {
            val isUp = activeCandle.close >= activeCandle.open
            val cColor = if (isUp) marketColors.up else marketColors.down
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateFmt.format(Date(activeCandle.timestampSec * 1000L)),
                    style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = labelMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "O ${PriceFormatter.shortPrice(activeCandle.open)}",
                        style = NumericTextStyle.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "H ${PriceFormatter.shortPrice(activeCandle.high)}",
                        style = NumericTextStyle.copy(fontSize = 11.sp),
                        color = marketColors.up
                    )
                    Text(
                        text = "L ${PriceFormatter.shortPrice(activeCandle.low)}",
                        style = NumericTextStyle.copy(fontSize = 11.sp),
                        color = marketColors.down
                    )
                    Text(
                        text = "C ${PriceFormatter.shortPrice(activeCandle.close)}",
                        style = NumericTextStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = cColor
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Main Canvas Chart + Price Axis
        if (visibleCandles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Chưa có dữ liệu nến từ Entrade X",
                    style = MaterialTheme.typography.bodyMedium,
                    color = labelMuted
                )
            }
        } else {
            val minPrice = visibleCandles.minOf { it.low }
            val maxPrice = visibleCandles.maxOf { it.high }
            val priceRange = (maxPrice - minPrice).takeIf { it > 1e-6 } ?: (maxPrice * 0.05).coerceAtLeast(1.0)
            val maxVol = visibleCandles.maxOf { it.volume }.takeIf { it > 0.0 } ?: 1.0

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(248.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, marketColors.border.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(visibleCandles) {
                            detectTapGestures { offset ->
                                val idx = ((offset.x / size.width.toFloat()) * visibleCandles.size)
                                    .toInt()
                                    .coerceIn(0, visibleCandles.lastIndex)
                                selectedIndex = if (selectedIndex == idx) null else idx
                            }
                        }
                        .pointerInput(visibleCandles) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    val idx = ((change.position.x / size.width.toFloat()) * visibleCandles.size)
                                        .toInt()
                                        .coerceIn(0, visibleCandles.lastIndex)
                                    selectedIndex = idx
                                },
                                onDragEnd = {},
                                onDragCancel = { selectedIndex = null }
                            )
                        }
                ) {
                    val priceHeight = size.height * 0.75f
                    val volTop = size.height * 0.80f
                    val volHeight = size.height * 0.20f
                    val chartWidth = size.width - 4.dp.toPx()

                    // Horizontal dashed gridlines
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    for (step in 0..3) {
                        val y = (priceHeight / 3f) * step
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(chartWidth, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }

                    val stepX = chartWidth / visibleCandles.size.coerceAtLeast(1)
                    val bodyWidth = max(2f, stepX * 0.62f)

                    fun priceToY(p: Double): Float {
                        val ratio = ((maxPrice - p) / priceRange).toFloat().coerceIn(0f, 1f)
                        return ratio * (priceHeight - 8.dp.toPx()) + 4.dp.toPx()
                    }

                    // Volume bars
                    visibleCandles.forEachIndexed { idx, c ->
                        val isUp = c.close >= c.open
                        val barColor = (if (isUp) marketColors.up else marketColors.down).copy(alpha = 0.35f)
                        val barH = ((c.volume / maxVol).toFloat() * volHeight).coerceAtLeast(1.5f)
                        val cx = idx * stepX + stepX / 2f
                        drawRect(
                            color = barColor,
                            topLeft = Offset(cx - bodyWidth / 2f, volTop + (volHeight - barH)),
                            size = Size(bodyWidth, barH)
                        )
                    }

                    if (showCandlesticks) {
                        visibleCandles.forEachIndexed { idx, c ->
                            val isUp = c.close >= c.open
                            val color = if (isUp) marketColors.up else marketColors.down
                            val cx = idx * stepX + stepX / 2f
                            val yHigh = priceToY(c.high)
                            val yLow = priceToY(c.low)
                            val yOpen = priceToY(c.open)
                            val yClose = priceToY(c.close)

                            // Wick
                            drawLine(
                                color = color,
                                start = Offset(cx, yHigh),
                                end = Offset(cx, yLow),
                                strokeWidth = 1.3.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            // Body
                            val top = min(yOpen, yClose)
                            val h = max(1.8.dp.toPx(), abs(yClose - yOpen))
                            drawRect(
                                color = color,
                                topLeft = Offset(cx - bodyWidth / 2f, top),
                                size = Size(bodyWidth, h)
                            )
                        }
                    } else {
                        val trendColor = if (visibleCandles.last().close >= visibleCandles.first().close) {
                            marketColors.up
                        } else {
                            marketColors.down
                        }
                        val linePath = Path()
                        val areaPath = Path()
                        visibleCandles.forEachIndexed { idx, c ->
                            val cx = idx * stepX + stepX / 2f
                            val y = priceToY(c.close)
                            if (idx == 0) {
                                linePath.moveTo(cx, y)
                                areaPath.moveTo(cx, priceHeight)
                                areaPath.lineTo(cx, y)
                            } else {
                                linePath.lineTo(cx, y)
                                areaPath.lineTo(cx, y)
                            }
                        }
                        val endX = (visibleCandles.lastIndex) * stepX + stepX / 2f
                        areaPath.lineTo(endX, priceHeight)
                        areaPath.close()

                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(trendColor.copy(alpha = 0.25f), trendColor.copy(alpha = 0.0f)),
                                endY = priceHeight
                            )
                        )
                        drawPath(
                            path = linePath,
                            color = trendColor,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Moving Averages Overlay
                    if (showMovingAverages) {
                        fun drawMa(series: List<Double?>, color: Color) {
                            val path = Path()
                            var started = false
                            series.forEachIndexed { idx, v ->
                                if (v != null && idx < visibleCandles.size) {
                                    val cx = idx * stepX + stepX / 2f
                                    val y = priceToY(v)
                                    if (!started) {
                                        path.moveTo(cx, y)
                                        started = true
                                    } else {
                                        path.lineTo(cx, y)
                                    }
                                }
                            }
                            if (started) {
                                drawPath(
                                    path = path,
                                    color = color,
                                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }
                        drawMa(ma20Visible, marketColors.ma20Line)
                        drawMa(ma50Visible, marketColors.ma50Line)
                    }

                    // Active Crosshair
                    selectedIndex?.let { idx ->
                        val c = visibleCandles.getOrNull(idx) ?: return@let
                        val cx = idx * stepX + stepX / 2f
                        val cy = priceToY(c.close)
                        drawLine(
                            color = crosshairColor,
                            start = Offset(cx, 0f),
                            end = Offset(cx, size.height),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect
                        )
                        drawLine(
                            color = crosshairColor,
                            start = Offset(0f, cy),
                            end = Offset(chartWidth, cy),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect
                        )
                        drawCircle(
                            color = marketColors.aiAccent,
                            radius = 4.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                    }
                }

                // Right-side min/max labels
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .height(175.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = PriceFormatter.shortPrice(maxPrice),
                        style = NumericTextStyle.copy(fontSize = 10.sp),
                        color = labelMuted,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.8f))
                            .padding(horizontal = 3.dp)
                    )
                    Text(
                        text = PriceFormatter.shortPrice((maxPrice + minPrice) / 2.0),
                        style = NumericTextStyle.copy(fontSize = 10.sp),
                        color = labelMuted,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.8f))
                            .padding(horizontal = 3.dp)
                    )
                    Text(
                        text = PriceFormatter.shortPrice(minPrice),
                        style = NumericTextStyle.copy(fontSize = 10.sp),
                        color = labelMuted,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.8f))
                            .padding(horizontal = 3.dp)
                    )
                }
            }

            // Legend
            if (showMovingAverages) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = marketColors.ma20Line, label = "MA20")
                    LegendDot(color = marketColors.ma50Line, label = "MA50")
                    if (activeCandle != null) {
                        Text(
                            text = "KL: ${PriceFormatter.formatVolume(activeCandle.volume)}",
                            style = NumericTextStyle.copy(fontSize = 11.sp),
                            color = labelMuted
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "Chạm/kéo để xem nến",
                        style = MaterialTheme.typography.bodySmall,
                        color = labelMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(width = 10.dp, height = 3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = NumericTextStyle.copy(fontSize = 11.sp),
            color = color
        )
    }
}
