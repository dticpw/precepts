package com.dticpw.precepts.gate

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.random.Random

/** 一次冷静门的答题流程（状态机）。preview 模式不写入任何状态。 */
class GateSession(
    private val store: GateStore,
    private val bank: QuestionBank,
    val preview: Boolean,
    private val onPass: () -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    sealed interface Phase {
        data class Asking(
            val question: Question,
            val index: Int,
            val total: Int,
            val level: Int,
            val opensInWindow: Int,
        ) : Phase

        data class Answered(
            val asking: Asking,
            val selected: Set<Int>,
            val correct: Boolean,
            /** 非空表示本题答错导致锁定。 */
            val lockedMinutes: Int?,
            val finished: Boolean,
        ) : Phase

        data class Locked(val until: Long) : Phase
        data class Emergency(val returnTo: Phase) : Phase
    }

    var phase by mutableStateOf<Phase>(Phase.Locked(0))
        private set

    private var challenge = GatePolicy.challengeFor(1)
    private var opens = 1
    private var mistakes = 0
    private var correctCount = 0
    private val asked = mutableSetOf<String>()

    fun start() {
        val now = clock()
        if (!preview && store.isLocked(now)) {
            phase = Phase.Locked(store.lockUntil)
            return
        }
        opens = if (preview) 1 else store.recordOpen(now)
        challenge = GatePolicy.challengeFor(opens)
        mistakes = 0
        correctCount = 0
        asked.clear()
        nextQuestion()
    }

    private fun nextQuestion() {
        val q = bank.pick(challenge.level, asked, clock(), store::questionStat).shuffled(Random.Default)
        asked += q.id
        phase = Phase.Asking(q, correctCount + 1, challenge.questionCount, challenge.level, opens)
    }

    fun submit(selected: Set<Int>) {
        val asking = phase as? Phase.Asking ?: return
        val now = clock()
        val correct = GatePolicy.isCorrect(selected, asking.question.answer)
        if (!preview) store.recordAnswer(asking.question.id, now, correct)

        var locked: Int? = null
        if (correct) {
            correctCount++
        } else {
            mistakes++
            if (mistakes > GatePolicy.MISTAKES_ALLOWED) {
                locked = if (preview) GatePolicy.lockMinutes(1) else store.lock(now)
            }
        }
        phase = Phase.Answered(
            asking = asking,
            selected = selected,
            correct = correct,
            lockedMinutes = locked,
            finished = correct && correctCount >= challenge.questionCount,
        )
    }

    fun proceed() {
        val answered = phase as? Phase.Answered ?: return
        when {
            answered.lockedMinutes != null ->
                phase = Phase.Locked(if (preview) clock() + answered.lockedMinutes * 60_000L else store.lockUntil)
            answered.finished -> {
                if (!preview) store.releaseUntil = clock() + GatePolicy.RELEASE_MS
                onPass()
            }
            else -> nextQuestion()
        }
    }

    fun emergencyLeft(): Int = if (preview) GatePolicy.EMERGENCY_PER_DAY else store.emergencyLeft(clock())

    fun openEmergency() {
        if (phase !is Phase.Emergency && emergencyLeft() > 0) phase = Phase.Emergency(phase)
    }

    fun cancelEmergency() {
        (phase as? Phase.Emergency)?.let { phase = it.returnTo }
    }

    fun confirmEmergency(reason: String) {
        if (phase !is Phase.Emergency || emergencyLeft() <= 0) return
        if (!preview) store.useEmergency(clock(), reason)
        onPass()
    }
}
