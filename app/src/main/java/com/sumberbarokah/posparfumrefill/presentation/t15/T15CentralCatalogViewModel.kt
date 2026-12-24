package com.sumberbarokah.posparfumrefill.presentation.t15

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogAccessState
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogDisplayItem
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogFilter
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogRepository
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.EvaluateCentralCatalogAccessUseCase
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.ListUnpricedCentralCatalogItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.SearchEmbeddedCentralCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.SetCentralCatalogPricesBulkUseCase
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.SetTenantCentralCatalogSelectionUseCase
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.UnpricedCentralCatalogItem
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class T15Dependencies(
    val evaluateAccessUseCase: EvaluateCentralCatalogAccessUseCase,
    val searchUseCase: SearchEmbeddedCentralCatalogUseCase,
    val setSelectionUseCase: SetTenantCentralCatalogSelectionUseCase,
    val listUnpricedUseCase: ListUnpricedCentralCatalogItemsUseCase,
    val setPricesBulkUseCase: SetCentralCatalogPricesBulkUseCase,
    val centralCatalogRepository: CentralCatalogRepository
)

data class T15Banner(
    val message: String,
    val severity: MessageSeverity
)

data class T15UiState(
    val isLoading: Boolean = false,
    val isMutating: Boolean = false,
    val accessState: CentralCatalogAccessState? = null,
    val searchQuery: String = "",
    val selectedGender: String? = null,
    val selectedFamily: String? = null,
    val selectedSeason: String? = null,
    val selectedTime: String? = null,
    val selectedStatusFilter: Boolean? = null,
    val items: List<CentralCatalogDisplayItem> = emptyList(),
    val totalMatching: Int = 0,
    val totalCatalogRecords: Int = 0,
    val currentPage: Int = 0,
    val hasNextPage: Boolean = false,
    val catalogVersion: String = "",
    val availableGenders: List<String> = emptyList(),
    val availableFamilies: List<String> = emptyList(),
    val availableSeasons: List<String> = emptyList(),
    val availableTimes: List<String> = emptyList(),
    val selectedDetailItem: CentralCatalogDisplayItem? = null,
    val unpricedItems: List<UnpricedCentralCatalogItem> = emptyList(),
    val checkedUnpricedProductIds: Set<ProductId> = emptySet(),
    val bulkPriceInput: String = "",
    val individualPriceInputs: Map<ProductId, String> = emptyMap(),
    val banner: T15Banner? = null,
    val dataVersion: Int = 0
) {
    val activeFilterCount: Int
        get() = listOfNotNull(
            selectedStatusFilter,
            selectedGender,
            selectedFamily,
            selectedSeason,
            selectedTime
        ).size
}

class T15CentralCatalogViewModel(
    private val deps: T15Dependencies,
    private val session: SessionContext
) : ViewModel() {

    private val _uiState = MutableStateFlow(T15UiState())
    val uiState: StateFlow<T15UiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, banner = null) }
            val access = deps.evaluateAccessUseCase.execute(session)
            _uiState.update { it.copy(accessState = access) }
            if (access is CentralCatalogAccessState.Unlocked) {
                loadPage(page = 0, append = false)
                loadUnpricedInternal()
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        items = emptyList(),
                        totalMatching = 0,
                        hasNextPage = false,
                        unpricedItems = emptyList()
                    )
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(220L)
            loadPage(page = 0, append = false)
        }
    }

    fun selectGender(gender: String?) {
        _uiState.update { it.copy(selectedGender = if (it.selectedGender == gender) null else gender) }
        launchReload()
    }

    fun selectFamily(family: String?) {
        _uiState.update { it.copy(selectedFamily = if (it.selectedFamily == family) null else family) }
        launchReload()
    }

    fun selectSeason(season: String?) {
        _uiState.update { it.copy(selectedSeason = if (it.selectedSeason == season) null else season) }
        launchReload()
    }

    fun selectTime(time: String?) {
        _uiState.update { it.copy(selectedTime = if (it.selectedTime == time) null else time) }
        launchReload()
    }

    fun selectStatusFilter(selectedOnly: Boolean?) {
        _uiState.update { it.copy(selectedStatusFilter = selectedOnly) }
        launchReload()
    }

    fun applyFilters(
        selectedStatusFilter: Boolean?,
        selectedGender: String?,
        selectedFamily: String?,
        selectedSeason: String?,
        selectedTime: String?
    ) {
        _uiState.update {
            it.copy(
                selectedStatusFilter = selectedStatusFilter,
                selectedGender = selectedGender,
                selectedFamily = selectedFamily,
                selectedSeason = selectedSeason,
                selectedTime = selectedTime
            )
        }
        launchReload()
    }

    fun resetFilters() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                selectedGender = null,
                selectedFamily = null,
                selectedSeason = null,
                selectedTime = null,
                selectedStatusFilter = null
            )
        }
        launchReload()
    }

    fun loadNextPage() {
        val state = _uiState.value
        if (state.isLoading || !state.hasNextPage) return
        viewModelScope.launch {
            loadPage(page = state.currentPage + 1, append = true)
        }
    }

    fun openDetail(item: CentralCatalogDisplayItem) {
        _uiState.update { it.copy(selectedDetailItem = item) }
    }

    fun closeDetail() {
        _uiState.update { it.copy(selectedDetailItem = null) }
    }

    fun toggleSelection(item: CentralCatalogDisplayItem, selected: Boolean) {
        if (_uiState.value.isMutating) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, banner = null) }
            when (val res = deps.setSelectionUseCase.execute(session, item.uuidInternal, selected)) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            banner = T15Banner(res.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
                is DomainResult.Success -> {
                    val outcome = res.data
                    val updatedItems = _uiState.value.items.map { row ->
                        if (row.uuidInternal == item.uuidInternal) {
                            row.copy(
                                isSelectedByTenant = outcome.isSelected,
                                linkedProductId = outcome.productId
                            )
                        } else {
                            row
                        }
                    }
                    val updatedDetail = _uiState.value.selectedDetailItem?.let { d ->
                        if (d.uuidInternal == item.uuidInternal) {
                            d.copy(
                                isSelectedByTenant = outcome.isSelected,
                                linkedProductId = outcome.productId
                            )
                        } else {
                            d
                        }
                    }
                    val msg = when {
                        outcome.isSelected && !outcome.hasConfiguredSellPrice ->
                            "\"${item.name}\" diaktifkan. Atur harga jual per ml di menu Harga Belum Diatur sebelum dijual."
                        outcome.isSelected ->
                            "\"${item.name}\" diaktifkan pada katalog toko."
                        else ->
                            "\"${item.name}\" dinonaktifkan. Harga, stok, resep, dan riwayat tetap tersimpan."
                    }
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            items = updatedItems,
                            selectedDetailItem = updatedDetail,
                            dataVersion = it.dataVersion + 1,
                            banner = T15Banner(
                                msg,
                                if (outcome.isSelected && !outcome.hasConfiguredSellPrice) {
                                    MessageSeverity.WARNING
                                } else {
                                    MessageSeverity.SUCCESS
                                }
                            )
                        )
                    }
                    loadUnpricedInternal()
                }
            }
        }
    }

    fun loadUnpricedItems() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            loadUnpricedInternal()
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun toggleUnpricedCheck(productId: ProductId) {
        _uiState.update { st ->
            val next = if (productId in st.checkedUnpricedProductIds) {
                st.checkedUnpricedProductIds - productId
            } else {
                st.checkedUnpricedProductIds + productId
            }
            st.copy(checkedUnpricedProductIds = next)
        }
    }

    fun toggleSelectAllUnpriced() {
        _uiState.update { st ->
            val allIds = st.unpricedItems.mapTo(HashSet()) { it.productId }
            val next = if (st.checkedUnpricedProductIds.size == allIds.size && allIds.isNotEmpty()) {
                emptySet()
            } else {
                allIds
            }
            st.copy(checkedUnpricedProductIds = next)
        }
    }

    fun updateBulkPriceInput(raw: String) {
        val digitsOnly = raw.filter { it.isDigit() }
        _uiState.update { it.copy(bulkPriceInput = digitsOnly) }
    }

    fun updateIndividualPriceInput(productId: ProductId, raw: String) {
        val digitsOnly = raw.filter { it.isDigit() }
        _uiState.update { st ->
            st.copy(individualPriceInputs = st.individualPriceInputs + (productId to digitsOnly))
        }
    }

    fun applyBulkPrice() {
        val state = _uiState.value
        val parsed = state.bulkPriceInput.toLongOrNull()
        if (parsed == null || parsed <= 0L) {
            _uiState.update {
                it.copy(banner = T15Banner("Masukkan harga jual bulat Rupiah per ml (> 0).", MessageSeverity.ERROR))
            }
            return
        }
        val targets = state.checkedUnpricedProductIds
        if (targets.isEmpty()) {
            _uiState.update {
                it.copy(banner = T15Banner("Pilih minimal satu parfum terlebih dahulu.", MessageSeverity.ERROR))
            }
            return
        }
        val priceMap = targets.associateWith { Rupiah(parsed) }
        savePrices(priceMap, clearBulk = true)
    }

    fun applyIndividualPrice(productId: ProductId) {
        val raw = _uiState.value.individualPriceInputs[productId].orEmpty()
        val parsed = raw.toLongOrNull()
        if (parsed == null || parsed <= 0L) {
            _uiState.update {
                it.copy(banner = T15Banner("Masukkan harga jual bulat Rupiah per ml (> 0).", MessageSeverity.ERROR))
            }
            return
        }
        savePrices(mapOf(productId to Rupiah(parsed)), clearBulk = false)
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun clearSensitiveCacheOnLock() {
        deps.centralCatalogRepository.clearMemoryCache()
        _uiState.update {
            it.copy(
                items = emptyList(),
                selectedDetailItem = null,
                unpricedItems = emptyList()
            )
        }
    }

    override fun onCleared() {
        deps.centralCatalogRepository.clearMemoryCache()
        super.onCleared()
    }

    private fun savePrices(priceMap: Map<ProductId, Rupiah>, clearBulk: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, banner = null) }
            when (val res = deps.setPricesBulkUseCase.execute(session, priceMap)) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            banner = T15Banner(res.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update { st ->
                        st.copy(
                            isMutating = false,
                            bulkPriceInput = if (clearBulk) "" else st.bulkPriceInput,
                            checkedUnpricedProductIds = st.checkedUnpricedProductIds - priceMap.keys,
                            individualPriceInputs = st.individualPriceInputs - priceMap.keys,
                            dataVersion = st.dataVersion + 1,
                            banner = T15Banner(
                                "Harga jual berhasil disimpan untuk ${res.data} parfum.",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadUnpricedInternal()
                    if (_uiState.value.accessState is CentralCatalogAccessState.Unlocked) {
                        loadPage(page = 0, append = false)
                    }
                }
            }
        }
    }

    private fun launchReload() {
        viewModelScope.launch {
            loadPage(page = 0, append = false)
        }
    }

    private suspend fun loadPage(page: Int, append: Boolean) {
        val st = _uiState.value
        _uiState.update { it.copy(isLoading = true) }
        val res = deps.searchUseCase.execute(
            session = session,
            filter = CentralCatalogFilter(
                query = st.searchQuery,
                gender = st.selectedGender,
                fragranceFamily = st.selectedFamily,
                season = st.selectedSeason,
                timeOfDay = st.selectedTime,
                selectedOnly = st.selectedStatusFilter,
                page = page,
                pageSize = PAGE_SIZE
            )
        )
        when (res) {
            is DomainResult.Failure -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        banner = T15Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
            is DomainResult.Success -> {
                val p = res.data
                _uiState.update { prev ->
                    prev.copy(
                        isLoading = false,
                        items = if (append) prev.items + p.items else p.items,
                        totalMatching = p.totalMatching,
                        totalCatalogRecords = p.totalCatalogRecords,
                        currentPage = p.page,
                        hasNextPage = p.hasNextPage,
                        catalogVersion = p.catalogVersion,
                        availableGenders = p.availableGenders,
                        availableFamilies = p.availableFamilies.take(40),
                        availableSeasons = p.availableSeasons.take(30),
                        availableTimes = p.availableTimes.take(20)
                    )
                }
            }
        }
    }

    private suspend fun loadUnpricedInternal() {
        when (val res = deps.listUnpricedUseCase.execute(session)) {
            is DomainResult.Success -> {
                _uiState.update { st ->
                    val validIds = res.data.mapTo(HashSet()) { it.productId }
                    st.copy(
                        unpricedItems = res.data,
                        checkedUnpricedProductIds = st.checkedUnpricedProductIds.intersect(validIds)
                    )
                }
            }
            is DomainResult.Failure -> {
                _uiState.update { it.copy(unpricedItems = emptyList()) }
            }
        }
    }

    class Factory(
        private val deps: T15Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return T15CentralCatalogViewModel(deps, session) as T
        }
    }

    companion object {
        const val PAGE_SIZE = 40
    }
}
