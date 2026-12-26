package com.sumberbarokah.posparfumrefill.data.repository

import com.sumberbarokah.posparfumrefill.data.local.knowledge.FragranceKnowledgeDatabaseOpener
import com.sumberbarokah.posparfumrefill.data.local.knowledge.FragranceKnowledgeJoinedRow
import com.sumberbarokah.posparfumrefill.data.local.knowledge.KnowledgeOpenOutcome
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeConstants
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeContextItem
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeContextRetrievalResult
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeDomainBoundary
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeItemRecord
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgePage
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeRepository
import com.sumberbarokah.posparfumrefill.domain.knowledge.KnowledgeAvailabilityStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.KnowledgeEngineStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.KnowledgeProvenance
import com.sumberbarokah.posparfumrefill.domain.knowledge.KnowledgeRightsStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.KnowledgeVerificationStatus
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import kotlinx.coroutines.CancellationException
import java.util.Locale

/**
 * Repositori lokal read-only untuk IFF Local Fragrance Knowledge Engine.
 * - Lazy: database hanya dibuka saat retrieval dipanggil.
 * - Bounded: query memakai LIMIT/OFFSET agar tidak pernah memuat seluruh dataset ke RAM.
 * - Provenance & Rights enforced: menolak sumber selain IFF 14th Edition dan rights status ilegal.
 */
class RoomFragranceKnowledgeRepository(
    private val opener: FragranceKnowledgeDatabaseOpener
) : FragranceKnowledgeRepository {

    override suspend fun getAvailabilityStatus(): KnowledgeEngineStatus {
        return when (val outcome = opener.openIfAvailable()) {
            is KnowledgeOpenOutcome.Ready -> {
                val count = runCatching {
                    outcome.database.fragranceKnowledgeDao().countQueryableItems(includeUnreviewed = 0)
                }.getOrDefault(0)
                KnowledgeEngineStatus(
                    availability = KnowledgeAvailabilityStatus.READY,
                    datasetVersion = outcome.datasetVersion,
                    distributableItemCount = count,
                    message = "Dataset lokal IFF 14th Edition siap (${outcome.datasetVersion})."
                )
            }

            is KnowledgeOpenOutcome.Unavailable -> KnowledgeEngineStatus(
                availability = outcome.availability,
                datasetVersion = outcome.datasetVersion,
                distributableItemCount = 0,
                message = outcome.message
            )
        }
    }

    override suspend fun searchIngredients(
        query: String,
        odorFamily: String?,
        includeUnreviewed: Boolean,
        limit: Int,
        offset: Int
    ): DomainResult<FragranceKnowledgePage> = try {
        val safeLimit = limit.coerceIn(1, FragranceKnowledgeConstants.MAX_PAGE_LIMIT)
        val safeOffset = offset.coerceAtLeast(0)
        when (val outcome = opener.openIfAvailable()) {
            is KnowledgeOpenOutcome.Unavailable -> unavailableToResult(
                outcome = outcome,
                limit = safeLimit,
                offset = safeOffset
            )

            is KnowledgeOpenOutcome.Ready -> {
                val cleanQuery = query.trim().lowercase(Locale.ROOT)
                val cleanFamily = odorFamily?.trim()?.lowercase(Locale.ROOT).orEmpty()
                val hasQuery = if (cleanQuery.isEmpty()) 0 else 1
                val hasFamily = if (cleanFamily.isEmpty()) 0 else 1
                val fetchLimit = safeLimit + 1

                val rows = outcome.database.fragranceKnowledgeDao().searchItems(
                    hasQuery = hasQuery,
                    exactQuery = cleanQuery,
                    prefixPattern = if (hasQuery == 1) toPrefixLikePattern(cleanQuery) else "",
                    containsPattern = if (hasQuery == 1) toContainsLikePattern(cleanQuery) else "",
                    hasOdorFamily = hasFamily,
                    odorFamilyPattern = if (hasFamily == 1) toContainsLikePattern(cleanFamily) else "",
                    includeUnreviewed = if (includeUnreviewed) 1 else 0,
                    limit = fetchLimit,
                    offset = safeOffset
                )
                val hasMore = rows.size > safeLimit
                val items = rows.take(safeLimit).mapNotNull { it.toDomainOrNull() }
                DomainResult.Success(
                    FragranceKnowledgePage(
                        items = items,
                        limit = safeLimit,
                        offset = safeOffset,
                        hasMore = hasMore,
                        datasetVersion = outcome.datasetVersion,
                        availability = KnowledgeAvailabilityStatus.READY
                    )
                )
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Exception) {
        DomainResult.Failure(
            code = ErrorCode.CATALOG_ASSET_CORRUPT,
            safeMessage = "Gagal membaca data knowledge fragrance lokal.",
            retryable = true
        )
    }

    override suspend fun getByOdorFamily(
        odorFamily: String,
        includeUnreviewed: Boolean,
        limit: Int,
        offset: Int
    ): DomainResult<FragranceKnowledgePage> {
        val cleanFamily = odorFamily.trim()
        if (cleanFamily.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Keluarga aroma wajib diisi untuk pencarian berdasarkan odor family.",
                retryable = false
            )
        }
        return searchIngredients(
            query = "",
            odorFamily = cleanFamily,
            includeUnreviewed = includeUnreviewed,
            limit = limit,
            offset = offset
        )
    }

    override suspend fun getIngredientDetail(id: String): DomainResult<FragranceKnowledgeItemRecord?> = try {
        val cleanId = id.trim()
        if (cleanId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID record bahan baku tidak boleh kosong.",
                retryable = false
            )
        }
        when (val outcome = opener.openIfAvailable()) {
            is KnowledgeOpenOutcome.Unavailable -> {
                if (outcome.availability == KnowledgeAvailabilityStatus.ASSET_NOT_BUNDLED) {
                    DomainResult.Success(null)
                } else {
                    DomainResult.Failure(
                        code = ErrorCode.CATALOG_ASSET_CORRUPT,
                        safeMessage = outcome.message,
                        retryable = false
                    )
                }
            }

            is KnowledgeOpenOutcome.Ready -> {
                val row = outcome.database.fragranceKnowledgeDao().getItemById(cleanId)
                DomainResult.Success(row?.toDomainOrNull())
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Exception) {
        DomainResult.Failure(
            code = ErrorCode.CATALOG_ASSET_CORRUPT,
            safeMessage = "Gagal membaca detail bahan baku fragrance.",
            retryable = true
        )
    }

    override suspend fun listOdorFamilies(limit: Int): DomainResult<List<String>> = try {
        val safeLimit = limit.coerceIn(1, FragranceKnowledgeConstants.MAX_PAGE_LIMIT)
        when (val outcome = opener.openIfAvailable()) {
            is KnowledgeOpenOutcome.Unavailable -> {
                if (outcome.availability == KnowledgeAvailabilityStatus.ASSET_NOT_BUNDLED) {
                    DomainResult.Success(emptyList())
                } else {
                    DomainResult.Failure(
                        code = ErrorCode.CATALOG_ASSET_CORRUPT,
                        safeMessage = outcome.message,
                        retryable = false
                    )
                }
            }

            is KnowledgeOpenOutcome.Ready -> {
                val list = outcome.database.fragranceKnowledgeDao().listOdorFamilies(safeLimit)
                DomainResult.Success(list)
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Exception) {
        DomainResult.Failure(
            code = ErrorCode.CATALOG_ASSET_CORRUPT,
            safeMessage = "Gagal memuat daftar keluarga aroma knowledge.",
            retryable = true
        )
    }

    override suspend fun retrieveContextForTerms(
        terms: List<String>,
        maxPerTerm: Int,
        maxTotal: Int
    ): DomainResult<FragranceKnowledgeContextRetrievalResult> = try {
        val safePerTerm = maxPerTerm.coerceIn(1, 10)
        val safeTotal = maxTotal.coerceIn(1, FragranceKnowledgeConstants.MAX_CONTEXT_ITEMS)
        when (val outcome = opener.openIfAvailable()) {
            is KnowledgeOpenOutcome.Unavailable -> {
                if (outcome.availability == KnowledgeAvailabilityStatus.ASSET_NOT_BUNDLED) {
                    DomainResult.Success(
                        FragranceKnowledgeContextRetrievalResult(
                            contexts = emptyList(),
                            availability = outcome.availability,
                            datasetVersion = outcome.datasetVersion,
                            statusMessage = outcome.message
                        )
                    )
                } else {
                    DomainResult.Failure(
                        code = ErrorCode.CATALOG_ASSET_CORRUPT,
                        safeMessage = outcome.message,
                        retryable = false
                    )
                }
            }

            is KnowledgeOpenOutcome.Ready -> {
                val cleanTerms = terms
                    .map { it.trim().lowercase(Locale.ROOT) }
                    .filter { it.length >= 2 }
                    .distinct()
                    .take(10)
                if (cleanTerms.isEmpty()) {
                    return DomainResult.Success(
                        FragranceKnowledgeContextRetrievalResult(
                            contexts = emptyList(),
                            availability = KnowledgeAvailabilityStatus.READY,
                            datasetVersion = outcome.datasetVersion
                        )
                    )
                }

                val collected = linkedMapOf<String, FragranceKnowledgeContextItem>()
                val dao = outcome.database.fragranceKnowledgeDao()
                for (term in cleanTerms) {
                    if (collected.size >= safeTotal) break
                    val rows = dao.searchItems(
                        hasQuery = 1,
                        exactQuery = term,
                        prefixPattern = toPrefixLikePattern(term),
                        containsPattern = toContainsLikePattern(term),
                        hasOdorFamily = 0,
                        odorFamilyPattern = "",
                        includeUnreviewed = 0,
                        limit = safePerTerm,
                        offset = 0
                    )
                    for (row in rows) {
                        val domain = row.toDomainOrNull() ?: continue
                        val ctx = FragranceKnowledgeDomainBoundary.toContextItem(domain) ?: continue
                        if (!collected.containsKey(ctx.itemId)) {
                            collected[ctx.itemId] = ctx
                            if (collected.size >= safeTotal) break
                        }
                    }
                }
                DomainResult.Success(
                    FragranceKnowledgeContextRetrievalResult(
                        contexts = collected.values.toList(),
                        availability = KnowledgeAvailabilityStatus.READY,
                        datasetVersion = outcome.datasetVersion
                    )
                )
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Exception) {
        DomainResult.Failure(
            code = ErrorCode.CATALOG_ASSET_CORRUPT,
            safeMessage = "Gagal mengambil konteks bahan baku fragrance lokal.",
            retryable = true
        )
    }

    override fun close() {
        opener.close()
    }

    private fun unavailableToResult(
        outcome: KnowledgeOpenOutcome.Unavailable,
        limit: Int,
        offset: Int
    ): DomainResult<FragranceKnowledgePage> {
        return if (outcome.availability == KnowledgeAvailabilityStatus.ASSET_NOT_BUNDLED) {
            DomainResult.Success(
                FragranceKnowledgePage(
                    items = emptyList(),
                    limit = limit,
                    offset = offset,
                    hasMore = false,
                    datasetVersion = outcome.datasetVersion,
                    availability = outcome.availability,
                    statusMessage = outcome.message
                )
            )
        } else {
            DomainResult.Failure(
                code = ErrorCode.CATALOG_ASSET_CORRUPT,
                safeMessage = outcome.message,
                retryable = false
            )
        }
    }

    private fun FragranceKnowledgeJoinedRow.toDomainOrNull(): FragranceKnowledgeItemRecord? {
        val parsedRights = KnowledgeRightsStatus.fromDb(rightsStatus) ?: return null
        val parsedVerification = KnowledgeVerificationStatus.fromDb(verificationStatus) ?: return null
        val provenance = KnowledgeProvenance(
            sourceId = sourceId,
            publisher = publisher,
            documentTitle = documentTitle,
            edition = edition,
            sourceVersion = sourceVersion.nullIfBlank(),
            sourceLocator = sourceLocator.nullIfBlank(),
            itemLocator = itemLocator.nullIfBlank(),
            datasetVersion = datasetVersion,
            reviewedAtEpochMillis = reviewedAt,
            rightsStatus = parsedRights,
            verificationStatus = parsedVerification
        )
        if (!provenance.isApprovedSingleSource || !parsedRights.isDistributableInAsset) {
            return null
        }

        val allowText = parsedRights.allowsDescriptiveText
        val parsedSynonyms = synonyms
            ?.split(Regex("[;|]|(?<!\\d),(?!\\d)"))
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?: emptyList()

        return FragranceKnowledgeItemRecord(
            id = id,
            ingredientName = ingredientName.trim(),
            synonyms = parsedSynonyms,
            olfactiveDescription = if (allowText) olfactiveDescription.nullIfBlank() else null,
            odorFamily = odorFamily.nullIfBlank(),
            perfumeryUsage = if (allowText) perfumeryUsage.nullIfBlank() else null,
            noteImpact = if (allowText) noteImpact.nullIfBlank() else null,
            chemicalIdentity = chemicalIdentity.nullIfBlank(),
            recordVersion = recordVersion,
            provenance = provenance
        )
    }

    private fun String?.nullIfBlank(): String? =
        this?.trim()?.takeIf { it.isNotEmpty() }

    private fun escapeLike(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")

    private fun toPrefixLikePattern(lowerQuery: String): String =
        "${escapeLike(lowerQuery)}%"

    private fun toContainsLikePattern(lowerQuery: String): String =
        "%${escapeLike(lowerQuery)}%"
}
