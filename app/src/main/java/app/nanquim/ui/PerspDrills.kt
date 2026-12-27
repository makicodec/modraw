package app.nanquim.ui

import android.content.Context
import android.graphics.*
import android.view.*
import app.nanquim.engine.*
import kotlin.math.*

/** Um exercício conferido pelo app: desenhar ou arrastar na figura, conferir e ver o lugar certo em verde. */
class DrillView(x: Context, val kind: Kind, private val changed: () -> Unit) : View(x) {
    /** good = erro que já é muito bom neste exercício; unit = como o erro aparece. */
    enum class Kind(val label: String, val short: String, val ask: String, val tip: String, val icon: String, val unit: String, val good: Float, val pick: List<String> = emptyList()) {
        CAIXA("Complete a caixa", "Trace as arestas que faltam e veja o erro em graus.", "Trace com a caneta as arestas que faltam, começando pelo laranja. Com 2 pontos, feche também o tampo. Linhas do mesmo lado vão para o mesmo ponto de fuga.", "Prolongue com os olhos as linhas prontas até o horizonte. As novas se encontram com elas lá.", "cube", "°", 3f, listOf("1 ponto", "2 pontos")),
        FUGA("Ache o ponto de fuga", "Encontre o horizonte e o ponto só olhando as caixas.", "Arraste a mira até o lugar onde as linhas das caixas se encontram. A linha da mira é o horizonte.", "Escolha duas arestas que vão para o fundo e siga com o olhar até elas se cruzarem.", "persp", "%", 3f),
        PESSOAS("Pessoas na altura certa", "Todo mundo tem a mesma altura. Quanto mede cada um?", "A primeira pessoa está pronta. Todas têm a mesma altura e pisam o mesmo chão. Em cada marca laranja, trace uma linha do pé até o alto da cabeça.", "Veja onde o horizonte corta a pessoa pronta. Ele corta todas as outras no mesmo lugar do corpo.", "hand", "%", 5f),
        MEIO("Ache o meio", "Onde fica a metade de uma parede que vai para o fundo?", "Arraste a linha até a metade verdadeira da parede.", "O meio está onde as duas diagonais se cruzam, mais perto do fundo do que parece.", "sym", "%", 3f) }
    class Score(val mean: Float, val lines: List<String>)
    private val p = Paint(1); private val d = context.den; private var r = java.util.Random(); var at = if (kind == Kind.CAIXA) 1 else 0; var score: Score? = null; private set
    val strokes = ArrayList<FloatArray>(); private var cur = ArrayList<Float>(); private var pid = -1
    var box: Drill.Box? = null; private set; var g = Guide(100, 100, 1); private set; var feet = listOf<FloatArray>(); private set; private var crown = FloatArray(0); private var eye = 1.6f; var aim = floatArrayOf(0f, 0f); private var near = 0f; private var far = 0f
    init { contentDescription = "Folha do exercício"; isClickable = true }
    fun seed(s: Long) { r = java.util.Random(s) }
    private fun f(a: Float, b: Float) = a + (b - a) * r.nextFloat()
    override fun onSizeChanged(a: Int, b: Int, c: Int, e: Int) { if (a > 0 && b > 0) fresh() }
    /** Sorteia outro. */
    fun fresh() { val w = width; val h = height; if (w == 0) return; strokes.clear(); cur.clear(); score = null
        when (kind) { Kind.CAIXA -> { box = Drill.box(r, w, h, at + 1); g = box!!.g }
            Kind.FUGA -> { g = Guide(w, h, 1); g.hy = h * f(.25f, .7f); g.a = w * f(-.3f, .3f); aim = floatArrayOf(w * .5f, h * if (g.hy > h * .48f) .15f else .85f); boxes() }
            Kind.PESSOAS -> { g = Guide(w, h, 1); g.a = 0f; g.hy = h * f(.24f, .42f); eye = f(.9f, 2.3f); val ys = listOf(f(.86f, .94f), f(.68f, .78f), f(.6f, .66f), f(.78f, .9f)); val xs = listOf(.12f, .37f, .62f, .87f); feet = List(4) { i -> floatArrayOf(w * (xs[i] + f(-.04f, .04f)), max(h * ys[i], g.hy + h * .12f)) }; eye = max(eye, feet.maxOf { (it[1] - g.hy) * 1.7f / (it[1] - h * .05f) }) }
            Kind.MEIO -> { g = Guide(w, h, 1); g.hy = h * f(.3f, .6f); val left = r.nextBoolean(); g.a = w * (if (left) .5f - .06f else -.5f + .06f); val v = g.vp(1)[0]; near = w * if (left) .07f else .93f; far = near + (v - near) * f(.55f, .8f); aim = floatArrayOf(near + (far - near) * .25f, h * .5f) } }
        invalidate(); changed() }
    private var lots = listOf<DoubleArray>()
    private fun boxes() { val s = g.space(); s.eye = 1.6; lots = listOf(.16f, .5f, .84f).mapNotNull { u -> val x = width * (u + f(-.05f, .05f)); val v = g.hy + height * f(.18f, .3f); val c = if (g.hy > height * .6f) null else s.ground(x, min(v, height * .93f)); val z = c?.get(1) ?: (s.f / height * f(5f, 8f)); val m = z / s.f * height * f(.14f, .2f); if (c != null) doubleArrayOf(c[0] - m / 2, .0, z, m * 1.2, m, m * 2.2) else doubleArrayOf((x - s.cx) / s.f * z - m / 2, 1.6 + height * f(.1f, .28f) / s.f * z, z, m * 1.2, m, m * 2.2) } }
    fun undo() { if (strokes.isNotEmpty()) { strokes.removeAt(strokes.size - 1); score = null; invalidate(); changed() } }
    val canUndo get() = strokes.isNotEmpty(); val draws get() = kind == Kind.CAIXA || kind == Kind.PESSOAS
    private fun tall(i: Int) = (feet[i][1] - g.hy) * 1.7f / eye

    /** Confere. Nulo quando ainda falta desenhar. */
    fun check(): String? { fun n(v: Float) = "%.1f".format(java.util.Locale("pt", "BR"), v) + kind.unit
        when (kind) {
            Kind.CAIXA -> { val b = box ?: return ""; val got = arrayOfNulls<FloatArray>(b.miss.size); for (s in strokes) { val i = Drill.match(b.miss, s) { g.vp(it) }; if (i >= 0) got[i] = s }; val l = got.withIndex().filter { it.value != null }; if (l.isEmpty()) return "Trace pelo menos uma aresta, a partir de um ponto laranja."
                val e = l.map { (i, s) -> val v = g.vp(b.miss[i].vp); i to Drill.miss(s!!, v[0], v[1]) }; found = got; score = Score(e.map { it.second }.average().toFloat(), e.map { "Linha ${it.first + 1}: errou ${n(it.second)}" } + if (l.size < got.size) listOf(if (got.size - l.size == 1) "Faltou 1 linha. Ela aparece em verde." else "Faltaram ${got.size - l.size} linhas. Elas aparecem em verde.") else emptyList()) }
            Kind.FUGA -> { val v = g.vp(1); val a = abs(aim[1] - v[1]) / height * 100; val b = abs(aim[0] - v[0]) / width * 100; score = Score((a + b) / 2, listOf("Horizonte: errou ${n(a)} da altura", "Ponto: errou ${n(b)} da largura")) }
            Kind.PESSOAS -> { val e = ArrayList<Pair<Int, Float>>(); crown = FloatArray(4) { Float.NaN }; for (s in strokes) { var x = 0f; for (i in s.indices step 2) x += s[i]; x /= s.size / 2; val i = (1..3).minByOrNull { abs(feet[it][0] - x) }!!; if (abs(feet[i][0] - x) > width * .12f) continue; var y = s[1]; for (j in 1 until s.size step 2) y = min(y, s[j]); crown[i] = y }
                for (i in 1..3) if (!crown[i].isNaN()) e.add(i to abs((feet[i][1] - crown[i]) / tall(i) - 1) * 100); if (e.isEmpty()) return "Trace uma linha em cima de uma das marcas laranja."
                score = Score(e.map { it.second }.average().toFloat(), e.map { (i, v) -> "Pessoa ${i + 1}: " + if (v < 1) "na medida" else n(v) + if (feet[i][1] - crown[i] > tall(i)) " alta demais" else " baixa demais" } + if (e.size < 3) listOf(if (e.size == 2) "Faltou 1 pessoa." else "Faltaram 2 pessoas.") else emptyList()) }
            Kind.MEIO -> { val t = Drill.depth(near, far, g.vp(1)[0], aim[0]); score = Score(abs(t - .5f) * 100, listOf("Sua linha está a ${(t * 100).roundToInt()}% da parede. O meio é 50%.")) } }
        invalidate(); changed(); return null }
    private var found = arrayOfNulls<FloatArray>(0)

    /* ---------- desenho ---------- */
    override fun onDraw(c: Canvas) { if (width == 0) return; val w = width.toFloat(); val h = height.toFloat(); c.drawColor(if (Th.p.light) 0xfffbfbf7.toInt() else 0xffe4e7de.toInt()); val k = Ink(c, g, d); val dark = 0xff24381c.toInt(); val orange = 0xffd9822b.toInt(); val good = 0xff2e8b3d.toInt(); val s = score
        when (kind) {
            Kind.CAIXA -> { val b = box ?: return; k.horizon(w, h); k.tag("horizonte", w * .5f, g.hy - 15 * d, VpInk.hor); k.stroke(dark, 2.6f); for (l in b.given) k.ln(l); k.stroke(VpInk.a(dark, .4f), 1.2f, true); for (l in b.soft) k.ln(l); if (s != null) for ((i, m) in b.miss.withIndex()) { val v = g.vp(m.vp); k.stroke(VpInk.a(good, .4f), 1.2f, true); k.ln(m.x0, m.y0, v[0], v[1]); k.stroke(good, 2f); k.ln(m.x0, m.y0, m.x1, m.y1) }
                draft(k); if (s == null) for (m in b.miss.distinctBy { it.x0 to it.y0 }.take(if (at == 0) 3 else 1)) k.dot(m.x0, m.y0, 6f, orange)
                if (s != null) { for (i in 1..g.n) g.vp(i).let { knob(c, p, d, it[0], it[1], VpInk.c[i - 1], "$i", false) }; for ((i, m) in b.miss.withIndex()) { val t = found.getOrNull(i); val v = g.vp(m.vp); val x = (m.x0 + m.x1) / 2; val y = (m.y0 + m.y1) / 2; k.tag("${i + 1}" + if (t != null) ": %.1f°".format(java.util.Locale("pt", "BR"), Drill.miss(t, v[0], v[1])) else "", x, y + 16 * d, if (t != null) dark else good) } } }
            Kind.FUGA -> { val sp = k.s; sp.eye = 1.6; for (b in lots.sortedByDescending { abs(it[0] + it[3] / 2) }) k.box(b[0], b[1], b[2], b[3], b[4], b[5]); if (s != null) { val v = g.vp(1); k.stroke(VpInk.a(good, .8f), 1.4f, true); for (b in lots) for (i in 0..3) sp.at(b[0] + (i and 1) * b[3], b[1] + (i shr 1) * b[4], b[2])?.let { k.ln(it[0], it[1], v[0], v[1]) }; k.stroke(good, 2.4f); k.ln(0f, v[1], w, v[1]); k.dot(v[0], v[1], 7f, good) }
                k.stroke(orange, 1.8f); k.ln(0f, aim[1], w, aim[1]); k.stroke(orange, 2.4f); c.drawCircle(aim[0], aim[1], 13 * d, k.p); k.ln(aim[0], aim[1] - 20 * d, aim[0], aim[1] + 20 * d) }
            Kind.PESSOAS -> { k.s.eye = eye.toDouble(); k.floor(-12, 12, 1, 24, eye / (h * .7f) * k.s.f / 2.5, VpInk.a(dark, .16f)); k.horizon(w, h); k.tag("horizonte", w * .5f, g.hy - 15 * d, VpInk.hor); if (feet.isEmpty()) return; k.man(feet[0][0], feet[0][1], tall(0), 0xff5d7d3a.toInt())
                if (s != null) for (i in 1..3) { k.man(feet[i][0], feet[i][1], tall(i), VpInk.a(good, .45f)); k.stroke(good, 2f); val y = feet[i][1] - tall(i); k.ln(feet[i][0] - 16 * d, y, feet[i][0] + 16 * d, y) }; draft(k); for (i in 1..3) { k.stroke(orange, 2.6f); k.ln(feet[i][0] - 14 * d, feet[i][1], feet[i][0] + 14 * d, feet[i][1]); k.dot(feet[i][0], feet[i][1], 4f, orange) }; k.stroke(VpInk.hor, 3f); if (eye < 1.7f) k.ln(feet[0][0] - 10 * d, g.hy, feet[0][0] + 10 * d, g.hy) }
            Kind.MEIO -> { val v = g.vp(1); fun y(x: Float, top: Boolean): Float { val y0 = h * if (top) .1f else .92f; return y0 + (v[1] - y0) * (x - near) / (v[0] - near) }
                k.horizon(w, h); k.face(0xffdfe9c6.toInt(), dark, floatArrayOf(near, y(near, true)), floatArrayOf(far, y(far, true)), floatArrayOf(far, y(far, false)), floatArrayOf(near, y(near, false))); k.stroke(VpInk.a(VpInk.c[0], .6f), 1.2f, true); k.ln(far, y(far, true), v[0], v[1]); k.ln(far, y(far, false), v[0], v[1])
                if (s != null) { val m = Drill.middle(near, far, v[0]); k.stroke(good, 1.6f); k.ln(near, y(near, true), far, y(far, false)); k.ln(near, y(near, false), far, y(far, true)); k.stroke(good, 3f); k.ln(m, y(m, true), m, y(m, false)) }
                k.stroke(orange, 3f); k.ln(aim[0], y(aim[0], true), aim[0], y(aim[0], false)); knob(c, p, d, aim[0], y(aim[0], false) + 0f, orange, "↔", pid >= 0) } } }
    private fun draft(k: Ink) { k.stroke(0xff3a4bb0.toInt(), 2.6f); for (l in strokes) for (i in 2 until l.size step 2) k.ln(l[i - 2], l[i - 1], l[i], l[i + 1]); for (i in 2 until cur.size step 2) k.ln(cur[i - 2], cur[i - 1], cur[i], cur[i + 1]) }

    /* ---------- toque ---------- */
    @Suppress("ClickableViewAccessibility") override fun onTouchEvent(e: MotionEvent): Boolean { val pen = e.getToolType(e.actionIndex) == MotionEvent.TOOL_TYPE_STYLUS
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent.requestDisallowInterceptTouchEvent(true); begin(e, 0) }
            MotionEvent.ACTION_POINTER_DOWN -> if (pen) begin(e, e.actionIndex)     // a palma chegou antes: vale a caneta
            MotionEvent.ACTION_MOVE -> { val i = e.findPointerIndex(pid); if (i >= 0) { if (draws) { for (j in 0 until e.historySize) add(e.getHistoricalX(i, j), e.getHistoricalY(i, j)); add(e.getX(i), e.getY(i)) } else aimAt(e.getX(i), e.getY(i)); invalidate() } }
            MotionEvent.ACTION_POINTER_UP -> if (e.getPointerId(e.actionIndex) == pid) end()
            MotionEvent.ACTION_UP -> end(); MotionEvent.ACTION_CANCEL -> { cur.clear(); pid = -1; invalidate() } }; return true }
    private fun begin(e: MotionEvent, i: Int) { pid = e.getPointerId(i); cur.clear(); if (score != null) { score = null; changed() }; if (draws) add(e.getX(i), e.getY(i)) else aimAt(e.getX(i), e.getY(i)); invalidate() }
    private fun add(x: Float, y: Float) { cur.add(x); cur.add(y) }
    private fun aimAt(x: Float, y: Float) { if (kind == Kind.MEIO) aim[0] = x.coerceIn(min(near, far) + 1, max(near, far) - 1) else { aim[0] = x.coerceIn(0f, width.toFloat()); aim[1] = y.coerceIn(0f, height.toFloat()) } }
    private fun end() { pid = -1; if (draws && cur.size >= 4) { var l = 0f; for (i in 2 until cur.size step 2) l = max(l, hypot(cur[i] - cur[0], cur[i + 1] - cur[1])); if (l > 12 * d) strokes.add(cur.toFloatArray()) }; cur.clear(); invalidate(); changed() }
}
