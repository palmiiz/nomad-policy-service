package com.nomadpolicy.api.models

import com.nomadpolicy.domain.policy.PolicyState
import com.nomadpolicy.domain.policy.PolicyStatus
import kotlinx.serialization.Serializable

@Serializable
data class CreatePolicyRequest(
    val memberId: String,
    val plan: String,
    val coverageStartDate: String,
    val coverageEndDate: String,
    val monthlyPremiumCents: Long,
    val currency: String = "USD"
)

@Serializable
data class SuspendPolicyRequest(val reason: String)

@Serializable
data class CancelPolicyRequest(val reason: String)

@Serializable
data class PolicyResponse(
    val id: String,
    val memberId: String,
    val plan: String,
    val coverageStartDate: String,
    val coverageEndDate: String,
    val monthlyPremiumCents: Long,
    val currency: String,
    val status: String
)

@Serializable
data class PolicyCreatedResponse(val id: String)

@Serializable
data class EventHistoryEntry(val eventType: String, val payload: String)

fun PolicyState.toResponse() = PolicyResponse(
    id = id,
    memberId = memberId,
    plan = plan,
    coverageStartDate = coverageStartDate,
    coverageEndDate = coverageEndDate,
    monthlyPremiumCents = monthlyPremiumCents,
    currency = currency,
    status = status.name
)
