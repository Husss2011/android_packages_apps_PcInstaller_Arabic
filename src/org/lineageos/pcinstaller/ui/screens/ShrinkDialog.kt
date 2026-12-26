package org.lineageos.pcinstaller.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import java.util.Locale
import org.lineageos.pcinstaller.R
import org.lineageos.pcinstaller.core.DiskCatalog
import org.lineageos.pcinstaller.core.InstallerFlow
import org.lineageos.pcinstaller.core.ShrinkOffer

/** The number field is in GB, as the sizes the app shows (Formatter: 1 GB = 10^9 bytes). */
private const val GB = 1_000_000_000.0

/** Windows checks an NTFS volume on the start after ntfsresize changed it. */
private val FS_NOTES = mapOf("ntfs" to R.string.shrink_windows)

/** "Resize..." under a partition that can give space (#574), like GNOME Disks' Resize. */
@Composable
fun ShrinkButton(enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) { IconLabel(Icons.Rounded.Compress, stringResource(R.string.shrink_action)) }
}

/**
 * The new size of the partition: a slider and a number in GB, between its file system's minimum and what still frees
 * enough for a partition. Names the partition and the disk, and asks for a backup first.
 */
@Composable
fun ShrinkDialog(offer: ShrinkOffer, actions: Actions) {
    val context = LocalContext.current
    val name = offer.partition.label.ifEmpty { offer.partition.name }
    var text by remember { mutableStateOf(formatGb(offer.target)) }
    val choose = { bytes: Long ->
        actions.chooseShrinkSize(bytes)
        text = formatGb(InstallerFlow.chooseShrinkTarget(offer, bytes).target)
    }
    DangerDialog(
        icon = Icons.Rounded.Compress,
        title = stringResource(R.string.shrink_title, name),
        body = stringResource(R.string.shrink_body, diskName(offer.disk)),
        confirmText = stringResource(R.string.shrink_confirm),
        onConfirm = actions.confirmShrink,
        onCancel = actions.cancelShrink,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.shrink_size, Texts.bytes(context, offer.target)),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Hint(stringResource(R.string.shrink_freed, Texts.bytes(context, offer.freed)))
            if (offer.maxTarget > offer.limits.min) {
                Slider(
                    value = (offer.target / DiskCatalog.MIB).toFloat(),
                    onValueChange = { choose(it.toLong() * DiskCatalog.MIB) },
                    valueRange = (offer.limits.min / DiskCatalog.MIB).toFloat()..(offer.maxTarget / DiskCatalog.MIB).toFloat(),
                )
            }
            Hint(stringResource(R.string.shrink_limits, Texts.bytes(context, offer.limits.min), Texts.bytes(context, offer.maxTarget)))
        }
        OutlinedTextField(
            value = text,
            onValueChange = { typed ->
                text = typed
                parseGb(typed)?.let(actions.chooseShrinkSize)
            },
            label = { Text(stringResource(R.string.shrink_field)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { text = formatGb(offer.target) }),
            modifier = Modifier.fillMaxWidth(),
        )
        Note(stringResource(R.string.shrink_backup))
        FS_NOTES[offer.partition.fs]?.let { Note(stringResource(it)) }
    }
}

private fun formatGb(bytes: Long): String = String.format(Locale.ROOT, "%.1f", bytes / GB)

/** "120", "120.5" or "120,5"; null while the field holds no number. */
private fun parseGb(text: String): Long? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { (it * GB).toLong() }
