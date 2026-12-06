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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Nightlife
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AfterDarkActionDef
import com.example.data.model.CountryDef
import com.example.data.model.GameState
import com.example.data.model.ShitLifeData
import com.example.engine.LifeEngine
import com.example.ui.components.ShitLifeCard
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.HotCrimson
import com.example.ui.theme.MintEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VividViolet

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.afterDarkTabContent(
    data: ShitLifeData,
    state: GameState,
    country: CountryDef,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    onToggleProtection: () -> Unit,
    onToggleSpicyAccount: () -> Unit,
    onPostSpicyContent: () -> Unit,
    onPerformAfterDark: (AfterDarkActionDef, Boolean) -> Unit
) {
    if (state.age < 18) {
        item {
            ShitLifeCard(borderColor = VividViolet) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = "Age Restricted", tint = VividViolet)
                    Text("AFTER DARK (18+ ONLY)", style = MaterialTheme.typography.titleMedium, color = VividViolet)
                    Text(
                        "Your character is currently ${state.age}. Age up to 18 to unlock After Dark romance, VIP nightlife, scandals, and the Spicy Creator Studio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    // 1. Spicy Creator Studio Card
    item {
        val estAnnual = (state.spicySubscribers * 6.5).coerceAtMost(2_500_000.0)
        ShitLifeCard(borderColor = VividViolet) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Whatshot, contentDescription = "Spicy Studio", tint = VividViolet)
                        Column {
                            Text("SPICY CREATOR STUDIO (18+)", style = MaterialTheme.typography.titleSmall, color = VividViolet)
                            Text(
                                if (state.spicyAccountActive) "${"%,d".format(state.spicySubscribers)} Subs • ~${LifeEngine.formatMoney(estAnnual, country.symbol)}/yr"
                                else "Launch a glamour subscription page for tips & yearly income",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFamily = if (state.spicyAccountActive) MonoFontFamily else null
                            )
                        }
                    }
                    Switch(
                        checked = state.spicyAccountActive,
                        onCheckedChange = { onToggleSpicyAccount() },
                        modifier = Modifier.testTag("switch_spicy_studio")
                    )
                }
                if (state.spicyAccountActive) {
                    Button(
                        onClick = onPostSpicyContent,
                        enabled = !state.inJail,
                        colors = ButtonDefaults.buttonColors(containerColor = VividViolet),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_post_spicy_set")
                    ) {
                        Text("Post Spicy Glamour Set (+Subs & Instant Tips)")
                    }
                }
            }
        }
    }

    // 2. Protection & Chaos Stats Card
    item {
        ShitLifeCard(borderColor = HotCrimson.copy(alpha = 0.55f)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Nightlife, contentDescription = "After Dark", tint = HotCrimson)
                            Text("PLAY SAFE (USE PROTECTION)", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            if (state.useProtectionDefault) "ON — Sharply reduces STD & surprise baby risk."
                            else "OFF — Maximum chaos, STD & surprise baby risk!",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.useProtectionDefault) MintEmerald else HotCrimson
                        )
                    }
                    Switch(
                        checked = state.useProtectionDefault,
                        onCheckedChange = { onToggleProtection() },
                        modifier = Modifier.testTag("switch_use_protection")
                    )
                }
                Text(
                    "Hookups & Wild Nights: ${state.hookupCount} • Secret Affairs: ${state.affairsCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyberAmber,
                    fontFamily = MonoFontFamily
                )
            }
        }
    }

    // 3. Category Filter Chips
    val categories = listOf("All") + data.afterDarkActions.map { it.category }.distinct()
    item {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(cat) },
                    modifier = Modifier.testTag("after_dark_cat_$cat")
                )
            }
        }
    }

    // 4. After Dark Actions List
    val filtered = data.afterDarkActions.filter {
        selectedCategory == "All" || it.category == selectedCategory
    }
    items(filtered) { action ->
        val allowed = !state.inJail && state.age >= action.minAge && state.money >= action.cost
        ShitLifeCard(borderColor = VividViolet.copy(alpha = 0.45f)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(action.name, style = MaterialTheme.typography.titleSmall)
                        val moneyText = when {
                            action.payout > 0 && action.cost > 0 -> "Cost ${LifeEngine.formatMoney(action.cost, country.symbol)} • Pays ${LifeEngine.formatMoney(action.payout, country.symbol)}"
                            action.payout > 0 -> "Pays ${LifeEngine.formatMoney(action.payout, country.symbol)}"
                            action.cost > 0 -> "Cost ${LifeEngine.formatMoney(action.cost, country.symbol)}"
                            else -> "Free"
                        }
                        Text(
                            "${action.category} • ${action.minAge}+ • $moneyText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { onPerformAfterDark(action, state.useProtectionDefault) },
                        enabled = allowed,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (action.payout > 0) AcidLime else VividViolet,
                            contentColor = if (action.payout > 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier.testTag("after_dark_${action.id}")
                    ) {
                        Text("Do It")
                    }
                }
                // Risk tags
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (action.stdRisk > 0) RiskTag("STD Risk", HotCrimson)
                    if (action.pregnancyRisk > 0) RiskTag("Baby Risk", CyberAmber)
                    if (action.cheatingRisk >= 0.35 && state.hasPartner) RiskTag("Cheating Drama", HotCrimson)
                    if (action.scandalRisk >= 0.25) RiskTag("Scandal", VividViolet)
                }
            }
        }
    }

    item { Spacer(Modifier.height(16.dp)) }
}

@androidx.compose.runtime.Composable
private fun RiskTag(label: String, color: androidx.compose.ui.graphics.Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
