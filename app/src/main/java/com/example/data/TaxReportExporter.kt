package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.AnalyticsEngine
import com.example.model.Currency
import com.example.model.TimeRange
import com.example.model.Trade
import com.example.model.formatMoney
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TaxReportExporter {

    private val dateTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    private val fileStampFmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)

    fun buildCsvContent(
        trades: List<Trade>,
        range: TimeRange,
        currency: Currency,
    ): String {
        val sorted = trades.sortedBy { it.tradeDateMillis }
        val stats = AnalyticsEngine.compute(sorted)
        val sb = StringBuilder()

        // Tax summary header rows
        sb.appendLine("Vantex Tax & PnL Report")
        sb.appendLine("Report Period,${csvEscape(range.displayLabel())}")
        sb.appendLine("Generated At,${csvEscape(dateTimeFmt.format(Date()))}")
        sb.appendLine("Base Currency,${currency.name}")
        sb.appendLine("Total Trades,${stats.totalTrades}")
        sb.appendLine("Winning Trades,${stats.wins}")
        sb.appendLine("Losing Trades,${stats.losses}")
        sb.appendLine("Breakeven Trades,${stats.breakevens}")
        sb.appendLine("Win Rate (%),${String.format(Locale.US, "%.2f", stats.winRate)}")
        sb.appendLine("Gross Profit,${String.format(Locale.US, "%.2f", stats.grossProfit)}")
        sb.appendLine("Gross Loss,${String.format(Locale.US, "%.2f", stats.grossLoss)}")
        sb.appendLine("Total Fees & Brokerage,${String.format(Locale.US, "%.2f", stats.totalFees)}")
        sb.appendLine("Net Realized PnL,${String.format(Locale.US, "%.2f", stats.netPnl)}")
        sb.appendLine()

        // Ledger header
        sb.appendLine(
            "Entry DateTime,Exit DateTime,Market,Symbol,Direction,Entry Price,Exit Price," +
                "Stop Loss,SL Pips/Pts,Take Profit,TP Pips/Pts,Exit Reason,Quantity,Currency," +
                "Gross PnL,Fees/Brokerage,Net PnL,Outcome,Risk:Reward,Setup,Psychology," +
                "Broker,Ticket ID,Psychology Note,Trade Notes"
        )

        sorted.forEach { t ->
            sb.appendLine(
                listOf(
                    dateTimeFmt.format(Date(t.tradeDateMillis)),
                    dateTimeFmt.format(Date(t.exitDateMillis)),
                    t.marketEnum.label,
                    t.symbol,
                    t.directionEnum.label,
                    String.format(Locale.US, "%.6f", t.entryPrice).trimEnd('0').trimEnd('.'),
                    String.format(Locale.US, "%.6f", t.exitPrice).trimEnd('0').trimEnd('.'),
                    t.stopLoss?.let { String.format(Locale.US, "%.6f", it).trimEnd('0').trimEnd('.') } ?: "",
                    t.slPips?.let { String.format(Locale.US, "%.1f", it) } ?: "",
                    t.takeProfit?.let { String.format(Locale.US, "%.6f", it).trimEnd('0').trimEnd('.') } ?: "",
                    t.tpPips?.let { String.format(Locale.US, "%.1f", it) } ?: "",
                    t.exitReasonEnum?.label ?: "",
                    String.format(Locale.US, "%.6f", t.quantity).trimEnd('0').trimEnd('.'),
                    t.currencyEnum.name,
                    String.format(Locale.US, "%.2f", t.grossPnl),
                    String.format(Locale.US, "%.2f", t.fees),
                    String.format(Locale.US, "%.2f", t.netPnl),
                    t.outcomeEnum.label,
                    t.riskRewardRatio?.let { String.format(Locale.US, "%.2f", it) } ?: "",
                    t.setup,
                    t.psychology,
                    t.brokerName.orEmpty(),
                    t.ticketId.orEmpty(),
                    t.psychologyNote.orEmpty(),
                    t.notes.orEmpty(),
                ).joinToString(",") { csvEscape(it) }
            )
        }
        return sb.toString()
    }

    fun exportCsvAndShare(
        context: Context,
        trades: List<Trade>,
        range: TimeRange,
        currency: Currency,
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "Vantex_Tax_${fileStampFmt.format(Date())}.csv")
        file.writeText(buildCsvContent(trades, range, currency), Charsets.UTF_8)
        shareFile(context, file, "text/csv", "Share Vantex Tax CSV")
        file
    }

    fun writeCsvToUri(
        context: Context,
        uri: Uri,
        trades: List<Trade>,
        range: TimeRange,
        currency: Currency,
    ): Result<Unit> = runCatching {
        val csv = buildCsvContent(trades, range, currency)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(csv.toByteArray(Charsets.UTF_8))
        } ?: error("Unable to open destination file")
    }

    fun exportPdfAndShare(
        context: Context,
        trades: List<Trade>,
        range: TimeRange,
        currency: Currency,
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "Vantex_Tax_${fileStampFmt.format(Date())}.pdf")
        writePdfReport(file, trades, range, currency)
        shareFile(context, file, "application/pdf", "Share Vantex Tax PDF")
        file
    }

    private fun writePdfReport(
        outputFile: File,
        trades: List<Trade>,
        range: TimeRange,
        currency: Currency,
    ) {
        val sorted = trades.sortedBy { it.tradeDateMillis }
        val stats = AnalyticsEngine.compute(sorted)
        val pdf = PdfDocument()

        val pageWidth = 595 // A4 width in points
        val pageHeight = 842 // A4 height in points
        val margin = 36f

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0B0E14")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 10f
            isAntiAlias = true
        }
        val accentPaint = Paint().apply {
            color = Color.parseColor("#00A87E")
            style = Paint.Style.FILL
        }
        val boxPaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
        val rowHeaderPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val rowPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            isAntiAlias = true
        }
        val profitPaint = Paint(rowPaint).apply { color = Color.parseColor("#059669") }
        val lossPaint = Paint(rowPaint).apply { color = Color.parseColor("#DC2626") }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas
        var y = 42f

        // Header banner bar
        canvas.drawRect(margin, y, pageWidth - margin, y + 4f, accentPaint)
        y += 26f
        canvas.drawText("Vantex — Tax & PnL Report", margin, y, titlePaint)
        y += 16f
        canvas.drawText(
            "Period: ${range.displayLabel()}   |   Generated: ${dateTimeFmt.format(Date())}   |   Currency: ${currency.name}",
            margin,
            y,
            subtitlePaint,
        )
        y += 22f

        // Summary KPI cards (2 rows x 3 cols)
        val colW = (pageWidth - margin * 2 - 16f) / 3f
        val kpis = listOf(
            "NET REALIZED PNL" to formatMoney(stats.netPnl, currency, showSign = true),
            "WIN RATE" to String.format(Locale.US, "%.1f%% (%dW/%dL)", stats.winRate, stats.wins, stats.losses),
            "TOTAL TRADES" to "${stats.totalTrades}",
            "GROSS PROFIT" to formatMoney(stats.grossProfit, currency, showSign = false),
            "GROSS LOSS" to formatMoney(-stats.grossLoss, currency, showSign = true),
            "FEES & BROKERAGE" to formatMoney(stats.totalFees, currency, showSign = false),
        )
        kpis.forEachIndexed { idx, (label, value) ->
            val row = idx / 3
            val col = idx % 3
            val left = margin + col * (colW + 8f)
            val top = y + row * 50f
            canvas.drawRoundRect(left, top, left + colW, top + 42f, 6f, 6f, boxPaint)
            canvas.drawText(label, left + 10f, top + 15f, labelPaint)
            canvas.drawText(value, left + 10f, top + 32f, valuePaint)
        }
        y += 116f

        fun drawTableHeader() {
            canvas.drawText("DATE", margin, y, rowHeaderPaint)
            canvas.drawText("MARKET", margin + 80f, y, rowHeaderPaint)
            canvas.drawText("SYMBOL", margin + 128f, y, rowHeaderPaint)
            canvas.drawText("SIDE", margin + 206f, y, rowHeaderPaint)
            canvas.drawText("SETUP", margin + 244f, y, rowHeaderPaint)
            canvas.drawText("PSYCH", margin + 332f, y, rowHeaderPaint)
            canvas.drawText("FEES", margin + 412f, y, rowHeaderPaint)
            canvas.drawText("NET PNL", margin + 462f, y, rowHeaderPaint)
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 13f
        }

        drawTableHeader()

        sorted.forEach { t ->
            if (y > pageHeight - 48f) {
                pdf.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = 46f
                drawTableHeader()
            }
            val dStr = SimpleDateFormat("dd MMM yy HH:mm", Locale.US).format(Date(t.tradeDateMillis))
            canvas.drawText(dStr.take(15), margin, y, rowPaint)
            canvas.drawText(t.marketEnum.shortLabel, margin + 80f, y, rowPaint)
            canvas.drawText(t.symbol.take(12), margin + 128f, y, rowPaint)
            canvas.drawText(t.directionEnum.label.take(5), margin + 206f, y, rowPaint)
            canvas.drawText(t.setup.take(14), margin + 244f, y, rowPaint)
            canvas.drawText(t.psychology.take(12), margin + 332f, y, rowPaint)
            canvas.drawText(formatMoney(t.fees, t.currencyEnum, showSign = false), margin + 412f, y, rowPaint)
            val pPaint = if (t.netPnl > 0) profitPaint else if (t.netPnl < 0) lossPaint else rowPaint
            canvas.drawText(formatMoney(t.netPnl, t.currencyEnum, showSign = true), margin + 462f, y, pPaint)
            y += 15f
        }

        pdf.finishPage(page)
        FileOutputStream(outputFile).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
