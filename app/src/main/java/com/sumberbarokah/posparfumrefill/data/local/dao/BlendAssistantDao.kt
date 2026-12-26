package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sumberbarokah.posparfumrefill.data.local.entity.PerfumeBlendFormulaComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PerfumeBlendFormulaEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PerfumeBlendFormulaVersionEntity

data class LocalBlendAromaRow(
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "product_name") val productName: String,
    @ColumnInfo(name = "brand") val brand: String?,
    @ColumnInfo(name = "local_display_name") val localDisplayName: String?,
    @ColumnInfo(name = "gender") val gender: String?,
    @ColumnInfo(name = "fragrance_family") val fragranceFamily: String?,
    @ColumnInfo(name = "top_notes") val topNotes: String?,
    @ColumnInfo(name = "middle_notes") val middleNotes: String?,
    @ColumnInfo(name = "base_notes") val baseNotes: String?,
    @ColumnInfo(name = "overall_notes") val overallNotes: String?
)

data class SelectedCentralBlendLinkRow(
    @ColumnInfo(name = "central_catalog_item_uuid") val centralCatalogItemUuid: String,
    @ColumnInfo(name = "product_id") val productId: String?,
    @ColumnInfo(name = "product_name") val productName: String?,
    @ColumnInfo(name = "brand") val brand: String?,
    @ColumnInfo(name = "gender") val gender: String?,
    @ColumnInfo(name = "fragrance_family") val fragranceFamily: String?,
    @ColumnInfo(name = "top_notes") val topNotes: String?,
    @ColumnInfo(name = "middle_notes") val middleNotes: String?,
    @ColumnInfo(name = "base_notes") val baseNotes: String?,
    @ColumnInfo(name = "overall_notes") val overallNotes: String?,
    @ColumnInfo(name = "product_active") val productActive: Int?,
    @ColumnInfo(name = "profile_active") val profileActive: Int?
)

@Dao
interface BlendAssistantDao {

    @Query(
        """
        SELECT p.id AS product_id,
               p.product_name AS product_name,
               p.brand AS brand,
               lfp.local_display_name AS local_display_name,
               lfp.gender AS gender,
               lfp.fragrance_family AS fragrance_family,
               lfp.top_notes AS top_notes,
               lfp.middle_notes AS middle_notes,
               lfp.base_notes AS base_notes,
               lfp.overall_notes AS overall_notes
        FROM product_catalog p
        LEFT JOIN local_fragrance_profile lfp
          ON lfp.tenant_id = p.tenant_id AND lfp.product_id = p.id
        WHERE p.tenant_id = :tenantId
          AND p.is_active = 1
          AND p.product_type IN ('FRAGRANCE', 'SEED')
          AND (lfp.id IS NULL OR (lfp.central_catalog_item_id IS NULL AND lfp.is_active = 1))
          AND (
            :hasQuery = 0
            OR LOWER(p.product_name) LIKE :likePattern ESCAPE '\'
            OR LOWER(COALESCE(p.brand, '')) LIKE :likePattern ESCAPE '\'
            OR LOWER(COALESCE(lfp.local_display_name, '')) LIKE :likePattern ESCAPE '\'
            OR LOWER(COALESCE(lfp.fragrance_family, '')) LIKE :likePattern ESCAPE '\'
            OR LOWER(COALESCE(lfp.top_notes, '')) LIKE :likePattern ESCAPE '\'
            OR LOWER(COALESCE(lfp.middle_notes, '')) LIKE :likePattern ESCAPE '\'
            OR LOWER(COALESCE(lfp.base_notes, '')) LIKE :likePattern ESCAPE '\'
            OR LOWER(COALESCE(lfp.overall_notes, '')) LIKE :likePattern ESCAPE '\'
          )
        ORDER BY LOWER(p.product_name) ASC, p.id ASC
        LIMIT :limit
        """
    )
    suspend fun searchLocalFragranceAromas(
        tenantId: String,
        hasQuery: Int,
        likePattern: String,
        limit: Int = 100
    ): List<LocalBlendAromaRow>

    @Query(
        """
        SELECT sel.central_catalog_item_uuid AS central_catalog_item_uuid,
               lfp.product_id AS product_id,
               p.product_name AS product_name,
               p.brand AS brand,
               lfp.gender AS gender,
               lfp.fragrance_family AS fragrance_family,
               lfp.top_notes AS top_notes,
               lfp.middle_notes AS middle_notes,
               lfp.base_notes AS base_notes,
               lfp.overall_notes AS overall_notes,
               p.is_active AS product_active,
               lfp.is_active AS profile_active
        FROM tenant_central_catalog_selection sel
        LEFT JOIN local_fragrance_profile lfp
          ON lfp.tenant_id = sel.tenant_id
         AND lfp.central_catalog_item_id = sel.central_catalog_item_uuid
        LEFT JOIN product_catalog p
          ON p.tenant_id = sel.tenant_id
         AND p.id = lfp.product_id
        WHERE sel.tenant_id = :tenantId
          AND sel.is_selected = 1
        ORDER BY sel.selected_at DESC, sel.central_catalog_item_uuid ASC
        """
    )
    suspend fun listSelectedCentralCatalogLinks(
        tenantId: String
    ): List<SelectedCentralBlendLinkRow>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFormula(entity: PerfumeBlendFormulaEntity)

    @Update
    suspend fun updateFormula(entity: PerfumeBlendFormulaEntity): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFormulaVersion(entity: PerfumeBlendFormulaVersionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFormulaComponents(entities: List<PerfumeBlendFormulaComponentEntity>)

    @Query(
        """
        SELECT * FROM perfume_blend_formula
        WHERE tenant_id = :tenantId AND id = :formulaId
        LIMIT 1
        """
    )
    suspend fun getFormulaById(
        tenantId: String,
        formulaId: String
    ): PerfumeBlendFormulaEntity?

    @Query(
        """
        SELECT * FROM perfume_blend_formula
        WHERE tenant_id = :tenantId
          AND customer_id = :customerId
          AND (:includeArchived = 1 OR status = 'ACTIVE')
        ORDER BY CASE WHEN status = 'ACTIVE' THEN 0 ELSE 1 END ASC, updated_at DESC, id ASC
        """
    )
    suspend fun listFormulasForCustomer(
        tenantId: String,
        customerId: String,
        includeArchived: Int
    ): List<PerfumeBlendFormulaEntity>

    @Query(
        """
        SELECT * FROM perfume_blend_formula_version
        WHERE tenant_id = :tenantId AND idempotency_key = :idempotencyKey
        LIMIT 1
        """
    )
    suspend fun getVersionByIdempotencyKey(
        tenantId: String,
        idempotencyKey: String
    ): PerfumeBlendFormulaVersionEntity?

    @Query(
        """
        SELECT COALESCE(MAX(version_number), 0)
        FROM perfume_blend_formula_version
        WHERE tenant_id = :tenantId AND formula_id = :formulaId
        """
    )
    suspend fun getMaxVersionNumber(
        tenantId: String,
        formulaId: String
    ): Int

    @Query(
        """
        SELECT * FROM perfume_blend_formula_version
        WHERE tenant_id = :tenantId AND formula_id = :formulaId
        ORDER BY version_number DESC, id ASC
        """
    )
    suspend fun listVersionsForFormula(
        tenantId: String,
        formulaId: String
    ): List<PerfumeBlendFormulaVersionEntity>

    @Query(
        """
        SELECT * FROM perfume_blend_formula_version
        WHERE tenant_id = :tenantId AND formula_id IN (:formulaIds)
        ORDER BY formula_id ASC, version_number DESC
        """
    )
    suspend fun listVersionsForFormulas(
        tenantId: String,
        formulaIds: List<String>
    ): List<PerfumeBlendFormulaVersionEntity>

    @Query(
        """
        SELECT * FROM perfume_blend_formula_component
        WHERE tenant_id = :tenantId AND formula_version_id IN (:versionIds)
        ORDER BY formula_version_id ASC, component_order ASC, id ASC
        """
    )
    suspend fun listComponentsForVersions(
        tenantId: String,
        versionIds: List<String>
    ): List<PerfumeBlendFormulaComponentEntity>
}
