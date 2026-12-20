package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * docs/03-DATABASE-SCHEMA.md 9.6 — audit_log (append-only hash chain).
 * Tidak pernah menyimpan rahasia/PIN/key.
 */
@Entity(
    tableName = "audit_log",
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
            childColumns = ["tenant_id", "actor_user_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "occurred_at"]),
        Index(value = ["tenant_id", "actor_user_id"])
    ]
)
data class AuditLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "actor_user_id") val actorUserId: String?,
    @ColumnInfo(name = "action") val action: String,
    @ColumnInfo(name = "object_type") val objectType: String,
    @ColumnInfo(name = "object_id") val objectId: String,
    @ColumnInfo(name = "reason") val reason: String?,
    @ColumnInfo(name = "change_summary") val changeSummary: String?,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "previous_hash") val previousHash: String,
    @ColumnInfo(name = "entry_hash") val entryHash: String
)

/**
 * docs/03-DATABASE-SCHEMA.md 9.7 — app_metadata.
 * Menyimpan schema_version, migration_state, dan metadata lokal nonrahasia.
 * Tidak boleh menyimpan private key, PIN, credential secret, atau recovery key.
 */
@Entity(tableName = "app_metadata")
data class AppMetadataEntity(
    @PrimaryKey
    @ColumnInfo(name = "key") val key: String,
    @ColumnInfo(name = "value") val value: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)
