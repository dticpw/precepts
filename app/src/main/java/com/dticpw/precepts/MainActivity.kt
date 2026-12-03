package com.dticpw.precepts

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dticpw.precepts.capability.Haptics
import com.dticpw.precepts.capability.Notifier
import com.dticpw.precepts.gate.GateActivity
import com.dticpw.precepts.gate.GatePolicy
import com.dticpw.precepts.gate.GateService
import com.dticpw.precepts.gate.GateStore
import com.dticpw.precepts.ui.theme.PreceptsTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    /** 每次回到前台 +1，让界面重新读取权限与冷静门状态。 */
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Notifier(this).ensureChannels()
        setContent { PreceptsTheme { HomeScreen(resumeTick) } }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}

@Composable
private fun HomeScreen(resumeTick: Int) {
    val context = LocalContext.current
    val notifier = remember { Notifier(context) }
    val haptics = remember { Haptics(context) }
    val store = remember { GateStore(context) }
    var notifyGranted by remember { mutableStateOf(notifier.hasPermission()) }

    val requestNotify = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifyGranted = granted }

    // resumeTick 变化时重新计算。
    val gateEnabled = remember(resumeTick) { GateService.isEnabled(context) }
    val now = remember(resumeTick) { System.currentTimeMillis() }
    LaunchedEffect(resumeTick) { notifyGranted = notifier.hasPermission() }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("戒律", style = MaterialTheme.typography.headlineLarge)
            Text(
                "先停一下，再决定。",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))

            CapabilityCard(
                title = "冷静门 · ${GatePolicy.TARGET_LABEL}",
                status = if (gateEnabled) "已开启" else "未开启：需要开启无障碍服务「戒律 · 冷静门」",
            ) {
                if (gateEnabled) {
                    Text(gateSummary(store, now), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        "若无障碍里的开关是灰的：先点「应用信息」，右上角菜单 →「允许受限设置」，再回来开启。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }) { Text("打开无障碍设置") }
                }
                OutlinedButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", context.packageName, null))
                    )
                }) { Text("应用信息（受限设置 / 耗电管理）") }
                OutlinedButton(onClick = {
                    context.startActivity(
                        Intent(context, GateActivity::class.java).putExtra(GateActivity.EXTRA_PREVIEW, true)
                    )
                }) { Text("预览冷静门（不计次数）") }
            }

            CapabilityCard(
                title = "通知",
                status = if (notifyGranted) "已授权" else "未授权",
            ) {
                if (!notifyGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Button(onClick = { requestNotify.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                        Text("授权通知")
                    }
                } else {
                    OutlinedButton(onClick = {
                        notifier.show(1, "戒律", "通知通道正常。")
                    }) { Text("发送测试通知") }
                }
            }

            CapabilityCard(
                title = "震动",
                status = if (haptics.available()) "可用" else "设备不支持",
            ) {
                OutlinedButton(onClick = { haptics.nudge() }) { Text("测试震动") }
            }
        }
    }
}

private fun gateSummary(store: GateStore, now: Long): String {
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    val lines = mutableListOf(
        "1 小时内被拦 ${store.opensInWindow(now)} 次 · 今日锁定 ${store.locksToday(now)} 次 · " +
            "紧急通道剩 ${store.emergencyLeft(now)} 次",
    )
    if (store.isReleased(now)) lines += "放行中，至 ${fmt.format(Date(store.releaseUntil))}"
    if (store.isLocked(now)) lines += "锁定中，至 ${fmt.format(Date(store.lockUntil))}"
    store.emergencyLog().firstOrNull()?.let { (t, reason) ->
        lines += "最近一次紧急通道：${SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(t))} · $reason"
    }
    return lines.joinToString("\n")
}

@Composable
private fun CapabilityCard(title: String, status: String, action: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(status, style = MaterialTheme.typography.bodyMedium)
            action()
        }
    }
}
