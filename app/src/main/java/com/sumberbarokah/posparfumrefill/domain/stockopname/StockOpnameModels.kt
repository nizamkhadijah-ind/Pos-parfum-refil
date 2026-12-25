package com.sumberbarokah.posparfumrefill.domain.stockopname

import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBatchRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentRecord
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

object StockOpnameConstants {
    const val PERMISSION_PERFORM_STOCK_OPNAME = "PERFORM_STOCK_OPNAME"
    const val PERMISSION_APPROVE_STOCK_OPNAME = "APPROVE_STOCK_OPNAME"
    const val PERMISSION_ADJUST_STOCK = "ADJUST_STOCK"
    const val PERMISSION_VIEW_COST_PRICE = "VIEW_COST_PRICE"

    const val AUDIT_OBJECT_TYPE_STOCK_OPNAME = "stock_opname"
    const val AUDIT_ACTION_STARTED = "STOCK_OPNAME_STARTED"
    const val AUDIT_ACTION_COUNTS_UPDATED = "STOCK_OPNAME_COUNTS_UPDATED"
    const val AUDIT_ACTION_COMPLETED = "STOCK_OPNAME_COMPLETED"
    const val AUDIT_ACTION_APPROVED = "STOCK_OPNAME_APPROVED"
    const val AUDIT_ACTION_REJECTED = "STOCK_OPNAME_REJECTED"
    const val AUDIT_ACTION_CANCELLED = "STOCK_OPNAME_CANCELLED"
}

/**
 * Siklus hidup stock opname (`stock_opname.status`).
 */
enum class StockOpnameStatus {
    IN_PROGRESS,
    PENDING_APPROVAL,
    APPROVED,
    REJECTED,
    CANCELLED;

    val isFinalized: Boolean
        get() = this == APPROVED || this == REJECTED || this == CANCELLED
}

data class StockOpnameRecord(
    val id: String,
    val tenantId: TenantId,
    val startedAtEpochMillis: Long,
    val completedAtEpochMillis: Long?,
    val status: StockOpnameStatus,
    val createdBy: UserId,
    val createdByName: String,
    val approvedBy: UserId?,
    val approvedByName: String?,
    val approvedAtEpochMillis: Long?,
    val reason: String
)

data class StockOpnameLineRecord(
    val id: String,
    val tenantId: TenantId,
    val stockOpnameId: String,
    val inventoryItemId: InventoryItemId,
    val itemName: String,
    val itemCategory: String,
    val unitType: UnitType,
    val systemQuantitySnapshot: Int,
    val physicalQuantity: Int?,
    val variance: Int?,
    val reconciledQuantity: Int?,
    /**
     * Delta pergerakan ledger dengan `started_at < occurred_at <= completed_at`
     * (atau sampai saat ini bila `completed_at` masih null).
     */
    val ledgerDeltaDuringCount: Long,
    /**
     * Delta pergerakan ledger setelah `completed_at` (`occurred_at > completed_at`).
     * Selalu 0 sebelum `completed_at` ditetapkan.
     */
    val ledgerDeltaAfterCompleted: Long,
    /** Saldo acuan = `systemQuantitySnapshot + ledgerDeltaDuringCount`. */
    val referenceBalanceAtCompletedAt: Long,
    /** Saldo terkini item di batch FIFO saat ini. */
    val currentSystemBalance: Long,
    /** Proyeksi saldo setelah approval = `currentSystemBalance + variance`. */
    val projectedBalanceAfterApproval: Long?,
    /** Ringkasan pergerakan ledger setelah `started_at` untuk review rekonsiliasi OWNER. */
    val postSnapshotMovements: List<InventoryLedgerRecord> = emptyList()
)

data class StockOpnameSummary(
    val opname: StockOpnameRecord,
    val totalLines: Int,
    val countedLines: Int,
    val varianceLines: Int
)

data class StockOpnameDetail(
    val opname: StockOpnameRecord,
    val lines: List<StockOpnameLineRecord>,
    val isIdempotentReplay: Boolean = false
)

data class CreateStockOpnameInput(
    val idempotencyKey: String,
    val reason: String,
    /** Opsional: bila kosong, snapshot diambil untuk seluruh item inventori aktif non-generik. */
    val inventoryItemIds: List<String> = emptyList()
)

data class StockOpnameCountEntry(
    val inventoryItemId: String,
    val physicalQuantity: Int
)

data class SaveStockOpnameCountsInput(
    val stockOpnameId: String,
    val counts: List<StockOpnameCountEntry>
)

data class CompleteStockOpnameInput(
    val stockOpnameId: String,
    val counts: List<StockOpnameCountEntry>
)

/**
 * Input persetujuan OWNER atas hasil stock opname.
 * - `positiveVarianceCostsIdr`: wajib berisi total nilai modal Rupiah (> 0) untuk
 *   setiap `inventoryItemId` yang memiliki `variance > 0`. Tidak ada nilai default/tebakan HPP.
 * - `ownerPin`: wajib diverifikasi terhadap kredensial OWNER aktif.
 */
data class ApproveStockOpnameInput(
    val idempotencyKey: String,
    val stockOpnameId: String,
    val positiveVarianceCostsIdr: Map<String, Long>,
    val approvalNote: String? = null,
    val ownerPin: CharArray
) {
    fun ownerPinCharsCopy(): CharArray = ownerPin.copyOf()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ApproveStockOpnameInput) return false
        return idempotencyKey == other.idempotencyKey &&
            stockOpnameId == other.stockOpnameId &&
            positiveVarianceCostsIdr == other.positiveVarianceCostsIdr &&
            approvalNote == other.approvalNote &&
            ownerPin.contentEquals(other.ownerPin)
    }

    override fun hashCode(): Int {
        var result = idempotencyKey.hashCode()
        result = 31 * result + stockOpnameId.hashCode()
        result = 31 * result + positiveVarianceCostsIdr.hashCode()
        result = 31 * result + (approvalNote?.hashCode() ?: 0)
        result = 31 * result + ownerPin.contentHashCode()
        return result
    }

    override fun toString(): String =
        "ApproveStockOpnameInput(idempotencyKey=$idempotencyKey, stockOpnameId=$stockOpnameId, " +
            "positiveVarianceItemCount=${positiveVarianceCostsIdr.size}, ownerPin=[REDACTED])"
}

data class StockOpnamePostedAdjustment(
    val lineId: String,
    val inventoryItemId: InventoryItemId,
    val adjustment: StockAdjustmentRecord,
    val ledger: InventoryLedgerRecord,
    val createdBatch: InventoryBatchRecord?,
    val allocations: List<StockBatchAllocationRecord>,
    val totalAllocatedCostIdr: Long?
)

data class ApproveStockOpnameResult(
    val detail: StockOpnameDetail,
    val postedAdjustments: List<StockOpnamePostedAdjustment>,
    val isIdempotentReplay: Boolean = false
)

data class RejectStockOpnameInput(
    val stockOpnameId: String,
    val reason: String
)

data class CancelStockOpnameInput(
    val stockOpnameId: String,
    val reason: String
)

interface StockOpnameRepository {
    suspend fun createStockOpname(
        actorSession: SessionContext,
        input: CreateStockOpnameInput
    ): DomainResult<StockOpnameDetail>

    suspend fun saveCounts(
        actorSession: SessionContext,
        input: SaveStockOpnameCountsInput
    ): DomainResult<StockOpnameDetail>

    suspend fun completeStockOpname(
        actorSession: SessionContext,
        input: CompleteStockOpnameInput
    ): DomainResult<StockOpnameDetail>

    suspend fun approveStockOpname(
        actorSession: SessionContext,
        input: ApproveStockOpnameInput
    ): DomainResult<ApproveStockOpnameResult>

    suspend fun rejectStockOpname(
        actorSession: SessionContext,
        input: RejectStockOpnameInput
    ): DomainResult<StockOpnameDetail>

    suspend fun cancelStockOpname(
        actorSession: SessionContext,
        input: CancelStockOpnameInput
    ): DomainResult<StockOpnameDetail>

    suspend fun getStockOpnameDetail(
        actorSession: SessionContext,
        stockOpnameId: String
    ): DomainResult<StockOpnameDetail>

    suspend fun listStockOpnames(
        actorSession: SessionContext
    ): DomainResult<List<StockOpnameSummary>>
}

object StockOpnameCalculator {
    fun computeReferenceBalance(snapshotQuantity: Int, deltaDuringCount: Long): Long =
        Math.addExact(snapshotQuantity.toLong(), deltaDuringCount)

    fun computeVariance(physicalQuantity: Int, referenceBalanceAtCompletedAt: Long): Long =
        Math.subtractExact(physicalQuantity.toLong(), referenceBalanceAtCompletedAt)

    fun computeProjectedBalance(currentBalance: Long, variance: Long): Long =
        Math.addExact(currentBalance, variance)

    fun computeIdempotencyKeyHash(rawKey: String): String =
        sha256Hex(rawKey.trim().toByteArray(StandardCharsets.UTF_8))

    fun deriveAdjustmentLedgerIdempotencyKey(
        approvalIdempotencyKeyHash: String,
        stockOpnameId: String,
        inventoryItemId: String
    ): String {
        val raw = "opn:$approvalIdempotencyKeyHash:$stockOpnameId:$inventoryItemId"
        return "opn:${sha256Hex(raw.toByteArray(StandardCharsets.UTF_8))}"
    }

    fun computeCreatePayloadHash(reason: String, itemIds: List<String>): String {
        val sortedIds = itemIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        val raw = "v1|reason=${reason.trim()}|items=${sortedIds.joinToString(",")}"
        return sha256Hex(raw.toByteArray(StandardCharsets.UTF_8))
    }

    fun computeApprovalPayloadHash(
        stockOpnameId: String,
        positiveCosts: Map<String, Long>,
        approvalNote: String?
    ): String {
        val sortedCosts = positiveCosts.entries
            .sortedBy { it.key.trim() }
            .joinToString(",") { "${it.key.trim()}=${it.value}" }
        val raw = "v1|opname=${stockOpnameId.trim()}|costs=$sortedCosts|note=${approvalNote?.trim().orEmpty()}"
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

/**
 * Validasi domain untuk hak memulai, mengisi hitung fisik, dan melihat stock opname.
 * - OWNER dengan `APPROVE_STOCK_OPNAME` selalu diizinkan.
 * - Pegawai non-OWNER wajib memiliki izin eksplisit `PERFORM_STOCK_OPNAME` (tidak diberikan default).
 */
fun checkStockOpnamePerformSession(session: SessionContext): DomainResult<Unit> {
    val auth = session.requireAuthenticated()
    if (auth is DomainResult.Failure) return auth

    val isOwnerWithApprove = session.role == UserRole.OWNER &&
        session.hasPermission(StockOpnameConstants.PERMISSION_APPROVE_STOCK_OPNAME)
    val isDelegatedStaff = session.hasPermission(StockOpnameConstants.PERMISSION_PERFORM_STOCK_OPNAME)
    if (isOwnerWithApprove || isDelegatedStaff) {
        return DomainResult.Success(Unit)
    }
    return DomainResult.Failure(
        code = ErrorCode.PERMISSION_DENIED,
        safeMessage = "Anda tidak memiliki izin untuk menjalankan atau melihat stock opname.",
        retryable = false
    )
}

/**
 * Validasi domain khusus persetujuan/penolakan stock opname (OWNER-only).
 */
fun checkStockOpnameApproveSession(session: SessionContext): DomainResult<Unit> {
    val auth = session.requireAuthenticated()
    if (auth is DomainResult.Failure) return auth

    val roleCheck = session.requireRole(UserRole.OWNER)
    if (roleCheck is DomainResult.Failure) return roleCheck

    val approveCheck = session.requirePermission(StockOpnameConstants.PERMISSION_APPROVE_STOCK_OPNAME)
    if (approveCheck is DomainResult.Failure) return approveCheck

    return session.requirePermission(StockOpnameConstants.PERMISSION_ADJUST_STOCK)
}
