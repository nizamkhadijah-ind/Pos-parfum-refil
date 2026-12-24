package com.sumberbarokah.posparfumrefill.domain.promotion

import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import org.json.JSONArray
import org.json.JSONObject

enum class PromotionType(val displayLabel: String) {
    FIXED_DISCOUNT("Diskon Nominal"),
    PERCENTAGE_DISCOUNT("Diskon Persen"),
    PRODUCT_DISCOUNT("Diskon Produk/Aroma"),
    FREE_REFILL("Gratis Refill/Parfum"),
    BONUS_FRAGRANCE("Bonus Aroma/Parfum"),
    MIN_PURCHASE_GIFT("Hadiah Min. Belanja"),
    BUNDLING("Bundling"),
    LOYALTY_REWARD("Reward Loyalitas");

    companion object {
        fun fromRaw(raw: String): PromotionType? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class StackingPolicy(val displayLabel: String) {
    NON_STACKABLE("Tidak Digabung (Terbaik)"),
    STACKABLE("Dapat Digabung");

    companion object {
        fun fromRaw(raw: String): StackingPolicy? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Syarat aktivasi promosi (disimpan sebagai JSON di `promotion_rule.conditions_json`).
 * Seluruh nilai moneter/kuantitas menggunakan tipe integer (`Long`/`Int`).
 */
data class PromotionConditions(
    val minSubtotalRupiah: Long = 0L,
    val minTotalQty: Int = 0,
    val minRefillMl: Int = 0,
    val targetProductIds: List<String> = emptyList(),
    val bundleProductIds: List<String> = emptyList(),
    val registeredCustomerOnly: Boolean = false,
    val maxUsagePerCustomer: Int? = null
)

/**
 * Manfaat promosi (disimpan sebagai JSON di `promotion_rule.benefit_json`).
 * Tidak menggunakan Float/Double; persentase disimpan sebagai bilangan bulat 0..100.
 */
data class PromotionBenefit(
    val fixedAmountRupiah: Long = 0L,
    val percentagePoints: Int = 0,
    val maxDiscountRupiah: Long? = null,
    val bonusLabel: String? = null,
    val bonusProductId: String? = null,
    val bonusQuantityMl: Int = 0,
    val bonusQuantityUnits: Int = 0,
    val giftValueEstimateRupiah: Long = 0L,
    val rewardPointsBonus: Long = 0L
)

data class PromotionRuleRecord(
    val id: String,
    val tenantId: TenantId,
    val name: String,
    val promotionType: PromotionType,
    val conditions: PromotionConditions,
    val benefit: PromotionBenefit,
    val priority: Int,
    val stackingPolicy: StackingPolicy,
    val quota: Int?,
    val startsAtEpochMillis: Long,
    val endsAtEpochMillis: Long?,
    val isActive: Boolean,
    val createdBy: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

data class PromotionApplicationRecord(
    val id: String,
    val tenantId: TenantId,
    val transactionId: String,
    val promotionRuleId: String?,
    val promotionNameSnapshot: String,
    val typeSnapshot: PromotionType,
    val conditionsSnapshotJson: String,
    val benefitSnapshotJson: String,
    val actualDiscount: Rupiah,
    val rewardReference: String?,
    val customerId: String?,
    val createdAtEpochMillis: Long
)

data class PromotionCartLineInput(
    val cartLineId: String,
    val productId: String,
    val itemType: SaleItemType,
    val quantity: Int,
    val lineOrder: Int,
    val lineSubtotalRupiah: Long,
    val actualFillMl: Int? = null
)

data class GrantedBonusItemSpec(
    val productId: String,
    val quantityMl: Int,
    val quantityUnits: Int,
    val label: String? = null
)

data class AppliedPromotionEvaluation(
    val rule: PromotionRuleRecord,
    val actualDiscountRupiah: Long,
    val benefitScoreRupiah: Long,
    val conditionsSnapshotJson: String,
    val benefitSnapshotJson: String,
    val rewardReference: String?,
    val lineAllocations: Map<String, Long>,
    val grantedBonusItem: GrantedBonusItemSpec? = null,
    val rewardPointsBonus: Long = 0L
)

data class PromotionSelectionResult(
    val useSelectedT08Discount: Boolean,
    val appliedPromotions: List<AppliedPromotionEvaluation>,
    val totalDiscountRupiah: Long,
    val lineAllocations: Map<String, Long>,
    val grantedBonusItems: List<GrantedBonusItemSpec> = emptyList(),
    val totalBonusPoints: Long = 0L
)

data class SavePromotionRuleInput(
    val id: String? = null,
    val name: String,
    val promotionType: PromotionType,
    val conditions: PromotionConditions,
    val benefit: PromotionBenefit,
    val priority: Int = 0,
    val stackingPolicy: StackingPolicy = StackingPolicy.NON_STACKABLE,
    val quota: Int? = null,
    val startsAtEpochMillis: Long,
    val endsAtEpochMillis: Long? = null,
    val isActive: Boolean = true
)

object PromotionJsonCodec {

    fun encodeConditions(conditions: PromotionConditions): String {
        val json = JSONObject()
        json.put("minSubtotalRupiah", conditions.minSubtotalRupiah.coerceAtLeast(0L))
        json.put("minTotalQty", conditions.minTotalQty.coerceAtLeast(0))
        json.put("minRefillMl", conditions.minRefillMl.coerceAtLeast(0))
        json.put("targetProductIds", JSONArray(conditions.targetProductIds.distinct()))
        json.put("bundleProductIds", JSONArray(conditions.bundleProductIds.distinct()))
        json.put("registeredCustomerOnly", conditions.registeredCustomerOnly)
        if (conditions.maxUsagePerCustomer != null) {
            json.put("maxUsagePerCustomer", conditions.maxUsagePerCustomer)
        } else {
            json.put("maxUsagePerCustomer", JSONObject.NULL)
        }
        return json.toString()
    }

    fun decodeConditions(raw: String): PromotionConditions? {
        return try {
            val json = JSONObject(raw)
            val targets = readStringList(json.optJSONArray("targetProductIds"))
            val bundles = readStringList(json.optJSONArray("bundleProductIds"))
            val maxPerCustomer = if (json.has("maxUsagePerCustomer") && !json.isNull("maxUsagePerCustomer")) {
                json.getInt("maxUsagePerCustomer")
            } else {
                null
            }
            PromotionConditions(
                minSubtotalRupiah = json.optLong("minSubtotalRupiah", 0L),
                minTotalQty = json.optInt("minTotalQty", 0),
                minRefillMl = json.optInt("minRefillMl", 0),
                targetProductIds = targets,
                bundleProductIds = bundles,
                registeredCustomerOnly = json.optBoolean("registeredCustomerOnly", false),
                maxUsagePerCustomer = maxPerCustomer
            )
        } catch (_: Exception) {
            null
        }
    }

    fun encodeBenefit(benefit: PromotionBenefit): String {
        val json = JSONObject()
        json.put("fixedAmountRupiah", benefit.fixedAmountRupiah.coerceAtLeast(0L))
        json.put("percentagePoints", benefit.percentagePoints.coerceIn(0, 100))
        if (benefit.maxDiscountRupiah != null) {
            json.put("maxDiscountRupiah", benefit.maxDiscountRupiah)
        } else {
            json.put("maxDiscountRupiah", JSONObject.NULL)
        }
        if (benefit.bonusLabel.isNullOrBlank()) {
            json.put("bonusLabel", JSONObject.NULL)
        } else {
            json.put("bonusLabel", benefit.bonusLabel.trim())
        }
        if (benefit.bonusProductId.isNullOrBlank()) {
            json.put("bonusProductId", JSONObject.NULL)
        } else {
            json.put("bonusProductId", benefit.bonusProductId.trim())
        }
        json.put("bonusQuantityMl", benefit.bonusQuantityMl.coerceAtLeast(0))
        json.put("bonusQuantityUnits", benefit.bonusQuantityUnits.coerceAtLeast(0))
        json.put("giftValueEstimateRupiah", benefit.giftValueEstimateRupiah.coerceAtLeast(0L))
        json.put("rewardPointsBonus", benefit.rewardPointsBonus.coerceAtLeast(0L))
        return json.toString()
    }

    fun decodeBenefit(raw: String): PromotionBenefit? {
        return try {
            val json = JSONObject(raw)
            val maxDiscount = if (json.has("maxDiscountRupiah") && !json.isNull("maxDiscountRupiah")) {
                json.getLong("maxDiscountRupiah")
            } else {
                null
            }
            val bonusLabel = if (json.has("bonusLabel") && !json.isNull("bonusLabel")) {
                json.getString("bonusLabel").trim().ifEmpty { null }
            } else {
                null
            }
            val bonusProductId = if (json.has("bonusProductId") && !json.isNull("bonusProductId")) {
                json.getString("bonusProductId").trim().ifEmpty { null }
            } else {
                null
            }
            PromotionBenefit(
                fixedAmountRupiah = json.optLong("fixedAmountRupiah", 0L),
                percentagePoints = json.optInt("percentagePoints", 0),
                maxDiscountRupiah = maxDiscount,
                bonusLabel = bonusLabel,
                bonusProductId = bonusProductId,
                bonusQuantityMl = json.optInt("bonusQuantityMl", 0),
                bonusQuantityUnits = json.optInt("bonusQuantityUnits", 0),
                giftValueEstimateRupiah = json.optLong("giftValueEstimateRupiah", 0L),
                rewardPointsBonus = json.optLong("rewardPointsBonus", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun readStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val list = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val value = array.optString(i, "").trim()
            if (value.isNotEmpty()) {
                list += value
            }
        }
        return list.distinct()
    }
}
