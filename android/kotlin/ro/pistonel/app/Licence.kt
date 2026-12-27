package ro.pistonel.app

import java.time.DateTimeException
import java.time.LocalDate

/** The driving licence: the day it runs out, found among the words read from a photo of it. The dates of one of the EU are the birth, 4a the issue and 4b the end. */
object Licence {
    private val CODE = Regex("^\\W*4\\s?[abch68]?[.,:; ]*(?=[0-3]\\d[ .,/-]{0,2}[01]\\d[ .,/-]{0,2}\\d{4})", RegexOption.IGNORE_CASE)
    private val END = Regex("^\\W*4\\s?[bh68][.,:; ]", RegexOption.IGNORE_CASE)
    private val DATE = Regex("(?<!\\d)([0-3]\\d)[ .,/-]{0,2}([01]\\d)[ .,/-]{0,2}((?:19|20)\\d\\d)(?!\\d)") // The dots are the first to be lost in a blurred photo.

    private fun dates(text: String): List<LocalDate> {
        val clear = text.replace(Regex("(?<=[\\d.,])[OQ]|[OQ](?=[\\d.,])"), "0").replace(Regex("(?<=[\\d.,])[Il|]|[Il|](?=[\\d.,])"), "1").replace(CODE, "")
        return DATE.findAll(clear).mapNotNull {
            val (d, m, y) = it.destructured
            try {
                LocalDate.of(y.toInt(), m.toInt(), d.toInt())
            } catch (e: DateTimeException) {
                null
            }
        }.toList()
    }

    /** Null when it is not sure. The birth and the issue are never in the future, so a later day is the end; one that has passed needs its code or both of the others beside it. */
    fun until(words: List<Word>, today: LocalDate, again: (Word) -> List<String> = { emptyList() }): LocalDate? {
        val far = today.plusYears(16) // No licence is given for longer than 15 years.
        val all = words.flatMap { w -> dates(w.text).filter { it < far }.map { it to w } }
        val (last, word) = all.maxByOrNull { it.first } ?: return null
        val said = listOf(last) + again(word).mapNotNull { dates(it).filter { d -> d < far }.maxOrNull() }
        val end = said.groupingBy { it }.eachCount().maxByOrNull { it.value }!!.key
        return end.takeIf { it > today || END.containsMatchIn(word.text) || all.map { a -> a.first }.distinct().size >= 3 }
    }
}
