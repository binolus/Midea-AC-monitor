package com.binolus.mideaacmonitor.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.binolus.mideaacmonitor.MainActivity
import com.binolus.mideaacmonitor.R
import com.binolus.mideaacmonitor.data.ApiClient
import com.binolus.mideaacmonitor.data.AppPrefs
import com.binolus.mideaacmonitor.data.ControlRequest
import com.binolus.mideaacmonitor.data.PrefsStore
import com.binolus.mideaacmonitor.data.StatusSnapshot
import com.binolus.mideaacmonitor.i18n.L10n
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class AcWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PrefsStore.load(context)
                val api = ApiClient(prefs.primaryUrl, prefs.fallbackUrl)
                val res = api.getStatus()
                pushState(context, res.data, prefs)
            } catch (_: Exception) {
                pushOffline(context)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action !in setOf(ACTION_POWER, ACTION_TEMP_DOWN, ACTION_TEMP_UP, ACTION_REFRESH)) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PrefsStore.load(context)
                val api = ApiClient(prefs.primaryUrl, prefs.fallbackUrl)
                val latest = when (action) {
                    ACTION_REFRESH -> api.refresh().data
                    ACTION_POWER -> {
                        val cur = api.getStatus().data
                        api.sendControl(ControlRequest(power = !cur.state.power)).data
                    }
                    ACTION_TEMP_DOWN -> {
                        val cur = api.getStatus().data
                        val next = (cur.state.targetTemp - 0.5).coerceIn(16.0, 30.0)
                        api.sendControl(ControlRequest(targetTemp = next)).data
                    }
                    ACTION_TEMP_UP -> {
                        val cur = api.getStatus().data
                        val next = (cur.state.targetTemp + 0.5).coerceIn(16.0, 30.0)
                        api.sendControl(ControlRequest(targetTemp = next)).data
                    }
                    else -> api.getStatus().data
                }
                pushState(context, latest, prefs)
            } catch (_: Exception) {
                pushOffline(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_POWER = "com.binolus.mideaacmonitor.ACTION_WIDGET_POWER"
        const val ACTION_TEMP_DOWN = "com.binolus.mideaacmonitor.ACTION_WIDGET_TEMP_DOWN"
        const val ACTION_TEMP_UP = "com.binolus.mideaacmonitor.ACTION_WIDGET_TEMP_UP"
        const val ACTION_REFRESH = "com.binolus.mideaacmonitor.ACTION_WIDGET_REFRESH"

        private fun actionIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val i = Intent(context, AcWidgetProvider::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun openAppIntent(context: Context): PendingIntent {
            val i = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                100,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun bindButtons(context: Context, views: RemoteViews) {
            views.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
            views.setOnClickPendingIntent(R.id.w_btn_power, actionIntent(context, ACTION_POWER, 1))
            views.setOnClickPendingIntent(R.id.w_btn_down, actionIntent(context, ACTION_TEMP_DOWN, 2))
            views.setOnClickPendingIntent(R.id.w_btn_up, actionIntent(context, ACTION_TEMP_UP, 3))
            views.setOnClickPendingIntent(R.id.w_btn_refresh, actionIntent(context, ACTION_REFRESH, 4))
        }

        fun pushState(context: Context, st: StatusSnapshot, prefs: AppPrefs) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, AcWidgetProvider::class.java))
            if (ids.isEmpty()) return

            val lang = prefs.lang
            val views = RemoteViews(context.packageName, R.layout.widget_ac)
            val name = st.deviceName.ifBlank { "Midea AC" }
            val stateLabel = if (!st.online) {
                if (L10n.isEn(lang)) "OFFLINE" else "TERPUTUS"
            } else if (st.state.power) {
                if (L10n.isEn(lang)) "ON" else "NYALA"
            } else {
                if (L10n.isEn(lang)) "OFF" else "MATI"
            }

            val t1 = L10n.fmtNum(lang, st.displayRoomTemp(), 1)
            val tgt = L10n.fmtNum(lang, st.state.targetTemp, 1)
            val wattStr = st.estimatedWatt?.let { "${it.roundToInt()} W" } ?: "-- W"
            val costStr = "${L10n.fmtIdr(lang, st.todayCostIdr)} • ${st.state.compressorFreq} Hz • ${st.state.indoorFanRpm} RPM"

            views.setTextViewText(R.id.w_title, name)
            views.setTextViewText(R.id.w_state, stateLabel)
            views.setTextViewText(R.id.w_temp, "T1 $t1 °C  •  Set $tgt °C")
            views.setTextViewText(R.id.w_watt, wattStr)
            views.setTextViewText(R.id.w_cost, costStr)
            views.setTextViewText(
                R.id.w_btn_power,
                if (st.state.power) (if (L10n.isEn(lang)) "TURN OFF" else "MATIKAN")
                else (if (L10n.isEn(lang)) "TURN ON" else "NYALAKAN")
            )
            bindButtons(context, views)
            mgr.updateAppWidget(ids, views)
        }

        fun pushOffline(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, AcWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = RemoteViews(context.packageName, R.layout.widget_ac)
            views.setTextViewText(R.id.w_state, "OFFLINE")
            views.setTextViewText(R.id.w_cost, "Tap ↻ to retry router")
            bindButtons(context, views)
            mgr.updateAppWidget(ids, views)
        }
    }
}
