package com.sumberbarokah.posparfumrefill.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sumberbarokah.posparfumrefill.data.local.converter.RoomConverters
import com.sumberbarokah.posparfumrefill.data.local.dao.AdvancedReportDao
import com.sumberbarokah.posparfumrefill.data.local.dao.AppMetadataDao
import com.sumberbarokah.posparfumrefill.data.local.dao.BlendAssistantDao
import com.sumberbarokah.posparfumrefill.data.local.dao.CartDao
import com.sumberbarokah.posparfumrefill.data.local.dao.CashSessionDao
import com.sumberbarokah.posparfumrefill.data.local.dao.CatalogStockCoreDao
import com.sumberbarokah.posparfumrefill.data.local.dao.CheckoutDao
import com.sumberbarokah.posparfumrefill.data.local.dao.CrmAdvancedDao
import com.sumberbarokah.posparfumrefill.data.local.dao.CustomerDao
import com.sumberbarokah.posparfumrefill.data.local.dao.DiscountDao
import com.sumberbarokah.posparfumrefill.data.local.dao.EssentialOilDao
import com.sumberbarokah.posparfumrefill.data.local.dao.MethanolWashConfigDao
import com.sumberbarokah.posparfumrefill.data.local.dao.NonSaleStockOutDao
import com.sumberbarokah.posparfumrefill.data.local.dao.OnboardingLicenseDao
import com.sumberbarokah.posparfumrefill.data.local.dao.PromotionLoyaltyDao
import com.sumberbarokah.posparfumrefill.data.local.dao.RefundDao
import com.sumberbarokah.posparfumrefill.data.local.dao.SalesCoreDao
import com.sumberbarokah.posparfumrefill.data.local.dao.StockOpnameDao
import com.sumberbarokah.posparfumrefill.data.local.dao.T05CatalogRecipeDao
import com.sumberbarokah.posparfumrefill.data.local.dao.TenantCentralCatalogSelectionDao
import com.sumberbarokah.posparfumrefill.data.local.dao.TenantCoreDao
import com.sumberbarokah.posparfumrefill.data.local.entity.AppMetadataEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.AuditLogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CashMovementEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CashSessionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CashierUsageLimitEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CheckoutAttemptEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerFragrancePreferenceEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerImportBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerImportRowEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerSegmentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerSegmentMemberEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountApplicationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountPolicyEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilFormulaComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilFormulaEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilFormulaVersionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilIngredientEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilSafetyReferenceEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LocalFragranceProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyConfigEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyPointLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyRewardLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyVisitEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.MethanolWashConfigEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.NonSaleStockOutEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PaymentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PerfumeBlendFormulaComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PerfumeBlendFormulaEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PerfumeBlendFormulaVersionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductAliasEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PromotionApplicationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PromotionRuleEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseCorrectionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseCorrectionLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RecipeComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefillRecipeEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundPaymentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineServiceEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleTransactionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ServicePricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockAdjustmentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockBatchAllocationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockOpnameEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockOpnameLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockUsageApprovalEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StoreProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SupplierEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantCentralCatalogSelectionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UsedLicenseChallengeEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserCredentialEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserPermissionEntity
import com.sumberbarokah.posparfumrefill.data.local.migration.DatabaseIntegritySql
import com.sumberbarokah.posparfumrefill.data.local.migration.DatabaseMigrations

/**
 * Database Room operasional lokal POS-Parfum-Refill (44 tabel MVP Utama).
 * Tabel MVP Lanjutan sengaja tidak diaktifkan pada tahap ini sesuai docs/03-DATABASE-SCHEMA.md 14.
 */
@Database(
    entities = [
        // Identity, Tenant, User, Device, License (8)
        TenantEntity::class,
        StoreProfileEntity::class,
        AppUserEntity::class,
        UserCredentialEntity::class,
        UserPermissionEntity::class,
        DeviceBindingEntity::class,
        LicenseStateEntity::class,
        UsedLicenseChallengeEntity::class,
        // Catalog, Product, Inventory, Pricing (6)
        ProductCatalogEntity::class,
        LocalFragranceProfileEntity::class,
        ProductAliasEntity::class,
        InventoryItemEntity::class,
        ItemPricingEntity::class,
        ServicePricingEntity::class,
        MethanolWashConfigEntity::class,
        TenantCentralCatalogSelectionEntity::class,
        // Recipe & Usage Limits (4)
        RefillRecipeEntity::class,
        RecipeComponentEntity::class,
        CashierUsageLimitEntity::class,
        StockUsageApprovalEntity::class,
        // Supplier, Purchase, Batch, Stock (9)
        SupplierEntity::class,
        PurchaseEntity::class,
        PurchaseLineEntity::class,
        PurchaseCorrectionEntity::class,
        PurchaseCorrectionLineEntity::class,
        InventoryBatchEntity::class,
        InventoryLedgerEntity::class,
        StockBatchAllocationEntity::class,
        StockAdjustmentEntity::class,
        // Cart, Checkout, Sale, Payment (8)
        CartEntity::class,
        CartLineEntity::class,
        CheckoutAttemptEntity::class,
        SaleTransactionEntity::class,
        SaleLineEntity::class,
        SaleLineComponentEntity::class,
        SaleLineServiceEntity::class,
        PaymentEntity::class,
        // Discount, Cash, Refund (7)
        DiscountPolicyEntity::class,
        DiscountApplicationEntity::class,
        CashSessionEntity::class,
        CashMovementEntity::class,
        RefundEntity::class,
        RefundLineEntity::class,
        RefundPaymentEntity::class,
        // Audit & Metadata (2)
        AuditLogEntity::class,
        AppMetadataEntity::class,
        // Customer Profile (1 - T16 / schema v8)
        CustomerProfileEntity::class,
        // Promotions & Loyalty (6 - T17 / schema v9)
        PromotionRuleEntity::class,
        PromotionApplicationEntity::class,
        LoyaltyConfigEntity::class,
        LoyaltyPointLedgerEntity::class,
        LoyaltyVisitEntity::class,
        LoyaltyRewardLedgerEntity::class,
        // Stock Opname & Non-Sale Stock Out (3 - T18 / schema v11)
        StockOpnameEntity::class,
        StockOpnameLineEntity::class,
        NonSaleStockOutEntity::class,
        // CRM Advanced (5 - T19 / schema v12)
        CustomerFragrancePreferenceEntity::class,
        CustomerSegmentEntity::class,
        CustomerSegmentMemberEntity::class,
        CustomerImportBatchEntity::class,
        CustomerImportRowEntity::class,
        // Perfume Blend Assistant (3 - T21 / schema v13)
        PerfumeBlendFormulaEntity::class,
        PerfumeBlendFormulaVersionEntity::class,
        PerfumeBlendFormulaComponentEntity::class,
        // Essential Oil Assistant (5 - T22 / schema v14)
        EssentialOilIngredientEntity::class,
        EssentialOilSafetyReferenceEntity::class,
        EssentialOilFormulaEntity::class,
        EssentialOilFormulaVersionEntity::class,
        EssentialOilFormulaComponentEntity::class
    ],
    version = DatabaseMigrations.CURRENT_SCHEMA_VERSION,
    exportSchema = true
)
@TypeConverters(RoomConverters::class)
abstract class PosParfumDatabase : RoomDatabase() {
    abstract fun appMetadataDao(): AppMetadataDao
    abstract fun tenantCoreDao(): TenantCoreDao
    abstract fun catalogStockCoreDao(): CatalogStockCoreDao
    abstract fun salesCoreDao(): SalesCoreDao
    abstract fun onboardingLicenseDao(): OnboardingLicenseDao
    abstract fun t05CatalogRecipeDao(): T05CatalogRecipeDao
    abstract fun methanolWashConfigDao(): MethanolWashConfigDao
    abstract fun cartDao(): CartDao
    abstract fun discountDao(): DiscountDao
    abstract fun checkoutDao(): CheckoutDao
    abstract fun cashSessionDao(): CashSessionDao
    abstract fun refundDao(): RefundDao
    abstract fun tenantCentralCatalogSelectionDao(): TenantCentralCatalogSelectionDao
    abstract fun customerDao(): CustomerDao
    abstract fun promotionLoyaltyDao(): PromotionLoyaltyDao
    abstract fun stockOpnameDao(): StockOpnameDao
    abstract fun nonSaleStockOutDao(): NonSaleStockOutDao
    abstract fun crmAdvancedDao(): CrmAdvancedDao
    abstract fun blendAssistantDao(): BlendAssistantDao
    abstract fun essentialOilDao(): EssentialOilDao
    abstract fun advancedReportDao(): AdvancedReportDao

    companion object {
        const val DATABASE_NAME = "pos_parfum_encrypted.db"

        fun createIntegrityCallback(): Callback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                db.execSQL("PRAGMA foreign_keys = ON")
                DatabaseIntegritySql.installTriggers(db)
                DatabaseIntegritySql.seedSchemaMetadata(
                    db = db,
                    schemaVersion = DatabaseMigrations.CURRENT_SCHEMA_VERSION,
                    migrationState = DatabaseMigrations.MIGRATION_STATE_READY
                )
            }

            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                db.execSQL("PRAGMA foreign_keys = ON")
            }
        }
    }
}
