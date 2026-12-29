package ro.pistonel.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

val DOCS = listOf("ITP", "RCA", "Rovinietă")
val SITES = listOf("RAR", "AIDA", "CNAIR") // Who keeps the public record of each document.
val PARTS = listOf("Ulei", "Filtru ulei", "Filtru aer", "Filtru habitaclu", "Filtru combustibil", "Lichid de frână")
val KINDS = listOf("Frâne", "Baterie", "Anvelope", "Distribuție", "Altceva")
const val REV = "Revizie"
val PLANS = listOf(REV, "Frâne", "Anvelope", "Baterie", "Distribuție", "ITP", "Altceva") // What an appointment may be for.
const val LICENCE = "Permis"
const val INVOICES = "Facturi service"
const val VIN = "Serie șasiu"
const val CIV = "Serie CIV"
const val CERT = "Nr. certificat"
val OWN = listOf(LICENCE, "Buletin") // The driver's own papers: kept once and shown on the page of every car.
val CATS = listOf("Talon") + OWN + listOf("Cartea mașinii", "RCA", "ITP", "Altele", INVOICES)
val FACTS = listOf(VIN, CIV, CERT, "Prima înmatriculare", "Motor", "Putere", "Culoare")

/** What stands in [Doc.seen] of the licence when its date was read from the photo. */
const val FROM_PHOTO = "poza"

/** A period that has been paid for and is over. */
class Past(val end: LocalDate, val cost: Long, val firm: String, val len: Int)

class Doc(
    var end: LocalDate? = null, var len: Int = 365, var cost: Long = 0, var firm: String = "",
    var seen: String = "", override var bell: Any? = null, override var from: String? = null, val hist: MutableList<Past> = mutableListOf(),
) : Rings {
    val left: Int? get() = end?.let { Day.left(it) }
}

class Work(var date: LocalDate, var kind: String, var km: Long, var cost: Long, var shop: String = "", var note: String = "") {
    val isRev get() = kind == REV
}

/** An appointment at the service. It is announced so many [days] before; it stays until the person says that they went, or gives it up. */
class Visit(val id: String, var date: LocalDate, var time: String, var kind: String, var shop: String = "", var days: List<Int> = listOf(1), var from: String? = null) {
    val left: Int get() = Day.left(date)
}

/** A photo or a PDF. [src] is its address in the data, "/poze/" and the name of the file; null for the made-up car of the guide. */
class Paper(val cat: String, val src: String?, val pdf: Boolean = false, val name: String? = null, val size: Long? = null, var work: Work? = null) {
    val file: String? get() = src?.takeIf { it.startsWith(DIR) }?.substring(DIR.length)

    companion object {
        const val DIR = "/poze/"
    }
}

class Car(
    val id: String, var name: String, var plate: String, var facts: List<Pair<String, String>> = emptyList(),
    val docs: List<Doc> = DOCS.map { Doc() }, val work: MutableList<Work> = mutableListOf(), val photos: MutableList<Paper> = mutableListOf(),
    var km: Long = 0, var step: Long = 0, override var bell: Any? = null, override var from: String? = null,
    val visits: MutableList<Visit> = mutableListOf(),
) : Rings {
    var next = 0L
    val lastRev: Work? get() = work.firstOrNull { it.isRev }

    /**
     * When the next periodic service is due, counted from the last one. The app knows dates for sure, but not today's mileage:
     * so it counts the days, a year from the last one, and only names the mileage.
     */
    val revLeft: Int? get() = lastRev?.let { Day.left(it.date.plusDays(365)) }

    /** There is something to announce. */
    val hasDates: Boolean get() = lastRev != null || docs.any { it.end != null } || visits.isNotEmpty()

    fun fact(name: String): String = facts.firstOrNull { it.first == name }?.second ?: ""

    fun setFact(name: String, value: String) {
        val all = facts.toMap() + (name to value)
        facts = FACTS.filter { !all[it].isNullOrEmpty() }.map { it to all.getValue(it) } + facts.filter { it.first !in FACTS }
    }

    /** The mileage is the highest one written down; the next service comes a fixed distance after the last one. */
    fun plan() {
        work.sortByDescending { it.date }
        km = work.maxOfOrNull { it.km } ?: 0
        val last = lastRev
        if (last == null) {
            step = 0
            next = 0
        } else {
            if (step == 0L) step = 10000
            next = (if (last.km > 0) last.km else km) + step
        }
    }

    /** The document that runs out first. */
    val nearest: Int get() = docs.indices.minByOrNull { docs[it].left ?: Int.MAX_VALUE } ?: 0

    /** The appointment that comes next. */
    val nextVisit: Visit? get() = visits.filter { it.left >= 0 }.minByOrNull { "${it.date} ${it.time}" }
}

/** Something that announces itself before its day: a document or the periodic service. */
interface Rings {
    var bell: Any?
    var from: String?
}

enum class Bell(val key: String, val title: String, val what: String, val row: String, val days: List<Int>) {
    EARLY("timp", "Din timp", "Cu 30, 7 și 1 zi înainte, plus ultima zi", "Te anunț din timp", listOf(30, 7, 1, 0)),
    LATE("scurt", "Din scurt", "Cu 7 și 1 zi înainte, plus ultima zi", "Te anunț din scurt", listOf(7, 1, 0)),
    ONCE("una", "O singură dată", "Cu 7 zile înainte", "Te anunț o singură dată", listOf(7)),
    NEVER("fara", "Fără notificări", "Vezi zilele rămase doar în aplicație", "Fără notificări", emptyList());

    companion object {
        /** "Din timp" until the person chooses otherwise. Version 1.7 kept an object with a first day and a count. */
        fun of(x: Rings): Bell {
            val b = x.bell
            entries.firstOrNull { it.key == b }?.let { return it }
            if (b !is JSONObject) return EARLY
            return when {
                !b.optBoolean("on") -> NEVER
                b.optInt("times") == 1 && !b.optBoolean("day") -> ONCE
                b.optInt("before") >= 14 -> EARLY
                else -> LATE
            }
        }

        /** Messages whose day has passed are not sent late after a date or a choice is saved. */
        fun from(): String = Day.today.plusDays(if (Day.clock().hour < Reminders.HOUR) 0 else 1).toString()
    }
}

/** Something that was paid, with the day it was paid on. */
class Paid(val date: LocalDate, val cost: Long, val what: String, val isAct: Boolean)

fun paidOn(end: LocalDate, len: Int): LocalDate = minOf(end.minusDays(len.toLong()), Day.today)

/** Everything paid so far: services, current documents and the earlier ones. */
fun Car.paid(): List<Paid> = work.map { Paid(it.date, it.cost, it.kind, false) } + docs.flatMapIndexed { i, d ->
    listOfNotNull(d.end?.let { Paid(paidOn(it, d.len), d.cost, DOCS[i], true) }) + d.hist.map { Paid(paidOn(it.end, it.len), it.cost, DOCS[i], true) }
}

/** All the data of the app, as it is kept on the phone. */
class Garage(private val context: Context) {
    var cars = mutableListOf<Car>()
    var driver = mutableListOf<Paper>()
    var licence = Doc() // The driver's licence: one for all the cars, with only a last day and its notifications.
    var met = false // The first page has been left once.
    var lastCopy: LocalDateTime? = null
    var dirty = false // Something changed after the last copy.
    var broken = false // The file is there but could not be read: nothing is written over it.
    var example = false // The made-up car of the guide is shown; nothing of it is saved.
    private var kept = ""

    val licencePhotos: List<Paper> get() = driver.filter { it.cat == LICENCE && !it.pdf && it.file != null }

    /** There is something to announce. */
    val hasDates: Boolean get() = licence.end != null || cars.any { it.hasDates }

    fun papersOf(car: Car): List<Paper> = car.photos + driver

    // ---------------------------------------------------------------- to and from the file

    private fun pack(p: Paper) = JSONObject().put("cat", p.cat).put("src", p.src).apply {
        if (p.pdf) put("pdf", true)
        put("name", p.name)
        put("size", p.size)
    }

    fun pack(): JSONObject {
        val last = lastCopy?.atZone(ZoneId.systemDefault())?.toInstant()?.let { UTC.format(it) }
        val o = JSONObject().put("version", 2).put("dirty", dirty)
        o.put("me", if (met) JSONObject().put("last", last ?: JSONObject.NULL) else JSONObject.NULL)
        o.put("cars", array(cars) { c ->
            JSONObject().put("id", c.id).put("name", c.name).put("plate", c.plate).put("km", c.km).put("step", c.step).put("bell", c.bell).put("from", c.from)
                .put("facts", array(c.facts) { JSONArray().put(it.first).put(it.second) })
                .put("docs", array(c.docs) { d ->
                    JSONObject().put("end", d.end?.toString() ?: JSONObject.NULL).put("len", d.len).put("cost", d.cost).put("firm", d.firm)
                        .put("seen", d.seen).put("bell", d.bell).put("from", d.from)
                        .put("hist", array(d.hist) { JSONArray().put(it.end.toString()).put(it.cost).put(it.firm).put(it.len) })
                })
                .put("work", array(c.work) { w ->
                    JSONObject().put("date", w.date.toString()).put("kind", w.kind).put("km", w.km).put("cost", w.cost).put("shop", w.shop).put("note", w.note)
                })
                .put("visits", array(c.visits) { v ->
                    JSONObject().put("id", v.id).put("date", v.date.toString()).put("time", v.time).put("kind", v.kind).put("shop", v.shop).put("days", JSONArray(v.days)).put("from", v.from)
                })
                .put("photos", array(c.photos) { p -> pack(p).put("w", p.work?.let { c.work.indexOf(it) } ?: -1) })
        })
        o.put("driver", array(driver) { pack(it) })
        o.put("licence", licence.run { JSONObject().put("end", end?.toString() ?: JSONObject.NULL).put("seen", seen).put("bell", bell).put("from", from) })
        // Read by the phone every morning, for the notifications.
        val own = licence.end?.let { line("driver-licence", LICENCE, tr("Permisul de conducere"), it, false, licence) }
        o.put("reminders", array(cars.flatMap(::remindersOf) + listOfNotNull(own)) { it })
        return o
    }

    private fun line(id: String, name: String, text: String, date: LocalDate, service: Boolean, x: Rings) =
        JSONObject().put("id", id).put("name", tr(name)).put("text", text).put("date", date.toString()).put("service", service)
            .put("days", JSONArray(Bell.of(x).days)).put("from", x.from)

    private fun remindersOf(c: Car): List<JSONObject> {
        val text = listOf(c.name, c.plate).filter { it.isNotEmpty() }.joinToString(", ")
        return c.docs.mapIndexedNotNull { i, d -> d.end?.let { line("${c.id}-$i", DOCS[i], text, it, false, d) } } +
            listOfNotNull(c.lastRev?.let { line("${c.id}-rev", REV, text, it.date.plusDays(365), true, c) }) +
            c.visits.filter { it.days.isNotEmpty() }.map { v ->
                val more = listOf(tr("ora {0}", v.time), v.shop, text).filter { it.isNotEmpty() }.joinToString(", ")
                JSONObject().put("id", "${c.id}-v${v.id}").put("name", tr(v.kind)).put("text", more).put("date", v.date.toString()).put("visit", true).put("days", JSONArray(v.days)).put("from", v.from)
            }
    }

    private fun paper(o: JSONObject, work: List<Work>): Paper {
        val cat = when (val was = o.getString("cat")) {
            "Asigurare" -> "RCA"
            "Carte de identitate" -> "Cartea mașinii" // Its name until version 1.23, too close to the driver's own card.
            else -> was
        }
        return Paper(cat, o.text("src"), o.optBoolean("pdf"), o.text("name"), if (o.isNull("size")) null else o.getLong("size"), work.getOrNull(o.optInt("w", -1)))
    }

    private fun doc(o: JSONObject) = Doc(
        o.text("end")?.let(LocalDate::parse), o.optInt("len").takeIf { it > 0 } ?: 365, o.optLong("cost"), o.text("firm") ?: "", o.text("seen") ?: "",
        o.opt("bell").takeIf { it != JSONObject.NULL }, o.text("from"),
        o.optJSONArray("hist").list { h, i ->
            val a = h.getJSONArray(i)
            Past(LocalDate.parse(a.getString(0)), a.optLong(1), if (a.isNull(2)) "" else a.optString(2), a.optInt(3).takeIf { it > 0 } ?: 365)
        }.toMutableList(),
    )

    fun unpack(o: JSONObject) {
        val me = o.optJSONObject("me")
        met = me != null
        lastCopy = me?.text("last")?.let { LocalDateTime.ofInstant(Instant.parse(it), ZoneId.systemDefault()) }
        dirty = o.optBoolean("dirty")
        driver = o.optJSONArray("driver").list { a, i -> paper(a.getJSONObject(i), emptyList()) }.toMutableList()
        licence = o.optJSONObject("licence")?.let(::doc) ?: Doc()
        cars = o.optJSONArray("cars").list { a, i -> car(a.getJSONObject(i), o.optInt("version")) }.toMutableList()
    }

    private fun car(o: JSONObject, version: Int): Car {
        val work = o.optJSONArray("work").list { a, i ->
            val w = a.getJSONObject(i)
            Work(LocalDate.parse(w.getString("date")), w.getString("kind"), w.optLong("km"), w.optLong("cost"), w.text("shop") ?: "", w.text("note") ?: "")
        }
        val facts = o.optJSONArray("facts").list { a, i ->
            val f = a.getJSONArray(i)
            val name = if (f.getString(0) == "Serie certificat") CERT else f.getString(0) // Its name until version 1.13.
            // Until version 2.3 the engine and the colour stayed in the language in which the car was added.
            name to if (version < 2 && name in listOf("Motor", "Culoare")) Say.kept(f.optString(1), "hu", "en") else f.optString(1)
        }
        return Car(
            o.getString("id"), o.text("name") ?: "", o.text("plate") ?: "", facts,
            oneInsurance(o.optJSONArray("docs").list { a, i -> doc(a.getJSONObject(i)) }), work.toMutableList(),
            o.optJSONArray("photos").list { a, i -> paper(a.getJSONObject(i), work) }.toMutableList(),
            o.optLong("km"), o.optLong("step"), o.opt("bell").takeIf { it != JSONObject.NULL }, o.text("from"),
            o.optJSONArray("visits").list { a, i ->
                val v = a.getJSONObject(i)
                Visit(v.getString("id"), LocalDate.parse(v.getString("date")), v.text("time") ?: "09:00", v.getString("kind"), v.text("shop") ?: "", v.optJSONArray("days").list { d, q -> d.getInt(q) }, v.text("from"))
            }.toMutableList(),
        ).apply { plan() }
    }

    /** Until version 1.10 "Asigurare" stood third, beside the RCA; they are the same thing, so what was written there joins the RCA. */
    private fun oneInsurance(docs: List<Doc>): List<Doc> {
        if (docs.size < 4) return docs + List(maxOf(0, DOCS.size - docs.size)) { Doc() }
        val (itp, rca, other, road) = docs
        val all = LinkedHashMap<LocalDate, Past>()
        for (d in listOf(rca, other)) for (h in listOfNotNull(d.end?.let { Past(it, d.cost, d.firm, d.len) }) + d.hist) {
            val old = all[h.end]
            if (old == null || (old.cost == 0L && h.cost != 0L)) all[h.end] = h
        }
        val list = all.values.sortedByDescending { it.end }
        val last = list.firstOrNull()
        if (road.from.isNullOrEmpty()) road.from = Bell.from() // The vignette changes its place in the list, and what was already announced is not announced again.
        val base = if (last == null || rca.end == last.end || other.end == null) rca else other.apply { seen = "" }
        if (last != null) base.apply {
            end = last.end
            cost = last.cost
            firm = last.firm
            len = last.len
            hist.clear()
            hist.addAll(list.drop(1))
        }
        return listOf(itp, base, road)
    }

    // ---------------------------------------------------------------- saving

    fun readBack() {
        val text = Store.load(context)
        if (text.isEmpty()) {
            cars = mutableListOf()
            driver = mutableListOf()
            licence = Doc()
            return
        }
        val o = JSONObject(text)
        Store.keepOld(context)
        unpack(o)
        val now = pack()
        kept = bare(now)
        if (now.toString() != text) Store.save(context, now.toString()) // Written by an older version: the notifications need the new form at once.
    }

    /** Only looks at what is saved, for the widget; nothing is written. */
    fun peek(): Garage = apply {
        val text = Store.load(context)
        if (text.isNotEmpty()) unpack(JSONObject(text))
    }

    private fun bare(o: JSONObject) = JSONObject(o, arrayOf("version", "me", "cars", "driver", "licence", "reminders")).toString()

    /** False when the phone did not write the data. */
    fun persist(): Boolean {
        if (example || broken) return true
        val o = pack()
        val now = bare(o)
        if (now == kept) return true
        if (kept.isNotEmpty()) {
            val old = JSONObject(kept)
            if (listOf("cars", "driver", "licence").any { old.opt(it)?.toString() != o.get(it).toString() }) {
                dirty = true
                o.put("dirty", true)
            }
        }
        try {
            Store.save(context, o.toString())
        } catch (e: Exception) {
            android.util.Log.e("Pistonel", "Salvarea datelor a eșuat", e)
            return false
        }
        kept = now
        return true
    }

    /** Files nothing uses any more. */
    fun sweep() = Files.clean(context, (cars.flatMap { it.photos } + driver).mapNotNull { it.file }.toSet())

    companion object {
        private val UTC = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneId.of("UTC"))

        fun newId(): String = System.currentTimeMillis().toString(36) + (1..5).map { "0123456789abcdefghijklmnopqrstuvwxyz".random() }.joinToString("")

        private fun <T> array(list: List<T>, one: (T) -> Any) = JSONArray().apply { list.forEach { put(one(it)) } }

        private fun <T> JSONArray?.list(one: (JSONArray, Int) -> T): List<T> = if (this == null) emptyList() else (0 until length()).map { one(this, it) }

        private fun JSONObject.text(key: String): String? = if (isNull(key)) null else getString(key)
    }
}

/** A made-up car, shown only while the guide runs. */
fun sampleCar(): Car {
    fun ago(n: Int) = Day.today.minusDays(n.toLong())
    fun doc(left: Int, cost: Long, firm: String, vararg hist: Triple<Int, Long, String>) =
        Doc(ago(-left), 365, cost, firm, ago(1).toString(), hist = hist.map { Past(ago(it.first), it.second, it.third, 365) }.toMutableList())
    val station = tr("Stația din cartier")
    val one = tr("Asigurător 1")
    val two = tr("Asigurător 2")
    val mine = tr("Service-ul meu")
    val oil = "Ulei, Filtru ulei"
    val air = "Ulei, Filtru ulei, Filtru aer"
    val work = mutableListOf(
        Work(ago(158), REV, 207700, 780, mine, "$air, Filtru habitaclu"),
        Work(ago(246), "Frâne", 203900, 1240, mine, tr("Plăcuțe și discuri față")),
        Work(ago(402), "Baterie", 197200, 620, "", "70 Ah"),
        Work(ago(523), REV, 192700, 690, mine, oil),
        Work(ago(655), "Distribuție", 186400, 2350, mine, tr("Kit cu pompă de apă")),
        Work(ago(890), REV, 176800, 1180, "", "$air, Filtru combustibil"),
        Work(ago(1150), "Anvelope", 166000, 2080, "", tr("Patru anvelope de iarnă")),
        Work(ago(1255), REV, 161900, 590, "", oil),
        Work(ago(1480), "Frâne", 152900, 980),
        Work(ago(1620), REV, 147300, 720, "", "$air, Filtru combustibil"),
        Work(ago(1800), "Altceva", 141000, 1450, "", tr("Ambreiaj")),
        Work(ago(1990), REV, 133100, 540, "", oil),
        Work(ago(2350), REV, 121800, 860, "", "$air, Filtru combustibil"),
        Work(ago(2590), "Anvelope", 112000, 1760),
        Work(ago(2720), REV, 107900, 480, "", oil),
        Work(ago(2900), "Baterie", 101000, 480),
        Work(ago(3085), REV, 93600, 610, "", oil),
        Work(ago(3240), "Distribuție", 87500, 1900),
        Work(ago(3450), REV, 79400, 440, "", oil),
        Work(ago(3810), REV, 71800, 690, "", "$air, Filtru combustibil"),
        Work(ago(3930), "Frâne", 66100, 760, "", tr("Plăcuțe spate")),
        Work(ago(4120), "Anvelope", 58900, 1320),
        Work(ago(4170), REV, 57300, 410, "", oil),
        Work(ago(4530), REV, 44200, 520, "", oil),
        Work(ago(4640), "Altceva", 39800, 390, "", tr("Bujii incandescente")),
        Work(ago(4890), REV, 30100, 340, "", oil),
        Work(ago(5250), REV, 15200, 360),
    )
    return Car(
        "exemplu", tr("Mașină de exemplu"), "B 000 EXE",
        listOf(
            VIN to "EXEMPLU0000000001", CIV to "X000001", "Prima înmatriculare" to "2011",
            "Motor" to tr("1.461 cm³, motorină"), "Putere" to "66 kW", "Culoare" to tr("Gri"),
        ),
        listOf(
            doc(143, 180, station, Triple(222, 160, station), Triple(952, 140, ""), Triple(1682, 120, ""), Triple(2412, 110, ""), Triple(3142, 100, "")),
            doc(
                12, 940, one, Triple(353, 870, one), Triple(718, 1120, two), Triple(1083, 980, two), Triple(1448, 860, one), Triple(1813, 790, one),
                Triple(2178, 740, one), Triple(2543, 690, ""), Triple(2908, 650, ""), Triple(3273, 620, ""),
            ),
            doc(
                236, 254, "", Triple(129, 254, ""), Triple(494, 140, ""), Triple(859, 140, ""), Triple(1224, 140, ""), Triple(1589, 135, ""),
                Triple(1954, 135, ""), Triple(2319, 130, ""), Triple(2684, 130, ""), Triple(3049, 130, ""),
            ),
        ),
        work,
        mutableListOf(
            Paper("Talon", null), Paper("Cartea mașinii", null), Paper("RCA", null), Paper("ITP", null),
            Paper(INVOICES, null, work = work[0]), Paper(INVOICES, null, work = work[1]),
        ),
        visits = mutableListOf(Visit("1", workday(ago(-9)), "09:00", "Frâne", mine), Visit("2", workday(ago(-73)), "10:30", "Anvelope", "")),
    ).apply { plan() }
}

private fun workday(day: LocalDate): LocalDate = if (day.dayOfWeek.value > 5) day.plusDays(8L - day.dayOfWeek.value) else day

/** Digits only: "207.700" is 207700. */
fun digits(text: String?): Long = text.orEmpty().filter { it in '0'..'9' }.take(15).toLongOrNull() ?: 0

/** "940,50" is 940 lei, "1.240" is 1240. */
fun money(text: String?): Long = digits(text.orEmpty().trim().replace(Regex("[.,]\\d{1,2}$"), ""))
