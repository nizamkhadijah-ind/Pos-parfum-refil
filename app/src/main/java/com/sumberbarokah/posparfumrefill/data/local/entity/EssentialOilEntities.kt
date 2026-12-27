package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Master bahan essential oil per tenant (T22).
 * Terpisah total dari `product_catalog`, `inventory_item`, `refill_recipe`, dan POS.
 * Metadata botani/INCI/asal/ekstraksi yang tidak diketahui wajib tetap NULL.
 */
@Entity(
    tableName = "essential_oil_ingredient",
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
            childColumns = ["tenant_id", "updated_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "common_name"]),
        Index(value = ["tenant_id", "status", "common_name"]),
        Index(value = ["tenant_id", "created_by"]),
        Index(value = ["tenant_id", "updated_by"])
    ]
)
data class EssentialOilIngredientEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "common_name")
    val commonName: String,
    @ColumnInfo(name = "botanical_name")
    val botanicalName: String?,
    @ColumnInfo(name = "inci_name")
    val inciName: String?,
    @ColumnInfo(name = "synonyms")
    val synonyms: String?,
    @ColumnInfo(name = "origin_info")
    val originInfo: String?,
    @ColumnInfo(name = "plant_part")
    val plantPart: String?,
    @ColumnInfo(name = "extraction_method")
    val extractionMethod: String?,
    @ColumnInfo(name = "aroma_character")
    val aromaCharacter: String?,
    @ColumnInfo(name = "supplier_name")
    val supplierName: String?,
    @ColumnInfo(name = "brand_name")
    val brandName: String?,
    @ColumnInfo(name = "ingredient_notes")
    val ingredientNotes: String?,
    @ColumnInfo(name = "status", defaultValue = "'ACTIVE'")
    val status: String,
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
 * Referensi keselamatan sumber eksternal untuk satu bahan essential oil (T22).
 * `REVIEWED` berarti telah ditinjau secara internal oleh OWNER, bukan sertifikasi aman.
 * Tidak boleh menggunakan sumber IFF Fragrance Knowledge sebagai referensi keselamatan.
 */
@Entity(
    tableName = "essential_oil_safety_reference",
    foreignKeys = [
        ForeignKey(
            entity = EssentialOilIngredientEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "ingredient_id"],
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
        Index(value = ["tenant_id", "ingredient_id", "review_status"]),
        Index(value = ["tenant_id", "created_by"])
    ]
)
data class EssentialOilSafetyReferenceEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "ingredient_id")
    val ingredientId: String,
    @ColumnInfo(name = "source_type")
    val sourceType: String,
    @ColumnInfo(name = "publisher_name")
    val publisherName: String,
    @ColumnInfo(name = "document_title")
    val documentTitle: String,
    @ColumnInfo(name = "document_version")
    val documentVersion: String?,
    @ColumnInfo(name = "published_at")
    val publishedAt: Long?,
    @ColumnInfo(name = "reviewed_at")
    val reviewedAt: Long?,
    @ColumnInfo(name = "reference_locator")
    val referenceLocator: String?,
    @ColumnInfo(name = "source_url")
    val sourceUrl: String?,
    @ColumnInfo(name = "review_status")
    val reviewStatus: String,
    @ColumnInfo(name = "review_notes")
    val reviewNotes: String?,
    @ColumnInfo(name = "created_by")
    val createdBy: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

/**
 * Header formula essential oil (T22), mendukung `BLENDING` dan `LAYERING`.
 * Terpisah total dari `refill_recipe`, `customer_profile`, `inventory_item`, dan POS.
 */
@Entity(
    tableName = "essential_oil_formula",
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
            childColumns = ["tenant_id", "updated_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "status", "updated_at"]),
        Index(value = ["tenant_id", "created_by"]),
        Index(value = ["tenant_id", "updated_by"])
    ]
)
data class EssentialOilFormulaEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "formula_name")
    val formulaName: String,
    @ColumnInfo(name = "formula_type")
    val formulaType: String,
    @ColumnInfo(name = "intended_purpose")
    val intendedPurpose: String?,
    @ColumnInfo(name = "exposure_context")
    val exposureContext: String,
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
 * Versi formula essential oil yang bersifat append-only dan immutable (T22).
 * Untuk `LAYERING`, `target_total_ml` wajib NULL.
 */
@Entity(
    tableName = "essential_oil_formula_version",
    foreignKeys = [
        ForeignKey(
            entity = EssentialOilFormulaEntity::class,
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
data class EssentialOilFormulaVersionEntity(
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
    @ColumnInfo(name = "formula_type_snapshot")
    val formulaTypeSnapshot: String,
    @ColumnInfo(name = "intended_purpose_snapshot")
    val intendedPurposeSnapshot: String?,
    @ColumnInfo(name = "exposure_context_snapshot")
    val exposureContextSnapshot: String,
    @ColumnInfo(name = "target_total_ml")
    val targetTotalMl: Int?,
    @ColumnInfo(name = "formula_notes")
    val formulaNotes: String?,
    @ColumnInfo(name = "test_notes")
    val testNotes: String?,
    @ColumnInfo(name = "safety_notice_snapshot")
    val safetyNoticeSnapshot: String,
    @ColumnInfo(name = "idempotency_key")
    val idempotencyKey: String,
    @ColumnInfo(name = "created_by")
    val createdBy: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)

/**
 * Komponen immutable pada satu versi formula essential oil (T22).
 * Untuk `LAYERING`, `percentage` dan `calculated_volume_ml` wajib NULL.
 */
@Entity(
    tableName = "essential_oil_formula_component",
    foreignKeys = [
        ForeignKey(
            entity = EssentialOilFormulaVersionEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "formula_version_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = EssentialOilIngredientEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "ingredient_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "formula_version_id", "component_order"], unique = true),
        Index(value = ["tenant_id", "formula_version_id", "ingredient_id"], unique = true),
        Index(value = ["tenant_id", "ingredient_id"])
    ]
)
data class EssentialOilFormulaComponentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "tenant_id")
    val tenantId: String,
    @ColumnInfo(name = "formula_version_id")
    val formulaVersionId: String,
    @ColumnInfo(name = "ingredient_id")
    val ingredientId: String,
    @ColumnInfo(name = "component_order")
    val componentOrder: Int,
    @ColumnInfo(name = "common_name_snapshot")
    val commonNameSnapshot: String,
    @ColumnInfo(name = "botanical_name_snapshot")
    val botanicalNameSnapshot: String?,
    @ColumnInfo(name = "inci_name_snapshot")
    val inciNameSnapshot: String?,
    @ColumnInfo(name = "origin_info_snapshot")
    val originInfoSnapshot: String?,
    @ColumnInfo(name = "plant_part_snapshot")
    val plantPartSnapshot: String?,
    @ColumnInfo(name = "extraction_method_snapshot")
    val extractionMethodSnapshot: String?,
    @ColumnInfo(name = "aroma_character_snapshot")
    val aromaCharacterSnapshot: String?,
    @ColumnInfo(name = "percentage")
    val percentage: Int?,
    @ColumnInfo(name = "calculated_volume_ml")
    val calculatedVolumeMl: Int?,
    @ColumnInfo(name = "safety_status_snapshot")
    val safetyStatusSnapshot: String,
    @ColumnInfo(name = "safety_reference_snapshot")
    val safetyReferenceSnapshot: String?,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
