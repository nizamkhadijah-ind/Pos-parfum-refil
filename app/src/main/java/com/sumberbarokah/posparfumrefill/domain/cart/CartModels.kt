package com.sumberbarokah.posparfumrefill.domain.cart

import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId

/**
 * Representasi item katalog aktif yang dapat ditambahkan ke keranjang T07.
 * Hanya membawa harga jual (tidak memuat harga modal/HPP).
 */
data class CartCatalogOption(
    val productId: ProductId,
    val inventoryItemId: InventoryItemId?,
    val productName: String,
    val brand: String?,
    val productType: ProductType,
    val unitType: UnitType,
    val sellPrice: Rupiah,
    val localDisplayName: String? = null,
    val gender: String? = null,
    val fragranceFamily: String? = null,
    val searchKeywords: String = ""
) {
    val allowedSaleItemTypes: List<SaleItemType>
        get() = when (productType) {
            ProductType.FRAGRANCE, ProductType.SEED -> listOf(SaleItemType.REFILL, SaleItemType.PURE_SEED)
            ProductType.BOTTLE -> listOf(SaleItemType.BOTTLE)
            ProductType.PERFUME_BAG -> listOf(SaleItemType.PERFUME_BAG)
            ProductType.ACCESSORY -> listOf(SaleItemType.ACCESSORY)
            ProductType.MATERIAL -> emptyList()
        }
}

/**
 * Input penambahan baris keranjang T07.
 * Sengaja tidak menerima mlPerBottle atau harga modal dari UI.
 */
data class AddCartLineInput(
    val cartId: String,
    val productId: ProductId,
    val inventoryItemId: InventoryItemId? = null,
    val itemType: SaleItemType,
    val quantity: Int,
    val unitPriceSnapshot: Rupiah,
    val recipeId: RecipeId? = null,
    val containerCapacityMl: Int? = null,
    val actualFillMl: Int? = null,
    val methanolWashEnabled: Boolean = false
)

/**
 * Baris keranjang yang tersimpan di tabel cart_line beserta snapshot cuci botol metanol beku.
 */
data class CartLineRecord(
    val id: String,
    val tenantId: TenantId,
    val cartId: String,
    val lineOrder: Int,
    val itemType: SaleItemType,
    val productId: ProductId,
    val productName: String,
    val inventoryItemId: InventoryItemId?,
    val quantity: Int,
    val unitType: UnitType,
    val unitPriceSnapshot: Rupiah,
    val subtotal: Rupiah,
    val recipeId: RecipeId?,
    val containerCapacityMl: Int?,
    val actualFillMl: Int?,
    val methanolWashEnabled: Boolean,
    val methanolWashServiceCode: String?,
    val methanolWashServiceNameSnapshot: String?,
    val methanolWashMlPerBottleSnapshot: Int,
    val methanolWashBottleCountSnapshot: Int,
    val methanolWashTotalMlSnapshot: Milliliter,
    val customerLabel: String?,
    val createdAtEpochMillis: Long
) {
    val supportsMethanolWash: Boolean
        get() = itemType == SaleItemType.REFILL || itemType == SaleItemType.BOTTLE

    /**
     * Label tampilan aman bagi pelanggan/kasir (tidak pernah memuat volume ml/HPP).
     */
    val customerWashLabel: String?
        get() = if (methanolWashEnabled) CUSTOMER_LABEL_FREE_METHANOL_WASH else null

    fun toWashLineSnapshot(): MethanolWashLineSnapshot = MethanolWashLineSnapshot(
        cartLineId = id,
        itemType = itemType,
        quantity = quantity,
        methanolWashEnabled = methanolWashEnabled,
        bottleCount = methanolWashBottleCountSnapshot,
        mlPerBottleSnapshot = methanolWashMlPerBottleSnapshot,
        requiredMethanolMl = methanolWashTotalMlSnapshot,
        serviceCode = methanolWashServiceCode ?: MethanolWashConfigSnapshot.CODE_METHANOL_WASH,
        serviceNameSnapshot = methanolWashServiceNameSnapshot ?: MethanolWashConfigSnapshot.DEFAULT_SERVICE_NAME,
        customerCharge = Rupiah.ZERO,
        customerDisplayLabel = customerWashLabel
    )
}

/**
 * State keranjang aktif beserta seluruh baris dan ringkasan pembayaran.
 * Layanan cuci botol selalu gratis (Rupiah.ZERO) dan tidak pernah menambah grand total.
 */
data class CartRecord(
    val id: String,
    val tenantId: TenantId,
    val cashierUserId: UserId,
    val status: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val lines: List<CartLineRecord>
) {
    val subtotal: Rupiah
        get() = lines.fold(Rupiah.ZERO) { acc, line -> acc + line.subtotal }

    val washAdditionalCharge: Rupiah = Rupiah.ZERO

    val grandTotal: Rupiah
        get() = subtotal + washAdditionalCharge

    val selectedWashLineCount: Int
        get() = lines.count { it.methanolWashEnabled }

    val selectedWashBottleCount: Int
        get() = lines.filter { it.methanolWashEnabled }.sumOf { it.methanolWashBottleCountSnapshot }

    /**
     * Snapshot internal immutable kebutuhan metanol yang dipulihkan langsung dari database
     * untuk kebutuhan konsistensi lintas restart dan siap dikonsumsi T09.
     */
    fun toPersistedMethanolWashSnapshot(): CartMethanolWashSnapshot {
        val lineSnapshots = lines.map { it.toWashLineSnapshot() }
        val activeLineSnapshots = lineSnapshots.filter { it.methanolWashEnabled }
        val firstActive = activeLineSnapshots.firstOrNull()
        val totalBottles = activeLineSnapshots.fold(0) { acc, line -> Math.addExact(acc, line.bottleCount) }
        val totalMl = activeLineSnapshots.fold(0) { acc, line -> Math.addExact(acc, line.requiredMethanolMl.value) }
        return CartMethanolWashSnapshot(
            tenantId = tenantId,
            cartId = id,
            capturedAtEpochMillis = updatedAtEpochMillis,
            serviceCode = firstActive?.serviceCode ?: MethanolWashConfigSnapshot.CODE_METHANOL_WASH,
            serviceNameSnapshot = firstActive?.serviceNameSnapshot ?: MethanolWashConfigSnapshot.DEFAULT_SERVICE_NAME,
            mlPerBottleSnapshot = firstActive?.mlPerBottleSnapshot ?: 0,
            lineSnapshots = lineSnapshots,
            totalSelectedBottles = totalBottles,
            totalRequiredMethanolMl = Milliliter(totalMl),
            totalCustomerCharge = Rupiah.ZERO
        )
    }
}
