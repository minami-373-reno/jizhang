package com.qingjizhang.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Money {
    /** 元字符串 → 分。支持 1,234.50 / ¥12.5 / 12 元 */
    fun parseYuanToCents(text: String): Long? {
        val cleaned = text.replace(",", "").replace("，", "").trim()
        val v = cleaned.toDoubleOrNull() ?: return null
        if (v <= 0) return null
        return Math.round(v * 100)
    }

    /** 分 → "1,234.50" */
    fun formatCents(cents: Long): String {
        val neg = cents < 0
        val abs = Math.abs(cents)
        val yuan = abs / 100
        val fen = abs % 100
        val s = String.format(Locale.US, "%,d.%02d", yuan, fen)
        return if (neg) "-$s" else s
    }

    fun formatSigned(cents: Long, direction: Direction): String =
        if (direction == Direction.EXPENSE) "-" + formatCents(cents) else "+" + formatCents(cents)

    private val dfFull = SimpleDateFormat("MM月dd日 HH:mm", Locale.CHINA)
    private val dfDay = SimpleDateFormat("MM月dd日", Locale.CHINA)
    private val dfTime = SimpleDateFormat("HH:mm", Locale.CHINA)
    private val dfMonth = SimpleDateFormat("yyyy年MM月", Locale.CHINA)
    private val dfKey = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
    private val dfCsv = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
    private val dfCsv2 = SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.CHINA)

    fun fmtFull(t: Long): String = dfFull.format(Date(t))
    fun fmtDay(t: Long): String = dfDay.format(Date(t))
    fun fmtTime(t: Long): String = dfTime.format(Date(t))
    fun fmtMonth(t: Long): String = dfMonth.format(Date(t))
    fun fmtDayKey(t: Long): String = dfKey.format(Date(t))

    fun parseCsvTime(s: String): Long? {
        val t = s.trim()
        return try { dfCsv.parse(t)?.time } catch (e: Exception) {
            try { dfCsv2.parse(t)?.time } catch (e2: Exception) { null }
        }
    }

    /** 时间桶：向下取整到 bucketMinutes 分钟，用于去重指纹 */
    fun timeBucket(t: Long, bucketMinutes: Int = 5): Long {
        val ms = bucketMinutes * 60_000L
        return t / ms * ms
    }

    fun monthRange(t: Long): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        cal.timeInMillis = t
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        return start to cal.timeInMillis
    }

    fun daysAgo(t: Long, now: Long): Long = (now - t) / 86_400_000L
}
