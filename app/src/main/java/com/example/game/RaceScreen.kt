package com.example.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.RaceSoundEngine
import com.example.data.GameSettings
import com.example.model.CarSpec
import com.example.model.ControlScheme
import com.example.model.RunSummary
import com.example.model.TrackTheme
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MoltenTangerine
import com.example.ui.theme.NitroMint
import com.example.ui.theme.ObsidianAsphalt
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun RaceScreen(
    car: CarSpec,
    trackTheme: TrackTheme,
    settings: GameSettings,
    previousBestScore: Long,
    isPracticeMode: Boolean,
    soundEngine: RaceSoundEngine,
    onRunCompleted: (RunSummary) -> Unit,
    onExitRace: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var runKey by remember { mutableIntStateOf(0) }
    var reportedRunKey by remember { mutableIntStateOf(-1) }
    var hud by remember { mutableStateOf(RaceHudSnapshot()) }
    var framePulse by remember { mutableIntStateOf(0) }

    val engine = remember(car.id, trackTheme.name, runKey) {
        RaceEngine(
            car = car,
            trackTheme = trackTheme,
            onCoinCollected = { soundEngine.playCoinPickup() },
            onNearMiss = {
                soundEngine.playNearMiss()
                if (settings.hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },
            onPowerUp = {
                soundEngine.playPowerUp()
                if (settings.hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            },
            onNitroIgnited = { soundEngine.playNitroIgnition() },
            onCrash = {
                soundEngine.playCrash()
                if (settings.hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            },
            onCountdownTick = { isGo -> soundEngine.playCountdownTick(isGo) }
        )
    }

    LaunchedEffect(settings.soundEnabled) {
        soundEngine.enabled = settings.soundEnabled
    }

    LaunchedEffect(engine) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else (nanos - lastNanos) / 1_000_000_000f
                lastNanos = nanos
                val nextHud = engine.step(dt)
                hud = nextHud
                framePulse++
                if (nextHud.phase == GamePhase.CRASHED && reportedRunKey != runKey) {
                    reportedRunKey = runKey
                    onRunCompleted(engine.toRunSummary())
                }
            }
        }
    }

    BackHandler {
        when (hud.phase) {
            GamePhase.RACING -> engine.togglePause()
            GamePhase.PAUSED -> engine.resume()
            else -> onExitRace()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianAsphalt)
    ) {
        val maxRoadWidthPx = with(androidx.compose.ui.platform.LocalDensity.current) { 540.dp.toPx() }

        // Full-screen interactive highway Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(engine, settings.controlScheme) {
                    if (settings.controlScheme == ControlScheme.STEER_SLIDE) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val roadW = minOf(size.width.toFloat(), maxRoadWidthPx)
                            val roadLeft = (size.width - roadW) / 2f
                            engine.setTargetDragX((down.position.x - roadLeft) / roadW)
                            drag(down.id) { change ->
                                change.consume()
                                engine.setTargetDragX((change.position.x - roadLeft) / roadW)
                            }
                            engine.setTargetDragX(null)
                        }
                    } else {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val dir = if (down.position.x < size.width / 2f) -1f else 1f
                            engine.setSteerDirection(dir)
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.any { it.pressed }
                                if (!pressed) break
                                val latest = event.changes.lastOrNull { it.pressed }
                                if (latest != null) {
                                    engine.setSteerDirection(if (latest.position.x < size.width / 2f) -1f else 1f)
                                }
                            }
                            engine.setSteerDirection(0f)
                        }
                    }
                }
        ) {
            // Read framePulse so Canvas invalidates every frame cleanly
            @Suppress("UNUSED_VARIABLE")
            val pulseTick = framePulse

            val roadW = minOf(size.width, maxRoadWidthPx)
            val roadLeft = (size.width - roadW) / 2f
            val roadRight = roadLeft + roadW

            val shakeX = if (hud.screenShake > 0f) (Random.nextFloat() - 0.5f) * hud.screenShake * 22f else 0f
            val shakeY = if (hud.screenShake > 0f) (Random.nextFloat() - 0.5f) * hud.screenShake * 16f else 0f

            translate(left = shakeX, top = shakeY) {
                // Outer shoulders
                drawRect(color = trackTheme.shoulderColor, size = size)

                // Shoulder neon trees / light pylons scrolling
                val pylonSpacing = size.height / 5f
                val scrollPx = engine.roadScrollOffset * pylonSpacing
                for (i in -1..6) {
                    val py = i * pylonSpacing + scrollPx
                    if (roadLeft > 16f) {
                        drawCircle(
                            color = trackTheme.laneGlowColor.copy(alpha = 0.24f),
                            radius = 12f,
                            center = Offset(roadLeft - 22f, py)
                        )
                        drawCircle(
                            color = trackTheme.laneGlowColor,
                            radius = 4f,
                            center = Offset(roadLeft - 22f, py)
                        )
                    }
                    if (size.width - roadRight > 16f) {
                        drawCircle(
                            color = trackTheme.accentColor.copy(alpha = 0.24f),
                            radius = 12f,
                            center = Offset(roadRight + 22f, py)
                        )
                        drawCircle(
                            color = trackTheme.accentColor,
                            radius = 4f,
                            center = Offset(roadRight + 22f, py)
                        )
                    }
                }

                // Asphalt highway surface
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(trackTheme.asphaltTop, trackTheme.asphaltBottom)
                    ),
                    topLeft = Offset(roadLeft, 0f),
                    size = Size(roadW, size.height)
                )

                // Glowing road edge guardrails
                drawRect(
                    color = trackTheme.laneGlowColor,
                    topLeft = Offset(roadLeft, 0f),
                    size = Size(6f, size.height)
                )
                drawRect(
                    color = trackTheme.accentColor,
                    topLeft = Offset(roadRight - 6f, 0f),
                    size = Size(6f, size.height)
                )

                // 3 dashed lane dividers (4 lanes)
                val dashCycle = size.height / 9f
                val dashLen = dashCycle * 0.48f
                val dashOffset = engine.roadScrollOffset * dashCycle
                for (laneSep in 1..3) {
                    val lx = roadLeft + roadW * (laneSep / 4f)
                    for (seg in -1..10) {
                        val sy = seg * dashCycle + dashOffset
                        drawRect(
                            color = Color(0x66DCE6FA),
                            topLeft = Offset(lx - 2.5f, sy),
                            size = Size(5f, dashLen)
                        )
                    }
                }

                // Nitro speed lines at screen edges
                if (hud.nitroActive) {
                    for (s in 0..10) {
                        val sx = roadLeft + (s / 10f) * roadW
                        val sy = ((s * 173 + framePulse * 48) % size.height.toInt()).toFloat()
                        drawLine(
                            color = car.nitroColor.copy(alpha = 0.28f),
                            start = Offset(sx, sy),
                            end = Offset(sx, sy + 75f),
                            strokeWidth = 3f
                        )
                    }
                }

                // Tire skid marks
                for (skid in engine.skids) {
                    drawCircle(
                        color = Color(0xFF05070A).copy(alpha = skid.alpha),
                        radius = 4.5f,
                        center = Offset(roadLeft + skid.xNorm * roadW, skid.yNorm * size.height)
                    )
                }

                // Pickups
                val coinRadius = roadW * 0.036f
                for (item in engine.pickups) {
                    drawPickupItem(
                        center = Offset(roadLeft + item.xNorm * roadW, item.yNorm * size.height),
                        radius = coinRadius,
                        kind = item.kind,
                        pulsePhase = engine.elapsedSeconds
                    )
                }

                // Traffic vehicles & obstacles
                for (obs in engine.obstacles) {
                    drawTrafficObstacle(
                        center = Offset(roadLeft + obs.xNorm * roadW, obs.yNorm * size.height),
                        width = obs.kind.widthNorm * roadW,
                        height = obs.kind.heightNorm * size.height,
                        kind = obs.kind,
                        bodyColor = obs.color,
                        pulsePhase = engine.elapsedSeconds
                    )
                }

                // Player sports car
                drawPlayerCar(
                    center = Offset(roadLeft + engine.playerX * roadW, RaceEngine.PLAYER_Y * size.height),
                    carWidth = RaceEngine.PLAYER_W * roadW,
                    carHeight = RaceEngine.PLAYER_H * size.height,
                    car = car,
                    tiltDegrees = engine.playerTiltDegrees,
                    nitroActive = hud.nitroActive,
                    shieldActive = hud.shieldRemainingSec > 0f,
                    magnetActive = hud.magnetRemainingSec > 0f,
                    pulsePhase = engine.elapsedSeconds,
                    drawHeadlights = true
                )

                // Spark particles
                for (p in engine.particles) {
                    val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                    drawCircle(
                        color = p.color.copy(alpha = alpha),
                        radius = 6f * alpha + 2f,
                        center = Offset(roadLeft + p.xNorm * roadW, p.yNorm * size.height)
                    )
                }
            }
        }

        // Floating callout labels (Near Miss, Shield, Coin)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wPx = constraints.maxWidth.toFloat()
            val hPx = constraints.maxHeight.toFloat()
            val roadW = minOf(wPx, maxRoadWidthPx)
            val roadLeft = (wPx - roadW) / 2f
            for (c in engine.callouts) {
                val alpha = (c.life / 0.85f).coerceIn(0f, 1f)
                Text(
                    text = c.text,
                    color = c.color.copy(alpha = alpha),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .padding(0.dp)
                        .let { mod ->
                            mod.offsetPx(
                                x = (roadLeft + c.xNorm * roadW - 60f).roundToInt(),
                                y = (c.yNorm * hPx).roundToInt()
                            )
                        }
                )
            }
        }

        // Top HUD Telemetry Overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = CarbonSurface.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column {
                            Text("SCORE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = hud.score.toString(),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = com.example.ui.theme.JetBrainsMonoFamily),
                                color = Color.White
                            )
                        }
                        Column {
                            Text("SPEED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${hud.speedKmh} KM/H",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hud.nitroActive) ElectricCyan else NitroMint
                            )
                        }
                        Column {
                            Text("CREDITS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "+${hud.coins}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ChampionshipGold
                            )
                        }
                    }
                }

                FilledTonalIconButton(
                    onClick = { engine.togglePause() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("pause_race_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = CarbonSurface.copy(alpha = 0.86f),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = if (hud.phase == GamePhase.PAUSED) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = stringResource(R.string.cta_pause)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Nitro Bar + Active Powerup Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = CarbonSurface.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = if (hud.nitroActive) ElectricCyan else car.nitroColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        LinearProgressIndicator(
                            progress = { hud.nitroFuel },
                            modifier = Modifier
                                .weight(1f)
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (hud.nitroActive) Color.White else car.nitroColor,
                            trackColor = Color(0xFF1F2A40)
                        )
                    }
                }

                if (hud.comboMultiplier > 1) {
                    Surface(
                        color = NitroMint.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, NitroMint, RoundedCornerShape(10.dp))
                    ) {
                        Text(
                            text = "${hud.comboMultiplier}x COMBO",
                            style = MaterialTheme.typography.labelMedium,
                            color = NitroMint,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                if (hud.shieldRemainingSec > 0f) {
                    Surface(
                        color = ElectricCyan.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, ElectricCyan, RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${hud.shieldRemainingSec.toInt() + 1}s", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        }
                    }
                }
            }
        }

        // Bottom Touch Controls + Hold-to-Nitro Button
        if (hud.phase == GamePhase.RACING || hud.phase == GamePhase.COUNTDOWN) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (settings.controlScheme == ControlScheme.TOUCH_ZONES) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            color = CarbonSurface.copy(alpha = 0.72f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(64.dp)
                                .border(1.5.dp, ElectricCyan.copy(alpha = 0.5f), CircleShape)
                                .pointerInput(engine) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        engine.setSteerDirection(-1f)
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            if (ev.changes.none { it.pressed }) break
                                        }
                                        engine.setSteerDirection(0f)
                                    }
                                }
                                .testTag("steer_left_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.cd_steer_left),
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Surface(
                            color = CarbonSurface.copy(alpha = 0.72f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(64.dp)
                                .border(1.5.dp, ElectricCyan.copy(alpha = 0.5f), CircleShape)
                                .pointerInput(engine) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        engine.setSteerDirection(1f)
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            if (ev.changes.none { it.pressed }) break
                                        }
                                        engine.setSteerDirection(0f)
                                    }
                                }
                                .testTag("steer_right_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.cd_steer_right),
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        color = CarbonSurface.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "SLIDE TO STEER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                // Hold-to-Boost Nitro Pad
                Surface(
                    color = if (hud.nitroActive) ElectricCyan else MoltenTangerine.copy(alpha = 0.90f),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(72.dp)
                        .border(2.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        .pointerInput(engine) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                engine.setNitroPressed(true)
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    if (ev.changes.none { it.pressed }) break
                                }
                                engine.setNitroPressed(false)
                            }
                        }
                        .testTag("nitro_boost_button")
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = stringResource(R.string.cta_nitro),
                            tint = if (hud.nitroActive) ObsidianAsphalt else Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = stringResource(R.string.cta_nitro),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (hud.nitroActive) ObsidianAsphalt else Color.White
                        )
                    }
                }
            }
        }

        // Countdown Overlay
        if (hud.phase == GamePhase.COUNTDOWN) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = ObsidianAsphalt.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.border(2.dp, ElectricCyan, RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (hud.countdownSeconds <= 0) "GO!" else hud.countdownSeconds.toString(),
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 58.sp),
                            color = if (hud.countdownSeconds <= 0) NitroMint else ElectricCyan
                        )
                        Text(
                            text = trackTheme.displayName.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Pause Overlay
        if (hud.phase == GamePhase.PAUSED) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianAsphalt.copy(alpha = 0.78f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CarbonSurface),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("RACE PAUSED", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Text(
                            text = "Current Score: ${hud.score} • ${hud.distanceMeters} m",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { engine.resume() },
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("resume_race_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.cta_resume), style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = {
                                runKey++
                                engine.reset()
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("restart_from_pause_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("RESTART RUN", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onExitRace,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("quit_to_paddock_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.cta_back_to_paddock), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Crash / Run Summary Overlay
        if (hud.phase == GamePhase.CRASHED) {
            val isNewBest = !isPracticeMode && hud.score > previousBestScore && hud.score > 0L
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianAsphalt.copy(alpha = 0.84f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CarbonSurface),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (isNewBest) {
                            Surface(
                                color = ChampionshipGold.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.border(1.dp, ChampionshipGold, RoundedCornerShape(50))
                            ) {
                                Text(
                                    text = "NEW PERSONAL BEST!",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ChampionshipGold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        Text("RUN COMPLETE", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isPracticeMode) "Practice mode • Sign in with Google to save scores" else "Telemetry synced to Cloud Garage",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = hud.score.toString(),
                            style = MaterialTheme.typography.displayLarge,
                            color = ElectricCyan
                        )
                        Text("FINAL SCORE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            SummaryStatPill("DISTANCE", "${hud.distanceMeters} m", Color.White)
                            SummaryStatPill("TOP SPEED", "${hud.topSpeedKmh} km/h", NitroMint)
                            SummaryStatPill("CREDITS", "+${hud.coins}", ChampionshipGold)
                            SummaryStatPill("NEAR MISS", "${hud.nearMisses}", MoltenTangerine)
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = {
                                runKey++
                                engine.reset()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MoltenTangerine,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("race_again_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.cta_race_again), style = MaterialTheme.typography.labelLarge)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = onExitRace,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("summary_back_button")
                        ) {
                            Text(stringResource(R.string.cta_back_to_paddock), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatPill(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = valueColor)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun Modifier.offsetPx(x: Int, y: Int): Modifier =
    this.offset { IntOffset(x, y) }
