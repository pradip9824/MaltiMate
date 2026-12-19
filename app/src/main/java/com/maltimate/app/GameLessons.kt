package com.maltimate.app

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.random.Random

// ---------- Content ----------

data class Vocab(val maltese: String, val pronunciation: String, val english: String, val emoji: String = "")

data class GameUnit(
    val id: String,
    val title: String,
    val subtitle: String,
    val color: Color,
    val emoji: String,
    val items: List<Vocab>
)

data class GameLesson(val id: String, val unit: GameUnit, val indexInUnit: Int, val title: String)

val gameUnits = listOf(
    GameUnit("greetings", "Greetings", "Say hello like a local", Color(0xFF58CC02), "👋", listOf(
        Vocab("Bonġu", "bon-joo", "Good morning"),
        Vocab("Bonswa", "bon-swa", "Good evening"),
        Vocab("Kif int?", "keef int", "How are you?"),
        Vocab("Jien tajjeb, grazzi", "yeen tay-yeb, grat-see", "I'm fine, thanks"),
        Vocab("Grazzi", "grat-see", "Thank you"),
        Vocab("Grazzi ħafna", "grat-see haf-na", "Thank you very much"),
        Vocab("Jekk jogħġbok", "yekk yo-jbok", "Please"),
        Vocab("Skużani", "skoo-za-nee", "Excuse me / sorry"),
        Vocab("Saħħa", "sah-ha", "Goodbye"),
        Vocab("Iva", "ee-va", "Yes"),
        Vocab("Le", "leh", "No")
    )),
    GameUnit("cafe", "Café & Food", "Order with confidence", Color(0xFFFF9600), "☕", listOf(
        Vocab("Nixtieq kafè, jekk jogħġbok", "nish-tee-eh ka-feh, yekk yo-jbok", "I'd like a coffee, please"),
        Vocab("Ilma", "il-ma", "Water"),
        Vocab("Tè", "teh", "Tea"),
        Vocab("Ħobż", "hobs", "Bread"),
        Vocab("Il-kont, jekk jogħġbok", "il-kont, yekk yo-jbok", "The bill, please"),
        Vocab("Bil-ħalib", "bil-ha-leeb", "With milk"),
        Vocab("Mingħajr zokkor", "min-ayr zok-kor", "Without sugar"),
        Vocab("Xi ħaġa oħra?", "shee ha-ja oh-ra", "Anything else?"),
        Vocab("Tajjeb ħafna", "tay-yeb haf-na", "Very good"),
        Vocab("Kemm jiswa?", "kemm yis-wa", "How much does it cost?"),
        Vocab("Kafè", "ka-feh", "Coffee", "☕"),
        Vocab("Ħalib", "ha-leeb", "Milk", "🥛"),
        Vocab("Ġobon", "jo-bon", "Cheese", "🧀"),
        Vocab("Meraq", "me-raq", "Juice", "🧃"),
        Vocab("Bajda", "bay-da", "Egg", "🥚"),
        Vocab("Tuffieħa", "toof-fee-ha", "Apple", "🍎")
    )),
    GameUnit("numbers", "Numbers", "Count from one to ten", Color(0xFF1CB0F6), "🔢", listOf(
        Vocab("Wieħed", "wee-hed", "One"),
        Vocab("Tnejn", "tneyn", "Two"),
        Vocab("Tlieta", "tree-ta", "Three"),
        Vocab("Erbgħa", "erb-a", "Four"),
        Vocab("Ħamsa", "ham-sa", "Five"),
        Vocab("Sitta", "sit-ta", "Six"),
        Vocab("Sebgħa", "seb-a", "Seven"),
        Vocab("Tmienja", "tmee-nya", "Eight"),
        Vocab("Disgħa", "dis-a", "Nine"),
        Vocab("Għaxra", "ash-ra", "Ten")
    )),
    GameUnit("bus", "Bus & Transport", "Get around Malta", Color(0xFFCE82FF), "🚌", listOf(
        Vocab("Biljett wieħed, jekk jogħġbok", "bil-yett wee-hed, yekk yo-jbok", "One ticket, please"),
        Vocab("Fejn hi l-waqfa tal-karozza?", "feyn ee l-waq-fa tal-ka-rotz-za", "Where is the bus stop?"),
        Vocab("Din il-karozza tmur il-Belt?", "deen il-ka-rotz-za tmoor il-belt", "Does this bus go to Valletta?"),
        Vocab("Waqqaf hawn, jekk jogħġbok", "waq-qaf awn, yekk yo-jbok", "Stop here, please"),
        Vocab("Għall-Belt Valletta", "all-belt val-let-ta", "To Valletta"),
        Vocab("Ix-xellug", "ish-shel-loog", "Left"),
        Vocab("Il-lemin", "il-le-meen", "Right"),
        Vocab("Qrib", "qreeb", "Near"),
        Vocab("Bogħod", "bo-od", "Far"),
        Vocab("Fejn trid tmur?", "feyn treed tmoor", "Where do you want to go?")
    )),
    GameUnit("work", "Work", "Useful words on the job", Color(0xFFFF4B4B), "🧹", listOf(
        Vocab("Xogħol", "sho-ghol", "Work"),
        Vocab("Lest", "lest", "Done / ready"),
        Vocab("Mhux lest għadu", "moosh lest aa-doo", "Not ready yet"),
        Vocab("Għandi bżonn l-għajnuna", "an-dee bzonn l-ayn-oo-na", "I need help"),
        Vocab("Il-kamra", "il-kam-ra", "The room"),
        Vocab("Il-kċina", "il-kchee-na", "The kitchen"),
        Vocab("It-tojlit", "it-toy-lit", "The toilet"),
        Vocab("Illum", "il-loom", "Today"),
        Vocab("Għada", "aa-da", "Tomorrow"),
        Vocab("Naddaf, jekk jogħġbok", "nad-daf, yekk yo-jbok", "Clean, please")
    )),
    GameUnit("shopping", "Shopping", "Buy and bargain", Color(0xFF00C2A8), "🛍️", listOf(
        Vocab("Kemm jiswa dan?", "kemm yis-wa daan", "How much does this cost?"),
        Vocab("Għali wisq", "aa-lee wisq", "Too expensive"),
        Vocab("Irħas, jekk jogħġbok", "ir-has, yekk yo-jbok", "Cheaper, please"),
        Vocab("Nixtieq nixtri dan", "nish-tee-eh nish-tree daan", "I'd like to buy this"),
        Vocab("Il-ħanut", "il-ha-noot", "The shop"),
        Vocab("Flus", "flooss", "Money"),
        Vocab("Borża", "bor-za", "Bag"),
        Vocab("Ftit", "fteet", "A little"),
        Vocab("Ħafna", "haf-na", "A lot"),
        Vocab("Karta", "kar-ta", "Card")
    )),
    GameUnit("family", "Family & People", "Talk about your family", Color(0xFFFF6B9D), "👨‍👩‍👧", listOf(
        Vocab("Il-familja", "il-fa-meel-ya", "The family"),
        Vocab("L-omm", "l-omm", "Mother"),
        Vocab("Il-missier", "il-mis-seer", "Father"),
        Vocab("Il-ħu", "il-hoo", "Brother"),
        Vocab("L-oħt", "l-oht", "Sister"),
        Vocab("L-iben", "l-ee-ben", "Son"),
        Vocab("Il-bint", "il-bint", "Daughter"),
        Vocab("Ħabib", "ha-beeb", "Friend (male)"),
        Vocab("Ħabiba", "ha-bee-ba", "Friend (female)"),
        Vocab("Ir-raġel", "ir-ra-jel", "The man / husband"),
        Vocab("Il-mara", "il-ma-ra", "The woman / wife"),
        Vocab("It-tifel", "it-tee-fel", "The boy"),
        Vocab("It-tifla", "it-teef-la", "The girl"),
        Vocab("Din hi l-familja tiegħi", "deen ee l-fa-meel-ya tee-ay", "This is my family")
    )),
    GameUnit("time", "Time & Days", "Today, tomorrow, Monday…", Color(0xFF6C5CE7), "🕐", listOf(
        Vocab("Illum", "il-loom", "Today"),
        Vocab("Għada", "aa-da", "Tomorrow"),
        Vocab("Ilbieraħ", "il-bee-rah", "Yesterday"),
        Vocab("Issa", "is-sa", "Now"),
        Vocab("Filgħodu", "fil-oo-doo", "In the morning"),
        Vocab("Filgħaxija", "fil-aa-shee-ya", "In the evening"),
        Vocab("Billejl", "bil-leyl", "At night"),
        Vocab("X'ħin hu?", "sh-heen oo", "What time is it?"),
        Vocab("Siegħa", "see-a", "An hour / one o'clock"),
        Vocab("It-Tnejn", "it-tneyn", "Monday"),
        Vocab("It-Tlieta", "it-tree-ta", "Tuesday"),
        Vocab("L-Erbgħa", "l-erb-a", "Wednesday"),
        Vocab("Il-Ħamis", "il-ha-mees", "Thursday"),
        Vocab("Il-Ġimgħa", "il-jeem-a", "Friday"),
        Vocab("Is-Sibt", "is-sibt", "Saturday"),
        Vocab("Il-Ħadd", "il-hadd", "Sunday")
    )),
    GameUnit("weather", "Weather", "Sun, rain and the sea", Color(0xFF2D9CDB), "🌤️", listOf(
        Vocab("It-temp", "it-temp", "The weather"),
        Vocab("Ix-xemx", "ish-shemsh", "The sun"),
        Vocab("Ix-xita", "ish-shee-ta", "The rain"),
        Vocab("Ir-riħ", "ir-reeh", "The wind"),
        Vocab("Is-sħana", "is-ha-na", "The heat"),
        Vocab("Il-kesħa", "il-kes-ha", "The cold"),
        Vocab("Is-sħab", "is-haab", "The clouds"),
        Vocab("Il-baħar", "il-ba-har", "The sea"),
        Vocab("Is-sajf", "is-sayf", "Summer"),
        Vocab("Ix-xitwa", "ish-sheet-wa", "Winter"),
        Vocab("Illum it-temp sabiħ", "il-loom it-temp sa-beeh", "Today the weather is nice"),
        Vocab("Qed tagħmel ix-xita", "ed ta-mel ish-shee-ta", "It's raining"),
        Vocab("Hemm ix-xemx", "emm ish-shemsh", "It's sunny")
    )),
    GameUnit("directions", "Directions & Places", "Find your way around", Color(0xFF8D6E63), "🧭", listOf(
        Vocab("Fejn?", "feyn", "Where?"),
        Vocab("Hawn", "awn", "Here"),
        Vocab("Hemm", "emm", "There"),
        Vocab("Ix-xellug", "ish-shel-loog", "Left"),
        Vocab("Il-lemin", "il-le-meen", "Right"),
        Vocab("Dritt", "dritt", "Straight ahead"),
        Vocab("Qrib", "qreeb", "Near"),
        Vocab("Bogħod", "bo-od", "Far"),
        Vocab("It-triq", "it-treeq", "The street / road"),
        Vocab("Il-pjazza", "il-pyatz-za", "The square"),
        Vocab("Il-knisja", "il-knee-sya", "The church"),
        Vocab("L-ispiżerija", "lis-pee-ze-ree-ya", "The pharmacy"),
        Vocab("L-isptar", "lis-ptar", "The hospital"),
        Vocab("L-ajruport", "lay-roo-port", "The airport"),
        Vocab("Fejn hi l-ispiżerija?", "feyn ee lis-pee-ze-ree-ya", "Where is the pharmacy?")
    )),
    GameUnit("doctor", "Doctor & Health", "Say how you feel", Color(0xFFC0392B), "🩺", listOf(
        Vocab("It-tabib", "it-ta-beeb", "The doctor"),
        Vocab("Uġigħ", "oo-jeeh", "Pain"),
        Vocab("Ir-ras", "ir-raas", "The head"),
        Vocab("L-istonku", "lis-ton-koo", "The stomach"),
        Vocab("Id-deni", "id-de-nee", "Fever"),
        Vocab("Il-mediċina", "il-me-dee-chee-na", "Medicine"),
        Vocab("Inħossni marid", "in-hoss-nee ma-reed", "I feel sick"),
        Vocab("Għandi bżonn tabib", "an-dee bzonn ta-beeb", "I need a doctor"),
        Vocab("Għandi uġigħ ta' ras", "an-dee oo-jeeh ta raas", "I have a headache"),
        Vocab("L-emerġenza", "le-mer-jen-tsa", "Emergency"),
        Vocab("Aħjar", "ah-yar", "Better"),
        Vocab("Fejn hu l-isptar?", "feyn oo lis-ptar", "Where is the hospital?")
    )),
    GameUnit("feelings", "Feelings & Daily Life", "Your day in Maltese", Color(0xFF9B59B6), "😊", listOf(
        Vocab("Ferħan", "fer-haan", "Happy"),
        Vocab("Kuntent", "koon-tent", "Content / pleased"),
        Vocab("Għajjien", "ay-yeen", "Tired"),
        Vocab("Bil-ġuħ", "bil-jooh", "Hungry"),
        Vocab("Bil-għatx", "bil-aatsh", "Thirsty"),
        Vocab("Imdejjaq", "im-dey-yaq", "Sad"),
        Vocab("Inqum kmieni", "in-qoom kmee-nee", "I wake up early"),
        Vocab("Norqod", "nor-qod", "I sleep"),
        Vocab("Naħdem", "nah-dem", "I work"),
        Vocab("Nistrieħ", "nis-treeh", "I rest"),
        Vocab("Niekol", "nee-kol", "I eat"),
        Vocab("Nixrob", "nish-rob", "I drink"),
        Vocab("Kif tħossok?", "keef thoss-ok", "How do you feel?")
    )),
    GameUnit("normalday", "Normal Day", "Talk about your everyday life", Color(0xFFF39C12), "☀️", listOf(
        Vocab("Bonġu, kif raqadt?", "bon-joo, keef ra-qadt", "Good morning, how did you sleep?"),
        Vocab("Inqum fis-sitta", "in-qoom fis-sit-ta", "I wake up at six"),
        Vocab("Nixrob kafè", "nish-rob ka-feh", "I have coffee"),
        Vocab("Sejjer għax-xogħol", "sey-yer ash-sho-ghol", "I'm going to work"),
        Vocab("X'għamilt illum?", "sh'a-milt il-loom", "What did you do today?"),
        Vocab("Kilt?", "kilt", "Did you eat?"),
        Vocab("Għajjien ħafna", "ay-yeen haf-na", "Very tired"),
        Vocab("Sejjer id-dar", "sey-yer id-daar", "I'm going home"),
        Vocab("Nara t-televiżjoni", "na-ra t-te-le-viz-yo-nee", "I watch TV"),
        Vocab("Il-lejl it-tajjeb", "il-leyl it-tay-yeb", "Good night"),
        Vocab("Narak għada", "na-rak aa-da", "See you tomorrow"),
        Vocab("Kif kien il-jum tiegħek?", "keef keen il-yoom tee-ek", "How was your day?"),
        Vocab("Kollox sew", "kol-losh sew", "All good"),
        Vocab("Ma tantx", "ma tantsh", "Not really")
    ))
)


// Emoji pictures for the "Select the correct image" exercise, keyed by
// the Maltese text. Items with no sensible picture simply have no
// entry and are not used for that exercise type.
private val vocabEmoji: Map<String, String> = mapOf(
    // Greetings
    "Bonġu" to "🌅", "Bonswa" to "🌆", "Kif int?" to "👋",
    "Jien tajjeb, grazzi" to "👍", "Grazzi" to "🙏", "Grazzi ħafna" to "💐",
    "Jekk jogħġbok" to "🥺", "Skużani" to "🙇", "Saħħa" to "👋",
    "Iva" to "✅", "Le" to "❌",
    // Café & Food
    "Nixtieq kafè, jekk jogħġbok" to "☕", "Ilma" to "💧", "Tè" to "🍵",
    "Ħobż" to "🍞", "Il-kont, jekk jogħġbok" to "🧾", "Bil-ħalib" to "🥛",
    "Mingħajr zokkor" to "🍬", "Xi ħaġa oħra?" to "❓", "Tajjeb ħafna" to "😋",
    "Kemm jiswa?" to "💰",
    // Numbers
    "Wieħed" to "1️⃣", "Tnejn" to "2️⃣", "Tlieta" to "3️⃣", "Erbgħa" to "4️⃣",
    "Ħamsa" to "5️⃣", "Sitta" to "6️⃣", "Sebgħa" to "7️⃣", "Tmienja" to "8️⃣",
    "Disgħa" to "9️⃣", "Għaxra" to "🔟",
    // Bus & Transport
    "Biljett wieħed, jekk jogħġbok" to "🎫",
    "Fejn hi l-waqfa tal-karozza?" to "🚏",
    "Din il-karozza tmur il-Belt?" to "🚌", "Waqqaf hawn, jekk jogħġbok" to "🛑",
    "Għall-Belt Valletta" to "🏛️", "Ix-xellug" to "⬅️", "Il-lemin" to "➡️",
    "Qrib" to "📍", "Bogħod" to "🗺️", "Fejn trid tmur?" to "🧭",
    // Work
    "Xogħol" to "💼", "Lest" to "✅", "Mhux lest għadu" to "⏳",
    "Għandi bżonn l-għajnuna" to "🆘", "Il-kamra" to "🚪", "Il-kċina" to "🍳",
    "It-tojlit" to "🚻", "Illum" to "📅", "Għada" to "🌅",
    "Naddaf, jekk jogħġbok" to "🧹",
    // Shopping
    "Kemm jiswa dan?" to "💰", "Għali wisq" to "💸", "Irħas, jekk jogħġbok" to "🏷️",
    "Nixtieq nixtri dan" to "🛒", "Il-ħanut" to "🏪", "Flus" to "💵",
    "Borża" to "🛍️", "Ftit" to "🤏", "Ħafna" to "📦", "Karta" to "💳",
    // Family & People
    "Il-familja" to "👨‍👩‍👧", "L-omm" to "👩", "Il-missier" to "👨",
    "Il-ħu" to "👦", "L-oħt" to "👧", "L-iben" to "🧒", "Il-bint" to "👶",
    "Ħabib" to "🤝", "Ħabiba" to "💛", "Ir-raġel" to "🧔", "Il-mara" to "👩‍🦰",
    "It-tifel" to "⚽", "It-tifla" to "🎀", "Din hi l-familja tiegħi" to "🏠",
    // Time & Days
    "Ilbieraħ" to "🌇", "Issa" to "⏰", "Filgħodu" to "🌄",
    "Filgħaxija" to "🌆", "Billejl" to "🌙", "X'ħin hu?" to "🕐",
    "Siegħa" to "⏳",
    // Weather
    "It-temp" to "🌤️", "Ix-xemx" to "☀️", "Ix-xita" to "🌧️", "Ir-riħ" to "🌬️",
    "Is-sħana" to "🥵", "Il-kesħa" to "🥶", "Is-sħab" to "☁️", "Il-baħar" to "🌊",
    "Is-sajf" to "🏖️", "Ix-xitwa" to "❄️", "Illum it-temp sabiħ" to "😎",
    "Qed tagħmel ix-xita" to "☔", "Hemm ix-xemx" to "🌞",
    // Directions & Places
    "Fejn?" to "❓", "Hawn" to "📍", "Hemm" to "👉", "Dritt" to "⬆️",
    "It-triq" to "🛣️", "Il-pjazza" to "⛲", "Il-knisja" to "⛪",
    "L-ispiżerija" to "💊", "L-isptar" to "🏥", "L-ajruport" to "✈️",
    "Fejn hi l-ispiżerija?" to "🏥",
    // Doctor & Health
    "It-tabib" to "🩺", "Uġigħ" to "🤕", "Ir-ras" to "🗣️", "L-istonku" to "🤢",
    "Id-deni" to "🌡️", "Il-mediċina" to "💊", "Inħossni marid" to "🤒",
    "Għandi bżonn tabib" to "🚑", "Għandi uġigħ ta' ras" to "🤯",
    "L-emerġenza" to "🚨", "Aħjar" to "💪", "Fejn hu l-isptar?" to "🏥",
    // Feelings & Daily Life
    "Ferħan" to "😀", "Kuntent" to "😌", "Għajjien" to "🥱", "Bil-ġuħ" to "🍽️",
    "Bil-għatx" to "🥤", "Imdejjaq" to "😢", "Inqum kmieni" to "⏰",
    "Norqod" to "😴", "Naħdem" to "💼", "Nistrieħ" to "🛋️", "Niekol" to "🍴",
    "Nixrob" to "🥛", "Kif tħossok?" to "💭",
    // Normal Day
    "Bonġu, kif raqadt?" to "🌅", "Inqum fis-sitta" to "⏰", "Nixrob kafè" to "☕",
    "Sejjer għax-xogħol" to "💼", "X'għamilt illum?" to "📅", "Kilt?" to "🍽️",
    "Għajjien ħafna" to "🥱", "Sejjer id-dar" to "🏠", "Nara t-televiżjoni" to "📺",
    "Il-lejl it-tajjeb" to "🌙", "Narak għada" to "👋",
    "Kif kien il-jum tiegħek?" to "☀️", "Kollox sew" to "👍", "Ma tantx" to "🤷"
)

/** Emoji picture for this item, or "" if it has no sensible picture. */
val Vocab.picture: String get() = emoji.ifBlank { vocabEmoji[maltese] ?: "" }

// Short sentence pairs for the "Translate this sentence" exercise,
// keyed by unit id. Fenku says one side in a speech bubble and the
// learner builds the other side from word chips.
data class SentencePair(val maltese: String, val english: String)

internal val unitSentences: Map<String, List<SentencePair>> = mapOf(
    "greetings" to listOf(
        SentencePair("Bonġu, kif int?", "Good morning, how are you?"),
        SentencePair("Jien tajjeb, grazzi", "I am fine, thanks"),
        SentencePair("Grazzi ħafna, ħabib", "Thank you very much, friend"),
        SentencePair("Saħħa, narak għada", "Goodbye, see you tomorrow")
    ),
    "cafe" to listOf(
        SentencePair("Nixtieq aktar kafè!", "I want more coffee!"),
        SentencePair("Il-kafè huwa sħun", "The coffee is hot"),
        SentencePair("Nixtieq ilma, jekk jogħġbok", "I would like water, please"),
        SentencePair("Il-ħalib huwa frisk", "The milk is fresh")
    ),
    "numbers" to listOf(
        SentencePair("Wieħed u tnejn jagħmlu tlieta", "One and two make three"),
        SentencePair("Għandi ħames tuffiħiet", "I have five apples"),
        SentencePair("Is-sitta hija numru", "Six is a number"),
        SentencePair("Għaxra hija l-aħħar numru", "Ten is the last number")
    ),
    "bus" to listOf(
        SentencePair("Fejn hi l-karozza tal-linja?", "Where is the bus?"),
        SentencePair("Din il-karozza tmur il-Belt?", "Does this bus go to Valletta?"),
        SentencePair("Nixtieq biljett wieħed", "I would like one ticket"),
        SentencePair("Waqqaf hawn, jekk jogħġbok", "Stop here, please")
    ),
    "work" to listOf(
        SentencePair("Il-kamra hija nadifa", "The room is clean"),
        SentencePair("Għandi bżonn l-għajnuna", "I need help"),
        SentencePair("Ix-xogħol lest", "The work is done"),
        SentencePair("Naddaf il-kċina, jekk jogħġbok", "Clean the kitchen, please")
    ),
    "shopping" to listOf(
        SentencePair("Kemm jiswa dan?", "How much does this cost?"),
        SentencePair("Dan għali wisq", "This is too expensive"),
        SentencePair("Nixtieq nixtri borża", "I would like to buy a bag"),
        SentencePair("Għandi ftit flus", "I have a little money")
    ),
    "family" to listOf(
        SentencePair("Din hi l-familja tiegħi", "This is my family"),
        SentencePair("L-omm tiegħi hija tajba", "My mother is kind"),
        SentencePair("Il-ħu tiegħi huwa twil", "My brother is tall"),
        SentencePair("It-tifla hija ferħana", "The girl is happy")
    ),
    "time" to listOf(
        SentencePair("Illum it-Tnejn", "Today is Monday"),
        SentencePair("Għada s-Sibt", "Tomorrow is Saturday"),
        SentencePair("X'ħin hu issa?", "What time is it now?"),
        SentencePair("Filgħodu nixrob kafè", "In the morning I drink coffee")
    ),
    "weather" to listOf(
        SentencePair("Illum it-temp sabiħ", "Today the weather is nice"),
        SentencePair("Qed tagħmel ix-xita", "It is raining"),
        SentencePair("Ix-xemx hija sħuna", "The sun is hot"),
        SentencePair("Il-baħar huwa kbir", "The sea is big")
    ),
    "directions" to listOf(
        SentencePair("Fejn hi l-ispiżerija?", "Where is the pharmacy?"),
        SentencePair("Il-knisja hija qrib", "The church is near"),
        SentencePair("Mur dritt, imbagħad ix-xellug", "Go straight, then left"),
        SentencePair("L-isptar huwa bogħod", "The hospital is far")
    ),
    "doctor" to listOf(
        SentencePair("Għandi bżonn tabib", "I need a doctor"),
        SentencePair("Inħossni marid illum", "I feel sick today"),
        SentencePair("Għandi uġigħ ta' ras", "I have a headache"),
        SentencePair("Il-mediċina hija hawn", "The medicine is here")
    ),
    "feelings" to listOf(
        SentencePair("Jien ferħan illum", "I am happy today"),
        SentencePair("Jien għajjien ħafna", "I am very tired"),
        SentencePair("Jien bil-ġuħ", "I am hungry"),
        SentencePair("Inqum kmieni kuljum", "I wake up early every day")
    ),
    "normalday" to listOf(
        SentencePair("Inqum fis-sitta", "I wake up at six"),
        SentencePair("Sejjer għax-xogħol issa", "I am going to work now"),
        SentencePair("Kif kien il-jum tiegħek?", "How was your day?"),
        SentencePair("Narak għada, ħabib", "See you tomorrow, friend")
    )
)

internal val gameLessons: List<GameLesson> = gameUnits.flatMap { unit ->
    (0..2).map { i ->
        GameLesson(
            id = "${unit.id}-${i + 1}",
            unit = unit,
            indexInUnit = i,
            title = when (i) { 0 -> "Basics"; 1 -> "More words"; else -> "Review & speak" }
        )
    }
}

/** Items a lesson draws from: first half, second half, then everything. */
internal fun itemsFor(lesson: GameLesson): List<Vocab> {
    val items = lesson.unit.items
    return when (lesson.indexInUnit) {
        0 -> items.take(6)
        1 -> items.drop(4)
        else -> items
    }
}

// ---------- Exercises ----------

private enum class ExerciseType { Meaning, Reverse, Listening, Match, Build, Speaking, Picture, Translate }

private data class Exercise(
    val uid: String,
    val type: ExerciseType,
    val item: Vocab,
    val options: List<String> = emptyList(),
    val matchItems: List<Vocab> = emptyList(),
    val pictureOptions: List<Vocab> = emptyList(),
    val sentence: SentencePair? = null,
    val translateToEnglish: Boolean = true,
    val chips: List<String> = emptyList(),
    val requeued: Boolean = false
)

private fun generateExercises(lesson: GameLesson, includeSpeaking: Boolean, seed: Long): List<Exercise> {
    val random = Random(seed)
    val pool = itemsFor(lesson)
    val all = lesson.unit.items
    fun distractors(item: Vocab, pick: (Vocab) -> String): List<String> =
        all.filter { it != item }.map(pick).distinct().shuffled(random).take(3)
    fun options(item: Vocab, pick: (Vocab) -> String): List<String> =
        (distractors(item, pick) + pick(item)).shuffled(random)

    val shuffled = pool.shuffled(random)
    fun itemAt(i: Int) = shuffled[i % shuffled.size]
    val multiWord = pool.filter { it.maltese.trim().trimEnd('?', '!').split(" ").size >= 3 }
    val buildItem = multiWord.randomOrNull(random) ?: itemAt(4)

    // Picture exercise: an item with an emoji picture, plus three
    // picture cards with different pictures and labels.
    val picturePool = pool.filter { it.picture.isNotBlank() }
        .ifEmpty { all.filter { it.picture.isNotBlank() } }
    val pictureItem = picturePool.randomOrNull(random) ?: itemAt(0)
    val pictureDistractors = (all + gameUnits.flatMap { it.items })
        .filter {
            it.picture.isNotBlank() && it.picture != pictureItem.picture &&
                !it.english.equals(pictureItem.english, ignoreCase = true)
        }
        .distinctBy { it.picture }
        .shuffled(random).take(3)
    val pictureOptions = (pictureDistractors + pictureItem).shuffled(random)

    // Translate exercise: Fenku says a short sentence, the learner
    // builds the translation from word chips (+ 2 distractor words).
    val sentences = unitSentences[lesson.unit.id].orEmpty()
    val sentence = sentences.randomOrNull(random)
    val toEnglish = random.nextBoolean()
    val targetWords = sentence?.let {
        (if (toEnglish) it.english else it.maltese).split(" ").filter { w -> w.isNotBlank() }
    }.orEmpty()
    val chipDistractors = sentences
        .filter { it != sentence }
        .flatMap { (if (toEnglish) it.english else it.maltese).split(" ") }
        .map { it.trim(',', '.', '?', '!') }
        .filter { w ->
            w.length > 2 && targetWords.none { t ->
                t.trim(',', '.', '?', '!').equals(w, ignoreCase = true)
            }
        }
        .distinct().shuffled(random).take(2)
    val chips = (targetWords + chipDistractors).shuffled(random)

    // ~10 exercises, always including one picture and one translate
    // (where the unit has the content for them).
    val types = mutableListOf(
        ExerciseType.Meaning, ExerciseType.Reverse, ExerciseType.Listening,
        ExerciseType.Match, ExerciseType.Build,
        if (includeSpeaking) ExerciseType.Speaking else ExerciseType.Meaning,
        ExerciseType.Picture,
        if (sentence != null) ExerciseType.Translate else ExerciseType.Reverse,
        ExerciseType.Reverse, ExerciseType.Listening
    ).shuffled(random)

    return types.mapIndexed { i, type ->
        val item = when (type) {
            ExerciseType.Build -> buildItem
            ExerciseType.Picture -> pictureItem
            ExerciseType.Translate -> sentence?.let { Vocab(it.maltese, "", it.english) } ?: itemAt(i)
            else -> itemAt(i)
        }
        Exercise(
            uid = "${lesson.id}-$seed-$i",
            type = type,
            item = item,
            options = when (type) {
                ExerciseType.Meaning, ExerciseType.Listening -> options(item) { it.english }
                ExerciseType.Reverse -> options(item) { it.maltese }
                else -> emptyList()
            },
            matchItems = if (type == ExerciseType.Match) pool.shuffled(random).take(4) else emptyList(),
            pictureOptions = if (type == ExerciseType.Picture) pictureOptions else emptyList(),
            sentence = if (type == ExerciseType.Translate) sentence else null,
            translateToEnglish = toEnglish,
            chips = if (type == ExerciseType.Translate) chips else emptyList()
        )
    }
}

private fun normalizeSpeech(text: String): String {
    val map = mapOf('ċ' to 'c', 'ġ' to 'g', 'ħ' to 'h', 'ż' to 'z', 'à' to 'a', 'è' to 'e', 'ì' to 'i', 'ò' to 'o', 'ù' to 'u')
    return text.lowercase().map { map[it] ?: it }.joinToString("")
        .replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
}

private fun similarity(a: String, b: String): Double {
    if (a.isEmpty() || b.isEmpty()) return 0.0
    val dp = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in 0..a.length) dp[i][0] = i
    for (j in 0..b.length) dp[0][j] = j
    for (i in 1..a.length) for (j in 1..b.length) {
        dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
    }
    return 1.0 - dp[a.length][b.length].toDouble() / max(a.length, b.length)
}

// ---------- Path screen ----------

@Composable
fun GameLessonsScreen(
    endpoint: String,
    speak: (List<SpeakSegment>, () -> Unit) -> Unit,
    stopSpeaking: () -> Unit,
    xp: Int,
    streak: Int,
    completedIds: Set<String>,
    onLessonComplete: (String, Int) -> Unit,
    onGames: () -> Unit = {},
    phrasebook: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeLesson by remember { mutableStateOf<GameLesson?>(null) }
    var learnLesson by remember { mutableStateOf<GameLesson?>(null) }
    var showGuidebook by remember { mutableStateOf(false) }
    var guideUnit by remember { mutableStateOf<GameUnit?>(null) }
    var showAlphabet by remember { mutableStateOf(false) }
    var showPhrasebook by remember { mutableStateOf(false) }
    var attemptSeed by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val currentId = gameLessons.firstOrNull { it.id !in completedIds }?.id

    // Learn first: tapping a lesson opens its teaching screen, then
    // "Start exercises" begins the lesson player.
    val learning = learnLesson
    if (learning != null) {
        BackHandler { stopSpeaking(); learnLesson = null }
        LearnScreen(
            unit = learning.unit,
            lesson = learning,
            speak = speak,
            stopSpeaking = stopSpeaking,
            onStartExercises = {
                attemptSeed = System.currentTimeMillis()
                activeLesson = learning
                learnLesson = null
            },
            onPractice = null,
            onBack = { learnLesson = null },
            modifier = modifier
        )
        return
    }

    if (showAlphabet) {
        // Back to guidebook if opened from there, else to the path
        // (showGuidebook still holds that state underneath).
        BackHandler { stopSpeaking(); showAlphabet = false }
        AlphabetScreen(
            speak = speak,
            stopSpeaking = stopSpeaking,
            onBack = { showAlphabet = false },
            modifier = modifier
        )
        return
    }

    val guide = guideUnit
    if (guide != null) {
        BackHandler { stopSpeaking(); guideUnit = null }
        val unitLessons = gameLessons.filter { it.unit.id == guide.id }
        val practiceLesson = unitLessons.firstOrNull { it.id == currentId }
            ?: unitLessons.firstOrNull { it.id in completedIds }
        LearnScreen(
            unit = guide,
            lesson = null,
            speak = speak,
            stopSpeaking = stopSpeaking,
            onStartExercises = null,
            onPractice = practiceLesson?.let { lesson ->
                {
                    guideUnit = null
                    showGuidebook = false
                    learnLesson = lesson
                }
            },
            onBack = { guideUnit = null },
            modifier = modifier
        )
        return
    }

    if (showGuidebook) {
        BackHandler { showGuidebook = false }
        GuidebookScreen(
            onUnit = { guideUnit = it },
            onAlphabet = { showAlphabet = true },
            onBack = { showGuidebook = false },
            modifier = modifier
        )
        return
    }

    val active = activeLesson
    if (active != null) {
        BackHandler { stopSpeaking(); activeLesson = null }
        LessonPlayer(
            lesson = active,
            endpoint = endpoint,
            speak = speak,
            stopSpeaking = stopSpeaking,
            seed = attemptSeed,
            isReplay = active.id in completedIds,
            onComplete = { earned -> onLessonComplete(active.id, earned) },
            onExit = { activeLesson = null },
            modifier = modifier
        )
        return
    }

    if (showPhrasebook) {
        BackHandler { showPhrasebook = false }
        Column(modifier.fillMaxSize()) {
            Row(Modifier.padding(start = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showPhrasebook = false }) { Icon(Icons.Default.ArrowBack, contentDescription = "Back to lesson path") }
                Text("Phrasebook", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.weight(1f)) { phrasebook() }
        }
        return
    }

    // With 36 lessons the path is long: open scrolled to the current
    // lesson. Item layout: header, then per unit a header + 3 lessons.
    val pathState = rememberLazyListState()
    LaunchedEffect(currentId) {
        val current = gameLessons.firstOrNull { it.id == currentId } ?: return@LaunchedEffect
        val unitIndex = gameUnits.indexOfFirst { it.id == current.unit.id }
        val itemIndex = 1 + unitIndex * 4 + 1 + current.indexInUnit
        if (itemIndex > 2) pathState.scrollToItem(max(0, itemIndex - 1))
    }
    Column(modifier.fillMaxSize()) {
        // Top stats bar
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = Color(0xFFFF9600))
                Spacer(Modifier.width(4.dp))
                Text("$streak", fontWeight = FontWeight.Bold, color = Color(0xFFFF9600))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFC800))
                Spacer(Modifier.width(4.dp))
                Text("$xp XP", fontWeight = FontWeight.Bold, color = Color(0xFFB8860B))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Favorite, contentDescription = null, tint = Color(0xFFFF4B4B))
                Spacer(Modifier.width(4.dp))
                Text("5", fontWeight = FontWeight.Bold, color = Color(0xFFFF4B4B))
            }
        }
        LazyColumn(
            state = pathState,
            modifier = Modifier.weight(1f).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                Text("Learn Maltese", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Finish a lesson to unlock the next. Earn XP, keep your streak!", color = Color.Gray)
                Spacer(Modifier.height(10.dp))
                FenkuSpeech("Ejja! 🐾 (Let's go — your next lesson is waiting!)", Modifier.fillMaxWidth(), fenkuSize = 72.dp)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onGames,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7B4BA6))
                ) {
                    Text("🎮  Mini-games — Lightning, Memory & Falling Words", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showGuidebook = true },
                        modifier = Modifier.weight(1f).height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1CB0F6))
                    ) {
                        Text("📖  Learn", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { showAlphabet = true },
                        modifier = Modifier.weight(1f).height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF101B2D))
                    ) {
                        Text("🔤  Alphabet", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            for (unit in gameUnits) {
                item(key = "unit-${unit.id}") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = unit.color),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(unit.emoji, style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(unit.title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(unit.subtitle, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                val unitLessons = gameLessons.filter { it.unit.id == unit.id }
                items(unitLessons, key = { it.id }) { lesson ->
                    val globalIndex = gameLessons.indexOf(lesson)
                    val completed = lesson.id in completedIds
                    val isCurrent = lesson.id == currentId
                    val locked = !completed && !isCurrent
                    val offset = listOf(0, 72, 144, 72)[globalIndex % 4]
                    Row(
                        Modifier.fillMaxWidth().padding(start = offset.dp, top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PathNode(
                            lesson = lesson,
                            completed = completed,
                            isCurrent = isCurrent,
                            locked = locked,
                            onClick = {
                                // Learn first, then exercises.
                                if (!locked) learnLesson = lesson
                            }
                        )
                        Spacer(Modifier.width(14.dp))
                        if (isCurrent) {
                            FenkuImage(size = 56.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Column {
                            Text(
                                lesson.title,
                                fontWeight = FontWeight.Bold,
                                color = if (locked) Color.Gray else Color(0xFF101B2D)
                            )
                            Text(
                                when {
                                    completed -> "Completed · tap to practise"
                                    isCurrent -> "Your next lesson"
                                    else -> "Locked"
                                },
                                color = Color.Gray,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(18.dp))
                OutlinedButton(onClick = { showPhrasebook = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.MenuBook, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open phrasebook (20 phrase lessons)")
                }
            }
        }
    }
}

@Composable
private fun PathNode(lesson: GameLesson, completed: Boolean, isCurrent: Boolean, locked: Boolean, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulse by transition.animateFloat(
        initialValue = 1f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "pulseScale"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (isCurrent) {
            Surface(color = Color.White, shape = RoundedCornerShape(10.dp), shadowElevation = 3.dp) {
                Text(
                    "START", color = lesson.unit.color, fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
        }
        Box(
            Modifier.size(72.dp)
                .scale(if (isCurrent) pulse else 1f)
                .background(if (locked) Color(0xFFE5E5E5) else lesson.unit.color, CircleShape)
                .border(4.dp, if (locked) Color(0xFFD0D0D0) else lesson.unit.color.copy(alpha = 0.45f), CircleShape)
                .clickable(enabled = !locked) { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                when {
                    completed -> Icons.Default.Check
                    locked -> Icons.Default.Lock
                    else -> Icons.Default.Star
                },
                contentDescription = lesson.title,
                tint = if (locked) Color.Gray else Color.White,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}

// ---------- Lesson player ----------

private data class Feedback(val correct: Boolean, val title: String, val detail: String)

@Composable
private fun LessonPlayer(
    lesson: GameLesson,
    endpoint: String,
    speak: (List<SpeakSegment>, () -> Unit) -> Unit,
    stopSpeaking: () -> Unit,
    seed: Long,
    isReplay: Boolean,
    onComplete: (Int) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val queue = remember {
        mutableStateListOf<Exercise>().apply {
            addAll(generateExercises(lesson, endpoint.isNotBlank(), seed))
        }
    }
    val initialCount = remember { queue.size }
    var index by remember { mutableIntStateOf(0) }
    var hearts by remember { mutableIntStateOf(5) }
    var correctFirstTry by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf<Feedback?>(null) }
    var outOfHearts by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var elapsed by remember { mutableIntStateOf(0) }
    var awarded by remember { mutableStateOf(false) }
    // Check action registered by exercises that need one (picture,
    // translate, build). It lives in the fixed bottom bar so it can
    // never be pushed below the fold by tall exercise content.
    // Keyed by exercise uid so a stale registration is never used.
    var checkUid by remember { mutableStateOf<String?>(null) }
    var checkEnabled by remember { mutableStateOf(false) }
    var checkAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val tones = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 60) }
    val currentSpeak by rememberUpdatedState(speak)
    val currentStop by rememberUpdatedState(stopSpeaking)

    DisposableEffect(Unit) {
        onDispose {
            currentStop()
            tones.release()
        }
    }
    LaunchedEffect(finished, outOfHearts) {
        while (!finished && !outOfHearts) {
            delay(1000)
            elapsed++
        }
    }

    fun answer(exercise: Exercise, correct: Boolean, correctAnswer: String, note: String = "") {
        if (feedback != null) return
        if (exercise.type == ExerciseType.Speaking && !note.startsWith("Skipped")) {
            val prefs = context.getSharedPreferences("maltimate", 0)
            bumpCounter(prefs, "ach_speaking_done")
        }
        if (correct) {
            if (!exercise.requeued) correctFirstTry++
            tones.startTone(ToneGenerator.TONE_PROP_ACK, 150)
            feedback = Feedback(true, listOf("Tajjeb ħafna!", "Correct!", "Prosit!").random(), note)
        } else {
            hearts--
            tones.startTone(ToneGenerator.TONE_PROP_NACK, 250)
            feedback = Feedback(false, "Not quite", "Correct answer: $correctAnswer" + if (note.isNotBlank()) "\n$note" else "")
            if (!exercise.requeued && hearts > 0) {
                queue.add(exercise.copy(uid = exercise.uid + "-retry", requeued = true))
            }
        }
    }

    fun continueLesson() {
        feedback = null
        if (hearts <= 0) {
            outOfHearts = true
            return
        }
        index++
        if (index >= queue.size) finished = true
    }

    val xpEarned = remember(finished) {
        if (!finished) 0 else {
            val full = correctFirstTry * 10 + 20
            if (isReplay) full / 2 else full
        }
    }
    LaunchedEffect(finished) {
        if (finished && !awarded) {
            awarded = true
            if (hearts == 5 && correctFirstTry >= initialCount) {
                val prefs = context.getSharedPreferences("maltimate", 0)
                bumpCounter(prefs, "ach_perfect_lessons")
            }
            onComplete(xpEarned)
        }
    }

    Column(modifier.fillMaxSize().background(Color.White).padding(18.dp)) {
        // Header: quit, progress, hearts
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(onClick = { currentStop(); onExit() }) {
                Icon(Icons.Default.Close, contentDescription = "Quit lesson", tint = Color.Gray)
            }
            LinearProgressIndicator(
                progress = { if (queue.isEmpty()) 0f else index.toFloat() / queue.size },
                modifier = Modifier.weight(1f).height(14.dp),
                color = Color(0xFF58CC02),
                trackColor = Color(0xFFE5E5E5)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Favorite, contentDescription = null, tint = Color(0xFFFF4B4B))
                Spacer(Modifier.width(4.dp))
                Text("$hearts", fontWeight = FontWeight.Bold, color = Color(0xFFFF4B4B))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "${lesson.unit.emoji} ${lesson.unit.title} · ${lesson.title}",
            color = Color.Gray, style = MaterialTheme.typography.labelLarge
        )
        Spacer(Modifier.height(16.dp))

        when {
            outOfHearts -> {
                Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    FenkuImage(size = 130.dp, bounce = false)
                    Spacer(Modifier.height(12.dp))
                    Text("Out of hearts!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Fenku says: \"Ma jimpurtax!\" (No problem!) Mistakes are how we learn. Try the lesson again when you're ready.",
                        color = Color.Gray, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = { currentStop(); onExit() },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF58CC02))
                    ) { Text("Back to path", fontWeight = FontWeight.Bold) }
                }
            }
            finished -> {
                val accuracy = if (initialCount == 0) 100 else correctFirstTry * 100 / initialCount
                Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    FenkuImage(size = 150.dp, celebrate = true)
                    Spacer(Modifier.height(12.dp))
                    Text("Lesson complete!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color(0xFF58CC02))
                    Text("Fenku is proud of you — \"Prosit!\" 🎉", color = Color.Gray)
                    Spacer(Modifier.height(24.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        EndStat("XP earned", "+$xpEarned", Color(0xFFFFC800), Modifier.weight(1f))
                        EndStat("Accuracy", "$accuracy%", Color(0xFF1CB0F6), Modifier.weight(1f))
                        EndStat("Time", "%d:%02d".format(elapsed / 60, elapsed % 60), Color(0xFFCE82FF), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = { currentStop(); onExit() },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF58CC02))
                    ) { Text("Continue", fontWeight = FontWeight.Bold) }
                }
            }
            else -> {
                val exercise = queue.getOrNull(index)
                if (exercise != null) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        key(exercise.uid) {
                            Column(
                                Modifier.fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = 12.dp)
                            ) {
                                ExerciseView(
                                    exercise = exercise,
                                    endpoint = endpoint,
                                    speak = currentSpeak,
                                    stopSpeaking = currentStop,
                                    enabled = feedback == null,
                                    onAnswer = { correct, correctAnswer, note ->
                                        answer(exercise, correct, correctAnswer, note)
                                    },
                                    onCheckReady = { enabledNow, action ->
                                        checkUid = exercise.uid
                                        checkEnabled = enabledNow
                                        checkAction = action
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fixed bottom action bar: feedback after checking, otherwise
        // the Check button for exercises that need one. Always visible
        // above the tab bar, never below the fold.
        val currentExercise = queue.getOrNull(index)
        if (feedback == null && !finished && !outOfHearts &&
            currentExercise != null && checkUid == currentExercise.uid && checkAction != null
        ) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { checkAction?.invoke() },
                enabled = checkEnabled,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF58CC02))
            ) { Text("Check", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        }

        feedback?.let { fb ->
            Spacer(Modifier.height(10.dp))
            Surface(
                color = if (fb.correct) Color(0xFFD7FFB8) else Color(0xFFFFDFE0),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (fb.correct) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = null,
                            tint = if (fb.correct) Color(0xFF58A700) else Color(0xFFEA2B2B)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            fb.title, fontWeight = FontWeight.ExtraBold,
                            color = if (fb.correct) Color(0xFF58A700) else Color(0xFFEA2B2B),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (fb.detail.isNotBlank()) {
                        Text(fb.detail, color = if (fb.correct) Color(0xFF58A700) else Color(0xFFEA2B2B))
                    }
                    Button(
                        onClick = { continueLesson() },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (fb.correct) Color(0xFF58CC02) else Color(0xFFFF4B4B)
                        )
                    ) { Text("Continue", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun EndStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.15f))) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(value, fontWeight = FontWeight.ExtraBold, color = color, style = MaterialTheme.typography.titleLarge)
            Text(label, color = Color.Gray, style = MaterialTheme.typography.labelMedium)
        }
    }
}

// ---------- Exercise views ----------

@Composable
private fun ExerciseView(
    exercise: Exercise,
    endpoint: String,
    speak: (List<SpeakSegment>, () -> Unit) -> Unit,
    stopSpeaking: () -> Unit,
    enabled: Boolean,
    onAnswer: (Boolean, String, String) -> Unit,
    onCheckReady: (Boolean, (() -> Unit)?) -> Unit = { _, _ -> }
) {
    when (exercise.type) {
        ExerciseType.Meaning -> ChoiceExercise(
            prompt = "What does this mean?",
            bigText = "\"${exercise.item.maltese}\"",
            subText = "[${exercise.item.pronunciation}]",
            options = exercise.options,
            correct = exercise.item.english,
            enabled = enabled,
            onAnswer = onAnswer
        )
        ExerciseType.Reverse -> ChoiceExercise(
            prompt = "How do you say this in Maltese?",
            bigText = exercise.item.english,
            subText = "",
            options = exercise.options,
            correct = exercise.item.maltese,
            enabled = enabled,
            onAnswer = onAnswer
        )
        ExerciseType.Listening -> {
            LaunchedEffect(exercise.uid) {
                speak(listOf(SpeakSegment("mt", exercise.item.maltese))) {}
            }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Tap what you hear", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Button(
                    onClick = { speak(listOf(SpeakSegment("mt", exercise.item.maltese))) {} },
                    modifier = Modifier.size(84.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1CB0F6))
                ) {
                    Icon(Icons.Default.VolumeUp, contentDescription = "Play again", modifier = Modifier.size(40.dp))
                }
                OptionList(exercise.options, exercise.item.english, enabled) { chosen ->
                    onAnswer(chosen == exercise.item.english, "\"${exercise.item.maltese}\" = ${exercise.item.english}", "")
                }
            }
        }
        ExerciseType.Match -> MatchExercise(exercise, enabled, onAnswer)
        ExerciseType.Build -> BuildExercise(exercise, enabled, onAnswer, onCheckReady)
        ExerciseType.Speaking -> SpeakingExercise(exercise, endpoint, speak, stopSpeaking, enabled, onAnswer)
        ExerciseType.Picture -> PictureExercise(exercise, speak, enabled, onAnswer, onCheckReady)
        ExerciseType.Translate -> TranslateExercise(exercise, speak, enabled, onAnswer, onCheckReady)
    }
}

@Composable
private fun ChoiceExercise(
    prompt: String,
    bigText: String,
    subText: String,
    options: List<String>,
    correct: String,
    enabled: Boolean,
    onAnswer: (Boolean, String, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(prompt, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(bigText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color(0xFF1CB0F6))
        if (subText.isNotBlank()) Text(subText, color = Color.Gray, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        OptionList(options, correct, enabled) { chosen ->
            onAnswer(chosen == correct, correct, "")
        }
    }
}

@Composable
private fun OptionList(options: List<String>, correct: String, enabled: Boolean, onPick: (String) -> Unit) {
    var picked by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { option ->
            val isPicked = picked == option
            val borderColor = when {
                !enabled && option == correct -> Color(0xFF58CC02)
                !enabled && isPicked -> Color(0xFFFF4B4B)
                isPicked -> Color(0xFF1CB0F6)
                else -> Color(0xFFE5E5E5)
            }
            Surface(
                color = when {
                    !enabled && option == correct -> Color(0xFFD7FFB8)
                    !enabled && isPicked -> Color(0xFFFFDFE0)
                    else -> Color.White
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
                    .border(2.dp, borderColor, RoundedCornerShape(16.dp))
                    .clickable(enabled = enabled) {
                        picked = option
                        onPick(option)
                    }
            ) {
                Text(
                    option,
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}


@Composable
private fun PictureExercise(
    exercise: Exercise,
    speak: (List<SpeakSegment>, () -> Unit) -> Unit,
    enabled: Boolean,
    onAnswer: (Boolean, String, String) -> Unit,
    onCheckReady: (Boolean, (() -> Unit)?) -> Unit
) {
    var picked by remember { mutableStateOf<Vocab?>(null) }
    // Check lives in the lesson player's fixed bottom bar.
    LaunchedEffect(enabled, picked) {
        onCheckReady(enabled && picked != null) {
            val chosen = picked
            if (chosen != null) {
                onAnswer(
                    chosen.maltese == exercise.item.maltese,
                    "\"${exercise.item.maltese}\" = ${exercise.item.english} ${exercise.item.picture}",
                    ""
                )
            }
        }
    }
    LaunchedEffect(exercise.uid) {
        speak(listOf(SpeakSegment("mt", exercise.item.maltese))) {}
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Select the correct image", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { speak(listOf(SpeakSegment("mt", exercise.item.maltese))) {} },
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1CB0F6)),
                contentPadding = PaddingValues(0.dp)
            ) {
                Icon(Icons.Default.VolumeUp, contentDescription = "Hear the word", modifier = Modifier.size(30.dp))
            }
            Column {
                Text(
                    "\"${exercise.item.maltese}\"",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF101B2D)
                )
                if (exercise.item.pronunciation.isNotBlank()) {
                    Text("[${exercise.item.pronunciation}]", color = Color.Gray)
                }
            }
        }
        // 2x2 picture-card grid, Duolingo-style
        exercise.pictureOptions.chunked(2).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowItems.forEach { option ->
                    val isPicked = picked == option
                    val isCorrect = option.maltese == exercise.item.maltese
                    val borderColor = when {
                        !enabled && isCorrect -> Color(0xFF58CC02)
                        !enabled && isPicked -> Color(0xFFFF4B4B)
                        isPicked -> Color(0xFF1CB0F6)
                        else -> Color(0xFFE5E5E5)
                    }
                    Surface(
                        color = when {
                            !enabled && isCorrect -> Color(0xFFD7FFB8)
                            !enabled && isPicked -> Color(0xFFFFDFE0)
                            isPicked -> Color(0xFFDDF4FF)
                            else -> Color.White
                        },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f).height(132.dp)
                            .border(2.dp, borderColor, RoundedCornerShape(18.dp))
                            .clickable(enabled = enabled) { picked = option }
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(option.picture, fontSize = 52.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                option.english,
                                fontWeight = FontWeight.Medium,
                                color = if (isPicked) Color(0xFF1899D6) else Color(0xFF4B4B4B),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TranslateExercise(
    exercise: Exercise,
    speak: (List<SpeakSegment>, () -> Unit) -> Unit,
    enabled: Boolean,
    onAnswer: (Boolean, String, String) -> Unit,
    onCheckReady: (Boolean, (() -> Unit)?) -> Unit
) {
    val sentence = exercise.sentence ?: return
    val source = if (exercise.translateToEnglish) sentence.maltese else sentence.english
    val target = if (exercise.translateToEnglish) sentence.english else sentence.maltese
    val sourceLang = if (exercise.translateToEnglish) "mt" else "en"
    var selected by remember { mutableStateOf<List<Int>>(emptyList()) }
    LaunchedEffect(enabled, selected) {
        onCheckReady(enabled && selected.isNotEmpty()) {
            val built = selected.joinToString(" ") { exercise.chips[it] }
            val correct = normalizeSpeech(built) == normalizeSpeech(target)
            onAnswer(correct, target, "")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Translate this sentence", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        // Fenku with a speech bubble, like Duolingo's characters
        Row(verticalAlignment = Alignment.CenterVertically) {
            FenkuImage(size = 96.dp)
            Spacer(Modifier.width(10.dp))
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 2.dp,
                modifier = Modifier.weight(1f)
                    .border(2.dp, Color(0xFFE5E5E5), RoundedCornerShape(18.dp))
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = { speak(listOf(SpeakSegment(sourceLang, source))) {} },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Default.VolumeUp,
                            contentDescription = "Hear the sentence",
                            tint = Color(0xFF1CB0F6),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        source,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF101B2D)
                    )
                }
            }
        }
        Text(
            if (exercise.translateToEnglish) "Build it in English:" else "Build it in Maltese:",
            color = Color.Gray, style = MaterialTheme.typography.labelLarge
        )
        // Answer line
        Surface(
            color = Color(0xFFF3F6FC), shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
        ) {
            FlowRow(
                Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selected.isEmpty()) {
                    Text("Tap the words below…", color = Color.Gray)
                }
                selected.forEach { chipIndex ->
                    Surface(
                        color = Color(0xFFD7FFB8), shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.border(2.dp, Color(0xFF58CC02), RoundedCornerShape(12.dp))
                            .clickable(enabled = enabled) { selected = selected - chipIndex }
                    ) {
                        Text(
                            exercise.chips[chipIndex],
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
        // Word bank
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            exercise.chips.forEachIndexed { chipIndex, word ->
                val used = chipIndex in selected
                Surface(
                    color = if (used) Color(0xFFE5E5E5) else Color.White,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.border(2.dp, Color(0xFFE5E5E5), RoundedCornerShape(12.dp))
                        .clickable(enabled = enabled && !used) { selected = selected + chipIndex }
                ) {
                    Text(
                        word,
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        color = if (used) Color.Transparent else Color(0xFF101B2D),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchExercise(exercise: Exercise, enabled: Boolean, onAnswer: (Boolean, String, String) -> Unit) {
    val left = remember { exercise.matchItems.shuffled() }
    val right = remember { exercise.matchItems.shuffled() }
    var selectedLeft by remember { mutableStateOf<Vocab?>(null) }
    var matched by remember { mutableStateOf<Set<String>>(emptySet()) }
    var wrongPair by remember { mutableStateOf<Pair<String, String>?>(null) }
    var madeMistake by remember { mutableStateOf(false) }
    var reported by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun checkPair(mt: Vocab, en: Vocab) {
        if (mt.maltese == en.maltese) {
            matched = matched + mt.maltese
            selectedLeft = null
            if (matched.size + 1 >= exercise.matchItems.size && !reported) {
                reported = true
                onAnswer(
                    !madeMistake,
                    exercise.matchItems.joinToString("\n") { "\"${it.maltese}\" = ${it.english}" },
                    if (madeMistake) "You matched them all in the end!" else ""
                )
            }
        } else {
            madeMistake = true
            wrongPair = mt.maltese to en.maltese
            scope.launch {
                delay(700)
                wrongPair = null
                selectedLeft = null
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Tap the matching pairs", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                left.forEach { item ->
                    val isMatched = item.maltese in matched
                    val isWrong = wrongPair?.first == item.maltese
                    Surface(
                        color = when {
                            isMatched -> Color(0xFFD7FFB8)
                            isWrong -> Color(0xFFFFDFE0)
                            selectedLeft == item -> Color(0xFFDDF4FF)
                            else -> Color.White
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                            .border(
                                2.dp,
                                when {
                                    isMatched -> Color(0xFF58CC02)
                                    isWrong -> Color(0xFFFF4B4B)
                                    selectedLeft == item -> Color(0xFF1CB0F6)
                                    else -> Color(0xFFE5E5E5)
                                },
                                RoundedCornerShape(14.dp)
                            )
                            .clickable(enabled = enabled && !isMatched) { selectedLeft = item }
                    ) {
                        Text(item.maltese, Modifier.padding(14.dp), fontWeight = FontWeight.Medium)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                right.forEach { item ->
                    val isMatched = item.maltese in matched
                    val isWrong = wrongPair?.second == item.maltese
                    Surface(
                        color = when {
                            isMatched -> Color(0xFFD7FFB8)
                            isWrong -> Color(0xFFFFDFE0)
                            else -> Color.White
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                            .border(
                                2.dp,
                                when {
                                    isMatched -> Color(0xFF58CC02)
                                    isWrong -> Color(0xFFFF4B4B)
                                    else -> Color(0xFFE5E5E5)
                                },
                                RoundedCornerShape(14.dp)
                            )
                            .clickable(enabled = enabled && !isMatched) {
                                val mt = selectedLeft
                                if (mt != null) checkPair(mt, item)
                            }
                    ) {
                        Text(item.english, Modifier.padding(14.dp), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildExercise(exercise: Exercise, enabled: Boolean, onAnswer: (Boolean, String, String) -> Unit, onCheckReady: (Boolean, (() -> Unit)?) -> Unit) {
    val targetWords = remember {
        exercise.item.maltese.trim().trimEnd('?', '!').split(" ").filter { it.isNotBlank() }
    }
    val chips = remember {
        val distractors = listOf("grazzi", "illum", "ħafna", "iva", "le", "tajjeb")
            .filter { d -> targetWords.none { it.equals(d, ignoreCase = true) } }
            .shuffled().take(2)
        (targetWords + distractors).shuffled()
    }
    var selected by remember { mutableStateOf<List<Int>>(emptyList()) }
    LaunchedEffect(enabled, selected) {
        onCheckReady(enabled && selected.isNotEmpty()) {
            val built = selected.joinToString(" ") { chips[it] }
            val correct = normalizeSpeech(built) == normalizeSpeech(targetWords.joinToString(" "))
            onAnswer(correct, "\"${exercise.item.maltese}\"", "")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Build the sentence", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            exercise.item.english,
            style = MaterialTheme.typography.titleLarge,
            color = Color(0xFF1CB0F6),
            fontWeight = FontWeight.Bold
        )
        // Answer area
        Surface(
            color = Color(0xFFF3F6FC), shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
        ) {
            Row(
                Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selected.isEmpty()) {
                    Text("Tap the words below…", color = Color.Gray)
                }
                selected.forEach { chipIndex ->
                    Surface(
                        color = Color.White, shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.border(2.dp, Color(0xFF1CB0F6), RoundedCornerShape(12.dp))
                            .clickable(enabled = enabled) { selected = selected - chipIndex }
                    ) {
                        Text(chips[chipIndex], Modifier.padding(horizontal = 12.dp, vertical = 8.dp), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        // Word bank
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            chips.forEachIndexed { chipIndex, word ->
                val used = chipIndex in selected
                Surface(
                    color = if (used) Color(0xFFE5E5E5) else Color.White,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.border(2.dp, Color(0xFFE5E5E5), RoundedCornerShape(12.dp))
                        .clickable(enabled = enabled && !used) { selected = selected + chipIndex }
                ) {
                    Text(
                        word,
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        color = if (used) Color.Transparent else Color(0xFF101B2D),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeakingExercise(
    exercise: Exercise,
    endpoint: String,
    speak: (List<SpeakSegment>, () -> Unit) -> Unit,
    stopSpeaking: () -> Unit,
    enabled: Boolean,
    onAnswer: (Boolean, String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember { VoiceRecorder(context) }
    var recording by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var pendingRecord by remember { mutableStateOf(false) }
    val recordJob = remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            recordJob.value?.cancel()
            recorder.cancel()
        }
    }

    fun stopAndCheck() {
        if (!recording) return
        recording = false
        recordJob.value?.cancel(); recordJob.value = null
        val file = recorder.stop()
        if (file == null) {
            message = "That was too short to hear. Tap the mic and try again."
            return
        }
        checking = true
        message = ""
        scope.launch {
            try {
                val transcript = transcribeAudio(endpoint, file, "Expected phrase: ${exercise.item.maltese}")
                when {
                    transcript == null -> message = "Mina's server couldn't hear that. Check your internet, or skip for now."
                    transcript.isBlank() -> message = "I didn't catch that. Speak a little closer and try again."
                    else -> {
                        val score = similarity(normalizeSpeech(transcript), normalizeSpeech(exercise.item.maltese))
                        when {
                            score >= 0.85 -> onAnswer(true, "\"${exercise.item.maltese}\"", "Mina heard: \"$transcript\"")
                            score >= 0.6 -> onAnswer(true, "\"${exercise.item.maltese}\"", "Almost! Mina heard: \"$transcript\" — listen and compare.")
                            else -> onAnswer(false, "\"${exercise.item.maltese}\" [${exercise.item.pronunciation}]", "Mina heard: \"$transcript\"")
                        }
                    }
                }
            } finally {
                checking = false
            }
        }
    }

    fun startRecording() {
        if (recording || checking || !enabled) return
        stopSpeaking()
        message = ""
        try {
            recorder.start()
        } catch (e: Exception) {
            message = "The microphone had a problem. You can skip this one."
            return
        }
        recording = true
        recordJob.value = scope.launch {
            delay(15000)
            stopAndCheck()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && pendingRecord) {
            pendingRecord = false
            startRecording()
        } else {
            pendingRecord = false
            message = "Microphone permission is needed to practise speaking. You can skip this one."
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Say this out loud",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    "\"${exercise.item.maltese}\"",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1CB0F6)
                )
                Text("[${exercise.item.pronunciation}] · (${exercise.item.english})", color = Color.Gray)
            }
            IconButton(onClick = { speak(listOf(SpeakSegment("mt", exercise.item.maltese))) {} }) {
                Icon(Icons.Default.VolumeUp, contentDescription = "Hear it", tint = Color(0xFF1CB0F6), modifier = Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                when {
                    recording -> stopAndCheck()
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED -> {
                        pendingRecord = true
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                    else -> startRecording()
                }
            },
            enabled = enabled && !checking,
            modifier = Modifier.size(96.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (recording) Color(0xFFFF4B4B) else Color(0xFF58CC02)
            )
        ) {
            Icon(
                if (recording) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = if (recording) "Stop recording" else "Start recording",
                modifier = Modifier.size(44.dp)
            )
        }
        Text(
            when {
                checking -> "Mina is listening to your recording…"
                recording -> "Recording… tap stop when done"
                else -> "Tap the mic and say it in Maltese"
            },
            color = Color.Gray,
            textAlign = TextAlign.Center
        )
        if (checking) CircularProgressIndicator()
        if (message.isNotBlank()) {
            Text(message, color = Color(0xFFEA2B2B), textAlign = TextAlign.Center)
        }
        TextButton(
            onClick = {
                recorder.cancel()
                recording = false
                onAnswer(true, "\"${exercise.item.maltese}\"", "Skipped — no heart lost. Try speaking next time!")
            },
            enabled = enabled && !checking
        ) { Text("Skip speaking for now") }
    }
}
