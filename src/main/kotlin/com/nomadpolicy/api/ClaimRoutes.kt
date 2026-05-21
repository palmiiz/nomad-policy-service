package com.nomadpolicy.api

import com.nomadpolicy.api.models.*
import com.nomadpolicy.application.ClaimService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Routing.claimRoutes(claimService: ClaimService) {
    route("/claims/{claimId}") {
        get {
            val id = call.parameters["claimId"]!!
            val state = claimService.getState(id)
            call.respond(state.toResponse())
        }

        post("/approve") {
            val id = call.parameters["claimId"]!!
            val req = call.receive<ApproveClaimRequest>()
            claimService.approve(id, req.approvedAmountCents, req.notes)
            call.respond(HttpStatusCode.NoContent)
        }

        post("/reject") {
            val id = call.parameters["claimId"]!!
            val req = call.receive<RejectClaimRequest>()
            claimService.reject(id, req.reason)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
