package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Currency
import com.example.model.CustomTagKind
import com.example.model.Direction
import com.example.model.ExitReason
import com.example.model.Market
import com.example.model.Outcome
import com.example.model.PipCalculator
import com.example.model.PsychSentiment
import com.example.model.Trade
import com.example.model.TradingPresets
import com.example.model.formatMoney
import com.example.ui.components.SimpleDatePickerDialog
import com.example.ui.components.SimpleTimePickerDialog
import com.example.ui.components.mergeDateKeepingTime
import com.example.ui.components.mergeTimeKeepingDate
import com.example.ui.theme.LocalTradeVaultColors
import com.example.ui.theme.MonoMedium
import com.example.ui.theme.MonoSmall
import com.example.ui.theme.PsychCaution
import com.example.ui.theme.PsychNegative
import com.example.ui.theme.PsychNeutral
import com.example.ui.theme.PsychPositive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditTradeSheet(
    existingTrade: Trade?,
    defaultCurrency: Currency,
    psychologyOptions: List<String>,
    setupOptions: List<String>,
    isSaving: Boolean,
    onAddCustomTag: (CustomTagKind, String) -> Unit,
    onSave: (Trade, String?) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalTradeVaultColors.current
    val isEditing = existingTrade != null

    var market by remember(existingTrade) { mutableStateOf(existingTrade?.marketEnum ?: Market.INDIAN) }
    var direction by remember(existingTrade) { mutableStateOf(existingTrade?.directionEnum ?: Direction.LONG) }
    var currency by remember(existingTrade) { mutableStateOf(existingTrade?.currencyEnum ?: defaultCurrency) }
    var symbol by remember(existingTrade) { mutableStateOf(existingTrade?.symbol ?: "") }
    var entryText by remember(existingTrade) { mutableStateOf(existingTrade?.entryPrice?.toCleanString() ?: "") }
    var exitText by remember(existingTrade) { mutableStateOf(existingTrade?.exitPrice?.toCleanString() ?: "") }
    var qtyText by remember(existingTrade) { mutableStateOf(existingTrade?.quantity?.toCleanString() ?: "") }
    var feesText by remember(existingTrade) { mutableStateOf(existingTrade?.fees?.toCleanString() ?: "0") }
    var grossPnlText by remember(existingTrade) { mutableStateOf(existingTrade?.grossPnl?.toCleanString() ?: "") }
    var slText by remember(existingTrade) { mutableStateOf(existingTrade?.stopLoss?.toCleanString() ?: "") }
    var tpText by remember(existingTrade) { mutableStateOf(existingTrade?.takeProfit?.toCleanString() ?: "") }
    var manualExitReason by remember(existingTrade) { mutableStateOf(existingTrade?.exitReasonEnum) }
    var brokerName by remember(existingTrade) { mutableStateOf(existingTrade?.brokerName.orEmpty()) }
    var ticketId by remember(existingTrade) { mutableStateOf(existingTrade?.ticketId.orEmpty()) }

    // 2 Dedicated Required Options: Psychology + Setup
    var psychology by remember(existingTrade) { mutableStateOf(existingTrade?.psychology ?: "Disciplined") }
    var psychologyNote by remember(existingTrade) { mutableStateOf(existingTrade?.psychologyNote.orEmpty()) }
    var setup by remember(existingTrade) { mutableStateOf(existingTrade?.setup ?: "Breakout") }
    var notes by remember(existingTrade) { mutableStateOf(existingTrade?.notes.orEmpty()) }

    val now = remember { System.currentTimeMillis() }
    var entryDateMillis by remember(existingTrade) { mutableLongStateOf(existingTrade?.tradeDateMillis ?: now) }
    var exitDateMillis by remember(existingTrade) { mutableLongStateOf(existingTrade?.exitDateMillis ?: now) }

    var showEntryDate by remember { mutableStateOf(false) }
    var showEntryTime by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var customTagDialogKind by remember { mutableStateOf<CustomTagKind?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val entryVal = entryText.toDoubleOrNull() ?: 0.0
    val exitVal = exitText.toDoubleOrNull() ?: 0.0
    val qtyVal = qtyText.toDoubleOrNull() ?: 0.0
    val feesVal = feesText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val grossVal = grossPnlText.toDoubleOrNull()
        ?: if (entryVal > 0 && exitVal > 0 && qtyVal > 0) {
            if (direction == Direction.LONG) (exitVal - entryVal) * qtyVal else (entryVal - exitVal) * qtyVal
        } else 0.0
    val netPnlVal = grossVal - feesVal
    val derivedOutcome = Outcome.fromNetPnl(netPnlVal)

    val slVal = slText.toDoubleOrNull()
    val tpVal = tpText.toDoubleOrNull()
    val slPipsVal = remember(entryVal, slVal, symbol, market) {
        PipCalculator.distanceInPips(entryVal, slVal, symbol.ifBlank { "EUR/USD" }, market)
    }
    val tpPipsVal = remember(entryVal, tpVal, symbol, market) {
        PipCalculator.distanceInPips(entryVal, tpVal, symbol.ifBlank { "EUR/USD" }, market)
    }
    val pipUnit = remember(symbol, market) { PipCalculator.unitLabel(symbol.ifBlank { "EUR/USD" }, market) }
    val detectedExitReason = remember(direction, exitVal, slVal, tpVal, symbol, market) {
        PipCalculator.detectExitReason(direction, exitVal, slVal, tpVal, null, symbol.ifBlank { "EUR/USD" }, market)
    }
    val finalExitReason = manualExitReason ?: detectedExitReason

    val autoRR = remember(entryVal, slVal, tpVal) {
        if (entryVal > 0 && slVal != null && tpVal != null) {
            val risk = abs(entryVal - slVal)
            val reward = abs(tpVal - entryVal)
            if (risk > 0.00001) reward / risk else null
        } else null
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isEditing) "Edit Trade" else "Log New Trade",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (isEditing) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete trade", tint = semantic.loss)
                    }
                }
            }

            // Market Toggle
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                Market.entries.forEachIndexed { idx, m ->
                    SegmentedButton(
                        selected = market == m,
                        onClick = {
                            market = m
                            if (m == Market.INDIAN && currency == Currency.USD && !isEditing) currency = Currency.INR
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = Market.entries.size),
                    ) {
                        Text(m.label.substringBefore(" "))
                    }
                }
            }

            // Symbol + quick presets
            OutlinedTextField(
                value = symbol,
                onValueChange = { symbol = it.uppercase().take(30) },
                label = { Text("Instrument / Symbol *") },
                placeholder = { Text(market.suggestedSymbols.first()) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth().testTag("trade_symbol_input"),
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                market.suggestedSymbols.forEach { s ->
                    FilterChip(
                        selected = symbol == s,
                        onClick = { symbol = s },
                        label = { Text(s, style = MonoSmall) },
                    )
                }
            }

            // Direction & Currency row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1.3f)) {
                    Direction.entries.forEachIndexed { idx, d ->
                        SegmentedButton(
                            selected = direction == d,
                            onClick = { direction = d },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                        ) {
                            Text(d.label)
                        }
                    }
                }
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Currency.entries.forEach { c ->
                        FilterChip(
                            selected = currency == c,
                            onClick = { currency = c },
                            label = { Text(c.symbol) },
                        )
                    }
                }
            }

            // Entry / Exit / Quantity
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = entryText,
                    onValueChange = { entryText = it },
                    label = { Text("Entry *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("trade_entry_input"),
                )
                OutlinedTextField(
                    value = exitText,
                    onValueChange = { exitText = it },
                    label = { Text("Exit *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("trade_exit_input"),
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text(if (market == Market.FOREX) "Lots *" else "Qty *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(0.9f).testTag("trade_qty_input"),
                )
            }

            // Gross PnL + Fees
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = grossPnlText,
                    onValueChange = { grossPnlText = it },
                    label = { Text("Gross PnL (or auto)") },
                    trailingIcon = {
                        IconButton(onClick = {
                            if (entryVal > 0 && exitVal > 0 && qtyVal > 0) {
                                val calc = if (direction == Direction.LONG) (exitVal - entryVal) * qtyVal else (entryVal - exitVal) * qtyVal
                                grossPnlText = String.format(Locale.US, "%.2f", calc)
                            }
                        }) {
                            Icon(Icons.Outlined.Calculate, "Auto calculate PnL", Modifier.size(18.dp))
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1.3f).testTag("trade_gross_pnl_input"),
                )
                OutlinedTextField(
                    value = feesText,
                    onValueChange = { feesText = it },
                    label = { Text("Fees / Tax") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(0.9f),
                )
            }

            // Live Net PnL Summary banner
            val outcomeColor = when (derivedOutcome) {
                Outcome.WIN -> semantic.profit
                Outcome.LOSS -> semantic.loss
                Outcome.BREAKEVEN -> semantic.neutral
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = outcomeColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, outcomeColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "NET PNL • ${derivedOutcome.label.uppercase()}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = outcomeColor,
                    )
                    Text(
                        text = formatMoney(netPnlVal, currency, showSign = true),
                        style = MonoMedium.copy(fontWeight = FontWeight.Bold),
                        color = outcomeColor,
                    )
                }
            }

            // Date & Time row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showEntryDate = true },
                    modifier = Modifier.weight(1.2f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(dateFmt.format(Date(entryDateMillis)), style = MonoSmall)
                }
                OutlinedButton(
                    onClick = { showEntryTime = true },
                    modifier = Modifier.weight(0.9f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Outlined.Schedule, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(timeFmt.format(Date(entryDateMillis)), style = MonoSmall)
                }
            }

            // Stop Loss / Take Profit (auto R:R)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = slText,
                    onValueChange = { slText = it },
                    label = { Text("Stop Loss") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = tpText,
                    onValueChange = { tpText = it },
                    label = { Text("Take Profit") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }
            if (slPipsVal != null || tpPipsVal != null || autoRR != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (slPipsVal != null) {
                        Text(
                            text = String.format(Locale.US, "SL: %.1f %s", slPipsVal, pipUnit),
                            style = MonoSmall,
                            color = semantic.loss,
                        )
                    }
                    if (tpPipsVal != null) {
                        Text(
                            text = String.format(Locale.US, "TP: %.1f %s", tpPipsVal, pipUnit),
                            style = MonoSmall,
                            color = semantic.profit,
                        )
                    }
                    if (autoRR != null) {
                        Text(
                            text = String.format(Locale.US, "R:R 1:%.2f", autoRR),
                            style = MonoSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Exit Reason selector (auto-detected from SL/TP)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Exit Trigger (auto: ${detectedExitReason.label})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ExitReason.entries.forEach { reason ->
                        FilterChip(
                            selected = finalExitReason == reason,
                            onClick = { manualExitReason = reason },
                            label = { Text(reason.label) },
                        )
                    }
                }
            }

            // Optional Broker & Ticket ID
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = brokerName,
                    onValueChange = { brokerName = it.take(60) },
                    label = { Text("Broker (optional)") },
                    placeholder = { Text("MT5, Zerodha...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = ticketId,
                    onValueChange = { ticketId = it.take(80) },
                    label = { Text("Ticket ID (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            // OPTION 1: PSYCHOLOGY
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Psychology, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Text(
                                text = "1. Trading Psychology",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        TextButton(onClick = { customTagDialogKind = CustomTagKind.PSYCHOLOGY }) {
                            Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                            Text("Custom")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        psychologyOptions.forEach { item ->
                            val sentColor = when (TradingPresets.sentimentFor(item)) {
                                PsychSentiment.POSITIVE -> PsychPositive
                                PsychSentiment.NEUTRAL -> PsychNeutral
                                PsychSentiment.CAUTION -> PsychCaution
                                PsychSentiment.NEGATIVE -> PsychNegative
                            }
                            FilterChip(
                                selected = psychology == item,
                                onClick = { psychology = item },
                                label = { Text(item) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = sentColor.copy(alpha = 0.2f),
                                    selectedLabelColor = sentColor,
                                ),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = psychologyNote,
                        onValueChange = { psychologyNote = it.take(500) },
                        label = { Text("Mindset note (optional)") },
                        placeholder = { Text("How were you feeling before entering?") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // OPTION 2: SETUP
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.TrendingUp, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                            Text(
                                text = "2. Trade Setup / Strategy",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        TextButton(onClick = { customTagDialogKind = CustomTagKind.SETUP }) {
                            Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                            Text("Custom")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        setupOptions.forEach { item ->
                            FilterChip(
                                selected = setup == item,
                                onClick = { setup = item },
                                label = { Text(item) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                            )
                        }
                    }
                }
            }

            // General Trade Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(1000) },
                label = { Text("Trade Review / Lesson Learned") },
                placeholder = { Text("What went well or what should you improve?") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = {
                    val cleanSymbol = symbol.trim().uppercase()
                    if (cleanSymbol.isEmpty()) {
                        validationError = "Please enter an instrument symbol (e.g., EUR/USD, NIFTY 50, BTC/USDT)."
                        return@Button
                    }
                    if (entryVal <= 0.0 || exitVal <= 0.0 || qtyVal <= 0.0) {
                        validationError = "Entry price, exit price, and quantity must be greater than 0."
                        return@Button
                    }
                    validationError = null
                    val finalExitMs = exitDateMillis.coerceAtLeast(entryDateMillis)
                    val trade = Trade(
                        symbol = cleanSymbol,
                        market = market.name,
                        direction = direction.name,
                        entryPrice = entryVal,
                        exitPrice = exitVal,
                        quantity = qtyVal,
                        fees = feesVal,
                        grossPnl = grossVal,
                        netPnl = netPnlVal,
                        currency = currency.name,
                        outcome = derivedOutcome.name,
                        psychology = psychology,
                        psychologyNote = psychologyNote.takeIf { it.isNotBlank() },
                        setup = setup,
                        riskRewardRatio = autoRR,
                        stopLoss = slVal?.takeIf { it >= 0.0 },
                        takeProfit = tpVal?.takeIf { it >= 0.0 },
                        slPips = slPipsVal,
                        tpPips = tpPipsVal,
                        exitReason = finalExitReason.name,
                        brokerName = brokerName.trim().takeIf { it.isNotEmpty() },
                        ticketId = ticketId.trim().takeIf { it.isNotEmpty() },
                        tradeDateMillis = entryDateMillis,
                        exitDateMillis = finalExitMs,
                        notes = notes.takeIf { it.isNotBlank() },
                    )
                    onSave(trade, existingTrade?.id)
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_trade_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(
                    text = if (isSaving) "Syncing to Cloud..." else if (isEditing) "Update Trade" else "Save Trade",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }

    if (showEntryDate) {
        SimpleDatePickerDialog(
            initialMillis = entryDateMillis,
            onDismiss = { showEntryDate = false },
            onSelected = { newDate ->
                entryDateMillis = mergeDateKeepingTime(newDate, entryDateMillis)
                if (exitDateMillis < entryDateMillis) exitDateMillis = entryDateMillis
                showEntryDate = false
            },
        )
    }
    if (showEntryTime) {
        SimpleTimePickerDialog(
            initialMillis = entryDateMillis,
            onDismiss = { showEntryTime = false },
            onSelected = { h, m ->
                entryDateMillis = mergeTimeKeepingDate(entryDateMillis, h, m)
                if (exitDateMillis < entryDateMillis) exitDateMillis = entryDateMillis
                showEntryTime = false
            },
        )
    }
    if (showDeleteConfirm && existingTrade != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete trade?") },
            text = { Text("This will permanently remove ${existingTrade.symbol} from your cloud journal.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(existingTrade.id)
                }) {
                    Text("Delete", color = semantic.loss)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
    if (customTagDialogKind != null) {
        val kind = customTagDialogKind!!
        var input by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { customTagDialogKind = null },
            title = { Text(if (kind == CustomTagKind.PSYCHOLOGY) "Add Custom Psychology" else "Add Custom Setup") },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(40) },
                    label = { Text("Label") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = input.trim()
                    if (clean.isNotEmpty()) {
                        onAddCustomTag(kind, clean)
                        if (kind == CustomTagKind.PSYCHOLOGY) psychology = clean else setup = clean
                    }
                    customTagDialogKind = null
                }) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { customTagDialogKind = null }) { Text("Cancel") }
            },
        )
    }
}

private fun Double.toCleanString(): String =
    if (this == 0.0) "0" else String.format(Locale.US, "%.6f", this).trimEnd('0').trimEnd('.')
