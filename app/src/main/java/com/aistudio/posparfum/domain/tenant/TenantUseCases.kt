package com.aistudio.posparfum.domain.tenant

import com.aistudio.posparfum.domain.auth.ClockProvider
import com.aistudio.posparfum.domain.model.TenantId
import com.aistudio.posparfum.domain.model.TenantStatus
import com.aistudio.posparfum.domain.result.DomainResult
import com.aistudio.posparfum.domain.result.ErrorCode
import com.aistudio.posparfum.domain.result.FieldValidationCode
import com.aistudio.posparfum.domain.session.SessionContext
import java.util.Locale
import java.util.UUID

/**
 * Use case pembuatan tenant baru dengan tenant_id UUID yang unik dan immutable,
 * serta relasi store_profile 1:1 dalam satu transaksi atomik.
 */
class RegisterTenantUseCase(
    private val tenantRepository: TenantRepository,
    private val deviceFingerprintProvider: DeviceFingerprintProvider,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(input: RegisterTenantInput): DomainResult<TenantOnboardingResult> {
        val fieldErrors = linkedMapOf<String, FieldValidationCode>()
        val storeName = input.storeName.trim()
        val ownerName = input.ownerName.trim()
        val whatsapp = input.whatsapp.trim()

        if (storeName.isEmpty()) {
            fieldErrors["store_name"] = FieldValidationCode.REQUIRED
        }
        if (ownerName.isEmpty()) {
            fieldErrors["owner_name"] = FieldValidationCode.REQUIRED
        }
        if (whatsapp.isEmpty()) {
            fieldErrors["whatsapp"] = FieldValidationCode.REQUIRED
        } else if (!WHATSAPP_REGEX.matches(whatsapp)) {
            fieldErrors["whatsapp"] = FieldValidationCode.OUT_OF_RANGE
        }

        if (fieldErrors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Lengkapi data pendaftaran toko dengan benar.",
                fieldErrors = fieldErrors,
                retryable = false
            )
        }

        val now = clockProvider.nowEpochMillis()
        val generatedTenantId = TenantId(idGenerator())
        val tenantCode = input.tenantCode?.trim()?.uppercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }
            ?: generateTenantCode(generatedTenantId.value)

        val existingByCode = tenantRepository.getTenantByCode(tenantCode)
        if (existingByCode != null) {
            return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Kode toko sudah terdaftar. Gunakan identitas toko lain.",
                retryable = false
            )
        }

        val tenant = TenantProfile(
            id = generatedTenantId,
            tenantCode = tenantCode,
            storeName = storeName,
            ownerName = ownerName,
            whatsapp = whatsapp,
            status = TenantStatus.ACTIVE,
            registeredAtEpochMillis = now,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now
        )

        val storeProfile = StoreProfile(
            id = idGenerator(),
            tenantId = generatedTenantId,
            storeAddress = input.storeAddress?.trim()?.takeIf { it.isNotEmpty() },
            storePhone = input.storePhone?.trim()?.takeIf { it.isNotEmpty() },
            storeWhatsapp = input.storeWhatsapp?.trim()?.takeIf { it.isNotEmpty() } ?: whatsapp,
            receiptStoreName = input.receiptStoreName?.trim()?.takeIf { it.isNotEmpty() } ?: storeName,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now
        )

        val initialBinding = if (input.bindCurrentDevice) {
            val authRef = input.deviceAuthorizationReference?.trim().orEmpty()
            if (authRef.isEmpty()) {
                return DomainResult.Failure(
                    code = ErrorCode.FIELD_REQUIRED,
                    safeMessage = "Referensi otorisasi perangkat wajib tersedia untuk mengikat perangkat.",
                    fieldErrors = mapOf("device_authorization_reference" to FieldValidationCode.REQUIRED),
                    retryable = false
                )
            }
            DeviceBindingRecord(
                id = idGenerator(),
                tenantId = generatedTenantId,
                deviceFingerprint = deviceFingerprintProvider.currentDeviceFingerprint(),
                status = DeviceBindingStatus.ACTIVE,
                boundAtEpochMillis = now,
                revokedAtEpochMillis = null,
                authorizationReference = authRef,
                createdAtEpochMillis = now
            )
        } else {
            null
        }

        return tenantRepository.createTenantOnboardingAtomic(
            tenant = tenant,
            storeProfile = storeProfile,
            initialDeviceBinding = initialBinding,
            actorUserId = null
        )
    }

    private fun generateTenantCode(uuidString: String): String {
        val compact = uuidString.replace("-", "").uppercase(Locale.ROOT)
        return "ZRP-${compact.take(8)}"
    }

    companion object {
        private val WHATSAPP_REGEX = Regex("^\\+?\\d{8,16}$")
    }
}

/**
 * Use case pembaruan profil toko (1:1 dengan tenant).
 * Hanya OWNER dengan permission MANAGE_STORE_PROFILE pada tenant yang cocok.
 * tenant_id tidak pernah diubah.
 */
class UpdateStoreProfileUseCase(
    private val tenantRepository: TenantRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(
        session: SessionContext,
        input: UpdateStoreProfileInput
    ): DomainResult<StoreProfile> {
        val tenantCheck = session.requireTenant(input.tenantId)
        if (tenantCheck is DomainResult.Failure) return tenantCheck

        val permissionCheck = session.requirePermission("MANAGE_STORE_PROFILE")
        if (permissionCheck is DomainResult.Failure) return permissionCheck

        val existing = tenantRepository.getStoreProfileByTenant(input.tenantId)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Profil toko belum ditemukan untuk tenant aktif.",
                retryable = false
            )

        val updated = existing.copy(
            storeAddress = input.storeAddress?.trim()?.takeIf { it.isNotEmpty() },
            storePhone = input.storePhone?.trim()?.takeIf { it.isNotEmpty() },
            storeWhatsapp = input.storeWhatsapp?.trim()?.takeIf { it.isNotEmpty() },
            receiptStoreName = input.receiptStoreName?.trim()?.takeIf { it.isNotEmpty() },
            updatedAtEpochMillis = clockProvider.nowEpochMillis()
        )

        return tenantRepository.updateStoreProfileAtomic(
            profile = updated,
            actorUserId = session.userId,
            reason = "UPDATE_STORE_PROFILE"
        )
    }
}

/**
 * Memastikan perangkat yang menjalankan aplikasi adalah satu-satunya perangkat ACTIVE yang sah
 * bagi tenant. Restore database ke perangkat berbeda akan menghasilkan mismatch fingerprint
 * sehingga perangkat baru TIDAK otomatis diaktifkan.
 */
class ValidateDeviceBindingUseCase(
    private val tenantRepository: TenantRepository,
    private val deviceFingerprintProvider: DeviceFingerprintProvider
) {
    suspend fun execute(tenantId: TenantId): DomainResult<DeviceBindingRecord> {
        val allBindings = tenantRepository.getDeviceBindings(tenantId)
        val activeBindings = allBindings.filter { it.status == DeviceBindingStatus.ACTIVE }

        if (activeBindings.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.QR_BINDING_MISMATCH,
                safeMessage = "Perangkat ini belum diaktifkan untuk toko ini. Diperlukan otorisasi QR dari administrator.",
                retryable = false
            )
        }

        if (activeBindings.size > 1) {
            return DomainResult.Failure(
                code = ErrorCode.QR_BINDING_MISMATCH,
                safeMessage = "Ditemukan lebih dari satu binding perangkat aktif. Diperlukan verifikasi ulang lisensi QR.",
                retryable = false
            )
        }

        val active = activeBindings.single()
        val currentFingerprint = deviceFingerprintProvider.currentDeviceFingerprint()
        if (active.deviceFingerprint != currentFingerprint) {
            return DomainResult.Failure(
                code = ErrorCode.QR_BINDING_MISMATCH,
                safeMessage = "Data berasal dari perangkat lain. Perangkat ini tidak diaktifkan otomatis; lakukan transfer atau aktivasi ulang melalui QR.",
                retryable = false
            )
        }

        return DomainResult.Success(active)
    }
}
