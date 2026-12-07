package com.example.ui.navigation

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.ShitLifeViewModel
import com.example.ui.components.EventModalDialog
import com.example.ui.screens.ActivitiesScreen
import com.example.ui.screens.AssetsAndPetsScreen
import com.example.ui.screens.CareersAndEducationScreen
import com.example.ui.screens.CharacterCreationScreen
import com.example.ui.screens.DeathRecapScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.GodModeDialog
import com.example.ui.screens.HookupMatchDialog
import com.example.ui.screens.MainLifeScreen
import com.example.ui.screens.MakeLoveDialog
import com.example.ui.screens.RelationshipsScreen
import com.example.ui.screens.SettingsAndMetaScreen
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.ShitLifeTheme

object ShitLifeRoutes {
    const val MAIN_LIFE = "main_life"
    const val CAREERS = "careers"
    const val RELATIONSHIPS = "relationships"
    const val ACTIVITIES = "activities"
    const val ASSETS = "assets"
    const val FINANCE = "finance"
    const val SETTINGS = "settings"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val PrimaryBottomTabs = listOf(
    BottomTab(ShitLifeRoutes.MAIN_LIFE, "Life", Icons.Default.Favorite),
    BottomTab(ShitLifeRoutes.CAREERS, "Career", Icons.Default.Work),
    BottomTab(ShitLifeRoutes.RELATIONSHIPS, "People", Icons.Default.People),
    BottomTab(ShitLifeRoutes.ACTIVITIES, "Do", Icons.Default.Bolt),
    BottomTab(ShitLifeRoutes.ASSETS, "Assets", Icons.Default.Home)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShitLifeApp(viewModel: ShitLifeViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val leaderboard by viewModel.leaderboard.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Haptic & subtle sound cue on major events
    LaunchedEffect(uiState.hapticCounter) {
        if (uiState.hapticCounter > 0) {
            if (settings.hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            if (settings.soundEnabled) {
                runCatching {
                    val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 40)
                    tg.startTone(ToneGenerator.TONE_PROP_ACK, 70)
                }
            }
        }
    }

    LaunchedEffect(uiState.bannerMessage) {
        val msg = uiState.bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.dismissBanner()
    }

    ShitLifeTheme(darkTheme = settings.darkMode) {
        val data = uiState.gameData
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = AcidLime)
                        Text("Loading shitlife_data.json...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            uiState.error != null || data == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(uiState.error ?: "Unable to initialize game data.", color = MaterialTheme.colorScheme.error)
                }
            }

            uiState.gameState == null -> {
                val draft = uiState.draft
                if (draft != null) {
                    CharacterCreationScreen(
                        data = data,
                        draft = draft,
                        onUpdateDraft = viewModel::updateDraft,
                        onRandomize = viewModel::randomizeDraft,
                        onStartLife = viewModel::startNewLifeFromDraft
                    )
                }
            }

            !uiState.gameState!!.isAlive -> {
                DeathRecapScreen(
                    data = data,
                    state = uiState.gameState!!,
                    canTimeMachine = uiState.canTimeMachine,
                    onTimeMachineRewind = viewModel::timeMachineRewind,
                    onContinueAsChild = viewModel::continueAsChild,
                    onStartNewLife = viewModel::resetToCharacterCreation
                )
            }

            else -> {
                val gameState = uiState.gameState!!
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDest = navBackStackEntry?.destination

                fun navigateTo(route: String) {
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("SHITLIFE", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        "• Age ${gameState.age}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            actions = {
                                if (uiState.canTimeMachine) {
                                    IconButton(
                                        onClick = viewModel::timeMachineRewind,
                                        modifier = Modifier.testTag("time_machine_button")
                                    ) {
                                        Icon(
                                            Icons.Default.History,
                                            contentDescription = "Free Time Machine (-1 Year)",
                                            tint = CyberAmber
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.setShowGodModeDialog(true) },
                                    modifier = Modifier.testTag("god_mode_button")
                                ) {
                                    Icon(
                                        Icons.Default.AutoFixHigh,
                                        contentDescription = "Free God Mode",
                                        tint = AcidLime
                                    )
                                }
                                IconButton(
                                    onClick = { navigateTo(ShitLifeRoutes.FINANCE) },
                                    modifier = Modifier.testTag("nav_finance_button")
                                ) {
                                    Icon(
                                        Icons.Default.AccountBalance,
                                        contentDescription = "Finance & Markets",
                                        tint = if (currentDest?.route == ShitLifeRoutes.FINANCE) AcidLime else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = { navigateTo(ShitLifeRoutes.SETTINGS) },
                                    modifier = Modifier.testTag("nav_settings_button")
                                ) {
                                    Icon(
                                        Icons.Default.Settings,
                                        contentDescription = "Settings & Achievements",
                                        tint = if (currentDest?.route == ShitLifeRoutes.SETTINGS) AcidLime else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        )
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            PrimaryBottomTabs.forEach { tab ->
                                val selected = currentDest?.hierarchy?.any { it.route == tab.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("tab_${tab.route}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = ShitLifeRoutes.MAIN_LIFE
                        ) {
                            composable(ShitLifeRoutes.MAIN_LIFE) {
                                MainLifeScreen(
                                    data = data,
                                    state = gameState,
                                    floatingDeltas = uiState.floatingDeltas,
                                    onAgeUp = viewModel::ageUp,
                                    onPrisonAction = viewModel::prisonAction,
                                    onOpenActivities = { navigateTo(ShitLifeRoutes.ACTIVITIES) }
                                )
                            }
                            composable(ShitLifeRoutes.CAREERS) {
                                CareersAndEducationScreen(
                                    data = data,
                                    state = gameState,
                                    onEnrollEducation = viewModel::enrollEducation,
                                    onStudyHarder = viewModel::studyHarder,
                                    onJoinExtracurricular = viewModel::joinExtracurricular,
                                    onCheatExam = viewModel::cheatOnExam,
                                    onDropOut = viewModel::dropOutOfSchool,
                                    onApplyCareer = viewModel::applyForCareer,
                                    onWorkHarder = viewModel::workHarder,
                                    onAskRaise = viewModel::askForRaise,
                                    onQuitJob = viewModel::quitJob,
                                    onRoyalAction = viewModel::royalAction,
                                    onRunForOffice = viewModel::runForOffice,
                                    onPoliticalAction = viewModel::politicalAction,
                                    onStartBusiness = viewModel::startBusiness,
                                    onManageBusiness = viewModel::manageBusiness,
                                    onPerformFameAction = viewModel::performFameAction
                                )
                            }
                            composable(ShitLifeRoutes.RELATIONSHIPS) {
                                RelationshipsScreen(
                                    data = data,
                                    state = gameState,
                                    onInteract = viewModel::interactWithNpc,
                                    onMeetNew = viewModel::meetSomeoneNew,
                                    onMakeLove = viewModel::openMakeLoveDialog,
                                    onOpenHookup = viewModel::openHookupSearch
                                )
                            }
                            composable(ShitLifeRoutes.ACTIVITIES) {
                                ActivitiesScreen(
                                    data = data,
                                    state = gameState,
                                    matureMode = settings.matureMode,
                                    onPerformActivity = viewModel::performActivity,
                                    onCommitCrime = viewModel::commitCrime,
                                    onPrisonAction = viewModel::prisonAction,
                                    onJoinPrisonGang = viewModel::joinPrisonGang,
                                    onPrisonBribeGuard = viewModel::prisonBribeGuard,
                                    onJoinSyndicate = viewModel::joinSyndicate,
                                    onLeaveSyndicate = viewModel::leaveSyndicate,
                                    onRunSyndicateMission = viewModel::runSyndicateMission,
                                    onBribePolice = viewModel::bribePolice,
                                    onLaunderMoney = viewModel::launderMoney,
                                    onWitnessProtection = viewModel::enterWitnessProtection,
                                    onBuyBlackMarket = viewModel::buyBlackMarketItem,
                                    onToggleProtection = viewModel::toggleProtectionDefault,
                                    onToggleSpicyAccount = viewModel::toggleSpicyAccount,
                                    onPostSpicyContent = viewModel::postSpicyContent,
                                    onPerformAfterDark = viewModel::performAfterDarkAction,
                                    onOpenHookup = viewModel::openHookupSearch
                                )
                            }
                            composable(ShitLifeRoutes.ASSETS) {
                                AssetsAndPetsScreen(
                                    data = data,
                                    state = gameState,
                                    onBuyAsset = viewModel::buyAsset,
                                    onManageAsset = viewModel::manageAsset,
                                    onLandlordAction = viewModel::landlordAction,
                                    onRentHome = viewModel::rentHome,
                                    onBuyItem = viewModel::buyItem,
                                    onAdoptPet = { viewModel.adoptPet(it) },
                                    onPetAction = viewModel::petAction
                                )
                            }
                            composable(ShitLifeRoutes.FINANCE) {
                                FinanceScreen(
                                    data = data,
                                    state = gameState,
                                    onTransferSavings = viewModel::transferSavings,
                                    onTradeMarket = viewModel::tradeMarket,
                                    onTakeLoan = viewModel::takeLoan,
                                    onRepayDebt = viewModel::repayDebt,
                                    onBankruptcy = viewModel::declareBankruptcy,
                                    onToggleInsurance = viewModel::toggleHealthInsurance,
                                    onSetWill = viewModel::updateWillRecipient
                                )
                            }
                            composable(ShitLifeRoutes.SETTINGS) {
                                SettingsAndMetaScreen(
                                    data = data,
                                    state = gameState,
                                    settings = settings,
                                    leaderboard = leaderboard,
                                    onToggleDarkMode = viewModel::setDarkMode,
                                    onToggleHaptics = viewModel::setHapticsEnabled,
                                    onToggleSound = viewModel::setSoundEnabled,
                                    onToggleMatureMode = viewModel::setMatureMode,
                                    onUpdateIdentity = viewModel::updateIdentityMeta,
                                    onStartNewLife = viewModel::resetToCharacterCreation,
                                    onClearLeaderboard = viewModel::clearLeaderboard
                                )
                            }
                        }

                        // Event Modal Dialog when events are queued from Age Up
                        val activeEvent = uiState.pendingEvents.firstOrNull()
                        if (activeEvent != null) {
                            EventModalDialog(
                                event = activeEvent,
                                queueRemaining = uiState.pendingEvents.size,
                                state = gameState,
                                onChoiceSelected = viewModel::resolveCurrentEvent
                            )
                        }

                        // Free God Mode Dialog
                        if (uiState.showGodModeDialog) {
                            GodModeDialog(
                                data = data,
                                state = gameState,
                                onDismiss = { viewModel.setShowGodModeDialog(false) },
                                onApplySelf = viewModel::godEditSelf,
                                onApplyNpc = viewModel::godEditNpc
                            )
                        }

                        // Make Love (Protected / Unprotected Impregnate) Dialog
                        val loveTarget = uiState.makeLoveTargetNpcId?.let { id ->
                            gameState.relationships.firstOrNull { it.id == id && it.isAlive }
                        }
                        if (loveTarget != null) {
                            MakeLoveDialog(
                                npc = loveTarget,
                                state = gameState,
                                onDismiss = viewModel::dismissMakeLoveDialog,
                                onConfirm = { useProtection -> viewModel.confirmMakeLove(loveTarget.id, useProtection) }
                            )
                        }

                        // Hookup Finder Dialog
                        val hookupCandidate = uiState.pendingHookup
                        if (hookupCandidate != null) {
                            HookupMatchDialog(
                                candidate = hookupCandidate,
                                state = gameState,
                                onDismiss = viewModel::dismissHookup,
                                onNextMatch = viewModel::openHookupSearch,
                                onConfirm = viewModel::resolveHookup
                            )
                        }
                    }
                }
            }
        }
    }
}
