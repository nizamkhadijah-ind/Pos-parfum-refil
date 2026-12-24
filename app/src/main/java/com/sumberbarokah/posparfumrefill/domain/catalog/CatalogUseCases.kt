package com.sumberbarokah.posparfumrefill.domain.catalog

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.pricing.ItemPricingRecord
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.validation.DomainValidators
import java.util.UUID

internal object T05AccessPolicy {
    fun requireCatalogReadAccess(session: SessionContext): DomainResult<Unit> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth

        if (session.licenseState.subscriptionStatus == SubscriptionStatus.RECOVERY_MODE) {
            return DomainResult.Failure(
                code = ErrorCode.LICENSE_EXPIRED,
                safeMessage = "Recovery Mode aktif. Hanya perpanjangan lisensi dan ekspor backup yang diizinkan.",
                retryable = false
            )
        }

        return session.requirePermission("VIEW_ACTIVE_CATALOG")
    }

    fun requireOwnerConfigAccess(
        session: SessionContext,
        permissionCode: String
    ): DomainResult<Unit> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth

        val perm = session.requirePermission(permissionCode)
        if (perm is DomainResult.Failure) return perm

        return session.requireEntitlement("LOCAL_CATALOG")
    }
}

class SearchCatalogUseCase(
    private val catalogRepository: CatalogRepository
) {
    suspend fun execute(
        session: SessionContext,
        filter: CatalogSearchFilter = CatalogSearchFilter()
    ): DomainResult<List<CatalogSearchItem>> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        val effectiveIncludeInactive = if (session.role == UserRole.OWNER) {
            filter.includeInactive
        } else {
            false
        }
        val safeFilter = filter.copy(
            query = filter.query.trim(),
            includeInactive = effectiveIncludeInactive,
            limit = filter.limit.coerceIn(1, MAX_PAGE_SIZE),
            offset = filter.offset.coerceAtLeast(0)
        )
        val raw = catalogRepository.searchCatalog(session.tenantId, safeFilter)
        val deduplicated = raw.distinctBy { it.productId }
        return DomainResult.Success(deduplicated)
    }

    companion object {
        const val MAX_PAGE_SIZE = 2000
    }
}

class GetCatalogItemDetailUseCase(
    private val catalogRepository: CatalogRepository
) {
    suspend fun execute(
        session: SessionContext,
        productId: ProductId
    ): DomainResult<CatalogItemDetail> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        val isOwner = session.role == UserRole.OWNER && session.hasPermission("MANAGE_PRICING")
        val detail = catalogRepository.getCatalogItemDetail(
            tenantId = session.tenantId,
            productId = productId,
            includePricingHistory = isOwner
        ) ?: return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Item katalog tidak ditemukan untuk toko aktif.",
            retryable = false
        )

        if (session.role != UserRole.OWNER && !detail.product.isActive) {
            return DomainResult.Failure(
                code = ErrorCode.ITEM_INACTIVE,
                safeMessage = "Item katalog sedang tidak aktif.",
                retryable = false
            )
        }

        return DomainResult.Success(detail)
    }
}

class ListInventoryItemsUseCase(
    private val catalogRepository: CatalogRepository
) {
    suspend fun execute(
        session: SessionContext,
        includeInactive: Boolean = false,
        onlyRecipeComponents: Boolean = false,
        categories: Set<InventoryCategory> = emptySet()
    ): DomainResult<List<InventoryItemRecord>> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        val effectiveIncludeInactive = if (session.role == UserRole.OWNER) includeInactive else false
        val items = catalogRepository.listInventoryItems(
            tenantId = session.tenantId,
            includeInactive = effectiveIncludeInactive,
            onlyRecipeComponents = onlyRecipeComponents,
            categories = categories
        )
        return DomainResult.Success(items)
    }
}

class CreateLocalCatalogItemUseCase(
    private val catalogRepository: CatalogRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(
        session: SessionContext,
        input: CreateLocalCatalogItemInput
    ): DomainResult<CatalogItemDetail> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_LOCAL_CATALOG")
        if (access is DomainResult.Failure) return access

        val trimmedName = AliasNormalizer.cleanDisplayText(input.productName)
        if (trimmedName.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama produk wajib diisi.",
                fieldErrors = mapOf("product_name" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        val categoryError = validateCategoryMapping(input.productType, input.inventoryCategory, input.unitType)
        if (categoryError != null) return categoryError

        val now = clockProvider.nowEpochMillis()
        val productId = ProductId(idGenerator())
        val brand = input.brand?.trim()?.takeIf { it.isNotEmpty() }

        val product = ProductCatalogRecord(
            id = productId,
            tenantId = session.tenantId,
            productType = input.productType,
            productName = trimmedName,
            brand = brand,
            isActive = true,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now
        )

        val fragranceProfile = buildFragranceProfileIfSupported(
            productType = input.productType,
            profileInput = input.fragranceProfile,
            productId = productId,
            tenantId = session.tenantId
        )

        val aliasRecords = buildUniqueAliases(
            rawAliases = input.aliases + listOfNotNull(input.fragranceProfile?.localAlias),
            productId = productId,
            tenantId = session.tenantId,
            createdAt = now
        )

        val inventoryItemId = InventoryItemId(idGenerator())
        val inventoryItemName = input.inventoryItemName?.let(AliasNormalizer::cleanDisplayText)
            ?.takeIf { it.isNotEmpty() }
            ?: defaultInventoryItemName(input.productType, trimmedName, fragranceProfile?.localDisplayName)

        val inventoryItem = InventoryItemRecord(
            id = inventoryItemId,
            tenantId = session.tenantId,
            productId = productId,
            itemName = inventoryItemName,
            inventoryCategory = input.inventoryCategory,
            unitType = input.unitType,
            isRecipeComponent = input.isRecipeComponent,
            isActive = true,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now
        )

        val initialPricing = if (input.initialSellPriceIdr != null) {
            val permPricing = session.requirePermission("MANAGE_PRICING")
            if (permPricing is DomainResult.Failure) return permPricing

            val rupiahRes = DomainValidators.validateRupiah(input.initialSellPriceIdr, "sell_price")
            if (rupiahRes is DomainResult.Failure) return rupiahRes
            val sellPrice = (rupiahRes as DomainResult.Success).data

            val resolvedPriceType = input.initialPriceType ?: input.inventoryCategory.expectedPriceType
            if (resolvedPriceType != input.inventoryCategory.expectedPriceType) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Tipe harga tidak sesuai dengan kategori produk atau bahan.",
                    fieldErrors = mapOf("price_type" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }

            ItemPricingRecord(
                id = idGenerator(),
                tenantId = session.tenantId,
                productId = if (resolvedPriceType == PriceType.MATERIAL_SELL_PER_ML) null else productId,
                inventoryItemId = inventoryItemId,
                priceType = resolvedPriceType,
                sellPrice = sellPrice,
                effectiveFromEpochMillis = now,
                effectiveUntilEpochMillis = null,
                isActive = true,
                createdAtEpochMillis = now
            )
        } else {
            null
        }

        return catalogRepository.createLocalCatalogItemAtomic(
            product = product,
            fragranceProfile = fragranceProfile,
            aliases = aliasRecords,
            inventoryItem = inventoryItem,
            initialPricing = initialPricing,
            actorUserId = session.userId
        )
    }

    private fun validateCategoryMapping(
        productType: ProductType,
        inventoryCategory: InventoryCategory,
        unitType: UnitType
    ): DomainResult.Failure? {
        val allowedCategory = when (productType) {
            ProductType.FRAGRANCE, ProductType.SEED -> inventoryCategory == InventoryCategory.SEED
            ProductType.BOTTLE -> inventoryCategory == InventoryCategory.BOTTLE
            ProductType.PERFUME_BAG -> inventoryCategory == InventoryCategory.PERFUME_BAG
            ProductType.ACCESSORY -> inventoryCategory == InventoryCategory.ACCESSORY
            ProductType.MATERIAL -> inventoryCategory in setOf(
                InventoryCategory.ALCOHOL,
                InventoryCategory.DPG,
                InventoryCategory.FIXATIVE,
                InventoryCategory.METANOL,
                InventoryCategory.OTHER
            )
        }
        if (!allowedCategory) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kategori inventori tidak sesuai dengan jenis produk ${productType.name}.",
                fieldErrors = mapOf("inventory_category" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        val expectedUnit = when (inventoryCategory) {
            InventoryCategory.BOTTLE,
            InventoryCategory.PERFUME_BAG,
            InventoryCategory.ACCESSORY,
            InventoryCategory.OTHER -> UnitType.UNIT
            InventoryCategory.SEED,
            InventoryCategory.ALCOHOL,
            InventoryCategory.DPG,
            InventoryCategory.FIXATIVE,
            InventoryCategory.METANOL -> UnitType.ML
        }
        if (unitType != expectedUnit) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Satuan inventori untuk ${inventoryCategory.name} harus ${expectedUnit.name}.",
                fieldErrors = mapOf("unit_type" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }
        return null
    }

    private fun defaultInventoryItemName(
        productType: ProductType,
        productName: String,
        localDisplayName: String?
    ): String = when (productType) {
        ProductType.FRAGRANCE, ProductType.SEED -> "Bibit ${localDisplayName?.takeIf { it.isNotBlank() } ?: productName}"
        else -> productName
    }

    private fun buildFragranceProfileIfSupported(
        productType: ProductType,
        profileInput: LocalFragranceProfileInput?,
        productId: ProductId,
        tenantId: com.sumberbarokah.posparfumrefill.domain.model.TenantId
    ): LocalFragranceProfileRecord? {
        if (!productType.supportsFragranceProfile || profileInput == null) return null
        val top = profileInput.topNotes?.trim()?.takeIf { it.isNotEmpty() }
        val mid = profileInput.middleNotes?.trim()?.takeIf { it.isNotEmpty() }
        val base = profileInput.baseNotes?.trim()?.takeIf { it.isNotEmpty() }
        val overall = NotesComposer.resolveOverallNotes(profileInput.overallNotes, top, mid, base)

        return LocalFragranceProfileRecord(
            id = idGenerator(),
            tenantId = tenantId,
            productId = productId,
            centralCatalogItemId = null,
            localDisplayName = profileInput.localDisplayName?.trim()?.takeIf { it.isNotEmpty() },
            localAlias = profileInput.localAlias?.trim()?.takeIf { it.isNotEmpty() },
            releaseYear = profileInput.releaseYear,
            gender = profileInput.gender?.trim()?.takeIf { it.isNotEmpty() },
            fragranceFamily = profileInput.fragranceFamily?.trim()?.takeIf { it.isNotEmpty() },
            topNotes = top,
            middleNotes = mid,
            baseNotes = base,
            overallNotes = overall,
            seasonRecommendation = profileInput.seasonRecommendation?.trim()?.takeIf { it.isNotEmpty() },
            timeOfDayRecommendation = profileInput.timeOfDayRecommendation?.trim()?.takeIf { it.isNotEmpty() },
            isActive = true
        )
    }

    private fun buildUniqueAliases(
        rawAliases: List<String>,
        productId: ProductId,
        tenantId: com.sumberbarokah.posparfumrefill.domain.model.TenantId,
        createdAt: Long
    ): List<ProductAliasRecord> {
        val seen = linkedSetOf<String>()
        val result = mutableListOf<ProductAliasRecord>()
        rawAliases.forEach { raw ->
            val display = AliasNormalizer.cleanDisplayText(raw)
            val normalized = AliasNormalizer.normalize(display)
            if (normalized.isNotEmpty() && seen.add(normalized)) {
                result += ProductAliasRecord(
                    id = idGenerator(),
                    tenantId = tenantId,
                    productId = productId,
                    aliasText = display,
                    normalizedAlias = normalized,
                    createdAtEpochMillis = createdAt
                )
            }
        }
        return result
    }
}

class UpdateLocalCatalogItemUseCase(
    private val catalogRepository: CatalogRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(
        session: SessionContext,
        input: UpdateLocalCatalogItemInput
    ): DomainResult<CatalogItemDetail> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_LOCAL_CATALOG")
        if (access is DomainResult.Failure) return access

        val existing = catalogRepository.getCatalogItemDetail(
            tenantId = session.tenantId,
            productId = input.productId,
            includePricingHistory = false
        ) ?: return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Item katalog tidak ditemukan.",
            retryable = false
        )

        val trimmedName = AliasNormalizer.cleanDisplayText(input.productName)
        if (trimmedName.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama produk wajib diisi.",
                fieldErrors = mapOf("product_name" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        val now = clockProvider.nowEpochMillis()
        val updatedProduct = existing.product.copy(
            productName = trimmedName,
            brand = input.brand?.trim()?.takeIf { it.isNotEmpty() },
            updatedAtEpochMillis = now
        )

        val updatedProfile = if (updatedProduct.productType.supportsFragranceProfile && input.fragranceProfile != null) {
            val p = input.fragranceProfile
            val top = p.topNotes?.trim()?.takeIf { it.isNotEmpty() }
            val mid = p.middleNotes?.trim()?.takeIf { it.isNotEmpty() }
            val base = p.baseNotes?.trim()?.takeIf { it.isNotEmpty() }
            val overall = NotesComposer.resolveOverallNotes(p.overallNotes, top, mid, base)

            LocalFragranceProfileRecord(
                id = existing.fragranceProfile?.id ?: idGenerator(),
                tenantId = session.tenantId,
                productId = updatedProduct.id,
                centralCatalogItemId = existing.fragranceProfile?.centralCatalogItemId,
                localDisplayName = p.localDisplayName?.trim()?.takeIf { it.isNotEmpty() },
                localAlias = p.localAlias?.trim()?.takeIf { it.isNotEmpty() },
                releaseYear = p.releaseYear,
                gender = p.gender?.trim()?.takeIf { it.isNotEmpty() },
                fragranceFamily = p.fragranceFamily?.trim()?.takeIf { it.isNotEmpty() },
                topNotes = top,
                middleNotes = mid,
                baseNotes = base,
                overallNotes = overall,
                seasonRecommendation = p.seasonRecommendation?.trim()?.takeIf { it.isNotEmpty() },
                timeOfDayRecommendation = p.timeOfDayRecommendation?.trim()?.takeIf { it.isNotEmpty() },
                isActive = existing.fragranceProfile?.isActive ?: updatedProduct.isActive
            )
        } else {
            existing.fragranceProfile
        }

        val updatedInventoryName = if (updatedProduct.productType.supportsFragranceProfile) {
            "Bibit ${updatedProfile?.localDisplayName?.takeIf { it.isNotBlank() } ?: trimmedName}"
        } else {
            trimmedName
        }

        return catalogRepository.updateLocalCatalogItemAtomic(
            product = updatedProduct,
            fragranceProfile = updatedProfile,
            updatedItemName = updatedInventoryName,
            actorUserId = session.userId
        )
    }
}

class SetCatalogItemActiveUseCase(
    private val catalogRepository: CatalogRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(
        session: SessionContext,
        productId: ProductId,
        isActive: Boolean
    ): DomainResult<CatalogItemDetail> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_LOCAL_CATALOG")
        if (access is DomainResult.Failure) return access

        return catalogRepository.setCatalogItemActiveAtomic(
            tenantId = session.tenantId,
            productId = productId,
            isActive = isActive,
            actorUserId = session.userId,
            updatedAtEpochMillis = clockProvider.nowEpochMillis()
        )
    }
}

class DeleteCatalogItemUseCase(
    private val catalogRepository: CatalogRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(
        session: SessionContext,
        productId: ProductId
    ): DomainResult<Unit> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_LOCAL_CATALOG")
        if (access is DomainResult.Failure) return access

        if (catalogRepository.isProductUsedInTransactions(session.tenantId, productId)) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Produk pernah digunakan dalam transaksi dan tidak dapat dihapus. Nonaktifkan produk sebagai gantinya.",
                retryable = false
            )
        }

        return catalogRepository.deleteCatalogItemIfUnusedAtomic(
            tenantId = session.tenantId,
            productId = productId,
            actorUserId = session.userId,
            occurredAtEpochMillis = clockProvider.nowEpochMillis()
        )
    }
}

class ManageProductAliasesUseCase(
    private val catalogRepository: CatalogRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(
        session: SessionContext,
        productId: ProductId,
        aliases: List<String>
    ): DomainResult<List<ProductAliasRecord>> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_LOCAL_CATALOG")
        if (access is DomainResult.Failure) return access

        val detail = catalogRepository.getCatalogItemDetail(session.tenantId, productId, includePricingHistory = false)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Item katalog tidak ditemukan.",
                retryable = false
            )

        val now = clockProvider.nowEpochMillis()
        val seen = linkedSetOf<String>()
        val records = mutableListOf<ProductAliasRecord>()
        aliases.forEach { raw ->
            val display = AliasNormalizer.cleanDisplayText(raw)
            val normalized = AliasNormalizer.normalize(display)
            if (normalized.isNotEmpty() && seen.add(normalized)) {
                records += ProductAliasRecord(
                    id = idGenerator(),
                    tenantId = session.tenantId,
                    productId = detail.product.id,
                    aliasText = display,
                    normalizedAlias = normalized,
                    createdAtEpochMillis = now
                )
            }
        }

        return catalogRepository.replaceProductAliasesAtomic(
            tenantId = session.tenantId,
            productId = detail.product.id,
            aliases = records,
            actorUserId = session.userId,
            occurredAtEpochMillis = now
        )
    }
}

class EnsureFixedMaterialItemsUseCase(
    private val catalogRepository: CatalogRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(session: SessionContext): DomainResult<EnsureFixedMaterialsResult> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_LOCAL_CATALOG")
        if (access is DomainResult.Failure) return access

        return catalogRepository.ensureFixedMaterialItemsAtomic(
            tenantId = session.tenantId,
            actorUserId = session.userId,
            occurredAtEpochMillis = clockProvider.nowEpochMillis()
        )
    }
}

class CreateMasterInventoryItemUseCase(
    private val catalogRepository: CatalogRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(
        session: SessionContext,
        category: InventoryCategory,
        itemNameRaw: String
    ): DomainResult<CatalogItemDetail> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_LOCAL_CATALOG")
        if (access is DomainResult.Failure) return access

        if (category !in ALLOWED_MASTER_CATEGORIES) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kategori ini tidak mendukung pembuatan Master Item dari form pembelian.",
                fieldErrors = mapOf("inventory_category" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        val cleanedName = AliasNormalizer.cleanDisplayText(itemNameRaw)
        if (cleanedName.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama item ${categoryDisplayName(category)} wajib diisi.",
                fieldErrors = mapOf("product_name" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        val lockedUnit = when (category) {
            InventoryCategory.ALCOHOL,
            InventoryCategory.DPG,
            InventoryCategory.FIXATIVE -> UnitType.ML
            InventoryCategory.OTHER -> UnitType.UNIT
            else -> return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kategori tidak valid untuk Master Item inventori.",
                fieldErrors = mapOf("inventory_category" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }
        val isRecipeComponent = category in setOf(
            InventoryCategory.ALCOHOL,
            InventoryCategory.DPG,
            InventoryCategory.FIXATIVE
        )

        val now = clockProvider.nowEpochMillis()
        val productId = ProductId(idGenerator())
        val inventoryItemId = InventoryItemId(idGenerator())

        val product = ProductCatalogRecord(
            id = productId,
            tenantId = session.tenantId,
            productType = ProductType.MATERIAL,
            productName = cleanedName,
            brand = null,
            isActive = true,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now
        )
        val inventoryItem = InventoryItemRecord(
            id = inventoryItemId,
            tenantId = session.tenantId,
            productId = productId,
            itemName = cleanedName,
            inventoryCategory = category,
            unitType = lockedUnit,
            isRecipeComponent = isRecipeComponent,
            isActive = true,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now
        )

        return catalogRepository.createLocalCatalogItemAtomic(
            product = product,
            fragranceProfile = null,
            aliases = emptyList(),
            inventoryItem = inventoryItem,
            initialPricing = null,
            actorUserId = session.userId
        )
    }

    companion object {
        val ALLOWED_MASTER_CATEGORIES: Set<InventoryCategory> = setOf(
            InventoryCategory.ALCOHOL,
            InventoryCategory.DPG,
            InventoryCategory.FIXATIVE,
            InventoryCategory.OTHER
        )

        fun categoryDisplayName(category: InventoryCategory): String = when (category) {
            InventoryCategory.ALCOHOL -> "alkohol"
            InventoryCategory.DPG -> "DPG"
            InventoryCategory.FIXATIVE -> "fixative"
            InventoryCategory.OTHER -> "lainnya"
            else -> category.name.lowercase()
        }
    }
}

class CreateAlcoholInventoryItemUseCase(
    private val catalogRepository: CatalogRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    private val delegate = CreateMasterInventoryItemUseCase(
        catalogRepository = catalogRepository,
        clockProvider = clockProvider,
        idGenerator = idGenerator
    )

    suspend fun execute(
        session: SessionContext,
        alcoholNameRaw: String
    ): DomainResult<CatalogItemDetail> = delegate.execute(
        session = session,
        category = InventoryCategory.ALCOHOL,
        itemNameRaw = alcoholNameRaw
    )
}
