package com.sumberbarokah.posparfumrefill.domain.centralcatalog

import android.os.Looper
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.license.LicenseDeviceBindingMutation
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.LicenseRepository
import com.sumberbarokah.posparfumrefill.domain.license.LicenseStateRecord
import com.sumberbarokah.posparfumrefill.domain.license.UsedLicenseChallengeRecord
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t15.T15CentralCatalogViewModel
import com.sumberbarokah.posparfumrefill.presentation.t15.T15Dependencies
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CentralCatalogFilterLogicTest {

    private val nowMs = 1_765_000_000_000L
    private val tenantId = TenantId("tenant-filter-test")
    private val ownerId = UserId("owner-filter-test")
    private val deviceId = DeviceId("device-filter-test")

    private val clock = object : ClockProvider {
        override fun nowEpochMillis(): Long = nowMs
    }

    private fun makeSession(): SessionContext = SessionContext(
        tenantId = tenantId,
        userId = ownerId,
        role = UserRole.OWNER,
        deviceId = deviceId,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf(LicenseEntitlement.CENTRAL_CATALOG.name),
            clockAnomaly = false,
            verifiedAtEpochMillis = nowMs
        ),
        effectivePermissions = emptySet(),
        isAuthenticated = true
    )

    private fun makeItem(
        id: String,
        name: String,
        gender: String = "unisex",
        family: String = "",
        season: String = "",
        time: String = ""
    ): CentralCatalogItem = CentralCatalogItem(
        id = id,
        centralCatalogCode = "PMTX-$id",
        brand = "Test Brand",
        name = name,
        gender = gender,
        fragranceFamily = family,
        topNotes = "Bergamot",
        middleNotes = "Lavender",
        baseNotes = "Musk",
        overallNotes = "Fresh",
        seasonRecommendation = season,
        timeOfDayRecommendation = time,
        catalogVersion = "2026.01"
    )

    private fun buildLicenseRepo(): LicenseRepository = object : LicenseRepository {
        private val activeRecord = LicenseStateRecord(
            id = "lic-1",
            tenantId = tenantId,
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            demoStartedAtEpochMillis = null,
            demoExpiresAtEpochMillis = null,
            paidPeriodStartedAtEpochMillis = nowMs - 86_400_000L,
            paidPeriodExpiresAtEpochMillis = nowMs + 30L * 86_400_000L,
            graceExpiresAtEpochMillis = null,
            recoveryMode = false,
            lastVerifiedAtEpochMillis = nowMs,
            lastTrustedTimeEpochMillis = nowMs,
            lastSequence = 1L,
            lastPayload = null,
            lastSignature = null,
            clockAnomaly = false,
            updatedAtEpochMillis = nowMs
        )

        override suspend fun getLicenseState(tenantId: TenantId): LicenseStateRecord = activeRecord
        override suspend fun isChallengeUsed(tenantId: TenantId, challengeId: String): Boolean = false
        override suspend fun isSequenceUsed(tenantId: TenantId, sequenceNumber: Long): Boolean = false
        override suspend fun applyVerifiedQrLicenseAtomic(
            newState: LicenseStateRecord,
            usedChallenge: UsedLicenseChallengeRecord,
            deviceBindingMutation: LicenseDeviceBindingMutation?,
            actorUserId: UserId?,
            auditAction: String,
            auditSummary: String
        ): DomainResult<LicenseStateRecord> = DomainResult.Success(newState)

        override suspend fun recordClockAnomalyAtomic(
            tenantId: TenantId,
            detectedAtEpochMillis: Long,
            reason: String
        ): DomainResult<LicenseStateRecord> = DomainResult.Success(activeRecord)
    }

    private fun buildCatalogRepo(items: List<CentralCatalogItem>): CentralCatalogRepository {
        val metadata = CentralCatalogMetadata(
            schemaVersion = 1,
            catalogVersion = "2026.01",
            environment = "test",
            recordCount = items.size,
            columnCount = 11,
            ivBase64 = "",
            aadUtf8 = "",
            plaintextSha256 = "",
            ciphertextSha256 = "",
            ciphertextBytes = 0L
        )
        return object : CentralCatalogRepository {
            override suspend fun evaluateAccessState(
                tenantId: TenantId,
                hasCentralCatalogEntitlement: Boolean
            ): CentralCatalogAccessState = CentralCatalogAccessState.Unlocked(
                catalogVersion = metadata.catalogVersion,
                recordCount = items.size,
                isSimulationBadgeVisible = false,
                simulationBadgeText = null
            )

            override suspend fun loadCatalogItems(
                tenantId: TenantId,
                hasCentralCatalogEntitlement: Boolean
            ): DomainResult<Pair<CentralCatalogMetadata, List<CentralCatalogItem>>> =
                DomainResult.Success(metadata to items)

            override suspend fun findItemByUuid(
                tenantId: TenantId,
                hasCentralCatalogEntitlement: Boolean,
                uuid: String
            ): DomainResult<CentralCatalogItem?> = DomainResult.Success(items.firstOrNull { it.id == uuid })

            override fun clearMemoryCache() = Unit
        }
    }

    private fun buildSelectionRepo(selectedIds: Set<String> = emptySet()): TenantCentralCatalogRepository =
        object : TenantCentralCatalogRepository {
            override suspend fun getSelections(tenantId: TenantId): List<TenantCentralCatalogSelectionRecord> =
                emptyList()

            override suspend fun getSelectedUuids(tenantId: TenantId): Set<String> = selectedIds

            override suspend fun getLinkedCatalogInfo(tenantId: TenantId): Map<String, Pair<ProductId, Rupiah?>> =
                emptyMap()

            override suspend fun setSelectionAtomic(
                tenantId: TenantId,
                item: CentralCatalogItem,
                selected: Boolean,
                actorUserId: UserId,
                nowEpochMillis: Long
            ): DomainResult<ToggleCentralCatalogSelectionResult> = DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Not needed in filter test",
                retryable = false
            )

            override suspend fun listUnpricedSelectedItems(tenantId: TenantId): List<UnpricedCentralCatalogItem> =
                emptyList()

            override suspend fun setPricesBulkAtomic(
                tenantId: TenantId,
                pricePerMlByProductId: Map<ProductId, Rupiah>,
                actorUserId: UserId,
                nowEpochMillis: Long
            ): DomainResult<Int> = DomainResult.Success(0)
        }

    private fun buildSearchUseCase(
        items: List<CentralCatalogItem>,
        selectedIds: Set<String> = emptySet()
    ): SearchEmbeddedCentralCatalogUseCase = SearchEmbeddedCentralCatalogUseCase(
        centralCatalogRepository = buildCatalogRepo(items),
        tenantSelectionRepository = buildSelectionRepo(selectedIds),
        licenseRepository = buildLicenseRepo(),
        clockProvider = clock
    )

    private fun sampleCatalog(): List<CentralCatalogItem> = listOf(
        makeItem(
            id = "u1",
            name = "Rose Velvet",
            gender = "female",
            family = "aldehydic; amber; floral; woody; aromatic",
            season = "Musim Panas, Musim Semi",
            time = "Siang Hari, Malam Hari"
        ),
        makeItem(
            id = "u2",
            name = "Jasmine Mist",
            gender = "female",
            family = "white floral; fresh",
            season = "Musim Panas",
            time = "Siang Hari"
        ),
        makeItem(
            id = "u3",
            name = "Oud Noir",
            gender = "male",
            family = "  WOODy ;  oud ; SPICY ; woody  ",
            season = "Musim Dingin, Musim Gugur",
            time = "Malam Hari"
        ),
        makeItem(
            id = "u4",
            name = "Citrus Breeze",
            gender = "unisex",
            family = "citrus; aquatic",
            season = "musim  PANAS , Musim Panas",
            time = "  siang   hari , SIANG HARI "
        ),
        makeItem(
            id = "u5",
            name = "Amber Smoke",
            gender = "female",
            family = "amber; vanilla",
            season = "Musim Gugur",
            time = "Malam Hari"
        ),
        makeItem(
            id = "u6",
            name = "Blank Metadata",
            gender = "unisex",
            family = "   ;  ; ",
            season = "  ,  ",
            time = ""
        )
    )

    @Test
    fun metadataParser_splitsByActualDelimiters_normalizesWhitespaceAndDedupesCaseInsensitive() {
        val families = CentralCatalogMetadataParser.parseFragranceFamilies(
            "aldehydic; amber; floral; woody; aromatic;  FLORAL  ; "
        )
        assertEquals(listOf("aldehydic", "amber", "floral", "woody", "aromatic"), families)

        val seasons = CentralCatalogMetadataParser.parseSeasons("Musim Panas,  musim  panas , Musim Semi, ")
        assertEquals(listOf("Musim Panas", "Musim Semi"), seasons)

        val times = CentralCatalogMetadataParser.parseTimesOfDay("Siang Hari, Malam Hari,   ")
        assertEquals(listOf("Siang Hari", "Malam Hari"), times)

        assertTrue(CentralCatalogMetadataParser.parseFragranceFamilies("  ;  ").isEmpty())
        assertTrue(CentralCatalogMetadataParser.parseSeasons("").isEmpty())
        assertTrue(CentralCatalogMetadataParser.parseTimesOfDay(" , ").isEmpty())
    }

    @Test
    fun filter_singleFamily_matchesExactParsedTermNotSubstring() = runBlocking {
        val search = buildSearchUseCase(sampleCatalog())
        val page = (search.execute(
            makeSession(),
            CentralCatalogFilter(fragranceFamilies = setOf("floral"))
        ) as DomainResult.Success).data

        // Must match "Rose Velvet" ("floral") and MUST NOT falsely match "Jasmine Mist" ("white floral")
        assertEquals(listOf("u1"), page.items.map { it.uuidInternal })
        // Preserves original joined metadata text on displayed item
        assertEquals("aldehydic; amber; floral; woody; aromatic", page.items.single().fragranceFamily)
    }

    @Test
    fun filter_multipleFamilies_usesOrLogic() = runBlocking {
        val search = buildSearchUseCase(sampleCatalog())
        val page = (search.execute(
            makeSession(),
            CentralCatalogFilter(fragranceFamilies = setOf("floral", "oud"))
        ) as DomainResult.Success).data

        assertEquals(setOf("u1", "u3"), page.items.map { it.uuidInternal }.toSet())
    }

    @Test
    fun filter_singleSeason_andMultipleSeasonsOrLogic() = runBlocking {
        val search = buildSearchUseCase(sampleCatalog())

        val single = (search.execute(
            makeSession(),
            CentralCatalogFilter(seasons = setOf("Musim Dingin"))
        ) as DomainResult.Success).data
        assertEquals(listOf("u3"), single.items.map { it.uuidInternal })

        val multiple = (search.execute(
            makeSession(),
            CentralCatalogFilter(seasons = setOf("Musim Dingin", "Musim Semi"))
        ) as DomainResult.Success).data
        assertEquals(setOf("u1", "u3"), multiple.items.map { it.uuidInternal }.toSet())
    }

    @Test
    fun filter_multipleTimes_usesOrLogic() = runBlocking {
        val search = buildSearchUseCase(sampleCatalog())
        val page = (search.execute(
            makeSession(),
            CentralCatalogFilter(timesOfDay = setOf("Siang Hari", "Malam Hari"))
        ) as DomainResult.Success).data

        // u6 has blank time metadata so it must NOT match when time filter is active
        assertEquals(setOf("u1", "u2", "u3", "u4", "u5"), page.items.map { it.uuidInternal }.toSet())
    }

    @Test
    fun filter_combinedGenderSeasonFamilyAndSelection_usesAndAcrossGroupsOrWithinGroup() = runBlocking {
        val search = buildSearchUseCase(sampleCatalog(), selectedIds = setOf("u1", "u3", "u5"))
        val page = (search.execute(
            makeSession(),
            CentralCatalogFilter(
                selectedOnly = true,
                gender = "Female",
                seasons = setOf("Musim Panas", "Musim Gugur"),
                fragranceFamilies = setOf("floral", "vanilla")
            )
        ) as DomainResult.Success).data

        // u1: selected, female, Musim Panas, floral -> match
        // u5: selected, female, Musim Gugur, vanilla -> match
        // u2: unselected -> excluded
        // u3: male -> excluded
        assertEquals(setOf("u1", "u5"), page.items.map { it.uuidInternal }.toSet())
    }

    @Test
    fun filter_emptyMetadataAndCaseWhitespaceDuplicates_handledCleanly() = runBlocking {
        val search = buildSearchUseCase(sampleCatalog())
        val all = (search.execute(makeSession(), CentralCatalogFilter()) as DomainResult.Success).data

        // No blank options and no case/whitespace duplicates
        assertTrue(all.availableFamilies.none { it.isBlank() })
        assertTrue(all.availableSeasons.none { it.isBlank() })
        assertTrue(all.availableTimes.none { it.isBlank() })
        assertEquals(
            all.availableFamilies.map { it.lowercase() }.distinct().size,
            all.availableFamilies.size
        )
        assertEquals(
            all.availableSeasons.map { it.lowercase() }.distinct().size,
            all.availableSeasons.size
        )
        assertEquals(
            all.availableTimes.map { it.lowercase() }.distinct().size,
            all.availableTimes.size
        )

        // Matching with uppercase + extra whitespace works
        val matched = (search.execute(
            makeSession(),
            CentralCatalogFilter(
                fragranceFamilies = setOf("  WOODy "),
                seasons = setOf("musim   panas"),
                timesOfDay = setOf("  SIANG  HARI ")
            )
        ) as DomainResult.Success).data
        assertEquals(listOf("u1"), matched.items.map { it.uuidInternal })

        // u6 with blank metadata appears only when no group filter excludes it
        assertTrue(all.items.any { it.uuidInternal == "u6" })
    }

    @Test
    fun filter_zeroMatchingResults_returnsEmptySuccess() = runBlocking {
        val search = buildSearchUseCase(sampleCatalog())
        val result = search.execute(
            makeSession(),
            CentralCatalogFilter(
                gender = "male",
                fragranceFamilies = setOf("floral")
            )
        )
        assertTrue(result is DomainResult.Success)
        val page = (result as DomainResult.Success).data
        assertTrue(page.items.isEmpty())
        assertEquals(0, page.totalMatching)
    }

    @Test
    fun viewModel_exposesAllFamiliesWithoutTruncation_andSupportsMultiFilterResetAndClearActive() {
        val manyFamilies = (1..75).map { idx ->
            makeItem(
                id = "fam-$idx",
                name = "Parfum $idx",
                gender = if (idx % 2 == 0) "female" else "male",
                family = "aroma_${idx.toString().padStart(2, '0')}; common",
                season = "Musim Panas",
                time = "Siang Hari"
            )
        }
        val catalogRepo = buildCatalogRepo(manyFamilies)
        val selectionRepo = buildSelectionRepo()
        val licenseRepo = buildLicenseRepo()
        val session = makeSession()

        val deps = T15Dependencies(
            evaluateAccessUseCase = EvaluateCentralCatalogAccessUseCase(catalogRepo, licenseRepo, clock),
            searchUseCase = SearchEmbeddedCentralCatalogUseCase(catalogRepo, selectionRepo, licenseRepo, clock),
            setSelectionUseCase = SetTenantCentralCatalogSelectionUseCase(catalogRepo, selectionRepo, licenseRepo, clock),
            listUnpricedUseCase = ListUnpricedCentralCatalogItemsUseCase(selectionRepo, licenseRepo, clock),
            setPricesBulkUseCase = SetCentralCatalogPricesBulkUseCase(selectionRepo, licenseRepo, clock),
            centralCatalogRepository = catalogRepo
        )
        val vm = T15CentralCatalogViewModel(deps, session)

        fun waitUntilLoaded() {
            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                if (!vm.uiState.value.isLoading && vm.uiState.value.catalogVersion.isNotEmpty()) {
                    return
                }
                Thread.sleep(20L)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }

        vm.refreshAll()
        waitUntilLoaded()

        // All 75 unique aroma_XX + "common" = 76 families MUST be exposed (no .take(40) truncation)
        assertEquals(76, vm.uiState.value.availableFamilies.size)

        // Apply search + multi-filters
        vm.updateSearchQuery("Parfum 1")
        vm.applyMultiFilters(
            selectedStatusFilter = null,
            selectedGender = "female",
            selectedFamilies = setOf("aroma_10", "aroma_12"),
            selectedSeasons = setOf("Musim Panas"),
            selectedTimes = setOf("Siang Hari")
        )
        waitUntilLoaded()
        assertEquals(5, vm.uiState.value.activeFilterCount)
        assertEquals(setOf("fam-10", "fam-12"), vm.uiState.value.items.map { it.uuidInternal }.toSet())

        // clearActiveFilters keeps searchQuery while clearing all 5 filter groups
        vm.clearActiveFilters()
        waitUntilLoaded()
        assertEquals(0, vm.uiState.value.activeFilterCount)
        assertEquals("Parfum 1", vm.uiState.value.searchQuery)

        // resetFilters clears both filters and searchQuery
        vm.applyMultiFilters(
            selectedStatusFilter = false,
            selectedGender = "male",
            selectedFamilies = setOf("aroma_01"),
            selectedSeasons = emptySet(),
            selectedTimes = emptySet()
        )
        waitUntilLoaded()
        assertEquals(3, vm.uiState.value.activeFilterCount)

        vm.resetFilters()
        waitUntilLoaded()
        assertEquals(0, vm.uiState.value.activeFilterCount)
        assertEquals("", vm.uiState.value.searchQuery)
        assertEquals(75, vm.uiState.value.totalMatching)
    }
}
