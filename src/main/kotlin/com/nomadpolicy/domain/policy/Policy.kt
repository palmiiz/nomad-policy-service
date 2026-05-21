package com.nomadpolicy.domain.policy

enum class PolicyStatus { DRAFT, ACTIVE, SUSPENDED, CANCELLED }

data class PolicyState(
    val id: String,
    val memberId: String,
    val plan: String,
    val coverageStartDate: String,
    val coverageEndDate: String,
    val monthlyPremiumCents: Long,
    val currency: String,
    val status: PolicyStatus
)

class Policy private constructor(
    val id: String,
    private val history: List<PolicyEvent>,
    private val pending: MutableList<PolicyEvent> = mutableListOf()
) {
    val version: Long get() = history.size.toLong()
    val state: PolicyState = history.fold(null as PolicyState?) { s, e -> applyEvent(s, e) }
        ?: error("Policy $id has no events — cannot reconstruct state")

    fun activate() {
        check(state.status == PolicyStatus.DRAFT) { "Only a DRAFT policy can be activated (current: ${state.status})" }
        record(PolicyActivated(id))
    }

    fun suspend(reason: String) {
        check(state.status == PolicyStatus.ACTIVE) { "Only an ACTIVE policy can be suspended (current: ${state.status})" }
        require(reason.isNotBlank()) { "Suspension reason must not be blank" }
        record(PolicySuspended(id, reason))
    }

    fun reinstate() {
        check(state.status == PolicyStatus.SUSPENDED) { "Only a SUSPENDED policy can be reinstated (current: ${state.status})" }
        record(PolicyReinstated(id))
    }

    fun cancel(reason: String) {
        check(state.status != PolicyStatus.CANCELLED) { "Policy is already cancelled" }
        require(reason.isNotBlank()) { "Cancellation reason must not be blank" }
        record(PolicyCancelled(id, reason))
    }

    fun pendingEvents(): List<PolicyEvent> = pending.toList()
    fun clearPending() = pending.clear()

    private fun record(event: PolicyEvent) {
        pending.add(event)
    }

    companion object {
        fun create(
            id: String,
            memberId: String,
            plan: String,
            coverageStartDate: String,
            coverageEndDate: String,
            monthlyPremiumCents: Long,
            currency: String
        ): Policy {
            require(memberId.isNotBlank()) { "Member ID must not be blank" }
            require(plan.isNotBlank()) { "Plan must not be blank" }
            require(monthlyPremiumCents > 0) { "Monthly premium must be positive" }
            val event = PolicyCreated(id, memberId, plan, coverageStartDate, coverageEndDate, monthlyPremiumCents, currency)
            return Policy(id, listOf(event))
        }

        fun rehydrate(id: String, events: List<PolicyEvent>): Policy {
            require(events.isNotEmpty()) { "Cannot rehydrate policy $id from empty event stream" }
            return Policy(id, events)
        }

        private fun applyEvent(state: PolicyState?, event: PolicyEvent): PolicyState = when (event) {
            is PolicyCreated -> PolicyState(
                id = event.policyId,
                memberId = event.memberId,
                plan = event.plan,
                coverageStartDate = event.coverageStartDate,
                coverageEndDate = event.coverageEndDate,
                monthlyPremiumCents = event.monthlyPremiumCents,
                currency = event.currency,
                status = PolicyStatus.DRAFT
            )
            is PolicyActivated -> state!!.copy(status = PolicyStatus.ACTIVE)
            is PolicySuspended -> state!!.copy(status = PolicyStatus.SUSPENDED)
            is PolicyReinstated -> state!!.copy(status = PolicyStatus.ACTIVE)
            is PolicyCancelled -> state!!.copy(status = PolicyStatus.CANCELLED)
        }
    }
}
