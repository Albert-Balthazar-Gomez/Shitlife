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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.GameState
import com.example.data.model.HookupCandidate
import com.example.data.model.NpcPerson
import com.example.data.model.ShitLifeData
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HotCrimson
import com.example.ui.theme.MintEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VividViolet
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GodModeDialog(
    data: ShitLifeData,
    state: GameState,
    onDismiss: () -> Unit,
    onApplySelf: (Int, Int, Int, Int, Int, Int, String) -> Unit,
    onApplyNpc: (String, Int, Int, Int) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var health by remember(state) { mutableFloatStateOf(state.health.toFloat()) }
    var happiness by remember(state) { mutableFloatStateOf(state.happiness.toFloat()) }
    var smarts by remember(state) { mutableFloatStateOf(state.smarts.toFloat()) }
    var looks by remember(state) { mutableFloatStateOf(state.looks.toFloat()) }
    var karma by remember(state) { mutableFloatStateOf(state.karma.toFloat()) }
    var fame by remember(state) { mutableFloatStateOf(state.fame.toFloat()) }
    var talent by remember(state) { mutableStateOf(state.specialTalent) }

    val livingNpcs = state.relationships.filter { it.isAlive }
    var selectedNpcId by remember(livingNpcs) { mutableStateOf(livingNpcs.firstOrNull()?.id) }
    val selectedNpc = livingNpcs.firstOrNull { it.id == selectedNpcId }
    var npcRel by remember(selectedNpc?.id) { mutableFloatStateOf((selectedNpc?.relationship ?: 60).toFloat()) }
    var npcLooks by remember(selectedNpc?.id) { mutableFloatStateOf((selectedNpc?.looks ?: 60).toFloat()) }
    var npcWealth by remember(selectedNpc?.id) { mutableFloatStateOf((selectedNpc?.wealth ?: 50).toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.AutoFixHigh, contentDescription = "God Mode", tint = AcidLime) },
        title = { Text("GOD MODE (FREE)", color = AcidLime) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Edit Me") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Edit NPCs") })
                }

                if (tab == 0) {
                    GodSlider("Health", health, { health = it }, MintEmerald)
                    GodSlider("Happiness", happiness, { happiness = it }, CyberAmber)
                    GodSlider("Smarts", smarts, { smarts = it }, ElectricCyan)
                    GodSlider("Looks", looks, { looks = it }, VividViolet)
                    GodSlider("Karma", karma, { karma = it }, AcidLime)
                    GodSlider("Fame", fame, { fame = it }, CyberAmber)
                    Text("Special Talent", style = MaterialTheme.typography.labelMedium, color = AcidLime)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        data.meta.specialTalents.forEach { t ->
                            FilterChip(
                                selected = talent == t,
                                onClick = { talent = t },
                                label = { Text(t) }
                            )
                        }
                    }
                } else {
                    if (livingNpcs.isEmpty()) {
                        Text("No living NPCs to edit yet.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            livingNpcs.forEach { npc ->
                                FilterChip(
                                    selected = selectedNpcId == npc.id,
                                    onClick = { selectedNpcId = npc.id },
                                    label = { Text(npc.name.substringBefore(" ")) }
                                )
                            }
                        }
                        if (selectedNpc != null) {
                            Text(
                                "${selectedNpc.name} (${selectedNpc.role.replaceFirstChar { it.uppercase() }})",
                                style = MaterialTheme.typography.titleSmall,
                                color = ElectricCyan
                            )
                            GodSlider("Relationship", npcRel, { npcRel = it }, MintEmerald)
                            GodSlider("Looks", npcLooks, { npcLooks = it }, VividViolet)
                            GodSlider("Wealth", npcWealth, { npcWealth = it }, CyberAmber)
                            Button(
                                onClick = {
                                    onApplyNpc(
                                        selectedNpc.id,
                                        npcRel.roundToInt(),
                                        npcLooks.roundToInt(),
                                        npcWealth.roundToInt()
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("god_apply_npc_button")
                            ) {
                                Text("Save ${selectedNpc.name.substringBefore(" ")}")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (tab == 0) {
                Button(
                    onClick = {
                        onApplySelf(
                            health.roundToInt(),
                            happiness.roundToInt(),
                            smarts.roundToInt(),
                            looks.roundToInt(),
                            karma.roundToInt(),
                            fame.roundToInt(),
                            talent
                        )
                    },
                    modifier = Modifier.testTag("god_apply_self_button")
                ) {
                    Text("Apply Changes")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun GodSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    color: androidx.compose.ui.graphics.Color
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text("${value.roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = color, fontFamily = MonoFontFamily)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = 0f..100f)
    }
}

@Composable
fun MakeLoveDialog(
    npc: NpcPerson,
    state: GameState,
    onDismiss: () -> Unit,
    onConfirm: (Boolean) -> Unit
) {
    val fertilityNote = when {
        state.isSterilized -> "You are currently sterilized (0% pregnancy chance)."
        state.onBirthControl -> "Birth Control is ON (very low pregnancy chance)."
        state.statuses.contains("pregnant") || state.partnerPregnant -> "A baby is already on the way!"
        state.gender == "Female" -> "Unprotected carries a high chance to conceive a baby with ${npc.name}."
        else -> "Unprotected carries a high chance to impregnate ${npc.name}."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Favorite, contentDescription = "Make Love", tint = VividViolet) },
        title = { Text("Make Love with ${npc.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${npc.role.replaceFirstChar { it.uppercase() }} • Age ${npc.age} • Looks ${npc.looks}% • Bond ${npc.relationship}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = VividViolet.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = fertilityNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Button(
                    onClick = { onConfirm(true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("make_love_protected_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = MintEmerald, contentColor = MaterialTheme.colorScheme.onPrimary)
                ) {
                    Text("Make Love (Use Protection)")
                }
                Button(
                    onClick = { onConfirm(false) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("make_love_unprotected_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = HotCrimson)
                ) {
                    Text(
                        if (state.gender == "Female") "Unprotected (Try to Conceive)"
                        else "Unprotected (Chance to Impregnate)"
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Nevermind") }
        }
    )
}

@Composable
fun HookupMatchDialog(
    candidate: HookupCandidate,
    state: GameState,
    onDismiss: () -> Unit,
    onNextMatch: () -> Unit,
    onConfirm: (Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Whatshot, contentDescription = "Hookup Match", tint = VividViolet) },
        title = { Text("Hookup Match") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(candidate.name, style = MaterialTheme.typography.titleLarge, color = AcidLime)
                if (candidate.isRoyal) {
                    Surface(shape = RoundedCornerShape(6.dp), color = CyberAmber.copy(alpha = 0.2f)) {
                        Text(
                            "ROYALTY",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    "Age ${candidate.age} • ${candidate.gender}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Looks: ${candidate.looks}% • Craziness: ${candidate.craziness}% • Wealth: ${candidate.wealth}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                    fontFamily = MonoFontFamily
                )
                Spacer(Modifier.height(2.dp))
                Button(
                    onClick = { onConfirm(true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hookup_protected_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = MintEmerald, contentColor = MaterialTheme.colorScheme.onPrimary)
                ) {
                    Text("Hook Up (Use Protection)")
                }
                Button(
                    onClick = { onConfirm(false) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hookup_unprotected_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = HotCrimson)
                ) {
                    Text(
                        if (state.gender == "Female") "Hook Up Unprotected (Baby/STD Risk)"
                        else "Hook Up Unprotected (Impregnate/STD Risk)"
                    )
                }
                OutlinedButton(
                    onClick = onNextMatch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hookup_next_match_btn")
                ) {
                    Text("Swipe Next Match")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Walk Away") }
        }
    )
}
