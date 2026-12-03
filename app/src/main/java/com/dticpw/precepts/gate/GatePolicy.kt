package com.dticpw.precepts.gate

/** 冷静门规则。纯函数，不依赖 Android，便于单元测试。 */
object GatePolicy {
    const val TARGET_PACKAGE = "tv.danmaku.bili"
    const val TARGET_LABEL = "B 站"

    /** 答对或走紧急通道后的放行时长。 */
    const val RELEASE_MS = 15 * 60_000L

    /** 统计“短期内连续访问”的滑动窗口。 */
    const val OPEN_WINDOW_MS = 60 * 60_000L

    /** 一轮答题允许错几次；再错就锁定。 */
    const val MISTAKES_ALLOWED = 1

    const val EMERGENCY_PER_DAY = 2
    const val EMERGENCY_WAIT_SECONDS = 60
    const val EMERGENCY_MIN_REASON_CHARS = 4

    data class Challenge(val level: Int, val questionCount: Int)

    /** [opensInWindow] 包含本次打开。 */
    fun challengeFor(opensInWindow: Int): Challenge = when {
        opensInWindow <= 1 -> Challenge(level = 1, questionCount = 1)
        opensInWindow <= 3 -> Challenge(level = 2, questionCount = 1)
        else -> Challenge(level = 3, questionCount = 2)
    }

    /** [lockIndexToday] 从 1 开始：当天第几次被锁。 */
    fun lockMinutes(lockIndexToday: Int): Int = when (lockIndexToday) {
        1 -> 10
        2 -> 30
        else -> 60
    }

    fun isCorrect(selected: Set<Int>, answer: Set<Int>): Boolean = selected == answer
}
