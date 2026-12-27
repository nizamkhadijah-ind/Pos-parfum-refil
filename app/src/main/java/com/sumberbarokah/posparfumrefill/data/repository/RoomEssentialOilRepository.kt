package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppMetadataEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilFormulaComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilFormulaEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilFormulaVersionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilIngredientEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilSafetyReferenceEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.essentialoil.AddEssentialOilSafetyReferenceInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilFormulaInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilFormulaVersionInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilIngredientInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilAiContextBoundary
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilConstants
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaComponentSnapshot
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaDetail
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaSummary
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaType
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaVersionRecord
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilIngredientDetail
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilIngredientSafetyAssessment
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilIngredientSummary
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilModuleStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilRecordStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilRepository
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilSafetyReferenceRecord
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilSourceType
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilValidatedComponent
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilValidator
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ExposureContext
import com.sumberbarokah.posparfumrefill.domain.essentialoil.IngredientSafetySummaryStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SafetyReviewStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SetEssentialOilFormulaStatusInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.UpdateEssentialOilIngredientInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.UpdateEssentialOilSafetyReferenceInput
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeContextItem
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import java.util.UUID

/**
 * Implementasi Room transaksional untuk T22 Essential Oil Assistant.
 *
 * Prinsip isolasi & keamanan:
 * - Seluruh pembacaan dan mutasi T22 hanya diizinkan bagi OWNER aktif pada tenant aktif.
 * - Status modul per tenant disimpan di `app_metadata` key `essential_oil_module_enabled:<tenant_id>`.
 * - Saat modul nonaktif, seluruh use case data/formula/AI ditolak pada layer repositori.
 * - Versi formula bersifat immutable & append-only; snapshot bahan & referensi dibekukan saat simpan.
 * - Tidak menyentuh atau mengubah tabel POS, inventori, batch, harga, atau resep refill.
 */
class RoomEssentialOilRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : EssentialOilRepository {

    private val essentialOilDao get() = database.essentialOilDao()
    private val appMetadataDao get() = database.appMetadataDao()
    private val writeMutex = Mutex()

    override suspend fun getModuleStatus(
        session: SessionContext
    ): DomainResult<EssentialOilModuleStatus> = try {
        val now = clockProvider.nowEpochMillis()
        val guard = verifyOwnerAccess(
            session = session,
            nowEpochMillis = now,
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val meta = appMetadataDao.get(EssentialOilConstants.moduleMetadataKey(session.tenantId))
            DomainResult.Success(
                EssentialOilModuleStatus(
                    tenantId = session.tenantId,
                    enabled = meta?.value == MODULE_VALUE_ENABLED,
                    updatedAtEpochMillis = meta?.updatedAt
                )
            )
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (ex: SQLiteException) {
        mapSqliteFailure(ex, "Gagal membaca status modul Essential Oil.")
    }

    override suspend fun setModuleEnabled(
        session: SessionContext,
        enabled: Boolean
    ): DomainResult<EssentialOilModuleStatus> = writeMutex.withLock {
        try {
            val now = clockProvider.nowEpochMillis()
            var outcome: DomainResult<EssentialOilModuleStatus>? = null
            database.withTransaction {
                val guard = verifyOwnerAccess(
                    session = session,
                    nowEpochMillis = now,
                    requiredEntitlement = LicenseEntitlement.LOCAL_CATALOG
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val key = EssentialOilConstants.moduleMetadataKey(session.tenantId)
                val encoded = if (enabled) MODULE_VALUE_ENABLED else MODULE_VALUE_DISABLED
                appMetadataDao.upsert(
                    AppMetadataEntity(
                        key = key,
                        value = encoded,
                        updatedAt = now
                    )
                )

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = session.tenantId.value,
                    actorUserId = session.userId.value,
                    action = if (enabled) {
                        EssentialOilConstants.AUDIT_ACTION_MODULE_ENABLED
                    } else {
                        EssentialOilConstants.AUDIT_ACTION_MODULE_DISABLED
                    },
                    objectType = EssentialOilConstants.AUDIT_OBJECT_MODULE,
                    objectId = key,
                    reason = if (enabled) {
                        "OWNER mengaktifkan modul Essential Oil Assistant"
                    } else {
                        "OWNER menonaktifkan modul Essential Oil Assistant"
                    },
                    changeSummary = "tenant_id=${session.tenantId.value};enabled=$enabled",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = DomainResult.Success(
                    EssentialOilModuleStatus(
                        tenantId = session.tenantId,
                        enabled = enabled,
                        updatedAtEpochMillis = now
                    ),
                    operationId = key
                )
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Perubahan status modul Essential Oil tidak menghasilkan status akhir."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: SQLiteException) {
            mapSqliteFailure(ex, "Gagal menyimpan pengaturan aktivasi modul Essential Oil.")
        }
    }

    override suspend fun createIngredient(
        session: SessionContext,
        input: CreateEssentialOilIngredientInput
    ): DomainResult<EssentialOilIngredientDetail> = writeMutex.withLock {
        val clean = when (
            val textCheck = EssentialOilValidator.validateIngredientFields(
                commonName = input.commonName,
                botanicalName = input.botanicalName,
                inciName = input.inciName,
                synonyms = input.synonyms,
                originInfo = input.originInfo,
                plantPart = input.plantPart,
                extractionMethod = input.extractionMethod,
                aromaCharacter = input.aromaCharacter,
                supplierName = input.supplierName,
                brandName = input.brandName,
                ingredientNotes = input.ingredientNotes
            )
        ) {
            is DomainResult.Failure -> return@withLock textCheck
            is DomainResult.Success -> textCheck.data
        }

        try {
            val now = clockProvider.nowEpochMillis()
            var outcome: DomainResult<EssentialOilIngredientDetail>? = null
            database.withTransaction {
                val guard = verifyOwnerAndModuleEnabled(
                    session = session,
                    nowEpochMillis = now,
                    requiredEntitlement = LicenseEntitlement.LOCAL_CATALOG
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val ingredientId = idGenerator()
                val entity = EssentialOilIngredientEntity(
                    id = ingredientId,
                    tenantId = tenantId,
                    commonName = clean.commonName,
                    botanicalName = clean.botanicalName,
                    inciName = clean.inciName,
                    synonyms = clean.synonyms,
                    originInfo = clean.originInfo,
                    plantPart = clean.plantPart,
                    extractionMethod = clean.extractionMethod,
                    aromaCharacter = clean.aromaCharacter,
                    supplierName = clean.supplierName,
                    brandName = clean.brandName,
                    ingredientNotes = clean.ingredientNotes,
                    status = EssentialOilRecordStatus.ACTIVE.name,
                    createdBy = session.userId.value,
                    updatedBy = session.userId.value,
                    createdAt = now,
                    updatedAt = now
                )
                essentialOilDao.insertIngredient(entity)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = EssentialOilConstants.AUDIT_ACTION_INGREDIENT_CREATED,
                    objectType = EssentialOilConstants.AUDIT_OBJECT_INGREDIENT,
                    objectId = ingredientId,
                    reason = "OWNER menambahkan master bahan essential oil",
                    changeSummary = "common_name=${clean.commonName};botanical=${clean.botanicalName ?: "NULL"}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = loadIngredientDetailInternal(tenantId, ingredientId, operationId = ingredientId)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal membuat data bahan essential oil."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: SQLiteException) {
            mapSqliteFailure(ex, "Gagal menyimpan master bahan essential oil.")
        }
    }

    override suspend fun updateIngredient(
        session: SessionContext,
        input: UpdateEssentialOilIngredientInput
    ): DomainResult<EssentialOilIngredientDetail> = writeMutex.withLock {
        val clean = when (
            val textCheck = EssentialOilValidator.validateIngredientFields(
                commonName = input.commonName,
                botanicalName = input.botanicalName,
                inciName = input.inciName,
                synonyms = input.synonyms,
                originInfo = input.originInfo,
                plantPart = input.plantPart,
                extractionMethod = input.extractionMethod,
                aromaCharacter = input.aromaCharacter,
                supplierName = input.supplierName,
                brandName = input.brandName,
                ingredientNotes = input.ingredientNotes
            )
        ) {
            is DomainResult.Failure -> return@withLock textCheck
            is DomainResult.Success -> textCheck.data
        }

        try {
            val now = clockProvider.nowEpochMillis()
            var outcome: DomainResult<EssentialOilIngredientDetail>? = null
            database.withTransaction {
                val guard = verifyOwnerAndModuleEnabled(
                    session = session,
                    nowEpochMillis = now,
                    requiredEntitlement = LicenseEntitlement.LOCAL_CATALOG
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val existing = essentialOilDao.getIngredientById(tenantId, input.ingredientId.trim())
                    ?: run {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Bahan essential oil tidak ditemukan pada toko aktif."
                        )
                        return@withTransaction
                    }

                val updated = existing.copy(
                    commonName = clean.commonName,
                    botanicalName = clean.botanicalName,
                    inciName = clean.inciName,
                    synonyms = clean.synonyms,
                    originInfo = clean.originInfo,
                    plantPart = clean.plantPart,
                    extractionMethod = clean.extractionMethod,
                    aromaCharacter = clean.aromaCharacter,
                    supplierName = clean.supplierName,
                    brandName = clean.brandName,
                    ingredientNotes = clean.ingredientNotes,
                    status = input.status.name,
                    updatedBy = session.userId.value,
                    updatedAt = maxOf(now, existing.updatedAt)
                )
                essentialOilDao.updateIngredient(updated)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = EssentialOilConstants.AUDIT_ACTION_INGREDIENT_UPDATED,
                    objectType = EssentialOilConstants.AUDIT_OBJECT_INGREDIENT,
                    objectId = existing.id,
                    reason = "OWNER memperbarui master bahan essential oil",
                    changeSummary = "common_name=${clean.commonName};status=${input.status.name}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = loadIngredientDetailInternal(tenantId, existing.id, operationId = existing.id)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui data bahan essential oil."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: SQLiteException) {
            mapSqliteFailure(ex, "Gagal memperbarui master bahan essential oil.")
        }
    }

    override suspend fun listIngredients(
        session: SessionContext,
        query: String,
        statusFilter: EssentialOilRecordStatus?,
        limit: Int
    ): DomainResult<List<EssentialOilIngredientSummary>> = try {
        val now = clockProvider.nowEpochMillis()
        val guard = verifyOwnerAndModuleEnabled(
            session = session,
            nowEpochMillis = now,
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val tenantId = session.tenantId.value
            val cleanQuery = query.trim().lowercase(Locale.ROOT)
            val hasQuery = if (cleanQuery.isEmpty()) 0 else 1
            val likePattern = if (hasQuery == 1) toContainsLikePattern(cleanQuery) else ""
            val safeLimit = limit.coerceIn(1, 500)

            val entities = essentialOilDao.listIngredients(
                tenantId = tenantId,
                hasQuery = hasQuery,
                likePattern = likePattern,
                statusFilter = statusFilter?.name,
                limit = safeLimit
            )
            if (entities.isEmpty()) {
                DomainResult.Success(emptyList())
            } else {
                val refsByIngredient = essentialOilDao
                    .listSafetyReferencesForIngredients(tenantId, entities.map { it.id })
                    .groupBy { it.ingredientId }
                val summaries = entities.map { entity ->
                    val refs = refsByIngredient[entity.id].orEmpty().map { it.toRecord() }
                    entity.toSummary(refs)
                }
                DomainResult.Success(summaries)
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (ex: SQLiteException) {
        mapSqliteFailure(ex, "Gagal membaca daftar bahan essential oil.")
    }

    override suspend fun getIngredientDetail(
        session: SessionContext,
        ingredientId: String
    ): DomainResult<EssentialOilIngredientDetail> = try {
        val now = clockProvider.nowEpochMillis()
        val guard = verifyOwnerAndModuleEnabled(
            session = session,
            nowEpochMillis = now,
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            loadIngredientDetailInternal(session.tenantId.value, ingredientId.trim())
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (ex: SQLiteException) {
        mapSqliteFailure(ex, "Gagal membaca detail bahan essential oil.")
    }

    override suspend fun addSafetyReference(
        session: SessionContext,
        input: AddEssentialOilSafetyReferenceInput
    ): DomainResult<EssentialOilSafetyReferenceRecord> = writeMutex.withLock {
        val clean = when (
            val refCheck = EssentialOilValidator.validateSafetyReferenceFields(
                sourceType = input.sourceType,
                publisherName = input.publisherName,
                documentTitle = input.documentTitle,
                documentVersion = input.documentVersion,
                publishedAtEpochMillis = input.publishedAtEpochMillis,
                reviewedAtEpochMillis = input.reviewedAtEpochMillis,
                referenceLocator = input.referenceLocator,
                sourceUrl = input.sourceUrl,
                reviewStatus = input.reviewStatus,
                reviewNotes = input.reviewNotes
            )
        ) {
            is DomainResult.Failure -> return@withLock refCheck
            is DomainResult.Success -> refCheck.data
        }

        try {
            val now = clockProvider.nowEpochMillis()
            var outcome: DomainResult<EssentialOilSafetyReferenceRecord>? = null
            database.withTransaction {
                val guard = verifyOwnerAndModuleEnabled(
                    session = session,
                    nowEpochMillis = now,
                    requiredEntitlement = LicenseEntitlement.LOCAL_CATALOG
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val ingredient = essentialOilDao.getIngredientById(tenantId, input.ingredientId.trim())
                    ?: run {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Bahan essential oil tujuan tidak ditemukan pada toko aktif."
                        )
                        return@withTransaction
                    }

                val refId = idGenerator()
                val effectiveReviewedAt = if (clean.reviewStatus == SafetyReviewStatus.REVIEWED) {
                    clean.reviewedAtEpochMillis ?: now
                } else {
                    clean.reviewedAtEpochMillis
                }
                val entity = EssentialOilSafetyReferenceEntity(
                    id = refId,
                    tenantId = tenantId,
                    ingredientId = ingredient.id,
                    sourceType = clean.sourceType.name,
                    publisherName = clean.publisherName,
                    documentTitle = clean.documentTitle,
                    documentVersion = clean.documentVersion,
                    publishedAt = clean.publishedAtEpochMillis,
                    reviewedAt = effectiveReviewedAt,
                    referenceLocator = clean.referenceLocator,
                    sourceUrl = clean.sourceUrl,
                    reviewStatus = clean.reviewStatus.name,
                    reviewNotes = clean.reviewNotes,
                    createdBy = session.userId.value,
                    createdAt = now,
                    updatedAt = now
                )
                essentialOilDao.insertSafetyReference(entity)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = EssentialOilConstants.AUDIT_ACTION_REFERENCE_ADDED,
                    objectType = EssentialOilConstants.AUDIT_OBJECT_REFERENCE,
                    objectId = refId,
                    reason = "OWNER menambahkan referensi keselamatan essential oil",
                    changeSummary = "ingredient_id=${ingredient.id};source_type=${clean.sourceType.name};review_status=${clean.reviewStatus.name}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = DomainResult.Success(entity.toRecord(), operationId = refId)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan referensi keselamatan essential oil."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: SQLiteException) {
            mapSqliteFailure(ex, "Gagal menyimpan referensi keselamatan essential oil.")
        }
    }

    override suspend fun updateSafetyReference(
        session: SessionContext,
        input: UpdateEssentialOilSafetyReferenceInput
    ): DomainResult<EssentialOilSafetyReferenceRecord> = writeMutex.withLock {
        val clean = when (
            val refCheck = EssentialOilValidator.validateSafetyReferenceFields(
                sourceType = input.sourceType,
                publisherName = input.publisherName,
                documentTitle = input.documentTitle,
                documentVersion = input.documentVersion,
                publishedAtEpochMillis = input.publishedAtEpochMillis,
                reviewedAtEpochMillis = input.reviewedAtEpochMillis,
                referenceLocator = input.referenceLocator,
                sourceUrl = input.sourceUrl,
                reviewStatus = input.reviewStatus,
                reviewNotes = input.reviewNotes
            )
        ) {
            is DomainResult.Failure -> return@withLock refCheck
            is DomainResult.Success -> refCheck.data
        }

        try {
            val now = clockProvider.nowEpochMillis()
            var outcome: DomainResult<EssentialOilSafetyReferenceRecord>? = null
            database.withTransaction {
                val guard = verifyOwnerAndModuleEnabled(
                    session = session,
                    nowEpochMillis = now,
                    requiredEntitlement = LicenseEntitlement.LOCAL_CATALOG
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val existing = essentialOilDao.getSafetyReferenceById(tenantId, input.referenceId.trim())
                    ?: run {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Referensi keselamatan tidak ditemukan pada toko aktif."
                        )
                        return@withTransaction
                    }

                val effectiveReviewedAt = if (clean.reviewStatus == SafetyReviewStatus.REVIEWED) {
                    clean.reviewedAtEpochMillis ?: existing.reviewedAt ?: now
                } else {
                    clean.reviewedAtEpochMillis
                }
                val updated = existing.copy(
                    sourceType = clean.sourceType.name,
                    publisherName = clean.publisherName,
                    documentTitle = clean.documentTitle,
                    documentVersion = clean.documentVersion,
                    publishedAt = clean.publishedAtEpochMillis,
                    reviewedAt = effectiveReviewedAt,
                    referenceLocator = clean.referenceLocator,
                    sourceUrl = clean.sourceUrl,
                    reviewStatus = clean.reviewStatus.name,
                    reviewNotes = clean.reviewNotes,
                    updatedAt = maxOf(now, existing.updatedAt)
                )
                essentialOilDao.updateSafetyReference(updated)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = EssentialOilConstants.AUDIT_ACTION_REFERENCE_UPDATED,
                    objectType = EssentialOilConstants.AUDIT_OBJECT_REFERENCE,
                    objectId = existing.id,
                    reason = "OWNER memperbarui referensi keselamatan essential oil",
                    changeSummary = "reference_id=${existing.id};review_status=${clean.reviewStatus.name}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = DomainResult.Success(updated.toRecord(), operationId = existing.id)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui referensi keselamatan."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: SQLiteException) {
            mapSqliteFailure(ex, "Gagal memperbarui referensi keselamatan essential oil.")
        }
    }

    override suspend fun listSafetyReferences(
        session: SessionContext,
        ingredientId: String
    ): DomainResult<List<EssentialOilSafetyReferenceRecord>> = try {
        val now = clockProvider.nowEpochMillis()
        val guard = verifyOwnerAndModuleEnabled(
            session = session,
            nowEpochMillis = now,
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val tenantId = session.tenantId.value
            val cleanId = ingredientId.trim()
            val ingredient = essentialOilDao.getIngredientById(tenantId, cleanId)
                ?: return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Bahan essential oil tidak ditemukan pada toko aktif."
                )
            val refs = essentialOilDao.listSafetyReferencesForIngredient(tenantId, ingredient.id)
                .map { it.toRecord() }
            DomainResult.Success(refs)
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (ex: SQLiteException) {
        mapSqliteFailure(ex, "Gagal membaca daftar referensi keselamatan.")
    }

    override suspend fun saveFormula(
        session: SessionContext,
        input: CreateEssentialOilFormulaInput
    ): DomainResult<EssentialOilFormulaDetail> = writeMutex.withLock {
        val cleanKey = input.idempotencyKey.trim()
        if (cleanKey.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Idempotency key wajib tersedia."
            )
        }
        val cleanText = when (
            val textCheck = EssentialOilValidator.validateFormulaTextFields(
                formulaName = input.formulaName,
                intendedPurpose = input.intendedPurpose,
                formulaNotes = input.formulaNotes,
                testNotes = input.testNotes
            )
        ) {
            is DomainResult.Failure -> return@withLock textCheck
            is DomainResult.Success -> textCheck.data
        }

        val validatedComponents = when (
            val compCheck = EssentialOilValidator.validateAndAllocateComposition(
                formulaType = input.formulaType,
                targetTotalMl = input.targetTotalMl,
                components = input.components
            )
        ) {
            is DomainResult.Failure -> return@withLock compCheck
            is DomainResult.Success -> compCheck.data
        }

        try {
            val now = clockProvider.nowEpochMillis()
            var outcome: DomainResult<EssentialOilFormulaDetail>? = null
            database.withTransaction {
                val guard = verifyOwnerAndModuleEnabled(
                    session = session,
                    nowEpochMillis = now,
                    requiredEntitlement = LicenseEntitlement.LOCAL_CATALOG
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val existingIdemp = essentialOilDao.getVersionByIdempotencyKey(tenantId, cleanKey)
                if (existingIdemp != null) {
                    outcome = handleIdempotentReplay(
                        tenantId = tenantId,
                        existingVersion = existingIdemp,
                        expectedFormulaId = null,
                        formulaName = cleanText.formulaName,
                        formulaType = input.formulaType,
                        intendedPurpose = cleanText.intendedPurpose,
                        exposureContext = input.exposureContext,
                        targetTotalMl = input.targetTotalMl,
                        formulaNotes = cleanText.formulaNotes,
                        testNotes = cleanText.testNotes,
                        validatedComponents = validatedComponents
                    )
                    return@withTransaction
                }

                val resolved = resolveComponentsForSave(tenantId, validatedComponents)
                if (resolved is DomainResult.Failure) {
                    outcome = resolved
                    return@withTransaction
                }
                val resolvedList = (resolved as DomainResult.Success).data

                val (_, safetyNoticeSnapshot) = EssentialOilValidator.synthesizeFormulaSafetyNotice(
                    resolvedList.map { it.assessment }
                )

                val formulaId = idGenerator()
                val versionId = idGenerator()
                val header = EssentialOilFormulaEntity(
                    id = formulaId,
                    tenantId = tenantId,
                    formulaName = cleanText.formulaName,
                    formulaType = input.formulaType.name,
                    intendedPurpose = cleanText.intendedPurpose,
                    exposureContext = input.exposureContext.name,
                    status = EssentialOilRecordStatus.ACTIVE.name,
                    latestVersionNumber = 1,
                    createdBy = session.userId.value,
                    updatedBy = session.userId.value,
                    createdAt = now,
                    updatedAt = now
                )
                val version = EssentialOilFormulaVersionEntity(
                    id = versionId,
                    tenantId = tenantId,
                    formulaId = formulaId,
                    versionNumber = 1,
                    formulaNameSnapshot = cleanText.formulaName,
                    formulaTypeSnapshot = input.formulaType.name,
                    intendedPurposeSnapshot = cleanText.intendedPurpose,
                    exposureContextSnapshot = input.exposureContext.name,
                    targetTotalMl = if (input.formulaType == EssentialOilFormulaType.LAYERING) null else input.targetTotalMl,
                    formulaNotes = cleanText.formulaNotes,
                    testNotes = cleanText.testNotes,
                    safetyNoticeSnapshot = safetyNoticeSnapshot,
                    idempotencyKey = cleanKey,
                    createdBy = session.userId.value,
                    createdAt = now
                )
                val componentEntities = buildComponentEntities(
                    tenantId = tenantId,
                    versionId = versionId,
                    nowEpochMillis = now,
                    resolved = resolvedList
                )

                essentialOilDao.insertFormula(header)
                essentialOilDao.insertFormulaVersion(version)
                essentialOilDao.insertFormulaComponents(componentEntities)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = EssentialOilConstants.AUDIT_ACTION_FORMULA_CREATED,
                    objectType = EssentialOilConstants.AUDIT_OBJECT_FORMULA,
                    objectId = formulaId,
                    reason = "OWNER menyimpan formula essential oil v1",
                    changeSummary = "type=${input.formulaType.name};components=${resolvedList.size}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = loadFormulaDetailInternal(tenantId, formulaId, operationId = versionId)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan formula essential oil."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: SQLiteException) {
            mapSqliteFailure(ex, "Gagal menyimpan formula essential oil.")
        }
    }

    override suspend fun createFormulaVersion(
        session: SessionContext,
        input: CreateEssentialOilFormulaVersionInput
    ): DomainResult<EssentialOilFormulaDetail> = writeMutex.withLock {
        val cleanFormulaId = input.formulaId.trim()
        val cleanKey = input.idempotencyKey.trim()
        if (cleanFormulaId.isEmpty() || cleanKey.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID formula dan idempotency key versi wajib tersedia."
            )
        }
        val cleanText = when (
            val textCheck = EssentialOilValidator.validateFormulaTextFields(
                formulaName = input.formulaName,
                intendedPurpose = input.intendedPurpose,
                formulaNotes = input.formulaNotes,
                testNotes = input.testNotes
            )
        ) {
            is DomainResult.Failure -> return@withLock textCheck
            is DomainResult.Success -> textCheck.data
        }

        try {
            val now = clockProvider.nowEpochMillis()
            var outcome: DomainResult<EssentialOilFormulaDetail>? = null
            database.withTransaction {
                val guard = verifyOwnerAndModuleEnabled(
                    session = session,
                    nowEpochMillis = now,
                    requiredEntitlement = LicenseEntitlement.LOCAL_CATALOG
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val formula = essentialOilDao.getFormulaById(tenantId, cleanFormulaId)
                    ?: run {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Formula essential oil tidak ditemukan pada toko aktif."
                        )
                        return@withTransaction
                    }
                val formulaType = runCatching { EssentialOilFormulaType.valueOf(formula.formulaType) }
                    .getOrElse {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Tipe formula tersimpan tidak valid."
                        )
                        return@withTransaction
                    }

                val validatedComponents = when (
                    val compCheck = EssentialOilValidator.validateAndAllocateComposition(
                        formulaType = formulaType,
                        targetTotalMl = input.targetTotalMl,
                        components = input.components
                    )
                ) {
                    is DomainResult.Failure -> {
                        outcome = compCheck
                        return@withTransaction
                    }
                    is DomainResult.Success -> compCheck.data
                }

                val existingIdemp = essentialOilDao.getVersionByIdempotencyKey(tenantId, cleanKey)
                if (existingIdemp != null) {
                    outcome = handleIdempotentReplay(
                        tenantId = tenantId,
                        existingVersion = existingIdemp,
                        expectedFormulaId = formula.id,
                        formulaName = cleanText.formulaName,
                        formulaType = formulaType,
                        intendedPurpose = cleanText.intendedPurpose,
                        exposureContext = input.exposureContext,
                        targetTotalMl = input.targetTotalMl,
                        formulaNotes = cleanText.formulaNotes,
                        testNotes = cleanText.testNotes,
                        validatedComponents = validatedComponents
                    )
                    return@withTransaction
                }

                val resolved = resolveComponentsForSave(tenantId, validatedComponents)
                if (resolved is DomainResult.Failure) {
                    outcome = resolved
                    return@withTransaction
                }
                val resolvedList = (resolved as DomainResult.Success).data

                val nextVersionNumber = maxOf(
                    formula.latestVersionNumber,
                    essentialOilDao.getMaxVersionNumber(tenantId, formula.id)
                ) + 1
                val (_, safetyNoticeSnapshot) = EssentialOilValidator.synthesizeFormulaSafetyNotice(
                    resolvedList.map { it.assessment }
                )

                val versionId = idGenerator()
                val version = EssentialOilFormulaVersionEntity(
                    id = versionId,
                    tenantId = tenantId,
                    formulaId = formula.id,
                    versionNumber = nextVersionNumber,
                    formulaNameSnapshot = cleanText.formulaName,
                    formulaTypeSnapshot = formulaType.name,
                    intendedPurposeSnapshot = cleanText.intendedPurpose,
                    exposureContextSnapshot = input.exposureContext.name,
                    targetTotalMl = if (formulaType == EssentialOilFormulaType.LAYERING) null else input.targetTotalMl,
                    formulaNotes = cleanText.formulaNotes,
                    testNotes = cleanText.testNotes,
                    safetyNoticeSnapshot = safetyNoticeSnapshot,
                    idempotencyKey = cleanKey,
                    createdBy = session.userId.value,
                    createdAt = now
                )
                val updatedHeader = formula.copy(
                    formulaName = cleanText.formulaName,
                    intendedPurpose = cleanText.intendedPurpose,
                    exposureContext = input.exposureContext.name,
                    latestVersionNumber = nextVersionNumber,
                    updatedBy = session.userId.value,
                    updatedAt = maxOf(now, formula.updatedAt)
                )
                val componentEntities = buildComponentEntities(
                    tenantId = tenantId,
                    versionId = versionId,
                    nowEpochMillis = now,
                    resolved = resolvedList
                )

                essentialOilDao.updateFormula(updatedHeader)
                essentialOilDao.insertFormulaVersion(version)
                essentialOilDao.insertFormulaComponents(componentEntities)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = EssentialOilConstants.AUDIT_ACTION_VERSION_APPENDED,
                    objectType = EssentialOilConstants.AUDIT_OBJECT_VERSION,
                    objectId = versionId,
                    reason = "OWNER menambahkan versi formula essential oil v$nextVersionNumber",
                    changeSummary = "formula_id=${formula.id};version=$nextVersionNumber",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = loadFormulaDetailInternal(tenantId, formula.id, operationId = versionId)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menambahkan versi baru formula essential oil."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: SQLiteException) {
            mapSqliteFailure(ex, "Gagal menambahkan versi baru formula essential oil.")
        }
    }

    override suspend fun listFormulas(
        session: SessionContext,
        query: String,
        statusFilter: EssentialOilRecordStatus?,
        limit: Int
    ): DomainResult<List<EssentialOilFormulaSummary>> = try {
        val now = clockProvider.nowEpochMillis()
        val guard = verifyOwnerAndModuleEnabled(
            session = session,
            nowEpochMillis = now,
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val tenantId = session.tenantId.value
            val cleanQuery = query.trim().lowercase(Locale.ROOT)
            val hasQuery = if (cleanQuery.isEmpty()) 0 else 1
            val likePattern = if (hasQuery == 1) toContainsLikePattern(cleanQuery) else ""
            val safeLimit = limit.coerceIn(1, 500)

            val formulas = essentialOilDao.listFormulas(
                tenantId = tenantId,
                hasQuery = hasQuery,
                likePattern = likePattern,
                statusFilter = statusFilter?.name,
                limit = safeLimit
            )
            if (formulas.isEmpty()) {
                DomainResult.Success(emptyList())
            } else {
                val versions = essentialOilDao.listVersionsForFormulas(tenantId, formulas.map { it.id })
                val latestByFormula = versions
                    .groupBy { it.formulaId }
                    .mapValues { (_, list) -> list.maxByOrNull { it.versionNumber } }
                val latestVersionIds = latestByFormula.values.mapNotNull { it?.id }
                val componentsByVersion = if (latestVersionIds.isEmpty()) {
                    emptyMap()
                } else {
                    essentialOilDao.listComponentsForVersions(tenantId, latestVersionIds)
                        .groupBy { it.formulaVersionId }
                }
                val summaries = formulas.map { header ->
                    val latest = latestByFormula[header.id]
                    val comps = latest?.let { componentsByVersion[it.id] }.orEmpty()
                    buildFormulaSummary(header, latest, comps)
                }
                DomainResult.Success(summaries)
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (ex: SQLiteException) {
        mapSqliteFailure(ex, "Gagal membaca daftar formula essential oil.")
    }

    override suspend fun getFormulaDetail(
        session: SessionContext,
        formulaId: String
    ): DomainResult<EssentialOilFormulaDetail> = try {
        val now = clockProvider.nowEpochMillis()
        val guard = verifyOwnerAndModuleEnabled(
            session = session,
            nowEpochMillis = now,
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            loadFormulaDetailInternal(session.tenantId.value, formulaId.trim())
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (ex: SQLiteException) {
        mapSqliteFailure(ex, "Gagal membaca detail formula essential oil.")
    }

    override suspend fun setFormulaStatus(
        session: SessionContext,
        input: SetEssentialOilFormulaStatusInput
    ): DomainResult<EssentialOilFormulaSummary> = writeMutex.withLock {
        try {
            val now = clockProvider.nowEpochMillis()
            var outcome: DomainResult<EssentialOilFormulaSummary>? = null
            database.withTransaction {
                val guard = verifyOwnerAndModuleEnabled(
                    session = session,
                    nowEpochMillis = now,
                    requiredEntitlement = LicenseEntitlement.LOCAL_CATALOG
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val formula = essentialOilDao.getFormulaById(tenantId, input.formulaId.trim())
                    ?: run {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Formula essential oil tidak ditemukan pada toko aktif."
                        )
                        return@withTransaction
                    }

                if (formula.status != input.status.name) {
                    val updated = formula.copy(
                        status = input.status.name,
                        updatedBy = session.userId.value,
                        updatedAt = maxOf(now, formula.updatedAt)
                    )
                    essentialOilDao.updateFormula(updated)

                    AuditHashChain.append(
                        dao = database.onboardingLicenseDao(),
                        tenantId = tenantId,
                        actorUserId = session.userId.value,
                        action = if (input.status == EssentialOilRecordStatus.ARCHIVED) {
                            EssentialOilConstants.AUDIT_ACTION_FORMULA_ARCHIVED
                        } else {
                            EssentialOilConstants.AUDIT_ACTION_FORMULA_REACTIVATED
                        },
                        objectType = EssentialOilConstants.AUDIT_OBJECT_FORMULA,
                        objectId = formula.id,
                        reason = if (input.status == EssentialOilRecordStatus.ARCHIVED) {
                            "OWNER mengarsipkan formula essential oil"
                        } else {
                            "OWNER mengaktifkan kembali formula essential oil"
                        },
                        changeSummary = "formula_id=${formula.id};status=${input.status.name}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )
                }

                val detail = loadFormulaDetailInternal(tenantId, formula.id, operationId = formula.id)
                outcome = when (detail) {
                    is DomainResult.Success -> DomainResult.Success(detail.data.summary, operationId = formula.id)
                    is DomainResult.Failure -> detail
                }
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui status formula essential oil."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: SQLiteException) {
            mapSqliteFailure(ex, "Gagal mengubah status formula essential oil.")
        }
    }

    override suspend fun prepareAiContextBoundary(
        session: SessionContext,
        requestId: String,
        ingredientIds: List<String>,
        exposureContext: ExposureContext,
        intendedPurpose: String?,
        optionalFragranceKnowledgeContexts: List<FragranceKnowledgeContextItem>
    ): DomainResult<EssentialOilAiContextBoundary> = try {
        val now = clockProvider.nowEpochMillis()
        val guard = verifyOwnerAndModuleEnabled(
            session = session,
            nowEpochMillis = now,
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val tenantId = session.tenantId.value
            val cleanIds = ingredientIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (cleanIds.isEmpty()) {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Minimal satu bahan essential oil harus dipilih untuk konteks AI."
                )
            } else {
                val details = mutableListOf<EssentialOilIngredientDetail>()
                for (id in cleanIds) {
                    val loaded = loadIngredientDetailInternal(tenantId, id)
                    if (loaded is DomainResult.Failure) {
                        return loaded
                    }
                    val detail = (loaded as DomainResult.Success).data
                    if (detail.ingredient.status != EssentialOilRecordStatus.ACTIVE) {
                        return DomainResult.Failure(
                            code = ErrorCode.ITEM_INACTIVE,
                            safeMessage = "Bahan '${detail.ingredient.commonName}' sedang diarsipkan."
                        )
                    }
                    details += detail
                }
                EssentialOilValidator.buildAiContextBoundary(
                    requestId = requestId,
                    exposureContext = exposureContext,
                    intendedPurpose = intendedPurpose,
                    selectedDetails = details,
                    optionalFragranceKnowledgeContexts = optionalFragranceKnowledgeContexts
                )
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (ex: SQLiteException) {
        mapSqliteFailure(ex, "Gagal menyiapkan batas konteks AI essential oil.")
    }

    private suspend fun verifyOwnerAccess(
        session: SessionContext,
        nowEpochMillis: Long,
        requiredEntitlement: LicenseEntitlement
    ): DomainResult<Unit> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        if (session.role != UserRole.OWNER) {
            return DomainResult.Failure(
                code = ErrorCode.OWNER_PERMISSION_REQUIRED,
                safeMessage = "Modul Essential Oil hanya dapat diakses oleh Pemilik Toko (OWNER).",
                retryable = false
            )
        }
        return LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = nowEpochMillis,
            requireOwner = true,
            requiredPermissions = emptySet(),
            requiredEntitlement = requiredEntitlement,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
    }

    private suspend fun verifyOwnerAndModuleEnabled(
        session: SessionContext,
        nowEpochMillis: Long,
        requiredEntitlement: LicenseEntitlement
    ): DomainResult<Unit> {
        val ownerCheck = verifyOwnerAccess(session, nowEpochMillis, requiredEntitlement)
        if (ownerCheck is DomainResult.Failure) return ownerCheck
        val meta = appMetadataDao.get(EssentialOilConstants.moduleMetadataKey(session.tenantId))
        if (meta?.value != MODULE_VALUE_ENABLED) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Modul Essential Oil sedang nonaktif. Aktifkan terlebih dahulu oleh Pemilik Toko (OWNER).",
                retryable = false
            )
        }
        return DomainResult.Success(Unit)
    }

    private suspend fun resolveComponentsForSave(
        tenantId: String,
        validated: List<EssentialOilValidatedComponent>
    ): DomainResult<List<ResolvedEssentialOilComponent>> {
        val ids = validated.map { it.ingredientId }
        val entitiesById = essentialOilDao.getIngredientsByIds(tenantId, ids).associateBy { it.id }
        val refsByIngredient = essentialOilDao.listSafetyReferencesForIngredients(tenantId, ids)
            .groupBy { it.ingredientId }

        val resolved = ArrayList<ResolvedEssentialOilComponent>(validated.size)
        for (item in validated) {
            val entity = entitiesById[item.ingredientId]
                ?: return DomainResult.Failure(
                    code = ErrorCode.ITEM_INACTIVE,
                    safeMessage = "Bahan essential oil tidak ditemukan pada toko aktif."
                )
            if (entity.status != EssentialOilRecordStatus.ACTIVE.name) {
                return DomainResult.Failure(
                    code = ErrorCode.ITEM_INACTIVE,
                    safeMessage = "Bahan '${entity.commonName}' sedang diarsipkan dan tidak dapat dipilih."
                )
            }
            val refs = refsByIngredient[entity.id].orEmpty().map { it.toRecord() }
            val assessment = EssentialOilValidator.summarizeIngredientSafety(entity.commonName, refs)
            resolved += ResolvedEssentialOilComponent(
                validated = item,
                ingredient = entity,
                assessment = assessment
            )
        }
        return DomainResult.Success(resolved)
    }

    private suspend fun handleIdempotentReplay(
        tenantId: String,
        existingVersion: EssentialOilFormulaVersionEntity,
        expectedFormulaId: String?,
        formulaName: String,
        formulaType: EssentialOilFormulaType,
        intendedPurpose: String?,
        exposureContext: ExposureContext,
        targetTotalMl: Int?,
        formulaNotes: String?,
        testNotes: String?,
        validatedComponents: List<EssentialOilValidatedComponent>
    ): DomainResult<EssentialOilFormulaDetail> {
        if (expectedFormulaId != null && existingVersion.formulaId != expectedFormulaId) {
            return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Kunci idempotensi sudah terpakai untuk formula lain."
            )
        }
        val expectedTargetMl = if (formulaType == EssentialOilFormulaType.LAYERING) null else targetTotalMl
        val existingComponents = essentialOilDao.listComponentsForVersions(tenantId, listOf(existingVersion.id))
            .sortedBy { it.componentOrder }
        val sameHeader = existingVersion.formulaNameSnapshot == formulaName &&
            existingVersion.formulaTypeSnapshot == formulaType.name &&
            existingVersion.intendedPurposeSnapshot == intendedPurpose &&
            existingVersion.exposureContextSnapshot == exposureContext.name &&
            existingVersion.targetTotalMl == expectedTargetMl &&
            existingVersion.formulaNotes == formulaNotes &&
            existingVersion.testNotes == testNotes
        val sameComponents = existingComponents.size == validatedComponents.size &&
            existingComponents.zip(validatedComponents).all { (saved, incoming) ->
                saved.componentOrder == incoming.componentOrder &&
                    saved.ingredientId == incoming.ingredientId &&
                    saved.percentage == incoming.percentage &&
                    saved.calculatedVolumeMl == incoming.calculatedVolumeMl
            }

        return if (sameHeader && sameComponents) {
            loadFormulaDetailInternal(tenantId, existingVersion.formulaId, operationId = existingVersion.id)
        } else {
            DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Permintaan duplikat ditemukan dengan isi formula essential oil yang berbeda."
            )
        }
    }

    private suspend fun loadIngredientDetailInternal(
        tenantId: String,
        ingredientId: String,
        operationId: String? = null
    ): DomainResult<EssentialOilIngredientDetail> {
        val entity = essentialOilDao.getIngredientById(tenantId, ingredientId)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Bahan essential oil tidak ditemukan pada toko aktif."
            )
        val refs = essentialOilDao.listSafetyReferencesForIngredient(tenantId, entity.id)
            .map { it.toRecord() }
        return DomainResult.Success(
            EssentialOilIngredientDetail(
                ingredient = entity.toSummary(refs),
                references = refs
            ),
            operationId = operationId
        )
    }

    private suspend fun loadFormulaDetailInternal(
        tenantId: String,
        formulaId: String,
        operationId: String? = null
    ): DomainResult<EssentialOilFormulaDetail> {
        val header = essentialOilDao.getFormulaById(tenantId, formulaId)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Formula essential oil tidak ditemukan pada toko aktif."
            )
        val versions = essentialOilDao.listVersionsForFormula(tenantId, header.id)
        val components = if (versions.isEmpty()) {
            emptyList()
        } else {
            essentialOilDao.listComponentsForVersions(tenantId, versions.map { it.id })
        }
        val componentsByVersion = components.groupBy { it.formulaVersionId }

        val versionRecords = versions.map { v ->
            val comps = componentsByVersion[v.id].orEmpty().sortedBy { it.componentOrder }
            EssentialOilFormulaVersionRecord(
                id = v.id,
                formulaId = v.formulaId,
                versionNumber = v.versionNumber,
                formulaNameSnapshot = v.formulaNameSnapshot,
                formulaTypeSnapshot = runCatching { EssentialOilFormulaType.valueOf(v.formulaTypeSnapshot) }
                    .getOrDefault(EssentialOilFormulaType.BLENDING),
                intendedPurposeSnapshot = v.intendedPurposeSnapshot,
                exposureContextSnapshot = runCatching { ExposureContext.valueOf(v.exposureContextSnapshot) }
                    .getOrDefault(ExposureContext.UNSPECIFIED),
                targetTotalMl = v.targetTotalMl,
                formulaNotes = v.formulaNotes,
                testNotes = v.testNotes,
                safetyNoticeSnapshot = v.safetyNoticeSnapshot,
                createdBy = v.createdBy,
                createdAtEpochMillis = v.createdAt,
                components = comps.map { c ->
                    EssentialOilFormulaComponentSnapshot(
                        id = c.id,
                        componentOrder = c.componentOrder,
                        ingredientId = c.ingredientId,
                        commonNameSnapshot = c.commonNameSnapshot,
                        botanicalNameSnapshot = c.botanicalNameSnapshot,
                        inciNameSnapshot = c.inciNameSnapshot,
                        originInfoSnapshot = c.originInfoSnapshot,
                        plantPartSnapshot = c.plantPartSnapshot,
                        extractionMethodSnapshot = c.extractionMethodSnapshot,
                        aromaCharacterSnapshot = c.aromaCharacterSnapshot,
                        percentage = c.percentage,
                        calculatedVolumeMl = c.calculatedVolumeMl,
                        safetyStatusSnapshot = runCatching {
                            IngredientSafetySummaryStatus.valueOf(c.safetyStatusSnapshot)
                        }.getOrDefault(IngredientSafetySummaryStatus.NO_REFERENCE),
                        safetyReferenceSnapshot = c.safetyReferenceSnapshot
                    )
                }
            )
        }

        val latestVersion = versions.maxByOrNull { it.versionNumber }
        val latestComponents = latestVersion?.let { componentsByVersion[it.id] }.orEmpty()
        return DomainResult.Success(
            EssentialOilFormulaDetail(
                summary = buildFormulaSummary(header, latestVersion, latestComponents),
                versions = versionRecords
            ),
            operationId = operationId
        )
    }

    private fun buildFormulaSummary(
        header: EssentialOilFormulaEntity,
        latestVersion: EssentialOilFormulaVersionEntity?,
        latestComponents: List<EssentialOilFormulaComponentEntity>
    ): EssentialOilFormulaSummary {
        val type = runCatching { EssentialOilFormulaType.valueOf(header.formulaType) }
            .getOrDefault(EssentialOilFormulaType.BLENDING)
        val sorted = latestComponents.sortedBy { it.componentOrder }
        val preview = when (type) {
            EssentialOilFormulaType.BLENDING -> sorted.joinToString(" + ") { comp ->
                "${comp.commonNameSnapshot} ${comp.percentage ?: 0}%"
            }
            EssentialOilFormulaType.LAYERING -> sorted.joinToString(" -> ") { comp ->
                "${comp.componentOrder}. ${comp.commonNameSnapshot}"
            }
        }
        val notice = latestVersion?.safetyNoticeSnapshot ?: EssentialOilConstants.EXPERIMENTAL_DISCLAIMER
        val hasWarning = notice.contains(EssentialOilConstants.UNVERIFIED_NOTICE_PREFIX, ignoreCase = true) ||
            sorted.any { it.safetyStatusSnapshot != IngredientSafetySummaryStatus.OWNER_REVIEWED_NOT_CERTIFIED.name }

        return EssentialOilFormulaSummary(
            id = header.id,
            tenantId = TenantId(header.tenantId),
            formulaName = header.formulaName,
            formulaType = type,
            intendedPurpose = header.intendedPurpose,
            exposureContext = runCatching { ExposureContext.valueOf(header.exposureContext) }
                .getOrDefault(ExposureContext.UNSPECIFIED),
            status = runCatching { EssentialOilRecordStatus.valueOf(header.status) }
                .getOrDefault(EssentialOilRecordStatus.ACTIVE),
            latestVersionNumber = header.latestVersionNumber,
            latestTargetTotalMl = if (type == EssentialOilFormulaType.LAYERING) null else latestVersion?.targetTotalMl,
            latestCompositionPreview = preview,
            hasSafetyWarning = hasWarning,
            latestSafetyNoticeSnapshot = notice,
            createdBy = header.createdBy,
            updatedBy = header.updatedBy,
            createdAtEpochMillis = header.createdAt,
            updatedAtEpochMillis = header.updatedAt
        )
    }

    private fun buildComponentEntities(
        tenantId: String,
        versionId: String,
        nowEpochMillis: Long,
        resolved: List<ResolvedEssentialOilComponent>
    ): List<EssentialOilFormulaComponentEntity> = resolved.map { item ->
        EssentialOilFormulaComponentEntity(
            id = idGenerator(),
            tenantId = tenantId,
            formulaVersionId = versionId,
            ingredientId = item.ingredient.id,
            componentOrder = item.validated.componentOrder,
            commonNameSnapshot = item.ingredient.commonName,
            botanicalNameSnapshot = item.ingredient.botanicalName,
            inciNameSnapshot = item.ingredient.inciName,
            originInfoSnapshot = item.ingredient.originInfo,
            plantPartSnapshot = item.ingredient.plantPart,
            extractionMethodSnapshot = item.ingredient.extractionMethod,
            aromaCharacterSnapshot = item.ingredient.aromaCharacter,
            percentage = item.validated.percentage,
            calculatedVolumeMl = item.validated.calculatedVolumeMl,
            safetyStatusSnapshot = item.assessment.summaryStatus.name,
            safetyReferenceSnapshot = item.assessment.primaryReferenceSummary,
            createdAt = nowEpochMillis
        )
    }

    private fun EssentialOilIngredientEntity.toSummary(
        references: List<EssentialOilSafetyReferenceRecord>
    ): EssentialOilIngredientSummary {
        val assessment = EssentialOilValidator.summarizeIngredientSafety(commonName, references)
        return EssentialOilIngredientSummary(
            id = id,
            tenantId = TenantId(tenantId),
            commonName = commonName,
            botanicalName = botanicalName,
            inciName = inciName,
            synonyms = synonyms,
            originInfo = originInfo,
            plantPart = plantPart,
            extractionMethod = extractionMethod,
            aromaCharacter = aromaCharacter,
            supplierName = supplierName,
            brandName = brandName,
            ingredientNotes = ingredientNotes,
            status = runCatching { EssentialOilRecordStatus.valueOf(status) }
                .getOrDefault(EssentialOilRecordStatus.ACTIVE),
            safetyAssessment = assessment,
            createdBy = createdBy,
            updatedBy = updatedBy,
            createdAtEpochMillis = createdAt,
            updatedAtEpochMillis = updatedAt
        )
    }

    private fun EssentialOilSafetyReferenceEntity.toRecord(): EssentialOilSafetyReferenceRecord {
        val parsedSourceType = runCatching { EssentialOilSourceType.valueOf(sourceType) }
            .getOrDefault(EssentialOilSourceType.OTHER)
        val parsedStatus = runCatching { SafetyReviewStatus.valueOf(reviewStatus) }
            .getOrDefault(SafetyReviewStatus.UNREVIEWED)
        val warnings = EssentialOilValidator.computeReferenceCompletenessWarnings(
            sourceType = parsedSourceType,
            documentVersion = documentVersion,
            publishedAtEpochMillis = publishedAt,
            reviewedAtEpochMillis = reviewedAt,
            referenceLocator = referenceLocator,
            reviewStatus = parsedStatus
        )
        return EssentialOilSafetyReferenceRecord(
            id = id,
            tenantId = TenantId(tenantId),
            ingredientId = ingredientId,
            sourceType = parsedSourceType,
            publisherName = publisherName,
            documentTitle = documentTitle,
            documentVersion = documentVersion,
            publishedAtEpochMillis = publishedAt,
            reviewedAtEpochMillis = reviewedAt,
            referenceLocator = referenceLocator,
            sourceUrl = sourceUrl,
            reviewStatus = parsedStatus,
            reviewNotes = reviewNotes,
            createdBy = createdBy,
            createdAtEpochMillis = createdAt,
            updatedAtEpochMillis = updatedAt,
            completenessWarnings = warnings
        )
    }

    private fun mapSqliteFailure(
        ex: SQLiteException,
        defaultMessage: String
    ): DomainResult.Failure = when (ex) {
        is SQLiteFullException -> DomainResult.Failure(
            code = ErrorCode.STORAGE_FULL,
            safeMessage = "Penyimpanan perangkat penuh. Kosongkan ruang sebelum menyimpan data Essential Oil.",
            retryable = false
        )
        is SQLiteConstraintException -> DomainResult.Failure(
            code = ErrorCode.IDEMPOTENCY_CONFLICT,
            safeMessage = "Data Essential Oil berbenturan dengan batasan integritas atau keunikan penyimpanan.",
            retryable = false
        )
        else -> DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = defaultMessage,
            retryable = true
        )
    }

    private fun toContainsLikePattern(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        return "%$escaped%"
    }

    private data class ResolvedEssentialOilComponent(
        val validated: EssentialOilValidatedComponent,
        val ingredient: EssentialOilIngredientEntity,
        val assessment: EssentialOilIngredientSafetyAssessment
    )

    companion object {
        private const val MODULE_VALUE_ENABLED = "1"
        private const val MODULE_VALUE_DISABLED = "0"
    }
}
