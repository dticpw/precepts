package com.dticpw.precepts.capability

import android.content.Context
import android.os.VibrationEffect
import android.os.VibratorManager

/** 震动能力。VIBRATE 是普通权限，安装即获得，无需弹窗授权。 */
class Haptics(context: Context) {

    private val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator

    fun available(): Boolean = vibrator?.hasVibrator() == true

    /** 短-停-短，用作“提醒你注意”的节奏。 */
    fun nudge() {
        vibrator?.vibrate(
            VibrationEffect.createWaveform(longArrayOf(0, 120, 120, 120), -1)
        )
    }
}
