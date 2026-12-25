package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * docs/03-DATABASE-SCHEMA.md 6.8 — stock_opname (T18).
 * Kolom dipertahankan persis sesuai kontrak skema:
 * `id`, `tenant_id`, `started_at`, `completed_at`, `status`, `created_by`, `approved_by`, `approved_at`, `reason`.
 */
@Entity(
    tableName = "stock_opname",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "created_by"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "approved_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "status", "started_at"]),
        Index(value = ["tenant_id", "created_by"]),
        Index(value = ["tenant_id", "approved_by"])
    ]
)
data class StockOpnameEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "completed_at") val completedAt: Long?,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "created_by") val createdBy: String,
    @ColumnInfo(name = "approved_by") val approvedBy: String?,
    @ColumnInfo(name = "approved_at") val approvedAt: Long?,
    @ColumnInfo(name = "reason") val reason: String
)

/**
 * docs/03-DATABASE-SCHEMA.md 6.8 — stock_opname_line (T18).
 * Kolom dipertahankan persis sesuai kontrak skema:
 * `id`, `tenant_id`, `stock_opname_id`, `inventory_item_id`,
 * `system_quantity_snapshot`, `physical_quantity`, `variance`, `reconciled_quantity`.
 */
@Entity(
    tableName = "stock_opname_line",
    foreignKeys = [
        ForeignKey(
            entity = StockOpnameEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "stock_opname_id"],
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
        Index(value = ["tenant_id", "stock_opname_id", "inventory_item_id"], unique = true),
        Index(value = ["tenant_id", "inventory_item_id"])
    ]
)
data class StockOpnameLineEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "stock_opname_id") val stockOpnameId: String,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "system_quantity_snapshot") val systemQuantitySnapshot: Int,
    @ColumnInfo(name = "physical_quantity") val physicalQuantity: Int?,
    @ColumnInfo(name = "variance") val variance: Int?,
    @ColumnInfo(name = "reconciled_quantity") val reconciledQuantity: Int?
)

/**
 * docs/03-DATABASE-SCHEMA.md 6.9 — non_sale_stock_out (T18).
 * Kolom dipertahankan persis sesuai kontrak skema:
 * `id`, `tenant_id`, `inventory_item_id`, `quantity`, `reason_category`,
 * `reason_detail`, `requested_by`, `approved_by`, `approved_at`, `ledger_id`.
 */
@Entity(
    tableName = "non_sale_stock_out",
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
            childColumns = ["tenant_id", "requested_by"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "approved_by"],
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
        Index(value = ["tenant_id", "requested_by"]),
        Index(value = ["tenant_id", "approved_by"]),
        Index(value = ["tenant_id", "ledger_id"], unique = true)
    ]
)
data class NonSaleStockOutEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "quantity") val quantity: Int,
    @ColumnInfo(name = "reason_category") val reasonCategory: String,
    @ColumnInfo(name = "reason_detail") val reasonDetail: String,
    @ColumnInfo(name = "requested_by") val requestedBy: String,
    @ColumnInfo(name = "approved_by") val approvedBy: String?,
    @ColumnInfo(name = "approved_at") val approvedAt: Long?,
    @ColumnInfo(name = "ledger_id") val ledgerId: String?
)
