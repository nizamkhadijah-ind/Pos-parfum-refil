package com.sumberbarokah.posparfumrefill.domain.knowledge

import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaCandidate
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendSourceType
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FragranceKnowledgeDomainBoundaryTest {

    @Test
    fun rightsStatus_onlyLicensedForDistributionAllowsDescriptiveText() {
        assertTrue(KnowledgeRightsStatus.LICENSED_FOR_DISTRIBUTION.allowsDescriptiveText)
        assertFalse(KnowledgeRightsStatus.PUBLIC_FACTS_ONLY.allowsDescriptiveText)
        assertFalse(KnowledgeRightsStatus.METADATA_ONLY.allowsDescriptiveText)
        assertFalse(KnowledgeRightsStatus.PENDING_REVIEW.allowsDescriptiveText)
        assertFalse(KnowledgeRightsStatus.NOT_ALLOWED.allowsDescriptiveText)

        assertTrue(KnowledgeRightsStatus.LICENSED_FOR_DISTRIBUTION.isDistributableInAsset)
        assertTrue(KnowledgeRightsStatus.PUBLIC_FACTS_ONLY.isDistributableInAsset)
        assertTrue(KnowledgeRightsStatus.METADATA_ONLY.isDistributableInAsset)
        assertFalse(KnowledgeRightsStatus.PENDING_REVIEW.isDistributableInAsset)
        assertFalse(KnowledgeRightsStatus.NOT_ALLOWED.isDistributableInAsset)
    }

    @Test
    fun domainBoundary_stripsDescriptiveTextForPublicFactsOnlyAndPreservesForLicensed() {
        val publicRecord = FragranceKnowledgeItemRecord(
            id = "rec-pub",
            ingredientName = "Linalool",
            synonyms = listOf("Licareol"),
            olfactiveDescription = "Should be masked",
            odorFamily = "Floral",
            perfumeryUsage = "Should be masked",
            noteImpact = "Top",
            chemicalIdentity = "CAS 78-70-6",
            recordVersion = 1,
            provenance = KnowledgeProvenance(
                sourceId = "src-pub",
                publisher = "IFF",
                documentTitle = "Fragrance Ingredients Perfumer’s Compendium",
                edition = "14th Edition",
                sourceVersion = "14",
                sourceLocator = "Sec I",
                itemLocator = "p. 101",
                datasetVersion = "iff-14th-1.0",
                reviewedAtEpochMillis = 1800000000000L,
                rightsStatus = KnowledgeRightsStatus.PUBLIC_FACTS_ONLY,
                verificationStatus = KnowledgeVerificationStatus.VERIFIED
            )
        )
        val publicCtx = FragranceKnowledgeDomainBoundary.toContextItem(publicRecord)!!
        assertNull(publicCtx.olfactiveDescription)
        assertNull(publicCtx.perfumeryUsage)
        assertNull(publicCtx.noteImpact)
        assertEquals("Floral", publicCtx.odorFamily)
        assertEquals("CAS 78-70-6", publicCtx.chemicalIdentity)

        val licensedRecord = publicRecord.copy(
            id = "rec-lic",
            provenance = publicRecord.provenance.copy(rightsStatus = KnowledgeRightsStatus.LICENSED_FOR_DISTRIBUTION)
        )
        val licensedCtx = FragranceKnowledgeDomainBoundary.toContextItem(licensedRecord)!!
        assertEquals("Should be masked", licensedCtx.olfactiveDescription)
        assertEquals("Should be masked", licensedCtx.perfumeryUsage)
        assertEquals("Top", licensedCtx.noteImpact)

        val notAllowedCtx = FragranceKnowledgeDomainBoundary.toContextItem(
            publicRecord.copy(provenance = publicRecord.provenance.copy(rightsStatus = KnowledgeRightsStatus.NOT_ALLOWED))
        )
        assertNull(notAllowedCtx)

        val pendingCtx = FragranceKnowledgeDomainBoundary.toContextItem(
            publicRecord.copy(provenance = publicRecord.provenance.copy(rightsStatus = KnowledgeRightsStatus.PENDING_REVIEW))
        )
        assertNull(pendingCtx)
    }

    @Test
    fun t21BoundaryPreservesMissingProductNotesWhenAttachingIffContext() = runBlocking {
        val fakeRepo = object : FragranceKnowledgeRepository {
            override suspend fun getAvailabilityStatus(): KnowledgeEngineStatus =
                KnowledgeEngineStatus(KnowledgeAvailabilityStatus.READY, "iff-14th-test-1.0", 1)

            override suspend fun searchIngredients(
                query: String,
                odorFamily: String?,
                includeUnreviewed: Boolean,
                limit: Int,
                offset: Int
            ): DomainResult<FragranceKnowledgePage> = error("unused")

            override suspend fun getByOdorFamily(
                odorFamily: String,
                includeUnreviewed: Boolean,
                limit: Int,
                offset: Int
            ): DomainResult<FragranceKnowledgePage> = error("unused")

            override suspend fun getIngredientDetail(id: String): DomainResult<FragranceKnowledgeItemRecord?> =
                error("unused")

            override suspend fun listOdorFamilies(limit: Int): DomainResult<List<String>> =
                DomainResult.Success(emptyList())

            override suspend fun retrieveContextForTerms(
                terms: List<String>,
                maxPerTerm: Int,
                maxTotal: Int
            ): DomainResult<FragranceKnowledgeContextRetrievalResult> {
                return DomainResult.Success(
                    FragranceKnowledgeContextRetrievalResult(
                        contexts = listOf(
                            FragranceKnowledgeContextItem(
                                itemId = "item-1",
                                sourceId = "src-1",
                                publisher = "IFF",
                                documentTitle = "Fragrance Ingredients Perfumer’s Compendium",
                                edition = "14th Edition",
                                datasetVersion = "iff-14th-1.0",
                                locator = "p. 42",
                                verificationStatus = KnowledgeVerificationStatus.VERIFIED,
                                rightsStatus = KnowledgeRightsStatus.PUBLIC_FACTS_ONLY,
                                ingredientName = "Linalool",
                                odorFamily = "Floral",
                                olfactiveDescription = "Fresh floral",
                                perfumeryUsage = "Usage prose",
                                noteImpact = "Top",
                                chemicalIdentity = "CAS 78-70-6"
                            )
                        ),
                        availability = KnowledgeAvailabilityStatus.READY,
                        datasetVersion = "iff-14th-1.0"
                    )
                )
            }

            override fun close() = Unit
        }

        val productWithMissingBaseAndMiddle = BlendAromaCandidate(
            sourceType = BlendSourceType.LOCAL_PRODUCT,
            productId = "p-1",
            centralCatalogItemId = null,
            aromaName = "Bergamot Pure",
            brand = "Rumah Parfum",
            gender = "UNISEX",
            fragranceFamily = "Citrus",
            topNotes = "Linalool",
            middleNotes = null,
            baseNotes = null,
            overallNotes = null
        )

        val useCase = RetrieveT21RawMaterialContextUseCase(fakeRepo)
        val result = useCase(productWithMissingBaseAndMiddle) as DomainResult.Success
        val attachment = result.data

        assertTrue(attachment.isProductNotesUntouched)
        assertEquals("Linalool", attachment.product.topNotes)
        assertNull(attachment.product.middleNotes)
        assertNull(attachment.product.baseNotes)
        assertNull(attachment.product.overallNotes)
        assertEquals(1, attachment.rawMaterialContexts.size)
        assertNull(attachment.rawMaterialContexts.single().olfactiveDescription)
        assertNull(attachment.rawMaterialContexts.single().perfumeryUsage)
        assertNull(attachment.rawMaterialContexts.single().noteImpact)
        assertTrue(attachment.rawMaterialContexts.single().notFinishedPerfumeNote)
        assertTrue(attachment.rawMaterialContexts.single().notSafetySource)
    }

    @Test
    fun t21BoundaryRejectsNonIffAndUnreviewedAndNonDistributableContexts() {
        val product = BlendAromaCandidate(
            sourceType = BlendSourceType.LOCAL_PRODUCT,
            productId = "p-1",
            centralCatalogItemId = null,
            aromaName = "Test",
            brand = null,
            gender = null,
            fragranceFamily = "Woody",
            topNotes = null,
            middleNotes = null,
            baseNotes = null,
            overallNotes = null
        )

        val badContexts = listOf(
            FragranceKnowledgeContextItem(
                itemId = "bad-pub",
                sourceId = "s-2",
                publisher = "OtherCompendium",
                documentTitle = "Other",
                edition = "14th Edition",
                datasetVersion = "v1",
                locator = "p.1",
                verificationStatus = KnowledgeVerificationStatus.VERIFIED,
                rightsStatus = KnowledgeRightsStatus.PUBLIC_FACTS_ONLY,
                ingredientName = "Cedrol",
                odorFamily = "Woody",
                olfactiveDescription = null,
                perfumeryUsage = null,
                noteImpact = null,
                chemicalIdentity = null
            ),
            FragranceKnowledgeContextItem(
                itemId = "bad-rights",
                sourceId = "s-1",
                publisher = "IFF",
                documentTitle = "Compendium",
                edition = "14th Edition",
                datasetVersion = "v1",
                locator = "p.2",
                verificationStatus = KnowledgeVerificationStatus.VERIFIED,
                rightsStatus = KnowledgeRightsStatus.NOT_ALLOWED,
                ingredientName = "Amber",
                odorFamily = "Amber",
                olfactiveDescription = null,
                perfumeryUsage = null,
                noteImpact = null,
                chemicalIdentity = null
            ),
            FragranceKnowledgeContextItem(
                itemId = "pending-rights",
                sourceId = "s-1",
                publisher = "IFF",
                documentTitle = "Compendium",
                edition = "14th Edition",
                datasetVersion = "v1",
                locator = "p.2b",
                verificationStatus = KnowledgeVerificationStatus.VERIFIED,
                rightsStatus = KnowledgeRightsStatus.PENDING_REVIEW,
                ingredientName = "Labdanum",
                odorFamily = "Amber",
                olfactiveDescription = null,
                perfumeryUsage = null,
                noteImpact = null,
                chemicalIdentity = null
            ),
            FragranceKnowledgeContextItem(
                itemId = "unreviewed",
                sourceId = "s-1",
                publisher = "IFF",
                documentTitle = "Compendium",
                edition = "14th Edition",
                datasetVersion = "v1",
                locator = "p.3",
                verificationStatus = KnowledgeVerificationStatus.UNREVIEWED,
                rightsStatus = KnowledgeRightsStatus.PUBLIC_FACTS_ONLY,
                ingredientName = "Musk",
                odorFamily = "Musk",
                olfactiveDescription = null,
                perfumeryUsage = null,
                noteImpact = null,
                chemicalIdentity = null
            )
        )

        val attached = FragranceKnowledgeDomainBoundary.attachToProductWithoutMutatingNotes(
            product = product,
            retrieval = FragranceKnowledgeContextRetrievalResult(
                contexts = badContexts,
                availability = KnowledgeAvailabilityStatus.READY
            )
        )
        assertTrue(attached.rawMaterialContexts.isEmpty())
    }

    @Test
    fun t22BoundaryRejectsIffAsEssentialOilSafetySource() {
        for (purpose in listOf("safety_reference", "safe_dose", "dermal_limit", "inhalation_limit", "ifra", "sds")) {
            val res = FragranceKnowledgeDomainBoundary.validateNotUsedAsEssentialOilSafetyReference(
                requestedPurpose = purpose,
                sourcePublisher = "IFF"
            )
            assertTrue("Purpose $purpose must be blocked for IFF", res is DomainResult.Failure)
            assertEquals(ErrorCode.VALIDATION_ERROR, (res as DomainResult.Failure).code)
        }
    }
}
