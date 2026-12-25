package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tabel preferensi aroma pelanggan (docs/03-DATABASE-SCHEMA.md §9.2 — schema v12 / T19).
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
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "customer_id", "created_at"]),
        Index(value = ["tenant_id", "product_id"])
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
    @ColumnInfo(name = "preference_text")
    val preferenceText: String? = null,
    @ColumnInfo(name = "preference_type")
    val preferenceType: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)

/**
 * Tabel segmen pelanggan (docs/03-DATABASE-SCHEMA.md §9.3 — schema v12 / T19).
 * Kolom `is_active` ditambahkan agar segmen dapat dinonaktifkan tanpa menghapus histori keanggotaan.
 */
@Entity(
    tableName = "customer_segment",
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
        Index(value = ["tenant_id", "segment_name"], unique = true)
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
    val createdAt: Long
)

/**
 * Tabel keanggotaan segmen pelanggan (docs/03-DATABASE-SCHEMA.md §9.3 — schema v12 / T19).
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
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "segment_id", "customer_id"], unique = true),
        Index(value = ["tenant_id", "customer_id"])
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
    val createdAt: Long
)

/**
 * Riwayat impor CSV/XLSX pelanggan per file fingerprint (T19 offline idempotent retry).
 * UNIQUE(tenant_id, file_fingerprint) memastikan retry hanya memproses ulang baris FAILED
 * tanpa menggandakan profil yang sudah diimpor.
 */
@Entity(
    tableName = "customer_import_job",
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
data class CustomerImportJobEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "file_fingerprint")
    val fileFingerprint: String,
    @ColumnInfo(name = "file_name")
    val fileName: String,
    @ColumnInfo(name = "file_format")
    val fileFormat: String,
    @ColumnInfo(name = "column_mapping_json")
    val columnMappingJson: String,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "total_rows")
    val totalRows: Int,
    @ColumnInfo(name = "imported_count")
    val importedCount: Int,
    @ColumnInfo(name = "skipped_count")
    val skippedCount: Int,
    @ColumnInfo(name = "failed_count")
    val failedCount: Int,
    @ColumnInfo(name = "created_by")
    val createdBy: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

/**
 * Status & hasil impor tiap baris CSV/XLSX (T19).
 * Retry hanya memproses baris berstatus FAILED; baris IMPORTED dan SKIPPED_DUPLICATE dilewati.
 */
@Entity(
    tableName = "customer_import_row",
    foreignKeys = [
        ForeignKey(
            entity = CustomerImportJobEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "job_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CustomerProfileEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "created_customer_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "job_id", "row_number"], unique = true),
        Index(value = ["tenant_id", "job_id", "row_state"]),
        Index(value = ["tenant_id", "created_customer_id"])
    ]
)
data class CustomerImportRowEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "job_id")
    val jobId: String,
    @ColumnInfo(name = "row_number")
    val rowNumber: Int,
    @ColumnInfo(name = "row_state")
    val rowState: String,
    @ColumnInfo(name = "raw_name")
    val rawName: String? = null,
    @ColumnInfo(name = "raw_phone")
    val rawPhone: String? = null,
    @ColumnInfo(name = "raw_address")
    val rawAddress: String? = null,
    @ColumnInfo(name = "failure_reason")
    val failureReason: String? = null,
    @ColumnInfo(name = "created_customer_id")
    val createdCustomerId: String? = null,
    @ColumnInfo(name = "attempt_count", defaultValue = "1")
    val attemptCount: Int = 1,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
