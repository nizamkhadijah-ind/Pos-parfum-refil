package com.sumberbarokah.posparfumrefill.domain.discount

import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import org.json.JSONArray
import org.json.JSONObject

/**
 * Codec JSON deterministik untuk discount_policy.conditions_json dan
 * discount_application.conditions_snapshot menggunakan org.json bawaan Android
 * (tanpa dependency tambahan).
 */
object DiscountConditionsCodec {

    private const val KEY_SCOPE = "scope"
    private const val KEY_TARGET_PRODUCT_IDS = "target_product_ids"
    private const val KEY_APPLIED_CART_LINE_IDS = "applied_cart_line_ids"
    private const val KEY_ELIGIBLE_SUBTOTAL = "eligible_subtotal"
    private const val KEY_LINE_ALLOCATIONS = "line_allocations"
    private const val KEY_CART_LINE_ID = "cart_line_id"
    private const val KEY_PRODUCT_ID = "product_id"
    private const val KEY_LINE_SUBTOTAL = "line_subtotal"
    private const val KEY_ALLOCATED_DISCOUNT = "allocated_discount"

    fun encodeConditions(conditions: DiscountConditions): String {
        val json = JSONObject()
        json.put(KEY_SCOPE, conditions.scope.name)
        val targets = JSONArray()
        conditions.targetProductIds.map { it.value }.sorted().forEach { targets.put(it) }
        json.put(KEY_TARGET_PRODUCT_IDS, targets)
        return json.toString()
    }

    fun decodeConditions(rawJson: String): DomainResult<DiscountConditions> = try {
        val json = JSONObject(rawJson)
        val scopeRaw = json.optString(KEY_SCOPE, "")
        val scope = DiscountTargetScope.fromRaw(scopeRaw)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Cakupan sasaran policy diskon tidak valid."
            )

        val targetIds = mutableSetOf<ProductId>()
        val targetArray = json.optJSONArray(KEY_TARGET_PRODUCT_IDS)
        if (targetArray != null) {
            for (i in 0 until targetArray.length()) {
                val id = targetArray.optString(i, "").trim()
                if (id.isNotEmpty()) {
                    targetIds += ProductId(id)
                }
            }
        }
        if (scope == DiscountTargetScope.SELECTED_PRODUCTS && targetIds.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Policy dengan sasaran terpilih wajib memiliki minimal satu item sasaran."
            )
        }
        DomainResult.Success(
            DiscountConditions(
                scope = scope,
                targetProductIds = targetIds
            )
        )
    } catch (_: Exception) {
        DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Format ketentuan policy diskon tidak valid."
        )
    }

    fun encodeSnapshot(
        conditions: DiscountConditions,
        appliedCartLineIds: Set<String>,
        eligibleSubtotal: Rupiah,
        lineAllocations: List<DiscountLineAllocation>
    ): String {
        val json = JSONObject(encodeConditions(conditions))
        val lineIds = JSONArray()
        appliedCartLineIds.sorted().forEach { lineIds.put(it) }
        json.put(KEY_APPLIED_CART_LINE_IDS, lineIds)
        json.put(KEY_ELIGIBLE_SUBTOTAL, eligibleSubtotal.amount)

        val allocArray = JSONArray()
        lineAllocations.forEach { alloc ->
            val obj = JSONObject()
            obj.put(KEY_CART_LINE_ID, alloc.cartLineId)
            obj.put(KEY_PRODUCT_ID, alloc.productId.value)
            obj.put(KEY_LINE_SUBTOTAL, alloc.lineSubtotal.amount)
            obj.put(KEY_ALLOCATED_DISCOUNT, alloc.allocatedDiscount.amount)
            allocArray.put(obj)
        }
        json.put(KEY_LINE_ALLOCATIONS, allocArray)
        return json.toString()
    }
}
