package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.CashMovementEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundPaymentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementDirection
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionConstants
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionStatus
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.history.TransactionHistoryConstants
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.refund.ComputedRefundLine
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundInput
import com.sumberbarokah.posparfumrefill.domain.refund.OpenCashSessionOption
import com.sumberbarokah.posparfumrefill.domain.refund.RefundCalculator
import com.sumberbarokah.posparfumrefill.domain.refund.RefundConstants
import com.sumberbarokah.posparfumrefill.domain.refund.RefundRecord
import com.sumberbarokah.posparfumrefill.domain.refund.RefundRepository
import com.sumberbarokah.posparfumrefill.domain.refund.RefundStatus
import com.sumberbarokah.posparfumrefill.domain.refund.RefundableLineSummary
import com.sumberbarokah.posparfumrefill.domain.refund.RefundableTransactionDetail
import com.sumberbarokah.posparfumrefill.domain.refund.SaleTransactionListItem
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Implementasi Room atomik untuk T11 — Refund OWNER (penuh & sebagian).
 *
 * Jaminan:
 * - Isolasi ketat per `session.tenantId`.
 * - Hanya OWNER aktif dengan izin `CREATE_REFUND` dapat membuat refund (diverifikasi live di DB).
 * - Seluruh nominal refund dihitung dari snapshot `sale_line` (tidak pernah dari nominal bebas).
 * - Pembayaran refund `CASH` wajib memakai sesi kasir `OPEN` tenant aktif yang dipilih OWNER,
 *   dan dicatat sebagai `cash_movement` (`OUT`, `REFUND_CASH`, `REFUND_PAYMENT`, `ref = refund_payment.id`)
 *   agar sinkron & terdeduplikasi dengan `CashSessionCalculator` T10.
 * - Restock fisik hanya berlaku untuk `BOTTLE`/`PERFUME_BAG`/`ACCESSORY` yang diterima & layak jual,
 *   melalui `inventory_ledger` (`REFUND_RETURN`) dan pemulihan batch asal secara atomik tanpa restock ganda.
 * - Transaksi, payment, dan ledger asal tidak pernah diubah/dihapus; hanya `sale_transaction.status` yang diperbarui.
 */
class RoomRefundRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    internal val onBeforeCommitHookForTest: (suspend (stageTag: String) -> Unit)? = null,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null }
) : RefundRepository {

    private class AbortRefundFailure(val failure: DomainResult.Failure) : RuntimeException(failure.safeMessage)

    private val writeMutex = Mutex()
    private val refundDao get() = database.refundDao()
    private val checkoutDao get() = database.checkoutDao()
    private val cashSessionDao get() = database.cashSessionDao()
    private val stockDao get() = database.catalogStockCoreDao()
    private val tenantDao get() = database.tenantCoreDao()
    private val onboardingDao get() = database.onboardingLicenseDao()
    private val promoLoyaltyRepo by lazy {
        RoomPromotionLoyaltyRepository(
            database = database,
            clockProvider = clockProvider,
            idGenerator = idGenerator
        )
    }

    override suspend fun listSaleTransactions(
        session: SessionContext,
        limit: Int
    ): DomainResult<List<SaleTransactionListItem>> = try {
        val tenantId = session.tenantId.value
        val guard = requireLiveUserLocked(session, requireOwner = false)
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val transactions = refundDao.getRecentSaleTransactions(tenantId, limit)
            if (transactions.isEmpty()) {
                DomainResult.Success(emptyList())
            } else {
                val txIds = transactions.map { it.id }
                val refundsByTx = refundDao.getRefundsForTransactions(tenantId, txIds)
                    .filter { it.isNonVoided() }
                    .groupBy { it.transactionId }
                val items = transactions.map { tx ->
                    val saleLines = checkoutDao.getSaleLinesByTransaction(tenantId, tx.id)
                    val payments = checkoutDao.getPaymentsByTransaction(tenantId, tx.id)
                    val totalPaid = payments.sumOf { it.amount }
                    val totalRefunded = refundsByTx[tx.id].orEmpty().sumOf { it.totalAmount }
                    SaleTransactionListItem(
                        transactionId = tx.id,
                        transactionNumber = tx.transactionNumber,
                        status = SaleTransactionStatus.fromRaw(tx.status) ?: SaleTransactionStatus.SETTLED,
                        cashierNameSnapshot = tx.cashierNameSnapshot,
                        customerNameSnapshot = tx.customerNameSnapshot,
                        grossTotal = Rupiah(tx.grossTotal),
                        discountTotal = Rupiah(tx.discountTotal),
                        grandTotal = Rupiah(tx.grandTotal),
                        totalRefunded = Rupiah(totalRefunded),
                        remainingRefundableAmount = Rupiah((totalPaid - totalRefunded).coerceAtLeast(0L)),
                        settledAtEpochMillis = tx.settledAt,
                        itemCount = saleLines.sumOf { it.quantity },
                        paymentMethods = payments.mapNotNull { PaymentMethod.fromRaw(it.method) }.distinct()
                    )
                }
                DomainResult.Success(items)
            }
        }
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca riwayat transaksi."
        )
    }

    override suspend fun getRefundableTransactionDetail(
        session: SessionContext,
        transactionId: String
    ): DomainResult<RefundableTransactionDetail> = try {
        val tenantId = session.tenantId.value
        val guard = requireLiveUserLocked(session, requireOwner = false)
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val tx = refundDao.getSaleTransactionById(tenantId, transactionId)
                ?: return DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Transaksi tidak ditemukan pada toko aktif."
                )
            val saleLines = checkoutDao.getSaleLinesByTransaction(tenantId, tx.id)
            val saleLinesById = saleLines.associateBy { it.id }
            val originalPayments = checkoutDao.getPaymentsByTransaction(tenantId, tx.id)
            val discountApps = checkoutDao.getDiscountApplicationsByTransaction(tenantId, tx.id)

            val allRefunds = refundDao.getRefundsForTransaction(tenantId, tx.id)
            val nonVoidedIds = allRefunds.filter { it.isNonVoided() }.map { it.id }.toSet()
            val allRefundIds = allRefunds.map { it.id }
            val allRefundLines = if (allRefundIds.isNotEmpty()) {
                refundDao.getRefundLinesByRefundIds(tenantId, allRefundIds)
            } else {
                emptyList()
            }
            val allRefundPayments = if (allRefundIds.isNotEmpty()) {
                refundDao.getRefundPaymentsByRefundIds(tenantId, allRefundIds)
            } else {
                emptyList()
            }

            val priorByLine = aggregatePriorRefundLines(nonVoidedIds, allRefundLines)
            val usersById = tenantDao.getAllUsersByTenant(tenantId).associateBy { it.id }
            val txStatus = SaleTransactionStatus.fromRaw(tx.status) ?: SaleTransactionStatus.SETTLED

            val totalPaid = originalPayments.sumOf { it.amount }
            val totalAlreadyRefunded = allRefunds.filter { it.isNonVoided() }.sumOf { it.totalAmount }

            val lineSummaries = saleLines.map { line ->
                val prior = priorByLine[line.id]
                val itemType = parseRefundSaleItemType(line.itemType)
                val refundedQty = prior?.refundedQuantity ?: 0
                val refundedDisc = prior?.refundedDiscount ?: 0L
                val refundedAmt = prior?.refundedAmount ?: 0L
                val restockedQty = prior?.restockedQuantity ?: 0
                val remQty = (line.quantity - refundedQty).coerceAtLeast(0)
                val physicalReturnable = RefundCalculator.isPhysicalReturnable(itemType)
                RefundableLineSummary(
                    saleLineId = line.id,
                    lineOrder = line.lineOrder,
                    itemType = itemType,
                    itemNameSnapshot = line.itemNameSnapshot,
                    unitType = parseRefundUnitType(line.unitType),
                    originalQuantity = line.quantity,
                    unitPriceSnapshot = Rupiah(line.unitPriceSnapshot),
                    subtotalSnapshot = Rupiah(line.subtotal),
                    discountAllocatedSnapshot = Rupiah(line.discountAllocated),
                    netTotalSnapshot = Rupiah(line.netTotal),
                    alreadyRefundedQuantity = refundedQty,
                    alreadyRefundedDiscount = Rupiah(refundedDisc),
                    alreadyRefundedAmount = Rupiah(refundedAmt),
                    alreadyRestockedQuantity = restockedQty,
                    remainingRefundableQuantity = remQty,
                    remainingDiscountSnapshot = Rupiah((line.discountAllocated - refundedDisc).coerceAtLeast(0L)),
                    remainingRefundableAmount = Rupiah((line.netTotal - refundedAmt).coerceAtLeast(0L)),
                    remainingRestockableQuantity = if (physicalReturnable) {
                        (line.quantity - restockedQty).coerceAtLeast(0)
                    } else {
                        0
                    },
                    isPhysicalReturnable = physicalReturnable
                )
            }

            val refundHistory = allRefunds.map { r ->
                r.toDomainRecord(
                    transactionNumber = tx.transactionNumber,
                    updatedTransactionStatus = txStatus,
                    lines = allRefundLines.filter { it.refundId == r.id },
                    saleLinesById = saleLinesById,
                    payments = allRefundPayments.filter { it.refundId == r.id },
                    usersById = usersById,
                    isIdempotentReplay = false
                )
            }

            DomainResult.Success(
                RefundableTransactionDetail(
                    transactionId = tx.id,
                    transactionNumber = tx.transactionNumber,
                    status = txStatus,
                    storeNameSnapshot = tx.storeNameSnapshot,
                    storeAddressSnapshot = tx.storeAddressSnapshot,
                    storePhoneSnapshot = tx.storePhoneSnapshot,
                    cashierNameSnapshot = tx.cashierNameSnapshot,
                    customerMemberNumberSnapshot = tx.customerMemberNumberSnapshot,
                    customerNameSnapshot = tx.customerNameSnapshot,
                    customerContactSnapshot = tx.customerContactSnapshot,
                    grossTotal = Rupiah(tx.grossTotal),
                    discountTotal = Rupiah(tx.discountTotal),
                    grandTotal = Rupiah(tx.grandTotal),
                    totalOriginalPaid = Rupiah(totalPaid),
                    totalAlreadyRefunded = Rupiah(totalAlreadyRefunded),
                    remainingRefundableAmount = Rupiah((totalPaid - totalAlreadyRefunded).coerceAtLeast(0L)),
                    settledAtEpochMillis = tx.settledAt,
                    discountPolicyNameSnapshot = discountApps.firstOrNull()?.policyNameSnapshot,
                    lines = lineSummaries,
                    originalPayments = originalPayments.map { it.toRefundDomainRecord() },
                    refundHistory = refundHistory
                )
            )
        }
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca detail transaksi."
        )
    }

    override suspend fun listOpenCashSessionsForRefund(
        session: SessionContext
    ): DomainResult<List<OpenCashSessionOption>> = try {
        val tenantId = session.tenantId.value
        val guard = requireLiveUserLocked(session, requireOwner = true)
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val usersById = tenantDao.getAllUsersByTenant(tenantId).associateBy { it.id }
            val options = cashSessionDao.getOpenSessionsByTenant(tenantId).map { cs ->
                OpenCashSessionOption(
                    sessionId = cs.id,
                    cashierUserId = UserId(cs.cashierUserId),
                    cashierName = usersById[cs.cashierUserId]?.displayName ?: cs.cashierUserId,
                    openedAtEpochMillis = cs.openedAt,
                    openingCash = Rupiah(cs.openingCash)
                )
            }
            DomainResult.Success(options)
        }
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca daftar sesi kas aktif."
        )
    }

    override suspend fun createRefund(
        session: SessionContext,
        input: CreateRefundInput
    ): DomainResult<RefundRecord> {
        val tenantId = session.tenantId.value
        val actorUserId = session.userId.value
        val cleanKey = input.idempotencyKey.trim()
        val cleanReason = input.reason.trim()
        val payloadHash = RefundPayloadHasher.computeCanonicalHash(tenantId, input)

        return writeMutex.withLock {
            try {
                var result: DomainResult<RefundRecord>? = null
                database.withTransaction {
                    val now = clockProvider.nowEpochMillis()
                    val guard = requireLiveUserLocked(session, requireOwner = true)
                    if (guard is DomainResult.Failure) {
                        result = guard
                        return@withTransaction
                    }

                    // 1. Idempotency check
                    val existingRefund = refundDao.getRefundByIdempotencyKey(tenantId, cleanKey)
                    if (existingRefund != null) {
                        val existingAudits = cashSessionDao.getAuditLogsForObjectAction(
                            tenantId = tenantId,
                            objectType = RefundConstants.AUDIT_OBJECT_REFUND,
                            objectId = existingRefund.id,
                            action = RefundConstants.AUDIT_ACTION_REFUND_CREATED
                        )
                        val recordedHash = RefundPayloadHasher.parseSummaryMap(
                            existingAudits.firstOrNull()?.changeSummary
                        )[KEY_PAYLOAD_HASH]
                        if (recordedHash != null && recordedHash != payloadHash) {
                            result = DomainResult.Failure(
                                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                                safeMessage = "Idempotency key refund sudah digunakan dengan parameter yang berbeda."
                            )
                            return@withTransaction
                        }
                        val tx = refundDao.getSaleTransactionById(tenantId, existingRefund.transactionId)
                            ?: throw AbortRefundFailure(
                                DomainResult.Failure(ErrorCode.TENANT_MISMATCH, "Transaksi asal refund tidak ditemukan.")
                            )
                        val saleLinesById = checkoutDao.getSaleLinesByTransaction(tenantId, tx.id).associateBy { it.id }
                        val existingLines = refundDao.getRefundLinesByRefundIds(tenantId, listOf(existingRefund.id))
                        val existingPayments = refundDao.getRefundPaymentsByRefundIds(tenantId, listOf(existingRefund.id))
                        val usersById = tenantDao.getAllUsersByTenant(tenantId).associateBy { it.id }
                        result = DomainResult.Success(
                            data = existingRefund.toDomainRecord(
                                transactionNumber = tx.transactionNumber,
                                updatedTransactionStatus = SaleTransactionStatus.fromRaw(tx.status)
                                    ?: SaleTransactionStatus.PARTIALLY_REFUNDED,
                                lines = existingLines,
                                saleLinesById = saleLinesById,
                                payments = existingPayments,
                                usersById = usersById,
                                isIdempotentReplay = true
                            ),
                            operationId = existingRefund.id
                        )
                        return@withTransaction
                    }

                    // 2. Load original transaction (tenant-scoped)
                    val tx = refundDao.getSaleTransactionById(tenantId, input.transactionId.trim())
                        ?: run {
                            result = DomainResult.Failure(
                                code = ErrorCode.TENANT_MISMATCH,
                                safeMessage = "Transaksi asal tidak ditemukan pada toko aktif."
                            )
                            return@withTransaction
                        }
                    val currentTxStatus = SaleTransactionStatus.fromRaw(tx.status)
                    if (currentTxStatus != SaleTransactionStatus.SETTLED &&
                        currentTxStatus != SaleTransactionStatus.PARTIALLY_REFUNDED
                    ) {
                        result = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Hanya transaksi lunas atau sebagian direfund yang dapat direfund (status: ${tx.status})."
                        )
                        return@withTransaction
                    }

                    val saleLines = checkoutDao.getSaleLinesByTransaction(tenantId, tx.id)
                    val saleLinesById = saleLines.associateBy { it.id }
                    val originalPayments = checkoutDao.getPaymentsByTransaction(tenantId, tx.id)
                    val totalOriginalPaid = originalPayments.sumOf { it.amount }

                    val priorRefunds = refundDao.getRefundsForTransaction(tenantId, tx.id).filter { it.isNonVoided() }
                    val priorRefundIds = priorRefunds.map { it.id }
                    val priorRefundLines = if (priorRefundIds.isNotEmpty()) {
                        refundDao.getRefundLinesByRefundIds(tenantId, priorRefundIds)
                    } else {
                        emptyList()
                    }
                    val totalAlreadyRefunded = priorRefunds.sumOf { it.totalAmount }
                    val priorByLine = aggregatePriorRefundLines(priorRefundIds.toSet(), priorRefundLines)

                    // 3. Plan & validate refund strictly from snapshot
                    val planRes = RefundCalculator.planRefund(
                        input = input,
                        originalLines = saleLines.map { it.toSnapshot() },
                        priorByLineId = priorByLine,
                        totalOriginalPaid = totalOriginalPaid,
                        totalAlreadyRefunded = totalAlreadyRefunded
                    )
                    if (planRes is DomainResult.Failure) {
                        result = planRes
                        return@withTransaction
                    }
                    val plan = (planRes as DomainResult.Success).data

                    // 4. Validate selected OPEN cash session if any CASH refund payment exists
                    val cashSessionId = input.cashSessionId?.trim()?.ifEmpty { null }
                    if (plan.hasCashRefund) {
                        val selectedSession = cashSessionId?.let { cashSessionDao.getCashSessionById(tenantId, it) }
                        if (selectedSession == null) {
                            result = DomainResult.Failure(
                                code = ErrorCode.TENANT_MISMATCH,
                                safeMessage = "Sesi kas yang dipilih tidak ditemukan pada toko aktif."
                            )
                            return@withTransaction
                        }
                        if (selectedSession.status != CashSessionStatus.OPEN.name) {
                            result = DomainResult.Failure(
                                code = ErrorCode.SESSION_INVALID,
                                safeMessage = "Sesi kas yang dipilih sudah ditutup. Pilih sesi kasir yang masih OPEN untuk refund tunai."
                            )
                            return@withTransaction
                        }
                    }

                    // 5. Generate refund number & insert refund header
                    val prefix = RefundPayloadHasher.formatRefundPrefix(now)
                    val existingNumbers = refundDao.getRefundNumbersByPrefix(tenantId, "$prefix%")
                    val refundNumber = RefundPayloadHasher.nextRefundNumber(prefix, existingNumbers)
                    val refundId = idGenerator()

                    val refundEntity = RefundEntity(
                        id = refundId,
                        tenantId = tenantId,
                        transactionId = tx.id,
                        refundNumber = refundNumber,
                        totalAmount = plan.totalAmount,
                        reason = cleanReason,
                        requestedBy = actorUserId,
                        approvedBy = actorUserId,
                        refundedAt = now,
                        status = RefundStatus.COMPLETED.name,
                        idempotencyKey = cleanKey
                    )
                    refundDao.insertRefund(refundEntity)

                    // 6. Insert refund_line & apply approved physical restock atomically
                    val insertedLines = ArrayList<RefundLineEntity>(plan.lines.size)
                    var restockTotalUnits = 0
                    for (linePlan in plan.lines) {
                        val refundLineId = idGenerator()
                        val lineEntity = RefundLineEntity(
                            id = refundLineId,
                            tenantId = tenantId,
                            refundId = refundId,
                            saleLineId = linePlan.saleLineId,
                            quantity = linePlan.quantity,
                            allocatedDiscountRefund = linePlan.allocatedDiscountRefund,
                            refundAmount = linePlan.refundAmount,
                            restockQuantity = linePlan.restockQuantity,
                            restockApproved = if (linePlan.restockApproved) 1 else 0
                        )
                        refundDao.insertRefundLine(lineEntity)
                        insertedLines += lineEntity

                        if (linePlan.restockApproved && linePlan.restockQuantity > 0) {
                            val origSaleLine = saleLinesById.getValue(linePlan.saleLineId)
                            restockPhysicalLineLocked(
                                tenantId = tenantId,
                                actorUserId = actorUserId,
                                refundNumber = refundNumber,
                                refundLineId = refundLineId,
                                linePlan = linePlan,
                                origSaleLine = origSaleLine,
                                reason = cleanReason,
                                occurredAt = now
                            )
                            restockTotalUnits += linePlan.restockQuantity
                        }
                    }

                    // 7. Insert refund_payment & record OUT REFUND_CASH movement for CASH refunds
                    val insertedPayments = ArrayList<RefundPaymentEntity>(input.payments.size)
                    for (pay in input.payments) {
                        val paymentId = idGenerator()
                        val payEntity = RefundPaymentEntity(
                            id = paymentId,
                            tenantId = tenantId,
                            refundId = refundId,
                            method = pay.method.name,
                            amount = pay.amount.amount,
                            referenceNote = pay.referenceNote?.trim()?.ifEmpty { null },
                            recordedAt = now
                        )
                        refundDao.insertRefundPayment(payEntity)
                        insertedPayments += payEntity

                        if (pay.method == PaymentMethod.CASH && pay.amount.amount > 0L) {
                            val targetSessionId = cashSessionId
                                ?: throw AbortRefundFailure(
                                    DomainResult.Failure(
                                        code = ErrorCode.FIELD_REQUIRED,
                                        safeMessage = "Sesi kas OPEN wajib dipilih untuk refund tunai."
                                    )
                                )
                            cashSessionDao.insertCashMovement(
                                CashMovementEntity(
                                    id = idGenerator(),
                                    tenantId = tenantId,
                                    cashSessionId = targetSessionId,
                                    direction = CashMovementDirection.OUT.name,
                                    category = CashMovementCategory.REFUND_CASH.name,
                                    amount = pay.amount.amount,
                                    reason = "Refund $refundNumber (${tx.transactionNumber}): $cleanReason",
                                    actorUserId = actorUserId,
                                    approvedBy = actorUserId,
                                    occurredAt = now,
                                    referenceType = CashSessionConstants.REF_TYPE_REFUND_PAYMENT,
                                    referenceId = paymentId
                                )
                            )
                        }
                    }

                    // 8. Update original transaction status ONLY (amounts/snapshots untouched)
                    refundDao.updateSaleTransactionStatus(
                        tenantId = tenantId,
                        transactionId = tx.id,
                        status = plan.updatedTransactionStatus.name
                    )

                    // 8b. T17: Balik poin loyalitas secara proporsional & balik kunjungan/reward BISI pada full refund
                    promoLoyaltyRepo.reverseLoyaltyForRefundLocked(
                        tx = tx,
                        refundId = refundId,
                        refundAmountRupiah = plan.totalAmount,
                        previousRefundedTotalRupiah = totalAlreadyRefunded,
                        isFullRefund = plan.updatedTransactionStatus == SaleTransactionStatus.REFUNDED,
                        actorUserId = actorUserId,
                        reason = cleanReason,
                        nowEpochMillis = now
                    )

                    // 9. Append hash-chained audit log
                    val summaryText = buildString {
                        append("refund_number=").append(refundNumber)
                        append(";transaction_id=").append(tx.id)
                        append(";total_amount=").append(plan.totalAmount)
                        append(";status=").append(plan.updatedTransactionStatus.name)
                        append(";restocked_units=").append(restockTotalUnits)
                        if (cashSessionId != null && plan.hasCashRefund) {
                            append(";cash_session_id=").append(cashSessionId)
                        }
                        append(";").append(KEY_PAYLOAD_HASH).append("=").append(payloadHash)
                    }
                    AuditHashChain.append(
                        dao = onboardingDao,
                        tenantId = tenantId,
                        actorUserId = actorUserId,
                        action = RefundConstants.AUDIT_ACTION_REFUND_CREATED,
                        objectType = RefundConstants.AUDIT_OBJECT_REFUND,
                        objectId = refundId,
                        reason = cleanReason,
                        changeSummary = summaryText,
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    onBeforeCommitHookForTest?.invoke("REFUND_COMMIT:$refundId")

                    val usersById = tenantDao.getAllUsersByTenant(tenantId).associateBy { it.id }
                    result = DomainResult.Success(
                        data = refundEntity.toDomainRecord(
                            transactionNumber = tx.transactionNumber,
                            updatedTransactionStatus = plan.updatedTransactionStatus,
                            lines = insertedLines,
                            saleLinesById = saleLinesById,
                            payments = insertedPayments,
                            usersById = usersById,
                            isIdempotentReplay = false
                        ),
                        operationId = refundId
                    )
                }
                result ?: DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal memproses refund."
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: AbortRefundFailure) {
                ex.failure
            } catch (_: SQLiteFullException) {
                DomainResult.Failure(
                    code = ErrorCode.STORAGE_FULL,
                    safeMessage = "Penyimpanan perangkat penuh. Refund dibatalkan.",
                    retryable = true
                )
            } catch (_: SQLiteConstraintException) {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Refund ditolak karena melanggar aturan integritas database."
                )
            } catch (_: SQLiteException) {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyimpan data refund ke database lokal.",
                    retryable = true
                )
            }
        }
    }

    private suspend fun restockPhysicalLineLocked(
        tenantId: String,
        actorUserId: String,
        refundNumber: String,
        refundLineId: String,
        linePlan: ComputedRefundLine,
        origSaleLine: SaleLineEntity,
        reason: String,
        occurredAt: Long
    ) {
        val saleLedgers = stockDao.getInventoryLedgersByReference(
            tenantId = tenantId,
            referenceType = RoomCheckoutRepository.REFERENCE_TYPE_SALE_LINE,
            referenceId = origSaleLine.id
        ).filter { it.movementType == "SALE_OUT" && it.quantityDelta < 0 }

        if (saleLedgers.isEmpty()) {
            throw AbortRefundFailure(
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Histori pengeluaran stok untuk '${origSaleLine.itemNameSnapshot}' tidak ditemukan sehingga tidak dapat direstock otomatis."
                )
            )
        }

        val allocations = stockDao.getStockBatchAllocationsByLedgers(
            tenantId = tenantId,
            ledgerIds = saleLedgers.map { it.id }
        )
        if (allocations.isEmpty()) {
            throw AbortRefundFailure(
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Alokasi batch asal untuk '${origSaleLine.itemNameSnapshot}' tidak ditemukan."
                )
            )
        }

        val inventoryItemId = saleLedgers.first().inventoryItemId
        val priorRefundLines = refundDao.getRefundLinesBySaleLine(tenantId, origSaleLine.id)
            .filter { it.id != refundLineId && it.restockApproved == 1 }
        val priorRestockedByBatch = mutableMapOf<String, Int>()
        for (prevLine in priorRefundLines) {
            val prevLedgers = stockDao.getInventoryLedgersByReference(
                tenantId = tenantId,
                referenceType = RefundConstants.REF_TYPE_REFUND_LINE,
                referenceId = prevLine.id
            ).filter { it.movementType == RefundConstants.LEDGER_MOVEMENT_REFUND_RETURN && it.quantityDelta > 0 }
            for (pl in prevLedgers) {
                val bId = pl.batchId ?: continue
                priorRestockedByBatch[bId] = (priorRestockedByBatch[bId] ?: 0) + pl.quantityDelta
            }
        }

        var remainingToRestore = linePlan.restockQuantity
        for (alloc in allocations.asReversed()) {
            if (remainingToRestore <= 0) break
            val alreadyOnBatch = priorRestockedByBatch[alloc.batchId] ?: 0
            val consumedOnBatch = (alloc.quantity - alreadyOnBatch).coerceAtLeast(0)
            if (consumedOnBatch <= 0) {
                priorRestockedByBatch[alloc.batchId] = (alreadyOnBatch - alloc.quantity).coerceAtLeast(0)
                continue
            }
            val restoreQty = minOf(remainingToRestore, consumedOnBatch)
            val batch = stockDao.getInventoryBatch(tenantId, alloc.batchId)
                ?: throw AbortRefundFailure(
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Batch stok asal tidak ditemukan untuk '${origSaleLine.itemNameSnapshot}'."
                    )
                )

            val newRemainingQty = batch.remainingQuantity + restoreQty
            if (newRemainingQty > batch.initialQuantity) {
                throw AbortRefundFailure(
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Pengembalian stok melebihi kapasitas batch asal untuk '${origSaleLine.itemNameSnapshot}'."
                    )
                )
            }

            // Proportional cost recovery from original allocation (never creates negative/fictitious cost)
            val estAlreadyRestoredCost = if (alreadyOnBatch > 0) {
                RefundCalculator.computeRestockCostAllocation(
                    remainingAllocationCost = alloc.allocatedCostTotal,
                    remainingAllocationQty = alloc.quantity,
                    restoreQty = minOf(alreadyOnBatch, alloc.quantity)
                )
            } else {
                0L
            }
            val remainingAllocCost = (alloc.allocatedCostTotal - estAlreadyRestoredCost).coerceAtLeast(0L)
            val restoreCost = RefundCalculator.computeRestockCostAllocation(
                remainingAllocationCost = remainingAllocCost,
                remainingAllocationQty = consumedOnBatch,
                restoreQty = restoreQty
            )
            val newRemainingCost = (batch.remainingAcquisitionCostTotal + restoreCost).coerceAtLeast(0L)

            val updated = stockDao.updateInventoryBatchCorrectionOptimistic(
                tenantId = tenantId,
                batchId = batch.id,
                expectedRemainingQuantity = batch.remainingQuantity,
                expectedRemainingAcquisitionCostTotal = batch.remainingAcquisitionCostTotal,
                newRemainingQuantity = newRemainingQty,
                newRemainingAcquisitionCostTotal = newRemainingCost
            )
            if (updated != 1) {
                throw AbortRefundFailure(
                    DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Konflik pembaruan batch stok saat restock refund. Silakan coba kembali.",
                        retryable = true
                    )
                )
            }

            stockDao.insertInventoryLedger(
                InventoryLedgerEntity(
                    id = idGenerator(),
                    tenantId = tenantId,
                    inventoryItemId = inventoryItemId,
                    batchId = batch.id,
                    movementType = RefundConstants.LEDGER_MOVEMENT_REFUND_RETURN,
                    quantityDelta = restoreQty,
                    referenceType = RefundConstants.REF_TYPE_REFUND_LINE,
                    referenceId = refundLineId,
                    reasonCategory = RefundConstants.LEDGER_MOVEMENT_REFUND_RETURN,
                    reason = "Restock refund $refundNumber: $reason",
                    actorUserId = actorUserId,
                    occurredAt = occurredAt,
                    idempotencyKey = "t11:refund_return:$refundLineId:${batch.id}"
                )
            )
            remainingToRestore -= restoreQty
            priorRestockedByBatch[alloc.batchId] = (alreadyOnBatch - minOf(alreadyOnBatch, alloc.quantity)).coerceAtLeast(0)
        }

        if (remainingToRestore > 0) {
            throw AbortRefundFailure(
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Jumlah restock '${origSaleLine.itemNameSnapshot}' melebihi jumlah fisik yang keluar dari batch asal."
                )
            )
        }
    }

    private suspend fun requireLiveUserLocked(
        session: SessionContext,
        requireOwner: Boolean
    ): DomainResult<Unit> {
        return LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = requireOwner,
            requiredPermissions = if (requireOwner) {
                setOf(RefundConstants.PERMISSION_CREATE_REFUND)
            } else {
                setOf(TransactionHistoryConstants.PERMISSION_VIEW_TRANSACTION_HISTORY)
            },
            requiredEntitlement = if (requireOwner) {
                LicenseEntitlement.POS_TRANSACTION
            } else {
                LicenseEntitlement.VIEW_HISTORY
            },
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
    }

    companion object {
        private const val KEY_PAYLOAD_HASH = "payload_hash"
    }
}
