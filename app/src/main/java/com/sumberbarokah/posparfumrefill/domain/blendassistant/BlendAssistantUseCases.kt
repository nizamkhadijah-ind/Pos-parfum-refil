package com.sumberbarokah.posparfumrefill.domain.blendassistant

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

class SearchBlendAromasUseCase(
    private val repository: BlendAssistantRepository
) {
    suspend operator fun invoke(
        session: SessionContext,
        query: String,
        filter: BlendAromaFilter = BlendAromaFilter.ALL,
        limit: Int = BlendAssistantConstants.DEFAULT_SEARCH_LIMIT
    ): DomainResult<BlendAromaSearchResult> =
        repository.searchAvailableAromas(
            session = session,
            query = query,
            filter = filter,
            limit = limit
        )
}

class ListCustomerBlendFormulasUseCase(
    private val repository: BlendAssistantRepository
) {
    suspend operator fun invoke(
        session: SessionContext,
        customerId: String,
        includeArchived: Boolean = true
    ): DomainResult<List<BlendFormulaSummary>> =
        repository.listCustomerFormulas(
            session = session,
            customerId = customerId,
            includeArchived = includeArchived
        )
}

class GetBlendFormulaDetailUseCase(
    private val repository: BlendAssistantRepository
) {
    suspend operator fun invoke(
        session: SessionContext,
        formulaId: String
    ): DomainResult<BlendFormulaDetail> =
        repository.getFormulaDetail(session = session, formulaId = formulaId)
}

class CreateBlendFormulaUseCase(
    private val repository: BlendAssistantRepository
) {
    suspend operator fun invoke(
        session: SessionContext,
        input: CreateBlendFormulaInput
    ): DomainResult<BlendFormulaDetail> =
        repository.createCustomerFormula(session = session, input = input)
}

class SaveBlendFormulaVersionUseCase(
    private val repository: BlendAssistantRepository
) {
    suspend operator fun invoke(
        session: SessionContext,
        input: SaveBlendFormulaVersionInput
    ): DomainResult<BlendFormulaDetail> =
        repository.saveFormulaVersion(session = session, input = input)
}

class SetBlendFormulaStatusUseCase(
    private val repository: BlendAssistantRepository
) {
    suspend operator fun invoke(
        session: SessionContext,
        input: SetBlendFormulaStatusInput
    ): DomainResult<BlendFormulaDetail> =
        repository.setFormulaStatus(session = session, input = input)
}
