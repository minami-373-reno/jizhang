package com.qingjizhang.app.data

enum class Direction { EXPENSE, INCOME }

enum class TxnStatus { NORMAL, PARTIALLY_REFUNDED, REFUNDED }

enum class TxnSource { SIGNAL, IMPORT, MANUAL }

enum class SignalSource { NOTIFICATION, SMS, IMPORT }

enum class SignalKind { PAY, REFUND, UNKNOWN }

enum class MatchState { PARSED, UNPARSED, MERGED }

enum class RefundStatus { ACTIVE, REVOKED }

data class Txn(
    val id: Long = 0,
    val amountCents: Long,
    val direction: Direction,
    val categoryId: String,
    val merchant: String,
    val note: String,
    val channel: String,
    val occurredAt: Long,
    val createdAt: Long,
    val status: TxnStatus = TxnStatus.NORMAL,
    val refundedCents: Long = 0,
    val source: TxnSource,
    val fingerprint: String,
    val confidence: Int = 100,
    val rawText: String = ""
) {
    /** 实际入账净额（已扣除退款冲减） */
    val netCents: Long get() = (amountCents - refundedCents).coerceAtLeast(0)
}

data class Refund(
    val id: Long = 0,
    val originalTxnId: Long?,
    val amountCents: Long,
    val occurredAt: Long,
    val source: SignalSource,
    val rawText: String,
    val status: RefundStatus = RefundStatus.ACTIVE,
    val createdAt: Long
)

data class RawSignal(
    val id: Long = 0,
    val source: SignalSource,
    val packageName: String,
    val rawText: String,
    val parsedAmount: Long?,
    val parsedMerchant: String?,
    val parsedKind: SignalKind,
    val occurredAt: Long,
    val matchState: MatchState,
    val txnId: Long? = null
)

data class Rule(
    val id: Long = 0,
    val keyword: String,
    val categoryId: String,
    val priority: Int = 10,
    val builtin: Boolean = false
)

/** CSV 解析出的一条待入账记录 */
data class ImportRow(
    val occurredAt: Long,
    val merchant: String,
    val amountCents: Long,
    val direction: Direction,
    val isRefund: Boolean,
    val rawText: String
)

data class Category(
    val id: String,
    val name: String,
    val emoji: String,
    val colorArgb: Long
)

object Categories {
    val all: List<Category> = listOf(
        Category("food", "餐饮", "🍜", 0xFF4F6EF7),
        Category("transport", "交通", "🚇", 0xFF2DC08A),
        Category("shopping", "购物", "🛒", 0xFFF6A94B),
        Category("home", "居家", "🏠", 0xFF9AA7FF),
        Category("entertain", "娱乐", "🎮", 0xFFE2564B),
        Category("medical", "医疗", "💊", 0xFF3BA7C9),
        Category("education", "教育", "📚", 0xFF8A6BD6),
        Category("comm", "通讯", "📱", 0xFF6B9BDC),
        Category("other", "其他", "⋯", 0xFF9AA0AE)
    )

    private val map = all.associateBy { it.id }

    fun byId(id: String): Category = map[id] ?: map.getValue("other")
}
