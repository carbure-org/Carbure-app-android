package org.carbure.app.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.carbure.app.core.network.ProfileApi
import org.carbure.app.features.profile.model.CategoryThreshold
import org.carbure.app.features.profile.model.Channels
import org.carbure.app.features.profile.model.NotificationSettings
import org.carbure.app.features.profile.model.NotificationSettings.Companion.EMAIL
import org.carbure.app.features.profile.model.NotificationSettings.Companion.MAX_BUDGET_THRESHOLD
import org.carbure.app.features.profile.model.NotificationSettings.Companion.MIN_BUDGET_THRESHOLD
import org.carbure.app.features.profile.model.NotificationsUpdate
import org.carbure.app.shared.UiText
import org.carbure.app.shared.apiErrorMessage
import org.carbure.app.shared.errorMessage
import org.carbure.app.shared.runSuspendCatching
import javax.inject.Inject

data class NotificationsUiState(
    val settings: NotificationSettings? = null,
    val isLoading: Boolean = true,
    val loadError: UiText? = null,
    /** Why the last change was not saved; the settings shown are then the saved ones. */
    val error: UiText? = null,
)

/** A threshold being typed: of the large expenses, of all the budgets, or of a category (chosen when no id). */
sealed interface ThresholdEdit {
    data object Expense : ThresholdEdit
    data object Budget : ThresholdEdit
    data class Category(val id: Int?) : ThresholdEdit
}

/** The amount typed for the large expenses, null when it is not one; empty disables the alert. */
fun alertThresholdOf(text: String): String? {
    val value = text.trim().replace(',', '.')
    return value.takeIf { it.isEmpty() || (it.toDoubleOrNull() ?: 0.0) > 0 }
}

/** The percentage typed for a budget alert, null when it is out of the range of the server. */
fun budgetThresholdOf(text: String): Int? =
    text.trim().toIntOrNull()?.takeIf { it in MIN_BUDGET_THRESHOLD..MAX_BUDGET_THRESHOLD }

/**
 * Notifications of the account: the channels of each kind and the alert thresholds. Each
 * change is shown at once and saved; the screen goes back to the saved settings on a failure.
 */
@HiltViewModel
class NotificationsViewModel @Inject constructor(private val api: ProfileApi) : ViewModel() {

    private val _state = MutableStateFlow(NotificationsUiState())
    val state = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(isLoading = it.settings == null, loadError = null) }
        viewModelScope.launch {
            runSuspendCatching { api.notifications() }
                .onSuccess { settings -> _state.update { it.copy(settings = settings, isLoading = false) } }
                .onFailure { error -> _state.update { it.copy(isLoading = false, loadError = errorMessage(error)) } }
        }
    }

    /** Turns [channel] (push or email) of [kind] on or off. */
    fun setChannel(kind: String, channel: String, on: Boolean) = save(
        NotificationsUpdate(preferences = mapOf(kind to mapOf(channel to on))),
    ) {
        val channels = it.preferences[kind] ?: Channels()
        val changed = if (channel == EMAIL) channels.copy(email = on) else channels.copy(push = on)
        it.copy(preferences = it.preferences + (kind to changed))
    }

    /** Amount of a large expense, as [alertThresholdOf] gives it: empty disables the alert. */
    fun setAlertThreshold(amount: String) = save(NotificationsUpdate(alertThreshold = amount)) {
        it.copy(alertThreshold = amount.toDoubleOrNull())
    }

    /** Percentage of the budget from which a budget alert is sent. */
    fun setBudgetThreshold(percent: Int) = save(NotificationsUpdate(budgetThreshold = percent)) {
        it.copy(budgetThreshold = percent)
    }

    /** Whether the threshold of all the budgets applies, besides those of the categories. */
    fun setBudgetAll(all: Boolean) = save(NotificationsUpdate(budgetAll = all)) { it.copy(budgetAll = all) }

    /** Sets the threshold of the budget of [category], added when it had none. */
    fun setCategoryThreshold(category: Int, threshold: Int) {
        val thresholds = _state.value.settings?.budgetThresholds ?: return
        val changed = thresholds.filterNot { it.category == category } + CategoryThreshold(category, threshold)
        save(NotificationsUpdate(budgetThresholds = changed)) { it.copy(budgetThresholds = changed) }
    }

    fun removeCategoryThreshold(category: Int) {
        val thresholds = _state.value.settings?.budgetThresholds ?: return
        val changed = thresholds.filterNot { it.category == category }
        save(NotificationsUpdate(budgetThresholds = changed)) { it.copy(budgetThresholds = changed) }
    }

    /** Saves the [text] typed for [edit], when valid; a null [text] removes the threshold of a category. */
    fun saveThreshold(edit: ThresholdEdit, text: String?) {
        when (edit) {
            ThresholdEdit.Expense -> alertThresholdOf(text.orEmpty())?.let(::setAlertThreshold)

            ThresholdEdit.Budget -> text?.let(::budgetThresholdOf)?.let(::setBudgetThreshold)

            is ThresholdEdit.Category -> {
                val category = edit.id ?: return
                if (text == null) {
                    removeCategoryThreshold(category)
                } else {
                    budgetThresholdOf(text)?.let { setCategoryThreshold(category, it) }
                }
            }
        }
    }

    private fun save(update: NotificationsUpdate, shown: (NotificationSettings) -> NotificationSettings) {
        val saved = _state.value.settings ?: return
        _state.update { it.copy(settings = shown(saved), error = null) }
        viewModelScope.launch {
            runSuspendCatching { api.updateNotifications(update) }
                .onSuccess { settings -> _state.update { it.copy(settings = settings) } }
                .onFailure { error -> _state.update { it.copy(settings = saved, error = apiErrorMessage(error)) } }
        }
    }
}
