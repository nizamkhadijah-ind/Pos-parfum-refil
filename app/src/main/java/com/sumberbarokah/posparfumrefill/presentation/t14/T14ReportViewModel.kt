package com.sumberbarokah.posparfumrefill.presentation.t14

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportPeriodBoundary
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportQuery
import com.sumberbarokah.posparfumrefill.domain.report.ReportPeriodPreset
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportQuery
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

class T14ReportViewModel(
    private val deps: T14Dependencies,
    private val session: SessionContext,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : ViewModel() {

    private val _uiState: MutableStateFlow<T14ReportUiState>
    val uiState: StateFlow<T14ReportUiState>

    init {
        val now = deps.clockProvider.nowEpochMillis()
        val (startMillis, endMillis) = BasicReportPeriodBoundary.resolvePresetRange(
            preset = ReportPeriodPreset.THIS_MONTH,
            nowEpochMillis = now,
            zoneId = zoneId
        )
        val (startIso, endIso) = BasicReportPeriodBoundary.formatIsoDates(startMillis, endMillis, zoneId)
        _uiState = MutableStateFlow(
            T14ReportUiState(
                session = session,
                selectedPreset = ReportPeriodPreset.THIS_MONTH,
                customStartDateIso = startIso,
                customEndDateIso = endIso,
                appliedStartEpochMillis = startMillis,
                appliedEndEpochMillis = endMillis,
                zoneId = zoneId.id
            )
        )
        uiState = _uiState.asStateFlow()
        loadReport()
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun selectTab(tab: ReportTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectExpiryThreshold(days: Int) {
        val clamped = days.coerceIn(1, 365)
        if (_uiState.value.expiryWarningDays == clamped) return
        _uiState.update { it.copy(expiryWarningDays = clamped) }
        loadReport()
    }

    fun selectReorderThreshold(days: Int) {
        val clamped = days.coerceIn(1, 180)
        if (_uiState.value.reorderCoverDays == clamped) return
        _uiState.update { it.copy(reorderCoverDays = clamped) }
        loadReport()
    }

    fun selectPreset(preset: ReportPeriodPreset) {
        if (preset == ReportPeriodPreset.CUSTOM) {
            _uiState.update { state ->
                val (startIso, endIso) = if (state.customStartDateIso.isBlank() || state.customEndDateIso.isBlank()) {
                    BasicReportPeriodBoundary.formatIsoDates(
                        state.appliedStartEpochMillis,
                        state.appliedEndEpochMillis,
                        zoneId
                    )
                } else {
                    state.customStartDateIso to state.customEndDateIso
                }
                state.copy(
                    selectedPreset = ReportPeriodPreset.CUSTOM,
                    customStartDateIso = startIso,
                    customEndDateIso = endIso,
                    banner = null
                )
            }
            return
        }

        val now = deps.clockProvider.nowEpochMillis()
        val (startMillis, endMillis) = BasicReportPeriodBoundary.resolvePresetRange(
            preset = preset,
            nowEpochMillis = now,
            zoneId = zoneId
        )
        val (startIso, endIso) = BasicReportPeriodBoundary.formatIsoDates(startMillis, endMillis, zoneId)
        _uiState.update {
            it.copy(
                selectedPreset = preset,
                customStartDateIso = startIso,
                customEndDateIso = endIso,
                appliedStartEpochMillis = startMillis,
                appliedEndEpochMillis = endMillis,
                banner = null
            )
        }
        loadReport()
    }

    fun updateCustomDates(startDateIso: String, endDateIso: String) {
        _uiState.update {
            it.copy(
                customStartDateIso = startDateIso,
                customEndDateIso = endDateIso,
                banner = null
            )
        }
    }

    fun applyCustomRange() {
        val current = _uiState.value
        val parsed = BasicReportPeriodBoundary.parseCustomDateRange(
            startDateIso = current.customStartDateIso,
            endDateIso = current.customEndDateIso,
            zoneId = zoneId
        )
        when (parsed) {
            is DomainResult.Failure -> {
                _uiState.update {
                    it.copy(banner = T14ReportBanner(parsed.safeMessage, MessageSeverity.WARNING))
                }
            }
            is DomainResult.Success -> {
                val (startMillis, endMillis) = parsed.data
                _uiState.update {
                    it.copy(
                        selectedPreset = ReportPeriodPreset.CUSTOM,
                        appliedStartEpochMillis = startMillis,
                        appliedEndEpochMillis = endMillis,
                        banner = null
                    )
                }
                loadReport()
            }
        }
    }

    fun loadReport() {
        val snapshot = _uiState.value
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val advancedUseCase = deps.getAdvancedReportUseCase
            if (advancedUseCase != null) {
                val res = withContext(ioDispatcher) {
                    advancedUseCase.execute(
                        session = session,
                        query = AdvancedReportQuery(
                            startEpochMillis = snapshot.appliedStartEpochMillis,
                            endEpochMillis = snapshot.appliedEndEpochMillis,
                            zoneId = snapshot.zoneId,
                            preset = snapshot.selectedPreset,
                            expiryWarningDays = snapshot.expiryWarningDays,
                            reorderCoverDays = snapshot.reorderCoverDays
                        )
                    )
                }
                when (res) {
                    is DomainResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                report = res.data.financial,
                                advancedReport = res.data,
                                banner = null
                            )
                        }
                    }
                    is DomainResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                report = null,
                                advancedReport = null,
                                banner = T14ReportBanner(res.safeMessage, MessageSeverity.ERROR)
                            )
                        }
                    }
                }
            } else {
                val res = withContext(ioDispatcher) {
                    deps.getBasicFinancialReportUseCase.execute(
                        session = session,
                        query = BasicReportQuery(
                            startEpochMillis = snapshot.appliedStartEpochMillis,
                            endEpochMillis = snapshot.appliedEndEpochMillis,
                            zoneId = snapshot.zoneId,
                            preset = snapshot.selectedPreset
                        )
                    )
                }
                when (res) {
                    is DomainResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                report = res.data,
                                advancedReport = null,
                                banner = null
                            )
                        }
                    }
                    is DomainResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                report = null,
                                advancedReport = null,
                                banner = T14ReportBanner(res.safeMessage, MessageSeverity.ERROR)
                            )
                        }
                    }
                }
            }
        }
    }

    class Factory(
        private val deps: T14Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return T14ReportViewModel(deps = deps, session = session) as T
        }
    }
}
