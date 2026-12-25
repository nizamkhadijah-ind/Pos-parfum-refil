package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerSegmentMemberEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyPointLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyRewardLedgerEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.customer.merge.CustomerMergeConstants
import com.sumberbarokah.posparfumrefill.domain.customer.merge.CustomerMergePreview
import com.sumberbarokah.posparfumrefill.domain.customer.merge.CustomerMergeRepository
import com.sumberbarokah.posparfumrefill.domain.customer.merge.MergeCustomersInput
import com.sumberbarokah.posparfumrefill.domain.customer.merge.MergeCustomersResult
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Implementasi Room atomik untuk penggabungan (merge) profil pelanggan T19.
 *
 * Prinsip integritas:
 * - OWNER-only (`MERGE_CUSTOMERS`) dan tenant-scoped via `LiveAccessGuard`.
 * - Menjaga seluruh snapshot transaksi/struk (`sale_transaction` hanya update `customer_id`).
 * - Menjaga `loyalty_point_ledger` & `loyalty_reward_ledger` tetap append-only (transfer memakai
 *   pasangan entry `MANUAL_ADJUSTMENT` keluar/masuk dengan idempotency key unik, bukan UPDATE/DELETE).
 * - Menjaga `loyalty_visit` historis tetap immutable (kolom `customer_id` dikunci trigger v9).
 * - Memindahkan preferensi aroma & keanggotaan segmen secara idempoten.
 * - Menonaktifkan profil sumber & mengisi `merged_into_customer_id = targetId`.
 * - Nomor member `CST` sumber tetap immutable, tidak dihapus, dan tidak pernah digunakan ulang.
 * - Tidak pernah mengaktifkan `whatsapp_marketing_consent` secara otomatis.
 */
class RoomCustomerMergeRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    internal val onBeforeCommitForTest: (suspend (sourceId: String, targetId: String) -> Unit)? = null
) : CustomerMergeRepository {

    private val crmDao get() = database.crmAdvancedDao()
    private val customerDao get() = database.customerDao()
    private val loyaltyDao get() = database.promotionLoyaltyDao()
    private val writeMutex = Mutex()

    override suspend fun previewMerge(
        session: SessionContext,
        targetCustomerId: String,
        sourceCustomerId: String
    ): DomainResult<CustomerMergePreview> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = true,
            requiredPermissions = setOf(CustomerMergeConstants.PERMISSION_MERGE_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) return guard

        val tenantId = session.tenantId.value
        val target = customerDao.getById(tenantId, targetCustomerId)
            ?: return DomainResult.Failure(
                code = ErrorCode.CUSTOMER_NOT_FOUND,
                safeMessage = "Profil utama tidak ditemukan pada toko aktif."
            )
        val source = customerDao.getById(tenantId, sourceCustomerId)
            ?: return DomainResult.Failure(
                code = ErrorCode.CUSTOMER_NOT_FOUND,
                safeMessage = "Profil sumber tidak ditemukan pada toko aktif."
            )

        val validationErr = validateMergeEligibility(target.isActive == 1, target.mergedIntoCustomerId, source.mergedIntoCustomerId)
        if (validationErr != null) return validationErr

        val txCount = crmDao.countTransactionsForCustomer(tenantId, source.id)
        val targetPrefSigs = crmDao.getRawPreferencesForCustomer(tenantId, target.id).map {
            "${it.preferenceType}|${it.productId.orEmpty()}|${it.preferenceValue.trim().lowercase()}"
        }.toSet()
        val prefCount = crmDao.getRawPreferencesForCustomer(tenantId, source.id).count {
            "${it.preferenceType}|${it.productId.orEmpty()}|${it.preferenceValue.trim().lowercase()}" !in targetPrefSigs
        }
        val targetSegIds = crmDao.listRawMembershipsForCustomer(tenantId, target.id).map { it.segmentId }.toSet()
        val segCount = crmDao.listRawMembershipsForCustomer(tenantId, source.id).count { it.segmentId !in targetSegIds }
        val pointsBal = crmDao.getPointBalance(tenantId, source.id)
        val rewardBal = crmDao.getBisiRewardBalance(tenantId, source.id)
        val visitsCount = crmDao.countAllVisitsForCustomer(tenantId, source.id)

        DomainResult.Success(
            CustomerMergePreview(
                sourceCustomerId = source.id,
                sourceMemberNumber = source.memberNumber,
                sourceName = source.name,
                sourceHasPhone = !source.phone.isNullOrBlank(),
                targetCustomerId = target.id,
                targetMemberNumber = target.memberNumber,
                targetName = target.name,
                targetHasPhone = !target.phone.isNullOrBlank(),
                transactionsToReassign = txCount,
                preferencesToMove = prefCount,
                segmentsToMove = segCount,
                sourcePointsBalance = pointsBal,
                sourceBisiRewardBalance = rewardBal,
                sourceHistoricalVisitsCount = visitsCount,
                canAdoptSourcePhone = target.phone.isNullOrBlank() && !source.phone.isNullOrBlank()
            )
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal menghitung ringkasan penggabungan profil."
        )
    }

    override suspend fun mergeCustomers(
        session: SessionContext,
        input: MergeCustomersInput
    ): DomainResult<MergeCustomersResult> = writeMutex.withLock {
        var outcome: DomainResult<MergeCustomersResult>? = null
        try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val guard = LiveAccessGuard.verify(
                    database = database,
                    session = session,
                    nowEpochMillis = now,
                    requireOwner = true,
                    requiredPermissions = setOf(CustomerMergeConstants.PERMISSION_MERGE_CUSTOMERS),
                    requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
                    expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val target = customerDao.getById(tenantId, input.targetCustomerId)
                if (target == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_NOT_FOUND,
                        safeMessage = "Profil utama tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                val source = customerDao.getById(tenantId, input.sourceCustomerId)
                if (source == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_NOT_FOUND,
                        safeMessage = "Profil sumber tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                if (target.id == source.id) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Profil utama dan profil sumber tidak boleh sama."
                    )
                    return@withTransaction
                }

                val eligibilityErr = validateMergeEligibility(
                    targetIsActive = target.isActive == 1,
                    targetMergedInto = target.mergedIntoCustomerId,
                    sourceMergedInto = source.mergedIntoCustomerId
                )
                if (eligibilityErr != null) {
                    outcome = eligibilityErr
                    return@withTransaction
                }

                // Deteksi kemungkinan siklus pointer merge lama
                if (createsCycle(tenantId, source.id, target.id)) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Penggabungan dibatalkan karena terdeteksi siklus relasi profil."
                    )
                    return@withTransaction
                }

                val mergeId = idGenerator()

                // 1. Pindahkan kepemilikan transaksi historis (HANYA customer_id; snapshot struk tetap utuh)
                val txReassigned = crmDao.reassignTransactionsToTarget(
                    tenantId = tenantId,
                    sourceCustomerId = source.id,
                    targetCustomerId = target.id
                )

                // 2. Pindahkan preferensi aroma (pertahankan seluruh preferensi sumber)
                val sourcePrefs = crmDao.getRawPreferencesForCustomer(tenantId, source.id)
                val targetPrefs = crmDao.getRawPreferencesForCustomer(tenantId, target.id)
                val targetPrefSignatures = targetPrefs.map {
                    "${it.preferenceType}|${it.productId.orEmpty()}|${it.preferenceValue.trim().lowercase()}"
                }.toMutableSet()
                var prefsMoved = 0
                for (pref in sourcePrefs) {
                    val sig = "${pref.preferenceType}|${pref.productId.orEmpty()}|${pref.preferenceValue.trim().lowercase()}"
                    if (targetPrefSignatures.add(sig)) {
                        crmDao.reassignPreferenceToCustomer(tenantId, pref.id, target.id, now)
                        prefsMoved++
                    }
                }

                // 3. Pindahkan keanggotaan segmen secara idempoten (UNIQUE tenant + segment + customer)
                val sourceMemberships = crmDao.listRawMembershipsForCustomer(tenantId, source.id)
                var segmentsMoved = 0
                var segmentsSkipped = 0
                for (membership in sourceMemberships) {
                    val existingOnTarget = crmDao.getSegmentMember(tenantId, membership.segmentId, target.id)
                    if (existingOnTarget != null) {
                        segmentsSkipped++
                    } else {
                        val inserted = crmDao.insertSegmentMemberIgnore(
                            CustomerSegmentMemberEntity(
                                id = idGenerator(),
                                tenantId = tenantId,
                                segmentId = membership.segmentId,
                                customerId = target.id,
                                createdAt = now,
                                createdBy = session.userId.value
                            )
                        )
                        if (inserted > 0L) segmentsMoved++ else segmentsSkipped++
                    }
                }

                // 4. Transfer saldo poin secara append-only (TIDAK mengubah/menghapus ledger lama)
                val sourcePoints = crmDao.getPointBalance(tenantId, source.id)
                if (sourcePoints != 0L) {
                    loyaltyDao.insertPointLedgerIgnore(
                        LoyaltyPointLedgerEntity(
                            id = idGenerator(),
                            tenantId = tenantId,
                            customerId = source.id,
                            transactionId = null,
                            movementType = "MANUAL_ADJUSTMENT",
                            pointsDelta = -sourcePoints,
                            reason = "Merge ke ${target.memberNumber}: ${input.reason}",
                            actorUserId = session.userId.value,
                            occurredAt = now,
                            expiresAt = null,
                            idempotencyKey = "merge_pts_out:$mergeId"
                        )
                    )
                    loyaltyDao.insertPointLedgerIgnore(
                        LoyaltyPointLedgerEntity(
                            id = idGenerator(),
                            tenantId = tenantId,
                            customerId = target.id,
                            transactionId = null,
                            movementType = "MANUAL_ADJUSTMENT",
                            pointsDelta = sourcePoints,
                            reason = "Merge dari ${source.memberNumber}: ${input.reason}",
                            actorUserId = session.userId.value,
                            occurredAt = now,
                            expiresAt = null,
                            idempotencyKey = "merge_pts_in:$mergeId"
                        )
                    )
                    AuditHashChain.append(
                        dao = database.onboardingLicenseDao(),
                        tenantId = tenantId,
                        actorUserId = session.userId.value,
                        action = CustomerMergeConstants.AUDIT_ACTION_LOYALTY_POINTS_TRANSFERRED,
                        objectType = "loyalty_point_ledger",
                        objectId = mergeId,
                        reason = input.reason,
                        changeSummary = "from=${source.memberNumber};to=${target.memberNumber};points=$sourcePoints",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )
                }

                // 5. Transfer saldo reward BISI secara append-only (TIDAK mengubah/menghapus ledger lama)
                val sourceRewards = crmDao.getBisiRewardBalance(tenantId, source.id)
                if (sourceRewards != 0L) {
                    loyaltyDao.insertRewardLedgerIgnore(
                        LoyaltyRewardLedgerEntity(
                            id = idGenerator(),
                            tenantId = tenantId,
                            customerId = source.id,
                            programCode = "BISI",
                            rewardType = "MANUAL_ADJUSTMENT",
                            rewardDelta = -sourceRewards,
                            rewardLabelSnapshot = "Transfer Merge BISI",
                            sourceTransactionId = null,
                            sourceRefundId = null,
                            cycleNumber = null,
                            reason = "Merge ke ${target.memberNumber}: ${input.reason}",
                            actorUserId = session.userId.value,
                            occurredAt = now,
                            idempotencyKey = "merge_bisi_out:$mergeId"
                        )
                    )
                    loyaltyDao.insertRewardLedgerIgnore(
                        LoyaltyRewardLedgerEntity(
                            id = idGenerator(),
                            tenantId = tenantId,
                            customerId = target.id,
                            programCode = "BISI",
                            rewardType = "MANUAL_ADJUSTMENT",
                            rewardDelta = sourceRewards,
                            rewardLabelSnapshot = "Transfer Merge BISI",
                            sourceTransactionId = null,
                            sourceRefundId = null,
                            cycleNumber = null,
                            reason = "Merge dari ${source.memberNumber}: ${input.reason}",
                            actorUserId = session.userId.value,
                            occurredAt = now,
                            idempotencyKey = "merge_bisi_in:$mergeId"
                        )
                    )
                    AuditHashChain.append(
                        dao = database.onboardingLicenseDao(),
                        tenantId = tenantId,
                        actorUserId = session.userId.value,
                        action = CustomerMergeConstants.AUDIT_ACTION_LOYALTY_REWARD_TRANSFERRED,
                        objectType = "loyalty_reward_ledger",
                        objectId = mergeId,
                        reason = input.reason,
                        changeSummary = "from=${source.memberNumber};to=${target.memberNumber};bisi_rewards=$sourceRewards",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )
                }

                val visitsRetained = crmDao.countAllVisitsForCustomer(tenantId, source.id)

                // 6. Opsional: pindahkan WhatsApp ke target HANYA jika target kosong dan diminta OWNER
                var adoptedPhone = false
                if (input.adoptSourcePhoneIfTargetEmpty && target.phone.isNullOrBlank() && !source.phone.isNullOrBlank()) {
                    val phoneToMove = source.phone
                    crmDao.clearCustomerPhone(tenantId, source.id, now)
                    crmDao.setCustomerPhone(tenantId, target.id, phoneToMove, now)
                    adoptedPhone = true
                }

                // 7. Ratakan rantai merge lama & nonaktifkan profil sumber (CST tetap immutable & tidak dipakai ulang)
                crmDao.flattenMergedPointers(tenantId, source.id, target.id, now)
                crmDao.markCustomerMerged(tenantId, source.id, target.id, now)

                // Test hook untuk memverifikasi rollback penuh saat terjadi kegagalan di tengah merge
                onBeforeCommitForTest?.invoke(source.id, target.id)

                // 8. Audit log hash chain TANPA data pribadi berlebihan (tanpa telepon/alamat mentah)
                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = CustomerMergeConstants.AUDIT_ACTION_CUSTOMER_MERGED,
                    objectType = CustomerMergeConstants.AUDIT_OBJECT_CUSTOMER_MERGE,
                    objectId = target.id,
                    reason = input.reason,
                    changeSummary = "source=${source.memberNumber};target=${target.memberNumber};" +
                        "tx=$txReassigned;prefs=$prefsMoved;segments=$segmentsMoved;seg_dup=$segmentsSkipped;" +
                        "points=$sourcePoints;bisi=$sourceRewards;visits_retained=$visitsRetained;phone_adopted=$adoptedPhone",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = DomainResult.Success(
                    MergeCustomersResult(
                        targetCustomerId = target.id,
                        targetMemberNumber = target.memberNumber,
                        sourceCustomerId = source.id,
                        sourceMemberNumber = source.memberNumber,
                        transactionsReassigned = txReassigned,
                        preferencesMoved = prefsMoved,
                        segmentsMoved = segmentsMoved,
                        segmentsSkippedDuplicate = segmentsSkipped,
                        pointsTransferred = sourcePoints,
                        bisiRewardsTransferred = sourceRewards,
                        historicalVisitsRetainedOnSource = visitsRetained,
                        adoptedSourcePhone = adoptedPhone
                    ),
                    operationId = mergeId
                )
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Penggabungan profil pelanggan gagal dan seluruh perubahan telah dibatalkan."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Terjadi konflik integritas saat menggabungkan profil. Seluruh perubahan telah dibatalkan."
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Penggabungan profil gagal disimpan. Seluruh perubahan telah dibatalkan."
            )
        }
    }

    override suspend fun getMergedIntoInfo(
        session: SessionContext,
        customerId: String
    ): DomainResult<Pair<String, String>?> = try {
        val tenantId = session.tenantId.value
        val customer = customerDao.getById(tenantId, customerId) ?: return DomainResult.Success(null)
        val targetId = customer.mergedIntoCustomerId ?: return DomainResult.Success(null)
        if (session.role != UserRole.OWNER && customer.isActive != 1) {
            return DomainResult.Success(null)
        }
        val target = customerDao.getById(tenantId, targetId) ?: return DomainResult.Success(null)
        DomainResult.Success(target.id to target.memberNumber)
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal memeriksa status penggabungan profil."
        )
    }

    private fun validateMergeEligibility(
        targetIsActive: Boolean,
        targetMergedInto: String?,
        sourceMergedInto: String?
    ): DomainResult.Failure? {
        if (!targetIsActive || targetMergedInto != null) {
            return DomainResult.Failure(
                code = ErrorCode.CUSTOMER_INACTIVE,
                safeMessage = "Profil utama harus berstatus aktif dan belum pernah digabung ke profil lain."
            )
        }
        if (sourceMergedInto != null) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Profil sumber sudah pernah digabung ke profil lain sebelumnya."
            )
        }
        return null
    }

    private suspend fun createsCycle(tenantId: String, sourceId: String, targetId: String): Boolean {
        var cursor: String? = targetId
        val visited = mutableSetOf<String>()
        while (cursor != null && visited.add(cursor)) {
            if (cursor == sourceId) return true
            cursor = customerDao.getById(tenantId, cursor)?.mergedIntoCustomerId
        }
        return false
    }
}
