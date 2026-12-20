package org.carbure.app.core.services

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

/**
 * No push in the `foss` flavor (F-Droid): the server can only push through Firebase, a Google
 * library this build leaves out. Settings tell that this version cannot receive notifications.
 */
class NoPushProvider @Inject constructor() : PushProvider {

    override val isConfigured: Boolean = false

    override fun prepare(context: Context) = Unit

    override suspend fun token(): String? = null
}

/** The push service of the `foss` flavor. */
@Module
@InstallIn(SingletonComponent::class)
abstract class PushModule {

    @Binds
    abstract fun pushProvider(provider: NoPushProvider): PushProvider
}
