package com.sumberbarokah.posparfumrefill.presentation.t08

import android.os.Looper
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogItemDetail
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogRepository
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchFilter
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.catalog.EnsureFixedMaterialsResult
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.LocalFragranceProfileRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductAliasRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductCatalogRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.SearchCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.ApplicableDiscountEvaluation
import com.sumberbarokah.posparfumrefill.domain.discount.CalculateApplicableDiscountUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.CreateDiscountPolicyInput
import com.sumberbarokah.posparfumrefill.domain.discount.CreateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.DeactivateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountApplicationRecord
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountConditions
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountPolicyRecord
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountRepository
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountTargetScope
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.discount.ListDiscountPoliciesUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.UpdateDiscountPolicyInput
import com.sumberbarokah.posparfumrefill.domain.discount.UpdateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.pricing.ItemPricingRecord
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T08DiscountOwnerUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val tenantId = TenantId("tenant-t08-ui")
    private val now = 1_760_000_000_000L
    private val clock = ClockProvider { now }
    private val zoneId = ZoneId.of("Asia/Jakarta")

    private val ownerSession = SessionContext(
        tenantId = tenantId,
        userId = UserId("owner-1"),
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-t08"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private val fixedPolicy = DiscountPolicyRecord(
        id = "disc-1",
        tenantId = tenantId,
        name = "Diskon Akhir Pekan",
        discountType = DiscountType.FIXED,
        value = 5_000L,
        conditions = DiscountConditions(scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS),
        conditionsJson = """{"scope":"ALL_SUPPORTED_ITEMS","target_product_ids":[]}""",
        startsAtEpochMillis = now,
        endsAtEpochMillis = null,
        isActive = true,
        createdBy = UserId("owner-1"),
        createdAtEpochMillis = now
    )

    private val percentagePolicy = DiscountPolicyRecord(
        id = "disc-2",
        tenantId = tenantId,
        name = "Promo Member Oud",
        discountType = DiscountType.PERCENTAGE,
        value = 15L,
        conditions = DiscountConditions(
            scope = DiscountTargetScope.SELECTED_PRODUCTS,
            targetProductIds = setOf(ProductId("p-1"), ProductId("p-2"))
        ),
        conditionsJson = """{"scope":"SELECTED_PRODUCTS","target_product_ids":["p-1","p-2"]}""",
        startsAtEpochMillis = now,
        endsAtEpochMillis = now + 7L * 24L * 3600L * 1000L,
        isActive = true,
        createdBy = UserId("owner-1"),
        createdAtEpochMillis = now
    )

    @Test
    fun ownerScreen_emptyStateShowsCleanCopyActionAndHidesManualRefresh() {
        composeRule.setContent {
            PosParfumTheme {
                DiscountPolicyOwnerScreen(
                    state = T08UiState(session = ownerSession, policies = emptyList()),
                    isWide = false,
                    onOpenCreate = {},
                    onOpenEdit = {},
                    onDeactivate = {},
                    onDismissBanner = {},
                    onUpdateForm = {},
                    onToggleTargetProduct = {},
                    onSetHasNoEndDate = {},
                    onApplyEndDatePresetDays = {},
                    onSubmitForm = {},
                    onCloseForm = {}
                )
            }
        }

        composeRule.onNodeWithTag("t08_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("Belum Ada Aturan Diskon").assertIsDisplayed()
        composeRule.onNodeWithText("+ Buat Aturan Diskon").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t08_create_policy_button").assertCountEquals(1)
        composeRule.onAllNodesWithTag("t08_refresh_button").assertCountEquals(0)
        composeRule.onAllNodesWithText("policy", substring = true, ignoreCase = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("stacking", substring = true, ignoreCase = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("(OWNER)", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun ownerScreen_policyCardsShowIndonesianLabelsAndScopes() {
        composeRule.setContent {
            PosParfumTheme {
                DiscountPolicyOwnerScreen(
                    state = T08UiState(
                        session = ownerSession,
                        policies = listOf(fixedPolicy, percentagePolicy)
                    ),
                    isWide = false,
                    onOpenCreate = {},
                    onOpenEdit = {},
                    onDeactivate = {},
                    onDismissBanner = {},
                    onUpdateForm = {},
                    onToggleTargetProduct = {},
                    onSetHasNoEndDate = {},
                    onApplyEndDatePresetDays = {},
                    onSubmitForm = {},
                    onCloseForm = {}
                )
            }
        }

        composeRule.onNodeWithTag("t08_create_policy_button").assertIsDisplayed()
        composeRule.onNodeWithText("Buat Aturan Diskon").assertIsDisplayed()
        composeRule.onNodeWithTag("t08_policy_card_disc-1").assertIsDisplayed()
        composeRule.onNodeWithText("Nominal Tetap", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Produk: Semua Produk").assertIsDisplayed()
        composeRule.onNodeWithText("Tanpa Batas Waktu", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("t08_policy_card_disc-2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("15% • Persentase").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Produk: 2 Produk Tertentu").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun formDialog_rendersFourSectionsAndExclusiveValidityToggle() {
        composeRule.setContent {
            PosParfumTheme {
                DiscountPolicyFormDialog(
                    form = DiscountPolicyFormState(
                        name = "Diskon Lebaran",
                        startDateRaw = "2026-03-01",
                        hasNoEndDate = true
                    ),
                    targetOptions = emptyList(),
                    onUpdateForm = {},
                    onToggleTargetProduct = {},
                    onSetHasNoEndDate = {},
                    onApplyEndDatePresetDays = {},
                    onSubmit = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("Buat Aturan Diskon").assertIsDisplayed()
        composeRule.onNodeWithText("Nama Aturan Diskon").assertIsDisplayed()
        composeRule.onNodeWithText("Jenis Diskon").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Nominal Tetap").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Persentase").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Besar Potongan").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Masa Berlaku").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t08_form_no_end_date_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t08_form_with_end_date_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Produk yang Mendapat Diskon").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Semua Produk").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Produk Tertentu").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("t08_form_end_date_input").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t08_form_preset_7d").assertCountEquals(0)
    }

    @Test
    fun formDialog_withEndDateShowsInputAndPresets() {
        composeRule.setContent {
            PosParfumTheme {
                DiscountPolicyFormDialog(
                    form = DiscountPolicyFormState(
                        startDateRaw = "2026-03-01",
                        endDateRaw = "2026-03-08",
                        hasNoEndDate = false
                    ),
                    targetOptions = emptyList(),
                    onUpdateForm = {},
                    onToggleTargetProduct = {},
                    onSetHasNoEndDate = {},
                    onApplyEndDatePresetDays = {},
                    onSubmit = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("t08_form_end_date_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t08_form_preset_7d").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t08_form_preset_14d").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t08_form_preset_30d").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun viewModel_validityHelpersAndErrorResilientAutoReloadWorkAsExpected() {
        var failPolicies = false
        val fakeDiscountRepo = object : DiscountRepository {
            override suspend fun getAllPolicies(tenantId: TenantId): DomainResult<List<DiscountPolicyRecord>> {
                return if (failPolicies) {
                    DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Koneksi database gagal."
                    )
                } else {
                    DomainResult.Success(listOf(fixedPolicy))
                }
            }

            override suspend fun getActivePolicies(tenantId: TenantId) =
                DomainResult.Success(listOf(fixedPolicy))

            override suspend fun getPolicyById(tenantId: TenantId, policyId: String) =
                DomainResult.Success(fixedPolicy.takeIf { it.id == policyId })

            override suspend fun createPolicyAtomic(
                tenantId: TenantId,
                actorUserId: UserId,
                input: CreateDiscountPolicyInput,
                conditionsJson: String,
                nowEpochMillis: Long,
                newPolicyId: String
            ): DomainResult<DiscountPolicyRecord> = DomainResult.Success(fixedPolicy)

            override suspend fun updatePolicyAtomic(
                tenantId: TenantId,
                actorUserId: UserId,
                input: UpdateDiscountPolicyInput,
                conditionsJson: String,
                nowEpochMillis: Long
            ): DomainResult<DiscountPolicyRecord> = DomainResult.Success(fixedPolicy)

            override suspend fun deactivatePolicyAtomic(
                tenantId: TenantId,
                actorUserId: UserId,
                policyId: String,
                nowEpochMillis: Long
            ): DomainResult<DiscountPolicyRecord> = DomainResult.Success(fixedPolicy.copy(isActive = false))

            override suspend fun recordDiscountApplication(
                tenantId: TenantId,
                transactionId: String,
                evaluation: ApplicableDiscountEvaluation,
                nowEpochMillis: Long,
                newApplicationId: String
            ): DomainResult<DiscountApplicationRecord> = DomainResult.Failure(ErrorCode.VALIDATION_ERROR, "unused")

            override suspend fun getApplicationsByTransaction(
                tenantId: TenantId,
                transactionId: String
            ): DomainResult<List<DiscountApplicationRecord>> = DomainResult.Success(emptyList())
        }

        val fakeCatalogRepo = object : CatalogRepository {
            override suspend fun searchCatalog(tenantId: TenantId, filter: CatalogSearchFilter): List<CatalogSearchItem> = emptyList()
            override suspend fun getCatalogItemDetail(tenantId: TenantId, productId: ProductId, includePricingHistory: Boolean): CatalogItemDetail? = null
            override suspend fun listInventoryItems(tenantId: TenantId, includeInactive: Boolean, onlyRecipeComponents: Boolean, categories: Set<InventoryCategory>): List<InventoryItemRecord> = emptyList()
            override suspend fun getInventoryItem(tenantId: TenantId, inventoryItemId: InventoryItemId): InventoryItemRecord? = null
            override suspend fun isProductUsedInTransactions(tenantId: TenantId, productId: ProductId): Boolean = false
            override suspend fun createLocalCatalogItemAtomic(product: ProductCatalogRecord, fragranceProfile: LocalFragranceProfileRecord?, aliases: List<ProductAliasRecord>, inventoryItem: InventoryItemRecord, initialPricing: ItemPricingRecord?, actorUserId: UserId): DomainResult<CatalogItemDetail> = DomainResult.Failure(ErrorCode.VALIDATION_ERROR, "unused")
            override suspend fun updateLocalCatalogItemAtomic(product: ProductCatalogRecord, fragranceProfile: LocalFragranceProfileRecord?, updatedItemName: String?, actorUserId: UserId): DomainResult<CatalogItemDetail> = DomainResult.Failure(ErrorCode.VALIDATION_ERROR, "unused")
            override suspend fun setCatalogItemActiveAtomic(tenantId: TenantId, productId: ProductId, isActive: Boolean, actorUserId: UserId, updatedAtEpochMillis: Long): DomainResult<CatalogItemDetail> = DomainResult.Failure(ErrorCode.VALIDATION_ERROR, "unused")
            override suspend fun replaceProductAliasesAtomic(tenantId: TenantId, productId: ProductId, aliases: List<ProductAliasRecord>, actorUserId: UserId, occurredAtEpochMillis: Long): DomainResult<List<ProductAliasRecord>> = DomainResult.Success(emptyList())
            override suspend fun deleteCatalogItemIfUnusedAtomic(tenantId: TenantId, productId: ProductId, actorUserId: UserId, occurredAtEpochMillis: Long): DomainResult<Unit> = DomainResult.Success(Unit)
            override suspend fun ensureFixedMaterialItemsAtomic(tenantId: TenantId, actorUserId: UserId, occurredAtEpochMillis: Long): DomainResult<EnsureFixedMaterialsResult> = DomainResult.Failure(ErrorCode.VALIDATION_ERROR, "unused")
        }

        val deps = T08Dependencies(
            clockProvider = clock,
            listDiscountPoliciesUseCase = ListDiscountPoliciesUseCase(fakeDiscountRepo),
            createDiscountPolicyUseCase = CreateDiscountPolicyUseCase(fakeDiscountRepo, clock),
            updateDiscountPolicyUseCase = UpdateDiscountPolicyUseCase(fakeDiscountRepo, clock),
            deactivateDiscountPolicyUseCase = DeactivateDiscountPolicyUseCase(fakeDiscountRepo, clock),
            calculateApplicableDiscountUseCase = CalculateApplicableDiscountUseCase(fakeDiscountRepo, clock),
            searchCatalogUseCase = SearchCatalogUseCase(fakeCatalogRepo)
        )

        val vm = T08DiscountViewModel(deps, ownerSession, zoneId)
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline && vm.uiState.value.policies.isEmpty()) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertEquals(1, vm.uiState.value.policies.size)
        assertFalse(vm.uiState.value.isLoading)

        vm.openCreateForm()
        assertTrue(vm.uiState.value.form.hasNoEndDate)
        vm.updateForm { it.copy(startDateRaw = "2026-03-01") }
        vm.setHasNoEndDate(false)
        assertFalse(vm.uiState.value.form.hasNoEndDate)
        assertEquals("2026-03-08", vm.uiState.value.form.endDateRaw)

        vm.applyEndDatePresetDays(14L)
        assertFalse(vm.uiState.value.form.hasNoEndDate)
        assertEquals("2026-03-15", vm.uiState.value.form.endDateRaw)

        vm.setHasNoEndDate(true)
        assertTrue(vm.uiState.value.form.hasNoEndDate)
        assertEquals("", vm.uiState.value.form.endDateRaw)

        // Reload failure retains existing policies and does not flicker isLoading
        failPolicies = true
        vm.loadOwnerData()
        assertFalse(vm.uiState.value.isLoading)
        val errDeadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < errDeadline && vm.uiState.value.banner == null) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertEquals(1, vm.uiState.value.policies.size)
        assertEquals(MessageSeverity.ERROR, vm.uiState.value.banner?.severity)
    }
}
