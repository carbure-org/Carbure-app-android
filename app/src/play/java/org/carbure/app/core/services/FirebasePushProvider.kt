package org.carbure.app.core.services

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Identifier of this installation for Firebase Cloud Messaging (FID), which Firebase gives
 * to [CarbureMessagingService.onRegistered] after [FirebaseMessaging.register], and again
 * when it changes. Firebase Messaging 26 replaces the registration tokens by it; the server
 * sends it in the same field as the tokens.
 */
@Singleton
class FirebaseInstallationId @Inject constructor() {
    private val _value = MutableStateFlow<String?>(null)
    val value: StateFlow<String?> = _value

    fun registered(fid: String) {
        _value.value = fid
    }
}

/** Push by Firebase Cloud Messaging, once a `google-services.json` is bundled with the build. */
@Singleton
class FirebasePushProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val installationId: FirebaseInstallationId,
) : PushProvider {

    override val isConfigured: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    override fun prepare(context: Context) {
        CarbureMessagingService.createChannel(context)
    }

    /** Asks Firebase to register, then waits for the identifier it gives to the messaging service. */
    override suspend fun token(): String? {
        FirebaseMessaging.getInstance().register().await()
        return installationId.value.filterNotNull().first()
    }
}

/** The push service of the `play` flavor. */
@Module
@InstallIn(SingletonComponent::class)
abstract class PushModule {

    @Binds
    abstract fun pushProvider(provider: FirebasePushProvider): PushProvider
}
