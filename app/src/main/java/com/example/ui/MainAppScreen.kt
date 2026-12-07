package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.audio.RaceSoundEngine
import com.example.data.GameRepository
import com.example.data.SettingsPreferences
import com.example.game.RaceScreen
import com.example.model.CarCatalog
import com.example.model.UiState
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianAsphalt
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    PADDOCK(R.string.nav_paddock, Icons.Filled.Home, Icons.Outlined.Home, "nav_paddock"),
    GARAGE(R.string.nav_garage, Icons.Filled.DirectionsCar, Icons.Outlined.DirectionsCar, "nav_garage"),
    RANKS(R.string.nav_ranks, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_ranks"),
    SETTINGS(R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
}

@Composable
fun MainAppScreen(
    currentUserId: String,
    driverDisplayName: String?,
    driverEmail: String?
) {
    val viewModel: RaceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RaceViewModel(
                    repository = GameRepository(db),
                    settingsPreferences = SettingsPreferences(app),
                    currentUserId = currentUserId,
                    driverDisplayName = driverDisplayName
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val runsState by viewModel.runsState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedTrack by viewModel.selectedTrack.collectAsStateWithLifecycle()
    val actionBanner by viewModel.actionBanner.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.PADDOCK) }
    var isRacing by remember { mutableStateOf(false) }
    val soundEngine = remember { RaceSoundEngine() }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionBanner) {
        val msg = actionBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    if (isRacing) {
        val profile = (profileState as? UiState.Success)?.data
        val car = CarCatalog.byId(profile?.selectedCarId ?: "apex_gt")
        RaceScreen(
            car = car,
            trackTheme = selectedTrack,
            settings = settings,
            previousBestScore = profile?.highScore ?: 0L,
            isPracticeMode = false,
            soundEngine = soundEngine,
            onRunCompleted = { summary -> viewModel.onRunCompleted(summary) },
            onExitRace = { isRacing = false }
        )
        return
    }

    // Back from secondary tabs returns to Paddock
    BackHandler(enabled = currentTab != AppTab.PADDOCK) {
        currentTab = AppTab.PADDOCK
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianAsphalt)
    ) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Scaffold(
                containerColor = ObsidianAsphalt,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = CarbonSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        TabContent(
                            tab = currentTab,
                            viewModel = viewModel,
                            profileState = profileState,
                            runsState = runsState,
                            leaderboardState = leaderboardState,
                            settings = settings,
                            selectedTrack = selectedTrack,
                            currentUserId = currentUserId,
                            driverDisplayName = driverDisplayName,
                            driverEmail = driverEmail,
                            onSelectTab = { currentTab = it },
                            onStartRace = { isRacing = true }
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = ObsidianAsphalt,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar(
                        containerColor = CarbonSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ObsidianAsphalt,
                                    indicatorColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    TabContent(
                        tab = currentTab,
                        viewModel = viewModel,
                        profileState = profileState,
                        runsState = runsState,
                        leaderboardState = leaderboardState,
                        settings = settings,
                        selectedTrack = selectedTrack,
                        currentUserId = currentUserId,
                        driverDisplayName = driverDisplayName,
                        driverEmail = driverEmail,
                        onSelectTab = { currentTab = it },
                        onStartRace = { isRacing = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    tab: AppTab,
    viewModel: RaceViewModel,
    profileState: UiState<com.example.model.PlayerProfile>,
    runsState: UiState<List<com.example.model.RaceRun>>,
    leaderboardState: UiState<List<com.example.model.LeaderboardEntry>>,
    settings: com.example.data.GameSettings,
    selectedTrack: com.example.model.TrackTheme,
    currentUserId: String,
    driverDisplayName: String?,
    driverEmail: String?,
    onSelectTab: (AppTab) -> Unit,
    onStartRace: () -> Unit
) {
    when (tab) {
        AppTab.PADDOCK -> PaddockScreen(
            profileState = profileState,
            runsState = runsState,
            selectedTrack = selectedTrack,
            onSelectTrack = viewModel::selectTrackTheme,
            onStartRace = onStartRace,
            onOpenGarage = { onSelectTab(AppTab.GARAGE) }
        )
        AppTab.GARAGE -> GarageScreen(
            profileState = profileState,
            onEquipCar = viewModel::equipCar,
            onUnlockCar = viewModel::unlockAndEquipCar
        )
        AppTab.RANKS -> LeaderboardScreen(
            leaderboardState = leaderboardState,
            currentUserId = currentUserId
        )
        AppTab.SETTINGS -> SettingsScreen(
            settings = settings,
            driverName = driverDisplayName?.takeIf { it.isNotBlank() } ?: "Apex Driver",
            driverEmail = driverEmail,
            onControlSchemeChange = viewModel::setControlScheme,
            onSoundToggle = viewModel::setSoundEnabled,
            onHapticsToggle = viewModel::setHapticsEnabled
        )
    }
}
