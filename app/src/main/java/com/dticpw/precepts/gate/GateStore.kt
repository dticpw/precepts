package com.dticpw.precepts.gate

import android.content.Context
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 冷静门状态，全部只存手机本地（SharedPreferences）。 */
class GateStore(context: Context) {

    private val prefs = context.getSharedPreferences("gate", Context.MODE_PRIVATE)
    private val stats = context.getSharedPreferences("question_stats", Context.MODE_PRIVATE)

    var releaseUntil: Long
        get() = prefs.getLong(KEY_RELEASE_UNTIL, 0L)
        set(value) = prefs.edit().putLong(KEY_RELEASE_UNTIL, value).apply()

    val lockUntil: Long get() = prefs.getLong(KEY_LOCK_UNTIL, 0L)

    fun isReleased(now: Long) = releaseUntil > now
    fun isLocked(now: Long) = lockUntil > now

    /** 记一次“被冷静门拦下”，返回滑动窗口内（含本次）的次数。 */
    fun recordOpen(now: Long): Int {
        val kept = opens().filter { now - it < KEEP_OPENS_MS } + now
        prefs.edit().putString(KEY_OPENS, kept.joinToString(",")).apply()
        return kept.count { now - it < GatePolicy.OPEN_WINDOW_MS }
    }

    fun opensInWindow(now: Long): Int = opens().count { now - it < GatePolicy.OPEN_WINDOW_MS }

    private fun opens(): List<Long> =
        prefs.getString(KEY_OPENS, "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }

    /** 锁定并返回锁定分钟数。 */
    fun lock(now: Long): Int {
        rollDay(now)
        val index = prefs.getInt(KEY_LOCKS_TODAY, 0) + 1
        val minutes = GatePolicy.lockMinutes(index)
        prefs.edit()
            .putInt(KEY_LOCKS_TODAY, index)
            .putLong(KEY_LOCK_UNTIL, now + minutes * 60_000L)
            .apply()
        return minutes
    }

    fun locksToday(now: Long): Int {
        rollDay(now)
        return prefs.getInt(KEY_LOCKS_TODAY, 0)
    }

    fun emergencyLeft(now: Long): Int {
        rollDay(now)
        return GatePolicy.EMERGENCY_PER_DAY - prefs.getInt(KEY_EMERGENCY_TODAY, 0)
    }

    /** 用掉一次紧急通道：记录理由并放行。 */
    fun useEmergency(now: Long, reason: String) {
        rollDay(now)
        val clean = reason.replace(Regex("[\\t\\r\\n]+"), " ").trim()
        val log = prefs.getString(KEY_EMERGENCY_LOG, "").orEmpty()
            .lines().filter { it.isNotBlank() } + "$now\t$clean"
        prefs.edit()
            .putInt(KEY_EMERGENCY_TODAY, prefs.getInt(KEY_EMERGENCY_TODAY, 0) + 1)
            .putString(KEY_EMERGENCY_LOG, log.takeLast(MAX_EMERGENCY_LOG).joinToString("\n"))
            .putLong(KEY_RELEASE_UNTIL, now + GatePolicy.RELEASE_MS)
            .apply()
    }

    /** 紧急通道记录，新的在前：(时间戳, 理由)。 */
    fun emergencyLog(): List<Pair<Long, String>> =
        prefs.getString(KEY_EMERGENCY_LOG, "").orEmpty().lines().mapNotNull { line ->
            val tab = line.indexOf('\t')
            if (tab < 0) null else line.substring(0, tab).toLongOrNull()?.let { it to line.substring(tab + 1) }
        }.reversed()

    fun questionStat(id: String): QuestionStat {
        val parts = stats.getString(id, null)?.split(',') ?: return QuestionStat()
        return QuestionStat(
            lastAsked = parts.getOrNull(0)?.toLongOrNull() ?: 0L,
            wrongCount = parts.getOrNull(1)?.toIntOrNull() ?: 0,
            lastCorrect = parts.getOrNull(2) == "1",
        )
    }

    fun recordAnswer(id: String, now: Long, correct: Boolean) {
        val wrong = questionStat(id).wrongCount + if (correct) 0 else 1
        stats.edit().putString(id, "$now,$wrong,${if (correct) 1 else 0}").apply()
    }

    private fun rollDay(now: Long) {
        val today = LocalDate.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault()).toString()
        if (prefs.getString(KEY_DAY, null) != today) {
            prefs.edit()
                .putString(KEY_DAY, today)
                .putInt(KEY_LOCKS_TODAY, 0)
                .putInt(KEY_EMERGENCY_TODAY, 0)
                .apply()
        }
    }

    companion object {
        private const val KEY_RELEASE_UNTIL = "release_until"
        private const val KEY_LOCK_UNTIL = "lock_until"
        private const val KEY_OPENS = "opens"
        private const val KEY_DAY = "day"
        private const val KEY_LOCKS_TODAY = "locks_today"
        private const val KEY_EMERGENCY_TODAY = "emergency_today"
        private const val KEY_EMERGENCY_LOG = "emergency_log"
        private const val KEEP_OPENS_MS = 24 * 60 * 60_000L
        private const val MAX_EMERGENCY_LOG = 100
    }
}
