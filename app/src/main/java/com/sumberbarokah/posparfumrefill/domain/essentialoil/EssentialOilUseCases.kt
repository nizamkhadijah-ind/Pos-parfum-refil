package com.sumberbarokah.posparfumrefill.domain.essentialoil

import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeContextItem
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

private fun SessionContext.requireEssentialOilOwner(): DomainResult<Unit> {
    val auth = requireAuthenticated()
    if (auth is DomainResult.Failure) return auth
    if (role != UserRole.OWNER) {
        return DomainResult.Failure(
            code = ErrorCode.OWNER_PERMISSION_REQUIRED,
            safeMessage = "Modul Essential Oil hanya dapat diakses oleh Pemilik Toko (OWNER).",
            retryable = false
        )
    }
    return DomainResult.Success(Unit)
}

class GetEssentialOilModuleStatusUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<EssentialOilModuleStatus> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        return repository.getModuleStatus(session)
    }
}

class SetEssentialOilModuleEnabledUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        enabled: Boolean
    ): DomainResult<EssentialOilModuleStatus> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        return repository.setModuleEnabled(session, enabled)
    }
}

class CreateEssentialOilIngredientUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: CreateEssentialOilIngredientInput
    ): DomainResult<EssentialOilIngredientDetail> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        val textCheck = EssentialOilValidator.validateIngredientFields(
            commonName = input.commonName,
            botanicalName = input.botanicalName,
            inciName = input.inciName,
            synonyms = input.synonyms,
            originInfo = input.originInfo,
            plantPart = input.plantPart,
            extractionMethod = input.extractionMethod,
            aromaCharacter = input.aromaCharacter,
            supplierName = input.supplierName,
            brandName = input.brandName,
            ingredientNotes = input.ingredientNotes
        )
        if (textCheck is DomainResult.Failure) return textCheck
        return repository.createIngredient(session, input)
    }
}

class UpdateEssentialOilIngredientUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: UpdateEssentialOilIngredientInput
    ): DomainResult<EssentialOilIngredientDetail> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        if (input.ingredientId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID bahan essential oil wajib diisi.",
                retryable = false
            )
        }
        val textCheck = EssentialOilValidator.validateIngredientFields(
            commonName = input.commonName,
            botanicalName = input.botanicalName,
            inciName = input.inciName,
            synonyms = input.synonyms,
            originInfo = input.originInfo,
            plantPart = input.plantPart,
            extractionMethod = input.extractionMethod,
            aromaCharacter = input.aromaCharacter,
            supplierName = input.supplierName,
            brandName = input.brandName,
            ingredientNotes = input.ingredientNotes
        )
        if (textCheck is DomainResult.Failure) return textCheck
        return repository.updateIngredient(session, input)
    }
}

class ListEssentialOilIngredientsUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        query: String = "",
        statusFilter: EssentialOilRecordStatus? = null,
        limit: Int = EssentialOilConstants.DEFAULT_SEARCH_LIMIT
    ): DomainResult<List<EssentialOilIngredientSummary>> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        return repository.listIngredients(session, query, statusFilter, limit)
    }
}

class GetEssentialOilIngredientDetailUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        ingredientId: String
    ): DomainResult<EssentialOilIngredientDetail> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        if (ingredientId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID bahan essential oil wajib diisi.",
                retryable = false
            )
        }
        return repository.getIngredientDetail(session, ingredientId)
    }
}

class AddEssentialOilSafetyReferenceUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: AddEssentialOilSafetyReferenceInput
    ): DomainResult<EssentialOilSafetyReferenceRecord> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        if (input.ingredientId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID bahan essential oil wajib diisi.",
                retryable = false
            )
        }
        val refCheck = EssentialOilValidator.validateSafetyReferenceFields(
            sourceType = input.sourceType,
            publisherName = input.publisherName,
            documentTitle = input.documentTitle,
            documentVersion = input.documentVersion,
            publishedAtEpochMillis = input.publishedAtEpochMillis,
            reviewedAtEpochMillis = input.reviewedAtEpochMillis,
            referenceLocator = input.referenceLocator,
            sourceUrl = input.sourceUrl,
            reviewStatus = input.reviewStatus,
            reviewNotes = input.reviewNotes
        )
        if (refCheck is DomainResult.Failure) return refCheck
        return repository.addSafetyReference(session, input)
    }
}

class UpdateEssentialOilSafetyReferenceUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: UpdateEssentialOilSafetyReferenceInput
    ): DomainResult<EssentialOilSafetyReferenceRecord> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        if (input.referenceId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID referensi keselamatan wajib diisi.",
                retryable = false
            )
        }
        val refCheck = EssentialOilValidator.validateSafetyReferenceFields(
            sourceType = input.sourceType,
            publisherName = input.publisherName,
            documentTitle = input.documentTitle,
            documentVersion = input.documentVersion,
            publishedAtEpochMillis = input.publishedAtEpochMillis,
            reviewedAtEpochMillis = input.reviewedAtEpochMillis,
            referenceLocator = input.referenceLocator,
            sourceUrl = input.sourceUrl,
            reviewStatus = input.reviewStatus,
            reviewNotes = input.reviewNotes
        )
        if (refCheck is DomainResult.Failure) return refCheck
        return repository.updateSafetyReference(session, input)
    }
}

class ListEssentialOilSafetyReferencesUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        ingredientId: String
    ): DomainResult<List<EssentialOilSafetyReferenceRecord>> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        if (ingredientId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID bahan essential oil wajib diisi.",
                retryable = false
            )
        }
        return repository.listSafetyReferences(session, ingredientId)
    }
}

class ValidateEssentialOilFormulaUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: EssentialOilFormulaDraftValidationInput
    ): DomainResult<EssentialOilFormulaDraftValidationResult> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        val moduleStatusData = when (val moduleStatus = repository.getModuleStatus(session)) {
            is DomainResult.Failure -> return moduleStatus
            is DomainResult.Success -> moduleStatus.data
        }
        if (!moduleStatusData.enabled) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Modul Essential Oil sedang nonaktif. Aktifkan terlebih dahulu untuk memvalidasi formula.",
                retryable = false
            )
        }
        val textCheck = EssentialOilValidator.validateFormulaTextFields(
            formulaName = input.formulaName,
            intendedPurpose = input.intendedPurpose,
            formulaNotes = input.formulaNotes,
            testNotes = input.testNotes
        )
        if (textCheck is DomainResult.Failure) return textCheck

        val validatedComponents = when (
            val compCheck = EssentialOilValidator.validateAndAllocateComposition(
                formulaType = input.formulaType,
                targetTotalMl = input.targetTotalMl,
                components = input.components
            )
        ) {
            is DomainResult.Failure -> return compCheck
            is DomainResult.Success -> compCheck.data
        }

        val listData = when (val listResult = repository.listIngredients(session, statusFilter = null)) {
            is DomainResult.Failure -> return listResult
            is DomainResult.Success -> listResult.data
        }
        val byId = listData.associateBy { it.id }

        val assessments = mutableListOf<EssentialOilIngredientSafetyAssessment>()
        for (c in validatedComponents) {
            val found = byId[c.ingredientId]
                ?: return DomainResult.Failure(
                    code = ErrorCode.ITEM_INACTIVE,
                    safeMessage = "Bahan essential oil '${c.ingredientId}' tidak ditemukan pada toko aktif.",
                    retryable = false
                )
            if (found.status != EssentialOilRecordStatus.ACTIVE) {
                return DomainResult.Failure(
                    code = ErrorCode.ITEM_INACTIVE,
                    safeMessage = "Bahan essential oil '${found.commonName}' sedang diarsipkan dan tidak dapat dipilih untuk formula baru.",
                    retryable = false
                )
            }
            assessments += found.safetyAssessment
        }
        val (_, notice) = EssentialOilValidator.synthesizeFormulaSafetyNotice(assessments)
        val warnings = (assessments.flatMap { it.warnings } + notice).distinct()

        return DomainResult.Success(
            EssentialOilFormulaDraftValidationResult(
                formulaType = input.formulaType,
                validatedComponents = validatedComponents,
                safetyWarnings = warnings
            )
        )
    }
}

class SaveEssentialOilFormulaUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: CreateEssentialOilFormulaInput
    ): DomainResult<EssentialOilFormulaDetail> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        if (input.idempotencyKey.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Idempotency key penyimpanan wajib tersedia.",
                retryable = false
            )
        }
        val textCheck = EssentialOilValidator.validateFormulaTextFields(
            formulaName = input.formulaName,
            intendedPurpose = input.intendedPurpose,
            formulaNotes = input.formulaNotes,
            testNotes = input.testNotes
        )
        if (textCheck is DomainResult.Failure) return textCheck

        val compCheck = EssentialOilValidator.validateAndAllocateComposition(
            formulaType = input.formulaType,
            targetTotalMl = input.targetTotalMl,
            components = input.components
        )
        if (compCheck is DomainResult.Failure) return compCheck

        return repository.saveFormula(session, input)
    }
}

class CreateEssentialOilFormulaVersionUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: CreateEssentialOilFormulaVersionInput
    ): DomainResult<EssentialOilFormulaDetail> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        if (input.formulaId.isBlank() || input.idempotencyKey.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID formula dan idempotency key versi wajib tersedia.",
                retryable = false
            )
        }
        val textCheck = EssentialOilValidator.validateFormulaTextFields(
            formulaName = input.formulaName,
            intendedPurpose = input.intendedPurpose,
            formulaNotes = input.formulaNotes,
            testNotes = input.testNotes
        )
        if (textCheck is DomainResult.Failure) return textCheck

        return repository.createFormulaVersion(session, input)
    }
}

class ListEssentialOilFormulasUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        query: String = "",
        statusFilter: EssentialOilRecordStatus? = null,
        limit: Int = EssentialOilConstants.DEFAULT_SEARCH_LIMIT
    ): DomainResult<List<EssentialOilFormulaSummary>> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        return repository.listFormulas(session, query, statusFilter, limit)
    }
}

class GetEssentialOilFormulaDetailUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        formulaId: String
    ): DomainResult<EssentialOilFormulaDetail> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        if (formulaId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID formula essential oil wajib diisi.",
                retryable = false
            )
        }
        return repository.getFormulaDetail(session, formulaId)
    }
}

class SetEssentialOilFormulaStatusUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: SetEssentialOilFormulaStatusInput
    ): DomainResult<EssentialOilFormulaSummary> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        if (input.formulaId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID formula essential oil wajib diisi.",
                retryable = false
            )
        }
        return repository.setFormulaStatus(session, input)
    }
}

class PrepareEssentialOilAiContextUseCase(
    private val repository: EssentialOilRepository
) {
    suspend fun execute(
        session: SessionContext,
        requestId: String,
        ingredientIds: List<String>,
        exposureContext: ExposureContext,
        intendedPurpose: String? = null,
        optionalFragranceKnowledgeContexts: List<FragranceKnowledgeContextItem> = emptyList()
    ): DomainResult<EssentialOilAiContextBoundary> {
        val guard = session.requireEssentialOilOwner()
        if (guard is DomainResult.Failure) return guard
        return repository.prepareAiContextBoundary(
            session = session,
            requestId = requestId,
            ingredientIds = ingredientIds,
            exposureContext = exposureContext,
            intendedPurpose = intendedPurpose,
            optionalFragranceKnowledgeContexts = optionalFragranceKnowledgeContexts
        )
    }
}
