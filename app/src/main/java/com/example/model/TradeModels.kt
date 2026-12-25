package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.abs

enum class Market(val label: String, val shortLabel: String, val suggestedSymbols: List<String>) {
    FOREX(
        label = "Forex",
        shortLabel = "FX",
        suggestedSymbols = listOf("EUR/USD", "GBP/USD", "USD/JPY", "XAU/USD", "GBP/JPY", "AUD/USD"),
    ),
    INDIAN(
        label = "Indian Market",
        shortLabel = "IN",
        suggestedSymbols = listOf("NIFTY 50", "BANKNIFTY", "FINNIFTY", "RELIANCE", "TCS", "HDFCBANK", "TATAMOTORS"),
    ),
    CRYPTO(
        label = "Crypto",
        shortLabel = "CR",
        suggestedSymbols = listOf("BTC/USDT", "ETH/USDT", "SOL/USDT", "BNB/USDT", "XRP/USDT", "DOGE/USDT"),
    );

    companion object {
        fun fromRaw(raw: String): Market = entries.firstOrNull { it.name == raw } ?: FOREX
    }
}

enum class Direction(val label: String) {
    LONG("LONG"),
    SHORT("SHORT");

    companion object {
        fun fromRaw(raw: String): Direction = entries.firstOrNull { it.name == raw } ?: LONG
    }
}

enum class Outcome(val label: String, val shortLabel: String) {
    WIN("Win", "W"),
    LOSS("Loss", "L"),
    BREAKEVEN("Breakeven", "BE");

    companion object {
        fun fromRaw(raw: String): Outcome = entries.firstOrNull { it.name == raw } ?: BREAKEVEN
        fun fromNetPnl(netPnl: Double): Outcome = when {
            netPnl > 0.0001 -> WIN
            netPnl < -0.0001 -> LOSS
            else -> BREAKEVEN
        }
    }
}

enum class Currency(val symbol: String, val label: String) {
    USD("$", "USD ($)"),
    INR("₹", "INR (₹)"),
    EUR("€", "EUR (€)"),
    GBP("£", "GBP (£)"),
    USDT("₮", "USDT");

    companion object {
        fun fromRaw(raw: String): Currency = entries.firstOrNull { it.name == raw } ?: USD
    }
}

enum class CustomTagKind {
    SETUP,
    PSYCHOLOGY;

    companion object {
        fun fromRaw(raw: String): CustomTagKind = entries.firstOrNull { it.name == raw } ?: SETUP
    }
}

enum class ExitReason(val label: String, val shortLabel: String) {
    TP_HIT("TP Hit", "TP HIT"),
    SL_HIT("SL Hit", "SL HIT"),
    TRAILING_SL("Trailing SL", "TRAIL SL"),
    BREAKEVEN("Breakeven", "BE"),
    MANUAL("Manual Close", "MANUAL");

    companion object {
        fun fromRaw(raw: String?): ExitReason? = raw?.let { r -> entries.firstOrNull { it.name == r } }
    }
}

object PipCalculator {
    /**
     * Returns pip/point size for a given symbol and market:
     * - JPY pairs: 0.01
     * - Gold (XAU): 0.1
     * - Silver (XAG): 0.01
     * - Standard Forex pairs: 0.0001
     * - Indian Market / Crypto: 1.0 (points)
     */
    fun pipSize(symbol: String, market: Market): Double {
        val clean = symbol.uppercase().replace("/", "").replace("-", "").replace("_", "").replace(" ", "")
        return when {
            clean.contains("XAU") || clean.contains("GOLD") -> 0.1
            clean.contains("XAG") || clean.contains("SILVER") -> 0.01
            market == Market.FOREX && clean.contains("JPY") -> 0.01
            market == Market.FOREX && clean.length >= 6 -> 0.0001
            else -> 1.0
        }
    }

    fun unitLabel(symbol: String, market: Market): String =
        if (market == Market.FOREX || symbol.uppercase().contains("XAU") || symbol.uppercase().contains("XAG")) "pips" else "pts"

    fun distanceInPips(entry: Double, target: Double?, symbol: String, market: Market): Double? {
        if (entry <= 0.0 || target == null || target <= 0.0) return null
        val size = pipSize(symbol, market)
        return (abs(entry - target) / size).let { (it * 10.0).toLong() / 10.0 }
    }

    fun detectMarket(symbol: String): Market {
        val clean = symbol.uppercase().replace("/", "").replace("-", "").replace("_", "").replace(" ", "")
        val cryptoHints = listOf("BTC", "ETH", "SOL", "XRP", "DOGE", "BNB", "ADA", "MATIC", "AVAX", "DOT", "USDT", "USDC", "SHIB", "LTC", "PEPE")
        val indianHints = listOf("NIFTY", "BANKNIFTY", "FINNIFTY", "MIDCPNIFTY", "SENSEX", "BANKEX", "RELIANCE", "TCS", "INFY", "HDFC", "ICICI", "SBI", "TATAMOTORS", "TATASTEEL", "ADANI", "BAJFINANCE", "WIPRO", "ITC")
        val forexCurrencies = listOf("EUR", "GBP", "USD", "JPY", "AUD", "NZD", "CAD", "CHF", "XAU", "XAG")
        return when {
            cryptoHints.any { clean.contains(it) } -> Market.CRYPTO
            indianHints.any { clean.contains(it) } || clean.endsWith("NSE") || clean.endsWith("BSE") || clean.endsWith("CE") || clean.endsWith("PE") -> Market.INDIAN
            forexCurrencies.count { clean.contains(it) } >= 2 -> Market.FOREX
            else -> Market.FOREX
        }
    }

    fun detectCurrency(market: Market, symbol: String, fallback: Currency): Currency {
        val clean = symbol.uppercase()
        return when {
            market == Market.INDIAN -> Currency.INR
            clean.contains("USDT") -> Currency.USDT
            market == Market.CRYPTO -> Currency.USDT
            market == Market.FOREX -> Currency.USD
            else -> fallback
        }
    }

    fun detectExitReason(
        direction: Direction,
        exitPrice: Double,
        stopLoss: Double?,
        takeProfit: Double?,
        comment: String?,
        symbol: String,
        market: Market,
    ): ExitReason {
        val c = comment.orEmpty().lowercase()
        when {
            c.contains("[tp") || c.contains("take profit") || c.contains("tp hit") -> return ExitReason.TP_HIT
            c.contains("trailing") -> return ExitReason.TRAILING_SL
            c.contains("[sl") || c.contains("stop loss") || c.contains("sl hit") -> return ExitReason.SL_HIT
        }
        val tol = pipSize(symbol, market) * 3.0 // within 3 pips/pts tolerance for slippage
        if (takeProfit != null && takeProfit > 0.0) {
            val hitTp = abs(exitPrice - takeProfit) <= tol ||
                (direction == Direction.LONG && exitPrice >= takeProfit - tol) ||
                (direction == Direction.SHORT && exitPrice <= takeProfit + tol)
            if (hitTp) return ExitReason.TP_HIT
        }
        if (stopLoss != null && stopLoss > 0.0) {
            val hitSl = abs(exitPrice - stopLoss) <= tol ||
                (direction == Direction.LONG && exitPrice <= stopLoss + tol) ||
                (direction == Direction.SHORT && exitPrice >= stopLoss - tol)
            if (hitSl) return ExitReason.SL_HIT
        }
        return ExitReason.MANUAL
    }
}

enum class PsychSentiment { POSITIVE, NEUTRAL, CAUTION, NEGATIVE }

object TradingPresets {
    val defaultPsychologies: List<String> = listOf(
        "Disciplined",
        "Calm",
        "Confident",
        "Patient",
        "Focused",
        "FOMO",
        "Revenge",
        "Greedy",
        "Anxious",
        "Hesitant",
        "Overconfident",
        "Bored",
    )

    val defaultSetups: List<String> = listOf(
        "Breakout",
        "Pullback",
        "VWAP Reversal",
        "Order Block",
        "ICT FVG",
        "Support & Resistance",
        "EMA Crossover",
        "Scalping",
        "Supply & Demand",
        "Opening Range Breakout",
        "Trend Continuation",
        "Mean Reversion",
    )

    fun sentimentFor(psychology: String): PsychSentiment = when (psychology.trim().lowercase()) {
        "disciplined", "calm", "confident", "patient", "focused" -> PsychSentiment.POSITIVE
        "hesitant", "bored", "tired", "distracted" -> PsychSentiment.CAUTION
        "fomo", "revenge", "greedy", "anxious", "overconfident", "angry", "impulsive", "frustrated" -> PsychSentiment.NEGATIVE
        else -> PsychSentiment.NEUTRAL
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val defaultCurrency: String = Currency.USD.name,
    val startingBalance: Double = 10000.0,
    val preferredMarkets: List<String> = Market.entries.map { it.name },
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val currencyEnum: Currency get() = Currency.fromRaw(defaultCurrency)

    fun toCreateMap(ownerUid: String): Map<String, Any> = buildMap {
        put("userId", ownerUid)
        put("displayName", displayName.trim().ifEmpty { "Trader" }.take(100))
        put("defaultCurrency", currencyEnum.name)
        put("startingBalance", startingBalance.coerceIn(0.0, 100_000_000_000.0))
        put("preferredMarkets", preferredMarkets.take(5).ifEmpty { listOf(Market.FOREX.name) })
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class Trade(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val market: String = Market.FOREX.name,
    val direction: String = Direction.LONG.name,
    val entryPrice: Double = 0.0,
    val exitPrice: Double = 0.0,
    val quantity: Double = 0.0,
    val fees: Double = 0.0,
    val grossPnl: Double = 0.0,
    val netPnl: Double = 0.0,
    val currency: String = Currency.USD.name,
    val outcome: String = Outcome.BREAKEVEN.name,
    val psychology: String = "Disciplined",
    val psychologyNote: String? = null,
    val setup: String = "Breakout",
    val riskRewardRatio: Double? = null,
    val stopLoss: Double? = null,
    val takeProfit: Double? = null,
    val slPips: Double? = null,
    val tpPips: Double? = null,
    val exitReason: String? = null,
    val brokerName: String? = null,
    val ticketId: String? = null,
    val tradeDateMillis: Long = 0L,
    val exitDateMillis: Long = 0L,
    val notes: String? = null,
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val marketEnum: Market get() = Market.fromRaw(market)
    val directionEnum: Direction get() = Direction.fromRaw(direction)
    val outcomeEnum: Outcome get() = Outcome.fromRaw(outcome)
    val currencyEnum: Currency get() = Currency.fromRaw(currency)
    val exitReasonEnum: ExitReason? get() = ExitReason.fromRaw(exitReason)

    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to ownerUid,
            "symbol" to symbol.trim().uppercase().take(30),
            "market" to marketEnum.name,
            "direction" to directionEnum.name,
            "entryPrice" to entryPrice,
            "exitPrice" to exitPrice,
            "quantity" to quantity,
            "fees" to fees.coerceAtLeast(0.0),
            "grossPnl" to grossPnl,
            "netPnl" to netPnl,
            "currency" to currencyEnum.name,
            "outcome" to outcomeEnum.name,
            "psychology" to psychology.trim().take(60),
            "psychologyNote" to psychologyNote?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
            "setup" to setup.trim().take(60),
            "riskRewardRatio" to riskRewardRatio?.takeIf { it in 0.0..1000.0 },
            "stopLoss" to stopLoss?.takeIf { it >= 0.0 },
            "takeProfit" to takeProfit?.takeIf { it >= 0.0 },
            "slPips" to slPips?.takeIf { it in 0.0..10_000_000.0 },
            "tpPips" to tpPips?.takeIf { it in 0.0..10_000_000.0 },
            "exitReason" to exitReasonEnum?.name,
            "brokerName" to brokerName?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
            "ticketId" to ticketId?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
            "tradeDateMillis" to tradeDateMillis.coerceAtLeast(0L),
            "exitDateMillis" to exitDateMillis.coerceAtLeast(tradeDateMillis.coerceAtLeast(0L)),
            "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
            "tags" to tags.map { it.trim().take(30) }.filter { it.isNotEmpty() }.take(10),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "symbol" to symbol.trim().uppercase().take(30),
            "market" to marketEnum.name,
            "direction" to directionEnum.name,
            "entryPrice" to entryPrice,
            "exitPrice" to exitPrice,
            "quantity" to quantity,
            "fees" to fees.coerceAtLeast(0.0),
            "grossPnl" to grossPnl,
            "netPnl" to netPnl,
            "currency" to currencyEnum.name,
            "outcome" to outcomeEnum.name,
            "psychology" to psychology.trim().take(60),
            "psychologyNote" to psychologyNote?.trim()?.take(500).orEmpty(),
            "setup" to setup.trim().take(60),
            "riskRewardRatio" to (riskRewardRatio?.takeIf { it in 0.0..1000.0 } ?: FieldValue.delete()),
            "stopLoss" to (stopLoss?.takeIf { it >= 0.0 } ?: FieldValue.delete()),
            "takeProfit" to (takeProfit?.takeIf { it >= 0.0 } ?: FieldValue.delete()),
            "slPips" to (slPips?.takeIf { it in 0.0..10_000_000.0 } ?: FieldValue.delete()),
            "tpPips" to (tpPips?.takeIf { it in 0.0..10_000_000.0 } ?: FieldValue.delete()),
            "exitReason" to (exitReasonEnum?.name ?: FieldValue.delete()),
            "brokerName" to (brokerName?.trim()?.takeIf { it.isNotEmpty() }?.take(60) ?: FieldValue.delete()),
            "ticketId" to (ticketId?.trim()?.takeIf { it.isNotEmpty() }?.take(80) ?: FieldValue.delete()),
            "tradeDateMillis" to tradeDateMillis.coerceAtLeast(0L),
            "exitDateMillis" to exitDateMillis.coerceAtLeast(tradeDateMillis.coerceAtLeast(0L)),
            "notes" to notes?.trim()?.take(1000).orEmpty(),
            "tags" to tags.map { it.trim().take(30) }.filter { it.isNotEmpty() }.take(10),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class CustomTag(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kind: String = CustomTagKind.SETUP.name,
    val label: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val kindEnum: CustomTagKind get() = CustomTagKind.fromRaw(kind)
}

fun formatMoney(amount: Double, currency: Currency, showSign: Boolean = true): String {
    val absVal = abs(amount)
    val sign = when {
        amount < -0.0001 -> "-"
        showSign && amount > 0.0001 -> "+"
        else -> ""
    }
    val formatted = when {
        absVal >= 1_000_000 -> String.format("%.2fM", absVal / 1_000_000.0)
        absVal >= 100_000 -> String.format("%,.0f", absVal)
        absVal % 1.0 == 0.0 -> String.format("%,.0f", absVal)
        else -> String.format("%,.2f", absVal)
    }
    return "$sign${currency.symbol}$formatted"
}

fun formatPrice(price: Double): String = when {
    price == 0.0 -> "0"
    abs(price) < 1.0 -> String.format("%.5f", price).trimEnd('0').trimEnd('.')
    abs(price) < 100.0 -> String.format("%.4f", price).trimEnd('0').trimEnd('.')
    else -> String.format("%,.2f", price)
}
