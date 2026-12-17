package com.qingjizhang.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingjizhang.app.data.Categories
import com.qingjizhang.app.data.Direction
import com.qingjizhang.app.data.Money

@Composable
fun AddScreen(onSave: (amountCents: Long, direction: Direction, categoryId: String, merchant: String) -> Unit, onDone: () -> Unit) {
    var expense by remember { mutableStateOf(true) }
    var amountText by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf("food") }
    var merchant by remember { mutableStateOf("") }

    val canSave = amountText.toDoubleOrNull()?.let { it > 0 } == true

    Column(
        Modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(CardColor).clickable { onDone() },
                contentAlignment = Alignment.Center
            ) { Text("✕", fontSize = 15.sp, color = Ink2) }
            Spacer(Modifier.weight(1f))
            Text("记一笔", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.weight(1f))
            Text(
                "保存",
                fontSize = 13.sp, fontWeight = FontWeight.Bold,
                color = if (canSave) Accent else Ink3,
                modifier = Modifier.clickable(enabled = canSave) {
                    val cents = Money.parseYuanToCents(amountText) ?: return@clickable
                    onSave(cents, if (expense) Direction.EXPENSE else Direction.INCOME, categoryId, merchant.ifBlank { "手动记账" })
                }
            )
        }

        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardColor).padding(4.dp)
        ) {
            SegItem("支出", expense, Modifier.weight(1f)) { expense = true }
            SegItem("收入", !expense, Modifier.weight(1f)) { expense = false }
        }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("¥", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink2)
            Spacer(Modifier.width(4.dp))
            Box(Modifier.width(180.dp)) {
                BasicTextField(
                    value = amountText,
                    onValueChange = { v ->
                        if (v.matches(Regex("""\d{0,7}(\.\d{0,2})?"""))) amountText = v
                    },
                    textStyle = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, color = Ink, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(Accent),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (amountText.isEmpty()) {
                    Text("0.00", fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, color = Ink3, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardColor).padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            BasicTextField(
                value = merchant,
                onValueChange = { merchant = it.take(20) },
                textStyle = TextStyle(fontSize = 13.sp, color = Ink),
                cursorBrush = SolidColor(Accent),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (merchant.isEmpty()) Text("商户/备注（可空）", fontSize = 13.sp, color = Ink3)
        }

        Spacer(Modifier.height(14.dp))
        // 分类网格 4 列
        val cats = Categories.all
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            cats.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { c ->
                        val on = c.id == categoryId
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(CardColor)
                                .then(if (on) Modifier.border(2.dp, Accent, RoundedCornerShape(16.dp)) else Modifier)
                                .clickable { categoryId = c.id }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Color(c.colorArgb).copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) { Text(c.emoji, fontSize = 16.sp) }
                            Spacer(Modifier.height(5.dp))
                            Text(c.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (on) Accent else Ink2)
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        Spacer(Modifier.weight(1f))
        // 数字键盘
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "0", "⌫")
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            keys.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { k ->
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(15.dp))
                                .background(CardColor)
                                .clickable {
                                    when (k) {
                                        "⌫" -> amountText = amountText.dropLast(1)
                                        "." -> if (!amountText.contains(".")) amountText = if (amountText.isEmpty()) "0." else "$amountText."
                                        else -> {
                                            if (amountText.length < 9) {
                                                if (amountText.contains(".")) {
                                                    val dec = amountText.substringAfter(".").length
                                                    if (dec < 2) amountText += k
                                                } else amountText = (amountText + k).trimStart('0').ifEmpty { "0" }
                                            }
                                        }
                                    }
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(k, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegItem(text: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (on) Accent else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else Ink2)
    }
}
