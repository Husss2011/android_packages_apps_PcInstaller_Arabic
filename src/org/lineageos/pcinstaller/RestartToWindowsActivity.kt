package org.lineageos.pcinstaller

import android.os.Bundle
import android.os.PowerManager
import android.os.SystemProperties
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import kotlin.concurrent.thread
import org.lineageos.pcinstaller.core.DaemonResult
import org.lineageos.pcinstaller.core.InstallError
import org.lineageos.pcinstaller.core.fold
import org.lineageos.pcinstaller.ui.PcInstallerTheme
import org.lineageos.pcinstaller.ui.RestartToWindowsDialog
import org.lineageos.pcinstaller.ui.RestartToWindowsStage

/**
 * RESTART_TO_WINDOWS (README, "Restart to Windows"): the power menu's "Restart to Windows". The startup menu names its
 * Windows entry on the kernel command line (ro.boot.pc.windows, pc-installd grubcfg.h); after the person confirms, GRUB
 * is told to start that entry at the next start only (pc-installd's SET_NEXT_BOOT) and the computer restarts. The
 * starts after that one go back to the usual entry. Callers hold org.lineageos.pcinstaller.permission.RESTART_TO_WINDOWS.
 */
class RestartToWindowsActivity : ComponentActivity() {
    private val stage = mutableStateOf<RestartToWindowsStage>(RestartToWindowsStage.Ask)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val key = SystemProperties.get(WINDOWS_KEY_PROPERTY)
        if (key.isEmpty()) {
            finish()
            return
        }
        setContent {
            PcInstallerTheme {
                RestartToWindowsDialog(stage.value, onConfirm = { restart(key) }, onClose = ::finish)
            }
        }
    }

    private fun restart(key: String) {
        stage.value = RestartToWindowsStage.Working
        thread(name = "restart-to-windows") {
            val result = DaemonConnection.withClient { it.setNextBoot(key) }
                ?: DaemonResult.Failed(InstallError.DAEMON_UNREACHABLE)
            runOnUiThread { result.fold({ reboot() }, ::fail) }
        }
    }

    private fun fail(error: InstallError) {
        stage.value = RestartToWindowsStage.Failed(error)
    }

    private fun reboot() = getSystemService(PowerManager::class.java).reboot(null)

    companion object {
        const val ACTION_RESTART_TO_WINDOWS = "org.lineageos.pcinstaller.action.RESTART_TO_WINDOWS"
        /** androidboot.pc.windows: the startup menu's Windows entry, set only where GRUB can start it once. */
        const val WINDOWS_KEY_PROPERTY = "ro.boot.pc.windows"
    }
}
