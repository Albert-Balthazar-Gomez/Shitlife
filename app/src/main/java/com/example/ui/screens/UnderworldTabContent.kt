package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BlackMarketItemDef
import com.example.data.model.CountryDef
import com.example.data.model.CrimeDef
import com.example.data.model.GameState
import com.example.data.model.PrisonGangDef
import com.example.data.model.ShitLifeData
import com.example.data.model.SyndicateDef
import com.example.data.model.SyndicateMissionDef
import com.example.engine.ConditionEvaluator
import com.example.engine.LifeEngine
import com.example.ui.components.ShitLifeCard
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HotCrimson
import com.example.ui.theme.MintEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VividViolet
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.underworldTabContent(
    data: ShitLifeData,
    state: GameState,
    country: CountryDef,
    selectedSubTab: String,
    onSelectSubTab: (String) -> Unit,
    crimeSeverityFilter: String,
    onSelectCrimeFilter: (String) -> Unit,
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
    onBuyBlackMarket: (BlackMarketItemDef) -> Unit
) {
    // 1. Police Heat & Notoriety Card
    item {
        val heatColor = when {
            state.heat >= 65 -> HotCrimson
            state.heat >= 35 -> CyberAmber
            else -> MintEmerald
        }
        ShitLifeCard(borderColor = heatColor.copy(alpha = 0.7f)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.LocalPolice, contentDescription = "Police Heat", tint = heatColor)
                        Text("POLICE HEAT / NOTORIETY", style = MaterialTheme.typography.titleSmall, color = heatColor)
                    }
                    Text(
                        "${state.heat}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = heatColor,
                        fontFamily = MonoFontFamily,
                        modifier = Modifier.testTag("underworld_heat_text")
                    )
                }
                LinearProgressIndicator(
                    progress = { (state.heat / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = heatColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Text(
                    if (state.heat >= 65) "HIGH RAID RISK! Police may raid you on Age Up unless you cool off."
                    else "Total Crimes: ${state.totalCrimesCommitted} • Record: ${if (state.criminalRecord) "Felon" else "Clean"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!state.inJail) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = onBribePolice,
                            enabled = state.heat > 0,
                            modifier = Modifier.testTag("btn_bribe_police")
                        ) { Text("Bribe Police") }
                        OutlinedButton(
                            onClick = onLaunderMoney,
                            enabled = state.money >= LifeEngine.localPrice(4500.0, country),
                            modifier = Modifier.testTag("btn_launder_money")
                        ) { Text("Launder Cash") }
                        if (state.inSyndicate || state.heat >= 40 || state.criminalRecord) {
                            OutlinedButton(
                                onClick = onWitnessProtection,
                                modifier = Modifier.testTag("btn_witness_protection")
                            ) { Text("Witness Protection") }
                        }
                    }
                }
            }
        }
    }

    // 2. Prison Overhaul Card (when jailed)
    if (state.inJail) {
        item {
            val activeGang = data.prisonGangs.firstOrNull { it.id == state.prisonGangId }
            ShitLifeCard(borderColor = HotCrimson, containerColor = MaterialTheme.colorScheme.errorContainer) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Gavel, contentDescription = "Prison", tint = HotCrimson)
                        Text(
                            "PRISON CELLBLOCK (${state.jailYearsLeft} yr left)",
                            style = MaterialTheme.typography.titleMedium,
                            color = HotCrimson
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onPrisonAction("bail") }, modifier = Modifier.weight(1f)) { Text("Bail") }
                        OutlinedButton(onClick = { onPrisonAction("lawyer") }, modifier = Modifier.weight(1f)) { Text("Appeal") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = onPrisonBribeGuard,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_prison_bribe_guard")
                        ) { Text("Bribe Guard") }
                        Button(
                            onClick = { onPrisonAction("escape") },
                            colors = ButtonDefaults.buttonColors(containerColor = HotCrimson),
                            modifier = Modifier.weight(1f)
                        ) { Text("Escape") }
                    }
                    if (activeGang != null) {
                        Text(
                            "Prison Gang: ${activeGang.name} — ${activeGang.perk}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AcidLime
                        )
                    } else {
                        Text("JOIN A PRISON GANG", style = MaterialTheme.typography.labelMedium, color = CyberAmber)
                        data.prisonGangs.forEach { gang ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(gang.name, style = MaterialTheme.typography.titleSmall)
                                    Text(gang.perk, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                OutlinedButton(
                                    onClick = { onJoinPrisonGang(gang) },
                                    modifier = Modifier.testTag("gang_${gang.id}")
                                ) { Text("Join") }
                            }
                        }
                    }
                }
            }
        }
    }

    // 3. Underworld Section Switcher
    item {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Crimes & Heists", "Syndicates", "Black Market").forEach { tab ->
                FilterChip(
                    selected = selectedSubTab == tab,
                    onClick = { onSelectSubTab(tab) },
                    label = { Text(tab) },
                    modifier = Modifier.testTag("underworld_tab_$tab")
                )
            }
        }
    }

    when (selectedSubTab) {
        "Syndicates" -> {
            val activeSyn = data.syndicates.firstOrNull { it.id == state.syndicateId }
            if (activeSyn != null) {
                val rankTitle = activeSyn.ranks.getOrElse(state.syndicateRank) { "Member" }
                val yearlyCut = (activeSyn.cutCurve.getOrElse(state.syndicateRank) { 20000.0 }) * 0.45 * country.salaryScale
                item {
                    ShitLifeCard(borderColor = VividViolet) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(activeSyn.name.uppercase(), style = MaterialTheme.typography.titleMedium, color = VividViolet)
                                    Text("Rank: $rankTitle • Yearly Cut: ${LifeEngine.formatMoney(yearlyCut, country)}", style = MaterialTheme.typography.bodySmall)
                                }
                                OutlinedButton(
                                    onClick = onLeaveSyndicate,
                                    modifier = Modifier.testTag("btn_leave_syndicate")
                                ) { Text("Leave") }
                            }
                            Text("Standing: ${state.syndicateStanding}/100 (85+ promotes on Age Up)", style = MaterialTheme.typography.labelSmall, color = CyberAmber)
                            LinearProgressIndicator(
                                progress = { (state.syndicateStanding / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = VividViolet,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
                item {
                    Text("SYNDICATE OPERATIONS", style = MaterialTheme.typography.titleSmall, color = CyberAmber)
                }
                items(data.syndicateMissions) { mission ->
                    val unlocked = !state.inJail && state.syndicateRank >= mission.minRank
                    val reqRankTitle = activeSyn.ranks.getOrElse(mission.minRank) { "Rank ${mission.minRank}" }
                    ShitLifeCard(borderColor = HotCrimson.copy(alpha = if (unlocked) 0.5f else 0.2f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(mission.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Payout ~${LifeEngine.formatMoney(mission.payout * 0.55 * country.salaryScale, country)} • +${mission.standingGain} Rep • +${mission.heatGain}% Heat",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (state.syndicateRank < mission.minRank) {
                                    Text("Requires: $reqRankTitle", style = MaterialTheme.typography.labelSmall, color = HotCrimson)
                                }
                            }
                            Button(
                                onClick = { onRunSyndicateMission(mission) },
                                enabled = unlocked,
                                colors = ButtonDefaults.buttonColors(containerColor = HotCrimson),
                                modifier = Modifier.testTag("mission_${mission.id}")
                            ) { Text("Run Op") }
                        }
                    }
                }
            } else {
                item {
                    Text("JOIN A CRIME SYNDICATE (18+)", style = MaterialTheme.typography.titleSmall, color = VividViolet)
                }
                items(data.syndicates) { syn ->
                    val eligible = !state.inJail && ConditionEvaluator.matches(syn.joinRequirements, state)
                    val startCut = (syn.cutCurve.firstOrNull() ?: 20000.0) * 0.45 * country.salaryScale
                    ShitLifeCard(borderColor = VividViolet.copy(alpha = 0.5f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(syn.name, style = MaterialTheme.typography.titleMedium)
                                Text(syn.specialty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "Starting Cut: ${LifeEngine.formatMoney(startCut, country)}/yr • Top Rank: ${syn.ranks.lastOrNull() ?: "Boss"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberAmber
                                )
                            }
                            Button(
                                onClick = { onJoinSyndicate(syn) },
                                enabled = eligible,
                                colors = ButtonDefaults.buttonColors(containerColor = VividViolet),
                                modifier = Modifier.testTag("join_syndicate_${syn.id}")
                            ) { Text("Join") }
                        }
                    }
                }
            }
        }

        "Black Market" -> {
            item {
                ShitLifeCard(borderColor = ElectricCyan.copy(alpha = 0.5f)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Security, contentDescription = "Black Market", tint = ElectricCyan)
                        Text(
                            "Every shady dealer carries an undercover sting risk. Syndicate members get -4% sting odds.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(data.blackMarket) { item ->
                val localPrice = LifeEngine.localPrice(item.price, country)
                val canAfford = !state.inJail && state.money >= localPrice
                val stingPct = (item.stingChance * 100).roundToInt()
                val heatLabel = if (item.heatDelta < 0) "${item.heatDelta}% Heat" else "+${item.heatDelta}% Heat"
                ShitLifeCard(borderColor = CyberAmber.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${LifeEngine.formatMoney(localPrice, country)} • Sting Risk: $stingPct% • $heatLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onBuyBlackMarket(item) },
                            enabled = canAfford,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberAmber, contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier.testTag("bm_${item.id}")
                        ) { Text("Buy") }
                    }
                }
            }
        }

        else -> {
            // Crimes & Heists with severity filters
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("All", "Petty (1-2)", "Mid (3-4)", "Heists (5)").forEach { sev ->
                        FilterChip(
                            selected = crimeSeverityFilter == sev,
                            onClick = { onSelectCrimeFilter(sev) },
                            label = { Text(sev) }
                        )
                    }
                }
            }
            val filteredCrimes = data.crimes.filter { crime ->
                when (crimeSeverityFilter) {
                    "Petty (1-2)" -> crime.severity <= 2
                    "Mid (3-4)" -> crime.severity in 3..4
                    "Heists (5)" -> crime.severity >= 5
                    else -> true
                }
            }
            items(filteredCrimes) { crime ->
                val allowed = !state.inJail && ConditionEvaluator.matches(crime.requirements, state)
                ShitLifeCard(borderColor = HotCrimson.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(crime.name, style = MaterialTheme.typography.titleSmall)
                                if (crime.severity >= 5) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = HotCrimson.copy(alpha = 0.18f)) {
                                        Text(
                                            "HEIST",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HotCrimson,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            val minLoot = crime.payoutMin * 0.65 * country.salaryScale
                            val maxLoot = crime.payoutMax * 0.65 * country.salaryScale
                            Text(
                                "Severity ${crime.severity}/5 • ${crime.jailYears}yr risk • Loot ${LifeEngine.formatMoney(minLoot, country)}–${LifeEngine.formatMoney(maxLoot, country)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onCommitCrime(crime) },
                            enabled = allowed,
                            colors = ButtonDefaults.buttonColors(containerColor = HotCrimson),
                            modifier = Modifier.testTag("crime_${crime.id}")
                        ) {
                            Text("Commit")
                        }
                    }
                }
            }
        }
    }

    item { Spacer(Modifier.height(16.dp)) }
}
