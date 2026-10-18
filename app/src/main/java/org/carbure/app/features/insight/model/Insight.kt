package org.carbure.app.features.insight.model

import kotlinx.serialization.Serializable
import kotlin.math.abs

/** A row of `GET budget/insights`: one of the indicators the user has configured on the server. */
@Serializable
data class Insight(
    val id: Int,
    val name: String = "",
    val amount: Double = 0.0,
    val color: String = "gray",
    /** Material icon name, or none. */
    val icon: String? = null,
) {
    val isPositive: Boolean get() = amount > 0

    val isNegative: Boolean get() = amount < 0

    val absoluteAmount: Double get() = abs(amount)
}
