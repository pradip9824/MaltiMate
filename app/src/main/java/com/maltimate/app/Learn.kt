package com.maltimate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------- Learn-first teaching content ----------
// Short essay-style paragraph + pattern tip per unit, shown before the
// exercises so learners meet the words first instead of being quizzed
// cold. Style follows the app markers: "Maltese" (English)
// [pronunciation].

private data class UnitGuide(val paragraph: String, val tip: String)

private val unitGuides: Map<String, UnitGuide> = mapOf(
    "greetings" to UnitGuide(
        "Maltese people greet each other warmly, and a smile with \"Bonġu!\" [bon-joo] (Good morning!) opens every door. " +
            "In the evening it becomes \"Bonswa\" [bon-swa] (Good evening), and you ask \"Kif int?\" [keef int] (How are you?). " +
            "The polite magic words are \"Grazzi\" [grat-see] (Thank you) and \"Jekk jogħġbok\" [yekk yo-jbok] (Please) — use them often. " +
            "When you leave, say \"Saħħa!\" [sah-ha] (Goodbye!) and you will sound like a local already.",
        "Pattern: \"Jien tajjeb, grazzi\" (I'm fine, thanks) — a man says \"tajjeb\", a woman says \"tajba\". Small change, big smile!"
    ),
    "cafe" to UnitGuide(
        "Ordering in a Maltese café is easy with one polite pattern: \"Nixtieq...\" [nish-tee-eh] (I would like...) plus \"jekk jogħġbok\" [yekk yo-jbok] (please). " +
            "So \"Nixtieq kafè, jekk jogħġbok\" [nish-tee-eh ka-feh] (I'd like a coffee, please) works everywhere. " +
            "Then make it yours: \"bil-ħalib\" [bil-ha-leeb] (with milk) or \"mingħajr zokkor\" [min-ayr zok-kor] (without sugar). " +
            "When you finish, ask for \"Il-kont, jekk jogħġbok\" [il-kont] (The bill, please) and say \"Grazzi ħafna!\" (Thank you very much!).",
        "Pattern: \"bil-\" means (with) and \"mingħajr\" means (without) — \"bil-ħalib\" (with milk), \"mingħajr zokkor\" (without sugar)."
    ),
    "numbers" to UnitGuide(
        "Numbers are everywhere in Malta — prices, bus routes, the time. Start with \"wieħed\" [wee-hed] (one), \"tnejn\" [tneyn] (two), \"tlieta\" [tree-ta] (three), \"erbgħa\" [erb-a] (four) and \"ħamsa\" [ham-sa] (five). " +
            "Then \"sitta\" [sit-ta] (six), \"sebgħa\" [seb-a] (seven), \"tmienja\" [tmee-nya] (eight), \"disgħa\" [dis-a] (nine) and \"għaxra\" [ash-ra] (ten). " +
            "Say them out loud slowly — Maltese spelling looks hard, but every letter has its sound. " +
            "Soon you will count your change at the shop without thinking!",
        "Tip: the letter \"għ\" is silent but stretches the vowel — \"għaxra\" [ash-ra] (ten) starts with a long \"aa\" sound."
    ),
    "bus" to UnitGuide(
        "Malta's buses take you everywhere, and a little Maltese makes the ride friendly. " +
            "Ask \"Fejn hi l-waqfa tal-karozza?\" [feyn ee l-waq-fa] (Where is the bus stop?) or check your bus: \"Din il-karozza tmur il-Belt?\" [deen il-ka-rotz-za tmoor il-belt] (Does this bus go to Valletta?). " +
            "\"Il-Belt\" [il-belt] (the City) is what locals call Valletta. " +
            "When your stop comes, call \"Waqqaf hawn, jekk jogħġbok!\" [waq-qaf awn] (Stop here, please!) and thank the driver with \"Grazzi!\" (Thank you!).",
        "Pattern: \"Fejn hi...?\" (Where is...?) works for anything — \"Fejn hi l-waqfa?\" (Where is the stop?)."
    ),
    "work" to UnitGuide(
        "A few work words make the day smoother and show respect to the people around you. " +
            "\"Xogħol\" [sho-ghol] (work) is the word you will hear most, and \"Lest!\" [lest] (Done! / Ready!) is the happiest one. " +
            "If you need a hand, say \"Għandi bżonn l-għajnuna\" [an-dee bzonn l-ayn-oo-na] (I need help) — people are glad to help. " +
            "And \"Mhux lest għadu\" [moosh lest aa-doo] (Not ready yet) buys you a little more time, politely.",
        "Pattern: \"Għandi bżonn...\" (I need...) + a thing — \"Għandi bżonn l-għajnuna\" (I need help)."
    ),
    "shopping" to UnitGuide(
        "Shopping in Malta is friendly, and the first question is always \"Kemm jiswa dan?\" [kemm yis-wa daan] (How much does this cost?). " +
            "If the price is high, smile and say \"Għali wisq!\" [aa-lee wisq] (Too expensive!) — at the market, a little bargaining is normal. " +
            "\"Nixtieq nixtri dan\" [nish-tee-eh nish-tree daan] (I'd like to buy this) seals the deal. " +
            "Remember \"flus\" [flooss] (money), \"borża\" [bor-za] (bag) and \"karta\" [kar-ta] (card) at the till.",
        "Pattern: \"Kemm jiswa...?\" (How much does... cost?) — add anything: \"Kemm jiswa l-ħobż?\" (How much is the bread?)."
    ),
    "family" to UnitGuide(
        "Family is the heart of Malta, so people love talking about theirs. \"Il-familja\" [il-fa-meel-ya] (the family) includes \"l-omm\" [l-omm] (mother), \"il-missier\" [il-mis-seer] (father), \"il-ħu\" [il-hoo] (brother) and \"l-oħt\" [l-oht] (sister). " +
            "A friend is \"ħabib\" [ha-beeb] for a man and \"ħabiba\" [ha-bee-ba] for a woman. " +
            "Show a photo and say \"Din hi l-familja tiegħi\" [deen ee l-fa-meel-ya tee-ay] (This is my family) — instant conversation!",
        "Pattern: many family words start with \"il-\" or \"l-\" (the) — \"il-ħu\" (the brother), \"l-omm\" (the mother)."
    ),
    "time" to UnitGuide(
        "Time words help you plan your day like a local. \"Illum\" [il-loom] (today), \"għada\" [aa-da] (tomorrow) and \"ilbieraħ\" [il-bee-rah] (yesterday) are the big three. " +
            "The day divides into \"filgħodu\" [fil-oo-doo] (in the morning), \"filgħaxija\" [fil-aa-shee-ya] (in the evening) and \"billejl\" [bil-leyl] (at night). " +
            "Ask \"X'ħin hu?\" [sh-heen oo] (What time is it?) and learn the days from \"It-Tnejn\" [it-tneyn] (Monday) to \"Il-Ħadd\" [il-hadd] (Sunday).",
        "Tip: Maltese days hide numbers — \"It-Tnejn\" (Monday) contains \"tnejn\" (two), \"It-Tlieta\" (Tuesday) contains \"tlieta\" (three)!"
    ),
    "weather" to UnitGuide(
        "In Malta, \"it-temp\" [it-temp] (the weather) is small talk number one. Most days you can say \"Illum it-temp sabiħ\" [il-loom it-temp sa-beeh] (Today the weather is nice) with \"ix-xemx\" [ish-shemsh] (the sun) shining. " +
            "In winter, \"Qed tagħmel ix-xita\" [ed ta-mel ish-shee-ta] (It's raining) and \"ir-riħ\" [ir-reeh] (the wind) blows from \"il-baħar\" [il-ba-har] (the sea). " +
            "\"Is-sajf\" [is-sayf] (summer) is hot and long; \"ix-xitwa\" [ish-sheet-wa] (winter) is short and mild.",
        "Pattern: \"Hemm ix-xemx\" (It's sunny) — literally (There is the sun). \"Hemm\" means (there is / there are)."
    ),
    "directions" to UnitGuide(
        "Malta is small, but its old streets twist like a maze — directions save the day. " +
            "Ask \"Fejn hi l-ispiżerija?\" [feyn ee lis-pee-ze-ree-ya] (Where is the pharmacy?) and listen for \"ix-xellug\" [ish-shel-loog] (left), \"il-lemin\" [il-le-meen] (right) or \"dritt\" [dritt] (straight ahead). " +
            "\"Qrib\" [qreeb] (near) is good news; \"bogħod\" [bo-od] (far) means take the bus. " +
            "Landmarks help too: \"il-knisja\" [il-knee-sya] (the church) and \"il-pjazza\" [il-pyatz-za] (the square) are in every village.",
        "Pattern: \"Fejn hu...?\" for masculine things, \"Fejn hi...?\" for feminine — \"Fejn hi l-knisja?\" (Where is the church?)."
    ),
    "doctor" to UnitGuide(
        "Nobody plans to be sick, but these words bring help fast. \"Inħossni marid\" [in-hoss-nee ma-reed] (I feel sick) tells people you need care, and \"Għandi bżonn tabib\" [an-dee bzonn ta-beeb] (I need a doctor) is clear and calm. " +
            "\"Uġigħ\" [oo-jeeh] (pain) plus a body part explains a lot: \"Għandi uġigħ ta' ras\" [an-dee oo-jeeh ta raas] (I have a headache). " +
            "At \"l-ispiżerija\" (the pharmacy) you get \"il-mediċina\" [il-me-dee-chee-na] (medicine). Wishing you \"aħjar\" [ah-yar] (better) soon!",
        "Pattern: \"Għandi uġigħ ta'...\" (I have a pain in...) — \"uġigħ ta' ras\" (headache), literally (pain of head)."
    ),
    "feelings" to UnitGuide(
        "How are you, really? Maltese feelings are honest and warm. \"Ferħan\" [fer-haan] (happy) and \"kuntent\" [koon-tent] (content) are the good days; \"għajjien\" [ay-yeen] (tired), \"bil-ġuħ\" [bil-jooh] (hungry) and \"bil-għatx\" [bil-aatsh] (thirsty) are the honest ones. " +
            "Your routine uses \"inqum\" [in-qoom] (I wake up), \"naħdem\" [nah-dem] (I work), \"niekol\" [nee-kol] (I eat) and \"norqod\" [nor-qod] (I sleep). " +
            "Ask a friend \"Kif tħossok?\" [keef thoss-ok] (How do you feel?) and really listen.",
        "Pattern: \"bil-ġuħ\" (hungry) and \"bil-għatx\" (thirsty) — literally (with hunger) and (with thirst)."
    ),
    "normalday" to UnitGuide(
        "A normal day in Maltese starts with \"Bonġu, kif raqadt?\" [bon-joo, keef ra-qadt] (Good morning, how did you sleep?). " +
            "You might say \"Inqum fis-sitta\" [in-qoom fis-sit-ta] (I wake up at six), \"Nixrob kafè\" [nish-rob ka-feh] (I have coffee) and \"Sejjer għax-xogħol\" [sey-yer ash-sho-ghol] (I'm going to work). " +
            "In the evening, \"X'għamilt illum?\" [sh'a-milt il-loom] (What did you do today?) and \"Kif kien il-jum tiegħek?\" [keef keen il-yoom tee-ek] (How was your day?) keep the conversation going. " +
            "End with \"Il-lejl it-tajjeb\" [il-leyl it-tay-yeb] (Good night) and \"Narak għada!\" [na-rak aa-da] (See you tomorrow!).",
        "Pattern: \"Sejjer...\" (I'm going...) — \"Sejjer għax-xogħol\" (to work), \"Sejjer id-dar\" (home). A woman says \"Sejra\"."
    )
)

private fun lessonLine(lesson: GameLesson): String = when (lesson.indexInUnit) {
    0 -> "🌱 Basics: these are your first words for this topic. Read them, tap 🔊 to hear Mina say each one, then start the exercises."
    1 -> "🌿 More words: you know the basics — now build on them with the rest of the unit's words. Listen first, then practise."
    else -> "⭐ Review & speak: revise every word in the unit, listen carefully, and get ready to say them out loud in the speaking exercises."
}

// ---------- Learn screen (before exercises / guidebook) ----------

@Composable
fun LearnScreen(
    unit: GameUnit,
    lesson: GameLesson?,
    speak: (List<SpeakSegment>, () -> Unit) -> Unit,
    stopSpeaking: () -> Unit,
    onStartExercises: (() -> Unit)?,
    onPractice: (() -> Unit)?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    DisposableEffect(Unit) { onDispose { stopSpeaking() } }
    val guide = unitGuides[unit.id]
    val words = if (lesson != null) itemsFor(lesson) else unit.items
    val sentences = unitSentences[unit.id].orEmpty()

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { stopSpeaking(); onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "📖 Learn first",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${unit.emoji} ${unit.title}" + (lesson?.let { " · ${it.title}" } ?: " · Guidebook"),
                    color = Color.Gray,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp)
        ) {
            item {
                FenkuSpeech(
                    if (lesson != null) "Qabel ma nibdew! 🐾 (Before we start — learn the words first, then do the lesson!)"
                    else "Ejja nitgħallmu! 🐾 (Let's learn — read, listen, then practise!)",
                    Modifier.fillMaxWidth(),
                    fenkuSize = 72.dp
                )
            }
            if (guide != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = unit.color.copy(alpha = 0.10f)),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                "${unit.emoji} About ${unit.title}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFF101B2D)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(guide.paragraph, style = MaterialTheme.typography.bodyMedium, lineHeight = 22.sp)
                        }
                    }
                }
            }
            if (lesson != null) {
                item {
                    Text(lessonLine(lesson), color = Color(0xFF37474F), style = MaterialTheme.typography.bodyMedium)
                }
            }
            item {
                Text(
                    "Words in this lesson (${words.size})",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text("Tap a word to hear Mina say it 🔊", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
            // Keys must be unique across the WHOLE LazyColumn: a
            // sentence can repeat a word exactly (e.g. greetings
            // word + sentence "Jien tajjeb, grazzi"), and duplicate
            // keys crash the app when that item scrolls into view.
            // Prefix by section to keep them distinct.
            items(words, key = { "word-" + it.maltese }) { vocab ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        speak(listOf(SpeakSegment("mt", vocab.maltese))) {}
                    }
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (vocab.picture.isNotBlank()) {
                            Text(vocab.picture, fontSize = 26.sp)
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text("\"${vocab.maltese}\"", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color(0xFF101B2D))
                            Text("[${vocab.pronunciation}]  (${vocab.english})", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Filled.VolumeUp, contentDescription = "Hear ${vocab.maltese}", tint = unit.color)
                    }
                }
            }
            if (sentences.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("Example sentences", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
                items(sentences, key = { "sentence-" + it.maltese }) { pair ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF4F8FB)),
                        modifier = Modifier.fillMaxWidth().clickable {
                            speak(listOf(SpeakSegment("mt", pair.maltese))) {}
                        }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("\"${pair.maltese}\"", fontWeight = FontWeight.SemiBold, color = Color(0xFF101B2D))
                                Text("(${pair.english})", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                            }
                            Icon(Icons.Filled.VolumeUp, contentDescription = "Hear sentence", tint = unit.color)
                        }
                    }
                }
            }
            if (guide != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                            Text("💡", fontSize = 20.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(guide.tip, style = MaterialTheme.typography.bodyMedium, lineHeight = 21.sp)
                        }
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            if (onStartExercises != null) {
                Button(
                    onClick = { stopSpeaking(); onStartExercises() },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = unit.color),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Start exercises ▶", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
                TextButton(
                    onClick = { stopSpeaking(); onStartExercises() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Skip to exercises", color = Color.Gray)
                }
            } else if (onPractice != null) {
                Button(
                    onClick = { stopSpeaking(); onPractice() },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = unit.color),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Practice this unit ▶", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            } else {
                Text(
                    "🔒 Finish the earlier lessons to unlock practice for this unit — reading ahead is always free!",
                    color = Color.Gray,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
            }
        }
    }
}

// ---------- Guidebook list ----------

@Composable
fun GuidebookScreen(
    onUnit: (GameUnit) -> Unit,
    onAlphabet: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to lesson path")
            }
            Column {
                Text("📖 Learn", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Read and listen first — then do the lesson", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
        }
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)
        ) {
            item {
                FenkuSpeech("X'tixtieq titgħallem illum? 🐾 (What would you like to learn today?)", Modifier.fillMaxWidth(), fenkuSize = 72.dp)
                Spacer(Modifier.height(4.dp))
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF101B2D)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onAlphabet() }
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("🔤", fontSize = 30.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Maltese Alphabet", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("30 letters, including ċ ġ għ ħ ż — tap to hear them", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                        }
                        Text("›", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            items(gameUnits, key = { "unit-" + it.id }) { unit ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = unit.color),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onUnit(unit) }
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(unit.emoji, fontSize = 30.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(unit.title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("${unit.subtitle} · ${unit.items.size} words", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall)
                        }
                        Text("›", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ---------- Maltese alphabet ----------

private data class LetterInfo(
    val letter: String,
    val sound: String,
    val example: String,
    val emoji: String,
    val english: String
)

// The 30 letters of the Maltese alphabet, in order.
private val malteseAlphabet = listOf(
    LetterInfo("A", "[a as in father]", "ajruport", "✈️", "airport"),
    LetterInfo("B", "[b as in bus]", "bonġu", "🌅", "good morning"),
    LetterInfo("Ċ", "[ch as in church]", "ċikkulata", "🍫", "chocolate"),
    LetterInfo("D", "[d as in dog]", "dar", "🏠", "house"),
    LetterInfo("E", "[e as in bed]", "emerġenza", "🚑", "emergency"),
    LetterInfo("F", "[f as in fish]", "familja", "👨‍👩‍👧", "family"),
    LetterInfo("Ġ", "[j as in jam]", "ġobon", "🧀", "cheese"),
    LetterInfo("G", "[g as in go]", "grazzi", "🙏", "thank you"),
    LetterInfo("GĦ", "[silent — lengthens the vowel]", "għaxra", "🔟", "ten"),
    LetterInfo("H", "[silent]", "hawn", "📍", "here"),
    LetterInfo("Ħ", "[h as in hello, stronger]", "ħalib", "🥛", "milk"),
    LetterInfo("I", "[ee as in see, short]", "ilma", "💧", "water"),
    LetterInfo("IE", "[ee as in see, long]", "bieb", "🚪", "door"),
    LetterInfo("J", "[y as in yes]", "jien", "🙋", "I"),
    LetterInfo("K", "[k as in kite]", "kafè", "☕", "coffee"),
    LetterInfo("L", "[l as in love]", "lejl", "🌙", "night"),
    LetterInfo("M", "[m as in Malta]", "mara", "👩", "woman"),
    LetterInfo("N", "[n as in no]", "narak", "👋", "see you"),
    LetterInfo("O", "[o as in orange]", "omm", "👩", "mother"),
    LetterInfo("P", "[p as in please]", "pjazza", "⛲", "square"),
    LetterInfo("Q", "[glottal stop — a catch in the throat]", "qrib", "📍", "near"),
    LetterInfo("R", "[r, lightly rolled]", "raġel", "👨", "man"),
    LetterInfo("S", "[s as in sun]", "saħħa", "👋", "goodbye"),
    LetterInfo("T", "[t as in tea]", "tè", "🍵", "tea"),
    LetterInfo("U", "[oo as in moon]", "ukoll", "➕", "also"),
    LetterInfo("V", "[v as in van]", "vjaġġ", "🧳", "trip"),
    LetterInfo("W", "[w as in water]", "wieħed", "1️⃣", "one"),
    LetterInfo("X", "[sh as in ship]", "xemx", "☀️", "sun"),
    LetterInfo("Ż", "[z as in zoo]", "żarbun", "👞", "shoe"),
    LetterInfo("Z", "[ts as in cats]", "zokkor", "🍬", "sugar")
)

private data class LetterQuiz(val question: String, val options: List<String>, val answer: String)

private val letterQuizzes = listOf(
    LetterQuiz("Which letter makes the 'sh' sound, like in \"xemx\" (sun)?", listOf("S", "X", "Ż", "Ċ"), "X"),
    LetterQuiz("Which letter sounds like 'ch' in church?", listOf("Ċ", "Ġ", "K", "Q"), "Ċ"),
    LetterQuiz("Which letter sounds like 'j' in jam?", listOf("J", "G", "Ġ", "Ż"), "Ġ"),
    LetterQuiz("Which letter is silent but makes the vowel longer?", listOf("H", "Ħ", "GĦ", "Q"), "GĦ"),
    LetterQuiz("Which letter sounds like 'z' in zoo?", listOf("Z", "Ż", "S", "X"), "Ż")
)

@Composable
fun AlphabetScreen(
    speak: (List<SpeakSegment>, () -> Unit) -> Unit,
    stopSpeaking: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    DisposableEffect(Unit) { onDispose { stopSpeaking() } }
    var quizIndex by remember { mutableIntStateOf(0) }
    var quizPicked by remember { mutableStateOf<String?>(null) }
    var quizScore by remember { mutableIntStateOf(0) }
    val quiz = letterQuizzes[quizIndex % letterQuizzes.size]

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { stopSpeaking(); onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text("🔤 Maltese Alphabet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("30 letters — tap a card to hear the word", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
        }
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)
        ) {
            item {
                FenkuSpeech("L-alfabett Malti! 🐾 (The Maltese alphabet!)", Modifier.fillMaxWidth(), fenkuSize = 72.dp)
                Spacer(Modifier.height(4.dp))
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF4FB)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("⭐ The special letters", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Color(0xFF101B2D))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Maltese has 30 letters. Five are special: \"ċ\" [ch], \"ġ\" [j], \"għ\" [silent, stretches the vowel], " +
                                "\"ħ\" [a strong h] and \"ż\" [z]. Two letters work as pairs: \"għ\" and \"ie\" [ee]. " +
                                "The good news: Maltese is mostly written exactly as it sounds, so once you know the letters, " +
                                "you can read almost any word out loud — like \"ħalib\" [ha-leeb] (milk) or \"ġobon\" [jo-bon] (cheese).",
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 22.sp
                        )
                    }
                }
            }
            items(malteseAlphabet.chunked(2), key = { "letters-" + it.first().letter }) { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (info in pair) {
                        val special = info.letter in listOf("Ċ", "Ġ", "GĦ", "Ħ", "Ż", "IE")
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (special) Color(0xFFFFF3E0) else Color.White
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.weight(1f).clickable {
                                speak(listOf(SpeakSegment("mt", info.example))) {}
                            }
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        info.letter,
                                        fontSize = 34.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (special) Color(0xFFE65100) else Color(0xFF101B2D)
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Icon(Icons.Filled.VolumeUp, contentDescription = "Hear ${info.example}", tint = Color(0xFF1CB0F6), modifier = Modifier.size(20.dp))
                                }
                                Text(info.sound, color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(6.dp))
                                Text("${info.emoji} \"${info.example}\"", fontWeight = FontWeight.SemiBold, color = Color(0xFF101B2D))
                                Text("(${info.english})", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F8E9)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("🎯 Quick quiz", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Color(0xFF101B2D))
                        Spacer(Modifier.height(6.dp))
                        Text(quiz.question, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (option in quiz.options) {
                                val picked = quizPicked == option
                                val isAnswer = option == quiz.answer
                                Button(
                                    onClick = {
                                        if (quizPicked == null) {
                                            quizPicked = option
                                            if (isAnswer) quizScore++
                                        }
                                    },
                                    modifier = Modifier.weight(1f).height(52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = when {
                                            quizPicked == null -> Color.White
                                            isAnswer -> Color(0xFF58CC02)
                                            picked -> Color(0xFFFF4B4B)
                                            else -> Color.White
                                        },
                                        contentColor = if (quizPicked != null && (isAnswer || picked)) Color.White else Color(0xFF101B2D)
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp)
                                ) {
                                    Text(option, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                        if (quizPicked != null) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                if (quizPicked == quiz.answer) "🎉 Tajjeb! (Correct!) Score: $quizScore"
                                else "🐾 Ma jimpurtax! (Never mind!) The answer is ${quiz.answer}. Score: $quizScore",
                                fontWeight = FontWeight.SemiBold,
                                color = if (quizPicked == quiz.answer) Color(0xFF2E7D32) else Color(0xFFC62828)
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { quizIndex++; quizPicked = null },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF58CC02)),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text("Next question ▶", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}
