package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BiometricAuthHelper
import com.example.data.TaxReportExporter
import com.example.model.AnalyticsEngine
import com.example.model.Currency
import com.example.model.CustomTag
import com.example.model.CustomTagKind
import com.example.model.DateRangePreset
import com.example.model.TimeRange
import com.example.model.Trade
import com.example.model.UserProfile
import com.example.model.formatMoney
import com.example.ui.theme.LocalTradeVaultColors
import com.example.ui.theme.MonoSmall
import com.example.ui.theme.ThemeMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    userEmail: String?,
    profile: UserProfile,
    allTrades: List<Trade>,
    customTags: List<CustomTag>,
    themeMode: ThemeMode,
    biometricEnabled: Boolean,
    onChangeTheme: (ThemeMode) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onUpdateProfile: (displayName: String, currency: Currency, startingBalance: Double) -> Unit,
    onAddCustomTag: (CustomTagKind, String) -> Unit,
    onDeleteCustomTag: (String) -> Unit,
    onMessage: (String) -> Unit,
    onOpenBrokerImport: () -> Unit,
    onOpenShareApp: () -> Unit,
    onBackClick: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBackClick)
    val context = LocalContext.current
    val semantic = LocalTradeVaultColors.current
    val biometricCap = remember(context) { BiometricAuthHelper.checkCapability(context) }

    var nameInput by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var selectedCurrency by remember(profile.defaultCurrency) { mutableStateOf(profile.currencyEnum) }
    var balanceInput by remember(profile.startingBalance) {
        mutableStateOf(String.format(Locale.US, "%.0f", profile.startingBalance))
    }

    // Tax report range selector
    val thisYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    var taxRangeLabel by remember { mutableStateOf("FY $thisYear-${(thisYear + 1).toString().takeLast(2)}") }
    var taxRange by remember { mutableStateOf(TimeRange.indianFinancialYear(thisYear)) }
    val taxTrades = remember(allTrades, taxRange) { AnalyticsEngine.filterByTimeRange(allTrades, taxRange) }
    val taxStats = remember(taxTrades) { AnalyticsEngine.compute(taxTrades) }

    var newSetupTag by remember { mutableStateOf("") }
    var newPsychTag by remember { mutableStateOf("") }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            TaxReportExporter.writeCsvToUri(context, uri, taxTrades, taxRange, selectedCurrency)
                .onSuccess { onMessage("Tax CSV saved to device") }
                .onFailure { onMessage(it.message ?: "Failed to save CSV") }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("settings_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        // Google Cloud Sync Profile Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = profile.displayName.take(1).uppercase().ifEmpty { "T" },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName.ifEmpty { "Trader" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.CloudDone, null, tint = semantic.profit, modifier = Modifier.size(14.dp))
                            Text(
                                text = "${allTrades.size} trades synced across devices",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.profit,
                            )
                        }
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button"),
                    ) {
                        Icon(Icons.Outlined.Logout, "Sign out", tint = semantic.loss)
                    }
                }
            }
        }

        // BROKER DATA IMPORT CARD
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.UploadFile, null, tint = MaterialTheme.colorScheme.secondary)
                        Column {
                            Text(
                                text = "Import MT5 / Broker History",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Auto-fill Entry, Exit, SL/TP, pips, exit trigger & PnL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Button(
                        onClick = onOpenBrokerImport,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_import_broker_button"),
                    ) {
                        Icon(Icons.Outlined.UploadFile, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Import Trade History")
                    }
                }
            }
        }

        // SHARE & REFER APP CARD
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.profit.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().testTag("settings_share_app_card"),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(semantic.profit.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Share, null, tint = semantic.profit, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Share Vantex",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Share the app with others using a link",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Button(
                        onClick = onOpenShareApp,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_share_app_button"),
                    ) {
                        Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share App")
                    }
                }
            }
        }

        // TAX REPORT EXPORT CARD
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Description, null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = "Tax Report Export",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Export realized PnL, brokerage & fees for tax filing",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val fyCurrLabel = "FY $thisYear-${(thisYear + 1).toString().takeLast(2)}"
                        val fyPrevLabel = "FY ${thisYear - 1}-${thisYear.toString().takeLast(2)}"
                        val cyLabel = "CY $thisYear"
                        val allLabel = "All Time"
                        listOf(
                            fyCurrLabel to TimeRange.indianFinancialYear(thisYear),
                            fyPrevLabel to TimeRange.indianFinancialYear(thisYear - 1),
                            cyLabel to TimeRange.calendarYear(thisYear),
                            "Last 30D" to TimeRange.fromPreset(DateRangePreset.DAYS_30),
                            allLabel to TimeRange.fromPreset(DateRangePreset.ALL),
                        ).forEach { (label, range) ->
                            FilterChip(
                                selected = taxRangeLabel == label,
                                onClick = {
                                    taxRangeLabel = label
                                    taxRange = range
                                },
                                label = { Text(label) },
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TaxRow("Trades Included", "${taxStats.totalTrades}")
                            TaxRow("Gross Profit", formatMoney(taxStats.grossProfit, selectedCurrency, showSign = false), semantic.profit)
                            TaxRow("Gross Loss", formatMoney(-taxStats.grossLoss, selectedCurrency, showSign = true), semantic.loss)
                            TaxRow("Total Fees / Brokerage", formatMoney(taxStats.totalFees, selectedCurrency, showSign = false))
                            TaxRow(
                                "Net Taxable PnL",
                                formatMoney(taxStats.netPnl, selectedCurrency, showSign = true),
                                if (taxStats.netPnl >= 0) semantic.profit else semantic.loss,
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                TaxReportExporter.exportCsvAndShare(context, taxTrades, taxRange, selectedCurrency)
                                    .onFailure { onMessage(it.message ?: "CSV export failed") }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_csv_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Outlined.Description, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                TaxReportExporter.exportPdfAndShare(context, taxTrades, taxRange, selectedCurrency)
                                    .onFailure { onMessage(it.message ?: "PDF export failed") }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_pdf_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share PDF")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                            saveCsvLauncher.launch("Vantex_Tax_$stamp.csv")
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Outlined.SaveAlt, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save CSV to Device")
                    }
                }
            }
        }

        // Security & Appearance Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Security & Appearance",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Fingerprint, null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Biometric Login Lock", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = biometricCap.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = biometricEnabled,
                            onCheckedChange = { wantEnable ->
                                if (wantEnable && !biometricCap.canAuthenticate) {
                                    onMessage(biometricCap.description)
                                } else {
                                    onToggleBiometric(wantEnable)
                                }
                            },
                            modifier = Modifier.testTag("biometric_lock_switch"),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Theme Mode", style = MaterialTheme.typography.titleSmall)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = themeMode == mode,
                                    onClick = { onChangeTheme(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = ThemeMode.entries.size),
                                ) {
                                    Text(mode.label)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Account Preferences Card (cloud synced)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Account Preferences",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(100) },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = balanceInput,
                        onValueChange = { balanceInput = it },
                        label = { Text("Starting Balance (${selectedCurrency.symbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Currency.entries.forEach { c ->
                            FilterChip(
                                selected = selectedCurrency == c,
                                onClick = { selectedCurrency = c },
                                label = { Text(c.label) },
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val bal = balanceInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: profile.startingBalance
                            onUpdateProfile(nameInput, selectedCurrency, bal)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Save Preferences")
                    }
                }
            }
        }

        // Custom Setups & Psychology Manager
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Custom Setups & Psychology",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    CustomTagAddRow(
                        label = "New custom psychology...",
                        value = newPsychTag,
                        onValueChange = { newPsychTag = it.take(40) },
                        onAdd = {
                            onAddCustomTag(CustomTagKind.PSYCHOLOGY, newPsychTag)
                            newPsychTag = ""
                        },
                    )
                    CustomTagAddRow(
                        label = "New custom setup...",
                        value = newSetupTag,
                        onValueChange = { newSetupTag = it.take(40) },
                        onAdd = {
                            onAddCustomTag(CustomTagKind.SETUP, newSetupTag)
                            newSetupTag = ""
                        },
                    )
                    if (customTags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            customTags.forEach { tag ->
                                InputChip(
                                    selected = false,
                                    onClick = {},
                                    label = {
                                        Text("${if (tag.kindEnum == CustomTagKind.SETUP) "Setup" else "Psych"}: ${tag.label}")
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { onDeleteCustomTag(tag.id) }) {
                                            Icon(Icons.Outlined.Close, "Remove tag", Modifier.size(16.dp))
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

@Composable
private fun TaxRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoSmall.copy(fontWeight = FontWeight.Bold), color = valueColor)
    }
}

@Composable
private fun CustomTagAddRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onAdd: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(label) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = onAdd,
            enabled = value.trim().isNotEmpty(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(52.dp),
        ) {
            Icon(Icons.Outlined.Add, "Add custom tag")
        }
    }
}
