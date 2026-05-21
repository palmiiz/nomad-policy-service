package com.nomadpolicy.domain.claim

import com.nomadpolicy.eventstore.DomainEvent
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

sealed class ClaimEvent : DomainEvent {
    abstract val claimId: String
}

@Serializable
data class ClaimSubmitted(
    override val claimId: String,
    val policyId: String,
    val amountCents: Long,
    val currency: String,
    val description: String,
    override val occurredAt: Instant = Clock.System.now()
) : ClaimEvent()

@Serializable
data class ClaimApproved(
    override val claimId: String,
    val approvedAmountCents: Long,
    val notes: String,
    override val occurredAt: Instant = Clock.System.now()
) : ClaimEvent()

@Serializable
data class ClaimRejected(
    override val claimId: String,
    val reason: String,
    override val occurredAt: Instant = Clock.System.now()
) : ClaimEvent()
