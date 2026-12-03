package com.dticpw.precepts.gate

import android.content.Context
import org.json.JSONArray
import kotlin.random.Random

data class Question(
    val id: String,
    val category: String,
    val level: Int,
    val prompt: String,
    val options: List<String>,
    val answer: Set<Int>,
    val explain: String,
    /** 题面标“多选”。答案只有一个的多选题用来防止“只有一个对”的惯性。 */
    val multi: Boolean,
) {
    /** 打乱选项顺序，避免记位置。 */
    fun shuffled(random: Random): Question {
        val order = options.indices.shuffled(random)
        return copy(
            options = order.map { options[it] },
            answer = answer.map { order.indexOf(it) }.toSet(),
        )
    }
}

data class QuestionStat(val lastAsked: Long = 0L, val wrongCount: Int = 0, val lastCorrect: Boolean = false)

class QuestionBank(val questions: List<Question>) {

    /**
     * 选题：同难度优先；上次答错且隔了一天以上的题有 30% 概率回炉；
     * 其余优先选三天内没出过的题。
     */
    fun pick(
        level: Int,
        exclude: Set<String>,
        now: Long,
        stat: (String) -> QuestionStat,
        random: Random = Random.Default,
    ): Question {
        val pool = questions.filter { it.id !in exclude }.ifEmpty { questions }
        val candidates = pool.filter { it.level == level }.ifEmpty { pool }

        val review = candidates.filter {
            val s = stat(it.id)
            s.wrongCount > 0 && !s.lastCorrect && now - s.lastAsked > DAY_MS
        }
        if (review.isNotEmpty() && random.nextDouble() < 0.3) return review.random(random)

        val fresh = candidates.filter { now - stat(it.id).lastAsked > 3 * DAY_MS }
        if (fresh.isNotEmpty()) return fresh.random(random)
        return candidates.minBy { stat(it.id).lastAsked }
    }

    companion object {
        private const val DAY_MS = 24 * 60 * 60_000L

        fun load(context: Context): QuestionBank =
            parse(context.assets.open("questions.json").bufferedReader(Charsets.UTF_8).use { it.readText() })

        fun parse(json: String): QuestionBank {
            val array = JSONArray(json)
            val list = (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                val opts = o.getJSONArray("options")
                val ans = o.getJSONArray("answer")
                val answer = (0 until ans.length()).map { ans.getInt(it) }.toSet()
                Question(
                    id = o.getString("id"),
                    category = o.getString("category"),
                    level = o.getInt("level"),
                    prompt = o.getString("prompt"),
                    options = (0 until opts.length()).map { opts.getString(it) },
                    answer = answer,
                    explain = o.optString("explain"),
                    multi = answer.size > 1 || o.optBoolean("multi", false),
                )
            }
            return QuestionBank(list)
        }
    }
}
