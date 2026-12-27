package app.nanquim.ui

import android.content.Context
import android.graphics.*
import android.view.*
import app.nanquim.engine.*
import java.util.*
import kotlin.math.*

/** A folha viva dos exercícios e das lições: mostra a figura, recebe caneta e dedo e exibe a correção. Não toca em nenhum desenho. */
class TrainView(x: Context, private val maker: Gen.() -> Task, private val lesson: Boolean, private val changed: () -> Unit) : View(x) {
    var task: Task? = null; private set; var marks: Marks? = null; private set; var lv = 0; var seed = 1L; private val d = context.den; private val pad = Pad(d)
    private var pid = -1; private var held: Peg? = null; private var dx = 0f; private var dy = 0f; private val cur = ArrayList<Float>(); private val force = ArrayList<Float>()
    /** O último toque foi com a caneta: alguns exercícios medem a força dela. */
    var pen = false; private set
    init { contentDescription = if (lesson) "Figura da lição" else "Folha do exercício"; isClickable = true }
    override fun onSizeChanged(a: Int, b: Int, c: Int, e: Int) { if (a > 0 && b > 0) { make(); post(changed) } }     // avisa depois: durante a medida da tela, botões novos ficariam sem tamanho
    fun build() { if (width == 0 || height == 0) return; make(); changed() }
    private fun make() { pad.forget(); marks = null; cur.clear(); force.clear(); held = null; pid = -1; task = Gen(Random(seed), width.toFloat(), height.toFloat(), lv, d).run(maker); invalidate() }
    fun check(num: (Float) -> String): Marks? { val t = task ?: return null; val m = t.check(num); marks = m; return m }
    fun undo() { if (marks == null) { task?.undo(); invalidate(); changed() } }
    fun touched() { invalidate(); changed() }

    override fun onDraw(c: Canvas) { val t = task ?: return; val w = width.toFloat(); val h = height.toFloat(); val done = marks != null; c.drawColor(0xfffbfbf7.toInt()); pad.start(c, width, height); t.show(pad, done)
        for (s in t.strokes) pad.path(s.p, 0, Tint.PEN, 2.6f, false); if (cur.size >= 4) pad.path(cur.toFloatArray(), 0, Tint.PEN, 2.6f, false)
        val slack = 5 * d; fun ring(i: Int, col: Int) { val z = t.spots[i]; pad.frame(z.x - z.rx - slack, z.y - z.ry - slack, z.x + z.rx + slack, z.y + z.ry + slack, col, 4f, min(14 * d, min(z.rx, z.ry))) }
        if (t.spots.isNotEmpty()) { if (t.order.size == 1) { if (!done) t.taps.firstOrNull()?.let { ring(it, Tint.ORANGE) } else { val ok = t.order[0]; ring(ok, Tint.GOOD); t.taps.firstOrNull()?.let { if (it != ok) { ring(it, RED); pad.cross(t.spots[it].x + t.spots[it].rx, t.spots[it].y - t.spots[it].ry) } } } }
            else if (!done) { for ((n, i) in t.taps.withIndex()) { ring(i, Tint.a(Tint.ORANGE, .75f)); bubble(t.spots[i], n + 1, Tint.ORANGE) } } else for ((n, i) in t.order.withIndex()) { val hit = t.taps.getOrNull(n) == i; if (!hit) ring(i, RED); bubble(t.spots[i], n + 1, Tint.GOOD) } }
        for (p in t.pegs) { val on = p === held; if (on) pad.oval(p.x, p.y, 24 * d, 24 * d, Tint.a(Tint.ORANGE, .25f)); pad.oval(p.x, p.y, 13 * d, 13 * d, Tint.a(Tint.ORANGE, if (done) .55f else 1f), Tint.WHITE, 2f); if (p.mark.isNotEmpty() && p.mark !in PLAIN) pad.num(p.mark, p.x, p.y) else pad.grip(p.x, p.y, p.mark) }
        if (isFocused) pad.frame(2 * d, 2 * d, w - 2 * d, h - 2 * d, Th.p.accent, 2f, 4 * d) }
    /** O número fica no canto de cima do lugar, para não tapar o desenho. */
    private fun bubble(z: Zone, n: Int, col: Int) { val r = 13 * d; val x = if (z.rx > 2.4f * r) z.x - z.rx + r else z.x; val y = if (z.ry > 2.4f * r) z.y - z.ry + r else z.y; pad.oval(x.coerceIn(r, width - r), y.coerceIn(r, height - r), r, r, col, Tint.WHITE, 2f); pad.num("$n", x.coerceIn(r, width - r), y.coerceIn(r, height - r)) }

    /* ---------- toque ---------- */
    @Suppress("ClickableViewAccessibility") override fun onTouchEvent(e: MotionEvent): Boolean { val s = e.getToolType(e.actionIndex) == MotionEvent.TOOL_TYPE_STYLUS
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent.requestDisallowInterceptTouchEvent(true); pen = s; begin(e, 0) }
            MotionEvent.ACTION_POINTER_DOWN -> if (s && !pen) { pen = true; begin(e, e.actionIndex) }     // a palma chegou antes: vale a caneta
            MotionEvent.ACTION_MOVE -> { val i = e.findPointerIndex(pid); if (i >= 0) { if (task?.draws == true) { for (j in 0 until e.historySize) add(e.getHistoricalX(i, j), e.getHistoricalY(i, j), e.getHistoricalPressure(i, j)); add(e.getX(i), e.getY(i), e.getPressure(i)); invalidate() } else held?.let { it.move(e.getX(i) + dx, e.getY(i) + dy); touched() } } }
            MotionEvent.ACTION_POINTER_UP -> if (e.getPointerId(e.actionIndex) == pid) end(e.getX(e.actionIndex), e.getY(e.actionIndex))
            MotionEvent.ACTION_UP -> { val i = e.findPointerIndex(pid); if (i >= 0) end(e.getX(i), e.getY(i)) }
            MotionEvent.ACTION_CANCEL -> { cur.clear(); force.clear(); held = null; pid = -1; invalidate() } }; return true }
    private fun begin(e: MotionEvent, i: Int) { val t = task ?: return; cur.clear(); force.clear(); held = null; if (marks != null) { pid = -1; return }; pid = e.getPointerId(i); val x = e.getX(i); val y = e.getY(i)
        if (t.draws) add(x, y, e.getPressure(i)) else if (t.pegs.isNotEmpty()) { val p = t.pegs.minByOrNull { hypot(it.x - x, it.y - y) }!!; val far = hypot(p.x - x, p.y - y); if (far < 44 * d) { held = p; dx = p.x - x; dy = p.y - y } else if (t.pegs.size == 1 || far < 110 * d) { held = p; dx = 0f; dy = 0f; p.move(x, y) }; touched() } }
    private fun add(x: Float, y: Float, f: Float) { cur.add(x); cur.add(y); force.add(f) }
    private fun end(x: Float, y: Float) { val t = task; pid = -1; held = null; if (t == null || marks != null) return
        if (t.draws) { if (cur.size >= 4) { val s = Stroke(cur.toFloatArray(), force.toFloatArray()); if (Trace.size(s.p) > 12 * d) t.strokes.add(s) }; cur.clear(); force.clear() }
        else if (t.spots.isNotEmpty()) { val m = 10 * d; t.spots.indices.filter { val z = t.spots[it]; abs(x - z.x) <= z.rx + m && abs(y - z.y) <= z.ry + m }.minByOrNull { val z = t.spots[it]; hypot((x - z.x) / z.rx, (y - z.y) / z.ry) }?.let { t.tap(it) } }
        performClick(); touched() }

    companion object { private const val RED = 0xffb8402f.toInt(); private val PLAIN = setOf("↔", "↕", "◎", "☀") }

    /** Folha na tela do tablet: a mesma dos testes, só que no Canvas. */
    private class Pad(override val d: Float) : Board { private var c = Canvas(); private var ink: Ink? = null; private val p = Paint(1).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }; private val pt = Path(); private val pics = IdentityHashMap<IntArray, Bitmap>(); private val dash = DashPathEffect(floatArrayOf(6 * d, 5 * d), 0f); private val box = RectF(); private val bp = Paint(Paint.FILTER_BITMAP_FLAG)
        fun start(k: Canvas, w: Int, h: Int) { c = k; ink = Ink(k, Guide(w, h, 1), d) }
        fun forget() = pics.clear()
        private fun st(col: Int, w: Float, ds: Boolean = false) { p.style = Paint.Style.STROKE; p.color = col; p.strokeWidth = w * d; p.pathEffect = if (ds) dash else null }
        private fun fl(col: Int) { p.style = Paint.Style.FILL; p.color = col; p.pathEffect = null }
        override fun line(x0: Float, y0: Float, x1: Float, y1: Float, col: Int, w: Float, dash: Boolean) { st(col, w, dash); c.drawLine(x0, y0, x1, y1, p) }
        override fun path(p: FloatArray, fill: Int, col: Int, w: Float, close: Boolean, dash: Boolean) { if (p.size < 4) return; pt.reset(); pt.moveTo(p[0], p[1]); for (i in 2 until p.size - 1 step 2) pt.lineTo(p[i], p[i + 1]); if (close) pt.close(); if (fill != 0) { fl(fill); c.drawPath(pt, this.p) }; if (col != 0) { st(col, w, dash); c.drawPath(pt, this.p) } }
        override fun oval(x: Float, y: Float, rx: Float, ry: Float, fill: Int, col: Int, w: Float) { box.set(x - rx, y - ry, x + rx, y + ry); if (fill != 0) { fl(fill); c.drawOval(box, p) }; if (col != 0) { st(col, w); c.drawOval(box, p) } }
        override fun tag(t: String, x: Float, y: Float, col: Int) { val k = ink ?: return; k.tag(t, x, y, if (col == Tint.INK) k.ink else col) }
        override fun num(t: String, x: Float, y: Float) { fl(-1); p.textSize = 13 * d; p.isFakeBoldText = true; c.drawText(t, x - p.measureText(t) / 2, y - (p.ascent() + p.descent()) / 2, p); p.isFakeBoldText = false }
        override fun man(x: Float, y: Float, h: Float, col: Int) { ink?.man(x, y, h, col) }
        override fun image(px: IntArray, pw: Int, ph: Int, x: Float, y: Float, w: Float, h: Float) { if (pics.size > 40) pics.clear(); val b = pics.getOrPut(px) { Bitmap.createBitmap(px, pw, ph, Bitmap.Config.ARGB_8888) }; box.set(x, y, x + w, y + h); c.drawBitmap(b, null, box, bp) }
        fun frame(l: Float, t: Float, r: Float, b: Float, col: Int, w: Float, q: Float) { box.set(l, t, r, b); st(-1, w + 3f); c.drawRoundRect(box, q, q, p); st(col, w); c.drawRoundRect(box, q, q, p) }
        fun cross(x: Float, y: Float) { oval(x, y, 11 * d, 11 * d, RED, -1, 2f); st(-1, 2.6f); val z = 4.5f * d; c.drawLine(x - z, y - z, x + z, y + z, p); c.drawLine(x - z, y + z, x + z, y - z, p) }
        /** Setinhas da alça: dizem para onde ela anda. */
        fun grip(x: Float, y: Float, m: String) { st(-1, 2.2f); val a = 7 * d; val z = 3 * d; val side = m == "↔" || m == "◎" || m == ""; val up = m == "↕" || m == "◎" || m == ""; if (side) for (g in floatArrayOf(-1f, 1f)) { c.drawLine(x + g * a, y, x + g * (a - z), y - z, p); c.drawLine(x + g * a, y, x + g * (a - z), y + z, p) }; if (up) for (g in floatArrayOf(-1f, 1f)) { c.drawLine(x, y + g * a, x - z, y + g * (a - z), p); c.drawLine(x, y + g * a, x + z, y + g * (a - z), p) } }
    }
}

/** Os últimos resultados em colunas: quanto mais baixa, menor o erro. A linha verde é o erro que já é muito bom. */
class PastView(x: Context, private val l: List<Float>, private val good: Float, private val picks: Boolean) : View(x) { private val p = Paint(1)
    init { contentDescription = "Últimos resultados"; minimumHeight = dp(56) }
    override fun onMeasure(a: Int, b: Int) = setMeasuredDimension(MeasureSpec.getSize(a), dp(56))
    override fun onDraw(c: Canvas) { val n = Record.KEEP; val h = height - dp(4).toFloat(); val top = max(good * 2, l.maxOrNull() ?: 1f).coerceAtLeast(.01f); val w = width / n.toFloat(); val g = w * .22f
        for ((i, v) in l.withIndex()) { val ok = v <= good + 1e-3f; p.color = if (ok) Th.p.accent else Th.p.muted; if (picks) { p.style = if (ok) Paint.Style.FILL else Paint.Style.STROKE; p.strokeWidth = dp(2).toFloat(); val r = min(w, h) * .32f; c.drawCircle(w * (i + .5f), h * .5f, r, p); p.style = Paint.Style.FILL } else { val t = h - max(dp(3).toFloat(), h * .94f * v / top); c.drawRoundRect(w * i + g / 2, t, w * (i + 1) - g / 2, h, dp(2).toFloat(), dp(2).toFloat(), p) } }
        if (!picks) { p.color = Th.p.ink; val y = h - h * .94f * good / top; c.drawRect(0f, y, width.toFloat(), y + dp(1), p) } } }
