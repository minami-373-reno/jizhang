package com.qingjizhang.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingjizhang.app.data.Categories
import com.qingjizhang.app.data.Direction
import com.qingjizhang.app.data.Money
import com.qingjizhang.app.data.Txn

// 环形图数据
data class CatSlice(val name: String, val color: Color, val cents: Long)

@Composable
fun HomeScreen(txns: List<Txn>, onOpenTxn: (Txn) -> Unit) {
    val now = System.currentTimeMillis()
    val (start, end) = Money.monthRange(now)
    val monthTxns = remember(txns) { txns.filter { it.occurredAt in start until end } }

    // 净额统计：已退款交易不计入支出
    val monthExpense = monthTxns.filter { it.direction == Direction.EXPENSE }.sumOf { it.netCents }
    val monthIncome = monthTxns.filter { it.direction == Direction.INCOME }.sumOf { it.netCents }
    val balance = monthIncome - monthExpense

    // 分类占比（按净额）
    val slices = remember(monthTxns) {
        val map = LinkedHashMap<String, Long>()
        monthTxns.filter { it.direction == Direction.EXPENSE && it.netCents > 0 }
            .forEach { t -> map[t.categoryId] = (map[t.categoryId] ?: 0L) + t.netCents }
        map.entries.sortedByDescending { it.value }.map { (cid, cents) ->
            val c = Categories.byId(cid)
            CatSlice(c.name, Color(c.colorArgb), cents)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 110.dp)
    ) {
        Spacer(Modifier.height(6.dp))
        Text("本月支出", fontSize = 12.5.sp, color = Ink3, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("¥", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink2)
            Spacer(Modifier.width(4.dp))
            AnimatedAmount(monthExpense.toFloat() / 100f, fontSize = 44, weight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(4.dp))
        Text(Money.fmtMonth(now), fontSize = 12.sp, color = Ink3)

        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("本月收入", "+¥ " + Money.formatCents(monthIncome), Green, Modifier.weight(1f))
            StatCard("结余", "¥ " + Money.formatCents(balance), Accent, Modifier.weight(1f))
        }

        Spacer(Modifier.height(16.dp))
        CategoryDonut(slices, Modifier.fillMaxWidth())

        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("最近流水", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.weight(1f))
            Text("全部 ›", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Accent)
        }
        Spacer(Modifier.height(12.dp))
        if (monthTxns.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                Text("还没有账，付一笔试试，或点下方 + 手动记一笔", fontSize = 12.5.sp, color = Ink3, textAlign = TextAlign.Center)
            }
        } else {
            monthTxns.take(5).forEachIndexed { i, t ->
                if (i > 0) Spacer(Modifier.height(9.dp))
                TxnRow(t) { onOpenTxn(t) }
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CardColor)
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Column {
            Text(title, fontSize = 11.sp, color = Ink3, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = valueColor)
        }
    }
}

@Composable
private fun AnimatedAmount(value: Float, fontSize: Int, weight: FontWeight) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(value) { anim.animateTo(value, tween(700)) }
    Text(
        Money.formatCents((anim.value * 100).toLong()),
        fontSize = fontSize.sp,
        fontWeight = weight,
        color = Ink,
        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
    )
}

@Composable
private fun CategoryDonut(slices: List<CatSlice>, modifier: Modifier = Modifier) {
    val total = slices.sumOf { it.cents }.coerceAtLeast(1L)
    val anim = remember { Animatable(0f) }
    LaunchedEffect(slices) { anim.animateTo(1f, tween(900)) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(CardColor)
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(126.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(126.dp)) {
                    val stroke = 14.dp.toPx()
                    val pad = stroke / 2
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    // 底环
                    drawArc(
                        color = LineColor, startAngle = -90f, sweepAngle = 360f, useCenter = false,
                        topLeft = Offset(pad, pad), size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    if (slices.isEmpty()) return@Canvas
                    var race = 0f
                    slices.forEach { s ->
                        val sweep = if (total > 0) 360f * s.cents / total else 0f
                        val from = race
                        val to = (race + sweep) * anim.value
                        val drawSweep = (to - from).coerceAtLeast(0f)
                        if (drawSweep > 0.1f) {
                            drawArc(
                                color = s.color, startAngle = -90f + from,
                                sweepAngle = drawSweep, useCenter = false,
                                topLeft = Offset(pad, pad), size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Butt)
                            )
                        }
                        race += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("分类", fontSize = 10.5.sp, color = Ink3, fontWeight = FontWeight.SemiBold)
                    Text("${slices.size}", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (slices.isEmpty()) {
                    Text("本月暂无支出", fontSize = 12.sp, color = Ink3)
                } else {
                    slices.take(5).forEach { s ->
                        val pct = Math.round(s.cents * 100.0 / total)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(RoundedCornerShape(3.dp)).background(s.color))
                            Spacer(Modifier.width(8.dp))
                            Text(s.name, fontSize = 12.sp, color = Ink2, modifier = Modifier.weight(1f))
                            Text("$pct%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Ink)
                        }
                    }
                }
            }
        }
    }
}
