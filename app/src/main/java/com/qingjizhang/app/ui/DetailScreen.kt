package com.qingjizhang.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingjizhang.app.data.Direction
import com.qingjizhang.app.data.Money
import com.qingjizhang.app.data.Txn

@Composable
fun DetailScreen(txns: List<Txn>, onOpenTxn: (Txn) -> Unit) {
    // 按日分组
    val grouped = remember(txns) {
        val map = LinkedHashMap<String, MutableList<Txn>>()
        txns.sortedByDescending { it.occurredAt }.forEach { t ->
            val k = Money.fmtDayKey(t.occurredAt)
            map.getOrPut(k) { ArrayList() }.add(t)
        }
        map.toList()
    }

    if (grouped.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("还没有流水记录", fontSize = 13.sp, color = Ink3)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp, end = 20.dp, top = 8.dp, bottom = 110.dp
        )
    ) {
        grouped.forEach { (dayKey, list) ->
            item(key = "header_$dayKey") {
                val dayExpense = list.filter { it.direction == Direction.EXPENSE }.sumOf { it.netCents }
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(dayLabel(dayKey), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Ink2)
                    Spacer(Modifier.weight(1f))
                    Text("支出 ¥${Money.formatCents(dayExpense)}", fontSize = 11.5.sp, color = Ink3, fontWeight = FontWeight.SemiBold)
                }
            }
            items(list, key = { it.id }) { t ->
                TxnRow(t) { onOpenTxn(t) }
                Spacer(Modifier.height(9.dp))
            }
        }
    }
}

private fun dayLabel(dayKey: String): String {
    // yyyy-MM-dd → MM月dd日
    val parts = dayKey.split("-")
    if (parts.size == 3) return "${parts[1]}月${parts[2]}日"
    return dayKey
}
