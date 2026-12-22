package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * docs/03-DATABASE-SCHEMA.md 4.2 — product_catalog.
 */
@Entity(
    tableName = "product_catalog",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "product_type", "is_active"])
    ]
)
data class ProductCatalogEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "product_type") val productType: String,
    @ColumnInfo(name = "product_name") val productName: String,
    @ColumnInfo(name = "brand") val brand: String?,
    @ColumnInfo(name = "is_active") val isActive: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 4.3 — local_fragrance_profile.
 * central_catalog_item_id nullable tanpa FK karena central_catalog_item adalah MVP Lanjutan.
 */
@Entity(
    tableName = "local_fragrance_profile",
    foreignKeys = [
        ForeignKey(
            entity = ProductCatalogEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "product_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "product_id"], unique = true),
        Index(value = ["tenant_id", "central_catalog_item_id"], unique = true)
    ]
)
data class LocalFragranceProfileEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "central_catalog_item_id") val centralCatalogItemId: String?,
    @ColumnInfo(name = "local_display_name") val localDisplayName: String?,
    @ColumnInfo(name = "local_alias") val localAlias: String?,
    @ColumnInfo(name = "release_year") val releaseYear: Int?,
    @ColumnInfo(name = "gender") val gender: String?,
    @ColumnInfo(name = "fragrance_family") val fragranceFamily: String?,
    @ColumnInfo(name = "top_notes") val topNotes: String?,
    @ColumnInfo(name = "middle_notes") val middleNotes: String?,
    @ColumnInfo(name = "base_notes") val baseNotes: String?,
    @ColumnInfo(name = "overall_notes") val overallNotes: String?,
    @ColumnInfo(name = "season_recommendation") val seasonRecommendation: String?,
    @ColumnInfo(name = "time_of_day_recommendation") val timeOfDayRecommendation: String?,
    @ColumnInfo(name = "is_active") val isActive: Int
)

/**
 * docs/03-DATABASE-SCHEMA.md 4.4 — product_alias.
 */
@Entity(
    tableName = "product_alias",
    foreignKeys = [
        ForeignKey(
            entity = ProductCatalogEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "product_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "normalized_alias", "product_id"], unique = true),
        Index(value = ["tenant_id", "normalized_alias"]),
        Index(value = ["tenant_id", "product_id"])
    ]
)
data class ProductAliasEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "alias_text") val aliasText: String,
    @ColumnInfo(name = "normalized_alias") val normalizedAlias: String,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 4.5 — inventory_item.
 */
@Entity(
    tableName = "inventory_item",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = ProductCatalogEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "product_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "inventory_category"]),
        Index(value = ["tenant_id", "product_id"])
    ]
)
data class InventoryItemEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "product_id") val productId: String?,
    @ColumnInfo(name = "item_name") val itemName: String,
    @ColumnInfo(name = "inventory_category") val inventoryCategory: String,
    @ColumnInfo(name = "unit_type") val unitType: String,
    @ColumnInfo(name = "is_recipe_component") val isRecipeComponent: Int,
    @ColumnInfo(name = "is_active") val isActive: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 4.6 — item_pricing.
 */
@Entity(
    tableName = "item_pricing",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = ProductCatalogEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "product_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "inventory_item_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "product_id"]),
        Index(value = ["tenant_id", "inventory_item_id"])
    ]
)
data class ItemPricingEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "product_id") val productId: String?,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String?,
    @ColumnInfo(name = "price_type") val priceType: String,
    @ColumnInfo(name = "sell_price") val sellPrice: Long,
    @ColumnInfo(name = "effective_from") val effectiveFrom: Long,
    @ColumnInfo(name = "effective_until") val effectiveUntil: Long?,
    @ColumnInfo(name = "is_active") val isActive: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 4.7 — service_pricing.
 */
@Entity(
    tableName = "service_pricing",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "service_code"])
    ]
)
data class ServicePricingEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "service_code") val serviceCode: String,
    @ColumnInfo(name = "service_name") val serviceName: String,
    @ColumnInfo(name = "sell_price_per_unit") val sellPricePerUnit: Long,
    @ColumnInfo(name = "methanol_ml_per_bottle", defaultValue = "0") val methanolMlPerBottle: Int,
    @ColumnInfo(name = "effective_from") val effectiveFrom: Long,
    @ColumnInfo(name = "effective_until") val effectiveUntil: Long?,
    @ColumnInfo(name = "is_active") val isActive: Int
)
