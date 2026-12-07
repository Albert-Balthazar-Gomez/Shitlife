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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BusinessDef
import com.example.data.model.CountryDef
import com.example.data.model.FameActionDef
import com.example.data.model.GameState
import com.example.data.model.PoliticalOfficeDef
import com.example.data.model.ShitLifeData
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

/**
 * Free BitLife Premium Empire Tab:
 * Royalty Palace, Politics & Elections, Business / CEO Expansion, and Fame Studio.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpecialEmpireTab(
    data: ShitLifeData,
    state: GameState,
    country: CountryDef,
    onRoyalAction: (String) -> Unit,
    onRunForOffice: (PoliticalOfficeDef) -> Unit,
    onPoliticalAction: (String) -> Unit,
    onStartBusiness: (BusinessDef) -> Unit,
    onManageBusiness: (String) -> Unit,
    onPerformFameAction: (FameActionDef) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. ROYALTY PALACE
        item {
            ShitLifeCard(borderColor = CyberAmber) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.WorkspacePremium, contentDescription = "Royalty", tint = CyberAmber)
                        Text("ROYALTY & CROWN (FREE)", style = MaterialTheme.typography.titleMedium, color = CyberAmber)
                    }
                    if (state.isRoyal) {
                        val title = country.royalTitles.getOrElse(state.royalRank) { "Royal" }
                        val estStipend = (26000.0 + state.royalRank * 30000.0) * country.salaryScale * (state.royalRespect / 80.0).coerceIn(0.4, 1.3)
                        Text(
                            "$title of ${country.name} • Stipend ~${LifeEngine.formatMoney(estStipend, country)}/yr",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = MonoFontFamily
                        )
                        Text("Public Respect: ${state.royalRespect}%", style = MaterialTheme.typography.labelMedium)
                        LinearProgressIndicator(
                            progress = { state.royalRespect / 100f },
                            color = CyberAmber,
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { onRoyalAction("decree") },
                                modifier = Modifier.testTag("royal_decree_btn")
                            ) { Text("Pass Decree") }
                            OutlinedButton(onClick = { onRoyalAction("charity") }) { Text("Royal Charity") }
                            OutlinedButton(onClick = { onRoyalAction("exert_power") }) { Text("Exert Power") }
                            OutlinedButton(onClick = { onRoyalAction("abdicate") }) { Text("Abdicate", color = HotCrimson) }
                        }
                    } else {
                        Text(
                            if (country.monarchy) "${country.name} is a monarchy! Date & marry a Royal in People, or toggle 'Born Into Royalty' when creating a new life."
                            else "${country.name} is a republic. Emigrate to UK, Japan, UAE, Sweden, or Spain to marry into royalty, or start a royal life in Creation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 2. POLITICS & ELECTIONS
        item {
            val activeOffice = state.politicalOfficeId?.let { id -> data.politicalOffices.firstOrNull { it.id == id } }
            ShitLifeCard(borderColor = ElectricCyan) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AccountBalance, contentDescription = "Politics", tint = ElectricCyan)
                        Text("POLITICS & ELECTIONS (FREE)", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    }
                    if (activeOffice != null) {
                        val officeSalary = activeOffice.salaryUsd * country.salaryScale
                        Text(
                            "${activeOffice.name} • ${state.politicalYearsLeft} yr left • ${LifeEngine.formatMoney(officeSalary, country)}/yr",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = MonoFontFamily
                        )
                        Text("Voter Approval: ${state.politicalApproval}%", style = MaterialTheme.typography.labelMedium)
                        LinearProgressIndicator(
                            progress = { state.politicalApproval / 100f },
                            color = ElectricCyan,
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(onClick = { onPoliticalAction("rally") }, modifier = Modifier.testTag("politics_rally_btn")) { Text("Hold Rally") }
                            OutlinedButton(onClick = { onPoliticalAction("policy") }) { Text("Pass Bill") }
                            OutlinedButton(onClick = { onPoliticalAction("bribe") }) { Text("Lobby Kickback") }
                            OutlinedButton(onClick = { onPoliticalAction("resign") }) { Text("Resign", color = HotCrimson) }
                        }
                    } else {
                        data.politicalOffices.forEach { office ->
                            val cost = LifeEngine.localPrice(office.campaignCost, country)
                            val salary = office.salaryUsd * country.salaryScale
                            val eligible = !state.inJail && !state.criminalRecord && state.age >= office.minAge && state.educationLevel >= office.minEducation && state.money >= cost
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(office.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Age ${office.minAge}+ • Campaign ${LifeEngine.formatMoney(cost, country)} • Pays ${LifeEngine.formatMoney(salary, country)}/yr",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onRunForOffice(office) },
                                    enabled = eligible,
                                    modifier = Modifier.testTag("run_office_${office.id}")
                                ) { Text("Run") }
                            }
                        }
                    }
                }
            }
        }

        // 3. BUSINESS / CEO EXPANSION
        item {
            val biz = state.ownedBusiness
            ShitLifeCard(borderColor = AcidLime) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.BusinessCenter, contentDescription = "Business CEO", tint = AcidLime)
                        Text("BUSINESS & CEO EMPIRE (FREE)", style = MaterialTheme.typography.titleMedium, color = AcidLime)
                    }
                    if (biz != null) {
                        Text(biz.name, style = MaterialTheme.typography.titleLarge, color = AcidLime)
                        Text(
                            "${biz.sector} • Year ${biz.yearsRunning} • Staff: ${biz.staff} • Marketing Lv.${biz.marketingLevel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Valuation: ${LifeEngine.formatMoney(biz.valuation, country)} • Margin: ${(biz.priceMargin * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MintEmerald,
                            fontFamily = MonoFontFamily
                        )
                        if (biz.yearsRunning > 0) {
                            Text(
                                "Last Year Net Profit: ${LifeEngine.formatMoney(biz.lastProfit, country)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (biz.lastProfit >= 0) MintEmerald else HotCrimson,
                                fontFamily = MonoFontFamily
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(onClick = { onManageBusiness("hire_staff") }, modifier = Modifier.testTag("biz_hire_btn")) { Text("+3 Staff") }
                            OutlinedButton(onClick = { onManageBusiness("boost_marketing") }) { Text("+Marketing") }
                            OutlinedButton(onClick = { onManageBusiness("raise_margin") }) { Text("+Margin") }
                            OutlinedButton(onClick = { onManageBusiness("lower_margin") }) { Text("-Margin") }
                            Button(
                                onClick = { onManageBusiness("sell_company") },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberAmber, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier.testTag("biz_sell_btn")
                            ) { Text("Sell Company") }
                        }
                    } else {
                        Text(
                            "Launch a startup in ${country.name}. Profits, operating costs, and exits scale to local salaries & cost of living.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        data.businesses.forEach { def ->
                            val startup = LifeEngine.localPrice(def.startupCost, country)
                            val canStart = !state.inJail && state.age >= 18 && state.money >= startup
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${def.name} (${def.sector})", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Startup: ${LifeEngine.formatMoney(startup, country)} • Risk: ${(def.volatility * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onStartBusiness(def) },
                                    enabled = canStart,
                                    modifier = Modifier.testTag("start_biz_${def.id}")
                                ) { Text("Start") }
                            }
                        }
                    }
                }
            }
        }

        // 4. FAME STUDIO
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Star, contentDescription = "Fame Studio", tint = VividViolet)
                Text("FAME STUDIO (YOUR FAME: ${state.fame}%)", style = MaterialTheme.typography.titleMedium, color = VividViolet)
            }
        }
        items(data.fameActions) { action ->
            val unlocked = !state.inJail && state.fame >= action.minFame
            val estPay = action.payout * country.salaryScale * (1.0 - country.taxRate)
            val hasBonus = action.talentBonus.isNotBlank() && state.specialTalent == action.talentBonus
            ShitLifeCard(borderColor = VividViolet.copy(alpha = if (unlocked) 0.55f else 0.2f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(action.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Needs ${action.minFame}% Fame • Net ~${LifeEngine.formatMoney(estPay, country)} • +${action.fameGain} Fame${if (hasBonus) " • +35% Talent!" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasBonus) AcidLime else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { onPerformFameAction(action) },
                        enabled = unlocked,
                        colors = ButtonDefaults.buttonColors(containerColor = VividViolet),
                        modifier = Modifier.testTag("fame_${action.id}")
                    ) { Text("Book") }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
