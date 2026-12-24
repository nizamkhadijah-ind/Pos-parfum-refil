package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.CartEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CashMovementEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CheckoutAttemptEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountApplicationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountPolicyEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PaymentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineServiceEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleTransactionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockBatchAllocationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockUsageApprovalEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.cart.CUSTOMER_LABEL_FREE_METHANOL_WASH
import com.sumberbarokah.posparfumrefill.domain.cart.CartMethanolWashSnapshot
import com.sumberbarokah.posparfumrefill.domain.cart.MethanolWashCalculator
import com.sumberbarokah.posparfumrefill.domain.cart.MethanolWashCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.MethanolWashConfigSnapshot
import com.sumberbarokah.posparfumrefill.domain.cart.MethanolWashLineSnapshot
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionConstants
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutAttemptStatus
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutAttemptSummary
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutPayloadHasher
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutReconciliationOutcome
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutRepository
import com.sumberbarokah.posparfumrefill.domain.checkout.DecideStockUsageApprovalInput
import com.sumberbarokah.posparfumrefill.domain.checkout.RequestStockUsageApprovalInput
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleLineComponentSummary
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleLineServiceSummary
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleLineSummary
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.checkout.SettledTransactionSummary
import com.sumberbarokah.posparfumrefill.domain.checkout.StockUsageApprovalRecord
import com.sumberbarokah.posparfumrefill.domain.checkout.StockUsageApprovalStatus
import com.sumberbarokah.posparfumrefill.domain.checkout.checkCheckoutSessionAccess
import com.sumberbarokah.posparfumrefill.domain.discount.ApplicableDiscountEvaluation
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountApplicationRecord
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountCalculator
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountCartLineInput
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountConditionsCodec
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountPolicyRecord
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.loyalty.BisiRefillAllocation
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyCalculator
import com.sumberbarokah.posparfumrefill.domain.promotion.AppliedPromotionEvaluation
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionCartLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.FifoAllocationPlan
import com.sumberbarokah.posparfumrefill.domain.inventory.FifoCostCalculator
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBatchRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.StockConsumptionMovementType
import com.sumberbarokah.posparfumrefill.domain.inventory.canViewStockCost
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.LicensePolicyEvaluator
import com.sumberbarokah.posparfumrefill.domain.license.LicenseStateRecord
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.RecipePercentage
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentRecord
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentStatus
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentValidator
import com.sumberbarokah.posparfumrefill.domain.payment.ValidatedPaymentLine
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeComponentRecord
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeVolumeAllocator
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.math.BigInteger
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Implementasi Room atomik untuk checkout T09, pembayaran (CASH/TRANSFER/QRIS & split payment),
 * konsumsi FIFO lintas komponen/botol/metanol, idempotensi checkout_attempt, rekonsiliasi
 * pasca-crash, dan persetujuan batas pemakaian bahan kasir (stock_usage_approval).
 *
 * Aturan keras:
 * - Seluruh read/write terisolasi ketat oleh `session.tenantId`.
 * - Aktor & permission berasal dari `session` + validasi ulang data aktif database.
 * - Tidak menggunakan `Float`/`Double`; seluruh Rupiah, ml, dan `unit_cost_scaled` memakai integer / `BigInteger`.
 * - Tidak mengubah konfigurasi cuci botol OWNER maupun snapshot baris keranjang yang sudah dibekukan.
 * - Gagal pada komponen apa pun membatalkan seluruh transaksi (rollback penuh).
 */
class RoomCheckoutRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    internal val onBeforeCommitHookForTest: (suspend (attemptId: String) -> Unit)? = null
) : CheckoutRepository {

    private class OptimisticStockConflictException : IllegalStateException(
        "Batch stock state changed concurrently during checkout"
    )

    private val writeMutex = Mutex()
    private val checkoutDao get() = database.checkoutDao()
    private val tenantDao get() = database.tenantCoreDao()
    private val onboardingDao get() = database.onboardingLicenseDao()
    private val t05Dao get() = database.t05CatalogRecipeDao()
    private val stockDao get() = database.catalogStockCoreDao()
    private val promoLoyaltyRepo by lazy {
        RoomPromotionLoyaltyRepository(
            database = database,
            clockProvider = clockProvider,
            idGenerator = idGenerator
        )
    }
    private val discountDao get() = database.discountDao()
    private val cashSessionDao get() = database.cashSessionDao()

    override suspend fun checkoutCart(
        session: SessionContext,
        input: CheckoutCartInput
    ): DomainResult<SettledTransactionSummary> {
        val guard = checkCheckoutSessionAccess(session)
        if (guard is DomainResult.Failure) return guard

        val tenantId = session.tenantId.value
        val actorUserId = session.userId.value
        val allowCostView = canViewStockCost(session)

        return writeMutex.withLock {
            var attemptIdForRecovery: String? = null
            try {
                // Phase 0: Check existing attempt, session/license live state, and full dry-run validation.
                val prepareResult = prepareCheckoutValidationLocked(
                    session = session,
                    input = input,
                    allowCostView = allowCostView
                )

                when (prepareResult) {
                    is PrepareCheckoutResult.ImmediateReturn -> return@withLock prepareResult.result
                    is PrepareCheckoutResult.ReadyToExecute -> {
                        val ready = prepareResult
                        attemptIdForRecovery = ready.attemptId

                        // Phase 1: Persist PROCESSING checkpoint only when creating a new attempt
                        // or retrying a previously FAILED attempt (already validated in Phase 0).
                        if (ready.updateAttemptToProcessing) {
                            database.withTransaction {
                                val nowPhase1 = clockProvider.nowEpochMillis()
                                if (ready.reusingExistingAttempt) {
                                    checkoutDao.updateAttemptStatus(
                                        tenantId = tenantId,
                                        attemptId = ready.attemptId,
                                        status = CheckoutAttemptStatus.PROCESSING.name,
                                        resultTransactionId = null,
                                        errorCode = null,
                                        updatedAt = nowPhase1
                                    )
                                } else {
                                    val attemptEntity = CheckoutAttemptEntity(
                                        id = ready.attemptId,
                                        tenantId = tenantId,
                                        cartId = ready.cart.id,
                                        idempotencyKey = input.checkoutAttemptId,
                                        payloadHash = ready.payloadHash,
                                        status = CheckoutAttemptStatus.PROCESSING.name,
                                        resultTransactionId = null,
                                        errorCode = null,
                                        createdAt = nowPhase1,
                                        updatedAt = nowPhase1
                                    )
                                    checkoutDao.insertCheckoutAttempt(attemptEntity)
                                }
                                if (ready.cart.status != RoomCartRepository.STATUS_CHECKOUT_PROCESSING) {
                                    checkoutDao.updateCartStatus(
                                        tenantId = tenantId,
                                        cartId = ready.cart.id,
                                        status = RoomCartRepository.STATUS_CHECKOUT_PROCESSING,
                                        updatedAt = nowPhase1
                                    )
                                }
                            }
                        }

                        // Optional test hook to simulate crash/interruption between PROCESSING and commit.
                        onBeforeCommitHookForTest?.invoke(ready.attemptId)

                        // Phase 2: Atomic commit of sale_transaction, lines, components, services,
                        // payments, discount_application, FIFO stock deductions, ledger, allocations, & audit.
                        val commitResult = executeAtomicCommitLocked(
                            session = session,
                            input = input,
                            ready = ready,
                            allowCostView = allowCostView
                        )

                        when (commitResult) {
                            is DomainResult.Success -> commitResult
                            is DomainResult.Failure -> {
                                markAttemptFailedAndRestoreCartSafely(
                                    tenantId = tenantId,
                                    attemptId = ready.attemptId,
                                    cartId = ready.cart.id,
                                    errorCode = commitResult.code.name
                                )
                                commitResult
                            }
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: StockPlanFailureException) {
                attemptIdForRecovery?.let { attemptId ->
                    markAttemptFailedByLookupSafely(
                        tenantId = tenantId,
                        attemptId = attemptId,
                        errorCode = ex.failure.code.name
                    )
                }
                ex.failure
            } catch (_: OptimisticStockConflictException) {
                attemptIdForRecovery?.let { attemptId ->
                    markAttemptFailedByLookupSafely(
                        tenantId = tenantId,
                        attemptId = attemptId,
                        errorCode = ErrorCode.INSUFFICIENT_STOCK.name
                    )
                }
                DomainResult.Failure(
                    code = ErrorCode.INSUFFICIENT_STOCK,
                    safeMessage = "Stok berubah saat transaksi diproses. Seluruh perubahan dibatalkan.",
                    retryable = true
                )
            } catch (_: SQLiteFullException) {
                attemptIdForRecovery?.let { attemptId ->
                    markAttemptFailedByLookupSafely(
                        tenantId = tenantId,
                        attemptId = attemptId,
                        errorCode = ErrorCode.STORAGE_FULL.name
                    )
                }
                DomainResult.Failure(
                    code = ErrorCode.STORAGE_FULL,
                    safeMessage = "Penyimpanan perangkat penuh. Checkout dibatalkan tanpa perubahan stok.",
                    retryable = true
                )
            } catch (_: SQLiteConstraintException) {
                attemptIdForRecovery?.let { attemptId ->
                    markAttemptFailedByLookupSafely(
                        tenantId = tenantId,
                        attemptId = attemptId,
                        errorCode = ErrorCode.DATABASE_WRITE_FAILED.name
                    )
                }
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Checkout melanggar aturan integritas database. Seluruh perubahan dibatalkan.",
                    retryable = false
                )
            } catch (_: SQLiteException) {
                attemptIdForRecovery?.let { attemptId ->
                    markAttemptFailedByLookupSafely(
                        tenantId = tenantId,
                        attemptId = attemptId,
                        errorCode = ErrorCode.DATABASE_WRITE_FAILED.name
                    )
                }
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyimpan transaksi ke database lokal. Seluruh perubahan dibatalkan.",
                    retryable = true
                )
            } catch (_: ArithmeticException) {
                attemptIdForRecovery?.let { attemptId ->
                    markAttemptFailedByLookupSafely(
                        tenantId = tenantId,
                        attemptId = attemptId,
                        errorCode = ErrorCode.VALIDATION_ERROR.name
                    )
                }
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Perhitungan transaksi melebihi batas maksimum sistem.",
                    retryable = false
                )
            }
        }
    }

    override suspend fun getOpenCheckoutAttemptForCart(
        session: SessionContext,
        cartId: String
    ): DomainResult<CheckoutAttemptSummary?> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth

        return try {
            val attempt = checkoutDao.getOpenAttemptsForCart(session.tenantId.value, cartId).firstOrNull()
                ?: checkoutDao.getOpenAttemptForUser(session.tenantId.value, session.userId.value)
            DomainResult.Success(attempt?.toSummary())
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memeriksa status checkout yang tertunda.",
                retryable = true
            )
        }
    }

    override suspend fun reconcileCheckoutAttempt(
        session: SessionContext,
        checkoutAttemptId: String
    ): DomainResult<CheckoutReconciliationOutcome> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        val perm = session.requirePermission(InventoryCostConstants.PERMISSION_CREATE_SALE)
        if (perm is DomainResult.Failure) return perm

        val tenantId = session.tenantId.value
        val allowCostView = canViewStockCost(session)

        return writeMutex.withLock {
            try {
                var outcome: DomainResult<CheckoutReconciliationOutcome>? = null
                database.withTransaction {
                    val liveAuth = requireLiveCheckoutState(session, clockProvider.nowEpochMillis())
                    if (liveAuth is DomainResult.Failure) {
                        outcome = liveAuth
                        return@withTransaction
                    }

                    val attempt = checkoutDao.getAttemptByIdempotencyKey(tenantId, checkoutAttemptId)
                        ?: checkoutDao.getAttemptById(tenantId, checkoutAttemptId)
                    if (attempt == null) {
                        outcome = DomainResult.Success(CheckoutReconciliationOutcome.NothingToReconcile)
                        return@withTransaction
                    }

                    val existingTx = attempt.resultTransactionId?.let {
                        checkoutDao.getSaleTransactionById(tenantId, it)
                    } ?: checkoutDao.getSaleTransactionByAttemptId(tenantId, attempt.id)

                    val now = clockProvider.nowEpochMillis()
                    if (existingTx != null) {
                        if (attempt.status != CheckoutAttemptStatus.SUCCEEDED.name ||
                            attempt.resultTransactionId != existingTx.id
                        ) {
                            checkoutDao.updateAttemptStatus(
                                tenantId = tenantId,
                                attemptId = attempt.id,
                                status = CheckoutAttemptStatus.SUCCEEDED.name,
                                resultTransactionId = existingTx.id,
                                errorCode = null,
                                updatedAt = now
                            )
                        }
                        val cart = checkoutDao.getCartById(tenantId, attempt.cartId)
                        if (cart != null && cart.status != RoomCartRepository.STATUS_COMPLETED) {
                            checkoutDao.updateCartStatus(
                                tenantId = tenantId,
                                cartId = cart.id,
                                status = RoomCartRepository.STATUS_COMPLETED,
                                updatedAt = now
                            )
                        }
                        val summary = loadSettledTransactionSummaryLocked(
                            tenantId = tenantId,
                            tx = existingTx,
                            allowCostView = allowCostView,
                            isIdempotentReplay = true
                        )
                        outcome = DomainResult.Success(
                            CheckoutReconciliationOutcome.RecoveredSettledTransaction(summary),
                            operationId = existingTx.id
                        )
                        return@withTransaction
                    }

                    val currentStatus = CheckoutAttemptStatus.fromRaw(attempt.status)
                    if (currentStatus == CheckoutAttemptStatus.PROCESSING ||
                        currentStatus == CheckoutAttemptStatus.NEEDS_VERIFICATION
                    ) {
                        checkoutDao.updateAttemptStatus(
                            tenantId = tenantId,
                            attemptId = attempt.id,
                            status = CheckoutAttemptStatus.FAILED.name,
                            resultTransactionId = null,
                            errorCode = "RECONCILED_ROLLED_BACK",
                            updatedAt = now
                        )
                        val cart = checkoutDao.getCartById(tenantId, attempt.cartId)
                        var restored = false
                        if (cart != null && cart.status == RoomCartRepository.STATUS_CHECKOUT_PROCESSING) {
                            checkoutDao.updateCartStatus(
                                tenantId = tenantId,
                                cartId = cart.id,
                                status = RoomCartRepository.STATUS_ACTIVE,
                                updatedAt = now
                            )
                            restored = true
                        }
                        val updatedAttempt = attempt.copy(
                            status = CheckoutAttemptStatus.FAILED.name,
                            resultTransactionId = null,
                            errorCode = "RECONCILED_ROLLED_BACK",
                            updatedAt = now
                        )
                        outcome = DomainResult.Success(
                            CheckoutReconciliationOutcome.RolledBackUncommittedAttempt(
                                attempt = updatedAttempt.toSummary(),
                                cartRestoredToActive = restored
                            ),
                            operationId = attempt.id
                        )
                    } else {
                        val cart = checkoutDao.getCartById(tenantId, attempt.cartId)
                        var restored = false
                        if (cart != null &&
                            cart.status == RoomCartRepository.STATUS_CHECKOUT_PROCESSING &&
                            checkoutDao.getOpenAttemptsForCart(tenantId, cart.id).isEmpty()
                        ) {
                            checkoutDao.updateCartStatus(
                                tenantId = tenantId,
                                cartId = cart.id,
                                status = RoomCartRepository.STATUS_ACTIVE,
                                updatedAt = now
                            )
                            restored = true
                        }
                        outcome = if (restored) {
                            DomainResult.Success(
                                CheckoutReconciliationOutcome.RolledBackUncommittedAttempt(
                                    attempt = attempt.toSummary(),
                                    cartRestoredToActive = true
                                ),
                                operationId = attempt.id
                            )
                        } else {
                            DomainResult.Success(CheckoutReconciliationOutcome.NothingToReconcile)
                        }
                    }
                }
                outcome ?: DomainResult.Success(CheckoutReconciliationOutcome.NothingToReconcile)
            } catch (_: SQLiteException) {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal melakukan rekonsiliasi attempt checkout.",
                    retryable = true
                )
            }
        }
    }

    override suspend fun requestStockUsageApproval(
        session: SessionContext,
        input: RequestStockUsageApprovalInput
    ): DomainResult<StockUsageApprovalRecord> {
        val tenantId = session.tenantId.value
        val cashierUserId = session.userId.value

        return writeMutex.withLock {
            try {
                var outcome: DomainResult<StockUsageApprovalRecord>? = null
                database.withTransaction {
                    val now = clockProvider.nowEpochMillis()
                    val liveAuth = requireLiveCheckoutState(session, now)
                    if (liveAuth is DomainResult.Failure) {
                        outcome = liveAuth
                        return@withTransaction
                    }

                    val cart = checkoutDao.getCartById(tenantId, input.cartId.trim())
                    if (cart == null) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.TENANT_MISMATCH,
                            safeMessage = "Keranjang tidak ditemukan pada toko aktif."
                        )
                        return@withTransaction
                    }
                    val invItem = stockDao.getInventoryItem(tenantId, input.inventoryItemId.value)
                    if (invItem == null) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Bahan inventori tidak ditemukan pada toko aktif."
                        )
                        return@withTransaction
                    }
                    if (invItem.unitType != UnitType.ML.name) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Approval pemakaian bahan hanya berlaku untuk item bersatuan ML."
                        )
                        return@withTransaction
                    }

                    val entity = StockUsageApprovalEntity(
                        id = idGenerator(),
                        tenantId = tenantId,
                        requestReference = "cart_line:${input.cartLineId.trim()}",
                        inventoryItemId = invItem.id,
                        requestedMl = input.requestedMl,
                        cashierUserId = cashierUserId,
                        status = StockUsageApprovalStatus.PENDING.name,
                        decidedBy = null,
                        decidedAt = null,
                        reason = input.reason?.trim()?.ifEmpty { null },
                        createdAt = now
                    )
                    checkoutDao.insertStockUsageApproval(entity)

                    AuditHashChain.append(
                        dao = onboardingDao,
                        tenantId = tenantId,
                        actorUserId = cashierUserId,
                        action = "STOCK_USAGE_APPROVAL_REQUESTED",
                        objectType = "stock_usage_approval",
                        objectId = entity.id,
                        reason = entity.reason ?: "CASHIER_LIMIT_EXCEEDED",
                        changeSummary = "item_id=${invItem.id};requested_ml=${entity.requestedMl};ref=${entity.requestReference}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    outcome = DomainResult.Success(entity.toRecord(), operationId = entity.id)
                }
                outcome ?: DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyimpan pengajuan approval pemakaian bahan."
                )
            } catch (_: SQLiteException) {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyimpan pengajuan approval pemakaian bahan.",
                    retryable = true
                )
            }
        }
    }

    override suspend fun decideStockUsageApproval(
        session: SessionContext,
        input: DecideStockUsageApprovalInput
    ): DomainResult<StockUsageApprovalRecord> {
        val tenantId = session.tenantId.value
        val ownerUserId = session.userId.value

        return writeMutex.withLock {
            try {
                var outcome: DomainResult<StockUsageApprovalRecord>? = null
                database.withTransaction {
                    val now = clockProvider.nowEpochMillis()
                    val tenant = tenantDao.getTenantById(tenantId)
                    val actor = tenantDao.getUser(tenantId, ownerUserId)
                    if (tenant == null || tenant.status != TenantStatus.ACTIVE ||
                        actor == null || actor.isActive != 1 || actor.role != UserRole.OWNER
                    ) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.PERMISSION_DENIED,
                            safeMessage = "Hanya Pemilik Toko (OWNER) aktif yang dapat memutuskan approval."
                        )
                        return@withTransaction
                    }

                    val existing = checkoutDao.getStockUsageApprovalById(tenantId, input.approvalId.trim())
                    if (existing == null) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Permintaan approval pemakaian bahan tidak ditemukan."
                        )
                        return@withTransaction
                    }
                    if (existing.status != StockUsageApprovalStatus.PENDING.name) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Permintaan approval sudah diputuskan sebelumnya (${existing.status})."
                        )
                        return@withTransaction
                    }

                    val nextStatus = if (input.approve) {
                        StockUsageApprovalStatus.APPROVED.name
                    } else {
                        StockUsageApprovalStatus.REJECTED.name
                    }
                    val cleanReason = input.reason?.trim()?.ifEmpty { null }
                    checkoutDao.updateStockUsageApprovalDecision(
                        tenantId = tenantId,
                        approvalId = existing.id,
                        status = nextStatus,
                        decidedBy = ownerUserId,
                        decidedAt = now,
                        reason = cleanReason
                    )
                    val updated = existing.copy(
                        status = nextStatus,
                        decidedBy = ownerUserId,
                        decidedAt = now,
                        reason = cleanReason ?: existing.reason
                    )

                    AuditHashChain.append(
                        dao = onboardingDao,
                        tenantId = tenantId,
                        actorUserId = ownerUserId,
                        action = "STOCK_USAGE_APPROVAL_${nextStatus}",
                        objectType = "stock_usage_approval",
                        objectId = existing.id,
                        reason = updated.reason ?: nextStatus,
                        changeSummary = "item_id=${existing.inventoryItemId};requested_ml=${existing.requestedMl};status=$nextStatus",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    outcome = DomainResult.Success(updated.toRecord(), operationId = updated.id)
                }
                outcome ?: DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyimpan keputusan approval."
                )
            } catch (_: SQLiteException) {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyimpan keputusan approval.",
                    retryable = true
                )
            }
        }
    }

    override suspend fun listPendingStockUsageApprovals(
        session: SessionContext
    ): DomainResult<List<StockUsageApprovalRecord>> {
        return try {
            val rows = checkoutDao.getPendingStockUsageApprovals(session.tenantId.value)
            DomainResult.Success(rows.map { it.toRecord() })
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memuat daftar approval pemakaian bahan.",
                retryable = true
            )
        }
    }

    private data class BisiRedemptionPlan(
        val targetCartLineId: String,
        val allocation: BisiRefillAllocation,
        val rewardLabelSnapshot: String
    )

    private sealed interface PrepareCheckoutResult {
        data class ImmediateReturn(val result: DomainResult<SettledTransactionSummary>) : PrepareCheckoutResult
        data class ReadyToExecute(
            val attemptId: String,
            val reusingExistingAttempt: Boolean,
            val updateAttemptToProcessing: Boolean,
            val payloadHash: String,
            val cart: CartEntity,
            val cartLines: List<CartLineEntity>,
            val customerId: String?,
            val customerMemberNumberSnapshot: String?,
            val customerName: String,
            val customerContact: String?,
            val validatedPayments: List<ValidatedPaymentLine>,
            val grossTotal: Long,
            val discountEvaluation: ApplicableDiscountEvaluation?,
            val promotionEvaluations: List<AppliedPromotionEvaluation>,
            val discountTotal: Long,
            val grandTotal: Long,
            val plannedLines: List<PlannedSaleLine>,
            val consumedApprovalIds: List<String>,
            val bisiRedemption: BisiRedemptionPlan?
        ) : PrepareCheckoutResult
    }

    private data class PlannedComponent(
        val recipeId: String?,
        val recipeVersion: Int?,
        val inventoryItem: InventoryItemEntity,
        val componentNameSnapshot: String,
        val percentageSnapshot: Int,
        val quantityMl: Int,
        val sellPricePerMlSnapshot: Long,
        val billedAmount: Long,
        val componentOrder: Int,
        val movementType: StockConsumptionMovementType
    )

    private data class PlannedService(
        val serviceCode: String,
        val serviceNameSnapshot: String,
        val methanolItem: InventoryItemEntity,
        val bottleCount: Int,
        val mlPerBottle: Int,
        val totalMl: Int
    )

    private data class PlannedSaleLine(
        val cartLine: CartLineEntity,
        val lineOrder: Int,
        val quantity: Int,
        val subtotal: Long,
        val itemType: SaleItemType,
        val unitType: UnitType,
        val itemNameSnapshot: String,
        val discountAllocated: Long,
        val netTotal: Long,
        val unitInventoryItem: InventoryItemEntity?,
        val components: List<PlannedComponent>,
        val service: PlannedService?,
        val isFreeBisiSlice: Boolean = false,
        val isPromoBonusLine: Boolean = false
    )

    private suspend fun prepareCheckoutValidationLocked(
        session: SessionContext,
        input: CheckoutCartInput,
        allowCostView: Boolean
    ): PrepareCheckoutResult {
        val tenantId = session.tenantId.value
        val actorUserId = session.userId.value
        val now = clockProvider.nowEpochMillis()

        val liveAuth = requireLiveCheckoutState(session, now)
        if (liveAuth is DomainResult.Failure) {
            return PrepareCheckoutResult.ImmediateReturn(liveAuth)
        }

        if (session.role == UserRole.CASHIER) {
            val openSessions = cashSessionDao.getOpenSessionsByTenant(tenantId)
            val otherOpen = openSessions.firstOrNull { it.cashierUserId != actorUserId }
            if (otherOpen != null) {
                val otherUser = tenantDao.getUser(tenantId, otherOpen.cashierUserId)
                val otherName = otherUser?.displayName ?: otherOpen.cashierUserId
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.PERMISSION_DENIED,
                        safeMessage = "Sesi kas aktif milik $otherName. Kasir lain tidak dapat mengambil alih sesi."
                    )
                )
            }
            val ownOpen = openSessions.firstOrNull { it.cashierUserId == actorUserId }
            if (ownOpen == null) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.SESSION_INVALID,
                        safeMessage = "Kasir wajib membuka sesi kas OPEN sebelum melakukan checkout."
                    )
                )
            }
        }

        // 1. Load cart & lines first (needed for canonical payloadHash & idempotency verification)
        val cart = checkoutDao.getCartById(tenantId, input.cartId)
            ?: return PrepareCheckoutResult.ImmediateReturn(
                DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Keranjang tidak ditemukan pada toko aktif."
                )
            )
        val cartLines = checkoutDao.getCartLines(tenantId, cart.id)

        val requestedCustomerId = input.customerId?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedCustomer = if (requestedCustomerId != null) {
            val found = database.customerDao().getById(tenantId, requestedCustomerId)
                ?: return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_NOT_FOUND,
                        safeMessage = "Profil pelanggan yang dipilih tidak ditemukan pada toko aktif.",
                        retryable = false
                    )
                )
            if (found.isActive != 1) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_INACTIVE,
                        safeMessage = "Profil pelanggan \"${found.name}\" sedang nonaktif dan tidak dapat dipakai untuk transaksi baru.",
                        retryable = false
                    )
                )
            }
            found
        } else {
            null
        }

        val normalizedCustomerName = if (resolvedCustomer != null) {
            resolvedCustomer.name
        } else {
            CheckoutPayloadHasher.normalizeCustomerName(input.customerName)
        }
        val normalizedCustomerContact = CheckoutPayloadHasher.normalizeCustomerContact(input.customerContact)

        // Pre-normalize payment lines (also checked against exact grandTotal later)
        val preliminaryPaymentCheck = validatePreliminaryPaymentFormat(input)
        if (preliminaryPaymentCheck is DomainResult.Failure) {
            return PrepareCheckoutResult.ImmediateReturn(preliminaryPaymentCheck)
        }
        val normalizedPaymentInputs = (preliminaryPaymentCheck as DomainResult.Success).data

        val payloadHash = CheckoutPayloadHasher.computeCanonicalHash(
            tenantId = tenantId,
            actorUserId = actorUserId,
            cartId = cart.id,
            orderedCartLines = cartLines,
            selectedDiscountPolicyId = input.selectedDiscountPolicyId,
            customerName = normalizedCustomerName,
            customerContact = normalizedCustomerContact,
            payments = normalizedPaymentInputs,
            customerId = resolvedCustomer?.id,
            redeemBisiReward = input.redeemBisiReward,
            redeemBisiCartLineId = input.redeemBisiCartLineId
        )

        // 2. Idempotency check by (tenant_id, idempotency_key)
        val existingAttempt = checkoutDao.getAttemptByIdempotencyKey(tenantId, input.checkoutAttemptId)
        if (existingAttempt != null) {
            if (existingAttempt.payloadHash != payloadHash || existingAttempt.cartId != cart.id) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.IDEMPOTENCY_CONFLICT,
                        safeMessage = "Checkout attempt ID yang sama digunakan untuk isi keranjang, diskon, pelanggan, atau pembayaran yang berbeda.",
                        retryable = false
                    )
                )
            }

            val existingTx = existingAttempt.resultTransactionId?.let {
                checkoutDao.getSaleTransactionById(tenantId, it)
            } ?: checkoutDao.getSaleTransactionByAttemptId(tenantId, existingAttempt.id)

            if (existingTx != null) {
                // Heal attempt/cart status if crashed right after tx commit
                if (existingAttempt.status != CheckoutAttemptStatus.SUCCEEDED.name) {
                    checkoutDao.updateAttemptStatus(
                        tenantId = tenantId,
                        attemptId = existingAttempt.id,
                        status = CheckoutAttemptStatus.SUCCEEDED.name,
                        resultTransactionId = existingTx.id,
                        errorCode = null,
                        updatedAt = now
                    )
                }
                if (cart.status != RoomCartRepository.STATUS_COMPLETED) {
                    checkoutDao.updateCartStatus(
                        tenantId = tenantId,
                        cartId = cart.id,
                        status = RoomCartRepository.STATUS_COMPLETED,
                        updatedAt = now
                    )
                }
                val summary = loadSettledTransactionSummaryLocked(
                    tenantId = tenantId,
                    tx = existingTx,
                    allowCostView = allowCostView,
                    isIdempotentReplay = true
                )
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Success(summary, operationId = existingTx.id)
                )
            }

            when (CheckoutAttemptStatus.fromRaw(existingAttempt.status)) {
                CheckoutAttemptStatus.SUCCEEDED -> {
                    return PrepareCheckoutResult.ImmediateReturn(
                        DomainResult.Failure(
                            code = ErrorCode.IDEMPOTENCY_CONFLICT,
                            safeMessage = "Status attempt SUCCEEDED namun data transaksi tidak ditemukan.",
                            retryable = false
                        )
                    )
                }
                CheckoutAttemptStatus.CANCELLED -> {
                    return PrepareCheckoutResult.ImmediateReturn(
                        DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Attempt checkout ini sudah dibatalkan. Gunakan kunci attempt baru.",
                            retryable = false
                        )
                    )
                }
                CheckoutAttemptStatus.PROCESSING,
                CheckoutAttemptStatus.NEEDS_VERIFICATION,
                CheckoutAttemptStatus.FAILED,
                null -> {
                    // For FAILED / PROCESSING / NEEDS_VERIFICATION with identical payloadHash and no committed tx,
                    // verify cart isn't locked by ANOTHER open attempt, then allow atomic re-execution on same attempt!
                    val otherOpenAttempts = checkoutDao.getOpenAttemptsForCart(tenantId, cart.id)
                        .filter { it.id != existingAttempt.id }
                    if (otherOpenAttempts.isNotEmpty()) {
                        return PrepareCheckoutResult.ImmediateReturn(
                            DomainResult.Failure(
                                code = ErrorCode.CHECKOUT_IN_PROGRESS,
                                safeMessage = "Terdapat proses checkout lain yang masih berjalan untuk keranjang ini.",
                                retryable = true
                            )
                        )
                    }
                    // Promotion of FAILED -> PROCESSING & cart locking is deferred to Phase 1
                    // after all dry-run checks succeed so failed dry-run checks don't lock the cart.
                }
            }
        } else {
            // New attempt key: check cart status and open attempts
            val openAttempts = checkoutDao.getOpenAttemptsForCart(tenantId, cart.id)
            if (openAttempts.isNotEmpty() || cart.status == RoomCartRepository.STATUS_CHECKOUT_PROCESSING) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.CHECKOUT_IN_PROGRESS,
                        safeMessage = "Checkout sedang berjalan atau perlu verifikasi untuk keranjang ini.",
                        retryable = true
                    )
                )
            }
            if (cart.status != RoomCartRepository.STATUS_ACTIVE) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Keranjang sudah selesai (${cart.status}) dan tidak dapat di-checkout ulang.",
                        retryable = false
                    )
                )
            }
        }

        // 3. Validate cart not empty
        if (cartLines.isEmpty()) {
            return PrepareCheckoutResult.ImmediateReturn(
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Keranjang masih kosong. Tambahkan minimal 1 item sebelum checkout."
                )
            )
        }

        // 4. Validate gross total and T08 discount policy re-validation at checkout time
        var grossTotal = 0L
        for (line in cartLines) {
            if (line.subtotal < 0L || line.unitPriceSnapshot < 0L || line.quantity <= 0) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Baris keranjang memiliki jumlah atau harga yang tidak valid."
                    )
                )
            }
            grossTotal = try {
                Math.addExact(grossTotal, line.subtotal)
            } catch (_: ArithmeticException) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Total kotor transaksi melebihi batas perhitungan."
                    )
                )
            }
        }

        // 4b. Validate optional BISI reward redemption against OWNER limit config & reward balance
        val bisiPlan: BisiRedemptionPlan? = if (input.redeemBisiReward) {
            if (resolvedCustomer == null) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.LOYALTY_REWARD_NOT_AVAILABLE,
                        safeMessage = "Penukaran reward BISI hanya berlaku untuk pelanggan terdaftar."
                    )
                )
            }
            val loyaltyConfig = promoLoyaltyRepo.getLoyaltyConfigForTenantLocked(tenantId, now)
            if (!loyaltyConfig.bisiEnabled) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.LOYALTY_REWARD_NOT_AVAILABLE,
                        safeMessage = "Program BISI sedang dinonaktifkan oleh Pemilik Toko."
                    )
                )
            }
            val maxFreeMl = loyaltyConfig.bisiMaxFreeRefillMl
            if (maxFreeMl == null || maxFreeMl <= 0) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.LOYALTY_BISI_VOLUME_LIMIT_NOT_CONFIGURED,
                        safeMessage = "Batas maksimal ml refill gratis BISI belum dikonfigurasi oleh Pemilik Toko."
                    )
                )
            }
            val rewardBalance = promoLoyaltyRepo.getBisiRewardBalanceLocked(tenantId, resolvedCustomer.id)
            if (rewardBalance <= 0L) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.LOYALTY_REWARD_NOT_AVAILABLE,
                        safeMessage = "Pelanggan belum memiliki saldo reward BISI yang tersedia untuk ditukar."
                    )
                )
            }
            val requestedBisiLineId = input.redeemBisiCartLineId?.trim()?.takeIf { it.isNotEmpty() }
            val targetBisiLine = if (requestedBisiLineId != null) {
                cartLines.firstOrNull { it.id == requestedBisiLineId }
                    ?.takeIf { parseSaleItemType(it.itemType) == SaleItemType.REFILL && (it.actualFillMl ?: 0) > 0 }
                    ?: return PrepareCheckoutResult.ImmediateReturn(
                        DomainResult.Failure(
                            code = ErrorCode.LOYALTY_REWARD_NOT_AVAILABLE,
                            safeMessage = "Baris refill yang dipilih untuk penukaran BISI tidak ditemukan atau tidak valid."
                        )
                    )
            } else {
                cartLines.firstOrNull {
                    parseSaleItemType(it.itemType) == SaleItemType.REFILL && (it.actualFillMl ?: 0) > 0
                } ?: return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.LOYALTY_REWARD_NOT_AVAILABLE,
                        safeMessage = "Keranjang wajib memiliki minimal 1 item refill untuk menukar reward BISI."
                    )
                )
            }
            val allocation = LoyaltyCalculator.allocateBisiRefill(
                totalFillMl = targetBisiLine.actualFillMl ?: 0,
                maxFreeRefillMl = maxFreeMl,
                unitPricePerMlRupiah = targetBisiLine.unitPriceSnapshot
            )
            BisiRedemptionPlan(
                targetCartLineId = targetBisiLine.id,
                allocation = allocation,
                rewardLabelSnapshot = loyaltyConfig.bisiRewardLabel
            )
        } else {
            null
        }

        // Bangun daftar baris berbayar untuk evaluasi T08 & T17 agar porsi gratis BISI tidak mendapat diskon ganda.
        data class PaidSliceInput(
            val lineId: String,
            val productId: String,
            val itemType: SaleItemType,
            val quantity: Int,
            val lineOrder: Int,
            val subtotalRupiah: Long,
            val actualFillMl: Int?
        )

        val paidSlicesForDiscounts = buildList {
            cartLines.forEachIndexed { idx, line ->
                val itemType = parseSaleItemType(line.itemType) ?: SaleItemType.ACCESSORY
                if (bisiPlan != null && line.id == bisiPlan.targetCartLineId) {
                    if (bisiPlan.allocation.paidExcessMl > 0) {
                        add(
                            PaidSliceInput(
                                lineId = "${line.id}__bisi_paid",
                                productId = line.productId,
                                itemType = itemType,
                                quantity = 1,
                                lineOrder = idx,
                                subtotalRupiah = bisiPlan.allocation.paidExcessSubtotalRupiah,
                                actualFillMl = bisiPlan.allocation.paidExcessMl
                            )
                        )
                    }
                } else {
                    add(
                        PaidSliceInput(
                            lineId = line.id,
                            productId = line.productId,
                            itemType = itemType,
                            quantity = line.quantity,
                            lineOrder = idx,
                            subtotalRupiah = line.subtotal,
                            actualFillMl = line.actualFillMl
                        )
                    )
                }
            }
        }
        val paidGrossTotal = paidSlicesForDiscounts.fold(0L) { acc, slice ->
            Math.addExact(acc, slice.subtotalRupiah)
        }

        val discountEval: ApplicableDiscountEvaluation? = if (input.selectedDiscountPolicyId != null) {
            val policyEntity = discountDao.getPolicyById(tenantId, input.selectedDiscountPolicyId)
                ?: return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Policy diskon yang dipilih tidak ditemukan pada toko aktif."
                    )
                )
            val policyRecord = when (val mapped = policyEntity.toDomainRecord()) {
                is DomainResult.Success -> mapped.data
                is DomainResult.Failure -> return PrepareCheckoutResult.ImmediateReturn(mapped)
            }
            val discountLines = paidSlicesForDiscounts.map { slice ->
                DiscountCartLineInput(
                    cartLineId = slice.lineId,
                    productId = ProductId(slice.productId),
                    lineOrder = slice.lineOrder,
                    lineSubtotal = Rupiah(slice.subtotalRupiah)
                )
            }
            if (discountLines.isEmpty()) {
                null
            } else {
                when (val evalRes = DiscountCalculator.evaluatePolicy(
                    policy = policyRecord,
                    expectedTenantId = session.tenantId,
                    cartLines = discountLines,
                    nowEpochMillis = now
                )) {
                    is DomainResult.Success -> evalRes.data
                    is DomainResult.Failure -> return PrepareCheckoutResult.ImmediateReturn(evalRes)
                }
            }
        } else {
            null
        }

        val promoCartLines = paidSlicesForDiscounts.map { slice ->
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
        val promoSelection = promoLoyaltyRepo.evaluatePromotionsForCheckoutLocked(
            tenantId = session.tenantId,
            cartLines = promoCartLines,
            customerId = resolvedCustomer?.id,
            nowEpochMillis = now,
            selectedT08Discount = discountEval
        )
        val effectiveT08Discount = if (promoSelection.useSelectedT08Discount) discountEval else null
        val bisiDiscountTotal = bisiPlan?.allocation?.freeValueRupiah ?: 0L
        val promoAndT08Discount = promoSelection.totalDiscountRupiah.coerceIn(0L, paidGrossTotal)
        val discountTotal = Math.addExact(bisiDiscountTotal, promoAndT08Discount).coerceIn(0L, grossTotal)
        val grandTotal = (grossTotal - discountTotal).coerceAtLeast(0L)
        val allocatedDiscountByLineId = promoSelection.lineAllocations

        // 5. Strict Payment validation against exact grandTotal
        val validatedPaymentsResult = PaymentValidator.validatePayments(
            grandTotal = Rupiah(grandTotal),
            payments = input.payments
        )
        if (validatedPaymentsResult is DomainResult.Failure) {
            return PrepareCheckoutResult.ImmediateReturn(validatedPaymentsResult)
        }
        val validatedPayments = (validatedPaymentsResult as DomainResult.Success).data

        // 6. Validate frozen methanol wash snapshot against cart_line
        val washInputs = ArrayList<MethanolWashCartLineInput>(cartLines.size)
        val washSnapshots = ArrayList<MethanolWashLineSnapshot>(cartLines.size)
        var totalWashBottles = 0
        var totalWashMl = 0

        for (line in cartLines) {
            val itemType = parseSaleItemType(line.itemType)
                ?: return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Jenis item baris keranjang tidak valid (${line.itemType})."
                    )
                )
            val enabled = line.methanolWashEnabled == 1
            washInputs += MethanolWashCartLineInput(
                cartLineId = line.id,
                itemType = itemType,
                quantity = line.quantity,
                methanolWashEnabled = enabled
            )
            if (enabled) {
                val expectedBottleCount = when (itemType) {
                    SaleItemType.REFILL -> 1
                    SaleItemType.BOTTLE -> line.quantity
                    else -> return PrepareCheckoutResult.ImmediateReturn(
                        DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Layanan cuci botol hanya berlaku untuk item REFILL atau BOTTLE."
                        )
                    )
                }
                if (line.methanolWashMlPerBottleSnapshot <= 0) {
                    return PrepareCheckoutResult.ImmediateReturn(
                        DomainResult.Failure(
                            code = ErrorCode.INVALID_VOLUME,
                            safeMessage = "Snapshot takaran cuci botol pada keranjang tidak valid."
                        )
                    )
                }
                totalWashBottles = Math.addExact(totalWashBottles, expectedBottleCount)
                totalWashMl = Math.addExact(totalWashMl, line.methanolWashTotalMlSnapshot)
                washSnapshots += MethanolWashLineSnapshot(
                    cartLineId = line.id,
                    itemType = itemType,
                    quantity = line.quantity,
                    methanolWashEnabled = true,
                    bottleCount = line.methanolWashBottleCountSnapshot,
                    mlPerBottleSnapshot = line.methanolWashMlPerBottleSnapshot,
                    requiredMethanolMl = Milliliter(line.methanolWashTotalMlSnapshot),
                    serviceCode = line.methanolWashServiceCode ?: MethanolWashConfigSnapshot.CODE_METHANOL_WASH,
                    serviceNameSnapshot = line.methanolWashServiceNameSnapshot ?: MethanolWashConfigSnapshot.DEFAULT_SERVICE_NAME,
                    customerCharge = Rupiah.ZERO,
                    customerDisplayLabel = line.customerLabel ?: CUSTOMER_LABEL_FREE_METHANOL_WASH
                )
            } else {
                washSnapshots += MethanolWashLineSnapshot(
                    cartLineId = line.id,
                    itemType = itemType,
                    quantity = line.quantity,
                    methanolWashEnabled = false,
                    bottleCount = 0,
                    mlPerBottleSnapshot = line.methanolWashMlPerBottleSnapshot,
                    requiredMethanolMl = Milliliter(line.methanolWashTotalMlSnapshot),
                    serviceCode = line.methanolWashServiceCode ?: MethanolWashConfigSnapshot.CODE_METHANOL_WASH,
                    serviceNameSnapshot = line.methanolWashServiceNameSnapshot ?: MethanolWashConfigSnapshot.DEFAULT_SERVICE_NAME,
                    customerCharge = Rupiah.ZERO,
                    customerDisplayLabel = null
                )
            }
        }

        val cartWashSnapshot = CartMethanolWashSnapshot(
            tenantId = session.tenantId,
            cartId = cart.id,
            capturedAtEpochMillis = cart.updatedAt,
            serviceCode = MethanolWashConfigSnapshot.CODE_METHANOL_WASH,
            serviceNameSnapshot = MethanolWashConfigSnapshot.DEFAULT_SERVICE_NAME,
            mlPerBottleSnapshot = washSnapshots.firstOrNull { it.methanolWashEnabled }?.mlPerBottleSnapshot ?: 0,
            lineSnapshots = washSnapshots,
            totalSelectedBottles = totalWashBottles,
            totalRequiredMethanolMl = Milliliter(totalWashMl),
            totalCustomerCharge = Rupiah.ZERO
        )
        val washSnapshotCheck = MethanolWashCalculator.validateSnapshotForT09Checkout(
            snapshot = cartWashSnapshot,
            expectedTenantId = session.tenantId,
            expectedCartId = cart.id,
            currentLines = washInputs
        )
        if (washSnapshotCheck is DomainResult.Failure) {
            return PrepareCheckoutResult.ImmediateReturn(washSnapshotCheck)
        }

        // 7. Resolve active methanol item if wash needed
        val methanolItem: InventoryItemEntity? = if (totalWashMl > 0) {
            checkoutDao.getActiveMethanolItems(tenantId).firstOrNull()
                ?: return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.INSUFFICIENT_STOCK,
                        safeMessage = "Item stok metanol aktif tidak ditemukan untuk layanan cuci botol."
                    )
                )
        } else {
            null
        }

        // 8. Pre-load usage limits, pricings, and plan each sale line + components + services
        val activeUsageLimits = if (session.role == UserRole.CASHIER) {
            checkoutDao.getActiveCashierUsageLimits(tenantId).associateBy { it.inventoryItemId }
        } else {
            emptyMap()
        }
        val activePricesByInvItem = t05Dao.getAllActivePricings(tenantId)
            .filter { it.inventoryItemId != null }
            .groupBy { it.inventoryItemId!! }
            .mapValues { it.value.first() }

        val consumedApprovalIds = mutableListOf<String>()
        val plannedLines = ArrayList<PlannedSaleLine>(cartLines.size + 2)

        suspend fun planRefillComponents(
            cartLine: CartLineEntity,
            productName: String,
            linkedInvItem: InventoryItemEntity?,
            fillMl: Int,
            capacityMl: Int,
            sliceSubtotal: Long,
            skipUsageLimitCheck: Boolean
        ): DomainResult<List<PlannedComponent>> {
            val resultComponents = mutableListOf<PlannedComponent>()
            if (cartLine.recipeId != null) {
                val recipe = t05Dao.getRecipeById(tenantId, cartLine.recipeId)
                    ?: return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Resep racikan pada baris keranjang tidak ditemukan."
                    )
                if (recipe.isActive != 1) {
                    return DomainResult.Failure(
                        code = ErrorCode.ITEM_INACTIVE,
                        safeMessage = "Resep \"${recipe.recipeName}\" sedang nonaktif."
                    )
                }
                val recipeComps = t05Dao.getRecipeComponentsForRecipes(tenantId, listOf(recipe.id))
                if (recipeComps.isEmpty()) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Resep \"${recipe.recipeName}\" tidak memiliki komponen."
                    )
                }
                val invItemsMap = t05Dao.getInventoryItemsByIds(
                    tenantId = tenantId,
                    itemIds = recipeComps.map { it.inventoryItemId }.distinct()
                ).associateBy { it.id }

                val domainComps = recipeComps.map { comp ->
                    val item = invItemsMap[comp.inventoryItemId]
                        ?: return DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Komponen bahan resep tidak ditemukan pada toko aktif."
                        )
                    val cat = InventoryCategory.fromRaw(item.inventoryCategory) ?: InventoryCategory.OTHER
                    RecipeComponentRecord(
                        id = comp.id,
                        tenantId = session.tenantId,
                        recipeId = RecipeId(recipe.id),
                        inventoryItemId = InventoryItemId(item.id),
                        inventoryItemName = item.itemName,
                        inventoryCategory = cat,
                        percentage = RecipePercentage(comp.percentage),
                        componentOrder = comp.componentOrder
                    )
                }

                val seedSlots = domainComps.count { it.inventoryCategory == InventoryCategory.SEED }
                val resolvedComps = if (seedSlots == 1 && linkedInvItem != null) {
                    domainComps.map { comp ->
                        if (comp.inventoryCategory == InventoryCategory.SEED) {
                            comp.copy(
                                inventoryItemId = InventoryItemId(linkedInvItem.id),
                                inventoryItemName = linkedInvItem.itemName,
                                inventoryCategory = InventoryCategory.fromRaw(linkedInvItem.inventoryCategory)
                                    ?: InventoryCategory.SEED
                            )
                        } else {
                            comp
                        }
                    }
                } else {
                    domainComps
                }

                val allocRes = RecipeVolumeAllocator.allocate(
                    containerCapacityMl = capacityMl,
                    actualFillMl = fillMl,
                    components = resolvedComps
                )
                if (allocRes is DomainResult.Failure) {
                    return allocRes
                }
                val allocated = (allocRes as DomainResult.Success).data

                for (compAlloc in allocated) {
                    if (com.sumberbarokah.posparfumrefill.domain.recipe.RecipeSeedSlot.isGenericSeedId(compAlloc.inventoryItemId.value)) {
                        return DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Produk belum terhubung ke item stok bibit aroma untuk resep \"${recipe.recipeName}\"."
                        )
                    }
                    val invItem = stockDao.getInventoryItem(tenantId, compAlloc.inventoryItemId.value)
                        ?: return DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Komponen bahan ${compAlloc.componentName} tidak ditemukan."
                        )
                    if (invItem.isActive != 1) {
                        return DomainResult.Failure(
                            code = ErrorCode.ITEM_INACTIVE,
                            safeMessage = "Bahan \"${invItem.itemName}\" sedang nonaktif."
                        )
                    }
                    if (invItem.unitType != UnitType.ML.name) {
                        return DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Bahan \"${invItem.itemName}\" harus bersatuan ML."
                        )
                    }

                    if (!skipUsageLimitCheck) {
                        val approvalCheck = verifyCashierUsageLimitAndApproval(
                            session = session,
                            cartLineId = cartLine.id,
                            inventoryItem = invItem,
                            neededMl = compAlloc.quantityMl.value,
                            activeLimits = activeUsageLimits,
                            alreadyConsumedApprovalIds = consumedApprovalIds
                        )
                        if (approvalCheck is DomainResult.Failure) {
                            return approvalCheck
                        }
                        (approvalCheck as DomainResult.Success).data?.let { consumedApprovalIds += it }
                    }

                    val unitPricePerMl = if (linkedInvItem != null && invItem.id == linkedInvItem.id) {
                        cartLine.unitPriceSnapshot
                    } else {
                        activePricesByInvItem[invItem.id]?.sellPrice ?: 0L
                    }
                    val billedAmount = Math.multiplyExact(compAlloc.quantityMl.value.toLong(), unitPricePerMl)

                    resultComponents += PlannedComponent(
                        recipeId = recipe.id,
                        recipeVersion = recipe.versionNumber,
                        inventoryItem = invItem,
                        componentNameSnapshot = invItem.itemName,
                        percentageSnapshot = compAlloc.percentage.value,
                        quantityMl = compAlloc.quantityMl.value,
                        sellPricePerMlSnapshot = unitPricePerMl,
                        billedAmount = billedAmount,
                        componentOrder = compAlloc.componentOrder,
                        movementType = StockConsumptionMovementType.REFILL_USE
                    )
                }
            } else {
                val seedItem = linkedInvItem
                    ?: return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Produk refill \"$productName\" belum terhubung ke item stok bibit."
                    )
                if (seedItem.isActive != 1) {
                    return DomainResult.Failure(
                        code = ErrorCode.ITEM_INACTIVE,
                        safeMessage = "Item stok \"${seedItem.itemName}\" sedang nonaktif."
                    )
                }
                if (seedItem.unitType != UnitType.ML.name) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Item stok \"${seedItem.itemName}\" untuk refill wajib bersatuan ML."
                    )
                }
                if (!skipUsageLimitCheck) {
                    val approvalCheck = verifyCashierUsageLimitAndApproval(
                        session = session,
                        cartLineId = cartLine.id,
                        inventoryItem = seedItem,
                        neededMl = fillMl,
                        activeLimits = activeUsageLimits,
                        alreadyConsumedApprovalIds = consumedApprovalIds
                    )
                    if (approvalCheck is DomainResult.Failure) {
                        return approvalCheck
                    }
                    (approvalCheck as DomainResult.Success).data?.let { consumedApprovalIds += it }
                }

                resultComponents += PlannedComponent(
                    recipeId = null,
                    recipeVersion = null,
                    inventoryItem = seedItem,
                    componentNameSnapshot = seedItem.itemName,
                    percentageSnapshot = 100,
                    quantityMl = fillMl,
                    sellPricePerMlSnapshot = cartLine.unitPriceSnapshot,
                    billedAmount = sliceSubtotal,
                    componentOrder = 1,
                    movementType = StockConsumptionMovementType.REFILL_USE
                )
            }
            return DomainResult.Success(resultComponents)
        }

        for (line in cartLines) {
            val itemType = SaleItemType.valueOf(line.itemType)
            val unitType = parseUnitType(line.unitType)
                ?: return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Satuan item baris keranjang tidak valid."
                    )
                )

            val product = t05Dao.getProductById(tenantId, line.productId)
                ?: return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Produk pada keranjang tidak ditemukan pada toko aktif."
                    )
                )
            if (product.isActive != 1) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.ITEM_INACTIVE,
                        safeMessage = "Produk \"${product.productName}\" sedang nonaktif dan tidak dapat di-checkout."
                    )
                )
            }
            CentralCatalogOperationalGuard.validateIfCentralCatalogProduct(
                database = database,
                tenantId = tenantId,
                productId = product.id,
                productName = product.productName,
                nowEpochMillis = clockProvider.nowEpochMillis()
            )?.let { failure ->
                return PrepareCheckoutResult.ImmediateReturn(failure)
            }

            // Verify subtotal matches line snapshot invariant
            val expectedSubtotal = try {
                if (itemType == SaleItemType.REFILL) {
                    val fillMl = line.actualFillMl ?: 0
                    if (line.quantity != 1 || fillMl <= 0 ||
                        (line.containerCapacityMl != null && fillMl > line.containerCapacityMl)
                    ) {
                        return PrepareCheckoutResult.ImmediateReturn(
                            DomainResult.Failure(
                                code = ErrorCode.INVALID_VOLUME,
                                safeMessage = "Volume isi ulang pada \"${product.productName}\" tidak valid."
                            )
                        )
                    }
                    Math.multiplyExact(line.unitPriceSnapshot, fillMl.toLong())
                } else {
                    Math.multiplyExact(line.unitPriceSnapshot, line.quantity.toLong())
                }
            } catch (_: ArithmeticException) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Subtotal baris \"${product.productName}\" melebihi batas perhitungan."
                    )
                )
            }
            if (line.subtotal != expectedSubtotal) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Subtotal baris keranjang \"${product.productName}\" tidak konsisten."
                    )
                )
            }

            val linkedInvItemId = line.inventoryItemId ?: t05Dao.getInventoryItemByProductId(tenantId, product.id)?.id
            val linkedInvItem = linkedInvItemId?.let { stockDao.getInventoryItem(tenantId, it) }

            val plannedService = if (line.methanolWashEnabled == 1) {
                PlannedService(
                    serviceCode = line.methanolWashServiceCode ?: MethanolWashConfigSnapshot.CODE_METHANOL_WASH,
                    serviceNameSnapshot = line.methanolWashServiceNameSnapshot ?: MethanolWashConfigSnapshot.DEFAULT_SERVICE_NAME,
                    methanolItem = methanolItem!!,
                    bottleCount = line.methanolWashBottleCountSnapshot,
                    mlPerBottle = line.methanolWashMlPerBottleSnapshot,
                    totalMl = line.methanolWashTotalMlSnapshot
                )
            } else {
                null
            }

            if (bisiPlan != null && line.id == bisiPlan.targetCartLineId) {
                val fullFillMl = line.actualFillMl!!
                val fullCapMl = line.containerCapacityMl ?: fullFillMl
                // Validasi batas pemakaian kasir atas volume total sebelum pemecahan gratis/berbayar
                when (val limitCheck = planRefillComponents(
                    cartLine = line,
                    productName = product.productName,
                    linkedInvItem = linkedInvItem,
                    fillMl = fullFillMl,
                    capacityMl = fullCapMl,
                    sliceSubtotal = line.subtotal,
                    skipUsageLimitCheck = false
                )) {
                    is DomainResult.Failure -> return PrepareCheckoutResult.ImmediateReturn(limitCheck)
                    is DomainResult.Success -> Unit
                }

                val alloc = bisiPlan.allocation
                val freeCompsRes = planRefillComponents(
                    cartLine = line,
                    productName = product.productName,
                    linkedInvItem = linkedInvItem,
                    fillMl = alloc.freeRefillMl,
                    capacityMl = alloc.freeRefillMl,
                    sliceSubtotal = alloc.freeValueRupiah,
                    skipUsageLimitCheck = true
                )
                if (freeCompsRes is DomainResult.Failure) {
                    return PrepareCheckoutResult.ImmediateReturn(freeCompsRes)
                }
                val freeComponents = (freeCompsRes as DomainResult.Success).data
                plannedLines += PlannedSaleLine(
                    cartLine = line,
                    lineOrder = plannedLines.size + 1,
                    quantity = 1,
                    subtotal = alloc.freeValueRupiah,
                    itemType = itemType,
                    unitType = unitType,
                    itemNameSnapshot = "${product.productName} (${alloc.freeRefillMl} ml • Gratis Reward BISI)",
                    discountAllocated = alloc.freeValueRupiah,
                    netTotal = 0L,
                    unitInventoryItem = null,
                    components = freeComponents,
                    service = plannedService,
                    isFreeBisiSlice = true
                )

                if (alloc.paidExcessMl > 0) {
                    val excessKey = "${line.id}__bisi_paid"
                    val excessDiscount = (allocatedDiscountByLineId[excessKey] ?: 0L)
                        .coerceIn(0L, alloc.paidExcessSubtotalRupiah)
                    val excessCompsRes = planRefillComponents(
                        cartLine = line,
                        productName = product.productName,
                        linkedInvItem = linkedInvItem,
                        fillMl = alloc.paidExcessMl,
                        capacityMl = alloc.paidExcessMl,
                        sliceSubtotal = alloc.paidExcessSubtotalRupiah,
                        skipUsageLimitCheck = true
                    )
                    if (excessCompsRes is DomainResult.Failure) {
                        return PrepareCheckoutResult.ImmediateReturn(excessCompsRes)
                    }
                    val excessComponents = (excessCompsRes as DomainResult.Success).data
                    plannedLines += PlannedSaleLine(
                        cartLine = line,
                        lineOrder = plannedLines.size + 1,
                        quantity = 1,
                        subtotal = alloc.paidExcessSubtotalRupiah,
                        itemType = itemType,
                        unitType = unitType,
                        itemNameSnapshot = "${product.productName} (${alloc.paidExcessMl} ml • Kelebihan BISI berbayar)",
                        discountAllocated = excessDiscount,
                        netTotal = alloc.paidExcessSubtotalRupiah - excessDiscount,
                        unitInventoryItem = null,
                        components = excessComponents,
                        service = null,
                        isFreeBisiSlice = false
                    )
                }
                continue
            }

            val lineDiscount = allocatedDiscountByLineId[line.id] ?: 0L
            if (lineDiscount < 0L || lineDiscount > line.subtotal) {
                return PrepareCheckoutResult.ImmediateReturn(
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Alokasi diskon baris melebihi subtotal item."
                    )
                )
            }
            val lineNetTotal = line.subtotal - lineDiscount

            val plannedComponents = mutableListOf<PlannedComponent>()
            var unitItemToConsume: InventoryItemEntity? = null

            when (itemType) {
                SaleItemType.REFILL -> {
                    val fillMl = line.actualFillMl!!
                    val capacityMl = line.containerCapacityMl ?: fillMl
                    when (val compsRes = planRefillComponents(
                        cartLine = line,
                        productName = product.productName,
                        linkedInvItem = linkedInvItem,
                        fillMl = fillMl,
                        capacityMl = capacityMl,
                        sliceSubtotal = line.subtotal,
                        skipUsageLimitCheck = false
                    )) {
                        is DomainResult.Failure -> return PrepareCheckoutResult.ImmediateReturn(compsRes)
                        is DomainResult.Success -> plannedComponents += compsRes.data
                    }
                }

                SaleItemType.PURE_SEED -> {
                    val seedItem = linkedInvItem
                        ?: return PrepareCheckoutResult.ImmediateReturn(
                            DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Produk bibit murni \"${product.productName}\" belum terhubung ke item stok."
                            )
                        )
                    if (seedItem.isActive != 1) {
                        return PrepareCheckoutResult.ImmediateReturn(
                            DomainResult.Failure(
                                code = ErrorCode.ITEM_INACTIVE,
                                safeMessage = "Item stok \"${seedItem.itemName}\" sedang nonaktif."
                            )
                        )
                    }
                    if (seedItem.unitType != UnitType.ML.name) {
                        return PrepareCheckoutResult.ImmediateReturn(
                            DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Item stok bibit murni wajib bersatuan ML."
                            )
                        )
                    }
                    val approvalCheck = verifyCashierUsageLimitAndApproval(
                        session = session,
                        cartLineId = line.id,
                        inventoryItem = seedItem,
                        neededMl = line.quantity,
                        activeLimits = activeUsageLimits,
                        alreadyConsumedApprovalIds = consumedApprovalIds
                    )
                    if (approvalCheck is DomainResult.Failure) {
                        return PrepareCheckoutResult.ImmediateReturn(approvalCheck)
                    }
                    (approvalCheck as DomainResult.Success).data?.let { consumedApprovalIds += it }

                    plannedComponents += PlannedComponent(
                        recipeId = null,
                        recipeVersion = null,
                        inventoryItem = seedItem,
                        componentNameSnapshot = seedItem.itemName,
                        percentageSnapshot = 100,
                        quantityMl = line.quantity,
                        sellPricePerMlSnapshot = line.unitPriceSnapshot,
                        billedAmount = line.subtotal,
                        componentOrder = 1,
                        movementType = StockConsumptionMovementType.SALE_OUT
                    )
                }

                SaleItemType.BOTTLE,
                SaleItemType.PERFUME_BAG,
                SaleItemType.ACCESSORY -> {
                    val unitItem = linkedInvItem
                        ?: return PrepareCheckoutResult.ImmediateReturn(
                            DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Produk \"${product.productName}\" belum terhubung ke item stok."
                            )
                        )
                    if (unitItem.isActive != 1) {
                        return PrepareCheckoutResult.ImmediateReturn(
                            DomainResult.Failure(
                                code = ErrorCode.ITEM_INACTIVE,
                                safeMessage = "Item stok \"${unitItem.itemName}\" sedang nonaktif."
                            )
                        )
                    }
                    if (unitItem.unitType != UnitType.UNIT.name) {
                        return PrepareCheckoutResult.ImmediateReturn(
                            DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Item stok \"${unitItem.itemName}\" wajib bersatuan UNIT."
                            )
                        )
                    }
                    unitItemToConsume = unitItem
                }
            }

            plannedLines += PlannedSaleLine(
                cartLine = line,
                lineOrder = plannedLines.size + 1,
                quantity = line.quantity,
                subtotal = line.subtotal,
                itemType = itemType,
                unitType = unitType,
                itemNameSnapshot = product.productName,
                discountAllocated = lineDiscount,
                netTotal = lineNetTotal,
                unitInventoryItem = unitItemToConsume,
                components = plannedComponents,
                service = plannedService
            )
        }

        // 8b. Materialisasi item bonus promosi berstok (jika promosi memberikan produk/aroma bonus nyata)
        if (promoSelection.grantedBonusItems.isNotEmpty()) {
            val anchorCartLine = cartLines.first()
            for (bonus in promoSelection.grantedBonusItems) {
                val bonusProduct = t05Dao.getProductById(tenantId, bonus.productId)
                    ?: return PrepareCheckoutResult.ImmediateReturn(
                        DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Produk bonus promosi tidak ditemukan pada toko aktif."
                        )
                    )
                if (bonusProduct.isActive != 1) {
                    return PrepareCheckoutResult.ImmediateReturn(
                        DomainResult.Failure(
                            code = ErrorCode.ITEM_INACTIVE,
                            safeMessage = "Produk bonus promosi \"${bonusProduct.productName}\" sedang nonaktif."
                        )
                    )
                }
                val bonusInvId = t05Dao.getInventoryItemByProductId(tenantId, bonusProduct.id)?.id
                val bonusInvItem = bonusInvId?.let { stockDao.getInventoryItem(tenantId, it) }
                    ?: return PrepareCheckoutResult.ImmediateReturn(
                        DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Produk bonus \"${bonusProduct.productName}\" belum terhubung ke item stok."
                        )
                    )
                if (bonusInvItem.isActive != 1) {
                    return PrepareCheckoutResult.ImmediateReturn(
                        DomainResult.Failure(
                            code = ErrorCode.ITEM_INACTIVE,
                            safeMessage = "Item stok bonus \"${bonusInvItem.itemName}\" sedang nonaktif."
                        )
                    )
                }
                val bonusCartLineTemplate = anchorCartLine.copy(
                    productId = bonusProduct.id,
                    unitPriceSnapshot = 0L
                )
                if (bonus.quantityMl > 0) {
                    if (bonusInvItem.unitType != UnitType.ML.name) {
                        return PrepareCheckoutResult.ImmediateReturn(
                            DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Stok bonus aroma \"${bonusInvItem.itemName}\" harus bersatuan ML."
                            )
                        )
                    }
                    val suffix = bonus.label?.takeIf { it.isNotBlank() } ?: "Bonus Promo"
                    plannedLines += PlannedSaleLine(
                        cartLine = bonusCartLineTemplate,
                        lineOrder = plannedLines.size + 1,
                        quantity = 1,
                        subtotal = 0L,
                        itemType = SaleItemType.REFILL,
                        unitType = UnitType.ML,
                        itemNameSnapshot = "${bonusProduct.productName} (${bonus.quantityMl} ml • $suffix)",
                        discountAllocated = 0L,
                        netTotal = 0L,
                        unitInventoryItem = null,
                        components = listOf(
                            PlannedComponent(
                                recipeId = null,
                                recipeVersion = null,
                                inventoryItem = bonusInvItem,
                                componentNameSnapshot = bonusInvItem.itemName,
                                percentageSnapshot = 100,
                                quantityMl = bonus.quantityMl,
                                sellPricePerMlSnapshot = 0L,
                                billedAmount = 0L,
                                componentOrder = 1,
                                movementType = StockConsumptionMovementType.REFILL_USE
                            )
                        ),
                        service = null,
                        isPromoBonusLine = true
                    )
                } else if (bonus.quantityUnits > 0) {
                    if (bonusInvItem.unitType != UnitType.UNIT.name) {
                        return PrepareCheckoutResult.ImmediateReturn(
                            DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Stok hadiah \"${bonusInvItem.itemName}\" harus bersatuan UNIT."
                            )
                        )
                    }
                    val suffix = bonus.label?.takeIf { it.isNotBlank() } ?: "Hadiah Promo"
                    val bonusItemType = parseSaleItemType(bonusProduct.productType) ?: SaleItemType.ACCESSORY
                    plannedLines += PlannedSaleLine(
                        cartLine = bonusCartLineTemplate,
                        lineOrder = plannedLines.size + 1,
                        quantity = bonus.quantityUnits,
                        subtotal = 0L,
                        itemType = bonusItemType,
                        unitType = UnitType.UNIT,
                        itemNameSnapshot = "${bonusProduct.productName} (${bonus.quantityUnits} pcs • $suffix)",
                        discountAllocated = 0L,
                        netTotal = 0L,
                        unitInventoryItem = bonusInvItem,
                        components = emptyList(),
                        service = null,
                        isPromoBonusLine = true
                    )
                }
            }
        }

        // 9. Dry-run FIFO stock check across ALL planned consumptions BEFORE inserting PROCESSING attempt!
        val dryRunCheck = simulateFifoAvailability(
            tenantId = session.tenantId,
            plannedLines = plannedLines
        )
        if (dryRunCheck is DomainResult.Failure) {
            return PrepareCheckoutResult.ImmediateReturn(dryRunCheck)
        }

        val targetAttemptId = existingAttempt?.id ?: idGenerator()
        val reusingExisting = existingAttempt != null
        val updateToProcessing = existingAttempt == null ||
            existingAttempt.status == CheckoutAttemptStatus.FAILED.name ||
            cart.status != RoomCartRepository.STATUS_CHECKOUT_PROCESSING

        return PrepareCheckoutResult.ReadyToExecute(
            attemptId = targetAttemptId,
            reusingExistingAttempt = reusingExisting,
            updateAttemptToProcessing = updateToProcessing,
            payloadHash = payloadHash,
            cart = cart,
            cartLines = cartLines,
            customerId = resolvedCustomer?.id,
            customerMemberNumberSnapshot = resolvedCustomer?.memberNumber,
            customerName = normalizedCustomerName,
            customerContact = normalizedCustomerContact,
            validatedPayments = validatedPayments,
            grossTotal = grossTotal,
            discountEvaluation = effectiveT08Discount,
            promotionEvaluations = promoSelection.appliedPromotions,
            discountTotal = discountTotal,
            grandTotal = grandTotal,
            plannedLines = plannedLines,
            consumedApprovalIds = consumedApprovalIds.distinct(),
            bisiRedemption = bisiPlan
        )
    }

    private suspend fun executeAtomicCommitLocked(
        session: SessionContext,
        input: CheckoutCartInput,
        ready: PrepareCheckoutResult.ReadyToExecute,
        allowCostView: Boolean
    ): DomainResult<SettledTransactionSummary> {
        val tenantId = session.tenantId.value
        val actorUserId = session.userId.value
        var result: DomainResult<SettledTransactionSummary>? = null

        database.withTransaction {
            val now = clockProvider.nowEpochMillis()
            val liveCheck = requireLiveCheckoutState(session, now)
            if (liveCheck is DomainResult.Failure) {
                result = liveCheck
                return@withTransaction
            }

            val tenant = tenantDao.getTenantById(tenantId)!!
            val actor = tenantDao.getUser(tenantId, actorUserId)!!
            val storeProfile = onboardingDao.getStoreProfileByTenant(tenantId)

            val attempt = checkoutDao.getAttemptById(tenantId, ready.attemptId)
                ?: return@withTransaction Unit.also {
                    result = DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Record attempt checkout tidak ditemukan."
                    )
                }

            val existingTx = checkoutDao.getSaleTransactionByAttemptId(tenantId, attempt.id)
            if (existingTx != null) {
                val summary = loadSettledTransactionSummaryLocked(
                    tenantId = tenantId,
                    tx = existingTx,
                    allowCostView = allowCostView,
                    isIdempotentReplay = true
                )
                result = DomainResult.Success(summary, operationId = existingTx.id)
                return@withTransaction
            }

            val txId = idGenerator()
            val trxNumber = generateNextTransactionNumberLocked(tenantId, now)
            val storeNameSnapshot = storeProfile?.receiptStoreName?.takeIf { it.isNotBlank() } ?: tenant.storeName

            val txEntity = SaleTransactionEntity(
                id = txId,
                tenantId = tenantId,
                transactionNumber = trxNumber,
                cartId = ready.cart.id,
                checkoutAttemptId = attempt.id,
                customerId = ready.customerId,
                customerMemberNumberSnapshot = ready.customerMemberNumberSnapshot,
                customerNameSnapshot = ready.customerName,
                customerContactSnapshot = ready.customerContact,
                cashierUserId = actor.id,
                cashierNameSnapshot = actor.displayName,
                storeNameSnapshot = storeNameSnapshot,
                storeAddressSnapshot = storeProfile?.storeAddress,
                storePhoneSnapshot = storeProfile?.storePhone,
                status = SaleTransactionStatus.SETTLED.name,
                grossTotal = ready.grossTotal,
                discountTotal = ready.discountTotal,
                grandTotal = ready.grandTotal,
                settledAt = now,
                createdAt = now
            )
            checkoutDao.insertSaleTransaction(txEntity)

            // Maintain in-memory mutable FIFO batch cache per inventoryItemId so multiple lines/services
            // sharing the same inventory item allocate strictly sequentially without colliding.
            val batchCache = mutableMapOf<String, MutableList<InventoryBatchRecord>>()
            var ledgerSequence = 0

            suspend fun allocateAndConsumeFifo(
                inventoryItem: InventoryItemEntity,
                quantity: Int,
                unitType: UnitType,
                movementType: StockConsumptionMovementType,
                referenceType: String,
                referenceId: String,
                reason: String
            ): FifoAllocationPlan {
                val itemBatches = batchCache.getOrPut(inventoryItem.id) {
                    stockDao.getBatchesForItemFifo(tenantId, inventoryItem.id)
                        .map { it.toBatchRecord() }
                        .toMutableList()
                }
                val planRes = FifoCostCalculator.planAllocations(
                    tenantId = session.tenantId,
                    expectedItemId = InventoryItemId(inventoryItem.id),
                    expectedUnitType = unitType,
                    requestedQuantity = quantity,
                    allItemBatches = itemBatches
                )
                if (planRes is DomainResult.Failure) {
                    throw StockPlanFailureException(planRes)
                }
                val plan = (planRes as DomainResult.Success).data

                ledgerSequence += 1
                val ledgerId = idGenerator()
                val ledgerBatchId = if (plan.slices.size == 1) plan.slices.single().batchId else null
                val ledgerKey = FifoCostCalculator.deriveConsumptionLedgerIdempotencyKey(
                    "t09:${attempt.id}:${referenceType}:${referenceId}:${inventoryItem.id}:${ledgerSequence}"
                )
                val ledgerEntity = InventoryLedgerEntity(
                    id = ledgerId,
                    tenantId = tenantId,
                    inventoryItemId = inventoryItem.id,
                    batchId = ledgerBatchId,
                    movementType = movementType.name,
                    quantityDelta = -quantity,
                    referenceType = referenceType,
                    referenceId = referenceId,
                    reasonCategory = null,
                    reason = reason,
                    actorUserId = actor.id,
                    occurredAt = now,
                    idempotencyKey = ledgerKey
                )
                stockDao.insertInventoryLedger(ledgerEntity)

                for (slice in plan.slices) {
                    val updated = stockDao.consumeInventoryBatchOptimistic(
                        tenantId = tenantId,
                        batchId = slice.batchId,
                        expectedRemainingQuantity = slice.remainingQuantityBefore,
                        expectedRemainingAcquisitionCostTotal = slice.remainingAcquisitionCostBefore,
                        newRemainingQuantity = slice.remainingQuantityAfter,
                        newRemainingAcquisitionCostTotal = slice.remainingAcquisitionCostAfter
                    )
                    if (updated != 1) {
                        throw OptimisticStockConflictException()
                    }
                    stockDao.insertStockBatchAllocation(
                        StockBatchAllocationEntity(
                            id = idGenerator(),
                            tenantId = tenantId,
                            inventoryLedgerId = ledgerId,
                            batchId = slice.batchId,
                            quantity = slice.allocatedQuantity,
                            allocatedCostTotal = slice.allocatedCostTotal,
                            createdAt = now
                        )
                    )
                    val cacheIdx = itemBatches.indexOfFirst { it.id == slice.batchId }
                    if (cacheIdx >= 0) {
                        itemBatches[cacheIdx] = itemBatches[cacheIdx].copy(
                            remainingQuantity = slice.remainingQuantityAfter,
                            remainingAcquisitionCostTotal = slice.remainingAcquisitionCostAfter
                        )
                    }
                }
                return plan
            }

            val lineSummaries = ArrayList<SaleLineSummary>(ready.plannedLines.size)

            try {
                for (plannedLine in ready.plannedLines) {
                    val saleLineId = idGenerator()
                    val saleLineEntity = SaleLineEntity(
                        id = saleLineId,
                        tenantId = tenantId,
                        transactionId = txId,
                        sourceCartLineId = plannedLine.cartLine.id,
                        lineOrder = plannedLine.lineOrder,
                        itemType = plannedLine.itemType.name,
                        productId = plannedLine.cartLine.productId,
                        itemNameSnapshot = plannedLine.itemNameSnapshot,
                        quantity = plannedLine.quantity,
                        unitType = plannedLine.unitType.name,
                        unitPriceSnapshot = plannedLine.cartLine.unitPriceSnapshot,
                        subtotal = plannedLine.subtotal,
                        discountAllocated = plannedLine.discountAllocated,
                        netTotal = plannedLine.netTotal,
                        createdAt = now
                    )
                    checkoutDao.insertSaleLine(saleLineEntity)

                    val componentSummaries = mutableListOf<SaleLineComponentSummary>()
                    for (comp in plannedLine.components) {
                        val compId = idGenerator()
                        val plan = allocateAndConsumeFifo(
                            inventoryItem = comp.inventoryItem,
                            quantity = comp.quantityMl,
                            unitType = UnitType.ML,
                            movementType = comp.movementType,
                            referenceType = REFERENCE_TYPE_SALE_LINE_COMPONENT,
                            referenceId = compId,
                            reason = "Checkout $trxNumber"
                        )
                        val unitCostScaled = computeUnitCostScaled(plan.totalCostAmountIdr, comp.quantityMl)
                        val compEntity = SaleLineComponentEntity(
                            id = compId,
                            tenantId = tenantId,
                            saleLineId = saleLineId,
                            recipeId = comp.recipeId,
                            recipeVersion = comp.recipeVersion,
                            inventoryItemId = comp.inventoryItem.id,
                            componentNameSnapshot = comp.componentNameSnapshot,
                            percentageSnapshot = comp.percentageSnapshot,
                            quantityMl = comp.quantityMl,
                            sellPricePerMlSnapshot = comp.sellPricePerMlSnapshot,
                            billedAmount = comp.billedAmount,
                            unitCostScaledSnapshot = unitCostScaled,
                            costAmount = plan.totalCostAmountIdr,
                            componentOrder = comp.componentOrder
                        )
                        checkoutDao.insertSaleLineComponent(compEntity)
                        componentSummaries += compEntity.toSummary(allowCostView = allowCostView)
                    }

                    plannedLine.unitInventoryItem?.let { unitItem ->
                        allocateAndConsumeFifo(
                            inventoryItem = unitItem,
                            quantity = plannedLine.quantity,
                            unitType = UnitType.UNIT,
                            movementType = StockConsumptionMovementType.SALE_OUT,
                            referenceType = REFERENCE_TYPE_SALE_LINE,
                            referenceId = saleLineId,
                            reason = "Checkout $trxNumber"
                        )
                    }

                    val serviceSummaries = mutableListOf<SaleLineServiceSummary>()
                    plannedLine.service?.let { svc ->
                        val svcId = idGenerator()
                        val plan = allocateAndConsumeFifo(
                            inventoryItem = svc.methanolItem,
                            quantity = svc.totalMl,
                            unitType = UnitType.ML,
                            movementType = StockConsumptionMovementType.WASH_USE,
                            referenceType = REFERENCE_TYPE_SALE_LINE_SERVICE,
                            referenceId = svcId,
                            reason = "Cuci botol gratis $trxNumber"
                        )
                        val unitCostScaled = computeUnitCostScaled(plan.totalCostAmountIdr, svc.totalMl)
                        val svcEntity = SaleLineServiceEntity(
                            id = svcId,
                            tenantId = tenantId,
                            saleLineId = saleLineId,
                            serviceCode = svc.serviceCode,
                            serviceNameSnapshot = svc.serviceNameSnapshot,
                            inventoryItemId = svc.methanolItem.id,
                            bottleCount = svc.bottleCount,
                            mlPerBottle = svc.mlPerBottle,
                            totalMl = svc.totalMl,
                            servicePricePerBottle = 0L,
                            totalCharge = 0L,
                            unitCostScaledSnapshot = unitCostScaled,
                            costAmount = plan.totalCostAmountIdr
                        )
                        checkoutDao.insertSaleLineService(svcEntity)
                        serviceSummaries += svcEntity.toSummary(allowCostView = allowCostView)
                    }

                    lineSummaries += SaleLineSummary(
                        id = saleLineId,
                        transactionId = txId,
                        sourceCartLineId = plannedLine.cartLine.id,
                        lineOrder = plannedLine.lineOrder,
                        itemType = plannedLine.itemType,
                        productId = ProductId(plannedLine.cartLine.productId),
                        itemNameSnapshot = plannedLine.itemNameSnapshot,
                        quantity = plannedLine.quantity,
                        unitType = plannedLine.unitType,
                        unitPriceSnapshot = Rupiah(plannedLine.cartLine.unitPriceSnapshot),
                        subtotal = Rupiah(plannedLine.subtotal),
                        discountAllocated = Rupiah(plannedLine.discountAllocated),
                        netTotal = Rupiah(plannedLine.netTotal),
                        components = componentSummaries,
                        services = serviceSummaries
                    )
                }
            } catch (ex: StockPlanFailureException) {
                result = ex.failure
                throw ex
            }

            // Discount Application snapshot
            val discountAppRecord = ready.discountEvaluation?.let { eval ->
                val appId = idGenerator()
                val appEntity = DiscountApplicationEntity(
                    id = appId,
                    tenantId = tenantId,
                    transactionId = txId,
                    discountPolicyId = eval.policy.id,
                    policyNameSnapshot = eval.policy.name,
                    discountTypeSnapshot = eval.policy.discountType.name,
                    valueSnapshot = eval.policy.value,
                    conditionsSnapshot = eval.conditionsSnapshotJson,
                    actualDiscount = eval.actualDiscount.amount,
                    createdAt = now
                )
                checkoutDao.insertDiscountApplication(appEntity)
                DiscountApplicationRecord(
                    id = appEntity.id,
                    tenantId = session.tenantId,
                    transactionId = txId,
                    discountPolicyId = appEntity.discountPolicyId,
                    policyNameSnapshot = appEntity.policyNameSnapshot,
                    discountTypeSnapshot = eval.policy.discountType,
                    valueSnapshot = appEntity.valueSnapshot,
                    conditionsSnapshotJson = appEntity.conditionsSnapshot,
                    actualDiscount = Rupiah(appEntity.actualDiscount),
                    createdAtEpochMillis = appEntity.createdAt
                )
            }

            // T17: Simpan snapshot promosi, penukaran reward BISI, poin loyalitas, & kunjungan BISI atomik
            val redeemedBisiRecord = if (ready.bisiRedemption != null && ready.customerId != null) {
                promoLoyaltyRepo.redeemBisiRewardForCheckoutLocked(
                    tenantId = tenantId,
                    customerId = ready.customerId,
                    transactionId = txId,
                    transactionNumber = trxNumber,
                    maxFreeRefillMlSnapshot = ready.bisiRedemption.allocation.maxFreeRefillMl,
                    freeRefillMlSnapshot = ready.bisiRedemption.allocation.freeRefillMl,
                    totalRefillMlSnapshot = ready.bisiRedemption.allocation.totalRefillMl,
                    paidExcessMlSnapshot = ready.bisiRedemption.allocation.paidExcessMl,
                    rewardLabelSnapshot = ready.bisiRedemption.rewardLabelSnapshot,
                    actorUserId = actor.id,
                    nowEpochMillis = now
                )
            } else {
                null
            }
            val loyaltyCommitOutcome = promoLoyaltyRepo.recordCheckoutPromotionAndLoyaltyLocked(
                tenantId = session.tenantId,
                transactionId = txId,
                transactionNumber = trxNumber,
                customerId = ready.customerId,
                actorUserId = actor.id,
                grandTotalRupiah = ready.grandTotal,
                hasAtLeastOneRefillLine = ready.plannedLines.any {
                    it.itemType == SaleItemType.REFILL && !it.isFreeBisiSlice && !it.isPromoBonusLine
                },
                appliedPromotions = ready.promotionEvaluations,
                nowEpochMillis = now
            )

            // Payments
            val paymentRecords = ArrayList<PaymentRecord>(ready.validatedPayments.size)
            for (pay in ready.validatedPayments) {
                val paymentId = idGenerator()
                val entity = PaymentEntity(
                    id = paymentId,
                    tenantId = tenantId,
                    transactionId = txId,
                    method = pay.method.name,
                    amount = pay.amount.amount,
                    referenceNote = pay.referenceNote,
                    status = pay.status.name,
                    recordedBy = actor.id,
                    recordedAt = now
                )
                checkoutDao.insertPayment(entity)
                paymentRecords += entity.toRecord()
            }

            // T10: Bila kasir membuka sesi kas aktif, catat pemasukan tunai SALE_CASH atomik (TRANSFER/QRIS dikecualikan)
            val openCashSession = cashSessionDao.getOpenSessionForCashier(tenantId, actor.id)
            if (openCashSession != null) {
                for (payRecord in paymentRecords) {
                    if (payRecord.method == PaymentMethod.CASH && payRecord.amount.amount > 0L) {
                        val existingMovement = cashSessionDao.getCashMovementByReference(
                            tenantId = tenantId,
                            cashSessionId = openCashSession.id,
                            referenceType = CashSessionConstants.REF_TYPE_PAYMENT,
                            referenceId = payRecord.id
                        )
                        if (existingMovement == null) {
                            cashSessionDao.insertCashMovement(
                                CashMovementEntity(
                                    id = idGenerator(),
                                    tenantId = tenantId,
                                    cashSessionId = openCashSession.id,
                                    direction = "IN",
                                    category = "SALE_CASH",
                                    amount = payRecord.amount.amount,
                                    reason = "Penjualan tunai $trxNumber",
                                    actorUserId = actor.id,
                                    approvedBy = null,
                                    occurredAt = now,
                                    referenceType = CashSessionConstants.REF_TYPE_PAYMENT,
                                    referenceId = payRecord.id
                                )
                            )
                        }
                    }
                }
            }

            // Consume approved stock usage approvals so they cannot be reused
            for (approvalId in ready.consumedApprovalIds) {
                AuditHashChain.append(
                    dao = onboardingDao,
                    tenantId = tenantId,
                    actorUserId = actor.id,
                    action = AUDIT_ACTION_APPROVAL_CONSUMED,
                    objectType = "stock_usage_approval",
                    objectId = approvalId,
                    reason = "CHECKOUT_SETTLED",
                    changeSummary = "transaction_id=$txId",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
            }

            // Mark cart COMPLETED and checkout_attempt SUCCEEDED
            checkoutDao.updateCartStatus(
                tenantId = tenantId,
                cartId = ready.cart.id,
                status = RoomCartRepository.STATUS_COMPLETED,
                updatedAt = now
            )
            checkoutDao.updateAttemptStatus(
                tenantId = tenantId,
                attemptId = attempt.id,
                status = CheckoutAttemptStatus.SUCCEEDED.name,
                resultTransactionId = txId,
                errorCode = null,
                updatedAt = now
            )

            // Hash-chained audit log (NO cost/HPP/methanol ml leaked)
            AuditHashChain.append(
                dao = onboardingDao,
                tenantId = tenantId,
                actorUserId = actor.id,
                action = "SALE_TRANSACTION_SETTLED",
                objectType = "sale_transaction",
                objectId = txId,
                reason = "CHECKOUT_SETTLED",
                changeSummary = "trx_number=$trxNumber;grand_total=${ready.grandTotal};discount_total=${ready.discountTotal};lines=${lineSummaries.size};payments=${paymentRecords.size}",
                occurredAt = now,
                idGenerator = idGenerator
            )

            result = DomainResult.Success(
                data = SettledTransactionSummary(
                    transactionId = txId,
                    tenantId = session.tenantId,
                    transactionNumber = trxNumber,
                    cartId = ready.cart.id,
                    checkoutAttemptId = attempt.id,
                    customerId = ready.customerId,
                    customerMemberNumberSnapshot = ready.customerMemberNumberSnapshot,
                    customerNameSnapshot = ready.customerName,
                    customerContactSnapshot = ready.customerContact,
                    cashierUserId = session.userId,
                    cashierNameSnapshot = actor.displayName,
                    storeNameSnapshot = storeNameSnapshot,
                    storeAddressSnapshot = storeProfile?.storeAddress,
                    storePhoneSnapshot = storeProfile?.storePhone,
                    status = SaleTransactionStatus.SETTLED,
                    grossTotal = Rupiah(ready.grossTotal),
                    discountTotal = Rupiah(ready.discountTotal),
                    grandTotal = Rupiah(ready.grandTotal),
                    settledAtEpochMillis = now,
                    lines = lineSummaries,
                    payments = paymentRecords,
                    discountApplication = discountAppRecord,
                    isCostRedacted = !allowCostView,
                    isIdempotentReplay = false,
                    promotionApplications = loyaltyCommitOutcome.promotionApplications,
                    earnedLoyaltyPoints = loyaltyCommitOutcome.earnedLoyaltyPoints,
                    bisiVisitRecorded = loyaltyCommitOutcome.bisiVisitRecorded,
                    bisiRewardEarned = loyaltyCommitOutcome.bisiRewardEarned,
                    bisiRewardRedeemed = redeemedBisiRecord != null,
                    bisiMaxFreeRefillMlSnapshot = redeemedBisiRecord?.bisiMaxFreeRefillMlSnapshot,
                    bisiFreeRefillMl = redeemedBisiRecord?.freeRefillMlSnapshot,
                    bisiPaidExcessMl = redeemedBisiRecord?.paidExcessMlSnapshot
                ),
                operationId = txId
            )
        }.also {
            // If StockPlanFailureException caused transaction rollback, it's already handled
        }

        return result ?: DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Checkout gagal diselesaikan.",
            retryable = true
        )
    }

    private class StockPlanFailureException(val failure: DomainResult.Failure) : RuntimeException(failure.safeMessage)

    private suspend fun simulateFifoAvailability(
        tenantId: TenantId,
        plannedLines: List<PlannedSaleLine>
    ): DomainResult<Unit> {
        val simulatedBatches = mutableMapOf<String, MutableList<InventoryBatchRecord>>()

        suspend fun checkAndConsumeInMemory(
            item: InventoryItemEntity,
            quantity: Int,
            unitType: UnitType
        ): DomainResult<Unit> {
            val batches = simulatedBatches.getOrPut(item.id) {
                stockDao.getBatchesForItemFifo(tenantId.value, item.id)
                    .map { it.toBatchRecord() }
                    .toMutableList()
            }
            val planRes = FifoCostCalculator.planAllocations(
                tenantId = tenantId,
                expectedItemId = InventoryItemId(item.id),
                expectedUnitType = unitType,
                requestedQuantity = quantity,
                allItemBatches = batches
            )
            if (planRes is DomainResult.Failure) {
                return DomainResult.Failure(
                    code = planRes.code,
                    safeMessage = if (planRes.code == ErrorCode.INSUFFICIENT_STOCK) {
                        "Stok \"${item.itemName}\" tidak mencukupi (butuh $quantity ${unitType.name.lowercase()})."
                    } else {
                        planRes.safeMessage
                    },
                    fieldErrors = planRes.fieldErrors,
                    retryable = false
                )
            }
            val plan = (planRes as DomainResult.Success).data
            for (slice in plan.slices) {
                val idx = batches.indexOfFirst { it.id == slice.batchId }
                if (idx >= 0) {
                    batches[idx] = batches[idx].copy(
                        remainingQuantity = slice.remainingQuantityAfter,
                        remainingAcquisitionCostTotal = slice.remainingAcquisitionCostAfter
                    )
                }
            }
            return DomainResult.Success(Unit)
        }

        for (line in plannedLines) {
            for (comp in line.components) {
                val res = checkAndConsumeInMemory(comp.inventoryItem, comp.quantityMl, UnitType.ML)
                if (res is DomainResult.Failure) return res
            }
            line.unitInventoryItem?.let { unitItem ->
                val res = checkAndConsumeInMemory(unitItem, line.quantity, UnitType.UNIT)
                if (res is DomainResult.Failure) return res
            }
            line.service?.let { svc ->
                val res = checkAndConsumeInMemory(svc.methanolItem, svc.totalMl, UnitType.ML)
                if (res is DomainResult.Failure) return res
            }
        }
        return DomainResult.Success(Unit)
    }

    private suspend fun verifyCashierUsageLimitAndApproval(
        session: SessionContext,
        cartLineId: String,
        inventoryItem: InventoryItemEntity,
        neededMl: Int,
        activeLimits: Map<String, com.sumberbarokah.posparfumrefill.data.local.entity.CashierUsageLimitEntity>,
        alreadyConsumedApprovalIds: List<String>
    ): DomainResult<String?> {
        if (session.role != UserRole.CASHIER) {
            return DomainResult.Success(null)
        }
        val limit = activeLimits[inventoryItem.id] ?: return DomainResult.Success(null)
        if (neededMl <= limit.maxMlPerSaleLine) {
            return DomainResult.Success(null)
        }

        val candidateApprovals = checkoutDao.getStockUsageApprovalsForCashierItem(
            tenantId = session.tenantId.value,
            cashierUserId = session.userId.value,
            inventoryItemId = inventoryItem.id
        )

        val eligible = candidateApprovals
            .filter {
                it.status == StockUsageApprovalStatus.APPROVED.name &&
                    it.requestedMl >= neededMl &&
                    it.id !in alreadyConsumedApprovalIds
            }
            .sortedByDescending { approval ->
                val matchesLineRef = approval.requestReference == cartLineId ||
                    approval.requestReference == "cart_line:$cartLineId"
                if (matchesLineRef) 1 else 0
            }

        for (approval in eligible) {
            val alreadyConsumedAudits = stockDao.getAuditLogsForObject(
                tenantId = session.tenantId.value,
                objectType = "stock_usage_approval",
                objectId = approval.id,
                action = AUDIT_ACTION_APPROVAL_CONSUMED
            )
            if (alreadyConsumedAudits.isEmpty()) {
                return DomainResult.Success(approval.id)
            }
        }

        return DomainResult.Failure(
            code = ErrorCode.USAGE_LIMIT_EXCEEDED,
            safeMessage = "Pemakaian \"${inventoryItem.itemName}\" ($neededMl ml) melebihi batas kasir (${limit.maxMlPerSaleLine} ml) dan memerlukan persetujuan Pemilik Toko.",
            fieldErrors = mapOf("stock_usage_approval" to FieldValidationCode.OUT_OF_RANGE),
            retryable = false
        )
    }

    private suspend fun requireLiveCheckoutState(
        session: SessionContext,
        nowEpochMillis: Long
    ): DomainResult<Unit> {
        val tenantId = session.tenantId.value
        val actorUserId = session.userId.value

        val tenant = tenantDao.getTenantById(tenantId)
            ?: return DomainResult.Failure(
                code = ErrorCode.SESSION_INVALID,
                safeMessage = "Data toko aktif tidak ditemukan. Silakan masuk kembali."
            )
        if (tenant.status != TenantStatus.ACTIVE) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Status toko tidak aktif dan tidak dapat melakukan transaksi."
            )
        }

        val actor = tenantDao.getUser(tenantId, actorUserId)
        if (actor == null || actor.tenantId != tenantId || actor.role != session.role || actor.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pengguna tidak aktif atau tidak sesuai dengan sesi aktif."
            )
        }

        if (session.role == UserRole.CASHIER) {
            val override = tenantDao.getPermission(tenantId, actorUserId, InventoryCostConstants.PERMISSION_CREATE_SALE)
            if (override != null && override.isAllowed == 0) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Izin transaksi penjualan untuk akun kasir ini sedang dinonaktifkan."
                )
            }
        }

        // Evaluate live license_state in DB when provisioned
        val dbLicense = onboardingDao.getLicenseStateByTenant(tenantId)
        if (dbLicense != null) {
            val eval = LicensePolicyEvaluator.evaluate(
                state = dbLicense.toRecord(),
                nowEpochMillis = nowEpochMillis,
                expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
            )
            val entitlementCheck = LicensePolicyEvaluator.requireEntitlement(
                evaluation = eval,
                entitlement = LicenseEntitlement.POS_TRANSACTION
            )
            if (entitlementCheck is DomainResult.Failure) {
                return entitlementCheck
            }
        }

        // Evaluate live device_binding in DB when bindings exist for tenant
        val bindings = onboardingDao.getDeviceBindingsByTenant(tenantId)
        if (bindings.isNotEmpty()) {
            val hasMatchedActive = bindings.any {
                it.bindingStatus == "ACTIVE" && it.deviceFingerprint == session.deviceId.value
            }
            if (!hasMatchedActive) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Perangkat ini tidak memiliki binding aktif untuk melakukan transaksi."
                )
            }
        }

        return DomainResult.Success(Unit)
    }

    private fun validatePreliminaryPaymentFormat(input: CheckoutCartInput): DomainResult<List<ValidatedPaymentLine>> {
        val list = ArrayList<ValidatedPaymentLine>(input.payments.size)
        for ((index, p) in input.payments.withIndex()) {
            if (p.amount.amount < 0L) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Nominal pembayaran tidak boleh negatif.",
                    fieldErrors = mapOf("payments[$index].amount" to FieldValidationCode.NEGATIVE_NOT_ALLOWED)
                )
            }
            list += ValidatedPaymentLine(
                method = p.method,
                amount = p.amount,
                referenceNote = p.referenceNote?.trim()?.ifEmpty { null },
                status = if (p.method == PaymentMethod.CASH) PaymentStatus.CONFIRMED else PaymentStatus.RECORDED
            )
        }
        return DomainResult.Success(list)
    }

    private suspend fun generateNextTransactionNumberLocked(
        tenantId: String,
        nowEpochMillis: Long
    ): String {
        val localDate = Instant.ofEpochMilli(nowEpochMillis).atZone(zoneId).toLocalDate()
        val prefix = "TRX-${localDate.format(TRX_DATE_FORMATTER)}-"
        val existingNumbers = checkoutDao.getTransactionNumbersByPrefix(tenantId, "$prefix%")
        val maxSeq = existingNumbers
            .mapNotNull { it.removePrefix(prefix).toIntOrNull() }
            .maxOrNull() ?: 0
        val nextSeq = maxSeq + 1
        return "$prefix${nextSeq.toString().padStart(6, '0')}"
    }

    private suspend fun loadSettledTransactionSummaryLocked(
        tenantId: String,
        tx: SaleTransactionEntity,
        allowCostView: Boolean,
        isIdempotentReplay: Boolean
    ): SettledTransactionSummary {
        val saleLines = checkoutDao.getSaleLinesByTransaction(tenantId, tx.id)
        val lineIds = saleLines.map { it.id }
        val compsByLine = if (lineIds.isEmpty()) {
            emptyMap()
        } else {
            checkoutDao.getSaleLineComponentsByLines(tenantId, lineIds).groupBy { it.saleLineId }
        }
        val servicesByLine = if (lineIds.isEmpty()) {
            emptyMap()
        } else {
            checkoutDao.getSaleLineServicesByLines(tenantId, lineIds).groupBy { it.saleLineId }
        }
        val payments = checkoutDao.getPaymentsByTransaction(tenantId, tx.id).map { it.toRecord() }
        val discountApp = checkoutDao.getDiscountApplicationsByTransaction(tenantId, tx.id).firstOrNull()?.let { app ->
            DiscountApplicationRecord(
                id = app.id,
                tenantId = TenantId(app.tenantId),
                transactionId = app.transactionId,
                discountPolicyId = app.discountPolicyId,
                policyNameSnapshot = app.policyNameSnapshot,
                discountTypeSnapshot = DiscountType.fromRaw(app.discountTypeSnapshot) ?: DiscountType.FIXED,
                valueSnapshot = app.valueSnapshot,
                conditionsSnapshotJson = app.conditionsSnapshot,
                actualDiscount = Rupiah(app.actualDiscount),
                createdAtEpochMillis = app.createdAt
            )
        }

        val lineSummaries = saleLines.map { line ->
            SaleLineSummary(
                id = line.id,
                transactionId = line.transactionId,
                sourceCartLineId = line.sourceCartLineId,
                lineOrder = line.lineOrder,
                itemType = parseSaleItemType(line.itemType) ?: SaleItemType.ACCESSORY,
                productId = line.productId?.let(::ProductId),
                itemNameSnapshot = line.itemNameSnapshot,
                quantity = line.quantity,
                unitType = parseUnitType(line.unitType) ?: UnitType.UNIT,
                unitPriceSnapshot = Rupiah(line.unitPriceSnapshot),
                subtotal = Rupiah(line.subtotal),
                discountAllocated = Rupiah(line.discountAllocated),
                netTotal = Rupiah(line.netTotal),
                components = compsByLine[line.id].orEmpty().map { it.toSummary(allowCostView) },
                services = servicesByLine[line.id].orEmpty().map { it.toSummary(allowCostView) }
            )
        }

        val promoApps = promoLoyaltyRepo.getPromotionApplicationsForTransactionLocked(tenantId, tx.id)
        val earnedPts = tx.customerId?.let {
            database.promotionLoyaltyDao().getEarnedPointsForTransaction(tenantId, it, tx.id)
        } ?: 0L
        val visitRecorded = tx.customerId?.let {
            database.promotionLoyaltyDao().getVisitByTransaction(tenantId, tx.id) != null
        } ?: false
        val redeemedBisi = promoLoyaltyRepo.getRedeemedBisiForTransactionLocked(tenantId, tx.id)

        return SettledTransactionSummary(
            transactionId = tx.id,
            tenantId = TenantId(tx.tenantId),
            transactionNumber = tx.transactionNumber,
            cartId = tx.cartId,
            checkoutAttemptId = tx.checkoutAttemptId,
            customerId = tx.customerId,
            customerMemberNumberSnapshot = tx.customerMemberNumberSnapshot,
            customerNameSnapshot = tx.customerNameSnapshot ?: "Pelanggan Umum",
            customerContactSnapshot = tx.customerContactSnapshot,
            cashierUserId = UserId(tx.cashierUserId),
            cashierNameSnapshot = tx.cashierNameSnapshot,
            storeNameSnapshot = tx.storeNameSnapshot,
            storeAddressSnapshot = tx.storeAddressSnapshot,
            storePhoneSnapshot = tx.storePhoneSnapshot,
            status = SaleTransactionStatus.fromRaw(tx.status) ?: SaleTransactionStatus.SETTLED,
            grossTotal = Rupiah(tx.grossTotal),
            discountTotal = Rupiah(tx.discountTotal),
            grandTotal = Rupiah(tx.grandTotal),
            settledAtEpochMillis = tx.settledAt,
            lines = lineSummaries,
            payments = payments,
            discountApplication = discountApp,
            isCostRedacted = !allowCostView,
            isIdempotentReplay = isIdempotentReplay,
            promotionApplications = promoApps,
            earnedLoyaltyPoints = earnedPts,
            bisiVisitRecorded = visitRecorded,
            bisiRewardRedeemed = redeemedBisi != null,
            bisiMaxFreeRefillMlSnapshot = redeemedBisi?.bisiMaxFreeRefillMlSnapshot,
            bisiFreeRefillMl = redeemedBisi?.freeRefillMlSnapshot,
            bisiPaidExcessMl = redeemedBisi?.paidExcessMlSnapshot
        )
    }

    private suspend fun markAttemptFailedAndRestoreCartSafely(
        tenantId: String,
        attemptId: String,
        cartId: String,
        errorCode: String
    ) {
        try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val attempt = checkoutDao.getAttemptById(tenantId, attemptId)
                if (attempt != null && attempt.status != CheckoutAttemptStatus.SUCCEEDED.name) {
                    val existingTx = checkoutDao.getSaleTransactionByAttemptId(tenantId, attempt.id)
                    if (existingTx == null) {
                        checkoutDao.updateAttemptStatus(
                            tenantId = tenantId,
                            attemptId = attempt.id,
                            status = CheckoutAttemptStatus.FAILED.name,
                            resultTransactionId = null,
                            errorCode = errorCode,
                            updatedAt = now
                        )
                        val cart = checkoutDao.getCartById(tenantId, cartId)
                        if (cart != null && cart.status == RoomCartRepository.STATUS_CHECKOUT_PROCESSING) {
                            checkoutDao.updateCartStatus(
                                tenantId = tenantId,
                                cartId = cartId,
                                status = RoomCartRepository.STATUS_ACTIVE,
                                updatedAt = now
                            )
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Best-effort cleanup; if cleanup itself fails, attempt stays PROCESSING/NEEDS_VERIFICATION for reconciliation
        }
    }

    private suspend fun markAttemptFailedByLookupSafely(
        tenantId: String,
        attemptId: String,
        errorCode: String
    ) {
        val attempt = runCatching { checkoutDao.getAttemptById(tenantId, attemptId) }.getOrNull() ?: return
        markAttemptFailedAndRestoreCartSafely(
            tenantId = tenantId,
            attemptId = attempt.id,
            cartId = attempt.cartId,
            errorCode = errorCode
        )
    }

    private fun computeUnitCostScaled(totalCostAmountIdr: Long, totalQuantity: Int): Long {
        if (totalQuantity <= 0 || totalCostAmountIdr <= 0L) return 0L
        return BigInteger.valueOf(totalCostAmountIdr)
            .multiply(BigInteger.valueOf(InventoryCostConstants.COST_SCALE))
            .divide(BigInteger.valueOf(totalQuantity.toLong()))
            .longValueExact()
    }

    private fun parseSaleItemType(raw: String): SaleItemType? =
        SaleItemType.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }

    private fun parseUnitType(raw: String): UnitType? =
        UnitType.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }

    companion object {
        private val TRX_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE
        const val REFERENCE_TYPE_SALE_LINE = "SALE_LINE"
        const val REFERENCE_TYPE_SALE_LINE_COMPONENT = "SALE_LINE_COMPONENT"
        const val REFERENCE_TYPE_SALE_LINE_SERVICE = "SALE_LINE_SERVICE"
        const val AUDIT_ACTION_APPROVAL_CONSUMED = "STOCK_USAGE_APPROVAL_CONSUMED"
    }
}

private fun CheckoutAttemptEntity.toSummary(): CheckoutAttemptSummary = CheckoutAttemptSummary(
    id = id,
    tenantId = TenantId(tenantId),
    cartId = cartId,
    idempotencyKey = idempotencyKey,
    payloadHash = payloadHash,
    status = CheckoutAttemptStatus.fromRaw(status) ?: CheckoutAttemptStatus.NEEDS_VERIFICATION,
    resultTransactionId = resultTransactionId,
    errorCode = errorCode,
    createdAtEpochMillis = createdAt,
    updatedAtEpochMillis = updatedAt
)

private fun SaleLineComponentEntity.toSummary(allowCostView: Boolean): SaleLineComponentSummary =
    SaleLineComponentSummary(
        id = id,
        saleLineId = saleLineId,
        recipeId = recipeId?.let(::RecipeId),
        recipeVersion = recipeVersion,
        inventoryItemId = InventoryItemId(inventoryItemId),
        componentNameSnapshot = componentNameSnapshot,
        percentageSnapshot = RecipePercentage(percentageSnapshot),
        quantityMl = Milliliter(quantityMl),
        sellPricePerMlSnapshot = Rupiah(sellPricePerMlSnapshot),
        billedAmount = Rupiah(billedAmount),
        costAmount = if (allowCostView) costAmount else null,
        componentOrder = componentOrder
    )

private fun SaleLineServiceEntity.toSummary(allowCostView: Boolean): SaleLineServiceSummary =
    SaleLineServiceSummary(
        id = id,
        saleLineId = saleLineId,
        serviceCode = serviceCode,
        serviceNameSnapshot = serviceNameSnapshot,
        bottleCount = bottleCount,
        servicePricePerBottle = Rupiah(servicePricePerBottle),
        totalCharge = Rupiah(totalCharge),
        customerDisplayLabel = CUSTOMER_LABEL_FREE_METHANOL_WASH,
        mlPerBottle = if (allowCostView) mlPerBottle else null,
        totalMl = if (allowCostView) totalMl else null,
        costAmount = if (allowCostView) costAmount else null
    )

private fun PaymentEntity.toRecord(): PaymentRecord = PaymentRecord(
    id = id,
    tenantId = TenantId(tenantId),
    transactionId = transactionId,
    method = PaymentMethod.fromRaw(method) ?: PaymentMethod.CASH,
    amount = Rupiah(amount),
    referenceNote = referenceNote,
    status = PaymentStatus.fromRaw(status) ?: PaymentStatus.RECORDED,
    recordedBy = UserId(recordedBy),
    recordedAtEpochMillis = recordedAt
)

private fun StockUsageApprovalEntity.toRecord(): StockUsageApprovalRecord = StockUsageApprovalRecord(
    id = id,
    tenantId = TenantId(tenantId),
    requestReference = requestReference,
    inventoryItemId = InventoryItemId(inventoryItemId),
    requestedMl = Milliliter(requestedMl),
    cashierUserId = UserId(cashierUserId),
    status = StockUsageApprovalStatus.fromRaw(status) ?: StockUsageApprovalStatus.PENDING,
    decidedBy = decidedBy?.let(::UserId),
    decidedAtEpochMillis = decidedAt,
    reason = reason,
    createdAtEpochMillis = createdAt
)

private fun InventoryBatchEntity.toBatchRecord(): InventoryBatchRecord = InventoryBatchRecord(
    id = id,
    tenantId = TenantId(tenantId),
    inventoryItemId = InventoryItemId(inventoryItemId),
    purchaseLineId = purchaseLineId,
    receivedAtEpochMillis = receivedAt,
    expiryDateEpochMillis = expiryDate,
    initialQuantity = initialQuantity,
    remainingQuantity = remainingQuantity,
    unitType = UnitType.valueOf(unitType),
    acquisitionCostTotal = acquisitionCostTotal,
    unitCostScaled = unitCostScaled,
    remainingAcquisitionCostTotal = remainingAcquisitionCostTotal,
    createdAtEpochMillis = createdAt,
    sourceStockAdjustmentId = sourceStockAdjustmentId
)

private fun DiscountPolicyEntity.toDomainRecord(): DomainResult<DiscountPolicyRecord> {
    val parsedType = DiscountType.fromRaw(discountType)
        ?: return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Jenis diskon pada policy tidak valid."
        )
    val parsedConditions = when (val res = DiscountConditionsCodec.decodeConditions(conditionsJson)) {
        is DomainResult.Success -> res.data
        is DomainResult.Failure -> return res
    }
    return DomainResult.Success(
        DiscountPolicyRecord(
            id = id,
            tenantId = TenantId(tenantId),
            name = name,
            discountType = parsedType,
            value = value,
            conditions = parsedConditions,
            conditionsJson = conditionsJson,
            startsAtEpochMillis = startsAt,
            endsAtEpochMillis = endsAt,
            isActive = isActive == 1,
            createdBy = UserId(createdBy),
            createdAtEpochMillis = createdAt
        )
    )
}

private fun LicenseStateEntity.toRecord(): LicenseStateRecord = LicenseStateRecord(
    id = id,
    tenantId = TenantId(tenantId),
    planCode = planCode,
    subscriptionStatus = subscriptionStatus,
    demoStartedAtEpochMillis = demoStartedAt,
    demoExpiresAtEpochMillis = demoExpiresAt,
    paidPeriodStartedAtEpochMillis = paidPeriodStartedAt,
    paidPeriodExpiresAtEpochMillis = paidPeriodExpiresAt,
    graceExpiresAtEpochMillis = graceExpiresAt,
    recoveryMode = recoveryMode == 1,
    lastVerifiedAtEpochMillis = lastVerifiedAt,
    lastTrustedTimeEpochMillis = lastTrustedTime,
    lastSequence = lastSequence,
    lastPayload = lastPayload?.copyOf(),
    lastSignature = lastSignature?.copyOf(),
    clockAnomaly = clockAnomaly == 1,
    updatedAtEpochMillis = updatedAt
)
