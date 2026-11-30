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
import com.sym.bookkeeping.data.BuySeal
import com.sym.bookkeeping.data.NextOpen
import com.sym.bookkeeping.data.SellTiming

@Composable
fun SellTimingScreen() {
    var buyName by rememberSaveable { mutableStateOf(BuySeal.Strong.name) }
    var openName by rememberSaveable { mutableStateOf(NextOpen.Flat.name) }
    val buy = BuySeal.entries.firstOrNull { it.name == buyName } ?: BuySeal.Strong
    val open = NextOpen.entries.firstOrNull { it.name == openName } ?: NextOpen.Flat
    val plan = SellTiming.plan(buy, open)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "断板反包。买入当天按封单、封板时间、开板回封次数三条一起看，再对第二天开盘。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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

        Text("买入当天", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        ChipRow(items = BuySeal.entries.map { it.name to it.label }, selected = buy.name) {
            buyName = it
        }
        Text(
            text = buy.hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text("第二天开盘", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        ChipRow(items = NextOpen.entries.map { it.name to it.label }, selected = open.name) {
            openName = it
        }
        Text(
            text = open.hint,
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
                    text = "${buy.label} · ${open.label}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                PlanBlock(title = "关注", body = plan.watch)
                PlanBlock(title = "怎么卖", body = plan.sell)
                PlanBlock(title = "放大利润", body = plan.extend)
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
