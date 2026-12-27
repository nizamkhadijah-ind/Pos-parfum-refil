package com.sumberbarokah.posparfumrefill.domain.knowledge.compendium

/**
 * Use case `SearchKnowledgeMaterials` sesuai docs/05-API-CONTRACT.md Addendum T21/T22-KB.
 */
class SearchKnowledgeMaterialsUseCase(
    private val repository: LocalFragranceCompendiumRepository
) {
    suspend operator fun invoke(
        query: String,
        filters: KnowledgeSearchFilters = KnowledgeSearchFilters(),
        pageSize: Int = CompendiumConstants.DEFAULT_PAGE_SIZE,
        continuationKey: String? = null
    ): CompendiumResult<KnowledgeSearchPage> {
        val cleanQuery = query.trim()
        if (cleanQuery.length > CompendiumConstants.MAX_QUERY_LENGTH) {
            return CompendiumResult.Failure(
                code = CompendiumErrorCode.VALIDATION_ERROR,
                safeMessage = "Panjang kata kunci pencarian melebihi batas ${CompendiumConstants.MAX_QUERY_LENGTH} karakter.",
                retryable = false
            )
        }
        return repository.searchKnowledgeMaterials(
            query = cleanQuery,
            filters = filters,
            pageSize = pageSize.coerceIn(1, CompendiumConstants.MAX_PAGE_SIZE),
            continuationKey = continuationKey
        )
    }
}

/**
 * Use case `GetKnowledgeMaterialDetail` sesuai docs/05-API-CONTRACT.md Addendum T21/T22-KB.
 */
class GetKnowledgeMaterialDetailUseCase(
    private val repository: LocalFragranceCompendiumRepository
) {
    suspend operator fun invoke(materialId: String): CompendiumResult<KbMaterialDetail?> {
        val cleanId = materialId.trim()
        if (cleanId.isEmpty()) {
            return CompendiumResult.Failure(
                code = CompendiumErrorCode.VALIDATION_ERROR,
                safeMessage = "material_id wajib diisi.",
                retryable = false
            )
        }
        return repository.getKnowledgeMaterialDetail(cleanId)
    }
}

/**
 * Use case `GetKnowledgeDatasetMetadata` sesuai docs/05-API-CONTRACT.md Addendum T21/T22-KB.
 */
class GetKnowledgeDatasetMetadataUseCase(
    private val repository: LocalFragranceCompendiumRepository
) {
    suspend operator fun invoke(): CompendiumResult<KbDatasetMetadata> =
        repository.getKnowledgeDatasetMetadata()
}
