package com.sumberbarokah.posparfumrefill.presentation.t07

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.CartCatalogOption
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigInput
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.validation.DomainValidators
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class T07CartViewModel(
    private val deps: T07Dependencies,
    private val session: SessionContext
) : ViewModel() {

    private val _uiState = MutableStateFlow(T07UiState(session = session))
    val uiState: StateFlow<T07UiState> = _uiState.asStateFlow()

    private val isAddInFlight = AtomicBoolean(false)
    private var autoRefreshJob: Job? = null

    init {
        loadAll()
    }

    fun loadAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, banner = null) }

            val configResult = deps.getMethanolWashConfigUseCase.execute(session)
            val isWashAvailable = when (configResult) {
                is DomainResult.Success -> configResult.data?.let { it.enabled && it.mlPerBottle.value > 0 } == true
                is DomainResult.Failure -> false
            }
            val ownerFormState = if (_uiState.value.isOwner) {
                when (configResult) {
                    is DomainResult.Success -> {
                        val cfg = configResult.data
                        MethanolWashConfigFormState(
                            enabled = cfg?.enabled == true,
                            mlPerBottleRaw = cfg?.mlPerBottle?.value?.toString().orEmpty(),
                            hasLoadedConfig = true
                        )
                    }
                    is DomainResult.Failure -> _uiState.value.ownerWashConfigForm.copy(
                        fieldError = configResult.safeMessage,
                        hasLoadedConfig = true
                    )
                }
            } else {
                MethanolWashConfigFormState()
            }

            val cartResult = deps.getOrCreateActiveCartUseCase.execute(session)
            val optionsResult = deps.listCartCatalogOptionsUseCase.execute(session)
            val recipesResult = deps.getRecipesUseCase?.execute(session, includeInactive = false)

            _uiState.update { current ->
                var next = current.copy(
                    isLoading = false,
                    isMethanolWashAvailable = isWashAvailable,
                    ownerWashConfigForm = ownerFormState
                )
                if (cartResult is DomainResult.Success) {
                    next = T07UiState.fromCart(next, cartResult.data)
                } else if (cartResult is DomainResult.Failure) {
                    next = next.copy(
                        banner = T07Banner(cartResult.safeMessage, MessageSeverity.ERROR)
                    )
                }
                if (optionsResult is DomainResult.Success) {
                    next = next.copy(catalogOptions = optionsResult.data)
                }
                if (recipesResult is DomainResult.Success) {
                    next = next.copy(activeRecipes = recipesResult.data)
                }
                next
            }
        }
    }

    /**
     * Refresh otomatis non-destruktif untuk perubahan data katalog, harga, stok, atau konfigurasi operasional.
     * - Tidak mengaktifkan spinner penuh (`isLoading`) atau menghapus `banner` maupun input form dialog.
     * - Mempertahankan data valid terakhir bila reload gagal atau perangkat bermasalah.
     * - Tidak mengubah snapshot harga/isi baris keranjang yang sudah tersimpan di database.
     */
    fun refreshOperationalData() {
        autoRefreshJob?.cancel()
        autoRefreshJob = viewModelScope.launch {
            try {
                val configResult = deps.getMethanolWashConfigUseCase.execute(session)
                val optionsResult = deps.listCartCatalogOptionsUseCase.execute(session)
                val recipesResult = deps.getRecipesUseCase?.execute(session, includeInactive = false)
                val shouldRefreshCart = !_uiState.value.isMutatingCart && !isAddInFlight.get()
                val cartResult = if (shouldRefreshCart) {
                    deps.getOrCreateActiveCartUseCase.execute(session)
                } else {
                    null
                }

                _uiState.update { current ->
                    var next = current
                    if (configResult is DomainResult.Success) {
                        val isWashAvailable = configResult.data?.let { it.enabled && it.mlPerBottle.value > 0 } == true
                        next = next.copy(isMethanolWashAvailable = isWashAvailable)
                        if (current.isOwner && !current.ownerWashConfigForm.isSaving && !current.ownerWashConfigForm.hasLoadedConfig) {
                            val cfg = configResult.data
                            next = next.copy(
                                ownerWashConfigForm = MethanolWashConfigFormState(
                                    enabled = cfg?.enabled == true,
                                    mlPerBottleRaw = cfg?.mlPerBottle?.value?.toString().orEmpty(),
                                    hasLoadedConfig = true
                                )
                            )
                        }
                    }
                    if (optionsResult is DomainResult.Success) {
                        next = next.copy(catalogOptions = optionsResult.data)
                    }
                    if (recipesResult is DomainResult.Success) {
                        next = next.copy(activeRecipes = recipesResult.data)
                    }
                    if (cartResult is DomainResult.Success && !current.isMutatingCart && !isAddInFlight.get()) {
                        next = T07UiState.fromCart(next, cartResult.data)
                    }

                    val failureMessage = when {
                        optionsResult is DomainResult.Failure -> optionsResult.safeMessage
                        cartResult is DomainResult.Failure -> cartResult.safeMessage
                        configResult is DomainResult.Failure -> configResult.safeMessage
                        else -> null
                    }
                    if (failureMessage != null) {
                        next = next.copy(
                            banner = T07Banner(
                                message = "Gagal memperbarui data transaksi otomatis: $failureMessage",
                                severity = MessageSeverity.ERROR
                            )
                        )
                    }
                    next
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { current ->
                    current.copy(
                        banner = T07Banner(
                            message = "Gagal memperbarui data transaksi otomatis. Data terakhir tetap dipertahankan.",
                            severity = MessageSeverity.ERROR
                        )
                    )
                }
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun openAddItemDialog() {
        _uiState.update { it.copy(showAddItemDialog = true, banner = null) }
    }

    fun closeAddItemDialog() {
        _uiState.update { it.copy(showAddItemDialog = false) }
    }

    fun addCatalogItemToCart(
        option: CartCatalogOption,
        saleItemType: SaleItemType,
        quantity: Int,
        actualFillMl: Int?,
        methanolWashEnabled: Boolean
    ) {
        val cartId = _uiState.value.cartId ?: run {
            _uiState.update {
                it.copy(banner = T07Banner("Keranjang aktif belum siap. Data sedang disegarkan otomatis.", MessageSeverity.ERROR))
            }
            return
        }
        if (_uiState.value.isMutatingCart || !isAddInFlight.compareAndSet(false, true)) {
            return
        }
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isMutatingCart = true, banner = null) }
                val result = deps.addCartLineUseCase.execute(
                    session = session,
                    input = AddCartLineInput(
                        cartId = cartId,
                        productId = option.productId,
                        inventoryItemId = option.inventoryItemId,
                        itemType = saleItemType,
                        quantity = if (saleItemType == SaleItemType.REFILL) 1 else quantity,
                        unitPriceSnapshot = option.sellPrice,
                        containerCapacityMl = if (saleItemType == SaleItemType.REFILL) actualFillMl else null,
                        actualFillMl = if (saleItemType == SaleItemType.REFILL) actualFillMl else null,
                        methanolWashEnabled = methanolWashEnabled
                    )
                )
                when (result) {
                    is DomainResult.Success -> _uiState.update { current ->
                        T07UiState.fromCart(current, result.data).copy(
                            isMutatingCart = false,
                            showAddItemDialog = current.showAddItemDialog,
                            addItemSuccessCount = current.addItemSuccessCount + 1,
                            banner = T07Banner(
                                message = "Ditambahkan ke keranjang: ${option.productName}.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    is DomainResult.Failure -> _uiState.update {
                        it.copy(
                            isMutatingCart = false,
                            banner = T07Banner(result.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            } finally {
                isAddInFlight.set(false)
                _uiState.update { current ->
                    if (current.isMutatingCart) current.copy(isMutatingCart = false) else current
                }
            }
        }
    }
    fun addRefillItemToCart(
        option: CartCatalogOption,
        containerCapacityMl: Int,
        actualFillMl: Int,
        recipeId: RecipeId?,
        methanolWashEnabled: Boolean
    ) {
        val volumeValidation = DomainValidators.validateRefillVolumes(
            capacityMl = containerCapacityMl,
            actualFillMl = actualFillMl
        )
        if (volumeValidation is DomainResult.Failure) {
            _uiState.update {
                it.copy(banner = T07Banner(volumeValidation.safeMessage, MessageSeverity.ERROR))
            }
            return
        }
        val cartId = _uiState.value.cartId ?: run {
            _uiState.update {
                it.copy(banner = T07Banner("Keranjang aktif belum siap. Data sedang disegarkan otomatis.", MessageSeverity.ERROR))
            }
            return
        }
        if (_uiState.value.isMutatingCart || !isAddInFlight.compareAndSet(false, true)) {
            return
        }
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isMutatingCart = true, banner = null) }
                val result = deps.addCartLineUseCase.execute(
                    session = session,
                    input = AddCartLineInput(
                        cartId = cartId,
                        productId = option.productId,
                        inventoryItemId = option.inventoryItemId,
                        itemType = SaleItemType.REFILL,
                        quantity = 1,
                        unitPriceSnapshot = option.sellPrice,
                        containerCapacityMl = containerCapacityMl,
                        actualFillMl = actualFillMl,
                        recipeId = recipeId,
                        methanolWashEnabled = methanolWashEnabled
                    )
                )
                when (result) {
                    is DomainResult.Success -> _uiState.update { current ->
                        T07UiState.fromCart(current, result.data).copy(
                            isMutatingCart = false,
                            showAddItemDialog = current.showAddItemDialog,
                            addItemSuccessCount = current.addItemSuccessCount + 1,
                            banner = T07Banner(
                                message = "Ditambahkan ke keranjang: ${option.productName}.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    is DomainResult.Failure -> _uiState.update {
                        it.copy(
                            isMutatingCart = false,
                            banner = T07Banner(result.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            } finally {
                isAddInFlight.set(false)
                _uiState.update { current ->
                    if (current.isMutatingCart) current.copy(isMutatingCart = false) else current
                }
            }
        }
    }


    fun updateLineQuantity(cartLineId: String, newQuantity: Int) {
        val cartId = _uiState.value.cartId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingCart = true, banner = null) }
            when (val result = deps.updateCartLineQuantityUseCase.execute(session, cartId, cartLineId, newQuantity)) {
                is DomainResult.Success -> _uiState.update { current ->
                    T07UiState.fromCart(current, result.data).copy(isMutatingCart = false)
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isMutatingCart = false,
                        banner = T07Banner(result.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    fun setLineMethanolWash(cartLineId: String, enabled: Boolean) {
        val cartId = _uiState.value.cartId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingCart = true, banner = null) }
            when (val result = deps.setCartLineMethanolWashUseCase.execute(session, cartId, cartLineId, enabled)) {
                is DomainResult.Success -> _uiState.update { current ->
                    T07UiState.fromCart(current, result.data).copy(
                        isMutatingCart = false,
                        banner = T07Banner(
                            message = if (enabled) "Cuci botol gratis dipilih untuk item ini." else "Cuci botol dinonaktifkan untuk item ini.",
                            severity = MessageSeverity.SUCCESS
                        )
                    )
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isMutatingCart = false,
                        banner = T07Banner(result.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    fun removeLine(cartLineId: String) {
        val cartId = _uiState.value.cartId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingCart = true, banner = null) }
            when (val result = deps.removeCartLineUseCase.execute(session, cartId, cartLineId)) {
                is DomainResult.Success -> _uiState.update { current ->
                    T07UiState.fromCart(current, result.data).copy(
                        isMutatingCart = false,
                        banner = T07Banner("Item dihapus dari keranjang.", MessageSeverity.SUCCESS)
                    )
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isMutatingCart = false,
                        banner = T07Banner(result.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    // --- Pengaturan OWNER (methanol_wash_config) ---

    fun toggleOwnerWashEnabled(enabled: Boolean) {
        if (!_uiState.value.isOwner) return
        _uiState.update { current ->
            current.copy(
                ownerWashConfigForm = current.ownerWashConfigForm.copy(
                    enabled = enabled,
                    fieldError = null,
                    lastSavedMessage = null
                )
            )
        }
    }

    fun updateOwnerWashMlInput(raw: String) {
        if (!_uiState.value.isOwner) return
        val digitsOnly = raw.filter { it.isDigit() }.take(6)
        _uiState.update { current ->
            current.copy(
                ownerWashConfigForm = current.ownerWashConfigForm.copy(
                    mlPerBottleRaw = digitsOnly,
                    fieldError = null,
                    lastSavedMessage = null
                )
            )
        }
    }

    fun saveOwnerWashConfig() {
        val current = _uiState.value
        if (!current.isOwner) {
            _uiState.update {
                it.copy(
                    banner = T07Banner(
                        "Hanya pemilik toko (OWNER) yang dapat mengatur konfigurasi cuci botol metanol.",
                        MessageSeverity.ERROR
                    )
                )
            }
            return
        }

        val form = current.ownerWashConfigForm
        val parsedMl = form.mlPerBottleRaw.trim().toIntOrNull()
        val mlValue = when {
            form.enabled && (parsedMl == null || parsedMl <= 0) -> {
                _uiState.update {
                    it.copy(
                        ownerWashConfigForm = it.ownerWashConfigForm.copy(
                            fieldError = "Takaran metanol wajib berupa bilangan bulat positif (> 0 ml) saat layanan aktif."
                        )
                    )
                }
                return
            }
            !form.enabled && form.mlPerBottleRaw.isBlank() -> 0
            parsedMl == null || parsedMl < 0 -> {
                _uiState.update {
                    it.copy(
                        ownerWashConfigForm = it.ownerWashConfigForm.copy(
                            fieldError = "Takaran metanol harus berupa bilangan bulat non-negatif."
                        )
                    )
                }
                return
            }
            else -> parsedMl
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    ownerWashConfigForm = it.ownerWashConfigForm.copy(
                        isSaving = true,
                        fieldError = null,
                        lastSavedMessage = null
                    )
                )
            }

            when (val result = deps.setMethanolWashConfigUseCase.execute(
                session = session,
                input = SetMethanolWashConfigInput(
                    enabled = form.enabled,
                    mlPerBottle = mlValue
                )
            )) {
                is DomainResult.Success -> {
                    val saved = result.data
                    _uiState.update { state ->
                        state.copy(
                            isMethanolWashAvailable = saved.enabled && saved.mlPerBottle.value > 0,
                            ownerWashConfigForm = MethanolWashConfigFormState(
                                enabled = saved.enabled,
                                mlPerBottleRaw = saved.mlPerBottle.value.toString(),
                                isSaving = false,
                                fieldError = null,
                                lastSavedMessage = if (saved.enabled) {
                                    "Konfigurasi tersimpan: aktif (${saved.mlPerBottle.value} ml/botol, gratis untuk pelanggan)."
                                } else {
                                    "Konfigurasi tersimpan: layanan cuci botol dinonaktifkan untuk pilihan baru."
                                },
                                hasLoadedConfig = true
                            )
                        )
                    }
                }
                is DomainResult.Failure -> {
                    _uiState.update { state ->
                        state.copy(
                            ownerWashConfigForm = state.ownerWashConfigForm.copy(
                                isSaving = false,
                                fieldError = result.safeMessage,
                                lastSavedMessage = null
                            )
                        )
                    }
                }
            }
        }
    }

    class Factory(
        private val deps: T07Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(T07CartViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return T07CartViewModel(deps, session) as T
        }
    }
}
