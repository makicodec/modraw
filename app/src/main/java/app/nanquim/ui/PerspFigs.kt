package app.nanquim.ui

import android.content.Context
import android.graphics.*
import android.view.*
import app.nanquim.engine.*
import kotlin.math.*

/** Lápis das figuras: desenha caixas, chão, gente e círculos vistos pela câmera da guia. Medidas em metros. */
class Ink(val c: Canvas, val g: Guide, val d: Float) {
    val s = g.space(); val p = Paint(1).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }; private val path = Path(); val ink = Th.p.text
    fun stroke(col: Int, w: Float = 1.4f, dash: Boolean = false) { p.style = Paint.Style.STROKE; p.color = col; p.strokeWidth = w * d; p.pathEffect = if (dash) DashPathEffect(floatArrayOf(6 * d, 5 * d), 0f) else null }
    fun fill(col: Int) { p.style = Paint.Style.FILL; p.color = col; p.pathEffect = null }
    fun ln(l: FloatArray?) { if (l != null) c.drawLine(l[0], l[1], l[2], l[3], p) }
    fun ln(x0: Float, y0: Float, x1: Float, y1: Float) = c.drawLine(x0, y0, x1, y1, p)
    fun seg(x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double) = ln(s.seg(doubleArrayOf(x0, y0, z0), doubleArrayOf(x1, y1, z1)))
    fun dot(x: Float, y: Float, r: Float, col: Int) { fill(col); c.drawCircle(x, y, r * d, p) }
    /** Face cheia com contorno. Pontos fora da vista descartam a face. */
    fun face(col: Int, line: Int, vararg q: FloatArray?) { if (q.any { it == null }) return; path.reset(); for ((i, v) in q.withIndex()) if (i == 0) path.moveTo(v!![0], v[1]) else path.lineTo(v!![0], v[1]); path.close(); fill(col); c.drawPath(path, p); stroke(line); c.drawPath(path, p) }
    private fun mix(a: Int, b: Int, k: Float): Int { fun m(s: Int) = ((a shr s and 255) * (1 - k) + (b shr s and 255) * k).roundToInt()
        return Color.rgb(m(16), m(8), m(0)) }
    /** Caixa com canto em (x, y, z). Só as faces viradas para quem olha; as outras três arestas podem aparecer tracejadas. */
    fun box(x: Double, y: Double, z: Double, w: Double, h: Double, l: Double, col: Int = 0xffb9cf8a.toInt(), line: Int = ink, hidden: Boolean = false) { val q = Array(8) { s.at(x + (it and 1) * w, y + (it shr 1 and 1) * h, z + (it shr 2) * l) }; val e = eye()
        if (hidden) { stroke(VpInk.a(line, .45f), 1f, true); val hx = if (e[0] < x + w / 2) 1 else 0; val hy = if (e[1] < y + h / 2) 2 else 0; val hz = if (e[2] < z + l / 2) 4 else 0; for (b in intArrayOf(1, 2, 4)) { val o = q[hx or hy or hz]; val t = q[(hx or hy or hz) xor b]; if (o != null && t != null) ln(o[0], o[1], t[0], t[1]) } }
        val light = mix(col, -1, .5f); val dark = mix(col, 0xff24381c.toInt(), .28f)
        if (e[1] > y + h) face(light, line, q[2], q[3], q[7], q[6]); if (e[1] < y) face(mix(col, 0xff24381c.toInt(), .45f), line, q[0], q[1], q[5], q[4])
        if (e[0] < x) face(dark, line, q[0], q[4], q[6], q[2]); if (e[0] > x + w) face(dark, line, q[1], q[5], q[7], q[3])
        if (e[2] < z) face(col, line, q[0], q[1], q[3], q[2]); if (e[2] > z + l) face(col, line, q[4], q[5], q[7], q[6]) }
    private fun eye() = doubleArrayOf(0.0, s.eye, 0.0)
    /** Retângulo numa parede: along = eixo do chão (0 = x, 2 = z). */
    fun wall(along: Int, x: Double, z: Double, a: Double, b: Double, y0: Double, y1: Double, col: Int, line: Int = ink) { fun v(t: Double, y: Double) = if (along == 0) s.at(x + t, y, z) else s.at(x, y, z + t)
        face(col, line, v(a, y0), v(b, y0), v(b, y1), v(a, y1)) }
    fun ring(x: Double, y: Double, z: Double, r: Double, flat: Boolean): FloatArray? { val o = FloatArray(2 * 60); for (i in 0 until 60) { val t = i * 2 * PI / 60; val v = (if (flat) s.at(x + r * cos(t), y, z + r * sin(t)) else s.at(x, y + r * sin(t), z + r * cos(t))) ?: return null; o[i * 2] = v[0]; o[i * 2 + 1] = v[1] }; return o }
    fun loop(o: FloatArray?, col: Int, line: Int, w: Float = 2f) { if (o == null) return; path.reset(); path.moveTo(o[0], o[1]); for (i in 2 until o.size step 2) path.lineTo(o[i], o[i + 1]); path.close(); if (col != 0) { fill(col); c.drawPath(path, p) }; stroke(line, w); c.drawPath(path, p) }
    /** Chão quadriculado, de x0 a x1 e de z0 a z1. */
    fun floor(x0: Int, x1: Int, z0: Int, z1: Int, step: Double = 1.0, col: Int = VpInk.a(ink, .22f)) { stroke(col, 1f); for (i in x0..x1) seg(i * step, .0, z0 * step, i * step, .0, z1 * step * 15); for (i in z0..z1) seg(x0 * step, .0, i * step, x1 * step, .0, i * step) }
    /** Pessoa em pé, do pé (x, y) até a altura h na imagem. */
    fun man(x: Float, y: Float, h: Float, col: Int, up: FloatArray = floatArrayOf(0f, -1f)) { if (h < 2) return; c.save(); c.translate(x, y); c.rotate((atan2(up[0], -up[1]) * 180 / PI).toFloat()); val r = h * .068f; fill(col); c.drawCircle(0f, -h + r, r, p); path.reset()
        path.moveTo(-h * .115f, -h * .80f); path.quadTo(0f, -h * .88f, h * .115f, -h * .80f); path.lineTo(h * .13f, -h * .47f); path.lineTo(h * .095f, -h * .47f); path.lineTo(h * .08f, -h * .70f); path.lineTo(h * .075f, 0f); path.lineTo(h * .012f, 0f); path.lineTo(0f, -h * .44f); path.lineTo(-h * .012f, 0f); path.lineTo(-h * .075f, 0f); path.lineTo(-h * .08f, -h * .70f); path.lineTo(-h * .095f, -h * .47f); path.lineTo(-h * .13f, -h * .47f); path.close(); c.drawPath(path, p); c.restore() }
    fun person(x: Double, z: Double, h: Double = 1.7, col: Int = ink) { val a = s.at(x, .0, z) ?: return; val b = s.at(x, h, z) ?: return; val l = hypot(b[0] - a[0], b[1] - a[1]); if (l > 1) man(a[0], a[1], l, col, floatArrayOf((b[0] - a[0]) / l, (b[1] - a[1]) / l)) }
    /** Linha de construção de um ponto da cena até o ponto de fuga. */
    fun toVp(i: Int, x: Double, y: Double, z: Double) { val a = s.at(x, y, z) ?: return; val v = g.vp(i); stroke(VpInk.a(VpInk.c[i - 1], .75f), 1.2f, true); ln(a[0], a[1], v[0], v[1]) }
    fun horizon(w: Float, h: Float) { stroke(VpInk.hor, 2f); ln(g.line(0f, 0f, w, h)) }
    /** Etiqueta de texto com fundo. */
    fun tag(t: String, x: Float, y: Float, col: Int = ink, w: Float = 0f) { p.pathEffect = null; p.textSize = 12.5f * d; p.isFakeBoldText = true; val tw = p.measureText(t); val a = 6 * d; val x0 = (x - tw / 2 - a).coerceIn(2 * d, max(2 * d, c.width.let { if (w > 0) w else it.toFloat() } - tw - 2 * a - 2 * d)); fill(0xf2ffffff.toInt()); c.drawRoundRect(x0, y - 11 * d, x0 + tw + 2 * a, y + 11 * d, 6 * d, 6 * d, p); p.color = if (col == ink) 0xff24381c.toInt() else col; c.drawText(t, x0 + a, y - (p.ascent() + p.descent()) / 2, p); p.isFakeBoldText = false }
}

/** Uma figura que se mexe. A folha (page) é a parte que vira o desenho em "Praticar"; os pontos de fuga podem ficar fora dela. */
abstract class Fig { lateinit var g: Guide; var w = 0f; var h = 0f; var d = 1f; val page = RectF()
    abstract fun init(); abstract fun draw(k: Ink)
    /** Alças: número do ponto da guia (0 = horizonte) ou 10 em diante para as da figura. */
    open fun grips(): List<Int> = emptyList()
    open fun place(i: Int): FloatArray = when (i) { 0 -> floatArrayOf(w - 26 * d, g.onLine(w - 26 * d - g.hx)[1]); else -> g.vp(i) }
    open fun move(i: Int, x: Float, y: Float) { g.move(i, x.coerceIn(14 * d, w - 14 * d), y) }
    open val say = ""; open val pick: List<String> = emptyList(); var at = 0; open fun picked() {}
    open val knob = ""; open val range = 1f..1f; var turn = 0f
    protected fun sheet(l: Float, t: Float, r: Float, b: Float) = page.set(w * l, h * t, w * r, h * b)
    protected fun sky(lo: Float, hi: Float) { g.hy = g.hy.coerceIn(h * lo, h * hi) }
    /** Olhos a E metros quando o ponto da tela (y) está a z metros de distância: subir o horizonte é subir a câmera. */
    protected fun eyeFor(s: Space, y: Float, z: Double) { s.eye = max(.05, (y - g.hy) / s.f * z) }
    protected fun m(v: Double) = "%.1f".format(java.util.Locale("pt", "BR"), v) + " m" }

/** 1. O horizonte é a altura dos olhos. */
class FigHorizon : Fig() { private val e get() = max(.05, (h * .9f - g.hy) / (w * .9) * z0); private val z0 = 4.2
    override fun init() { sheet(0f, 0f, 1f, 1f); g = Guide(w.toInt(), h.toInt(), 1); g.hx = w / 2; g.a = 0f; g.hy = (h * .9f - 1.6 / z0 * w * .9).toFloat().coerceAtLeast(h * .3f) }
    override fun grips() = listOf(0)
    override fun move(i: Int, x: Float, y: Float) { g.hy = y; sky(.12f, .87f) }
    override fun draw(k: Ink) { eyeFor(k.s, h * .9f, z0); k.floor(-8, 8, 1, 40); for (z in listOf(26.0, 17.0, 10.0)) for (x in listOf(-3.6, 2.6)) { k.box(x, .0, z, 1.0, 1.0, 1.4) }; k.box(-3.4, 3.4, 11.0, 1.6, .7, 1.6, 0xffe3b48f.toInt()); k.box(1.8, 2.0, 9.0, 1.3, .6, 1.3, 0xffa9c7e6.toInt()); for ((x, z) in listOf(.6 to 20.0, -1.4 to 13.0, .9 to 8.0)) k.person(x, z); k.horizon(w, h); k.tag("horizonte = altura dos olhos", w * .26f, g.hy - 16 * d, VpInk.hor, w) }
    override val say get() = "Seus olhos estão a ${m(e)} do chão: " + when { e < .7 -> "você está deitado no chão."; e < 1.3 -> "você está sentado."; e < 1.9 -> "você está em pé."; e < 3.2 -> "você subiu numa escada."; else -> "você está no alto de um muro." } }

/** 2. Um ponto de fuga: uma rua de frente. */
class FigOne : Fig() { private val z0 = 5.0
    override fun init() { sheet(0f, 0f, 1f, 1f); g = Guide(w.toInt(), h.toInt(), 1); g.hx = w / 2; g.a = -w * .06f; g.hy = h * .5f }
    override fun grips() = listOf(1)
    override fun move(i: Int, x: Float, y: Float) { super.move(i, x.coerceIn(w * .12f, w * .88f), y); sky(.15f, .8f) }
    override fun draw(k: Ink) { val s = k.s; eyeFor(s, h * 1.02f, z0); val v = g.vp(1); val mid = (w / 2 - v[0]) / s.f * z0; val u = w / 2 / s.f * z0; val road = u * .42; val b = u * .9; k.fill(0xffe9ecdf.toInt()); k.c.drawRect(0f, g.hy, w, h, k.p); k.face(0xffcfd3c8.toInt(), k.ink, s.at(mid - road, .0, .6), s.at(mid + road, .0, .6), v)
        k.stroke(-1, 3f); for (i in 1..14) k.seg(mid, .0, i * 2.2, mid, .0, i * 2.2 + 1); val hs = doubleArrayOf(1.5, 2.3, 1.7, 2.7, 1.9); val cs = intArrayOf(0xffb9cf8a.toInt(), 0xffe3b48f.toInt(), 0xffa9c7e6.toInt())
        for (i in 7 downTo 0) { val z = z0 + i * 3.6; for (q in 0..1) { val x = if (q == 0) mid - b - u else mid + b; val ht = u * .75 * hs[(i * 2 + q * 3) % 5]; k.box(x, .0, z, u, ht, 3.0, cs[(i + q) % 3]); val wx = if (q == 0) x + u else x; if (i < 4) for (r in 0..1) for (t in 0..1) k.wall(2, wx, z, .5 + t * 1.2, 1.2 + t * 1.2, ht * (.25 + r * .36), ht * (.45 + r * .36), 0xfff6f7ef.toInt()) } }
        val ht0 = u * .75 * hs[0]; val ht1 = u * .75 * hs[3]; k.toVp(1, mid - b, ht0, z0); k.toVp(1, mid - b, .0, z0); k.toVp(1, mid + b, ht1, z0); k.toVp(1, mid + b, .0, z0); k.horizon(w, h) }
    override val say = "Tudo o que vai para o fundo aponta para o ponto 1. O que está de frente continua reto." }

/** Base das figuras com a folha no meio e os pontos de fuga do lado de fora. */
abstract class FigOut : Fig() {
    protected fun paper(k: Ink) { k.fill(0xffffffff.toInt()); k.c.drawRect(page, k.p); k.stroke(Th.p.line, 1.4f); k.c.drawRect(page, k.p) }
    protected fun vps(k: Ink) { k.horizon(w, h) }
    protected fun meters(s: Space, x: Double, z: Double) = s.cam(x, .0, z)[2] / s.f     // metros por pixel naquela distância
}
/** 3. Dois pontos: uma casa de canto. */
class FigTwo : FigOut() {
    override fun init() { sheet(.2f, .06f, .8f, .94f); g = Guide(w.toInt(), h.toInt(), 2); g.hx = w / 2; g.a = -w * .44f; g.b = w * .44f; g.hy = h * .42f }
    override fun grips() = listOf(0, 1, 2)
    override fun place(i: Int) = if (i == 0) floatArrayOf(w / 2, g.hy) else super.place(i)
    override fun move(i: Int, x: Float, y: Float) { val lim = when (i) { 1 -> x.coerceIn(14 * d, w * .4f); 2 -> x.coerceIn(w * .6f, w - 14 * d); else -> x }; g.move(i, lim, y); sky(.12f, .74f) }
    override fun draw(k: Ink) { paper(k); val s = k.s; val o = s.ground(w * .5f, h * .84f) ?: return; val top = s.rise(o[0], o[1], h * .3f); val u = o[2]; val dx = u * .8 * (g.b / (w * .44)).coerceIn(.35, 1.0); val dz = u * .8 * (-g.a / (w * .44)).coerceIn(.35, 1.0); k.box(o[0], .0, o[1], dx, top, dz, hidden = true)
        k.wall(0, o[0], o[1], dx * .38, dx * .6, .0, top * .55, 0xff9b6a45.toInt()); k.wall(0, o[0], o[1], dx * .74, dx * .9, top * .4, top * .65, 0xfff6f7ef.toInt()); for (i in 0..1) k.wall(2, o[0], o[1], dz * (.18 + i * .4), dz * (.4 + i * .4), top * .4, top * .7, 0xfff6f7ef.toInt())
        for (y in listOf(.0, top)) { k.toVp(1, o[0], y, o[1]); k.toVp(2, o[0], y, o[1]) }; vps(k); k.tag("folha", page.left + 26 * d, page.bottom - 15 * d) }
    override val say = "As arestas da esquerda vão para o ponto 1 e as da direita para o ponto 2. As verticais ficam em pé." }

/** 4. Três pontos: uma torre vista de baixo ou de cima. */
class FigThree : FigOut() {
    override val pick = listOf("De baixo", "De cima"); override fun picked() = init()
    override fun init() { sheet(.24f, if (at == 0) .22f else .2f, .76f, .97f); g = Guide(w.toInt(), h.toInt(), 3); g.hx = w / 2; g.zx = w / 2; if (at == 0) { g.hy = h * .86f; g.zy = h * .05f } else { page.set(w * .24f, h * .03f, w * .76f, h * .78f); g.hy = h * .12f; g.zy = h * .95f }; val q = max(w * .45f, abs(g.zy - g.hy) * .7f).coerceAtMost(w * .47f); g.a = -q; g.b = q; if (!g.space().ok) { val z = q * .9f; if (at == 0) g.zy = g.hy - min(h * .81f, z) else g.zy = g.hy + min(h * .83f, z) } }
    override fun grips() = listOf(1, 2, 3)
    override fun move(i: Int, x: Float, y: Float) { val o = g.encode(); if (i == 3) g.move(3, x.coerceIn(w * .3f, w * .7f), if (at == 0) y.coerceIn(14 * d, h * .3f) else y.coerceIn(h * .7f, h - 14 * d)) else { g.move(i, if (i == 1) x.coerceIn(14 * d, w * .3f) else x.coerceIn(w * .7f, w - 14 * d), y); if (at == 0) sky(.74f, .9f) else sky(.05f, .24f) }; if (!g.space().ok) g = Guide.decode(o)!! }
    override fun draw(k: Ink) { paper(k); val s = k.s; val low = at == 0
        if (low) { val o = s.ground(w * .5f, h * .94f) ?: return; val top = s.rise(o[0], o[1], h * .34f); val a = o[2] * .5; k.box(o[0], .0, o[1], a, top, a); grid(k, o[0], o[1], a, .0, top); ends(k, o[0], o[1], .0, top) }
        else { val o = s.ground(w * .5f, h * .66f) ?: return; val top = s.rise(o[0], o[1], h * .33f); val a = o[2] * .24; k.c.save(); k.c.clipRect(page); k.floor2(o[0], o[1], a); k.c.restore(); k.box(o[0], .0, o[1], a, top, a); grid(k, o[0], o[1], a, .0, top); ends(k, o[0], o[1], .0, top) }; vps(k) }
    private fun Ink.floor2(x: Double, z: Double, a: Double) { stroke(VpInk.a(ink, .2f), 1f); for (i in -2..9) { seg(x + i * a, .0, z - 2 * a, x + i * a, .0, z + 9 * a); seg(x - 2 * a, .0, z + i * a, x + 9 * a, .0, z + i * a) } }
    private fun grid(k: Ink, x: Double, z: Double, a: Double, y0: Double, y1: Double) { for (r in 0..5) for (t in 0..2) { val y = y0 + (y1 - y0) * (r + .3) / 6; val e = y + (y1 - y0) * .09; k.wall(0, x, z, a * (.12 + t * .29), a * (.3 + t * .29), y, e, 0xfff6f7ef.toInt()); k.wall(2, x, z, a * (.12 + t * .29), a * (.3 + t * .29), y, e, 0xffe6ebda.toInt()) } }
    private fun ends(k: Ink, x: Double, z: Double, y0: Double, y1: Double) { k.toVp(1, x, y1, z); k.toVp(2, x, y1, z); k.toVp(1, x, y0, z); k.toVp(2, x, y0, z); k.toVp(3, x, if (at == 0) y1 else y0, z) }
    override val say get() = if (at == 0) "Você olha para cima: as verticais se juntam no ponto 3, lá no alto." else "Você olha para baixo: as verticais se juntam no ponto 3, lá embaixo." }

/** 5. Distância entre os pontos e cone de visão. */
class FigCone : FigOut() { private val fov get() = 2 * atan(page.width() / 2 / g.space().f) * 180 / PI
    override fun init() { sheet(.27f, .06f, .73f, .94f); g = Guide(w.toInt(), h.toInt(), 2); g.hx = w / 2; g.hy = h * .4f; g.a = -w * .46f; g.b = w * .46f }
    override fun grips() = listOf(1, 2)
    override fun move(i: Int, x: Float, y: Float) { val q = abs(x - w / 2).coerceIn(w * .16f, w / 2 - 14 * d); g.a = -q; g.b = q }
    override fun draw(k: Ink) { paper(k); val s = k.s; val r = s.cone(60.0).toFloat(); val c = k.c; c.save(); c.clipRect(page)
        // parede de cubos iguais, todos à mesma distância dos olhos
        val z = 6.0; val a = page.width() * .1 / s.f * z; val o = s.y; val n = (page.height() / (page.width() * .2f)).toInt() + 1; val row = page.width() * .2f; fun dot(q: DoubleArray, v: DoubleArray) = q[0] * v[0] + q[1] * v[1] + q[2] * v[2]
        for (j in (-n..n).sortedByDescending { abs(it - .3) }) for (i in (-2..2).sortedByDescending { abs(it) }) { val u = i * row; val v = (j + .5f) * row; val q = doubleArrayOf(u / s.f * z, v / s.f * z, z); k.box(dot(q, s.x) - a / 2, s.eye + dot(q, o) - a / 2, dot(q, s.z) - a / 2, a, a, a, if (hypot(u, v) > r) 0xffe9a28f.toInt() else 0xffb9cf8a.toInt()) }
        k.stroke(0xff2f6fb0.toInt(), 2.4f); c.drawCircle(w / 2, g.hy, r, k.p); c.restore(); vps(k); if (r < page.height()) k.tag("60°", w / 2, g.hy - r + (if (g.hy - r < page.top + 14 * d) 16 * d + (page.top - g.hy + r).coerceAtLeast(0f) else 0f), 0xff2f6fb0.toInt()) }
    override val say get() = "A folha mostra ${fov.roundToInt()}° de visão. " + if (fov > 75) "É muito: os cubos vermelhos, fora do círculo, parecem esticados." else if (fov > 62) "Está no limite: só as beiradas esticam." else "Confortável: quase todos os cubos parecem cubos." }

/** 6. Diagonais: dividir e repetir. */
class FigDiag : Fig() { private var far = .62f
    override val pick = listOf("Dividir", "Repetir"); override fun picked() { turn = if (at == 0) 1f else 4f }
    override val knob get() = if (at == 0) "Divisões" else "Painéis"; override val range get() = if (at == 0) 1f..3f else 2f..9f
    override fun init() { sheet(0f, 0f, 1f, 1f); g = Guide(w.toInt(), h.toInt(), 1); g.hx = w / 2; g.a = w * .38f; g.hy = h * .4f; if (turn == 0f) turn = 1f }
    override fun grips() = listOf(1, 10)
    private val nx get() = w * .09f; private val v get() = g.vp(1)
    /** Beirada do painel na posição real t (1 = primeiro painel). */
    private fun edge(t: Float): Float { val fx = nx + (v[0] - nx) * if (at == 0) far else far * .62f; val a = 1 / (nx - v[0]); val b = 1 / (fx - v[0]); return v[0] + 1 / (a + (b - a) * t) }
    private fun y(x: Float, top: Boolean): Float { val y0 = h * if (top) .1f else .9f; return y0 + (v[1] - y0) * (x - nx) / (v[0] - nx) }
    override fun place(i: Int) = if (i == 10) edge(1f).let { floatArrayOf(it, y(it, true)) } else super.place(i)
    override fun move(i: Int, x: Float, y: Float) { if (i == 10) { val k = (x - nx) / (v[0] - nx); far = (if (at == 0) k else k / .62f).coerceIn(.2f, .85f) } else { super.move(i, x.coerceIn(w * .6f, w), y); sky(.2f, .8f) } }
    override fun draw(k: Ink) { val post = 0xff9b6a45.toInt(); val red = VpInk.c[0]; val blue = VpInk.c[1]; k.horizon(w, h); k.stroke(VpInk.a(red, .7f), 1.2f, true); for (t in listOf(true, false)) k.ln(nx, y(nx, t), v[0], v[1])
        fun quad(a: Float, b: Float, col: Int) = k.face(col, k.ink, floatArrayOf(a, y(a, true)), floatArrayOf(b, y(b, true)), floatArrayOf(b, y(b, false)), floatArrayOf(a, y(a, false)))
        fun mid(x: Float) = (y(x, true) + y(x, false)) / 2
        if (at == 0) { val n = 1 shl turn.roundToInt(); for (i in 0 until n) quad(edge(i / n.toFloat()), edge((i + 1f) / n), if (i % 2 == 0) 0xffdfe9c6.toInt() else 0xffc3d79a.toInt()); k.stroke(blue, 1.8f); var q = 1; while (q < n) { for (i in 0 until q) { val a = edge(i / q.toFloat()); val b = edge((i + 1f) / q); k.stroke(VpInk.a(blue, if (q == 1) .95f else .5f), if (q == 1) 2f else 1.2f); k.ln(a, y(a, true), b, y(b, false)); k.ln(a, y(a, false), b, y(b, true)); val m = edge((i + .5f) / q); k.dot(m, mid(m), if (q == 1) 5f else 3.5f, blue) }; q *= 2 } }
        else { val n = turn.roundToInt(); for (i in 0 until n) quad(edge(i.toFloat()), edge(i + 1f), if (i == 0) 0xffb9cf8a.toInt() else 0xffeef3dc.toInt()); k.stroke(VpInk.a(red, .8f), 1.4f); k.ln(nx, mid(nx), v[0], v[1]); for (i in 1 until n) { val a = edge(i - 1f); val m = edge(i.toFloat()); val b = edge(i + 1f); k.stroke(VpInk.a(blue, if (i == 1) 1f else .4f), if (i == 1) 2.4f else 1.2f); k.ln(a, y(a, true), b, y(b, false)); k.dot(m, mid(m), if (i == 1) 5f else 3f, blue) }; for (i in 0..n) { val x = edge(i.toFloat()); k.stroke(post, 5f * (y(x, false) - y(x, true)) / (h * .8f) + 1f); k.ln(x, y(x, true), x, y(x, false)) } } }
    override val say get() = if (at == 0) "O X acha o meio verdadeiro: ele fica mais perto do fundo do que parece." else "Do alto de um poste, passe pelo meio do seguinte: onde a linha bate no chão, nasce o próximo." }

/** 7. Círculo em perspectiva = elipse dentro de um quadrado. */
class FigEllipse : Fig() { private val z0 = 6.0
    override val pick = listOf("Deitados", "Em pé"); override fun picked() { g.a = if (at == 0) 0f else -w * .1f }
    override fun init() { sheet(0f, 0f, 1f, 1f); g = Guide(w.toInt(), h.toInt(), 1); g.hx = w / 2; g.a = 0f; g.hy = h * .45f }
    override fun grips() = if (at == 0) listOf(0) else listOf(1)
    override fun move(i: Int, x: Float, y: Float) { if (i == 0) g.hy = y else super.move(i, x.coerceIn(w * .1f, w * .9f), y); sky(.1f, .9f) }
    override fun draw(k: Ink) { val s = k.s; val u = min(w, h * 1.1f) / s.f * z0; val low = (h * .93f - g.hy) / s.f * z0; s.eye = low; val line = 0xff24381c.toInt(); k.horizon(w, h); val vx = g.vp(1)[0]
        fun sq(vararg q: FloatArray?) { if (q.any { it == null }) return; k.stroke(VpInk.a(VpInk.c[0], .8f), 1.2f); for (i in 0..3) k.ln(q[i]!![0], q[i]!![1], q[(i + 1) % 4]!![0], q[(i + 1) % 4]!![1]); k.stroke(VpInk.a(VpInk.c[1], .5f), 1f, true); k.ln(q[0]!![0], q[0]!![1], q[2]!![0], q[2]!![1]); k.ln(q[1]!![0], q[1]!![1], q[3]!![0], q[3]!![1]) }
        if (at == 0) { val r = u * .24; val x = (w / 2 - vx) / s.f * z0; val z = z0 + r; val n = 5; for (i in (0 until n).sortedByDescending { abs((it + .02) * u * .19 - s.eye) }) { val y = (i + .02) * (h * .82 / s.f * z0) / (n - 1); k.loop(k.ring(x, y, z, r, true), 0x66b9cf8a, line, 2.4f); sq(s.at(x - r, y, z - r), s.at(x + r, y, z - r), s.at(x + r, y, z + r), s.at(x - r, y, z + r)); s.at(x, y, z)?.let { k.dot(it[0], it[1], 2.5f, VpInk.c[1]) } } }
        else { val r = h * .2 / s.f * z0; val y = s.eye - (h * .52 - g.hy) / s.f * z0; val n = 5; for (i in (0 until n).sortedByDescending { abs(it - 2 + .0) }) { val x = (w * (.1f + i * .2f) - vx) / s.f * z0; val z = z0 + r; k.loop(k.ring(x, y, z, r, false), 0x66a9c7e6, line, 2.4f); sq(s.at(x, y - r, z - r), s.at(x, y - r, z + r), s.at(x, y + r, z + r), s.at(x, y + r, z - r)) } } }
    override val say get() = if (at == 0) "Perto do horizonte o círculo fecha; longe dele, abre. Bem na linha ele vira um traço." else "Rodas em pé fecham perto do ponto de fuga e abrem longe dele." }

/** 8. Pessoas no mesmo chão. */
class FigPeople : Fig() { private val at0 = arrayOf(floatArrayOf(.14f, .93f), floatArrayOf(.42f, .72f), floatArrayOf(.64f, .84f), floatArrayOf(.85f, .62f)); private val tall = floatArrayOf(1.7f, 1.7f, 1.2f, 1.7f)
    override val knob = "Altura dos olhos (cm)"; override val range = 40f..320f
    override fun init() { sheet(0f, 0f, 1f, 1f); g = Guide(w.toInt(), h.toInt(), 1); g.hx = w / 2; g.a = 0f; g.hy = h * .4f; if (turn == 0f) turn = 155f }
    override fun grips() = listOf(0, 10, 11, 12, 13)
    override fun place(i: Int) = if (i >= 10) floatArrayOf(at0[i - 10][0] * w, at0[i - 10][1] * h) else super.place(i)
    private fun low() = g.hy + h * .06f
    override fun move(i: Int, x: Float, y: Float) { if (i >= 10) { val q = at0[i - 10]; q[0] = (x / w).coerceIn(.06f, .94f); q[1] = y.coerceIn(low(), h * .97f) / h } else { g.hy = y; sky(.12f, .7f); for (q in at0) q[1] = max(q[1], low() / h) } }
    override fun draw(k: Ink) { val eye = turn / 100f; k.s.eye = eye.toDouble(); val z = eye / (h * .6f) * k.s.f; k.floor(-12, 12, 1, 30, z / 3); for (i in at0.indices.sortedBy { at0[it][1] }) { val x = at0[i][0] * w; val y = at0[i][1] * h; val t = (y - g.hy) * tall[i] / eye; k.man(x, y, t, if (i == 2) 0xffb06a3a.toInt() else 0xff5d7d3a.toInt()) }; k.horizon(w, h); for (q in at0.withIndex()) { val x = q.value[0] * w; k.stroke(VpInk.hor, 3f); if (tall[q.index] >= eye) k.ln(x - 9 * d, g.hy, x + 9 * d, g.hy) } }
    override val say get() = "O horizonte corta todos os adultos " + when { turn < 60 -> "na altura do joelho."; turn < 105 -> "na altura do quadril."; turn < 140 -> "na altura do peito."; turn <= 170 -> "na altura dos olhos, perto ou longe."; else -> "acima da cabeça: você vê todos de cima." } }

/** 9. Escorço: um braço que vem na nossa direção. */
class FigArm : Fig() { private var hx = .44f; private var hy = .2f; private val part get() = hypot(hx, hy).toDouble()
    override fun init() { sheet(0f, 0f, 1f, 1f); g = Guide(w.toInt(), h.toInt(), 1); g.hx = w / 2; g.a = 0f; g.hy = h * .4f }
    private val sx get() = w * .3f; private val sy get() = h * .42f; private val len get() = min(w * .5f, h * .62f)
    override fun grips() = listOf(10)
    override fun place(i: Int): FloatArray { val q = tip(); return floatArrayOf(q[0], q[1]) }
    override fun move(i: Int, x: Float, y: Float) { var a = (x - sx) / len; var b = (y - sy) / len; val m = hypot(a, b); if (m > 1) { a /= m; b /= m }; hx = a; hy = b }
    /** Ponto do braço (0 = ombro, 1 = mão), já com a perspectiva: mais perto fica maior. */
    private fun on(t: Float): FloatArray { val z = sqrt(max(0f, 1 - hx * hx - hy * hy)); val k = 2.6f / (2.6f - z * t); return floatArrayOf(sx + hx * len * t * k, sy + hy * len * t * k, k) }
    private fun tip() = on(1.08f)
    override fun draw(k: Ink) { val skin = 0xffe8bf9f.toInt(); val line = 0xff5a3a2a.toInt(); val c = k.c; val z = sqrt(max(0f, 1 - hx * hx - hy * hy)); val r0 = len * .105f
        k.stroke(VpInk.a(k.ink, .25f), 1.2f, true); c.drawCircle(sx, sy, len, k.p); k.fill(0xffc3d79a.toInt()); k.fill(skin); c.drawRect(sx - len * .24f, sy - len * .22f, sx - len * .12f, sy - r0, k.p); k.stroke(line, 1.6f); c.drawRect(sx - len * .24f, sy - len * .22f, sx - len * .12f, sy - r0, k.p); k.fill(0xffc3d79a.toInt()); val body = Path(); body.moveTo(sx - len * .36f, sy - r0 * 1.2f); body.quadTo(sx - len * .1f, sy - r0 * 1.8f, sx + r0, sy - r0 * .8f); body.lineTo(sx + r0 * .7f, sy + len * .62f); body.lineTo(sx - len * .42f, sy + len * .62f); body.close(); c.drawPath(body, k.p); k.stroke(line, 1.6f); c.drawPath(body, k.p); k.fill(skin); c.drawOval(sx - len * .32f, sy - len * .52f, sx - len * .04f, sy - len * .15f, k.p); k.stroke(line, 1.6f); c.drawOval(sx - len * .32f, sy - len * .52f, sx - len * .04f, sy - len * .15f, k.p)
        fun rad(t: Float) = r0 * (if (t < .5f) 1f - t * .5f else .8f - (t - .5f) * .5f)
        val ang = atan2(hy, hx) * 180f / PI.toFloat(); val n = 26; val flat = hypot(hx, hy)
        // de lado: contorno contínuo; de frente: as elipses das pontas fecham a forma
        val nx = if (flat > .01f) -hy / flat else 0f; val ny = if (flat > .01f) hx / flat else 1f; val arm = Path(); for (i in 0..n) { val q = on(i / n.toFloat()); val r = rad(i / n.toFloat()) * q[2]; if (i == 0) arm.moveTo(q[0] + nx * r, q[1] + ny * r) else arm.lineTo(q[0] + nx * r, q[1] + ny * r) }; for (i in n downTo 0) { val q = on(i / n.toFloat()); val r = rad(i / n.toFloat()) * q[2]; arm.lineTo(q[0] - nx * r, q[1] - ny * r) }; arm.close()
        for (pass in 0..1) { if (pass == 0) k.stroke(line, 3.2f) else k.fill(skin); c.drawPath(arm, k.p); for (t in listOf(0f, 1f)) { val q = on(t); val r = rad(t) * q[2]; c.save(); c.rotate(ang, q[0], q[1]); c.drawOval(q[0] - r * max(z, .05f), q[1] - r, q[0] + r * max(z, .05f), q[1] + r, k.p); c.restore() } }
        for (t in listOf(.02f, .25f, .5f, .75f, .98f)) { val q = on(t); val r = rad(t) * q[2]; c.save(); c.rotate(ang, q[0], q[1]); k.stroke(if (t == .5f) VpInk.c[0] else VpInk.c[1], if (t == .5f) 2.4f else 1.5f); c.drawOval(q[0] - r * max(z, .03f), q[1] - r, q[0] + r * max(z, .03f), q[1] + r, k.p); c.restore() }
        val q = tip(); val r = r0 * .95f * q[2]; k.fill(skin); c.drawCircle(q[0], q[1], r, k.p); k.stroke(line, 1.8f); c.drawCircle(q[0], q[1], r, k.p) }
    override val say get() = "O braço aparece com ${(part * 100).roundToInt()}% do comprimento. " + if (part < .45) "A mão cresce e cobre o resto: escorço forte." else if (part < .85) "As elipses abrem e o braço encurta." else "De lado: comprimento inteiro e elipses fechadas." }

/** Mostra uma figura e deixa arrastar as alças. */
class FigView(x: Context, val fig: Fig, private val changed: (Fig) -> Unit) : View(x) { private val p = Paint(1); private var drag = -1; private var dx = 0f; private var dy = 0f
    init { contentDescription = "Figura da lição"; isClickable = true }
    override fun onSizeChanged(a: Int, b: Int, c: Int, e: Int) { if (a == 0 || b == 0) return; fig.w = a.toFloat(); fig.h = b.toFloat(); fig.d = context.den; fig.init(); post { changed(fig) } }
    fun redo() { invalidate(); changed(fig) }
    override fun onDraw(c: Canvas) { if (fig.w == 0f) return; c.drawColor(if (Th.p.light) 0xfff7f8f1.toInt() else 0xffdfe3d8.toInt()); fig.draw(Ink(c, fig.g, fig.d)); for (i in fig.grips()) { val q = fig.place(i); knob(c, p, fig.d, q[0], q[1], if (i == 0) VpInk.hor else if (i < 10) VpInk.c[i - 1] else 0xff3d5230.toInt(), if (i == 0) "↕" else if (i < 10) "$i" else "✥", drag == i) } }
    @Suppress("ClickableViewAccessibility") override fun onTouchEvent(e: MotionEvent): Boolean { when (e.actionMasked) {
        MotionEvent.ACTION_DOWN -> { drag = fig.grips().map { it to fig.place(it).let { q -> hypot(q[0] - e.x, q[1] - e.y) } }.filter { it.second < 40 * fig.d }.minByOrNull { it.second }?.first ?: (if (fig.grips().size == 1) fig.grips()[0] else -1); if (drag >= 0) { val q = fig.place(drag); dx = q[0] - e.x; dy = q[1] - e.y; if (hypot(dx, dy) > 40 * fig.d) { dx = 0f; dy = 0f; fig.move(drag, e.x, e.y) }; parent.requestDisallowInterceptTouchEvent(true); redo() } }
        MotionEvent.ACTION_MOVE -> if (drag >= 0) { fig.move(drag, e.x + dx, e.y + dy); redo() }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { drag = -1; invalidate() } }; return true }
    /** A guia da figura para uma folha de W × H. */
    fun guide(W: Int, H: Int) = fig.page.let { fig.g.into(W, H, it.left, it.top, it.width(), it.height()) }
}
