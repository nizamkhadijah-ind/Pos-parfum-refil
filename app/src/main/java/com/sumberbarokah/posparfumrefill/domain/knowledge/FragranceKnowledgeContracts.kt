package com.sumberbarokah.posparfumrefill.domain.knowledge

import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaCandidate
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode

/**
 * Kontrak repositori lokal read-only untuk IFF Local Fragrance Knowledge Engine.
 * Seluruh operasi berjalan offline, terindeks, lazy, dan dibatasi jumlah hasilnya.
 */
interface FragranceKnowledgeRepository {

    suspend fun getAvailabilityStatus(): KnowledgeEngineStatus

    suspend fun searchIngredients(
        query: String,
        odorFamily: String? = null,
        includeUnreviewed: Boolean = false,
        limit: Int = FragranceKnowledgeConstants.DEFAULT_PAGE_LIMIT,
        offset: Int = 0
    ): DomainResult<FragranceKnowledgePage>

    suspend fun getByOdorFamily(
        odorFamily: String,
        includeUnreviewed: Boolean = false,
        limit: Int = FragranceKnowledgeConstants.DEFAULT_PAGE_LIMIT,
        offset: Int = 0
    ): DomainResult<FragranceKnowledgePage>

    suspend fun getIngredientDetail(id: String): DomainResult<FragranceKnowledgeItemRecord?>

    suspend fun listOdorFamilies(
        limit: Int = FragranceKnowledgeConstants.MAX_PAGE_LIMIT
    ): DomainResult<List<String>>

    /**
     * Mengambil hanya record bahan baku IFF relevan (bounded, provenance lengkap, rights valid)
     * untuk konteks tambahan T21/T22 atau Gateway di masa depan. Tidak pernah dump seluruh dataset.
     */
    suspend fun retrieveContextForTerms(
        terms: List<String>,
        maxPerTerm: Int = 3,
        maxTotal: Int = FragranceKnowledgeConstants.MAX_CONTEXT_ITEMS
    ): DomainResult<FragranceKnowledgeContextRetrievalResult>

    fun close()
}

data class FragranceKnowledgeContextRetrievalResult(
    val contexts: List<FragranceKnowledgeContextItem>,
    val availability: KnowledgeAvailabilityStatus,
    val datasetVersion: String? = null,
    val statusMessage: String? = null
)

/**
 * Penjaga batas domain T21 dan T22 agar pengetahuan IFF tidak disalahgunakan:
 * - T21: tidak mengisi atau menimpa notes produk parfum jadi yang kosong.
 * - T22: tidak pernah diperlakukan sebagai referensi keselamatan essential oil.
 */
object FragranceKnowledgeDomainBoundary {

    fun attachToProductWithoutMutatingNotes(
        product: BlendAromaCandidate,
        retrieval: FragranceKnowledgeContextRetrievalResult
    ): T21RawMaterialKnowledgeAttachment {
        val legalContexts = retrieval.contexts.filter { ctx ->
            ctx.publisher.trim().equals(FragranceKnowledgeConstants.APPROVED_PUBLISHER, ignoreCase = true) &&
                ctx.edition.trim().contains(FragranceKnowledgeConstants.APPROVED_EDITION_TOKEN, ignoreCase = true) &&
                ctx.rightsStatus.isDistributableInAsset &&
                ctx.verificationStatus != KnowledgeVerificationStatus.UNREVIEWED
        }.map { ctx ->
            if (ctx.rightsStatus.allowsDescriptiveText) {
                ctx
            } else {
                ctx.copy(
                    olfactiveDescription = null,
                    perfumeryUsage = null,
                    noteImpact = null
                )
            }
        }
        return T21RawMaterialKnowledgeAttachment(
            product = product,
            rawMaterialContexts = legalContexts,
            availability = retrieval.availability,
            statusMessage = retrieval.statusMessage
        )
    }

    /**
     * Menolak keras penggunaan record IFF sebagai sumber keselamatan, dosis aman, atau status REVIEWED T22.
     */
    fun validateNotUsedAsEssentialOilSafetyReference(
        requestedPurpose: String,
        sourcePublisher: String
    ): DomainResult<Unit> {
        val cleanPublisher = sourcePublisher.trim()
        val normalizedPurpose = requestedPurpose.trim().lowercase()
        val isSafetyPurpose = normalizedPurpose in setOf(
            "safety",
            "safety_reference",
            "essential_oil_safety",
            "safe_dose",
            "dermal_limit",
            "inhalation_limit",
            "contraindication",
            "ifra",
            "sds"
        )
        if (cleanPublisher.equals(FragranceKnowledgeConstants.APPROVED_PUBLISHER, ignoreCase = true) && isSafetyPurpose) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Sumber IFF adalah referensi bahan baku fragrance dan dilarang digunakan sebagai sumber keselamatan essential oil.",
                retryable = false
            )
        }
        return DomainResult.Success(Unit)
    }

    fun toContextItem(record: FragranceKnowledgeItemRecord): FragranceKnowledgeContextItem? {
        if (!record.provenance.hasCompleteProvenanceForContext) return null
        if (record.provenance.verificationStatus == KnowledgeVerificationStatus.UNREVIEWED) return null
        val allowText = record.provenance.rightsStatus.allowsDescriptiveText
        return FragranceKnowledgeContextItem(
            itemId = record.id,
            sourceId = record.provenance.sourceId,
            publisher = record.provenance.publisher,
            documentTitle = record.provenance.documentTitle,
            edition = record.provenance.edition,
            datasetVersion = record.provenance.datasetVersion,
            locator = record.provenance.effectiveLocator,
            verificationStatus = record.provenance.verificationStatus,
            rightsStatus = record.provenance.rightsStatus,
            ingredientName = record.ingredientName,
            odorFamily = record.odorFamily,
            olfactiveDescription = if (allowText) record.olfactiveDescription else null,
            perfumeryUsage = if (allowText) record.perfumeryUsage else null,
            noteImpact = if (allowText) record.noteImpact else null,
            chemicalIdentity = record.chemicalIdentity,
            notFinishedPerfumeNote = true,
            notSafetySource = true
        )
    }
}
