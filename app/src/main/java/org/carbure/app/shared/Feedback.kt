package org.carbure.app.shared

import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import android.view.View

/** Success haptic and click, played after pointing or recategorising a transaction. */
fun View.playSuccessFeedback() {
    performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    playSoundEffect(SoundEffectConstants.CLICK)
}
