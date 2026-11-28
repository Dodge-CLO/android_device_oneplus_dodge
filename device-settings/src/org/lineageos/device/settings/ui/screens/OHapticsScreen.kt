/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.axion.compose.preferences.LocalPreferencePosition
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.SwitchPreference
import com.android.axion.compose.preferences.preferenceShape
import kotlin.math.roundToInt
import org.lineageos.device.settings.R
import org.lineageos.device.settings.haptics.OHapticsController
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.SettingsScroll

private class HapticStyle(val value: String, @StringRes val label: Int, @DrawableRes val icon: Int)

private val STYLES = listOf(
    HapticStyle("crisp", R.string.haptic_style_crisp, R.drawable.ic_haptic_crisp),
    HapticStyle("gentle", R.string.haptic_style_gentle, R.drawable.ic_haptic_gentle),
    HapticStyle("richtap", R.string.haptic_style_richtap, R.drawable.ic_haptic_richtap),
)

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
        Text(
            text = stringResource(R.string.ohaptics_summary),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )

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
                StrengthSlider(
                    title = stringResource(R.string.haptic_intensity_title),
                    summary = stringResource(R.string.haptic_intensity_summary),
                    value = touchStrength,
                    min = OHapticsController.TOUCH_STRENGTH_MIN,
                    enabled = systemHaptics,
                    onValueChange = { strength ->
                        OHapticsController.setTouchStrength(strength)
                        touchStrength = OHapticsController.getTouchStrength()
                        haptics.previewTouch()
                    },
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

        PreferenceGroup(title = stringResource(R.string.haptic_style_title)) {
            item {
                StylePicker(
                    selected = style,
                    enabled = systemHaptics,
                    onSelect = { value ->
                        OHapticsController.setStyle(value)
                        style = OHapticsController.getStyle()
                        haptics.previewStyle()
                    },
                )
            }
        }

        PreferenceGroup(title = stringResource(R.string.ohaptics_vibration_category_title)) {
            item {
                StrengthSlider(
                    title = stringResource(R.string.vibration_intensity_title),
                    summary = stringResource(R.string.vibration_intensity_summary),
                    value = vibStrength,
                    min = OHapticsController.VIB_STRENGTH_MIN,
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

/** Stepless strength slider with Light / Strong end labels, as on stock. */
@Composable
private fun StrengthSlider(
    title: String,
    summary: String,
    value: Int,
    min: Int,
    onValueChange: (Int) -> Unit,
    enabled: Boolean = true,
) {
    val max = OHapticsController.STRENGTH_MAX
    val step = OHapticsController.STRENGTH_STEP
    var current by remember { mutableFloatStateOf(value.coerceIn(min, max).toFloat()) }
    LaunchedEffect(value) { current = value.coerceIn(min, max).toFloat() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(preferenceShape(LocalPreferencePosition.current))
            .background(MaterialTheme.colorScheme.surfaceBright)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .alpha(if (enabled) 1f else 0.38f),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(vertical = 2.dp),
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = current,
            onValueChange = { raw ->
                current = (min + ((raw - min) / step).roundToInt() * step)
                    .coerceIn(min, max).toFloat()
            },
            onValueChangeFinished = {
                val picked = current.toInt()
                if (picked != value) onValueChange(picked)
            },
            valueRange = min.toFloat()..max.toFloat(),
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.haptic_strength_light),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.haptic_strength_strong),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Crisp / Gentle / RichTap tiles; the selected one turns into a light pill. */
@Composable
private fun StylePicker(selected: String, enabled: Boolean, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.38f),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (style in STYLES) {
            val isSelected = style.value == selected
            val corner by animateDpAsState(if (isSelected) 28.dp else 12.dp, label = "corner")
            val container by animateColorAsState(
                if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                label = "container",
            )
            val content by animateColorAsState(
                if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                label = "content",
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(corner))
                        .background(container)
                        .clickable(enabled = enabled) { onSelect(style.value) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(style.icon),
                        contentDescription = null,
                        tint = content,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Text(
                    text = stringResource(style.label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
