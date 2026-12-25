package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AnalyticsSnapshot
import com.example.model.Currency
import com.example.model.DateRangePreset
import com.example.model.Market
import com.example.model.TimeRange
import com.example.model.Trade
import com.example.model.formatMoney
import com.example.ui.components.EquityCurveChart
import com.example.ui.components.TradeCard
import com.example.ui.theme.LocalTradeVaultColors
import com.example.ui.theme.MonoLarge
import com.example.ui.theme.MonoMedium
import com.example.ui.theme.MonoSmall
import com.example.ui.theme.ThemeMode
import java.util.Locale

@Composable
fun DashboardScreen(
    displayName: String,
    currency: Currency,
    timeRange: TimeRange,
    analytics: AnalyticsSnapshot,
    recentTrades: List<Trade>,
    themeMode: ThemeMode,
    biometricEnabled: Boolean,
    onSelectPreset: (DateRangePreset) -> Unit,
    onOpenCustomRange: () -> Unit,
    onToggleTheme: () -> Unit,
    onLockNow: () -> Unit,
    onAddTradeClick: () -> Unit,
    onImportClick: () -> Unit,
    onTradeClick: (Trade) -> Unit,
    onViewAllJournal: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalTradeVaultColors.current
    val firstName = displayName.trim().substringBefore(" ").ifEmpty { "Trader" }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Hello, $firstName",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(semantic.profit),
                        )
                        Icon(
                            imageVector = Icons.Outlined.CloudDone,
                            contentDescription = "Cloud synced",
                            tint = semantic.profit,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Live cloud sync",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onImportClick,
                        modifier = Modifier.testTag("dashboard_import_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.UploadFile,
                            contentDescription = "Import broker trade history",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (biometricEnabled) {
                        IconButton(onClick = onLockNow) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Lock journal",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (themeMode == ThemeMode.LIGHT) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                            contentDescription = "Toggle dark/light mode",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("dashboard_settings_button"),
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

        // Win Rate Date/Time Range Quick Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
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
                        label = { Text(preset.shortLabel, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
                FilterChip(
                    selected = timeRange.preset == DateRangePreset.CUSTOM,
                    onClick = onOpenCustomRange,
                    leadingIcon = { Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(16.dp)) },
                    label = {
                        Text(
                            text = if (timeRange.preset == DateRangePreset.CUSTOM) timeRange.shortDisplayLabel() else "Custom",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.testTag("custom_range_chip"),
                )
            }
        }

        // Hero Net PnL & Win Rate Card
        item {
            val isPositive = analytics.netPnl >= 0.0
            val heroAccent = if (isPositive) semantic.profit else semantic.loss
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, heroAccent.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    heroAccent.copy(alpha = 0.14f),
                                    MaterialTheme.colorScheme.surfaceContainer,
                                )
                            )
                        )
                        .padding(18.dp),
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "NET PNL • ${timeRange.displayLabel().uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = "${analytics.totalTrades} trades",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column {
                                Text(
                                    text = formatMoney(analytics.netPnl, currency, showSign = true),
                                    style = MonoLarge.copy(fontWeight = FontWeight.Bold),
                                    color = heroAccent,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Fees paid: ${formatMoney(analytics.totalFees, currency, showSign = false)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onOpenAnalytics),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.End,
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.1f%%", analytics.winRate),
                                        style = MonoMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (analytics.winRate >= 50.0) semantic.profit else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${analytics.wins}W • ${analytics.losses}L • ${analytics.breakevens}BE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // KPI Grid (2 rows x 2 cols)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMiniCard(
                        label = "PROFIT FACTOR",
                        value = if (analytics.totalTrades == 0) "—" else String.format(Locale.US, "%.2f", analytics.profitFactor),
                        subtext = "Gross P/L ratio",
                        accent = if (analytics.profitFactor >= 1.5) semantic.profit else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMiniCard(
                        label = "EXPECTANCY",
                        value = if (analytics.totalTrades == 0) "—" else formatMoney(analytics.expectancy, currency, showSign = true),
                        subtext = "Avg per trade",
                        accent = if (analytics.expectancy >= 0) semantic.profit else semantic.loss,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMiniCard(
                        label = "AVG RISK : REWARD",
                        value = if (analytics.avgRiskReward <= 0.0) "—" else String.format(Locale.US, "1:%.2f", analytics.avgRiskReward),
                        subtext = "Realized ratio",
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMiniCard(
                        label = "MAX DRAWDOWN",
                        value = if (analytics.totalTrades == 0) "—" else formatMoney(-analytics.maxDrawdown, currency, showSign = true),
                        subtext = "Peak to trough",
                        accent = if (analytics.maxDrawdown > 0) semantic.loss else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Interactive Equity Curve Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    EquityCurveChart(
                        points = analytics.equityCurve,
                        currency = currency,
                    )
                }
            }
        }

        // Market Breakdown Strip (Forex / Indian / Crypto)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Markets Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    analytics.marketStats.forEach { stat ->
                        val accent = when (stat.market) {
                            Market.FOREX -> semantic.forex
                            Market.INDIAN -> semantic.indian
                            Market.CRYPTO -> semantic.crypto
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = stat.market.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accent,
                                )
                                Text(
                                    text = stat.market.label.substringBefore(" "),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = formatMoney(stat.netPnl, currency, showSign = true),
                                    style = MonoSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (stat.netPnl >= 0) semantic.profit else semantic.loss,
                                    maxLines = 1,
                                )
                                Text(
                                    text = String.format(Locale.US, "%.0f%% • %dt", stat.winRate, stat.totalTrades),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Trades header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Recent Trades",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (recentTrades.isNotEmpty()) {
                    TextButton(onClick = onViewAllJournal) {
                        Text("View All")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.ArrowOutward, null, Modifier.size(16.dp))
                    }
                }
            }
        }

        if (recentTrades.isEmpty()) {
            item {
                EmptyJournalCard(
                    title = "No trades logged yet",
                    subtitle = "Tap below to record your first Forex, Indian Market, or Crypto trade with setup and psychology tags.",
                    onAddTradeClick = onAddTradeClick,
                )
            }
        } else {
            items(recentTrades.take(5), key = { it.id }) { trade ->
                TradeCard(
                    trade = trade,
                    onClick = { onTradeClick(trade) },
                )
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

@Composable
private fun KpiMiniCard(
    label: String,
    value: String,
    subtext: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalTradeVaultColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MonoMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun EmptyJournalCard(
    title: String,
    subtitle: String,
    onAddTradeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalTradeVaultColors.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_journal_1798174898009)
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AsyncImage(
                model = R.drawable.img_empty_journal_1798174898009,
                contentDescription = "Empty trading journal illustration",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAddTradeClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Log First Trade")
            }
        }
    }
}
