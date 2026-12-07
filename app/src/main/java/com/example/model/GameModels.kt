package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TrackTheme(
    val displayName: String,
    val subtitle: String,
    val asphaltTop: Color,
    val asphaltBottom: Color,
    val shoulderColor: Color,
    val laneGlowColor: Color,
    val accentColor: Color
) {
    MIDNIGHT_COAST(
        displayName = "Midnight Coast",
        subtitle = "Wet coastal expressway • Cyan neon",
        asphaltTop = Color(0xFF0C1220),
        asphaltBottom = Color(0xFF141E30),
        shoulderColor = Color(0xFF071926),
        laneGlowColor = Color(0xFF00E5FF),
        accentColor = Color(0xFF00E5FF)
    ),
    NEON_METRO(
        displayName = "Neon Metro",
        subtitle = "Downtown viaduct • Violet overdrive",
        asphaltTop = Color(0xFF120C22),
        asphaltBottom = Color(0xFF1C1433),
        shoulderColor = Color(0xFF140A24),
        laneGlowColor = Color(0xFFB56BFF),
        accentColor = Color(0xFFFF4D2E)
    ),
    SUNSET_CANYON(
        displayName = "Sunset Canyon",
        subtitle = "Desert highway • Amber heatwave",
        asphaltTop = Color(0xFF1C1116),
        asphaltBottom = Color(0xFF28171B),
        shoulderColor = Color(0xFF21100E),
        laneGlowColor = Color(0xFFFFD147),
        accentColor = Color(0xFFFF4D2E)
    );

    companion object {
        fun fromRaw(raw: String): TrackTheme =
            entries.firstOrNull { it.name == raw } ?: MIDNIGHT_COAST
    }
}

enum class ControlScheme(val label: String, val description: String) {
    TOUCH_ZONES("Tap & Hold Sides", "Tap or hold left/right half of screen to steer"),
    STEER_SLIDE("Direct Slide", "Drag finger smoothly anywhere across lanes");

    companion object {
        fun fromRaw(raw: String): ControlScheme =
            entries.firstOrNull { it.name == raw } ?: TOUCH_ZONES
    }
}

data class CarSpec(
    val id: String,
    val name: String,
    val classTag: String,
    val costCoins: Long,
    val topSpeedKmh: Int,
    val handlingRating: Float, // 0f..1f
    val nitroRegenRating: Float, // 0f..1f
    val primaryColor: Color,
    val stripeColor: Color,
    val nitroColor: Color,
    val speedFactor: Float,
    val steerAgility: Float,
    val nitroRechargeRate: Float
)

object CarCatalog {
    val cars: List<CarSpec> = listOf(
        CarSpec(
            id = "apex_gt",
            name = "Apex GT",
            classTag = "SPORT COUPE",
            costCoins = 0L,
            topSpeedKmh = 265,
            handlingRating = 0.72f,
            nitroRegenRating = 0.65f,
            primaryColor = Color(0xFFFF4D2E),
            stripeColor = Color(0xFF00E5FF),
            nitroColor = Color(0xFF00E5FF),
            speedFactor = 1.0f,
            steerAgility = 1.0f,
            nitroRechargeRate = 1.0f
        ),
        CarSpec(
            id = "cyan_viper",
            name = "Cyan Viper",
            classTag = "INTERCEPTOR",
            costCoins = 120L,
            topSpeedKmh = 295,
            handlingRating = 0.80f,
            nitroRegenRating = 0.85f,
            primaryColor = Color(0xFF00C2E8),
            stripeColor = Color(0xFFF3F6FC),
            nitroColor = Color(0xFF10F0A0),
            speedFactor = 1.08f,
            steerAgility = 1.10f,
            nitroRechargeRate = 1.25f
        ),
        CarSpec(
            id = "solar_drift",
            name = "Solar Drift",
            classTag = "WIDEBODY PRO",
            costCoins = 280L,
            topSpeedKmh = 320,
            handlingRating = 0.94f,
            nitroRegenRating = 0.78f,
            primaryColor = Color(0xFFFFD147),
            stripeColor = Color(0xFF121826),
            nitroColor = Color(0xFFFF6D2E),
            speedFactor = 1.15f,
            steerAgility = 1.26f,
            nitroRechargeRate = 1.15f
        ),
        CarSpec(
            id = "phantom_rs",
            name = "Phantom RS",
            classTag = "HYPER PROTOTYPE",
            costCoins = 500L,
            topSpeedKmh = 355,
            handlingRating = 0.96f,
            nitroRegenRating = 1.0f,
            primaryColor = Color(0xFF9E57FF),
            stripeColor = Color(0xFF00E5FF),
            nitroColor = Color(0xFF00E5FF),
            speedFactor = 1.24f,
            steerAgility = 1.32f,
            nitroRechargeRate = 1.45f
        )
    )

    fun byId(id: String): CarSpec = cars.firstOrNull { it.id == id } ?: cars.first()
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Apex Driver",
    val highScore: Long = 0L,
    val bestDistanceMeters: Long = 0L,
    val totalCoins: Long = 0L,
    val totalRuns: Long = 0L,
    val selectedCarId: String = "apex_gt",
    val unlockedCarIds: List<String> = listOf("apex_gt"),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RaceRun(
    @DocumentId val id: String = "",
    val score: Long = 0L,
    val distanceMeters: Long = 0L,
    val coinsCollected: Long = 0L,
    val topSpeedKmh: Long = 0L,
    val nearMisses: Long = 0L,
    val carId: String = "apex_gt",
    val trackTheme: String = TrackTheme.MIDNIGHT_COAST.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val driverName: String = "Apex Driver",
    val highScore: Long = 0L,
    val bestDistanceMeters: Long = 0L,
    val carId: String = "apex_gt",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class RunSummary(
    val score: Long,
    val distanceMeters: Long,
    val coinsCollected: Long,
    val topSpeedKmh: Long,
    val nearMisses: Long,
    val carId: String,
    val trackTheme: TrackTheme
)
