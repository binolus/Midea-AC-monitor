package com.binolus.mideaacmonitor

import com.binolus.mideaacmonitor.data.HistoryResponse
import com.binolus.mideaacmonitor.data.StatusSnapshot
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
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
}
