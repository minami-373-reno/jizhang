package com.qingjizhang.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.qingjizhang.app.data.LedgerRepo
import com.qingjizhang.app.data.SignalSource
import com.qingjizhang.app.engine.SignalParser

/**
 * 读取支付类 App 的通知（微信/支付宝/云闪付/银行 App），交给 LedgerRepo 自动记账。
 * 需要用户在系统设置中授予"通知使用权"。
 */
class PaymentNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            val pkg = sbn.packageName ?: return
            if (!SignalParser.isPaymentSource(pkg)) return

            val extras = sbn.notification?.extras ?: return
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
            val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""
            val full = listOf(title, text, bigText).filter { it.isNotBlank() }.distinct().joinToString(" ")

            if (full.isBlank()) return

            // 仅处理看起来与支付/退款相关的通知，减少噪音
            val relevant = listOf(
                "支付", "付款", "消费", "扣款", "转出", "收款", "到账", "入账",
                "退款", "退回", "已退", "交易", "转账", "红包", "账单", "余额"
            ).any { full.contains(it) }
            if (!relevant) return

            val occurredAt = sbn.postTime.takeIf { it > 0 } ?: System.currentTimeMillis()
            LedgerRepo.get(applicationContext).onSignal(
                source = SignalSource.NOTIFICATION,
                packageName = pkg,
                rawText = full,
                occurredAt = occurredAt
            )
        } catch (e: Exception) {
            // 任何异常都不能让监听服务崩溃
        }
    }
}
