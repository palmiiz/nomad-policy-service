package com.nomadpolicy.eventstore

import kotlinx.coroutines.Dispatchers
import kotlinx.datetime.toKotlinInstant
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import org.jetbrains.exposed.sql.transactions.transaction

object EventsTable : Table("events") {
    val id = long("id").autoIncrement()
    val streamId = varchar("stream_id", 255)
    val eventType = varchar("event_type", 255)
    val eventData = text("event_data")
    val version = long("version")
    val occurredAt = java.time.Instant.let { org.jetbrains.exposed.sql.javatime.timestamp("occurred_at") }

    override val primaryKey = PrimaryKey(id)

    init {
        uniqueIndex("events_stream_version_unique", streamId, version)
        index(false, streamId)
    }
}

class PostgresEventStore(
    private val db: Database,
    private val serializer: EventSerializer = EventSerializer()
) : EventStore {

    init {
        transaction(db) {
            SchemaUtils.createMissingTablesAndColumns(EventsTable)
        }
    }

    override suspend fun append(streamId: String, events: List<DomainEvent>, expectedVersion: Long) {
        newSuspendedTransaction(Dispatchers.IO, db) {
            val currentVersion = EventsTable
                .select { EventsTable.streamId eq streamId }
                .count()

            if (currentVersion != expectedVersion) {
                throw OptimisticConcurrencyException(streamId, expectedVersion, currentVersion)
            }

            events.forEachIndexed { index, event ->
                EventsTable.insert {
                    it[EventsTable.streamId] = streamId
                    it[eventType] = serializer.eventTypeName(event)
                    it[eventData] = serializer.serialize(event)
                    it[version] = expectedVersion + index + 1
                    it[occurredAt] = java.time.Instant.now()
                }
            }
        }
    }

    override suspend fun load(streamId: String): List<StoredEvent> =
        newSuspendedTransaction(Dispatchers.IO, db) {
            EventsTable
                .select { EventsTable.streamId eq streamId }
                .orderBy(EventsTable.version)
                .map { it.toStoredEvent() }
        }

    override suspend fun loadByEventType(eventType: String, jsonFilter: String?): List<StoredEvent> =
        newSuspendedTransaction(Dispatchers.IO, db) {
            EventsTable
                .select { EventsTable.eventType eq eventType }
                .orderBy(EventsTable.id)
                .map { it.toStoredEvent() }
        }

    private fun ResultRow.toStoredEvent() = StoredEvent(
        streamId = this[EventsTable.streamId],
        eventType = this[EventsTable.eventType],
        eventData = this[EventsTable.eventData],
        version = this[EventsTable.version],
        occurredAt = this[EventsTable.occurredAt].toKotlinInstant()
    )
}
