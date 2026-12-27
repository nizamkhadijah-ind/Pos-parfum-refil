package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefillRecipeEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.essentialoil.AddEssentialOilSafetyReferenceInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilFormulaInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilFormulaVersionInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilIngredientInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilConstants
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaComponentInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaType
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilRecordStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilSourceType
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ExposureContext
import com.sumberbarokah.posparfumrefill.domain.essentialoil.IngredientSafetySummaryStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SafetyReviewStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SetEssentialOilFormulaStatusInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.UpdateEssentialOilIngredientInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.UpdateEssentialOilSafetyReferenceInput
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomEssentialOilRepositoryTest {

    private lateinit var database: PosParfumDatabase
    private lateinit var repository: RoomEssentialOilRepository
    private var now = 1_800_000_000_000L
    private val clock = ClockProvider { now }
    private var idSeq = 0
    private val nextId = {
        idSeq += 1
        "eo-gen-$idSeq"
    }

    private val t1 = TenantId("t1")
    private val t2 = TenantId("t2")

    private fun ownerSession(tenant: TenantId = t1, user: String = "owner-1") = SessionContext(
        tenantId = tenant,
        userId = UserId(user),
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-eo"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private fun cashierSession(tenant: TenantId = t1, user: String = "cashier-1") = SessionContext(
        tenantId = tenant,
        userId = UserId(user),
        role = UserRole.CASHIER,
        deviceId = DeviceId("dev-eo"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true
    )

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
        repository = RoomEssentialOilRepository(
            database = database,
            clockProvider = clock,
            idGenerator = nextId
        )

        val core = database.tenantCoreDao()
        core.insertTenant(TenantEntity("t1", "TK-1", "Toko Satu", "Owner 1", "08111", TenantStatus.ACTIVE, now, now, now))
        core.insertTenant(TenantEntity("t2", "TK-2", "Toko Dua", "Owner 2", "08222", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity("owner-1", "t1", "Pemilik 1", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity("cashier-1", "t1", "Kasir 1", UserRole.CASHIER, 1, now, now))
        core.insertUser(AppUserEntity("owner-2", "t2", "Pemilik 2", UserRole.OWNER, 1, now, now))
        insertLicense("t1")
        insertLicense("t2")

        // Seed minimal POS records to verify zero mutation (T22-16)
        database.t05CatalogRecipeDao().insertProduct(
            ProductCatalogEntity("pos-p1", "t1", "FRAGRANCE", "POS Perfume", "Lokal", 1, now, now)
        )
        database.t05CatalogRecipeDao().insertRecipe(
            RefillRecipeEntity("pos-r1", "t1", "POS Standard", 1, 1, "owner-1", now)
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun insertLicense(tenantId: String) {
        database.onboardingLicenseDao().insertLicenseState(
            LicenseStateEntity(
                id = "lic-$tenantId",
                tenantId = tenantId,
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                demoStartedAt = null,
                demoExpiresAt = null,
                paidPeriodStartedAt = now - 1000L,
                paidPeriodExpiresAt = now + 86_400_000L,
                graceExpiresAt = null,
                recoveryMode = 0,
                lastVerifiedAt = now,
                lastTrustedTime = now,
                lastSequence = 1L,
                lastPayload = null,
                lastSignature = null,
                clockAnomaly = 0,
                updatedAt = now
            )
        )
    }

    @Test
    fun t22_01_and_t22_02_moduleDisabledAndCashierBlockedOnAllReadsAndMutations() = runBlocking {
        val owner = ownerSession()
        val cashier = cashierSession()

        // Default is disabled
        val initialStatus = (repository.getModuleStatus(owner) as DomainResult.Success).data
        assertFalse(initialStatus.enabled)
        assertFalse(initialStatus.cloudAiAvailable)

        // When disabled, OWNER cannot read/write operational data
        assertTrue(repository.listIngredients(owner) is DomainResult.Failure)
        assertTrue(
            repository.createIngredient(owner, CreateEssentialOilIngredientInput("Lavender")) is DomainResult.Failure
        )
        assertTrue(repository.listFormulas(owner) is DomainResult.Failure)

        // Cashier denied on module status, toggle, reads, and writes
        val cashierToggle = repository.setModuleEnabled(cashier, true)
        assertTrue(cashierToggle is DomainResult.Failure)
        assertEquals(ErrorCode.OWNER_PERMISSION_REQUIRED, (cashierToggle as DomainResult.Failure).code)
        assertTrue(repository.getModuleStatus(cashier) is DomainResult.Failure)

        // OWNER enables module
        val enabled = (repository.setModuleEnabled(owner, true) as DomainResult.Success).data
        assertTrue(enabled.enabled)

        // Cashier still blocked even when module is enabled
        assertTrue(repository.listIngredients(cashier) is DomainResult.Failure)
        assertTrue(repository.createIngredient(cashier, CreateEssentialOilIngredientInput("Mint")) is DomainResult.Failure)
        assertTrue(repository.listFormulas(cashier) is DomainResult.Failure)

        // OWNER disables module again -> operational calls rejected
        val disabled = (repository.setModuleEnabled(owner, false) as DomainResult.Success).data
        assertFalse(disabled.enabled)
        assertTrue(repository.listIngredients(owner) is DomainResult.Failure)
    }

    @Test
    fun t22_03_t22_04_ingredientCrudSearchAndTenantIsolation() = runBlocking {
        val owner1 = ownerSession(t1, "owner-1")
        val owner2 = ownerSession(t2, "owner-2")
        repository.setModuleEnabled(owner1, true)
        repository.setModuleEnabled(owner2, true)

        val lav = (repository.createIngredient(
            owner1,
            CreateEssentialOilIngredientInput(
                commonName = "Lavender",
                botanicalName = "Lavandula angustifolia",
                inciName = "Lavandula Angustifolia Oil",
                synonyms = "True Lavender",
                originInfo = "   ",
                plantPart = "",
                extractionMethod = null
            )
        ) as DomainResult.Success).data
        assertNull(lav.ingredient.originInfo)
        assertNull(lav.ingredient.plantPart)
        assertNull(lav.ingredient.extractionMethod)

        repository.createIngredient(
            owner2,
            CreateEssentialOilIngredientInput(
                commonName = "Lavender Tenant 2",
                botanicalName = "Lavandula latifolia"
            )
        )

        // Search by common, botanical, INCI, synonym
        assertEquals(1, (repository.listIngredients(owner1, query = "Lavender") as DomainResult.Success).data.size)
        assertEquals(1, (repository.listIngredients(owner1, query = "angustifolia") as DomainResult.Success).data.size)
        assertEquals(1, (repository.listIngredients(owner1, query = "Angustifolia Oil") as DomainResult.Success).data.size)
        assertEquals(1, (repository.listIngredients(owner1, query = "True Lavender") as DomainResult.Success).data.size)

        // Cross-tenant isolation: owner1 cannot access owner2 data, and tenant1 module toggle does not enable tenant2
        assertEquals(1, (repository.listIngredients(owner2, query = "Lavender") as DomainResult.Success).data.size)
        assertTrue(repository.getIngredientDetail(owner2, lav.ingredient.id) is DomainResult.Failure)
    }

    @Test
    fun t22_05_t22_06_safetyReferencesStatusesIffRejectionAndWarnings() = runBlocking {
        val owner = ownerSession()
        repository.setModuleEnabled(owner, true)
        val ing = (repository.createIngredient(owner, CreateEssentialOilIngredientInput("Bergamot")) as DomainResult.Success).data.ingredient

        // Reject IFF
        val iffAttempt = repository.addSafetyReference(
            owner,
            AddEssentialOilSafetyReferenceInput(
                ingredientId = ing.id,
                sourceType = EssentialOilSourceType.OFFICIAL_STANDARD,
                publisherName = "International Flavors & Fragrances",
                documentTitle = "Compendium 14th Ed"
            )
        )
        assertTrue(iffAttempt is DomainResult.Failure)

        // Incomplete / Unreviewed / Reviewed / Conflict
        val refUnrev = (repository.addSafetyReference(
            owner,
            AddEssentialOilSafetyReferenceInput(
                ingredientId = ing.id,
                sourceType = EssentialOilSourceType.SUPPLIER_SDS,
                publisherName = "PT Aroma Nusantara",
                documentTitle = "SDS Bergamot FCF",
                reviewStatus = SafetyReviewStatus.UNREVIEWED
            )
        ) as DomainResult.Success).data
        assertNull(refUnrev.documentVersion)
        assertTrue(refUnrev.completenessWarnings.isNotEmpty())

        var detail = (repository.getIngredientDetail(owner, ing.id) as DomainResult.Success).data
        assertEquals(IngredientSafetySummaryStatus.UNREVIEWED, detail.ingredient.safetyAssessment.summaryStatus)
        assertTrue(detail.ingredient.safetyAssessment.hasWarning)

        // Update to REVIEWED with complete fields -> still labeled non-certification
        repository.updateSafetyReference(
            owner,
            UpdateEssentialOilSafetyReferenceInput(
                referenceId = refUnrev.id,
                sourceType = EssentialOilSourceType.SUPPLIER_SDS,
                publisherName = "PT Aroma Nusantara",
                documentTitle = "SDS Bergamot FCF",
                documentVersion = "Rev 3.1",
                referenceLocator = "Section 2 & 11",
                sourceUrl = "https://example.org/sds-bergamot",
                reviewStatus = SafetyReviewStatus.REVIEWED,
                reviewNotes = "Ditinjau OWNER"
            )
        )
        detail = (repository.getIngredientDetail(owner, ing.id) as DomainResult.Success).data
        assertEquals(IngredientSafetySummaryStatus.OWNER_REVIEWED_NOT_CERTIFIED, detail.ingredient.safetyAssessment.summaryStatus)
        assertFalse(detail.ingredient.safetyAssessment.summaryStatus.displayLabel.contains("Sertifikasi Aman"))

        // Adding CONFLICT overrides summary status to CONFLICT
        repository.addSafetyReference(
            owner,
            AddEssentialOilSafetyReferenceInput(
                ingredientId = ing.id,
                sourceType = EssentialOilSourceType.SUPPLIER_TECHNICAL,
                publisherName = "Supplier Alternatif",
                documentTitle = "TDS Bergamot",
                reviewStatus = SafetyReviewStatus.CONFLICT,
                reviewNotes = "Data berbeda antar pemasok"
            )
        )
        detail = (repository.getIngredientDetail(owner, ing.id) as DomainResult.Success).data
        assertEquals(IngredientSafetySummaryStatus.CONFLICT, detail.ingredient.safetyAssessment.summaryStatus)
        assertTrue(detail.ingredient.safetyAssessment.hasWarning)
    }

    @Test
    fun t22_07_to_t22_16_blendingLayeringSnapshotsIdempotencyAndZeroPosMutation() = runBlocking {
        val owner = ownerSession()
        repository.setModuleEnabled(owner, true)

        val ingA = (repository.createIngredient(owner, CreateEssentialOilIngredientInput("Lavender", "Lavandula angustifolia")) as DomainResult.Success).data.ingredient
        val ingB = (repository.createIngredient(owner, CreateEssentialOilIngredientInput("Sweet Orange", "Citrus sinensis")) as DomainResult.Success).data.ingredient
        val ingC = (repository.createIngredient(owner, CreateEssentialOilIngredientInput("Cedarwood", "Cedrus atlantica")) as DomainResult.Success).data.ingredient

        // Save BLENDING formula v1 with target 10 ml (33/33/34 -> 3/3/4)
        val blendV1 = (repository.saveFormula(
            owner,
            CreateEssentialOilFormulaInput(
                formulaName = "Calm Diffuser",
                formulaType = EssentialOilFormulaType.BLENDING,
                intendedPurpose = "Eksperimen diffuser ruang",
                exposureContext = ExposureContext.DIFFUSION,
                targetTotalMl = 10,
                formulaNotes = "Catatan awal",
                testNotes = "Uji kertas blotter",
                components = listOf(
                    EssentialOilFormulaComponentInput(ingA.id, 33),
                    EssentialOilFormulaComponentInput(ingB.id, 33),
                    EssentialOilFormulaComponentInput(ingC.id, 34)
                ),
                idempotencyKey = "blend-k1"
            )
        ) as DomainResult.Success).data

        assertEquals(1, blendV1.versions.size)
        val v1Comp = blendV1.versions.first().components.sortedBy { it.componentOrder }
        assertEquals(listOf(3, 3, 4), v1Comp.map { it.calculatedVolumeMl })
        assertTrue(blendV1.versions.first().safetyNoticeSnapshot.contains(EssentialOilConstants.UNVERIFIED_NOTICE_PREFIX))

        // Idempotent replay with same key returns same version, no duplicate
        val replay = (repository.saveFormula(
            owner,
            CreateEssentialOilFormulaInput(
                formulaName = "Calm Diffuser",
                formulaType = EssentialOilFormulaType.BLENDING,
                intendedPurpose = "Eksperimen diffuser ruang",
                exposureContext = ExposureContext.DIFFUSION,
                targetTotalMl = 10,
                formulaNotes = "Catatan awal",
                testNotes = "Uji kertas blotter",
                components = listOf(
                    EssentialOilFormulaComponentInput(ingA.id, 33),
                    EssentialOilFormulaComponentInput(ingB.id, 33),
                    EssentialOilFormulaComponentInput(ingC.id, 34)
                ),
                idempotencyKey = "blend-k1"
            )
        ) as DomainResult.Success).data
        assertEquals(blendV1.summary.id, replay.summary.id)
        assertEquals(1, replay.versions.size)

        // Mutate key with different payload -> IDEMPOTENCY_CONFLICT
        val conflict = repository.saveFormula(
            owner,
            CreateEssentialOilFormulaInput(
                formulaName = "Different Name",
                formulaType = EssentialOilFormulaType.BLENDING,
                exposureContext = ExposureContext.DIFFUSION,
                targetTotalMl = 10,
                components = listOf(
                    EssentialOilFormulaComponentInput(ingA.id, 50),
                    EssentialOilFormulaComponentInput(ingB.id, 50)
                ),
                idempotencyKey = "blend-k1"
            )
        )
        assertTrue(conflict is DomainResult.Failure)
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (conflict as DomainResult.Failure).code)

        // Edit master ingredient & archive it -> historical v1 snapshot MUST remain unchanged (T22-13)
        repository.updateIngredient(
            owner,
            UpdateEssentialOilIngredientInput(
                ingredientId = ingA.id,
                commonName = "Lavender Renamed",
                botanicalName = "Updated Botanical",
                status = EssentialOilRecordStatus.ARCHIVED
            )
        )
        val afterRename = (repository.getFormulaDetail(owner, blendV1.summary.id) as DomainResult.Success).data
        assertEquals("Lavender", afterRename.versions.first().components.first { it.componentOrder == 1 }.commonNameSnapshot)
        assertEquals("Lavandula angustifolia", afterRename.versions.first().components.first { it.componentOrder == 1 }.botanicalNameSnapshot)

        // Create v2 with active ingredients only (ingA archived so rejected if referenced)
        val archivedRef = repository.createFormulaVersion(
            owner,
            CreateEssentialOilFormulaVersionInput(
                formulaId = blendV1.summary.id,
                formulaName = "Calm Diffuser v2",
                exposureContext = ExposureContext.DIFFUSION,
                targetTotalMl = 10,
                components = listOf(
                    EssentialOilFormulaComponentInput(ingA.id, 50),
                    EssentialOilFormulaComponentInput(ingB.id, 50)
                ),
                idempotencyKey = "blend-k-arch"
            )
        )
        assertTrue(archivedRef is DomainResult.Failure)

        // Concurrent saves of v2 produce unique sequential version numbers without duplicates
        val results = coroutineScope {
            listOf(
                async {
                    repository.createFormulaVersion(
                        owner,
                        CreateEssentialOilFormulaVersionInput(
                            formulaId = blendV1.summary.id,
                            formulaName = "Calm Diffuser A",
                            exposureContext = ExposureContext.DIFFUSION,
                            targetTotalMl = 20,
                            components = listOf(
                                EssentialOilFormulaComponentInput(ingB.id, 60),
                                EssentialOilFormulaComponentInput(ingC.id, 40)
                            ),
                            idempotencyKey = "blend-k2-a"
                        )
                    )
                },
                async {
                    repository.createFormulaVersion(
                        owner,
                        CreateEssentialOilFormulaVersionInput(
                            formulaId = blendV1.summary.id,
                            formulaName = "Calm Diffuser B",
                            exposureContext = ExposureContext.DIFFUSION,
                            targetTotalMl = 20,
                            components = listOf(
                                EssentialOilFormulaComponentInput(ingB.id, 40),
                                EssentialOilFormulaComponentInput(ingC.id, 60)
                            ),
                            idempotencyKey = "blend-k2-b"
                        )
                    )
                }
            ).awaitAll()
        }
        assertTrue(results.all { it is DomainResult.Success })
        val detailV3 = (repository.getFormulaDetail(owner, blendV1.summary.id) as DomainResult.Success).data
        assertEquals(listOf(3, 2, 1), detailV3.versions.map { it.versionNumber })

        // LAYERING formula accepts 1+ ordered ingredients, strictly stores NULL percentage / target / calculated_volume_ml
        val layer = (repository.saveFormula(
            owner,
            CreateEssentialOilFormulaInput(
                formulaName = "Evening Layer",
                formulaType = EssentialOilFormulaType.LAYERING,
                exposureContext = ExposureContext.INHALATION,
                targetTotalMl = null,
                components = listOf(
                    EssentialOilFormulaComponentInput(ingC.id, percentage = null),
                    EssentialOilFormulaComponentInput(ingB.id, percentage = null)
                ),
                idempotencyKey = "layer-k1"
            )
        ) as DomainResult.Success).data
        assertNull(layer.versions.first().targetTotalMl)
        val layerComps = layer.versions.first().components.sortedBy { it.componentOrder }
        assertEquals(listOf(ingC.id, ingB.id), layerComps.map { it.ingredientId })
        assertTrue(layerComps.all { it.percentage == null && it.calculatedVolumeMl == null })

        // Archive and reactivate formula
        repository.setFormulaStatus(owner, SetEssentialOilFormulaStatusInput(layer.summary.id, EssentialOilRecordStatus.ARCHIVED))
        assertEquals(1, (repository.listFormulas(owner, statusFilter = EssentialOilRecordStatus.ARCHIVED) as DomainResult.Success).data.size)
        repository.setFormulaStatus(owner, SetEssentialOilFormulaStatusInput(layer.summary.id, EssentialOilRecordStatus.ACTIVE))
        assertEquals(0, (repository.listFormulas(owner, statusFilter = EssentialOilRecordStatus.ARCHIVED) as DomainResult.Success).data.size)

        // Verify POS tables completely untouched (T22-16)
        val readable = database.openHelper.readableDatabase
        readable.query("SELECT COUNT(*) FROM product_catalog").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        readable.query("SELECT COUNT(*) FROM refill_recipe").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        readable.query("SELECT COUNT(*) FROM inventory_ledger").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        readable.query("SELECT COUNT(*) FROM sale_transaction").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
    }

    @Test
    fun t22_18_sqliteTriggerFailureRollsBackAtomicallyWithoutPartialVersion() = runBlocking {
        val owner = ownerSession()
        repository.setModuleEnabled(owner, true)
        val ingA = (repository.createIngredient(owner, CreateEssentialOilIngredientInput("Pine")) as DomainResult.Success).data.ingredient
        val ingB = (repository.createIngredient(owner, CreateEssentialOilIngredientInput("Eucalyptus")) as DomainResult.Success).data.ingredient

        // Install a temporary BEFORE INSERT trigger on component table to simulate DB write failure / disk full
        val writable = database.openHelper.writableDatabase
        writable.execSQL(
            """
            CREATE TRIGGER tmp_fail_eo_component
            BEFORE INSERT ON essential_oil_formula_component
            BEGIN
                SELECT RAISE(ABORT, 'simulated disk full failure');
            END
            """.trimIndent()
        )
        val failed = repository.saveFormula(
            owner,
            CreateEssentialOilFormulaInput(
                formulaName = "Should Rollback",
                formulaType = EssentialOilFormulaType.BLENDING,
                exposureContext = ExposureContext.DIFFUSION,
                targetTotalMl = 10,
                components = listOf(
                    EssentialOilFormulaComponentInput(ingA.id, 50),
                    EssentialOilFormulaComponentInput(ingB.id, 50)
                ),
                idempotencyKey = "rollback-k1"
            )
        )
        assertTrue(failed is DomainResult.Failure)

        // Ensure zero partial formula header / version rows committed
        writable.query("SELECT COUNT(*) FROM essential_oil_formula").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        writable.query("SELECT COUNT(*) FROM essential_oil_formula_version").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        writable.execSQL("DROP TRIGGER tmp_fail_eo_component")
    }
}
