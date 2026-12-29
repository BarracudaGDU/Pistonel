package ro.pistonel.app

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.animation.PathInterpolator

/** The first page: the bench, and over it the cars. */
class Home(private val app: Shell) : Pile() {
    private val shift get() = if (app.corner) app.cut else app.cut / 5
    val bench = Bench({ app.cut }) { 60.dpf + shift }
    private val lane = Scroll(false)
    private val garage get() = app.garage
    private val skins = Pile()
    private var arrived = false
    var stale = false

    init {
        add(bench, FILL, FILL)
        add(lane, FILL, FILL)
        add(skins, FILL, 60)
        lane.onScroll = {
            bench.scrolled(it)
            skins.translationY = -it.toFloat()
        }
        build()
        bench.load {
            if (!arrived) bench.arrive()
            arrived = true
        }
        if (Kit.lively) enter()
    }

    fun renewIfStale() {
        if (!stale) return
        val y = lane.scrollY
        lane.startAt = y
        bench.repaint()
        build()
    }

    private fun build() {
        stale = false
        val list = lane.list
        list.removeAllViews()
        skins.removeAllViews()
        val film = bench.film()
        if (!garage.met) return hello(list, film.toInt())
        list.add(View(context), FILL, film / Kit.density - 34)
        list.add(col {
            pad(16, 0, 16, if (app.news.shown) 96 else 28)
            garage.cars.forEachIndexed { i, c -> add(card(c, i), bottom = 12) }
            if (garage.cars.isEmpty()) add(empty(), bottom = 12)
            add(another(), FILL, 56)
            if (garage.example) add(note(tr("Date de exemplu, doar pentru ghid")).pad(10))
        })
        skins.add(GiveButton(true) { app.give() }.apply { tag = "give" }.mark("give"), 44, 44, right = 12, top = 8 + shift / Kit.density, at = Gravity.TOP or Gravity.END)
        skins.add(pile {
            add(roundButton("gear", tr("Setări"), 44, 19, Face(99, Look.s(GiveButton.SKIN, GiveButton.SKIN_NIGHT)), Look.c("15171c", "e4f0ed")) { app.openSettings(it) }.apply { tag = "gear" }.mark("gear"), 44, 44)
            if (app.news.fresh != null) add(View(context).face(Face(99, Look.s("bg d9902a; line 2 ffffff", "bg f0d793; line 2 26332f"))), 12, 12, top = 1, right = 1, at = Gravity.TOP or Gravity.END)
        }, 44, 44, right = 64, top = 8 + shift / Kit.density, at = Gravity.TOP or Gravity.END)
        app.news.show(this)
    }

    // ---------------------------------------------------------------- moves

    private fun enter() {
        if (!garage.met) {
            for (i in 0 until lane.list.childCount) lane.list.getChildAt(i).slideIn(dy = 26.dpf, time = 800, wait = 900 + i * 90L)
            return
        }
        val cards = lane.list.getChildAt(1) as Stack
        for (i in 0 until cards.childCount) cards.getChildAt(i).slideIn(dy = 26.dpf, time = 900, wait = 300 + i * 130L)
    }

    /** The view goes into the notebook: the cars leave. */
    fun leave() {
        lane.animate().alpha(0f).translationY(60.dpf).setDuration(320).setStartDelay(0).setInterpolator(PathInterpolator(.5f, 0f, .9f, .6f)).start()
        for (v in listOfNotNull(skins, app.news.bar)) v.fade(0f, 240)
    }

    /** The view comes out of it: the cars come back, with the one that was open in sight. */
    fun back(door: String) {
        lane.alpha = 0f
        lane.translationY = 50.dpf
        lane.animate().alpha(1f).translationY(0f).setStartDelay(480).setDuration(620).setInterpolator(Kit.OUT).start()
        for (v in listOfNotNull(skins, app.news.bar)) {
            v.seen = 0f
            v.fade(1f, 240, 520)
        }
        val card = findViewWithTag<View>(door) ?: return
        lane.post {
            val r = android.graphics.Rect(0, 0, card.width, card.height)
            if (card.parent == null) return@post
            lane.offsetDescendantRectToMyCoords(card, r)
            val y = lane.scrollY
            if (r.bottom > y + lane.height) lane.scrollTo(0, r.bottom - lane.height + 12.dp) else if (r.top < y) lane.scrollTo(0, r.top)
        }
    }

    /** The card of a deleted car leaves and the ones below move up. */
    fun drop(i: Int) {
        val cards = lane.list.getChildAt(1) as Stack
        val card = cards.getChildAt(i)
        val step = (cards.getChildAt(i + 1).top - card.top).toFloat()
        card.fade(0f, 300, 1150)
        card.animate().scaleX(.92f).scaleY(.92f).setStartDelay(1150).setDuration(300).start()
        for (j in i + 1 until cards.childCount) {
            cards.getChildAt(j).animate().translationY(-step).setStartDelay(1330).setDuration(460).setInterpolator(PathInterpolator(.3f, 0f, .15f, 1f)).start()
        }
        app.moving = true
        postDelayed({
            app.moving = false
            stale = true
            renewIfStale()
        }, 1820)
    }

    /** The last car, just added, is brought into sight. */
    fun toEnd() = lane.post { if (Kit.lively) lane.smoothScrollTo(0, lane.list.height) else lane.scrollTo(0, lane.list.height) }

    // ---------------------------------------------------------------- what is on it

    private fun hello(list: Stack, film: Int) {
        with(list) {
            val short = Kit.tall < 700
            add(View(context), FILL, film / Kit.density + 8)
            space()
            add(Logo(if (short) 17 else 21).shadow(), if (short) 62 else 76, if (short) 62 else 76, bottom = if (short) 9 else 14, at = MIDDLE)
            add(Txt("Pistonel", Look.t(32, 600, gap = -.045f), 1.15f).centred(), left = 22, right = 22)
            add(Txt(tr("Actele, reviziile și facturile mașinii tale, la un loc."), Look.t(15, tone = Look.note)).centred().apply {
                if (android.os.Build.VERSION.SDK_INT >= 29) breakStrategy = android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED
            }, 270, top = 8, at = MIDDLE)
            space()
            add(button(tr("Începe"), null, Face(28, Look.s("bg ffffff; line 1 b3c2b0; sh 0 2 4 263046/.08; sh 0 12 24 263046/.13", "lin 170 bde4cd 97caae; sh 0 6 16 08120f/.24")), Look.c("0d3b2a", "17302a"), 15) { start() }, FILL, 56, 22, 22, 22)
            add(button(tr("Adu o copie"), null, null, Look.c("4a5160", "c7d2cd")) { app.forms.bringCopy() }, FILL, 50, 22, 4, 22)
            add(note(tr("Datele stau doar pe telefonul tău. Poți salva oricând o copie, și în Google Drive.")), 310, top = 8, bottom = 22, at = MIDDLE)
        }
    }

    /** After the choice only the lower part changes: the bench stays, the welcome leaves and the cars come in. */
    private fun start() {
        garage.met = true
        Kit.buzz(this)
        val go = {
            build()
            lane.list.slideIn(dy = 26.dpf, time = 500)
            skins.slideIn(time = 320)
            app.save()
            app.guide.first()
        }
        lane.list.seen = 1f
        if (!Kit.lively) return go()
        app.moving = true
        lane.list.fade(0f, 260)
        lane.list.animate().translationY(26.dpf).setDuration(260).withEndAction {
            app.moving = false
            go()
        }.start()
    }

    private fun empty() = col {
        gravity = Gravity.CENTER_HORIZONTAL
        pad(22, 27, 22, 25.5)
        background = Dashes(30, Look.c("a9b3c2", "6d7f79"))
        add(Txt(tr("Nicio mașină încă"), Look.t(17, 600, gap = -.02f)).centred(), WRAP)
        add(Txt(tr("Fotografiezi talonul, iar aplicația citește datele de pe el."), Look.t(14, tone = Look.muted)).centred(), 250, top = 6)
    }

    private fun another() = button(
        tr("Adaugă o mașină"), "plus",
        Face(28, Look.s("bg ffffff; line 1 b3c2b0; sh 0 1 2 263046/.05; sh 0 10 24 263046/.06", "bg 34433f; line 1 lin 140 849a93@0 4a5d58@22 8fa59e@34 526660@58 455752@78 71867f@100; sh 0 1 2 000/.11; sh 0 10 24 000/.133")),
        Look.deep, signSize = 20, gap = 8,
    ) { app.forms.scan() }.apply { tag = "new" }.mark("new")

    /** One card per car: the document that runs out first gets the large tile, the others stay as short lines. */
    private fun card(c: Car, i: Int) = col {
        background = Look.car()
        pad(9)
        tag = "car:${c.id}"
        add(row {
            pad(12, 3, 3, 11)
            add(col {
                add(Txt(c.name, Look.t(17, 600, Look.onGreen, -.02f), 1.3f, 1))
                add(Txt(c.plate, Look.t(12, tone = Look.onGreen, gap = .03f), lines = 1))
            }, 0, right = 12, share = 1f)
            add(pile {
                background = Face(99, "bg " + Look.s("d9b468", "ecd59d"))
                add(Sign("arrow", 22, Look.c("0d3b2a", "3a2d0c"), 1.7f), 22, 22, at = MIDDLE)
            }, 40, 40, top = 1, bottom = 1)
        })
        val first = c.nearest
        add(row {
            gravity = Gravity.TOP
            add(dueTile(c, first), 0, FILL, right = 8, share = 1f)
            add(laterTile(c, first), 0, FILL, share = 1.06f)
        }, FILL, WRAP)
    }.press(.975f) { app.openCar(garage.cars.indexOf(c), it) }.apply {
        contentDescription = "${c.name}, ${c.plate}, ${getChildAt(1).words()}"
    }.mark("car")
}

/** Hundreds of days are written smaller in the smallest widget. */
private fun fit(size: Int, left: Int) = if (size < 30 && left > 99) 20 else size

/** The document that runs out first: how many days are left. Also in the widget, where it takes the height it is given. */
fun dueTile(c: Car, i: Int, least: Number = 116, size: Int = 38, shade: Boolean = true) = col {
    val left = c.docs[i].left
    val big = fit(size, left ?: 0)
    val state = level(left)
    val tone = when (state) {
        "soon" -> Look.c("1a0a02", "45200c")
        "bad" -> Tone.of("ffffff")
        else -> Look.onGreen
    }
    minimumHeight = least.dp
    pad(15, 13, 15, 15)
    background = Face(
        23,
        when (state) {
            "soon" -> Look.s("lin 160 ff9258 ff6f2c; line 1 d9581a; in 1.5 ffecda/.85; sh 0 10 26 ff6a24/.42", "lin 160 fac5a8 ee9f79; line 1 f8c6aa; sh 0 8 20 08120f/.22")
            "bad" -> Look.s("bg c2281c; line 1 8e1a12; in 1.5 ffdcd7/.6; sh 0 10 26 c83224/.4", "lin 160 b85a50 9f463d; line 1 dd8b81; sh 0 8 20 08120f/.22")
            else -> Look.s("bg ffffff/.1; line 1 ffffff/.2", "bg ffffff/.07; line 1 ffffff/.2")
        }.let { if (shade) it else it.substringBefore("; sh ") },
    )
    add(Txt(if (left == null) tr(Shell.ACTS) else tr(DOCS[i]), Look.t(13, tone = if (state.isEmpty()) Look.c("ffffff/.9", "f3f8f4") else tone)))
    space()
    if (left == null || left <= 0) {
        add(Txt(if (left == null) tr("Adaugă datele") else if (left < 0) tr("A expirat") else tr("Expiră azi"), Look.t(13, tone = tone)))
    } else {
        add(Txt("", Look.t(big, 500, tone, -.05f), 1.1f, 1).say("", Say.nr(left) to Look.t(big, 500, tone, -.05f), " " to Look.t(20, tone = tone), Say.days(left) to Look.t(13, tone = tone)))
    }
    if (left != null) add(Bars(12, 3f, left / 30.4f, if (state.isEmpty()) Look.c("d9b468", "ecd59d") else Tone.of("1a0a02"), when (state) {
        "" -> Look.c("ffffff/.28", "ffffff/.24")
        else -> Tone.of("1a0a02/.2")
    }), FILL, 5, top = 7)
}

/** The other documents, each with its date; in the widget also the next appointment. */
fun laterTile(c: Car, first: Int, visit: Visit? = null) = col {
    background = Face(23, Look.s("bg fbf9f3; line 1 fbf9f3", "bg 182c25/.5; line 1 ffffff/.12"))
    pad(14, 2)
    val rest = c.docs.indices.filter { it != first }.sortedBy { c.docs[it].left ?: Int.MAX_VALUE }
    // The appointment stands among them, by its day.
    val place = if (visit == null) -1 else rest.count { (c.docs[it].left ?: Int.MAX_VALUE) <= visit.left }
    fun line() = View(context).apply { setBackgroundColor(Look.c("dce3d6", "495955")) }
    fun booked() = row {
        add(View(context).face(Face(4, "bg " + if (visit!!.kind == REV) Look.s("1f6f52", "8fcdaa") else if (visit.kind in DOCS) Look.s("a5781d", "ecd59d") else Look.s("1f4fa8", "a9c0f4"))), 8, 8, right = 6)
        add(Txt(tr(visit!!.kind), Look.t(13, 500), lines = 1), 0, right = 5, share = 1f)
        add(Txt(if (visit.left == 0) tr("azi") else Say.short(visit.date), Look.t(13, 500), lines = 1))
    }
    rest.forEachIndexed { q, i ->
        val d = c.docs[i]
        if (q == place) {
            if (q > 0) add(line(), FILL, 1)
            add(booked(), FILL, 0, share = 1f)
        }
        if (q > 0 || place == 0) add(line(), FILL, 1)
        add(row {
            add(Txt(tr(DOCS[i]), Look.t(13, tone = Look.muted), lines = 1), 0, right = 5, share = 1f)
            val tone = when (level(d.left)) {
                "soon" -> Look.c("c2460e", "ff9c66")
                "bad" -> Look.c("c2281c", "ff8f84")
                else -> Look.ink
            }
            add(Txt(d.end?.let(Say::short) ?: "–", Look.t(13, 500, tone), lines = 1))
        }, FILL, 0, share = 1f)
    }
    if (place == rest.size) {
        add(line(), FILL, 1)
        add(booked(), FILL, 0, share = 1f)
    }
}

/** An appointment in the place of the document that runs out first, for the widget. It is not orange: nothing is wrong when it comes near. */
fun visitTile(v: Visit, size: Int, picture: Boolean) = pile {
    val big = fit(size, v.left)
    val face = if (v.kind == REV) Look.s("lin 160 3b9470 22704f", "lin 160 6fa58a 4c8068") else if (v.kind in DOCS) Look.s("lin 160 a07c2e 6d5218", "lin 160 8d7a49 675833") else Look.s("lin 160 2f63c4 163a8a", "lin 160 6480ba 475f94")
    background = Face(23, face + Look.s("; line 1 ffffff/.3; in 1.5 ffffff/.35", "; line 1 ffffff/.26"))
    if (picture) add(if (v.kind in DOCS) paper(v.kind, 42) else part(v.kind, 42), 42, 42, top = 8, right = 9, at = Gravity.TOP or Gravity.END)
    add(col {
        pad(15, 13, 15, 15)
        val tone = Look.onGreen
        add(Txt(tr(v.kind), Look.t(13, 500, tone), lines = 1), right = if (picture) 36 else 0)
        space()
        if (v.left == 0) add(Txt("${tr("Azi")}, ${v.time}", Look.t(15, 600, tone), 1.2f, 1))
        else add(Txt("", Look.t(big, 500, tone, -.05f), 1.1f, 1).say("", Say.nr(v.left) to Look.t(big, 500, tone, -.05f), " " to Look.t(20, tone = tone), Say.days(v.left) to Look.t(13, tone = tone)))
        add(Bars(12, 3f, v.left / 30.4f, Tone.of("ffffff"), Tone.of("ffffff/.3")), FILL, 5, top = 7)
    }, FILL, FILL)
}

/** Time as small bars, the ones still to come lit. */
class Bars(private val count: Int, private val gap: Float, private val lit: Float, on: Int, off: Int) : View(Kit.context) {
    private val on = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = on }
    private val off = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = off }

    override fun onDraw(canvas: Canvas) {
        val w = (width - gap.dpf * (count - 1)) / count
        for (q in 0 until count) {
            val x = q * (w + gap.dpf)
            canvas.drawRoundRect(x, 0f, x + w, height.toFloat(), 3.dpf, 3.dpf, if (lit > q) on else off)
        }
    }
}

/** A dashed outline: a place where something will be. */
class Dashes(private val radius: Number, tone: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f.dpf
        color = tone
        pathEffect = DashPathEffect(floatArrayOf(4.dpf, 3.5f.dpf), 0f)
    }

    override fun draw(canvas: Canvas) = canvas.drawRoundRect(RectF(bounds).apply { inset(1.dpf, 1.dpf) }, radius.dpf, radius.dpf, paint)

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
