package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilFormulaComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilFormulaEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilFormulaVersionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilIngredientEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilSafetyReferenceEntity

@Dao
interface EssentialOilDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertIngredient(entity: EssentialOilIngredientEntity)

    @Update
    suspend fun updateIngredient(entity: EssentialOilIngredientEntity): Int

    @Query(
        """
        SELECT * FROM essential_oil_ingredient
        WHERE tenant_id = :tenantId AND id = :ingredientId
        LIMIT 1
        """
    )
    suspend fun getIngredientById(
        tenantId: String,
        ingredientId: String
    ): EssentialOilIngredientEntity?

    @Query(
        """
        SELECT * FROM essential_oil_ingredient
        WHERE tenant_id = :tenantId AND id IN (:ingredientIds)
        """
    )
    suspend fun getIngredientsByIds(
        tenantId: String,
        ingredientIds: List<String>
    ): List<EssentialOilIngredientEntity>

    @Query(
        """
        SELECT * FROM essential_oil_ingredient
        WHERE tenant_id = :tenantId
          AND (:statusFilter IS NULL OR status = :statusFilter)
          AND (
            :hasQuery = 0
            OR LOWER(common_name) LIKE :likePattern ESCAPE '\'
            OR LOWER(COALESCE(botanical_name, '')) LIKE :likePattern ESCAPE '\'
            OR LOWER(COALESCE(inci_name, '')) LIKE :likePattern ESCAPE '\'
            OR LOWER(COALESCE(synonyms, '')) LIKE :likePattern ESCAPE '\'
          )
        ORDER BY CASE WHEN status = 'ACTIVE' THEN 0 ELSE 1 END ASC,
                 LOWER(common_name) ASC,
                 id ASC
        LIMIT :limit
        """
    )
    suspend fun listIngredients(
        tenantId: String,
        hasQuery: Int,
        likePattern: String,
        statusFilter: String?,
        limit: Int = 200
    ): List<EssentialOilIngredientEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSafetyReference(entity: EssentialOilSafetyReferenceEntity)

    @Update
    suspend fun updateSafetyReference(entity: EssentialOilSafetyReferenceEntity): Int

    @Query(
        """
        SELECT * FROM essential_oil_safety_reference
        WHERE tenant_id = :tenantId AND id = :referenceId
        LIMIT 1
        """
    )
    suspend fun getSafetyReferenceById(
        tenantId: String,
        referenceId: String
    ): EssentialOilSafetyReferenceEntity?

    @Query(
        """
        SELECT * FROM essential_oil_safety_reference
        WHERE tenant_id = :tenantId AND ingredient_id = :ingredientId
        ORDER BY updated_at DESC, id ASC
        """
    )
    suspend fun listSafetyReferencesForIngredient(
        tenantId: String,
        ingredientId: String
    ): List<EssentialOilSafetyReferenceEntity>

    @Query(
        """
        SELECT * FROM essential_oil_safety_reference
        WHERE tenant_id = :tenantId AND ingredient_id IN (:ingredientIds)
        ORDER BY ingredient_id ASC, updated_at DESC, id ASC
        """
    )
    suspend fun listSafetyReferencesForIngredients(
        tenantId: String,
        ingredientIds: List<String>
    ): List<EssentialOilSafetyReferenceEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFormula(entity: EssentialOilFormulaEntity)

    @Update
    suspend fun updateFormula(entity: EssentialOilFormulaEntity): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFormulaVersion(entity: EssentialOilFormulaVersionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFormulaComponents(entities: List<EssentialOilFormulaComponentEntity>)

    @Query(
        """
        SELECT * FROM essential_oil_formula
        WHERE tenant_id = :tenantId AND id = :formulaId
        LIMIT 1
        """
    )
    suspend fun getFormulaById(
        tenantId: String,
        formulaId: String
    ): EssentialOilFormulaEntity?

    @Query(
        """
        SELECT * FROM essential_oil_formula
        WHERE tenant_id = :tenantId
          AND (:statusFilter IS NULL OR status = :statusFilter)
          AND (
            :hasQuery = 0
            OR LOWER(formula_name) LIKE :likePattern ESCAPE '\'
            OR LOWER(COALESCE(intended_purpose, '')) LIKE :likePattern ESCAPE '\'
            OR LOWER(formula_type) LIKE :likePattern ESCAPE '\'
          )
        ORDER BY CASE WHEN status = 'ACTIVE' THEN 0 ELSE 1 END ASC,
                 updated_at DESC,
                 id ASC
        LIMIT :limit
        """
    )
    suspend fun listFormulas(
        tenantId: String,
        hasQuery: Int,
        likePattern: String,
        statusFilter: String?,
        limit: Int = 200
    ): List<EssentialOilFormulaEntity>

    @Query(
        """
        SELECT * FROM essential_oil_formula_version
        WHERE tenant_id = :tenantId AND idempotency_key = :idempotencyKey
        LIMIT 1
        """
    )
    suspend fun getVersionByIdempotencyKey(
        tenantId: String,
        idempotencyKey: String
    ): EssentialOilFormulaVersionEntity?

    @Query(
        """
        SELECT COALESCE(MAX(version_number), 0)
        FROM essential_oil_formula_version
        WHERE tenant_id = :tenantId AND formula_id = :formulaId
        """
    )
    suspend fun getMaxVersionNumber(
        tenantId: String,
        formulaId: String
    ): Int

    @Query(
        """
        SELECT * FROM essential_oil_formula_version
        WHERE tenant_id = :tenantId AND formula_id = :formulaId
        ORDER BY version_number DESC, id ASC
        """
    )
    suspend fun listVersionsForFormula(
        tenantId: String,
        formulaId: String
    ): List<EssentialOilFormulaVersionEntity>

    @Query(
        """
        SELECT * FROM essential_oil_formula_version
        WHERE tenant_id = :tenantId AND formula_id IN (:formulaIds)
        ORDER BY formula_id ASC, version_number DESC, id ASC
        """
    )
    suspend fun listVersionsForFormulas(
        tenantId: String,
        formulaIds: List<String>
    ): List<EssentialOilFormulaVersionEntity>

    @Query(
        """
        SELECT * FROM essential_oil_formula_component
        WHERE tenant_id = :tenantId AND formula_version_id IN (:versionIds)
        ORDER BY formula_version_id ASC, component_order ASC, id ASC
        """
    )
    suspend fun listComponentsForVersions(
        tenantId: String,
        versionIds: List<String>
    ): List<EssentialOilFormulaComponentEntity>
}
