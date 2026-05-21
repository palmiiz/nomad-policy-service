package com.nomadpolicy.eventstore

import kotlinx.datetime.Instant

interface DomainEvent {
    val occurredAt: Instant
}

data class StoredEvent(
    val streamId: String,
    val eventType: String,
    val eventData: String,
    val version: Long,
    val occurredAt: Instant
)

class OptimisticConcurrencyException(streamId: String, expected: Long, actual: Long) :
    Exception("Stream '$streamId': expected version $expected but was $actual")

interface EventStore {
    suspend fun append(streamId: String, events: List<DomainEvent>, expectedVersion: Long)
    suspend fun load(streamId: String): List<StoredEvent>
    suspend fun loadByEventType(eventType: String, jsonFilter: String? = null): List<StoredEvent>
}
