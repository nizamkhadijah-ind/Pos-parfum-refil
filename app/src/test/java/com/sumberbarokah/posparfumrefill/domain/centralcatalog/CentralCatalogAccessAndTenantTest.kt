package com.sumberbarokah.posparfumrefill.domain.centralcatalog

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LocalFragranceProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.repository.AssetCentralCatalogRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCartRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomLicenseRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomTenantCentralCatalogRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineInput
import com.sumberbarokah.posparfumrefill.domain.license.CreateQrLicenseRequestUseCase
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyRegistry
import com.sumberbarokah.posparfumrefill.domain.license.VerifyAndApplyQrResponseUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceFingerprintProvider
import com.sumberbarokah.posparfumrefill.platform.centralcatalog.CentralCatalogAssetCrypto
import com.sumberbarokah.posparfumrefill.platform.centralcatalog.DebugCentralCatalogKeyMaterial
import com.sumberbarokah.posparfumrefill.platform.centralcatalog.KeystoreCentralCatalogKeyStore
import com.sumberbarokah.posparfumrefill.platform.qr.EcdsaQrSignatureVerifier
import com.sumberbarokah.posparfumrefill.platform.qr.PlatformQrLicenseEnvironment
import com.sumberbarokah.posparfumrefill.platform.qr.SimulatedQrLicenseOption
import com.sumberbarokah.posparfumrefill.platform.security.LocalKeyProtector
import com.sumberbarokah.posparfumrefill.platform.security.ProtectedKeyMaterial
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CentralCatalogAccessAndTenantTest {

    private lateinit var context: Context
    private lateinit var db: PosParfumDatabase
    private lateinit var keyStoreFile: File
    private lateinit var keyProtector: LocalKeyProtector
    private lateinit var keyStore: KeystoreCentralCatalogKeyStore
    private lateinit var assetSource: CentralCatalogAssetSource
    private lateinit var catalogRepo: AssetCentralCatalogRepository
    private lateinit var selectionRepo: RoomTenantCentralCatalogRepository
    private lateinit var licenseRepo: RoomLicenseRepository
    private lateinit var cartRepo: RoomCartRepository

    private var nowMs: Long = 1_765_000_000_000L
    private val clock = object : ClockProvider {
        override fun nowEpochMillis(): Long = nowMs
    }

    private val tenantA = TenantId("tenant-a")
    private val tenantB = TenantId("tenant-b")
    private val ownerA = UserId("owner-a")
    private val cashierA = UserId("cashier-a")
    private val ownerB = UserId("owner-b")
    private val deviceA = DeviceId("dev-a")
    private val deviceB = DeviceId("dev-b")

    private fun resolveAppDir(): File {
        val candidates = listOf(File("."), File("app"))
        return candidates.firstOrNull { File(it, "src/debug/assets").isDirectory }
            ?: error("Cannot locate app/src/debug/assets")
    }

    private fun makeSession(tenant: TenantId, user: UserId, role: UserRole, device: DeviceId): SessionContext =
        SessionContext(
            tenantId = tenant,
            userId = user,
            role = role,
            deviceId = device,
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

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()

        val appDir = resolveAppDir()
        assetSource = object : CentralCatalogAssetSource {
            override val isAssetAvailableForBuild: Boolean = true
            override val isDebugCatalogSimulation: Boolean = true
            override val simulationBadgeText: String = "SIMULASI DEBUG"
            override fun readMetadata(): DomainResult<CentralCatalogMetadata> =
                CentralCatalogAssetCrypto.parseMetadataJson(
                    File(appDir, "src/debug/assets/${DebugCentralCatalogKeyMaterial.META_PATH}").readText()
                )
            override fun readCiphertextBytes(): DomainResult<ByteArray> =
                DomainResult.Success(
                    File(appDir, "src/debug/assets/${DebugCentralCatalogKeyMaterial.ASSET_PATH}").readBytes()
                )
        }

        val secretKey: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        keyProtector = object : LocalKeyProtector {
            override fun protect(plaintextSecret: ByteArray): DomainResult<ProtectedKeyMaterial> {
                val c = Cipher.getInstance("AES/GCM/NoPadding")
                c.init(Cipher.ENCRYPT_MODE, secretKey)
                return DomainResult.Success(ProtectedKeyMaterial(c.iv, c.doFinal(plaintextSecret)))
            }
            override fun unprotect(protectedMaterial: ProtectedKeyMaterial): DomainResult<ByteArray> {
                val c = Cipher.getInstance("AES/GCM/NoPadding")
                c.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, protectedMaterial.iv))
                return DomainResult.Success(c.doFinal(protectedMaterial.ciphertext))
            }
        }
        keyStoreFile = File(context.noBackupFilesDir, "t15_test_store.enc.json").apply { delete() }
        keyStore = KeystoreCentralCatalogKeyStore(context, keyProtector, keyStoreFile)
        catalogRepo = AssetCentralCatalogRepository(assetSource, keyStore, CentralCatalogAssetCrypto())
        selectionRepo = RoomTenantCentralCatalogRepository(db)
        licenseRepo = RoomLicenseRepository(db)
        cartRepo = RoomCartRepository(db)

        // Seed tenants and users
        db.tenantCoreDao().insertTenant(
            TenantEntity(
                id = tenantA.value,
                tenantCode = "TKA001",
                storeName = "Toko A",
                ownerName = "Owner A",
                whatsapp = "081200000001",
                status = TenantStatus.ACTIVE,
                registeredAt = nowMs,
                createdAt = nowMs,
                updatedAt = nowMs
            )
        )
        db.tenantCoreDao().insertTenant(
            TenantEntity(
                id = tenantB.value,
                tenantCode = "TKB002",
                storeName = "Toko B",
                ownerName = "Owner B",
                whatsapp = "081200000002",
                status = TenantStatus.ACTIVE,
                registeredAt = nowMs,
                createdAt = nowMs,
                updatedAt = nowMs
            )
        )
        db.tenantCoreDao().insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, nowMs, nowMs))
        db.tenantCoreDao().insertUser(AppUserEntity(cashierA.value, tenantA.value, "Cashier A", UserRole.CASHIER, 1, nowMs, nowMs))
        db.tenantCoreDao().insertUser(AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, nowMs, nowMs))
    }

    @After
    fun tearDown() {
        db.close()
        keyStoreFile.delete()
    }

    private suspend fun setLicense(
        tenant: TenantId,
        plan: PlanCode,
        status: SubscriptionStatus,
        demoStart: Long? = null,
        demoEnd: Long? = null,
        paidStart: Long? = null,
        paidEnd: Long? = null,
        graceEnd: Long? = null,
        recovery: Boolean = false
    ) {
        val dao = db.onboardingLicenseDao()
        val existing = dao.getLicenseStateByTenant(tenant.value)
        val entity = LicenseStateEntity(
            id = existing?.id ?: "lic-${tenant.value}",
            tenantId = tenant.value,
            planCode = plan,
            subscriptionStatus = status,
            demoStartedAt = demoStart,
            demoExpiresAt = demoEnd,
            paidPeriodStartedAt = paidStart,
            paidPeriodExpiresAt = paidEnd,
            graceExpiresAt = graceEnd,
            recoveryMode = if (recovery) 1 else 0,
            lastVerifiedAt = nowMs,
            lastTrustedTime = nowMs,
            lastSequence = 1L,
            lastPayload = null,
            lastSignature = null,
            clockAnomaly = 0,
            updatedAt = nowMs
        )
        if (existing == null) dao.insertLicenseState(entity) else dao.updateLicenseState(entity)
    }

    private fun provisionDebugKey(tenant: TenantId) {
        keyStore.saveKey(
            CentralCatalogKeyMaterial(
                tenantId = tenant,
                catalogVersion = DebugCentralCatalogKeyMaterial.CATALOG_VERSION,
                assetSha256 = DebugCentralCatalogKeyMaterial.CIPHERTEXT_SHA256,
                keyBytes = Base64.getDecoder().decode(DebugCentralCatalogKeyMaterial.DEBUG_ONLY_CONTENT_KEY_B64)
            )
        )
    }

    @Test
    fun entitlementMatrix_demoActivePremiumActiveBiasaExpiredGraceRecoveryAndRenewal() = runBlocking {
        val session = makeSession(tenantA, ownerA, UserRole.OWNER, deviceA)
        val evalUc = EvaluateCentralCatalogAccessUseCase(catalogRepo, licenseRepo, clock)
        val searchUc = SearchEmbeddedCentralCatalogUseCase(catalogRepo, selectionRepo, licenseRepo, clock)
        val toggleUc = SetTenantCentralCatalogSelectionUseCase(catalogRepo, selectionRepo, licenseRepo, clock)
        val day = 86_400_000L

        provisionDebugKey(tenantA)

        // 1. DEMO active -> unlocked
        setLicense(tenantA, PlanCode.PREMIUM, SubscriptionStatus.DEMO, demoStart = nowMs, demoEnd = nowMs + 14 * day)
        assertTrue(evalUc.execute(session) is CentralCatalogAccessState.Unlocked)
        val page1 = (searchUc.execute(session, CentralCatalogFilter(pageSize = 10)) as DomainResult.Success).data
        assertEquals(4577, page1.totalCatalogRecords)
        val target = page1.items.first()
        assertTrue(toggleUc.execute(session, target.uuidInternal, true) is DomainResult.Success)

        // 2. DEMO expired -> locked, selection preserved
        nowMs += 15 * day
        assertTrue(evalUc.execute(session) is CentralCatalogAccessState.LockedNoEntitlement)
        assertEquals(ErrorCode.LICENSE_EXPIRED, (searchUc.execute(session, CentralCatalogFilter()) as DomainResult.Failure).code)
        assertEquals(setOf(target.uuidInternal), selectionRepo.getSelectedUuids(tenantA))

        // 3. BIASA active -> denied (PREMIUM_REQUIRED)
        setLicense(tenantA, PlanCode.BIASA, SubscriptionStatus.ACTIVE, paidStart = nowMs, paidEnd = nowMs + 30 * day)
        assertEquals(ErrorCode.PREMIUM_REQUIRED, (searchUc.execute(session, CentralCatalogFilter()) as DomainResult.Failure).code)

        // 4. PREMIUM active -> unlocked & previous selection restored
        setLicense(tenantA, PlanCode.PREMIUM, SubscriptionStatus.ACTIVE, paidStart = nowMs, paidEnd = nowMs + 30 * day)
        assertTrue(evalUc.execute(session) is CentralCatalogAccessState.Unlocked)
        assertEquals(setOf(target.uuidInternal), selectionRepo.getSelectedUuids(tenantA))

        // 5. GRACE_PERIOD -> locked, selection preserved
        setLicense(tenantA, PlanCode.PREMIUM, SubscriptionStatus.GRACE_PERIOD, paidStart = nowMs - 40 * day, paidEnd = nowMs - 10 * day, graceEnd = nowMs + 20 * day)
        assertTrue(evalUc.execute(session) is CentralCatalogAccessState.LockedNoEntitlement)
        assertEquals(setOf(target.uuidInternal), selectionRepo.getSelectedUuids(tenantA))

        // 6. RECOVERY_MODE -> locked, selection preserved
        setLicense(tenantA, PlanCode.PREMIUM, SubscriptionStatus.RECOVERY_MODE, paidStart = nowMs - 90 * day, paidEnd = nowMs - 60 * day, graceEnd = nowMs - 30 * day, recovery = true)
        assertTrue(evalUc.execute(session) is CentralCatalogAccessState.LockedNoEntitlement)
        assertEquals(setOf(target.uuidInternal), selectionRepo.getSelectedUuids(tenantA))

        // 7. Offline restart with fresh repo instance -> still unlocks using persisted wrapped key
        setLicense(tenantA, PlanCode.PREMIUM, SubscriptionStatus.ACTIVE, paidStart = nowMs, paidEnd = nowMs + 30 * day)
        val freshRepo = AssetCentralCatalogRepository(assetSource, keyStore, CentralCatalogAssetCrypto())
        val freshEval = EvaluateCentralCatalogAccessUseCase(freshRepo, licenseRepo, clock)
        assertTrue(freshEval.execute(session) is CentralCatalogAccessState.Unlocked)
    }

    @Test
    fun tenantIsolation_idempotency_nonDestructiveDeselect_andOwnerOnlyRbac() = runBlocking {
        val day = 86_400_000L
        setLicense(tenantA, PlanCode.PREMIUM, SubscriptionStatus.ACTIVE, paidStart = nowMs, paidEnd = nowMs + 30 * day)
        setLicense(tenantB, PlanCode.PREMIUM, SubscriptionStatus.ACTIVE, paidStart = nowMs, paidEnd = nowMs + 30 * day)
        provisionDebugKey(tenantA)
        provisionDebugKey(tenantB)

        val ownerASess = makeSession(tenantA, ownerA, UserRole.OWNER, deviceA)
        val cashierASess = makeSession(tenantA, cashierA, UserRole.CASHIER, deviceA)
        val ownerBSess = makeSession(tenantB, ownerB, UserRole.OWNER, deviceB)

        val searchUc = SearchEmbeddedCentralCatalogUseCase(catalogRepo, selectionRepo, licenseRepo, clock)
        val toggleUc = SetTenantCentralCatalogSelectionUseCase(catalogRepo, selectionRepo, licenseRepo, clock)
        val unpricedUc = ListUnpricedCentralCatalogItemsUseCase(selectionRepo, licenseRepo, clock)
        val bulkPriceUc = SetCentralCatalogPricesBulkUseCase(selectionRepo, licenseRepo, clock)

        // CASHIER rejected at domain layer
        assertEquals(ErrorCode.PERMISSION_DENIED, (searchUc.execute(cashierASess, CentralCatalogFilter()) as DomainResult.Failure).code)

        val page = (searchUc.execute(ownerASess, CentralCatalogFilter(pageSize = 10)) as DomainResult.Success).data
        val item1 = page.items[0]
        val item2 = page.items[1]

        // Activate 2 items in Tenant A -> only 2 rows in product_catalog (NOT 3,000!)
        val t1 = (toggleUc.execute(ownerASess, item1.uuidInternal, true) as DomainResult.Success).data
        val t2 = (toggleUc.execute(ownerASess, item2.uuidInternal, true) as DomainResult.Success).data
        assertTrue(t1.createdNewLocalLink)
        assertFalse(t1.hasConfiguredSellPrice)
        assertEquals(2, db.t05CatalogRecipeDao().searchDistinctProducts(tenantA.value, 1, 0, listOf("__NONE__"), "", 100, 0).size)

        // Tenant B sees ZERO selections from Tenant A
        assertTrue(selectionRepo.getSelectedUuids(tenantB).isEmpty())
        assertTrue((unpricedUc.execute(ownerBSess) as DomainResult.Success).data.isEmpty())

        // Both appear in Harga Belum Diatur for Tenant A
        val unpricedBefore = (unpricedUc.execute(ownerASess) as DomainResult.Success).data
        assertEquals(2, unpricedBefore.size)

        // Bulk price assignment sets integer Rupiah sellPrice
        val bulkRes = bulkPriceUc.execute(
            ownerASess,
            mapOf(t1.productId to Rupiah(2500L), t2.productId to Rupiah(3000L))
        )
        assertEquals(2, (bulkRes as DomainResult.Success).data)
        assertTrue((unpricedUc.execute(ownerASess) as DomainResult.Success).data.isEmpty())

        // Deselect item1 -> keeps pricing & product row intact, marks is_selected = 0 & is_active = 0
        assertTrue(toggleUc.execute(ownerASess, item1.uuidInternal, false) is DomainResult.Success)
        assertEquals(0, db.t05CatalogRecipeDao().getProductById(tenantA.value, t1.productId.value)!!.isActive)
        assertEquals(2500L, db.t05CatalogRecipeDao().getActivePricingByProduct(tenantA.value, t1.productId.value)!!.sellPrice)

        // Reactivate item1 -> reuses EXACT same productId (idempotent!)
        val reactivated = (toggleUc.execute(ownerASess, item1.uuidInternal, true) as DomainResult.Success).data
        assertEquals(t1.productId, reactivated.productId)
        assertFalse(reactivated.createdNewLocalLink)
        assertTrue(reactivated.hasConfiguredSellPrice)
    }

    @Test
    fun cartGuard_blocksUnpricedUnselectedAndLockedCentralItems_whileKeepingLocalItemsWorking() = runBlocking {
        val day = 86_400_000L
        setLicense(tenantA, PlanCode.PREMIUM, SubscriptionStatus.ACTIVE, paidStart = nowMs, paidEnd = nowMs + 30 * day)
        provisionDebugKey(tenantA)

        val ownerASess = makeSession(tenantA, ownerA, UserRole.OWNER, deviceA)
        val searchUc = SearchEmbeddedCentralCatalogUseCase(catalogRepo, selectionRepo, licenseRepo, clock)
        val toggleUc = SetTenantCentralCatalogSelectionUseCase(catalogRepo, selectionRepo, licenseRepo, clock)
        val bulkPriceUc = SetCentralCatalogPricesBulkUseCase(selectionRepo, licenseRepo, clock)

        // Create a local catalog item with NO central link
        db.t05CatalogRecipeDao().insertProduct(
            ProductCatalogEntity("local-prod-1", tenantA.value, "FRAGRANCE", "Parfum Lokal", "Lokal", 1, nowMs, nowMs)
        )
        db.t05CatalogRecipeDao().insertFragranceProfile(
            LocalFragranceProfileEntity("local-prof-1", tenantA.value, "local-prod-1", null, null, null, null, "unisex", "Fresh", null, null, null, null, null, null, 1)
        )

        val page = (searchUc.execute(ownerASess, CentralCatalogFilter(pageSize = 10)) as DomainResult.Success).data
        val central = page.items.first()
        val toggled = (toggleUc.execute(ownerASess, central.uuidInternal, true) as DomainResult.Success).data

        val cart = (cartRepo.getOrCreateActiveCart(tenantA, cashierA, nowMs, "cart-1") as DomainResult.Success).data

        // 1. Unpriced central item blocked with PRICE_NOT_CONFIGURED
        val addUnpriced = cartRepo.addCartLine(
            tenantA,
            AddCartLineInput(
                cartId = cart.id,
                productId = toggled.productId,
                inventoryItemId = toggled.inventoryItemId,
                itemType = SaleItemType.PURE_SEED,
                quantity = 10,
                unitPriceSnapshot = Rupiah(1000L)
            ),
            nowMs,
            "line-1"
        )
        assertEquals(ErrorCode.PRICE_NOT_CONFIGURED, (addUnpriced as DomainResult.Failure).code)

        // 2. Price configured -> allowed in cart & visible in catalog options
        bulkPriceUc.execute(ownerASess, mapOf(toggled.productId to Rupiah(2000L)))
        val addPriced = cartRepo.addCartLine(
            tenantA,
            AddCartLineInput(
                cartId = cart.id,
                productId = toggled.productId,
                inventoryItemId = toggled.inventoryItemId,
                itemType = SaleItemType.PURE_SEED,
                quantity = 10,
                unitPriceSnapshot = Rupiah(2000L)
            ),
            nowMs,
            "line-2"
        )
        assertTrue(addPriced is DomainResult.Success)

        // 3. Downgrade to BIASA -> central item blocked with PREMIUM_REQUIRED, local item STILL allowed!
        setLicense(tenantA, PlanCode.BIASA, SubscriptionStatus.ACTIVE, paidStart = nowMs, paidEnd = nowMs + 30 * day)
        val addLocked = cartRepo.addCartLine(
            tenantA,
            AddCartLineInput(
                cartId = cart.id,
                productId = toggled.productId,
                inventoryItemId = toggled.inventoryItemId,
                itemType = SaleItemType.PURE_SEED,
                quantity = 5,
                unitPriceSnapshot = Rupiah(2000L)
            ),
            nowMs,
            "line-3"
        )
        assertEquals(ErrorCode.PREMIUM_REQUIRED, (addLocked as DomainResult.Failure).code)

        val addLocal = cartRepo.addCartLine(
            tenantA,
            AddCartLineInput(
                cartId = cart.id,
                productId = ProductId("local-prod-1"),
                inventoryItemId = null,
                itemType = SaleItemType.PURE_SEED,
                quantity = 5,
                unitPriceSnapshot = Rupiah(1500L)
            ),
            nowMs,
            "line-local"
        )
        assertTrue(addLocal is DomainResult.Success)
    }

    @Test
    fun debugQrSimulator_provisionsKeyOnlyForDemoAndPremium_neverBiasaOrTampered() = runBlocking {
        val bridge = PlatformQrLicenseEnvironment.bridge
        assertTrue(bridge.isDebugSimulationAvailable)

        val fpProvider = object : DeviceFingerprintProvider {
            override fun currentDeviceId(): DeviceId = deviceA
            override fun currentDeviceFingerprint(): String = "fp-device-a"
        }
        val createReqUc = CreateQrLicenseRequestUseCase("pos-parfum-refill", licenseRepo, fpProvider, clock)
        var provisionedCount = 0
        val verifyUc = VerifyAndApplyQrResponseUseCase(
            expectedProductId = "pos-parfum-refill",
            publicKeyRegistry = TrustedPublicKeyRegistry(bridge.trustedPublicKeysForBuild()),
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = licenseRepo,
            clockProvider = clock,
            onVerifiedCatalogKeyMaterial = { tid, hasEnt, ver, sha, keyB64 ->
                provisionedCount++
                if (!hasEnt) {
                    keyStore.clearKey(tid)
                    DomainResult.Success(Unit)
                } else if (!ver.isNullOrBlank() && !sha.isNullOrBlank() && !keyB64.isNullOrBlank()) {
                    keyStore.saveKey(
                        CentralCatalogKeyMaterial(tid, ver, sha, Base64.getDecoder().decode(keyB64))
                    )
                } else {
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Material kunci katalog simulasi tidak lengkap.",
                        retryable = false
                    )
                }
            },
            allowLegacyPlaintextCatalogKey = true
        )

        // 1. DEMO_14_DAYS provisions key
        val req1 = (createReqUc.execute(tenantA, QrRequestType.ACTIVATE_TRIAL) as DomainResult.Success).data
        val pending1 = com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest.fromRequest(req1)
        val wire1 = bridge.simulateSignedResponseWire(pending1, 0L, SimulatedQrLicenseOption.DEMO_14_DAYS, nowMs)!!
        assertTrue(verifyUc.executeWire(wire1, pending1, ownerA) is DomainResult.Success)
        assertNotNull((keyStore.loadKey(tenantA) as DomainResult.Success).data)

        // 2. BIASA_30_DAYS clears key (never grants catalog key)
        val req2 = (createReqUc.execute(tenantA, QrRequestType.RENEW_LICENSE) as DomainResult.Success).data
        val pending2 = com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest.fromRequest(req2)
        val wire2 = bridge.simulateSignedResponseWire(pending2, 1L, SimulatedQrLicenseOption.BIASA_30_DAYS, nowMs)!!
        assertTrue(verifyUc.executeWire(wire2, pending2, ownerA) is DomainResult.Success)
        assertNull((keyStore.loadKey(tenantA) as DomainResult.Success).data)

        // 3. Tampered PREMIUM wire fails BEFORE provisioning key
        val req3 = (createReqUc.execute(tenantA, QrRequestType.RENEW_LICENSE) as DomainResult.Success).data
        val pending3 = com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest.fromRequest(req3)
        val wire3 = bridge.simulateSignedResponseWire(pending3, 2L, SimulatedQrLicenseOption.PREMIUM_30_DAYS, nowMs)!!
        val beforeTamper = provisionedCount
        val tamperedWire = wire3.dropLast(2) + if (wire3.endsWith("AA")) "BB" else "AA"
        assertTrue(verifyUc.executeWire(tamperedWire, pending3, ownerA) is DomainResult.Failure)
        assertEquals(beforeTamper, provisionedCount)
        assertNull((keyStore.loadKey(tenantA) as DomainResult.Success).data)

        // 4. Valid PREMIUM_30_DAYS succeeds and unlocks catalog
        assertTrue(verifyUc.executeWire(wire3, pending3, ownerA) is DomainResult.Success)
        assertNotNull((keyStore.loadKey(tenantA) as DomainResult.Success).data)
    }
}
