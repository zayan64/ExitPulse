package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppThemeMode
import com.example.data.model.DeviceNetworkSnapshot
import com.example.data.model.IpLocationInfo
import com.example.data.model.WidgetPreferences
import com.example.data.model.WidgetThemeStyle
import com.example.data.repository.ExitPulseRepository
import com.example.sync.ExitPulseSyncService
import com.example.sync.ExitPulseWorkScheduler
import com.example.widget.ExitPulseWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HistoryFilter(val label: String) {
  ALL("All Exits"),
  VPN_ONLY("Encrypted Tunnel"),
  DIRECT_ONLY("Direct ISP"),
}

data class ExitPulseUiState(
  val isRefreshing: Boolean = false,
  val isMonitorRunning: Boolean = false,
  val currentIp: IpLocationInfo? = null,
  val networkSnapshot: DeviceNetworkSnapshot = DeviceNetworkSnapshot(
    isConnected = true,
    hasVpnTransport = false,
    transportLabel = "Checking…",
    localIp = "—",
    isMetered = false,
    dnsCount = 0,
  ),
  val preferences: WidgetPreferences = WidgetPreferences(),
  val history: List<IpLocationInfo> = emptyList(),
  val historyFilter: HistoryFilter = HistoryFilter.ALL,
  val errorMessage: String? = null,
)

class ExitPulseViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = ExitPulseRepository.getInstance(application)

  private val isRefreshingFlow = MutableStateFlow(false)
  private val errorFlow = MutableStateFlow<String?>(null)
  private val filterFlow = MutableStateFlow(HistoryFilter.ALL)
  private val networkFlow = MutableStateFlow(repository.inspectDeviceNetwork())

  private val historyStateFlow = combine(
    repository.historyDomainFlow,
    filterFlow,
  ) { items, filter ->
    val filtered = when (filter) {
      HistoryFilter.ALL -> items
      HistoryFilter.VPN_ONLY -> items.filter { it.isVpnDetected }
      HistoryFilter.DIRECT_ONLY -> items.filter { !it.isVpnDetected }
    }
    filtered to filter
  }

  val uiState: StateFlow<ExitPulseUiState> = combine(
    isRefreshingFlow,
    ExitPulseSyncService.isRunning,
    repository.lastIpInfoFlow,
    networkFlow,
    repository.preferencesFlow,
    historyStateFlow,
    errorFlow,
  ) { values ->
    val refreshing = values[0] as Boolean
    val monitorRunning = values[1] as Boolean
    val lastIp = values[2] as IpLocationInfo?
    val network = values[3] as DeviceNetworkSnapshot
    val prefs = values[4] as WidgetPreferences
    @Suppress("UNCHECKED_CAST")
    val historyPair = values[5] as Pair<List<IpLocationInfo>, HistoryFilter>
    val err = values[6] as String?

    ExitPulseUiState(
      isRefreshing = refreshing,
      isMonitorRunning = monitorRunning,
      currentIp = lastIp,
      networkSnapshot = network,
      preferences = prefs,
      history = historyPair.first,
      historyFilter = historyPair.second,
      errorMessage = err,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = ExitPulseUiState(
      isRefreshing = true,
      isMonitorRunning = ExitPulseSyncService.isRunning.value,
      networkSnapshot = repository.inspectDeviceNetwork(),
    ),
  )

  init {
    viewModelScope.launch {
      val prefs = repository.preferencesStore.getPreferencesSnapshot()
      ExitPulseWorkScheduler.schedulePeriodicSync(
        getApplication(),
        prefs.autoRefreshMinutes,
      )
    }
    refreshPulse()
  }

  fun refreshPulse() {
    if (isRefreshingFlow.value) return
    viewModelScope.launch {
      isRefreshingFlow.value = true
      errorFlow.value = null
      networkFlow.value = repository.inspectDeviceNetwork()
      val result = repository.fetchLiveExitPulse(recordInHistory = true)
      result.onFailure { throwable ->
        errorFlow.value = throwable.message ?: "Unable to probe exit node"
      }
      isRefreshingFlow.value = false
      ExitPulseWidgetProvider.syncWidgetsFromApp(getApplication())
    }
  }

  fun toggleAppTheme(currentlyDark: Boolean) {
    viewModelScope.launch {
      repository.setAppThemeMode(if (currentlyDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
    }
  }

  fun toggleInAppMask() {
    viewModelScope.launch {
      val current = uiState.value.preferences.maskIpInApp
      repository.setMaskIpInApp(!current)
    }
  }

  fun setWidgetTheme(style: WidgetThemeStyle) {
    viewModelScope.launch {
      repository.updateWidgetTheme(style)
      ExitPulseWidgetProvider.syncWidgetsFromApp(getApplication())
    }
  }

  fun setMaskIpOnWidget(masked: Boolean) {
    viewModelScope.launch {
      repository.setMaskIpOnWidget(masked)
      ExitPulseWidgetProvider.syncWidgetsFromApp(getApplication())
    }
  }

  fun setShowIspAsn(show: Boolean) {
    viewModelScope.launch {
      repository.setShowIspAsn(show)
      ExitPulseWidgetProvider.syncWidgetsFromApp(getApplication())
    }
  }

  fun setShowCoordinates(show: Boolean) {
    viewModelScope.launch {
      repository.setShowCoordinates(show)
      ExitPulseWidgetProvider.syncWidgetsFromApp(getApplication())
    }
  }

  fun setAutoRefreshMinutes(minutes: Int) {
    viewModelScope.launch {
      repository.setAutoRefreshMinutes(minutes)
      ExitPulseWorkScheduler.schedulePeriodicSync(getApplication(), minutes)
    }
  }

  fun setLiveMonitorIntervalSeconds(seconds: Int) {
    viewModelScope.launch {
      repository.setLiveMonitorIntervalSeconds(seconds)
      ExitPulseSyncService.restartIfRunning(getApplication())
    }
  }

  fun startLiveMonitor(): Boolean = ExitPulseSyncService.start(getApplication())

  fun stopLiveMonitor() {
    ExitPulseSyncService.stop(getApplication())
  }

  fun setCustomGeoIpUrl(url: String) {
    viewModelScope.launch {
      repository.setCustomGeoIpUrl(url)
    }
  }

  fun syncHomeWidgets() {
    ExitPulseWidgetProvider.syncWidgetsFromApp(getApplication())
  }

  fun setHistoryFilter(filter: HistoryFilter) {
    filterFlow.value = filter
  }

  fun deleteHistoryEntry(checkedAtMillis: Long) {
    viewModelScope.launch {
      repository.deleteLogByTimestamp(checkedAtMillis)
    }
  }

  fun clearHistory() {
    viewModelScope.launch {
      repository.clearHistory()
    }
  }
}
