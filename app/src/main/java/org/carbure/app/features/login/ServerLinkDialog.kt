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

/** Asks the user to confirm the server of a link the app was opened with. */
@Composable
fun ServerLinkDialog(viewModel: ServerLinkViewModel = hiltViewModel()) {
    val link by viewModel.pending.collectAsStateWithLifecycle()
    val pending = link ?: return
    val message = stringResource(R.string.server_link_message, pending.serverUrl)

    AlertDialog(
        onDismissRequest = viewModel::dismiss,
        title = { Text(stringResource(R.string.server_link_title)) },
        text = {
            val signOut = if (viewModel.isAuthenticated) "\n\n" + stringResource(R.string.server_link_sign_out) else ""
            Text(message + signOut)
        },
        confirmButton = { TextButton(onClick = viewModel::apply) { Text(stringResource(R.string.server_link_use)) } },
        dismissButton = { TextButton(onClick = viewModel::dismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
