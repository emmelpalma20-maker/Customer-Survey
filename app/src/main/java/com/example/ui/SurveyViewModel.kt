package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SurveyRepository
import com.example.data.SyncOutcome
import com.example.data.local.SurveyEntity
import com.example.model.Branch
import com.example.model.BranchDashboardSummary
import com.example.model.BranchSummaryAggregator
import com.example.model.ReasonCategory
import com.example.model.Shift
import com.example.model.SyncStatus
import com.example.sync.NetworkMonitor
import com.example.util.DateTimeUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DutySession(
    val branch: Branch = Branch.MEDTRUST,
    val transactionDate: String = DateTimeUtils.todayFormatted(),
    val shift: Shift = Shift.MORNING
)

data class SurveyUiState(
    val showLaunchSplash: Boolean = true,
    val showStartupDialog: Boolean = true,
    val isInitialStartup: Boolean = true,
    val session: DutySession = DutySession(),
    val currentRecord: SurveyEntity = SurveyEntity.createEmpty(
        Branch.MEDTRUST,
        DateTimeUtils.todayFormatted(),
        Shift.MORNING
    ),
    val shiftSyncStatusMap: Map<Shift, Boolean> = emptyMap(),
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val unsyncedCount: Int = 0,
    val syncFeedbackMessage: String? = null,
    val activeItemSheetCategory: ReasonCategory? = null,
    val showAdminPasswordDialog: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val showSavedRecordsSheet: Boolean = false,
    val showDashboard: Boolean = false,
    val dashboardBranch: Branch = Branch.MEDTRUST,
    val endpointUrls: Map<Branch, String> = Branch.entries.associateWith { it.defaultEndpointUrl },
    val allSavedRecords: List<SurveyEntity> = emptyList()
) {
    val dashboardSummary: BranchDashboardSummary
        get() = BranchSummaryAggregator.aggregate(dashboardBranch, allSavedRecords)

    val syncStatus: SyncStatus
        get() = when {
            isSyncing -> SyncStatus.SYNCING
            currentRecord.isSynced -> SyncStatus.SYNCED
            !isOnline -> SyncStatus.OFFLINE_SAVED_LOCALLY
            !currentRecord.lastSyncError.isNullOrBlank() -> SyncStatus.ERROR
            else -> SyncStatus.PENDING_SYNC
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SurveyViewModel(
    private val repository: SurveyRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _session = MutableStateFlow(DutySession())
    private val _showLaunchSplash = MutableStateFlow(true)
    private val _showStartupDialog = MutableStateFlow(true)
    private val _isInitialStartup = MutableStateFlow(true)
    private val _isSyncing = MutableStateFlow(false)
    private val _syncFeedbackMessage = MutableStateFlow<String?>(null)
    private val _activeItemSheetCategory = MutableStateFlow<ReasonCategory?>(null)
    private val _showAdminPasswordDialog = MutableStateFlow(false)
    private val _showSettingsDialog = MutableStateFlow(false)
    private val _showSavedRecordsSheet = MutableStateFlow(false)
    private val _showDashboard = MutableStateFlow(false)
    private val _dashboardBranch = MutableStateFlow(Branch.MEDTRUST)
    private val _salesStaffDraft = MutableStateFlow<Pair<String, String>?>(null)
    private val _optimisticRecord = MutableStateFlow<SurveyEntity?>(null)
    private var salesStaffSaveJob: Job? = null

    private val currentRecordFlow: StateFlow<SurveyEntity> = _session
        .flatMapLatest { session ->
            combine(
                repository.observeRecord(session.branch, session.transactionDate, session.shift),
                _optimisticRecord,
                _salesStaffDraft
            ) { entity, optimistic, staffDraft ->
                val persisted = entity ?: SurveyEntity.createEmpty(
                    session.branch,
                    session.transactionDate,
                    session.shift
                )
                val base = if (optimistic != null &&
                    optimistic.id == persisted.id &&
                    optimistic.lastModifiedAt >= persisted.lastModifiedAt
                ) {
                    optimistic
                } else {
                    persisted
                }
                if (staffDraft != null && staffDraft.first == base.id) {
                    val hasDraftChange = staffDraft.second != base.salesStaffOnDuty
                    base.copy(
                        salesStaffOnDuty = staffDraft.second,
                        isSynced = if (hasDraftChange) false else base.isSynced
                    )
                } else {
                    base
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SurveyEntity.createEmpty(
                Branch.MEDTRUST,
                DateTimeUtils.todayFormatted(),
                Shift.MORNING
            )
        )

    private val dayShiftsFlow: StateFlow<Map<Shift, Boolean>> = _session
        .flatMapLatest { session ->
            repository.observeRecordsForBranchAndDate(session.branch, session.transactionDate)
        }
        .combine(MutableStateFlow(Unit)) { records, _ ->
            records.associate { Shift.fromLabel(it.shift) to it.isSynced }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )

    private val startupFlagsFlow = combine(
        _showLaunchSplash,
        _showStartupDialog,
        _isInitialStartup
    ) { showSplash, showStartup, isInitial ->
        Triple(showSplash, showStartup, isInitial)
    }

    private val uiFlagsFlow = combine(
        startupFlagsFlow,
        _isSyncing,
        _syncFeedbackMessage,
        _activeItemSheetCategory
    ) { (showSplash, showStartup, isInitial), syncing, feedback, sheetCategory ->
        UiFlags(showSplash, showStartup, isInitial, syncing, feedback, sheetCategory)
    }

    private val dashboardStateFlow = combine(
        _showDashboard,
        _dashboardBranch
    ) { showDash, dashBranch ->
        showDash to dashBranch
    }

    private val modalFlagsFlow = combine(
        _showAdminPasswordDialog,
        _showSettingsDialog,
        _showSavedRecordsSheet,
        dashboardStateFlow,
        repository.endpointUrlsFlow
    ) { showAdminPwd, showSettings, showHistory, dashState, urls ->
        ModalData(
            showAdminPassword = showAdminPwd,
            showSettings = showSettings,
            showHistory = showHistory,
            showDashboard = dashState.first,
            dashboardBranch = dashState.second,
            urls = urls
        )
    }

    private val recordsMetaFlow = combine(
        repository.allRecordsFlow,
        repository.unsyncedCountFlow
    ) { allRecords, unsyncedCount ->
        allRecords to unsyncedCount
    }

    val uiState: StateFlow<SurveyUiState> = combine(
        _session,
        currentRecordFlow,
        dayShiftsFlow,
        networkMonitor.isOnline,
        combine(uiFlagsFlow, modalFlagsFlow, recordsMetaFlow) { flags, modal, recordsMeta ->
            Triple(flags, modal, recordsMeta)
        }
    ) { session, record, shiftSyncMap, online, combined ->
        val (flags, modal, recordsMeta) = combined
        val (allRecords, unsyncedCount) = recordsMeta

        SurveyUiState(
            showLaunchSplash = flags.showSplash,
            showStartupDialog = flags.showStartup,
            isInitialStartup = flags.isInitial,
            session = session,
            currentRecord = record,
            shiftSyncStatusMap = shiftSyncMap,
            isOnline = online,
            isSyncing = flags.isSyncing,
            unsyncedCount = unsyncedCount,
            syncFeedbackMessage = flags.feedback,
            activeItemSheetCategory = flags.sheetCategory,
            showAdminPasswordDialog = modal.showAdminPassword,
            showSettingsDialog = modal.showSettings,
            showSavedRecordsSheet = modal.showHistory,
            showDashboard = modal.showDashboard,
            dashboardBranch = modal.dashboardBranch,
            endpointUrls = modal.urls,
            allSavedRecords = allRecords
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SurveyUiState()
    )

    private data class UiFlags(
        val showSplash: Boolean,
        val showStartup: Boolean,
        val isInitial: Boolean,
        val isSyncing: Boolean,
        val feedback: String?,
        val sheetCategory: ReasonCategory?
    )

    private data class ModalData(
        val showAdminPassword: Boolean,
        val showSettings: Boolean,
        val showHistory: Boolean,
        val showDashboard: Boolean,
        val dashboardBranch: Branch,
        val urls: Map<Branch, String>
    )

    fun completeLaunchSplash() {
        _showLaunchSplash.value = false
    }

    fun confirmDutySelection(branch: Branch, transactionDate: String) {
        flushSalesStaffDraftAsync()
        val currentShift = _session.value.shift
        _session.value = DutySession(
            branch = branch,
            transactionDate = transactionDate.trim(),
            shift = currentShift
        )
        _showStartupDialog.value = false
        _isInitialStartup.value = false
        viewModelScope.launch {
            repository.ensureRecordExists(branch, transactionDate.trim(), currentShift)
        }
    }

    fun openBranchDateDialog() {
        _showStartupDialog.value = true
    }

    fun dismissBranchDateDialog() {
        if (!_isInitialStartup.value) {
            _showStartupDialog.value = false
        }
    }

    fun selectShift(shift: Shift) {
        val current = _session.value
        if (current.shift == shift) return
        flushSalesStaffDraftAsync()
        _session.value = current.copy(shift = shift)
        viewModelScope.launch {
            repository.ensureRecordExists(current.branch, current.transactionDate, shift)
        }
    }

    fun jumpToSavedRecord(record: SurveyEntity) {
        flushSalesStaffDraftAsync()
        val branch = Branch.fromDisplayName(record.branch)
        val shift = Shift.fromLabel(record.shift)
        _session.value = DutySession(
            branch = branch,
            transactionDate = record.transactionDate,
            shift = shift
        )
        _showSavedRecordsSheet.value = false
        _showStartupDialog.value = false
        _isInitialStartup.value = false
    }

    fun deleteSavedRecord(record: SurveyEntity) {
        if (_salesStaffDraft.value?.first == record.id) {
            salesStaffSaveJob?.cancel()
            _salesStaffDraft.value = null
        }
        if (_optimisticRecord.value?.id == record.id) {
            _optimisticRecord.value = null
        }
        viewModelScope.launch {
            repository.deleteRecord(record.id)
            _syncFeedbackMessage.value = "Deleted ${record.branch} (${record.shift} • ${record.transactionDate})."
        }
    }

    fun updateSalesStaff(name: String) {
        val base = currentRecordFlow.value
        _salesStaffDraft.value = base.id to name
        salesStaffSaveJob?.cancel()
        salesStaffSaveJob = viewModelScope.launch {
            delay(350L)
            val latest = currentRecordFlow.value
            if (latest.id == base.id) {
                repository.saveLocally(
                    record = latest.copy(salesStaffOnDuty = name),
                    scheduleAutoSync = false
                )
            }
        }
    }

    fun updateOpeningTime(time: String) {
        mutateCurrentRecord(scheduleAutoSync = false) { it.copy(openingTime = time) }
    }

    fun updateClosingTime(time: String) {
        mutateCurrentRecord(scheduleAutoSync = false) { it.copy(closingTime = time) }
    }

    fun setAutoComputePumasok(enabled: Boolean) {
        mutateCurrentRecord(scheduleAutoSync = false) { record ->
            val updatedPumasok = if (enabled) record.bumili + record.hindiBumili else record.pumasok
            record.copy(
                autoComputePumasok = enabled,
                pumasok = updatedPumasok
            )
        }
    }

    fun updatePumasok(newValue: Int) {
        val safeValue = newValue.coerceAtLeast(0)
        mutateCurrentRecord(scheduleAutoSync = false) { record ->
            record.copy(
                pumasok = safeValue,
                autoComputePumasok = false
            )
        }
    }

    fun updateBumili(newValue: Int) {
        val safeValue = newValue.coerceAtLeast(0)
        mutateCurrentRecord(scheduleAutoSync = false) { record ->
            val updatedPumasok = if (record.autoComputePumasok) {
                safeValue + record.hindiBumili
            } else {
                record.pumasok
            }
            record.copy(
                bumili = safeValue,
                pumasok = updatedPumasok
            )
        }
    }

    fun updateHindiBumili(newValue: Int) {
        val safeValue = newValue.coerceAtLeast(0)
        mutateCurrentRecord(scheduleAutoSync = false) { record ->
            val updatedPumasok = if (record.autoComputePumasok) {
                record.bumili + safeValue
            } else {
                record.pumasok
            }
            record.copy(
                hindiBumili = safeValue,
                pumasok = updatedPumasok
            )
        }
    }

    fun updateReasonQty(category: ReasonCategory, newValue: Int) {
        val safeValue = newValue.coerceAtLeast(0)
        mutateCurrentRecord { record ->
            when (category) {
                ReasonCategory.OUT_OF_STOCK -> record.copy(outOfStockQty = safeValue)
                ReasonCategory.PRICE_ISSUES -> record.copy(priceIssuesQty = safeValue)
                ReasonCategory.NO_MONEY -> record.copy(noMoneyQty = safeValue)
                ReasonCategory.CANVASS -> record.copy(canvassQty = safeValue)
            }
        }
    }

    fun addItemizedEntry(category: ReasonCategory, text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        mutateCurrentRecord { record ->
            val existing = record.itemsFor(category)
            if (existing.size >= SurveyEntity.MAX_ITEMIZED_ENTRIES) return@mutateCurrentRecord record
            val updatedList = existing + cleaned
            when (category) {
                ReasonCategory.OUT_OF_STOCK -> record.copy(
                    outOfStockItems = updatedList,
                    outOfStockQty = maxOf(record.outOfStockQty, updatedList.size)
                )
                ReasonCategory.PRICE_ISSUES -> record.copy(
                    priceIssuesItems = updatedList,
                    priceIssuesQty = maxOf(record.priceIssuesQty, updatedList.size)
                )
                ReasonCategory.NO_MONEY -> record.copy(
                    noMoneyItems = updatedList,
                    noMoneyQty = maxOf(record.noMoneyQty, updatedList.size)
                )
                ReasonCategory.CANVASS -> record.copy(
                    canvassItems = updatedList,
                    canvassQty = maxOf(record.canvassQty, updatedList.size)
                )
            }
        }
    }

    fun removeItemizedEntry(category: ReasonCategory, index: Int) {
        mutateCurrentRecord { record ->
            val existing = record.itemsFor(category)
            if (index !in existing.indices) return@mutateCurrentRecord record
            val updatedList = existing.toMutableList().apply { removeAt(index) }
            when (category) {
                ReasonCategory.OUT_OF_STOCK -> record.copy(outOfStockItems = updatedList)
                ReasonCategory.PRICE_ISSUES -> record.copy(priceIssuesItems = updatedList)
                ReasonCategory.NO_MONEY -> record.copy(noMoneyItems = updatedList)
                ReasonCategory.CANVASS -> record.copy(canvassItems = updatedList)
            }
        }
    }

    fun openItemSheet(category: ReasonCategory) {
        _activeItemSheetCategory.value = category
    }

    fun closeItemSheet() {
        _activeItemSheetCategory.value = null
    }

    fun openSettingsDialog() {
        _showAdminPasswordDialog.value = true
    }

    fun closeAdminPasswordDialog() {
        _showAdminPasswordDialog.value = false
    }

    fun verifyAdminPassword(input: String): Boolean {
        return if (input == ADMIN_SETTINGS_PASSWORD) {
            _showAdminPasswordDialog.value = false
            _showSettingsDialog.value = true
            true
        } else {
            false
        }
    }

    fun closeSettingsDialog() {
        _showSettingsDialog.value = false
    }

    fun openSavedRecordsSheet() {
        _showSavedRecordsSheet.value = true
    }

    fun closeSavedRecordsSheet() {
        _showSavedRecordsSheet.value = false
    }

    fun openDashboard() {
        flushSalesStaffDraftAsync()
        _dashboardBranch.value = _session.value.branch
        _showDashboard.value = true
    }

    fun closeDashboard() {
        _showDashboard.value = false
    }

    fun selectDashboardBranch(branch: Branch) {
        _dashboardBranch.value = branch
    }

    fun openDayFromDashboard(branch: Branch, transactionDate: String) {
        val currentShift = _session.value.shift
        _session.value = DutySession(
            branch = branch,
            transactionDate = transactionDate,
            shift = currentShift
        )
        _showDashboard.value = false
        _showStartupDialog.value = false
        _isInitialStartup.value = false
        viewModelScope.launch {
            repository.ensureRecordExists(branch, transactionDate, currentShift)
        }
    }

    fun saveEndpointOverrides(overrides: Map<Branch, String>) {
        viewModelScope.launch {
            repository.saveEndpointOverrides(overrides)
            _showSettingsDialog.value = false
            _syncFeedbackMessage.value = "Branch Web App URLs updated."
        }
    }

    fun resetEndpointDefaults() {
        viewModelScope.launch {
            repository.resetEndpointDefaults()
            _syncFeedbackMessage.value = "Restored default branch Web App URLs."
        }
    }

    fun syncCurrentRecordNow() {
        if (_isSyncing.value) return
        salesStaffSaveJob?.cancel()
        val record = currentRecordFlow.value
        viewModelScope.launch {
            if (!networkMonitor.checkCurrentConnectivity()) {
                repository.saveLocally(record, scheduleAutoSync = true)
                clearDraftIfUnchanged(record.id, record.salesStaffOnDuty)
                _syncFeedbackMessage.value = "Offline — saved locally. Auto-sync queued when online."
                return@launch
            }
            _isSyncing.value = true
            repository.saveLocally(record, scheduleAutoSync = false)
            clearDraftIfUnchanged(record.id, record.salesStaffOnDuty)
            when (val outcome = repository.syncSingleRecord(record.id)) {
                is SyncOutcome.Success -> {
                    _syncFeedbackMessage.value = outcome.message
                }
                is SyncOutcome.Failure -> {
                    _syncFeedbackMessage.value = outcome.errorMessage
                    if (outcome.isRetryable) {
                        repository.enqueueBackgroundSync(record.id)
                    }
                }
            }
            _isSyncing.value = false
        }
    }

    fun syncAllPendingNow() {
        if (_isSyncing.value) return
        salesStaffSaveJob?.cancel()
        val currentRecord = currentRecordFlow.value
        val hadPendingDraft = _salesStaffDraft.value != null
        viewModelScope.launch {
            if (hadPendingDraft) {
                repository.saveLocally(currentRecord, scheduleAutoSync = false)
                clearDraftIfUnchanged(currentRecord.id, currentRecord.salesStaffOnDuty)
            }
            if (!networkMonitor.checkCurrentConnectivity()) {
                repository.enqueueBackgroundSync()
                _syncFeedbackMessage.value = "Offline — background sync scheduled automatically."
                return@launch
            }
            _isSyncing.value = true
            when (val outcome = repository.syncAllUnsynced()) {
                is SyncOutcome.Success -> _syncFeedbackMessage.value = outcome.message
                is SyncOutcome.Failure -> {
                    _syncFeedbackMessage.value = outcome.errorMessage
                    if (outcome.isRetryable) {
                        repository.enqueueBackgroundSync()
                    }
                }
            }
            _isSyncing.value = false
        }
    }

    fun clearFeedbackMessage() {
        _syncFeedbackMessage.value = null
    }

    private fun clearDraftIfUnchanged(recordId: String, savedText: String) {
        val current = _salesStaffDraft.value
        if (current != null && current.first == recordId && current.second == savedText) {
            _salesStaffDraft.value = null
        }
    }

    private fun flushSalesStaffDraftAsync() {
        val pending = _salesStaffDraft.value ?: return
        val record = currentRecordFlow.value
        salesStaffSaveJob?.cancel()
        _salesStaffDraft.value = null
        if (record.id == pending.first) {
            viewModelScope.launch {
                repository.saveLocally(
                    record = record.copy(salesStaffOnDuty = pending.second),
                    scheduleAutoSync = false
                )
            }
        }
    }

    private fun mutateCurrentRecord(
        scheduleAutoSync: Boolean = true,
        transform: (SurveyEntity) -> SurveyEntity
    ) {
        salesStaffSaveJob?.cancel()
        val base = currentRecordFlow.value
        val now = System.currentTimeMillis()
        val updated = transform(base).copy(
            isSynced = false,
            lastModifiedAt = now,
            lastSyncError = null
        )
        _optimisticRecord.value = updated
        viewModelScope.launch {
            repository.saveLocally(updated, scheduleAutoSync = scheduleAutoSync)
            clearDraftIfUnchanged(updated.id, updated.salesStaffOnDuty)
            if (_optimisticRecord.value?.lastModifiedAt == now) {
                _optimisticRecord.value = null
            }
        }
    }

    class Factory(
        private val repository: SurveyRepository,
        private val networkMonitor: NetworkMonitor
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SurveyViewModel(repository, networkMonitor) as T
        }
    }

    companion object {
        private const val ADMIN_SETTINGS_PASSWORD = "admin01"
    }
}
