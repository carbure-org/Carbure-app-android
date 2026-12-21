package org.carbure.app.features.profile.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Channels of a kind of notification. */
@Serializable
data class Channels(val push: Boolean = true, val email: Boolean = false)

/** Budget alert threshold of a category, as a percentage of its budget. */
@Serializable
data class CategoryThreshold(val category: Int, val threshold: Int)

/** A budget the alerts can watch: "Category › Subcategory" for a subcategory. */
@Serializable
data class WatchableBudget(val id: Int, val name: String)

/**
 * Body of `GET user/notifications`. [budgetAll] and [budgetThresholds] are absent before the
 * server knows the thresholds of the categories: they are then neither shown nor sent.
 */
@Serializable
data class NotificationSettings(
    val preferences: Map<String, Channels> = emptyMap(),
    val smtp: Boolean = false,
    val address: String? = null,
    @SerialName("email_available") val emailAvailable: Boolean = false,
    @SerialName("push_available") val pushAvailable: Boolean = false,
    @SerialName("budget_threshold") val budgetThreshold: Int = DEFAULT_BUDGET_THRESHOLD,
    /** Amount of a large expense; null when its alert is disabled. */
    @SerialName("alert_threshold") val alertThreshold: Double? = null,
    @SerialName("budget_all") val budgetAll: Boolean? = null,
    @SerialName("budget_thresholds") val budgetThresholds: List<CategoryThreshold>? = null,
    val budgets: List<WatchableBudget> = emptyList(),
) {
    /** The kinds of the server the app can name, in the order of the portal. */
    val kinds: List<String> get() = KINDS.filter { it in preferences }

    /** Whether the server has the thresholds of the categories. */
    val hasCategoryThresholds: Boolean get() = budgetAll != null && budgetThresholds != null

    /** Name of the budget of [category], or its number when it has no budget this month. */
    fun budgetName(category: Int): String = budgets.firstOrNull { it.id == category }?.name ?: "#$category"

    /** The budgets that have no threshold of their own yet. */
    val budgetsWithoutThreshold: List<WatchableBudget>
        get() = budgets.filter { budget -> budgetThresholds.orEmpty().none { it.category == budget.id } }

    companion object {
        const val PUSH = "push"
        const val EMAIL = "email"
        const val EXPENSE = "expense"
        const val BUDGET = "budget"
        const val INSIGHT = "insight"
        const val DEFAULT_BUDGET_THRESHOLD = 100
        const val MIN_BUDGET_THRESHOLD = 50
        const val MAX_BUDGET_THRESHOLD = 200

        /** Kinds known by the app; a newer one is left to the portal, which can name it. */
        val KINDS = listOf("sync", "rule", EXPENSE, BUDGET, INSIGHT, "scam", "balance")
    }
}

/**
 * Body of `PUT user/notifications`: only the settings sent change. [alertThreshold] is
 * sent as text, an empty one disabling the alert.
 */
@Serializable
data class NotificationsUpdate(
    val preferences: Map<String, Map<String, Boolean>>? = null,
    val budgetThreshold: Int? = null,
    val alertThreshold: String? = null,
    val budgetAll: Boolean? = null,
    val budgetThresholds: List<CategoryThreshold>? = null,
)
