package org.carbure.app.features.login

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import org.carbure.app.R
import org.carbure.app.core.data.ServerLinks
import org.carbure.app.core.network.SessionManager
import javax.inject.Inject

/** Confirmation of the server link the app was opened with. */
@HiltViewModel
class ServerLinkViewModel @Inject constructor(
    private val serverLinks: ServerLinks,
    private val session: SessionManager,
) : ViewModel() {
    val pending = serverLinks.pending
    val isAuthenticated: Boolean get() = session.isAuthenticated

    /** Uses the server of the link. */
    fun apply() = serverLinks.apply()

    /** Ignores the link. */
    fun dismiss() = serverLinks.dismiss()
}
