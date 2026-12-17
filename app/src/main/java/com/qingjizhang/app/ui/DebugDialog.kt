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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.qingjizhang.app.data.LedgerSnapshot
import com.qingjizhang.app.data.Money
import com.qingjizhang.app.data.Txn

/** 信号调试面板：查看未识别的通知/短信原文 + 待认领退款。 */
@Composable
fun DebugDialog(
    snap: LedgerSnapshot,
    onDismiss: () -> Unit,
    onClaimRefund: (refundId: Long, txnId: Long) -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(CardColor)
                .padding(20.dp)
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("信号调试面板", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Text("这里保留所有未能识别的通知/短信原文，便于对照补规则。", fontSize = 11.5.sp, color = Ink3)
            Spacer(Modifier.height(14.dp))

            SectionTitle("待认领退款（${snap.unclaimedRefunds.size}）")
            if (snap.unclaimedRefunds.isEmpty()) {
                EmptyHint("没有待认领退款")
            } else {
                snap.unclaimedRefunds.forEach { r ->
                    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp)).background(AmberSoft).padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("退款 -¥${Money.formatCents(r.amountCents)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Amber)
                            Spacer(Modifier.weight(1f))
                            Text(Money.fmtFull(r.occurredAt), fontSize = 10.5.sp, color = Ink3)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("原文：${r.rawText}", fontSize = 11.sp, color = Ink2, lineHeight = 16.sp)
                        Spacer(Modifier.height(8.dp))
                        var picking by remember { mutableStateOf(false) }
                        if (!picking) {
                            Box(
                                Modifier.clip(RoundedCornerShape(9.dp)).background(Amber).clickable { picking = true }.padding(horizontal = 12.dp, vertical = 7.dp)
                            ) { Text("认领到原交易", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White) }
                        } else {
                            val candidates = snap.txns.filter { it.amountCents >= r.amountCents && it.refundedCents < it.amountCents }
                            if (candidates.isEmpty()) {
                                EmptyHint("没有可匹配的原交易")
                            } else {
                                candidates.take(6).forEach { t: Txn ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(10.dp)).background(CardColor)
                                            .clickable { onClaimRefund(r.id, t.id); picking = false }.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(t.merchant, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                                            Text(Money.fmtFull(t.occurredAt), fontSize = 10.sp, color = Ink3)
                                        }
                                        Text("¥${Money.formatCents(t.amountCents)}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Ink)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            SectionTitle("未识别原文（${snap.unparsedSignals.size}）")
            if (snap.unparsedSignals.isEmpty()) {
                EmptyHint("没有未识别的信号，棒")
            } else {
                snap.unparsedSignals.forEach { s ->
                    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp)).background(BgColor).padding(12.dp)) {
                        Row {
                            Text(if (s.source.name == "SMS") "短信" else "通知", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Accent)
                            Spacer(Modifier.weight(1f))
                            Text(Money.fmtFull(s.occurredAt), fontSize = 10.sp, color = Ink3)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(s.rawText, fontSize = 11.5.sp, color = Ink2, lineHeight = 17.sp)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgColor).clickable { onDismiss() }.padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) { Text("关闭", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Ink2) }
        }
    }
}

@Composable
private fun SectionTitle(t: String) {
    Text(t, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Ink2)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun EmptyHint(t: String) {
    Box(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp)).background(BgColor).padding(12.dp)) {
        Text(t, fontSize = 12.sp, color = Ink3)
    }
}
