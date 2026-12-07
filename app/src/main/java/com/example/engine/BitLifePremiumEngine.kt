package com.example.engine

import com.example.data.model.BusinessDef
import com.example.data.model.FameActionDef
import com.example.data.model.GameState
import com.example.data.model.HookupCandidate
import com.example.data.model.LifeLogEntry
import com.example.data.model.NpcPerson
import com.example.data.model.OwnedBusiness
import com.example.data.model.PoliticalOfficeDef
import com.example.data.model.ShitLifeData
import com.example.data.model.StatDelta
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Free Premium & Intimacy Engine covering BitLife's complete feature set:
 * - Intimacy / Make Love & Impregnate (with partners, flings, exes, or generated hookups)
 * - God Mode (FREE: edit own stats, special talent, or any living NPC)
 * - Royalty (Monarchy actions, Royal Decrees, Charity, Exert Power, Abdicate)
 * - Politics & Elections (School Board -> Mayor -> Governor -> President)
 * - Business / CEO (Start, Hire Staff, Marketing, Price Margin, Sell Company)
 * - Landlord Expansion (Rent out Real Estate, Evict Tenant, Renovate)
 * - Fame Studio (Talk Show, Magazine, Commercial, Book, Album, Blockbuster, Sports Camp)
 * 100% driven by assets/shitlife_data.json.
 */
class BitLifePremiumEngine(private val lifeEngine: LifeEngine) {
    private val data: ShitLifeData get() = lifeEngine.data

    // ---------------- INTIMACY: MAKE LOVE & HOOKUPS ----------------

    fun makeLoveWithNpc(state: GameState, npcId: String, useProtection: Boolean): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "Conjugal visits aren't unlocked in this cellblock.")
        if (state.age < 16) return ActionOutcome(state, "You are too young for this interaction.")
        val npc = state.relationships.firstOrNull { it.id == npcId && it.isAlive }
            ?: return ActionOutcome(state, "Person not found.")
        val rng = SeededRng(state.seed, state.rngStep)

        val updatedRels = state.relationships.toMutableList()
        val idx = updatedRels.indexOfFirst { it.id == npcId }
        val newBond = (npc.relationship + rng.nextInt(6, 15)).coerceAtMost(100)
        updatedRels[idx] = npc.copy(relationship = newBond)

        var working = state.copy(
            relationships = updatedRels,
            happiness = (state.happiness + 10).coerceAtMost(100),
            stress = (state.stress - 9).coerceAtLeast(0),
            energy = (state.energy - 8).coerceAtLeast(0),
            hookupCount = state.hookupCount + 1,
            rngStep = rng.step
        )

        val notes = mutableListOf<String>()
        var major = false

        // Cheating discovery if making love with a fling or ex while partnered with someone else
        val committedPartner = working.relationships.firstOrNull {
            it.isAlive && (it.role == "partner" || it.role == "spouse") && it.id != npc.id
        }
        if (committedPartner != null) {
            working = working.copy(affairsCount = working.affairsCount + 1)
            if (rng.nextBoolean(0.32)) {
                val pIdx = working.relationships.indexOfFirst { it.id == committedPartner.id }
                if (pIdx >= 0) {
                    val dropped = (committedPartner.relationship - 42).coerceAtLeast(0)
                    val relsAfter = working.relationships.toMutableList()
                    if (dropped <= 10) {
                        relsAfter[pIdx] = committedPartner.copy(role = "ex", relationship = 0)
                        notes += "${committedPartner.name} caught you cheating with ${npc.name} and ended things!"
                    } else {
                        relsAfter[pIdx] = committedPartner.copy(relationship = dropped)
                        notes += "${committedPartner.name} found out about ${npc.name} (Bond dropped to $dropped%)."
                    }
                    working = working.copy(relationships = relsAfter, stress = (working.stress + 18).coerceAtMost(100))
                    major = true
                }
            }
        }

        // STD check for casual flings / exes when unprotected
        if (npc.role in listOf("fling", "ex") && !useProtection && rng.nextBoolean(0.14)) {
            val stds = data.diseases.filter { it.category == "STD" && !working.activeDiseases.contains(it.id) }
            if (stds.isNotEmpty()) {
                val caught = rng.pick(stds)
                working = working.copy(activeDiseases = working.activeDiseases + caught.id)
                notes += "Uh oh—caught ${caught.name}! Visit a doctor in Activities."
                major = true
            }
        }

        // Pregnancy / Impregnation roll
        val alreadyExpecting = working.statuses.contains("pregnant") || working.partnerPregnant
        val canConceive = !working.isSterilized && !alreadyExpecting && state.age in 16..52 && npc.age in 16..55
        if (canConceive) {
            val ageFactor = if (state.age > 40 || npc.age > 40) 0.55 else 1.0
            val baseProb = when {
                useProtection && working.onBirthControl -> 0.005
                useProtection || working.onBirthControl -> 0.025
                else -> 0.46
            } * ageFactor
            if (rng.nextBoolean(baseProb)) {
                if (working.gender == "Female") {
                    working = working.copy(
                        statuses = working.statuses + "pregnant",
                        pregnantByName = npc.name
                    )
                    notes += "PREGNANT! You conceived a baby with ${npc.name}—due next year!"
                } else {
                    working = working.copy(
                        partnerPregnant = true,
                        pregnantPartnerId = npc.id,
                        pregnantPartnerName = npc.name
                    )
                    notes += "IMPREGNATED! ${npc.name} is pregnant with your baby—due next year!"
                }
                major = true
            }
        }

        val modeLabel = if (useProtection) "protected" else "unprotected"
        val lead = "You made love ($modeLabel) with ${npc.name}."
        val msg = if (notes.isEmpty()) "$lead Bond rose to $newBond%." else "$lead ${notes.joinToString(" ")}"

        val finalState = lifeEngine.checkAchievementsAndBucketList(
            working.copy(
                rngStep = rng.step,
                lifeLog = (working.lifeLog + LifeLogEntry(working.age, "Made Love", msg, "love")).takeLast(160)
            )
        )
        return ActionOutcome(
            finalState,
            msg,
            listOf(StatDelta("happiness", "Happiness", 10)),
            majorHaptic = major
        )
    }

    fun generateHookupCandidate(state: GameState): Pair<GameState, HookupCandidate> {
        val rng = SeededRng(state.seed, state.rngStep)
        val country = lifeEngine.countryFor(state.countryId)
        val g = when {
            state.orientation == "Straight" && state.gender == "Male" -> "Female"
            state.orientation == "Straight" && state.gender == "Female" -> "Male"
            state.orientation == "Gay" -> state.gender
            else -> rng.pick(data.meta.genders)
        }
        val isRoyal = country.monarchy && rng.nextBoolean(0.06 + state.fame / 600.0)
        val rawName = "${lifeEngine.pickFirstName(rng, g)} ${rng.pick(data.names.last)}"
        val displayName = if (isRoyal) "${country.royalTitles.firstOrNull() ?: "Royal"} $rawName" else rawName
        val candidate = HookupCandidate(
            name = displayName,
            age = max(18, state.age + rng.nextInt(-5, 9)).coerceAtMost(75),
            gender = g,
            looks = rng.nextInt(32, 99),
            craziness = rng.nextInt(10, 99),
            wealth = if (isRoyal) rng.nextInt(90, 100) else rng.nextInt(15, 98),
            isRoyal = isRoyal
        )
        return state.copy(rngStep = rng.step) to candidate
    }

    fun resolveHookup(state: GameState, candidate: HookupCandidate, useProtection: Boolean): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "No hookups available in prison.")
        if (state.age < 18) return ActionOutcome(state, "Must be 18+ to use the Hookup Finder.")

        val rng = SeededRng(state.seed, state.rngStep)
        val flingNpc = NpcPerson(
            id = "npc_fling_${state.age}_${rng.nextInt(99999)}",
            name = candidate.name,
            role = "fling",
            gender = candidate.gender,
            age = candidate.age,
            relationship = rng.nextInt(45, 82),
            isAlive = true,
            wealth = candidate.wealth,
            looks = candidate.looks,
            isRoyal = candidate.isRoyal
        )
        var working = state.copy(
            relationships = state.relationships + flingNpc,
            happiness = (state.happiness + 11).coerceAtMost(100),
            stress = (state.stress - 8).coerceAtLeast(0),
            energy = (state.energy - 10).coerceAtLeast(0),
            hookupCount = state.hookupCount + 1,
            rngStep = rng.step
        )

        val notes = mutableListOf<String>()
        var major = false

        // STD check
        val stdChance = if (useProtection) 0.03 else 0.24
        if (rng.nextBoolean(stdChance)) {
            val stds = data.diseases.filter { it.category == "STD" && !working.activeDiseases.contains(it.id) }
            if (stds.isNotEmpty()) {
                val caught = rng.pick(stds)
                working = working.copy(activeDiseases = working.activeDiseases + caught.id)
                notes += "Caught ${caught.name}! Get treated at the clinic."
                major = true
            }
        }

        // Pregnancy / Impregnation roll
        val alreadyExpecting = working.statuses.contains("pregnant") || working.partnerPregnant
        val canConceive = !working.isSterilized && !alreadyExpecting && state.age in 18..52 && candidate.age in 18..55
        if (canConceive) {
            val baseProb = when {
                useProtection && working.onBirthControl -> 0.005
                useProtection || working.onBirthControl -> 0.03
                else -> 0.44
            }
            if (rng.nextBoolean(baseProb)) {
                if (working.gender == "Female") {
                    working = working.copy(statuses = working.statuses + "pregnant", pregnantByName = candidate.name)
                    notes += "SURPRISE! You got pregnant by ${candidate.name}—baby due next year!"
                } else {
                    working = working.copy(
                        partnerPregnant = true,
                        pregnantPartnerId = flingNpc.id,
                        pregnantPartnerName = candidate.name
                    )
                    notes += "SURPRISE! You impregnated ${candidate.name}—baby due next year!"
                }
                major = true
            }
        }

        // Cheating check if currently partnered
        if (working.hasPartner) {
            working = working.copy(affairsCount = working.affairsCount + 1)
            if (rng.nextBoolean(0.36)) {
                val partner = working.relationships.firstOrNull { it.isAlive && (it.role == "partner" || it.role == "spouse") }
                if (partner != null) {
                    val dropped = (partner.relationship - 45).coerceAtLeast(0)
                    val updated = working.relationships.map {
                        if (it.id == partner.id) {
                            if (dropped <= 10) it.copy(role = "ex", relationship = 0) else it.copy(relationship = dropped)
                        } else it
                    }
                    working = working.copy(relationships = updated, stress = (working.stress + 18).coerceAtMost(100))
                    notes += if (dropped <= 10) "${partner.name} caught you cheating and dumped you!" else "${partner.name} heard rumors about ${candidate.name}!"
                    major = true
                }
            }
        }

        val modeLabel = if (useProtection) "protected" else "unprotected"
        val lead = "Hooked up ($modeLabel) with ${candidate.name} (Age ${candidate.age}, Looks ${candidate.looks}%). Added to Contacts as a Fling."
        val msg = if (notes.isEmpty()) lead else "$lead ${notes.joinToString(" ")}"

        val finalState = lifeEngine.checkAchievementsAndBucketList(
            working.copy(
                rngStep = rng.step,
                lifeLog = (working.lifeLog + LifeLogEntry(working.age, "Hookup: ${candidate.name}", msg, "love")).takeLast(160)
            )
        )
        return ActionOutcome(finalState, msg, listOf(StatDelta("happiness", "Happiness", 11)), majorHaptic = major)
    }

    // ---------------- GOD MODE (FREE!) ----------------

    fun godEditSelf(
        state: GameState,
        health: Int,
        happiness: Int,
        smarts: Int,
        looks: Int,
        karma: Int,
        fame: Int,
        specialTalent: String
    ): ActionOutcome {
        val next = lifeEngine.checkAchievementsAndBucketList(
            state.copy(
                health = health.coerceIn(1, 100),
                happiness = happiness.coerceIn(0, 100),
                smarts = smarts.coerceIn(0, 100),
                looks = looks.coerceIn(0, 100),
                karma = karma.coerceIn(0, 100),
                fame = fame.coerceIn(0, 100),
                specialTalent = specialTalent,
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "God Mode Activated", "Rewrote your stats & set Special Talent to $specialTalent.", "life")).takeLast(160)
            )
        )
        return ActionOutcome(next, "God Mode applied! Your stats & talent have been updated.", majorHaptic = true)
    }

    fun godEditNpc(state: GameState, npcId: String, relationship: Int, looks: Int, wealth: Int): ActionOutcome {
        val npc = state.relationships.firstOrNull { it.id == npcId } ?: return ActionOutcome(state, "NPC not found.")
        val updated = state.relationships.map {
            if (it.id == npcId) it.copy(
                relationship = relationship.coerceIn(0, 100),
                looks = looks.coerceIn(0, 100),
                wealth = wealth.coerceIn(0, 100)
            ) else it
        }
        val next = state.copy(
            relationships = updated,
            lifeLog = (state.lifeLog + LifeLogEntry(state.age, "God Mode: ${npc.name}", "Edited ${npc.name}'s Bond ($relationship%), Looks ($looks%), and Wealth ($wealth%).", "life")).takeLast(160)
        )
        return ActionOutcome(next, "Updated ${npc.name} via God Mode!", majorHaptic = true)
    }

    // ---------------- ROYALTY (FREE!) ----------------

    fun royalAction(state: GameState, action: String): ActionOutcome {
        if (!state.isRoyal) return ActionOutcome(state, "You are not currently a member of a Royal Family.")
        val country = lifeEngine.countryFor(state.countryId)
        val rng = SeededRng(state.seed, state.rngStep)
        return when (action) {
            "decree" -> {
                val popular = rng.nextBoolean(0.60)
                val respectDelta = if (popular) 10 else -12
                val nextRespect = (state.royalRespect + respectDelta).coerceIn(0, 100)
                val msg = if (popular) "Your Royal Decree thrilled the public! Respect +10%." else "Citizens protested your Royal Decree! Respect -12%."
                val next = state.copy(
                    royalRespect = nextRespect,
                    fame = (state.fame + 4).coerceAtMost(100),
                    rngStep = rng.step,
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Royal Decree", msg, "life")).takeLast(160)
                )
                ActionOutcome(next, msg, majorHaptic = true)
            }
            "charity" -> {
                val cost = LifeEngine.localPrice(12000.0, country)
                if (state.money < cost) return ActionOutcome(state, "Need ${LifeEngine.formatMoney(cost, country)} to host a Royal Charity Gala.")
                val next = state.copy(
                    money = state.money - cost,
                    royalRespect = (state.royalRespect + 14).coerceAtMost(100),
                    karma = (state.karma + 12).coerceAtMost(100),
                    fame = (state.fame + 6).coerceAtMost(100),
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Royal Charity Gala", "Donated ${LifeEngine.formatMoney(cost, country)} to national charities. Respect soared!", "life")).takeLast(160)
                )
                ActionOutcome(next, "Royal Charity Gala was a smash hit! Respect +14%, Karma +12.", majorHaptic = true)
            }
            "exert_power" -> {
                val next = state.copy(
                    heat = 0,
                    jailYearsLeft = 0,
                    bailAmount = 0.0,
                    royalRespect = (state.royalRespect - 15).coerceAtLeast(0),
                    karma = (state.karma - 10).coerceAtLeast(0),
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Exerted Royal Power", "You invoked sovereign immunity to wipe police Heat and walk free! Respect -15%.", "crime")).takeLast(160)
                )
                ActionOutcome(next, "Sovereign immunity invoked! Police Heat & arrest cleared (Respect -15%).", majorHaptic = true)
            }
            "abdicate" -> {
                val next = state.copy(
                    royalRank = -1,
                    fame = (state.fame - 20).coerceAtLeast(0),
                    happiness = (state.happiness + 10).coerceAtMost(100),
                    stress = (state.stress - 20).coerceAtLeast(0),
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Abdicated the Throne", "You gave up your royal title to live life as a commoner.", "life")).takeLast(160)
                )
                ActionOutcome(next, "You abdicated your royal title and stepped down!", majorHaptic = true)
            }
            else -> ActionOutcome(state, "Unknown royal action.")
        }
    }

    // ---------------- POLITICS & ELECTIONS (FREE!) ----------------

    fun runForOffice(state: GameState, office: PoliticalOfficeDef): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "Cannot campaign from prison.")
        if (state.criminalRecord) return ActionOutcome(state, "Voters rejected your filing due to a criminal record.")
        if (state.age < office.minAge) return ActionOutcome(state, "Must be at least ${office.minAge} to run for ${office.name}.")
        if (state.educationLevel < office.minEducation) return ActionOutcome(state, "Need a higher degree to qualify for ${office.name}.")
        val country = lifeEngine.countryFor(state.countryId)
        val cost = LifeEngine.localPrice(office.campaignCost, country)
        if (state.money < cost) return ActionOutcome(state, "Campaigning for ${office.name} requires ${LifeEngine.formatMoney(cost, country)}.")

        val rng = SeededRng(state.seed, state.rngStep)
        val score = (state.smarts * 0.35 + state.looks * 0.15 + state.fame * 0.30 + state.karma * 0.20) / 100.0
        val winProb = (score * (1.0 - office.level * 0.14) + 0.12).coerceIn(0.15, 0.88)

        return if (rng.nextBoolean(winProb)) {
            val msg = "ELECTED! You won the race for ${office.name} (${office.termYears}-year term)!"
            val next = lifeEngine.checkAchievementsAndBucketList(
                state.copy(
                    money = state.money - cost,
                    politicalOfficeId = office.id,
                    politicalYearsLeft = office.termYears,
                    politicalApproval = rng.nextInt(54, 78),
                    fame = (state.fame + office.level * 12).coerceAtMost(100),
                    happiness = (state.happiness + 15).coerceAtMost(100),
                    rngStep = rng.step,
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Won Election: ${office.name}", msg, "career")).takeLast(160)
                )
            )
            ActionOutcome(next, msg, majorHaptic = true)
        } else {
            val msg = "Lost the election for ${office.name}. Spent ${LifeEngine.formatMoney(cost, country)} on the campaign."
            val next = state.copy(
                money = state.money - cost,
                happiness = (state.happiness - 10).coerceAtLeast(0),
                stress = (state.stress + 10).coerceAtMost(100),
                fame = (state.fame + 4).coerceAtMost(100),
                rngStep = rng.step,
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Lost Election", msg, "career")).takeLast(160)
            )
            ActionOutcome(next, msg, majorHaptic = true)
        }
    }

    fun politicalAction(state: GameState, action: String): ActionOutcome {
        val officeId = state.politicalOfficeId ?: return ActionOutcome(state, "You are not currently holding office.")
        val office = data.politicalOffices.firstOrNull { it.id == officeId } ?: return ActionOutcome(state, "Office not found.")
        val country = lifeEngine.countryFor(state.countryId)
        val rng = SeededRng(state.seed, state.rngStep)
        return when (action) {
            "rally" -> {
                val boost = rng.nextInt(5, 13)
                val next = state.copy(
                    politicalApproval = (state.politicalApproval + boost).coerceAtMost(100),
                    fame = (state.fame + 3).coerceAtMost(100),
                    energy = (state.energy - 8).coerceAtLeast(0),
                    rngStep = rng.step,
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Town Hall Rally", "Held a packed rally as ${office.name}. Approval +$boost%.", "career")).takeLast(160)
                )
                ActionOutcome(next, "Rally energized voters! Approval +$boost%.")
            }
            "policy" -> {
                val passed = rng.nextBoolean(0.68)
                val delta = if (passed) 9 else -7
                val msg = if (passed) "Passed a landmark reform bill! Approval +9%." else "Your bill stalled in committee. Approval -7%."
                val next = state.copy(
                    politicalApproval = (state.politicalApproval + delta).coerceIn(5, 100),
                    rngStep = rng.step,
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Legislation", msg, "career")).takeLast(160)
                )
                ActionOutcome(next, msg, majorHaptic = passed)
            }
            "bribe" -> {
                val kickback = (office.salaryUsd * 0.45 * country.salaryScale).coerceAtLeast(4000.0 * country.costOfLiving)
                if (rng.nextBoolean(0.28)) {
                    val msg = "IMPEACHED! Journalists exposed your lobbyist kickback! Removed from ${office.name} and fined."
                    val next = state.copy(
                        politicalOfficeId = null,
                        politicalYearsLeft = 0,
                        money = state.money - kickback * 0.5,
                        karma = (state.karma - 20).coerceAtLeast(0),
                        heat = (state.heat + 25).coerceAtMost(100),
                        rngStep = rng.step,
                        lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Political Scandal!", msg, "crime")).takeLast(160)
                    )
                    ActionOutcome(next, msg, majorHaptic = true)
                } else {
                    val msg = "Pocketed ${LifeEngine.formatMoney(kickback, country)} in dark-money lobbyist contributions."
                    val next = state.copy(
                        money = state.money + kickback,
                        totalMoneyEarned = state.totalMoneyEarned + kickback,
                        karma = (state.karma - 12).coerceAtLeast(0),
                        politicalApproval = (state.politicalApproval - 4).coerceAtLeast(5),
                        rngStep = rng.step,
                        lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Secret Kickback", msg, "crime")).takeLast(160)
                    )
                    ActionOutcome(next, msg, majorHaptic = true)
                }
            }
            "resign" -> {
                val next = state.copy(
                    politicalOfficeId = null,
                    politicalYearsLeft = 0,
                    stress = (state.stress - 15).coerceAtLeast(0),
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Resigned from Office", "Stepped down as ${office.name}.", "career")).takeLast(160)
                )
                ActionOutcome(next, "Resigned as ${office.name}.", majorHaptic = true)
            }
            else -> ActionOutcome(state, "Unknown political action.")
        }
    }

    // ---------------- BUSINESS / CEO EXPANSION (FREE!) ----------------

    fun startBusiness(state: GameState, def: BusinessDef): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "Cannot incorporate a company from prison.")
        if (state.age < 18) return ActionOutcome(state, "Must be 18+ to start a company.")
        if (state.ownedBusiness != null) return ActionOutcome(state, "Sell your current company first.")
        val country = lifeEngine.countryFor(state.countryId)
        val cost = LifeEngine.localPrice(def.startupCost, country)
        if (state.money < cost) return ActionOutcome(state, "Need ${LifeEngine.formatMoney(cost, country)} startup capital for ${def.name}.")

        val biz = OwnedBusiness(
            defId = def.id,
            name = "${state.lastName} ${def.name}",
            sector = def.sector,
            staff = 3,
            capital = cost,
            valuation = cost * 1.10,
            lastProfit = 0.0,
            yearsRunning = 0,
            marketingLevel = 1,
            priceMargin = 0.22
        )
        val msg = "Founded ${biz.name} (${def.sector}) with ${LifeEngine.formatMoney(cost, country)} capital!"
        val next = lifeEngine.checkAchievementsAndBucketList(
            state.copy(
                money = state.money - cost,
                ownedBusiness = biz,
                happiness = (state.happiness + 12).coerceAtMost(100),
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Founded ${biz.name}", msg, "money")).takeLast(160)
            )
        )
        return ActionOutcome(next, msg, majorHaptic = true)
    }

    fun manageBusiness(state: GameState, action: String): ActionOutcome {
        val biz = state.ownedBusiness ?: return ActionOutcome(state, "You don't own a business yet.")
        val country = lifeEngine.countryFor(state.countryId)
        return when (action) {
            "hire_staff" -> {
                val cost = LifeEngine.localPrice(4500.0, country)
                if (state.money < cost) return ActionOutcome(state, "Hiring & onboarding costs ${LifeEngine.formatMoney(cost, country)}.")
                val updated = biz.copy(staff = (biz.staff + 3).coerceAtMost(120))
                ActionOutcome(state.copy(money = state.money - cost, ownedBusiness = updated), "Hired 3 new team members (Total Staff: ${updated.staff}).")
            }
            "boost_marketing" -> {
                val cost = LifeEngine.localPrice(6500.0 * biz.marketingLevel, country)
                if (state.money < cost) return ActionOutcome(state, "Marketing campaign costs ${LifeEngine.formatMoney(cost, country)}.")
                val updated = biz.copy(marketingLevel = (biz.marketingLevel + 1).coerceAtMost(10))
                ActionOutcome(state.copy(money = state.money - cost, ownedBusiness = updated), "Upgraded marketing to Level ${updated.marketingLevel}!")
            }
            "raise_margin" -> {
                val updated = biz.copy(priceMargin = (biz.priceMargin + 0.05).coerceAtMost(0.55))
                ActionOutcome(state.copy(ownedBusiness = updated), "Raised profit margin to ${(updated.priceMargin * 100).roundToInt()}% (higher unit profit, lower demand).")
            }
            "lower_margin" -> {
                val updated = biz.copy(priceMargin = (biz.priceMargin - 0.05).coerceAtLeast(0.08))
                ActionOutcome(state.copy(ownedBusiness = updated), "Lowered profit margin to ${(updated.priceMargin * 100).roundToInt()}% (boosts customer volume).")
            }
            "sell_company" -> {
                val proceeds = biz.valuation
                val msg = "EXIT! Sold ${biz.name} for ${LifeEngine.formatMoney(proceeds, country)}!"
                val next = lifeEngine.checkAchievementsAndBucketList(
                    state.copy(
                        money = state.money + proceeds,
                        totalMoneyEarned = state.totalMoneyEarned + proceeds,
                        ownedBusiness = null,
                        happiness = (state.happiness + 18).coerceAtMost(100),
                        fame = (state.fame + 10).coerceAtMost(100),
                        lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Company Sold!", msg, "money")).takeLast(160)
                    )
                )
                ActionOutcome(next, msg, majorHaptic = true)
            }
            else -> ActionOutcome(state, "Unknown business action.")
        }
    }

    // ---------------- LANDLORD EXPANSION (FREE!) ----------------

    fun landlordAction(state: GameState, instanceId: String, action: String): ActionOutcome {
        val asset = state.ownedAssets.firstOrNull { it.instanceId == instanceId }
            ?: return ActionOutcome(state, "Property not found.")
        if (asset.category != "Real Estate") return ActionOutcome(state, "Only Real Estate properties can be rented out.")
        val country = lifeEngine.countryFor(state.countryId)
        return when (action) {
            "toggle_rent" -> {
                val nowRented = !asset.isRentedOut
                val monthlyRent = if (nowRented) (asset.currentValue * 0.0062).coerceAtLeast(LifeEngine.localPrice(450.0, country)) else 0.0
                val updated = state.ownedAssets.map {
                    if (it.instanceId == instanceId) it.copy(isRentedOut = nowRented, monthlyTenantRent = monthlyRent) else it
                }
                val msg = if (nowRented) {
                    "Signed a tenant for ${asset.name} at ${LifeEngine.formatMoney(monthlyRent, country)}/mo!"
                } else {
                    "Evicted tenant from ${asset.name}. Property is now vacant."
                }
                val next = state.copy(
                    ownedAssets = updated,
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, if (nowRented) "New Tenant" else "Tenant Evicted", msg, "money")).takeLast(160)
                )
                ActionOutcome(next, msg, majorHaptic = true)
            }
            "renovate" -> {
                val cost = (asset.currentValue * 0.08).coerceAtLeast(LifeEngine.localPrice(2500.0, country))
                if (state.money < cost) return ActionOutcome(state, "Renovating ${asset.name} costs ${LifeEngine.formatMoney(cost, country)}.")
                val newValue = asset.currentValue * 1.13
                val newRent = if (asset.isRentedOut) newValue * 0.0065 else 0.0
                val updated = state.ownedAssets.map {
                    if (it.instanceId == instanceId) it.copy(condition = 100, currentValue = newValue, monthlyTenantRent = newRent) else it
                }
                val msg = "Renovated ${asset.name} for ${LifeEngine.formatMoney(cost, country)}! Value jumped to ${LifeEngine.formatMoney(newValue, country)}."
                ActionOutcome(
                    state.copy(
                        money = state.money - cost,
                        ownedAssets = updated,
                        lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Property Renovated", msg, "money")).takeLast(160)
                    ),
                    msg,
                    majorHaptic = true
                )
            }
            else -> ActionOutcome(state, "Unknown landlord action.")
        }
    }

    // ---------------- FAME STUDIO (FREE!) ----------------

    fun performFameAction(state: GameState, action: FameActionDef): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "No celebrity bookings while in prison.")
        if (state.fame < action.minFame) {
            return ActionOutcome(state, "${action.name} requires at least ${action.minFame}% Fame (yours: ${state.fame}%).")
        }
        val country = lifeEngine.countryFor(state.countryId)
        val talentMult = if (action.talentBonus.isNotBlank() && state.specialTalent == action.talentBonus) 1.35 else 1.0
        val gross = action.payout * country.salaryScale * talentMult
        val net = gross * (1.0 - country.taxRate)
        val msg = "${action.name} was a hit! Earned ${LifeEngine.formatMoney(net, country)} after tax & +${action.fameGain} Fame."
        val next = lifeEngine.checkAchievementsAndBucketList(
            state.copy(
                money = state.money + net,
                totalMoneyEarned = state.totalMoneyEarned + net,
                fame = (state.fame + action.fameGain).coerceAtMost(100),
                happiness = (state.happiness + 8).coerceAtMost(100),
                energy = (state.energy - 10).coerceAtLeast(0),
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Fame: ${action.name}", msg, "career")).takeLast(160)
            )
        )
        return ActionOutcome(
            next,
            msg,
            listOf(StatDelta("money", "Payout", net.roundToInt(), net), StatDelta("fame", "Fame", action.fameGain)),
            majorHaptic = true
        )
    }
}
