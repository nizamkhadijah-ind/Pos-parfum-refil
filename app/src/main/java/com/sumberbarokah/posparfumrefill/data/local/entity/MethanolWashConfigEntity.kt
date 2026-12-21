package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * docs/03-DATABASE-SCHEMA.md 4.6 — methanol_wash_config (MVP Utama).
 * Satu konfigurasi per tenant, dikelola OWNER.
 * Tidak memiliki kolom harga jual/biaya layanan karena cuci botol selalu gratis bagi pelanggan.
 */
@Entity(
    tableName = "methanol_wash_config",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id"], unique = true)
    ]
)
data class MethanolWashConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "enabled") val enabled: Int,
    @ColumnInfo(name = "ml_per_bottle") val mlPerBottle: Int,
    @ColumnInfo(name = "updated_by") val updatedBy: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)
