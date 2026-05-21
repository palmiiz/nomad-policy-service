package com.nomadpolicy.eventstore

import com.nomadpolicy.domain.claim.*
import com.nomadpolicy.domain.policy.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class EventSerializer {
    private val json = Json { ignoreUnknownKeys = true }

    fun serialize(event: DomainEvent): String = when (event) {
        is PolicyCreated -> json.encodeToString(event)
        is PolicyActivated -> json.encodeToString(event)
        is PolicySuspended -> json.encodeToString(event)
        is PolicyReinstated -> json.encodeToString(event)
        is PolicyCancelled -> json.encodeToString(event)
        is ClaimSubmitted -> json.encodeToString(event)
        is ClaimApproved -> json.encodeToString(event)
        is ClaimRejected -> json.encodeToString(event)
        else -> throw IllegalArgumentException("Unknown event type: ${event::class.simpleName}")
    }

    fun deserialize(eventType: String, data: String): DomainEvent = when (eventType) {
        "PolicyCreated" -> json.decodeFromString<PolicyCreated>(data)
        "PolicyActivated" -> json.decodeFromString<PolicyActivated>(data)
        "PolicySuspended" -> json.decodeFromString<PolicySuspended>(data)
        "PolicyReinstated" -> json.decodeFromString<PolicyReinstated>(data)
        "PolicyCancelled" -> json.decodeFromString<PolicyCancelled>(data)
        "ClaimSubmitted" -> json.decodeFromString<ClaimSubmitted>(data)
        "ClaimApproved" -> json.decodeFromString<ClaimApproved>(data)
        "ClaimRejected" -> json.decodeFromString<ClaimRejected>(data)
        else -> throw IllegalArgumentException("Unknown event type: $eventType")
    }

    fun eventTypeName(event: DomainEvent): String = event::class.simpleName
        ?: throw IllegalArgumentException("Anonymous event classes are not supported")
}
