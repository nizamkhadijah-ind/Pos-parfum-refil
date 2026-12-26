package com.sumberbarokah.posparfumrefill.domain.blendassistant

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlendVolumeAllocatorAndValidationTest {

    @Test
    fun rejectsFewerThanTwoAromas() {
        val emptyResult = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = 30,
            components = emptyList()
        )
        assertTrue(emptyResult is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (emptyResult as DomainResult.Failure).code)

        val singleResult = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = 30,
            components = listOf(
                BlendComponentInput(
                    sourceType = BlendSourceType.LOCAL_PRODUCT,
                    productId = "p-1",
                    percentage = 100
                )
            )
        )
        assertTrue(singleResult is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (singleResult as DomainResult.Failure).code)
    }

    @Test
    fun rejectsDuplicateAromasAcrossLocalCentralOrSharedProductId() {
        val dupLocal = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = 30,
            components = listOf(
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-1", percentage = 50),
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-1", percentage = 50)
            )
        )
        assertTrue(dupLocal is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (dupLocal as DomainResult.Failure).code)

        val dupCentral = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = 30,
            components = listOf(
                BlendComponentInput(BlendSourceType.CENTRAL_CATALOG, centralCatalogItemId = "c-1", percentage = 50),
                BlendComponentInput(BlendSourceType.CENTRAL_CATALOG, centralCatalogItemId = "c-1", percentage = 50)
            )
        )
        assertTrue(dupCentral is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (dupCentral as DomainResult.Failure).code)

        val dupLinkedProduct = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = 30,
            components = listOf(
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-1", percentage = 50),
                BlendComponentInput(
                    BlendSourceType.CENTRAL_CATALOG,
                    productId = "p-1",
                    centralCatalogItemId = "c-1",
                    percentage = 50
                )
            )
        )
        assertTrue(dupLinkedProduct is DomainResult.Failure)
    }

    @Test
    fun rejectsPercentagesNotTotaling100OrOutOfRange() {
        val under = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = 30,
            components = listOf(
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-1", percentage = 50),
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-2", percentage = 49)
            )
        )
        assertTrue(under is DomainResult.Failure)
        assertEquals(ErrorCode.RECIPE_TOTAL_INVALID, (under as DomainResult.Failure).code)
        assertEquals(FieldValidationCode.RECIPE_TOTAL_NOT_100, under.fieldErrors["components"])

        val over = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = 30,
            components = listOf(
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-1", percentage = 60),
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-2", percentage = 41)
            )
        )
        assertTrue(over is DomainResult.Failure)
        assertEquals(ErrorCode.RECIPE_TOTAL_INVALID, (over as DomainResult.Failure).code)

        val zeroPct = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = 30,
            components = listOf(
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-1", percentage = 100),
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-2", percentage = 0)
            )
        )
        assertTrue(zeroPct is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (zeroPct as DomainResult.Failure).code)
    }

    @Test
    fun supportsOptionalTargetTotalMlAndRejectsNonPositive() {
        val noMl = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = null,
            components = listOf(
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-1", percentage = 65),
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-2", percentage = 35)
            )
        )
        assertTrue(noMl is DomainResult.Success)
        val rows = (noMl as DomainResult.Success).data
        assertEquals(2, rows.size)
        assertNull(rows[0].calculatedMl)
        assertNull(rows[1].calculatedMl)

        val zeroMl = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = 0,
            components = listOf(
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-1", percentage = 50),
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-2", percentage = 50)
            )
        )
        assertTrue(zeroMl is DomainResult.Failure)
        assertEquals(ErrorCode.INVALID_VOLUME, (zeroMl as DomainResult.Failure).code)

        assertTrue(BlendVolumeAllocator.parseOptionalTargetTotalMl("   ") is DomainResult.Success)
        assertNull((BlendVolumeAllocator.parseOptionalTargetTotalMl("   ") as DomainResult.Success).data)
        assertTrue(BlendVolumeAllocator.parseOptionalTargetTotalMl("12.5") is DomainResult.Failure)
    }

    @Test
    fun largestRemainderAllocatesExactIntegerMlWithDeterministicTieBreak() {
        // Target 25 ml, percentages 33% / 33% / 34%:
        // exact numerators: 825 (8 rem 25), 825 (8 rem 25), 850 (8 rem 50).
        // floorSum = 24 -> remaining = 1 -> goes to #3 (rem 50): 8, 8, 9
        val case1 = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = 25,
            components = listOf(
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-1", percentage = 33),
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-2", percentage = 33),
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-3", percentage = 34)
            )
        ) as DomainResult.Success
        assertEquals(listOf(8, 8, 9), case1.data.map { it.calculatedMl })
        assertEquals(25, case1.data.sumOf { it.calculatedMl ?: 0 })

        // Target 10 ml, percentages 33% / 33% / 34%:
        // exact: 330 (3 rem 30), 330 (3 rem 30), 340 (3 rem 40) -> 3, 3, 4
        val case2 = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = 10,
            components = listOf(
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-1", percentage = 33),
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-2", percentage = 33),
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-3", percentage = 34)
            )
        ) as DomainResult.Success
        assertEquals(listOf(3, 3, 4), case2.data.map { it.calculatedMl })

        // Equal tie-break: Target 15 ml with 50% / 50% -> 750 (7 rem 50), 750 (7 rem 50)
        // Tie-break order ASC -> componentOrder 1 gets extra 1 ml -> 8, 7 (sum = 15)
        val tieCase = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = 15,
            components = listOf(
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-1", percentage = 50),
                BlendComponentInput(BlendSourceType.LOCAL_PRODUCT, productId = "p-2", percentage = 50)
            )
        ) as DomainResult.Success
        assertEquals(listOf(8, 7), tieCase.data.map { it.calculatedMl })
        assertEquals(15, tieCase.data.sumOf { it.calculatedMl ?: 0 })
    }

    @Test
    fun disclaimerMakesNoSafetyOrMedicalClaims() {
        val text = BlendAssistantConstants.EXPERIMENTAL_DISCLAIMER.lowercase()
        assertTrue(text.contains("eksperimental"))
        assertTrue(text.contains("tidak memuat jaminan keamanan"))
    }
}
