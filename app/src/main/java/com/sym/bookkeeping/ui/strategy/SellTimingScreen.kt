package com.sym.bookkeeping.ui.strategy

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sym.bookkeeping.data.BuyDayClose
import com.sym.bookkeeping.data.SellTiming
import com.sym.bookkeeping.data.StockRole

@Composable
fun SellTimingScreen() {
    var roleName by rememberSaveable { mutableStateOf(StockRole.CorePopular.name) }
    var closeName by rememberSaveable { mutableStateOf(BuyDayClose.LimitOrRed.name) }
    val role = StockRole.entries.firstOrNull { it.name == roleName } ?: StockRole.CorePopular
    val allowedCloses = SellTiming.closesFor(role)
    val close = allowedCloses.firstOrNull { it.name == closeName } ?: allowedCloses.first()
    val plan = SellTiming.plan(role, close)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SellTiming.premise.forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text("总表", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        SellTiming.summaryRows.forEach { row ->
            Text(
                text = "· $row",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SellTiming.clocks.forEach { rule ->
            Text(
                text = "${rule.name}：${rule.body}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = SellTiming.orderRule,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text("标的角色", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        ChipRow(items = StockRole.entries.map { it.name to it.label }, selected = role.name) {
            roleName = it
            val next = SellTiming.closesFor(
                StockRole.entries.firstOrNull { r -> r.name == it } ?: StockRole.CorePopular
            ).first()
            closeName = next.name
        }
        Text(
            text = role.hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text("买入当日", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        ChipRow(items = allowedCloses.map { it.name to it.label }, selected = close.name) {
            closeName = it
        }
        Text(
            text = close.hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = plan.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                PlanBlock(title = "关注", body = plan.watch)
                PlanBlock(title = "怎么卖", body = plan.sell)
                PlanBlock(title = "补充", body = plan.note)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ChipRow(
    items: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (name, label) ->
            FilterChip(
                selected = selected == name,
                onClick = { onSelect(name) },
                label = { Text(label) }
            )
        }
    }
}

@Composable
private fun PlanBlock(title: String, body: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(text = body, style = MaterialTheme.typography.bodyMedium)
    }
}
