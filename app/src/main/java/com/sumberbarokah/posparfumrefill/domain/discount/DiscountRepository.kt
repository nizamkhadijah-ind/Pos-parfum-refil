package com.sumberbarokah.posparfumrefill.domain.discount

import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult

/**
 * Kontrak repositori diskon dasar T08 (discount_policy & snapshot discount_application).
 * Terisolasi penuh per tenantId.
 */
interface DiscountRepository {

    suspend fun getAllPolicies(tenantId: TenantId): DomainResult<List<DiscountPolicyRecord>>

    suspend fun getActivePolicies(tenantId: TenantId): DomainResult<List<DiscountPolicyRecord>>

    suspend fun getPolicyById(tenantId: TenantId, policyId: String): DomainResult<DiscountPolicyRecord?>

    suspend fun createPolicyAtomic(
        tenantId: TenantId,
        actorUserId: UserId,
        input: CreateDiscountPolicyInput,
        conditionsJson: String,
        nowEpochMillis: Long,
        newPolicyId: String
    ): DomainResult<DiscountPolicyRecord>

    suspend fun updatePolicyAtomic(
        tenantId: TenantId,
        actorUserId: UserId,
        input: UpdateDiscountPolicyInput,
        conditionsJson: String,
        nowEpochMillis: Long
    ): DomainResult<DiscountPolicyRecord>

    suspend fun deactivatePolicyAtomic(
        tenantId: TenantId,
        actorUserId: UserId,
        policyId: String,
        nowEpochMillis: Long
    ): DomainResult<DiscountPolicyRecord>

    suspend fun recordDiscountApplication(
        tenantId: TenantId,
        transactionId: String,
        evaluation: ApplicableDiscountEvaluation,
        nowEpochMillis: Long,
        newApplicationId: String
    ): DomainResult<DiscountApplicationRecord>

    suspend fun getApplicationsByTransaction(
        tenantId: TenantId,
        transactionId: String
    ): DomainResult<List<DiscountApplicationRecord>>
}
