package com.sumberbarokah.posparfumrefill.presentation.t17

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchFilter
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyConfigRecord
import com.sumberbarokah.posparfumrefill.domain.loyalty.ManualPointAdjustmentInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.RedeemBisiRewardInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.RedeemPointsInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.UpdateLoyaltyConfigInput
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionBenefit
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionConditions
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionRuleRecord
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionType
import com.sumberbarokah.posparfumrefill.domain.promotion.SavePromotionRuleInput
import com.sumberbarokah.posparfumrefill.domain.promotion.StackingPolicy
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class T17PromotionLoyaltyViewModel(
    private val deps: T17Dependencies,
    private val session: SessionContext,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val idempotencyKeyGenerator: () -> String = { UUID.randomUUID().toString() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        T17UiState(isOwner = session.role == UserRole.OWNER)
    )
    val uiState: StateFlow<T17UiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private val submitInFlight = AtomicBoolean(false)

    init {
        loadAll()
    }

    fun loadAll() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.rules.isEmpty() && it.loyaltyConfig == null) }
            val rulesRes = deps.listPromotionRulesUseCase(session)
            val configRes = deps.getLoyaltyConfigUseCase(session)
            val catalogRes = deps.searchCatalogUseCase?.execute(
                session = session,
                filter = CatalogSearchFilter(query = "", includeInactive = false)
            )
            _uiState.update { current ->
                val banner = when {
                    rulesRes is DomainResult.Failure -> T17Banner(rulesRes.safeMessage, isError = true)
                    configRes is DomainResult.Failure -> T17Banner(configRes.safeMessage, isError = true)
                    else -> current.banner
                }
                val config = (configRes as? DomainResult.Success)?.data ?: current.loyaltyConfig
                val catalog = (catalogRes as? DomainResult.Success)?.data ?: current.catalogOptions
                val hasUnsavedConfigEdits = current.loyaltyConfig != null &&
                    current.configForm != current.loyaltyConfig.toFormState()
                current.copy(
                    isLoading = false,
                    rules = (rulesRes as? DomainResult.Success)?.data ?: current.rules,
                    catalogOptions = catalog,
                    loyaltyConfig = config,
                    configForm = if (hasUnsavedConfigEdits) {
                        current.configForm
                    } else {
                        config?.toFormState() ?: current.configForm
                    },
                    banner = banner
                )
            }
        }
    }

    fun selectTab(tab: T17Tab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun closeTopDialog() {
        _uiState.update { current ->
            when {
                current.redeemBisiDialog != null -> current.copy(redeemBisiDialog = null)
                current.redeemPointsDialog != null -> current.copy(redeemPointsDialog = null)
                current.adjustPointsDialog != null -> current.copy(adjustPointsDialog = null)
                current.promotionFormDialog != null -> current.copy(promotionFormDialog = null)
                else -> current
            }
        }
    }

    // ---------- Promotion Rules CRUD (OWNER) ----------

    fun openCreatePromotionDialog() {
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(
                promotionFormDialog = PromotionFormDialogState(
                    startsAtEpochMillis = nowProvider()
                )
            )
        }
    }

    fun openEditPromotionDialog(rule: PromotionRuleRecord) {
        if (!_uiState.value.isOwner) return
        val durationDays = rule.endsAtEpochMillis?.let { end ->
            ((end - rule.startsAtEpochMillis) / MILLIS_PER_DAY).coerceAtLeast(1L).toString()
        }.orEmpty()
        _uiState.update {
            it.copy(
                promotionFormDialog = PromotionFormDialogState(
                    editingId = rule.id,
                    name = rule.name,
                    promotionType = rule.promotionType,
                    stackingPolicy = rule.stackingPolicy,
                    priorityRaw = rule.priority.toString(),
                    fixedAmountRaw = rule.benefit.fixedAmountRupiah.takeIf { v -> v > 0L }?.toString().orEmpty(),
                    percentageRaw = rule.benefit.percentagePoints.takeIf { v -> v > 0 }?.toString().orEmpty(),
                    maxDiscountRaw = rule.benefit.maxDiscountRupiah?.toString().orEmpty(),
                    bonusLabel = rule.benefit.bonusLabel.orEmpty(),
                    bonusProductId = rule.benefit.bonusProductId.orEmpty(),
                    bonusQuantityMlRaw = rule.benefit.bonusQuantityMl.takeIf { v -> v > 0 }?.toString().orEmpty(),
                    bonusQuantityUnitsRaw = rule.benefit.bonusQuantityUnits.takeIf { v -> v > 0 }?.toString().orEmpty(),
                    giftValueEstimateRaw = rule.benefit.giftValueEstimateRupiah.takeIf { v -> v > 0L }?.toString().orEmpty(),
                    rewardPointsBonusRaw = rule.benefit.rewardPointsBonus.takeIf { v -> v > 0L }?.toString().orEmpty(),
                    minSubtotalRaw = rule.conditions.minSubtotalRupiah.toString(),
                    minTotalQtyRaw = rule.conditions.minTotalQty.toString(),
                    minRefillMlRaw = rule.conditions.minRefillMl.toString(),
                    targetProductIdsRaw = rule.conditions.targetProductIds.joinToString(", "),
                    bundleProductIdsRaw = rule.conditions.bundleProductIds.joinToString(", "),
                    registeredCustomerOnly = rule.conditions.registeredCustomerOnly,
                    quotaRaw = rule.quota?.toString().orEmpty(),
                    maxPerCustomerRaw = rule.conditions.maxUsagePerCustomer?.toString().orEmpty(),
                    durationDaysRaw = durationDays,
                    isActive = rule.isActive,
                    startsAtEpochMillis = rule.startsAtEpochMillis
                )
            )
        }
    }

    fun dismissPromotionDialog() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(promotionFormDialog = null) }
    }

    fun updatePromotionForm(transform: (PromotionFormDialogState) -> PromotionFormDialogState) {
        _uiState.update { state ->
            state.copy(promotionFormDialog = state.promotionFormDialog?.let(transform)?.copy(errorMessage = null))
        }
    }

    fun submitPromotionForm() {
        val currentState = _uiState.value
        val form = currentState.promotionFormDialog ?: return
        if (!currentState.isOwner || currentState.isSubmitting) return

        val priority = form.priorityRaw.trim().ifEmpty { "0" }.toIntOrNull()
        val fixedAmount = form.fixedAmountRaw.trim().ifEmpty { "0" }.toLongOrNull()
        val percentage = form.percentageRaw.trim().ifEmpty { "0" }.toIntOrNull()
        val maxDiscount = form.maxDiscountRaw.trim().takeIf { it.isNotEmpty() }?.toLongOrNull()
        val bonusQtyMl = form.bonusQuantityMlRaw.trim().ifEmpty { "0" }.toIntOrNull()
        val bonusQtyUnits = form.bonusQuantityUnitsRaw.trim().ifEmpty { "0" }.toIntOrNull()
        val giftValue = form.giftValueEstimateRaw.trim().ifEmpty { "0" }.toLongOrNull()
        val rewardBonus = form.rewardPointsBonusRaw.trim().ifEmpty { "0" }.toLongOrNull()
        val minSubtotal = form.minSubtotalRaw.trim().ifEmpty { "0" }.toLongOrNull()
        val minQty = form.minTotalQtyRaw.trim().ifEmpty { "0" }.toIntOrNull()
        val minRefillMl = form.minRefillMlRaw.trim().ifEmpty { "0" }.toIntOrNull()
        val quota = form.quotaRaw.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        val maxPerCustomer = form.maxPerCustomerRaw.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        val durationDays = form.durationDaysRaw.trim().takeIf { it.isNotEmpty() }?.toLongOrNull()

        if (priority == null || fixedAmount == null || percentage == null ||
            bonusQtyMl == null || bonusQtyUnits == null || giftValue == null ||
            rewardBonus == null || minSubtotal == null || minQty == null || minRefillMl == null ||
            (form.maxDiscountRaw.isNotBlank() && maxDiscount == null) ||
            (form.quotaRaw.isNotBlank() && quota == null) ||
            (form.maxPerCustomerRaw.isNotBlank() && maxPerCustomer == null) ||
            (form.durationDaysRaw.isNotBlank() && (durationDays == null || durationDays <= 0L))
        ) {
            _uiState.update {
                it.copy(
                    promotionFormDialog = form.copy(
                        errorMessage = "Seluruh angka syarat, nominal, dan kuota wajib bilangan bulat valid."
                    )
                )
            }
            return
        }

        val startsAt = if (form.startsAtEpochMillis > 0L) form.startsAtEpochMillis else nowProvider()
        val endsAt = durationDays?.let { startsAt + it * MILLIS_PER_DAY }

        val input = SavePromotionRuleInput(
            id = form.editingId,
            name = form.name,
            promotionType = form.promotionType,
            conditions = PromotionConditions(
                minSubtotalRupiah = minSubtotal,
                minTotalQty = minQty,
                minRefillMl = minRefillMl,
                targetProductIds = parseCsv(form.targetProductIdsRaw),
                bundleProductIds = parseCsv(form.bundleProductIdsRaw),
                registeredCustomerOnly = form.registeredCustomerOnly,
                maxUsagePerCustomer = maxPerCustomer
            ),
            benefit = PromotionBenefit(
                fixedAmountRupiah = fixedAmount,
                percentagePoints = percentage,
                maxDiscountRupiah = maxDiscount,
                bonusLabel = form.bonusLabel.trim().ifEmpty { null },
                bonusProductId = form.bonusProductId.trim().ifEmpty { null },
                bonusQuantityMl = bonusQtyMl,
                bonusQuantityUnits = bonusQtyUnits,
                giftValueEstimateRupiah = giftValue,
                rewardPointsBonus = rewardBonus
            ),
            priority = priority,
            stackingPolicy = form.stackingPolicy,
            quota = quota,
            startsAtEpochMillis = startsAt,
            endsAtEpochMillis = endsAt,
            isActive = form.isActive
        )

        if (!submitInFlight.compareAndSet(false, true)) return
        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            try {
                when (val res = deps.savePromotionRuleUseCase(session, input)) {
                    is DomainResult.Success -> {
                        loadJob?.cancel()
                        val rulesRes = deps.listPromotionRulesUseCase(session)
                        val refreshFailedMessage = (rulesRes as? DomainResult.Failure)?.safeMessage
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                isLoading = false,
                                promotionFormDialog = null,
                                rules = (rulesRes as? DomainResult.Success)?.data ?: it.rules,
                                dataVersion = it.dataVersion + 1,
                                banner = if (refreshFailedMessage == null) {
                                    T17Banner(
                                        message = if (form.editingId == null) "Promosi berhasil dibuat." else "Promosi berhasil diperbarui.",
                                        isError = false
                                    )
                                } else {
                                    T17Banner(
                                        message = "Promosi tersimpan, tetapi daftar belum tersinkron: $refreshFailedMessage. Daftar akan disegarkan otomatis.",
                                        isError = true
                                    )
                                }
                            )
                        }
                    }
                    is DomainResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                promotionFormDialog = form.copy(errorMessage = res.safeMessage)
                            )
                        }
                    }
                }
            } finally {
                submitInFlight.set(false)
                _uiState.update { if (it.isSubmitting) it.copy(isSubmitting = false) else it }
            }
        }
    }

    fun togglePromotionActive(rule: PromotionRuleRecord) {
        val currentState = _uiState.value
        if (!currentState.isOwner || currentState.isSubmitting) return
        if (!submitInFlight.compareAndSet(false, true)) return
        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            try {
                when (val res = deps.setPromotionRuleActiveUseCase(session, rule.id, !rule.isActive)) {
                    is DomainResult.Success -> {
                        loadJob?.cancel()
                        val rulesRes = deps.listPromotionRulesUseCase(session)
                        val refreshFailedMessage = (rulesRes as? DomainResult.Failure)?.safeMessage
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                isLoading = false,
                                rules = (rulesRes as? DomainResult.Success)?.data ?: it.rules,
                                dataVersion = it.dataVersion + 1,
                                banner = if (refreshFailedMessage == null) {
                                    T17Banner(
                                        message = if (res.data.isActive) "Promosi diaktifkan." else "Promosi dinonaktifkan.",
                                        isError = false
                                    )
                                } else {
                                    T17Banner(
                                        message = "Status promosi diperbarui, tetapi daftar belum tersinkron: $refreshFailedMessage. Daftar akan disegarkan otomatis.",
                                        isError = true
                                    )
                                }
                            )
                        }
                    }
                    is DomainResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                banner = T17Banner(res.safeMessage, isError = true)
                            )
                        }
                    }
                }
            } finally {
                submitInFlight.set(false)
                _uiState.update { if (it.isSubmitting) it.copy(isSubmitting = false) else it }
            }
        }
    }

    // ---------- Loyalty Config (OWNER) ----------

    fun updateConfigForm(transform: (LoyaltyConfigFormState) -> LoyaltyConfigFormState) {
        _uiState.update { it.copy(configForm = transform(it.configForm)) }
    }

    fun saveLoyaltyConfig() {
        if (!_uiState.value.isOwner) return
        val form = _uiState.value.configForm
        val earnUnit = form.earnSpendUnitRaw.trim().toLongOrNull()
        val ptsPerUnit = form.pointsPerUnitRaw.trim().toLongOrNull()
        val redeemVal = form.redeemPointValueRaw.trim().ifEmpty { "0" }.toLongOrNull()
        val rewardCost = form.rewardPointsCostRaw.trim().ifEmpty { "0" }.toLongOrNull()
        val expiryDays = form.pointExpiryDaysRaw.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
        val bisiVisits = form.bisiRequiredVisitsRaw.trim().toIntOrNull()
        val bisiMaxFreeMl = form.bisiMaxFreeRefillMlRaw.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()

        if (earnUnit == null || ptsPerUnit == null || redeemVal == null || rewardCost == null ||
            (form.pointExpiryDaysRaw.isNotBlank() && expiryDays == null) || bisiVisits == null ||
            (form.bisiMaxFreeRefillMlRaw.isNotBlank() && bisiMaxFreeMl == null)
        ) {
            _uiState.update {
                it.copy(banner = T17Banner("Seluruh parameter angka loyalitas wajib bilangan bulat valid.", isError = true))
            }
            return
        }

        val input = UpdateLoyaltyConfigInput(
            pointsEnabled = form.pointsEnabled,
            earnSpendUnitRupiah = earnUnit,
            pointsPerSpendUnit = ptsPerUnit,
            redeemPointValueRupiah = redeemVal,
            rewardCatalogLabel = form.rewardCatalogLabel.trim().ifEmpty { null },
            rewardPointsCost = rewardCost,
            pointExpiryDays = expiryDays,
            bisiEnabled = form.bisiEnabled,
            bisiRequiredVisits = bisiVisits,
            bisiRewardLabel = form.bisiRewardLabel.trim().ifEmpty { LoyaltyConfigRecord.DEFAULT_BISI_REWARD_LABEL },
            bisiMaxFreeRefillMl = bisiMaxFreeMl
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (val res = deps.updateLoyaltyConfigUseCase(session, input)) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            loyaltyConfig = res.data,
                            configForm = res.data.toFormState(),
                            dataVersion = it.dataVersion + 1,
                            banner = T17Banner("Konfigurasi program loyalitas tersimpan.", isError = false)
                        )
                    }
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T17Banner(res.safeMessage, isError = true)
                        )
                    }
                }
            }
        }
    }

    // ---------- Customer Loyalty Summary & OWNER Actions ----------

    fun loadCustomerLoyalty(customerId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCustomerLoyalty = true) }
            when (val res = deps.getCustomerLoyaltySummaryUseCase(session, customerId)) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingCustomerLoyalty = false,
                            customerLoyaltySummary = res.data
                        )
                    }
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoadingCustomerLoyalty = false,
                            customerLoyaltySummary = null,
                            banner = T17Banner(res.safeMessage, isError = true)
                        )
                    }
                }
            }
        }
    }

    fun clearCustomerLoyalty() {
        _uiState.update { it.copy(customerLoyaltySummary = null) }
    }

    fun openAdjustPointsDialog(customerId: String, customerName: String) {
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(adjustPointsDialog = ManualPointAdjustDialogState(customerId, customerName))
        }
    }

    fun updateAdjustPointsDialog(transform: (ManualPointAdjustDialogState) -> ManualPointAdjustDialogState) {
        _uiState.update { s ->
            s.copy(adjustPointsDialog = s.adjustPointsDialog?.let(transform)?.copy(errorMessage = null))
        }
    }

    fun dismissAdjustPointsDialog() {
        _uiState.update { it.copy(adjustPointsDialog = null) }
    }

    fun submitAdjustPoints() {
        val dlg = _uiState.value.adjustPointsDialog ?: return
        val delta = dlg.deltaRaw.trim().toLongOrNull()
        if (delta == null || delta == 0L) {
            _uiState.update {
                it.copy(adjustPointsDialog = dlg.copy(errorMessage = "Masukkan angka penyesuaian (+ atau -) selain 0."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (val res = deps.adjustLoyaltyPointsUseCase(
                session,
                ManualPointAdjustmentInput(
                    customerId = dlg.customerId,
                    pointsDelta = delta,
                    reason = dlg.reason,
                    idempotencyKey = "t17-adj-${idempotencyKeyGenerator()}"
                )
            )) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            adjustPointsDialog = null,
                            banner = T17Banner("Penyesuaian poin tersimpan.", isError = false)
                        )
                    }
                    loadCustomerLoyalty(dlg.customerId)
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            adjustPointsDialog = dlg.copy(errorMessage = res.safeMessage)
                        )
                    }
                }
            }
        }
    }

    fun openRedeemPointsDialog(customerId: String, customerName: String, availablePoints: Long) {
        if (!_uiState.value.isOwner) return
        val defaultCost = _uiState.value.loyaltyConfig?.rewardPointsCost?.takeIf { it > 0L }?.toString().orEmpty()
        val defaultLabel = _uiState.value.loyaltyConfig?.rewardCatalogLabel.orEmpty()
        _uiState.update {
            it.copy(
                redeemPointsDialog = RedeemPointsDialogState(
                    customerId = customerId,
                    customerName = customerName,
                    availablePoints = availablePoints,
                    pointsRaw = defaultCost,
                    rewardLabel = defaultLabel
                )
            )
        }
    }

    fun updateRedeemPointsDialog(transform: (RedeemPointsDialogState) -> RedeemPointsDialogState) {
        _uiState.update { s ->
            s.copy(redeemPointsDialog = s.redeemPointsDialog?.let(transform)?.copy(errorMessage = null))
        }
    }

    fun dismissRedeemPointsDialog() {
        _uiState.update { it.copy(redeemPointsDialog = null) }
    }

    fun submitRedeemPoints() {
        val dlg = _uiState.value.redeemPointsDialog ?: return
        val points = dlg.pointsRaw.trim().toLongOrNull()
        if (points == null || points <= 0L) {
            _uiState.update {
                it.copy(redeemPointsDialog = dlg.copy(errorMessage = "Masukkan jumlah poin valid lebih dari 0."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (val res = deps.redeemLoyaltyPointsUseCase(
                session,
                RedeemPointsInput(
                    customerId = dlg.customerId,
                    pointsToRedeem = points,
                    rewardLabel = dlg.rewardLabel,
                    idempotencyKey = "t17-redpt-${idempotencyKeyGenerator()}"
                )
            )) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            redeemPointsDialog = null,
                            banner = T17Banner("Penukaran poin berhasil dicatat.", isError = false)
                        )
                    }
                    loadCustomerLoyalty(dlg.customerId)
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            redeemPointsDialog = dlg.copy(errorMessage = res.safeMessage)
                        )
                    }
                }
            }
        }
    }

    fun openRedeemBisiDialog(customerId: String, customerName: String, availableRewards: Long) {
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(
                redeemBisiDialog = RedeemBisiDialogState(
                    customerId = customerId,
                    customerName = customerName,
                    availableRewards = availableRewards
                )
            )
        }
    }

    fun updateRedeemBisiDialog(transform: (RedeemBisiDialogState) -> RedeemBisiDialogState) {
        _uiState.update { s ->
            s.copy(redeemBisiDialog = s.redeemBisiDialog?.let(transform)?.copy(errorMessage = null))
        }
    }

    fun dismissRedeemBisiDialog() {
        _uiState.update { it.copy(redeemBisiDialog = null) }
    }

    fun submitRedeemBisi() {
        val dlg = _uiState.value.redeemBisiDialog ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (val res = deps.redeemBisiRewardUseCase(
                session,
                RedeemBisiRewardInput(
                    customerId = dlg.customerId,
                    reason = dlg.reason,
                    idempotencyKey = "t17-redbisi-${idempotencyKeyGenerator()}"
                )
            )) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            redeemBisiDialog = null,
                            banner = T17Banner("Reward BISI berhasil ditukar.", isError = false)
                        )
                    }
                    loadCustomerLoyalty(dlg.customerId)
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            redeemBisiDialog = dlg.copy(errorMessage = res.safeMessage)
                        )
                    }
                }
            }
        }
    }

    private fun LoyaltyConfigRecord.toFormState(): LoyaltyConfigFormState =
        LoyaltyConfigFormState(
            pointsEnabled = pointsEnabled,
            earnSpendUnitRaw = earnSpendUnitRupiah.toString(),
            pointsPerUnitRaw = pointsPerSpendUnit.toString(),
            redeemPointValueRaw = redeemPointValueRupiah.toString(),
            rewardCatalogLabel = rewardCatalogLabel.orEmpty(),
            rewardPointsCostRaw = rewardPointsCost.toString(),
            pointExpiryDaysRaw = pointExpiryDays?.toString().orEmpty(),
            bisiEnabled = bisiEnabled,
            bisiRequiredVisitsRaw = bisiRequiredVisits.toString(),
            bisiRewardLabel = bisiRewardLabel,
            bisiMaxFreeRefillMlRaw = bisiMaxFreeRefillMl?.toString().orEmpty()
        )

    private fun parseCsv(raw: String): List<String> =
        raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    class Factory(
        private val deps: T17Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return T17PromotionLoyaltyViewModel(deps, session) as T
        }
    }

    companion object {
        private const val MILLIS_PER_DAY = 86_400_000L
    }
}
