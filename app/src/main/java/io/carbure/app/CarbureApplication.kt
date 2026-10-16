package io.carbure.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.carbure.app.core.services.CarbureMessagingService

@HiltAndroidApp
class CarbureApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        CarbureMessagingService.createChannel(this)
    }
}
