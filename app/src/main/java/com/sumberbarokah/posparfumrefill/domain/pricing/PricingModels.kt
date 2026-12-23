package com.sumberbarokah.posparfumrefill.domain.pricing

import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId

/**
 * Enum resmi item_pricing.price_type sesuai trigger SQLite & docs/03-DATABASE-SCHEMA.md 4.6.
 */
enum class PriceType {
    SEED_SELL_PER_ML,
    MATERIAL_SELL_PER_ML,
    UNIT_SELL;

    companion object {
        fun fromRaw(raw: String): PriceType? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Harga jual toko (item_pricing).
 * Tidak pernah menyimpan harga modal pembelian (purchase cost).
 * sellPrice = 0 pada MATERIAL_SELL_PER_ML berarti gratis untuk pelanggan.
 */
data class ItemPricingRecord(
    val id: String,
    val tenantId: TenantId,
    val productId: ProductId?,
    val inventoryItemId: InventoryItemId?,
    val priceType: PriceType,
    val sellPrice: Rupiah,
    val effectiveFromEpochMillis: Long,
    val effectiveUntilEpochMillis: Long?,
    val isActive: Boolean,
    val createdAtEpochMillis: Long
) {
    val isFreeForCustomer: Boolean
        get() = sellPrice == Rupiah.ZERO
}

data class SetItemSellPriceInput(
    val productId: ProductId? = null,
    val inventoryItemId: InventoryItemId? = null,
    val priceType: PriceType,
    val sellPriceIdr: Long
)
