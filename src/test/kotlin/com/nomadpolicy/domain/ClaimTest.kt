package com.nomadpolicy.domain

import com.nomadpolicy.domain.claim.Claim
import com.nomadpolicy.domain.claim.ClaimStatus
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class ClaimTest : DescribeSpec({

    fun aClaim() = Claim.submit(
        id = "claim-001",
        policyId = "pol-001",
        amountCents = 25000,
        currency = "USD",
        description = "Emergency dental treatment"
    )

    describe("submitting a claim") {
        it("starts in SUBMITTED status") {
            aClaim().state.status shouldBe ClaimStatus.SUBMITTED
        }

        it("stores the claimed amount") {
            aClaim().state.amountCents shouldBe 25000
        }

        it("rejects zero amount") {
            shouldThrow<IllegalArgumentException> {
                Claim.submit("c", "p", 0, "USD", "desc")
            }.message shouldContain "amount"
        }

        it("rejects blank description") {
            shouldThrow<IllegalArgumentException> {
                Claim.submit("c", "p", 100, "USD", "")
            }.message shouldContain "description"
        }
    }

    describe("approving a claim") {
        it("transitions SUBMITTED -> APPROVED with approved amount") {
            val claim = aClaim().also { it.approve(20000, "Covered up to policy limit") }
            claim.state.status shouldBe ClaimStatus.APPROVED
            claim.state.approvedAmountCents shouldBe 20000
            claim.state.resolutionNotes shouldBe "Covered up to policy limit"
        }

        it("cannot approve an already resolved claim") {
            val claim = aClaim().also { it.approve(20000, "ok") }
            shouldThrow<IllegalStateException> { claim.approve(20000, "again") }
                .message shouldContain "SUBMITTED"
        }

        it("rejects non-positive approved amount") {
            shouldThrow<IllegalArgumentException> { aClaim().approve(-1, "notes") }
        }
    }

    describe("rejecting a claim") {
        it("transitions SUBMITTED -> REJECTED with reason") {
            val claim = aClaim().also { it.reject("Treatment not covered under plan") }
            claim.state.status shouldBe ClaimStatus.REJECTED
            claim.state.resolutionNotes shouldBe "Treatment not covered under plan"
        }

        it("cannot reject an already approved claim") {
            val claim = aClaim().also { it.approve(20000, "ok") }
            shouldThrow<IllegalStateException> { claim.reject("oops") }
        }

        it("requires a non-blank reason") {
            shouldThrow<IllegalArgumentException> { aClaim().reject("") }
                .message shouldContain "reason"
        }
    }

    describe("event sourcing invariants") {
        it("rehydrates to the same state") {
            val original = aClaim().also { it.approve(18000, "partial approval") }
            val rehydrated = Claim.rehydrate("claim-001", original.pendingEvents())
            rehydrated.state shouldBe original.state
        }
    }
})
