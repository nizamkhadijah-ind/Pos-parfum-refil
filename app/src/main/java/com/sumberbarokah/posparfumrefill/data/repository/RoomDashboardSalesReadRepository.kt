package com.sumberbarokah.posparfumrefill.data.repository

import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.domain.catalog.DashboardRawSaleLine
import com.sumberbarokah.posparfumrefill.domain.catalog.DashboardRawTransaction
import com.sumberbarokah.posparfumrefill.domain.catalog.DashboardSalesReadRepository
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryStockStatusCounts
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeSeedSlot

/**
 * Implementasi read-only ringkasan penjualan & status jumlah stok Beranda.
 * Tidak mengubah skema database dan tidak mengembalikan data harga modal/HPP.
 */
class RoomDashboardSalesReadRepository(
    private val database: PosParfumDatabase
) : DashboardSalesReadRepository {

    private val salesDao get() = database.salesCoreDao()
    private val stockDao get() = database.catalogStockCoreDao()

    override suspend fun getSettledSalesSince(
        tenantId: TenantId,
        sinceEpochMillis: Long
    ): Pair<List<DashboardRawTransaction>, List<DashboardRawSaleLine>> {
        val transactions = salesDao.getSettledSaleTransactionsSince(
            tenantId = tenantId.value,
            sinceEpochMillis = sinceEpochMillis
        ).map { entity ->
            DashboardRawTransaction(
                id = entity.id,
                transactionNumber = entity.transactionNumber,
                grandTotalIdr = entity.grandTotal,
                settledAtEpochMillis = entity.settledAt,
                status = entity.status
            )
        }

        val lines = salesDao.getSettledSaleLinesSince(
            tenantId = tenantId.value,
            sinceEpochMillis = sinceEpochMillis
        ).map { row ->
            DashboardRawSaleLine(
                transactionId = row.transactionId,
                settledAtEpochMillis = row.settledAt,
                productId = row.productId,
                itemType = row.itemType,
                itemNameSnapshot = row.itemNameSnapshot,
                quantity = row.quantity,
                unitType = row.unitType,
                netTotalIdr = row.netTotal
            )
        }

        return transactions to lines
    }

    override suspend fun getInventoryStockStatusCounts(
        tenantId: TenantId
    ): InventoryStockStatusCounts {
        val activeItems = stockDao.getAllInventoryItemsByTenant(tenantId.value)
            .filter { it.isActive == 1 && !RecipeSeedSlot.isGenericSeedId(it.id) }
        if (activeItems.isEmpty()) {
            return InventoryStockStatusCounts(activeItemCount = 0, outOfStockItemCount = 0)
        }
        val remainingByItemId = stockDao.getAllInventoryBatchesByTenant(tenantId.value)
            .groupBy { it.inventoryItemId }
            .mapValues { (_, batches) -> batches.sumOf { it.remainingQuantity } }
        val outOfStockCount = activeItems.count { item ->
            (remainingByItemId[item.id] ?: 0) <= 0
        }
        return InventoryStockStatusCounts(
            activeItemCount = activeItems.size,
            outOfStockItemCount = outOfStockCount
        )
    }
}
