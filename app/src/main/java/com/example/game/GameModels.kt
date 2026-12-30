package com.example.game

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VehicleType(val label: String, val speed: Float, val bodyHex: Long) {
    SEDAN_RED("Kırmızı Sedan", 185f, 0xFFE11D48),
    TAXI_YELLOW("55 Sarı Taksi", 195f, 0xFFF5C518),
    VAN_WHITE("Beyaz Panelvan", 160f, 0xFFE2E8F0),
    COURIER_BIKE("Pide Motoru", 220f, 0xFF2DD4BF);

    companion object {
        fun fromRaw(raw: String): VehicleType =
            entries.firstOrNull { it.name == raw } ?: SEDAN_RED
    }
}

enum class RoomGameType(val label: String, val maxSeats: Int, val buyIn: Int, val desc: String) {
    OKEY("Okey", 4, 500, "Klasik 4 kişilik ıstaka masası"),
    OKEY_101("101 Okey", 4, 1000, "Per açmalı & katlamalı 101 salonu"),
    BATAK("Batak", 4, 750, "İhaleli koz oyunu"),
    BILLIARDS("Bilardo", 2, 600, "8-Top canlı masa");

    fun payoutForWin(): Long = when (this) {
        OKEY -> (buyIn * 2.8).toLong()
        OKEY_101 -> (buyIn * 3.0).toLong()
        BATAK -> (buyIn * 2.8).toLong()
        BILLIARDS -> (buyIn * 1.9).toLong()
    }

    companion object {
        fun fromRaw(raw: String): RoomGameType =
            entries.firstOrNull { it.name == raw } ?: OKEY
    }
}

data class MiniGameVenueRequest(
    val poiId: String,
    val venueName: String,
    val initialGame: RoomGameType,
    val roomId: String? = null
)

data class ActiveRoomSession(
    val roomId: String,
    val poiId: String,
    val venueName: String,
    val gameType: RoomGameType
)

object AlacamZones {
    const val ZONE_MEYDAN = "zone_meydan"
    const val ZONE_SAHIL = "zone_sahil"
    const val ZONE_BAFRA = "zone_bafra"
    const val ZONE_BATI = "zone_bati"
    const val DEFAULT_AOI_RADIUS = 280f
    const val STALE_TIMEOUT_MS = 20_000L

    val all: List<String> = listOf(ZONE_MEYDAN, ZONE_SAHIL, ZONE_BAFRA, ZONE_BATI)

    fun zoneForWorld(x: Float, y: Float): String = when {
        y < 320f -> ZONE_SAHIL
        y > 620f -> ZONE_BAFRA
        x < 400f -> ZONE_BATI
        else -> ZONE_MEYDAN
    }

    fun label(zoneId: String): String = when (zoneId) {
        ZONE_SAHIL -> "Sahil Şeridi"
        ZONE_BAFRA -> "Bafra Yolu"
        ZONE_BATI -> "Batı / Sanayi"
        else -> "Cumhuriyet Meydanı"
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Alaçamlı55",
    val walletBalance: Long = 25000L,
    val balance: Long = 25000L,
    val ownedProperties: List<String> = emptyList(),
    val rentedProperties: List<String> = emptyList(),
    @ServerTimestamp val lastRentTick: Timestamp? = null,
    @ServerTimestamp val lastShiftTick: Timestamp? = null,
    val ownedVehicles: List<String> = VehicleCatalog.STARTER_IDS,
    val activeVehicleId: String = "sedan_red",
    val vehicleStates: Map<String, Map<String, Long>> = VehicleCatalog.defaultStates(),
    val deliveriesCompleted: Long = 0L,
    val totalEarned: Long = 0L,
    val vehicleType: String = VehicleType.SEDAN_RED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveBalance: Long
        get() = walletBalance
}

data class VehicleSpec(
    val id: String,
    val label: String,
    val kind: String, // "CAR" | "BIKE"
    val price: Long,
    val maxSpeed: Float,
    val courierBonus: Long,
    val fuelCapacity: Int,
    val fullFuelCost: Long,
    val fullRepairCost: Long,
    val enumMapping: VehicleType
)

object VehicleCatalog {
    val STARTER_IDS = listOf("sedan_red", "courier_bike")

    val all: List<VehicleSpec> = listOf(
        VehicleSpec("sedan_red", "Kırmızı Sedan", "CAR", 0L, 22f, 0L, 100, 190L, 450L, VehicleType.SEDAN_RED),
        VehicleSpec("courier_bike", "55 Kurye Motoru", "BIKE", 0L, 25f, 120L, 75, 130L, 250L, VehicleType.COURIER_BIKE),
        VehicleSpec("hatchback", "Şehir Hatchback", "CAR", 9500L, 24f, 50L, 90, 160L, 350L, VehicleType.TAXI_YELLOW),
        VehicleSpec("van", "Ticari Minibüs", "CAR", 16000L, 20f, 150L, 140, 260L, 600L, VehicleType.VAN_WHITE),
        VehicleSpec("touring", "Touring Motor", "BIKE", 14500L, 29f, 180L, 95, 180L, 420L, VehicleType.COURIER_BIKE)
    )

    fun byId(id: String): VehicleSpec = all.firstOrNull { it.id == id } ?: all.first()

    fun defaultStates(): Map<String, Map<String, Long>> = mapOf(
        "sedan_red" to mapOf("fuel" to 100L, "damage" to 0L),
        "courier_bike" to mapOf("fuel" to 100L, "damage" to 0L)
    )

    fun fuelCost(spec: VehicleSpec, currentFuel: Int): Long {
        val missing = (100 - currentFuel.coerceIn(0, 100))
        if (missing <= 0) return 0L
        return ((missing / 100.0) * spec.fullFuelCost).toLong().coerceAtLeast(20L)
    }

    fun repairCost(spec: VehicleSpec, currentDamage: Int): Long {
        val dmg = currentDamage.coerceIn(0, 100)
        if (dmg <= 0) return 0L
        return ((dmg / 100.0) * spec.fullRepairCost).toLong().coerceAtLeast(30L)
    }
}

enum class JobType(val label: String, val baseReward: Long, val penaltyAmount: Long, val timeLimitSec: Int) {
    PIDE_DELIVERY("Pide Teslimatı", 650L, 180L, 75),
    MARKET_PARCEL("Market Paketi", 550L, 150L, 85),
    PROPERTY_CHECK("Mülk Bakım/Kontrol", 500L, 120L, 95);

    companion object {
        fun fromRaw(raw: String): JobType =
            entries.firstOrNull { it.name == raw } ?: PIDE_DELIVERY
    }
}

@Keep
@IgnoreExtraProperties
data class PropertyDoc(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val category: String = "Hizmet",
    val propertyType: String = "BUSINESS", // "BUSINESS" | "HOME"
    val street: String = "",
    val ownerId: String = "",
    val ownerName: String = "Belediye (Satılık)",
    val tenantId: String = "",
    val tenantName: String = "",
    val salePrice: Long = 15000L,
    val weeklyRent: Long = 1500L,
    val version: Long = 1L,
    val nameVersion: Long = 1L,
    val isForSale: Boolean = true,
    val isForRent: Boolean = true,
    val themeBgHex: String = "#1E3A5F",
    val themeFgHex: String = "#F5C518",
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isHome: Boolean get() = propertyType == "HOME"
    val isOwned: Boolean get() = ownerId.isNotEmpty()
    val isRented: Boolean get() = tenantId.isNotEmpty()
    val effectiveNameVersion: Long get() = if (nameVersion > version) nameVersion else version
}

@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deltaAmount: Long = 0L,
    val txType: String = "DELIVERY",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerPosition(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Oyuncu",
    val posX: Double = 600.0,
    val posY: Double = 460.0,
    val headingDeg: Double = 0.0,
    val vehicleType: String = VehicleType.SEDAN_RED.name,
    val zoneId: String = AlacamZones.ZONE_MEYDAN,
    val roomId: String = "",
    val publicVisible: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusinessPoi(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val category: String = "Hizmet",
    val street: String = "",
    val nameVersion: Long = 1L,
    val posX: Double = 0.0,
    val posY: Double = 0.0,
    val themeBgHex: String = "#1E3A5F",
    val themeFgHex: String = "#F5C518",
    val weeklyRent: Long = 1500L,
    val buyPrice: Long = 12000L,
    val ownerId: String = "",
    val ownerName: String = "Belediye (Satılık)",
    val interiorGame: String = "",
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusinessNameHistory(
    @DocumentId val id: String = "",
    val poiId: String = "",
    val oldName: String = "",
    val newName: String = "",
    val newVersion: Long = 1L,
    val changedByUid: String = "",
    val changedByName: String = "",
    val reason: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val gameType: String = RoomGameType.OKEY.name,
    val poiId: String = "poi_alacam_044",
    val roomTitle: String = "Alaçam Okey Masası",
    val hostUid: String = "",
    val hostName: String = "",
    val buyIn: Long = 500L,
    val maxSeats: Long = 4L,
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val status: String = "WAITING",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CourierOrder(
    val orderId: String,
    val fromPoiName: String,
    val targetPoiId: String,
    val targetPoiName: String,
    val targetX: Float,
    val targetY: Float,
    val rewardTry: Long,
    val maxSeconds: Float,
    val remainingSeconds: Float
)

object DefaultAlacamData {
    const val WORLD_WIDTH = 1200f
    const val WORLD_HEIGHT = 900f
    const val SPAWN_X = 600f
    const val SPAWN_Y = 505f
    const val PIDE_PICKUP_POI_ID = "poi_alacam_031"
    const val ADMIN_EMAIL = "merhabah5555@gmail.com"
    const val WEEKLY_RENT_INTERVAL_MS = 7L * 24L * 60L * 60L * 1000L
    const val BUSINESS_SHIFT_INTERVAL_MS = 120_000L // 2 dakika (oyun içi vardiya / komisyon)

    val canonicalBusinesses: List<BusinessPoi> = listOf(
        BusinessPoi(
            id = "poi_alacam_031",
            displayName = "Sahil Pide & Fırın",
            category = "Fırın",
            street = "Atatürk Cad. No:12",
            nameVersion = 1L,
            posX = 330.0,
            posY = 235.0,
            themeBgHex = "#0F4C5C",
            themeFgHex = "#F5C518",
            weeklyRent = 2200L,
            buyPrice = 18000L,
            ownerId = "",
            ownerName = "Belediye (Satılık)",
            interiorGame = ""
        ),
        BusinessPoi(
            id = "poi_alacam_014",
            displayName = "Kardeş Makası",
            category = "Hizmet",
            street = "Atatürk Cad. No:42",
            nameVersion = 1L,
            posX = 270.0,
            posY = 470.0,
            themeBgHex = "#7F1D1D",
            themeFgHex = "#FDE047",
            weeklyRent = 1400L,
            buyPrice = 11000L,
            ownerId = "",
            ownerName = "Belediye (Satılık)",
            interiorGame = ""
        ),
        BusinessPoi(
            id = "poi_alacam_022",
            displayName = "Karadeniz Kafe",
            category = "Kafe",
            street = "Atatürk Cad. No:18",
            nameVersion = 1L,
            posX = 910.0,
            posY = 470.0,
            themeBgHex = "#1E3A5F",
            themeFgHex = "#FB923C",
            weeklyRent = 1900L,
            buyPrice = 15500L,
            ownerId = "",
            ownerName = "Belediye (Satılık)",
            interiorGame = ""
        ),
        BusinessPoi(
            id = "poi_alacam_008",
            displayName = "Merkez Market",
            category = "Market",
            street = "Cumhuriyet Meydanı No:7",
            nameVersion = 1L,
            posX = 270.0,
            posY = 675.0,
            themeBgHex = "#14532D",
            themeFgHex = "#F5C518",
            weeklyRent = 1600L,
            buyPrice = 13500L,
            ownerId = "",
            ownerName = "Belediye (Satılık)",
            interiorGame = ""
        ),
        BusinessPoi(
            id = "poi_alacam_044",
            displayName = "Alaçam Oto Galeri",
            category = "Galeri",
            street = "Atatürk Cad. No:54",
            nameVersion = 1L,
            posX = 870.0,
            posY = 235.0,
            themeBgHex = "#312E81",
            themeFgHex = "#38BDF8",
            weeklyRent = 2500L,
            buyPrice = 22000L,
            ownerId = "",
            ownerName = "Belediye (Satılık)",
            interiorGame = "OKEY"
        ),
        BusinessPoi(
            id = "poi_alacam_052",
            displayName = "55 Kıraathane",
            category = "Oyun",
            street = "Atatürk Cad. No:88",
            nameVersion = 1L,
            posX = 910.0,
            posY = 675.0,
            themeBgHex = "#9F1239",
            themeFgHex = "#FDE047",
            weeklyRent = 2100L,
            buyPrice = 17500L,
            ownerId = "",
            ownerName = "Belediye (Satılık)",
            interiorGame = "BILLIARDS"
        )
    )

    // 6 Businesses + 4 Residential Homes (matches app/src/main/assets/alacam3d/index.html IDs)
    val canonicalProperties: List<PropertyDoc> = canonicalBusinesses.map { poi ->
        PropertyDoc(
            id = poi.id,
            displayName = poi.displayName,
            category = poi.category,
            propertyType = "BUSINESS",
            street = poi.street,
            ownerId = "",
            ownerName = "Belediye (Satılık)",
            tenantId = "",
            tenantName = "",
            salePrice = poi.buyPrice,
            weeklyRent = poi.weeklyRent,
            version = 1L,
            themeBgHex = poi.themeBgHex,
            themeFgHex = poi.themeFgHex,
            active = true
        )
    } + listOf(
        PropertyDoc(
            id = "ev_alacam_01",
            displayName = "Sahil Daire 1",
            category = "Konut (2+1)",
            propertyType = "HOME",
            street = "Geyikkoşan Bulv. No:2",
            ownerId = "",
            ownerName = "Belediye (Satılık)",
            tenantId = "",
            tenantName = "",
            salePrice = 14000L,
            weeklyRent = 1200L,
            version = 1L,
            themeBgHex = "#0B4F6C",
            themeFgHex = "#E0F2FE",
            active = true
        ),
        PropertyDoc(
            id = "ev_alacam_02",
            displayName = "Atatürk Apt. D:4",
            category = "Konut (3+1)",
            propertyType = "HOME",
            street = "Atatürk Cad. No:60",
            ownerId = "",
            ownerName = "Belediye (Satılık)",
            tenantId = "",
            tenantName = "",
            salePrice = 19500L,
            weeklyRent = 1650L,
            version = 1L,
            themeBgHex = "#7C2D12",
            themeFgHex = "#FFEDD5",
            active = true
        ),
        PropertyDoc(
            id = "ev_alacam_03",
            displayName = "Meydan Konut",
            category = "Konut (2+1)",
            propertyType = "HOME",
            street = "Cumhuriyet Meydanı No:11",
            ownerId = "",
            ownerName = "Belediye (Satılık)",
            tenantId = "",
            tenantName = "",
            salePrice = 16000L,
            weeklyRent = 1350L,
            version = 1L,
            themeBgHex = "#1E3A5F",
            themeFgHex = "#FEF08A",
            active = true
        ),
        PropertyDoc(
            id = "ev_alacam_04",
            displayName = "Bafra Cad. Ev",
            category = "Konut (1+1)",
            propertyType = "HOME",
            street = "Bafra Cad. No:24",
            ownerId = "",
            ownerName = "Belediye (Satılık)",
            tenantId = "",
            tenantName = "",
            salePrice = 9500L,
            weeklyRent = 850L,
            version = 1L,
            themeBgHex = "#365314",
            themeFgHex = "#ECFCCB",
            active = true
        )
    )
}
