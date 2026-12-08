/*
 * SPDX-FileCopyrightText: 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package org.lineageos.device.settings.ui.screens

import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.lineageos.device.settings.Constants
import org.lineageos.device.settings.R
import org.lineageos.device.settings.haptics.OHapticsController
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.arrayOptions
import org.lineageos.device.settings.ui.defaultPrefs
import org.lineageos.device.settings.ui.glass.FloatingTabBar
import org.lineageos.device.settings.ui.glass.GlassPlaces
import org.lineageos.device.settings.ui.glass.LabEntry
import org.lineageos.device.settings.ui.glass.TabBarClearance
import org.lineageos.device.settings.ui.glass.TabItem
import org.lineageos.device.settings.ui.glass.backdropSource
import org.lineageos.device.settings.ui.glass.rememberBackdrop
import org.lineageos.device.settings.ui.glass.rememberGlassPlace

/** Where the home tabs lead. */
class HubActions(
    val autoBrightness: () -> Unit,
    val audio: () -> Unit,
    val haptics: () -> Unit,
    val alertSlider: () -> Unit,
    val speaker: () -> Unit,
    val cpu: () -> Unit,
    val gpu: () -> Unit,
    val tweaks: () -> Unit,
    val bypass: () -> Unit,
)

private val Tabs = listOf(
    TabItem(R.string.tab_display, R.drawable.ic_tab_display),
    TabItem(R.string.tab_sound, R.drawable.ic_tab_sound),
    TabItem(R.string.tab_performance, R.drawable.ic_tab_performance),
    TabItem(R.string.tab_battery, R.drawable.ic_tab_battery),
)

/** The home page. */
@Composable
fun HomeScreen(go: HubActions, onFinish: () -> Unit) {
    val pager = rememberPagerState { Tabs.size }
    val scope = rememberCoroutineScope()
    val backdrop = rememberBackdrop()
    var collapsed by remember { mutableStateOf(false) }
    var jumpTo by remember { mutableIntStateOf(-1) }
    // Reading down a tab shrinks the bar to the current tab; scrolling back up brings it back.
    val hideOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y < -12f) collapsed = true else if (consumed.y > 12f) collapsed = false
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(pager.currentPage) { collapsed = false }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val page = MaterialTheme.colorScheme.surfaceContainer
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection).nestedScroll(hideOnScroll),
        containerColor = page,
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
        ),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(Tabs[pager.currentPage].label)) },
                subtitle = { Text(stringResource(R.string.device_title)) },
                navigationIcon = {
                    IconButton(onClick = onFinish) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = page,
                    scrolledContainerColor = page,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val layout = LocalLayoutDirection.current
        // Each tab scrolls under the floating bar; keep its last row clear of it.
        val tabPadding = PaddingValues(
            start = padding.calculateStartPadding(layout),
            end = padding.calculateEndPadding(layout),
            bottom = padding.calculateBottomPadding() + TabBarClearance,
        )
        Box(Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize()
                    .backdropSource(backdrop)
                    .padding(top = padding.calculateTopPadding()),
                beyondViewportPageCount = 1,
            ) { index ->
                when (index) {
                    0 -> DisplayScreen(contentPadding = tabPadding, onOpenAutoBrightness = go.autoBrightness)
                    1 -> SoundTab(tabPadding, go)
                    2 -> PerformanceTab(tabPadding, go)
                    else -> ChargingScreen(contentPadding = tabPadding, onOpenBypass = go.bypass)
                }
            }
            FloatingTabBar(
                items = Tabs,
                selected = if (jumpTo >= 0) jumpTo else pager.targetPage,
                onSelect = { target ->
                    collapsed = false
                    jumpTo = target
                    scope.launch {
                        try {
                            val from = pager.currentPage
                            if (target - from > 1) pager.scrollToPage(target - 1)
                            else if (from - target > 1) pager.scrollToPage(target + 1)
                            pager.animateScrollToPage(target, animationSpec = spring(dampingRatio = 1f, stiffness = 300f))
                        } finally {
                            if (jumpTo == target) jumpTo = -1
                        }
                    }
                },
                glass = rememberGlassPlace(GlassPlaces.DEVICE_SETTINGS),
                collapsed = collapsed,
                onExpand = { collapsed = false },
                backdrop = backdrop,
                pagePosition =
                    if (pager.isScrollInProgress && jumpTo < 0) {
                        { pager.currentPage + pager.currentPageOffsetFraction }
                    } else null,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = padding.calculateBottomPadding() + 12.dp),
            )
        }
    }
}

@Composable
private fun EntryList(padding: PaddingValues, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(padding)
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun SoundTab(padding: PaddingValues, go: HubActions) {
    val context = LocalContext.current
    val prefs = remember { defaultPrefs(context) }
    val haptics = remember { OHapticsController(context) }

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

    var hapticsText by remember { mutableStateOf(hapticsSummary()) }
    var sliderText by remember { mutableStateOf(sliderSummary()) }
    OnResume {
        hapticsText = hapticsSummary()
        sliderText = sliderSummary()
    }
    val colors = MaterialTheme.colorScheme

    EntryList(padding) {
        LabEntry(
            title = stringResource(R.string.audio_effects_title),
            summary = stringResource(R.string.audio_effects_summary),
            status = null,
            active = true,
            icon = painterResource(R.drawable.ic_oreality),
            restShape = MaterialShapes.Cookie9Sided,
            pressedShape = MaterialShapes.Sunny,
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
            onClick = go.audio,
        )
        LabEntry(
            title = stringResource(R.string.ohaptics_title),
            summary = stringResource(R.string.hub_haptics_summary),
            status = hapticsText,
            active = haptics.isSystemHapticsEnabled,
            icon = painterResource(R.drawable.ic_vibration),
            restShape = MaterialShapes.Flower,
            pressedShape = MaterialShapes.SoftBurst,
            containerColor = colors.tertiaryContainer,
            contentColor = colors.onTertiaryContainer,
            onClick = go.haptics,
        )
        LabEntry(
            title = stringResource(R.string.notification_slider_category_title),
            summary = stringResource(R.string.hub_alert_slider_summary),
            status = sliderText,
            active = true,
            icon = painterResource(R.drawable.ic_slider),
            restShape = MaterialShapes.Slanted,
            pressedShape = MaterialShapes.Pill,
            containerColor = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer,
            onClick = go.alertSlider,
        )
        LabEntry(
            title = stringResource(R.string.clear_speaker_title),
            summary = stringResource(R.string.parts_clear_speaker_summary),
            status = null,
            active = false,
            icon = painterResource(R.drawable.ic_clear_speaker),
            restShape = MaterialShapes.Gem,
            pressedShape = MaterialShapes.Circle,
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
            onClick = go.speaker,
        )
    }
}

@Composable
private fun PerformanceTab(padding: PaddingValues, go: HubActions) {
    val colors = MaterialTheme.colorScheme
    EntryList(padding) {
        LabEntry(
            title = stringResource(R.string.kernel_cpu_title),
            summary = stringResource(R.string.hub_cpu_summary),
            status = null,
            active = false,
            icon = rememberVectorPainter(Icons.Rounded.Memory),
            restShape = MaterialShapes.Cookie6Sided,
            pressedShape = MaterialShapes.Oval,
            containerColor = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer,
            onClick = go.cpu,
        )
        LabEntry(
            title = stringResource(R.string.kernel_gpu_title),
            summary = stringResource(R.string.hub_gpu_summary),
            status = null,
            active = false,
            icon = rememberVectorPainter(Icons.Rounded.ViewInAr),
            restShape = MaterialShapes.Clover4Leaf,
            pressedShape = MaterialShapes.Square,
            containerColor = colors.tertiaryContainer,
            contentColor = colors.onTertiaryContainer,
            onClick = go.gpu,
        )
        LabEntry(
            title = stringResource(R.string.tweak_title),
            summary = stringResource(R.string.hub_tweaks_summary),
            status = null,
            active = false,
            icon = rememberVectorPainter(Icons.Rounded.Tune),
            restShape = MaterialShapes.Puffy,
            pressedShape = MaterialShapes.Cookie4Sided,
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
            onClick = go.tweaks,
        )
    }
}
