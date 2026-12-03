package com.dticpw.precepts.gate

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * 无障碍服务：只订阅受控应用（见 res/xml/gate_accessibility.xml 的 packageNames）的窗口切换事件，
 * 不读取窗口内容。受控应用到前台且不在放行期 → 拉起冷静门。
 */
class GateService : AccessibilityService() {

    private lateinit var store: GateStore
    private var lastLaunch = 0L

    override fun onServiceConnected() {
        store = GateStore(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (event.packageName?.toString() != GatePolicy.TARGET_PACKAGE) return
        if (GateActivity.visible) return
        if (store.isReleased(System.currentTimeMillis())) return

        // 受控应用启动时会连发多个窗口事件，去抖。
        val elapsed = SystemClock.elapsedRealtime()
        if (elapsed - lastLaunch < 1500) return
        lastLaunch = elapsed

        startActivity(
            Intent(this, GateActivity::class.java)
                .putExtra(GateActivity.EXTRA_TARGET, GatePolicy.TARGET_PACKAGE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    override fun onInterrupt() = Unit

    companion object {
        fun isEnabled(context: Context): Boolean {
            val me = ComponentName(context, GateService::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
