/*
 * SPDX-FileCopyrightText: 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings

import android.app.Application
import android.content.Intent
import android.os.UserHandle
import android.os.UserManager
import android.util.Log

/** Starts the service again after the persistent process restarts. */
class DeviceSettingsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // At boot BootCompletedReceiver starts the service once the user is unlocked.
        if (!getSystemService(UserManager::class.java).isUserUnlocked) return
        try {
            startServiceAsUser(Intent(this, DeviceSettingsService::class.java), UserHandle.SYSTEM)
        } catch (e: RuntimeException) {
            Log.e("DeviceSettingsApp", "Failed to start DeviceSettingsService", e)
        }
    }
}
