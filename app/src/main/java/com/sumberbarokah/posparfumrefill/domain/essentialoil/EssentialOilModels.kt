package com.sumberbarokah.posparfumrefill.domain.essentialoil

import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeContextItem
import com.sumberbarokah.posparfumrefill.domain.model.TenantId

object EssentialOilConstants {
    const val MODULE_ENABLED_METADATA_PREFIX = "essential_oil_module_enabled:"
    const val MIN_BLENDING_INGREDIENTS = 2
    const val MIN_LAYERING_INGREDIENTS = 1
    const val REQUIRED_PERCENTAGE_TOTAL = 100
    const val DEFAULT_SEARCH_LIMIT = 200

    const val MAX_COMMON_NAME_LENGTH = 120
    const val MAX_BOTANICAL_NAME_LENGTH = 150
    const val MAX_INCI_NAME_LENGTH = 150
    const val MAX_SYNONYMS_LENGTH = 250
    const val MAX_ORIGIN_INFO_LENGTH = 120
    const val MAX_PLANT_PART_LENGTH = 100
    const val MAX_EXTRACTION_METHOD_LENGTH = 100
    const val MAX_AROMA_CHARACTER_LENGTH = 250
    const val MAX_SUPPLIER_NAME_LENGTH = 120
    const val MAX_BRAND_NAME_LENGTH = 120
    const val MAX_NOTES_LENGTH = 500
    const val MAX_PUBLISHER_NAME_LENGTH = 150
    const val MAX_DOCUMENT_TITLE_LENGTH = 200
    const val MAX_DOCUMENT_VERSION_LENGTH = 60
    const val MAX_REFERENCE_LOCATOR_LENGTH = 200
    const val MAX_SOURCE_URL_LENGTH = 500
    const val MAX_FORMULA_NAME_LENGTH = 100
    const val MAX_INTENDED_PURPOSE_LENGTH = 200

    const val AUDIT_OBJECT_MODULE = "essential_oil_module"
    const val AUDIT_OBJECT_INGREDIENT = "essential_oil_ingredient"
    const val AUDIT_OBJECT_REFERENCE = "essential_oil_safety_reference"
    const val AUDIT_OBJECT_FORMULA = "essential_oil_formula"
    const val AUDIT_OBJECT_VERSION = "essential_oil_formula_version"

    const val AUDIT_ACTION_MODULE_ENABLED = "ESSENTIAL_OIL_MODULE_ENABLED"
    const val AUDIT_ACTION_MODULE_DISABLED = "ESSENTIAL_OIL_MODULE_DISABLED"
    const val AUDIT_ACTION_INGREDIENT_CREATED = "ESSENTIAL_OIL_INGREDIENT_CREATED"
    const val AUDIT_ACTION_INGREDIENT_UPDATED = "ESSENTIAL_OIL_INGREDIENT_UPDATED"
    const val AUDIT_ACTION_REFERENCE_ADDED = "ESSENTIAL_OIL_SAFETY_REFERENCE_ADDED"
    const val AUDIT_ACTION_REFERENCE_UPDATED = "ESSENTIAL_OIL_SAFETY_REFERENCE_UPDATED"
    const val AUDIT_ACTION_FORMULA_CREATED = "ESSENTIAL_OIL_FORMULA_CREATED"
    const val AUDIT_ACTION_VERSION_APPENDED = "ESSENTIAL_OIL_FORMULA_VERSION_APPENDED"
    const val AUDIT_ACTION_FORMULA_ARCHIVED = "ESSENTIAL_OIL_FORMULA_ARCHIVED"
    const val AUDIT_ACTION_FORMULA_REACTIVATED = "ESSENTIAL_OIL_FORMULA_REACTIVATED"

    const val REVIEWED_NON_CERTIFICATION_LABEL =
        "Ditinjau OWNER (Bukan Sertifikasi Keamanan)"

    const val UNVERIFIED_NOTICE_PREFIX =
        "BELUM DITINJAU / PERLU VERIFIKASI"

    const val EXPERIMENTAL_DISCLAIMER =
        "Catatan eksperimental internal: Formula essential oil ini tidak menghasilkan batas dosis aman, klaim aman untuk kulit, diagnosis, atau klaim terapeutik/medis. Status REVIEWED hanya menandakan tinjauan dokumen oleh OWNER."

    const val CLOUD_AI_DISABLED_NOTICE =
        "AI Gateway Cloud (T21/T22-GW) belum diaktifkan. Modul Essential Oil beroperasi penuh secara offline tanpa panggilan Gemini atau layanan AI eksternal."

    fun moduleMetadataKey(tenantId: TenantId): String =
        "$MODULE_ENABLED_METADATA_PREFIX${tenantId.value}"
}

enum class EssentialOilRecordStatus {
    ACTIVE,
    ARCHIVED
}

enum class EssentialOilSourceType(val displayLabel: String) {
    SUPPLIER_SDS("SDS Supplier"),
    SUPPLIER_TECHNICAL("Dokumen Teknis Supplier"),
    OFFICIAL_STANDARD("Standar Resmi"),
    OTHER("Sumber Lainnya")
}

enum class SafetyReviewStatus(val displayLabel: String) {
    INCOMPLETE("Belum Lengkap"),
    UNREVIEWED("Belum Ditinjau"),
    REVIEWED("Ditinjau OWNER (Bukan Sertifikasi)"),
    CONFLICT("Konflik Referensi")
}

enum class IngredientSafetySummaryStatus(val displayLabel: String) {
    NO_REFERENCE("Tanpa Referensi"),
    INCOMPLETE("Referensi Belum Lengkap"),
    UNREVIEWED("Belum Ditinjau"),
    CONFLICT("Konflik Referensi"),
    OWNER_REVIEWED_NOT_CERTIFIED("Ditinjau OWNER (Bukan Sertifikasi)")
}

enum class EssentialOilFormulaType(val displayLabel: String) {
    BLENDING("Blending"),
    LAYERING("Layering")
}

enum class ExposureContext(val displayLabel: String) {
    TOPICAL("Topikal (Catatan Konteks)"),
    INHALATION("Inhalasi"),
    DIFFUSION("Difusi Ruangan"),
    OTHER("Konteks Lainnya"),
    UNSPECIFIED("Belum Ditentukan")
}

data class EssentialOilModuleStatus(
    val tenantId: TenantId,
    val enabled: Boolean,
    val updatedAtEpochMillis: Long? = null,
    val cloudAiAvailable: Boolean = false,
    val cloudAiNotice: String = EssentialOilConstants.CLOUD_AI_DISABLED_NOTICE
)

data class EssentialOilSafetyReferenceRecord(
    val id: String,
    val tenantId: TenantId,
    val ingredientId: String,
    val sourceType: EssentialOilSourceType,
    val publisherName: String,
    val documentTitle: String,
    val documentVersion: String?,
    val publishedAtEpochMillis: Long?,
    val reviewedAtEpochMillis: Long?,
    val referenceLocator: String?,
    val sourceUrl: String?,
    val reviewStatus: SafetyReviewStatus,
    val reviewNotes: String?,
    val createdBy: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val completenessWarnings: List<String> = emptyList()
) {
    val requiresWarning: Boolean
        get() = reviewStatus != SafetyReviewStatus.REVIEWED || completenessWarnings.isNotEmpty()
}

data class EssentialOilIngredientSafetyAssessment(
    val summaryStatus: IngredientSafetySummaryStatus,
    val referenceCount: Int,
    val reviewedCount: Int,
    val hasWarning: Boolean,
    val warnings: List<String>,
    val primaryReferenceSummary: String?
)

data class EssentialOilIngredientSummary(
    val id: String,
    val tenantId: TenantId,
    val commonName: String,
    val botanicalName: String?,
    val inciName: String?,
    val synonyms: String?,
    val originInfo: String?,
    val plantPart: String?,
    val extractionMethod: String?,
    val aromaCharacter: String?,
    val supplierName: String?,
    val brandName: String?,
    val ingredientNotes: String?,
    val status: EssentialOilRecordStatus,
    val safetyAssessment: EssentialOilIngredientSafetyAssessment,
    val createdBy: String,
    val updatedBy: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

data class EssentialOilIngredientDetail(
    val ingredient: EssentialOilIngredientSummary,
    val references: List<EssentialOilSafetyReferenceRecord>
)

data class EssentialOilFormulaComponentInput(
    val ingredientId: String,
    val percentage: Int? = null
)

data class EssentialOilValidatedComponent(
    val componentOrder: Int,
    val ingredientId: String,
    val percentage: Int?,
    val calculatedVolumeMl: Int?,
    val floorMl: Int? = null,
    val remainderNumerator: Int? = null
)

data class EssentialOilFormulaComponentSnapshot(
    val id: String,
    val componentOrder: Int,
    val ingredientId: String,
    val commonNameSnapshot: String,
    val botanicalNameSnapshot: String?,
    val inciNameSnapshot: String?,
    val originInfoSnapshot: String?,
    val plantPartSnapshot: String?,
    val extractionMethodSnapshot: String?,
    val aromaCharacterSnapshot: String?,
    val percentage: Int?,
    val calculatedVolumeMl: Int?,
    val safetyStatusSnapshot: IngredientSafetySummaryStatus,
    val safetyReferenceSnapshot: String?
)

data class EssentialOilFormulaVersionRecord(
    val id: String,
    val formulaId: String,
    val versionNumber: Int,
    val formulaNameSnapshot: String,
    val formulaTypeSnapshot: EssentialOilFormulaType,
    val intendedPurposeSnapshot: String?,
    val exposureContextSnapshot: ExposureContext,
    val targetTotalMl: Int?,
    val formulaNotes: String?,
    val testNotes: String?,
    val safetyNoticeSnapshot: String,
    val createdBy: String,
    val createdAtEpochMillis: Long,
    val components: List<EssentialOilFormulaComponentSnapshot>
)

data class EssentialOilFormulaSummary(
    val id: String,
    val tenantId: TenantId,
    val formulaName: String,
    val formulaType: EssentialOilFormulaType,
    val intendedPurpose: String?,
    val exposureContext: ExposureContext,
    val status: EssentialOilRecordStatus,
    val latestVersionNumber: Int,
    val latestTargetTotalMl: Int?,
    val latestCompositionPreview: String,
    val hasSafetyWarning: Boolean,
    val latestSafetyNoticeSnapshot: String,
    val createdBy: String,
    val updatedBy: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

data class EssentialOilFormulaDetail(
    val summary: EssentialOilFormulaSummary,
    val versions: List<EssentialOilFormulaVersionRecord>
)

data class CreateEssentialOilIngredientInput(
    val commonName: String,
    val botanicalName: String? = null,
    val inciName: String? = null,
    val synonyms: String? = null,
    val originInfo: String? = null,
    val plantPart: String? = null,
    val extractionMethod: String? = null,
    val aromaCharacter: String? = null,
    val supplierName: String? = null,
    val brandName: String? = null,
    val ingredientNotes: String? = null
)

data class UpdateEssentialOilIngredientInput(
    val ingredientId: String,
    val commonName: String,
    val botanicalName: String? = null,
    val inciName: String? = null,
    val synonyms: String? = null,
    val originInfo: String? = null,
    val plantPart: String? = null,
    val extractionMethod: String? = null,
    val aromaCharacter: String? = null,
    val supplierName: String? = null,
    val brandName: String? = null,
    val ingredientNotes: String? = null,
    val status: EssentialOilRecordStatus = EssentialOilRecordStatus.ACTIVE
)

data class AddEssentialOilSafetyReferenceInput(
    val ingredientId: String,
    val sourceType: EssentialOilSourceType,
    val publisherName: String,
    val documentTitle: String,
    val documentVersion: String? = null,
    val publishedAtEpochMillis: Long? = null,
    val reviewedAtEpochMillis: Long? = null,
    val referenceLocator: String? = null,
    val sourceUrl: String? = null,
    val reviewStatus: SafetyReviewStatus = SafetyReviewStatus.UNREVIEWED,
    val reviewNotes: String? = null
)

data class UpdateEssentialOilSafetyReferenceInput(
    val referenceId: String,
    val sourceType: EssentialOilSourceType,
    val publisherName: String,
    val documentTitle: String,
    val documentVersion: String? = null,
    val publishedAtEpochMillis: Long? = null,
    val reviewedAtEpochMillis: Long? = null,
    val referenceLocator: String? = null,
    val sourceUrl: String? = null,
    val reviewStatus: SafetyReviewStatus,
    val reviewNotes: String? = null
)

data class CreateEssentialOilFormulaInput(
    val formulaName: String,
    val formulaType: EssentialOilFormulaType,
    val intendedPurpose: String? = null,
    val exposureContext: ExposureContext = ExposureContext.UNSPECIFIED,
    val targetTotalMl: Int? = null,
    val formulaNotes: String? = null,
    val testNotes: String? = null,
    val components: List<EssentialOilFormulaComponentInput>,
    val idempotencyKey: String
)

data class CreateEssentialOilFormulaVersionInput(
    val formulaId: String,
    val formulaName: String,
    val intendedPurpose: String? = null,
    val exposureContext: ExposureContext = ExposureContext.UNSPECIFIED,
    val targetTotalMl: Int? = null,
    val formulaNotes: String? = null,
    val testNotes: String? = null,
    val components: List<EssentialOilFormulaComponentInput>,
    val idempotencyKey: String
)

data class SetEssentialOilFormulaStatusInput(
    val formulaId: String,
    val status: EssentialOilRecordStatus
)

data class EssentialOilFormulaDraftValidationInput(
    val formulaName: String,
    val formulaType: EssentialOilFormulaType,
    val intendedPurpose: String? = null,
    val exposureContext: ExposureContext = ExposureContext.UNSPECIFIED,
    val targetTotalMl: Int? = null,
    val formulaNotes: String? = null,
    val testNotes: String? = null,
    val components: List<EssentialOilFormulaComponentInput>
)

data class EssentialOilFormulaDraftValidationResult(
    val formulaType: EssentialOilFormulaType,
    val validatedComponents: List<EssentialOilValidatedComponent>,
    val safetyWarnings: List<String>,
    val experimentalDisclaimer: String = EssentialOilConstants.EXPERIMENTAL_DISCLAIMER
)

/**
 * Kontrak batas data AI Cloud untuk T22 masa depan (`POST /v1/ai/essential-oil/blend`).
 * Tidak melakukan panggilan jaringan/Gemini pada fase fondasi lokal ini.
 * Memastikan tidak pernah memuat PII pelanggan, transaksi POS, stok, harga, HPP,
 * ataupun menjadikan IFF fragrance knowledge sebagai referensi keselamatan.
 */
data class EssentialOilAiReferenceSummary(
    val sourceType: EssentialOilSourceType,
    val publisherName: String,
    val documentTitle: String,
    val documentVersion: String?,
    val referenceLocator: String?,
    val reviewStatus: SafetyReviewStatus
)

data class EssentialOilAiIngredientPayload(
    val ingredientId: String,
    val commonName: String,
    val botanicalName: String?,
    val inciName: String?,
    val plantPart: String?,
    val extractionMethod: String?,
    val aromaCharacter: String?,
    val safetySummaryStatus: IngredientSafetySummaryStatus,
    val references: List<EssentialOilAiReferenceSummary>
)

data class EssentialOilAiContextBoundary(
    val requestId: String,
    val exposureContext: ExposureContext,
    val intendedPurpose: String?,
    val selectedIngredients: List<EssentialOilAiIngredientPayload>,
    val safetyWarnings: List<String>,
    val optionalFragranceKnowledgeContexts: List<FragranceKnowledgeContextItem> = emptyList(),
    val cloudGatewayReady: Boolean = false,
    val boundaryNotice: String = EssentialOilConstants.CLOUD_AI_DISABLED_NOTICE,
    val disclaimer: String = EssentialOilConstants.EXPERIMENTAL_DISCLAIMER
)
