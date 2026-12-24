package com.sumberbarokah.posparfumrefill.domain.catalog

import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.pricing.ItemPricingRecord
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import java.util.Locale

/**
 * Enum resmi product_catalog.product_type sesuai docs/03-DATABASE-SCHEMA.md 4.2.
 * Dilarang menambah tipe produk di luar 6 enum ini.
 */
enum class ProductType {
    FRAGRANCE,
    SEED,
    BOTTLE,
    PERFUME_BAG,
    ACCESSORY,
    MATERIAL;

    val supportsFragranceProfile: Boolean
        get() = this == FRAGRANCE || this == SEED

    val defaultInventoryCategory: InventoryCategory
        get() = when (this) {
            FRAGRANCE, SEED -> InventoryCategory.SEED
            BOTTLE -> InventoryCategory.BOTTLE
            PERFUME_BAG -> InventoryCategory.PERFUME_BAG
            ACCESSORY -> InventoryCategory.ACCESSORY
            MATERIAL -> InventoryCategory.ALCOHOL
        }

    val defaultUnitType: UnitType
        get() = when (this) {
            FRAGRANCE, SEED, MATERIAL -> UnitType.ML
            BOTTLE, PERFUME_BAG, ACCESSORY -> UnitType.UNIT
        }

    val expectedPriceType: PriceType
        get() = when (this) {
            FRAGRANCE, SEED -> PriceType.SEED_SELL_PER_ML
            MATERIAL -> PriceType.MATERIAL_SELL_PER_ML
            BOTTLE, PERFUME_BAG, ACCESSORY -> PriceType.UNIT_SELL
        }

    companion object {
        fun fromRaw(raw: String): ProductType? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Enum resmi inventory_item.inventory_category sesuai docs/03-DATABASE-SCHEMA.md 4.5.
 */
enum class InventoryCategory {
    SEED,
    ALCOHOL,
    DPG,
    FIXATIVE,
    METANOL,
    BOTTLE,
    PERFUME_BAG,
    ACCESSORY,
    OTHER;

    val defaultUnitType: UnitType
        get() = when (this) {
            SEED, ALCOHOL, DPG, FIXATIVE, METANOL -> UnitType.ML
            BOTTLE, PERFUME_BAG, ACCESSORY -> UnitType.UNIT
            OTHER -> UnitType.ML
        }

    val defaultIsRecipeComponent: Boolean
        get() = when (this) {
            SEED, ALCOHOL, DPG, FIXATIVE -> true
            METANOL, BOTTLE, PERFUME_BAG, ACCESSORY, OTHER -> false
        }

    val expectedPriceType: PriceType
        get() = when (this) {
            SEED -> PriceType.SEED_SELL_PER_ML
            ALCOHOL, DPG, FIXATIVE, METANOL, OTHER -> PriceType.MATERIAL_SELL_PER_ML
            BOTTLE, PERFUME_BAG, ACCESSORY -> PriceType.UNIT_SELL
        }

    companion object {
        fun fromRaw(raw: String): InventoryCategory? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

object AliasNormalizer {
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun normalize(raw: String): String =
        raw.trim().replace(WHITESPACE_REGEX, " ").lowercase(Locale.ROOT)

    fun cleanDisplayText(raw: String): String =
        raw.trim().replace(WHITESPACE_REGEX, " ")
}

object NotesComposer {
    fun resolveOverallNotes(
        explicitOverallNotes: String?,
        topNotes: String?,
        middleNotes: String?,
        baseNotes: String?
    ): String? {
        val explicit = explicitOverallNotes?.trim()?.takeIf { it.isNotEmpty() }
        if (explicit != null) return explicit

        val parts = listOfNotNull(
            topNotes?.trim()?.takeIf { it.isNotEmpty() },
            middleNotes?.trim()?.takeIf { it.isNotEmpty() },
            baseNotes?.trim()?.takeIf { it.isNotEmpty() }
        )
        return parts.takeIf { it.isNotEmpty() }?.joinToString(separator = ", ")
    }
}

data class ProductCatalogRecord(
    val id: ProductId,
    val tenantId: TenantId,
    val productType: ProductType,
    val productName: String,
    val brand: String?,
    val isActive: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

data class LocalFragranceProfileRecord(
    val id: String,
    val tenantId: TenantId,
    val productId: ProductId,
    val centralCatalogItemId: String? = null,
    val localDisplayName: String?,
    val localAlias: String?,
    val releaseYear: Int?,
    val gender: String?,
    val fragranceFamily: String?,
    val topNotes: String?,
    val middleNotes: String?,
    val baseNotes: String?,
    val overallNotes: String?,
    val seasonRecommendation: String?,
    val timeOfDayRecommendation: String?,
    val isActive: Boolean
)

data class ProductAliasRecord(
    val id: String,
    val tenantId: TenantId,
    val productId: ProductId,
    val aliasText: String,
    val normalizedAlias: String,
    val createdAtEpochMillis: Long
)

data class InventoryItemRecord(
    val id: InventoryItemId,
    val tenantId: TenantId,
    val productId: ProductId?,
    val itemName: String,
    val inventoryCategory: InventoryCategory,
    val unitType: UnitType,
    val isRecipeComponent: Boolean,
    val isActive: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

/**
 * Item hasil pencarian terdeduplikasi per product_catalog.id (alias tidak pernah menjadi duplikat).
 * Tidak pernah memuat harga modal (VIEW_COST_PRICE).
 */
data class CatalogSearchItem(
    val productId: ProductId,
    val productType: ProductType,
    val productName: String,
    val brand: String?,
    val localDisplayName: String?,
    val fragranceFamily: String?,
    val topNotes: String?,
    val middleNotes: String?,
    val baseNotes: String?,
    val overallNotes: String?,
    val aliases: List<String>,
    val isActive: Boolean,
    val linkedInventoryItemId: InventoryItemId?,
    val linkedInventoryCategory: InventoryCategory?,
    val unitType: UnitType,
    val activeSellPrice: Rupiah?,
    val activePriceType: PriceType?,
    val gender: String? = null,
    val seasonRecommendation: String? = null,
    val timeOfDayRecommendation: String? = null
) {
    val displayTitle: String
        get() = localDisplayName?.takeIf { it.isNotBlank() } ?: productName
}

data class CatalogItemDetail(
    val product: ProductCatalogRecord,
    val fragranceProfile: LocalFragranceProfileRecord?,
    val aliases: List<ProductAliasRecord>,
    val linkedInventoryItem: InventoryItemRecord?,
    val activePricing: ItemPricingRecord?,
    val pricingHistory: List<ItemPricingRecord> = emptyList(),
    val isUsedInTransactions: Boolean = false
)

data class CatalogSearchFilter(
    val query: String = "",
    val productTypes: Set<ProductType> = emptySet(),
    val includeInactive: Boolean = false,
    val limit: Int = 50,
    val offset: Int = 0
)

enum class CatalogSortOption {
    DEFAULT,
    NAME_ASC,
    NAME_DESC,
    PRICE_ASC,
    PRICE_DESC
}

data class LocalFragranceProfileInput(
    val localDisplayName: String? = null,
    val localAlias: String? = null,
    val releaseYear: Int? = null,
    val gender: String? = null,
    val fragranceFamily: String? = null,
    val topNotes: String? = null,
    val middleNotes: String? = null,
    val baseNotes: String? = null,
    val overallNotes: String? = null,
    val seasonRecommendation: String? = null,
    val timeOfDayRecommendation: String? = null
)

data class CreateLocalCatalogItemInput(
    val productType: ProductType,
    val productName: String,
    val brand: String? = null,
    val inventoryCategory: InventoryCategory = productType.defaultInventoryCategory,
    val inventoryItemName: String? = null,
    val unitType: UnitType = inventoryCategory.defaultUnitType,
    val isRecipeComponent: Boolean = inventoryCategory.defaultIsRecipeComponent,
    val fragranceProfile: LocalFragranceProfileInput? = null,
    val aliases: List<String> = emptyList(),
    val initialSellPriceIdr: Long? = null,
    val initialPriceType: PriceType? = null
)

data class UpdateLocalCatalogItemInput(
    val productId: ProductId,
    val productName: String,
    val brand: String? = null,
    val fragranceProfile: LocalFragranceProfileInput? = null
)

object FixedMaterialItems {
    const val DPG_NAME = "DPG"
    const val FIXATIVE_NAME = "Fixative"
}

data class EnsureFixedMaterialsResult(
    val createdCount: Int,
    val items: List<InventoryItemRecord>
)
