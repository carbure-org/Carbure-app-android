package io.carbure.app.core.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holds the JWT for the running process. It is deliberately kept in memory only:
 * a new launch requires a new login, password or biometric.
 */
@Singleton
class SessionManager @Inject constructor() {

    private val _token = MutableStateFlow<String?>(null)

    val token: String? get() = _token.value

    val isAuthenticated: Boolean get() = !_token.value.isNullOrEmpty()

    val isAuthenticatedFlow = _token.asStateFlow().map { !it.isNullOrEmpty() }

    val tokenFlow: StateFlow<String?> = _token.asStateFlow()

    fun start(token: String) {
        _token.value = token
    }

    fun clear() {
        _token.value = null
    }
}
