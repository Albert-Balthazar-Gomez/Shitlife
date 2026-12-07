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
import com.example.data.model.BusinessDef
import com.example.data.model.CareerDef
import com.example.data.model.CharacterDraft
import com.example.data.model.CrimeDef
import com.example.data.model.EducationDef
import com.example.data.model.EventDef
import com.example.data.model.FameActionDef
import com.example.data.model.GameDataLoader
import com.example.data.model.GameState
import com.example.data.model.HookupCandidate
import com.example.data.model.ItemDef
import com.example.data.model.PetDef
import com.example.data.model.PoliticalOfficeDef
import com.example.data.model.PrisonGangDef
import com.example.data.model.RelationshipInteractionDef
import com.example.data.model.ShitLifeData
import com.example.data.model.StatDelta
import com.example.data.model.SyndicateDef
import com.example.data.model.SyndicateMissionDef
import com.example.engine.ActionOutcome
import com.example.engine.BitLifePremiumEngine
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
    val hapticCounter: Int = 0,
    val canTimeMachine: Boolean = false,
    val pendingHookup: HookupCandidate? = null,
    val makeLoveTargetNpcId: String? = null,
    val showGodModeDialog: Boolean = false
)

class ShitLifeViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ShitLifeDatabase.getInstance(application)
    private val saveRepo = GameSaveRepository(database.saveSlotDao(), database.hallOfFameDao())
    private val settingsRepo = SettingsRepository(application)

    private var lifeEngine: LifeEngine? = null
    private var actionEngine: LifeActionEngine? = null
    private var underworldEngine: UnderworldAndAfterDarkEngine? = null
    private var premiumEngine: BitLifePremiumEngine? = null
    private val stateHistory = ArrayDeque<GameState>()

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
                premiumEngine = BitLifePremiumEngine(engine)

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
        stateHistory.clear()
        _uiState.update {
            it.copy(
                gameState = newState,
                pendingEvents = emptyList(),
                canTimeMachine = false,
                pendingHookup = null,
                makeLoveTargetNpcId = null,
                showGodModeDialog = false,
                bannerMessage = "Welcome to ShitLife, ${newState.fullName}!",
                hapticCounter = it.hapticCounter + 1
            )
        }
        persistState(newState)
    }

    fun resetToCharacterCreation() {
        val engine = lifeEngine ?: return
        stateHistory.clear()
        viewModelScope.launch(Dispatchers.IO) { saveRepo.clearPrimarySave() }
        _uiState.update {
            it.copy(
                gameState = null,
                pendingEvents = emptyList(),
                canTimeMachine = false,
                pendingHookup = null,
                makeLoveTargetNpcId = null,
                showGodModeDialog = false,
                draft = engine.randomizeDraft(Random.nextLong(10000L, 9999999L)),
                bannerMessage = null
            )
        }
    }

    fun continueAsChild(childId: String) {
        val engine = lifeEngine ?: return
        val dead = _uiState.value.gameState ?: return
        val heirState = engine.continueAsChild(dead, childId)
        stateHistory.clear()
        _uiState.update {
            it.copy(
                gameState = heirState,
                pendingEvents = emptyList(),
                canTimeMachine = false,
                bannerMessage = "Continuing dynasty as ${heirState.fullName} (Gen ${heirState.generation})!",
                hapticCounter = it.hapticCounter + 1
            )
        }
        persistState(heirState)
    }

    // ---- Core Age-Up Loop & Free Time Machine ----

    fun ageUp() {
        val engine = lifeEngine ?: return
        val current = _uiState.value.gameState ?: return
        if (!current.isAlive || _uiState.value.pendingEvents.isNotEmpty()) return

        // Save snapshot for Free Time Machine (up to 10 years back)
        stateHistory.addLast(current)
        while (stateHistory.size > 10) stateHistory.removeFirst()

        val res = engine.ageUp(current, matureMode = settings.value.matureMode)
        val diedNow = current.isAlive && !res.state.isAlive

        _uiState.update {
            it.copy(
                gameState = res.state,
                pendingEvents = res.events,
                canTimeMachine = stateHistory.isNotEmpty(),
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

    fun timeMachineRewind() {
        if (stateHistory.isEmpty()) {
            _uiState.update { it.copy(bannerMessage = "Time Machine needs at least 1 aged-up year to rewind.") }
            return
        }
        val restored = stateHistory.removeLast()
        _uiState.update {
            it.copy(
                gameState = restored,
                pendingEvents = emptyList(),
                canTimeMachine = stateHistory.isNotEmpty(),
                bannerMessage = "TIME MACHINE (FREE): Rewound back to Age ${restored.age}!",
                hapticCounter = it.hapticCounter + 1
            )
        }
        persistState(restored)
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

    // ---- BitLife Free Premium, Intimacy & God Mode ----

    private fun applyPremium(block: (BitLifePremiumEngine, GameState) -> ActionOutcome) {
        val engine = premiumEngine ?: return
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

    fun openMakeLoveDialog(npcId: String) {
        _uiState.update { it.copy(makeLoveTargetNpcId = npcId) }
    }

    fun dismissMakeLoveDialog() {
        _uiState.update { it.copy(makeLoveTargetNpcId = null) }
    }

    fun confirmMakeLove(npcId: String, useProtection: Boolean) {
        dismissMakeLoveDialog()
        applyPremium { e, s -> e.makeLoveWithNpc(s, npcId, useProtection) }
    }

    fun openHookupSearch() {
        val engine = premiumEngine ?: return
        val current = _uiState.value.gameState ?: return
        if (!current.isAlive || current.inJail) return
        if (current.age < 18) {
            _uiState.update { it.copy(bannerMessage = "Must be 18+ to use the Hookup Finder.") }
            return
        }
        val (nextState, candidate) = engine.generateHookupCandidate(current)
        _uiState.update { it.copy(gameState = nextState, pendingHookup = candidate) }
        persistState(nextState)
    }

    fun dismissHookup() {
        _uiState.update { it.copy(pendingHookup = null) }
    }

    fun resolveHookup(useProtection: Boolean) {
        val candidate = _uiState.value.pendingHookup ?: return
        dismissHookup()
        applyPremium { e, s -> e.resolveHookup(s, candidate, useProtection) }
    }

    fun setShowGodModeDialog(show: Boolean) {
        _uiState.update { it.copy(showGodModeDialog = show) }
    }

    fun godEditSelf(health: Int, happiness: Int, smarts: Int, looks: Int, karma: Int, fame: Int, specialTalent: String) {
        setShowGodModeDialog(false)
        applyPremium { e, s -> e.godEditSelf(s, health, happiness, smarts, looks, karma, fame, specialTalent) }
    }

    fun godEditNpc(npcId: String, relationship: Int, looks: Int, wealth: Int) {
        applyPremium { e, s -> e.godEditNpc(s, npcId, relationship, looks, wealth) }
    }

    fun royalAction(action: String) = applyPremium { e, s -> e.royalAction(s, action) }
    fun runForOffice(office: PoliticalOfficeDef) = applyPremium { e, s -> e.runForOffice(s, office) }
    fun politicalAction(action: String) = applyPremium { e, s -> e.politicalAction(s, action) }
    fun startBusiness(def: BusinessDef) = applyPremium { e, s -> e.startBusiness(s, def) }
    fun manageBusiness(action: String) = applyPremium { e, s -> e.manageBusiness(s, action) }
    fun landlordAction(instanceId: String, action: String) = applyPremium { e, s -> e.landlordAction(s, instanceId, action) }
    fun performFameAction(action: FameActionDef) = applyPremium { e, s -> e.performFameAction(s, action) }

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
        val country = _uiState.value.gameState?.let { lifeEngine?.countryFor(it.countryId) }
        val newItems = deltas.take(4).mapNotNull { d ->
            val text = if (d.statKey == "money") {
                if (d.moneyDelta == 0.0) return@mapNotNull null
                val sign = if (d.moneyDelta > 0) "+" else ""
                val formatted = if (country != null) {
                    LifeEngine.formatMoney(d.moneyDelta, country)
                } else {
                    LifeEngine.formatMoney(d.moneyDelta)
                }
                "$sign$formatted"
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
