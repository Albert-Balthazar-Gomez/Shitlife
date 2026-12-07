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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CountryDef
import com.example.data.model.GameState
import com.example.data.model.NpcPerson
import com.example.data.model.RelationshipInteractionDef
import com.example.data.model.ShitLifeData
import com.example.engine.LifeEngine
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.ShitLifeCard
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.HotCrimson
import com.example.ui.theme.MintEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VividViolet

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelationshipsScreen(
    data: ShitLifeData,
    state: GameState,
    onInteract: (String, RelationshipInteractionDef) -> Unit,
    onMeetNew: (Boolean) -> Unit,
    onMakeLove: (String) -> Unit,
    onOpenHookup: () -> Unit
) {
    var expandedNpcId by remember { mutableStateOf<String?>(null) }
    val country = data.countries.firstOrNull { it.id == state.countryId } ?: data.countries.first()
    val living = state.relationships.filter { it.isAlive }
    val deceased = state.relationships.filter { !it.isAlive }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onMeetNew(true) },
                        enabled = state.age >= 14 && !state.hasPartner && !state.inJail,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("meet_partner_button")
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null)
                        Text(" Date Someone")
                    }
                    OutlinedButton(
                        onClick = { onMeetNew(false) },
                        enabled = !state.inJail,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("make_friend_button")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null)
                        Text(" Make Friend")
                    }
                }
                if (state.age >= 18) {
                    Button(
                        onClick = onOpenHookup,
                        enabled = !state.inJail,
                        colors = ButtonDefaults.buttonColors(containerColor = VividViolet),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("relationships_hookup_button")
                    ) {
                        Icon(Icons.Default.Whatshot, contentDescription = null)
                        Text(" Find a Hookup (Protected / Impregnate)")
                    }
                }
            }
        }

        if (living.isEmpty()) {
            item {
                EmptyPlaceholder(
                    icon = Icons.Default.PersonAdd,
                    title = "No Living Connections",
                    subtitle = "Go meet new friends, swipe for a partner, or find a hookup above."
                )
            }
        }

        items(living, key = { it.id }) { npc ->
            val isExpanded = expandedNpcId == npc.id
            val isPregnantPartner = state.partnerPregnant && state.pregnantPartnerId == npc.id
            NpcCard(
                npc = npc,
                expanded = isExpanded,
                isPregnantPartner = isPregnantPartner,
                interactions = data.relationships.filter { def ->
                    state.age >= def.minAge && (
                        def.targetRoles.contains("all") ||
                            def.targetRoles.contains(npc.role) ||
                            (npc.role == "mother" || npc.role == "father") && def.targetRoles.contains("parent")
                        )
                },
                country = country,
                onToggleExpand = { expandedNpcId = if (isExpanded) null else npc.id },
                onInteract = { def ->
                    if (def.type == "make_love") {
                        onMakeLove(npc.id)
                    } else {
                        onInteract(npc.id, def)
                    }
                }
            )
        }

        if (deceased.isNotEmpty()) {
            item {
                Spacer(Modifier.height(8.dp))
                Text("IN MEMORIAM", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(deceased, key = { "dead_${it.id}" }) { npc ->
                ShitLifeCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${npc.name} (${npc.role.replaceFirstChar { it.uppercase() }})", style = MaterialTheme.typography.bodyMedium)
                        Text("Died Age ${npc.age}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NpcCard(
    npc: NpcPerson,
    expanded: Boolean,
    isPregnantPartner: Boolean,
    interactions: List<RelationshipInteractionDef>,
    country: CountryDef,
    onToggleExpand: () -> Unit,
    onInteract: (RelationshipInteractionDef) -> Unit
) {
    val bondColor = when {
        npc.relationship >= 70 -> MintEmerald
        npc.relationship >= 35 -> VividViolet
        else -> HotCrimson
    }
    ShitLifeCard(borderColor = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(npc.name, style = MaterialTheme.typography.titleMedium)
                        if (npc.isRoyal) {
                            Surface(shape = RoundedCornerShape(6.dp), color = CyberAmber.copy(alpha = 0.18f)) {
                                Text(
                                    "ROYAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberAmber,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (isPregnantPartner) {
                            Surface(shape = RoundedCornerShape(6.dp), color = VividViolet.copy(alpha = 0.2f)) {
                                Text(
                                    "PREGNANT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VividViolet,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        "${npc.role.replaceFirstChar { it.uppercase() }} • Age ${npc.age} • ${npc.gender} • Looks ${npc.looks}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.testTag("npc_interact_${npc.id}")
                ) {
                    Text(if (expanded) "Close" else "Interact")
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(
                    progress = { npc.relationship / 100f },
                    color = bondColor,
                    modifier = Modifier.weight(1f)
                )
                Text("${npc.relationship}%", style = MaterialTheme.typography.labelMedium, color = bondColor, fontFamily = MonoFontFamily)
            }

            if (expanded) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    interactions.forEach { def ->
                        val localCost = LifeEngine.localPrice(def.cost, country)
                        val priceTag = if (localCost > 0) " (${LifeEngine.formatMoney(localCost, country)})" else ""
                        FilterChip(
                            selected = def.type == "make_love",
                            onClick = { onInteract(def) },
                            label = { Text("${def.label}$priceTag") },
                            modifier = Modifier.testTag("npc_${npc.id}_${def.type}")
                        )
                    }
                }
            }
        }
    }
}
