package org.carbure.app.core.services

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import org.carbure.app.core.network.ApiAuthService
import org.carbure.app.core.network.AuthService

/** Implementations of the services the view models depend on, replaced by fakes in the tests. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ServicesModule {

    @Binds
    abstract fun authService(service: ApiAuthService): AuthService

    @Binds
    abstract fun credentialStore(store: KeystoreCredentialStore): CredentialStore

    @Binds
    abstract fun biometricAuthService(service: SystemBiometricAuthService): BiometricAuthService

    @Binds
    abstract fun pushTokenSource(service: DeviceService): PushTokenSource
}
