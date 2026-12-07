package com.example.data.model

import android.content.Context
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class ShitLifeData(
    val meta: MetaConfig,
    val names: NamesTable,
    val countries: List<CountryDef>,
    val traits: List<TraitDef>,
    @Json(name = "stats_config") val statsConfig: Map<String, StatConfigDef>,
    val education: List<EducationDef>,
    val careers: List<CareerDef>,
    val diseases: List<DiseaseDef>,
    val items: List<ItemDef>,
    val assets: List<AssetDef>,
    val crimes: List<CrimeDef>,
    val pets: List<PetDef>,
    val relationships: List<RelationshipInteractionDef>,
    val activities: List<ActivityDef>,
    val events: List<EventDef>,
    @Json(name = "death_causes") val deathCauses: List<DeathCauseDef>,
    val achievements: List<AchievementDef>,
    val syndicates: List<SyndicateDef> = emptyList(),
    @Json(name = "syndicate_missions") val syndicateMissions: List<SyndicateMissionDef> = emptyList(),
    @Json(name = "black_market") val blackMarket: List<BlackMarketItemDef> = emptyList(),
    @Json(name = "prison_gangs") val prisonGangs: List<PrisonGangDef> = emptyList(),
    @Json(name = "after_dark_actions") val afterDarkActions: List<AfterDarkActionDef> = emptyList(),
    @Json(name = "political_offices") val politicalOffices: List<PoliticalOfficeDef> = emptyList(),
    val businesses: List<BusinessDef> = emptyList(),
    val heirlooms: List<HeirloomDef> = emptyList(),
    @Json(name = "fame_actions") val fameActions: List<FameActionDef> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MetaConfig(
    val version: Int = 1,
    val game: String = "ShitLife",
    val tagline: String = "",
    val genders: List<String> = emptyList(),
    val orientations: List<String> = emptyList(),
    val races: List<String> = emptyList(),
    @Json(name = "wealth_tiers") val wealthTiers: List<WealthTierDef> = emptyList(),
    @Json(name = "special_talents") val specialTalents: List<String> = emptyList(),
    val religions: List<String> = emptyList(),
    @Json(name = "political_affiliations") val politicalAffiliations: List<String> = emptyList(),
    val majors: List<String> = emptyList(),
    val extracurriculars: List<ExtracurricularDef> = emptyList(),
    val stocks: List<MarketAssetDef> = emptyList(),
    val crypto: List<MarketAssetDef> = emptyList(),
    @Json(name = "bucket_list") val bucketList: List<BucketListDef> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WealthTierDef(
    val id: String,
    val name: String,
    @Json(name = "starting_money") val startingMoney: Double,
    val allowance: Double,
    @Json(name = "family_wealth") val familyWealth: Int
)

@JsonClass(generateAdapter = true)
data class ExtracurricularDef(
    val id: String,
    val name: String,
    val effects: EffectSpec = EffectSpec()
)

@JsonClass(generateAdapter = true)
data class MarketAssetDef(
    val id: String,
    val name: String,
    val sector: String = "Crypto",
    @Json(name = "base_price") val basePrice: Double,
    val volatility: Double,
    val drift: Double
)

@JsonClass(generateAdapter = true)
data class BucketListDef(
    val id: String,
    val name: String
)

@JsonClass(generateAdapter = true)
data class NamesTable(
    val first: FirstNamesByGender,
    val last: List<String>
)

@JsonClass(generateAdapter = true)
data class FirstNamesByGender(
    val male: List<String>,
    val female: List<String>,
    val neutral: List<String>
)

@JsonClass(generateAdapter = true)
data class CountryDef(
    val id: String,
    val name: String,
    val currency: String,
    val symbol: String = "$",
    @Json(name = "fx_rate") val fxRate: Double = 1.0,
    @Json(name = "salary_scale") val salaryScale: Double = 1.0,
    @Json(name = "cost_of_living") val costOfLiving: Double = 1.0,
    @Json(name = "monthly_living_cost_usd") val monthlyLivingCostUsd: Double = 1800.0,
    @Json(name = "child_cost_yearly_usd") val childCostYearlyUsd: Double = 4800.0,
    @Json(name = "tax_rate") val taxRate: Double = 0.22,
    @Json(name = "healthcare_cost") val healthcareCost: Double = 500.0,
    @Json(name = "college_cost") val collegeCost: Double = 8000.0,
    val monarchy: Boolean = false,
    @Json(name = "royal_titles") val royalTitles: List<String> = emptyList(),
    val laws: Map<String, Any> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class TraitDef(
    val id: String,
    val name: String,
    val effects: EffectSpec = EffectSpec()
)

@JsonClass(generateAdapter = true)
data class StatConfigDef(
    val min: Int = 0,
    val max: Int = 100,
    @Json(name = "default_min") val defaultMin: Int = 40,
    @Json(name = "default_max") val defaultMax: Int = 85,
    @Json(name = "yearly_drift") val yearlyDrift: Int = 0,
    @Json(name = "old_age_decay_start") val oldAgeDecayStart: Int = 60,
    @Json(name = "old_age_decay_rate") val oldAgeDecayRate: Int = 0
)

@JsonClass(generateAdapter = true)
data class EducationDef(
    val id: String,
    val name: String = "",
    val level: Int,
    @Json(name = "age_start") val ageStart: Int = 5,
    val duration: Int = 4,
    val tuition: Double = 0.0,
    val requirements: Map<String, Any> = emptyMap(),
    val effects: EffectSpec = EffectSpec()
)

@JsonClass(generateAdapter = true)
data class CareerDef(
    val id: String,
    val name: String,
    val category: String = "General",
    val tier: Int,
    @Json(name = "part_time") val partTime: Boolean = false,
    val requirements: Map<String, Any> = emptyMap(),
    @Json(name = "salary_curve") val salaryCurve: List<Double>,
    @Json(name = "promotion_path") val promotionPath: List<String>,
    @Json(name = "performance_decay") val performanceDecay: Double = 1.0
)

@JsonClass(generateAdapter = true)
data class DiseaseDef(
    val id: String,
    val name: String,
    val category: String = "Illness",
    @Json(name = "age_min") val ageMin: Int = 0,
    @Json(name = "age_max") val ageMax: Int = 120,
    val lethality: Double = 0.0,
    @Json(name = "treat_cost") val treatCost: Double = 250.0,
    @Json(name = "cure_chance") val cureChance: Double = 0.85,
    val effects: EffectSpec = EffectSpec()
)

@JsonClass(generateAdapter = true)
data class ItemDef(
    val id: String,
    val name: String,
    val price: Double,
    val type: String,
    val effects: EffectSpec = EffectSpec()
)

@JsonClass(generateAdapter = true)
data class AssetDef(
    val id: String,
    val name: String,
    val category: String = "Asset",
    val price: Double,
    val depreciation: Double = 0.0,
    val upkeep: Double = 0.0,
    @Json(name = "rent_monthly") val rentMonthly: Double = 0.0,
    @Json(name = "mortgage_eligible") val mortgageEligible: Boolean = false,
    @Json(name = "insurance_yearly") val insuranceYearly: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class CrimeDef(
    val id: String,
    val name: String,
    val severity: Int,
    @Json(name = "jail_years") val jailYears: Int,
    val fine: Double,
    @Json(name = "payout_min") val payoutMin: Double = 0.0,
    @Json(name = "payout_max") val payoutMax: Double = 500.0,
    @Json(name = "base_success") val baseSuccess: Double = 0.5,
    val requirements: Map<String, Any> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class PetDef(
    val id: String,
    val name: String = "",
    val species: String,
    val price: Double,
    val lifespan: Int,
    val upkeep: Double = 200.0,
    val effects: EffectSpec = EffectSpec()
)

@JsonClass(generateAdapter = true)
data class RelationshipInteractionDef(
    val id: String,
    val type: String,
    val label: String = "",
    val cost: Double = 0.0,
    @Json(name = "min_age") val minAge: Int = 0,
    @Json(name = "relationship_delta") val relationshipDelta: Int = 0,
    @Json(name = "target_roles") val targetRoles: List<String> = listOf("all"),
    val effects: EffectSpec = EffectSpec()
)

@JsonClass(generateAdapter = true)
data class ActivityDef(
    val id: String,
    val name: String,
    val category: String = "General",
    @Json(name = "age_min") val ageMin: Int = 0,
    @Json(name = "age_max") val ageMax: Int = 120,
    val cost: Double = 0.0,
    val effects: EffectSpec = EffectSpec()
)

@JsonClass(generateAdapter = true)
data class EventDef(
    val id: String,
    @Json(name = "age_min") val ageMin: Int = 0,
    @Json(name = "age_max") val ageMax: Int = 120,
    val weight: Int = 1,
    val conditions: Map<String, Any> = emptyMap(),
    val title: String,
    val body: String,
    val choices: List<EventChoiceDef>
)

@JsonClass(generateAdapter = true)
data class EventChoiceDef(
    val text: String,
    val effects: EffectSpec = EffectSpec(),
    val requirements: Map<String, Any> = emptyMap(),
    @Json(name = "next_event") val nextEvent: String? = null
)

@JsonClass(generateAdapter = true)
data class EffectSpec(
    val health: Int = 0,
    val happiness: Int = 0,
    val smarts: Int = 0,
    val looks: Int = 0,
    val money: Double = 0.0,
    val karma: Int = 0,
    val fame: Int = 0,
    val stress: Int = 0,
    val energy: Int = 0,
    val grades: Int = 0,
    @Json(name = "job_performance") val jobPerformance: Int = 0,
    val relationship: Map<String, Int> = emptyMap(),
    @Json(name = "status_add") val statusAdd: List<String> = emptyList(),
    @Json(name = "status_remove") val statusRemove: List<String> = emptyList(),
    @Json(name = "job_change") val jobChange: String? = null,
    @Json(name = "jail_years") val jailYears: Int = 0,
    @Json(name = "disease_add") val diseaseAdd: String? = null,
    @Json(name = "disease_cure") val diseaseCure: String? = null,
    @Json(name = "log_text") val logText: String? = null
)

@JsonClass(generateAdapter = true)
data class DeathCauseDef(
    val id: String,
    val name: String,
    val conditions: Map<String, Any> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class AchievementDef(
    val id: String,
    val name: String,
    val description: String = "",
    val condition: Map<String, Any> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class SyndicateDef(
    val id: String,
    val name: String,
    val specialty: String = "",
    val ranks: List<String> = emptyList(),
    @Json(name = "cut_curve") val cutCurve: List<Double> = emptyList(),
    @Json(name = "join_requirements") val joinRequirements: Map<String, Any> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class SyndicateMissionDef(
    val id: String,
    val name: String,
    @Json(name = "min_rank") val minRank: Int = 0,
    val payout: Double = 10000.0,
    @Json(name = "standing_gain") val standingGain: Int = 15,
    @Json(name = "heat_gain") val heatGain: Int = 10,
    @Json(name = "base_success") val baseSuccess: Double = 0.65,
    @Json(name = "jail_years") val jailYears: Int = 4
)

@JsonClass(generateAdapter = true)
data class BlackMarketItemDef(
    val id: String,
    val name: String,
    val price: Double = 1000.0,
    @Json(name = "sting_chance") val stingChance: Double = 0.12,
    @Json(name = "heat_delta") val heatDelta: Int = 0,
    val effects: EffectSpec = EffectSpec()
)

@JsonClass(generateAdapter = true)
data class PrisonGangDef(
    val id: String,
    val name: String,
    val perk: String = "",
    val effects: EffectSpec = EffectSpec()
)

@JsonClass(generateAdapter = true)
data class AfterDarkActionDef(
    val id: String,
    val name: String,
    val category: String = "Nightlife",
    @Json(name = "min_age") val minAge: Int = 18,
    val cost: Double = 0.0,
    val payout: Double = 0.0,
    @Json(name = "std_risk") val stdRisk: Double = 0.0,
    @Json(name = "pregnancy_risk") val pregnancyRisk: Double = 0.0,
    @Json(name = "scandal_risk") val scandalRisk: Double = 0.0,
    @Json(name = "cheating_risk") val cheatingRisk: Double = 0.0,
    val effects: EffectSpec = EffectSpec(),
    @Json(name = "flavor_success") val flavorSuccess: String = "",
    @Json(name = "flavor_drama") val flavorDrama: String = ""
)

@JsonClass(generateAdapter = true)
data class PoliticalOfficeDef(
    val id: String,
    val name: String,
    val level: Int = 1,
    @Json(name = "min_age") val minAge: Int = 22,
    @Json(name = "min_education") val minEducation: Int = 3,
    @Json(name = "campaign_cost") val campaignCost: Double = 5000.0,
    @Json(name = "salary_usd") val salaryUsd: Double = 30000.0,
    @Json(name = "term_years") val termYears: Int = 4
)

@JsonClass(generateAdapter = true)
data class BusinessDef(
    val id: String,
    val name: String,
    val sector: String = "Retail",
    @Json(name = "startup_cost") val startupCost: Double = 35000.0,
    @Json(name = "base_revenue") val baseRevenue: Double = 50000.0,
    val margin: Double = 0.22,
    val volatility: Double = 0.25,
    @Json(name = "max_staff") val maxStaff: Int = 50
)

@JsonClass(generateAdapter = true)
data class HeirloomDef(
    val id: String,
    val name: String,
    val rarity: String = "Common",
    val value: Double = 100.0,
    val weight: Int = 10
)

@JsonClass(generateAdapter = true)
data class FameActionDef(
    val id: String,
    val name: String,
    @Json(name = "min_fame") val minFame: Int = 20,
    val payout: Double = 2000.0,
    @Json(name = "fame_gain") val fameGain: Int = 6,
    @Json(name = "energy_cost") val energyCost: Int = 8,
    @Json(name = "talent_bonus") val talentBonus: String = ""
)

object GameDataLoader {
    const val DATA_ASSET_FILENAME = "shitlife_data.json"

    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val dataAdapter = moshi.adapter(ShitLifeData::class.java)

    fun parseJson(json: String): ShitLifeData {
        return requireNotNull(dataAdapter.fromJson(json)) {
            "Failed to parse $DATA_ASSET_FILENAME: parsed object was null"
        }
    }

    fun loadFromAssets(context: Context): ShitLifeData {
        val json = context.assets.open(DATA_ASSET_FILENAME).bufferedReader().use { it.readText() }
        return parseJson(json)
    }
}
