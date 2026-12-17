package com.qingjizhang.app.engine

import com.qingjizhang.app.data.Direction
import com.qingjizhang.app.data.Money
import com.qingjizhang.app.data.Txn
import com.qingjizhang.app.data.TxnStatus
import com.qingjizhang.app.data.TxnSource

object Dedupe {

    /** 归一化商户名：去空白、去常见后缀、小写 */
    fun normalizeMerchant(name: String): String =
        name.trim().lowercase()
            .replace(Regex("""\s+"""), "")
            .removeSuffix("有限公司").removeSuffix("公司").removeSuffix("店")

    /** 指纹 = 归一化商户 + 金额(分) + 5分钟时间桶 */
    fun fingerprint(merchant: String, amountCents: Long, occurredAt: Long): String =
        "${normalizeMerchant(merchant)}|$amountCents|${Money.timeBucket(occurredAt, 5)}"

    /**
     * 去重：在已有交易里找"疑似同一笔"。
     * 条件：方向相同、金额相同、时间差 ≤ 15 分钟，且（商户名互相包含 或 渠道相同）。
     * 返回命中的交易，没有则 null。
     */
    fun findDuplicate(
        existing: List<Txn>,
        amountCents: Long,
        direction: Direction,
        merchant: String,
        channel: String,
        occurredAt: Long
    ): Txn? {
        val window = 15 * 60_000L
        val nm = normalizeMerchant(merchant)
        return existing
            .filter { it.direction == direction && it.amountCents == amountCents && Math.abs(it.occurredAt - occurredAt) <= window }
            .filter { it.status != TxnStatus.REFUNDED }
            .firstOrNull { t ->
                val em = normalizeMerchant(t.merchant)
                (nm.isNotEmpty() && em.isNotEmpty() && (nm.contains(em) || em.contains(nm))) ||
                    (t.channel.isNotEmpty() && t.channel == channel)
            }
    }
}
