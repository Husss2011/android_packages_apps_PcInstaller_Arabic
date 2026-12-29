package org.lineageos.pcinstaller.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lineageos.pcinstaller.R
import org.lineageos.pcinstaller.core.InstallError

/** RestartToWindowsActivity's one dialog: the question, the wait while the startup menu is set, or what failed. */
sealed interface RestartToWindowsStage {
    @Composable
    fun Show(onConfirm: () -> Unit, onClose: () -> Unit)

    data object Ask : RestartToWindowsStage {
        @Composable
        override fun Show(onConfirm: () -> Unit, onClose: () -> Unit) = AskRestartDialog(onConfirm, onClose)
    }

    data object Working : RestartToWindowsStage {
        @Composable
        override fun Show(onConfirm: () -> Unit, onClose: () -> Unit) = WorkingDialog()
    }

    data class Failed(val error: InstallError) : RestartToWindowsStage {
        @Composable
        override fun Show(onConfirm: () -> Unit, onClose: () -> Unit) = FailedDialog(error, onClose)
    }
}

private const val WINDOWS = "Windows"

@Composable
fun RestartToWindowsDialog(stage: RestartToWindowsStage, onConfirm: () -> Unit, onClose: () -> Unit) =
    stage.Show(onConfirm, onClose)

/** The same question as "Restart to this system" on the startup menu page. */
@Composable
private fun AskRestartDialog(onConfirm: () -> Unit, onClose: () -> Unit) {
    AskDialog(Icons.Rounded.RestartAlt, stringResource(R.string.boot_restart_to_title, WINDOWS),
        stringResource(R.string.boot_restart_to_body, WINDOWS), stringResource(R.string.boot_restart_confirm),
        onConfirm = onConfirm, onCancel = onClose)
}

/** No way out while pc-installd writes the menus: the restart follows. */
@Composable
private fun WorkingDialog() {
    AlertDialog(
        onDismissRequest = {},
        shape = CARD_SHAPE,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                Text(stringResource(R.string.restart_windows_working))
            }
        },
        confirmButton = {},
    )
}

@Composable
private fun FailedDialog(error: InstallError, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        shape = CARD_SHAPE,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(stringResource(R.string.restart_windows_failed)) },
        text = { Text(stringResource(Texts.error(error))) },
        confirmButton = {
            TextButton(onClick = onClose, modifier = Modifier.heightIn(min = BUTTON_HEIGHT)) { Text(stringResource(R.string.close)) }
        },
    )
}
