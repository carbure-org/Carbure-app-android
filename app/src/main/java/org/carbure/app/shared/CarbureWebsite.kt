package org.carbure.app.shared

/** Pages of carbure.org opened or shared by the app, in its only languages: French, or English for any other one. */
object CarbureWebsite {
    private const val FRENCH_SITE = "https://carbure.org/"
    private const val ENGLISH_SITE = "https://carbure.org/en/"
    private const val FRENCH = "fr"

    /** A page of the site. */
    enum class Page(internal val path: String) {
        /** The iPhone and Android apps, with their store links. */
        MobileApps("applications-mobiles/"),

        /** How to install a Carbure server. */
        Installation("installation/"),
    }

    /** Address of [page] for an app in [language] (its two-letter code). */
    fun url(page: Page, language: String): String = (if (language == FRENCH) FRENCH_SITE else ENGLISH_SITE) + page.path
}
