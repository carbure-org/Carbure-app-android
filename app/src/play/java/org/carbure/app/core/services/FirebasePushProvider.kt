package org.carbure.app.core.services

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** Push by Firebase Cloud Messaging, once a `google-services.json` is bundled with the build. */
@Singleton
class FirebasePushProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : PushProvider {

    override val isConfigured: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    override fun prepare(context: Context) {
        CarbureMessagingService.createChannel(context)
    }

    override suspend fun token(): String? = FirebaseMessaging.getInstance().token.await()
}

/** The push service of the `play` flavor. */
@Module
@InstallIn(SingletonComponent::class)
abstract class PushModule {

    @Binds
    abstract fun pushProvider(provider: FirebasePushProvider): PushProvider
}
