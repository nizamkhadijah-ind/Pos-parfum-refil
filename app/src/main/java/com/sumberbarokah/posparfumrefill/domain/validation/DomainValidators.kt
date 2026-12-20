package com.sumberbarokah.posparfumrefill.domain.validation

import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.PieceQuantity
import com.sumberbarokah.posparfumrefill.domain.model.RecipePercentage
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode

/**
 * Validasi domain murni tanpa ketergantungan Android UI atau database.
 * Seluruh angka uang, volume, kuantitas, dan persentase wajib bilangan bulat.
 */
object DomainValidators {
    private val SIGNED_INTEGER_REGEX = Regex("^-?\\d+$")

    fun validateRupiah(
        amount: Long,
        fieldName: String = "amount"
    ): DomainResult<Rupiah> {
        if (amount < 0L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nominal Rupiah tidak boleh negatif.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                retryable = false
            )
        }
        return DomainResult.Success(Rupiah(amount))
    }

    fun validateRupiahInput(
        raw: String,
        fieldName: String = "amount"
    ): DomainResult<Rupiah> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nominal Rupiah wajib diisi.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        if (!SIGNED_INTEGER_REGEX.matches(trimmed)) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nominal Rupiah harus berupa bilangan bulat tanpa desimal.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.MUST_BE_INTEGER),
                retryable = false
            )
        }
        if (trimmed.startsWith("-")) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nominal Rupiah tidak boleh negatif.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                retryable = false
            )
        }
        val parsed = trimmed.toLongOrNull() ?: return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Nominal Rupiah di luar batas yang didukung.",
            fieldErrors = mapOf(fieldName to FieldValidationCode.OUT_OF_RANGE),
            retryable = false
        )
        return validateRupiah(parsed, fieldName)
    }

    fun validateVolumeMl(
        volumeMl: Int,
        requirePositive: Boolean = true,
        fieldName: String = "volume_ml"
    ): DomainResult<Milliliter> {
        if (volumeMl < 0) {
            return DomainResult.Failure(
                code = ErrorCode.INVALID_VOLUME,
                safeMessage = "Volume tidak boleh negatif.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                retryable = false
            )
        }
        if (requirePositive && volumeMl == 0) {
            return DomainResult.Failure(
                code = ErrorCode.INVALID_VOLUME,
                safeMessage = "Volume harus lebih besar dari 0 ml.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.MUST_BE_POSITIVE),
                retryable = false
            )
        }
        return DomainResult.Success(Milliliter(volumeMl))
    }

    fun validateVolumeMlInput(
        raw: String,
        requirePositive: Boolean = true,
        fieldName: String = "volume_ml"
    ): DomainResult<Milliliter> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Volume (ml) wajib diisi.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        if (!SIGNED_INTEGER_REGEX.matches(trimmed)) {
            return DomainResult.Failure(
                code = ErrorCode.INVALID_VOLUME,
                safeMessage = "Volume harus berupa bilangan bulat ml tanpa desimal.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.MUST_BE_INTEGER),
                retryable = false
            )
        }
        if (trimmed.startsWith("-")) {
            return DomainResult.Failure(
                code = ErrorCode.INVALID_VOLUME,
                safeMessage = "Volume tidak boleh negatif.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                retryable = false
            )
        }
        val parsed = trimmed.toIntOrNull() ?: return DomainResult.Failure(
            code = ErrorCode.INVALID_VOLUME,
            safeMessage = "Volume di luar batas yang didukung.",
            fieldErrors = mapOf(fieldName to FieldValidationCode.OUT_OF_RANGE),
            retryable = false
        )
        return validateVolumeMl(parsed, requirePositive, fieldName)
    }

    fun validateRefillVolumes(
        capacityMl: Int,
        actualFillMl: Int
    ): DomainResult<Pair<Milliliter, Milliliter>> {
        val capacityResult = validateVolumeMl(
            volumeMl = capacityMl,
            requirePositive = true,
            fieldName = "container_capacity_ml"
        )
        if (capacityResult is DomainResult.Failure) return capacityResult

        val actualResult = validateVolumeMl(
            volumeMl = actualFillMl,
            requirePositive = true,
            fieldName = "actual_fill_ml"
        )
        if (actualResult is DomainResult.Failure) return actualResult

        val capacity = (capacityResult as DomainResult.Success).data
        val actual = (actualResult as DomainResult.Success).data

        if (actual.value > capacity.value) {
            return DomainResult.Failure(
                code = ErrorCode.CAPACITY_EXCEEDED,
                safeMessage = "Volume aktual tidak boleh melebihi kapasitas wadah.",
                fieldErrors = mapOf("actual_fill_ml" to FieldValidationCode.EXCEEDS_CAPACITY),
                retryable = false
            )
        }
        return DomainResult.Success(capacity to actual)
    }

    fun validatePieceQuantity(
        quantity: Int,
        requirePositive: Boolean = true,
        fieldName: String = "quantity"
    ): DomainResult<PieceQuantity> {
        if (quantity < 0) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kuantitas tidak boleh negatif.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                retryable = false
            )
        }
        if (requirePositive && quantity == 0) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kuantitas harus lebih besar dari 0.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.MUST_BE_POSITIVE),
                retryable = false
            )
        }
        return DomainResult.Success(PieceQuantity(quantity))
    }

    fun validatePieceQuantityInput(
        raw: String,
        requirePositive: Boolean = true,
        fieldName: String = "quantity"
    ): DomainResult<PieceQuantity> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Kuantitas wajib diisi.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        if (!SIGNED_INTEGER_REGEX.matches(trimmed)) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kuantitas harus berupa bilangan bulat PCS.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.MUST_BE_INTEGER),
                retryable = false
            )
        }
        if (trimmed.startsWith("-")) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kuantitas tidak boleh negatif.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                retryable = false
            )
        }
        val parsed = trimmed.toIntOrNull() ?: return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Kuantitas di luar batas yang didukung.",
            fieldErrors = mapOf(fieldName to FieldValidationCode.OUT_OF_RANGE),
            retryable = false
        )
        return validatePieceQuantity(parsed, requirePositive, fieldName)
    }

    fun validateRecipePercentage(
        percentage: Int,
        fieldName: String = "percentage"
    ): DomainResult<RecipePercentage> {
        if (percentage < RecipePercentage.MIN_VALUE) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Persentase resep tidak boleh kurang dari 0%.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                retryable = false
            )
        }
        if (percentage > RecipePercentage.MAX_VALUE) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Persentase resep tidak boleh lebih dari 100%.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }
        return DomainResult.Success(RecipePercentage(percentage))
    }

    fun validateRecipePercentageInput(
        raw: String,
        fieldName: String = "percentage"
    ): DomainResult<RecipePercentage> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Persentase resep wajib diisi.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        if (!SIGNED_INTEGER_REGEX.matches(trimmed)) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Persentase resep harus berupa bilangan bulat 0 sampai 100.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.MUST_BE_INTEGER),
                retryable = false
            )
        }
        if (trimmed.startsWith("-")) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Persentase resep tidak boleh kurang dari 0%.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                retryable = false
            )
        }
        val parsed = trimmed.toIntOrNull() ?: return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Persentase resep di luar batas 0 sampai 100.",
            fieldErrors = mapOf(fieldName to FieldValidationCode.OUT_OF_RANGE),
            retryable = false
        )
        return validateRecipePercentage(parsed, fieldName)
    }

    fun validateRecipeTotal(
        percentages: List<Int>,
        fieldName: String = "recipe_components"
    ): DomainResult<Int> {
        if (percentages.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.RECIPE_TOTAL_INVALID,
                safeMessage = "Resep minimal harus memiliki satu komponen dengan total tepat 100%.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        val itemErrors = linkedMapOf<String, FieldValidationCode>()
        var total = 0L

        percentages.forEachIndexed { index, value ->
            val validation = validateRecipePercentage(
                percentage = value,
                fieldName = "$fieldName[$index].percentage"
            )
            if (validation is DomainResult.Failure) {
                itemErrors.putAll(validation.fieldErrors)
            } else {
                total += value.toLong()
            }
        }

        if (itemErrors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Setiap persentase komponen resep harus bilangan bulat antara 0% dan 100%.",
                fieldErrors = itemErrors,
                retryable = false
            )
        }

        if (total != RecipePercentage.REQUIRED_TOTAL.toLong()) {
            return DomainResult.Failure(
                code = ErrorCode.RECIPE_TOTAL_INVALID,
                safeMessage = "Total persentase seluruh komponen resep harus tepat 100%.",
                fieldErrors = mapOf(fieldName to FieldValidationCode.RECIPE_TOTAL_NOT_100),
                retryable = false
            )
        }

        return DomainResult.Success(RecipePercentage.REQUIRED_TOTAL)
    }
}
