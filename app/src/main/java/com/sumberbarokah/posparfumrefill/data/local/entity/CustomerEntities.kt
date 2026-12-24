package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tabel profil pelanggan dan member (docs/03-DATABASE-SCHEMA.md §9.1 — aktif mulai schema v8 / T16).
 *
 * Aturan keunikan & imutabilitas:
 * - UNIQUE(tenant_id, id)
 * - UNIQUE(tenant_id, member_number)
 * - UNIQUE(tenant_id, phone) (SQLite mengizinkan banyak NULL; di MIGRATION_7_8 / onCreate diperkuat
 *   sebagai partial index WHERE phone IS NOT NULL agar duplikasi WhatsApp ternormalisasi dalam
 *   tenant yang sama selalu ditolak tanpa menghalangi profil tanpa nomor WhatsApp).
 * - Kolom `member_number` berformat tetap `CST...` (immutable, tidak pernah digunakan ulang).
 */
@Entity(
    tableName = "customer_profile",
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
        Index(value = ["tenant_id", "member_number"], unique = true),
        Index(value = ["tenant_id", "phone"], unique = true),
        Index(value = ["tenant_id", "name"])
    ]
)
data class CustomerProfileEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "member_number")
    val memberNumber: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "phone")
    val phone: String?,
    @ColumnInfo(name = "address")
    val address: String?,
    @ColumnInfo(name = "whatsapp_marketing_consent", defaultValue = "0")
    val whatsappMarketingConsent: Int = 0,
    @ColumnInfo(name = "is_active", defaultValue = "1")
    val isActive: Int = 1,
    @ColumnInfo(name = "merged_into_customer_id")
    val mergedIntoCustomerId: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
