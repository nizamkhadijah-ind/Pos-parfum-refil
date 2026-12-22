package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LocalFragranceProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantCentralCatalogSelectionEntity
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogItem
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.TenantCentralCatalogRepository
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.TenantCentralCatalogSelectionRecord
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.ToggleCentralCatalogSelectionResult
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.UnpricedCentralCatalogItem
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import java.util.UUID

/**
 * Implementasi Room untuk persistensi pilihan katalog pusat per tenant.
 *
 * Prinsip T15:
 * - Tidak menyalin 3.000 baris ke database tenant.
 * - Aktivasi bersifat idempoten (1 UUID per tenant -> maksimal 1 product_catalog + profile + inventory_item).
 * - Menonaktifkan pilihan hanya mengubah `is_selected = 0` dan `product_catalog.is_active = 0`;
 *   harga, stok, resep, dan riwayat transaksi tidak pernah dihapus.
 */
class RoomTenantCentralCatalogRepository(
    private val database: PosParfumDatabase,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : TenantCentralCatalogRepository {

    private val selectionDao get() = database.tenantCentralCatalogSelectionDao()
    private val catalogDao get() = database.t05CatalogRecipeDao()
    private val auditDao get() = database.onboardingLicenseDao()

    override suspend fun getSelections(tenantId: TenantId): List<TenantCentralCatalogSelectionRecord> =
        selectionDao.getAllByTenant(tenantId.value).map { it.toDomain() }

    override suspend fun getSelectedUuids(tenantId: TenantId): Set<String> =
        selectionDao.getSelectedByTenant(tenantId.value).mapTo(HashSet()) { it.centralCatalogItemUuid }

    override suspend fun getLinkedCatalogInfo(tenantId: TenantId): Map<String, Pair<ProductId, Rupiah?>> {
        val profiles = selectionDao.getAllLinkedCentralProfiles(tenantId.value)
        if (profiles.isEmpty()) return emptyMap()
        val activePricings = catalogDao.getAllActivePricings(tenantId.value)
        val priceByProduct = activePricings
            .filter { it.productId != null && it.sellPrice > 0L }
            .associateBy({ it.productId!! }, { Rupiah(it.sellPrice) })

        val result = HashMap<String, Pair<ProductId, Rupiah?>>(profiles.size)
        for (profile in profiles) {
            val uuid = profile.centralCatalogItemId ?: continue
            result[uuid] = ProductId(profile.productId) to priceByProduct[profile.productId]
        }
        return result
    }

    override suspend fun setSelectionAtomic(
        tenantId: TenantId,
        item: CentralCatalogItem,
        selected: Boolean,
        actorUserId: UserId,
        nowEpochMillis: Long
    ): DomainResult<ToggleCentralCatalogSelectionResult> {
        return try {
            database.withTransaction {
                val existingSel = selectionDao.getByTenantAndUuid(tenantId.value, item.id)
                val existingProfile = selectionDao.getFragranceProfileByCentralUuid(tenantId.value, item.id)

                val productId: String
                val inventoryItemId: String?
                var createdNewLink = false

                if (selected) {
                    selectionDao.upsert(
                        TenantCentralCatalogSelectionEntity(
                            tenantId = tenantId.value,
                            centralCatalogItemUuid = item.id,
                            isSelected = 1,
                            selectedAt = existingSel?.selectedAt ?: nowEpochMillis,
                            updatedAt = nowEpochMillis
                        )
                    )

                    if (existingProfile != null) {
                        productId = existingProfile.productId
                        val existingProduct = catalogDao.getProductById(tenantId.value, productId)
                        if (existingProduct != null) {
                            catalogDao.updateProduct(
                                existingProduct.copy(
                                    isActive = 1,
                                    updatedAt = nowEpochMillis
                                )
                            )
                        }
                        catalogDao.updateFragranceProfile(
                            existingProfile.copy(isActive = 1)
                        )
                        val existingInv = catalogDao.getInventoryItemByProductId(tenantId.value, productId)
                        if (existingInv != null) {
                            catalogDao.updateInventoryItem(
                                existingInv.copy(isActive = 1, updatedAt = nowEpochMillis)
                            )
                            inventoryItemId = existingInv.id
                        } else {
                            inventoryItemId = null
                        }
                    } else {
                        createdNewLink = true
                        productId = idGenerator()
                        val profileId = idGenerator()
                        val invId = idGenerator()
                        inventoryItemId = invId

                        catalogDao.insertProduct(
                            ProductCatalogEntity(
                                id = productId,
                                tenantId = tenantId.value,
                                productType = ProductType.FRAGRANCE.name,
                                productName = item.name.trim(),
                                brand = item.brand.trim().ifEmpty { null },
                                isActive = 1,
                                createdAt = nowEpochMillis,
                                updatedAt = nowEpochMillis
                            )
                        )
                        catalogDao.insertFragranceProfile(
                            LocalFragranceProfileEntity(
                                id = profileId,
                                tenantId = tenantId.value,
                                productId = productId,
                                centralCatalogItemId = item.id,
                                localDisplayName = null,
                                localAlias = null,
                                releaseYear = null,
                                gender = item.gender.trim().ifEmpty { null },
                                fragranceFamily = item.fragranceFamily.trim().ifEmpty { null },
                                topNotes = item.topNotes.trim().ifEmpty { null },
                                middleNotes = item.middleNotes.trim().ifEmpty { null },
                                baseNotes = item.baseNotes.trim().ifEmpty { null },
                                overallNotes = item.displayOverallNotes.trim().ifEmpty { null },
                                seasonRecommendation = item.seasonRecommendation.trim().ifEmpty { null },
                                timeOfDayRecommendation = item.timeOfDayRecommendation.trim().ifEmpty { null },
                                isActive = 1
                            )
                        )
                        catalogDao.insertInventoryItem(
                            InventoryItemEntity(
                                id = invId,
                                tenantId = tenantId.value,
                                productId = productId,
                                itemName = listOf(item.brand.trim(), item.name.trim())
                                    .filter { it.isNotEmpty() }
                                    .joinToString(" "),
                                inventoryCategory = InventoryCategory.SEED.name,
                                unitType = UnitType.ML.name,
                                isRecipeComponent = 1,
                                isActive = 1,
                                createdAt = nowEpochMillis,
                                updatedAt = nowEpochMillis
                            )
                        )
                    }
                } else {
                    selectionDao.upsert(
                        TenantCentralCatalogSelectionEntity(
                            tenantId = tenantId.value,
                            centralCatalogItemUuid = item.id,
                            isSelected = 0,
                            selectedAt = existingSel?.selectedAt ?: nowEpochMillis,
                            updatedAt = nowEpochMillis
                        )
                    )
                    if (existingProfile != null) {
                        productId = existingProfile.productId
                        val existingProduct = catalogDao.getProductById(tenantId.value, productId)
                        if (existingProduct != null) {
                            catalogDao.updateProduct(
                                existingProduct.copy(
                                    isActive = 0,
                                    updatedAt = nowEpochMillis
                                )
                            )
                        }
                        catalogDao.updateFragranceProfile(existingProfile.copy(isActive = 0))
                        inventoryItemId = catalogDao.getInventoryItemByProductId(tenantId.value, productId)?.id
                    } else {
                        return@withTransaction DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Parfum ini belum diaktifkan pada katalog toko.",
                            retryable = false
                        )
                    }
                }

                val activePricing = catalogDao.getActivePricingByProduct(tenantId.value, productId)
                val hasValidPrice = activePricing != null && activePricing.sellPrice > 0L

                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = tenantId.value,
                    actorUserId = actorUserId.value,
                    action = if (selected) "CENTRAL_CATALOG_SELECTED" else "CENTRAL_CATALOG_DESELECTED",
                    objectType = "tenant_central_catalog_selection",
                    objectId = item.id,
                    reason = if (selected) "OWNER_ENABLE_CENTRAL_ITEM" else "OWNER_DISABLE_CENTRAL_ITEM",
                    changeSummary = "productId=$productId;createdNew=$createdNewLink;hasPrice=$hasValidPrice",
                    occurredAt = nowEpochMillis,
                    idGenerator = idGenerator
                )

                DomainResult.Success(
                    ToggleCentralCatalogSelectionResult(
                        centralCatalogUuid = item.id,
                        isSelected = selected,
                        productId = ProductId(productId),
                        inventoryItemId = inventoryItemId?.let(::InventoryItemId),
                        createdNewLocalLink = createdNewLink,
                        hasConfiguredSellPrice = hasValidPrice
                    )
                )
            }
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan pilihan katalog pusat ke database lokal.",
                retryable = true
            )
        }
    }

    override suspend fun listUnpricedSelectedItems(tenantId: TenantId): List<UnpricedCentralCatalogItem> {
        val selectedUuids = selectionDao.getSelectedByTenant(tenantId.value)
            .mapTo(HashSet()) { it.centralCatalogItemUuid }
        if (selectedUuids.isEmpty()) return emptyList()

        val profiles = selectionDao.getAllLinkedCentralProfiles(tenantId.value)
            .filter { it.centralCatalogItemId != null && it.centralCatalogItemId in selectedUuids }
        if (profiles.isEmpty()) return emptyList()

        val productIds = profiles.map { it.productId }
        val invByProduct = catalogDao.getInventoryItemsByProductIds(tenantId.value, productIds)
            .associateBy { it.productId }
        val activePricings = catalogDao.getAllActivePricings(tenantId.value)
        val priceByProduct = activePricings
            .filter { it.productId != null }
            .associateBy { it.productId!! }

        val result = ArrayList<UnpricedCentralCatalogItem>()
        for (profile in profiles) {
            val uuid = profile.centralCatalogItemId ?: continue
            val product = catalogDao.getProductById(tenantId.value, profile.productId) ?: continue
            val pricing = priceByProduct[product.id]
            if (pricing == null || pricing.sellPrice <= 0L) {
                result += UnpricedCentralCatalogItem(
                    productId = ProductId(product.id),
                    inventoryItemId = invByProduct[product.id]?.id?.let(::InventoryItemId),
                    centralCatalogUuid = uuid,
                    brand = product.brand,
                    productName = product.productName,
                    currentPrice = pricing?.let { Rupiah(it.sellPrice) }
                )
            }
        }
        return result.sortedBy { "${it.brand.orEmpty()} ${it.productName}".lowercase() }
    }

    override suspend fun setPricesBulkAtomic(
        tenantId: TenantId,
        pricePerMlByProductId: Map<ProductId, Rupiah>,
        actorUserId: UserId,
        nowEpochMillis: Long
    ): DomainResult<Int> {
        return try {
            database.withTransaction {
                var updatedCount = 0
                for ((productId, price) in pricePerMlByProductId) {
                    if (price.amount <= 0L) {
                        return@withTransaction DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Harga jual per ml harus lebih dari Rp0.",
                            retryable = false
                        )
                    }
                    val product = catalogDao.getProductById(tenantId.value, productId.value)
                        ?: return@withTransaction DomainResult.Failure(
                            code = ErrorCode.TENANT_MISMATCH,
                            safeMessage = "Produk tidak ditemukan pada toko aktif.",
                            retryable = false
                        )
                    val profile = catalogDao.getFragranceProfile(tenantId.value, product.id)
                    if (profile?.centralCatalogItemId == null) {
                        return@withTransaction DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Produk bukan berasal dari katalog pusat.",
                            retryable = false
                        )
                    }
                    val invItem = catalogDao.getInventoryItemByProductId(tenantId.value, product.id)
                    catalogDao.deactivateActivePricings(
                        tenantId = tenantId.value,
                        productId = product.id,
                        inventoryItemId = invItem?.id,
                        effectiveUntil = nowEpochMillis
                    )
                    catalogDao.insertItemPricing(
                        ItemPricingEntity(
                            id = idGenerator(),
                            tenantId = tenantId.value,
                            productId = product.id,
                            inventoryItemId = invItem?.id,
                            priceType = PriceType.SEED_SELL_PER_ML.name,
                            sellPrice = price.amount,
                            effectiveFrom = nowEpochMillis,
                            effectiveUntil = null,
                            isActive = 1,
                            createdAt = nowEpochMillis
                        )
                    )
                    updatedCount++
                }
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = tenantId.value,
                    actorUserId = actorUserId.value,
                    action = "CENTRAL_CATALOG_BULK_PRICING",
                    objectType = "item_pricing",
                    objectId = "bulk_${pricePerMlByProductId.size}",
                    reason = "OWNER_SET_CENTRAL_PRICES",
                    changeSummary = "updatedCount=$updatedCount",
                    occurredAt = nowEpochMillis,
                    idGenerator = idGenerator
                )
                DomainResult.Success(updatedCount)
            }
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan harga jual katalog pusat.",
                retryable = true
            )
        }
    }

    private fun TenantCentralCatalogSelectionEntity.toDomain(): TenantCentralCatalogSelectionRecord =
        TenantCentralCatalogSelectionRecord(
            tenantId = TenantId(tenantId),
            centralCatalogItemUuid = centralCatalogItemUuid,
            isSelected = isSelected == 1,
            selectedAtEpochMillis = selectedAt,
            updatedAtEpochMillis = updatedAt
        )
}
