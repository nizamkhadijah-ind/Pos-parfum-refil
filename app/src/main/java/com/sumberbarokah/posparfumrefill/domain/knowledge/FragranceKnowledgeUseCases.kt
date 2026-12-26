package com.sumberbarokah.posparfumrefill.domain.knowledge

import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaCandidate
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult

class GetFragranceKnowledgeStatusUseCase(
    private val repository: FragranceKnowledgeRepository
) {
    suspend operator fun invoke(): KnowledgeEngineStatus =
        repository.getAvailabilityStatus()
}

class SearchFragranceKnowledgeUseCase(
    private val repository: FragranceKnowledgeRepository
) {
    suspend operator fun invoke(
        query: String,
        odorFamily: String? = null,
        includeUnreviewed: Boolean = false,
        limit: Int = FragranceKnowledgeConstants.DEFAULT_PAGE_LIMIT,
        offset: Int = 0
    ): DomainResult<FragranceKnowledgePage> =
        repository.searchIngredients(
            query = query,
            odorFamily = odorFamily,
            includeUnreviewed = includeUnreviewed,
            limit = limit,
            offset = offset
        )
}

class GetFragranceKnowledgeDetailUseCase(
    private val repository: FragranceKnowledgeRepository
) {
    suspend operator fun invoke(id: String): DomainResult<FragranceKnowledgeItemRecord?> =
        repository.getIngredientDetail(id)
}

/**
 * Mengambil konteks bahan baku IFF untuk produk T21 yang dipilih berdasarkan istilah notes/keluarga aroma
 * yang benar-benar tercatat pada produk — TANPA pernah mengisi atau menimpa notes produk yang kosong.
 */
class RetrieveT21RawMaterialContextUseCase(
    private val repository: FragranceKnowledgeRepository
) {
    suspend operator fun invoke(
        product: BlendAromaCandidate,
        maxPerTerm: Int = 2,
        maxTotal: Int = 6
    ): DomainResult<T21RawMaterialKnowledgeAttachment> {
        val rawTerms = buildList {
            listOfNotNull(
                product.topNotes,
                product.middleNotes,
                product.baseNotes,
                product.overallNotes,
                product.fragranceFamily
            ).forEach { block ->
                block.split(',', ';', '/', '\n')
                    .map { it.trim() }
                    .filter { it.length >= 2 }
                    .forEach { add(it) }
            }
        }
            .distinctBy { it.lowercase() }
            .take(8)

        if (rawTerms.isEmpty()) {
            val status = repository.getAvailabilityStatus()
            return DomainResult.Success(
                T21RawMaterialKnowledgeAttachment(
                    product = product,
                    rawMaterialContexts = emptyList(),
                    availability = status.availability,
                    statusMessage = "Notes produk kosong; tidak ada istilah bahan baku untuk dicari dan notes kosong tidak diisi dari IFF."
                )
            )
        }

        return when (
            val retrieved = repository.retrieveContextForTerms(
                terms = rawTerms,
                maxPerTerm = maxPerTerm,
                maxTotal = maxTotal
            )
        ) {
            is DomainResult.Failure -> retrieved
            is DomainResult.Success -> DomainResult.Success(
                FragranceKnowledgeDomainBoundary.attachToProductWithoutMutatingNotes(
                    product = product,
                    retrieval = retrieved.data
                )
            )
        }
    }
}
