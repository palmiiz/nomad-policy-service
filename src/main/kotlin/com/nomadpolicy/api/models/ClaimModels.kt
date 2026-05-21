package com.nomadpolicy.api.models

import com.nomadpolicy.domain.claim.ClaimState
import kotlinx.serialization.Serializable

@Serializable
data class SubmitClaimRequest(
    val amountCents: Long,
    val currency: String = "USD",
    val description: String
)

@Serializable
data class ApproveClaimRequest(
    val approvedAmountCents: Long,
    val notes: String = ""
)

@Serializable
data class RejectClaimRequest(val reason: String)

@Serializable
data class ClaimResponse(
    val id: String,
    val policyId: String,
    val amountCents: Long,
    val currency: String,
    val description: String,
    val status: String,
    val approvedAmountCents: Long? = null,
    val resolutionNotes: String? = null
)

@Serializable
data class ClaimSubmittedResponse(val id: String)

fun ClaimState.toResponse() = ClaimResponse(
    id = id,
    policyId = policyId,
    amountCents = amountCents,
    currency = currency,
    description = description,
    status = status.name,
    approvedAmountCents = approvedAmountCents,
    resolutionNotes = resolutionNotes
)
