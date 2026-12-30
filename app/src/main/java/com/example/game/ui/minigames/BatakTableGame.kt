package com.example.game.ui.minigames

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalGreen
import kotlin.random.Random

private enum class Suit(val symbol: String, val isRed: Boolean) {
    SPADES("♠", false),
    HEARTS("♥", true),
    DIAMONDS("♦", true),
    CLUBS("♣", false)
}

private data class PlayingCard(val id: Int, val suit: Suit, val rank: Int) {
    fun label(): String = when (rank) {
        11 -> "J"
        12 -> "Q"
        13 -> "K"
        14 -> "A"
        else -> rank.toString()
    }
}

private fun dealBatakHands(): List<List<PlayingCard>> {
    val deck = mutableListOf<PlayingCard>()
    var id = 1
    Suit.entries.forEach { s ->
        for (r in 2..14) deck.add(PlayingCard(id++, s, r))
    }
    deck.shuffle(Random)
    return listOf(
        deck.subList(0, 13).sortedWith(compareBy({ it.suit.ordinal }, { -it.rank })).toList(),
        deck.subList(13, 26).toList(),
        deck.subList(26, 39).toList(),
        deck.subList(39, 52).toList()
    )
}

@Composable
internal fun BatakTableGame(
    isActiveMatch: Boolean,
    matchId: String,
    buyIn: Long,
    winPayout: Long,
    onMatchFinished: (Boolean, Long, String) -> Unit
) {
    val hands = remember(matchId) { dealBatakHands() }
    var playerHand by remember(matchId) { mutableStateOf(hands[0]) }
    var botHands by remember(matchId) { mutableStateOf(listOf(hands[1], hands[2], hands[3])) }
    var phase by remember(matchId) { mutableStateOf("BID") } // BID | TRUMP | PLAY | DONE
    var playerBid by remember(matchId) { mutableIntStateOf(4) }
    var trump by remember(matchId) { mutableStateOf(Suit.SPADES) }
    var playerTricks by remember(matchId) { mutableIntStateOf(0) }
    var botTricks by remember(matchId) { mutableIntStateOf(0) }
    var lastTrickCards by remember(matchId) { mutableStateOf<List<Pair<String, PlayingCard>>>(emptyList()) }
    var status by remember(matchId) { mutableStateOf("İhaleni seç (4..8) ve koz rengini belirle!") }

    fun resolveTrick(played: PlayingCard) {
        val leadSuit = played.suit
        val playedList = mutableListOf("Sen" to played)
        val updatedBots = botHands.toMutableList()
        val names = listOf("Alaçamlı", "Kaptan55", "Pideci")
        for (i in 0..2) {
            val bh = updatedBots[i]
            if (bh.isEmpty()) continue
            val follow = bh.filter { it.suit == leadSuit }
            val trumps = bh.filter { it.suit == trump }
            val pick = when {
                follow.isNotEmpty() -> follow.maxBy { it.rank }
                trumps.isNotEmpty() -> trumps.minBy { it.rank }
                else -> bh.minBy { it.rank }
            }
            updatedBots[i] = bh.filterNot { it.id == pick.id }
            playedList.add(names[i] to pick)
        }
        botHands = updatedBots
        lastTrickCards = playedList

        fun strength(c: PlayingCard): Int = when {
            c.suit == trump -> 100 + c.rank
            c.suit == leadSuit -> 50 + c.rank
            else -> c.rank
        }

        val winner = playedList.maxBy { strength(it.second) }.first
        if (winner == "Sen") {
            playerTricks++
            status = "Eli sen aldın! ($winner)"
        } else {
            botTricks++
            status = "Eli $winner aldı."
        }
        playerHand = playerHand.filterNot { it.id == played.id }

        if (playerHand.isEmpty()) {
            phase = "DONE"
            val won = playerTricks >= playerBid
            if (won) {
                status = "İhale tuttu! ($playerTricks / $playerBid el) +₺$winPayout"
                onMatchFinished(true, winPayout, "Batak ihale galibiyeti ($playerTricks/$playerBid)")
            } else {
                status = "Battın! ($playerTricks / $playerBid el)"
                onMatchFinished(false, 0L, "Batak: ihale tutmadı ($playerTricks/$playerBid)")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF1E3A5F),
            border = BorderStroke(3.dp, Color(0xFF6B4226))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("İhale: $playerBid • Koz: ${trump.symbol}", fontWeight = FontWeight.Bold, color = Color(0xFFFDE047))
                    Text("El: $playerTricks / Bot: $botTricks", fontFamily = JetBrainsMonoFontFamily, color = Color.White, fontSize = 12.sp)
                }

                when (phase) {
                    "BID" -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("İhaleli Batak — Kaç el alırsın?", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(4, 5, 6, 7, 8).forEach { bid ->
                                Button(
                                    onClick = {
                                        playerBid = bid
                                        phase = "TRUMP"
                                        status = "İhale sende ($bid). Şimdi Koz rengini seç!"
                                    },
                                    enabled = isActiveMatch,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF5C518), contentColor = Color(0xFF0B151E)),
                                    modifier = Modifier
                                        .size(50.dp)
                                        .testTag("batak_bid_$bid")
                                ) {
                                    Text("$bid", fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }

                    "TRUMP" -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Koz Rengini Seç", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Suit.entries.forEach { s ->
                                Button(
                                    onClick = {
                                        trump = s
                                        phase = "PLAY"
                                        status = "Koz ${s.symbol} seçildi! Elinden bir kart atarak başla."
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = if (s.isRed) Color(0xFFDC2626) else Color(0xFF0F172A)
                                    ),
                                    modifier = Modifier
                                        .size(56.dp)
                                        .testTag("batak_trump_${s.name.lowercase()}")
                                ) {
                                    Text(s.symbol, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Son El", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            lastTrickCards.forEach { (who, card) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    PlayingCardView(card = card, enabled = false, onClick = {})
                                    Text(who, fontSize = 10.sp, color = Color.White)
                                }
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(status, style = MaterialTheme.typography.bodySmall, color = Color.White)
                    Text("Pot: ₺$winPayout (Giriş ₺$buyIn)", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = Color(0xFFFDE047))
                }
            }
        }

        // Player Card Hand
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            playerHand.forEach { card ->
                PlayingCardView(
                    card = card,
                    enabled = isActiveMatch && phase == "PLAY",
                    onClick = { resolveTrick(card) }
                )
            }
        }

        if (phase == "DONE") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (playerTricks >= playerBid) SignalGreen else Color(0xFF7F1D1D)
            ) {
                Box(modifier = Modifier.padding(14.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (playerTricks >= playerBid) "KAZANDIN! +₺$winPayout" else "BATTIN ($playerTricks / $playerBid)",
                        fontWeight = FontWeight.Black,
                        color = if (playerTricks >= playerBid) Color(0xFF0B151E) else Color.White
                    )
                }
            }
        } else {
            OutlinedButton(
                onClick = {
                    if (phase == "PLAY" && playerHand.isNotEmpty()) {
                        resolveTrick(playerHand.random())
                    }
                },
                enabled = isActiveMatch && phase == "PLAY",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Hızlı Kart At (${playerHand.size} kart kaldı)")
            }
        }
    }
}

@Composable
private fun PlayingCardView(
    card: PlayingCard,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(width = 50.dp, height = 74.dp)
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFFFFDF7),
        shadowElevation = if (enabled) 4.dp else 1.dp,
        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = card.label(),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 18.sp,
                color = if (card.suit.isRed) Color(0xFFDC2626) else Color(0xFF0F172A)
            )
            Text(
                text = card.suit.symbol,
                fontSize = 20.sp,
                color = if (card.suit.isRed) Color(0xFFDC2626) else Color(0xFF0F172A)
            )
        }
    }
}
