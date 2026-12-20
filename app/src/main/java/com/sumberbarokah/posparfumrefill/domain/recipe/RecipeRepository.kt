package com.sumberbarokah.posparfumrefill.domain.recipe

import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult

interface RecipeRepository {
    suspend fun getRecipes(
        tenantId: TenantId,
        includeInactive: Boolean
    ): List<RefillRecipeRecord>

    suspend fun getRecipeById(
        tenantId: TenantId,
        recipeId: RecipeId
    ): RefillRecipeRecord?

    suspend fun createRecipeAtomic(
        recipe: RefillRecipeRecord,
        actorUserId: UserId
    ): DomainResult<RefillRecipeRecord>

    /**
     * Membuat versi resep baru (`version_number` meningkat) tanpa menimpa atau menghapus versi lama
     * sehingga snapshot transaksi historis tidak pernah berubah.
     */
    suspend fun createNewRecipeVersionAtomic(
        previousRecipeId: RecipeId,
        newVersionRecipe: RefillRecipeRecord,
        actorUserId: UserId
    ): DomainResult<RefillRecipeRecord>

    suspend fun setRecipeActiveAtomic(
        tenantId: TenantId,
        recipeId: RecipeId,
        isActive: Boolean,
        actorUserId: UserId,
        occurredAtEpochMillis: Long
    ): DomainResult<RefillRecipeRecord>
}
