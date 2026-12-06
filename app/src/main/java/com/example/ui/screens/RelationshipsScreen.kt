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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.model.GameState
import com.example.data.model.NpcPerson
import com.example.data.model.RelationshipInteractionDef
import com.example.data.model.ShitLifeData
import com.example.engine.LifeEngine
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.ShitLifeCard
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
    onMeetNew: (Boolean) -> Unit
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
        }

        if (living.isEmpty()) {
            item {
                EmptyPlaceholder(
                    icon = Icons.Default.PersonAdd,
                    title = "No Living Connections",
                    subtitle = "Go meet new friends or swipe for a partner above."
                )
            }
        }

        items(living, key = { it.id }) { npc ->
            val isExpanded = expandedNpcId == npc.id
            NpcCard(
                npc = npc,
                expanded = isExpanded,
                interactions = data.relationships.filter { def ->
                    state.age >= def.minAge && (
                        def.targetRoles.contains("all") ||
                            def.targetRoles.contains(npc.role) ||
                            (npc.role == "mother" || npc.role == "father") && def.targetRoles.contains("parent")
                        )
                },
                currencySymbol = country.symbol,
                onToggleExpand = { expandedNpcId = if (isExpanded) null else npc.id },
                onInteract = { def -> onInteract(npc.id, def) }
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
    interactions: List<RelationshipInteractionDef>,
    currencySymbol: String,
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
                Column(Modifier.weight(1f)) {
                    Text(npc.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${npc.role.replaceFirstChar { it.uppercase() }} • Age ${npc.age} • ${npc.gender}",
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
                        val priceTag = if (def.cost > 0) " (${LifeEngine.formatMoney(def.cost, currencySymbol)})" else ""
                        FilterChip(
                            selected = false,
                            onClick = { onInteract(def) },
                            label = { Text("${def.label}$priceTag") }
                        )
                    }
                }
            }
        }
    }
}
