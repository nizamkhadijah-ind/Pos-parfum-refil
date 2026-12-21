package com.sumberbarokah.posparfumrefill.domain.discount

import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId

/**
 * Jenis diskon dasar sesuai docs/03-DATABASE-SCHEMA.md 8.1 (CHECK FIXED / PERCENTAGE).
 */
enum class DiscountType {
    FIXED,
    PERCENTAGE;

    companion object {
        fun fromRaw(raw: String): DiscountType? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Cakupan item sasaran policy diskon pada conditions_json.
 */
enum class DiscountTargetScope {
    ALL_SUPPORTED_ITEMS,
    SELECTED_PRODUCTS;

    companion object {
        fun fromRaw(raw: String): DiscountTargetScope? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Ketentuan policy diskon yang disimpan pada kolom discount_policy.conditions_json.
 * Tidak menambahkan syarat bisnis di luar yang ditetapkan OWNER.
 */
data class DiscountConditions(
    val scope: DiscountTargetScope,
    val targetProductIds: Set<ProductId> = emptySet(),
    val minEligibleSubtotal: Rupiah? = null
) {
    fun matchesProduct(productId: ProductId): Boolean = when (scope) {
        DiscountTargetScope.ALL_SUPPORTED_ITEMS -> true
        DiscountTargetScope.SELECTED_PRODUCTS -> productId in targetProductIds
    }
}

/**
 * Representasi domain tabel discount_policy.
 */
data class DiscountPolicyRecord(
    val id: String,
    val tenantId: TenantId,
    val name: String,
    val discountType: DiscountType,
    val value: Long,
    val conditions: DiscountConditions,
    val conditionsJson: String,
    val startsAtEpochMillis: Long,
    val endsAtEpochMillis: Long?,
    val isActive: Boolean,
    val createdBy: UserId,
    val createdAtEpochMillis: Long
)

data class CreateDiscountPolicyInput(
    val name: String,
    val discountType: DiscountType,
    val value: Long,
    val scope: DiscountTargetScope,
    val targetProductIds: Set<ProductId>,
    val minEligibleSubtotal: Long? = null,
    val startsAtEpochMillis: Long,
    val endsAtEpochMillis: Long? = null
)

data class UpdateDiscountPolicyInput(
    val policyId: String,
    val name: String,
    val discountType: DiscountType,
    val value: Long,
    val scope: DiscountTargetScope,
    val targetProductIds: Set<ProductId>,
    val minEligibleSubtotal: Long? = null,
    val startsAtEpochMillis: Long,
    val endsAtEpochMillis: Long? = null,
    val isActive: Boolean
)

/**
 * Input minimal satu baris keranjang untuk evaluasi kelayakan & alokasi diskon.
 * Urutan [lineOrder] menjadi pemecah seri Largest Remainder sesuai PRD.
 */
data class DiscountCartLineInput(
    val cartLineId: String,
    val productId: ProductId,
    val lineOrder: Int,
    val lineSubtotal: Rupiah
)

/**
 * Hasil alokasi diskon per baris item sasaran menggunakan metode Largest Remainder.
 */
data class DiscountLineAllocation(
    val cartLineId: String,
    val productId: ProductId,
    val lineOrder: Int,
    val lineSubtotal: Rupiah,
    val allocatedDiscount: Rupiah,
    val isTargetLine: Boolean
) {
    val netSubtotal: Rupiah
        get() = lineSubtotal - allocatedDiscount
}

/**
 * Hasil evaluasi satu policy eligible terhadap keranjang aktif.
 */
data class ApplicableDiscountEvaluation(
    val policy: DiscountPolicyRecord,
    val eligibleLineIds: Set<String>,
    val eligibleSubtotal: Rupiah,
    val actualDiscount: Rupiah,
    val totalCartSubtotal: Rupiah,
    val grandTotalAfterDiscount: Rupiah,
    val lineAllocations: List<DiscountLineAllocation>
) {
    val conditionsSnapshotJson: String
        get() = DiscountConditionsCodec.encodeSnapshot(
            conditions = policy.conditions,
            appliedCartLineIds = eligibleLineIds,
            eligibleSubtotal = eligibleSubtotal,
            lineAllocations = lineAllocations
        )
}

/**
 * Representasi immutable snapshot diskon yang tersimpan di tabel discount_application.
 */
data class DiscountApplicationRecord(
    val id: String,
    val tenantId: TenantId,
    val transactionId: String,
    val discountPolicyId: String?,
    val policyNameSnapshot: String,
    val discountTypeSnapshot: DiscountType,
    val valueSnapshot: Long,
    val conditionsSnapshotJson: String?,
    val actualDiscount: Rupiah,
    val createdAtEpochMillis: Long
)

/**
 * Ringkasan aman untuk tampilan pemilihan policy oleh KASIR pada keranjang/checkout.
 * Tidak menyediakan input nominal/persen bebas.
 */
data class EligibleDiscountOptionUi(
    val policyId: String,
    val policyName: String,
    val discountType: DiscountType,
    val value: Long,
    val scope: DiscountTargetScope,
    val targetProductCount: Int,
    val minEligibleSubtotal: Rupiah?,
    val eligibleSubtotal: Rupiah,
    val calculatedDiscount: Rupiah,
    val grandTotalAfterDiscount: Rupiah
) {
    companion object {
        fun fromEvaluation(eval: ApplicableDiscountEvaluation): EligibleDiscountOptionUi =
            EligibleDiscountOptionUi(
                policyId = eval.policy.id,
                policyName = eval.policy.name,
                discountType = eval.policy.discountType,
                value = eval.policy.value,
                scope = eval.policy.conditions.scope,
                targetProductCount = eval.policy.conditions.targetProductIds.size,
                minEligibleSubtotal = eval.policy.conditions.minEligibleSubtotal,
                eligibleSubtotal = eval.eligibleSubtotal,
                calculatedDiscount = eval.actualDiscount,
                grandTotalAfterDiscount = eval.grandTotalAfterDiscount
            )
    }
}
