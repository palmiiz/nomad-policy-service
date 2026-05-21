package com.nomadpolicy.application

import com.nomadpolicy.domain.claim.Claim
import com.nomadpolicy.domain.claim.ClaimState
import com.nomadpolicy.domain.policy.PolicyStatus
import com.nomadpolicy.infrastructure.repository.ClaimRepository
import com.nomadpolicy.infrastructure.repository.PolicyRepository
import java.util.UUID

data class SubmitClaimCommand(
    val policyId: String,
    val amountCents: Long,
    val currency: String,
    val description: String
)

class ClaimService(
    private val claimRepository: ClaimRepository,
    private val policyRepository: PolicyRepository
) {
    suspend fun submit(command: SubmitClaimCommand): String {
        val policy = policyRepository.load(command.policyId)
        check(policy.state.status == PolicyStatus.ACTIVE) {
            "Claims can only be submitted against an ACTIVE policy (current: ${policy.state.status})"
        }

        val id = UUID.randomUUID().toString()
        val claim = Claim.submit(
            id = id,
            policyId = command.policyId,
            amountCents = command.amountCents,
            currency = command.currency,
            description = command.description
        )
        claimRepository.save(claim)
        return id
    }

    suspend fun approve(claimId: String, approvedAmountCents: Long, notes: String) {
        val claim = claimRepository.load(claimId)
        claim.approve(approvedAmountCents, notes)
        claimRepository.save(claim)
    }

    suspend fun reject(claimId: String, reason: String) {
        val claim = claimRepository.load(claimId)
        claim.reject(reason)
        claimRepository.save(claim)
    }

    suspend fun getState(claimId: String): ClaimState = claimRepository.load(claimId).state

    suspend fun listForPolicy(policyId: String): List<ClaimState> =
        claimRepository.findByPolicy(policyId).map { it.state }
}
