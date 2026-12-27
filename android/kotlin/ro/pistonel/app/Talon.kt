package ro.pistonel.app

import java.text.Normalizer

/** The registration certificate: what the fields are, and how they are found among the words read from a photo of it. */
object Talon {
    /** The code on the certificate, the name of the field, and what an empty one shows. */
    class Field(val code: String, val name: String, val hint: String)

    val FIELDS = listOf(
        Field("A", "Număr", "B 123 ABC"),
        Field("D.1", "Marcă", "Dacia"),
        Field("D.3", "Model", "Logan"),
        Field("E", VIN, "17 semne"),
        Field("X", CIV, "K123456"),
        Field("B", "Prima înmatriculare", "2015"),
        Field("P.1", "Motor", "1.461 cm³"),
        Field("P.3", "Combustibil", "Motorină"),
        Field("P.2", "Putere", "66 kW"),
        Field("R", "Culoare", "Gri"),
        Field("Nr.", "Certificat", "B00123456C"),
    )

    /** The fields that hold words of the app, kept in Romanian and shown in the language of the screen: engine, fuel and colour. */
    val SAID = setOf(6, 7, 9)
    private val COUNTIES = "AB AG AR B BC BH BN BR BT BV BZ CJ CL CS CT CV DB DJ GJ GL GR HD HR IF IL IS MH MM MS NT OT PH SB SJ SM SV TL TM TR VL VN VS".split(" ")
    private val MAKES = (
        "Alfa Romeo,Aston Martin,Audi,Bentley,BMW,BYD,Chevrolet,Chrysler,Citroen,Cupra,Dacia,Daewoo,Daihatsu,Dodge,DS,Fiat,Ford,Honda,Hyundai,Infiniti,Isuzu,Iveco,Jaguar,Jeep,Kia,Lada,Lancia," +
            "Land Rover,Lexus,MAN,MG,Maserati,Mazda,Mercedes-Benz,Mini,Mitsubishi,Nissan,Opel,Peugeot,Porsche,Renault,Rover,Saab,Seat,Skoda,Smart,SsangYong,Subaru,Suzuki," +
            "Tesla,Toyota,Volkswagen,Volvo"
        ).split(",")
    private val FUELS = listOf("HIBRID" to "Hibrid", "HYBRID" to "Hibrid", "MOTORIN" to "Motorină", "DIESEL" to "Motorină", "BENZIN" to "Benzină", "ELECTRIC" to "Electric", "GPL" to "GPL")
    private val TINTS = "Alb,Negru,Gri,Argintiu,Albastru,Rosu,Verde,Maro,Bej,Galben,Portocaliu,Auriu,Visiniu".split(",")
    private val WITH_MARKS = mapOf("Rosu" to "Roșu", "Visiniu" to "Vișiniu")

    fun plain(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("[\\u0300-\\u036f]"), "").uppercase()

    // ---------------------------------------------------------------- signs that look alike

    private const val LETTER = 'L'
    private val AS_LETTER = mapOf('0' to 'O', '1' to 'I', '2' to 'Z', '4' to 'A', '5' to 'S', '6' to 'G', '8' to 'B')
    private val AS_DIGIT = mapOf('O' to '0', 'Q' to '0', 'D' to '0', 'I' to '1', 'L' to '1', 'Z' to '2', 'A' to '4', 'S' to '5', 'G' to '6', 'T' to '7', 'B' to '8')

    /** [text] brought to the shape in which each place is a letter or a digit, with the number of signs changed for that; null when it can't be. */
    private fun shaped(text: String, shape: String): Pair<String, Int>? {
        if (text.length != shape.length) return null
        var changed = 0
        val out = text.mapIndexed { i, c ->
            if (if (shape[i] == LETTER) c in 'A'..'Z' else c.isDigit()) return@mapIndexed c
            changed++
            (if (shape[i] == LETTER) AS_LETTER else AS_DIGIT)[c] ?: return null
        }
        return String(out.toCharArray()) to changed
    }

    private fun bare(text: String) = plain(text).replace(Regex("[^A-Z0-9]"), "")

    /** "" when it is not a number of this country. */
    private fun plate(text: String, most: Int): Pair<String, Int>? {
        val all = bare(text)
        // B 12 ABC, B 123 ABC, CJ 12 ABC. The county decides where the digits begin.
        return listOf(1 to 2, 1 to 3, 2 to 2).mapNotNull { (a, b) ->
            val (t, n) = shaped(all, "L".repeat(a) + "D".repeat(b) + "LLL") ?: return@mapNotNull null
            val county = t.take(a)
            if (county !in COUNTIES || (a == 1) != (county == "B") || n > most) null else "$county ${t.substring(a, a + b)} ${t.takeLast(3)}" to n
        }.minByOrNull { it.second }
    }

    private fun civ(text: String, most: Int): Pair<String, Int>? = shaped(bare(text), "LDDDDDD")?.takeIf { it.second <= most }

    private fun cert(text: String, most: Int): Pair<String, Int>? = shaped(bare(text), "LDDDDDDDDL")?.takeIf { it.second <= most }

    /** 17 signs, never I, O or Q, and the last four are digits. */
    private fun vin(text: String): Pair<String, Int>? {
        val all = bare(text).replace(Regex("[OQ]"), "0").replace('I', '1')
        if (all.length != 17 || all.none { it.isLetter() } || all.count { it.isDigit() } < 4) return null
        val (end, n) = shaped(all.takeLast(4), "DDDD") ?: return null
        return all.take(13) + end to n
    }

    // ---------------------------------------------------------------- from the words of the photo

    private val DATE = Regex("(\\d{2})[. /-]{0,2}(\\d{2})[. /-]{0,2}((?:19|20)\\d{2})")
    private val CODE = Regex("^(?:[A-Z]|[CDFPSUV][.,]? ?\\d(?:[.,]? ?\\d)?|I[.,]? ?1)$")

    /** A word in the certificate's own directions: [x] grows along the lines, [y] from one line to the next. */
    private class Bit(val word: Word, val text: String, val x0: Double, val x1: Double, val y: Double, val tall: Double)

    /**
     * Takes from the certificate only what has a shape it can recognise; the rest stays empty for the person to fill in. A value is looked for
     * first beside its code, where a misread sign can be mended, and only then anywhere, but then it must be read without a mistake.
     * [again] reads a word once more, in other ways; a sign stays as most of the readings saw it.
     */
    fun parse(words: List<Word>, again: (Word) -> List<String> = { emptyList() }): List<String> {
        if (words.isEmpty()) return List(FIELDS.size) { "" }
        val turn = kotlin.math.atan2(words.sumOf { it.at.long * kotlin.math.sin(it.at.angle) }, words.sumOf { it.at.long * kotlin.math.cos(it.at.angle) })
        val all = words.map {
            val c = kotlin.math.cos(turn)
            val s = kotlin.math.sin(turn)
            val x = it.at.x * c + it.at.y * s
            Bit(it, plain(it.text).trim(), x - it.at.long, x + it.at.long, it.at.y * c - it.at.x * s, it.at.tall)
        }

        /** What stands to the right of a code, on the same line, or in the same word as the code. */
        fun beside(code: Regex): Bit? {
            for (b in all) {
                val m = code.find(b.text) ?: continue
                val rest = b.text.substring(m.range.last + 1).trim(' ', '.', ':', ',', ';')
                if (rest.length > 1) return Bit(b.word, rest, b.x0, b.x1, b.y, b.tall)
                if (m.range.last + 1 < b.text.length && rest.isNotEmpty()) continue
                // The lines of a photo held at an angle are not quite parallel, so the nearest word may sit a little higher or lower.
                val next = all.filter { it !== b && it.x0 > (b.x0 + b.x1) / 2 && kotlin.math.abs(it.y - b.y) < 1.1 * maxOf(b.tall, it.tall) + .03 * (it.x0 - b.x1) }.minByOrNull { it.x0 }
                if (next != null && !CODE.matches(next.text)) return next
            }
            return null
        }

        fun code(text: String) = Regex("^" + text.map { if (it == '.') "[., ]{0,2}" else if (it == '1') "[1IL]" else if (it.isDigit()) "$it" else "$it" }.joinToString("") + "(?![A-Z0-9.,])")

        /** The value of a field with a fixed shape, after all its readings. */
        fun <T : Any> best(near: List<Bit?>, shape: (String, Int) -> Pair<T, Int>?, most: Int, by: (List<String>) -> String?): T? {
            val bit = near.filterNotNull().firstOrNull { shape(it.text, most) != null } ?: all.filter { shape(it.text, 0) != null }.maxByOrNull { it.word.sure }
                ?: near.filterNotNull().firstOrNull()
            val spot = bit ?: return null
            val first = shape(spot.text, most)?.first
            val said = listOfNotNull(first, first) + again(spot.word).mapNotNull { t -> shape(plain(t).let { if (spot.text != plain(spot.word.text).trim()) it.takeLast(spot.text.length) else it }, most)?.first }
            @Suppress("UNCHECKED_CAST")
            return (by(said.map { it.toString() }) as T?) ?: first
        }
        val plate = best(listOf(beside(code("A"))), ::plate, 3, ::vote) ?: ""
        val vin = best(listOf(beside(code("E"))), { t, _ -> vin(t) }, 4, ::vote) ?: ""
        // Some certificates have the CIV at X, others at Y.
        val civ = best(listOf(beside(code("X")), beside(code("Y"))), ::civ, 3, ::vote) ?: ""
        val label = Regex("^N.{0,3}M.{0,3}R.{0,5}C.{0,3}RT.{4,12}?[TI].{0,2}U.?[LI1][ .:;,]*")
        val cert = best(listOf(beside(label)), ::cert, 4, ::vote) ?: ""

        val text = all.joinToString(" \n ") { it.text }
        fun make(t: String) = MAKES.mapNotNull { m -> Regex("\\b${plain(m).replace("-", "[- ]?").replace(" ", " ?")}\\b").find(t)?.let { m to it.range.first } }.minByOrNull { it.second }?.first
        val type = beside(code("D.1"))?.text
        val day = beside(code("B"))?.text?.let { DATE.find(it)?.groupValues?.get(3) }
        val years = DATE.findAll(text).map { it.groupValues[3].toInt() }.filter { it <= Day.today.year }.toList()
        fun number(code: String, from: Int, to: Int) = beside(code(code))?.text?.let { t ->
            Regex("^\\D{0,2}([\\dOIL]{$from,$to})(?!\\d)").find(t)?.groupValues?.get(1)?.let { n -> n.map { AS_DIGIT[it] ?: it }.joinToString("").toIntOrNull() }?.takeIf { it > 0 }
        }
        val burns = beside(code("P.3"))?.text ?: ""
        val fuel = (FUELS.firstOrNull { it.first in burns } ?: FUELS.firstOrNull { it.first in text })?.second
        val colour = beside(code("R"))?.text ?: ""
        fun tint(t: String) = TINTS.firstOrNull { Regex("\\b${plain(it)}\\b").containsMatchIn(t) }
        return listOf(
            plate, type?.let(::make) ?: make(text) ?: type?.let(::model) ?: "", beside(code("D.3"))?.text?.let(::model) ?: "", vin, civ,
            day ?: years.minOrNull()?.toString() ?: "", number("P.1", 3, 5)?.let { "${Say.kept(it)} cm³" } ?: "", fuel ?: "", number("P.2", 1, 3)?.let { "$it kW" } ?: "",
            (tint(colour) ?: tint(text))?.let { WITH_MARKS[it] ?: it } ?: "", cert,
        )
    }

    /** Sign by sign, what most of the readings of the same length say; the first one counts twice and wins when they are equal. */
    private fun vote(said: List<String>): String? {
        val size = said.groupingBy { it.length }.eachCount().entries.maxByOrNull { it.value }?.key ?: return null
        val same = said.filter { it.length == size }
        return (0 until size).map { i -> same.groupingBy { it[i] }.eachCount().entries.maxByOrNull { it.value }!!.key }.joinToString("")
    }

    private fun model(line: String): String = line.replace(Regex("[^A-Z0-9 .+-]"), " ").replace(Regex("\\s+"), " ").trim().take(30).lowercase()
        .replace(Regex("(^|[ -])([a-z])")) { it.groupValues[1] + it.groupValues[2].uppercase() }
        .replace(Regex("\\b[A-Za-z]*\\d[A-Za-z\\d]*\\b")) { it.value.uppercase() }

    /** The facts of a new car, from the fields above, as they are kept in the data. */
    fun facts(v: List<String>): List<Pair<String, String>> = listOf(
        VIN to v[3], CIV to v[4], CERT to v[10].uppercase(), "Prima înmatriculare" to v[5],
        "Motor" to listOf(v[6], if (v[6].isEmpty() || v[7] == v[7].uppercase()) v[7] else v[7].replaceFirstChar { it.lowercaseChar() }).filter { it.isNotEmpty() }.joinToString(", "),
        "Putere" to v[8], "Culoare" to v[9],
    ).filter { it.second.isNotEmpty() }
}
