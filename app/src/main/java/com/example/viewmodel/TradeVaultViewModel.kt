package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TradeVaultRepository
import com.example.data.findFirestoreException
import com.example.model.AnalyticsEngine
import com.example.model.AnalyticsSnapshot
import com.example.model.BreakdownSortOption
import com.example.model.Currency
import com.example.model.CustomTag
import com.example.model.CustomTagKind
import com.example.model.DateRangePreset
import com.example.model.Market
import com.example.model.Outcome
import com.example.model.TimeRange
import com.example.model.Trade
import com.example.model.TradeSortOption
import com.example.model.TradingPresets
import com.example.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class JournalFilters(
    val searchQuery: String = "",
    val selectedMarket: Market? = null,
    val selectedOutcome: Outcome? = null,
    val selectedPsychology: String? = null,
    val selectedSetup: String? = null,
    val sortOption: TradeSortOption = TradeSortOption.NEWEST,
    val groupViewEnabled: Boolean = false,
)

class TradeVaultViewModel(
    private val repository: TradeVaultRepository,
    val currentUserId: String,
    private val userDisplayName: String?,
) : ViewModel() {

    private val _timeRange = MutableStateFlow(TimeRange.fromPreset(DateRangePreset.DAYS_30))
    val timeRange: StateFlow<TimeRange> = _timeRange.asStateFlow()

    private val _filters = MutableStateFlow(JournalFilters())
    val filters: StateFlow<JournalFilters> = _filters.asStateFlow()

    private val _breakdownSort = MutableStateFlow(BreakdownSortOption.WIN_RATE)
    val breakdownSort: StateFlow<BreakdownSortOption> = _breakdownSort.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfile(currentUserId, userDisplayName)
                .onFailure { Log.w(TAG, "Profile bootstrap failed: ${it.message}") }
        }
    }

    val profileState: StateFlow<UserProfile> = repository.observeProfile(currentUserId)
        .map { it ?: UserProfile(userId = currentUserId, displayName = userDisplayName ?: "Trader") }
        .catch { error ->
            val fsError = error.findFirestoreException()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", fsError ?: error)
            emit(UserProfile(userId = currentUserId, displayName = userDisplayName ?: "Trader"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UserProfile(userId = currentUserId, displayName = userDisplayName ?: "Trader"),
        )

    val tradesState: StateFlow<UiState<List<Trade>>> = repository.observeTrades(currentUserId)
        .map<List<Trade>, UiState<List<Trade>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = error.findFirestoreException()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing trades", root)
            emit(UiState.Error(root.message ?: "Unable to sync trades from cloud."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val customTagsState: StateFlow<List<CustomTag>> = repository.observeCustomTags(currentUserId)
        .catch { error ->
            val fsError = error.findFirestoreException()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing custom tags", fsError ?: error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList(),
        )

    val allSetupOptions: StateFlow<List<String>> = customTagsState
        .map { tags ->
            val custom = tags.filter { it.kindEnum == CustomTagKind.SETUP }.map { it.label }
            (TradingPresets.defaultSetups + custom).distinct()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = TradingPresets.defaultSetups,
        )

    val allPsychologyOptions: StateFlow<List<String>> = customTagsState
        .map { tags ->
            val custom = tags.filter { it.kindEnum == CustomTagKind.PSYCHOLOGY }.map { it.label }
            (TradingPresets.defaultPsychologies + custom).distinct()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = TradingPresets.defaultPsychologies,
        )

    val rangeTrades: StateFlow<List<Trade>> = combine(tradesState, timeRange) { state, range ->
        val list = (state as? UiState.Success)?.data ?: emptyList()
        AnalyticsEngine.filterByTimeRange(list, range)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList(),
    )

    val analyticsSnapshot: StateFlow<AnalyticsSnapshot> = combine(
        rangeTrades,
        profileState,
    ) { trades, profile ->
        AnalyticsEngine.compute(trades, profile.startingBalance)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = AnalyticsSnapshot(),
    )

    val filteredJournalTrades: StateFlow<List<Trade>> = combine(
        rangeTrades,
        filters,
        analyticsSnapshot,
    ) { trades, f, analytics ->
        val query = f.searchQuery.trim().lowercase()
        val filtered = trades.filter { trade ->
            val matchesMarket = f.selectedMarket == null || trade.marketEnum == f.selectedMarket
            val matchesOutcome = f.selectedOutcome == null || trade.outcomeEnum == f.selectedOutcome
            val matchesPsych = f.selectedPsychology == null || trade.psychology.equals(f.selectedPsychology, ignoreCase = true)
            val matchesSetup = f.selectedSetup == null || trade.setup.equals(f.selectedSetup, ignoreCase = true)
            val matchesQuery = query.isEmpty() ||
                trade.symbol.lowercase().contains(query) ||
                trade.setup.lowercase().contains(query) ||
                trade.psychology.lowercase().contains(query) ||
                trade.notes.orEmpty().lowercase().contains(query)
            matchesMarket && matchesOutcome && matchesPsych && matchesSetup && matchesQuery
        }

        when (f.sortOption) {
            TradeSortOption.NEWEST -> filtered.sortedByDescending { it.tradeDateMillis }
            TradeSortOption.PROFIT_HIGH -> filtered.sortedByDescending { it.netPnl }
            TradeSortOption.PROFIT_LOW -> filtered.sortedBy { it.netPnl }
            TradeSortOption.SETUP_WIN_RATE -> filtered.sortedWith(
                compareByDescending<Trade> { analytics.setupWinRateMap[it.setup] ?: 0.0 }
                    .thenByDescending { it.netPnl }
            )
            TradeSortOption.PSYCH_WIN_RATE -> filtered.sortedWith(
                compareByDescending<Trade> { analytics.psychologyWinRateMap[it.psychology] ?: 0.0 }
                    .thenByDescending { it.netPnl }
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList(),
    )

    fun selectPresetRange(preset: DateRangePreset) {
        _timeRange.value = TimeRange.fromPreset(preset)
    }

    fun setCustomRange(startMillis: Long, endMillis: Long) {
        val safeEnd = if (endMillis < startMillis) startMillis + 3_600_000L else endMillis
        _timeRange.value = TimeRange(
            preset = DateRangePreset.CUSTOM,
            startMillis = startMillis,
            endMillis = safeEnd,
        )
    }

    fun updateSearch(query: String) {
        _filters.value = _filters.value.copy(searchQuery = query)
    }

    fun selectMarketFilter(market: Market?) {
        _filters.value = _filters.value.copy(selectedMarket = market)
    }

    fun selectOutcomeFilter(outcome: Outcome?) {
        _filters.value = _filters.value.copy(selectedOutcome = outcome)
    }

    fun selectPsychologyFilter(psychology: String?) {
        _filters.value = _filters.value.copy(selectedPsychology = psychology)
    }

    fun selectSetupFilter(setup: String?) {
        _filters.value = _filters.value.copy(selectedSetup = setup)
    }

    fun selectSortOption(option: TradeSortOption) {
        _filters.value = _filters.value.copy(sortOption = option)
    }

    fun toggleGroupView() {
        _filters.value = _filters.value.copy(groupViewEnabled = !_filters.value.groupViewEnabled)
    }

    fun clearFilters() {
        _filters.value = JournalFilters(sortOption = _filters.value.sortOption)
    }

    fun selectBreakdownSort(sort: BreakdownSortOption) {
        _breakdownSort.value = sort
    }

    fun saveTrade(trade: Trade, existingId: String? = null, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addTrade(currentUserId, trade).map { Unit }
            } else {
                repository.updateTrade(currentUserId, existingId, trade)
            }
            _isSaving.value = false
            result.onSuccess {
                _toastEvents.tryEmit(if (existingId.isNullOrBlank()) "Trade logged & synced" else "Trade updated")
                onComplete()
            }.onFailure { err ->
                _toastEvents.tryEmit(err.message ?: "Failed to save trade")
            }
        }
    }

    fun deleteTrade(tradeId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteTrade(currentUserId, tradeId)
            _isSaving.value = false
            result.onSuccess {
                _toastEvents.tryEmit("Trade deleted")
                onComplete()
            }.onFailure { err ->
                _toastEvents.tryEmit(err.message ?: "Failed to delete trade")
            }
        }
    }

    fun importTrades(trades: List<Trade>, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addTradesBatch(currentUserId, trades)
            _isSaving.value = false
            result.onSuccess { count ->
                _toastEvents.tryEmit("Imported $count trade${if (count == 1) "" else "s"} to cloud")
                onComplete()
            }.onFailure { err ->
                _toastEvents.tryEmit(err.message ?: "Failed to import trades")
            }
        }
    }

    fun addCustomTag(kind: CustomTagKind, label: String) {
        val clean = label.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.addCustomTag(currentUserId, kind, clean)
                .onSuccess {
                    _toastEvents.tryEmit("Added ${kind.name.lowercase()} \"$clean\"")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.message ?: "Could not add tag")
                }
        }
    }

    fun deleteCustomTag(tagId: String) {
        viewModelScope.launch {
            repository.deleteCustomTag(currentUserId, tagId)
                .onFailure { err ->
                    _toastEvents.tryEmit(err.message ?: "Could not remove tag")
                }
        }
    }

    fun updateProfile(
        displayName: String,
        defaultCurrency: Currency,
        startingBalance: Double,
    ) {
        viewModelScope.launch {
            repository.updateProfile(currentUserId, displayName, defaultCurrency, startingBalance)
                .onSuccess { _toastEvents.tryEmit("Account preferences synced") }
                .onFailure { err -> _toastEvents.tryEmit(err.message ?: "Could not update profile") }
        }
    }

    fun emitMessage(msg: String) {
        _toastEvents.tryEmit(msg)
    }

    private companion object {
        const val TAG = "TradeVaultVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
