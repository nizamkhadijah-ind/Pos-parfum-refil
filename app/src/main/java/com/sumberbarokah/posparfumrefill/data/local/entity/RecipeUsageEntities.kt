package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * docs/03-DATABASE-SCHEMA.md 5.1 — refill_recipe.
 */
@Entity(
    tableName = "refill_recipe",
    foreignKeys = [
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "created_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "created_by"])
    ]
)
data class RefillRecipeEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "recipe_name") val recipeName: String,
    @ColumnInfo(name = "version_number") val versionNumber: Int,
    @ColumnInfo(name = "is_active") val isActive: Int,
    @ColumnInfo(name = "created_by") val createdBy: String,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 5.2 — recipe_component.
 */
@Entity(
    tableName = "recipe_component",
    foreignKeys = [
        ForeignKey(
            entity = RefillRecipeEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "recipe_id"],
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
        Index(value = ["tenant_id", "recipe_id"]),
        Index(value = ["tenant_id", "inventory_item_id"])
    ]
)
data class RecipeComponentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "recipe_id") val recipeId: String,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "percentage") val percentage: Int,
    @ColumnInfo(name = "component_order") val componentOrder: Int
)

/**
 * docs/03-DATABASE-SCHEMA.md 5.3 — cashier_usage_limit.
 */
@Entity(
    tableName = "cashier_usage_limit",
    foreignKeys = [
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "inventory_item_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "updated_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "inventory_item_id"], unique = true),
        Index(value = ["tenant_id", "updated_by"])
    ]
)
data class CashierUsageLimitEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "max_ml_per_sale_line") val maxMlPerSaleLine: Int,
    @ColumnInfo(name = "is_active") val isActive: Int,
    @ColumnInfo(name = "updated_by") val updatedBy: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 5.4 — stock_usage_approval.
 */
@Entity(
    tableName = "stock_usage_approval",
    foreignKeys = [
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "inventory_item_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "cashier_user_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "decided_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "inventory_item_id"]),
        Index(value = ["tenant_id", "cashier_user_id"]),
        Index(value = ["tenant_id", "decided_by"])
    ]
)
data class StockUsageApprovalEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "request_reference") val requestReference: String,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "requested_ml") val requestedMl: Int,
    @ColumnInfo(name = "cashier_user_id") val cashierUserId: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "decided_by") val decidedBy: String?,
    @ColumnInfo(name = "decided_at") val decidedAt: Long?,
    @ColumnInfo(name = "reason") val reason: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long
)
