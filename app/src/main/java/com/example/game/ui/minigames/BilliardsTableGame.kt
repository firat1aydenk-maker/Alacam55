package com.example.game.ui.minigames

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalGreen
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class PoolBall(
    val id: Int,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    val color: Color,
    var potted: Boolean = false
)

private fun initialRackBalls(): List<PoolBall> = listOf(
    PoolBall(0, 0.23f, 0.50f, color = Color.White),
    PoolBall(1, 0.68f, 0.50f, color = Color(0xFFF5C518)),
    PoolBall(2, 0.72f, 0.44f, color = Color(0xFF0284C7)),
    PoolBall(3, 0.72f, 0.56f, color = Color(0xFFDC2626)),
    PoolBall(4, 0.76f, 0.38f, color = Color(0xFF7C3AED)),
    PoolBall(5, 0.76f, 0.62f, color = Color(0xFFF97316)),
    PoolBall(8, 0.76f, 0.50f, color = Color(0xFF0F172A)) // 8-Ball
)

@Composable
internal fun BilliardsTableGame(
    isActiveMatch: Boolean,
    matchId: String,
    buyIn: Long,
    winPayout: Long,
    onMatchFinished: (Boolean, Long, String) -> Unit
) {
    var balls by remember(matchId) { mutableStateOf(initialRackBalls()) }
    var aimAngleDeg by remember(matchId) { mutableFloatStateOf(0f) }
    var power by remember(matchId) { mutableFloatStateOf(0.75f) }
    var moving by remember(matchId) { mutableStateOf(false) }
    var pottedCount by remember(matchId) { mutableIntStateOf(0) }
    var isPlayerTurn by remember(matchId) { mutableStateOf(true) }
    var gameOver by remember(matchId) { mutableStateOf(false) }
    var status by remember(matchId) { mutableStateOf("Sürükleyerek veya açıyla nişan al; renkli topları ve 8-Top'u cebe at!") }

    val pockets = remember {
        listOf(
            Offset(0.05f, 0.10f), Offset(0.50f, 0.08f), Offset(0.95f, 0.10f),
            Offset(0.05f, 0.90f), Offset(0.50f, 0.92f), Offset(0.95f, 0.90f)
        )
    }

    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        var lastNanos = 0L
        val r = 0.032f
        val pocketR = 0.062f
        while (moving) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.035f)
                    val next = balls.map { it.copy() }
                    val active = next.filter { !it.potted }

                    // Integrate + rail bounces
                    for (b in active) {
                        b.x += b.vx * dt
                        b.y += b.vy * dt
                        b.vx *= 0.972f
                        b.vy *= 0.972f
                        if (b.x < 0.05f + r) { b.x = 0.05f + r; b.vx = -b.vx * 0.86f }
                        if (b.x > 0.95f - r) { b.x = 0.95f - r; b.vx = -b.vx * 0.86f }
                        if (b.y < 0.10f + r) { b.y = 0.10f + r; b.vy = -b.vy * 0.86f }
                        if (b.y > 0.90f - r) { b.y = 0.90f - r; b.vy = -b.vy * 0.86f }
                    }

                    // Elastic circle-circle collisions
                    for (i in active.indices) {
                        for (j in i + 1 until active.size) {
                            val a = active[i]
                            val b = active[j]
                            val dx = b.x - a.x
                            val dy = b.y - a.y
                            val dist = hypot(dx, dy)
                            val minD = r * 2f
                            if (dist > 0.0001f && dist < minD) {
                                val nx = dx / dist
                                val ny = dy / dist
                                val overlap = (minD - dist) * 0.5f
                                a.x -= nx * overlap; a.y -= ny * overlap
                                b.x += nx * overlap; b.y += ny * overlap
                                val dvx = a.vx - b.vx
                                val dvy = a.vy - b.vy
                                val imp = dvx * nx + dvy * ny
                                if (imp > 0f) {
                                    a.vx -= imp * nx * 0.94f; a.vy -= imp * ny * 0.94f
                                    b.vx += imp * nx * 0.94f; b.vy += imp * ny * 0.94f
                                }
                            }
                        }
                    }

                    // Pocket capture check
                    var eightPotted = false
                    var cueScratch = false
                    var newlyPotted = 0
                    for (b in active) {
                        if (pockets.any { p -> hypot(b.x - p.x, b.y - p.y) < pocketR }) {
                            b.vx = 0f; b.vy = 0f
                            if (b.id == 0) {
                                cueScratch = true
                                b.x = 0.23f; b.y = 0.50f
                            } else {
                                b.potted = true
                                if (b.id == 8) eightPotted = true else newlyPotted++
                            }
                        }
                    }

                    if (newlyPotted > 0) pottedCount += newlyPotted
                    balls = next

                    val maxSpeed = next.filter { !it.potted }.maxOfOrNull { hypot(it.vx, it.vy) } ?: 0f
                    if (eightPotted) {
                        moving = false
                        gameOver = true
                        val win = !cueScratch && isPlayerTurn
                        status = if (win) "8-Top cebe girdi! +₺$winPayout" else "8-Top faullü girdi!"
                        onMatchFinished(win, if (win) winPayout else 0L, if (win) "Bilardo 8-Top galibiyeti" else "Bilardo faul")
                    } else if (maxSpeed < 0.025f) {
                        moving = false
                        balls = balls.map { it.copy(vx = 0f, vy = 0f) }
                        if (cueScratch) {
                            status = "Faul! Beyaz top başa döndü."
                            isPlayerTurn = !isPlayerTurn
                        } else if (newlyPotted > 0) {
                            status = "Harika! $newlyPotted top cebe girdi. Tekrar vur!"
                        } else {
                            status = "Toplar durdu. Yeni nişan al! (Cep: $pottedCount/5)"
                        }
                    }
                }
                lastNanos = nanos
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "8-Top Cep: $pottedCount/5 • Pot: ₺$winPayout (Giriş ₺$buyIn)",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            color = Color(0xFFFDE047)
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .pointerInput(isActiveMatch, moving, gameOver) {
                    if (!isActiveMatch || moving || gameOver) return@pointerInput
                    detectDragGestures { change, _ ->
                        change.consume()
                        val cue = balls.firstOrNull { it.id == 0 } ?: return@detectDragGestures
                        val cx = cue.x * size.width
                        val cy = cue.y * size.height
                        val ang = atan2(change.position.y - cy, change.position.x - cx)
                        aimAngleDeg = Math.toDegrees(ang.toDouble()).toFloat()
                    }
                }
        ) {
            // Wooden rail frame
            drawRoundRect(Color(0xFF5C3A21), Offset.Zero, size, CornerRadius(16.dp.toPx()))
            // Green felt
            drawRoundRect(
                color = Color(0xFF14532D),
                topLeft = Offset(size.width * 0.045f, size.height * 0.09f),
                size = Size(size.width * 0.91f, size.height * 0.82f),
                cornerRadius = CornerRadius(10.dp.toPx())
            )
            // 6 Pockets
            pockets.forEach { p ->
                drawCircle(Color.Black, 15.dp.toPx(), Offset(p.x * size.width, p.y * size.height))
            }

            // Aim guide line
            val cue = balls.firstOrNull { it.id == 0 && !it.potted }
            if (!moving && !gameOver && cue != null) {
                val start = Offset(cue.x * size.width, cue.y * size.height)
                val rad = Math.toRadians(aimAngleDeg.toDouble())
                val end = Offset(
                    start.x + (cos(rad) * 210.dp.toPx()).toFloat(),
                    start.y + (sin(rad) * 210.dp.toPx()).toFloat()
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.65f),
                    start = start,
                    end = end,
                    strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                )
            }

            // Balls
            val bRad = (minOf(size.width, size.height) * 0.046f)
            balls.filter { !it.potted }.forEach { b ->
                val center = Offset(b.x * size.width, b.y * size.height)
                drawCircle(Color.Black.copy(alpha = 0.25f), bRad, center + Offset(2f, 3f))
                drawCircle(b.color, bRad, center)
                drawCircle(Color.White.copy(alpha = 0.45f), bRad * 0.30f, center - Offset(bRad * 0.3f, bRad * 0.3f))
            }
        }

        Text(status, style = MaterialTheme.typography.bodySmall, color = SignalGreen)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Açı: ${aimAngleDeg.toInt()}°", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = aimAngleDeg,
                    onValueChange = { if (!moving) aimAngleDeg = it },
                    valueRange = -180f..180f,
                    colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Güç: ${(power * 100).toInt()}%", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = power,
                    onValueChange = { if (!moving) power = it },
                    valueRange = 0.30f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.secondary, activeTrackColor = MaterialTheme.colorScheme.secondary)
                )
            }
        }

        Button(
            onClick = {
                val rad = Math.toRadians(aimAngleDeg.toDouble())
                val spd = 0.65f + power * 1.25f
                balls = balls.map {
                    if (it.id == 0) it.copy(vx = (cos(rad) * spd).toFloat(), vy = (sin(rad) * spd).toFloat())
                    else it
                }
                moving = true
            },
            enabled = isActiveMatch && !moving && !gameOver,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("pool_shoot_btn")
        ) {
            Text(
                if (gameOver) "Masa Tamamlandı" else if (moving) "Toplar Yuvarlanıyor..." else "Istakayla Vur!",
                fontWeight = FontWeight.Bold
            )
        }
    }
}
