package org.carbure.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import org.carbure.app.core.services.PushProvider
import javax.inject.Inject

/** Process of the app: the root of the Hilt graph, which prepares the push notifications at start. */
@HiltAndroidApp
class CarbureApplication : Application() {

    @Inject lateinit var pushProvider: PushProvider

    override fun onCreate() {
        super.onCreate()
        pushProvider.prepare(this)
    }
}
