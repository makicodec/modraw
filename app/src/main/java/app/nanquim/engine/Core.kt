package app.nanquim.engine

import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** Lado de cada bloco (tile) de pixels. */
const val TS = 128
const val TN = TS * TS

/** Retângulo inteiro mutável; vazio quando x1 <= x0. */
class IRect(@JvmField var x0: Int = 0, @JvmField var y0: Int = 0, @JvmField var x1: Int = 0, @JvmField var y1: Int = 0) {
    val empty get() = x1 <= x0 || y1 <= y0
    val w get() = x1 - x0
    val h get() = y1 - y0
    fun add(a: Int, b: Int, c: Int, d: Int) {
        if (c <= a || d <= b) return
        if (empty) { x0 = a; y0 = b; x1 = c; y1 = d } else {
            if (a < x0) x0 = a; if (b < y0) y0 = b; if (c > x1) x1 = c; if (d > y1) y1 = d
        }
    }
    fun add(r: IRect) = add(r.x0, r.y0, r.x1, r.y1)
    fun clip(w: Int, h: Int): IRect { x0 = x0.coerceIn(0, w); x1 = x1.coerceIn(0, w); y0 = y0.coerceIn(0, h); y1 = y1.coerceIn(0, h); return this }
    fun copy() = IRect(x0, y0, x1, y1)
    fun clear() { x0 = 0; y0 = 0; x1 = 0; y1 = 0 }
    fun contains(x: Int, y: Int) = x in x0 until x1 && y in y0 until y1
}

object Par {
    val n = Runtime.getRuntime().availableProcessors().coerceIn(1, 8)
    private val pool = Executors.newFixedThreadPool(n) { r -> Thread(r, "nq-par").apply { isDaemon = true } }
    /** Executa f(i) para i em 0 until count, dividindo entre os núcleos. Não pode ser aninhado. */
    fun each(count: Int, f: (Int) -> Unit) {
        if (count <= 0) return
        if (count == 1 || n == 1 || Thread.currentThread().name == "nq-par") { for (i in 0 until count) f(i); return }
        val next = java.util.concurrent.atomic.AtomicInteger(0)
        val jobs = List(minOf(n, count)) { Callable<Unit> { while (true) { val i = next.getAndIncrement(); if (i >= count) break; f(i) } } }
        for (r in pool.invokeAll(jobs)) r.get()
    }
    /** Linhas em faixas, para filtros. */
    fun rows(h: Int, f: (Int) -> Unit) {
        val band = maxOf(1, h / (n * 4))
        each((h + band - 1) / band) { b -> for (y in b * band until minOf(h, (b + 1) * band)) f(y) }
    }
}

/** Imagem em blocos com alfa pré-multiplicado. Bloco nulo = transparente. */
/** Blocos de uma cor só: um único bloco na memória serve para todos os iguais. Ninguém escreve num bloco guardado, então dividir é seguro (veja Writer). */
object Flat {
    private val map = HashMap<Int, java.lang.ref.WeakReference<IntArray>>()
    /** O bloco para guardar no lugar de "a": nulo se for vazio, o compartilhado se for liso, ou ele mesmo. */
    fun of(a: IntArray): IntArray? { val c = a[0]; for (v in a) if (v != c) return a; if (c == 0) return null
        synchronized(map) { map[c]?.get()?.let { return it }; if (map.size > 4000) map.values.removeAll { it.get() == null }; map[c] = java.lang.ref.WeakReference(a); return a } }
}

class Tiles(@JvmField val w: Int, @JvmField val h: Int) {
    /** Troca os blocos lisos novos (os que não estão em "old") pelos compartilhados. */
    fun tidy(old: Tiles?) { val o = old?.t; for (i in t.indices) { val a = t[i] ?: continue; if (o == null || i >= o.size || o[i] !== a) t[i] = Flat.of(a) } }
    @JvmField val tw = (w + TS - 1) / TS
    @JvmField val th = (h + TS - 1) / TS
    @JvmField val t = arrayOfNulls<IntArray>(tw * th)

    fun copy(): Tiles { val c = Tiles(w, h); System.arraycopy(t, 0, c.t, 0, t.size); return c }
    fun get(x: Int, y: Int): Int {
        if (x < 0 || y < 0 || x >= w || y >= h) return 0
        val a = t[(y / TS) * tw + x / TS] ?: return 0
        return a[(y % TS) * TS + x % TS]
    }
    fun toFlat(): IntArray {
        val o = IntArray(w * h)
        for (ty in 0 until th) for (tx in 0 until tw) {
            val a = t[ty * tw + tx] ?: continue
            val cw = minOf(TS, w - tx * TS)
            for (y in 0 until minOf(TS, h - ty * TS)) System.arraycopy(a, y * TS, o, (ty * TS + y) * w + tx * TS, cw)
        }
        return o
    }
    fun setFlat(o: IntArray) {
        for (ty in 0 until th) for (tx in 0 until tw) {
            val a = IntArray(TN); var any = 0
            val cw = minOf(TS, w - tx * TS)
            for (y in 0 until minOf(TS, h - ty * TS)) System.arraycopy(o, (ty * TS + y) * w + tx * TS, a, y * TS, cw)
            for (v in a) any = any or v
            t[ty * tw + tx] = if (any == 0) null else a
        }
    }
    fun bounds(): IRect {
        val r = IRect()
        for (ty in 0 until th) for (tx in 0 until tw) {
            val a = t[ty * tw + tx] ?: continue
            var x0 = TS; var x1 = -1; var y0 = TS; var y1 = -1
            for (y in 0 until TS) for (x in 0 until TS) if (a[y * TS + x] != 0) {
                if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
            }
            if (x1 >= 0) r.add(tx * TS + x0, ty * TS + y0, tx * TS + x1 + 1, ty * TS + y1 + 1)
        }
        return r.clip(w, h)
    }
}

/** Escrita com cópia-na-escrita: os blocos antigos continuam intactos no histórico. */
class Writer(@JvmField val tiles: Tiles) {
    @JvmField val orig: Array<IntArray?> = tiles.t.clone()
    private val owned = BooleanArray(tiles.t.size)
    fun tile(i: Int): IntArray {
        if (owned[i]) return tiles.t[i]!!
        val a = tiles.t[i]?.clone() ?: IntArray(TN)
        tiles.t[i] = a; owned[i] = true
        return a
    }
    fun set(x: Int, y: Int, v: Int) {
        if (x < 0 || y < 0 || x >= tiles.w || y >= tiles.h) return
        tile((y / TS) * tiles.tw + x / TS)[(y % TS) * TS + x % TS] = v
    }
}

/* ---------- cor ---------- */
fun d255(v: Int): Int { val t = v + 128; return (t + (t shr 8)) shr 8 }
fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
fun c8(v: Int) = if (v < 0) 0 else if (v > 255) 255 else v
fun c8(v: Float) = c8((v + 0.5f).toInt())
fun premul(c: Int): Int {
    val a = c ushr 24
    if (a == 255) return c
    if (a == 0) return 0
    return argb(a, d255((c shr 16 and 255) * a), d255((c shr 8 and 255) * a), d255((c and 255) * a))
}
fun unpremul(c: Int): Int {
    val a = c ushr 24
    if (a == 255 || a == 0) return c
    val h = a shr 1
    return argb(a, minOf(255, ((c shr 16 and 255) * 255 + h) / a), minOf(255, ((c shr 8 and 255) * 255 + h) / a), minOf(255, ((c and 255) * 255 + h) / a))
}
/** Multiplica cor pré-multiplicada por m (0..255). */
fun scale(c: Int, m: Int): Int {
    if (m >= 255 || c == 0) return c
    if (m <= 0) return 0
    var rb = (c and 0xff00ff) * m + 0x800080
    rb = ((rb + ((rb ushr 8) and 0xff00ff)) ushr 8) and 0xff00ff
    var ag = ((c ushr 8) and 0xff00ff) * m + 0x800080
    ag = (ag + ((ag ushr 8) and 0xff00ff)) and 0xff00ff.inv()
    return rb or ag
}
fun over(d: Int, s: Int): Int {
    val sa = s ushr 24
    if (sa == 255 || d == 0) return s
    if (sa == 0) return d
    return s + scale(d, 255 - sa)
}
fun lerpC(a: Int, b: Int, m: Int): Int = if (m <= 0) a else if (m >= 255) b else scale(a, 255 - m) + scale(b, m)
fun lum(c: Int) = ((c shr 16 and 255) * 77 + (c shr 8 and 255) * 151 + (c and 255) * 28) shr 8

fun hsv2rgb(h: Float, s: Float, v: Float): Int {
    val hh = ((h % 360f) + 360f) % 360f / 60f
    val i = hh.toInt(); val f = hh - i
    val p = v * (1 - s); val q = v * (1 - s * f); val t = v * (1 - s * (1 - f))
    val (r, g, b) = when (i) { 0 -> Triple(v, t, p); 1 -> Triple(q, v, p); 2 -> Triple(p, v, t); 3 -> Triple(p, q, v); 4 -> Triple(t, p, v); else -> Triple(v, p, q) }
    return argb(255, c8(r * 255), c8(g * 255), c8(b * 255))
}
fun rgb2hsv(c: Int): FloatArray {
    val r = (c shr 16 and 255) / 255f; val g = (c shr 8 and 255) / 255f; val b = (c and 255) / 255f
    val mx = maxOf(r, g, b); val mn = minOf(r, g, b); val d = mx - mn
    val h = if (d == 0f) 0f else if (mx == r) 60 * (((g - b) / d + 6) % 6) else if (mx == g) 60 * ((b - r) / d + 2) else 60 * ((r - g) / d + 4)
    return floatArrayOf(h, if (mx == 0f) 0f else d / mx, mx)
}
