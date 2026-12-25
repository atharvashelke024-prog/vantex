package com.example.data

import com.example.model.Currency
import com.example.model.Direction
import com.example.model.ExitReason
import com.example.model.Market
import com.example.model.Outcome
import com.example.model.PipCalculator
import com.example.model.Trade
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

enum class BrokerSourceType(val label: String, val subtitle: String, val sampleBrokerName: String) {
    MT5_HTML("MT5 / MT4 Statement", "Import Trade History HTML (.html / .htm) or CSV report", "MetaTrader 5"),
    INDIAN_BROKER("Indian Broker CSV", "Zerodha Kite, Upstox, Angel One, or Dhan exports", "Indian Broker"),
    CRYPTO_EXCHANGE("Crypto Exchange CSV", "Binance, Bybit, OKX, or Delta Exchange trade history", "Crypto Exchange"),
    GENERIC_CSV("Generic Broker CSV", "Any CSV/TSV with Symbol, Side, Entry, Exit, SL, TP, PnL", "Broker CSV"),
    PASTE_TEXT("Paste Trade History", "Copy & paste rows directly from MT5, Excel, or Sheets", "Pasted Import"),
}

data class ParsedTradeCandidate(
    val tempId: String,
    val trade: Trade,
    val isDuplicate: Boolean,
    val rawComment: String = "",
    val realizedPips: Double? = null,
)

data class BrokerParseResult(
    val detectedBroker: String,
    val candidates: List<ParsedTradeCandidate>,
    val warnings: List<String> = emptyList(),
)

object BrokerImportParser {

    private const val MAX_IMPORT_TRADES = 500

    private val dateFormats = listOf(
        "yyyy.MM.dd HH:mm:ss",
        "yyyy.MM.dd HH:mm",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd",
        "dd/MM/yyyy HH:mm:ss",
        "dd/MM/yyyy HH:mm",
        "dd/MM/yyyy",
        "MM/dd/yyyy HH:mm:ss",
        "MM/dd/yyyy HH:mm",
        "dd-MM-yyyy HH:mm:ss",
        "dd-MM-yyyy HH:mm",
        "dd-MM-yyyy",
        "dd MMM yyyy HH:mm:ss",
        "dd MMM yyyy HH:mm",
        "dd MMM yyyy",
    )

    val csvTemplate: String = """
        Ticket,Open Time,Close Time,Symbol,Type,Volume,Open Price,Close Price,S/L,T/P,Commission,Swap,Profit,Comment
        1048291,2026.12.20 09:35:00,2026.12.20 11:20:00,EUR/USD,buy,1.0,1.08500,1.08950,1.08300,1.08950,-7.00,0.00,450.00,[tp 1.08950]
        1048340,2026.12.21 14:10:00,2026.12.21 15:05:00,XAU/USD,sell,0.5,2648.50,2654.50,2654.50,2632.00,-3.50,0.00,-300.00,[sl 2654.50]
        1048412,2026.12.22 09:20:00,2026.12.22 10:45:00,NIFTY 50,buy,50,24510.00,24635.00,24460.00,24640.00,-115.00,0.00,6250.00,VWAP breakout
        1048509,2026.12.23 18:00:00,2026.12.23 21:30:00,BTC/USDT,long,0.2,96200.00,97850.00,95600.00,98000.00,-18.40,-2.10,330.00,Order block
    """.trimIndent()

    fun parse(
        rawContent: String,
        sourceHint: BrokerSourceType,
        existingTrades: List<Trade>,
        defaultCurrency: Currency,
        defaultPsychology: String = "Disciplined",
        defaultSetup: String = "Breakout",
    ): BrokerParseResult {
        val trimmed = rawContent.removePrefix("\uFEFF").trim()
        if (trimmed.isEmpty()) {
            return BrokerParseResult(
                detectedBroker = sourceHint.sampleBrokerName,
                candidates = emptyList(),
                warnings = listOf("The selected file or text is empty."),
            )
        }

        val isHtml = trimmed.contains("<table", ignoreCase = true) || trimmed.contains("<tr", ignoreCase = true)
        val rawResult = if (isHtml) {
            parseHtmlStatement(trimmed, sourceHint, defaultCurrency, defaultPsychology, defaultSetup)
        } else {
            parseDelimitedText(trimmed, sourceHint, defaultCurrency, defaultPsychology, defaultSetup)
        }

        // Duplicate detection against existing Firestore trades
        val existingTickets = existingTrades.mapNotNull { it.ticketId?.trim()?.takeIf { t -> t.isNotEmpty() } }.toSet()
        val withDupFlags = rawResult.candidates.take(MAX_IMPORT_TRADES).map { candidate ->
            val t = candidate.trade
            val dupByTicket = !t.ticketId.isNullOrBlank() && t.ticketId in existingTickets
            val dupByFingerprint = existingTrades.any { ex ->
                ex.symbol.equals(t.symbol, ignoreCase = true) &&
                    ex.direction == t.direction &&
                    abs(ex.entryPrice - t.entryPrice) < 0.00001 &&
                    abs(ex.exitPrice - t.exitPrice) < 0.00001 &&
                    abs(ex.tradeDateMillis - t.tradeDateMillis) <= 60_000L
            }
            candidate.copy(isDuplicate = dupByTicket || dupByFingerprint)
        }

        val warnings = rawResult.warnings.toMutableList()
        if (rawResult.candidates.size > MAX_IMPORT_TRADES) {
            warnings.add("Showing first $MAX_IMPORT_TRADES of ${rawResult.candidates.size} trades.")
        }
        if (withDupFlags.isEmpty() && warnings.isEmpty()) {
            warnings.add("No closed trade rows detected. Check that your export includes Symbol, Entry/Exit Price, and PnL columns.")
        }

        return rawResult.copy(candidates = withDupFlags, warnings = warnings)
    }

    private fun parseHtmlStatement(
        html: String,
        sourceHint: BrokerSourceType,
        defaultCurrency: Currency,
        defaultPsychology: String,
        defaultSetup: String,
    ): BrokerParseResult {
        val detectedBroker = when {
            html.contains("MetaTrader 5", ignoreCase = true) || html.contains("Positions", ignoreCase = true) -> "MetaTrader 5"
            html.contains("MetaTrader 4", ignoreCase = true) || html.contains("Closed Transactions", ignoreCase = true) -> "MetaTrader 4"
            else -> sourceHint.sampleBrokerName
        }

        val rowRegex = Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val cellRegex = Regex("<t[dh][^>]*>(.*?)</t[dh]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val tagStripRegex = Regex("<[^>]+>")

        val rows = rowRegex.findAll(html).map { match ->
            cellRegex.findAll(match.groupValues[1])
                .map { cell -> decodeHtmlEntities(tagStripRegex.replace(cell.groupValues[1], "").trim()) }
                .filter { it.isNotEmpty() || true }
                .toList()
        }.filter { it.size >= 8 }.toList()

        val candidates = mutableListOf<ParsedTradeCandidate>()
        var inPositionsSection = false
        var seenHeaders = false
        val warnings = mutableListOf<String>()

        rows.forEachIndexed { idx, cols ->
            val joined = cols.joinToString(" ").lowercase()
            if (joined.contains("positions") && cols.size <= 3) {
                inPositionsSection = true
                return@forEachIndexed
            }
            if ((joined.contains("orders") || joined.contains("deals") || joined.contains("open positions")) && cols.size <= 3) {
                if (inPositionsSection && candidates.isNotEmpty()) {
                    inPositionsSection = false
                }
                return@forEachIndexed
            }
            if (joined.contains("time") && joined.contains("symbol") && (joined.contains("profit") || joined.contains("price"))) {
                seenHeaders = true
                return@forEachIndexed
            }
            // Also detect MT4 header ("ticket", "open time", "type", "item")
            if (joined.contains("ticket") && joined.contains("item") && joined.contains("profit")) {
                seenHeaders = true
                return@forEachIndexed
            }

            if (!seenHeaders && !inPositionsSection) {
                // Still try MT5 standard 13-col position row detection heuristically
                if (!looksLikeMt5PositionRow(cols)) return@forEachIndexed
            }

            val parsed = parseMtHtmlRow(cols, detectedBroker, defaultCurrency, defaultPsychology, defaultSetup, idx)
            if (parsed != null) candidates.add(parsed)
        }

        if (candidates.isEmpty()) {
            warnings.add("Could not find closed Positions rows in HTML. Export 'Report → HTML' from MT5 History tab or try CSV / Paste.")
        }

        return BrokerParseResult(detectedBroker = detectedBroker, candidates = candidates, warnings = warnings)
    }

    private fun looksLikeMt5PositionRow(cols: List<String>): Boolean {
        if (cols.size < 12) return false
        val firstLooksDate = parseDateMillis(cols[0]) != null
        val type = cols.getOrNull(3)?.lowercase() ?: ""
        return firstLooksDate && (type == "buy" || type == "sell")
    }

    private fun parseMtHtmlRow(
        cols: List<String>,
        broker: String,
        defaultCurrency: Currency,
        defaultPsychology: String,
        defaultSetup: String,
        rowIdx: Int,
    ): ParsedTradeCandidate? {
        // MT5 Positions table format:
        // [0] Open Time, [1] Position, [2] Symbol, [3] Type, [4] Volume, [5] Open Price,
        // [6] S / L, [7] T / P, [8] Close Time, [9] Close Price, [10] Commission, [11] Swap, [12] Profit
        val isMt5 = cols.size >= 13 && (cols[3].equals("buy", true) || cols[3].equals("sell", true))
        // MT4 Closed Transactions format:
        // [0] Ticket, [1] Open Time, [2] Type, [3] Size, [4] Item, [5] Open Price,
        // [6] S / L, [7] T / P, [8] Close Time, [9] Close Price, [10] Commission, [11] Taxes, [12] Swap, [13] Profit
        val isMt4 = cols.size >= 14 && (cols[2].equals("buy", true) || cols[2].equals("sell", true))

        if (!isMt5 && !isMt4) return null

        val openTimeStr: String
        val ticket: String
        val rawSymbol: String
        val sideStr: String
        val qty: Double
        val entry: Double
        val sl: Double?
        val tp: Double?
        val closeTimeStr: String
        val exit: Double
        val commission: Double
        val swap: Double
        val profit: Double
        val comment: String

        if (isMt5) {
            openTimeStr = cols[0]
            ticket = cols[1]
            rawSymbol = cols[2]
            sideStr = cols[3]
            qty = parseNumber(cols[4]) ?: return null
            entry = parseNumber(cols[5]) ?: return null
            sl = parseNumber(cols[6])?.takeIf { it > 0.0 }
            tp = parseNumber(cols[7])?.takeIf { it > 0.0 }
            closeTimeStr = cols[8]
            exit = parseNumber(cols[9]) ?: return null
            commission = parseNumber(cols[10]) ?: 0.0
            swap = parseNumber(cols[11]) ?: 0.0
            profit = parseNumber(cols[12]) ?: 0.0
            comment = cols.getOrNull(13).orEmpty()
        } else {
            ticket = cols[0]
            openTimeStr = cols[1]
            sideStr = cols[2]
            qty = parseNumber(cols[3]) ?: return null
            rawSymbol = cols[4]
            entry = parseNumber(cols[5]) ?: return null
            sl = parseNumber(cols[6])?.takeIf { it > 0.0 }
            tp = parseNumber(cols[7])?.takeIf { it > 0.0 }
            closeTimeStr = cols[8]
            exit = parseNumber(cols[9]) ?: return null
            commission = (parseNumber(cols[10]) ?: 0.0) + (parseNumber(cols[11]) ?: 0.0)
            swap = parseNumber(cols[12]) ?: 0.0
            profit = parseNumber(cols[13]) ?: 0.0
            comment = cols.getOrNull(14).orEmpty()
        }

        if (rawSymbol.isBlank() || entry <= 0.0 || exit <= 0.0 || qty <= 0.0) return null

        val symbol = rawSymbol.trim().uppercase().take(30)
        val direction = if (sideStr.contains("sell", true) || sideStr.contains("short", true)) Direction.SHORT else Direction.LONG
        val market = PipCalculator.detectMarket(symbol)
        val currency = PipCalculator.detectCurrency(market, symbol, defaultCurrency)

        val fees = abs(commission) + if (swap < 0) abs(swap) else 0.0
        val swapCredit = if (swap > 0) swap else 0.0
        val grossPnl = profit + swapCredit
        val netPnl = grossPnl - fees
        val outcome = Outcome.fromNetPnl(netPnl)

        val slPips = PipCalculator.distanceInPips(entry, sl, symbol, market)
        val tpPips = PipCalculator.distanceInPips(entry, tp, symbol, market)
        val realizedPips = PipCalculator.distanceInPips(entry, exit, symbol, market)
        val rr = if (slPips != null && tpPips != null && slPips > 0.0) (tpPips / slPips) else null
        val exitReason = PipCalculator.detectExitReason(direction, exit, sl, tp, comment, symbol, market)

        val now = System.currentTimeMillis()
        val openMs = parseDateMillis(openTimeStr) ?: now
        val closeMs = (parseDateMillis(closeTimeStr) ?: openMs).coerceAtLeast(openMs)

        return ParsedTradeCandidate(
            tempId = "${ticket}_${rowIdx}_${symbol}",
            trade = Trade(
                symbol = symbol,
                market = market.name,
                direction = direction.name,
                entryPrice = entry,
                exitPrice = exit,
                quantity = qty,
                fees = fees,
                grossPnl = grossPnl,
                netPnl = netPnl,
                currency = currency.name,
                outcome = outcome.name,
                psychology = defaultPsychology,
                setup = defaultSetup,
                riskRewardRatio = rr,
                stopLoss = sl,
                takeProfit = tp,
                slPips = slPips,
                tpPips = tpPips,
                exitReason = exitReason.name,
                brokerName = broker,
                ticketId = ticket.take(80),
                tradeDateMillis = openMs,
                exitDateMillis = closeMs,
                notes = comment.takeIf { it.isNotBlank() }?.take(1000),
            ),
            isDuplicate = false,
            rawComment = comment,
            realizedPips = realizedPips,
        )
    }

    private fun parseDelimitedText(
        text: String,
        sourceHint: BrokerSourceType,
        defaultCurrency: Currency,
        defaultPsychology: String,
        defaultSetup: String,
    ): BrokerParseResult {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) {
            return BrokerParseResult(sourceHint.sampleBrokerName, emptyList(), listOf("No lines found."))
        }

        val delimiter = detectDelimiter(lines.first())
        val firstCols = splitDelimitedLine(lines.first(), delimiter)

        // Find header line (may be skipped if user pasted raw rows with no header!)
        val headerIdx = lines.indexOfFirst { line ->
            val l = line.lowercase()
            (l.contains("symbol") || l.contains("pair") || l.contains("instrument") || l.contains("item") || l.contains("tradingsymbol")) &&
                (l.contains("price") || l.contains("entry") || l.contains("profit") || l.contains("pnl") || l.contains("open"))
        }

        if (headerIdx == -1) {
            // Try headerless MT5/MT4 pasted rows
            val candidates = lines.mapIndexedNotNull { idx, line ->
                val cols = splitDelimitedLine(line, delimiter)
                parseMtHtmlRow(cols, sourceHint.sampleBrokerName, defaultCurrency, defaultPsychology, defaultSetup, idx)
            }
            return BrokerParseResult(
                detectedBroker = if (candidates.isNotEmpty()) "MetaTrader 5" else sourceHint.sampleBrokerName,
                candidates = candidates,
                warnings = if (candidates.isEmpty()) listOf("Header row not found. Include column headers (Symbol, Type, Entry, Exit, SL, TP, Profit) or paste full MT5 rows.") else emptyList(),
            )
        }

        val headers = splitDelimitedLine(lines[headerIdx], delimiter).map { it.lowercase().trim() }
        val detectedBroker = detectBrokerFromHeaders(headers, sourceHint)

        fun findCol(vararg keys: String): Int =
            headers.indexOfFirst { h -> keys.any { k -> h == k || h.contains(k) } }

        val idxTicket = findCol("position", "ticket", "order id", "trade_id", "trade id", "order_id", "deal")
        val idxOpenTime = findCol("open time", "entry time", "trade_execution_time", "order_execution_time", "created time", "date", "time")
        val idxCloseTime = findCol("close time", "exit time", "closed time")
        val idxSymbol = findCol("tradingsymbol", "symbol", "instrument", "pair", "item", "contract", "scrip")
        val idxSide = findCol("trade_type", "buy_sell", "type", "side", "direction", "action", "b/s")
        val idxQty = findCol("volume", "quantity", "qty", "lots", "size", "executed")
        val idxEntry = findCol("open price", "entry price", "avg price", "avg_price", "entry", "open_price", "price")
        val idxExit = findCol("close price", "exit price", "close_price", "exit", "closing price")
        val idxSl = findCol("s/l", "s / l", "sl", "stop loss", "stoploss", "stop_loss")
        val idxTp = findCol("t/p", "t / p", "tp", "take profit", "takeprofit", "take_profit")
        val idxComm = findCol("commission", "brokerage", "trading fee", "fee", "charges", "taxes", "stt")
        val idxSwap = findCol("swap", "funding", "rollover")
        val idxProfit = findCol("realized pnl", "closed p&l", "net pnl", "profit", "pnl", "p&l", "realised")
        val idxComment = findCol("comment", "notes", "remark", "tag")

        // Handle duplicate column names in MT5 (e.g., two "Time" and two "Price" columns!)
        val timeCols = headers.mapIndexedNotNull { i, h -> if (h == "time" || h.contains("time")) i else null }
        val priceCols = headers.mapIndexedNotNull { i, h -> if (h == "price" || h.contains("open price") || h.contains("close price") || h.contains("entry") || h.contains("exit")) i else null }
        val resolvedOpenTime = if (idxOpenTime >= 0) idxOpenTime else timeCols.firstOrNull() ?: -1
        val resolvedCloseTime = if (idxCloseTime >= 0) idxCloseTime else if (timeCols.size >= 2) timeCols.last() else resolvedOpenTime
        val resolvedEntry = if (idxEntry >= 0) idxEntry else priceCols.firstOrNull() ?: -1
        val resolvedExit = if (idxExit >= 0) idxExit else if (priceCols.size >= 2) priceCols.last() else resolvedEntry

        val candidates = mutableListOf<ParsedTradeCandidate>()
        for (i in (headerIdx + 1) until lines.size) {
            val cols = splitDelimitedLine(lines[i], delimiter)
            if (cols.size < 4) continue
            val rawSymbol = cols.getOrNull(idxSymbol)?.trim().orEmpty()
            if (rawSymbol.isEmpty()) continue

            val symbol = rawSymbol.uppercase().take(30)
            val sideStr = if (idxSide >= 0) cols.getOrNull(idxSide).orEmpty() else "long"
            val direction = if (sideStr.contains("sell", true) || sideStr.contains("short", true)) Direction.SHORT else Direction.LONG
            val market = PipCalculator.detectMarket(symbol)
            val currency = PipCalculator.detectCurrency(market, symbol, defaultCurrency)

            val qty = (if (idxQty >= 0) parseNumber(cols.getOrNull(idxQty)) else null) ?: 1.0
            val entry = (if (resolvedEntry >= 0) parseNumber(cols.getOrNull(resolvedEntry)) else null) ?: continue
            val exit = (if (resolvedExit >= 0) parseNumber(cols.getOrNull(resolvedExit)) else null) ?: entry
            if (entry <= 0.0 || exit <= 0.0 || qty <= 0.0) continue

            val sl = if (idxSl >= 0) parseNumber(cols.getOrNull(idxSl))?.takeIf { it > 0.0 } else null
            val tp = if (idxTp >= 0) parseNumber(cols.getOrNull(idxTp))?.takeIf { it > 0.0 } else null
            val comm = (if (idxComm >= 0) parseNumber(cols.getOrNull(idxComm)) else null) ?: 0.0
            val swap = (if (idxSwap >= 0) parseNumber(cols.getOrNull(idxSwap)) else null) ?: 0.0
            val rawProfit = if (idxProfit >= 0) parseNumber(cols.getOrNull(idxProfit)) else null
            val comment = if (idxComment >= 0) cols.getOrNull(idxComment).orEmpty() else ""
            val ticket = if (idxTicket >= 0) cols.getOrNull(idxTicket)?.trim().orEmpty() else ""

            val fees = abs(comm) + if (swap < 0) abs(swap) else 0.0
            val swapCredit = if (swap > 0) swap else 0.0
            val computedGross = if (direction == Direction.LONG) (exit - entry) * qty else (entry - exit) * qty
            val grossPnl = (rawProfit ?: computedGross) + swapCredit
            val netPnl = grossPnl - fees
            val outcome = Outcome.fromNetPnl(netPnl)

            val slPips = PipCalculator.distanceInPips(entry, sl, symbol, market)
            val tpPips = PipCalculator.distanceInPips(entry, tp, symbol, market)
            val realizedPips = PipCalculator.distanceInPips(entry, exit, symbol, market)
            val rr = if (slPips != null && tpPips != null && slPips > 0.0) (tpPips / slPips) else null
            val exitReason = PipCalculator.detectExitReason(direction, exit, sl, tp, comment, symbol, market)

            val now = System.currentTimeMillis()
            val openMs = (if (resolvedOpenTime >= 0) parseDateMillis(cols.getOrNull(resolvedOpenTime)) else null) ?: now
            val closeMs = ((if (resolvedCloseTime >= 0) parseDateMillis(cols.getOrNull(resolvedCloseTime)) else null) ?: openMs).coerceAtLeast(openMs)

            candidates.add(
                ParsedTradeCandidate(
                    tempId = "${ticket.ifEmpty { "row" }}_${i}_$symbol",
                    trade = Trade(
                        symbol = symbol,
                        market = market.name,
                        direction = direction.name,
                        entryPrice = entry,
                        exitPrice = exit,
                        quantity = qty,
                        fees = fees,
                        grossPnl = grossPnl,
                        netPnl = netPnl,
                        currency = currency.name,
                        outcome = outcome.name,
                        psychology = defaultPsychology,
                        setup = defaultSetup,
                        riskRewardRatio = rr,
                        stopLoss = sl,
                        takeProfit = tp,
                        slPips = slPips,
                        tpPips = tpPips,
                        exitReason = exitReason.name,
                        brokerName = detectedBroker,
                        ticketId = ticket.takeIf { it.isNotBlank() }?.take(80),
                        tradeDateMillis = openMs,
                        exitDateMillis = closeMs,
                        notes = comment.takeIf { it.isNotBlank() }?.take(1000),
                    ),
                    isDuplicate = false,
                    rawComment = comment,
                    realizedPips = realizedPips,
                )
            )
        }

        // Also handle simple fallback if firstCols had no headers? Already checked above.
        if (candidates.isEmpty() && firstCols.isNotEmpty()) {
            return BrokerParseResult(
                detectedBroker = detectedBroker,
                candidates = emptyList(),
                warnings = listOf("Header matched ($detectedBroker) but no valid trade rows were parsed."),
            )
        }

        return BrokerParseResult(detectedBroker = detectedBroker, candidates = candidates)
    }

    private fun detectBrokerFromHeaders(headers: List<String>, hint: BrokerSourceType): String {
        val joined = headers.joinToString(" ")
        return when {
            joined.contains("tradingsymbol") || joined.contains("trade_execution_time") -> "Zerodha Kite"
            joined.contains("position") && joined.contains("swap") && joined.contains("s/l") -> "MetaTrader 5"
            joined.contains("ticket") && joined.contains("swap") -> "MetaTrader 4"
            joined.contains("realized pnl") || joined.contains("closed p&l") -> "Crypto Exchange"
            else -> hint.sampleBrokerName
        }
    }

    private fun detectDelimiter(line: String): Char = when {
        line.count { it == '\t' } >= 3 -> '\t'
        line.count { it == ';' } >= 3 -> ';'
        else -> ','
    }

    private fun splitDelimitedLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        result.add(sb.toString().trim())
        return result
    }

    private fun parseNumber(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw
            .replace("\u00A0", "")
            .replace(" ", "")
            .replace("$", "")
            .replace("₹", "")
            .replace("€", "")
            .replace("£", "")
            .replace("USDT", "", ignoreCase = true)
            .replace(",", "")
            .trim()
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == "—") return null
        return cleaned.toDoubleOrNull()
    }

    private fun parseDateMillis(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val clean = raw.trim()
        for (pattern in dateFormats) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = true }
                val parsed = fmt.parse(clean)
                if (parsed != null && parsed.time > 0L) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    private fun decodeHtmlEntities(input: String): String = input
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .trim()
}
