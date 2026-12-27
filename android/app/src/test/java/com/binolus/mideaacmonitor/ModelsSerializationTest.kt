package com.binolus.mideaacmonitor

import com.binolus.mideaacmonitor.data.FollowMeRequest
import com.binolus.mideaacmonitor.data.HistoryResponse
import com.binolus.mideaacmonitor.data.MIN_ACTIVE_HOUR_KWH
import com.binolus.mideaacmonitor.data.StatusSnapshot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsSerializationTest {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun parsesRouterStatusPayload() {
        val raw = """
        {
          "online": true,
          "last_error": "",
          "last_updated": 1796050971,
          "estimated_watt": 339,
          "cost_per_hour_idr": 490,
          "watt_source": "delta",
          "today_kwh": 2.82,
          "today_cost_idr": 4074,
          "tariff_idr": 1444.7,
          "beep_on": false,
          "state": {
            "power": true,
            "target_temp": 24,
            "indoor_temp": 25.5,
            "compressor_freq": 32,
            "indoor_fan_rpm": 1160,
            "follow_me": false
          },
          "automation": { "anti_bego": false, "anti_overcool": true, "active_action": "", "note": "Siaga" },
          "diagnosis": { "code": "throttled", "tone": "warn", "delta_target": 1.5 }
        }
        """.trimIndent()
        val parsed = json.decodeFromString<StatusSnapshot>(raw)
        assertTrue(parsed.online)
        assertEquals(339.0, parsed.estimatedWatt ?: 0.0, 0.01)
        assertEquals(1160, parsed.state.indoorFanRpm)
        assertEquals("throttled", parsed.diagnosis.code)
    }

    @Test
    fun parsesNullWattAndEmptyHistory() {
        val raw = """{"online":false,"estimated_watt":null,"state":{"power":false}}"""
        val st = json.decodeFromString<StatusSnapshot>(raw)
        assertNull(st.estimatedWatt)

        val histRaw = """{"live":[],"today_hours":[0,0.21],"daily":[{"date":"2026-11-30","used_kwh":0.21,"hours":[0,0.21]}],"tariff_idr":1444.7}"""
        val h = json.decodeFromString<HistoryResponse>(histRaw)
        assertEquals(1, h.daily.size)
        assertEquals(0.21, h.daily[0].usedKwh, 0.001)
    }

    @Test
    fun parsesFollowMeAndDisplaysRawTempWhenFresh() {
        val now = 1796300100L
        val raw = """
        {
          "online": true,
          "state": { "power": true, "indoor_temp": 26.0, "follow_me": true },
          "follow_me_temp": 26.2,
          "follow_me_humidity": 71.4,
          "follow_me_updated_at": 1796300080,
          "follow_me_manual_off": false,
          "follow_me_esp_online": true,
          "follow_me_sensor_online": true,
          "follow_me_battery": 100,
          "follow_me_seen_ago_sec": 20
        }
        """.trimIndent()
        val parsed = json.decodeFromString<StatusSnapshot>(raw)
        assertTrue(parsed.followMeEspOnline)
        assertTrue(parsed.followMeSensorOnline)
        assertEquals(100.0, parsed.followMeBattery, 0.01)
        assertEquals(26.2, parsed.displayRoomTemp(now), 0.001)
        assertEquals(71.4, parsed.freshHumidity(now) ?: 0.0, 0.001)

        // Stale (>300s) or offline falls back to AC indoor_temp and hides humidity
        assertEquals(26.0, parsed.displayRoomTemp(now + 400L), 0.001)
        assertNull(parsed.freshHumidity(now + 400L))
        assertEquals(26.0, parsed.copy(followMeSensorOnline = false).displayRoomTemp(now), 0.001)

        // Follow Me off falls back to AC indoor_temp and hides humidity
        val off = parsed.copy(state = parsed.state.copy(followMe = false))
        assertEquals(26.0, off.displayRoomTemp(now), 0.001)
        assertNull(off.freshHumidity(now))
    }

    @Test
    fun serializesFollowMeRequestWithEncodeDefaultsFalse() {
        val writerJson = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            encodeDefaults = false
        }
        assertFalse(FollowMeRequest(enabled = false).enabled)
        assertEquals("""{"enabled":false}""", writerJson.encodeToString(FollowMeRequest(enabled = false)))
        assertEquals(
            """{"enabled":true,"temp":26.2,"manual":true}""",
            writerJson.encodeToString(FollowMeRequest(enabled = true, temp = 26.2, manual = true))
        )
    }

    @Test
    fun filtersStandbyHourlyReadingsBelowPointOneKwh() {
        val sample = listOf(0.0, 0.01, 0.02, 0.09, 0.10, 0.15, 0.42)
        val active = sample.filter { it >= MIN_ACTIVE_HOUR_KWH }
        assertEquals(listOf(0.10, 0.15, 0.42), active)
    }
}
