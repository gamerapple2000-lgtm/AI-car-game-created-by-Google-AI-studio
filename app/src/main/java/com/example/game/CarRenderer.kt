package com.example.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.model.CarSpec
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NitroMint
import kotlin.math.sin

@Composable
fun CarPreviewCanvas(
    car: CarSpec,
    modifier: Modifier = Modifier,
    showNitro: Boolean = true,
    tiltDegrees: Float = -12f
) {
    Canvas(modifier = modifier) {
        val carHeight = size.minDimension * 0.72f
        val carWidth = carHeight * 0.48f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawPlayerCar(
            center = center,
            carWidth = carWidth,
            carHeight = carHeight,
            car = car,
            tiltDegrees = tiltDegrees,
            nitroActive = showNitro,
            shieldActive = false,
            magnetActive = false,
            pulsePhase = 0.6f,
            drawHeadlights = false
        )
    }
}

fun DrawScope.drawPlayerCar(
    center: Offset,
    carWidth: Float,
    carHeight: Float,
    car: CarSpec,
    tiltDegrees: Float,
    nitroActive: Boolean,
    shieldActive: Boolean,
    magnetActive: Boolean,
    pulsePhase: Float,
    drawHeadlights: Boolean = true
) {
    rotate(degrees = tiltDegrees, pivot = center) {
        val left = center.x - carWidth / 2f
        val top = center.y - carHeight / 2f

        // Headlight beams projected ahead
        if (drawHeadlights) {
            val beamLength = carHeight * 2.1f
            val beamPathLeft = Path().apply {
                moveTo(left + carWidth * 0.22f, top + carHeight * 0.05f)
                lineTo(left - carWidth * 0.25f, top - beamLength)
                lineTo(left + carWidth * 0.42f, top - beamLength)
                close()
            }
            val beamPathRight = Path().apply {
                moveTo(left + carWidth * 0.78f, top + carHeight * 0.05f)
                lineTo(left + carWidth * 0.58f, top - beamLength)
                lineTo(left + carWidth * 1.25f, top - beamLength)
                close()
            }
            val beamBrush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color(0x44E0FAFF)),
                startY = top - beamLength,
                endY = top + carHeight * 0.05f
            )
            drawPath(beamPathLeft, brush = beamBrush)
            drawPath(beamPathRight, brush = beamBrush)
        }

        // Nitro exhaust plumes
        if (nitroActive) {
            val flameLen = carHeight * (0.55f + 0.22f * sin(pulsePhase * 18f))
            val exhaustOffsets = listOf(0.30f, 0.70f)
            for (ex in exhaustOffsets) {
                val exX = left + carWidth * ex
                val exY = top + carHeight * 0.98f
                val flamePath = Path().apply {
                    moveTo(exX - carWidth * 0.09f, exY)
                    lineTo(exX, exY + flameLen)
                    lineTo(exX + carWidth * 0.09f, exY)
                    close()
                }
                drawPath(
                    path = flamePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White, car.nitroColor, Color.Transparent),
                        startY = exY,
                        endY = exY + flameLen
                    )
                )
            }
        }

        // Soft underglow shadow
        drawRoundRect(
            color = Color(0x66000000),
            topLeft = Offset(left - carWidth * 0.06f, top + carHeight * 0.04f),
            size = Size(carWidth * 1.12f, carHeight * 1.02f),
            cornerRadius = CornerRadius(carWidth * 0.28f)
        )

        // Four tires
        val tireW = carWidth * 0.14f
        val tireH = carHeight * 0.22f
        val tireColor = Color(0xFF0A0D12)
        drawRoundRect(tireColor, Offset(left - tireW * 0.35f, top + carHeight * 0.14f), Size(tireW, tireH), CornerRadius(4f))
        drawRoundRect(tireColor, Offset(left + carWidth - tireW * 0.65f, top + carHeight * 0.14f), Size(tireW, tireH), CornerRadius(4f))
        drawRoundRect(tireColor, Offset(left - tireW * 0.35f, top + carHeight * 0.65f), Size(tireW, tireH), CornerRadius(4f))
        drawRoundRect(tireColor, Offset(left + carWidth - tireW * 0.65f, top + carHeight * 0.65f), Size(tireW, tireH), CornerRadius(4f))

        // Main aerodynamic chassis
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(car.primaryColor, car.primaryColor.copy(alpha = 0.82f)),
                startY = top,
                endY = top + carHeight
            ),
            topLeft = Offset(left, top),
            size = Size(carWidth, carHeight),
            cornerRadius = CornerRadius(carWidth * 0.30f)
        )

        // Twin racing stripes
        val stripeW = carWidth * 0.11f
        drawRect(
            color = car.stripeColor,
            topLeft = Offset(center.x - stripeW * 1.35f, top + carHeight * 0.04f),
            size = Size(stripeW, carHeight * 0.92f)
        )
        drawRect(
            color = car.stripeColor,
            topLeft = Offset(center.x + stripeW * 0.35f, top + carHeight * 0.04f),
            size = Size(stripeW, carHeight * 0.92f)
        )

        // Windshield & cabin glass
        val cabinPath = Path().apply {
            moveTo(left + carWidth * 0.20f, top + carHeight * 0.29f)
            lineTo(left + carWidth * 0.80f, top + carHeight * 0.29f)
            lineTo(left + carWidth * 0.72f, top + carHeight * 0.62f)
            lineTo(left + carWidth * 0.28f, top + carHeight * 0.62f)
            close()
        }
        drawPath(
            path = cabinPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF284366), Color(0xFF0A111D)),
                startY = top + carHeight * 0.29f,
                endY = top + carHeight * 0.62f
            )
        )

        // Roof panel
        drawRoundRect(
            color = car.primaryColor.copy(alpha = 0.95f),
            topLeft = Offset(left + carWidth * 0.26f, top + carHeight * 0.43f),
            size = Size(carWidth * 0.48f, carHeight * 0.20f),
            cornerRadius = CornerRadius(carWidth * 0.10f)
        )

        // Rear spoiler wing
        drawRoundRect(
            color = Color(0xFF0D121D),
            topLeft = Offset(left + carWidth * 0.06f, top + carHeight * 0.86f),
            size = Size(carWidth * 0.88f, carHeight * 0.09f),
            cornerRadius = CornerRadius(4f)
        )

        // Glowing headlights & tail lights
        drawRoundRect(
            color = Color(0xFFE0FCFF),
            topLeft = Offset(left + carWidth * 0.14f, top + carHeight * 0.03f),
            size = Size(carWidth * 0.18f, carHeight * 0.06f),
            cornerRadius = CornerRadius(4f)
        )
        drawRoundRect(
            color = Color(0xFFE0FCFF),
            topLeft = Offset(left + carWidth * 0.68f, top + carHeight * 0.03f),
            size = Size(carWidth * 0.18f, carHeight * 0.06f),
            cornerRadius = CornerRadius(4f)
        )
        drawRoundRect(
            color = CrimsonAlert,
            topLeft = Offset(left + carWidth * 0.15f, top + carHeight * 0.92f),
            size = Size(carWidth * 0.22f, carHeight * 0.04f),
            cornerRadius = CornerRadius(3f)
        )
        drawRoundRect(
            color = CrimsonAlert,
            topLeft = Offset(left + carWidth * 0.63f, top + carHeight * 0.92f),
            size = Size(carWidth * 0.22f, carHeight * 0.04f),
            cornerRadius = CornerRadius(3f)
        )
    }

    // Active Energy Shield ring
    if (shieldActive) {
        val radius = carHeight * (0.64f + 0.03f * sin(pulsePhase * 8f))
        drawCircle(
            color = ElectricCyan.copy(alpha = 0.22f),
            radius = radius,
            center = center
        )
        drawCircle(
            color = ElectricCyan,
            radius = radius,
            center = center,
            style = Stroke(width = 3.5f)
        )
    }

    // Active Magnet pulse ring
    if (magnetActive) {
        val radius = carHeight * (0.74f + 0.06f * sin(pulsePhase * 6f))
        drawCircle(
            color = ChampionshipGold.copy(alpha = 0.55f),
            radius = radius,
            center = center,
            style = Stroke(width = 2.5f)
        )
    }
}

fun DrawScope.drawTrafficObstacle(
    center: Offset,
    width: Float,
    height: Float,
    kind: ObstacleKind,
    bodyColor: Color,
    pulsePhase: Float
) {
    val left = center.x - width / 2f
    val top = center.y - height / 2f

    if (kind == ObstacleKind.CONE_BARRIER) {
        drawRoundRect(
            color = Color(0xFF1A1F2B),
            topLeft = Offset(left, top + height * 0.15f),
            size = Size(width, height * 0.7f),
            cornerRadius = CornerRadius(8f)
        )
        drawRoundRect(
            color = Color(0xFFFF6D2E),
            topLeft = Offset(left + width * 0.08f, top + height * 0.25f),
            size = Size(width * 0.24f, height * 0.5f),
            cornerRadius = CornerRadius(4f)
        )
        drawRoundRect(
            color = Color(0xFFFF6D2E),
            topLeft = Offset(left + width * 0.68f, top + height * 0.25f),
            size = Size(width * 0.24f, height * 0.5f),
            cornerRadius = CornerRadius(4f)
        )
        return
    }

    // Shadow
    drawRoundRect(
        color = Color(0x55000000),
        topLeft = Offset(left - 2f, top + 4f),
        size = Size(width + 4f, height),
        cornerRadius = CornerRadius(width * 0.22f)
    )

    // Chassis
    drawRoundRect(
        color = bodyColor,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(if (kind == ObstacleKind.TRUCK) 10f else width * 0.26f)
    )

    if (kind == ObstacleKind.TRUCK) {
        // Cargo trailer container lines
        drawRoundRect(
            color = Color(0xFFE6ECF5),
            topLeft = Offset(left + width * 0.09f, top + height * 0.06f),
            size = Size(width * 0.82f, height * 0.66f),
            cornerRadius = CornerRadius(6f)
        )
        drawRoundRect(
            color = Color(0xFF1F2B3E),
            topLeft = Offset(left + width * 0.12f, top + height * 0.76f),
            size = Size(width * 0.76f, height * 0.14f),
            cornerRadius = CornerRadius(4f)
        )
    } else {
        // Windshield
        drawRoundRect(
            color = Color(0xFF0E1624),
            topLeft = Offset(left + width * 0.18f, top + height * 0.28f),
            size = Size(width * 0.64f, height * 0.34f),
            cornerRadius = CornerRadius(6f)
        )
    }

    // Police lightbar strobe
    if (kind == ObstacleKind.POLICE) {
        val flashBlue = sin(pulsePhase * 16f) > 0f
        drawRoundRect(
            color = if (flashBlue) ElectricCyan else CrimsonAlert,
            topLeft = Offset(left + width * 0.18f, top + height * 0.44f),
            size = Size(width * 0.30f, height * 0.08f),
            cornerRadius = CornerRadius(3f)
        )
        drawRoundRect(
            color = if (flashBlue) CrimsonAlert else ElectricCyan,
            topLeft = Offset(left + width * 0.52f, top + height * 0.44f),
            size = Size(width * 0.30f, height * 0.08f),
            cornerRadius = CornerRadius(3f)
        )
    }

    // Rear tail lights glowing toward player
    drawRoundRect(
        color = CrimsonAlert,
        topLeft = Offset(left + width * 0.12f, top + height * 0.91f),
        size = Size(width * 0.20f, height * 0.05f),
        cornerRadius = CornerRadius(3f)
    )
    drawRoundRect(
        color = CrimsonAlert,
        topLeft = Offset(left + width * 0.68f, top + height * 0.91f),
        size = Size(width * 0.20f, height * 0.05f),
        cornerRadius = CornerRadius(3f)
    )
}

fun DrawScope.drawPickupItem(
    center: Offset,
    radius: Float,
    kind: PickupKind,
    pulsePhase: Float
) {
    val scale = 1f + 0.10f * sin(pulsePhase * 7f)
    val r = radius * scale
    when (kind) {
        PickupKind.COIN -> {
            drawCircle(color = ChampionshipGold.copy(alpha = 0.25f), radius = r * 1.45f, center = center)
            drawCircle(color = ChampionshipGold, radius = r, center = center)
            drawCircle(color = Color(0xFFFFF3B0), radius = r * 0.55f, center = center)
        }
        PickupKind.NITRO_CELL -> {
            drawCircle(color = ElectricCyan.copy(alpha = 0.25f), radius = r * 1.55f, center = center)
            drawRoundRect(
                color = ElectricCyan,
                topLeft = Offset(center.x - r * 0.72f, center.y - r * 0.95f),
                size = Size(r * 1.44f, r * 1.9f),
                cornerRadius = CornerRadius(r * 0.35f)
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(center.x - r * 0.32f, center.y - r * 0.45f),
                size = Size(r * 0.64f, r * 0.90f),
                cornerRadius = CornerRadius(r * 0.2f)
            )
        }
        PickupKind.SHIELD -> {
            drawCircle(color = NitroMint.copy(alpha = 0.28f), radius = r * 1.55f, center = center)
            drawCircle(color = NitroMint, radius = r, center = center, style = Stroke(width = 4f))
            drawCircle(color = Color.White, radius = r * 0.48f, center = center)
        }
        PickupKind.MAGNET -> {
            drawCircle(color = Color(0xFFFF4D2E).copy(alpha = 0.26f), radius = r * 1.55f, center = center)
            drawCircle(color = Color(0xFFFF4D2E), radius = r, center = center, style = Stroke(width = 4f))
            drawCircle(color = ChampionshipGold, radius = r * 0.45f, center = center)
        }
    }
}
