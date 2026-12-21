package org.carbure.app.shared.components

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop

/**
 * State of a secure text field (a password) kept in step with [value], which stays in the view model:
 * what is typed goes to [onValueChange], and a [value] changed from outside, such as a form cleared
 * after saving, replaces the text.
 */
@Composable
internal fun rememberSyncedTextFieldState(value: String, onValueChange: (String) -> Unit): TextFieldState {
    val state = rememberTextFieldState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    // Texts sent to the view model and not yet seen back in [value]: while typing fast, [value]
    // lags behind the field and must not bring back an older text
    val sent = remember { mutableListOf<String>() }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.drop(1).collect {
            sent += it
            latestOnValueChange(it)
        }
    }
    LaunchedEffect(value) {
        val seen = sent.lastIndexOf(value)
        when {
            value == state.text.toString() -> sent.clear()

            seen >= 0 -> repeat(seen + 1) { sent.removeAt(0) }

            else -> {
                sent.clear()
                state.setTextAndPlaceCursorAtEnd(value)
            }
        }
    }
    return state
}
