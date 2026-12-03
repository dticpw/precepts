package com.dticpw.precepts.gate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class GatePolicyTest {

    @Test
    fun challengeEscalatesWithOpens() {
        assertEquals(GatePolicy.Challenge(1, 1), GatePolicy.challengeFor(1))
        assertEquals(GatePolicy.Challenge(2, 1), GatePolicy.challengeFor(2))
        assertEquals(GatePolicy.Challenge(2, 1), GatePolicy.challengeFor(3))
        assertEquals(GatePolicy.Challenge(3, 2), GatePolicy.challengeFor(4))
        assertEquals(GatePolicy.Challenge(3, 2), GatePolicy.challengeFor(20))
    }

    @Test
    fun lockEscalatesPerDay() {
        assertEquals(10, GatePolicy.lockMinutes(1))
        assertEquals(30, GatePolicy.lockMinutes(2))
        assertEquals(60, GatePolicy.lockMinutes(3))
        assertEquals(60, GatePolicy.lockMinutes(9))
    }

    @Test
    fun multiSelectNeedsExactSet() {
        assertTrue(GatePolicy.isCorrect(setOf(0, 2), setOf(2, 0)))
        assertFalse(GatePolicy.isCorrect(setOf(0), setOf(0, 2)))
        assertFalse(GatePolicy.isCorrect(setOf(0, 1, 2), setOf(0, 2)))
    }
}

class QuestionBankTest {

    private val bank = QuestionBank.parse(File("src/main/assets/questions.json").readText(Charsets.UTF_8))

    @Test
    fun bankIsWellFormed() {
        val ids = bank.questions.map { it.id }
        assertEquals("题目 id 重复", ids.size, ids.toSet().size)
        for (q in bank.questions) {
            assertTrue("${q.id} 难度越界", q.level in 1..3)
            assertTrue("${q.id} 选项过少", q.options.size >= 2)
            assertEquals("${q.id} 选项重复", q.options.size, q.options.toSet().size)
            assertTrue("${q.id} 没有答案", q.answer.isNotEmpty())
            assertTrue("${q.id} 答案下标越界", q.answer.all { it in q.options.indices })
            assertTrue("${q.id} 缺少解析", q.explain.isNotBlank())
        }
        // 最高难度每轮要 2 道，题量至少要够连续几轮不重复。
        for (level in 1..3) {
            assertTrue("难度 $level 题量不足", bank.questions.count { it.level == level } >= 10)
        }
    }

    @Test
    fun shuffleKeepsAnswerText() {
        val random = Random(42)
        for (q in bank.questions) {
            val s = q.shuffled(random)
            assertEquals(q.answer.map { q.options[it] }.toSet(), s.answer.map { s.options[it] }.toSet())
            assertEquals(q.multi, s.multi)
        }
    }

    @Test
    fun pickPrefersLevelAndAvoidsExcluded() {
        val now = 10_000_000_000L
        val noStats: (String) -> QuestionStat = { QuestionStat() }
        repeat(50) {
            val q = bank.pick(level = 3, exclude = setOf("math-007"), now = now, stat = noStats, random = Random(it))
            assertEquals(3, q.level)
            assertTrue(q.id != "math-007")
        }
    }

    @Test
    fun pickAvoidsRecentlyAsked() {
        val now = 10_000_000_000L
        val level1 = bank.questions.filter { it.level == 1 }
        val fresh = level1.first().id
        // 除了一道以外，其余同级题都刚出过且答对了。
        val stat: (String) -> QuestionStat = { id ->
            if (id == fresh) QuestionStat() else QuestionStat(lastAsked = now - 1000, lastCorrect = true)
        }
        repeat(20) {
            assertEquals(fresh, bank.pick(1, emptySet(), now, stat, Random(it)).id)
        }
    }
}
