# nomad-policy-service

A backend service for managing health insurance policies and claims for long-term travelers, built with Kotlin and event sourcing.

This is a portfolio project demonstrating event-driven architecture, domain modeling, and idiomatic Kotlin. The domain mirrors what a company like Genki would need: a policy that can be activated, suspended, reinstated, and cancelled — with claims tracked against active policies.

## Architecture

The system is built around **event sourcing**: policy and claim state is never stored directly. Instead, every state change is recorded as an immutable event, and the current state is always derived by replaying those events.

```
┌─────────────────────────────────────────────────────┐
│                   Ktor HTTP API                     │
│       /policies  ·  /policies/{id}/claims           │
│                  ·  /claims/{id}                    │
└────────────────────────┬────────────────────────────┘
                         │
┌────────────────────────▼────────────────────────────┐
│              Application Services                    │
│         PolicyService  ·  ClaimService              │
└───────────┬────────────────────────┬────────────────┘
            │                        │
┌───────────▼──────────┐  ┌──────────▼───────────────┐
│   Domain Aggregates  │  │    Domain Aggregates      │
│   Policy             │  │    Claim                  │
│   - enforce rules    │  │    - enforce rules        │
│   - emit events      │  │    - emit events          │
└───────────┬──────────┘  └──────────┬────────────────┘
            │                        │
┌───────────▼────────────────────────▼────────────────┐
│                    EventStore                        │
│   append(streamId, events, expectedVersion)         │
│   load(streamId) → List<StoredEvent>                │
│                                                     │
│   InMemoryEventStore (tests)                        │
│   PostgresEventStore (production)                   │
└─────────────────────────────────────────────────────┘
```

### Key design decisions

**Optimistic concurrency control** — the event store enforces a `UNIQUE(stream_id, version)` constraint. If two concurrent requests try to write to the same stream at the same version, one will win and the other gets an `OptimisticConcurrencyException`. No distributed locks needed.

**State as a pure fold** — aggregate state is always computed by folding events left-to-right from the beginning of the stream. The aggregate holds no mutable state of its own; it just accumulates events.

**Pending events pattern** — commands are applied to the aggregate in memory and recorded as "pending" events. The repository then appends them to the store and clears the pending list. This keeps the domain layer ignorant of persistence.

**Cross-aggregate coordination in the application layer** — `ClaimService` checks that a policy is ACTIVE before allowing a claim submission. The `Policy` aggregate itself doesn't know about claims. Coordination lives in the application service, not the domain.

## Policy lifecycle

```
DRAFT ──activate()──▶ ACTIVE ──suspend(reason)──▶ SUSPENDED
                        │                              │
                     cancel()                     reinstate()
                        │                              │
                     CANCELLED                      ACTIVE
```

## API

```
POST   /policies                          Create a policy (DRAFT)
GET    /policies/{id}                     Get current policy state
GET    /policies/{id}/history             Full event history
POST   /policies/{id}/activate            Activate a draft policy
POST   /policies/{id}/suspend             Suspend an active policy
POST   /policies/{id}/reinstate           Reinstate a suspended policy
POST   /policies/{id}/cancel              Cancel a policy

POST   /policies/{id}/claims              Submit a claim (policy must be ACTIVE)
GET    /policies/{id}/claims              List all claims for a policy

GET    /claims/{id}                       Get current claim state
POST   /claims/{id}/approve               Approve a submitted claim
POST   /claims/{id}/reject                Reject a submitted claim
```

### Example walkthrough

```bash
# Create a policy
curl -X POST http://localhost:8080/policies \
  -H "Content-Type: application/json" \
  -d '{"memberId":"member-123","plan":"GLOBAL_STANDARD","coverageStartDate":"2024-01-01","coverageEndDate":"2025-01-01","monthlyPremiumCents":4999,"currency":"USD"}'
# → {"id":"<policy-id>"}

# Activate it
curl -X POST http://localhost:8080/policies/<policy-id>/activate

# Submit a claim
curl -X POST http://localhost:8080/policies/<policy-id>/claims \
  -H "Content-Type: application/json" \
  -d '{"amountCents":25000,"currency":"USD","description":"Emergency dental treatment"}'
# → {"id":"<claim-id>"}

# Approve the claim
curl -X POST http://localhost:8080/claims/<claim-id>/approve \
  -H "Content-Type: application/json" \
  -d '{"approvedAmountCents":20000,"notes":"Covered up to annual limit"}'

# Inspect the full event history
curl http://localhost:8080/policies/<policy-id>/history
```

## Running locally

**Requirements:** Docker and Docker Compose.

```bash
docker compose up
```

That's it. Docker handles the JDK, Gradle build, and PostgreSQL. The API is available at `http://localhost:8080`.

### Running with a local JDK (optional)

If you have JDK 17+ and Gradle installed:

```bash
# Generate the Gradle wrapper (one-time setup)
gradle wrapper --gradle-version 8.5

# Run with a local PostgreSQL on port 5432
./gradlew run

# Run tests (uses InMemoryEventStore — no database needed)
./gradlew test
```

## Tech stack

| Layer | Choice | Why |
|---|---|---|
| HTTP | Ktor | Idiomatic Kotlin, coroutine-native |
| Database | PostgreSQL + Exposed | Type-safe SQL, Kotlin-first |
| Serialization | kotlinx.serialization | Native Kotlin, no reflection magic |
| Testing | Kotest | Expressive BDD-style specs |
| Connection pooling | HikariCP | Industry standard |

## Project structure

```
src/
├── main/kotlin/com/nomadpolicy/
│   ├── Application.kt              Entry point and wiring
│   ├── domain/
│   │   ├── policy/                 Policy aggregate, events, state
│   │   └── claim/                  Claim aggregate, events, state
│   ├── eventstore/                 EventStore interface + implementations
│   ├── infrastructure/
│   │   ├── DatabaseFactory.kt      HikariCP + Exposed setup
│   │   └── repository/             Translate between domain and event store
│   ├── application/                Orchestrate domain operations
│   └── api/                        Ktor routes + request/response models
└── test/kotlin/com/nomadpolicy/
    ├── domain/                     Unit tests — pure domain logic
    └── application/                Integration tests — full service with InMemoryEventStore
```

## What I'd add next

- **Projections** — a separate read model updated by an event listener, so queries don't need to replay the full event stream
- **GraphQL** — using `graphql-kotlin` to replace the REST API, which is what a production system in this domain would likely need
- **Stripe integration** — webhook handler for payment events that drive policy activation/suspension
- **Snapshotting** — after N events, cache a snapshot of the aggregate state to avoid full replays on long-lived streams
- **Event schema versioning** — upcasters to handle evolving event shapes without breaking old data
