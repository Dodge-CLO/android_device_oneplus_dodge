/*
 * Copyright (C) 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings.ui.glass

import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * How glass looks, set on Penguin Laboratory's Liquid Glass page. The same settings drive the
 * system's glass and every app's, so the keys must not change.
 */
@Immutable
data class GlassLook(
    /** Blur strength, 0-2 of the default. */
    val blur: Float = 1f,
    /** -1 darkest to 1 lightest. */
    val tint: Float = 0f,
    /** How milky the glass is, 0-2 of the default. */
    val frost: Float = 1f,
    /** Rim and sheen brightness, 0-2 of the default. */
    val highlight: Float = 1f,
    /** Lens bend, 1 at the default 60%. */
    val refraction: Float = 1f,
) {
    /** Colour laid over the glass for [tint]: white to lighten, black to darken. */
    fun tintColor(): Color =
        if (tint >= 0f) Color.White.copy(alpha = 0.35f * tint)
        else Color.Black.copy(alpha = 0.45f * -tint)

    fun rim(alpha: Float) = (alpha * highlight).coerceIn(0f, 1f)

    fun frost(alpha: Float) = (alpha * frost).coerceIn(0f, 1f)

    companion object {
        const val BLUR = "penguin_liquid_glass_blur"
        const val TINT = "penguin_liquid_glass_tint"
        const val FROST = "penguin_liquid_glass_frost"
        const val HIGHLIGHT = "penguin_liquid_glass_highlight"
        const val REFRACTION = "penguin_liquid_glass_refraction"
        val KEYS = listOf(BLUR, TINT, FROST, HIGHLIGHT, REFRACTION)

        fun read(resolver: ContentResolver): GlassLook {
            fun get(key: String, def: Int) = Settings.Secure.getInt(resolver, key, def)
            return GlassLook(
                blur = get(BLUR, 100).coerceIn(0, 200) / 100f,
                tint = get(TINT, 0).coerceIn(-100, 100) / 100f,
                frost = get(FROST, 100).coerceIn(0, 200) / 100f,
                highlight = get(HIGHLIGHT, 100).coerceIn(0, 200) / 100f,
                refraction = get(REFRACTION, 60).coerceIn(0, 100) / 60f,
            )
        }
    }
}

/**
 * Places that draw their own Liquid Glass, each switched on its own, apart from the system's
 * surfaces. A new place only needs an id here and a check of [isOn] where it draws.
 */
object GlassPlaces {
    const val LAB = "lab"
    const val DEVICE_SETTINGS = "device_settings"
    const val DIALER = "dialer"

    fun key(place: String) = "penguin_liquid_glass_place_$place"

    fun isOn(context: Context, place: String) =
        Settings.Secure.getInt(context.contentResolver, key(place), 1) != 0

    fun setOn(context: Context, place: String, on: Boolean) {
        Settings.Secure.putInt(context.contentResolver, key(place), if (on) 1 else 0)
    }
}

val LocalGlassLook = compositionLocalOf { GlassLook() }

/** Calls [read] again whenever one of [keys] changes. */
@Composable
private fun <T> rememberSecure(keys: List<String>, read: (Context) -> T): T {
    val context = LocalContext.current
    var value by remember { mutableStateOf(read(context)) }
    DisposableEffect(context) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    value = read(context)
                }
            }
        keys.forEach {
            context.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(it),
                false,
                observer,
            )
        }
        value = read(context)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return value
}

@Composable
fun rememberGlassLook(): GlassLook = rememberSecure(GlassLook.KEYS) { GlassLook.read(it.contentResolver) }

@Composable
fun rememberGlassPlace(place: String): Boolean =
    rememberSecure(listOf(GlassPlaces.key(place))) { GlassPlaces.isOn(it, place) }
