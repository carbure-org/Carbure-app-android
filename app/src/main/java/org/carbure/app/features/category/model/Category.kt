package org.carbure.app.features.category.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A transaction category. Categories form a two-level tree through [parentCategory]. */
@Serializable
data class Category(
    val id: Int,
    val name: String = "",
    @SerialName("parent_category") val parentCategory: Int = 0,
    val type: String = "DEBIT",
    val icon: String = "",
    val color: String = "gray",
) {
    val isRoot: Boolean get() = parentCategory == 0

    /** Server-side icon name (an SF Symbol name), with the app-wide fallback. */
    val displayIcon: String get() = icon.ifEmpty { FALLBACK_ICON }

    companion object {
        const val FALLBACK_ICON = "star"

        /** Returned when a transaction or budget points to a category that is not loaded. */
        val Unknown = Category(id = 0, name = "Unknown", icon = FALLBACK_ICON, color = "gray")
    }
}
