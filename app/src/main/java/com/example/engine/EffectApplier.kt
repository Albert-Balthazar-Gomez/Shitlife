package com.example.engine

import com.example.data.model.EffectSpec
import com.example.data.model.GameState
import com.example.data.model.ShitLifeData
import com.example.data.model.StatDelta
import kotlin.math.roundToInt

data class EffectResult(
    val state: GameState,
    val deltas: List<StatDelta>,
    val customLog: String? = null
)

object EffectApplier {

    fun apply(
        state: GameState,
        effect: EffectSpec,
        data: ShitLifeData
    ): EffectResult {
        val deltas = mutableListOf<StatDelta>()

        fun clamp(key: String, value: Int): Int {
            val cfg = data.statsConfig[key]
            val min = cfg?.min ?: 0
            val max = cfg?.max ?: 100
            return value.coerceIn(min, max)
        }

        val newHealth = clamp("health", state.health + effect.health)
        val newHappiness = clamp("happiness", state.happiness + effect.happiness)
        val newSmarts = clamp("smarts", state.smarts + effect.smarts)
        val newLooks = clamp("looks", state.looks + effect.looks)
        val newKarma = clamp("karma", state.karma + effect.karma)
        val newFame = clamp("fame", state.fame + effect.fame)
        val newStress = clamp("stress", state.stress + effect.stress)
        val newEnergy = clamp("energy", state.energy + effect.energy)
        val country = data.countries.firstOrNull { it.id == state.countryId }
        val scaledMoney = when {
            effect.money > 0.0 -> effect.money * (country?.salaryScale ?: 1.0)
            effect.money < 0.0 -> effect.money * (country?.costOfLiving ?: 1.0)
            else -> 0.0
        }
        val newMoney = state.money + scaledMoney

        if (effect.health != 0) deltas += StatDelta("health", "Health", newHealth - state.health)
        if (effect.happiness != 0) deltas += StatDelta("happiness", "Happiness", newHappiness - state.happiness)
        if (effect.smarts != 0) deltas += StatDelta("smarts", "Smarts", newSmarts - state.smarts)
        if (effect.looks != 0) deltas += StatDelta("looks", "Looks", newLooks - state.looks)
        if (effect.karma != 0) deltas += StatDelta("karma", "Karma", newKarma - state.karma)
        if (effect.fame != 0) deltas += StatDelta("fame", "Fame", newFame - state.fame)
        if (effect.stress != 0) deltas += StatDelta("stress", "Stress", newStress - state.stress)
        if (effect.energy != 0) deltas += StatDelta("energy", "Energy", newEnergy - state.energy)
        if (scaledMoney != 0.0) deltas += StatDelta("money", "Cash", scaledMoney.roundToInt(), scaledMoney)

        // Grades & GPA adjustment
        val newGpa = if (effect.grades != 0 && state.currentEducationId != null) {
            (state.gpa + effect.grades * 0.04).coerceIn(0.0, 4.0)
        } else state.gpa

        // Job performance
        val newJobPerf = (state.jobPerformance + effect.jobPerformance).coerceIn(0, 100)

        // Relationships updates
        val updatedRelationships = if (effect.relationship.isEmpty()) {
            state.relationships
        } else {
            state.relationships.map { npc ->
                val delta = effect.relationship[npc.role]
                    ?: if (npc.role == "spouse") effect.relationship["partner"] else null
                if (delta != null && npc.isAlive) {
                    npc.copy(relationship = (npc.relationship + delta).coerceIn(0, 100))
                } else npc
            }
        }

        // Statuses
        val statusSet = state.statuses.toMutableSet()
        statusSet.addAll(effect.statusAdd)
        statusSet.removeAll(effect.statusRemove.toSet())

        // Diseases
        val diseases = state.activeDiseases.toMutableList()
        if (!effect.diseaseAdd.isNullOrBlank() && !diseases.contains(effect.diseaseAdd)) {
            diseases.add(effect.diseaseAdd)
        }
        if (!effect.diseaseCure.isNullOrBlank()) {
            if (effect.diseaseCure == "any") {
                if (diseases.isNotEmpty()) {
                    diseases.removeAt(0)
                    statusSet.add("cured_disease")
                }
            } else if (diseases.remove(effect.diseaseCure)) {
                statusSet.add("cured_disease")
            }
        }

        // Criminal record removal if status_remove includes it
        var criminalRecord = state.criminalRecord
        if (effect.statusRemove.contains("criminal_record")) {
            criminalRecord = false
        }

        // Jail years
        var jailYears = (state.jailYearsLeft + effect.jailYears).coerceAtLeast(0)
        if (effect.jailYears > 0) {
            criminalRecord = true
        }

        // Job change
        var careerId = state.currentCareerId
        var careerRank = state.careerRank
        var salary = state.salary
        var isRetired = state.isRetired
        if (effect.jobChange != null) {
            when (effect.jobChange) {
                "unemployed" -> {
                    careerId = null
                    careerRank = 0
                    salary = 0.0
                }
                "retired" -> {
                    careerId = null
                    careerRank = 0
                    salary = 0.0
                    isRetired = true
                }
                else -> {
                    val found = data.careers.firstOrNull { it.id == effect.jobChange }
                    if (found != null) {
                        val country = data.countries.firstOrNull { it.id == state.countryId }
                        careerId = found.id
                        careerRank = 0
                        salary = (found.salaryCurve.firstOrNull() ?: 20000.0) * (country?.salaryScale ?: 1.0)
                        isRetired = false
                    }
                }
            }
        }
        if (jailYears > 0 && careerId != null) {
            careerId = null
            careerRank = 0
            salary = 0.0
        }

        val totalEarned = if (scaledMoney > 0) state.totalMoneyEarned + scaledMoney else state.totalMoneyEarned

        val nextState = state.copy(
            health = newHealth,
            happiness = newHappiness,
            smarts = newSmarts,
            looks = newLooks,
            money = newMoney,
            karma = newKarma,
            fame = newFame,
            stress = newStress,
            energy = newEnergy,
            gpa = newGpa,
            jobPerformance = newJobPerf,
            relationships = updatedRelationships,
            statuses = statusSet.toList(),
            activeDiseases = diseases,
            jailYearsLeft = jailYears,
            criminalRecord = criminalRecord,
            currentCareerId = careerId,
            careerRank = careerRank,
            salary = salary,
            isRetired = isRetired,
            totalMoneyEarned = totalEarned
        )

        return EffectResult(nextState, deltas, effect.logText)
    }
}
