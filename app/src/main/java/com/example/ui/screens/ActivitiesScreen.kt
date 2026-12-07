package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityDef
import com.example.data.model.AfterDarkActionDef
import com.example.data.model.BlackMarketItemDef
import com.example.data.model.CrimeDef
import com.example.data.model.GameState
import com.example.data.model.PrisonGangDef
import com.example.data.model.ShitLifeData
import com.example.data.model.SyndicateDef
import com.example.data.model.SyndicateMissionDef
import com.example.engine.LifeEngine
import com.example.ui.components.ShitLifeCard
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HotCrimson
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VividViolet

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivitiesScreen(
    data: ShitLifeData,
    state: GameState,
    matureMode: Boolean,
    onPerformActivity: (ActivityDef, String?) -> Unit,
    onCommitCrime: (CrimeDef) -> Unit,
    onPrisonAction: (String) -> Unit,
    onJoinPrisonGang: (PrisonGangDef) -> Unit,
    onPrisonBribeGuard: () -> Unit,
    onJoinSyndicate: (SyndicateDef) -> Unit,
    onLeaveSyndicate: () -> Unit,
    onRunSyndicateMission: (SyndicateMissionDef) -> Unit,
    onBribePolice: () -> Unit,
    onLaunderMoney: () -> Unit,
    onWitnessProtection: () -> Unit,
    onBuyBlackMarket: (BlackMarketItemDef) -> Unit,
    onToggleProtection: () -> Unit,
    onToggleSpicyAccount: () -> Unit,
    onPostSpicyContent: () -> Unit,
    onPerformAfterDark: (AfterDarkActionDef, Boolean) -> Unit,
    onOpenHookup: () -> Unit
) {
    val hubTabs = buildList {
        add("Activities")
        add("Underworld")
        if (matureMode) add("After Dark 18+")
    }
    var selectedHub by remember { mutableStateOf("Activities") }
    if (!matureMode && selectedHub == "After Dark 18+") {
        selectedHub = "Activities"
    }

    val activityCategories = listOf("All") + data.activities.map { it.category }.distinct()
    var selectedActivityCategory by remember { mutableStateOf("All") }
    var selectedUnderworldSubTab by remember { mutableStateOf("Crimes & Heists") }
    var crimeSeverityFilter by remember { mutableStateOf("All") }
    var selectedAfterDarkCat by remember { mutableStateOf("All") }
    var emigratePending by remember { mutableStateOf<ActivityDef?>(null) }

    val country = data.countries.firstOrNull { it.id == state.countryId } ?: data.countries.first()

    if (emigratePending != null) {
        AlertDialog(
            onDismissRequest = { emigratePending = null },
            title = { Text("Choose Destination Country") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.countries.filter { it.id != state.countryId }.forEach { dest ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                onPerformActivity(emigratePending!!, dest.id)
                                emigratePending = null
                            },
                            label = { Text("${dest.name} (${dest.currency} ${dest.symbol})") }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { emigratePending = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Primary Hub Switcher: Activities | Underworld | After Dark 18+
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                hubTabs.forEach { tab ->
                    val isSelected = selectedHub == tab
                    val activeColor = when (tab) {
                        "Underworld" -> HotCrimson
                        "After Dark 18+" -> VividViolet
                        else -> AcidLime
                    }
                    Button(
                        onClick = { selectedHub = tab },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("do_hub_$tab"),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) activeColor else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isSelected) {
                                if (tab == "Activities") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onError
                            } else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text(
                            text = when (tab) {
                                "After Dark 18+" -> "18+ Dark"
                                else -> tab
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        when (selectedHub) {
            "Underworld" -> {
                underworldTabContent(
                    data = data,
                    state = state,
                    country = country,
                    selectedSubTab = selectedUnderworldSubTab,
                    onSelectSubTab = { selectedUnderworldSubTab = it },
                    crimeSeverityFilter = crimeSeverityFilter,
                    onSelectCrimeFilter = { crimeSeverityFilter = it },
                    onCommitCrime = onCommitCrime,
                    onPrisonAction = onPrisonAction,
                    onJoinPrisonGang = onJoinPrisonGang,
                    onPrisonBribeGuard = onPrisonBribeGuard,
                    onJoinSyndicate = onJoinSyndicate,
                    onLeaveSyndicate = onLeaveSyndicate,
                    onRunSyndicateMission = onRunSyndicateMission,
                    onBribePolice = onBribePolice,
                    onLaunderMoney = onLaunderMoney,
                    onWitnessProtection = onWitnessProtection,
                    onBuyBlackMarket = onBuyBlackMarket
                )
            }

            "After Dark 18+" -> {
                afterDarkTabContent(
                    data = data,
                    state = state,
                    country = country,
                    selectedCategory = selectedAfterDarkCat,
                    onSelectCategory = { selectedAfterDarkCat = it },
                    onToggleProtection = onToggleProtection,
                    onToggleSpicyAccount = onToggleSpicyAccount,
                    onPostSpicyContent = onPostSpicyContent,
                    onPerformAfterDark = onPerformAfterDark,
                    onOpenHookup = onOpenHookup
                )
            }

            else -> {
                // Social Media & Licenses status card
                item {
                    ShitLifeCard(borderColor = ElectricCyan) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("SOCIAL MEDIA & FAME", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                    Text(
                                        "${"%,d".format(state.socialMediaFollowers)} Followers • ${state.socialMediaPosts} Posts",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Text("FAME ${state.fame}%", style = MaterialTheme.typography.titleMedium, color = CyberAmber, fontFamily = MonoFontFamily)
                            }
                            val badges = buildList {
                                if (state.licenses.isNotEmpty()) add("Licenses: ${state.licenses.joinToString(", ")}")
                                if (state.martialArtsLevel > 0) add("Martial Arts Lv.${state.martialArtsLevel}")
                                if (state.onBirthControl) add("Birth Control: ON")
                                if (state.isSterilized) add("Vasectomy")
                            }
                            if (badges.isNotEmpty()) {
                                Text(
                                    badges.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AcidLime
                                )
                            }
                        }
                    }
                }

                // Category Filter Chips
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        activityCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedActivityCategory == cat,
                                onClick = { selectedActivityCategory = cat },
                                label = { Text(cat) },
                                modifier = Modifier.testTag("activity_cat_$cat")
                            )
                        }
                    }
                }

                val filtered = data.activities.filter {
                    selectedActivityCategory == "All" || it.category == selectedActivityCategory
                }
                items(filtered) { activity ->
                    val ageOk = state.age in activity.ageMin..activity.ageMax && !state.inJail
                    val localBase = LifeEngine.localPrice(activity.cost, country)
                    val cost = if (activity.category == "Medical" && state.hasHealthInsurance) localBase * 0.25 else localBase
                    ShitLifeCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(activity.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${activity.category} • Ages ${activity.ageMin}–${activity.ageMax} • ${if (cost <= 0) "Free" else LifeEngine.formatMoney(cost, country)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = {
                                    if (activity.id == "emigrate") emigratePending = activity
                                    else onPerformActivity(activity, null)
                                },
                                enabled = ageOk,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (activity.category == "Medical") HotCrimson else AcidLime,
                                    contentColor = if (activity.category == "Medical") MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("activity_${activity.id}")
                            ) {
                                Text("Do It")
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
