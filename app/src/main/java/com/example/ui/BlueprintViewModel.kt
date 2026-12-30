package com.example.ui

import androidx.lifecycle.ViewModel
import com.example.data.BlueprintRepository
import com.example.model.AppTab
import com.example.model.CodeSnippetTab
import com.example.model.DeviceTier
import com.example.model.PoiSignItem
import com.example.model.RoadmapMilestone
import com.example.model.SignHistoryEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToInt

data class BlueprintUiState(
    val selectedTab: AppTab = AppTab.ARCHITECTURE,
    val selectedPacketFieldId: String = "pos",
    // Signboard simulator
    val poiSigns: List<PoiSignItem> = BlueprintRepository.initialPoiSigns,
    val selectedPoiId: String = BlueprintRepository.initialPoiSigns.first().poiId,
    val draftSignName: String = BlueprintRepository.initialPoiSigns.first().currentName,
    val draftReason: String = "Telif uyumu / kurgusal isim",
    val signHistory: List<SignHistoryEntry> = BlueprintRepository.initialHistory,
    val manifestVersion: Int = 148,
    val lastCacheAction: String = "Redis cache hazır • ETag: W/\"c_12_08-v148\"",
    // URP 60 FPS calculator
    val deviceTier: DeviceTier = DeviceTier.MID_RANGE,
    val dynamicShadows: Boolean = true,
    val aoiRadiusMeters: Int = 180,
    val visibleCrowds: Int = 24,
    val astcEnabled: Boolean = true,
    // VPS 500 CCU simulator
    val simulatedCcu: Int = 120,
    // Roadmap & Code
    val roadmap: List<RoadmapMilestone> = BlueprintRepository.initialRoadmap,
    val selectedCodeTab: CodeSnippetTab = CodeSnippetTab.MANIFEST_JSON
)

data class UrpBudgetMetrics(
    val cpuMs: Float,
    val gpuMs: Float,
    val networkMs: Float,
    val totalFrameMs: Float,
    val drawCalls: Int,
    val vramMb: Int,
    val estimatedFps: Int,
    val meetsTarget60: Boolean
)

data class VpsMetrics(
    val totalRamGb: Float,
    val cpuLoadPercent: Int,
    val osAndProxyGb: Float,
    val postgresGb: Float,
    val redisGb: Float,
    val apiAdminGb: Float,
    val gameWorkersGb: Float,
    val bandwidthMbps: Float,
    val statusLabel: String,
    val recommendedSplit: String
)

class BlueprintViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(BlueprintUiState())
    val uiState: StateFlow<BlueprintUiState> = _uiState.asStateFlow()

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectPacketField(fieldId: String) {
        _uiState.update { it.copy(selectedPacketFieldId = fieldId) }
    }

    fun selectPoi(poiId: String) {
        _uiState.update { state ->
            val target = state.poiSigns.firstOrNull { it.poiId == poiId } ?: return@update state
            state.copy(
                selectedPoiId = target.poiId,
                draftSignName = target.currentName
            )
        }
    }

    fun updateDraftSignName(name: String) {
        _uiState.update { it.copy(draftSignName = name.take(40)) }
    }

    fun updateDraftReason(reason: String) {
        _uiState.update { it.copy(draftReason = reason.take(64)) }
    }

    fun publishSignUpdate(): Boolean {
        val current = _uiState.value
        val trimmed = current.draftSignName.trim()
        if (trimmed.isEmpty()) return false
        val target = current.poiSigns.firstOrNull { it.poiId == current.selectedPoiId } ?: return false
        val newVersion = target.nameVersion + 1
        val newManifestVersion = current.manifestVersion + 1
        val reason = current.draftReason.trim().ifEmpty { "Admin Paneli güncellemesi" }

        val updatedSigns = current.poiSigns.map {
            if (it.poiId == target.poiId) {
                it.copy(currentName = trimmed, nameVersion = newVersion)
            } else {
                it
            }
        }
        val historyEntry = SignHistoryEntry(
            id = (current.signHistory.maxOfOrNull { it.id } ?: 100) + 1,
            poiId = target.poiId,
            oldName = target.currentName,
            newName = trimmed,
            newVersion = newVersion,
            adminUser = "admin_alacam",
            reason = reason,
            timestamp = "Şimdi"
        )
        _uiState.update {
            it.copy(
                poiSigns = updatedSigns,
                signHistory = listOf(historyEntry) + it.signHistory.take(7),
                manifestVersion = newManifestVersion,
                lastCacheAction = "DEL signs:${target.poiId} • Yeni ETag: W/\"c_12_08-v$newManifestVersion\""
            )
        }
        return true
    }

    fun selectDeviceTier(tier: DeviceTier) {
        _uiState.update { it.copy(deviceTier = tier) }
    }

    fun toggleDynamicShadows(enabled: Boolean) {
        _uiState.update { it.copy(dynamicShadows = enabled) }
    }

    fun updateAoiRadius(meters: Int) {
        _uiState.update { it.copy(aoiRadiusMeters = meters.coerceIn(100, 320)) }
    }

    fun updateVisibleCrowds(count: Int) {
        _uiState.update { it.copy(visibleCrowds = count.coerceIn(8, 60)) }
    }

    fun toggleAstc(enabled: Boolean) {
        _uiState.update { it.copy(astcEnabled = enabled) }
    }

    fun updateSimulatedCcu(ccu: Int) {
        _uiState.update { it.copy(simulatedCcu = ccu.coerceIn(20, 500)) }
    }

    fun toggleMilestone(id: String) {
        _uiState.update { state ->
            state.copy(
                roadmap = state.roadmap.map { m ->
                    if (m.id == id) m.copy(isCompleted = !m.isCompleted) else m
                }
            )
        }
    }

    fun selectCodeTab(tab: CodeSnippetTab) {
        _uiState.update { it.copy(selectedCodeTab = tab) }
    }

    fun calculateUrpBudget(state: BlueprintUiState): UrpBudgetMetrics {
        val tier = state.deviceTier
        val radiusFactor = (state.aoiRadiusMeters - 100) / 220f
        val crowdFactor = state.visibleCrowds / 60f

        val shadowGpuCost = if (state.dynamicShadows) 2.6f else 0.7f
        val shadowCpuCost = if (state.dynamicShadows) 1.3f else 0.4f
        val astcPenaltyMs = if (state.astcEnabled) 0f else 1.8f
        val astcVramMultiplier = if (state.astcEnabled) 1.0f else 1.85f

        val cpuMs = tier.baseCpuMs + radiusFactor * 2.4f + crowdFactor * 3.1f + shadowCpuCost
        val gpuMs = tier.baseGpuMs + radiusFactor * 2.9f + crowdFactor * 2.2f + shadowGpuCost + astcPenaltyMs
        val networkMs = 0.5f + crowdFactor * 0.9f
        val totalMs = maxOf(cpuMs, gpuMs) + networkMs * 0.4f

        val drawCalls = (58 + radiusFactor * 55 + crowdFactor * 48 + if (state.dynamicShadows) 22 else 0).roundToInt()
        val vramMb = ((360 + radiusFactor * 180 + crowdFactor * 140) * astcVramMultiplier).roundToInt()
        val fps = (1000f / maxOf(totalMs, 1f)).roundToInt().coerceIn(20, 60)

        return UrpBudgetMetrics(
            cpuMs = cpuMs,
            gpuMs = gpuMs,
            networkMs = networkMs,
            totalFrameMs = totalMs,
            drawCalls = drawCalls,
            vramMb = vramMb,
            estimatedFps = fps,
            meetsTarget60 = totalMs <= 16.6f && vramMb <= tier.vramBudgetMb && drawCalls <= tier.drawCallCeiling + 35
        )
    }

    fun calculateVpsMetrics(ccu: Int): VpsMetrics {
        val osAndProxy = 0.85f
        val postgres = 1.6f + (ccu / 500f) * 0.8f
        val redis = 0.45f + (ccu / 500f) * 0.55f
        val apiAdmin = 0.8f + (ccu / 500f) * 0.45f
        // Open world + ~30% players in Okey/101/Batak/Billiards rooms
        val gameWorkers = 0.7f + (ccu / 500f) * 5.2f
        val totalRam = osAndProxy + postgres + redis + apiAdmin + gameWorkers

        val cpuLoad = (18 + (ccu / 500f) * 145).roundToInt().coerceAtMost(185)
        // Avg 24B * 10Hz * ~18 visible AOI neighbors -> ~4.3 KB/s down per player (plus room msgs)
        val bandwidthMbps = (ccu * 0.042f)

        val (status, recommendation) = when {
            ccu <= 80 -> "GÜVENLİ (Tek 8 GB VPS)" to
                "Mevcut 4 vCPU / 8 GB VPS pilot ve kapalı beta için yeterli. Swap 2 GB açık tutun."
            ccu <= 160 -> "SINIRDA (Sarı Bölge)" to
                "CPU spike riski başlar. PostgreSQL paylaşımlı buffer'ı 1.5 GB'a kilitleyip oyun shard'ını ayrı VPS'e taşıyın."
            ccu <= 300 -> "DARBOĞAZ (Ölçekleme Zorunlu)" to
                "Tek 8 GB VPS yetersiz. Faz B mimarisine geçin: 2x Game Shard + ayrı PG/Redis + CDN."
            else -> "AŞIRI YÜK (Küme Şart)" to
                "500 CCU için Faz C kümesi gerekir: 3-4x Shard (120-150 CCU/shard), 2x Masa Worker, Managed/Dedicated DB."
        }

        return VpsMetrics(
            totalRamGb = totalRam,
            cpuLoadPercent = cpuLoad,
            osAndProxyGb = osAndProxy,
            postgresGb = postgres,
            redisGb = redis,
            apiAdminGb = apiAdmin,
            gameWorkersGb = gameWorkers,
            bandwidthMbps = bandwidthMbps,
            statusLabel = status,
            recommendedSplit = recommendation
        )
    }
}
