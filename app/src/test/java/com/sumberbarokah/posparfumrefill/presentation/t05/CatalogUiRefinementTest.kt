package com.sumberbarokah.posparfumrefill.presentation.t05

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomCatalogPricingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomRecipeUsageRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogItemDetail
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.DeleteCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.GetCatalogItemDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.ListInventoryItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.LocalFragranceProfileRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.ManageProductAliasesUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductCatalogRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.catalog.SearchCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.SetCatalogItemActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.UpdateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.pricing.GetSellingPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.domain.pricing.SetItemSellPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CalculateRefillCompositionPreviewUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.GetRecipesUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.SetRecipeActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.UpdateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CatalogUiRefinementTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val ownerSession = SessionContext(
        tenantId = TenantId("tenant-cat-ui"),
        userId = UserId("owner-cat-ui"),
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-cat-ui"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("CENTRAL_CATALOG", "LOCAL_CATALOG"),
            clockAnomaly = false,
            verifiedAtEpochMillis = 1_798_000_000_000L
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    @Test
    fun catalogScreen_showsFixedDescription_compactCardWithoutFragranceNotesOrBadges() {
        val sampleItem = CatalogSearchItem(
            productId = ProductId("prod-1"),
            productType = ProductType.SEED,
            productName = "Oud Royal",
            brand = "Al Haramain",
            localDisplayName = "Oud Royal Spesial",
            fragranceFamily = "Oriental Woody",
            topNotes = "Saffron",
            middleNotes = "Agarwood",
            baseNotes = "Amber",
            overallNotes = "Catatan panjang saffron agarwood amber sangat mewah",
            aliases = listOf("OR"),
            isActive = true,
            linkedInventoryItemId = InventoryItemId("inv-1"),
            linkedInventoryCategory = InventoryCategory.SEED,
            unitType = UnitType.ML,
            activeSellPrice = Rupiah(4_500),
            activePriceType = PriceType.SEED_SELL_PER_ML,
            gender = "Unisex",
            seasonRecommendation = "Hujan",
            timeOfDayRecommendation = "Malam"
        )
        var openedProductId: String? = null

        composeRule.setContent {
            PosParfumTheme {
                CatalogScreen(
                    state = T05UiState(
                        session = ownerSession,
                        storeName = "Toko Wangi",
                        catalogItems = listOf(sampleItem)
                    ),
                    onSearchQueryChange = {},
                    onSelectTypeFilter = {},
                    onToggleUnpricedOnly = {},
                    onSelectGenderFilter = {},
                    onSelectFamilyFilter = {},
                    onSetSortOption = {},
                    onApplyCatalogFilters = { _, _, _, _, _, _ -> },
                    onResetAllFilters = {},
                    onToggleIncludeInactive = {},
                    onOpenCreateCatalog = {},
                    onOpenProductDetail = { openedProductId = it.productId.value },
                    onRetryLoad = {},
                    onDismissBanner = {}
                )
            }
        }

        // Fixed description text
        composeRule.onNodeWithText("Kelola produk dan informasi parfum toko.").assertIsDisplayed()
        composeRule.onAllNodesWithText("Identitas parfum terpisah", substring = true).assertCountEquals(0)

        // Essential compact card info
        composeRule.onNodeWithText("Oud Royal").assertIsDisplayed()
        composeRule.onNodeWithText("Al Haramain • Bibit Parfum").assertIsDisplayed()
        composeRule.onNodeWithText("Rp 4.500/ml").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_catalog_detail_button_prod-1").assertIsDisplayed().performClick()
        assertEquals("prod-1", openedProductId)

        // Fragrance badges and long overallNotes must NOT appear on the compact card
        composeRule.onAllNodesWithText("Oriental Woody", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Catatan panjang", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Unisex", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Hujan", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Malam", substring = true).assertCountEquals(0)
    }

    @Test
    fun catalogItemFormDialog_usesDropdownWithSixProductTypes_materialDropdownAndRefinedCopy() {
        var formState by mutableStateOf(CatalogItemFormState())

        composeRule.setContent {
            PosParfumTheme {
                CatalogItemFormDialog(
                    form = formState,
                    isSubmitting = false,
                    onUpdateForm = { updater -> formState = updater(formState) },
                    onSubmit = {},
                    onDismiss = {}
                )
            }
        }

        // Refined title, subtitle, section headers, field labels, and stock notice
        composeRule.onNodeWithText("Tambah Produk ke Katalog").assertIsDisplayed()
        composeRule.onNodeWithText("Kolom bertanda (*) wajib diisi.").assertIsDisplayed()
        composeRule.onNodeWithText("Identitas Produk").assertIsDisplayed()
        composeRule.onNodeWithText("Merek (opsional)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Nama Produk *").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pengaturan Harga").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Harga Jual per ml (Rp)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Stok dan Pemasok Dikelola Terpisah").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(
            "Pengelolaan stok, pembelian, dan pemasok dilakukan melalui menu Manajemen Stok, bukan dari halaman Katalog."
        ).performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Tambah Katalog Manual").assertCountEquals(0)
        composeRule.onAllNodesWithText("Data Operasional Toko").assertCountEquals(0)

        // Dropdown exists and default FRAGRANCE shows ml + fragrance fields
        composeRule.onNodeWithTag("t05_form_type_dropdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_auto_unit_label").assertIsDisplayed()
        composeRule.onNodeWithText("Satuan: ml").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_gender_input").performScrollTo().assertIsDisplayed()

        // Open dropdown: verify all 6 official ProductType entries appear
        composeRule.onNodeWithTag("t05_form_type_dropdown").performScrollTo().performClick()
        composeRule.onNodeWithTag("t05_form_type_fragrance").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_type_seed").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_type_bottle").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_type_perfume_bag").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_type_accessory").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_type_material").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t05_form_type_other").assertCountEquals(0)
        composeRule.onAllNodesWithText("Lainnya").assertCountEquals(0)

        // Select Botol -> unit pcs, price label pcs, fragrance fields hidden
        composeRule.onNodeWithTag("t05_form_type_bottle").performClick()
        assertEquals(ProductType.BOTTLE, formState.productType)
        composeRule.onNodeWithText("Satuan: pcs").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Harga Jual per pcs (Rp)").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("t05_form_gender_input").assertCountEquals(0)

        // Select Bahan Campuran -> Jenis Bahan dropdown starts unselected (no auto-selection)
        composeRule.onNodeWithTag("t05_form_type_dropdown").performScrollTo().performClick()
        composeRule.onNodeWithTag("t05_form_type_material").performClick()
        assertEquals(ProductType.MATERIAL, formState.productType)
        composeRule.onNodeWithTag("t05_form_material_cat_dropdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pilih jenis bahan").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Satuan: mengikuti jenis bahan").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Harga Jual (Rp)").performScrollTo().assertIsDisplayed()

        // Open Jenis Bahan dropdown -> verify all 5 material categories appear WITHOUT (ML)/(PCS) suffixes
        composeRule.onNodeWithTag("t05_form_material_cat_dropdown").performScrollTo().performClick()
        composeRule.onNodeWithTag("t05_form_material_cat_alcohol").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_material_cat_dpg").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_material_cat_fixative").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_material_cat_metanol").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_material_cat_other").assertIsDisplayed()
        composeRule.onAllNodesWithText("Alkohol (ML)").assertCountEquals(0)
        composeRule.onAllNodesWithText("DPG (ML)").assertCountEquals(0)
        composeRule.onAllNodesWithText("Fixative (ML)").assertCountEquals(0)
        composeRule.onAllNodesWithText("Metanol (ML)").assertCountEquals(0)
        composeRule.onAllNodesWithText("Lainnya (PCS)").assertCountEquals(0)

        // Select Metanol -> closes dropdown, shows Metanol, Satuan: ml, Harga Jual per ml (Rp)
        composeRule.onNodeWithTag("t05_form_material_cat_metanol").performClick()
        assertEquals(InventoryCategory.METANOL, formState.inventoryCategory)
        assertEquals(UnitType.ML, formState.inventoryCategory.defaultUnitType)
        composeRule.onAllNodesWithTag("t05_form_material_cat_alcohol").assertCountEquals(0)
        composeRule.onNodeWithText("Metanol").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Satuan: ml").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Harga Jual per ml (Rp)").performScrollTo().assertIsDisplayed()

        // Select Lainnya -> closes dropdown, switches unit to pcs and price label to pcs
        composeRule.onNodeWithTag("t05_form_material_cat_dropdown").performScrollTo().performClick()
        composeRule.onNodeWithTag("t05_form_material_cat_other").performClick()
        assertEquals(InventoryCategory.OTHER, formState.inventoryCategory)
        assertEquals(UnitType.UNIT, formState.inventoryCategory.defaultUnitType)
        composeRule.onAllNodesWithTag("t05_form_material_cat_dpg").assertCountEquals(0)
        composeRule.onNodeWithText("Lainnya").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Satuan: pcs").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Harga Jual per pcs (Rp)").performScrollTo().assertIsDisplayed()

        // Select Alkohol, DPG, Fixative in turn and verify Satuan: ml + Harga Jual per ml (Rp)
        listOf(
            InventoryCategory.ALCOHOL to "Alkohol",
            InventoryCategory.DPG to "DPG",
            InventoryCategory.FIXATIVE to "Fixative"
        ).forEach { (cat, label) ->
            composeRule.onNodeWithTag("t05_form_material_cat_dropdown").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_material_cat_${cat.name.lowercase()}").performClick()
            assertEquals(cat, formState.inventoryCategory)
            assertEquals(UnitType.ML, cat.defaultUnitType)
            composeRule.onNodeWithText(label).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Satuan: ml").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Harga Jual per ml (Rp)").performScrollTo().assertIsDisplayed()
        }

        // Select Bibit Parfum -> unit ml, fragrance fields shown again
        composeRule.onNodeWithTag("t05_form_type_dropdown").performScrollTo().performClick()
        composeRule.onNodeWithTag("t05_form_type_seed").performClick()
        assertEquals(ProductType.SEED, formState.productType)
        composeRule.onNodeWithText("Satuan: ml").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_gender_input").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun catalogItemFormDialog_validatesUnselectedMaterialCategoryDuplicateNameAndSavesEmptyZeroPositivePrices() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
        val now = 1_798_000_000_000L
        try {
            runBlocking {
                val coreDao = database.tenantCoreDao()
                coreDao.insertTenant(
                    TenantEntity(
                        ownerSession.tenantId.value,
                        "TK-UI",
                        "Toko Wangi",
                        "Pemilik",
                        "0812",
                        TenantStatus.ACTIVE,
                        now,
                        now,
                        now
                    )
                )
                coreDao.insertUser(
                    AppUserEntity(
                        ownerSession.userId.value,
                        ownerSession.tenantId.value,
                        "Owner",
                        UserRole.OWNER,
                        1,
                        now,
                        now
                    )
                )
            }

            val clock = ClockProvider { now }
            val catalogRepo = RoomCatalogPricingRepository(database)
            val recipeRepo = RoomRecipeUsageRepository(database)
            val vm = T05ViewModel(
                deps = T05Dependencies(
                    searchCatalogUseCase = SearchCatalogUseCase(catalogRepo),
                    getCatalogItemDetailUseCase = GetCatalogItemDetailUseCase(catalogRepo),
                    listInventoryItemsUseCase = ListInventoryItemsUseCase(catalogRepo),
                    createLocalCatalogItemUseCase = CreateLocalCatalogItemUseCase(catalogRepo, clock),
                    updateLocalCatalogItemUseCase = UpdateLocalCatalogItemUseCase(catalogRepo, clock),
                    setCatalogItemActiveUseCase = SetCatalogItemActiveUseCase(catalogRepo, clock),
                    deleteCatalogItemUseCase = DeleteCatalogItemUseCase(catalogRepo, clock),
                    manageProductAliasesUseCase = ManageProductAliasesUseCase(catalogRepo, clock),
                    setItemSellPriceUseCase = SetItemSellPriceUseCase(catalogRepo, catalogRepo, clock),
                    getSellingPriceUseCase = GetSellingPriceUseCase(catalogRepo),
                    createRecipeUseCase = CreateRecipeUseCase(catalogRepo, recipeRepo, clock),
                    updateRecipeUseCase = UpdateRecipeUseCase(catalogRepo, recipeRepo, clock),
                    setRecipeActiveUseCase = SetRecipeActiveUseCase(recipeRepo, clock),
                    getRecipesUseCase = GetRecipesUseCase(recipeRepo),
                    calculateRefillCompositionPreviewUseCase = CalculateRefillCompositionPreviewUseCase(
                        catalogRepo,
                        catalogRepo,
                        recipeRepo
                    )
                ),
                session = ownerSession,
                storeName = "Toko Wangi",
                ioDispatcher = Dispatchers.Unconfined
            )

            fun drain(condition: ((T05UiState) -> Boolean)? = null) {
                val looper = Shadows.shadowOf(Looper.getMainLooper())
                val deadline = System.currentTimeMillis() + 5_000L
                while (System.currentTimeMillis() < deadline) {
                    looper.idle()
                    val s = vm.uiState.value
                    if (!s.isLoading && !s.isSubmitting && (condition == null || condition(s))) {
                        looper.idle()
                        return
                    }
                    Thread.sleep(10)
                }
                looper.idle()
            }

            drain()
            composeRule.setContent {
                PosParfumTheme {
                    val uiState by vm.uiState.collectAsState()
                    if (uiState.showCatalogForm) {
                        CatalogItemFormDialog(
                            form = uiState.catalogForm,
                            isSubmitting = uiState.isSubmitting,
                            onUpdateForm = vm::updateCatalogForm,
                            onSubmit = vm::submitCatalogForm,
                            onDismiss = vm::closeCatalogForm
                        )
                    }
                }
            }

            // 1. Open form, select MATERIAL without selecting Jenis Bahan -> submit rejected cleanly
            vm.openCreateCatalogForm()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("t05_form_type_dropdown").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_type_material").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals(ProductType.MATERIAL, vm.uiState.value.catalogForm.productType)
            composeRule.onNodeWithTag("t05_form_product_name_input").performScrollTo().performTextInput("Alkohol 96%")
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("t05_form_save_button").performClick()
            composeRule.waitForIdle()
            assertTrue(vm.uiState.value.showCatalogForm)
            assertEquals(
                "Expected inventory_category error, actual form=${vm.uiState.value.catalogForm}, isSubmitting=${vm.uiState.value.isSubmitting}, banner=${vm.uiState.value.banner}",
                "Jenis bahan wajib dipilih.",
                vm.uiState.value.catalogForm.fieldErrors["inventory_category"]
            )
            composeRule.onNodeWithTag("t05_form_material_cat_dropdown").performScrollTo()
            composeRule.onNodeWithText("Jenis bahan wajib dipilih.", useUnmergedTree = true).assertIsDisplayed()

            // 2. Select Alkohol (ML), leave price empty -> saves as unpriced (null)
            composeRule.onNodeWithTag("t05_form_material_cat_dropdown").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_material_cat_alcohol").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_save_button").performClick()
            drain { !it.showCatalogForm && it.catalogItems.size == 1 }
            val alcoholItem = vm.uiState.value.catalogItems.firstOrNull { it.productName == "Alkohol 96%" }
                ?: error("Missing Alkohol 96%; items=${vm.uiState.value.catalogItems.map { it.productName }}, banner=${vm.uiState.value.banner}")
            assertEquals(InventoryCategory.ALCOHOL, alcoholItem.linkedInventoryCategory)
            assertEquals(UnitType.ML, alcoholItem.unitType)
            assertNull(alcoholItem.activeSellPrice)

            // 3. Attempt duplicate Alkohol name ("Alkohol 96%") -> rejected cleanly inside dialog
            vm.openCreateCatalogForm()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("t05_form_type_dropdown").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_type_material").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_material_cat_dropdown").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_material_cat_alcohol").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_product_name_input").performScrollTo().performTextInput("Alkohol 96%")
            composeRule.onNodeWithTag("t05_form_save_button").performClick()
            drain { !it.isSubmitting }
            composeRule.waitForIdle()
            assertTrue(vm.uiState.value.showCatalogForm)
            assertTrue(
                vm.uiState.value.catalogForm.fieldErrors["product_name"]?.contains("sudah tersedia") == true
            )
            composeRule.onNodeWithText("sudah tersedia", substring = true, useUnmergedTree = true)
                .performScrollTo()
                .assertIsDisplayed()

            // 4. Switch to DPG (ML) with price 0 (gratis) -> saves with Rp 0
            composeRule.onNodeWithTag("t05_form_material_cat_dropdown").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_material_cat_dpg").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_product_name_input").performScrollTo()
            vm.updateCatalogForm { it.copy(productName = "DPG Murni", fieldErrors = emptyMap()) }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("t05_form_initial_price_input").performScrollTo().performTextInput("0")
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("t05_form_save_button").performClick()
            drain { !it.showCatalogForm && it.catalogItems.size == 2 }
            val dpgItem = vm.uiState.value.catalogItems.firstOrNull { it.productName == "DPG Murni" }
                ?: error("Missing DPG Murni; showForm=${vm.uiState.value.showCatalogForm}, form=${vm.uiState.value.catalogForm}, items=${vm.uiState.value.catalogItems.map { it.productName }}, banner=${vm.uiState.value.banner}")
            assertEquals(InventoryCategory.DPG, dpgItem.linkedInventoryCategory)
            assertEquals(UnitType.ML, dpgItem.unitType)
            assertEquals(0L, dpgItem.activeSellPrice?.amount)

            // 5. Switch to Lainnya (PCS) with positive price 15000 -> saves with pcs and Rp 15.000
            vm.openCreateCatalogForm()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("t05_form_type_dropdown").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_type_material").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_material_cat_dropdown").performScrollTo().performClick()
            composeRule.onNodeWithTag("t05_form_material_cat_other").performScrollTo().performClick()
            composeRule.onNodeWithText("Harga Jual per pcs (Rp)").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("t05_form_product_name_input").performScrollTo().performTextInput("Pipet Plastik")
            composeRule.onNodeWithTag("t05_form_initial_price_input").performScrollTo().performTextInput("15000")
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("t05_form_save_button").performClick()
            drain { !it.showCatalogForm && it.catalogItems.size == 3 }
            assertFalse(
                "Step 5 form still open: form=${vm.uiState.value.catalogForm}, banner=${vm.uiState.value.banner}, items=${vm.uiState.value.catalogItems.map { it.productName }}",
                vm.uiState.value.showCatalogForm
            )
            val otherItem = vm.uiState.value.catalogItems.firstOrNull { it.productName == "Pipet Plastik" }
                ?: error("Missing Pipet Plastik; items=${vm.uiState.value.catalogItems.map { "${it.productName}:${it.linkedInventoryCategory}:${it.unitType}:${it.activeSellPrice?.amount}" }}, banner=${vm.uiState.value.banner}")
            assertEquals(InventoryCategory.OTHER, otherItem.linkedInventoryCategory)
            assertEquals(UnitType.UNIT, otherItem.unitType)
            assertEquals(15_000L, otherItem.activeSellPrice?.amount)
            assertFalse(vm.uiState.value.showCatalogForm)
        } finally {
            database.close()
        }
    }

    @Test
    fun catalogDetailPane_hidesRefillSimulationAndPreservesIdentityAndOperationalInfo() {
        val now = 1_798_000_000_000L
        val detail = CatalogItemDetail(
            product = ProductCatalogRecord(
                id = ProductId("seed-1"),
                tenantId = ownerSession.tenantId,
                productType = ProductType.SEED,
                productName = "Oud Royal",
                brand = "Al Haramain",
                isActive = true,
                createdAtEpochMillis = now,
                updatedAtEpochMillis = now
            ),
            fragranceProfile = LocalFragranceProfileRecord(
                id = "prof-1",
                tenantId = ownerSession.tenantId,
                productId = ProductId("seed-1"),
                localDisplayName = null,
                localAlias = null,
                releaseYear = 2024,
                gender = "Unisex",
                fragranceFamily = "Oriental Woody",
                topNotes = "Saffron",
                middleNotes = "Oud",
                baseNotes = "Amber",
                overallNotes = "Warm woody oud",
                seasonRecommendation = "Musim Dingin",
                timeOfDayRecommendation = "Malam Hari",
                isActive = true
            ),
            aliases = emptyList(),
            linkedInventoryItem = null,
            activePricing = null,
            pricingHistory = emptyList(),
            isUsedInTransactions = false
        )

        composeRule.setContent {
            PosParfumTheme {
                CatalogDetailPane(
                    detail = detail,
                    state = T05UiState(
                        session = ownerSession,
                        storeName = "Toko Wangi",
                        selectedDetail = detail
                    ),
                    inventoryBalance = null,
                    onBack = {},
                    onOpenEdit = {},
                    onOpenPriceEditor = {},
                    onToggleActive = {},
                    onAttemptDelete = {},
                    onSelectPreviewRecipe = {},
                    onSetPureSeedMode = {},
                    onUpdateCapacityMl = {},
                    onUpdateActualFillMl = {}
                )
            }
        }

        // Core detail sections remain visible
        composeRule.onNodeWithTag("t05_detail_identity_section").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_detail_operational_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Saffron").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Warm woody oud").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Atur Harga Jual").performScrollTo().assertIsDisplayed()

        // Refill dosing simulation section and inputs must NOT appear
        composeRule.onAllNodesWithText("Simulasi Takaran Refill & Bibit Murni").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t05_preview_mode_recipe").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t05_preview_mode_pure").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t05_capacity_ml_input").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t05_actual_fill_ml_input").assertCountEquals(0)
    }
}
