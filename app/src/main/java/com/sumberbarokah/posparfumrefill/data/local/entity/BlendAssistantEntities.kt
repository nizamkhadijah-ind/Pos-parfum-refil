package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Header formula campuran parfum eksperimental milik pelanggan (T21).
 * Terpisah total dari `refill_recipe`, `cart`, dan `sale_transaction`.
 * Tidak boleh dihapus permanen; status hanya `ACTIVE` atau `ARCHIVED`.
 */
@Entity(
    tableName = "perfume_blend_formula",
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
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "created_by"],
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
        Index(value = ["tenant_id", "customer_id", "updated_at"]),
        Index(value = ["tenant_id", "created_by"]),
        Index(value = ["tenant_id", "updated_by"])
    ]
)
data class PerfumeBlendFormulaEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "customer_id")
    val customerId: String,
    @ColumnInfo(name = "formula_name")
    val formulaName: String,
    @ColumnInfo(name = "status", defaultValue = "'ACTIVE'")
    val status: String,
    @ColumnInfo(name = "latest_version_number")
    val latestVersionNumber: Int,
    @ColumnInfo(name = "created_by")
    val createdBy: String,
    @ColumnInfo(name = "updated_by")
    val updatedBy: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

/**
 * Versi formula campuran yang bersifat append-only dan immutable (T21).
 * Setiap pembaruan menambah row baru dengan `version_number` naik monoton.
 */
@Entity(
    tableName = "perfume_blend_formula_version",
    foreignKeys = [
        ForeignKey(
            entity = PerfumeBlendFormulaEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "formula_id"],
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
        Index(value = ["tenant_id", "formula_id", "version_number"], unique = true),
        Index(value = ["tenant_id", "idempotency_key"], unique = true),
        Index(value = ["tenant_id", "created_by"])
    ]
)
data class PerfumeBlendFormulaVersionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "formula_id")
    val formulaId: String,
    @ColumnInfo(name = "version_number")
    val versionNumber: Int,
    @ColumnInfo(name = "formula_name_snapshot")
    val formulaNameSnapshot: String,
    @ColumnInfo(name = "target_total_ml")
    val targetTotalMl: Int?,
    @ColumnInfo(name = "test_notes")
    val testNotes: String?,
    @ColumnInfo(name = "experiment_disclaimer_snapshot")
    val experimentDisclaimerSnapshot: String,
    @ColumnInfo(name = "idempotency_key")
    val idempotencyKey: String,
    @ColumnInfo(name = "created_by")
    val createdBy: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)

/**
 * Komponen aroma immutable pada satu versi formula campuran parfum (T21).
 * Menyimpan snapshot metadata aroma & hasil alokasi integer ml (tanpa Float/Double).
 */
@Entity(
    tableName = "perfume_blend_formula_component",
    foreignKeys = [
        ForeignKey(
            entity = PerfumeBlendFormulaVersionEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "formula_version_id"],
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
        Index(value = ["tenant_id", "formula_version_id", "component_order"], unique = true),
        Index(value = ["tenant_id", "product_id"])
    ]
)
data class PerfumeBlendFormulaComponentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "formula_version_id")
    val formulaVersionId: String,
    @ColumnInfo(name = "component_order")
    val componentOrder: Int,
    @ColumnInfo(name = "source_type")
    val sourceType: String,
    @ColumnInfo(name = "product_id")
    val productId: String?,
    @ColumnInfo(name = "central_catalog_item_id")
    val centralCatalogItemId: String?,
    @ColumnInfo(name = "aroma_name_snapshot")
    val aromaNameSnapshot: String,
    @ColumnInfo(name = "brand_snapshot")
    val brandSnapshot: String?,
    @ColumnInfo(name = "fragrance_family_snapshot")
    val fragranceFamilySnapshot: String?,
    @ColumnInfo(name = "top_notes_snapshot")
    val topNotesSnapshot: String?,
    @ColumnInfo(name = "middle_notes_snapshot")
    val middleNotesSnapshot: String?,
    @ColumnInfo(name = "base_notes_snapshot")
    val baseNotesSnapshot: String?,
    @ColumnInfo(name = "overall_notes_snapshot")
    val overallNotesSnapshot: String?,
    @ColumnInfo(name = "percentage")
    val percentage: Int,
    @ColumnInfo(name = "calculated_ml")
    val calculatedMl: Int?,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
