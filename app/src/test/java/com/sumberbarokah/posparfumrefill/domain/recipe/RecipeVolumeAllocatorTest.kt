package com.sumberbarokah.posparfumrefill.domain.recipe

import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.RecipePercentage
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeVolumeAllocatorTest {

    private fun component(
        id: String,
        name: String,
        category: InventoryCategory,
        pct: Int,
        order: Int
    ): RecipeComponentRecord = RecipeComponentRecord(
        id = "comp-$id",
        tenantId = TenantId("tenant-1"),
        recipeId = RecipeId("rec-1"),
        inventoryItemId = InventoryItemId(id),
        inventoryItemName = name,
        inventoryCategory = category,
        percentage = RecipePercentage(pct),
        componentOrder = order
    )

    @Test
    fun allocate_exactSplitAt100Ml_returnsExactIntegerMl() {
        val components = listOf(
            component("seed", "Bibit Baccarat", InventoryCategory.SEED, 50, 1),
            component("alc", "Alkohol", InventoryCategory.ALCOHOL, 40, 2),
            component("dpg", "DPG", InventoryCategory.DPG, 10, 3)
        )

        val result = RecipeVolumeAllocator.allocate(
            containerCapacityMl = 100,
            actualFillMl = 100,
            components = components
        )

        assertTrue(result is DomainResult.Success)
        val allocated = (result as DomainResult.Success).data
        assertEquals(listOf(50, 40, 10), allocated.map { it.quantityMl.value })
        assertEquals(100, allocated.sumOf { it.quantityMl.value })
    }

    @Test
    fun allocate_oddMlLargestRemainder_breaksTieByComponentOrderAsc() {
        // actualFillMl = 15 ml with 33% / 33% / 34%:
        // 15 * 33 = 495 -> floor = 4, rem = 95
        // 15 * 33 = 495 -> floor = 4, rem = 95
        // 15 * 34 = 510 -> floor = 5, rem = 10
        // floorSum = 13 -> remaining = 2 -> goes to first two highest remainders (both 95) -> 5, 5, 5
        val components = listOf(
            component("seed", "Bibit", InventoryCategory.SEED, 33, 1),
            component("alc", "Alkohol", InventoryCategory.ALCOHOL, 33, 2),
            component("dpg", "DPG", InventoryCategory.DPG, 34, 3)
        )

        val result = RecipeVolumeAllocator.allocate(
            containerCapacityMl = 30,
            actualFillMl = 15,
            components = components
        )

        assertTrue(result is DomainResult.Success)
        val allocated = (result as DomainResult.Success).data
        assertEquals(listOf(5, 5, 5), allocated.map { it.quantityMl.value })
        assertEquals(15, allocated.sumOf { it.quantityMl.value })
    }

    @Test
    fun allocate_tiedRemaindersForSingleExtraMl_givesExtraMlToLowestComponentOrder() {
        // actualFillMl = 1 ml with 25/25/25/25 -> floors 0,0,0,0; remainders 25,25,25,25 -> tie goes to order 1
        val components = listOf(
            component("c3", "DPG", InventoryCategory.DPG, 25, 3),
            component("c1", "Bibit", InventoryCategory.SEED, 25, 1),
            component("c4", "Fixative", InventoryCategory.FIXATIVE, 25, 4),
            component("c2", "Alkohol", InventoryCategory.ALCOHOL, 25, 2)
        )

        val result = RecipeVolumeAllocator.allocate(
            containerCapacityMl = 10,
            actualFillMl = 1,
            components = components
        )

        assertTrue(result is DomainResult.Success)
        val allocated = (result as DomainResult.Success).data
        assertEquals(listOf("c1", "c2", "c3", "c4"), allocated.map { it.inventoryItemId.value })
        assertEquals(listOf(1, 0, 0, 0), allocated.map { it.quantityMl.value })
    }

    @Test
    fun allocate_invariantTotalAlwaysEqualsActualFillMl_andZeroPercentGetsZero() {
        val components = listOf(
            component("seed", "Bibit", InventoryCategory.SEED, 45, 1),
            component("alc", "Alkohol", InventoryCategory.ALCOHOL, 45, 2),
            component("dpg", "DPG", InventoryCategory.DPG, 10, 3),
            component("fix", "Fixative", InventoryCategory.FIXATIVE, 0, 4)
        )

        for (actualMl in 1..100) {
            val result = RecipeVolumeAllocator.allocate(
                containerCapacityMl = 100,
                actualFillMl = actualMl,
                components = components
            )
            assertTrue("Failed at actualMl=$actualMl", result is DomainResult.Success)
            val data = (result as DomainResult.Success).data
            assertEquals(actualMl, data.sumOf { it.quantityMl.value })
            assertEquals(0, data.first { it.inventoryItemId.value == "fix" }.quantityMl.value)
        }
    }

    @Test
    fun allocate_rejects99Or101Percent_andInvalidVolumes() {
        val under100 = listOf(
            component("seed", "Bibit", InventoryCategory.SEED, 50, 1),
            component("alc", "Alkohol", InventoryCategory.ALCOHOL, 49, 2)
        )
        val res99 = RecipeVolumeAllocator.allocate(30, 30, under100)
        assertTrue(res99 is DomainResult.Failure)
        assertEquals(ErrorCode.RECIPE_TOTAL_INVALID, (res99 as DomainResult.Failure).code)

        val over100 = listOf(
            component("seed", "Bibit", InventoryCategory.SEED, 51, 1),
            component("alc", "Alkohol", InventoryCategory.ALCOHOL, 50, 2)
        )
        val res101 = RecipeVolumeAllocator.allocate(30, 30, over100)
        assertTrue(res101 is DomainResult.Failure)
        assertEquals(ErrorCode.RECIPE_TOTAL_INVALID, (res101 as DomainResult.Failure).code)

        val valid = listOf(
            component("seed", "Bibit", InventoryCategory.SEED, 100, 1)
        )
        val zeroFill = RecipeVolumeAllocator.allocate(30, 0, valid)
        assertTrue(zeroFill is DomainResult.Failure)
        assertEquals(ErrorCode.INVALID_VOLUME, (zeroFill as DomainResult.Failure).code)

        val exceedsCap = RecipeVolumeAllocator.allocate(30, 35, valid)
        assertTrue(exceedsCap is DomainResult.Failure)
        assertEquals(
            FieldValidationCode.EXCEEDS_CAPACITY,
            (exceedsCap as DomainResult.Failure).fieldErrors["actual_fill_ml"]
        )
    }
}
