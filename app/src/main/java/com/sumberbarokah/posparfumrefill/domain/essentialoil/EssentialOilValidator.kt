package com.sumberbarokah.posparfumrefill.domain.essentialoil

import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeContextItem
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeDomainBoundary
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.validation.DomainValidators
import java.util.Locale

data class ValidatedIngredientFields(
    val commonName: String,
    val botanicalName: String?,
    val inciName: String?,
    val synonyms: String?,
    val originInfo: String?,
    val plantPart: String?,
    val extractionMethod: String?,
    val aromaCharacter: String?,
    val supplierName: String?,
    val brandName: String?,
    val ingredientNotes: String?
)

data class ValidatedSafetyReferenceFields(
    val sourceType: EssentialOilSourceType,
    val publisherName: String,
    val documentTitle: String,
    val documentVersion: String?,
    val publishedAtEpochMillis: Long?,
    val reviewedAtEpochMillis: Long?,
    val referenceLocator: String?,
    val sourceUrl: String?,
    val reviewStatus: SafetyReviewStatus,
    val reviewNotes: String?
)

data class ValidatedFormulaTextFields(
    val formulaName: String,
    val intendedPurpose: String?,
    val formulaNotes: String?,
    val testNotes: String?
)

/**
 * Validator domain murni T22 Essential Oil Assistant:
 * - Menolak metadata palsu/auto-fill (field kosong tetap null).
 * - Memisahkan secara ketat aturan BLENDING (min 2 bahan, integer 1-100%, total 100%, Largest Remainder ml)
 *   dari LAYERING (min 1 bahan, urutan stabil, percentage & target_total_ml & calculated_volume_ml wajib null).
 * - Menolak sumber IFF sebagai referensi keselamatan essential oil.
 * - Menyusun peringatan non-dismissable dan batas data AI cloud tanpa PII/POS.
 */
object EssentialOilValidator {

    fun normalizeOptionalText(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }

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

    fun validateIngredientFields(
        commonName: String,
        botanicalName: String?,
        inciName: String?,
        synonyms: String?,
        originInfo: String?,
        plantPart: String?,
        extractionMethod: String?,
        aromaCharacter: String?,
        supplierName: String?,
        brandName: String?,
        ingredientNotes: String?
    ): DomainResult<ValidatedIngredientFields> {
        val cleanCommonName = commonName.trim()
        if (cleanCommonName.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama umum essential oil wajib diisi.",
                fieldErrors = mapOf("common_name" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        val fieldErrors = linkedMapOf<String, FieldValidationCode>()
        if (cleanCommonName.length > EssentialOilConstants.MAX_COMMON_NAME_LENGTH) {
            fieldErrors["common_name"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanBotanical = normalizeOptionalText(botanicalName)
        if ((cleanBotanical?.length ?: 0) > EssentialOilConstants.MAX_BOTANICAL_NAME_LENGTH) {
            fieldErrors["botanical_name"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanInci = normalizeOptionalText(inciName)
        if ((cleanInci?.length ?: 0) > EssentialOilConstants.MAX_INCI_NAME_LENGTH) {
            fieldErrors["inci_name"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanSynonyms = normalizeOptionalText(synonyms)
        if ((cleanSynonyms?.length ?: 0) > EssentialOilConstants.MAX_SYNONYMS_LENGTH) {
            fieldErrors["synonyms"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanOrigin = normalizeOptionalText(originInfo)
        if ((cleanOrigin?.length ?: 0) > EssentialOilConstants.MAX_ORIGIN_INFO_LENGTH) {
            fieldErrors["origin_info"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanPlantPart = normalizeOptionalText(plantPart)
        if ((cleanPlantPart?.length ?: 0) > EssentialOilConstants.MAX_PLANT_PART_LENGTH) {
            fieldErrors["plant_part"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanExtraction = normalizeOptionalText(extractionMethod)
        if ((cleanExtraction?.length ?: 0) > EssentialOilConstants.MAX_EXTRACTION_METHOD_LENGTH) {
            fieldErrors["extraction_method"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanAroma = normalizeOptionalText(aromaCharacter)
        if ((cleanAroma?.length ?: 0) > EssentialOilConstants.MAX_AROMA_CHARACTER_LENGTH) {
            fieldErrors["aroma_character"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanSupplier = normalizeOptionalText(supplierName)
        if ((cleanSupplier?.length ?: 0) > EssentialOilConstants.MAX_SUPPLIER_NAME_LENGTH) {
            fieldErrors["supplier_name"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanBrand = normalizeOptionalText(brandName)
        if ((cleanBrand?.length ?: 0) > EssentialOilConstants.MAX_BRAND_NAME_LENGTH) {
            fieldErrors["brand_name"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanNotes = normalizeOptionalText(ingredientNotes)
        if ((cleanNotes?.length ?: 0) > EssentialOilConstants.MAX_NOTES_LENGTH) {
            fieldErrors["ingredient_notes"] = FieldValidationCode.OUT_OF_RANGE
        }

        if (fieldErrors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Panjang input identitas essential oil melebihi batas yang diizinkan.",
                fieldErrors = fieldErrors,
                retryable = false
            )
        }

        return DomainResult.Success(
            ValidatedIngredientFields(
                commonName = cleanCommonName,
                botanicalName = cleanBotanical,
                inciName = cleanInci,
                synonyms = cleanSynonyms,
                originInfo = cleanOrigin,
                plantPart = cleanPlantPart,
                extractionMethod = cleanExtraction,
                aromaCharacter = cleanAroma,
                supplierName = cleanSupplier,
                brandName = cleanBrand,
                ingredientNotes = cleanNotes
            )
        )
    }

    fun validateSafetyReferenceFields(
        sourceType: EssentialOilSourceType,
        publisherName: String,
        documentTitle: String,
        documentVersion: String?,
        publishedAtEpochMillis: Long?,
        reviewedAtEpochMillis: Long?,
        referenceLocator: String?,
        sourceUrl: String?,
        reviewStatus: SafetyReviewStatus,
        reviewNotes: String?
    ): DomainResult<ValidatedSafetyReferenceFields> {
        val cleanPublisher = publisherName.trim()
        val cleanTitle = documentTitle.trim()
        val missingErrors = linkedMapOf<String, FieldValidationCode>()
        if (cleanPublisher.isEmpty()) {
            missingErrors["publisher_name"] = FieldValidationCode.REQUIRED
        }
        if (cleanTitle.isEmpty()) {
            missingErrors["document_title"] = FieldValidationCode.REQUIRED
        }
        if (missingErrors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Penerbit dan judul dokumen referensi keselamatan wajib diisi.",
                fieldErrors = missingErrors,
                retryable = false
            )
        }

        val iffBoundary = FragranceKnowledgeDomainBoundary.validateNotUsedAsEssentialOilSafetyReference(
            requestedPurpose = "essential_oil_safety",
            sourcePublisher = cleanPublisher
        )
        if (iffBoundary is DomainResult.Failure) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = iffBoundary.safeMessage,
                fieldErrors = mapOf("publisher_name" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }
        val normalizedPublisherUpper = cleanPublisher.uppercase(Locale.ROOT)
        if (normalizedPublisherUpper.contains("INTERNATIONAL FLAVORS & FRAGRANCES") ||
            Regex("\\bIFF\\b").containsMatchIn(normalizedPublisherUpper)
        ) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Sumber IFF adalah referensi bahan baku fragrance dan dilarang digunakan sebagai sumber keselamatan essential oil.",
                fieldErrors = mapOf("publisher_name" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        val cleanVersion = normalizeOptionalText(documentVersion)
        val cleanLocator = normalizeOptionalText(referenceLocator)
        val cleanUrl = normalizeOptionalText(sourceUrl)
        val cleanNotes = normalizeOptionalText(reviewNotes)

        val rangeErrors = linkedMapOf<String, FieldValidationCode>()
        if (cleanPublisher.length > EssentialOilConstants.MAX_PUBLISHER_NAME_LENGTH) {
            rangeErrors["publisher_name"] = FieldValidationCode.OUT_OF_RANGE
        }
        if (cleanTitle.length > EssentialOilConstants.MAX_DOCUMENT_TITLE_LENGTH) {
            rangeErrors["document_title"] = FieldValidationCode.OUT_OF_RANGE
        }
        if ((cleanVersion?.length ?: 0) > EssentialOilConstants.MAX_DOCUMENT_VERSION_LENGTH) {
            rangeErrors["document_version"] = FieldValidationCode.OUT_OF_RANGE
        }
        if ((cleanLocator?.length ?: 0) > EssentialOilConstants.MAX_REFERENCE_LOCATOR_LENGTH) {
            rangeErrors["reference_locator"] = FieldValidationCode.OUT_OF_RANGE
        }
        if ((cleanUrl?.length ?: 0) > EssentialOilConstants.MAX_SOURCE_URL_LENGTH) {
            rangeErrors["source_url"] = FieldValidationCode.OUT_OF_RANGE
        }
        if (cleanUrl != null && !cleanUrl.startsWith("https://", ignoreCase = true) && !cleanUrl.startsWith("http://", ignoreCase = true)) {
            rangeErrors["source_url"] = FieldValidationCode.OUT_OF_RANGE
        }
        if ((cleanNotes?.length ?: 0) > EssentialOilConstants.MAX_NOTES_LENGTH) {
            rangeErrors["review_notes"] = FieldValidationCode.OUT_OF_RANGE
        }
        if (publishedAtEpochMillis != null && publishedAtEpochMillis <= 0L) {
            rangeErrors["published_at"] = FieldValidationCode.MUST_BE_POSITIVE
        }
        if (reviewedAtEpochMillis != null && reviewedAtEpochMillis <= 0L) {
            rangeErrors["reviewed_at"] = FieldValidationCode.MUST_BE_POSITIVE
        }
        if (rangeErrors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Metadata referensi keselamatan tidak valid atau melebihi panjang maksimal.",
                fieldErrors = rangeErrors,
                retryable = false
            )
        }

        return DomainResult.Success(
            ValidatedSafetyReferenceFields(
                sourceType = sourceType,
                publisherName = cleanPublisher,
                documentTitle = cleanTitle,
                documentVersion = cleanVersion,
                publishedAtEpochMillis = publishedAtEpochMillis,
                reviewedAtEpochMillis = reviewedAtEpochMillis,
                referenceLocator = cleanLocator,
                sourceUrl = cleanUrl,
                reviewStatus = reviewStatus,
                reviewNotes = cleanNotes
            )
        )
    }

    fun computeReferenceCompletenessWarnings(
        sourceType: EssentialOilSourceType,
        documentVersion: String?,
        publishedAtEpochMillis: Long?,
        reviewedAtEpochMillis: Long?,
        referenceLocator: String?,
        reviewStatus: SafetyReviewStatus
    ): List<String> {
        val warnings = mutableListOf<String>()
        if (reviewStatus == SafetyReviewStatus.CONFLICT) {
            warnings += "Status referensi KONFLIK — perlu verifikasi sumber asli sebelum dipakai."
        } else if (reviewStatus == SafetyReviewStatus.INCOMPLETE) {
            warnings += "Referensi ditandai BELUM LENGKAP."
        } else if (reviewStatus == SafetyReviewStatus.UNREVIEWED) {
            warnings += "Referensi BELUM DITINJAU OWNER."
        }
        if (documentVersion.isNullOrBlank()) {
            warnings += "Versi dokumen sumber belum dicatat."
        }
        if (publishedAtEpochMillis == null) {
            warnings += "Tanggal terbit dokumen sumber belum dicatat."
        }
        if (referenceLocator.isNullOrBlank()) {
            warnings += "Locator bagian/halaman dokumen sumber belum dicatat."
        }
        if (reviewStatus == SafetyReviewStatus.REVIEWED && reviewedAtEpochMillis == null) {
            warnings += "Tanggal peninjauan OWNER belum dicatat."
        }
        if (sourceType == EssentialOilSourceType.OTHER) {
            warnings += "Sumber bertipe OTHER; pastikan validitas dokumen asli sebelum meracik."
        }
        return warnings
    }

    fun summarizeIngredientSafety(
        ingredientName: String,
        references: List<EssentialOilSafetyReferenceRecord>
    ): EssentialOilIngredientSafetyAssessment {
        if (references.isEmpty()) {
            return EssentialOilIngredientSafetyAssessment(
                summaryStatus = IngredientSafetySummaryStatus.NO_REFERENCE,
                referenceCount = 0,
                reviewedCount = 0,
                hasWarning = true,
                warnings = listOf(
                    "${EssentialOilConstants.UNVERIFIED_NOTICE_PREFIX}: Bahan '$ingredientName' belum memiliki referensi keselamatan."
                ),
                primaryReferenceSummary = null
            )
        }

        val hasConflict = references.any { it.reviewStatus == SafetyReviewStatus.CONFLICT }
        val hasIncomplete = references.any { it.reviewStatus == SafetyReviewStatus.INCOMPLETE }
        val reviewedRefs = references.filter { it.reviewStatus == SafetyReviewStatus.REVIEWED }
        val unreviewedRefs = references.filter { it.reviewStatus == SafetyReviewStatus.UNREVIEWED }

        val summaryStatus = when {
            hasConflict -> IngredientSafetySummaryStatus.CONFLICT
            hasIncomplete -> IngredientSafetySummaryStatus.INCOMPLETE
            reviewedRefs.isNotEmpty() -> IngredientSafetySummaryStatus.OWNER_REVIEWED_NOT_CERTIFIED
            else -> IngredientSafetySummaryStatus.UNREVIEWED
        }

        val warnings = mutableListOf<String>()
        if (hasConflict) {
            warnings += "${EssentialOilConstants.UNVERIFIED_NOTICE_PREFIX}: Bahan '$ingredientName' memiliki konflik antar referensi keselamatan."
        }
        if (hasIncomplete) {
            warnings += "${EssentialOilConstants.UNVERIFIED_NOTICE_PREFIX}: Referensi bahan '$ingredientName' masih belum lengkap."
        }
        if (reviewedRefs.isEmpty() && unreviewedRefs.isNotEmpty()) {
            warnings += "${EssentialOilConstants.UNVERIFIED_NOTICE_PREFIX}: Bahan '$ingredientName' belum memiliki referensi berstatus ditinjau OWNER."
        } else if (unreviewedRefs.isNotEmpty()) {
            warnings += "Sebagian referensi bahan '$ingredientName' masih berstatus belum ditinjau."
        }
        references.flatMap { it.completenessWarnings }.distinct().take(4).forEach { w ->
            if (!warnings.contains(w)) warnings += w
        }

        val primary = (reviewedRefs.firstOrNull() ?: references.firstOrNull())?.let { ref ->
            buildString {
                append(ref.publisherName)
                append(" — ")
                append(ref.documentTitle)
                ref.documentVersion?.let { append(" (v").append(it).append(")") }
                ref.referenceLocator?.let { append(" [").append(it).append("]") }
                append(" | Status: ")
                append(ref.reviewStatus.displayLabel)
            }
        }

        return EssentialOilIngredientSafetyAssessment(
            summaryStatus = summaryStatus,
            referenceCount = references.size,
            reviewedCount = reviewedRefs.size,
            hasWarning = summaryStatus != IngredientSafetySummaryStatus.OWNER_REVIEWED_NOT_CERTIFIED || warnings.isNotEmpty(),
            warnings = warnings,
            primaryReferenceSummary = primary
        )
    }

    fun validateFormulaTextFields(
        formulaName: String,
        intendedPurpose: String?,
        formulaNotes: String?,
        testNotes: String?
    ): DomainResult<ValidatedFormulaTextFields> {
        val cleanName = formulaName.trim()
        if (cleanName.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama formula essential oil wajib diisi.",
                fieldErrors = mapOf("formula_name" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        val fieldErrors = linkedMapOf<String, FieldValidationCode>()
        if (cleanName.length > EssentialOilConstants.MAX_FORMULA_NAME_LENGTH) {
            fieldErrors["formula_name"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanPurpose = normalizeOptionalText(intendedPurpose)
        if ((cleanPurpose?.length ?: 0) > EssentialOilConstants.MAX_INTENDED_PURPOSE_LENGTH) {
            fieldErrors["intended_purpose"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanFormulaNotes = normalizeOptionalText(formulaNotes)
        if ((cleanFormulaNotes?.length ?: 0) > EssentialOilConstants.MAX_NOTES_LENGTH) {
            fieldErrors["formula_notes"] = FieldValidationCode.OUT_OF_RANGE
        }
        val cleanTestNotes = normalizeOptionalText(testNotes)
        if ((cleanTestNotes?.length ?: 0) > EssentialOilConstants.MAX_NOTES_LENGTH) {
            fieldErrors["test_notes"] = FieldValidationCode.OUT_OF_RANGE
        }
        if (fieldErrors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Panjang teks formula melebihi batas yang diizinkan.",
                fieldErrors = fieldErrors,
                retryable = false
            )
        }
        return DomainResult.Success(
            ValidatedFormulaTextFields(
                formulaName = cleanName,
                intendedPurpose = cleanPurpose,
                formulaNotes = cleanFormulaNotes,
                testNotes = cleanTestNotes
            )
        )
    }

    fun validateAndAllocateComposition(
        formulaType: EssentialOilFormulaType,
        targetTotalMl: Int?,
        components: List<EssentialOilFormulaComponentInput>
    ): DomainResult<List<EssentialOilValidatedComponent>> {
        return when (formulaType) {
            EssentialOilFormulaType.BLENDING -> validateBlendingComposition(targetTotalMl, components)
            EssentialOilFormulaType.LAYERING -> validateLayeringComposition(targetTotalMl, components)
        }
    }

    private fun validateBlendingComposition(
        targetTotalMl: Int?,
        components: List<EssentialOilFormulaComponentInput>
    ): DomainResult<List<EssentialOilValidatedComponent>> {
        if (targetTotalMl != null) {
            val volCheck = DomainValidators.validateVolumeMl(
                volumeMl = targetTotalMl,
                requirePositive = true,
                fieldName = "target_total_ml"
            )
            if (volCheck is DomainResult.Failure) return volCheck
        }

        if (components.size < EssentialOilConstants.MIN_BLENDING_INGREDIENTS) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Formula blending wajib memiliki minimal ${EssentialOilConstants.MIN_BLENDING_INGREDIENTS} bahan essential oil berbeda.",
                fieldErrors = mapOf("components" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        val seenIngredientIds = hashSetOf<String>()
        val fieldErrors = linkedMapOf<String, FieldValidationCode>()
        var percentageTotal = 0L

        val normalized = components.mapIndexed { index, input ->
            val ingredientId = input.ingredientId.trim()
            if (ingredientId.isEmpty()) {
                fieldErrors["components[$index].ingredient_id"] = FieldValidationCode.REQUIRED
            } else if (!seenIngredientIds.add(ingredientId)) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Setiap bahan essential oil dalam satu formula harus berbeda (tidak boleh duplikat).",
                    fieldErrors = mapOf("components[$index]" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }

            val pct = input.percentage
            if (pct == null) {
                fieldErrors["components[$index].percentage"] = FieldValidationCode.REQUIRED
            } else if (pct < 1) {
                fieldErrors["components[$index].percentage"] = if (pct < 0) {
                    FieldValidationCode.NEGATIVE_NOT_ALLOWED
                } else {
                    FieldValidationCode.MUST_BE_POSITIVE
                }
            } else if (pct > EssentialOilConstants.REQUIRED_PERCENTAGE_TOTAL) {
                fieldErrors["components[$index].percentage"] = FieldValidationCode.OUT_OF_RANGE
            } else {
                percentageTotal += pct.toLong()
            }

            ingredientId to pct
        }

        if (fieldErrors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Setiap bahan blending wajib memiliki persentase integer 1 sampai 100.",
                fieldErrors = fieldErrors,
                retryable = false
            )
        }

        if (percentageTotal != EssentialOilConstants.REQUIRED_PERCENTAGE_TOTAL.toLong()) {
            return DomainResult.Failure(
                code = ErrorCode.RECIPE_TOTAL_INVALID,
                safeMessage = "Total persentase seluruh komponen blending harus tepat 100% (saat ini $percentageTotal%).",
                fieldErrors = mapOf("components" to FieldValidationCode.RECIPE_TOTAL_NOT_100),
                retryable = false
            )
        }

        if (targetTotalMl == null) {
            return DomainResult.Success(
                normalized.mapIndexed { index, (ingredientId, pct) ->
                    EssentialOilValidatedComponent(
                        componentOrder = index + 1,
                        ingredientId = ingredientId,
                        percentage = pct!!,
                        calculatedVolumeMl = null
                    )
                }
            )
        }

        val totalLong = targetTotalMl.toLong()
        val working = normalized.mapIndexed { index, (ingredientId, pct) ->
            val order = index + 1
            val safePct = pct!!
            val numerator = totalLong * safePct.toLong()
            val floorMl = (numerator / 100L).toInt()
            val remainder = (numerator % 100L).toInt()
            WorkingAllocation(
                order = order,
                ingredientId = ingredientId,
                percentage = safePct,
                floorMl = floorMl,
                remainder = remainder,
                finalMl = floorMl
            )
        }

        var remaining = targetTotalMl - working.sumOf { it.floorMl }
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
                EssentialOilValidatedComponent(
                    componentOrder = entry.order,
                    ingredientId = entry.ingredientId,
                    percentage = entry.percentage,
                    calculatedVolumeMl = entry.finalMl,
                    floorMl = entry.floorMl,
                    remainderNumerator = entry.remainder
                )
            }
        )
    }

    private fun validateLayeringComposition(
        targetTotalMl: Int?,
        components: List<EssentialOilFormulaComponentInput>
    ): DomainResult<List<EssentialOilValidatedComponent>> {
        if (targetTotalMl != null) {
            return DomainResult.Failure(
                code = ErrorCode.INVALID_VOLUME,
                safeMessage = "Formula layering tidak boleh memiliki target volume ml campuran.",
                fieldErrors = mapOf("target_total_ml" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        if (components.size < EssentialOilConstants.MIN_LAYERING_INGREDIENTS) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Formula layering wajib memiliki minimal ${EssentialOilConstants.MIN_LAYERING_INGREDIENTS} bahan essential oil.",
                fieldErrors = mapOf("components" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        val seenIngredientIds = hashSetOf<String>()
        val result = mutableListOf<EssentialOilValidatedComponent>()

        components.forEachIndexed { index, input ->
            val ingredientId = input.ingredientId.trim()
            if (ingredientId.isEmpty()) {
                return DomainResult.Failure(
                    code = ErrorCode.FIELD_REQUIRED,
                    safeMessage = "Identitas bahan essential oil pada langkah ke-${index + 1} wajib diisi.",
                    fieldErrors = mapOf("components[$index].ingredient_id" to FieldValidationCode.REQUIRED),
                    retryable = false
                )
            }
            if (!seenIngredientIds.add(ingredientId)) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Urutan layering tidak boleh memuat bahan yang sama lebih dari satu kali.",
                    fieldErrors = mapOf("components[$index]" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }
            if (input.percentage != null) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Formula layering tidak boleh memiliki persentase campuran.",
                    fieldErrors = mapOf("components[$index].percentage" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }
            result += EssentialOilValidatedComponent(
                componentOrder = index + 1,
                ingredientId = ingredientId,
                percentage = null,
                calculatedVolumeMl = null
            )
        }

        return DomainResult.Success(result)
    }

    fun synthesizeFormulaSafetyNotice(
        assessments: List<EssentialOilIngredientSafetyAssessment>
    ): Pair<Boolean, String> {
        val allWarnings = assessments.flatMap { it.warnings }.distinct()
        val hasUnverifiedOrIncomplete = assessments.any { it.hasWarning }
        val notice = buildString {
            if (hasUnverifiedOrIncomplete) {
                append(EssentialOilConstants.UNVERIFIED_NOTICE_PREFIX)
                append(": ")
                if (allWarnings.isNotEmpty()) {
                    append(allWarnings.joinToString(separator = " • "))
                } else {
                    append("Sebagian data keselamatan bahan belum lengkap atau belum ditinjau OWNER.")
                }
                append(" ")
            } else {
                append("Seluruh bahan terpilih memiliki referensi berstatus ")
                append(EssentialOilConstants.REVIEWED_NON_CERTIFICATION_LABEL)
                append(". ")
            }
            append(EssentialOilConstants.EXPERIMENTAL_DISCLAIMER)
        }
        return hasUnverifiedOrIncomplete to notice
    }

    /**
     * Menyiapkan payload batas AI Cloud masa depan hanya dari bahan terpilih OWNER dan referensi yang ada.
     * Menolak konteks IFF apabila tidak memenuhi `notSafetySource == true` atau memiliki hak distribusi tidak sah.
     */
    fun buildAiContextBoundary(
        requestId: String,
        exposureContext: ExposureContext,
        intendedPurpose: String?,
        selectedDetails: List<EssentialOilIngredientDetail>,
        optionalFragranceKnowledgeContexts: List<FragranceKnowledgeContextItem> = emptyList()
    ): DomainResult<EssentialOilAiContextBoundary> {
        val cleanRequestId = requestId.trim()
        if (cleanRequestId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Request ID wajib diisi untuk menyiapkan batas konteks AI.",
                fieldErrors = mapOf("request_id" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        if (selectedDetails.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Minimal satu bahan essential oil harus dipilih untuk konteks analisis.",
                fieldErrors = mapOf("selected_ingredients" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        val filteredKnowledge = optionalFragranceKnowledgeContexts.filter { ctx ->
            ctx.notSafetySource && ctx.rightsStatus.isDistributableInAsset
        }

        val payloads = selectedDetails.map { detail ->
            val ing = detail.ingredient
            EssentialOilAiIngredientPayload(
                ingredientId = ing.id,
                commonName = ing.commonName,
                botanicalName = ing.botanicalName,
                inciName = ing.inciName,
                plantPart = ing.plantPart,
                extractionMethod = ing.extractionMethod,
                aromaCharacter = ing.aromaCharacter,
                safetySummaryStatus = ing.safetyAssessment.summaryStatus,
                references = detail.references.map { ref ->
                    EssentialOilAiReferenceSummary(
                        sourceType = ref.sourceType,
                        publisherName = ref.publisherName,
                        documentTitle = ref.documentTitle,
                        documentVersion = ref.documentVersion,
                        referenceLocator = ref.referenceLocator,
                        reviewStatus = ref.reviewStatus
                    )
                }
            )
        }

        val (_, notice) = synthesizeFormulaSafetyNotice(selectedDetails.map { it.ingredient.safetyAssessment })
        val warnings = (selectedDetails.flatMap { it.ingredient.safetyAssessment.warnings } + notice).distinct()

        return DomainResult.Success(
            EssentialOilAiContextBoundary(
                requestId = cleanRequestId,
                exposureContext = exposureContext,
                intendedPurpose = normalizeOptionalText(intendedPurpose),
                selectedIngredients = payloads,
                safetyWarnings = warnings,
                optionalFragranceKnowledgeContexts = filteredKnowledge,
                cloudGatewayReady = false,
                boundaryNotice = EssentialOilConstants.CLOUD_AI_DISABLED_NOTICE,
                disclaimer = EssentialOilConstants.EXPERIMENTAL_DISCLAIMER
            )
        )
    }

    private class WorkingAllocation(
        val order: Int,
        val ingredientId: String,
        val percentage: Int,
        val floorMl: Int,
        val remainder: Int,
        var finalMl: Int
    )
}
