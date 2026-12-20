package com.sumberbarokah.posparfumrefill.domain.tenant

import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult

/**
 * Status pengikatan perangkat lokal sesuai docs/03-DATABASE-SCHEMA.md 3.6.
 * MVP Utama hanya mengizinkan maksimal satu perangkat ACTIVE per tenant.
 */
enum class DeviceBindingStatus {
    ACTIVE,
    REPLACED,
    REVOKED
}

/**
 * Representasi domain tabel tenant (id bersifat immutable).
 */
data class TenantProfile(
    val id: TenantId,
    val tenantCode: String,
    val storeName: String,
    val ownerName: String,
    val whatsapp: String,
    val status: TenantStatus,
    val registeredAtEpochMillis: Long,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

/**
 * Representasi domain tabel store_profile (relasi 1:1 dengan tenant).
 */
data class StoreProfile(
    val id: String,
    val tenantId: TenantId,
    val storeAddress: String?,
    val storePhone: String?,
    val storeWhatsapp: String?,
    val receiptStoreName: String?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

/**
 * Representasi domain tabel device_binding.
 */
data class DeviceBindingRecord(
    val id: String,
    val tenantId: TenantId,
    val deviceFingerprint: String,
    val status: DeviceBindingStatus,
    val boundAtEpochMillis: Long,
    val revokedAtEpochMillis: Long?,
    val authorizationReference: String,
    val createdAtEpochMillis: Long
)

/**
 * Hasil onboarding tenant baru (hanya tenant dan store_profile 1:1).
 * Aktivasi device_binding wajib melalui verifikasi QR response resmi.
 */
data class TenantOnboardingResult(
    val tenant: TenantProfile,
    val storeProfile: StoreProfile
)

/**
 * Input onboarding tenant & profil toko awal.
 * Tidak menerima flag atau teks referensi otorisasi perangkat.
 */
data class RegisterTenantInput(
    val storeName: String,
    val ownerName: String,
    val whatsapp: String,
    val storeAddress: String? = null,
    val storePhone: String? = null,
    val storeWhatsapp: String? = null,
    val receiptStoreName: String? = null,
    val tenantCode: String? = null
)

/**
 * Input pembaruan profil toko (tidak pernah boleh mengubah tenant_id).
 */
data class UpdateStoreProfileInput(
    val tenantId: TenantId,
    val storeAddress: String? = null,
    val storePhone: String? = null,
    val storeWhatsapp: String? = null,
    val receiptStoreName: String? = null
)

/**
 * Penyedia identitas perangkat lokal yang disimpan di luar cadangan DB
 * (bukan IMEI/MAC mentah) untuk mendeteksi pemindahan/restore ke perangkat berbeda.
 */
interface DeviceFingerprintProvider {
    fun currentDeviceId(): DeviceId
    fun currentDeviceFingerprint(): String
}

/**
 * Kontrak repositori domain untuk tenant, store_profile, dan pembacaan device_binding.
 * Pembuatan/pencabutan device_binding hanya boleh melalui LicenseRepository setelah QR terverifikasi.
 */
interface TenantRepository {
    suspend fun getTenantById(tenantId: TenantId): TenantProfile?
    suspend fun getTenantByCode(tenantCode: String): TenantProfile?
    suspend fun getStoreProfileByTenant(tenantId: TenantId): StoreProfile?
    suspend fun getActiveDeviceBinding(tenantId: TenantId): DeviceBindingRecord?
    suspend fun getDeviceBindings(tenantId: TenantId): List<DeviceBindingRecord>

    /**
     * Menyimpan tenant, store_profile 1:1, serta audit_log secara atomik dalam satu transaksi database.
     * Tidak mengaktifkan device_binding.
     */
    suspend fun createTenantOnboardingAtomic(
        tenant: TenantProfile,
        storeProfile: StoreProfile,
        actorUserId: UserId? = null
    ): DomainResult<TenantOnboardingResult>

    /**
     * Memperbarui store_profile tanpa pernah mengubah tenant_id.
     */
    suspend fun updateStoreProfileAtomic(
        profile: StoreProfile,
        actorUserId: UserId,
        reason: String
    ): DomainResult<StoreProfile>
}
