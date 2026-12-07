/*
 * SPDX-FileCopyrightText: 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.axion.compose.preferences.ClickablePreference
import com.android.axion.compose.preferences.PreferenceGroup
import com.android.axion.compose.preferences.SwitchPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lineageos.device.settings.R
import org.lineageos.device.settings.kernel.KernelController
import org.lineageos.device.settings.kernel.KernelController.Cluster
import org.lineageos.device.settings.kernel.KernelController.CpuStatSample
import org.lineageos.device.settings.ui.ChoicePreference
import org.lineageos.device.settings.ui.NoteCard
import org.lineageos.device.settings.ui.SettingsScroll
import org.lineageos.device.settings.ui.StatusRow
import org.lineageos.device.settings.ui.UsageMeter
import org.lineageos.device.settings.ui.VectorIcon
import org.lineageos.device.settings.ui.dolby.HeroCard
import org.lineageos.device.settings.ui.dolby.Tile
import org.lineageos.device.settings.ui.dolby.TilePicker
import java.util.Locale

private data class ClusterState(
    val cluster: Cluster,
    val online: Boolean,
    val currentKhz: Long,
    val tempCelsius: Double,
    val effectiveMaxKhz: Long,
    val freqs: List<Long>,
    val minKhz: Long,
    val maxKhz: Long,
    val governor: String,
    val governors: List<String>,
)

private data class CpuState(
    val clusters: List<ClusterState> = emptyList(),
    val usage: Int = -1,
    val tempCelsius: Double = Double.NaN,
    val online: Int = 0,
    val total: Int = 0,
    val zramSupported: Boolean = false,
    val zramSize: Long = 0L,
    val zramAlgorithm: String = "",
    val zramAlgorithms: List<String> = emptyList(),
    val totalRam: Long = 0L,
)

private data class CoreState(val cpu: Int, val online: Boolean, val toggleable: Boolean,
    val khz: Long, val usage: Int)

private data class GpuState(
    val supported: Boolean = false,
    val model: String = "",
    val usage: Int = -1,
    val currentHz: Long = -1L,
    val tempCelsius: Double = Double.NaN,
    val thermalLevel: String = "",
    val levels: List<Long> = emptyList(),
    val minLevel: Int = 0,
    val maxLevel: Int = 0,
    val governor: String = "",
    val governors: List<String> = emptyList(),
    val busSplitSupported: Boolean = false,
    val busSplitWritable: Boolean = false,
    val busSplit: Boolean = false,
)

/** Polls [read] off the main thread every [intervalMs], again at once when [key] changes. */
@Composable
private fun <T> live(initial: T, key: Any, intervalMs: Long = 1000L, read: suspend () -> T): T {
    var value by remember { mutableStateOf(initial) }
    LaunchedEffect(key) {
        while (true) {
            value = withContext(Dispatchers.IO) { read() }
            delay(intervalMs)
        }
    }
    return value
}

/** Runs a node write off the main thread, then [done]; tells the user when the kernel refused. */
private class Writer(private val context: Context, private val scope: kotlinx.coroutines.CoroutineScope) {
    fun run(write: () -> Boolean, done: () -> Unit) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching(write).getOrDefault(false) }
            if (!ok) Toast.makeText(context, R.string.kernel_write_failed, Toast.LENGTH_SHORT).show()
            done()
        }
    }
}

private fun celsius(c: Double) = if (c.isNaN()) "–" else String.format(Locale.US, "%.1f °C", c)

// ===================================================================================
// CPU and memory
// ===================================================================================

@Composable
fun CpuScreen(contentPadding: PaddingValues, onOpenCores: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val writer = remember { Writer(context, scope) }
    var revision by remember { mutableIntStateOf(0) }
    var previous by remember { mutableStateOf<CpuStatSample?>(null) }
    var selected by remember { mutableIntStateOf(0) }
    var applyOnBoot by remember { mutableStateOf(KernelController.isApplyOnBoot(context)) }
    var zramStep by remember { mutableIntStateOf(-1) }
    var zramAlgo by remember { mutableStateOf<String?>(null) }
    var zramBusy by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    val state = live(CpuState(), revision) {
        val total = KernelController.getCpuCount()
        val sample = KernelController.sampleCpuStats(total)
        val usage = sample?.overallUsageSince(previous) ?: -1
        if (sample != null) previous = sample
        val clusters = KernelController.getClusters().mapIndexed { i, c ->
            val freqs = KernelController.getCpuFrequencies(c.policy)
            val min = if (freqs.isEmpty()) 0L
            else snapDown(freqs, KernelController.getCpuMinLimit(c).coerceIn(freqs.first(), freqs.last()))
            val max = if (freqs.isEmpty()) 0L
            else snapDown(freqs, KernelController.getCpuMaxLimit(c).coerceIn(freqs.first(), freqs.last()))
            ClusterState(
                cluster = c,
                online = c.cpus.any { KernelController.isCoreOnline(it) },
                currentKhz = KernelController.getClusterCurrentFreqKhz(c),
                tempCelsius = KernelController.getClusterTempCelsius(i),
                effectiveMaxKhz = KernelController.getCpuEffectiveMax(c),
                freqs = freqs,
                minKhz = minOf(min, max),
                maxKhz = max,
                governor = KernelController.getCpuGovernor(c.policy).orEmpty(),
                governors = KernelController.getCpuGovernors(c.policy),
            )
        }
        CpuState(
            clusters = clusters,
            usage = usage,
            tempCelsius = KernelController.getCpuTempCelsius(),
            online = (0 until total).count { KernelController.isCoreOnline(it) },
            total = total,
            zramSupported = KernelController.isZramSupported(),
            zramSize = KernelController.getZramDisksize(),
            zramAlgorithm = KernelController.getZramAlgorithm().orEmpty(),
            zramAlgorithms = KernelController.getZramAlgorithms(),
            totalRam = KernelController.getTotalRam(),
        )
    }

    val unavailable = stringResource(R.string.kernel_unavailable)
    val offline = stringResource(R.string.kernel_cluster_offline)

    SettingsScroll(contentPadding) {
        HeroCard(
            title = stringResource(R.string.kernel_cpu_title),
            subtitle = stringResource(R.string.kernel_cores_online, state.online, state.total) +
                " · " + celsius(state.tempCelsius),
            detail = if (state.usage >= 0) stringResource(R.string.kernel_cpu_usage_now, state.usage)
            else null,
            icon = rememberVectorPainter(Icons.Rounded.Memory),
            active = true,
        )

        PreferenceGroup(title = stringResource(R.string.kernel_live_title)) {
            item {
                UsageMeter(
                    stringResource(R.string.kernel_cpu_usage),
                    state.usage,
                    if (state.usage >= 0) "${state.usage}%" else unavailable,
                )
            }
            state.clusters.forEach { cs ->
                item {
                    StatusRow(
                        title = clusterLabel(cs.cluster),
                        value = if (!cs.online) offline
                        else listOf(
                            if (cs.currentKhz > 0) KernelController.formatCpuFreq(cs.currentKhz) else unavailable,
                            celsius(cs.tempCelsius),
                        ).joinToString(" · "),
                    )
                }
            }
        }

        if (state.clusters.isNotEmpty()) {
            val index = selected.coerceIn(0, state.clusters.lastIndex)
            val cs = state.clusters[index]
            val options = cs.freqs.map { it.toString() to KernelController.formatCpuFreq(it) }
            val noFreqs = if (cs.online) unavailable else offline
            PreferenceGroup(title = stringResource(R.string.kernel_frequency_title)) {
                if (state.clusters.size > 1) {
                    item {
                        TilePicker(
                            tiles = state.clusters.mapIndexed { i, c ->
                                Tile(i, clusterKind(c.cluster), rememberVectorPainter(
                                    if (i == 0) Icons.Rounded.Memory else Icons.Rounded.DeveloperBoard))
                            },
                            selected = index,
                            onSelect = { selected = it },
                        )
                    }
                }
                item {
                    ChoicePreference(
                        title = stringResource(R.string.kernel_cpu_min_title),
                        summary = if (cs.freqs.isEmpty()) noFreqs else KernelController.formatCpuFreq(cs.minKhz),
                        options = options,
                        value = cs.minKhz.toString(),
                        icon = Icons.Rounded.Speed,
                        enabled = cs.freqs.isNotEmpty(),
                    ) { v ->
                        val khz = v.toLong()
                        writer.run({
                            var ok = true
                            if (khz > cs.maxKhz) {
                                ok = KernelController.setCpuMaxLimit(cs.cluster, khz)
                                if (ok) KernelController.saveCpuMax(context, cs.cluster.policy, khz)
                            }
                            if (KernelController.setCpuMinLimit(cs.cluster, khz)) {
                                KernelController.saveCpuMin(context, cs.cluster.policy, khz)
                            } else ok = false
                            ok
                        }) { revision++ }
                    }
                }
                item {
                    val capped = cs.effectiveMaxKhz > 0 && cs.effectiveMaxKhz < cs.maxKhz
                    ChoicePreference(
                        title = stringResource(R.string.kernel_cpu_max_title),
                        summary = when {
                            cs.freqs.isEmpty() -> noFreqs
                            capped -> stringResource(
                                R.string.kernel_cpu_max_limited,
                                KernelController.formatCpuFreq(cs.maxKhz),
                                KernelController.formatCpuFreq(cs.effectiveMaxKhz),
                            )
                            else -> KernelController.formatCpuFreq(cs.maxKhz)
                        },
                        options = options,
                        value = cs.maxKhz.toString(),
                        icon = Icons.Rounded.Speed,
                        enabled = cs.freqs.isNotEmpty(),
                    ) { v ->
                        val khz = v.toLong()
                        writer.run({
                            var ok = true
                            if (khz < cs.minKhz) {
                                ok = KernelController.setCpuMinLimit(cs.cluster, khz)
                                if (ok) KernelController.saveCpuMin(context, cs.cluster.policy, khz)
                            }
                            if (KernelController.setCpuMaxLimit(cs.cluster, khz)) {
                                KernelController.saveCpuMax(context, cs.cluster.policy, khz)
                            } else ok = false
                            ok
                        }) { revision++ }
                    }
                }
                item {
                    ChoicePreference(
                        title = stringResource(R.string.kernel_cpu_governor_title),
                        summary = cs.governor.ifEmpty { noFreqs },
                        options = cs.governors.map { it to it },
                        value = cs.governor,
                        icon = Icons.Rounded.Tune,
                        enabled = cs.governors.isNotEmpty(),
                    ) { gov ->
                        writer.run({
                            KernelController.setCpuGovernor(cs.cluster.policy, gov).also {
                                if (it) KernelController.saveCpuGovernor(context, cs.cluster.policy, gov)
                            }
                        }) { revision++ }
                    }
                }
                if (state.total > 1) {
                    item {
                        ClickablePreference(
                            title = stringResource(R.string.kernel_core_control_title),
                            summary = stringResource(R.string.kernel_cores_online, state.online, state.total),
                            customIcon = { VectorIcon(Icons.Rounded.DeveloperBoard) },
                            onClick = onOpenCores,
                        )
                    }
                }
            }
        }

        if (state.zramSupported) {
            val saved = run {
                val pct = KernelController.getSavedZramPercent()
                val i = if (pct >= 0) KernelController.ZRAM_STEPS.indexOf(pct) else -1
                if (i >= 0) i else KernelController.zramStepForSize(state.zramSize, state.totalRam)
            }
            val step = if (zramStep >= 0) zramStep else saved
            val algo = zramAlgo ?: state.zramAlgorithm
            val pending = (zramStep >= 0 && zramStep != saved) ||
                (zramAlgo != null && zramAlgo != state.zramAlgorithm)
            val offLabel = stringResource(R.string.off)
            PreferenceGroup(title = stringResource(R.string.kernel_zram_title)) {
                item {
                    StatusRow(
                        title = stringResource(R.string.kernel_zram_status_title),
                        value = when {
                            zramBusy -> stringResource(R.string.kernel_zram_applying)
                            state.zramSize > 0 -> KernelController.formatBytes(state.zramSize) +
                                " · " + state.zramAlgorithm
                            else -> stringResource(R.string.kernel_zram_disabled)
                        },
                    )
                }
                item {
                    TilePicker(
                        tiles = KernelController.ZRAM_STEPS.mapIndexed { i, pct ->
                            Tile(i, if (pct == 0) offLabel else "$pct%")
                        },
                        selected = step,
                        enabled = !zramBusy,
                        onSelect = { zramStep = it },
                    )
                }
                item {
                    ChoicePreference(
                        title = stringResource(R.string.kernel_zram_algorithm_title),
                        summary = algo.ifEmpty { unavailable },
                        options = state.zramAlgorithms.map { it to it },
                        value = algo,
                        icon = Icons.Rounded.Compress,
                        enabled = !zramBusy && state.zramAlgorithms.isNotEmpty(),
                    ) { zramAlgo = it }
                }
                item {
                    ClickablePreference(
                        title = stringResource(R.string.kernel_zram_apply),
                        summary = stringResource(
                            if (pending) R.string.kernel_zram_apply_summary
                            else R.string.kernel_zram_apply_none,
                        ),
                        enabled = pending && !zramBusy,
                        onClick = {
                            val pct = KernelController.ZRAM_STEPS[step]
                            zramBusy = true
                            scope.launch {
                                withContext(Dispatchers.IO) { KernelController.commitZram(pct, algo) }
                                // init rebuilds zram0 in the background; give it time to land.
                                delay(4000)
                                zramBusy = false
                                zramStep = -1
                                zramAlgo = null
                                revision++
                            }
                        },
                    )
                }
            }
        }

        BootAndReset(
            applyOnBoot = applyOnBoot,
            onApplyOnBoot = {
                applyOnBoot = it
                KernelController.prefs(context).edit()
                    .putBoolean(KernelController.KEY_APPLY_ON_BOOT, it).apply()
            },
            onReset = { confirmReset = true },
        )

        NoteCard(stringResource(R.string.kernel_note))
    }

    if (confirmReset) {
        ResetDialog(
            onConfirm = {
                confirmReset = false
                writer.run({ KernelController.resetAll(context); true }) {
                    zramStep = -1
                    zramAlgo = null
                    revision++
                }
            },
            onDismiss = { confirmReset = false },
        )
    }
}

@Composable
fun CoreControlScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val writer = remember { Writer(context, scope) }
    var revision by remember { mutableIntStateOf(0) }
    var previous by remember { mutableStateOf<CpuStatSample?>(null) }
    val cores = live(emptyList<CoreState>(), revision) {
        val total = KernelController.getCpuCount()
        val sample = KernelController.sampleCpuStats(total)
        val result = (0 until total).map { cpu ->
            CoreState(
                cpu = cpu,
                online = KernelController.isCoreOnline(cpu),
                toggleable = KernelController.isCoreToggleable(cpu),
                khz = KernelController.getCoreCurrentFreqKhz(cpu),
                usage = sample?.coreUsageSince(previous, cpu) ?: -1,
            )
        }
        if (sample != null) previous = sample
        result
    }
    val offline = stringResource(R.string.kernel_core_offline)
    SettingsScroll(contentPadding) {
        NoteCard(stringResource(R.string.kernel_core_control_note))
        PreferenceGroup(title = stringResource(R.string.kernel_core_control_title)) {
            cores.forEach { core ->
                item {
                    SwitchPreference(
                        title = stringResource(R.string.kernel_core_title, core.cpu),
                        summary = if (!core.online) offline else listOfNotNull(
                            core.khz.takeIf { it > 0 }?.let { KernelController.formatCpuFreq(it) },
                            core.usage.takeIf { it >= 0 }?.let { "$it%" },
                        ).joinToString(" · "),
                        checked = core.online,
                        enabled = core.toggleable,
                        onCheckedChange = { on ->
                            writer.run({
                                KernelController.setCoreOnline(core.cpu, on).also {
                                    if (it) KernelController.saveCoreOnline(context, core.cpu, on)
                                }
                            }) { revision++ }
                        },
                    )
                }
            }
        }
    }
}

// ===================================================================================
// GPU
// ===================================================================================

@Composable
fun GpuScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val writer = remember { Writer(context, scope) }
    var revision by remember { mutableIntStateOf(0) }
    var applyOnBoot by remember { mutableStateOf(KernelController.isApplyOnBoot(context)) }
    var confirmReset by remember { mutableStateOf(false) }
    val gpu = live(GpuState(), revision) {
        val levels = KernelController.getGpuLevels()
        GpuState(
            supported = KernelController.isGpuSupported(),
            model = KernelController.getGpuModel().orEmpty(),
            usage = KernelController.getGpuUsagePercent(),
            currentHz = KernelController.getGpuCurrentFreqHz(),
            tempCelsius = KernelController.getGpuTempCelsius(),
            thermalLevel = KernelController.getGpuThermalLevel().orEmpty(),
            levels = levels,
            minLevel = KernelController.getGpuMinLevel().coerceIn(0, (levels.size - 1).coerceAtLeast(0)),
            maxLevel = KernelController.getGpuMaxLevel().coerceIn(0, (levels.size - 1).coerceAtLeast(0)),
            governor = KernelController.getGpuGovernor().orEmpty(),
            governors = KernelController.getGpuGovernors(),
            busSplitSupported = KernelController.isGpuBusSplitSupported(),
            busSplitWritable = KernelController.isGpuBusSplitWritable(),
            busSplit = KernelController.isGpuBusSplitEnabled(),
        )
    }
    val unavailable = stringResource(R.string.kernel_unavailable)

    SettingsScroll(contentPadding) {
        HeroCard(
            title = gpu.model.ifEmpty { stringResource(R.string.kernel_gpu_title) },
            subtitle = listOf(
                if (gpu.currentHz > 0) KernelController.formatGpuFreq(gpu.currentHz) else unavailable,
                celsius(gpu.tempCelsius),
            ).joinToString(" · "),
            detail = if (gpu.usage >= 0) stringResource(R.string.kernel_gpu_usage_now, gpu.usage) else null,
            icon = rememberVectorPainter(Icons.Rounded.ViewInAr),
            active = gpu.supported,
        )

        PreferenceGroup(title = stringResource(R.string.kernel_live_title)) {
            item {
                UsageMeter(
                    stringResource(R.string.kernel_gpu_usage),
                    gpu.usage,
                    if (gpu.usage >= 0) "${gpu.usage}%" else unavailable,
                )
            }
            item {
                StatusRow(
                    stringResource(R.string.kernel_gpu_thermal_level),
                    gpu.thermalLevel.ifEmpty { unavailable },
                )
            }
        }

        if (gpu.supported) {
            // kgsl levels run fastest first: level 0 is the top frequency.
            val options = gpu.levels.mapIndexed { i, hz -> i.toString() to KernelController.formatGpuFreq(hz) }
            PreferenceGroup(title = stringResource(R.string.kernel_frequency_title)) {
                item {
                    ChoicePreference(
                        title = stringResource(R.string.kernel_gpu_min_title),
                        summary = KernelController.formatGpuFreq(gpu.levels[gpu.minLevel]),
                        options = options.reversed(),
                        value = gpu.minLevel.toString(),
                        icon = Icons.Rounded.Speed,
                    ) { v ->
                        val level = v.toInt()
                        writer.run({
                            var ok = true
                            // A floor faster than the cap moves the cap with it.
                            if (level < gpu.maxLevel) {
                                ok = KernelController.setGpuMaxLevel(level)
                                if (ok) KernelController.saveGpuMax(context, level)
                            }
                            if (KernelController.setGpuMinLevel(level)) {
                                KernelController.saveGpuMin(context, level)
                            } else ok = false
                            ok
                        }) { revision++ }
                    }
                }
                item {
                    ChoicePreference(
                        title = stringResource(R.string.kernel_gpu_max_title),
                        summary = KernelController.formatGpuFreq(gpu.levels[gpu.maxLevel]),
                        options = options.reversed(),
                        value = gpu.maxLevel.toString(),
                        icon = Icons.Rounded.Speed,
                    ) { v ->
                        val level = v.toInt()
                        writer.run({
                            var ok = true
                            if (level > gpu.minLevel) {
                                ok = KernelController.setGpuMinLevel(level)
                                if (ok) KernelController.saveGpuMin(context, level)
                            }
                            if (KernelController.setGpuMaxLevel(level)) {
                                KernelController.saveGpuMax(context, level)
                            } else ok = false
                            ok
                        }) { revision++ }
                    }
                }
                item {
                    ChoicePreference(
                        title = stringResource(R.string.kernel_gpu_governor_title),
                        summary = gpu.governor.ifEmpty { unavailable },
                        options = gpu.governors.map { it to it },
                        value = gpu.governor,
                        icon = Icons.Rounded.Tune,
                        enabled = gpu.governors.size > 1,
                    ) { gov ->
                        writer.run({
                            KernelController.setGpuGovernor(gov).also {
                                if (it) KernelController.saveGpuGovernor(context, gov)
                            }
                        }) { revision++ }
                    }
                }
                if (gpu.busSplitSupported) {
                    item {
                        SwitchPreference(
                            title = stringResource(R.string.kernel_gpu_bus_split),
                            summary = stringResource(R.string.kernel_gpu_bus_split_summary),
                            checked = gpu.busSplit,
                            enabled = gpu.busSplitWritable,
                            onCheckedChange = { on ->
                                writer.run({
                                    KernelController.setGpuBusSplit(on).also {
                                        if (it) KernelController.saveGpuBusSplit(context, on)
                                    }
                                }) { revision++ }
                            },
                        )
                    }
                }
            }
        }

        BootAndReset(
            applyOnBoot = applyOnBoot,
            onApplyOnBoot = {
                applyOnBoot = it
                KernelController.prefs(context).edit()
                    .putBoolean(KernelController.KEY_APPLY_ON_BOOT, it).apply()
            },
            onReset = { confirmReset = true },
        )

        NoteCard(stringResource(R.string.kernel_note))
    }

    if (confirmReset) {
        ResetDialog(
            onConfirm = {
                confirmReset = false
                writer.run({ KernelController.resetAll(context); true }) { revision++ }
            },
            onDismiss = { confirmReset = false },
        )
    }
}

// ===================================================================================

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.BootAndReset(
    applyOnBoot: Boolean,
    onApplyOnBoot: (Boolean) -> Unit,
    onReset: () -> Unit,
) {
    PreferenceGroup(title = stringResource(R.string.kernel_general_title)) {
        item {
            SwitchPreference(
                title = stringResource(R.string.kernel_apply_on_boot_title),
                summary = stringResource(R.string.kernel_apply_on_boot_summary),
                checked = applyOnBoot,
                onCheckedChange = onApplyOnBoot,
            )
        }
        item {
            ClickablePreference(
                title = stringResource(R.string.kernel_reset_title),
                summary = stringResource(R.string.kernel_reset_summary),
                customIcon = { VectorIcon(Icons.Rounded.RestartAlt) },
                onClick = onReset,
            )
        }
    }
}

@Composable
private fun ResetDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.kernel_reset_title)) },
        text = { Text(stringResource(R.string.kernel_reset_confirm)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.kernel_reset_button)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun clusterKind(c: Cluster): String = stringResource(
    when (c.kind) {
        "Little" -> R.string.kernel_cluster_little
        "Prime" -> R.string.kernel_cluster_prime
        "Big" -> R.string.kernel_cluster_big
        else -> R.string.kernel_cluster_cpu
    }
)

@Composable
private fun clusterLabel(c: Cluster): String = clusterKind(c) + " · " + c.range

private fun snapDown(freqs: List<Long>, v: Long): Long = freqs.lastOrNull { it <= v } ?: freqs.first()
