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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Overview Card
        item {
            ShitLifeCard(borderColor = CyberAmber) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("FINANCIAL OVERVIEW", style = MaterialTheme.typography.titleMedium, color = CyberAmber)
                    FinanceLine("Cash on Hand", LifeEngine.formatMoney(state.money, country.symbol), MintEmerald)
                    FinanceLine("High-Yield Savings (4.2%)", LifeEngine.formatMoney(state.bankSavings, country.symbol), ElectricCyan)
                    FinanceLine("Total Debt", LifeEngine.formatMoney(totalDebt, country.symbol), if (totalDebt > 0) HotCrimson else MintEmerald)
                    FinanceLine("Credit Score", "${state.creditScore} / 850", if (state.creditScore >= 700) AcidLime else CyberAmber)
                    FinanceLine("Net Worth", LifeEngine.formatMoney(state.calculateNetWorth(), country.symbol), CyberAmber)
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
                            onClick = { onTransferSavings(1000.0, true) },
                            enabled = state.money >= 1000.0,
                            modifier = Modifier.weight(1f)
                        ) { Text("Save +$1k") }
                        OutlinedButton(
                            onClick = { onTransferSavings(1000.0, false) },
                            enabled = state.bankSavings >= 1000.0,
                            modifier = Modifier.weight(1f)
                        ) { Text("Withdraw $1k") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onTakeLoan(10000.0) }, modifier = Modifier.weight(1f)) { Text("Loan $10k") }
                        Button(
                            onClick = { onRepayDebt(2500.0) },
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
                symbol = country.symbol,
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
                symbol = country.symbol,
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
    symbol: String,
    isCrypto: Boolean,
    onTrade: (String, Boolean, Double, Boolean) -> Unit
) {
    val positionValue = ownedQty * price
    val pctVsBase = ((price - def.basePrice) / def.basePrice) * 100.0
    ShitLifeCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${def.id} • ${def.name}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (ownedQty > 0) "Owned: ${"%.3f".format(ownedQty)} (${LifeEngine.formatMoney(positionValue, symbol)})" else def.sector,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ownedQty > 0) AcidLime else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "$symbol${if (price < 5) "%.2f".format(price) else "%,.2f".format(price)}",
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
                    onClick = { onTrade(def.id, isCrypto, 500.0, true) },
                    enabled = cash >= 500.0,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("buy_${def.id}")
                ) { Text("Buy $500") }
                OutlinedButton(
                    onClick = { onTrade(def.id, isCrypto, 5000.0, true) },
                    enabled = cash >= 5000.0,
                    modifier = Modifier.weight(1f)
                ) { Text("Buy $5k") }
                OutlinedButton(
                    onClick = { onTrade(def.id, isCrypto, 1.0, false) },
                    enabled = ownedQty > 0,
                    modifier = Modifier.weight(1f)
                ) { Text("Sell All") }
            }
        }
    }
}
