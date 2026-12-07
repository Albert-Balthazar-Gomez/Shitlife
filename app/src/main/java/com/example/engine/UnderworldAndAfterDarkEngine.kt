package com.example.engine

import com.example.data.model.AfterDarkActionDef
import com.example.data.model.BlackMarketItemDef
import com.example.data.model.GameState
import com.example.data.model.LifeLogEntry
import com.example.data.model.OwnedItem
import com.example.data.model.PrisonGangDef
import com.example.data.model.ShitLifeData
import com.example.data.model.StatDelta
import com.example.data.model.SyndicateDef
import com.example.data.model.SyndicateMissionDef
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Modular engine for Underworld (Syndicates, Heat, Black Market, Prison Gangs, Witness Protection)
 * and After Dark (18+ text-based romance, nightlife, scandals, Spicy Creator Studio).
 * 100% driven by tables inside assets/shitlife_data.json.
 */
class UnderworldAndAfterDarkEngine(private val lifeEngine: LifeEngine) {
    private val data: ShitLifeData get() = lifeEngine.data

    // ---------------- UNDERWORLD & SYNDICATES ----------------

    fun joinSyndicate(state: GameState, syndicate: SyndicateDef): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "You cannot join a syndicate from behind bars.")
        if (state.syndicateId != null) return ActionOutcome(state, "You already belong to a syndicate. Leave it first.")
        if (!ConditionEvaluator.matches(syndicate.joinRequirements, state)) {
            return ActionOutcome(state, "${syndicate.name} rejected your application: requirements not met.")
        }
        val title = syndicate.ranks.firstOrNull() ?: "Associate"
        val msg = "Initiated into ${syndicate.name} as a $title!"
        val next = lifeEngine.checkAchievementsAndBucketList(
            state.copy(
                syndicateId = syndicate.id,
                syndicateRank = 0,
                syndicateStanding = 20,
                heat = (state.heat + 10).coerceAtMost(100),
                karma = (state.karma - 12).coerceAtLeast(0),
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Joined ${syndicate.name}", msg, "crime")).takeLast(160)
            )
        )
        return ActionOutcome(next, msg, listOf(StatDelta("karma", "Karma", -12)), majorHaptic = true)
    }

    fun leaveSyndicate(state: GameState): ActionOutcome {
        val synId = state.syndicateId ?: return ActionOutcome(state, "You aren't in a syndicate.")
        val synName = data.syndicates.firstOrNull { it.id == synId }?.name ?: "Syndicate"
        val rng = SeededRng(state.seed, state.rngStep)
        val partingTax = (state.money * 0.10).coerceIn(0.0, 25000.0)
        val next = state.copy(
            syndicateId = null,
            syndicateRank = 0,
            syndicateStanding = 0,
            money = state.money - partingTax,
            health = (state.health - 8).coerceAtLeast(10),
            stress = (state.stress + 10).coerceAtMost(100),
            rngStep = rng.step,
            lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Left $synName", "Walked away from $synName after paying a parting 'retirement fee'.", "crime")).takeLast(160)
        )
        return ActionOutcome(next, "You left $synName alive (barely).", majorHaptic = true)
    }

    fun runSyndicateMission(state: GameState, mission: SyndicateMissionDef): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "Cannot run syndicate ops while in prison.")
        val synId = state.syndicateId ?: return ActionOutcome(state, "Join a syndicate first to run underworld ops.")
        val syn = data.syndicates.firstOrNull { it.id == synId } ?: return ActionOutcome(state, "Syndicate not found.")
        if (state.syndicateRank < mission.minRank) {
            val reqTitle = syn.ranks.getOrNull(mission.minRank) ?: "Rank ${mission.minRank + 1}"
            return ActionOutcome(state, "Requires syndicate rank: $reqTitle.")
        }

        val rng = SeededRng(state.seed, state.rngStep)
        val country = lifeEngine.countryFor(state.countryId)
        val mafiaBonus = if (state.specialTalent == "Mafia") 0.09 else 0.0
        val gearBonus = (if (state.ownedItems.any { it.defId == "police_scanner" }) 0.06 else 0.0) +
            (if (state.ownedItems.any { it.defId == "armored_van" }) 0.06 else 0.0)
        val heatPenalty = if (state.heat >= 70) -0.10 else 0.0
        val successChance = (mission.baseSuccess + (state.smarts - 50) / 350.0 + mafiaBonus + gearBonus + heatPenalty).coerceIn(0.15, 0.94)

        return if (rng.nextBoolean(successChance)) {
            val payout = mission.payout * 0.55 * country.salaryScale * (0.85 + rng.nextDouble() * 0.35)
            var nextStanding = state.syndicateStanding + mission.standingGain
            var nextRank = state.syndicateRank
            var promoMsg = ""
            if (nextStanding >= 100 && nextRank < syn.ranks.lastIndex) {
                nextRank++
                nextStanding = 20
                promoMsg = " PROMOTED to ${syn.ranks[nextRank]}!"
            } else {
                nextStanding = nextStanding.coerceAtMost(100)
            }
            val msg = "Op '${mission.name}' succeeded! Scored ${LifeEngine.formatMoney(payout, country)} (+${mission.standingGain} Standing, +${mission.heatGain}% Heat).$promoMsg"
            val next = lifeEngine.checkAchievementsAndBucketList(
                state.copy(
                    money = state.money + payout,
                    totalMoneyEarned = state.totalMoneyEarned + payout,
                    syndicateStanding = nextStanding,
                    syndicateRank = nextRank,
                    heat = (state.heat + mission.heatGain).coerceAtMost(100),
                    karma = (state.karma - 8).coerceAtLeast(0),
                    happiness = (state.happiness + 8).coerceAtMost(100),
                    stress = (state.stress + 7).coerceAtMost(100),
                    totalCrimesCommitted = state.totalCrimesCommitted + 1,
                    rngStep = rng.step,
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Syndicate Op: ${mission.name}", msg, "crime")).takeLast(160)
                )
            )
            ActionOutcome(
                next,
                msg,
                listOf(StatDelta("money", "Op Payout", payout.roundToInt(), payout), StatDelta("karma", "Karma", -8)),
                majorHaptic = true
            )
        } else {
            val fine = LifeEngine.localPrice((mission.payout * 0.40).coerceAtLeast(4000.0), country)
            val years = max(1, mission.jailYears)
            val msg = "AMBUSHED on '${mission.name}'! Sentenced to $years yrs + ${LifeEngine.formatMoney(fine, country)} fine."
            val next = lifeEngine.checkAchievementsAndBucketList(
                state.copy(
                    money = state.money - fine,
                    jailYearsLeft = years,
                    bailAmount = fine * 2.2,
                    criminalRecord = true,
                    currentCareerId = null,
                    salary = 0.0,
                    heat = (state.heat + mission.heatGain).coerceAtMost(100),
                    syndicateStanding = (state.syndicateStanding - 12).coerceAtLeast(0),
                    happiness = (state.happiness - 18).coerceAtLeast(0),
                    stress = (state.stress + 18).coerceAtMost(100),
                    totalCrimesCommitted = state.totalCrimesCommitted + 1,
                    rngStep = rng.step,
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Op Busted: ${mission.name}", msg, "crime")).takeLast(160)
                )
            )
            ActionOutcome(next, msg, majorHaptic = true)
        }
    }

    fun bribePolice(state: GameState): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "Use 'Bribe Guard' while locked up.")
        if (state.heat <= 0) return ActionOutcome(state, "Your police Heat is already 0%.")
        val country = lifeEngine.countryFor(state.countryId)
        val cost = LifeEngine.localPrice(5500.0 + (state.heat * 100.0), country)
        if (state.money < cost) {
            return ActionOutcome(state, "Bribing precinct detectives costs ${LifeEngine.formatMoney(cost, country)}.")
        }
        val rng = SeededRng(state.seed, state.rngStep)
        return if (rng.nextBoolean(0.82)) {
            val nextHeat = (state.heat - 35).coerceAtLeast(0)
            val msg = "Paid ${LifeEngine.formatMoney(cost, country)} under the table. Case files 'vanished'! Heat dropped to $nextHeat%."
            val next = state.copy(
                money = state.money - cost,
                heat = nextHeat,
                karma = (state.karma - 8).coerceAtLeast(0),
                stress = (state.stress - 10).coerceAtLeast(0),
                rngStep = rng.step,
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Bribed Precinct", msg, "crime")).takeLast(160)
            )
            ActionOutcome(next, msg, listOf(StatDelta("money", "Bribe", -cost.roundToInt(), -cost)), majorHaptic = true)
        } else {
            val nextHeat = (state.heat + 12).coerceAtMost(100)
            val msg = "Internal Affairs was listening! You lost ${LifeEngine.formatMoney(cost, country)} and Heat spiked to $nextHeat%!"
            val next = state.copy(
                money = state.money - cost,
                heat = nextHeat,
                stress = (state.stress + 12).coerceAtMost(100),
                rngStep = rng.step,
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Bribe Backfired", msg, "crime")).takeLast(160)
            )
            ActionOutcome(next, msg, majorHaptic = true)
        }
    }

    fun launderMoney(state: GameState): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "Cannot launder funds from prison.")
        val country = lifeEngine.countryFor(state.countryId)
        val minCash = LifeEngine.localPrice(4500.0, country)
        if (state.money < minCash) return ActionOutcome(state, "Need at least ${LifeEngine.formatMoney(minCash, country)} cash on hand to run a wash.")
        val fee = (state.money * 0.15).coerceIn(LifeEngine.localPrice(1500.0, country), LifeEngine.localPrice(60000.0, country))
        val nextHeat = (state.heat - 25).coerceAtLeast(0)
        val msg = "Cleaned cash through car washes & art shells for a ${LifeEngine.formatMoney(fee, country)} cut. Heat dropped to $nextHeat%."
        val next = state.copy(
            money = state.money - fee,
            heat = nextHeat,
            smarts = (state.smarts + 2).coerceAtMost(100),
            stress = (state.stress - 8).coerceAtLeast(0),
            lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Money Laundered", msg, "crime")).takeLast(160)
        )
        return ActionOutcome(next, msg, listOf(StatDelta("smarts", "Smarts", 2)))
    }

    fun enterWitnessProtection(state: GameState): ActionOutcome {
        if (!state.inSyndicate && state.heat < 40 && !state.criminalRecord) {
            return ActionOutcome(state, "Only syndicate members or wanted suspects qualify for Witness Protection.")
        }
        val rng = SeededRng(state.seed, state.rngStep)
        val newFirst = lifeEngine.pickFirstName(rng, state.gender)
        val newLast = rng.pick(data.names.last)
        val destCountry = rng.pick(data.countries.filter { it.id != state.countryId }.ifEmpty { data.countries })
        val msg = "Turned state's witness! New identity: $newFirst $newLast in ${destCountry.name}. Criminal record & Heat wiped clean!"
        val next = lifeEngine.checkAchievementsAndBucketList(
            state.copy(
                firstName = newFirst,
                lastName = newLast,
                countryId = destCountry.id,
                syndicateId = null,
                syndicateRank = 0,
                syndicateStanding = 0,
                jailYearsLeft = 0,
                criminalRecord = false,
                heat = 0,
                currentCareerId = null,
                salary = 0.0,
                statuses = ((state.statuses - "escaped_convict") + "witness_protection").distinct(),
                stress = (state.stress - 20).coerceAtLeast(0),
                rngStep = rng.step,
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Witness Protection", msg, "crime")).takeLast(160)
            )
        )
        return ActionOutcome(next, msg, majorHaptic = true)
    }

    fun buyBlackMarketItem(state: GameState, item: BlackMarketItemDef): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "Cannot visit the Black Market from prison.")
        val country = lifeEngine.countryFor(state.countryId)
        val localPrice = LifeEngine.localPrice(item.price, country)
        if (state.money < localPrice) {
            return ActionOutcome(state, "Need ${LifeEngine.formatMoney(localPrice, country)} in cash.")
        }
        val rng = SeededRng(state.seed, state.rngStep)
        val stingChance = (item.stingChance - if (state.inSyndicate) 0.04 else 0.0).coerceIn(0.03, 0.40)

        if (rng.nextBoolean(stingChance)) {
            val years = rng.nextInt(3, 8)
            val fine = localPrice * 0.5
            val msg = "UNDERCOVER STING! The dealer buying '${item.name}' was a federal agent! $years yrs in prison!"
            val next = lifeEngine.checkAchievementsAndBucketList(
                state.copy(
                    money = state.money - fine,
                    jailYearsLeft = years,
                    bailAmount = localPrice * 2.0,
                    criminalRecord = true,
                    currentCareerId = null,
                    salary = 0.0,
                    heat = (state.heat + 20).coerceAtMost(100),
                    happiness = (state.happiness - 18).coerceAtLeast(0),
                    rngStep = rng.step,
                    lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Black Market Sting!", msg, "crime")).takeLast(160)
                )
            )
            return ActionOutcome(next, msg, majorHaptic = true)
        }

        val working = state.copy(money = state.money - localPrice, rngStep = rng.step)
        val res = EffectApplier.apply(working, item.effects, data)
        val owned = OwnedItem(
            instanceId = "bm_${state.age}_${rng.nextInt(99999)}",
            defId = item.id,
            name = item.name,
            type = "Black Market",
            value = localPrice * 0.75
        )
        val nextStatuses = if (item.id == "fake_passport") {
            res.state.statuses - "escaped_convict"
        } else res.state.statuses

        val nextHeat = (res.state.heat + item.heatDelta).coerceIn(0, 100)
        val extraNote = if (item.id == "fake_passport") " Escaped status cleared & Heat slashed!" else ""
        val msg = "Bought ${item.name} from the Black Market for ${LifeEngine.formatMoney(localPrice, country)}!$extraNote"
        val next = lifeEngine.checkAchievementsAndBucketList(
            res.state.copy(
                ownedItems = res.state.ownedItems + owned,
                statuses = nextStatuses,
                heat = nextHeat,
                blackMarketBought = res.state.blackMarketBought + 1,
                lifeLog = (res.state.lifeLog + LifeLogEntry(state.age, "Black Market: ${item.name}", msg, "crime")).takeLast(160)
            )
        )
        return ActionOutcome(next, msg, res.deltas, majorHaptic = true)
    }

    // ---------------- PRISON GANGS & BRIBES ----------------

    fun joinPrisonGang(state: GameState, gang: PrisonGangDef): ActionOutcome {
        if (!state.inJail) return ActionOutcome(state, "You can only join a prison gang while incarcerated.")
        val res = EffectApplier.apply(state, gang.effects, data)
        val msg = "Joined ${gang.name} in the yard! ${gang.perk}"
        val next = res.state.copy(
            prisonGangId = gang.id,
            lifeLog = (res.state.lifeLog + LifeLogEntry(state.age, "Joined ${gang.name}", msg, "crime")).takeLast(160)
        )
        return ActionOutcome(next, msg, res.deltas, majorHaptic = true)
    }

    fun prisonBribeGuard(state: GameState): ActionOutcome {
        if (!state.inJail) return ActionOutcome(state, "You aren't in prison.")
        val country = lifeEngine.countryFor(state.countryId)
        val fee = LifeEngine.localPrice(4000.0, country)
        if (state.money < fee) return ActionOutcome(state, "Bribing a guard takes ${LifeEngine.formatMoney(fee, country)}.")
        val rng = SeededRng(state.seed, state.rngStep)
        return if (rng.nextBoolean(0.62)) {
            val cut = rng.nextInt(1, 3)
            val nextJail = (state.jailYearsLeft - cut).coerceAtLeast(0)
            val msg = if (nextJail == 0) "Guard 'lost' your release paperwork—you walked right out!" else "Guard shaved $cut year(s) off your sentence!"
            val next = state.copy(
                money = state.money - fee,
                jailYearsLeft = nextJail,
                prisonGangId = if (nextJail == 0) null else state.prisonGangId,
                rngStep = rng.step,
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Bribed Prison Guard", msg, "crime")).takeLast(160)
            )
            ActionOutcome(next, msg, majorHaptic = true)
        } else {
            val msg = "Guard pocketed your ${LifeEngine.formatMoney(fee, country)} and reported you! +1 year added."
            val next = state.copy(
                money = state.money - fee,
                jailYearsLeft = state.jailYearsLeft + 1,
                rngStep = rng.step,
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Guard Bribe Failed", msg, "crime")).takeLast(160)
            )
            ActionOutcome(next, msg, majorHaptic = true)
        }
    }

    // ---------------- AFTER DARK (18+) & SPICY STUDIO ----------------

    fun toggleProtectionDefault(state: GameState): ActionOutcome {
        val nextVal = !state.useProtectionDefault
        return ActionOutcome(
            state.copy(useProtectionDefault = nextVal),
            if (nextVal) "Protection ON (majorly lowers STD & surprise baby risk)." else "Protection OFF (high risk, high chaos!)."
        )
    }

    fun toggleSpicyAccount(state: GameState): ActionOutcome {
        if (state.age < 18) return ActionOutcome(state, "Must be 18+ to launch a Spicy Creator Studio.")
        if (state.inJail) return ActionOutcome(state, "Cannot manage a Spicy Studio from prison.")
        val nowActive = !state.spicyAccountActive
        val msg = if (nowActive) {
            "Launched your Spicy Subscription Studio! Post glamour sets to grow paying fans."
        } else {
            "Deactivated your Spicy Subscription Studio."
        }
        val next = state.copy(
            spicyAccountActive = nowActive,
            lifeLog = (state.lifeLog + LifeLogEntry(state.age, if (nowActive) "Launched Spicy Studio" else "Closed Spicy Studio", msg, "love")).takeLast(160)
        )
        return ActionOutcome(next, msg, majorHaptic = true)
    }

    fun postSpicyContent(state: GameState): ActionOutcome {
        if (state.age < 18) return ActionOutcome(state, "Must be 18+ to post Spicy Studio sets.")
        if (state.inJail) return ActionOutcome(state, "Cannot film Spicy Studio sets in prison.")
        if (!state.spicyAccountActive) return ActionOutcome(state, "Launch your Spicy Creator Studio first!")

        val rng = SeededRng(state.seed, state.rngStep)
        val country = lifeEngine.countryFor(state.countryId)
        val viralChance = (0.15 + state.looks / 380.0 + state.fame / 420.0).coerceIn(0.12, 0.50)
        val viral = rng.nextBoolean(viralChance)
        val subGain = if (viral) rng.nextInt(500, 2600).toLong() else rng.nextInt(45, 380).toLong()
        val tipCash = (((subGain * 0.45) + (state.spicySubscribers * 0.08)) * country.salaryScale)
            .coerceIn(LifeEngine.localPrice(60.0, country), LifeEngine.localPrice(14000.0, country))
        val dramaRoll = rng.nextBoolean(0.22)

        val rels = if (dramaRoll) {
            state.relationships.map { npc ->
                if (npc.isAlive && (npc.role == "mother" || npc.role == "father")) {
                    npc.copy(relationship = (npc.relationship - 8).coerceAtLeast(0))
                } else npc
            }
        } else state.relationships

        val msg = buildString {
            if (viral) append("VIRAL SPICY DROP! +$subGain subs & ${LifeEngine.formatMoney(tipCash, country)} in tips! ")
            else append("Posted a fresh glamour set! +$subGain subs & ${LifeEngine.formatMoney(tipCash, country)} in tips. ")
            if (dramaRoll) append("A relative stumbled on your teaser link—family bond dipped!")
        }.trim()

        val next = lifeEngine.checkAchievementsAndBucketList(
            state.copy(
                spicySubscribers = state.spicySubscribers + subGain,
                money = state.money + tipCash,
                totalMoneyEarned = state.totalMoneyEarned + tipCash,
                fame = (state.fame + if (viral) 8 else 2).coerceAtMost(100),
                happiness = (state.happiness + 6).coerceAtMost(100),
                energy = (state.energy - 8).coerceAtLeast(0),
                relationships = rels,
                rngStep = rng.step,
                lifeLog = (state.lifeLog + LifeLogEntry(state.age, "Spicy Studio Post", msg, "love")).takeLast(160)
            )
        )
        return ActionOutcome(
            next,
            msg,
            listOf(StatDelta("money", "Tips", tipCash.roundToInt(), tipCash), StatDelta("fame", "Fame", if (viral) 8 else 2)),
            majorHaptic = viral
        )
    }

    fun performAfterDarkAction(state: GameState, action: AfterDarkActionDef, useProtection: Boolean): ActionOutcome {
        if (state.inJail) return ActionOutcome(state, "After Dark activities aren't available behind bars.")
        if (state.age < action.minAge) return ActionOutcome(state, "${action.name} requires age ${action.minAge}+.")
        val country = lifeEngine.countryFor(state.countryId)
        val localCost = LifeEngine.localPrice(action.cost, country)
        val localPayout = if (action.payout > 0.0) action.payout * 0.55 * country.salaryScale else 0.0
        if (state.money < localCost) {
            return ActionOutcome(state, "Need ${LifeEngine.formatMoney(localCost, country)} for ${action.name}.")
        }

        val rng = SeededRng(state.seed, state.rngStep)
        var working = state.copy(
            money = state.money - localCost + localPayout,
            totalMoneyEarned = state.totalMoneyEarned + localPayout,
            rngStep = rng.step
        )
        val res = EffectApplier.apply(working, action.effects, data)
        working = res.state
        val deltas = res.deltas.toMutableList()
        val netCash = localPayout - localCost
        if (netCash != 0.0) {
            deltas += StatDelta("money", "Cash", netCash.roundToInt(), netCash)
        }

        val isHookup = action.category in listOf("Hookup", "Nightlife", "Luxury")
        val isAffair = action.id == "secret_affair" || (working.hasPartner && action.cheatingRisk >= 0.40)
        working = working.copy(
            hookupCount = working.hookupCount + if (isHookup) 1 else 0,
            affairsCount = working.affairsCount + if (isAffair) 1 else 0
        )

        val notes = mutableListOf<String>()
        var hadDrama = false

        // 1. STD Risk (sharply cut by protection)
        val effectiveStdRisk = if (useProtection) action.stdRisk * 0.15 else action.stdRisk
        if (effectiveStdRisk > 0 && rng.nextBoolean(effectiveStdRisk)) {
            val stds = data.diseases.filter { it.category == "STD" && !working.activeDiseases.contains(it.id) }
            if (stds.isNotEmpty()) {
                val caught = rng.pick(stds)
                working = working.copy(activeDiseases = working.activeDiseases + caught.id)
                notes += "Uh oh—caught ${caught.name}! Visit a Doctor in Activities."
                hadDrama = true
            }
        }

        // 2. Surprise Pregnancy Risk (respects sterilization & birth control)
        val effectivePregRisk = when {
            working.isSterilized -> 0.0
            useProtection || working.onBirthControl -> action.pregnancyRisk * 0.06
            else -> action.pregnancyRisk
        }
        if (effectivePregRisk > 0 && !working.statuses.contains("pregnant") && !working.partnerPregnant && rng.nextBoolean(effectivePregRisk)) {
            if (working.gender == "Female") {
                working = working.copy(statuses = working.statuses + "pregnant", pregnantByName = "Mystery Fling")
                notes += "Plot twist: you got pregnant—a surprise baby is due next year!"
            } else {
                working = working.copy(partnerPregnant = true, pregnantPartnerName = "Mystery Fling")
                notes += "Plot twist: you impregnated your fling—a surprise baby is due next year!"
            }
            hadDrama = true
        }

        // 3. Partner Cheating Drama
        if (working.hasPartner && action.cheatingRisk > 0 && rng.nextBoolean(action.cheatingRisk)) {
            val partner = working.relationships.firstOrNull { it.isAlive && (it.role == "partner" || it.role == "spouse") }
            if (partner != null) {
                val nextBond = (partner.relationship - 38).coerceAtLeast(0)
                val updatedRels = if (nextBond <= 12) {
                    notes += "${partner.name} found out and dumped you on the spot!"
                    working.relationships.filterNot { it.id == partner.id }
                } else {
                    notes += "${partner.name} got furious when rumors leaked (Bond dropped to $nextBond%)."
                    working.relationships.map { if (it.id == partner.id) it.copy(relationship = nextBond) else it }
                }
                working = working.copy(
                    relationships = updatedRels,
                    stress = (working.stress + 14).coerceAtMost(100),
                    happiness = (working.happiness - 10).coerceAtLeast(0)
                )
                hadDrama = true
            }
        }

        // 4. Tabloid / Social Scandal
        if (action.scandalRisk > 0 && rng.nextBoolean(action.scandalRisk)) {
            working = working.copy(
                fame = (working.fame + 7).coerceAtMost(100),
                karma = (working.karma - 5).coerceAtLeast(0),
                stress = (working.stress + 6).coerceAtMost(100)
            )
            hadDrama = true
        }

        val leadText = if (hadDrama && action.flavorDrama.isNotBlank()) action.flavorDrama else action.flavorSuccess
        val fullMsg = if (notes.isEmpty()) leadText else "$leadText ${notes.joinToString(" ")}"

        val finalState = lifeEngine.checkAchievementsAndBucketList(
            working.copy(
                rngStep = rng.step,
                lifeLog = (working.lifeLog + LifeLogEntry(working.age, "After Dark: ${action.name}", fullMsg, "love")).takeLast(160)
            )
        )
        return ActionOutcome(finalState, fullMsg, deltas, majorHaptic = hadDrama || action.payout >= 4000.0)
    }
}
