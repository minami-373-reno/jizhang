package com.qingjizhang.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingjizhang.app.data.LedgerSnapshot

@Composable
fun SettingsScreen(
    snap: LedgerSnapshot,
    notificationAccess: Boolean,
    smsGranted: Boolean,
    onToggleAuto: (Boolean) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestSms: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenDebug: () -> Unit,
    onOpenRules: () -> Unit,
    onImportCsv: () -> Unit,
    onExportBackup: () -> Unit
) {
    val ctx = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 110.dp)
    ) {
        Spacer(Modifier.height(6.dp))
        Text("设置", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(18.dp))

        // 自动记账 + 权限
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CardColor)) {
            SettingRow(
                emoji = "⚡", emojiBg = AccentSoft,
                title = "自动记账", subtitle = "读取支付通知与银行短信，离线本地解析",
                trailing = {
                    Switch(
                        checked = snap.autoRecord,
                        onCheckedChange = onToggleAuto,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Accent)
                    )
                }
            )
            Divider()
            SettingRow(
                emoji = "🔔", emojiBg = GreenSoft,
                title = "通知使用权", subtitle = "识别微信 / 支付宝支付通知",
                trailing = {
                    if (notificationAccess) Tag("已开启", GreenSoft, Green)
                    else BtnSmall("去开启") { onOpenNotificationAccess() }
                },
                onClick = { if (!notificationAccess) onOpenNotificationAccess() }
            )
            Divider()
            SettingRow(
                emoji = "✉️", emojiBg = AmberSoft,
                title = "读取短信", subtitle = "识别银行动账短信",
                trailing = {
                    if (smsGranted) Tag("已开启", GreenSoft, Green)
                    else BtnSmall("去开启") { onRequestSms() }
                },
                onClick = { if (!smsGranted) onRequestSms() }
            )
            Divider()
            SettingRow(
                emoji = "🔋", emojiBg = AccentSoft,
                title = "后台保活", subtitle = "把本应用加入电池优化白名单",
                trailing = BtnSmall("去设置") { onOpenBattery() },
                onClick = onOpenBattery
            )
        }

        Spacer(Modifier.height(16.dp))

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CardColor)) {
            SettingRow(
                emoji = "🧩", emojiBg = ChipBg,
                title = "信号调试面板",
                subtitle = if (snap.unparsedSignals.isEmpty()) "无未识别的通知/短信" else "${snap.unparsedSignals.size} 条未识别原文待查看",
                trailing = { if (snap.unparsedSignals.isNotEmpty()) Tag("${snap.unparsedSignals.size} 条", AmberSoft, Amber) },
                onClick = onOpenDebug
            )
            Divider()
            SettingRow(
                emoji = "🏷️", emojiBg = ChipBg,
                title = "分类规则", subtitle = "已学习 ${snap.rules.count { !it.builtin }} 条商户规则",
                trailing = BtnSmall("管理") { onOpenRules() },
                onClick = onOpenRules
            )
            Divider()
            SettingRow(
                emoji = "📥", emojiBg = ChipBg,
                title = "导入账单 CSV", subtitle = "微信 / 支付宝导出账单",
                trailing = BtnSmall("导入") { onImportCsv() },
                onClick = onImportCsv
            )
            Divider()
            SettingRow(
                emoji = "📤", emojiBg = ChipBg,
                title = "导出备份", subtitle = "导出 JSON 备份到文件",
                trailing = BtnSmall("导出") { onExportBackup() },
                onClick = onExportBackup
            )
        }

        if (snap.unclaimedRefunds.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AmberSoft)
                    .clickable { onOpenDebug() }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("⚠️", fontSize = 14.sp)
                Spacer(Modifier.width(8.dp))
                Text(
                    "${snap.unclaimedRefunds.size} 笔退款未匹配到原账，需手动认领",
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Amber, modifier = Modifier.weight(1f)
                )
                Text("处理", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Amber).padding(horizontal = 10.dp, vertical = 5.dp))
            }
        }
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(LineColor))
}

@Composable
private fun SettingRow(
    emoji: String, emojiBg: Color, title: String, subtitle: String,
    trailing: @Composable () -> Unit, onClick: (() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(emojiBg),
            contentAlignment = Alignment.Center
        ) { Text(emoji, fontSize = 16.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.5.sp, color = Ink3)
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
private fun BtnSmall(text: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(9.dp)).background(AccentSoft).clickable { onClick() }.padding(horizontal = 11.dp, vertical = 6.dp)
    ) { Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Accent) }
}
