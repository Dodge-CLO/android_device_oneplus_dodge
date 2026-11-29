/*
 * Copyright (C) 2024-2025 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.device.settings.audio

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import org.lineageos.device.settings.R
import org.lineageos.device.settings.audio.DolbyAudioEffect.DsParam

/** Global Dolby DAP effect and the per-profile settings, from LunarisDolby. */
class DolbyController private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private var effect: DolbyAudioEffect? = null

    val available: Boolean
        get() = effect() != null

    /** The engine as AudioFlinger sees our handle; never creates the effect. */
    data class EffectState(val exists: Boolean, val hasControl: Boolean, val on: Boolean)

    @Synchronized
    fun effectState(): EffectState {
        val e = effect ?: return EffectState(false, false, false)
        return try {
            val control = e.hasControl()
            EffectState(true, control, control && e.dsOn)
        } catch (ex: RuntimeException) {
            EffectState(true, false, false)
        }
    }

    private fun profilePrefs(profile: Int): SharedPreferences =
        appContext.getSharedPreferences("$PREFS_PROFILE$profile", Context.MODE_PRIVATE)

    @Synchronized
    private fun effect(): DolbyAudioEffect? {
        effect?.let { current ->
            val ok = try {
                current.hasControl()
            } catch (e: RuntimeException) {
                false
            }
            if (ok) return current
            current.release()
            effect = null
        }
        effect = try {
            DolbyAudioEffect(EFFECT_PRIORITY, 0).also {
                // Another client can take the session 0 DAP; take it back on the engine thread.
                it.setControlStatusListener { _, granted ->
                    if (!granted) AudioEffects.requestReapply()
                }
                restore(it)
            }
        } catch (e: RuntimeException) {
            Log.e(TAG, "Dolby effect unavailable", e)
            null
        }
        return effect
    }

    private inline fun <T> withEffect(default: T, block: (DolbyAudioEffect) -> T): T =
        synchronized(this) {
            val e = effect() ?: return default
            try {
                block(e)
            } catch (ex: RuntimeException) {
                Log.e(TAG, "Dolby call failed", ex)
                default
            }
        }

    private fun restore(e: DolbyAudioEffect) {
        val profile = prefs.getInt(KEY_PROFILE, 0)
        try {
            e.profile = profile
            applyProfile(e, profile)
            e.dsOn = prefs.getBoolean(KEY_ENABLED, false)
        } catch (ex: RuntimeException) {
            Log.e(TAG, "Failed to restore Dolby state", ex)
        }
    }

    /** Pushes the settings the user changed in [profile]; the others keep the tuning's values. */
    private fun applyProfile(e: DolbyAudioEffect, profile: Int) {
        val p = profilePrefs(profile)
        fun int(key: String, param: DsParam) {
            if (p.contains(key)) e.setDapParameter(param, p.getInt(key, 0), profile)
        }
        fun bool(key: String, param: DsParam) {
            if (p.contains(key)) e.setDapParameter(param, p.getBoolean(key, false), profile)
        }
        int(KEY_IEQ, DsParam.IEQ_PRESET)
        bool(KEY_HP_VIRT, DsParam.HEADPHONE_VIRTUALIZER)
        bool(KEY_SPK_VIRT, DsParam.SPEAKER_VIRTUALIZER)
        int(KEY_WIDENING, DsParam.STEREO_WIDENING_AMOUNT)
        bool(KEY_DIALOGUE, DsParam.DIALOGUE_ENHANCER_ENABLE)
        int(KEY_DIALOGUE_AMOUNT, DsParam.DIALOGUE_ENHANCER_AMOUNT)
        bool(KEY_BASS, DsParam.BASS_ENHANCER_ENABLE)
        bool(KEY_LEVELER, DsParam.VOLUME_LEVELER_ENABLE)
        p.getString(KEY_GEQ, null)?.split(",")?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == GEQ_BANDS }
            ?.let { e.setDapParameter(DsParam.GEQ_BAND_GAINS, it.toIntArray(), profile) }
    }

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    fun setEnabled(on: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, on).apply()
        withEffect(Unit) { it.dsOn = on }
    }

    fun getProfile(): Int = prefs.getInt(KEY_PROFILE, 0)

    fun setProfile(profile: Int) {
        prefs.edit().putInt(KEY_PROFILE, profile).apply()
        withEffect(Unit) {
            it.profile = profile
            applyProfile(it, profile)
        }
    }

    private fun setParam(key: String, param: DsParam, value: Int) {
        val profile = getProfile()
        profilePrefs(profile).edit().putInt(key, value).apply()
        withEffect(Unit) { it.setDapParameter(param, value, profile) }
    }

    private fun setParam(key: String, param: DsParam, value: Boolean) {
        val profile = getProfile()
        profilePrefs(profile).edit().putBoolean(key, value).apply()
        withEffect(Unit) { it.setDapParameter(param, value, profile) }
    }

    /** The stored value, else the tuning's default for the profile and the current output. */
    private fun readInt(key: String, default: Int, tuning: (Int, DolbyTuning.Endpoint) -> Int?): Int {
        val profile = getProfile()
        val p = profilePrefs(profile)
        if (p.contains(key)) return p.getInt(key, default)
        return tuning(profile, DolbyTuning.currentEndpoint(appContext)) ?: default
    }

    private fun readBool(key: String, tuning: (Int, DolbyTuning.Endpoint) -> Boolean?): Boolean {
        val profile = getProfile()
        val p = profilePrefs(profile)
        if (p.contains(key)) return p.getBoolean(key, false)
        return tuning(profile, DolbyTuning.currentEndpoint(appContext)) ?: false
    }

    private fun tuningBool(tag: String) = { profile: Int, endpoint: DolbyTuning.Endpoint ->
        DolbyTuning.bool(profile, endpoint, tag)
    }

    fun getIeq() = readInt(KEY_IEQ, 0) { profile, endpoint -> DolbyTuning.ieq(profile, endpoint) }
    fun setIeq(v: Int) = setParam(KEY_IEQ, DsParam.IEQ_PRESET, v)
    fun getHeadphoneVirtualizer() = readBool(KEY_HP_VIRT) { profile, _ ->
        DolbyTuning.bool(profile, DolbyTuning.Endpoint.HEADPHONE, "virtualizer-enable")
    }
    fun setHeadphoneVirtualizer(v: Boolean) = setParam(KEY_HP_VIRT, DsParam.HEADPHONE_VIRTUALIZER, v)
    fun getSpeakerVirtualizer() = readBool(KEY_SPK_VIRT) { profile, _ ->
        DolbyTuning.bool(profile, DolbyTuning.Endpoint.SPEAKER, "virtualizer-enable")
    }
    fun setSpeakerVirtualizer(v: Boolean) = setParam(KEY_SPK_VIRT, DsParam.SPEAKER_VIRTUALIZER, v)
    fun getStereoWidening() = readInt(KEY_WIDENING, 32) { _, _ -> null }
    fun setStereoWidening(v: Int) = setParam(KEY_WIDENING, DsParam.STEREO_WIDENING_AMOUNT, v)
    fun getDialogue() = readBool(KEY_DIALOGUE, tuningBool("dialog-enhancer-enable"))
    fun setDialogue(v: Boolean) = setParam(KEY_DIALOGUE, DsParam.DIALOGUE_ENHANCER_ENABLE, v)
    fun getDialogueAmount() = readInt(KEY_DIALOGUE_AMOUNT, 6) { profile, endpoint ->
        DolbyTuning.int(profile, endpoint, "dialog-enhancer-amount")
    }
    fun setDialogueAmount(v: Int) = setParam(KEY_DIALOGUE_AMOUNT, DsParam.DIALOGUE_ENHANCER_AMOUNT, v)
    fun getBass() = readBool(KEY_BASS, tuningBool("bass-enhancer-enable"))
    fun setBass(v: Boolean) = setParam(KEY_BASS, DsParam.BASS_ENHANCER_ENABLE, v)
    fun getVolumeLeveler() = readBool(KEY_LEVELER, tuningBool("volume-leveler-enable"))
    fun setVolumeLeveler(v: Boolean) = setParam(KEY_LEVELER, DsParam.VOLUME_LEVELER_ENABLE, v)

    /** Full 20-band engine curve, in tenths of a dB; flat until the user shapes it. */
    fun getGeq(): IntArray {
        profilePrefs(getProfile()).getString(KEY_GEQ, null)
            ?.split(",")?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == GEQ_BANDS }
            ?.let { return it.toIntArray() }
        return IntArray(GEQ_BANDS)
    }

    fun setGeq(gains: IntArray) {
        if (gains.size != GEQ_BANDS) return
        val profile = getProfile()
        profilePrefs(profile).edit().putString(KEY_GEQ, gains.joinToString(",")).apply()
        withEffect(Unit) { it.setDapParameter(DsParam.GEQ_BAND_GAINS, gains, profile) }
    }

    /** The ten shown bands are every other engine band. */
    fun getGeq10(): IntArray = getGeq().filterIndexed { i, _ -> i % 2 == 0 }.toIntArray()

    fun setGeq10(bands: IntArray) {
        val g = IntArray(GEQ_BANDS)
        bands.forEachIndexed { i, v -> if (i * 2 < GEQ_BANDS) g[i * 2] = v }
        for (i in 1 until GEQ_BANDS - 1 step 2) g[i] = (g[i - 1] + g[i + 1]) / 2
        g[GEQ_BANDS - 1] = g[GEQ_BANDS - 2]
        setGeq(g)
    }

    /** Index into R.array.dolby_preset_values whose curve matches the current one, or -1. */
    fun matchingPreset(): Int {
        val current = getGeq10().toList()
        appContext.resources.getStringArray(R.array.dolby_preset_values).forEachIndexed { i, s ->
            val g = s.split(",").mapNotNull { it.trim().toIntOrNull() }
            if (g.size == GEQ_BANDS && g.filterIndexed { j, _ -> j % 2 == 0 } == current) return i
        }
        return -1
    }

    fun applyPreset(index: Int) {
        val values = appContext.resources.getStringArray(R.array.dolby_preset_values)
        val g = values.getOrNull(index)?.split(",")?.mapNotNull { it.trim().toIntOrNull() } ?: return
        if (g.size == GEQ_BANDS) setGeq(g.toIntArray())
    }

    fun resetProfile() {
        val profile = getProfile()
        withEffect(Unit) { it.resetProfileSpecificSettings(profile) }
        appContext.deleteSharedPreferences("$PREFS_PROFILE$profile")
    }

    /** Turns Dolby off without creating the effect, so other modes never load the engine. */
    @Synchronized
    fun disable() {
        prefs.edit().putBoolean(KEY_ENABLED, false).apply()
        val e = effect ?: return
        try {
            e.dsOn = false
        } catch (ex: RuntimeException) {
            Log.e(TAG, "Dolby call failed", ex)
        }
    }

    /** Pushes the stored profile, settings and on/off state to the engine again. */
    fun reapply() {
        withEffect(Unit) { restore(it) }
    }

    companion object {
        private const val TAG = "DolbyController"
        private const val EFFECT_PRIORITY = 100
        const val GEQ_BANDS = 20
        val BAND_FREQUENCIES = listOf(32, 64, 125, 250, 500, 1000, 2250, 5000, 10000, 19688)

        private const val PREFS = "dolby"
        private const val PREFS_PROFILE = "dolby_profile_"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_PROFILE = "profile"
        private const val KEY_IEQ = "ieq"
        private const val KEY_HP_VIRT = "hp_virtualizer"
        private const val KEY_SPK_VIRT = "spk_virtualizer"
        private const val KEY_WIDENING = "stereo_widening"
        private const val KEY_DIALOGUE = "dialogue"
        private const val KEY_DIALOGUE_AMOUNT = "dialogue_amount"
        private const val KEY_BASS = "bass"
        private const val KEY_LEVELER = "volume_leveler"
        private const val KEY_GEQ = "geq"

        @Volatile private var instance: DolbyController? = null

        fun get(context: Context): DolbyController =
            instance ?: synchronized(this) {
                instance ?: DolbyController(context).also { instance = it }
            }
    }
}
