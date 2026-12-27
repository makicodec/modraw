package app.nanquim.ui

import android.content.Context
import android.graphics.*
import android.view.*
import app.nanquim.engine.*
import kotlin.math.*

/** Paleta pop-up circular (ideia do Krita): pincéis em volta, cores recentes e roda de cor no centro. */
class PopPalette(x: Context, private val ed: Ed, private val close: () -> Unit) : ViewGroup(x) {
    private val p = Paint(1); private var cx = 0f; private var cy = 0f; private val wheel = Wheel(x, { ed.fg }, 170, ed.pickShape.coerceAtMost(1)) { ed.color(it) }
    private val list = ed.brushes.sortedByDescending { it === ed.brush }.let { l -> val seen = LinkedHashSet<Brush>(); for (n in listOf("Caneta G", "Lápis HB", "Giz pastel", "Aquarela com borda", "Óleo", "Guache", "Macio", "Dura", "Desfocar cor", "Empurrar")) l.firstOrNull { it.name == n }?.let { seen.add(it) }; seen.add(ed.brush); (listOf(ed.brush) + seen.filter { it !== ed.brush }).take(10) }
    private val R get() = dp(168).toFloat(); private val r1 get() = dp(118).toFloat(); private val r2 get() = dp(92).toFloat()
    private var grow = 0f; private val sp = Spring(0f, .3f, .82f) { grow = it; alpha = it.coerceIn(0f, 1f); wheel.scaleX = it; wheel.scaleY = it; invalidate() }
    init { setWillNotDraw(false); addView(wheel) }
    fun open(px: Float, py: Float, w: Int, h: Int) { cx = px.coerceIn(minOf(R, w / 2f), maxOf(w - R, w / 2f)); cy = py.coerceIn(minOf(R, h / 2f), maxOf(h - R, h / 2f)); requestLayout(); sp.to(1f) }
    override fun onMeasure(a: Int, b: Int) { val s = dp(170); wheel.measure(MeasureSpec.makeMeasureSpec(s, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(s, MeasureSpec.EXACTLY)); setMeasuredDimension(MeasureSpec.getSize(a), MeasureSpec.getSize(b)) }
    override fun onLayout(c: Boolean, l: Int, t: Int, r: Int, b: Int) { val s = dp(170) / 2; wheel.layout((cx - s).toInt(), (cy - s).toInt(), (cx + s).toInt(), (cy + s).toInt()) }
    private fun pos(i: Int, n: Int, r: Float): PointF { val a = -PI.toFloat() / 2 + i * 2 * PI.toFloat() / n; val q = r * grow; return PointF(cx + cos(a) * q, cy + sin(a) * q) }
    override fun onDraw(c: Canvas) {
        p.style = Paint.Style.FILL; p.color = Th.p.panel; p.setShadowLayer(dp(12).toFloat(), 0f, dp(4).toFloat(), 0x55000000); c.drawCircle(cx, cy, R * grow, p); p.clearShadowLayer(); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1).toFloat(); p.color = Th.p.line; c.drawCircle(cx, cy, r1 * grow, p)
        for ((i, b) in list.withIndex()) { val o = pos(i, list.size, (R + r1) / 2); val s = dp(20).toFloat(); p.style = Paint.Style.FILL; p.color = if (b === ed.brush) Th.soft(110) else Th.p.raised; c.drawCircle(o.x, o.y, s, p); c.save(); val cl = Path(); cl.addCircle(o.x, o.y, s, Path.Direction.CW); c.clipPath(cl); val bm = Preview.stroke(b, dp(44), dp(30), Th.p.text); c.drawBitmap(bm, o.x - bm.width / 2f, o.y - bm.height / 2f, null); c.restore(); if (b === ed.brush) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(2).toFloat(); p.color = Th.p.accent; c.drawCircle(o.x, o.y, s, p) } }
        val rc = recents(); for (i in rc.indices) { val o = pos(i, 16, (r1 + r2) / 2); p.style = Paint.Style.FILL; p.color = rc[i]; c.drawCircle(o.x, o.y, dp(10).toFloat(), p); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1).toFloat(); p.color = Th.p.line; c.drawCircle(o.x, o.y, dp(10).toFloat(), p) }
    }
    private fun recents() = (ed.recent + ed.palette + Pals.all[0].second.drop(48)).distinct().take(16)
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked != MotionEvent.ACTION_DOWN) return true
        for ((i, b) in list.withIndex()) { val o = pos(i, list.size, (R + r1) / 2); if (hypot(e.x - o.x, e.y - o.y) < dp(23)) { ed.selectBrush(b); dismiss(); return true } }
        val rc = recents(); for (i in rc.indices) { val o = pos(i, 16, (r1 + r2) / 2); if (hypot(e.x - o.x, e.y - o.y) < dp(13)) { ed.color(rc[i]); wheel.sync(); return true } }
        if (hypot(e.x - cx, e.y - cy) > R) dismiss(); return true
    }
    fun dismiss() { sp.to(0f, null) { close() }; postDelayed({ close() }, 260) }
}

/** Gráfico vivo da pressão: entrada da caneta (horizontal) → força do pincel (vertical). */
class PenGraph(x: Context, private val c0: () -> PenCurve, private val ch: () -> Unit) : View(x) {
    private val p = Paint(1); var raw = -1f; private val hist = ArrayDeque<Float>(); private var part = 0
    init { minimumHeight = dp(200) }
    fun feed(r: Float) { raw = r; hist.addLast(r); while (hist.size > 160) hist.removeFirst(); invalidate() }
    override fun onMeasure(a: Int, b: Int) { setMeasuredDimension(MeasureSpec.getSize(a), dp(200)) }
    private fun X(v: Float) = dp(14) + v * (width - dp(28)); private fun Y(v: Float) = height - dp(14) - v * (height - dp(28))
    override fun onDraw(c: Canvas) {
        val k = c0(); p.style = Paint.Style.FILL; p.color = Th.p.raised; c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), dp(6).toFloat(), dp(6).toFloat(), p); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1).toFloat(); p.color = Th.p.line
        for (i in 0..4) { c.drawLine(X(i / 4f), Y(0f), X(i / 4f), Y(1f), p); c.drawLine(X(0f), Y(i / 4f), X(1f), Y(i / 4f), p) }
        if (hist.size > 1) { p.color = Th.soft(90); p.strokeWidth = dp(2).toFloat(); val q = Path(); hist.forEachIndexed { i, v -> val x = X(i / 159f); if (i == 0) q.moveTo(x, Y(v)) else q.lineTo(x, Y(v)) }; c.drawPath(q, p) }
        val q = Path(); for (i in 0..100) { val x = X(i / 100f); val y = Y(k.map(i / 100f)); if (i == 0) q.moveTo(x, y) else q.lineTo(x, y) }; p.strokeWidth = dp(3).toFloat(); p.color = Th.p.accent; c.drawPath(q, p); p.style = Paint.Style.FILL
        for (v in listOf(k.lo, (k.lo + k.hi) / 2, k.hi)) { p.color = Th.p.accent; c.drawCircle(X(v), Y(k.map(v)), dp(9).toFloat(), p); p.color = Th.p.onAccent; c.drawCircle(X(v), Y(k.map(v)), dp(4).toFloat(), p) }
        if (raw >= 0) { p.color = Th.p.text; c.drawCircle(X(raw), Y(k.map(raw)), dp(5).toFloat(), p) }
    }
    override fun onTouchEvent(e: MotionEvent): Boolean { val k = c0(); val v = ((e.x - dp(14)) / (width - dp(28))).coerceIn(0f, 1f); val u = ((height - dp(14) - e.y) / (height - dp(28))).coerceIn(.05f, .95f)
        when (e.actionMasked) { MotionEvent.ACTION_DOWN -> { parent.requestDisallowInterceptTouchEvent(true); val m = listOf(k.lo, (k.lo + k.hi) / 2, k.hi).map { hypot(X(it) - e.x, Y(k.map(it)) - e.y) }; part = m.indexOf(m.minOrNull()) }; MotionEvent.ACTION_MOVE -> { when (part) { 0 -> k.lo = minOf(v, k.hi - .1f); 2 -> k.hi = maxOf(v, k.lo + .1f); else -> k.mid = if (abs(u - .5f) < .025f) .5f else u }; ch(); invalidate() } }; return true }
}

/** Área de teste que desenha com a largura exata da pressão calibrada. */
class PenTest(x: Context, private val c0: () -> PenCurve, private val on: (Float, Boolean, Float) -> Unit) : View(x) {
    private val pts = ArrayList<FloatArray>(); private val p = Paint(1).apply { strokeCap = Paint.Cap.ROUND }
    init { contentDescription = "Área de teste da caneta" }
    override fun onMeasure(a: Int, b: Int) { setMeasuredDimension(MeasureSpec.getSize(a), dp(130)) }
    override fun onDraw(c: Canvas) { p.color = -1; c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), dp(6).toFloat(), dp(6).toFloat(), p); p.color = 0xff1f2b22.toInt(); if (pts.isEmpty()) { p.textSize = dp(14).toFloat(); p.color = 0xff6e7455.toInt(); c.drawText("Risque aqui com a caneta", dp(14).toFloat(), height / 2f, p) }; for (i in 1 until pts.size) { val a = pts[i - 1]; val b = pts[i]; if (b[3] == 1f) continue; p.strokeWidth = maxOf(.6f, c0().map(b[2]) * dp(26)); c.drawLine(a[0], a[1], b[0], b[1], p) } }
    fun clear() { pts.clear(); invalidate() }
    override fun onTouchEvent(e: MotionEvent): Boolean { parent.requestDisallowInterceptTouchEvent(true); val mx = e.device?.getMotionRange(MotionEvent.AXIS_PRESSURE, e.source)?.max?.takeIf { it > 0 } ?: 1f; val st = e.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS || e.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER; val d = e.actionMasked == MotionEvent.ACTION_DOWN; if (d) requestUnbufferedDispatch(e)
        if (e.actionMasked == MotionEvent.ACTION_DOWN || e.actionMasked == MotionEvent.ACTION_MOVE) { for (i in 0 until e.historySize) { pts.add(floatArrayOf(e.getHistoricalX(i), e.getHistoricalY(i), e.getHistoricalPressure(i) / mx, 0f)); on(e.getHistoricalPressure(i) / mx, st, mx) }; pts.add(floatArrayOf(e.x, e.y, e.pressure / mx, if (d) 1f else 0f)); on(e.pressure / mx, st, mx); while (pts.size > 6000) pts.removeAt(0); invalidate() }; return true }
}
