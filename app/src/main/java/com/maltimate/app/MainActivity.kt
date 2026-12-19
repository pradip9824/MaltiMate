package com.maltimate.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private val Navy = Color(0xFF101B2D)
private val Blue = Color(0xFF4778F5)
private val Pale = Color(0xFFF3F6FC)
private val lessons = listOf(
    Lesson("Greetings", "Bonġu", "Good morning", "Use Bonġu when greeting someone during the day."),
    Lesson("Polite words", "Grazzi", "Thank you", "A useful word in shops, at work and with friends."),
    Lesson("How are you?", "Kif int?", "How are you?", "A friendly everyday question. You can answer: Jien tajjeb, grazzi."),
    Lesson("Please", "Jekk jogħġbok", "Please", "Use this when making a polite request."),
    Lesson("I don't understand", "Ma nifhimx", "I don't understand", "Say this when someone speaks too quickly."),
    Lesson("Where?", "Fejn?", "Where?", "Use it to ask where a place or person is.")
)
data class Lesson(val title: String, val maltese: String, val english: String, val tip: String)
data class ChatLine(val text: String, val fromUser: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { MaltiMateApp() } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaltiMateApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("maltimate", 0) }
    var tab by remember { mutableStateOf(0) }
    var completed by remember { mutableIntStateOf(prefs.getInt("completed", 0)) }
    var streak by remember { mutableIntStateOf(prefs.getInt("streak", 1)) }
    var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "") ?: "") }
    var showSettings by remember { mutableStateOf(false) }
    val tts = remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        val engine = TextToSpeech(context) { status -> if (status == TextToSpeech.SUCCESS) tts.value?.language = Locale("mt", "MT") }
        tts.value = engine
        onDispose { engine.stop(); engine.shutdown() }
    }
    Scaffold(containerColor = Pale, topBar = {
        TopAppBar(title = { Column { Text("MaltiMate 🇲🇹", fontWeight = FontWeight.Bold, color = Color.White); Text("Your Maltese learning companion", color = Color(0xFFCAD6EA), style = MaterialTheme.typography.labelSmall) } }, actions = { IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, null, tint = Color.White) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Navy))
    }, bottomBar = {
        NavigationBar(containerColor = Color.White) {
            listOf("Home", "Lessons", "Mina AI", "Progress").forEachIndexed { i, label ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(listOf(Icons.Default.Home, Icons.Default.MenuBook, Icons.Default.Chat, Icons.Default.Insights)[i], null) }, label = { Text(label) })
            }
        }
    }) { pad ->
        when (tab) {
            0 -> HomeScreen(completed, streak, { tab = 1 }, { tab = 2 }, Modifier.padding(pad))
            1 -> LessonsScreen(completed, { lesson -> tts.value?.speak(lesson.maltese, TextToSpeech.QUEUE_FLUSH, null, "lesson") }, { completed++; prefs.edit().putInt("completed", completed).apply() }, Modifier.padding(pad))
            2 -> ChatScreen(endpoint, { tts.value?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "reply") }, Modifier.padding(pad))
            else -> ProgressScreen(completed, streak, Modifier.padding(pad))
        }
    }
    if (showSettings) AlertDialog(onDismissRequest = { showSettings = false }, title = { Text("AI connection") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Enter your MaltiMate AI server URL. The AI key stays on the server, not in this app.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Server URL") }, placeholder = { Text("https://your-server.example.com") }, singleLine = true)
        }
    }, confirmButton = { TextButton(onClick = { prefs.edit().putString("endpoint", endpoint.trim()).apply(); showSettings = false }) { Text("Save") } }, dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Cancel") } })
}

@Composable fun HomeScreen(done: Int, streak: Int, onLessons: () -> Unit, onChat: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("BONĠU!", color = Color(0xFFBFD0FF), fontWeight = FontWeight.Bold)
                Text("Your 10-minute Maltese practice starts here.", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Small daily steps. Real conversations.", color = Color(0xFFD8E1F2))
                Button(onClick = onLessons, colors = ButtonDefaults.buttonColors(containerColor = Blue)) { Text("Start today's lesson"); Icon(Icons.Default.ArrowForward, null) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Lessons done", done.toString(), Icons.Default.School, Modifier.weight(1f))
            StatCard("Day streak", streak.toString(), Icons.Default.LocalFireDepartment, Modifier.weight(1f))
        }
        Text("Continue learning", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(onClick = onChat, colors = CardDefaults.cardColors(containerColor = Color.White)) { Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(48.dp).background(Color(0xFFE9EEFF), CircleShape), contentAlignment = Alignment.Center) { Text("👩🏻‍🏫", style = MaterialTheme.typography.headlineSmall) }; Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("Talk with Mina", fontWeight = FontWeight.Bold); Text("Practise everyday Maltese with your AI tutor", style = MaterialTheme.typography.bodySmall, color = Color.Gray) }; Icon(Icons.Default.ChevronRight, null) } }
    }
}
@Composable fun StatCard(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) { Card(modifier, colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Icon(icon, null, tint = Blue); Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold); Text(label, color = Color.Gray, style = MaterialTheme.typography.bodySmall) } } }

@Composable fun LessonsScreen(done: Int, speak: (Lesson) -> Unit, complete: () -> Unit, modifier: Modifier = Modifier) {
    var selected by remember { mutableStateOf<Lesson?>(null) }
    Column(modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Daily lessons", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Short lessons for practical Maltese.", color = Color.Gray)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(lessons) { lesson -> Card(onClick = { selected = lesson }, colors = CardDefaults.cardColors(containerColor = Color.White)) { Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(lesson.title, fontWeight = FontWeight.Bold); Text(lesson.maltese, color = Blue, style = MaterialTheme.typography.titleMedium); Text(lesson.english, color = Color.Gray, style = MaterialTheme.typography.bodySmall) }; Icon(Icons.Default.ChevronRight, null) } } }
        }
    }
    selected?.let { l -> AlertDialog(onDismissRequest = { selected = null }, title = { Text(l.title) }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(l.maltese, color = Blue, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold); Text(l.english); Text(l.tip); OutlinedButton(onClick = { speak(l) }) { Icon(Icons.Default.VolumeUp, null); Text(" Hear Maltese") } } }, confirmButton = { TextButton(onClick = { complete(); selected = null }) { Text("Mark complete") } }) }
}

@Composable fun ChatScreen(endpoint: String, speak: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val messages = remember { mutableStateListOf(ChatLine("Bonġu! Jien Mina, it-tutora tiegħek tal-Malti. Kif nista' ngħinek illum?\n\nHello! I'm Mina, your Maltese tutor. How can I help you today?", false)) }
    val recognizerAvailable = remember { SpeechRecognizer.isRecognitionAvailable(context) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (!granted) error = "Microphone permission is needed for speaking practice." }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) input = spoken
    }
    Column(modifier.fillMaxSize().padding(14.dp)) {
        Text("Mina · AI Maltese tutor", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Try: ‘How do I order a coffee in Maltese?’", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(messages) { m -> Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) { Surface(color = if (m.fromUser) Blue else Color.White, shape = RoundedCornerShape(18.dp), modifier = Modifier.widthIn(max = 310.dp)) { Column(Modifier.padding(13.dp)) { Text(m.text, color = if (m.fromUser) Color.White else Navy); if (!m.fromUser) TextButton(onClick = { speak(m.text) }) { Icon(Icons.Default.VolumeUp, null); Text("Listen") } } } } }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), placeholder = { Text("Write or speak...") }, maxLines = 3)
            IconButton(onClick = { if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) } else if (recognizerAvailable) { val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); putExtra(RecognizerIntent.EXTRA_LANGUAGE, "mt-MT"); putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in Maltese or English") }; launcher.launch(i) } else error = "Speech recognition is not available on this device." }) { Icon(Icons.Default.Mic, null, tint = Blue) }
            IconButton(enabled = input.isNotBlank() && !busy, onClick = {
                val question = input.trim(); input = ""; messages.add(ChatLine(question, true)); error = ""
                if (endpoint.isBlank()) { messages.add(ChatLine("Connect your AI server in Settings to start real AI conversations. Voice input and playback are available now.", false)); return@IconButton }
                busy = true
                val history = JSONArray(); messages.takeLast(12).forEach { history.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", it.text)) }
                val payload = JSONObject().put("message", question).put("history", history).toString()
                kotlinx.coroutines.MainScope().launch {
                    try {
                        val reply = withContext(Dispatchers.IO) {
                            val request = Request.Builder().url(endpoint.trimEnd('/') + "/chat").post(payload.toRequestBody("application/json".toMediaType())).build()
                            OkHttpClient().newCall(request).execute().use { response -> if (!response.isSuccessful) throw java.io.IOException("Server error ${response.code}"); JSONObject(response.body?.string() ?: "{}").optString("reply", "Sorry, I couldn't understand that.") }
                        }
                        messages.add(ChatLine(reply, false))
                    } catch (e: Exception) { error = "Could not reach AI server. Check your connection and server URL." } finally { busy = false }
                }
            }) { Icon(Icons.Default.Send, null, tint = Blue) }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable fun ProgressScreen(done: Int, streak: Int, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Your progress", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { Text("Learning journey", fontWeight = FontWeight.Bold); Text("$done lessons completed", style = MaterialTheme.typography.headlineMedium, color = Blue, fontWeight = FontWeight.Bold); LinearProgressIndicator(progress = { (done.coerceAtMost(6) / 6f) }, modifier = Modifier.fillMaxWidth()); Text("${done.coerceAtMost(6)} of 6 starter lessons completed", color = Color.Gray) } }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { StatCard("Lessons", done.toString(), Icons.Default.MenuBook, Modifier.weight(1f)); StatCard("Current streak", "$streak days", Icons.Default.LocalFireDepartment, Modifier.weight(1f)) }
        Text("Keep practising a little every day. Your progress is saved on this device.", color = Color.Gray)
    }
}
