package com.example.game

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.functions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class GameRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Oyuna devam etmek için Google ile giriş yapın.")

    private fun currentDisplayName(): String {
        val raw = auth.currentUser?.displayName?.trim().orEmpty()
        return if (raw.isNotEmpty()) raw.take(32) else "Alaçamlı55"
    }

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(DefaultAlacamData.ADMIN_EMAIL, ignoreCase = true) &&
            user.isEmailVerified
    }

    suspend fun ensurePlayerProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to currentDisplayName(),
                    "walletBalance" to 25000L,
                    "balance" to 25000L,
                    "ownedProperties" to emptyList<String>(),
                    "rentedProperties" to emptyList<String>(),
                    "lastRentTick" to FieldValue.serverTimestamp(),
                    "lastShiftTick" to FieldValue.serverTimestamp(),
                    "ownedVehicles" to VehicleCatalog.STARTER_IDS,
                    "activeVehicleId" to "sedan_red",
                    "vehicleStates" to VehicleCatalog.defaultStates(),
                    "deliveriesCompleted" to 0L,
                    "totalEarned" to 0L,
                    "vehicleType" to VehicleType.SEDAN_RED.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(payload).await()
                val ledgerRef = userRef.collection("ledger").document("bonus_${uid.take(8)}")
                ledgerRef.set(
                    mapOf(
                        "userId" to uid,
                        "deltaAmount" to 25000L,
                        "txType" to "SIGNUP_BONUS",
                        "description" to "Alaçam 55 hoş geldin sermayesi",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (!snap.contains("balance") || !snap.contains("ownedProperties") || !snap.contains("rentedProperties") || !snap.contains("lastRentTick") || !snap.contains("ownedVehicles") || !snap.contains("activeVehicleId") || !snap.contains("vehicleStates")) {
                val bal = snap.getLong("walletBalance") ?: snap.getLong("balance") ?: 25000L
                val owned = (snap.get("ownedProperties") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val rented = (snap.get("rentedProperties") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val ownedVeh = (snap.get("ownedVehicles") as? List<*>)?.mapNotNull { it as? String }?.ifEmpty { VehicleCatalog.STARTER_IDS } ?: VehicleCatalog.STARTER_IDS
                val activeVeh = snap.getString("activeVehicleId")?.takeIf { it in VehicleCatalog.all.map { s -> s.id } } ?: "sedan_red"
                val patch = mutableMapOf<String, Any>(
                    "balance" to bal,
                    "ownedProperties" to owned,
                    "rentedProperties" to rented,
                    "ownedVehicles" to ownedVeh,
                    "activeVehicleId" to activeVeh,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!snap.contains("vehicleStates")) {
                    patch["vehicleStates"] = VehicleCatalog.defaultStates()
                }
                if (!snap.contains("lastRentTick")) {
                    patch["lastRentTick"] = FieldValue.serverTimestamp()
                }
                userRef.update(patch).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun seedCanonicalBusinessesIfMissing(): Result<Unit> {
        return try {
            requireUserId()
            val col = db.collection("businesses")
            for (poi in DefaultAlacamData.canonicalBusinesses) {
                val docRef = col.document(poi.id)
                val snap = docRef.get().await()
                if (!snap.exists()) {
                    docRef.set(
                        mapOf(
                            "displayName" to poi.displayName,
                            "category" to poi.category,
                            "street" to poi.street,
                            "nameVersion" to poi.nameVersion,
                            "posX" to poi.posX,
                            "posY" to poi.posY,
                            "themeBgHex" to poi.themeBgHex,
                            "themeFgHex" to poi.themeFgHex,
                            "weeklyRent" to poi.weeklyRent,
                            "buyPrice" to poi.buyPrice,
                            "ownerId" to "",
                            "ownerName" to "Belediye (Satılık)",
                            "interiorGame" to poi.interiorGame,
                            "active" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "businesses")
            Result.failure(e)
        }
    }

    suspend fun seedPropertiesIfMissing(): Result<Unit> {
        return try {
            requireUserId()
            val col = db.collection("properties")
            for (prop in DefaultAlacamData.canonicalProperties) {
                val docRef = col.document(prop.id)
                val snap = docRef.get().await()
                if (!snap.exists()) {
                    docRef.set(
                        mapOf(
                            "displayName" to prop.displayName,
                            "category" to prop.category,
                            "propertyType" to prop.propertyType,
                            "street" to prop.street,
                            "ownerId" to "",
                            "ownerName" to "Belediye (Satılık)",
                            "tenantId" to "",
                            "tenantName" to "",
                            "salePrice" to prop.salePrice,
                            "weeklyRent" to prop.weeklyRent,
                            "version" to prop.version,
                            "nameVersion" to prop.version,
                            "isForSale" to prop.isForSale,
                            "isForRent" to prop.isForRent,
                            "themeBgHex" to prop.themeBgHex,
                            "themeFgHex" to prop.themeFgHex,
                            "active" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "properties")
            Result.failure(e)
        }
    }

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = unwrapFirestoreException(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeProperties(): Flow<List<PropertyDoc>> = flow {
        val uid = requireUserId()
        val path = "properties"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap -> snap.toObjects(PropertyDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = unwrapFirestoreException(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLedger(): Flow<List<LedgerEntry>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/ledger"
        emitAll(
            db.collection("users").document(uid).collection("ledger")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snap -> snap.toObjects(LedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = unwrapFirestoreException(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBusinesses(): Flow<List<BusinessPoi>> = flow {
        val uid = requireUserId()
        val path = "businesses"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap -> snap.toObjects(BusinessPoi::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = unwrapFirestoreException(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNameHistory(): Flow<List<BusinessNameHistory>> = flow {
        val uid = requireUserId()
        val path = "businessNameHistory"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BusinessNameHistory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = unwrapFirestoreException(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePlayerPositions(): Flow<List<PlayerPosition>> =
        subscribeZonePresence(
            zoneId = AlacamZones.ZONE_MEYDAN,
            centerX = DefaultAlacamData.SPAWN_X,
            centerY = DefaultAlacamData.SPAWN_Y
        )

    /**
     * 500 CCU-ready shard/zone + AOI presence subscription.
     * Subscribes ONLY to players inside the active zone (bounded limit=25),
     * filters by Euclidean AOI distance, and drops stale positions older than staleTimeoutMs.
     */
    fun subscribeZonePresence(
        zoneId: String,
        centerX: Float,
        centerY: Float,
        aoiRadius: Float = AlacamZones.DEFAULT_AOI_RADIUS,
        staleTimeoutMs: Long = AlacamZones.STALE_TIMEOUT_MS
    ): Flow<List<PlayerPosition>> = flow {
        val uid = requireUserId()
        val safeZone = if (zoneId in AlacamZones.all) zoneId else AlacamZones.ZONE_MEYDAN
        val path = "playerPositions"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicVisible", true)
                .whereEqualTo("zoneId", safeZone)
                .limit(25)
                .snapshots()
                .map { snap ->
                    val nowMs = System.currentTimeMillis()
                    snap.toObjects(PlayerPosition::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { p ->
                            val updatedMs = p.updatedAt?.toDate()?.time ?: nowMs
                            val fresh = (nowMs - updatedMs) <= staleTimeoutMs
                            val dist = kotlin.math.hypot(p.posX - centerX.toDouble(), p.posY - centerY.toDouble())
                            fresh && dist <= aoiRadius.toDouble()
                        }
                }
                .catch { error ->
                    val fe = unwrapFirestoreException(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeGameRooms(): Flow<List<GameRoom>> = flow {
        val uid = requireUserId()
        val path = "gameRooms"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = unwrapFirestoreException(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    @Volatile private var lastPosPublishMs = 0L
    @Volatile private var lastPublishedZone = ""
    @Volatile private var lastPublishedRoom = ""

    suspend fun publishPosition(
        x: Float,
        y: Float,
        headingDeg: Float,
        vehicle: VehicleType,
        displayName: String,
        zoneId: String = AlacamZones.zoneForWorld(x, y),
        roomId: String = "",
        force: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeZone = if (zoneId in AlacamZones.all) zoneId else AlacamZones.ZONE_MEYDAN
        val safeRoom = roomId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(64)
        val nowMs = System.currentTimeMillis()
        val transitionChanged = safeZone != lastPublishedZone || safeRoom != lastPublishedRoom
        if (!force && !transitionChanged && (nowMs - lastPosPublishMs) < 1_800L) {
            return Result.success(Unit)
        }
        val path = "playerPositions/$uid"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "displayName" to displayName.ifBlank { currentDisplayName() }.take(32),
                "posX" to x.coerceIn(0f, DefaultAlacamData.WORLD_WIDTH).toDouble(),
                "posY" to y.coerceIn(0f, DefaultAlacamData.WORLD_HEIGHT).toDouble(),
                "headingDeg" to headingDeg.coerceIn(-360f, 360f).toDouble(),
                "vehicleType" to vehicle.name,
                "zoneId" to safeZone,
                "roomId" to safeRoom,
                "publicVisible" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload).await()
            lastPosPublishMs = nowMs
            lastPublishedZone = safeZone
            lastPublishedRoom = safeRoom
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordBalanceDelta(
        deltaAmount: Long,
        txType: String,
        description: String,
        incrementDelivery: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val userRef = db.collection("users").document(uid)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val currentBalance = snap.getLong("walletBalance") ?: snap.getLong("balance") ?: 0L
                val nextBalance = currentBalance + deltaAmount
                if (nextBalance < 0L) throw IllegalStateException("Yetersiz bakiye (₺$currentBalance).")

                val updates = mutableMapOf<String, Any>(
                    "walletBalance" to nextBalance,
                    "balance" to nextBalance,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (deltaAmount > 0L) {
                    updates["totalEarned"] = (snap.getLong("totalEarned") ?: 0L) + deltaAmount
                }
                if (incrementDelivery) {
                    updates["deliveriesCompleted"] = (snap.getLong("deliveriesCompleted") ?: 0L) + 1L
                }
                tx.update(userRef, updates)

                val entryId = "tx_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                val ledgerRef = userRef.collection("ledger").document(entryId)
                tx.set(
                    ledgerRef,
                    mapOf(
                        "userId" to uid,
                        "deltaAmount" to deltaAmount,
                        "txType" to txType,
                        "description" to description.take(75),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    /**
     * Atomic buy transaction against /properties/{propertyId} with optimistic `version + 1` check
     * to prevent double-purchase race conditions.
     */
    suspend fun buyPropertyTx(propertyId: String, buyerName: String): Result<PropertyDoc> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val cleanBuyer = buyerName.ifBlank { currentDisplayName() }.take(32)
        val userRef = db.collection("users").document(uid)
        val propRef = db.collection("properties").document(propertyId)
        return try {
            val updated = db.runTransaction { tx ->
                // All reads first
                val propSnap = tx.get(propRef)
                val userSnap = tx.get(userRef)

                if (!propSnap.exists()) throw IllegalStateException("Mülk bulunamadı.")
                val isForSale = propSnap.getBoolean("isForSale") ?: true
                if (!isForSale) {
                    throw IllegalStateException("Bu mülk şu anda satışa kapalı.")
                }
                val existingOwner = propSnap.getString("ownerId").orEmpty()
                if (existingOwner.isNotEmpty()) {
                    throw IllegalStateException("Bu mülk zaten satın alınmış.")
                }

                val salePrice = propSnap.getLong("salePrice") ?: 0L
                val version = propSnap.getLong("version") ?: 1L
                val displayName = propSnap.getString("displayName") ?: propertyId
                val bal = userSnap.getLong("walletBalance") ?: userSnap.getLong("balance") ?: 0L
                if (bal < salePrice) {
                    throw IllegalStateException("Yetersiz bakiye (₺$bal). Gereken: ₺$salePrice")
                }

                val ownedList = (userSnap.get("ownedProperties") as? List<*>)
                    ?.mapNotNull { it as? String }?.toMutableList() ?: mutableListOf()
                if (propertyId !in ownedList) ownedList.add(propertyId)

                val nextBalance = bal - salePrice
                val nextVersion = version + 1L

                // Writes
                tx.update(
                    propRef,
                    mapOf(
                        "ownerId" to uid,
                        "ownerName" to cleanBuyer,
                        "version" to nextVersion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to nextBalance,
                        "balance" to nextBalance,
                        "ownedProperties" to ownedList.take(30),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val entryId = "buy_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                tx.set(
                    userRef.collection("ledger").document(entryId),
                    mapOf(
                        "userId" to uid,
                        "deltaAmount" to -salePrice,
                        "txType" to "BUY_PROPERTY",
                        "description" to "$displayName satın alındı",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val baseObj = propSnap.toObject(PropertyDoc::class.java) ?: PropertyDoc(id = propertyId)
                baseObj.copy(
                    id = propertyId,
                    ownerId = uid,
                    ownerName = cleanBuyer,
                    version = nextVersion
                )
            }.await()
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "properties/$propertyId")
            Result.failure(e)
        }
    }

    /**
     * Atomic weekly rent transaction against /properties/{propertyId} with optimistic `version + 1`
     * to prevent double-renting. Charges the first week upfront.
     */
    suspend fun rentPropertyTx(propertyId: String, tenantName: String): Result<PropertyDoc> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val cleanTenant = tenantName.ifBlank { currentDisplayName() }.take(32)
        val userRef = db.collection("users").document(uid)
        val propRef = db.collection("properties").document(propertyId)
        return try {
            val updated = db.runTransaction { tx ->
                // All reads first
                val propSnap = tx.get(propRef)
                val userSnap = tx.get(userRef)

                if (!propSnap.exists()) throw IllegalStateException("Mülk bulunamadı.")
                val isForRent = propSnap.getBoolean("isForRent") ?: true
                if (!isForRent) {
                    throw IllegalStateException("Bu mülk şu anda kiralamaya kapalı.")
                }
                val existingTenant = propSnap.getString("tenantId").orEmpty()
                if (existingTenant.isNotEmpty()) {
                    throw IllegalStateException("Bu mülk zaten kiralanmış.")
                }

                val weeklyRent = propSnap.getLong("weeklyRent") ?: 0L
                val version = propSnap.getLong("version") ?: 1L
                val displayName = propSnap.getString("displayName") ?: propertyId
                val bal = userSnap.getLong("walletBalance") ?: userSnap.getLong("balance") ?: 0L
                if (bal < weeklyRent) {
                    throw IllegalStateException("İlk hafta kirası için yetersiz bakiye (₺$bal / ₺$weeklyRent).")
                }

                val rentedList = (userSnap.get("rentedProperties") as? List<*>)
                    ?.mapNotNull { it as? String }?.toMutableList() ?: mutableListOf()
                if (propertyId !in rentedList) rentedList.add(propertyId)

                val nextBalance = bal - weeklyRent
                val nextVersion = version + 1L

                // Writes
                tx.update(
                    propRef,
                    mapOf(
                        "tenantId" to uid,
                        "tenantName" to cleanTenant,
                        "version" to nextVersion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to nextBalance,
                        "balance" to nextBalance,
                        "rentedProperties" to rentedList.take(30),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val entryId = "rent_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                tx.set(
                    userRef.collection("ledger").document(entryId),
                    mapOf(
                        "userId" to uid,
                        "deltaAmount" to -weeklyRent,
                        "txType" to "RENT",
                        "description" to "$displayName haftalık kiralandı",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val baseObj = propSnap.toObject(PropertyDoc::class.java) ?: PropertyDoc(id = propertyId)
                baseObj.copy(
                    id = propertyId,
                    tenantId = uid,
                    tenantName = cleanTenant,
                    version = nextVersion
                )
            }.await()
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "properties/$propertyId")
            Result.failure(e)
        }
    }

    /**
     * Releases either the caller's lease (tenantId) or ownership (ownerId) atomically.
     */
    suspend fun releasePropertyTx(propertyId: String): Result<PropertyDoc> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val userRef = db.collection("users").document(uid)
        val propRef = db.collection("properties").document(propertyId)
        return try {
            val updated = db.runTransaction { tx ->
                val propSnap = tx.get(propRef)
                val userSnap = tx.get(userRef)

                if (!propSnap.exists()) throw IllegalStateException("Mülk bulunamadı.")
                val ownerId = propSnap.getString("ownerId").orEmpty()
                val tenantId = propSnap.getString("tenantId").orEmpty()
                val displayName = propSnap.getString("displayName") ?: propertyId
                val nextVersion = (propSnap.getLong("version") ?: 1L) + 1L

                val isTenant = tenantId == uid
                val isOwner = ownerId == uid
                if (!isTenant && !isOwner) {
                    throw IllegalStateException("Bu mülk üzerinde bırakılacak yetkin yok.")
                }

                val baseObj = propSnap.toObject(PropertyDoc::class.java) ?: PropertyDoc(id = propertyId)
                val entryId = "rel_${UUID.randomUUID().toString().replace("-", "").take(12)}"

                if (isTenant) {
                    val rentedList = (userSnap.get("rentedProperties") as? List<*>)
                        ?.mapNotNull { it as? String }?.filter { it != propertyId } ?: emptyList()

                    tx.update(
                        propRef,
                        mapOf(
                            "tenantId" to "",
                            "tenantName" to "",
                            "version" to nextVersion,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        userRef,
                        mapOf(
                            "rentedProperties" to rentedList,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        userRef.collection("ledger").document(entryId),
                        mapOf(
                            "userId" to uid,
                            "deltaAmount" to 0L,
                            "txType" to "RELEASE_PROPERTY",
                            "description" to "$displayName kiracılık bırakıldı",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    baseObj.copy(id = propertyId, tenantId = "", tenantName = "", version = nextVersion)
                } else {
                    val ownedList = (userSnap.get("ownedProperties") as? List<*>)
                        ?.mapNotNull { it as? String }?.filter { it != propertyId } ?: emptyList()

                    tx.update(
                        propRef,
                        mapOf(
                            "ownerId" to "",
                            "ownerName" to "Belediye (Satılık)",
                            "version" to nextVersion,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        userRef,
                        mapOf(
                            "ownedProperties" to ownedList,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        userRef.collection("ledger").document(entryId),
                        mapOf(
                            "userId" to uid,
                            "deltaAmount" to 0L,
                            "txType" to "RELEASE_PROPERTY",
                            "description" to "$displayName devredildi (satılığa çıktı)",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    baseObj.copy(
                        id = propertyId,
                        ownerId = "",
                        ownerName = "Belediye (Satılık)",
                        version = nextVersion
                    )
                }
            }.await()
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "properties/$propertyId")
            Result.failure(e)
        }
    }

    /**
     * Idempotent weekly rent settlement for the signed-in user.
     * Deducts rent for rentedProperties and grants rent income for ownedProperties occupied by another tenant.
     */
    suspend fun processWeeklyRentTick(forceTick: Boolean = false): Result<String?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val userRef = db.collection("users").document(uid)
        return try {
            val summary = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                if (!userSnap.exists()) return@runTransaction null

                val nowMs = System.currentTimeMillis()
                val lastTickMs = userSnap.getTimestamp("lastRentTick")?.toDate()?.time
                val ownedIds = (userSnap.get("ownedProperties") as? List<*>)
                    ?.mapNotNull { it as? String }?.distinct() ?: emptyList()
                val rentedIds = (userSnap.get("rentedProperties") as? List<*>)
                    ?.mapNotNull { it as? String }?.distinct() ?: emptyList()

                if (lastTickMs == null && !forceTick) {
                    tx.update(
                        userRef,
                        mapOf(
                            "lastRentTick" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    return@runTransaction null
                }

                val elapsedMs = if (lastTickMs != null) (nowMs - lastTickMs).coerceAtLeast(0L) else DefaultAlacamData.WEEKLY_RENT_INTERVAL_MS
                val weeksDue = if (forceTick) {
                    1L
                } else {
                    elapsedMs / DefaultAlacamData.WEEKLY_RENT_INTERVAL_MS
                }
                if (weeksDue <= 0L) return@runTransaction null

                // Read all relevant property documents before any write
                val allIds = (ownedIds + rentedIds).distinct()
                val propSnaps = allIds.associateWith { id -> tx.get(db.collection("properties").document(id)) }

                var totalExpense = 0L
                var totalIncome = 0L
                val ledgerOps = mutableListOf<Triple<String, Long, String>>() // (txType, delta, desc)

                for (id in rentedIds) {
                    val snap = propSnaps[id] ?: continue
                    if (!snap.exists() || snap.getString("tenantId") != uid) continue
                    val rent = (snap.getLong("weeklyRent") ?: 0L) * weeksDue
                    if (rent > 0L) {
                        val clamped = rent.coerceAtMost(500000L)
                        totalExpense += clamped
                        val name = snap.getString("displayName") ?: id
                        ledgerOps.add(Triple("RENT", -clamped, "$name ($weeksDue hf. kira gideri)".take(75)))
                    }
                }

                for (id in ownedIds) {
                    val snap = propSnaps[id] ?: continue
                    if (!snap.exists() || snap.getString("ownerId") != uid) continue
                    val tenant = snap.getString("tenantId").orEmpty()
                    if (tenant.isNotEmpty() && tenant != uid) {
                        val rent = (snap.getLong("weeklyRent") ?: 0L) * weeksDue
                        if (rent > 0L) {
                            val clamped = rent.coerceAtMost(500000L)
                            totalIncome += clamped
                            val name = snap.getString("displayName") ?: id
                            ledgerOps.add(Triple("RENT_INCOME", clamped, "$name ($weeksDue hf. kira geliri)".take(75)))
                        }
                    }
                }

                val currentBalance = userSnap.getLong("walletBalance") ?: userSnap.getLong("balance") ?: 0L
                val nextBalance = (currentBalance + totalIncome - totalExpense).coerceIn(0L, 10000000L)
                val nextTotalEarned = (userSnap.getLong("totalEarned") ?: 0L) + totalIncome

                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to nextBalance,
                        "balance" to nextBalance,
                        "totalEarned" to nextTotalEarned,
                        "lastRentTick" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                for ((txType, delta, desc) in ledgerOps) {
                    val entryId = "rt_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                    tx.set(
                        userRef.collection("ledger").document(entryId),
                        mapOf(
                            "userId" to uid,
                            "deltaAmount" to delta,
                            "txType" to txType,
                            "description" to desc,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (totalIncome == 0L && totalExpense == 0L) {
                    if (forceTick) "Aktif kira gelir/gideri yok (₺0)." else null
                } else {
                    "Haftalık kira işlendi: +₺$totalIncome / -₺$totalExpense"
                }
            }.await()
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    private fun sanitizeJobDocId(rawJobId: String): String {
        val cleaned = rawJobId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(48)
        return if (cleaned.isNotEmpty()) "job_$cleaned" else "job_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    }

    /**
     * Atomic job completion reward with deterministic ledger doc ID (`job_<jobId>`)
     * so replaying the same completion request can never double-pay.
     */
    suspend fun claimJobRewardTx(
        jobId: String,
        jobType: String,
        reward: Long,
        bonus: Long,
        description: String
    ): Result<Long> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeDocId = sanitizeJobDocId(jobId)
        val userRef = db.collection("users").document(uid)
        val ledgerRef = userRef.collection("ledger").document(safeDocId)
        val safeTotal = (reward.coerceAtLeast(0L) + bonus.coerceAtLeast(0L)).coerceIn(1L, 50000L)
        val safeType = JobType.fromRaw(jobType)
        val finalDesc = description.trim().ifEmpty { "${safeType.label} ödülü" }.take(75)

        return try {
            val paid = db.runTransaction { tx ->
                // All reads first
                val ledgerSnap = tx.get(ledgerRef)
                val userSnap = tx.get(userRef)

                if (ledgerSnap.exists()) {
                    throw IllegalStateException("Bu görev zaten teslim edildi (çift ödeme engellendi).")
                }

                val currentBalance = userSnap.getLong("walletBalance") ?: userSnap.getLong("balance") ?: 0L
                val nextBalance = (currentBalance + safeTotal).coerceIn(0L, 10000000L)
                val nextEarned = (userSnap.getLong("totalEarned") ?: 0L) + safeTotal
                val nextDeliveries = (userSnap.getLong("deliveriesCompleted") ?: 0L) + 1L

                // Writes
                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to nextBalance,
                        "balance" to nextBalance,
                        "totalEarned" to nextEarned,
                        "deliveriesCompleted" to nextDeliveries,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    ledgerRef,
                    mapOf(
                        "userId" to uid,
                        "deltaAmount" to safeTotal,
                        "txType" to "JOB_REWARD",
                        "description" to finalDesc,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                safeTotal
            }.await()
            Result.success(paid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/ledger/$safeDocId")
            Result.failure(e)
        }
    }

    /**
     * Atomic job timeout/cancel penalty with deterministic ledger doc ID (`job_<jobId>`)
     * to prevent duplicate deductions.
     */
    suspend fun applyJobPenaltyTx(
        jobId: String,
        jobType: String,
        penalty: Long,
        description: String
    ): Result<Long> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeDocId = sanitizeJobDocId(jobId)
        val userRef = db.collection("users").document(uid)
        val ledgerRef = userRef.collection("ledger").document(safeDocId)
        val requestedPenalty = penalty.coerceIn(0L, 5000L)
        val safeType = JobType.fromRaw(jobType)
        val finalDesc = description.trim().ifEmpty { "${safeType.label} iptal/gecikme cezası" }.take(75)

        return try {
            val deducted = db.runTransaction { tx ->
                // All reads first
                val ledgerSnap = tx.get(ledgerRef)
                val userSnap = tx.get(userRef)

                if (ledgerSnap.exists()) {
                    throw IllegalStateException("Bu görev zaten kapatıldı.")
                }

                val currentBalance = userSnap.getLong("walletBalance") ?: userSnap.getLong("balance") ?: 0L
                val actualPenalty = requestedPenalty.coerceAtMost(currentBalance)
                val nextBalance = (currentBalance - actualPenalty).coerceAtLeast(0L)

                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to nextBalance,
                        "balance" to nextBalance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    ledgerRef,
                    mapOf(
                        "userId" to uid,
                        "deltaAmount" to -actualPenalty,
                        "txType" to "JOB_PENALTY",
                        "description" to finalDesc,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                actualPenalty
            }.await()
            Result.success(deducted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/ledger/$safeDocId")
            Result.failure(e)
        }
    }

    /**
     * Periodic "iş başı / komisyon" income for businesses owned or rented by the player.
     * Enforces BUSINESS_SHIFT_INTERVAL_MS cooldown via users/{uid}.lastShiftTick.
     */
    suspend fun claimBusinessShiftIncomeTx(): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val userRef = db.collection("users").document(uid)
        return try {
            val message = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                if (!userSnap.exists()) throw IllegalStateException("Oyuncu profili bulunamadı.")

                val nowMs = System.currentTimeMillis()
                val lastShiftMs = userSnap.getTimestamp("lastShiftTick")?.toDate()?.time ?: 0L
                val remainingMs = (lastShiftMs + DefaultAlacamData.BUSINESS_SHIFT_INTERVAL_MS) - nowMs
                if (lastShiftMs > 0L && remainingMs > 0L) {
                    val secs = ((remainingMs + 999L) / 1000L).toInt()
                    throw IllegalStateException("İş başı geliri için ${secs} sn bekle.")
                }

                val ownedIds = (userSnap.get("ownedProperties") as? List<*>)
                    ?.mapNotNull { it as? String }?.distinct() ?: emptyList()
                val rentedIds = (userSnap.get("rentedProperties") as? List<*>)
                    ?.mapNotNull { it as? String }?.distinct() ?: emptyList()
                val allIds = (ownedIds + rentedIds).distinct()

                if (allIds.isEmpty()) {
                    throw IllegalStateException("İş başı geliri için önce bir işletme satın al veya kirala.")
                }

                // Read all owned/rented property docs before writes
                val snaps = allIds.associateWith { id -> tx.get(db.collection("properties").document(id)) }

                var totalIncome = 0L
                var businessCount = 0
                for (id in allIds) {
                    val snap = snaps[id] ?: continue
                    if (!snap.exists()) continue
                    if (snap.getString("propertyType") != "BUSINESS") continue
                    val isOwner = snap.getString("ownerId") == uid
                    val isTenant = snap.getString("tenantId") == uid
                    if (isOwner) {
                        totalIncome += 650L
                        businessCount++
                    } else if (isTenant) {
                        totalIncome += 400L
                        businessCount++
                    }
                }

                if (businessCount == 0) {
                    throw IllegalStateException("Gelir üreten işletmen yok (konutlar kira getirir).")
                }

                val clamped = totalIncome.coerceIn(0L, 50000L)
                val currentBalance = userSnap.getLong("walletBalance") ?: userSnap.getLong("balance") ?: 0L
                val nextBalance = (currentBalance + clamped).coerceIn(0L, 10000000L)
                val nextEarned = (userSnap.getLong("totalEarned") ?: 0L) + clamped

                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to nextBalance,
                        "balance" to nextBalance,
                        "totalEarned" to nextEarned,
                        "lastShiftTick" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val entryId = "shift_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                tx.set(
                    userRef.collection("ledger").document(entryId),
                    mapOf(
                        "userId" to uid,
                        "deltaAmount" to clamped,
                        "txType" to "BUSINESS_INCOME",
                        "description" to "$businessCount işletme iş başı / komisyon geliri".take(75),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                "İş başı geliri alındı: +₺$clamped ($businessCount işletme)"
            }.await()
            Result.success(message)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    private fun sanitizeVehTxId(prefix: String, rawTxId: String): String {
        val cleaned = rawTxId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(44)
        return if (cleaned.isNotEmpty()) "${prefix}_$cleaned" else "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    }

    @Suppress("UNCHECKED_CAST")
    private fun extractVehicleStates(snap: DocumentSnapshot): MutableMap<String, Map<String, Long>> {
        val result = mutableMapOf<String, Map<String, Long>>()
        val raw = snap.get("vehicleStates") as? Map<*, *> ?: return VehicleCatalog.defaultStates().toMutableMap()
        raw.forEach { (k, v) ->
            val key = k as? String ?: return@forEach
            val inner = v as? Map<*, *> ?: return@forEach
            val fuel = ((inner["fuel"] as? Number)?.toLong() ?: 100L).coerceIn(0L, 100L)
            val dmg = ((inner["damage"] as? Number)?.toLong() ?: 0L).coerceIn(0L, 100L)
            result[key] = mapOf("fuel" to fuel, "damage" to dmg)
        }
        return result
    }

    /**
     * Atomic vehicle purchase with deterministic ledger doc ID (`veh_<txId>`) preventing double-spend.
     */
    suspend fun buyVehicleTx(vehicleId: String, txId: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val spec = VehicleCatalog.all.firstOrNull { it.id == vehicleId }
            ?: return Result.failure(IllegalArgumentException("Geçersiz araç."))
        val safeDocId = sanitizeVehTxId("veh", txId)
        val userRef = db.collection("users").document(uid)
        val ledgerRef = userRef.collection("ledger").document(safeDocId)

        return try {
            val msg = db.runTransaction { tx ->
                val ledgerSnap = tx.get(ledgerRef)
                val userSnap = tx.get(userRef)

                if (ledgerSnap.exists()) throw IllegalStateException("Bu araç işlemi zaten kaydedildi.")
                val owned = (userSnap.get("ownedVehicles") as? List<*>)
                    ?.mapNotNull { it as? String }?.toMutableList() ?: VehicleCatalog.STARTER_IDS.toMutableList()
                if (vehicleId in owned) throw IllegalStateException("${spec.label} zaten garajında.")

                val bal = userSnap.getLong("walletBalance") ?: userSnap.getLong("balance") ?: 0L
                if (bal < spec.price) throw IllegalStateException("Yetersiz bakiye (₺$bal / ₺${spec.price}).")

                owned.add(vehicleId)
                val states = extractVehicleStates(userSnap)
                states[vehicleId] = mapOf("fuel" to 100L, "damage" to 0L)
                val nextBal = bal - spec.price

                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to nextBal,
                        "balance" to nextBal,
                        "ownedVehicles" to owned.distinct().take(12),
                        "activeVehicleId" to vehicleId,
                        "vehicleType" to spec.enumMapping.name,
                        "vehicleStates" to states,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    ledgerRef,
                    mapOf(
                        "userId" to uid,
                        "deltaAmount" to -spec.price,
                        "txType" to "VEHICLE_PURCHASE",
                        "description" to "${spec.label} satın alındı".take(75),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                "${spec.label} garaja eklendi! (-₺${spec.price})"
            }.await()
            Result.success(msg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun setActiveVehicleTx(vehicleId: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val spec = VehicleCatalog.all.firstOrNull { it.id == vehicleId }
            ?: return Result.failure(IllegalArgumentException("Geçersiz araç."))
        val userRef = db.collection("users").document(uid)
        return try {
            db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                val owned = (userSnap.get("ownedVehicles") as? List<*>)
                    ?.mapNotNull { it as? String } ?: VehicleCatalog.STARTER_IDS
                if (vehicleId !in owned) throw IllegalStateException("Bu araç garajında değil.")
                tx.update(
                    userRef,
                    mapOf(
                        "activeVehicleId" to vehicleId,
                        "vehicleType" to spec.enumMapping.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success("${spec.label} aktif araç seçildi.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    /**
     * Atomic fuel refill with deterministic ledger ID (`fuel_<txId>`) to prevent double-spend.
     */
    suspend fun refuelVehicleTx(vehicleId: String, currentFuel: Int, txId: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val spec = VehicleCatalog.all.firstOrNull { it.id == vehicleId }
            ?: return Result.failure(IllegalArgumentException("Geçersiz araç."))
        val safeDocId = sanitizeVehTxId("fuel", txId)
        val userRef = db.collection("users").document(uid)
        val ledgerRef = userRef.collection("ledger").document(safeDocId)

        return try {
            val msg = db.runTransaction { tx ->
                val ledgerSnap = tx.get(ledgerRef)
                val userSnap = tx.get(userRef)
                if (ledgerSnap.exists()) throw IllegalStateException("Yakıt ikmali zaten işlendi.")

                val cost = VehicleCatalog.fuelCost(spec, currentFuel)
                if (cost <= 0L) throw IllegalStateException("Depo zaten dolu (%100).")
                val bal = userSnap.getLong("walletBalance") ?: userSnap.getLong("balance") ?: 0L
                if (bal < cost) throw IllegalStateException("Yakıt için yetersiz bakiye (₺$bal / ₺$cost).")

                val states = extractVehicleStates(userSnap)
                val prevDmg = states[vehicleId]?.get("damage") ?: 0L
                states[vehicleId] = mapOf("fuel" to 100L, "damage" to prevDmg)
                val nextBal = bal - cost

                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to nextBal,
                        "balance" to nextBal,
                        "vehicleStates" to states,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    ledgerRef,
                    mapOf(
                        "userId" to uid,
                        "deltaAmount" to -cost,
                        "txType" to "VEHICLE_FUEL",
                        "description" to "${spec.label} yakıt doldurma".take(75),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                "${spec.label} deposu dolduruldu (-₺$cost)"
            }.await()
            Result.success(msg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    /**
     * Atomic vehicle repair with deterministic ledger ID (`rep_<txId>`) to prevent double-spend.
     */
    suspend fun repairVehicleTx(vehicleId: String, currentDamage: Int, txId: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val spec = VehicleCatalog.all.firstOrNull { it.id == vehicleId }
            ?: return Result.failure(IllegalArgumentException("Geçersiz araç."))
        val safeDocId = sanitizeVehTxId("rep", txId)
        val userRef = db.collection("users").document(uid)
        val ledgerRef = userRef.collection("ledger").document(safeDocId)

        return try {
            val msg = db.runTransaction { tx ->
                val ledgerSnap = tx.get(ledgerRef)
                val userSnap = tx.get(userRef)
                if (ledgerSnap.exists()) throw IllegalStateException("Tamir işlemi zaten işlendi.")

                val cost = VehicleCatalog.repairCost(spec, currentDamage)
                if (cost <= 0L) throw IllegalStateException("Araç hasarsız (%100 kondisyon).")
                val bal = userSnap.getLong("walletBalance") ?: userSnap.getLong("balance") ?: 0L
                if (bal < cost) throw IllegalStateException("Tamir için yetersiz bakiye (₺$bal / ₺$cost).")

                val states = extractVehicleStates(userSnap)
                val prevFuel = states[vehicleId]?.get("fuel") ?: 100L
                states[vehicleId] = mapOf("fuel" to prevFuel, "damage" to 0L)
                val nextBal = bal - cost

                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to nextBal,
                        "balance" to nextBal,
                        "vehicleStates" to states,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    ledgerRef,
                    mapOf(
                        "userId" to uid,
                        "deltaAmount" to -cost,
                        "txType" to "VEHICLE_REPAIR",
                        "description" to "${spec.label} servis tamiri".take(75),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                "${spec.label} tamir edildi (-₺$cost)"
            }.await()
            Result.success(msg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    private val lastSyncedVehCond = mutableMapOf<String, Triple<Int, Int, Long>>()

    suspend fun syncVehicleCondition(vehicleId: String, fuel: Int, damage: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        if (VehicleCatalog.all.none { it.id == vehicleId }) return Result.failure(IllegalArgumentException("Unknown vehicle"))
        val clampedFuel = fuel.coerceIn(0, 100)
        val clampedDmg = damage.coerceIn(0, 100)
        val nowMs = System.currentTimeMillis()
        val prev = synchronized(lastSyncedVehCond) { lastSyncedVehCond[vehicleId] }
        val isCriticalEdge = clampedFuel == 0 || clampedDmg == 100 || (clampedFuel == 100 && clampedDmg == 0)
        if (!isCriticalEdge && prev != null) {
            val fuelDiff = kotlin.math.abs(clampedFuel - prev.first)
            val dmgDiff = kotlin.math.abs(clampedDmg - prev.second)
            if (nowMs - prev.third < 8_000L && fuelDiff < 3 && dmgDiff < 3) {
                return Result.success(Unit)
            }
        }
        val userRef = db.collection("users").document(uid)
        return try {
            db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                if (!userSnap.exists()) return@runTransaction
                val states = extractVehicleStates(userSnap)
                states[vehicleId] = mapOf(
                    "fuel" to clampedFuel.toLong(),
                    "damage" to clampedDmg.toLong()
                )
                tx.update(
                    userRef,
                    mapOf(
                        "vehicleStates" to states,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            synchronized(lastSyncedVehCond) {
                lastSyncedVehCond[vehicleId] = Triple(clampedFuel, clampedDmg, nowMs)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    /**
     * Verified-admin atomic update for property signboard name, category, pricing, and sale/rent flags.
     * Bumps both `version` and `nameVersion` to `version + 1`, preserves existing ownerId/tenantId locks,
     * syncs the paired `/businesses/{propertyId}` doc when present, and writes an audit record to `businessNameHistory`.
     */
    suspend fun adminUpdatePropertyTx(
        property: PropertyDoc,
        newDisplayName: String,
        newCategory: String,
        newSalePrice: Long,
        newWeeklyRent: Long,
        isForSale: Boolean,
        isForRent: Boolean,
        reason: String,
        actorName: String
    ): Result<PropertyDoc> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        if (!isCurrentUserAdmin()) {
            return Result.failure(IllegalStateException("Bu işlem yalnızca doğrulanmış yöneticiye açıktır."))
        }
        val cleanName = newDisplayName.trim().take(48)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("İşletme/mülk adı boş olamaz."))
        val cleanCategory = newCategory.trim().ifEmpty { property.category.ifBlank { "Hizmet" } }.take(36)
        val safeSalePrice = newSalePrice.coerceIn(0L, 5_000_000L)
        val safeWeeklyRent = newWeeklyRent.coerceIn(0L, 500_000L)
        val cleanReason = reason.trim().ifEmpty { "Admin paneli telif/ekonomi güncellemesi" }.take(75)
        val cleanActor = actorName.ifBlank { currentDisplayName() }.take(32)

        val propRef = db.collection("properties").document(property.id)
        val bizRef = db.collection("businesses").document(property.id)
        val histId = "hist_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val histRef = db.collection("businessNameHistory").document(histId)

        return try {
            val updated = db.runTransaction { tx ->
                // All reads first
                val propSnap = tx.get(propRef)
                val bizSnap = tx.get(bizRef)
                if (!propSnap.exists()) throw IllegalStateException("Mülk dokümanı bulunamadı.")

                val oldName = propSnap.getString("displayName") ?: property.displayName
                val currentVer = propSnap.getLong("version") ?: property.version
                val nextVer = currentVer + 1L

                // Writes (never mutates ownerId/ownerName/tenantId/tenantName locks)
                tx.update(
                    propRef,
                    mapOf(
                        "displayName" to cleanName,
                        "category" to cleanCategory,
                        "salePrice" to safeSalePrice,
                        "weeklyRent" to safeWeeklyRent,
                        "isForSale" to isForSale,
                        "isForRent" to isForRent,
                        "version" to nextVer,
                        "nameVersion" to nextVer,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (bizSnap.exists()) {
                    tx.update(
                        bizRef,
                        mapOf(
                            "displayName" to cleanName,
                            "category" to cleanCategory,
                            "nameVersion" to nextVer,
                            "buyPrice" to safeSalePrice,
                            "weeklyRent" to safeWeeklyRent,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                tx.set(
                    histRef,
                    mapOf(
                        "poiId" to property.id,
                        "oldName" to oldName.take(48),
                        "newName" to cleanName,
                        "newVersion" to nextVer,
                        "changedByUid" to uid,
                        "changedByName" to cleanActor,
                        "reason" to cleanReason,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val baseObj = propSnap.toObject(PropertyDoc::class.java) ?: property
                baseObj.copy(
                    id = property.id,
                    displayName = cleanName,
                    category = cleanCategory,
                    salePrice = safeSalePrice,
                    weeklyRent = safeWeeklyRent,
                    isForSale = isForSale,
                    isForRent = isForRent,
                    version = nextVer,
                    nameVersion = nextVer
                )
            }.await()
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "properties/${property.id}")
            Result.failure(e)
        }
    }

    suspend fun buyBusiness(poi: BusinessPoi, buyerName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val userRef = db.collection("users").document(uid)
        val poiRef = db.collection("businesses").document(poi.id)
        return try {
            db.runTransaction { tx ->
                val poiSnap = tx.get(poiRef)
                val userSnap = tx.get(userRef)
                val ownerId = poiSnap.getString("ownerId").orEmpty()
                if (ownerId.isNotEmpty()) throw IllegalStateException("Bu dükkan zaten satılmış.")
                val price = poiSnap.getLong("buyPrice") ?: poi.buyPrice
                val balance = userSnap.getLong("walletBalance") ?: userSnap.getLong("balance") ?: 0L
                if (balance < price) throw IllegalStateException("Yetersiz bakiye. Gereken: ₺$price")

                val nextBalance = balance - price
                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to nextBalance,
                        "balance" to nextBalance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    poiRef,
                    mapOf(
                        "ownerId" to uid,
                        "ownerName" to buyerName.ifBlank { currentDisplayName() }.take(32),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val entryId = "buy_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                tx.set(
                    userRef.collection("ledger").document(entryId),
                    mapOf(
                        "userId" to uid,
                        "deltaAmount" to -price,
                        "txType" to "BUY_PROPERTY",
                        "description" to "${poi.displayName} satın alındı",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "businesses/${poi.id}")
            Result.failure(e)
        }
    }

    suspend fun renameBusiness(
        poi: BusinessPoi,
        newName: String,
        reason: String,
        actorName: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val cleanName = newName.trim().take(40)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Tabela adı boş olamaz."))
        val poiRef = db.collection("businesses").document(poi.id)
        val histId = "hist_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val histRef = db.collection("businessNameHistory").document(histId)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(poiRef)
                val oldName = snap.getString("displayName") ?: poi.displayName
                val nextVersion = (snap.getLong("nameVersion") ?: poi.nameVersion) + 1L
                tx.update(
                    poiRef,
                    mapOf(
                        "displayName" to cleanName,
                        "nameVersion" to nextVersion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    histRef,
                    mapOf(
                        "poiId" to poi.id,
                        "oldName" to oldName.take(48),
                        "newName" to cleanName,
                        "newVersion" to nextVersion,
                        "changedByUid" to uid,
                        "changedByName" to actorName.ifBlank { currentDisplayName() }.take(32),
                        "reason" to reason.trim().ifEmpty { "Dinamik tabela güncellemesi" }.take(75),
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "businesses/${poi.id}")
            Result.failure(e)
        }
    }

    suspend fun updateVehicleAndName(vehicle: VehicleType, displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val cleanName = displayName.trim().ifEmpty { currentDisplayName() }.take(32)
        val path = "users/$uid"
        return try {
            db.document(path).update(
                mapOf(
                    "vehicleType" to vehicle.name,
                    "displayName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGameRoom(gameType: RoomGameType, hostName: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val roomId = "room_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val poiId = if (gameType == RoomGameType.BILLIARDS) "poi_alacam_052" else "poi_alacam_044"
        val cleanHost = hostName.ifBlank { currentDisplayName() }.take(32)
        return try {
            db.collection("gameRooms").document(roomId).set(
                mapOf(
                    "gameType" to gameType.name,
                    "poiId" to poiId,
                    "roomTitle" to "$cleanHost • ${gameType.label}",
                    "hostUid" to uid,
                    "hostName" to cleanHost,
                    "buyIn" to gameType.buyIn.toLong(),
                    "maxSeats" to gameType.maxSeats.toLong(),
                    "memberUids" to listOf(uid),
                    "memberNames" to listOf(cleanHost),
                    "status" to "WAITING",
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "gameRooms/$roomId")
            Result.failure(e)
        }
    }

    suspend fun joinGameRoom(room: GameRoom, playerName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val roomRef = db.collection("gameRooms").document(room.id)
        val cleanName = playerName.ifBlank { currentDisplayName() }.take(32)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                val uids = (snap.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val names = (snap.get("memberNames") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val maxSeats = (snap.getLong("maxSeats") ?: room.maxSeats).toInt()
                if (uid in uids) return@runTransaction
                if (uids.size >= maxSeats) throw IllegalStateException("Masa dolu!")
                tx.update(
                    roomRef,
                    mapOf(
                        "memberUids" to (uids + uid),
                        "memberNames" to (names + cleanName),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "gameRooms/${room.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteGameRoom(roomId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("gameRooms").document(roomId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "gameRooms/$roomId")
            Result.failure(e)
        }
    }

    /**
     * Seamless transition between city presence / previous room and a target cafe table room.
     */
    suspend fun switchGameRoom(
        previousRoomId: String?,
        targetRoom: GameRoom?,
        playerName: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val cleanName = playerName.ifBlank { currentDisplayName() }.take(32)
        return try {
            if (!previousRoomId.isNullOrBlank() && previousRoomId != targetRoom?.id) {
                val prevRef = db.collection("gameRooms").document(previousRoomId)
                runCatching {
                    db.runTransaction { tx ->
                        val snap = tx.get(prevRef)
                        if (!snap.exists()) return@runTransaction
                        val uids = (snap.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                        val names = (snap.get("memberNames") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                        val idx = uids.indexOf(uid)
                        if (idx >= 0) {
                            val nextUids = uids.toMutableList().apply { removeAt(idx) }
                            val nextNames = if (idx < names.size) names.toMutableList().apply { removeAt(idx) } else names
                            tx.update(
                                prevRef,
                                mapOf(
                                    "memberUids" to nextUids,
                                    "memberNames" to nextNames,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }.await()
                }
            }
            if (targetRoom != null) {
                joinGameRoom(targetRoom, cleanName).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "gameRooms")
            Result.failure(e)
        }
    }

    private fun sanitizeMatchId(rawMatchId: String): String {
        val cleaned = rawMatchId.replace(Regex("[^a-zA-Z0-9\\-]"), "").take(48)
        return if (cleaned.length >= 4) cleaned else "m${UUID.randomUUID().toString().replace("-", "").take(10)}"
    }

    private fun sanitizeMiniGameDocId(prefix: String, matchId: String, uid: String): String {
        val m = sanitizeMatchId(matchId)
        val cleanUid = uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(48)
        return "${prefix}_${m}_${cleanUid}".take(120)
    }

    /**
     * Atomic table buy-in using deterministic ledger doc ID (`mgb_<matchId>_<uid>`)
     * enforcing strictly positive fee, bounded max, valid matchId format, and wallet consistency.
     */
    suspend fun recordMiniGameBuyInTx(
        matchId: String,
        gameType: RoomGameType,
        buyIn: Long = gameType.buyIn.toLong(),
        venueName: String = "55 Kıraathane"
    ): Result<Long> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeDocId = sanitizeMiniGameDocId("mgb", matchId, uid)
        if (buyIn !in 1L..50_000L) {
            return Result.failure(IllegalArgumentException("Geçersiz masa giriş tutarı (₺1 - ₺50.000)."))
        }
        val userRef = db.collection("users").document(uid)
        val ledgerRef = userRef.collection("ledger").document(safeDocId)

        return try {
            val charged = db.runTransaction { tx ->
                val ledgerSnap = tx.get(ledgerRef)
                val userSnap = tx.get(userRef)
                if (ledgerSnap.exists()) return@runTransaction 0L

                val bal = userSnap.getLong("walletBalance") ?: userSnap.getLong("balance") ?: 0L
                if (bal < buyIn) throw IllegalStateException("Masa girişi için yetersiz bakiye (₺$bal / ₺$buyIn).")
                val nextBal = bal - buyIn

                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to nextBal,
                        "balance" to nextBal,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    ledgerRef,
                    mapOf(
                        "userId" to uid,
                        "deltaAmount" to -buyIn,
                        "txType" to "MINIGAME_BUYIN",
                        "description" to "${venueName.take(26)} • ${gameType.label} girişi".take(75),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                buyIn
            }.await()
            Result.success(charged)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/ledger/$safeDocId")
            Result.failure(e)
        }
    }

    /**
     * Authoritative server-side mini-game settlement via Cloud Function `submitMiniGameResult`.
     * Direct client writes of MINIGAME_PAYOUT are blocked in firestore.rules.
     * In offline preview mode, AlacamGameApp uses local alacam55_eco_v2 simulation instead.
     */
    suspend fun submitMiniGameResult(
        matchId: String,
        gameType: RoomGameType,
        buyIn: Long = gameType.buyIn.toLong(),
        payout: Long,
        clientNonce: String = "n_${UUID.randomUUID().toString().replace("-", "").take(18)}"
    ): Result<Long> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeMatchId = sanitizeMatchId(matchId)
        val safeNonce = clientNonce.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(64)
            .let { if (it.length >= 8) it else "n_${UUID.randomUUID().toString().replace("-", "").take(16)}" }

        if (buyIn != gameType.buyIn.toLong()) {
            return Result.failure(IllegalArgumentException("Geçersiz masa giriş tutarı."))
        }
        if (payout !in 0L..gameType.payoutForWin()) {
            return Result.failure(IllegalArgumentException("Ödül tutarı sunucu üst sınırını aşıyor."))
        }

        val payload = hashMapOf<String, Any>(
            "matchId" to safeMatchId,
            "gameType" to gameType.name,
            "buyIn" to buyIn,
            "payout" to payout,
            "clientNonce" to safeNonce
        )
        return try {
            val res = Firebase.functions("europe-west2")
                .getHttpsCallable("submitMiniGameResult")
                .call(payload)
                .await()
            val data = res.getData() as? Map<*, *>
            val paid = (data?.get("paid") as? Number)?.toLong() ?: payout
            Result.success(paid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Kept for caller compatibility: routes strictly through server Cloud Function `submitMiniGameResult`.
     */
    suspend fun recordMiniGamePayoutTx(
        matchId: String,
        gameType: RoomGameType,
        payout: Long,
        @Suppress("UNUSED_PARAMETER") description: String
    ): Result<Long> = submitMiniGameResult(
        matchId = matchId,
        gameType = gameType,
        buyIn = gameType.buyIn.toLong(),
        payout = payout
    )

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
