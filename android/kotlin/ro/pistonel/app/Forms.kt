package ro.pistonel.app

import android.net.Uri
import android.view.Gravity
import android.view.View
import java.io.File
import java.time.LocalDate

/** Everything that is written, chosen or asked in the panel that rises from below. */
class Forms(private val app: Shell) {
    private val panel get() = app.panel
    private val garage get() = app.garage
    private val host get() = app.host

    // ---------------------------------------------------------------- saving

    private fun Stack.saver(text: String, face: android.graphics.drawable.Drawable = Look.main(18), tone: Int = Look.onMain, top: Int = 4, save: (SaveButton) -> Unit): SaveButton {
        lateinit var b: SaveButton
        b = SaveButton(text, face, tone) { save(b) }
        return add(b, FILL, 52, top = top)
    }

    /** The button draws a tick, then the panel leaves and the change plays on the page. */
    private fun done(b: SaveButton, then: () -> Unit) = b.finish {
        panel.shut()
        if (Kit.lively) app.postDelayed(then, 180) else then()
    }

    private fun Stack.two(a: View, b: View, bottom: Number = 12) = add(row {
        gravity = Gravity.TOP
        add(a, 0, right = 10, share = 1f)
        add(b, 0, share = 1f)
    }, bottom = bottom)

    private fun Stack.title(text: String, top: Number = 0) = add(Txt(text, Look.t(19, 600, gap = -.025f)), top = top, bottom = 12)

    private fun tip(text: String, tone: Int = Look.muted) = Txt(text, Look.t(13, tone = tone))

    // ---------------------------------------------------------------- a periodic service, in three questions

    /** [v]: the appointment it was made at. */
    fun service(c: Car, v: Visit? = null) {
        val last = c.lastRev
        val had = PARTS.filter { last?.note.orEmpty().lowercase().contains(it.lowercase()) }
        val step = if (c.step > 0) c.step else 10000
        val steps = (listOf(10000L, 15000L, 20000L) + step).distinct().sorted().take(4)
        var at = 0
        lateinit var turn: (Int) -> Unit
        val bag = Bag()
        val went = dayOf(v)
        val ago = (-Day.left(went)).let { if (it < 2) "$it" else "x" }
        val day = DayField(tr("Data"), went, Look.field)
        val km = Huge(tr("Kilometri"), c.km, "km", 9, true)
        val parts = Ticks(PARTS, had.ifEmpty { PARTS.take(2) })
        val cost = Huge(tr("Cost, în lei"), 0, tr("lei"), 7, true)
        val shop = Field(tr("Unde, dacă vrei să ții minte"), v?.shop?.ifEmpty { null } ?: last?.shop ?: "", Look.field, most = 50)
        val next = tip("", Look.c("1f6f52", "b9e2ca"))
        lateinit var stepPick: Picks
        fun promise() {
            val old = last != null && day.day < last.date
            next.say(if (old) tr("E mai veche decât ultima, așa că intră doar în istoric") else tr("Vine la {0} km sau pe {1}", Say.nr(km.number + stepPick.value.toLong()), Say.full(day.day.plusYears(1))))
        }
        stepPick = Picks(steps.map { "$it" to Say.nr(it) }, "$step") { promise() }
        panel.show(tr(REV)) {
            val pace = add(Pace { turn(at - 1) }, FILL, 44, top = -4, bottom = 6)
            val past = Fold(col { add(day, top = 12) }, ago == "x")
            val pages = listOf(
                col {
                    title(tr("Când ai făcut revizia?"))
                    add(Picks(listOf("0" to tr("Azi"), "1" to tr("Ieri"), "x" to tr("Altă zi")), ago) {
                        panel.glide { past.set(it == "x", true) }
                        if (it != "x") day.day = Day.today.minusDays(it.toLong())
                    })
                    add(past)
                    title(tr("La câți kilometri?"), 26)
                    add(km, FILL, 78)
                    if (last != null && last.km > 0) add(tip(tr("Ultima a fost la {0} km", Say.nr(last.km))), left = 2, top = 14, right = 2)
                },
                col {
                    title(tr("Ce s-a schimbat?"))
                    add(parts)
                    if (had.isNotEmpty()) add(tip(tr("Am bifat ce s-a schimbat data trecută")), left = 2, top = 12, right = 2)
                },
                col {
                    title(tr("Cât a costat?"))
                    add(cost, FILL, 78, bottom = 14)
                    add(shop, bottom = 12)
                    add(attach(bag))
                    title(tr("Următoarea revizie peste"), 26)
                    add(stepPick)
                    add(next, left = 2, top = 12, right = 2)
                },
            )
            add(pile { pages.forEachIndexed { i, p -> add(p).visibility = if (i == 0) View.VISIBLE else View.GONE } }.apply { minimumHeight = 316.dp }.mark("ask"))
            val b = saver(tr("Continuă"), Look.forest(18), top = 16) { b ->
                if (bag.busy) return@saver
                if (at == 0 && !km.check()) return@saver
                if (at < 2) {
                    Kit.buzz(b)
                    return@saver turn(at + 1)
                }
                val w = Work(minOf(day.day, Day.today), REV, km.number, cost.number, shop.text, parts.value)
                done(b) { keep(c, w, bag, stepPick.value.toLong(), v) }
            }
            turn = { n ->
                val by = if (n > at) 40.dpf else -40.dpf
                at = n
                panel.glide {
                    pages.forEachIndexed { i, p -> p.visibility = if (i == n) View.VISIBLE else View.GONE }
                    pace.at(n)
                    b.say(if (n < 2) tr("Continuă") else tr("Salvează revizia"))
                    if (n == 2) promise()
                }
                pages[n].slideIn(by)
                panel.toTop()
            }
        }
    }

    /** The day somebody went to an appointment: its own, unless they went before it. */
    private fun dayOf(v: Visit?) = minOf(v?.date ?: Day.today, Day.today)

    private fun keep(c: Car, w: Work, bag: Bag, step: Long = 0, v: Visit? = null) {
        over(c, v)
        c.photos += bag.papers.onEach { it.work = w }
        c.work += w
        c.work.sortByDescending { it.date }
        if (w.isRev) c.from = Bell.from()
        if (step > 0 && c.lastRev === w) c.step = step
        c.plan()
        app.refresh()
        if (w.date.year != Day.today.year) History.open(app, if (w.isRev) Log.REV else Log.FIX, w.date.year)
    }

    // ---------------------------------------------------------------- a repair

    fun repair(c: Car, v: Visit? = null) {
        val bag = Bag()
        val went = dayOf(v)
        val day = DayField(tr("Data"), went, Look.field)
        val kind = KindPicks(v?.kind ?: "Frâne")
        val cost = Field(tr("Cost, în lei"), "", Look.field, Keys.NUMBER, 12, true, true)
        val km = Field(tr("Kilometri"), if (c.km > 0) Say.nr(c.km) else "", Look.field, Keys.NUMBER, 9, true)
        val shop = Field(tr("Făcut la"), v?.shop ?: "", Look.field, most = 50)
        val note = Field(tr("Piese și detalii"), "", Look.field, most = 120)
        var now = went == Day.today
        panel.show(tr("Adaugă o reparație")) {
            val past = Fold(col { add(day, top = 14, bottom = -2) }, !now)
            add(lightSeg(listOf("now" to tr("Făcută azi"), "past" to tr("Mai demult")), if (now) "now" else "past", true) { v, _ ->
                now = v == "now"
                panel.glide { past.set(!now, true) }
                if (!now && km.text == "${c.km}") km.write("") else if (now && km.text.isEmpty() && c.km > 0) km.write("${c.km}")
            }, FILL, 52)
            add(past)
            add(kind.mark("kinds"), top = 14, bottom = 16)
            two(cost, km)
            add(shop, bottom = 12)
            add(note, bottom = 12)
            add(attach(bag), bottom = 12)
            saver(tr("Salvează"), Look.navy(18), Look.c("ffffff", "18264a")) { b ->
                if (bag.busy || !cost.check()) return@saver
                val w = Work(if (now) Day.today else minOf(day.day, Day.today), kind.value, digits(km.text), money(cost.text), shop.text, note.text)
                done(b) { keep(c, w, bag, v = v) }
            }
        }
    }

    /** Correcting a service that is already written down: everything on one page, with what is known filled in. */
    fun mend(c: Car, w: Work, year: Int) {
        val rev = w.isRev
        val had = w.note.split(", ").filter { it.isNotEmpty() }
        val kind = KindPicks(w.kind)
        val day = DayField(tr("Data"), w.date, Look.field)
        val cost = Field(tr("Cost, în lei"), if (w.cost > 0) Say.nr(w.cost) else "", Look.field, Keys.NUMBER, 12, true)
        val km = Field(tr("Kilometri"), if (w.km > 0) Say.nr(w.km) else "", Look.field, Keys.NUMBER, 9, true, rev)
        val shop = Field(tr("Făcut la"), w.shop, Look.field, most = 50)
        val note = Field(tr("Piese și detalii"), w.note, Look.field, most = 120)
        val parts = Ticks((PARTS + had).distinct(), had)
        val log = if (rev) Log.REV else Log.FIX
        panel.show(tr(if (rev) "Modifică revizia" else "Modifică reparația")) {
            if (!rev) add(kind, bottom = 16)
            add(day, bottom = 12)
            two(cost, km)
            if (rev) {
                add(Txt(tr("Ce s-a schimbat"), Look.t(12, tone = Look.muted)), left = 2, top = 13, bottom = 8)
                add(parts, bottom = 16)
            }
            add(shop, bottom = 12)
            if (!rev) add(note, bottom = 12)
            saver(tr("Salvează"), if (rev) Look.forest(18) else Look.navy(18), if (rev) Look.onMain else Look.c("ffffff", "18264a")) { b ->
                if (!km.check()) return@saver
                done(b) {
                    // The same entry is changed in place, so its invoices stay with it.
                    val date = minOf(day.day, Day.today)
                    if (rev && w.date != date) c.from = Bell.from()
                    w.date = date
                    if (!rev) w.kind = kind.value
                    w.km = digits(km.text)
                    w.cost = money(cost.text)
                    w.shop = shop.text
                    w.note = if (rev) parts.value else note.text
                    c.work.sortByDescending { it.date }
                    c.plan()
                    app.refresh()
                    History.open(app, log, date.year)?.show(w, true)
                }
            }
            add(ghostButton(tr("Înapoi la istoric")) { History.open(app, log, year) }, FILL, 52, top = 10)
        }
    }

    // ---------------------------------------------------------------- an appointment

    fun month(c: Car, month: LocalDate) {
        Kit.buzz(app)
        panel.show("", tr(Shell.PLAN)) { add(MonthView(app, c, month).mark("month plan")) }
    }

    /** A new one, or [v] moved to another day. */
    fun plan(c: Car, v: Visit? = null, day: LocalDate? = null) {
        val week = Day.today.plusDays(7)
        val start = v?.date ?: day ?: if (week.dayOfWeek.value > 5) week.plusDays(8L - week.dayOfWeek.value) else week
        val tip = tip("")
        val rings = Several(listOf(3 to tr("cu 3 zile înainte"), 1 to tr("cu o zi înainte"), 0 to tr("în ziua aceea")), v?.days ?: listOf(1))
        lateinit var kind: PlanPicks
        lateinit var date: DayField
        lateinit var hour: HourField
        fun check() {
            // Those that would come too late, or whose day has passed.
            val from = LocalDate.parse(Bell.from())
            rings.close(listOf(3, 1, 0).filter { date.day.minusDays(it.toLong()) < from || it == 0 && hour.hour <= "%02d:00".format(Reminders.HOUR) }.toSet())
            val rev = kind.value == REV
            val end = if (rev) c.lastRev?.date?.plusDays(365) else if (kind.value in DOCS) c.docs[DOCS.indexOf(kind.value)].end else null
            val late = end != null && date.day > end
            tip.visibility = if (end == null) View.GONE else View.VISIBLE
            if (end == null) return
            tip.setTextColor(if (late) Look.c("b8400a", "f6b797") else Look.muted)
            val text = if (rev) (if (late) "E după termenul reviziei, {0}" else "Revizia trebuie făcută până pe {0} sau la {1} km") else if (late) "E după ce expiră ITP, {0}" else "ITP expiră pe {0}"
            tip.say(tr(text, Say.shortLong(end), Say.nr(c.next)))
        }
        kind = PlanPicks(v?.kind ?: REV) { panel.glide(::check) }
        date = DayField(tr("Data"), maxOf(start, Day.today), Look.field, null, Day.today) { panel.glide(::check) }
        hour = HourField(tr("Ora"), v?.time ?: "09:00", Look.field, ::check)
        val shop = Field(tr("Unde"), v?.shop ?: c.work.firstOrNull { it.shop.isNotEmpty() }?.shop ?: "", Look.field, most = 50)
        panel.show(tr("Programare")) {
            add(Txt(tr("Ce ai de făcut"), Look.t(12, tone = Look.muted)), left = 2, bottom = 7)
            add(kind.mark("plan kinds"), bottom = 14)
            add(date)
            add(tip, left = 2, top = 8, right = 2)
            add(row {
                add(hour, 0, right = 10, share = 1f)
                add(shop, 0, share = 1.6f)
            }, top = 12, bottom = 14)
            add(Txt(tr("Te anunț, la 9 dimineața"), Look.t(12, tone = Look.muted)), left = 2, bottom = 7)
            add(rings, bottom = 16)
            saver(tr(if (v == null) "Pune în calendar" else "Salvează"), Look.forest(18)) { b ->
                done(b) {
                    val x = v ?: Visit(Garage.newId(), date.day, hour.hour, kind.value).also { c.visits += it }
                    if (x.date != date.day) host.dropNotice(c, x)
                    x.date = date.day
                    x.time = hour.hour
                    x.kind = kind.value
                    x.shop = shop.text
                    x.days = rings.value
                    x.from = Bell.from()
                    app.refresh()
                    if (x.days.isNotEmpty()) host.askNotify()
                }
            }
        }
        check()
    }

    private fun over(c: Car, v: Visit?) {
        if (v != null && c.visits.remove(v)) host.dropNotice(c, v)
    }

    fun visit(c: Car, v: Visit) = panel.show(tr(v.kind)) {
        add(visitFace(v), bottom = 8)
        add(fact(tr("Data"), Say.fullLong(v.date) + ", " + Say.weekday(v.date), false))
        add(fact(tr("Ora"), v.time, true))
        if (v.shop.isNotEmpty()) add(fact(tr("Unde"), v.shop, true))
        add(mainButton(tr("Am fost, notez lucrarea"), "check") { if (v.kind == REV) service(c, v) else if (v.kind in DOCS) document(c, DOCS.indexOf(v.kind), false, v) else repair(c, v) }.mark("went"), FILL, 52, top = 10)
        add(ghostButton(tr("Mut programarea")) { plan(c, v) }, FILL, 52, top = 10)
        add(sureButton(tr("Renunț la ea"), tr("Apasă încă o dată ca să ștergi"), { text, tap -> ghostButton(text, bad = true, tap = tap) }) {
            over(c, v)
            panel.shut()
            app.refresh()
        }, FILL, 52, top = 10)
    }

    // ---------------------------------------------------------------- a document

    /** Adding, renewing or correcting a document. The length only suggests the last day, which can always be changed. */
    fun document(c: Car, i: Int, fix: Boolean, v: Visit? = null) {
        val d = c.docs[i]
        val left = d.left
        val name = tr(if (i == 2) "rovinieta" else DOCS[i])
        val from = if (fix) d.end!!.minusDays(d.len.toLong()) else Day.today.plusDays(maxOf(0, left ?: 0).toLong())
        var len = if (fix) d.len else 365
        val names = if (i == 0) listOf("182" to tr("6 luni"), "365" to tr("Un an"), "730" to tr("2 ani")) else listOf("30" to tr("O lună"), "182" to tr("6 luni"), "365" to tr("Un an"))
        val end = DayField(tr("Valabil până pe"), if (fix) d.end!! else from.plusDays(len.toLong()), Look.sage, null)
        val cost = Field(tr("Cost, în lei"), if (fix && d.cost > 0) Say.nr(d.cost) else "", Look.sage, Keys.NUMBER, 12, true)
        val firm = Field(if (i == 0) tr("Stație") else tr("Firmă"), v?.shop?.ifEmpty { null } ?: d.firm, Look.sage, small = true)
        panel.show(tr(if (fix) "Modifică {0}" else if (left == null) "Adaugă {0}" else "Reînnoiește {0}", name)) { add(col {
            mark("form")
            add(Seg(names, "$len", Face(18, "bg " + Look.s("edf1e8", "425751")), Look.main(15), Look.t(14, 600, Look.onMain), Look.t(14, 500)) { v, _ ->
                len = v.toInt()
                end.day = from.plusDays(v.toLong())
            }, FILL, 52, bottom = 14)
            add(end, bottom = 12)
            two(cost, firm)
            saver(tr("Salvează"), top = 16) { b ->
                done(b) {
                    over(c, v)
                    val moved = d.end != end.day
                    if (moved) d.from = Bell.from()
                    val was = d.end
                    if (!fix && was != null) d.hist.add(0, Past(was, d.cost, d.firm, d.len))
                    if (!fix || moved) d.seen = ""
                    d.end = end.day
                    d.len = maxOf(1, len, Day.left(end.day))
                    d.cost = money(cost.text)
                    d.firm = firm.text
                    app.front = i
                    app.refresh()
                    host.askNotify()
                }
            }
            if (fix) add(sureButton(tr("Șterge actul acesta"), tr("Apasă încă o dată ca să ștergi"), { text, tap -> ghostButton(text, bad = true, tap = tap) }) {
                val h = d.hist.removeFirstOrNull()
                d.from = Bell.from()
                d.end = h?.end
                d.len = h?.len ?: 365
                d.cost = h?.cost ?: 0
                d.firm = h?.firm ?: ""
                d.seen = ""
                panel.shut()
                app.front = -1
                app.refresh()
            }, FILL, 52, top = 10)
        }) }
    }

    // ---------------------------------------------------------------- the driving licence

    /** Only its last day. A new photo of it fills the day by itself. */
    fun licence(c: Car) {
        val d = garage.licence
        val end = DayField(tr("Valabil până pe"), d.end ?: Day.today.plusYears(10), Look.sage, null)
        panel.show(tr(if (d.end == null) "Adaugă {0}" else "Modifică {0}", tr("permisul"))) { add(col {
            add(end)
            saver(tr("Salvează"), top = 16) { b ->
                done(b) {
                    expires(end.day, "")
                    app.front = DOCS.size
                    app.refresh()
                    host.askNotify()
                }
            }
            if (d.end != null) add(sureButton(tr("Șterge data"), tr("Apasă încă o dată ca să ștergi"), { text, tap -> ghostButton(text, bad = true, tap = tap) }) {
                garage.licence = Doc(bell = d.bell)
                panel.shut()
                app.front = -1
                app.refresh()
            }, FILL, 52, top = 10)
        }) }
    }

    private fun expires(day: LocalDate, seen: String) = garage.licence.run {
        if (end != day) from = Bell.from()
        end = day
        this.seen = seen
    }

    /** Its photos that are already in the app, each group of them read only once: a day deleted by the person does not come back. */
    fun readLicence() {
        val photos = garage.licencePhotos
        val names = photos.joinToString(" ") { it.file!! }
        if (garage.example || names.isEmpty() || names == host.store.getString(LICENCE_READ, "")) return
        host.store.edit().putString(LICENCE_READ, names).apply()
        find(photos) { day -> if (day != null) settle(day) }
    }

    private fun find(photos: List<Paper>, got: (LocalDate?) -> Unit) = host.reader.until(photos.mapNotNull { Files.photo(host, it.file) }.map(Uri::fromFile), got)

    /** Written once nothing is open over the page, so that nothing changes under a finger; an older licence never replaces a newer one. */
    private fun settle(day: LocalDate) {
        if (app.moving || app.busy) return Unit.also { app.postDelayed({ settle(day) }, 500) }
        if (garage.driver.none { it.cat == LICENCE } || garage.licence.end.let { it != null && it >= day }) return
        expires(day, FROM_PHOTO)
        app.refresh()
        host.askNotify()
    }

    /** Asked for by the person, so the answer is said also when nothing was found. */
    fun askLicence(c: Car) {
        host.store.edit().putString(LICENCE_READ, garage.licencePhotos.joinToString(" ") { it.file!! }).apply()
        panel.show(tr(LICENCE)) { add(hint(tr("Citesc permisul. Durează câteva secunde.")), left = 2, right = 2) }
        val mine = panel.body
        find(garage.licencePhotos) { day ->
            if (panel.body !== mine || !panel.isOpen) return@find
            if (day == null) return@find panel.show(tr(LICENCE)) {
                add(wrong(tr("Nu am găsit data în poză. Scrie-o tu sau fotografiază din nou fața permisului.")), bottom = 16, left = 2, right = 2)
                add(mainButton(tr("Scrie data")) { licence(c) }, FILL, 52)
                add(ghostButton(tr("Mai fotografiază una"), "cam") { shoot(c, LICENCE, true) }, FILL, 52, top = 10)
            }
            Kit.buzz(app)
            expires(day, FROM_PHOTO)
            app.front = DOCS.size
            panel.shut()
            app.refresh()
            host.askNotify()
        }
    }

    // ---------------------------------------------------------------- notifications

    private var allow: View? = null

    fun bell(x: Rings, name: String, left: Int, service: Boolean) {
        val late = Day.today.plusDays(left - 7L) < LocalDate.parse(Bell.from()) // The only message of "una" would have come already.
        val now = Bell.of(x)
        val dots = ArrayList<View>()
        panel.show(tr("Notificări {0}", name)) {
            Bell.entries.forEachIndexed { i, b ->
                if (i > 0) add(View(context).apply { setBackgroundColor(if (service) Look.c("bdd4c9", "3b5349") else Look.c("cfd5de", "516c65")) }, FILL, 1)
                add(row {
                    minimumHeight = if (i > 0) 67.dp else 68.dp
                    add(col {
                        add(Txt(tr(b.title), Look.t(15, if (b == now) 500 else 450)))
                        val more = if (b == Bell.ONCE && late) tr(if (service) ", de la următoarea revizie" else ", de la următoarea reînnoire") else ""
                        add(Txt(tr(b.what) + more, Look.t(13, 400, Look.muted)), top = 3)
                    }, 0, right = 14, share = 1f)
                    val face = if (service) Face(99, "bg " + Look.s("1f6f52", "6fc39f")) else Look.main(99)
                    add(pile {
                        background = face
                        add(Sign("check", 14, if (service) Look.c("ffffff", "0e2019") else Look.onMain, 2.6f), 14, 14, at = MIDDLE)
                        alpha = if (b == now) 1f else 0f
                    }.also(dots::add), 24, 24)
                    contentDescription = tr(b.title) + ", " + tr(b.what)
                    isSelected = b == now
                }.press(.985f) {
                    if (it.tag == "off") return@press
                    dots.forEachIndexed { q, v -> if (Kit.lively) v.animate().alpha(if (q == i) 1f else 0f).setDuration(200).start() else v.alpha = if (q == i) 1f else 0f }
                    x.bell = b.key
                    x.from = Bell.from()
                    Kit.buzz(it)
                    if (b.days.isNotEmpty()) host.askNotify()
                    val end = {
                        if (it.isAttachedToWindow) panel.shut()
                        app.refresh()
                    }
                    if (Kit.lively) app.postDelayed(end, 320) else end()
                }, top = if (i > 0) 0 else -6)
            }
            allow = add(row {
                add(Txt(tr("Notificările Pistonel sunt oprite în telefon."), Look.t(13, tone = Look.bad)), 0, right = 12, share = 1f)
                add(button(tr("Pornește-le"), null, Face(20, "bg " + Look.s("eceff4", "425751")), Look.ink) { host.allowNotify() }.pad(16, 0), WRAP, 44)
            }, left = 2, top = 8, right = 2)
        }
        bellAllowed()
    }

    /** Also when the person comes back from the phone's settings. */
    fun bellAllowed() {
        allow?.visibility = if (host.canNotify()) View.GONE else View.VISIBLE
    }

    // ---------------------------------------------------------------- photos and PDFs

    /** Files put next to a service before it is saved. */
    private class Bag {
        val papers = ArrayList<Paper>()
        var busy = false
    }

    /** Reads the chosen files away from the screen; gives back what could be used and the names of the others. */
    private fun take(camera: Boolean, many: Boolean, cat: String, work: Work? = null, start: () -> Unit = {}, got: (List<Paper>, List<String>) -> Unit) = host.pick(camera, many) { uris: List<Uri> ->
        start()
        host.work.execute {
            val read = uris.map { it to Intake.read(host, it, cat, work) }
            val good = read.mapNotNull { it.second }
            good.forEach { p -> if (!p.pdf) Files.photo(host, p.file)?.let(Photos::small) }
            val bad = read.filter { it.second == null }.map { Intake.name(host, it.first) }
            host.runOnUiThread { if (!host.isDestroyed) got(good, bad) }
        }
    }

    private fun notOpened(names: List<String>) = tr("Nu am putut deschide {0}. Merg poze și PDF-uri.", names.joinToString(", "))

    private fun attach(bag: Bag) = col {
        add(Txt(tr("Factura, dacă o ai"), Look.t(12, tone = Look.muted)), left = 2, bottom = 7)
        val got = col()
        fun one(text: String, sign: String, camera: Boolean) = row {
            gravity = MIDDLE
            background = Face(17, Look.s("bg ffffff; line 1 ccd3de", "bg 34433f; line 1 4f605c"))
            add(Sign(sign, 19, Look.faint), right = 8)
            add(Txt(text, Look.t(14, 550), lines = 1))
            contentDescription = tr(if (camera) "Fă o poză la factură" else "Alege o poză sau un PDF")
        }.press {
            take(camera, !camera, INVOICES, start = { bag.busy = true }) { good, bad ->
                bag.busy = false
                bag.papers += good
                Kit.buzz(app)
                if (got.isAttachedToWindow) panel.glide { showBag(got, bag, bad) }
                if (got.isAttachedToWindow && got.childCount > 0) panel.reveal(got.getChildAt(got.childCount - 1))
            }
        }
        two(one(tr("Fă o poză"), "cam", true).also { it.minimumHeight = 48.dp }, one(tr("Poză sau PDF"), "doc", false).also { it.minimumHeight = 48.dp }, 0)
        add(got)
    }

    private fun showBag(got: Stack, bag: Bag, bad: List<String> = emptyList()) {
        got.removeAllViews()
        bag.papers.forEachIndexed { i, p ->
            val name = p.name ?: tr("Poză")
            got.add(item(p, name, if (p.pdf) "PDF, ${Say.size(p.size ?: 0)}" else tr("poză"), roundButton("close", tr("Scoate {0}", name), 44, 18, null, Look.muted) {
                bag.papers.remove(p)
                Kit.buzz(it)
                panel.glide { showBag(got, bag) }
            }), FILL, 66, top = if (i == 0) 10 else 8)
        }
        if (bad.isNotEmpty()) got.add(wrong(notOpened(bad)), left = 2, top = 6, right = 2)
    }

    /** Opens a photo or a PDF in the phone's own viewer. */
    private fun open(p: Paper) {
        Kit.buzz(app)
        host.openFile(p.file, p.name ?: tr(p.cat))
    }

    /** The picture itself opens the file. The papers of the guide's car are only drawn, so they have nothing to open. */
    private fun <V : View> V.opens(p: Paper): V = apply { if (p.src != null) press { open(p) }.named(tr("Deschide {0}", p.name ?: tr(p.cat))).mark("open file") }

    private fun item(p: Paper, name: String, under: String, right: View) = row {
        pad(6, 0, 4, 0)
        background = Face(20, "bg " + Look.sage)
        add(pile { add(shot(p, 7, false), 40, 50, at = MIDDLE) }.opens(p), 52, FILL, right = 9)
        add(col {
            add(Txt(name, Look.t(14, 550), lines = 1))
            add(Txt(under, Look.t(12, tone = Look.muted), lines = 1))
        }, 0, right = 12, share = 1f)
        add(right, 44, 44)
    }

    /** Files added to a service from its history. */
    fun attachTo(c: Car, w: Work, log: History) = take(false, true, INVOICES, w) { good, bad ->
        c.photos += good
        Kit.buzz(app)
        if (good.isNotEmpty()) app.refresh()
        if (!log.isAttachedToWindow || !panel.isOpen) return@take
        log.again()
        log.show(w)
        if (bad.isNotEmpty()) log.add(wrong(notOpened(bad)), top = 6)
    }

    fun whichPaper(c: Car) = panel.show(tr("Ce document fotografiezi?")) {
        add(col { CATS.forEachIndexed { i, t ->
            add(row {
                pad(8, 0, 12, 0)
                background = Face(18, "bg " + Look.s("edf1e8", "3c504a"))
                add(paper(t, 52), 46, 52, right = 12)
                add(Txt(tr(t), Look.t(14, 500), lines = 1), 0, share = 1f)
                add(picture(Pics.asset("picto/cam.webp")), 40, 40)
                contentDescription = tr(t)
            }.press(.985f) { shoot(c, t) }, FILL, 62, top = if (i > 0) 8 else 0)
        } }.mark("kinds of papers"))
    }

    /** New photos or PDFs of a document. [ask]: a photo of the licence, taken for its date. */
    fun shoot(c: Car, t: String, ask: Boolean = false) = take(false, true, t) { good, bad ->
        if (good.isEmpty()) return@take panel.show(tr("Nu am putut deschide fișierul")) { add(hint(tr("Merg poze și PDF-uri. Încearcă alt fișier.")), left = 2, right = 2) }
        if (!ask) panel.shut()
        (if (t in OWN) garage.driver else c.photos).addAll(good)
        app.refresh()
        Kit.buzz(app)
        if (ask && garage.licencePhotos.isNotEmpty()) return@take askLicence(c)
        if (t == LICENCE) readLicence()
        if (ask) panel.shut()
        app.top()?.let { page -> page.post { page.findViewWithTag<View>("cat:$t")?.let { page.scroll.reveal(it) } } }
        if (bad.isNotEmpty()) app.postDelayed({ panel.show(tr("Nu am putut deschide fișierul")) { add(hint(notOpened(bad)), left = 2, right = 2) } }, 350)
    }

    private fun Stack.again(c: Car, t: String) = add(ghostButton(tr("Mai fotografiază una"), "cam") { shoot(c, t) }.apply { contentDescription = tr("Fotografiază: {0}", tr(t)) }, FILL, 52, top = 10)

    fun papers(c: Car, t: String) {
        val l = garage.papersOf(c).filter { it.cat == t }
        if (l.size == 1) return photo(c, l[0], null)
        panel.show(tr(t)) {
            if (t == INVOICES) add(col { l.sortedByDescending { it.work?.date ?: LocalDate.MIN }.forEachIndexed { i, p ->
                // Invoices are told apart by the service they belong to.
                val w = p.work
                add(item(p, if (w != null) tr(w.kind) else tr("Factură"), (if (w != null) Say.full(w.date) else p.name ?: tr("fără lucrare")) + if (p.pdf) ", PDF" else "", pile { add(Sign("next", 19, Look.muted), 19, 19, at = MIDDLE) })
                    .press(.985f) { photo(c, p, null) }, FILL, 66, top = if (i > 0) 8 else 0)
            } }.mark("papers")) else {
                val columns = if (t in OWN) 2 else 3
                val w = (Kit.wide - 40 - 10 * (columns - 1)) / columns
                add(grid(columns, 10, 10, l.map { p -> tile(p, 16, false).press { photo(c, p, null) }.named(tr(t)) }, if (t in OWN) w * 5 / 8 else w * 4 / 3).mark("papers"))
            }
            again(c, t)
        }
    }

    fun photo(c: Car, p: Paper, from: Pair<Log, Int>?) {
        val w = p.work
        val file = Files.photo(host, p.file)
        panel.show(if (w != null) tr("Factură") else tr(p.cat)) {
            if (w != null) add(hint("${tr(w.kind)}, ${Say.full(w.date)}"), top = -10, bottom = 14, left = 2, right = 2)
            add(pile {
                when {
                    p.pdf -> add(PdfFace(12, 26, 32), 190, 250)
                    file == null || Photos.small(file) == null -> add(paper(p.cat, 300), 250, 300)
                    else -> add(android.widget.ImageView(context).apply {
                        adjustViewBounds = true
                        maxHeight = (.52f * Kit.tall).dp
                        Photos.large(file, this)
                        rounded(18)
                    }, WRAP, WRAP)
                }
                if (p.src != null) add(pile {
                    background = Face(99, "bg 15171c/.82")
                    add(Sign("open", 20, Tone.of("ffffff"), 1.8f), 20, 20, at = MIDDLE)
                }, 44, 44, right = 10, bottom = 10, at = Gravity.BOTTOM or Gravity.END)
            }.opens(p), WRAP, WRAP, at = MIDDLE)
            if (p.pdf) add(note("").say("", (p.name ?: "PDF") to Look.t(12, 600), (p.size?.let { "\n" + Say.size(it) } ?: "") to Look.t(12, tone = Look.note)).pad(10))
            if (p.src != null) add(mainButton(tr("Deschide")) { open(p) }, FILL, 52, top = 10)
            if (from != null) add(ghostButton(tr("Înapoi la istoric")) { History.open(app, from.first, from.second) }, FILL, 52, top = 10) else again(c, p.cat)
            add(sureButton(tr("Șterge"), tr("Apasă încă o dată ca să ștergi"), { text, tap -> ghostButton(text, bad = true, tap = tap) }) {
                if (!garage.driver.remove(p)) c.photos.remove(p)
                app.refresh()
                if (from != null) History.open(app, from.first, from.second)?.also { log -> w?.let(log::show) } else panel.shut()
            }, FILL, 52, top = 10)
        }
    }

    // ---------------------------------------------------------------- the car's own data

    fun facts(c: Car) {
        val name = Field(tr("Nume"), c.name, Look.sage, needed = true)
        val plate = Field(tr("Număr"), c.plate, Look.sage, Keys.CAPS, 12)
        val was = FACTS.map { Say.fact(c.fact(it)) }
        val all = FACTS.zip(was) { name, value -> Field(tr(name), value, Look.sage) }
        val stored = c.photos.lastOrNull { it.cat == "Talon" && !it.pdf }?.let { Files.photo(host, it.file) }
        panel.show(tr("Datele mașinii")) {
            fromTalon(stored) { v ->
                val found = Talon.facts(v).toMap()
                if (v[0].isNotEmpty()) plate.write(v[0])
                FACTS.forEachIndexed { i, x -> found[x]?.let { all[i].write(Say.fact(it)) } }
                (listOf("Număr" to v[0]) + FACTS.map { it to found[it].orEmpty() }).filter { it.second.isEmpty() }.map { tr(it.first) }
            }
            (listOf(name, plate) + all).forEach { add(it, bottom = 12) }
            saver(tr("Salvează")) { b ->
                if (!name.check()) return@saver
                done(b) {
                    c.name = name.text
                    c.plate = plate.text.uppercase()
                    // What was not touched stays exactly as it is in the data.
                    c.facts = FACTS.mapIndexed { i, x -> x to if (all[i].text == was[i]) c.fact(x) else Say.kept(all[i].text, Say.lang) }.filter { it.second.isNotEmpty() }
                    app.refresh()
                }
            }
            add(ghostButton(tr("Șterge mașina"), bad = true) { wipe(c) }, FILL, 52, top = 10)
        }
    }

    /**
     * The certificate fills the fields of a car that is already here: from the photo kept with it, or from another one. Nothing is saved until the person does.
     * [fill] answers with the names of the fields that stayed as they were.
     */
    private fun Stack.fromTalon(stored: File?, fill: (List<String>) -> List<String>) {
        val said = add(hint(""), left = 2, right = 2, bottom = 12).apply { visibility = View.GONE }
        val warn = add(Pile(), FILL, WRAP)
        val ways = ArrayList<View>()
        fun read(uri: Uri) {
            if (!said.isAttachedToWindow || !panel.isOpen) return
            panel.glide {
                said.say(tr("Citesc talonul. Durează câteva secunde."))
                said.visibility = View.VISIBLE
                warn.removeAllViews()
                ways.forEach { it.visibility = View.GONE }
            }
            host.reader.fields(uri) { r ->
                if (!said.isAttachedToWindow || !panel.isOpen) return@fields
                val left = fill(r.values)
                panel.glide {
                    if (r.got > 0) said.say(tr("Am pus în câmpuri ce am citit. Compară cu talonul, apoi salvează.")) else said.visibility = View.GONE
                    if (left.isNotEmpty()) warn.add(warning(r, left), FILL, bottom = 12)
                    ways.last().visibility = View.VISIBLE
                }
            }
        }
        if (stored != null) ways += add(ghostButton(tr("Citește din poza talonului"), "doc") { read(Uri.fromFile(stored)) }, FILL, 52, bottom = 16)
        ways += add(ghostButton(tr("Citește talonul dintr-o poză"), "photo") { host.choose { uris -> read(uris[0]) } }, FILL, 52, bottom = 16).apply { if (stored != null) visibility = View.GONE }
    }

    /** What could not be read, and why. */
    private fun warning(r: Reading, missing: List<String>) = col {
        pad(15, 12)
        background = Face(18, Look.s("bg fdf1e4; line 1 f0d3b0", "bg 4a4438; line 1 6d624c"))
        add(Txt(if (r.got == 0) tr("Nu am putut citi talonul") else tr("Nu am putut citi: {0}", missing.joinToString(", ")), Look.t(14, 600, Look.c("7a3d0c", "f4cfa2"))))
        add(Txt(tr(r.trouble?.text ?: "Poza e bună, dar datele acestea nu se disting. Scrie-le tu de pe talon."), Look.t(13, tone = Look.c("6b4a2c", "e3d3bd"))), top = 4)
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }.apply { tag = "warning" }

    /** What goes away is named before anything is deleted. */
    fun wipe(c: Car) {
        val docs = c.docs.indices.filter { c.docs[it].end != null || c.docs[it].hist.isNotEmpty() }
        val rows = ArrayList<Pair<String, String>>()
        if (docs.isNotEmpty()) rows += tr(Shell.ACTS) to docs.joinToString(", ") { tr(DOCS[it]) }
        if (c.work.isNotEmpty()) rows += tr("Service") to Say.count(c.work.size, "lucrare", "lucrări")
        if (c.photos.isNotEmpty()) rows += tr("Poze și PDF-uri") to Say.count(c.photos.size, "document", "documente")
        // Without a car there is no page left for the driver's papers.
        val last = garage.cars.size == 1
        val until = garage.licence.end.takeIf { last }
        if (last && garage.driver.isNotEmpty()) rows += tr("Permis și buletin") to Say.count(garage.driver.size, "document", "documente")
        else if (until != null) rows += tr(LICENCE) to tr("până pe {0}", Say.full(until))
        if (c.facts.isNotEmpty()) rows += tr("Date din talon") to tr("toate")
        if (docs.isNotEmpty() || c.work.isNotEmpty() || until != null) rows += tr("Notificări") to tr("toate")
        panel.show(tr("Ștergi {0}?", c.name)) {
            add(hint(if (rows.isEmpty()) tr("Mașina nu are încă nimic scris.") else tr("Odată cu mașina se șterg de pe telefon:")), left = 2, right = 2)
            if (rows.isNotEmpty()) {
                add(col {
                    pad(16, 6)
                    background = Face(24, "bg " + Look.sage)
                    rows.forEachIndexed { i, (n, v) -> add(fact(n, v, i > 0, if (i > 0) 45 else 46)) }
                }, top = 14)
                add(hint(tr("Nu le mai poți aduce înapoi decât dintr-o copie salvată înainte.")), left = 2, top = 12, right = 2)
            }
            add(row {
                add(ghostButton(tr("Renunță")) { panel.shut() }, 0, 52, right = 10, share = 1f)
                add(button(tr("Șterge"), null, Face(18, "lin 170 d8402f b3231a"), Tone.of("ffffff")) { app.forgetCar() }.apply { tag = "uncar" }, 0, 52, share = 1f)
            }, top = 18)
            if (rows.isNotEmpty()) add(ghostButton(tr("Salvează întâi o copie")) { host.exportCopy() }, FILL, 52, top = 10)
        }
    }

    // ---------------------------------------------------------------- a new car

    /** Read from the registration certificate. */
    fun scan() = panel.show(tr("Mașină nouă")) {
        val finder = add(Finder(), FILL, 196)
        val text = add(hint(tr("Pune talonul drept, pe o masă, la lumină bună. Aplicația citește datele, iar tu le verifici.")), left = 2, top = 14, right = 2, bottom = 14)
        val rest = ArrayList<View>()
        rest += add(mainButton(tr("Fotografiază talonul"), "cam") { host.pick(true, false) { uris -> readTalon(uris[0], finder, text, rest) } }, FILL, 52)
        rest += add(ghostButton(tr("Alege o poză din telefon"), "photo") { host.choose { uris -> readTalon(uris[0], finder, text, rest) } }, FILL, 52, top = 10)
        rest += add(ghostButton(tr("Completez eu")) { talon(null, null) }, FILL, 52, top = 10)
        rest += add(note(tr("Poza se citește pe telefon și nu pleacă nicăieri.")).pad(10), FILL)
    }

    private fun readTalon(uri: Uri, finder: Finder, text: Txt, rest: List<View>) {
        if (!finder.isAttachedToWindow || !panel.isOpen) return
        panel.glide {
            text.say(tr("Citesc talonul. Durează câteva secunde."))
            rest.forEach { it.visibility = View.GONE }
        }
        host.work.execute {
            val file = Files.newPhoto(host, "jpg")
            val good = try {
                Intake.photo(host, uri, file)
                true
            } catch (e: Exception) {
                android.util.Log.w("Pistonel", "Poza talonului nu s-a deschis", e)
                file.delete()
                false
            }
            val picture = if (good) Photos.small(file) else null
            host.runOnUiThread {
                if (host.isDestroyed || !finder.isAttachedToWindow || !panel.isOpen) return@runOnUiThread
                finder.scan(picture)
                if (!good) return@runOnUiThread unread(Reading.none(Trouble.BROKEN), null)
                host.reader.fields(uri) { r ->
                    if (!finder.isAttachedToWindow || !panel.isOpen) return@fields
                    if (r.got == 0) unread(r, file) else talon(r, file)
                }
            }
        }
    }

    /** Nothing could be read: the cause, and the ways on. */
    private fun unread(r: Reading, photo: File?) = panel.show(tr("Mașină nouă")) {
        add(warning(r, emptyList()), FILL, bottom = 16)
        add(mainButton(tr("Încearcă altă poză"), "cam") { again(photo) }, FILL, 52)
        add(ghostButton(tr("Completez eu")) { talon(null, photo) }, FILL, 52, top = 10)
    }

    private fun again(photo: File?) {
        photo?.delete()
        scan()
    }

    /** The data of the certificate, to be compared with it, or to be written by hand. */
    private fun talon(r: Reading?, photo: File?) {
        val v = r?.values
        val inputs = ArrayList<Input>()
        panel.show(if (v != null) tr("Verifică datele") else tr("Mașină nouă")) {
            if (r != null) {
                val missing = Talon.FIELDS.filterIndexed { i, _ -> r.values[i].isEmpty() }.map { tr(it.name) }
                add(hint(if (missing.isEmpty()) tr("Am citit tot. Compară cu talonul înainte să adaugi mașina.") else tr("Am citit {0} din {1}. Compară cu talonul și completează ce lipsește.", r.got, Talon.FIELDS.size)), bottom = 14, left = 2, right = 2)
                if (missing.isNotEmpty()) {
                    add(warning(r, missing), FILL, bottom = 10)
                    add(ghostButton(tr("Încearcă altă poză"), "cam") { again(photo) }, FILL, 48, bottom = 8)
                }
            }
            Talon.FIELDS.forEachIndexed { i, f ->
                if (i > 0) add(View(context).apply { setBackgroundColor(Look.c("f1f4f9", "455b55")) }, FILL, 1)
                add(row {
                    minimumHeight = 47.dp
                    val narrow = Kit.wide <= 380
                    add(Txt(f.code, Look.t(12, 600, Look.muted), lines = 1).apply { typeface = android.graphics.Typeface.create(Kit.font(600), android.graphics.Typeface.ITALIC) }, if (narrow) 32 else 34)
                    add(Txt(tr(f.name), Look.t(13, tone = Look.muted)), if (narrow) 84 else 112)
                    val input = Input((v?.get(i) ?: "").let { if (i in Talon.SAID) Say.fact(it) else it }, Look.t(16, 500), if (i in listOf(0, 3, 4, 10)) Keys.CAPS else Keys.TEXT, 40, if (v != null) tr("lipsește") else tr(f.hint))
                    input.gravity = Gravity.CENTER_VERTICAL or Gravity.END
                    input.contentDescription = tr(f.name)
                    inputs += input
                    add(input, 0, 44, share = 1f)
                }.apply { if (v != null) slideIn(dy = 14.dpf, time = 600, wait = i * 60L) })
            }
            saver(tr("Adaugă mașina"), top = 16) { b ->
                if (inputs[2].words.isEmpty()) return@saver inputs[2].ask()
                val w = inputs.mapIndexed { i, x -> if (i in Talon.SAID) Say.kept(x.words, Say.lang) else x.words }
                done(b) { addCar(w, photo) }
            }
        }
    }

    private fun addCar(v: List<String>, photo: File?) {
        garage.cars += Car(
            Garage.newId(), "${v[1]} ${v[2]}".trim(), v[0].uppercase(), Talon.facts(v),
            photos = if (photo != null) mutableListOf(Paper("Talon", Paper.DIR + photo.name)) else mutableListOf(),
        )
        app.refresh()
        app.home.toEnd()
        val c = garage.cars.last()
        app.postDelayed({
            if (panel.isOpen || app.view.isNotEmpty()) return@postDelayed
            panel.show(tr("Luăm și datele actelor?")) {
                add(hint(tr("Te duc pe rând la site-urile oficiale pentru RCA, ITP și rovinietă, cu datele din talon deja completate. Tu treci codul de pe site și confirmi data.")), left = 2, right = 2)
                add(mainButton(tr("Începe")) {
                    panel.shut()
                    app.sites.start(c, SiteLayer.ROUND)
                }, FILL, 52, top = 16)
                add(ghostButton(tr("Mai târziu")) { panel.shut() }, FILL, 52, top = 10)
            }
        }, if (Kit.lively) 700 else 0)
    }

    // ---------------------------------------------------------------- copies

    fun bringCopy() = panel.show(tr("Adu o copie")) {
        add(hint(tr("Alegi fișierul făcut cu „Salvează o copie”. {0}", tr(DRIVE)) + if (garage.cars.isNotEmpty()) tr(" Datele de acum de pe telefon se înlocuiesc cu cele din copie.") else ""), left = 2, right = 2)
        add(mainButton(tr("Alege fișierul")) { host.importCopy() }, FILL, 52, top = 16)
    }

    /** After a copy was saved. */
    fun copySaved(ok: Boolean) {
        if (ok && garage.met) {
            garage.lastCopy = java.time.LocalDateTime.now()
            garage.dirty = false
            app.refresh()
        }
        say(if (ok) tr("Copia e salvată") else tr("Nu a mers"), if (ok) tr("Ține fișierul într-un loc sigur. Cu „Adu o copie” îți pui datele înapoi.") else tr("Fișierul nu a putut fi scris. Alege alt loc."))
    }

    fun copyBrought(ok: Boolean) {
        var good = ok
        if (ok) {
            try {
                garage.readBack()
                garage.broken = false
            } catch (e: Exception) {
                android.util.Log.e("Pistonel", "Copia nu se poate folosi", e) // Nothing is written over it.
                garage.broken = true
                garage.cars = mutableListOf()
                garage.driver = mutableListOf()
                garage.licence = Doc()
                good = false
            }
            garage.met = true
            garage.lastCopy = java.time.LocalDateTime.now()
            garage.dirty = false
            app.reset()
            app.save()
            Kit.buzz(app)
            if (garage.hasDates) host.askNotify()
            readLicence()
        }
        say(if (good) tr("Copia e pusă") else tr("Nu a mers"), if (good) tr("Ai din nou {0}, cu tot cu documente.", Say.count(garage.cars.size, "mașină", "mașini")) else tr("Fișierul ales nu e o copie făcută de Pistonel."))
    }

    private fun say(title: String, text: String) = app.postDelayed({ panel.show(title) { add(hint(text), left = 2, right = 2) } }, if (Kit.lively) 350 else 0)

    companion object {
        private const val LICENCE_READ = "permis"
        const val DRIVE = "Pentru Google Drive, deschide meniul din stânga sus și alege Drive."
    }
}
