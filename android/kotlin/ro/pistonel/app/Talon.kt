package ro.pistonel.app

import java.text.Normalizer

/** The registration certificate: what the fields are, and how they are found in the text that was read from a photo of it. */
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
    private const val COUNTY = "AB|AG|AR|BC|BH|BN|BR|BT|BV|BZ|CJ|CL|CS|CT|CV|DB|DJ|GJ|GL|GR|HD|HR|IF|IL|IS|MH|MM|MS|NT|OT|PH|SB|SJ|SM|SV|TL|TM|TR|VL|VN|VS"
    private val MAKES = (
        "Alfa Romeo,Audi,BMW,BYD,Chevrolet,Chrysler,Citroen,Cupra,Dacia,Daewoo,Dodge,Fiat,Ford,Honda,Hyundai,Infiniti,Isuzu,Iveco,Jaguar,Jeep,Kia,Lada,Lancia," +
            "Land Rover,Lexus,MG,Mazda,Mercedes-Benz,Mini,Mitsubishi,Nissan,Opel,Peugeot,Porsche,Renault,Rover,Saab,Seat,Skoda,Smart,SsangYong,Subaru,Suzuki," +
            "Tesla,Toyota,Volkswagen,Volvo"
        ).split(",")
    private val FUELS = listOf("MOTORIN" to "Motorină", "DIESEL" to "Motorină", "BENZIN" to "Benzină", "HIBRID" to "Hibrid", "ELECTRIC" to "Electric", "GPL" to "GPL")
    private val TINTS = "Alb,Negru,Gri,Argintiu,Albastru,Rosu,Verde,Maro,Bej,Galben,Portocaliu,Auriu,Visiniu".split(",")
    private val SAID = mapOf("Rosu" to "Roșu", "Visiniu" to "Vișiniu")

    fun plain(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("[\\u0300-\\u036f]"), "").uppercase()

    private val PLATE = Regex("\\b(?:(B)[ -]?(\\d{2,3})|($COUNTY)[ -]?(\\d{2}))[ -]?([A-Z]{3})\\b")
    private val NEXT = Regex("\\s(?:[A-HJ-KPQRSUVXYZ]|[DFPSV][. ,]{0,2}\\d(?:[. ]\\d)?)[.:]?\\s+\\S{3,}.*$")
    private val DATE = Regex("\\b(\\d{2})[. /-](\\d{2})[. /-]((?:19|20)\\d{2})\\b")

    /** Takes from the read text only what has a shape it can recognise; the rest stays empty for the person to fill in. */
    fun parse(text: String): List<String> {
        val lines = plain(text).replace(Regex("[|“”\"„’‘`]"), " ").split(Regex("\\n+")).map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() }
        val one = lines.joinToString(" \n ")
        fun after(label: Regex): String {
            for ((i, line) in lines.withIndex()) {
                val m = label.find(line) ?: continue
                return line.substring(m.range.last + 1).replace(Regex("^[\\s.:;)\\-–—]+"), "").trim().ifEmpty { lines.getOrNull(i + 1) ?: "" }
            }
            return ""
        }
        val plate = PLATE.find(one)?.groupValues?.let { listOf(it[1] + it[3], it[2] + it[4], it[5]).joinToString(" ") } ?: ""
        val vin = Regex("\\b[A-Z0-9]{17}\\b").findAll(one).map { it.value.replace(Regex("[OQ]"), "0").replace('I', '1') }
            .firstOrNull { Regex("\\d{4}$").containsMatchIn(it) && Regex("[A-Z]").containsMatchIn(it) } ?: ""
        val make = MAKES.mapNotNull { m -> Regex("\\b${plain(m).replace("-", "[- ]?")}\\b").find(one)?.let { m to it.range.first } }.minByOrNull { it.second }?.first ?: ""
        val years = DATE.findAll(one).map { it.groupValues[3].toInt() }.filter { it <= Day.today.year }.toList()
        val first = Regex("(?:19|20)\\d{2}").find(after(Regex("^\\W*B\\b(?![ -]?\\d{2,3} ?[A-Z])")))?.value
        val cc = Regex("\\b(\\d{3,4})\\b").find(after(Regex("\\bP[. ,]{0,2}[1LI]\\b")))?.value
        val kw = Regex("\\b(\\d{2,3})\\b").find(after(Regex("\\bP[. ,]{0,2}2\\b")))?.value
        val fuel = FUELS.firstOrNull { it.first in one }?.second
        val tint = TINTS.firstOrNull { Regex("\\b${plain(it)}\\b").containsMatchIn(one) }
        val civ = Regex("\\b([A-Z])[ -]?(\\d{6})\\b").find(if (vin.isEmpty()) one else one.replaceFirst(vin, " "))
        return listOf(
            plate, make, model(after(Regex("\\bD[. ,]{0,2}3\\b"))), vin,
            civ?.let { it.groupValues[1] + it.groupValues[2] } ?: "",
            first ?: years.minOrNull()?.toString() ?: "",
            cc?.let { "${Say.nr(it.toInt())} cm³" } ?: "",
            fuel?.let { tr(it) } ?: "",
            kw?.let { "${it.toInt()} kW" } ?: "",
            tint?.let { tr(SAID[it] ?: it) } ?: "",
            certIn(text),
        )
    }

    private fun model(line: String): String = line.replace(NEXT, "").replace(Regex("[^A-Z0-9 .+-]"), " ").replace(Regex("\\s+"), " ").trim().take(30).lowercase()
        .replace(Regex("(^|[ -])([a-z])")) { it.groupValues[1] + it.groupValues[2].uppercase() }
        .replace(Regex("\\b[A-Za-z]*\\d[A-Za-z\\d]*\\b")) { it.value.uppercase() }

    private const val CERTNO = "[A-Z8][\\dOQTB]{8}[A-Z]"

    /**
     * The certificate's number: a letter, eight digits, a letter. The reader breaks it with spaces and takes some digits for letters;
     * only the mistakes that can mean one digit are mended. For the others (S may be 5 or 9, L may be 1 or nothing) it answers with nothing.
     */
    fun certIn(text: String): String {
        for (line in plain(text).replace('_', ' ').split(Regex("\\n+"))) {
            val label = Regex("NUM\\w*\\W+CERT\\w*").find(line)
            val found = (if (label != null) Regex(CERTNO).find(line.substring(label.range.last + 1).replace(Regex("[^A-Z\\d]"), "")) else Regex("\\b$CERTNO\\b").find(line))?.value ?: continue
            if (found.count { it.isDigit() } <= 5) continue
            val digits = found.substring(1, 9).replace(Regex("[OQ]"), "0").replace('T', '7').replace('B', '8')
            return (if (found[0] == '8') "B" else found.take(1)) + digits + found[9]
        }
        return ""
    }

    /** The facts of a new car, from the fields above. */
    fun facts(v: List<String>): List<Pair<String, String>> = listOf(
        VIN to v[3], CIV to v[4], CERT to v[10].uppercase(), "Prima înmatriculare" to v[5],
        "Motor" to listOf(v[6], if (v[6].isEmpty()) v[7] else v[7].lowercase()).filter { it.isNotEmpty() }.joinToString(", "),
        "Putere" to v[8], "Culoare" to v[9],
    ).filter { it.second.isNotEmpty() }
}
