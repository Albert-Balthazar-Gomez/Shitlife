package com.example.engine

import com.example.data.model.CharacterDraft
import com.example.data.model.CountryDef
import com.example.data.model.EffectSpec
import com.example.data.model.EventDef
import com.example.data.model.GameState
import com.example.data.model.LifeLogEntry
import com.example.data.model.NpcPerson
import com.example.data.model.ShitLifeData
import com.example.data.model.StatDelta
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class AgeUpResult(
    val state: GameState,
    val events: List<EventDef>,
    val deltas: List<StatDelta>
)

data class ActionOutcome(
    val state: GameState,
    val message: String,
    val deltas: List<StatDelta> = emptyList(),
    val chainedEvent: EventDef? = null,
    val majorHaptic: Boolean = false
)

class LifeEngine(val data: ShitLifeData) {

    fun randomizeDraft(seed: Long): CharacterDraft {
        val rng = SeededRng(seed)
        val gender = rng.pick(data.meta.genders)
        val firstPool = when (gender) {
            "Male" -> data.names.first.male
            "Female" -> data.names.first.female
            else -> data.names.first.neutral
        }
        val firstName = rng.pick(firstPool)
        val lastName = rng.pick(data.names.last)
        val country = rng.pick(data.countries)
        val wealth = rng.pick(data.meta.wealthTiers)
        val orientation = rng.pick(data.meta.orientations)
        val race = rng.pick(data.meta.races)
        val religion = rng.pick(data.meta.religions)
        val politics = rng.pick(data.meta.politicalAffiliations)
        val trait1 = rng.pick(data.traits)
        val trait2 = rng.pick(data.traits.filter { it.id != trait1.id })

        return CharacterDraft(
            firstName = firstName,
            lastName = lastName,
            gender = gender,
            orientation = orientation,
            race = race,
            countryId = country.id,
            wealthTierId = wealth.id,
            traitIds = listOf(trait1.id, trait2.id),
            religion = religion,
            politics = politics,
            seed = seed
        )
    }

    fun createNewLife(draft: CharacterDraft, generation: Int = 1): GameState {
        val rng = SeededRng(draft.seed)
        val country = countryFor(draft.countryId)
        val wealth = data.meta.wealthTiers.firstOrNull { it.id == draft.wealthTierId }
            ?: data.meta.wealthTiers.first()

        fun rollStat(key: String): Int {
            val cfg = data.statsConfig[key]
            val lo = cfg?.defaultMin ?: 40
            val hi = cfg?.defaultMax ?: 85
            return if (hi <= lo) lo else rng.nextInt(lo, hi + 1)
        }

        // Generate family
        val family = mutableListOf<NpcPerson>()
        val momAge = rng.nextInt(21, 39)
        val dadAge = rng.nextInt(22, 42)
        val momName = "${rng.pick(data.names.first.female)} ${draft.lastName}"
        val dadName = "${rng.pick(data.names.first.male)} ${draft.lastName}"
        family += NpcPerson("npc_mom", momName, "mother", "Female", momAge, rng.nextInt(65, 98), true, wealth.familyWealth)
        family += NpcPerson("npc_dad", dadName, "father", "Male", dadAge, rng.nextInt(58, 96), true, wealth.familyWealth)

        // Optional siblings
        val siblingCount = rng.nextInt(0, 3)
        repeat(siblingCount) { idx ->
            val sGender = rng.pick(data.meta.genders)
            val sFirst = pickFirstName(rng, sGender)
            family += NpcPerson(
                id = "npc_sib_$idx",
                name = "$sFirst ${draft.lastName}",
                role = "sibling",
                gender = sGender,
                age = rng.nextInt(1, 9),
                relationship = rng.nextInt(45, 88),
                isAlive = true,
                wealth = wealth.familyWealth
            )
        }
        // Grandparent
        val gpGender = if (rng.nextBoolean()) "Female" else "Male"
        family += NpcPerson(
            id = "npc_gp_0",
            name = "${pickFirstName(rng, gpGender)} ${draft.lastName}",
            role = "grandparent",
            gender = gpGender,
            age = momAge + rng.nextInt(22, 32),
            relationship = rng.nextInt(60, 95),
            isAlive = true,
            wealth = wealth.familyWealth
        )

        // Initial market prices from JSON
        val prices = mutableMapOf<String, Double>()
        data.meta.stocks.forEach { prices[it.id] = it.basePrice }
        data.meta.crypto.forEach { prices[it.id] = it.basePrice }

        var state = GameState(
            seed = draft.seed,
            rngStep = rng.step,
            firstName = draft.firstName.ifBlank { pickFirstName(rng, draft.gender) },
            lastName = draft.lastName.ifBlank { rng.pick(data.names.last) },
            gender = draft.gender,
            orientation = draft.orientation,
            race = draft.race,
            countryId = country.id,
            wealthTierId = wealth.id,
            traitIds = draft.traitIds,
            religion = draft.religion,
            politics = draft.politics,
            age = 0,
            generation = generation,
            health = rollStat("health"),
            happiness = rollStat("happiness"),
            smarts = rollStat("smarts"),
            looks = rollStat("looks"),
            money = wealth.startingMoney,
            karma = rollStat("karma"),
            fame = 0,
            stress = rollStat("stress"),
            energy = rollStat("energy"),
            relationships = family,
            marketPrices = prices,
            lifeLog = listOf(
                LifeLogEntry(
                    age = 0,
                    title = "Welcome to ShitLife",
                    body = "Born in ${country.name} as a ${wealth.name} baby (${draft.traitIds.mapNotNull { id -> data.traits.firstOrNull { it.id == id }?.name }.joinToString(", ")}). Parents: $momName & $dadName.",
                    category = "life"
                )
            )
        )

        // Apply trait starting effects
        for (traitId in draft.traitIds) {
            val trait = data.traits.firstOrNull { it.id == traitId } ?: continue
            state = EffectApplier.apply(state, trait.effects, data).state
        }

        return checkAchievementsAndBucketList(state)
    }

    fun filterEligibleEvents(state: GameState, matureMode: Boolean = true): List<EventDef> {
        return data.events.filter { event ->
            event.weight > 0 &&
                state.age in event.ageMin..event.ageMax &&
                ConditionEvaluator.matches(event.conditions, state, matureMode)
        }
    }

    fun ageUp(current: GameState, matureMode: Boolean = true): AgeUpResult {
        if (!current.isAlive) return AgeUpResult(current, emptyList(), emptyList())

        val rng = SeededRng(current.seed, current.rngStep)
        var state = current.copy(age = current.age + 1, yearsActionsTaken = 0)
        val logs = state.lifeLog.toMutableList()
        val deltas = mutableListOf<StatDelta>()
        val country = countryFor(state.countryId)

        // 1. Yearly stat drift & old age decay from stats_config
        val driftEffect = buildYearlyDriftEffect(state)
        val driftRes = EffectApplier.apply(state, driftEffect, data)
        state = driftRes.state
        deltas += driftRes.deltas

        // 2. Active diseases yearly toll
        for (diseaseId in state.activeDiseases) {
            val d = data.diseases.firstOrNull { it.id == diseaseId } ?: continue
            val dRes = EffectApplier.apply(state, d.effects, data)
            state = dRes.state
            deltas += dRes.deltas
        }

        // 3. Allowance during youth
        if (state.age in 6..17 && !state.inJail) {
            val tier = data.meta.wealthTiers.firstOrNull { it.id == state.wealthTierId }
            val allowance = (tier?.allowance ?: 20.0) * 12.0
            state = state.copy(money = state.money + allowance, totalMoneyEarned = state.totalMoneyEarned + allowance)
        }

        // 4. Education progression
        state = processEducationYear(state, country, logs, rng)

        // 5. Career salary, tax, performance & promotion
        state = processCareerYear(state, country, logs, rng)

        // 6. Jail countdown & prison gang perks
        if (state.jailYearsLeft > 0) {
            val nextJail = (state.jailYearsLeft - 1).coerceAtLeast(0)
            var prisonCash = state.money
            var prisonHealth = state.health
            var prisonSmarts = state.smarts
            when (state.prisonGangId) {
                "kitchen_kings" -> prisonCash += 1400.0
                "ironweights" -> prisonHealth = (prisonHealth + 2).coerceAtMost(100)
                "library_lawyers" -> prisonSmarts = (prisonSmarts + 2).coerceAtMost(100)
            }
            state = state.copy(
                jailYearsLeft = nextJail,
                prisonGangId = if (nextJail == 0) null else state.prisonGangId,
                money = prisonCash,
                health = prisonHealth,
                smarts = prisonSmarts,
                stress = (state.stress + 3).coerceAtMost(100)
            )
            if (nextJail == 0) {
                logs += LifeLogEntry(state.age, "Released from Prison", "You walked out of the gates a free person with a criminal record.", "crime")
            }
        } else {
            // 6b. Underworld syndicate cut, auto-promotion & police heat/raid check
            state = processUnderworldYear(state, country, logs, rng)
        }

        // 7. Assets, rent, mortgage, upkeep, insurance, savings, debt & market tick
        state = processFinanceAndAssetsYear(state, logs, rng)

        // 8. Social media & Spicy Creator passive revenue/growth
        if (state.socialMediaFollowers > 0 || state.fame >= 15) {
            val growth = ((state.fame * 45) + rng.nextInt(10, 250)).toLong()
            state = state.copy(socialMediaFollowers = state.socialMediaFollowers + growth)
        }
        if (state.spicyAccountActive && state.age >= 18 && !state.inJail) {
            val subGain = ((state.looks * 4) + (state.fame * 18) + rng.nextInt(25, 180)).toLong()
            val nextSubs = state.spicySubscribers + subGain
            val yearlySpicyIncome = (nextSubs * 6.5).coerceAtMost(2_500_000.0)
            state = state.copy(
                spicySubscribers = nextSubs,
                money = state.money + yearlySpicyIncome,
                totalMoneyEarned = state.totalMoneyEarned + yearlySpicyIncome
            )
            if (yearlySpicyIncome >= 5000.0) {
                logs += LifeLogEntry(
                    state.age,
                    "Spicy Creator Payout",
                    "Your $nextSubs subscribers generated ${formatMoney(yearlySpicyIncome, country.symbol)} this year.",
                    "money"
                )
            }
        }

        // 9. Pregnancy birth check
        if (state.statuses.contains("pregnant")) {
            val babyGender = rng.pick(data.meta.genders)
            val babyName = "${pickFirstName(rng, babyGender)} ${state.lastName}"
            val baby = NpcPerson(
                id = "npc_child_${state.age}_${rng.nextInt(9999)}",
                name = babyName,
                role = "child",
                gender = babyGender,
                age = 0,
                relationship = 90,
                isAlive = true,
                wealth = 0
            )
            state = state.copy(
                statuses = state.statuses - "pregnant",
                relationships = state.relationships + baby,
                happiness = (state.happiness + 12).coerceAtMost(100)
            )
            logs += LifeLogEntry(state.age, "A Baby Was Born!", "Welcome to the world, $babyName! Your sleep schedule will never recover.", "love")
        }

        // 10. Age up NPCs & Pets (plus natural deaths & parent inheritance)
        state = ageUpPeopleAndPets(state, logs, rng)

        // 11. Random illness roll
        val ageRisk = if (state.age > 60) 0.08 else 0.0
        val healthRisk = if (state.health < 35) 0.07 else 0.0
        val illnessProb = 0.09 + ageRisk + healthRisk
        if (rng.nextDouble() < illnessProb) {
            val pool = data.diseases.filter { state.age in it.ageMin..it.ageMax && !state.activeDiseases.contains(it.id) }
            if (pool.isNotEmpty()) {
                val caught = rng.pick(pool)
                state = state.copy(activeDiseases = state.activeDiseases + caught.id)
                logs += LifeLogEntry(state.age, "Diagnosed: ${caught.name}", "You developed ${caught.name} (${caught.category}). Visit the doctor in Activities to treat it.", "health")
            }
        }

        // 12. Check death!
        val deathCause = evaluateDeath(state, rng)
        if (deathCause != null) {
            state = state.copy(
                isAlive = false,
                deathCause = deathCause,
                lifeLog = logs + LifeLogEntry(state.age, "Died at Age ${state.age}", "Cause of death: $deathCause. Net worth at death: ${formatMoney(state.calculateNetWorth(), country.symbol)}.", "death"),
                rngStep = rng.step
            )
            state = checkAchievementsAndBucketList(state)
            return AgeUpResult(state, emptyList(), deltas)
        }

        // 13. Select 1-2 weighted events from shitlife_data.json
        val eligible = filterEligibleEvents(state, matureMode)
        val eventCount = if (eligible.isEmpty()) 0 else if (rng.nextDouble() < 0.35) 2 else 1
        val selectedEvents = mutableListOf<EventDef>()
        val remaining = eligible.toMutableList()
        repeat(eventCount) {
            val picked = rng.pickWeighted(remaining) { it.weight }
            if (picked != null) {
                selectedEvents += picked
                remaining.remove(picked)
            }
        }

        state = state.copy(lifeLog = logs.takeLast(160), rngStep = rng.step)
        state = checkAchievementsAndBucketList(state)
        return AgeUpResult(state, selectedEvents, deltas)
    }

    fun resolveEventChoice(state: GameState, event: EventDef, choiceIndex: Int): ActionOutcome {
        val choice = event.choices.getOrNull(choiceIndex)
            ?: return ActionOutcome(state, "No choice found.")
        val res = EffectApplier.apply(state, choice.effects, data)
        val logBody = res.customLog ?: "${event.title}: You chose '${choice.text}'."
        var updated = res.state.copy(
            lifeLog = (res.state.lifeLog + LifeLogEntry(res.state.age, event.title, logBody, "life")).takeLast(160)
        )
        updated = checkAchievementsAndBucketList(updated)

        val chained = choice.nextEvent?.let { nextId ->
            data.events.firstOrNull { it.id == nextId }
        }
        val major = choice.effects.jailYears > 0 || abs(choice.effects.money) >= 10000 || abs(choice.effects.health) >= 12
        return ActionOutcome(updated, logBody, res.deltas, chained, major)
    }

    fun continueAsChild(deadState: GameState, childId: String): GameState {
        val child = deadState.relationships.firstOrNull { it.id == childId && it.isAlive }
            ?: return deadState
        val country = countryFor(deadState.countryId)
        val totalEstate = max(0.0, deadState.calculateNetWorth())
        val tax = totalEstate * 0.10
        val inherited = max(0.0, totalEstate - tax)

        val nameParts = child.name.split(" ")
        val first = nameParts.firstOrNull() ?: child.name
        val last = nameParts.drop(1).joinToString(" ").ifBlank { deadState.lastName }

        val rng = SeededRng(deadState.seed + deadState.generation * 7919L)
        val prices = mutableMapOf<String, Double>()
        data.meta.stocks.forEach { prices[it.id] = it.basePrice }
        data.meta.crypto.forEach { prices[it.id] = it.basePrice }

        val siblings = deadState.relationships.filter { it.role == "child" && it.id != child.id && it.isAlive }
            .map { it.copy(role = "sibling") }
        val survivingParent = deadState.relationships.firstOrNull { (it.role == "spouse" || it.role == "partner") && it.isAlive }
            ?.copy(role = if (deadState.gender == "Female") "father" else "mother")

        val newFamily = buildList {
            if (survivingParent != null) add(survivingParent)
            addAll(siblings)
        }

        val eduLevel = when {
            child.age >= 18 -> 3
            child.age >= 14 -> 2
            child.age >= 11 -> 1
            else -> 0
        }
        val currentEdu = when {
            child.age in 5..10 -> "elementary"
            child.age in 11..13 -> "middle_school"
            child.age in 14..17 -> "high_school"
            else -> null
        }

        val next = GameState(
            seed = deadState.seed + deadState.generation * 7919L,
            rngStep = rng.step,
            firstName = first,
            lastName = last,
            gender = child.gender,
            orientation = rng.pick(data.meta.orientations),
            race = deadState.race,
            countryId = deadState.countryId,
            wealthTierId = deadState.wealthTierId,
            traitIds = listOf(rng.pick(data.traits).id, rng.pick(data.traits).id).distinct(),
            religion = deadState.religion,
            politics = deadState.politics,
            age = child.age,
            generation = deadState.generation + 1,
            isAlive = true,
            health = rng.nextInt(65, 96),
            happiness = rng.nextInt(55, 85),
            smarts = rng.nextInt(50, 90),
            looks = rng.nextInt(45, 92),
            money = inherited,
            karma = 55,
            fame = (deadState.fame / 4),
            stress = 12,
            energy = 90,
            educationLevel = eduLevel,
            currentEducationId = currentEdu,
            relationships = newFamily,
            marketPrices = prices,
            unlockedAchievements = deadState.unlockedAchievements,
            lifeLog = listOf(
                LifeLogEntry(
                    age = child.age,
                    title = "Generation ${deadState.generation + 1} Legacy",
                    body = "Continuing as $first $last after ${deadState.fullName}'s passing. Inherited ${formatMoney(inherited, country.symbol)} after estate taxes.",
                    category = "money"
                )
            )
        )
        return checkAchievementsAndBucketList(next)
    }

    fun checkAchievementsAndBucketList(state: GameState): GameState {
        val unlocked = state.unlockedAchievements.toMutableSet()
        val logs = state.lifeLog.toMutableList()
        for (ach in data.achievements) {
            if (!unlocked.contains(ach.id) && ConditionEvaluator.matches(ach.condition, state)) {
                unlocked.add(ach.id)
                logs += LifeLogEntry(state.age, "Achievement: ${ach.name}", ach.description, "achievement")
            }
        }
        val bucket = state.completedBucketList.toMutableSet()
        if (state.calculateNetWorth() >= 1_000_000) bucket.add("bl_millionaire")
        if (state.educationLevel >= 5) bucket.add("bl_degree")
        if (state.isMarried) bucket.add("bl_marry")
        if (state.livingChildren.isNotEmpty()) bucket.add("bl_parent")
        if (state.ownedAssets.any { it.category == "Real Estate" }) bucket.add("bl_homeowner")
        if (state.statuses.contains("emigrated")) bucket.add("bl_emigrate")
        if (state.fame >= 50) bucket.add("bl_famous")
        if (state.age >= 80) bucket.add("bl_eighty")

        return state.copy(
            unlockedAchievements = unlocked.toList(),
            completedBucketList = bucket.toList(),
            lifeLog = logs.takeLast(160)
        )
    }

    fun countryFor(countryId: String): CountryDef {
        return data.countries.firstOrNull { it.id == countryId } ?: data.countries.first()
    }

    fun pickFirstName(rng: SeededRng, gender: String): String {
        val pool = when (gender) {
            "Male" -> data.names.first.male
            "Female" -> data.names.first.female
            else -> data.names.first.neutral
        }
        return rng.pick(pool)
    }

    private fun buildYearlyDriftEffect(state: GameState): EffectSpec {
        fun driftFor(key: String): Int {
            val cfg = data.statsConfig[key] ?: return 0
            var d = cfg.yearlyDrift
            if (state.age >= cfg.oldAgeDecayStart) {
                d -= cfg.oldAgeDecayRate
            }
            return d
        }
        val stressPenalty = if (state.stress >= 85) -4 else 0
        return EffectSpec(
            health = driftFor("health") + stressPenalty,
            happiness = driftFor("happiness"),
            smarts = driftFor("smarts"),
            looks = driftFor("looks"),
            fame = driftFor("fame"),
            stress = driftFor("stress"),
            energy = driftFor("energy")
        )
    }

    private fun processEducationYear(
        initial: GameState,
        country: CountryDef,
        logs: MutableList<LifeLogEntry>,
        rng: SeededRng
    ): GameState {
        var state = initial
        if (state.inJail) return state

        // Auto-enroll mandatory K-12
        if (state.currentEducationId == null) {
            when {
                state.age == 5 && state.educationLevel < 1 -> {
                    state = state.copy(currentEducationId = "elementary", educationYearsCompleted = 0)
                    logs += LifeLogEntry(state.age, "Started Elementary School", "Backpack strapped on. First day of school!", "life")
                }
                state.age == 11 && state.educationLevel == 1 -> {
                    state = state.copy(currentEducationId = "middle_school", educationYearsCompleted = 0)
                    logs += LifeLogEntry(state.age, "Started Middle School", "Welcome to awkward hallways and locker combinations.", "life")
                }
                state.age == 14 && state.educationLevel == 2 -> {
                    state = state.copy(currentEducationId = "high_school", educationYearsCompleted = 0)
                    logs += LifeLogEntry(state.age, "Started High School", "Four years of drama, exams, and caffeine ahead.", "life")
                }
            }
        }

        val eduId = state.currentEducationId ?: return state
        val eduDef = data.education.firstOrNull { it.id == eduId } ?: return state

        // Apply yearly school effects & tuition
        val res = EffectApplier.apply(state, eduDef.effects, data)
        state = res.state
        val yearlyTuition = if (eduDef.level >= 4) {
            (eduDef.tuition * (country.collegeCost / 10000.0)).coerceAtLeast(0.0)
        } else 0.0

        if (yearlyTuition > 0) {
            if (state.money >= yearlyTuition) {
                state = state.copy(money = state.money - yearlyTuition)
            } else {
                state = state.copy(studentLoan = state.studentLoan + yearlyTuition)
            }
        }

        // Extracurricular effects
        for (exId in state.extracurriculars) {
            val ex = data.meta.extracurriculars.firstOrNull { it.id == exId } ?: continue
            state = EffectApplier.apply(state, ex.effects, data).state
        }

        val gpaShift = ((state.smarts - 55) / 100.0) + (rng.nextDouble() * 0.24 - 0.12)
        val nextGpa = (state.gpa + gpaShift).coerceIn(0.5, 4.0)
        val completed = state.educationYearsCompleted + 1

        if (completed >= eduDef.duration) {
            val newLevel = max(state.educationLevel, eduDef.level)
            logs += LifeLogEntry(
                state.age,
                "Graduated: ${eduDef.name}",
                "You graduated from ${eduDef.name} with a ${"%.2f".format(nextGpa)} GPA!",
                "career"
            )
            state = state.copy(
                educationLevel = newLevel,
                currentEducationId = null,
                educationYearsCompleted = 0,
                gpa = nextGpa,
                extracurriculars = emptyList(),
                happiness = (state.happiness + 8).coerceAtMost(100)
            )
        } else {
            state = state.copy(educationYearsCompleted = completed, gpa = nextGpa)
        }
        return state
    }

    private fun processCareerYear(
        initial: GameState,
        country: CountryDef,
        logs: MutableList<LifeLogEntry>,
        rng: SeededRng
    ): GameState {
        var state = initial
        if (state.inJail) return state

        // Side hustle income
        if (state.sideHustleId != null) {
            val sh = data.careers.firstOrNull { it.id == state.sideHustleId }
            if (sh != null) {
                val sidePay = ((sh.salaryCurve.firstOrNull() ?: 12000.0) * 0.45 * country.salaryScale) * (1.0 - country.taxRate)
                state = state.copy(
                    money = state.money + sidePay,
                    totalMoneyEarned = state.totalMoneyEarned + sidePay,
                    stress = (state.stress + 4).coerceAtMost(100)
                )
            }
        }

        // Retirement pension
        if (state.isRetired) {
            val pension = 24000.0 * country.salaryScale
            state = state.copy(money = state.money + pension, totalMoneyEarned = state.totalMoneyEarned + pension)
            return state
        }

        val careerId = state.currentCareerId ?: return state
        val career = data.careers.firstOrNull { it.id == careerId } ?: return state

        val netPay = state.salary * (1.0 - country.taxRate)
        val perfDecay = (career.performanceDecay * 3.0).roundToInt()
        var nextPerf = (state.jobPerformance - perfDecay + rng.nextInt(-3, 6)).coerceIn(0, 100)
        var nextRank = state.careerRank
        var nextSalary = state.salary
        val years = state.yearsInCareer + 1

        // Auto raise / promotion check
        if (nextPerf >= 84 && years % 2 == 0 && nextRank < career.promotionPath.lastIndex) {
            nextRank++
            nextSalary = career.salaryCurve[nextRank] * country.salaryScale
            nextPerf = 70
            logs += LifeLogEntry(
                state.age,
                "Promoted to ${career.promotionPath[nextRank]}!",
                "Your grind paid off. New salary: ${formatMoney(nextSalary, country.symbol)}/yr.",
                "career"
            )
        } else if (nextPerf >= 72 && rng.nextDouble() < 0.35) {
            nextSalary *= 1.04
        }

        // Layoff / firing check
        if (nextPerf <= 15 && rng.nextDouble() < 0.5) {
            logs += LifeLogEntry(state.age, "Fired!", "Your boss terminated you from ${career.name} due to tanking performance.", "career")
            return state.copy(
                money = state.money + netPay * 0.5,
                currentCareerId = null,
                careerRank = 0,
                salary = 0.0,
                yearsInCareer = 0,
                happiness = (state.happiness - 12).coerceAtLeast(0),
                stress = (state.stress + 12).coerceAtMost(100)
            )
        }

        return state.copy(
            money = state.money + netPay,
            totalMoneyEarned = state.totalMoneyEarned + netPay,
            jobPerformance = nextPerf,
            careerRank = nextRank,
            salary = nextSalary,
            yearsInCareer = years
        )
    }

    private fun processUnderworldYear(
        initial: GameState,
        country: CountryDef,
        logs: MutableList<LifeLogEntry>,
        rng: SeededRng
    ): GameState {
        var state = initial
        // Yearly syndicate cut & auto-promotion
        val synId = state.syndicateId
        if (synId != null) {
            val syn = data.syndicates.firstOrNull { it.id == synId }
            if (syn != null) {
                val safeRank = state.syndicateRank.coerceIn(0, max(0, syn.cutCurve.lastIndex))
                val yearlyCut = (syn.cutCurve.getOrNull(safeRank) ?: 20000.0) * country.salaryScale
                var nextRank = safeRank
                var nextStanding = (state.syndicateStanding + rng.nextInt(3, 9)).coerceAtMost(100)
                if (nextStanding >= 85 && nextRank < syn.ranks.lastIndex) {
                    nextRank++
                    nextStanding = 25
                    val newTitle = syn.ranks[nextRank]
                    logs += LifeLogEntry(
                        state.age,
                        "Syndicate Promotion: $newTitle",
                        "You rose to $newTitle in ${syn.name}! Your yearly cut jumped to ${formatMoney((syn.cutCurve.getOrNull(nextRank) ?: yearlyCut) * country.salaryScale, country.symbol)}.",
                        "crime"
                    )
                }
                state = state.copy(
                    money = state.money + yearlyCut,
                    totalMoneyEarned = state.totalMoneyEarned + yearlyCut,
                    syndicateRank = nextRank,
                    syndicateStanding = nextStanding,
                    heat = (state.heat + 4).coerceAtMost(100)
                )
            }
        }

        // Heat raid check or natural cooldown
        if (state.heat >= 65) {
            val scannerReduction = if (state.ownedItems.any { it.defId == "police_scanner" }) 0.08 else 0.0
            val raidChance = (((state.heat - 55) / 160.0) - scannerReduction).coerceIn(0.05, 0.45)
            if (rng.nextDouble() < raidChance) {
                val seized = (state.money * 0.15).coerceAtLeast(5000.0)
                val years = rng.nextInt(2, 7)
                logs += LifeLogEntry(
                    state.age,
                    "FEDERAL POLICE RAID!",
                    "Your notoriety (${state.heat}% Heat) triggered a dawn raid! Seized ${formatMoney(seized, country.symbol)} and sentenced you to $years years.",
                    "crime"
                )
                return state.copy(
                    money = state.money - seized,
                    jailYearsLeft = years,
                    bailAmount = seized * 1.8,
                    criminalRecord = true,
                    currentCareerId = null,
                    salary = 0.0,
                    heat = (state.heat - 35).coerceAtLeast(15),
                    happiness = (state.happiness - 18).coerceAtLeast(0),
                    stress = (state.stress + 20).coerceAtMost(100)
                )
            }
        }
        val cooledHeat = (state.heat - 6).coerceAtLeast(0)
        return state.copy(heat = cooledHeat)
    }

    private fun processFinanceAndAssetsYear(
        initial: GameState,
        logs: MutableList<LifeLogEntry>,
        rng: SeededRng
    ): GameState {
        var state = initial
        var cash = state.money
        val country = countryFor(state.countryId)

        // Savings interest 4.2%
        val newSavings = state.bankSavings * 1.042
        // Loan interest 7.5% & auto minimum payment
        var newLoan = state.loanBalance * 1.075
        if (newLoan > 0 && cash > 0) {
            val pay = (newLoan * 0.12).coerceAtMost(cash)
            cash -= pay
            newLoan -= pay
        }
        // Student loan repayment after school
        var newStudentLoan = state.studentLoan
        if (newStudentLoan > 0 && state.currentEducationId == null) {
            newStudentLoan *= 1.045
            if (cash > 0) {
                val pay = (newStudentLoan * 0.10).coerceAtMost(cash)
                cash -= pay
                newStudentLoan -= pay
            }
        }
        // Credit card interest 22%
        var newCc = state.creditCardDebt * 1.22
        if (newCc > 0 && cash > 0) {
            val pay = (newCc * 0.18).coerceAtMost(cash)
            cash -= pay
            newCc -= pay
        }
        // Health insurance yearly premium
        if (state.hasHealthInsurance) {
            cash -= (country.healthcareCost * 0.35)
        }
        // Rent
        if (state.rentedAssetId != null) {
            val rentedDef = data.assets.firstOrNull { it.id == state.rentedAssetId }
            if (rentedDef != null) {
                cash -= rentedDef.rentMonthly * 12.0
            }
        }

        // Owned assets upkeep, depreciation/appreciation, mortgage, insurance
        val updatedAssets = state.ownedAssets.map { asset ->
            val def = data.assets.firstOrNull { it.id == asset.defId }
            val dep = def?.depreciation ?: 0.05
            val upkeep = def?.upkeep ?: 500.0
            val ins = if (asset.isInsured) (def?.insuranceYearly ?: 400.0) else 0.0
            cash -= (upkeep + ins)
            var mort = asset.mortgageRemaining
            if (mort > 0) {
                mort *= 1.055
                val pay = (asset.purchasePrice * 0.065).coerceAtMost(mort)
                cash -= pay
                mort = (mort - pay).coerceAtLeast(0.0)
            }
            val marketNoise = (rng.nextDouble() * 0.06) - 0.025
            val nextVal = (asset.currentValue * (1.0 - dep + marketNoise)).coerceAtLeast(asset.purchasePrice * 0.1)
            asset.copy(
                currentValue = nextVal,
                condition = (asset.condition - rng.nextInt(2, 6)).coerceAtLeast(10),
                mortgageRemaining = mort,
                ageYears = asset.ageYears + 1
            )
        }

        // Tick stocks & crypto prices
        val nextPrices = state.marketPrices.toMutableMap()
        for (stock in data.meta.stocks) {
            val prev = nextPrices[stock.id] ?: stock.basePrice
            val pct = stock.drift + (rng.nextDouble() * 2.0 - 1.0) * stock.volatility
            nextPrices[stock.id] = (prev * (1.0 + pct)).coerceAtLeast(1.0)
        }
        for (coin in data.meta.crypto) {
            val prev = nextPrices[coin.id] ?: coin.basePrice
            val pct = coin.drift + (rng.nextDouble() * 2.0 - 1.0) * coin.volatility
            nextPrices[coin.id] = (prev * (1.0 + pct)).coerceAtLeast(0.01)
        }

        // Credit score adjustment
        val scoreDelta = when {
            cash < 0 || newCc > 10000 -> -25
            newLoan == 0.0 && newCc == 0.0 && cash > 5000 -> 10
            else -> 3
        }
        val nextScore = (state.creditScore + scoreDelta).coerceIn(300, 850)

        if (cash < -25000) {
            logs += LifeLogEntry(state.age, "Debt Spiral Warning", "Your cash balance is deeply negative (${formatMoney(cash, country.symbol)}). Consider selling assets or filing bankruptcy in Finance.", "money")
        }

        return state.copy(
            money = cash,
            bankSavings = newSavings,
            loanBalance = newLoan,
            studentLoan = newStudentLoan,
            creditCardDebt = newCc,
            creditScore = nextScore,
            ownedAssets = updatedAssets,
            marketPrices = nextPrices
        )
    }

    private fun ageUpPeopleAndPets(
        initial: GameState,
        logs: MutableList<LifeLogEntry>,
        rng: SeededRng
    ): GameState {
        var cash = initial.money
        var happiness = initial.happiness
        val country = countryFor(initial.countryId)

        val nextRelationships = initial.relationships.map { npc ->
            if (!npc.isAlive) return@map npc
            val nextAge = npc.age + 1
            val deathProb = when {
                nextAge > 92 -> 0.35
                nextAge > 82 -> 0.16
                nextAge > 72 -> 0.06
                else -> 0.004
            }
            if (rng.nextDouble() < deathProb) {
                happiness = (happiness - 14).coerceAtLeast(0)
                if (npc.role == "mother" || npc.role == "father" || npc.role == "grandparent") {
                    val inheritance = (npc.wealth * rng.nextInt(150, 900)).toDouble()
                    cash += inheritance
                    logs += LifeLogEntry(
                        initial.age,
                        "${npc.name} Passed Away",
                        "Your ${npc.role} passed away at age $nextAge. You inherited ${formatMoney(inheritance, country.symbol)}.",
                        "death"
                    )
                } else {
                    logs += LifeLogEntry(initial.age, "${npc.name} Passed Away", "Your ${npc.role} died at age $nextAge.", "death")
                }
                npc.copy(age = nextAge, isAlive = false)
            } else {
                val relDrift = rng.nextInt(-3, 3)
                npc.copy(age = nextAge, relationship = (npc.relationship + relDrift).coerceIn(0, 100))
            }
        }

        val nextPets = initial.pets.map { pet ->
            if (!pet.isAlive) return@map pet
            val def = data.pets.firstOrNull { it.id == pet.defId }
            cash -= (def?.upkeep ?: 200.0)
            val nextAge = pet.age + 1
            val dieProb = if (nextAge >= pet.maxLifespan) 0.45 else 0.02
            if (rng.nextDouble() < dieProb || pet.health <= 0) {
                happiness = (happiness - 10).coerceAtLeast(0)
                logs += LifeLogEntry(initial.age, "Goodbye, ${pet.name}", "Your ${pet.species} ${pet.name} crossed the rainbow bridge at age $nextAge.", "death")
                pet.copy(age = nextAge, isAlive = false, health = 0)
            } else {
                pet.copy(
                    age = nextAge,
                    health = (pet.health - rng.nextInt(1, 6)).coerceAtLeast(10),
                    happiness = (pet.happiness - rng.nextInt(0, 5)).coerceAtLeast(10)
                )
            }
        }

        return initial.copy(money = cash, happiness = happiness, relationships = nextRelationships, pets = nextPets)
    }

    private fun evaluateDeath(state: GameState, rng: SeededRng): String? {
        if (state.health <= 0) {
            return pickDeathCause(state, rng)
        }
        // Disease lethality roll
        for (dId in state.activeDiseases) {
            val d = data.diseases.firstOrNull { it.id == dId } ?: continue
            if (d.lethality > 0 && rng.nextDouble() < d.lethality) {
                return "Complications from ${d.name}"
            }
        }
        // Old age mortality curve
        val ageDeathChance = when {
            state.age >= 112 -> 0.70
            state.age >= 100 -> 0.35
            state.age >= 90 -> 0.18
            state.age >= 80 -> 0.08
            state.age >= 70 -> 0.03
            else -> 0.001
        }
        val healthModifier = if (state.health < 25) 0.10 else 0.0
        if (rng.nextDouble() < (ageDeathChance + healthModifier)) {
            return pickDeathCause(state, rng)
        }
        return null
    }

    private fun pickDeathCause(state: GameState, rng: SeededRng): String {
        val matching = data.deathCauses.filter { ConditionEvaluator.matches(it.conditions, state) }
        return if (matching.isNotEmpty()) rng.pick(matching).name else "Natural Causes"
    }

    companion object {
        fun formatMoney(amount: Double, symbol: String = "$"): String {
            val absVal = abs(amount)
            val prefix = if (amount < 0) "-$symbol" else symbol
            return when {
                absVal >= 1_000_000_000 -> "$prefix${"%.2f".format(absVal / 1_000_000_000)}B"
                absVal >= 1_000_000 -> "$prefix${"%.2f".format(absVal / 1_000_000)}M"
                absVal >= 10_000 -> "$prefix${"%,.0f".format(absVal)}"
                else -> "$prefix${"%,.0f".format(absVal)}"
            }
        }
    }
}
