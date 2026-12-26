package com.sumberbarokah.posparfumrefill.domain.blendassistant

import com.sumberbarokah.posparfumrefill.domain.model.TenantId

object BlendAssistantConstants {
    const val MIN_AROMAS = 2
    const val REQUIRED_PERCENTAGE_TOTAL = 100
    const val MAX_FORMULA_NAME_LENGTH = 100
    const val MAX_TEST_NOTES_LENGTH = 500
    const val DEFAULT_SEARCH_LIMIT = 100

    const val AUDIT_OBJECT_FORMULA = "perfume_blend_formula"
    const val AUDIT_OBJECT_VERSION = "perfume_blend_formula_version"

    const val AUDIT_ACTION_FORMULA_CREATED = "BLEND_FORMULA_CREATED"
    const val AUDIT_ACTION_VERSION_APPENDED = "BLEND_FORMULA_VERSION_APPENDED"
    const val AUDIT_ACTION_FORMULA_ARCHIVED = "BLEND_FORMULA_ARCHIVED"
    const val AUDIT_ACTION_FORMULA_REACTIVATED = "BLEND_FORMULA_REACTIVATED"

    /**
     * Catatan disclaimer eksperimental wajib tanpa klaim keamanan, alergi, kesehatan,
     * dermatologis, maupun efek terapeutik apa pun.
     */
    const val EXPERIMENTAL_DISCLAIMER =
        "Catatan eksperimental: Formula ini merupakan rancangan komposisi aroma untuk konsultasi dan pengujian internal. Tidak memuat jaminan keamanan kulit, bebas alergi, ataupun klaim kesehatan dan efek terapeutik."
}

enum class BlendSourceType {
    LOCAL_PRODUCT,
    CENTRAL_CATALOG
}

enum class BlendAromaFilter {
    ALL,
    LOCAL_PRODUCT,
    CENTRAL_CATALOG
}

enum class BlendFormulaStatus {
    ACTIVE,
    ARCHIVED
}

data class BlendAromaCandidate(
    val sourceType: BlendSourceType,
    val productId: String?,
    val centralCatalogItemId: String?,
    val aromaName: String,
    val brand: String?,
    val gender: String?,
    val fragranceFamily: String?,
    val topNotes: String?,
    val middleNotes: String?,
    val baseNotes: String?,
    val overallNotes: String?
) {
    val identityKey: String
        get() = when (sourceType) {
            BlendSourceType.LOCAL_PRODUCT -> "LOCAL:${productId.orEmpty()}"
            BlendSourceType.CENTRAL_CATALOG -> "CENTRAL:${centralCatalogItemId.orEmpty()}"
        }

    val hasAnyNotes: Boolean
        get() = !fragranceFamily.isNullOrBlank() ||
            !topNotes.isNullOrBlank() ||
            !middleNotes.isNullOrBlank() ||
            !baseNotes.isNullOrBlank() ||
            !overallNotes.isNullOrBlank()
}

data class BlendAromaSearchResult(
    val candidates: List<BlendAromaCandidate>,
    val centralCatalogAvailable: Boolean,
    val centralCatalogNotice: String? = null
)

data class BlendComponentInput(
    val sourceType: BlendSourceType,
    val productId: String? = null,
    val centralCatalogItemId: String? = null,
    val percentage: Int
)

data class BlendAllocatedComponent(
    val componentOrder: Int,
    val sourceType: BlendSourceType,
    val productId: String?,
    val centralCatalogItemId: String?,
    val percentage: Int,
    val calculatedMl: Int?,
    val floorMl: Int? = null,
    val remainderNumerator: Int? = null
)

data class BlendFormulaComponentSnapshot(
    val id: String,
    val componentOrder: Int,
    val sourceType: BlendSourceType,
    val productId: String?,
    val centralCatalogItemId: String?,
    val aromaNameSnapshot: String,
    val brandSnapshot: String?,
    val fragranceFamilySnapshot: String?,
    val topNotesSnapshot: String?,
    val middleNotesSnapshot: String?,
    val baseNotesSnapshot: String?,
    val overallNotesSnapshot: String?,
    val percentage: Int,
    val calculatedMl: Int?
)

data class BlendFormulaVersionRecord(
    val id: String,
    val formulaId: String,
    val versionNumber: Int,
    val formulaNameSnapshot: String,
    val targetTotalMl: Int?,
    val testNotes: String?,
    val experimentDisclaimerSnapshot: String,
    val createdBy: String,
    val createdAtEpochMillis: Long,
    val components: List<BlendFormulaComponentSnapshot>
)

data class BlendFormulaSummary(
    val id: String,
    val tenantId: TenantId,
    val customerId: String,
    val customerMemberNumber: String,
    val customerName: String,
    val formulaName: String,
    val status: BlendFormulaStatus,
    val latestVersionNumber: Int,
    val latestTargetTotalMl: Int?,
    val latestAromaPreview: String,
    val updatedAtEpochMillis: Long,
    val createdAtEpochMillis: Long
)

data class BlendFormulaDetail(
    val summary: BlendFormulaSummary,
    val versions: List<BlendFormulaVersionRecord>
)

data class CreateBlendFormulaInput(
    val customerId: String,
    val formulaName: String,
    val targetTotalMl: Int? = null,
    val testNotes: String? = null,
    val components: List<BlendComponentInput>,
    val idempotencyKey: String
)

data class SaveBlendFormulaVersionInput(
    val formulaId: String,
    val formulaName: String,
    val targetTotalMl: Int? = null,
    val testNotes: String? = null,
    val components: List<BlendComponentInput>,
    val idempotencyKey: String
)

data class SetBlendFormulaStatusInput(
    val formulaId: String,
    val status: BlendFormulaStatus
)
