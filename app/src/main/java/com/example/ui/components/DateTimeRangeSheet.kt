package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.DateRangePreset
import com.example.model.TimeRange
import com.example.model.Trade
import com.example.ui.theme.LocalTradeVaultColors
import com.example.ui.theme.MonoSmall
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DateTimeRangeSheet(
    currentRange: TimeRange,
    allTrades: List<Trade>,
    onApplyPreset: (DateRangePreset) -> Unit,
    onApplyCustomRange: (startMillis: Long, endMillis: Long) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Win Rate Date & Time Range",
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalTradeVaultColors.current

    var startMillis by remember(currentRange) { mutableLongStateOf(currentRange.startMillis.takeIf { it > 0L } ?: TimeRange.defaultStartMillis(DateRangePreset.DAYS_30)) }
    var endMillis by remember(currentRange) { mutableLongStateOf(currentRange.endMillis) }

    var showStartDate by remember { mutableStateOf(false) }
    var showStartTime by remember { mutableStateOf(false) }
    var showEndDate by remember { mutableStateOf(false) }
    var showEndTime by remember { mutableStateOf(false) }

    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val previewCount = remember(startMillis, endMillis, allTrades) {
        allTrades.count { it.tradeDateMillis in startMillis..endMillis }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Pick a quick window or exact start & end date + time for win-rate calculation.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(16.dp))

            // Quick presets
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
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
                        selected = currentRange.preset == preset,
                        onClick = {
                            onApplyPreset(preset)
                            onDismiss()
                        },
                        label = { Text(preset.label) },
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "CUSTOM DAY & TIME WINDOW",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(10.dp))

            // Start row
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "From (Start)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showStartDate = true },
                            modifier = Modifier.weight(1.3f).height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(dateFmt.format(Date(startMillis)), style = MonoSmall)
                        }
                        OutlinedButton(
                            onClick = { showStartTime = true },
                            modifier = Modifier.weight(0.9f).height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Outlined.Schedule, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(timeFmt.format(Date(startMillis)), style = MonoSmall)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // End row
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "To (End)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showEndDate = true },
                            modifier = Modifier.weight(1.3f).height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(dateFmt.format(Date(endMillis)), style = MonoSmall)
                        }
                        OutlinedButton(
                            onClick = { showEndTime = true },
                            modifier = Modifier.weight(0.9f).height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Outlined.Schedule, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(timeFmt.format(Date(endMillis)), style = MonoSmall)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$previewCount trade${if (previewCount == 1) "" else "s"} in custom window",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Button(
                    onClick = {
                        onApplyCustomRange(startMillis, endMillis)
                        onDismiss()
                    },
                    enabled = endMillis >= startMillis,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("apply_custom_range_button"),
                ) {
                    Text("Apply Range")
                }
            }
            if (endMillis < startMillis) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "End time must be after start time.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    if (showStartDate) {
        SimpleDatePickerDialog(
            initialMillis = startMillis,
            onDismiss = { showStartDate = false },
            onSelected = { newDate ->
                startMillis = mergeDateKeepingTime(newDate, startMillis)
                showStartDate = false
            },
        )
    }
    if (showEndDate) {
        SimpleDatePickerDialog(
            initialMillis = endMillis,
            onDismiss = { showEndDate = false },
            onSelected = { newDate ->
                endMillis = mergeDateKeepingTime(newDate, endMillis)
                showEndDate = false
            },
        )
    }
    if (showStartTime) {
        SimpleTimePickerDialog(
            initialMillis = startMillis,
            onDismiss = { showStartTime = false },
            onSelected = { h, m ->
                startMillis = mergeTimeKeepingDate(startMillis, h, m)
                showStartTime = false
            },
        )
    }
    if (showEndTime) {
        SimpleTimePickerDialog(
            initialMillis = endMillis,
            onDismiss = { showEndTime = false },
            onSelected = { h, m ->
                endMillis = mergeTimeKeepingDate(endMillis, h, m)
                showEndTime = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleDatePickerDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onSelected: (Long) -> Unit,
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = localToUtcDatePickerMillis(initialMillis))
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val picked = state.selectedDateMillis ?: return@TextButton
                onSelected(utcDatePickerMillisToLocal(picked))
            }) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    ) {
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleTimePickerDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onSelected: (hour: Int, minute: Int) -> Unit,
) {
    val cal = remember(initialMillis) { Calendar.getInstance().apply { timeInMillis = initialMillis } }
    val state = rememberTimePickerState(
        initialHour = cal.get(Calendar.HOUR_OF_DAY),
        initialMinute = cal.get(Calendar.MINUTE),
        is24Hour = true,
    )
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Time") },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onSelected(state.hour, state.minute) }) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

fun mergeDateKeepingTime(dateMillis: Long, timeSourceMillis: Long): Long {
    val dCal = Calendar.getInstance().apply { timeInMillis = dateMillis }
    val tCal = Calendar.getInstance().apply { timeInMillis = timeSourceMillis }
    dCal.set(Calendar.HOUR_OF_DAY, tCal.get(Calendar.HOUR_OF_DAY))
    dCal.set(Calendar.MINUTE, tCal.get(Calendar.MINUTE))
    dCal.set(Calendar.SECOND, 0)
    dCal.set(Calendar.MILLISECOND, 0)
    return dCal.timeInMillis
}

fun mergeTimeKeepingDate(dateSourceMillis: Long, hour: Int, minute: Int): Long {
    return Calendar.getInstance().apply {
        timeInMillis = dateSourceMillis
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun localToUtcDatePickerMillis(localMillis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = localMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

private fun utcDatePickerMillisToLocal(utcMillis: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    return Calendar.getInstance().apply {
        clear()
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}
