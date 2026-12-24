package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyConfigEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyPointLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyRewardLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyVisitEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PromotionApplicationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PromotionRuleEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleTransactionEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.discount.ApplicableDiscountEvaluation
import com.sumberbarokah.posparfumrefill.domain.loyalty.CustomerLoyaltySummary
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyCalculator
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyConfigRecord
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyPointLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyPointMovementType
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyRewardLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyRewardType
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyVisitRecord
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyVisitStatus
import com.sumberbarokah.posparfumrefill.domain.loyalty.ManualPointAdjustmentInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.RedeemBisiRewardInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.RedeemPointsInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.UpdateLoyaltyConfigInput
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.promotion.AppliedPromotionEvaluation
import com.sumberbarokah.posparfumrefill.domain.promotion.CheckoutBenefitsPreview
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionApplicationRecord
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionBenefit
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionCartLineInput
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionConditions
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionEngine
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionJsonCodec
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionLoyaltyRepository
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionRuleRecord
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionSelectionResult
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionType
import com.sumberbarokah.posparfumrefill.domain.promotion.SavePromotionRuleInput
import com.sumberbarokah.posparfumrefill.domain.promotion.StackingPolicy
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Implementasi Room atomik untuk T17 — Promotion Engine, Poin Loyalitas, & Program BISI.
 *
 * Seluruh operasi:
 * - Diisolasi ketat per `session.tenantId`.
 * - Diverifikasi terhadap user/tenant/sesi aktif di DB.
 * - Menggunakan ledger append-only & audit hash-chained (`AuditHashChain.append`).
 * - Bebas Float/Double untuk seluruh perhitungan nominal & poin.
 */
class RoomPromotionLoyaltyRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : PromotionLoyaltyRepository {

    private val writeMutex = Mutex()
    private val promoDao get() = database.promotionLoyaltyDao()
    private val customerDao get() = database.customerDao()
    private val tenantDao get() = database.tenantCoreDao()
    private val onboardingDao get() = database.onboardingLicenseDao()

    override suspend fun listPromotionRules(
        session: SessionContext
    ): DomainResult<List<PromotionRuleRecord>> = try {
        val guard = requireLiveUserLocked(session, requirePermission = null)
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val rules = promoDao.listPromotionRules(session.tenantId.value).mapNotNull { it.toDomainRecord() }
            DomainResult.Success(rules)
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal membaca daftar promosi.")
    }

    override suspend fun savePromotionRule(
        session: SessionContext,
        input: SavePromotionRuleInput
    ): DomainResult<PromotionRuleRecord> = writeMutex.withLock {
        val guard = requireLiveUserLocked(session, requirePermission = "MANAGE_PROMOTIONS")
        if (guard is DomainResult.Failure) return@withLock guard

        val cleanName = input.name.trim()
        if (cleanName.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama promosi wajib diisi.",
                fieldErrors = mapOf("name" to FieldValidationCode.REQUIRED)
            )
        }
        if (cleanName.length > 100) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nama promosi maksimal 100 karakter."
            )
        }
        if (input.endsAtEpochMillis != null && input.endsAtEpochMillis < input.startsAtEpochMillis) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Tanggal berakhir tidak boleh sebelum tanggal mulai."
            )
        }
        if (input.quota != null && input.quota <= 0) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kuota promosi harus lebih dari 0 jika diisi.",
                fieldErrors = mapOf("quota" to FieldValidationCode.MUST_BE_POSITIVE)
            )
        }
        if (input.conditions.maxUsagePerCustomer != null && input.conditions.maxUsagePerCustomer <= 0) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Batas pakai per pelanggan harus lebih dari 0 jika diisi."
            )
        }
        if (input.conditions.minSubtotalRupiah < 0L ||
            input.conditions.minTotalQty < 0 ||
            input.conditions.minRefillMl < 0
        ) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Syarat promosi tidak boleh bernilai negatif."
            )
        }
        if (input.benefit.fixedAmountRupiah < 0L ||
            input.benefit.percentagePoints !in 0..100 ||
            (input.benefit.maxDiscountRupiah != null && input.benefit.maxDiscountRupiah < 0L) ||
            input.benefit.bonusQuantityMl < 0 ||
            input.benefit.bonusQuantityUnits < 0 ||
            input.benefit.giftValueEstimateRupiah < 0L ||
            input.benefit.rewardPointsBonus < 0L
        ) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nilai manfaat promosi tidak valid."
            )
        }

        val cleanBonusProductId = input.benefit.bonusProductId?.trim()?.ifEmpty { null }
        val hasMonetaryDiscount = input.benefit.fixedAmountRupiah > 0L || input.benefit.percentagePoints > 0
        val hasLinkedBonusItem = cleanBonusProductId != null &&
            (input.benefit.bonusQuantityMl > 0 || input.benefit.bonusQuantityUnits > 0)
        val hasRealBenefitForType = when (input.promotionType) {
            PromotionType.FIXED_DISCOUNT -> input.benefit.fixedAmountRupiah > 0L
            PromotionType.PERCENTAGE_DISCOUNT -> input.benefit.percentagePoints in 1..100
            PromotionType.PRODUCT_DISCOUNT ->
                input.conditions.targetProductIds.isNotEmpty() && hasMonetaryDiscount
            PromotionType.BUNDLING ->
                input.conditions.bundleProductIds.size >= 2 && hasMonetaryDiscount
            PromotionType.FREE_REFILL ->
                hasMonetaryDiscount || input.benefit.bonusQuantityMl > 0 || hasLinkedBonusItem
            PromotionType.BONUS_FRAGRANCE,
            PromotionType.MIN_PURCHASE_GIFT ->
                hasMonetaryDiscount || hasLinkedBonusItem
            PromotionType.LOYALTY_REWARD ->
                hasMonetaryDiscount || input.benefit.rewardPointsBonus > 0L || hasLinkedBonusItem
        }
        if (!hasRealBenefitForType) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Promosi wajib memiliki manfaat transaksi nyata (nominal/persen diskon, produk bonus berstok, atau bonus poin). Teks label saja tidak diizinkan."
            )
        }
        if (cleanBonusProductId != null &&
            input.benefit.bonusQuantityMl <= 0 &&
            input.benefit.bonusQuantityUnits <= 0
        ) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Produk bonus wajib disertai jumlah ml atau unit lebih dari 0."
            )
        }

        if (input.promotionType == PromotionType.BUNDLING && input.conditions.bundleProductIds.size < 2) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Promosi bundling membutuhkan minimal 2 produk."
            )
        }

        return@withLock try {
            val tenantId = session.tenantId.value
            val actorId = session.userId.value
            val now = clockProvider.nowEpochMillis()
            val encodedCond = PromotionJsonCodec.encodeConditions(input.conditions)
            val encodedBenefit = PromotionJsonCodec.encodeBenefit(input.benefit)
            var result: DomainResult<PromotionRuleRecord>? = null

            database.withTransaction {
                if (cleanBonusProductId != null) {
                    val bonusProduct = database.t05CatalogRecipeDao().getProductById(tenantId, cleanBonusProductId)
                    if (bonusProduct == null || bonusProduct.isActive != 1) {
                        result = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Produk bonus promosi tidak ditemukan atau sedang nonaktif."
                        )
                        return@withTransaction
                    }
                }
                val existing = input.id?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    promoDao.getPromotionRuleById(tenantId, it)
                }
                if (input.id != null && input.id.isNotBlank() && existing == null) {
                    result = DomainResult.Failure(
                        code = ErrorCode.TENANT_MISMATCH,
                        safeMessage = "Aturan promosi tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }

                val entity = if (existing == null) {
                    val created = PromotionRuleEntity(
                        id = idGenerator(),
                        tenantId = tenantId,
                        name = cleanName,
                        promotionType = input.promotionType.name,
                        conditionsJson = encodedCond,
                        benefitJson = encodedBenefit,
                        priority = input.priority,
                        stackingPolicy = input.stackingPolicy.name,
                        quota = input.quota,
                        startsAt = input.startsAtEpochMillis,
                        endsAt = input.endsAtEpochMillis,
                        isActive = if (input.isActive) 1 else 0,
                        createdBy = actorId,
                        createdAt = now,
                        updatedAt = now
                    )
                    promoDao.insertPromotionRule(created)
                    AuditHashChain.append(
                        dao = onboardingDao,
                        tenantId = tenantId,
                        actorUserId = actorId,
                        action = AUDIT_PROMO_CREATED,
                        objectType = "promotion_rule",
                        objectId = created.id,
                        reason = "CREATE_PROMOTION",
                        changeSummary = "name=$cleanName;type=${created.promotionType};stacking=${created.stackingPolicy};active=${created.isActive}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )
                    created
                } else {
                    val updated = existing.copy(
                        name = cleanName,
                        promotionType = input.promotionType.name,
                        conditionsJson = encodedCond,
                        benefitJson = encodedBenefit,
                        priority = input.priority,
                        stackingPolicy = input.stackingPolicy.name,
                        quota = input.quota,
                        startsAt = input.startsAtEpochMillis,
                        endsAt = input.endsAtEpochMillis,
                        isActive = if (input.isActive) 1 else 0,
                        updatedAt = now
                    )
                    promoDao.updatePromotionRule(updated)
                    AuditHashChain.append(
                        dao = onboardingDao,
                        tenantId = tenantId,
                        actorUserId = actorId,
                        action = AUDIT_PROMO_UPDATED,
                        objectType = "promotion_rule",
                        objectId = updated.id,
                        reason = "UPDATE_PROMOTION",
                        changeSummary = "name=$cleanName;type=${updated.promotionType};stacking=${updated.stackingPolicy};active=${updated.isActive}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )
                    updated
                }

                val mapped = entity.toDomainRecord()
                    ?: run {
                        result = DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Data promosi tidak valid.")
                        return@withTransaction
                    }
                result = DomainResult.Success(mapped, operationId = mapped.id)
            }

            result ?: DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal menyimpan aturan promosi.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteFullException) {
            DomainResult.Failure(ErrorCode.STORAGE_FULL, "Penyimpanan perangkat penuh.", retryable = true)
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Aturan promosi melanggar aturan integritas data.")
        } catch (_: SQLiteException) {
            DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal menyimpan aturan promosi.")
        }
    }

    override suspend fun setPromotionRuleActive(
        session: SessionContext,
        ruleId: String,
        isActive: Boolean
    ): DomainResult<PromotionRuleRecord> = writeMutex.withLock {
        val guard = requireLiveUserLocked(session, requirePermission = "MANAGE_PROMOTIONS")
        if (guard is DomainResult.Failure) return@withLock guard

        return@withLock try {
            val tenantId = session.tenantId.value
            val actorId = session.userId.value
            val now = clockProvider.nowEpochMillis()
            var result: DomainResult<PromotionRuleRecord>? = null

            database.withTransaction {
                val existing = promoDao.getPromotionRuleById(tenantId, ruleId)
                if (existing == null) {
                    result = DomainResult.Failure(
                        code = ErrorCode.TENANT_MISMATCH,
                        safeMessage = "Aturan promosi tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                val updated = existing.copy(isActive = if (isActive) 1 else 0, updatedAt = now)
                promoDao.updatePromotionRule(updated)
                AuditHashChain.append(
                    dao = onboardingDao,
                    tenantId = tenantId,
                    actorUserId = actorId,
                    action = if (isActive) AUDIT_PROMO_ACTIVATED else AUDIT_PROMO_DEACTIVATED,
                    objectType = "promotion_rule",
                    objectId = updated.id,
                    reason = if (isActive) "ACTIVATE_PROMOTION" else "DEACTIVATE_PROMOTION",
                    changeSummary = "name=${updated.name};is_active=${updated.isActive}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                result = DomainResult.Success(updated.toDomainRecord()!!, operationId = updated.id)
            }
            result ?: DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal memperbarui status promosi.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteException) {
            DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal memperbarui status promosi.")
        }
    }

    override suspend fun getLoyaltyConfig(
        session: SessionContext
    ): DomainResult<LoyaltyConfigRecord> = try {
        val guard = requireLiveUserLocked(session, requirePermission = null)
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val entity = promoDao.getLoyaltyConfig(session.tenantId.value)
            DomainResult.Success(
                entity?.toDomainRecord()
                    ?: LoyaltyConfigRecord.defaultFor(session.tenantId, clockProvider.nowEpochMillis())
            )
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal membaca konfigurasi loyalitas.")
    }

    override suspend fun updateLoyaltyConfig(
        session: SessionContext,
        input: UpdateLoyaltyConfigInput
    ): DomainResult<LoyaltyConfigRecord> = writeMutex.withLock {
        val guard = requireLiveUserLocked(session, requirePermission = "MANAGE_LOYALTY")
        if (guard is DomainResult.Failure) return@withLock guard

        if (input.earnSpendUnitRupiah <= 0L || input.pointsPerSpendUnit <= 0L) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Rasio perolehan poin harus bernilai positif."
            )
        }
        if (input.redeemPointValueRupiah < 0L || input.rewardPointsCost < 0L) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nilai tukar dan biaya poin tidak boleh negatif."
            )
        }
        if (input.pointExpiryDays != null && input.pointExpiryDays <= 0) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Masa berlaku poin harus lebih dari 0 hari atau dikosongkan (tidak kedaluwarsa)."
            )
        }
        if (input.bisiRequiredVisits <= 0) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Jumlah kunjungan program BISI wajib lebih dari 0."
            )
        }
        if (input.bisiMaxFreeRefillMl != null && input.bisiMaxFreeRefillMl <= 0) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.INVALID_VOLUME,
                safeMessage = "Batas maksimal ml refill gratis BISI harus lebih dari 0 ml atau dikosongkan.",
                fieldErrors = mapOf("bisiMaxFreeRefillMl" to FieldValidationCode.MUST_BE_POSITIVE)
            )
        }
        val cleanBisiLabel = input.bisiRewardLabel.trim().ifEmpty {
            LoyaltyConfigRecord.DEFAULT_BISI_REWARD_LABEL
        }

        return@withLock try {
            val tenantId = session.tenantId.value
            val actorId = session.userId.value
            val now = clockProvider.nowEpochMillis()
            val entity = LoyaltyConfigEntity(
                tenantId = tenantId,
                pointsEnabled = if (input.pointsEnabled) 1 else 0,
                earnSpendUnitRupiah = input.earnSpendUnitRupiah,
                pointsPerSpendUnit = input.pointsPerSpendUnit,
                redeemPointValueRupiah = input.redeemPointValueRupiah,
                rewardCatalogLabel = input.rewardCatalogLabel?.trim()?.ifEmpty { null },
                rewardPointsCost = input.rewardPointsCost,
                pointExpiryDays = input.pointExpiryDays,
                bisiEnabled = if (input.bisiEnabled) 1 else 0,
                bisiRequiredVisits = input.bisiRequiredVisits,
                bisiRewardLabel = cleanBisiLabel,
                bisiMaxFreeRefillMl = input.bisiMaxFreeRefillMl,
                updatedBy = actorId,
                updatedAt = now
            )
            database.withTransaction {
                promoDao.upsertLoyaltyConfig(entity)
                AuditHashChain.append(
                    dao = onboardingDao,
                    tenantId = tenantId,
                    actorUserId = actorId,
                    action = AUDIT_LOYALTY_CONFIG_UPDATED,
                    objectType = "loyalty_config",
                    objectId = tenantId,
                    reason = "UPDATE_LOYALTY_CONFIG",
                    changeSummary = "points_enabled=${entity.pointsEnabled};earn=${entity.pointsPerSpendUnit}/${entity.earnSpendUnitRupiah};expiry=${entity.pointExpiryDays ?: "NONE"};bisi_enabled=${entity.bisiEnabled};bisi_visits=${entity.bisiRequiredVisits};bisi_max_ml=${entity.bisiMaxFreeRefillMl ?: "NULL"}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
            }
            DomainResult.Success(entity.toDomainRecord(), operationId = tenantId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteFullException) {
            DomainResult.Failure(ErrorCode.STORAGE_FULL, "Penyimpanan perangkat penuh.", retryable = true)
        } catch (_: SQLiteException) {
            DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal menyimpan konfigurasi loyalitas.")
        }
    }

    override suspend fun getCustomerLoyaltySummary(
        session: SessionContext,
        customerId: String
    ): DomainResult<CustomerLoyaltySummary> = try {
        val guard = requireLiveUserLocked(session, requirePermission = null)
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val tenantId = session.tenantId.value
            val customer = customerDao.getById(tenantId, customerId)
            if (customer == null) {
                DomainResult.Failure(ErrorCode.CUSTOMER_NOT_FOUND, "Pelanggan tidak ditemukan pada toko aktif.")
            } else {
                val config = promoDao.getLoyaltyConfig(tenantId)?.toDomainRecord()
                    ?: LoyaltyConfigRecord.defaultFor(session.tenantId, clockProvider.nowEpochMillis())
                val pointBalance = promoDao.getPointBalance(tenantId, customerId)
                val activeVisits = promoDao.countActiveVisits(tenantId, customerId)
                val rewardBalance = promoDao.getRewardBalance(tenantId, customerId)
                val pointHistory = promoDao.listPointLedger(tenantId, customerId).mapNotNull { it.toDomainRecord() }
                val visitHistory = promoDao.listVisits(tenantId, customerId).mapNotNull { it.toDomainRecord() }
                val rewardHistory = promoDao.listRewardLedger(tenantId, customerId).mapNotNull { it.toDomainRecord() }

                DomainResult.Success(
                    CustomerLoyaltySummary(
                        customerId = customerId,
                        config = config,
                        pointBalance = pointBalance,
                        activeBisiVisits = activeVisits,
                        bisiCycleProgress = LoyaltyCalculator.computeCycleProgress(activeVisits, config.bisiRequiredVisits),
                        bisiRequiredVisits = config.bisiRequiredVisits,
                        bisiRewardBalance = rewardBalance,
                        pointHistory = pointHistory,
                        visitHistory = visitHistory,
                        rewardHistory = rewardHistory
                    )
                )
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal membaca ringkasan loyalitas pelanggan.")
    }

    override suspend fun adjustLoyaltyPoints(
        session: SessionContext,
        input: ManualPointAdjustmentInput
    ): DomainResult<LoyaltyPointLedgerRecord> = writeMutex.withLock {
        val guard = requireLiveUserLocked(session, requirePermission = "ADJUST_LOYALTY_POINTS")
        if (guard is DomainResult.Failure) return@withLock guard

        val cleanReason = input.reason.trim()
        val cleanKey = input.idempotencyKey.trim()
        if (input.pointsDelta == 0L) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Jumlah penyesuaian poin tidak boleh 0."
            )
        }
        if (cleanReason.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan penyesuaian poin wajib diisi.",
                fieldErrors = mapOf("reason" to FieldValidationCode.REQUIRED)
            )
        }
        if (cleanKey.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Kunci idempotensi wajib diisi."
            )
        }

        return@withLock try {
            val tenantId = session.tenantId.value
            val actorId = session.userId.value
            val now = clockProvider.nowEpochMillis()
            var result: DomainResult<LoyaltyPointLedgerRecord>? = null

            database.withTransaction {
                val existing = promoDao.getPointLedgerByIdempotencyKey(tenantId, cleanKey)
                if (existing != null) {
                    if (existing.customerId != input.customerId || existing.pointsDelta != input.pointsDelta) {
                        result = DomainResult.Failure(
                            code = ErrorCode.IDEMPOTENCY_CONFLICT,
                            safeMessage = "Kunci idempotensi sudah dipakai untuk penyesuaian poin lain."
                        )
                    } else {
                        result = DomainResult.Success(existing.toDomainRecord()!!, operationId = existing.id)
                    }
                    return@withTransaction
                }

                val customer = customerDao.getById(tenantId, input.customerId)
                if (customer == null) {
                    result = DomainResult.Failure(ErrorCode.CUSTOMER_NOT_FOUND, "Pelanggan tidak ditemukan pada toko aktif.")
                    return@withTransaction
                }

                val movementType = LoyaltyPointMovementType.MANUAL_ADJUSTMENT
                val entity = LoyaltyPointLedgerEntity(
                    id = idGenerator(),
                    tenantId = tenantId,
                    customerId = input.customerId,
                    transactionId = null,
                    movementType = movementType.name,
                    pointsDelta = input.pointsDelta,
                    reason = cleanReason,
                    actorUserId = actorId,
                    occurredAt = now,
                    expiresAt = null,
                    idempotencyKey = cleanKey
                )
                promoDao.insertPointLedgerIgnore(entity)
                AuditHashChain.append(
                    dao = onboardingDao,
                    tenantId = tenantId,
                    actorUserId = actorId,
                    action = AUDIT_POINTS_ADJUSTED,
                    objectType = "loyalty_point_ledger",
                    objectId = entity.id,
                    reason = cleanReason,
                    changeSummary = "customer_id=${input.customerId};delta=${input.pointsDelta};type=${movementType.name}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                result = DomainResult.Success(entity.toDomainRecord()!!, operationId = entity.id)
            }
            result ?: DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal menyesuaikan poin pelanggan.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteException) {
            DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal menyesuaikan poin pelanggan.")
        }
    }

    override suspend fun redeemLoyaltyPoints(
        session: SessionContext,
        input: RedeemPointsInput
    ): DomainResult<LoyaltyPointLedgerRecord> = writeMutex.withLock {
        val guard = requireLiveUserLocked(session, requirePermission = "REDEEM_LOYALTY_REWARD")
        if (guard is DomainResult.Failure) return@withLock guard

        val cleanLabel = input.rewardLabel.trim()
        val cleanKey = input.idempotencyKey.trim()
        if (input.pointsToRedeem <= 0L) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Jumlah poin yang ditukar harus lebih dari 0."
            )
        }
        if (cleanLabel.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama hadiah/reward wajib diisi."
            )
        }
        if (cleanKey.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Kunci idempotensi wajib diisi."
            )
        }

        return@withLock try {
            val tenantId = session.tenantId.value
            val actorId = session.userId.value
            val now = clockProvider.nowEpochMillis()
            var result: DomainResult<LoyaltyPointLedgerRecord>? = null

            database.withTransaction {
                val existing = promoDao.getPointLedgerByIdempotencyKey(tenantId, cleanKey)
                if (existing != null) {
                    if (existing.customerId != input.customerId || existing.pointsDelta != -input.pointsToRedeem) {
                        result = DomainResult.Failure(
                            code = ErrorCode.IDEMPOTENCY_CONFLICT,
                            safeMessage = "Kunci idempotensi sudah dipakai untuk penukaran poin lain."
                        )
                    } else {
                        result = DomainResult.Success(existing.toDomainRecord()!!, operationId = existing.id)
                    }
                    return@withTransaction
                }

                val customer = customerDao.getById(tenantId, input.customerId)
                if (customer == null) {
                    result = DomainResult.Failure(ErrorCode.CUSTOMER_NOT_FOUND, "Pelanggan tidak ditemukan pada toko aktif.")
                    return@withTransaction
                }
                val balance = promoDao.getPointBalance(tenantId, input.customerId)
                if (balance < input.pointsToRedeem) {
                    result = DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Saldo poin tidak mencukupi (tersedia: $balance poin)."
                    )
                    return@withTransaction
                }

                val entity = LoyaltyPointLedgerEntity(
                    id = idGenerator(),
                    tenantId = tenantId,
                    customerId = input.customerId,
                    transactionId = null,
                    movementType = LoyaltyPointMovementType.REDEEM.name,
                    pointsDelta = -input.pointsToRedeem,
                    reason = "Tukar poin: $cleanLabel",
                    actorUserId = actorId,
                    occurredAt = now,
                    expiresAt = null,
                    idempotencyKey = cleanKey
                )
                promoDao.insertPointLedgerIgnore(entity)
                AuditHashChain.append(
                    dao = onboardingDao,
                    tenantId = tenantId,
                    actorUserId = actorId,
                    action = AUDIT_POINTS_REDEEMED,
                    objectType = "loyalty_point_ledger",
                    objectId = entity.id,
                    reason = cleanLabel,
                    changeSummary = "customer_id=${input.customerId};redeemed=${input.pointsToRedeem}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                result = DomainResult.Success(entity.toDomainRecord()!!, operationId = entity.id)
            }
            result ?: DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal menukar poin pelanggan.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteException) {
            DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal menukar poin pelanggan.")
        }
    }

    override suspend fun redeemBisiReward(
        session: SessionContext,
        input: RedeemBisiRewardInput
    ): DomainResult<LoyaltyRewardLedgerRecord> = writeMutex.withLock {
        val guard = requireLiveUserLocked(session, requirePermission = "REDEEM_LOYALTY_REWARD")
        if (guard is DomainResult.Failure) return@withLock guard

        val cleanReason = input.reason.trim().ifEmpty { "Penukaran reward BISI" }
        val cleanKey = input.idempotencyKey.trim()
        val sourceTxId = input.sourceTransactionId?.trim()?.ifEmpty { null }
        if (cleanKey.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Kunci idempotensi wajib diisi."
            )
        }
        if (sourceTxId == null) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Penukaran reward BISI wajib dilakukan terintegrasi melalui checkout transaksi refill."
            )
        }

        return@withLock try {
            val tenantId = session.tenantId.value
            val actorId = session.userId.value
            val now = clockProvider.nowEpochMillis()
            var result: DomainResult<LoyaltyRewardLedgerRecord>? = null

            database.withTransaction {
                val existing = promoDao.getRewardLedgerByIdempotencyKey(tenantId, cleanKey)
                if (existing != null) {
                    if (existing.customerId != input.customerId ||
                        existing.rewardType != LoyaltyRewardType.REDEEM.name ||
                        existing.sourceTransactionId != sourceTxId
                    ) {
                        result = DomainResult.Failure(
                            code = ErrorCode.IDEMPOTENCY_CONFLICT,
                            safeMessage = "Kunci idempotensi sudah dipakai untuk penukaran reward lain."
                        )
                    } else {
                        result = DomainResult.Success(existing.toDomainRecord()!!, operationId = existing.id)
                    }
                    return@withTransaction
                }

                val customer = customerDao.getById(tenantId, input.customerId)
                if (customer == null) {
                    result = DomainResult.Failure(ErrorCode.CUSTOMER_NOT_FOUND, "Pelanggan tidak ditemukan pada toko aktif.")
                    return@withTransaction
                }
                val config = promoDao.getLoyaltyConfig(tenantId)?.toDomainRecord()
                    ?: LoyaltyConfigRecord.defaultFor(session.tenantId, now)
                if (!config.bisiEnabled) {
                    result = DomainResult.Failure(
                        code = ErrorCode.LOYALTY_REWARD_NOT_AVAILABLE,
                        safeMessage = "Program BISI sedang dinonaktifkan."
                    )
                    return@withTransaction
                }
                val maxFreeMl = config.bisiMaxFreeRefillMl
                if (maxFreeMl == null || maxFreeMl <= 0) {
                    result = DomainResult.Failure(
                        code = ErrorCode.LOYALTY_BISI_VOLUME_LIMIT_NOT_CONFIGURED,
                        safeMessage = "Batas maksimal ml refill gratis BISI belum dikonfigurasi oleh Pemilik Toko."
                    )
                    return@withTransaction
                }
                val tx = database.checkoutDao().getSaleTransactionById(tenantId, sourceTxId)
                if (tx == null || tx.customerId != input.customerId) {
                    result = DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Transaksi referensi penukaran BISI tidak valid untuk pelanggan ini."
                    )
                    return@withTransaction
                }
                val balance = promoDao.getRewardBalance(tenantId, input.customerId)
                if (balance <= 0L) {
                    result = DomainResult.Failure(
                        code = ErrorCode.LOYALTY_REWARD_NOT_AVAILABLE,
                        safeMessage = "Pelanggan belum memiliki saldo reward BISI yang dapat ditukar."
                    )
                    return@withTransaction
                }

                val alloc = LoyaltyCalculator.allocateBisiRefill(
                    totalFillMl = input.requestedRefillMl ?: maxFreeMl,
                    maxFreeRefillMl = maxFreeMl,
                    unitPricePerMlRupiah = 0L
                )
                val entity = LoyaltyRewardLedgerEntity(
                    id = idGenerator(),
                    tenantId = tenantId,
                    customerId = input.customerId,
                    programCode = LoyaltyConfigRecord.PROGRAM_CODE_BISI,
                    rewardType = LoyaltyRewardType.REDEEM.name,
                    rewardDelta = -1L,
                    rewardLabelSnapshot = config.bisiRewardLabel,
                    sourceTransactionId = sourceTxId,
                    sourceRefundId = null,
                    cycleNumber = null,
                    bisiMaxFreeRefillMlSnapshot = alloc.maxFreeRefillMl,
                    freeRefillMlSnapshot = alloc.freeRefillMl,
                    totalRefillMlSnapshot = alloc.totalRefillMl,
                    paidExcessMlSnapshot = alloc.paidExcessMl,
                    reason = cleanReason,
                    actorUserId = actorId,
                    occurredAt = now,
                    idempotencyKey = cleanKey
                )
                promoDao.insertRewardLedgerIgnore(entity)
                AuditHashChain.append(
                    dao = onboardingDao,
                    tenantId = tenantId,
                    actorUserId = actorId,
                    action = AUDIT_BISI_REWARD_REDEEMED,
                    objectType = "loyalty_reward_ledger",
                    objectId = entity.id,
                    reason = cleanReason,
                    changeSummary = "customer_id=${input.customerId};tx_id=$sourceTxId;program=BISI;delta=-1;max_ml=${alloc.maxFreeRefillMl};free_ml=${alloc.freeRefillMl};excess_ml=${alloc.paidExcessMl}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                result = DomainResult.Success(entity.toDomainRecord()!!, operationId = entity.id)
            }
            result ?: DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal menukar reward BISI.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteException) {
            DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal menukar reward BISI.")
        }
    }

    override suspend fun previewCheckoutBenefits(
        session: SessionContext,
        cartLines: List<PromotionCartLineInput>,
        customerId: String?,
        selectedT08Discount: ApplicableDiscountEvaluation?
    ): DomainResult<CheckoutBenefitsPreview> = try {
        val guard = requireLiveUserLocked(session, requirePermission = null)
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val tenantId = session.tenantId
            val now = clockProvider.nowEpochMillis()
            val cleanCustomerId = customerId?.trim()?.ifEmpty { null }
            val selection = evaluatePromotionsForCheckoutLocked(
                tenantId = tenantId,
                cartLines = cartLines,
                customerId = cleanCustomerId,
                nowEpochMillis = now,
                selectedT08Discount = selectedT08Discount
            )
            val config = getLoyaltyConfigForTenantLocked(tenantId.value, now)
            val bisiBalance = cleanCustomerId?.let { promoDao.getRewardBalance(tenantId.value, it) } ?: 0L
            val pointBalance = cleanCustomerId?.let { promoDao.getPointBalance(tenantId.value, it) } ?: 0L
            DomainResult.Success(
                CheckoutBenefitsPreview(
                    promoSelection = selection,
                    loyaltyConfig = config,
                    customerBisiRewardBalance = bisiBalance,
                    customerPointBalance = pointBalance
                )
            )
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal mengevaluasi pratinjau promosi & loyalitas.")
    }

    // ---------- Internal Helpers for RoomCheckoutRepository & RoomRefundRepository ----------

    internal suspend fun getLoyaltyConfigForTenantLocked(
        tenantId: String,
        nowEpochMillis: Long
    ): LoyaltyConfigRecord {
        return promoDao.getLoyaltyConfig(tenantId)?.toDomainRecord()
            ?: LoyaltyConfigRecord.defaultFor(TenantId(tenantId), nowEpochMillis)
    }

    internal suspend fun getBisiRewardBalanceLocked(
        tenantId: String,
        customerId: String
    ): Long = promoDao.getRewardBalance(tenantId, customerId)

    internal suspend fun getRedeemedBisiForTransactionLocked(
        tenantId: String,
        transactionId: String
    ): LoyaltyRewardLedgerRecord? {
        return promoDao.getRedeemedRewardByTransaction(tenantId, transactionId)?.toDomainRecord()
    }

    internal suspend fun redeemBisiRewardForCheckoutLocked(
        tenantId: String,
        customerId: String,
        transactionId: String,
        transactionNumber: String,
        maxFreeRefillMlSnapshot: Int,
        freeRefillMlSnapshot: Int,
        totalRefillMlSnapshot: Int,
        paidExcessMlSnapshot: Int,
        rewardLabelSnapshot: String,
        actorUserId: String,
        nowEpochMillis: Long
    ): LoyaltyRewardLedgerRecord {
        val redeemKey = "t17:bisi:redeem:$transactionId"
        val existing = promoDao.getRewardLedgerByIdempotencyKey(tenantId, redeemKey)
        if (existing != null) {
            return existing.toDomainRecord()!!
        }
        val entity = LoyaltyRewardLedgerEntity(
            id = idGenerator(),
            tenantId = tenantId,
            customerId = customerId,
            programCode = LoyaltyConfigRecord.PROGRAM_CODE_BISI,
            rewardType = LoyaltyRewardType.REDEEM.name,
            rewardDelta = -1L,
            rewardLabelSnapshot = rewardLabelSnapshot,
            sourceTransactionId = transactionId,
            sourceRefundId = null,
            cycleNumber = null,
            bisiMaxFreeRefillMlSnapshot = maxFreeRefillMlSnapshot,
            freeRefillMlSnapshot = freeRefillMlSnapshot,
            totalRefillMlSnapshot = totalRefillMlSnapshot,
            paidExcessMlSnapshot = paidExcessMlSnapshot,
            reason = "Penukaran reward BISI pada $transactionNumber ($freeRefillMlSnapshot ml gratis, kelebihan $paidExcessMlSnapshot ml)",
            actorUserId = actorUserId,
            occurredAt = nowEpochMillis,
            idempotencyKey = redeemKey
        )
        val insertedId = promoDao.insertRewardLedgerIgnore(entity)
        if (insertedId != -1L) {
            AuditHashChain.append(
                dao = onboardingDao,
                tenantId = tenantId,
                actorUserId = actorUserId,
                action = AUDIT_BISI_REWARD_REDEEMED,
                objectType = "loyalty_reward_ledger",
                objectId = entity.id,
                reason = entity.reason,
                changeSummary = "customer_id=$customerId;tx_id=$transactionId;program=BISI;delta=-1;max_ml=$maxFreeRefillMlSnapshot;free_ml=$freeRefillMlSnapshot;total_ml=$totalRefillMlSnapshot;excess_ml=$paidExcessMlSnapshot",
                occurredAt = nowEpochMillis,
                idGenerator = idGenerator
            )
        }
        return entity.toDomainRecord()!!
    }

    internal suspend fun evaluatePromotionsForCheckoutLocked(
        tenantId: TenantId,
        cartLines: List<PromotionCartLineInput>,
        customerId: String?,
        nowEpochMillis: Long,
        selectedT08Discount: ApplicableDiscountEvaluation?
    ): PromotionSelectionResult {
        val activeRules = promoDao.listActivePromotionRulesAt(tenantId.value, nowEpochMillis)
            .mapNotNull { it.toDomainRecord() }
        if (activeRules.isEmpty()) {
            return PromotionSelectionResult(
                useSelectedT08Discount = selectedT08Discount != null,
                appliedPromotions = emptyList(),
                totalDiscountRupiah = selectedT08Discount?.actualDiscount?.amount ?: 0L,
                lineAllocations = selectedT08Discount?.lineAllocations
                    ?.associate { it.cartLineId to it.allocatedDiscount.amount }
                    .orEmpty()
            )
        }

        val totalUsage = mutableMapOf<String, Int>()
        val customerUsage = mutableMapOf<String, Int>()
        for (rule in activeRules) {
            totalUsage[rule.id] = promoDao.countPromotionUsageTotal(tenantId.value, rule.id)
            if (!customerId.isNullOrBlank()) {
                customerUsage[rule.id] = promoDao.countPromotionUsageForCustomer(tenantId.value, rule.id, customerId)
            }
        }

        return PromotionEngine.evaluateAndSelect(
            expectedTenantId = tenantId,
            candidateRules = activeRules,
            totalUsageByRuleId = totalUsage,
            customerUsageByRuleId = customerUsage,
            cartLines = cartLines,
            customerId = customerId,
            nowEpochMillis = nowEpochMillis,
            selectedT08Discount = selectedT08Discount
        )
    }

    data class CheckoutLoyaltyCommitOutcome(
        val promotionApplications: List<PromotionApplicationRecord>,
        val earnedLoyaltyPoints: Long,
        val bisiVisitRecorded: Boolean,
        val bisiRewardEarned: Boolean
    )

    internal suspend fun recordCheckoutPromotionAndLoyaltyLocked(
        tenantId: TenantId,
        transactionId: String,
        transactionNumber: String,
        customerId: String?,
        actorUserId: String,
        grandTotalRupiah: Long,
        hasAtLeastOneRefillLine: Boolean,
        appliedPromotions: List<AppliedPromotionEvaluation>,
        nowEpochMillis: Long
    ): CheckoutLoyaltyCommitOutcome {
        val savedApps = ArrayList<PromotionApplicationRecord>(appliedPromotions.size)
        for (promo in appliedPromotions) {
            val entity = PromotionApplicationEntity(
                id = idGenerator(),
                tenantId = tenantId.value,
                transactionId = transactionId,
                promotionRuleId = promo.rule.id,
                promotionNameSnapshot = promo.rule.name,
                typeSnapshot = promo.rule.promotionType.name,
                conditionsSnapshot = promo.conditionsSnapshotJson,
                benefitSnapshot = promo.benefitSnapshotJson,
                actualDiscount = promo.actualDiscountRupiah,
                rewardReference = promo.rewardReference,
                customerId = customerId,
                createdAt = nowEpochMillis
            )
            promoDao.insertPromotionApplication(entity)
            savedApps += entity.toDomainRecord()!!
        }

        if (customerId.isNullOrBlank()) {
            return CheckoutLoyaltyCommitOutcome(
                promotionApplications = savedApps,
                earnedLoyaltyPoints = 0L,
                bisiVisitRecorded = false,
                bisiRewardEarned = false
            )
        }

        val config = promoDao.getLoyaltyConfig(tenantId.value)?.toDomainRecord()
            ?: LoyaltyConfigRecord.defaultFor(tenantId, nowEpochMillis)

        // 1. Poin loyalitas dihitung dari grandTotal bersih SETELAH diskon.
        val basePoints = LoyaltyCalculator.calculateEarnedPoints(
            config = config,
            netGrandTotalRupiah = grandTotalRupiah,
            hasRegisteredCustomer = true
        )
        val promoBonusPoints = appliedPromotions.sumOf { it.rule.benefit.rewardPointsBonus.coerceAtLeast(0L) }
        val totalEarnedPoints = try {
            Math.addExact(basePoints, promoBonusPoints)
        } catch (_: ArithmeticException) {
            Long.MAX_VALUE
        }
        if (totalEarnedPoints > 0L) {
            val earnKey = "t17:pt:earn:$transactionId"
            val expiresAt = LoyaltyCalculator.computeExpiryEpochMillis(config, nowEpochMillis)
            val ptEntity = LoyaltyPointLedgerEntity(
                id = idGenerator(),
                tenantId = tenantId.value,
                customerId = customerId,
                transactionId = transactionId,
                movementType = LoyaltyPointMovementType.EARN.name,
                pointsDelta = totalEarnedPoints,
                reason = "Poin transaksi $transactionNumber",
                actorUserId = actorUserId,
                occurredAt = nowEpochMillis,
                expiresAt = expiresAt,
                idempotencyKey = earnKey
            )
            promoDao.insertPointLedgerIgnore(ptEntity)
        }

        // 2. Program BISI: 1 transaksi settled dengan >= 1 baris REFILL = 1 kunjungan member terdaftar.
        var bisiVisitRecorded = false
        var bisiRewardEarned = false
        if (LoyaltyCalculator.isQualifyingBisiTransaction(true, config, hasAtLeastOneRefillLine)) {
            val insertedId = promoDao.insertVisitIgnore(
                LoyaltyVisitEntity(
                    id = idGenerator(),
                    tenantId = tenantId.value,
                    customerId = customerId,
                    transactionId = transactionId,
                    visitStatus = LoyaltyVisitStatus.ACTIVE.name,
                    createdAt = nowEpochMillis,
                    reversedAt = null,
                    reversalRefundId = null
                )
            )
            bisiVisitRecorded = insertedId != -1L

            if (bisiVisitRecorded) {
                val activeVisits = promoDao.countActiveVisits(tenantId.value, customerId)
                val netEarnedRewards = promoDao.getNetEarnedRewards(tenantId.value, customerId)
                val rewardsToEarn = LoyaltyCalculator.calculateBisiRewardsToEarn(
                    requiredVisits = config.bisiRequiredVisits,
                    activeVisitsAfterInsert = activeVisits,
                    netEarnedRewardsAlready = netEarnedRewards
                )
                for (i in 0 until rewardsToEarn.toInt()) {
                    val cycleNum = (netEarnedRewards + i + 1L).toInt()
                    val rewardKey = "t17:bisi:earn:$customerId:cycle:$cycleNum:$transactionId"
                    val insertedReward = promoDao.insertRewardLedgerIgnore(
                        LoyaltyRewardLedgerEntity(
                            id = idGenerator(),
                            tenantId = tenantId.value,
                            customerId = customerId,
                            programCode = LoyaltyConfigRecord.PROGRAM_CODE_BISI,
                            rewardType = LoyaltyRewardType.EARN.name,
                            rewardDelta = 1L,
                            rewardLabelSnapshot = config.bisiRewardLabel,
                            sourceTransactionId = transactionId,
                            sourceRefundId = null,
                            cycleNumber = cycleNum,
                            reason = "Tercapai ${config.bisiRequiredVisits} kunjungan BISI (siklus $cycleNum)",
                            actorUserId = actorUserId,
                            occurredAt = nowEpochMillis,
                            idempotencyKey = rewardKey
                        )
                    )
                    if (insertedReward != -1L) {
                        bisiRewardEarned = true
                    }
                }
            }
        }

        return CheckoutLoyaltyCommitOutcome(
            promotionApplications = savedApps,
            earnedLoyaltyPoints = totalEarnedPoints,
            bisiVisitRecorded = bisiVisitRecorded,
            bisiRewardEarned = bisiRewardEarned
        )
    }

    /**
     * Dipanggil di dalam transaksi atomik `RoomRefundRepository` saat refund berhasil.
     * - Full refund: membalik kunjungan BISI (`ACTIVE -> REVERSED`) dan membalik reward BISI bila
     *   jumlah kunjungan aktif turun di bawah ambang siklus (meski reward sudah ditukar -> saldo negatif).
     * - Full & Partial refund: membalik poin loyalitas secara proporsional & idempoten.
     */
    internal suspend fun reverseLoyaltyForRefundLocked(
        tx: SaleTransactionEntity,
        refundId: String,
        refundAmountRupiah: Long,
        previousRefundedTotalRupiah: Long,
        isFullRefund: Boolean,
        actorUserId: String,
        reason: String,
        nowEpochMillis: Long
    ) {
        val customerId = tx.customerId ?: return
        val tenantId = tx.tenantId

        // 1. Pembalikan poin loyalitas proporsional (full & partial).
        val originalEarned = promoDao.getEarnedPointsForTransaction(tenantId, customerId, tx.id)
        if (originalEarned > 0L) {
            val alreadyReversed = promoDao.getReversedPointsForTransaction(tenantId, customerId, tx.id)
            val cumulativeRefunded = try {
                Math.addExact(previousRefundedTotalRupiah, refundAmountRupiah)
            } catch (_: ArithmeticException) {
                tx.grandTotal
            }
            val pointsToReverse = LoyaltyCalculator.calculatePointReversalForRefund(
                originalEarnedPoints = originalEarned,
                alreadyReversedPoints = alreadyReversed,
                transactionGrandTotalRupiah = tx.grandTotal,
                cumulativeRefundedRupiah = cumulativeRefunded,
                isFullRefund = isFullRefund
            )
            if (pointsToReverse > 0L) {
                val revKey = "t17:pt:rev:$refundId"
                promoDao.insertPointLedgerIgnore(
                    LoyaltyPointLedgerEntity(
                        id = idGenerator(),
                        tenantId = tenantId,
                        customerId = customerId,
                        transactionId = tx.id,
                        movementType = LoyaltyPointMovementType.REFUND_REVERSAL.name,
                        pointsDelta = -pointsToReverse,
                        reason = "Refund ${tx.transactionNumber}: $reason",
                        actorUserId = actorUserId,
                        occurredAt = nowEpochMillis,
                        expiresAt = null,
                        idempotencyKey = revKey
                    )
                )
            }
        }

        // 2. Pembalikan kunjungan & reward BISI HANYA pada full refund.
        if (isFullRefund) {
            val reversedCount = promoDao.reverseVisitForRefund(
                tenantId = tenantId,
                transactionId = tx.id,
                reversedAt = nowEpochMillis,
                refundId = refundId
            )
            if (reversedCount > 0) {
                val config = promoDao.getLoyaltyConfig(tenantId)?.toDomainRecord()
                    ?: LoyaltyConfigRecord.defaultFor(TenantId(tenantId), nowEpochMillis)
                val activeVisitsAfter = promoDao.countActiveVisits(tenantId, customerId)
                val netEarnedRewardsBefore = promoDao.getNetEarnedRewards(tenantId, customerId)
                val rewardsToReverse = LoyaltyCalculator.calculateBisiRewardsToReverse(
                    requiredVisits = config.bisiRequiredVisits,
                    activeVisitsAfterReversal = activeVisitsAfter,
                    netEarnedRewardsBefore = netEarnedRewardsBefore
                )
                if (rewardsToReverse > 0L) {
                    val latestEarned = promoDao.getLatestEarnedReward(tenantId, customerId)
                    for (i in 0 until rewardsToReverse.toInt()) {
                        val revKey = "t17:bisi:rev:$refundId:$i"
                        val inserted = promoDao.insertRewardLedgerIgnore(
                            LoyaltyRewardLedgerEntity(
                                id = idGenerator(),
                                tenantId = tenantId,
                                customerId = customerId,
                                programCode = LoyaltyConfigRecord.PROGRAM_CODE_BISI,
                                rewardType = LoyaltyRewardType.REFUND_REVERSAL.name,
                                rewardDelta = -1L,
                                rewardLabelSnapshot = latestEarned?.rewardLabelSnapshot ?: config.bisiRewardLabel,
                                sourceTransactionId = tx.id,
                                sourceRefundId = refundId,
                                cycleNumber = latestEarned?.cycleNumber,
                                reason = "Pembatalan reward BISI akibat refund penuh ${tx.transactionNumber}: $reason",
                                actorUserId = actorUserId,
                                occurredAt = nowEpochMillis,
                                idempotencyKey = revKey
                            )
                        )
                        if (inserted != -1L) {
                            AuditHashChain.append(
                                dao = onboardingDao,
                                tenantId = tenantId,
                                actorUserId = actorUserId,
                                action = AUDIT_BISI_REWARD_REVERSED,
                                objectType = "loyalty_reward_ledger",
                                objectId = refundId,
                                reason = reason,
                                changeSummary = "customer_id=$customerId;tx_id=${tx.id};delta=-1;active_visits=$activeVisitsAfter",
                                occurredAt = nowEpochMillis,
                                idGenerator = idGenerator
                            )
                        }
                    }
                }
            }
        }
    }

    internal suspend fun getPromotionApplicationsForTransactionLocked(
        tenantId: String,
        transactionId: String
    ): List<PromotionApplicationRecord> {
        return promoDao.getPromotionApplicationsByTransaction(tenantId, transactionId)
            .mapNotNull { it.toDomainRecord() }
    }

    private suspend fun requireLiveUserLocked(
        session: SessionContext,
        requirePermission: String?
    ): DomainResult<Unit> {
        val tenantId = session.tenantId.value
        val userId = session.userId.value
        val tenant = tenantDao.getTenantById(tenantId)
            ?: return DomainResult.Failure(ErrorCode.TENANT_MISMATCH, "Toko tidak ditemukan.")
        if (tenant.status != TenantStatus.ACTIVE) {
            return DomainResult.Failure(ErrorCode.SESSION_INVALID, "Toko sedang tidak aktif.")
        }
        val user = tenantDao.getUser(tenantId, userId)
            ?: return DomainResult.Failure(ErrorCode.SESSION_INVALID, "Sesi pengguna tidak valid.")
        if (user.isActive != 1) {
            return DomainResult.Failure(ErrorCode.SESSION_INVALID, "Pengguna sudah dinonaktifkan.")
        }
        val role = user.role
        if (requirePermission != null) {
            val allowedBySession = session.hasPermission(requirePermission)
            val allowedByRole = role == UserRole.OWNER
            if (!allowedBySession || !allowedByRole) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Hanya OWNER aktif yang berwenang melakukan tindakan ini."
                )
            }
        }
        return DomainResult.Success(Unit)
    }

    private fun PromotionRuleEntity.toDomainRecord(): PromotionRuleRecord? {
        val type = PromotionType.fromRaw(promotionType) ?: return null
        val stacking = StackingPolicy.fromRaw(stackingPolicy) ?: StackingPolicy.NON_STACKABLE
        val conditions = PromotionJsonCodec.decodeConditions(conditionsJson) ?: PromotionConditions()
        val benefit = PromotionJsonCodec.decodeBenefit(benefitJson) ?: PromotionBenefit()
        return PromotionRuleRecord(
            id = id,
            tenantId = TenantId(tenantId),
            name = name,
            promotionType = type,
            conditions = conditions,
            benefit = benefit,
            priority = priority,
            stackingPolicy = stacking,
            quota = quota,
            startsAtEpochMillis = startsAt,
            endsAtEpochMillis = endsAt,
            isActive = isActive == 1,
            createdBy = createdBy,
            createdAtEpochMillis = createdAt,
            updatedAtEpochMillis = updatedAt
        )
    }

    private fun PromotionApplicationEntity.toDomainRecord(): PromotionApplicationRecord? {
        val type = PromotionType.fromRaw(typeSnapshot) ?: return null
        return PromotionApplicationRecord(
            id = id,
            tenantId = TenantId(tenantId),
            transactionId = transactionId,
            promotionRuleId = promotionRuleId,
            promotionNameSnapshot = promotionNameSnapshot,
            typeSnapshot = type,
            conditionsSnapshotJson = conditionsSnapshot,
            benefitSnapshotJson = benefitSnapshot,
            actualDiscount = Rupiah(actualDiscount),
            rewardReference = rewardReference,
            customerId = customerId,
            createdAtEpochMillis = createdAt
        )
    }

    private fun LoyaltyConfigEntity.toDomainRecord(): LoyaltyConfigRecord =
        LoyaltyConfigRecord(
            tenantId = TenantId(tenantId),
            pointsEnabled = pointsEnabled == 1,
            earnSpendUnitRupiah = earnSpendUnitRupiah,
            pointsPerSpendUnit = pointsPerSpendUnit,
            redeemPointValueRupiah = redeemPointValueRupiah,
            rewardCatalogLabel = rewardCatalogLabel,
            rewardPointsCost = rewardPointsCost,
            pointExpiryDays = pointExpiryDays,
            bisiEnabled = bisiEnabled == 1,
            bisiRequiredVisits = bisiRequiredVisits,
            bisiRewardLabel = bisiRewardLabel,
            bisiMaxFreeRefillMl = bisiMaxFreeRefillMl,
            updatedBy = updatedBy,
            updatedAtEpochMillis = updatedAt
        )

    private fun LoyaltyPointLedgerEntity.toDomainRecord(): LoyaltyPointLedgerRecord? {
        val type = LoyaltyPointMovementType.fromRaw(movementType) ?: return null
        return LoyaltyPointLedgerRecord(
            id = id,
            tenantId = TenantId(tenantId),
            customerId = customerId,
            transactionId = transactionId,
            movementType = type,
            pointsDelta = pointsDelta,
            reason = reason,
            actorUserId = actorUserId,
            occurredAtEpochMillis = occurredAt,
            expiresAtEpochMillis = expiresAt,
            idempotencyKey = idempotencyKey
        )
    }

    private fun LoyaltyVisitEntity.toDomainRecord(): LoyaltyVisitRecord? {
        val status = LoyaltyVisitStatus.fromRaw(visitStatus) ?: return null
        return LoyaltyVisitRecord(
            id = id,
            tenantId = TenantId(tenantId),
            customerId = customerId,
            transactionId = transactionId,
            visitStatus = status,
            createdAtEpochMillis = createdAt,
            reversedAtEpochMillis = reversedAt,
            reversalRefundId = reversalRefundId
        )
    }

    private fun LoyaltyRewardLedgerEntity.toDomainRecord(): LoyaltyRewardLedgerRecord? {
        val type = LoyaltyRewardType.fromRaw(rewardType) ?: return null
        return LoyaltyRewardLedgerRecord(
            id = id,
            tenantId = TenantId(tenantId),
            customerId = customerId,
            programCode = programCode,
            rewardType = type,
            rewardDelta = rewardDelta,
            rewardLabelSnapshot = rewardLabelSnapshot,
            sourceTransactionId = sourceTransactionId,
            sourceRefundId = sourceRefundId,
            cycleNumber = cycleNumber,
            bisiMaxFreeRefillMlSnapshot = bisiMaxFreeRefillMlSnapshot,
            freeRefillMlSnapshot = freeRefillMlSnapshot,
            totalRefillMlSnapshot = totalRefillMlSnapshot,
            paidExcessMlSnapshot = paidExcessMlSnapshot,
            reason = reason,
            actorUserId = actorUserId,
            occurredAtEpochMillis = occurredAt,
            idempotencyKey = idempotencyKey
        )
    }

    companion object {
        const val AUDIT_PROMO_CREATED = "PROMOTION_RULE_CREATED"
        const val AUDIT_PROMO_UPDATED = "PROMOTION_RULE_UPDATED"
        const val AUDIT_PROMO_ACTIVATED = "PROMOTION_RULE_ACTIVATED"
        const val AUDIT_PROMO_DEACTIVATED = "PROMOTION_RULE_DEACTIVATED"
        const val AUDIT_LOYALTY_CONFIG_UPDATED = "LOYALTY_CONFIG_UPDATED"
        const val AUDIT_POINTS_ADJUSTED = "LOYALTY_POINTS_ADJUSTED"
        const val AUDIT_POINTS_REDEEMED = "LOYALTY_POINTS_REDEEMED"
        const val AUDIT_BISI_REWARD_REDEEMED = "BISI_REWARD_REDEEMED"
        const val AUDIT_BISI_REWARD_REVERSED = "BISI_REWARD_REVERSED"
    }
}
