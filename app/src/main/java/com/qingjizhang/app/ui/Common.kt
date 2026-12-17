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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingjizhang.app.data.Categories
import com.qingjizhang.app.data.Money
import com.qingjizhang.app.data.Txn
import com.qingjizhang.app.data.TxnStatus

@Composable
fun CardBox(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(CardColor)
            .padding(padding)
    ) { content() }
}

@Composable
fun TxnRow(txn: Txn, onClick: () -> Unit) {
    val cat = Categories.byId(txn.categoryId)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardColor)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(Color(cat.colorArgb).copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) { Text(cat.emoji, fontSize = 18.sp) }

        Spacer(Modifier.width(12.dp))

        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    txn.merchant,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (txn.status == TxnStatus.REFUNDED) {
                    Spacer(Modifier.width(6.dp))
                    Tag("已退款", GreenSoft, Green)
                } else if (txn.status == TxnStatus.PARTIALLY_REFUNDED) {
                    Spacer(Modifier.width(6.dp))
                    Tag("部分退款 -${Money.formatCents(txn.refundedCents)}", AmberSoft, Amber)
                }
                if (txn.source == com.qingjizhang.app.data.TxnSource.SIGNAL) {
                    Spacer(Modifier.width(5.dp))
                    Tag("自动", ChipBg, Ink2)
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                "${cat.name} · ${txn.channel} · ${Money.fmtTime(txn.occurredAt)}",
                fontSize = 11.5.sp,
                color = Ink3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            val net = txn.netCents
            val strike = txn.status == TxnStatus.REFUNDED
            if (txn.direction == com.qingjizhang.app.data.Direction.EXPENSE) {
                Text(
                    "-" + Money.formatCents(if (net == 0L) txn.amountCents else net),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (strike) Ink3 else Ink
                )
                if (strike) {
                    Text(
                        "全额退回",
                        fontSize = 10.sp,
                        color = Ink3
                    )
                }
            } else {
                Text("+" + Money.formatCents(net), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Green)
            }
        }
    }
}

@Composable
fun Tag(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}
