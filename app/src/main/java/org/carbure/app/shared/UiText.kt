package org.carbure.app.shared

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/** A user-facing message produced by a ViewModel, resolved to text by the UI. */
sealed interface UiText {
    /** Arguments may themselves be [UiText], resolved before formatting. */
    data class Resource(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
    data class Raw(val value: String) : UiText

    /** The text in the language of the device. */
    @Composable
    fun asString(): String = when (this) {
        is Resource -> {
            val resolved = args.map { if (it is UiText) it.asString() else it }
            stringResource(id, *resolved.toTypedArray())
        }

        is Raw -> value
    }
}
