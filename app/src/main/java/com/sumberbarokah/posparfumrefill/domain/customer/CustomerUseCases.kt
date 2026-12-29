package com.sumberbarokah.posparfumrefill.domain.customer

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.flow.Flow

interface CustomerRepository {
    suspend fun searchCustomers(
        session: SessionContext,
        query: String = "",
        statusFilter: CustomerStatusFilter = CustomerStatusFilter.ALL,
        limit: Int = 200
    ): DomainResult<List<CustomerProfileRecord>>

    fun observeCustomers(
        session: SessionContext,
        query: String = "",
        statusFilter: CustomerStatusFilter = CustomerStatusFilter.ALL,
        limit: Int = 200
    ): Flow<DomainResult<List<CustomerProfileRecord>>>

    suspend fun getCustomerDetail(
        session: SessionContext,
        customerId: String
    ): DomainResult<CustomerDetailRecord>

    fun observeCustomerDetail(
        session: SessionContext,
        customerId: String
    ): Flow<DomainResult<CustomerDetailRecord>>

    suspend fun createCustomer(
        session: SessionContext,
        input: CreateCustomerInput
    ): DomainResult<CustomerProfileRecord>

    suspend fun updateCustomer(
        session: SessionContext,
        input: UpdateCustomerInput
    ): DomainResult<CustomerProfileRecord>

    suspend fun setCustomerActive(
        session: SessionContext,
        input: SetCustomerActiveInput
    ): DomainResult<CustomerProfileRecord>

    suspend fun listUnlinkedTransactions(
        session: SessionContext,
        query: String = "",
        limit: Int = 100
    ): DomainResult<List<CustomerTransactionSummary>>

    suspend fun linkAnonymousTransaction(
        session: SessionContext,
        input: LinkAnonymousTransactionInput
    ): DomainResult<LinkAnonymousTransactionResult>
}

class SearchCustomersUseCase(private val repository: CustomerRepository) {
    suspend fun execute(
        session: SessionContext,
        query: String = "",
        statusFilter: CustomerStatusFilter = CustomerStatusFilter.ALL,
        limit: Int = 200
    ): DomainResult<List<CustomerProfileRecord>> =
        repository.searchCustomers(session, query, statusFilter, limit)
}

class ObserveCustomersUseCase(private val repository: CustomerRepository) {
    fun execute(
        session: SessionContext,
        query: String = "",
        statusFilter: CustomerStatusFilter = CustomerStatusFilter.ALL,
        limit: Int = 200
    ): Flow<DomainResult<List<CustomerProfileRecord>>> =
        repository.observeCustomers(session, query, statusFilter, limit)
}

class GetCustomerDetailUseCase(private val repository: CustomerRepository) {
    suspend fun execute(
        session: SessionContext,
        customerId: String
    ): DomainResult<CustomerDetailRecord> =
        repository.getCustomerDetail(session, customerId)
}

class ObserveCustomerDetailUseCase(private val repository: CustomerRepository) {
    fun execute(
        session: SessionContext,
        customerId: String
    ): Flow<DomainResult<CustomerDetailRecord>> =
        repository.observeCustomerDetail(session, customerId)
}

class CreateCustomerUseCase(private val repository: CustomerRepository) {
    suspend fun execute(
        session: SessionContext,
        input: CreateCustomerInput
    ): DomainResult<CustomerProfileRecord> =
        repository.createCustomer(session, input)
}

class UpdateCustomerUseCase(private val repository: CustomerRepository) {
    suspend fun execute(
        session: SessionContext,
        input: UpdateCustomerInput
    ): DomainResult<CustomerProfileRecord> =
        repository.updateCustomer(session, input)
}

class SetCustomerActiveUseCase(private val repository: CustomerRepository) {
    suspend fun execute(
        session: SessionContext,
        input: SetCustomerActiveInput
    ): DomainResult<CustomerProfileRecord> =
        repository.setCustomerActive(session, input)
}

class ListUnlinkedTransactionsUseCase(private val repository: CustomerRepository) {
    suspend fun execute(
        session: SessionContext,
        query: String = "",
        limit: Int = 100
    ): DomainResult<List<CustomerTransactionSummary>> =
        repository.listUnlinkedTransactions(session, query, limit)
}

class LinkAnonymousTransactionUseCase(private val repository: CustomerRepository) {
    suspend fun execute(
        session: SessionContext,
        input: LinkAnonymousTransactionInput
    ): DomainResult<LinkAnonymousTransactionResult> =
        repository.linkAnonymousTransaction(session, input)
}
