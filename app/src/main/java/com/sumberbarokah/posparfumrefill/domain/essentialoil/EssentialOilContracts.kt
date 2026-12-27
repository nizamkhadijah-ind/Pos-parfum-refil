package com.sumberbarokah.posparfumrefill.domain.essentialoil

import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeContextItem
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Kontrak repositori T22 Essential Oil Assistant.
 * Seluruh operasi (kecuali pengecekan & toggle status modul OWNER) mewajibkan:
 * - Sesi OWNER terautentikasi aktif pada tenant yang sama
 * - Modul T22 aktif untuk tenant tersebut
 * - Berjalan sepenuhnya offline dan terisolasi dari POS, inventori, dan harga.
 */
interface EssentialOilRepository {

    suspend fun getModuleStatus(
        session: SessionContext
    ): DomainResult<EssentialOilModuleStatus>

    suspend fun setModuleEnabled(
        session: SessionContext,
        enabled: Boolean
    ): DomainResult<EssentialOilModuleStatus>

    suspend fun createIngredient(
        session: SessionContext,
        input: CreateEssentialOilIngredientInput
    ): DomainResult<EssentialOilIngredientDetail>

    suspend fun updateIngredient(
        session: SessionContext,
        input: UpdateEssentialOilIngredientInput
    ): DomainResult<EssentialOilIngredientDetail>

    suspend fun listIngredients(
        session: SessionContext,
        query: String = "",
        statusFilter: EssentialOilRecordStatus? = null,
        limit: Int = EssentialOilConstants.DEFAULT_SEARCH_LIMIT
    ): DomainResult<List<EssentialOilIngredientSummary>>

    suspend fun getIngredientDetail(
        session: SessionContext,
        ingredientId: String
    ): DomainResult<EssentialOilIngredientDetail>

    suspend fun addSafetyReference(
        session: SessionContext,
        input: AddEssentialOilSafetyReferenceInput
    ): DomainResult<EssentialOilSafetyReferenceRecord>

    suspend fun updateSafetyReference(
        session: SessionContext,
        input: UpdateEssentialOilSafetyReferenceInput
    ): DomainResult<EssentialOilSafetyReferenceRecord>

    suspend fun listSafetyReferences(
        session: SessionContext,
        ingredientId: String
    ): DomainResult<List<EssentialOilSafetyReferenceRecord>>

    suspend fun saveFormula(
        session: SessionContext,
        input: CreateEssentialOilFormulaInput
    ): DomainResult<EssentialOilFormulaDetail>

    suspend fun createFormulaVersion(
        session: SessionContext,
        input: CreateEssentialOilFormulaVersionInput
    ): DomainResult<EssentialOilFormulaDetail>

    suspend fun listFormulas(
        session: SessionContext,
        query: String = "",
        statusFilter: EssentialOilRecordStatus? = null,
        limit: Int = EssentialOilConstants.DEFAULT_SEARCH_LIMIT
    ): DomainResult<List<EssentialOilFormulaSummary>>

    suspend fun getFormulaDetail(
        session: SessionContext,
        formulaId: String
    ): DomainResult<EssentialOilFormulaDetail>

    suspend fun setFormulaStatus(
        session: SessionContext,
        input: SetEssentialOilFormulaStatusInput
    ): DomainResult<EssentialOilFormulaSummary>

    suspend fun prepareAiContextBoundary(
        session: SessionContext,
        requestId: String,
        ingredientIds: List<String>,
        exposureContext: ExposureContext,
        intendedPurpose: String? = null,
        optionalFragranceKnowledgeContexts: List<FragranceKnowledgeContextItem> = emptyList()
    ): DomainResult<EssentialOilAiContextBoundary>
}
