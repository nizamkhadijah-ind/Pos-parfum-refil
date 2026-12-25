package com.sumberbarokah.posparfumrefill.presentation.t19

import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerExportResult
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerFileFormat
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportColumnMapping
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportExecutionResult
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportJobDetail
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportJobSummary
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportPreviewResult
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.ExecuteCustomerImportUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.ExportCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.GetCustomerImportJobDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.ListCustomerImportJobsUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.ParseCustomerImportFileUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.ParsedCustomerTable
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.PreviewCustomerImportUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.RetryFailedImportRowsUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.merge.CustomerMergePreview
import com.sumberbarokah.posparfumrefill.domain.customer.merge.GetCustomerMergedIntoUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.merge.MergeCustomersResult
import com.sumberbarokah.posparfumrefill.domain.customer.merge.MergeCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.merge.PreviewCustomerMergeUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.preference.AddCustomerPreferenceUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.preference.CustomerFragrancePreferenceRecord
import com.sumberbarokah.posparfumrefill.domain.customer.preference.CustomerProductOption
import com.sumberbarokah.posparfumrefill.domain.customer.preference.DeleteCustomerPreferenceUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.preference.FragrancePreferenceType
import com.sumberbarokah.posparfumrefill.domain.customer.preference.ListCustomerPreferenceProductOptionsUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.preference.ListCustomerPreferencesUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.AddCustomerToSegmentUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CreateCustomerSegmentUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CustomerSegmentRecord
import com.sumberbarokah.posparfumrefill.domain.customer.segment.ListCustomerAssignedSegmentsUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.ListCustomerSegmentsUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.RemoveCustomerFromSegmentUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.SetCustomerSegmentActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.segment.UpdateCustomerSegmentUseCase
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity

data class T19Dependencies(
    val listPreferencesUseCase: ListCustomerPreferencesUseCase,
    val listProductOptionsUseCase: ListCustomerPreferenceProductOptionsUseCase,
    val addPreferenceUseCase: AddCustomerPreferenceUseCase,
    val deletePreferenceUseCase: DeleteCustomerPreferenceUseCase,
    val listSegmentsUseCase: ListCustomerSegmentsUseCase,
    val listAssignedSegmentsUseCase: ListCustomerAssignedSegmentsUseCase,
    val createSegmentUseCase: CreateCustomerSegmentUseCase,
    val updateSegmentUseCase: UpdateCustomerSegmentUseCase,
    val setSegmentActiveUseCase: SetCustomerSegmentActiveUseCase,
    val addCustomerToSegmentUseCase: AddCustomerToSegmentUseCase,
    val removeCustomerFromSegmentUseCase: RemoveCustomerFromSegmentUseCase,
    val parseImportFileUseCase: ParseCustomerImportFileUseCase,
    val previewImportUseCase: PreviewCustomerImportUseCase,
    val executeImportUseCase: ExecuteCustomerImportUseCase,
    val retryFailedImportRowsUseCase: RetryFailedImportRowsUseCase,
    val listImportJobsUseCase: ListCustomerImportJobsUseCase,
    val getImportJobDetailUseCase: GetCustomerImportJobDetailUseCase,
    val exportCustomersUseCase: ExportCustomersUseCase,
    val previewMergeUseCase: PreviewCustomerMergeUseCase,
    val mergeCustomersUseCase: MergeCustomersUseCase,
    val getMergedIntoUseCase: GetCustomerMergedIntoUseCase
)

data class T19Banner(
    val message: String,
    val severity: MessageSeverity
)

enum class T19CrmTab(val label: String) {
    SEGMENTS("Segmen"),
    IMPORT("Impor"),
    EXPORT("Ekspor")
}

data class T19PreferenceDialogState(
    val customerId: String,
    val customerName: String,
    val selectedType: FragrancePreferenceType = FragrancePreferenceType.LIKES,
    val selectedProductId: String? = null,
    val preferenceText: String = "",
    val errorMessage: String? = null
)

data class T19SegmentFormState(
    val editingSegmentId: String? = null,
    val name: String = "",
    val description: String = "",
    val errorMessage: String? = null
) {
    val isEditMode: Boolean get() = editingSegmentId != null
}

data class T19ManageCustomerSegmentsState(
    val customerId: String,
    val customerName: String,
    val errorMessage: String? = null
)

data class T19MergeDialogState(
    val targetCustomer: CustomerProfileRecord,
    val candidates: List<CustomerProfileRecord> = emptyList(),
    val searchQuery: String = "",
    val selectedSourceCustomerId: String? = null,
    val preview: CustomerMergePreview? = null,
    val isLoadingPreview: Boolean = false,
    val reason: String = "",
    val adoptSourcePhoneIfTargetEmpty: Boolean = false,
    val errorMessage: String? = null,
    val lastResult: MergeCustomersResult? = null
)

data class T19ImportUiState(
    val parsedTable: ParsedCustomerTable? = null,
    val mapping: CustomerImportColumnMapping? = null,
    val preview: CustomerImportPreviewResult? = null,
    val isParsing: Boolean = false,
    val isLoadingPreview: Boolean = false,
    val isExecuting: Boolean = false,
    val lastExecution: CustomerImportExecutionResult? = null,
    val jobs: List<CustomerImportJobSummary> = emptyList(),
    val isLoadingJobs: Boolean = false,
    val selectedJobDetail: CustomerImportJobDetail? = null,
    val errorMessage: String? = null
)

data class T19ExportDialogState(
    val format: CustomerFileFormat = CustomerFileFormat.CSV,
    val activeOnly: Boolean = false,
    val requireConfirmStep: Boolean = false,
    val isExporting: Boolean = false,
    val errorMessage: String? = null
)

data class T19CrmUiState(
    val session: SessionContext,
    val selectedCustomerId: String? = null,
    val isLoadingCustomerCrm: Boolean = false,
    val isSubmitting: Boolean = false,
    val preferences: List<CustomerFragrancePreferenceRecord> = emptyList(),
    val productOptions: List<CustomerProductOption> = emptyList(),
    val assignedSegments: List<CustomerSegmentRecord> = emptyList(),
    val mergedIntoInfo: Pair<String, String>? = null,
    val segments: List<CustomerSegmentRecord> = emptyList(),
    val isLoadingSegments: Boolean = false,
    val showCrmHub: Boolean = false,
    val activeHubTab: T19CrmTab = T19CrmTab.SEGMENTS,
    val preferenceDialog: T19PreferenceDialogState? = null,
    val segmentFormDialog: T19SegmentFormState? = null,
    val manageSegmentsDialog: T19ManageCustomerSegmentsState? = null,
    val mergeDialog: T19MergeDialogState? = null,
    val importState: T19ImportUiState = T19ImportUiState(),
    val exportState: T19ExportDialogState = T19ExportDialogState(),
    val showExportConfirmDialog: Boolean = false,
    val pendingExportFile: CustomerExportResult? = null,
    val banner: T19Banner? = null
) {
    val isOwner: Boolean get() = session.role == UserRole.OWNER
    val hasOpenDialog: Boolean
        get() = showExportConfirmDialog ||
            preferenceDialog != null ||
            segmentFormDialog != null ||
            manageSegmentsDialog != null ||
            mergeDialog != null ||
            showCrmHub
}
