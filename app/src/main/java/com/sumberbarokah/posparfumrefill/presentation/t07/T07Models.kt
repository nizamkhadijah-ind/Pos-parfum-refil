package com.sumberbarokah.posparfumrefill.presentation.t07

import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.CUSTOMER_LABEL_FREE_METHANOL_WASH
import com.sumberbarokah.posparfumrefill.domain.cart.CartCatalogOption
import com.sumberbarokah.posparfumrefill.domain.cart.CartLineRecord
import com.sumberbarokah.posparfumrefill.domain.cart.CartRecord
import com.sumberbarokah.posparfumrefill.domain.cart.GetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.ListCartCatalogOptionsUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.RemoveCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetCartLineMethanolWashUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.UpdateCartLineQuantityUseCase
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.recipe.GetRecipesUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.RefillRecipeRecord
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity

data class T07Dependencies(
    val getMethanolWashConfigUseCase: GetMethanolWashConfigUseCase,
    val setMethanolWashConfigUseCase: SetMethanolWashConfigUseCase,
    val getOrCreateActiveCartUseCase: GetOrCreateActiveCartUseCase,
    val listCartCatalogOptionsUseCase: ListCartCatalogOptionsUseCase,
    val addCartLineUseCase: AddCartLineUseCase,
    val updateCartLineQuantityUseCase: UpdateCartLineQuantityUseCase,
    val setCartLineMethanolWashUseCase: SetCartLineMethanolWashUseCase,
    val removeCartLineUseCase: RemoveCartLineUseCase,
    val getRecipesUseCase: GetRecipesUseCase? = null
)

data class T07Banner(
    val message: String,
    val severity: MessageSeverity
)

/**
 * Model tampilan aman baris keranjang untuk KASIR dan pelanggan.
 * Secara struktural tidak memuat volume metanol (ml), harga modal, ataupun HPP.
 */
data class CartLineDisplayUi(
    val id: String,
    val productId: ProductId,
    val productName: String,
    val itemType: SaleItemType,
    val quantity: Int,
    val unitType: UnitType,
    val unitPrice: Rupiah,
    val subtotal: Rupiah,
    val actualFillMl: Int?,
    val containerCapacityMl: Int? = null,
    val recipeId: RecipeId? = null,
    val supportsMethanolWash: Boolean,
    val isWashSelected: Boolean,
    val washDisplayLabel: String?
) {
    companion object {
        fun fromRecord(record: CartLineRecord): CartLineDisplayUi = CartLineDisplayUi(
            id = record.id,
            productId = record.productId,
            productName = record.productName,
            itemType = record.itemType,
            quantity = record.quantity,
            unitType = record.unitType,
            unitPrice = record.unitPriceSnapshot,
            subtotal = record.subtotal,
            actualFillMl = record.actualFillMl,
            containerCapacityMl = record.containerCapacityMl,
            recipeId = record.recipeId,
            supportsMethanolWash = record.supportsMethanolWash,
            isWashSelected = record.methanolWashEnabled,
            washDisplayLabel = if (record.methanolWashEnabled) CUSTOMER_LABEL_FREE_METHANOL_WASH else null
        )
    }
}

/**
 * Form konfigurasi layanan cuci botol metanol (khusus OWNER, tabel methanol_wash_config).
 * Tidak memiliki field harga karena layanan selalu gratis bagi pelanggan.
 */
data class MethanolWashConfigFormState(
    val enabled: Boolean = false,
    val mlPerBottleRaw: String = "",
    val fieldError: String? = null,
    val isSaving: Boolean = false,
    val lastSavedMessage: String? = null,
    val hasLoadedConfig: Boolean = false
)

data class T07UiState(
    val session: SessionContext,
    val isLoading: Boolean = false,
    val isMutatingCart: Boolean = false,
    val cartId: String? = null,
    val cartLines: List<CartLineDisplayUi> = emptyList(),
    val subtotal: Rupiah = Rupiah.ZERO,
    val grandTotal: Rupiah = Rupiah.ZERO,
    val selectedWashLineCount: Int = 0,
    val selectedWashBottleCount: Int = 0,
    val isMethanolWashAvailable: Boolean = false,
    val catalogOptions: List<CartCatalogOption> = emptyList(),
    val activeRecipes: List<RefillRecipeRecord> = emptyList(),
    val showAddItemDialog: Boolean = false,
    val addItemSuccessCount: Int = 0,
    val banner: T07Banner? = null,
    val ownerWashConfigForm: MethanolWashConfigFormState = MethanolWashConfigFormState()
) {
    val isOwner: Boolean
        get() = session.role == UserRole.OWNER

    val hasAnyWashSelected: Boolean
        get() = selectedWashLineCount > 0

    companion object {
        fun fromCart(
            base: T07UiState,
            cart: CartRecord
        ): T07UiState = base.copy(
            cartId = cart.id,
            cartLines = cart.lines.map(CartLineDisplayUi::fromRecord),
            subtotal = cart.subtotal,
            grandTotal = cart.grandTotal,
            selectedWashLineCount = cart.selectedWashLineCount,
            selectedWashBottleCount = cart.selectedWashBottleCount
        )
    }
}
