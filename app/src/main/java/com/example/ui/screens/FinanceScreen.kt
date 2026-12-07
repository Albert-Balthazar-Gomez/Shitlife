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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CountryDef
import com.example.data.model.GameState
import com.example.data.model.MarketAssetDef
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FinanceScreen(
    data: ShitLifeData,
    state: GameState,
    onTransferSavings: (Double, Boolean) -> Unit,
    onTradeMarket: (String, Boolean, Double, Boolean) -> Unit,
    onTakeLoan: (Double) -> Unit,
    onRepayDebt: (Double) -> Unit,
    onBankruptcy: () -> Unit,
    onToggleInsurance: () -> Unit,
    onSetWill: (String?) -> Unit
) {
    val country = data.countries.firstOrNull { it.id == state.countryId } ?: data.countries.first()
    val totalDebt = state.loanBalance + state.creditCardDebt + state.studentLoan
    val saveChunk = LifeEngine.localPrice(1000.0, country)
    val loanChunk = LifeEngine.localPrice(10000.0, country)
    val repayChunk = LifeEngine.localPrice(2500.0, country)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Overview Card
        item {
            ShitLifeCard(borderColor = CyberAmber) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("FINANCIAL OVERVIEW (${country.currency})", style = MaterialTheme.typography.titleMedium, color = CyberAmber)
                    FinanceLine("Cash on Hand", LifeEngine.formatMoney(state.money, country), MintEmerald)
                    FinanceLine("High-Yield Savings (4.2%)", LifeEngine.formatMoney(state.bankSavings, country), ElectricCyan)
                    FinanceLine("Total Debt", LifeEngine.formatMoney(totalDebt, country), if (totalDebt > 0) HotCrimson else MintEmerald)
                    FinanceLine("Credit Score", "${state.creditScore} / 850", if (state.creditScore >= 700) AcidLime else CyberAmber)
                    FinanceLine("Net Worth", LifeEngine.formatMoney(state.calculateNetWorth(), country), CyberAmber)
                }
            }
        }

        // Nation Economy & Last Year Cashflow Breakdown
        item {
            val fxText = if (country.fxRate >= 10.0) "%.0f".format(country.fxRate) else "%.2f".format(country.fxRate)
            val netCashflow = state.lastYearIncomeUsd + state.lastYearRentalIncomeUsd -
                state.lastYearTaxesUsd - state.lastYearLivingCostUsd - state.lastYearChildCostUsd
            ShitLifeCard(borderColor = ElectricCyan) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        "NATION ECONOMY: ${country.name.uppercase()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan,
                        modifier = Modifier.testTag("nation_economy_header")
                    )
                    FinanceLine("Currency & Rate", "${country.currency} (1 USD = $fxText ${country.symbol})", MaterialTheme.colorScheme.onSurface)
                    FinanceLine(
                        "Tax & Cost of Living",
                        "${(country.taxRate * 100).roundToInt()}% tax • ${(country.costOfLiving * 100).roundToInt()}% US CoL",
                        CyberAmber
                    )
                    FinanceLine(
                        "Baseline Living Cost",
                        "${LifeEngine.formatMoney(country.monthlyLivingCostUsd, country)}/mo",
                        MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.age >= 18) {
                        FinanceLine("Last Yr Gross Income", LifeEngine.formatMoney(state.lastYearIncomeUsd, country), MintEmerald)
                        if (state.lastYearRentalIncomeUsd > 0) {
                            FinanceLine("Last Yr Tenant Rent", "+${LifeEngine.formatMoney(state.lastYearRentalIncomeUsd, country)}", AcidLime)
                        }
                        if (state.lastYearTaxesUsd > 0) {
                            FinanceLine("Last Yr Taxes Paid", "-${LifeEngine.formatMoney(state.lastYearTaxesUsd, country)}", HotCrimson)
                        }
                        FinanceLine("Last Yr Living Costs", "-${LifeEngine.formatMoney(state.lastYearLivingCostUsd, country)}", HotCrimson)
                        if (state.lastYearChildCostUsd > 0) {
                            FinanceLine("Last Yr Child Costs", "-${LifeEngine.formatMoney(state.lastYearChildCostUsd, country)}", HotCrimson)
                        }
                        FinanceLine(
                            "Last Yr Net Cashflow",
                            "${if (netCashflow >= 0) "+" else ""}${LifeEngine.formatMoney(netCashflow, country)}",
                            if (netCashflow >= 0) AcidLime else HotCrimson
                        )
                    }
                }
            }
        }

        // Banking, Loans & Insurance
        item {
            ShitLifeCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("BANKING, DEBT & PROTECTION", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onTransferSavings(saveChunk, true) },
                            enabled = state.money >= saveChunk,
                            modifier = Modifier.weight(1f)
                        ) { Text("Save ${LifeEngine.formatMoney(saveChunk, country)}") }
                        OutlinedButton(
                            onClick = { onTransferSavings(saveChunk, false) },
                            enabled = state.bankSavings >= saveChunk,
                            modifier = Modifier.weight(1f)
                        ) { Text("Withdraw") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onTakeLoan(loanChunk) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Loan ${LifeEngine.formatMoney(loanChunk, country)}") }
                        Button(
                            onClick = { onRepayDebt(repayChunk) },
                            enabled = totalDebt > 0 && state.money > 0,
                            modifier = Modifier.weight(1f)
                        ) { Text("Pay Debt") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onToggleInsurance,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (state.hasHealthInsurance) "Health Ins: ON" else "Buy Health Ins")
                        }
                        Button(
                            onClick = onBankruptcy,
                            colors = ButtonDefaults.buttonColors(containerColor = HotCrimson),
                            modifier = Modifier.weight(1f)
                        ) { Text("Bankruptcy") }
                    }
                }
            }
        }

        // Estate Will
        if (state.livingChildren.isNotEmpty() || state.hasPartner) {
            item {
                ShitLifeCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("LAST WILL & TESTAMENT", style = MaterialTheme.typography.titleSmall, color = VividViolet)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = state.willRecipientId == null,
                                onClick = { onSetWill(null) },
                                label = { Text("Split Evenly") }
                            )
                            state.relationships.filter { it.isAlive && (it.role == "child" || it.role == "spouse") }.forEach { heir ->
                                FilterChip(
                                    selected = state.willRecipientId == heir.id,
                                    onClick = { onSetWill(heir.id) },
                                    label = { Text(heir.name) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Stock Market
        item {
            Text("STOCK MARKET (SIMULATED TICKER)", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
        }
        items(data.meta.stocks) { stock ->
            MarketTickerCard(
                def = stock,
                price = state.marketPrices[stock.id] ?: stock.basePrice,
                ownedQty = state.stocksOwned[stock.id] ?: 0.0,
                cash = state.money,
                country = country,
                isCrypto = false,
                onTrade = onTradeMarket
            )
        }

        // Crypto Exchange
        item {
            Spacer(Modifier.height(6.dp))
            Text("CRYPTO EXCHANGE (HIGH VOLATILITY)", style = MaterialTheme.typography.titleMedium, color = VividViolet)
        }
        items(data.meta.crypto) { coin ->
            MarketTickerCard(
                def = coin,
                price = state.marketPrices[coin.id] ?: coin.basePrice,
                ownedQty = state.cryptoOwned[coin.id] ?: 0.0,
                cash = state.money,
                country = country,
                isCrypto = true,
                onTrade = onTradeMarket
            )
        }
    }
}

@Composable
private fun FinanceLine(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, color = color, fontFamily = MonoFontFamily)
    }
}

@Composable
private fun MarketTickerCard(
    def: MarketAssetDef,
    price: Double,
    ownedQty: Double,
    cash: Double,
    country: CountryDef,
    isCrypto: Boolean,
    onTrade: (String, Boolean, Double, Boolean) -> Unit
) {
    val positionValue = ownedQty * price
    val pctVsBase = ((price - def.basePrice) / def.basePrice) * 100.0
    val tradeSmall = LifeEngine.localPrice(500.0, country)
    val tradeLarge = LifeEngine.localPrice(5000.0, country)
    ShitLifeCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${def.id} • ${def.name}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (ownedQty > 0) "Owned: ${"%.3f".format(ownedQty)} (${LifeEngine.formatMoney(positionValue, country)})" else def.sector,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ownedQty > 0) AcidLime else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        LifeEngine.formatMoney(price, country),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = MonoFontFamily
                    )
                    Text(
                        "${if (pctVsBase >= 0) "+" else ""}${"%.1f".format(pctVsBase)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pctVsBase >= 0) MintEmerald else HotCrimson,
                        fontFamily = MonoFontFamily
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = { onTrade(def.id, isCrypto, tradeSmall, true) },
                    enabled = cash >= tradeSmall,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("buy_${def.id}")
                ) { Text("Buy ${LifeEngine.formatMoney(tradeSmall, country)}") }
                OutlinedButton(
                    onClick = { onTrade(def.id, isCrypto, tradeLarge, true) },
                    enabled = cash >= tradeLarge,
                    modifier = Modifier.weight(1f)
                ) { Text("Buy ${LifeEngine.formatMoney(tradeLarge, country)}") }
                OutlinedButton(
                    onClick = { onTrade(def.id, isCrypto, 1.0, false) },
                    enabled = ownedQty > 0,
                    modifier = Modifier.weight(1f)
                ) { Text("Sell All") }
            }
        }
    }
}
