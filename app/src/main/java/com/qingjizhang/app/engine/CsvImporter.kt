package com.qingjizhang.app.engine

import com.qingjizhang.app.data.Direction
import com.qingjizhang.app.data.ImportRow
import com.qingjizhang.app.data.Money
import java.nio.charset.Charset

/**
 * 解析微信支付 / 支付宝导出的 CSV 账单。
 * 微信：表头含 "交易时间,交易类型,交易对方,商品,收/支,金额(元),..."，编码 UTF-8(带BOM)
 * 支付宝：表头含 "交易时间,交易分类,交易对方,对方账号,商品说明,收/支,金额,收/付款方式,交易状态,..."，编码 GBK
 */
object CsvImporter {

    fun decode(bytes: ByteArray): String {
        // 支付宝导出为 GBK；微信为 UTF-8。先看 BOM，再尝试用 UTF-8 解码是否出现替换符
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        val utf8 = String(bytes, Charsets.UTF_8)
        if (!utf8.contains('\uFFFD')) return utf8
        return try { String(bytes, Charset.forName("GBK")) } catch (e: Exception) { utf8 }
    }

    fun parse(content: String): List<ImportRow> {
        val lines = content.split("\n", "\r\n").map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()

        // 找到表头行（含"交易时间"）
        val headerIdx = lines.indexOfFirst { it.contains("交易时间") }
        if (headerIdx < 0) return emptyList()
        val headerLine = lines[headerIdx]

        // 检测是微信还是支付宝
        val isAlipay = headerLine.contains("交易分类") || headerLine.contains("商品说明") || headerLine.contains("收/付款方式")
        val isWechat = headerLine.contains("交易类型") && headerLine.contains("收/支")

        val rows = ArrayList<ImportRow>()
        for (i in (headerIdx + 1) until lines.size) {
            val cols = splitCsv(lines[i])
            if (cols.size < 5) continue
            val row = if (isAlipay) parseAlipay(cols) else if (isWechat) parseWechat(cols) else parseGeneric(cols)
            if (row != null) rows.add(row)
        }
        return rows
    }

    /** 简单 CSV 分行（支持引号包裹） */
    private fun splitCsv(line: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var inQuote = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuote && i + 1 < line.length && line[i + 1] == '"') { sb.append('"'); i++ }
                    else inQuote = !inQuote
                }
                c == ',' && !inQuote -> { out.add(sb.toString().trim()); sb.clear() }
                else -> sb.append(c)
            }
            i++
        }
        out.add(sb.toString().trim())
        return out
    }

    // 微信：交易时间,交易类型,交易对方,商品,收/支,金额(元),支付方式,当前状态,交易单号,...
    private fun parseWechat(c: List<String>): ImportRow? {
        val time = Money.parseCsvTime(c.getOrElse(0) { "" }) ?: return null
        val merchant = c.getOrElse(2) { "" }.ifBlank { c.getOrElse(3) { "" } }
        val inOut = c.getOrElse(4) { "" }
        val amount = Money.parseYuanToCents(c.getOrElse(5) { "" } ) ?: return null
        val status = c.getOrElse(7) { "" }
        val isRefund = inOut.contains("收入") && (status.contains("已退款") || status.contains("退款"))
        if (inOut.contains("中性") || inOut.isBlank()) return null
        val direction = if (inOut.contains("收入")) Direction.INCOME else Direction.EXPENSE
        return ImportRow(time, merchant, amount, direction, isRefund, c.joinToString(","))
    }

    // 支付宝：交易时间,交易分类,交易对方,对方账号,商品说明,收/支,金额,收/付款方式,交易状态,...
    private fun parseAlipay(c: List<String>): ImportRow? {
        val time = Money.parseCsvTime(c.getOrElse(0) { "" }) ?: return null
        val merchant = c.getOrElse(2) { "" }.ifBlank { c.getOrElse(4) { "" } }
        val inOut = c.getOrElse(5) { "" }
        val amount = Money.parseYuanToCents(c.getOrElse(6) { "" }) ?: return null
        val status = c.getOrElse(8) { "" }
        if (inOut.isBlank() || inOut.contains("不计收支")) return null
        val isRefund = status.contains("退款") || status.contains("已退")
        val direction = if (inOut.contains("收入")) Direction.INCOME else Direction.EXPENSE
        return ImportRow(time, merchant, amount, direction, isRefund, c.joinToString(","))
    }

    // 兜底：时间,商户,金额 等简单格式
    private fun parseGeneric(c: List<String>): ImportRow? {
        val time = Money.parseCsvTime(c.getOrElse(0) { "" }) ?: return null
        val amount = Money.parseYuanToCents(c.lastOrNull { it.isNotBlank() && it.none { ch -> ch.isLetter() } && it.any { ch -> ch.isDigit() } } ?: "") ?: return null
        return ImportRow(time, c.getOrElse(1) { "导入" }, amount, Direction.EXPENSE, false, c.joinToString(","))
    }
}
