/*
 * SPDX-FileCopyrightText: 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lineageos.device.settings.Constants
import org.lineageos.device.settings.R
import org.lineageos.device.settings.fastcharge.FastChargeController
import org.lineageos.device.settings.haptics.OHapticsController
import org.lineageos.device.settings.ui.HubEntry
import org.lineageos.device.settings.ui.HubGrid
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.SettingsScroll
import org.lineageos.device.settings.ui.arrayOptions
import org.lineageos.device.settings.ui.defaultPrefs

/** Where the home page leads. */
class HubActions(
    val display: () -> Unit,
    val autoBrightness: () -> Unit,
    val audio: () -> Unit,
    val haptics: () -> Unit,
    val alertSlider: () -> Unit,
    val cpu: () -> Unit,
    val gpu: () -> Unit,
    val charging: () -> Unit,
    val speaker: () -> Unit,
    val tweaks: () -> Unit,
)

@Composable
fun MainScreen(contentPadding: PaddingValues, go: HubActions) {
    val context = LocalContext.current
    val prefs = remember { defaultPrefs(context) }
    val haptics = remember { OHapticsController(context) }
    val fastCharge = remember { FastChargeController.getInstance(context) }

    fun hapticsSummary(): String {
        if (!haptics.isSystemHapticsEnabled) return context.getString(R.string.ohaptics_entry_summary_off)
        val style = arrayOptions(context, R.array.haptic_style_entries, R.array.haptic_style_values)
            .firstOrNull { it.first == OHapticsController.getStyle() }?.second.orEmpty()
        return context.getString(R.string.ohaptics_entry_summary_on, style)
    }

    fun sliderSummary(): String {
        val usage = prefs.getString(
            Constants.KEY_NOTIF_SLIDER_USAGE,
            context.getString(R.string.config_defaultNotificationSliderUsage),
        )
        return arrayOptions(
            context,
            R.array.notification_slider_usage_entries,
            R.array.notification_slider_usage_entry_values,
        ).firstOrNull { it.first == usage }?.second ?: context.getString(R.string.hub_alert_slider_summary)
    }

    fun chargingSummary(): String = context.getString(
        if (fastCharge.isSupported && fastCharge.isFastChargingEnabled) R.string.hub_charging_fast
        else R.string.hub_charging_standard,
    )

    var hapticsText by remember { mutableStateOf(hapticsSummary()) }
    var sliderText by remember { mutableStateOf(sliderSummary()) }
    var chargingText by remember { mutableStateOf(chargingSummary()) }
    var autoOn by remember { mutableStateOf(isAutoBrightnessOn(context)) }
    OnResume {
        hapticsText = hapticsSummary()
        sliderText = sliderSummary()
        chargingText = chargingSummary()
        autoOn = isAutoBrightnessOn(context)
    }

    SettingsScroll(contentPadding) {
        HubSection(stringResource(R.string.hub_section_screen)) {
            HubGrid(
                listOf(
                    HubEntry(
                        stringResource(R.string.display_category_title),
                        stringResource(R.string.hub_display_summary),
                        painterResource(R.drawable.ic_hbm),
                        go.display,
                    ),
                    HubEntry(
                        stringResource(R.string.ab_title),
                        stringResource(if (autoOn) R.string.ab_entry_on else R.string.ab_entry_off),
                        rememberVectorPainter(Icons.Rounded.BrightnessAuto),
                        go.autoBrightness,
                    ),
                )
            )
        }
        HubSection(stringResource(R.string.hub_section_sound)) {
            HubGrid(
                listOf(
                    HubEntry(
                        stringResource(R.string.audio_effects_title),
                        stringResource(R.string.audio_effects_summary),
                        painterResource(R.drawable.ic_oreality),
                        go.audio,
                    ),
                    HubEntry(
                        stringResource(R.string.ohaptics_title),
                        hapticsText,
                        painterResource(R.drawable.ic_vibration),
                        go.haptics,
                    ),
                    HubEntry(
                        stringResource(R.string.notification_slider_category_title),
                        sliderText,
                        painterResource(R.drawable.ic_slider),
                        go.alertSlider,
                    ),
                    HubEntry(
                        stringResource(R.string.clear_speaker_title),
                        stringResource(R.string.parts_clear_speaker_summary),
                        painterResource(R.drawable.ic_clear_speaker),
                        go.speaker,
                    ),
                )
            )
        }
        HubSection(stringResource(R.string.hub_section_performance)) {
            HubGrid(
                listOf(
                    HubEntry(
                        stringResource(R.string.kernel_cpu_title),
                        stringResource(R.string.hub_cpu_summary),
                        rememberVectorPainter(Icons.Rounded.Memory),
                        go.cpu,
                    ),
                    HubEntry(
                        stringResource(R.string.kernel_gpu_title),
                        stringResource(R.string.hub_gpu_summary),
                        rememberVectorPainter(Icons.Rounded.ViewInAr),
                        go.gpu,
                    ),
                    HubEntry(
                        stringResource(R.string.tweak_title),
                        stringResource(R.string.hub_tweaks_summary),
                        rememberVectorPainter(Icons.Rounded.Tune),
                        go.tweaks,
                    ),
                )
            )
        }
        HubSection(stringResource(R.string.battery_category_title)) {
            HubGrid(
                listOf(
                    HubEntry(
                        stringResource(R.string.hub_charging_title),
                        chargingText,
                        painterResource(R.drawable.ic_fast_charging),
                        go.charging,
                    ),
                )
            )
        }
    }
}

@Composable
private fun HubSection(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
        )
        content()
    }
}
