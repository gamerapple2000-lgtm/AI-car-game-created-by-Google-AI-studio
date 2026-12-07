package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.CarPreviewCanvas
import com.example.model.CarCatalog
import com.example.model.PlayerProfile
import com.example.model.RaceRun
import com.example.model.TrackTheme
import com.example.model.UiState
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MoltenTangerine
import com.example.ui.theme.NitroMint
import com.example.ui.theme.ObsidianAsphalt

@Composable
fun PaddockScreen(
    profileState: UiState<PlayerProfile>,
    runsState: UiState<List<RaceRun>>,
    selectedTrack: TrackTheme,
    onSelectTrack: (TrackTheme) -> Unit,
    onStartRace: () -> Unit,
    onOpenGarage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data
    val equippedCar = CarCatalog.byId(profile?.selectedCarId ?: "apex_gt")

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianAsphalt),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero Showcase Card
        item {
            Card(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = CarbonSurface)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_midnight_highway),
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        ObsidianAsphalt.copy(alpha = 0.92f),
                                        ObsidianAsphalt.copy(alpha = 0.55f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = (profile?.displayName ?: "APEX DRIVER").uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = equippedCar.name.uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Surface(
                                color = CarbonElevated.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onOpenGarage)
                                    .testTag("paddock_change_car_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = equippedCar.primaryColor, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("${equippedCar.topSpeedKmh} KM/H • SWAP", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }

                        CarPreviewCanvas(
                            car = equippedCar,
                            modifier = Modifier.size(116.dp),
                            showNitro = true,
                            tiltDegrees = -14f
                        )
                    }
                }
            }
        }

        // Primary Start Race CTA
        item {
            Button(
                onClick = onStartRace,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MoltenTangerine,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .height(60.dp)
                    .testTag("start_race_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.cta_start_race),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }

        // Career Telemetry Strip
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryCard(
                    label = stringResource(R.string.label_high_score),
                    value = (profile?.highScore ?: 0L).toString(),
                    icon = Icons.Default.EmojiEvents,
                    accent = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
                TelemetryCard(
                    label = stringResource(R.string.label_coins),
                    value = (profile?.totalCoins ?: 0L).toString(),
                    icon = Icons.Default.Toll,
                    accent = ChampionshipGold,
                    modifier = Modifier.weight(1f)
                )
                TelemetryCard(
                    label = stringResource(R.string.label_best_distance),
                    value = "${profile?.bestDistanceMeters ?: 0L}m",
                    icon = Icons.Default.Speed,
                    accent = NitroMint,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Circuit Selection Carousel
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.label_select_circuit),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(TrackTheme.entries) { theme ->
                        val selected = theme == selectedTrack
                        Surface(
                            color = if (selected) theme.asphaltBottom else CarbonSurface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .width(196.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) theme.laneGlowColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { onSelectTrack(theme) }
                                .testTag("track_card_${theme.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(theme.laneGlowColor)
                                    )
                                    if (selected) {
                                        Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = theme.laneGlowColor)
                                    }
                                }
                                Text(
                                    text = theme.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = theme.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Runs Telemetry Section
        item {
            Text(
                text = stringResource(R.string.label_recent_telemetry),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
            )
        }

        when (runsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = CrimsonAlert.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .border(1.dp, CrimsonAlert, RoundedCornerShape(16.dp))
                    ) {
                        Text(
                            text = runsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFFB3C0),
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                val runs = runsState.data
                if (runs.isEmpty()) {
                    item {
                        Surface(
                            color = CarbonSurface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .widthIn(max = 640.dp)
                                .fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.Bolt, contentDescription = null, tint = ElectricCyan)
                                Text(
                                    text = stringResource(R.string.label_no_runs_yet),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(runs, key = { it.id.ifBlank { it.hashCode().toString() } }) { run ->
                        val car = CarCatalog.byId(run.carId)
                        val theme = TrackTheme.fromRaw(run.trackTheme)
                        Surface(
                            color = CarbonSurface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .widthIn(max = 640.dp)
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(car.primaryColor)
                                    )
                                    Column {
                                        Text(
                                            text = "${car.name} • ${theme.displayName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${run.distanceMeters} m • ${run.topSpeedKmh} km/h • ${run.nearMisses} near miss",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = run.score.toString(),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = ElectricCyan
                                    )
                                    Text(
                                        text = "+${run.coinsCollected} CR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChampionshipGold
                                    )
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
private fun TelemetryCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
