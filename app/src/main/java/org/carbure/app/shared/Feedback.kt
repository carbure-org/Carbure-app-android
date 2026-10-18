package org.carbure.app.shared

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import android.view.View

/** Success haptic and click, played after pointing or recategorising a transaction. */
fun View.playSuccessFeedback() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.VIRTUAL_KEY
    }
    performHapticFeedback(constant)
    playSoundEffect(SoundEffectConstants.CLICK)
}
