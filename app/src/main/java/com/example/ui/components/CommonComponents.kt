package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ActionRecommendation
import com.example.data.model.IndexQuote
import com.example.data.model.StockQuote
import com.example.data.model.TrendSignal
import com.example.ui.theme.LocalMarketColors
import com.example.ui.theme.NumericTextStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object PriceFormatter {
    fun formatVnd(price: Double): String =
        String.format(Locale.US, "%,.0fđ", price)

    fun shortPrice(price: Double): String =
        if (price >= 1000.0) String.format(Locale.US, "%.2f", price / 1000.0)
        else String.format(Locale.US, "%.2f", price)

    fun formatIndex(value: Double): String =
        String.format(Locale.US, "%,.2f", value)

    fun formatSignedChange(change: Double, isIndex: Boolean = false): String =
        if (isIndex) String.format(Locale.US, "%+.2f", change)
        else String.format(Locale.US, "%+,.0f", change)

    fun formatSignedPct(pct: Double): String =
        String.format(Locale.US, "%+.2f%%", pct)

    fun formatVolume(vol: Double): String = when {
        vol >= 1_000_000.0 -> String.format(Locale.US, "%.2fM", vol / 1_000_000.0)
        vol >= 1_000.0 -> String.format(Locale.US, "%.1fK", vol / 1_000.0)
        else -> String.format(Locale.US, "%.0f", vol)
    }

    fun formatDateTime(epochMs: Long): String {
        val sdf = SimpleDateFormat("dd/MM HH:mm", Locale.US)
        return sdf.format(Date(epochMs))
    }

    fun formatShortDate(epochSec: Long): String {
        val sdf = SimpleDateFormat("dd/MM", Locale.US)
        return sdf.format(Date(epochSec * 1000L))
    }
}

@Composable
fun changeColors(changePct: Double): Pair<Color, Color> {
    val mc = LocalMarketColors.current
    return when {
        changePct >= 6.8 -> mc.ceiling to mc.ceiling.copy(alpha = 0.16f)
        changePct <= -6.8 -> mc.floor to mc.floor.copy(alpha = 0.16f)
        changePct > 0.01 -> mc.up to mc.upContainer
        changePct < -0.01 -> mc.down to mc.downContainer
        else -> mc.reference to mc.referenceContainer
    }
}

@Composable
fun recommendationColors(rec: ActionRecommendation): Pair<Color, Color> {
    val mc = LocalMarketColors.current
    return when (rec) {
        ActionRecommendation.BUY_ZONE -> mc.up to mc.upContainer
        ActionRecommendation.ACCUMULATE -> mc.aiAccent to mc.aiContainer
        ActionRecommendation.HOLD_WATCH -> mc.reference to mc.referenceContainer
        ActionRecommendation.TAKE_PROFIT -> mc.ceiling to mc.ceiling.copy(alpha = 0.16f)
        ActionRecommendation.AVOID_SELL -> mc.down to mc.downContainer
    }
}

@Composable
fun AiPlaceholderNoticeBanner(
    modifier: Modifier = Modifier
) {
    val mc = LocalMarketColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(mc.aiContainer.copy(alpha = 0.7f))
            .border(1.dp, mc.aiAccent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = mc.aiAccent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.ai_live_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun FinancialDisclaimerCard(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.financial_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SignalBadge(
    recommendation: ActionRecommendation,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = recommendationColors(recommendation)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = recommendation.shortLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp
            ),
            color = fg
        )
    }
}

@Composable
fun IndexTickerCard(
    index: IndexQuote,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = changeColors(index.changePct)
    val mc = LocalMarketColors.current
    Surface(
        modifier = modifier
            .width(152.dp)
            .clip(RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, mc.border.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = index.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(fg)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = PriceFormatter.formatIndex(index.lastValue),
                style = NumericTextStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(bg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = PriceFormatter.formatSignedPct(index.changePct),
                        style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = fg
                    )
                }
                SparklineChart(
                    values = index.sparkline,
                    lineColor = fg,
                    modifier = Modifier
                        .width(46.dp)
                        .height(22.dp)
                )
            }
        }
    }
}

@Composable
fun StockListRow(
    quote: StockQuote,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    alertNote: String? = null
) {
    val (fg, bg) = changeColors(quote.changePct)
    val mc = LocalMarketColors.current
    val spark = quote.candles.takeLast(20).map { it.close }
    val trendIcon = when (quote.indicators.trendSignal) {
        TrendSignal.STRONG_UP, TrendSignal.UP -> Icons.Rounded.TrendingUp
        TrendSignal.DOWN, TrendSignal.STRONG_DOWN -> Icons.Rounded.TrendingDown
        TrendSignal.NEUTRAL -> Icons.Rounded.TrendingFlat
    }
    val trendColor = when (quote.indicators.trendSignal) {
        TrendSignal.STRONG_UP, TrendSignal.UP -> mc.up
        TrendSignal.DOWN, TrendSignal.STRONG_DOWN -> mc.down
        TrendSignal.NEUTRAL -> mc.reference
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stock_item_${quote.meta.symbol}")
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, mc.border.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Ticker Symbol Badge + Company
                Column(modifier = Modifier.weight(1.25f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = quote.meta.symbol,
                            style = NumericTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        SignalBadge(recommendation = quote.indicators.recommendation)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${quote.meta.companyName} • ${quote.meta.exchange}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Mini Sparkline
                SparklineChart(
                    values = spark,
                    lineColor = fg,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .width(56.dp)
                        .height(28.dp)
                )

                // Price & % change
                Column(
                    modifier = Modifier.weight(0.9f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = PriceFormatter.formatVnd(quote.lastPrice),
                        style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        color = fg
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(bg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = PriceFormatter.formatSignedPct(quote.changePct),
                            style = NumericTextStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                            color = fg
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Technical footer row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = trendIcon,
                        contentDescription = null,
                        tint = trendColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${quote.indicators.trendSignal.label} (${quote.indicators.trendScore})",
                        style = MaterialTheme.typography.labelSmall,
                        color = trendColor
                    )
                }
                Text(
                    text = "RSI ${quote.indicators.rsi14?.let { String.format(Locale.US, "%.1f", it) } ?: "--"}  •  KL ${PriceFormatter.formatVolume(quote.volume)}",
                    style = NumericTextStyle.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!alertNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = alertNote,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = mc.aiAccent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(mc.aiContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    accentColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val mc = LocalMarketColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, mc.border.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = NumericTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
