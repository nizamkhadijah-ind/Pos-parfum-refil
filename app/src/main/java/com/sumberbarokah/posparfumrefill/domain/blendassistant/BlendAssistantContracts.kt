package com.sumberbarokah.posparfumrefill.domain.blendassistant

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

interface BlendAssistantRepository {

    suspend fun searchAvailableAromas(
        session: SessionContext,
        query: String,
        filter: BlendAromaFilter = BlendAromaFilter.ALL,
        limit: Int = BlendAssistantConstants.DEFAULT_SEARCH_LIMIT
    ): DomainResult<BlendAromaSearchResult>

    suspend fun listCustomerFormulas(
        session: SessionContext,
        customerId: String,
        includeArchived: Boolean = true
    ): DomainResult<List<BlendFormulaSummary>>

    suspend fun getFormulaDetail(
        session: SessionContext,
        formulaId: String
    ): DomainResult<BlendFormulaDetail>

    suspend fun createCustomerFormula(
        session: SessionContext,
        input: CreateBlendFormulaInput
    ): DomainResult<BlendFormulaDetail>

    suspend fun saveFormulaVersion(
        session: SessionContext,
        input: SaveBlendFormulaVersionInput
    ): DomainResult<BlendFormulaDetail>

    suspend fun setFormulaStatus(
        session: SessionContext,
        input: SetBlendFormulaStatusInput
    ): DomainResult<BlendFormulaDetail>
}
