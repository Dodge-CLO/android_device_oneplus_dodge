/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import org.lineageos.device.settings.DeviceSettingsPageActivity
import androidx.compose.ui.res.stringResource
import org.lineageos.device.settings.R
import org.lineageos.device.settings.ui.screens.AlertSliderScreen
import org.lineageos.device.settings.ui.screens.AutoBrightnessScreen
import org.lineageos.device.settings.ui.screens.BypassChargingScreen
import org.lineageos.device.settings.ui.screens.ChargingScreen
import org.lineageos.device.settings.ui.screens.CoreControlScreen
import org.lineageos.device.settings.ui.screens.CpuScreen
import org.lineageos.device.settings.ui.screens.DisplayScreen
import org.lineageos.device.settings.ui.screens.GpuScreen
import org.lineageos.device.settings.ui.screens.HubActions
import org.lineageos.device.settings.ui.screens.HomeScreen
import org.lineageos.device.settings.ui.screens.OHapticsScreen
import org.lineageos.device.settings.ui.screens.TweaksScreen
import org.lineageos.device.settings.ui.screens.AudioEffectsScreen
import org.lineageos.device.settings.ui.screens.DolbyAppProfilesScreen
import org.lineageos.device.settings.ui.screens.DolbyAutoEqScreen
import org.lineageos.device.settings.ui.screens.DolbyEqualizerScreen

enum class DeviceSettingsDest(val route: String) {
    Main("main"),
    Bypass("bypass"),
    Oreality("oreality"),
    OHaptics("ohaptics"),
    DolbyEqualizer("dolby_equalizer"),
    DolbyAutoEq("dolby_autoeq"),
    DolbyAppProfiles("dolby_app_profiles"),
    Display("display"),
    AutoBrightness("auto_brightness"),
    AlertSlider("alert_slider"),
    Charging("charging"),
    Cpu("cpu"),
    CoreControl("core_control"),
    Gpu("gpu"),
    Speaker("speaker"),
    Tweaks("tweaks"),
}

@Composable
private fun titleOf(route: String): String = when (route) {
    DeviceSettingsDest.Oreality.route -> stringResource(R.string.audio_effects_title)
    DeviceSettingsDest.OHaptics.route -> stringResource(R.string.ohaptics_title)
    DeviceSettingsDest.DolbyEqualizer.route -> stringResource(R.string.dolby_eq_title)
    DeviceSettingsDest.DolbyAutoEq.route -> stringResource(R.string.dolby_autoeq_title)
    DeviceSettingsDest.DolbyAppProfiles.route -> stringResource(R.string.app_profiles_title)
    DeviceSettingsDest.Bypass.route -> stringResource(R.string.bypass_charging_title)
    DeviceSettingsDest.Display.route -> stringResource(R.string.display_category_title)
    DeviceSettingsDest.AutoBrightness.route -> stringResource(R.string.ab_title)
    DeviceSettingsDest.AlertSlider.route -> stringResource(R.string.notification_slider_category_title)
    DeviceSettingsDest.Charging.route -> stringResource(R.string.hub_charging_title)
    DeviceSettingsDest.Cpu.route -> stringResource(R.string.kernel_cpu_title)
    DeviceSettingsDest.CoreControl.route -> stringResource(R.string.kernel_core_control_title)
    DeviceSettingsDest.Gpu.route -> stringResource(R.string.kernel_gpu_title)
    DeviceSettingsDest.Speaker.route -> stringResource(R.string.clear_speaker_title)
    DeviceSettingsDest.Tweaks.route -> stringResource(R.string.tweak_title)
    else -> stringResource(R.string.device_title)
}

/** Opens [dest] as its own activity, so pages open and close like Penguin Lab's. */
fun Context.openDeviceSettingsPage(dest: DeviceSettingsDest) {
    startActivity(
        Intent(this, DeviceSettingsPageActivity::class.java)
            .putExtra(DeviceSettingsPageActivity.EXTRA_DEST, dest.name)
    )
}

/** A subpage: large title with a back arrow over [content]. */
@Composable
private fun Page(
    dest: DeviceSettingsDest,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    DeviceSettingsScaffold(title = titleOf(dest.route), onBack = onBack) { padding -> content(padding) }
}

@Composable
fun DeviceSettingsApp(
    start: DeviceSettingsDest,
    onFinish: () -> Unit,
) {
    // Every page is an activity of its own: opening, closing and the back gesture use the
    // system activity transitions, the same as Penguin Lab.
    val context = LocalContext.current
    fun open(dest: DeviceSettingsDest) = { context.openDeviceSettingsPage(dest) }

    when (start) {
        DeviceSettingsDest.Main ->
            HomeScreen(
                go = HubActions(
                    autoBrightness = open(DeviceSettingsDest.AutoBrightness),
                    audio = open(DeviceSettingsDest.Oreality),
                    haptics = open(DeviceSettingsDest.OHaptics),
                    alertSlider = open(DeviceSettingsDest.AlertSlider),
                    speaker = open(DeviceSettingsDest.Speaker),
                    cpu = open(DeviceSettingsDest.Cpu),
                    gpu = open(DeviceSettingsDest.Gpu),
                    tweaks = open(DeviceSettingsDest.Tweaks),
                    bypass = open(DeviceSettingsDest.Bypass),
                ),
                onFinish = onFinish,
            )
        DeviceSettingsDest.Display -> Page(start, onFinish) { padding ->
            DisplayScreen(contentPadding = padding, onOpenAutoBrightness = open(DeviceSettingsDest.AutoBrightness))
        }
        DeviceSettingsDest.AutoBrightness -> Page(start, onFinish) { AutoBrightnessScreen(contentPadding = it) }
        DeviceSettingsDest.AlertSlider -> Page(start, onFinish) { AlertSliderScreen(contentPadding = it) }
        DeviceSettingsDest.Charging -> Page(start, onFinish) { padding ->
            ChargingScreen(contentPadding = padding, onOpenBypass = open(DeviceSettingsDest.Bypass))
        }
        DeviceSettingsDest.Cpu -> Page(start, onFinish) { padding ->
            CpuScreen(contentPadding = padding, onOpenCores = open(DeviceSettingsDest.CoreControl))
        }
        DeviceSettingsDest.CoreControl -> Page(start, onFinish) { CoreControlScreen(contentPadding = it) }
        DeviceSettingsDest.Gpu -> Page(start, onFinish) { GpuScreen(contentPadding = it) }
        DeviceSettingsDest.Bypass -> Page(start, onFinish) { BypassChargingScreen(contentPadding = it) }
        DeviceSettingsDest.Oreality -> Page(start, onFinish) { padding ->
            AudioEffectsScreen(
                contentPadding = padding,
                onOpenDolbyEqualizer = open(DeviceSettingsDest.DolbyEqualizer),
                onOpenDolbyAutoEq = open(DeviceSettingsDest.DolbyAutoEq),
                onOpenDolbyAppProfiles = open(DeviceSettingsDest.DolbyAppProfiles),
            )
        }
        DeviceSettingsDest.DolbyEqualizer -> Page(start, onFinish) { DolbyEqualizerScreen(contentPadding = it) }
        DeviceSettingsDest.DolbyAutoEq -> Page(start, onFinish) { DolbyAutoEqScreen(contentPadding = it) }
        DeviceSettingsDest.DolbyAppProfiles -> Page(start, onFinish) { DolbyAppProfilesScreen(contentPadding = it) }
        DeviceSettingsDest.OHaptics -> Page(start, onFinish) { OHapticsScreen(contentPadding = it) }
        DeviceSettingsDest.Speaker -> Page(start, onFinish) { SpeakerScreen(contentPadding = it) }
        DeviceSettingsDest.Tweaks -> Page(start, onFinish) { TweaksScreen(contentPadding = it) }
    }
}
