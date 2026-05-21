package com.nomadpolicy.domain

import com.nomadpolicy.domain.policy.Policy
import com.nomadpolicy.domain.policy.PolicyStatus
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class PolicyTest : DescribeSpec({

    fun aPolicy() = Policy.create(
        id = "pol-001",
        memberId = "member-123",
        plan = "GLOBAL_STANDARD",
        coverageStartDate = "2024-01-01",
        coverageEndDate = "2025-01-01",
        monthlyPremiumCents = 4999,
        currency = "USD"
    )

    describe("creating a policy") {
        it("starts in DRAFT status") {
            aPolicy().state.status shouldBe PolicyStatus.DRAFT
        }

        it("captures member and plan details") {
            val policy = aPolicy()
            policy.state.memberId shouldBe "member-123"
            policy.state.plan shouldBe "GLOBAL_STANDARD"
            policy.state.monthlyPremiumCents shouldBe 4999
        }

        it("produces a PolicyCreated pending event") {
            aPolicy().pendingEvents().size shouldBe 1
        }

        it("rejects blank member ID") {
            shouldThrow<IllegalArgumentException> {
                Policy.create("p", "", "PLAN", "2024-01-01", "2025-01-01", 100, "USD")
            }.message shouldContain "Member ID"
        }

        it("rejects zero premium") {
            shouldThrow<IllegalArgumentException> {
                Policy.create("p", "m", "PLAN", "2024-01-01", "2025-01-01", 0, "USD")
            }.message shouldContain "premium"
        }
    }

    describe("activating a policy") {
        it("transitions DRAFT -> ACTIVE") {
            val policy = aPolicy()
            policy.activate()
            policy.state.status shouldBe PolicyStatus.ACTIVE
        }

        it("cannot activate an already active policy") {
            val policy = aPolicy().also { it.activate() }
            shouldThrow<IllegalStateException> { policy.activate() }
                .message shouldContain "DRAFT"
        }
    }

    describe("suspending a policy") {
        it("transitions ACTIVE -> SUSPENDED") {
            val policy = aPolicy().also { it.activate() }
            policy.suspend("Non-payment")
            policy.state.status shouldBe PolicyStatus.SUSPENDED
        }

        it("cannot suspend a draft policy") {
            shouldThrow<IllegalStateException> { aPolicy().suspend("reason") }
                .message shouldContain "ACTIVE"
        }

        it("requires a non-blank reason") {
            val policy = aPolicy().also { it.activate() }
            shouldThrow<IllegalArgumentException> { policy.suspend("") }
                .message shouldContain "reason"
        }
    }

    describe("reinstating a policy") {
        it("transitions SUSPENDED -> ACTIVE") {
            val policy = aPolicy().also { it.activate(); it.suspend("Non-payment") }
            policy.reinstate()
            policy.state.status shouldBe PolicyStatus.ACTIVE
        }

        it("cannot reinstate an active policy") {
            val policy = aPolicy().also { it.activate() }
            shouldThrow<IllegalStateException> { policy.reinstate() }
                .message shouldContain "SUSPENDED"
        }
    }

    describe("cancelling a policy") {
        it("transitions any non-cancelled policy to CANCELLED") {
            val active = aPolicy().also { it.activate() }
            active.cancel("Member request")
            active.state.status shouldBe PolicyStatus.CANCELLED
        }

        it("cannot cancel an already cancelled policy") {
            val policy = aPolicy().also { it.activate(); it.cancel("reason") }
            shouldThrow<IllegalStateException> { policy.cancel("again") }
        }
    }

    describe("event sourcing invariants") {
        it("rehydrates to the same state as the original") {
            val original = aPolicy().also { it.activate(); it.suspend("billing"); it.reinstate() }
            val committed = original.pendingEvents()

            val rehydrated = Policy.rehydrate("pol-001", committed)
            rehydrated.state shouldBe original.state
        }

        it("version equals the number of events applied") {
            val policy = aPolicy().also { it.activate() }
            policy.version shouldBe policy.pendingEvents().size
        }
    }
})
