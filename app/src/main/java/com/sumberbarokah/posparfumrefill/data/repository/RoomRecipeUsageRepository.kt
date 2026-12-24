package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.CashierUsageLimitEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RecipeComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefillRecipeEntity
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.RecipePercentage
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeComponentRecord
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeRepository
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeSeedSlot
import com.sumberbarokah.posparfumrefill.domain.recipe.RefillRecipeRecord
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.usage.CashierUsageLimitRecord
import com.sumberbarokah.posparfumrefill.domain.usage.UsageLimitRepository
import java.util.UUID

class RoomRecipeUsageRepository(
    private val database: PosParfumDatabase,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : RecipeRepository, UsageLimitRepository {

    private val dao get() = database.t05CatalogRecipeDao()
    private val auditDao get() = database.onboardingLicenseDao()

    override suspend fun getRecipes(
        tenantId: TenantId,
        includeInactive: Boolean
    ): List<RefillRecipeRecord> {
        val recipes = dao.getRecipes(tenantId.value, if (includeInactive) 1 else 0)
        if (recipes.isEmpty()) return emptyList()

        val recipeIds = recipes.map { it.id }
        val components = dao.getRecipeComponentsForRecipes(tenantId.value, recipeIds)
        val itemIds = components.map { it.inventoryItemId }.distinct()
        val itemsById = if (itemIds.isEmpty()) {
            emptyMap()
        } else {
            dao.getInventoryItemsByIds(tenantId.value, itemIds).associateBy { it.id }
        }
        val componentsByRecipe = components.groupBy { it.recipeId }

        return recipes.map { rec ->
            val recComponents = componentsByRecipe[rec.id].orEmpty().map { comp ->
                val item = itemsById[comp.inventoryItemId]
                RecipeComponentRecord(
                    id = comp.id,
                    tenantId = TenantId(comp.tenantId),
                    recipeId = RecipeId(comp.recipeId),
                    inventoryItemId = InventoryItemId(comp.inventoryItemId),
                    inventoryItemName = item?.itemName ?: comp.inventoryItemId,
                    inventoryCategory = item?.let { InventoryCategory.fromRaw(it.inventoryCategory) }
                        ?: InventoryCategory.OTHER,
                    percentage = RecipePercentage(comp.percentage),
                    componentOrder = comp.componentOrder
                )
            }
            val used = dao.countSaleLineComponentsForRecipe(tenantId.value, rec.id) > 0 ||
                dao.countCartLinesForRecipe(tenantId.value, rec.id) > 0

            RefillRecipeRecord(
                id = RecipeId(rec.id),
                tenantId = TenantId(rec.tenantId),
                recipeName = rec.recipeName,
                versionNumber = rec.versionNumber,
                isActive = rec.isActive == 1,
                createdBy = UserId(rec.createdBy),
                createdAtEpochMillis = rec.createdAt,
                components = recComponents,
                isUsedInTransactions = used
            )
        }
    }

    override suspend fun getRecipeById(
        tenantId: TenantId,
        recipeId: RecipeId
    ): RefillRecipeRecord? {
        val rec = dao.getRecipeById(tenantId.value, recipeId.value) ?: return null
        val components = dao.getRecipeComponentsForRecipes(tenantId.value, listOf(rec.id))
        val itemIds = components.map { it.inventoryItemId }.distinct()
        val itemsById = if (itemIds.isEmpty()) {
            emptyMap()
        } else {
            dao.getInventoryItemsByIds(tenantId.value, itemIds).associateBy { it.id }
        }
        val used = dao.countSaleLineComponentsForRecipe(tenantId.value, rec.id) > 0 ||
            dao.countCartLinesForRecipe(tenantId.value, rec.id) > 0

        return RefillRecipeRecord(
            id = RecipeId(rec.id),
            tenantId = TenantId(rec.tenantId),
            recipeName = rec.recipeName,
            versionNumber = rec.versionNumber,
            isActive = rec.isActive == 1,
            createdBy = UserId(rec.createdBy),
            createdAtEpochMillis = rec.createdAt,
            components = components.map { comp ->
                val item = itemsById[comp.inventoryItemId]
                RecipeComponentRecord(
                    id = comp.id,
                    tenantId = TenantId(comp.tenantId),
                    recipeId = RecipeId(comp.recipeId),
                    inventoryItemId = InventoryItemId(comp.inventoryItemId),
                    inventoryItemName = item?.itemName ?: comp.inventoryItemId,
                    inventoryCategory = item?.let { InventoryCategory.fromRaw(it.inventoryCategory) }
                        ?: InventoryCategory.OTHER,
                    percentage = RecipePercentage(comp.percentage),
                    componentOrder = comp.componentOrder
                )
            },
            isUsedInTransactions = used
        )
    }

    override suspend fun createRecipeAtomic(
        recipe: RefillRecipeRecord,
        actorUserId: UserId
    ): DomainResult<RefillRecipeRecord> {
        return try {
            database.withTransaction {
                ensureGenericSeedInventoryItem(
                    tenantId = recipe.tenantId.value,
                    components = recipe.components,
                    timestamp = recipe.createdAtEpochMillis
                )
                dao.insertRecipe(
                    RefillRecipeEntity(
                        id = recipe.id.value,
                        tenantId = recipe.tenantId.value,
                        recipeName = recipe.recipeName,
                        versionNumber = recipe.versionNumber,
                        isActive = if (recipe.isActive) 1 else 0,
                        createdBy = actorUserId.value,
                        createdAt = recipe.createdAtEpochMillis
                    )
                )
                dao.insertRecipeComponents(
                    recipe.components.map { comp ->
                        RecipeComponentEntity(
                            id = comp.id,
                            tenantId = recipe.tenantId.value,
                            recipeId = recipe.id.value,
                            inventoryItemId = comp.inventoryItemId.value,
                            percentage = comp.percentage.value,
                            componentOrder = comp.componentOrder
                        )
                    }
                )
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = recipe.tenantId.value,
                    actorUserId = actorUserId.value,
                    action = "RECIPE_CREATED",
                    objectType = "refill_recipe",
                    objectId = recipe.id.value,
                    reason = "OWNER_CREATE_RECIPE",
                    changeSummary = "name=${recipe.recipeName};v=${recipe.versionNumber}",
                    occurredAt = recipe.createdAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            val saved = getRecipeById(recipe.tenantId, recipe.id)!!
            DomainResult.Success(saved, operationId = recipe.id.value)
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Data komponen resep melanggar aturan integritas.",
                retryable = false
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan resep baru.",
                retryable = true
            )
        }
    }

    override suspend fun createNewRecipeVersionAtomic(
        previousRecipeId: RecipeId,
        newVersionRecipe: RefillRecipeRecord,
        actorUserId: UserId
    ): DomainResult<RefillRecipeRecord> {
        return try {
            var previousMissing = false
            database.withTransaction {
                val previous = dao.getRecipeById(newVersionRecipe.tenantId.value, previousRecipeId.value)
                if (previous == null) {
                    previousMissing = true
                    return@withTransaction
                }
                val maxByName = dao.getMaxRecipeVersionByName(
                    newVersionRecipe.tenantId.value,
                    newVersionRecipe.recipeName
                )
                val resolvedVersion = maxOf(previous.versionNumber + 1, maxByName + 1)

                // Nonaktifkan versi lama agar hanya versi terbaru yang aktif, tanpa mengubah/menghapus data komponen versi lama.
                dao.updateRecipeActive(newVersionRecipe.tenantId.value, previous.id, 0)

                ensureGenericSeedInventoryItem(
                    tenantId = newVersionRecipe.tenantId.value,
                    components = newVersionRecipe.components,
                    timestamp = newVersionRecipe.createdAtEpochMillis
                )

                dao.insertRecipe(
                    RefillRecipeEntity(
                        id = newVersionRecipe.id.value,
                        tenantId = newVersionRecipe.tenantId.value,
                        recipeName = newVersionRecipe.recipeName,
                        versionNumber = resolvedVersion,
                        isActive = if (newVersionRecipe.isActive) 1 else 0,
                        createdBy = actorUserId.value,
                        createdAt = newVersionRecipe.createdAtEpochMillis
                    )
                )
                dao.insertRecipeComponents(
                    newVersionRecipe.components.map { comp ->
                        RecipeComponentEntity(
                            id = comp.id,
                            tenantId = newVersionRecipe.tenantId.value,
                            recipeId = newVersionRecipe.id.value,
                            inventoryItemId = comp.inventoryItemId.value,
                            percentage = comp.percentage.value,
                            componentOrder = comp.componentOrder
                        )
                    }
                )
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = newVersionRecipe.tenantId.value,
                    actorUserId = actorUserId.value,
                    action = "RECIPE_VERSIONED",
                    objectType = "refill_recipe",
                    objectId = newVersionRecipe.id.value,
                    reason = "OWNER_UPDATE_RECIPE_NEW_VERSION",
                    changeSummary = "prev=${previous.id};v=$resolvedVersion;name=${newVersionRecipe.recipeName}",
                    occurredAt = newVersionRecipe.createdAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            if (previousMissing) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Resep sebelumnya tidak ditemukan.",
                    retryable = false
                )
            }
            val saved = getRecipeById(newVersionRecipe.tenantId, newVersionRecipe.id)!!
            DomainResult.Success(saved, operationId = newVersionRecipe.id.value)
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Komponen versi resep baru tidak valid.",
                retryable = false
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan versi resep baru.",
                retryable = true
            )
        }
    }

    override suspend fun setRecipeActiveAtomic(
        tenantId: TenantId,
        recipeId: RecipeId,
        isActive: Boolean,
        actorUserId: UserId,
        occurredAtEpochMillis: Long
    ): DomainResult<RefillRecipeRecord> {
        return try {
            var found = true
            database.withTransaction {
                val updated = dao.updateRecipeActive(tenantId.value, recipeId.value, if (isActive) 1 else 0)
                if (updated == 0) {
                    found = false
                    return@withTransaction
                }
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = tenantId.value,
                    actorUserId = actorUserId.value,
                    action = "RECIPE_STATUS_CHANGED",
                    objectType = "refill_recipe",
                    objectId = recipeId.value,
                    reason = if (isActive) "OWNER_ACTIVATE_RECIPE" else "OWNER_DEACTIVATE_RECIPE",
                    changeSummary = "is_active=${if (isActive) 1 else 0}",
                    occurredAt = occurredAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            if (!found) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Resep tidak ditemukan.",
                    retryable = false
                )
            }
            val saved = getRecipeById(tenantId, recipeId)!!
            DomainResult.Success(saved, operationId = recipeId.value)
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui status resep.",
                retryable = true
            )
        }
    }

    // --- UsageLimitRepository ---

    override suspend fun getUsageLimits(
        tenantId: TenantId,
        includeInactive: Boolean
    ): List<CashierUsageLimitRecord> {
        val limits = dao.getUsageLimits(tenantId.value, if (includeInactive) 1 else 0)
        if (limits.isEmpty()) return emptyList()

        val itemIds = limits.map { it.inventoryItemId }.distinct()
        val itemsById = dao.getInventoryItemsByIds(tenantId.value, itemIds).associateBy { it.id }

        return limits.map { entity ->
            val item = itemsById[entity.inventoryItemId]
            CashierUsageLimitRecord(
                id = entity.id,
                tenantId = TenantId(entity.tenantId),
                inventoryItemId = InventoryItemId(entity.inventoryItemId),
                inventoryItemName = item?.itemName ?: entity.inventoryItemId,
                inventoryCategory = item?.let { InventoryCategory.fromRaw(it.inventoryCategory) }
                    ?: InventoryCategory.OTHER,
                maxMlPerSaleLine = Milliliter(entity.maxMlPerSaleLine),
                isActive = entity.isActive == 1,
                updatedBy = UserId(entity.updatedBy),
                updatedAtEpochMillis = entity.updatedAt
            )
        }
    }

    override suspend fun getUsageLimitForItem(
        tenantId: TenantId,
        inventoryItemId: InventoryItemId
    ): CashierUsageLimitRecord? {
        val entity = dao.getUsageLimitByItem(tenantId.value, inventoryItemId.value) ?: return null
        val item = dao.getInventoryItemById(tenantId.value, entity.inventoryItemId)
        return CashierUsageLimitRecord(
            id = entity.id,
            tenantId = TenantId(entity.tenantId),
            inventoryItemId = InventoryItemId(entity.inventoryItemId),
            inventoryItemName = item?.itemName ?: entity.inventoryItemId,
            inventoryCategory = item?.let { InventoryCategory.fromRaw(it.inventoryCategory) }
                ?: InventoryCategory.OTHER,
            maxMlPerSaleLine = Milliliter(entity.maxMlPerSaleLine),
            isActive = entity.isActive == 1,
            updatedBy = UserId(entity.updatedBy),
            updatedAtEpochMillis = entity.updatedAt
        )
    }

    override suspend fun setUsageLimitAtomic(
        limitId: String,
        tenantId: TenantId,
        inventoryItemId: InventoryItemId,
        maxMlPerSaleLine: Milliliter,
        isActive: Boolean,
        actorUserId: UserId,
        updatedAtEpochMillis: Long
    ): DomainResult<CashierUsageLimitRecord> {
        return try {
            database.withTransaction {
                val existing = dao.getUsageLimitByItem(tenantId.value, inventoryItemId.value)
                val targetId = existing?.id ?: limitId
                val entity = CashierUsageLimitEntity(
                    id = targetId,
                    tenantId = tenantId.value,
                    inventoryItemId = inventoryItemId.value,
                    maxMlPerSaleLine = maxMlPerSaleLine.value,
                    isActive = if (isActive) 1 else 0,
                    updatedBy = actorUserId.value,
                    updatedAt = updatedAtEpochMillis
                )
                if (existing == null) {
                    dao.insertUsageLimit(entity)
                } else {
                    dao.updateUsageLimit(entity)
                }
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = tenantId.value,
                    actorUserId = actorUserId.value,
                    action = "CASHIER_USAGE_LIMIT_UPDATED",
                    objectType = "cashier_usage_limit",
                    objectId = targetId,
                    reason = "OWNER_SET_CASHIER_USAGE_LIMIT",
                    changeSummary = "item=${inventoryItemId.value};max_ml=${maxMlPerSaleLine.value};active=$isActive",
                    occurredAt = updatedAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            val saved = getUsageLimitForItem(tenantId, inventoryItemId)!!
            DomainResult.Success(saved, operationId = saved.id)
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Batas pemakaian bahan melanggar aturan integritas.",
                retryable = false
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan batas pemakaian kasir.",
                retryable = true
            )
        }
    }

    private suspend fun ensureGenericSeedInventoryItem(
        tenantId: String,
        components: List<RecipeComponentRecord>,
        timestamp: Long
    ) {
        for (comp in components) {
            if (!RecipeSeedSlot.isGenericSeedId(comp.inventoryItemId.value)) continue
            val existing = dao.getInventoryItemById(tenantId, comp.inventoryItemId.value)
            if (existing == null) {
                dao.insertInventoryItem(
                    InventoryItemEntity(
                        id = comp.inventoryItemId.value,
                        tenantId = tenantId,
                        productId = null,
                        itemName = RecipeSeedSlot.GENERIC_SEED_DISPLAY_NAME,
                        inventoryCategory = InventoryCategory.SEED.name,
                        unitType = UnitType.ML.name,
                        isRecipeComponent = 1,
                        isActive = 1,
                        createdAt = timestamp,
                        updatedAt = timestamp
                    )
                )
            } else if (existing.isActive != 1 || existing.isRecipeComponent != 1) {
                dao.updateInventoryItem(
                    existing.copy(
                        isActive = 1,
                        isRecipeComponent = 1,
                        updatedAt = timestamp
                    )
                )
            }
        }
    }
}
