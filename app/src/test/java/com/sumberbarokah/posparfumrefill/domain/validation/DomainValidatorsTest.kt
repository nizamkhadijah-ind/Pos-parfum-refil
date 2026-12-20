package com.sumberbarokah.posparfumrefill.domain.validation

import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.PieceQuantity
import com.sumberbarokah.posparfumrefill.domain.model.RecipePercentage
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainValidatorsTest {

    // --- Rupiah ---

    @Test
    fun rupiah_rejectsNegativeValue() {
        val result = DomainValidators.validateRupiah(-1L)
        assertTrue(result is DomainResult.Failure)
        val failure = result as DomainResult.Failure
        assertEquals(ErrorCode.VALIDATION_ERROR, failure.code)
        assertEquals(FieldValidationCode.NEGATIVE_NOT_ALLOWED, failure.fieldErrors["amount"])
        assertEquals(false, failure.retryable)
    }

    @Test
    fun rupiah_acceptsZeroAndPositiveInteger() {
        val zero = DomainValidators.validateRupiah(0L) as DomainResult.Success
        val positive = DomainValidators.validateRupiah(15_000L) as DomainResult.Success
        assertEquals(Rupiah(0L), zero.data)
        assertEquals(Rupiah(15_000L), positive.data)
    }

    @Test
    fun rupiahInput_rejectsDecimalNegativeAndBlank() {
        val decimal = DomainValidators.validateRupiahInput("1000.5") as DomainResult.Failure
        assertEquals(FieldValidationCode.MUST_BE_INTEGER, decimal.fieldErrors["amount"])

        val negative = DomainValidators.validateRupiahInput("-500") as DomainResult.Failure
        assertEquals(FieldValidationCode.NEGATIVE_NOT_ALLOWED, negative.fieldErrors["amount"])

        val blank = DomainValidators.validateRupiahInput("   ") as DomainResult.Failure
        assertEquals(ErrorCode.FIELD_REQUIRED, blank.code)
        assertEquals(FieldValidationCode.REQUIRED, blank.fieldErrors["amount"])

        val commaDecimal = DomainValidators.validateRupiahInput("1000,50") as DomainResult.Failure
        assertEquals(FieldValidationCode.MUST_BE_INTEGER, commaDecimal.fieldErrors["amount"])
    }

    @Test
    fun rupiahInput_acceptsValidIntegerString() {
        val result = DomainValidators.validateRupiahInput("25000") as DomainResult.Success
        assertEquals(Rupiah(25_000L), result.data)
    }

    // --- Volume ml ---

    @Test
    fun volumeMl_rejectsNegativeAndZeroWhenPositiveRequired() {
        val negative = DomainValidators.validateVolumeMl(-10) as DomainResult.Failure
        assertEquals(ErrorCode.INVALID_VOLUME, negative.code)
        assertEquals(FieldValidationCode.NEGATIVE_NOT_ALLOWED, negative.fieldErrors["volume_ml"])

        val zeroRequired = DomainValidators.validateVolumeMl(0, requirePositive = true) as DomainResult.Failure
        assertEquals(ErrorCode.INVALID_VOLUME, zeroRequired.code)
        assertEquals(FieldValidationCode.MUST_BE_POSITIVE, zeroRequired.fieldErrors["volume_ml"])
    }

    @Test
    fun volumeMl_acceptsZeroWhenAllowedAndPositiveInteger() {
        val zeroAllowed = DomainValidators.validateVolumeMl(0, requirePositive = false) as DomainResult.Success
        val positive = DomainValidators.validateVolumeMl(30, requirePositive = true) as DomainResult.Success
        assertEquals(Milliliter(0), zeroAllowed.data)
        assertEquals(Milliliter(30), positive.data)
    }

    @Test
    fun volumeMlInput_rejectsDecimalsNegativesAndNonDigits() {
        val decimal = DomainValidators.validateVolumeMlInput("12.5") as DomainResult.Failure
        assertEquals(ErrorCode.INVALID_VOLUME, decimal.code)
        assertEquals(FieldValidationCode.MUST_BE_INTEGER, decimal.fieldErrors["volume_ml"])

        val alpha = DomainValidators.validateVolumeMlInput("30ml") as DomainResult.Failure
        assertEquals(FieldValidationCode.MUST_BE_INTEGER, alpha.fieldErrors["volume_ml"])

        val negative = DomainValidators.validateVolumeMlInput("-5") as DomainResult.Failure
        assertEquals(FieldValidationCode.NEGATIVE_NOT_ALLOWED, negative.fieldErrors["volume_ml"])

        val blank = DomainValidators.validateVolumeMlInput("") as DomainResult.Failure
        assertEquals(ErrorCode.FIELD_REQUIRED, blank.code)
    }

    @Test
    fun refillVolumes_rejectsActualExceedingCapacityAndAcceptsValidRange() {
        val exceeded = DomainValidators.validateRefillVolumes(capacityMl = 30, actualFillMl = 31) as DomainResult.Failure
        assertEquals(ErrorCode.CAPACITY_EXCEEDED, exceeded.code)
        assertEquals(FieldValidationCode.EXCEEDS_CAPACITY, exceeded.fieldErrors["actual_fill_ml"])

        val exact = DomainValidators.validateRefillVolumes(capacityMl = 30, actualFillMl = 30) as DomainResult.Success
        assertEquals(Milliliter(30), exact.data.first)
        assertEquals(Milliliter(30), exact.data.second)

        val partial = DomainValidators.validateRefillVolumes(capacityMl = 30, actualFillMl = 20) as DomainResult.Success
        assertEquals(Milliliter(30), partial.data.first)
        assertEquals(Milliliter(20), partial.data.second)
    }

    // --- Piece Quantity (PCS) ---

    @Test
    fun pieceQuantity_rejectsNegativeAndZeroWhenPositiveRequired() {
        val negative = DomainValidators.validatePieceQuantity(-1) as DomainResult.Failure
        assertEquals(ErrorCode.VALIDATION_ERROR, negative.code)
        assertEquals(FieldValidationCode.NEGATIVE_NOT_ALLOWED, negative.fieldErrors["quantity"])

        val zeroRequired = DomainValidators.validatePieceQuantity(0, requirePositive = true) as DomainResult.Failure
        assertEquals(FieldValidationCode.MUST_BE_POSITIVE, zeroRequired.fieldErrors["quantity"])
    }

    @Test
    fun pieceQuantity_acceptsZeroWhenAllowedAndPositiveInteger() {
        val zeroAllowed = DomainValidators.validatePieceQuantity(0, requirePositive = false) as DomainResult.Success
        val positive = DomainValidators.validatePieceQuantity(5) as DomainResult.Success
        assertEquals(PieceQuantity(0), zeroAllowed.data)
        assertEquals(PieceQuantity(5), positive.data)
    }

    @Test
    fun pieceQuantityInput_rejectsDecimalAndNegative() {
        val decimal = DomainValidators.validatePieceQuantityInput("2.5") as DomainResult.Failure
        assertEquals(FieldValidationCode.MUST_BE_INTEGER, decimal.fieldErrors["quantity"])

        val negative = DomainValidators.validatePieceQuantityInput("-2") as DomainResult.Failure
        assertEquals(FieldValidationCode.NEGATIVE_NOT_ALLOWED, negative.fieldErrors["quantity"])
    }

    // --- Recipe Percentage & Total ---

    @Test
    fun recipePercentage_rejectsMinusOneAndOneHundredOne() {
        val below = DomainValidators.validateRecipePercentage(-1) as DomainResult.Failure
        assertEquals(ErrorCode.VALIDATION_ERROR, below.code)
        assertEquals(FieldValidationCode.NEGATIVE_NOT_ALLOWED, below.fieldErrors["percentage"])

        val above = DomainValidators.validateRecipePercentage(101) as DomainResult.Failure
        assertEquals(ErrorCode.VALIDATION_ERROR, above.code)
        assertEquals(FieldValidationCode.OUT_OF_RANGE, above.fieldErrors["percentage"])
    }

    @Test
    fun recipePercentageInput_rejectsDecimals() {
        val decimal = DomainValidators.validateRecipePercentageInput("50.5") as DomainResult.Failure
        assertEquals(FieldValidationCode.MUST_BE_INTEGER, decimal.fieldErrors["percentage"])

        val valid = DomainValidators.validateRecipePercentageInput("50") as DomainResult.Success
        assertEquals(RecipePercentage(50), valid.data)
    }

    @Test
    fun recipePercentage_acceptsZeroAndHundredBoundaries() {
        val zero = DomainValidators.validateRecipePercentage(0) as DomainResult.Success
        val hundred = DomainValidators.validateRecipePercentage(100) as DomainResult.Success
        assertEquals(RecipePercentage(0), zero.data)
        assertEquals(RecipePercentage(100), hundred.data)
    }

    @Test
    fun recipeTotal_rejects99And101AndEmptyAndOutOfRange() {
        val total99 = DomainValidators.validateRecipeTotal(listOf(50, 49)) as DomainResult.Failure
        assertEquals(ErrorCode.RECIPE_TOTAL_INVALID, total99.code)
        assertEquals(FieldValidationCode.RECIPE_TOTAL_NOT_100, total99.fieldErrors["recipe_components"])

        val total101 = DomainValidators.validateRecipeTotal(listOf(50, 40, 11)) as DomainResult.Failure
        assertEquals(ErrorCode.RECIPE_TOTAL_INVALID, total101.code)
        assertEquals(FieldValidationCode.RECIPE_TOTAL_NOT_100, total101.fieldErrors["recipe_components"])

        val empty = DomainValidators.validateRecipeTotal(emptyList()) as DomainResult.Failure
        assertEquals(ErrorCode.RECIPE_TOTAL_INVALID, empty.code)
        assertEquals(FieldValidationCode.REQUIRED, empty.fieldErrors["recipe_components"])

        val outOfRange = DomainValidators.validateRecipeTotal(listOf(101, -1)) as DomainResult.Failure
        assertEquals(ErrorCode.VALIDATION_ERROR, outOfRange.code)
        assertEquals(FieldValidationCode.OUT_OF_RANGE, outOfRange.fieldErrors["recipe_components[0].percentage"])
        assertEquals(FieldValidationCode.NEGATIVE_NOT_ALLOWED, outOfRange.fieldErrors["recipe_components[1].percentage"])
    }

    @Test
    fun recipeTotal_acceptsExactly100() {
        val standard = DomainValidators.validateRecipeTotal(listOf(50, 40, 10)) as DomainResult.Success
        assertEquals(100, standard.data)

        val pureSeed = DomainValidators.validateRecipeTotal(listOf(100)) as DomainResult.Success
        assertEquals(100, pureSeed.data)

        val withOptionalZero = DomainValidators.validateRecipeTotal(listOf(60, 40, 0)) as DomainResult.Success
        assertEquals(100, withOptionalZero.data)
    }

    // --- Value Class Guardrails ---

    @Test(expected = IllegalArgumentException::class)
    fun rupiahConstructor_throwsOnNegative() {
        Rupiah(-1L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun milliliterConstructor_throwsOnNegative() {
        Milliliter(-1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun pieceQuantityConstructor_throwsOnNegative() {
        PieceQuantity(-1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun recipePercentageConstructor_throwsAbove100() {
        RecipePercentage(101)
    }
}
