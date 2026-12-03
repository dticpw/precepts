package com.dticpw.precepts

import android.Manifest
import android.os.Build
import android.os.Bundle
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dticpw.precepts.capability.Haptics
import com.dticpw.precepts.capability.Notifier
import com.dticpw.precepts.ui.theme.PreceptsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Notifier(this).ensureChannels()
        setContent { PreceptsTheme { HomeScreen() } }
    }
}

@Composable
private fun HomeScreen() {
    val context = LocalContext.current
    val notifier = remember { Notifier(context) }
    val haptics = remember { Haptics(context) }
    var notifyGranted by remember { mutableStateOf(notifier.hasPermission()) }

    val requestNotify = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifyGranted = granted }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
