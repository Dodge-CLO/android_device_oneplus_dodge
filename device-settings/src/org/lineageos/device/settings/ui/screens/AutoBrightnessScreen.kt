/*
 * SPDX-FileCopyrightText: 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.view.Display
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.LocalPreferencePosition
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.PreferenceGroupScope
import com.android.axion.compose.preferences.SwitchPreference
import com.android.axion.compose.preferences.preferenceShape
import kotlinx.coroutines.delay
import org.lineageos.device.settings.R
import org.lineageos.device.settings.brightness.AutoBrightness
import org.lineageos.device.settings.brightness.AutoBrightness.Tunable
import org.lineageos.device.settings.ui.NoteCard
import org.lineageos.device.settings.ui.OnResume
import org.lineageos.device.settings.ui.SettingsScroll
import org.lineageos.device.settings.ui.dolby.ChipRow
import org.lineageos.device.settings.ui.dolby.HeroCard
import org.lineageos.device.settings.ui.dolby.LevelSlider
import org.lineageos.device.settings.ui.dolby.Tile
import org.lineageos.device.settings.ui.dolby.TilePicker
import java.util.Locale
import kotlin.math.log10
import kotlin.math.roundToInt

private const val MAX_LUX = 40000f

@Composable
fun AutoBrightnessScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    var values by remember { mutableStateOf(AutoBrightness.read(context)) }
    var curve by remember { mutableStateOf(AutoBrightness.curve(context)) }
    var memory by remember { mutableStateOf(AutoBrightness.memoryMinutes(context)) }
    var autoOn by remember { mutableStateOf(isAutoOn(context)) }
    val base = remember { AutoBrightness.defaultCurve(context) }
    val lux = rememberAmbientLux(context)
    var level by remember { mutableFloatStateOf(screenLevel(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            level = screenLevel(context)
            delay(500)
        }
    }
    OnResume {
        values = AutoBrightness.read(context)
        autoOn = isAutoOn(context)
    }

    fun set(t: Tunable, v: Int) {
        AutoBrightness.set(context, t, v)
        values = AutoBrightness.read(context)
    }

    fun setCurve(c: AutoBrightness.Curve) {
        curve = c
        AutoBrightness.setCurve(context, c)
    }

    SettingsScroll(contentPadding) {
        HeroCard(
            title = stringResource(R.string.ab_title),
            subtitle = if (autoOn) {
                stringResource(
                    R.string.ab_hero_live,
                    if (lux < 0f) "–" else formatLux(lux),
                    (level * 100).roundToInt(),
                )
            } else {
                stringResource(R.string.ab_hero_off)
            },
            detail = stringResource(R.string.ab_hero_detail),
            icon = rememberVectorPainter(Icons.Rounded.BrightnessAuto),
            active = autoOn,
        )

        PreferenceGroup {
            item {
                SwitchPreference(
                    title = stringResource(R.string.ab_enable_title),
                    summary = stringResource(R.string.ab_enable_summary),
                    checked = autoOn,
                    onCheckedChange = {
                        Settings.System.putInt(
                            context.contentResolver,
                            Settings.System.SCREEN_BRIGHTNESS_MODE,
                            if (it) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                            else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                        )
                        autoOn = it
                    },
                )
            }
        }

        // ----- Curve -----
        PreferenceGroup(title = stringResource(R.string.ab_curve_title)) {
            if (base != null) {
                item { CurvePreview(base, AutoBrightness.scaledCurve(base, curve), lux) }
            }
            item {
                val presets = listOf(
                    AutoBrightness.CurvePreset.DIMMER to stringResource(R.string.ab_curve_dimmer),
                    AutoBrightness.CurvePreset.STOCK to stringResource(R.string.ab_curve_stock),
                    AutoBrightness.CurvePreset.BRIGHTER to stringResource(R.string.ab_curve_brighter),
                )
                ChipRow(
                    items = presets,
                    selected = AutoBrightness.CurvePreset.entries.firstOrNull { it.curve == curve },
                    onSelect = { setCurve(it.curve) },
                )
            }
            item {
                LevelSlider(
                    title = stringResource(R.string.ab_curve_dark),
                    summary = stringResource(R.string.ab_curve_dark_summary),
                    value = curve.dark,
                    range = AutoBrightness.CURVE_RANGE,
                    format = ::percent,
                    onValueChange = { setCurve(curve.copy(dark = it)) },
                )
            }
            item {
                LevelSlider(
                    title = stringResource(R.string.ab_curve_indoor),
                    summary = stringResource(R.string.ab_curve_indoor_summary),
                    value = curve.indoor,
                    range = AutoBrightness.CURVE_RANGE,
                    format = ::percent,
                    onValueChange = { setCurve(curve.copy(indoor = it)) },
                )
            }
            item {
                LevelSlider(
                    title = stringResource(R.string.ab_curve_outdoor),
                    summary = stringResource(R.string.ab_curve_outdoor_summary),
                    value = curve.outdoor,
                    range = AutoBrightness.CURVE_RANGE,
                    format = ::percent,
                    onValueChange = { setCurve(curve.copy(outdoor = it)) },
                )
            }
        }

        // ----- Response -----
        PreferenceGroup(title = stringResource(R.string.ab_response_title)) {
            item {
                TilePicker(
                    tiles = listOf(
                        Tile(AutoBrightness.Response.RELAXED, stringResource(R.string.ab_response_relaxed),
                            rememberVectorPainter(Icons.Rounded.SelfImprovement)),
                        Tile(AutoBrightness.Response.BALANCED, stringResource(R.string.ab_response_balanced),
                            rememberVectorPainter(Icons.Rounded.Balance)),
                        Tile(AutoBrightness.Response.QUICK, stringResource(R.string.ab_response_quick),
                            rememberVectorPainter(Icons.Rounded.Bolt)),
                    ),
                    selected = AutoBrightness.matchingResponse(values),
                    onSelect = {
                        AutoBrightness.applyResponse(context, it)
                        values = AutoBrightness.read(context)
                    },
                )
            }
            tunable(values, Tunable.BRIGHTEN_DEBOUNCE, R.string.ab_brighten_debounce,
                R.string.ab_brighten_debounce_summary, ::seconds, ::set)
            tunable(values, Tunable.DARKEN_DEBOUNCE, R.string.ab_darken_debounce,
                R.string.ab_darken_debounce_summary, ::seconds, ::set)
            tunable(values, Tunable.HORIZON_SHORT, R.string.ab_horizon_short,
                R.string.ab_horizon_short_summary, ::seconds, ::set)
            tunable(values, Tunable.HORIZON_LONG, R.string.ab_horizon_long,
                R.string.ab_horizon_long_summary, ::seconds, ::set)
            tunable(values, Tunable.SENSOR_RATE, R.string.ab_sensor_rate,
                R.string.ab_sensor_rate_summary, ::millis, ::set)
        }

        // ----- Sensitivity -----
        PreferenceGroup(title = stringResource(R.string.ab_sensitivity_title)) {
            tunable(values, Tunable.BRIGHTEN_MIN_LUX, R.string.ab_brighten_min,
                R.string.ab_brighten_min_summary, ::luxValue, ::set)
            tunable(values, Tunable.DARKEN_MIN_LUX, R.string.ab_darken_min,
                R.string.ab_darken_min_summary, ::luxValue, ::set)
            tunable(values, Tunable.BRIGHTEN_SCALE, R.string.ab_brighten_scale,
                R.string.ab_brighten_scale_summary, ::percent, ::set)
            tunable(values, Tunable.DARKEN_SCALE, R.string.ab_darken_scale,
                R.string.ab_darken_scale_summary, ::percent, ::set)
            tunable(values, Tunable.LEVEL_THRESHOLD, R.string.ab_level_threshold,
                R.string.ab_level_threshold_summary, ::percent, ::set)
        }

        // ----- Transitions -----
        PreferenceGroup(title = stringResource(R.string.ab_transitions_title)) {
            tunable(values, Tunable.RAMP_INCREASE, R.string.ab_ramp_increase,
                R.string.ab_ramp_increase_summary, ::percentPerSecond, ::set)
            tunable(values, Tunable.RAMP_DECREASE, R.string.ab_ramp_decrease,
                R.string.ab_ramp_decrease_summary, ::percentPerSecond, ::set)
            tunable(values, Tunable.RAMP_INCREASE_MAX, R.string.ab_ramp_increase_max,
                R.string.ab_ramp_increase_max_summary, ::seconds, ::set)
            tunable(values, Tunable.RAMP_DECREASE_MAX, R.string.ab_ramp_decrease_max,
                R.string.ab_ramp_decrease_max_summary, ::seconds, ::set)
        }

        // ----- Learning -----
        PreferenceGroup(title = stringResource(R.string.ab_learning_title)) {
            item {
                // config_autoBrightnessShortTermModelTimeout: 300000 ms.
                val systemDefault =
                    stringResource(R.string.ab_memory_default_value, minutes(STOCK_MEMORY_MINUTES))
                LevelSlider(
                    title = stringResource(R.string.ab_memory),
                    summary = stringResource(R.string.ab_memory_summary),
                    value = memory,
                    range = AutoBrightness.MEMORY_RANGE,
                    format = { if (it == 0) systemDefault else minutes(it) },
                    onValueChange = {
                        memory = it
                        AutoBrightness.setMemoryMinutes(context, it)
                    },
                )
            }
            item {
                ClickablePreference(
                    title = stringResource(R.string.ab_forget),
                    summary = stringResource(R.string.ab_forget_summary),
                    onClick = { AutoBrightness.forgetAdjustments(context) },
                )
            }
        }

        PreferenceGroup {
            item {
                ClickablePreference(
                    title = stringResource(R.string.ab_reset),
                    summary = stringResource(R.string.ab_reset_summary),
                    onClick = {
                        AutoBrightness.resetAll(context)
                        values = AutoBrightness.read(context)
                        curve = AutoBrightness.curve(context)
                        memory = AutoBrightness.memoryMinutes(context)
                    },
                )
            }
        }

        NoteCard(stringResource(R.string.ab_note))
    }
}

private fun PreferenceGroupScope.tunable(
    values: Map<Tunable, Int>,
    t: Tunable,
    title: Int,
    summary: Int,
    format: (Int) -> String,
    onChange: (Tunable, Int) -> Unit,
) {
    item {
        val value = values[t] ?: t.default
        val def = format(t.default)
        LevelSlider(
            title = stringResource(title),
            summary = stringResource(summary) + "\n" + stringResource(R.string.ab_default, def),
            value = value,
            range = t.range,
            format = format,
            step = t.step,
            onValueChange = { onChange(t, it) },
        )
    }
}

/** Stock curve dashed, the user's solid, and where the light is now; lux on a log scale. */
@Composable
private fun CurvePreview(
    base: Pair<FloatArray, FloatArray>,
    tuned: Pair<FloatArray, FloatArray>,
    lux: Float,
) {
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline
    val grid = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(preferenceShape(LocalPreferencePosition.current))
            .background(MaterialTheme.colorScheme.surfaceBright)
            .padding(16.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val maxNits = maxOf(base.second.maxOrNull() ?: 1f, tuned.second.maxOrNull() ?: 1f)
            fun x(l: Float) = size.width * (log10(l + 1f) / log10(MAX_LUX + 1f)).coerceIn(0f, 1f)
            fun y(n: Float) = size.height * (1f - (n / maxNits).coerceIn(0f, 1f))
            for (decade in listOf(10f, 100f, 1000f, 10000f)) {
                drawLine(grid, Offset(x(decade), 0f), Offset(x(decade), size.height), 1.dp.toPx())
            }
            fun path(curve: Pair<FloatArray, FloatArray>) = Path().apply {
                curve.first.forEachIndexed { i, l ->
                    val p = Offset(x(l), y(curve.second[i]))
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                lineTo(size.width, y(curve.second.last()))
            }
            drawPath(
                path(base), outline,
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))),
            )
            drawPath(path(tuned), primary, style = Stroke(3.dp.toPx()))
            if (lux >= 0f) {
                val nits = interpolate(tuned, lux)
                drawCircle(primary, 6.dp.toPx(), Offset(x(lux), y(nits)))
            }
        }
    }
}

private fun interpolate(curve: Pair<FloatArray, FloatArray>, lux: Float): Float {
    val (xs, ys) = curve
    if (lux <= xs.first()) return ys.first()
    for (i in 1 until xs.size) {
        if (lux <= xs[i]) {
            val t = (lux - xs[i - 1]) / (xs[i] - xs[i - 1])
            return ys[i - 1] + (ys[i] - ys[i - 1]) * t
        }
    }
    return ys.last()
}

@Composable
private fun rememberAmbientLux(context: Context): Float {
    var lux by remember { mutableFloatStateOf(-1f) }
    DisposableEffect(Unit) {
        val sm = context.getSystemService(SensorManager::class.java)
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_LIGHT)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                lux = event.values[0]
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {}
        }
        if (sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        onDispose { sm?.unregisterListener(listener) }
    }
    return lux
}

private fun isAutoOn(context: Context) = Settings.System.getInt(
    context.contentResolver,
    Settings.System.SCREEN_BRIGHTNESS_MODE,
    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC

private fun screenLevel(context: Context): Float = runCatching {
    context.getSystemService(DisplayManager::class.java).getBrightness(Display.DEFAULT_DISPLAY)
}.getOrDefault(0f).coerceIn(0f, 1f)

private fun formatLux(lux: Float) =
    if (lux < 10f) String.format(Locale.US, "%.1f", lux) else lux.roundToInt().toString()

private fun percent(v: Int) = "$v%"
private fun seconds(ms: Int): String {
    val s = if (ms % 1000 == 0) (ms / 1000).toString()
    else String.format(Locale.US, "%.2f", ms / 1000f).trimEnd('0').trimEnd('.')
    return "$s s"
}
private fun millis(ms: Int) = "$ms ms"
private fun luxValue(v: Int) = "$v lx"
private fun minutes(v: Int) = "$v min"

private const val STOCK_MEMORY_MINUTES = 5
private fun percentPerSecond(v: Int) = "$v%/s"
