package com.sumberbarokah.posparfumrefill.domain.recipe

import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.validation.DomainValidators

/**
 * Kalkulator volume komponen resep menggunakan metode Largest Remainder (Hamilton)
 * dengan aritmetika integer murni (tanpa Float/Double).
 *
 * Aturan PRD Bagian 5.1.A:
 * 1. Jumlah persentase seluruh komponen wajib tepat 100%.
 * 2. Kapasitas wadah dan volume aktual wajib integer > 0, dan volume aktual <= kapasitas.
 * 3. Hitung floor(actual * pct / 100) dan sisa pembagian (actual * pct % 100).
 * 4. Bagikan sisa ml satu per satu kepada komponen dengan sisa terbesar.
 * 5. Tie-breaker resmi memakai urutan komponen resep OWNER (`componentOrder` ASC).
 * 6. Total seluruh komponen setelah pembulatan dijamin sama persis dengan `actualFillMl`.
 */
object RecipeVolumeAllocator {

    fun allocate(
        containerCapacityMl: Int,
        actualFillMl: Int,
        components: List<RecipeComponentRecord>
    ): DomainResult<List<AllocatedRecipeComponent>> {
        val volumeValidation = DomainValidators.validateRefillVolumes(
            capacityMl = containerCapacityMl,
            actualFillMl = actualFillMl
        )
        if (volumeValidation is DomainResult.Failure) return volumeValidation

        val totalValidation = DomainValidators.validateRecipeTotal(
            percentages = components.map { it.percentage.value }
        )
        if (totalValidation is DomainResult.Failure) return totalValidation

        val (_, validActual) = (volumeValidation as DomainResult.Success).data
        return allocateValidated(validActual, components)
    }

    fun allocateValidated(
        actualFillMl: Milliliter,
        components: List<RecipeComponentRecord>
    ): DomainResult<List<AllocatedRecipeComponent>> {
        if (!actualFillMl.isPositive) {
            val volRes = DomainValidators.validateVolumeMl(actualFillMl.value, requirePositive = true, "actual_fill_ml")
            if (volRes is DomainResult.Failure) return volRes
        }

        val totalValidation = DomainValidators.validateRecipeTotal(
            percentages = components.map { it.percentage.value }
        )
        if (totalValidation is DomainResult.Failure) return totalValidation

        val orderedComponents = components.sortedWith(
            compareBy<RecipeComponentRecord> { it.componentOrder }
                .thenBy { it.inventoryItemId.value }
        )

        val actualLong = actualFillMl.value.toLong()
        val working = orderedComponents.map { component ->
            val numerator = actualLong * component.percentage.value.toLong()
            val floorMl = (numerator / 100L).toInt()
            val remainder = (numerator % 100L).toInt()
            WorkingAllocation(
                component = component,
                floorMl = floorMl,
                remainder = remainder,
                finalMl = floorMl
            )
        }

        val floorSum = working.sumOf { it.floorMl }
        var remainingToDistribute = actualFillMl.value - floorSum

        if (remainingToDistribute > 0) {
            val priorityIndices = working.indices.sortedWith(
                compareByDescending<Int> { working[it].remainder }
                    .thenBy { working[it].component.componentOrder }
                    .thenBy { working[it].component.inventoryItemId.value }
            )

            for (index in priorityIndices) {
                if (remainingToDistribute <= 0) break
                working[index].finalMl += 1
                remainingToDistribute -= 1
            }
        }

        val allocated = working.map { entry ->
            AllocatedRecipeComponent(
                inventoryItemId = entry.component.inventoryItemId,
                componentName = entry.component.inventoryItemName,
                inventoryCategory = entry.component.inventoryCategory,
                percentage = entry.component.percentage,
                componentOrder = entry.component.componentOrder,
                floorMl = entry.floorMl,
                remainderNumerator = entry.remainder,
                quantityMl = Milliliter(entry.finalMl)
            )
        }

        return DomainResult.Success(allocated)
    }

    private class WorkingAllocation(
        val component: RecipeComponentRecord,
        val floorMl: Int,
        val remainder: Int,
        var finalMl: Int
    )
}
