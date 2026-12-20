package org.carbure.app.core.data

import org.carbure.app.shared.AmountFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Currency of the amounts of the server: its setting `currency`, an ISO 4217 code sent by
 * `GET /health`. It is only displayed, the server converts nothing: an instance keeps all
 * its amounts in one currency.
 *
 * Saved between launches, so a restored session shows the right currency before the
 * server has answered.
 */
@Singleton
class ServerCurrency @Inject constructor(private val preferences: AppPreferences) {

    init {
        AmountFormatter.setCurrency(preferences.currency)
    }

    /**
     * Applies the currency answered by the server; one it does not send (older server), or
     * that is not a known ISO 4217 code, means the euro.
     */
    fun update(code: String?) {
        AmountFormatter.setCurrency(code)
        preferences.currency = AmountFormatter.currencyCode
    }
}
