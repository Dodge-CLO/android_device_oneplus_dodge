/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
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
import org.lineageos.device.settings.ui.screens.MainScreen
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
fun DeviceSettingsApp(
    start: DeviceSettingsDest,
    onFinish: () -> Unit,
) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: start.route
    // No BackHandler here: NavHost handles back itself (with the predictive
    // back gesture), and the activity finishes once the stack is empty.
    DeviceSettingsScaffold(
        title = when (route) {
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
        },
        onBack = {
            if (!navController.popBackStack()) onFinish()
        },
    ) { padding ->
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
        ) {
            composable(DeviceSettingsDest.Main.route) {
                fun open(dest: DeviceSettingsDest) = { navController.navigate(dest.route) }
                MainScreen(
                    contentPadding = padding,
                    go = HubActions(
                        display = open(DeviceSettingsDest.Display),
                        autoBrightness = open(DeviceSettingsDest.AutoBrightness),
                        audio = open(DeviceSettingsDest.Oreality),
                        haptics = open(DeviceSettingsDest.OHaptics),
                        alertSlider = open(DeviceSettingsDest.AlertSlider),
                        cpu = open(DeviceSettingsDest.Cpu),
                        gpu = open(DeviceSettingsDest.Gpu),
                        charging = open(DeviceSettingsDest.Charging),
                        speaker = open(DeviceSettingsDest.Speaker),
                        tweaks = open(DeviceSettingsDest.Tweaks),
                    ),
                )
            }
            composable(DeviceSettingsDest.Display.route) {
                DisplayScreen(
                    contentPadding = padding,
                    onOpenAutoBrightness = { navController.navigate(DeviceSettingsDest.AutoBrightness.route) },
                )
            }
            composable(DeviceSettingsDest.AutoBrightness.route) {
                AutoBrightnessScreen(contentPadding = padding)
            }
            composable(DeviceSettingsDest.AlertSlider.route) {
                AlertSliderScreen(contentPadding = padding)
            }
            composable(DeviceSettingsDest.Charging.route) {
                ChargingScreen(
                    contentPadding = padding,
                    onOpenBypass = { navController.navigate(DeviceSettingsDest.Bypass.route) },
                )
            }
            composable(DeviceSettingsDest.Cpu.route) {
                CpuScreen(
                    contentPadding = padding,
                    onOpenCores = { navController.navigate(DeviceSettingsDest.CoreControl.route) },
                )
            }
            composable(DeviceSettingsDest.CoreControl.route) {
                CoreControlScreen(contentPadding = padding)
            }
            composable(DeviceSettingsDest.Gpu.route) {
                GpuScreen(contentPadding = padding)
            }
            composable(DeviceSettingsDest.Bypass.route) {
                BypassChargingScreen(contentPadding = padding)
            }
            composable(DeviceSettingsDest.Oreality.route) {
                AudioEffectsScreen(
                    contentPadding = padding,
                    onOpenDolbyEqualizer = { navController.navigate(DeviceSettingsDest.DolbyEqualizer.route) },
                    onOpenDolbyAutoEq = { navController.navigate(DeviceSettingsDest.DolbyAutoEq.route) },
                    onOpenDolbyAppProfiles = {
                        navController.navigate(DeviceSettingsDest.DolbyAppProfiles.route)
                    },
                )
            }
            composable(DeviceSettingsDest.DolbyEqualizer.route) {
                DolbyEqualizerScreen(contentPadding = padding)
            }
            composable(DeviceSettingsDest.DolbyAutoEq.route) {
                DolbyAutoEqScreen(contentPadding = padding)
            }
            composable(DeviceSettingsDest.DolbyAppProfiles.route) {
                DolbyAppProfilesScreen(contentPadding = padding)
            }
            composable(DeviceSettingsDest.OHaptics.route) {
                OHapticsScreen(contentPadding = padding)
            }
            composable(DeviceSettingsDest.Speaker.route) {
                SpeakerScreen(contentPadding = padding)
            }
            composable(DeviceSettingsDest.Tweaks.route) {
                TweaksScreen(contentPadding = padding)
            }
        }
    }
}
