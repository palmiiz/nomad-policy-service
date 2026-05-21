package com.nomadpolicy.application

import com.nomadpolicy.domain.policy.PolicyStatus
import com.nomadpolicy.eventstore.InMemoryEventStore
import com.nomadpolicy.infrastructure.repository.ClaimRepository
import com.nomadpolicy.infrastructure.repository.PolicyRepository
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class PolicyServiceTest : DescribeSpec({
    lateinit var policyService: PolicyService
    lateinit var claimService: ClaimService

    beforeEach {
        val eventStore = InMemoryEventStore()
        val policyRepo = PolicyRepository(eventStore)
        val claimRepo = ClaimRepository(eventStore)
        policyService = PolicyService(policyRepo)
        claimService = ClaimService(claimRepo, policyRepo)
    }

    fun createAndActivatePolicy(): String {
        val id = policyService.create(
            CreatePolicyCommand("member-99", "GLOBAL_PLUS", "2024-01-01", "2025-01-01", 9999, "USD")
        )
        policyService.activate(id)
        return id
    }

    describe("full policy lifecycle") {
        it("creates a policy in DRAFT state") {
            val id = policyService.create(
                CreatePolicyCommand("member-1", "GLOBAL_STANDARD", "2024-01-01", "2025-01-01", 4999, "USD")
            )
            policyService.getState(id).status shouldBe PolicyStatus.DRAFT
        }

        it("activates a draft policy") {
            val id = policyService.create(
                CreatePolicyCommand("member-2", "GLOBAL_STANDARD", "2024-01-01", "2025-01-01", 4999, "USD")
            )
            policyService.activate(id)
            policyService.getState(id).status shouldBe PolicyStatus.ACTIVE
        }

        it("suspends and reinstates a policy") {
            val id = createAndActivatePolicy()
            policyService.suspend(id, "Non-payment")
            policyService.getState(id).status shouldBe PolicyStatus.SUSPENDED
            policyService.reinstate(id)
            policyService.getState(id).status shouldBe PolicyStatus.ACTIVE
        }

        it("cancels a policy") {
            val id = createAndActivatePolicy()
            policyService.cancel(id, "Member request")
            policyService.getState(id).status shouldBe PolicyStatus.CANCELLED
        }

        it("returns event history in order") {
            val id = createAndActivatePolicy()
            policyService.suspend(id, "billing issue")
            val history = policyService.getHistory(id)
            history.map { it.first } shouldBe listOf("PolicyCreated", "PolicyActivated", "PolicySuspended")
        }
    }

    describe("claim submission") {
        it("allows claims on an active policy") {
            val policyId = createAndActivatePolicy()
            val claimId = claimService.submit(
                SubmitClaimCommand(policyId, 15000, "USD", "Hospital stay")
            )
            claimService.getState(claimId).policyId shouldBe policyId
        }

        it("rejects claims on a non-active policy") {
            val policyId = policyService.create(
                CreatePolicyCommand("m", "PLAN", "2024-01-01", "2025-01-01", 100, "USD")
            )
            shouldThrow<IllegalStateException> {
                claimService.submit(SubmitClaimCommand(policyId, 100, "USD", "test"))
            }.message shouldContain "ACTIVE"
        }

        it("lists all claims for a policy") {
            val policyId = createAndActivatePolicy()
            claimService.submit(SubmitClaimCommand(policyId, 5000, "USD", "GP visit"))
            claimService.submit(SubmitClaimCommand(policyId, 30000, "USD", "Specialist"))
            claimService.listForPolicy(policyId).size shouldBe 2
        }
    }

    describe("not found handling") {
        it("throws NoSuchElementException for unknown policy") {
            shouldThrow<NoSuchElementException> { policyService.getState("nonexistent") }
        }
    }
})
