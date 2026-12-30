package com.example.game.ui.minigames

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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

internal enum class TileColor(val argb: Long, val short: String) {
    RED(0xFFDC2626, "K"),
    BLUE(0xFF0284C7, "M"),
    BLACK(0xFF1E293B, "S"),
    YELLOW(0xFFD97706, "T")
}

internal data class ClassicTile(
    val uid: Int,
    val color: TileColor,
    val number: Int,
    val isFakeOkey: Boolean = false
)

internal fun buildOkeyDeck(): MutableList<ClassicTile> {
    val list = mutableListOf<ClassicTile>()
    var id = 1
    repeat(2) {
        TileColor.entries.forEach { c ->
            for (n in 1..13) list.add(ClassicTile(id++, c, n))
        }
        list.add(ClassicTile(id++, TileColor.BLACK, 0, isFakeOkey = true))
    }
    list.shuffle(Random)
    return list
}

internal fun ClassicTile.isOkeyJoker(okeyColor: TileColor, okeyNum: Int): Boolean =
    !isFakeOkey && color == okeyColor && number == okeyNum

internal fun ClassicTile.effectiveValue(okeyColor: TileColor, okeyNum: Int): Pair<TileColor, Int> =
    if (isFakeOkey) okeyColor to okeyNum else color to number

internal fun countMeldGroups(rack: List<ClassicTile>, okeyColor: TileColor, okeyNum: Int): Pair<Int, Int> {
    val jokers = rack.count { it.isOkeyJoker(okeyColor, okeyNum) }
    val regulars = rack.filter { !it.isOkeyJoker(okeyColor, okeyNum) }
        .map { it.effectiveValue(okeyColor, okeyNum) }
    val runs = regulars.groupBy { it.first }.values.sumOf { group ->
        val vals = group.map { it.second }.distinct().sorted()
        var found = 0
        var runLen = 1
        for (i in 1 until vals.size) {
            if (vals[i] == vals[i - 1] + 1) runLen++
            else {
                if (runLen >= 3) found++
                runLen = 1
            }
        }
        if (runLen >= 3) found++
        found
    }
    val sets = regulars.groupBy { it.second }.values.count { group ->
        group.map { it.first }.distinct().size >= 3
    }
    val pairs = regulars.groupBy { it }.values.count { it.size >= 2 }
    return (runs + sets + if (jokers >= 1 && regulars.size >= 2) 1 else 0) to (pairs + jokers / 2)
}

@Composable
internal fun OkeyTableGame(
    isActiveMatch: Boolean,
    matchId: String,
    buyIn: Long,
    winPayout: Long,
    onMatchFinished: (Boolean, Long, String) -> Unit
) {
    var deck by remember(matchId) { mutableStateOf(buildOkeyDeck()) }
    var indicator by remember(matchId) { mutableStateOf(deck.removeAt(0)) }
    val okeyColor = if (indicator.isFakeOkey) TileColor.RED else indicator.color
    val okeyNum = if (indicator.isFakeOkey) 1 else if (indicator.number == 13) 1 else indicator.number + 1

    var rack by remember(matchId) { mutableStateOf(deck.take(14).also { repeat(14) { deck.removeAt(0) } }) }
    var lastDiscard by remember(matchId) { mutableStateOf<ClassicTile?>(null) }
    var selectedUid by remember(matchId) { mutableStateOf<Int?>(null) }
    var turn by remember(matchId) { mutableIntStateOf(0) } // 0 = player, 1..3 = bots
    var drewThisTurn by remember(matchId) { mutableStateOf(false) }
    var roundOver by remember(matchId) { mutableStateOf(false) }
    var botStatus by remember(matchId) { mutableStateOf("Sıra sende: Ortadan veya yandan taş çek.") }
    var roundCount by remember(matchId) { mutableIntStateOf(1) }

    val meldStats = remember(rack, indicator) { countMeldGroups(rack, okeyColor, okeyNum) }
    val canWin = !roundOver && (meldStats.first >= 3 || meldStats.second >= 6)

    // Bot turns 1 -> 2 -> 3 -> 0
    LaunchedEffect(turn, isActiveMatch, roundOver) {
        if (!isActiveMatch || roundOver || turn == 0) return@LaunchedEffect
        val botName = listOf("", "Alaçamlı", "Kaptan55", "Pideci")[turn]
        botStatus = "$botName düşünüyor..."
        delay(550L)
        if (deck.isNotEmpty()) {
            val drawn = deck.removeAt(0)
            lastDiscard = drawn
            deck = deck.toMutableList()
        }
        if (deck.isEmpty()) {
            roundOver = true
            botStatus = "Deste bitti! El berabere."
            onMatchFinished(false, 0L, "Okey eli berabere bitti")
            return@LaunchedEffect
        }
        if (roundCount >= 18 && Random.nextFloat() < 0.08f) {
            roundOver = true
            botStatus = "$botName bitirdi! Yeni el açabilirsin."
            onMatchFinished(false, 0L, "Okey: $botName kazandı")
            return@LaunchedEffect
        }
        turn = (turn + 1) % 4
        if (turn == 0) {
            roundCount++
            drewThisTurn = false
            botStatus = "Sıra sende! Taş çekip bir taş at."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Felt Table Center
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF14532D),
            border = BorderStroke(3.dp, Color(0xFF6B4226))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BotSeatChip("Alaçamlı", turn == 1)
                    BotSeatChip("Kaptan55", turn == 2)
                    BotSeatChip("Pideci", turn == 3)
                }

                // Indicator + Deck + Last Discard
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Gösterge", fontSize = 10.sp, color = Color(0xFFBBF7D0))
                        Spacer(modifier = Modifier.height(3.dp))
                        OkeyTileFace(indicator, isJoker = false, selected = false, onClick = {})
                        Text("Okey: ${okeyColor.short}$okeyNum", fontSize = 10.sp, color = Color(0xFFFDE047), fontWeight = FontWeight.Bold)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Deste (${deck.size})", fontSize = 10.sp, color = Color(0xFFBBF7D0))
                        Spacer(modifier = Modifier.height(3.dp))
                        Surface(
                            modifier = Modifier
                                .size(width = 46.dp, height = 62.dp)
                                .clickable(enabled = isActiveMatch && !roundOver && turn == 0 && !drewThisTurn && deck.isNotEmpty()) {
                                    val drawn = deck.removeAt(0)
                                    deck = deck.toMutableList()
                                    rack = rack + drawn
                                    drewThisTurn = true
                                    botStatus = "Taş çektin! Atmak için ıstakadan bir taşa çift dokun veya seçip 'At' de."
                                }
                                .testTag("okey_draw_deck_btn"),
                            shape = RoundedCornerShape(8.dp),
                            color = if (turn == 0 && !drewThisTurn) Color(0xFFF5C518) else Color(0xFF334155)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("ÇEK", fontWeight = FontWeight.Black, fontSize = 12.sp, color = Color(0xFF0B151E))
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Yandan", fontSize = 10.sp, color = Color(0xFFBBF7D0))
                        Spacer(modifier = Modifier.height(3.dp))
                        val disc = lastDiscard
                        if (disc != null) {
                            OkeyTileFace(
                                tile = disc,
                                isJoker = disc.isOkeyJoker(okeyColor, okeyNum),
                                selected = false,
                                onClick = {
                                    if (isActiveMatch && !roundOver && turn == 0 && !drewThisTurn) {
                                        rack = rack + disc
                                        lastDiscard = null
                                        drewThisTurn = true
                                        botStatus = "Yandaki taşı aldın. Şimdi bir taş at."
                                    }
                                }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(width = 46.dp, height = 62.dp)
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Boş", fontSize = 10.sp, color = Color.White.copy(alpha = 0.5f))
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = botStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                    Text(
                        text = "Per: ${meldStats.first}/3 • Çift: ${meldStats.second}/6 • Pot: ₺$winPayout (Giriş ₺$buyIn)",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = Color(0xFFFDE047)
                    )
                }
            }
        }

        // Player Wooden Rack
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
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                rack.forEach { tile ->
                    OkeyTileFace(
                        tile = tile,
                        isJoker = tile.isOkeyJoker(okeyColor, okeyNum),
                        selected = selectedUid == tile.uid,
                        onClick = {
                            if (!isActiveMatch || roundOver) return@OkeyTileFace
                            if (selectedUid == tile.uid && turn == 0 && drewThisTurn && rack.size > 14) {
                                rack = rack.filterNot { it.uid == tile.uid }
                                lastDiscard = tile
                                selectedUid = null
                                drewThisTurn = false
                                turn = 1
                            } else {
                                selectedUid = if (selectedUid == tile.uid) null else tile.uid
                            }
                        }
                    )
                }
            }
        }

        // Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    rack = rack.sortedWith(compareBy({ it.color.ordinal }, { it.number }))
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text("Seri Diz", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = {
                    rack = rack.sortedWith(compareBy({ it.number }, { it.color.ordinal }))
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text("Çift Diz", fontSize = 12.sp)
            }
            Button(
                onClick = {
                    val sel = rack.firstOrNull { it.uid == selectedUid } ?: return@Button
                    rack = rack.filterNot { it.uid == sel.uid }
                    lastDiscard = sel
                    selectedUid = null
                    drewThisTurn = false
                    turn = 1
                },
                enabled = isActiveMatch && !roundOver && turn == 0 && drewThisTurn && selectedUid != null && rack.size > 14,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("okey_discard_btn")
            ) {
                Text("Taş At", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        Button(
            onClick = {
                roundOver = true
                botStatus = "Tebrikler! Okey elini bitirdin (+₺$winPayout)."
                onMatchFinished(true, winPayout, "Okey masa birinciliği")
            },
            enabled = isActiveMatch && canWin,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (canWin) SignalGreen else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (canWin) Color(0xFF0B151E) else MaterialTheme.colorScheme.onSurfaceVariant
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("okey_finish_btn")
        ) {
            Text(
                if (canWin) "BİTİR & AL (+₺$winPayout)" else "Bitirmek için 3 Per veya 6 Çift tamamla",
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
internal fun OkeyTileFace(
    tile: ClassicTile,
    isJoker: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(width = 42.dp, height = 60.dp)
            .border(
                width = if (selected) 2.5.dp else if (isJoker) 2.dp else 0.dp,
                color = if (selected) SignalGreen else if (isJoker) Color(0xFFF5C518) else Color.Transparent,
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(7.dp),
        color = if (isJoker) Color(0xFFFEF9C3) else Color(0xFFFFFBEB),
        shadowElevation = if (selected) 6.dp else 2.dp
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (tile.isFakeOkey) "★" else tile.number.toString(),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 18.sp,
                color = Color(tile.color.argb)
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isJoker) Color(0xFFF59E0B) else Color(tile.color.argb))
            )
        }
    }
}

@Composable
internal fun BotSeatChip(name: String, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) Color(0xFFF5C518) else Color.Black.copy(alpha = 0.35f)
    ) {
        Text(
            text = name,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) Color(0xFF0B151E) else Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
