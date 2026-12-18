package org.carbure.app.shared

import kotlinx.coroutines.flow.SharingStarted

/** Delay before an unobserved UI state stops collecting, longer than a configuration change. */
private const val STOP_TIMEOUT_MS = 5_000L

/**
 * Sharing policy of the view models' UI states: collected while a screen observes them, and
 * kept a few seconds after, so a rotation does not restart the upstream flows.
 */
val WhileUiSubscribed: SharingStarted = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS)
