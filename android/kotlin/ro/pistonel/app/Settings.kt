package ro.pistonel.app

import android.view.View

/** The language, the theme, the copy and the version, each in its card. */
class SettingsPage(app: Shell) : SubPage(app, tr("Setări"), "Pistonel", tr("Înapoi la mașini"), right = Pile()) {
    private val version = box {}

    init {
        list.add(box {
            title("Limba")
            add(lightSeg(Lang.ALL, Say.lang) { lang, _ -> app.speak(lang) }, FILL, 52, top = 12)
        }, bottom = 12)
        list.add(box {
            title("Tema")
            add(lightSeg(listOf("tel" to tr("Ca telefonul"), "zi" to tr("Zi"), "noapte" to tr("Noapte")), app.host.theme) { theme, from -> app.host.pickTheme(theme, from) }, FILL, 52, top = 12)
        }, bottom = 12)
        list.add(box { copy() }.mark("copy"), bottom = 12)
        list.add(version, bottom = 14)
        list.add(wide(tr("Arată-mi cum funcționează")) { app.guide.open() }, FILL, 52)
        list.add(row {
            gravity = MIDDLE
            add(Logo(8), 28, 28, right = 9)
            add(Txt("Pistonel", Look.t(13, tone = Look.faint)))
        }, FILL, 28, top = 22)
        showVersion()
    }

    private inline fun box(build: Stack.() -> Unit) = col {
        background = Look.card(24)
        pad(17)
        build()
    }

    private fun Stack.title(name: String) = add(Txt(tr(name), Look.t(15, 600)).pad(0, 12, 0, 4), FILL, 37)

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
