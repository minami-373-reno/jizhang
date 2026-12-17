package com.qingjizhang.app.engine

import com.qingjizhang.app.data.Direction
import com.qingjizhang.app.data.Txn
import com.qingjizhang.app.data.TxnStatus

object RefundMatcher {

    private const val MAX_DAYS = 90
    private const val DAY_MS = 86_400_000L

    /**
     * 退款匹配：在历史支出交易里找原账。
     * 规则：方向=支出、原交易在退款前 90 天内、剩余可退金额 > 0、退款额 ≤ 剩余可退金额，
     *      且（商户名互相包含 或 渠道相同）。多条命中取时间最接近的一笔。
     */
    fun match(
        candidates: List<Txn>,
        refundAmountCents: Long,
        merchant: String,
        channel: String,
        refundAt: Long
    ): Txn? {
        val nm = Dedupe.normalizeMerchant(merchant)
        val pool = candidates.filter { t ->
            t.direction == Direction.EXPENSE &&
                t.status != TxnStatus.REFUNDED &&
                t.occurredAt <= refundAt &&
                (refundAt - t.occurredAt) <= MAX_DAYS * DAY_MS &&
                (t.amountCents - t.refundedCents) >= refundAmountCents
        }.filter { t ->
            val em = Dedupe.normalizeMerchant(t.merchant)
            (nm.isNotEmpty() && em.isNotEmpty() && (nm.contains(em) || em.contains(nm))) ||
                (t.channel.isNotEmpty() && t.channel == channel)
        }
        // 优先商户匹配的，其次时间最接近
        return pool.sortedWith(
            compareByDescending<Txn> { t ->
                val em = Dedupe.normalizeMerchant(t.merchant)
                nm.isNotEmpty() && em.isNotEmpty() && (nm.contains(em) || em.contains(nm))
            }.thenByDescending { it.occurredAt }
        ).firstOrNull()
    }

    /** 冲减后的状态 */
    fun statusAfter(amountCents: Long, refundedCents: Long): TxnStatus = when {
        refundedCents <= 0 -> TxnStatus.NORMAL
        refundedCents >= amountCents -> TxnStatus.REFUNDED
        else -> TxnStatus.PARTIALLY_REFUNDED
    }

    /** 撤销某笔退款后，重新计算原交易的 refunded_cents 与状态 */
    fun recomputeAfterRevoke(original: Txn, remainingActiveRefunds: List<Long>): Pair<Long, TxnStatus> {
        val total = remainingActiveRefunds.sum().coerceAtMost(original.amountCents)
        return total to statusAfter(original.amountCents, total)
    }
}
