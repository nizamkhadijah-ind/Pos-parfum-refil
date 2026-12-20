package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * docs/03-DATABASE-SCHEMA.md 6.1 — supplier (opsional).
 */
@Entity(
    tableName = "supplier",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true)
    ]
)
data class SupplierEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "supplier_name") val supplierName: String,
    @ColumnInfo(name = "contact") val contact: String?,
    @ColumnInfo(name = "notes") val notes: String?,
    @ColumnInfo(name = "is_active") val isActive: Int
)

/**
 * docs/03-DATABASE-SCHEMA.md 6.2 — purchase.
 */
@Entity(
    tableName = "purchase",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "supplier_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "created_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "purchase_number"], unique = true),
        Index(value = ["tenant_id", "supplier_id"]),
        Index(value = ["tenant_id", "created_by"])
    ]
)
data class PurchaseEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "purchase_number") val purchaseNumber: String,
    @ColumnInfo(name = "supplier_id") val supplierId: String?,
    @ColumnInfo(name = "supplier_name_snapshot") val supplierNameSnapshot: String?,
    @ColumnInfo(name = "purchase_at") val purchaseAt: Long,
    @ColumnInfo(name = "additional_cost", defaultValue = "0") val additionalCost: Long,
    @ColumnInfo(name = "notes") val notes: String?,
    @ColumnInfo(name = "created_by") val createdBy: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "status") val status: String
)

/**
 * docs/03-DATABASE-SCHEMA.md 6.3 — purchase_line.
 */
@Entity(
    tableName = "purchase_line",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "purchase_id"],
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
        Index(value = ["tenant_id", "purchase_id"]),
        Index(value = ["tenant_id", "inventory_item_id"])
    ]
)
data class PurchaseLineEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "purchase_id") val purchaseId: String,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "quantity") val quantity: Int,
    @ColumnInfo(name = "unit_type") val unitType: String,
    @ColumnInfo(name = "purchase_price_total") val purchasePriceTotal: Long,
    @ColumnInfo(name = "allocated_additional_cost") val allocatedAdditionalCost: Long,
    @ColumnInfo(name = "acquisition_cost_total") val acquisitionCostTotal: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 6.4 — inventory_batch.
 */
@Entity(
    tableName = "inventory_batch",
    foreignKeys = [
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "inventory_item_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = PurchaseLineEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "purchase_line_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "purchase_line_id"], unique = true),
        Index(value = ["tenant_id", "inventory_item_id", "received_at"])
    ]
)
data class InventoryBatchEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "purchase_line_id") val purchaseLineId: String,
    @ColumnInfo(name = "received_at") val receivedAt: Long,
    @ColumnInfo(name = "expiry_date") val expiryDate: Long?,
    @ColumnInfo(name = "initial_quantity") val initialQuantity: Int,
    @ColumnInfo(name = "remaining_quantity") val remainingQuantity: Int,
    @ColumnInfo(name = "unit_type") val unitType: String,
    @ColumnInfo(name = "acquisition_cost_total") val acquisitionCostTotal: Long,
    @ColumnInfo(name = "unit_cost_scaled") val unitCostScaled: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 6.5 — inventory_ledger (append-only).
 */
@Entity(
    tableName = "inventory_ledger",
    foreignKeys = [
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "inventory_item_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = InventoryBatchEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "batch_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "actor_user_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "idempotency_key"], unique = true),
        Index(value = ["tenant_id", "inventory_item_id", "occurred_at"]),
        Index(value = ["tenant_id", "batch_id"]),
        Index(value = ["tenant_id", "actor_user_id"])
    ]
)
data class InventoryLedgerEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "batch_id") val batchId: String?,
    @ColumnInfo(name = "movement_type") val movementType: String,
    @ColumnInfo(name = "quantity_delta") val quantityDelta: Int,
    @ColumnInfo(name = "reference_type") val referenceType: String,
    @ColumnInfo(name = "reference_id") val referenceId: String,
    @ColumnInfo(name = "reason_category") val reasonCategory: String?,
    @ColumnInfo(name = "reason") val reason: String?,
    @ColumnInfo(name = "actor_user_id") val actorUserId: String,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String
)

/**
 * docs/03-DATABASE-SCHEMA.md 6.6 — stock_batch_allocation.
 */
@Entity(
    tableName = "stock_batch_allocation",
    foreignKeys = [
        ForeignKey(
            entity = InventoryLedgerEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "inventory_ledger_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = InventoryBatchEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "batch_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "inventory_ledger_id"]),
        Index(value = ["tenant_id", "batch_id"])
    ]
)
data class StockBatchAllocationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "inventory_ledger_id") val inventoryLedgerId: String,
    @ColumnInfo(name = "batch_id") val batchId: String,
    @ColumnInfo(name = "quantity") val quantity: Int,
    @ColumnInfo(name = "allocated_cost_scaled") val allocatedCostScaled: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 6.7 — stock_adjustment.
 */
@Entity(
    tableName = "stock_adjustment",
    foreignKeys = [
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "inventory_item_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = InventoryBatchEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "batch_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "approved_by"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "created_by"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = InventoryLedgerEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "ledger_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "inventory_item_id"]),
        Index(value = ["tenant_id", "batch_id"]),
        Index(value = ["tenant_id", "approved_by"]),
        Index(value = ["tenant_id", "created_by"]),
        Index(value = ["tenant_id", "ledger_id"])
    ]
)
data class StockAdjustmentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "batch_id") val batchId: String?,
    @ColumnInfo(name = "adjustment_direction") val adjustmentDirection: String,
    @ColumnInfo(name = "quantity") val quantity: Int,
    @ColumnInfo(name = "reason_category") val reasonCategory: String,
    @ColumnInfo(name = "reason_detail") val reasonDetail: String,
    @ColumnInfo(name = "approved_by") val approvedBy: String,
    @ColumnInfo(name = "created_by") val createdBy: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "ledger_id") val ledgerId: String
)
