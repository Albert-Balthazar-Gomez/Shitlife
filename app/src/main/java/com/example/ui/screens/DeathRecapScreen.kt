package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.GameState
import com.example.data.model.ShitLifeData
import com.example.engine.LifeEngine
import com.example.ui.components.ShitLifeCard
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.HotCrimson
import com.example.ui.theme.MonoFontFamily

@Composable
fun DeathRecapScreen(
    data: ShitLifeData,
    state: GameState,
    canTimeMachine: Boolean,
    onTimeMachineRewind: () -> Unit,
    onContinueAsChild: (String) -> Unit,
    onStartNewLife: () -> Unit
) {
    val country = data.countries.firstOrNull { it.id == state.countryId } ?: data.countries.first()
    val children = state.livingChildren

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(MaterialTheme.shapes.large)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_death_banner_1796558070592),
                contentDescription = "ShitLife obelisk tombstone recap illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Text("R.I.P.", style = MaterialTheme.typography.labelLarge, color = HotCrimson)
                Text(
                    text = state.fullName,
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Lived to Age ${state.age} • ${state.deathCause ?: "Natural Causes"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        ShitLifeCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("LIFE EPITAPH & STATS", style = MaterialTheme.typography.titleMedium, color = AcidLime)
                RecapStatLine("Final Net Worth", LifeEngine.formatMoney(state.calculateNetWorth(), country), CyberAmber)
                RecapStatLine("Lifetime Earnings", LifeEngine.formatMoney(state.totalMoneyEarned, country))
                RecapStatLine("Generation", "Gen #${state.generation}")
                RecapStatLine("Country", "${country.name} (${country.currency})")
                RecapStatLine("Peak Fame / Karma", "${state.fame}% Fame • ${state.karma}% Karma")
                RecapStatLine("Crimes Committed", "${state.totalCrimesCommitted}")
                RecapStatLine("Achievements", "${state.unlockedAchievements.size} / ${data.achievements.size}")
                RecapStatLine("Bucket List", "${state.completedBucketList.size} / ${data.meta.bucketList.size}")
            }
        }

        if (canTimeMachine) {
            Button(
                onClick = onTimeMachineRewind,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("undo_death_time_machine_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyberAmber,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Default.History, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("TIME MACHINE: UNDO DEATH (-1 YR) • FREE", style = MaterialTheme.typography.titleSmall)
            }
        }

        if (children.isNotEmpty()) {
            ShitLifeCard(borderColor = AcidLime) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ChildCare, contentDescription = null, tint = AcidLime)
                        Spacer(Modifier.width(8.dp))
                        Text("CONTINUE YOUR DYNASTY", style = MaterialTheme.typography.titleMedium, color = AcidLime)
                    }
                    Text(
                        "Transfer your estate (after 10% estate tax) and play as one of your surviving children:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    children.forEach { child ->
                        Button(
                            onClick = { onContinueAsChild(child.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("continue_child_${child.id}"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Play as ${child.name} (Age ${child.age})")
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onStartNewLife,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("start_new_life_button")
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("START A BRAND NEW SHITLIFE", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun RecapStatLine(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, color = valueColor, fontFamily = MonoFontFamily)
    }
}
