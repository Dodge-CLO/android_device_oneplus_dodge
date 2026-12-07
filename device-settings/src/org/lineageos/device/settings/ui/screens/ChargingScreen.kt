/*
 * SPDX-FileCopyrightText: 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.SwitchPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.lineageos.device.settings.R
import org.lineageos.device.settings.fastcharge.FastChargeController
import org.lineageos.device.settings.otg.OtgController
import org.lineageos.device.settings.powershare.PowerShareController
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.PrefIcon
import org.lineageos.device.settings.ui.SettingsScroll
import org.lineageos.device.settings.ui.StatusRow
import org.lineageos.device.settings.ui.VectorIcon
import java.util.Locale

private data class BatteryStatus(
    val level: Int,
    val status: Int,
    val health: Int,
    val tempC: Double,
    val voltageMv: Int,
    val currentMa: Int,
    val cycles: Int,
    val stateOfHealth: Int,
)

private fun readBattery(context: Context): BatteryStatus? {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
    val bm = context.getSystemService(BatteryManager::class.java)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
    // CURRENT_NOW is in µA; the sign follows the driver, so show the magnitude
    // and let the status line say whether it is charging.
    val currentUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Int.MIN_VALUE
    val soh = try {
        bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATE_OF_HEALTH) ?: Int.MIN_VALUE
    } catch (e: RuntimeException) {
        Int.MIN_VALUE
    }
    return BatteryStatus(
        level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / scale,
        status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN),
        health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN),
        tempC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) / 10.0,
        voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1),
        currentMa = if (currentUa == Int.MIN_VALUE) Int.MIN_VALUE else Math.abs(currentUa) / 1000,
        cycles = intent.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1),
        stateOfHealth = soh,
    )
}

@Composable
private fun statusText(status: Int): String = stringResource(
    when (status) {
        BatteryManager.BATTERY_STATUS_CHARGING -> R.string.battery_status_charging
        BatteryManager.BATTERY_STATUS_FULL -> R.string.battery_status_full
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> R.string.battery_status_not_charging
        else -> R.string.battery_status_discharging
    }
)

@Composable
private fun healthText(health: Int): String = stringResource(
    when (health) {
        BatteryManager.BATTERY_HEALTH_GOOD -> R.string.battery_health_good
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> R.string.battery_health_overheat
        BatteryManager.BATTERY_HEALTH_COLD -> R.string.battery_health_cold
        BatteryManager.BATTERY_HEALTH_DEAD,
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE,
        BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> R.string.battery_health_bad
        else -> R.string.battery_health_unknown
    }
)

@Composable
fun ChargingScreen(contentPadding: PaddingValues, onOpenBypass: () -> Unit) {
    val context = LocalContext.current
    val fastCharge = remember { FastChargeController.getInstance(context) }
    val fastSupported = fastCharge.isSupported
    var fastOn by remember { mutableStateOf(fastCharge.isFastChargingEnabled) }
    var nightOn by remember { mutableStateOf(fastCharge.isNightModeEnabled) }
    var battery by remember { mutableStateOf<BatteryStatus?>(null) }
    var shareSupported by remember { mutableStateOf(false) }
    var shareOn by remember { mutableStateOf(false) }
    var otg by remember { mutableStateOf<Boolean?>(null) }

    suspend fun refreshSharing() = withContext(Dispatchers.IO) {
        val share = PowerShareController.isEnabled()
        val otgState = OtgController.getState()
        withContext(Dispatchers.Main) {
            shareSupported = share != null
            shareOn = share == true
            otg = otgState
        }
    }

    LaunchedEffect(Unit) {
        refreshSharing()
        while (isActive) {
            battery = withContext(Dispatchers.IO) { readBattery(context) }
            delay(2000)
        }
    }

    OnResume {
        if (fastSupported) {
            fastOn = fastCharge.isFastChargingEnabled
            nightOn = fastCharge.isNightModeEnabled
        }
    }

    SettingsScroll(contentPadding) {
        battery?.let { b ->
            PreferenceGroup(title = stringResource(R.string.battery_info_title)) {
                item {
                    StatusRow(stringResource(R.string.battery_level), "${b.level}% · ${statusText(b.status)}")
                }
                item { StatusRow(stringResource(R.string.battery_health), healthText(b.health)) }
                if (b.stateOfHealth in 1..100) {
                    item {
                        StatusRow(stringResource(R.string.battery_capacity_left), "${b.stateOfHealth}%")
                    }
                }
                if (b.cycles >= 0) {
                    item { StatusRow(stringResource(R.string.battery_cycles), b.cycles.toString()) }
                }
                item {
                    StatusRow(
                        stringResource(R.string.battery_temperature),
                        String.format(Locale.getDefault(), "%.1f °C", b.tempC),
                    )
                }
                if (b.voltageMv > 0) {
                    item {
                        StatusRow(
                            stringResource(R.string.battery_voltage),
                            String.format(Locale.getDefault(), "%.2f V", b.voltageMv / 1000.0),
                        )
                    }
                }
                if (b.currentMa != Int.MIN_VALUE) {
                    item { StatusRow(stringResource(R.string.battery_current), "${b.currentMa} mA") }
                }
            }
        }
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
        if (shareSupported || otg != null) {
            PreferenceGroup(title = stringResource(R.string.charging_sharing_title)) {
                if (shareSupported) {
                    item {
                        SwitchPreference(
                            title = stringResource(R.string.powershare_title),
                            summary = stringResource(R.string.powershare_summary),
                            checked = shareOn,
                            customIcon = { VectorIcon(Icons.Rounded.BatteryChargingFull) },
                            onCheckedChange = { enable ->
                                if (PowerShareController.setEnabled(context, enable)) {
                                    shareOn = enable
                                } else {
                                    Toast.makeText(context, R.string.parts_write_failed, Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                }
                if (otg != null) {
                    item {
                        SwitchPreference(
                            title = stringResource(R.string.usb_otg_title),
                            summary = stringResource(R.string.usb_otg_summary),
                            checked = otg == true,
                            customIcon = { VectorIcon(Icons.Rounded.Usb) },
                            onCheckedChange = { enable ->
                                if (OtgController.setEnabled(context, enable)) {
                                    otg = enable
                                } else {
                                    Toast.makeText(context, R.string.parts_write_failed, Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                }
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
