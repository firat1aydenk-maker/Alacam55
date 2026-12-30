package com.example.data

import com.example.model.LifecycleRule
import com.example.model.MiniGameRoomSpec
import com.example.model.PacketField
import com.example.model.PoiSignItem
import com.example.model.RoadmapMilestone
import com.example.model.ScaleStage
import com.example.model.SchemaTableSpec
import com.example.model.SignHistoryEntry
import com.example.model.UrpGuideline

object BlueprintRepository {

    val systemAsciiDiagram: String = """
+-----------------------------------------------------------------------+
|  ANDROID İSTEMCİ (Unity URP Mobile • ARM64 • Dokunmatik uGUI/Toolkit) |
|  [Addressables/Chunk] [Dynamic Sign Cache] [ModalStack] [Net Client]  |
+-------------------+---------------------------+-----------------------+
                    | HTTPS/TLS (REST + ETag)   | UDP (KCP/LiteNetLib)
                    |                           | + WSS (Masa Odaları)
                    v                           v
+-----------------------------------------------------------------------+
|                 EDGE / REVERSE PROXY (Caddy / Nginx)                  |
|      TLS 1.3 • Rate Limit • /api/* • /cdn/signs/* • /ws/rooms/*       |
+----+-----------------------+------------------------+-----------------+
     |                       |                        |
     v                       v                        v
+-----------+   +-------------------------+   +-------------------------+
| API/AUTH  |   | AÇIK DÜNYA SHARD POOL   |   | MASA OYUNU WORKER POOL  |
| ADMIN WEB |   | (C# .NET / Go headless) |   | (Node/TS Colyseus/WS)   |
| (Node/TS) |   |                         |   |                         |
|           |   | • Grid: 120x120m hücre  |   | • Okey   (1-2 Hz event) |
| • JWT/SID |   | • AOI: 3x3 (360x360m)   |   | • 101    (1-2 Hz event) |
| • Tabela  |   | • 20 Hz tick, 10 Hz tx  |   | • Batak  (event-driven) |
| • Mülk    |   | • Max 120-150 CCU/shard |   | • Bilardo (20 Hz fizik) |
| • Ekonomi |   | • Otoritatif hareket    |   | • İzole crash domain    |
+-----+-----+   +------------+------------+   +------------+------------+
      |                      |                             |
      +----------------------+-----------------------------+
                             |
              +--------------+--------------+
              |                             |
              v                             v
   +---------------------+       +---------------------+
   |    REDIS 7 (RAM)    |       |  POSTGRESQL 16      |
   | • Redlock mülk/kira |       | • pois / businesses |
   | • Tabela v-hash     |       | • name_history      |
   | • Session & pub/sub |       | • leases / tx_log   |
   | • Oda eşleşme       |       | • Otoritatif ledger |
   +---------------------+       +---------------------+
""".trimIndent()

    val packetFields: List<PacketField> = listOf(
        PacketField(
            id = "hdr",
            name = "MsgType + Seq",
            offset = "0..1",
            byteSize = 2,
            typeLabel = "uint8 + uint8",
            description = "Paket tipi (0x12 TransformDelta) ve sıra numarası; eski UDP paketlerini ayıklar.",
            quantization = "Sabit 2B başlık",
            accentHex = 0xFFF5C518
        ),
        PacketField(
            id = "eid",
            name = "EntityId",
            offset = "2..5",
            byteSize = 4,
            typeLabel = "uint32",
            description = "Oyuncu, araç veya kurye motoru için shard içi benzersiz kimlik.",
            quantization = "4 milyar kapasite",
            accentHex = 0xFF38BDF8
        ),
        PacketField(
            id = "pos",
            name = "Pos (X, Y, Z)",
            offset = "6..11",
            byteSize = 6,
            typeLabel = "int16 x 3",
            description = "Alaçam merkez (~2.4 x 2.0 km) yerel orijininde 1 cm hassasiyetle değil 5 cm / 10 cm adım ile sıkıştırılmış konum.",
            quantization = "±3.2 km @ 0.1m adım",
            accentHex = 0xFF2DD4BF
        ),
        PacketField(
            id = "rot",
            name = "Yaw + Pitch",
            offset = "12..13",
            byteSize = 2,
            typeLabel = "uint12 + uint4",
            description = "Yatay yönelim 0.088° hassasiyetle; araç eğimi yalnızca 16 kademe.",
            quantization = "2B bit-packed",
            accentHex = 0xFFFB923C
        ),
        PacketField(
            id = "vel",
            name = "VelXZ",
            offset = "14..17",
            byteSize = 4,
            typeLabel = "int16 x 2",
            description = "İstemci dead-reckoning / interpolasyon hız vektörü (cm/s).",
            quantization = "±327 m/s",
            accentHex = 0xFF4ADE80
        ),
        PacketField(
            id = "flg",
            name = "State + Anim",
            offset = "18..19",
            byteSize = 2,
            typeLabel = "uint16 bitmask",
            description = "Yürüme, koşma, araçta, pide taşıma, kapı etkileşimi ve siren bayrakları.",
            quantization = "16 durum biti",
            accentHex = 0xFFE11D48
        ),
        PacketField(
            id = "tick",
            name = "ServerTickDelta",
            offset = "20..23",
            byteSize = 4,
            typeLabel = "uint32",
            description = "İstemci jitter buffer ve snapshot interpolasyonu için sunucu tick damgası.",
            quantization = "50 ms/tick",
            accentHex = 0xFFA78BFA
        )
    )

    val miniGameRooms: List<MiniGameRoomSpec> = listOf(
        MiniGameRoomSpec(
            gameName = "Okey",
            seats = "4 Oyuncu (izleyici ops.)",
            tickRate = "Olay güdümlü (~1-2 Hz)",
            transport = "WSS (JSON/MsgPack)",
            ramPerRoomMb = "~1.5 MB / masa",
            authorityRule = "Taş destesi CSPRNG ile sunucuda karılır; istemciye yalnızca kendi ıstakası gönderilir.",
            reconnectWindow = "90 sn koltuk rezervi + bot devri"
        ),
        MiniGameRoomSpec(
            gameName = "101 Okey",
            seats = "4 Oyuncu (eşli / tek)",
            tickRate = "Olay güdümlü (~1-2 Hz)",
            transport = "WSS (MsgPack)",
            ramPerRoomMb = "~1.8 MB / masa",
            authorityRule = "Per açma (101 eşiği), işleme ve ceza puanları sunucuda doğrulanır.",
            reconnectWindow = "90 sn + otomatik taş atma"
        ),
        MiniGameRoomSpec(
            gameName = "Batak (İhaleli)",
            seats = "4 Oyuncu",
            tickRate = "Olay güdümlü (<1 Hz)",
            transport = "WSS (MsgPack)",
            ramPerRoomMb = "~1.2 MB / masa",
            authorityRule = "İhale, koz seçimi ve renk takip zorunluluğu sunucu kural motorunda denetlenir.",
            reconnectWindow = "60 sn + el kaybı koruma"
        ),
        MiniGameRoomSpec(
            gameName = "Bilardo (8-Top)",
            seats = "2 Oyuncu + 6 izleyici",
            tickRate = "20 Hz deterministik adım",
            transport = "WSS (binary snapshot)",
            ramPerRoomMb = "~3.2 MB / masa",
            authorityRule = "Vuruş açısı/güç doğrulanır; 2D sert cisim fiziği worker'da koşturulur, sonuç cüzdan API'sine işlenir.",
            reconnectWindow = "45 sn + süre aşımı hükmen"
        )
    )

    val lifecycleRules: List<LifecycleRule> = listOf(
        LifecycleRule(
            id = "lc_pause",
            hookName = "OnApplicationPause(true/false)",
            title = "Arka Plan & Soket Koruması",
            detail = "Uygulama arka plana düştüğünde açık dünya UDP heartbeat 15 sn'de dondurulur, dönüşte resume token ile AOI yeniden senkronize edilir. Masa oyununda 'away' bayrağı gönderilir.",
            severity = "KRİTİK"
        ),
        LifecycleRule(
            id = "lc_kb",
            hookName = "TouchScreenKeyboard",
            title = "Mobil Klavye & SafeArea",
            detail = "Sohbet, kira teklifi ve tabela arama kutularında Native klavye yüksekliği ölçülerek yalnızca aktif panel yukarı kaydırılır; input filtresi 64 karakter ve Türkçe UTF-8 normalizasyonludur.",
            severity = "YÜKSEK"
        ),
        LifecycleRule(
            id = "lc_back",
            hookName = "ModalStack (Android Back)",
            title = "Deterministik Geri Tuşu Yığını",
            detail = "Her UI katmanı (Klavye -> Dialog -> Mülk Paneli -> Harita -> Çıkış Onayı) tek bir LIFO ModalStack'e kaydolur. Donanım geri tuşu önce üst katmanı kapatır, oyundan yanlışlıkla çıkışı önler.",
            severity = "KRİTİK"
        ),
        LifecycleRule(
            id = "lc_net",
            hookName = "NetworkReachability",
            title = "Wi-Fi ↔ 4.5G Geçiş Dayanıklılığı",
            detail = "IP değiştiğinde KCP conv/session anahtarıyla reconnect yapılır; ekonomi işlemleri idempotency-key taşıdığı için çift kira/ödeme oluşmaz.",
            severity = "YÜKSEK"
        )
    )

    val initialPoiSigns: List<PoiSignItem> = listOf(
        PoiSignItem(
            poiId = "poi_alacam_014",
            currentName = "Kardeş Makası Kuaför",
            category = "Hizmet",
            districtStreet = "Atatürk Cad. No:42",
            nameVersion = 4,
            signThemeHex = 0xFF7F1D1D,
            accentHex = 0xFFFDE047,
            weeklyRentTry = 14500,
            ownerTag = "Oyuncu #184"
        ),
        PoiSignItem(
            poiId = "poi_alacam_022",
            currentName = "Karadeniz Kuru Fasulyeci",
            category = "Restoran",
            districtStreet = "Bafra Cad. No:18",
            nameVersion = 7,
            signThemeHex = 0xFF1E3A5F,
            accentHex = 0xFFFB923C,
            weeklyRentTry = 22000,
            ownerTag = "Oyuncu #092"
        ),
        PoiSignItem(
            poiId = "poi_alacam_008",
            currentName = "Kuzey Mont Giyim",
            category = "Mağaza",
            districtStreet = "Çarşı İçi Sk. No:7",
            nameVersion = 2,
            signThemeHex = 0xFF312E81,
            accentHex = 0xFF38BDF8,
            weeklyRentTry = 18000,
            ownerTag = "Belediye (Satılık)"
        ),
        PoiSignItem(
            poiId = "poi_alacam_031",
            currentName = "Sahil Pide & Kurye",
            category = "Yemek / Görev",
            districtStreet = "Geyikkoşan Bulv. No:5",
            nameVersion = 5,
            signThemeHex = 0xFF0F4C5C,
            accentHex = 0xFFF5C518,
            weeklyRentTry = 28500,
            ownerTag = "Oyuncu #011"
        ),
        PoiSignItem(
            poiId = "poi_alacam_044",
            currentName = "Alaçam Kıraathanesi",
            category = "Masa Odası (Okey/101)",
            districtStreet = "Cumhuriyet Meydanı No:3",
            nameVersion = 3,
            signThemeHex = 0xFF14532D,
            accentHex = 0xFFF5C518,
            weeklyRentTry = 31000,
            ownerTag = "Oyuncu #255"
        )
    )

    val initialHistory: List<SignHistoryEntry> = listOf(
        SignHistoryEntry(
            id = 101,
            poiId = "poi_alacam_022",
            oldName = "Merkez Lokantası",
            newName = "Karadeniz Kuru Fasulyeci",
            newVersion = 7,
            adminUser = "admin_alacam",
            reason = "Telif/marka güncellemesi",
            timestamp = "Bugün 11:42"
        ),
        SignHistoryEntry(
            id = 102,
            poiId = "poi_alacam_014",
            oldName = "Elit Erkek Berber",
            newName = "Kardeş Makası Kuaför",
            newVersion = 4,
            adminUser = "mod_omer",
            reason = "Kurgusal isim standardı",
            timestamp = "Dün 18:15"
        )
    )

    val schemaTables: List<SchemaTableSpec> = listOf(
        SchemaTableSpec(
            tableName = "pois",
            purpose = "OSM kaynaklı fiziksel harita noktaları (bina, dükkan, masa girişi, kurye noktası)",
            primaryKey = "poi_id (TEXT)",
            columns = listOf(
                "poi_id" to "TEXT PK (ör. poi_alacam_014)",
                "osm_way_id" to "BIGINT NULL (lisans/atıf izi)",
                "chunk_key" to "TEXT (ör. c_12_08)",
                "pos_x/y/z" to "REAL NOT NULL",
                "facade_type" to "SMALLINT (modüler cephe ID)",
                "has_interior" to "BOOLEAN (Okey/101/Batak/Bilardo)",
                "name_version" to "INT NOT NULL DEFAULT 1"
            ),
            indexNote = "IDX(chunk_key), IDX(name_version) -> Delta manifest sorgusu < 3 ms"
        ),
        SchemaTableSpec(
            tableName = "businesses",
            purpose = "Aktif işletme adı, tabela teması, kategori ve kira tabanı",
            primaryKey = "business_id (UUID)",
            columns = listOf(
                "business_id" to "UUID PK",
                "poi_id" to "TEXT UNIQUE FK -> pois",
                "display_name" to "VARCHAR(48) NOT NULL",
                "name_version" to "INT NOT NULL",
                "theme_bg_hex" to "CHAR(7) (#1E3A5F)",
                "theme_fg_hex" to "CHAR(7) (#F5C518)",
                "weekly_rent_minor" to "BIGINT (kuruş/oyun parası)",
                "is_trademark_cleared" to "BOOLEAN NOT NULL"
            ),
            indexNote = "Unique FK üzerinde tek satır güncelleme + Redis invalidation"
        ),
        SchemaTableSpec(
            tableName = "business_name_history",
            purpose = "Admin Paneli tabela değişiklik denetim izi (telif itirazı & rollback)",
            primaryKey = "history_id (BIGSERIAL)",
            columns = listOf(
                "history_id" to "BIGSERIAL PK",
                "poi_id" to "TEXT FK -> pois",
                "old_name" to "VARCHAR(48)",
                "new_name" to "VARCHAR(48)",
                "new_version" to "INT NOT NULL",
                "admin_id" to "UUID NOT NULL",
                "reason" to "TEXT (telif / yazım / etkinlik)",
                "changed_at" to "TIMESTAMPTZ DEFAULT now()"
            ),
            indexNote = "Append-only tablo; silme yetkisi uygulama rolünde kapalı"
        ),
        SchemaTableSpec(
            tableName = "properties & leases",
            purpose = "Mülk sahipliği, haftalık kira kontratı ve devir kilidi",
            primaryKey = "property_id / lease_id",
            columns = listOf(
                "property_id" to "UUID PK (poi_id FK)",
                "owner_user_id" to "UUID NULL",
                "status" to "ENUM('FOR_SALE','LEASED','LOCKED')",
                "lease_expires_at" to "TIMESTAMPTZ",
                "version" to "INT (Optimistic Locking)",
                "idempotency_key" to "UUID UNIQUE (tx_ledger)"
            ),
            indexNote = "Redis lock:prop:{id} NX PX 5000 + PostgreSQL SELECT ... FOR UPDATE"
        ),
        SchemaTableSpec(
            tableName = "wallet_ledger",
            purpose = "Çift taraflı otoritatif oyun ekonomisi defteri (asla bakiye += doğrudan yazılmaz)",
            primaryKey = "entry_id (BIGSERIAL)",
            columns = listOf(
                "entry_id" to "BIGSERIAL PK",
                "user_id" to "UUID FK",
                "delta_minor" to "BIGINT (+/-)",
                "tx_type" to "ENUM('RENT','DELIVERY','TABLE_WIN','SALE')",
                "ref_id" to "TEXT (room_id / order_id)",
                "idempotency_key" to "UUID UNIQUE",
                "created_at" to "TIMESTAMPTZ"
            ),
            indexNote = "Günlük bakiye uzlaştırma (reconciliation) cron'u ile hile tespiti"
        )
    )

    val urpGuidelines: List<UrpGuideline> = listOf(
        UrpGuideline(
            title = "Chunk & Addressables Akışı",
            targetMetric = "120×120 m / < 8 MB",
            summary = "Alaçam merkez (~2.4×2.0 km) yaklaşık 320 hücreye bölünür; 3×3 aktif + 1 halka prefetch edilir.",
            bulletPoints = listOf(
                "Ana APK yalnızca çekirdek UI, karakterler ve meydan başlangıç chunk'ını taşır (< 95 MB).",
                "Bina cepheleri, araçlar ve sokak propları uzak Addressables bundle'larından async yüklenir.",
                "Dinamik tabelalar APK'ya gömülmez; manifest + küçük Texture2D/TMP font atlası ile güncellenir."
            )
        ),
        UrpGuideline(
            title = "ASTC Doku Atlasları & Shader",
            targetMetric = "ASTC 6×6 / 8×8",
            summary = "Dükkan cepheleri, sarı dubalar, Türk bayrakları ve kaldırım taşları tek 2048² atlası paylaşır.",
            bulletPoints = listOf(
                "Statik binalarda URP Simple Lit (baked lightmap + vertex color varyasyonu).",
                "Tabelalar için tek shader + MaterialPropertyBlock / Dynamic Atlas (SRP Batcher uyumlu).",
                "Şeffaf cam/tente overdraw'ı en fazla 2 katmanla sınırlandırılır."
            )
        ),
        UrpGuideline(
            title = "LOD / HLOD & Occlusion Culling",
            targetMetric = "LOD0 → HLOD @ 220 m",
            summary = "Dar çarşı sokaklarında Umbra Occlusion, bulvarlarda agresif HLOD mesafeleri kullanılır.",
            bulletPoints = listOf(
                "LOD0 (< 45 m): Tam balkon, tente, tabela çerçevesi.",
                "LOD1 (45-120 m): Basitleştirilmiş kutu cephe, sade pencere.",
                "HLOD (> 180 m): Mahalle bloğu başına tek birleşik mesh + 256² atlas."
            )
        ),
        UrpGuideline(
            title = "GPU Instancing & Object Pooling",
            targetMetric = "≤ 130 Draw Call (Orta)",
            summary = "Sokak lambaları, sarı dubalar, ağaçlar, bayrak dizileri ve trafik araçları instanced çizilir.",
            bulletPoints = listOf(
                "Aynı prefab için Instantiate/Destroy yasak; NPC, araç, partikül ve pide kutusu havuzlanır.",
                "Uzak NPC'ler SkinnedMesh yerine 15 FPS animasyonlu düşük kemik / vertex-anim kullanır."
            )
        ),
        UrpGuideline(
            title = "GC-Free C# & Bellek Disiplini",
            targetMetric = "0 B / frame (Update)",
            summary = "Android IL2CPP üzerinde 60 FPS takılmalarının bir numaralı sebebi her kare heap allocation'dır.",
            bulletPoints = listOf(
                "Update/FixedUpdate içinde LINQ, closure lambda, string birleştirme ve boxing yasak.",
                "Ağ paketleri ArrayPool<byte> ve struct/Span<byte> ile serileştirilir.",
                "Dinamik tabela metinleri TextMeshPro SetCharArray() veya ön-pişirilmiş UI atlasıyla güncellenir."
            )
        )
    )

    val scaleStages: List<ScaleStage> = listOf(
        ScaleStage(
            stageName = "Faz A — Mevcut VPS (Pilot)",
            ccuRange = "1 – 80 CCU",
            topology = "Tek Linux 4 vCPU / 8 GB RAM VPS (Docker Compose: Caddy, API/Admin, PG16, Redis, 1 shard + 1 oda worker)",
            monthlyCostNote = "Ek maliyet yok (mevcut VPS)",
            keySplit = "Kapalı beta, tabela/Admin doğrulama, masa oyunu kuralları ve yük testi."
        ),
        ScaleStage(
            stageName = "Faz B — Ayrılmış Veri Katmanı",
            ccuRange = "80 – 250 CCU",
            topology = "Mevcut 8 GB VPS: API/Admin/PG/Redis  |  Yeni 4 vCPU 8 GB Node: 2x Açık Dünya Shard + Masa Worker  |  Object Storage + CDN",
            monthlyCostNote = "+1 oyun sunucusu + CDN",
            keySplit = "Fizik/tick CPU yükü ve UDP bant genişliği veritabanından ayrılır."
        ),
        ScaleStage(
            stageName = "Faz C — Tam 500 CCU Kümesi",
            ccuRange = "250 – 500+ CCU",
            topology = "Managed/Dedicated PG16 + Redis (8 GB)  |  3-4x Game Shard (120-150 CCU/shard)  |  2x Masa Worker (Okey/101/Batak/Bilardo)  |  Stateless API/Admin (2x)",
            monthlyCostNote = "Yatay ölçekli canlı küme",
            keySplit = "Tek hata noktası kalkar; Alaçam merkez 2-3 bölgesel shard'a veya dinamik kanal (Channel 1..4) yapısına bölünür."
        )
    )

    val initialRoadmap: List<RoadmapMilestone> = listOf(
        RoadmapMilestone(
            id = "m1",
            phase = "Faz 1 • MVP",
            weekRange = "Hafta 1–4",
            title = "OSM Alaçam İçe Aktarım & Modüler Bloklar",
            deliverables = "OSM GeoJSON -> Unity araç zinciri, 120m chunk ızgarası, meydan + 2 ana cadde, temel URP shader & ASTC atlas.",
            exitCriteria = "Orta seviye Android telefonda boş haritada sabit 60 FPS (< 14 ms)."
        ),
        RoadmapMilestone(
            id = "m2",
            phase = "Faz 1 • MVP",
            weekRange = "Hafta 5–7",
            title = "Dinamik Tabela & Admin Paneli V1",
            deliverables = "PostgreSQL pois/businesses/history, Redis invalidation, REST manifest + ETag, istemci runtime tabela değiştirici.",
            exitCriteria = "APK derlemeden tek dükkan tabelası < 5 sn içinde istemcide güncellenir."
        ),
        RoadmapMilestone(
            id = "m3",
            phase = "Faz 2 • Pilot",
            weekRange = "Hafta 8–11",
            title = "Açık Dünya Shard, Kurye & Mülk Kilidi",
            deliverables = "AOI 3x3, 24B binary TransformDelta, pide teslim görevi, Redlock + wallet_ledger ile kira ödeme.",
            exitCriteria = "8 GB VPS üzerinde 60 bot + 20 gerçek cihaz ile p95 RTT < 85 ms."
        ),
        RoadmapMilestone(
            id = "m4",
            phase = "Faz 2 • Pilot",
            weekRange = "Hafta 12–15",
            title = "İzole Masa Odaları (Okey & 101 Pilot)",
            deliverables = "Ayrı Node/TS WebSocket worker, sunucu otoritatif taş dağıtımı, 90 sn reconnect token.",
            exitCriteria = "Bir masa worker'ı yeniden başlatıldığında açık dünya oyuncuları düşmez."
        ),
        RoadmapMilestone(
            id = "m5",
            phase = "Faz 3 • Tam Alaçam",
            weekRange = "Hafta 16–20",
            title = "Tüm Merkez, Batak/Bilardo & 500 CCU Yük Testi",
            deliverables = "Köyler hariç tüm Alaçam binaları/HLOD, Batak & 20 Hz Bilardo, k6/headless bot ile 500 CCU stres testi, yatay shard ayrımı.",
            exitCriteria = "500 CCU'da CPU < %70, p99 API < 180 ms, Android bellek < 1.1 GB."
        )
    )
}
