package com.qingjizhang.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DbHelper(context: Context) : SQLiteOpenHelper(context, "ledger.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE transactions(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                amount_cents INTEGER NOT NULL,
                direction TEXT NOT NULL,
                category_id TEXT NOT NULL,
                merchant TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                channel TEXT NOT NULL DEFAULT '',
                occurred_at INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'NORMAL',
                refunded_cents INTEGER NOT NULL DEFAULT 0,
                source TEXT NOT NULL,
                fingerprint TEXT NOT NULL,
                confidence INTEGER NOT NULL DEFAULT 100,
                raw_text TEXT NOT NULL DEFAULT ''
            )"""
        )
        db.execSQL("CREATE INDEX idx_txn_occurred ON transactions(occurred_at)")
        db.execSQL(
            """CREATE TABLE refunds(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                original_txn_id INTEGER,
                amount_cents INTEGER NOT NULL,
                occurred_at INTEGER NOT NULL,
                source TEXT NOT NULL,
                raw_text TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL DEFAULT 'ACTIVE',
                created_at INTEGER NOT NULL
            )"""
        )
        db.execSQL("CREATE INDEX idx_refund_txn ON refunds(original_txn_id)")
        db.execSQL(
            """CREATE TABLE raw_signals(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                source TEXT NOT NULL,
                package_name TEXT NOT NULL DEFAULT '',
                raw_text TEXT NOT NULL,
                parsed_amount INTEGER,
                parsed_merchant TEXT,
                parsed_kind TEXT NOT NULL,
                occurred_at INTEGER NOT NULL,
                match_state TEXT NOT NULL,
                txn_id INTEGER
            )"""
        )
        db.execSQL("CREATE INDEX idx_signal_time ON raw_signals(occurred_at)")
        db.execSQL(
            """CREATE TABLE rules(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                keyword TEXT NOT NULL,
                category_id TEXT NOT NULL,
                priority INTEGER NOT NULL DEFAULT 10,
                builtin INTEGER NOT NULL DEFAULT 0
            )"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1 暂无迁移；后续版本在此追加 ALTER TABLE
    }
}

class LedgerDao(private val helper: DbHelper) {
    private val db: SQLiteDatabase get() = helper.writableDatabase

    // ---------- 交易 ----------
    fun insertTxn(t: Txn): Long {
        val cv = ContentValues().apply {
            put("amount_cents", t.amountCents)
            put("direction", t.direction.name)
            put("category_id", t.categoryId)
            put("merchant", t.merchant)
            put("note", t.note)
            put("channel", t.channel)
            put("occurred_at", t.occurredAt)
            put("created_at", t.createdAt)
            put("status", t.status.name)
            put("refunded_cents", t.refundedCents)
            put("source", t.source.name)
            put("fingerprint", t.fingerprint)
            put("confidence", t.confidence)
            put("raw_text", t.rawText)
        }
        return db.insert("transactions", null, cv)
    }

    fun updateTxnCategory(id: Long, categoryId: String) {
        db.update("transactions", ContentValues().apply { put("category_id", categoryId) }, "id=?", arrayOf(id.toString()))
    }

    fun updateTxnRefundState(id: Long, refundedCents: Long, status: TxnStatus) {
        val cv = ContentValues().apply {
            put("refunded_cents", refundedCents)
            put("status", status.name)
        }
        db.update("transactions", cv, "id=?", arrayOf(id.toString()))
    }

    fun updateTxnConfidence(id: Long, confidence: Int, rawText: String) {
        val cv = ContentValues().apply {
            put("confidence", confidence)
            put("raw_text", rawText)
        }
        db.update("transactions", cv, "id=?", arrayOf(id.toString()))
    }

    fun deleteTxn(id: Long) {
        db.delete("transactions", "id=?", arrayOf(id.toString()))
    }

    fun allTxns(): List<Txn> = queryTxns(null, null)

    fun txnById(id: Long): Txn? = queryTxns("id=?", arrayOf(id.toString())).firstOrNull()

    fun txnsBetween(start: Long, end: Long): List<Txn> =
        queryTxns("occurred_at>=? AND occurred_at<?", arrayOf(start.toString(), end.toString()))

    private fun queryTxns(where: String?, args: Array<String>?): List<Txn> {
        val list = ArrayList<Txn>()
        db.query("transactions", null, where, args, null, null, "occurred_at DESC, id DESC").use { c ->
            while (c.moveToNext()) list.add(c.toTxn())
        }
        return list
    }

    private fun Cursor.toTxn(): Txn = Txn(
        id = getLong(getColumnIndexOrThrow("id")),
        amountCents = getLong(getColumnIndexOrThrow("amount_cents")),
        direction = Direction.valueOf(getString(getColumnIndexOrThrow("direction"))),
        categoryId = getString(getColumnIndexOrThrow("category_id")),
        merchant = getString(getColumnIndexOrThrow("merchant")),
        note = getString(getColumnIndexOrThrow("note")),
        channel = getString(getColumnIndexOrThrow("channel")),
        occurredAt = getLong(getColumnIndexOrThrow("occurred_at")),
        createdAt = getLong(getColumnIndexOrThrow("created_at")),
        status = TxnStatus.valueOf(getString(getColumnIndexOrThrow("status"))),
        refundedCents = getLong(getColumnIndexOrThrow("refunded_cents")),
        source = TxnSource.valueOf(getString(getColumnIndexOrThrow("source"))),
        fingerprint = getString(getColumnIndexOrThrow("fingerprint")),
        confidence = getInt(getColumnIndexOrThrow("confidence")),
        rawText = getString(getColumnIndexOrThrow("raw_text"))
    )

    // ---------- 退款 ----------
    fun insertRefund(r: Refund): Long {
        val cv = ContentValues().apply {
            put("original_txn_id", r.originalTxnId)
            put("amount_cents", r.amountCents)
            put("occurred_at", r.occurredAt)
            put("source", r.source.name)
            put("raw_text", r.rawText)
            put("status", r.status.name)
            put("created_at", r.createdAt)
        }
        return db.insert("refunds", null, cv)
    }

    fun updateRefundStatus(id: Long, status: RefundStatus) {
        db.update("refunds", ContentValues().apply { put("status", status.name) }, "id=?", arrayOf(id.toString()))
    }

    fun updateRefundOriginal(id: Long, txnId: Long) {
        db.update("refunds", ContentValues().apply { put("original_txn_id", txnId) }, "id=?", arrayOf(id.toString()))
    }

    fun refundById(id: Long): Refund? = queryRefunds("id=?", arrayOf(id.toString())).firstOrNull()

    fun refundsForTxn(txnId: Long): List<Refund> =
        queryRefunds("original_txn_id=? AND status='ACTIVE'", arrayOf(txnId.toString()))

    fun activeRefunds(): List<Refund> = queryRefunds("status='ACTIVE'", null)

    fun unclaimedRefunds(): List<Refund> = queryRefunds("original_txn_id IS NULL AND status='ACTIVE'", null)

    fun allRefunds(): List<Refund> = queryRefunds(null, null)

    private fun queryRefunds(where: String?, args: Array<String>?): List<Refund> {
        val list = ArrayList<Refund>()
        db.query("refunds", null, where, args, null, null, "occurred_at DESC, id DESC").use { c ->
            while (c.moveToNext()) {
                list.add(
                    Refund(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        originalTxnId = if (c.isNull(c.getColumnIndexOrThrow("original_txn_id"))) null
                        else c.getLong(c.getColumnIndexOrThrow("original_txn_id")),
                        amountCents = c.getLong(c.getColumnIndexOrThrow("amount_cents")),
                        occurredAt = c.getLong(c.getColumnIndexOrThrow("occurred_at")),
                        source = SignalSource.valueOf(c.getString(c.getColumnIndexOrThrow("source"))),
                        rawText = c.getString(c.getColumnIndexOrThrow("raw_text")),
                        status = RefundStatus.valueOf(c.getString(c.getColumnIndexOrThrow("status"))),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return list
    }

    // ---------- 原始信号 ----------
    fun insertSignal(s: RawSignal): Long {
        val cv = ContentValues().apply {
            put("source", s.source.name)
            put("package_name", s.packageName)
            put("raw_text", s.rawText)
            put("parsed_amount", s.parsedAmount)
            put("parsed_merchant", s.parsedMerchant)
            put("parsed_kind", s.parsedKind.name)
            put("occurred_at", s.occurredAt)
            put("match_state", s.matchState.name)
            put("txn_id", s.txnId)
        }
        return db.insert("raw_signals", null, cv)
    }

    fun updateSignalState(id: Long, state: MatchState, txnId: Long?) {
        val cv = ContentValues().apply {
            put("match_state", state.name)
            if (txnId != null) put("txn_id", txnId)
        }
        db.update("raw_signals", cv, "id=?", arrayOf(id.toString()))
    }

    fun unparsedSignals(limit: Int = 50): List<RawSignal> {
        val list = ArrayList<RawSignal>()
        db.query("raw_signals", null, "match_state='UNPARSED'", null, null, null, "occurred_at DESC", limit.toString()).use { c ->
            while (c.moveToNext()) {
                list.add(
                    RawSignal(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        source = SignalSource.valueOf(c.getString(c.getColumnIndexOrThrow("source"))),
                        packageName = c.getString(c.getColumnIndexOrThrow("package_name")),
                        rawText = c.getString(c.getColumnIndexOrThrow("raw_text")),
                        parsedAmount = if (c.isNull(c.getColumnIndexOrThrow("parsed_amount"))) null
                        else c.getLong(c.getColumnIndexOrThrow("parsed_amount")),
                        parsedMerchant = c.getString(c.getColumnIndexOrThrow("parsed_merchant")),
                        parsedKind = SignalKind.valueOf(c.getString(c.getColumnIndexOrThrow("parsed_kind"))),
                        occurredAt = c.getLong(c.getColumnIndexOrThrow("occurred_at")),
                        matchState = MatchState.valueOf(c.getString(c.getColumnIndexOrThrow("match_state"))),
                        txnId = if (c.isNull(c.getColumnIndexOrThrow("txn_id"))) null
                        else c.getLong(c.getColumnIndexOrThrow("txn_id"))
                    )
                )
            }
        }
        return list
    }

    // ---------- 规则 ----------
    fun allRules(): List<Rule> {
        val list = ArrayList<Rule>()
        db.query("rules", null, null, null, null, null, "priority DESC, id DESC").use { c ->
            while (c.moveToNext()) {
                list.add(
                    Rule(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        keyword = c.getString(c.getColumnIndexOrThrow("keyword")),
                        categoryId = c.getString(c.getColumnIndexOrThrow("category_id")),
                        priority = c.getInt(c.getColumnIndexOrThrow("priority")),
                        builtin = c.getInt(c.getColumnIndexOrThrow("builtin")) == 1
                    )
                )
            }
        }
        return list
    }

    fun insertRule(r: Rule): Long {
        val cv = ContentValues().apply {
            put("keyword", r.keyword)
            put("category_id", r.categoryId)
            put("priority", r.priority)
            put("builtin", if (r.builtin) 1 else 0)
        }
        return db.insert("rules", null, cv)
    }

    fun deleteRule(id: Long) {
        db.delete("rules", "id=?", arrayOf(id.toString()))
    }

    fun rulesCount(): Int {
        db.rawQuery("SELECT COUNT(*) FROM rules", null).use { c -> return if (c.moveToFirst()) c.getInt(0) else 0 }
    }
}
