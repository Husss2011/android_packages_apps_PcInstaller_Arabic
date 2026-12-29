package org.lineageos.pcinstaller

import android.app.ActivityManager
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import org.lineageos.pcinstaller.ui.FirmwareScreen
import org.lineageos.pcinstaller.ui.InstallerShell
import org.lineageos.pcinstaller.ui.PcInstallerTheme

/**
 * System updates > Firmware (README, "Firmware updates"), opened from the Firmware card of System updates. Only in an
 * image that has fwupd (FirmwareRepository.isAvailable).
 */
class FirmwareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!FirmwareRepository.isAvailable()) {
            finish()
            return
        }
        val name = getString(R.string.firmware_name)
        title = name
        setTaskDescription(ActivityManager.TaskDescription.Builder().setLabel(name).build())
        val viewModel = ViewModelProvider(this)[FirmwareViewModel::class.java]
        setContent {
            PcInstallerTheme {
                InstallerShell(step = null) {
                    FirmwareScreen(viewModel, onBack = ::finish, onRestart = ::restart)
                }
            }
        }
    }

    private fun restart() = getSystemService(PowerManager::class.java).reboot(null)
}
