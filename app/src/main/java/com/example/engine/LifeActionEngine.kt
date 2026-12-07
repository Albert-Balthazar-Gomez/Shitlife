package com.example.engine

import com.example.data.model.ActivityDef
import com.example.data.model.AssetDef
import com.example.data.model.CareerDef
import com.example.data.model.CrimeDef
import com.example.data.model.EducationDef
import com.example.data.model.EffectSpec
import com.example.data.model.GameState
import com.example.data.model.ItemDef
import com.example.data.model.LifeLogEntry
import com.example.data.model.NpcPerson
import com.example.data.model.OwnedAsset
import com.example.data.model.OwnedItem
import com.example.data.model.OwnedPet
import com.example.data.model.PetDef
import com.example.data.model.RelationshipInteractionDef
import com.example.data.model.ShitLifeData
import com.example.data.model.StatDelta
import kotlin.math.max
import kotlin.math.roundToInt

class LifeActionEngine(private val lifeEngine: LifeEngine) {
    private val data: ShitLifeData get() = lifeEngine.data

    // ---------------- EDUCATION ----------------

    fun enrollEducation(state: GameState, edu: EducationDef, major: String?, useLoan: Boolean): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "You cannot enroll while in prison.")
        if (state.currentEducationId != null) return ActionOutcome(state, "You are already enrolled in school.")
        if (!ConditionEvaluator.matches(edu.requirements, state)) {
            return ActionOutcome(state, "You don't meet the academic or age requirements for ${edu.name}.")
        }
        val country = lifeEngine.countryFor(state.countryId)
        val rng = SeededRng(state.seed, state.rngStep)
        val scholarship = state.gpa >= 3.6 && state.smarts >= 78 && rng.nextBoolean(0.65)
        val tuition = if (scholarship) 0.0 else (edu.tuition * (country.collegeCost / 10000.0))

        var cash = state.money
        var loan = state.studentLoan
        if (!scholarship && tuition > 0) {
            if (useLoan || cash < tuition) {
                loan += tuition
            } else {
                cash -= tuition
            }
        }
        val msg = when {
            scholarship -> "Full-ride scholarship! Enrolled in ${edu.name}${major?.let { " ($it)" } ?: ""}."
            useLoan -> "Enrolled in ${edu.name} using student loans (${LifeEngine.formatMoney(tuition, country)}/yr)."
            else -> "Enrolled in ${edu.name}${major?.let { " studying $it" } ?: ""}!"
        }
        val next = state.copy(
            currentEducationId = edu.id,
            educationYearsCompleted = 0,
            major = major ?: state.major,
            money = cash,
            studentLoan = loan,
            rngStep = rng.step,
            lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Enrolled: ${edu.name}", msg, "career")).takeLast(160)
        )
        return ActionOutcome(lifeEngine.checkAchievementsAndBucketList(next), msg, majorHaptic = true)
    }

    fun studyHarder(state: GameState): ActionOutcome {
        if (state.currentEducationId == null) return ActionOutcome(state, "You aren't currently in school.")
        val res = EffectApplier.apply(state, EffectSpec(smarts = 5, grades = 6, stress = 4, energy = -6), data)
        val next = res.state.copy(
            lifeLog = (res.state.lifeLog + LifeLogEntry(state.age, "Hit the Books", "Your GPA rose to ${"%.2f".format(res.state.gpa)}.", "career")).takeLast(160)
        )
        return ActionOutcome(next, "Studied hard! GPA: ${"%.2f".format(next.gpa)}", res.deltas)
    }

    fun joinExtracurricular(state: GameState, extraId: String): ActionOutcome {
        if (state.currentEducationId == null) return ActionOutcome(state, "Must be enrolled in school.")
        if (state.extracurriculars.contains(extraId)) return ActionOutcome(state, "Already joined this activity.")
        val def = data.meta.extracurriculars.firstOrNull { it.id == extraId } ?: return ActionOutcome(state, "Unknown club.")
        val res = EffectApplier.apply(state, def.effects, data)
        val next = res.state.copy(
            extracurriculars = res.state.extracurriculars + extraId,
            lifeLog = (res.state.lifeLog + LifeLogEntry(state.age, "Joined ${def.name}", "You joined ${def.name} at school.", "life")).takeLast(160)
        )
        return ActionOutcome(next, "Joined ${def.name}!", res.deltas)
    }

    fun cheatOnExam(state: GameState): ActionOutcome {
        if (state.currentEducationId == null) return ActionOutcome(state, "You aren't in school.")
        val rng = SeededRng(state.seed, state.rngStep)
        val caught = rng.nextDouble() > (0.35 + state.smarts / 200.0)
        val effect = if (caught) {
            EffectSpec(grades = -15, karma = -10, stress = 14, happiness = -8)
        } else {
            EffectSpec(grades = 10, karma = -5, happiness = 5)
        }
        val res = EffectApplier.apply(state.copy(rngStep = rng.step), effect, data)
        val msg = if (caught) "Caught cheating! Your GPA tanked and the dean put you on probation." else "Pulled off the exam cheat cleanly! GPA boosted."
        val next = res.state.copy(lifeLog = (res.state.lifeLog + LifeLogEntry(state.age, "Exam Cheat", msg, "career")).takeLast(160))
        return ActionOutcome(next, msg, res.deltas, majorHaptic = caught)
    }

    fun dropOutOfSchool(state: GameState): ActionOutcome {
        if (state.currentEducationId == null) return ActionOutcome(state, "You aren't in school.")
        if (state.age < 16) return ActionOutcome(state, "You must be at least 16 to drop out.")
        val next = state.copy(
            currentEducationId = null,
            extracurriculars = emptyList(),
            stress = (state.stress - 12).coerceAtLeast(0),
            happiness = (state.happiness + 4).coerceAtMost(100),
            lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Dropped Out", "You walked out of school forever. Time to hustle.", "career")).takeLast(160)
        )
        return ActionOutcome(next, "Dropped out of school.", majorHaptic = true)
    }

    // ---------------- CAREERS ----------------

    fun applyForCareer(state: GameState, career: CareerDef, asSideHustle: Boolean = false): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "Cannot hold a job while incarcerated.")
        if (!ConditionEvaluator.matches(career.requirements, state)) {
            return ActionOutcome(state, "Application rejected for ${career.name}: requirements not met.")
        }
        val country = lifeEngine.countryFor(state.countryId)
        val baseSalary = (career.salaryCurve.firstOrNull() ?: 22000.0) * country.salaryScale

        if (asSideHustle && career.partTime) {
            val next = state.copy(
                sideHustleId = career.id,
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Side Hustle Started", "Started freelancing as ${career.name} on the side.", "career")).takeLast(160)
            )
            return ActionOutcome(next, "Started side hustle: ${career.name}!")
        }

        // Add boss & coworker NPCs if missing
        val rng = SeededRng(state.seed, state.rngStep)
        val rels = state.relationships.toMutableList()
        if (rels.none { it.role == "boss" && it.isAlive }) {
            val g = rng.pick(data.meta.genders)
            rels += NpcPerson("npc_boss_${state.age}", "${lifeEngine.pickFirstName(rng, g)} ${rng.pick(data.names.last)}", "boss", g, rng.nextInt(32, 62), rng.nextInt(40, 75), true, 80)
        }
        if (rels.none { it.role == "coworker" && it.isAlive }) {
            val g = rng.pick(data.meta.genders)
            rels += NpcPerson("npc_cw_${state.age}", "${lifeEngine.pickFirstName(rng, g)} ${rng.pick(data.names.last)}", "coworker", g, rng.nextInt(20, 52), rng.nextInt(45, 80), true, 55)
        }

        val title = career.promotionPath.firstOrNull() ?: career.name
        val msg = "Hired as $title (${career.name}) at ${LifeEngine.formatMoney(baseSalary, country)}/yr!"
        val next = state.copy(
            currentCareerId = career.id,
            careerRank = 0,
            jobPerformance = 65,
            salary = baseSalary,
            yearsInCareer = 0,
            isRetired = false,
            relationships = rels,
            rngStep = rng.step,
            lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Hired: $title", msg, "career")).takeLast(160)
        )
        return ActionOutcome(lifeEngine.checkAchievementsAndBucketList(next), msg, majorHaptic = true)
    }

    fun workHarder(state: GameState): ActionOutcome {
        if (state.currentCareerId == null) return ActionOutcome(state, "You don't have a job yet.")
        val res = EffectApplier.apply(state, EffectSpec(jobPerformance = 10, stress = 6, energy = -8), data)
        val next = res.state.copy(
            lifeLog = (res.state.lifeLog + LifeLogEntry(state.age, "Put In Extra Hours", "Job performance climbed to ${res.state.jobPerformance}%.", "career")).takeLast(160)
        )
        return ActionOutcome(next, "Worked overtime! Performance: ${next.jobPerformance}%", res.deltas)
    }

    fun askForRaise(state: GameState): ActionOutcome {
        val careerId = state.currentCareerId ?: return ActionOutcome(state, "You are unemployed.")
        val career = data.careers.firstOrNull { it.id == careerId } ?: return ActionOutcome(state, "Career not found.")
        val rng = SeededRng(state.seed, state.rngStep)
        val country = lifeEngine.countryFor(state.countryId)
        val bossRel = state.relationships.firstOrNull { it.role == "boss" && it.isAlive }?.relationship ?: 55
        val chance = ((state.jobPerformance + bossRel) / 235.0).coerceIn(0.12, 0.85)

        return if (rng.nextBoolean(chance)) {
            val nextRank = (state.careerRank + 1).coerceAtMost(career.promotionPath.lastIndex)
            val promoted = nextRank > state.careerRank
            val nextSalary = if (promoted) {
                max(state.salary * 1.12, career.salaryCurve[nextRank] * country.salaryScale)
            } else {
                state.salary * 1.07
            }
            val msg = if (promoted) {
                "Promoted to ${career.promotionPath[nextRank]}! New salary: ${LifeEngine.formatMoney(nextSalary, country)}/yr."
            } else {
                "Raise approved! New salary: ${LifeEngine.formatMoney(nextSalary, country)}/yr."
            }
            val next = state.copy(
                careerRank = nextRank,
                salary = nextSalary,
                happiness = (state.happiness + 10).coerceAtMost(100),
                rngStep = rng.step,
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Payday Upgrade", msg, "career")).takeLast(160)
            )
            ActionOutcome(lifeEngine.checkAchievementsAndBucketList(next), msg, listOf(StatDelta("happiness", "Happiness", 10)), majorHaptic = true)
        } else {
            val next = state.copy(
                stress = (state.stress + 6).coerceAtMost(100),
                jobPerformance = (state.jobPerformance - 5).coerceAtLeast(0),
                rngStep = rng.step,
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Raise Denied", "Your boss laughed and offered a branded water bottle instead.", "career")).takeLast(160)
            )
            ActionOutcome(next, "Raise denied. Try boosting your job performance first.")
        }
    }

    fun quitJob(state: GameState, retire: Boolean = false): ActionOutcome {
        if (state.currentCareerId == null) return ActionOutcome(state, "You don't have a job to leave.")
        if (retire && state.age < 55) return ActionOutcome(state, "You need to be at least 55 to claim retirement pension.")
        val msg = if (retire) "Retired! You'll now collect an annual pension." else "Quit your job. Freedom tastes mildly terrifying."
        val next = state.copy(
            currentCareerId = null,
            careerRank = 0,
            salary = 0.0,
            yearsInCareer = 0,
            isRetired = retire,
            stress = (state.stress - 14).coerceAtLeast(0),
            happiness = (state.happiness + 6).coerceAtMost(100),
            lifeLog = (state.lifeLog + LifeLogEntry(state.age, if (retire) "Retired!" else "Quit Job", msg, "career")).takeLast(160)
        )
        return ActionOutcome(next, msg, majorHaptic = true)
    }

    // ---------------- RELATIONSHIPS ----------------

    fun interactWithNpc(state: GameState, npcId: String, interaction: RelationshipInteractionDef): ActionOutcome {
        val npc = state.relationships.firstOrNull { it.id == npcId && it.isAlive }
            ?: return ActionOutcome(state, "Person not found.")
        if (state.age < interaction.minAge) {
            return ActionOutcome(state, "You must be at least ${interaction.minAge} for ${interaction.label}.")
        }
        val country = lifeEngine.countryFor(state.countryId)
        val localCost = LifeEngine.localPrice(interaction.cost, country)
        if (state.money < localCost) {
            return ActionOutcome(state, "Not enough cash (${LifeEngine.formatMoney(localCost, country)} required) for ${interaction.label}.")
        }

        val rng = SeededRng(state.seed, state.rngStep)
        var working = state.copy(money = state.money - localCost, rngStep = rng.step)
        val res = EffectApplier.apply(working, interaction.effects, data)
        working = res.state
        val deltas = res.deltas.toMutableList()
        var msg = "${interaction.label} with ${npc.name}."
        var major = false

        val updatedRels = working.relationships.toMutableList()
        val idx = updatedRels.indexOfFirst { it.id == npcId }

        when (interaction.type) {
            "ask_money" -> {
                if (npc.wealth < 25) {
                    msg = "${npc.name} is broke too and has nothing to spare."
                } else {
                    val success = npc.relationship >= 55 && rng.nextBoolean(0.45)
                    if (success) {
                        val gift = (npc.wealth * rng.nextInt(1, 4)).toDouble().coerceAtLeast(10.0) * country.costOfLiving
                        working = working.copy(money = working.money + gift, totalMoneyEarned = working.totalMoneyEarned + gift)
                        deltas += StatDelta("money", "Cash", gift.roundToInt(), gift)
                        msg = "${npc.name} reluctantly handed you ${LifeEngine.formatMoney(gift, country)}."
                    } else {
                        msg = "${npc.name} told you to get a job."
                    }
                }
                updatedRels[idx] = npc.copy(relationship = (npc.relationship - 14).coerceIn(0, 100))
            }
            "propose" -> {
                if (npc.relationship >= 65 && rng.nextBoolean(0.82)) {
                    updatedRels[idx] = npc.copy(role = "spouse", relationship = (npc.relationship + 20).coerceAtMost(100))
                    val becameRoyal = npc.isRoyal && country.monarchy && !working.isRoyal
                    if (becameRoyal) {
                        val title = country.royalTitles.firstOrNull() ?: "Royal Consort"
                        working = working.copy(royalRank = 0, royalRespect = 72, fame = (working.fame + 45).coerceAtMost(100))
                        msg = "ROYAL WEDDING! You married ${npc.name} and became $title!"
                    } else {
                        msg = "They said YES! You and ${npc.name} got married!"
                    }
                    major = true
                } else {
                    updatedRels[idx] = npc.copy(relationship = (npc.relationship - 20).coerceAtLeast(0))
                    working = working.copy(happiness = (working.happiness - 15).coerceAtLeast(0))
                    msg = "${npc.name} rejected your proposal awkwardly."
                    major = true
                }
            }
            "break_up" -> {
                updatedRels[idx] = npc.copy(role = "ex", relationship = (npc.relationship - 35).coerceAtLeast(5))
                msg = "You broke up with ${npc.name}."
                major = true
            }
            "divorce" -> {
                val splitPenalty = (working.money * 0.25).coerceAtLeast(0.0)
                working = working.copy(money = working.money - splitPenalty)
                updatedRels[idx] = npc.copy(role = "ex", relationship = (npc.relationship - 45).coerceAtLeast(0))
                msg = "Divorced ${npc.name}. Settlement cost ${LifeEngine.formatMoney(splitPenalty, country)}."
                major = true
            }
            "have_child" -> {
                if (working.isSterilized) {
                    return ActionOutcome(state, "You are sterilized! Reverse it in Activities -> Fertility Clinic first.")
                }
                if (working.statuses.contains("pregnant") || working.partnerPregnant) {
                    return ActionOutcome(state, "A baby is already on the way!")
                }
                if (working.gender == "Female") {
                    working = working.copy(statuses = working.statuses + "pregnant", pregnantByName = npc.name)
                    msg = "Congrats! You are pregnant with ${npc.name}'s baby—due next year!"
                } else {
                    working = working.copy(partnerPregnant = true, pregnantPartnerId = npc.id, pregnantPartnerName = npc.name)
                    msg = "Congrats! You impregnated ${npc.name}—baby due next year!"
                }
                updatedRels[idx] = npc.copy(relationship = (npc.relationship + 10).coerceAtMost(100))
                major = true
            }
            "adopt" -> {
                val babyGender = rng.pick(data.meta.genders)
                val babyName = "${lifeEngine.pickFirstName(rng, babyGender)} ${working.lastName}"
                val baby = NpcPerson(
                    id = "npc_adopt_${working.age}_${rng.nextInt(9999)}",
                    name = babyName,
                    role = "child",
                    gender = babyGender,
                    age = rng.nextInt(0, 6),
                    relationship = 85,
                    isAlive = true,
                    isAdopted = true,
                    looks = rng.nextInt(45, 92)
                )
                updatedRels += baby
                msg = "You adopted $babyName! Welcome home."
                major = true
            }
            "disown" -> {
                updatedRels.removeAt(idx)
                msg = "You cut all ties with ${npc.name}."
                major = true
            }
            else -> {
                val newRel = (npc.relationship + interaction.relationshipDelta).coerceIn(0, 100)
                updatedRels[idx] = npc.copy(relationship = newRel)
                msg = "${interaction.label} with ${npc.name} (Bond: $newRel%)."
            }
        }

        val finalState = lifeEngine.checkAchievementsAndBucketList(
            working.copy(
                relationships = updatedRels,
                rngStep = rng.step,
                lifeLog = (working.lifeLog + LifeLogEntry(working.age, interaction.label, msg, "love")).takeLast(160)
            )
        )
        return ActionOutcome(finalState, msg, deltas, majorHaptic = major)
    }

    fun meetSomeoneNew(state: GameState, asPartner: Boolean): ActionOutcome {
        if (asPartner && state.age < 14) return ActionOutcome(state, "Too young to date.")
        if (asPartner && state.hasPartner) return ActionOutcome(state, "You already have a partner! Break up first.")
        val rng = SeededRng(state.seed, state.rngStep)
        val country = lifeEngine.countryFor(state.countryId)
        val g = when {
            !asPartner -> rng.pick(data.meta.genders)
            state.orientation == "Straight" && state.gender == "Male" -> "Female"
            state.orientation == "Straight" && state.gender == "Female" -> "Male"
            state.orientation == "Gay" -> state.gender
            else -> rng.pick(data.meta.genders)
        }
        val isRoyalDate = asPartner && country.monarchy && state.age >= 18 && rng.nextBoolean(0.08 + state.fame / 500.0)
        val fullName = if (isRoyalDate) {
            val title = country.royalTitles.firstOrNull() ?: "Royal"
            "$title ${lifeEngine.pickFirstName(rng, g)} ${rng.pick(data.names.last)}"
        } else {
            "${lifeEngine.pickFirstName(rng, g)} ${rng.pick(data.names.last)}"
        }
        val ageSpread = max(14, state.age + rng.nextInt(-4, 5))
        val npc = NpcPerson(
            id = "npc_${if (asPartner) "partner" else "friend"}_${state.age}_${rng.nextInt(9999)}",
            name = fullName,
            role = if (asPartner) "partner" else "friend",
            gender = g,
            age = ageSpread,
            relationship = rng.nextInt(55, 85),
            isAlive = true,
            wealth = if (isRoyalDate) rng.nextInt(90, 100) else rng.nextInt(25, 95),
            looks = rng.nextInt(40, 96),
            isRoyal = isRoyalDate
        )
        val msg = when {
            isRoyalDate -> "ROYAL ROMANCE! You started dating $fullName (Age $ageSpread)!"
            asPartner -> "You started dating $fullName (Age $ageSpread)!"
            else -> "You became friends with $fullName!"
        }
        val next = state.copy(
            relationships = state.relationships + npc,
            happiness = (state.happiness + 8).coerceAtMost(100),
            rngStep = rng.step,
            lifeLog = (state.lifeLog + LifeLogEntry(state.age, if (asPartner) "New Partner" else "New Friend", msg, "love")).takeLast(160)
        )
        return ActionOutcome(next, msg, listOf(StatDelta("happiness", "Happiness", 8)), majorHaptic = asPartner)
    }

    // ---------------- ACTIVITIES & MEDICAL ----------------

    fun performActivity(state: GameState, activity: ActivityDef, targetCountryId: String? = null): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "You cannot do ${activity.name} from a prison cell.")
        if (state.age !in activity.ageMin..activity.ageMax) {
            return ActionOutcome(state, "${activity.name} requires age ${activity.ageMin}–${activity.ageMax}.")
        }
        val country = lifeEngine.countryFor(state.countryId)
        val baseLocalCost = LifeEngine.localPrice(activity.cost, country)
        val effectiveCost = if (activity.category == "Medical" && state.hasHealthInsurance) {
            baseLocalCost * 0.25
        } else baseLocalCost
        if (state.money < effectiveCost) {
            return ActionOutcome(state, "Not enough cash (${LifeEngine.formatMoney(effectiveCost, country)} required).")
        }

        if (activity.id == "side_hustle_gig" && state.energy < 22) {
            return ActionOutcome(state, "Too exhausted for another shop shift this year! Age up to recover energy.")
        }
        if (activity.id == "brand_deal" && (state.socialMediaFollowers < 10000 && state.fame < 25)) {
            return ActionOutcome(state, "Need at least 10,000 followers or 25 Fame for brand sponsorships.")
        }
        if (activity.id == "brand_deal" && state.energy < 20) {
            return ActionOutcome(state, "Too exhausted to shoot another sponsorship this year.")
        }
        if (activity.id == "heirloom_hunt") {
            if (state.isHomeless) {
                return ActionOutcome(state, "You are homeless — you don't have an attic to search!")
            }
            if (state.heirloomClaimedAge >= 0 && (state.age - state.heirloomClaimedAge) < 5) {
                val wait = 5 - (state.age - state.heirloomClaimedAge)
                return ActionOutcome(state, "Nothing left in the attic! Check again in $wait year(s).")
            }
        }

        val rng = SeededRng(state.seed, state.rngStep)
        var working = state.copy(money = state.money - effectiveCost, rngStep = rng.step)
        val res = EffectApplier.apply(working, activity.effects, data)
        working = res.state
        val deltas = res.deltas.toMutableList()
        if (effectiveCost > 0) {
            deltas += StatDelta("money", "Cash", -effectiveCost.roundToInt(), -effectiveCost)
        }
        var msg = if (activity.id == "side_hustle_gig") {
            val earned = activity.effects.money * country.salaryScale
            "Worked an exhausting local shop shift and earned ${LifeEngine.formatMoney(earned, country)}."
        } else {
            "Completed: ${activity.name}."
        }
        var major = false

        when (activity.id) {
            "doctor_visit" -> {
                if (working.activeDiseases.isNotEmpty()) {
                    val diseaseId = working.activeDiseases.first()
                    val def = data.diseases.firstOrNull { it.id == diseaseId }
                    if (def != null && rng.nextBoolean(def.cureChance)) {
                        working = working.copy(
                            activeDiseases = working.activeDiseases - diseaseId,
                            statuses = (working.statuses + "cured_disease").distinct()
                        )
                        msg = "The doctor cured your ${def.name}!"
                        major = true
                    } else if (def != null) {
                        msg = "The doctor treated your ${def.name}, but it persists. Try again."
                    }
                } else {
                    msg = "Clean checkup at the clinic! Health improved."
                }
            }
            "therapy" -> {
                val mental = working.activeDiseases.firstOrNull { id ->
                    data.diseases.firstOrNull { it.id == id }?.category == "Mental"
                }
                if (mental != null && rng.nextBoolean(0.65)) {
                    val name = data.diseases.firstOrNull { it.id == mental }?.name ?: mental
                    working = working.copy(activeDiseases = working.activeDiseases - mental)
                    msg = "Breakthrough in therapy! You recovered from $name."
                    major = true
                } else {
                    msg = "Great therapy session. Stress down, mood up."
                }
            }
            "rehab" -> {
                val addictions = working.activeDiseases.filter { id ->
                    data.diseases.firstOrNull { it.id == id }?.category == "Addiction"
                }
                if (addictions.isNotEmpty()) {
                    working = working.copy(activeDiseases = working.activeDiseases - addictions.toSet())
                    msg = "Completed rehab! Cleared ${addictions.size} addiction(s)."
                    major = true
                } else {
                    msg = "Completed a wellness detox retreat."
                }
            }
            "plastic_botox", "plastic_nose", "plastic_lipo" -> {
                val botchChance = if (activity.id == "plastic_botox") 0.08 else 0.16
                if (rng.nextBoolean(botchChance)) {
                    working = working.copy(
                        looks = (working.looks - 22).coerceAtLeast(0),
                        health = (working.health - 12).coerceAtLeast(1),
                        happiness = (working.happiness - 14).coerceAtLeast(0),
                        statuses = (working.statuses + "plastic_surgery_risk").distinct()
                    )
                    msg = "BOTCHED SURGERY! Looks and health took a brutal hit."
                    major = true
                } else {
                    msg = "${activity.name} went flawlessly! Looking sharp."
                    major = true
                }
            }
            "casino_blackjack", "casino_highroller", "horse_racing" -> {
                val luckyBonus = if (working.traitIds.contains("lucky")) 0.08 else 0.0
                val winProb = if (activity.id == "horse_racing") 0.34 + luckyBonus else 0.45 + luckyBonus
                val mult = if (activity.id == "horse_racing") 3.0 else 2.0
                if (rng.nextBoolean(winProb)) {
                    val won = effectiveCost * mult
                    working = working.copy(money = working.money + won, totalMoneyEarned = working.totalMoneyEarned + won)
                    deltas += StatDelta("money", "Winnings", won.roundToInt(), won)
                    msg = "JACKPOT! Won ${LifeEngine.formatMoney(won, country)} at ${activity.name}!"
                    major = true
                } else {
                    msg = "House wins. Lost ${LifeEngine.formatMoney(effectiveCost, country)}."
                    if (rng.nextBoolean(0.08) && !working.activeDiseases.contains("gambling_addiction")) {
                        working = working.copy(activeDiseases = working.activeDiseases + "gambling_addiction")
                        msg += " Warning: Developed a Gambling Addiction!"
                    }
                }
            }
            "lottery_ticket" -> {
                val roll = rng.nextDouble()
                when {
                    roll < 0.005 -> {
                        val prize = 2_000_000.0 * country.costOfLiving
                        working = working.copy(money = working.money + prize, happiness = 100, totalMoneyEarned = working.totalMoneyEarned + prize)
                        msg = "MEGA LOTTERY WINNER!! You just won ${LifeEngine.formatMoney(prize, country)}!!"
                        major = true
                    }
                    roll < 0.06 -> {
                        val prize = 1800.0 * country.costOfLiving
                        working = working.copy(money = working.money + prize, totalMoneyEarned = working.totalMoneyEarned + prize)
                        msg = "Matched 4 numbers! Won ${LifeEngine.formatMoney(prize, country)}."
                        major = true
                    }
                    else -> msg = "Not a winner. Better luck next ticket."
                }
            }
            "dating_app" -> {
                if (!working.hasPartner && rng.nextBoolean(0.75)) {
                    return meetSomeoneNew(working, asPartner = true)
                } else {
                    msg = "Swiped through 60 chaotic profiles. No match this round."
                }
            }
            "social_post", "livestream" -> {
                val viral = rng.nextBoolean(0.16 + working.looks / 420.0)
                val gain = if (viral) rng.nextInt(4000, 48000).toLong() else rng.nextInt(60, 950).toLong()
                val bonusFame = if (viral) 10 else 2
                working = working.copy(
                    socialMediaFollowers = working.socialMediaFollowers + gain,
                    socialMediaPosts = working.socialMediaPosts + 1,
                    fame = (working.fame + bonusFame).coerceAtMost(100)
                )
                msg = if (viral) "IT WENT VIRAL! +$gain followers and +$bonusFame Fame!" else "Posted content! +$gain new followers."
                major = viral
            }
            "brand_deal" -> {
                val bonus = (working.socialMediaFollowers * 0.03 * country.salaryScale).coerceAtMost(14000.0 * country.salaryScale)
                val base = activity.effects.money * country.salaryScale
                working = working.copy(money = working.money + bonus, totalMoneyEarned = working.totalMoneyEarned + bonus)
                msg = "Closed a brand deal for ${LifeEngine.formatMoney(base + bonus, country)}!"
                major = true
            }
            "organ_donor" -> {
                working = working.copy(organDonor = true)
                msg = "Registered as an Organ Donor! +10 Karma."
            }
            "birth_control" -> {
                val nextBc = !working.onBirthControl
                working = working.copy(onBirthControl = nextBc)
                msg = if (nextBc) "Started Birth Control (prevents almost all accidental pregnancies)." else "Stopped Birth Control."
            }
            "vasectomy" -> {
                val nextSterile = !working.isSterilized
                working = working.copy(isSterilized = nextSterile)
                msg = if (nextSterile) "Sterilization procedure complete. You can no longer conceive naturally." else "Sterilization reversed! Natural fertility restored."
                major = true
            }
            "fertility_ivf" -> {
                if (working.statuses.contains("pregnant") || working.partnerPregnant) {
                    return ActionOutcome(state, "A baby is already on the way!")
                }
                if (rng.nextBoolean(0.58)) {
                    working = working.copy(statuses = working.statuses + "pregnant", pregnantByName = "IVF Clinic")
                    msg = "IVF succeeded! You are pregnant and expecting a baby next year!"
                    major = true
                } else {
                    msg = "This IVF cycle did not take. You can try again."
                }
            }
            "surrogacy" -> {
                if (working.statuses.contains("pregnant") || working.partnerPregnant) {
                    return ActionOutcome(state, "A baby is already on the way!")
                }
                working = working.copy(partnerPregnant = true, pregnantPartnerName = "Surrogate")
                msg = "Surrogacy matched and confirmed! Your baby will arrive next year!"
                major = true
            }
            "drivers_license", "boating_license", "pilot_license" -> {
                val licenseName = when (activity.id) {
                    "drivers_license" -> "Driver's License"
                    "boating_license" -> "Boating License"
                    else -> "Pilot's License"
                }
                if (working.licenses.contains(licenseName)) {
                    return ActionOutcome(state, "You already hold a $licenseName!")
                }
                val passChance = (0.45 + working.smarts / 180.0).coerceIn(0.35, 0.96)
                if (rng.nextBoolean(passChance)) {
                    working = working.copy(licenses = working.licenses + licenseName)
                    msg = "Passed the exam! Earned your $licenseName."
                    major = true
                } else {
                    msg = "Failed the $licenseName test. Study up and retake it!"
                }
            }
            "hobby_martial" -> {
                val belts = listOf("White", "Yellow", "Green", "Blue", "Brown", "Black Belt")
                val nextLevel = (working.martialArtsLevel + 1).coerceAtMost(belts.size)
                working = working.copy(martialArtsLevel = nextLevel)
                val beltLabel = belts[(nextLevel - 1).coerceIn(0, belts.lastIndex)]
                msg = "Trained at the dojo! Current rank: $beltLabel."
                major = nextLevel == belts.size
            }
            "heirloom_hunt" -> {
                val picked = rng.pickWeighted(data.heirlooms) { it.weight }
                if (picked != null) {
                    val heirloomItem = OwnedItem(
                        instanceId = "hl_${working.age}_${rng.nextInt(99999)}",
                        defId = picked.id,
                        name = "${picked.name} (${picked.rarity})",
                        type = "Heirloom",
                        value = picked.value * country.costOfLiving
                    )
                    working = working.copy(
                        heirloomClaimedAge = working.age,
                        ownedItems = working.ownedItems + heirloomItem,
                        happiness = (working.happiness + 8).coerceAtMost(100)
                    )
                    msg = "ATTIC HEIRLOOM FOUND: ${picked.name} [${picked.rarity}] worth ${LifeEngine.formatMoney(heirloomItem.value, country)}!"
                    major = true
                }
            }
            "emigrate" -> {
                val dest = data.countries.firstOrNull { it.id == targetCountryId }
                    ?: rng.pick(data.countries.filter { it.id != working.countryId })
                working = working.copy(
                    countryId = dest.id,
                    currentCareerId = null,
                    salary = 0.0,
                    politicalOfficeId = null,
                    politicalYearsLeft = 0,
                    rentedAssetId = null,
                    statuses = (working.statuses + "emigrated").distinct()
                )
                msg = "Emigrated to ${dest.name} (${dest.currency})! Your net worth converted cleanly at local FX rates."
                major = true
            }
        }

        val finalState = lifeEngine.checkAchievementsAndBucketList(
            working.copy(
                rngStep = rng.step,
                lifeLog = (working.lifeLog + LifeLogEntry(working.age, activity.name, msg, "life")).takeLast(160)
            )
        )
        return ActionOutcome(finalState, msg, deltas, majorHaptic = major)
    }

    // ---------------- CRIME & JUSTICE ----------------

    fun commitCrime(state: GameState, crime: CrimeDef): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "You're already behind bars!")
        if (!ConditionEvaluator.matches(crime.requirements, state)) {
            return ActionOutcome(state, "You don't meet the requirements for ${crime.name}.")
        }
        val rng = SeededRng(state.seed, state.rngStep)
        val country = lifeEngine.countryFor(state.countryId)
        val traitBoost = if (state.traitIds.contains("street_smart") || state.traitIds.contains("kleptomaniac")) 0.08 else 0.0
        val talentBoost = if (state.specialTalent == "Crime") 0.09 else 0.0
        val syndicateBoost = if (state.inSyndicate) 0.06 else 0.0
        val gearBoost = (if (state.ownedItems.any { it.defId == "police_scanner" }) 0.06 else 0.0) +
            (if (state.ownedItems.any { it.defId == "armored_van" }) 0.05 else 0.0)
        val heatPenalty = if (state.heat >= 60) -0.09 else 0.0
        val chance = (crime.baseSuccess + (state.smarts - 50) / 300.0 + traitBoost + talentBoost + syndicateBoost + gearBoost + heatPenalty).coerceIn(0.08, 0.92)

        return if (rng.nextBoolean(chance)) {
            val rawLoot = rng.nextInt(crime.payoutMin.roundToInt(), max(crime.payoutMin.roundToInt() + 1, crime.payoutMax.roundToInt())).toDouble()
            val payout = rawLoot * 0.65 * country.salaryScale
            val heatGain = crime.severity * 9
            val next = lifeEngine.checkAchievementsAndBucketList(
                state.copy(
                    money = state.money + payout,
                    totalMoneyEarned = state.totalMoneyEarned + payout,
                    karma = (state.karma - crime.severity * 4).coerceAtLeast(0),
                    happiness = (state.happiness + 6).coerceAtMost(100),
                    stress = (state.stress + 8).coerceAtMost(100),
                    heat = (state.heat + heatGain).coerceAtMost(100),
                    totalCrimesCommitted = state.totalCrimesCommitted + 1,
                    rngStep = rng.step,
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Crime Success: ${crime.name}", "Got away clean with ${LifeEngine.formatMoney(payout, country)}! (+$heatGain% Heat)", "crime")).takeLast(160)
                )
            )
            ActionOutcome(
                next,
                "Pulled off ${crime.name}! Scored ${LifeEngine.formatMoney(payout, country)} (+$heatGain% Heat).",
                listOf(StatDelta("money", "Loot", payout.roundToInt(), payout), StatDelta("karma", "Karma", -crime.severity * 4)),
                majorHaptic = true
            )
        } else {
            val strictness = (country.laws["prison_strictness"] as? Number)?.toDouble() ?: 1.0
            val years = max(1, (crime.jailYears * strictness).roundToInt())
            val localFine = LifeEngine.localPrice(crime.fine, country)
            val bail = localFine * 2.5
            val next = lifeEngine.checkAchievementsAndBucketList(
                state.copy(
                    money = state.money - localFine,
                    jailYearsLeft = years,
                    bailAmount = bail,
                    criminalRecord = true,
                    currentCareerId = null,
                    salary = 0.0,
                    heat = (state.heat + crime.severity * 5).coerceAtMost(100),
                    karma = (state.karma - crime.severity * 6).coerceAtLeast(0),
                    happiness = (state.happiness - 18).coerceAtLeast(0),
                    stress = (state.stress + 20).coerceAtMost(100),
                    totalCrimesCommitted = state.totalCrimesCommitted + 1,
                    rngStep = rng.step,
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "BUSTED: ${crime.name}", "Sentenced to $years year(s) in prison + ${LifeEngine.formatMoney(localFine, country)} fine.", "crime")).takeLast(160)
                )
            )
            ActionOutcome(next, "BUSTED! Sentenced to $years year(s) in prison + ${LifeEngine.formatMoney(localFine, country)} fine.", majorHaptic = true)
        }
    }

    fun prisonAction(state: GameState, action: String): ActionOutcome {
        if (!state.inJail) return ActionOutcome(state, "You are not in prison.")
        val rng = SeededRng(state.seed, state.rngStep)
        val country = lifeEngine.countryFor(state.countryId)
        return when (action) {
            "bail" -> {
                val bail = state.bailAmount.coerceAtLeast(LifeEngine.localPrice(2500.0, country))
                if (state.money < bail) return ActionOutcome(state, "Need ${LifeEngine.formatMoney(bail, country)} to post bail.")
                val next = state.copy(
                    money = state.money - bail,
                    jailYearsLeft = 0,
                    bailAmount = 0.0,
                    happiness = (state.happiness + 14).coerceAtMost(100),
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Posted Bail", "Paid ${LifeEngine.formatMoney(bail, country)} and walked free.", "crime")).takeLast(160)
                )
                ActionOutcome(next, "Posted bail and walked out!", majorHaptic = true)
            }
            "lawyer" -> {
                val fee = LifeEngine.localPrice(3500.0, country)
                if (state.money < fee) return ActionOutcome(state, "A defense appeal lawyer costs ${LifeEngine.formatMoney(fee, country)}.")
                val appealChance = if (state.prisonGangId == "library_lawyers") 0.68 else 0.45
                val won = rng.nextBoolean(appealChance)
                val nextJail = if (won) (state.jailYearsLeft / 2).coerceAtLeast(0) else state.jailYearsLeft
                val msg = if (won) "Appeal succeeded! Sentence cut to $nextJail year(s)." else "Appeal denied by the judge."
                val next = state.copy(
                    money = state.money - fee,
                    jailYearsLeft = nextJail,
                    prisonGangId = if (nextJail == 0) null else state.prisonGangId,
                    rngStep = rng.step,
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Legal Appeal", msg, "crime")).takeLast(160)
                )
                ActionOutcome(next, msg, majorHaptic = won)
            }
            "escape" -> {
                val chance = (0.22 + (state.smarts + state.health) / 500.0).coerceIn(0.15, 0.55)
                if (rng.nextBoolean(chance)) {
                    val next = lifeEngine.checkAchievementsAndBucketList(
                        state.copy(
                            jailYearsLeft = 0,
                            statuses = (state.statuses + "escaped_convict").distinct(),
                            fame = (state.fame + 15).coerceAtMost(100),
                            happiness = (state.happiness + 20).coerceAtMost(100),
                            rngStep = rng.step,
                            lifeLog = (state.lifeLog + LifeLogEntry(state.age, "PRISON BREAK!", "You escaped over the razor-wire fence and vanished!", "crime")).takeLast(160)
                        )
                    )
                    ActionOutcome(next, "PRISON BREAK SUCCESS! You are on the run!", majorHaptic = true)
                } else {
                    val next = state.copy(
                        jailYearsLeft = state.jailYearsLeft + 3,
                        health = (state.health - 15).coerceAtLeast(5),
                        rngStep = rng.step,
                        lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Escape Failed", "Caught by searchlights! +3 years added to sentence.", "crime")).takeLast(160)
                    )
                    ActionOutcome(next, "Caught escaping! +3 years added to sentence.", majorHaptic = true)
                }
            }
            else -> ActionOutcome(state, "Unknown prison action.")
        }
    }

    // ---------------- ASSETS, ITEMS & PETS ----------------

    fun buyItem(state: GameState, item: ItemDef): ActionOutcome {
        val country = lifeEngine.countryFor(state.countryId)
        val price = LifeEngine.localPrice(item.price, country)
        if (state.money < price) return ActionOutcome(state, "Not enough cash (${LifeEngine.formatMoney(price, country)}) for ${item.name}.")
        val rng = SeededRng(state.seed, state.rngStep)
        val working = state.copy(money = state.money - price, rngStep = rng.step)
        val res = EffectApplier.apply(working, item.effects, data)
        val owned = OwnedItem("item_${state.age}_${rng.nextInt(99999)}", item.id, item.name, item.type, price * 0.7)
        val next = res.state.copy(
            ownedItems = res.state.ownedItems + owned,
            lifeLog = (res.state.lifeLog + LifeLogEntry(state.age, "Bought ${item.name}", "Purchased ${item.name} for ${LifeEngine.formatMoney(price, country)}.", "money")).takeLast(160)
        )
        return ActionOutcome(next, "Bought ${item.name}!", res.deltas)
    }

    fun buyAsset(state: GameState, asset: AssetDef, useMortgage: Boolean): ActionOutcome {
        val country = lifeEngine.countryFor(state.countryId)
        val rng = SeededRng(state.seed, state.rngStep)
        val localPrice = LifeEngine.localPrice(asset.price, country)
        val downPayment = if (useMortgage && asset.mortgageEligible) localPrice * 0.20 else localPrice
        val mortgage = if (useMortgage && asset.mortgageEligible) localPrice * 0.80 else 0.0
        if (useMortgage && state.creditScore < 580) {
            return ActionOutcome(state, "Mortgage denied! Credit score must be 580+ (yours: ${state.creditScore}).")
        }
        if (state.money < downPayment) {
            return ActionOutcome(state, "Need ${LifeEngine.formatMoney(downPayment, country)} upfront.")
        }
        val owned = OwnedAsset(
            instanceId = "ast_${state.age}_${rng.nextInt(99999)}",
            defId = asset.id,
            name = asset.name,
            category = asset.category,
            purchasePrice = localPrice,
            currentValue = localPrice,
            condition = 100,
            mortgageRemaining = mortgage,
            isInsured = false
        )
        val msg = if (mortgage > 0) "Financed ${asset.name} with ${LifeEngine.formatMoney(downPayment, country)} down!" else "Bought ${asset.name} outright for ${LifeEngine.formatMoney(localPrice, country)}!"
        val next = lifeEngine.checkAchievementsAndBucketList(
            state.copy(
                money = state.money - downPayment,
                ownedAssets = state.ownedAssets + owned,
                happiness = (state.happiness + 10).coerceAtMost(100),
                rngStep = rng.step,
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Acquired ${asset.name}", msg, "money")).takeLast(160)
            )
        )
        return ActionOutcome(next, msg, listOf(StatDelta("happiness", "Happiness", 10)), majorHaptic = true)
    }

    fun manageAsset(state: GameState, instanceId: String, action: String): ActionOutcome {
        val asset = state.ownedAssets.firstOrNull { it.instanceId == instanceId }
            ?: return ActionOutcome(state, "Asset not found.")
        val country = lifeEngine.countryFor(state.countryId)
        return when (action) {
            "sell" -> {
                val netProceeds = asset.currentValue - asset.mortgageRemaining
                val next = state.copy(
                    money = state.money + netProceeds,
                    ownedAssets = state.ownedAssets.filterNot { it.instanceId == instanceId },
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Sold ${asset.name}", "Netted ${LifeEngine.formatMoney(netProceeds, country)} after paying off mortgage.", "money")).takeLast(160)
                )
                ActionOutcome(next, "Sold ${asset.name} for ${LifeEngine.formatMoney(netProceeds, country)}!", majorHaptic = true)
            }
            "maintain" -> {
                val cost = (asset.purchasePrice * 0.03).coerceIn(LifeEngine.localPrice(120.0, country), LifeEngine.localPrice(15000.0, country))
                if (state.money < cost) return ActionOutcome(state, "Maintenance costs ${LifeEngine.formatMoney(cost, country)}.")
                val updated = state.ownedAssets.map { if (it.instanceId == instanceId) it.copy(condition = 100) else it }
                ActionOutcome(state.copy(money = state.money - cost, ownedAssets = updated), "Restored ${asset.name} to 100% condition.")
            }
            "insure" -> {
                val updated = state.ownedAssets.map { if (it.instanceId == instanceId) it.copy(isInsured = !it.isInsured) else it }
                val nowInsured = !asset.isInsured
                ActionOutcome(state.copy(ownedAssets = updated), if (nowInsured) "Insured ${asset.name}." else "Canceled insurance on ${asset.name}.")
            }
            else -> ActionOutcome(state, "Unknown asset action.")
        }
    }

    fun rentHome(state: GameState, asset: AssetDef): ActionOutcome {
        if (asset.rentMonthly <= 0) return ActionOutcome(state, "This property is not available to rent.")
        val country = lifeEngine.countryFor(state.countryId)
        val localRent = LifeEngine.localPrice(asset.rentMonthly, country)
        val next = state.copy(
            rentedAssetId = asset.id,
            happiness = (state.happiness + 4).coerceAtMost(100),
            lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Signed Lease", "Started renting ${asset.name} for ${LifeEngine.formatMoney(localRent, country)}/mo.", "money")).takeLast(160)
        )
        return ActionOutcome(next, "Now renting ${asset.name} at ${LifeEngine.formatMoney(localRent, country)}/mo!")
    }

    fun adoptPet(state: GameState, petDef: PetDef, customName: String? = null): ActionOutcome {
        val country = lifeEngine.countryFor(state.countryId)
        val price = LifeEngine.localPrice(petDef.price, country)
        if (state.money < price) return ActionOutcome(state, "Not enough cash (${LifeEngine.formatMoney(price, country)}) to adopt ${petDef.name}.")
        val rng = SeededRng(state.seed, state.rngStep)
        val petName = customName?.takeIf { it.isNotBlank() } ?: rng.pick(data.names.first.neutral)
        val working = state.copy(money = state.money - price, rngStep = rng.step)
        val res = EffectApplier.apply(working, petDef.effects, data)
        val pet = OwnedPet(
            id = "pet_${state.age}_${rng.nextInt(9999)}",
            defId = petDef.id,
            name = petName,
            species = petDef.species,
            age = 0,
            maxLifespan = petDef.lifespan
        )
        val next = lifeEngine.checkAchievementsAndBucketList(
            res.state.copy(
                pets = res.state.pets + pet,
                lifeLog = (res.state.lifeLog + LifeLogEntry(state.age, "Adopted $petName", "Welcomed ${petDef.name} ($petName) home!", "life")).takeLast(160)
            )
        )
        return ActionOutcome(next, "Adopted $petName the ${petDef.name}!", res.deltas, majorHaptic = true)
    }

    fun petAction(state: GameState, petId: String, action: String): ActionOutcome {
        val pet = state.pets.firstOrNull { it.id == petId && it.isAlive } ?: return ActionOutcome(state, "Pet not found.")
        val country = lifeEngine.countryFor(state.countryId)
        return when (action) {
            "feed", "play", "train" -> {
                val updated = state.pets.map {
                    if (it.id == petId) it.copy(
                        happiness = (it.happiness + 12).coerceAtMost(100),
                        health = (it.health + 5).coerceAtMost(100)
                    ) else it
                }
                ActionOutcome(
                    state.copy(pets = updated, happiness = (state.happiness + 4).coerceAtMost(100), stress = (state.stress - 4).coerceAtLeast(0)),
                    "Bonded with ${pet.name} ($action)!",
                    listOf(StatDelta("happiness", "Happiness", 4))
                )
            }
            "vet" -> {
                val fee = LifeEngine.localPrice(220.0, country)
                if (state.money < fee) return ActionOutcome(state, "Vet visit costs ${LifeEngine.formatMoney(fee, country)}.")
                val updated = state.pets.map { if (it.id == petId) it.copy(health = 100) else it }
                ActionOutcome(state.copy(money = state.money - fee, pets = updated), "${pet.name} got a full vet checkup (100% health)!")
            }
            "abandon" -> {
                val next = state.copy(
                    pets = state.pets.filterNot { it.id == petId },
                    karma = (state.karma - 18).coerceAtLeast(0),
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Surrendered ${pet.name}", "You gave up ${pet.name}. Karma took a brutal hit.", "life")).takeLast(160)
                )
                ActionOutcome(next, "Surrendered ${pet.name}. -18 Karma.")
            }
            else -> ActionOutcome(state, "Unknown pet action.")
        }
    }

    // ---------------- FINANCE & MARKETS ----------------

    fun transferSavings(state: GameState, amount: Double, deposit: Boolean): ActionOutcome {
        if (amount <= 0) return ActionOutcome(state, "Enter a positive amount.")
        val country = lifeEngine.countryFor(state.countryId)
        return if (deposit) {
            if (state.money < amount) return ActionOutcome(state, "Not enough cash.")
            ActionOutcome(state.copy(money = state.money - amount, bankSavings = state.bankSavings + amount), "Deposited ${LifeEngine.formatMoney(amount, country)} into savings.")
        } else {
            if (state.bankSavings < amount) return ActionOutcome(state, "Not enough in savings.")
            ActionOutcome(state.copy(money = state.money + amount, bankSavings = state.bankSavings - amount), "Withdrew ${LifeEngine.formatMoney(amount, country)} from savings.")
        }
    }

    fun tradeMarket(state: GameState, ticker: String, isCrypto: Boolean, dollarAmount: Double, buy: Boolean): ActionOutcome {
        val price = state.marketPrices[ticker] ?: return ActionOutcome(state, "Ticker unavailable.")
        if (dollarAmount <= 0) return ActionOutcome(state, "Invalid amount.")
        val country = lifeEngine.countryFor(state.countryId)
        val holdings = (if (isCrypto) state.cryptoOwned else state.stocksOwned).toMutableMap()
        val currentQty = holdings[ticker] ?: 0.0

        return if (buy) {
            if (state.money < dollarAmount) return ActionOutcome(state, "Insufficient cash.")
            val shares = dollarAmount / price
            holdings[ticker] = currentQty + shares
            val next = if (isCrypto) state.copy(money = state.money - dollarAmount, cryptoOwned = holdings)
            else state.copy(money = state.money - dollarAmount, stocksOwned = holdings)
            ActionOutcome(next, "Bought ${"%.3f".format(shares)} $ticker (${LifeEngine.formatMoney(dollarAmount, country)})!")
        } else {
            if (currentQty <= 0.0) return ActionOutcome(state, "You don't own any $ticker.")
            val proceeds = currentQty * price
            holdings.remove(ticker)
            val next = if (isCrypto) state.copy(money = state.money + proceeds, cryptoOwned = holdings)
            else state.copy(money = state.money + proceeds, stocksOwned = holdings)
            ActionOutcome(lifeEngine.checkAchievementsAndBucketList(next), "Sold all $ticker for ${LifeEngine.formatMoney(proceeds, country)}!")
        }
    }

    fun takeLoan(state: GameState, amount: Double): ActionOutcome {
        if (state.creditScore < 520) return ActionOutcome(state, "Loan denied — credit score too low (${state.creditScore}).")
        val country = lifeEngine.countryFor(state.countryId)
        val next = state.copy(
            money = state.money + amount,
            loanBalance = state.loanBalance + amount,
            creditScore = (state.creditScore - 15).coerceAtLeast(300),
            lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Loan Approved", "Borrowed ${LifeEngine.formatMoney(amount, country)} at 8.0% APR.", "money")).takeLast(160)
        )
        return ActionOutcome(next, "Loan approved for ${LifeEngine.formatMoney(amount, country)}!")
    }

    fun repayDebt(state: GameState, amount: Double): ActionOutcome {
        val totalDebt = state.loanBalance + state.creditCardDebt + state.studentLoan
        if (totalDebt <= 0) return ActionOutcome(state, "You are completely debt-free!")
        val country = lifeEngine.countryFor(state.countryId)
        val pay = amount.coerceAtMost(state.money).coerceAtMost(totalDebt)
        if (pay <= 0) return ActionOutcome(state, "Not enough cash.")
        var rem = pay
        val ccPay = rem.coerceAtMost(state.creditCardDebt); rem -= ccPay
        val loanPay = rem.coerceAtMost(state.loanBalance); rem -= loanPay
        val stuPay = rem.coerceAtMost(state.studentLoan)
        val next = state.copy(
            money = state.money - pay,
            creditCardDebt = state.creditCardDebt - ccPay,
            loanBalance = state.loanBalance - loanPay,
            studentLoan = state.studentLoan - stuPay,
            creditScore = (state.creditScore + 18).coerceAtMost(850)
        )
        return ActionOutcome(next, "Paid off ${LifeEngine.formatMoney(pay, country)} in debt! Credit score +18.")
    }

    fun declareBankruptcy(state: GameState): ActionOutcome {
        val next = state.copy(
            money = 500.0,
            bankSavings = 0.0,
            loanBalance = 0.0,
            creditCardDebt = 0.0,
            ownedAssets = emptyList(),
            stocksOwned = emptyMap(),
            cryptoOwned = emptyMap(),
            creditScore = 350,
            happiness = (state.happiness - 15).coerceAtLeast(0),
            stress = (state.stress - 20).coerceAtLeast(0),
            lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Filed Bankruptcy", "Wiped out debts and liquidated assets. Credit score reset to 350.", "money")).takeLast(160)
        )
        return ActionOutcome(next, "Bankruptcy finalized. Debts wiped; assets liquidated.", majorHaptic = true)
    }

    fun toggleHealthInsurance(state: GameState): ActionOutcome {
        val next = state.copy(hasHealthInsurance = !state.hasHealthInsurance)
        return ActionOutcome(next, if (next.hasHealthInsurance) "Health insurance activated (75% off medical bills)." else "Canceled health insurance.")
    }

    fun updateWillRecipient(state: GameState, recipientId: String?): ActionOutcome {
        val name = state.relationships.firstOrNull { it.id == recipientId }?.name ?: "Equal Family Split"
        return ActionOutcome(state.copy(willRecipientId = recipientId), "Will updated: Estate goes to $name.")
    }
}
