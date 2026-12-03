package com.binolus.mideaacmonitor.tile

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.binolus.mideaacmonitor.data.ApiClient
import com.binolus.mideaacmonitor.data.ControlRequest
import com.binolus.mideaacmonitor.data.PrefsStore
import com.binolus.mideaacmonitor.data.StatusSnapshot
import com.binolus.mideaacmonitor.i18n.L10n
import com.binolus.mideaacmonitor.widget.AcWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class AcQuickTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            try {
                val prefs = PrefsStore.load(applicationContext)
                val api = ApiClient(prefs.primaryUrl, prefs.fallbackUrl)
                val res = api.getStatus()
                updateTile(res.data, prefs.lang)
                AcWidgetProvider.pushState(applicationContext, res.data, prefs)
            } catch (_: Exception) {
                setTileUnavailable()
            }
        }
    }

    override fun onClick() {
        super.onClick()
        val tile = qsTile ?: return
        val currentlyOn = tile.state == Tile.STATE_ACTIVE
        tile.state = if (currentlyOn) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.updateTile()

        scope.launch {
            try {
                val prefs = PrefsStore.load(applicationContext)
                val api = ApiClient(prefs.primaryUrl, prefs.fallbackUrl)
                val updated = api.sendControl(ControlRequest(power = !currentlyOn)).data
                updateTile(updated, prefs.lang)
                AcWidgetProvider.pushState(applicationContext, updated, prefs)
            } catch (_: Exception) {
                setTileUnavailable()
            }
        }
    }

    private fun updateTile(st: StatusSnapshot, lang: String) {
        val tile = qsTile ?: return
        tile.state = when {
            !st.online -> Tile.STATE_UNAVAILABLE
            st.state.power -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.label = "Midea AC"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (!st.online) {
                "Offline"
            } else {
                val t1 = L10n.fmtNum(lang, st.displayRoomTemp(), 1)
                val w = st.estimatedWatt?.let { " • ${it.roundToInt()}W" } ?: ""
                "$t1°C$w"
            }
        }
        tile.updateTile()
    }

    private fun setTileUnavailable() {
        val tile = qsTile ?: return
        tile.state = Tile.STATE_UNAVAILABLE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = "Offline"
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
