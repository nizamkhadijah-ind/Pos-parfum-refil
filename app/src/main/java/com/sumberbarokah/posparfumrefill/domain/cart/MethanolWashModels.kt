package com.sumberbarokah.posparfumrefill.domain.cart

import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.pricing.ServicePricingRecord

const val CUSTOMER_LABEL_FREE_METHANOL_WASH = "Cuci botol gratis"

/**
 * Input kalkulasi kebutuhan metanol per cart line.
 * Sengaja tidak menerima containerCapacityMl, actualFillMl, ataupun mlPerBottle dari UI
 * agar perhitungan tidak pernah bergantung pada ukuran wadah atau nilai UI yang tidak terpercaya.
 */
data class MethanolWashCartLineInput(
    val cartLineId: String,
    val itemType: SaleItemType,
    val quantity: Int,
    val methanolWashEnabled: Boolean
)

/**
 * Snapshot konfigurasi layanan cuci botol metanol yang dibaca dari repositori.
 */
data class MethanolWashConfigSnapshot(
    val serviceCode: String = ServicePricingRecord.CODE_METHANOL_WASH,
    val serviceName: String = ServicePricingRecord.DEFAULT_METHANOL_WASH_NAME,
    val mlPerBottle: Int,
    val isActive: Boolean
) {
    companion object {
        fun fromServicePricing(record: ServicePricingRecord?): MethanolWashConfigSnapshot? {
            record ?: return null
            return MethanolWashConfigSnapshot(
                serviceCode = record.serviceCode,
                serviceName = record.serviceName,
                mlPerBottle = record.methanolMlPerBottle.value,
                isActive = record.isActive
            )
        }
    }
}

/**
 * Snapshot internal kebutuhan metanol per baris keranjang.
 * Biaya pelanggan selalu Rupiah.ZERO.
 */
data class MethanolWashLineSnapshot(
    val cartLineId: String,
    val itemType: SaleItemType,
    val quantity: Int,
    val methanolWashEnabled: Boolean,
    val bottleCount: Int,
    val mlPerBottleSnapshot: Int,
    val requiredMethanolMl: Milliliter,
    val serviceCode: String,
    val serviceNameSnapshot: String,
    val customerCharge: Rupiah = Rupiah.ZERO,
    val customerDisplayLabel: String?
)

/**
 * Representasi aman untuk UI pelanggan dan ringkasan pembayaran.
 * Secara struktural tidak memuat volume metanol, harga modal, ataupun HPP.
 */
data class MethanolWashCustomerLineDisplay(
    val cartLineId: String,
    val isWashSelected: Boolean,
    val displayLabel: String?,
    val additionalCharge: Rupiah = Rupiah.ZERO
)

/**
 * Kontrak internal yang siap dikonsumsi T09 saat checkout atomik
 * untuk validasi ulang stok metanol, alokasi FIFO/ledger, perhitungan HPP,
 * dan pencatatan sale_line_service.
 */
data class MethanolWashT09Requirement(
    val cartLineId: String,
    val serviceCode: String,
    val serviceNameSnapshot: String,
    val bottleCount: Int,
    val mlPerBottleSnapshot: Int,
    val totalRequiredMl: Milliliter,
    val servicePricePerBottle: Rupiah = Rupiah.ZERO,
    val totalCustomerCharge: Rupiah = Rupiah.ZERO
)

/**
 * Snapshot immutable kebutuhan cuci botol metanol untuk seluruh cart.
 * Konsisten sampai checkout T09 dan tidak mengurangi stok pada T07.
 */
data class CartMethanolWashSnapshot(
    val tenantId: TenantId,
    val cartId: String,
    val capturedAtEpochMillis: Long,
    val serviceCode: String,
    val serviceNameSnapshot: String,
    val mlPerBottleSnapshot: Int,
    val lineSnapshots: List<MethanolWashLineSnapshot>,
    val totalSelectedBottles: Int,
    val totalRequiredMethanolMl: Milliliter,
    val totalCustomerCharge: Rupiah = Rupiah.ZERO
) {
    val hasAnyWashSelected: Boolean
        get() = totalSelectedBottles > 0

    fun toCustomerDisplayLines(): List<MethanolWashCustomerLineDisplay> =
        lineSnapshots.map { line ->
            MethanolWashCustomerLineDisplay(
                cartLineId = line.cartLineId,
                isWashSelected = line.methanolWashEnabled,
                displayLabel = if (line.methanolWashEnabled) CUSTOMER_LABEL_FREE_METHANOL_WASH else null,
                additionalCharge = Rupiah.ZERO
            )
        }

    fun toT09CheckoutRequirements(): List<MethanolWashT09Requirement> =
        lineSnapshots
            .filter { it.methanolWashEnabled }
            .map { line ->
                MethanolWashT09Requirement(
                    cartLineId = line.cartLineId,
                    serviceCode = line.serviceCode,
                    serviceNameSnapshot = line.serviceNameSnapshot,
                    bottleCount = line.bottleCount,
                    mlPerBottleSnapshot = line.mlPerBottleSnapshot,
                    totalRequiredMl = line.requiredMethanolMl,
                    servicePricePerBottle = Rupiah.ZERO,
                    totalCustomerCharge = Rupiah.ZERO
                )
            }
}
