/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import org.lineageos.device.settings.ui.DeviceSettingsDest
import org.lineageos.device.settings.ui.setDeviceSettingsContent

/** One Device Settings page, opened from another page. */
class DeviceSettingsPageActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dest = intent.getStringExtra(EXTRA_DEST)
            ?.let { name -> DeviceSettingsDest.entries.firstOrNull { it.name == name } }
        if (dest == null) {
            finish()
            return
        }
        setDeviceSettingsContent(dest)
    }

    companion object {
        const val EXTRA_DEST = "dest"
    }
}
