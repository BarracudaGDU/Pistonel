package ro.pistonel.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.animation.PathInterpolator
import java.time.LocalDate
import kotlin.math.hypot
import kotlin.math.max

/** A page that fills the screen. It is drawn again from the data when they change, in the place where it was. */
abstract class Page(val app: Shell) : Pile() {
    abstract val scroll: Scroll

    /** After it has arrived on the screen. */
    open fun arrived() = Unit

    /** It takes the place of the same page: what moves there goes on. */
    open fun follow(old: Page) = Unit
}

/**
 * All that is on the screen: the list of cars over the bench, the pages opened from it, one over the other, and above them the panel,
 * the official sites, the guide. It knows what is open and takes the way back, one thing at a time.
 */
class Shell(val host: MainActivity, val garage: Garage) : Pile() {
    private class Layer(val id: String, val door: String, val make: () -> Page) {
        lateinit var morph: Morph
        var stale = false
        val page get() = morph.page as Page
    }

    var cut = 0 // The height of the camera cutout, in pixels.
        private set
    var corner = false // It is over the right part, where the buttons of the first page stand.
        private set
    private val stage = Pile()
    private val layers = ArrayList<Layer>()
    val home: Home
    val panel = Panel { cut }
    val sites: SiteLayer
    val guide: Guide
    val news: News
    val forms = Forms(this)
    var years: Years? = null
    private var carId = ""
    var front = -1 // The open row of the documents.
    var year = 0
        private set
    var moving = false // Something is on its way in or out: nothing is pressed meanwhile.
    private var place = ""
    private val shining = Runnable { shineNow() }

    init {
        setBackgroundColor(Look.ground)
        news = News(this)
        home = Home(this)
        stage.add(home, FILL, FILL)
        add(stage, FILL, FILL)
        add(panel, FILL, FILL)
        sites = SiteLayer(this)
        add(sites, FILL, FILL)
        guide = Guide(this)
        add(guide, FILL, FILL)
    }

    /** The car whose page is open. */
    val car: Car? get() = garage.cars.firstOrNull { it.id == carId }
    val view: String get() = layers.lastOrNull()?.id ?: ""
    /** Something is over the pages. */
    val busy: Boolean get() = guide.on || sites.isOpen || years != null || panel.isOpen
    fun top(): Page? = layers.lastOrNull()?.page
    fun save(): Boolean {
        if (garage.persist()) return true
        panel.show(tr("Nu am putut salva")) { add(hint(tr("Telefonul nu a scris datele, poate nu mai are loc. Eliberează puțin spațiu și încearcă din nou.")), left = 2, right = 2) }
        return false
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        super.onSizeChanged(w, h, oldW, oldH)
        if (w == 0 || near(w / Kit.density, Kit.wide) && near(h / Kit.density, Kit.tall)) return
        Kit.wide = w / Kit.density
        Kit.tall = h / Kit.density
        post { redraw() }
    }

    fun cutout(height: Int, right: Boolean) {
        if (height == cut && right == corner) return
        cut = height
        corner = right
        redraw()
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean = moving || super.dispatchTouchEvent(e)

    // ---------------------------------------------------------------- pages

    /** Grows a page out of what was pressed; the page under it stays as it was. */
    private fun push(id: String, from: View?, door: String, make: () -> Page) {
        val layer = Layer(id, door, make)
        layer.morph = Morph(make())
        val under = layers.lastOrNull()?.morph ?: home
        layers += layer
        stage.add(layer.morph, FILL, FILL)
        val done = {
            moving = false
            under.visibility = INVISIBLE
            layer.page.arrived()
        }
        moving = true
        if (guide.on) {
            under.visibility = INVISIBLE
            layer.morph.slideIn(26.dpf, time = 340)
            return done()
        }
        layer.morph.openFrom(from, done)
        shine()
    }

    private fun pop() {
        val layer = layers.removeAt(layers.size - 1)
        val under = layers.lastOrNull()
        if (under == null) home.renewIfStale() else if (under.stale) renew(under)
        val below: View = under?.morph ?: home
        below.visibility = VISIBLE
        val done = {
            moving = false
            stage.removeView(layer.morph)
        }
        if (guide.on) {
            done()
            below.slideIn(-26.dpf, time = 340)
            return
        }
        moving = true
        shine()
        // A page that was drawn again has no size yet.
        if (below.isLayoutRequested) onceDrawn { layer.morph.closeInto(below.findViewWithTag(layer.door), done) }
        else layer.morph.closeInto(below.findViewWithTag(layer.door), done)
    }

    private fun onceDrawn(act: () -> Unit) {
        if (!isAttachedToWindow) return act()
        viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                viewTreeObserver.removeOnPreDrawListener(this)
                act()
                return true
            }
        })
    }

    private fun renew(layer: Layer) {
        val y = layer.page.scroll.scrollY
        val now = layer.make()
        now.scroll.startAt = y
        now.follow(layer.page)
        layer.morph.swap(now)
        layer.stale = false
    }

    /** The data changed: they are saved, and what is on the screen is drawn again, in the same place. */
    fun refresh() {
        save()
        redraw()
    }

    fun redraw() {
        layers.forEach { it.stale = true }
        home.stale = true
        layers.lastOrNull()?.let(::renew) ?: home.renewIfStale()
    }

    fun openCar(i: Int, from: View?) {
        if (moving) return
        carId = garage.cars[i].id
        Kit.buzz(this)
        val layer = Layer(CAR, "car:$carId") { CarPage(this, car!!) }
        val page = CarPage(this, car!!)
        page.films.forEach { it.poise() }
        moving = true
        val land = {
            home.bench.letGo()
            layer.morph = Morph(page)
            layers += layer
            stage.add(layer.morph, FILL, FILL)
            home.visibility = INVISIBLE
            home.bench.settle()
            moving = false
            page.arrived()
            shine()
        }
        if (guide.on || !Kit.lively) return land()
        home.leave()
        home.bench.dive(page, land)
    }

    private fun closeCar(gone: Int = -1) {
        val layer = layers.removeAt(layers.size - 1)
        val page = layer.page
        carId = ""
        if (gone < 0) home.renewIfStale()
        home.visibility = VISIBLE
        stage.removeView(layer.morph)
        layer.morph.removeView(page)
        if (guide.on || !Kit.lively) {
            home.stale = true
            home.renewIfStale()
            return
        }
        moving = true
        home.back(layer.door)
        home.bench.surface(page) { moving = false }
        if (gone >= 0) home.drop(gone)
        shine()
    }

    fun go(name: String, from: View?) {
        val door = from?.tag as? String ?: "go:$name"
        if (name != ACTS) front = -1
        push(name, from, door) {
            val c = car!!
            when (name) {
                SERVICE -> ServicePage(this, c)
                ACTS -> ActsPage(this, c)
                COSTS -> CostsPage(this, c)
                else -> PapersPage(this, c)
            }
        }
    }

    fun openYear(y: Int, from: View?) {
        Kit.buzz(this)
        year = y
        push(YEAR, from, "an:$y") { YearPage(this, car!!, year) }
    }

    /** To the year before or after, without leaving the page. */
    fun hop(by: Int) {
        year += by
        Kit.buzz(this)
        val old = layers.removeAt(layers.size - 1)
        val layer = Layer(YEAR, "an:$year", old.make)
        layer.morph = old.morph
        layers += layer
        renew(layer)
        (layer.page.scroll.list as View).slideIn(by * 46.dpf, time = 420)
    }

    fun openSettings(from: View?) {
        Kit.buzz(this)
        push(SETUP, from, "gear") { SettingsPage(this) }
    }

    /** Closes what is on top; false when there is nothing to close. */
    fun back(byGuide: Boolean = false): Boolean {
        when {
            moving -> Unit
            guide.on && !byGuide -> guide.stop()
            sites.isOpen -> sites.end()
            years != null -> years?.shut()
            panel.isOpen -> panel.shut()
            layers.isEmpty() -> return false
            view == CAR -> closeCar()
            else -> pop()
        }
        return true
    }

    /** The car is deleted: its page goes back into the notebook, then its card leaves the list. */
    fun forgetCar() {
        val c = car ?: return
        val i = garage.cars.indexOf(c)
        val own = garage.driver
        val licence = garage.licence
        garage.cars.removeAt(i)
        if (garage.cars.isEmpty()) {
            garage.driver = mutableListOf()
            garage.licence = Doc()
        }
        if (!save()) { // Nothing was written, so nothing is deleted.
            garage.driver = own
            garage.licence = licence
            garage.cars.add(i, c)
            return
        }
        garage.sweep()
        host.forget()
        Kit.buzz(this)
        panel.shut()
        while (layers.size > 1) stage.removeView(layers.removeAt(layers.size - 1).morph)
        layers[0].morph.visibility = VISIBLE
        closeCar(i)
    }

    /** Back to the list of cars at once, all drawn again. */
    fun reset() {
        panel.shut()
        years?.let(::removeView)
        years = null
        while (layers.isNotEmpty()) stage.removeView(layers.removeAt(layers.size - 1).morph)
        carId = ""
        front = -1
        home.visibility = VISIBLE
        home.stale = true
        home.renewIfStale()
    }

    /** While the guide speaks, what is under it is only looked at. */
    fun behindGuide(on: Boolean) {
        for (v in listOf(stage, panel)) v.importantForAccessibility = if (on) IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else IMPORTANT_FOR_ACCESSIBILITY_AUTO
    }

    /** The keyboard covers the lower part of the screen: what is written in goes above it, the page stays. */
    fun keyboard(tall: Int) {
        for (v in listOf(panel, sites)) {
            val p = v.layoutParams as MarginLayoutParams
            if (p.bottomMargin == tall) continue
            p.bottomMargin = tall
            v.layoutParams = p
        }
    }

    // ---------------------------------------------------------------- the day, the language, the theme

    /** The app was left open and it is another day now. */
    fun newDay(): Boolean {
        val now: LocalDate = Day.clock().toLocalDate()
        if (now == Day.today) return false
        Day.today = now
        refresh()
        return true
    }

    /** The old words fade into the new ones. */
    fun speak(lang: String) {
        if (lang == Say.lang) return
        Kit.buzz(this)
        val old = shot()
        host.pickLanguage(lang)
        refresh()
        panel.repaint()
        if (old != null) cover(old) { view, x -> view.alpha = 1 - x }.duration = 250
    }

    /** The new theme spreads in a circle from the finger. */
    fun skin(night: Boolean, from: View? = null) {
        if (night == Look.night) return
        val old = if (from != null) shot() else null
        val at = android.graphics.Rect()
        from?.let {
            it.getDrawingRect(at)
            offsetDescendantRectToMyCoords(it, at)
        }
        Look.night = night
        setBackgroundColor(Look.ground)
        home.bench.repaint()
        panel.repaint()
        redraw()
        host.bars()
        if (old == null) return
        val far = hypot(max(at.exactCenterX(), width - at.exactCenterX()), max(at.exactCenterY(), height - at.exactCenterY()))
        val hole = Path()
        cover(old) { view, x ->
            hole.rewind()
            hole.addCircle(at.exactCenterX(), at.exactCenterY(), far * SPREAD.getInterpolation(x), Path.Direction.CW)
            (view as Still).hole = hole
            view.invalidate()
        }.duration = 620
    }

    private fun shot(): Bitmap? {
        if (!Kit.lively || width == 0) return null
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
    }

    /** The screen as it was, on top, while it gives way to the new one. */
    private fun cover(old: Bitmap, step: (View, Float) -> Unit): android.animation.ValueAnimator {
        val view = Still(old)
        add(view, FILL, FILL)
        moving = true
        return glide(300, null, end = {
            removeView(view)
            moving = false
        }) { step(view, it) }
    }

    private class Still(private val picture: Bitmap) : View(Kit.context) {
        var hole: Path? = null

        override fun onDraw(canvas: Canvas) {
            hole?.let { canvas.clipOutPath(it) }
            canvas.drawBitmap(picture, 0f, 0f, null)
        }
    }

    // ---------------------------------------------------------------- the sign for a gift

    /** Once for each page that is opened, after it has arrived; not when the same page is only drawn again. */
    fun shine() {
        val now = "$carId|$view|$year"
        if (now == place || guide.on) return
        shine(if (place.isEmpty()) 1500 else 750)
        place = now
    }

    fun shine(wait: Long) {
        removeCallbacks(shining)
        postDelayed(shining, wait)
    }

    private fun shineNow() {
        if (moving) return shine(140)
        (layers.lastOrNull()?.morph ?: home).findViewWithTag<GiveButton>("give")?.shine()
    }

    fun give() {
        Kit.buzz(this)
        panel.show(tr("Susține Pistonel")) {
            add(hint(tr("Pistonel e gratuit și fără reclame. Dacă ți-e de folos, poți dona cât vrei. Nu e obligatoriu și toate funcțiile rămân la fel.")), left = 2, right = 2)
            add(mainButton(tr("Donează pe Ko-fi"), "give") { host.openGift() }, FILL, 52, top = 16)
            add(note(tr("Se deschide ko-fi.com în browser. Plata se face acolo, nu în aplicație.")).pad(10), FILL)
        }
    }

    companion object {
        const val CAR = "car"
        const val SERVICE = "Service"
        const val ACTS = "Expirări"
        const val COSTS = "Costuri"
        const val PAPERS = "Documente"
        const val YEAR = "An"
        const val SETUP = "setup"
        private val SPREAD = PathInterpolator(.4f, 0f, .2f, 1f)
    }
}

/** Something that is short of its end, in its three states. */
fun level(left: Int?): String = if (left == null) "" else if (left < 0) "bad" else if (left <= 30) "soon" else ""
