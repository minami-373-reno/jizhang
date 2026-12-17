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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.qingjizhang.app.data.Categories
import com.qingjizhang.app.data.LedgerSnapshot

/** 分类规则管理：查看用户规则，新增/删除。内置规则只读展示计数。 */
@Composable
fun RulesDialog(
    snap: LedgerSnapshot,
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit,
    onDelete: (Long) -> Unit
) {
    var keyword by remember { mutableStateOf("") }
    var catId by remember { mutableStateOf("food") }
    val userRules = remember(snap.rules) { snap.rules.filter { !it.builtin } }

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
            Text("分类规则", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Text("你改过的商户会自动记为规则；也可以手动新增。内置 ${snap.rules.count { it.builtin }} 条。", fontSize = 11.5.sp, color = Ink3)
            Spacer(Modifier.height(14.dp))

            // 新增规则
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(BgColor).padding(horizontal = 12.dp, vertical = 10.dp)) {
                    BasicTextField(
                        value = keyword, onValueChange = { keyword = it.take(16) },
                        textStyle = TextStyle(fontSize = 13.sp, color = Ink), singleLine = true, cursorBrush = SolidColor(Accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (keyword.isEmpty()) Text("商户关键词，如：瑞幸", fontSize = 13.sp, color = Ink3)
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(Accent).clickable {
                        if (keyword.isNotBlank()) { onAdd(keyword, catId); keyword = "" }
                    }.padding(horizontal = 14.dp, vertical = 11.dp)
                ) { Text("添加", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White) }
            }
            Spacer(Modifier.height(10.dp))
            // 选分类
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Categories.all.take(5).forEach { c ->
                    val on = c.id == catId
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) AccentSoft else BgColor)
                            .clickable { catId = c.id }.padding(vertical = 8.dp), contentAlignment = Alignment.Center
                    ) { Text(c.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (on) Accent else Ink2) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Categories.all.drop(5).forEach { c ->
                    val on = c.id == catId
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) AccentSoft else BgColor)
                            .clickable { catId = c.id }.padding(vertical = 8.dp), contentAlignment = Alignment.Center
                    ) { Text(c.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (on) Accent else Ink2) }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("我的规则（${userRules.size}）", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Ink2)
            Spacer(Modifier.height(8.dp))
            if (userRules.isEmpty()) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgColor).padding(12.dp)) {
                    Text("还没有自定义规则。在明细里点开一笔交易改分类，就会自动学到这里。", fontSize = 12.sp, color = Ink3)
                }
            } else {
                userRules.forEach { r ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(BgColor).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(r.keyword, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.weight(1f))
                        Text("→ ${Categories.byId(r.categoryId).name}", fontSize = 12.sp, color = Accent, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(10.dp))
                        Text("删除", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE2564B),
                            modifier = Modifier.clickable { onDelete(r.id) })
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
