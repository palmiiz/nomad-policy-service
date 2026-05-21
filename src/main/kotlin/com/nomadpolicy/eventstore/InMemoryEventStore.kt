package com.nomadpolicy.eventstore

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock

class InMemoryEventStore(
    private val serializer: EventSerializer = EventSerializer()
) : EventStore {

    private val streams = mutableMapOf<String, MutableList<StoredEvent>>()
    private val mutex = Mutex()

    override suspend fun append(streamId: String, events: List<DomainEvent>, expectedVersion: Long) {
        mutex.withLock {
            val stream = streams.getOrPut(streamId) { mutableListOf() }
            val currentVersion = stream.size.toLong()
            if (currentVersion != expectedVersion) {
                throw OptimisticConcurrencyException(streamId, expectedVersion, currentVersion)
            }
            events.forEachIndexed { index, event ->
                stream.add(
                    StoredEvent(
                        streamId = streamId,
                        eventType = serializer.eventTypeName(event),
                        eventData = serializer.serialize(event),
                        version = expectedVersion + index + 1,
                        occurredAt = Clock.System.now()
                    )
                )
            }
        }
    }

    override suspend fun load(streamId: String): List<StoredEvent> {
        mutex.withLock {
            return streams[streamId]?.toList() ?: emptyList()
        }
    }

    override suspend fun loadByEventType(eventType: String, jsonFilter: String?): List<StoredEvent> {
        mutex.withLock {
            return streams.values.flatten().filter { it.eventType == eventType }
        }
    }
}
