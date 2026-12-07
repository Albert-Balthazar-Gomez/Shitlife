package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CharacterDraft
import com.example.data.model.ShitLifeData
import com.example.engine.LifeEngine
import com.example.ui.components.ShitLifeCard
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CyberAmber
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterCreationScreen(
    data: ShitLifeData,
    draft: CharacterDraft,
    onUpdateDraft: ((CharacterDraft) -> CharacterDraft) -> Unit,
    onRandomize: (Long?) -> Unit,
    onStartLife: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_shitlife_hero_1796558070451),
                    contentDescription = "ShitLife neon skyline hero art",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.92f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "SHITLIFE",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = data.meta.tagline.ifBlank { "Every bad decision, simulated." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Name & Seed
            ShitLifeCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Identity & Seed", style = MaterialTheme.typography.titleLarge)
                        OutlinedButton(
                            onClick = { onRandomize(null) },
                            modifier = Modifier.testTag("randomize_character_button")
                        ) {
                            Icon(Icons.Default.Casino, contentDescription = "Randomize")
                            Spacer(Modifier.width(6.dp))
                            Text("Roll New")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = draft.firstName,
                            onValueChange = { v -> onUpdateDraft { it.copy(firstName = v) } },
                            label = { Text("First Name") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("first_name_input")
                        )
                        OutlinedTextField(
                            value = draft.lastName,
                            onValueChange = { v -> onUpdateDraft { it.copy(lastName = v) } },
                            label = { Text("Last Name") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("last_name_input")
                        )
                    }

                    OutlinedTextField(
                        value = draft.seed.toString(),
                        onValueChange = { txt ->
                            val parsed = txt.filter { it.isDigit() }.toLongOrNull()
                            if (parsed != null) onUpdateDraft { it.copy(seed = parsed) }
                        },
                        label = { Text("RNG Seed (Reproducible Runs)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seed_input")
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Gender, Orientation, Race
            ShitLifeCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Gender & Orientation", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.meta.genders.forEach { g ->
                            FilterChip(
                                selected = draft.gender == g,
                                onClick = { onUpdateDraft { it.copy(gender = g) } },
                                label = { Text(g) }
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.meta.orientations.forEach { o ->
                            FilterChip(
                                selected = draft.orientation == o,
                                onClick = { onUpdateDraft { it.copy(orientation = o) } },
                                label = { Text(o) }
                            )
                        }
                    }
                    Text("Heritage", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.meta.races.forEach { r ->
                            FilterChip(
                                selected = draft.race == r,
                                onClick = { onUpdateDraft { it.copy(race = r) } },
                                label = { Text(r) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Country, Economy Preview, Royalty & Starting Wealth
            val selectedCountry = data.countries.firstOrNull { it.id == draft.countryId } ?: data.countries.first()
            ShitLifeCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Birth Country (${data.countries.size} Nations)", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.countries.forEach { c ->
                            FilterChip(
                                selected = draft.countryId == c.id,
                                onClick = {
                                    onUpdateDraft {
                                        it.copy(
                                            countryId = c.id,
                                            startAsRoyal = if (c.monarchy) it.startAsRoyal else false
                                        )
                                    }
                                },
                                label = { Text("${c.name} (${c.symbol})") }
                            )
                        }
                    }
                    Text(
                        text = "${selectedCountry.name} • ${selectedCountry.currency} (${selectedCountry.symbol}) • Tax ${(selectedCountry.taxRate * 100).roundToInt()}% • Living ~${LifeEngine.formatMoney(selectedCountry.monthlyLivingCostUsd, selectedCountry)}/mo",
                        style = MaterialTheme.typography.bodySmall,
                        color = CyberAmber
                    )
                    if (selectedCountry.monarchy) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Born Into Royalty (FREE)", style = MaterialTheme.typography.titleSmall, color = CyberAmber)
                                Text(
                                    "Start as ${selectedCountry.royalTitles.getOrElse((selectedCountry.royalTitles.size - 2).coerceAtLeast(0)) { "Royal" }} of ${selectedCountry.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = draft.startAsRoyal,
                                onCheckedChange = { checked -> onUpdateDraft { it.copy(startAsRoyal = checked) } },
                                modifier = Modifier.testTag("switch_born_royal")
                            )
                        }
                    }
                    Text("Special Talent (FREE God Mode)", style = MaterialTheme.typography.titleMedium, color = AcidLime)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.meta.specialTalents.forEach { talent ->
                            FilterChip(
                                selected = draft.specialTalent == talent,
                                onClick = { onUpdateDraft { it.copy(specialTalent = talent) } },
                                label = { Text(talent) }
                            )
                        }
                    }
                    Text("Family Wealth Tier", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.meta.wealthTiers.forEach { w ->
                            FilterChip(
                                selected = draft.wealthTierId == w.id,
                                onClick = { onUpdateDraft { it.copy(wealthTierId = w.id) } },
                                label = { Text(w.name) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Traits (select up to 2)
            ShitLifeCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Starting Traits (${draft.traitIds.size}/2)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.traits.take(18).forEach { t ->
                            val selected = draft.traitIds.contains(t.id)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onUpdateDraft { current ->
                                        val next = current.traitIds.toMutableList()
                                        if (selected) next.remove(t.id)
                                        else {
                                            if (next.size >= 2) next.removeAt(0)
                                            next.add(t.id)
                                        }
                                        current.copy(traitIds = next)
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                label = { Text(t.name) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }

        // Pinned BE BORN CTA
        Button(
            onClick = onStartLife,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .height(56.dp)
                .testTag("create_character_cta"),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("BE BORN", style = MaterialTheme.typography.titleLarge)
        }
    }
}
