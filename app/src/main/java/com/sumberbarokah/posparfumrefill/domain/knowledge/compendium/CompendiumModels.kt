package com.sumberbarokah.posparfumrefill.domain.knowledge.compendium

/**
 * Konstanta resmi untuk Local Fragrance Compendium (T21/T22-KB).
 * Compendium adalah karya pengetahuan orisinal milik proyek:
 * bukan dataset IFF, bukan ekstraksi compendium pihak lain, bukan katalog parfum jadi,
 * dan bukan sumber keselamatan essential oil.
 */
object CompendiumConstants {
    const val SCHEMA_VERSION = 1
    const val DEFAULT_DATASET_ID = "pos-parfum-fragrance-compendium"
    const val DEFAULT_PAGE_SIZE = 20
    const val MAX_PAGE_SIZE = 50
    const val MAX_QUERY_LENGTH = 100

    const val ASSET_DIRECTORY = "fragrance_compendium"
    const val ASSET_DB_FILE = "fragrance_compendium.db"
    const val ASSET_META_FILE = "fragrance_compendium_meta.json"
    const val ASSET_DB_PATH = "$ASSET_DIRECTORY/$ASSET_DB_FILE"
    const val ASSET_META_PATH = "$ASSET_DIRECTORY/$ASSET_META_FILE"
    const val DATABASE_NAME = "fragrance_compendium.db"

    const val RAW_MATERIAL_DISCLAIMER =
        "Referensi Compendium bahan baku fragrance orisinal proyek: bukan katalog parfum jadi, tidak menggantikan notes produk yang kosong, dan bukan sumber keselamatan essential oil."

    const val ESSENTIAL_OIL_SAFETY_PROHIBITION =
        "Compendium fragrance tidak boleh digunakan sebagai referensi keselamatan essential oil, dosis aman, batas paparan, atau klaim terapeutik."

    const val FINISHED_PERFUME_NOTES_PROHIBITION =
        "Notes parfum jadi T21 tetap berasal dari katalog produk. Missing notes tidak boleh diisi dari Compendium."
}

enum class CompendiumReleaseStatus {
    EMPTY_DRAFT,
    DRAFT,
    INTERNAL_REVIEW,
    RELEASED;

    companion object {
        fun fromDb(raw: String): CompendiumReleaseStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class CompendiumMaterialType {
    NATURAL_EXTRACT,
    AROMA_CHEMICAL,
    ACCORD_CONCEPT,
    RESINOID_OR_ABSOLUTE,
    OTHER;

    companion object {
        fun fromDb(raw: String): CompendiumMaterialType? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class CompendiumChemicalIdentityStatus {
    VERIFIED,
    INCOMPLETE,
    CONFLICT,
    UNKNOWN;

    companion object {
        fun fromDb(raw: String): CompendiumChemicalIdentityStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class CompendiumRecordStatus {
    ACTIVE,
    DRAFT,
    INCOMPLETE,
    CONFLICT,
    ARCHIVED;

    companion object {
        fun fromDb(raw: String): CompendiumRecordStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class CompendiumNameType {
    PREFERRED,
    SYNONYM,
    INCI,
    BOTANICAL,
    IUPAC,
    COMMON,
    LOCAL_NAME;

    companion object {
        fun fromDb(raw: String): CompendiumNameType? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Sesuai docs/03-DATABASE-SCHEMA.md Addendum T21/T22-KB:
 * claim_type minimal membedakan CHEMICAL_IDENTITY, OLFACTORY_CHARACTER,
 * ODOR_FAMILY, PERFUMERY_FUNCTION, dan OTHER.
 */
enum class CompendiumClaimType {
    CHEMICAL_IDENTITY,
    OLFACTORY_CHARACTER,
    ODOR_FAMILY,
    PERFUMERY_FUNCTION,
    OTHER;

    companion object {
        fun fromDb(raw: String): CompendiumClaimType? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Status klaim sesuai schema. CONFLICT dan INCOMPLETE wajib ditampilkan eksplisit.
 */
enum class CompendiumClaimStatus {
    VERIFIED,
    INCOMPLETE,
    CONFLICT,
    UNREVIEWED;

    companion object {
        fun fromDb(raw: String): CompendiumClaimStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Hak penggunaan sumber sesuai docs/03-DATABASE-SCHEMA.md Addendum T21/T22-KB.
 * Hanya ALLOWED yang boleh menyumbang konten ke asset rilis.
 */
enum class CompendiumUsageRightsStatus {
    ALLOWED,
    METADATA_ONLY,
    PENDING_REVIEW,
    NOT_ALLOWED;

    val allowsReleaseContent: Boolean
        get() = this == ALLOWED

    companion object {
        fun fromDb(raw: String): CompendiumUsageRightsStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class CompendiumVerificationStatus {
    VERIFIED,
    INCOMPLETE,
    CONFLICT,
    UNREVIEWED;

    companion object {
        fun fromDb(raw: String): CompendiumVerificationStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Kode error kontrak T21/T22-KB sesuai docs/05-API-CONTRACT.md.
 * Dipisahkan dari enum ErrorCode global agar kontrak size ErrorCode (44) tetap stabil.
 */
enum class CompendiumErrorCode {
    KNOWLEDGE_DATA_UNAVAILABLE,
    KNOWLEDGE_DATA_INTEGRITY_FAILED,
    VALIDATION_ERROR,
    NOT_FOUND
}

sealed interface CompendiumResult<out T> {
    data class Success<T>(val data: T) : CompendiumResult<T>
    data class Failure(
        val code: CompendiumErrorCode,
        val safeMessage: String,
        val retryable: Boolean = false
    ) : CompendiumResult<Nothing>
}

/**
 * Model `kb_dataset_metadata`.
 */
data class KbDatasetMetadata(
    val datasetId: String,
    val datasetVersion: String,
    val schemaVersion: Int,
    val createdAt: String,
    val contentHash: String,
    val releaseStatus: CompendiumReleaseStatus
)

/**
 * Model `kb_material_name`.
 */
data class KbMaterialName(
    val id: String,
    val materialId: String,
    val name: String,
    val normalizedName: String,
    val language: String?,
    val nameType: CompendiumNameType,
    val verificationStatus: CompendiumVerificationStatus
)

/**
 * Model `kb_source`.
 */
data class KbSource(
    val sourceId: String,
    val publisherOrContributor: String,
    val title: String,
    val datasetOrEdition: String,
    val versionOrDate: String,
    val sourceIdentifier: String?,
    val sourceUrl: String?,
    val licenseName: String,
    val usageRightsStatus: CompendiumUsageRightsStatus,
    val reviewedAt: String?
)

/**
 * Model `kb_claim_evidence` beserta referensi `kb_source`.
 */
data class KbClaimEvidence(
    val evidenceId: String,
    val claimId: String,
    val source: KbSource,
    val locator: String,
    val evidenceNote: String?,
    val accessDate: String,
    val verificationStatus: CompendiumVerificationStatus
)

/**
 * Model `kb_claim` beserta evidence yang dapat ditelusuri.
 */
data class KbClaimWithEvidence(
    val claimId: String,
    val materialId: String,
    val claimType: CompendiumClaimType,
    val claimValue: String?,
    val claimStatus: CompendiumClaimStatus,
    val reviewedAt: String?,
    val evidence: List<KbClaimEvidence>
) {
    val hasConflict: Boolean
        get() = claimStatus == CompendiumClaimStatus.CONFLICT ||
            evidence.any { it.verificationStatus == CompendiumVerificationStatus.CONFLICT }

    val isIncomplete: Boolean
        get() = claimStatus == CompendiumClaimStatus.INCOMPLETE ||
            claimValue.isNullOrBlank() ||
            evidence.isEmpty() ||
            evidence.any { it.verificationStatus == CompendiumVerificationStatus.INCOMPLETE }
}

/**
 * Ringkasan klaim aman untuk hasil `SearchKnowledgeMaterials`.
 */
data class KbClaimSummary(
    val claimId: String,
    val claimType: CompendiumClaimType,
    val claimValue: String?,
    val claimStatus: CompendiumClaimStatus
)

/**
 * Item ringkas hasil `SearchKnowledgeMaterials`.
 */
data class KbMaterialSummary(
    val materialId: String,
    val preferredName: String,
    val materialType: CompendiumMaterialType,
    val chemicalIdentityStatus: CompendiumChemicalIdentityStatus,
    val recordStatus: CompendiumRecordStatus,
    val matchedVerifiedName: String? = null,
    val displayableClaims: List<KbClaimSummary> = emptyList()
) {
    val hasConflict: Boolean
        get() = recordStatus == CompendiumRecordStatus.CONFLICT ||
            chemicalIdentityStatus == CompendiumChemicalIdentityStatus.CONFLICT ||
            displayableClaims.any { it.claimStatus == CompendiumClaimStatus.CONFLICT }

    val hasIncompleteData: Boolean
        get() = recordStatus == CompendiumRecordStatus.INCOMPLETE ||
            chemicalIdentityStatus == CompendiumChemicalIdentityStatus.INCOMPLETE ||
            chemicalIdentityStatus == CompendiumChemicalIdentityStatus.UNKNOWN ||
            displayableClaims.any { it.claimStatus == CompendiumClaimStatus.INCOMPLETE || it.claimValue.isNullOrBlank() }
}

/**
 * Detail lengkap hasil `GetKnowledgeMaterialDetail`.
 */
data class KbMaterialDetail(
    val materialId: String,
    val preferredName: String,
    val materialType: CompendiumMaterialType,
    val chemicalIdentityStatus: CompendiumChemicalIdentityStatus,
    val recordStatus: CompendiumRecordStatus,
    val verifiedNames: List<KbMaterialName>,
    val claims: List<KbClaimWithEvidence>,
    val disclaimer: String = CompendiumConstants.RAW_MATERIAL_DISCLAIMER
) {
    val hasConflict: Boolean
        get() = recordStatus == CompendiumRecordStatus.CONFLICT ||
            chemicalIdentityStatus == CompendiumChemicalIdentityStatus.CONFLICT ||
            claims.any { it.hasConflict }

    val hasIncompleteData: Boolean
        get() = recordStatus == CompendiumRecordStatus.INCOMPLETE ||
            chemicalIdentityStatus == CompendiumChemicalIdentityStatus.INCOMPLETE ||
            chemicalIdentityStatus == CompendiumChemicalIdentityStatus.UNKNOWN ||
            claims.isEmpty() ||
            claims.any { it.isIncomplete }
}

data class KnowledgeSearchFilters(
    val materialType: CompendiumMaterialType? = null,
    val odorFamily: String? = null,
    val claimStatus: CompendiumClaimStatus? = null,
    val recordStatus: CompendiumRecordStatus? = null
)

data class KnowledgeSearchPage(
    val items: List<KbMaterialSummary>,
    val pageSize: Int,
    val continuationKey: String?,
    val hasMore: Boolean,
    val datasetMetadata: KbDatasetMetadata
)
