package org.carbure.app.features.category

import androidx.compose.ui.graphics.Color
import org.carbure.app.features.category.model.Category
import org.carbure.app.shared.theme.namedColor

/** Read-only helpers over the loaded categories: lookups, hierarchy and colour inheritance. */
class CategoryTree(val categories: List<Category>) {

    private val byId = categories.associateBy { it.id }

    fun category(id: Int): Category = byId[id] ?: Category.Unknown

    /** Sub-categories take the colour of their parent. */
    fun color(category: Category): Color =
        namedColor(if (category.isRoot) category.color else category(category.parentCategory).color)

    fun color(categoryId: Int): Color = color(category(categoryId))

    fun hasChildren(category: Category): Boolean = categories.any { it.parentCategory == category.id }

    fun hasChildren(categoryId: Int): Boolean = categories.any { it.parentCategory == categoryId }

    /** Children of [parentId] (0 for the roots), sorted by name. */
    fun children(parentId: Int): List<Category> =
        categories.filter { it.parentCategory == parentId }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    /** Whether [categoryId] is [filterId] or one of its direct sub-categories. */
    fun belongsTo(categoryId: Int, filterId: Int): Boolean =
        categoryId == filterId || category(categoryId).parentCategory == filterId

    companion object {
        val Empty = CategoryTree(emptyList())
    }
}
