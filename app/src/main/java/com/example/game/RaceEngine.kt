package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.model.CarSpec
import com.example.model.RunSummary
import com.example.model.TrackTheme
import kotlin.math.abs
import kotlin.random.Random

enum class ObstacleKind(val heightNorm: Float, val widthNorm: Float, val speedMultiplier: Float) {
    SEDAN(heightNorm = 0.115f, widthNorm = 0.125f, speedMultiplier = 0.56f),
    MUSCLE(heightNorm = 0.120f, widthNorm = 0.130f, speedMultiplier = 0.64f),
    POLICE(heightNorm = 0.122f, widthNorm = 0.130f, speedMultiplier = 0.70f),
    TRUCK(heightNorm = 0.195f, widthNorm = 0.145f, speedMultiplier = 0.43f),
    CONE_BARRIER(heightNorm = 0.055f, widthNorm = 0.145f, speedMultiplier = 0f)
}

enum class PickupKind {
    COIN,
    NITRO_CELL,
    SHIELD,
    MAGNET
}

enum class GamePhase {
    COUNTDOWN,
    RACING,
    PAUSED,
    CRASHED
}

data class TrafficObstacle(
    val id: Long,
    val lane: Int,
    var xNorm: Float,
    var yNorm: Float,
    val kind: ObstacleKind,
    val color: Color,
    var nearMissAwarded: Boolean = false
)

data class PickupItem(
    val id: Long,
    var xNorm: Float,
    var yNorm: Float,
    val kind: PickupKind
)

data class SparkParticle(
    var xNorm: Float,
    var yNorm: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val color: Color
)

data class FloatingCallout(
    val id: Long,
    val text: String,
    var xNorm: Float,
    var yNorm: Float,
    var life: Float,
    val color: Color
)

data class SkidSegment(
    val xNorm: Float,
    var yNorm: Float,
    var alpha: Float
)

data class RaceHudSnapshot(
    val phase: GamePhase = GamePhase.COUNTDOWN,
    val countdownSeconds: Int = 3,
    val score: Long = 0L,
    val distanceMeters: Long = 0L,
    val speedKmh: Int = 0,
    val topSpeedKmh: Int = 0,
    val coins: Long = 0L,
    val nearMisses: Long = 0L,
    val comboMultiplier: Int = 1,
    val nitroFuel: Float = 1f,
    val nitroActive: Boolean = false,
    val shieldRemainingSec: Float = 0f,
    val magnetRemainingSec: Float = 0f,
    val screenShake: Float = 0f
)

class RaceEngine(
    private val car: CarSpec,
    private val trackTheme: TrackTheme,
    private val onCoinCollected: () -> Unit,
    private val onNearMiss: () -> Unit,
    private val onPowerUp: () -> Unit,
    private val onNitroIgnited: () -> Unit,
    private val onCrash: () -> Unit,
    private val onCountdownTick: (Boolean) -> Unit
) {
    companion object {
        val LANE_CENTERS = floatArrayOf(0.125f, 0.375f, 0.625f, 0.875f)
        const val PLAYER_Y = 0.79f
        const val PLAYER_W = 0.125f
        const val PLAYER_H = 0.122f
    }

    var phase: GamePhase = GamePhase.COUNTDOWN
        private set
    private var countdownTimer = 2.6f
    private var lastCountdownTick = 4

    var playerX = LANE_CENTERS[1]
    private var targetDragX: Float? = null
    private var steerDirection = 0f // -1f left, 0f neutral, +1f right
    var playerTiltDegrees = 0f
        private set

    var roadScrollOffset = 0f
        private set
    var elapsedSeconds = 0f
        private set

    private var speedNorm = 0.55f // relative highway speed
    private var nitroFuel = 1.0f
    private var nitroRequested = false
    private var wasNitroActive = false

    private var shieldTimer = 0f
    private var magnetTimer = 0f
    private var invulnTimer = 0f
    private var comboTimer = 0f
    private var comboCount = 0
    private var screenShake = 0f

    private var scoreAccum = 0.0
    private var distanceAccum = 0.0
    private var coinsCollected = 0L
    private var nearMissCount = 0L
    private var topSpeedKmh = 0

    private var nextEntityId = 1L
    private var spawnTrafficCooldown = 0.7f
    private var spawnPickupCooldown = 0.45f
    private var skidCooldown = 0f

    val obstacles = mutableListOf<TrafficObstacle>()
    val pickups = mutableListOf<PickupItem>()
    val particles = mutableListOf<SparkParticle>()
    val callouts = mutableListOf<FloatingCallout>()
    val skids = mutableListOf<SkidSegment>()

    private val trafficColors = listOf(
        Color(0xFF4A6FA5),
        Color(0xFFD64550),
        Color(0xFF2EC4B6),
        Color(0xFF9EA8BD),
        Color(0xFFE09F3E),
        Color(0xFF7B61FF)
    )

    fun setSteerDirection(dir: Float) {
        steerDirection = dir.coerceIn(-1f, 1f)
        if (dir != 0f) targetDragX = null
    }

    fun setTargetDragX(xNorm: Float?) {
        targetDragX = xNorm?.coerceIn(0.08f, 0.92f)
    }

    fun setNitroPressed(pressed: Boolean) {
        nitroRequested = pressed
    }

    fun togglePause() {
        phase = when (phase) {
            GamePhase.RACING -> GamePhase.PAUSED
            GamePhase.PAUSED -> GamePhase.RACING
            else -> phase
        }
    }

    fun resume() {
        if (phase == GamePhase.PAUSED) phase = GamePhase.RACING
    }

    fun reset() {
        phase = GamePhase.COUNTDOWN
        countdownTimer = 2.6f
        lastCountdownTick = 4
        playerX = LANE_CENTERS[1]
        targetDragX = null
        steerDirection = 0f
        playerTiltDegrees = 0f
        roadScrollOffset = 0f
        elapsedSeconds = 0f
        speedNorm = 0.55f
        nitroFuel = 1.0f
        nitroRequested = false
        wasNitroActive = false
        shieldTimer = 0f
        magnetTimer = 0f
        invulnTimer = 0f
        comboTimer = 0f
        comboCount = 0
        screenShake = 0f
        scoreAccum = 0.0
        distanceAccum = 0.0
        coinsCollected = 0L
        nearMissCount = 0L
        topSpeedKmh = 0
        spawnTrafficCooldown = 0.7f
        spawnPickupCooldown = 0.45f
        obstacles.clear()
        pickups.clear()
        particles.clear()
        callouts.clear()
        skids.clear()
    }

    fun step(dtRaw: Float): RaceHudSnapshot {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)

        if (phase == GamePhase.COUNTDOWN) {
            countdownTimer -= dt
            val tick = when {
                countdownTimer > 1.75f -> 3
                countdownTimer > 0.95f -> 2
                countdownTimer > 0.20f -> 1
                else -> 0
            }
            if (tick != lastCountdownTick) {
                lastCountdownTick = tick
                onCountdownTick(tick == 0)
            }
            roadScrollOffset = (roadScrollOffset + dt * 0.25f) % 1f
            if (countdownTimer <= 0f) {
                phase = GamePhase.RACING
            }
            return buildSnapshot(nitroActive = false, currentKmh = 60)
        }

        if (phase != GamePhase.RACING) {
            screenShake = (screenShake - dt * 2.8f).coerceAtLeast(0f)
            updateParticlesAndCallouts(dt)
            return buildSnapshot(nitroActive = false, currentKmh = 0)
        }

        elapsedSeconds += dt
        if (shieldTimer > 0f) shieldTimer = (shieldTimer - dt).coerceAtLeast(0f)
        if (magnetTimer > 0f) magnetTimer = (magnetTimer - dt).coerceAtLeast(0f)
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        if (screenShake > 0f) screenShake = (screenShake - dt * 3f).coerceAtLeast(0f)

        if (comboTimer > 0f) {
            comboTimer -= dt
            if (comboTimer <= 0f) comboCount = 0
        }

        // Difficulty progression & Nitro boost
        val difficultyScale = (1f + elapsedSeconds * 0.012f).coerceAtMost(1.75f)
        val nitroActive = nitroRequested && nitroFuel > 0.04f
        if (nitroActive && !wasNitroActive) {
            onNitroIgnited()
        }
        wasNitroActive = nitroActive

        if (nitroActive) {
            nitroFuel = (nitroFuel - dt * 0.34f).coerceAtLeast(0f)
            screenShake = maxOf(screenShake, 0.16f)
        } else {
            nitroFuel = (nitroFuel + dt * 0.085f * car.nitroRechargeRate).coerceAtMost(1f)
        }

        val targetSpeed = (0.58f * difficultyScale * car.speedFactor) * (if (nitroActive) 1.48f else 1f)
        speedNorm += (targetSpeed - speedNorm) * (dt * 4.2f)

        val currentKmh = (speedNorm * 220f).toInt().coerceIn(80, car.topSpeedKmh + if (nitroActive) 55 else 0)
        if (currentKmh > topSpeedKmh) topSpeedKmh = currentKmh

        // Scroll road & advance distance / score
        roadScrollOffset = (roadScrollOffset + dt * speedNorm * 2.15f) % 1f
        val metersThisFrame = dt * (currentKmh / 3.6) * 0.65
        distanceAccum += metersThisFrame
        val comboMult = (1 + comboCount / 2).coerceAtMost(5)
        scoreAccum += metersThisFrame * (if (nitroActive) 2.2 else 1.2) * comboMult

        // Player lateral steering
        val prevX = playerX
        val lateralSpeed = 0.78f * car.steerAgility
        val drag = targetDragX
        if (drag != null) {
            val diff = drag - playerX
            val stepX = diff * (dt * 12f * car.steerAgility)
            playerX = (playerX + stepX).coerceIn(0.08f, 0.92f)
            val targetTilt = (diff * 95f).coerceIn(-20f, 20f)
            playerTiltDegrees += (targetTilt - playerTiltDegrees) * (dt * 14f)
        } else {
            playerX = (playerX + steerDirection * lateralSpeed * dt).coerceIn(0.08f, 0.92f)
            val targetTilt = steerDirection * 18f
            playerTiltDegrees += (targetTilt - playerTiltDegrees) * (dt * 12f)
        }

        // Tire skid marks on hard lateral swerves
        skidCooldown -= dt
        if (abs(playerX - prevX) / dt > 0.38f && skidCooldown <= 0f) {
            skidCooldown = 0.03f
            skids.add(SkidSegment(playerX - 0.045f, PLAYER_Y + 0.04f, 0.55f))
            skids.add(SkidSegment(playerX + 0.045f, PLAYER_Y + 0.04f, 0.55f))
        }
        val skidIter = skids.iterator()
        while (skidIter.hasNext()) {
            val s = skidIter.next()
            s.yNorm += dt * speedNorm * 1.4f
            s.alpha -= dt * 1.2f
            if (s.alpha <= 0f || s.yNorm > 1.1f) skidIter.remove()
        }

        // Spawn traffic waves (always leaving >= 1 open lane)
        spawnTrafficCooldown -= dt
        if (spawnTrafficCooldown <= 0f) {
            spawnTrafficWave(difficultyScale)
            val minGap = (0.42f / difficultyScale).coerceAtLeast(0.24f)
            spawnTrafficCooldown = minGap + Random.nextFloat() * 0.42f
        }

        // Spawn coins & powerups
        spawnPickupCooldown -= dt
        if (spawnPickupCooldown <= 0f) {
            spawnPickups()
            spawnPickupCooldown = 0.65f + Random.nextFloat() * 0.75f
        }

        // Move traffic & check collisions / near-misses
        val obsIter = obstacles.iterator()
        while (obsIter.hasNext()) {
            val obs = obsIter.next()
            val relSpeed = (speedNorm - obs.kind.speedMultiplier * 0.52f).coerceAtLeast(0.18f)
            obs.yNorm += dt * relSpeed * 1.35f

            if (obs.yNorm > 1.25f) {
                obsIter.remove()
                continue
            }

            val dx = abs(playerX - obs.xNorm)
            val dy = abs(PLAYER_Y - obs.yNorm)
            val hitW = (PLAYER_W + obs.kind.widthNorm) * 0.41f
            val hitH = (PLAYER_H + obs.kind.heightNorm) * 0.42f

            if (dx < hitW && dy < hitH) {
                if (invulnTimer > 0f) {
                    continue
                }
                if (shieldTimer > 0f) {
                    shieldTimer = 0f
                    invulnTimer = 1.2f
                    screenShake = 0.45f
                    spawnBurst(obs.xNorm, obs.yNorm, Color(0xFF00E5FF), 18)
                    addCallout("SHIELD IMPACT!", playerX, PLAYER_Y - 0.1f, Color(0xFF00E5FF))
                    obsIter.remove()
                    onPowerUp()
                    continue
                } else {
                    phase = GamePhase.CRASHED
                    screenShake = 0.85f
                    spawnBurst(playerX, PLAYER_Y, Color(0xFFFF4D2E), 28)
                    spawnBurst(playerX, PLAYER_Y, Color(0xFFFFD147), 16)
                    onCrash()
                    break
                }
            }

            // Near-miss check
            if (!obs.nearMissAwarded && obs.yNorm > PLAYER_Y + PLAYER_H * 0.35f) {
                val nearW = (PLAYER_W + obs.kind.widthNorm) * 0.82f
                val nearH = (PLAYER_H + obs.kind.heightNorm) * 0.78f
                if (dx < nearW && dy < nearH && obs.kind != ObstacleKind.CONE_BARRIER) {
                    obs.nearMissAwarded = true
                    nearMissCount++
                    comboCount = (comboCount + 1).coerceAtMost(8)
                    comboTimer = 3.2f
                    val bonus = 60L * comboMult
                    scoreAccum += bonus
                    nitroFuel = (nitroFuel + 0.14f).coerceAtMost(1f)
                    addCallout("NEAR MISS +$bonus", playerX, PLAYER_Y - 0.11f, Color(0xFF10F0A0))
                    spawnBurst(
                        (playerX + obs.xNorm) / 2f,
                        PLAYER_Y,
                        Color(0xFF10F0A0),
                        8
                    )
                    onNearMiss()
                }
            }
        }

        // Move & collect pickups
        val pickIter = pickups.iterator()
        while (pickIter.hasNext()) {
            val item = pickIter.next()
            item.yNorm += dt * speedNorm * 1.30f

            // Magnet attraction for coins
            if (magnetTimer > 0f && item.kind == PickupKind.COIN) {
                val distSq = (playerX - item.xNorm) * (playerX - item.xNorm) +
                    (PLAYER_Y - item.yNorm) * (PLAYER_Y - item.yNorm)
                if (distSq < 0.22f) {
                    item.xNorm += (playerX - item.xNorm) * dt * 8.5f
                    item.yNorm += (PLAYER_Y - item.yNorm) * dt * 8.5f
                }
            }

            if (item.yNorm > 1.15f) {
                pickIter.remove()
                continue
            }

            val dx = abs(playerX - item.xNorm)
            val dy = abs(PLAYER_Y - item.yNorm)
            if (dx < PLAYER_W * 0.85f && dy < PLAYER_H * 0.78f) {
                when (item.kind) {
                    PickupKind.COIN -> {
                        coinsCollected += 1L
                        val pts = 25L * comboMult
                        scoreAccum += pts
                        addCallout("+$pts", item.xNorm, item.yNorm - 0.04f, Color(0xFFFFD147))
                        spawnBurst(item.xNorm, item.yNorm, Color(0xFFFFD147), 6)
                        onCoinCollected()
                    }
                    PickupKind.NITRO_CELL -> {
                        nitroFuel = (nitroFuel + 0.45f).coerceAtMost(1f)
                        scoreAccum += 50L
                        addCallout("NITRO +45%", item.xNorm, item.yNorm - 0.05f, Color(0xFF00E5FF))
                        spawnBurst(item.xNorm, item.yNorm, Color(0xFF00E5FF), 10)
                        onPowerUp()
                    }
                    PickupKind.SHIELD -> {
                        shieldTimer = 8.0f
                        scoreAccum += 50L
                        addCallout("ENERGY SHIELD", item.xNorm, item.yNorm - 0.05f, Color(0xFF10F0A0))
                        spawnBurst(item.xNorm, item.yNorm, Color(0xFF10F0A0), 10)
                        onPowerUp()
                    }
                    PickupKind.MAGNET -> {
                        magnetTimer = 7.5f
                        scoreAccum += 50L
                        addCallout("COIN MAGNET", item.xNorm, item.yNorm - 0.05f, Color(0xFFFF4D2E))
                        spawnBurst(item.xNorm, item.yNorm, Color(0xFFFF4D2E), 10)
                        onPowerUp()
                    }
                }
                pickIter.remove()
            }
        }

        updateParticlesAndCallouts(dt)
        return buildSnapshot(nitroActive = nitroActive, currentKmh = currentKmh)
    }

    private fun spawnTrafficWave(difficultyScale: Float) {
        val laneIndices = (0..3).shuffled()
        // Never spawn in more than 2 lanes simultaneously at low difficulty, max 3 at high difficulty (always >= 1 open lane)
        val count = if (difficultyScale > 1.35f && Random.nextFloat() < 0.35f) 2 else if (Random.nextFloat() < 0.45f) 2 else 1

        for (i in 0 until count) {
            val lane = laneIndices[i]
            // Avoid overlapping an already-near-top vehicle in the same lane
            val tooClose = obstacles.any { it.lane == lane && it.yNorm < 0.22f }
            if (tooClose) continue

            val roll = Random.nextFloat()
            val kind = when {
                roll < 0.14f -> ObstacleKind.CONE_BARRIER
                roll < 0.32f -> ObstacleKind.TRUCK
                roll < 0.48f -> ObstacleKind.POLICE
                roll < 0.72f -> ObstacleKind.MUSCLE
                else -> ObstacleKind.SEDAN
            }
            val color = when (kind) {
                ObstacleKind.POLICE -> Color(0xFF1A2238)
                ObstacleKind.TRUCK -> Color(0xFF3A4A63)
                ObstacleKind.CONE_BARRIER -> Color(0xFFFF6D2E)
                else -> trafficColors.random()
            }
            obstacles.add(
                TrafficObstacle(
                    id = nextEntityId++,
                    lane = lane,
                    xNorm = LANE_CENTERS[lane],
                    yNorm = -0.18f - i * 0.08f,
                    kind = kind,
                    color = color
                )
            )
        }
    }

    private fun spawnPickups() {
        val lane = Random.nextInt(4)
        val x = LANE_CENTERS[lane]
        val blocked = obstacles.any { it.lane == lane && it.yNorm < 0.15f }
        if (blocked) return

        val roll = Random.nextFloat()
        if (roll < 0.74f) {
            // Line of 3 coins
            for (c in 0..2) {
                pickups.add(
                    PickupItem(
                        id = nextEntityId++,
                        xNorm = x,
                        yNorm = -0.10f - c * 0.075f,
                        kind = PickupKind.COIN
                    )
                )
            }
        } else {
            val power = when {
                roll < 0.85f -> PickupKind.NITRO_CELL
                roll < 0.93f -> PickupKind.SHIELD
                else -> PickupKind.MAGNET
            }
            pickups.add(
                PickupItem(
                    id = nextEntityId++,
                    xNorm = x,
                    yNorm = -0.12f,
                    kind = power
                )
            )
        }
    }

    private fun spawnBurst(xNorm: Float, yNorm: Float, color: Color, count: Int) {
        repeat(count) {
            val angle = Random.nextFloat() * 6.283f
            val speed = 0.18f + Random.nextFloat() * 0.45f
            particles.add(
                SparkParticle(
                    xNorm = xNorm,
                    yNorm = yNorm,
                    vx = kotlin.math.cos(angle) * speed,
                    vy = kotlin.math.sin(angle) * speed,
                    life = 0.35f + Random.nextFloat() * 0.25f,
                    maxLife = 0.6f,
                    color = color
                )
            )
        }
    }

    private fun addCallout(text: String, xNorm: Float, yNorm: Float, color: Color) {
        callouts.add(
            FloatingCallout(
                id = nextEntityId++,
                text = text,
                xNorm = xNorm.coerceIn(0.18f, 0.82f),
                yNorm = yNorm,
                life = 0.85f,
                color = color
            )
        )
    }

    private fun updateParticlesAndCallouts(dt: Float) {
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.xNorm += p.vx * dt
            p.yNorm += p.vy * dt
            p.life -= dt
            if (p.life <= 0f) pIter.remove()
        }
        val cIter = callouts.iterator()
        while (cIter.hasNext()) {
            val c = cIter.next()
            c.yNorm -= dt * 0.10f
            c.life -= dt
            if (c.life <= 0f) cIter.remove()
        }
    }

    private fun buildSnapshot(nitroActive: Boolean, currentKmh: Int): RaceHudSnapshot =
        RaceHudSnapshot(
            phase = phase,
            countdownSeconds = lastCountdownTick,
            score = scoreAccum.toLong(),
            distanceMeters = distanceAccum.toLong(),
            speedKmh = currentKmh,
            topSpeedKmh = topSpeedKmh,
            coins = coinsCollected,
            nearMisses = nearMissCount,
            comboMultiplier = (1 + comboCount / 2).coerceAtMost(5),
            nitroFuel = nitroFuel,
            nitroActive = nitroActive,
            shieldRemainingSec = shieldTimer,
            magnetRemainingSec = magnetTimer,
            screenShake = screenShake
        )

    fun toRunSummary(): RunSummary = RunSummary(
        score = scoreAccum.toLong(),
        distanceMeters = distanceAccum.toLong(),
        coinsCollected = coinsCollected,
        topSpeedKmh = topSpeedKmh.toLong(),
        nearMisses = nearMissCount,
        carId = car.id,
        trackTheme = trackTheme
    )
}
