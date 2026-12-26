package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.dao.SelectedCentralBlendLinkRow
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.PerfumeBlendFormulaComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PerfumeBlendFormulaEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PerfumeBlendFormulaVersionEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAllocatedComponent
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaCandidate
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaFilter
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaSearchResult
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAssistantConstants
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAssistantRepository
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaComponentSnapshot
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaDetail
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaStatus
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaSummary
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaVersionRecord
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendSourceType
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendVolumeAllocator
import com.sumberbarokah.posparfumrefill.domain.blendassistant.CreateBlendFormulaInput
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SaveBlendFormulaVersionInput
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SetBlendFormulaStatusInput
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogRepository
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerConstants
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import java.util.UUID

/**
 * Implementasi Room transaksional untuk T21 Perfume Blend Assistant.
 *
 * Isolasi ketat:
 * - Tidak menyentuh atau mengubah tabel POS (`refill_recipe`, `recipe_component`, `cart`,
 *   `sale_transaction`, `inventory_batch`, `inventory_ledger`).
 * - Versi formula bersifat append-only dan immutable; pembaruan menambah versi baru.
 * - Penautan formula persisten mewajibkan `customer_profile` aktif milik tenant yang sama.
 */
class RoomBlendAssistantRepository(
    private val database: PosParfumDatabase,
    private val centralCatalogRepository: CentralCatalogRepository? = null,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : BlendAssistantRepository {

    private val blendDao get() = database.blendAssistantDao()
    private val customerDao get() = database.customerDao()
    private val catalogDao get() = database.t05CatalogRecipeDao()
    private val writeMutex = Mutex()

    override suspend fun searchAvailableAromas(
        session: SessionContext,
        query: String,
        filter: BlendAromaFilter,
        limit: Int
    ): DomainResult<BlendAromaSearchResult> = try {
        val now = clockProvider.nowEpochMillis()
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = now,
            requireOwner = false,
            requiredPermissions = setOf(PERMISSION_VIEW_ACTIVE_CATALOG),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val tenantId = session.tenantId.value
            val cleanQuery = query.trim()
            val lowerQuery = cleanQuery.lowercase(Locale.ROOT)
            val safeLimit = limit.coerceIn(1, 200)

            val localCandidates = if (filter == BlendAromaFilter.ALL || filter == BlendAromaFilter.LOCAL_PRODUCT) {
                val hasQuery = if (lowerQuery.isEmpty()) 0 else 1
                val likePattern = if (hasQuery == 1) toContainsLikePattern(lowerQuery) else ""
                blendDao.searchLocalFragranceAromas(
                    tenantId = tenantId,
                    hasQuery = hasQuery,
                    likePattern = likePattern,
                    limit = safeLimit
                ).map { row ->
                    BlendAromaCandidate(
                        sourceType = BlendSourceType.LOCAL_PRODUCT,
                        productId = row.productId,
                        centralCatalogItemId = null,
                        aromaName = row.localDisplayName?.trim()?.takeIf { it.isNotEmpty() } ?: row.productName,
                        brand = row.brand.nullIfBlank(),
                        gender = row.gender.nullIfBlank(),
                        fragranceFamily = row.fragranceFamily.nullIfBlank(),
                        topNotes = row.topNotes.nullIfBlank(),
                        middleNotes = row.middleNotes.nullIfBlank(),
                        baseNotes = row.baseNotes.nullIfBlank(),
                        overallNotes = row.overallNotes.nullIfBlank()
                    )
                }
            } else {
                emptyList()
            }

            val hasCentralEntitlement = CentralCatalogOperationalGuard.hasLiveCentralCatalogEntitlement(
                database = database,
                tenantId = tenantId,
                nowEpochMillis = now
            )

            var centralCatalogAvailable = hasCentralEntitlement
            var centralCatalogNotice: String? = null
            val centralCandidates = mutableListOf<BlendAromaCandidate>()

            if (!hasCentralEntitlement) {
                centralCatalogNotice = if (filter == BlendAromaFilter.CENTRAL_CATALOG) {
                    "Katalog pusat terkunci karena lisensi Premium atau masa Demo tidak aktif."
                } else {
                    "Aroma katalog pusat terkunci (butuh Premium/Demo aktif); menampilkan katalog lokal."
                }
            } else if (filter == BlendAromaFilter.ALL || filter == BlendAromaFilter.CENTRAL_CATALOG) {
                val selectedLinks = blendDao.listSelectedCentralCatalogLinks(tenantId)
                    .filter { it.productActive != 0 && it.profileActive != 0 }

                if (selectedLinks.isNotEmpty()) {
                    if (centralCatalogRepository != null) {
                        when (
                            val loaded = centralCatalogRepository.loadCatalogItems(
                                tenantId = session.tenantId,
                                hasCentralCatalogEntitlement = true
                            )
                        ) {
                            is DomainResult.Success -> {
                                val byUuid = loaded.data.second.associateBy { it.id }
                                for (link in selectedLinks) {
                                    val item = byUuid[link.centralCatalogItemUuid] ?: continue
                                    val candidate = BlendAromaCandidate(
                                        sourceType = BlendSourceType.CENTRAL_CATALOG,
                                        productId = link.productId,
                                        centralCatalogItemId = item.id,
                                        aromaName = item.name,
                                        brand = item.brand.nullIfBlank(),
                                        gender = item.gender.nullIfBlank(),
                                        fragranceFamily = item.fragranceFamily.nullIfBlank(),
                                        topNotes = item.topNotes.nullIfBlank(),
                                        middleNotes = item.middleNotes.nullIfBlank(),
                                        baseNotes = item.baseNotes.nullIfBlank(),
                                        overallNotes = item.overallNotes.nullIfBlank()
                                    )
                                    if (candidate.matchesQuery(lowerQuery)) {
                                        centralCandidates.add(candidate)
                                    }
                                }
                            }

                            is DomainResult.Failure -> {
                                centralCatalogAvailable = false
                                centralCatalogNotice = loaded.safeMessage
                            }
                        }
                    } else {
                        for (link in selectedLinks) {
                            val name = link.productName.nullIfBlank() ?: continue
                            val candidate = BlendAromaCandidate(
                                sourceType = BlendSourceType.CENTRAL_CATALOG,
                                productId = link.productId,
                                centralCatalogItemId = link.centralCatalogItemUuid,
                                aromaName = name,
                                brand = link.brand.nullIfBlank(),
                                gender = link.gender.nullIfBlank(),
                                fragranceFamily = link.fragranceFamily.nullIfBlank(),
                                topNotes = link.topNotes.nullIfBlank(),
                                middleNotes = link.middleNotes.nullIfBlank(),
                                baseNotes = link.baseNotes.nullIfBlank(),
                                overallNotes = link.overallNotes.nullIfBlank()
                            )
                            if (candidate.matchesQuery(lowerQuery)) {
                                centralCandidates.add(candidate)
                            }
                        }
                    }
                }
            }

            val combined = (localCandidates + centralCandidates)
                .distinctBy { it.identityKey }
                .sortedWith(
                    compareBy<BlendAromaCandidate> { it.aromaName.lowercase(Locale.ROOT) }
                        .thenBy { it.sourceType.name }
                )
                .take(safeLimit)

            DomainResult.Success(
                BlendAromaSearchResult(
                    candidates = combined,
                    centralCatalogAvailable = centralCatalogAvailable,
                    centralCatalogNotice = centralCatalogNotice
                )
            )
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal mencari aroma dari penyimpanan lokal."
        )
    }

    override suspend fun listCustomerFormulas(
        session: SessionContext,
        customerId: String,
        includeArchived: Boolean
    ): DomainResult<List<BlendFormulaSummary>> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = false,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_VIEW_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val tenantId = session.tenantId.value
            val cleanCustomerId = customerId.trim()
            val customer = if (cleanCustomerId.isEmpty()) null else customerDao.getById(tenantId, cleanCustomerId)
            if (customer == null) {
                DomainResult.Failure(
                    code = ErrorCode.CUSTOMER_NOT_FOUND,
                    safeMessage = "Pelanggan tidak ditemukan pada toko aktif."
                )
            } else {
                val formulas = blendDao.listFormulasForCustomer(
                    tenantId = tenantId,
                    customerId = customer.id,
                    includeArchived = if (includeArchived) 1 else 0
                )
                if (formulas.isEmpty()) {
                    DomainResult.Success(emptyList())
                } else {
                    val versions = blendDao.listVersionsForFormulas(
                        tenantId = tenantId,
                        formulaIds = formulas.map { it.id }
                    )
                    val latestVersionByFormula = versions
                        .groupBy { it.formulaId }
                        .mapValues { (_, list) -> list.maxByOrNull { it.versionNumber } }
                    val latestVersionIds = latestVersionByFormula.values.mapNotNull { it?.id }
                    val componentsByVersion = if (latestVersionIds.isEmpty()) {
                        emptyMap()
                    } else {
                        blendDao.listComponentsForVersions(tenantId, latestVersionIds)
                            .groupBy { it.formulaVersionId }
                    }

                    val summaries = formulas.map { entity ->
                        val latestVersion = latestVersionByFormula[entity.id]
                        val latestComponents = latestVersion?.let { componentsByVersion[it.id] }.orEmpty()
                        buildFormulaSummary(
                            entity = entity,
                            customerMemberNumber = customer.memberNumber,
                            customerName = customer.name,
                            latestVersion = latestVersion,
                            latestComponents = latestComponents
                        )
                    }
                    DomainResult.Success(summaries)
                }
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal memuat daftar formula pelanggan."
        )
    }

    override suspend fun getFormulaDetail(
        session: SessionContext,
        formulaId: String
    ): DomainResult<BlendFormulaDetail> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = false,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_VIEW_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val cleanId = formulaId.trim()
            if (cleanId.isEmpty()) {
                DomainResult.Failure(
                    code = ErrorCode.FIELD_REQUIRED,
                    safeMessage = "ID formula wajib diisi.",
                    fieldErrors = mapOf("formula_id" to FieldValidationCode.REQUIRED)
                )
            } else {
                loadFormulaDetail(session.tenantId.value, cleanId)
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca detail formula campuran."
        )
    }

    override suspend fun createCustomerFormula(
        session: SessionContext,
        input: CreateBlendFormulaInput
    ): DomainResult<BlendFormulaDetail> = writeMutex.withLock {
        val cleanCustomerId = input.customerId.trim()
        if (cleanCustomerId.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Formula hanya dapat disimpan setelah memilih pelanggan aktif.",
                fieldErrors = mapOf("customer_id" to FieldValidationCode.REQUIRED)
            )
        }
        val cleanIdempotencyKey = input.idempotencyKey.trim()
        if (cleanIdempotencyKey.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Kunci idempotensi penyimpanan wajib tersedia.",
                fieldErrors = mapOf("idempotency_key" to FieldValidationCode.REQUIRED)
            )
        }

        val textValidation = BlendVolumeAllocator.validateFormulaTextFields(
            formulaName = input.formulaName,
            testNotes = input.testNotes
        )
        if (textValidation is DomainResult.Failure) return@withLock textValidation
        val (cleanName, cleanNotes) = (textValidation as DomainResult.Success).data

        val allocationResult = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = input.targetTotalMl,
            components = input.components
        )
        if (allocationResult is DomainResult.Failure) return@withLock allocationResult
        val allocatedComponents = (allocationResult as DomainResult.Success).data

        var outcome: DomainResult<BlendFormulaDetail>? = null
        try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val guard = LiveAccessGuard.verify(
                    database = database,
                    session = session,
                    nowEpochMillis = now,
                    requireOwner = false,
                    requiredPermissions = setOf(CustomerConstants.PERMISSION_VIEW_CUSTOMERS),
                    requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
                    expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val existingByIdempotency = blendDao.getVersionByIdempotencyKey(tenantId, cleanIdempotencyKey)
                if (existingByIdempotency != null) {
                    outcome = handleIdempotentReplay(
                        tenantId = tenantId,
                        existingVersion = existingByIdempotency,
                        expectedFormulaId = null,
                        formulaName = cleanName,
                        targetTotalMl = input.targetTotalMl,
                        testNotes = cleanNotes,
                        allocated = allocatedComponents
                    )
                    return@withTransaction
                }

                val customer = customerDao.getById(tenantId, cleanCustomerId)
                if (customer == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_NOT_FOUND,
                        safeMessage = "Pelanggan tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                if (customer.isActive != 1 || customer.mergedIntoCustomerId != null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_INACTIVE,
                        safeMessage = "Pelanggan sedang nonaktif atau telah digabungkan. Pilih pelanggan aktif untuk menyimpan formula."
                    )
                    return@withTransaction
                }

                val resolvedAromas = resolveAllocatedAromas(
                    session = session,
                    nowEpochMillis = now,
                    allocated = allocatedComponents
                )
                if (resolvedAromas is DomainResult.Failure) {
                    outcome = resolvedAromas
                    return@withTransaction
                }
                val snapshots = (resolvedAromas as DomainResult.Success).data

                val formulaId = idGenerator()
                val versionId = idGenerator()
                val formulaEntity = PerfumeBlendFormulaEntity(
                    id = formulaId,
                    tenantId = tenantId,
                    customerId = customer.id,
                    formulaName = cleanName,
                    status = BlendFormulaStatus.ACTIVE.name,
                    latestVersionNumber = 1,
                    createdBy = session.userId.value,
                    updatedBy = session.userId.value,
                    createdAt = now,
                    updatedAt = now
                )
                val versionEntity = PerfumeBlendFormulaVersionEntity(
                    id = versionId,
                    tenantId = tenantId,
                    formulaId = formulaId,
                    versionNumber = 1,
                    formulaNameSnapshot = cleanName,
                    targetTotalMl = input.targetTotalMl,
                    testNotes = cleanNotes,
                    experimentDisclaimerSnapshot = BlendAssistantConstants.EXPERIMENTAL_DISCLAIMER,
                    idempotencyKey = cleanIdempotencyKey,
                    createdBy = session.userId.value,
                    createdAt = now
                )
                val componentEntities = buildComponentEntities(
                    tenantId = tenantId,
                    versionId = versionId,
                    nowEpochMillis = now,
                    resolved = snapshots
                )

                blendDao.insertFormula(formulaEntity)
                blendDao.insertFormulaVersion(versionEntity)
                blendDao.insertFormulaComponents(componentEntities)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = BlendAssistantConstants.AUDIT_ACTION_FORMULA_CREATED,
                    objectType = BlendAssistantConstants.AUDIT_OBJECT_FORMULA,
                    objectId = formulaId,
                    reason = "Pembuatan formula campuran eksperimental baru",
                    changeSummary = "customer=${customer.memberNumber};formula=$cleanName;version=1;components=${componentEntities.size};target_ml=${input.targetTotalMl}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = loadFormulaDetail(tenantId, formulaId)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Penyimpanan formula campuran tidak menghasilkan status akhir."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: SQLiteException) {
            mapSqliteFailure(ex, "Gagal menyimpan formula campuran pelanggan.")
        }
    }

    override suspend fun saveFormulaVersion(
        session: SessionContext,
        input: SaveBlendFormulaVersionInput
    ): DomainResult<BlendFormulaDetail> = writeMutex.withLock {
        val cleanFormulaId = input.formulaId.trim()
        if (cleanFormulaId.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID formula wajib diisi.",
                fieldErrors = mapOf("formula_id" to FieldValidationCode.REQUIRED)
            )
        }
        val cleanIdempotencyKey = input.idempotencyKey.trim()
        if (cleanIdempotencyKey.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Kunci idempotensi penyimpanan versi wajib tersedia.",
                fieldErrors = mapOf("idempotency_key" to FieldValidationCode.REQUIRED)
            )
        }

        val textValidation = BlendVolumeAllocator.validateFormulaTextFields(
            formulaName = input.formulaName,
            testNotes = input.testNotes
        )
        if (textValidation is DomainResult.Failure) return@withLock textValidation
        val (cleanName, cleanNotes) = (textValidation as DomainResult.Success).data

        val allocationResult = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = input.targetTotalMl,
            components = input.components
        )
        if (allocationResult is DomainResult.Failure) return@withLock allocationResult
        val allocatedComponents = (allocationResult as DomainResult.Success).data

        var outcome: DomainResult<BlendFormulaDetail>? = null
        try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val guard = LiveAccessGuard.verify(
                    database = database,
                    session = session,
                    nowEpochMillis = now,
                    requireOwner = false,
                    requiredPermissions = setOf(CustomerConstants.PERMISSION_VIEW_CUSTOMERS),
                    requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
                    expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val existingByIdempotency = blendDao.getVersionByIdempotencyKey(tenantId, cleanIdempotencyKey)
                if (existingByIdempotency != null) {
                    outcome = handleIdempotentReplay(
                        tenantId = tenantId,
                        existingVersion = existingByIdempotency,
                        expectedFormulaId = cleanFormulaId,
                        formulaName = cleanName,
                        targetTotalMl = input.targetTotalMl,
                        testNotes = cleanNotes,
                        allocated = allocatedComponents
                    )
                    return@withTransaction
                }

                val formula = blendDao.getFormulaById(tenantId, cleanFormulaId)
                if (formula == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Formula campuran tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                if (formula.status == BlendFormulaStatus.ARCHIVED.name) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Formula sedang diarsipkan. Aktifkan kembali sebelum menambah versi baru."
                    )
                    return@withTransaction
                }

                val customer = customerDao.getById(tenantId, formula.customerId)
                if (customer == null || customer.isActive != 1 || customer.mergedIntoCustomerId != null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_INACTIVE,
                        safeMessage = "Pelanggan pemilik formula sedang nonaktif atau telah digabungkan."
                    )
                    return@withTransaction
                }

                val resolvedAromas = resolveAllocatedAromas(
                    session = session,
                    nowEpochMillis = now,
                    allocated = allocatedComponents
                )
                if (resolvedAromas is DomainResult.Failure) {
                    outcome = resolvedAromas
                    return@withTransaction
                }
                val snapshots = (resolvedAromas as DomainResult.Success).data

                val maxExistingVersion = maxOf(
                    formula.latestVersionNumber,
                    blendDao.getMaxVersionNumber(tenantId, formula.id)
                )
                val nextVersionNumber = maxExistingVersion + 1
                val versionId = idGenerator()

                val updatedFormula = formula.copy(
                    formulaName = cleanName,
                    latestVersionNumber = nextVersionNumber,
                    updatedBy = session.userId.value,
                    updatedAt = maxOf(now, formula.updatedAt)
                )
                val updatedRows = blendDao.updateFormula(updatedFormula)
                if (updatedRows != 1) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Gagal memperbarui header versi formula campuran."
                    )
                    return@withTransaction
                }

                val versionEntity = PerfumeBlendFormulaVersionEntity(
                    id = versionId,
                    tenantId = tenantId,
                    formulaId = formula.id,
                    versionNumber = nextVersionNumber,
                    formulaNameSnapshot = cleanName,
                    targetTotalMl = input.targetTotalMl,
                    testNotes = cleanNotes,
                    experimentDisclaimerSnapshot = BlendAssistantConstants.EXPERIMENTAL_DISCLAIMER,
                    idempotencyKey = cleanIdempotencyKey,
                    createdBy = session.userId.value,
                    createdAt = now
                )
                val componentEntities = buildComponentEntities(
                    tenantId = tenantId,
                    versionId = versionId,
                    nowEpochMillis = now,
                    resolved = snapshots
                )

                blendDao.insertFormulaVersion(versionEntity)
                blendDao.insertFormulaComponents(componentEntities)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = BlendAssistantConstants.AUDIT_ACTION_VERSION_APPENDED,
                    objectType = BlendAssistantConstants.AUDIT_OBJECT_VERSION,
                    objectId = versionId,
                    reason = "Penambahan versi baru formula campuran (append-only)",
                    changeSummary = "formula_id=${formula.id};version=$nextVersionNumber;name=$cleanName;components=${componentEntities.size};target_ml=${input.targetTotalMl}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = loadFormulaDetail(tenantId, formula.id)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Penyimpanan versi baru formula tidak menghasilkan status akhir."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: SQLiteException) {
            mapSqliteFailure(ex, "Gagal menyimpan versi baru formula campuran.")
        }
    }

    override suspend fun setFormulaStatus(
        session: SessionContext,
        input: SetBlendFormulaStatusInput
    ): DomainResult<BlendFormulaDetail> = writeMutex.withLock {
        val cleanFormulaId = input.formulaId.trim()
        if (cleanFormulaId.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID formula wajib diisi.",
                fieldErrors = mapOf("formula_id" to FieldValidationCode.REQUIRED)
            )
        }

        var outcome: DomainResult<BlendFormulaDetail>? = null
        try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val guard = LiveAccessGuard.verify(
                    database = database,
                    session = session,
                    nowEpochMillis = now,
                    requireOwner = false,
                    requiredPermissions = setOf(CustomerConstants.PERMISSION_VIEW_CUSTOMERS),
                    requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
                    expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val formula = blendDao.getFormulaById(tenantId, cleanFormulaId)
                if (formula == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Formula campuran tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }

                if (formula.status == input.status.name) {
                    outcome = loadFormulaDetail(tenantId, formula.id)
                    return@withTransaction
                }

                val updated = formula.copy(
                    status = input.status.name,
                    updatedBy = session.userId.value,
                    updatedAt = maxOf(now, formula.updatedAt)
                )
                blendDao.updateFormula(updated)

                val action = if (input.status == BlendFormulaStatus.ARCHIVED) {
                    BlendAssistantConstants.AUDIT_ACTION_FORMULA_ARCHIVED
                } else {
                    BlendAssistantConstants.AUDIT_ACTION_FORMULA_REACTIVATED
                }
                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = action,
                    objectType = BlendAssistantConstants.AUDIT_OBJECT_FORMULA,
                    objectId = formula.id,
                    reason = if (input.status == BlendFormulaStatus.ARCHIVED) {
                        "Arsipkan formula campuran pelanggan"
                    } else {
                        "Aktifkan kembali formula campuran pelanggan"
                    },
                    changeSummary = "formula_id=${formula.id};status=${input.status.name}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = loadFormulaDetail(tenantId, formula.id)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Perubahan status formula tidak menghasilkan status akhir."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: SQLiteException) {
            mapSqliteFailure(ex, "Gagal mengubah status arsip formula.")
        }
    }

    private suspend fun resolveAllocatedAromas(
        session: SessionContext,
        nowEpochMillis: Long,
        allocated: List<BlendAllocatedComponent>
    ): DomainResult<List<ResolvedAromaComponent>> {
        val tenantId = session.tenantId.value
        val needsCentral = allocated.any { it.sourceType == BlendSourceType.CENTRAL_CATALOG }
        var hasCentralEntitlement = false
        var selectedLinksByUuid: Map<String, SelectedCentralBlendLinkRow> = emptyMap()

        if (needsCentral) {
            hasCentralEntitlement = CentralCatalogOperationalGuard.hasLiveCentralCatalogEntitlement(
                database = database,
                tenantId = tenantId,
                nowEpochMillis = nowEpochMillis
            )
            if (!hasCentralEntitlement) {
                return DomainResult.Failure(
                    code = ErrorCode.PREMIUM_REQUIRED,
                    safeMessage = "Komponen katalog pusat tidak dapat disimpan karena hak akses Premium/Demo tidak aktif."
                )
            }
            selectedLinksByUuid = blendDao.listSelectedCentralCatalogLinks(tenantId)
                .associateBy { it.centralCatalogItemUuid }
        }

        val resolved = ArrayList<ResolvedAromaComponent>(allocated.size)
        for (component in allocated) {
            when (component.sourceType) {
                BlendSourceType.LOCAL_PRODUCT -> {
                    val productId = component.productId
                        ?: return DomainResult.Failure(
                            code = ErrorCode.FIELD_REQUIRED,
                            safeMessage = "Produk aroma lokal wajib dipilih."
                        )
                    val product = catalogDao.getProductById(tenantId, productId)
                        ?: return DomainResult.Failure(
                            code = ErrorCode.ITEM_INACTIVE,
                            safeMessage = "Produk aroma lokal tidak ditemukan pada toko aktif."
                        )
                    if (product.isActive != 1 || product.productType !in setOf("FRAGRANCE", "SEED")) {
                        return DomainResult.Failure(
                            code = ErrorCode.ITEM_INACTIVE,
                            safeMessage = "Aroma lokal \"${product.productName}\" sedang nonaktif atau bukan bibit/parfum."
                        )
                    }
                    val profile = catalogDao.getFragranceProfile(tenantId, product.id)
                    if (profile?.centralCatalogItemId != null) {
                        return DomainResult.Failure(
                            code = ErrorCode.PREMIUM_REQUIRED,
                            safeMessage = "Aroma \"${product.productName}\" berasal dari katalog pusat dan harus dipilih melalui jalur Katalog Pusat."
                        )
                    }
                    if (profile != null && profile.isActive != 1) {
                        return DomainResult.Failure(
                            code = ErrorCode.ITEM_INACTIVE,
                            safeMessage = "Profil aroma lokal \"${product.productName}\" sedang nonaktif."
                        )
                    }

                    val snapshotName = profile?.localDisplayName.nullIfBlank() ?: product.productName
                    resolved.add(
                        ResolvedAromaComponent(
                            allocated = component.copy(
                                productId = product.id,
                                centralCatalogItemId = null
                            ),
                            aromaNameSnapshot = snapshotName,
                            brandSnapshot = product.brand.nullIfBlank(),
                            fragranceFamilySnapshot = profile?.fragranceFamily.nullIfBlank(),
                            topNotesSnapshot = profile?.topNotes.nullIfBlank(),
                            middleNotesSnapshot = profile?.middleNotes.nullIfBlank(),
                            baseNotesSnapshot = profile?.baseNotes.nullIfBlank(),
                            overallNotesSnapshot = profile?.overallNotes.nullIfBlank()
                        )
                    )
                }

                BlendSourceType.CENTRAL_CATALOG -> {
                    val centralUuid = component.centralCatalogItemId
                        ?: return DomainResult.Failure(
                            code = ErrorCode.FIELD_REQUIRED,
                            safeMessage = "Identitas item katalog pusat wajib tersedia."
                        )
                    val link = selectedLinksByUuid[centralUuid]
                        ?: return DomainResult.Failure(
                            code = ErrorCode.ITEM_INACTIVE,
                            safeMessage = "Aroma katalog pusat sedang tidak aktif dipilih oleh toko."
                        )
                    if (link.productActive == 0 || link.profileActive == 0) {
                        return DomainResult.Failure(
                            code = ErrorCode.ITEM_INACTIVE,
                            safeMessage = "Tautan lokal untuk aroma katalog pusat sedang nonaktif."
                        )
                    }

                    if (centralCatalogRepository != null) {
                        when (
                            val found = centralCatalogRepository.findItemByUuid(
                                tenantId = session.tenantId,
                                hasCentralCatalogEntitlement = hasCentralEntitlement,
                                uuid = centralUuid
                            )
                        ) {
                            is DomainResult.Failure -> return found
                            is DomainResult.Success -> {
                                val item = found.data
                                    ?: return DomainResult.Failure(
                                        code = ErrorCode.ITEM_INACTIVE,
                                        safeMessage = "Item aroma katalog pusat tidak ditemukan di katalog terenkripsi."
                                    )
                                resolved.add(
                                    ResolvedAromaComponent(
                                        allocated = component.copy(
                                            productId = link.productId,
                                            centralCatalogItemId = item.id
                                        ),
                                        aromaNameSnapshot = item.name,
                                        brandSnapshot = item.brand.nullIfBlank(),
                                        fragranceFamilySnapshot = item.fragranceFamily.nullIfBlank(),
                                        topNotesSnapshot = item.topNotes.nullIfBlank(),
                                        middleNotesSnapshot = item.middleNotes.nullIfBlank(),
                                        baseNotesSnapshot = item.baseNotes.nullIfBlank(),
                                        overallNotesSnapshot = item.overallNotes.nullIfBlank()
                                    )
                                )
                            }
                        }
                    } else {
                        val fallbackName = link.productName.nullIfBlank()
                            ?: return DomainResult.Failure(
                                code = ErrorCode.ITEM_INACTIVE,
                                safeMessage = "Metadata aroma katalog pusat tidak tersedia."
                            )
                        resolved.add(
                            ResolvedAromaComponent(
                                allocated = component.copy(
                                    productId = link.productId,
                                    centralCatalogItemId = link.centralCatalogItemUuid
                                ),
                                aromaNameSnapshot = fallbackName,
                                brandSnapshot = link.brand.nullIfBlank(),
                                fragranceFamilySnapshot = link.fragranceFamily.nullIfBlank(),
                                topNotesSnapshot = link.topNotes.nullIfBlank(),
                                middleNotesSnapshot = link.middleNotes.nullIfBlank(),
                                baseNotesSnapshot = link.baseNotes.nullIfBlank(),
                                overallNotesSnapshot = link.overallNotes.nullIfBlank()
                            )
                        )
                    }
                }
            }
        }
        return DomainResult.Success(resolved)
    }

    private suspend fun handleIdempotentReplay(
        tenantId: String,
        existingVersion: PerfumeBlendFormulaVersionEntity,
        expectedFormulaId: String?,
        formulaName: String,
        targetTotalMl: Int?,
        testNotes: String?,
        allocated: List<BlendAllocatedComponent>
    ): DomainResult<BlendFormulaDetail> {
        if (expectedFormulaId != null && existingVersion.formulaId != expectedFormulaId) {
            return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Kunci idempotensi sudah terpakai untuk formula lain."
            )
        }
        val existingComponents = blendDao.listComponentsForVersions(tenantId, listOf(existingVersion.id))
            .sortedBy { it.componentOrder }
        val sameHeader = existingVersion.formulaNameSnapshot == formulaName &&
            existingVersion.targetTotalMl == targetTotalMl &&
            existingVersion.testNotes == testNotes
        val sameComponents = existingComponents.size == allocated.size &&
            existingComponents.zip(allocated).all { (saved, incoming) ->
                saved.componentOrder == incoming.componentOrder &&
                    saved.sourceType == incoming.sourceType.name &&
                    saved.percentage == incoming.percentage &&
                    saved.calculatedMl == incoming.calculatedMl &&
                    when (incoming.sourceType) {
                        BlendSourceType.LOCAL_PRODUCT -> saved.productId == incoming.productId
                        BlendSourceType.CENTRAL_CATALOG -> saved.centralCatalogItemId == incoming.centralCatalogItemId
                    }
            }
        return if (sameHeader && sameComponents) {
            loadFormulaDetail(tenantId, existingVersion.formulaId)
        } else {
            DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Permintaan duplikat ditemukan dengan isi formula yang berbeda."
            )
        }
    }

    private suspend fun loadFormulaDetail(
        tenantId: String,
        formulaId: String
    ): DomainResult<BlendFormulaDetail> {
        val formula = blendDao.getFormulaById(tenantId, formulaId)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Formula campuran tidak ditemukan."
            )
        val customer = customerDao.getById(tenantId, formula.customerId)
            ?: return DomainResult.Failure(
                code = ErrorCode.CUSTOMER_NOT_FOUND,
                safeMessage = "Data pelanggan pemilik formula tidak ditemukan."
            )
        val versionEntities = blendDao.listVersionsForFormula(tenantId, formula.id)
        val componentEntities = if (versionEntities.isEmpty()) {
            emptyList()
        } else {
            blendDao.listComponentsForVersions(tenantId, versionEntities.map { it.id })
        }
        val componentsByVersion = componentEntities.groupBy { it.formulaVersionId }

        val versions = versionEntities.map { v ->
            val comps = componentsByVersion[v.id].orEmpty().sortedBy { it.componentOrder }
            BlendFormulaVersionRecord(
                id = v.id,
                formulaId = v.formulaId,
                versionNumber = v.versionNumber,
                formulaNameSnapshot = v.formulaNameSnapshot,
                targetTotalMl = v.targetTotalMl,
                testNotes = v.testNotes,
                experimentDisclaimerSnapshot = v.experimentDisclaimerSnapshot,
                createdBy = v.createdBy,
                createdAtEpochMillis = v.createdAt,
                components = comps.map { c ->
                    BlendFormulaComponentSnapshot(
                        id = c.id,
                        componentOrder = c.componentOrder,
                        sourceType = BlendSourceType.valueOf(c.sourceType),
                        productId = c.productId,
                        centralCatalogItemId = c.centralCatalogItemId,
                        aromaNameSnapshot = c.aromaNameSnapshot,
                        brandSnapshot = c.brandSnapshot,
                        fragranceFamilySnapshot = c.fragranceFamilySnapshot,
                        topNotesSnapshot = c.topNotesSnapshot,
                        middleNotesSnapshot = c.middleNotesSnapshot,
                        baseNotesSnapshot = c.baseNotesSnapshot,
                        overallNotesSnapshot = c.overallNotesSnapshot,
                        percentage = c.percentage,
                        calculatedMl = c.calculatedMl
                    )
                }
            )
        }

        val latestVersionEntity = versionEntities.maxByOrNull { it.versionNumber }
        val latestComponents = latestVersionEntity?.let { componentsByVersion[it.id] }.orEmpty()
        val summary = buildFormulaSummary(
            entity = formula,
            customerMemberNumber = customer.memberNumber,
            customerName = customer.name,
            latestVersion = latestVersionEntity,
            latestComponents = latestComponents
        )

        return DomainResult.Success(
            BlendFormulaDetail(
                summary = summary,
                versions = versions
            ),
            operationId = formula.id
        )
    }

    private fun buildFormulaSummary(
        entity: PerfumeBlendFormulaEntity,
        customerMemberNumber: String,
        customerName: String,
        latestVersion: PerfumeBlendFormulaVersionEntity?,
        latestComponents: List<PerfumeBlendFormulaComponentEntity>
    ): BlendFormulaSummary {
        val preview = latestComponents
            .sortedBy { it.componentOrder }
            .joinToString(separator = " + ") { "${it.aromaNameSnapshot} ${it.percentage}%" }

        return BlendFormulaSummary(
            id = entity.id,
            tenantId = TenantId(entity.tenantId),
            customerId = entity.customerId,
            customerMemberNumber = customerMemberNumber,
            customerName = customerName,
            formulaName = entity.formulaName,
            status = runCatching { BlendFormulaStatus.valueOf(entity.status) }
                .getOrDefault(BlendFormulaStatus.ACTIVE),
            latestVersionNumber = entity.latestVersionNumber,
            latestTargetTotalMl = latestVersion?.targetTotalMl,
            latestAromaPreview = preview,
            updatedAtEpochMillis = entity.updatedAt,
            createdAtEpochMillis = entity.createdAt
        )
    }

    private fun buildComponentEntities(
        tenantId: String,
        versionId: String,
        nowEpochMillis: Long,
        resolved: List<ResolvedAromaComponent>
    ): List<PerfumeBlendFormulaComponentEntity> = resolved.map { item ->
        PerfumeBlendFormulaComponentEntity(
            id = idGenerator(),
            tenantId = tenantId,
            formulaVersionId = versionId,
            componentOrder = item.allocated.componentOrder,
            sourceType = item.allocated.sourceType.name,
            productId = item.allocated.productId,
            centralCatalogItemId = item.allocated.centralCatalogItemId,
            aromaNameSnapshot = item.aromaNameSnapshot,
            brandSnapshot = item.brandSnapshot,
            fragranceFamilySnapshot = item.fragranceFamilySnapshot,
            topNotesSnapshot = item.topNotesSnapshot,
            middleNotesSnapshot = item.middleNotesSnapshot,
            baseNotesSnapshot = item.baseNotesSnapshot,
            overallNotesSnapshot = item.overallNotesSnapshot,
            percentage = item.allocated.percentage,
            calculatedMl = item.allocated.calculatedMl,
            createdAt = nowEpochMillis
        )
    }

    private fun BlendAromaCandidate.matchesQuery(lowerQuery: String): Boolean {
        if (lowerQuery.isEmpty()) return true
        return aromaName.lowercase(Locale.ROOT).contains(lowerQuery) ||
            (brand?.lowercase(Locale.ROOT)?.contains(lowerQuery) == true) ||
            (fragranceFamily?.lowercase(Locale.ROOT)?.contains(lowerQuery) == true) ||
            (topNotes?.lowercase(Locale.ROOT)?.contains(lowerQuery) == true) ||
            (middleNotes?.lowercase(Locale.ROOT)?.contains(lowerQuery) == true) ||
            (baseNotes?.lowercase(Locale.ROOT)?.contains(lowerQuery) == true) ||
            (overallNotes?.lowercase(Locale.ROOT)?.contains(lowerQuery) == true)
    }

    private fun mapSqliteFailure(
        ex: SQLiteException,
        defaultMessage: String
    ): DomainResult.Failure = when (ex) {
        is SQLiteFullException -> DomainResult.Failure(
            code = ErrorCode.STORAGE_FULL,
            safeMessage = "Penyimpanan perangkat penuh. Kosongkan ruang sebelum menyimpan formula.",
            retryable = false
        )
        is SQLiteConstraintException -> DomainResult.Failure(
            code = ErrorCode.IDEMPOTENCY_CONFLICT,
            safeMessage = "Data formula berbenturan dengan batasan keunikan atau integritas penyimpanan.",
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

    private fun String?.nullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    private data class ResolvedAromaComponent(
        val allocated: BlendAllocatedComponent,
        val aromaNameSnapshot: String,
        val brandSnapshot: String?,
        val fragranceFamilySnapshot: String?,
        val topNotesSnapshot: String?,
        val middleNotesSnapshot: String?,
        val baseNotesSnapshot: String?,
        val overallNotesSnapshot: String?
    )

    companion object {
        private const val PERMISSION_VIEW_ACTIVE_CATALOG = "VIEW_ACTIVE_CATALOG"
    }
}
