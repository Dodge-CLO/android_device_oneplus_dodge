/*
 * SPDX-FileCopyrightText: 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.device.settings.kernel

import android.os.SystemProperties

/** Memory, I/O and network knobs, applied by init from persist props. */
object KernelTweaks {
    enum class Tweak(val prop: String, val options: List<String>) {
        TCP("persist.sys.device_settings.tcp_cong", listOf("cubic", "bbr")),
        IO_SCHED("persist.sys.device_settings.io_sched", listOf("mq-deadline", "kyber", "bfq", "none")),
        READ_AHEAD("persist.sys.device_settings.read_ahead", listOf("128", "256", "512", "1024", "2048")),
        SWAPPINESS("persist.sys.device_settings.swappiness", listOf("60", "100", "140", "160", "200")),
        MGLRU("persist.sys.device_settings.mglru", listOf("y", "n")),
    }

    fun get(tweak: Tweak): String =
        SystemProperties.get(tweak.prop, "").takeIf { it in tweak.options }.orEmpty()

    fun set(tweak: Tweak, value: String): Boolean {
        val v = if (value in tweak.options) value else ""
        return try {
            SystemProperties.set(tweak.prop, v)
            true
        } catch (e: RuntimeException) {
            false
        }
    }

    fun resetAll() {
        Tweak.entries.forEach { set(it, "") }
    }
}
