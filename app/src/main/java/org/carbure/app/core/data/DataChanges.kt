package org.carbure.app.core.data

/**
 * Kinds of household data with a change marker on the server (Carbure 1.11 and later): each
 * write bumps the version of the kinds it changed.
 */
enum class DataKind {
    Transactions,
    Accounts,
    Categories,
    Budgets,
    Insights,
    Settings,
    Tags,
    ;

    /** Name of the kind in the API. */
    val apiName: String = name.lowercase()

    companion object {
        /** The kind named [name] by the server, null for one this app does not know. */
        fun fromApi(name: String): DataKind? = entries.firstOrNull { it.apiName == name.trim() }
    }
}

/**
 * Change markers of one response of the API: every authenticated response carries the version of
 * each kind (`X-Carbure-Changes: budgets=97, transactions=1835`), and a write names the kinds it
 * bumped (`X-Carbure-Changed: budgets`). Older servers send neither.
 */
data class DataChangeReport(
    /** Version of each kind; a kind never written has the version 0. */
    val versions: Map<DataKind, Int>,
    /** Kinds bumped by the request itself, a write of the app. */
    val changed: Set<DataKind> = emptySet(),
) {
    companion object {
        const val VERSIONS_HEADER = "X-Carbure-Changes"
        const val CHANGED_HEADER = "X-Carbure-Changed"

        /**
         * The markers of the two headers, null without any version (older server, stream). The
         * unknown kinds and the malformed items are skipped.
         */
        fun parse(versionsHeader: String?, changedHeader: String?): DataChangeReport? {
            val versions = versionsHeader.orEmpty().split(',').mapNotNull { item ->
                val kind = DataKind.fromApi(item.substringBefore('='))
                val version = item.substringAfter('=', "").trim().toIntOrNull()
                if (kind != null && version != null) kind to version else null
            }.toMap()
            if (versions.isEmpty()) return null
            return DataChangeReport(
                versions,
                changedHeader.orEmpty().split(',').mapNotNull(DataKind::fromApi).toSet(),
            )
        }
    }
}

/** Data loaded by the screens, each reloaded when one of the [kinds] it is computed from moves. */
enum class Dataset(vararg kinds: DataKind) {
    // The categories first: the other screens show their names and icons
    Categories(DataKind.Categories),
    Budgets(DataKind.Budgets, DataKind.Transactions, DataKind.Categories),
    SubBudgets(DataKind.Budgets, DataKind.Transactions, DataKind.Categories),
    Transactions(DataKind.Transactions, DataKind.Categories),
    Insights(DataKind.Insights, DataKind.Transactions, DataKind.Budgets),
    Trends(DataKind.Transactions, DataKind.Budgets, DataKind.Categories),
    ;

    val kinds: Set<DataKind> = kinds.toSet()

    companion object {
        /** Datasets to reload when [kinds] moved. */
        fun affectedBy(kinds: Set<DataKind>): List<Dataset> = entries.filter { it.kinds.any(kinds::contains) }
    }
}
