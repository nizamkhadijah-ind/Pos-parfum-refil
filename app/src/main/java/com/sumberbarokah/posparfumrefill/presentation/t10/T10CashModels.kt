package com.sumberbarokah.posparfumrefill.presentation.t10

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.cash.ActiveCashSessionState
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementDirection
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionConstants
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionSummary
import com.sumberbarokah.posparfumrefill.domain.cash.CloseCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.GetActiveCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.GetCashSessionSummaryUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.ListCashSessionsUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.RecordOwnerCashCorrectionUseCase
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity

data class T10Dependencies(
    val openCashSessionUseCase: OpenCashSessionUseCase,
    val getActiveCashSessionUseCase: GetActiveCashSessionUseCase,
    val recordCashMovementUseCase: RecordCashMovementUseCase,
    val closeCashSessionUseCase: CloseCashSessionUseCase,
    val getCashSessionSummaryUseCase: GetCashSessionSummaryUseCase,
    val listCashSessionsUseCase: ListCashSessionsUseCase,
    val recordOwnerCashCorrectionUseCase: RecordOwnerCashCorrectionUseCase,
    val clockProvider: ClockProvider
)

data class T10Banner(
    val message: String,
    val severity: MessageSeverity
)

data class CashMovementFormState(
    val direction: CashMovementDirection = CashMovementDirection.OUT,
    val category: CashMovementCategory = CashMovementCategory.OPERATIONAL_EXPENSE,
    val amountRaw: String = "",
    val reason: String = "",
    val idempotencyKey: String = "",
    val errorMessage: String? = null
) {
    val parsedAmount: Long
        get() = amountRaw.trim().toLongOrNull() ?: 0L
}

data class CloseCashSessionFormState(
    val cashSessionId: String = "",
    val expectedCashAmount: Long = 0L,
    val physicalCashRaw: String = "",
    val varianceReason: String = "",
    val idempotencyKey: String = "",
    val errorMessage: String? = null
) {
    val parsedPhysicalCash: Long?
        get() = physicalCashRaw.trim().takeIf { it.isNotEmpty() }?.toLongOrNull()

    val previewVariance: Long?
        get() = parsedPhysicalCash?.let { it - expectedCashAmount }

    val requiresVarianceReason: Boolean
        get() = previewVariance?.let { it != 0L } == true
}

data class OwnerCorrectionFormState(
    val cashSessionId: String = "",
    val currentPhysicalCash: Long = 0L,
    val expectedCashAmount: Long = 0L,
    val correctedPhysicalCashRaw: String = "",
    val reason: String = "",
    val idempotencyKey: String = "",
    val errorMessage: String? = null
) {
    val parsedCorrectedPhysicalCash: Long?
        get() = correctedPhysicalCashRaw.trim().takeIf { it.isNotEmpty() }?.toLongOrNull()

    val previewNewVariance: Long?
        get() = parsedCorrectedPhysicalCash?.let { it - expectedCashAmount }
}

data class T10CashUiState(
    val session: SessionContext,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val banner: T10Banner? = null,
    val activeState: ActiveCashSessionState? = null,
    val selectedSummary: CashSessionSummary? = null,
    val sessionHistory: List<CashSessionSummary> = emptyList(),
    val openingCashRaw: String = "0",
    val openingIdempotencyKey: String? = null,
    val showMovementDialog: Boolean = false,
    val movementForm: CashMovementFormState = CashMovementFormState(),
    val showCloseDialog: Boolean = false,
    val closeForm: CloseCashSessionFormState = CloseCashSessionFormState(),
    val showOwnerCorrectionDialog: Boolean = false,
    val ownerCorrectionForm: OwnerCorrectionFormState = OwnerCorrectionFormState()
) {
    val isOwner: Boolean
        get() = session.role == UserRole.OWNER

    val canManageOwnSession: Boolean
        get() = session.hasPermission(CashSessionConstants.PERMISSION_MANAGE_OWN_CASH_SESSION)

    val canRecordMovement: Boolean
        get() = session.hasPermission(CashSessionConstants.PERMISSION_RECORD_CASH_MOVEMENT)

    val canOwnerCorrect: Boolean
        get() = isOwner && session.hasPermission(CashSessionConstants.PERMISSION_ADJUST_CASH_SESSION)

    val ownActiveSummary: CashSessionSummary?
        get() = activeState?.ownActiveSession

    val hasOpenDialog: Boolean
        get() = showMovementDialog || showCloseDialog || showOwnerCorrectionDialog
}
