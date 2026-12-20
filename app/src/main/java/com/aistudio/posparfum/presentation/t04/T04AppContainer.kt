package com.aistudio.posparfum.presentation.t04

import android.content.Context
import com.aistudio.posparfum.data.local.database.PosParfumDatabase
import com.aistudio.posparfum.data.repository.RoomAuthRepository
import com.aistudio.posparfum.data.repository.RoomInstallationStore
import com.aistudio.posparfum.data.repository.RoomLicenseRepository
import com.aistudio.posparfum.data.repository.RoomTenantRepository
import com.aistudio.posparfum.domain.auth.SingleUseBootstrapAuthorizer
import com.aistudio.posparfum.domain.license.CreateQrLicenseRequestUseCase
import com.aistudio.posparfum.domain.license.LicenseRepository
import com.aistudio.posparfum.domain.license.TrustedPublicKeyRegistry
import com.aistudio.posparfum.domain.license.VerifyAndApplyQrResponseUseCase
import com.aistudio.posparfum.domain.result.DomainResult
import com.aistudio.posparfum.domain.tenant.DeviceFingerprintProvider
import com.aistudio.posparfum.domain.tenant.RegisterTenantUseCase
import com.aistudio.posparfum.domain.tenant.TenantRepository
import com.aistudio.posparfum.domain.tenant.UpdateStoreProfileUseCase
import com.aistudio.posparfum.domain.tenant.ValidateDeviceBindingUseCase
import com.aistudio.posparfum.platform.device.LocalInstallationFingerprintProvider
import com.aistudio.posparfum.platform.qr.EcdsaQrSignatureVerifier
import com.aistudio.posparfum.platform.security.Pbkdf2PinHasher
import com.aistudio.posparfum.platform.security.database.EncryptedDatabaseOpener
import com.aistudio.posparfum.platform.time.SystemMonotonicClockProvider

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
    val verifyAndApplyQrResponseUseCase: VerifyAndApplyQrResponseUseCase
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

    // Public key Platform Administrator belum disediakan dalam repository/build ini.
    // Dibiarkan kosong agar verifikasi QR gagal aman (fail-closed), bukan menggunakan kunci palsu.
    private val trustedPublicKeys = TrustedPublicKeyRegistry(entries = emptyList())
    private val hasTrustedPublicKey: Boolean = false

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
                )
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
