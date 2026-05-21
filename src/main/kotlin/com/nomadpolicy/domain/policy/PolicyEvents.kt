package com.nomadpolicy.domain.policy

import com.nomadpolicy.eventstore.DomainEvent
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

sealed class PolicyEvent : DomainEvent {
    abstract val policyId: String
}

@Serializable
data class PolicyCreated(
    override val policyId: String,
    val memberId: String,
    val plan: String,
    val coverageStartDate: String,
    val coverageEndDate: String,
    val monthlyPremiumCents: Long,
    val currency: String,
    override val occurredAt: Instant = Clock.System.now()
) : PolicyEvent()

@Serializable
data class PolicyActivated(
    override val policyId: String,
    override val occurredAt: Instant = Clock.System.now()
) : PolicyEvent()

@Serializable
data class PolicySuspended(
    override val policyId: String,
    val reason: String,
    override val occurredAt: Instant = Clock.System.now()
) : PolicyEvent()

@Serializable
data class PolicyReinstated(
    override val policyId: String,
    override val occurredAt: Instant = Clock.System.now()
) : PolicyEvent()

@Serializable
data class PolicyCancelled(
    override val policyId: String,
    val reason: String,
    override val occurredAt: Instant = Clock.System.now()
) : PolicyEvent()
