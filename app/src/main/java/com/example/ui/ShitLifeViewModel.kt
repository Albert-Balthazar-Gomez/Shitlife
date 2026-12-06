package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettings
import com.example.data.local.GameSaveRepository
import com.example.data.local.HallOfFameEntity
import com.example.data.local.SettingsRepository
import com.example.data.local.ShitLifeDatabase
import com.example.data.model.ActivityDef
import com.example.data.model.AfterDarkActionDef
import com.example.data.model.AssetDef
import com.example.data.model.BlackMarketItemDef
import com.example.data.model.CareerDef
import com.example.data.model.CharacterDraft
import com.example.data.model.CrimeDef
import com.example.data.model.EducationDef
import com.example.data.model.EventDef
import com.example.data.model.GameDataLoader
import com.example.data.model.GameState
import com.example.data.model.ItemDef
import com.example.data.model.PetDef
import com.example.data.model.PrisonGangDef
import com.example.data.model.RelationshipInteractionDef
import com.example.data.model.ShitLifeData
import com.example.data.model.StatDelta
import com.example.data.model.SyndicateDef
import com.example.data.model.SyndicateMissionDef
import com.example.engine.ActionOutcome
import com.example.engine.LifeActionEngine
import com.example.engine.LifeEngine
import com.example.engine.UnderworldAndAfterDarkEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

data class FloatingDelta(
    val id: Long,
    val label: String,
    val isPositive: Boolean
)

data class ShitLifeUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val gameData: ShitLifeData? = null,
    val gameState: GameState? = null,
    val draft: CharacterDraft? = null,
    val pendingEvents: List<EventDef> = emptyList(),
    val floatingDeltas: List<FloatingDelta> = emptyList(),
    val bannerMessage: String? = null,
    val hapticCounter: Int = 0
)

class ShitLifeViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ShitLifeDatabase.getInstance(application)
    private val saveRepo = GameSaveRepository(database.saveSlotDao(), database.hallOfFameDao())
    private val settingsRepo = SettingsRepository(application)

    private var lifeEngine: LifeEngine? = null
    private var actionEngine: LifeActionEngine? = null
    private var underworldEngine: UnderworldAndAfterDarkEngine? = null

    private val _uiState = MutableStateFlow(ShitLifeUiState())
    val uiState: StateFlow<ShitLifeUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    val leaderboard: StateFlow<List<HallOfFameEntity>> = saveRepo.leaderboard.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private var deltaCounter = 0L

    init {
        viewModelScope.launch {
            try {
                val data = withContext(Dispatchers.IO) {
                    GameDataLoader.loadFromAssets(getApplication())
                }
                val engine = LifeEngine(data)
                lifeEngine = engine
                actionEngine = LifeActionEngine(engine)
                underworldEngine = UnderworldAndAfterDarkEngine(engine)

                val saved = withContext(Dispatchers.IO) { saveRepo.loadPrimarySave() }
                val initialDraft = engine.randomizeDraft(Random.nextLong(10000L, 9999999L))

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        gameData = data,
                        gameState = saved,
                        draft = initialDraft
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = "Failed to load shitlife_data.json: ${e.message}")
                }
            }
        }
    }

    // ---- Character Creation ----

    fun updateDraft(transform: (CharacterDraft) -> CharacterDraft) {
        _uiState.update { st -> st.draft?.let { st.copy(draft = transform(it)) } ?: st }
    }

    fun randomizeDraft(customSeed: Long? = null) {
        val engine = lifeEngine ?: return
        val seed = customSeed ?: Random.nextLong(10000L, 9999999L)
        _uiState.update { it.copy(draft = engine.randomizeDraft(seed)) }
    }

    fun startNewLifeFromDraft() {
        val engine = lifeEngine ?: return
        val draft = _uiState.value.draft ?: return
        val newState = engine.createNewLife(draft)
        _uiState.update {
            it.copy(
                gameState = newState,
                pendingEvents = emptyList(),
                bannerMessage = "Welcome to ShitLife, ${newState.fullName}!",
                hapticCounter = it.hapticCounter + 1
            )
        }
        persistState(newState)
    }

    fun resetToCharacterCreation() {
        val engine = lifeEngine ?: return
        viewModelScope.launch(Dispatchers.IO) { saveRepo.clearPrimarySave() }
        _uiState.update {
            it.copy(
                gameState = null,
                pendingEvents = emptyList(),
                draft = engine.randomizeDraft(Random.nextLong(10000L, 9999999L)),
                bannerMessage = null
            )
        }
    }

    fun continueAsChild(childId: String) {
        val engine = lifeEngine ?: return
        val dead = _uiState.value.gameState ?: return
        val heirState = engine.continueAsChild(dead, childId)
        _uiState.update {
            it.copy(
                gameState = heirState,
                pendingEvents = emptyList(),
                bannerMessage = "Continuing dynasty as ${heirState.fullName} (Gen ${heirState.generation})!",
                hapticCounter = it.hapticCounter + 1
            )
        }
        persistState(heirState)
    }

    // ---- Core Age-Up Loop ----

    fun ageUp() {
        val engine = lifeEngine ?: return
        val current = _uiState.value.gameState ?: return
        if (!current.isAlive || _uiState.value.pendingEvents.isNotEmpty()) return

        val res = engine.ageUp(current, matureMode = settings.value.matureMode)
        val diedNow = current.isAlive && !res.state.isAlive

        _uiState.update {
            it.copy(
                gameState = res.state,
                pendingEvents = res.events,
                hapticCounter = if (diedNow || res.events.isNotEmpty()) it.hapticCounter + 1 else it.hapticCounter,
                bannerMessage = if (diedNow) "You died at age ${res.state.age}: ${res.state.deathCause}" else null
            )
        }
        emitFloatingDeltas(res.deltas)
        persistState(res.state)

        if (diedNow) {
            val countryName = engine.countryFor(res.state.countryId).name
            viewModelScope.launch(Dispatchers.IO) {
                saveRepo.recordHallOfFame(res.state, countryName)
            }
        }
    }

    fun resolveCurrentEvent(choiceIndex: Int) {
        val engine = lifeEngine ?: return
        val current = _uiState.value.gameState ?: return
        val queue = _uiState.value.pendingEvents
        if (queue.isEmpty()) return

        val currentEvent = queue.first()
        val outcome = engine.resolveEventChoice(current, currentEvent, choiceIndex)
        val remaining = buildList {
            if (outcome.chainedEvent != null) add(outcome.chainedEvent)
            addAll(queue.drop(1))
        }

        _uiState.update {
            it.copy(
                gameState = outcome.state,
                pendingEvents = remaining,
                bannerMessage = outcome.message,
                hapticCounter = if (outcome.majorHaptic) it.hapticCounter + 1 else it.hapticCounter
            )
        }
        emitFloatingDeltas(outcome.deltas)
        persistState(outcome.state)
    }

    // ---- Action Dispatchers ----

    private fun applyOutcome(block: (LifeActionEngine, GameState) -> ActionOutcome) {
        val engine = actionEngine ?: return
        val current = _uiState.value.gameState ?: return
        if (!current.isAlive) return
        val outcome = block(engine, current)
        _uiState.update {
            it.copy(
                gameState = outcome.state,
                bannerMessage = outcome.message,
                hapticCounter = if (outcome.majorHaptic) it.hapticCounter + 1 else it.hapticCounter
            )
        }
        emitFloatingDeltas(outcome.deltas)
        persistState(outcome.state)
    }

    fun enrollEducation(edu: EducationDef, major: String?, useLoan: Boolean) =
        applyOutcome { e, s -> e.enrollEducation(s, edu, major, useLoan) }

    fun studyHarder() = applyOutcome { e, s -> e.studyHarder(s) }
    fun joinExtracurricular(id: String) = applyOutcome { e, s -> e.joinExtracurricular(s, id) }
    fun cheatOnExam() = applyOutcome { e, s -> e.cheatOnExam(s) }
    fun dropOutOfSchool() = applyOutcome { e, s -> e.dropOutOfSchool(s) }

    fun applyForCareer(career: CareerDef, asSideHustle: Boolean = false) =
        applyOutcome { e, s -> e.applyForCareer(s, career, asSideHustle) }

    fun workHarder() = applyOutcome { e, s -> e.workHarder(s) }
    fun askForRaise() = applyOutcome { e, s -> e.askForRaise(s) }
    fun quitJob(retire: Boolean = false) = applyOutcome { e, s -> e.quitJob(s, retire) }

    fun interactWithNpc(npcId: String, interaction: RelationshipInteractionDef) =
        applyOutcome { e, s -> e.interactWithNpc(s, npcId, interaction) }

    fun meetSomeoneNew(asPartner: Boolean) = applyOutcome { e, s -> e.meetSomeoneNew(s, asPartner) }

    fun performActivity(activity: ActivityDef, targetCountryId: String? = null) =
        applyOutcome { e, s -> e.performActivity(s, activity, targetCountryId) }

    fun commitCrime(crime: CrimeDef) = applyOutcome { e, s -> e.commitCrime(s, crime) }
    fun prisonAction(action: String) = applyOutcome { e, s -> e.prisonAction(s, action) }

    fun buyItem(item: ItemDef) = applyOutcome { e, s -> e.buyItem(s, item) }
    fun buyAsset(asset: AssetDef, useMortgage: Boolean) = applyOutcome { e, s -> e.buyAsset(s, asset, useMortgage) }
    fun manageAsset(instanceId: String, action: String) = applyOutcome { e, s -> e.manageAsset(s, instanceId, action) }
    fun rentHome(asset: AssetDef) = applyOutcome { e, s -> e.rentHome(s, asset) }

    fun adoptPet(petDef: PetDef, customName: String? = null) = applyOutcome { e, s -> e.adoptPet(s, petDef, customName) }
    fun petAction(petId: String, action: String) = applyOutcome { e, s -> e.petAction(s, petId, action) }

    fun transferSavings(amount: Double, deposit: Boolean) = applyOutcome { e, s -> e.transferSavings(s, amount, deposit) }
    fun tradeMarket(ticker: String, isCrypto: Boolean, amount: Double, buy: Boolean) =
        applyOutcome { e, s -> e.tradeMarket(s, ticker, isCrypto, amount, buy) }

    fun takeLoan(amount: Double) = applyOutcome { e, s -> e.takeLoan(s, amount) }
    fun repayDebt(amount: Double) = applyOutcome { e, s -> e.repayDebt(s, amount) }
    fun declareBankruptcy() = applyOutcome { e, s -> e.declareBankruptcy(s) }
    fun toggleHealthInsurance() = applyOutcome { e, s -> e.toggleHealthInsurance(s) }
    fun updateWillRecipient(recipientId: String?) = applyOutcome { e, s -> e.updateWillRecipient(s, recipientId) }

    fun updateIdentityMeta(religion: String? = null, politics: String? = null) {
        val current = _uiState.value.gameState ?: return
        val next = current.copy(
            religion = religion ?: current.religion,
            politics = politics ?: current.politics
        )
        _uiState.update { it.copy(gameState = next, bannerMessage = "Personal profile updated.") }
        persistState(next)
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    // ---- Underworld & After Dark ----

    private fun applyUnderworld(block: (UnderworldAndAfterDarkEngine, GameState) -> ActionOutcome) {
        val engine = underworldEngine ?: return
        val current = _uiState.value.gameState ?: return
        if (!current.isAlive) return
        val outcome = block(engine, current)
        _uiState.update {
            it.copy(
                gameState = outcome.state,
                bannerMessage = outcome.message,
                hapticCounter = if (outcome.majorHaptic) it.hapticCounter + 1 else it.hapticCounter
            )
        }
        emitFloatingDeltas(outcome.deltas)
        persistState(outcome.state)
    }

    fun joinSyndicate(syndicate: SyndicateDef) = applyUnderworld { e, s -> e.joinSyndicate(s, syndicate) }
    fun leaveSyndicate() = applyUnderworld { e, s -> e.leaveSyndicate(s) }
    fun runSyndicateMission(mission: SyndicateMissionDef) = applyUnderworld { e, s -> e.runSyndicateMission(s, mission) }
    fun bribePolice() = applyUnderworld { e, s -> e.bribePolice(s) }
    fun launderMoney() = applyUnderworld { e, s -> e.launderMoney(s) }
    fun enterWitnessProtection() = applyUnderworld { e, s -> e.enterWitnessProtection(s) }
    fun buyBlackMarketItem(item: BlackMarketItemDef) = applyUnderworld { e, s -> e.buyBlackMarketItem(s, item) }
    fun joinPrisonGang(gang: PrisonGangDef) = applyUnderworld { e, s -> e.joinPrisonGang(s, gang) }
    fun prisonBribeGuard() = applyUnderworld { e, s -> e.prisonBribeGuard(s) }
    fun toggleProtectionDefault() = applyUnderworld { e, s -> e.toggleProtectionDefault(s) }
    fun toggleSpicyAccount() = applyUnderworld { e, s -> e.toggleSpicyAccount(s) }
    fun postSpicyContent() = applyUnderworld { e, s -> e.postSpicyContent(s) }
    fun performAfterDarkAction(action: AfterDarkActionDef, useProtection: Boolean) =
        applyUnderworld { e, s -> e.performAfterDarkAction(s, action, useProtection) }

    // ---- Settings ----

    fun setDarkMode(enabled: Boolean) = viewModelScope.launch { settingsRepo.setDarkMode(enabled) }
    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setHapticsEnabled(enabled) }
    fun setSoundEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setSoundEnabled(enabled) }
    fun setMatureMode(enabled: Boolean) = viewModelScope.launch { settingsRepo.setMatureMode(enabled) }
    fun clearLeaderboard() = viewModelScope.launch(Dispatchers.IO) { saveRepo.clearLeaderboard() }

    private fun persistState(state: GameState) {
        viewModelScope.launch(Dispatchers.IO) {
            saveRepo.saveGameState(state)
        }
    }

    private fun emitFloatingDeltas(deltas: List<StatDelta>) {
        if (deltas.isEmpty()) return
        val newItems = deltas.take(4).mapNotNull { d ->
            val text = if (d.statKey == "money") {
                if (d.moneyDelta == 0.0) return@mapNotNull null
                val sign = if (d.moneyDelta > 0) "+" else ""
                "$sign${LifeEngine.formatMoney(d.moneyDelta)}"
            } else {
                if (d.delta == 0) return@mapNotNull null
                val sign = if (d.delta > 0) "+" else ""
                "$sign${d.delta} ${d.label}"
            }
            val positive = if (d.statKey == "stress") d.delta < 0 else (d.delta > 0 || d.moneyDelta > 0)
            FloatingDelta(id = ++deltaCounter, label = text, isPositive = positive)
        }
        if (newItems.isEmpty()) return
        _uiState.update { it.copy(floatingDeltas = (it.floatingDeltas + newItems).takeLast(6)) }
        viewModelScope.launch {
            delay(1800)
            val ids = newItems.map { it.id }.toSet()
            _uiState.update { st -> st.copy(floatingDeltas = st.floatingDeltas.filterNot { it.id in ids }) }
        }
    }
}
