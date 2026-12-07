/*
 * SPDX-FileCopyrightText: 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.SwitchPreference
import org.lineageos.device.settings.R
import org.lineageos.device.settings.fastcharge.FastChargeController
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.PrefIcon
import org.lineageos.device.settings.ui.SettingsScroll

@Composable
fun ChargingScreen(contentPadding: PaddingValues, onOpenBypass: () -> Unit) {
    val context = LocalContext.current
    val fastCharge = remember { FastChargeController.getInstance(context) }
    val fastSupported = fastCharge.isSupported
    var fastOn by remember { mutableStateOf(fastCharge.isFastChargingEnabled) }
    var nightOn by remember { mutableStateOf(fastCharge.isNightModeEnabled) }

    OnResume {
        if (fastSupported) {
            fastOn = fastCharge.isFastChargingEnabled
            nightOn = fastCharge.isNightModeEnabled
        }
    }

    SettingsScroll(contentPadding) {
        PreferenceGroup(title = stringResource(R.string.charging_speed_title)) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.fast_charging_title),
                    summary = stringResource(R.string.fast_charging_summary),
                    checked = fastOn,
                    enabled = fastSupported,
                    customIcon = { PrefIcon(R.drawable.ic_fast_charging) },
                    onCheckedChange = { enable ->
                        fastCharge.setFastChargingEnabled(enable)
                        fastOn = enable
                    },
                )
            }
            item {
                SwitchPreference(
                    title = stringResource(R.string.night_charging_title),
                    summary = stringResource(R.string.night_charging_summary),
                    checked = nightOn,
                    enabled = fastSupported && !fastOn,
                    customIcon = { PrefIcon(R.drawable.ic_night_charging) },
                    onCheckedChange = { enable ->
                        fastCharge.setNightModeEnabled(enable)
                        nightOn = enable
                    },
                )
            }
        }
        PreferenceGroup(title = stringResource(R.string.charging_health_title)) {
            item {
                ClickablePreference(
                    title = stringResource(R.string.bypass_charging_title),
                    summary = stringResource(R.string.bypass_charging_summary),
                    customIcon = { PrefIcon(R.drawable.ic_bypass_charging) },
                    onClick = onOpenBypass,
                )
            }
        }
    }
}
