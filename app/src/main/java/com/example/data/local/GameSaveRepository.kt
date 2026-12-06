package com.example.data.local

import com.example.data.model.GameDataLoader
import com.example.data.model.GameState
import kotlinx.coroutines.flow.Flow

class GameSaveRepository(
    private val saveSlotDao: SaveSlotDao,
    private val hallOfFameDao: HallOfFameDao
) {
    private val stateAdapter = GameDataLoader.moshi.adapter(GameState::class.java)

    val leaderboard: Flow<List<HallOfFameEntity>> = hallOfFameDao.observeLeaderboard()

    suspend fun loadPrimarySave(): GameState? {
        val entity = saveSlotDao.getSaveSlot("primary") ?: return null
        return runCatching { stateAdapter.fromJson(entity.stateJson) }.getOrNull()
    }

    suspend fun saveGameState(state: GameState) {
        val json = stateAdapter.toJson(state)
        saveSlotDao.upsertSaveSlot(
            SaveSlotEntity(
                slotId = "primary",
                characterName = state.fullName,
                age = state.age,
                netWorth = state.calculateNetWorth(),
                isAlive = state.isAlive,
                stateJson = json,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearPrimarySave() {
        saveSlotDao.deleteSaveSlot("primary")
    }

    suspend fun recordHallOfFame(state: GameState, countryName: String) {
        hallOfFameDao.insertRecord(
            HallOfFameEntity(
                characterName = state.fullName,
                age = state.age,
                netWorth = state.calculateNetWorth(),
                deathCause = state.deathCause ?: "Unknown",
                fame = state.fame,
                karma = state.karma,
                generation = state.generation,
                achievementsCount = state.unlockedAchievements.size,
                countryName = countryName
            )
        )
    }

    suspend fun clearLeaderboard() {
        hallOfFameDao.clearAll()
    }
}
