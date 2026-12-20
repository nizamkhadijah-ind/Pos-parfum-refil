package com.aistudio.posparfum.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.aistudio.posparfum.data.local.converter.RoomConverters
import com.aistudio.posparfum.data.local.dao.AppMetadataDao
import com.aistudio.posparfum.data.local.dao.CatalogStockCoreDao
import com.aistudio.posparfum.data.local.dao.OnboardingLicenseDao
import com.aistudio.posparfum.data.local.dao.SalesCoreDao
import com.aistudio.posparfum.data.local.dao.T05CatalogRecipeDao
import com.aistudio.posparfum.data.local.dao.TenantCoreDao
import com.aistudio.posparfum.data.local.entity.AppMetadataEntity
import com.aistudio.posparfum.data.local.entity.AppUserEntity
import com.aistudio.posparfum.data.local.entity.AuditLogEntity
import com.aistudio.posparfum.data.local.entity.CartEntity
import com.aistudio.posparfum.data.local.entity.CartLineEntity
import com.aistudio.posparfum.data.local.entity.CashMovementEntity
import com.aistudio.posparfum.data.local.entity.CashSessionEntity
import com.aistudio.posparfum.data.local.entity.CashierUsageLimitEntity
import com.aistudio.posparfum.data.local.entity.CheckoutAttemptEntity
import com.aistudio.posparfum.data.local.entity.DeviceBindingEntity
import com.aistudio.posparfum.data.local.entity.DiscountApplicationEntity
import com.aistudio.posparfum.data.local.entity.DiscountPolicyEntity
import com.aistudio.posparfum.data.local.entity.InventoryBatchEntity
import com.aistudio.posparfum.data.local.entity.InventoryItemEntity
import com.aistudio.posparfum.data.local.entity.InventoryLedgerEntity
import com.aistudio.posparfum.data.local.entity.ItemPricingEntity
import com.aistudio.posparfum.data.local.entity.LicenseStateEntity
import com.aistudio.posparfum.data.local.entity.LocalFragranceProfileEntity
import com.aistudio.posparfum.data.local.entity.PaymentEntity
import com.aistudio.posparfum.data.local.entity.ProductAliasEntity
import com.aistudio.posparfum.data.local.entity.ProductCatalogEntity
import com.aistudio.posparfum.data.local.entity.PurchaseEntity
import com.aistudio.posparfum.data.local.entity.PurchaseLineEntity
import com.aistudio.posparfum.data.local.entity.RecipeComponentEntity
import com.aistudio.posparfum.data.local.entity.RefillRecipeEntity
import com.aistudio.posparfum.data.local.entity.RefundEntity
import com.aistudio.posparfum.data.local.entity.RefundLineEntity
import com.aistudio.posparfum.data.local.entity.RefundPaymentEntity
import com.aistudio.posparfum.data.local.entity.SaleLineComponentEntity
import com.aistudio.posparfum.data.local.entity.SaleLineEntity
import com.aistudio.posparfum.data.local.entity.SaleLineServiceEntity
import com.aistudio.posparfum.data.local.entity.SaleTransactionEntity
import com.aistudio.posparfum.data.local.entity.ServicePricingEntity
import com.aistudio.posparfum.data.local.entity.StockAdjustmentEntity
import com.aistudio.posparfum.data.local.entity.StockBatchAllocationEntity
import com.aistudio.posparfum.data.local.entity.StockUsageApprovalEntity
import com.aistudio.posparfum.data.local.entity.StoreProfileEntity
import com.aistudio.posparfum.data.local.entity.SupplierEntity
import com.aistudio.posparfum.data.local.entity.TenantEntity
import com.aistudio.posparfum.data.local.entity.UsedLicenseChallengeEntity
import com.aistudio.posparfum.data.local.entity.UserCredentialEntity
import com.aistudio.posparfum.data.local.entity.UserPermissionEntity
import com.aistudio.posparfum.data.local.migration.DatabaseIntegritySql
import com.aistudio.posparfum.data.local.migration.DatabaseMigrations

/**
 * Database Room operasional lokal POS-Parfum-Refill (42 tabel MVP Utama).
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
        // Recipe & Usage Limits (4)
        RefillRecipeEntity::class,
        RecipeComponentEntity::class,
        CashierUsageLimitEntity::class,
        StockUsageApprovalEntity::class,
        // Supplier, Purchase, Batch, Stock (7)
        SupplierEntity::class,
        PurchaseEntity::class,
        PurchaseLineEntity::class,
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
        AppMetadataEntity::class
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
