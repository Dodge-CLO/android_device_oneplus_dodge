/*
 * SPDX-FileCopyrightText: 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.powershare

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import org.lineageos.device.settings.R
import java.util.concurrent.Executors

class PowerShareTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        EXECUTOR.execute { refresh() }
    }

    override fun onClick() {
        super.onClick()
        EXECUTOR.execute {
            val current = PowerShareController.isEnabled()
            if (current == null || !PowerShareController.setEnabled(this, !current)) {
                mainExecutor.execute {
                    Toast.makeText(this, R.string.parts_write_failed, Toast.LENGTH_SHORT).show()
                }
            }
            refresh()
        }
    }

    private fun refresh() {
        val state = PowerShareController.isEnabled()
        mainExecutor.execute {
            val tile = qsTile ?: return@execute
            tile.state = when (state) {
                true -> Tile.STATE_ACTIVE
                false -> Tile.STATE_INACTIVE
                null -> Tile.STATE_UNAVAILABLE
            }
            tile.updateTile()
        }
    }

    companion object {
        private val EXECUTOR = Executors.newSingleThreadExecutor()
    }
}
