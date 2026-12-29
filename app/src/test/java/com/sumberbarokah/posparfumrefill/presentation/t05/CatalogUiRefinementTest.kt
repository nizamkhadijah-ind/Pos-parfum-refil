package com.sumberbarokah.posparfumrefill.presentation.t05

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
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
            activeEntitlements = setOf("CENTRAL_CATALOG"),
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
    fun catalogItemFormDialog_usesDropdownWithSixProductTypes_autoUnit_andConditionalFields() {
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

        // Dropdown exists and default FRAGRANCE shows ml + fragrance fields
        composeRule.onNodeWithTag("t05_form_type_dropdown").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_auto_unit_label").assertIsDisplayed()
        composeRule.onNodeWithText("Satuan otomatis: ml").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_gender_input").performScrollTo().assertIsDisplayed()

        // Open dropdown: verify all 6 official ProductType entries appear
        composeRule.onNodeWithTag("t05_form_type_dropdown").performScrollTo().performClick()
        composeRule.onNodeWithTag("t05_form_type_fragrance").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_type_seed").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_type_bottle").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_type_perfume_bag").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_type_accessory").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_type_material").assertIsDisplayed()
        // "Lainnya" is NOT a ProductType (it lives under MATERIAL subcategories)
        composeRule.onAllNodesWithTag("t05_form_type_other").assertCountEquals(0)
        composeRule.onAllNodesWithText("Lainnya").assertCountEquals(0)

        // Select Botol -> unit pcs, fragrance fields hidden
        composeRule.onNodeWithTag("t05_form_type_bottle").performClick()
        assertEquals(ProductType.BOTTLE, formState.productType)
        composeRule.onNodeWithText("Satuan otomatis: pcs").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t05_form_gender_input").assertCountEquals(0)

        // Select Bahan Campuran -> material subcategories including Lainnya appear
        composeRule.onNodeWithTag("t05_form_type_dropdown").performScrollTo().performClick()
        composeRule.onNodeWithTag("t05_form_type_material").performClick()
        assertEquals(ProductType.MATERIAL, formState.productType)
        composeRule.onNodeWithTag("t05_form_material_cat_alcohol").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_material_cat_dpg").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_material_cat_fixative").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_material_cat_metanol").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_material_cat_other").assertIsDisplayed()
        composeRule.onNodeWithText("Satuan otomatis: ml").assertIsDisplayed()

        // Selecting Lainnya subcategory switches automatic unit to pcs
        composeRule.onNodeWithTag("t05_form_material_cat_other").performClick()
        assertEquals(InventoryCategory.OTHER, formState.inventoryCategory)
        composeRule.onNodeWithText("Satuan otomatis: pcs").assertIsDisplayed()

        // Select Bibit Parfum -> unit ml, fragrance fields shown again
        composeRule.onNodeWithTag("t05_form_type_dropdown").performScrollTo().performClick()
        composeRule.onNodeWithTag("t05_form_type_seed").performClick()
        assertEquals(ProductType.SEED, formState.productType)
        composeRule.onNodeWithText("Satuan otomatis: ml").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_form_gender_input").performScrollTo().assertIsDisplayed()
    }
}
