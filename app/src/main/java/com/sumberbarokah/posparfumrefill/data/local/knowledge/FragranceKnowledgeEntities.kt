package com.sumberbarokah.posparfumrefill.data.local.knowledge

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * docs/03-DATABASE-SCHEMA.md (Addendum Local Fragrance Knowledge Engine — IFF)
 * Tabel sumber pengetahuan global read-only (tanpa tenant_id / data operasional).
 */
@Entity(
    tableName = "fragrance_knowledge_source",
    indices = [
        Index(value = ["publisher", "edition"]),
        Index(value = ["rights_status"]),
        Index(value = ["dataset_version"])
    ]
)
data class FragranceKnowledgeSourceEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "publisher")
    val publisher: String,
    @ColumnInfo(name = "document_title")
    val documentTitle: String,
    @ColumnInfo(name = "edition")
    val edition: String,
    @ColumnInfo(name = "source_version")
    val sourceVersion: String?,
    @ColumnInfo(name = "rights_status")
    val rightsStatus: String,
    @ColumnInfo(name = "source_locator")
    val sourceLocator: String?,
    @ColumnInfo(name = "reviewed_at")
    val reviewedAt: Long?,
    @ColumnInfo(name = "dataset_version")
    val datasetVersion: String
)

/**
 * docs/03-DATABASE-SCHEMA.md (Addendum Local Fragrance Knowledge Engine — IFF)
 * Record bahan baku fragrance beserta provenance & verification status.
 * Field yang tidak tersedia tetap NULL (tanpa fabrikasi).
 */
@Entity(
    tableName = "fragrance_knowledge_item",
    foreignKeys = [
        ForeignKey(
            entity = FragranceKnowledgeSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["source_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["source_id"]),
        Index(value = ["ingredient_name"]),
        Index(value = ["odor_family"]),
        Index(value = ["verification_status"])
    ]
)
data class FragranceKnowledgeItemEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "source_id")
    val sourceId: String,
    @ColumnInfo(name = "ingredient_name", collate = ColumnInfo.NOCASE)
    val ingredientName: String,
    @ColumnInfo(name = "synonyms", collate = ColumnInfo.NOCASE)
    val synonyms: String?,
    @ColumnInfo(name = "olfactive_description")
    val olfactiveDescription: String?,
    @ColumnInfo(name = "odor_family", collate = ColumnInfo.NOCASE)
    val odorFamily: String?,
    @ColumnInfo(name = "perfumery_usage")
    val perfumeryUsage: String?,
    @ColumnInfo(name = "note_impact")
    val noteImpact: String?,
    @ColumnInfo(name = "chemical_identity")
    val chemicalIdentity: String?,
    @ColumnInfo(name = "source_locator")
    val sourceLocator: String?,
    @ColumnInfo(name = "verification_status")
    val verificationStatus: String,
    @ColumnInfo(name = "record_version")
    val recordVersion: Int
)
