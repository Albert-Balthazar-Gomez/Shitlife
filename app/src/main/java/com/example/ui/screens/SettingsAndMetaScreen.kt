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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.HallOfFameEntity
import com.example.data.model.GameState
import com.example.data.model.ShitLifeData
import com.example.engine.LifeEngine
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.ShitLifeCard
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HotCrimson
import com.example.ui.theme.MintEmerald
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsAndMetaScreen(
    data: ShitLifeData,
    state: GameState,
    settings: AppSettings,
    leaderboard: List<HallOfFameEntity>,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleMatureMode: (Boolean) -> Unit,
    onUpdateIdentity: (String?, String?) -> Unit,
    onStartNewLife: () -> Unit,
    onClearLeaderboard: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // App Preferences
        item {
            ShitLifeCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("PREFERENCES", style = MaterialTheme.typography.titleMedium, color = AcidLime)
                    ToggleRow("Irreverent Dark Mode", settings.darkMode, onToggleDarkMode, "toggle_dark_mode")
                    ToggleRow("Haptic Feedback", settings.hapticsEnabled, onToggleHaptics, "toggle_haptics")
                    ToggleRow("Sound Effects", settings.soundEnabled, onToggleSound, "toggle_sound")
                    ToggleRow("After Dark (18+) Mode", settings.matureMode, onToggleMatureMode, "toggle_mature_mode")
                    Text(
                        "Character Seed: ${state.seed} • Step ${state.rngStep} • JSON v${data.meta.version}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = MonoFontFamily
                    )
                }
            }
        }

        // Identity & Beliefs
        item {
            ShitLifeCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("BELIEFS & IDENTITY", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Text("Religion: ${state.religion}", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        data.meta.religions.forEach { r ->
                            FilterChip(
                                selected = state.religion == r,
                                onClick = { onUpdateIdentity(r, null) },
                                label = { Text(r) }
                            )
                        }
                    }
                    Text("Politics: ${state.politics}", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        data.meta.politicalAffiliations.forEach { p ->
                            FilterChip(
                                selected = state.politics == p,
                                onClick = { onUpdateIdentity(null, p) },
                                label = { Text(p) }
                            )
                        }
                    }
                    Text(
                        "Organ Donor: ${if (state.organDonor) "Registered ✓" else "Not Registered"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.organDonor) MintEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Bucket List
        item {
            ShitLifeCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "BUCKET LIST (${state.completedBucketList.size}/${data.meta.bucketList.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = CyberAmber
                    )
                    data.meta.bucketList.forEach { goal ->
                        val done = state.completedBucketList.contains(goal.id)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (done) MintEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = goal.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Achievements
        item {
            ShitLifeCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "ACHIEVEMENTS (${state.unlockedAchievements.size}/${data.achievements.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = AcidLime
                    )
                    data.achievements.forEach { ach ->
                        val unlocked = state.unlockedAchievements.contains(ach.id)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    ach.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (unlocked) AcidLime else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    ach.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                if (unlocked) "UNLOCKED" else "LOCKED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (unlocked) MintEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Local Hall of Fame Leaderboard
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("LOCAL HALL OF FAME", style = MaterialTheme.typography.titleMedium, color = CyberAmber)
                if (leaderboard.isNotEmpty()) {
                    OutlinedButton(onClick = onClearLeaderboard) { Text("Clear") }
                }
            }
        }

        if (leaderboard.isEmpty()) {
            item {
                EmptyPlaceholder(
                    icon = Icons.Default.EmojiEvents,
                    title = "No Completed Lives Yet",
                    subtitle = "Finish a ShitLife to immortalize your net worth and epitaph on the local leaderboard."
                )
            }
        } else {
            items(leaderboard) { entry ->
                ShitLifeCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${entry.characterName} (Age ${entry.age})", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${entry.deathCause} • Gen ${entry.generation} • ${entry.countryName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            LifeEngine.formatMoney(entry.netWorth),
                            style = MaterialTheme.typography.titleSmall,
                            color = CyberAmber,
                            fontFamily = MonoFontFamily
                        )
                    }
                }
            }
        }

        // Reset Life
        item {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onStartNewLife,
                colors = ButtonDefaults.buttonColors(containerColor = HotCrimson),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("settings_new_life_button")
            ) {
                Text("SURRENDER & START NEW LIFE", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
