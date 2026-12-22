package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * T15 — Pilihan katalog pusat tertanam per tenant.
 * Hanya menyimpan referensi UUID permanen yang diaktifkan tenant (TIDAK menyalin 3.000 baris).
 */
@Entity(
    tableName = "tenant_central_catalog_selection",
    primaryKeys = ["tenant_id", "central_catalog_item_uuid"],
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "is_selected"])
    ]
)
data class TenantCentralCatalogSelectionEntity(
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "central_catalog_item_uuid") val centralCatalogItemUuid: String,
    @ColumnInfo(name = "is_selected", defaultValue = "1") val isSelected: Int,
    @ColumnInfo(name = "selected_at") val selectedAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)
