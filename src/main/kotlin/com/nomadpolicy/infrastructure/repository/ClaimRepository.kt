package com.nomadpolicy.infrastructure.repository

import com.nomadpolicy.domain.claim.Claim
import com.nomadpolicy.domain.claim.ClaimEvent
import com.nomadpolicy.domain.claim.ClaimSubmitted
import com.nomadpolicy.eventstore.EventStore
import com.nomadpolicy.eventstore.EventSerializer

class ClaimRepository(
    private val eventStore: EventStore,
    private val serializer: EventSerializer = EventSerializer()
) {
    suspend fun load(claimId: String): Claim {
        val stored = eventStore.load(streamId(claimId))
        if (stored.isEmpty()) throw NoSuchElementException("Claim $claimId not found")
        val events = stored.map { serializer.deserialize(it.eventType, it.eventData) as ClaimEvent }
        return Claim.rehydrate(claimId, events)
    }

    suspend fun save(claim: Claim) {
        val pending = claim.pendingEvents()
        if (pending.isEmpty()) return
        val committedVersion = claim.version - pending.size
        eventStore.append(streamId(claim.id), pending, committedVersion)
        claim.clearPending()
    }

    suspend fun findByPolicy(policyId: String): List<Claim> {
        val submissions = eventStore.loadByEventType("ClaimSubmitted")
        return submissions
            .filter {
                val event = serializer.deserialize(it.eventType, it.eventData) as ClaimSubmitted
                event.policyId == policyId
            }
            .map { stored ->
                val claimId = stored.streamId.removePrefix("claim-")
                load(claimId)
            }
    }

    private fun streamId(claimId: String) = "claim-$claimId"
}
