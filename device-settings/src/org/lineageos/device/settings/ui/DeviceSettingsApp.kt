/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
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

// Settings' shared-axis page transition: a short slide with a cross-fade, so
// pages move like Settings subpages rather than like a new app opening.
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val SLIDE_MS = 450
private const val FADE_OUT_MS = 90
private const val FADE_IN_MS = 210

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

@Composable
fun DeviceSettingsApp(
    start: DeviceSettingsDest,
    onFinish: () -> Unit,
) {
    // No BackHandler here: NavHost handles back itself (with the predictive
    // back gesture), and the activity finishes once the stack is empty.
    val navController = rememberNavController()
    fun back() {
        if (!navController.popBackStack()) onFinish()
    }
    fun open(dest: DeviceSettingsDest) = { navController.navigate(dest.route) }

    /** A subpage: large title with a back arrow over [content]. */
    fun androidx.navigation.NavGraphBuilder.page(
        dest: DeviceSettingsDest,
        content: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit,
    ) = composable(dest.route) {
        DeviceSettingsScaffold(title = titleOf(dest.route), onBack = ::back) { padding -> content(padding) }
    }

    NavHost(
        navController = navController,
        startDestination = start.route,
        modifier = Modifier.fillMaxSize(),
        enterTransition = {
            slideIntoContainer(SlideDirection.Start, tween(SLIDE_MS, easing = Emphasized)) { it / 10 } +
                fadeIn(tween(FADE_IN_MS, delayMillis = FADE_OUT_MS))
        },
        exitTransition = {
            slideOutOfContainer(SlideDirection.Start, tween(SLIDE_MS, easing = Emphasized)) { it / 10 } +
                fadeOut(tween(FADE_OUT_MS))
        },
        popEnterTransition = {
            slideIntoContainer(SlideDirection.End, tween(SLIDE_MS, easing = Emphasized)) { it / 10 } +
                fadeIn(tween(FADE_IN_MS, delayMillis = FADE_OUT_MS))
        },
        popExitTransition = {
            slideOutOfContainer(SlideDirection.End, tween(SLIDE_MS, easing = Emphasized)) { it / 10 } +
                fadeOut(tween(FADE_OUT_MS))
        },
        // The back gesture scrubs these. NavHost's defaults shrink the page into a
        // card like an app closing; instead the page follows the finger off the
        // edge and the one below slides back in, as in Settings.
        predictivePopEnterTransition = {
            slideIntoContainer(SlideDirection.End, tween(SLIDE_MS, easing = LinearEasing)) { it / 4 }
        },
        predictivePopExitTransition = {
            slideOutOfContainer(SlideDirection.End, tween(SLIDE_MS, easing = LinearEasing))
        },
    ) {
        composable(DeviceSettingsDest.Main.route) {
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
        }
        page(DeviceSettingsDest.Display) { padding ->
            DisplayScreen(contentPadding = padding, onOpenAutoBrightness = open(DeviceSettingsDest.AutoBrightness))
        }
        page(DeviceSettingsDest.AutoBrightness) { AutoBrightnessScreen(contentPadding = it) }
        page(DeviceSettingsDest.AlertSlider) { AlertSliderScreen(contentPadding = it) }
        page(DeviceSettingsDest.Charging) { padding ->
            ChargingScreen(contentPadding = padding, onOpenBypass = open(DeviceSettingsDest.Bypass))
        }
        page(DeviceSettingsDest.Cpu) { padding ->
            CpuScreen(contentPadding = padding, onOpenCores = open(DeviceSettingsDest.CoreControl))
        }
        page(DeviceSettingsDest.CoreControl) { CoreControlScreen(contentPadding = it) }
        page(DeviceSettingsDest.Gpu) { GpuScreen(contentPadding = it) }
        page(DeviceSettingsDest.Bypass) { BypassChargingScreen(contentPadding = it) }
        page(DeviceSettingsDest.Oreality) { padding ->
            AudioEffectsScreen(
                contentPadding = padding,
                onOpenDolbyEqualizer = open(DeviceSettingsDest.DolbyEqualizer),
                onOpenDolbyAutoEq = open(DeviceSettingsDest.DolbyAutoEq),
                onOpenDolbyAppProfiles = open(DeviceSettingsDest.DolbyAppProfiles),
            )
        }
        page(DeviceSettingsDest.DolbyEqualizer) { DolbyEqualizerScreen(contentPadding = it) }
        page(DeviceSettingsDest.DolbyAutoEq) { DolbyAutoEqScreen(contentPadding = it) }
        page(DeviceSettingsDest.DolbyAppProfiles) { DolbyAppProfilesScreen(contentPadding = it) }
        page(DeviceSettingsDest.OHaptics) { OHapticsScreen(contentPadding = it) }
        page(DeviceSettingsDest.Speaker) { SpeakerScreen(contentPadding = it) }
        page(DeviceSettingsDest.Tweaks) { TweaksScreen(contentPadding = it) }
    }
}
