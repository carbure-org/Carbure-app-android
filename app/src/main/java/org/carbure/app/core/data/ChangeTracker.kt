package org.carbure.app.core.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Versions of the data the app loaded, compared with those of each response of the server, to
 * know what someone else changed. Called from the threads of the requests, in the order of their
 * responses.
 */
@Singleton
class ChangeTracker @Inject constructor() {

    private val known = mutableMapOf<DataKind, Int>()

    private val _moved = MutableStateFlow<Set<DataKind>>(emptySet())

    /** Kinds changed by someone else since they were loaded, until [takeMoved]. */
    val moved: StateFlow<Set<DataKind>> = _moved.asStateFlow()

    /** Number of the session: the markers of a request sent in an earlier one are ignored. */
    @Volatile var session = 0
        private set

    /**
     * Takes the markers of a response to a request sent in [requestSession].
     *
     * - A kind seen for the first time gives the version of the data being loaded.
     * - A kind bumped by exactly one by the app's own write needs no reload.
     * - An older version, from a response that arrived late, is ignored.
     */
    @Synchronized
    fun receive(report: DataChangeReport, requestSession: Int = session) {
        if (requestSession != session) return
        val changedByOthers = report.versions.filter { (kind, version) ->
            val knownVersion = known[kind]
            if (knownVersion == null || version > knownVersion) known[kind] = version
            val isOwnWrite = kind in report.changed && version == knownVersion?.plus(1)
            knownVersion != null && version > knownVersion && !isOwnWrite
        }.keys
        if (changedByOthers.isNotEmpty()) _moved.update { it + changedByOthers }
    }

    /** The kinds that moved, which the caller reloads. */
    fun takeMoved(): Set<DataKind> = _moved.getAndUpdate { emptySet() }

    /** Forgets the versions of the ended session. */
    @Synchronized
    fun reset() {
        session++
        known.clear()
        _moved.value = emptySet()
    }
}
