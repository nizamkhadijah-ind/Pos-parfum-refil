package com.sumberbarokah.posparfumrefill.domain.discount

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.catalog.T05AccessPolicy
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.util.UUID

private const val PERMISSION_MANAGE_DISCOUNTS = "MANAGE_DISCOUNTS"

private fun requireOwnerDiscountAccess(session: SessionContext): DomainResult<Unit> {
    val access = T05AccessPolicy.requireOwnerConfigAccess(session, PERMISSION_MANAGE_DISCOUNTS)
    if (access is DomainResult.Failure) return access
    if (session.role != UserRole.OWNER) {
        return DomainResult.Failure(
            code = ErrorCode.PERMISSION_DENIED,
            safeMessage = "Hanya Pemilik Toko (OWNER) yang dapat mengelola policy diskon."
        )
    }
    return DomainResult.Success(Unit)
}

/**
 * Mengambil seluruh daftar policy diskon milik tenant aktif (khusus OWNER).
 */
class ListDiscountPoliciesUseCase(
    private val repository: DiscountRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<List<DiscountPolicyRecord>> {
        val access = requireOwnerDiscountAccess(session)
        if (access is DomainResult.Failure) return access
        return repository.getAllPolicies(session.tenantId)
    }
}

/**
 * Membuat policy diskon dasar baru (khusus OWNER + MANAGE_DISCOUNTS).
 */
class CreateDiscountPolicyUseCase(
    private val repository: DiscountRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(
        session: SessionContext,
        input: CreateDiscountPolicyInput
    ): DomainResult<DiscountPolicyRecord> {
        val access = requireOwnerDiscountAccess(session)
        if (access is DomainResult.Failure) return access

        val validation = DiscountCalculator.validatePolicyDefinition(
            name = input.name,
            discountType = input.discountType,
            value = input.value,
            scope = input.scope,
            targetProductIds = input.targetProductIds,
            minEligibleSubtotal = input.minEligibleSubtotal,
            startsAtEpochMillis = input.startsAtEpochMillis,
            endsAtEpochMillis = input.endsAtEpochMillis
        )
        if (validation is DomainResult.Failure) return validation

        val conditions = DiscountConditions(
            scope = input.scope,
            targetProductIds = if (input.scope == DiscountTargetScope.ALL_SUPPORTED_ITEMS) {
                emptySet()
            } else {
                input.targetProductIds
            },
            minEligibleSubtotal = input.minEligibleSubtotal?.takeIf { it > 0L }?.let { Rupiah(it) }
        )
        val conditionsJson = DiscountConditionsCodec.encodeConditions(conditions)
        return repository.createPolicyAtomic(
            tenantId = session.tenantId,
            actorUserId = session.userId,
            input = input.copy(name = input.name.trim()),
            conditionsJson = conditionsJson,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            newPolicyId = idGenerator()
        )
    }
}

/**
 * Memperbarui policy diskon dasar (khusus OWNER + MANAGE_DISCOUNTS).
 * Tidak pernah mengubah histori snapshot di tabel discount_application.
 */
class UpdateDiscountPolicyUseCase(
    private val repository: DiscountRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(
        session: SessionContext,
        input: UpdateDiscountPolicyInput
    ): DomainResult<DiscountPolicyRecord> {
        val access = requireOwnerDiscountAccess(session)
        if (access is DomainResult.Failure) return access

        val validation = DiscountCalculator.validatePolicyDefinition(
            name = input.name,
            discountType = input.discountType,
            value = input.value,
            scope = input.scope,
            targetProductIds = input.targetProductIds,
            minEligibleSubtotal = input.minEligibleSubtotal,
            startsAtEpochMillis = input.startsAtEpochMillis,
            endsAtEpochMillis = input.endsAtEpochMillis
        )
        if (validation is DomainResult.Failure) return validation

        val conditions = DiscountConditions(
            scope = input.scope,
            targetProductIds = if (input.scope == DiscountTargetScope.ALL_SUPPORTED_ITEMS) {
                emptySet()
            } else {
                input.targetProductIds
            },
            minEligibleSubtotal = input.minEligibleSubtotal?.takeIf { it > 0L }?.let { Rupiah(it) }
        )
        val conditionsJson = DiscountConditionsCodec.encodeConditions(conditions)
        return repository.updatePolicyAtomic(
            tenantId = session.tenantId,
            actorUserId = session.userId,
            input = input.copy(name = input.name.trim()),
            conditionsJson = conditionsJson,
            nowEpochMillis = clockProvider.nowEpochMillis()
        )
    }
}

/**
 * Menonaktifkan policy diskon tanpa menghapus histori transaksi lama (khusus OWNER).
 */
class DeactivateDiscountPolicyUseCase(
    private val repository: DiscountRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(
        session: SessionContext,
        policyId: String
    ): DomainResult<DiscountPolicyRecord> {
        val access = requireOwnerDiscountAccess(session)
        if (access is DomainResult.Failure) return access
        val cleanId = policyId.trim()
        if (cleanId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID policy diskon wajib diisi."
            )
        }
        return repository.deactivatePolicyAtomic(
            tenantId = session.tenantId,
            actorUserId = session.userId,
            policyId = cleanId,
            nowEpochMillis = clockProvider.nowEpochMillis()
        )
    }
}

/**
 * Evaluasi kelayakan policy, pencegahan stacking, validasi ulang saat checkout,
 * dan pencatatan snapshot immutable discount_application.
 */
class CalculateApplicableDiscountUseCase(
    private val repository: DiscountRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    /**
     * Mengembalikan HANYA policy aktif yang memenuhi tenant, periode, syarat minimum,
     * dan kecocokan item sasaran pada keranjang saat ini.
     */
    suspend fun listEligiblePolicies(
        session: SessionContext,
        cartLines: List<DiscountCartLineInput>,
        atEpochMillis: Long = clockProvider.nowEpochMillis()
    ): DomainResult<List<ApplicableDiscountEvaluation>> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        if (cartLines.isEmpty()) {
            return DomainResult.Success(emptyList())
        }

        val activePolicies = when (val res = repository.getActivePolicies(session.tenantId)) {
            is DomainResult.Success -> res.data
            is DomainResult.Failure -> return res
        }

        val eligible = activePolicies.mapNotNull { policy ->
            when (
                val eval = DiscountCalculator.evaluatePolicy(
                    policy = policy,
                    expectedTenantId = session.tenantId,
                    cartLines = cartLines,
                    nowEpochMillis = atEpochMillis
                )
            ) {
                is DomainResult.Success -> eval.data
                is DomainResult.Failure -> null
            }
        }.sortedWith(
            compareByDescending<ApplicableDiscountEvaluation> { it.actualDiscount.amount }
                .thenBy { it.policy.name.lowercase() }
                .thenBy { it.policy.id }
        )

        return DomainResult.Success(eligible)
    }

    /**
     * Validasi ulang pilihan KASIR tepat sebelum checkout:
     * - Menolak stacking (> 1 policy).
     * - Membaca ulang policy terbaru dari database (bukan mengandalkan cache UI).
     * - Mengevaluasi ulang status aktif, tenant, periode, minimum subtotal, dan sasaran item.
     */
    suspend fun validateAndCalculateSelectedDiscount(
        session: SessionContext,
        selectedPolicyIds: List<String>,
        cartLines: List<DiscountCartLineInput>,
        atEpochMillis: Long = clockProvider.nowEpochMillis()
    ): DomainResult<ApplicableDiscountEvaluation?> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        val singlePolicyId = when (val stacking = DiscountCalculator.rejectStackingIfNeeded(selectedPolicyIds)) {
            is DomainResult.Success -> stacking.data
            is DomainResult.Failure -> return stacking
        } ?: return DomainResult.Success(null)

        val freshPolicy = when (val policyRes = repository.getPolicyById(session.tenantId, singlePolicyId)) {
            is DomainResult.Success -> policyRes.data
            is DomainResult.Failure -> return policyRes
        } ?: return DomainResult.Failure(
            code = ErrorCode.ITEM_INACTIVE,
            safeMessage = "Policy diskon yang dipilih sudah tidak tersedia pada toko aktif."
        )

        return DiscountCalculator.evaluatePolicy(
            policy = freshPolicy,
            expectedTenantId = session.tenantId,
            cartLines = cartLines,
            nowEpochMillis = atEpochMillis
        )
    }

    /**
     * Menyimpan snapshot immutable penerapan diskon untuk transaksi tertentu.
     */
    suspend fun recordAppliedDiscountSnapshot(
        session: SessionContext,
        transactionId: String,
        evaluation: ApplicableDiscountEvaluation,
        atEpochMillis: Long = clockProvider.nowEpochMillis()
    ): DomainResult<DiscountApplicationRecord> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        if (transactionId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID transaksi wajib diisi untuk menyimpan snapshot diskon."
            )
        }
        if (evaluation.policy.tenantId != session.tenantId) {
            return DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Snapshot diskon tidak sesuai dengan toko aktif."
            )
        }

        return repository.recordDiscountApplication(
            tenantId = session.tenantId,
            transactionId = transactionId.trim(),
            evaluation = evaluation,
            nowEpochMillis = atEpochMillis,
            newApplicationId = idGenerator()
        )
    }
}
