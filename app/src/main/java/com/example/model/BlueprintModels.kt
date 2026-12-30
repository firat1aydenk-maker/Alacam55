package com.example.model

import androidx.compose.ui.graphics.Color

enum class AppTab(val route: String, val label: String) {
    ARCHITECTURE("architecture", "Mimari"),
    DATA_SIGNS("data_signs", "Veri & Tabela"),
    URP_PERF("urp_perf", "URP 60 FPS"),
    VPS_SCALE("vps_scale", "VPS & 500"),
    ROADMAP_CODE("roadmap_code", "Yol & Kod")
}

data class PacketField(
    val id: String,
    val name: String,
    val offset: String,
    val byteSize: Int,
    val typeLabel: String,
    val description: String,
    val quantization: String,
    val accentHex: Long
)

data class MiniGameRoomSpec(
    val gameName: String,
    val seats: String,
    val tickRate: String,
    val transport: String,
    val ramPerRoomMb: String,
    val authorityRule: String,
    val reconnectWindow: String
)

data class LifecycleRule(
    val id: String,
    val hookName: String,
    val title: String,
    val detail: String,
    val severity: String
)

data class PoiSignItem(
    val poiId: String,
    val currentName: String,
    val category: String,
    val districtStreet: String,
    val nameVersion: Int,
    val signThemeHex: Long,
    val accentHex: Long,
    val weeklyRentTry: Int,
    val ownerTag: String
)

data class SignHistoryEntry(
    val id: Int,
    val poiId: String,
    val oldName: String,
    val newName: String,
    val newVersion: Int,
    val adminUser: String,
    val reason: String,
    val timestamp: String
)

data class SchemaTableSpec(
    val tableName: String,
    val purpose: String,
    val primaryKey: String,
    val columns: List<Pair<String, String>>,
    val indexNote: String
)

enum class DeviceTier(
    val label: String,
    val socExample: String,
    val ramGb: Int,
    val baseCpuMs: Float,
    val baseGpuMs: Float,
    val drawCallCeiling: Int,
    val vramBudgetMb: Int
) {
    LOW_END("Giriş (4 GB)", "Snapdragon 680 / Helio G88", 4, 8.2f, 10.6f, 95, 650),
    MID_RANGE("Orta (6 GB)", "Dimensity 7050 / SD 778G", 6, 5.4f, 6.9f, 150, 950),
    FLAGSHIP("Üst (8+ GB)", "Snapdragon 8 Gen 2+", 8, 3.2f, 4.1f, 240, 1400)
}

data class UrpGuideline(
    val title: String,
    val targetMetric: String,
    val summary: String,
    val bulletPoints: List<String>
)

data class ScaleStage(
    val stageName: String,
    val ccuRange: String,
    val topology: String,
    val monthlyCostNote: String,
    val keySplit: String
)

data class RoadmapMilestone(
    val id: String,
    val phase: String,
    val weekRange: String,
    val title: String,
    val deliverables: String,
    val exitCriteria: String,
    val isCompleted: Boolean = false
)

enum class CodeSnippetTab(val label: String, val language: String) {
    MANIFEST_JSON("Manifest JSON", "JSON"),
    POSTGRES_DDL("PostgreSQL", "SQL"),
    UNITY_CS("Unity C#", "C#"),
    NODE_TS("Room TS", "TypeScript")
}

data class CodeSnippet(
    val tab: CodeSnippetTab,
    val title: String,
    val subtitle: String,
    val code: String
)
