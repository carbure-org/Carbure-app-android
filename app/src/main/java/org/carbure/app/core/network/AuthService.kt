package io.carbure.app.core.network

import io.carbure.app.core.data.CarbureRepository
import io.carbure.app.core.services.DeviceService
import javax.inject.Inject
import javax.inject.Singleton

/** Login and logout against the Carbure server. */
@Singleton
class AuthService @Inject constructor(
    private val api: CarbureApi,
    private val session: SessionManager,
    private val deviceService: DeviceService,
    private val repository: CarbureRepository,
) {
    /**
     * Authenticates and starts the session. The device name and push token are sent
     * along so the server can target this device with notifications.
     */
    suspend fun login(username: String, password: String) {
        val pushToken = deviceService.refreshDeviceToken().orEmpty()
        val response = api.login(
            LoginRequest(
                username = username,
                password = password,
                device = LoginRequest.DeviceInfo(name = deviceService.deviceName, token = pushToken),
            )
        )
        session.start(response.token)
    }

    fun logout() {
        session.clear()
        repository.clear()
    }
}
