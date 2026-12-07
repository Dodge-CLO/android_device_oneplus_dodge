/*
 * SPDX-FileCopyrightText: 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.powershare

import android.content.ComponentName
import android.content.Context
import android.os.ServiceManager
import android.service.quicksettings.TileService
import android.util.Log
import vendor.aospa.powershare.IPowerShare

/** Reverse wireless charging through the AOSPA powershare HAL. */
object PowerShareController {
    private const val TAG = "PowerShare"
    private val SERVICE = IPowerShare.DESCRIPTOR + "/default"

    private fun hal(): IPowerShare? = try {
        if (!ServiceManager.isDeclared(SERVICE)) null
        else ServiceManager.checkService(SERVICE)?.let { IPowerShare.Stub.asInterface(it) }
    } catch (e: RuntimeException) {
        Log.w(TAG, "PowerShare HAL unavailable", e)
        null
    }

    fun isSupported(): Boolean = hal() != null

    /** Null when the HAL is missing or did not answer. */
    fun isEnabled(): Boolean? = try {
        hal()?.isEnabled
    } catch (e: Exception) {
        Log.w(TAG, "isEnabled failed", e)
        null
    }

    fun setEnabled(context: Context, enabled: Boolean): Boolean {
        val ok = try {
            hal()?.setEnabled(enabled) != null
        } catch (e: Exception) {
            Log.w(TAG, "setEnabled failed", e)
            false
        }
        try {
            TileService.requestListeningState(context, ComponentName(context, PowerShareTile::class.java))
        } catch (_: Exception) {
        }
        return ok
    }
}
