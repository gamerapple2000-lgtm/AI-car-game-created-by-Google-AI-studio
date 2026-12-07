package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.CarPreviewCanvas
import com.example.model.CarCatalog
import com.example.model.PlayerProfile
import com.example.model.UiState
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MoltenTangerine
import com.example.ui.theme.NitroMint
import com.example.ui.theme.ObsidianAsphalt

@Composable
fun GarageScreen(
    profileState: UiState<PlayerProfile>,
    onEquipCar: (String) -> Unit,
    onUnlockCar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data ?: PlayerProfile()
    val unlockedSet = profile.unlockedCarIds.toSet()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianAsphalt),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("SUPERCAR GARAGE", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text("Unlock faster chassis with race credits", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(
                    color = CarbonSurface,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(1.dp, ChampionshipGold.copy(alpha = 0.6f), RoundedCornerShape(50))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Toll, contentDescription = null, tint = ChampionshipGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("${profile.totalCoins} CR", style = MaterialTheme.typography.labelMedium, color = ChampionshipGold)
                    }
                }
            }
        }

        items(CarCatalog.cars, key = { it.id }) { car ->
            val unlocked = car.id in unlockedSet
            val equipped = car.id == profile.selectedCarId
            val canAfford = profile.totalCoins >= car.costCoins

            Card(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .border(
                        width = if (equipped) 2.dp else 1.dp,
                        color = if (equipped) ElectricCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(20.dp)
                    ),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CarbonSurface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = CarbonElevated,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.size(96.dp)
                    ) {
                        CarPreviewCanvas(
                            car = car,
                            modifier = Modifier.fillMaxSize(),
                            showNitro = equipped,
                            tiltDegrees = -12f
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(car.name, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text(car.classTag, style = MaterialTheme.typography.labelSmall, color = car.primaryColor)
                        }

                        StatBarRow("TOP SPEED", "${car.topSpeedKmh} KM/H", car.topSpeedKmh / 360f, ElectricCyan)
                        StatBarRow("HANDLING", "${(car.handlingRating * 100).toInt()}%", car.handlingRating, NitroMint)
                        StatBarRow("NITRO", "${(car.nitroRegenRating * 100).toInt()}%", car.nitroRegenRating, MoltenTangerine)

                        Spacer(modifier = Modifier.height(4.dp))

                        when {
                            equipped -> {
                                OutlinedButton(
                                    onClick = {},
                                    enabled = false,
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.cta_equipped), color = ElectricCyan)
                                }
                            }
                            unlocked -> {
                                Button(
                                    onClick = { onEquipCar(car.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAsphalt),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("equip_car_${car.id}")
                                ) {
                                    Text(stringResource(R.string.cta_equip), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            else -> {
                                Button(
                                    onClick = { onUnlockCar(car.id) },
                                    enabled = canAfford,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ChampionshipGold,
                                        contentColor = ObsidianAsphalt
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("unlock_car_${car.id}")
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("${stringResource(R.string.cta_unlock)} • ${car.costCoins} CR", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBarRow(label: String, valueText: String, progress: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = Color(0xFF202A40)
        )
    }
}
