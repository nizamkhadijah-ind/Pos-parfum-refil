package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AuditLogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CashMovementEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CashSessionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.cash.ActiveCashSessionState
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementDirection
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementRecord
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementSnapshot
import com.sumberbarokah.posparfumrefill.domain.cash.CashRefundSnapshot
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionCalculator
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionConstants
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionRecord
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionRepository
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionStatus
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionSummary
import com.sumberbarokah.posparfumrefill.domain.cash.CloseCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionLockInfo
import com.sumberbarokah.posparfumrefill.domain.cash.OwnerCashCorrectionRecord
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementInput
import com.sumberbarokah.posparfumrefill.domain.cash.RecordOwnerCashCorrectionInput
import com.sumberbarokah.posparfumrefill.domain.cash.SettledPaymentSnapshot
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.LicensePolicyEvaluator
import com.sumberbarokah.posparfumrefill.domain.license.LicenseStateRecord
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Implementasi Room atomik untuk T10 — Sesi Kas Kasir.
 *
 * Jaminan:
 * - Isolasi ketat per `session.tenantId`.
 * - Satu sesi `OPEN` per tenant pada satu waktu; kasir lain tidak dapat mengambil alih sesi aktif.
 * - `expected_cash = opening_cash + settled_cash_sales + non_sale_cash_in - non_sale_cash_out - cash_refunds`
 *   dengan deduplikasi referensi agar pembayaran/refund tunai tidak pernah dihitung ganda,
 *   dan `TRANSFER` / `QRIS` tidak pernah masuk perhitungan laci kas.
 * - Sesi `CLOSED` tidak pernah dibuka ulang atau dimutasi langsung; koreksi OWNER dicatat append-only
 *   pada `audit_log` hash-chained dengan alasan wajib dan ringkasan nilai sebelum/sesudah.
 */
class RoomCashSessionRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    internal val onBeforeCommitHookForTest: (suspend (stageTag: String) -> Unit)? = null
) : CashSessionRepository {

    private class AbortTransactionFailure(val failure: DomainResult.Failure) : RuntimeException(failure.safeMessage)

    private val writeMutex = Mutex()
    private val cashSessionDao get() = database.cashSessionDao()
    private val tenantDao get() = database.tenantCoreDao()
    private val onboardingDao get() = database.onboardingLicenseDao()

    override suspend fun openCashSession(
        session: SessionContext,
        input: OpenCashSessionInput
    ): DomainResult<CashSessionRecord> {
        val tenantId = session.tenantId.value
        val actorUserId = session.userId.value
        val cleanIdem = input.idempotencyKey?.trim()?.ifEmpty { null }

        return writeMutex.withLock {
            try {
                var result: DomainResult<CashSessionRecord>? = null
                database.withTransaction {
                    val now = clockProvider.nowEpochMillis()
                    val liveGuard = requireLiveCashStateLocked(
                        session = session,
                        requiredPermission = CashSessionConstants.PERMISSION_MANAGE_OWN_CASH_SESSION,
                        nowEpochMillis = now,
                        requirePosTransactionEntitlement = true
                    )
                    if (liveGuard is DomainResult.Failure) {
                        result = liveGuard
                        return@withTransaction
                    }

                    if (input.openingCash.amount < 0L) {
                        result = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Kas awal tidak boleh bernilai negatif.",
                            fieldErrors = mapOf("openingCash" to FieldValidationCode.NEGATIVE_NOT_ALLOWED)
                        )
                        return@withTransaction
                    }

                    if (cleanIdem != null) {
                        val openAudits = cashSessionDao.getAuditLogsByAction(
                            tenantId = tenantId,
                            objectType = AUDIT_OBJECT_CASH_SESSION,
                            action = CashSessionConstants.AUDIT_ACTION_SESSION_OPENED
                        )
                        val matchedAudit = openAudits.firstOrNull { audit ->
                            parseSummaryMap(audit.changeSummary)[KEY_IDEMPOTENCY] == cleanIdem
                        }
                        if (matchedAudit != null) {
                            val map = parseSummaryMap(matchedAudit.changeSummary)
                            val recordedOpeningCash = map[KEY_OPENING_CASH]?.toLongOrNull()
                            val recordedActor = matchedAudit.actorUserId
                            if (recordedActor != actorUserId || recordedOpeningCash != input.openingCash.amount) {
                                result = DomainResult.Failure(
                                    code = ErrorCode.IDEMPOTENCY_CONFLICT,
                                    safeMessage = "Idempotency key pembukaan sesi kas sudah digunakan dengan nominal atau pengguna yang berbeda."
                                )
                                return@withTransaction
                            }
                            val existingSession = cashSessionDao.getCashSessionById(tenantId, matchedAudit.objectId)
                            if (existingSession != null) {
                                val userMap = buildUserMapLocked(tenantId)
                                result = DomainResult.Success(
                                    data = existingSession.toDomainRecord(userMap),
                                    operationId = existingSession.id
                                )
                                return@withTransaction
                            }
                        }
                    }

                    val openSessions = cashSessionDao.getOpenSessionsByTenant(tenantId)
                    val ownOpen = openSessions.firstOrNull { it.cashierUserId == actorUserId }
                    if (ownOpen != null) {
                        result = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Anda masih memiliki sesi kas yang terbuka. Tutup sesi aktif sebelum membuka sesi baru."
                        )
                        return@withTransaction
                    }
                    val otherOpen = openSessions.firstOrNull()
                    if (otherOpen != null) {
                        val otherUser = tenantDao.getUser(tenantId, otherOpen.cashierUserId)
                        val otherName = otherUser?.displayName ?: otherOpen.cashierUserId
                        result = DomainResult.Failure(
                            code = ErrorCode.PERMISSION_DENIED,
                            safeMessage = "Sesi kas milik $otherName masih terbuka. Kasir lain tidak dapat mengambil alih atau membuka sesi baru sebelum sesi tersebut ditutup."
                        )
                        return@withTransaction
                    }

                    val newSession = CashSessionEntity(
                        id = idGenerator(),
                        tenantId = tenantId,
                        cashierUserId = actorUserId,
                        openedAt = now,
                        openingCash = input.openingCash.amount,
                        closedAt = null,
                        physicalCash = null,
                        expectedCash = null,
                        variance = null,
                        varianceReason = null,
                        status = CashSessionStatus.OPEN.name
                    )
                    cashSessionDao.insertCashSession(newSession)

                    val summaryText = buildString {
                        append("$KEY_OPENING_CASH=${newSession.openingCash}")
                        if (cleanIdem != null) {
                            append(";$KEY_IDEMPOTENCY=$cleanIdem")
                        }
                    }
                    AuditHashChain.append(
                        dao = onboardingDao,
                        tenantId = tenantId,
                        actorUserId = actorUserId,
                        action = CashSessionConstants.AUDIT_ACTION_SESSION_OPENED,
                        objectType = AUDIT_OBJECT_CASH_SESSION,
                        objectId = newSession.id,
                        reason = "OPEN_CASH_SESSION",
                        changeSummary = summaryText,
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    onBeforeCommitHookForTest?.invoke("OPEN:${newSession.id}")

                    val userMap = buildUserMapLocked(tenantId)
                    result = DomainResult.Success(
                        data = newSession.toDomainRecord(userMap),
                        operationId = newSession.id
                    )
                }
                result ?: DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal membuka sesi kas."
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: AbortTransactionFailure) {
                ex.failure
            } catch (_: SQLiteFullException) {
                storageFullFailure("Penyimpanan perangkat penuh. Pembukaan sesi kas dibatalkan.")
            } catch (_: SQLiteConstraintException) {
                writeConstraintFailure("Gagal membuka sesi kas karena melanggar aturan integritas database.")
            } catch (_: SQLiteException) {
                dbWriteFailure("Gagal menyimpan sesi kas ke database lokal.")
            }
        }
    }

    override suspend fun getActiveCashSession(
        session: SessionContext
    ): DomainResult<ActiveCashSessionState> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth

        return try {
            val tenantId = session.tenantId.value
            val liveRead = requireLiveReadState(session)
            if (liveRead is DomainResult.Failure) return liveRead

            val userMap = buildUserMapLocked(tenantId)
            val openSessions = cashSessionDao.getOpenSessionsByTenant(tenantId)
            val ownOpen = openSessions.firstOrNull { it.cashierUserId == session.userId.value }
            val otherOpen = openSessions.firstOrNull { it.cashierUserId != session.userId.value }

            val ownSummary = ownOpen?.let {
                buildSessionSummaryLocked(
                    tenantId = tenantId,
                    sessionEntity = it,
                    userMap = userMap,
                    isIdempotentReplay = false
                )
            }
            val lockInfo = otherOpen?.let { entity ->
                OpenCashSessionLockInfo(
                    sessionId = entity.id,
                    cashierUserId = UserId(entity.cashierUserId),
                    cashierName = userMap[entity.cashierUserId]?.displayName ?: entity.cashierUserId,
                    openedAtEpochMillis = entity.openedAt
                )
            }
            DomainResult.Success(
                ActiveCashSessionState(
                    ownActiveSession = ownSummary,
                    lockingOpenSession = lockInfo
                )
            )
        } catch (_: SQLiteException) {
            dbWriteFailure("Gagal memuat status sesi kas aktif.")
        }
    }

    override suspend fun recordCashMovement(
        session: SessionContext,
        input: RecordCashMovementInput
    ): DomainResult<CashMovementRecord> {
        val tenantId = session.tenantId.value
        val actorUserId = session.userId.value
        val cleanSessionId = input.cashSessionId.trim()
        val cleanReason = input.reason.trim()
        val cleanIdem = input.idempotencyKey?.trim()?.ifEmpty { null }
        val effectiveRefType = input.referenceType?.trim()?.ifEmpty { null }
            ?: if (cleanIdem != null) CashSessionConstants.REF_TYPE_MANUAL_IDEMPOTENCY else null
        val effectiveRefId = input.referenceId?.trim()?.ifEmpty { null } ?: cleanIdem

        return writeMutex.withLock {
            try {
                var result: DomainResult<CashMovementRecord>? = null
                database.withTransaction {
                    val now = clockProvider.nowEpochMillis()
                    val liveGuard = requireLiveCashStateLocked(
                        session = session,
                        requiredPermission = CashSessionConstants.PERMISSION_RECORD_CASH_MOVEMENT,
                        nowEpochMillis = now,
                        requirePosTransactionEntitlement = true
                    )
                    if (liveGuard is DomainResult.Failure) {
                        result = liveGuard
                        return@withTransaction
                    }

                    val targetSession = cashSessionDao.getCashSessionById(tenantId, cleanSessionId)
                    if (targetSession == null) {
                        result = DomainResult.Failure(
                            code = ErrorCode.TENANT_MISMATCH,
                            safeMessage = "Sesi kas tidak ditemukan pada toko aktif."
                        )
                        return@withTransaction
                    }

                    val userMap = buildUserMapLocked(tenantId)

                    // Idempotency check BEFORE status guard? Check payload match carefully.
                    if (effectiveRefType != null && effectiveRefId != null) {
                        val existingMovement = cashSessionDao.getCashMovementByReference(
                            tenantId = tenantId,
                            cashSessionId = targetSession.id,
                            referenceType = effectiveRefType,
                            referenceId = effectiveRefId
                        )
                        if (existingMovement != null) {
                            val samePayload = existingMovement.direction == input.direction.name &&
                                existingMovement.category == input.category.name &&
                                existingMovement.amount == input.amount.amount &&
                                existingMovement.reason == cleanReason &&
                                existingMovement.actorUserId == actorUserId &&
                                existingMovement.approvedBy == input.approvedBy?.value?.trim()?.ifEmpty { null }

                            result = if (samePayload) {
                                DomainResult.Success(
                                    data = existingMovement.toDomainRecord(userMap),
                                    operationId = existingMovement.id
                                )
                            } else {
                                DomainResult.Failure(
                                    code = ErrorCode.IDEMPOTENCY_CONFLICT,
                                    safeMessage = "Kunci idempotensi pergerakan kas sudah digunakan untuk nominal atau keterangan berbeda."
                                )
                            }
                            return@withTransaction
                        }
                    }

                    if (targetSession.cashierUserId != actorUserId) {
                        result = DomainResult.Failure(
                            code = ErrorCode.PERMISSION_DENIED,
                            safeMessage = "Pergerakan kas pada sesi aktif hanya dapat dicatat oleh kasir pembuka sesi."
                        )
                        return@withTransaction
                    }

                    if (targetSession.status != CashSessionStatus.OPEN.name) {
                        result = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Sesi kas sudah ditutup dan tidak dapat menerima pergerakan kas baru."
                        )
                        return@withTransaction
                    }

                    if (input.amount.amount <= 0L) {
                        result = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Nominal pergerakan kas harus lebih besar dari nol.",
                            fieldErrors = mapOf("amount" to FieldValidationCode.MUST_BE_POSITIVE)
                        )
                        return@withTransaction
                    }

                    if (cleanReason.isEmpty()) {
                        result = DomainResult.Failure(
                            code = ErrorCode.FIELD_REQUIRED,
                            safeMessage = "Alasan pergerakan kas wajib diisi.",
                            fieldErrors = mapOf("reason" to FieldValidationCode.REQUIRED)
                        )
                        return@withTransaction
                    }

                    val approvedById = input.approvedBy?.value?.trim()?.ifEmpty { null }
                    if (approvedById != null) {
                        val approver = userMap[approvedById]
                        if (approver == null || approver.isActive != 1 || approver.role != UserRole.OWNER) {
                            result = DomainResult.Failure(
                                code = ErrorCode.PERMISSION_DENIED,
                                safeMessage = "Penyetuju pergerakan kas harus merupakan Pemilik Toko (OWNER) aktif."
                            )
                            return@withTransaction
                        }
                    }

                    val movement = CashMovementEntity(
                        id = idGenerator(),
                        tenantId = tenantId,
                        cashSessionId = targetSession.id,
                        direction = input.direction.name,
                        category = input.category.name,
                        amount = input.amount.amount,
                        reason = cleanReason,
                        actorUserId = actorUserId,
                        approvedBy = approvedById,
                        occurredAt = now,
                        referenceType = effectiveRefType,
                        referenceId = effectiveRefId
                    )
                    cashSessionDao.insertCashMovement(movement)

                    AuditHashChain.append(
                        dao = onboardingDao,
                        tenantId = tenantId,
                        actorUserId = actorUserId,
                        action = CashSessionConstants.AUDIT_ACTION_MOVEMENT_RECORDED,
                        objectType = AUDIT_OBJECT_CASH_MOVEMENT,
                        objectId = movement.id,
                        reason = cleanReason,
                        changeSummary = "cash_session_id=${targetSession.id};direction=${movement.direction};category=${movement.category};amount=${movement.amount}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    onBeforeCommitHookForTest?.invoke("MOVEMENT:${movement.id}")

                    result = DomainResult.Success(
                        data = movement.toDomainRecord(userMap),
                        operationId = movement.id
                    )
                }
                result ?: dbWriteFailure("Gagal mencatat pergerakan kas.")
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: AbortTransactionFailure) {
                ex.failure
            } catch (_: SQLiteFullException) {
                storageFullFailure("Penyimpanan perangkat penuh. Pergerakan kas dibatalkan.")
            } catch (_: SQLiteConstraintException) {
                writeConstraintFailure("Pergerakan kas melanggar aturan integritas database.")
            } catch (_: SQLiteException) {
                dbWriteFailure("Gagal menyimpan pergerakan kas ke database lokal.")
            }
        }
    }

    override suspend fun closeCashSession(
        session: SessionContext,
        input: CloseCashSessionInput
    ): DomainResult<CashSessionSummary> {
        val tenantId = session.tenantId.value
        val actorUserId = session.userId.value
        val cleanSessionId = input.cashSessionId.trim()
        val cleanIdem = input.idempotencyKey?.trim()?.ifEmpty { null }

        return writeMutex.withLock {
            try {
                var result: DomainResult<CashSessionSummary>? = null
                database.withTransaction {
                    val now = clockProvider.nowEpochMillis()
                    // Allow closing an already-open session even during GRACE_PERIOD, while enforcing active tenant/user/permission/device.
                    val liveGuard = requireLiveCashStateLocked(
                        session = session,
                        requiredPermission = CashSessionConstants.PERMISSION_MANAGE_OWN_CASH_SESSION,
                        nowEpochMillis = now,
                        requirePosTransactionEntitlement = false
                    )
                    if (liveGuard is DomainResult.Failure) {
                        result = liveGuard
                        return@withTransaction
                    }

                    val targetSession = cashSessionDao.getCashSessionById(tenantId, cleanSessionId)
                    if (targetSession == null) {
                        result = DomainResult.Failure(
                            code = ErrorCode.TENANT_MISMATCH,
                            safeMessage = "Sesi kas tidak ditemukan pada toko aktif."
                        )
                        return@withTransaction
                    }

                    if (targetSession.cashierUserId != actorUserId) {
                        result = DomainResult.Failure(
                            code = ErrorCode.PERMISSION_DENIED,
                            safeMessage = "Sesi kas hanya dapat ditutup oleh kasir pembuka sesi tersebut."
                        )
                        return@withTransaction
                    }

                    val userMap = buildUserMapLocked(tenantId)

                    if (cleanIdem != null) {
                        val closeAudits = cashSessionDao.getAuditLogsForObjectAction(
                            tenantId = tenantId,
                            objectType = AUDIT_OBJECT_CASH_SESSION,
                            objectId = targetSession.id,
                            action = CashSessionConstants.AUDIT_ACTION_SESSION_CLOSED
                        )
                        val matchedClose = closeAudits.firstOrNull { audit ->
                            parseSummaryMap(audit.changeSummary)[KEY_IDEMPOTENCY] == cleanIdem
                        }
                        if (matchedClose != null) {
                            val map = parseSummaryMap(matchedClose.changeSummary)
                            val recordedPhysical = map[KEY_PHYSICAL_CASH]?.toLongOrNull()
                            val recordedReason = matchedClose.reason?.trim()?.ifEmpty { null }
                            val requestedReason = input.varianceReason?.trim()?.ifEmpty { null }
                            val matchesPayload = matchedClose.actorUserId == actorUserId &&
                                recordedPhysical == input.physicalCash.amount &&
                                (recordedReason == requestedReason || (recordedReason == "BALANCED" && requestedReason == null))

                            if (!matchesPayload) {
                                result = DomainResult.Failure(
                                    code = ErrorCode.IDEMPOTENCY_CONFLICT,
                                    safeMessage = "Idempotency key penutupan sesi kas sudah digunakan dengan nominal atau alasan berbeda."
                                )
                                return@withTransaction
                            }
                            result = DomainResult.Success(
                                data = buildSessionSummaryLocked(
                                    tenantId = tenantId,
                                    sessionEntity = targetSession,
                                    userMap = userMap,
                                    isIdempotentReplay = true
                                ),
                                operationId = targetSession.id
                            )
                            return@withTransaction
                        }
                    }

                    if (targetSession.status != CashSessionStatus.OPEN.name) {
                        result = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Sesi kas sudah berstatus CLOSED dan tidak dapat ditutup ulang atau dibuka kembali."
                        )
                        return@withTransaction
                    }

                    val computationRes = computeExpectedForSessionLocked(
                        tenantId = tenantId,
                        sessionEntity = targetSession,
                        windowEndEpochMillis = now
                    )
                    if (computationRes is DomainResult.Failure) {
                        result = computationRes
                        return@withTransaction
                    }
                    val computation = (computationRes as DomainResult.Success).data

                    val varianceRes = CashSessionCalculator.computeVariance(
                        physicalCash = input.physicalCash.amount,
                        expectedCash = computation.expectedCash
                    )
                    if (varianceRes is DomainResult.Failure) {
                        result = varianceRes
                        return@withTransaction
                    }
                    val variance = (varianceRes as DomainResult.Success).data

                    val reasonCheck = CashSessionCalculator.validateVarianceReason(variance, input.varianceReason)
                    if (reasonCheck is DomainResult.Failure) {
                        result = reasonCheck
                        return@withTransaction
                    }
                    val cleanVarianceReason = (reasonCheck as DomainResult.Success).data

                    val updatedRows = cashSessionDao.closeCashSession(
                        tenantId = tenantId,
                        sessionId = targetSession.id,
                        closedAt = now,
                        physicalCash = input.physicalCash.amount,
                        expectedCash = computation.expectedCash,
                        variance = variance,
                        varianceReason = cleanVarianceReason
                    )
                    if (updatedRows != 1) {
                        throw AbortTransactionFailure(
                            DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Sesi kas tidak lagi berstatus OPEN."
                            )
                        )
                    }

                    val closeSummaryText = buildString {
                        append("$KEY_PHYSICAL_CASH=${input.physicalCash.amount}")
                        append(";$KEY_EXPECTED_CASH=${computation.expectedCash}")
                        append(";variance=$variance")
                        if (cleanIdem != null) {
                            append(";$KEY_IDEMPOTENCY=$cleanIdem")
                        }
                    }
                    AuditHashChain.append(
                        dao = onboardingDao,
                        tenantId = tenantId,
                        actorUserId = actorUserId,
                        action = CashSessionConstants.AUDIT_ACTION_SESSION_CLOSED,
                        objectType = AUDIT_OBJECT_CASH_SESSION,
                        objectId = targetSession.id,
                        reason = cleanVarianceReason ?: "BALANCED",
                        changeSummary = closeSummaryText,
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    onBeforeCommitHookForTest?.invoke("CLOSE:${targetSession.id}")

                    val closedEntity = cashSessionDao.getCashSessionById(tenantId, targetSession.id)
                        ?: targetSession.copy(
                            status = CashSessionStatus.CLOSED.name,
                            closedAt = now,
                            physicalCash = input.physicalCash.amount,
                            expectedCash = computation.expectedCash,
                            variance = variance,
                            varianceReason = cleanVarianceReason
                        )
                    result = DomainResult.Success(
                        data = buildSessionSummaryLocked(
                            tenantId = tenantId,
                            sessionEntity = closedEntity,
                            userMap = userMap,
                            isIdempotentReplay = false
                        ),
                        operationId = closedEntity.id
                    )
                }
                result ?: dbWriteFailure("Gagal menutup sesi kas.")
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: AbortTransactionFailure) {
                ex.failure
            } catch (_: SQLiteFullException) {
                storageFullFailure("Penyimpanan perangkat penuh. Penutupan sesi kas dibatalkan.")
            } catch (_: SQLiteConstraintException) {
                writeConstraintFailure("Penutupan sesi kas melanggar aturan integritas database.")
            } catch (_: SQLiteException) {
                dbWriteFailure("Gagal menyimpan penutupan sesi kas ke database lokal.")
            }
        }
    }

    override suspend fun getCashSessionSummary(
        session: SessionContext,
        cashSessionId: String
    ): DomainResult<CashSessionSummary> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth

        return try {
            val tenantId = session.tenantId.value
            val liveRead = requireLiveReadState(session)
            if (liveRead is DomainResult.Failure) return liveRead

            val entity = cashSessionDao.getCashSessionById(tenantId, cashSessionId.trim())
                ?: return DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Sesi kas tidak ditemukan pada toko aktif."
                )

            if (session.role != UserRole.OWNER && entity.cashierUserId != session.userId.value) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Kasir hanya dapat melihat ringkasan sesi kas miliknya sendiri."
                )
            }

            val userMap = buildUserMapLocked(tenantId)
            DomainResult.Success(
                data = buildSessionSummaryLocked(
                    tenantId = tenantId,
                    sessionEntity = entity,
                    userMap = userMap,
                    isIdempotentReplay = false
                ),
                operationId = entity.id
            )
        } catch (ex: AbortTransactionFailure) {
            ex.failure
        } catch (_: SQLiteException) {
            dbWriteFailure("Gagal memuat ringkasan sesi kas.")
        }
    }

    override suspend fun listCashSessions(
        session: SessionContext,
        limit: Int
    ): DomainResult<List<CashSessionSummary>> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth

        return try {
            val tenantId = session.tenantId.value
            val liveRead = requireLiveReadState(session)
            if (liveRead is DomainResult.Failure) return liveRead

            val userMap = buildUserMapLocked(tenantId)
            val allSessions = cashSessionDao.getCashSessionsByTenant(tenantId, limit.coerceIn(1, 200))
            val visibleSessions = if (session.role == UserRole.OWNER) {
                allSessions
            } else {
                allSessions.filter { it.cashierUserId == session.userId.value }
            }
            val summaries = visibleSessions.map { entity ->
                buildSessionSummaryLocked(
                    tenantId = tenantId,
                    sessionEntity = entity,
                    userMap = userMap,
                    isIdempotentReplay = false
                )
            }
            DomainResult.Success(summaries)
        } catch (ex: AbortTransactionFailure) {
            ex.failure
        } catch (_: SQLiteException) {
            dbWriteFailure("Gagal memuat daftar sesi kas.")
        }
    }

    override suspend fun recordOwnerCashCorrection(
        session: SessionContext,
        input: RecordOwnerCashCorrectionInput
    ): DomainResult<OwnerCashCorrectionRecord> {
        val tenantId = session.tenantId.value
        val ownerUserId = session.userId.value
        val cleanSessionId = input.cashSessionId.trim()
        val cleanReason = input.reason.trim()
        val cleanIdem = input.idempotencyKey?.trim()?.ifEmpty { null }

        return writeMutex.withLock {
            try {
                var result: DomainResult<OwnerCashCorrectionRecord>? = null
                database.withTransaction {
                    val now = clockProvider.nowEpochMillis()
                    val liveGuard = requireLiveCashStateLocked(
                        session = session,
                        requiredPermission = CashSessionConstants.PERMISSION_ADJUST_CASH_SESSION,
                        nowEpochMillis = now,
                        requirePosTransactionEntitlement = false,
                        requireOwner = true
                    )
                    if (liveGuard is DomainResult.Failure) {
                        result = liveGuard
                        return@withTransaction
                    }

                    val targetSession = cashSessionDao.getCashSessionById(tenantId, cleanSessionId)
                    if (targetSession == null) {
                        result = DomainResult.Failure(
                            code = ErrorCode.TENANT_MISMATCH,
                            safeMessage = "Sesi kas tidak ditemukan pada toko aktif."
                        )
                        return@withTransaction
                    }

                    if (targetSession.status != CashSessionStatus.CLOSED.name) {
                        result = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Koreksi pemilik hanya berlaku untuk sesi kas yang sudah berstatus CLOSED."
                        )
                        return@withTransaction
                    }

                    if (cleanReason.isEmpty()) {
                        result = DomainResult.Failure(
                            code = ErrorCode.FIELD_REQUIRED,
                            safeMessage = "Alasan koreksi pemilik wajib diisi.",
                            fieldErrors = mapOf("reason" to FieldValidationCode.REQUIRED)
                        )
                        return@withTransaction
                    }

                    if (input.correctedPhysicalCash.amount < 0L) {
                        result = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Nominal kas fisik koreksi tidak boleh bernilai negatif.",
                            fieldErrors = mapOf("correctedPhysicalCash" to FieldValidationCode.NEGATIVE_NOT_ALLOWED)
                        )
                        return@withTransaction
                    }

                    val userMap = buildUserMapLocked(tenantId)
                    val existingAudits = cashSessionDao.getAuditLogsForObjectAction(
                        tenantId = tenantId,
                        objectType = AUDIT_OBJECT_CASH_SESSION,
                        objectId = targetSession.id,
                        action = CashSessionConstants.AUDIT_ACTION_OWNER_CORRECTION
                    )
                    val existingCorrections = existingAudits.mapNotNull { it.toCorrectionRecord(userMap) }

                    if (cleanIdem != null) {
                        val matched = existingCorrections.firstOrNull { it.idempotencyKey == cleanIdem }
                        if (matched != null) {
                            val samePayload = matched.actorUserId.value == ownerUserId &&
                                matched.newPhysicalCash.amount == input.correctedPhysicalCash.amount &&
                                matched.reason == cleanReason
                            result = if (samePayload) {
                                DomainResult.Success(matched, operationId = matched.auditId)
                            } else {
                                DomainResult.Failure(
                                    code = ErrorCode.IDEMPOTENCY_CONFLICT,
                                    safeMessage = "Idempotency key koreksi kas sudah digunakan dengan nominal atau alasan berbeda."
                                )
                            }
                            return@withTransaction
                        }
                    }

                    val oldPhysicalCash = existingCorrections.lastOrNull()?.newPhysicalCash?.amount
                        ?: targetSession.physicalCash
                        ?: 0L
                    val expectedCash = targetSession.expectedCash ?: 0L
                    val oldVariance = existingCorrections.lastOrNull()?.newVariance
                        ?: targetSession.variance
                        ?: (oldPhysicalCash - expectedCash)
                    val newVariance = try {
                        Math.subtractExact(input.correctedPhysicalCash.amount, expectedCash)
                    } catch (_: ArithmeticException) {
                        result = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Selisih koreksi melebihi batas perhitungan."
                        )
                        return@withTransaction
                    }

                    val changeSummary = buildString {
                        append("$KEY_OLD_PHYSICAL=$oldPhysicalCash")
                        append(";$KEY_NEW_PHYSICAL=${input.correctedPhysicalCash.amount}")
                        append(";$KEY_EXPECTED_CASH=$expectedCash")
                        append(";$KEY_OLD_VARIANCE=$oldVariance")
                        append(";$KEY_NEW_VARIANCE=$newVariance")
                        if (cleanIdem != null) {
                            append(";$KEY_IDEMPOTENCY=$cleanIdem")
                        }
                    }

                    // Append-only hash-chained audit_log. cash_session row NEVER mutated!
                    AuditHashChain.append(
                        dao = onboardingDao,
                        tenantId = tenantId,
                        actorUserId = ownerUserId,
                        action = CashSessionConstants.AUDIT_ACTION_OWNER_CORRECTION,
                        objectType = AUDIT_OBJECT_CASH_SESSION,
                        objectId = targetSession.id,
                        reason = cleanReason,
                        changeSummary = changeSummary,
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    onBeforeCommitHookForTest?.invoke("CORRECTION:${targetSession.id}")

                    val latestAudit = cashSessionDao.getAuditLogsForObjectAction(
                        tenantId = tenantId,
                        objectType = AUDIT_OBJECT_CASH_SESSION,
                        objectId = targetSession.id,
                        action = CashSessionConstants.AUDIT_ACTION_OWNER_CORRECTION
                    ).lastOrNull()

                    val record = latestAudit?.toCorrectionRecord(userMap) ?: OwnerCashCorrectionRecord(
                        auditId = idGenerator(),
                        cashSessionId = targetSession.id,
                        actorUserId = session.userId,
                        actorName = userMap[ownerUserId]?.displayName ?: "OWNER",
                        oldPhysicalCash = Rupiah(oldPhysicalCash),
                        newPhysicalCash = input.correctedPhysicalCash,
                        expectedCash = Rupiah(expectedCash),
                        oldVariance = oldVariance,
                        newVariance = newVariance,
                        reason = cleanReason,
                        occurredAtEpochMillis = now,
                        idempotencyKey = cleanIdem
                    )
                    result = DomainResult.Success(record, operationId = record.auditId)
                }
                result ?: dbWriteFailure("Gagal mencatat koreksi pemilik.")
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: AbortTransactionFailure) {
                ex.failure
            } catch (_: SQLiteFullException) {
                storageFullFailure("Penyimpanan perangkat penuh. Koreksi kas dibatalkan.")
            } catch (_: SQLiteConstraintException) {
                writeConstraintFailure("Koreksi kas melanggar aturan integritas database.")
            } catch (_: SQLiteException) {
                dbWriteFailure("Gagal menyimpan koreksi kas ke database lokal.")
            }
        }
    }

    private suspend fun buildUserMapLocked(tenantId: String) =
        tenantDao.getAllUsersByTenant(tenantId).associateBy { it.id }

    private suspend fun computeExpectedForSessionLocked(
        tenantId: String,
        sessionEntity: CashSessionEntity,
        windowEndEpochMillis: Long?
    ): DomainResult<com.sumberbarokah.posparfumrefill.domain.cash.CashExpectedComputation> {
        val movements = cashSessionDao.getCashMovementsForSession(tenantId, sessionEntity.id)
        val settledPayments = cashSessionDao.getSettledPaymentsForCashierInWindow(
            tenantId = tenantId,
            cashierUserId = sessionEntity.cashierUserId,
            startAt = sessionEntity.openedAt,
            endAt = windowEndEpochMillis
        )
        val refundPayments = cashSessionDao.getRefundPaymentsInWindow(
            tenantId = tenantId,
            startAt = sessionEntity.openedAt,
            endAt = windowEndEpochMillis
        )
        val claimedPaymentIds = cashSessionDao.getReferencedIdsInOtherSessions(
            tenantId = tenantId,
            excludeCashSessionId = sessionEntity.id,
            referenceType = CashSessionConstants.REF_TYPE_PAYMENT
        ).toSet()
        val claimedRefundIds = cashSessionDao.getReferencedIdsInOtherSessions(
            tenantId = tenantId,
            excludeCashSessionId = sessionEntity.id,
            referenceType = CashSessionConstants.REF_TYPE_REFUND_PAYMENT
        ).toSet()

        val movementSnapshots = movements.mapNotNull { mv ->
            val dir = CashMovementDirection.fromRaw(mv.direction) ?: return@mapNotNull null
            val cat = CashMovementCategory.fromRaw(mv.category) ?: CashMovementCategory.OTHER_IN
            CashMovementSnapshot(
                id = mv.id,
                direction = dir,
                category = cat,
                amount = mv.amount,
                referenceType = mv.referenceType,
                referenceId = mv.referenceId
            )
        }
        val paymentSnapshots = settledPayments.map { row ->
            SettledPaymentSnapshot(
                paymentId = row.paymentId,
                method = PaymentMethod.fromRaw(row.method) ?: PaymentMethod.CASH,
                amount = row.amount
            )
        }
        val refundSnapshots = refundPayments.map { row ->
            CashRefundSnapshot(
                refundPaymentId = row.refundPaymentId,
                method = PaymentMethod.fromRaw(row.method) ?: PaymentMethod.CASH,
                amount = row.amount
            )
        }

        return CashSessionCalculator.computeExpectedCash(
            openingCash = sessionEntity.openingCash,
            movements = movementSnapshots,
            settledPaymentsInWindow = paymentSnapshots,
            refundPaymentsInWindow = refundSnapshots,
            paymentIdsClaimedByOtherSessions = claimedPaymentIds,
            refundPaymentIdsClaimedByOtherSessions = claimedRefundIds
        )
    }

    private suspend fun buildSessionSummaryLocked(
        tenantId: String,
        sessionEntity: CashSessionEntity,
        userMap: Map<String, com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity>,
        isIdempotentReplay: Boolean
    ): CashSessionSummary {
        val windowEnd = if (sessionEntity.status == CashSessionStatus.CLOSED.name) {
            sessionEntity.closedAt
        } else {
            null
        }
        val computationRes = computeExpectedForSessionLocked(
            tenantId = tenantId,
            sessionEntity = sessionEntity,
            windowEndEpochMillis = windowEnd
        )
        val computation = when (computationRes) {
            is DomainResult.Success -> computationRes.data
            is DomainResult.Failure -> throw AbortTransactionFailure(computationRes)
        }

        val movements = cashSessionDao.getCashMovementsForSession(tenantId, sessionEntity.id)
            .map { it.toDomainRecord(userMap) }
        val corrections = cashSessionDao.getAuditLogsForObjectAction(
            tenantId = tenantId,
            objectType = AUDIT_OBJECT_CASH_SESSION,
            objectId = sessionEntity.id,
            action = CashSessionConstants.AUDIT_ACTION_OWNER_CORRECTION
        ).mapNotNull { it.toCorrectionRecord(userMap) }

        val effectiveExpected = if (sessionEntity.status == CashSessionStatus.CLOSED.name && sessionEntity.expectedCash != null) {
            sessionEntity.expectedCash
        } else {
            computation.expectedCash
        }

        return CashSessionSummary(
            session = sessionEntity.toDomainRecord(userMap),
            cashSalesTotal = Rupiah(computation.cashSalesTotal),
            transferSalesTotal = Rupiah(computation.transferSalesTotal),
            qrisSalesTotal = Rupiah(computation.qrisSalesTotal),
            nonSaleCashInTotal = Rupiah(computation.nonSaleCashInTotal),
            nonSaleCashOutTotal = Rupiah(computation.nonSaleCashOutTotal),
            cashRefundsTotal = Rupiah(computation.cashRefundsTotal),
            nonCashRefundsTotal = Rupiah(computation.nonCashRefundsTotal),
            expectedCash = Rupiah(effectiveExpected),
            movements = movements,
            corrections = corrections,
            isIdempotentReplay = isIdempotentReplay
        )
    }

    private suspend fun requireLiveReadState(session: SessionContext): DomainResult<Unit> {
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
                safeMessage = "Status toko tidak aktif."
            )
        }
        val actor = tenantDao.getUser(tenantId, actorUserId)
        if (actor == null || actor.tenantId != tenantId || actor.role != session.role || actor.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pengguna tidak aktif atau tidak sesuai dengan sesi aktif."
            )
        }
        return DomainResult.Success(Unit)
    }

    private suspend fun requireLiveCashStateLocked(
        session: SessionContext,
        requiredPermission: String,
        nowEpochMillis: Long,
        requirePosTransactionEntitlement: Boolean,
        requireOwner: Boolean = false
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
                safeMessage = "Status toko tidak aktif untuk operasi sesi kas."
            )
        }

        val actor = tenantDao.getUser(tenantId, actorUserId)
        if (actor == null || actor.tenantId != tenantId || actor.role != session.role || actor.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pengguna tidak aktif atau tidak sesuai dengan sesi aktif."
            )
        }

        if (requireOwner && actor.role != UserRole.OWNER) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Tindakan ini hanya diizinkan untuk Pemilik Toko (OWNER)."
            )
        }

        val sessionPermCheck = session.requirePermission(requiredPermission)
        if (sessionPermCheck is DomainResult.Failure) {
            return sessionPermCheck
        }

        if (actor.role == UserRole.CASHIER) {
            val override = tenantDao.getPermission(tenantId, actorUserId, requiredPermission)
            if (override != null && override.isAllowed == 0) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Izin $requiredPermission untuk akun kasir ini sedang dinonaktifkan."
                )
            }
        }

        if (requirePosTransactionEntitlement) {
            val dbLicense = onboardingDao.getLicenseStateByTenant(tenantId)
            if (dbLicense != null) {
                val eval = LicensePolicyEvaluator.evaluate(
                    state = dbLicense.toLicenseRecord(),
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
        }

        val bindings = onboardingDao.getDeviceBindingsByTenant(tenantId)
        if (bindings.isNotEmpty()) {
            val hasMatchedActive = bindings.any {
                it.bindingStatus == "ACTIVE" && it.deviceFingerprint == session.deviceId.value
            }
            if (!hasMatchedActive) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Perangkat ini tidak memiliki binding aktif untuk operasi sesi kas."
                )
            }
        }

        return DomainResult.Success(Unit)
    }

    private fun CashSessionEntity.toDomainRecord(
        userMap: Map<String, com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity>
    ): CashSessionRecord {
        val user = userMap[cashierUserId]
        return CashSessionRecord(
            id = id,
            tenantId = TenantId(tenantId),
            cashierUserId = UserId(cashierUserId),
            cashierName = user?.displayName ?: cashierUserId,
            cashierRole = user?.role ?: UserRole.CASHIER,
            openedAtEpochMillis = openedAt,
            openingCash = Rupiah(openingCash),
            closedAtEpochMillis = closedAt,
            physicalCash = physicalCash?.let(::Rupiah),
            expectedCash = expectedCash?.let(::Rupiah),
            variance = variance,
            varianceReason = varianceReason,
            status = CashSessionStatus.fromRaw(status) ?: CashSessionStatus.OPEN
        )
    }

    private fun CashMovementEntity.toDomainRecord(
        userMap: Map<String, com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity>
    ): CashMovementRecord = CashMovementRecord(
        id = id,
        tenantId = TenantId(tenantId),
        cashSessionId = cashSessionId,
        direction = CashMovementDirection.fromRaw(direction) ?: CashMovementDirection.IN,
        category = CashMovementCategory.fromRaw(category) ?: CashMovementCategory.OTHER_IN,
        amount = Rupiah(amount),
        reason = reason,
        actorUserId = UserId(actorUserId),
        actorName = userMap[actorUserId]?.displayName ?: actorUserId,
        approvedBy = approvedBy?.let(::UserId),
        approvedByName = approvedBy?.let { id -> userMap[id]?.displayName ?: id },
        occurredAtEpochMillis = occurredAt,
        referenceType = referenceType,
        referenceId = referenceId
    )

    private fun AuditLogEntity.toCorrectionRecord(
        userMap: Map<String, com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity>
    ): OwnerCashCorrectionRecord? {
        val map = parseSummaryMap(changeSummary)
        val oldPhysical = map[KEY_OLD_PHYSICAL]?.toLongOrNull() ?: return null
        val newPhysical = map[KEY_NEW_PHYSICAL]?.toLongOrNull() ?: return null
        val expected = map[KEY_EXPECTED_CASH]?.toLongOrNull() ?: return null
        val oldVar = map[KEY_OLD_VARIANCE]?.toLongOrNull() ?: (oldPhysical - expected)
        val newVar = map[KEY_NEW_VARIANCE]?.toLongOrNull() ?: (newPhysical - expected)
        val actor = actorUserId ?: return null
        return OwnerCashCorrectionRecord(
            auditId = id,
            cashSessionId = objectId,
            actorUserId = UserId(actor),
            actorName = userMap[actor]?.displayName ?: actor,
            oldPhysicalCash = Rupiah(oldPhysical),
            newPhysicalCash = Rupiah(newPhysical),
            expectedCash = Rupiah(expected),
            oldVariance = oldVar,
            newVariance = newVar,
            reason = reason.orEmpty(),
            occurredAtEpochMillis = occurredAt,
            idempotencyKey = map[KEY_IDEMPOTENCY]?.ifEmpty { null }
        )
    }

    private fun parseSummaryMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(';')
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + 1)
            }
            .toMap()
    }

    private fun LicenseStateEntity.toLicenseRecord(): LicenseStateRecord = LicenseStateRecord(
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

    private fun storageFullFailure(msg: String): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.STORAGE_FULL,
        safeMessage = msg,
        retryable = true
    )

    private fun writeConstraintFailure(msg: String): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.DATABASE_WRITE_FAILED,
        safeMessage = msg,
        retryable = false
    )

    private fun dbWriteFailure(msg: String): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.DATABASE_WRITE_FAILED,
        safeMessage = msg,
        retryable = true
    )

    companion object {
        private const val AUDIT_OBJECT_CASH_SESSION = "cash_session"
        private const val AUDIT_OBJECT_CASH_MOVEMENT = "cash_movement"

        private const val KEY_IDEMPOTENCY = "idempotency_key"
        private const val KEY_OPENING_CASH = "opening_cash"
        private const val KEY_PHYSICAL_CASH = "physical_cash"
        private const val KEY_EXPECTED_CASH = "expected_cash"
        private const val KEY_OLD_PHYSICAL = "old_physical_cash"
        private const val KEY_NEW_PHYSICAL = "new_physical_cash"
        private const val KEY_OLD_VARIANCE = "old_variance"
        private const val KEY_NEW_VARIANCE = "new_variance"
    }
}
