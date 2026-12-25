package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class DateRangePreset(val label: String, val shortLabel: String) {
    TODAY("Today", "1D"),
    DAYS_7("Last 7 Days", "7D"),
    DAYS_30("Last 30 Days", "30D"),
    DAYS_90("Last 90 Days", "90D"),
    YTD("Year to Date", "YTD"),
    ALL("All Time", "ALL"),
    CUSTOM("Custom Range", "Custom"),
}

data class TimeRange(
    val preset: DateRangePreset = DateRangePreset.DAYS_30,
    val startMillis: Long = defaultStartMillis(DateRangePreset.DAYS_30),
    val endMillis: Long = endOfDayMillis(System.currentTimeMillis()),
) {
    fun displayLabel(): String {
        if (preset != DateRangePreset.CUSTOM) return preset.label
        val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
        return "${fmt.format(Date(startMillis))} – ${fmt.format(Date(endMillis))}"
    }

    fun shortDisplayLabel(): String {
        if (preset != DateRangePreset.CUSTOM) return preset.shortLabel
        val fmt = SimpleDateFormat("dd MMM", Locale.getDefault())
        return "${fmt.format(Date(startMillis))}–${fmt.format(Date(endMillis))}"
    }

    companion object {
        fun fromPreset(preset: DateRangePreset, nowMillis: Long = System.currentTimeMillis()): TimeRange {
            val end = endOfDayMillis(nowMillis)
            val start = defaultStartMillis(preset, nowMillis)
            return TimeRange(preset = preset, startMillis = start, endMillis = end)
        }

        fun defaultStartMillis(preset: DateRangePreset, nowMillis: Long = System.currentTimeMillis()): Long {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            return when (preset) {
                DateRangePreset.TODAY -> {
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.timeInMillis
                }
                DateRangePreset.DAYS_7 -> {
                    cal.add(Calendar.DAY_OF_YEAR, -6)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.timeInMillis
                }
                DateRangePreset.DAYS_30 -> {
                    cal.add(Calendar.DAY_OF_YEAR, -29)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.timeInMillis
                }
                DateRangePreset.DAYS_90 -> {
                    cal.add(Calendar.DAY_OF_YEAR, -89)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.timeInMillis
                }
                DateRangePreset.YTD -> {
                    cal.set(Calendar.MONTH, Calendar.JANUARY)
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.timeInMillis
                }
                DateRangePreset.ALL -> 0L
                DateRangePreset.CUSTOM -> {
                    cal.add(Calendar.DAY_OF_YEAR, -29)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.timeInMillis
                }
            }
        }

        fun endOfDayMillis(millis: Long): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = millis
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            return cal.timeInMillis
        }

        fun indianFinancialYear(startYear: Int): TimeRange {
            val start = Calendar.getInstance().apply {
                set(startYear, Calendar.APRIL, 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val end = Calendar.getInstance().apply {
                set(startYear + 1, Calendar.MARCH, 31, 23, 59, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
            return TimeRange(DateRangePreset.CUSTOM, start, end)
        }

        fun calendarYear(year: Int): TimeRange {
            val start = Calendar.getInstance().apply {
                set(year, Calendar.JANUARY, 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val end = Calendar.getInstance().apply {
                set(year, Calendar.DECEMBER, 31, 23, 59, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
            return TimeRange(DateRangePreset.CUSTOM, start, end)
        }
    }
}

enum class TradeSortOption(val label: String) {
    NEWEST("Newest First"),
    PROFIT_HIGH("Profitability (High → Low)"),
    PROFIT_LOW("Profitability (Low → High)"),
    SETUP_WIN_RATE("Setup Win Rate"),
    PSYCH_WIN_RATE("Psychology Win Rate"),
}

enum class BreakdownSortOption(val label: String) {
    WIN_RATE("Win Rate"),
    PROFITABILITY("Profitability"),
    TRADE_COUNT("Trades"),
}

data class CategoryStat(
    val name: String,
    val totalTrades: Int,
    val wins: Int,
    val losses: Int,
    val breakevens: Int,
    val winRate: Double,
    val netPnl: Double,
    val avgPnl: Double,
    val profitFactor: Double,
)

data class MarketStat(
    val market: Market,
    val totalTrades: Int,
    val wins: Int,
    val losses: Int,
    val winRate: Double,
    val netPnl: Double,
    val totalFees: Double,
)

data class DailyPnlPoint(
    val dateKey: String,
    val label: String,
    val dayStartMillis: Long,
    val netPnl: Double,
    val tradeCount: Int,
)

data class EquityPoint(
    val index: Int,
    val timestampMillis: Long,
    val label: String,
    val cumulativePnl: Double,
    val balance: Double,
    val symbol: String,
)

data class AnalyticsSnapshot(
    val totalTrades: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val breakevens: Int = 0,
    val winRate: Double = 0.0,
    val grossProfit: Double = 0.0,
    val grossLoss: Double = 0.0,
    val netPnl: Double = 0.0,
    val totalFees: Double = 0.0,
    val profitFactor: Double = 0.0,
    val expectancy: Double = 0.0,
    val avgWin: Double = 0.0,
    val avgLoss: Double = 0.0,
    val avgRiskReward: Double = 0.0,
    val maxDrawdown: Double = 0.0,
    val bestTrade: Trade? = null,
    val worstTrade: Trade? = null,
    val equityCurve: List<EquityPoint> = emptyList(),
    val dailyPnl: List<DailyPnlPoint> = emptyList(),
    val setupStats: List<CategoryStat> = emptyList(),
    val psychologyStats: List<CategoryStat> = emptyList(),
    val marketStats: List<MarketStat> = emptyList(),
    val setupWinRateMap: Map<String, Double> = emptyMap(),
    val psychologyWinRateMap: Map<String, Double> = emptyMap(),
)

object AnalyticsEngine {

    fun filterByTimeRange(trades: List<Trade>, range: TimeRange): List<Trade> {
        if (range.preset == DateRangePreset.ALL) return trades
        return trades.filter { it.tradeDateMillis in range.startMillis..range.endMillis }
    }

    fun compute(
        trades: List<Trade>,
        startingBalance: Double = 10000.0,
    ): AnalyticsSnapshot {
        if (trades.isEmpty()) return AnalyticsSnapshot()

        val sortedChronological = trades.sortedBy { it.tradeDateMillis }
        val wins = sortedChronological.filter { it.outcomeEnum == Outcome.WIN }
        val losses = sortedChronological.filter { it.outcomeEnum == Outcome.LOSS }
        val breakevens = sortedChronological.filter { it.outcomeEnum == Outcome.BREAKEVEN }

        val total = sortedChronological.size
        val winRate = (wins.size.toDouble() / total.toDouble()) * 100.0
        val grossProfit = wins.sumOf { if (it.netPnl > 0) it.netPnl else 0.0 }
        val grossLoss = losses.sumOf { if (it.netPnl < 0) abs(it.netPnl) else 0.0 }
        val totalFees = sortedChronological.sumOf { it.fees }
        val netPnl = sortedChronological.sumOf { it.netPnl }

        val profitFactor = when {
            grossLoss > 0.0001 -> grossProfit / grossLoss
            grossProfit > 0.0001 -> 99.99
            else -> 0.0
        }

        val avgWin = if (wins.isNotEmpty()) wins.sumOf { it.netPnl } / wins.size else 0.0
        val avgLoss = if (losses.isNotEmpty()) losses.sumOf { abs(it.netPnl) } / losses.size else 0.0
        val expectancy = netPnl / total.toDouble()

        val rrValues = sortedChronological.mapNotNull { it.riskRewardRatio }.filter { it > 0.0 }
        val avgRR = if (rrValues.isNotEmpty()) rrValues.average() else 0.0

        // Equity curve & Max Drawdown
        val shortFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
        var runningPnl = 0.0
        var peakEquity = startingBalance
        var maxDrawdown = 0.0
        val curve = mutableListOf(
            EquityPoint(
                index = 0,
                timestampMillis = sortedChronological.first().tradeDateMillis,
                label = "Start",
                cumulativePnl = 0.0,
                balance = startingBalance,
                symbol = "Initial",
            )
        )
        sortedChronological.forEachIndexed { idx, trade ->
            runningPnl += trade.netPnl
            val balance = startingBalance + runningPnl
            if (balance > peakEquity) peakEquity = balance
            val dd = peakEquity - balance
            if (dd > maxDrawdown) maxDrawdown = dd
            curve.add(
                EquityPoint(
                    index = idx + 1,
                    timestampMillis = trade.tradeDateMillis,
                    label = shortFmt.format(Date(trade.tradeDateMillis)),
                    cumulativePnl = runningPnl,
                    balance = balance,
                    symbol = trade.symbol,
                )
            )
        }

        // Daily PnL
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayLabelFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
        val dailyPnl = sortedChronological
            .groupBy { keyFmt.format(Date(it.tradeDateMillis)) }
            .map { (key, list) ->
                val ts = list.first().tradeDateMillis
                DailyPnlPoint(
                    dateKey = key,
                    label = dayLabelFmt.format(Date(ts)),
                    dayStartMillis = ts,
                    netPnl = list.sumOf { it.netPnl },
                    tradeCount = list.size,
                )
            }
            .sortedBy { it.dateKey }

        // Setup stats
        val setupStats = computeCategoryStats(sortedChronological.groupBy { it.setup.ifBlank { "Unspecified" } })
        val psychStats = computeCategoryStats(sortedChronological.groupBy { it.psychology.ifBlank { "Neutral" } })

        // Market stats
        val marketStats = Market.entries.map { market ->
            val mTrades = sortedChronological.filter { it.marketEnum == market }
            val mWins = mTrades.count { it.outcomeEnum == Outcome.WIN }
            val mLosses = mTrades.count { it.outcomeEnum == Outcome.LOSS }
            val mWinRate = if (mTrades.isNotEmpty()) (mWins.toDouble() / mTrades.size) * 100.0 else 0.0
            MarketStat(
                market = market,
                totalTrades = mTrades.size,
                wins = mWins,
                losses = mLosses,
                winRate = mWinRate,
                netPnl = mTrades.sumOf { it.netPnl },
                totalFees = mTrades.sumOf { it.fees },
            )
        }

        return AnalyticsSnapshot(
            totalTrades = total,
            wins = wins.size,
            losses = losses.size,
            breakevens = breakevens.size,
            winRate = winRate,
            grossProfit = grossProfit,
            grossLoss = grossLoss,
            netPnl = netPnl,
            totalFees = totalFees,
            profitFactor = profitFactor,
            expectancy = expectancy,
            avgWin = avgWin,
            avgLoss = avgLoss,
            avgRiskReward = avgRR,
            maxDrawdown = maxDrawdown,
            bestTrade = sortedChronological.maxByOrNull { it.netPnl },
            worstTrade = sortedChronological.minByOrNull { it.netPnl },
            equityCurve = curve,
            dailyPnl = dailyPnl,
            setupStats = setupStats,
            psychologyStats = psychStats,
            marketStats = marketStats,
            setupWinRateMap = setupStats.associate { it.name to it.winRate },
            psychologyWinRateMap = psychStats.associate { it.name to it.winRate },
        )
    }

    private fun computeCategoryStats(grouped: Map<String, List<Trade>>): List<CategoryStat> {
        return grouped.map { (name, list) ->
            val wins = list.count { it.outcomeEnum == Outcome.WIN }
            val losses = list.count { it.outcomeEnum == Outcome.LOSS }
            val bes = list.count { it.outcomeEnum == Outcome.BREAKEVEN }
            val wr = if (list.isNotEmpty()) (wins.toDouble() / list.size) * 100.0 else 0.0
            val gProfit = list.filter { it.netPnl > 0 }.sumOf { it.netPnl }
            val gLoss = list.filter { it.netPnl < 0 }.sumOf { abs(it.netPnl) }
            val pf = when {
                gLoss > 0.0001 -> gProfit / gLoss
                gProfit > 0.0001 -> 99.99
                else -> 0.0
            }
            val net = list.sumOf { it.netPnl }
            CategoryStat(
                name = name,
                totalTrades = list.size,
                wins = wins,
                losses = losses,
                breakevens = bes,
                winRate = wr,
                netPnl = net,
                avgPnl = if (list.isNotEmpty()) net / list.size else 0.0,
                profitFactor = pf,
            )
        }.sortedByDescending { it.netPnl }
    }
}
