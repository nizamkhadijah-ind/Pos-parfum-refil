package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LocalFragranceProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductAliasEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.domain.catalog.AliasNormalizer
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogItemDetail
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogRepository
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchFilter
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.catalog.EnsureFixedMaterialsResult
import com.sumberbarokah.posparfumrefill.domain.catalog.FixedMaterialItems
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.LocalFragranceProfileRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductAliasRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductCatalogRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.pricing.ItemPricingRecord
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.domain.pricing.PricingRepository
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeSeedSlot
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import java.util.UUID

class RoomCatalogPricingRepository(
    private val database: PosParfumDatabase,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : CatalogRepository, PricingRepository {

    private val dao get() = database.t05CatalogRecipeDao()
    private val auditDao get() = database.onboardingLicenseDao()

    override suspend fun searchCatalog(
        tenantId: TenantId,
        filter: CatalogSearchFilter
    ): List<CatalogSearchItem> {
        val cleanQuery = AliasNormalizer.normalize(filter.query)
        val likePattern = if (cleanQuery.isEmpty()) "" else "%$cleanQuery%"
        val typeStrings = filter.productTypes.map { it.name }

        val products = dao.searchDistinctProducts(
            tenantId = tenantId.value,
            includeInactive = if (filter.includeInactive) 1 else 0,
            filterByTypes = if (typeStrings.isEmpty()) 0 else 1,
            productTypes = if (typeStrings.isEmpty()) listOf("__NONE__") else typeStrings,
            likePattern = likePattern,
            limit = filter.limit,
            offset = filter.offset
        )
        if (products.isEmpty()) return emptyList()

        val productIds = products.map { it.id }
        val profilesByProduct = dao.getFragranceProfilesForProducts(tenantId.value, productIds)
            .associateBy { it.productId }
        val aliasesByProduct = dao.getAliasesForProducts(tenantId.value, productIds)
            .groupBy { it.productId }
        val inventoryByProduct = dao.getInventoryItemsByProductIds(tenantId.value, productIds)
            .associateBy { it.productId }
        val activePricings = dao.getAllActivePricings(tenantId.value)
        val pricingByProduct = activePricings.mapNotNull { p -> p.productId?.let { it to p } }.toMap()
        val pricingByInventory = activePricings.mapNotNull { p -> p.inventoryItemId?.let { it to p } }.toMap()

        return products.distinctBy { it.id }.map { prod ->
            val profile = profilesByProduct[prod.id]
            val aliases = aliasesByProduct[prod.id].orEmpty().map { it.aliasText }
            val inventory = inventoryByProduct[prod.id]
            val pricing = pricingByProduct[prod.id] ?: inventory?.let { pricingByInventory[it.id] }
            val prodType = ProductType.fromRaw(prod.productType) ?: ProductType.FRAGRANCE
            val invCat = inventory?.let { InventoryCategory.fromRaw(it.inventoryCategory) }
            val unitType = inventory?.let { UnitType.valueOf(it.unitType) } ?: prodType.defaultUnitType

            CatalogSearchItem(
                productId = ProductId(prod.id),
                productType = prodType,
                productName = prod.productName,
                brand = prod.brand,
                localDisplayName = profile?.localDisplayName,
                fragranceFamily = profile?.fragranceFamily,
                topNotes = profile?.topNotes,
                middleNotes = profile?.middleNotes,
                baseNotes = profile?.baseNotes,
                overallNotes = profile?.overallNotes,
                aliases = aliases,
                isActive = prod.isActive == 1,
                linkedInventoryItemId = inventory?.let { InventoryItemId(it.id) },
                linkedInventoryCategory = invCat,
                unitType = unitType,
                activeSellPrice = pricing?.let { Rupiah(it.sellPrice) },
                activePriceType = pricing?.let { PriceType.fromRaw(it.priceType) },
                gender = profile?.gender,
                seasonRecommendation = profile?.seasonRecommendation,
                timeOfDayRecommendation = profile?.timeOfDayRecommendation
            )
        }
    }

    override suspend fun getCatalogItemDetail(
        tenantId: TenantId,
        productId: ProductId,
        includePricingHistory: Boolean
    ): CatalogItemDetail? {
        val productEntity = dao.getProductById(tenantId.value, productId.value) ?: return null
        val profileEntity = dao.getFragranceProfile(tenantId.value, productId.value)
        val aliasEntities = dao.getAliasesForProduct(tenantId.value, productId.value)
        val inventoryEntity = dao.getInventoryItemByProductId(tenantId.value, productId.value)
        val activePricing = dao.getActivePricingByProduct(tenantId.value, productId.value)
            ?: inventoryEntity?.let { dao.getActivePricingByInventoryItem(tenantId.value, it.id) }
        val history = if (includePricingHistory) {
            dao.getPricingHistory(tenantId.value, productId.value, inventoryEntity?.id).map { it.toDomain() }
        } else {
            emptyList()
        }
        val used = isProductUsedInTransactions(tenantId, productId)

        return CatalogItemDetail(
            product = productEntity.toDomain(),
            fragranceProfile = profileEntity?.toDomain(),
            aliases = aliasEntities.map { it.toDomain() },
            linkedInventoryItem = inventoryEntity?.toDomain(),
            activePricing = activePricing?.toDomain(),
            pricingHistory = history,
            isUsedInTransactions = used
        )
    }

    override suspend fun listInventoryItems(
        tenantId: TenantId,
        includeInactive: Boolean,
        onlyRecipeComponents: Boolean,
        categories: Set<InventoryCategory>
    ): List<InventoryItemRecord> {
        val categoryStrings = categories.map { it.name }
        return dao.listInventoryItems(
            tenantId = tenantId.value,
            includeInactive = if (includeInactive) 1 else 0,
            onlyRecipeComponents = if (onlyRecipeComponents) 1 else 0,
            filterByCategories = if (categoryStrings.isEmpty()) 0 else 1,
            categories = if (categoryStrings.isEmpty()) listOf("__NONE__") else categoryStrings
        ).filterNot { RecipeSeedSlot.isGenericSeedId(it.id) }.map { it.toDomain() }
    }

    override suspend fun getInventoryItem(
        tenantId: TenantId,
        inventoryItemId: InventoryItemId
    ): InventoryItemRecord? =
        dao.getInventoryItemById(tenantId.value, inventoryItemId.value)?.toDomain()

    override suspend fun isProductUsedInTransactions(
        tenantId: TenantId,
        productId: ProductId
    ): Boolean {
        val saleCount = dao.countSaleLinesForProduct(tenantId.value, productId.value)
        val cartCount = dao.countCartLinesForProduct(tenantId.value, productId.value)
        return saleCount > 0 || cartCount > 0
    }

    override suspend fun createLocalCatalogItemAtomic(
        product: ProductCatalogRecord,
        fragranceProfile: LocalFragranceProfileRecord?,
        aliases: List<ProductAliasRecord>,
        inventoryItem: InventoryItemRecord,
        initialPricing: ItemPricingRecord?,
        actorUserId: UserId
    ): DomainResult<CatalogItemDetail> {
        return try {
            var validationFailure: DomainResult.Failure? = null
            database.withTransaction {
                when (inventoryItem.inventoryCategory) {
                    InventoryCategory.DPG -> {
                        val existingDpg = dao.listInventoryItemsByCategory(
                            tenantId = product.tenantId.value,
                            category = InventoryCategory.DPG.name
                        )
                        if (existingDpg.isNotEmpty()) {
                            validationFailure = DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Item DPG sudah tersedia dan hanya boleh satu item tetap per toko.",
                                fieldErrors = mapOf("inventory_category" to FieldValidationCode.OUT_OF_RANGE),
                                retryable = false
                            )
                            return@withTransaction
                        }
                    }
                    InventoryCategory.FIXATIVE -> {
                        val existingFixative = dao.listInventoryItemsByCategory(
                            tenantId = product.tenantId.value,
                            category = InventoryCategory.FIXATIVE.name
                        )
                        if (existingFixative.isNotEmpty()) {
                            validationFailure = DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Item Fixative sudah tersedia dan hanya boleh satu item tetap per toko.",
                                fieldErrors = mapOf("inventory_category" to FieldValidationCode.OUT_OF_RANGE),
                                retryable = false
                            )
                            return@withTransaction
                        }
                    }
                    InventoryCategory.ALCOHOL -> {
                        val targetNorm = AliasNormalizer.normalize(inventoryItem.itemName)
                        val existingAlcohols = dao.listInventoryItemsByCategory(
                            tenantId = product.tenantId.value,
                            category = InventoryCategory.ALCOHOL.name
                        )
                        val duplicate = existingAlcohols.firstOrNull {
                            AliasNormalizer.normalize(it.itemName) == targetNorm
                        }
                        if (duplicate != null) {
                            val msg = if (duplicate.isActive == 1) {
                                "Item alkohol \"${duplicate.itemName}\" sudah tersedia di toko ini."
                            } else {
                                "Item alkohol \"${duplicate.itemName}\" sudah terdaftar (nonaktif). Aktifkan kembali dari Katalog."
                            }
                            validationFailure = DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = msg,
                                fieldErrors = mapOf("product_name" to FieldValidationCode.OUT_OF_RANGE),
                                retryable = false
                            )
                            return@withTransaction
                        }
                    }
                    else -> Unit
                }

                dao.insertProduct(product.toEntity())
                if (fragranceProfile != null) {
                    dao.insertFragranceProfile(fragranceProfile.toEntity())
                }
                if (aliases.isNotEmpty()) {
                    dao.insertProductAliases(aliases.map { it.toEntity() })
                }
                dao.insertInventoryItem(inventoryItem.toEntity())
                if (initialPricing != null) {
                    dao.insertItemPricing(initialPricing.toEntity())
                }
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = product.tenantId.value,
                    actorUserId = actorUserId.value,
                    action = "CATALOG_ITEM_CREATED",
                    objectType = "product_catalog",
                    objectId = product.id.value,
                    reason = "OWNER_CREATE_LOCAL_CATALOG",
                    changeSummary = "type=${product.productType.name};name=${product.productName}",
                    occurredAt = product.createdAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            if (validationFailure != null) {
                return validationFailure!!
            }
            val loaded = getCatalogItemDetail(product.tenantId, product.id, includePricingHistory = true)
            if (loaded != null) {
                DomainResult.Success(loaded, operationId = product.id.value)
            } else {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal membaca data item katalog setelah disimpan.",
                    retryable = true
                )
            }
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Data katalog atau alias berduplikasi.",
                retryable = false
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan item katalog ke database lokal.",
                retryable = true
            )
        }
    }

    override suspend fun updateLocalCatalogItemAtomic(
        product: ProductCatalogRecord,
        fragranceProfile: LocalFragranceProfileRecord?,
        updatedItemName: String?,
        actorUserId: UserId
    ): DomainResult<CatalogItemDetail> {
        return try {
            var found = true
            database.withTransaction {
                val updatedRows = dao.updateProduct(product.toEntity())
                if (updatedRows == 0) {
                    found = false
                    return@withTransaction
                }
                if (fragranceProfile != null) {
                    val existingProfile = dao.getFragranceProfile(product.tenantId.value, product.id.value)
                    if (existingProfile == null) {
                        dao.insertFragranceProfile(fragranceProfile.toEntity())
                    } else {
                        dao.updateFragranceProfile(fragranceProfile.copy(id = existingProfile.id).toEntity())
                    }
                }
                val existingInv = dao.getInventoryItemByProductId(product.tenantId.value, product.id.value)
                if (existingInv != null && !updatedItemName.isNullOrBlank()) {
                    dao.updateInventoryItem(
                        existingInv.copy(
                            itemName = updatedItemName,
                            updatedAt = product.updatedAtEpochMillis
                        )
                    )
                }
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = product.tenantId.value,
                    actorUserId = actorUserId.value,
                    action = "CATALOG_ITEM_UPDATED",
                    objectType = "product_catalog",
                    objectId = product.id.value,
                    reason = "OWNER_UPDATE_LOCAL_CATALOG",
                    changeSummary = "name=${product.productName}",
                    occurredAt = product.updatedAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            if (!found) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Item katalog tidak ditemukan.",
                    retryable = false
                )
            }
            val loaded = getCatalogItemDetail(product.tenantId, product.id, includePricingHistory = true)!!
            DomainResult.Success(loaded, operationId = product.id.value)
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui item katalog.",
                retryable = true
            )
        }
    }

    override suspend fun setCatalogItemActiveAtomic(
        tenantId: TenantId,
        productId: ProductId,
        isActive: Boolean,
        actorUserId: UserId,
        updatedAtEpochMillis: Long
    ): DomainResult<CatalogItemDetail> {
        return try {
            var found = true
            database.withTransaction {
                val existing = dao.getProductById(tenantId.value, productId.value)
                if (existing == null) {
                    found = false
                    return@withTransaction
                }
                val activeInt = if (isActive) 1 else 0
                dao.updateProduct(existing.copy(isActive = activeInt, updatedAt = updatedAtEpochMillis))
                dao.getFragranceProfile(tenantId.value, productId.value)?.let { profile ->
                    dao.updateFragranceProfile(profile.copy(isActive = activeInt))
                }
                dao.getInventoryItemByProductId(tenantId.value, productId.value)?.let { inv ->
                    dao.updateInventoryItem(inv.copy(isActive = activeInt, updatedAt = updatedAtEpochMillis))
                }
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = tenantId.value,
                    actorUserId = actorUserId.value,
                    action = "CATALOG_ITEM_STATUS_CHANGED",
                    objectType = "product_catalog",
                    objectId = productId.value,
                    reason = if (isActive) "OWNER_ACTIVATE_CATALOG" else "OWNER_DEACTIVATE_CATALOG",
                    changeSummary = "is_active=$activeInt",
                    occurredAt = updatedAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            if (!found) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Item katalog tidak ditemukan.",
                    retryable = false
                )
            }
            val loaded = getCatalogItemDetail(tenantId, productId, includePricingHistory = true)!!
            DomainResult.Success(loaded, operationId = productId.value)
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal mengubah status aktif item katalog.",
                retryable = true
            )
        }
    }

    override suspend fun replaceProductAliasesAtomic(
        tenantId: TenantId,
        productId: ProductId,
        aliases: List<ProductAliasRecord>,
        actorUserId: UserId,
        occurredAtEpochMillis: Long
    ): DomainResult<List<ProductAliasRecord>> {
        return try {
            database.withTransaction {
                dao.deleteAliasesByProduct(tenantId.value, productId.value)
                if (aliases.isNotEmpty()) {
                    dao.insertProductAliases(aliases.map { it.toEntity() })
                }
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = tenantId.value,
                    actorUserId = actorUserId.value,
                    action = "PRODUCT_ALIAS_UPDATED",
                    objectType = "product_catalog",
                    objectId = productId.value,
                    reason = "OWNER_MANAGE_ALIASES",
                    changeSummary = "alias_count=${aliases.size}",
                    occurredAt = occurredAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            val stored = dao.getAliasesForProduct(tenantId.value, productId.value).map { it.toDomain() }
            DomainResult.Success(stored, operationId = productId.value)
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Terdapat alias yang duplikat pada produk yang sama.",
                retryable = false
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui alias produk.",
                retryable = true
            )
        }
    }

    override suspend fun deleteCatalogItemIfUnusedAtomic(
        tenantId: TenantId,
        productId: ProductId,
        actorUserId: UserId,
        occurredAtEpochMillis: Long
    ): DomainResult<Unit> {
        return try {
            var blockedReason: String? = null
            var notFound = false
            database.withTransaction {
                val existing = dao.getProductById(tenantId.value, productId.value)
                if (existing == null) {
                    notFound = true
                    return@withTransaction
                }
                val usedInTransactions = dao.countSaleLinesForProduct(tenantId.value, productId.value) > 0 ||
                    dao.countCartLinesForProduct(tenantId.value, productId.value) > 0
                if (usedInTransactions) {
                    blockedReason = "Produk pernah dipakai transaksi dan tidak dapat dihapus. Nonaktifkan produk sebagai gantinya."
                    return@withTransaction
                }
                val usedInStockOrRecipe = dao.countPurchaseLinesForProduct(tenantId.value, productId.value) > 0 ||
                    dao.countLedgerEntriesForProduct(tenantId.value, productId.value) > 0 ||
                    dao.countRecipeComponentsForProduct(tenantId.value, productId.value) > 0
                if (usedInStockOrRecipe) {
                    blockedReason = "Produk masih dipakai pada resep atau riwayat stok dan tidak dapat dihapus. Nonaktifkan produk sebagai gantinya."
                    return@withTransaction
                }

                dao.deletePricingsForUnusedProduct(tenantId.value, productId.value)
                dao.deleteAliasesByProduct(tenantId.value, productId.value)
                dao.deleteFragranceProfileByProduct(tenantId.value, productId.value)
                dao.deleteInventoryItemsByProduct(tenantId.value, productId.value)
                dao.deleteProduct(tenantId.value, productId.value)
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = tenantId.value,
                    actorUserId = actorUserId.value,
                    action = "CATALOG_ITEM_DELETED",
                    objectType = "product_catalog",
                    objectId = productId.value,
                    reason = "OWNER_DELETE_UNUSED_CATALOG",
                    changeSummary = "name=${existing.productName}",
                    occurredAt = occurredAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            when {
                notFound -> DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Item katalog tidak ditemukan.",
                    retryable = false
                )
                blockedReason != null -> DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = blockedReason!!,
                    retryable = false
                )
                else -> DomainResult.Success(Unit, operationId = productId.value)
            }
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Produk sudah direferensikan oleh data operasional dan hanya dapat dinonaktifkan.",
                retryable = false
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menghapus item katalog.",
                retryable = false
            )
        }
    }

    override suspend fun ensureFixedMaterialItemsAtomic(
        tenantId: TenantId,
        actorUserId: UserId,
        occurredAtEpochMillis: Long
    ): DomainResult<EnsureFixedMaterialsResult> {
        return try {
            var createdCount = 0
            val fixedItems = mutableListOf<InventoryItemRecord>()
            database.withTransaction {
                val fixedSpecs = listOf(
                    InventoryCategory.DPG to FixedMaterialItems.DPG_NAME,
                    InventoryCategory.FIXATIVE to FixedMaterialItems.FIXATIVE_NAME
                )
                fixedSpecs.forEach { (category, canonicalName) ->
                    val existing = dao.listInventoryItemsByCategory(tenantId.value, category.name)
                    if (existing.isEmpty()) {
                        val productId = idGenerator()
                        val inventoryItemId = idGenerator()
                        val productEntity = ProductCatalogEntity(
                            id = productId,
                            tenantId = tenantId.value,
                            productType = ProductType.MATERIAL.name,
                            productName = canonicalName,
                            brand = null,
                            isActive = 1,
                            createdAt = occurredAtEpochMillis,
                            updatedAt = occurredAtEpochMillis
                        )
                        val inventoryEntity = InventoryItemEntity(
                            id = inventoryItemId,
                            tenantId = tenantId.value,
                            productId = productId,
                            itemName = canonicalName,
                            inventoryCategory = category.name,
                            unitType = UnitType.ML.name,
                            isRecipeComponent = 1,
                            isActive = 1,
                            createdAt = occurredAtEpochMillis,
                            updatedAt = occurredAtEpochMillis
                        )
                        dao.insertProduct(productEntity)
                        dao.insertInventoryItem(inventoryEntity)
                        AuditHashChain.append(
                            dao = auditDao,
                            tenantId = tenantId.value,
                            actorUserId = actorUserId.value,
                            action = "FIXED_MATERIAL_INITIALIZED",
                            objectType = "inventory_item",
                            objectId = inventoryItemId,
                            reason = "AUTO_INIT_FIXED_MATERIAL",
                            changeSummary = "category=${category.name};name=$canonicalName",
                            occurredAt = occurredAtEpochMillis,
                            idGenerator = idGenerator
                        )
                        createdCount++
                        fixedItems.add(inventoryEntity.toDomain())
                    } else {
                        fixedItems.add(existing.first().toDomain())
                    }
                }
            }
            DomainResult.Success(
                EnsureFixedMaterialsResult(
                    createdCount = createdCount,
                    items = fixedItems
                )
            )
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Konflik saat inisialisasi bahan tetap DPG dan Fixative.",
                retryable = true
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyiapkan item bahan tetap DPG dan Fixative.",
                retryable = true
            )
        }
    }

    // --- PricingRepository ---

    override suspend fun getActivePriceForProduct(
        tenantId: TenantId,
        productId: ProductId
    ): ItemPricingRecord? {
        dao.getActivePricingByProduct(tenantId.value, productId.value)?.let { return it.toDomain() }
        val inv = dao.getInventoryItemByProductId(tenantId.value, productId.value) ?: return null
        return dao.getActivePricingByInventoryItem(tenantId.value, inv.id)?.toDomain()
    }

    override suspend fun getActivePriceForInventoryItem(
        tenantId: TenantId,
        inventoryItemId: InventoryItemId
    ): ItemPricingRecord? =
        dao.getActivePricingByInventoryItem(tenantId.value, inventoryItemId.value)?.toDomain()

    override suspend fun getAllActivePrices(tenantId: TenantId): List<ItemPricingRecord> =
        dao.getAllActivePricings(tenantId.value).map { it.toDomain() }

    override suspend fun getPricingHistoryForProduct(
        tenantId: TenantId,
        productId: ProductId
    ): List<ItemPricingRecord> {
        val inv = dao.getInventoryItemByProductId(tenantId.value, productId.value)
        return dao.getPricingHistory(tenantId.value, productId.value, inv?.id).map { it.toDomain() }
    }

    override suspend fun setItemSellPriceAtomic(
        newPricing: ItemPricingRecord,
        actorUserId: UserId,
        reason: String
    ): DomainResult<ItemPricingRecord> {
        return try {
            database.withTransaction {
                dao.deactivateActivePricings(
                    tenantId = newPricing.tenantId.value,
                    productId = newPricing.productId?.value,
                    inventoryItemId = newPricing.inventoryItemId?.value,
                    effectiveUntil = newPricing.effectiveFromEpochMillis
                )
                dao.insertItemPricing(newPricing.toEntity())
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = newPricing.tenantId.value,
                    actorUserId = actorUserId.value,
                    action = "ITEM_PRICE_UPDATED",
                    objectType = "item_pricing",
                    objectId = newPricing.id,
                    reason = reason,
                    changeSummary = "type=${newPricing.priceType.name};sell_price=${newPricing.sellPrice.amount}",
                    occurredAt = newPricing.createdAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            DomainResult.Success(newPricing, operationId = newPricing.id)
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nilai harga atau tipe harga melanggar aturan integritas.",
                retryable = false
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan harga jual toko.",
                retryable = true
            )
        }
    }
}

internal fun ProductCatalogEntity.toDomain(): ProductCatalogRecord = ProductCatalogRecord(
    id = ProductId(id),
    tenantId = TenantId(tenantId),
    productType = ProductType.fromRaw(productType) ?: ProductType.FRAGRANCE,
    productName = productName,
    brand = brand,
    isActive = isActive == 1,
    createdAtEpochMillis = createdAt,
    updatedAtEpochMillis = updatedAt
)

internal fun ProductCatalogRecord.toEntity(): ProductCatalogEntity = ProductCatalogEntity(
    id = id.value,
    tenantId = tenantId.value,
    productType = productType.name,
    productName = productName,
    brand = brand,
    isActive = if (isActive) 1 else 0,
    createdAt = createdAtEpochMillis,
    updatedAt = updatedAtEpochMillis
)

internal fun LocalFragranceProfileEntity.toDomain(): LocalFragranceProfileRecord = LocalFragranceProfileRecord(
    id = id,
    tenantId = TenantId(tenantId),
    productId = ProductId(productId),
    centralCatalogItemId = centralCatalogItemId,
    localDisplayName = localDisplayName,
    localAlias = localAlias,
    releaseYear = releaseYear,
    gender = gender,
    fragranceFamily = fragranceFamily,
    topNotes = topNotes,
    middleNotes = middleNotes,
    baseNotes = baseNotes,
    overallNotes = overallNotes,
    seasonRecommendation = seasonRecommendation,
    timeOfDayRecommendation = timeOfDayRecommendation,
    isActive = isActive == 1
)

internal fun LocalFragranceProfileRecord.toEntity(): LocalFragranceProfileEntity = LocalFragranceProfileEntity(
    id = id,
    tenantId = tenantId.value,
    productId = productId.value,
    centralCatalogItemId = centralCatalogItemId,
    localDisplayName = localDisplayName,
    localAlias = localAlias,
    releaseYear = releaseYear,
    gender = gender,
    fragranceFamily = fragranceFamily,
    topNotes = topNotes,
    middleNotes = middleNotes,
    baseNotes = baseNotes,
    overallNotes = overallNotes,
    seasonRecommendation = seasonRecommendation,
    timeOfDayRecommendation = timeOfDayRecommendation,
    isActive = if (isActive) 1 else 0
)

internal fun ProductAliasEntity.toDomain(): ProductAliasRecord = ProductAliasRecord(
    id = id,
    tenantId = TenantId(tenantId),
    productId = ProductId(productId),
    aliasText = aliasText,
    normalizedAlias = normalizedAlias,
    createdAtEpochMillis = createdAt
)

internal fun ProductAliasRecord.toEntity(): ProductAliasEntity = ProductAliasEntity(
    id = id,
    tenantId = tenantId.value,
    productId = productId.value,
    aliasText = aliasText,
    normalizedAlias = normalizedAlias,
    createdAt = createdAtEpochMillis
)

internal fun InventoryItemEntity.toDomain(): InventoryItemRecord = InventoryItemRecord(
    id = InventoryItemId(id),
    tenantId = TenantId(tenantId),
    productId = productId?.let(::ProductId),
    itemName = itemName,
    inventoryCategory = InventoryCategory.fromRaw(inventoryCategory) ?: InventoryCategory.OTHER,
    unitType = UnitType.valueOf(unitType),
    isRecipeComponent = isRecipeComponent == 1,
    isActive = isActive == 1,
    createdAtEpochMillis = createdAt,
    updatedAtEpochMillis = updatedAt
)

internal fun InventoryItemRecord.toEntity(): InventoryItemEntity = InventoryItemEntity(
    id = id.value,
    tenantId = tenantId.value,
    productId = productId?.value,
    itemName = itemName,
    inventoryCategory = inventoryCategory.name,
    unitType = unitType.name,
    isRecipeComponent = if (isRecipeComponent) 1 else 0,
    isActive = if (isActive) 1 else 0,
    createdAt = createdAtEpochMillis,
    updatedAt = updatedAtEpochMillis
)

internal fun ItemPricingEntity.toDomain(): ItemPricingRecord = ItemPricingRecord(
    id = id,
    tenantId = TenantId(tenantId),
    productId = productId?.let(::ProductId),
    inventoryItemId = inventoryItemId?.let(::InventoryItemId),
    priceType = PriceType.fromRaw(priceType) ?: PriceType.SEED_SELL_PER_ML,
    sellPrice = Rupiah(sellPrice),
    effectiveFromEpochMillis = effectiveFrom,
    effectiveUntilEpochMillis = effectiveUntil,
    isActive = isActive == 1,
    createdAtEpochMillis = createdAt
)

internal fun ItemPricingRecord.toEntity(): ItemPricingEntity = ItemPricingEntity(
    id = id,
    tenantId = tenantId.value,
    productId = productId?.value,
    inventoryItemId = inventoryItemId?.value,
    priceType = priceType.name,
    sellPrice = sellPrice.amount,
    effectiveFrom = effectiveFromEpochMillis,
    effectiveUntil = effectiveUntilEpochMillis,
    isActive = if (isActive) 1 else 0,
    createdAt = createdAtEpochMillis
)
