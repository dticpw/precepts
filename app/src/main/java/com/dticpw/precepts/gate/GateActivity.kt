package com.dticpw.precepts.gate

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dticpw.precepts.ui.theme.PreceptsTheme
import kotlinx.coroutines.delay

class GateActivity : ComponentActivity() {

    private lateinit var session: GateSession
    private var target: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preview = intent.getBooleanExtra(EXTRA_PREVIEW, false)
        target = intent.getStringExtra(EXTRA_TARGET)
        session = GateSession(
            store = GateStore(this),
            bank = QuestionBank.load(this),
            preview = preview,
            onPass = ::pass,
        )
        session.start()
        onBackPressedDispatcher.addCallback(this) { leave() }
        setContent {
            PreceptsTheme {
                GateScreen(session, onLeave = ::leave, onRestart = session::start)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        visible = true
    }

    override fun onPause() {
        super.onPause()
        visible = false
    }

    /** 放行：回到受控应用。 */
    private fun pass() {
        if (!session.preview) {
            target?.let { pkg ->
                packageManager.getLaunchIntentForPackage(pkg)?.let {
                    startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
        finish()
    }

    /** 不进入：回桌面。预览模式直接关闭。 */
    private fun leave() {
        if (!session.preview) {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        finish()
    }

    companion object {
        const val EXTRA_TARGET = "target"
        const val EXTRA_PREVIEW = "preview"

        @Volatile
        var visible: Boolean = false
            private set
    }
}

private val Good = Color(0xFF2E7D4F)
private val Bad = Color(0xFFB3261E)

@Composable
private fun GateScreen(session: GateSession, onLeave: () -> Unit, onRestart: () -> Unit) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                if (session.preview) "冷静门 · 预览" else "冷静门",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            AnimatedContent(targetState = session.phase, label = "phase") { phase ->
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (phase) {
                        is GateSession.Phase.Asking -> AskingView(phase, session::submit)
                        is GateSession.Phase.Answered -> AnsweredView(phase, session::proceed)
                        is GateSession.Phase.Locked -> LockedView(phase, onLeave, onRestart)
                        is GateSession.Phase.Emergency -> EmergencyView(
                            onCancel = session::cancelEmergency,
                            onConfirm = session::confirmEmergency,
                        )
                    }
                }
            }

            val phase = session.phase
            if (phase !is GateSession.Phase.Emergency) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (phase !is GateSession.Phase.Locked) {
                        TextButton(onClick = onLeave) { Text("不看了，回桌面") }
                    }
                    val left = session.emergencyLeft()
                    TextButton(onClick = session::openEmergency, enabled = left > 0) {
                        Text("紧急通道（今日剩 $left 次）")
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(asking: GateSession.Phase.Asking) {
    Text(
        "1 小时内第 ${asking.opensInWindow} 次打开 ${GatePolicy.TARGET_LABEL} · " +
            "难度 ${"★".repeat(asking.level)} · 第 ${asking.index}/${asking.total} 题",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        asking.question.category + if (asking.question.multi) " · 多选" else "",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
    )
    Text(asking.question.prompt, style = MaterialTheme.typography.headlineSmall)
}

@Composable
private fun AskingView(asking: GateSession.Phase.Asking, onSubmit: (Set<Int>) -> Unit) {
    var selected by remember(asking) { mutableStateOf(emptySet<Int>()) }
    Header(asking)
    asking.question.options.forEachIndexed { i, text ->
        val on = i in selected
        OptionRow(
            text = text,
            border = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            highlight = on,
            onClick = {
                selected = when {
                    asking.question.multi -> if (on) selected - i else selected + i
                    else -> setOf(i)
                }
            },
        )
    }
    Button(
        onClick = { onSubmit(selected) },
        enabled = selected.isNotEmpty(),
        modifier = Modifier.fillMaxWidth(),
    ) { Text("提交") }
}

@Composable
private fun AnsweredView(answered: GateSession.Phase.Answered, onProceed: () -> Unit) {
    Header(answered.asking)
    val q = answered.asking.question
    q.options.forEachIndexed { i, text ->
        val isAnswer = i in q.answer
        val picked = i in answered.selected
        OptionRow(
            text = text + when {
                isAnswer -> "  ✓"
                picked -> "  ✗"
                else -> ""
            },
            border = when {
                isAnswer -> Good
                picked -> Bad
                else -> MaterialTheme.colorScheme.outlineVariant
            },
            highlight = isAnswer || picked,
            onClick = null,
        )
    }
    Text(
        if (answered.correct) "答对了" else "答错了",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = if (answered.correct) Good else Bad,
    )
    if (q.explain.isNotBlank()) {
        Text(q.explain, style = MaterialTheme.typography.bodyMedium)
    }
    answered.lockedMinutes?.let {
        Text("连续答错，${GatePolicy.TARGET_LABEL}将锁定 $it 分钟。", color = Bad)
    }
    Button(onClick = onProceed, modifier = Modifier.fillMaxWidth()) {
        Text(
            when {
                answered.lockedMinutes != null -> "知道了"
                answered.finished -> "进入 ${GatePolicy.TARGET_LABEL}"
                answered.correct -> "下一题"
                else -> "换一道"
            }
        )
    }
}

@Composable
private fun LockedView(locked: GateSession.Phase.Locked, onLeave: () -> Unit, onRestart: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(locked) {
        while (now < locked.until) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val left = ((locked.until - now) / 1000).coerceAtLeast(0)
    Text("先冷静一下", style = MaterialTheme.typography.headlineMedium)
    if (left > 0) {
        Text(
            "%d:%02d".format(left / 60, left % 60),
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text("${GatePolicy.TARGET_LABEL}暂时锁定。去做点别的吧。")
        Button(onClick = onLeave, modifier = Modifier.fillMaxWidth()) { Text("回到桌面") }
    } else {
        Text("锁定已结束，可以重新答题。")
        Button(onClick = onRestart, modifier = Modifier.fillMaxWidth()) { Text("重新答题") }
        OutlinedButton(onClick = onLeave, modifier = Modifier.fillMaxWidth()) { Text("回到桌面") }
    }
}

@Composable
private fun EmergencyView(onCancel: () -> Unit, onConfirm: (String) -> Unit) {
    var reason by remember { mutableStateOf("") }
    var wait by remember { mutableIntStateOf(GatePolicy.EMERGENCY_WAIT_SECONDS) }
    LaunchedEffect(Unit) {
        while (wait > 0) {
            delay(1000)
            wait--
        }
    }
    val reasonOk = reason.trim().length >= GatePolicy.EMERGENCY_MIN_REASON_CHARS
    Text("紧急通道", style = MaterialTheme.typography.headlineMedium)
    Text(
        "写下这次必须打开 ${GatePolicy.TARGET_LABEL}的具体理由，等待结束后放行 " +
            "${GatePolicy.RELEASE_MS / 60_000} 分钟。理由会被记录。",
        style = MaterialTheme.typography.bodyMedium,
    )
    OutlinedTextField(
        value = reason,
        onValueChange = { reason = it },
        label = { Text("理由（至少 ${GatePolicy.EMERGENCY_MIN_REASON_CHARS} 个字）") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 2,
    )
    Button(
        onClick = { onConfirm(reason.trim()) },
        enabled = wait == 0 && reasonOk,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(if (wait > 0) "请等待 $wait 秒" else "确认进入") }
    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("算了，返回") }
}

@Composable
private fun OptionRow(text: String, border: Color, highlight: Boolean, onClick: (() -> Unit)?) {
    val shape = RoundedCornerShape(14.dp)
    val bg = if (highlight) border.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface
    val content: @Composable () -> Unit = {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = bg, border = BorderStroke(1.5.dp, border),
            modifier = Modifier.fillMaxWidth(), content = content)
    } else {
        Surface(shape = shape, color = bg, border = BorderStroke(1.5.dp, border),
            modifier = Modifier.fillMaxWidth(), content = content)
    }
}
