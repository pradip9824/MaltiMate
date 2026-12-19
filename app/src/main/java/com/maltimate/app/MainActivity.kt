package com.maltimate.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

private val Navy = Color(0xFF101B2D)
private val Blue = Color(0xFF4778F5)
private val Pale = Color(0xFFF3F6FC)

// Mina's AI server is built in so friends can just install and use
// the app — no settings to type. A custom server URL in Settings
// overrides this; clearing it returns to the built-in server.
private const val BUILT_IN_ENDPOINT = "https://maltimate-ai.onrender.com"
private const val SHARE_LINK = "https://github.com/pradip9824/MaltiMate/releases/latest"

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
data class SpeakSegment(val lang: String, val text: String)
data class ChatLine(
    val text: String,
    val fromUser: Boolean,
    val speak: String? = null,
    val speakSegments: List<SpeakSegment> = emptyList()
)

/**
 * Records the learner's voice to a temp .m4a (AAC, 16 kHz mono) for
 * server transcription. The phone's built-in recognizer hears Maltese
 * as English gibberish on some devices, so Mina's server (Gemini)
 * does the listening instead.
 */
class VoiceRecorder(private val context: android.content.Context) {
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    val isRecording: Boolean get() = recorder != null

    fun start() {
        cancel()
        val out = File(context.cacheDir, "mina-rec-${System.currentTimeMillis()}.m4a")
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION") MediaRecorder()
        }
        try {
            rec.setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioSamplingRate(16000)
            rec.setAudioChannels(1)
            rec.setAudioEncodingBitRate(64000)
            rec.setOutputFile(out.absolutePath)
            rec.prepare()
            rec.start()
        } catch (e: Exception) {
            try { rec.release() } catch (_: Exception) { /* ignore */ }
            out.delete()
            throw e
        }
        recorder = rec
        file = out
    }

    /** Peak amplitude since last call, 0..32767. Used for silence detection. */
    fun maxAmplitude(): Int = try { recorder?.maxAmplitude ?: 0 } catch (e: Exception) { 0 }

    /** Stop and return the audio file, or null if nothing usable was recorded. */
    fun stop(): File? {
        val rec = recorder ?: return null
        recorder = null
        val out = file
        file = null
        try {
            rec.stop()
        } catch (e: Exception) {
            // Stopped too quickly: no valid audio was captured.
            try { rec.release() } catch (_: Exception) { /* ignore */ }
            out?.delete()
            return null
        }
        try { rec.release() } catch (_: Exception) { /* ignore */ }
        return if (out != null && out.exists() && out.length() > 1000) out else { out?.delete(); null }
    }

    fun cancel() {
        val rec = recorder
        recorder = null
        if (rec != null) {
            try { rec.stop() } catch (_: Exception) { /* ignore */ }
            try { rec.release() } catch (_: Exception) { /* ignore */ }
        }
        file?.delete()
        file = null
    }
}

/**
 * Send recorded audio to the server's /transcribe (Gemini).
 * Returns the transcript (possibly empty if unintelligible), or null
 * if the server couldn't be reached / failed. Deletes the file.
 */
suspend fun transcribeAudio(endpoint: String, audioFile: File, hint: String): String? {
    return try {
        withContext(Dispatchers.IO) {
            val base64 = Base64.encodeToString(audioFile.readBytes(), Base64.NO_WRAP)
            val payload = JSONObject()
                .put("audioBase64", base64)
                .put("mimeType", "audio/mp4")
                .put("hint", hint)
                .toString()
            val client = OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(90, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build()
            val request = Request.Builder()
                .url(endpoint.trimEnd('/') + "/transcribe")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw java.io.IOException("Transcribe error ${response.code}")
                JSONObject(response.body?.string() ?: "{}").optString("text").trim()
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    } finally {
        audioFile.delete()
    }
}

/** Maltese phrases Mina last used (quoted in her reply), as a transcription hint. */
private fun malteseHintFrom(text: String, fallback: String): String {
    val quoted = Regex("\"([^\"]+)\"").findAll(text).map { it.groupValues[1] }
        .filter { phrase -> phrase.any { it in "ċġħżĊĠĦŻ" } || phrase.split(" ").size <= 6 }
        .joinToString("; ")
    return if (quoted.isNotBlank()) "Scenario: $fallback. Mina just said: $quoted" else "Scenario: $fallback"
}

/** Remove markdown markers so a voice never reads symbols aloud. */
fun stripMarkdown(text: String): String =
    text.replace(Regex("""\*\*([^*]+)\*\*"""), "$1")
        .replace(Regex("""\*([^*]+)\*"""), "$1")
        .replace(Regex("""[*_`#]"""), "")
        .trim()

/**
 * Everything Mina should pronounce for a chat bubble, as language
 * segments spoken in order: Maltese parts with a Maltese voice,
 * English parts with an English voice. Server replies carry exact
 * segments; offline/opening lines are split by line (pronunciation
 * guides are the only thing never spoken).
 */
private fun speakSegmentsFor(line: ChatLine): List<SpeakSegment> {
    val fromServer = line.speakSegments.filter { it.text.isNotBlank() }
    if (fromServer.isNotEmpty()) return fromServer
    line.speak?.takeIf { it.isNotBlank() }?.let {
        return listOf(SpeakSegment("mt", stripMarkdown(it)))
    }
    val segments = mutableListOf<SpeakSegment>()
    fun push(lang: String, raw: String) {
        val text = stripMarkdown(raw)
            .replace(Regex("[\\u2600-\\u27BF\\uD83C-\\uDBFF\\uDC00-\\uDFFF]"), "")
            .replace(Regex("\\s+"), " ").trim()
        if (text.isBlank()) return
        val last = segments.lastOrNull()
        if (last != null && last.lang == lang) {
            segments[segments.lastIndex] = last.copy(text = last.text + " " + text)
        } else {
            segments.add(SpeakSegment(lang, text))
        }
    }
    var firstContentLine = true
    for (rawLine in line.text.lines()) {
        val l = stripMarkdown(rawLine).trim()
        if (l.isBlank()) continue
        when {
            l.startsWith("Pronunciation:", ignoreCase = true) -> Unit // never spoken
            l.startsWith("Meaning:", ignoreCase = true) ->
                push("en", l.substringAfter(":").trim())
            l.startsWith("Correction:", ignoreCase = true) -> push("en", l)
            firstContentLine -> push("mt", l) // offline/opening lines start in Maltese
            l.any { it in "ċġħżĊĠĦŻàèìòù" } -> push("mt", l)
            else -> push("en", l)
        }
        firstContentLine = false
    }
    return segments.ifEmpty { listOf(SpeakSegment("mt", stripMarkdown(line.text))) }
}

/** Render **bold** (and *italic*) instead of showing the markers. */
private fun renderMarkdown(rawText: String): AnnotatedString = buildAnnotatedString {
    val text = rawText.replace(Regex("\\[(mt|en)\\]", RegexOption.IGNORE_CASE), "")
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

private val scenarios = listOf("Free chat", "☀️ Normal day", "Café", "Bus & transport", "Work", "Shopping", "Doctor", "Small talk")

private fun scenarioOpening(mode: String): String = when (mode) {
    "☀️ Normal day" -> "\"Bonġu!\" [bon-joo] (Good morning!) \"Kif raqadt?\" [keef ra-qadt] (How did you sleep?)\n\n\"X'se tagħmel illum?\" (What will you do today?)\n(Try answering:) \"Sejjer għax-xogħol\" [sey-yer ash-sho-ghol] (I'm going to work)."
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
                "☀️ Normal day" -> "Let's talk about your day — try: \"Inqum fis-sitta\" (I wake up at six) or \"Sejjer għax-xogħol\" (I'm going to work)."
                "Small talk" -> "Let's chat — try: \"Kif int?\" or tell me about your day."
                else -> "Try a starter chip, or ask \"How do you say water in Maltese?\""
            }
            teach("Nifhem! Ejja nitgħallmu frażi ġdida: \"Illum huwa jum sabiħ.\"", "ni-fem! ey-ya nit-al-moo fra-zee jdee-da: il-loom oo-wa yoom sa-beeh", "I understand! Let's learn a new phrase: \"Today is a beautiful day.\"", scenarioHint)
        }
    }
}

fun shareMaltiMate(context: android.content.Context) {
    val text = "Merħba! 🇲🇹 I'm learning Maltese with MaltiMate — fun Duolingo-style lessons and Mina, an AI tutor you can chat and voice-call with. Mina is built in, just install and start:\n$SHARE_LINK"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "MaltiMate — learn Maltese with Mina")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share MaltiMate"))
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
    var streak by remember { mutableIntStateOf(prefs.getInt("streak", 0)) }
    var xp by remember { mutableIntStateOf(prefs.getInt("game_xp", 0)) }
    var gameCompleted by remember {
        mutableStateOf((prefs.getString("game_completed", "") ?: "").split(",").filter { it.isNotBlank() }.toSet())
    }
    var achievementQueue by remember { mutableStateOf<List<Achievement>>(emptyList()) }
    var retroBadges by remember { mutableStateOf<List<Achievement>>(emptyList()) }
    var callActive by remember { mutableStateOf(false) }
    var gamesReturnTab by remember { mutableIntStateOf(0) }
    fun checkAchievements() {
        val stats = loadAchievementStats(prefs, gameCompleted.size, xp, streak)
        val newly = evaluateAchievements(prefs, stats)
        if (newly.isNotEmpty()) achievementQueue = achievementQueue + newly
    }
    // Retroactively unlock badges earned before v2.2.0, shown once.
    LaunchedEffect(Unit) {
        if (!prefs.getBoolean("ach_initialized", false)) {
            val stats = loadAchievementStats(prefs, gameCompleted.size, xp, streak)
            val earned = evaluateAchievements(prefs, stats)
            prefs.edit().putBoolean("ach_initialized", true).apply()
            if (earned.isNotEmpty()) retroBadges = earned
        }
    }
    fun awardPracticeXp(xpEarned: Int) {
        xp += xpEarned
        val today = java.time.LocalDate.now()
        val last = prefs.getString("last_practice_date", "") ?: ""
        streak = when (last) {
            today.toString() -> maxOf(streak, 1)
            today.minusDays(1).toString() -> streak + 1
            else -> 1
        }
        prefs.edit()
            .putInt("game_xp", xp)
            .putInt("streak", streak)
            .putString("last_practice_date", today.toString())
            .apply()
    }
    fun onGameLessonComplete(lessonId: String, xpEarned: Int) {
        xp += xpEarned
        gameCompleted = gameCompleted + lessonId
        val today = java.time.LocalDate.now()
        val last = prefs.getString("last_practice_date", "") ?: ""
        streak = when (last) {
            today.toString() -> maxOf(streak, 1)
            today.minusDays(1).toString() -> streak + 1
            else -> 1
        }
        prefs.edit()
            .putInt("game_xp", xp)
            .putString("game_completed", gameCompleted.joinToString(","))
            .putInt("streak", streak)
            .putString("last_practice_date", today.toString())
            .apply()
        checkAchievements()
    }
    // endpoint = custom server saved in Settings ("" = built-in).
    var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "") ?: "") }
    val effectiveEndpoint = endpoint.trim().ifBlank { BUILT_IN_ENDPOINT }
    var showWelcome by remember { mutableStateOf(!prefs.getBoolean("welcome_seen", false)) }
    var voice by remember { mutableStateOf(prefs.getString("voice", "grace") ?: "grace") }
    var showSettings by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val tts = remember { mutableStateOf<TextToSpeech?>(null) }
    val player = remember { mutableStateOf<MediaPlayer?>(null) }
    val speakJob = remember { mutableStateOf<Job?>(null) }
    // Generation counter: stopping/interrupting speech invalidates any
    // pending completion callback so a voice-call loop never advances
    // twice or restarts listening after the user interrupted Mina.
    val speakGeneration = remember { mutableIntStateOf(0) }
    val speakDone = remember { mutableStateOf<(() -> Unit)?>(null) }
    // Play/stop toggle: tapping Listen (or a speaker button) again
    // while the same speech is playing stops it immediately.
    var speakingActive by remember { mutableStateOf(false) }
    var lastSpeakKey by remember { mutableStateOf("") }
    DisposableEffect(Unit) {
        val engine = TextToSpeech(context) { status -> if (status == TextToSpeech.SUCCESS) tts.value?.language = Locale("mt", "MT") }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                val done = speakDone.value
                speakDone.value = null
                done?.invoke()
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                val done = speakDone.value
                speakDone.value = null
                done?.invoke()
            }
            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                // stopSpeaking() already invalidated the callback.
            }
        })
        tts.value = engine
        onDispose {
            speakGeneration.intValue++
            speakDone.value = null
            speakJob.value?.cancel()
            engine.stop(); engine.shutdown()
            player.value?.release(); player.value = null
        }
    }
    fun stopSpeaking() {
        speakingActive = false
        speakGeneration.intValue++
        speakDone.value = null
        speakJob.value?.cancel(); speakJob.value = null
        try { player.value?.stop() } catch (e: Exception) { /* not playing */ }
        player.value?.release(); player.value = null
        tts.value?.stop()
    }
    // Natural voices from the server when available (Maltese voice for
    // Maltese segments, English voice for English segments, played in
    // order); the phone's own voice, with matching locale per segment,
    // is the offline/failure fallback. Segment audio is fetched in
    // parallel up front so language switches have only a small gap.
    // onDone fires exactly once when all speech finishes naturally
    // (not when interrupted via stopSpeaking), which drives the call.
    fun speakNatural(rawSegments: List<SpeakSegment>, onDone: () -> Unit = {}) {
        val segments = mutableListOf<SpeakSegment>()
        for (raw in rawSegments) {
            val text = stripMarkdown(raw.text)
            if (text.isBlank()) continue
            val lang = if (raw.lang.lowercase().startsWith("en")) "en" else "mt"
            val last = segments.lastOrNull()
            if (last != null && last.lang == lang) {
                segments[segments.lastIndex] = last.copy(text = last.text + " " + text)
            } else {
                segments.add(SpeakSegment(lang, text))
            }
        }
        // Same speech requested again while playing = stop toggle.
        val speakKey = segments.joinToString("|") { it.lang + ":" + it.text }
        if (speakingActive && speakKey.isNotBlank() && speakKey == lastSpeakKey) {
            stopSpeaking()
            return
        }
        stopSpeaking()
        val generation = speakGeneration.intValue
        if (segments.isEmpty()) { onDone(); return }
        lastSpeakKey = speakKey
        speakingActive = true
        fun finish() {
            if (speakGeneration.intValue == generation) {
                speakingActive = false
                onDone()
            }
        }
        suspend fun deviceVoice(segment: SpeakSegment, index: Int) {
            if (speakGeneration.intValue != generation) return
            player.value?.release(); player.value = null
            val engine = tts.value ?: return
            engine.language = if (segment.lang == "en") Locale.UK else Locale("mt", "MT")
            withTimeoutOrNull(90_000) {
                suspendCancellableCoroutine<Unit> { cont ->
                    speakDone.value = { if (cont.isActive) cont.resume(Unit) }
                    val result = engine.speak(segment.text, TextToSpeech.QUEUE_FLUSH, null, "mina-$generation-$index")
                    if (result == TextToSpeech.ERROR) {
                        speakDone.value = null
                        if (cont.isActive) cont.resume(Unit)
                    }
                    cont.invokeOnCancellation { speakDone.value = null }
                }
            }
        }
        suspend fun playAudio(audio: ByteArray, index: Int): Boolean {
            if (speakGeneration.intValue != generation) return false
            val file = java.io.File(context.cacheDir, "mina-voice-$generation-$index.mp3")
            withContext(Dispatchers.IO) { file.writeBytes(audio) }
            if (speakGeneration.intValue != generation) return false
            tts.value?.stop()
            player.value?.release(); player.value = null
            return withTimeoutOrNull(120_000) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    val mediaPlayer = MediaPlayer()
                    player.value = mediaPlayer
                    mediaPlayer.setOnCompletionListener {
                        it.release()
                        if (player.value === it) player.value = null
                        if (cont.isActive) cont.resume(true)
                    }
                    mediaPlayer.setOnErrorListener { mp, _, _ ->
                        mp.release()
                        if (player.value === mp) player.value = null
                        if (cont.isActive) cont.resume(false)
                        true
                    }
                    cont.invokeOnCancellation {
                        try { mediaPlayer.stop() } catch (e: Exception) { /* not playing */ }
                        mediaPlayer.release()
                        if (player.value === mediaPlayer) player.value = null
                    }
                    try {
                        mediaPlayer.setDataSource(file.absolutePath)
                        mediaPlayer.prepare()
                        if (speakGeneration.intValue != generation) {
                            mediaPlayer.release()
                            if (player.value === mediaPlayer) player.value = null
                            if (cont.isActive) cont.resume(false)
                        } else {
                            mediaPlayer.start()
                        }
                    } catch (e: Exception) {
                        mediaPlayer.release()
                        if (player.value === mediaPlayer) player.value = null
                        if (cont.isActive) cont.resume(false)
                    }
                }
            } ?: false
        }
        val chosenVoice = voice
        val baseUrl = effectiveEndpoint.trimEnd('/')
        speakJob.value = scope.launch {
            try {
                val audios: List<ByteArray?> = if (baseUrl.isBlank()) {
                    List(segments.size) { null }
                } else {
                    coroutineScope {
                        segments.map { segment ->
                            async(Dispatchers.IO) {
                                try {
                                    val client = OkHttpClient.Builder()
                                        .connectTimeout(30, TimeUnit.SECONDS)
                                        .readTimeout(120, TimeUnit.SECONDS)
                                        .writeTimeout(30, TimeUnit.SECONDS)
                                        .build()
                                    val payload = JSONObject()
                                        .put("text", segment.text)
                                        .put("voice", chosenVoice)
                                        .put("lang", segment.lang)
                                        .toString()
                                    val request = Request.Builder().url("$baseUrl/tts")
                                        .post(payload.toRequestBody("application/json".toMediaType())).build()
                                    client.newCall(request).execute().use { response ->
                                        if (!response.isSuccessful) throw java.io.IOException("TTS error ${response.code}")
                                        response.body?.bytes()?.takeIf { it.isNotEmpty() }
                                            ?: throw java.io.IOException("Empty TTS audio")
                                    }
                                } catch (e: Exception) {
                                    null // this segment falls back to the phone voice
                                }
                            }
                        }.awaitAll()
                    }
                }
                for ((index, segment) in segments.withIndex()) {
                    if (speakGeneration.intValue != generation) return@launch
                    val audio = audios[index]
                    val played = if (audio != null) playAudio(audio, index) else false
                    if (!played && speakGeneration.intValue == generation) {
                        deviceVoice(segment, index)
                    }
                }
                finish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                finish()
            }
        }
    }
    // Android back: from any non-Home tab go Home (games return to
    // the tab they were opened from); on Home, back exits as normal.
    // Overlays (lesson, Learn, call, a running game...) register
    // their own BackHandler and close first.
    BackHandler(enabled = tab != 0) {
        tab = if (tab == 4) gamesReturnTab else 0
    }
    var callSignal by remember { mutableIntStateOf(0) }
    var daySignal by remember { mutableIntStateOf(0) }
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
            0 -> HomeScreen(gameCompleted.size, streak, xp, { tab = 1 }, { tab = 2 }, { callSignal++; tab = 2 }, { daySignal++; tab = 2 }, { gamesReturnTab = 0; tab = 4 }, { shareMaltiMate(context) }, Modifier.padding(pad))
            1 -> GameLessonsScreen(
                endpoint = effectiveEndpoint,
                speak = { segments, onDone -> speakNatural(segments, onDone) },
                stopSpeaking = { stopSpeaking() },
                xp = xp,
                streak = streak,
                completedIds = gameCompleted,
                onLessonComplete = { id, earned -> onGameLessonComplete(id, earned) },
                onGames = { gamesReturnTab = 1; tab = 4 },
                phrasebook = {
                    LessonsScreen(completed, { lesson -> speakNatural(listOf(SpeakSegment("mt", lesson.maltese))) }, { completed++; prefs.edit().putInt("completed", completed).apply() })
                },
                modifier = Modifier.padding(pad)
            )
            2 -> ChatScreen(
                effectiveEndpoint, { segments, onDone -> speakNatural(segments, onDone) }, { stopSpeaking() },
                callSignal, { callSignal = 0 }, daySignal, { daySignal = 0 },
                onChatMessage = { bumpCounter(prefs, "ach_chat_messages"); checkAchievements() },
                onCallStarted = { callActive = true; bumpCounter(prefs, "ach_calls") },
                onCallEnded = { callActive = false; checkAchievements() },
                modifier = Modifier.padding(pad)
            )
            4 -> GamesScreen(
                completedIds = gameCompleted,
                speak = { segments, onDone -> speakNatural(segments, onDone) },
                stopSpeaking = { stopSpeaking() },
                onBack = { tab = gamesReturnTab },
                onGoToLessons = { tab = 1 },
                onGameFinished = { earned -> awardPracticeXp(earned); checkAchievements() },
                modifier = Modifier.padding(pad)
            )
            else -> ProgressScreen(
                gameCompleted.size, streak, xp,
                loadAchievementStats(prefs, gameCompleted.size, xp, streak),
                unlockedAchievements(prefs),
                Modifier.padding(pad)
            )
        }
    }
    if (showWelcome) AlertDialog(
        onDismissRequest = { prefs.edit().putBoolean("welcome_seen", true).apply(); showWelcome = false },
        title = { Text("Merħba! 🇲🇹 Welcome to MaltiMate") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FenkuSpeech("Jien Fenku! 🐾 (I'm Fenku, the Kelb tal-Fenek — Malta's dog!)", Modifier.fillMaxWidth(), fenkuSize = 72.dp)
                Text("Learn Maltese with Mina, your AI tutor — she is built in and ready, no setup needed. Fenku will cheer you on.")
                Text("🎮 Fun lessons with XP, hearts and a daily streak\n💬 Chat and roleplays (café, bus, work…)\n📞 Live voice call with Mina\n☀️ Talk about your normal day")
                Text("Small daily steps. Real conversations.", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { Button(onClick = { prefs.edit().putBoolean("welcome_seen", true).apply(); showWelcome = false }) { Text("Start learning") } }
    )
    if (retroBadges.isNotEmpty() && !showWelcome) {
        RetroAchievementsDialog(retroBadges) { retroBadges = emptyList() }
    } else if (achievementQueue.isNotEmpty() && !callActive && !showWelcome) {
        AchievementUnlockDialog(achievementQueue.first(), achievementQueue.size - 1) {
            achievementQueue = achievementQueue.drop(1)
        }
    }
    if (showSettings) AlertDialog(onDismissRequest = { showSettings = false }, title = { Text("Settings") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mina's AI server is built in — chat, voice call, natural voices and pronunciation checking work straight away. The AI key stays on the server, not in this app.", style = MaterialTheme.typography.bodySmall)
            Text(if (endpoint.isBlank()) "Using built-in server:\n$BUILT_IN_ENDPOINT" else "Using your custom server. Clear the field below to return to the built-in server.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Custom server URL (optional)") }, placeholder = { Text(BUILT_IN_ENDPOINT) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Mina's voice", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Mina (Grace)", selected = voice == "grace") { voice = "grace" }
                Chip("Joseph", selected = voice == "joseph") { voice = "joseph" }
            }
            Text("Natural voice needs internet. Offline, Mina uses your phone's voice and her built-in tutor.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            OutlinedButton(onClick = { shareMaltiMate(context) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Share MaltiMate with friends")
            }
        }
    }, confirmButton = { TextButton(onClick = { prefs.edit().putString("endpoint", endpoint.trim()).putString("voice", voice).apply(); showSettings = false }) { Text("Save") } }, dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Cancel") } })
}

@Composable fun HomeScreen(done: Int, streak: Int, xp: Int, onLessons: () -> Unit, onChat: () -> Unit, onCall: () -> Unit, onNormalDay: () -> Unit, onGames: () -> Unit, onShare: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(24.dp)) {
            Row(Modifier.fillMaxWidth().padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("BONĠU!", color = Color(0xFFBFD0FF), fontWeight = FontWeight.Bold)
                    Text("Your 10-minute Maltese practice starts here.", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Small daily steps. Real conversations.", color = Color(0xFFD8E1F2))
                    Button(onClick = onLessons, colors = ButtonDefaults.buttonColors(containerColor = Blue)) { Text("Start today's lesson"); Icon(Icons.Default.ArrowForward, null) }
                }
                FenkuImage(size = 104.dp)
            }
        }
        FenkuSpeech(fenkuHomeLine(streak, done), Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Lessons done", done.toString(), Icons.Default.School, Modifier.weight(1f))
            StatCard("Day streak", streak.toString(), Icons.Default.LocalFireDepartment, Modifier.weight(1f))
            StatCard("Total XP", xp.toString(), Icons.Default.Star, Modifier.weight(1f))
        }
        Text("Continue learning", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(onClick = onChat, colors = CardDefaults.cardColors(containerColor = Color.White)) { Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(48.dp).background(Color(0xFFE9EEFF), CircleShape), contentAlignment = Alignment.Center) { Text("👩🏻‍🏫", style = MaterialTheme.typography.headlineSmall) }; Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("Talk with Mina", fontWeight = FontWeight.Bold); Text("Roleplays, voice chat and corrections with your tutor", style = MaterialTheme.typography.bodySmall, color = Color.Gray) }; Icon(Icons.Default.ChevronRight, null) } }
        Card(onClick = onNormalDay, colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3D6))) { Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(48.dp).background(Color(0xFFFFE3A3), CircleShape), contentAlignment = Alignment.Center) { Text("☀️", style = MaterialTheme.typography.headlineSmall) }; Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("Talk about your day", fontWeight = FontWeight.Bold); Text("Normal day conversation with Mina — morning to night", style = MaterialTheme.typography.bodySmall, color = Color.Gray) }; Icon(Icons.Default.ChevronRight, null) } }
        Card(onClick = onGames, colors = CardDefaults.cardColors(containerColor = Color(0xFFF1E8FF))) { Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(48.dp).background(Color(0xFFDCC6FF), CircleShape), contentAlignment = Alignment.Center) { Text("🎮", style = MaterialTheme.typography.headlineSmall) }; Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("Mini-games", fontWeight = FontWeight.Bold); Text("⚡ Lightning · 🃏 Memory Pairs · 🌧️ Falling Words — bonus XP!", style = MaterialTheme.typography.bodySmall, color = Color.Gray) }; Icon(Icons.Default.ChevronRight, null) } }
        Button(onClick = onCall, modifier = Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E9E6A))) {
            Icon(Icons.Default.Call, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text("Call Mina — live voice conversation", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = onShare, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Default.Share, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text("Share MaltiMate with friends", fontWeight = FontWeight.Bold)
        }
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

@Composable fun ChatScreen(endpoint: String, speak: (List<SpeakSegment>, () -> Unit) -> Unit, stopSpeaking: () -> Unit, callSignal: Int, onCallSignalConsumed: () -> Unit, daySignal: Int, onDaySignalConsumed: () -> Unit, onChatMessage: () -> Unit = {}, onCallStarted: () -> Unit = {}, onCallEnded: () -> Unit = {}, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("maltimate", 0) }
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(prefs.getString("chat_mode", "Free chat") ?: "Free chat") }
    var level by remember { mutableStateOf(prefs.getString("chat_level", "Beginner") ?: "Beginner") }
    var autoSpeak by remember { mutableStateOf(prefs.getBoolean("auto_speak", false)) }
    var inCall by remember { mutableStateOf(false) }
    var pendingCall by remember { mutableStateOf(false) }
    var pendingMic by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var transcribing by remember { mutableStateOf(false) }
    var playingIndex by remember { mutableStateOf<Int?>(null) }
    var recordElapsed by remember { mutableIntStateOf(0) }
    val voiceRecorder = remember { VoiceRecorder(context) }
    val recordJob = remember { mutableStateOf<Job?>(null) }
    val messages = remember {
        val restored = mutableStateListOf<ChatLine>()
        try {
            val arr = JSONArray(prefs.getString("chat_history", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val segs = mutableListOf<SpeakSegment>()
                val segArr = o.optJSONArray("speakSegments")
                if (segArr != null) {
                    for (j in 0 until segArr.length()) {
                        val so = segArr.optJSONObject(j) ?: continue
                        val segText = so.optString("text")
                        if (segText.isNotBlank()) segs.add(SpeakSegment(so.optString("lang", "mt"), segText))
                    }
                }
                val restoredText = o.optString("text")
                if (restoredText.isNotBlank()) {
                    restored.add(ChatLine(restoredText, o.optBoolean("fromUser"), o.optString("speak").takeIf { it.isNotBlank() }, segs))
                }
            }
        } catch (e: Exception) { /* start fresh */ }
        if (restored.isEmpty()) restored.add(ChatLine(scenarioOpening("Free chat"), false))
        restored
    }
    val listState = rememberLazyListState()
    // Open at the bottom showing the latest messages, like every
    // chat app — not scrolled to the oldest message at the start.
    LaunchedEffect(Unit) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.size - 1)
    }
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
        messages.takeLast(50).forEach { line ->
            val segArr = JSONArray()
            line.speakSegments.forEach { seg -> segArr.put(JSONObject().put("lang", seg.lang).put("text", seg.text)) }
            arr.put(JSONObject().put("text", line.text).put("fromUser", line.fromUser).put("speak", line.speak ?: "").put("speakSegments", segArr))
        }
        prefs.edit().putString("chat_history", arr.toString()).apply()
    }
    fun addLine(line: ChatLine, speakIt: Boolean = false) {
        if (line.text.isBlank()) return
        messages.add(line)
        while (messages.size > 50) messages.removeAt(0)
        saveHistory()
        scope.launch { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1) }
        if (speakIt && autoSpeak) {
            val idx = messages.size - 1
            playingIndex = idx
            speak(speakSegmentsFor(line)) { if (playingIndex == idx) playingIndex = null }
        }
    }
    // Shared by typed chat and the voice call: given the learner's
    // message (already added to history), get Mina's reply line.
    // Second value is true when the reply came from the AI server,
    // false for the offline tutor (no endpoint or server failure).
    suspend fun fetchReply(question: String): Pair<ChatLine, Boolean> {
        if (endpoint.isBlank()) {
            return ChatLine(offlineReply(question, mode, level), false) to false
        }
        val history = JSONArray()
        messages.takeLast(12).forEach { history.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", it.text)) }
        val payload = JSONObject().put("message", question).put("history", history).put("mode", mode).put("level", level).toString()
        return try {
            val (reply, speakLine, speakSegments) = withContext(Dispatchers.IO) {
                // Keep-alive should keep the server warm, but allow
                // generous timeouts and one retry just in case.
                val client = OkHttpClient.Builder()
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(120, TimeUnit.SECONDS)
                    .writeTimeout(30, TimeUnit.SECONDS)
                    .build()
                var lastError: Exception? = null
                var result: Triple<String, String?, List<SpeakSegment>>? = null
                for (attempt in 1..2) {
                    try {
                        val request = Request.Builder().url(endpoint.trimEnd('/') + "/chat").post(payload.toRequestBody("application/json".toMediaType())).build()
                        result = client.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) throw java.io.IOException("Server error ${response.code}")
                            val json = JSONObject(response.body?.string() ?: "{}")
                            val segs = mutableListOf<SpeakSegment>()
                            val segArr = json.optJSONArray("speakSegments")
                            if (segArr != null) {
                                for (j in 0 until segArr.length()) {
                                    val so = segArr.optJSONObject(j) ?: continue
                                    val segText = so.optString("text")
                                    if (segText.isNotBlank()) segs.add(SpeakSegment(so.optString("lang", "mt"), segText))
                                }
                            }
                            Triple(
                                json.optString("reply", "Sorry, I couldn't understand that."),
                                json.optString("speak").takeIf { it.isNotBlank() },
                                segs
                            )
                        }
                        break
                    } catch (e: Exception) {
                        lastError = e
                        if (attempt == 1) Thread.sleep(3000)
                    }
                }
                result ?: throw (lastError ?: java.io.IOException("No reply from server"))
            }
            ChatLine(reply, false, speakLine, speakSegments) to true
        } catch (e: Exception) {
            ChatLine(offlineReply(question, mode, level), false) to false
        }
    }
    fun send(raw: String) {
        val question = raw.trim()
        if (question.isBlank() || busy || inCall) return
        onChatMessage()
        input = ""; error = ""
        addLine(ChatLine(question, true))
        if (endpoint.isBlank()) {
            addLine(ChatLine(offlineReply(question, mode, level), false), speakIt = true)
            return
        }
        busy = true
        scope.launch {
            try {
                val (line, online) = fetchReply(question)
                if (!online) error = "Could not reach AI server — answering offline instead."
                addLine(line, speakIt = true)
            } finally { busy = false }
        }
    }

    val recognizerAvailable = remember { SpeechRecognizer.isRecognitionAvailable(context) }
    // Fallback only: the phone recognizer hears Maltese as English
    // gibberish on this device, so it is used only when no server is
    // connected or server transcription fails.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            if (autoSpeak) send(spoken) else input = spoken
        }
    }
    fun launchPhoneRecognizer() {
        if (!recognizerAvailable) {
            error = "Speech recognition is not available on this device."
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "mt-MT")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in Maltese or English")
        }
        launcher.launch(intent)
    }
    fun stopChatRecording() {
        if (!recording) return
        recording = false
        recordJob.value?.cancel(); recordJob.value = null
        val audioFile = voiceRecorder.stop()
        if (audioFile == null) {
            error = "That was too short to hear. Tap the mic and try again."
            return
        }
        transcribing = true
        error = ""
        val hint = malteseHintFrom(messages.lastOrNull { !it.fromUser }?.text ?: "", mode)
        scope.launch {
            try {
                val text = transcribeAudio(endpoint, audioFile, hint)
                when {
                    text == null -> {
                        error = "Mina's server couldn't transcribe that — trying the phone's recognizer instead."
                        launchPhoneRecognizer()
                    }
                    text.isBlank() -> error = "I didn't catch that. Tap the mic and speak a little closer."
                    autoSpeak -> send(text)
                    else -> input = text
                }
            } finally {
                transcribing = false
            }
        }
    }
    fun cancelChatRecording() {
        recording = false
        recordJob.value?.cancel(); recordJob.value = null
        voiceRecorder.cancel()
    }
    fun startChatRecording() {
        if (recording || transcribing || busy || inCall) return
        if (endpoint.isBlank()) {
            launchPhoneRecognizer()
            return
        }
        stopSpeaking()
        error = ""
        try {
            voiceRecorder.start()
        } catch (e: Exception) {
            error = "The microphone had a problem — trying the phone's recognizer instead."
            launchPhoneRecognizer()
            return
        }
        recording = true
        recordElapsed = 0
        recordJob.value = scope.launch {
            while (recording) {
                delay(500)
                recordElapsed++
                if (recordElapsed >= 60) { // 30 seconds max
                    stopChatRecording()
                    break
                }
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            recordJob.value?.cancel()
            voiceRecorder.cancel()
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            when {
                pendingCall -> { pendingCall = false; inCall = true }
                pendingMic -> { pendingMic = false; startChatRecording() }
            }
        } else {
            pendingCall = false
            pendingMic = false
            error = "Microphone permission is needed to talk with Mina. Allow it in Settings > Apps > MaltiMate > Permissions."
        }
    }
    fun startCall() {
        if (busy || inCall) return
        cancelChatRecording()
        error = ""
        if (endpoint.isBlank() && !recognizerAvailable) {
            error = "Voice calls need Mina's AI server (for hearing your Maltese) or phone speech recognition. Connect a server in Settings."
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            inCall = true
        } else {
            pendingCall = true
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    LaunchedEffect(inCall) {
        if (inCall) {
            onCallStarted()
        } else if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.size - 1)
        }
    }
    LaunchedEffect(callSignal) {
        if (callSignal > 0) {
            onCallSignalConsumed()
            startCall()
        }
    }
    LaunchedEffect(daySignal) {
        if (daySignal > 0) {
            onDaySignalConsumed()
            if (mode != "☀️ Normal day") {
                mode = "☀️ Normal day"
                prefs.edit().putString("chat_mode", mode).apply()
            }
            addLine(ChatLine(scenarioOpening("☀️ Normal day"), false), speakIt = true)
        }
    }
    if (inCall) {
        BackHandler {
            stopSpeaking()
            inCall = false
            onCallEnded()
        }
        CallScreen(
            endpoint = endpoint,
            mode = mode,
            level = level,
            onUserLine = { addLine(ChatLine(it, true)) },
            fetchReply = { question -> fetchReply(question) },
            onMinaLine = { addLine(it) },
            speak = speak,
            stopSpeaking = stopSpeaking,
            onEnd = { inCall = false; onCallEnded() },
            modifier = modifier
        )
        return
    }
    Column(modifier.fillMaxSize().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FenkuImage(size = 44.dp, bounce = false)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Mina · AI Maltese tutor", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(if (endpoint.isBlank()) "Offline tutor" else "Mina AI is built in — ready to chat", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = { startCall() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E9E6A)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Call Mina", fontWeight = FontWeight.Bold)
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
            itemsIndexed(messages) { idx, m -> Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) { Surface(color = if (m.fromUser) Blue else Color.White, shape = RoundedCornerShape(18.dp), modifier = Modifier.widthIn(max = 310.dp)) { Column(Modifier.padding(13.dp)) { Text(renderMarkdown(m.text), color = if (m.fromUser) Color.White else Navy); if (!m.fromUser) { val isPlaying = playingIndex == idx; TextButton(onClick = { if (isPlaying) { stopSpeaking(); playingIndex = null } else { playingIndex = idx; speak(speakSegmentsFor(m)) { if (playingIndex == idx) playingIndex = null } } }) { Icon(if (isPlaying) Icons.Default.Stop else Icons.Default.VolumeUp, null); Text(if (isPlaying) "Stop" else "Listen") } } } } } }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        if (recording) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.FiberManualRecord, contentDescription = null, tint = Color(0xFFD64545), modifier = Modifier.size(14.dp))
                Text(
                    "Recording… ${recordElapsed / 2}s — speak in Maltese or English, tap stop when done",
                    color = Color(0xFFD64545),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (transcribing) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text("Mina is listening to your recording…", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), placeholder = { Text("Write or speak...") }, maxLines = 3)
            if (recording) {
                IconButton(onClick = { cancelChatRecording() }) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel recording", tint = Color.Gray)
                }
            }
            IconButton(
                enabled = !transcribing && !busy,
                onClick = {
                    when {
                        recording -> stopChatRecording()
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED -> {
                            pendingMic = true
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                        else -> startChatRecording()
                    }
                }
            ) {
                Icon(
                    if (recording) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (recording) "Stop recording" else "Record voice message",
                    tint = if (recording) Color(0xFFD64545) else Blue
                )
            }
            IconButton(enabled = input.isNotBlank() && !busy && !recording, onClick = { send(input) }) { Icon(Icons.Default.Send, null, tint = Blue) }
        }
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Mina is thinking… the first reply after a break can take up to a minute while her server wakes up.", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
        }
    }
}


private enum class CallStatus { Listening, Transcribing, Thinking, Speaking, Paused, Error }

/**
 * AirLearn-style live voice call with Mina: listen -> think -> speak ->
 * listen again, continuously, until the learner hangs up. Tap while
 * Mina is speaking to interrupt her and talk instead. Turns are saved
 * into the normal chat history via the callbacks.
 */
@Composable
fun CallScreen(
    endpoint: String,
    mode: String,
    level: String,
    onUserLine: (String) -> Unit,
    fetchReply: suspend (String) -> Pair<ChatLine, Boolean>,
    onMinaLine: (ChatLine) -> Unit,
    speak: (List<SpeakSegment>, () -> Unit) -> Unit,
    stopSpeaking: () -> Unit,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(CallStatus.Listening) }
    var partial by remember { mutableStateOf("") }
    var lastUser by remember { mutableStateOf("") }
    var lastMina by remember { mutableStateOf(scenarioOpening(mode)) }
    var hint by remember { mutableStateOf("") }
    var elapsed by remember { mutableIntStateOf(0) }
    var failures by remember { mutableIntStateOf(0) }
    var ended by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var heardSpeech by remember { mutableStateOf(false) }
    val loopJob = remember { mutableStateOf<Job?>(null) }
    val voiceRecorder = remember { VoiceRecorder(context) }
    // Invalidates in-flight recording/transcription when the call
    // ends or Mina is interrupted, so nothing double-sends.
    val generation = remember { mutableIntStateOf(0) }
    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    val currentFetch by rememberUpdatedState(fetchReply)
    val currentSpeak by rememberUpdatedState(speak)
    val currentStop by rememberUpdatedState(stopSpeaking)
    val currentOnEnd by rememberUpdatedState(onEnd)

    // Assigned once startListening() is defined below; Kotlin local
    // functions can't be forward-referenced from scheduleListen().
    var startListeningRef: () -> Unit = {}
    fun scheduleListen(delayMs: Long = 350) {
        if (ended) return
        loopJob.value?.cancel()
        loopJob.value = scope.launch {
            delay(delayMs)
            startListeningRef()
        }
    }

    fun handleFinal(text: String) {
        if (ended || status == CallStatus.Thinking || status == CallStatus.Speaking) return
        failures = 0
        partial = ""
        lastUser = text
        onUserLine(text)
        status = CallStatus.Thinking
        hint = ""
        loopJob.value = scope.launch {
            val (line, online) = currentFetch(text)
            if (ended) return@launch
            lastMina = line.text
            onMinaLine(line)
            hint = if (online) "" else "Offline Mina answered — the AI server couldn't be reached."
            status = CallStatus.Speaking
            currentSpeak(speakSegmentsFor(line)) {
                scope.launch {
                    if (!ended) {
                        status = CallStatus.Listening
                        scheduleListen(300)
                    }
                }
            }
        }
    }

    fun handleError(error: Int) {
        listening = false
        if (ended) return
        when (error) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                status = CallStatus.Error
                hint = "Microphone permission is needed for voice calls. Allow it in Settings > Apps > MaltiMate > Permissions, then call again."
            }
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                failures++
                if (failures >= 4) {
                    failures = 0
                    hint = "I didn't catch that. Speak a little closer to the phone, in Maltese or English."
                    scheduleListen(1800)
                } else {
                    scheduleListen(500)
                }
            }
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> scheduleListen(1000)
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> {
                failures++
                hint = "Speech recognition needs a connection. Check your internet and try again."
                if (failures >= 3) {
                    failures = 0
                    status = CallStatus.Paused
                } else {
                    scheduleListen(1500)
                }
            }
            SpeechRecognizer.ERROR_AUDIO -> {
                status = CallStatus.Paused
                hint = "The microphone had a problem. Tap below to try again."
            }
            else -> {
                failures++
                if (failures >= 3) {
                    failures = 0
                    status = CallStatus.Paused
                    hint = "Listening stopped. Tap below to talk again."
                } else {
                    scheduleListen(800)
                }
            }
        }
    }

    fun handleMiss() {
        failures++
        status = CallStatus.Listening
        if (failures >= 4) {
            failures = 0
            hint = "I didn't catch that. Speak a little closer to the phone, in Maltese or English."
            scheduleListen(1800)
        } else {
            scheduleListen(500)
        }
    }

    // Primary path: record until ~1.2s of silence after speech, then
    // let Mina's server transcribe it. Gemini hears Maltese properly;
    // the phone recognizer hears it as English gibberish.
    fun startServerListening() {
        if (ended || listening || status == CallStatus.Thinking || status == CallStatus.Speaking || status == CallStatus.Transcribing || status == CallStatus.Error) return
        listening = true
        heardSpeech = false
        status = CallStatus.Listening
        partial = ""
        val gen = ++generation.intValue
        loopJob.value = scope.launch {
            try {
                voiceRecorder.start()
            } catch (e: Exception) {
                listening = false
                if (!ended && generation.intValue == gen) {
                    status = CallStatus.Paused
                    hint = "The microphone had a problem. Tap below to try again."
                }
                return@launch
            }
            val startedAt = System.currentTimeMillis()
            var lastSpeechAt = startedAt
            var speech = false
            while (!ended && generation.intValue == gen) {
                delay(100)
                val now = System.currentTimeMillis()
                if (voiceRecorder.maxAmplitude() > 1800) {
                    speech = true
                    heardSpeech = true
                    lastSpeechAt = now
                }
                val elapsedMs = now - startedAt
                if (speech && elapsedMs > 800 && now - lastSpeechAt >= 1200) break
                if (!speech && elapsedMs >= 8000) break
                if (elapsedMs >= 20000) break
            }
            if (ended || generation.intValue != gen) {
                voiceRecorder.cancel()
                listening = false
                return@launch
            }
            val audioFile = voiceRecorder.stop()
            listening = false
            if (!speech || audioFile == null) {
                audioFile?.delete()
                if (!ended && generation.intValue == gen) handleMiss()
                return@launch
            }
            status = CallStatus.Transcribing
            val text = transcribeAudio(endpoint, audioFile, malteseHintFrom(lastMina, mode))
            if (ended || generation.intValue != gen) return@launch
            when {
                text == null -> {
                    failures++
                    if (failures >= 3) {
                        failures = 0
                        status = CallStatus.Paused
                        hint = "Mina's server couldn't hear that. Check your internet, then tap to talk again."
                    } else {
                        hint = "That didn't reach Mina's server. Trying again…"
                        status = CallStatus.Listening
                        scheduleListen(1500)
                    }
                }
                text.isBlank() -> handleMiss()
                else -> handleFinal(text)
            }
        }
    }

    fun startListening() {
        // Server transcription when connected; phone recognizer only
        // as the offline fallback.
        if (endpoint.isNotBlank()) {
            startServerListening()
            return
        }
        if (ended || listening || status == CallStatus.Thinking || status == CallStatus.Speaking || status == CallStatus.Transcribing || status == CallStatus.Error) return
        val rec = recognizer
        if (rec == null) {
            status = CallStatus.Error
            hint = "Speech recognition is not available on this phone, so voice calls can't run. You can still chat by typing."
            return
        }
        listening = true
        status = CallStatus.Listening
        partial = ""
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "mt-MT")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
        }
        try {
            rec.startListening(intent)
        } catch (e: Exception) {
            handleError(SpeechRecognizer.ERROR_CLIENT)
        }
    }

    startListeningRef = { startListening() }

    fun interrupt() {
        if (status != CallStatus.Speaking || ended) return
        generation.intValue++
        voiceRecorder.cancel()
        listening = false
        currentStop()
        status = CallStatus.Listening
        hint = ""
        scheduleListen(300)
    }

    fun endCall() {
        if (ended) return
        ended = true
        generation.intValue++
        voiceRecorder.cancel()
        listening = false
        loopJob.value?.cancel()
        try { recognizer?.cancel() } catch (e: Exception) { /* already stopped */ }
        currentStop()
        currentOnEnd()
    }

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        val rec = recognizer
        if (rec == null && endpoint.isBlank()) {
            status = CallStatus.Error
            hint = "Voice calls need Mina's AI server (for hearing your Maltese) or phone speech recognition. Connect a server in Settings."
        } else {
            rec?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (!ended && status != CallStatus.Thinking && status != CallStatus.Speaking) status = CallStatus.Listening
                }
                override fun onBeginningOfSpeech() { hint = "" }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    // Results (or an error) follow shortly; handleFinal
                    // moves us to Thinking. Changing status here would
                    // make handleFinal's double-send guard reject them.
                }
                override fun onError(error: Int) = handleError(error)
                override fun onResults(results: Bundle?) {
                    listening = false
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    if (text.isBlank()) handleError(SpeechRecognizer.ERROR_NO_MATCH) else handleFinal(text)
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotBlank()) partial = text
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            // Mina greets first, then the loop starts listening.
            status = CallStatus.Speaking
            currentSpeak(speakSegmentsFor(ChatLine(scenarioOpening(mode), false))) {
                scope.launch {
                    if (!ended) {
                        status = CallStatus.Listening
                        scheduleListen(300)
                    }
                }
            }
        }
        onDispose {
            ended = true
            generation.intValue++
            voiceRecorder.cancel()
            loopJob.value?.cancel()
            try { recognizer?.cancel() } catch (e: Exception) { /* already stopped */ }
            try { recognizer?.destroy() } catch (e: Exception) { /* already destroyed */ }
            currentStop()
            view.keepScreenOn = false
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            elapsed++
        }
    }

    val statusText = when (status) {
        CallStatus.Listening -> "Listening… speak now"
        CallStatus.Transcribing -> "Mina is hearing you…"
        CallStatus.Thinking -> "Mina is thinking…"
        CallStatus.Speaking -> "Mina is speaking… tap to interrupt"
        CallStatus.Paused -> "Paused"
        CallStatus.Error -> "Call problem"
    }
    val minutes = elapsed / 60
    val seconds = elapsed % 60

    Column(
        modifier.fillMaxSize().background(Navy).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.size(116.dp).background(Color(0xFF24365A), CircleShape)
                .clickable(enabled = status == CallStatus.Speaking) { interrupt() },
            contentAlignment = Alignment.Center
        ) {
            Text("👩🏻‍🏫", style = MaterialTheme.typography.displayLarge)
        }
        Text("Mina", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "$mode · $level · %d:%02d".format(minutes, seconds),
            color = Color(0xFFCAD6EA),
            style = MaterialTheme.typography.bodyMedium
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            when (status) {
                CallStatus.Listening -> Icon(Icons.Default.Mic, contentDescription = null, tint = Color(0xFF7BE3A8))
                CallStatus.Transcribing -> CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                CallStatus.Thinking -> CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                CallStatus.Speaking -> Icon(Icons.Default.VolumeUp, contentDescription = null, tint = Color(0xFF7BE3A8))
                else -> Icon(Icons.Default.MicOff, contentDescription = null, tint = Color(0xFFFFB4A2))
            }
            Text(statusText, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (status == CallStatus.Listening) {
            Text(
                partial.ifBlank {
                    if (heardSpeech && endpoint.isNotBlank()) "I hear you… keep talking, then pause"
                    else "Say something in Maltese or English…"
                },
                color = Color(0xFFD8E1F2),
                style = MaterialTheme.typography.bodyLarge,
                fontStyle = FontStyle.Italic
            )
        }
        if (hint.isNotBlank()) {
            Text(hint, color = Color(0xFFFFD9A8), style = MaterialTheme.typography.bodyMedium)
        }
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            Column(
                Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (lastUser.isNotBlank()) {
                    Text("You", color = Blue, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    Text(lastUser, color = Navy, style = MaterialTheme.typography.bodyLarge)
                }
                Text("Mina", color = Blue, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                Text(renderMarkdown(lastMina), color = Navy, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (status == CallStatus.Speaking) {
                OutlinedButton(onClick = { interrupt() }) {
                    Icon(Icons.Default.Mic, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("Interrupt", color = Color.White)
                }
            }
            if (status == CallStatus.Paused) {
                Button(onClick = { failures = 0; hint = ""; status = CallStatus.Listening; scheduleListen(0) }) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Tap to talk again")
                }
            }
            Button(
                onClick = { endCall() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD64545)),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp)
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("End call", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable fun ProgressScreen(done: Int, streak: Int, xp: Int, achievementStats: AchievementStats, unlockedBadges: Map<String, String>, modifier: Modifier = Modifier) {
    val total = 39
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Your progress", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { Text("Learning journey", fontWeight = FontWeight.Bold); Text("$done of $total game lessons completed", style = MaterialTheme.typography.headlineMedium, color = Blue, fontWeight = FontWeight.Bold); LinearProgressIndicator(progress = { (done.coerceAtMost(total).toFloat() / total) }, modifier = Modifier.fillMaxWidth()); Text("${done.coerceAtMost(total)} of $total lessons completed", color = Color.Gray) } }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { StatCard("Lessons", done.toString(), Icons.Default.MenuBook, Modifier.weight(1f)); StatCard("Current streak", "$streak days", Icons.Default.LocalFireDepartment, Modifier.weight(1f)); StatCard("Total XP", xp.toString(), Icons.Default.Star, Modifier.weight(1f)) }
        AchievementsSection(achievementStats, unlockedBadges)
        Text("Keep practising a little every day. Your progress is saved on this device.", color = Color.Gray)
    }
}
