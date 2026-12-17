package com.qingjizhang.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingjizhang.app.data.LedgerRepo
import com.qingjizhang.app.ui.Accent
import com.qingjizhang.app.ui.AddScreen
import com.qingjizhang.app.ui.AppTheme
import com.qingjizhang.app.ui.BgColor
import com.qingjizhang.app.ui.DebugDialog
import com.qingjizhang.app.ui.DetailScreen
import com.qingjizhang.app.ui.HomeScreen
import com.qingjizhang.app.ui.Ink3
import com.qingjizhang.app.ui.RulesDialog
import com.qingjizhang.app.ui.SettingsScreen
import com.qingjizhang.app.ui.TxnDetailDialog

class MainActivity : ComponentActivity() {

    private lateinit var repo: LedgerRepo

    /** 从系统设置返回后自增，驱动 Compose 重新读取权限状态 */
    private val refreshTick = mutableStateOf(0)

    private val smsLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            Toast.makeText(this, "未授予短信权限，银行短信自动记账不可用", Toast.LENGTH_SHORT).show()
        }
        refreshTick.value++
    }

    private val csvPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val r = repo.importCsvFromUri(uri)
            Toast.makeText(this, "导入完成：新增 ${r.first} 笔，去重 ${r.second} 笔，退款关联 ${r.third} 笔", Toast.LENGTH_LONG).show()
        }
    }

    private val notifPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = LedgerRepo.get(this)

        if (Build.VERSION.SDK_INT >= 33) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val tick = refreshTick.value // 读取以建立订阅
            val notif = remember(tick) { notificationAccessEnabled() }
            val sms = remember(tick) { smsGranted() }

            AppTheme {
                AppRoot(
                    repo = repo,
                    notificationAccess = notif,
                    smsGranted = sms,
                    onOpenNotificationAccess = {
                        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    onRequestSms = { smsLauncher.launch(Manifest.permission.RECEIVE_SMS) },
                    onOpenBattery = {
                        try {
                            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        } catch (e: Exception) {
                            startActivity(Intent(Settings.ACTION_SETTINGS))
                        }
                    },
                    onImportCsv = {
                        csvPicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                    },
                    onExportBackup = {
                        val msg = repo.exportBackupToFile()
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        repo.refresh()
        refreshTick.value++
    }

    private fun notificationAccessEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return enabled.contains(packageName)
    }

    private fun smsGranted(): Boolean =
        checkSelfPermission(Manifest.permission.RECEIVE_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED
}

enum class Tab { HOME, DETAIL, SETTINGS }

@Composable
fun AppRoot(
    repo: LedgerRepo,
    notificationAccess: Boolean,
    smsGranted: Boolean,
    onOpenNotificationAccess: () -> Unit,
    onRequestSms: () -> Unit,
    onOpenBattery: () -> Unit,
    onImportCsv: () -> Unit,
    onExportBackup: () -> Unit
) {
    val snap by repo.snapshot.collectAsState()
    var tab by remember { mutableStateOf(Tab.HOME) }
    var showAdd by remember { mutableStateOf(false) }
    var selectedTxnId by remember { mutableStateOf<Long?>(null) }
    var showDebug by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(BgColor)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f)) {
                when {
                    showAdd -> AddScreen(
                        onSave = { cents, dir, cat, merchant ->
                            repo.addManualTxn(cents, dir, cat, merchant, "")
                            showAdd = false
                        },
                        onDone = { showAdd = false }
                    )
                    tab == Tab.HOME -> HomeScreen(snap.txns) { selectedTxnId = it.id }
                    tab == Tab.DETAIL -> DetailScreen(snap.txns) { selectedTxnId = it.id }
                    else -> SettingsScreen(
                        snap = snap,
                        notificationAccess = notificationAccess,
                        smsGranted = smsGranted,
                        onToggleAuto = { repo.setAutoRecord(it) },
                        onOpenNotificationAccess = onOpenNotificationAccess,
                        onRequestSms = onRequestSms,
                        onOpenBattery = onOpenBattery,
                        onOpenDebug = { showDebug = true },
                        onOpenRules = { showRules = true },
                        onImportCsv = onImportCsv,
                        onExportBackup = onExportBackup
                    )
                }
            }
        }

        if (!showAdd) {
            BottomBar(
                tab = tab,
                onTab = { tab = it },
                onAdd = { showAdd = true },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        val sel = snap.txns.firstOrNull { it.id == selectedTxnId }
        if (sel != null) {
            TxnDetailDialog(
                txn = sel,
                snap = snap,
                onDismiss = { selectedTxnId = null },
                onChangeCategory = { repo.updateTxnCategory(sel.id, it) },
                onRevokeRefund = { repo.revokeRefund(it) }
            )
        }

        if (showDebug) {
            DebugDialog(
                snap = snap,
                onDismiss = { showDebug = false },
                onClaimRefund = { rid, tid -> repo.claimRefund(rid, tid) }
            )
        }
        if (showRules) {
            RulesDialog(
                snap = snap,
                onDismiss = { showRules = false },
                onAdd = { k, c -> repo.addRule(k, c) },
                onDelete = { repo.deleteRule(it) }
            )
        }
    }
}

@Composable
private fun BottomBar(tab: Tab, onTab: (Tab) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .background(Color.White)
            .navigationBarsPadding()
            .height(64.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(64.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            NavItem("首页", tab == Tab.HOME) { onTab(Tab.HOME) }
            NavItem("明细", tab == Tab.DETAIL) { onTab(Tab.DETAIL) }
            Spacer(Modifier.width(56.dp))
            NavItem("账单", false) { onTab(Tab.HOME) }
            NavItem("设置", tab == Tab.SETTINGS) { onTab(Tab.SETTINGS) }
        }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-16).dp)
                .size(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Accent)
                .clickable { onAdd() },
            contentAlignment = Alignment.Center
        ) { Text("+", fontSize = 28.sp, fontWeight = FontWeight.Light, color = Color.White) }
    }
}

@Composable
private fun NavItem(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clickable { onClick() }.padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = if (on) Accent else Ink3)
    }
}
