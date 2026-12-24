package com.sumberbarokah.posparfumrefill.presentation.t09

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.cart.CartCatalogOption
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutReconciliationOutcome
import com.sumberbarokah.posparfumrefill.domain.checkout.DecideStockUsageApprovalInput
import com.sumberbarokah.posparfumrefill.domain.checkout.RequestStockUsageApprovalInput
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerStatusFilter
import com.sumberbarokah.posparfumrefill.domain.discount.ApplicableDiscountEvaluation
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountCalculator
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountCartLineInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.BisiRefillAllocation
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyCalculator
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyConfigRecord
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentLineInput
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionCartLineInput
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t07.CartLineDisplayUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class T09CheckoutViewModel(
    private val deps: T09Dependencies,
    private val session: SessionContext,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(T09CheckoutUiState(session = session))
    val uiState: StateFlow<T09CheckoutUiState> = _uiState.asStateFlow()

    private var lastAttemptFailedNonConflict: Boolean = false
    private var openedCartLines: List<CartLineDisplayUi> = emptyList()
    private var initialT08PolicyId: String? = null
    private var initialT08DiscountName: String? = null
    private var benefitsPreviewRequestSeq: Long = 0L

    fun refreshOpenAttemptForCart(cartId: String?) {
        val cleanCartId = cartId?.trim()?.takeIf { it.isNotEmpty() }
        _uiState.update { it.copy(cartId = cleanCartId) }
        if (cleanCartId == null) {
            _uiState.update { it.copy(openAttemptToReconcile = null) }
            return
        }
        viewModelScope.launch {
            when (val res = deps.getOpenCheckoutAttemptUseCase.execute(session, cleanCartId)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(openAttemptToReconcile = res.data)
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(banner = T09Banner(res.safeMessage, MessageSeverity.ERROR))
                }
            }
        }
    }

    fun reconcilePendingAttempt(onCompleted: (() -> Unit)? = null) {
        val attempt = _uiState.value.openAttemptToReconcile ?: return
        if (_uiState.value.isReconciling) return
        viewModelScope.launch {
            _uiState.update { it.copy(isReconciling = true, banner = null, errorMessage = null) }
            when (val res = deps.reconcileCheckoutAttemptUseCase.execute(session, attempt.idempotencyKey)) {
                is DomainResult.Success -> {
                    when (val outcome = res.data) {
                        is CheckoutReconciliationOutcome.RecoveredSettledTransaction -> {
                            _uiState.update {
                                it.copy(
                                    isReconciling = false,
                                    openAttemptToReconcile = null,
                                    lastSettledTransaction = outcome.transaction,
                                    showCheckoutDialog = true,
                                    banner = T09Banner(
                                        "Transaksi ${outcome.transaction.transactionNumber} berhasil dipulihkan.",
                                        MessageSeverity.SUCCESS
                                    )
                                )
                            }
                            onCompleted?.invoke()
                        }
                        is CheckoutReconciliationOutcome.RolledBackUncommittedAttempt -> {
                            _uiState.update {
                                it.copy(
                                    isReconciling = false,
                                    openAttemptToReconcile = null,
                                    banner = T09Banner(
                                        "Checkout sebelumnya belum selesai dan telah dibatalkan aman. Keranjang kembali aktif.",
                                        MessageSeverity.INFO
                                    )
                                )
                            }
                            onCompleted?.invoke()
                        }
                        CheckoutReconciliationOutcome.NothingToReconcile -> {
                            _uiState.update {
                                it.copy(
                                    isReconciling = false,
                                    openAttemptToReconcile = null
                                )
                            }
                        }
                    }
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isReconciling = false,
                        banner = T09Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    fun openCheckoutDialog(
        cartId: String,
        grossTotal: Rupiah,
        discountTotal: Rupiah,
        discountName: String?,
        selectedDiscountPolicyId: String?,
        hasFreeWashSelected: Boolean,
        cartLines: List<CartLineDisplayUi>,
        catalogOptions: List<CartCatalogOption>
    ) {
        val currentOpen = _uiState.value.openAttemptToReconcile
        if (currentOpen != null) {
            _uiState.update {
                it.copy(
                    banner = T09Banner(
                        "Terdapat checkout yang tertunda (${currentOpen.status.name}). Lakukan rekonsiliasi terlebih dahulu.",
                        MessageSeverity.WARNING
                    )
                )
            }
            return
        }

        val safeDiscount = discountTotal.amount.coerceAtLeast(0L).coerceAtMost(grossTotal.amount)
        val grandTotalAmount = (grossTotal.amount - safeDiscount).coerceAtLeast(0L)
        val catalogByProductId = catalogOptions.associateBy { it.productId.value }

        val approvalCandidates = cartLines.mapNotNull { line ->
            val opt = catalogByProductId[line.productId.value] ?: return@mapNotNull null
            val invId = opt.inventoryItemId ?: return@mapNotNull null
            val mlNeeded = when (line.itemType) {
                SaleItemType.REFILL -> line.actualFillMl ?: 0
                SaleItemType.PURE_SEED -> line.quantity
                else -> 0
            }
            if (mlNeeded <= 0) return@mapNotNull null
            UsageApprovalCandidateUi(
                cartLineId = line.id,
                productName = line.productName,
                inventoryItemId = invId,
                requestedMl = mlNeeded
            )
        }

        val bisiEligibleRefillLines = cartLines.mapNotNull { line ->
            if (line.itemType == SaleItemType.REFILL && (line.actualFillMl ?: 0) > 0) {
                BisiRefillLineOptionUi(
                    cartLineId = line.id,
                    productName = line.productName,
                    fillMl = line.actualFillMl ?: 0,
                    unitPricePerMlRupiah = line.unitPrice.amount
                )
            } else {
                null
            }
        }

        openedCartLines = cartLines
        initialT08PolicyId = selectedDiscountPolicyId
        initialT08DiscountName = discountName
        lastAttemptFailedNonConflict = false
        _uiState.update {
            it.copy(
                cartId = cartId,
                showCheckoutDialog = true,
                activeAttemptId = idGenerator(),
                selectedCustomer = null,
                customerSearchQuery = "",
                customerSearchResults = emptyList(),
                isSearchingCustomers = false,
                customerName = "",
                customerContact = "",
                paymentRows = listOf(
                    PaymentDraftRow(
                        id = idGenerator(),
                        method = PaymentMethod.CASH,
                        amountRaw = grandTotalAmount.toString(),
                        referenceNote = ""
                    )
                ),
                grossTotal = grossTotal,
                discountTotal = Rupiah(safeDiscount),
                discountName = discountName,
                selectedDiscountPolicyId = selectedDiscountPolicyId,
                hasFreeWashSelected = hasFreeWashSelected,
                grandTotal = Rupiah(grandTotalAmount),
                appliedPromotions = emptyList(),
                bonusItemsPreview = emptyList(),
                bonusPointsPreview = 0L,
                bisiEnabled = true,
                bisiMaxFreeRefillMl = null,
                bisiRewardLabel = LoyaltyConfigRecord.DEFAULT_BISI_REWARD_LABEL,
                customerBisiRewardBalance = 0L,
                customerPointBalance = 0L,
                bisiEligibleRefillLines = bisiEligibleRefillLines,
                redeemBisiReward = false,
                selectedBisiCartLineId = bisiEligibleRefillLines.firstOrNull()?.cartLineId,
                bisiAllocationPreview = null,
                isLoadingBenefitsPreview = deps.previewCheckoutBenefitsUseCase != null,
                isSubmitting = false,
                errorMessage = null,
                canRequestUsageApproval = false,
                approvalCandidates = approvalCandidates,
                lastSettledTransaction = null
            )
        }
        refreshBenefitsPreview()
    }

    fun dismissCheckoutDialog() {
        if (_uiState.value.isSubmitting) return
        lastAttemptFailedNonConflict = false
        _uiState.update {
            it.copy(
                showCheckoutDialog = false,
                errorMessage = null,
                canRequestUsageApproval = false,
                lastSettledTransaction = null
            )
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun updateCustomerName(value: String) {
        rotateAttemptIfNeeded()
        _uiState.update { it.copy(customerName = value.take(80), errorMessage = null) }
    }

    fun updateCustomerContact(value: String) {
        rotateAttemptIfNeeded()
        _uiState.update { it.copy(customerContact = value.take(40), errorMessage = null) }
    }

    fun updateCustomerSearchQuery(query: String) {
        val clean = query.take(60)
        _uiState.update { it.copy(customerSearchQuery = clean) }
        val useCase = deps.searchCustomersUseCase ?: return
        if (clean.trim().isEmpty()) {
            _uiState.update { it.copy(customerSearchResults = emptyList(), isSearchingCustomers = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingCustomers = true) }
            when (val res = useCase.execute(session, query = clean, statusFilter = CustomerStatusFilter.ACTIVE_ONLY, limit = 10)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(isSearchingCustomers = false, customerSearchResults = res.data)
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(isSearchingCustomers = false, customerSearchResults = emptyList())
                }
            }
        }
    }

    fun selectRegisteredCustomer(customer: CustomerProfileRecord) {
        rotateAttemptIfNeeded()
        _uiState.update {
            it.copy(
                selectedCustomer = customer,
                customerSearchQuery = "",
                customerSearchResults = emptyList(),
                customerName = customer.name,
                redeemBisiReward = false,
                bisiAllocationPreview = null,
                errorMessage = null
            )
        }
        refreshBenefitsPreview()
    }

    fun clearRegisteredCustomer() {
        rotateAttemptIfNeeded()
        _uiState.update {
            it.copy(
                selectedCustomer = null,
                customerSearchQuery = "",
                customerSearchResults = emptyList(),
                customerName = "",
                customerBisiRewardBalance = 0L,
                customerPointBalance = 0L,
                redeemBisiReward = false,
                bisiAllocationPreview = null,
                errorMessage = null
            )
        }
        refreshBenefitsPreview()
    }

    fun setRedeemBisiReward(enabled: Boolean) {
        val current = _uiState.value
        val maxFreeMl = current.bisiMaxFreeRefillMl
        if (enabled && (current.selectedCustomer == null || !current.bisiEnabled ||
                maxFreeMl == null || maxFreeMl <= 0 || current.customerBisiRewardBalance <= 0L ||
                current.bisiEligibleRefillLines.isEmpty())
        ) {
            return
        }
        rotateAttemptIfNeeded()
        val chosenLineId = current.selectedBisiCartLineId ?: current.bisiEligibleRefillLines.firstOrNull()?.cartLineId
        _uiState.update {
            it.copy(
                redeemBisiReward = enabled,
                selectedBisiCartLineId = chosenLineId,
                errorMessage = null
            )
        }
        refreshBenefitsPreview()
    }

    fun selectBisiCartLine(cartLineId: String) {
        val current = _uiState.value
        if (current.bisiEligibleRefillLines.none { it.cartLineId == cartLineId }) return
        rotateAttemptIfNeeded()
        _uiState.update {
            it.copy(
                selectedBisiCartLineId = cartLineId,
                errorMessage = null
            )
        }
        refreshBenefitsPreview()
    }

    private fun refreshBenefitsPreview() {
        val previewUseCase = deps.previewCheckoutBenefitsUseCase ?: return
        val requestId = ++benefitsPreviewRequestSeq
        val snapshotState = _uiState.value
        val cartLinesSnapshot = openedCartLines

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingBenefitsPreview = true) }

            val currentMaxFreeMl = snapshotState.bisiMaxFreeRefillMl
            val activeRedeemBisi = snapshotState.redeemBisiReward &&
                snapshotState.selectedCustomer != null &&
                snapshotState.bisiEnabled &&
                currentMaxFreeMl != null &&
                currentMaxFreeMl > 0 &&
                snapshotState.customerBisiRewardBalance > 0L &&
                snapshotState.bisiEligibleRefillLines.isNotEmpty()

            val targetBisiLine = if (activeRedeemBisi) {
                snapshotState.bisiEligibleRefillLines.firstOrNull { it.cartLineId == snapshotState.selectedBisiCartLineId }
                    ?: snapshotState.bisiEligibleRefillLines.firstOrNull()
            } else {
                null
            }
            val bisiAllocation: BisiRefillAllocation? = if (targetBisiLine != null && currentMaxFreeMl != null && currentMaxFreeMl > 0) {
                LoyaltyCalculator.allocateBisiRefill(
                    totalFillMl = targetBisiLine.fillMl,
                    maxFreeRefillMl = currentMaxFreeMl,
                    unitPricePerMlRupiah = targetBisiLine.unitPricePerMlRupiah
                )
            } else {
                null
            }

            data class PaidSlice(
                val lineId: String,
                val productId: String,
                val itemType: SaleItemType,
                val quantity: Int,
                val lineOrder: Int,
                val subtotalRupiah: Long,
                val actualFillMl: Int?
            )

            val paidSlices = buildList {
                cartLinesSnapshot.forEachIndexed { idx, line ->
                    if (bisiAllocation != null && targetBisiLine != null && line.id == targetBisiLine.cartLineId) {
                        if (bisiAllocation.paidExcessMl > 0) {
                            add(
                                PaidSlice(
                                    lineId = "${line.id}__bisi_paid",
                                    productId = line.productId.value,
                                    itemType = line.itemType,
                                    quantity = 1,
                                    lineOrder = idx,
                                    subtotalRupiah = bisiAllocation.paidExcessSubtotalRupiah,
                                    actualFillMl = bisiAllocation.paidExcessMl
                                )
                            )
                        }
                    } else {
                        add(
                            PaidSlice(
                                lineId = line.id,
                                productId = line.productId.value,
                                itemType = line.itemType,
                                quantity = line.quantity,
                                lineOrder = idx,
                                subtotalRupiah = line.subtotal.amount,
                                actualFillMl = line.actualFillMl
                            )
                        )
                    }
                }
            }
            val paidGrossTotal = paidSlices.sumOf { it.subtotalRupiah }

            val t08Eval: ApplicableDiscountEvaluation? = initialT08PolicyId?.let { policyId ->
                val listPoliciesUseCase = deps.listDiscountPoliciesUseCase
                if (listPoliciesUseCase != null && paidSlices.isNotEmpty()) {
                    val policiesRes = listPoliciesUseCase.execute(session)
                    val policy = (policiesRes as? DomainResult.Success)?.data?.firstOrNull { it.id == policyId }
                    if (policy != null) {
                        val discountLines = paidSlices.map { slice ->
                            DiscountCartLineInput(
                                cartLineId = slice.lineId,
                                productId = com.sumberbarokah.posparfumrefill.domain.model.ProductId(slice.productId),
                                lineOrder = slice.lineOrder,
                                lineSubtotal = Rupiah(slice.subtotalRupiah)
                            )
                        }
                        (DiscountCalculator.evaluatePolicy(
                            policy = policy,
                            expectedTenantId = session.tenantId,
                            cartLines = discountLines,
                            nowEpochMillis = deps.clockProvider.nowEpochMillis()
                        ) as? DomainResult.Success)?.data
                    } else {
                        null
                    }
                } else {
                    null
                }
            }

            val promoLines = paidSlices.map { slice ->
                PromotionCartLineInput(
                    cartLineId = slice.lineId,
                    productId = slice.productId,
                    itemType = slice.itemType,
                    quantity = slice.quantity,
                    lineOrder = slice.lineOrder,
                    lineSubtotalRupiah = slice.subtotalRupiah,
                    actualFillMl = slice.actualFillMl
                )
            }

            when (val res = previewUseCase(
                session = session,
                cartLines = promoLines,
                customerId = snapshotState.selectedCustomer?.id,
                selectedT08Discount = t08Eval
            )) {
                is DomainResult.Success -> {
                    if (requestId != benefitsPreviewRequestSeq) return@launch
                    val preview = res.data
                    val config = preview.loyaltyConfig
                    val canRedeemBisiNow = snapshotState.selectedCustomer != null &&
                        config.bisiEnabled &&
                        (config.bisiMaxFreeRefillMl ?: 0) > 0 &&
                        preview.customerBisiRewardBalance > 0L &&
                        snapshotState.bisiEligibleRefillLines.isNotEmpty()
                    val finalRedeemBisi = activeRedeemBisi && canRedeemBisiNow
                    val finalBisiAllocation = if (finalRedeemBisi) bisiAllocation else null
                    val bisiDiscount = finalBisiAllocation?.freeValueRupiah ?: 0L
                    val promoAndT08Discount = preview.promoSelection.totalDiscountRupiah.coerceIn(0L, paidGrossTotal)
                    val combinedDiscount = (bisiDiscount + promoAndT08Discount).coerceIn(0L, snapshotState.grossTotal.amount)
                    val newGrandTotal = (snapshotState.grossTotal.amount - combinedDiscount).coerceAtLeast(0L)

                    val discountLabels = buildList {
                        if (finalBisiAllocation != null && finalBisiAllocation.freeRefillMl > 0) {
                            add("BISI ${finalBisiAllocation.freeRefillMl} ml")
                        }
                        if (preview.promoSelection.useSelectedT08Discount && !initialT08DiscountName.isNullOrBlank()) {
                            add(initialT08DiscountName!!)
                        }
                        preview.promoSelection.appliedPromotions
                            .filter { it.actualDiscountRupiah > 0L }
                            .forEach { add(it.rule.name) }
                    }
                    val combinedDiscountName = discountLabels.distinct().joinToString(" + ").ifEmpty { null }

                    _uiState.update { state ->
                        val updatedRows = if (state.paymentRows.size == 1) {
                            listOf(state.paymentRows.first().copy(amountRaw = newGrandTotal.toString()))
                        } else {
                            state.paymentRows
                        }
                        state.copy(
                            isLoadingBenefitsPreview = false,
                            discountTotal = Rupiah(combinedDiscount),
                            discountName = combinedDiscountName,
                            grandTotal = Rupiah(newGrandTotal),
                            paymentRows = updatedRows,
                            appliedPromotions = preview.promoSelection.appliedPromotions,
                            bonusItemsPreview = preview.promoSelection.grantedBonusItems,
                            bonusPointsPreview = preview.promoSelection.totalBonusPoints,
                            bisiEnabled = config.bisiEnabled,
                            bisiMaxFreeRefillMl = config.bisiMaxFreeRefillMl,
                            bisiRewardLabel = config.bisiRewardLabel,
                            customerBisiRewardBalance = preview.customerBisiRewardBalance,
                            customerPointBalance = preview.customerPointBalance,
                            redeemBisiReward = finalRedeemBisi,
                            bisiAllocationPreview = finalBisiAllocation
                        )
                    }
                }
                is DomainResult.Failure -> {
                    if (requestId != benefitsPreviewRequestSeq) return@launch
                    _uiState.update { it.copy(isLoadingBenefitsPreview = false) }
                }
            }
        }
    }

    fun addPaymentRow() {
        rotateAttemptIfNeeded()
        _uiState.update { current ->
            if (current.paymentRows.size >= 5) return@update current
            val remaining = current.remainingPaymentBalance.coerceAtLeast(0L)
            val usedMethods = current.paymentRows.map { it.method }.toSet()
            val nextMethod = PaymentMethod.entries.firstOrNull { it !in usedMethods } ?: PaymentMethod.CASH
            current.copy(
                paymentRows = current.paymentRows + PaymentDraftRow(
                    id = idGenerator(),
                    method = nextMethod,
                    amountRaw = if (remaining > 0L) remaining.toString() else "",
                    referenceNote = ""
                ),
                errorMessage = null
            )
        }
    }

    fun removePaymentRow(rowId: String) {
        rotateAttemptIfNeeded()
        _uiState.update { current ->
            if (current.paymentRows.size <= 1) return@update current
            current.copy(
                paymentRows = current.paymentRows.filterNot { it.id == rowId },
                errorMessage = null
            )
        }
    }

    fun updatePaymentMethod(rowId: String, method: PaymentMethod) {
        rotateAttemptIfNeeded()
        _uiState.update { current ->
            current.copy(
                paymentRows = current.paymentRows.map { row ->
                    if (row.id == rowId) row.copy(method = method) else row
                },
                errorMessage = null
            )
        }
    }

    fun updatePaymentAmount(rowId: String, raw: String) {
        rotateAttemptIfNeeded()
        val digitsOnly = raw.filter(Char::isDigit).take(12)
        _uiState.update { current ->
            current.copy(
                paymentRows = current.paymentRows.map { row ->
                    if (row.id == rowId) row.copy(amountRaw = digitsOnly) else row
                },
                errorMessage = null
            )
        }
    }

    fun updatePaymentReferenceNote(rowId: String, raw: String) {
        rotateAttemptIfNeeded()
        _uiState.update { current ->
            current.copy(
                paymentRows = current.paymentRows.map { row ->
                    if (row.id == rowId) row.copy(referenceNote = raw.take(60)) else row
                },
                errorMessage = null
            )
        }
    }

    fun fillRemainingOnRow(rowId: String) {
        rotateAttemptIfNeeded()
        _uiState.update { current ->
            val otherSum = current.paymentRows
                .filter { it.id != rowId }
                .sumOf { it.parsedAmount }
            val needed = (current.grandTotal.amount - otherSum).coerceAtLeast(0L)
            current.copy(
                paymentRows = current.paymentRows.map { row ->
                    if (row.id == rowId) row.copy(amountRaw = needed.toString()) else row
                },
                errorMessage = null
            )
        }
    }

    fun submitCheckout(onSettled: (() -> Unit)? = null) {
        val current = _uiState.value
        if (current.isSubmitting || current.lastSettledTransaction != null) return
        val cartId = current.cartId ?: run {
            _uiState.update { it.copy(errorMessage = "Keranjang aktif tidak ditemukan.") }
            return
        }
        val attemptId = current.activeAttemptId ?: idGenerator().also { generated ->
            _uiState.update { it.copy(activeAttemptId = generated) }
        }

        val paymentInputs = if (current.paymentRows.isEmpty()) {
            listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(current.grandTotal.amount)))
        } else {
            current.paymentRows.map { row ->
                PaymentLineInput(
                    method = row.method,
                    amount = Rupiah(row.parsedAmount),
                    referenceNote = row.referenceNote.trim().ifEmpty { null }
                )
            }
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    errorMessage = null,
                    canRequestUsageApproval = false
                )
            }

            val result = deps.checkoutCartUseCase.execute(
                session = session,
                input = CheckoutCartInput(
                    cartId = cartId,
                    checkoutAttemptId = attemptId,
                    selectedDiscountPolicyId = current.selectedDiscountPolicyId,
                    customerId = current.selectedCustomer?.id,
                    customerName = current.selectedCustomer?.name ?: current.customerName,
                    customerContact = current.customerContact,
                    payments = paymentInputs,
                    redeemBisiReward = current.redeemBisiReward,
                    redeemBisiCartLineId = if (current.redeemBisiReward) current.selectedBisiCartLineId else null
                )
            )

            when (result) {
                is DomainResult.Success -> {
                    lastAttemptFailedNonConflict = false
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = null,
                            canRequestUsageApproval = false,
                            openAttemptToReconcile = null,
                            lastSettledTransaction = result.data,
                            banner = T09Banner(
                                "Pembayaran selesai • ${result.data.transactionNumber}",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                    onSettled?.invoke()
                }
                is DomainResult.Failure -> {
                    lastAttemptFailedNonConflict = result.code != ErrorCode.CHECKOUT_IN_PROGRESS
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = result.safeMessage,
                            canRequestUsageApproval = result.code == ErrorCode.USAGE_LIMIT_EXCEEDED
                        )
                    }
                    if (result.code == ErrorCode.CHECKOUT_IN_PROGRESS) {
                        refreshOpenAttemptForCart(cartId)
                    }
                }
            }
        }
    }

    fun requestApprovalForCandidate(candidate: UsageApprovalCandidateUi, reason: String? = null) {
        val current = _uiState.value
        val cartId = current.cartId ?: return
        if (current.isRequestingApproval) return

        viewModelScope.launch {
            _uiState.update { it.copy(isRequestingApproval = true) }
            val result = deps.requestStockUsageApprovalUseCase.execute(
                session = session,
                input = RequestStockUsageApprovalInput(
                    cartId = cartId,
                    cartLineId = candidate.cartLineId,
                    inventoryItemId = candidate.inventoryItemId,
                    requestedMl = candidate.requestedMl,
                    reason = reason?.trim()?.ifEmpty { null }
                        ?: "Melebihi batas pemakaian kasir untuk ${candidate.productName}"
                )
            )
            when (result) {
                is DomainResult.Success -> {
                    lastAttemptFailedNonConflict = true
                    _uiState.update {
                        it.copy(
                            isRequestingApproval = false,
                            banner = T09Banner(
                                "Permintaan persetujuan pemakaian ${candidate.productName} telah dikirim ke Pemilik Toko.",
                                MessageSeverity.INFO
                            )
                        )
                    }
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isRequestingApproval = false,
                        errorMessage = result.safeMessage
                    )
                }
            }
        }
    }

    fun loadPendingApprovals() {
        if (!_uiState.value.isOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApprovals = true) }
            when (val res = deps.listPendingStockUsageApprovalsUseCase.execute(session)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(isLoadingApprovals = false, pendingApprovals = res.data)
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isLoadingApprovals = false,
                        banner = T09Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    fun decideApproval(approvalId: String, approve: Boolean, reason: String? = null) {
        if (!_uiState.value.isOwner || _uiState.value.isMutatingApproval) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingApproval = true) }
            when (val res = deps.decideStockUsageApprovalUseCase.execute(
                session = session,
                input = DecideStockUsageApprovalInput(
                    approvalId = approvalId,
                    approve = approve,
                    reason = reason
                )
            )) {
                is DomainResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            isMutatingApproval = false,
                            pendingApprovals = state.pendingApprovals.filterNot { it.id == approvalId },
                            banner = T09Banner(
                                if (approve) "Permintaan pemakaian disetujui untuk satu kali checkout." else "Permintaan pemakaian ditolak.",
                                if (approve) MessageSeverity.SUCCESS else MessageSeverity.WARNING
                            )
                        )
                    }
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isMutatingApproval = false,
                        banner = T09Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    private fun rotateAttemptIfNeeded() {
        if (lastAttemptFailedNonConflict) {
            lastAttemptFailedNonConflict = false
            _uiState.update { it.copy(activeAttemptId = idGenerator()) }
        }
    }

    class Factory(
        private val deps: T09Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(T09CheckoutViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return T09CheckoutViewModel(deps, session) as T
        }
    }
}
