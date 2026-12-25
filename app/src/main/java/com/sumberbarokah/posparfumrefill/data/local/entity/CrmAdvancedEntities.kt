package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tabel preferensi aroma pelanggan (docs/03-DATABASE-SCHEMA.md Addendum T19 — schema v12).
 *
 * Tipe yang didukung: LIKES, AVOIDS, FAMILY, CHARACTER, INTENSITY, CONTEXT.
 * Relasi product_id bersifat opsional dan tetap tenant-scoped melalui composite FK.
 */
@Entity(
    tableName = "customer_fragrance_preference",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CustomerProfileEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "customer_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = ProductCatalogEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "product_id"],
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
        Index(value = ["tenant_id", "customer_id", "created_at"]),
        Index(value = ["tenant_id", "product_id"]),
        Index(value = ["tenant_id", "created_by"])
    ]
)
data class CustomerFragrancePreferenceEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "customer_id")
    val customerId: String,
    @ColumnInfo(name = "product_id")
    val productId: String? = null,
    @ColumnInfo(name = "preference_type")
    val preferenceType: String,
    @ColumnInfo(name = "preference_value")
    val preferenceValue: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "created_by")
    val createdBy: String
)

/**
 * Tabel segmen pelanggan (docs/03-DATABASE-SCHEMA.md Addendum T19 — schema v12).
 * Kolom `is_active` memungkinkan penonaktifan tanpa menghapus histori keanggotaan.
 */
@Entity(
    tableName = "customer_segment",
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
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "segment_name"], unique = true),
        Index(value = ["tenant_id", "created_by"])
    ]
)
data class CustomerSegmentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "segment_name")
    val segmentName: String,
    @ColumnInfo(name = "description")
    val description: String? = null,
    @ColumnInfo(name = "is_active", defaultValue = "1")
    val isActive: Int = 1,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "created_by")
    val createdBy: String
)

/**
 * Tabel keanggotaan segmen pelanggan (docs/03-DATABASE-SCHEMA.md Addendum T19 — schema v12).
 * UNIQUE(tenant_id, segment_id, customer_id) menjamin keanggotaan idempoten.
 */
@Entity(
    tableName = "customer_segment_member",
    foreignKeys = [
        ForeignKey(
            entity = CustomerSegmentEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "segment_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CustomerProfileEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "customer_id"],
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
        Index(value = ["tenant_id", "segment_id", "customer_id"], unique = true),
        Index(value = ["tenant_id", "customer_id"]),
        Index(value = ["tenant_id", "created_by"])
    ]
)
data class CustomerSegmentMemberEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "segment_id")
    val segmentId: String,
    @ColumnInfo(name = "customer_id")
    val customerId: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "created_by")
    val createdBy: String
)

/**
 * Metadata batch impor CSV/XLSX pelanggan per file fingerprint
 * (docs/03-DATABASE-SCHEMA.md Addendum T19 — schema v12).
 * Hanya menyimpan metadata proses, bukan salinan isi data pribadi file.
 */
@Entity(
    tableName = "customer_import_batch",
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
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "file_fingerprint"], unique = true),
        Index(value = ["tenant_id", "created_by"]),
        Index(value = ["tenant_id", "created_at"])
    ]
)
data class CustomerImportBatchEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "file_fingerprint")
    val fileFingerprint: String,
    @ColumnInfo(name = "file_name_snapshot")
    val fileNameSnapshot: String,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "total_rows")
    val totalRows: Int,
    @ColumnInfo(name = "success_rows", defaultValue = "0")
    val successRows: Int = 0,
    @ColumnInfo(name = "failed_rows", defaultValue = "0")
    val failedRows: Int = 0,
    @ColumnInfo(name = "created_by")
    val createdBy: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "completed_at")
    val completedAt: Long? = null
)

/**
 * Metadata status & hasil impor tiap baris CSV/XLSX
 * (docs/03-DATABASE-SCHEMA.md Addendum T19 — schema v12).
 * Tidak menyimpan salinan raw PII (nama/telepon/alamat) dari file sumber.
 */
@Entity(
    tableName = "customer_import_row",
    foreignKeys = [
        ForeignKey(
            entity = CustomerImportBatchEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "batch_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CustomerProfileEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "customer_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "batch_id", "source_row_number"], unique = true),
        Index(value = ["tenant_id", "batch_id", "status"]),
        Index(value = ["tenant_id", "customer_id"])
    ]
)
data class CustomerImportRowEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "batch_id")
    val batchId: String,
    @ColumnInfo(name = "source_row_number")
    val sourceRowNumber: Int,
    @ColumnInfo(name = "row_fingerprint")
    val rowFingerprint: String,
    @ColumnInfo(name = "customer_id")
    val customerId: String? = null,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "error_code")
    val errorCode: String? = null,
    @ColumnInfo(name = "error_summary")
    val errorSummary: String? = null,
    @ColumnInfo(name = "processed_at")
    val processedAt: Long? = null
)
