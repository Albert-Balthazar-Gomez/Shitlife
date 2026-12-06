package com.example.engine

import com.example.data.model.GameState

object ConditionEvaluator {

    fun matches(conditions: Map<String, Any>, state: GameState, matureMode: Boolean = true): Boolean {
        if (conditions.isEmpty()) return true
        for ((key, rawValue) in conditions) {
            val passed = when (key) {
                "min_age" -> state.age >= rawValue.asInt()
                "max_age" -> state.age <= rawValue.asInt()
                "min_money" -> state.money >= rawValue.asDouble()
                "max_money" -> state.money <= rawValue.asDouble()
                "min_net_worth" -> state.calculateNetWorth() >= rawValue.asDouble()
                "min_health" -> state.health >= rawValue.asInt()
                "max_health" -> state.health <= rawValue.asInt()
                "min_happiness" -> state.happiness >= rawValue.asInt()
                "max_happiness" -> state.happiness <= rawValue.asInt()
                "min_smarts" -> state.smarts >= rawValue.asInt()
                "max_smarts" -> state.smarts <= rawValue.asInt()
                "min_looks" -> state.looks >= rawValue.asInt()
                "max_looks" -> state.looks <= rawValue.asInt()
                "min_karma" -> state.karma >= rawValue.asInt()
                "max_karma" -> state.karma <= rawValue.asInt()
                "min_fame" -> state.fame >= rawValue.asInt()
                "min_stress" -> state.stress >= rawValue.asInt()
                "max_stress" -> state.stress <= rawValue.asInt()
                "min_energy" -> state.energy >= rawValue.asInt()
                "education_level", "min_education" -> state.educationLevel >= rawValue.asInt()
                "has_job" -> (state.currentCareerId != null) == rawValue.asBool()
                "in_school" -> (state.currentEducationId != null) == rawValue.asBool()
                "in_jail" -> state.inJail == rawValue.asBool()
                "has_partner" -> state.hasPartner == rawValue.asBool()
                "married" -> state.isMarried == rawValue.asBool()
                "has_children" -> state.livingChildren.isNotEmpty() == rawValue.asBool()
                "min_children" -> state.livingChildren.size >= rawValue.asInt()
                "has_pet" -> state.pets.any { it.isAlive } == rawValue.asBool()
                "min_pets" -> state.pets.size >= rawValue.asInt()
                "min_assets" -> state.ownedAssets.size >= rawValue.asInt()
                "min_salary" -> state.salary >= rawValue.asDouble()
                "has_criminal_record" -> state.criminalRecord == rawValue.asBool()
                "no_criminal_record" -> if (rawValue.asBool()) !state.criminalRecord else true
                "has_disease" -> state.activeDiseases.isNotEmpty() == rawValue.asBool()
                "has_disease_id" -> state.activeDiseases.contains(rawValue.toString())
                "status_has" -> state.statuses.contains(rawValue.toString())
                "status_not" -> !state.statuses.contains(rawValue.toString())
                "major" -> state.major.equals(rawValue.toString(), ignoreCase = true)
                "min_heat" -> state.heat >= rawValue.asInt()
                "in_syndicate" -> state.inSyndicate == rawValue.asBool()
                "min_syndicate_rank" -> state.inSyndicate && state.syndicateRank >= rawValue.asInt()
                "min_spicy_subs" -> state.spicySubscribers >= rawValue.asInt().toLong()
                "min_hookups" -> state.hookupCount >= rawValue.asInt()
                "min_affairs" -> state.affairsCount >= rawValue.asInt()
                "mature_only" -> !rawValue.asBool() || (matureMode && state.age >= 18)
                else -> true
            }
            if (!passed) return false
        }
        return true
    }

    private fun Any.asInt(): Int = when (this) {
        is Number -> this.toInt()
        is String -> this.toDoubleOrNull()?.toInt() ?: 0
        else -> 0
    }

    private fun Any.asDouble(): Double = when (this) {
        is Number -> this.toDouble()
        is String -> this.toDoubleOrNull() ?: 0.0
        else -> 0.0
    }

    private fun Any.asBool(): Boolean = when (this) {
        is Boolean -> this
        is Number -> this.toInt() != 0
        is String -> this.equals("true", ignoreCase = true)
        else -> false
    }
}
