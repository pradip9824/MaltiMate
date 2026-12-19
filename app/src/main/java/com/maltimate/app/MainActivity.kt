package com.maltimate.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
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
import java.util.concurrent.TimeUnit

private val Navy = Color(0xFF101B2D)
private val Blue = Color(0xFF4778F5)
private val Pale = Color(0xFFF3F6FC)

private val lessons = listOf(
    Lesson("Greetings", "Bonġu", "Good morning", "Use Bonġu when greeting someone during the day. In the evening say Bonswa (good evening)."),
    Lesson("Polite words", "Grazzi", "Thank you", "A useful word in shops, at work and with friends. Grazzi ħafna means thank you very much."),
    Lesson("How are you?", "Kif int?", "How are you?", "A friendly everyday question. You can answer: Jien tajjeb, grazzi (I'm fine, thanks)."),
    Lesson("Please", "Jekk jogħġbok", "Please", "Use this when making a polite request."),
    Lesson("I don't understand", "Ma nifhimx", "I don't understand", "Say this when someone speaks too quickly. Add: Tista' titkellem bil-mod? (Can you speak slowly?)"),
    Lesson("Where?", "Fejn?", "Where?", "Use it to ask where a place or person is: Fejn hu l-waqfa tal-karozza? (Where is the bus stop?)"),
    Lesson("Ordering coffee", "Nixtieq kafè, jekk jogħġbok", "I'd like a coffee, please", "Nixtieq means 'I would like'. Swap kafè for tè (tea) or ilma (water)."),
    Lesson("The bill", "Il-kont, jekk jogħġbok", "The bill, please", "Say this in a café or restaurant when you are ready to pay."),
    Lesson("Bus ticket", "Biljett wieħed, jekk jogħġbok", "One ticket, please", "Wieħed is 'one'. For Valletta add: għall-Belt Valletta."),
    Lesson("Does this bus go to…?", "Din il-karozza tmur il-Belt?", "Does this bus go to Valletta?", "Il-Belt is what locals call Valletta. Change the place name as needed."),
    Lesson("At work: I need help", "Għandi bżonn l-għajnuna", "I need help", "Useful at work. Għandi bżonn means 'I need'."),
    Lesson("At work: finished", "Lest", "Done / ready", "Say Lest! when a job is finished. Mhux lest għadu means 'not ready yet'."),
    Lesson("Shopping: how much?", "Kemm jiswa?", "How much does it cost?", "Ask this in any shop or market. The answer will be a number in euros."),
    Lesson("Shopping: too expensive", "Għali wisq", "Too expensive", "Say it with a smile. Irħas? means 'Cheaper?'"),
    Lesson("Health: I feel sick", "Mhux qed inħossni tajjeb", "I'm not feeling well", "Useful at the doctor or pharmacy. Għandi uġigħ means 'I have pain'."),
    Lesson("Health: pharmacy", "Fejn hi l-ispiżerija?", "Where is the pharmacy?", "Spiżerija is pharmacy. Tabib is doctor."),
    Lesson("Numbers 1–5", "Wieħed, tnejn, tlieta, erbgħa, ħamsa", "One, two, three, four, five", "Count slowly: wee-hed, tneyn, tree-ta, er-ba, ham-sa."),
    Lesson("Numbers 6–10", "Sittta, sebgħa, tmienja, disgħa, għaxra", "Six, seven, eight, nine, ten", "Sittta is also written sitta. Għaxra (ten) sounds like ash-ra."),
    Lesson("Time: what time?", "X'ħin hu?", "What time is it?", "Answer example: Is-sagħtejn (two o'clock). Illum is today, għada is tomorrow."),
    Lesson("Goodbye", "Saħħa!", "Goodbye!", "Saħħa literally means health. Ċaw (bye) is also very common and friendly.")
)

data class Lesson(val title: String, val maltese: String, val english: String, val tip: String)
data class ChatLine(val text: String, val fromUser: Boolean, val speak: String? = null)

/** Remove markdown markers so a voice never reads symbols aloud. */
private fun stripMarkdown(text: String): String =
    text.replace(Regex("""\*\*([^*]+)\*\*"""), "$1")
        .replace(Regex("""\*([^*]+)\*"""), "$1")
        .replace(Regex("""[*_`#]"""), "")
        .trim()

/** The Maltese line Mina should say aloud for a chat bubble. */
private fun speakTextFor(line: ChatLine): String {
    line.speak?.takeIf { it.isNotBlank() }?.let { return stripMarkdown(it) }
    // Offline/opening lines: speak the Maltese teaching line, not the
    // pronunciation guide, English meaning or correction explanation.
    val lines = stripMarkdown(line.text).lines().map { it.trim() }.filter { it.isNotEmpty() }
    val spoken = lines.firstOrNull {
        !it.startsWith("Correction:", ignoreCase = true) &&
            !it.startsWith("Pronunciation:", ignoreCase = true) &&
            !it.startsWith("Meaning:", ignoreCase = true)
    }
    return spoken ?: stripMarkdown(line.text)
}

/** Render **bold** (and *italic*) instead of showing the markers. */
private fun renderMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    val pattern = Regex("""\*\*([^*]+)\*\*|\*([^*]+)\*""")
    var last = 0
    for (match in pattern.findAll(text)) {
        if (match.range.first > last) append(text.substring(last, match.range.first))
        val bold = match.groupValues[1]
        if (bold.isNotEmpty()) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold) }
        } else {
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(match.groupValues[2]) }
        }
        last = match.range.last + 1
    }
    if (last < text.length) append(text.substring(last))
}

private val scenarios = listOf("Free chat", "Café", "Bus & transport", "Work", "Shopping", "Doctor", "Small talk")

private fun scenarioOpening(mode: String): String = when (mode) {
    "Café" -> "Bonġu! Merħba fil-kafetterija. ☕\n\nWelcome to the café — I'm Mina, your waitress today. X'tixtieq tixrob? What would you like to drink?\nTry: \"Nixtieq kafè, jekk jogħġbok\" (I'd like a coffee, please)."
    "Bus & transport" -> "Bonġu! Jien is-sewwieq tal-karozza tal-linja. 🚌\n\nI'm the bus driver. Fejn trid tmur? Where do you want to go?\nTry: \"Biljett wieħed għall-Belt, jekk jogħġbok\" (One ticket to Valletta, please)."
    "Work" -> "Bonġu! Jien il-kollega tiegħek illum. 🧹\n\nI'm your work colleague today. Let's practise work Maltese. Lest biex nibdew? Ready to start?\nTry: \"Iva, lest\" (Yes, ready) or \"Għandi bżonn l-għajnuna\" (I need help)."
    "Shopping" -> "Bonġu! Merħba fil-ħanut. 🛍️\n\nWelcome to the shop — I'm Mina, the shopkeeper. Kif nista' ngħinek? How can I help you?\nTry asking: \"Kemm jiswa?\" (How much does it cost?)"
    "Doctor" -> "Bonġu, jien it-tabiba Mina. 🩺\n\nI'm Dr Mina. Kif qed tħossok illum? How are you feeling today?\nTry: \"Mhux qed inħossni tajjeb\" (I'm not feeling well)."
    "Small talk" -> "Bonġu! Kif int illum? 😊\n\nLet's just chat like neighbours. Kif int? How are you?\nTry: \"Jien tajjeb, grazzi. U int?\" (I'm fine, thanks. And you?)"
    else -> "Bonġu! Jien Mina, it-tutora tiegħek tal-Malti. Kif nista' ngħinek illum?\n\nHello! I'm Mina, your Maltese tutor. How can I help you today?\nPick a scenario above, tap a starter, or just write or speak."
}

private val dictionary = mapOf(
    "hello" to "Bonġu (bon-joo) — hello / good morning",
    "good morning" to "Bonġu (bon-joo) — good morning",
    "good evening" to "Bonswa (bon-swa) — good evening",
    "thank you" to "Grazzi (grat-see) — thank you; Grazzi ħafna = thank you very much",
    "please" to "Jekk jogħġbok (yekk yo-jbok) — please",
    "yes" to "Iva (ee-va) — yes",
    "no" to "Le (leh) — no",
    "water" to "Ilma (il-ma) — water",
    "coffee" to "Kafè (ka-feh) — coffee",
    "tea" to "Tè (teh) — tea",
    "bread" to "Ħobż (hobs) — bread",
    "bus" to "Karozza tal-linja (ka-rotz-za tal-lin-ya) — bus",
    "ticket" to "Biljett (bil-yett) — ticket",
    "money" to "Flus (flooss) — money",
    "work" to "Xogħol (sho-ghol) — work",
    "help" to "Għajnuna (ayn-oo-na) — help; Għandi bżonn l-għajnuna = I need help",
    "doctor" to "Tabib (ta-beeb) — doctor",
    "pharmacy" to "Spiżerija (spee-ze-ree-ya) — pharmacy",
    "today" to "Illum (il-loom) — today",
    "tomorrow" to "Għada (aa-da) — tomorrow",
    "friend" to "Ħabib (ha-beeb) — friend (male); ħabiba (female)",
    "house" to "Dar (daar) — house / home",
    "food" to "Ikel (ee-kel) — food",
    "goodbye" to "Saħħa (sah-ha) — goodbye; Ċaw = bye (informal)",
    "sorry" to "Skużani (skoo-za-nee) — sorry / excuse me",
    "name" to "Isem (ee-sem) — name; Jien jisimni… = My name is…"
)

private fun correctionFor(lower: String): String {
    val fixes = listOf(
        "bongu" to "Bonġu", "bonġu" to null, "grazzi hafna" to "Grazzi ħafna",
        "jekk joghgbok" to "Jekk jogħġbok", "kif int" to null, "sahha" to "Saħħa",
        "caw" to "Ċaw", "ma nifhimx" to null, "kemm jiswa" to null
    )
    for ((wrong, right) in fixes) {
        if (right != null && lower.contains(wrong)) {
            return "Correction: we write \"$right\" — Maltese uses special letters like ġ, ħ and ċ. Tajjeb ħafna for trying!\n\n"
        }
    }
    return ""
}

/** Built-in offline tutor used when no AI server is connected. */
private fun offlineReply(message: String, mode: String, level: String): String {
    val lower = message.lowercase().trim()
    val beginner = level == "Beginner"
    val prefix = correctionFor(lower)
    fun teach(maltese: String, pron: String, english: String, question: String): String =
        prefix + "$maltese\nPronunciation: $pron\nMeaning: $english" +
            (if (beginner) "\n\n$question" else "\n\nIssa int: $question")

    // "How do you say X (in Maltese)?"
    val sayMatch = Regex("""(?:how do you say|how to say|what is|what's)\s+["']?(.+?)["']?(?:\s+in maltese)?\??$""").find(lower)
    if (sayMatch != null) {
        val word = sayMatch.groupValues[1].trim().removeSuffix(" in maltese").trim()
        val hit = dictionary[word] ?: dictionary.entries.firstOrNull { word.contains(it.key) }?.value
        if (hit != null) return prefix + "In Maltese: $hit.\n\nTry using it in a sentence — I'll check it for you. X'tixtieq tgħid? What would you like to say?"
        return prefix + "Good question! I don't have \"$word\" in my offline word list yet, but here is a phrase you can always use:\n\n" +
            teach("Kif tgħidha bil-Malti?", "keef tey-da bil-mal-tee", "How do you say it in Maltese?", "Ask me about coffee, bus, work, money or help.")
    }

    return prefix + when {
        lower.contains("bonġu") || lower.contains("bongu") || lower == "hello" || lower.startsWith("hi") || lower.contains("good morning") ->
            teach("Bonġu! Kif int?", "bon-joo! keef int", "Hello! How are you?", "Answer me: \"Jien tajjeb, grazzi\" — or tell me how you really feel.")
        lower.contains("kif int") || lower.contains("how are you") ->
            teach("Jien tajba, grazzi! U int, kif int?", "yeen tay-ba, grat-see! oo int, keef int", "I'm fine (female speaker), thanks! And you, how are you?", "Try answering in Maltese.")
        lower.contains("tajjeb") || lower.contains("tajba") || lower.contains("i'm fine") || lower.contains("im fine") || lower.contains("i am fine") ->
            teach("Tajjeb ħafna! X'għamilt illum?", "tay-yeb haf-na! sh'a-milt il-loom", "Very good! What did you do today?", "You can start with \"Illum…\" (Today…).")
        lower.contains("grazzi") || lower.contains("thank") ->
            teach("M'hemmx għalfejn!", "memsh al-feyn", "You're welcome!", "What shall we practise next — café, bus or work?")
        lower.contains("coffee") || lower.contains("kafè") || lower.contains("kafe") || (mode == "Café" && (lower.contains("nixtieq") || lower.contains("order"))) ->
            teach("Nixtieq kafè, jekk jogħġbok.", "nish-tee-eh ka-feh, yekk yo-jbok", "I'd like a coffee, please.", "In the café I ask: Bil-ħalib jew mingħajr? With milk or without?")
        lower.contains("bil-ħalib") || lower.contains("with milk") || lower.contains("mingħajr") || lower.contains("without") ->
            teach("Tajjeb. Xi ħaġa oħra?", "tay-yeb. shee ha-ja oh-ra", "Good. Anything else?", "You can say \"Le, grazzi\" (No, thanks) or ask for the bill: \"Il-kont, jekk jogħġbok\".")
        lower.contains("kont") || lower.contains("bill") || lower.contains("pay") ->
            teach("Il-kont huwa ħames ewro.", "il-kont oo-wa ha-mes ew-ro", "The bill is five euros.", "Ħamsa is five. Can you count to five in Maltese?")
        lower.contains("bus") || lower.contains("karozza") || lower.contains("biljett") || lower.contains("ticket") ->
            teach("Biljett wieħed għall-Belt, jekk jogħġbok.", "bil-yett wee-hed all-belt, yekk yo-jbok", "One ticket to Valletta, please.", "Fejn trid tmur int? Where do you want to go?")
        lower.contains("fejn") || lower.contains("where") ->
            teach("Fejn hu l-waqfa tal-karozza?", "feyn oo l-waq-fa tal-ka-rotz-za", "Where is the bus stop?", "Try asking me where the pharmacy is: \"Fejn hi l-ispiżerija?\"")
        lower.contains("number") || lower.contains("count") || lower.contains("wieħed") ->
            teach("Wieħed, tnejn, tlieta, erbgħa, ħamsa, sittta, sebgħa, tmienja, disgħa, għaxra.", "wee-hed, tneyn, tree-ta, er-ba, ham-sa, sit-ta, seb-a, tmee-nya, dis-a, ash-ra", "One to ten in Maltese.", "Which number is your bus? Say it in Maltese.")
        lower.contains("my name") || lower.contains("jisimni") || lower.contains("introduce") ->
            teach("Jien jisimni Pradip. Jien mill-Nepal u ngħix Malta.", "yeen yi-sim-nee Pradip. yeen mill-Nepal oo neesh Malta", "My name is Pradip. I'm from Nepal and I live in Malta.", "Try saying it about yourself — change the name and country if needed.")
        lower.contains("work") || lower.contains("xogħol") || lower.contains("clean") || mode == "Work" && lower.contains("lest") ->
            teach("Għandi bżonn l-għajnuna. / Lest!", "an-dee bzonn l-ayn-oo-na / lest", "I need help. / Done!", "At work, which do you say more: \"Lest\" or \"Mhux lest għadu\" (not ready yet)?")
        lower.contains("kemm jiswa") || lower.contains("how much") || lower.contains("price") || lower.contains("shopping") || lower.contains("shop") ->
            teach("Kemm jiswa dan?", "kemm yis-wa daan", "How much does this cost?", "If it's too much, say \"Għali wisq!\" (Too expensive!). Want to practise numbers for prices?")
        lower.contains("għali") || lower.contains("expensive") ->
            teach("Għali wisq! Irħas, jekk jogħġbok.", "aa-lee wisq! ir-has, yekk yo-jbok", "Too expensive! Cheaper, please.", "Good bargaining. What are you buying today?")
        lower.contains("sick") || lower.contains("doctor") || lower.contains("tabib") || lower.contains("uġigħ") || lower.contains("pain") || lower.contains("mhux qed") ->
            teach("Mhux qed inħossni tajjeb. Għandi uġigħ.", "moosh ed in-hoss-nee tay-yeb. an-dee oo-jeeh", "I'm not feeling well. I have pain.", "Fejn għandek l-uġigħ? Where is the pain — head (ras) or stomach (żaqq)?")
        lower.contains("goodbye") || lower.contains("saħħa") || lower.contains("ċaw") || lower == "bye" ->
            teach("Saħħa! Narawk għada.", "sah-ha! na-rawk aa-da", "Goodbye! See you tomorrow.", "Għada is tomorrow. Will you practise with me tomorrow?")
        lower.contains("greetings") || lower.contains("teach me") || lower.contains("lesson") ->
            teach("Bonġu (hello), Grazzi (thank you), Jekk jogħġbok (please), Saħħa (goodbye).", "bon-joo, grat-see, yekk yo-jbok, sah-ha", "Four words for every day in Malta.", "Which one will you use first today?")
        lower.contains("ma nifhimx") || lower.contains("don't understand") || lower.contains("dont understand") || lower.contains("slowly") ->
            teach("Ma nifhimx. Tista' titkellem bil-mod, jekk jogħġbok?", "ma ni-fimsh. tis-ta tit-kel-lem bil-mod, yekk yo-jbok", "I don't understand. Can you speak slowly, please?", "Tajjeb — that's a brave and useful sentence. Try it once out loud with the mic.")
        else -> {
            val scenarioHint = when (mode) {
                "Café" -> "We're in the café — try ordering: \"Nixtieq kafè, jekk jogħġbok\"."
                "Bus & transport" -> "We're on the bus — try: \"Biljett wieħed, jekk jogħġbok\"."
                "Work" -> "We're at work — try: \"Għandi bżonn l-għajnuna\" or \"Lest!\"."
                "Shopping" -> "We're shopping — try asking: \"Kemm jiswa?\""
                "Doctor" -> "We're at the doctor — try: \"Mhux qed inħossni tajjeb\"."
                "Small talk" -> "Let's chat — try: \"Kif int?\" or tell me about your day."
                else -> "Try a starter chip, or ask \"How do you say water in Maltese?\""
            }
            teach("Nifhem! Ejja nitgħallmu frażi ġdida: \"Illum huwa jum sabiħ.\"", "ni-fem! ey-ya nit-al-moo fra-zee jdee-da: il-loom oo-wa yoom sa-beeh", "I understand! Let's learn a new phrase: \"Today is a beautiful day.\"", scenarioHint)
        }
    }
}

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
    var voice by remember { mutableStateOf(prefs.getString("voice", "grace") ?: "grace") }
    var showSettings by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val tts = remember { mutableStateOf<TextToSpeech?>(null) }
    val player = remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) {
        val engine = TextToSpeech(context) { status -> if (status == TextToSpeech.SUCCESS) tts.value?.language = Locale("mt", "MT") }
        tts.value = engine
        onDispose {
            engine.stop(); engine.shutdown()
            player.value?.release(); player.value = null
        }
    }
    // Natural Maltese voice from the server when available; the phone's
    // own voice is the offline/failure fallback. Only the Maltese line
    // is spoken, never markdown, English or pronunciation guides.
    fun speakNatural(rawText: String) {
        val text = stripMarkdown(rawText)
        if (text.isBlank()) return
        fun deviceVoice() {
            player.value?.release(); player.value = null
            tts.value?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "mina")
        }
        if (endpoint.isBlank()) { deviceVoice(); return }
        val url = endpoint.trimEnd('/') + "/tts"
        val chosenVoice = voice
        scope.launch {
            try {
                val audio = withContext(Dispatchers.IO) {
                    val client = OkHttpClient.Builder()
                        .connectTimeout(30, TimeUnit.SECONDS)
                        .readTimeout(120, TimeUnit.SECONDS)
                        .writeTimeout(30, TimeUnit.SECONDS)
                        .build()
                    val payload = JSONObject().put("text", text).put("voice", chosenVoice).toString()
                    val request = Request.Builder().url(url)
                        .post(payload.toRequestBody("application/json".toMediaType())).build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) throw java.io.IOException("TTS error ${response.code}")
                        response.body?.bytes() ?: throw java.io.IOException("Empty TTS audio")
                    }
                }
                if (audio.isEmpty()) throw java.io.IOException("Empty TTS audio")
                val file = java.io.File(context.cacheDir, "mina-voice.mp3")
                withContext(Dispatchers.IO) { file.writeBytes(audio) }
                tts.value?.stop()
                player.value?.release()
                val mediaPlayer = MediaPlayer()
                player.value = mediaPlayer
                mediaPlayer.setDataSource(file.absolutePath)
                mediaPlayer.setOnCompletionListener { it.release(); if (player.value === it) player.value = null }
                mediaPlayer.setOnErrorListener { mp, _, _ -> mp.release(); if (player.value === mp) player.value = null; deviceVoice(); true }
                mediaPlayer.prepare()
                mediaPlayer.start()
            } catch (e: Exception) {
                deviceVoice()
            }
        }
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
            1 -> LessonsScreen(completed, { lesson -> speakNatural(lesson.maltese) }, { completed++; prefs.edit().putInt("completed", completed).apply() }, Modifier.padding(pad))
            2 -> ChatScreen(endpoint, { speakNatural(it) }, Modifier.padding(pad))
            else -> ProgressScreen(completed, streak, Modifier.padding(pad))
        }
    }
    if (showSettings) AlertDialog(onDismissRequest = { showSettings = false }, title = { Text("AI connection") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mina already works offline with her built-in tutor. To enable full AI chat and her natural Maltese voice, deploy the MaltiMate backend and enter its server URL here. The AI key stays on the server, not in this app. Leave blank to stay offline.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Server URL") }, placeholder = { Text("https://your-server.example.com") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Mina's voice", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Mina (Grace)", selected = voice == "grace") { voice = "grace" }
                Chip("Joseph", selected = voice == "joseph") { voice = "joseph" }
            }
            Text("Natural voice needs the server online. Offline, Mina uses your phone's voice.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
    }, confirmButton = { TextButton(onClick = { prefs.edit().putString("endpoint", endpoint.trim()).putString("voice", voice).apply(); showSettings = false }) { Text("Save") } }, dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Cancel") } })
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
        Card(onClick = onChat, colors = CardDefaults.cardColors(containerColor = Color.White)) { Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(48.dp).background(Color(0xFFE9EEFF), CircleShape), contentAlignment = Alignment.Center) { Text("👩🏻‍🏫", style = MaterialTheme.typography.headlineSmall) }; Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("Talk with Mina", fontWeight = FontWeight.Bold); Text("Roleplays, voice chat and corrections with your tutor", style = MaterialTheme.typography.bodySmall, color = Color.Gray) }; Icon(Icons.Default.ChevronRight, null) } }
    }
}
@Composable fun StatCard(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) { Card(modifier, colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Icon(icon, null, tint = Blue); Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold); Text(label, color = Color.Gray, style = MaterialTheme.typography.bodySmall) } } }

@Composable fun LessonsScreen(done: Int, speak: (Lesson) -> Unit, complete: () -> Unit, modifier: Modifier = Modifier) {
    var selected by remember { mutableStateOf<Lesson?>(null) }
    Column(modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Daily lessons", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("${lessons.size} short lessons for practical Maltese.", color = Color.Gray)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(lessons) { lesson -> Card(onClick = { selected = lesson }, colors = CardDefaults.cardColors(containerColor = Color.White)) { Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(lesson.title, fontWeight = FontWeight.Bold); Text(lesson.maltese, color = Blue, style = MaterialTheme.typography.titleMedium); Text(lesson.english, color = Color.Gray, style = MaterialTheme.typography.bodySmall) }; Icon(Icons.Default.ChevronRight, null) } } }
        }
    }
    selected?.let { l -> AlertDialog(onDismissRequest = { selected = null }, title = { Text(l.title) }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(l.maltese, color = Blue, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold); Text(l.english); Text(l.tip); OutlinedButton(onClick = { speak(l) }) { Icon(Icons.Default.VolumeUp, null); Text(" Hear Maltese") } } }, confirmButton = { TextButton(onClick = { complete(); selected = null }) { Text("Mark complete") } }) }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) Blue else Color.White,
        shape = RoundedCornerShape(50),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(label, color = if (selected) Color.White else Navy, style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
    }
}

@Composable fun ChatScreen(endpoint: String, speak: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("maltimate", 0) }
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(prefs.getString("chat_mode", "Free chat") ?: "Free chat") }
    var level by remember { mutableStateOf(prefs.getString("chat_level", "Beginner") ?: "Beginner") }
    var autoSpeak by remember { mutableStateOf(prefs.getBoolean("auto_speak", false)) }
    val messages = remember {
        val restored = mutableStateListOf<ChatLine>()
        try {
            val arr = JSONArray(prefs.getString("chat_history", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                restored.add(ChatLine(o.optString("text"), o.optBoolean("fromUser"), o.optString("speak").takeIf { it.isNotBlank() }))
            }
        } catch (e: Exception) { /* start fresh */ }
        if (restored.isEmpty()) restored.add(ChatLine(scenarioOpening("Free chat"), false))
        restored
    }
    val listState = rememberLazyListState()
    // Wake the (free, sleepy) AI server as soon as the chat opens,
    // so it is ready by the time the learner sends a message.
    LaunchedEffect(endpoint) {
        if (endpoint.isNotBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    val client = OkHttpClient.Builder().connectTimeout(30, TimeUnit.SECONDS).readTimeout(90, TimeUnit.SECONDS).build()
                    client.newCall(Request.Builder().url(endpoint.trimEnd('/') + "/health").build()).execute().close()
                } catch (e: Exception) { /* offline fallback will handle it */ }
            }
        }
    }

    fun saveHistory() {
        val arr = JSONArray()
        messages.takeLast(50).forEach { arr.put(JSONObject().put("text", it.text).put("fromUser", it.fromUser).put("speak", it.speak ?: "")) }
        prefs.edit().putString("chat_history", arr.toString()).apply()
    }
    fun addLine(line: ChatLine, speakIt: Boolean = false) {
        messages.add(line)
        while (messages.size > 50) messages.removeAt(0)
        saveHistory()
        scope.launch { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1) }
        if (speakIt && autoSpeak) speak(speakTextFor(line))
    }
    fun send(raw: String) {
        val question = raw.trim()
        if (question.isBlank() || busy) return
        input = ""; error = ""
        addLine(ChatLine(question, true))
        if (endpoint.isBlank()) {
            addLine(ChatLine(offlineReply(question, mode, level), false), speakIt = true)
            return
        }
        busy = true
        val history = JSONArray()
        messages.takeLast(12).forEach { history.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", it.text)) }
        val payload = JSONObject().put("message", question).put("history", history).put("mode", mode).put("level", level).toString()
        scope.launch {
            try {
                val (reply, speakLine) = withContext(Dispatchers.IO) {
                    // Free hosting sleeps when idle and can take ~50s to wake,
                    // so allow generous timeouts and retry once.
                    val client = OkHttpClient.Builder()
                        .connectTimeout(30, TimeUnit.SECONDS)
                        .readTimeout(120, TimeUnit.SECONDS)
                        .writeTimeout(30, TimeUnit.SECONDS)
                        .build()
                    var lastError: Exception? = null
                    var result: Pair<String, String?>? = null
                    for (attempt in 1..2) {
                        try {
                            val request = Request.Builder().url(endpoint.trimEnd('/') + "/chat").post(payload.toRequestBody("application/json".toMediaType())).build()
                            result = client.newCall(request).execute().use { response ->
                                if (!response.isSuccessful) throw java.io.IOException("Server error ${response.code}")
                                val json = JSONObject(response.body?.string() ?: "{}")
                                json.optString("reply", "Sorry, I couldn't understand that.") to
                                    json.optString("speak").takeIf { it.isNotBlank() }
                            }
                            break
                        } catch (e: Exception) {
                            lastError = e
                            if (attempt == 1) Thread.sleep(3000)
                        }
                    }
                    result ?: throw (lastError ?: java.io.IOException("No reply from server"))
                }
                addLine(ChatLine(reply, false, speakLine), speakIt = true)
            } catch (e: Exception) {
                error = "Could not reach AI server — answering offline instead."
                addLine(ChatLine(offlineReply(question, mode, level), false), speakIt = true)
            } finally { busy = false }
        }
    }

    val recognizerAvailable = remember { SpeechRecognizer.isRecognitionAvailable(context) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (!granted) error = "Microphone permission is needed for speaking practice." }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            if (autoSpeak) send(spoken) else input = spoken
        }
    }
    Column(modifier.fillMaxSize().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Mina · AI Maltese tutor", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(if (endpoint.isBlank()) "Offline tutor — connect a server in Settings for full AI chat" else "Connected to your AI server", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = {
                messages.clear()
                addLine(ChatLine(scenarioOpening(mode), false))
            }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Clear chat", tint = Blue) }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(scenarios) { s ->
                Chip(s, selected = mode == s) {
                    if (mode != s) {
                        mode = s
                        prefs.edit().putString("chat_mode", s).apply()
                        addLine(ChatLine(scenarioOpening(s), false), speakIt = true)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Beginner", "Intermediate").forEach { l ->
                Chip(l, selected = level == l) {
                    level = l
                    prefs.edit().putString("chat_level", l).apply()
                }
            }
            Spacer(Modifier.weight(1f))
            Text("Auto-speak", style = MaterialTheme.typography.labelLarge)
            Switch(checked = autoSpeak, onCheckedChange = {
                autoSpeak = it
                prefs.edit().putBoolean("auto_speak", it).apply()
            })
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("How do I order a coffee?", "Teach me greetings", "Kif int?", "I need help at work", "How do you say water in Maltese?", "Count to ten")) { starter ->
                Chip(starter, selected = false) { send(starter) }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.weight(1f), state = listState, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(messages) { m -> Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) { Surface(color = if (m.fromUser) Blue else Color.White, shape = RoundedCornerShape(18.dp), modifier = Modifier.widthIn(max = 310.dp)) { Column(Modifier.padding(13.dp)) { Text(renderMarkdown(m.text), color = if (m.fromUser) Color.White else Navy); if (!m.fromUser) TextButton(onClick = { speak(speakTextFor(m)) }) { Icon(Icons.Default.VolumeUp, null); Text("Listen") } } } } }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), placeholder = { Text("Write or speak...") }, maxLines = 3)
            IconButton(onClick = { if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) } else if (recognizerAvailable) { val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); putExtra(RecognizerIntent.EXTRA_LANGUAGE, "mt-MT"); putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in Maltese or English") }; launcher.launch(i) } else error = "Speech recognition is not available on this device." }) { Icon(Icons.Default.Mic, null, tint = Blue) }
            IconButton(enabled = input.isNotBlank() && !busy, onClick = { send(input) }) { Icon(Icons.Default.Send, null, tint = Blue) }
        }
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Mina is thinking… the first reply after a break can take up to a minute while her server wakes up.", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable fun ProgressScreen(done: Int, streak: Int, modifier: Modifier = Modifier) {
    val total = lessons.size
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Your progress", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { Text("Learning journey", fontWeight = FontWeight.Bold); Text("$done lessons completed", style = MaterialTheme.typography.headlineMedium, color = Blue, fontWeight = FontWeight.Bold); LinearProgressIndicator(progress = { (done.coerceAtMost(total).toFloat() / total) }, modifier = Modifier.fillMaxWidth()); Text("${done.coerceAtMost(total)} of $total lessons completed", color = Color.Gray) } }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { StatCard("Lessons", done.toString(), Icons.Default.MenuBook, Modifier.weight(1f)); StatCard("Current streak", "$streak days", Icons.Default.LocalFireDepartment, Modifier.weight(1f)) }
        Text("Keep practising a little every day. Your progress is saved on this device.", color = Color.Gray)
    }
}
