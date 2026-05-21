package com.nomadpolicy.application

import com.nomadpolicy.domain.policy.Policy
import com.nomadpolicy.domain.policy.PolicyState
import com.nomadpolicy.infrastructure.repository.PolicyRepository
import java.util.UUID

data class CreatePolicyCommand(
    val memberId: String,
    val plan: String,
    val coverageStartDate: String,
    val coverageEndDate: String,
    val monthlyPremiumCents: Long,
    val currency: String
)

class PolicyService(private val repository: PolicyRepository) {

    suspend fun create(command: CreatePolicyCommand): String {
        val id = UUID.randomUUID().toString()
        val policy = Policy.create(
            id = id,
            memberId = command.memberId,
            plan = command.plan,
            coverageStartDate = command.coverageStartDate,
            coverageEndDate = command.coverageEndDate,
            monthlyPremiumCents = command.monthlyPremiumCents,
            currency = command.currency
        )
        repository.save(policy)
        return id
    }

    suspend fun activate(policyId: String) {
        val policy = repository.load(policyId)
        policy.activate()
        repository.save(policy)
    }

    suspend fun suspend(policyId: String, reason: String) {
        val policy = repository.load(policyId)
        policy.suspend(reason)
        repository.save(policy)
    }

    suspend fun reinstate(policyId: String) {
        val policy = repository.load(policyId)
        policy.reinstate()
        repository.save(policy)
    }

    suspend fun cancel(policyId: String, reason: String) {
        val policy = repository.load(policyId)
        policy.cancel(reason)
        repository.save(policy)
    }

    suspend fun getState(policyId: String): PolicyState = repository.load(policyId).state

    suspend fun getHistory(policyId: String): List<Pair<String, String>> = repository.history(policyId)
}
