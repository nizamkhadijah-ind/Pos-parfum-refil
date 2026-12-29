package com.sumberbarokah.posparfumrefill.presentation.t16

import com.sumberbarokah.posparfumrefill.domain.customer.CreateCustomerUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerDetailRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerStatusFilter
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerTransactionSummary
import com.sumberbarokah.posparfumrefill.domain.customer.GetCustomerDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.LinkAnonymousTransactionUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.ListUnlinkedTransactionsUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.ObserveCustomerDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.ObserveCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.SearchCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.SetCustomerActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.UpdateCustomerUseCase
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity

data class T16Dependencies(
    val searchCustomersUseCase: SearchCustomersUseCase,
    val observeCustomersUseCase: ObserveCustomersUseCase,
    val getCustomerDetailUseCase: GetCustomerDetailUseCase,
    val observeCustomerDetailUseCase: ObserveCustomerDetailUseCase,
    val createCustomerUseCase: CreateCustomerUseCase,
    val updateCustomerUseCase: UpdateCustomerUseCase,
    val setCustomerActiveUseCase: SetCustomerActiveUseCase,
    val listUnlinkedTransactionsUseCase: ListUnlinkedTransactionsUseCase,
    val linkAnonymousTransactionUseCase: LinkAnonymousTransactionUseCase
)

data class T16Banner(
    val message: String,
    val severity: MessageSeverity
)

data class CustomerFormState(
    val editingCustomerId: String? = null,
    val readOnlyMemberNumber: String? = null,
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val whatsappMarketingConsent: Boolean = false,
    val nameError: String? = null,
    val phoneError: String? = null,
    val submitError: String? = null
) {
    val isEditMode: Boolean get() = editingCustomerId != null
}

data class CustomerStatusConfirmState(
    val customer: CustomerProfileRecord,
    val targetActive: Boolean,
    val reason: String = ""
)

data class LinkAnonymousDialogState(
    val targetCustomer: CustomerProfileRecord,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val unlinkedTransactions: List<CustomerTransactionSummary> = emptyList(),
    val selectedTransactionId: String? = null,
    val reason: String = "",
    val errorMessage: String? = null
)

data class T16CustomerUiState(
    val session: SessionContext,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val searchQuery: String = "",
    val statusFilter: CustomerStatusFilter = CustomerStatusFilter.ALL,
    val customers: List<CustomerProfileRecord> = emptyList(),
    val selectedDetail: CustomerDetailRecord? = null,
    val isLoadingDetail: Boolean = false,
    val formDialog: CustomerFormState? = null,
    val statusConfirmDialog: CustomerStatusConfirmState? = null,
    val linkAnonymousDialog: LinkAnonymousDialogState? = null,
    val banner: T16Banner? = null
) {
    val isOwner: Boolean get() = session.role == UserRole.OWNER
    val hasOpenDialog: Boolean
        get() = formDialog != null || statusConfirmDialog != null || linkAnonymousDialog != null
}
