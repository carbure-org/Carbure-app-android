package org.carbure.app.features.transaction.model

import kotlinx.serialization.Serializable

/**
 * A recurring series of a month (salary, rent, subscription, bill), as returned by
 * `GET transaction/recurring`: the server finds it from the transactions seen every month around
 * the same [day].
 */
@Serializable
data class RecurringSeries(
    val label: String = "",
    val category: Int = 0,
    val amount: Double = 0.0,
    val average: Double = 0.0,
    /** The amount changes from a month to the next: [average] tells more than the last one. */
    val variable: Boolean = false,
    val day: Int = 1,
    /** Transactions of the series in the month; none when it is still expected. */
    val ids: List<Int> = emptyList(),
    val status: String = "",
) {
    /** Not seen in the month (yet). */
    val isExpected: Boolean get() = status == STATUS_EXPECTED

    /** The amount to expect. */
    val usualAmount: Double get() = if (variable) average else amount

    companion object {
        const val STATUS_EXPECTED = "expected"
    }
}
