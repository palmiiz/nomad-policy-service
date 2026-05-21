package com.nomadpolicy.api

import com.nomadpolicy.api.models.*
import com.nomadpolicy.application.ClaimService
import com.nomadpolicy.application.CreatePolicyCommand
import com.nomadpolicy.application.PolicyService
import com.nomadpolicy.application.SubmitClaimCommand
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Routing.policyRoutes(policyService: PolicyService, claimService: ClaimService) {
    route("/policies") {
        post {
            val req = call.receive<CreatePolicyRequest>()
            val id = policyService.create(
                CreatePolicyCommand(
                    memberId = req.memberId,
                    plan = req.plan,
                    coverageStartDate = req.coverageStartDate,
                    coverageEndDate = req.coverageEndDate,
                    monthlyPremiumCents = req.monthlyPremiumCents,
                    currency = req.currency
                )
            )
            call.respond(HttpStatusCode.Created, PolicyCreatedResponse(id))
        }

        route("/{policyId}") {
            get {
                val id = call.parameters["policyId"]!!
                val state = policyService.getState(id)
                call.respond(state.toResponse())
            }

            get("/history") {
                val id = call.parameters["policyId"]!!
                val history = policyService.getHistory(id)
                call.respond(history.map { (type, payload) -> EventHistoryEntry(type, payload) })
            }

            post("/activate") {
                val id = call.parameters["policyId"]!!
                policyService.activate(id)
                call.respond(HttpStatusCode.NoContent)
            }

            post("/suspend") {
                val id = call.parameters["policyId"]!!
                val req = call.receive<SuspendPolicyRequest>()
                policyService.suspend(id, req.reason)
                call.respond(HttpStatusCode.NoContent)
            }

            post("/reinstate") {
                val id = call.parameters["policyId"]!!
                policyService.reinstate(id)
                call.respond(HttpStatusCode.NoContent)
            }

            post("/cancel") {
                val id = call.parameters["policyId"]!!
                val req = call.receive<CancelPolicyRequest>()
                policyService.cancel(id, req.reason)
                call.respond(HttpStatusCode.NoContent)
            }

            route("/claims") {
                get {
                    val id = call.parameters["policyId"]!!
                    val claims = claimService.listForPolicy(id)
                    call.respond(claims.map { it.toResponse() })
                }

                post {
                    val policyId = call.parameters["policyId"]!!
                    val req = call.receive<SubmitClaimRequest>()
                    val claimId = claimService.submit(
                        SubmitClaimCommand(
                            policyId = policyId,
                            amountCents = req.amountCents,
                            currency = req.currency,
                            description = req.description
                        )
                    )
                    call.respond(HttpStatusCode.Created, ClaimSubmittedResponse(claimId))
                }
            }
        }
    }
}
