package com.qingjizhang.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.qingjizhang.app.data.LedgerRepo
import com.qingjizhang.app.data.SignalSource

/**
 * 接收银行动账短信，交给 LedgerRepo 自动记账。
 * 需要 RECEIVE_SMS 权限。
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        try {
            if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
            val body = messages.joinToString("") { it.messageBody ?: "" }
            if (body.isBlank()) return
            val occurredAt = messages.firstOrNull()?.timestampMillis?.takeIf { it > 0 } ?: System.currentTimeMillis()

            // 仅处理像动账短信的文本（含金额或银行关键词）
            val looksLikeBank = listOf(
                "消费", "支付", "扣款", "支出", "收入", "入账", "到账", "转入", "转出",
                "退款", "退回", "还款", "取款", "存款", "交易", "余额", "尾号"
            ).any { body.contains(it) }
            if (!looksLikeBank) return

            LedgerRepo.get(context.applicationContext).onSignal(
                source = SignalSource.SMS,
                packageName = "sms",
                rawText = body,
                occurredAt = occurredAt
            )
        } catch (e: Exception) {
            // 安全兜底
        }
    }
}
