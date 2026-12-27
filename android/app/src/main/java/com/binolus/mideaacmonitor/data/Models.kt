package com.binolus.mideaacmonitor.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.round

const val MIN_ACTIVE_HOUR_KWH = 0.0999

@Serializable
data class ACState(
    val power: Boolean = false,
    @SerialName("target_temp") val targetTemp: Double = 24.0,
    val mode: Int = 2,
    @SerialName("mode_name") val modeName: String = "Cool",
    @SerialName("fan_speed") val fanSpeed: Int = 102,
    @SerialName("fan_name") val fanName: String = "Auto",
    @SerialName("swing_mode") val swingMode: Int = 0,
    @SerialName("swing_name") val swingName: String = "Off",
    val eco: Boolean = false,
    val turbo: Boolean = false,
    val sleep: Boolean = false,
    @SerialName("display_on") val displayOn: Boolean = false,
    @SerialName("follow_me") val followMe: Boolean = false,
    @SerialName("indoor_temp") val indoorTemp: Double = 0.0,
    @SerialName("outdoor_temp") val outdoorTemp: Double = 0.0,
    @SerialName("indoor_coil_temp") val indoorCoilTemp: Double = 0.0,
    @SerialName("outdoor_coil_temp") val outdoorCoilTemp: Double = 0.0,
    @SerialName("compressor_freq") val compressorFreq: Int = 0,
    @SerialName("indoor_fan_rpm") val indoorFanRpm: Int = 0,
    @SerialName("total_energy_kwh") val totalEnergyKwh: Double = 0.0
)

@Serializable
data class AutomationStatus(
    @SerialName("anti_bego") val antiBego: Boolean = false,
    @SerialName("anti_overcool") val antiOvercool: Boolean = false,
    @SerialName("active_action") val activeAction: String = "",
    val note: String = ""
)

@Serializable
data class Diagnosis(
    val code: String = "standby",
    val tone: String = "neutral",
    val title: String = "",
    val summary: String = "",
    val hint: String = "",
    @SerialName("delta_target") val deltaTarget: Double = 0.0,
    @SerialName("delta_coil") val deltaCoil: Double = 0.0,
    @SerialName("delta_outdoor") val deltaOutdoor: Double = 0.0,
    @SerialName("trend_label") val trendLabel: String = "Mengamati",
    @SerialName("trend_delta_10m") val trendDelta10m: Double = 0.0,
    @SerialName("coil_health") val coilHealth: String = ""
)

@Serializable
data class StatusSnapshot(
    val online: Boolean = false,
    @SerialName("last_error") val lastError: String = "",
    @SerialName("last_updated") val lastUpdated: Long = 0,
    val state: ACState = ACState(),
    @SerialName("estimated_watt") val estimatedWatt: Double? = null,
    @SerialName("cost_per_hour_idr") val costPerHourIdr: Double? = null,
    @SerialName("watt_source") val wattSource: String = "measuring",
    @SerialName("watt_wait_sec") val wattWaitSec: Int = 0,
    @SerialName("today_kwh") val todayKwh: Double = 0.0,
    @SerialName("today_cost_idr") val todayCostIdr: Double = 0.0,
    @SerialName("month_kwh") val monthKwh: Double = 0.0,
    @SerialName("month_cost_idr") val monthCostIdr: Double = 0.0,
    @SerialName("tariff_idr") val tariffIdr: Double = 1444.70,
    @SerialName("beep_on") val beepOn: Boolean = false,
    @SerialName("device_name") val deviceName: String = "",
    @SerialName("device_ip") val deviceIp: String = "",
    @SerialName("device_sn") val deviceSn: String = "",
    @SerialName("timer_off_at") val timerOffAt: Long = 0,
    val automation: AutomationStatus = AutomationStatus(),
    val diagnosis: Diagnosis = Diagnosis(),
    @SerialName("follow_me_temp") val followMeTemp: Double = 0.0,
    @SerialName("follow_me_humidity") val followMeHumidity: Double = 0.0,
    @SerialName("follow_me_updated_at") val followMeUpdatedAt: Long = 0,
    @SerialName("follow_me_manual_off") val followMeManualOff: Boolean = false,
    @SerialName("follow_me_esp_online") val followMeEspOnline: Boolean = false,
    @SerialName("follow_me_sensor_online") val followMeSensorOnline: Boolean = false,
    @SerialName("follow_me_battery") val followMeBattery: Double = 0.0,
    @SerialName("follow_me_seen_ago_sec") val followMeSeenAgoSec: Long = 0
) {
    fun displayRoomTemp(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Double {
        val age = nowEpochSec - followMeUpdatedAt
        val useSensor = state.followMe &&
            followMeTemp in 5.0..45.0 &&
            age in 0L until 300L &&
            followMeSensorOnline
        return if (useSensor) followMeTemp else state.indoorTemp
    }

    fun freshHumidity(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Double? {
        val age = nowEpochSec - followMeUpdatedAt
        return if (state.followMe && age in 0L until 300L && followMeHumidity > 0.0) {
            followMeHumidity
        } else {
            null
        }
    }

    fun followMeSourceTemp(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Double? {
        val fresh = followMeTemp > 0.0 && (nowEpochSec - followMeUpdatedAt) in 0L until 300L
        val raw = if (fresh) followMeTemp else state.indoorTemp
        if (!raw.isFinite() || raw !in 5.0..45.0) return null
        return round(raw * 10.0) / 10.0
    }
}

@Serializable
data class TelemetrySample(
    val ts: Long = 0,
    val power: Boolean = false,
    @SerialName("indoor_temp") val indoorTemp: Double = 0.0,
    @SerialName("outdoor_temp") val outdoorTemp: Double = 0.0,
    @SerialName("target_temp") val targetTemp: Double = 0.0,
    @SerialName("compressor_freq") val compressorFreq: Int = 0,
    @SerialName("indoor_fan_rpm") val indoorFanRpm: Int = 0,
    @SerialName("estimated_watt") val estimatedWatt: Double? = null
)

@Serializable
data class DayRecord(
    val date: String = "",
    @SerialName("start_kwh") val startKwh: Double = 0.0,
    @SerialName("end_kwh") val endKwh: Double = 0.0,
    @SerialName("used_kwh") val usedKwh: Double = 0.0,
    val hours: List<Double> = emptyList()
)

@Serializable
data class HistoryResponse(
    val live: List<TelemetrySample> = emptyList(),
    @SerialName("today_hours") val todayHours: List<Double> = emptyList(),
    val daily: List<DayRecord> = emptyList(),
    @SerialName("tariff_idr") val tariffIdr: Double = 1444.70
)

@Serializable
data class ControlRequest(
    val power: Boolean? = null,
    @SerialName("target_temp") val targetTemp: Double? = null,
    val mode: Int? = null,
    @SerialName("fan_speed") val fanSpeed: Int? = null,
    @SerialName("swing_mode") val swingMode: Int? = null,
    val eco: Boolean? = null,
    val turbo: Boolean? = null,
    val sleep: Boolean? = null
)

@Serializable
data class TimerRequest(val minutes: Int)

@Serializable
data class AutomationRequest(
    @SerialName("anti_bego") val antiBego: Boolean? = null,
    @SerialName("anti_overcool") val antiOvercool: Boolean? = null
)

@Serializable
data class SettingsRequest(
    @SerialName("tariff_idr") val tariffIdr: Double? = null,
    @SerialName("beep_on") val beepOn: Boolean? = null
)

@Serializable
data class FollowMeRequest(
    val enabled: Boolean,
    val temp: Double? = null,
    val manual: Boolean? = null
)

@Serializable
data class ApiError(val error: String = "")
