package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AssetDef
import com.example.data.model.GameState
import com.example.data.model.ItemDef
import com.example.data.model.PetDef
import com.example.data.model.ShitLifeData
import com.example.engine.LifeEngine
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.ShitLifeCard
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.HotCrimson
import com.example.ui.theme.MintEmerald
import com.example.ui.theme.MonoFontFamily

@Composable
fun AssetsAndPetsScreen(
    data: ShitLifeData,
    state: GameState,
    onBuyAsset: (AssetDef, Boolean) -> Unit,
    onManageAsset: (String, String) -> Unit,
    onLandlordAction: (String, String) -> Unit,
    onRentHome: (AssetDef) -> Unit,
    onBuyItem: (ItemDef) -> Unit,
    onAdoptPet: (PetDef) -> Unit,
    onPetAction: (String, String) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    val country = data.countries.firstOrNull { it.id == state.countryId } ?: data.countries.first()

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Owned (${state.ownedAssets.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Real Estate & Cars") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Shop (${data.items.size})") })
            Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Pets (${state.pets.count { it.isAlive }})") })
        }

        when (tab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.rentedAssetId != null) {
                        val rentDef = data.assets.firstOrNull { it.id == state.rentedAssetId }
                        if (rentDef != null) {
                            item {
                                ShitLifeCard(borderColor = CyberAmber) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text("CURRENT LEASE: ${rentDef.name}", style = MaterialTheme.typography.titleSmall, color = CyberAmber)
                                        Text(
                                            "${LifeEngine.formatMoney(LifeEngine.localPrice(rentDef.rentMonthly, country), country)}/month rent",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.ownedAssets.isEmpty() && state.ownedItems.isEmpty()) {
                        item {
                            EmptyPlaceholder(
                                icon = Icons.Default.Home,
                                title = "No Owned Assets Yet",
                                subtitle = "Browse Real Estate, Vehicles, or the Item Shop to build your empire."
                            )
                        }
                    }

                    items(state.ownedAssets, key = { it.instanceId }) { owned ->
                        ShitLifeCard {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(owned.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${owned.category} • Condition ${owned.condition}% • ${if (owned.isInsured) "Insured" else "Uninsured"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        LifeEngine.formatMoney(owned.currentValue, country),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MintEmerald,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                if (owned.mortgageRemaining > 0) {
                                    Text(
                                        "Mortgage Left: ${LifeEngine.formatMoney(owned.mortgageRemaining, country)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HotCrimson,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                if (owned.isRentedOut) {
                                    Text(
                                        "Landlord Tenant Active: +${LifeEngine.formatMoney(owned.monthlyTenantRent, country)}/mo rent",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AcidLime,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onManageAsset(owned.instanceId, "maintain") }, modifier = Modifier.weight(1f)) { Text("Maintain") }
                                    OutlinedButton(onClick = { onManageAsset(owned.instanceId, "insure") }, modifier = Modifier.weight(1f)) { Text(if (owned.isInsured) "Uninsure" else "Insure") }
                                    Button(onClick = { onManageAsset(owned.instanceId, "sell") }, modifier = Modifier.weight(1f)) { Text("Sell") }
                                }
                                if (owned.category == "Real Estate") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onLandlordAction(owned.instanceId, "toggle_rent") },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("landlord_rent_${owned.instanceId}")
                                        ) { Text(if (owned.isRentedOut) "Evict Tenant" else "Rent Out") }
                                        OutlinedButton(
                                            onClick = { onLandlordAction(owned.instanceId, "renovate") },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("landlord_renovate_${owned.instanceId}")
                                        ) { Text("Renovate") }
                                    }
                                }
                            }
                        }
                    }

                    if (state.ownedItems.isNotEmpty()) {
                        item { Text("OWNED ITEMS (${state.ownedItems.size})", style = MaterialTheme.typography.titleSmall, color = AcidLime) }
                        items(state.ownedItems, key = { it.instanceId }) { item ->
                            ShitLifeCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${item.name} (${item.type})", style = MaterialTheme.typography.bodyMedium)
                                    Text(LifeEngine.formatMoney(item.value, country), style = MaterialTheme.typography.labelMedium, fontFamily = MonoFontFamily)
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(data.assets) { asset ->
                        val localPrice = LifeEngine.localPrice(asset.price, country)
                        val localUpkeep = LifeEngine.localPrice(asset.upkeep, country)
                        ShitLifeCard {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(asset.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${asset.category} • Upkeep ${LifeEngine.formatMoney(localUpkeep, country)}/yr",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        LifeEngine.formatMoney(localPrice, country),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CyberAmber,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { onBuyAsset(asset, false) },
                                        enabled = state.money >= localPrice,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("buy_asset_${asset.id}")
                                    ) { Text("Buy Cash") }
                                    if (asset.mortgageEligible) {
                                        OutlinedButton(
                                            onClick = { onBuyAsset(asset, true) },
                                            enabled = state.money >= localPrice * 0.2,
                                            modifier = Modifier.weight(1f)
                                        ) { Text("20% Down") }
                                    }
                                    if (asset.rentMonthly > 0) {
                                        OutlinedButton(
                                            onClick = { onRentHome(asset) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Rent") }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(data.items) { item ->
                        val localPrice = LifeEngine.localPrice(item.price, country)
                        ShitLifeCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${item.type.replaceFirstChar { it.uppercase() }} • ${LifeEngine.formatMoney(localPrice, country)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CyberAmber,
                                        fontFamily = MonoFontFamily
                                    )
                                }
                                Button(
                                    onClick = { onBuyItem(item) },
                                    enabled = state.money >= localPrice,
                                    modifier = Modifier.testTag("buy_item_${item.id}")
                                ) { Text("Buy") }
                            }
                        }
                    }
                }
            }

            3 -> {
                val alivePets = state.pets.filter { it.isAlive }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (alivePets.isEmpty()) {
                        item {
                            EmptyPlaceholder(
                                icon = Icons.Default.Pets,
                                title = "No Pets Yet",
                                subtitle = "Adopt a loyal dog, chaotic cat, reptile, or black-market exotic below!"
                            )
                        }
                    } else {
                        items(alivePets, key = { it.id }) { pet ->
                            ShitLifeCard(borderColor = AcidLime) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${pet.name} (${pet.species.replaceFirstChar { it.uppercase() }}, Age ${pet.age}/${pet.maxLifespan})", style = MaterialTheme.typography.titleMedium)
                                    Text("Health ${pet.health}% • Happiness ${pet.happiness}%", style = MaterialTheme.typography.bodySmall, fontFamily = MonoFontFamily)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(onClick = { onPetAction(pet.id, "play") }, modifier = Modifier.weight(1f)) { Text("Play") }
                                        OutlinedButton(onClick = { onPetAction(pet.id, "train") }, modifier = Modifier.weight(1f)) { Text("Train") }
                                        OutlinedButton(onClick = { onPetAction(pet.id, "vet") }, modifier = Modifier.weight(1f)) { Text("Vet") }
                                        OutlinedButton(onClick = { onPetAction(pet.id, "abandon") }, modifier = Modifier.weight(1f)) { Text("Drop", color = HotCrimson) }
                                    }
                                }
                            }
                        }
                    }

                    item { Text("PET ADOPTION & EXOTIC MARKET", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                    items(data.pets) { petDef ->
                        val localPrice = LifeEngine.localPrice(petDef.price, country)
                        ShitLifeCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(petDef.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${petDef.species.uppercase()} • Lifespan ${petDef.lifespan}y • ${LifeEngine.formatMoney(localPrice, country)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onAdoptPet(petDef) },
                                    enabled = state.money >= localPrice,
                                    modifier = Modifier.testTag("adopt_pet_${petDef.id}")
                                ) { Text("Adopt") }
                            }
                        }
                    }
                }
            }
        }
    }
}
