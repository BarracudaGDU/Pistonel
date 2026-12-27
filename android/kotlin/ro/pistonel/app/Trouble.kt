package ro.pistonel.app

import kotlin.math.abs
import kotlin.math.max

/** Why the certificate, or a part of it, could not be read, and what helps. */
enum class Trouble(val text: String) {
    DARK("Poza e prea întunecată. Aprinde o lumină sau mergi lângă geam."),
    GLARE("Lumina se reflectă pe talon și acoperă textul. Înclină puțin telefonul sau mută talonul."),
    BLUR("Poza e neclară. Ține telefonul nemișcat și atinge talonul pe ecranul camerei, ca să se vadă clar."),
    FAR("Literele sunt prea mici. Apropie telefonul până când talonul umple poza."),
    SMALL("Poza e prea mică. Alege originalul, nu o copie primită prin mesaje."),
    LEFT("Se vede doar partea stângă a talonului. Fotografiază-l deschis, cu ambele părți."),
    RIGHT("Se vede doar partea dreaptă a talonului. Fotografiază-l deschis, cu ambele părți."),
    EMPTY("Nu văd text în poză. Pune talonul deschis, cu datele în sus."),
    OTHER("Nu pare partea cu date a talonului. Deschide-l acolo unde scrie A, D.1 și E."),
    BROKEN("Poza nu s-a putut deschide. Încearcă alta."),
    MEMORY("Telefonul nu mai are memorie liberă. Închide alte aplicații și încearcă din nou."),
    FAILED("Cititorul nu a pornit pe telefonul acesta. Scrie tu datele.");

    companion object {
        /** The cause that explains best what is missing from [values], or null when the photo is good and nothing explains it. */
        fun of(p: Picture, words: List<Word>, values: List<String>): Trouble? {
            if (values.none { it.isEmpty() }) return null
            val x0 = words.minOfOrNull { it.at.x - it.at.long } ?: 0.0
            val x1 = words.maxOfOrNull { it.at.x + it.at.long } ?: p.w - 1.0
            val y0 = words.minOfOrNull { it.at.y - it.at.long } ?: 0.0
            val y1 = words.maxOfOrNull { it.at.y + it.at.long } ?: p.h - 1.0
            val light = IntArray(GRID * GRID) { p.light((x0 + (x1 - x0) * (it % GRID) / GRID).toInt(), (y0 + (y1 - y0) * (it / GRID) / GRID).toInt()) }
            light.sort()
            val tall = words.map { 2 * it.at.tall }.sorted().getOrNull(words.size / 2) ?: 0.0
            val codes = words.count { CODE.matches(it.text.trim()) }
            val few = words.size < 4 || codes < 2
            fun missing(vararg i: Int) = i.all { values[it].isEmpty() }
            return when {
                light[light.size * 95 / 100] < 60 -> DARK
                light.count { it >= 250 } > light.size * .08 && !few -> GLARE
                words.isNotEmpty() && tall < 17 -> if (max(p.w, p.h) < 1100) SMALL else FAR
                few && isSoft(p) -> BLUR
                words.size < 4 -> EMPTY
                values.all { it.isEmpty() } -> if (codes < 3) OTHER else BLUR
                missing(4, 5, 6, 7, 8, 9) && !missing(0, 1, 3) -> LEFT
                missing(0, 1, 2, 3, 10) && !missing(4, 6, 8) -> RIGHT
                isSoft(p) -> BLUR
                else -> null
            }
        }

        private const val GRID = 200
        private val CODE = Regex("(?:[A-Z]|[CDFPSUV][.,]? ?\\d(?:[.,]? ?\\d)?)")

        private fun Picture.light(x: Int, y: Int): Int = dots[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)].let { ((it shr 16 and 255) * 3 + (it shr 8 and 255) * 6 + (it and 255)) / 10 }

        /** In a clear photo the strongest edges are a couple of points wide; in a blurred one the colour changes slowly there too. */
        private fun isSoft(p: Picture): Boolean {
            val unit = max(p.w, p.h) / 1000.0
            fun strongest(far: Int): Int {
                val all = ArrayList<Int>()
                for (y in 0 until (p.h / unit).toInt() step 7) for (x in 0 until (p.w / unit).toInt() - far) all += abs(p.light(((x + far) * unit).toInt(), (y * unit).toInt()) - p.light((x * unit).toInt(), (y * unit).toInt()))
                all.sort()
                return all.getOrElse(all.size * 998 / 1000) { 0 }
            }
            return strongest(2) < .55 * strongest(20)
        }
    }
}

/** What was read, in Romanian and in the order of [Talon.FIELDS], and the cause when something is missing. */
class Reading(val values: List<String>, val trouble: Trouble?) {
    val got get() = values.count { it.isNotEmpty() }

    companion object {
        fun none(trouble: Trouble) = Reading(List(Talon.FIELDS.size) { "" }, trouble)
    }
}
