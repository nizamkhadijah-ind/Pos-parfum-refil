package com.sumberbarokah.posparfumrefill.domain.recipe

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.catalog.AliasNormalizer
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogRepository
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.T05AccessPolicy
import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.RecipePercentage
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.domain.pricing.PricingRepository
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.usage.UsageLimitRepository
import com.sumberbarokah.posparfumrefill.domain.validation.DomainValidators
import java.util.UUID

class CreateRecipeUseCase(
    private val catalogRepository: CatalogRepository,
    private val recipeRepository: RecipeRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(
        session: SessionContext,
        input: CreateRecipeInput
    ): DomainResult<RefillRecipeRecord> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_RECIPES")
        if (access is DomainResult.Failure) return access

        val recipeName = AliasNormalizer.cleanDisplayText(input.recipeName)
        if (recipeName.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama resep wajib diisi.",
                fieldErrors = mapOf("recipe_name" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        val recipeId = RecipeId(idGenerator())
        val now = clockProvider.nowEpochMillis()
        val componentsResult = validateAndBuildComponents(
            session = session,
            recipeId = recipeId,
            inputs = input.components,
            catalogRepository = catalogRepository,
            idGenerator = idGenerator
        )
        if (componentsResult is DomainResult.Failure) return componentsResult
        val components = (componentsResult as DomainResult.Success).data

        val record = RefillRecipeRecord(
            id = recipeId,
            tenantId = session.tenantId,
            recipeName = recipeName,
            versionNumber = 1,
            isActive = true,
            createdBy = session.userId,
            createdAtEpochMillis = now,
            components = components,
            isUsedInTransactions = false
        )

        return recipeRepository.createRecipeAtomic(record, session.userId)
    }
}

class UpdateRecipeUseCase(
    private val catalogRepository: CatalogRepository,
    private val recipeRepository: RecipeRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(
        session: SessionContext,
        input: UpdateRecipeInput
    ): DomainResult<RefillRecipeRecord> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_RECIPES")
        if (access is DomainResult.Failure) return access

        val existing = recipeRepository.getRecipeById(session.tenantId, input.recipeId)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Resep tidak ditemukan untuk toko aktif.",
                retryable = false
            )

        val recipeName = AliasNormalizer.cleanDisplayText(input.recipeName)
        if (recipeName.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama resep wajib diisi.",
                fieldErrors = mapOf("recipe_name" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        val newRecipeId = RecipeId(idGenerator())
        val now = clockProvider.nowEpochMillis()
        val componentsResult = validateAndBuildComponents(
            session = session,
            recipeId = newRecipeId,
            inputs = input.components,
            catalogRepository = catalogRepository,
            idGenerator = idGenerator
        )
        if (componentsResult is DomainResult.Failure) return componentsResult
        val components = (componentsResult as DomainResult.Success).data

        val nextVersion = RefillRecipeRecord(
            id = newRecipeId,
            tenantId = session.tenantId,
            recipeName = recipeName,
            versionNumber = existing.versionNumber + 1,
            isActive = existing.isActive,
            createdBy = session.userId,
            createdAtEpochMillis = now,
            components = components,
            isUsedInTransactions = false
        )

        return recipeRepository.createNewRecipeVersionAtomic(
            previousRecipeId = existing.id,
            newVersionRecipe = nextVersion,
            actorUserId = session.userId
        )
    }
}

class SetRecipeActiveUseCase(
    private val recipeRepository: RecipeRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(
        session: SessionContext,
        recipeId: RecipeId,
        isActive: Boolean
    ): DomainResult<RefillRecipeRecord> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_RECIPES")
        if (access is DomainResult.Failure) return access

        return recipeRepository.setRecipeActiveAtomic(
            tenantId = session.tenantId,
            recipeId = recipeId,
            isActive = isActive,
            actorUserId = session.userId,
            occurredAtEpochMillis = clockProvider.nowEpochMillis()
        )
    }
}

class GetRecipesUseCase(
    private val recipeRepository: RecipeRepository
) {
    suspend fun execute(
        session: SessionContext,
        includeInactive: Boolean = false
    ): DomainResult<List<RefillRecipeRecord>> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        val effectiveIncludeInactive = if (session.role == UserRole.OWNER) includeInactive else false
        return DomainResult.Success(recipeRepository.getRecipes(session.tenantId, effectiveIncludeInactive))
    }
}

class CalculateRefillCompositionPreviewUseCase(
    private val catalogRepository: CatalogRepository,
    private val pricingRepository: PricingRepository,
    private val recipeRepository: RecipeRepository,
    private val usageLimitRepository: UsageLimitRepository
) {
    suspend fun execute(
        session: SessionContext,
        productId: ProductId,
        recipeId: RecipeId?,
        containerCapacityMl: Int,
        actualFillMl: Int,
        isPureSeedMode: Boolean = false
    ): DomainResult<RefillCompositionPreview> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        val detail = catalogRepository.getCatalogItemDetail(
            tenantId = session.tenantId,
            productId = productId,
            includePricingHistory = false
        ) ?: return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Produk tidak ditemukan.",
            retryable = false
        )

        if (session.role != UserRole.OWNER && !detail.product.isActive) {
            return DomainResult.Failure(
                code = ErrorCode.ITEM_INACTIVE,
                safeMessage = "Produk tidak aktif.",
                retryable = false
            )
        }

        val volumeValidation = DomainValidators.validateRefillVolumes(
            capacityMl = containerCapacityMl,
            actualFillMl = actualFillMl
        )
        if (volumeValidation is DomainResult.Failure) return volumeValidation
        val (validCapacity, validActual) = (volumeValidation as DomainResult.Success).data

        val seedInventoryItem = detail.linkedInventoryItem
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Produk belum terhubung ke item stok bibit.",
                retryable = false
            )

        val seedPrice = detail.activePricing
            ?: pricingRepository.getActivePriceForInventoryItem(session.tenantId, seedInventoryItem.id)
            ?: return DomainResult.Failure(
                code = ErrorCode.PRICE_NOT_CONFIGURED,
                safeMessage = "Harga jual per ml untuk bibit ini belum diatur oleh pemilik toko.",
                retryable = false
            )

        if (seedPrice.priceType != PriceType.SEED_SELL_PER_ML) {
            return DomainResult.Failure(
                code = ErrorCode.PRICE_NOT_CONFIGURED,
                safeMessage = "Item ini tidak memiliki harga jual bibit per ml.",
                retryable = false
            )
        }

        val limitsByItem = usageLimitRepository.getUsageLimits(session.tenantId, includeInactive = false)
            .associateBy { it.inventoryItemId }

        if (isPureSeedMode) {
            val allocated = AllocatedRecipeComponent(
                inventoryItemId = seedInventoryItem.id,
                componentName = seedInventoryItem.itemName,
                inventoryCategory = seedInventoryItem.inventoryCategory,
                percentage = RecipePercentage(100),
                componentOrder = 1,
                floorMl = validActual.value,
                remainderNumerator = 0,
                quantityMl = validActual
            )
            val billed = Rupiah(Math.multiplyExact(validActual.value.toLong(), seedPrice.sellPrice.amount))
            val limit = limitsByItem[seedInventoryItem.id]?.maxMlPerSaleLine
            val line = RefillPreviewComponentLine(
                allocated = allocated,
                sellPricePerMl = seedPrice.sellPrice,
                hasExplicitPriceConfigured = true,
                isFreeForCustomer = billed == Rupiah.ZERO,
                billedAmount = billed,
                cashierUsageLimitMl = limit,
                exceedsCashierUsageLimit = limit != null && validActual.value > limit.value
            )
            return DomainResult.Success(
                RefillCompositionPreview(
                    productId = detail.product.id,
                    productDisplayName = detail.fragranceProfile?.localDisplayName ?: detail.product.productName,
                    isPureSeedMode = true,
                    recipeId = null,
                    recipeName = null,
                    recipeVersion = null,
                    containerCapacityMl = validCapacity,
                    actualFillMl = validActual,
                    components = listOf(line),
                    totalBilledAmount = billed
                )
            )
        }

        val targetRecipeId = recipeId ?: return DomainResult.Failure(
            code = ErrorCode.FIELD_REQUIRED,
            safeMessage = "Pilih resep racikan aktif atau mode bibit murni.",
            fieldErrors = mapOf("recipe_id" to FieldValidationCode.REQUIRED),
            retryable = false
        )

        val recipe = recipeRepository.getRecipeById(session.tenantId, targetRecipeId)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Resep tidak ditemukan.",
                retryable = false
            )

        if (!recipe.isActive) {
            return DomainResult.Failure(
                code = ErrorCode.ITEM_INACTIVE,
                safeMessage = "Resep tidak aktif dan tidak dapat dipakai.",
                retryable = false
            )
        }

        // Resolusi slot komponen SEED tunggal ke bibit aroma yang sedang dipilih pada layar detail.
        val seedSlotsCount = recipe.components.count { it.inventoryCategory == InventoryCategory.SEED }
        if (seedSlotsCount > 1) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Resep \"${recipe.recipeName}\" memiliki lebih dari satu komponen Bibit dan tidak dapat digunakan.",
                retryable = false
            )
        }
        val resolvedComponents = recipe.components.map { comp ->
            if (seedSlotsCount == 1 && comp.inventoryCategory == InventoryCategory.SEED) {
                comp.copy(
                    inventoryItemId = seedInventoryItem.id,
                    inventoryItemName = seedInventoryItem.itemName,
                    inventoryCategory = seedInventoryItem.inventoryCategory
                )
            } else {
                comp
            }
        }
        if (resolvedComponents.any { RecipeSeedSlot.isGenericSeedId(it.inventoryItemId.value) }) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Komponen Bibit pada resep \"${recipe.recipeName}\" gagal dihubungkan ke bibit aroma produk.",
                retryable = false
            )
        }

        val allocatedResult = RecipeVolumeAllocator.allocate(
            containerCapacityMl = validCapacity.value,
            actualFillMl = validActual.value,
            components = resolvedComponents
        )
        if (allocatedResult is DomainResult.Failure) return allocatedResult
        val allocatedList = (allocatedResult as DomainResult.Success).data

        val activePrices = pricingRepository.getAllActivePrices(session.tenantId)
        val priceByInventoryId = activePrices
            .mapNotNull { pricing -> pricing.inventoryItemId?.let { id -> id to pricing } }
            .toMap()

        var totalBilled = 0L
        val previewLines = mutableListOf<RefillPreviewComponentLine>()
        for (allocated in allocatedList) {
            val resolvedPrice = if (allocated.inventoryItemId == seedInventoryItem.id) {
                seedPrice
            } else {
                priceByInventoryId[allocated.inventoryItemId]
            }

            if (allocated.inventoryCategory == InventoryCategory.SEED && resolvedPrice == null) {
                return DomainResult.Failure(
                    code = ErrorCode.PRICE_NOT_CONFIGURED,
                    safeMessage = "Harga jual bibit per ml belum diatur untuk ${allocated.componentName}.",
                    retryable = false
                )
            }

            val unitPrice = resolvedPrice?.sellPrice ?: Rupiah.ZERO
            val lineBilled = Math.multiplyExact(allocated.quantityMl.value.toLong(), unitPrice.amount)
            totalBilled = Math.addExact(totalBilled, lineBilled)

            val limit = limitsByItem[allocated.inventoryItemId]?.maxMlPerSaleLine
            previewLines += RefillPreviewComponentLine(
                allocated = allocated,
                sellPricePerMl = unitPrice,
                hasExplicitPriceConfigured = resolvedPrice != null,
                isFreeForCustomer = unitPrice == Rupiah.ZERO,
                billedAmount = Rupiah(lineBilled),
                cashierUsageLimitMl = limit,
                exceedsCashierUsageLimit = limit != null && allocated.quantityMl.value > limit.value
            )
        }

        return DomainResult.Success(
            RefillCompositionPreview(
                productId = detail.product.id,
                productDisplayName = detail.fragranceProfile?.localDisplayName ?: detail.product.productName,
                isPureSeedMode = false,
                recipeId = recipe.id,
                recipeName = recipe.recipeName,
                recipeVersion = recipe.versionNumber,
                containerCapacityMl = validCapacity,
                actualFillMl = validActual,
                components = previewLines,
                totalBilledAmount = Rupiah(totalBilled)
            )
        )
    }
}

private suspend fun validateAndBuildComponents(
    session: SessionContext,
    recipeId: RecipeId,
    inputs: List<RecipeComponentInput>,
    catalogRepository: CatalogRepository,
    idGenerator: () -> String
): DomainResult<List<RecipeComponentRecord>> {
    val totalCheck = DomainValidators.validateRecipeTotal(
        percentages = inputs.map { it.percentage },
        fieldName = "recipe_components"
    )
    if (totalCheck is DomainResult.Failure) return totalCheck

    val seenItems = hashSetOf<String>()
    val result = mutableListOf<RecipeComponentRecord>()
    var seedCount = 0

    val sortedInputs = inputs.sortedBy { it.componentOrder }
    for ((idx, itemInput) in sortedInputs.withIndex()) {
        if (!seenItems.add(itemInput.inventoryItemId.value)) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Satu bahan tidak boleh muncul dua kali dalam resep yang sama.",
                fieldErrors = mapOf("recipe_components[$idx].inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        val resolvedOrder = if (itemInput.componentOrder > 0) itemInput.componentOrder else idx + 1
        if (itemInput.inventoryItemId == RecipeSeedSlot.itemIdForTenant(session.tenantId)) {
            seedCount += 1
            if (seedCount > 1) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Resep racikan hanya boleh memiliki maksimal satu komponen Bibit.",
                    fieldErrors = mapOf("recipe_components" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }
            result += RecipeComponentRecord(
                id = idGenerator(),
                tenantId = session.tenantId,
                recipeId = recipeId,
                inventoryItemId = itemInput.inventoryItemId,
                inventoryItemName = RecipeSeedSlot.GENERIC_SEED_DISPLAY_NAME,
                inventoryCategory = InventoryCategory.SEED,
                percentage = RecipePercentage(itemInput.percentage),
                componentOrder = resolvedOrder
            )
            continue
        }

        if (RecipeSeedSlot.isGenericSeedId(itemInput.inventoryItemId.value)) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Slot Bibit umum tidak valid untuk toko aktif.",
                fieldErrors = mapOf("recipe_components[$idx].inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        val item: InventoryItemRecord = catalogRepository.getInventoryItem(session.tenantId, itemInput.inventoryItemId)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Bahan inventori komponen resep tidak ditemukan pada toko aktif.",
                fieldErrors = mapOf("recipe_components[$idx].inventory_item_id" to FieldValidationCode.REQUIRED),
                retryable = false
            )

        if (!item.isActive) {
            return DomainResult.Failure(
                code = ErrorCode.ITEM_INACTIVE,
                safeMessage = "Bahan ${item.itemName} sedang nonaktif dan tidak dapat dipakai di resep baru.",
                retryable = false
            )
        }

        if (item.inventoryCategory !in RecipeAllowedComponents.ALLOWED_CATEGORIES) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "${item.itemName} berkategori ${item.inventoryCategory.name} dan tidak diperbolehkan sebagai komponen resep (hanya Bibit, Alkohol, DPG, atau Fixative).",
                fieldErrors = mapOf("recipe_components[$idx].inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        if (item.unitType != UnitType.ML || !item.isRecipeComponent) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "${item.itemName} bukan bahan komponen resep bersatuan ml.",
                fieldErrors = mapOf("recipe_components[$idx].inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        if (item.inventoryCategory == InventoryCategory.SEED) {
            seedCount += 1
            if (seedCount > 1) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Resep racikan hanya boleh memiliki maksimal satu komponen Bibit.",
                    fieldErrors = mapOf("recipe_components" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }
        }

        result += RecipeComponentRecord(
            id = idGenerator(),
            tenantId = session.tenantId,
            recipeId = recipeId,
            inventoryItemId = item.id,
            inventoryItemName = item.itemName,
            inventoryCategory = item.inventoryCategory,
            percentage = RecipePercentage(itemInput.percentage),
            componentOrder = resolvedOrder
        )
    }

    return DomainResult.Success(result)
}
