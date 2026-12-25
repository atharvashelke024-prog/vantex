package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AnalyticsSnapshot
import com.example.model.CategoryStat
import com.example.model.Currency
import com.example.model.Market
import com.example.model.Outcome
import com.example.model.TimeRange
import com.example.model.Trade
import com.example.model.TradeSortOption
import com.example.model.formatMoney
import com.example.ui.components.HorizontalMetricBar
import com.example.ui.components.TradeCard
import com.example.ui.theme.LocalTradeVaultColors
import com.example.ui.theme.MonoSmall
import com.example.viewmodel.JournalFilters
import java.util.Locale

@Composable
fun JournalScreen(
    currency: Currency,
    timeRange: TimeRange,
    filters: JournalFilters,
    analytics: AnalyticsSnapshot,
    trades: List<Trade>,
    psychologyOptions: List<String>,
    setupOptions: List<String>,
    onSearchChange: (String) -> Unit,
    onSelectMarket: (Market?) -> Unit,
    onSelectOutcome: (Outcome?) -> Unit,
    onSelectPsychology: (String?) -> Unit,
    onSelectSetup: (String?) -> Unit,
    onSelectSort: (TradeSortOption) -> Unit,
    onToggleGroupView: () -> Unit,
    onClearFilters: () -> Unit,
    onOpenRangePicker: () -> Unit,
    onTradeClick: (Trade) -> Unit,
    onAddTradeClick: () -> Unit,
    onImportClick: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalTradeVaultColors.current
    var showSortMenu by remember { mutableStateOf(false) }
    var showPsychMenu by remember { mutableStateOf(false) }
    var showSetupMenu by remember { mutableStateOf(false) }

    val hasActiveFilters = filters.selectedMarket != null ||
        filters.selectedOutcome != null ||
        filters.selectedPsychology != null ||
        filters.selectedSetup != null ||
        filters.searchQuery.isNotBlank()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Trade Journal",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${trades.size} trade${if (trades.size == 1) "" else "s"} • ${timeRange.displayLabel()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onImportClick,
                        modifier = Modifier.testTag("journal_import_button"),
                    ) {
                        Icon(Icons.Outlined.UploadFile, "Import broker history", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onOpenRangePicker) {
                        Icon(Icons.Outlined.CalendarMonth, "Select date range", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = onToggleGroupView,
                        modifier = Modifier.testTag("toggle_group_view_button"),
                    ) {
                        Icon(
                            imageVector = if (filters.groupViewEnabled) Icons.Rounded.ViewList else Icons.Outlined.Leaderboard,
                            contentDescription = "Toggle leaderboard view",
                            tint = if (filters.groupViewEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("journal_settings_button"),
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

        // Search field
        item {
            OutlinedTextField(
                value = filters.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search symbol, setup, psychology, notes...") },
                leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(20.dp)) },
                trailingIcon = {
                    if (filters.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Outlined.Clear, "Clear search", Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = semantic.cardBorder,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_search_input"),
            )
        }

        // Dedicated Sort + Psychology + Setup filter bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Sort Dropdown
                Box {
                    FilterChip(
                        selected = filters.sortOption != TradeSortOption.NEWEST,
                        onClick = { showSortMenu = true },
                        leadingIcon = { Icon(Icons.Rounded.Sort, null, Modifier.size(16.dp)) },
                        label = { Text("Sort: ${filters.sortOption.label}") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.testTag("sort_dropdown_chip"),
                    )
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        TradeSortOption.entries.forEach { opt ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = opt.label,
                                        fontWeight = if (opt == filters.sortOption) FontWeight.Bold else FontWeight.Normal,
                                        color = if (opt == filters.sortOption) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                onClick = {
                                    onSelectSort(opt)
                                    showSortMenu = false
                                },
                            )
                        }
                    }
                }

                // 1st Option Filter: Psychology
                Box {
                    FilterChip(
                        selected = filters.selectedPsychology != null,
                        onClick = { showPsychMenu = true },
                        leadingIcon = { Icon(Icons.Outlined.Psychology, null, Modifier.size(16.dp)) },
                        label = { Text(filters.selectedPsychology ?: "Psychology") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ),
                        modifier = Modifier.testTag("filter_psychology_chip"),
                    )
                    DropdownMenu(expanded = showPsychMenu, onDismissRequest = { showPsychMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("All Psychologies") },
                            onClick = {
                                onSelectPsychology(null)
                                showPsychMenu = false
                            },
                        )
                        psychologyOptions.forEach { psych ->
                            DropdownMenuItem(
                                text = { Text(psych) },
                                onClick = {
                                    onSelectPsychology(psych)
                                    showPsychMenu = false
                                },
                            )
                        }
                    }
                }

                // 2nd Option Filter: Setup
                Box {
                    FilterChip(
                        selected = filters.selectedSetup != null,
                        onClick = { showSetupMenu = true },
                        leadingIcon = { Icon(Icons.Outlined.TrendingUp, null, Modifier.size(16.dp)) },
                        label = { Text(filters.selectedSetup ?: "Setup") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        modifier = Modifier.testTag("filter_setup_chip"),
                    )
                    DropdownMenu(expanded = showSetupMenu, onDismissRequest = { showSetupMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("All Setups") },
                            onClick = {
                                onSelectSetup(null)
                                showSetupMenu = false
                            },
                        )
                        setupOptions.forEach { setup ->
                            DropdownMenuItem(
                                text = { Text(setup) },
                                onClick = {
                                    onSelectSetup(setup)
                                    showSetupMenu = false
                                },
                            )
                        }
                    }
                }

                if (hasActiveFilters) {
                    TextButton(onClick = onClearFilters) {
                        Icon(Icons.Outlined.FilterList, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            }
        }

        // Market & Outcome Chips row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Market.entries.forEach { m ->
                    FilterChip(
                        selected = filters.selectedMarket == m,
                        onClick = { onSelectMarket(if (filters.selectedMarket == m) null else m) },
                        label = { Text(m.label) },
                    )
                }
                Outcome.entries.forEach { o ->
                    FilterChip(
                        selected = filters.selectedOutcome == o,
                        onClick = { onSelectOutcome(if (filters.selectedOutcome == o) null else o) },
                        label = { Text(o.label) },
                    )
                }
            }
        }

        if (trades.isEmpty()) {
            item {
                EmptyJournalCard(
                    title = if (hasActiveFilters) "No matching trades" else "Start your trading journal",
                    subtitle = if (hasActiveFilters) {
                        "Try adjusting your market, psychology, setup, or date range filters."
                    } else {
                        "Log daily Forex, Indian Market, and Crypto trades to unlock real-time win-rate and psychology analytics."
                    },
                    onAddTradeClick = onAddTradeClick,
                )
            }
        } else if (filters.groupViewEnabled) {
            // Ranked Leaderboard View by Setup or Psychology Win Rate & Profitability
            val isPsych = filters.sortOption == TradeSortOption.PSYCH_WIN_RATE
            val statsList = (if (isPsych) analytics.psychologyStats else analytics.setupStats).let { list ->
                when (filters.sortOption) {
                    TradeSortOption.SETUP_WIN_RATE, TradeSortOption.PSYCH_WIN_RATE ->
                        list.sortedByDescending { it.winRate }
                    TradeSortOption.PROFIT_LOW -> list.sortedBy { it.netPnl }
                    else -> list.sortedByDescending { it.netPnl }
                }
            }

            item {
                Text(
                    text = if (isPsych) "Psychology Performance Ranking" else "Setup Performance Ranking",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            items(statsList, key = { it.name }) { stat ->
                RankedCategoryCard(stat = stat, currency = currency)
            }
        } else {
            items(trades, key = { it.id }) { trade ->
                val badge = when (filters.sortOption) {
                    TradeSortOption.SETUP_WIN_RATE -> {
                        val wr = analytics.setupWinRateMap[trade.setup] ?: 0.0
                        String.format(Locale.US, "Setup %.0f%% WR", wr)
                    }
                    TradeSortOption.PSYCH_WIN_RATE -> {
                        val wr = analytics.psychologyWinRateMap[trade.psychology] ?: 0.0
                        String.format(Locale.US, "Psych %.0f%% WR", wr)
                    }
                    else -> null
                }
                TradeCard(
                    trade = trade,
                    onClick = { onTradeClick(trade) },
                    highlightBadge = badge,
                )
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

@Composable
private fun RankedCategoryCard(
    stat: CategoryStat,
    currency: Currency,
) {
    val semantic = LocalTradeVaultColors.current
    val accent = if (stat.netPnl >= 0) semantic.profit else semantic.loss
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
                        text = "${stat.totalTrades} trades • ${stat.wins}W / ${stat.losses}L / ${stat.breakevens}BE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatMoney(stat.netPnl, currency, showSign = true),
                        style = MonoSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f%% WR • PF %.2f", stat.winRate, stat.profitFactor),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalMetricBar(
                fraction = (stat.winRate / 100.0).toFloat(),
                color = if (stat.winRate >= 50.0) semantic.profit else semantic.loss,
            )
        }
    }
}
