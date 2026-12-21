package com.sumberbarokah.posparfumrefill.domain.cart

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.catalog.T05AccessPolicy
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Use case T07 baca-saja untuk menghitung dan membekukan snapshot kebutuhan metanol per cart.
 *
 * Sumber konfigurasi resmi:
 * - Tabel `methanol_wash_config` melalui [MethanolWashConfigRepository].
 * - Tidak menggunakan `PricingRepository` atau `ServicePricingRecord`.
 *
 * Batasan T07:
 * - Tidak mengurangi stok.
 * - Tidak membuat reservasi stok.
 * - Tidak menulis inventory_ledger atau stock_batch_allocation.
 */
class CalculateCartMethanolWashSnapshotUseCase(
    private val methanolWashConfigRepository: MethanolWashConfigRepository,
    private val clockProvider: ClockProvider
) {
    /**
     * Menghitung snapshot baru berdasarkan konfigurasi `methanol_wash_config` tenant aktif saat ini.
     */
    suspend fun execute(
        session: SessionContext,
        cartId: String,
        lines: List<MethanolWashCartLineInput>
    ): DomainResult<CartMethanolWashSnapshot> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        val activeConfig = MethanolWashConfigSnapshot.fromConfigRecord(
            methanolWashConfigRepository.getConfig(session.tenantId)
        )

        return MethanolWashCalculator.calculateCartSnapshot(
            tenantId = session.tenantId,
            cartId = cartId,
            lines = lines,
            config = activeConfig,
            capturedAtEpochMillis = clockProvider.nowEpochMillis()
        )
    }

    /**
     * Menghitung ulang kebutuhan metanol setelah perubahan quantity atau pilihan cuci
     * pada cart yang sudah memiliki snapshot, sambil mempertahankan takaran ml/botol
     * yang sudah dibekukan pada snapshot sebelumnya apabila masih aktif (> 0).
     */
    suspend fun recalculateWithFrozenConfig(
        session: SessionContext,
        existingSnapshot: CartMethanolWashSnapshot,
        updatedLines: List<MethanolWashCartLineInput>
    ): DomainResult<CartMethanolWashSnapshot> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        if (existingSnapshot.tenantId != session.tenantId) {
            return DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Snapshot keranjang tidak sesuai dengan tenant aktif."
            )
        }

        val configForRecalc = if (existingSnapshot.mlPerBottleSnapshot > 0) {
            MethanolWashConfigSnapshot(
                serviceCode = existingSnapshot.serviceCode,
                serviceName = existingSnapshot.serviceNameSnapshot,
                mlPerBottle = existingSnapshot.mlPerBottleSnapshot,
                isActive = true
            )
        } else {
            MethanolWashConfigSnapshot.fromConfigRecord(
                methanolWashConfigRepository.getConfig(session.tenantId)
            )
        }

        return MethanolWashCalculator.calculateCartSnapshot(
            tenantId = session.tenantId,
            cartId = existingSnapshot.cartId,
            lines = updatedLines,
            config = configForRecalc,
            capturedAtEpochMillis = existingSnapshot.capturedAtEpochMillis
        )
    }
}
