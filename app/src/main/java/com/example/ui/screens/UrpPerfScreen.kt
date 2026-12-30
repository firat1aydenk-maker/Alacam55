package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BlueprintRepository
import com.example.model.DeviceTier
import com.example.ui.BlueprintUiState
import com.example.ui.UrpBudgetMetrics
import com.example.ui.components.BlueprintCard
import com.example.ui.components.MetricPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import kotlin.math.roundToInt

@Composable
fun UrpPerfScreen(
    uiState: BlueprintUiState,
    metrics: UrpBudgetMetrics,
    onSelectTier: (DeviceTier) -> Unit,
    onToggleShadows: (Boolean) -> Unit,
    onAoiRadiusChange: (Int) -> Unit,
    onCrowdCountChange: (Int) -> Unit,
    onToggleAstc: (Boolean) -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_roundabout_view_1798632863756)
    } else {
        null
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                SectionHeader(
                    badge = "Unity URP • 60 FPS Bütçesi",
                    title = "Android Performans Simülatörü",
                    subtitle = "16.6 ms kare bütçesini cihaz sınıfı, AOI yarıçapı, gölge ve ASTC sıkıştırmasına göre test edin."
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeviceTier.entries.forEach { tier ->
                        FilterChip(
                            selected = uiState.deviceTier == tier,
                            onClick = { onSelectTier(tier) },
                            label = {
                                Text(
                                    text = tier.label,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("device_tier_${tier.name.lowercase()}")
                        )
                    }
                }
            }

            item {
                FrameBudgetResultCard(
                    tier = uiState.deviceTier,
                    metrics = metrics
                )
            }

            item {
                BlueprintCard {
                    Text(
                        text = "Sahne Parametreleri",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "AOI Görüş Yarıçapı: ${uiState.aoiRadiusMeters} m",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = uiState.aoiRadiusMeters.toFloat(),
                        onValueChange = { onAoiRadiusChange(it.roundToInt()) },
                        valueRange = 100f..320f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("aoi_radius_slider")
                    )

                    Text(
                        text = "Görünür Oyuncu / NPC / Araç: ${uiState.visibleCrowds}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = uiState.visibleCrowds.toFloat(),
                        onValueChange = { onCrowdCountChange(it.roundToInt()) },
                        valueRange = 8f..60f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.testTag("crowd_count_slider")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dinamik Gölge (Cascaded)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Kapalıyken baked lightmap + blob shadow kullanılır.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.dynamicShadows,
                            onCheckedChange = onToggleShadows,
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.testTag("dynamic_shadows_switch")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ASTC 6×6 / 8×8 Doku Atlası",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Kapatılırsa VRAM ≈ %85 artar, bant genişliği düşer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.astcEnabled,
                            onCheckedChange = onToggleAstc,
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.testTag("astc_switch")
                        )
                    }
                }
            }

            item {
                BlueprintCard {
                    Text(
                        text = "Hedef Görsel Estetik Referansı (Samsun 55 → Alaçam 55)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Temiz asfalt, sarı dubalar, kırmızı-beyaz kamu cepheleri ve düşük poligonlu kavşak aydınlatması ile hem sıcak hem yüksek FPS dostu stilize URP görünümü.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AsyncImage(
                        model = R.drawable.img_roundabout_view_1798632863756,
                        contentDescription = "Alaçam merkez kavşak stilize 3D URP görsel referansı",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(MaterialTheme.shapes.medium)
                    )
                }
            }

            item {
                SectionHeader(
                    badge = "Mühendislik Rehberi",
                    title = "URP 60 FPS Kontrol Listesi",
                    subtitle = "Chunk akışı, atlas, LOD/HLOD, GPU instancing, pooling ve GC-free kurallar."
                )
            }

            items(BlueprintRepository.urpGuidelines, key = { it.title }) { guide ->
                BlueprintCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = guide.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        StatusBadge(text = guide.targetMetric, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = guide.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    guide.bulletPoints.forEach { bullet ->
                        Row(
                            modifier = Modifier.padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "•",
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = bullet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FrameBudgetResultCard(
    tier: DeviceTier,
    metrics: UrpBudgetMetrics
) {
    val statusColor = if (metrics.meetsTarget60) SignalGreen else SignalAmber
    val progress by animateFloatAsState(
        targetValue = (metrics.totalFrameMs / 24f).coerceIn(0.05f, 1f),
        label = "frameBudgetBar"
    )

    BlueprintCard(
        borderColor = statusColor.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (metrics.meetsTarget60) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = tier.socExample,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (metrics.meetsTarget60) "60 FPS Hedefi Uygun" else "Optimizasyon / Düşük Gölge Gerekli",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }
            }
            Text(
                text = "${metrics.estimatedFps} FPS",
                style = MaterialTheme.typography.headlineMedium,
                color = statusColor,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Kare Süresi: ${"%.1f".format(metrics.totalFrameMs)} ms",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Hedef ≤ 16.6 ms",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(statusColor)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricPill("CPU", "${"%.1f".format(metrics.cpuMs)} ms", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            MetricPill("GPU", "${"%.1f".format(metrics.gpuMs)} ms", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            MetricPill("Draw Call", "${metrics.drawCalls}", if (metrics.drawCalls <= tier.drawCallCeiling) SignalGreen else SignalAmber, Modifier.weight(1f))
            MetricPill("VRAM", "${metrics.vramMb} MB", if (metrics.vramMb <= tier.vramBudgetMb) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Speed,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Varsayım: URP Simple Lit, SRP Batcher açık, IL2CPP Release build.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
