package com.maltimate.app

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

// ---------- Achievements ----------
// Badges for lessons, XP, streaks, chat, calls and mini-games.
// Unlocked badges + counters persist in SharedPreferences; existing
// progress unlocks retroactively on first launch of v2.2.0.

data class AchievementStats(
    val lessons: Int,
    val xp: Int,
    val streak: Int,
    val chatMessages: Int,
    val calls: Int,
    val gamesPlayed: Int,
    val lightningBest: Int,
    val memoryBestMoves: Int, // 0 = never won
    val fallingBest: Int,
    val perfectLessons: Int,
    val speakingDone: Int
)

data class Achievement(
    val id: String,
    val emoji: String,
    val title: String,
    val description: String,
    val target: Int,
    val progress: (AchievementStats) -> Int,
    val progressLabel: (AchievementStats) -> String
)

val achievements: List<Achievement> = listOf(
    Achievement("first_steps", "🌱", "First Steps", "Complete your first lesson", 1,
        { it.lessons }, { "${it.lessons.coerceAtMost(1)}/1 lesson" }),
    Achievement("bookworm", "📚", "Bookworm", "Complete 10 lessons", 10,
        { it.lessons }, { "${it.lessons.coerceAtMost(10)}/10 lessons" }),
    Achievement("path_master", "🏆", "Path Master", "Complete all 39 lessons", 39,
        { it.lessons }, { "${it.lessons.coerceAtMost(39)}/39 lessons" }),
    Achievement("xp_100", "⭐", "Rising Star", "Earn 100 XP", 100,
        { it.xp }, { "${it.xp.coerceAtMost(100)}/100 XP" }),
    Achievement("xp_500", "🌟", "Superstar", "Earn 500 XP", 500,
        { it.xp }, { "${it.xp.coerceAtMost(500)}/500 XP" }),
    Achievement("streak_3", "🔥", "On Fire", "Reach a 3-day streak", 3,
        { it.streak }, { "${it.streak.coerceAtMost(3)}/3 days" }),
    Achievement("streak_7", "🔥🔥", "Unstoppable", "Reach a 7-day streak", 7,
        { it.streak }, { "${it.streak.coerceAtMost(7)}/7 days" }),
    Achievement("first_call", "📞", "First Call", "Have your first voice call with Mina", 1,
        { it.calls }, { "${it.calls.coerceAtMost(1)}/1 call" }),
    Achievement("chatterbox", "💬", "Chatterbox", "Send 25 chat messages to Mina", 25,
        { it.chatMessages }, { "${it.chatMessages.coerceAtMost(25)}/25 messages" }),
    Achievement("game_on", "🎮", "Game On", "Play your first mini-game", 1,
        { it.gamesPlayed }, { "${it.gamesPlayed.coerceAtMost(1)}/1 game" }),
    Achievement("lightning_fast", "⚡", "Lightning Fast", "Score 100+ in Lightning Round", 100,
        { it.lightningBest }, { "Best ${it.lightningBest}/100" }),
    Achievement("memory_master", "🃏", "Memory Master", "Win Memory Pairs in 12 moves or fewer", 1,
        { if (it.memoryBestMoves in 1..12) 1 else 0 },
        { if (it.memoryBestMoves == 0) "Not won yet" else "Best ${it.memoryBestMoves} moves" }),
    Achievement("word_catcher", "🌧️", "Word Catcher", "Score 100+ in Falling Words", 100,
        { it.fallingBest }, { "Best ${it.fallingBest}/100" }),
    Achievement("perfect_lesson", "🎯", "Perfect Lesson", "Finish a lesson with no mistakes", 1,
        { it.perfectLessons }, { "${it.perfectLessons.coerceAtMost(1)}/1 perfect lesson" }),
    Achievement("brave_speaker", "🗣️", "Brave Speaker", "Complete 10 speaking exercises", 10,
        { it.speakingDone }, { "${it.speakingDone.coerceAtMost(10)}/10 speaking" })
)

fun bumpCounter(prefs: SharedPreferences, key: String): Int {
    val next = prefs.getInt(key, 0) + 1
    prefs.edit().putInt(key, next).apply()
    return next
}

fun loadAchievementStats(prefs: SharedPreferences, lessons: Int, xp: Int, streak: Int) =
    AchievementStats(
        lessons = lessons,
        xp = xp,
        streak = streak,
        chatMessages = prefs.getInt("ach_chat_messages", 0),
        calls = prefs.getInt("ach_calls", 0),
        gamesPlayed = prefs.getInt("ach_games_played", 0),
        lightningBest = prefs.getInt("best_lightning", 0),
        memoryBestMoves = prefs.getInt("best_memory_moves", 0),
        fallingBest = prefs.getInt("best_falling", 0),
        perfectLessons = prefs.getInt("ach_perfect_lessons", 0),
        speakingDone = prefs.getInt("ach_speaking_done", 0)
    )

/** Map of badge id -> unlock date (yyyy-MM-dd). */
fun unlockedAchievements(prefs: SharedPreferences): Map<String, String> =
    (prefs.getString("ach_unlocked", "") ?: "")
        .split(",").filter { it.contains(":") }
        .associate { it.substringBefore(":") to it.substringAfter(":") }

/**
 * Unlock any badges the stats now qualify for. Persists them with
 * today's date and returns only the newly unlocked ones.
 */
fun evaluateAchievements(prefs: SharedPreferences, stats: AchievementStats): List<Achievement> {
    val unlocked = unlockedAchievements(prefs).toMutableMap()
    val newly = achievements.filter {
        it.id !in unlocked && it.progress(stats) >= it.target
    }
    if (newly.isNotEmpty()) {
        val today = LocalDate.now().toString()
        newly.forEach { unlocked[it.id] = today }
        prefs.edit()
            .putString("ach_unlocked", unlocked.entries.joinToString(",") { "${it.key}:${it.value}" })
            .apply()
    }
    return newly
}

@Composable
fun AchievementsSection(stats: AchievementStats, unlocked: Map<String, String>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🏆 Achievements", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Text("${unlocked.size}/${achievements.size}", color = Color.Gray, fontWeight = FontWeight.Bold)
        }
        achievements.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { badge ->
                    val date = unlocked[badge.id]
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (date != null) Color(0xFFFFF3D6) else Color(0xFFECEFF3)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                Modifier.size(52.dp).background(
                                    if (date != null) Color(0xFFFFE3A3) else Color(0xFFD8DEE7),
                                    CircleShape
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (date != null) badge.emoji else "🔒",
                                    fontSize = 24.sp
                                )
                            }
                            Text(
                                badge.title,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                color = if (date != null) Color(0xFF101B2D) else Color.Gray
                            )
                            Text(
                                badge.description,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                color = Color.Gray
                            )
                            Text(
                                if (date != null) "Unlocked $date" else badge.progressLabel(stats),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (date != null) Color(0xFFB8860B) else Color.Gray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun AchievementUnlockDialog(badge: Achievement, remaining: Int, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Achievement unlocked! 🏆") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FenkuImage(size = 96.dp, celebrate = true)
                Text(badge.emoji, fontSize = 44.sp)
                Text(badge.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text(badge.description, color = Color.Gray, textAlign = TextAlign.Center)
                Text(
                    "Fenku says: \"Prosit!\" 🎉" +
                        if (remaining > 0) " (+$remaining more waiting)" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(if (remaining > 0) "Next badge" else "Prosit!") }
        }
    )
}

@Composable
fun RetroAchievementsDialog(badges: List<Achievement>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your achievements so far 🏆") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FenkuSpeech(
                    "Prosit! 🐾 Look how far you've come — these badges are already yours:",
                    Modifier.fillMaxWidth(), fenkuSize = 64.dp, celebrate = true
                )
                badges.forEach { badge ->
                    Text("${badge.emoji}  ${badge.title} — ${badge.description}")
                }
                Text(
                    "See them all on the Progress tab.",
                    style = MaterialTheme.typography.bodySmall, color = Color.Gray
                )
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Prosit!") } }
    )
}
