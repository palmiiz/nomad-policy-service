package com.nomadpolicy.domain.claim

enum class ClaimStatus { SUBMITTED, APPROVED, REJECTED }

data class ClaimState(
    val id: String,
    val policyId: String,
    val amountCents: Long,
    val currency: String,
    val description: String,
    val status: ClaimStatus,
    val approvedAmountCents: Long? = null,
    val resolutionNotes: String? = null
)

class Claim private constructor(
    val id: String,
    private val history: List<ClaimEvent>,
    private val pending: MutableList<ClaimEvent> = mutableListOf()
) {
    val version: Long get() = history.size.toLong()
    val state: ClaimState = history.fold(null as ClaimState?) { s, e -> applyEvent(s, e) }
        ?: error("Claim $id has no events — cannot reconstruct state")

    fun approve(approvedAmountCents: Long, notes: String) {
        check(state.status == ClaimStatus.SUBMITTED) { "Only a SUBMITTED claim can be approved (current: ${state.status})" }
        require(approvedAmountCents > 0) { "Approved amount must be positive" }
        record(ClaimApproved(id, approvedAmountCents, notes))
    }

    fun reject(reason: String) {
        check(state.status == ClaimStatus.SUBMITTED) { "Only a SUBMITTED claim can be rejected (current: ${state.status})" }
        require(reason.isNotBlank()) { "Rejection reason must not be blank" }
        record(ClaimRejected(id, reason))
    }

    fun pendingEvents(): List<ClaimEvent> = pending.toList()
    fun clearPending() = pending.clear()

    private fun record(event: ClaimEvent) {
        pending.add(event)
    }

    companion object {
        fun submit(
            id: String,
            policyId: String,
            amountCents: Long,
            currency: String,
            description: String
        ): Claim {
            require(amountCents > 0) { "Claim amount must be positive" }
            require(description.isNotBlank()) { "Claim description must not be blank" }
            val event = ClaimSubmitted(id, policyId, amountCents, currency, description)
            return Claim(id, listOf(event))
        }

        fun rehydrate(id: String, events: List<ClaimEvent>): Claim {
            require(events.isNotEmpty()) { "Cannot rehydrate claim $id from empty event stream" }
            return Claim(id, events)
        }

        private fun applyEvent(state: ClaimState?, event: ClaimEvent): ClaimState = when (event) {
            is ClaimSubmitted -> ClaimState(
                id = event.claimId,
                policyId = event.policyId,
                amountCents = event.amountCents,
                currency = event.currency,
                description = event.description,
                status = ClaimStatus.SUBMITTED
            )
            is ClaimApproved -> state!!.copy(
                status = ClaimStatus.APPROVED,
                approvedAmountCents = event.approvedAmountCents,
                resolutionNotes = event.notes
            )
            is ClaimRejected -> state!!.copy(
                status = ClaimStatus.REJECTED,
                resolutionNotes = event.reason
            )
        }
    }
}
