package com.example.game.ui.minigames

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalGreen
import kotlinx.coroutines.delay
import kotlin.random.Random

private fun scoreSelectedMeld(tiles: List<ClassicTile>): Int {
    if (tiles.size < 3) return 0
    val sameNum = tiles.map { it.number }.distinct().size == 1 && tiles.map { it.color }.distinct().size == tiles.size
    val sameColRun = tiles.map { it.color }.distinct().size == 1 && run {
        val sorted = tiles.map { it.number }.sorted()
        sorted.zipWithNext().all { (a, b) -> b == a + 1 }
    }
    return if (sameNum || sameColRun) tiles.sumOf { it.number.coerceAtLeast(1) } else 0
}

@Composable
internal fun Okey101TableGame(
    isActiveMatch: Boolean,
    matchId: String,
    buyIn: Long,
    winPayout: Long,
    onMatchFinished: (Boolean, Long, String) -> Unit
) {
    var deck by remember(matchId) { mutableStateOf(buildOkeyDeck()) }
    var rack by remember(matchId) { mutableStateOf(deck.take(21).also { repeat(21) { deck.removeAt(0) } }) }
    var selectedUids by remember(matchId) { mutableStateOf(setOf<Int>()) }
    var openedMelds by remember(matchId) { mutableStateOf(listOf<List<ClassicTile>>()) }
    var playerScore by remember(matchId) { mutableIntStateOf(0) }
    var requiredThreshold by remember(matchId) { mutableIntStateOf(101) }
    var katlamali by remember(matchId) { mutableStateOf(true) }
    var botMaxScore by remember(matchId) { mutableIntStateOf(0) }
    var turn by remember(matchId) { mutableIntStateOf(0) }
    var status by remember(matchId) { mutableStateOf("Per seç (3+ taş) ve 101 barajını aç! Katlamalı mod aktif.") }
    var finished by remember(matchId) { mutableStateOf(false) }

    val selectedTiles = remember(rack, selectedUids) { rack.filter { it.uid in selectedUids } }
    val pendingPoints = remember(selectedTiles) { scoreSelectedMeld(selectedTiles) }

    LaunchedEffect(turn, isActiveMatch, finished) {
        if (!isActiveMatch || finished || turn == 0) return@LaunchedEffect
        delay(500L)
        if (deck.isNotEmpty()) deck.removeAt(0)
        if (Random.nextFloat() < 0.35f) {
            val gain = Random.nextInt(18, 42)
            val nextBot = botMaxScore + gain
            if (nextBot >= requiredThreshold && katlamali) {
                botMaxScore = nextBot
                requiredThreshold = nextBot + 1
                status = "Bot ${nextBot} açtı! Katlamalı yeni baraj: $requiredThreshold"
            } else {
                botMaxScore = nextBot
            }
        }
        turn = (turn + 1) % 4
        if (turn == 0 && playerScore < requiredThreshold && botMaxScore > 170) {
            finished = true
            status = "Rakip 101 elini kapattı (Ceza puanı)."
            onMatchFinished(false, 0L, "101 Okey: rakip kazandı")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF0F3D3E),
            border = BorderStroke(3.dp, Color(0xFF6B4226))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("101 Baraj: $playerScore / $requiredThreshold", fontWeight = FontWeight.Bold, color = Color(0xFFFDE047), fontSize = 14.sp)
                        Text("Rakip en yüksek: $botMaxScore • Deste: ${deck.size}", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Katlamalı", fontSize = 11.sp, color = Color.White)
                        Switch(
                            checked = katlamali,
                            onCheckedChange = { if (playerScore == 0) katlamali = it }
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { (playerScore.toFloat() / requiredThreshold.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = SignalGreen,
                    trackColor = Color.Black.copy(alpha = 0.35f)
                )

                // Opened melds felt area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.22f))
                        .padding(8.dp)
                ) {
                    if (openedMelds.isEmpty()) {
                        Text(
                            "Masaya açılan perler burada görünür.\nEn az 3'lü sıralı veya aynı sayılı farklı renkli taşları seç.",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            openedMelds.forEach { group ->
                                Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.14f)) {
                                    Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        group.forEach { t ->
                                            Text(
                                                "${t.color.short}${t.number}",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(t.color.argb).copy(alpha = 1f),
                                                modifier = Modifier
                                                    .background(Color(0xFFFFFBEB), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Text(status, style = MaterialTheme.typography.bodySmall, color = Color.White)
                Text(
                    "Seçili per puanı: $pendingPoints • Pot: ₺$winPayout (Giriş ₺$buyIn)",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = Color(0xFFFDE047)
                )
            }
        }

        // Player 101 Rack
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF5C3A21))
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rack.forEach { tile ->
                    OkeyTileFace(
                        tile = tile,
                        isJoker = false,
                        selected = tile.uid in selectedUids,
                        onClick = {
                            if (!isActiveMatch || finished) return@OkeyTileFace
                            selectedUids = if (tile.uid in selectedUids) selectedUids - tile.uid else selectedUids + tile.uid
                        }
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { rack = rack.sortedWith(compareBy({ it.color.ordinal }, { it.number })) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) { Text("Seri Diz", fontSize = 12.sp) }

            Button(
                onClick = {
                    if (deck.isNotEmpty() && turn == 0) {
                        val drawn = deck.removeAt(0)
                        deck = deck.toMutableList()
                        rack = rack + drawn
                        turn = 1
                        status = "Taş çekildi, sıra botlarda."
                    }
                },
                enabled = isActiveMatch && !finished && turn == 0 && deck.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = Color(0xFF0B151E)),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) { Text("Taş Çek", fontWeight = FontWeight.Bold, fontSize = 12.sp) }

            Button(
                onClick = {
                    openedMelds = openedMelds + listOf(selectedTiles)
                    rack = rack.filterNot { it.uid in selectedUids }
                    selectedUids = emptySet()
                    playerScore += pendingPoints
                    if (playerScore >= requiredThreshold) {
                        if (katlamali && requiredThreshold < 130) requiredThreshold = playerScore + 1
                        status = "Per açıldı (+$pendingPoints)! Toplam: $playerScore"
                    } else {
                        status = "Per masaya indi (+$pendingPoints). Baraj için ${requiredThreshold - playerScore} kaldı."
                    }
                },
                enabled = isActiveMatch && !finished && pendingPoints > 0,
                colors = ButtonDefaults.buttonColors(containerColor = SignalGreen, contentColor = Color(0xFF0B151E)),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("okey101_open_btn")
            ) { Text("Per Aç (+$pendingPoints)", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
        }

        val won = playerScore >= requiredThreshold
        Button(
            onClick = {
                finished = true
                status = "101 barajını aşıp kazandın! (+₺$winPayout)"
                onMatchFinished(true, winPayout, "101 Okey masa galibiyeti ($playerScore puan)")
            },
            enabled = isActiveMatch && !finished && won,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (won) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (won) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("okey101_finish_btn")
        ) {
            Text(if (won) "ELİ BİTİR & AL (+₺$winPayout)" else "Barajı geç ($playerScore/$requiredThreshold)", fontWeight = FontWeight.Bold)
        }
    }
}
