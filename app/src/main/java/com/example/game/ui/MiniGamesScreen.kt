package com.example.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameRoom
import com.example.game.RoomGameType
import com.example.ui.components.BlueprintCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalGreen
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun MiniGamesScreen(
    currentUid: String,
    rooms: List<GameRoom>,
    onCreateRoom: (RoomGameType) -> Unit,
    onJoinRoom: (GameRoom) -> Unit,
    onDeleteRoom: (String) -> Unit,
    onMiniGameWin: (String, Long) -> Unit
) {
    var activeGameMode by remember { mutableStateOf("BILLIARDS") }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SectionHeader(
                    badge = "İzole Masa Odaları",
                    title = "Okey • 101 • Batak • Bilardo",
                    subtitle = "Hızlı mini oyun oynayarak hemen ₺ kazan veya canlı Firebase çok oyunculu masa aç."
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeGameMode == "BILLIARDS",
                        onClick = { activeGameMode = "BILLIARDS" },
                        label = { Text("Hızlı Bilardo Oyna") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("tab_play_billiards")
                    )
                    FilterChip(
                        selected = activeGameMode == "OKEY",
                        onClick = { activeGameMode = "OKEY" },
                        label = { Text("Okey / 101 Taş Oyna") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("tab_play_okey")
                    )
                }
            }

            item {
                if (activeGameMode == "BILLIARDS") {
                    PlayableBilliardsCard(onWin = { onMiniGameWin("Bilardo Atışı", 350L) })
                } else {
                    PlayableOkeyRackCard(onWin = { onMiniGameWin("Okey / 101 Per", 450L) })
                }
            }

            item {
                SectionHeader(
                    badge = "Canlı Lobi • Firestore",
                    title = "Yeni Çok Oyunculu Masa Aç",
                    subtitle = "Arkadaşların aynı Firebase odasında anlık olarak masaya oturabilir."
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RoomGameType.entries) { gt ->
                        Button(
                            onClick = { onCreateRoom(gt) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("create_room_${gt.name.lowercase()}")
                        ) {
                            Icon(Icons.Outlined.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("${gt.label} (₺${gt.buyIn})")
                        }
                    }
                }
            }

            if (rooms.isEmpty()) {
                item {
                    BlueprintCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Casino, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "Henüz açık masa yok. Yukarıdan bir Okey, 101, Batak veya Bilardo masası açabilirsin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(rooms, key = { it.id }) { room ->
                    val gameType = RoomGameType.fromRaw(room.gameType)
                    val joined = currentUid in room.memberUids
                    val full = room.memberUids.size >= room.maxSeats.toInt()
                    BlueprintCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = room.roomTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${gameType.label} • Giriş ₺${room.buyIn} • ${room.memberNames.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(
                                text = "${room.memberUids.size}/${room.maxSeats}",
                                color = if (full) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onJoinRoom(room) },
                                enabled = !joined && !full,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("join_room_${room.id}")
                            ) {
                                Icon(Icons.Outlined.GroupAdd, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (joined) "Masadasın" else if (full) "Masa Dolu" else "Masaya Otur")
                            }
                            if (room.hostUid == currentUid) {
                                IconButton(
                                    onClick = { onDeleteRoom(room.id) },
                                    modifier = Modifier.testTag("delete_room_${room.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Masayı kapat",
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayableBilliardsCard(onWin: () -> Unit) {
    var aimAngleDeg by remember { mutableFloatStateOf(-18f) }
    var power by remember { mutableFloatStateOf(0.75f) }
    var ballPos by remember { mutableStateOf(Offset(0.22f, 0.52f)) }
    var ballVel by remember { mutableStateOf(Offset.Zero) }
    var targetPos by remember { mutableStateOf(Offset(0.76f, 0.36f)) }
    var shooting by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Açıyı ayarla ve beyaz topu sarı hedefe yolla! (+₺350)") }

    LaunchedEffect(shooting) {
        if (!shooting) return@LaunchedEffect
        var lastNanos = 0L
        while (shooting) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.04f)
                    var nx = ballPos.x + ballVel.x * dt
                    var ny = ballPos.y + ballVel.y * dt
                    var vx = ballVel.x * 0.965f
                    var vy = ballVel.y * 0.965f

                    if (nx < 0.06f || nx > 0.94f) {
                        vx = -vx * 0.85f
                        nx = nx.coerceIn(0.06f, 0.94f)
                    }
                    if (ny < 0.12f || ny > 0.88f) {
                        vy = -vy * 0.85f
                        ny = ny.coerceIn(0.12f, 0.88f)
                    }
                    ballPos = Offset(nx, ny)
                    ballVel = Offset(vx, vy)

                    if (hypot(nx - targetPos.x, ny - targetPos.y) < 0.085f) {
                        shooting = false
                        ballVel = Offset.Zero
                        ballPos = Offset(0.22f, 0.52f)
                        targetPos = Offset(
                            0.60f + Random.nextFloat() * 0.26f,
                            0.24f + Random.nextFloat() * 0.52f
                        )
                        statusText = "İsabet! +₺350 cüzdana eklendi."
                        onWin()
                    } else if (hypot(vx, vy) < 0.04f) {
                        shooting = false
                        ballVel = Offset.Zero
                        ballPos = Offset(0.22f, 0.52f)
                        statusText = "Kaçtı! Açıyı düzeltip tekrar dene."
                    }
                }
                lastNanos = nanos
            }
        }
    }

    BlueprintCard {
        Text(
            text = "55 Bilardo Salonu — Hızlı Atış",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .clip(RoundedCornerShape(14.dp))
        ) {
            drawRoundRect(Color(0xFF4B2E1E), Offset.Zero, size, CornerRadius(14.dp.toPx()))
            drawRoundRect(
                color = Color(0xFF14532D),
                topLeft = Offset(12.dp.toPx(), 12.dp.toPx()),
                size = Size(size.width - 24.dp.toPx(), size.height - 24.dp.toPx()),
                cornerRadius = CornerRadius(8.dp.toPx())
            )
            // Corner pockets
            listOf(
                Offset(16.dp.toPx(), 16.dp.toPx()),
                Offset(size.width - 16.dp.toPx(), 16.dp.toPx()),
                Offset(16.dp.toPx(), size.height - 16.dp.toPx()),
                Offset(size.width - 16.dp.toPx(), size.height - 16.dp.toPx())
            ).forEach { drawCircle(Color.Black, 9.dp.toPx(), it) }

            val cue = Offset(ballPos.x * size.width, ballPos.y * size.height)
            val target = Offset(targetPos.x * size.width, targetPos.y * size.height)

            if (!shooting) {
                val rad = Math.toRadians(aimAngleDeg.toDouble())
                val end = Offset(
                    cue.x + (cos(rad) * 180.dp.toPx()).toFloat(),
                    cue.y + (sin(rad) * 180.dp.toPx()).toFloat()
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.55f),
                    start = cue,
                    end = end,
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            }
            // Target ball
            drawCircle(Color(0xFFF5C518), 11.dp.toPx(), target)
            drawCircle(Color.White.copy(alpha = 0.7f), 3.dp.toPx(), target - Offset(3f, 3f))
            // Cue ball
            drawCircle(Color.White, 10.dp.toPx(), cue)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = statusText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        Spacer(modifier = Modifier.height(6.dp))
        Text("Açı: ${aimAngleDeg.toInt()}°", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(
            value = aimAngleDeg,
            onValueChange = { if (!shooting) aimAngleDeg = it },
            valueRange = -48f..48f,
            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary)
        )
        Text("Güç: ${(power * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(
            value = power,
            onValueChange = { if (!shooting) power = it },
            valueRange = 0.35f..1f,
            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.secondary, activeTrackColor = MaterialTheme.colorScheme.secondary)
        )
        Button(
            onClick = {
                val rad = Math.toRadians(aimAngleDeg.toDouble())
                val speed = 0.75f + power * 1.15f
                ballVel = Offset((cos(rad) * speed).toFloat(), (sin(rad) * speed).toFloat())
                shooting = true
            },
            enabled = !shooting,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("shoot_billiards_btn")
        ) {
            Text(if (shooting) "Top Hareket Ediyor..." else "Istakayla Vur!", fontWeight = FontWeight.Bold)
        }
    }
}

private data class OkeyTile(val id: Int, val colorHex: Long, val value: Int)

@Composable
private fun PlayableOkeyRackCard(onWin: () -> Unit) {
    val palette = listOf(0xFFE11D48, 0xFF0EA5E9, 0xFF1E293B, 0xFFD97706)
    fun randomRack(): List<OkeyTile> = List(7) { idx ->
        OkeyTile(idx, palette[Random.nextInt(palette.size)], Random.nextInt(1, 14))
    }

    var rack by remember { mutableStateOf(randomRack()) }
    var status by remember { mutableStateOf("Bir taşa dokunarak değiştir; aynı renkten sıralı/eşli 3'lü bul ve Per Aç! (+₺450)") }
    var nextId by remember { mutableStateOf(10) }

    val hasValidMeld = remember(rack) {
        val byValue = rack.groupBy { it.value }.any { it.value.map { t -> t.colorHex }.distinct().size >= 3 }
        val byColorRun = rack.groupBy { it.colorHex }.any { (_, tiles) ->
            val vals = tiles.map { it.value }.distinct().sorted()
            vals.windowed(3).any { w -> w[1] == w[0] + 1 && w[2] == w[1] + 1 }
        }
        byValue || byColorRun
    }

    BlueprintCard {
        Text(
            text = "Meydan Kıraathanesi — Okey / 101 Istaka",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(12.dp))
        // Wooden Turkish Okey Rack
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF5C3A21))
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                rack.forEach { tile ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clickable {
                                rack = rack.map {
                                    if (it.id == tile.id) {
                                        val created = OkeyTile(nextId++, palette[Random.nextInt(palette.size)], Random.nextInt(1, 14))
                                        created
                                    } else it
                                }
                            },
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFFFFBEB),
                        shadowElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = tile.value.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                color = Color(tile.colorHex)
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(tile.colorHex))
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = {
                if (hasValidMeld) {
                    onWin()
                    rack = randomRack()
                    status = "Per açıldı! +₺450 kazanıldı, yeni el dağıtıldı."
                } else {
                    status = "Henüz 3'lü per yok. Taşlara dokunup değiştirerek eşli/sıralı 3'lü yakala!"
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (hasValidMeld) SignalGreen else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (hasValidMeld) Color(0xFF0B151E) else MaterialTheme.colorScheme.onSurface
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("okey_open_meld_btn")
        ) {
            Text(if (hasValidMeld) "PER AÇ! (+₺450)" else "Taş Çek / Per Ara", fontWeight = FontWeight.Bold)
        }
    }
}
