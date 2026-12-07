package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.GameState
import com.example.data.model.LifeLogEntry
import com.example.data.model.ShitLifeData
import com.example.engine.LifeEngine
import com.example.ui.FloatingDelta
import com.example.ui.components.FloatingDeltasOverlay
import com.example.ui.components.MiniStatChip
import com.example.ui.components.ShitLifeCard
import com.example.ui.components.StatMeterRow
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HotCrimson
import com.example.ui.theme.MintEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VividViolet

@Composable
fun MainLifeScreen(
    data: ShitLifeData,
    state: GameState,
    floatingDeltas: List<FloatingDelta>,
    onAgeUp: () -> Unit,
    onPrisonAction: (String) -> Unit,
    onOpenActivities: () -> Unit
) {
    val country = data.countries.firstOrNull { it.id == state.countryId } ?: data.countries.first()
    val currentJob = state.currentCareerId?.let { id -> data.careers.firstOrNull { it.id == id } }
    val currentEdu = state.currentEducationId?.let { id -> data.education.firstOrNull { it.id == id } }
    val currentOffice = state.politicalOfficeId?.let { id -> data.politicalOffices.firstOrNull { it.id == id } }
    val royalTitle = if (state.isRoyal) country.royalTitles.getOrElse(state.royalRank) { "Royal" } else null
    val subtitle = when {
        state.inJail -> "Inmate (${state.jailYearsLeft} yr left) • ${country.name} (${country.currency})"
        state.isHomeless && currentJob == null -> "Homeless & Unemployed • ${country.name} (${country.currency})"
        state.isHomeless && currentJob != null -> "Homeless • ${currentJob.name} • ${country.name}"
        royalTitle != null -> "$royalTitle of ${country.name} • ${country.currency}"
        currentOffice != null -> "${currentOffice.name} • ${country.name} (${country.currency})"
        state.ownedBusiness != null -> "CEO, ${state.ownedBusiness.name} • ${country.name}"
        currentJob != null -> "${currentJob.promotionPath.getOrElse(state.careerRank) { currentJob.name }} • ${country.name}"
        currentEdu != null -> "${currentEdu.name}${state.major?.let { " ($it)" } ?: ""} • ${country.name}"
        state.isRetired -> "Retired • ${country.name} (${country.currency})"
        state.age >= 18 -> "Unemployed • ${country.name} (${country.currency})"
        else -> "${state.gender} • ${country.name} (${country.currency})"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Identity & Net Worth Hero Card
            item {
                ShitLifeCard(
                    borderColor = if (state.inJail || state.isHomeless) HotCrimson else MaterialTheme.colorScheme.outline
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.fullName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (state.inJail || state.isHomeless) HotCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "AGE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "${state.age}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontFamily = MonoFontFamily,
                                        modifier = Modifier.testTag("character_age_text")
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.background
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("CASH (${country.currency})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = LifeEngine.formatMoney(state.money, country),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (state.money >= 0) CyberAmber else HotCrimson,
                                        fontFamily = MonoFontFamily,
                                        modifier = Modifier.testTag("character_money_text")
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.background
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    val netWorth = state.calculateNetWorth()
                                    Text("NET WORTH", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = LifeEngine.formatMoney(netWorth, country),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (netWorth > 0.0) MintEmerald else HotCrimson,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                            }
                        }
                        if (state.isHomeless || state.heat >= 25 || state.inSyndicate || state.spicyAccountActive || state.isRoyal || state.specialTalent != "None" || state.statuses.contains("pregnant") || state.partnerPregnant) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (state.isHomeless) {
                                    MiniStatChip("HOUSING", "Homeless", HotCrimson, Modifier.weight(1f))
                                }
                                if (state.isRoyal) {
                                    MiniStatChip("RESPECT", "${state.royalRespect}%", CyberAmber, Modifier.weight(1f))
                                }
                                if (state.heat >= 25) {
                                    MiniStatChip("HEAT", "${state.heat}%", HotCrimson, Modifier.weight(1f))
                                }
                                if (state.inSyndicate) {
                                    val syn = data.syndicates.firstOrNull { it.id == state.syndicateId }
                                    val title = syn?.ranks?.getOrElse(state.syndicateRank) { "Member" } ?: "Syndicate"
                                    MiniStatChip("SYNDICATE", title, VividViolet, Modifier.weight(1f))
                                }
                                if (state.spicyAccountActive) {
                                    MiniStatChip("SPICY SUBS", "${state.spicySubscribers}", VividViolet, Modifier.weight(1f))
                                }
                                if (state.statuses.contains("pregnant") || state.partnerPregnant) {
                                    MiniStatChip("EXPECTING", "Baby Due!", MintEmerald, Modifier.weight(1f))
                                } else if (state.specialTalent != "None" && !state.isRoyal && !state.inSyndicate && !state.isHomeless) {
                                    MiniStatChip("TALENT", state.specialTalent, AcidLime, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Prison Alert Panel when jailed
            if (state.inJail) {
                item {
                    ShitLifeCard(
                        borderColor = HotCrimson,
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Gavel, contentDescription = "Prison", tint = HotCrimson)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "INCARCERATED — ${state.jailYearsLeft} YEAR(S) LEFT",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = HotCrimson
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onPrisonAction("bail") },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Bail") }
                                OutlinedButton(
                                    onClick = { onPrisonAction("lawyer") },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Appeal") }
                                Button(
                                    onClick = { onPrisonAction("escape") },
                                    colors = ButtonDefaults.buttonColors(containerColor = HotCrimson),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Escape") }
                            }
                        }
                    }
                }
            }

            // Homeless & Dead Broke Alert
            if (state.isHomeless && !state.inJail) {
                item {
                    ShitLifeCard(
                        borderColor = HotCrimson,
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("HOMELESS & DEAD BROKE", style = MaterialTheme.typography.titleSmall, color = HotCrimson)
                                Text(
                                    "You have no roof and no savings. Sleeping rough drains Health & Happiness—apply for a job or work a local shop shift to earn cash.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            OutlinedButton(onClick = onOpenActivities) {
                                Text("Work Shift")
                            }
                        }
                    }
                }
            }

            // Active Disease Alert
            if (state.activeDiseases.isNotEmpty()) {
                item {
                    val diseaseNames = state.activeDiseases.mapNotNull { id ->
                        data.diseases.firstOrNull { it.id == id }?.name
                    }.joinToString(", ")
                    Surface(
                        onClick = onOpenActivities,
                        shape = MaterialTheme.shapes.medium,
                        color = HotCrimson.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, HotCrimson.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.LocalHospital, contentDescription = "Illness", tint = HotCrimson)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Active Conditions", style = MaterialTheme.typography.titleSmall, color = HotCrimson)
                                Text(diseaseNames, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Text("TREAT", style = MaterialTheme.typography.labelMedium, color = HotCrimson)
                        }
                    }
                }
            }

            // Core 4 Stat Bars + Secondary 4 Chips
            item {
                ShitLifeCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatMeterRow("Health", state.health, MintEmerald, Icons.Default.Favorite)
                        StatMeterRow("Happiness", state.happiness, CyberAmber, Icons.Default.Mood)
                        StatMeterRow("Smarts", state.smarts, ElectricCyan, Icons.Default.Psychology)
                        StatMeterRow("Looks", state.looks, VividViolet, Icons.Default.AutoAwesome)

                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MiniStatChip("KARMA", "${state.karma}", AcidLime, Modifier.weight(1f))
                            MiniStatChip("FAME", "${state.fame}", CyberAmber, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MiniStatChip("STRESS", "${state.stress}", if (state.stress > 70) HotCrimson else ElectricCyan, Modifier.weight(1f))
                            MiniStatChip("ENERGY", "${state.energy}", MintEmerald, Modifier.weight(1f))
                        }
                    }
                }
            }

            // Life Chronicle Feed Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("LIFE CHRONICLE", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "GEN ${state.generation} • ${state.unlockedAchievements.size}/${data.achievements.size} TROPHIES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Reversed chronological log (newest first)
            items(state.lifeLog.asReversed()) { entry ->
                LifeLogCard(entry)
            }
        }

        // Animated +/- Stat Floats Overlay
        FloatingDeltasOverlay(
            deltas = floatingDeltas,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 14.dp, end = 20.dp)
        )

        // Iconic Pinned AGE UP Button at Bottom
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
                    )
                )
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Button(
                onClick = onAgeUp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("age_up_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
            ) {
                Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "AGE UP (+1 YEAR)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun LifeLogCard(entry: LifeLogEntry) {
    val badgeColor = when (entry.category) {
        "crime" -> HotCrimson
        "career" -> ElectricCyan
        "love" -> VividViolet
        "money" -> CyberAmber
        "health" -> MintEmerald
        "achievement" -> AcidLime
        "death" -> HotCrimson
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = "Y${entry.age}",
                    style = MaterialTheme.typography.labelMedium,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (entry.category == "achievement") {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = "Achievement",
                            tint = AcidLime,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    } else if (entry.category == "crime") {
                        Icon(
                            Icons.Default.Bolt,
                            contentDescription = "Crime",
                            tint = HotCrimson,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = entry.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
