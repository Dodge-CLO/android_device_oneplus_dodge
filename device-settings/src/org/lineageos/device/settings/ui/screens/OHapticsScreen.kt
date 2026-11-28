/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.SwitchPreference
import org.lineageos.device.settings.R
import org.lineageos.device.settings.haptics.OHapticsController
import org.lineageos.device.settings.ui.CustomSeekBar
import org.lineageos.device.settings.ui.IconListPreference
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.PrefIcon
import org.lineageos.device.settings.ui.SettingsScroll
import org.lineageos.device.settings.ui.arrayOptions

/** O-Haptics page, laid out like the OxygenOS Haptics page. */
@Composable
fun OHapticsScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val haptics = remember { OHapticsController(context) }

    var systemHaptics by remember { mutableStateOf(haptics.isSystemHapticsEnabled) }
    var keyboardHaptics by remember { mutableStateOf(haptics.isKeyboardHapticsEnabled) }
    var style by remember { mutableStateOf(OHapticsController.getStyle()) }
    var touchStrength by remember { mutableIntStateOf(OHapticsController.getTouchStrength()) }
    var vibStrength by remember { mutableIntStateOf(OHapticsController.getVibrationStrength()) }

    OnResume {
        systemHaptics = haptics.isSystemHapticsEnabled
        keyboardHaptics = haptics.isKeyboardHapticsEnabled
        style = OHapticsController.getStyle()
        touchStrength = OHapticsController.getTouchStrength()
        vibStrength = OHapticsController.getVibrationStrength()
    }
    DisposableEffect(haptics) {
        onDispose { haptics.cancelPreview() }
    }

    SettingsScroll(contentPadding) {
        PreferenceGroup {
            item {
                ClickablePreference(
                    title = stringResource(R.string.ohaptics_title),
                    summary = stringResource(R.string.ohaptics_summary),
                    customIcon = { PrefIcon(R.drawable.ic_vibration) },
                    onClick = {},
                )
            }
        }

        PreferenceGroup(title = stringResource(R.string.ohaptics_touch_category_title)) {
            item {
                SwitchPreference(
                    title = stringResource(R.string.system_haptics_title),
                    summary = stringResource(R.string.system_haptics_summary),
                    checked = systemHaptics,
                    onCheckedChange = { enable ->
                        haptics.setSystemHapticsEnabled(enable)
                        systemHaptics = enable
                    },
                )
            }
            item {
                CustomSeekBar(
                    title = stringResource(R.string.haptic_intensity_title),
                    summary = stringResource(R.string.haptic_intensity_summary),
                    value = touchStrength,
                    min = OHapticsController.TOUCH_STRENGTH_MIN,
                    max = OHapticsController.STRENGTH_MAX,
                    interval = OHapticsController.STRENGTH_STEP,
                    defaultValue = OHapticsController.TOUCH_STRENGTH_DEFAULT,
                    enabled = systemHaptics,
                    formatValue = { (it * 100 / OHapticsController.STRENGTH_MAX).toString() + "%" },
                    onValueChange = { strength ->
                        OHapticsController.setTouchStrength(strength)
                        touchStrength = OHapticsController.getTouchStrength()
                        haptics.previewTouch()
                    },
                )
            }
            item {
                IconListPreference(
                    title = stringResource(R.string.haptic_style_title),
                    options = arrayOptions(
                        context,
                        R.array.haptic_style_entries,
                        R.array.haptic_style_values,
                    ),
                    value = style,
                    enabled = systemHaptics,
                    onValueChange = { value ->
                        OHapticsController.setStyle(value)
                        style = OHapticsController.getStyle()
                        haptics.previewStyle()
                    },
                    icon = R.drawable.ic_vibration,
                )
            }
            item {
                SwitchPreference(
                    title = stringResource(R.string.keyboard_haptics_title),
                    summary = stringResource(R.string.keyboard_haptics_summary),
                    checked = keyboardHaptics,
                    onCheckedChange = { enable ->
                        haptics.setKeyboardHapticsEnabled(enable)
                        keyboardHaptics = enable
                    },
                )
            }
        }

        PreferenceGroup(title = stringResource(R.string.ohaptics_vibration_category_title)) {
            item {
                CustomSeekBar(
                    title = stringResource(R.string.vibration_intensity_title),
                    summary = stringResource(R.string.vibration_intensity_summary),
                    value = vibStrength,
                    min = OHapticsController.VIB_STRENGTH_MIN,
                    max = OHapticsController.STRENGTH_MAX,
                    interval = OHapticsController.STRENGTH_STEP,
                    defaultValue = OHapticsController.VIB_STRENGTH_DEFAULT,
                    formatValue = { (it * 100 / OHapticsController.STRENGTH_MAX).toString() + "%" },
                    onValueChange = { strength ->
                        OHapticsController.setVibrationStrength(strength)
                        vibStrength = OHapticsController.getVibrationStrength()
                        haptics.previewVibration()
                    },
                )
            }
        }
    }
}
