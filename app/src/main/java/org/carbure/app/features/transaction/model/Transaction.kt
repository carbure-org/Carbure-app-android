package org.carbure.app.features.transaction.model

import kotlinx.serialization.Serializable

/** A bank transaction, as returned by `GET transaction`. */
@Serializable
data class Transaction(
    val id: Int,
    val date: String = "",
    val rdate: String = "",
    val type: Int = 0,
    val label: String = "",
    val category: Int = 0,
    val amount: Double = 0.0,
    val card: String = "",
    val pointed: Int = 0,
) {
    val isPointed: Boolean get() = pointed == 1

    val transactionType: String get() = if (amount <= 0) "DEBIT" else "CREDIT"
}
