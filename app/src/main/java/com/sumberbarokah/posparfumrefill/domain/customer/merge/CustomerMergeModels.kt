package com.sumberbarokah.posparfumrefill.domain.customer.merge

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

object CustomerMergeConstants {
    const val PERMISSION_MERGE_CUSTOMERS = "MERGE_CUSTOMERS"
    const val MAX_REASON_LENGTH = 200
    const val AUDIT_OBJECT_CUSTOMER_MERGE = "customer_profile"
    const val AUDIT_ACTION_CUSTOMER_MERGED = "CUSTOMER_MERGED"
    const val AUDIT_ACTION_LOYALTY_POINTS_TRANSFERRED = "LOYALTY_POINTS_MERGE_TRANSFER"
    const val AUDIT_ACTION_LOYALTY_REWARD_TRANSFERRED = "LOYALTY_REWARD_MERGE_TRANSFER"
}

data class CustomerMergePreview(
    val sourceCustomerId: String,
    val sourceMemberNumber: String,
    val sourceName: String,
    val sourceHasPhone: Boolean,
    val targetCustomerId: String,
    val targetMemberNumber: String,
    val targetName: String,
    val targetHasPhone: Boolean,
    val transactionsToReassign: Int,
    val preferencesToMove: Int,
    val segmentsToMove: Int,
    val sourcePointsBalance: Long,
    val sourceBisiRewardBalance: Long,
    val sourceHistoricalVisitsCount: Int,
    val canAdoptSourcePhone: Boolean
)

data class MergeCustomersInput(
    val targetCustomerId: String,
    val sourceCustomerId: String,
    val reason: String,
    val adoptSourcePhoneIfTargetEmpty: Boolean = false
)

data class MergeCustomersResult(
    val targetCustomerId: String,
    val targetMemberNumber: String,
    val sourceCustomerId: String,
    val sourceMemberNumber: String,
    val transactionsReassigned: Int,
    val preferencesMoved: Int,
    val segmentsMoved: Int,
    val segmentsSkippedDuplicate: Int,
    val pointsTransferred: Long,
    val bisiRewardsTransferred: Long,
    val historicalVisitsRetainedOnSource: Int,
    val adoptedSourcePhone: Boolean
)

interface CustomerMergeRepository {
    suspend fun previewMerge(
        session: SessionContext,
        targetCustomerId: String,
        sourceCustomerId: String
    ): DomainResult<CustomerMergePreview>

    suspend fun mergeCustomers(
        session: SessionContext,
        input: MergeCustomersInput
    ): DomainResult<MergeCustomersResult>

    suspend fun getMergedIntoInfo(
        session: SessionContext,
        customerId: String
    ): DomainResult<Pair<String, String>?>
}
