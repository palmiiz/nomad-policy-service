package com.nomadpolicy

import com.nomadpolicy.api.claimRoutes
import com.nomadpolicy.api.policyRoutes
import com.nomadpolicy.application.ClaimService
import com.nomadpolicy.application.PolicyService
import com.nomadpolicy.eventstore.PostgresEventStore
import com.nomadpolicy.infrastructure.DatabaseFactory
import com.nomadpolicy.infrastructure.repository.ClaimRepository
import com.nomadpolicy.infrastructure.repository.PolicyRepository
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json

fun main(args: Array<String>): Unit = EngineMain.main(args)

fun Application.module() {
    val db = DatabaseFactory.init(environment.config)
    val eventStore = PostgresEventStore(db)
    val policyRepo = PolicyRepository(eventStore)
    val claimRepo = ClaimRepository(eventStore)
    val policyService = PolicyService(policyRepo)
    val claimService = ClaimService(claimRepo, policyRepo)

    install(ContentNegotiation) {
        json(Json { prettyPrint = true })
    }

    install(StatusPages) {
        exception<IllegalArgumentException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, mapOf("error" to cause.message))
        }
        exception<IllegalStateException> { call, cause ->
            call.respond(HttpStatusCode.Conflict, mapOf("error" to cause.message))
        }
        exception<NoSuchElementException> { call, cause ->
            call.respond(HttpStatusCode.NotFound, mapOf("error" to cause.message))
        }
    }

    routing {
        policyRoutes(policyService, claimService)
        claimRoutes(claimService)
    }
}
