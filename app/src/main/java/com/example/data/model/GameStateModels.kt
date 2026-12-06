package com.example.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GameState(
    val id: String = "primary",
    val seed: Long = 1337L,
    val rngStep: Long = 0L,
    val firstName: String = "",
    val lastName: String = "",
    val gender: String = "Non-Binary",
    val orientation: String = "Straight",
    val race: String = "Mixed",
    val countryId: String = "us",
    val wealthTierId: String = "middle",
    val traitIds: List<String> = emptyList(),
    val religion: String = "Agnostic",
    val politics: String = "Moderate",
    val organDonor: Boolean = false,
    val age: Int = 0,
    val generation: Int = 1,
    val isAlive: Boolean = true,
    val deathCause: String? = null,
    // Core stats
    val health: Int = 80,
    val happiness: Int = 75,
    val smarts: Int = 65,
    val looks: Int = 65,
    val money: Double = 500.0,
    val karma: Int = 50,
    val fame: Int = 0,
    val stress: Int = 10,
    val energy: Int = 90,
    // Education
    val educationLevel: Int = 0,
    val currentEducationId: String? = null,
    val educationYearsCompleted: Int = 0,
    val gpa: Double = 3.2,
    val major: String? = null,
    val extracurriculars: List<String> = emptyList(),
    val studentLoan: Double = 0.0,
    // Career
    val currentCareerId: String? = null,
    val careerRank: Int = 0,
    val jobPerformance: Int = 65,
    val salary: Double = 0.0,
    val yearsInCareer: Int = 0,
    val sideHustleId: String? = null,
    val isRetired: Boolean = false,
    // Crime & Justice
    val jailYearsLeft: Int = 0,
    val criminalRecord: Boolean = false,
    val totalCrimesCommitted: Int = 0,
    val bailAmount: Double = 0.0,
    val heat: Int = 0,
    val syndicateId: String? = null,
    val syndicateRank: Int = 0,
    val syndicateStanding: Int = 0,
    val prisonGangId: String? = null,
    val blackMarketBought: Int = 0,
    // Relationships & Pets
    val relationships: List<NpcPerson> = emptyList(),
    val pets: List<OwnedPet> = emptyList(),
    // Assets, Items & Finance
    val ownedAssets: List<OwnedAsset> = emptyList(),
    val rentedAssetId: String? = null,
    val ownedItems: List<OwnedItem> = emptyList(),
    val bankSavings: Double = 0.0,
    val loanBalance: Double = 0.0,
    val creditCardDebt: Double = 0.0,
    val creditScore: Int = 680,
    val hasHealthInsurance: Boolean = false,
    val stocksOwned: Map<String, Double> = emptyMap(),
    val cryptoOwned: Map<String, Double> = emptyMap(),
    val marketPrices: Map<String, Double> = emptyMap(),
    val willRecipientId: String? = null,
    val totalMoneyEarned: Double = 0.0,
    // Health & Statuses
    val activeDiseases: List<String> = emptyList(),
    val statuses: List<String> = emptyList(),
    // Social Media & After Dark
    val socialMediaFollowers: Long = 0L,
    val socialMediaPosts: Int = 0,
    val spicyAccountActive: Boolean = false,
    val spicySubscribers: Long = 0L,
    val hookupCount: Int = 0,
    val affairsCount: Int = 0,
    val useProtectionDefault: Boolean = true,
    // Progression & Log
    val unlockedAchievements: List<String> = emptyList(),
    val completedBucketList: List<String> = emptyList(),
    val lifeLog: List<LifeLogEntry> = emptyList(),
    val yearsActionsTaken: Int = 0
) {
    val fullName: String get() = "$firstName $lastName".trim()
    val inJail: Boolean get() = jailYearsLeft > 0
    val inSyndicate: Boolean get() = syndicateId != null
    val hasPartner: Boolean get() = relationships.any { it.isAlive && (it.role == "partner" || it.role == "spouse") }
    val isMarried: Boolean get() = relationships.any { it.isAlive && it.role == "spouse" }
    val livingChildren: List<NpcPerson> get() = relationships.filter { it.isAlive && it.role == "child" }

    fun calculateNetWorth(): Double {
        val assetsVal = ownedAssets.sumOf { it.currentValue - it.mortgageRemaining }
        val stocksVal = stocksOwned.entries.sumOf { (ticker, qty) ->
            qty * (marketPrices[ticker] ?: 0.0)
        }
        val cryptoVal = cryptoOwned.entries.sumOf { (ticker, qty) ->
            qty * (marketPrices[ticker] ?: 0.0)
        }
        val itemsVal = ownedItems.sumOf { it.value }
        return money + bankSavings + assetsVal + stocksVal + cryptoVal + itemsVal - loanBalance - creditCardDebt - studentLoan
    }
}

@JsonClass(generateAdapter = true)
data class NpcPerson(
    val id: String,
    val name: String,
    val role: String, // mother, father, sibling, grandparent, cousin, partner, spouse, child, friend, coworker, boss
    val gender: String,
    val age: Int,
    val relationship: Int = 60, // 0..100
    val isAlive: Boolean = true,
    val wealth: Int = 50,
    val isAdopted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class OwnedPet(
    val id: String,
    val defId: String,
    val name: String,
    val species: String,
    val age: Int = 0,
    val maxLifespan: Int = 12,
    val health: Int = 85,
    val happiness: Int = 85,
    val isAlive: Boolean = true
)

@JsonClass(generateAdapter = true)
data class OwnedAsset(
    val instanceId: String,
    val defId: String,
    val name: String,
    val category: String,
    val purchasePrice: Double,
    val currentValue: Double,
    val condition: Int = 100,
    val mortgageRemaining: Double = 0.0,
    val isInsured: Boolean = false,
    val ageYears: Int = 0
)

@JsonClass(generateAdapter = true)
data class OwnedItem(
    val instanceId: String,
    val defId: String,
    val name: String,
    val type: String,
    val value: Double
)

@JsonClass(generateAdapter = true)
data class LifeLogEntry(
    val age: Int,
    val title: String,
    val body: String,
    val category: String = "life" // life, career, crime, love, health, money, death, achievement
)

data class StatDelta(
    val statKey: String,
    val label: String,
    val delta: Int,
    val moneyDelta: Double = 0.0
)

data class CharacterDraft(
    val firstName: String,
    val lastName: String,
    val gender: String,
    val orientation: String,
    val race: String,
    val countryId: String,
    val wealthTierId: String,
    val traitIds: List<String>,
    val religion: String,
    val politics: String,
    val seed: Long
)
