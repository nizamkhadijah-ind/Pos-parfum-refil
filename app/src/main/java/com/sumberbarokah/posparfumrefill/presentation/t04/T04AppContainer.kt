package com.sumberbarokah.posparfumrefill.presentation.t04

import android.content.Context
import com.sumberbarokah.posparfumrefill.BuildConfig
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.repository.RoomAuthRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCartRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCashSessionRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCatalogPricingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCheckoutRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCustomerRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomDashboardSalesReadRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomDiscountRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomInstallationStore
import com.sumberbarokah.posparfumrefill.data.repository.RoomInventoryReadRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomLicenseRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomMethanolWashConfigRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomPurchaseCorrectionRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomPurchaseReceivingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomRecipeUsageRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomStockAdjustmentRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomTenantRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomUserManagementRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.SingleUseBootstrapAuthorizer
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.GetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.ListCartCatalogOptionsUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.RemoveCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetCartLineMethanolWashUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.UpdateCartLineQuantityUseCase
import com.sumberbarokah.posparfumrefill.presentation.t07.T07Dependencies
import com.sumberbarokah.posparfumrefill.domain.discount.CalculateApplicableDiscountUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.CreateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.DeactivateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.ListDiscountPoliciesUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.UpdateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.presentation.t08.T08Dependencies
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.GetOpenCheckoutAttemptUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.ReconcileCheckoutAttemptUseCase
import com.sumberbarokah.posparfumrefill.presentation.t09.T09Dependencies
import com.sumberbarokah.posparfumrefill.domain.cash.CloseCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.GetActiveCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.GetCashSessionSummaryUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.ListCashSessionsUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.RecordOwnerCashCorrectionUseCase
import com.sumberbarokah.posparfumrefill.presentation.t10.T10Dependencies
import com.sumberbarokah.posparfumrefill.data.repository.RoomRefundRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomTransactionHistoryRepository
import com.sumberbarokah.posparfumrefill.domain.history.SearchTransactionHistoryUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.GetRefundableTransactionDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.ListOpenCashSessionsForRefundUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.ListSaleTransactionsUseCase
import com.sumberbarokah.posparfumrefill.presentation.t11.T11Dependencies
import com.sumberbarokah.posparfumrefill.data.repository.RoomReceiptRepository
import com.sumberbarokah.posparfumrefill.domain.receipt.ExportReceiptPdfUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.GetReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.PrintReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.ShareReceiptUseCase
import com.sumberbarokah.posparfumrefill.platform.export.ReceiptPdfGenerator
import com.sumberbarokah.posparfumrefill.platform.printing.AndroidBluetoothSppPrinter
import com.sumberbarokah.posparfumrefill.presentation.t12.T12Dependencies
import com.sumberbarokah.posparfumrefill.data.repository.RoomAdvancedReportRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomBasicReportRepository
import com.sumberbarokah.posparfumrefill.domain.report.GetBasicFinancialReportUseCase
import com.sumberbarokah.posparfumrefill.presentation.t14.T14Dependencies
import com.sumberbarokah.posparfumrefill.domain.customer.CreateCustomerUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.GetCustomerDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.LinkAnonymousTransactionUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.ListUnlinkedTransactionsUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.ObserveCustomerDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.ObserveCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.SearchCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.SetCustomerActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.UpdateCustomerUseCase
import com.sumberbarokah.posparfumrefill.presentation.t16.T16Dependencies
import com.sumberbarokah.posparfumrefill.data.repository.RoomPromotionLoyaltyRepository
import com.sumberbarokah.posparfumrefill.domain.promotion.AdjustLoyaltyPointsUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.GetCustomerLoyaltySummaryUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.GetLoyaltyConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.ListPromotionRulesUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.PreviewCheckoutBenefitsUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.RedeemBisiRewardUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.RedeemLoyaltyPointsUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.SavePromotionRuleUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.SetPromotionRuleActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.UpdateLoyaltyConfigUseCase
import com.sumberbarokah.posparfumrefill.presentation.t17.T17Dependencies
import com.sumberbarokah.posparfumrefill.data.repository.RoomNonSaleStockOutRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomStockOpnameRepository
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.ApproveNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.ListNonSaleStockOutsUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RecordNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RejectNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RequestNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.ApproveStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.CancelStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.CompleteStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.CreateStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.GetStockOpnameDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.ListStockOpnamesUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.RejectStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.SaveStockOpnameCountsUseCase
import com.sumberbarokah.posparfumrefill.presentation.t18.T18Dependencies
import com.sumberbarokah.posparfumrefill.data.repository.RoomCustomerImportExportRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCustomerMergeRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCustomerPreferenceRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCustomerSegmentRepository
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.ExecuteCustomerImportUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.ExportCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.GetCustomerImportJobDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.ListCustomerImportJobsUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.ParseCustomerImportFileUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.PreviewCustomerImportUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.RetryFailedImportRowsUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.merge.GetCustomerMergedIntoUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.merge.MergeCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.merge.PreviewCustomerMergeUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.preference.AddCustomerPreferenceUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.preference.DeleteCustomerPreferenceUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.preference.ListCustomerPreferenceProductOptionsUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.preference.ListCustomerPreferencesUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.AddCustomerToSegmentUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CreateCustomerSegmentUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.ListCustomerAssignedSegmentsUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.ListCustomerSegmentsUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.RemoveCustomerFromSegmentUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.SetCustomerSegmentActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.UpdateCustomerSegmentUseCase
import com.sumberbarokah.posparfumrefill.presentation.t19.T19Dependencies
import com.sumberbarokah.posparfumrefill.data.local.knowledge.FragranceKnowledgeDatabaseOpener
import com.sumberbarokah.posparfumrefill.data.repository.RoomBlendAssistantRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomFragranceKnowledgeRepository
import com.sumberbarokah.posparfumrefill.domain.blendassistant.CreateBlendFormulaUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.GetBlendFormulaDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.ListCustomerBlendFormulasUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SaveBlendFormulaVersionUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SearchBlendAromasUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SetBlendFormulaStatusUseCase
import com.sumberbarokah.posparfumrefill.data.local.knowledge.compendium.CompendiumAssetOpener
import com.sumberbarokah.posparfumrefill.data.repository.SqliteLocalFragranceCompendiumRepository
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeRepository
import com.sumberbarokah.posparfumrefill.domain.knowledge.RetrieveT21RawMaterialContextUseCase
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.LocalFragranceCompendiumRepository
import com.sumberbarokah.posparfumrefill.presentation.t21.T21Dependencies
import com.sumberbarokah.posparfumrefill.data.repository.RoomEssentialOilRepository
import com.sumberbarokah.posparfumrefill.domain.essentialoil.AddEssentialOilSafetyReferenceUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilFormulaVersionUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilIngredientUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.GetEssentialOilFormulaDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.GetEssentialOilIngredientDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.GetEssentialOilModuleStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ListEssentialOilFormulasUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ListEssentialOilIngredientsUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ListEssentialOilSafetyReferencesUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.PrepareEssentialOilAiContextUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SaveEssentialOilFormulaUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SetEssentialOilFormulaStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SetEssentialOilModuleEnabledUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.UpdateEssentialOilIngredientUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.UpdateEssentialOilSafetyReferenceUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ValidateEssentialOilFormulaUseCase
import com.sumberbarokah.posparfumrefill.presentation.t22.T22Dependencies
import com.sumberbarokah.posparfumrefill.data.repository.RoomBackupRepository
import com.sumberbarokah.posparfumrefill.domain.backup.CreateManualBackupUseCase
import com.sumberbarokah.posparfumrefill.domain.backup.ExportBackupUseCase
import com.sumberbarokah.posparfumrefill.domain.backup.GetBackupStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.backup.InitializeRecoveryKeyOnceUseCase
import com.sumberbarokah.posparfumrefill.domain.backup.RestoreBackupUseCase
import com.sumberbarokah.posparfumrefill.domain.backup.RestoreValidationReport
import com.sumberbarokah.posparfumrefill.domain.backup.RunAutoBackupIfDueUseCase
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.platform.backup.BackupArchiveCrypto
import com.sumberbarokah.posparfumrefill.platform.backup.BackupIoErrors
import com.sumberbarokah.posparfumrefill.platform.backup.LocalBackupGenerationStore
import com.sumberbarokah.posparfumrefill.platform.backup.NoBackupFileRecoveryKeyEnvelopeStore
import com.sumberbarokah.posparfumrefill.platform.backup.SqlCipherSnapshotBridge
import com.sumberbarokah.posparfumrefill.platform.security.database.DatabaseKeyManager
import com.sumberbarokah.posparfumrefill.platform.security.database.NoBackupFileDatabaseKeyStore
import com.sumberbarokah.posparfumrefill.presentation.t13.T13Dependencies
import android.net.Uri
import android.provider.OpenableColumns
import java.io.IOException
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateAlcoholInventoryItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateMasterInventoryItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.DeleteCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.EnsureFixedMaterialItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.GetCatalogItemDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.GetDashboardSalesSummaryUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ListInventoryItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ManageProductAliasesUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.SearchCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.SetCatalogItemActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.UpdateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetInventoryBalancesUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetInventoryLedgerUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetPurchaseCorrectionHistoryUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetPurchaseDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetStockAdjustmentHistoryUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.ListPurchasesUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.ListSuppliersUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.license.CreateQrLicenseRequestUseCase
import com.sumberbarokah.posparfumrefill.domain.license.PosQrCatalogAssetMetadata
import com.sumberbarokah.posparfumrefill.domain.license.PosQrCatalogMetadataProvider
import com.sumberbarokah.posparfumrefill.domain.license.LicenseRepository
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyRegistry
import com.sumberbarokah.posparfumrefill.domain.license.VerifyAndApplyQrResponseUseCase
import com.sumberbarokah.posparfumrefill.domain.pricing.GetSellingPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.pricing.SetItemSellPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CalculateRefillCompositionPreviewUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.GetRecipesUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.SetRecipeActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.UpdateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceFingerprintProvider
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantUseCase
import com.sumberbarokah.posparfumrefill.domain.tenant.TenantRepository
import com.sumberbarokah.posparfumrefill.domain.tenant.UpdateStoreProfileUseCase
import com.sumberbarokah.posparfumrefill.domain.tenant.ValidateDeviceBindingUseCase
import com.sumberbarokah.posparfumrefill.domain.user.CreateCashierAccountUseCase
import com.sumberbarokah.posparfumrefill.domain.user.ListCashierAccountsUseCase
import com.sumberbarokah.posparfumrefill.domain.user.ResetCashierPinUseCase
import com.sumberbarokah.posparfumrefill.domain.user.SetCashierActiveStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierDisplayNameUseCase
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierPermissionsUseCase
import com.sumberbarokah.posparfumrefill.platform.device.LocalInstallationFingerprintProvider
import com.sumberbarokah.posparfumrefill.platform.device.PosQrDeviceKeyStore
import com.sumberbarokah.posparfumrefill.platform.qr.EcdsaQrSignatureVerifier
import com.sumberbarokah.posparfumrefill.platform.qr.PlatformQrLicenseEnvironment
import com.sumberbarokah.posparfumrefill.platform.qr.QrLicenseDebugBridge
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import com.sumberbarokah.posparfumrefill.platform.security.database.EncryptedDatabaseOpener
import com.sumberbarokah.posparfumrefill.platform.time.SystemMonotonicClockProvider
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Dependencies
import com.sumberbarokah.posparfumrefill.presentation.t05.UserManagementDependencies
import com.sumberbarokah.posparfumrefill.data.repository.AssetCentralCatalogRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomTenantCentralCatalogRepository
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogKeyMaterial
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.EvaluateCentralCatalogAccessUseCase
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.SearchEmbeddedCentralCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.SetCentralCatalogPricesBulkUseCase
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.SetTenantCentralCatalogSelectionUseCase
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.ListUnpricedCentralCatalogItemsUseCase
import com.sumberbarokah.posparfumrefill.platform.centralcatalog.CentralCatalogAssetCrypto
import com.sumberbarokah.posparfumrefill.platform.centralcatalog.KeystoreCentralCatalogKeyStore
import com.sumberbarokah.posparfumrefill.platform.centralcatalog.PosCatalogKeyEnvelopeUnwrapper
import com.sumberbarokah.posparfumrefill.platform.centralcatalog.PlatformCentralCatalogEnvironment
import com.sumberbarokah.posparfumrefill.presentation.t15.T15Dependencies
import java.util.Base64

/**
 * Kontrak dependensi T04 yang disuntikkan ke T04ViewModel (memudahkan pengujian Robolectric).
 */
data class T04Dependencies(
    val productId: String,
    val hasTrustedPublicKey: Boolean,
    val clockProvider: () -> Long,
    val monotonicExpectedWallTimeProvider: () -> Long?,
    val deviceFingerprintProvider: DeviceFingerprintProvider,
    val installationStore: RoomInstallationStore,
    val tenantRepository: TenantRepository,
    val licenseRepository: LicenseRepository,
    val authRepository: RoomAuthRepository,
    val bootstrapAuthorizer: SingleUseBootstrapAuthorizer,
    val registerTenantUseCase: RegisterTenantUseCase,
    val updateStoreProfileUseCase: UpdateStoreProfileUseCase,
    val validateDeviceBindingUseCase: ValidateDeviceBindingUseCase,
    val createQrLicenseRequestUseCase: CreateQrLicenseRequestUseCase,
    val verifyAndApplyQrResponseUseCase: VerifyAndApplyQrResponseUseCase,
    val qrDebugBridge: QrLicenseDebugBridge? = null
)

data class PurchaseCorrectionDependencies(
    val correctPurchaseUseCase: CorrectPurchaseUseCase,
    val getPurchaseCorrectionHistoryUseCase: GetPurchaseCorrectionHistoryUseCase
)

data class StockAdjustmentDependencies(
    val createStockAdjustmentUseCase: CreateStockAdjustmentUseCase,
    val getStockAdjustmentHistoryUseCase: GetStockAdjustmentHistoryUseCase
)

data class T06InventoryDependencies(
    val clockProvider: ClockProvider,
    val listInventoryItemsUseCase: ListInventoryItemsUseCase,
    val listSuppliersUseCase: ListSuppliersUseCase,
    val listPurchasesUseCase: ListPurchasesUseCase,
    val getPurchaseDetailUseCase: GetPurchaseDetailUseCase,
    val recordPurchaseUseCase: RecordPurchaseUseCase,
    val correctPurchaseUseCase: CorrectPurchaseUseCase,
    val getInventoryBalancesUseCase: GetInventoryBalancesUseCase,
    val getInventoryLedgerUseCase: GetInventoryLedgerUseCase,
    val createStockAdjustmentUseCase: CreateStockAdjustmentUseCase,
    val getStockAdjustmentHistoryUseCase: GetStockAdjustmentHistoryUseCase,
    val ensureFixedMaterialItemsUseCase: EnsureFixedMaterialItemsUseCase? = null,
    val createAlcoholInventoryItemUseCase: CreateAlcoholInventoryItemUseCase? = null,
    val createMasterInventoryItemUseCase: CreateMasterInventoryItemUseCase? = null
)

/**
 * Composition root sederhana tanpa framework DI tambahan (sesuai docs/02-ARCHITECTURE.md 3.2).
 *
 * CATATAN KEAMANAN:
 * - Tidak ada private signing key di aplikasi POS.
 * - `TrustedPublicKeyRegistry` sengaja kosong (fail-closed) sampai public key SPKI resmi
 *   dari Platform Administrator App disediakan pada konfigurasi rilis.
 * - Tidak menggunakan `DefaultAuthRepository` in-memory di produksi; menggunakan `RoomAuthRepository`.
 */
class T04AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val databaseOpener = EncryptedDatabaseOpener(appContext)
    private val clock = SystemMonotonicClockProvider()
    private val deviceFingerprintProvider = LocalInstallationFingerprintProvider(appContext)
    private val pinHasher = Pbkdf2PinHasher()
    private val signatureVerifier = EcdsaQrSignatureVerifier()

    // Pada RELEASE, registry tetap kosong (fail-closed) hingga public key SPKI resmi Platform Administrator tersedia.
    // Pada DEBUG, source set `src/debug` menyediakan keypair runtime sementara khusus simulator pengujian.
    private val qrBridge: QrLicenseDebugBridge = PlatformQrLicenseEnvironment.bridge
    private val trustedPublicKeys = TrustedPublicKeyRegistry(entries = qrBridge.trustedPublicKeysForBuild())
    private val hasTrustedPublicKey: Boolean = qrBridge.trustedPublicKeysForBuild().any { !it.revoked }

    private val centralCatalogAssetSource = PlatformCentralCatalogEnvironment.createAssetSource(appContext)
    private val centralCatalogKeyStore = KeystoreCentralCatalogKeyStore(appContext)
    private val centralCatalogDecryptor = CentralCatalogAssetCrypto()
    private val centralCatalogRepo = AssetCentralCatalogRepository(
        assetSource = centralCatalogAssetSource,
        keyStore = centralCatalogKeyStore,
        decryptor = centralCatalogDecryptor
    )
    private val knowledgeDbOpener by lazy { FragranceKnowledgeDatabaseOpener(appContext) }
    private val fragranceKnowledgeRepo: FragranceKnowledgeRepository by lazy {
        RoomFragranceKnowledgeRepository(opener = knowledgeDbOpener)
    }
    private val compendiumAssetOpener by lazy { CompendiumAssetOpener(appContext) }
    private val localFragranceCompendiumRepo: LocalFragranceCompendiumRepository by lazy {
        SqliteLocalFragranceCompendiumRepository(opener = compendiumAssetOpener)
    }

    @Volatile
    private var openDatabase: PosParfumDatabase? = null

    fun openDependencies(): DomainResult<T04Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val bootstrapAuthorizer = SingleUseBootstrapAuthorizer()
        val tenantRepository = RoomTenantRepository(db)
        val licenseRepository = RoomLicenseRepository(db)
        val authRepository = RoomAuthRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock,
            bootstrapAuthorizer = bootstrapAuthorizer
        )
        val installationStore = RoomInstallationStore(db)

        return DomainResult.Success(
            T04Dependencies(
                productId = DEFAULT_PRODUCT_ID,
                hasTrustedPublicKey = hasTrustedPublicKey,
                clockProvider = { clock.nowEpochMillis() },
                monotonicExpectedWallTimeProvider = { clock.expectedWallTimeFromMonotonic() },
                deviceFingerprintProvider = deviceFingerprintProvider,
                installationStore = installationStore,
                tenantRepository = tenantRepository,
                licenseRepository = licenseRepository,
                authRepository = authRepository,
                bootstrapAuthorizer = bootstrapAuthorizer,
                registerTenantUseCase = RegisterTenantUseCase(
                    tenantRepository = tenantRepository,
                    clockProvider = clock
                ),
                updateStoreProfileUseCase = UpdateStoreProfileUseCase(
                    tenantRepository = tenantRepository,
                    clockProvider = clock
                ),
                validateDeviceBindingUseCase = ValidateDeviceBindingUseCase(
                    tenantRepository = tenantRepository,
                    deviceFingerprintProvider = deviceFingerprintProvider
                ),
                createQrLicenseRequestUseCase = CreateQrLicenseRequestUseCase(
                    productId = DEFAULT_PRODUCT_ID,
                    licenseRepository = licenseRepository,
                    deviceFingerprintProvider = deviceFingerprintProvider,
                    clockProvider = clock,
                    deviceKeyProvider = PosQrDeviceKeyStore.createIfSupported(),
                    catalogMetadataProvider = PosQrCatalogMetadataProvider {
                        when (val metadata = centralCatalogAssetSource.readMetadata()) {
                            is DomainResult.Success -> DomainResult.Success(
                                PosQrCatalogAssetMetadata(
                                    catalogVersion = metadata.data.catalogVersion,
                                    catalogAssetSha256 = metadata.data.ciphertextSha256,
                                ),
                            )
                            is DomainResult.Failure -> DomainResult.Failure(
                                code = ErrorCode.CATALOG_ASSET_CORRUPT,
                                safeMessage = metadata.safeMessage,
                                retryable = false,
                            )
                        }
                    },
                    requireDeviceV2 = !BuildConfig.DEBUG
                ),
                verifyAndApplyQrResponseUseCase = VerifyAndApplyQrResponseUseCase(
                    expectedProductId = DEFAULT_PRODUCT_ID,
                    publicKeyRegistry = trustedPublicKeys,
                    signatureVerifier = signatureVerifier,
                    licenseRepository = licenseRepository,
                    clockProvider = clock,
                    onVerifiedCatalogKeyMaterial = { tenantId, hasCatalogEntitlement, catalogVersion, assetSha256, catalogKeyB64 ->
                        if (!hasCatalogEntitlement) {
                            centralCatalogRepo.clearMemoryCache()
                            centralCatalogKeyStore.clearKey(tenantId)
                            DomainResult.Success(Unit)
                        } else {
                            if (catalogVersion.isNullOrBlank() ||
                                assetSha256.isNullOrBlank() ||
                                catalogKeyB64.isNullOrBlank()
                            ) {
                                DomainResult.Failure(
                                    code = ErrorCode.CATALOG_ASSET_CORRUPT,
                                    safeMessage = "Data kunci katalog pusat pada QR tidak lengkap.",
                                    retryable = false
                                )
                            } else {
                                val keyBytes = try {
                                    Base64.getDecoder().decode(catalogKeyB64)
                                } catch (_: IllegalArgumentException) {
                                    null
                                }
                                if (keyBytes == null || keyBytes.size != 32) {
                                    DomainResult.Failure(
                                        code = ErrorCode.CATALOG_ASSET_CORRUPT,
                                        safeMessage = "Kunci katalog pusat pada QR tidak valid.",
                                        retryable = false
                                    )
                                } else {
                                    val material = CentralCatalogKeyMaterial(
                                        tenantId = tenantId,
                                        catalogVersion = catalogVersion,
                                        assetSha256 = assetSha256,
                                        keyBytes = keyBytes
                                    )
                                    try {
                                        centralCatalogKeyStore.saveKey(material).also {
                                            centralCatalogRepo.clearMemoryCache()
                                        }
                                    } finally {
                                        material.wipe()
                                    }
                                }
                            }
                        }
                    },
                    onVerifiedCatalogKeyEnvelope = { envelope, pendingRequest ->
                        val deviceKeyStore = PosQrDeviceKeyStore.createIfSupported()
                        if (deviceKeyStore == null) {
                            DomainResult.Failure(
                                code = ErrorCode.CATALOG_ASSET_CORRUPT,
                                safeMessage = "Android Keystore ECDH tidak tersedia pada perangkat ini.",
                                retryable = false,
                            )
                        } else {
                            PosCatalogKeyEnvelopeUnwrapper(deviceKeyStore).unwrap(envelope, pendingRequest)
                        }
                    },
                    onQrRequestCompleted = { pendingRequest ->
                        PosQrDeviceKeyStore.createIfSupported()
                            ?.deleteRequestEcdhKeyPair(pendingRequest.requestId)
                    },
                    allowLegacyPlaintextCatalogKey = BuildConfig.DEBUG
                ),
                qrDebugBridge = qrBridge
            )
        )
    }

    fun openT05Dependencies(): DomainResult<T05Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val catalogPricingRepo = RoomCatalogPricingRepository(db)
        val recipeUsageRepo = RoomRecipeUsageRepository(db)
        val dashboardSalesRepo = RoomDashboardSalesReadRepository(db)

        return DomainResult.Success(
            T05Dependencies(
                searchCatalogUseCase = SearchCatalogUseCase(catalogPricingRepo),
                getCatalogItemDetailUseCase = GetCatalogItemDetailUseCase(catalogPricingRepo),
                listInventoryItemsUseCase = ListInventoryItemsUseCase(catalogPricingRepo),
                createLocalCatalogItemUseCase = CreateLocalCatalogItemUseCase(catalogPricingRepo, clock),
                updateLocalCatalogItemUseCase = UpdateLocalCatalogItemUseCase(catalogPricingRepo, clock),
                setCatalogItemActiveUseCase = SetCatalogItemActiveUseCase(catalogPricingRepo, clock),
                deleteCatalogItemUseCase = DeleteCatalogItemUseCase(catalogPricingRepo, clock),
                manageProductAliasesUseCase = ManageProductAliasesUseCase(catalogPricingRepo, clock),
                setItemSellPriceUseCase = SetItemSellPriceUseCase(catalogPricingRepo, catalogPricingRepo, clock),
                getSellingPriceUseCase = GetSellingPriceUseCase(catalogPricingRepo),
                createRecipeUseCase = CreateRecipeUseCase(catalogPricingRepo, recipeUsageRepo, clock),
                updateRecipeUseCase = UpdateRecipeUseCase(catalogPricingRepo, recipeUsageRepo, clock),
                setRecipeActiveUseCase = SetRecipeActiveUseCase(recipeUsageRepo, clock),
                getRecipesUseCase = GetRecipesUseCase(recipeUsageRepo),
                calculateRefillCompositionPreviewUseCase = CalculateRefillCompositionPreviewUseCase(
                    catalogRepository = catalogPricingRepo,
                    pricingRepository = catalogPricingRepo,
                    recipeRepository = recipeUsageRepo
                ),
                getDashboardSalesSummaryUseCase = GetDashboardSalesSummaryUseCase(dashboardSalesRepo, clock)
            )
        )
    }

    fun openUserManagementDependencies(): DomainResult<UserManagementDependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val repo = RoomUserManagementRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock
        )

        return DomainResult.Success(
            UserManagementDependencies(
                listCashierAccountsUseCase = ListCashierAccountsUseCase(repo),
                createCashierAccountUseCase = CreateCashierAccountUseCase(repo),
                updateCashierDisplayNameUseCase = UpdateCashierDisplayNameUseCase(repo),
                setCashierActiveStatusUseCase = SetCashierActiveStatusUseCase(repo),
                resetCashierPinUseCase = ResetCashierPinUseCase(repo),
                updateCashierPermissionsUseCase = UpdateCashierPermissionsUseCase(repo)
            )
        )
    }

    fun openPurchaseCorrectionDependencies(): DomainResult<PurchaseCorrectionDependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val repo = RoomPurchaseCorrectionRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock
        )

        return DomainResult.Success(
            PurchaseCorrectionDependencies(
                correctPurchaseUseCase = CorrectPurchaseUseCase(repo),
                getPurchaseCorrectionHistoryUseCase = GetPurchaseCorrectionHistoryUseCase(repo)
            )
        )
    }

    fun openStockAdjustmentDependencies(): DomainResult<StockAdjustmentDependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val repo = RoomStockAdjustmentRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock
        )

        return DomainResult.Success(
            StockAdjustmentDependencies(
                createStockAdjustmentUseCase = CreateStockAdjustmentUseCase(repo),
                getStockAdjustmentHistoryUseCase = GetStockAdjustmentHistoryUseCase(repo)
            )
        )
    }

    fun openT06InventoryDependencies(): DomainResult<T06InventoryDependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val catalogPricingRepo = RoomCatalogPricingRepository(db)
        val purchaseReceivingRepo = RoomPurchaseReceivingRepository(
            database = db,
            clockProvider = clock
        )
        val purchaseCorrectionRepo = RoomPurchaseCorrectionRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock
        )
        val stockAdjustmentRepo = RoomStockAdjustmentRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock
        )
        val inventoryReadRepo = RoomInventoryReadRepository(
            database = db,
            correctionRepository = purchaseCorrectionRepo
        )

        return DomainResult.Success(
            T06InventoryDependencies(
                clockProvider = clock,
                listInventoryItemsUseCase = ListInventoryItemsUseCase(catalogPricingRepo),
                listSuppliersUseCase = ListSuppliersUseCase(inventoryReadRepo),
                listPurchasesUseCase = ListPurchasesUseCase(inventoryReadRepo),
                getPurchaseDetailUseCase = GetPurchaseDetailUseCase(inventoryReadRepo),
                recordPurchaseUseCase = RecordPurchaseUseCase(purchaseReceivingRepo),
                correctPurchaseUseCase = CorrectPurchaseUseCase(purchaseCorrectionRepo),
                getInventoryBalancesUseCase = GetInventoryBalancesUseCase(inventoryReadRepo),
                getInventoryLedgerUseCase = GetInventoryLedgerUseCase(inventoryReadRepo),
                createStockAdjustmentUseCase = CreateStockAdjustmentUseCase(stockAdjustmentRepo),
                getStockAdjustmentHistoryUseCase = GetStockAdjustmentHistoryUseCase(stockAdjustmentRepo),
                ensureFixedMaterialItemsUseCase = EnsureFixedMaterialItemsUseCase(catalogPricingRepo, clock),
                createAlcoholInventoryItemUseCase = CreateAlcoholInventoryItemUseCase(catalogPricingRepo, clock),
                createMasterInventoryItemUseCase = CreateMasterInventoryItemUseCase(catalogPricingRepo, clock)
            )
        )
    }

    fun openT07Dependencies(): DomainResult<T07Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val washConfigRepo = RoomMethanolWashConfigRepository(database = db)
        val cartRepo = RoomCartRepository(database = db)
        val recipeUsageRepo = RoomRecipeUsageRepository(db)

        return DomainResult.Success(
            T07Dependencies(
                getMethanolWashConfigUseCase = GetMethanolWashConfigUseCase(washConfigRepo),
                setMethanolWashConfigUseCase = SetMethanolWashConfigUseCase(washConfigRepo, clock),
                getOrCreateActiveCartUseCase = GetOrCreateActiveCartUseCase(cartRepo, clock),
                listCartCatalogOptionsUseCase = ListCartCatalogOptionsUseCase(cartRepo),
                addCartLineUseCase = AddCartLineUseCase(cartRepo, clock),
                updateCartLineQuantityUseCase = UpdateCartLineQuantityUseCase(cartRepo, clock),
                setCartLineMethanolWashUseCase = SetCartLineMethanolWashUseCase(cartRepo, clock),
                removeCartLineUseCase = RemoveCartLineUseCase(cartRepo, clock),
                getRecipesUseCase = GetRecipesUseCase(recipeUsageRepo)
            )
        )
    }

    fun openT08Dependencies(): DomainResult<T08Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val discountRepo = RoomDiscountRepository(database = db)
        val catalogPricingRepo = RoomCatalogPricingRepository(db)

        return DomainResult.Success(
            T08Dependencies(
                clockProvider = clock,
                listDiscountPoliciesUseCase = ListDiscountPoliciesUseCase(discountRepo),
                createDiscountPolicyUseCase = CreateDiscountPolicyUseCase(discountRepo, clock),
                updateDiscountPolicyUseCase = UpdateDiscountPolicyUseCase(discountRepo, clock),
                deactivateDiscountPolicyUseCase = DeactivateDiscountPolicyUseCase(discountRepo, clock),
                calculateApplicableDiscountUseCase = CalculateApplicableDiscountUseCase(discountRepo, clock),
                searchCatalogUseCase = SearchCatalogUseCase(catalogPricingRepo)
            )
        )
    }

    fun openT09Dependencies(): DomainResult<T09Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val checkoutRepo = RoomCheckoutRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = { clock.expectedWallTimeFromMonotonic() }
        )
        val customerRepo = RoomCustomerRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = { clock.expectedWallTimeFromMonotonic() }
        )
        val promoLoyaltyRepo = RoomPromotionLoyaltyRepository(
            database = db,
            clockProvider = clock
        )
        val discountRepo = RoomDiscountRepository(database = db)

        return DomainResult.Success(
            T09Dependencies(
                checkoutCartUseCase = CheckoutCartUseCase(checkoutRepo),
                getOpenCheckoutAttemptUseCase = GetOpenCheckoutAttemptUseCase(checkoutRepo),
                reconcileCheckoutAttemptUseCase = ReconcileCheckoutAttemptUseCase(checkoutRepo),
                clockProvider = clock,
                searchCustomersUseCase = SearchCustomersUseCase(customerRepo),
                previewCheckoutBenefitsUseCase = PreviewCheckoutBenefitsUseCase(promoLoyaltyRepo),
                listDiscountPoliciesUseCase = ListDiscountPoliciesUseCase(discountRepo)
            )
        )
    }

    fun openT10Dependencies(): DomainResult<T10Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val cashRepo = RoomCashSessionRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = { clock.expectedWallTimeFromMonotonic() }
        )

        return DomainResult.Success(
            T10Dependencies(
                openCashSessionUseCase = OpenCashSessionUseCase(cashRepo),
                getActiveCashSessionUseCase = GetActiveCashSessionUseCase(cashRepo),
                recordCashMovementUseCase = RecordCashMovementUseCase(cashRepo),
                closeCashSessionUseCase = CloseCashSessionUseCase(cashRepo),
                getCashSessionSummaryUseCase = GetCashSessionSummaryUseCase(cashRepo),
                listCashSessionsUseCase = ListCashSessionsUseCase(cashRepo),
                recordOwnerCashCorrectionUseCase = RecordOwnerCashCorrectionUseCase(cashRepo),
                clockProvider = clock
            )
        )
    }

    fun openT11Dependencies(): DomainResult<T11Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val refundRepo = RoomRefundRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = { clock.expectedWallTimeFromMonotonic() }
        )
        val historyRepo = RoomTransactionHistoryRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = { clock.expectedWallTimeFromMonotonic() }
        )

        return DomainResult.Success(
            T11Dependencies(
                listSaleTransactionsUseCase = ListSaleTransactionsUseCase(refundRepo),
                getRefundableTransactionDetailUseCase = GetRefundableTransactionDetailUseCase(refundRepo),
                listOpenCashSessionsForRefundUseCase = ListOpenCashSessionsForRefundUseCase(refundRepo),
                createRefundUseCase = CreateRefundUseCase(refundRepo),
                clockProvider = clock,
                searchTransactionHistoryUseCase = SearchTransactionHistoryUseCase(historyRepo)
            )
        )
    }

    fun openT12Dependencies(): DomainResult<T12Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val receiptRepo = RoomReceiptRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = { clock.expectedWallTimeFromMonotonic() }
        )
        val printerClient = AndroidBluetoothSppPrinter(appContext)
        val pdfGenerator = ReceiptPdfGenerator(appContext)

        return DomainResult.Success(
            T12Dependencies(
                getReceiptUseCase = GetReceiptUseCase(receiptRepo),
                shareReceiptUseCase = ShareReceiptUseCase(receiptRepo),
                exportReceiptPdfUseCase = ExportReceiptPdfUseCase(receiptRepo),
                printReceiptUseCase = PrintReceiptUseCase(receiptRepo, printerClient),
                printerClient = printerClient,
                pdfWriter = { uriString, snapshot, isCopy, paperWidth ->
                    pdfGenerator.exportToUri(
                        uri = Uri.parse(uriString),
                        snapshot = snapshot,
                        isCopy = isCopy,
                        paperWidth = paperWidth
                    )
                },
                clockProvider = clock
            )
        )
    }

    fun openT14Dependencies(): DomainResult<T14Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }

        val reportRepo = RoomBasicReportRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = { clock.expectedWallTimeFromMonotonic() }
        )
        val advancedReportRepo = RoomAdvancedReportRepository(
            database = db,
            basicReportRepository = reportRepo,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = { clock.expectedWallTimeFromMonotonic() }
        )

        return DomainResult.Success(
            T14Dependencies(
                getBasicFinancialReportUseCase = GetBasicFinancialReportUseCase(reportRepo),
                clockProvider = clock,
                getAdvancedReportUseCase = com.sumberbarokah.posparfumrefill.domain.report.advanced.GetAdvancedReportUseCase(
                    advancedReportRepo
                )
            )
        )
    }

    fun openT13Dependencies(
        onRestoreCompleted: (RestoreValidationReport) -> Unit = {}
    ): DomainResult<T13Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }
        val keyManager = DatabaseKeyManager(
            keyStore = NoBackupFileDatabaseKeyStore(appContext)
        )
        val crypto = BackupArchiveCrypto()
        val envelopeStore = NoBackupFileRecoveryKeyEnvelopeStore(appContext)
        val generationStore = LocalBackupGenerationStore(context = appContext, crypto = crypto)
        val snapshotBridge = SqlCipherSnapshotBridge(appContext)
        val backupRepo = RoomBackupRepository(
            activeDatabaseProvider = { openDatabase ?: db },
            activeDbFileProvider = { appContext.getDatabasePath(PosParfumDatabase.DATABASE_NAME) },
            closeActiveDatabase = {
                openDatabase?.close()
                openDatabase = null
            },
            reopenActiveDatabase = {
                val reopen = databaseOpener.open()
                if (reopen is DomainResult.Success) {
                    openDatabase = reopen.data
                }
                reopen
            },
            localDeviceKeyResolver = { dbExists -> keyManager.resolveDatabaseKey(dbExists) },
            onDatabaseSwapped = { newDb -> openDatabase = newDb },
            crypto = crypto,
            envelopeStore = envelopeStore,
            generationStore = generationStore,
            snapshotBridge = snapshotBridge,
            deviceFingerprintProvider = deviceFingerprintProvider,
            clockProvider = clock,
            appVersion = BuildConfig.VERSION_NAME
        )

        return DomainResult.Success(
            T13Dependencies(
                getBackupStatusUseCase = GetBackupStatusUseCase(backupRepo),
                initializeRecoveryKeyOnceUseCase = InitializeRecoveryKeyOnceUseCase(backupRepo),
                createManualBackupUseCase = CreateManualBackupUseCase(backupRepo),
                runAutoBackupIfDueUseCase = RunAutoBackupIfDueUseCase(backupRepo),
                exportBackupUseCase = ExportBackupUseCase(backupRepo),
                restoreBackupUseCase = RestoreBackupUseCase(backupRepo),
                safWriter = { uriString, bytes ->
                    try {
                        val uri = Uri.parse(uriString)
                        val stream = appContext.contentResolver.openOutputStream(uri, "wt")
                            ?: return@T13Dependencies DomainResult.Failure(
                                code = ErrorCode.DATABASE_WRITE_FAILED,
                                safeMessage = "Lokasi tujuan ekspor tidak dapat dibuka.",
                                retryable = true
                            )
                        stream.use { out ->
                            out.write(bytes)
                            out.flush()
                        }
                        DomainResult.Success(bytes.size.toLong())
                    } catch (ex: IOException) {
                        if (BackupIoErrors.isStorageFull(ex)) {
                            DomainResult.Failure(
                                code = ErrorCode.STORAGE_FULL,
                                safeMessage = "Ruang penyimpanan tujuan penuh saat mengekspor backup.",
                                retryable = true
                            )
                        } else {
                            DomainResult.Failure(
                                code = ErrorCode.DATABASE_WRITE_FAILED,
                                safeMessage = "Gagal menulis arsip backup ke lokasi tujuan.",
                                retryable = true
                            )
                        }
                    } catch (_: SecurityException) {
                        DomainResult.Failure(
                            code = ErrorCode.PERMISSION_DENIED,
                            safeMessage = "Izin akses ke lokasi penyimpanan tujuan ditolak.",
                            retryable = false
                        )
                    }
                },
                safReader = { uriString ->
                    try {
                        val uri = Uri.parse(uriString)
                        val displayName = appContext.contentResolver.query(
                            uri,
                            arrayOf(OpenableColumns.DISPLAY_NAME),
                            null,
                            null,
                            null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        } ?: "backup.posbak"
                        val stream = appContext.contentResolver.openInputStream(uri)
                            ?: return@T13Dependencies DomainResult.Failure(
                                code = ErrorCode.BACKUP_INVALID,
                                safeMessage = "Berkas backup yang dipilih tidak dapat dibaca.",
                                retryable = false
                            )
                        val bytes = stream.use { it.readBytes() }
                        if (bytes.isEmpty()) {
                            DomainResult.Failure(
                                code = ErrorCode.BACKUP_INVALID,
                                safeMessage = "Berkas backup yang dipilih kosong.",
                                retryable = false
                            )
                        } else {
                            DomainResult.Success(displayName to bytes)
                        }
                    } catch (_: IOException) {
                        DomainResult.Failure(
                            code = ErrorCode.BACKUP_INVALID,
                            safeMessage = "Gagal membaca berkas backup yang dipilih.",
                            retryable = false
                        )
                    } catch (_: SecurityException) {
                        DomainResult.Failure(
                            code = ErrorCode.PERMISSION_DENIED,
                            safeMessage = "Izin membaca berkas backup ditolak.",
                            retryable = false
                        )
                    }
                },
                onRestoreCompleted = onRestoreCompleted,
                clockProvider = clock
            )
        )
    }

    fun openT15Dependencies(): DomainResult<T15Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }
        val licenseRepo = RoomLicenseRepository(db)
        val selectionRepo = RoomTenantCentralCatalogRepository(db)

        return DomainResult.Success(
            T15Dependencies(
                evaluateAccessUseCase = EvaluateCentralCatalogAccessUseCase(
                    centralCatalogRepository = centralCatalogRepo,
                    licenseRepository = licenseRepo,
                    clockProvider = clock
                ),
                searchUseCase = SearchEmbeddedCentralCatalogUseCase(
                    centralCatalogRepository = centralCatalogRepo,
                    tenantSelectionRepository = selectionRepo,
                    licenseRepository = licenseRepo,
                    clockProvider = clock
                ),
                setSelectionUseCase = SetTenantCentralCatalogSelectionUseCase(
                    centralCatalogRepository = centralCatalogRepo,
                    tenantSelectionRepository = selectionRepo,
                    licenseRepository = licenseRepo,
                    clockProvider = clock
                ),
                listUnpricedUseCase = ListUnpricedCentralCatalogItemsUseCase(
                    tenantSelectionRepository = selectionRepo,
                    licenseRepository = licenseRepo,
                    clockProvider = clock
                ),
                setPricesBulkUseCase = SetCentralCatalogPricesBulkUseCase(
                    tenantSelectionRepository = selectionRepo,
                    licenseRepository = licenseRepo,
                    clockProvider = clock
                ),
                centralCatalogRepository = centralCatalogRepo
            )
        )
    }

    fun openT16Dependencies(): DomainResult<T16Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }
        val customerRepo = RoomCustomerRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = { clock.expectedWallTimeFromMonotonic() }
        )
        return DomainResult.Success(
            T16Dependencies(
                searchCustomersUseCase = SearchCustomersUseCase(customerRepo),
                observeCustomersUseCase = ObserveCustomersUseCase(customerRepo),
                getCustomerDetailUseCase = GetCustomerDetailUseCase(customerRepo),
                observeCustomerDetailUseCase = ObserveCustomerDetailUseCase(customerRepo),
                createCustomerUseCase = CreateCustomerUseCase(customerRepo),
                updateCustomerUseCase = UpdateCustomerUseCase(customerRepo),
                setCustomerActiveUseCase = SetCustomerActiveUseCase(customerRepo),
                listUnlinkedTransactionsUseCase = ListUnlinkedTransactionsUseCase(customerRepo),
                linkAnonymousTransactionUseCase = LinkAnonymousTransactionUseCase(customerRepo)
            )
        )
    }

    fun openT17Dependencies(): DomainResult<T17Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }
        val promoLoyaltyRepo = RoomPromotionLoyaltyRepository(
            database = db,
            clockProvider = clock
        )
        val catalogPricingRepo = RoomCatalogPricingRepository(db)
        return DomainResult.Success(
            T17Dependencies(
                listPromotionRulesUseCase = ListPromotionRulesUseCase(promoLoyaltyRepo),
                savePromotionRuleUseCase = SavePromotionRuleUseCase(promoLoyaltyRepo),
                setPromotionRuleActiveUseCase = SetPromotionRuleActiveUseCase(promoLoyaltyRepo),
                getLoyaltyConfigUseCase = GetLoyaltyConfigUseCase(promoLoyaltyRepo),
                updateLoyaltyConfigUseCase = UpdateLoyaltyConfigUseCase(promoLoyaltyRepo),
                getCustomerLoyaltySummaryUseCase = GetCustomerLoyaltySummaryUseCase(promoLoyaltyRepo),
                adjustLoyaltyPointsUseCase = AdjustLoyaltyPointsUseCase(promoLoyaltyRepo),
                redeemLoyaltyPointsUseCase = RedeemLoyaltyPointsUseCase(promoLoyaltyRepo),
                redeemBisiRewardUseCase = RedeemBisiRewardUseCase(promoLoyaltyRepo),
                searchCatalogUseCase = SearchCatalogUseCase(catalogPricingRepo)
            )
        )
    }

    fun openT18Dependencies(): DomainResult<T18Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }
        val catalogPricingRepo = RoomCatalogPricingRepository(db)
        val stockOpnameRepo = RoomStockOpnameRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock
        )
        val nonSaleRepo = RoomNonSaleStockOutRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock
        )
        return DomainResult.Success(
            T18Dependencies(
                listInventoryItemsUseCase = ListInventoryItemsUseCase(catalogPricingRepo),
                createStockOpnameUseCase = CreateStockOpnameUseCase(stockOpnameRepo),
                saveStockOpnameCountsUseCase = SaveStockOpnameCountsUseCase(stockOpnameRepo),
                completeStockOpnameUseCase = CompleteStockOpnameUseCase(stockOpnameRepo),
                approveStockOpnameUseCase = ApproveStockOpnameUseCase(stockOpnameRepo),
                rejectStockOpnameUseCase = RejectStockOpnameUseCase(stockOpnameRepo),
                cancelStockOpnameUseCase = CancelStockOpnameUseCase(stockOpnameRepo),
                getStockOpnameDetailUseCase = GetStockOpnameDetailUseCase(stockOpnameRepo),
                listStockOpnamesUseCase = ListStockOpnamesUseCase(stockOpnameRepo),
                requestNonSaleStockOutUseCase = RequestNonSaleStockOutUseCase(nonSaleRepo),
                approveNonSaleStockOutUseCase = ApproveNonSaleStockOutUseCase(nonSaleRepo),
                recordNonSaleStockOutUseCase = RecordNonSaleStockOutUseCase(nonSaleRepo),
                rejectNonSaleStockOutUseCase = RejectNonSaleStockOutUseCase(nonSaleRepo),
                listNonSaleStockOutsUseCase = ListNonSaleStockOutsUseCase(nonSaleRepo)
            )
        )
    }

    fun openT19Dependencies(): DomainResult<T19Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }
        val monotonicWallTime = { clock.expectedWallTimeFromMonotonic() }
        val preferenceRepo = RoomCustomerPreferenceRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = monotonicWallTime
        )
        val segmentRepo = RoomCustomerSegmentRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = monotonicWallTime
        )
        val importExportRepo = RoomCustomerImportExportRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = monotonicWallTime
        )
        val mergeRepo = RoomCustomerMergeRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = monotonicWallTime
        )
        return DomainResult.Success(
            T19Dependencies(
                listPreferencesUseCase = ListCustomerPreferencesUseCase(preferenceRepo),
                listProductOptionsUseCase = ListCustomerPreferenceProductOptionsUseCase(preferenceRepo),
                addPreferenceUseCase = AddCustomerPreferenceUseCase(preferenceRepo),
                deletePreferenceUseCase = DeleteCustomerPreferenceUseCase(preferenceRepo),
                listSegmentsUseCase = ListCustomerSegmentsUseCase(segmentRepo),
                listAssignedSegmentsUseCase = ListCustomerAssignedSegmentsUseCase(segmentRepo),
                createSegmentUseCase = CreateCustomerSegmentUseCase(segmentRepo),
                updateSegmentUseCase = UpdateCustomerSegmentUseCase(segmentRepo),
                setSegmentActiveUseCase = SetCustomerSegmentActiveUseCase(segmentRepo),
                addCustomerToSegmentUseCase = AddCustomerToSegmentUseCase(segmentRepo),
                removeCustomerFromSegmentUseCase = RemoveCustomerFromSegmentUseCase(segmentRepo),
                parseImportFileUseCase = ParseCustomerImportFileUseCase(),
                previewImportUseCase = PreviewCustomerImportUseCase(importExportRepo),
                executeImportUseCase = ExecuteCustomerImportUseCase(importExportRepo),
                retryFailedImportRowsUseCase = RetryFailedImportRowsUseCase(importExportRepo),
                listImportJobsUseCase = ListCustomerImportJobsUseCase(importExportRepo),
                getImportJobDetailUseCase = GetCustomerImportJobDetailUseCase(importExportRepo),
                exportCustomersUseCase = ExportCustomersUseCase(importExportRepo),
                previewMergeUseCase = PreviewCustomerMergeUseCase(mergeRepo),
                mergeCustomersUseCase = MergeCustomersUseCase(mergeRepo),
                getMergedIntoUseCase = GetCustomerMergedIntoUseCase(mergeRepo)
            )
        )
    }

    fun openT21Dependencies(): DomainResult<T21Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }
        val monotonicWallTime = { clock.expectedWallTimeFromMonotonic() }
        val blendRepo = RoomBlendAssistantRepository(
            database = db,
            centralCatalogRepository = centralCatalogRepo,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = monotonicWallTime
        )
        val customerRepo = RoomCustomerRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = monotonicWallTime
        )
        return DomainResult.Success(
            T21Dependencies(
                searchBlendAromasUseCase = SearchBlendAromasUseCase(blendRepo),
                listCustomerBlendFormulasUseCase = ListCustomerBlendFormulasUseCase(blendRepo),
                getBlendFormulaDetailUseCase = GetBlendFormulaDetailUseCase(blendRepo),
                createBlendFormulaUseCase = CreateBlendFormulaUseCase(blendRepo),
                saveBlendFormulaVersionUseCase = SaveBlendFormulaVersionUseCase(blendRepo),
                setBlendFormulaStatusUseCase = SetBlendFormulaStatusUseCase(blendRepo),
                searchCustomersUseCase = SearchCustomersUseCase(customerRepo),
                retrieveT21RawMaterialContextUseCase = RetrieveT21RawMaterialContextUseCase(fragranceKnowledgeRepo)
            )
        )
    }

    fun openT22Dependencies(): DomainResult<T22Dependencies> {
        val db = openDatabase ?: when (val openResult = databaseOpener.open()) {
            is DomainResult.Failure -> return openResult
            is DomainResult.Success -> openResult.data.also { openDatabase = it }
        }
        val monotonicWallTime = { clock.expectedWallTimeFromMonotonic() }
        val essentialOilRepo = RoomEssentialOilRepository(
            database = db,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = monotonicWallTime
        )
        return DomainResult.Success(
            T22Dependencies(
                getModuleStatusUseCase = GetEssentialOilModuleStatusUseCase(essentialOilRepo),
                setModuleEnabledUseCase = SetEssentialOilModuleEnabledUseCase(essentialOilRepo),
                createIngredientUseCase = CreateEssentialOilIngredientUseCase(essentialOilRepo),
                updateIngredientUseCase = UpdateEssentialOilIngredientUseCase(essentialOilRepo),
                listIngredientsUseCase = ListEssentialOilIngredientsUseCase(essentialOilRepo),
                getIngredientDetailUseCase = GetEssentialOilIngredientDetailUseCase(essentialOilRepo),
                addSafetyReferenceUseCase = AddEssentialOilSafetyReferenceUseCase(essentialOilRepo),
                updateSafetyReferenceUseCase = UpdateEssentialOilSafetyReferenceUseCase(essentialOilRepo),
                listSafetyReferencesUseCase = ListEssentialOilSafetyReferencesUseCase(essentialOilRepo),
                validateFormulaUseCase = ValidateEssentialOilFormulaUseCase(essentialOilRepo),
                saveFormulaUseCase = SaveEssentialOilFormulaUseCase(essentialOilRepo),
                createFormulaVersionUseCase = CreateEssentialOilFormulaVersionUseCase(essentialOilRepo),
                listFormulasUseCase = ListEssentialOilFormulasUseCase(essentialOilRepo),
                getFormulaDetailUseCase = GetEssentialOilFormulaDetailUseCase(essentialOilRepo),
                setFormulaStatusUseCase = SetEssentialOilFormulaStatusUseCase(essentialOilRepo),
                prepareAiContextUseCase = PrepareEssentialOilAiContextUseCase(essentialOilRepo)
            )
        )
    }

    fun openFragranceKnowledgeRepository(): FragranceKnowledgeRepository = fragranceKnowledgeRepo

    fun openLocalFragranceCompendiumRepository(): LocalFragranceCompendiumRepository =
        localFragranceCompendiumRepo

    fun close() {
        centralCatalogRepo.clearMemoryCache()
        fragranceKnowledgeRepo.close()
        localFragranceCompendiumRepo.close()
        openDatabase?.close()
        openDatabase = null
    }

    companion object {
        // Selaras dengan productId pada pengujian T04; wajib dikonfirmasi ulang saat integrasi Admin App.
        const val DEFAULT_PRODUCT_ID = "pos-parfum-refill"
    }
}
