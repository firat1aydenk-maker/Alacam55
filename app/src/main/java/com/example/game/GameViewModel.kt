package com.example.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.random.Random

enum class GameTab(val route: String, val label: String) {
    WORLD("world", "Harita"),
    ROOMS("rooms", "Masalar"),
    ECONOMY("economy", "Mülk"),
    PROFILE("profile", "Profil")
}

sealed interface StreamState<out T> {
    data object Loading : StreamState<Nothing>
    data class Success<T>(val data: T) : StreamState<T>
    data class Error(val message: String) : StreamState<Nothing>
}

data class LocalPlayerState(
    val x: Float = DefaultAlacamData.SPAWN_X,
    val y: Float = DefaultAlacamData.SPAWN_Y,
    val headingDeg: Float = -90f,
    val inVehicle: Boolean = true,
    val nearbyPoiId: String? = null,
    val activeOrder: CourierOrder? = null
)

class GameViewModel(
    private val currentUserId: String,
    private val repository: GameRepository
) : ViewModel() {

    val isAdmin: Boolean = repository.isCurrentUserAdmin()

    private val _selectedTab = MutableStateFlow(GameTab.WORLD)
    val selectedTab: StateFlow<GameTab> = _selectedTab.asStateFlow()

    private val _localPlayer = MutableStateFlow(LocalPlayerState())
    val localPlayer: StateFlow<LocalPlayerState> = _localPlayer.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _miniGameVenue = MutableStateFlow<MiniGameVenueRequest?>(null)
    val miniGameVenue: StateFlow<MiniGameVenueRequest?> = _miniGameVenue.asStateFlow()

    private val _activeZoneId = MutableStateFlow(AlacamZones.zoneForWorld(DefaultAlacamData.SPAWN_X, DefaultAlacamData.SPAWN_Y))
    val activeZoneId: StateFlow<String> = _activeZoneId.asStateFlow()

    private val _activeRoomSession = MutableStateFlow<ActiveRoomSession?>(null)
    val activeRoomSession: StateFlow<ActiveRoomSession?> = _activeRoomSession.asStateFlow()

    // Emits ONLY the changed PropertyDoc so the 3D scene refreshes a single POI signboard
    private val _singlePropertyUpdates = MutableSharedFlow<PropertyDoc>(extraBufferCapacity = 16)
    val singlePropertyUpdates: SharedFlow<PropertyDoc> = _singlePropertyUpdates.asSharedFlow()

    val profileState: StateFlow<StreamState<UserProfile?>> = repository.observeProfile()
        .map<UserProfile?, StreamState<UserProfile?>> { StreamState.Success(it) }
        .catch { e -> emit(unwrapAndMapError(e, "Profil yüklenemedi")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    private val lastPropSnapshotMap = mutableMapOf<String, PropertyDoc>()

    val propertiesState: StateFlow<StreamState<List<PropertyDoc>>> = repository.observeProperties()
        .map<List<PropertyDoc>, StreamState<List<PropertyDoc>>> { list ->
            val resolved = list.ifEmpty { DefaultAlacamData.canonicalProperties }
            resolved.forEach { prop ->
                val prev = lastPropSnapshotMap[prop.id]
                if (prev != null && (
                        prev.effectiveNameVersion != prop.effectiveNameVersion ||
                            prev.displayName != prop.displayName ||
                            prev.category != prop.category ||
                            prev.salePrice != prop.salePrice ||
                            prev.weeklyRent != prop.weeklyRent ||
                            prev.isForSale != prop.isForSale ||
                            prev.isForRent != prop.isForRent ||
                            prev.ownerId != prop.ownerId ||
                            prev.tenantId != prop.tenantId
                        )
                ) {
                    _singlePropertyUpdates.tryEmit(prop)
                }
                lastPropSnapshotMap[prop.id] = prop
            }
            StreamState.Success(resolved)
        }
        .catch { e -> emit(unwrapAndMapError(e, "Mülkler yüklenemedi")) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            StreamState.Success(DefaultAlacamData.canonicalProperties)
        )

    val ledgerState: StateFlow<StreamState<List<LedgerEntry>>> = repository.observeLedger()
        .map<List<LedgerEntry>, StreamState<List<LedgerEntry>>> { StreamState.Success(it) }
        .catch { e -> emit(unwrapAndMapError(e, "Defter yüklenemedi")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    val businessesState: StateFlow<StreamState<List<BusinessPoi>>> = repository.observeBusinesses()
        .map<List<BusinessPoi>, StreamState<List<BusinessPoi>>> { list ->
            StreamState.Success(list.ifEmpty { DefaultAlacamData.canonicalBusinesses })
        }
        .catch { e -> emit(unwrapAndMapError(e, "Dükkanlar yüklenemedi")) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            StreamState.Success(DefaultAlacamData.canonicalBusinesses)
        )

    val nameHistoryState: StateFlow<StreamState<List<BusinessNameHistory>>> = repository.observeNameHistory()
        .map<List<BusinessNameHistory>, StreamState<List<BusinessNameHistory>>> { StreamState.Success(it) }
        .catch { e -> emit(unwrapAndMapError(e, "Tabela geçmişi yüklenemedi")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val onlinePlayersState: StateFlow<StreamState<List<PlayerPosition>>> = _activeZoneId
        .flatMapLatest { zone ->
            val p = _localPlayer.value
            repository.subscribeZonePresence(
                zoneId = zone,
                centerX = p.x,
                centerY = p.y
            )
        }
        .map<List<PlayerPosition>, StreamState<List<PlayerPosition>>> { list ->
            StreamState.Success(list.filter { it.userId != currentUserId })
        }
        .catch { e -> emit(unwrapAndMapError(e, "Oyuncular yüklenemedi")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Success(emptyList()))

    val gameRoomsState: StateFlow<StreamState<List<GameRoom>>> = repository.observeGameRooms()
        .map<List<GameRoom>, StreamState<List<GameRoom>>> { StreamState.Success(it) }
        .catch { e -> emit(unwrapAndMapError(e, "Masalar yüklenemedi")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamState.Loading)

    private var lastSyncedX = DefaultAlacamData.SPAWN_X
    private var lastSyncedY = DefaultAlacamData.SPAWN_Y
    private var lastSyncMs = 0L
    private var orderTimerJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensurePlayerProfile()
            repository.seedCanonicalBusinessesIfMissing()
            repository.seedPropertiesIfMissing()
            repository.processWeeklyRentTick(forceTick = false)
                .onSuccess { msg -> if (!msg.isNullOrBlank()) _messages.tryEmit(msg) }
            syncPositionNow()
        }
    }

    fun selectTab(tab: GameTab) {
        _selectedTab.value = tab
    }

    fun toggleVehicle() {
        _localPlayer.update { it.copy(inVehicle = !it.inVehicle) }
    }

    fun buyProperty(propertyId: String) {
        val profile = (profileState.value as? StreamState.Success)?.data
        viewModelScope.launch {
            repository.buyPropertyTx(propertyId, profile?.displayName ?: "Alaçamlı55")
                .onSuccess { updated ->
                    _singlePropertyUpdates.tryEmit(updated)
                    _messages.tryEmit("${updated.displayName} satın alındı!")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Satın alma başarısız.")
                }
        }
    }

    fun rentProperty(propertyId: String) {
        val profile = (profileState.value as? StreamState.Success)?.data
        viewModelScope.launch {
            repository.rentPropertyTx(propertyId, profile?.displayName ?: "Alaçamlı55")
                .onSuccess { updated ->
                    _singlePropertyUpdates.tryEmit(updated)
                    _messages.tryEmit("${updated.displayName} 1 hafta kiralandı!")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Kiralama başarısız.")
                }
        }
    }

    fun releaseProperty(propertyId: String) {
        viewModelScope.launch {
            repository.releasePropertyTx(propertyId)
                .onSuccess { updated ->
                    _singlePropertyUpdates.tryEmit(updated)
                    _messages.tryEmit("${updated.displayName} bırakıldı.")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Mülk bırakılamadı.")
                }
        }
    }

    fun runRentTickNow() {
        viewModelScope.launch {
            repository.processWeeklyRentTick(forceTick = true)
                .onSuccess { msg ->
                    if (!msg.isNullOrBlank()) _messages.tryEmit(msg)
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Kira hesaplanamadı.")
                }
        }
    }

    fun claimJobReward(jobId: String, jobType: String, reward: Long, bonus: Long, description: String) {
        viewModelScope.launch {
            repository.claimJobRewardTx(jobId, jobType, reward, bonus, description)
                .onSuccess { paid ->
                    val bonusTxt = if (bonus > 0L) " (+₺$bonus bonus)" else ""
                    _messages.tryEmit("Görev tamamlandı! +₺$paid$bonusTxt")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Görev ödülü kaydedilemedi.")
                }
        }
    }

    fun applyJobPenalty(jobId: String, jobType: String, penalty: Long, description: String) {
        viewModelScope.launch {
            repository.applyJobPenaltyTx(jobId, jobType, penalty, description)
                .onSuccess { deducted ->
                    _messages.tryEmit("Görev kapatıldı: -₺$deducted ceza")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Ceza kaydedilemedi.")
                }
        }
    }

    fun claimBusinessShiftIncome() {
        viewModelScope.launch {
            repository.claimBusinessShiftIncomeTx()
                .onSuccess { msg -> _messages.tryEmit(msg) }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "İş başı geliri alınamadı.") }
        }
    }

    fun buyVehicle(vehicleId: String, txId: String) {
        viewModelScope.launch {
            repository.buyVehicleTx(vehicleId, txId)
                .onSuccess { msg -> _messages.tryEmit(msg) }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "Araç alınamadı.") }
        }
    }

    fun selectActiveVehicle(vehicleId: String) {
        viewModelScope.launch {
            repository.setActiveVehicleTx(vehicleId)
                .onSuccess { msg -> _messages.tryEmit(msg) }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "Araç değiştirilemedi.") }
        }
    }

    fun refuelVehicle(vehicleId: String, currentFuel: Int, txId: String) {
        viewModelScope.launch {
            repository.refuelVehicleTx(vehicleId, currentFuel, txId)
                .onSuccess { msg -> _messages.tryEmit(msg) }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "Yakıt alınamadı.") }
        }
    }

    fun repairVehicle(vehicleId: String, currentDamage: Int, txId: String) {
        viewModelScope.launch {
            repository.repairVehicleTx(vehicleId, currentDamage, txId)
                .onSuccess { msg -> _messages.tryEmit(msg) }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "Tamir yapılamadı.") }
        }
    }

    fun syncVehicleCondition(vehicleId: String, fuel: Int, damage: Int) {
        viewModelScope.launch {
            repository.syncVehicleCondition(vehicleId, fuel, damage)
        }
    }

    fun movePlayerByJoystick(dirX: Float, dirY: Float, dtSeconds: Float) {
        if (hypot(dirX, dirY) < 0.08f) return
        val profile = (profileState.value as? StreamState.Success)?.data
        val vehicle = VehicleType.fromRaw(profile?.vehicleType ?: VehicleType.SEDAN_RED.name)
        val state = _localPlayer.value
        val speed = if (state.inVehicle) vehicle.speed else 95f

        val nextX = (state.x + dirX * speed * dtSeconds).coerceIn(55f, DefaultAlacamData.WORLD_WIDTH - 55f)
        val nextY = (state.y + dirY * speed * dtSeconds).coerceIn(135f, DefaultAlacamData.WORLD_HEIGHT - 55f)
        val heading = Math.toDegrees(atan2(dirY.toDouble(), dirX.toDouble())).toFloat()

        val businesses = (businessesState.value as? StreamState.Success)?.data
            ?: DefaultAlacamData.canonicalBusinesses
        val nearby = businesses.minByOrNull { hypot(it.posX.toFloat() - nextX, it.posY.toFloat() - nextY) }
            ?.takeIf { hypot(it.posX.toFloat() - nextX, it.posY.toFloat() - nextY) < 105f }
            ?.id

        _localPlayer.update {
            it.copy(x = nextX, y = nextY, headingDeg = heading, nearbyPoiId = nearby)
        }

        val nextZone = AlacamZones.zoneForWorld(nextX, nextY)
        val zoneChanged = nextZone != _activeZoneId.value
        if (zoneChanged) _activeZoneId.value = nextZone

        val now = System.currentTimeMillis()
        if (zoneChanged || (now - lastSyncMs >= 2600L && hypot(nextX - lastSyncedX, nextY - lastSyncedY) >= 18f)) {
            lastSyncMs = now
            lastSyncedX = nextX
            lastSyncedY = nextY
            viewModelScope.launch {
                repository.publishPosition(
                    x = nextX,
                    y = nextY,
                    headingDeg = heading,
                    vehicle = vehicle,
                    displayName = profile?.displayName ?: "Alaçamlı55",
                    zoneId = nextZone,
                    roomId = _activeRoomSession.value?.roomId.orEmpty(),
                    force = zoneChanged
                )
            }
        }
    }

    private fun syncPositionNow(roomIdOverride: String? = null, force: Boolean = true) {
        val state = _localPlayer.value
        val profile = (profileState.value as? StreamState.Success)?.data
        val vehicle = VehicleType.fromRaw(profile?.vehicleType ?: VehicleType.SEDAN_RED.name)
        val zone = AlacamZones.zoneForWorld(state.x, state.y)
        _activeZoneId.value = zone
        lastSyncMs = System.currentTimeMillis()
        lastSyncedX = state.x
        lastSyncedY = state.y
        viewModelScope.launch {
            repository.publishPosition(
                x = state.x,
                y = state.y,
                headingDeg = state.headingDeg,
                vehicle = vehicle,
                displayName = profile?.displayName ?: "Alaçamlı55",
                zoneId = zone,
                roomId = roomIdOverride ?: _activeRoomSession.value?.roomId.orEmpty(),
                force = force
            )
        }
    }

    fun startCourierMission() {
        val businesses = (businessesState.value as? StreamState.Success)?.data
            ?: DefaultAlacamData.canonicalBusinesses
        val targets = businesses.filter { it.id != DefaultAlacamData.PIDE_PICKUP_POI_ID }
        val target = targets[Random.nextInt(targets.size)]
        val reward = (450 + Random.nextInt(5) * 100).toLong()
        val order = CourierOrder(
            orderId = UUID.randomUUID().toString().take(8),
            fromPoiName = "Sahil Pide & Fırın",
            targetPoiId = target.id,
            targetPoiName = target.displayName,
            targetX = target.posX.toFloat(),
            targetY = target.posY.toFloat(),
            rewardTry = reward,
            maxSeconds = 45f,
            remainingSeconds = 45f
        )
        _localPlayer.update { it.copy(activeOrder = order) }
        _messages.tryEmit("Sıcak pide alındı! ${target.displayName} noktasına götür (+₺$reward)")

        orderTimerJob?.cancel()
        orderTimerJob = viewModelScope.launch {
            while (true) {
                delay(250L)
                val curr = _localPlayer.value.activeOrder ?: break
                val nextSec = curr.remainingSeconds - 0.25f
                if (nextSec <= 0f) {
                    _localPlayer.update { it.copy(activeOrder = null) }
                    _messages.tryEmit("Pide soğudu! Yeni sipariş alabilirsin.")
                    break
                } else {
                    _localPlayer.update { it.copy(activeOrder = curr.copy(remainingSeconds = nextSec)) }
                }
            }
        }
    }

    fun completeCourierIfNearby() {
        val state = _localPlayer.value
        val order = state.activeOrder ?: return
        val dist = hypot(order.targetX - state.x, order.targetY - state.y)
        if (dist > 110f) {
            _messages.tryEmit("${order.targetPoiName} noktasına biraz daha yaklaş (${dist.toInt()}m)")
            return
        }
        orderTimerJob?.cancel()
        val tipBonus = if (order.remainingSeconds > 20f) 200L else 0L
        val total = order.rewardTry + tipBonus
        _localPlayer.update { it.copy(activeOrder = null) }
        viewModelScope.launch {
            repository.recordBalanceDelta(
                deltaAmount = total,
                txType = "DELIVERY",
                description = "${order.targetPoiName} sıcak pide teslimi",
                incrementDelivery = true
            ).onSuccess {
                val msg = if (tipBonus > 0) "Teslim edildi! +₺${order.rewardTry} (+₺$tipBonus sıcak bahşiş)" else "Teslim edildi! +₺$total"
                _messages.tryEmit(msg)
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Teslimat kaydedilemedi.")
            }
        }
    }

    fun buyBusiness(poi: BusinessPoi) {
        val profile = (profileState.value as? StreamState.Success)?.data
        viewModelScope.launch {
            repository.buyBusiness(poi, profile?.displayName ?: "Alaçamlı55")
                .onSuccess {
                    _messages.tryEmit("${poi.displayName} satın alındı! Artık tabelasını değiştirebilirsin.")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Satın alma başarısız.")
                }
        }
    }

    fun payWeeklyRent(poi: BusinessPoi) {
        viewModelScope.launch {
            repository.recordBalanceDelta(
                deltaAmount = -poi.weeklyRent,
                txType = "RENT",
                description = "${poi.displayName} haftalık kira"
            ).onSuccess {
                _messages.tryEmit("${poi.displayName} haftalık kirası ödendi (-₺${poi.weeklyRent})")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Kira ödenemedi.")
            }
        }
    }

    fun renameBusiness(poi: BusinessPoi, newName: String, reason: String) {
        val profile = (profileState.value as? StreamState.Success)?.data
        viewModelScope.launch {
            repository.renameBusiness(
                poi = poi,
                newName = newName,
                reason = reason,
                actorName = profile?.displayName ?: "Admin"
            ).onSuccess {
                _messages.tryEmit("Tabela güncellendi! v${poi.nameVersion + 1} canlı yayında.")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Tabela değiştirilemedi.")
            }
        }
    }

    fun adminUpdateProperty(
        property: PropertyDoc,
        newDisplayName: String,
        newCategory: String,
        newSalePrice: Long,
        newWeeklyRent: Long,
        isForSale: Boolean,
        isForRent: Boolean,
        reason: String
    ) {
        val profile = (profileState.value as? StreamState.Success)?.data
        viewModelScope.launch {
            repository.adminUpdatePropertyTx(
                property = property,
                newDisplayName = newDisplayName,
                newCategory = newCategory,
                newSalePrice = newSalePrice,
                newWeeklyRent = newWeeklyRent,
                isForSale = isForSale,
                isForRent = isForRent,
                reason = reason,
                actorName = profile?.displayName ?: "Admin"
            ).onSuccess { updated ->
                _singlePropertyUpdates.tryEmit(updated)
                _messages.tryEmit("${updated.displayName} güncellendi (v${updated.effectiveNameVersion}).")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Admin güncellemesi başarısız.")
            }
        }
    }

    fun openMiniGameVenue(poiId: String, venueName: String, gameTypeRaw: String, roomId: String? = null) {
        val game = RoomGameType.fromRaw(gameTypeRaw)
        val cleanVenue = venueName.ifBlank { "55 Kıraathane" }
        _miniGameVenue.value = MiniGameVenueRequest(
            poiId = poiId,
            venueName = cleanVenue,
            initialGame = game,
            roomId = roomId
        )
        if (!roomId.isNullOrBlank()) {
            _activeRoomSession.value = ActiveRoomSession(
                roomId = roomId,
                poiId = poiId,
                venueName = cleanVenue,
                gameType = game
            )
            syncPositionNow(roomIdOverride = roomId, force = true)
        }
    }

    fun closeMiniGameVenue() {
        val prevRoom = _activeRoomSession.value?.roomId
        val profile = (profileState.value as? StreamState.Success)?.data
        _miniGameVenue.value = null
        _activeRoomSession.value = null
        if (!prevRoom.isNullOrBlank()) {
            viewModelScope.launch {
                repository.switchGameRoom(prevRoom, null, profile?.displayName ?: "Alaçamlı55")
            }
            syncPositionNow(roomIdOverride = "", force = true)
        }
    }

    fun recordMiniGameBuyIn(matchId: String, gameType: RoomGameType, venueName: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            repository.recordMiniGameBuyInTx(matchId, gameType, gameType.buyIn.toLong(), venueName)
                .onSuccess { fee ->
                    if (fee > 0L) _messages.tryEmit("${gameType.label} masasına oturuldu (-₺$fee).")
                    onResult(true)
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Masa giriş ücreti alınamadı.")
                    onResult(false)
                }
        }
    }

    fun recordMiniGamePayout(matchId: String, gameType: RoomGameType, payout: Long, @Suppress("UNUSED_PARAMETER") description: String) {
        viewModelScope.launch {
            repository.submitMiniGameResult(
                matchId = matchId,
                gameType = gameType,
                buyIn = gameType.buyIn.toLong(),
                payout = payout
            )
                .onSuccess { paid ->
                    if (paid > 0L) _messages.tryEmit("${gameType.label} sunucu onaylı kazanç: +₺$paid")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Sunucu doğrulaması reddetti (Cloud Functions kurulu olduğundan emin olun).")
                }
        }
    }

    fun recordMiniGameReward(gameLabel: String, reward: Long) {
        viewModelScope.launch {
            repository.recordBalanceDelta(
                deltaAmount = reward,
                txType = "MINIGAME_WIN",
                description = "$gameLabel masa kazancı"
            ).onSuccess {
                _messages.tryEmit("Tebrikler! $gameLabel +₺$reward cüzdana eklendi.")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Ödül kaydedilemedi.")
            }
        }
    }

    fun createRoom(gameType: RoomGameType) {
        val profile = (profileState.value as? StreamState.Success)?.data
        viewModelScope.launch {
            repository.createGameRoom(gameType, profile?.displayName ?: "Alaçamlı55")
                .onSuccess {
                    _messages.tryEmit("${gameType.label} masası açıldı!")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Masa açılamadı.")
                }
        }
    }

    fun joinRoom(room: GameRoom) {
        val profile = (profileState.value as? StreamState.Success)?.data
        val prevRoomId = _activeRoomSession.value?.roomId
        val gameType = RoomGameType.fromRaw(room.gameType)
        viewModelScope.launch {
            repository.switchGameRoom(prevRoomId, room, profile?.displayName ?: "Alaçamlı55")
                .onSuccess {
                    openMiniGameVenue(
                        poiId = room.poiId,
                        venueName = room.roomTitle,
                        gameTypeRaw = gameType.name,
                        roomId = room.id
                    )
                    _messages.tryEmit("${room.roomTitle} masasına oturdun!")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Masaya oturulamadı.")
                }
        }
    }

    fun deleteRoom(roomId: String) {
        viewModelScope.launch {
            repository.deleteGameRoom(roomId)
                .onSuccess { _messages.tryEmit("Masa kapatıldı.") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "Masa kapatılamadı.") }
        }
    }

    fun updateProfile(vehicle: VehicleType, displayName: String) {
        viewModelScope.launch {
            repository.updateVehicleAndName(vehicle, displayName)
                .onSuccess {
                    _messages.tryEmit("Profil & araç güncellendi: ${vehicle.label}")
                    syncPositionNow()
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Profil güncellenemedi.")
                }
        }
    }

    fun currentUid(): String = currentUserId

    private fun unwrapAndMapError(error: Throwable, fallback: String): StreamState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        return StreamState.Error(root.localizedMessage ?: fallback)
    }
}
