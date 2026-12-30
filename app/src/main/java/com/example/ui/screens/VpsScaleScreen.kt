package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BlueprintRepository
import com.example.ui.VpsMetrics
import com.example.ui.components.BlueprintCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.MetricPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FlagCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SamsunYellow
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TelemetryTeal
import kotlin.math.roundToInt

@Composable
fun VpsScaleScreen(
    simulatedCcu: Int,
    metrics: VpsMetrics,
    onCcuChange: (Int) -> Unit
) {
    val statusColor = when {
        metrics.totalRamGb <= 6.2f && metrics.cpuLoadPercent <= 75 -> SignalGreen
        metrics.totalRamGb <= 7.8f && metrics.cpuLoadPercent <= 95 -> SignalAmber
        else -> FlagCrimson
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
                    badge = "Linux 4 vCPU / 8 GB RAM VPS",
                    title = "Kapasite & Yatay Ölçeklenme Planı",
                    subtitle = "Kaydırıcıyı 20 → 500 CCU arasında hareket ettirerek mevcut VPS sınırını ve ayrılacak katmanı görün."
                )
            }

            item {
                BlueprintCard(borderColor = statusColor.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Simüle Edilen CCU",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$simulatedCcu Oyuncu",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        StatusBadge(text = metrics.statusLabel, color = statusColor)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = simulatedCcu.toFloat(),
                        onValueChange = { onCcuChange(it.roundToInt()) },
                        valueRange = 20f..500f,
                        colors = SliderDefaults.colors(
                            thumbColor = statusColor,
                            activeTrackColor = statusColor
                        ),
                        modifier = Modifier.testTag("ccu_slider")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPill("Tahmini RAM", "${"%.1f".format(metrics.totalRamGb)} / 8 GB", statusColor, Modifier.weight(1f))
                        MetricPill("CPU Yükü", "%${metrics.cpuLoadPercent}", if (metrics.cpuLoadPercent <= 80) SignalGreen else FlagCrimson, Modifier.weight(1f))
                        MetricPill("Egress", "${"%.1f".format(metrics.bandwidthMbps)} Mbps", TelemetryCyan, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = statusColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = metrics.recommendedSplit,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item {
                BlueprintCard {
                    Text(
                        text = "8 GB VPS RAM Bütçesi Dağılımı",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    RamBarRow("OS + Caddy / Reverse Proxy", metrics.osAndProxyGb, 8f, Color(0xFF94A3B8))
                    RamBarRow("PostgreSQL 16 (shared_buffers)", metrics.postgresGb, 8f, TelemetryCyan)
                    RamBarRow("Redis 7 (Redlock + Tabela)", metrics.redisGb, 8f, FlagCrimson)
                    RamBarRow("API / Auth / Admin Paneli", metrics.apiAdminGb, 8f, SamsunYellow)
                    RamBarRow("Açık Dünya + Masa Worker'ları", metrics.gameWorkersGb, 8f, TelemetryTeal)
                }
            }

            item {
                SectionHeader(
                    badge = "Gerçekçi Topoloji",
                    title = "Aşamalı Yatay Ölçeklenme",
                    subtitle = "Tek sunucuda 500 CCU fizik/ekonomi/DB bir arada çalıştırılmaz; katmanlar trafikle ayrılır."
                )
            }

            items(BlueprintRepository.scaleStages, key = { it.stageName }) { stage ->
                BlueprintCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stage.stageName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatusBadge(text = stage.ccuRange, color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow("Topoloji", stage.topology)
                    KeyValueRow("Kritik Ayrım", stage.keySplit)
                    KeyValueRow("Maliyet Notu", stage.monthlyCostNote, MaterialTheme.colorScheme.primary)
                }
            }

            item {
                BlueprintCard {
                    Text(
                        text = "Yük Testi Senaryosu (500 CCU Doğrulama)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    KeyValueRow("API & Tabela (k6)", "100 req/sn manifest ETag + %1 yazma invalidation")
                    KeyValueRow("Açık Dünya Botları", "350 headless KCP bot (meydan yoğunluk + kurye rota)")
                    KeyValueRow("Masa Odaları", "150 oyuncu ≈ 38 eşzamanlı Okey/101/Batak/Bilardo")
                    KeyValueRow("Başarı Eşiği", "p95 RTT < 85 ms • p99 API < 180 ms • 0 çift ödeme", SignalGreen)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun RamBarRow(
    label: String,
    gb: Float,
    maxGb: Float,
    barColor: Color
) {
    val fraction by animateFloatAsState(
        targetValue = (gb / maxGb).coerceIn(0.03f, 1f),
        label = "ramBar_$label"
    )
    Column(modifier = Modifier.padding(vertical = 5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${"%.2f".format(gb)} GB",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = barColor,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
        }
    }
}
