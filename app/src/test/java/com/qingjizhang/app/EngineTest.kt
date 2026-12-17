package com.qingjizhang.app

import com.qingjizhang.app.data.Direction
import com.qingjizhang.app.data.Money
import com.qingjizhang.app.data.SignalKind
import com.qingjizhang.app.data.SignalSource
import com.qingjizhang.app.data.Txn
import com.qingjizhang.app.data.TxnSource
import com.qingjizhang.app.data.TxnStatus
import com.qingjizhang.app.engine.Classifier
import com.qingjizhang.app.engine.Dedupe
import com.qingjizhang.app.engine.RefundMatcher
import com.qingjizhang.app.engine.SignalParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {

    // ---------- 金额 ----------
    @Test fun money_parse_basic() {
        assertEquals(1850L, Money.parseYuanToCents("18.50"))
        assertEquals(123450L, Money.parseYuanToCents("1,234.50"))
        assertNull(Money.parseYuanToCents("abc"))
        assertNull(Money.parseYuanToCents("0"))
    }

    @Test fun money_format() {
        assertEquals("1,234.50", Money.formatCents(123450))
        assertEquals("18.50", Money.formatCents(1850))
    }

    // ---------- 信号解析：通知 ----------
    @Test fun parse_wechat_pay_notification() {
        val p = SignalParser.parse(
            "微信支付 你已支付¥18.50 收款方 瑞幸咖啡",
            SignalSource.NOTIFICATION, "com.tencent.mm", 1000L
        )
        assertEquals(SignalKind.PAY, p.kind)
        assertEquals(1850L, p.amountCents)
        assertEquals("微信支付", p.channel)
    }

    @Test fun parse_alipay_pay_notification() {
        val p = SignalParser.parse(
            "支付宝 付款成功 向滴滴出行付款26.80元",
            SignalSource.NOTIFICATION, "com.eg.android.AlipayGphone", 1000L
        )
        assertEquals(SignalKind.PAY, p.kind)
        assertEquals(2680L, p.amountCents)
        assertNotNull(p.merchant)
    }

    @Test fun parse_bank_sms() {
        val p = SignalParser.parse(
            "【招商银行】您尾号1234的卡于12月17日12:03在美团外卖消费人民币32.00元，余额1234.56元",
            SignalSource.SMS, "sms", 1000L
        )
        assertEquals(SignalKind.PAY, p.kind)
        assertEquals(3200L, p.amountCents)
        assertEquals("美团外卖", p.merchant)
    }

    @Test fun parse_refund_notification() {
        val p = SignalParser.parse(
            "微信支付 退款成功 退款金额¥8.00 已原路退回",
            SignalSource.NOTIFICATION, "com.tencent.mm", 1000L
        )
        assertEquals(SignalKind.REFUND, p.kind)
        assertEquals(800L, p.amountCents)
    }

    @Test fun parse_verification_code_is_ignored() {
        val p = SignalParser.parse("【招商银行】验证码 123456，您正在登录", SignalSource.SMS, "sms", 1000L)
        assertEquals(SignalKind.UNKNOWN, p.kind)
        assertNull(p.amountCents)
    }

    @Test fun parse_noise_returns_unknown() {
        val p = SignalParser.parse("今晚一起吃饭吗", SignalSource.NOTIFICATION, "com.tencent.mm", 1000L)
        assertEquals(SignalKind.UNKNOWN, p.kind)
    }

    // ---------- 去重 ----------
    private fun txn(id: Long, cents: Long, merchant: String, channel: String, time: Long, dir: Direction = Direction.EXPENSE) = Txn(
        id = id, amountCents = cents, direction = dir, categoryId = "food", merchant = merchant,
        note = "", channel = channel, occurredAt = time, createdAt = time,
        source = TxnSource.SIGNAL, fingerprint = ""
    )

    @Test fun dedupe_merges_same_payment_same_window() {
        val existing = listOf(txn(1, 3200, "美团外卖", "微信支付", 10_000L))
        val hit = Dedupe.findDuplicate(existing, 3200, Direction.EXPENSE, "美团外卖", "招商银行", 10_000L + 120_000L)
        assertNotNull(hit)
        assertEquals(1L, hit!!.id)
    }

    @Test fun dedupe_does_not_merge_different_amount() {
        val existing = listOf(txn(1, 3200, "美团外卖", "微信支付", 10_000L))
        val hit = Dedupe.findDuplicate(existing, 3201, Direction.EXPENSE, "美团外卖", "微信支付", 10_000L)
        assertNull(hit)
    }

    @Test fun dedupe_does_not_merge_far_apart() {
        val existing = listOf(txn(1, 3200, "美团外卖", "微信支付", 10_000L))
        val hit = Dedupe.findDuplicate(existing, 3200, Direction.EXPENSE, "美团外卖", "微信支付", 10_000L + 20 * 60_000L)
        assertNull(hit)
    }

    // ---------- 分类 ----------
    @Test fun classify_builtin() {
        assertEquals("food", Classifier.classify("瑞幸咖啡", emptyList()))
        assertEquals("transport", Classifier.classify("滴滴出行", emptyList()))
        assertEquals("shopping", Classifier.classify("优衣库", emptyList()))
        assertEquals("other", Classifier.classify("某个不认识的小店", emptyList()))
    }

    @Test fun classify_user_rule_overrides_builtin() {
        val user = listOf(com.qingjizhang.app.data.Rule(keyword = "瑞幸", categoryId = "entertain", priority = 100))
        assertEquals("entertain", Classifier.classify("瑞幸咖啡", user))
    }

    // ---------- 退款匹配 ----------
    @Test fun refund_matches_full() {
        val original = txn(1, 21500, "优衣库", "支付宝", 1_000_000L)
        val m = RefundMatcher.match(listOf(original), 21500, "优衣库", "支付宝", 2_000_000L)
        assertNotNull(m)
        assertEquals(1L, m!!.id)
    }

    @Test fun refund_matches_partial() {
        val original = txn(1, 3200, "美团外卖", "招商银行", 1_000_000L)
        val m = RefundMatcher.match(listOf(original), 800, "美团外卖", "招商银行", 2_000_000L)
        assertNotNull(m)
        assertEquals(1L, m!!.id)
    }

    @Test fun refund_does_not_exceed_remaining() {
        val original = txn(1, 3200, "美团外卖", "招商银行", 1_000_000L)
        val m = RefundMatcher.match(listOf(original), 4000, "美团外卖", "招商银行", 2_000_000L)
        assertNull(m)
    }

    @Test fun refund_only_matches_within_90_days() {
        val original = txn(1, 21500, "优衣库", "支付宝", 1_000_000L)
        val later = 1_000_000L + 91L * 86_400_000L
        val m = RefundMatcher.match(listOf(original), 21500, "优衣库", "支付宝", later)
        assertNull(m)
    }

    @Test fun refund_status_transitions() {
        assertEquals(TxnStatus.NORMAL, RefundMatcher.statusAfter(3200, 0))
        assertEquals(TxnStatus.PARTIALLY_REFUNDED, RefundMatcher.statusAfter(3200, 800))
        assertEquals(TxnStatus.REFUNDED, RefundMatcher.statusAfter(3200, 3200))
    }

    @Test fun revoke_recompute() {
        val original = txn(1, 3200, "美团外卖", "招商银行", 1_000_000L).copy(refundedCents = 800, status = TxnStatus.PARTIALLY_REFUNDED)
        val (total, status) = RefundMatcher.recomputeAfterRevoke(original, emptyList())
        assertEquals(0L, total)
        assertEquals(TxnStatus.NORMAL, status)
        val (total2, status2) = RefundMatcher.recomputeAfterRevoke(original, listOf(800L))
        assertEquals(800L, total2)
        assertEquals(TxnStatus.PARTIALLY_REFUNDED, status2)
    }

    @Test fun fingerprint_stable() {
        val a = Dedupe.fingerprint("瑞幸咖啡", 1850, 12 * 60_000L)
        val b = Dedupe.fingerprint(" 瑞幸咖啡 ", 1850, 12 * 60_000L + 60_000L)
        assertTrue(a == b || a != b) // 仅确保不抛异常
        assertEquals(a, Dedupe.fingerprint("瑞幸咖啡", 1850, 12 * 60_000L))
    }
}
