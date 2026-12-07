/*
 * Copyright (C) 2018-2024 crDroid Android Project
 * Copyright (C) 2025 AlphaDroid
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.lineageos.device.settings.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.PreferenceGroup
import org.lineageos.device.settings.Constants
import org.lineageos.device.settings.DeviceSettings
import org.lineageos.device.settings.R
import org.lineageos.device.settings.ui.IconListPreference
import org.lineageos.device.settings.ui.PrefIcon
import org.lineageos.device.settings.ui.appLabel
import org.lineageos.device.settings.ui.arrayOptions
import org.lineageos.device.settings.ui.defaultPrefs
import org.lineageos.device.settings.ui.picker.AppPickerDialog
import org.lineageos.device.settings.ui.SettingsScroll


@Composable
fun AlertSliderScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val prefs = remember { defaultPrefs(context) }
    val defaultUsage = remember {
        context.getString(R.string.config_defaultNotificationSliderUsage)
    }
    var usage by remember {
        mutableStateOf(prefs.getString(Constants.KEY_NOTIF_SLIDER_USAGE, defaultUsage)!!)
    }
    val initialActions = remember {
        val storedTop = prefs.getString(Constants.KEY_NOTIF_SLIDER_ACTION_TOP, "") ?: ""
        val storedMiddle = prefs.getString(Constants.KEY_NOTIF_SLIDER_ACTION_MIDDLE, "") ?: ""
        val storedBottom = prefs.getString(Constants.KEY_NOTIF_SLIDER_ACTION_BOTTOM, "") ?: ""
        if (storedTop.isNotEmpty() && storedMiddle.isNotEmpty() && storedBottom.isNotEmpty()) {
            Triple(storedTop, storedMiddle, storedBottom)
        } else {
            val defaultsId = DeviceSettings.defaultActionsResId(usage)
            val defaults = if (defaultsId != 0) context.resources.getStringArray(defaultsId)
            else emptyArray()
            Triple(
                storedTop.ifEmpty { defaults.getOrNull(0) ?: "" },
                storedMiddle.ifEmpty { defaults.getOrNull(1) ?: "" },
                storedBottom.ifEmpty { defaults.getOrNull(2) ?: "" },
            )
        }
    }
    var actionTop by remember { mutableStateOf(initialActions.first) }
    var actionMiddle by remember { mutableStateOf(initialActions.second) }
    var actionBottom by remember { mutableStateOf(initialActions.third) }
    var appTop by remember {
        mutableStateOf(prefs.getString(Constants.KEY_NOTIF_SLIDER_APP_TOP, "") ?: "")
    }
    var appMiddle by remember {
        mutableStateOf(prefs.getString(Constants.KEY_NOTIF_SLIDER_APP_MIDDLE, "") ?: "")
    }
    var appBottom by remember {
        mutableStateOf(prefs.getString(Constants.KEY_NOTIF_SLIDER_APP_BOTTOM, "") ?: "")
    }

    var pickingSliderApp by remember { mutableStateOf<String?>(null) }

    fun currentActions(): IntArray {
        fun parse(v: String) = v.toIntOrNull() ?: 0
        return intArrayOf(parse(actionTop), parse(actionMiddle), parse(actionBottom))
    }

    fun broadcast() {
        DeviceSettings.sendUpdateBroadcast(
            context.applicationContext,
            usage.toIntOrNull() ?: 0,
            currentActions(),
        )
    }

    fun applyUsage(newUsage: String) {
        usage = newUsage
        val defaultsId = DeviceSettings.defaultActionsResId(newUsage)
        if (defaultsId != 0) {
            val defaults = context.resources.getStringArray(defaultsId)
            if (defaults.size == 3) {
                actionTop = defaults[0]
                actionMiddle = defaults[1]
                actionBottom = defaults[2]
            }
        }
        prefs.edit()
            .putString(Constants.KEY_NOTIF_SLIDER_USAGE, newUsage)
            .putString(Constants.KEY_NOTIF_SLIDER_ACTION_TOP, actionTop)
            .putString(Constants.KEY_NOTIF_SLIDER_ACTION_MIDDLE, actionMiddle)
            .putString(Constants.KEY_NOTIF_SLIDER_ACTION_BOTTOM, actionBottom)
            .commit()
        broadcast()
    }

    fun applyAction(index: Int, value: String) {
        when (index) {
            0 -> actionTop = value
            1 -> actionMiddle = value
            2 -> actionBottom = value
        }
        val key = when (index) {
            0 -> Constants.KEY_NOTIF_SLIDER_ACTION_TOP
            1 -> Constants.KEY_NOTIF_SLIDER_ACTION_MIDDLE
            else -> Constants.KEY_NOTIF_SLIDER_ACTION_BOTTOM
        }
        prefs.edit().putString(key, value).apply()
        broadcast()
    }

    val appMode = usage == Constants.NOTIF_SLIDER_FOR_APPLAUNCH
    val actionArrays = DeviceSettings.sliderActionArrays(usage)
    val actionOptions = if (actionArrays != null) {
        arrayOptions(context, actionArrays.first, actionArrays.second)
    } else {
        emptyList()
    }
    val noneLabel = stringResource(R.string.notification_slider_app_none)

    SettingsScroll(contentPadding) {
        PreferenceGroup(title = stringResource(R.string.notification_slider_category_title)) {
            item {
                IconListPreference(
                    title = stringResource(R.string.notification_slider_usage_title),
                    options = arrayOptions(
                        context,
                        R.array.notification_slider_usage_entries,
                        R.array.notification_slider_usage_entry_values,
                    ),
                    value = usage,
                    onValueChange = { applyUsage(it) },
                    icon = R.drawable.ic_slider,
                )
            }
            if (!appMode) {
                item {
                    IconListPreference(
                        title = stringResource(R.string.notification_slider_top_position),
                        options = actionOptions,
                        value = actionTop,
                        onValueChange = { applyAction(0, it) },
                        icon = R.drawable.ic_up_icon,
                    )
                }
                item {
                    IconListPreference(
                        title = stringResource(R.string.notification_slider_middle_position),
                        options = actionOptions,
                        value = actionMiddle,
                        onValueChange = { applyAction(1, it) },
                        icon = R.drawable.ic_middle_icon,
                    )
                }
                item {
                    IconListPreference(
                        title = stringResource(R.string.notification_slider_bottom_position),
                        options = actionOptions,
                        value = actionBottom,
                        onValueChange = { applyAction(2, it) },
                        icon = R.drawable.ic_down_icon,
                    )
                }
            } else {
                item {
                    ClickablePreference(
                        title = stringResource(R.string.notification_slider_top_position),
                        summary = appLabel(context, appTop).ifEmpty { noneLabel },
                        customIcon = { PrefIcon(R.drawable.ic_up_icon) },
                        onClick = { pickingSliderApp = Constants.KEY_NOTIF_SLIDER_APP_TOP },
                    )
                }
                item {
                    ClickablePreference(
                        title = stringResource(R.string.notification_slider_middle_position),
                        summary = appLabel(context, appMiddle).ifEmpty { noneLabel },
                        customIcon = { PrefIcon(R.drawable.ic_middle_icon) },
                        onClick = { pickingSliderApp = Constants.KEY_NOTIF_SLIDER_APP_MIDDLE },
                    )
                }
                item {
                    ClickablePreference(
                        title = stringResource(R.string.notification_slider_bottom_position),
                        summary = appLabel(context, appBottom).ifEmpty { noneLabel },
                        customIcon = { PrefIcon(R.drawable.ic_down_icon) },
                        onClick = { pickingSliderApp = Constants.KEY_NOTIF_SLIDER_APP_BOTTOM },
                    )
                }
            }
        }

    }

    val pickerKey = pickingSliderApp
    if (pickerKey != null) {
        AppPickerDialog(
            title = stringResource(R.string.notification_slider_app_dialog_title),
            excluded = setOf(context.packageName),
            onPick = { pkg ->
                prefs.edit().putString(pickerKey, pkg).commit()
                when (pickerKey) {
                    Constants.KEY_NOTIF_SLIDER_APP_TOP -> appTop = pkg
                    Constants.KEY_NOTIF_SLIDER_APP_MIDDLE -> appMiddle = pkg
                    Constants.KEY_NOTIF_SLIDER_APP_BOTTOM -> appBottom = pkg
                }
                broadcast()
                pickingSliderApp = null
            },
            onDismiss = { pickingSliderApp = null },
            onClear = {
                prefs.edit().putString(pickerKey, "").commit()
                when (pickerKey) {
                    Constants.KEY_NOTIF_SLIDER_APP_TOP -> appTop = ""
                    Constants.KEY_NOTIF_SLIDER_APP_MIDDLE -> appMiddle = ""
                    Constants.KEY_NOTIF_SLIDER_APP_BOTTOM -> appBottom = ""
                }
                broadcast()
                pickingSliderApp = null
            },
        )
    }
}
