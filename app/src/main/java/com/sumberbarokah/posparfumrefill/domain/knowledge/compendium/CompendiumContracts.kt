package com.sumberbarokah.posparfumrefill.domain.knowledge.compendium

import java.text.Normalizer
import java.util.Locale

/**
 * Kontrak repositori lokal read-only untuk Compendium fragrance orisinal proyek (T21/T22-KB).
 * Seluruh operasi berjalan offline, lazy, terbatas/dipaginasi, dan tanpa mutasi runtime.
 */
interface LocalFragranceCompendiumRepository {

    suspend fun searchKnowledgeMaterials(
        query: String,
        filters: KnowledgeSearchFilters = KnowledgeSearchFilters(),
        pageSize: Int = CompendiumConstants.DEFAULT_PAGE_SIZE,
        continuationKey: String? = null
    ): CompendiumResult<KnowledgeSearchPage>

    suspend fun getKnowledgeMaterialDetail(
        materialId: String
    ): CompendiumResult<KbMaterialDetail?>

    suspend fun getKnowledgeDatasetMetadata(): CompendiumResult<KbDatasetMetadata>

    fun close()
}

/**
 * Penjaga batas domain Compendium fragrance orisinal proyek:
 * - Menormalisasi nama/sinonim secara deterministik.
 * - Menolak sumber IFF dan sumber non-ALLOWED untuk konten rilis.
 * - Memastikan PubChem tidak diperlakukan sebagai bukti karakter olfaktori / odor family.
 * - Memastikan Compendium tidak dipakai untuk mengisi missing notes parfum jadi T21
 *   dan tidak dipakai sebagai sumber keselamatan essential oil T22.
 */
object CompendiumDomainBoundary {

    private val whitespaceRegex = Regex("\\s+")
    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val iffWordRegex = Regex("\\bIFF\\b", RegexOption.IGNORE_CASE)

    fun normalizeName(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val decomposed = Normalizer.normalize(trimmed, Normalizer.Form.NFKD)
        val withoutMarks = diacriticsRegex.replace(decomposed, "")
        return whitespaceRegex.replace(withoutMarks, " ").lowercase(Locale.ROOT)
    }

    fun isIffPublisher(publisherOrContributor: String): Boolean {
        val normalized = normalizeName(publisherOrContributor)
        return normalized.contains("international flavors & fragrances") ||
            normalized.contains("international flavors and fragrances") ||
            iffWordRegex.containsMatchIn(normalized)
    }

    fun isPubChemSource(source: KbSource): Boolean {
        val publisher = normalizeName(source.publisherOrContributor)
        val title = normalizeName(source.title)
        val url = normalizeName(source.sourceUrl.orEmpty())
        return publisher.contains("pubchem") ||
            title.contains("pubchem") ||
            url.contains("pubchem.ncbi.nlm.nih.gov")
    }

    fun hasMinimumProvenance(source: KbSource): Boolean {
        return source.sourceId.isNotBlank() &&
            source.publisherOrContributor.isNotBlank() &&
            source.title.isNotBlank() &&
            source.datasetOrEdition.isNotBlank() &&
            source.versionOrDate.isNotBlank() &&
            source.licenseName.isNotBlank() &&
            !source.reviewedAt.isNullOrBlank() &&
            (!source.sourceIdentifier.isNullOrBlank() || !source.sourceUrl.isNullOrBlank())
    }

    fun isSourceEligibleForRelease(source: KbSource): Boolean {
        return source.usageRightsStatus.allowsReleaseContent &&
            !isIffPublisher(source.publisherOrContributor) &&
            hasMinimumProvenance(source)
    }

    fun isEvidenceEligibleForClaim(
        claimType: CompendiumClaimType,
        evidence: KbClaimEvidence
    ): Boolean {
        if (evidence.locator.isBlank() || evidence.accessDate.isBlank()) return false
        if (!isSourceEligibleForRelease(evidence.source)) return false
        // PubChem boleh untuk identitas kimia, tetapi bukan bukti karakter aroma/odor family.
        if ((claimType == CompendiumClaimType.OLFACTORY_CHARACTER || claimType == CompendiumClaimType.ODOR_FAMILY) &&
            isPubChemSource(evidence.source)
        ) {
            return false
        }
        return true
    }

    fun filterEligibleEvidence(
        claimType: CompendiumClaimType,
        evidenceList: List<KbClaimEvidence>
    ): List<KbClaimEvidence> = evidenceList.filter { isEvidenceEligibleForClaim(claimType, it) }

    fun validateNotUsedAsEssentialOilSafetyReference(): CompendiumResult<Nothing> =
        CompendiumResult.Failure(
            code = CompendiumErrorCode.VALIDATION_ERROR,
            safeMessage = CompendiumConstants.ESSENTIAL_OIL_SAFETY_PROHIBITION,
            retryable = false
        )

    fun validateNotUsedToFillFinishedPerfumeNotes(): CompendiumResult<Nothing> =
        CompendiumResult.Failure(
            code = CompendiumErrorCode.VALIDATION_ERROR,
            safeMessage = CompendiumConstants.FINISHED_PERFUME_NOTES_PROHIBITION,
            retryable = false
        )
}
