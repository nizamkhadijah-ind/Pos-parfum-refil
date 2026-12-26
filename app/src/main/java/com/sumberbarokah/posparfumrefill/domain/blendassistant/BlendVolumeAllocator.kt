package com.sumberbarokah.posparfumrefill.domain.blendassistant

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.validation.DomainValidators

/**
 * Validator dan kalkulator alokasi volume integer murni untuk T21 Perfume Blend Assistant.
 * Menggunakan aritmetika integer Largest Remainder (Hamilton) dengan tie-break `componentOrder` ASC
 * agar jumlah seluruh ml komponen selalu sama persis dengan `targetTotalMl` tanpa Float/Double.
 */
object BlendVolumeAllocator {

    fun parseOptionalTargetTotalMl(raw: String): DomainResult<Int?> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return DomainResult.Success(null)
        }
        return when (
            val parsed = DomainValidators.validateVolumeMlInput(
                raw = trimmed,
                requirePositive = true,
                fieldName = "target_total_ml"
            )
        ) {
            is DomainResult.Success -> DomainResult.Success(parsed.data.value)
            is DomainResult.Failure -> parsed
        }
    }

    fun validateFormulaTextFields(
        formulaName: String,
        testNotes: String?
    ): DomainResult<Pair<String, String?>> {
        val cleanName = formulaName.trim()
        if (cleanName.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama formula wajib diisi.",
                fieldErrors = mapOf("formula_name" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        if (cleanName.length > BlendAssistantConstants.MAX_FORMULA_NAME_LENGTH) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nama formula maksimal ${BlendAssistantConstants.MAX_FORMULA_NAME_LENGTH} karakter.",
                fieldErrors = mapOf("formula_name" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        val cleanNotes = testNotes?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanNotes != null && cleanNotes.length > BlendAssistantConstants.MAX_TEST_NOTES_LENGTH) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Catatan uji maksimal ${BlendAssistantConstants.MAX_TEST_NOTES_LENGTH} karakter.",
                fieldErrors = mapOf("test_notes" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        return DomainResult.Success(cleanName to cleanNotes)
    }

    fun validateAndAllocate(
        targetTotalMl: Int?,
        components: List<BlendComponentInput>
    ): DomainResult<List<BlendAllocatedComponent>> {
        if (targetTotalMl != null) {
            val volCheck = DomainValidators.validateVolumeMl(
                volumeMl = targetTotalMl,
                requirePositive = true,
                fieldName = "target_total_ml"
            )
            if (volCheck is DomainResult.Failure) return volCheck
        }

        if (components.size < BlendAssistantConstants.MIN_AROMAS) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Minimal pilih ${BlendAssistantConstants.MIN_AROMAS} aroma yang berbeda untuk meracik formula.",
                fieldErrors = mapOf("components" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        val seenSourceKeys = hashSetOf<String>()
        val seenProductIds = hashSetOf<String>()
        val fieldErrors = linkedMapOf<String, FieldValidationCode>()
        var percentageTotal = 0L

        val normalizedInputs = components.mapIndexed { index, input ->
            val productId = input.productId?.trim()?.takeIf { it.isNotEmpty() }
            val centralId = input.centralCatalogItemId?.trim()?.takeIf { it.isNotEmpty() }

            val validSourceRef = when (input.sourceType) {
                BlendSourceType.LOCAL_PRODUCT -> productId != null && centralId == null
                BlendSourceType.CENTRAL_CATALOG -> centralId != null
            }
            if (!validSourceRef) {
                fieldErrors["components[$index].source"] = FieldValidationCode.REQUIRED
            }

            val sourceKey = when (input.sourceType) {
                BlendSourceType.LOCAL_PRODUCT -> "LOCAL:${productId.orEmpty()}"
                BlendSourceType.CENTRAL_CATALOG -> "CENTRAL:${centralId.orEmpty()}"
            }
            if (!seenSourceKeys.add(sourceKey) || (productId != null && !seenProductIds.add(productId))) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Setiap aroma dalam satu formula harus berbeda (tidak boleh duplikat).",
                    fieldErrors = mapOf("components[$index]" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }

            if (input.percentage < 1) {
                fieldErrors["components[$index].percentage"] = if (input.percentage < 0) {
                    FieldValidationCode.NEGATIVE_NOT_ALLOWED
                } else {
                    FieldValidationCode.MUST_BE_POSITIVE
                }
            } else if (input.percentage > BlendAssistantConstants.REQUIRED_PERCENTAGE_TOTAL) {
                fieldErrors["components[$index].percentage"] = FieldValidationCode.OUT_OF_RANGE
            } else {
                percentageTotal += input.percentage.toLong()
            }

            BlendComponentInput(
                sourceType = input.sourceType,
                productId = productId,
                centralCatalogItemId = centralId,
                percentage = input.percentage
            )
        }

        if (fieldErrors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Setiap komponen aroma wajib memiliki persentase bulat 1 sampai 100 dan referensi aroma yang sah.",
                fieldErrors = fieldErrors,
                retryable = false
            )
        }

        if (percentageTotal != BlendAssistantConstants.REQUIRED_PERCENTAGE_TOTAL.toLong()) {
            return DomainResult.Failure(
                code = ErrorCode.RECIPE_TOTAL_INVALID,
                safeMessage = "Total persentase seluruh komponen aroma harus tepat 100% (saat ini $percentageTotal%).",
                fieldErrors = mapOf("components" to FieldValidationCode.RECIPE_TOTAL_NOT_100),
                retryable = false
            )
        }

        if (targetTotalMl == null) {
            return DomainResult.Success(
                normalizedInputs.mapIndexed { index, input ->
                    BlendAllocatedComponent(
                        componentOrder = index + 1,
                        sourceType = input.sourceType,
                        productId = input.productId,
                        centralCatalogItemId = input.centralCatalogItemId,
                        percentage = input.percentage,
                        calculatedMl = null
                    )
                }
            )
        }

        val totalLong = targetTotalMl.toLong()
        val working = normalizedInputs.mapIndexed { index, input ->
            val order = index + 1
            val numerator = totalLong * input.percentage.toLong()
            val floorMl = (numerator / 100L).toInt()
            val remainder = (numerator % 100L).toInt()
            WorkingAllocation(
                order = order,
                input = input,
                floorMl = floorMl,
                remainder = remainder,
                finalMl = floorMl
            )
        }

        val floorSum = working.sumOf { it.floorMl }
        var remaining = targetTotalMl - floorSum
        if (remaining > 0) {
            val priority = working.indices.sortedWith(
                compareByDescending<Int> { working[it].remainder }
                    .thenBy { working[it].order }
            )
            for (idx in priority) {
                if (remaining <= 0) break
                working[idx].finalMl += 1
                remaining -= 1
            }
        }

        return DomainResult.Success(
            working.map { entry ->
                BlendAllocatedComponent(
                    componentOrder = entry.order,
                    sourceType = entry.input.sourceType,
                    productId = entry.input.productId,
                    centralCatalogItemId = entry.input.centralCatalogItemId,
                    percentage = entry.input.percentage,
                    calculatedMl = entry.finalMl,
                    floorMl = entry.floorMl,
                    remainderNumerator = entry.remainder
                )
            }
        )
    }

    private class WorkingAllocation(
        val order: Int,
        val input: BlendComponentInput,
        val floorMl: Int,
        val remainder: Int,
        var finalMl: Int
    )
}
