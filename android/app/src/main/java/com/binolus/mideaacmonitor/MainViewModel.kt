package com.binolus.mideaacmonitor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.binolus.mideaacmonitor.data.ApiClient
import com.binolus.mideaacmonitor.data.AppPrefs
import com.binolus.mideaacmonitor.data.AutomationRequest
import com.binolus.mideaacmonitor.data.ControlRequest
import com.binolus.mideaacmonitor.data.FollowMeRequest
import com.binolus.mideaacmonitor.data.HistoryResponse
import com.binolus.mideaacmonitor.data.PrefsStore
import com.binolus.mideaacmonitor.data.SettingsRequest
import com.binolus.mideaacmonitor.data.StatusSnapshot
import com.binolus.mideaacmonitor.data.StripPrefs
import com.binolus.mideaacmonitor.i18n.L10n
import com.binolus.mideaacmonitor.widget.AcWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import java.time.LocalDate
import java.time.YearMonth

data class UiState(
    val prefs: AppPrefs = AppPrefs(),
    val status: StatusSnapshot? = null,
    val history: HistoryResponse? = null,
    val activeRoute: String = "",
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val errorMsg: String? = null,
    val toastMsg: String? = null,
    val activeNav: Int = 0, // 0=Remote, 1=Power, 2=Sensor, 3=Charts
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

    private val safeHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable is CancellationException) return@CoroutineExceptionHandler
        _ui.update {
            it.copy(
                isLoading = false,
                isBusy = false,
                errorMsg = throwable.message ?: "Unexpected error"
            )
        }
    }

    private val _ui = MutableStateFlow(
        UiState(
            prefs = initialPrefs,
            isLoading = initialPrefs.configured,
            showSettings = !initialPrefs.configured
        )
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var pollJob: Job? = null
    private var isForeground = false
    private var consecutiveFailures = 0

    fun onAppForeground() {
        isForeground = true
        consecutiveFailures = 0
        if (_ui.value.prefs.configured) {
            // Clear stale transient disconnect banner while reconnecting immediately
            if (_ui.value.status != null) {
                _ui.update { it.copy(errorMsg = null) }
            }
            startPolling()
        }
    }

    fun onAppBackground() {
        isForeground = false
        pollJob?.cancel()
        pollJob = null
    }

    fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch(safeHandler) {
            while (isActive && isForeground) {
                if (_ui.value.prefs.configured) {
                    fetchAllInternal(silent = _ui.value.status != null)
                }
                delay(if (consecutiveFailures == 1) 2_000L else 10_000L)
            }
        }
    }

    fun fetchAll(silent: Boolean = false) {
        viewModelScope.launch(safeHandler) {
            fetchAllInternal(silent, reportFirstFailure = !silent)
        }
    }

    private suspend fun fetchAllInternal(silent: Boolean, reportFirstFailure: Boolean = false) {
        if (!silent) _ui.update { it.copy(isLoading = it.status == null) }
        supervisorScope {
            val statusDef = async { runCatching { api.getStatus() } }
            val histDef = async { runCatching { api.getHistory() } }

            val statusOutcome = statusDef.await()
            val histOutcome = histDef.await()

            if (!isForeground && _ui.value.status != null) return@supervisorScope

            statusOutcome.onSuccess { statusRes ->
                consecutiveFailures = 0
                _ui.update { cur ->
                    cur.copy(
                        status = statusRes.data,
                        history = histOutcome.getOrNull()?.data ?: cur.history,
                        activeRoute = statusRes.route,
                        isLoading = false,
                        errorMsg = if (statusRes.data.online) null else statusRes.data.lastError.ifBlank { "AC offline" }
                    )
                }
                runCatching {
                    AcWidgetProvider.pushState(getApplication(), statusRes.data, _ui.value.prefs)
                }
            }.onFailure { err ->
                if (err is CancellationException) return@onFailure
                consecutiveFailures++
                val hasCached = _ui.value.status != null
                val shouldShowError = !hasCached || reportFirstFailure || consecutiveFailures >= 2
                _ui.update { cur ->
                    cur.copy(
                        isLoading = false,
                        errorMsg = if (shouldShowError) (err.message ?: "Connection failed") else cur.errorMsg
                    )
                }
            }
        }
    }

    fun forceRefresh() {
        viewModelScope.launch(safeHandler) {
            _ui.update { it.copy(isBusy = true) }
            val res = runCatching { api.refresh() }
            res.onSuccess { st ->
                consecutiveFailures = 0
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
                runCatching {
                    AcWidgetProvider.pushState(getApplication(), st.data, _ui.value.prefs)
                }
            }.onFailure { e ->
                _ui.update { it.copy(isBusy = false, toastMsg = "Error: ${e.message}") }
            }
        }
    }

    fun sendControl(req: ControlRequest, toastEn: String, toastId: String) {
        if (_ui.value.isBusy) return
        viewModelScope.launch(safeHandler) {
            _ui.update { it.copy(isBusy = true) }
            runCatching { api.sendControl(req) }
                .onSuccess { res ->
                    consecutiveFailures = 0
                    val lang = _ui.value.prefs.lang
                    _ui.update {
                        it.copy(
                            status = res.data,
                            activeRoute = res.route,
                            isBusy = false,
                            errorMsg = null,
                            toastMsg = if (L10n.isEn(lang)) toastEn else toastId
                        )
                    }
                    runCatching {
                        AcWidgetProvider.pushState(getApplication(), res.data, _ui.value.prefs)
                    }
                }
                .onFailure { e ->
                    _ui.update { it.copy(isBusy = false, toastMsg = "Error: ${e.message}") }
                }
        }
    }

    fun toggleDisplay() {
        if (_ui.value.isBusy) return
        viewModelScope.launch(safeHandler) {
            _ui.update { it.copy(isBusy = true) }
            runCatching { api.toggleDisplay() }
                .onSuccess { res ->
                    val lang = _ui.value.prefs.lang
                    _ui.update {
                        it.copy(
                            status = res.data,
                            activeRoute = res.route,
                            isBusy = false,
                            errorMsg = null,
                            toastMsg = if (L10n.isEn(lang)) "LED display toggled" else "Status layar LED diubah"
                        )
                    }
                }
                .onFailure { e ->
                    _ui.update { it.copy(isBusy = false, toastMsg = "Error: ${e.message}") }
                }
        }
    }

    fun toggleAutomation(antiBego: Boolean? = null, antiOvercool: Boolean? = null) {
        viewModelScope.launch(safeHandler) {
            runCatching { api.setAutomation(AutomationRequest(antiBego, antiOvercool)) }
                .onSuccess { res ->
                    val lang = _ui.value.prefs.lang
                    val label = if (antiBego != null) "Anti-Bego" else "Anti-Overcool"
                    val on = antiBego ?: antiOvercool ?: false
                    val msg = if (L10n.isEn(lang)) {
                        "$label ${if (on) "enabled" else "disabled"}"
                    } else {
                        "$label ${if (on) "diaktifkan" else "dimatikan"}"
                    }
                    _ui.update { it.copy(status = res.data, activeRoute = res.route, errorMsg = null, toastMsg = msg) }
                }
                .onFailure { e ->
                    _ui.update { it.copy(toastMsg = "Error: ${e.message}") }
                }
        }
    }

    fun setTimer(minutes: Int) {
        viewModelScope.launch(safeHandler) {
            runCatching { api.setTimer(minutes) }
                .onSuccess { res ->
                    val lang = _ui.value.prefs.lang
                    val msg = if (minutes > 0) {
                        if (L10n.isEn(lang)) "Auto-off timer set for ${minutes / 60} hr(s)"
                        else "Timer mati diatur ${minutes / 60} jam lagi"
                    } else {
                        if (L10n.isEn(lang)) "Auto-off timer cancelled" else "Timer mati dibatalkan"
                    }
                    _ui.update { it.copy(status = res.data, activeRoute = res.route, errorMsg = null, toastMsg = msg) }
                }
                .onFailure { e ->
                    _ui.update { it.copy(toastMsg = "Error: ${e.message}") }
                }
        }
    }

    fun toggleFollowMe() {
        if (_ui.value.isBusy) return
        val cur = _ui.value.status ?: return
        val next = !cur.state.followMe
        val lang = _ui.value.prefs.lang
        val req = if (next) {
            val temp = cur.followMeSourceTemp()
            if (temp == null) {
                _ui.update {
                    it.copy(
                        toastMsg = if (L10n.isEn(lang)) "Sensor temperature not available yet"
                        else "Suhu sensor belum tersedia"
                    )
                }
                return
            }
            FollowMeRequest(enabled = true, temp = temp, manual = true)
        } else {
            FollowMeRequest(enabled = false)
        }
        viewModelScope.launch(safeHandler) {
            _ui.update { it.copy(isBusy = true) }
            runCatching { api.setFollowMe(req) }
                .onSuccess { res ->
                    consecutiveFailures = 0
                    val msg = if (next) {
                        if (L10n.isEn(lang)) "Follow Me on" else "Follow Me aktif"
                    } else {
                        if (L10n.isEn(lang)) "Follow Me off" else "Follow Me mati"
                    }
                    _ui.update {
                        it.copy(
                            status = res.data,
                            activeRoute = res.route,
                            isBusy = false,
                            errorMsg = null,
                            toastMsg = msg
                        )
                    }
                    runCatching {
                        AcWidgetProvider.pushState(getApplication(), res.data, _ui.value.prefs)
                    }
                }
                .onFailure { e ->
                    _ui.update { it.copy(isBusy = false, toastMsg = "Error: ${e.message}") }
                }
        }
    }

    /**
     * Apply visual/UI preferences immediately on tap so theme, dynamic color, language,
     * and top status strip update live without needing to press Save first.
     */
    fun updateAppearance(
        lang: String? = null,
        themeMode: String? = null,
        dynamicColor: Boolean? = null,
        strip: StripPrefs? = null
    ) {
        val cur = _ui.value.prefs
        val next = cur.copy(
            lang = lang ?: cur.lang,
            themeMode = themeMode ?: cur.themeMode,
            dynamicColor = dynamicColor ?: cur.dynamicColor,
            strip = strip ?: cur.strip
        )
        PrefsStore.save(getApplication(), next)
        _ui.update { it.copy(prefs = next) }
    }

    fun saveSettings(
        primaryUrl: String,
        fallbackUrl: String,
        lang: String,
        themeMode: String,
        dynamicColor: Boolean,
        strip: StripPrefs,
        tariffIdr: Double?,
        beepOn: Boolean?
    ) {
        val updatedPrefs = AppPrefs(
            primaryUrl = primaryUrl.trim().trimEnd('/'),
            fallbackUrl = fallbackUrl.trim().trimEnd('/'),
            lang = lang,
            themeMode = themeMode,
            dynamicColor = dynamicColor,
            strip = strip,
            configured = true
        )
        PrefsStore.save(getApplication(), updatedPrefs)
        api.updateUrls(updatedPrefs.primaryUrl, updatedPrefs.fallbackUrl)
        consecutiveFailures = 0
        _ui.update { it.copy(prefs = updatedPrefs, showSettings = false, errorMsg = null) }

        if (isForeground && (pollJob == null || pollJob?.isActive != true)) {
            startPolling()
        }

        viewModelScope.launch(safeHandler) {
            if (tariffIdr != null && tariffIdr in 100.0..20000.0 && _ui.value.status != null) {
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
                    runCatching {
                        AcWidgetProvider.pushState(getApplication(), res.data, updatedPrefs)
                    }
                }.onFailure {
                    fetchAllInternal(silent = false, reportFirstFailure = true)
                }
            } else {
                fetchAllInternal(silent = false, reportFirstFailure = true)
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
