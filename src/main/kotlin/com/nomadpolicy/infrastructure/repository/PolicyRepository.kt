package com.nomadpolicy.infrastructure.repository

import com.nomadpolicy.domain.policy.Policy
import com.nomadpolicy.domain.policy.PolicyEvent
import com.nomadpolicy.eventstore.EventStore
import com.nomadpolicy.eventstore.EventSerializer

class PolicyRepository(
    private val eventStore: EventStore,
    private val serializer: EventSerializer = EventSerializer()
) {
    suspend fun load(policyId: String): Policy {
        val stored = eventStore.load(streamId(policyId))
        if (stored.isEmpty()) throw NoSuchElementException("Policy $policyId not found")
        val events = stored.map { serializer.deserialize(it.eventType, it.eventData) as PolicyEvent }
        return Policy.rehydrate(policyId, events)
    }

    suspend fun save(policy: Policy) {
        val pending = policy.pendingEvents()
        if (pending.isEmpty()) return
        val committedVersion = policy.version - pending.size
        eventStore.append(streamId(policy.id), pending, committedVersion)
        policy.clearPending()
    }

    suspend fun history(policyId: String): List<Pair<String, String>> {
        return eventStore.load(streamId(policyId)).map { it.eventType to it.eventData }
    }

    private fun streamId(policyId: String) = "policy-$policyId"
}
