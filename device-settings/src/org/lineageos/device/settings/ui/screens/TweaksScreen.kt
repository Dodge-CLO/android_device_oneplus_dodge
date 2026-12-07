/*
 * SPDX-FileCopyrightText: 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.PreferenceGroup
import org.lineageos.device.settings.R
import org.lineageos.device.settings.kernel.KernelTweaks
import org.lineageos.device.settings.kernel.KernelTweaks.Tweak
import org.lineageos.device.settings.ui.ChoicePreference
import org.lineageos.device.settings.ui.NoteCard
import org.lineageos.device.settings.ui.SettingsScroll
import org.lineageos.device.settings.ui.VectorIcon

@Composable
fun TweaksScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val values = remember {
        mutableStateMapOf<Tweak, String>().apply { Tweak.entries.forEach { put(it, KernelTweaks.get(it)) } }
    }
    var confirmReset by remember { mutableStateOf(false) }
    val systemDefault = stringResource(R.string.tweak_default)

    fun label(tweak: Tweak, v: String): String = when {
        v.isEmpty() -> systemDefault
        tweak == Tweak.READ_AHEAD -> context.getString(R.string.tweak_kb, v.toInt())
        tweak == Tweak.MGLRU -> context.getString(if (v == "y") R.string.tweak_on else R.string.tweak_off)
        tweak == Tweak.TCP -> v.uppercase()
        else -> v
    }

    @Composable
    fun Choice(tweak: Tweak, title: Int, icon: ImageVector) {
        val current = values[tweak].orEmpty()
        val options = listOf("" to systemDefault) + tweak.options.map { it to label(tweak, it) }
        ChoicePreference(
            title = stringResource(title),
            summary = label(tweak, current),
            options = options,
            value = current,
            icon = icon,
            onValueChange = { v ->
                if (KernelTweaks.set(tweak, v)) {
                    values[tweak] = v
                } else {
                    Toast.makeText(context, R.string.kernel_write_failed, Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    SettingsScroll(contentPadding) {
        NoteCard(stringResource(R.string.tweak_note))
        PreferenceGroup(title = stringResource(R.string.tweak_memory_title)) {
            item { Choice(Tweak.SWAPPINESS, R.string.tweak_swappiness, Icons.Rounded.SwapHoriz) }
            item { Choice(Tweak.MGLRU, R.string.tweak_mglru, Icons.Rounded.Memory) }
        }
        PreferenceGroup(title = stringResource(R.string.tweak_storage_title)) {
            item { Choice(Tweak.IO_SCHED, R.string.tweak_io_sched, Icons.Rounded.Timeline) }
            item { Choice(Tweak.READ_AHEAD, R.string.tweak_read_ahead, Icons.Rounded.SdStorage) }
        }
        PreferenceGroup(title = stringResource(R.string.tweak_network_title)) {
            item { Choice(Tweak.TCP, R.string.tweak_tcp, Icons.Rounded.Lan) }
        }
        PreferenceGroup {
            item {
                ClickablePreference(
                    title = stringResource(R.string.tweak_reset),
                    summary = stringResource(R.string.tweak_reset_summary),
                    customIcon = { VectorIcon(Icons.Rounded.RestartAlt) },
                    onClick = { confirmReset = true },
                )
            }
        }
    }

    if (confirmReset) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { androidx.compose.material3.Text(stringResource(R.string.tweak_reset)) },
            text = { androidx.compose.material3.Text(stringResource(R.string.tweak_reset_confirm)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    KernelTweaks.resetAll()
                    Tweak.entries.forEach { values[it] = "" }
                    confirmReset = false
                }) { androidx.compose.material3.Text(stringResource(R.string.tweak_reset)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmReset = false }) {
                    androidx.compose.material3.Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}
