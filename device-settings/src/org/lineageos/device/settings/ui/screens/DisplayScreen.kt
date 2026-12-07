/*
 * SPDX-FileCopyrightText: 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Work
import android.widget.Toast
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
import org.lineageos.device.settings.Constants
import org.lineageos.device.settings.R
import org.lineageos.device.settings.display.AodBrightnessController
import org.lineageos.device.settings.display.DisplayModeController
import org.lineageos.device.settings.display.HbmController
import org.lineageos.device.settings.display.PwmController
import org.lineageos.device.settings.display.SaturationController
import org.lineageos.device.settings.display.SunlightBoostController
import org.lineageos.device.settings.touch.TouchController
import org.lineageos.device.settings.ui.CustomSeekBar
import org.lineageos.device.settings.ui.IconListPreference
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.PrefIcon
import org.lineageos.device.settings.ui.SettingsScroll
import org.lineageos.device.settings.ui.VectorIcon
import org.lineageos.device.settings.ui.arrayOptions
import org.lineageos.device.settings.ui.defaultPrefs
import org.lineageos.device.settings.ui.picker.HbmWarningDialog
import org.lineageos.device.settings.utils.FileUtils

private const val TAG = "DeviceSettings"
private const val KEY_SHOW_HBM_WARNING = "hbm_warning"

@Composable
fun DisplayScreen(contentPadding: PaddingValues, onOpenAutoBrightness: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { defaultPrefs(context) }
    val display = remember { DisplayModeController.getInstance(context) }
    val hbmController = remember { HbmController.getInstance(context) }
    val pwmController = remember { PwmController.getInstance(context) }
    val aodController = remember { AodBrightnessController.getInstance(context) }
    val sunlightBoost = remember { SunlightBoostController.getInstance(context) }

    val pwmWritable = FileUtils.isFileWritable(Constants.NODE_ONEPULSE_PWM)
    val hbmWritable = FileUtils.isFileWritable(Constants.NODE_HBM)
    val aodPresent = FileUtils.isFileWritable(Constants.NODE_AOD_LIGHT_MODE)

    var pwm by remember { mutableStateOf(pwmController.isPwmEnabled) }
    var hbm by remember { mutableStateOf(hbmController.isHbmEnabled) }
    var sunlight by remember { mutableStateOf(prefs.getBoolean(Constants.KEY_SUNLIGHT_BOOST, true)) }
    var aodMode by remember { mutableStateOf(aodController.mode) }
    var autoOn by remember { mutableStateOf(isAutoBrightnessOn(context)) }
    var showHbmWarning by remember { mutableStateOf(false) }
    var saturation by remember { mutableStateOf(SaturationController.getSaved(context)) }
    val touchSupported = remember { TouchController.isSupported() }
    var highPolling by remember { mutableStateOf(TouchController.isHighPolling(context)) }
    var glove by remember { mutableStateOf(TouchController.isGlove(context)) }
    val pocketSupported = remember {
        context.resources.getBoolean(com.android.internal.R.bool.config_pocketModeSupported)
    }
    var pocket by remember { mutableStateOf(isPocketJudgeOn(context)) }

    fun failed() = Toast.makeText(context, R.string.parts_write_failed, Toast.LENGTH_SHORT).show()

    OnResume {
        var hbmEnabled = hbmController.isHbmEnabled
        if (pwmController.isPwmEnabled && hbmEnabled) {
            Log.i(TAG, "PWM is enabled, disabling HBM (PWM has priority)")
            hbmController.disableHbm()
            display.broadcastStateChange()
            hbmEnabled = false
        }
        pwm = pwmController.isPwmEnabled
        hbm = hbmEnabled
        sunlight = prefs.getBoolean(Constants.KEY_SUNLIGHT_BOOST, true)
        aodMode = aodController.mode
        autoOn = isAutoBrightnessOn(context)
        saturation = SaturationController.getSaved(context)
        pocket = isPocketJudgeOn(context)
    }

    SettingsScroll(contentPadding) {
        PreferenceGroup(title = stringResource(R.string.brightness_category_title)) {
            item {
                ClickablePreference(
                    title = stringResource(R.string.ab_title),
                    summary = stringResource(if (autoOn) R.string.ab_entry_on else R.string.ab_entry_off),
                    customIcon = { VectorIcon(Icons.Rounded.BrightnessAuto) },
                    onClick = onOpenAutoBrightness,
                )
            }
            item {
                SwitchPreference(
                    title = stringResource(R.string.sunlight_boost_title),
                    summary = stringResource(R.string.sunlight_boost_summary),
                    checked = sunlight,
                    enabled = hbmWritable,
                    customIcon = { PrefIcon(R.drawable.ic_hbm) },
                    onCheckedChange = { enable ->
                        prefs.edit().putBoolean(Constants.KEY_SUNLIGHT_BOOST, enable).commit()
                        sunlightBoost.updateState()
                        sunlight = enable
                    },
                )
            }
            item {
                SwitchPreference(
                    title = stringResource(R.string.hbm_title),
                    summary = stringResource(R.string.hbm_summary),
                    checked = hbm,
                    enabled = hbmWritable && !pwm,
                    customIcon = { PrefIcon(R.drawable.ic_hbm) },
                    onCheckedChange = { enable ->
                        if (enable && pwmController.isPwmEnabled) {
                            Log.i(TAG, "Cannot enable HBM while PWM is active")
                            return@SwitchPreference
                        }
                        if (enable && prefs.getBoolean(KEY_SHOW_HBM_WARNING, true)) {
                            showHbmWarning = true
                            return@SwitchPreference
                        }
                        if (enable) {
                            if (!display.enableHbm()) return@SwitchPreference
                            hbm = true
                        } else {
                            if (!display.disableHbm()) return@SwitchPreference
                            hbm = false
                        }
                    },
                )
            }
        }

        PreferenceGroup(title = stringResource(R.string.panel_category_title)) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.onepulse_pwm_mode_title),
                    summary = stringResource(R.string.onepulse_pwm_mode_summary),
                    checked = pwm,
                    enabled = pwmWritable,
                    customIcon = { PrefIcon(R.drawable.ic_pwm) },
                    onCheckedChange = { enable ->
                        if (enable) {
                            if (!display.enablePwm()) return@SwitchPreference
                            pwm = true
                            hbm = false
                        } else {
                            if (!display.disablePwm()) return@SwitchPreference
                            pwm = false
                        }
                    },
                )
            }
            if (aodPresent) {
                item {
                    IconListPreference(
                        title = stringResource(R.string.aod_brightness_title),
                        options = arrayOptions(
                            context,
                            R.array.aod_brightness_entries,
                            R.array.aod_brightness_values,
                        ),
                        value = aodMode,
                        onValueChange = { mode ->
                            if (!aodController.setMode(mode)) {
                                Log.w(TAG, "Failed to set AOD brightness mode=$mode")
                            }
                            aodMode = aodController.mode
                        },
                        icon = R.drawable.ic_aod_brightness,
                    )
                }
            }
        }

        PreferenceGroup(title = stringResource(R.string.color_category_title)) {
            item {
                CustomSeekBar(
                    title = stringResource(R.string.saturation_title),
                    summary = stringResource(R.string.saturation_summary),
                    value = saturation,
                    min = SaturationController.MIN,
                    max = SaturationController.MAX,
                    interval = 5,
                    defaultValue = SaturationController.DEFAULT,
                    continuousUpdates = true,
                    enabled = SaturationController.isSupported(),
                    formatValue = { context.getString(R.string.parts_percent, it) },
                    customIcon = { VectorIcon(Icons.Rounded.Palette) },
                    onValueChange = { level ->
                        if (SaturationController.set(context, level)) saturation = level else failed()
                    },
                )
            }
        }

        if (touchSupported) {
            PreferenceGroup(title = stringResource(R.string.touch_category_title)) {
                item {
                    SwitchPreference(
                        title = stringResource(R.string.touch_high_polling_title),
                        summary = stringResource(R.string.touch_high_polling_summary),
                        checked = highPolling,
                        customIcon = { VectorIcon(Icons.Rounded.TouchApp) },
                        onCheckedChange = { enable ->
                            if (TouchController.setHighPolling(context, enable)) highPolling = enable else failed()
                        },
                    )
                }
                item {
                    SwitchPreference(
                        title = stringResource(R.string.touch_glove_title),
                        summary = stringResource(R.string.touch_glove_summary),
                        checked = glove,
                        customIcon = { VectorIcon(Icons.Rounded.BackHand) },
                        onCheckedChange = { enable ->
                            if (TouchController.setGlove(context, enable)) glove = enable else failed()
                        },
                    )
                }
            }
        }

        if (pocketSupported) {
            PreferenceGroup(title = stringResource(R.string.screen_off_category_title)) {
                item {
                    SwitchPreference(
                        title = stringResource(R.string.pocket_mode_title),
                        summary = stringResource(R.string.pocket_mode_summary),
                        checked = pocket,
                        customIcon = { VectorIcon(Icons.Rounded.Work) },
                        onCheckedChange = { enable ->
                            Settings.System.putInt(
                                context.contentResolver,
                                Settings.System.POCKET_JUDGE,
                                if (enable) 1 else 0,
                            )
                            pocket = enable
                        },
                    )
                }
            }
        }
    }

    if (showHbmWarning) {
        HbmWarningDialog(
            onEnable = { dontShowAgain ->
                if (dontShowAgain) prefs.edit().putBoolean(KEY_SHOW_HBM_WARNING, false).apply()
                if (display.enableHbm()) hbm = true
                else Log.w(TAG, "Failed to enable HBM via dialog")
                showHbmWarning = false
            },
            onCancel = { showHbmWarning = false },
        )
    }
}

internal fun isAutoBrightnessOn(context: android.content.Context): Boolean =
    Settings.System.getInt(
        context.contentResolver,
        Settings.System.SCREEN_BRIGHTNESS_MODE,
        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
    ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC

private fun isPocketJudgeOn(context: android.content.Context): Boolean =
    Settings.System.getInt(context.contentResolver, Settings.System.POCKET_JUDGE, 0) != 0
