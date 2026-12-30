package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BlueprintRepository
import com.example.model.MiniGameRoomSpec
import com.example.model.PacketField
import com.example.ui.BlueprintUiState
import com.example.ui.components.BlueprintCard
import com.example.ui.components.BlueprintHeroBanner
import com.example.ui.components.KeyValueRow
import com.example.ui.components.MetricPill
import com.example.ui.components.MonospacePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ArchitectureScreen(
    uiState: BlueprintUiState,
    onSelectPacketField: (String) -> Unit,
    onCopyText: (String, String) -> Unit
) {
    val selectedField = BlueprintRepository.packetFields
        .firstOrNull { it.id == uiState.selectedPacketFieldId }
        ?: BlueprintRepository.packetFields.first()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                BlueprintHeroBanner(
                    drawableRes = R.drawable.img_alacam_hero_1798632864592,
                    badge = "TR 55 • ALAÇAM MERKEZ",
                    title = "Sistem & Ağ Mimarisi",
                    subtitle = "Unity URP Android • 500 CCU hedef • OSM modüler şehir & izole masa odaları"
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricPill("Hedef CCU", "500 Oyuncu", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    MetricPill("AOI Hücresi", "120×120 m", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                    MetricPill("Paket Boyutu", "24 Byte", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                }
            }

            item {
                SectionHeader(
                    badge = "Topoloji",
                    title = "Uçtan Uca Mimari Şema",
                    subtitle = "Açık dünya tick yükü ile masa oyunları ayrı worker havuzlarında izole edilir."
                )
                Spacer(modifier = Modifier.height(10.dp))
                MonospacePanel(
                    title = "ASCII Sistem Diyagramı",
                    badge = "KCP + WSS + TLS",
                    content = BlueprintRepository.systemAsciiDiagram,
                    onCopy = { onCopyText("ASCII Diyagram", it) },
                    copyTestTag = "copy_ascii_diagram_btn"
                )
            }

            item {
                SectionHeader(
                    badge = "İnteraktif Paket",
                    title = "24-Byte TransformDelta Düzeni",
                    subtitle = "Alanlara dokunarak ofset, kuantizasyon ve bant genişliği bütçesini inceleyin."
                )
                Spacer(modifier = Modifier.height(10.dp))
                PacketLayoutExplorer(
                    fields = BlueprintRepository.packetFields,
                    selectedField = selectedField,
                    onSelect = onSelectPacketField
                )
            }

            item {
                SectionHeader(
                    badge = "İzolasyon",
                    title = "Mekan İçi Mini Oyun Odaları",
                    subtitle = "Okey, 101, Batak ve Bilardo çökmeleri açık dünyayı etkilemez; her oyun ayrı worker'dır."
                )
            }

            items(BlueprintRepository.miniGameRooms, key = { it.gameName }) { room ->
                MiniGameRoomCard(room = room)
            }

            item {
                SectionHeader(
                    badge = "Android Native",
                    title = "Yaşam Döngüsü & Dokunmatik Kuralları",
                    subtitle = "Ayrı C++ NDK/JNI katmanı kurulmadan Unity URP + uGUI/Toolkit üzerinde yönetilir."
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BlueprintRepository.lifecycleRules.forEach { rule ->
                        BlueprintCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (rule.id == "lc_net") Icons.Outlined.Shield else Icons.Outlined.PhoneAndroid,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = rule.hookName,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                StatusBadge(
                                    text = rule.severity,
                                    color = if (rule.severity == "KRİTİK") MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = rule.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = rule.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                BlueprintCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Hub,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "500 CCU Bant Genişliği Hesabı",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "AOI (3×3 = 360×360 m) içinde ortalama 18 aktif komşu, 10 Hz delta gönderimi ve 24 Byte paket ile istemci başı ~4.3 KB/sn downstream oluşur. 500 CCU toplamı ≈ 21 Mbps çıkış trafiğidir (100 Mbps simetrik port altında rahat).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun PacketLayoutExplorer(
    fields: List<PacketField>,
    selectedField: PacketField,
    onSelect: (String) -> Unit
) {
    BlueprintCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            fields.forEach { field ->
                val isSelected = field.id == selectedField.id
                val accent = Color(field.accentHex)
                Box(
                    modifier = Modifier
                        .weight(field.byteSize.toFloat().coerceAtLeast(1.8f))
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) accent else accent.copy(alpha = 0.22f)
                        )
                        .clickable { onSelect(field.id) }
                        .testTag("packet_field_${field.id}")
                        .padding(vertical = 10.dp, horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${field.byteSize}B",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Color(0xFF0B151E) else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        AnimatedContent(
            targetState = selectedField,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "packetFieldDetail"
        ) { field ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, Color(field.accentHex).copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = field.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(field.accentHex)
                        )
                        StatusBadge(
                            text = "Byte ${field.offset} • ${field.typeLabel}",
                            color = Color(field.accentHex)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = field.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Sıkıştırma: ${field.quantization}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniGameRoomCard(room: MiniGameRoomSpec) {
    BlueprintCard {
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
                    imageVector = Icons.Outlined.Casino,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = room.gameName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            StatusBadge(text = room.ramPerRoomMb, color = MaterialTheme.colorScheme.secondary)
        }
        Spacer(modifier = Modifier.height(8.dp))
        KeyValueRow("Oyuncu Kapasitesi", room.seats)
        KeyValueRow("Tick / İletim", "${room.tickRate} • ${room.transport}")
        KeyValueRow("Otorite Kuralı", room.authorityRule)
        KeyValueRow("Kopma Koruması", room.reconnectWindow, MaterialTheme.colorScheme.primary)
    }
}
