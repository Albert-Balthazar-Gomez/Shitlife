package com.example

import com.example.data.model.EffectSpec
import com.example.data.model.GameDataLoader
import com.example.data.model.GameState
import com.example.data.model.NpcPerson
import com.example.data.model.ShitLifeData
import com.example.engine.BitLifePremiumEngine
import com.example.engine.ConditionEvaluator
import com.example.engine.EffectApplier
import com.example.engine.LifeActionEngine
import com.example.engine.LifeEngine
import com.example.engine.SeededRng
import com.example.engine.UnderworldAndAfterDarkEngine
import com.example.data.model.OwnedAsset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class ShitLifeEngineTest {

    private lateinit var data: ShitLifeData
    private lateinit var engine: LifeEngine

    @Before
    fun setUp() {
        val assetFile = listOf(
            File("src/main/assets/shitlife_data.json"),
            File("app/src/main/assets/shitlife_data.json")
        ).firstOrNull { it.exists() }
        requireNotNull(assetFile) { "Could not locate assets/shitlife_data.json from ${File(".").absolutePath}" }
        data = GameDataLoader.parseJson(assetFile.readText())
        engine = LifeEngine(data)
    }

    @Test
    fun `json parsing loads all tables and meets content volume requirements`() {
        assertEquals("ShitLife", data.meta.game)
        assertTrue("Expected >= 250 events, got ${data.events.size}", data.events.size >= 250)
        assertTrue("Expected >= 39 careers, got ${data.careers.size}", data.careers.size >= 39)
        assertTrue("Expected >= 40 diseases, got ${data.diseases.size}", data.diseases.size >= 40)
        assertTrue("Expected >= 50 items, got ${data.items.size}", data.items.size >= 50)
        assertTrue("Expected >= 20 assets, got ${data.assets.size}", data.assets.size >= 20)
        assertTrue("Expected >= 30 crimes, got ${data.crimes.size}", data.crimes.size >= 30)
        assertTrue("Expected >= 20 pets, got ${data.pets.size}", data.pets.size >= 20)
        assertTrue("Expected >= 30 traits, got ${data.traits.size}", data.traits.size >= 30)
        assertTrue("Expected >= 40 activities, got ${data.activities.size}", data.activities.size >= 40)
        assertTrue("Expected >= 18 countries, got ${data.countries.size}", data.countries.size >= 18)
        assertTrue("Expected >= 14 relationship types, got ${data.relationships.size}", data.relationships.size >= 14)
        assertTrue("Expected >= 15 death causes, got ${data.deathCauses.size}", data.deathCauses.size >= 15)
        assertTrue("Expected >= 30 achievements, got ${data.achievements.size}", data.achievements.size >= 30)
        assertTrue("Expected >= 4 syndicates, got ${data.syndicates.size}", data.syndicates.size >= 4)
        assertTrue("Expected >= 8 syndicate missions, got ${data.syndicateMissions.size}", data.syndicateMissions.size >= 8)
        assertTrue("Expected >= 12 black market items, got ${data.blackMarket.size}", data.blackMarket.size >= 12)
        assertTrue("Expected >= 3 prison gangs, got ${data.prisonGangs.size}", data.prisonGangs.size >= 3)
        assertTrue("Expected >= 14 after dark actions, got ${data.afterDarkActions.size}", data.afterDarkActions.size >= 14)
        assertTrue("Expected >= 4 political offices, got ${data.politicalOffices.size}", data.politicalOffices.size >= 4)
        assertTrue("Expected >= 6 businesses, got ${data.businesses.size}", data.businesses.size >= 6)
        assertTrue("Expected >= 8 heirlooms, got ${data.heirlooms.size}", data.heirlooms.size >= 8)
        assertTrue("Expected >= 5 fame actions, got ${data.fameActions.size}", data.fameActions.size >= 5)

        // Verify all next_event references point to valid event IDs
        val eventIds = data.events.map { it.id }.toSet()
        for (ev in data.events) {
            assertTrue("Event ${ev.id} must have choices", ev.choices.isNotEmpty())
            for (choice in ev.choices) {
                if (choice.nextEvent != null) {
                    assertTrue(
                        "Broken next_event '${choice.nextEvent}' in ${ev.id}",
                        eventIds.contains(choice.nextEvent)
                    )
                }
            }
        }
    }

    @Test
    fun `nation currencies, FX conversion, cost of living, and annual living expenses work accurately`() {
        for (c in data.countries) {
            assertTrue("${c.id} fxRate > 0", c.fxRate > 0.0)
            assertTrue("${c.id} costOfLiving > 0", c.costOfLiving > 0.0)
            assertTrue("${c.id} salaryScale > 0", c.salaryScale > 0.0)
            assertTrue("${c.id} monthlyLivingCostUsd > 0", c.monthlyLivingCostUsd > 0.0)
            assertTrue("${c.id} childCostYearlyUsd > 0", c.childCostYearlyUsd > 0.0)
        }

        val india = engine.countryFor("in")
        val japan = engine.countryFor("jp")
        val switz = engine.countryFor("ch")
        val nigeria = engine.countryFor("ng")

        assertTrue(LifeEngine.formatMoney(1000.0, india).contains("₹"))
        assertTrue(LifeEngine.formatMoney(1000.0, japan).contains("¥"))
        assertTrue(LifeEngine.formatMoney(1000.0, switz).contains("CHF"))
        assertTrue(LifeEngine.formatMoney(1000.0, nigeria).contains("₦"))

        // Cost of living scales base prices accurately between Switzerland and India
        assertTrue(LifeEngine.localPrice(1000.0, switz) > LifeEngine.localPrice(1000.0, india) * 3.0)

        // Unemployed adult with a child pays annual living expenses + child costs on Age Up
        val adult = GameState(
            seed = 12345L,
            age = 26,
            money = 30000.0,
            countryId = "us",
            health = 90,
            relationships = listOf(NpcPerson("c1", "Kid Vance", "child", "Male", 4, 90, true))
        )
        val aged = engine.ageUp(adult).state
        assertTrue("Expected annual living expenses > 0", aged.lastYearLivingCostUsd > 0.0)
        assertTrue("Expected annual child expenses > 0", aged.lastYearChildCostUsd > 0.0)
        assertTrue("Unemployed adult should lose money to living expenses", aged.money < adult.money)
    }

    @Test
    fun `event filtering respects age bounds, weight, and conditions`() {
        val toddlerState = GameState(age = 2, jailYearsLeft = 0)
        val toddlerEvents = engine.filterEligibleEvents(toddlerState)
        assertTrue(toddlerEvents.isNotEmpty())
        assertTrue(toddlerEvents.all { it.weight > 0 && 2 in it.ageMin..it.ageMax })
        assertFalse("Toddler should not get prison events", toddlerEvents.any { it.conditions["in_jail"] == true })

        val prisonerState = GameState(age = 28, jailYearsLeft = 5, criminalRecord = true)
        val prisonerEvents = engine.filterEligibleEvents(prisonerState)
        assertTrue("Prisoner should receive prison events", prisonerEvents.any { it.conditions["in_jail"] == true })
        assertFalse("Prisoner should not get events requiring in_jail=false", prisonerEvents.any { it.conditions["in_jail"] == false })
    }

    @Test
    fun `condition evaluator checks numeric, boolean, and status predicates`() {
        val state = GameState(
            age = 30,
            money = 12000.0,
            smarts = 78,
            fame = 45,
            karma = 20,
            educationLevel = 5,
            currentCareerId = "software_engineer",
            salary = 120000.0,
            criminalRecord = false,
            statuses = listOf("emigrated"),
            activeDiseases = listOf("common_cold"),
            relationships = listOf(
                NpcPerson("sp1", "Alex Vance", "spouse", "Non-Binary", 29, 85, true)
            )
        )

        assertTrue(ConditionEvaluator.matches(mapOf("min_age" to 25, "max_age" to 40, "min_money" to 10000), state))
        assertTrue(ConditionEvaluator.matches(mapOf("has_job" to true, "married" to true, "has_partner" to true), state))
        assertTrue(ConditionEvaluator.matches(mapOf("status_has" to "emigrated", "status_not" to "pregnant"), state))
        assertTrue(ConditionEvaluator.matches(mapOf("has_disease" to true, "has_disease_id" to "common_cold"), state))
        assertTrue(ConditionEvaluator.matches(mapOf("no_criminal_record" to true, "education_level" to 5), state))
        assertFalse(ConditionEvaluator.matches(mapOf("min_karma" to 50), state))
        assertFalse(ConditionEvaluator.matches(mapOf("in_jail" to true), state))
    }

    @Test
    fun `effect applier clamps stats and mutates relationships, statuses, and jobs`() {
        val initial = GameState(
            age = 22,
            health = 95,
            happiness = 50,
            money = 1000.0,
            countryId = "us",
            relationships = listOf(
                NpcPerson("m1", "Elena Vance", "mother", "Female", 48, 70, true)
            )
        )

        val effect = EffectSpec(
            health = 25,
            money = 250.0,
            happiness = -10,
            relationship = mapOf("mother" to -15),
            statusAdd = listOf("pregnant"),
            jobChange = "cashier"
        )

        val result = EffectApplier.apply(initial, effect, data)
        assertEquals(100, result.state.health)
        assertEquals(40, result.state.happiness)
        assertEquals(1250.0, result.state.money, 0.01)
        assertEquals(55, result.state.relationships.first().relationship)
        assertTrue(result.state.statuses.contains("pregnant"))
        assertEquals("cashier", result.state.currentCareerId)
        assertTrue(result.state.salary > 0.0)
        assertNotNull(result.deltas.firstOrNull { it.statKey == "money" })
    }

    @Test
    fun `seeded rng and life engine produce deterministic runs for identical seeds`() {
        val rngA = SeededRng(424242L)
        val rngB = SeededRng(424242L)
        repeat(20) {
            assertEquals(rngA.nextInt(1000), rngB.nextInt(1000))
        }

        val rngResume = SeededRng(424242L, initialStep = rngA.step)
        assertEquals(rngA.nextLong(), rngResume.nextLong())

        val draftA = engine.randomizeDraft(987654L)
        val draftB = engine.randomizeDraft(987654L)
        assertEquals(draftA, draftB)

        var stateA = engine.createNewLife(draftA)
        var stateB = engine.createNewLife(draftB)
        assertEquals(stateA, stateB)

        repeat(8) {
            val resA = engine.ageUp(stateA)
            val resB = engine.ageUp(stateB)
            assertEquals(resA.events.map { it.id }, resB.events.map { it.id })
            stateA = resA.state
            stateB = resB.state
            if (resA.events.isNotEmpty()) {
                stateA = engine.resolveEventChoice(stateA, resA.events.first(), 0).state
                stateB = engine.resolveEventChoice(stateB, resB.events.first(), 0).state
            }
        }
        assertEquals(stateA.age, stateB.age)
        assertEquals(stateA.money, stateB.money, 0.001)
        assertEquals(stateA.health, stateB.health)
        assertEquals(stateA.smarts, stateB.smarts)
        assertEquals(stateA.rngStep, stateB.rngStep)
    }

    @Test
    fun `make love and hookup impregnation birth real children on next age up`() {
        val premium = BitLifePremiumEngine(engine)
        // Male player + Female partner -> unprotected Make Love can impregnate partner
        var malePlayer = GameState(
            seed = 5555L,
            firstName = "Leo",
            lastName = "Sterling",
            gender = "Male",
            age = 25,
            health = 90,
            countryId = "us",
            relationships = listOf(
                NpcPerson("p1", "Maya Lin", "partner", "Female", 24, 92, true)
            )
        )
        var impregnated = false
        for (attempt in 0 until 25) {
            val out = premium.makeLoveWithNpc(malePlayer, "p1", useProtection = false)
            malePlayer = out.state
            if (malePlayer.partnerPregnant) {
                impregnated = true
                break
            }
        }
        assertTrue("Unprotected Make Love with fertile partner should achieve pregnancy", impregnated)
        val beforeKids = malePlayer.livingChildren.size
        val nextYear = engine.ageUp(malePlayer).state
        assertFalse("Partner pregnancy should resolve on birth", nextYear.partnerPregnant)
        assertEquals(beforeKids + 1, nextYear.livingChildren.size)

        // Hookup candidate generation & resolution
        val (hookupState, candidate) = premium.generateHookupCandidate(nextYear)
        assertNotNull(candidate)
        val afterHookup = premium.resolveHookup(hookupState, candidate, useProtection = true).state
        assertTrue(afterHookup.hookupCount > hookupState.hookupCount)
    }

    @Test
    fun `god mode, royalty, politics, business ceo, landlord, fame studio, and heirloom hunt all work`() {
        val premium = BitLifePremiumEngine(engine)
        val actions = LifeActionEngine(engine)
        val base = GameState(
            seed = 9001L,
            firstName = "Nova",
            lastName = "Crown",
            age = 30,
            money = 500000.0,
            health = 70,
            smarts = 80,
            looks = 75,
            fame = 50,
            educationLevel = 5,
            countryId = "uk",
            royalRank = 1,
            royalRespect = 70,
            ownedAssets = listOf(
                OwnedAsset(
                    instanceId = "prop_1",
                    defId = "house_suburb",
                    name = "Suburban House",
                    category = "Real Estate",
                    purchasePrice = 320000.0,
                    currentValue = 320000.0,
                    condition = 90
                )
            )
        )

        // God Mode self edit
        val godEdited = premium.godEditSelf(base, 100, 99, 98, 97, 80, 65, "Business").state
        assertEquals(100, godEdited.health)
        assertEquals("Business", godEdited.specialTalent)

        // Royalty decree
        val royalAfter = premium.royalAction(godEdited, "decree").state
        assertTrue(royalAfter.lifeLog.any { it.title == "Royal Decree" })

        // Politics election & action
        val office = data.politicalOffices.first()
        val polState = godEdited.copy(royalRank = -1)
        val afterCampaign = premium.runForOffice(polState, office).state
        assertTrue(afterCampaign.money < polState.money)

        // Business CEO start, ageUp profit, and sell
        val bizDef = data.businesses.first()
        val started = premium.startBusiness(godEdited, bizDef).state
        assertNotNull(started.ownedBusiness)
        val agedBiz = engine.ageUp(started).state
        assertEquals(1, agedBiz.ownedBusiness?.yearsRunning)
        val sold = premium.manageBusiness(agedBiz, "sell_company").state
        assertEquals(null, sold.ownedBusiness)

        // Landlord rent out + annual rental income
        val rentedOut = premium.landlordAction(godEdited, "prop_1", "toggle_rent").state
        assertTrue(rentedOut.ownedAssets.first().isRentedOut)
        val agedLandlord = engine.ageUp(rentedOut).state
        assertTrue("Landlord should collect rental income on Age Up", agedLandlord.lastYearRentalIncomeUsd > 0.0)

        // Fame Studio
        val fameAction = data.fameActions.first()
        val afterFame = premium.performFameAction(godEdited, fameAction).state
        assertTrue(afterFame.money > godEdited.money)

        // Attic Heirloom Hunt
        val huntActivity = data.activities.first { it.id == "heirloom_hunt" }
        val afterHunt = actions.performActivity(godEdited, huntActivity).state
        assertEquals(godEdited.age, afterHunt.heirloomClaimedAge)
        assertTrue(afterHunt.ownedItems.any { it.type.equals("Heirloom", ignoreCase = true) })
    }

    @Test
    fun `underworld syndicates, heat, black market, and witness protection work deterministically`() {
        val uw = UnderworldAndAfterDarkEngine(engine)
        val adult = GameState(
            seed = 7777L,
            firstName = "Vex",
            lastName = "Kane",
            age = 24,
            money = 120000.0,
            smarts = 80,
            health = 85,
            countryId = "us"
        )
        val syn = data.syndicates.first()
        val joined = uw.joinSyndicate(adult, syn).state
        assertEquals(syn.id, joined.syndicateId)
        assertTrue(joined.heat >= 10)

        val mission = data.syndicateMissions.first()
        val afterOp = uw.runSyndicateMission(joined, mission).state
        assertTrue(afterOp.totalCrimesCommitted >= 1)

        val hotState = joined.copy(heat = 60, money = 90000.0)
        val laundered = uw.launderMoney(hotState).state
        assertTrue("Laundering should reduce police heat", laundered.heat < hotState.heat)

        val wp = uw.enterWitnessProtection(hotState.copy(criminalRecord = true)).state
        assertEquals(0, wp.heat)
        assertFalse(wp.criminalRecord)
        assertFalse(wp.inSyndicate)
        assertTrue(wp.statuses.contains("witness_protection"))
        assertTrue(wp.unlockedAchievements.contains("ach_clean_getaway"))
    }

    @Test
    fun `after dark actions enforce age gating, matureMode filtering, and spicy studio revenue`() {
        val uw = UnderworldAndAfterDarkEngine(engine)
        val teen = GameState(seed = 8888L, age = 16, money = 5000.0)
        val action = data.afterDarkActions.first { it.id == "one_night_stand" }
        val blocked = uw.performAfterDarkAction(teen, action, useProtection = true)
        assertEquals(0, blocked.state.hookupCount)

        val adult = GameState(seed = 8888L, age = 25, money = 20000.0, looks = 85, countryId = "us")
        val matureOn = engine.filterEligibleEvents(adult, matureMode = true)
        val matureOff = engine.filterEligibleEvents(adult, matureMode = false)
        assertTrue(matureOn.any { it.conditions["mature_only"] == true })
        assertFalse(matureOff.any { it.conditions["mature_only"] == true })

        val afterHookup = uw.performAfterDarkAction(adult, action, useProtection = true).state
        assertEquals(1, afterHookup.hookupCount)

        val launched = uw.toggleSpicyAccount(afterHookup).state
        assertTrue(launched.spicyAccountActive)
        val posted = uw.postSpicyContent(launched).state
        assertTrue(posted.spicySubscribers > 0)
        assertTrue(posted.money > launched.money)
    }

    @Test
    fun `unemployed character aging from 0 to 50 ends up homeless and dead broke without working`() {
        val actions = LifeActionEngine(engine)
        for (countryId in listOf("us", "in")) {
            val draft = engine.randomizeDraft(2026L).copy(
                countryId = countryId,
                wealthTierId = "working",
                startAsRoyal = false
            )
            var state = engine.createNewLife(draft)
            repeat(50) {
                if (!state.isAlive) return@repeat
                val aged = engine.ageUp(state)
                state = aged.state
                for (ev in aged.events) {
                    // Pick first non-job-granting choice (or choice 0) to simulate never working
                    val idx = ev.choices.indexOfFirst { it.effects.jobChange == null }.takeIf { it >= 0 } ?: 0
                    state = engine.resolveEventChoice(state, ev, idx).state
                }
                // Keep health alive in test if a rare disease hit so we verify full 0->50 economy
                if (state.isAlive && state.health < 35) {
                    state = state.copy(health = 60, activeDiseases = emptyList())
                }
            }
            assertTrue("Expected age 50 in $countryId, got ${state.age}", state.age == 50)
            assertTrue("Unemployed 50yo in $countryId should be homeless", state.isHomeless)
            assertTrue(
                "Unemployed 50yo in $countryId should be dead broke (net worth <= 0), got ${state.calculateNetWorth()}",
                state.calculateNetWorth() <= 0.0
            )
        }

        // Verify local shop shift pays modest cash and stops once exhausted
        val shiftDef = data.activities.first { it.id == "side_hustle_gig" }
        var worker = GameState(seed = 3030L, age = 22, money = 0.0, energy = 50, countryId = "us")
        worker = actions.performActivity(worker, shiftDef).state
        assertTrue("Shop shift should pay modest wages", worker.money in 50.0..150.0)
        worker = actions.performActivity(worker, shiftDef).state
        val beforeBlocked = worker.money
        val blocked = actions.performActivity(worker, shiftDef)
        assertEquals("Exhausted worker cannot spam shifts infinitely", beforeBlocked, blocked.state.money, 0.001)
    }
}
