package com.sumberbarokah.posparfumrefill.data.repository

import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.LicensePolicyEvaluator
import com.sumberbarokah.posparfumrefill.domain.license.LicenseStateRecord
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode

/**
 * Penjaga operasional T15 untuk item yang tertaut ke katalog pusat (`central_catalog_item_id IS NOT NULL`).
 * Item katalog lokal (`central_catalog_item_id IS NULL`) sama sekali tidak terpengaruh.
 */
internal object CentralCatalogOperationalGuard {

    suspend fun hasLiveCentralCatalogEntitlement(
        database: PosParfumDatabase,
        tenantId: String,
        nowEpochMillis: Long
    ): Boolean {
        val dbLicense = database.onboardingLicenseDao().getLicenseStateByTenant(tenantId)
            ?: return false
        val record = LicenseStateRecord(
            id = dbLicense.id,
            tenantId = TenantId(dbLicense.tenantId),
            planCode = dbLicense.planCode,
            subscriptionStatus = dbLicense.subscriptionStatus,
            demoStartedAtEpochMillis = dbLicense.demoStartedAt,
            demoExpiresAtEpochMillis = dbLicense.demoExpiresAt,
            paidPeriodStartedAtEpochMillis = dbLicense.paidPeriodStartedAt,
            paidPeriodExpiresAtEpochMillis = dbLicense.paidPeriodExpiresAt,
            graceExpiresAtEpochMillis = dbLicense.graceExpiresAt,
            recoveryMode = dbLicense.recoveryMode == 1,
            lastVerifiedAtEpochMillis = dbLicense.lastVerifiedAt,
            lastTrustedTimeEpochMillis = dbLicense.lastTrustedTime,
            lastSequence = dbLicense.lastSequence,
            lastPayload = dbLicense.lastPayload?.copyOf(),
            lastSignature = dbLicense.lastSignature?.copyOf(),
            clockAnomaly = dbLicense.clockAnomaly == 1,
            updatedAtEpochMillis = dbLicense.updatedAt
        )
        val evaluation = LicensePolicyEvaluator.evaluate(state = record, nowEpochMillis = nowEpochMillis)
        return LicenseEntitlement.CENTRAL_CATALOG in evaluation.entitlements
    }

    /**
     * Validasi ketat sebelum item katalog pusat ditambahkan ke keranjang atau di-checkout.
     */
    suspend fun validateIfCentralCatalogProduct(
        database: PosParfumDatabase,
        tenantId: String,
        productId: String,
        productName: String,
        nowEpochMillis: Long
    ): DomainResult.Failure? {
        val profile = database.t05CatalogRecipeDao().getFragranceProfile(tenantId, productId)
        val centralUuid = profile?.centralCatalogItemId ?: return null

        val hasEntitlement = hasLiveCentralCatalogEntitlement(database, tenantId, nowEpochMillis)
        if (!hasEntitlement) {
            return DomainResult.Failure(
                code = ErrorCode.PREMIUM_REQUIRED,
                safeMessage = "Parfum katalog pusat \"$productName\" terkunci karena hak akses Premium/Demo tidak aktif.",
                retryable = false
            )
        }

        val selection = database.tenantCentralCatalogSelectionDao()
            .getByTenantAndUuid(tenantId, centralUuid)
        if (selection == null || selection.isSelected != 1) {
            return DomainResult.Failure(
                code = ErrorCode.ITEM_INACTIVE,
                safeMessage = "Parfum katalog pusat \"$productName\" sedang tidak aktif pada toko ini.",
                retryable = false
            )
        }

        val invItem = database.t05CatalogRecipeDao().getInventoryItemByProductId(tenantId, productId)
        val activePricing = database.t05CatalogRecipeDao().getActivePricingByProduct(tenantId, productId)
            ?: invItem?.let { database.t05CatalogRecipeDao().getActivePricingByInventoryItem(tenantId, it.id) }
        if (activePricing == null || activePricing.sellPrice <= 0L) {
            return DomainResult.Failure(
                code = ErrorCode.PRICE_NOT_CONFIGURED,
                safeMessage = "Harga jual untuk \"$productName\" belum diatur. Atur harga terlebih dahulu.",
                retryable = false
            )
        }

        return null
    }
}
