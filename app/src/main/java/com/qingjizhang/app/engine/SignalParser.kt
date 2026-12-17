package com.qingjizhang.app.engine

import com.qingjizhang.app.data.SignalKind
import com.qingjizhang.app.data.SignalSource

/** 解析结果（纯数据，便于单测） */
data class ParsedSignal(
    val kind: SignalKind,
    val amountCents: Long?,
    val merchant: String?,
    val channel: String,
    val occurredAt: Long,
    val rawText: String
)

object SignalParser {

    // ---------- 渠道识别 ----------
    private val channelByPackage = mapOf(
        "com.tencent.mm" to "微信支付",
        "com.eg.android.AlipayGphone" to "支付宝",
        "com.unionpay" to "云闪付",
        "com.unionpay.tsmservice" to "云闪付",
        "com.cmbchina.ccd.pluto.cmbActivity" to "招商银行",
        "com.android.bankabc" to "农业银行",
        "com.chinamworld.main" to "建设银行",
        "com.icbc" to "工商银行",
        "com.bankcomm.Bankcomm" to "交通银行",
        "com.chinamworld.bocmbci" to "中国银行",
        "com.ecitic.bank.mobile" to "中信银行",
        "com.cib.cibmb" to "兴业银行",
        "cmb.pb" to "招商银行",
        "com.android.mms" to "短信",
        "sms" to "短信"
    )

    fun channelOf(packageName: String): String = channelByPackage[packageName] ?: "其他"

    /** 是否为值得解析的支付类来源（短信/微信/支付宝/云闪付/银行 App） */
    fun isPaymentSource(packageName: String): Boolean = channelByPackage.containsKey(packageName)

    // ---------- 关键词 ----------
    private val refundWords = listOf(
        "退款", "退回", "已退", "退货", "冲正", "退还", "退款成功", "已原路退回", "退回至"
    )
    private val payWords = listOf(
        "支付", "付款", "消费", "支出", "扣款", "转出", "已付", "成功付款", "已支付",
        "收款", "到账", "入账", "收入", "转入", "已收款", "消费金额", "交易金额"
    )
    private val incomeWords = listOf("收款", "到账", "入账", "收入", "转入", "已收款", "工资", "红包到账")
    private val ignoreWords = listOf(
        "验证码", "校验码", "登录", "注册", "密码", "优惠券", "领券", "活动", "广告", "提醒您", "账单已出", "还款提醒"
    )

    private val amountRegexes = listOf(
        // ¥18.50 / ￥1,234.5 / CNY 18.5 / RMB18.5
        Regex("""(?:¥|￥|CNY|RMB|人民币)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""),
        // 18.50元 / 18元
        Regex("""([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*元"""),
        // 金额: 18.50 / 消费18.50
        Regex("""(?:金额|消费|支付|付款|扣款|支出|收入|到账|退款|退回)[:：]?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
    )

    private val merchantRegexes = listOf(
        Regex("""向(.+?)(?:付款|支付|转账|转了)"""),
        Regex("""在(.+?)(?:消费|支付|付款|刷卡|交易)"""),
        Regex("""商户[:：]?\s*(.+?)(?:[，,。；;\s]|$)"""),
        Regex("""付款给(.+?)(?:[，,。；;\s]|$)"""),
        Regex("""(.+?)(?:收款|已收款|发起收款)"""),
        Regex("""来自(.+?)(?:的|的付款|的转账)"""),
        Regex("""交易对方[:：]\s*(.+?)(?:[，,。；;\s]|$)"""),
        Regex("""对方户名[:：]\s*(.+?)(?:[，,。；;\s]|$)""")
    )

    /**
     * 解析一条通知文本或短信。
     * 识别不出来返回 kind=UNKNOWN，绝不丢弃原文（调用方会把原文落 raw_signals）。
     */
    fun parse(
        text: String,
        source: SignalSource,
        packageName: String,
        occurredAt: Long
    ): ParsedSignal {
        val raw = text.trim()
        val channel = channelOf(packageName)

        if (raw.isEmpty()) return ParsedSignal(SignalKind.UNKNOWN, null, null, channel, occurredAt, raw)

        // 验证码/广告类直接忽略
        if (ignoreWords.any { raw.contains(it) }) {
            return ParsedSignal(SignalKind.UNKNOWN, null, null, channel, occurredAt, raw)
        }

        val isRefund = refundWords.any { raw.contains(it) }
        val isPay = payWords.any { raw.contains(it) }
        if (!isRefund && !isPay) {
            return ParsedSignal(SignalKind.UNKNOWN, null, null, channel, occurredAt, raw)
        }

        val amount = extractAmount(raw)
        if (amount == null || amount <= 0) {
            return ParsedSignal(SignalKind.UNKNOWN, null, null, channel, occurredAt, raw)
        }

        val merchant = extractMerchant(raw) ?: channel
        val kind = if (isRefund) SignalKind.REFUND else SignalKind.PAY

        return ParsedSignal(kind, amount, merchant, channel, occurredAt, raw)
    }

    private fun extractAmount(text: String): Long? {
        for (r in amountRegexes) {
            val m = r.find(text) ?: continue
            val g = m.groupValues.getOrNull(1) ?: continue
            val v = g.replace(",", "").toDoubleOrNull() ?: continue
            if (v <= 0) continue
            // 排除明显不是金额的超大数（如卡号/流水号）
            if (v > 9_999_999) continue
            return Math.round(v * 100)
        }
        return null
    }

    private fun extractMerchant(text: String): String? {
        for (r in merchantRegexes) {
            val m = r.find(text) ?: continue
            val g = m.groupValues.getOrNull(1)?.trim() ?: continue
            val cleaned = g.trim(' ', '，', ',', '。', '；', ';', '：', ':')
            if (cleaned.length in 2..24 && !cleaned.all { it.isDigit() }) {
                return cleaned
            }
        }
        return null
    }

    /** 是否收入方向（用于短信到账/收款类）。注意"收款方"是支出通知里的常见字段，先剔除再判断。 */
    fun looksLikeIncome(text: String): Boolean {
        if (refundWords.any { text.contains(it) }) return false
        val cleaned = text.replace("收款方", "").replace("收款商户", "").replace("收款人", "")
        return incomeWords.any { cleaned.contains(it) }
    }
}
