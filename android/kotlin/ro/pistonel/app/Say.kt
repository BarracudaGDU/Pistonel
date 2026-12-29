package ro.pistonel.app

import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToLong

/** The day the app counts from. It changes only when the app notices that another day has come, together with everything counted from it. */
object Day {
    var clock: () -> LocalDateTime = { LocalDateTime.now() } // The tests put another one here.
    var today: LocalDate = LocalDate.now()

    fun left(date: LocalDate): Int = (date.toEpochDay() - today.toEpochDay()).toInt()
}

/**
 * The words on the screen. The Romanian ones stand in the code and are also the keys of the other languages, see Maghiara.kt and Engleza.kt.
 * What is kept in the data (kinds of work, documents, names of facts) stays Romanian and is translated only when it is shown;
 * see [fact] and [kept].
 */
object Say {
    private class Calendar(val short: List<String>, val long: List<String>, val days: List<String>, val heads: List<String>)

    private val calendars = mapOf(
        "ro" to Calendar(
            "ian feb mar apr mai iun iul aug sept oct nov dec".split(" "),
            "Ianuarie Februarie Martie Aprilie Mai Iunie Iulie August Septembrie Octombrie Noiembrie Decembrie".split(" "),
            "luni marți miercuri joi vineri sâmbătă duminică".split(" "),
            "L Ma Mi J V S D".split(" "),
        ),
        "hu" to Calendar(
            "jan. febr. márc. ápr. máj. jún. júl. aug. szept. okt. nov. dec.".split(" "),
            "Január Február Március Április Május Június Július Augusztus Szeptember Október November December".split(" "),
            "hétfő kedd szerda csütörtök péntek szombat vasárnap".split(" "),
            "H K Sze Cs P Szo V".split(" "),
        ),
        "en" to Calendar(
            "Jan Feb Mar Apr May Jun Jul Aug Sept Oct Nov Dec".split(" "),
            "January February March April May June July August September October November December".split(" "),
            "Monday Tuesday Wednesday Thursday Friday Saturday Sunday".split(" "),
            "M T W T F S S".split(" "),
        ),
    )
    var lang = "ro"
        set(value) {
            field = if (value in calendars) value else "ro"
        }
    private val calendar get() = calendars.getValue(lang)
    private val place = Regex("\\{(\\d)\\}")

    /** {0}, {1} in the text are the places of the values. */
    fun tr(text: String, vararg values: Any): String {
        val words = when (lang) {
            "hu" -> HU[text]
            "en" -> EN[text]
            else -> null
        } ?: text
        return place.replace(words) { values[it.groupValues[1].toInt()].toString() }
    }

    fun nr(n: Number): String {
        val whole = n.toDouble().roundToLong().toString()
        val gap = if (lang == "hu") "\u00a0" else if (lang == "en") "," else "."
        return whole.replace(Regex("\\B(?=(\\d{3})+$)"), gap)
    }

    /** 4,2 MB, and in English 4.2 MB */
    fun mb(bytes: Long): String = String.format(java.util.Locale.ROOT, "%.1f", bytes / 1048576.0).replace('.', if (lang == "en") '.' else ',')

    fun size(bytes: Long): String = if (bytes < 1048576) "${maxOf(1, (bytes / 1024.0).roundToLong())} KB" else "${mb(bytes)} MB"

    fun lei(n: Long): String = "${nr(n)} ${tr("lei")}"

    /** The word after a number of days. */
    fun days(n: Int): String = tr(if (n == 1) "zi" else if (n >= 20 && (n % 100 == 0 || n % 100 >= 20)) "de zile" else "zile")

    /** 21 de mașini, 21 cars, and in Hungarian the word stays the same after any number: 21 autó */
    fun count(n: Int, one: String, few: String): String =
        "$n " + if (lang == "hu" || n == 1) tr(one) else (if (lang == "ro" && n >= 20) "de " else "") + tr(few)

    fun month(date: LocalDate): String = calendar.long[date.monthValue - 1]

    /** The whole name of the month, as it stands inside a sentence. */
    fun monthInText(date: LocalDate): String = if (lang == "en") month(date) else month(date).lowercase()

    /** The first letters, under a column. */
    fun monthTag(date: LocalDate): String =
        if (lang == "hu") calendar.short[date.monthValue - 1].replace(".", "") else monthInText(date).take(3)

    /** The heads of the columns in a month, from Monday. */
    val weekdays: List<String> get() = calendar.heads

    fun weekday(date: LocalDate): String = calendar.days[date.dayOfWeek.value - 1]

    private fun day(date: LocalDate, month: String) = if (lang == "hu") "$month ${date.dayOfMonth}." else "${date.dayOfMonth} $month"

    private fun year(date: LocalDate, day: String) = if (lang == "hu") "${date.year}. $day" else "$day ${date.year}"

    /** 18 mai, and in Hungarian máj. 18. */
    fun short(date: LocalDate): String = day(date, calendar.short[date.monthValue - 1])

    fun full(date: LocalDate): String = year(date, short(date))

    fun shortLong(date: LocalDate): String = day(date, monthInText(date))

    fun fullLong(date: LocalDate): String = year(date, shortLong(date))

    fun moment(at: LocalDateTime): String {
        val date = at.toLocalDate()
        val day = if (date == Day.clock().toLocalDate()) tr("azi") else full(date)
        return tr("{0}, la {1}", day, "%02d:%02d".format(at.hour, at.minute))
    }

    /** A number as it is written in the data: with the Romanian point, in any language. */
    fun kept(n: Int): String = n.toString().replace(Regex("\\B(?=(\\d{3})+$)"), ".")

    private val cc = Regex("(\\d{1,2})[.,\\u00a0\\u202f ]?(\\d{3}) ?(?:cm³|cm3|cc|ccm)", RegexOption.IGNORE_CASE)

    /** The words that the app itself writes among the facts of a car, from the certificate. */
    private val known = listOf(
        "Motorină", "Benzină", "Hibrid", "Electric", "GPL", "Alb", "Negru", "Gri", "Argintiu", "Albastru", "Roșu", "Verde", "Maro", "Bej", "Galben", "Portocaliu", "Auriu", "Vișiniu",
    )

    /** Every part of a fact through [act]; one written with a small letter stays so, but for the shortened names. */
    private fun each(value: String, act: (String) -> String?): String = value.split(", ").joinToString(", ") { word ->
        val new = act(word) ?: return@joinToString word
        if (word.firstOrNull()?.isLowerCase() == true && new != new.uppercase()) new.replaceFirstChar { it.lowercaseChar() } else new
    }

    /** A fact in the language of the screen: engine, fuel and colour, as the app writes them; what the person wrote otherwise stays as it is. */
    fun fact(value: String): String = each(value) { word -> cc.matchEntire(word)?.let { "${nr(size(it))} cm³" } ?: known.firstOrNull { it.equals(word, true) }?.let { tr(it) } }

    /**
     * The way back, for the data: what was written in one of the languages [from] is kept in Romanian, so that it follows the language later.
     * Until version 2.3 the words stayed in the language in which the car was added; those are mended without knowing which one it was.
     */
    fun kept(value: String, vararg from: String): String = each(value) { word ->
        cc.matchEntire(word)?.let { "${kept(size(it))} cm³" }
            ?: known.firstOrNull { ro -> from.any { (if (it == "hu") HU[ro] else if (it == "en") EN[ro] else null).equals(word, true) } }
    }

    private fun size(cc: MatchResult) = (cc.groupValues[1] + cc.groupValues[2]).toInt()
}

fun tr(text: String, vararg values: Any): String = Say.tr(text, *values)
