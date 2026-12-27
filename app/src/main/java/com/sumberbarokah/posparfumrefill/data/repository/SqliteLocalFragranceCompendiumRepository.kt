package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteDatabase
import com.sumberbarokah.posparfumrefill.data.local.knowledge.compendium.CompendiumAssetOpener
import com.sumberbarokah.posparfumrefill.data.local.knowledge.compendium.CompendiumOpenOutcome
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumChemicalIdentityStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumClaimStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumClaimType
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumConstants
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumDomainBoundary
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumErrorCode
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumMaterialType
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumNameType
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumRecordStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumResult
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumUsageRightsStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumVerificationStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.KbClaimEvidence
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.KbClaimSummary
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.KbClaimWithEvidence
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.KbDatasetMetadata
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.KbMaterialDetail
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.KbMaterialName
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.KbMaterialSummary
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.KbSource
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.KnowledgeSearchFilters
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.KnowledgeSearchPage
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.LocalFragranceCompendiumRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Base64

/**
 * Implementasi repositori lokal read-only berbasis SQLite untuk Compendium fragrance orisinal proyek.
 * - Offline-first & read-only (`OPEN_READONLY` + `PRAGMA query_only = ON`).
 * - Lazy: membuka DB hanya ketika operasi dipanggil.
 * - Query terbatas dengan keyset pagination (`continuationKey`) tanpa memuat seluruh dataset ke RAM.
 * - Pencarian nama dan sinonim hanya memakai `kb_material_name` berstatus `VERIFIED`.
 * - Pencarian kosong mengembalikan daftar kosong (bukan seluruh dataset).
 * - Hanya mengekspose evidence/konten dari sumber `ALLOWED` bukan IFF dan menjaga visibilitas
 *   status `CONFLICT` / `INCOMPLETE`.
 */
class SqliteLocalFragranceCompendiumRepository(
    private val opener: CompendiumAssetOpener
) : LocalFragranceCompendiumRepository {

    override suspend fun getKnowledgeDatasetMetadata(): CompendiumResult<KbDatasetMetadata> = try {
        when (val outcome = opener.openIfAvailable()) {
            is CompendiumOpenOutcome.Unavailable -> CompendiumResult.Failure(
                code = outcome.errorCode,
                safeMessage = outcome.message,
                retryable = false
            )

            is CompendiumOpenOutcome.Ready -> CompendiumResult.Success(outcome.metadata)
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Exception) {
        CompendiumResult.Failure(
            code = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
            safeMessage = "Gagal membaca metadata dataset Compendium lokal.",
            retryable = false
        )
    }

    override suspend fun searchKnowledgeMaterials(
        query: String,
        filters: KnowledgeSearchFilters,
        pageSize: Int,
        continuationKey: String?
    ): CompendiumResult<KnowledgeSearchPage> = try {
        val safePageSize = pageSize.coerceIn(1, CompendiumConstants.MAX_PAGE_SIZE)
        val normalizedQuery = CompendiumDomainBoundary.normalizeName(query)
        val decodedCursor = if (continuationKey.isNullOrBlank()) {
            null
        } else {
            decodeContinuationKey(continuationKey)
                ?: return CompendiumResult.Failure(
                    code = CompendiumErrorCode.VALIDATION_ERROR,
                    safeMessage = "continuation_key tidak valid.",
                    retryable = false
                )
        }

        when (val outcome = opener.openIfAvailable()) {
            is CompendiumOpenOutcome.Unavailable -> CompendiumResult.Failure(
                code = outcome.errorCode,
                safeMessage = outcome.message,
                retryable = false
            )

            is CompendiumOpenOutcome.Ready -> {
                // Kontrak docs/05-API-CONTRACT.md: search kosong mengembalikan daftar kosong, bukan seluruh dataset.
                if (normalizedQuery.isEmpty()) {
                    return CompendiumResult.Success(
                        KnowledgeSearchPage(
                            items = emptyList(),
                            pageSize = safePageSize,
                            continuationKey = null,
                            hasMore = false,
                            datasetMetadata = outcome.metadata
                        )
                    )
                }

                withContext(Dispatchers.IO) {
                    val page = executeSearchQuery(
                        db = outcome.database,
                        metadata = outcome.metadata,
                        normalizedQuery = normalizedQuery,
                        filters = filters,
                        pageSize = safePageSize,
                        cursor = decodedCursor
                    )
                    CompendiumResult.Success(page)
                }
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Exception) {
        CompendiumResult.Failure(
            code = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
            safeMessage = "Gagal menjalankan pencarian lokal Compendium.",
            retryable = false
        )
    }

    override suspend fun getKnowledgeMaterialDetail(
        materialId: String
    ): CompendiumResult<KbMaterialDetail?> = try {
        val cleanId = materialId.trim()
        if (cleanId.isEmpty()) {
            return CompendiumResult.Failure(
                code = CompendiumErrorCode.VALIDATION_ERROR,
                safeMessage = "material_id wajib diisi.",
                retryable = false
            )
        }

        when (val outcome = opener.openIfAvailable()) {
            is CompendiumOpenOutcome.Unavailable -> CompendiumResult.Failure(
                code = outcome.errorCode,
                safeMessage = outcome.message,
                retryable = false
            )

            is CompendiumOpenOutcome.Ready -> withContext(Dispatchers.IO) {
                val detail = executeDetailQuery(outcome.database, cleanId)
                CompendiumResult.Success(detail)
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Exception) {
        CompendiumResult.Failure(
            code = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
            safeMessage = "Gagal membaca detail bahan baku Compendium.",
            retryable = false
        )
    }

    override fun close() {
        opener.close()
    }

    private fun executeSearchQuery(
        db: SQLiteDatabase,
        metadata: KbDatasetMetadata,
        normalizedQuery: String,
        filters: KnowledgeSearchFilters,
        pageSize: Int,
        cursor: SearchCursor?
    ): KnowledgeSearchPage {
        val prefixPattern = "${escapeLike(normalizedQuery)}%"
        val containsPattern = "%${escapeLike(normalizedQuery)}%"
        val args = mutableListOf<String>()

        val whereClauses = mutableListOf<String>()
        whereClauses += "1 = 1"

        if (filters.materialType != null) {
            whereClauses += "m.material_type = ?"
            args += filters.materialType.name
        }
        if (filters.recordStatus != null) {
            whereClauses += "m.record_status = ?"
            args += filters.recordStatus.name
        }
        if (!filters.odorFamily.isNullOrBlank()) {
            val normalizedFamily = CompendiumDomainBoundary.normalizeName(filters.odorFamily)
            whereClauses += """
                EXISTS (
                    SELECT 1 FROM kb_claim c_fam
                    INNER JOIN kb_claim_evidence e_fam ON e_fam.claim_id = c_fam.claim_id
                    INNER JOIN kb_source s_fam ON s_fam.source_id = e_fam.source_id
                    WHERE c_fam.material_id = m.material_id
                      AND c_fam.claim_type = 'ODOR_FAMILY'
                      AND c_fam.claim_value IS NOT NULL
                      AND LOWER(c_fam.claim_value) LIKE ? ESCAPE '\'
                      AND s_fam.usage_rights_status = 'ALLOWED'
                      AND UPPER(TRIM(s_fam.publisher_or_contributor)) != 'IFF'
                      AND UPPER(TRIM(s_fam.publisher_or_contributor)) NOT LIKE '%INTERNATIONAL FLAVORS & FRAGRANCES%'
                      AND UPPER(TRIM(s_fam.publisher_or_contributor)) NOT LIKE '%PUBCHEM%'
                )
            """.trimIndent()
            args += "%${escapeLike(normalizedFamily)}%"
        }
        if (filters.claimStatus != null) {
            whereClauses += """
                EXISTS (
                    SELECT 1 FROM kb_claim c_st
                    INNER JOIN kb_claim_evidence e_st ON e_st.claim_id = c_st.claim_id
                    INNER JOIN kb_source s_st ON s_st.source_id = e_st.source_id
                    WHERE c_st.material_id = m.material_id
                      AND c_st.claim_status = ?
                      AND s_st.usage_rights_status = 'ALLOWED'
                      AND UPPER(TRIM(s_st.publisher_or_contributor)) != 'IFF'
                      AND UPPER(TRIM(s_st.publisher_or_contributor)) NOT LIKE '%INTERNATIONAL FLAVORS & FRAGRANCES%'
                )
            """.trimIndent()
            args += filters.claimStatus.name
        }

        // CTE hanya mencari pada kb_material_name berstatus VERIFIED untuk menjaga integritas pencarian nama & sinonim.
        // rawQuery mengikat Array<String> sebagai TEXT, sehingga match_rank wajib di-CAST ke INTEGER.
        val cursorClause = if (cursor != null) {
            "WHERE (ranked.match_rank > CAST(? AS INTEGER) OR (ranked.match_rank = CAST(? AS INTEGER) AND ranked.sort_name > ?) OR (ranked.match_rank = CAST(? AS INTEGER) AND ranked.sort_name = ? AND ranked.material_id > ?))"
        } else {
            ""
        }

        val sql = """
            WITH matched AS (
                SELECT
                    m.material_id AS material_id,
                    m.preferred_name AS preferred_name,
                    LOWER(TRIM(m.preferred_name)) AS sort_name,
                    m.material_type AS material_type,
                    m.chemical_identity_status AS chemical_identity_status,
                    m.record_status AS record_status,
                    MIN(
                        CASE
                            WHEN n.normalized_name = ? THEN 0
                            WHEN n.normalized_name LIKE ? ESCAPE '\' THEN 1
                            ELSE 2
                        END
                    ) AS match_rank,
                    MIN(n.name) AS matched_name
                FROM kb_material m
                INNER JOIN kb_material_name n ON n.material_id = m.material_id
                WHERE n.verification_status = 'VERIFIED'
                  AND n.normalized_name LIKE ? ESCAPE '\'
                  AND ${whereClauses.joinToString(" AND ")}
                GROUP BY m.material_id, m.preferred_name, m.material_type, m.chemical_identity_status, m.record_status
            )
            SELECT
                ranked.material_id,
                ranked.preferred_name,
                ranked.sort_name,
                ranked.material_type,
                ranked.chemical_identity_status,
                ranked.record_status,
                ranked.match_rank,
                ranked.matched_name
            FROM matched ranked
            $cursorClause
            ORDER BY ranked.match_rank ASC, ranked.sort_name ASC, ranked.material_id ASC
            LIMIT ?
        """.trimIndent()

        val finalArgs = mutableListOf<String>()
        finalArgs += normalizedQuery
        finalArgs += prefixPattern
        finalArgs += containsPattern
        finalArgs += args
        if (cursor != null) {
            finalArgs += cursor.matchRank.toString()
            finalArgs += cursor.matchRank.toString()
            finalArgs += cursor.sortName
            finalArgs += cursor.matchRank.toString()
            finalArgs += cursor.sortName
            finalArgs += cursor.materialId
        }
        finalArgs += (pageSize + 1).toString()

        val rawRows = mutableListOf<SearchRow>()
        db.rawQuery(sql, finalArgs.toTypedArray()).use { c ->
            while (c.moveToNext()) {
                val materialType = CompendiumMaterialType.fromDb(c.getString(3)) ?: continue
                val chemStatus = CompendiumChemicalIdentityStatus.fromDb(c.getString(4)) ?: continue
                val recordStatus = CompendiumRecordStatus.fromDb(c.getString(5)) ?: continue
                rawRows += SearchRow(
                    materialId = c.getString(0),
                    preferredName = c.getString(1),
                    sortName = c.getString(2),
                    materialType = materialType,
                    chemicalIdentityStatus = chemStatus,
                    recordStatus = recordStatus,
                    matchRank = c.getInt(6),
                    matchedName = c.getString(7)
                )
            }
        }

        val hasMore = rawRows.size > pageSize
        val pageRows = rawRows.take(pageSize)
        val claimSummariesByMaterial = loadDisplayableClaimSummaries(
            db = db,
            materialIds = pageRows.map { it.materialId }
        )

        val items = pageRows.map { row ->
            KbMaterialSummary(
                materialId = row.materialId,
                preferredName = row.preferredName,
                materialType = row.materialType,
                chemicalIdentityStatus = row.chemicalIdentityStatus,
                recordStatus = row.recordStatus,
                matchedVerifiedName = row.matchedName,
                displayableClaims = claimSummariesByMaterial[row.materialId].orEmpty()
            )
        }

        val nextKey = if (hasMore && pageRows.isNotEmpty()) {
            val last = pageRows.last()
            encodeContinuationKey(SearchCursor(last.matchRank, last.sortName, last.materialId))
        } else {
            null
        }

        return KnowledgeSearchPage(
            items = items,
            pageSize = pageSize,
            continuationKey = nextKey,
            hasMore = hasMore,
            datasetMetadata = metadata
        )
    }

    private fun loadDisplayableClaimSummaries(
        db: SQLiteDatabase,
        materialIds: List<String>
    ): Map<String, List<KbClaimSummary>> {
        if (materialIds.isEmpty()) return emptyMap()
        val placeholders = materialIds.joinToString(",") { "?" }
        val sql = """
            SELECT
                c.claim_id,
                c.material_id,
                c.claim_type,
                c.claim_value,
                c.claim_status,
                s.source_id,
                s.publisher_or_contributor,
                s.title,
                s.dataset_or_edition,
                s.version_or_date,
                s.source_identifier,
                s.source_url,
                s.license_name,
                s.usage_rights_status,
                s.reviewed_at,
                e.locator,
                e.access_date,
                e.verification_status
            FROM kb_claim c
            INNER JOIN kb_claim_evidence e ON e.claim_id = c.claim_id
            INNER JOIN kb_source s ON s.source_id = e.source_id
            WHERE c.material_id IN ($placeholders)
              AND s.usage_rights_status = 'ALLOWED'
            ORDER BY c.material_id ASC, c.claim_type ASC, c.claim_id ASC
        """.trimIndent()

        val seenClaims = linkedMapOf<String, Pair<String, KbClaimSummary>>()
        db.rawQuery(sql, materialIds.toTypedArray()).use { c ->
            while (c.moveToNext()) {
                val claimId = c.getString(0)
                if (seenClaims.containsKey(claimId)) continue
                val materialId = c.getString(1)
                val claimType = CompendiumClaimType.fromDb(c.getString(2)) ?: continue
                val claimValue = c.getString(3)
                val claimStatus = CompendiumClaimStatus.fromDb(c.getString(4)) ?: continue
                val rights = CompendiumUsageRightsStatus.fromDb(c.getString(13)) ?: continue
                val evStatus = CompendiumVerificationStatus.fromDb(c.getString(17)) ?: continue

                val source = KbSource(
                    sourceId = c.getString(5),
                    publisherOrContributor = c.getString(6),
                    title = c.getString(7),
                    datasetOrEdition = c.getString(8),
                    versionOrDate = c.getString(9),
                    sourceIdentifier = c.getString(10),
                    sourceUrl = c.getString(11),
                    licenseName = c.getString(12),
                    usageRightsStatus = rights,
                    reviewedAt = c.getString(14)
                )
                val ev = KbClaimEvidence(
                    evidenceId = "",
                    claimId = claimId,
                    source = source,
                    locator = c.getString(15),
                    evidenceNote = null,
                    accessDate = c.getString(16),
                    verificationStatus = evStatus
                )
                if (!CompendiumDomainBoundary.isEvidenceEligibleForClaim(claimType, ev)) continue

                seenClaims[claimId] = materialId to KbClaimSummary(
                    claimId = claimId,
                    claimType = claimType,
                    claimValue = claimValue,
                    claimStatus = claimStatus
                )
            }
        }

        val grouped = linkedMapOf<String, MutableList<KbClaimSummary>>()
        for ((matId, summary) in seenClaims.values) {
            grouped.getOrPut(matId) { mutableListOf() }.add(summary)
        }
        return grouped
    }

    private fun executeDetailQuery(
        db: SQLiteDatabase,
        materialId: String
    ): KbMaterialDetail? {
        val header = db.rawQuery(
            """
            SELECT material_id, preferred_name, material_type, chemical_identity_status, record_status
            FROM kb_material
            WHERE material_id = ?
            LIMIT 1
            """.trimIndent(),
            arrayOf(materialId)
        ).use { c ->
            if (!c.moveToFirst()) return null
            val matType = CompendiumMaterialType.fromDb(c.getString(2)) ?: return null
            val chemStatus = CompendiumChemicalIdentityStatus.fromDb(c.getString(3)) ?: return null
            val recStatus = CompendiumRecordStatus.fromDb(c.getString(4)) ?: return null
            MaterialHeaderRow(
                materialId = c.getString(0),
                preferredName = c.getString(1),
                materialType = matType,
                chemicalIdentityStatus = chemStatus,
                recordStatus = recStatus
            )
        }

        val verifiedNames = mutableListOf<KbMaterialName>()
        db.rawQuery(
            """
            SELECT id, material_id, name, normalized_name, language, name_type, verification_status
            FROM kb_material_name
            WHERE material_id = ?
              AND verification_status = 'VERIFIED'
            ORDER BY CASE name_type WHEN 'PREFERRED' THEN 0 ELSE 1 END ASC, name ASC, id ASC
            """.trimIndent(),
            arrayOf(materialId)
        ).use { c ->
            while (c.moveToNext()) {
                val nameType = CompendiumNameType.fromDb(c.getString(5)) ?: continue
                val status = CompendiumVerificationStatus.fromDb(c.getString(6)) ?: continue
                verifiedNames += KbMaterialName(
                    id = c.getString(0),
                    materialId = c.getString(1),
                    name = c.getString(2),
                    normalizedName = c.getString(3),
                    language = c.getString(4),
                    nameType = nameType,
                    verificationStatus = status
                )
            }
        }

        val rawClaims = linkedMapOf<String, RawClaimRow>()
        db.rawQuery(
            """
            SELECT claim_id, material_id, claim_type, claim_value, claim_status, reviewed_at
            FROM kb_claim
            WHERE material_id = ?
            ORDER BY claim_type ASC, claim_id ASC
            """.trimIndent(),
            arrayOf(materialId)
        ).use { c ->
            while (c.moveToNext()) {
                val claimType = CompendiumClaimType.fromDb(c.getString(2)) ?: continue
                val claimStatus = CompendiumClaimStatus.fromDb(c.getString(4)) ?: continue
                val id = c.getString(0)
                rawClaims[id] = RawClaimRow(
                    claimId = id,
                    materialId = c.getString(1),
                    claimType = claimType,
                    claimValue = c.getString(3),
                    claimStatus = claimStatus,
                    reviewedAt = c.getString(5)
                )
            }
        }

        val evidenceByClaim = linkedMapOf<String, MutableList<KbClaimEvidence>>()
        if (rawClaims.isNotEmpty()) {
            db.rawQuery(
                """
                SELECT
                    e.evidence_id,
                    e.claim_id,
                    e.locator,
                    e.evidence_note,
                    e.access_date,
                    e.verification_status,
                    s.source_id,
                    s.publisher_or_contributor,
                    s.title,
                    s.dataset_or_edition,
                    s.version_or_date,
                    s.source_identifier,
                    s.source_url,
                    s.license_name,
                    s.usage_rights_status,
                    s.reviewed_at
                FROM kb_claim_evidence e
                INNER JOIN kb_claim c ON c.claim_id = e.claim_id
                INNER JOIN kb_source s ON s.source_id = e.source_id
                WHERE c.material_id = ?
                  AND s.usage_rights_status = 'ALLOWED'
                ORDER BY e.claim_id ASC, e.evidence_id ASC
                """.trimIndent(),
                arrayOf(materialId)
            ).use { c ->
                while (c.moveToNext()) {
                    val claimId = c.getString(1)
                    val claim = rawClaims[claimId] ?: continue
                    val evStatus = CompendiumVerificationStatus.fromDb(c.getString(5)) ?: continue
                    val rights = CompendiumUsageRightsStatus.fromDb(c.getString(14)) ?: continue
                    val source = KbSource(
                        sourceId = c.getString(6),
                        publisherOrContributor = c.getString(7),
                        title = c.getString(8),
                        datasetOrEdition = c.getString(9),
                        versionOrDate = c.getString(10),
                        sourceIdentifier = c.getString(11),
                        sourceUrl = c.getString(12),
                        licenseName = c.getString(13),
                        usageRightsStatus = rights,
                        reviewedAt = c.getString(15)
                    )
                    val evidence = KbClaimEvidence(
                        evidenceId = c.getString(0),
                        claimId = claimId,
                        source = source,
                        locator = c.getString(2),
                        evidenceNote = c.getString(3),
                        accessDate = c.getString(4),
                        verificationStatus = evStatus
                    )
                    if (!CompendiumDomainBoundary.isEvidenceEligibleForClaim(claim.claimType, evidence)) {
                        continue
                    }
                    evidenceByClaim.getOrPut(claimId) { mutableListOf() }.add(evidence)
                }
            }
        }

        // Klaim hanya ditampilkan bila memiliki minimal satu evidence sah (ALLOWED, bukan IFF,
        // provenance memadai, dan PubChem tidak dipakai untuk klaim olfaktori).
        // Status CONFLICT dan INCOMPLETE pada klaim berbukti sah tetap ditampilkan apa adanya.
        val claims = rawClaims.values.mapNotNull { row ->
            val eligibleEvidence = evidenceByClaim[row.claimId].orEmpty()
            if (eligibleEvidence.isEmpty()) return@mapNotNull null
            KbClaimWithEvidence(
                claimId = row.claimId,
                materialId = row.materialId,
                claimType = row.claimType,
                claimValue = row.claimValue,
                claimStatus = row.claimStatus,
                reviewedAt = row.reviewedAt,
                evidence = eligibleEvidence
            )
        }

        return KbMaterialDetail(
            materialId = header.materialId,
            preferredName = header.preferredName,
            materialType = header.materialType,
            chemicalIdentityStatus = header.chemicalIdentityStatus,
            recordStatus = header.recordStatus,
            verifiedNames = verifiedNames,
            claims = claims
        )
    }

    private fun escapeLike(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")

    private fun encodeContinuationKey(cursor: SearchCursor): String {
        val raw = "${cursor.matchRank}\u001F${cursor.sortName}\u001F${cursor.materialId}"
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.toByteArray(Charsets.UTF_8))
    }

    private fun decodeContinuationKey(encoded: String): SearchCursor? {
        return runCatching {
            val raw = String(Base64.getUrlDecoder().decode(encoded.trim()), Charsets.UTF_8)
            val parts = raw.split('\u001F')
            if (parts.size != 3) return null
            val rank = parts[0].toIntOrNull() ?: return null
            if (rank < 0 || rank > 2) return null
            val materialId = parts[2]
            if (materialId.isBlank()) return null
            SearchCursor(matchRank = rank, sortName = parts[1], materialId = materialId)
        }.getOrNull()
    }

    private data class SearchCursor(
        val matchRank: Int,
        val sortName: String,
        val materialId: String
    )

    private data class SearchRow(
        val materialId: String,
        val preferredName: String,
        val sortName: String,
        val materialType: CompendiumMaterialType,
        val chemicalIdentityStatus: CompendiumChemicalIdentityStatus,
        val recordStatus: CompendiumRecordStatus,
        val matchRank: Int,
        val matchedName: String?
    )

    private data class MaterialHeaderRow(
        val materialId: String,
        val preferredName: String,
        val materialType: CompendiumMaterialType,
        val chemicalIdentityStatus: CompendiumChemicalIdentityStatus,
        val recordStatus: CompendiumRecordStatus
    )

    private data class RawClaimRow(
        val claimId: String,
        val materialId: String,
        val claimType: CompendiumClaimType,
        val claimValue: String?,
        val claimStatus: CompendiumClaimStatus,
        val reviewedAt: String?
    )
}
