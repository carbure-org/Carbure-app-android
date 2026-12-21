package org.carbure.app.features.menu

import org.carbure.app.shared.CarbureWebsite

/**
 * What the Share entry of the menu sends to a contact to make the app known, as on iOS: a short
 * message and the page of the apps on carbure.org, which links to Google Play and the App Store,
 * so the contact may have an Android phone or an iPhone.
 *
 * Nothing of the user's account or server is shared.
 */
object AppInvitation {
    /** The page of the apps in French for an app in French, in English otherwise (the only languages of carbure.org). */
    fun pageUrl(language: String): String = CarbureWebsite.url(CarbureWebsite.Page.MobileApps, language)

    /** The text sent: the [message], then the page on its own line so that messaging apps show its preview. */
    fun text(message: String, language: String): String = "$message\n${pageUrl(language)}"
}
