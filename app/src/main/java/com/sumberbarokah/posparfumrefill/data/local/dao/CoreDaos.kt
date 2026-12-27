package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sumberbarokah.posparfumrefill.data.local.entity.AppMetadataEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.AuditLogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CheckoutAttemptEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountApplicationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountPolicyEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LocalFragranceProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PaymentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductAliasEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseCorrectionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseCorrectionLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RecipeComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefillRecipeEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineServiceEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleTransactionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ServicePricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockAdjustmentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockBatchAllocationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StoreProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SupplierEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UsedLicenseChallengeEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserCredentialEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserPermissionEntity
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import kotlinx.coroutines.flow.Flow

/**
 * DAO metadata lokal nonrahasia (schema_version, migration_state).
 */
@Dao
interface AppMetadataDao {
    @Query("SELECT * FROM app_metadata WHERE `key` = :key LIMIT 1")
    suspend fun get(key: String): AppMetadataEntity?

    @Query("SELECT * FROM app_metadata WHERE `key` = :key LIMIT 1")
    fun observe(key: String): Flow<AppMetadataEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: AppMetadataEntity)
}

/**
 * DAO inti identitas, tenant, pengguna, credential, permission, perangkat, dan lisensi.
 * Logika bisnis onboarding/lisensi berada di luar cakupan T03.
 */
@Dao
interface TenantCoreDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTenant(tenant: TenantEntity)

    @Query("SELECT * FROM tenant WHERE id = :tenantId LIMIT 1")
    suspend fun getTenantById(tenantId: String): TenantEntity?

    @Update
    suspend fun updateTenant(tenant: TenantEntity): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStoreProfile(profile: StoreProfileEntity)

    @Query("SELECT * FROM store_profile WHERE tenant_id = :tenantId LIMIT 1")
    suspend fun getStoreProfileByTenant(tenantId: String): StoreProfileEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: AppUserEntity)

    @Query("SELECT * FROM app_user WHERE tenant_id = :tenantId AND id = :userId LIMIT 1")
    suspend fun getUser(tenantId: String, userId: String): AppUserEntity?

    @Query("SELECT * FROM app_user WHERE tenant_id = :tenantId ORDER BY display_name ASC")
    fun observeUsersByTenant(tenantId: String): Flow<List<AppUserEntity>>

    @Query("SELECT * FROM app_user WHERE tenant_id = :tenantId ORDER BY display_name ASC")
    suspend fun getAllUsersByTenant(tenantId: String): List<AppUserEntity>

    @Query("SELECT * FROM app_user WHERE tenant_id = :tenantId AND role = :role ORDER BY display_name ASC, created_at ASC")
    suspend fun getUsersByTenantAndRole(tenantId: String, role: UserRole): List<AppUserEntity>

    @Query("SELECT COUNT(*) FROM app_user WHERE tenant_id = :tenantId AND role = 'OWNER' AND is_active = 1")
    suspend fun countActiveOwners(tenantId: String): Int

    @Update
    suspend fun updateUser(user: AppUserEntity): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCredential(credential: UserCredentialEntity)

    @Query("SELECT * FROM user_credential WHERE tenant_id = :tenantId AND user_id = :userId LIMIT 1")
    suspend fun getCredential(tenantId: String, userId: String): UserCredentialEntity?

    @Update
    suspend fun updateCredential(credential: UserCredentialEntity): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPermission(permission: UserPermissionEntity)

    @Query("SELECT * FROM user_permission WHERE tenant_id = :tenantId AND user_id = :userId ORDER BY permission_code ASC")
    suspend fun getPermissionsForUser(tenantId: String, userId: String): List<UserPermissionEntity>

    @Query("SELECT * FROM user_permission WHERE tenant_id = :tenantId ORDER BY user_id ASC, permission_code ASC")
    suspend fun getPermissionsByTenant(tenantId: String): List<UserPermissionEntity>

    @Query("SELECT * FROM user_permission WHERE tenant_id = :tenantId AND user_id = :userId AND permission_code = :permissionCode LIMIT 1")
    suspend fun getPermission(tenantId: String, userId: String, permissionCode: String): UserPermissionEntity?

    @Update
    suspend fun updatePermission(permission: UserPermissionEntity): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDeviceBinding(binding: DeviceBindingEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLicenseState(state: LicenseStateEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUsedLicenseChallenge(challenge: UsedLicenseChallengeEntity)
}

/**
 * DAO inti katalog, harga, resep, pembelian, batch, ledger (append-only), dan audit (append-only).
 */
@Dao
interface CatalogStockCoreDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProduct(product: ProductCatalogEntity)

    @Query("SELECT * FROM product_catalog WHERE tenant_id = :tenantId AND id = :productId LIMIT 1")
    suspend fun getProduct(tenantId: String, productId: String): ProductCatalogEntity?

    @Update
    suspend fun updateProduct(product: ProductCatalogEntity): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFragranceProfile(profile: LocalFragranceProfileEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProductAlias(alias: ProductAliasEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInventoryItem(item: InventoryItemEntity)

    @Query("SELECT * FROM inventory_item WHERE tenant_id = :tenantId AND id = :itemId LIMIT 1")
    suspend fun getInventoryItem(tenantId: String, itemId: String): InventoryItemEntity?

    @Query("SELECT * FROM inventory_item WHERE id = :itemId LIMIT 1")
    suspend fun getInventoryItemByIdAnyTenant(itemId: String): InventoryItemEntity?

    @Query("SELECT * FROM inventory_item WHERE tenant_id = :tenantId ORDER BY is_active DESC, item_name ASC, id ASC")
    suspend fun getAllInventoryItemsByTenant(tenantId: String): List<InventoryItemEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSupplier(supplier: SupplierEntity)

    @Query("SELECT * FROM supplier WHERE tenant_id = :tenantId AND id = :supplierId LIMIT 1")
    suspend fun getSupplier(tenantId: String, supplierId: String): SupplierEntity?

    @Query("SELECT * FROM supplier WHERE id = :supplierId LIMIT 1")
    suspend fun getSupplierByIdAnyTenant(supplierId: String): SupplierEntity?

    @Query("SELECT * FROM supplier WHERE tenant_id = :tenantId AND is_active = 1 ORDER BY supplier_name ASC, id ASC")
    suspend fun getActiveSuppliers(tenantId: String): List<SupplierEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItemPricing(pricing: ItemPricingEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertServicePricing(pricing: ServicePricingEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecipe(recipe: RefillRecipeEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecipeComponent(component: RecipeComponentEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchase(purchase: PurchaseEntity)

    @Query("SELECT * FROM purchase WHERE tenant_id = :tenantId AND id = :purchaseId LIMIT 1")
    suspend fun getPurchase(tenantId: String, purchaseId: String): PurchaseEntity?

    @Query("SELECT * FROM purchase WHERE id = :purchaseId LIMIT 1")
    suspend fun getPurchaseByIdAnyTenant(purchaseId: String): PurchaseEntity?

    @Query("SELECT * FROM purchase WHERE tenant_id = :tenantId AND purchase_number = :purchaseNumber LIMIT 1")
    suspend fun getPurchaseByNumber(tenantId: String, purchaseNumber: String): PurchaseEntity?

    @Query(
        """
        SELECT * FROM purchase
        WHERE tenant_id = :tenantId
        ORDER BY purchase_at DESC, created_at DESC, rowid DESC
        """
    )
    suspend fun getPurchasesByTenant(tenantId: String): List<PurchaseEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchaseLine(line: PurchaseLineEntity)

    @Query("SELECT * FROM purchase_line WHERE tenant_id = :tenantId AND purchase_id = :purchaseId ORDER BY rowid ASC")
    suspend fun getPurchaseLines(tenantId: String, purchaseId: String): List<PurchaseLineEntity>

    @Query("SELECT * FROM purchase_line WHERE tenant_id = :tenantId ORDER BY created_at DESC, rowid ASC")
    suspend fun getPurchaseLinesByTenant(tenantId: String): List<PurchaseLineEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchaseCorrection(correction: PurchaseCorrectionEntity)

    @Query("SELECT * FROM purchase_correction WHERE tenant_id = :tenantId AND id = :correctionId LIMIT 1")
    suspend fun getPurchaseCorrection(tenantId: String, correctionId: String): PurchaseCorrectionEntity?

    @Query("SELECT * FROM purchase_correction WHERE tenant_id = :tenantId AND correction_number = :correctionNumber LIMIT 1")
    suspend fun getPurchaseCorrectionByNumber(tenantId: String, correctionNumber: String): PurchaseCorrectionEntity?

    @Query(
        """
        SELECT * FROM purchase_correction
        WHERE tenant_id = :tenantId AND purchase_id = :purchaseId
        ORDER BY created_at ASC, rowid ASC
        """
    )
    suspend fun getPurchaseCorrectionsForPurchase(tenantId: String, purchaseId: String): List<PurchaseCorrectionEntity>

    @Query(
        """
        SELECT * FROM purchase_correction
        WHERE tenant_id = :tenantId
        ORDER BY created_at ASC, rowid ASC
        """
    )
    suspend fun getPurchaseCorrectionsByTenant(tenantId: String): List<PurchaseCorrectionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchaseCorrectionLine(line: PurchaseCorrectionLineEntity)

    @Query(
        """
        SELECT * FROM purchase_correction_line
        WHERE tenant_id = :tenantId AND purchase_correction_id = :correctionId
        ORDER BY rowid ASC
        """
    )
    suspend fun getPurchaseCorrectionLinesByCorrection(
        tenantId: String,
        correctionId: String
    ): List<PurchaseCorrectionLineEntity>

    @Query(
        """
        SELECT pcl.* FROM purchase_correction_line pcl
        INNER JOIN purchase_correction pc
            ON pc.tenant_id = pcl.tenant_id AND pc.id = pcl.purchase_correction_id
        WHERE pcl.tenant_id = :tenantId
          AND pcl.purchase_line_id = :purchaseLineId
          AND pc.status = 'APPLIED'
        ORDER BY pc.applied_at ASC, pcl.rowid ASC
        """
    )
    suspend fun getAppliedPurchaseCorrectionLinesForPurchaseLine(
        tenantId: String,
        purchaseLineId: String
    ): List<PurchaseCorrectionLineEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInventoryBatch(batch: InventoryBatchEntity)

    @Query(
        """
        SELECT ib.* FROM inventory_batch ib
        INNER JOIN purchase_line pl ON pl.tenant_id = ib.tenant_id AND pl.id = ib.purchase_line_id
        WHERE ib.tenant_id = :tenantId AND pl.purchase_id = :purchaseId
        ORDER BY pl.rowid ASC
        """
    )
    suspend fun getInventoryBatchesByPurchase(tenantId: String, purchaseId: String): List<InventoryBatchEntity>

    @Query("SELECT * FROM inventory_batch WHERE tenant_id = :tenantId AND id = :batchId LIMIT 1")
    suspend fun getInventoryBatch(tenantId: String, batchId: String): InventoryBatchEntity?

    @Query("SELECT * FROM inventory_batch WHERE tenant_id = :tenantId AND purchase_line_id = :purchaseLineId LIMIT 1")
    suspend fun getInventoryBatchByPurchaseLine(tenantId: String, purchaseLineId: String): InventoryBatchEntity?

    @Query("SELECT * FROM inventory_batch WHERE tenant_id = :tenantId AND source_stock_adjustment_id = :adjustmentId LIMIT 1")
    suspend fun getInventoryBatchByStockAdjustment(tenantId: String, adjustmentId: String): InventoryBatchEntity?

    @Query(
        """
        SELECT * FROM inventory_batch
        WHERE tenant_id = :tenantId AND inventory_item_id = :inventoryItemId
        ORDER BY received_at ASC, created_at ASC, id ASC
        """
    )
    suspend fun getBatchesForItemFifo(tenantId: String, inventoryItemId: String): List<InventoryBatchEntity>

    @Query(
        """
        SELECT * FROM inventory_batch
        WHERE tenant_id = :tenantId AND inventory_item_id = :inventoryItemId AND remaining_quantity > 0
        ORDER BY received_at ASC, created_at ASC, id ASC
        """
    )
    suspend fun getActiveBatchesForItemFifo(tenantId: String, inventoryItemId: String): List<InventoryBatchEntity>

    @Query(
        """
        SELECT * FROM inventory_batch
        WHERE tenant_id = :tenantId
        ORDER BY received_at ASC, created_at ASC, id ASC
        """
    )
    suspend fun getAllInventoryBatchesByTenant(tenantId: String): List<InventoryBatchEntity>

    @Query(
        """
        UPDATE inventory_batch
        SET remaining_quantity = :newRemainingQuantity,
            remaining_acquisition_cost_total = :newRemainingAcquisitionCostTotal
        WHERE tenant_id = :tenantId
          AND id = :batchId
          AND remaining_quantity = :expectedRemainingQuantity
          AND remaining_acquisition_cost_total = :expectedRemainingAcquisitionCostTotal
        """
    )
    suspend fun consumeInventoryBatchOptimistic(
        tenantId: String,
        batchId: String,
        expectedRemainingQuantity: Int,
        expectedRemainingAcquisitionCostTotal: Long,
        newRemainingQuantity: Int,
        newRemainingAcquisitionCostTotal: Long
    ): Int

    @Query(
        """
        UPDATE inventory_batch
        SET remaining_quantity = :newRemainingQuantity,
            remaining_acquisition_cost_total = :newRemainingAcquisitionCostTotal
        WHERE tenant_id = :tenantId
          AND id = :batchId
          AND remaining_quantity = :expectedRemainingQuantity
          AND remaining_acquisition_cost_total = :expectedRemainingAcquisitionCostTotal
        """
    )
    suspend fun updateInventoryBatchCorrectionOptimistic(
        tenantId: String,
        batchId: String,
        expectedRemainingQuantity: Int,
        expectedRemainingAcquisitionCostTotal: Long,
        newRemainingQuantity: Int,
        newRemainingAcquisitionCostTotal: Long
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInventoryLedger(ledger: InventoryLedgerEntity)

    @Query("SELECT * FROM inventory_ledger WHERE tenant_id = :tenantId AND id = :ledgerId LIMIT 1")
    suspend fun getLedger(tenantId: String, ledgerId: String): InventoryLedgerEntity?

    @Query("SELECT * FROM inventory_ledger WHERE tenant_id = :tenantId AND idempotency_key = :idempotencyKey LIMIT 1")
    suspend fun getLedgerByIdempotencyKey(tenantId: String, idempotencyKey: String): InventoryLedgerEntity?

    @Query(
        """
        SELECT * FROM inventory_ledger
        WHERE tenant_id = :tenantId AND reference_type = :referenceType AND reference_id = :referenceId
        ORDER BY rowid ASC
        """
    )
    suspend fun getInventoryLedgersByReference(
        tenantId: String,
        referenceType: String,
        referenceId: String
    ): List<InventoryLedgerEntity>

    @Query(
        """
        SELECT * FROM inventory_ledger
        WHERE tenant_id = :tenantId
          AND (:inventoryItemId IS NULL OR inventory_item_id = :inventoryItemId)
        ORDER BY occurred_at DESC, rowid DESC
        LIMIT :limit
        """
    )
    suspend fun getRecentLedgersByTenant(
        tenantId: String,
        inventoryItemId: String? = null,
        limit: Int = 200
    ): List<InventoryLedgerEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStockBatchAllocation(allocation: StockBatchAllocationEntity)

    @Query(
        """
        SELECT * FROM stock_batch_allocation
        WHERE tenant_id = :tenantId AND inventory_ledger_id = :ledgerId
        ORDER BY rowid ASC
        """
    )
    suspend fun getStockBatchAllocationsByLedger(
        tenantId: String,
        ledgerId: String
    ): List<StockBatchAllocationEntity>

    @Query(
        """
        SELECT * FROM stock_batch_allocation
        WHERE tenant_id = :tenantId AND inventory_ledger_id IN (:ledgerIds)
        ORDER BY rowid ASC
        """
    )
    suspend fun getStockBatchAllocationsByLedgers(
        tenantId: String,
        ledgerIds: List<String>
    ): List<StockBatchAllocationEntity>

    @Query(
        """
        SELECT * FROM stock_batch_allocation
        WHERE tenant_id = :tenantId AND batch_id = :batchId
        ORDER BY rowid ASC
        """
    )
    suspend fun getStockBatchAllocationsByBatch(
        tenantId: String,
        batchId: String
    ): List<StockBatchAllocationEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStockAdjustment(adjustment: StockAdjustmentEntity)

    @Query("SELECT * FROM stock_adjustment WHERE tenant_id = :tenantId AND id = :adjustmentId LIMIT 1")
    suspend fun getStockAdjustment(tenantId: String, adjustmentId: String): StockAdjustmentEntity?

    @Query("SELECT * FROM stock_adjustment WHERE tenant_id = :tenantId AND ledger_id = :ledgerId LIMIT 1")
    suspend fun getStockAdjustmentByLedger(tenantId: String, ledgerId: String): StockAdjustmentEntity?

    @Query(
        """
        SELECT * FROM stock_adjustment
        WHERE tenant_id = :tenantId
        ORDER BY created_at DESC, rowid DESC
        """
    )
    suspend fun getStockAdjustmentsByTenant(tenantId: String): List<StockAdjustmentEntity>

    @Query(
        """
        SELECT * FROM stock_adjustment
        WHERE tenant_id = :tenantId AND inventory_item_id = :inventoryItemId
        ORDER BY created_at DESC, rowid DESC
        """
    )
    suspend fun getStockAdjustmentsByItem(tenantId: String, inventoryItemId: String): List<StockAdjustmentEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAuditLog(audit: AuditLogEntity)

    @Query("SELECT * FROM audit_log WHERE tenant_id = :tenantId ORDER BY occurred_at ASC")
    suspend fun getAuditLogs(tenantId: String): List<AuditLogEntity>

    @Query(
        """
        SELECT * FROM audit_log
        WHERE tenant_id = :tenantId AND object_type = :objectType AND object_id = :objectId AND action = :action
        ORDER BY occurred_at ASC
        """
    )
    suspend fun getAuditLogsForObject(
        tenantId: String,
        objectType: String,
        objectId: String,
        action: String
    ): List<AuditLogEntity>

    @Query(
        """
        SELECT * FROM audit_log
        WHERE tenant_id = :tenantId
          AND object_type = :objectType
          AND change_summary LIKE :summaryPrefix ESCAPE '\'
        ORDER BY occurred_at DESC, rowid DESC
        LIMIT 1
        """
    )
    suspend fun getLatestAuditLogBySummaryPrefix(
        tenantId: String,
        objectType: String,
        summaryPrefix: String
    ): AuditLogEntity?

    @Query(
        """
        SELECT sba.allocated_cost_total
        FROM stock_batch_allocation sba
        INNER JOIN inventory_ledger il
            ON il.tenant_id = sba.tenant_id AND il.id = sba.inventory_ledger_id
        WHERE sba.tenant_id = :tenantId
          AND il.movement_type IN ('SALE_OUT', 'REFILL_USE', 'WASH_USE')
          AND (
              (il.reference_type = 'SALE_LINE' AND EXISTS (
                  SELECT 1 FROM sale_line sl
                  INNER JOIN sale_transaction st
                      ON st.tenant_id = sl.tenant_id AND st.id = sl.transaction_id
                  WHERE sl.tenant_id = :tenantId
                    AND sl.id = il.reference_id
                    AND st.status != 'CANCELLED'
                    AND st.settled_at >= :startAt
                    AND st.settled_at <= :endAt
              ))
              OR
              (il.reference_type = 'SALE_LINE_COMPONENT' AND EXISTS (
                  SELECT 1 FROM sale_line_component slc
                  INNER JOIN sale_line sl
                      ON sl.tenant_id = slc.tenant_id AND sl.id = slc.sale_line_id
                  INNER JOIN sale_transaction st
                      ON st.tenant_id = sl.tenant_id AND st.id = sl.transaction_id
                  WHERE slc.tenant_id = :tenantId
                    AND slc.id = il.reference_id
                    AND st.status != 'CANCELLED'
                    AND st.settled_at >= :startAt
                    AND st.settled_at <= :endAt
              ))
              OR
              (il.reference_type = 'SALE_LINE_SERVICE' AND EXISTS (
                  SELECT 1 FROM sale_line_service sls
                  INNER JOIN sale_line sl
                      ON sl.tenant_id = sls.tenant_id AND sl.id = sls.sale_line_id
                  INNER JOIN sale_transaction st
                      ON st.tenant_id = sl.tenant_id AND st.id = sl.transaction_id
                  WHERE sls.tenant_id = :tenantId
                    AND sls.id = il.reference_id
                    AND st.status != 'CANCELLED'
                    AND st.settled_at >= :startAt
                    AND st.settled_at <= :endAt
              ))
          )
        """
    )
    suspend fun getSaleFifoAllocatedCostsInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): List<Long>

    @Query(
        """
        SELECT pcl.*
        FROM purchase_correction_line pcl
        INNER JOIN purchase_correction pc
            ON pc.tenant_id = pcl.tenant_id AND pc.id = pcl.purchase_correction_id
        WHERE pcl.tenant_id = :tenantId
          AND pc.status = 'APPLIED'
          AND pc.applied_at IS NOT NULL
          AND pc.applied_at >= :startAt
          AND pc.applied_at <= :endAt
        ORDER BY pc.applied_at ASC, pcl.rowid ASC
        """
    )
    suspend fun getAppliedPurchaseCorrectionLinesInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): List<PurchaseCorrectionLineEntity>

    @Query(
        """
        SELECT COUNT(*)
        FROM purchase_correction
        WHERE tenant_id = :tenantId
          AND status = 'APPLIED'
          AND applied_at IS NOT NULL
          AND applied_at >= :startAt
          AND applied_at <= :endAt
        """
    )
    suspend fun countAppliedPurchaseCorrectionsInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): Int

    @Query(
        """
        SELECT sba.allocated_cost_total
        FROM stock_batch_allocation sba
        INNER JOIN inventory_ledger il
            ON il.tenant_id = sba.tenant_id AND il.id = sba.inventory_ledger_id
        WHERE sba.tenant_id = :tenantId
          AND il.movement_type IN ('ADJUSTMENT_OUT', 'NON_SALE_OUT')
          AND il.occurred_at >= :startAt
          AND il.occurred_at <= :endAt
        """
    )
    suspend fun getAdjustmentOutAllocatedCostsInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): List<Long>
}


/**
 * DAO inti keranjang, checkout attempt, transaksi, payment, dan diskon snapshot.
 */
@Dao
interface SalesCoreDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCart(cart: CartEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCartLine(line: CartLineEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCheckoutAttempt(attempt: CheckoutAttemptEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSaleTransaction(transaction: SaleTransactionEntity)

    @Query("SELECT * FROM sale_transaction WHERE tenant_id = :tenantId AND id = :transactionId LIMIT 1")
    suspend fun getSaleTransaction(tenantId: String, transactionId: String): SaleTransactionEntity?

    @Query("SELECT * FROM sale_transaction WHERE tenant_id = :tenantId ORDER BY settled_at DESC")
    fun observeSaleTransactions(tenantId: String): Flow<List<SaleTransactionEntity>>

    @Query(
        """
        SELECT * FROM sale_transaction
        WHERE tenant_id = :tenantId
          AND status = 'SETTLED'
          AND settled_at >= :sinceEpochMillis
        ORDER BY settled_at DESC
        """
    )
    suspend fun getSettledSaleTransactionsSince(
        tenantId: String,
        sinceEpochMillis: Long
    ): List<SaleTransactionEntity>

    @Query(
        """
        SELECT
            sl.transaction_id AS transactionId,
            st.settled_at AS settledAt,
            sl.product_id AS productId,
            sl.item_type AS itemType,
            sl.item_name_snapshot AS itemNameSnapshot,
            sl.quantity AS quantity,
            sl.unit_type AS unitType,
            sl.net_total AS netTotal
        FROM sale_line sl
        INNER JOIN sale_transaction st
            ON st.tenant_id = sl.tenant_id AND st.id = sl.transaction_id
        WHERE sl.tenant_id = :tenantId
          AND st.status = 'SETTLED'
          AND st.settled_at >= :sinceEpochMillis
        """
    )
    suspend fun getSettledSaleLinesSince(
        tenantId: String,
        sinceEpochMillis: Long
    ): List<DashboardSaleLineRow>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSaleLine(line: SaleLineEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSaleLineComponent(component: SaleLineComponentEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSaleLineService(service: SaleLineServiceEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDiscountPolicy(policy: DiscountPolicyEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDiscountApplication(application: DiscountApplicationEntity)
}

data class DashboardSaleLineRow(
    val transactionId: String,
    val settledAt: Long,
    val productId: String?,
    val itemType: String,
    val itemNameSnapshot: String,
    val quantity: Int,
    val unitType: String,
    val netTotal: Long
)
