package com.example.game.ui.minigames

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.RoomGameType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalGreen
import java.util.UUID

/**
 * Isolated full-screen mini-game overlay shown when seated at a cafe/salon table.
 * While visible, the underlying 3D WebGL world loop is paused to preserve FPS & battery.
 */
@Composable
fun MiniGameOverlay(
    venueName: String,
    initialGame: RoomGameType,
    walletBalance: Long,
    onBuyIn: (matchId: String, gameType: RoomGameType, onResult: (Boolean) -> Unit) -> Unit,
    onPayout: (matchId: String, gameType: RoomGameType, payout: Long, description: String) -> Unit,
    onExit: () -> Unit,
    activeRoomLabel: String? = null
) {
    var selectedGame by remember(initialGame) { mutableStateOf(initialGame) }
    var matchId by remember { mutableStateOf("") }
    var isSeated by remember { mutableStateOf(false) }
    var settledMatchIds by remember { mutableStateOf(setOf<String>()) }
    var pendingBuyIn by remember { mutableStateOf(false) }
    var lastResultText by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = true) { onExit() }

    val buyInFee = selectedGame.buyIn.toLong()
    val winPayout = selectedGame.payoutForWin()

    fun startNewMatch() {
        if (pendingBuyIn) return
        val newId = "m${UUID.randomUUID().toString().replace("-", "").take(10)}"
        pendingBuyIn = true
        lastResultText = null
        onBuyIn(newId, selectedGame) { ok ->
            pendingBuyIn = false
            if (ok) {
                matchId = newId
                isSeated = true
            }
        }
    }

    fun finishMatch(won: Boolean, payout: Long, description: String) {
        if (matchId.isEmpty() || matchId in settledMatchIds) return
        settledMatchIds = settledMatchIds + matchId
        isSeated = false
        lastResultText = if (won && payout > 0L) "Kazandın! +₺$payout" else description
        if (won && payout > 0L) {
            onPayout(matchId, selectedGame, payout, description)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B151E))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Top Header Bar
        Surface(color = Color(0xFF102030), shadowElevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onExit,
                        modifier = Modifier.testTag("minigame_exit_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Sokağa dön",
                            tint = Color.White
                        )
                    }
                    Column {
                        Text(venueName, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                        Text(
                            text = if (!activeRoomLabel.isNullOrBlank()) {
                                "Oda: $activeRoomLabel • Canlı Bağlı"
                            } else {
                                "Masa Oyunları Salonu • Botlar Aktif"
                            },
                            color = if (!activeRoomLabel.isNullOrBlank()) SignalGreen else Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF16A34A).copy(alpha = 0.2f)
                ) {
                    Text(
                        text = "₺$walletBalance",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = SignalGreen,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Game Switcher Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RoomGameType.entries.forEach { gt ->
                FilterChip(
                    selected = selectedGame == gt,
                    onClick = {
                        if (selectedGame != gt) {
                            selectedGame = gt
                            isSeated = false
                            lastResultText = null
                        }
                    },
                    label = { Text(gt.label, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("mg_chip_${gt.name.lowercase()}")
                )
            }
        }

        // Buy-In Gate Bar (when not currently in an active paid hand)
        if (!isSeated) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF162A3C)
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
                            text = lastResultText ?: "${selectedGame.label} • Giriş ₺$buyInFee / Ödül ₺$winPayout",
                            color = if (lastResultText?.startsWith("Kazandın") == true) SignalGreen else Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        Text(selectedGame.desc, color = Color(0xFF94A3B8), fontSize = 11.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { startNewMatch() },
                        enabled = !pendingBuyIn && walletBalance >= buyInFee,
                        colors = ButtonDefaults.buttonColors(containerColor = SignalGreen, contentColor = Color(0xFF0B151E)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("mg_seat_start_btn")
                    ) {
                        Text(if (pendingBuyIn) "..." else "Masaya Otur", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Active Table Surface
        Box(modifier = Modifier.weight(1f)) {
            when (selectedGame) {
                RoomGameType.OKEY -> OkeyTableGame(
                    isActiveMatch = isSeated,
                    matchId = matchId.ifEmpty { "preview_okey" },
                    buyIn = buyInFee,
                    winPayout = winPayout,
                    onMatchFinished = ::finishMatch
                )

                RoomGameType.OKEY_101 -> Okey101TableGame(
                    isActiveMatch = isSeated,
                    matchId = matchId.ifEmpty { "preview_101" },
                    buyIn = buyInFee,
                    winPayout = winPayout,
                    onMatchFinished = ::finishMatch
                )

                RoomGameType.BATAK -> BatakTableGame(
                    isActiveMatch = isSeated,
                    matchId = matchId.ifEmpty { "preview_batak" },
                    buyIn = buyInFee,
                    winPayout = winPayout,
                    onMatchFinished = ::finishMatch
                )

                RoomGameType.BILLIARDS -> BilliardsTableGame(
                    isActiveMatch = isSeated,
                    matchId = matchId.ifEmpty { "preview_pool" },
                    buyIn = buyInFee,
                    winPayout = winPayout,
                    onMatchFinished = ::finishMatch
                )
            }
        }
    }
}
