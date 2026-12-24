package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogItemDetail
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchFilter
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSortOption
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemInput
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.LocalFragranceProfileInput
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.catalog.SearchCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.UpdateLocalCatalogItemInput
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.domain.pricing.SetItemSellPriceInput
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeInput
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeAllowedComponents
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeComponentInput
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeSeedSlot
import com.sumberbarokah.posparfumrefill.domain.recipe.RefillRecipeRecord
import com.sumberbarokah.posparfumrefill.domain.recipe.UpdateRecipeInput
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.usage.SetCashierUsageLimitInput
import com.sumberbarokah.posparfumrefill.domain.validation.DomainValidators
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class T05ViewModel(
    private val deps: T05Dependencies,
    session: SessionContext,
    storeName: String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        T05UiState(
            session = session,
            storeName = storeName
        )
    )
    val uiState: StateFlow<T05UiState> = _uiState.asStateFlow()

    private var catalogRefreshJob: Job? = null

    init {
        loadAll()
    }

    fun clearBanner() = _uiState.update { it.copy(banner = null) }

    fun selectTab(tab: T05Tab) {
        val state = _uiState.value
        val allowedTab = if (state.isOwner) tab else T05Tab.CATALOG
        _uiState.update { it.copy(selectedTab = allowedTab, banner = null) }
    }

    fun loadAll() {
        catalogRefreshJob?.cancel()
        val currentSession = _uiState.value.session
        _uiState.update { it.copy(isLoading = true, catalogError = null) }
        viewModelScope.launch {
            val state = _uiState.value
            val catalogRes = withContext(ioDispatcher) {
                deps.searchCatalogUseCase.execute(
                    session = currentSession,
                    filter = CatalogSearchFilter(
                        query = state.searchQuery,
                        productTypes = emptySet(),
                        includeInactive = state.isOwner,
                        limit = SearchCatalogUseCase.MAX_PAGE_SIZE
                    )
                )
            }
            val allActiveRes = withContext(ioDispatcher) {
                deps.searchCatalogUseCase.execute(
                    session = currentSession,
                    filter = CatalogSearchFilter(
                        query = "",
                        productTypes = emptySet(),
                        includeInactive = false,
                        limit = SearchCatalogUseCase.MAX_PAGE_SIZE
                    )
                )
            }
            val dashboardRes = deps.getDashboardSalesSummaryUseCase?.let { useCase ->
                withContext(ioDispatcher) {
                    useCase.execute(currentSession)
                }
            }
            val recipesRes = withContext(ioDispatcher) {
                deps.getRecipesUseCase.execute(
                    session = currentSession,
                    includeInactive = state.isOwner
                )
            }
            val recipeCandidatesRes = withContext(ioDispatcher) {
                deps.listInventoryItemsUseCase.execute(
                    session = currentSession,
                    includeInactive = false,
                    onlyRecipeComponents = true,
                    categories = RecipeAllowedComponents.MATERIAL_CATEGORIES
                )
            }
            val mlItemsRes = withContext(ioDispatcher) {
                deps.listInventoryItemsUseCase.execute(
                    session = currentSession,
                    includeInactive = state.isOwner,
                    onlyRecipeComponents = false,
                    categories = setOf(
                        InventoryCategory.SEED,
                        InventoryCategory.ALCOHOL,
                        InventoryCategory.DPG,
                        InventoryCategory.FIXATIVE,
                        InventoryCategory.METANOL,
                        InventoryCategory.OTHER
                    )
                )
            }
            val limitsRes = withContext(ioDispatcher) {
                deps.getCashierUsageLimitsUseCase.execute(
                    session = currentSession,
                    includeInactive = state.isOwner
                )
            }

            _uiState.update { prev ->
                val catalogError = (catalogRes as? DomainResult.Failure)?.safeMessage
                val rawItems = (catalogRes as? DomainResult.Success)?.data
                val filteredItems = rawItems?.let { applyClientFilters(it, prev) } ?: prev.catalogItems
                val allActiveItems = (allActiveRes as? DomainResult.Success)?.data
                val availableGenders = allActiveItems
                    ?.mapNotNull { it.gender?.trim()?.takeIf(String::isNotEmpty) }
                    ?.distinctBy { it.lowercase() }
                    ?.sorted()
                    ?: prev.availableGenders
                val availableFamilies = allActiveItems
                    ?.mapNotNull { it.fragranceFamily?.trim()?.takeIf(String::isNotEmpty) }
                    ?.distinctBy { it.lowercase() }
                    ?.sorted()
                    ?: prev.availableFragranceFamilies
                val allActiveCount = allActiveItems?.size ?: prev.allActiveCatalogCount
                val unpricedCount = allActiveItems?.count { it.activeSellPrice == null } ?: prev.unpricedActiveCatalogCount
                val dashboardSummary = (dashboardRes as? DomainResult.Success)?.data ?: prev.dashboardSalesSummary
                val dashboardError = (dashboardRes as? DomainResult.Failure)?.safeMessage
                val recipes = (recipesRes as? DomainResult.Success)?.data ?: prev.recipes
                val candidates = (recipeCandidatesRes as? DomainResult.Success)?.data
                    ?.filter {
                        it.isActive &&
                            it.isRecipeComponent &&
                            it.unitType == UnitType.ML &&
                            it.inventoryCategory in RecipeAllowedComponents.MATERIAL_CATEGORIES &&
                            !RecipeSeedSlot.isGenericSeedId(it.id.value)
                    }
                    ?: prev.recipeComponentCandidates
                val mlItems = (mlItemsRes as? DomainResult.Success)?.data ?: prev.mlInventoryItems
                val limits = (limitsRes as? DomainResult.Success)?.data ?: prev.usageLimits
                val activeRecipes = recipes.filter { it.isActive }
                val defaultRecipeId = prev.refillPreview.selectedRecipeId
                    ?.takeIf { id -> activeRecipes.any { it.id == id } }
                    ?: activeRecipes.firstOrNull()?.id

                prev.copy(
                    isLoading = false,
                    queryMatchedCatalogItems = rawItems ?: prev.queryMatchedCatalogItems,
                    catalogItems = filteredItems,
                    catalogError = catalogError,
                    availableGenders = availableGenders,
                    availableFragranceFamilies = availableFamilies,
                    allActiveCatalogCount = allActiveCount,
                    unpricedActiveCatalogCount = unpricedCount,
                    dashboardSalesSummary = dashboardSummary,
                    dashboardSalesError = dashboardError,
                    recipes = recipes,
                    recipeComponentCandidates = candidates,
                    mlInventoryItems = mlItems,
                    usageLimits = limits,
                    refillPreview = prev.refillPreview.copy(selectedRecipeId = defaultRecipeId)
                )
            }
        }
    }

    // --- Catalog Search & Filter ---

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        refreshCatalogOnly()
    }

    fun selectProductTypeFilter(type: ProductType?) {
        _uiState.update { it.copy(selectedTypeFilter = type) }
        refreshCatalogOnly()
    }

    fun toggleUnpricedFilter(onlyUnpriced: Boolean) {
        _uiState.update { it.copy(unpricedOnly = onlyUnpriced) }
        refreshCatalogOnly()
    }

    fun selectGenderFilter(gender: String?) {
        _uiState.update { it.copy(selectedGenderFilter = gender) }
        refreshCatalogOnly()
    }

    fun selectFamilyFilter(family: String?) {
        _uiState.update { it.copy(selectedFamilyFilter = family) }
        refreshCatalogOnly()
    }

    fun setSortOption(sortOption: CatalogSortOption) {
        _uiState.update { it.copy(sortOption = sortOption) }
        refreshCatalogOnly()
    }

    fun applyCatalogFilters(
        productType: ProductType?,
        unpricedOnly: Boolean,
        gender: String?,
        family: String?,
        includeInactive: Boolean,
        sortOption: CatalogSortOption
    ) {
        _uiState.update { prev ->
            prev.copy(
                selectedTypeFilter = productType,
                unpricedOnly = unpricedOnly,
                selectedGenderFilter = gender,
                selectedFamilyFilter = family,
                includeInactive = if (prev.isOwner) includeInactive else false,
                sortOption = sortOption
            )
        }
        refreshCatalogOnly()
    }

    fun resetAllCatalogFilters() {
        _uiState.update {
            it.copy(
                selectedTypeFilter = null,
                unpricedOnly = false,
                selectedGenderFilter = null,
                selectedFamilyFilter = null,
                includeInactive = false,
                sortOption = CatalogSortOption.DEFAULT
            )
        }
        refreshCatalogOnly()
    }

    fun toggleIncludeInactive(include: Boolean) {
        if (!_uiState.value.isOwner) return
        _uiState.update { it.copy(includeInactive = include) }
        refreshCatalogOnly()
    }

    private fun applyClientFilters(
        items: List<CatalogSearchItem>,
        state: T05UiState
    ): List<CatalogSearchItem> {
        return filterAndSortCatalogItems(
            items = items,
            isOwner = state.isOwner,
            selectedTypeFilter = state.selectedTypeFilter,
            unpricedOnly = state.unpricedOnly,
            selectedGenderFilter = state.selectedGenderFilter,
            selectedFamilyFilter = state.selectedFamilyFilter,
            includeInactive = state.includeInactive,
            sortOption = state.sortOption
        )
    }

    private fun refreshCatalogOnly() {
        catalogRefreshJob?.cancel()
        val snapshot = _uiState.value
        catalogRefreshJob = viewModelScope.launch {
            val res = withContext(ioDispatcher) {
                deps.searchCatalogUseCase.execute(
                    session = snapshot.session,
                    filter = CatalogSearchFilter(
                        query = snapshot.searchQuery,
                        productTypes = emptySet(),
                        includeInactive = snapshot.isOwner,
                        limit = SearchCatalogUseCase.MAX_PAGE_SIZE
                    )
                )
            }
            _uiState.update { prev ->
                when (res) {
                    is DomainResult.Success -> prev.copy(
                        queryMatchedCatalogItems = res.data,
                        catalogItems = applyClientFilters(res.data, prev),
                        catalogError = null
                    )
                    is DomainResult.Failure -> prev.copy(
                        catalogError = res.safeMessage
                    )
                }
            }
        }
    }

    // --- Item Detail & Largest Remainder Preview ---

    fun openProductDetail(productId: ProductId) {
        val snapshot = _uiState.value
        viewModelScope.launch {
            val res = withContext(ioDispatcher) {
                deps.getCatalogItemDetailUseCase.execute(snapshot.session, productId)
            }
            when (res) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            banner = T05Banner(
                                message = res.safeMessage,
                                severity = MessageSeverity.ERROR,
                                errorCode = res.code
                            )
                        )
                    }
                }
                is DomainResult.Success -> {
                    val detail = res.data
                    val activeRecipeId = _uiState.value.refillPreview.selectedRecipeId
                        ?: _uiState.value.recipes.firstOrNull { it.isActive }?.id
                    val pureSeedDefault = activeRecipeId == null && detail.product.productType.supportsFragranceProfile
                    _uiState.update {
                        it.copy(
                            selectedDetail = detail,
                            refillPreview = RefillPreviewState(
                                selectedRecipeId = activeRecipeId,
                                isPureSeedMode = pureSeedDefault,
                                containerCapacityMlRaw = "30",
                                actualFillMlRaw = "30"
                            )
                        )
                    }
                    if (detail.product.productType.supportsFragranceProfile && detail.activePricing != null) {
                        recalculateRefillPreview()
                    }
                }
            }
        }
    }

    fun closeProductDetail() {
        _uiState.update { it.copy(selectedDetail = null, refillPreview = RefillPreviewState()) }
    }

    fun selectPreviewRecipe(recipeId: RecipeId) {
        _uiState.update {
            it.copy(
                refillPreview = it.refillPreview.copy(
                    selectedRecipeId = recipeId,
                    isPureSeedMode = false,
                    errorMessage = null
                )
            )
        }
        recalculateRefillPreview()
    }

    fun setPreviewPureSeedMode(isPureSeed: Boolean) {
        _uiState.update {
            it.copy(
                refillPreview = it.refillPreview.copy(
                    isPureSeedMode = isPureSeed,
                    errorMessage = null
                )
            )
        }
        recalculateRefillPreview()
    }

    fun updatePreviewCapacityMl(raw: String) {
        _uiState.update {
            it.copy(
                refillPreview = it.refillPreview.copy(
                    containerCapacityMlRaw = raw,
                    fieldErrors = it.refillPreview.fieldErrors - "container_capacity_ml",
                    errorMessage = null
                )
            )
        }
        recalculateRefillPreview()
    }

    fun updatePreviewActualFillMl(raw: String) {
        _uiState.update {
            it.copy(
                refillPreview = it.refillPreview.copy(
                    actualFillMlRaw = raw,
                    fieldErrors = it.refillPreview.fieldErrors - "actual_fill_ml",
                    errorMessage = null
                )
            )
        }
        recalculateRefillPreview()
    }

    fun recalculateRefillPreview() {
        val state = _uiState.value
        val detail = state.selectedDetail ?: return
        val previewForm = state.refillPreview

        val capValidation = DomainValidators.validateVolumeMlInput(
            raw = previewForm.containerCapacityMlRaw,
            requirePositive = true,
            fieldName = "container_capacity_ml"
        )
        val fillValidation = DomainValidators.validateVolumeMlInput(
            raw = previewForm.actualFillMlRaw,
            requirePositive = true,
            fieldName = "actual_fill_ml"
        )

        val localErrors = linkedMapOf<String, String>()
        if (capValidation is DomainResult.Failure) {
            localErrors["container_capacity_ml"] = capValidation.safeMessage
        }
        if (fillValidation is DomainResult.Failure) {
            localErrors["actual_fill_ml"] = fillValidation.safeMessage
        }
        if (localErrors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    refillPreview = it.refillPreview.copy(
                        preview = null,
                        fieldErrors = localErrors,
                        errorMessage = localErrors.values.first()
                    )
                )
            }
            return
        }

        val capMl = (capValidation as DomainResult.Success).data.value
        val fillMl = (fillValidation as DomainResult.Success).data.value

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.calculateRefillCompositionPreviewUseCase.execute(
                    session = state.session,
                    productId = detail.product.id,
                    recipeId = previewForm.selectedRecipeId,
                    containerCapacityMl = capMl,
                    actualFillMl = fillMl,
                    isPureSeedMode = previewForm.isPureSeedMode
                )
            }
            _uiState.update { prev ->
                when (result) {
                    is DomainResult.Success -> prev.copy(
                        refillPreview = prev.refillPreview.copy(
                            preview = result.data,
                            fieldErrors = emptyMap(),
                            errorMessage = null
                        )
                    )
                    is DomainResult.Failure -> prev.copy(
                        refillPreview = prev.refillPreview.copy(
                            preview = null,
                            fieldErrors = mapFieldErrors(result.fieldErrors),
                            errorMessage = result.safeMessage
                        )
                    )
                }
            }
        }
    }

    // --- OWNER Create / Edit / Toggle Catalog Item ---

    fun openCreateCatalogForm() {
        if (!_uiState.value.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat menambah katalog lokal.")
            return
        }
        _uiState.update {
            it.copy(
                showCatalogForm = true,
                catalogForm = CatalogItemFormState()
            )
        }
    }

    fun openEditCatalogForm(detail: CatalogItemDetail) {
        if (!_uiState.value.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mengubah katalog lokal.")
            return
        }
        _uiState.update {
            it.copy(
                showCatalogForm = true,
                catalogForm = CatalogItemFormState(
                    editingProductId = detail.product.id,
                    productType = detail.product.productType,
                    inventoryCategory = detail.linkedInventoryItem?.inventoryCategory
                        ?: detail.product.productType.defaultInventoryCategory,
                    productName = detail.product.productName,
                    brand = detail.product.brand.orEmpty(),
                    localDisplayName = detail.fragranceProfile?.localDisplayName.orEmpty(),
                    localAlias = detail.fragranceProfile?.localAlias.orEmpty(),
                    releaseYear = detail.fragranceProfile?.releaseYear,
                    gender = detail.fragranceProfile?.gender.orEmpty(),
                    fragranceFamily = detail.fragranceProfile?.fragranceFamily.orEmpty(),
                    topNotes = detail.fragranceProfile?.topNotes.orEmpty(),
                    middleNotes = detail.fragranceProfile?.middleNotes.orEmpty(),
                    baseNotes = detail.fragranceProfile?.baseNotes.orEmpty(),
                    overallNotes = detail.fragranceProfile?.overallNotes.orEmpty(),
                    seasonRecommendation = detail.fragranceProfile?.seasonRecommendation.orEmpty(),
                    timeOfDayRecommendation = detail.fragranceProfile?.timeOfDayRecommendation.orEmpty(),
                    aliasesText = detail.aliases.joinToString(", ") { a -> a.aliasText },
                    initialSellPriceRaw = detail.activePricing?.sellPrice?.amount?.toString().orEmpty()
                )
            )
        }
    }

    fun closeCatalogForm() {
        _uiState.update { it.copy(showCatalogForm = false) }
    }

    fun updateCatalogForm(transform: (CatalogItemFormState) -> CatalogItemFormState) {
        _uiState.update { it.copy(catalogForm = transform(it.catalogForm)) }
    }

    fun submitCatalogForm() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val form = state.catalogForm

        val editingId = form.editingProductId
        val localValidationErrors = linkedMapOf<String, String>()
        if (form.productName.trim().isEmpty()) {
            localValidationErrors["product_name"] = "Nama parfum / produk wajib diisi."
        }
        val initialPriceParsed = if (editingId == null && form.initialSellPriceRaw.isNotBlank()) {
            val rupiahRes = DomainValidators.validateRupiahInput(form.initialSellPriceRaw, "sell_price")
            if (rupiahRes is DomainResult.Failure) {
                localValidationErrors["sell_price"] = rupiahRes.safeMessage
                null
            } else {
                (rupiahRes as DomainResult.Success).data.amount
            }
        } else {
            null
        }
        if (localValidationErrors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    catalogForm = it.catalogForm.copy(fieldErrors = localValidationErrors)
                )
            }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, banner = null) }
        viewModelScope.launch {
            val profileInput = if (form.productType.supportsFragranceProfile) {
                LocalFragranceProfileInput(
                    localDisplayName = form.localDisplayName,
                    localAlias = form.localAlias,
                    releaseYear = form.releaseYear,
                    gender = form.gender,
                    fragranceFamily = form.fragranceFamily,
                    topNotes = form.topNotes,
                    middleNotes = form.middleNotes,
                    baseNotes = form.baseNotes,
                    overallNotes = form.overallNotes,
                    seasonRecommendation = form.seasonRecommendation,
                    timeOfDayRecommendation = form.timeOfDayRecommendation
                )
            } else {
                null
            }

            val result = withContext(ioDispatcher) {
                if (editingId == null) {
                    val aliases = form.aliasesText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    deps.createLocalCatalogItemUseCase.execute(
                        session = state.session,
                        input = CreateLocalCatalogItemInput(
                            productType = form.productType,
                            productName = form.productName,
                            brand = form.brand,
                            inventoryCategory = form.inventoryCategory,
                            unitType = form.inventoryCategory.defaultUnitType,
                            isRecipeComponent = form.inventoryCategory.defaultIsRecipeComponent,
                            fragranceProfile = profileInput,
                            aliases = aliases,
                            initialSellPriceIdr = initialPriceParsed,
                            initialPriceType = form.inventoryCategory.expectedPriceType
                        )
                    )
                } else {
                    deps.updateLocalCatalogItemUseCase.execute(
                        session = state.session,
                        input = UpdateLocalCatalogItemInput(
                            productId = editingId,
                            productName = form.productName,
                            brand = form.brand,
                            fragranceProfile = profileInput
                        )
                    )
                }
            }

            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            catalogForm = it.catalogForm.copy(fieldErrors = mapFieldErrors(result.fieldErrors)),
                            banner = T05Banner(result.safeMessage, MessageSeverity.ERROR, result.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            showCatalogForm = false,
                            selectedDetail = if (it.selectedDetail?.product?.id == result.data.product.id) {
                                result.data
                            } else {
                                it.selectedDetail
                            },
                            catalogDataVersion = it.catalogDataVersion + 1,
                            banner = T05Banner(
                                message = if (editingId == null) "Item katalog lokal berhasil ditambahkan." else "Item katalog berhasil diperbarui.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadAll()
                }
            }
        }
    }

    fun toggleProductActive(productId: ProductId, targetActive: Boolean) {
        val state = _uiState.value
        if (state.isSubmitting) return
        _uiState.update { it.copy(isSubmitting = true, banner = null) }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.setCatalogItemActiveUseCase.execute(state.session, productId, targetActive)
            }
            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T05Banner(result.safeMessage, MessageSeverity.ERROR, result.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            selectedDetail = if (it.selectedDetail?.product?.id == productId) {
                                result.data
                            } else {
                                it.selectedDetail
                            },
                            catalogDataVersion = it.catalogDataVersion + 1,
                            banner = T05Banner(
                                message = if (targetActive) "Item katalog diaktifkan kembali." else "Item katalog dinonaktifkan tanpa menghapus histori.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadAll()
                }
            }
        }
    }

    fun attemptDeleteProduct(productId: ProductId) {
        val state = _uiState.value
        if (state.isSubmitting) return
        _uiState.update { it.copy(isSubmitting = true, banner = null) }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.deleteCatalogItemUseCase.execute(state.session, productId)
            }
            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T05Banner(result.safeMessage, MessageSeverity.WARNING, result.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            selectedDetail = if (it.selectedDetail?.product?.id == productId) null else it.selectedDetail,
                            catalogDataVersion = it.catalogDataVersion + 1,
                            banner = T05Banner("Item yang belum pernah dipakai berhasil dihapus.", MessageSeverity.SUCCESS)
                        )
                    }
                    loadAll()
                }
            }
        }
    }

    // --- OWNER Aliases ---

    fun openAliasEditor(detail: CatalogItemDetail) {
        if (!_uiState.value.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mengatur alias.")
            return
        }
        _uiState.update {
            it.copy(
                aliasEditor = AliasEditorState(
                    productId = detail.product.id,
                    productTitle = detail.fragranceProfile?.localDisplayName ?: detail.product.productName,
                    aliasesText = detail.aliases.joinToString(", ") { a -> a.aliasText }
                )
            )
        }
    }

    fun updateAliasEditorText(raw: String) {
        _uiState.update { it.copy(aliasEditor = it.aliasEditor?.copy(aliasesText = raw, fieldError = null)) }
    }

    fun closeAliasEditor() = _uiState.update { it.copy(aliasEditor = null) }

    fun submitAliasEditor() {
        val state = _uiState.value
        val editor = state.aliasEditor ?: return
        if (state.isSubmitting) return

        val aliases = editor.aliasesText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        _uiState.update { it.copy(isSubmitting = true, banner = null) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.manageProductAliasesUseCase.execute(state.session, editor.productId, aliases)
            }
            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T05Banner(result.safeMessage, MessageSeverity.ERROR, result.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            aliasEditor = null,
                            catalogDataVersion = it.catalogDataVersion + 1,
                            banner = T05Banner("Alias produk berhasil disimpan dan menunjuk pada produk yang sama.", MessageSeverity.SUCCESS)
                        )
                    }
                    openProductDetail(editor.productId)
                    loadAll()
                }
            }
        }
    }

    // --- OWNER Item & Service Pricing ---

    fun openPriceEditor(detail: CatalogItemDetail) {
        if (!_uiState.value.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mengatur harga jual.")
            return
        }
        val priceType = detail.linkedInventoryItem?.inventoryCategory?.expectedPriceType
            ?: detail.product.productType.expectedPriceType
        _uiState.update {
            it.copy(
                priceEditor = PriceEditorState(
                    productId = detail.product.id,
                    inventoryItemId = detail.linkedInventoryItem?.id,
                    itemTitle = detail.fragranceProfile?.localDisplayName ?: detail.product.productName,
                    priceType = priceType,
                    sellPriceRaw = detail.activePricing?.sellPrice?.amount?.toString().orEmpty()
                )
            )
        }
    }

    fun updatePriceEditorValue(raw: String) {
        _uiState.update { it.copy(priceEditor = it.priceEditor?.copy(sellPriceRaw = raw, fieldError = null)) }
    }

    fun closePriceEditor() = _uiState.update { it.copy(priceEditor = null) }

    fun submitPriceEditor() {
        val state = _uiState.value
        val editor = state.priceEditor ?: return
        if (state.isSubmitting) return

        val validation = DomainValidators.validateRupiahInput(editor.sellPriceRaw, "sell_price")
        if (validation is DomainResult.Failure) {
            _uiState.update {
                it.copy(priceEditor = editor.copy(fieldError = validation.safeMessage))
            }
            return
        }
        val priceAmount = (validation as DomainResult.Success).data.amount

        _uiState.update { it.copy(isSubmitting = true, banner = null) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.setItemSellPriceUseCase.execute(
                    session = state.session,
                    input = SetItemSellPriceInput(
                        productId = editor.productId,
                        inventoryItemId = editor.inventoryItemId,
                        priceType = editor.priceType,
                        sellPriceIdr = priceAmount
                    )
                )
            }
            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            priceEditor = editor.copy(fieldError = result.safeMessage),
                            banner = T05Banner(result.safeMessage, MessageSeverity.ERROR, result.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            priceEditor = null,
                            catalogDataVersion = it.catalogDataVersion + 1,
                            banner = T05Banner("Harga jual baru aktif berlaku; histori lama tetap terjaga.", MessageSeverity.SUCCESS)
                        )
                    }
                    editor.productId?.let { openProductDetail(it) }
                    loadAll()
                }
            }
        }
    }

    // --- OWNER Recipes ---

    fun openCreateRecipeForm() {
        if (!_uiState.value.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat membuat resep racikan.")
            return
        }
        _uiState.update {
            it.copy(
                showRecipeForm = true,
                recipeForm = RecipeFormState(rows = emptyList())
            )
        }
    }

    fun openEditRecipeForm(recipe: RefillRecipeRecord) {
        val state = _uiState.value
        if (!state.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mengubah resep racikan.")
            return
        }
        val mlItemsById = state.mlInventoryItems.associateBy { it.id }
        val sortedComponents = recipe.components.sortedBy { c -> c.componentOrder }
        val seedCount = sortedComponents.count { it.inventoryCategory == InventoryCategory.SEED }

        val mappedRows = sortedComponents.map { comp ->
            val isGenericSeed = RecipeSeedSlot.isGenericSeedId(comp.inventoryItemId.value)
            val knownItem = mlItemsById[comp.inventoryItemId]
            val isLegacySpecificSeed = !isGenericSeed && comp.inventoryCategory == InventoryCategory.SEED
            val issue = when {
                comp.inventoryCategory !in RecipeAllowedComponents.ALLOWED_CATEGORIES ->
                    "Komponen '${comp.inventoryItemName}' berkategori ${comp.inventoryCategory.name} yang tidak valid untuk resep racikan (hanya Bibit, Alkohol, DPG, atau Fixative). Hapus komponen ini sebelum menyimpan versi baru."
                !isGenericSeed && mlItemsById.isNotEmpty() && knownItem == null ->
                    "Bahan '${comp.inventoryItemName}' pada resep lama tidak ditemukan di inventori. Hapus komponen ini sebelum menyimpan versi baru."
                !isGenericSeed && knownItem != null && !knownItem.isActive ->
                    "Bahan '${comp.inventoryItemName}' sedang nonaktif. Hapus komponen ini atau aktifkan kembali terlebih dahulu."
                !isGenericSeed && knownItem != null && (knownItem.unitType != UnitType.ML || !knownItem.isRecipeComponent) ->
                    "Bahan '${comp.inventoryItemName}' tidak bertipe komponen resep ml. Hapus komponen ini sebelum menyimpan."
                comp.inventoryCategory == InventoryCategory.SEED && seedCount > 1 ->
                    "Resep lama memiliki lebih dari satu komponen Bibit. Sisakan maksimal satu komponen Bibit."
                else -> null
            }
            RecipeComponentRowState(
                inventoryItemId = comp.inventoryItemId,
                inventoryItemName = if (isGenericSeed) RecipeSeedSlot.GENERIC_SEED_DISPLAY_NAME else comp.inventoryItemName,
                inventoryCategory = comp.inventoryCategory,
                percentageRaw = comp.percentage.value.toString(),
                legacyIssueMessage = issue,
                isLegacySpecificSeed = isLegacySpecificSeed
            )
        }

        _uiState.update {
            it.copy(
                showRecipeForm = true,
                recipeForm = RecipeFormState(
                    editingRecipeId = recipe.id,
                    recipeName = recipe.recipeName,
                    rows = mappedRows
                )
            )
        }
    }

    fun closeRecipeForm() = _uiState.update { it.copy(showRecipeForm = false) }

    fun updateRecipeName(name: String) {
        _uiState.update {
            it.copy(
                recipeForm = it.recipeForm.copy(
                    recipeName = name,
                    fieldErrors = it.recipeForm.fieldErrors - "recipe_name"
                )
            )
        }
    }

    fun addGenericSeedComponent() {
        val state = _uiState.value
        val genericId = RecipeSeedSlot.itemIdForTenant(state.session.tenantId)
        _uiState.update { prev ->
            if (prev.recipeForm.rows.any { it.inventoryCategory == InventoryCategory.SEED }) {
                return@update prev.copy(
                    recipeForm = prev.recipeForm.copy(
                        fieldErrors = prev.recipeForm.fieldErrors + (
                            "recipe_components" to "Komponen Bibit sudah ada pada resep ini (maksimal satu slot Bibit umum)."
                            )
                    )
                )
            }
            val newRows = listOf(
                RecipeComponentRowState(
                    inventoryItemId = genericId,
                    inventoryItemName = RecipeSeedSlot.GENERIC_SEED_DISPLAY_NAME,
                    inventoryCategory = InventoryCategory.SEED,
                    percentageRaw = "0"
                )
            ) + prev.recipeForm.rows
            prev.copy(
                recipeForm = prev.recipeForm.copy(
                    rows = newRows,
                    fieldErrors = prev.recipeForm.fieldErrors - "recipe_components"
                )
            )
        }
    }

    fun convertLegacySeedToGeneric(oldSeedItemId: InventoryItemId) {
        val state = _uiState.value
        val genericId = RecipeSeedSlot.itemIdForTenant(state.session.tenantId)
        _uiState.update { prev ->
            val otherSeedExists = prev.recipeForm.rows.any {
                it.inventoryItemId != oldSeedItemId && it.inventoryCategory == InventoryCategory.SEED
            }
            if (otherSeedExists) {
                return@update prev.copy(
                    recipeForm = prev.recipeForm.copy(
                        fieldErrors = prev.recipeForm.fieldErrors + (
                            "recipe_components" to "Hapus komponen Bibit duplikat terlebih dahulu sebelum mengubah ke Bibit Umum."
                            )
                    )
                )
            }
            val updated = prev.recipeForm.rows.map { row ->
                if (row.inventoryItemId == oldSeedItemId) {
                    row.copy(
                        inventoryItemId = genericId,
                        inventoryItemName = RecipeSeedSlot.GENERIC_SEED_DISPLAY_NAME,
                        inventoryCategory = InventoryCategory.SEED,
                        isLegacySpecificSeed = false,
                        legacyIssueMessage = null
                    )
                } else {
                    row
                }
            }
            prev.copy(
                recipeForm = prev.recipeForm.copy(
                    rows = updated,
                    fieldErrors = prev.recipeForm.fieldErrors - "recipe_components"
                )
            )
        }
    }

    fun addRecipeComponentCandidate(itemId: InventoryItemId) {
        val item = _uiState.value.recipeComponentCandidates.firstOrNull {
            it.id == itemId &&
                it.isActive &&
                it.isRecipeComponent &&
                it.unitType == UnitType.ML &&
                it.inventoryCategory in RecipeAllowedComponents.MATERIAL_CATEGORIES
        } ?: return
        _uiState.update { prev ->
            if (prev.recipeForm.rows.any { it.inventoryItemId == itemId }) return@update prev
            val newRows = prev.recipeForm.rows + RecipeComponentRowState(
                inventoryItemId = item.id,
                inventoryItemName = item.itemName,
                inventoryCategory = item.inventoryCategory,
                percentageRaw = "0"
            )
            prev.copy(
                recipeForm = prev.recipeForm.copy(
                    rows = newRows,
                    fieldErrors = prev.recipeForm.fieldErrors - "recipe_components"
                )
            )
        }
    }

    fun removeRecipeComponentRow(itemId: InventoryItemId) {
        _uiState.update { prev ->
            val remaining = prev.recipeForm.rows.filterNot { it.inventoryItemId == itemId }
            val seedCount = remaining.count { it.inventoryCategory == InventoryCategory.SEED }
            val refreshed = remaining.map { row ->
                if (row.inventoryCategory == InventoryCategory.SEED &&
                    seedCount <= 1 &&
                    row.legacyIssueMessage?.contains("lebih dari satu komponen Bibit") == true
                ) {
                    row.copy(legacyIssueMessage = null)
                } else {
                    row
                }
            }
            prev.copy(
                recipeForm = prev.recipeForm.copy(
                    rows = refreshed,
                    fieldErrors = prev.recipeForm.fieldErrors - "recipe_components"
                )
            )
        }
    }

    fun updateRecipeComponentPercentage(itemId: InventoryItemId, raw: String) {
        _uiState.update { prev ->
            val updated = prev.recipeForm.rows.map { row ->
                if (row.inventoryItemId == itemId) row.copy(percentageRaw = raw) else row
            }
            prev.copy(
                recipeForm = prev.recipeForm.copy(
                    rows = updated,
                    fieldErrors = prev.recipeForm.fieldErrors - "recipe_components"
                )
            )
        }
    }

    fun submitRecipeForm() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val form = state.recipeForm

        val parsedComponents = mutableListOf<RecipeComponentInput>()
        val localErrors = linkedMapOf<String, String>()
        if (form.recipeName.trim().isEmpty()) {
            localErrors["recipe_name"] = "Nama resep wajib diisi."
        }
        if (form.rows.isEmpty()) {
            localErrors["recipe_components"] = "Tambahkan minimal satu komponen bahan ml (Bibit, Alkohol, DPG, atau Fixative)."
        }
        val firstInvalidRowIssue = form.rows.firstNotNullOfOrNull { row ->
            row.legacyIssueMessage ?: when {
                row.inventoryCategory !in RecipeAllowedComponents.ALLOWED_CATEGORIES ->
                    "Komponen '${row.inventoryItemName}' berkategori ${row.inventoryCategory.name} dan tidak diperbolehkan dalam resep."
                else -> null
            }
        }
        if (firstInvalidRowIssue != null) {
            localErrors["recipe_components"] = firstInvalidRowIssue
        }
        if (form.rows.count { it.inventoryCategory == InventoryCategory.SEED } > 1) {
            localErrors["recipe_components"] = "Resep hanya boleh memiliki maksimal satu komponen Bibit."
        }

        form.rows.forEachIndexed { idx, row ->
            val pctRes = DomainValidators.validateRecipePercentageInput(
                raw = row.percentageRaw,
                fieldName = "recipe_components[$idx].percentage"
            )
            when (pctRes) {
                is DomainResult.Failure -> localErrors.putIfAbsent("recipe_components", pctRes.safeMessage)
                is DomainResult.Success -> parsedComponents += RecipeComponentInput(
                    inventoryItemId = row.inventoryItemId,
                    percentage = pctRes.data.value,
                    componentOrder = idx + 1
                )
            }
        }

        if (localErrors.isEmpty()) {
            val totalRes = DomainValidators.validateRecipeTotal(parsedComponents.map { it.percentage })
            if (totalRes is DomainResult.Failure) {
                localErrors["recipe_components"] = totalRes.safeMessage
            }
        }

        if (localErrors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    recipeForm = it.recipeForm.copy(fieldErrors = localErrors),
                    banner = T05Banner(localErrors.values.first(), MessageSeverity.ERROR, ErrorCode.RECIPE_TOTAL_INVALID)
                )
            }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, banner = null) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                val editingId = form.editingRecipeId
                if (editingId == null) {
                    deps.createRecipeUseCase.execute(
                        session = state.session,
                        input = CreateRecipeInput(
                            recipeName = form.recipeName,
                            components = parsedComponents
                        )
                    )
                } else {
                    deps.updateRecipeUseCase.execute(
                        session = state.session,
                        input = UpdateRecipeInput(
                            recipeId = editingId,
                            recipeName = form.recipeName,
                            components = parsedComponents
                        )
                    )
                }
            }
            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            recipeForm = it.recipeForm.copy(fieldErrors = mapFieldErrors(result.fieldErrors)),
                            banner = T05Banner(result.safeMessage, MessageSeverity.ERROR, result.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            showRecipeForm = false,
                            catalogDataVersion = it.catalogDataVersion + 1,
                            banner = T05Banner(
                                message = if (form.editingRecipeId == null) {
                                    "Resep racikan v1 berhasil dibuat."
                                } else {
                                    "Versi resep baru (v${result.data.versionNumber}) disimpan tanpa mengubah transaksi lama."
                                },
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadAll()
                }
            }
        }
    }

    fun toggleRecipeActive(recipeId: RecipeId, targetActive: Boolean) {
        val state = _uiState.value
        if (state.isSubmitting) return
        _uiState.update { it.copy(isSubmitting = true, banner = null) }

        viewModelScope.launch {
            val res = withContext(ioDispatcher) {
                deps.setRecipeActiveUseCase.execute(state.session, recipeId, targetActive)
            }
            when (res) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T05Banner(res.safeMessage, MessageSeverity.ERROR, res.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            catalogDataVersion = it.catalogDataVersion + 1,
                            banner = T05Banner(
                                message = if (targetActive) "Resep diaktifkan." else "Resep dinonaktifkan.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadAll()
                }
            }
        }
    }

    // --- OWNER Cashier Usage Limits ---

    fun openUsageLimitEditor(
        inventoryItemId: InventoryItemId,
        itemName: String,
        category: InventoryCategory
    ) {
        if (!_uiState.value.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mengatur batas pemakaian bahan.")
            return
        }
        val existing = _uiState.value.usageLimits.firstOrNull { it.inventoryItemId == inventoryItemId }
        _uiState.update {
            it.copy(
                usageLimitEditor = UsageLimitEditorState(
                    inventoryItemId = inventoryItemId,
                    itemName = itemName,
                    inventoryCategory = category,
                    maxMlRaw = existing?.maxMlPerSaleLine?.value?.toString().orEmpty(),
                    isActive = existing?.isActive ?: true
                )
            )
        }
    }

    fun updateUsageLimitMaxMl(raw: String) {
        _uiState.update {
            it.copy(usageLimitEditor = it.usageLimitEditor?.copy(maxMlRaw = raw, fieldError = null))
        }
    }

    fun updateUsageLimitActive(active: Boolean) {
        _uiState.update {
            it.copy(usageLimitEditor = it.usageLimitEditor?.copy(isActive = active))
        }
    }

    fun closeUsageLimitEditor() = _uiState.update { it.copy(usageLimitEditor = null) }

    fun submitUsageLimitEditor() {
        val state = _uiState.value
        val editor = state.usageLimitEditor ?: return
        if (state.isSubmitting) return

        val mlRes = DomainValidators.validateVolumeMlInput(
            raw = editor.maxMlRaw,
            requirePositive = true,
            fieldName = "max_ml_per_sale_line"
        )
        if (mlRes is DomainResult.Failure) {
            _uiState.update {
                it.copy(
                    usageLimitEditor = editor.copy(fieldError = mlRes.safeMessage),
                    banner = T05Banner(mlRes.safeMessage, MessageSeverity.ERROR, mlRes.code)
                )
            }
            return
        }

        val maxMl = (mlRes as DomainResult.Success).data.value
        _uiState.update { it.copy(isSubmitting = true, banner = null) }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.setCashierUsageLimitUseCase.execute(
                    session = state.session,
                    input = SetCashierUsageLimitInput(
                        inventoryItemId = editor.inventoryItemId,
                        maxMlPerSaleLine = maxMl,
                        isActive = editor.isActive
                    )
                )
            }
            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            usageLimitEditor = editor.copy(fieldError = result.safeMessage),
                            banner = T05Banner(result.safeMessage, MessageSeverity.ERROR, result.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            usageLimitEditor = null,
                            catalogDataVersion = it.catalogDataVersion + 1,
                            banner = T05Banner(
                                message = "Batas pemakaian kasir untuk ${editor.itemName} tersimpan (${maxMl} ml/baris).",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadAll()
                }
            }
        }
    }

    private fun emitDenied(message: String) {
        _uiState.update {
            it.copy(
                banner = T05Banner(
                    message = message,
                    severity = MessageSeverity.ERROR,
                    errorCode = ErrorCode.PERMISSION_DENIED
                )
            )
        }
    }

    private fun mapFieldErrors(errors: Map<String, FieldValidationCode>): Map<String, String> =
        errors.mapValues { (field, code) ->
            when {
                field == "product_name" -> "Nama produk wajib diisi."
                field == "recipe_name" -> "Nama resep wajib diisi."
                field == "actual_fill_ml" && code == FieldValidationCode.EXCEEDS_CAPACITY ->
                    "Volume aktual tidak boleh melebihi kapasitas wadah."
                code == FieldValidationCode.MUST_BE_INTEGER -> "Nilai harus berupa bilangan bulat tanpa desimal."
                code == FieldValidationCode.NEGATIVE_NOT_ALLOWED -> "Nilai tidak boleh negatif."
                code == FieldValidationCode.MUST_BE_POSITIVE -> "Nilai harus lebih besar dari 0."
                code == FieldValidationCode.RECIPE_TOTAL_NOT_100 -> "Total persentase resep wajib tepat 100%."
                else -> "Input belum valid."
            }
        }

    class Factory(
        private val deps: T05Dependencies,
        private val session: SessionContext,
        private val storeName: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(T05ViewModel::class.java))
            return T05ViewModel(deps = deps, session = session, storeName = storeName) as T
        }
    }
}
