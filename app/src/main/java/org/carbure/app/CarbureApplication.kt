package org.carbure.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import org.carbure.app.core.services.CarbureMessagingService

/** Process of the app: the root of the Hilt graph, which creates the notification channel at start. */
@HiltAndroidApp
class CarbureApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        CarbureMessagingService.createChannel(this)
    }
}
