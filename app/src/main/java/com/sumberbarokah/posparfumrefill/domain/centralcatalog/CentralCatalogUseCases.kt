package com.sumberbarokah.posparfumrefill.domain.centralcatalog

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.LicensePolicyEvaluator
import com.sumberbarokah.posparfumrefill.domain.license.LicenseRepository
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object CentralCatalogAccessHelper {
    suspend fun checkEntitlementLive(
        licenseRepository: LicenseRepository,
        session: SessionContext,
        nowEpochMillis: Long
    ): DomainResult<Unit> {
        val state = licenseRepository.getLicenseState(session.tenantId)
            ?: return DomainResult.Failure(
                code = ErrorCode.PREMIUM_REQUIRED,
                safeMessage = "Katalog pusat hanya tersedia pada masa Demo aktif atau paket Premium aktif.",
                retryable = false
            )
        val evaluation = LicensePolicyEvaluator.evaluate(state = state, nowEpochMillis = nowEpochMillis)
        return if (LicenseEntitlement.CENTRAL_CATALOG in evaluation.entitlements) {
            DomainResult.Success(Unit)
        } else {
            val code = if (evaluation.isDemoActive || evaluation.isTransactionAllowed) {
                ErrorCode.PREMIUM_REQUIRED
            } else {
                ErrorCode.LICENSE_EXPIRED
            }
            DomainResult.Failure(
                code = code,
                safeMessage = "Akses katalog pusat memerlukan Demo aktif atau langganan Premium aktif.",
                retryable = false
            )
        }
    }

    fun requireOwner(session: SessionContext): DomainResult<Unit> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        if (session.role != UserRole.OWNER) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Fitur katalog pusat ini hanya dapat diakses oleh Pemilik Toko (OWNER).",
                retryable = false
            )
        }
        return DomainResult.Success(Unit)
    }
}

class EvaluateCentralCatalogAccessUseCase(
    private val centralCatalogRepository: CentralCatalogRepository,
    private val licenseRepository: LicenseRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(session: SessionContext): CentralCatalogAccessState {
        val ownerCheck = CentralCatalogAccessHelper.requireOwner(session)
        if (ownerCheck is DomainResult.Failure) {
            return CentralCatalogAccessState.LockedNoEntitlement(ownerCheck.safeMessage)
        }
        val entCheck = CentralCatalogAccessHelper.checkEntitlementLive(
            licenseRepository = licenseRepository,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis()
        )
        val hasEntitlement = entCheck is DomainResult.Success
        val state = centralCatalogRepository.evaluateAccessState(session.tenantId, hasEntitlement)
        if (!hasEntitlement) {
            centralCatalogRepository.clearMemoryCache()
        }
        return state
    }
}

class SearchEmbeddedCentralCatalogUseCase(
    private val centralCatalogRepository: CentralCatalogRepository,
    private val tenantSelectionRepository: TenantCentralCatalogRepository,
    private val licenseRepository: LicenseRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(
        session: SessionContext,
        filter: CentralCatalogFilter
    ): DomainResult<CentralCatalogPage> {
        val ownerCheck = CentralCatalogAccessHelper.requireOwner(session)
        if (ownerCheck is DomainResult.Failure) return ownerCheck

        val entCheck = CentralCatalogAccessHelper.checkEntitlementLive(
            licenseRepository = licenseRepository,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis()
        )
        if (entCheck is DomainResult.Failure) {
            centralCatalogRepository.clearMemoryCache()
            return entCheck
        }

        val loaded = centralCatalogRepository.loadCatalogItems(
            tenantId = session.tenantId,
            hasCentralCatalogEntitlement = true
        )
        if (loaded is DomainResult.Failure) return loaded
        val (metadata, allItems) = (loaded as DomainResult.Success).data

        val selectedUuids = tenantSelectionRepository.getSelectedUuids(session.tenantId)
        val linkedInfo = tenantSelectionRepository.getLinkedCatalogInfo(session.tenantId)

        return withContext(Dispatchers.Default) {
            val normalizedQuery = filter.query.trim().lowercase()
            val genderFilter = filter.gender?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            val familyFilter = filter.fragranceFamily?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            val seasonFilter = filter.season?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            val timeFilter = filter.timeOfDay?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

            val genders = sortedSetOf<String>()
            val families = sortedSetOf<String>()
            val seasons = sortedSetOf<String>()
            val times = sortedSetOf<String>()

            val matched = ArrayList<CentralCatalogItem>(256)
            for (item in allItems) {
                if (item.gender.isNotBlank()) genders += item.gender.trim()
                if (item.fragranceFamily.isNotBlank()) families += item.fragranceFamily.trim()
                if (item.seasonRecommendation.isNotBlank()) seasons += item.seasonRecommendation.trim()
                if (item.timeOfDayRecommendation.isNotBlank()) times += item.timeOfDayRecommendation.trim()

                val isSelected = item.id in selectedUuids
                if (filter.selectedOnly == true && !isSelected) continue
                if (filter.selectedOnly == false && isSelected) continue
                if (genderFilter != null && item.gender.trim().lowercase() != genderFilter) continue
                if (familyFilter != null && !item.fragranceFamily.lowercase().contains(familyFilter)) continue
                if (seasonFilter != null && !item.seasonRecommendation.lowercase().contains(seasonFilter)) continue
                if (timeFilter != null && !item.timeOfDayRecommendation.lowercase().contains(timeFilter)) continue

                if (normalizedQuery.isNotEmpty()) {
                    val overall = item.displayOverallNotes
                    val hit = item.brand.lowercase().contains(normalizedQuery) ||
                        item.name.lowercase().contains(normalizedQuery) ||
                        item.gender.lowercase().contains(normalizedQuery) ||
                        item.fragranceFamily.lowercase().contains(normalizedQuery) ||
                        item.topNotes.lowercase().contains(normalizedQuery) ||
                        item.middleNotes.lowercase().contains(normalizedQuery) ||
                        item.baseNotes.lowercase().contains(normalizedQuery) ||
                        overall.lowercase().contains(normalizedQuery) ||
                        item.seasonRecommendation.lowercase().contains(normalizedQuery) ||
                        item.timeOfDayRecommendation.lowercase().contains(normalizedQuery)
                    if (!hit) continue
                }
                matched += item
            }

            val safePageSize = filter.pageSize.coerceIn(10, 100)
            val safePage = filter.page.coerceAtLeast(0)
            val fromIndex = (safePage * safePageSize).coerceAtMost(matched.size)
            val toIndex = (fromIndex + safePageSize).coerceAtMost(matched.size)

            val displayItems = matched.subList(fromIndex, toIndex).map { item ->
                val link = linkedInfo[item.id]
                CentralCatalogDisplayItem(
                    uuidInternal = item.id,
                    brand = item.brand,
                    name = item.name,
                    gender = item.gender,
                    fragranceFamily = item.fragranceFamily,
                    topNotes = item.topNotes,
                    middleNotes = item.middleNotes,
                    baseNotes = item.baseNotes,
                    displayOverallNotes = item.displayOverallNotes,
                    seasonRecommendation = item.seasonRecommendation,
                    timeOfDayRecommendation = item.timeOfDayRecommendation,
                    isSelectedByTenant = item.id in selectedUuids,
                    linkedProductId = link?.first,
                    activeSellPricePerMl = link?.second
                )
            }

            DomainResult.Success(
                CentralCatalogPage(
                    items = displayItems,
                    totalMatching = matched.size,
                    totalCatalogRecords = allItems.size,
                    page = safePage,
                    pageSize = safePageSize,
                    catalogVersion = metadata.catalogVersion,
                    availableGenders = genders.toList(),
                    availableFamilies = families.toList(),
                    availableSeasons = seasons.toList(),
                    availableTimes = times.toList()
                )
            )
        }
    }
}

class SetTenantCentralCatalogSelectionUseCase(
    private val centralCatalogRepository: CentralCatalogRepository,
    private val tenantSelectionRepository: TenantCentralCatalogRepository,
    private val licenseRepository: LicenseRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(
        session: SessionContext,
        centralCatalogUuid: String,
        selected: Boolean
    ): DomainResult<ToggleCentralCatalogSelectionResult> {
        val ownerCheck = CentralCatalogAccessHelper.requireOwner(session)
        if (ownerCheck is DomainResult.Failure) return ownerCheck

        val now = clockProvider.nowEpochMillis()
        val entCheck = CentralCatalogAccessHelper.checkEntitlementLive(
            licenseRepository = licenseRepository,
            session = session,
            nowEpochMillis = now
        )
        if (entCheck is DomainResult.Failure) {
            centralCatalogRepository.clearMemoryCache()
            return entCheck
        }

        val itemResult = centralCatalogRepository.findItemByUuid(
            tenantId = session.tenantId,
            hasCentralCatalogEntitlement = true,
            uuid = centralCatalogUuid
        )
        if (itemResult is DomainResult.Failure) return itemResult
        val item = (itemResult as DomainResult.Success).data
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Item katalog pusat tidak ditemukan.",
                retryable = false
            )

        return tenantSelectionRepository.setSelectionAtomic(
            tenantId = session.tenantId,
            item = item,
            selected = selected,
            actorUserId = session.userId,
            nowEpochMillis = now
        )
    }
}

class ListTenantCentralCatalogSelectionUseCase(
    private val tenantSelectionRepository: TenantCentralCatalogRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<List<TenantCentralCatalogSelectionRecord>> {
        val ownerCheck = CentralCatalogAccessHelper.requireOwner(session)
        if (ownerCheck is DomainResult.Failure) return ownerCheck
        return DomainResult.Success(tenantSelectionRepository.getSelections(session.tenantId))
    }
}

class ListUnpricedCentralCatalogItemsUseCase(
    private val tenantSelectionRepository: TenantCentralCatalogRepository,
    private val licenseRepository: LicenseRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(session: SessionContext): DomainResult<List<UnpricedCentralCatalogItem>> {
        val ownerCheck = CentralCatalogAccessHelper.requireOwner(session)
        if (ownerCheck is DomainResult.Failure) return ownerCheck

        val entCheck = CentralCatalogAccessHelper.checkEntitlementLive(
            licenseRepository = licenseRepository,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis()
        )
        if (entCheck is DomainResult.Failure) return entCheck

        return DomainResult.Success(tenantSelectionRepository.listUnpricedSelectedItems(session.tenantId))
    }
}

class SetCentralCatalogPricesBulkUseCase(
    private val tenantSelectionRepository: TenantCentralCatalogRepository,
    private val licenseRepository: LicenseRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(
        session: SessionContext,
        pricePerMlByProductId: Map<ProductId, Rupiah>
    ): DomainResult<Int> {
        val ownerCheck = CentralCatalogAccessHelper.requireOwner(session)
        if (ownerCheck is DomainResult.Failure) return ownerCheck

        val now = clockProvider.nowEpochMillis()
        val entCheck = CentralCatalogAccessHelper.checkEntitlementLive(
            licenseRepository = licenseRepository,
            session = session,
            nowEpochMillis = now
        )
        if (entCheck is DomainResult.Failure) return entCheck

        if (pricePerMlByProductId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Pilih minimal satu parfum untuk mengatur harga jual.",
                retryable = false
            )
        }
        val invalid = pricePerMlByProductId.values.any { it.amount <= 0L }
        if (invalid) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Harga jual per ml harus bilangan bulat Rupiah lebih dari 0.",
                retryable = false
            )
        }

        return tenantSelectionRepository.setPricesBulkAtomic(
            tenantId = session.tenantId,
            pricePerMlByProductId = pricePerMlByProductId,
            actorUserId = session.userId,
            nowEpochMillis = now
        )
    }
}
