package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.game.DefaultAlacamData
import com.example.game.GameRepository
import com.example.game.GameTab
import com.example.game.GameViewModel
import com.example.game.MiniGameVenueRequest
import com.example.game.RoomGameType
import com.example.game.StreamState
import com.example.game.VehicleCatalog
import com.example.game.ui.minigames.MiniGameOverlay
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableSharedFlow

@Composable
fun AlacamGameApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var local3DPreview by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) local3DPreview = false
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        if (local3DPreview) {
            var offlineVenue by remember { mutableStateOf<MiniGameVenueRequest?>(null) }
            var offlineBalance by remember { mutableLongStateOf(25000L) }
            val offlineDeltas = remember { MutableSharedFlow<Triple<Long, String, String>>(extraBufferCapacity = 8) }

            BackHandler(enabled = offlineVenue == null) { local3DPreview = false }
            Box(modifier = Modifier.fillMaxSize()) {
                World3DGameScreen(
                    businesses = DefaultAlacamData.canonicalBusinesses,
                    worldPaused = offlineVenue != null,
                    offlineMiniGameDeltas = offlineDeltas,
                    onOpenMiniGames = { poiId, name, gameType, localBal ->
                        offlineBalance = localBal
                        offlineVenue = MiniGameVenueRequest(poiId, name.ifBlank { "55 Kıraathane" }, RoomGameType.fromRaw(gameType))
                    },
                    onExitLocalPreview = { local3DPreview = false }
                )
                val v = offlineVenue
                if (v != null) {
                    MiniGameOverlay(
                        venueName = v.venueName,
                        initialGame = v.initialGame,
                        walletBalance = offlineBalance,
                        onBuyIn = { _, gt, onResult ->
                            val fee = gt.buyIn.toLong()
                            if (offlineBalance >= fee) {
                                offlineBalance -= fee
                                offlineDeltas.tryEmit(Triple(-fee, "MINIGAME_BUYIN", "${gt.label} masa girişi"))
                                onResult(true)
                            } else {
                                onResult(false)
                            }
                        },
                        onPayout = { _, gt, payout, desc ->
                            offlineBalance += payout
                            offlineDeltas.tryEmit(Triple(payout, "MINIGAME_PAYOUT", desc.ifBlank { "${gt.label} kazancı" }))
                        },
                        onExit = { offlineVenue = null }
                    )
                }
            }
        } else {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onOpenLocal3D = { local3DPreview = true }
            )
        }
    } else {
        val uid = currentUser!!.uid
        val email = currentUser!!.email.orEmpty()
        key(uid) {
            GameShellHost(
                uid = uid,
                email = email,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun GameShellHost(
    uid: String,
    email: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: GameViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                GameViewModel(
                    currentUserId = uid,
                    repository = GameRepository(context)
                )
            }
        }
    )

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val localPlayer by viewModel.localPlayer.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val propertiesState by viewModel.propertiesState.collectAsStateWithLifecycle()
    val businessesState by viewModel.businessesState.collectAsStateWithLifecycle()
    val ledgerState by viewModel.ledgerState.collectAsStateWithLifecycle()
    val historyState by viewModel.nameHistoryState.collectAsStateWithLifecycle()
    val onlineState by viewModel.onlinePlayersState.collectAsStateWithLifecycle()
    val roomsState by viewModel.gameRoomsState.collectAsStateWithLifecycle()
    val miniGameVenue by viewModel.miniGameVenue.collectAsStateWithLifecycle()
    val activeZoneId by viewModel.activeZoneId.collectAsStateWithLifecycle()
    val activeRoomSession by viewModel.activeRoomSession.collectAsStateWithLifecycle()

    val profile = (profileState as? StreamState.Success)?.data
    val properties = (propertiesState as? StreamState.Success)?.data ?: DefaultAlacamData.canonicalProperties
    val businesses = (businessesState as? StreamState.Success)?.data ?: DefaultAlacamData.canonicalBusinesses
    val ledger = (ledgerState as? StreamState.Success)?.data ?: emptyList()
    val history = (historyState as? StreamState.Success)?.data ?: emptyList()
    val otherPlayers = (onlineState as? StreamState.Success)?.data ?: emptyList()
    val rooms = (roomsState as? StreamState.Success)?.data ?: emptyList()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = selectedTab != GameTab.WORLD) {
        viewModel.selectTab(GameTab.WORLD)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        GameTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon(selected),
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("game_nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        GameTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(tab.icon(selected), contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                when (selectedTab) {
                    GameTab.WORLD -> World3DGameScreen(
                        businesses = businesses,
                        properties = properties,
                        walletBalance = profile?.effectiveBalance ?: 25000L,
                        lastShiftTickMs = profile?.lastShiftTick?.toDate()?.time ?: 0L,
                        ownedVehicles = profile?.ownedVehicles?.takeIf { it.isNotEmpty() } ?: VehicleCatalog.STARTER_IDS,
                        activeVehicleId = profile?.activeVehicleId?.takeIf { it.isNotBlank() } ?: "sedan_red",
                        vehicleStates = profile?.vehicleStates?.takeIf { it.isNotEmpty() } ?: VehicleCatalog.defaultStates(),
                        currentUid = uid,
                        activeZoneId = activeZoneId,
                        remotePlayers = otherPlayers,
                        enableCloudBridge = true,
                        worldPaused = miniGameVenue != null,
                        singlePropertyUpdates = viewModel.singlePropertyUpdates,
                        toastMessages = viewModel.messages,
                        onBuyProperty = viewModel::buyProperty,
                        onRentProperty = viewModel::rentProperty,
                        onReleaseProperty = viewModel::releaseProperty,
                        onTriggerRentTick = viewModel::runRentTickNow,
                        onClaimJobReward = viewModel::claimJobReward,
                        onApplyJobPenalty = viewModel::applyJobPenalty,
                        onClaimBusinessShift = viewModel::claimBusinessShiftIncome,
                        onBuyVehicle = viewModel::buyVehicle,
                        onSelectActiveVehicle = viewModel::selectActiveVehicle,
                        onRefuelVehicle = viewModel::refuelVehicle,
                        onRepairVehicle = viewModel::repairVehicle,
                        onSyncVehicleCondition = viewModel::syncVehicleCondition,
                        onOpenMiniGames = { poiId, venueName, gameType, _ ->
                            viewModel.openMiniGameVenue(poiId, venueName, gameType)
                        }
                    )

                    GameTab.ROOMS -> MiniGamesScreen(
                        currentUid = uid,
                        rooms = rooms,
                        onCreateRoom = viewModel::createRoom,
                        onJoinRoom = viewModel::joinRoom,
                        onDeleteRoom = viewModel::deleteRoom,
                        onMiniGameWin = viewModel::recordMiniGameReward
                    )

                    GameTab.ECONOMY -> EconomyAdminScreen(
                        currentUid = uid,
                        isAdmin = viewModel.isAdmin,
                        profile = profile,
                        properties = properties,
                        businesses = businesses,
                        ledger = ledger,
                        nameHistory = history,
                        onBuyBusiness = viewModel::buyBusiness,
                        onPayRent = viewModel::payWeeklyRent,
                        onRenameBusiness = viewModel::renameBusiness,
                        onAdminUpdateProperty = viewModel::adminUpdateProperty
                    )

                    GameTab.PROFILE -> ProfileScreen(
                        email = email,
                        isAdmin = viewModel.isAdmin,
                        profile = profile,
                        onlineCount = otherPlayers.size + 1,
                        onSaveProfile = viewModel::updateProfile,
                        onSignedOut = onSignedOut
                    )
                }
            }
        }

        val activeVenue = miniGameVenue
        if (activeVenue != null) {
            MiniGameOverlay(
                venueName = activeVenue.venueName,
                initialGame = activeVenue.initialGame,
                walletBalance = profile?.effectiveBalance ?: 0L,
                activeRoomLabel = activeRoomSession?.roomId?.takeIf { it.isNotBlank() }?.let { "${activeRoomSession?.gameType?.label ?: ""} #$it".trim() },
                onBuyIn = { matchId, gt, onResult ->
                    viewModel.recordMiniGameBuyIn(matchId, gt, activeVenue.venueName, onResult)
                },
                onPayout = { matchId, gt, payout, desc ->
                    viewModel.recordMiniGamePayout(matchId, gt, payout, desc)
                },
                onExit = viewModel::closeMiniGameVenue
            )
        }
    }
}

private fun GameTab.icon(selected: Boolean): ImageVector = when (this) {
    GameTab.WORLD -> if (selected) Icons.Filled.Map else Icons.Outlined.Map
    GameTab.ROOMS -> if (selected) Icons.Filled.Casino else Icons.Outlined.Casino
    GameTab.ECONOMY -> if (selected) Icons.Filled.Storefront else Icons.Outlined.Storefront
    GameTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
}
