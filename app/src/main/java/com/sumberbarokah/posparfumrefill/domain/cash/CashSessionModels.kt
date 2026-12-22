package com.sumberbarokah.posparfumrefill.domain.cash

import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole

object CashSessionConstants {
    const val PERMISSION_MANAGE_OWN_CASH_SESSION = "MANAGE_OWN_CASH_SESSION"
    const val PERMISSION_RECORD_CASH_MOVEMENT = "RECORD_CASH_MOVEMENT"
    const val PERMISSION_ADJUST_CASH_SESSION = "ADJUST_CASH_SESSION"

    const val REF_TYPE_PAYMENT = "PAYMENT"
    const val REF_TYPE_REFUND_PAYMENT = "REFUND_PAYMENT"
    const val REF_TYPE_MANUAL_IDEMPOTENCY = "CASH_MOVEMENT_IDEMPOTENCY"

    const val AUDIT_ACTION_SESSION_OPENED = "CASH_SESSION_OPENED"
    const val AUDIT_ACTION_MOVEMENT_RECORDED = "CASH_MOVEMENT_RECORDED"
    const val AUDIT_ACTION_SESSION_CLOSED = "CASH_SESSION_CLOSED"
    const val AUDIT_ACTION_OWNER_CORRECTION = "CASH_SESSION_OWNER_CORRECTION"
}

enum class CashSessionStatus {
    OPEN,
    CLOSED;

    companion object {
        fun fromRaw(raw: String?): CashSessionStatus? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class CashMovementDirection {
    IN,
    OUT;

    companion object {
        fun fromRaw(raw: String?): CashMovementDirection? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class CashMovementCategory(
    val labelId: String,
    val defaultDirection: CashMovementDirection?,
    val isManualSelectable: Boolean
) {
    SALE_CASH("Penjualan Tunai", CashMovementDirection.IN, false),
    REFUND_CASH("Refund Tunai", CashMovementDirection.OUT, false),
    ADDITIONAL_CAPITAL("Tambah Modal Kas", CashMovementDirection.IN, true),
    OPERATIONAL_EXPENSE("Biaya Operasional Kecil", CashMovementDirection.OUT, true),
    OWNER_WITHDRAWAL("Setor / Ambil Pemilik", CashMovementDirection.OUT, true),
    OTHER_IN("Pemasukan Lainnya", CashMovementDirection.IN, true),
    OTHER_OUT("Pengeluaran Lainnya", CashMovementDirection.OUT, true);

    companion object {
        val MANUAL_IN_CATEGORIES: List<CashMovementCategory> = listOf(
            ADDITIONAL_CAPITAL,
            OTHER_IN
        )

        val MANUAL_OUT_CATEGORIES: List<CashMovementCategory> = listOf(
            OPERATIONAL_EXPENSE,
            OWNER_WITHDRAWAL,
            OTHER_OUT
        )

        fun fromRaw(raw: String?): CashMovementCategory? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

data class OpenCashSessionInput(
    val openingCash: Rupiah,
    val idempotencyKey: String? = null
)

data class RecordCashMovementInput(
    val cashSessionId: String,
    val direction: CashMovementDirection,
    val category: CashMovementCategory,
    val amount: Rupiah,
    val reason: String,
    val approvedBy: UserId? = null,
    val referenceType: String? = null,
    val referenceId: String? = null,
    val idempotencyKey: String? = null
)

data class CloseCashSessionInput(
    val cashSessionId: String,
    val physicalCash: Rupiah,
    val varianceReason: String? = null,
    val idempotencyKey: String? = null
)

data class RecordOwnerCashCorrectionInput(
    val cashSessionId: String,
    val correctedPhysicalCash: Rupiah,
    val reason: String,
    val idempotencyKey: String? = null
)

data class CashSessionRecord(
    val id: String,
    val tenantId: TenantId,
    val cashierUserId: UserId,
    val cashierName: String,
    val cashierRole: UserRole,
    val openedAtEpochMillis: Long,
    val openingCash: Rupiah,
    val closedAtEpochMillis: Long?,
    val physicalCash: Rupiah?,
    val expectedCash: Rupiah?,
    val variance: Long?,
    val varianceReason: String?,
    val status: CashSessionStatus
)

data class CashMovementRecord(
    val id: String,
    val tenantId: TenantId,
    val cashSessionId: String,
    val direction: CashMovementDirection,
    val category: CashMovementCategory,
    val amount: Rupiah,
    val reason: String,
    val actorUserId: UserId,
    val actorName: String,
    val approvedBy: UserId?,
    val approvedByName: String?,
    val occurredAtEpochMillis: Long,
    val referenceType: String?,
    val referenceId: String?
)

data class OwnerCashCorrectionRecord(
    val auditId: String,
    val cashSessionId: String,
    val actorUserId: UserId,
    val actorName: String,
    val oldPhysicalCash: Rupiah,
    val newPhysicalCash: Rupiah,
    val expectedCash: Rupiah,
    val oldVariance: Long,
    val newVariance: Long,
    val reason: String,
    val occurredAtEpochMillis: Long,
    val idempotencyKey: String? = null
)

data class CashSessionSummary(
    val session: CashSessionRecord,
    val cashSalesTotal: Rupiah,
    val transferSalesTotal: Rupiah,
    val qrisSalesTotal: Rupiah,
    val nonSaleCashInTotal: Rupiah,
    val nonSaleCashOutTotal: Rupiah,
    val cashRefundsTotal: Rupiah,
    val nonCashRefundsTotal: Rupiah,
    val expectedCash: Rupiah,
    val movements: List<CashMovementRecord>,
    val corrections: List<OwnerCashCorrectionRecord> = emptyList(),
    val isIdempotentReplay: Boolean = false
) {
    val nonCashSalesTotal: Rupiah
        get() = Rupiah(transferSalesTotal.amount + qrisSalesTotal.amount)

    val effectivePhysicalCash: Rupiah?
        get() = corrections.lastOrNull()?.newPhysicalCash ?: session.physicalCash

    val effectiveVariance: Long?
        get() = corrections.lastOrNull()?.newVariance ?: session.variance
}

data class OpenCashSessionLockInfo(
    val sessionId: String,
    val cashierUserId: UserId,
    val cashierName: String,
    val openedAtEpochMillis: Long
)

data class ActiveCashSessionState(
    val ownActiveSession: CashSessionSummary?,
    val lockingOpenSession: OpenCashSessionLockInfo?
)
