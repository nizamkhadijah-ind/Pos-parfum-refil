package com.sumberbarokah.posparfumrefill.domain.essentialoil

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EssentialOilValidatorAndBoundaryTest {

    @Test
    fun ingredientFields_normalizeBlankOptionalMetadataToNullWithoutFabrication() {
        val result = EssentialOilValidator.validateIngredientFields(
            commonName = "  Lavender  ",
            botanicalName = "   ",
            inciName = "",
            synonyms = "   ",
            originInfo = " ",
            plantPart = "",
            extractionMethod = null,
            aromaCharacter = "  Floral lembut  ",
            supplierName = "",
            brandName = "   ",
            ingredientNotes = ""
        )
        assertTrue(result is DomainResult.Success)
        val clean = (result as DomainResult.Success).data
        assertEquals("Lavender", clean.commonName)
        assertNull(clean.botanicalName)
        assertNull(clean.inciName)
        assertNull(clean.synonyms)
        assertNull(clean.originInfo)
        assertNull(clean.plantPart)
        assertNull(clean.extractionMethod)
        assertEquals("Floral lembut", clean.aromaCharacter)
        assertNull(clean.supplierName)
        assertNull(clean.brandName)
        assertNull(clean.ingredientNotes)
    }

    @Test
    fun ingredientFields_rejectBlankCommonName() {
        val result = EssentialOilValidator.validateIngredientFields(
            commonName = "   ",
            botanicalName = "Lavandula angustifolia",
            inciName = null,
            synonyms = null,
            originInfo = null,
            plantPart = null,
            extractionMethod = null,
            aromaCharacter = null,
            supplierName = null,
            brandName = null,
            ingredientNotes = null
        )
        assertTrue(result is DomainResult.Failure)
        assertEquals(ErrorCode.FIELD_REQUIRED, (result as DomainResult.Failure).code)
    }

    @Test
    fun safetyReference_rejectsIffPublisherAndBlankRequiredFields() {
        val missingPublisher = EssentialOilValidator.validateSafetyReferenceFields(
            sourceType = EssentialOilSourceType.SUPPLIER_SDS,
            publisherName = "  ",
            documentTitle = "SDS Lavender",
            documentVersion = null,
            publishedAtEpochMillis = null,
            reviewedAtEpochMillis = null,
            referenceLocator = null,
            sourceUrl = null,
            reviewStatus = SafetyReviewStatus.UNREVIEWED,
            reviewNotes = null
        )
        assertTrue(missingPublisher is DomainResult.Failure)
        assertEquals(ErrorCode.FIELD_REQUIRED, (missingPublisher as DomainResult.Failure).code)

        listOf(
            "IFF",
            "iff compendium",
            "International Flavors & Fragrances, Inc."
        ).forEach { badPublisher ->
            val rejected = EssentialOilValidator.validateSafetyReferenceFields(
                sourceType = EssentialOilSourceType.OFFICIAL_STANDARD,
                publisherName = badPublisher,
                documentTitle = "14th Edition Fragrance Ingredients",
                documentVersion = "14",
                publishedAtEpochMillis = null,
                reviewedAtEpochMillis = null,
                referenceLocator = "p.12",
                sourceUrl = null,
                reviewStatus = SafetyReviewStatus.UNREVIEWED,
                reviewNotes = null
            )
            assertTrue("Expected IFF publisher '$badPublisher' to be rejected", rejected is DomainResult.Failure)
            assertEquals(ErrorCode.VALIDATION_ERROR, (rejected as DomainResult.Failure).code)
        }
    }

    @Test
    fun safetyReference_computesCompletenessWarningsAndNeverLabelsReviewedAsCertifiedSafe() {
        val refs = listOf(
            EssentialOilSafetyReferenceRecord(
                id = "r1",
                tenantId = com.sumberbarokah.posparfumrefill.domain.model.TenantId("t1"),
                ingredientId = "i1",
                sourceType = EssentialOilSourceType.SUPPLIER_SDS,
                publisherName = "PT Supplier Utama",
                documentTitle = "SDS Lavender Oil",
                documentVersion = null,
                publishedAtEpochMillis = null,
                reviewedAtEpochMillis = 1_800_000_000_000L,
                referenceLocator = null,
                sourceUrl = null,
                reviewStatus = SafetyReviewStatus.REVIEWED,
                reviewNotes = "Ditinjau manual oleh OWNER",
                createdBy = "owner-1",
                createdAtEpochMillis = 1_800_000_000_000L,
                updatedAtEpochMillis = 1_800_000_000_000L,
                completenessWarnings = listOf("Versi/tanggal dokumen belum diisi.")
            )
        )
        val assessment = EssentialOilValidator.summarizeIngredientSafety("Lavender", refs)
        assertEquals(IngredientSafetySummaryStatus.OWNER_REVIEWED_NOT_CERTIFIED, assessment.summaryStatus)
        assertTrue(assessment.hasWarning)
        assertFalse(assessment.summaryStatus.displayLabel.contains("Sertifikasi Aman", ignoreCase = true))

        val (hasWarn, notice) = EssentialOilValidator.synthesizeFormulaSafetyNotice(listOf(assessment))
        assertTrue(hasWarn)
        assertTrue(notice.contains(EssentialOilConstants.UNVERIFIED_NOTICE_PREFIX))

        val completeRef = refs.first().copy(
            documentVersion = "v1.0",
            publishedAtEpochMillis = 1_790_000_000_000L,
            referenceLocator = "Section 2",
            completenessWarnings = emptyList()
        )
        val completeAssessment = EssentialOilValidator.summarizeIngredientSafety("Lavender", listOf(completeRef))
        assertEquals(IngredientSafetySummaryStatus.OWNER_REVIEWED_NOT_CERTIFIED, completeAssessment.summaryStatus)
        assertFalse(completeAssessment.hasWarning)
        val (completeHasWarn, completeNotice) = EssentialOilValidator.synthesizeFormulaSafetyNotice(listOf(completeAssessment))
        assertFalse(completeHasWarn)
        assertTrue(completeNotice.contains(EssentialOilConstants.REVIEWED_NON_CERTIFICATION_LABEL))
        assertFalse(completeNotice.contains("Sertifikasi Aman", ignoreCase = true))
    }

    @Test
    fun safetyAssessment_prioritizesConflictOverUnreviewedAndIncomplete() {
        val t1 = com.sumberbarokah.posparfumrefill.domain.model.TenantId("t1")
        val noRef = EssentialOilValidator.summarizeIngredientSafety("Tea Tree", emptyList())
        assertEquals(IngredientSafetySummaryStatus.NO_REFERENCE, noRef.summaryStatus)
        assertTrue(noRef.hasWarning)

        val conflictRef = EssentialOilSafetyReferenceRecord(
            id = "rc", tenantId = t1, ingredientId = "i1",
            sourceType = EssentialOilSourceType.SUPPLIER_TECHNICAL,
            publisherName = "Supplier A", documentTitle = "TDS A",
            documentVersion = "2.0", publishedAtEpochMillis = null, reviewedAtEpochMillis = null,
            referenceLocator = "Sec 3", sourceUrl = null,
            reviewStatus = SafetyReviewStatus.CONFLICT, reviewNotes = "Berbeda dengan SDS B",
            createdBy = "u1", createdAtEpochMillis = 1L, updatedAtEpochMillis = 1L
        )
        val reviewedRef = conflictRef.copy(id = "rr", reviewStatus = SafetyReviewStatus.REVIEWED)
        val conflictAssessment = EssentialOilValidator.summarizeIngredientSafety("Tea Tree", listOf(reviewedRef, conflictRef))
        assertEquals(IngredientSafetySummaryStatus.CONFLICT, conflictAssessment.summaryStatus)
        assertTrue(conflictAssessment.hasWarning)
    }

    @Test
    fun blendingComposition_validatesMinCountDuplicatesTotalAndLargestRemainder() {
        // Less than 2 rejected
        assertTrue(
            EssentialOilValidator.validateAndAllocateComposition(
                formulaType = EssentialOilFormulaType.BLENDING,
                targetTotalMl = 10,
                components = listOf(EssentialOilFormulaComponentInput("a", 100))
            ) is DomainResult.Failure
        )
        // Duplicate rejected
        assertTrue(
            EssentialOilValidator.validateAndAllocateComposition(
                formulaType = EssentialOilFormulaType.BLENDING,
                targetTotalMl = 10,
                components = listOf(
                    EssentialOilFormulaComponentInput("a", 50),
                    EssentialOilFormulaComponentInput("a", 50)
                )
            ) is DomainResult.Failure
        )
        // 99% and 101% rejected
        assertTrue(
            EssentialOilValidator.validateAndAllocateComposition(
                formulaType = EssentialOilFormulaType.BLENDING,
                targetTotalMl = 10,
                components = listOf(
                    EssentialOilFormulaComponentInput("a", 50),
                    EssentialOilFormulaComponentInput("b", 49)
                )
            ) is DomainResult.Failure
        )
        assertTrue(
            EssentialOilValidator.validateAndAllocateComposition(
                formulaType = EssentialOilFormulaType.BLENDING,
                targetTotalMl = 10,
                components = listOf(
                    EssentialOilFormulaComponentInput("a", 60),
                    EssentialOilFormulaComponentInput("b", 41)
                )
            ) is DomainResult.Failure
        )
        // Null target allowed
        val noTarget = EssentialOilValidator.validateAndAllocateComposition(
            formulaType = EssentialOilFormulaType.BLENDING,
            targetTotalMl = null,
            components = listOf(
                EssentialOilFormulaComponentInput("a", 70),
                EssentialOilFormulaComponentInput("b", 30)
            )
        ) as DomainResult.Success
        assertTrue(noTarget.data.all { it.calculatedVolumeMl == null })

        // Largest Remainder: 33/33/34 of 10 ml => exact 3.3 / 3.3 / 3.4 => floors 3/3/3, rem 30/30/40 => +1 to c => 3, 3, 4 (sum 10)
        val lr = EssentialOilValidator.validateAndAllocateComposition(
            formulaType = EssentialOilFormulaType.BLENDING,
            targetTotalMl = 10,
            components = listOf(
                EssentialOilFormulaComponentInput("a", 33),
                EssentialOilFormulaComponentInput("b", 33),
                EssentialOilFormulaComponentInput("c", 34)
            )
        ) as DomainResult.Success
        assertEquals(listOf(3, 3, 4), lr.data.map { it.calculatedVolumeMl })
        assertEquals(10, lr.data.sumOf { it.calculatedVolumeMl ?: 0 })

        // Tie-break on remainder: 34/33/33 of 7 ml => 238/231/231 /100 => floors 2/2/2 (sum 6), rem 38/31/31 => +1 to first => 3, 2, 2
        val tieBreak = EssentialOilValidator.validateAndAllocateComposition(
            formulaType = EssentialOilFormulaType.BLENDING,
            targetTotalMl = 7,
            components = listOf(
                EssentialOilFormulaComponentInput("a", 34),
                EssentialOilFormulaComponentInput("b", 33),
                EssentialOilFormulaComponentInput("c", 33)
            )
        ) as DomainResult.Success
        assertEquals(listOf(3, 2, 2), tieBreak.data.map { it.calculatedVolumeMl })
        assertEquals(7, tieBreak.data.sumOf { it.calculatedVolumeMl ?: 0 })
    }

    @Test
    fun parseOptionalTargetTotalMl_acceptsBlankOrPositiveIntAndRejectsZeroNegativeDecimal() {
        assertNull((EssentialOilValidator.parseOptionalTargetTotalMl("") as DomainResult.Success).data)
        assertNull((EssentialOilValidator.parseOptionalTargetTotalMl("   ") as DomainResult.Success).data)
        assertEquals(30, (EssentialOilValidator.parseOptionalTargetTotalMl("30") as DomainResult.Success).data)
        assertTrue(EssentialOilValidator.parseOptionalTargetTotalMl("0") is DomainResult.Failure)
        assertTrue(EssentialOilValidator.parseOptionalTargetTotalMl("-10") is DomainResult.Failure)
        assertTrue(EssentialOilValidator.parseOptionalTargetTotalMl("12.5") is DomainResult.Failure)
        assertTrue(EssentialOilValidator.parseOptionalTargetTotalMl("abc") is DomainResult.Failure)
    }

    @Test
    fun layeringComposition_acceptsSingleOrOrderedIngredientsAndRejectsPercentagesOrTargetMl() {
        val validSingle = EssentialOilValidator.validateAndAllocateComposition(
            formulaType = EssentialOilFormulaType.LAYERING,
            targetTotalMl = null,
            components = listOf(EssentialOilFormulaComponentInput("a", percentage = null))
        ) as DomainResult.Success
        assertEquals(1, validSingle.data.size)
        assertNull(validSingle.data.first().percentage)
        assertNull(validSingle.data.first().calculatedVolumeMl)

        val rejectedPct = EssentialOilValidator.validateAndAllocateComposition(
            formulaType = EssentialOilFormulaType.LAYERING,
            targetTotalMl = null,
            components = listOf(EssentialOilFormulaComponentInput("a", percentage = 100))
        )
        assertTrue(rejectedPct is DomainResult.Failure)

        val rejectedTarget = EssentialOilValidator.validateAndAllocateComposition(
            formulaType = EssentialOilFormulaType.LAYERING,
            targetTotalMl = 15,
            components = listOf(EssentialOilFormulaComponentInput("a", percentage = null))
        )
        assertTrue(rejectedTarget is DomainResult.Failure)
    }

    @Test
    fun aiContextBoundary_isOfflineDisabledAndExcludesPosOrPiiFields() {
        val t1 = com.sumberbarokah.posparfumrefill.domain.model.TenantId("t1")
        val ing = EssentialOilIngredientDetail(
            ingredient = EssentialOilIngredientSummary(
                id = "ing-1",
                tenantId = t1,
                commonName = "Lavender",
                botanicalName = "Lavandula angustifolia",
                inciName = null,
                synonyms = null,
                originInfo = null,
                plantPart = "Flower",
                extractionMethod = "Steam Distillation",
                aromaCharacter = "Floral herbaceous",
                supplierName = "Supplier Rahasia",
                brandName = null,
                ingredientNotes = null,
                status = EssentialOilRecordStatus.ACTIVE,
                safetyAssessment = EssentialOilValidator.summarizeIngredientSafety("Lavender", emptyList()),
                createdBy = "owner-1",
                updatedBy = "owner-1",
                createdAtEpochMillis = 1L,
                updatedAtEpochMillis = 1L
            ),
            references = emptyList()
        )
        val boundaryResult = EssentialOilValidator.buildAiContextBoundary(
            requestId = "req-1",
            exposureContext = ExposureContext.DIFFUSION,
            intendedPurpose = "Uji aroma ruangan",
            selectedDetails = listOf(ing)
        )
        assertTrue(boundaryResult is DomainResult.Success)
        val boundary = (boundaryResult as DomainResult.Success).data
        assertFalse(boundary.cloudGatewayReady)
        assertEquals(1, boundary.selectedIngredients.size)
        assertEquals(IngredientSafetySummaryStatus.NO_REFERENCE, boundary.selectedIngredients.first().safetySummaryStatus)
        assertTrue(boundary.safetyWarnings.any { it.contains("Tanpa Referensi", ignoreCase = true) || it.contains("belum memiliki referensi", ignoreCase = true) })
        assertTrue(boundary.optionalFragranceKnowledgeContexts.isEmpty())
    }
}
