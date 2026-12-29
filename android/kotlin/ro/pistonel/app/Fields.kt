package ro.pistonel.app

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.content.res.Configuration
import android.graphics.Paint
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

enum class Keys { TEXT, NUMBER, CAPS }

/** A place to write in, without the line that Android draws under it. */
@SuppressLint("ViewConstructor")
open class Input(value: String, ink: Ink, keys: Keys, most: Int, hint: String = "") : EditText(Kit.context) {
    init {
        background = null
        setPadding(0, 0, 0, 0)
        includeFontPadding = false
        gravity = Gravity.CENTER_VERTICAL
        typeface = Kit.font(ink.weight)
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Kit.sp(ink.size))
        setTextColor(ink.tone)
        letterSpacing = ink.gap
        fontFeatureSettings = "tnum"
        setHintTextColor(Look.c("b3bac6", "7d8c86"))
        this.hint = hint
        highlightColor = Look.c("17543c/.26", "a9d6bc/.36")
        isSingleLine = true
        inputType = when (keys) {
            Keys.NUMBER -> InputType.TYPE_CLASS_NUMBER
            Keys.CAPS -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            Keys.TEXT -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        if (keys == Keys.NUMBER) keyListener = android.text.method.DigitsKeyListener.getInstance("0123456789.,\u00a0")
        filters = arrayOf(InputFilter.LengthFilter(most))
        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
        setText(value)
    }

    fun ask() {
        requestFocus()
        context.getSystemService(InputMethodManager::class.java).showSoftInput(this, 0)
    }

    val words get() = text.toString().trim()
}

/** A name, and under it a place to write in. */
class Field(name: String, value: String, private val ground: String, keys: Keys = Keys.TEXT, most: Int = 40, small: Boolean = false, private val needed: Boolean = false) : Stack(true) {
    private val input = Input(value, Look.t(if (small) 15 else 16), keys, most)
    val text get() = input.words

    init {
        add(Txt(name, Look.t(12, tone = Look.muted)), left = 2, bottom = 5)
        input.setPadding((if (small) 13 else 15).dp, 0, (if (small) 13 else 15).dp, 0)
        input.contentDescription = name
        add(input, FILL, 48)
        input.setOnFocusChangeListener { _, on -> edge(if (on) Look.s("17202c", "e8eee9") else "ffffff/0") }
        edge("ffffff/0")
    }

    private fun edge(tone: String) {
        input.background = Face(15, "bg $ground; line 1 $tone")
    }

    fun write(value: String) = input.setText(value)

    /** False when it is empty and must not be: the person is brought to it. */
    fun check(): Boolean {
        if (!needed || text.isNotEmpty()) return true
        input.ask()
        edge(Look.s("c2281c", "f7a59c"))
        return false
    }
}

private val DIGITS = "0123456789".toCharArray()

/** A number written large, with its unit. */
class Huge(name: String, value: Long, unit: String, most: Int, private val service: Boolean) : Stack(false) {
    private val input = object : Input(if (value > 0) Say.nr(value) else "", Look.t(40, 500, gap = -.045f), Keys.NUMBER, most, "0") {}
    val number get() = digits(input.words)

    init {
        pad(19, 9)
        input.setSelectAllOnFocus(true)
        input.contentDescription = name
        input.setHintTextColor(Look.c("c6c9ce", "74837d"))
        add(input, 0, 60, right = 8, share = 1f)
        add(Txt(unit, Look.t(15, tone = Look.muted)), top = 12)
        input.setOnFocusChangeListener { _, on -> edge(if (on) Look.s("175a42", "8fc6a9") else "ffffff/0") }
        edge("ffffff/0")
        input.addTextChangedListener(object : TextWatcher {
            private var busy = false

            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) = Unit

            override fun afterTextChanged(s: Editable) {
                if (busy) return
                busy = true
                val n = digits(s.toString())
                val now = if (n > 0) Say.nr(n) else ""
                if (now != s.toString()) {
                    // The cursor stays after the same digit, also when one is changed in the middle.
                    val after = s.drop(input.selectionEnd.coerceAtLeast(0)).count(Char::isDigit)
                    input.setText(now)
                    var at = input.text.length
                    repeat(after) { at = maxOf(0, now.lastIndexOfAny(DIGITS, at - 1)) }
                    input.setSelection(minOf(at, input.text.length))
                }
                busy = false
            }
        })
        setOnClickListener { input.ask() }
    }

    private fun edge(tone: String) {
        background = Face(22, "bg ${Look.field}; line 1 $tone")
    }

    fun check(): Boolean {
        if (number > 0) return true
        input.ask()
        edge(Look.s("c2281c", "f7a59c"))
        return false
    }
}

/** A day, chosen in the phone's own calendar. */
class DayField(name: String, value: LocalDate, ground: String, private val last: LocalDate? = Day.today, private val first: LocalDate? = null, private val changed: (LocalDate) -> Unit = {}) : Stack(true) {
    var day = value
        set(value) {
            field = value
            text.say(Say.fullLong(value))
        }
    private val text = Txt(Say.fullLong(value), Look.t(16), lines = 1)

    init {
        add(Txt(name, Look.t(12, tone = Look.muted)), left = 2, bottom = 5)
        add(row {
            pad(15, 0, 14, 0)
            background = Face(15, "bg $ground")
            add(text, 0, share = 1f)
            add(Sign("day", 20, Look.ink))
            contentDescription = "$name, ${Say.fullLong(value)}"
        }.press(.985f) {
            pickDay(day, last, first) {
                day = it
                changed(it)
            }
        }, FILL, 48)
    }
}

/** An hour, chosen on the phone's own clock. */
class HourField(name: String, value: String, ground: String, private val changed: () -> Unit) : Stack(true) {
    var hour = value
        private set
    private val text = Txt(value, Look.t(16), lines = 1)

    init {
        add(Txt(name, Look.t(12, tone = Look.muted)), left = 2, bottom = 5)
        add(row {
            pad(15, 0, 14, 0)
            background = Face(15, "bg $ground")
            add(text, 0, share = 1f)
            add(Sign("clock", 20, Look.ink))
            contentDescription = "$name, $hour"
        }.press(.985f) { field ->
            val (h, m) = hour.split(":").map(String::toInt)
            android.app.TimePickerDialog(ownDialog(), { _, a, b ->
                hour = "%02d:%02d".format(java.util.Locale.ROOT, a, b)
                text.say(hour)
                field.contentDescription = "$name, $hour"
                changed()
            }, h, m, true).show()
        }, FILL, 48)
    }
}

/** The phone's own dialogs, in the theme and the language of the app. */
private fun ownDialog() = ContextThemeWrapper(Kit.context, if (Look.night) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert).apply {
    applyOverrideConfiguration(Configuration().apply { setLocale(Locale(Say.lang, mapOf("ro" to "RO", "hu" to "HU").getOrDefault(Say.lang, "GB"))) })
}

fun pickDay(day: LocalDate, last: LocalDate?, first: LocalDate? = null, done: (LocalDate) -> Unit) {
    DatePickerDialog(ownDialog(), { _, y, m, d -> done(LocalDate.of(y, m + 1, d)) }, day.year, day.monthValue - 1, day.dayOfMonth).run {
        if (last != null) datePicker.maxDate = last.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
        if (first != null) datePicker.minDate = first.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        show()
    }
}

/** A few answers beside each other, one of them chosen. */
class Picks(names: List<Pair<String, String>>, chosen: String, private val pick: (String) -> Unit) : Stack(false) {
    private val all = names.map { (key, name) -> key to Txt(name, Look.t(14, 500), lines = 1).centred() }
    var value = chosen
        private set

    init {
        all.forEachIndexed { i, (key, v) ->
            v.gravity = MIDDLE
            v.isClickable = true
            v.setOnClickListener {
                if (key == value) return@setOnClickListener
                Kit.buzz(this)
                value = key
                paint()
                pick(key)
            }
            add(v, 0, 52, left = if (i > 0) 8 else 0, share = 1f)
        }
        paint()
    }

    private fun paint() = all.forEach { (key, v) ->
        val on = key == value
        v.background = Face(20, if (!on) "bg ${Look.field}" else Look.s("bg 1f6f52", "lin 170 bde4cd 97caae; sh 0 6 16 08120f/.24"))
        v.setTextColor(if (on) Look.onMain else Look.ink)
        v.isSelected = on
    }
}

/** What was changed, each with its tick. */
class Ticks(private val names: List<String>, on: List<String>) : Pile() {
    private val chosen = on.toMutableSet()
    val value get() = names.filter { it in chosen }.joinToString(", ")

    init {
        add(grid(2, 8, 8, names.map(::one), 62))
    }

    private fun one(name: String) = row {
        pad(16, 0, 12, 0)
        val word = Txt(tr(name), Look.t(if (Say.lang == "hu") (if (tr(name).length > 12) 12 else 13) else 14), 1.25f, 2)
        val sign = Sign("check", 15, Look.c("ffffff", "12261d"), 2.4f)
        val dot = pile { add(sign, 15, 15, at = MIDDLE) }
        add(word, 0, right = 6, share = 1f)
        add(dot, 24, 24)
        contentDescription = tr(name)
        fun paint() {
            val on = name in chosen
            background = Face(20, "bg " + if (on) Look.s("e3f0ea", "3b5349") else Look.field)
            word.setTextColor(if (on) Look.ink else Look.muted)
            dot.background = Face(99, if (on) "bg ${Look.s("1f6f52", "b9e2ca")}" else "bg ffffff/0; line 1.5 ${Look.s("d7dade", "4c5d59")}")
            sign.visibility = if (on) VISIBLE else INVISIBLE
            isSelected = on
        }
        paint()
        isClickable = true
        setOnClickListener {
            if (!chosen.remove(name)) chosen += name
            Kit.buzz(this)
            paint()
            if (name !in chosen || !Kit.lively) return@setOnClickListener
            sign.scaleX = .3f
            sign.scaleY = .3f
            sign.animate().scaleX(1f).scaleY(1f).setDuration(450).setInterpolator(Spring).start()
        }
    }
}

/** The kinds of repairs, with their pictures. */
class KindPicks(chosen: String) : Pile() {
    var value = chosen
        private set
    private val cells: List<Stack> = KINDS.map(::one)

    init {
        add(grid(3, 8, 8, cells))
        paint()
    }

    private fun one(name: String): Stack = col {
        gravity = Gravity.CENTER_HORIZONTAL
        pad(4, 8, 4, 11)
        add(part(name, 58), 58, 58, bottom = 2)
        add(Txt(tr(name), Look.t(13), lines = 1), WRAP)
        contentDescription = tr(name)
    }.press(.94f) {
        value = name
        Kit.buzz(it)
        paint()
    }

    private fun paint() = cells.forEachIndexed { i, v ->
        val on = KINDS[i] == value
        v.background = Face(18, if (on) Look.s("lin 145 2a5cba 12327a", "lin 170 c5d7fa 9db8ee; sh 0 6 16 080e1c/.24") else "bg ${Look.field}")
        (v.getChildAt(1) as Txt).setTextColor(if (on) Look.c("ffffff", "18264a") else Look.ink)
        v.isSelected = on
    }
}

/** What an appointment is for, with pictures. */
class PlanPicks(chosen: String, private val picked: () -> Unit) : Stack(true) {
    var value = chosen
        private set
    private val cells = PLANS.map(::one)

    init {
        cells.chunked(4).forEachIndexed { j, line ->
            // The last one takes the place of two.
            add(row { line.forEachIndexed { i, v -> add(v, 0, 86, left = if (i > 0) 8 else 0, share = if (j == 1 && i == 2) 2f else 1f) } }, top = if (j > 0) 8 else 0)
        }
        paint()
    }

    private fun one(name: String): Stack = col {
        gravity = MIDDLE
        pad(2, 6, 2, 8)
        add(if (name in DOCS) paper(name, 48) else part(name, 48), 48, 48, bottom = 3)
        add(Txt(tr(name), Look.t(if (tr(name).length > 10) 11 else 12, 500, gap = if (tr(name).length > 10) -.03f else 0f), lines = 1).centred())
        contentDescription = tr(name)
    }.press(.94f) {
        value = name
        Kit.buzz(it)
        paint()
        picked()
    }

    private fun paint() = cells.forEachIndexed { i, v ->
        val on = PLANS[i] == value
        v.background = Face(18, if (on) Look.s("bg ffffff; line 2 1f6f52", "bg 33423e; line 2 b9e2ca") else "bg ${Look.field}")
        v.isSelected = on
    }
}

/** Several answers beside each other, each on or off. */
class Several(private val names: List<Pair<Int, String>>, on: List<Int>) : Stack(false) {
    private val chosen = on.toMutableSet()
    private var closed = emptySet<Int>() // Those that make no sense now.
    private val all = names.map { (_, name) -> Txt(name, Look.t(13, 500), 1.2f, 2).centred() }
    val value get() = names.map { it.first }.filter { it in chosen && it !in closed }

    init {
        all.forEachIndexed { i, v ->
            v.gravity = MIDDLE
            v.pad(6, 0)
            v.isClickable = true
            v.setOnClickListener {
                val key = names[i].first
                if (!chosen.remove(key)) chosen += key
                Kit.buzz(this)
                paint()
            }
            add(v, 0, 48, left = if (i > 0) 8 else 0, share = 1f)
        }
        paint()
    }

    fun close(keys: Set<Int>) {
        closed = keys
        paint()
    }

    private fun paint() = all.forEachIndexed { i, v ->
        val key = names[i].first
        val on = key in value
        v.background = Face(18, if (!on) "bg ${Look.field}" else Look.s("bg 1f6f52", "lin 170 bde4cd 97caae"))
        v.setTextColor(if (on) Look.onMain else Look.ink)
        v.alpha = if (key in closed) .45f else 1f
        v.isEnabled = key !in closed
        v.isSelected = on
    }
}

/** The three steps of a form, the passed ones coloured. */
class Pace(back: () -> Unit) : Stack(false) {
    private val prev = pile { add(Sign("back", 20, Look.ink), 20, 20, at = MIDDLE) }.press { back() }.named(tr("Înapoi"))
    private val marks = List(3) { View(context) }

    init {
        add(prev, 44, 44, left = -12, right = 5)
        marks.forEachIndexed { i, v -> add(v, 0, 4, left = if (i > 0) 5 else 0, share = 1f) }
        at(0)
    }

    fun at(n: Int) {
        prev.visibility = if (n == 0) GONE else VISIBLE
        marks.forEachIndexed { i, v -> v.background = Face(2, "bg " + if (i <= n) Look.s("1f6f52", "b9e2ca") else Look.s("e7eaef", "445450")) }
    }
}

/** The certificate as the camera should see it; while it is read, the photo itself with a light that goes over it. */
class Finder : Pile() {
    private val white = Paint().apply { color = android.graphics.Color.WHITE }
    private val sheet = col {
        background = Face(10, Look.s("lin 160 e9ebef c3c7cf", "lin 160 c9cdd5 a0a6b1"))
        pad(16, 10)
        Talon.FIELDS.take(6).forEach { f ->
            add(row {
                add(Txt(f.code, Look.t(12, 600, Look.c("4a4f59", "2f343e")), 1.2f, 1).apply { typeface = android.graphics.Typeface.create(Kit.font(600), android.graphics.Typeface.ITALIC) }, 30)
                add(View(context).face(Face(2, "bg 8d929d")), 0, 5, share = .8f)
                space(.2f)
            }, FILL, 0, share = 1f)
        }
    }
    private val light = View(context)
    private var run: android.animation.ValueAnimator? = null

    init {
        background = Face(22, "bg " + Look.s("20242d", "22302c"))
        rounded(22)
        add(sheet, 230, 142, at = MIDDLE)
        light.background = Face(0, "lin 180 ffffff/0 ffffff/.4")
        light.alpha = 0f
    }

    fun scan(photo: android.graphics.Bitmap?) {
        if (photo != null) {
            removeView(sheet)
            add(Print(photo, 0, false, true), FILL, FILL)
        }
        add(light, FILL, 70)
        light.alpha = 1f
        if (!Kit.lively) return
        run = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1100
            repeatCount = -1
            repeatMode = android.animation.ValueAnimator.REVERSE
            addUpdateListener { light.translationY = (it.animatedValue as Float) * (this@Finder.height + 20.dp) - 70.dp }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        run?.cancel()
    }

    override fun dispatchDraw(canvas: android.graphics.Canvas) {
        super.dispatchDraw(canvas)
        val a = 14.dpf
        val l = 24.dpf
        val w = 3.dpf
        val r = width - a
        val b = height - a
        canvas.drawRect(a, a, a + l, a + w, white)
        canvas.drawRect(a, a, a + w, a + l, white)
        canvas.drawRect(r - l, a, r, a + w, white)
        canvas.drawRect(r - w, a, r, a + l, white)
        canvas.drawRect(a, b - w, a + l, b, white)
        canvas.drawRect(a, b - l, a + w, b, white)
        canvas.drawRect(r - l, b - w, r, b, white)
        canvas.drawRect(r - w, b - l, r, b, white)
    }
}
