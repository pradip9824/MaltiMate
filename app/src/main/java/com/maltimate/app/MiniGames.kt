package com.maltimate.app

import android.media.AudioManager
import androidx.activity.compose.BackHandler
import android.media.ToneGenerator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.random.Random

// ---------- Mini-games ----------
// Lightning Round, Memory Pairs and Falling Words. All offline,
// using only vocab from lessons the learner has completed, so
// games never quiz words that haven't been taught yet. XP and
// streak integrate with lessons; best scores persist locally.

private enum class MiniGame { Lightning, Memory, Falling }

private val GameGreen = Color(0xFF58CC02)
private val GameBlue = Color(0xFF1CB0F6)
private val GameRed = Color(0xFFFF4B4B)
private val GameNavy = Color(0xFF101B2D)

/**
 * Vocab the learner has actually been taught: the union of
 * itemsFor(lesson) over COMPLETED lessons only, deduped by
 * Maltese text. Unlocked-but-not-completed lessons contribute
 * nothing, so games never quiz unknown words. The pool grows
 * automatically as more lessons are completed.
 */
private fun gameVocabPool(completedIds: Set<String>): List<Vocab> =
    gameLessons
        .filter { it.id in completedIds }
        .flatMap { itemsFor(it) }
        .distinctBy { it.maltese.lowercase() }

private data class GameQuestion(val item: Vocab, val options: List<String>)

private fun nextQuestion(pool: List<Vocab>, random: Random, avoid: Vocab?): GameQuestion {
    var item = pool.random(random)
    var guard = 0
    while (item == avoid && guard++ < 10) item = pool.random(random)
    // Distractors come only from the learned pool too; with a
    // small pool this simply yields fewer than 4 options.
    val distractors = pool.filter { it != item }
        .map { it.english }
        .filter { !it.equals(item.english, ignoreCase = true) }
        .distinct().shuffled(random).take(3)
    return GameQuestion(item, (distractors + item.english).shuffled(random))
}

@Composable
fun GamesScreen(
    completedIds: Set<String>,
    speak: (List<SpeakSegment>, () -> Unit) -> Unit,
    stopSpeaking: () -> Unit,
    onBack: () -> Unit,
    onGoToLessons: () -> Unit,
    onGameFinished: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("maltimate", 0) }
    var activeGame by remember { mutableStateOf<MiniGame?>(null) }
    var session by remember { mutableIntStateOf(0) }
    val pool = remember(completedIds) { gameVocabPool(completedIds) }
    val tones = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 60) }
    DisposableEffect(Unit) {
        onDispose {
            stopSpeaking()
            tones.release()
        }
    }

    fun play(game: MiniGame) {
        bumpCounter(prefs, "ach_games_played")
        session++
        activeGame = game
    }

    // Back from a running game returns to the games hub; back from
    // the hub is handled at app level (previous tab).
    BackHandler(enabled = activeGame != null) {
        stopSpeaking()
        activeGame = null
    }
    when (val game = activeGame) {
        null -> GamesHub(
            poolSize = pool.size,
            bestLightning = prefs.getInt("best_lightning", 0),
            bestMemoryMoves = prefs.getInt("best_memory_moves", 0),
            bestMemoryTime = prefs.getInt("best_memory_time", 0),
            bestFalling = prefs.getInt("best_falling", 0),
            onBack = onBack,
            onGoToLessons = onGoToLessons,
            onPlay = { play(it) },
            modifier = modifier
        )
        else -> key(game, session) {
            when (game) {
                MiniGame.Lightning -> LightningGame(
                    pool = pool, tones = tones, speak = speak,
                    onExit = { activeGame = null },
                    onPlayAgain = { play(MiniGame.Lightning) },
                    onFinished = onGameFinished,
                    modifier = modifier
                )
                MiniGame.Memory -> MemoryGame(
                    pool = pool, tones = tones,
                    onExit = { activeGame = null },
                    onPlayAgain = { play(MiniGame.Memory) },
                    onFinished = onGameFinished,
                    modifier = modifier
                )
                MiniGame.Falling -> FallingGame(
                    pool = pool, tones = tones,
                    onExit = { activeGame = null },
                    onPlayAgain = { play(MiniGame.Falling) },
                    onFinished = onGameFinished,
                    modifier = modifier
                )
            }
        }
    }
}

@Composable
private fun GamesHub(
    poolSize: Int,
    bestLightning: Int,
    bestMemoryMoves: Int,
    bestMemoryTime: Int,
    bestFalling: Int,
    onBack: () -> Unit,
    onGoToLessons: () -> Unit,
    onPlay: (MiniGame) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text("🎮 Mini-games", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (poolSize == 0) {
            // No completed lessons yet: never quiz unlearned words.
            FenkuSpeech(
                "Complete your first lesson to unlock games with your learned words! 🐾",
                Modifier.fillMaxWidth(), fenkuSize = 96.dp
            )
            Button(
                onClick = onGoToLessons,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GameGreen)
            ) {
                Icon(Icons.Default.MenuBook, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Go to lessons", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
            Text(
                "Games only use words from lessons you have finished, so every word will be one you know. Your best scores are saved for when you return.",
                color = Color.Gray, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            return@Column
        }
        FenkuSpeech(
            "Ejja nilagħbu! 🐾 (Let's play! Playing with $poolSize ${if (poolSize == 1) "word" else "words"} you've learned, bonus XP for every game.)",
            Modifier.fillMaxWidth(), fenkuSize = 76.dp
        )
        GameCard(
            emoji = "⚡", title = "Lightning Round", color = Color(0xFFFFC800),
            description = "60 seconds! Tap the right meaning as fast as you can. Wrong answers cost 3 seconds.",
            best = if (bestLightning > 0) "Best score: $bestLightning" else "No score yet — be the first!",
            onPlay = { onPlay(MiniGame.Lightning) }
        )
        GameCard(
            emoji = "🃏", title = "Memory Pairs", color = Color(0xFFCE82FF),
            description = "Flip the cards and match Maltese words with their English meanings. Fewest moves wins!",
            best = if (bestMemoryMoves > 0) "Best: $bestMemoryMoves moves in ${bestMemoryTime}s" else "No win yet — you can do it!",
            onPlay = { onPlay(MiniGame.Memory) }
        )
        GameCard(
            emoji = "🌧️", title = "Falling Words", color = GameBlue,
            description = "Maltese words fall from the sky — catch each one by tapping its meaning before it lands. 3 lives!",
            best = if (bestFalling > 0) "Best score: $bestFalling" else "No score yet — catch them all!",
            onPlay = { onPlay(MiniGame.Falling) }
        )
        Text(
            "Games earn XP and count toward your daily streak 🔥",
            color = Color.Gray, style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun GameCard(
    emoji: String, title: String, color: Color,
    description: String, best: String, onPlay: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(54.dp).background(color.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center
                ) { Text(emoji, fontSize = 28.sp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(best, color = Color(0xFFB8860B), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(description, color = Color.Gray)
            Button(
                onClick = onPlay,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = color)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Play", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        }
    }
}

@Composable
private fun GameHeader(title: String, onExit: () -> Unit, trailing: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(onClick = onExit) {
            Icon(Icons.Default.Close, contentDescription = "Quit game", tint = Color.Gray)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun GameResults(
    title: String,
    scoreLine: String,
    detail: String,
    xpEarned: Int,
    newBest: Boolean,
    onPlayAgain: () -> Unit,
    onExit: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FenkuImage(size = 140.dp, celebrate = newBest)
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = GameGreen)
        if (newBest) {
            Text("🏆 New best score! Fenku is so proud — \"Prosit!\"", fontWeight = FontWeight.Bold, color = Color(0xFFB8860B))
        }
        Text(scoreLine, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        Text(detail, color = Color.Gray, textAlign = TextAlign.Center)
        Surface(color = Color(0xFFFFF3D6), shape = RoundedCornerShape(14.dp)) {
            Text(
                "+$xpEarned XP",
                fontWeight = FontWeight.ExtraBold, color = Color(0xFFB8860B),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = onPlayAgain,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GameGreen)
        ) { Text("Play again", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("Back to games", fontWeight = FontWeight.Bold)
        }
    }
}

// ---------- ⚡ Lightning Round ----------

@Composable
private fun LightningGame(
    pool: List<Vocab>,
    tones: ToneGenerator,
    speak: (List<SpeakSegment>, () -> Unit) -> Unit,
    onExit: () -> Unit,
    onPlayAgain: () -> Unit,
    onFinished: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("maltimate", 0) }
    val random = remember { Random(System.currentTimeMillis()) }
    var question by remember { mutableStateOf(nextQuestion(pool, random, null)) }
    var timeLeft by remember { mutableFloatStateOf(60f) }
    var score by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var wrong by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf(false) }
    var awarded by remember { mutableStateOf(false) }
    var newBest by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(finished) {
        while (!finished) {
            delay(100)
            timeLeft -= 0.1f
            if (timeLeft <= 0f) {
                timeLeft = 0f
                finished = true
            }
        }
    }
    LaunchedEffect(finished) {
        if (finished && !awarded) {
            awarded = true
            if (score > prefs.getInt("best_lightning", 0)) {
                newBest = score > 0
                prefs.edit().putInt("best_lightning", score).apply()
            }
            onFinished(max(0, minOf(30, score / 10)))
        }
    }

    fun pick(option: String) {
        if (picked != null || finished) return
        picked = option
        if (option == question.item.english) {
            combo++
            correct++
            score += if (combo >= 5) 20 else 10
            tones.startTone(ToneGenerator.TONE_PROP_ACK, 120)
        } else {
            combo = 0
            wrong++
            timeLeft = max(0f, timeLeft - 3f)
            tones.startTone(ToneGenerator.TONE_PROP_NACK, 200)
        }
        scope.launch {
            delay(300)
            if (!finished) {
                question = nextQuestion(pool, random, question.item)
                picked = null
            }
        }
    }

    Column(
        modifier.fillMaxSize().background(Color.White).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GameHeader("⚡ Lightning Round", onExit) {
            Text("Score $score", fontWeight = FontWeight.ExtraBold, color = Color(0xFFB8860B))
        }
        if (finished) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                GameResults(
                    title = "Time's up!",
                    scoreLine = "$score points",
                    detail = "$correct correct · $wrong wrong\nBest: ${prefs.getInt("best_lightning", 0)}",
                    xpEarned = max(0, minOf(30, score / 10)),
                    newBest = newBest,
                    onPlayAgain = onPlayAgain,
                    onExit = onExit
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LinearProgressIndicator(
                    progress = { (timeLeft / 60f).coerceIn(0f, 1f) },
                    modifier = Modifier.weight(1f).height(14.dp),
                    color = if (timeLeft <= 10f) GameRed else Color(0xFFFFC800),
                    trackColor = Color(0xFFE5E5E5)
                )
                Text("${timeLeft.toInt()}s", fontWeight = FontWeight.ExtraBold,
                    color = if (timeLeft <= 10f) GameRed else GameNavy)
            }
            if (combo >= 3) {
                Text(
                    "🔥 Combo x$combo" + if (combo >= 5) " — double points!" else "",
                    fontWeight = FontWeight.Bold, color = Color(0xFFFF9600),
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (question.item.picture.isNotBlank()) Text(question.item.picture, fontSize = 54.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "\"${question.item.maltese}\"",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold, color = GameBlue,
                        textAlign = TextAlign.Center
                    )
                    IconButton(onClick = { speak(listOf(SpeakSegment("mt", question.item.maltese))) {} }) {
                        Icon(Icons.Default.VolumeUp, contentDescription = "Hear it", tint = GameBlue)
                    }
                }
                Text("[${question.item.pronunciation}]", color = Color.Gray)
                Text("What does it mean?", color = Color.Gray, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            question.options.forEach { option ->
                val isPicked = picked == option
                val isAnswer = option == question.item.english
                val container = when {
                    picked == null -> Color(0xFFF3F6FC)
                    isAnswer -> Color(0xFFD7FFB8)
                    isPicked -> Color(0xFFFFDFE0)
                    else -> Color(0xFFF3F6FC)
                }
                val border = when {
                    picked != null && isAnswer -> GameGreen
                    picked != null && isPicked -> GameRed
                    else -> Color(0xFFD8DEE7)
                }
                Surface(
                    color = container,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                        .border(2.dp, border, RoundedCornerShape(16.dp))
                        .clickable(enabled = picked == null) { pick(option) }
                ) {
                    Text(
                        option,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp)
                    )
                }
            }
        }
    }
}

// ---------- 🃏 Memory Pairs ----------

private data class MemoryCard(val id: Int, val pairId: Int, val text: String, val emoji: String, val isMaltese: Boolean)

@Composable
private fun MemoryGame(
    pool: List<Vocab>,
    tones: ToneGenerator,
    onExit: () -> Unit,
    onPlayAgain: () -> Unit,
    onFinished: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("maltimate", 0) }
    val cards = remember {
        // Up to 6 pairs, fewer when the learned pool is smaller —
        // never top up with unlearned words.
        val items = pool.distinctBy { it.english.lowercase() }
            .distinctBy { it.maltese.lowercase() }
            .shuffled().take(6)
        items.flatMapIndexed { i, item ->
            listOf(
                MemoryCard(i * 2, i, item.maltese, item.picture, isMaltese = true),
                MemoryCard(i * 2 + 1, i, item.english, item.picture, isMaltese = false)
            )
        }.shuffled()
    }
    var flipped by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var matched by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var moves by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableIntStateOf(0) }
    var lockBoard by remember { mutableStateOf(false) }
    var awarded by remember { mutableStateOf(false) }
    var newBest by remember { mutableStateOf(false) }
    val won = matched.size == cards.size && cards.isNotEmpty()
    val scope = rememberCoroutineScope()

    LaunchedEffect(won) {
        while (!won) {
            delay(1000)
            seconds++
        }
    }
    LaunchedEffect(won) {
        if (won && !awarded) {
            awarded = true
            val bestMoves = prefs.getInt("best_memory_moves", 0)
            if (bestMoves == 0 || moves < bestMoves) {
                newBest = true
                prefs.edit()
                    .putInt("best_memory_moves", moves)
                    .putInt("best_memory_time", seconds)
                    .apply()
            }
            onFinished(memoryXp(moves))
        }
    }

    fun flip(card: MemoryCard) {
        if (lockBoard || won || card.id in flipped || card.id in matched) return
        val nowFlipped = flipped + card.id
        flipped = nowFlipped
        if (nowFlipped.size == 2) {
            moves++
            val pair = cards.filter { it.id in nowFlipped }
            if (pair.size == 2 && pair[0].pairId == pair[1].pairId) {
                matched = matched + nowFlipped
                flipped = emptySet()
                tones.startTone(ToneGenerator.TONE_PROP_ACK, 150)
            } else {
                lockBoard = true
                tones.startTone(ToneGenerator.TONE_PROP_NACK, 180)
                scope.launch {
                    delay(850)
                    flipped = emptySet()
                    lockBoard = false
                }
            }
        }
    }

    Column(
        modifier.fillMaxSize().background(Color.White).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GameHeader("🃏 Memory Pairs", onExit) {
            Text("Moves $moves · ${seconds}s", fontWeight = FontWeight.ExtraBold, color = Color(0xFF7B4BA6))
        }
        if (won) {
            val pairCount = cards.size / 2
            val stars = when { moves <= pairCount + 3 -> 3; moves <= pairCount * 2 -> 2; else -> 1 }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                GameResults(
                    title = "You matched them all!",
                    scoreLine = "⭐".repeat(stars) + "  $moves moves · ${seconds}s",
                    detail = "Best: ${prefs.getInt("best_memory_moves", 0)} moves" +
                        if (pairCount >= 6 && moves <= 12) "\n🃏 Memory Master badge territory!" else "",
                    xpEarned = memoryXp(moves),
                    newBest = newBest,
                    onPlayAgain = onPlayAgain,
                    onExit = onExit
                )
            }
        } else {
            Text(
                "Match each Maltese word with its English meaning. Pairs found: ${matched.size / 2}/${cards.size / 2}",
                color = Color.Gray, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            cards.chunked(3).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { card ->
                        val faceUp = card.id in flipped || card.id in matched
                        val isMatched = card.id in matched
                        Surface(
                            color = when {
                                isMatched -> Color(0xFFD7FFB8)
                                faceUp -> Color(0xFFE9EEFF)
                                else -> Color(0xFF7B4BA6)
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight()
                                .border(
                                    2.dp,
                                    if (isMatched) GameGreen else Color.Transparent,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { flip(card) }
                        ) {
                            Box(
                                Modifier.fillMaxSize().padding(6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (faceUp) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        if (card.emoji.isNotBlank()) Text(card.emoji, fontSize = 26.sp)
                                        Text(
                                            card.text,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            lineHeight = 17.sp,
                                            textAlign = TextAlign.Center,
                                            color = if (card.isMaltese) GameBlue else GameNavy
                                        )
                                    }
                                } else {
                                    Text("🐾", fontSize = 30.sp)
                                }
                            }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private fun memoryXp(moves: Int): Int = max(10, minOf(30, 42 - moves))

// ---------- 🌧️ Falling Words ----------

@Composable
private fun FallingGame(
    pool: List<Vocab>,
    tones: ToneGenerator,
    onExit: () -> Unit,
    onPlayAgain: () -> Unit,
    onFinished: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("maltimate", 0) }
    val random = remember { Random(System.currentTimeMillis()) }
    var question by remember { mutableStateOf(nextQuestion(pool, random, null)) }
    var progress by remember { mutableFloatStateOf(0f) }
    var xFraction by remember { mutableFloatStateOf(random.nextFloat() * 0.55f) }
    var score by remember { mutableIntStateOf(0) }
    var caught by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(3) }
    var combo by remember { mutableIntStateOf(0) }
    var disabled by remember { mutableStateOf<Set<String>>(emptySet()) }
    var paused by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var awarded by remember { mutableStateOf(false) }
    var newBest by remember { mutableStateOf(false) }
    // Seconds for a word to fall: starts gentle, speeds up as you catch.
    val fallSeconds = max(2.1f, 4.6f - caught * 0.12f)

    fun nextWord() {
        question = nextQuestion(pool, random, question.item)
        progress = 0f
        xFraction = random.nextFloat() * 0.55f
        disabled = emptySet()
    }

    LaunchedEffect(finished, paused) {
        var last = System.currentTimeMillis()
        while (!finished && !paused) {
            delay(16)
            val now = System.currentTimeMillis()
            val dt = (now - last) / 1000f
            last = now
            progress += dt / fallSeconds
            if (progress >= 1f) {
                lives--
                combo = 0
                tones.startTone(ToneGenerator.TONE_PROP_NACK, 220)
                if (lives <= 0) finished = true else nextWord()
            }
        }
    }
    LaunchedEffect(finished) {
        if (finished && !awarded) {
            awarded = true
            if (score > prefs.getInt("best_falling", 0)) {
                newBest = score > 0
                prefs.edit().putInt("best_falling", score).apply()
            }
            onFinished(max(0, minOf(30, score / 10)))
        }
    }

    fun pick(option: String) {
        if (finished || paused || option in disabled) return
        if (option == question.item.english) {
            combo++
            caught++
            score += if (combo >= 5) 20 else 10
            tones.startTone(ToneGenerator.TONE_PROP_ACK, 120)
            nextWord()
        } else {
            combo = 0
            lives--
            disabled = disabled + option
            tones.startTone(ToneGenerator.TONE_PROP_NACK, 200)
            if (lives <= 0) finished = true
        }
    }

    Column(
        modifier.fillMaxSize().background(Color.White).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GameHeader("🌧️ Falling Words", onExit) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Score $score  ", fontWeight = FontWeight.ExtraBold, color = Color(0xFFB8860B))
                Text("❤️".repeat(max(0, lives)), fontSize = 16.sp)
                IconButton(onClick = { paused = !paused }) {
                    Icon(
                        if (paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = if (paused) "Resume" else "Pause"
                    )
                }
            }
        }
        if (finished) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                GameResults(
                    title = "Game over!",
                    scoreLine = "$score points",
                    detail = "$caught words caught\nBest: ${prefs.getInt("best_falling", 0)}",
                    xpEarned = max(0, minOf(30, score / 10)),
                    newBest = newBest,
                    onPlayAgain = onPlayAgain,
                    onExit = onExit
                )
            }
        } else {
            if (combo >= 3) {
                Text(
                    "🔥 Combo x$combo" + if (combo >= 5) " — double points!" else "",
                    fontWeight = FontWeight.Bold, color = Color(0xFFFF9600),
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                )
            }
            BoxWithConstraints(
                Modifier.fillMaxWidth().weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFFEAF4FF))
            ) {
                // Ground
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(14.dp)
                        .background(GameGreen)
                )
                Text(
                    "🌤️", fontSize = 30.sp,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                )
                if (paused) {
                    Column(
                        Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        FenkuImage(size = 96.dp, bounce = false)
                        Text("Paused — tap ▶ to keep catching!", fontWeight = FontWeight.Bold)
                    }
                } else {
                    val travel = maxHeight - 110.dp
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(16.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .offset(x = maxWidth * xFraction, y = travel * progress.coerceIn(0f, 1f))
                            .widthIn(max = 190.dp)
                    ) {
                        Column(
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (question.item.picture.isNotBlank()) {
                                Text(question.item.picture, fontSize = 30.sp)
                            }
                            Text(
                                question.item.maltese,
                                fontWeight = FontWeight.ExtraBold,
                                color = GameBlue,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                "[${question.item.pronunciation}]",
                                color = Color.Gray, fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
            Text(
                "Catch it — tap the meaning!",
                color = Color.Gray, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
            )
            question.options.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { option ->
                        val isDisabled = option in disabled
                        Surface(
                            color = if (isDisabled) Color(0xFFFFDFE0) else Color(0xFFF3F6FC),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                                .border(
                                    2.dp,
                                    if (isDisabled) GameRed else Color(0xFFD8DEE7),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable(enabled = !isDisabled && !paused) { pick(option) }
                        ) {
                            Text(
                                option,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = if (isDisabled) Color.Gray else GameNavy,
                                modifier = Modifier.padding(vertical = 15.dp, horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
