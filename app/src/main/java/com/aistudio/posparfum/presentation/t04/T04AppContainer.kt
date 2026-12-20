package com.aistudio.posparfum.presentation.t04

import android.content.Context
import com.aistudio.posparfum.data.local.database.PosParfumDatabase
import com.aistudio.posparfum.data.repository.RoomAuthRepository
import com.aistudio.posparfum.data.repository.RoomCatalogPricingRepository
import com.aistudio.posparfum.data.repository.RoomInstallationStore
import com.aistudio.posparfum.data.repository.RoomLicenseRepository
import com.aistudio.posparfum.data.repository.RoomRecipeUsageRepository
import com.aistudio.posparfum.data.repository.RoomTenantRepository
import com.aistudio.posparfum.domain.auth.SingleUseBootstrapAuthorizer
import com.aistudio.posparfum.domain.catalog.CreateLocalCatalogItemUseCase
import com.aistudio.posparfum.domain.catalog.DeleteCatalogItemUseCase
import com.aistudio.posparfum.domain.catalog.GetCatalogItemDetailUseCase
import com.aistudio.posparfum.domain.catalog.ListInventoryItemsUseCase
import com.aistudio.posparfum.domain.catalog.ManageProductAliasesUseCase
import com.aistudio.posparfum.domain.catalog.SearchCatalogUseCase
import com.aistudio.posparfum.domain.catalog.SetCatalogItemActiveUseCase
import com.aistudio.posparfum.domain.catalog.UpdateLocalCatalogItemUseCase
import com.aistudio.posparfum.domain.license.CreateQrLicenseRequestUseCase
import com.aistudio.posparfum.domain.license.LicenseRepository
import com.aistudio.posparfum.domain.license.TrustedPublicKeyRegistry
import com.aistudio.posparfum.domain.license.VerifyAndApplyQrResponseUseCase
import com.aistudio.posparfum.domain.pricing.GetMethanolWashServicePricingUseCase
import com.aistudio.posparfum.domain.pricing.GetSellingPriceUseCase
import com.aistudio.posparfum.domain.pricing.SetItemSellPriceUseCase
import com.aistudio.posparfum.domain.pricing.SetMethanolWashServicePricingUseCase
import com.aistudio.posparfum.domain.recipe.CalculateRefillCompositionPreviewUseCase
import com.aistudio.posparfum.domain.recipe.CreateRecipeUseCase
import com.aistudio.posparfum.domain.recipe.GetRecipesUseCase
import com.aistudio.posparfum.domain.recipe.SetRecipeActiveUseCase
import com.aistudio.posparfum.domain.recipe.UpdateRecipeUseCase
import com.aistudio.posparfum.domain.result.DomainResult
import com.aistudio.posparfum.domain.tenant.DeviceFingerprintProvider
import com.aistudio.posparfum.domain.tenant.RegisterTenantUseCase
import com.aistudio.posparfum.domain.tenant.TenantRepository
import com.aistudio.posparfum.domain.tenant.UpdateStoreProfileUseCase
import com.aistudio.posparfum.domain.tenant.ValidateDeviceBindingUseCase
import com.aistudio.posparfum.domain.usage.GetCashierUsageLimitsUseCase
import com.aistudio.posparfum.domain.usage.SetCashierUsageLimitUseCase
import com.aistudio.posparfum.platform.device.LocalInstallationFingerprintProvider
import com.aistudio.posparfum.platform.qr.EcdsaQrSignatureVerifier
import com.aistudio.posparfum.platform.qr.PlatformQrLicenseEnvironment
import com.aistudio.posparfum.platform.qr.QrLicenseDebugBridge
import com.aistudio.posparfum.platform.security.Pbkdf2PinHasher
import com.aistudio.posparfum.platform.security.database.EncryptedDatabaseOpener
import com.aistudio.posparfum.platform.time.SystemMonotonicClockProvider
import com.aistudio.posparfum.presentation.t05.T05Dependencies

/**
 * Kontrak dependensi T04 yang disuntikkan ke T04ViewModel (memudahkan pengujian Robolectric).
 */
data class T04Dependencies(
    val productId: String,
    val hasTrustedPublicKey: Boolean,
    val clockProvider: () -> Long,
    val monotonicExpectedWallTimeProvider: () -> Long?,
    val deviceFingerprintProvider: DeviceFingerprintProvider,
    val installationStore: RoomInstallationStore,
    val tenantRepository: TenantRepository,
    val licenseRepository: LicenseRepository,
    val authRepository: RoomAuthRepository,
    val bootstrapAuthorizer: SingleUseBootstrapAuthorizer,
    val registerTenantUseCase: RegisterTenantUseCase,
    val updateStoreProfileUseCase: UpdateStoreProfileUseCase,
    val validateDeviceBindingUseCase: ValidateDeviceBindingUseCase,
    val createQrLicenseRequestUseCase: CreateQrLicenseRequestUseCase,
    val verifyAndApplyQrResponseUseCase: VerifyAndApplyQrResponseUseCase,
    val qrDebugBridge: QrLicenseDebugBridge? = null
)

/**
 * Composition root sederhana tanpa framework DI tambahan (sesuai docs/02-ARCHITECTURE.md 3.2).
 *
 * CATATAN KEAMANAN:
 * - Tidak ada private signing key di aplikasi POS.
 * - `TrustedPublicKeyRegistry` sengaja kosong (fail-closed) sampai public key SPKI resmi
 *   dari Platform Administrator App disediakan pada konfigurasi rilis.
 * - Tidak menggunakan `DefaultAuthRepository` in-memory di produksi; menggunakan `RoomAuthRepository`.
 */
class T04AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val databaseOpener = EncryptedDatabaseOpener(appContext)
    private val clock = SystemMonotonicClockProvider()
    private val deviceFingerprintProvider = LocalInstallationFingerprintProvider(appContext)
    private val pinHasher = Pbkdf2PinHasher()
    private val signatureVerifier = EcdsaQrSignatureVerifier()

    // Pada RELEASE, registry tetap kosong (fail-closed) hingga public key SPKI resmi Platform Administrator tersedia.
    // Pada DEBUG, source set `src/debug` menyediakan keypair runtime sementara khusus simulator pengujian.
    private val qrBridge: QrLicenseDebugBridge = PlatformQrLicenseEnvironment.bridge
    private val trustedPublicKeys = TrustedPublicKeyRegistry(entries = qrBridge.trustedPublicKeysForBuild())
    private val hasTrustedPublicKey: Boolean = qrBridge.trustedPublicKeysForBuild().any { !it.revoked }

    @Volatile
    private var openDatabase: PosParfumDatabase? = null

    fun openDependencies(): DomainResult<T04Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val bootstrapAuthorizer = SingleUseBootstrapAuthorizer()
        val tenantRepository = RoomTenantRepository(db)
        val licenseRepository = RoomLicenseRepository(db)
        val authRepository = RoomAuthRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock,
            bootstrapAuthorizer = bootstrapAuthorizer
        )
        val installationStore = RoomInstallationStore(db)

        return DomainResult.Success(
            T04Dependencies(
                productId = DEFAULT_PRODUCT_ID,
                hasTrustedPublicKey = hasTrustedPublicKey,
                clockProvider = { clock.nowEpochMillis() },
                monotonicExpectedWallTimeProvider = { clock.expectedWallTimeFromMonotonic() },
                deviceFingerprintProvider = deviceFingerprintProvider,
                installationStore = installationStore,
                tenantRepository = tenantRepository,
                licenseRepository = licenseRepository,
                authRepository = authRepository,
                bootstrapAuthorizer = bootstrapAuthorizer,
                registerTenantUseCase = RegisterTenantUseCase(
                    tenantRepository = tenantRepository,
                    clockProvider = clock
                ),
                updateStoreProfileUseCase = UpdateStoreProfileUseCase(
                    tenantRepository = tenantRepository,
                    clockProvider = clock
                ),
                validateDeviceBindingUseCase = ValidateDeviceBindingUseCase(
                    tenantRepository = tenantRepository,
                    deviceFingerprintProvider = deviceFingerprintProvider
                ),
                createQrLicenseRequestUseCase = CreateQrLicenseRequestUseCase(
                    productId = DEFAULT_PRODUCT_ID,
                    licenseRepository = licenseRepository,
                    deviceFingerprintProvider = deviceFingerprintProvider,
                    clockProvider = clock
                ),
                verifyAndApplyQrResponseUseCase = VerifyAndApplyQrResponseUseCase(
                    expectedProductId = DEFAULT_PRODUCT_ID,
                    publicKeyRegistry = trustedPublicKeys,
                    signatureVerifier = signatureVerifier,
                    licenseRepository = licenseRepository,
                    clockProvider = clock
                ),
                qrDebugBridge = qrBridge
            )
        )
    }

    fun openT05Dependencies(): DomainResult<T05Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val catalogPricingRepo = RoomCatalogPricingRepository(db)
        val recipeUsageRepo = RoomRecipeUsageRepository(db)

        return DomainResult.Success(
            T05Dependencies(
                searchCatalogUseCase = SearchCatalogUseCase(catalogPricingRepo),
                getCatalogItemDetailUseCase = GetCatalogItemDetailUseCase(catalogPricingRepo),
                listInventoryItemsUseCase = ListInventoryItemsUseCase(catalogPricingRepo),
                createLocalCatalogItemUseCase = CreateLocalCatalogItemUseCase(catalogPricingRepo, clock),
                updateLocalCatalogItemUseCase = UpdateLocalCatalogItemUseCase(catalogPricingRepo, clock),
                setCatalogItemActiveUseCase = SetCatalogItemActiveUseCase(catalogPricingRepo, clock),
                deleteCatalogItemUseCase = DeleteCatalogItemUseCase(catalogPricingRepo, clock),
                manageProductAliasesUseCase = ManageProductAliasesUseCase(catalogPricingRepo, clock),
                setItemSellPriceUseCase = SetItemSellPriceUseCase(catalogPricingRepo, catalogPricingRepo, clock),
                getSellingPriceUseCase = GetSellingPriceUseCase(catalogPricingRepo),
                setMethanolWashServicePricingUseCase = SetMethanolWashServicePricingUseCase(catalogPricingRepo, clock),
                getMethanolWashServicePricingUseCase = GetMethanolWashServicePricingUseCase(catalogPricingRepo),
                createRecipeUseCase = CreateRecipeUseCase(catalogPricingRepo, recipeUsageRepo, clock),
                updateRecipeUseCase = UpdateRecipeUseCase(catalogPricingRepo, recipeUsageRepo, clock),
                setRecipeActiveUseCase = SetRecipeActiveUseCase(recipeUsageRepo, clock),
                getRecipesUseCase = GetRecipesUseCase(recipeUsageRepo),
                calculateRefillCompositionPreviewUseCase = CalculateRefillCompositionPreviewUseCase(
                    catalogRepository = catalogPricingRepo,
                    pricingRepository = catalogPricingRepo,
                    recipeRepository = recipeUsageRepo,
                    usageLimitRepository = recipeUsageRepo
                ),
                setCashierUsageLimitUseCase = SetCashierUsageLimitUseCase(catalogPricingRepo, recipeUsageRepo, clock),
                getCashierUsageLimitsUseCase = GetCashierUsageLimitsUseCase(recipeUsageRepo)
            )
        )
    }

    fun close() {
        openDatabase?.close()
        openDatabase = null
    }

    companion object {
        // Selaras dengan productId pada pengujian T04; wajib dikonfirmasi ulang saat integrasi Admin App.
        const val DEFAULT_PRODUCT_ID = "pos-parfum-refill"
    }
}
