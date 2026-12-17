package com.qingjizhang.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.qingjizhang.app.data.Categories
import com.qingjizhang.app.data.LedgerSnapshot
import com.qingjizhang.app.data.Money
import com.qingjizhang.app.data.Refund
import com.qingjizhang.app.data.Txn
import com.qingjizhang.app.data.TxnStatus

/**
 * 交易详情弹层：改分类（触发学习）、看原始证据、看关联退款并可撤销。
 */
@Composable
fun TxnDetailDialog(
    txn: Txn,
    snap: LedgerSnapshot,
    onDismiss: () -> Unit,
    onChangeCategory: (String) -> Unit,
    onRevokeRefund: (Long) -> Unit
) {
    var picking by remember { mutableStateOf(false) }
    val cat = Categories.byId(txn.categoryId)
    val refunds = remember(snap.refunds, txn.id) { snap.refunds.filter { it.originalTxnId == txn.id } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(CardColor)
                .padding(20.dp)
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Color(cat.colorArgb).copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) { Text(cat.emoji, fontSize = 19.sp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(txn.merchant, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${Money.fmtFull(txn.occurredAt)} · ${txn.channel}", fontSize = 11.5.sp, color = Ink3)
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    (if (txn.direction == com.qingjizhang.app.data.Direction.EXPENSE) "-" else "+") + "¥" + Money.formatCents(txn.amountCents),
                    fontSize = 30.sp, fontWeight = FontWeight.ExtraBold,
                    color = if (txn.direction == com.qingjizhang.app.data.Direction.EXPENSE) Ink else Green
                )
            }
            if (txn.refundedCents > 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "已退款 ¥${Money.formatCents(txn.refundedCents)} · 实际入账 ¥${Money.formatCents(txn.netCents)}",
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (txn.status == TxnStatus.REFUNDED) Green else Amber
                )
            }

            Spacer(Modifier.height(16.dp))
            SectionLabel("分类")
            Spacer(Modifier.height(8.dp))
            if (!picking) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgColor).clickable { picking = true }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(cat.emoji, fontSize = 15.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(cat.name, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.weight(1f))
                    Text("修改 ›", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Accent)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Categories.all.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { c ->
                                val on = c.id == txn.categoryId
                                Box(
                                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                        .background(if (on) AccentSoft else BgColor)
                                        .clickable { onChangeCategory(c.id); picking = false }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${c.emoji} ${c.name}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) Accent else Ink2)
                                }
                            }
                        }
                    }
                }
            }

            if (refunds.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                SectionLabel("退款记录（${refunds.size}）")
                Spacer(Modifier.height(8.dp))
                refunds.forEach { r -> RefundRow(r) { onRevokeRefund(r.id) } }
            }

            if (txn.rawText.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                SectionLabel("原始证据")
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgColor).padding(12.dp)) {
                    Text(txn.rawText, fontSize = 11.5.sp, color = Ink2, lineHeight = 17.sp)
                }
            }

            Spacer(Modifier.height(18.dp))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgColor).clickable { onDismiss() }.padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) { Text("关闭", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Ink2) }
        }
    }
}

@Composable
private fun SectionLabel(t: String) {
    Text(t, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Ink3, letterSpacing = 0.5.sp)
}

@Composable
private fun RefundRow(r: Refund, onRevoke: () -> Unit) {
    val revoked = r.status == com.qingjizhang.app.data.RefundStatus.REVOKED
    Row(
        Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(BgColor).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "-¥${Money.formatCents(r.amountCents)}" + if (revoked) "（已撤销）" else "",
                fontSize = 13.sp, fontWeight = FontWeight.Bold,
                color = if (revoked) Ink3 else Green
            )
            Text("${Money.fmtFull(r.occurredAt)} · ${sourceName(r.source.name)}", fontSize = 10.5.sp, color = Ink3)
        }
        if (!revoked) {
            Box(
                Modifier.clip(RoundedCornerShape(9.dp)).background(AmberSoft).clickable { onRevoke() }.padding(horizontal = 10.dp, vertical = 6.dp)
            ) { Text("撤销退款", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Amber) }
        }
    }
}

fun sourceName(s: String): String = when (s) {
    "NOTIFICATION" -> "通知"
    "SMS" -> "短信"
    "IMPORT" -> "导入"
    else -> s
}
