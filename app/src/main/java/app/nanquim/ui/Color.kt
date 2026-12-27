package app.nanquim.ui

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import app.nanquim.engine.*
import kotlin.math.*

/** Seletor de cor em quatro formatos: roda com quadrado, roda com triângulo, retângulo com barra, círculo com barra. */
class Wheel(x: Context, private val get: () -> Int, private val max: Int = 230, private val shape: Int = 0, private val set: (Int) -> Unit) : View(x) {
    private var hsv = rgb2hsv(get()); private val p = Paint(1); private var part = 0; private var bmp: Bitmap? = null; private var key = -1f
    private val sweep = SweepGradient(0f, 0f, IntArray(13) { hsv2rgb(it * 30f, 1f, 1f) }, null)
    init { contentDescription = "Seletor de cor: ${names[shape]}"; isClickable = true }
    fun sync() { val c = get(); if (c and 0xffffff != hsv2rgb(hsv[0], hsv[1], hsv[2]) and 0xffffff) { val n = rgb2hsv(c); if (n[1] == 0f || n[2] == 0f) n[0] = hsv[0]; hsv = n }; invalidate() }
    override fun onMeasure(a: Int, b: Int) { val w = minOf(MeasureSpec.getSize(a), dp(max)); setMeasuredDimension(MeasureSpec.getSize(a), w) }
    private val S get() = height.toFloat(); private val ring get() = S * .085f; private val R get() = S / 2 - dp(6) - ring / 2; private val q get() = (R - ring * .9f) * .7071f; private val T get() = R - ring * .85f
    // triângulo: vértice 0 = cor pura (segue o matiz), 1 = branco, 2 = preto
    private fun tri(): FloatArray { val h = hsv[0] * PI.toFloat() / 180; return FloatArray(6) { val a = h + it / 2 * 2 * PI.toFloat() / 3; if (it % 2 == 0) cos(a) * T else sin(a) * T } }
    private val bar get() = dp(26).toFloat(); private val pad get() = dp(8).toFloat()
    private val box get() = RectF(-width / 2f + pad, -S / 2 + pad, width / 2f - pad, S / 2 - pad * 2 - bar); private val barR get() = RectF(-width / 2f + pad, S / 2 - pad - bar, width / 2f - pad, S / 2 - pad)
    private val dr get() = (S - bar - pad * 3) / 2; private val dy get() = -S / 2 + pad + dr
    private fun mix(l: FloatArray): Int { val c = hsv2rgb(hsv[0], 1f, 1f); fun k(s: Int) = c8((c shr s and 255) * l[0] + 255 * l[1])
 return argb(255, k(16), k(8), k(0)) }
    private fun bary(x: Float, y: Float, t: FloatArray): FloatArray { val d = (t[3] - t[5]) * (t[0] - t[4]) + (t[4] - t[2]) * (t[1] - t[5]); val a = ((t[3] - t[5]) * (x - t[4]) + (t[4] - t[2]) * (y - t[5])) / d; val b = ((t[5] - t[1]) * (x - t[4]) + (t[0] - t[4]) * (y - t[5])) / d; return floatArrayOf(a, b, 1 - a - b) }
    private fun img(n: Int, k: Float, f: (Int, Int) -> Int): Bitmap { if (key != k || bmp == null) { key = k; bmp = Bitmap.createBitmap(IntArray(n * n) { f(it % n, it / n) }, n, n, Bitmap.Config.ARGB_8888) }; return bmp!! }
    override fun onDraw(c: Canvas) {
        c.save(); c.translate(width / 2f, S / 2); p.isFilterBitmap = true; p.style = Paint.Style.FILL; p.shader = null; val cur = hsv2rgb(hsv[0], hsv[1], hsv[2])
        if (shape < 2) { p.color = -1; p.shader = sweep; p.style = Paint.Style.STROKE; p.strokeWidth = ring; c.drawCircle(0f, 0f, R, p); p.shader = null; p.style = Paint.Style.FILL }
        when (shape) {
            0 -> { c.drawBitmap(img(48, hsv[0]) { x, y -> hsv2rgb(hsv[0], x / 47f, 1 - y / 47f) }, null, RectF(-q, -q, q, q), p); mark(c, -q + hsv[1] * 2 * q, q - hsv[2] * 2 * q, dp(8).toFloat(), cur) }
            1 -> { val t = tri(); val pa = Path(); pa.moveTo(t[0], t[1]); pa.lineTo(t[2], t[3]); pa.lineTo(t[4], t[5]); pa.close(); c.save(); c.clipPath(pa); c.drawBitmap(img(96, hsv[0] + 1000) { x, y -> val l = bary((x + .5f) / 48 * T - T, (y + .5f) / 48 * T - T, t); val z = l.map { it.coerceIn(0f, 1f) }.toFloatArray(); mix(z) }, null, RectF(-T, -T, T, T), p); c.restore()
                val w0 = hsv[1] * hsv[2]; val w1 = (1 - hsv[1]) * hsv[2]; val w2 = 1 - hsv[2]; mark(c, t[0] * w0 + t[2] * w1 + t[4] * w2, t[1] * w0 + t[3] * w1 + t[5] * w2, dp(8).toFloat(), cur) }
            2 -> { val b = box; c.drawBitmap(img(48, hsv[0]) { x, y -> hsv2rgb(hsv[0], x / 47f, 1 - y / 47f) }, null, b, p); val h = barR; p.color = -1; p.shader = LinearGradient(h.left, 0f, h.right, 0f, IntArray(13) { hsv2rgb(it * 30f, 1f, 1f) }, null, Shader.TileMode.CLAMP); c.drawRect(h, p); p.shader = null; mark(c, b.left + hsv[1] * b.width(), b.bottom - hsv[2] * b.height(), dp(8).toFloat(), cur); mark(c, h.left + hsv[0] / 360 * h.width(), h.centerY(), bar * .42f, hsv2rgb(hsv[0], 1f, 1f)) }
            else -> { c.save(); c.translate(0f, dy); p.color = -1; p.shader = sweep; c.drawCircle(0f, 0f, dr, p); p.shader = RadialGradient(0f, 0f, dr, -1, 0xffffff, Shader.TileMode.CLAMP); c.drawCircle(0f, 0f, dr, p); p.shader = null; p.color = (((1 - hsv[2]) * 255).toInt() shl 24); c.drawCircle(0f, 0f, dr, p); val a = hsv[0] * PI.toFloat() / 180; mark(c, cos(a) * hsv[1] * dr, sin(a) * hsv[1] * dr, dp(8).toFloat(), cur); c.restore(); val h = barR; p.color = -1; p.shader = LinearGradient(h.left, 0f, h.right, 0f, -0x1000000, hsv2rgb(hsv[0], hsv[1], 1f), Shader.TileMode.CLAMP); p.style = Paint.Style.FILL; c.drawRect(h, p); p.shader = null; mark(c, h.left + hsv[2] * h.width(), h.centerY(), bar * .42f, cur) }
        }
        if (shape < 2) { val a = hsv[0] * PI.toFloat() / 180; mark(c, cos(a) * R, sin(a) * R, ring * .55f, hsv2rgb(hsv[0], 1f, 1f)) }
        c.restore()
    }
    private fun mark(c: Canvas, x: Float, y: Float, r: Float, col: Int) { p.style = Paint.Style.FILL; p.color = col; c.drawCircle(x, y, r, p); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1) * 2.4f; p.color = -1; c.drawCircle(x, y, r, p); p.strokeWidth = dp(1).toFloat(); p.color = 0x99000000.toInt(); c.drawCircle(x, y, r + dp(1) * 1.4f, p); p.style = Paint.Style.FILL }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x - width / 2f; val y = e.y - S / 2; val d = hypot(x, y)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { part = when { shape < 2 && d > R - ring && d < R + ring * 1.4f -> 1; shape == 0 && abs(x) < q + dp(8) && abs(y) < q + dp(8) -> 2; shape == 1 && d < T + dp(4) -> 2; shape >= 2 && y > barR.top - pad / 2 -> 3; shape == 2 -> 2; shape == 3 && hypot(x, y - dy) < dr + dp(8) -> 2; else -> 0 }; if (part == 0) return false; parent.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_MOVE -> {}
            else -> { part = 0; return true }
        }
        fun ang(a: Float, b: Float) = ((atan2(b, a) * 180 / PI).toFloat() + 360) % 360
        if (part == 1) hsv[0] = ang(x, y)
        else if (part == 3) { val v = ((x - barR.left) / barR.width()).coerceIn(0f, 1f); if (shape == 2) hsv[0] = v * 359.99f else hsv[2] = v }
        else when (shape) { 0 -> { hsv[1] = ((x + q) / (2 * q)).coerceIn(0f, 1f); hsv[2] = ((q - y) / (2 * q)).coerceIn(0f, 1f) }; 2 -> { hsv[1] = ((x - box.left) / box.width()).coerceIn(0f, 1f); hsv[2] = ((box.bottom - y) / box.height()).coerceIn(0f, 1f) }
            3 -> { hsv[0] = ang(x, y - dy); hsv[1] = (hypot(x, y - dy) / dr).coerceIn(0f, 1f) }
            else -> { val l = bary(x, y, tri()); for (i in 0..2) l[i] = l[i].coerceAtLeast(0f); val sm = l[0] + l[1] + l[2]; val v = (l[0] + l[1]) / sm; hsv[2] = v; if (v > .001f) hsv[1] = l[0] / (l[0] + l[1]) } }
        set(hsv2rgb(hsv[0], hsv[1], hsv[2])); invalidate(); return true
    }
    companion object { val names = listOf("Roda com quadrado", "Roda com triângulo", "Retângulo", "Círculo") }
}

/** Coleções prontas de cores; "Minhas cores" guarda tudo que a pessoa acrescenta. */
object Pals {
    private fun hx(s: String) = s.split(' ').map { it.toInt(16) or -0x1000000 }
    private val full by lazy { val o = ArrayList<Int>(); for (i in 0 until 12) o.add(hsv2rgb(0f, 0f, 1 - i / 11f)); for (v in listOf(.2f to 1f, .4f to 1f, .65f to 1f, 1f to 1f, 1f to .82f, 1f to .64f, .9f to .46f, .85f to .3f, .35f to .8f, .35f to .55f)) for (h in 0 until 12) o.add(hsv2rgb(h * 30f, v.first, v.second)); for (v in listOf(.45f to 1f, 1f to .95f, .8f to .6f)) for (h in 0 until 12) o.add(hsv2rgb(h * 30f + 15, v.first, v.second)); o }
    val all: List<Pair<String, List<Int>>> by lazy { listOf("Espectro completo" to full,
        "Pele" to hx("fff1e6 ffe3d1 ffd6bd f8c9ab f2b894 e8a47c d98f66 c67b52 ad6641 905233 744028 5a301e 412216 2c160e ffdcd6 f7c0b5 ea9f92 d67d72 b86058 944641"), "Cabelo" to hx("fbf0cf f3dca0 e5c070 cf9f4a a87a34 7d5727 583b1c 3b2716 22170f 120d0b f2a35e d9712f b34a1e 842e17 591c12 d9dde2 a9b0b8 757c86 4a4f58 262a31"),
        "Pastel" to hx("ffd1dc ffdfd3 fff1c9 f3ffd6 d6f6dd d3f5ee d3ecff dcdcff ecd6ff ffd9f3 f7b7c5 f9cdb0 f6e3a1 d2eaa9 a9e0b9 a5dfd6 a6cdf2 b7b9f0 d0b1ec eeb3dc"), "Verdes e folhas" to hx("f0f5d6 dce8ad c2d67e a3c152 84a83a 688b2c 4e6e24 38531e 263b18 172611 d8f0de a8dcb6 74c48d 45a867 2b8a4e 1f6c3e 185231 113b25 0b281a e6e2b8"),
        "Céu e água" to hx("f4fbff d9f0fc b2e0f7 82c9ef 50abe0 2f8bca 226da8 1b5285 153a61 0f2541 ffe9c9 ffcf9e ffad7e f98a76 e06b7f b3548a 7b468d 4c3a80 2d2b63 191a40"), "Neon" to hx("ff1744 ff3d00 ff9100 ffea00 c6ff00 76ff03 00e676 1de9b6 00e5ff 00b0ff 2979ff 3d5afe 651fff d500f9 f50057 ff4081 ffffff 101014"), "Terrosos" to hx("f6ead7 e8d2ae d2b07c b58c55 936b3b 724f2b 53381f 382514 c9a08b a8715a 86503d 643627 d8cdb7 b0a488 87805f 5f5c41 3f3f2c 25261b")) }
}

/** Gradiente editável: pontos (posição, cor com alfa). */
class Grad(var name: String, val stops: ArrayList<Pair<Float, Int>>) {
    fun sorted() = stops.sortedBy { it.first }
    fun encode() = name.replace(Regex("[|;\n]"), " ") + "|" + sorted().joinToString(";") { "${it.first},${it.second}" }
    companion object { fun decode(s: String): Grad? { val i = s.indexOf('|'); if (i < 0) return null; val l = s.substring(i + 1).split(';').mapNotNull { q -> val z = q.split(','); if (z.size == 2) (z[0].toFloatOrNull() ?: return@mapNotNull null) to (z[1].toIntOrNull() ?: return@mapNotNull null) else null }; return if (l.size < 2) null else Grad(s.substring(0, i), ArrayList(l)) }
        fun defaults() = listOf("Arco-íris|" + (0..6).joinToString(";") { "${it / 6f},${hsv2rgb(it * 60f, .8f, 1f)}" }, "Pôr do sol|0,${0xff2b1b4d.toInt()};0.45,${0xffc8436b.toInt()};0.75,${0xfff79a4b.toInt()};1,${0xffffe08a.toInt()}", "Céu|0,${0xff1c5fb0.toInt()};0.6,${0xff7fc0ec.toInt()};1,${0xffeef8ff.toInt()}", "Matchá|0,${0xff263b18.toInt()};0.5,${0xff84a83a.toInt()};1,${0xfff0f5d6.toInt()}", "Pele|0,${0xff905233.toInt()};0.5,${0xfff2b894.toInt()};1,${0xfffff1e6.toInt()}", "Metal|0,${0xff4a4f52.toInt()};0.3,${0xfff2f5f6.toInt()};0.5,${0xff8a9296.toInt()};0.7,-1;1,${0xff565c60.toInt()}", "Névoa|0,-1;1,${0x00ffffff}").mapNotNull { decode(it) } }
}
/** Barra do gradiente: toque cria um ponto, arraste move, arraste para longe remove. */
class GradBar(x: Context, val g: Grad, private val edit: Boolean, private val ch: (Int) -> Unit) : View(x) {
    var sel = 0; private val p = Paint(1); private var moved = false; private var down = 0f
    init { contentDescription = "Gradiente ${g.name}"; if (!edit) isClickable = false }
    override fun onMeasure(a: Int, b: Int) { setMeasuredDimension(MeasureSpec.getSize(a), dp(if (edit) 74 else 26)) }
    private fun X(v: Float) = dp(20) + v * (width - dp(40)); private val bh get() = if (edit) dp(40).toFloat() else height.toFloat()
    override fun onDraw(c: Canvas) {
        val l = if (edit) X(0f) else 0f; val r = if (edit) X(1f) else width.toFloat(); val q = dp(6); p.shader = null; p.style = Paint.Style.FILL
        c.save(); c.clipRect(l, 0f, r, bh); var i = 0; while (i * q < r) { for (j in 0..(bh / q).toInt()) { p.color = if ((i + j) % 2 == 0) -1 else 0xffc9ceb8.toInt(); c.drawRect(i * q.toFloat(), j * q.toFloat(), (i + 1) * q.toFloat(), (j + 1) * q.toFloat(), p) }; i++ }
        val s = g.sorted(); p.color = -1; p.shader = LinearGradient(l, 0f, r, 0f, s.map { it.second }.toIntArray(), s.map { it.first }.toFloatArray(), Shader.TileMode.CLAMP); c.drawRect(l, 0f, r, bh, p); p.shader = null; c.restore()
        if (edit) g.stops.forEachIndexed { k, t -> val x0 = X(t.first); val y = bh + dp(17); p.style = Paint.Style.FILL; p.color = t.second or -0x1000000; c.drawCircle(x0, y, dp(11).toFloat(), p); p.style = Paint.Style.STROKE; p.strokeWidth = dp(if (k == sel) 3 else 1).toFloat(); p.color = if (k == sel) Th.p.accent else Th.p.muted; c.drawCircle(x0, y, dp(12).toFloat(), p); c.drawLine(x0, bh - dp(4), x0, bh + dp(5), p) }
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!edit) return super.onTouchEvent(e); val v = ((e.x - dp(20)) / (width - dp(40))).coerceIn(0f, 1f)
        when (e.actionMasked) { MotionEvent.ACTION_DOWN -> { parent.requestDisallowInterceptTouchEvent(true); down = e.x; moved = false; val k = g.stops.indices.minByOrNull { abs(X(g.stops[it].first) - e.x) }!!; if (abs(X(g.stops[k].first) - e.x) < dp(18)) sel = k else { val s = g.sorted(); val a = s.lastOrNull { it.first <= v } ?: s.first(); val b = s.firstOrNull { it.first >= v } ?: s.last(); val f = if (b.first > a.first) (v - a.first) / (b.first - a.first) else 0f; g.stops.add(v to unpremul(lerpC(premul(a.second), premul(b.second), (f * 255).toInt()))); sel = g.stops.size - 1 }; ch(sel) }
            MotionEvent.ACTION_MOVE -> { if (abs(e.x - down) > dp(4)) moved = true; if (moved) g.stops[sel] = v to g.stops[sel].second; if (e.y > height + dp(40) && g.stops.size > 2) { g.stops.removeAt(sel); sel = 0; ch(0); invalidate(); return false }; ch(sel) } }
        invalidate(); return true
    }
}

/** Grade de amostras de cor. */
class Swatches(x: Context, private val cols: Int, private val size: Int, private val list: () -> List<Int>, private val long: ((Int) -> Unit)? = null, private val f: (Int) -> Unit) : View(x) {
    private val p = Paint(1); private var held = -1; private val lp = Runnable { if (held >= 0) { long?.invoke(held); held = -1 } }
    init { contentDescription = "Amostras de cor" }
    private fun n() = list().size
    override fun onMeasure(a: Int, b: Int) { val w = MeasureSpec.getSize(a); setMeasuredDimension(w, ((n() + cols - 1) / cols) * minOf(w / cols, dp(size))) }
    override fun onDraw(c: Canvas) { val s = width / cols.toFloat(); val h = minOf(s, dp(size).toFloat()); list().forEachIndexed { i, v -> p.color = v or -0x1000000; val x = i % cols * s; val y = i / cols * h; c.drawRect(x + 1, y + 1, x + s - 1, y + h - 1, p) } }
    private fun at(e: MotionEvent): Int { val s = width / cols.toFloat(); val h = minOf(s, dp(size).toFloat()); val i = (e.y / h).toInt() * cols + (e.x / s).toInt(); return if (i in 0 until n()) i else -1 }
    override fun onTouchEvent(e: MotionEvent): Boolean { when (e.actionMasked) { MotionEvent.ACTION_DOWN -> { held = at(e); if (long != null) postDelayed(lp, 450) }; MotionEvent.ACTION_UP -> { removeCallbacks(lp); if (held >= 0 && at(e) == held) f(list()[held]); held = -1 }; MotionEvent.ACTION_CANCEL -> { removeCallbacks(lp); held = -1 } }; return true }
}

/** Amostra real do traço do pincel. */
object Preview {
    private val cache = object : LinkedHashMap<String, Bitmap>(64, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Bitmap>?) = size > 260 }
    private val ex = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "nq-prev").apply { isDaemon = true; priority = 3 } }
    /** Mostra a amostra; se ainda não existe, desenha fora do thread da tela. */
    fun into(v: android.widget.ImageView, b: Brush, w: Int, h: Int, ink: Int) { val k = key(b, w, h, ink); synchronized(cache) { cache[k] }?.let { v.setImageBitmap(it); return }; if (b.kr == null) { v.setImageBitmap(stroke(b, w, h, ink)); return }; val c = b.copy(); ex.execute { val m = stroke(c, w, h, ink); v.post { v.setImageBitmap(m) } } }
    private fun key(b: Brush, w: Int, h: Int, ink: Int) = "$w,$h,$ink," + b.encode()
    fun stroke(b0: Brush, w: Int, h: Int, ink: Int): Bitmap {
        val k = key(b0, w, h, ink); synchronized(cache) { cache[k]?.let { return it } }
        val t = Tiles(w, h); val b = b0.copy(); val m = h * .42f; b[P.SIZE] = if (b[P.COUNT] > 1 || b[P.SCATTER] > 0) minOf(b[P.SIZE], m * .7f) else (b[P.SIZE]).coerceIn(h * .06f, m); if (b[P.SCATTER] > 0) b[P.SCATTER] = minOf(b[P.SCATTER], h * 60f / b[P.SIZE]); b[P.TIN] = minOf(b[P.TIN], w * .3f); b[P.TOUT] = minOf(b[P.TOUT], w * .3f); b[P.STAB] = 0f; b[P.SAMPLES] = 1f; b[P.DELAY] = 0f; b.mode = Mode.NORMAL
        val er = b.erase; b.erase = false
        if (b.eng.direct && b.eng != Eng.MIX || b.eng == Eng.MIX && b[P.PAINT] < 5 || b.eng == Eng.CLONE || b.reads) Raster.fill(Writer(t), Raster.poly(List(7) { Raster.rect(w * (.08f + it * .13f), h * .12f, w * (.14f + it * .13f), h * .88f) }, w, h), null, false) { x, _ -> if (x * 7 / w % 2 == 0) Th.p.accent else ink }
        val s = Stroker(Writer(t), b, ink, 7, StrokeOpts(cloneDx = w / 8, cloneSrc = t.copy())); for (i in 0..60) { val q = i / 60f; s.add(w * (.07f + .86f * q), h * (.5f - .2f * sin(q * 6.6f)), (sin(q * PI.toFloat()) * 1.05f).coerceIn(.05f, 1f)) }; s.finish()
        val f = t.toFlat(); if (er) for (i in f.indices) f[i] = scale(ink, 90).let { bgc -> scale(bgc, 255 - (f[i] ushr 24)) }
        val o = Bitmap.createBitmap(IntArray(f.size) { unpremul(f[it]) }, w, h, Bitmap.Config.ARGB_8888); synchronized(cache) { cache[k] = o }; return o
    }
    fun tip(i: Int, s: Int, ink: Int): Bitmap { val t = Tiles(s, s); val b = Brush("t"); b.tip = i; b[P.SIZE] = s * (if (i == 1) .62f else .88f); Stroker(Writer(t), b, ink, 1, StrokeOpts()).apply { add(s / 2f, s / 2f, 1f); finish() }; val f = t.toFlat(); return Bitmap.createBitmap(IntArray(f.size) { unpremul(f[it]) }, s, s, Bitmap.Config.ARGB_8888) }
    fun tex(i: Int, s: Int, ink: Int): Bitmap { val t = Tips.texture(i); return Bitmap.createBitmap(IntArray(s * s) { if (t == null) 0 else ((t[(it / s % 256) * 256 + it % s % 256].toInt() and 255) shl 24) or (ink and 0xffffff) }, s, s, Bitmap.Config.ARGB_8888) }
}
