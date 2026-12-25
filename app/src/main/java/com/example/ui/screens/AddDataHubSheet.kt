package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CurrencyBitcoin
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BrokerImportParser
import com.example.data.BrokerParseResult
import com.example.data.BrokerSourceType
import com.example.data.ParsedTradeCandidate
import com.example.model.Currency
import com.example.model.ExitReason
import com.example.model.PipCalculator
import com.example.model.Trade
import com.example.model.formatMoney
import com.example.model.formatPrice
import com.example.ui.theme.LocalTradeVaultColors
import com.example.ui.theme.MonoSmall
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDataHubSheet(
    onManualEntry: () -> Unit,
    onSelectBrokerSource: (BrokerSourceType) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalTradeVaultColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Add Trading Data",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Choose manual entry or auto-fill Entry, Exit, SL/TP, pips & PnL straight from MT5 or your broker history.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))

            HubOptionRow(
                icon = Icons.Outlined.EditNote,
                accent = MaterialTheme.colorScheme.primary,
                title = "Manual Trade Entry",
                subtitle = "Log one trade with live SL/TP pips, exit trigger & R:R",
                tag = "manual_entry_option",
                onClick = onManualEntry,
            )

            Text(
                text = "AUTO-FILL FROM BROKER HISTORY",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp),
            )

            HubOptionRow(
                icon = Icons.Outlined.CandlestickChart,
                accent = semantic.forex,
                title = "MetaTrader 5 / MT4 Statement",
                subtitle = "Auto-reads HTML report (.html/.htm) or CSV with SL/TP & pips",
                tag = "import_mt5_option",
                onClick = { onSelectBrokerSource(BrokerSourceType.MT5_HTML) },
            )
            HubOptionRow(
                icon = Icons.Outlined.AccountBalance,
                accent = semantic.indian,
                title = "Indian Market Broker CSV",
                subtitle = "Zerodha Kite, Upstox, Angel One, or Dhan tradebook",
                tag = "import_indian_option",
                onClick = { onSelectBrokerSource(BrokerSourceType.INDIAN_BROKER) },
            )
            HubOptionRow(
                icon = Icons.Outlined.CurrencyBitcoin,
                accent = semantic.crypto,
                title = "Crypto Exchange CSV",
                subtitle = "Binance, Bybit, OKX, or Delta Exchange realized PnL",
                tag = "import_crypto_option",
                onClick = { onSelectBrokerSource(BrokerSourceType.CRYPTO_EXCHANGE) },
            )
            HubOptionRow(
                icon = Icons.Outlined.TableChart,
                accent = MaterialTheme.colorScheme.secondary,
                title = "Generic Broker CSV / TSV",
                subtitle = "Any spreadsheet with Symbol, Side, Entry, Exit, SL, TP, PnL",
                tag = "import_generic_option",
                onClick = { onSelectBrokerSource(BrokerSourceType.GENERIC_CSV) },
            )
            HubOptionRow(
                icon = Icons.Outlined.ContentPaste,
                accent = MaterialTheme.colorScheme.tertiary,
                title = "Paste Trade History",
                subtitle = "Paste copied rows straight from MT5, Excel, or Google Sheets",
                tag = "import_paste_option",
                onClick = { onSelectBrokerSource(BrokerSourceType.PASTE_TEXT) },
            )
        }
    }
}

@Composable
private fun HubOptionRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit,
) {
    val semantic = LocalTradeVaultColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrokerImportSheet(
    sourceType: BrokerSourceType,
    existingTrades: List<Trade>,
    defaultCurrency: Currency,
    psychologyOptions: List<String>,
    setupOptions: List<String>,
    isSaving: Boolean,
    onImportConfirmed: (List<Trade>) -> Unit,
    onBackToHub: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalTradeVaultColors.current

    var pastedText by remember(sourceType) { mutableStateOf("") }
    var fileName by remember(sourceType) { mutableStateOf<String?>(null) }
    var defaultPsychology by remember { mutableStateOf(psychologyOptions.firstOrNull() ?: "Disciplined") }
    var defaultSetup by remember { mutableStateOf(setupOptions.firstOrNull() ?: "Breakout") }
    var parseResult by remember(sourceType) { mutableStateOf<BrokerParseResult?>(null) }
    val selectedIds = remember { mutableStateListOf<String>() }
    var readError by remember { mutableStateOf<String?>(null) }

    fun applyParsedResult(raw: String) {
        readError = null
        val result = BrokerImportParser.parse(
            rawContent = raw,
            sourceHint = sourceType,
            existingTrades = existingTrades,
            defaultCurrency = defaultCurrency,
            defaultPsychology = defaultPsychology,
            defaultSetup = defaultSetup,
        )
        parseResult = result
        selectedIds.clear()
        result.candidates.filterNot { it.isDuplicate }.forEach { selectedIds.add(it.tempId) }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            try {
                fileName = uri.lastPathSegment?.substringAfterLast("/") ?: "Statement"
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read file contents.")
                applyParsedResult(content)
            } catch (e: Exception) {
                readError = e.message ?: "Unable to read selected file."
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBackToHub) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to options")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sourceType.label,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = sourceType.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (parseResult == null) {
                // Step 1: Pick file or paste trade history
                if (sourceType != BrokerSourceType.PASTE_TEXT) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.UploadFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = "Select Broker Export File",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (sourceType == BrokerSourceType.MT5_HTML) {
                                    "In MT5: History tab → Right-click → Report → HTML (or CSV). Vantex auto-fills Entry, Exit, SL, TP, pips, exit trigger, Commission, Swap & PnL."
                                } else {
                                    "Supports .csv, .tsv, .txt, .html, and .htm broker tradebooks."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = {
                                    openFileLauncher.launch(
                                        arrayOf(
                                            "text/csv",
                                            "text/comma-separated-values",
                                            "text/tab-separated-values",
                                            "text/html",
                                            "text/plain",
                                            "application/vnd.ms-excel",
                                            "*/*",
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_broker_file_button"),
                            ) {
                                Icon(Icons.Outlined.UploadFile, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Choose File")
                            }
                        }
                    }
                }

                // Paste area always available for fast copying
                OutlinedTextField(
                    value = pastedText,
                    onValueChange = { pastedText = it },
                    label = { Text("Or paste broker / MT5 rows here") },
                    placeholder = { Text("Open Time, Symbol, Type, Volume, Entry, S/L, T/P, Close Price, Profit...") },
                    minLines = 4,
                    maxLines = 7,
                    textStyle = MonoSmall,
                    modifier = Modifier.fillMaxWidth().testTag("paste_broker_input"),
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            pastedText = BrokerImportParser.csvTemplate
                            applyParsedResult(BrokerImportParser.csvTemplate)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("load_sample_template_button"),
                    ) {
                        Icon(Icons.Outlined.Description, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Try Sample")
                    }
                    Button(
                        onClick = { applyParsedResult(pastedText) },
                        enabled = pastedText.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("parse_pasted_button"),
                    ) {
                        Text("Parse & Preview")
                    }
                }

                if (readError != null) {
                    Text(
                        text = readError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            } else {
                // Step 2: Interactive Preview of Auto-Filled Trades
                val result = parseResult!!
                val selectedCandidates = result.candidates.filter { it.tempId in selectedIds }
                val dupCount = result.candidates.count { it.isDuplicate }
                val totalNet = selectedCandidates.sumOf { it.trade.netPnl }
                val tpHits = selectedCandidates.count { it.trade.exitReasonEnum == ExitReason.TP_HIT }
                val slHits = selectedCandidates.count { it.trade.exitReasonEnum == ExitReason.SL_HIT }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Detected: ${result.detectedBroker}${fileName?.let { " • $it" } ?: ""}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { parseResult = null }) {
                                Text("Change")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${result.candidates.size} found • $dupCount dup • $tpHits TP • $slHits SL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatMoney(totalNet, defaultCurrency, showSign = true),
                                style = MonoSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (totalNet >= 0) semantic.profit else semantic.loss,
                            )
                        }
                    }
                }

                // Default Psychology & Setup tags applied to imported batch
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Tag imported trades — Psychology:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        psychologyOptions.take(8).forEach { p ->
                            FilterChip(
                                selected = defaultPsychology == p,
                                onClick = { defaultPsychology = p },
                                label = { Text(p) },
                            )
                        }
                    }
                    Text(
                        text = "Setup:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        setupOptions.take(8).forEach { s ->
                            FilterChip(
                                selected = defaultSetup == s,
                                onClick = { defaultSetup = s },
                                label = { Text(s) },
                            )
                        }
                    }
                }

                if (result.warnings.isNotEmpty()) {
                    result.warnings.forEach { warn ->
                        Text(
                            text = warn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }

                if (result.candidates.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(result.candidates, key = { it.tempId }) { candidate ->
                            ParsedTradePreviewCard(
                                candidate = candidate,
                                checked = candidate.tempId in selectedIds,
                                onToggle = {
                                    if (candidate.tempId in selectedIds) {
                                        selectedIds.remove(candidate.tempId)
                                    } else {
                                        selectedIds.add(candidate.tempId)
                                    }
                                },
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val toImport = selectedCandidates.map { c ->
                                c.trade.copy(
                                    psychology = defaultPsychology,
                                    setup = defaultSetup,
                                )
                            }
                            onImportConfirmed(toImport)
                        },
                        enabled = selectedCandidates.isNotEmpty() && !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("confirm_import_trades_button"),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isSaving) "Importing..." else "Import ${selectedCandidates.size} Trade${if (selectedCandidates.size == 1) "" else "s"} to Cloud",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParsedTradePreviewCard(
    candidate: ParsedTradeCandidate,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val t = candidate.trade
    val semantic = LocalTradeVaultColors.current
    val dateFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
    val unit = PipCalculator.unitLabel(t.symbol, t.marketEnum)
    val pnlColor = if (t.netPnl > 0) semantic.profit else if (t.netPnl < 0) semantic.loss else semantic.neutral

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (candidate.isDuplicate) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else semantic.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${t.symbol} • ${t.directionEnum.label}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = formatMoney(t.netPnl, t.currencyEnum, showSign = true),
                        style = MonoSmall.copy(fontWeight = FontWeight.Bold),
                        color = pnlColor,
                    )
                }

                Text(
                    text = "${formatPrice(t.entryPrice)} → ${formatPrice(t.exitPrice)}  •  ${dateFmt.format(Date(t.tradeDateMillis))}",
                    style = MonoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (t.slPips != null) {
                        PreviewBadge(
                            label = "SL ${formatPrice(t.stopLoss ?: 0.0)} (${String.format(Locale.US, "%.1f", t.slPips)} $unit)",
                            color = semantic.loss,
                        )
                    }
                    if (t.tpPips != null) {
                        PreviewBadge(
                            label = "TP ${formatPrice(t.takeProfit ?: 0.0)} (${String.format(Locale.US, "%.1f", t.tpPips)} $unit)",
                            color = semantic.profit,
                        )
                    }
                    t.exitReasonEnum?.let { reason ->
                        val c = when (reason) {
                            ExitReason.TP_HIT -> semantic.profit
                            ExitReason.SL_HIT -> semantic.loss
                            ExitReason.TRAILING_SL -> MaterialTheme.colorScheme.tertiary
                            else -> semantic.neutral
                        }
                        PreviewBadge(label = reason.shortLabel, color = c)
                    }
                    if (t.riskRewardRatio != null && t.riskRewardRatio > 0.0) {
                        PreviewBadge(
                            label = String.format(Locale.US, "1:%.1f R:R", t.riskRewardRatio),
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    if (candidate.isDuplicate) {
                        PreviewBadge(label = "DUPLICATE", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewBadge(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
