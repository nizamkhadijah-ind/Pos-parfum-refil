package com.sumberbarokah.posparfumrefill.domain.knowledge

import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaCandidate

object FragranceKnowledgeConstants {
    const val APPROVED_PUBLISHER = "IFF"
    const val APPROVED_DOCUMENT_TITLE = "Fragrance Ingredients Perfumer’s Compendium"
    const val APPROVED_EDITION_TOKEN = "14th"
    const val DEFAULT_PAGE_LIMIT = 20
    const val MAX_PAGE_LIMIT = 50
    const val MAX_CONTEXT_ITEMS = 10

    const val RAW_MATERIAL_DISCLAIMER =
        "Referensi bahan baku fragrance (IFF 14th Edition): bukan katalog parfum jadi, tidak menggantikan notes produk yang kosong, dan bukan sumber keselamatan essential oil."
}

enum class KnowledgeRightsStatus {
    PENDING_REVIEW,
    METADATA_ONLY,
    LICENSED_FOR_DISTRIBUTION,
    PUBLIC_FACTS_ONLY,
    NOT_ALLOWED;

    val isDistributableInAsset: Boolean
        get() = this == LICENSED_FOR_DISTRIBUTION || this == PUBLIC_FACTS_ONLY || this == METADATA_ONLY

    val allowsDescriptiveText: Boolean
        get() = this == LICENSED_FOR_DISTRIBUTION || this == PUBLIC_FACTS_ONLY

    companion object {
        fun fromDb(raw: String): KnowledgeRightsStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class KnowledgeVerificationStatus {
    UNREVIEWED,
    VERIFIED,
    CONFLICT,
    INCOMPLETE;

    companion object {
        fun fromDb(raw: String): KnowledgeVerificationStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class KnowledgeAvailabilityStatus {
    READY,
    ASSET_NOT_BUNDLED,
    DATASET_VERSION_MISMATCH,
    ASSET_CORRUPT
}

data class KnowledgeEngineStatus(
    val availability: KnowledgeAvailabilityStatus,
    val datasetVersion: String? = null,
    val distributableItemCount: Int = 0,
    val message: String? = null
)

data class KnowledgeProvenance(
    val sourceId: String,
    val publisher: String,
    val documentTitle: String,
    val edition: String,
    val sourceVersion: String?,
    val sourceLocator: String?,
    val itemLocator: String?,
    val datasetVersion: String,
    val reviewedAtEpochMillis: Long?,
    val rightsStatus: KnowledgeRightsStatus,
    val verificationStatus: KnowledgeVerificationStatus
) {
    val effectiveLocator: String?
        get() = itemLocator?.trim()?.takeIf { it.isNotEmpty() }
            ?: sourceLocator?.trim()?.takeIf { it.isNotEmpty() }

    val isApprovedSingleSource: Boolean
        get() = publisher.trim().equals(FragranceKnowledgeConstants.APPROVED_PUBLISHER, ignoreCase = true) &&
            edition.trim().contains(FragranceKnowledgeConstants.APPROVED_EDITION_TOKEN, ignoreCase = true)

    val hasCompleteProvenanceForContext: Boolean
        get() = sourceId.isNotBlank() &&
            publisher.isNotBlank() &&
            documentTitle.isNotBlank() &&
            edition.isNotBlank() &&
            datasetVersion.isNotBlank() &&
            isApprovedSingleSource &&
            rightsStatus.isDistributableInAsset
}

data class FragranceKnowledgeItemRecord(
    val id: String,
    val ingredientName: String,
    val synonyms: List<String>,
    val olfactiveDescription: String?,
    val odorFamily: String?,
    val perfumeryUsage: String?,
    val noteImpact: String?,
    val chemicalIdentity: String?,
    val recordVersion: Int,
    val provenance: KnowledgeProvenance
) {
    val hasConflict: Boolean
        get() = provenance.verificationStatus == KnowledgeVerificationStatus.CONFLICT

    val isIncomplete: Boolean
        get() = provenance.verificationStatus == KnowledgeVerificationStatus.INCOMPLETE

    val disclaimer: String
        get() = FragranceKnowledgeConstants.RAW_MATERIAL_DISCLAIMER
}

data class FragranceKnowledgePage(
    val items: List<FragranceKnowledgeItemRecord>,
    val limit: Int,
    val offset: Int,
    val hasMore: Boolean,
    val datasetVersion: String?,
    val availability: KnowledgeAvailabilityStatus,
    val statusMessage: String? = null
)

/**
 * Konteks bahan baku fragrance yang siap dikirim secara terbatas dengan provenance lengkap
 * (docs/05-API-CONTRACT.md Addendum Retrieval IFF).
 */
data class FragranceKnowledgeContextItem(
    val itemId: String,
    val sourceId: String,
    val publisher: String,
    val documentTitle: String,
    val edition: String,
    val datasetVersion: String,
    val locator: String?,
    val verificationStatus: KnowledgeVerificationStatus,
    val rightsStatus: KnowledgeRightsStatus,
    val ingredientName: String,
    val odorFamily: String?,
    val olfactiveDescription: String?,
    val perfumeryUsage: String?,
    val noteImpact: String?,
    val chemicalIdentity: String?,
    val notFinishedPerfumeNote: Boolean = true,
    val notSafetySource: Boolean = true
)

/**
 * Hasil keterikatan konteks bahan baku IFF pada item produk T21.
 * Produk parfum jadi tetap utuh: field notes kosong tidak pernah ditimpa/diisi dari IFF.
 */
data class T21RawMaterialKnowledgeAttachment(
    val product: BlendAromaCandidate,
    val rawMaterialContexts: List<FragranceKnowledgeContextItem>,
    val availability: KnowledgeAvailabilityStatus,
    val statusMessage: String? = null
) {
    val isProductNotesUntouched: Boolean
        get() = true
}
