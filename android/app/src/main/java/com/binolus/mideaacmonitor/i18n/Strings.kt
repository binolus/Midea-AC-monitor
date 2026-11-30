package com.binolus.mideaacmonitor.i18n

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

data class DiagText(val title: String, val summary: String, val hint: String)

object L10n {
    fun isEn(lang: String) = lang == "en"
    fun locale(lang: String): Locale = if (isEn(lang)) Locale.US else Locale("id", "ID")

    fun fmtNum(lang: String, value: Double, decimals: Int = 1): String {
        val nf = NumberFormat.getNumberInstance(locale(lang)).apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
        }
        return nf.format(value)
    }

    fun fmtIdr(lang: String, value: Double): String {
        val nf = NumberFormat.getIntegerInstance(locale(lang))
        return "Rp " + nf.format(value.roundToLong())
    }

    fun weekdays(lang: String): List<String> = if (isEn(lang)) {
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    } else {
        listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
    }

    fun diagText(lang: String, code: String, fallbackTitle: String, fallbackSummary: String, fallbackHint: String): DiagText {
        if (!isEn(lang)) return DiagText(fallbackTitle, fallbackSummary, fallbackHint)
        return when (code) {
            "offline" -> DiagText(
                "Waiting for AC unit connection",
                "PCB sensors are currently unreachable on the local network.",
                "Verify the AC has power and is connected to the same Wi-Fi network as the router."
            )
            "standby" -> DiagText(
                "AC Unit Off (Standby)",
                "Compressor and fan are stopped. Only standby PCB circuits draw minimal power.",
                "Turn on the AC from the Remote tab to start monitoring cooling telemetry."
            )
            "fan_only" -> DiagText(
                "Fan Only Mode (No Compressor)",
                "Unit is circulating room air without active refrigeration.",
                "Switch to Cool or Dry mode to actively lower room temperature."
            )
            "cutoff" -> DiagText(
                "Compressor Resting (Cut-Off)",
                "Target temperature reached or compressor is in short-cycle protection pause.",
                "Only the indoor fan is running, keeping power draw very low."
            )
            "coil_weak" -> DiagText(
                "Weak Indoor Coil Cooling",
                "Compressor is active, but the delta between room (T1) and evaporator coil (T2) is below 4 °C.",
                "Check if the indoor filter is dirty, or wait a few minutes if the AC just started."
            )
            "overcool" -> DiagText(
                "Inverter at Minimum Floor (Overcool Risk)",
                "Compressor is at its minimum floor (16-20 Hz), yet the PCB has not cut off. Since T1 sits near the ceiling, bed level often feels colder.",
                "Raise target by +0.5 or +1 °C if too cold, or enable Anti-Overcool."
            )
            "throttled" -> DiagText(
                "Power-Capped / Conservative PID",
                "Room temperature remains above target while compressor frequency stays under 35 Hz (often IR Gear 50%/75%, ECO mode, or conservative PID).",
                "Disable Gear on the physical remote, raise fan to Med/High, or enable Anti-Bego."
            )
            "heavy_cool" -> DiagText(
                "Full Cooling (High Load)",
                "Compressor is ramping hard to reach setpoint quickly. Power is temporarily high and will taper down near target.",
                "Keep doors and windows closed so the inverter drops to efficient cruising speed sooner."
            )
            "holding" -> DiagText(
                "Holding Setpoint Smoothly",
                "Room temperature matches target and the inverter is modulating smoothly without stop-start cycles.",
                "Most efficient operating zone for steady comfort and low electricity cost."
            )
            "cooling" -> DiagText(
                "Steady Cooling",
                "Compressor is actively bringing room temperature down toward target at medium frequency.",
                "Check the Live chart to monitor room temperature (T1) drop rate."
            )
            else -> DiagText(fallbackTitle, fallbackSummary, fallbackHint)
        }
    }

    fun coilHealth(lang: String, raw: String): String {
        if (!isEn(lang)) return raw.ifBlank { "--" }
        return when (raw) {
            "Sangat Dingin" -> "Very Cold"
            "Baik" -> "Good"
            "Sedang" -> "Moderate"
            "Lemah" -> "Weak"
            "Normal" -> "Normal"
            else -> raw.ifBlank { "--" }
        }
    }

    fun trendLabel(lang: String, raw: String): String {
        if (!isEn(lang)) return raw.ifBlank { "Mengamati" }
        return when (raw) {
            "Mengamati" -> "Observing"
            "Turun" -> "Dropping"
            "Naik" -> "Rising"
            "Stabil" -> "Steady"
            else -> raw.ifBlank { "Observing" }
        }
    }

    fun autoNote(lang: String, note: String): String {
        if (note.isBlank()) return if (isEn(lang)) "Disabled (full manual control)" else "Nonaktif (kontrol manual sepenuhnya)"
        if (!isEn(lang)) return note
        return when {
            note.contains("Nonaktif") -> "Disabled (full manual control)"
            note.contains("Siaga memantau") -> "Standby: monitoring temperature & compressor Hz"
            note.contains("jeda keamanan") -> "Standby (safety cooldown)"
            note.contains("mengamati kompresor tertahan") -> "Anti-Bego watching stalled compressor"
            note.contains("Anti-Bego aktif") -> "Anti-Bego active: Turbo boosting compressor"
            note.contains("Boost selesai") -> "Boost complete, back to normal"
            note.contains("Anti-Overcool aktif") -> "Anti-Overcool active: target shifted +1 °C"
            note.contains("Anti-Overcool mengamati") -> "Anti-Overcool watching minimum floor compressor"
            note.contains("Jeda") -> "3-min safety pause after manual control"
            else -> note
        }
    }
}
