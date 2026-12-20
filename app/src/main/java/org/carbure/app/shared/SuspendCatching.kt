package org.carbure.app.shared

import kotlinx.coroutines.CancellationException

/**
 * The result of [block], or the failure it threw. The cancellation of the coroutine is not a
 * failure: it goes on, unlike with [runCatching], so a screen left stops its work.
 *
 * This is the boundary between a call to the server or the system and the app. Any failure of
 * the call (network, HTTP, decoding, refused login...) becomes an error the user sees, or a log,
 * and never a crash. It is caught here once, instead of `catch (Exception)` at every call site.
 */
@Suppress("TooGenericExceptionCaught") // The purpose of the function: see above
inline fun <T> runSuspendCatching(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (failure: Exception) {
    Result.failure(failure)
}
