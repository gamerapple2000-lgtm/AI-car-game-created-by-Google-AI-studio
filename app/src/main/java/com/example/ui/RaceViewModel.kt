package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameRepository
import com.example.data.GameSettings
import com.example.data.SettingsPreferences
import com.example.model.ControlScheme
import com.example.model.LeaderboardEntry
import com.example.model.PlayerProfile
import com.example.model.RaceRun
import com.example.model.RunSummary
import com.example.model.TrackTheme
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RaceViewModel(
    private val repository: GameRepository,
    private val settingsPreferences: SettingsPreferences,
    private val currentUserId: String,
    private val driverDisplayName: String?
) : ViewModel() {

    private val _selectedTrack = MutableStateFlow(TrackTheme.MIDNIGHT_COAST)
    val selectedTrack: StateFlow<TrackTheme> = _selectedTrack.asStateFlow()

    private val _actionBanner = MutableStateFlow<String?>(null)
    val actionBanner: StateFlow<String?> = _actionBanner.asStateFlow()

    val settings: StateFlow<GameSettings> = settingsPreferences.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = GameSettings()
        )

    val profileState: StateFlow<UiState<PlayerProfile>> = repository.observePlayerProfile(currentUserId)
        .map<PlayerProfile?, UiState<PlayerProfile>> { profile ->
            UiState.Success(
                profile ?: PlayerProfile(
                    id = currentUserId,
                    userId = currentUserId,
                    displayName = driverDisplayName?.take(40)?.ifBlank { "Apex Driver" } ?: "Apex Driver"
                )
            )
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val runsState: StateFlow<UiState<List<RaceRun>>> = repository.observeRecentRuns(currentUserId)
        .map<List<RaceRun>, UiState<List<RaceRun>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing runs", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load recent runs"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing leaderboard", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load leaderboard"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensurePlayerProfile(currentUserId, driverDisplayName)
                .onFailure { err ->
                    _actionBanner.value = err.localizedMessage ?: "Could not initialize profile"
                }
        }
    }

    fun selectTrackTheme(theme: TrackTheme) {
        _selectedTrack.value = theme
    }

    fun clearBanner() {
        _actionBanner.value = null
    }

    fun onRunCompleted(summary: RunSummary) {
        viewModelScope.launch {
            repository.recordCompletedRun(
                userId = currentUserId,
                rawDisplayName = driverDisplayName,
                summary = summary
            ).onFailure { err ->
                _actionBanner.value = err.localizedMessage ?: "Failed to save run telemetry"
            }
        }
    }

    fun equipCar(carId: String) {
        viewModelScope.launch {
            repository.equipCar(currentUserId, carId)
                .onFailure { err ->
                    _actionBanner.value = err.localizedMessage ?: "Failed to equip car"
                }
        }
    }

    fun unlockAndEquipCar(carId: String) {
        viewModelScope.launch {
            repository.unlockAndEquipCar(currentUserId, carId)
                .onFailure { err ->
                    _actionBanner.value = err.localizedMessage ?: "Failed to unlock car"
                }
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsPreferences.setSoundEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsPreferences.setHapticsEnabled(enabled) }
    }

    fun setControlScheme(scheme: ControlScheme) {
        viewModelScope.launch { settingsPreferences.setControlScheme(scheme) }
    }

    private companion object {
        const val TAG = "RaceViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
