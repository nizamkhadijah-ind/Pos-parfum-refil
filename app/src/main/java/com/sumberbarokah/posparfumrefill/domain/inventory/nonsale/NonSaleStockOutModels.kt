package com.sumberbarokah.posparfumrefill.domain.inventory.nonsale

import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.StockBatchAllocationRecord
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

object NonSaleStockOutConstants {
    const val PERMISSION_REQUEST_NON_SALE_STOCK_OUT = "REQUEST_NON_SALE_STOCK_OUT"
    const val PERMISSION_APPROVE_NON_SALE_STOCK_OUT = "APPROVE_NON_SALE_STOCK_OUT"
    const val PERMISSION_VIEW_COST_PRICE = "VIEW_COST_PRICE"

    const val MOVEMENT_TYPE_NON_SALE_OUT = "NON_SALE_OUT"
    const val REFERENCE_TYPE_NON_SALE_STOCK_OUT = "NON_SALE_STOCK_OUT"

    const val AUDIT_OBJECT_TYPE_NON_SALE_STOCK_OUT = "non_sale_stock_out"
    const val AUDIT_ACTION_REQUESTED = "NON_SALE_STOCK_OUT_REQUESTED"
    const val AUDIT_ACTION_APPROVED = "NON_SALE_STOCK_OUT_APPROVED"
    const val AUDIT_ACTION_REJECTED = "NON_SALE_STOCK_OUT_REJECTED"
}

/**
 * Kategori pengeluaran stok non-penjualan sesuai PRD Bagian 5.2 & T18.
 */
enum class NonSaleStockOutCategory(val displayLabel: String) {
    DAMAGED_SPILL("Rusak / Tumpah"),
    OPERATIONAL("Operasional"),
    SAMPLE_TESTER("Sampel / Tester"),
    LOST("Hilang"),
    OTHER("Lainnya")
}

/**
 * Status alur persetujuan non-sale stock out (diturunkan dari kolom schema `approved_by`/`ledger_id` + `audit_log` reject).
 */
enum class NonSaleStockOutStatus {
    PENDING_APPROVAL,
    APPROVED,
    REJECTED
}

data class NonSaleStockOutRecord(
    val id: String,
    val tenantId: TenantId,
    val inventoryItemId: InventoryItemId,
    val itemName: String,
    val itemCategory: String,
    val unitType: UnitType,
    val quantity: Int,
    val reasonCategory: NonSaleStockOutCategory,
    val reasonDetail: String,
    val requestedBy: UserId,
    val requestedByName: String,
    val approvedBy: UserId?,
    val approvedByName: String?,
    val approvedAtEpochMillis: Long?,
    val ledgerId: String?,
    val status: NonSaleStockOutStatus,
    val rejectionReason: String? = null,
    val totalAllocatedCostIdr: Long? = null
)

data class RequestNonSaleStockOutInput(
    val idempotencyKey: String,
    val inventoryItemId: String,
    val quantity: Int,
    val reasonCategory: NonSaleStockOutCategory,
    val reasonDetail: String
)

data class ApproveNonSaleStockOutInput(
    val idempotencyKey: String,
    val nonSaleStockOutId: String,
    val ownerPin: CharArray
) {
    fun ownerPinCharsCopy(): CharArray = ownerPin.copyOf()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ApproveNonSaleStockOutInput) return false
        return idempotencyKey == other.idempotencyKey &&
            nonSaleStockOutId == other.nonSaleStockOutId &&
            ownerPin.contentEquals(other.ownerPin)
    }

    override fun hashCode(): Int {
        var result = idempotencyKey.hashCode()
        result = 31 * result + nonSaleStockOutId.hashCode()
        result = 31 * result + ownerPin.contentHashCode()
        return result
    }

    override fun toString(): String =
        "ApproveNonSaleStockOutInput(idempotencyKey=$idempotencyKey, nonSaleStockOutId=$nonSaleStockOutId, ownerPin=[REDACTED])"
}

/**
 * Input langsung oleh OWNER: membuat pengajuan sekaligus menyetujui & memposting ledger NON_SALE_OUT atomik.
 */
data class RecordNonSaleStockOutInput(
    val idempotencyKey: String,
    val inventoryItemId: String,
    val quantity: Int,
    val reasonCategory: NonSaleStockOutCategory,
    val reasonDetail: String,
    val ownerPin: CharArray
) {
    fun ownerPinCharsCopy(): CharArray = ownerPin.copyOf()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RecordNonSaleStockOutInput) return false
        return idempotencyKey == other.idempotencyKey &&
            inventoryItemId == other.inventoryItemId &&
            quantity == other.quantity &&
            reasonCategory == other.reasonCategory &&
            reasonDetail == other.reasonDetail &&
            ownerPin.contentEquals(other.ownerPin)
    }

    override fun hashCode(): Int {
        var result = idempotencyKey.hashCode()
        result = 31 * result + inventoryItemId.hashCode()
        result = 31 * result + quantity
        result = 31 * result + reasonCategory.hashCode()
        result = 31 * result + reasonDetail.hashCode()
        result = 31 * result + ownerPin.contentHashCode()
        return result
    }

    override fun toString(): String =
        "RecordNonSaleStockOutInput(idempotencyKey=$idempotencyKey, inventoryItemId=$inventoryItemId, " +
            "quantity=$quantity, reasonCategory=$reasonCategory, ownerPin=[REDACTED])"
}

data class RejectNonSaleStockOutInput(
    val nonSaleStockOutId: String,
    val reason: String
)

data class NonSaleStockOutPostResult(
    val record: NonSaleStockOutRecord,
    val ledger: InventoryLedgerRecord,
    val allocations: List<StockBatchAllocationRecord>,
    val totalAllocatedCostIdr: Long?,
    val stockBalanceBefore: Long,
    val stockBalanceAfter: Long,
    val isIdempotentReplay: Boolean = false
)

interface NonSaleStockOutRepository {
    suspend fun requestNonSaleStockOut(
        actorSession: SessionContext,
        input: RequestNonSaleStockOutInput
    ): DomainResult<NonSaleStockOutRecord>

    suspend fun approveNonSaleStockOut(
        actorSession: SessionContext,
        input: ApproveNonSaleStockOutInput
    ): DomainResult<NonSaleStockOutPostResult>

    suspend fun recordAndApproveNonSaleStockOut(
        actorSession: SessionContext,
        input: RecordNonSaleStockOutInput
    ): DomainResult<NonSaleStockOutPostResult>

    suspend fun rejectNonSaleStockOut(
        actorSession: SessionContext,
        input: RejectNonSaleStockOutInput
    ): DomainResult<NonSaleStockOutRecord>

    suspend fun listNonSaleStockOuts(
        actorSession: SessionContext
    ): DomainResult<List<NonSaleStockOutRecord>>
}

object NonSaleStockOutHasher {
    fun computeIdempotencyKeyHash(rawKey: String): String =
        sha256Hex(rawKey.trim().toByteArray(StandardCharsets.UTF_8))

    fun deriveLedgerIdempotencyKey(rawKey: String): String =
        "nso:${computeIdempotencyKeyHash(rawKey)}"

    fun computeRequestPayloadHash(
        inventoryItemId: String,
        quantity: Int,
        category: NonSaleStockOutCategory,
        reasonDetail: String
    ): String {
        val raw = "v1|item=${inventoryItemId.trim()}|qty=$quantity|cat=${category.name}|reason=${reasonDetail.trim()}"
        return sha256Hex(raw.toByteArray(StandardCharsets.UTF_8))
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = CharArray(digest.size * 2)
        val alphabet = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hex[i * 2] = alphabet[v ushr 4]
            hex[i * 2 + 1] = alphabet[v and 0x0F]
        }
        return String(hex)
    }
}

fun checkNonSaleRequestSession(session: SessionContext): DomainResult<Unit> {
    val auth = session.requireAuthenticated()
    if (auth is DomainResult.Failure) return auth

    val isOwner = session.role == UserRole.OWNER &&
        session.hasPermission(NonSaleStockOutConstants.PERMISSION_APPROVE_NON_SALE_STOCK_OUT)
    val isDelegated = session.hasPermission(NonSaleStockOutConstants.PERMISSION_REQUEST_NON_SALE_STOCK_OUT)
    if (isOwner || isDelegated) {
        return DomainResult.Success(Unit)
    }
    return DomainResult.Failure(
        code = ErrorCode.PERMISSION_DENIED,
        safeMessage = "Anda tidak memiliki izin untuk mengajukan pengeluaran stok non-penjualan.",
        retryable = false
    )
}

fun checkNonSaleApproveSession(session: SessionContext): DomainResult<Unit> {
    val auth = session.requireAuthenticated()
    if (auth is DomainResult.Failure) return auth

    val roleCheck = session.requireRole(UserRole.OWNER)
    if (roleCheck is DomainResult.Failure) return roleCheck

    return session.requirePermission(NonSaleStockOutConstants.PERMISSION_APPROVE_NON_SALE_STOCK_OUT)
}
