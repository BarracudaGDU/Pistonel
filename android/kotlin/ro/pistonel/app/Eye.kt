package ro.pistonel.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** A photo as plain pixels, so that the reading does not depend on Android. */
class Picture(val w: Int, val h: Int, val dots: IntArray)

/** A straight strip of a photo: its middle, half its length and half its height, and the direction in which it is read. */
class Strip(val x: Double, val y: Double, val long: Double, val tall: Double, val angle: Double)

/** A piece of text, and how sure the reader is of its signs, on average. */
class Word(val text: String, val sure: Double, val at: Strip)

/**
 * Reads the text of a photo on the phone, with two small networks of PaddleOCR (Apache 2.0): one shows where the text is, the other reads one strip at a time.
 * [signs] are the ones the second can answer with, in its order.
 */
class Eye(find: ByteArray, read: ByteArray, private val signs: String) : AutoCloseable {
    private val home = OrtEnvironment.getEnvironment()
    private val finder: OrtSession
    private val reader: OrtSession

    init {
        val o = OrtSession.SessionOptions().apply { setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 4)) }
        finder = home.createSession(find, o)
        reader = home.createSession(read, o)
    }

    override fun close() {
        finder.close()
        reader.close()
    }

    /** Everything written in the photo, whichever way it was held. */
    fun words(p: Picture): List<Word> {
        var strips = strips(p, 0, 0, p.w, p.h)
        if (strips.isEmpty()) return emptyList()
        // A certificate that fills only a part of the photo is looked at again from closer.
        val x0 = strips.minOf { it.x - it.long }
        val x1 = strips.maxOf { it.x + it.long }
        val y0 = strips.minOf { it.y - it.long }
        val y1 = strips.maxOf { it.y + it.long }
        val room = .06 * max(x1 - x0, y1 - y0)
        val left = (x0 - room).toInt().coerceIn(0, p.w - 1)
        val top = (y0 - room).toInt().coerceIn(0, p.h - 1)
        val w = min(p.w - left, (x1 - x0 + 2 * room).toInt())
        val h = min(p.h - top, (y1 - y0 + 2 * room).toInt())
        if (max(p.w, p.h) > SIDE * 1.1 && max(w, h) < .8 * max(p.w, p.h) && min(w, h) > 64) strips(p, left, top, w, h).let { if (it.size >= strips.size * .7) strips = it }
        strips = upright(p, strips)
        return strips.map { read(p, it) }.filter { it.text.isNotBlank() }
    }

    // ---------------------------------------------------------------- where the text is

    private fun strips(p: Picture, left: Int, top: Int, wide: Int, high: Int): List<Strip> {
        val k = min(1.0, SIDE / max(wide, high).toDouble())
        val w = max(1, (wide * k / 32).roundToInt()) * 32
        val h = max(1, (high * k / 32).roundToInt()) * 32
        val sx = wide / w.toDouble()
        val sy = high / h.toDouble()
        val data = FloatBuffer.allocate(3 * w * h)
        val all = data.array()
        val n = max(1, ceil(max(sx, sy) - .2).toInt())
        val rgb = DoubleArray(3)
        for (y in 0 until h) for (x in 0 until w) {
            rgb.fill(0.0)
            for (a in 0 until n) for (b in 0 until n) dot(p, left + (x + (a + .5) / n) * sx - .5, top + (y + (b + .5) / n) * sy - .5, rgb)
            for (c in 0..2) all[c * w * h + y * w + x] = ((rgb[2 - c] / (n * n) / 255 - MEAN[c]) / SPREAD[c]).toFloat()
        }
        val map = FloatArray(w * h)
        OnnxTensor.createTensor(home, data, longArrayOf(1, 3, h.toLong(), w.toLong())).use { t -> finder.run(mapOf("x" to t)).use { (it[0] as OnnxTensor).floatBuffer.get(map) } }
        return spots(map, w, h).map { Strip(left + (it.x + .5) * sx, top + (it.y + .5) * sy, it.long * sx, it.tall * sy, it.angle) }
    }

    /** The islands of the map, each as the tightest strip around it, a little widened because the network draws only the core of the text. */
    private fun spots(map: FloatArray, w: Int, h: Int): List<Strip> {
        val seen = BooleanArray(map.size)
        val queue = IntArray(map.size)
        val found = ArrayList<Pair<List<IntArray>, Strip>>()
        for (start in map.indices) {
            if (seen[start] || map[start] <= .3f) continue
            var end = 1
            var next = 0
            var sum = 0.0
            queue[0] = start
            seen[start] = true
            val rows = HashMap<Int, IntArray>() // The ends of each row are enough for the outline.
            while (next < end) {
                val i = queue[next++]
                val x = i % w
                val y = i / w
                sum += map[i]
                rows.getOrPut(y) { intArrayOf(x, x) }.let {
                    it[0] = min(it[0], x)
                    it[1] = max(it[1], x)
                }
                for (dy in -1..1) for (dx in -1..1) {
                    val a = x + dx
                    val b = y + dy
                    if (a < 0 || b < 0 || a >= w || b >= h) continue
                    val j = b * w + a
                    if (!seen[j] && map[j] > .3f) {
                        seen[j] = true
                        queue[end++] = j
                    }
                }
            }
            if (end < 12 || sum / end < .5) continue
            val edge = hull(rows.flatMap { (y, x) -> listOf(intArrayOf(x[0], y), intArrayOf(x[1], y)) })
            found += edge to tight(edge)
        }
        // One or two letters are as tall as they are long and say nothing about the direction; they follow the longer strips.
        val turn = lean(found.map { it.second })
        return found.map { (edge, s) -> if (s.long > 1.8 * s.tall && abs(cos(s.angle - turn)) > .8) s else around(edge, turn) }.filter { it.tall >= 1.5 }.map {
            val more = 1.7 * it.long * it.tall / (it.long + it.tall)
            Strip(it.x, it.y, it.long + more, it.tall + more, it.angle)
        }
    }

    private fun hull(dots: List<IntArray>): List<IntArray> {
        val all = dots.sortedBy { it[0] * 65536 + it[1] }
        if (all.size < 3) return all
        fun half(from: List<IntArray>): List<IntArray> {
            val out = ArrayList<IntArray>()
            for (d in from) {
                while (out.size > 1) {
                    val a = out[out.size - 2]
                    val b = out[out.size - 1]
                    if ((b[0] - a[0]) * (d[1] - a[1]) - (b[1] - a[1]) * (d[0] - a[0]) > 0) break
                    out.removeAt(out.size - 1)
                }
                out += d
            }
            return out.dropLast(1)
        }
        return half(all) + half(all.reversed())
    }

    private fun around(edge: List<IntArray>, angle: Double): Strip {
        val c = cos(angle)
        val s = sin(angle)
        val u = edge.map { it[0] * c + it[1] * s }
        val v = edge.map { it[1] * c - it[0] * s }
        val a = (u.min() + u.max()) / 2
        val b = (v.min() + v.max()) / 2
        return Strip(a * c - b * s, a * s + b * c, (u.max() - u.min() + 1) / 2, (v.max() - v.min() + 1) / 2, angle)
    }

    private fun tight(edge: List<IntArray>): Strip {
        val best = edge.indices.map { i ->
            val a = edge[i]
            val b = edge[(i + 1) % edge.size]
            around(edge, atan2((b[1] - a[1]).toDouble(), (b[0] - a[0]).toDouble()))
        }.minByOrNull { it.long * it.tall }!!
        return if (best.long >= best.tall) best else Strip(best.x, best.y, best.tall, best.long, best.angle + PI / 2)
    }

    /** The direction of most of the text, between -90 and 90 degrees. */
    private fun lean(all: List<Strip>): Double {
        val long = all.filter { it.long > 2.5 * it.tall }
        if (long.isEmpty()) return 0.0
        // Twice the angle, so that a strip and the same one turned around count alike.
        val near = atan2(long.sumOf { it.long * sin(2 * it.angle) }, long.sumOf { it.long * cos(2 * it.angle) }) / 2
        return if (near.isNaN()) 0.0 else near
    }

    /** The photo may be on its side or upside down: a few long strips are read both ways, and the way that makes sense stays. */
    private fun upright(p: Picture, all: List<Strip>): List<Strip> {
        val way = lean(all)
        fun along(s: Strip, to: Double) = if (cos(s.angle - to) >= 0) s else Strip(s.x, s.y, s.long, s.tall, s.angle + PI)
        val probe = all.sortedByDescending { min(it.long / it.tall, 8.0) * it.tall }.take(7)
        val best = listOf(way, way + PI).maxByOrNull { to -> probe.sumOf { read(p, along(it, to)).sure } }!!
        return all.map { along(it, best) }
    }

    // ---------------------------------------------------------------- what it says

    /** The same text, seen a little differently each time. */
    fun again(p: Picture, w: Word): List<String> = listOf(.88, 1.12, 1.25).map { read(p, w.at, it).text }

    /** [more] widens the strip above and below, for a second look at the same text. */
    fun read(p: Picture, s: Strip, more: Double = 1.0): Word {
        val tall = s.tall * more
        val long = s.long + s.tall * (more - 1)
        val k = 2 * tall / 48
        val w = (2 * long / k).roundToInt().coerceIn(8, 2400)
        val full = max(w, 320)
        val data = FloatBuffer.allocate(3 * 48 * full)
        val all = data.array()
        val c = cos(s.angle) * k
        val d = sin(s.angle) * k
        val n = max(1, ceil(k - .2).toInt()).coerceAtMost(4)
        val rgb = DoubleArray(3)
        for (y in 0 until 48) for (x in 0 until w) {
            rgb.fill(0.0)
            for (a in 0 until n) for (b in 0 until n) {
                val u = x + (a + .5) / n - w / 2.0
                val v = y + (b + .5) / n - 24
                dot(p, s.x + u * c - v * d - .5, s.y + u * d + v * c - .5, rgb)
            }
            for (i in 0..2) all[i * 48 * full + y * full + x] = (rgb[2 - i] / (n * n) / 127.5 - 1).toFloat()
        }
        OnnxTensor.createTensor(home, data, longArrayOf(1, 3, 48, full.toLong())).use { t ->
            reader.run(mapOf("x" to t)).use { r ->
                val out = r[0] as OnnxTensor
                val shape = out.info.shape
                val many = shape[2].toInt()
                val odds = FloatArray(shape[1].toInt() * many)
                out.floatBuffer.get(odds)
                val text = StringBuilder()
                var sum = 0.0
                var last = 0
                for (i in 0 until shape[1].toInt()) {
                    var top = 0
                    for (j in 1 until many) if (odds[i * many + j] > odds[i * many + top]) top = j
                    if (top != 0 && top != last) {
                        text.append(signs[top - 1])
                        sum += odds[i * many + top]
                    }
                    last = top
                }
                return Word(text.toString().trim(), if (text.isEmpty()) 0.0 else sum / text.length, s)
            }
        }
    }

    /** Adds the colour between the four nearest pixels; outside the photo stands its edge. */
    private fun dot(p: Picture, x: Double, y: Double, into: DoubleArray) {
        val a = x.coerceIn(0.0, p.w - 1.0)
        val b = y.coerceIn(0.0, p.h - 1.0)
        val x0 = a.toInt()
        val y0 = b.toInt()
        val x1 = min(x0 + 1, p.w - 1)
        val y1 = min(y0 + 1, p.h - 1)
        val fx = a - x0
        val fy = b - y0
        val i = p.dots[y0 * p.w + x0]
        val j = p.dots[y0 * p.w + x1]
        val k = p.dots[y1 * p.w + x0]
        val l = p.dots[y1 * p.w + x1]
        for (c in 0..2) {
            val s = 16 - 8 * c
            into[c] += ((i shr s and 255) * (1 - fx) + (j shr s and 255) * fx) * (1 - fy) + ((k shr s and 255) * (1 - fx) + (l shr s and 255) * fx) * fy
        }
    }

    private companion object {
        const val SIDE = 1600 // The longest side on which the text is looked for.
        val MEAN = doubleArrayOf(.485, .456, .406)
        val SPREAD = doubleArrayOf(.229, .224, .225)
    }
}
