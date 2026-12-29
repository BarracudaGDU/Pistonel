package ro.pistonel.app


/** The language, the theme, the notifications, the widget, the popup for gifts, the copy and the version, each in its card. */
class SettingsPage(app: Shell) : SubPage(app, tr("Setări"), "Pistonel", tr("Înapoi la mașini"), right = Pile()) {
    private val version = box {}
    private val bell = box {}
    private var waiting = false // A test notification is on its way.

    init {
        list.add(box {
            title("Limba")
            add(lightSeg(Lang.ALL, Say.lang) { lang, _ -> app.speak(lang) }, FILL, 52, top = 12)
        }, bottom = 12)
        list.add(box {
            title("Tema")
            add(lightSeg(listOf("tel" to tr("Ca telefonul"), "zi" to tr("Zi"), "noapte" to tr("Noapte")), app.host.theme) { theme, from -> app.host.pickTheme(theme, from) }, FILL, 52, top = 12)
        }, bottom = 12)
        list.add(bell, bottom = 12)
        list.add(box { widget() }, bottom = 12)
        list.add(box {
            add(row {
                add(Txt(tr("Popup de donare"), Look.t(15, 600)), 0, right = 12, share = 1f)
                add(Toggle(app.gift.wanted, tr("Popup de donare")) { app.gift.wanted = it }.mark("gift switch"), 58, 44)
            }, top = -4)
            add(hint(tr("Apare la fiecare a doua deschidere. Butonul cu inimă rămâne sus oricum.")), top = 4)
        }, bottom = 12)
        list.add(box { copy() }.mark("copy"), bottom = 12)
        list.add(version, bottom = 14)
        list.add(wide(tr("Arată-mi cum funcționează")) { app.guide.open() }, FILL, 52)
        list.add(row {
            gravity = MIDDLE
            add(Logo(8), 28, 28, right = 9)
            add(Txt("Pistonel", Look.t(13, tone = Look.faint)))
        }, FILL, 28, top = 22)
        showBell()
    }

    private inline fun box(build: Stack.() -> Unit) = col {
        background = Look.card(24)
        pad(17)
        build()
    }

    private fun Stack.title(name: String) = add(Txt(tr(name), Look.t(15, 600)).pad(0, 12, 0, 4), FILL, 37)

    /** Drawn again when the person comes back from the phone's own settings. */
    fun showBell() {
        bell.removeAllViews()
        bell.title("Notificări")
        if (app.host.canNotify()) bell.on() else bell.off()
        showVersion()
    }

    private fun Stack.off() {
        add(wrong(tr("Notificările Pistonel sunt oprite în telefon.")), top = 8, bottom = 8)
        add(mainButton(tr("Pornește-le")) { app.host.allowNotify() }, FILL, 52, top = 10)
    }

    private fun Stack.on() {
        add(hint(tr("Vin la 9 dimineața, în zilele alese la fiecare act și la fiecare programare, și pe ecranul de blocare. Dacă acolo nu apar, permite-le din setările telefonului.")), top = 8, bottom = 8)
        add(ghostButton(tr(if (waiting) "Blochează telefonul, vine imediat" else "Trimite una de probă")) { probe() }.apply {
            isEnabled = !waiting // Not faded: now it says what to do.
        }.mark("probe"), FILL, 52, top = 10)
        add(ghostButton(tr("Setările telefonului")) { app.host.openNotify() }, FILL, 52, top = 10)
    }

    private fun probe() {
        Reminders.probe(context)
        waiting = true
        showBell()
        app.postDelayed({
            waiting = false
            showBell()
        }, 2 * Reminders.PROBE_WAIT)
    }

    private fun Stack.widget() {
        title("Widget")
        add(hint(tr("Ce act expiră sau ce programare urmează, direct pe ecranul telefonului. Îl găsești și în lista de widgeturi a telefonului.")), top = 8, bottom = 8)
        Widget.first(app.garage)?.let { add(Widget.card(it, 28, true), FILL, 172, top = 8, bottom = 6) }
        if (Widget.canPin(context)) add(ghostButton(tr("Pune-l pe ecran")) { Widget.pin(context) }.mark("pin"), FILL, 52, top = 10)
    }

    private fun Stack.copy() {
        val g = app.garage
        val docs = g.cars.sumOf { it.photos.size } + g.driver.size
        title("Copie de siguranță")
        add(hint(tr("Un singur fișier cu tot ce ai aici, inclusiv pozele și PDF-urile. {0}", tr(Forms.DRIVE))), top = 8, bottom = 8)
        val last = g.lastCopy
        add(fact(tr("Ultima copie"), last?.let(Say::moment) ?: tr("încă nu"), false))
        if (last != null) add(fact(tr("De atunci"), tr(if (g.dirty) "ai schimbat date" else "nimic nou"), true))
        add(fact(tr("Cuprinde"), "${Say.count(g.cars.size, "mașină", "mașini")}, ${Say.count(docs, "document", "documente")}", true))
        add(mainButton(tr("Salvează o copie")) { app.host.exportCopy() }, FILL, 52, top = 10)
        add(ghostButton(tr("Adu o copie")) { app.forms.bringCopy() }, FILL, 52, top = 10)
    }

    fun showVersion() = version.run {
        val news = app.news
        val fresh = news.fresh
        removeAllViews()
        title("Versiunea")
        if (Reminders.allowed(context, UpdateNotice.CHANNEL)) add(hint(tr("Când apare una nouă, primești o notificare seara, în jur de ora 22.")), top = 8)
        add(fact(tr("Pe telefonul tău"), Update.installed(context), false), top = 12)
        if (fresh != null) add(fact(tr("Cea mai nouă"), fresh.version, true)) else if (news.asked == "same") add(fact(tr("Cea mai nouă"), tr("o ai deja"), true))
        if (news.asked == "bad") add(wrong(tr("Nu am ajuns la GitHub. Verifică internetul.")), top = 4, bottom = 2)
        if (fresh != null) add(mainButton(tr("Actualizează")) { news.open() }, FILL, 52, top = 10)
        else add(ghostButton(tr(if (news.asked == "busy") "Caut…" else "Caută o versiune nouă")) { news.look() }.apply {
            isEnabled = news.asked != "busy"
            alpha = if (isEnabled) 1f else .5f
        }, FILL, 52, top = 10)
    }
}
