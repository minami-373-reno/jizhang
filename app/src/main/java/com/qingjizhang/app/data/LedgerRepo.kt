package com.qingjizhang.app.data

import android.content.Context
import com.qingjizhang.app.engine.Classifier
import com.qingjizhang.app.engine.Dedupe
import com.qingjizhang.app.engine.ParsedSignal
import com.qingjizhang.app.engine.RefundMatcher
import com.qingjizhang.app.engine.SignalParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 界面需要的快照数据 */
data class LedgerSnapshot(
    val txns: List<Txn> = emptyList(),
    val refunds: List<Refund> = emptyList(),
    val unclaimedRefunds: List<Refund> = emptyList(),
    val unparsedSignals: List<RawSignal> = emptyList(),
    val rules: List<Rule> = emptyList(),
    val autoRecord: Boolean = true
)

/**
 * 账本仓库：所有"信号 → 账"的处理都在这里收口。
 * 单例，进程内共享同一个 StateFlow 快照，供 Compose 订阅。
 */
class LedgerRepo private constructor(private val ctx: Context) {

    private val helper = DbHelper(ctx)
    private val dao = LedgerDao(helper)
    private val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _snapshot = MutableStateFlow(LedgerSnapshot())
    val snapshot: StateFlow<LedgerSnapshot> = _snapshot.asStateFlow()

    init {
        ensureBuiltinRules()
        refresh()
    }

    companion object {
        @Volatile private var INSTANCE: LedgerRepo? = null
        fun get(ctx: Context): LedgerRepo =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: LedgerRepo(ctx.applicationContext).also { INSTANCE = it }
            }
    }

    // ==================== 初始化 ====================

    private fun ensureBuiltinRules() {
        if (dao.rulesCount() == 0) {
            Classifier.builtinRules.forEach { dao.insertRule(it) }
        }
    }

    private fun loadAutoRecord(): Boolean = prefs.getBoolean("auto_record", true)

    fun setAutoRecord(on: Boolean) {
        prefs.edit().putBoolean("auto_record", on).apply()
        refresh()
    }

    fun refresh() {
        val txns = dao.allTxns()
        _snapshot.value = LedgerSnapshot(
            txns = txns,
            refunds = dao.allRefunds(),
            unclaimedRefunds = dao.unclaimedRefunds(),
            unparsedSignals = dao.unparsedSignals(),
            rules = dao.allRules(),
            autoRecord = loadAutoRecord()
        )
    }

    // ==================== 信号入口（自动记账主流程） ====================

    /**
     * 统一入口：来自通知 / 短信 / CSV 的信号文本。
     * 返回新建或合并到的交易 id；识别失败返回 null（原文仍会落 raw_signals）。
     */
    fun onSignal(source: SignalSource, packageName: String, rawText: String, occurredAt: Long): Long? {
        val parsed = SignalParser.parse(rawText, source, packageName, occurredAt)

        if (parsed.kind == SignalKind.UNKNOWN || parsed.amountCents == null) {
            // 原文保留，进调试面板
            dao.insertSignal(
                RawSignal(
                    source = source, packageName = packageName, rawText = rawText,
                    parsedAmount = null, parsedMerchant = null, parsedKind = SignalKind.UNKNOWN,
                    occurredAt = occurredAt, matchState = MatchState.UNPARSED
                )
            )
            refresh()
            return null
        }

        if (!loadAutoRecord()) {
            dao.insertSignal(
                RawSignal(
                    source = source, packageName = packageName, rawText = rawText,
                    parsedAmount = parsed.amountCents, parsedMerchant = parsed.merchant,
                    parsedKind = parsed.kind, occurredAt = occurredAt, matchState = MatchState.UNPARSED
                )
            )
            refresh()
            return null
        }

        return if (parsed.kind == SignalKind.REFUND) {
            handleRefundSignal(source, packageName, parsed)
        } else {
            handlePaySignal(source, packageName, parsed)
        }
    }

    private fun handlePaySignal(source: SignalSource, packageName: String, p: ParsedSignal): Long {
        val amount = p.amountCents ?: return -1
        val merchant = p.merchant ?: p.channel
        val direction = if (SignalParser.looksLikeIncome(p.rawText)) Direction.INCOME else Direction.EXPENSE
        val channel = p.channel
        val existing = dao.allTxns()

        // 去重：命中则合并证据，不新建
        val dup = Dedupe.findDuplicate(existing, amount, direction, merchant, channel, p.occurredAt)
        if (dup != null) {
            val mergedConfidence = (dup.confidence + 15).coerceAtMost(100)
            dao.updateTxnConfidence(dup.id, mergedConfidence, dup.rawText + "\n---\n" + p.rawText)
            dao.insertSignal(
                RawSignal(
                    source = source, packageName = packageName, rawText = p.rawText,
                    parsedAmount = amount, parsedMerchant = merchant, parsedKind = SignalKind.PAY,
                    occurredAt = p.occurredAt, matchState = MatchState.MERGED, txnId = dup.id
                )
            )
            refresh()
            return dup.id
        }

        val category = Classifier.classify(merchant, dao.allRules())
        val txnId = dao.insertTxn(
            Txn(
                amountCents = amount,
                direction = direction,
                categoryId = category,
                merchant = merchant,
                note = "",
                channel = channel,
                occurredAt = p.occurredAt,
                createdAt = System.currentTimeMillis(),
                source = TxnSource.SIGNAL,
                fingerprint = Dedupe.fingerprint(merchant, amount, p.occurredAt),
                confidence = 70,
                rawText = p.rawText
            )
        )
        dao.insertSignal(
            RawSignal(
                source = source, packageName = packageName, rawText = p.rawText,
                parsedAmount = amount, parsedMerchant = merchant, parsedKind = SignalKind.PAY,
                occurredAt = p.occurredAt, matchState = MatchState.PARSED, txnId = txnId
            )
        )
        refresh()
        return txnId
    }

    private fun handleRefundSignal(source: SignalSource, packageName: String, p: ParsedSignal): Long {
        val amount = p.amountCents ?: return -1
        val merchant = p.merchant ?: p.channel
        val original = RefundMatcher.match(dao.allTxns(), amount, merchant, p.channel, p.occurredAt)

        val refundId = dao.insertRefund(
            Refund(
                originalTxnId = original?.id,
                amountCents = amount,
                occurredAt = p.occurredAt,
                source = source,
                rawText = p.rawText,
                status = RefundStatus.ACTIVE,
                createdAt = System.currentTimeMillis()
            )
        )

        if (original != null) {
            val newRefunded = (original.refundedCents + amount).coerceAtMost(original.amountCents)
            val status = RefundMatcher.statusAfter(original.amountCents, newRefunded)
            dao.updateTxnRefundState(original.id, newRefunded, status)
        }

        dao.insertSignal(
            RawSignal(
                source = source, packageName = packageName, rawText = p.rawText,
                parsedAmount = amount, parsedMerchant = merchant, parsedKind = SignalKind.REFUND,
                occurredAt = p.occurredAt, matchState = MatchState.PARSED, txnId = original?.id
            )
        )
        refresh()
        return original?.id ?: -1
    }

    // ==================== 手动记账 ====================

    fun addManualTxn(amountCents: Long, direction: Direction, categoryId: String, merchant: String, note: String) {
        val now = System.currentTimeMillis()
        dao.insertTxn(
            Txn(
                amountCents = amountCents,
                direction = direction,
                categoryId = categoryId,
                merchant = merchant.ifBlank { "手动记账" },
                note = note,
                channel = "手动",
                occurredAt = now,
                createdAt = now,
                source = TxnSource.MANUAL,
                fingerprint = Dedupe.fingerprint(merchant.ifBlank { "手动记账" }, amountCents, now),
                confidence = 100
            )
        )
        refresh()
    }

    // ==================== 分类学习 ====================

    /** 用户改分类：写入一条高优先级用户规则，下次同商户自动分对 */
    fun updateTxnCategory(txnId: Long, newCategoryId: String) {
        val txn = dao.txnById(txnId) ?: return
        dao.updateTxnCategory(txnId, newCategoryId)
        val keyword = Dedupe.normalizeMerchant(txn.merchant)
        if (keyword.isNotEmpty()) {
            val exists = dao.allRules().any { !it.builtin && it.keyword.equals(keyword, true) }
            if (!exists) dao.insertRule(Rule(keyword = keyword, categoryId = newCategoryId, priority = 100, builtin = false))
        }
        refresh()
    }

    // ==================== 退款撤销 / 认领 ====================

    /** 撤销退款：refund 置 REVOKED，原交易冲减额重新计算，状态恢复 */
    fun revokeRefund(refundId: Long) {
        val refund = dao.refundById(refundId) ?: return
        if (refund.status == RefundStatus.REVOKED) return
        dao.updateRefundStatus(refundId, RefundStatus.REVOKED)
        val origId = refund.originalTxnId ?: run { refresh(); return }
        val original = dao.txnById(origId) ?: run { refresh(); return }
        val remaining = dao.refundsForTxn(origId).filter { it.id != refundId }.map { it.amountCents }
        val (total, status) = RefundMatcher.recomputeAfterRevoke(original, remaining)
        dao.updateTxnRefundState(origId, total, status)
        refresh()
    }

    /** 手动认领：把一条待认领退款挂到指定原交易上 */
    fun claimRefund(refundId: Long, txnId: Long): Boolean {
        val refund = dao.refundById(refundId) ?: return false
        val original = dao.txnById(txnId) ?: return false
        if (refund.status != RefundStatus.ACTIVE) return false
        val remain = original.amountCents - original.refundedCents
        if (refund.amountCents > remain) return false
        dao.updateRefundOriginal(refundId, txnId)
        val newRefunded = original.refundedCents + refund.amountCents
        dao.updateTxnRefundState(txnId, newRefunded, RefundMatcher.statusAfter(original.amountCents, newRefunded))
        refresh()
        return true
    }

    // ==================== 规则管理 ====================

    fun addRule(keyword: String, categoryId: String) {
        if (keyword.isBlank()) return
        dao.insertRule(Rule(keyword = keyword.trim(), categoryId = categoryId, priority = 100, builtin = false))
        refresh()
    }

    fun deleteRule(id: Long) {
        dao.deleteRule(id)
        refresh()
    }

    // ==================== CSV 导入 ====================

    /** 从系统文件选择器返回的 Uri 读取 CSV 并导入 */
    fun importCsvFromUri(uri: android.net.Uri): Triple<Int, Int, Int> {
        return try {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Triple(0, 0, 0)
            val text = com.qingjizhang.app.engine.CsvImporter.decode(bytes)
            val rows = com.qingjizhang.app.engine.CsvImporter.parse(text)
            importRows(rows)
        } catch (e: Exception) {
            Triple(0, 0, 0)
        }
    }

    /** 导出 JSON 备份到 App 外部文件目录，返回提示文案 */
    fun exportBackupToFile(): String {
        return try {
            val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
            val file = java.io.File(dir, "qingjizhang_backup_${System.currentTimeMillis()}.json")
            val sb = StringBuilder()
            sb.append("{\"version\":1,\"exportedAt\":${System.currentTimeMillis()},\"transactions\":[")
            val txns = dao.allTxns()
            txns.forEachIndexed { i, t ->
                if (i > 0) sb.append(",")
                sb.append("{\"id\":${t.id},\"amountCents\":${t.amountCents},\"direction\":\"${t.direction.name}\",")
                sb.append("\"categoryId\":\"${esc(t.categoryId)}\",\"merchant\":\"${esc(t.merchant)}\",")
                sb.append("\"channel\":\"${esc(t.channel)}\",\"occurredAt\":${t.occurredAt},\"status\":\"${t.status.name}\",")
                sb.append("\"refundedCents\":${t.refundedCents},\"source\":\"${t.source.name}\",\"note\":\"${esc(t.note)}\"}")
            }
            sb.append("],\"refunds\":[")
            val refunds = dao.allRefunds()
            refunds.forEachIndexed { i, r ->
                if (i > 0) sb.append(",")
                sb.append("{\"id\":${r.id},\"originalTxnId\":${r.originalTxnId ?: "null"},\"amountCents\":${r.amountCents},")
                sb.append("\"occurredAt\":${r.occurredAt},\"status\":\"${r.status.name}\",\"source\":\"${r.source.name}\"}")
            }
            sb.append("],\"rules\":[")
            val rules = dao.allRules().filter { !it.builtin }
            rules.forEachIndexed { i, r ->
                if (i > 0) sb.append(",")
                sb.append("{\"keyword\":\"${esc(r.keyword)}\",\"categoryId\":\"${esc(r.categoryId)}\",\"priority\":${r.priority}}")
            }
            sb.append("]}")
            file.writeText(sb.toString(), Charsets.UTF_8)
            "已导出到：${file.absolutePath}"
        } catch (e: Exception) {
            "导出失败：${e.message}"
        }
    }

    private fun esc(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "")

    /** 导入解析好的行；返回 (新增, 去重跳过, 退款命中) */
    fun importRows(rows: List<ImportRow>): Triple<Int, Int, Int> {
        var added = 0; var dup = 0; var refundHit = 0
        for (row in rows) {
            if (row.isRefund) {
                // 退款行走退款溯源
                val orig = RefundMatcher.match(dao.allTxns(), row.amountCents, row.merchant, "导入", row.occurredAt)
                val refundId = dao.insertRefund(
                    Refund(
                        originalTxnId = orig?.id, amountCents = row.amountCents,
                        occurredAt = row.occurredAt, source = SignalSource.IMPORT,
                        rawText = row.rawText, status = RefundStatus.ACTIVE,
                        createdAt = System.currentTimeMillis()
                    )
                )
                if (orig != null) {
                    val nr = (orig.refundedCents + row.amountCents).coerceAtMost(orig.amountCents)
                    dao.updateTxnRefundState(orig.id, nr, RefundMatcher.statusAfter(orig.amountCents, nr))
                    refundHit++
                }
                refresh()
                continue
            }

            val existing = dao.allTxns()
            val dupTxn = Dedupe.findDuplicate(existing, row.amountCents, row.direction, row.merchant, "导入", row.occurredAt)
            if (dupTxn != null) {
                dup++
                continue
            }
            val cat = Classifier.classify(row.merchant, dao.allRules())
            dao.insertTxn(
                Txn(
                    amountCents = row.amountCents, direction = row.direction, categoryId = cat,
                    merchant = row.merchant, note = "", channel = "导入",
                    occurredAt = row.occurredAt, createdAt = System.currentTimeMillis(),
                    source = TxnSource.IMPORT, fingerprint = Dedupe.fingerprint(row.merchant, row.amountCents, row.occurredAt),
                    confidence = 90, rawText = row.rawText
                )
            )
            added++
        }
        refresh()
        return Triple(added, dup, refundHit)
    }
}
