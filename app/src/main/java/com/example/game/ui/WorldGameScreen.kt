package com.example.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.BusinessPoi
import com.example.game.DefaultAlacamData
import com.example.game.LocalPlayerState
import com.example.game.PlayerPosition
import com.example.game.UserProfile
import com.example.game.VehicleType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun WorldGameScreen(
    profile: UserProfile?,
    localPlayer: LocalPlayerState,
    businesses: List<BusinessPoi>,
    otherPlayers: List<PlayerPosition>,
    onMoveJoystick: (Float, Float, Float) -> Unit,
    onToggleVehicle: () -> Unit,
    onStartCourier: () -> Unit,
    onCompleteCourier: () -> Unit,
    onOpenEconomy: () -> Unit,
    onOpenRooms: () -> Unit
) {
    var joyX by remember { mutableStateOf(0f) }
    var joyY by remember { mutableStateOf(0f) }

    // Fixed-step smooth frame loop for joystick movement
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (hypot(joyX, joyY) >= 0.08f) {
                        onMoveJoystick(joyX, joyY, dt)
                    }
                }
                lastNanos = nanos
            }
        }
    }

    val activeVehicle = VehicleType.fromRaw(profile?.vehicleType ?: VehicleType.SEDAN_RED.name)
    val nearbyPoi = businesses.firstOrNull { it.id == localPlayer.nearbyPoiId }

    Box(modifier = Modifier.fillMaxSize()) {
        // 2.5D Stylized Open World Map Canvas of Alaçam Merkez
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1F382E))
        ) {
            val viewW = size.width
            val viewH = size.height
            val scale = 1.15f
            val camX = (localPlayer.x - viewW / (2f * scale))
                .coerceIn(0f, (DefaultAlacamData.WORLD_WIDTH - viewW / scale).coerceAtLeast(0f))
            val camY = (localPlayer.y - viewH / (2f * scale))
                .coerceIn(0f, (DefaultAlacamData.WORLD_HEIGHT - viewH / scale).coerceAtLeast(0f))

            fun sx(wx: Float): Float = (wx - camX) * scale
            fun sy(wy: Float): Float = (wy - camY) * scale

            // 1. Black Sea Coastal Water strip at North
            drawRect(
                color = Color(0xFF0E6BA8),
                topLeft = Offset(0f, sy(0f)),
                size = Size(viewW, 112f * scale)
            )
            // Soft shoreline foam & beach sand
            drawRect(
                color = Color(0xFFE7D3A3),
                topLeft = Offset(0f, sy(108f)),
                size = Size(viewW, 24f * scale)
            )
            drawRect(
                color = Color(0xFF2B6F4B),
                topLeft = Offset(0f, sy(132f)),
                size = Size(viewW, (DefaultAlacamData.WORLD_HEIGHT - 132f) * scale)
            )

            // Subtle 120x120 chunk grid overlay
            val gridColor = Color.White.copy(alpha = 0.05f)
            var gx = 0f
            while (gx <= DefaultAlacamData.WORLD_WIDTH) {
                drawLine(gridColor, Offset(sx(gx), sy(132f)), Offset(sx(gx), sy(DefaultAlacamData.WORLD_HEIGHT)), 1f)
                gx += 120f
            }
            var gy = 120f
            while (gy <= DefaultAlacamData.WORLD_HEIGHT) {
                drawLine(gridColor, Offset(sx(0f), sy(gy)), Offset(sx(DefaultAlacamData.WORLD_WIDTH), sy(gy)), 1f)
                gy += 120f
            }

            // 2. Main asphalt avenues (Atatürk Cad., Bafra Cad., Geyikkoşan Bulv.)
            val asphalt = Color(0xFF2E3742)
            val sidewalk = Color(0xFF94A3B8)
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 18f), 0f)

            // Horizontal main boulevards
            listOf(185f, 460f, 700f).forEach { roadY ->
                drawRect(sidewalk, Offset(sx(40f), sy(roadY - 46f)), Size(1120f * scale, 92f * scale))
                drawRect(asphalt, Offset(sx(40f), sy(roadY - 36f)), Size(1120f * scale, 72f * scale))
                drawLine(
                    color = Color.White.copy(alpha = 0.72f),
                    start = Offset(sx(50f), sy(roadY)),
                    end = Offset(sx(1150f), sy(roadY)),
                    strokeWidth = 3f,
                    pathEffect = dashEffect
                )
            }

            // Vertical central avenues
            listOf(210f, 600f, 980f).forEach { roadX ->
                drawRect(sidewalk, Offset(sx(roadX - 46f), sy(140f)), Size(92f * scale, 710f * scale))
                drawRect(asphalt, Offset(sx(roadX - 36f), sy(140f)), Size(72f * scale, 710f * scale))
                drawLine(
                    color = Color.White.copy(alpha = 0.72f),
                    start = Offset(sx(roadX), sy(150f)),
                    end = Offset(sx(roadX), sy(840f)),
                    strokeWidth = 3f,
                    pathEffect = dashEffect
                )
            }

            // Bright yellow sidewalk bollards (Samsun 55 visual signature!)
            var bx = 250f
            while (bx <= 950f) {
                if (bx !in 545f..655f) {
                    drawCircle(Color(0xFFF5C518), 4.5f * scale, Offset(sx(bx), sy(418f)))
                    drawCircle(Color(0xFFF5C518), 4.5f * scale, Offset(sx(bx), sy(502f)))
                }
                bx += 42f
            }

            // Turkish flag banner strings across Atatürk Cad.
            listOf(340f, 420f, 780f, 860f).forEach { fx ->
                drawLine(
                    color = Color.White.copy(alpha = 0.5f),
                    start = Offset(sx(fx), sy(424f)),
                    end = Offset(sx(fx), sy(496f)),
                    strokeWidth = 1.5f
                )
                for (i in 0..4) {
                    val fy = 430f + i * 14f
                    drawRect(Color(0xFFE11D48), Offset(sx(fx - 4f), sy(fy)), Size(8f * scale, 9f * scale))
                    drawCircle(Color.White, 2f * scale, Offset(sx(fx), sy(fy + 4.5f)))
                }
            }

            // 3. Coastal Palm Trees
            listOf(120f, 280f, 440f, 760f, 920f, 1080f).forEach { px ->
                drawCircle(Color(0xFF14532D), 18f * scale, Offset(sx(px), sy(152f)))
                drawCircle(Color(0xFF22C55E), 11f * scale, Offset(sx(px - 3f), sy(149f)))
                drawCircle(Color(0xFF78350F), 4f * scale, Offset(sx(px), sy(152f)))
            }

            // 4. Cumhuriyet Meydanı Roundabout & Fountain (center 600, 460)
            drawCircle(asphalt, 92f * scale, Offset(sx(600f), sy(460f)))
            drawCircle(
                color = Color.White.copy(alpha = 0.65f),
                radius = 74f * scale,
                center = Offset(sx(600f), sy(460f)),
                style = Stroke(width = 3f, pathEffect = dashEffect)
            )
            drawCircle(Color(0xFF22C55E), 46f * scale, Offset(sx(600f), sy(460f)))
            drawCircle(Color(0xFFF5C518), 38f * scale, Offset(sx(600f), sy(460f)), style = Stroke(width = 4f * scale))
            drawCircle(Color(0xFFCBD5E1), 24f * scale, Offset(sx(600f), sy(460f)))
            drawCircle(Color(0xFF38BDF8), 18f * scale, Offset(sx(600f), sy(460f)))
            drawCircle(Color.White.copy(alpha = 0.8f), 6f * scale, Offset(sx(600f), sy(460f)))

            // 5. Business Buildings (dynamic signboard colors from Firestore!)
            businesses.forEach { poi ->
                val px = sx(poi.posX.toFloat())
                val py = sy(poi.posY.toFloat())
                val bg = parseHexColor(poi.themeBgHex, Color(0xFF1E3A5F))
                val fg = parseHexColor(poi.themeFgHex, Color(0xFFF5C518))

                // Building shadow
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.35f),
                    topLeft = Offset(px - 52f * scale + 5f, py - 30f * scale + 6f),
                    size = Size(104f * scale, 60f * scale),
                    cornerRadius = CornerRadius(10f * scale)
                )
                // Roof
                drawRoundRect(
                    color = Color(0xFFE2E8F0),
                    topLeft = Offset(px - 52f * scale, py - 30f * scale),
                    size = Size(104f * scale, 60f * scale),
                    cornerRadius = CornerRadius(10f * scale)
                )
                // Signboard awning strip
                drawRoundRect(
                    color = bg,
                    topLeft = Offset(px - 48f * scale, py - 24f * scale),
                    size = Size(96f * scale, 22f * scale),
                    cornerRadius = CornerRadius(6f * scale)
                )
                drawRoundRect(
                    color = fg,
                    topLeft = Offset(px - 48f * scale, py - 24f * scale),
                    size = Size(96f * scale, 22f * scale),
                    cornerRadius = CornerRadius(6f * scale),
                    style = Stroke(width = 2.5f)
                )
                // Highlight owned/nearby ring
                if (poi.id == localPlayer.nearbyPoiId) {
                    drawCircle(
                        color = Color(0xFFF5C518).copy(alpha = 0.45f),
                        radius = 68f * scale,
                        center = Offset(px, py),
                        style = Stroke(width = 4f)
                    )
                }
            }

            // 6. Active courier target pulsing beacon
            localPlayer.activeOrder?.let { order ->
                val tx = sx(order.targetX)
                val ty = sy(order.targetY)
                drawCircle(Color(0xFFF5C518).copy(alpha = 0.25f), 48f * scale, Offset(tx, ty))
                drawCircle(Color(0xFFF5C518), 10f * scale, Offset(tx, ty))
                // Direction arrow from player to target
                val dx = order.targetX - localPlayer.x
                val dy = order.targetY - localPlayer.y
                val len = hypot(dx, dy).coerceAtLeast(1f)
                val ax = sx(localPlayer.x) + (dx / len) * 44f
                val ay = sy(localPlayer.y) + (dy / len) * 44f
                drawCircle(Color(0xFFF5C518), 6f, Offset(ax, ay))
            }

            // 7. Other online players synced from Firebase Firestore!
            otherPlayers.forEach { other ->
                val ox = sx(other.posX.toFloat())
                val oy = sy(other.posY.toFloat())
                val col = Color(VehicleType.fromRaw(other.vehicleType).bodyHex)
                drawCircle(Color.Black.copy(alpha = 0.4f), 14f * scale, Offset(ox, oy + 3f))
                drawCircle(col, 11f * scale, Offset(ox, oy))
                drawCircle(Color.White, 11f * scale, Offset(ox, oy), style = Stroke(width = 2f))
            }

            // 8. Local Player (Vehicle or Walking)
            val lx = sx(localPlayer.x)
            val ly = sy(localPlayer.y)
            rotate(degrees = localPlayer.headingDeg, pivot = Offset(lx, ly)) {
                if (localPlayer.inVehicle) {
                    val vColor = Color(activeVehicle.bodyHex)
                    // Car shadow
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.45f),
                        topLeft = Offset(lx - 20f * scale + 2f, ly - 11f * scale + 4f),
                        size = Size(40f * scale, 22f * scale),
                        cornerRadius = CornerRadius(6f * scale)
                    )
                    // Car body
                    drawRoundRect(
                        color = vColor,
                        topLeft = Offset(lx - 20f * scale, ly - 11f * scale),
                        size = Size(40f * scale, 22f * scale),
                        cornerRadius = CornerRadius(6f * scale)
                    )
                    // Windshield
                    drawRoundRect(
                        color = Color(0xFF0F172A),
                        topLeft = Offset(lx - 3f * scale, ly - 8f * scale),
                        size = Size(12f * scale, 16f * scale),
                        cornerRadius = CornerRadius(3f * scale)
                    )
                    // Headlights
                    drawCircle(Color(0xFFFEF08A), 2.8f * scale, Offset(lx + 18f * scale, ly - 6f * scale))
                    drawCircle(Color(0xFFFEF08A), 2.8f * scale, Offset(lx + 18f * scale, ly + 6f * scale))
                } else {
                    drawCircle(Color.Black.copy(alpha = 0.35f), 11f * scale, Offset(lx, ly + 3f))
                    drawCircle(Color(0xFFF5C518), 9f * scale, Offset(lx, ly))
                    drawCircle(Color.White, 9f * scale, Offset(lx, ly), style = Stroke(width = 2.5f))
                }
            }
        }

        // Top HUD bar (Wallet, Live Online Count, Zone Name)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text("55", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                        }
                        Column {
                            Text(
                                text = "₺${profile?.walletBalance ?: 25000}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "${profile?.displayName ?: "Alaçamlı55"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.Group, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "${otherPlayers.size + 1} Canlı",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Active Pide Courier Mission Banner
            localPlayer.activeOrder?.let { order ->
                val ratio = (order.remainingSeconds / order.maxSeconds).coerceIn(0f, 1f)
                val barCol = if (ratio > 0.45f) SignalGreen else SignalAmber
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, barCol)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.DeliveryDining, null, tint = barCol, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Pideyi Soğutma: ${order.targetPoiName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = "${order.remainingSeconds.toInt()} sn • +₺${order.rewardTry}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = barCol
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color.White.copy(alpha = 0.15f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(barCol)
                            )
                        }
                    }
                }
            }

            // Nearby storefront signboard card!
            nearbyPoi?.let { poi ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = parseHexColor(poi.themeBgHex, MaterialTheme.colorScheme.surface).copy(alpha = 0.94f),
                    border = BorderStroke(2.dp, parseHexColor(poi.themeFgHex, MaterialTheme.colorScheme.primary))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${poi.displayName} (v${poi.nameVersion})",
                                style = MaterialTheme.typography.titleMedium,
                                color = parseHexColor(poi.themeFgHex, Color.Yellow),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${poi.street} • Sahip: ${poi.ownerName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (poi.interiorGame.isNotEmpty()) onOpenRooms() else onOpenEconomy()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("poi_action_button")
                        ) {
                            Icon(
                                imageVector = if (poi.interiorGame.isNotEmpty()) Icons.Outlined.Place else Icons.Outlined.Storefront,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (poi.interiorGame.isNotEmpty()) "Masalar" else "İncele", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Bottom Touch Controls: Virtual Joystick (Left) + Action Buttons (Right)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            // Tactile Touch Joystick
            VirtualJoystick(
                onMove = { dx, dy ->
                    joyX = dx
                    joyY = dy
                },
                onRelease = {
                    joyX = 0f
                    joyY = 0f
                }
            )

            // Right Action Cluster
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (localPlayer.activeOrder == null) {
                    Button(
                        onClick = onStartCourier,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("start_courier_btn")
                    ) {
                        Icon(Icons.Outlined.DeliveryDining, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pide İşi Al", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onCompleteCourier,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalGreen,
                            contentColor = Color(0xFF0B151E)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("deliver_courier_btn")
                    ) {
                        Icon(Icons.Outlined.DeliveryDining, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Teslim Et!", fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = onToggleVehicle,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("toggle_vehicle_btn")
                ) {
                    Icon(
                        imageVector = if (localPlayer.inVehicle) Icons.Outlined.DirectionsWalk else Icons.Outlined.DirectionsCar,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (localPlayer.inVehicle) "Arabadan İn" else "Araca Bin")
                }
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    onRelease: () -> Unit
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadius = 46f

    Box(
        modifier = Modifier
            .size(112.dp)
            .clip(CircleShape)
            .background(Color(0xFF0B151E).copy(alpha = 0.62f))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onRelease()
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onRelease()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val raw = knobOffset + dragAmount
                        val len = hypot(raw.x, raw.y)
                        val clamped = if (len > maxRadius) Offset(raw.x / len * maxRadius, raw.y / len * maxRadius) else raw
                        knobOffset = clamped
                        onMove(clamped.x / maxRadius, clamped.y / maxRadius)
                    }
                )
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.25f),
                radius = size.minDimension / 2f - 4f,
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = Color(0xFFF5C518),
                radius = 24.dp.toPx(),
                center = center + knobOffset
            )
            drawCircle(
                color = Color(0xFF0B151E).copy(alpha = 0.4f),
                radius = 12.dp.toPx(),
                center = center + knobOffset
            )
        }
    }
}

fun parseHexColor(hex: String, fallback: Color): Color {
    return try {
        val clean = hex.removePrefix("#")
        if (clean.length == 6) Color(android.graphics.Color.parseColor("#$clean")) else fallback
    } catch (_: Exception) {
        fallback
    }
}
