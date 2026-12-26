package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LocalFragranceProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantCentralCatalogSelectionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaFilter
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAssistantConstants
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendComponentInput
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaStatus
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendSourceType
import com.sumberbarokah.posparfumrefill.domain.blendassistant.CreateBlendFormulaInput
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SaveBlendFormulaVersionInput
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SetBlendFormulaStatusInput
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogAccessState
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogItem
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogMetadata
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogRepository
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomBlendAssistantRepositoryTest {

    private lateinit var database: PosParfumDatabase
    private var currentTime = 1_800_000_000_000L
    private val clock = ClockProvider { currentTime }
    private var idSeq = 0
    private val nextId = {
        idSeq += 1
        "blend-gen-$idSeq"
    }

    private val tenant1 = TenantId("t1")
    private val tenant2 = TenantId("t2")
    private val owner1 = UserId("owner-1")
    private val cashier1 = UserId("cashier-1")

    private val fakeCentralItems = listOf(
        CentralCatalogItem(
            id = "central-uuid-1",
            centralCatalogCode = "PMTX0001",
            brand = "Atelier Central",
            name = "Amber Noir Central",
            gender = "UNISEX",
            fragranceFamily = "Woody Amber",
            topNotes = "Saffron, Bergamot",
            middleNotes = "Rose, Cedarwood",
            baseNotes = "Amber, Oud",
            overallNotes = "",
            seasonRecommendation = "Malam",
            timeOfDayRecommendation = "Malam",
            catalogVersion = "1.0.0"
        ),
        CentralCatalogItem(
            id = "central-uuid-unselected",
            centralCatalogCode = "PMTX0002",
            brand = "Atelier Central",
            name = "Unselected Central Mist",
            gender = "FEMALE",
            fragranceFamily = "Floral",
            topNotes = "Neroli",
            middleNotes = "Jasmine",
            baseNotes = "Musk",
            overallNotes = "",
            seasonRecommendation = "Siang",
            timeOfDayRecommendation = "Siang",
            catalogVersion = "1.0.0"
        )
    )

    private val fakeCentralRepo = object : CentralCatalogRepository {
        override suspend fun evaluateAccessState(
            tenantId: TenantId,
            hasCentralCatalogEntitlement: Boolean
        ): CentralCatalogAccessState = CentralCatalogAccessState.Unlocked(
            catalogVersion = "1.0.0",
            recordCount = fakeCentralItems.size,
            isSimulationBadgeVisible = false,
            simulationBadgeText = null
        )

        override suspend fun loadCatalogItems(
            tenantId: TenantId,
            hasCentralCatalogEntitlement: Boolean
        ): DomainResult<Pair<CentralCatalogMetadata, List<CentralCatalogItem>>> {
            val meta = CentralCatalogMetadata(
                schemaVersion = 1,
                catalogVersion = "1.0.0",
                environment = "TEST",
                recordCount = fakeCentralItems.size,
                columnCount = 11,
                ivBase64 = "aXY=",
                aadUtf8 = "aad",
                plaintextSha256 = "p",
                ciphertextSha256 = "c",
                ciphertextBytes = 100L
            )
            return DomainResult.Success(meta to fakeCentralItems)
        }

        override suspend fun findItemByUuid(
            tenantId: TenantId,
            hasCentralCatalogEntitlement: Boolean,
            uuid: String
        ): DomainResult<CentralCatalogItem?> =
            DomainResult.Success(fakeCentralItems.firstOrNull { it.id == uuid })

        override fun clearMemoryCache() = Unit
    }

    private lateinit var repository: RoomBlendAssistantRepository

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

        repository = RoomBlendAssistantRepository(
            database = database,
            centralCatalogRepository = fakeCentralRepo,
            clockProvider = clock,
            idGenerator = nextId
        )

        val coreDao = database.tenantCoreDao()
        coreDao.insertTenant(TenantEntity("t1", "TK-1", "Toko Satu", "Owner 1", "08111", TenantStatus.ACTIVE, currentTime, currentTime, currentTime))
        coreDao.insertTenant(TenantEntity("t2", "TK-2", "Toko Dua", "Owner 2", "08222", TenantStatus.ACTIVE, currentTime, currentTime, currentTime))
        coreDao.insertUser(AppUserEntity("owner-1", "t1", "Pemilik", UserRole.OWNER, 1, currentTime, currentTime))
        coreDao.insertUser(AppUserEntity("cashier-1", "t1", "Kasir", UserRole.CASHIER, 1, currentTime, currentTime))
        coreDao.insertUser(AppUserEntity("owner-2", "t2", "Pemilik 2", UserRole.OWNER, 1, currentTime, currentTime))

        insertLicense(tenantId = "t1", plan = PlanCode.PREMIUM, status = SubscriptionStatus.ACTIVE)

        val catalogDao = database.t05CatalogRecipeDao()
        // Local fragrance with full notes
        catalogDao.insertProduct(ProductCatalogEntity("loc-1", "t1", "FRAGRANCE", "Bergamot Breeze", "Maison Lokal", 1, currentTime, currentTime))
        catalogDao.insertFragranceProfile(
            LocalFragranceProfileEntity(
                id = "lfp-1",
                tenantId = "t1",
                productId = "loc-1",
                centralCatalogItemId = null,
                localDisplayName = null,
                localAlias = null,
                releaseYear = null,
                gender = "UNISEX",
                fragranceFamily = "Citrus",
                topNotes = "Bergamot, Lemon",
                middleNotes = "Green Tea",
                baseNotes = "White Musk",
                overallNotes = null,
                seasonRecommendation = null,
                timeOfDayRecommendation = null,
                isActive = 1
            )
        )
        // Local seed with NO notes (notes must stay null, never fabricated)
        catalogDao.insertProduct(ProductCatalogEntity("loc-2", "t1", "SEED", "Vanilla Bean Seed", "Lokal Bibit", 1, currentTime, currentTime))
        // Non-fragrance bottle (must never appear in blend aroma search)
        catalogDao.insertProduct(ProductCatalogEntity("bot-1", "t1", "BOTTLE", "Botol Kaca 30ml", null, 1, currentTime, currentTime))
        // Inactive local fragrance (must never appear)
        catalogDao.insertProduct(ProductCatalogEntity("loc-inactive", "t1", "FRAGRANCE", "Dead Rose", "Lokal", 0, currentTime, currentTime))
        // Central-linked local product (selected by tenant)
        catalogDao.insertProduct(ProductCatalogEntity("cent-prod-1", "t1", "FRAGRANCE", "Amber Noir Central", "Atelier Central", 1, currentTime, currentTime))
        catalogDao.insertFragranceProfile(
            LocalFragranceProfileEntity(
                id = "lfp-cent-1",
                tenantId = "t1",
                productId = "cent-prod-1",
                centralCatalogItemId = "central-uuid-1",
                localDisplayName = null,
                localAlias = null,
                releaseYear = null,
                gender = "UNISEX",
                fragranceFamily = "Woody Amber",
                topNotes = "Saffron, Bergamot",
                middleNotes = "Rose, Cedarwood",
                baseNotes = "Amber, Oud",
                overallNotes = null,
                seasonRecommendation = null,
                timeOfDayRecommendation = null,
                isActive = 1
            )
        )
        database.tenantCentralCatalogSelectionDao().upsert(
            TenantCentralCatalogSelectionEntity(
                tenantId = "t1",
                centralCatalogItemUuid = "central-uuid-1",
                isSelected = 1,
                selectedAt = currentTime,
                updatedAt = currentTime
            )
        )
        database.tenantCentralCatalogSelectionDao().upsert(
            TenantCentralCatalogSelectionEntity(
                tenantId = "t1",
                centralCatalogItemUuid = "central-uuid-unselected",
                isSelected = 0,
                selectedAt = currentTime,
                updatedAt = currentTime
            )
        )

        val custDao = database.customerDao()
        custDao.insertCustomer(CustomerProfileEntity("cust-active", "t1", "CST000001", "Rina Active", "6281234567890", null, 0, 1, null, currentTime, currentTime))
        custDao.insertCustomer(CustomerProfileEntity("cust-inactive", "t1", "CST000002", "Budi Nonaktif", "6281234567891", null, 0, 0, null, currentTime, currentTime))
        custDao.insertCustomer(CustomerProfileEntity("cust-merged", "t1", "CST000003", "Sari Merged", "6281234567892", null, 0, 0, "cust-active", currentTime, currentTime))
        custDao.insertCustomer(CustomerProfileEntity("cust-t2", "t2", "CST000001", "Tenant Two", "6281234567893", null, 0, 1, null, currentTime, currentTime))
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun insertLicense(tenantId: String, plan: PlanCode, status: SubscriptionStatus) {
        val dao = database.onboardingLicenseDao()
        val existing = dao.getLicenseStateByTenant(tenantId)
        val entity = LicenseStateEntity(
            id = existing?.id ?: "lic-$tenantId",
            tenantId = tenantId,
            planCode = plan,
            subscriptionStatus = status,
            demoStartedAt = null,
            demoExpiresAt = null,
            paidPeriodStartedAt = currentTime - 10_000L,
            paidPeriodExpiresAt = currentTime + 86_400_000L,
            graceExpiresAt = null,
            recoveryMode = 0,
            lastVerifiedAt = currentTime,
            lastTrustedTime = currentTime,
            lastSequence = 1L,
            lastPayload = null,
            lastSignature = null,
            clockAnomaly = 0,
            updatedAt = currentTime
        )
        if (existing == null) {
            dao.insertLicenseState(entity)
        } else {
            dao.updateLicenseState(entity)
        }
    }

    private fun session(role: UserRole = UserRole.OWNER, tenant: TenantId = tenant1): SessionContext = SessionContext(
        tenantId = tenant,
        userId = if (tenant == tenant2) UserId("owner-2") else if (role == UserRole.OWNER) owner1 else cashier1,
        role = role,
        deviceId = DeviceId("dev-1"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY", "LOCAL_CATALOG", "CENTRAL_CATALOG"),
            verifiedAtEpochMillis = currentTime
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(role),
        isAuthenticated = true
    )

    @Test
    fun searchFiltersSourcesRespectsEntitlementAndNeverFabricatesNotes() = runBlocking {
        val allRes = repository.searchAvailableAromas(session(), query = "", filter = BlendAromaFilter.ALL) as DomainResult.Success
        val names = allRes.data.candidates.map { it.aromaName }.toSet()
        assertEquals(setOf("Amber Noir Central", "Bergamot Breeze", "Vanilla Bean Seed"), names)
        assertTrue(allRes.data.centralCatalogAvailable)

        // Notes preserved faithfully as null when missing
        val vanilla = allRes.data.candidates.first { it.productId == "loc-2" }
        assertNull(vanilla.topNotes)
        assertNull(vanilla.overallNotes)

        // When downgraded to BIASA, CENTRAL_CATALOG items are locked & not leaked via LOCAL_PRODUCT
        insertLicense(tenantId = "t1", plan = PlanCode.BIASA, status = SubscriptionStatus.ACTIVE)
        val biasaAll = repository.searchAvailableAromas(session(), query = "", filter = BlendAromaFilter.ALL) as DomainResult.Success
        assertEquals(setOf("Bergamot Breeze", "Vanilla Bean Seed"), biasaAll.data.candidates.map { it.aromaName }.toSet())
        assertTrue(!biasaAll.data.centralCatalogAvailable)
    }

    @Test
    fun saveRequiresActiveSameTenantCustomerAndRejectsInactiveOrMerged() = runBlocking {
        val components = listOf(
            BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 60),
            BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 40)
        )

        val missingCust = repository.createCustomerFormula(
            session(),
            CreateBlendFormulaInput("", "Test", 30, null, components, "k-1")
        )
        assertEquals(ErrorCode.FIELD_REQUIRED, (missingCust as DomainResult.Failure).code)

        val inactiveCust = repository.createCustomerFormula(
            session(),
            CreateBlendFormulaInput("cust-inactive", "Test", 30, null, components, "k-2")
        )
        assertEquals(ErrorCode.CUSTOMER_INACTIVE, (inactiveCust as DomainResult.Failure).code)

        val mergedCust = repository.createCustomerFormula(
            session(),
            CreateBlendFormulaInput("cust-merged", "Test", 30, null, components, "k-3")
        )
        assertEquals(ErrorCode.CUSTOMER_INACTIVE, (mergedCust as DomainResult.Failure).code)

        val crossTenantCust = repository.createCustomerFormula(
            session(),
            CreateBlendFormulaInput("cust-t2", "Test", 30, null, components, "k-4")
        )
        assertEquals(ErrorCode.CUSTOMER_NOT_FOUND, (crossTenantCust as DomainResult.Failure).code)

        assertEquals(0, countTableRows("perfume_blend_formula"))
        assertEquals(0, countTableRows("perfume_blend_formula_version"))
        assertEquals(0, countTableRows("perfume_blend_formula_component"))
    }

    @Test
    fun appendOnlyVersioningSnapshotsSurviveCatalogMutationAndIsolatesPosTables() = runBlocking {
        // 1. Cashier creates formula v1 with local + central aromas
        val createV1 = repository.createCustomerFormula(
            session(UserRole.CASHIER),
            CreateBlendFormulaInput(
                customerId = "cust-active",
                formulaName = "Rina Signature",
                targetTotalMl = 30,
                testNotes = "Batch pertama",
                components = listOf(
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 60),
                    BlendComponentInput(
                        BlendSourceType.CENTRAL_CATALOG,
                        productId = "cent-prod-1",
                        centralCatalogItemId = "central-uuid-1",
                        percentage = 40
                    )
                ),
                idempotencyKey = "idem-v1"
            )
        ) as DomainResult.Success
        val formulaId = createV1.data.summary.id
        assertEquals(1, createV1.data.summary.latestVersionNumber)
        assertEquals(listOf(18, 12), createV1.data.versions.single().components.map { it.calculatedMl })

        // Duplicate idempotent submit with same key returns same v1 without incrementing version
        val replayV1 = repository.createCustomerFormula(
            session(UserRole.CASHIER),
            CreateBlendFormulaInput(
                customerId = "cust-active",
                formulaName = "Rina Signature",
                targetTotalMl = 30,
                testNotes = "Batch pertama",
                components = listOf(
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 60),
                    BlendComponentInput(
                        BlendSourceType.CENTRAL_CATALOG,
                        productId = "cent-prod-1",
                        centralCatalogItemId = "central-uuid-1",
                        percentage = 40
                    )
                ),
                idempotencyKey = "idem-v1"
            )
        ) as DomainResult.Success
        assertEquals(1, replayV1.data.summary.latestVersionNumber)

        // Mutate local product name & deactivate central item
        database.openHelper.writableDatabase.execSQL("UPDATE product_catalog SET product_name = 'Renamed Bergamot' WHERE id = 'loc-1'")
        database.openHelper.writableDatabase.execSQL("UPDATE local_fragrance_profile SET top_notes = 'Modified Top' WHERE id = 'lfp-1'")

        // 2. Append v2 with new formula name and Local + Seed
        currentTime += 5_000L
        val saveV2 = repository.saveFormulaVersion(
            session(),
            SaveBlendFormulaVersionInput(
                formulaId = formulaId,
                formulaName = "Rina Signature V2",
                targetTotalMl = 25,
                testNotes = "Lebih manis",
                components = listOf(
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 33),
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 67)
                ),
                idempotencyKey = "idem-v2"
            )
        ) as DomainResult.Success

        assertEquals(2, saveV2.data.versions.size)
        val v2 = saveV2.data.versions.first { it.versionNumber == 2 }
        val v1 = saveV2.data.versions.first { it.versionNumber == 1 }
        // v1 snapshot preserved original Bergamot Breeze & Saffron/Bergamot notes!
        assertEquals("Bergamot Breeze", v1.components.first { it.componentOrder == 1 }.aromaNameSnapshot)
        assertEquals("Bergamot, Lemon", v1.components.first { it.componentOrder == 1 }.topNotesSnapshot)
        assertEquals("Amber Noir Central", v1.components.first { it.componentOrder == 2 }.aromaNameSnapshot)
        // v2 used updated name and Largest Remainder for 25ml (33% -> 8ml, 67% -> 17ml)
        // and kept blank notes on Vanilla Bean Seed strictly null (never fabricated)
        assertEquals("Renamed Bergamot", v2.components.first { it.componentOrder == 1 }.aromaNameSnapshot)
        val vanillaSnapshot = v2.components.first { it.componentOrder == 2 }
        assertEquals("Lokal Bibit", vanillaSnapshot.brandSnapshot)
        assertNull(vanillaSnapshot.fragranceFamilySnapshot)
        assertNull(vanillaSnapshot.topNotesSnapshot)
        assertNull(vanillaSnapshot.middleNotesSnapshot)
        assertNull(vanillaSnapshot.baseNotesSnapshot)
        assertNull(vanillaSnapshot.overallNotesSnapshot)
        assertEquals(listOf(8, 17), v2.components.map { it.calculatedMl })

        // Multiple formulas per customer supported
        val secondFormula = repository.createCustomerFormula(
            session(),
            CreateBlendFormulaInput(
                customerId = "cust-active",
                formulaName = "Formula Malam",
                targetTotalMl = null,
                testNotes = null,
                components = listOf(
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 50),
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 50)
                ),
                idempotencyKey = "idem-f2-v1"
            )
        )
        assertTrue(secondFormula is DomainResult.Success)
        val listAll = repository.listCustomerFormulas(session(), "cust-active", includeArchived = true) as DomainResult.Success
        assertEquals(2, listAll.data.size)

        // Archive prevents adding v3 until reactivated
        val archived = repository.setFormulaStatus(session(), SetBlendFormulaStatusInput(formulaId, BlendFormulaStatus.ARCHIVED)) as DomainResult.Success
        assertEquals(BlendFormulaStatus.ARCHIVED, archived.data.summary.status)
        val blockedOnArchived = repository.saveFormulaVersion(
            session(),
            SaveBlendFormulaVersionInput(
                formulaId = formulaId,
                formulaName = "Should Fail",
                targetTotalMl = 30,
                testNotes = null,
                components = listOf(
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 50),
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 50)
                ),
                idempotencyKey = "idem-archived-v3"
            )
        )
        assertTrue(blockedOnArchived is DomainResult.Failure)

        // Verify SQLite triggers block UPDATE/DELETE on history and DELETE on formula
        val writable = database.openHelper.writableDatabase
        assertThrowsConstraint {
            writable.execSQL("DELETE FROM perfume_blend_formula WHERE id = '$formulaId'")
        }
        assertThrowsConstraint {
            writable.execSQL("UPDATE perfume_blend_formula_version SET target_total_ml = 99 WHERE id = '${v1.id}'")
        }
        assertThrowsConstraint {
            writable.execSQL("DELETE FROM perfume_blend_formula_version WHERE id = '${v1.id}'")
        }
        assertThrowsConstraint {
            writable.execSQL("UPDATE perfume_blend_formula_component SET percentage = 99 WHERE formula_version_id = '${v1.id}'")
        }
        assertThrowsConstraint {
            writable.execSQL("DELETE FROM perfume_blend_formula_component WHERE formula_version_id = '${v1.id}'")
        }

        // Strict POS isolation: POS tables have zero rows created
        listOf("refill_recipe", "recipe_component", "cart", "cart_line", "sale_transaction", "inventory_batch", "inventory_ledger")
            .forEach { table ->
                assertEquals("POS table $table must remain untouched", 0, countTableRows(table))
            }
    }

    @Test
    fun rejectsPercentageTotals99And101AndLeavesNoPartialDatabaseRows() = runBlocking {
        val invalid99 = repository.createCustomerFormula(
            session(),
            CreateBlendFormulaInput(
                customerId = "cust-active",
                formulaName = "Total 99",
                targetTotalMl = 30,
                testNotes = null,
                components = listOf(
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 50),
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 49)
                ),
                idempotencyKey = "k-99"
            )
        )
        assertEquals(ErrorCode.RECIPE_TOTAL_INVALID, (invalid99 as DomainResult.Failure).code)

        val invalid101 = repository.createCustomerFormula(
            session(),
            CreateBlendFormulaInput(
                customerId = "cust-active",
                formulaName = "Total 101",
                targetTotalMl = 30,
                testNotes = null,
                components = listOf(
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 60),
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 41)
                ),
                idempotencyKey = "k-101"
            )
        )
        assertEquals(ErrorCode.RECIPE_TOTAL_INVALID, (invalid101 as DomainResult.Failure).code)

        assertEquals(0, countTableRows("perfume_blend_formula"))
        assertEquals(0, countTableRows("perfume_blend_formula_version"))
        assertEquals(0, countTableRows("perfume_blend_formula_component"))
    }

    @Test
    fun enforcesRolePermissionEntitlementAndCrossTenantReadWriteDenial() = runBlocking {
        val created = repository.createCustomerFormula(
            session(UserRole.OWNER, tenant1),
            CreateBlendFormulaInput(
                customerId = "cust-active",
                formulaName = "Tenant 1 Private",
                targetTotalMl = 30,
                testNotes = null,
                components = listOf(
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 50),
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 50)
                ),
                idempotencyKey = "k-t1-priv"
            )
        ) as DomainResult.Success
        val formulaId = created.data.summary.id

        // Tenant 2 cannot read, append version, or archive Tenant 1 formula/customer
        val t2Session = session(UserRole.OWNER, tenant2)
        assertEquals(
            ErrorCode.CUSTOMER_NOT_FOUND,
            (repository.listCustomerFormulas(t2Session, "cust-active") as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.VALIDATION_ERROR,
            (repository.getFormulaDetail(t2Session, formulaId) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.VALIDATION_ERROR,
            (repository.saveFormulaVersion(
                t2Session,
                SaveBlendFormulaVersionInput(
                    formulaId = formulaId,
                    formulaName = "Hijack",
                    targetTotalMl = 20,
                    testNotes = null,
                    components = listOf(
                        BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 50),
                        BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 50)
                    ),
                    idempotencyKey = "k-hijack"
                )
            ) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.VALIDATION_ERROR,
            (repository.setFormulaStatus(
                t2Session,
                SetBlendFormulaStatusInput(formulaId, BlendFormulaStatus.ARCHIVED)
            ) as DomainResult.Failure).code
        )

        // Unauthenticated session denied
        val unauthSession = session().copy(isAuthenticated = false)
        assertTrue(repository.searchAvailableAromas(unauthSession, "").let { it is DomainResult.Failure })
        assertTrue(repository.getFormulaDetail(unauthSession, formulaId).let { it is DomainResult.Failure })

        // Missing permission denied
        val noPermSession = session(UserRole.CASHIER).copy(effectivePermissions = emptySet())
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (repository.searchAvailableAromas(noPermSession, "") as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (repository.listCustomerFormulas(noPermSession, "cust-active") as DomainResult.Failure).code
        )

        // Expired license blocks writes (POS_TRANSACTION) while keeping read-only VIEW_HISTORY accessible (and locks central catalog)
        insertLicense(tenantId = "t1", plan = PlanCode.BIASA, status = SubscriptionStatus.EXPIRED)
        val expiredSession = session().copy(
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.EXPIRED,
                activeEntitlements = setOf("VIEW_HISTORY"),
                verifiedAtEpochMillis = currentTime
            )
        )
        assertTrue(repository.getFormulaDetail(expiredSession, formulaId) is DomainResult.Success)
        assertTrue(
            repository.createCustomerFormula(
                expiredSession,
                CreateBlendFormulaInput(
                    customerId = "cust-active",
                    formulaName = "Blocked",
                    targetTotalMl = 30,
                    testNotes = null,
                    components = listOf(
                        BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 50),
                        BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 50)
                    ),
                    idempotencyKey = "k-expired"
                )
            ) is DomainResult.Failure
        )

        // Recovery mode blocks reads and writes (fail-closed)
        insertLicense(tenantId = "t1", plan = PlanCode.BIASA, status = SubscriptionStatus.RECOVERY_MODE)
        assertTrue(repository.searchAvailableAromas(expiredSession, "") is DomainResult.Failure)
        assertTrue(repository.getFormulaDetail(expiredSession, formulaId) is DomainResult.Failure)
        assertTrue(repository.listCustomerFormulas(expiredSession, "cust-active") is DomainResult.Failure)
    }

    @Test
    fun idempotencyReplayConflictAndConcurrentSavesPreventDuplicateVersions() = runBlocking {
        val v1 = repository.createCustomerFormula(
            session(),
            CreateBlendFormulaInput(
                customerId = "cust-active",
                formulaName = "Concurrent Blend",
                targetTotalMl = 30,
                testNotes = "Initial",
                components = listOf(
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 60),
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 40)
                ),
                idempotencyKey = "idem-base-v1"
            )
        ) as DomainResult.Success
        val formulaId = v1.data.summary.id

        // Concurrent replay with identical idempotency key produces single v2
        val replayResults = coroutineScope {
            List(2) {
                async {
                    repository.saveFormulaVersion(
                        session(),
                        SaveBlendFormulaVersionInput(
                            formulaId = formulaId,
                            formulaName = "Concurrent Blend V2",
                            targetTotalMl = 25,
                            testNotes = "Retry safe",
                            components = listOf(
                                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 70),
                                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 30)
                            ),
                            idempotencyKey = "idem-concurrent-v2"
                        )
                    )
                }
            }.awaitAll()
        }
        assertTrue(replayResults.all { it is DomainResult.Success })
        assertEquals(2, (replayResults[0] as DomainResult.Success).data.summary.latestVersionNumber)
        assertEquals(2, (replayResults[1] as DomainResult.Success).data.summary.latestVersionNumber)

        // Same idempotency key with different payload -> IDEMPOTENCY_CONFLICT without adding version
        val conflict = repository.saveFormulaVersion(
            session(),
            SaveBlendFormulaVersionInput(
                formulaId = formulaId,
                formulaName = "Different Payload",
                targetTotalMl = 50,
                testNotes = null,
                components = listOf(
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 80),
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 20)
                ),
                idempotencyKey = "idem-concurrent-v2"
            )
        )
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (conflict as DomainResult.Failure).code)

        // Concurrent saves with distinct keys -> monotonic v3 and v4 with zero version collision
        val distinctConcurrent = coroutineScope {
            listOf("idem-concurrent-a", "idem-concurrent-b").mapIndexed { idx, key ->
                async {
                    repository.saveFormulaVersion(
                        session(),
                        SaveBlendFormulaVersionInput(
                            formulaId = formulaId,
                            formulaName = "Concurrent #$idx",
                            targetTotalMl = 40,
                            testNotes = null,
                            components = listOf(
                                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 55 + idx),
                                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-2", percentage = 45 - idx)
                            ),
                            idempotencyKey = key
                        )
                    )
                }
            }.awaitAll()
        }
        assertTrue(distinctConcurrent.all { it is DomainResult.Success })
        val detail = (repository.getFormulaDetail(session(), formulaId) as DomainResult.Success).data
        assertEquals(listOf(4, 3, 2, 1), detail.versions.map { it.versionNumber })
    }

    @Test
    fun savedFormulasRemainReadableOfflineAfterCatalogDeactivationAndCustomerArchive() = runBlocking {
        val saved = repository.createCustomerFormula(
            session(),
            CreateBlendFormulaInput(
                customerId = "cust-active",
                formulaName = "Offline Durable Blend",
                targetTotalMl = 30,
                testNotes = "Simpan offline",
                components = listOf(
                    BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "loc-1", percentage = 60),
                    BlendComponentInput(
                        BlendSourceType.CENTRAL_CATALOG,
                        productId = "cent-prod-1",
                        centralCatalogItemId = "central-uuid-1",
                        percentage = 40
                    )
                ),
                idempotencyKey = "idem-offline-v1"
            )
        ) as DomainResult.Success
        val formulaId = saved.data.summary.id

        // Archive formula, deactivate source catalog item, unselect central item, deactivate customer, and switch to BIASA offline
        repository.setFormulaStatus(session(), SetBlendFormulaStatusInput(formulaId, BlendFormulaStatus.ARCHIVED))
        database.openHelper.writableDatabase.execSQL("UPDATE product_catalog SET is_active = 0 WHERE id IN ('loc-1', 'cent-prod-1')")
        database.openHelper.writableDatabase.execSQL("UPDATE tenant_central_catalog_selection SET is_selected = 0 WHERE central_catalog_item_uuid = 'central-uuid-1'")
        database.openHelper.writableDatabase.execSQL("UPDATE customer_profile SET is_active = 0 WHERE id = 'cust-active'")
        insertLicense(tenantId = "t1", plan = PlanCode.BIASA, status = SubscriptionStatus.ACTIVE)

        val offlineRepo = RoomBlendAssistantRepository(
            database = database,
            centralCatalogRepository = null,
            clockProvider = clock,
            idGenerator = nextId
        )
        val offlineSession = session().copy(
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY", "LOCAL_CATALOG"),
                verifiedAtEpochMillis = currentTime
            )
        )

        val summaries = offlineRepo.listCustomerFormulas(offlineSession, "cust-active", includeArchived = true) as DomainResult.Success
        assertEquals(1, summaries.data.size)
        assertEquals(BlendFormulaStatus.ARCHIVED, summaries.data.single().status)

        val detail = offlineRepo.getFormulaDetail(offlineSession, formulaId) as DomainResult.Success
        val version = detail.data.versions.single()
        assertEquals(2, version.components.size)
        assertEquals("Bergamot Breeze", version.components[0].aromaNameSnapshot)
        assertEquals("Amber Noir Central", version.components[1].aromaNameSnapshot)
        assertEquals(listOf(18, 12), version.components.map { it.calculatedMl })
    }

    private fun countTableRows(table: String): Int =
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use { c ->
            assertTrue(c.moveToFirst())
            c.getInt(0)
        }

    private fun assertThrowsConstraint(block: () -> Unit) {
        var threw = false
        try {
            block()
        } catch (_: SQLiteConstraintException) {
            threw = true
        }
        assertTrue("Expected SQLiteConstraintException", threw)
    }
}
