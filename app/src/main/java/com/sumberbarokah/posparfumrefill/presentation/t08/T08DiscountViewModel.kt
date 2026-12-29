package com.sumberbarokah.posparfumrefill.presentation.t08

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchFilter
import com.sumberbarokah.posparfumrefill.domain.discount.CreateDiscountPolicyInput
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountCartLineInput
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountPolicyRecord
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountTargetScope
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.discount.UpdateDiscountPolicyInput
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel modul Diskon Dasar OWNER (T08).
 *
 * Seluruh pembatasan hak akses OWNER dan anti-stacking tetap ditegakkan di domain layer.
 */
class T08DiscountViewModel(
    private val deps: T08Dependencies,
    private val session: SessionContext,
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : ViewModel() {

    private val _uiState = MutableStateFlow(T08UiState(session = session))
    val uiState: StateFlow<T08UiState> = _uiState.asStateFlow()

    private var lastCartLines: List<DiscountCartLineInput> = emptyList()
    private var loadJob: Job? = null

    init {
        if (session.role == com.sumberbarokah.posparfumrefill.domain.model.UserRole.OWNER) {
            loadOwnerData()
        }
    }

    fun loadOwnerData() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.policies.isEmpty()) }
            val policiesRes = deps.listDiscountPoliciesUseCase.execute(session)
            val catalogRes = deps.searchCatalogUseCase.execute(
                session = session,
                filter = CatalogSearchFilter(includeInactive = false, limit = 100)
            )

            val productOptions = when (catalogRes) {
                is DomainResult.Success -> catalogRes.data.map { item ->
                    DiscountTargetProductOption(
                        productId = item.productId,
                        name = item.localDisplayName?.takeIf { it.isNotBlank() } ?: item.productName,
                        categoryLabel = item.productType.name
                    )
                }
                is DomainResult.Failure -> _uiState.value.targetProductOptions
            }

            when (policiesRes) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            policies = policiesRes.data,
                            targetProductOptions = productOptions
                        )
                    }
                    if (lastCartLines.isNotEmpty()) {
                        evaluateForCart(lastCartLines)
                    }
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            targetProductOptions = productOptions,
                            banner = T08Banner(policiesRes.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            }
        }
    }

    fun evaluateForCart(cartLines: List<DiscountCartLineInput>) {
        lastCartLines = cartLines
        viewModelScope.launch {
            if (cartLines.isEmpty()) {
                _uiState.update {
                    it.copy(
                        eligibleEvaluations = emptyList(),
                        selectedPolicyId = null,
                        appliedEvaluation = null,
                        cartValidationError = null
                    )
                }
                return@launch
            }

            val eligibleRes = deps.calculateApplicableDiscountUseCase.listEligiblePolicies(
                session = session,
                cartLines = cartLines
            )
            when (eligibleRes) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            eligibleEvaluations = emptyList(),
                            appliedEvaluation = null,
                            cartValidationError = eligibleRes.safeMessage
                        )
                    }
                }
                is DomainResult.Success -> {
                    val currentSelectedId = _uiState.value.selectedPolicyId
                    if (currentSelectedId == null) {
                        _uiState.update {
                            it.copy(
                                eligibleEvaluations = eligibleRes.data,
                                appliedEvaluation = null,
                                cartValidationError = null
                            )
                        }
                    } else {
                        val revalidation = deps.calculateApplicableDiscountUseCase
                            .validateAndCalculateSelectedDiscount(
                                session = session,
                                selectedPolicyIds = listOf(currentSelectedId),
                                cartLines = cartLines
                            )
                        when (revalidation) {
                            is DomainResult.Success -> _uiState.update {
                                it.copy(
                                    eligibleEvaluations = eligibleRes.data,
                                    selectedPolicyId = revalidation.data?.policy?.id,
                                    appliedEvaluation = revalidation.data,
                                    cartValidationError = null
                                )
                            }
                            is DomainResult.Failure -> _uiState.update {
                                it.copy(
                                    eligibleEvaluations = eligibleRes.data,
                                    selectedPolicyId = null,
                                    appliedEvaluation = null,
                                    cartValidationError = "Diskon sebelumnya dibatalkan: ${revalidation.safeMessage}"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Pilihan tunggal oleh KASIR (atau null untuk tanpa diskon).
     * Divalidasi ulang ke domain layer agar policy tidak eligible/nonaktif tidak bisa dipakai.
     */
    fun selectPolicyForCart(policyId: String?, cartLines: List<DiscountCartLineInput> = lastCartLines) {
        lastCartLines = cartLines
        viewModelScope.launch {
            if (policyId.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        selectedPolicyId = null,
                        appliedEvaluation = null,
                        cartValidationError = null
                    )
                }
                return@launch
            }
            when (
                val res = deps.calculateApplicableDiscountUseCase.validateAndCalculateSelectedDiscount(
                    session = session,
                    selectedPolicyIds = listOf(policyId),
                    cartLines = cartLines
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            selectedPolicyId = res.data?.policy?.id,
                            appliedEvaluation = res.data,
                            cartValidationError = null
                        )
                    }
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            selectedPolicyId = null,
                            appliedEvaluation = null,
                            cartValidationError = res.safeMessage
                        )
                    }
                    evaluateForCart(cartLines)
                }
            }
        }
    }

    fun openCreateForm() {
        val today = Instant.ofEpochMilli(deps.clockProvider.nowEpochMillis())
            .atZone(zoneId)
            .toLocalDate()
        _uiState.update {
            it.copy(
                showForm = true,
                form = DiscountPolicyFormState(
                    startDateRaw = today.format(DATE_FORMATTER),
                    endDateRaw = "",
                    hasNoEndDate = true
                )
            )
        }
    }

    fun openEditForm(policy: DiscountPolicyRecord) {
        val startDate = Instant.ofEpochMilli(policy.startsAtEpochMillis)
            .atZone(zoneId)
            .toLocalDate()
        val endDate = policy.endsAtEpochMillis?.let {
            Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate()
        }
        _uiState.update {
            it.copy(
                showForm = true,
                form = DiscountPolicyFormState(
                    editingPolicyId = policy.id,
                    name = policy.name,
                    discountType = policy.discountType,
                    valueRaw = policy.value.toString(),
                    scope = policy.conditions.scope,
                    selectedProductIds = policy.conditions.targetProductIds,
                    startDateRaw = startDate.format(DATE_FORMATTER),
                    endDateRaw = endDate?.format(DATE_FORMATTER).orEmpty(),
                    hasNoEndDate = endDate == null,
                    isActive = policy.isActive
                )
            )
        }
    }

    fun closeForm() {
        _uiState.update { it.copy(showForm = false, form = DiscountPolicyFormState()) }
    }

    fun updateForm(transform: (DiscountPolicyFormState) -> DiscountPolicyFormState) {
        _uiState.update { it.copy(form = transform(it.form)) }
    }

    fun toggleTargetProduct(productId: ProductId) {
        _uiState.update { state ->
            val current = state.form.selectedProductIds
            val next = if (productId in current) current - productId else current + productId
            state.copy(
                form = state.form.copy(
                    selectedProductIds = next,
                    fieldErrors = state.form.fieldErrors - "target_product_ids"
                )
            )
        }
    }

    fun setHasNoEndDate(noEndDate: Boolean) {
        _uiState.update { state ->
            if (noEndDate) {
                state.copy(
                    form = state.form.copy(
                        hasNoEndDate = true,
                        endDateRaw = "",
                        fieldErrors = state.form.fieldErrors - "ends_at"
                    )
                )
            } else {
                val baseDate = parseLocalDateOrNull(state.form.startDateRaw)
                    ?: Instant.ofEpochMilli(deps.clockProvider.nowEpochMillis()).atZone(zoneId).toLocalDate()
                val nextEndDateRaw = state.form.endDateRaw.takeIf { it.isNotBlank() }
                    ?: baseDate.plusDays(7L).format(DATE_FORMATTER)
                state.copy(
                    form = state.form.copy(
                        hasNoEndDate = false,
                        startDateRaw = baseDate.format(DATE_FORMATTER),
                        endDateRaw = nextEndDateRaw,
                        fieldErrors = state.form.fieldErrors - "starts_at" - "ends_at"
                    )
                )
            }
        }
    }

    fun applyEndDatePresetDays(daysFromStart: Long?) {
        _uiState.update { state ->
            if (daysFromStart == null) {
                state.copy(
                    form = state.form.copy(
                        hasNoEndDate = true,
                        endDateRaw = "",
                        fieldErrors = state.form.fieldErrors - "ends_at"
                    )
                )
            } else {
                val baseDate = parseLocalDateOrNull(state.form.startDateRaw)
                    ?: Instant.ofEpochMilli(deps.clockProvider.nowEpochMillis()).atZone(zoneId).toLocalDate()
                val endDate = baseDate.plusDays(daysFromStart)
                state.copy(
                    form = state.form.copy(
                        hasNoEndDate = false,
                        startDateRaw = baseDate.format(DATE_FORMATTER),
                        endDateRaw = endDate.format(DATE_FORMATTER),
                        fieldErrors = state.form.fieldErrors - "starts_at" - "ends_at"
                    )
                )
            }
        }
    }

    fun submitForm() {
        val form = _uiState.value.form
        val errors = mutableMapOf<String, String>()

        val cleanName = form.name.trim()
        if (cleanName.isEmpty()) errors["name"] = "Nama aturan diskon wajib diisi."

        val value = form.valueRaw.trim().toLongOrNull()
        when {
            value == null || value <= 0L -> errors["value"] = "Nilai diskon wajib angka bulat positif."
            form.discountType == DiscountType.PERCENTAGE && value > 100L ->
                errors["value"] = "Persentase diskon harus 1 sampai 100."
        }
        if (form.scope == DiscountTargetScope.SELECTED_PRODUCTS && form.selectedProductIds.isEmpty()) {
            errors["target_product_ids"] = "Pilih minimal satu produk sasaran."
        }

        val startDate = parseLocalDateOrNull(form.startDateRaw)
        if (startDate == null) {
            errors["starts_at"] = "Gunakan format tanggal YYYY-MM-DD."
        }
        val endDate = if (form.hasNoEndDate) {
            null
        } else if (form.endDateRaw.isBlank()) {
            errors["ends_at"] = "Pilih tanggal berakhir atau aktifkan Tanpa Batas Waktu."
            null
        } else {
            parseLocalDateOrNull(form.endDateRaw).also {
                if (it == null) errors["ends_at"] = "Gunakan format tanggal YYYY-MM-DD."
            }
        }
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            errors["ends_at"] = "Tanggal berakhir tidak boleh sebelum tanggal mulai."
        }

        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(form = it.form.copy(fieldErrors = errors)) }
            return
        }

        val startsAtMillis = startDate!!.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endsAtMillis = endDate?.plusDays(1)?.atStartOfDay(zoneId)?.toInstant()?.toEpochMilli()?.minus(1L)

        viewModelScope.launch {
            _uiState.update { it.copy(form = it.form.copy(isSaving = true, fieldErrors = emptyMap())) }

            val result = if (form.editingPolicyId == null) {
                deps.createDiscountPolicyUseCase.execute(
                    session = session,
                    input = CreateDiscountPolicyInput(
                        name = cleanName,
                        discountType = form.discountType,
                        value = value!!,
                        scope = form.scope,
                        targetProductIds = form.selectedProductIds,
                        startsAtEpochMillis = startsAtMillis,
                        endsAtEpochMillis = endsAtMillis
                    )
                )
            } else {
                deps.updateDiscountPolicyUseCase.execute(
                    session = session,
                    input = UpdateDiscountPolicyInput(
                        policyId = form.editingPolicyId,
                        name = cleanName,
                        discountType = form.discountType,
                        value = value!!,
                        scope = form.scope,
                        targetProductIds = form.selectedProductIds,
                        startsAtEpochMillis = startsAtMillis,
                        endsAtEpochMillis = endsAtMillis,
                        isActive = form.isActive
                    )
                )
            }

            when (result) {
                is DomainResult.Success -> {
                    val msg = if (form.editingPolicyId == null) {
                        "Aturan diskon \"${result.data.name}\" berhasil dibuat."
                    } else {
                        "Aturan diskon \"${result.data.name}\" berhasil diperbarui."
                    }
                    _uiState.update {
                        it.copy(
                            showForm = false,
                            form = DiscountPolicyFormState(),
                            dataVersion = it.dataVersion + 1,
                            banner = T08Banner(msg, MessageSeverity.SUCCESS)
                        )
                    }
                    loadOwnerData()
                }
                is DomainResult.Failure -> {
                    val domainFieldErrors = result.fieldErrors.mapValues { result.safeMessage }
                    _uiState.update {
                        it.copy(
                            form = it.form.copy(
                                isSaving = false,
                                fieldErrors = domainFieldErrors
                            ),
                            banner = T08Banner(result.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            }
        }
    }

    fun deactivatePolicy(policyId: String) {
        viewModelScope.launch {
            when (val result = deps.deactivateDiscountPolicyUseCase.execute(session, policyId)) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            dataVersion = it.dataVersion + 1,
                            banner = T08Banner(
                                "Aturan diskon \"${result.data.name}\" dinonaktifkan. Histori transaksi lama tidak berubah.",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadOwnerData()
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(banner = T08Banner(result.safeMessage, MessageSeverity.ERROR))
                    }
                }
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    private fun parseLocalDateOrNull(raw: String): LocalDate? = try {
        LocalDate.parse(raw.trim(), DATE_FORMATTER)
    } catch (_: DateTimeParseException) {
        null
    }

    class Factory(
        private val deps: T08Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return T08DiscountViewModel(deps = deps, session = session) as T
        }
    }

    companion object {
        val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    }
}
