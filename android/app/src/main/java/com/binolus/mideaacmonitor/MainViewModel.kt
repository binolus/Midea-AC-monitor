package com.binolus.mideaacmonitor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.binolus.mideaacmonitor.data.ApiClient
import com.binolus.mideaacmonitor.data.AppPrefs
import com.binolus.mideaacmonitor.data.AutomationRequest
import com.binolus.mideaacmonitor.data.ControlRequest
import com.binolus.mideaacmonitor.data.HistoryResponse
import com.binolus.mideaacmonitor.data.PrefsStore
import com.binolus.mideaacmonitor.data.SettingsRequest
import com.binolus.mideaacmonitor.data.StatusSnapshot
import com.binolus.mideaacmonitor.data.StripPrefs
import com.binolus.mideaacmonitor.i18n.L10n
import com.binolus.mideaacmonitor.widget.AcWidgetProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class UiState(
    val prefs: AppPrefs = AppPrefs(),
    val status: StatusSnapshot? = null,
    val history: HistoryResponse? = null,
    val activeRoute: String = "",
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val errorMsg: String? = null,
    val toastMsg: String? = null,
    val activeNav: Int = 0, // 0=Remote, 1=Power, 2=Charts
    val chartTab: String = "live", // live | hourly | daily
    val liveRangeMin: Int = 60, // 30 | 60 | 240
    val chartZoom: Int = 1, // 1 | 2 | 3
    val calMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val showSettings: Boolean = false
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val initialPrefs = PrefsStore.load(app)
    private val api = ApiClient(initialPrefs.primaryUrl, initialPrefs.fallbackUrl)

    private val _ui = MutableStateFlow(
        UiState(
            prefs = initialPrefs,
            showSettings = !initialPrefs.configured
        )
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var pollJob: Job? = null

    init {
        startPolling()
    }

    fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                fetchAll(silent = _ui.value.status != null)
                delay(10_000L)
            }
        }
    }

    fun fetchAll(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _ui.update { it.copy(isLoading = it.status == null) }
            try {
                val statusDef = async { api.getStatus() }
                val histDef = async { runCatching { api.getHistory() }.getOrNull() }
                val statusRes = statusDef.await()
                val histRes = histDef.await()
                _ui.update { cur ->
                    cur.copy(
                        status = statusRes.data,
                        history = histRes?.data ?: cur.history,
                        activeRoute = statusRes.route,
                        isLoading = false,
                        errorMsg = if (statusRes.data.online) null else statusRes.data.lastError.ifBlank { "AC offline" }
                    )
                }
                AcWidgetProvider.pushState(getApplication(), statusRes.data, _ui.value.prefs)
            } catch (e: Exception) {
                _ui.update { cur ->
                    cur.copy(
                        isLoading = false,
                        errorMsg = e.message ?: "Connection failed"
                    )
                }
            }
        }
    }

    fun forceRefresh() {
        viewModelScope.launch {
            _ui.update { it.copy(isBusy = true) }
            try {
                val st = api.refresh()
                val hist = runCatching { api.getHistory().data }.getOrNull()
                val lang = _ui.value.prefs.lang
                _ui.update { cur ->
                    cur.copy(
                        status = st.data,
                        history = hist ?: cur.history,
                        activeRoute = st.route,
                        isBusy = false,
                        errorMsg = null,
                        toastMsg = if (L10n.isEn(lang)) "AC data refreshed" else "Data AC diperbarui"
                    )
                }
                AcWidgetProvider.pushState(getApplication(), st.data, _ui.value.prefs)
            } catch (e: Exception) {
                _ui.update { it.copy(isBusy = false, toastMsg = "Error: ${e.message}") }
            }
        }
    }

    fun sendControl(req: ControlRequest, toastEn: String, toastId: String) {
        if (_ui.value.isBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(isBusy = true) }
            try {
                val res = api.sendControl(req)
                val lang = _ui.value.prefs.lang
                _ui.update {
                    it.copy(
                        status = res.data,
                        activeRoute = res.route,
                        isBusy = false,
                        toastMsg = if (L10n.isEn(lang)) toastEn else toastId
                    )
                }
                AcWidgetProvider.pushState(getApplication(), res.data, _ui.value.prefs)
            } catch (e: Exception) {
                _ui.update { it.copy(isBusy = false, toastMsg = "Error: ${e.message}") }
            }
        }
    }

    fun toggleDisplay() {
        if (_ui.value.isBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(isBusy = true) }
            try {
                val res = api.toggleDisplay()
                val lang = _ui.value.prefs.lang
                _ui.update {
                    it.copy(
                        status = res.data,
                        activeRoute = res.route,
                        isBusy = false,
                        toastMsg = if (L10n.isEn(lang)) "LED display toggled" else "Status layar LED diubah"
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(isBusy = false, toastMsg = "Error: ${e.message}") }
            }
        }
    }

    fun toggleAutomation(antiBego: Boolean? = null, antiOvercool: Boolean? = null) {
        viewModelScope.launch {
            try {
                val res = api.setAutomation(AutomationRequest(antiBego, antiOvercool))
                val lang = _ui.value.prefs.lang
                val label = if (antiBego != null) "Anti-Bego" else "Anti-Overcool"
                val on = antiBego ?: antiOvercool ?: false
                val msg = if (L10n.isEn(lang)) {
                    "$label ${if (on) "enabled" else "disabled"}"
                } else {
                    "$label ${if (on) "diaktifkan" else "dimatikan"}"
                }
                _ui.update { it.copy(status = res.data, activeRoute = res.route, toastMsg = msg) }
            } catch (e: Exception) {
                _ui.update { it.copy(toastMsg = "Error: ${e.message}") }
            }
        }
    }

    fun setTimer(minutes: Int) {
        viewModelScope.launch {
            try {
                val res = api.setTimer(minutes)
                val lang = _ui.value.prefs.lang
                val msg = if (minutes > 0) {
                    if (L10n.isEn(lang)) "Auto-off timer set for ${minutes / 60} hr(s)"
                    else "Timer mati diatur ${minutes / 60} jam lagi"
                } else {
                    if (L10n.isEn(lang)) "Auto-off timer cancelled" else "Timer mati dibatalkan"
                }
                _ui.update { it.copy(status = res.data, activeRoute = res.route, toastMsg = msg) }
            } catch (e: Exception) {
                _ui.update { it.copy(toastMsg = "Error: ${e.message}") }
            }
        }
    }

    fun saveSettings(
        primaryUrl: String,
        fallbackUrl: String,
        lang: String,
        themeMode: String,
        strip: StripPrefs,
        tariffIdr: Double?,
        beepOn: Boolean?
    ) {
        val updatedPrefs = AppPrefs(
            primaryUrl = primaryUrl.trim().trimEnd('/'),
            fallbackUrl = fallbackUrl.trim().trimEnd('/'),
            lang = lang,
            themeMode = themeMode,
            strip = strip,
            configured = true
        )
        PrefsStore.save(getApplication(), updatedPrefs)
        api.updateUrls(updatedPrefs.primaryUrl, updatedPrefs.fallbackUrl)
        _ui.update { it.copy(prefs = updatedPrefs, showSettings = false) }

        viewModelScope.launch {
            if (tariffIdr != null && tariffIdr in 100.0..20000.0) {
                runCatching {
                    val res = api.updateSettings(SettingsRequest(tariffIdr, beepOn))
                    _ui.update { cur ->
                        cur.copy(
                            status = res.data,
                            history = cur.history?.copy(tariffIdr = res.data.tariffIdr),
                            activeRoute = res.route,
                            toastMsg = if (L10n.isEn(lang)) "Settings saved" else "Pengaturan tersimpan"
                        )
                    }
                    AcWidgetProvider.pushState(getApplication(), res.data, updatedPrefs)
                }.onFailure {
                    fetchAll(silent = false)
                }
            } else {
                fetchAll(silent = false)
                _ui.update {
                    it.copy(toastMsg = if (L10n.isEn(lang)) "Settings saved" else "Pengaturan tersimpan")
                }
            }
        }
    }

    fun setNav(index: Int) = _ui.update { it.copy(activeNav = index) }
    fun setChartTab(tab: String) = _ui.update { it.copy(chartTab = tab) }
    fun setLiveRange(min: Int) = _ui.update { it.copy(liveRangeMin = min) }
    fun setChartZoom(zoom: Int) = _ui.update { it.copy(chartZoom = zoom) }
    fun prevMonth() = _ui.update { it.copy(calMonth = it.calMonth.minusMonths(1)) }
    fun nextMonth() = _ui.update { it.copy(calMonth = it.calMonth.plusMonths(1)) }
    fun jumpToday() = _ui.update { it.copy(calMonth = YearMonth.now(), selectedDate = LocalDate.now()) }
    fun selectDate(d: LocalDate) = _ui.update { it.copy(selectedDate = d) }
    fun setSettingsOpen(open: Boolean) = _ui.update { it.copy(showSettings = open) }
    fun consumeToast() = _ui.update { it.copy(toastMsg = null) }
}
