package org.carbure.app.core.services

import android.content.Context

/**
 * The push service of the build, given by its flavor: Firebase Cloud Messaging in `play`
 * (Google Play), none in `foss` (F-Droid, without any Google library).
 */
interface PushProvider {
    /** False when the build cannot receive push: the `foss` flavor, or `play` without google-services.json. */
    val isConfigured: Boolean

    /** Creates what the notifications need, at the start of the app: their channel. */
    fun prepare(context: Context)

    /** The current push token; null when the service gives none. */
    suspend fun token(): String?
}
