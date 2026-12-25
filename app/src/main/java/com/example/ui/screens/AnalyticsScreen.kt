package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AnalyticsSnapshot
import com.example.model.BreakdownSortOption
import com.example.model.CategoryStat
import com.example.model.Currency
import com.example.model.DateRangePreset
import com.example.model.Market
import com.example.model.PsychSentiment
import com.example.model.TimeRange
import com.example.model.TradingPresets
import com.example.model.formatMoney
import com.example.ui.components.DailyPnlBarChart
import com.example.ui.components.HorizontalMetricBar
import com.example.ui.components.WinRateDonutChart
import com.example.ui.theme.LocalTradeVaultColors
import com.example.ui.theme.MonoMedium
import com.example.ui.theme.MonoSmall
import com.example.ui.theme.PsychCaution
import com.example.ui.theme.PsychNegative
import com.example.ui.theme.PsychNeutral
import com.example.ui.theme.PsychPositive
import java.util.Locale
import kotlin.math.abs

@Composable
fun AnalyticsScreen(
    currency: Currency,
    timeRange: TimeRange,
    analytics: AnalyticsSnapshot,
    breakdownSort: BreakdownSortOption,
    onSelectPreset: (DateRangePreset) -> Unit,
    onOpenCustomRange: () -> Unit,
    onSelectBreakdownSort: (BreakdownSortOption) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalTradeVaultColors.current
    // 0 = Psychology, 1 = Setup
    var activeTab by remember { mutableIntStateOf(0) }

    val activeList = remember(activeTab, analytics, breakdownSort) {
        val raw = if (activeTab == 0) analytics.psychologyStats else analytics.setupStats
        when (breakdownSort) {
            BreakdownSortOption.WIN_RATE -> raw.sortedByDescending { it.winRate }
            BreakdownSortOption.PROFITABILITY -> raw.sortedByDescending { it.netPnl }
            BreakdownSortOption.TRADE_COUNT -> raw.sortedByDescending { it.totalTrades }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Analytics",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Real-time win-rate, psychology & setup insights",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onOpenCustomRange,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("analytics_custom_range_button"),
                    ) {
                        Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Custom", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("analytics_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Quick Range Chips (30D default + custom day/time range)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    DateRangePreset.TODAY,
                    DateRangePreset.DAYS_7,
                    DateRangePreset.DAYS_30,
                    DateRangePreset.DAYS_90,
                    DateRangePreset.YTD,
                    DateRangePreset.ALL,
                ).forEach { preset ->
                    FilterChip(
                        selected = timeRange.preset == preset,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }
        }

        // Win Rate Calculator Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "WIN RATE CALCULATOR",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = timeRange.displayLabel(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        WinRateDonutChart(
                            winRate = analytics.winRate,
                            wins = analytics.wins,
                            losses = analytics.losses,
                            breakevens = analytics.breakevens,
                            size = 148.dp,
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatLine("Wins", "${analytics.wins}", semantic.profit)
                            StatLine("Losses", "${analytics.losses}", semantic.loss)
                            StatLine("Breakeven", "${analytics.breakevens}", semantic.neutral)
                            StatLine(
                                "Net PnL",
                                formatMoney(analytics.netPnl, currency, showSign = true),
                                if (analytics.netPnl >= 0) semantic.profit else semantic.loss,
                            )
                            StatLine(
                                "Profit Factor",
                                if (analytics.totalTrades == 0) "—" else String.format(Locale.US, "%.2f", analytics.profitFactor),
                                MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MiniHighlightBox(
                            title = "BEST TRADE",
                            value = analytics.bestTrade?.let { "${it.symbol} ${formatMoney(it.netPnl, it.currencyEnum)}" } ?: "—",
                            color = semantic.profit,
                            modifier = Modifier.weight(1f),
                        )
                        MiniHighlightBox(
                            title = "WORST TRADE",
                            value = analytics.worstTrade?.let { "${it.symbol} ${formatMoney(it.netPnl, it.currencyEnum)}" } ?: "—",
                            color = semantic.loss,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Daily PnL Bar Chart
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Daily Net PnL",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    DailyPnlBarChart(points = analytics.dailyPnl, currency = currency)
                }
            }
        }

        // 2 Dedicated Options Tabs: Psychology vs Setup
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Performance by Mindset & Setup",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = { Icon(Icons.Outlined.Psychology, null, Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("analytics_psychology_tab"),
                    ) {
                        Text("1. Psychology")
                    }
                    SegmentedButton(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = { Icon(Icons.Outlined.TrendingUp, null, Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("analytics_setup_tab"),
                    ) {
                        Text("2. Setup")
                    }
                }

                // Sort by Win Rate / Profitability / Trade Count
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BreakdownSortOption.entries.forEach { opt ->
                        FilterChip(
                            selected = breakdownSort == opt,
                            onClick = { onSelectBreakdownSort(opt) },
                            label = { Text(opt.label) },
                        )
                    }
                }
            }
        }

        if (activeList.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No ${if (activeTab == 0) "psychology" else "setup"} analytics yet for this range. Log trades to uncover your highest win-rate edge.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            val maxAbsPnl = activeList.maxOf { abs(it.netPnl) }.coerceAtLeast(1.0)
            items(activeList, key = { "${activeTab}_${it.name}" }) { stat ->
                val accent = if (activeTab == 0) {
                    when (TradingPresets.sentimentFor(stat.name)) {
                        PsychSentiment.POSITIVE -> PsychPositive
                        PsychSentiment.NEUTRAL -> PsychNeutral
                        PsychSentiment.CAUTION -> PsychCaution
                        PsychSentiment.NEGATIVE -> PsychNegative
                    }
                } else {
                    if (stat.netPnl >= 0) semantic.profit else semantic.loss
                }
                BreakdownStatCard(
                    stat = stat,
                    currency = currency,
                    accent = accent,
                    sortOption = breakdownSort,
                    maxAbsPnl = maxAbsPnl,
                )
            }
        }

        // Market comparison
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Market Comparison",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    analytics.marketStats.forEach { ms ->
                        val marketColor = when (ms.market) {
                            Market.FOREX -> semantic.forex
                            Market.INDIAN -> semantic.indian
                            Market.CRYPTO -> semantic.crypto
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${ms.market.label} (${ms.totalTrades})",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%.1f%% WR", ms.winRate)} • ${formatMoney(ms.netPnl, currency)}",
                                    style = MonoSmall,
                                    color = if (ms.netPnl >= 0) semantic.profit else semantic.loss,
                                )
                            }
                            HorizontalMetricBar(
                                fraction = (ms.winRate / 100.0).toFloat(),
                                color = marketColor,
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

@Composable
private fun StatLine(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoSmall.copy(fontWeight = FontWeight.Bold), color = valueColor)
    }
}

@Composable
private fun MiniHighlightBox(
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.1f),
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.3f)),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = color)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MonoSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
private fun BreakdownStatCard(
    stat: CategoryStat,
    currency: Currency,
    accent: Color,
    sortOption: BreakdownSortOption,
    maxAbsPnl: Double,
) {
    val semantic = LocalTradeVaultColors.current
    val barFraction = when (sortOption) {
        BreakdownSortOption.WIN_RATE -> (stat.winRate / 100.0).toFloat()
        BreakdownSortOption.PROFITABILITY -> (abs(stat.netPnl) / maxAbsPnl).toFloat()
        BreakdownSortOption.TRADE_COUNT -> 1f
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stat.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${stat.totalTrades} trades • ${stat.wins}W ${stat.losses}L ${stat.breakevens}BE • PF ${String.format(Locale.US, "%.2f", stat.profitFactor)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = String.format(Locale.US, "%.1f%% WR", stat.winRate),
                        style = MonoMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (stat.winRate >= 50.0) semantic.profit else semantic.loss,
                    )
                    Text(
                        text = formatMoney(stat.netPnl, currency, showSign = true),
                        style = MonoSmall,
                        color = if (stat.netPnl >= 0) semantic.profit else semantic.loss,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalMetricBar(fraction = barFraction, color = accent)
        }
    }
}
