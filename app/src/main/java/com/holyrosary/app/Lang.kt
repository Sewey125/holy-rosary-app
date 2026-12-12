package com.holyrosary.app

import android.content.Context
import java.util.Locale

enum class Lang(val locale: Locale, val speechTag: String) {
    EN(Locale.ENGLISH, "en-US"),
    ML(Locale("ml", "IN"), "ml-IN"),
}

/** Every piece of text on screen, in each language. */
data class UiText(
    val appName: String,
    val todaysMysteries: String,
    val selectedMysteries: String,
    val fiveMysteries: String,
    val begin: String,
    val changeMysteries: String,
    val chooseMysteries: String,
    val today: String,
    val cancel: String,
    val fruit: String,
    val akhanda: String,
    val akhandaHint: String,
    val next: String,
    val back: String,
    val finish: String,
    val listen: String,
    val stopListening: String,
    val end: String,
    val openingPrayers: String,
    val closingPrayers: String,
    val decadeOf: (Int) -> String,
    val hailMaryCount: (Int, Int) -> String,
    val hailMarysSaid: (Int, Int) -> String,
    val decadeDoneBanner: (Int, String) -> String,
    val rosaryComplete: String,
    val prayedBlessing: (String) -> String,
    val anotherDay: String,
    val yes: String,
    val no: String,
    val done: String,
    val endTitle: String,
    val endMessage: String,
    val endConfirm: String,
    val keepPraying: String,
    val preparingVoice: String,
    val listening: String,
    val heard: String,
    val micNeeded: String,
    // Prayer names
    val signOfTheCross: String,
    val creed: String,
    val ourFather: String,
    val hailMary: String,
    val gloryBe: String,
    val fatima: String,
    val hailHolyQueen: String,
    val closingPrayer: String,
    val openingIntentions: List<String>,
    val mysteryWord: String,
    val ordinals: List<String>,
)

object Ui {
    val EN = UiText(
        appName = "Holy Rosary",
        todaysMysteries = "TODAY'S MYSTERIES",
        selectedMysteries = "SELECTED MYSTERIES",
        fiveMysteries = "The Five Mysteries",
        begin = "Begin the Rosary",
        changeMysteries = "Pray different mysteries",
        chooseMysteries = "Choose mysteries",
        today = "today",
        cancel = "Cancel",
        fruit = "Fruit",
        akhanda = "Akhanda Japamala",
        akhandaHint = "50 Hail Marys for each mystery",
        next = "Next",
        back = "Back",
        finish = "Finish",
        listen = "Listen",
        stopListening = "Stop",
        end = "End",
        openingPrayers = "OPENING PRAYERS",
        closingPrayers = "CLOSING PRAYERS",
        decadeOf = { d -> "DECADE $d OF 5" },
        hailMaryCount = { n, total -> "Hail Mary $n of $total" },
        hailMarysSaid = { n, total -> "$n of $total Hail Marys" },
        decadeDoneBanner = { n, mystery -> "$n Hail Marys ✓  $mystery complete\nNow the Glory Be" },
        rosaryComplete = "Rosary complete",
        prayedBlessing = { set -> "You have prayed ${set.replaceFirstChar { it.lowercase() }}. May God bless you." },
        anotherDay = "Do you want to pray another day's mysteries?",
        yes = "Yes",
        no = "No",
        done = "Done",
        endTitle = "End the Rosary?",
        endMessage = "Your place will not be saved.",
        endConfirm = "End",
        keepPraying = "Keep praying",
        preparingVoice = "Getting voice recognition ready…",
        listening = "Listening… pray aloud",
        heard = "Heard: …",
        micNeeded = "Microphone permission is needed to count prayers by voice.",
        signOfTheCross = "Sign of the Cross",
        creed = "Apostles' Creed",
        ourFather = "Our Father",
        hailMary = "Hail Mary",
        gloryBe = "Glory Be",
        fatima = "O My Jesus",
        hailHolyQueen = "Hail, Holy Queen",
        closingPrayer = "Closing Prayer",
        openingIntentions = listOf("For an increase in faith", "For an increase in hope", "For an increase in charity"),
        mysteryWord = "Mystery",
        ordinals = listOf("First", "Second", "Third", "Fourth", "Fifth"),
    )

    val ML = UiText(
        appName = "ജപമാല",
        todaysMysteries = "ഇന്നത്തെ രഹസ്യങ്ങൾ",
        selectedMysteries = "തിരഞ്ഞെടുത്ത രഹസ്യങ്ങൾ",
        fiveMysteries = "അഞ്ചു രഹസ്യങ്ങൾ",
        begin = "ജപമാല ആരംഭിക്കുക",
        changeMysteries = "മറ്റു രഹസ്യങ്ങൾ ചൊല്ലുക",
        chooseMysteries = "രഹസ്യങ്ങൾ തിരഞ്ഞെടുക്കുക",
        today = "ഇന്ന്",
        cancel = "റദ്ദാക്കുക",
        fruit = "ഫലം",
        akhanda = "അഖണ്ഡ ജപമാല",
        akhandaHint = "ഓരോ രഹസ്യത്തിനും 50 നന്മ നിറഞ്ഞ മറിയമേ",
        next = "അടുത്തത്",
        back = "മുമ്പ്",
        finish = "പൂർത്തിയാക്കുക",
        listen = "കേൾക്കൂ",
        stopListening = "നിർത്തൂ",
        end = "അവസാനിപ്പിക്കുക",
        openingPrayers = "ആരംഭ പ്രാർത്ഥനകൾ",
        closingPrayers = "സമാപന പ്രാർത്ഥനകൾ",
        decadeOf = { d -> "രഹസ്യം $d / 5" },
        hailMaryCount = { n, total -> "നന്മ നിറഞ്ഞ മറിയമേ $n / $total" },
        hailMarysSaid = { n, total -> "$n / $total നന്മ നിറഞ്ഞ മറിയമേ" },
        decadeDoneBanner = { n, mystery -> "$n നന്മ നിറഞ്ഞ മറിയമേ ✓  $mystery പൂർത്തിയായി\nഇനി ത്രിത്വസ്തുതി" },
        rosaryComplete = "ജപമാല പൂർത്തിയായി",
        prayedBlessing = { set -> "നിങ്ങൾ $set ചൊല്ലി. ദൈവം അനുഗ്രഹിക്കട്ടെ." },
        anotherDay = "മറ്റൊരു ദിവസത്തെ രഹസ്യങ്ങൾ കൂടി ചൊല്ലണോ?",
        yes = "അതെ",
        no = "വേണ്ട",
        done = "ശരി",
        endTitle = "ജപമാല അവസാനിപ്പിക്കണോ?",
        endMessage = "ഇപ്പോഴത്തെ സ്ഥാനം സൂക്ഷിക്കില്ല.",
        endConfirm = "അവസാനിപ്പിക്കുക",
        keepPraying = "തുടരുക",
        preparingVoice = "ശബ്ദം തിരിച്ചറിയൽ തയ്യാറാക്കുന്നു…",
        listening = "കേൾക്കുന്നു… ഉറക്കെ ചൊല്ലുക",
        heard = "കേട്ടത്: …",
        micNeeded = "ശബ്ദം കൊണ്ട് എണ്ണാൻ മൈക്രോഫോൺ അനുമതി ആവശ്യമാണ്.",
        signOfTheCross = "കുരിശുവര",
        creed = "വിശ്വാസപ്രമാണം",
        ourFather = "സ്വർഗ്ഗസ്ഥനായ പിതാവേ",
        hailMary = "നന്മ നിറഞ്ഞ മറിയമേ",
        gloryBe = "ത്രിത്വസ്തുതി",
        fatima = "ഓ എന്റെ ഈശോയേ",
        hailHolyQueen = "പരിശുദ്ധ രാജ്ഞീ",
        closingPrayer = "സമാപന പ്രാർത്ഥന",
        openingIntentions = listOf("വിശ്വാസം വർദ്ധിക്കുവാൻ", "ശരണം വർദ്ധിക്കുവാൻ", "സ്നേഹം വർദ്ധിക്കുവാൻ"),
        mysteryWord = "രഹസ്യം",
        ordinals = listOf("ഒന്നാം", "രണ്ടാം", "മൂന്നാം", "നാലാം", "അഞ്ചാം"),
    )

    fun of(lang: Lang): UiText = if (lang == Lang.ML) ML else EN
}

/** Saved choices: language and Akhanda Japamala. */
object Settings {
    private const val FILE = "rosary_settings"

    fun lang(context: Context): Lang =
        Lang.values().firstOrNull {
            it.name == context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("lang", null)
        } ?: Lang.EN

    fun setLang(context: Context, lang: Lang) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("lang", lang.name).apply()

    fun akhanda(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("akhanda", false)

    fun setAkhanda(context: Context, on: Boolean) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean("akhanda", on).apply()

    fun clear(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().clear().apply()
}
