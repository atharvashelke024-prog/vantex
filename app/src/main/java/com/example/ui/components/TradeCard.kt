package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Direction
import com.example.model.ExitReason
import com.example.model.Market
import com.example.model.Outcome
import com.example.model.PipCalculator
import com.example.model.PsychSentiment
import com.example.model.Trade
import com.example.model.TradingPresets
import com.example.model.formatMoney
import com.example.model.formatPrice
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TradeCard(
    trade: Trade,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlightBadge: String? = null,
) {
    val semantic = LocalTradeVaultColors.current
    val dateFmt = remember { SimpleDateFormat("dd MMM • HH:mm", Locale.getDefault()) }

    val outcomeColor = when (trade.outcomeEnum) {
        Outcome.WIN -> semantic.profit
        Outcome.LOSS -> semantic.loss
        Outcome.BREAKEVEN -> semantic.neutral
    }
    val marketColor = when (trade.marketEnum) {
        Market.FOREX -> semantic.forex
        Market.INDIAN -> semantic.indian
        Market.CRYPTO -> semantic.crypto
    }
    val psychColor = when (TradingPresets.sentimentFor(trade.psychology)) {
        PsychSentiment.POSITIVE -> PsychPositive
        PsychSentiment.NEUTRAL -> PsychNeutral
        PsychSentiment.CAUTION -> PsychCaution
        PsychSentiment.NEGATIVE -> PsychNegative
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("trade_card_${trade.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // Left vertical outcome indicator bar
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(outcomeColor),
            )
            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = trade.symbol,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        // Market Badge
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = marketColor.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = trade.marketEnum.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = marketColor,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                        // Direction Badge
                        val isLong = trade.directionEnum == Direction.LONG
                        val dirColor = if (isLong) semantic.profit else semantic.loss
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = dirColor.copy(alpha = 0.14f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (isLong) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                    contentDescription = trade.directionEnum.label,
                                    tint = dirColor,
                                    modifier = Modifier.size(11.dp),
                                )
                                Text(
                                    text = if (isLong) "L" else "S",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = dirColor,
                                )
                            }
                        }
                    }

                    Text(
                        text = formatMoney(trade.netPnl, trade.currencyEnum, showSign = true),
                        style = MonoMedium.copy(fontWeight = FontWeight.Bold),
                        color = outcomeColor,
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${formatPrice(trade.entryPrice)} → ${formatPrice(trade.exitPrice)}  •  ${dateFmt.format(Date(trade.tradeDateMillis))}",
                        style = MonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (trade.fees > 0.0) {
                        Text(
                            text = "Fee ${formatMoney(trade.fees, trade.currencyEnum, showSign = false)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // 2 Dedicated Tags: Setup + Psychology (+ optional sort badge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TagPill(
                        label = trade.setup,
                        icon = Icons.Outlined.TrendingUp,
                        accent = MaterialTheme.colorScheme.secondary,
                    )
                    TagPill(
                        label = trade.psychology,
                        icon = Icons.Outlined.Psychology,
                        accent = psychColor,
                    )
                    if (trade.riskRewardRatio != null && trade.riskRewardRatio > 0.0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = String.format(Locale.US, "1:%.1f R:R", trade.riskRewardRatio),
                                style = MonoSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    trade.exitReasonEnum?.let { reason ->
                        val rColor = when (reason) {
                            ExitReason.TP_HIT -> semantic.profit
                            ExitReason.SL_HIT -> semantic.loss
                            ExitReason.TRAILING_SL -> MaterialTheme.colorScheme.tertiary
                            else -> semantic.neutral
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = rColor.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = reason.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = rColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (trade.slPips != null || trade.tpPips != null) {
                        val unit = PipCalculator.unitLabel(trade.symbol, trade.marketEnum)
                        val pipsText = buildString {
                            if (trade.slPips != null) append("SL ${String.format(Locale.US, "%.1f", trade.slPips)}")
                            if (trade.slPips != null && trade.tpPips != null) append(" / ")
                            if (trade.tpPips != null) append("TP ${String.format(Locale.US, "%.1f", trade.tpPips)}")
                            append(" $unit")
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = pipsText,
                                style = MonoSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (!trade.brokerName.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = trade.brokerName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (!highlightBadge.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = highlightBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TagPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.13f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
