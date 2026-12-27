package app.nanquim.ui

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.*
import app.nanquim.engine.*
import kotlin.math.*

/** MotionEvent.TOOL_TYPE_PALM: existe no Android, mas não é público. */
private const val PALM = 5

/** Tela de pintura: exibição, gestos, caneta e ferramentas interativas. */
class CanvasView(x: Context, private val ed: Ed) : View(x) {
    companion object { /** Maior zoom, contado na medida escolhida do desenho. */ const val MAX = 128f }
    private val top get() = MAX / ed.fine; private val low get() = .02f / ed.fine
    /** Zoom na medida escolhida: 1 = 100%, seja qual for a qualidade. */
    val shown get() = scale * ed.fine
    private var fineWas = 1f
    /** A qualidade mudou: a vista e as guias ficam no mesmo lugar do desenho. */
    private fun follow() { val f = ed.fine; if (f == fineWas) return; val r = f / fineWas; fineWas = f; if (!fitted) return; cam.stop(); scale /= r; ed.ruler?.p?.let { q -> for (i in q.indices) q[i] *= r }; crop?.let { q -> for (i in q.indices) q[i] *= r }; ed.cloneFrom?.let { q -> for (i in q.indices) q[i] *= r }; place(); post { onView() } }
    private val m = Matrix(); private val inv = Matrix(); private val bp = Paint(); private val p = Paint(1); private val v = FloatArray(9)
    var scale = 1f; private set; var rot = 0f; private set; var mirror = false; private set
    var grid = 0; private var ox = 0f; private var oy = 0f; private var fitted = false
    var onView: () -> Unit = {}; var onPalette: (Float, Float) -> Unit = { _, _ -> }; var onText: (Float, Float) -> Unit = { _, _ -> }; var onPressure: (Float, Float) -> Unit = { _, _ -> }; var onCrop: () -> Unit = {}; var onDown: () -> Unit = {}
    var crop: FloatArray? = null
    /** Tela dividida em tons e guia de luz. */
    var tone: ToneSplit? = null
    override fun dispatchTouchEvent(e: MotionEvent) = tone?.touch(e) { super.dispatchTouchEvent(it) } ?: super.dispatchTouchEvent(e)
    override fun dispatchGenericMotionEvent(e: MotionEvent) = tone?.touch(e) { super.dispatchGenericMotionEvent(it) } ?: super.dispatchGenericMotionEvent(e)
    /** Guia de perspectiva: fica por cima, fora das camadas, e pode prender o traço quando não há régua ligada. */
    var over: Over? = null; private val guideOrRuler get() = ed.ruler?.takeIf { it.on } ?: over?.snap

    init { isFocusable = true; contentDescription = "Tela de pintura" }
    override fun onSizeChanged(w: Int, h: Int, a: Int, b: Int) { if (!fitted && ed.w > 1) fit(false) else if (a > 0) { ox += (w - a) / 2f; oy += (h - b) / 2f; upd() } }
    /** Áreas cobertas pelos painéis: o enquadramento usa só o que está livre. */
    var insL = 0f; var insR = 0f; var insT = 0f; var insB = 0f
    private val mx0 get() = (insL + width - insR - (tone?.padX ?: 0f)) / 2f; private val my0 get() = (insT + height - insB - (tone?.padY ?: 0f)) / 2f
    private var a0 = FloatArray(4); private var a1 = FloatArray(4)
    private val cam = Spring(1f, .36f) { t -> scale = exp(ln(a0[0]) + (ln(a1[0]) - ln(a0[0])) * t); rot = a0[1] + (a1[1] - a0[1]) * t; val d = a1[0] - a0[0]; val q = if (abs(d) > a0[0] * .001f) (scale - a0[0]) / d else t; ox = a0[2] + (a1[2] - a0[2]) * q; oy = a0[3] + (a1[3] - a0[3]) * q; upd() }     // o ponto do meio fica parado durante a animação
    private fun fly(s: Float, r: Float, x: Float, y: Float) { cam.stop(); fling = 0; a0 = floatArrayOf(scale, rot, ox, oy); val rr = if (r - rot > 180) r - 360 else if (r - rot < -180) r + 360 else r; a1 = floatArrayOf(s, rr, x, y); cam.value = 0f; cam.velocity = 0f; cam.to(1f) { rot %= 360f; upd() } }
    private fun fitScale() = minOf((width - insL - insR - (tone?.padX ?: 0f)) / ed.w, (height - insT - insB - (tone?.padY ?: 0f)) / ed.h).coerceAtLeast(.01f) * .94f
    fun fit(animate: Boolean = true) { if (width == 0 || ed.w <= 1) return; if (!fitted || !animate) { fitted = true; fineWas = ed.fine; rot = 0f; scale = fitScale(); ox = mx0; oy = my0; upd() } else fly(fitScale(), 0f, mx0, my0) }
    fun zoom(k: Float) { val s = ((if (cam.running) a1[0] else scale) * k).coerceIn(low, top); val q = s / scale; fly(s, if (cam.running) a1[1] else rot, mx0 + (ox - mx0) * q, my0 + (oy - my0) * q) }
    fun actual() = zoom(1f / shown)
    /** Mostra na área livre este retângulo do desenho, sem mudar o giro. */
    fun frame(x0: Float, y0: Float, x1: Float, y1: Float) { val b = RectF(x0, y0, x1, y1); val q = Matrix(); q.postTranslate(-ed.w / 2f, -ed.h / 2f); q.postScale(if (mirror) -1f else 1f, 1f); q.postRotate(rot); q.mapRect(b); val s = minOf((width - insL - insR) / b.width(), (height - insT - insB) / b.height()).times(.88f).coerceIn(low, top); fly(s, rot, mx0 - b.centerX() * s, my0 - b.centerY() * s) }
    fun resetRot() { val r = -rot * PI.toFloat() / 180; val dx = ox - mx0; val dy = oy - my0; fly(scale, 0f, mx0 + dx * cos(r) - dy * sin(r), my0 + dx * sin(r) + dy * cos(r)) }
    fun turnBy(d: Float) { val r = d * PI.toFloat() / 180; val dx = ox - mx0; val dy = oy - my0; fly(scale, rot + d, mx0 + dx * cos(r) - dy * sin(r), my0 + dx * sin(r) + dy * cos(r)) }
    fun flipView() { mirror = !mirror; ox = 2 * mx0 - ox; rot = -rot; upd() }
    // inércia ao soltar o gesto de mover
    private var vt: VelocityTracker? = null; private var fling = 0; private var fvx = 0f; private var fvy = 0f; private var ft = 0L
    private val flinger = object : Choreographer.FrameCallback { override fun doFrame(t: Long) { if (fling == 0) return; val dt = if (ft == 0L) .008f else ((t - ft) / 1e9f).coerceAtMost(.05f); ft = t; ox += fvx * dt; oy += fvy * dt; val k = exp(-5.5f * dt); fvx *= k; fvy *= k; upd(); if (hypot(fvx, fvy) < dp(12)) fling = 0 else Choreographer.getInstance().postFrameCallback(this) } }
    private fun upd() { place(); invalidate(); onView() }
    private fun place() { m.reset(); m.postTranslate(-ed.w / 2f, -ed.h / 2f); m.postScale(if (mirror) -scale else scale, scale); m.postRotate(rot); m.postTranslate(ox, oy); m.invert(inv) }
    private val pt = FloatArray(2)
    fun doc(x: Float, y: Float): FloatArray { pt[0] = x; pt[1] = y; inv.mapPoints(pt); return pt }
    fun scr(x: Float, y: Float): FloatArray { val q = floatArrayOf(x, y); m.mapPoints(q); return q }
    private fun d2(v: Float) = v / scale

    /* ---------- desenho ---------- */
    private val bmpM = Matrix()
    /** Zoom liso: de perto, os pontos do desenho se misturam em vez de virar quadradinhos. Só na tela. */
    var smooth = context.getSharedPreferences("nq", 0).getBoolean("zoomLiso", true); set(v) { field = v; context.getSharedPreferences("nq", 0).edit().putBoolean("zoomLiso", v).apply(); invalidate() }
    override fun onDraw(c: Canvas) {
        c.drawColor(Th.p.mat); val t = ed.tiles; if (t.isEmpty()) return
        if (!fitted) fit(false) else follow()
        val tn = tone; val gv = ed.values; if (tn != null && gv != null) tn.draw(c, t, gv) else { page(c, t, gv); overlay(c) }
    }
    /** O papel com o desenho; t = blocos em cores ou em tons, gv = tons do pedaço que está sendo movido. */
    fun page(c: Canvas, t: Array<Bitmap>, gv: Values?) {
        c.save(); c.concat(m); bp.isFilterBitmap = smooth || scale < 3f; val B = 4 * TS
        p.style = Paint.Style.FILL; p.color = 0x33000000; val e = d2(dp(2).toFloat()); c.drawRect(-e, -e, ed.w + e, ed.h + e, p)
        if (!(smooth && scale >= 2f && joined(c, t))) for (i in t.indices) { val x = i % ed.bw * B; val y = i / ed.bw * B; if (!c.quickReject(x.toFloat(), y.toFloat(), (x + B).toFloat(), (y + B).toFloat())) c.drawBitmap(t[i], x.toFloat(), y.toFloat(), bp) }
        ed.flo?.let { f -> val fp = Paint(Paint.FILTER_BITMAP_FLAG or 1); val ms = ed.mesh; if (ms != null) c.drawBitmapMesh(f.shown(gv), ed.meshN - 1, ed.meshN - 1, ms, 0, null, 0, fp) else { bmpM.setPolyToPoly(floatArrayOf(0f, 0f, f.w.toFloat(), 0f, f.w.toFloat(), f.h.toFloat(), 0f, f.h.toFloat()), 0, ed.quad, 0, 4); c.drawBitmap(f.shown(gv), bmpM, fp) } }
        if (grid > 0) { p.style = Paint.Style.STROKE; p.strokeWidth = d2(1f); p.color = 0x55557C1E; var g = 0f; while (g <= ed.w) { c.drawLine(g, 0f, g, ed.h.toFloat(), p); g += grid * ed.fine }; g = 0f; while (g <= ed.h) { c.drawLine(0f, g, ed.w.toFloat(), g, p); g += grid * ed.fine } }
        if (scale >= 12f && !smooth) { p.style = Paint.Style.STROKE; p.strokeWidth = d2(1f); p.color = 0x30808080; val a = doc(0f, 0f).clone(); val b = doc(width.toFloat(), height.toFloat()).clone(); val x0 = maxOf(0f, floor(minOf(a[0], b[0]))); val x1 = minOf(ed.w.toFloat(), maxOf(a[0], b[0])); val y0 = maxOf(0f, floor(minOf(a[1], b[1]))); val y1 = minOf(ed.h.toFloat(), maxOf(a[1], b[1])); if (rot == 0f) { var q = x0; while (q <= x1) { c.drawLine(q, y0, q, y1, p); q++ }; q = y0; while (q <= y1) { c.drawLine(x0, q, x1, q, p); q++ } } }
        c.restore()
    }
    /* De perto, os blocos visíveis são juntados numa imagem só: assim a mistura dos pontos não deixa emenda entre um bloco e outro. */
    private class Sheet { var b: Bitmap? = null; val at = Rect(); var key = 0L; var used = 0L }
    private val sheets = Array(3) { Sheet() }; private var tick = 0L; private val seenR = RectF(); private val cut = Rect(); private val copy = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC) }
    private fun joined(c: Canvas, t: Array<Bitmap>): Boolean {
        seenR.set(0f, 0f, width.toFloat(), height.toFloat()); inv.mapRect(seenR); val g = 64; val B = 4 * TS
        val x0 = maxOf(0, floor((seenR.left - 1) / g).toInt() * g); val y0 = maxOf(0, floor((seenR.top - 1) / g).toInt() * g); val x1 = minOf(ed.w, ceil((seenR.right + 1) / g).toInt() * g); val y1 = minOf(ed.h, ceil((seenR.bottom + 1) / g).toInt() * g); if (x1 <= x0 || y1 <= y0) return true
        val w = x1 - x0; val h = y1 - y0; if (w.toLong() * h > 5_000_000L) return false
        var k = System.identityHashCode(t).toLong(); for (j in y0 / B..(y1 - 1) / B) for (i in x0 / B..(x1 - 1) / B) k = k * 1000003 + (t.getOrNull(j * ed.bw + i) ?: return false).generationId
        val s = sheets.firstOrNull { it.b != null && it.key == k && it.at.left == x0 && it.at.top == y0 && it.at.right == x1 && it.at.bottom == y1 } ?: sheets.minByOrNull { it.used }!!.also { s ->
            var b = s.b; if (b == null || b.width < w || b.height < h) { b?.recycle(); b = try { Bitmap.createBitmap(maxOf(w, b?.width ?: 0), maxOf(h, b?.height ?: 0), Bitmap.Config.ARGB_8888) } catch (e: OutOfMemoryError) { s.b = null; return false }; s.b = b }
            val q = Canvas(b!!); for (j in y0 / B..(y1 - 1) / B) for (i in x0 / B..(x1 - 1) / B) q.drawBitmap(t[j * ed.bw + i], (i * B - x0).toFloat(), (j * B - y0).toFloat(), copy); s.key = k; s.at.set(x0, y0, x1, y1) }
        s.used = ++tick; cut.set(0, 0, w, h); c.drawBitmap(s.b!!, cut, s.at, bp); return true
    }
    private var ants = 0f
    private fun dash(c: Canvas, path: Path) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(1) * 1.2f; p.pathEffect = null; p.color = -1; c.drawPath(path, p); p.color = 0xff1d2613.toInt(); p.pathEffect = DashPathEffect(floatArrayOf(dp(4).toFloat(), dp(4).toFloat()), ants); c.drawPath(path, p); p.pathEffect = null }
    private fun handle(c: Canvas, x: Float, y: Float, on: Boolean = false) { val q = scr(x, y); p.style = Paint.Style.FILL; p.color = if (on) Th.p.accent else -1; c.drawCircle(q[0], q[1], dp(7).toFloat(), p); p.style = Paint.Style.STROKE; p.strokeWidth = dp(2).toFloat(); p.color = if (on) -1 else Th.p.accent; c.drawCircle(q[0], q[1], dp(7).toFloat(), p) }
    private val sp = Path()
    fun overlay(c: Canvas) {
        ed.selPath?.let { sp.reset(); it.transform(m, sp); dash(c, sp); ants += .5f; postInvalidateDelayed(90) }
        if (ed.sym.on) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(1).toFloat(); p.color = 0xaad0436b.toInt(); val L = hypot(ed.w.toFloat(), ed.h.toFloat()); val n = if (ed.sym.mirror) ed.sym.n * 2 else ed.sym.n
            for (k in 0 until n) { val a = (ed.sym.angle * PI / 180 + (if (ed.sym.mirror) PI * k / ed.sym.n else 2 * PI * k / n)).toFloat(); val s = scr(ed.sym.cx - (if (ed.sym.mirror) cos(a) * L else 0f), ed.sym.cy - (if (ed.sym.mirror) sin(a) * L else 0f)); val e = scr(ed.sym.cx + cos(a) * L, ed.sym.cy + sin(a) * L); c.drawLine(s[0], s[1], e[0], e[1], p) }
            handle(c, ed.sym.cx, ed.sym.cy, drag == 90) }
        over?.draw(c, m, scale); ed.ruler?.let { r -> if (r.on || ed.tool.id == "ruler") drawRuler(c, r) }
        ed.flo?.let { if (ed.mesh != null) { val ms = ed.mesh!!; p.style = Paint.Style.STROKE; p.strokeWidth = dp(1).toFloat(); p.color = Th.p.accent; val n = ed.meshN; for (j in 0 until n) for (i in 0 until n) { val a = scr(ms[(j * n + i) * 2], ms[(j * n + i) * 2 + 1]); if (i < n - 1) { val b = scr(ms[(j * n + i + 1) * 2], ms[(j * n + i + 1) * 2 + 1]); c.drawLine(a[0], a[1], b[0], b[1], p) }; if (j < n - 1) { val b = scr(ms[((j + 1) * n + i) * 2], ms[((j + 1) * n + i) * 2 + 1]); c.drawLine(a[0], a[1], b[0], b[1], p) } }; for (i in 0 until n * n) handle(c, ms[i * 2], ms[i * 2 + 1], drag == i) }
            else { val q = ed.quad; sp.reset(); for (i in 0..3) { val a = scr(q[i * 2], q[i * 2 + 1]); if (i == 0) sp.moveTo(a[0], a[1]) else sp.lineTo(a[0], a[1]) }; sp.close(); dash(c, sp); if (ed.tool.id == "move" && ed.subOf() > 0) { for (i in 0..3) handle(c, q[i * 2], q[i * 2 + 1], drag == i); if (ed.subOf() == 1) { for (i in 0..3) { val j = (i + 1) % 4; handle(c, (q[i * 2] + q[j * 2]) / 2, (q[i * 2 + 1] + q[j * 2 + 1]) / 2, drag == 4 + i) }; val h = rotH(); handle(c, h[0], h[1], drag == 8) } } } }
        crop?.let { r -> val a = Path(); a.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW); val b = Path(); b.addRect(minOf(r[0], r[2]), minOf(r[1], r[3]), maxOf(r[0], r[2]), maxOf(r[1], r[3]), Path.Direction.CCW); b.transform(m); a.addPath(b); a.fillType = Path.FillType.EVEN_ODD; p.style = Paint.Style.FILL; p.color = 0x88000000.toInt(); c.drawPath(a, p); dash(c, b); p.strokeWidth = dp(1).toFloat(); p.color = 0x88ffffff.toInt(); for (k in 1..2) { val x = r[0] + (r[2] - r[0]) * k / 3; var s = scr(x, r[1]); var e = scr(x, r[3]); c.drawLine(s[0], s[1], e[0], e[1], p); val y = r[1] + (r[3] - r[1]) * k / 3; s = scr(r[0], y); e = scr(r[2], y); c.drawLine(s[0], s[1], e[0], e[1], p) }; for (i in 0..7) { val h = cropH(r, i); handle(c, h[0], h[1], drag == i) } }
        if (shape.size >= 2) { sp.reset(); for (i in shape.indices step 2) { val a = scr(shape[i], shape[i + 1]); if (i == 0) sp.moveTo(a[0], a[1]) else sp.lineTo(a[0], a[1]) }; if (shapeClosed) sp.close(); dash(c, sp) }
        ed.cloneFrom?.let { if (ed.tool.brush && ed.brush.eng == Eng.CLONE) { val a = scr(it[0], it[1]); p.color = Th.p.accent; p.style = Paint.Style.STROKE; p.strokeWidth = dp(2).toFloat(); c.drawCircle(a[0], a[1], dp(9).toFloat(), p); c.drawLine(a[0] - dp(14), a[1], a[0] + dp(14), a[1], p); c.drawLine(a[0], a[1] - dp(14), a[0], a[1] + dp(14), p) } }
        // corda do estabilizador
        if (drawing) ed.rope?.let { r -> val a = scr(r[0], r[1]); val b = scr(r[2], r[3]); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1) * 1.5f; p.color = Th.p.accent; c.drawLine(a[0], a[1], b[0], b[1], p); c.drawCircle(b[0], b[1], dp(3).toFloat(), p) }
        if (ed.tool.brush && (hovering || drawing || sizing)) { val r = maxOf(dp(2).toFloat(), ed.brush[P.SIZE] * shown / 2); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1) * 1.6f; p.color = 0xbbffffff.toInt(); c.drawCircle(hx, hy, r, p); p.strokeWidth = dp(1) * .8f; p.color = 0xcc000000.toInt(); c.drawCircle(hx, hy, r, p) }
        if (picking) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(12).toFloat(); p.color = ed.fg; c.drawCircle(hx, hy - dp(56), dp(26).toFloat(), p); p.strokeWidth = dp(1).toFloat(); p.color = 0x99000000.toInt(); c.drawCircle(hx, hy - dp(56), dp(33).toFloat(), p); c.drawCircle(hx, hy - dp(56), dp(19).toFloat(), p) }
    }
    private fun drawRuler(c: Canvas, r: Ruler) {
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(1) * 1.2f; p.color = 0xcc7a4bd0.toInt(); val q = r.p; val L = (ed.w + ed.h) * 1.5f
        fun ln(x: Float, y: Float, dx: Float, dy: Float) { val l = hypot(dx, dy); if (l < .01f) return; val a = scr(x - dx / l * L, y - dy / l * L); val b = scr(x + dx / l * L, y + dy / l * L); c.drawLine(a[0], a[1], b[0], b[1], p) }
        fun ray(x: Float, y: Float, a: Float) { val s = scr(x, y); val e = scr(x + cos(a) * L, y + sin(a) * L); c.drawLine(s[0], s[1], e[0], e[1], p) }
        when (r.type) { 0 -> ln(q[0], q[1], q[2] - q[0], q[3] - q[1]); 1 -> { val dx = q[2] - q[0]; val dy = q[3] - q[1]; val l = maxOf(.01f, hypot(dx, dy)); for (k in -8..8) { p.alpha = if (k == 0) 220 else 90; ln(q[0] - dy / l * k * ed.w / 10, q[1] + dx / l * k * ed.w / 10, dx, dy) } }
            3 -> for (k in 1..8) { val s = scr(q[0], q[1]); c.drawCircle(s[0], s[1], k * ed.w * scale / 14, p) }
            4 -> { sp.reset(); sp.addOval(q[0] - abs(q[2] - q[0]), q[1] - abs(q[3] - q[1]), q[0] + abs(q[2] - q[0]), q[1] + abs(q[3] - q[1]), Path.Direction.CW); sp.transform(m); c.drawPath(sp, p) }
            else -> { p.alpha = 90; for (i in q.indices step 2) for (k in 0 until 24) ray(q[i], q[i + 1], k * PI.toFloat() / 12); if (q.size >= 4) { p.alpha = 220; ln(q[0], q[1], q[2] - q[0], q[3] - q[1]) } } }
        if (ed.tool.id == "ruler") for (i in q.indices step 2) handle(c, q[i], q[i + 1], drag == i)
    }

    /* ---------- entrada ---------- */
    private var drawing = false; private var hovering = false; private var picking = false; private var hx = 0f; private var hy = 0f; private var pid = -1
    private var nav = false; private var navN = 0; private var maxN = 0; private var downT = 0L; private var navMoved = 0f; private var px = 0f; private var py = 0f; private var pd = 0f; private var pa = 0f; private var finger1 = false; private var strokeLen = 0f; private var rotAcc = 0f; private var rotOn = false
    private var shape = FloatArray(0); private var shapeClosed = false; private var polyPts = ArrayList<Float>(); private var drag = -1; private var sx = 0f; private var sy = 0f; private var lx = 0f; private var ly = 0f; private var q0 = FloatArray(8)
    private val longPress = Runnable { if (finger1 && strokeLen < dp(8) && !guard.near(android.os.SystemClock.uptimeMillis())) { if (drawing) { ed.cancel(); drawing = false }; if (ed.tool.brush && ed.brush.eng == Eng.CLONE) { ed.cloneFrom = doc(hx, hy).clone(); ed.onMsg("Origem do clone definida"); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) } else { fg0 = ed.fg; tr0 = ed.transparent; picking = true; nav = false; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); pickAt(hx, hy) }; invalidate() } }
    private fun pickAt(x: Float, y: Float) { val d = doc(x, y); ed.pick(d[0].toInt(), d[1].toInt(), ed.tool.id == "pick" && ed.subOf() == 1) }
    private val ticker = object : Choreographer.FrameCallback { override fun doFrame(t: Long) { if (!drawing) return; if (ed.needTick) ed.tick(); invalidate(); Choreographer.getInstance().postFrameCallback(this) } }
    private fun isPen(e: MotionEvent, i: Int): Boolean { val t = e.getToolType(i); return t == MotionEvent.TOOL_TYPE_STYLUS || t == MotionEvent.TOOL_TYPE_ERASER || t == MotionEvent.TOOL_TYPE_MOUSE || e.isFromSource(InputDevice.SOURCE_STYLUS) && (t == MotionEvent.TOOL_TYPE_UNKNOWN || !e.isFromSource(InputDevice.SOURCE_TOUCHSCREEN)) }   // telas com caneta marcam também os dedos como "stylus": nesse caso vale o tipo do toque
    /** Dedo não tem pressão real em quase nenhum aparelho: usa 1 constante. Mouse/mesa sem dado de pressão também. */
    private var pmin = 1f; private var pmaxSeen = 0f; private var pressDev = false
    private fun press(raw: Float, pen: Boolean, mouse: Boolean): Float { if (!pen) return .75f; if (mouse && (raw == 1f || raw == 0f) && !pressDev) return 1f; if (raw != 1f && raw != 0f) pressDev = true; return ed.pen.map(raw / devMax) }
    private var devMax = 1f; private var devId = -1
    private fun dev(e: MotionEvent) { if (e.deviceId != devId) { devId = e.deviceId; pressDev = false; devMax = e.device?.getMotionRange(MotionEvent.AXIS_PRESSURE, e.source)?.max?.takeIf { it > 0f && it.isFinite() } ?: 1f } }

    // firmeza do sensor e proteção contra a palma
    private val steady = Steady(); private val guard = PalmGuard(); private var mute = 0; private var bad = false; private var fg0 = 0; private var tr0 = false; private var raw = FloatArray(5); private var rawT = 0L   // mute: 1 = um dedo com a caneta perto, 2 = palma
    private val mm: Float by lazy { val d = resources.displayMetrics; 25.4f / (if (d.xdpi > d.densityDpi * .5f && d.xdpi < d.densityDpi * 2f) d.xdpi else d.densityDpi.toFloat()) }
    private fun wide(e: MotionEvent, i: Int) = e.getToolType(i) == PALM || guard.wide(e.getTouchMajor(i) * mm)
    private fun voided(e: MotionEvent) = android.os.Build.VERSION.SDK_INT >= 33 && e.flags and MotionEvent.FLAG_CANCELED != 0
    /** O gesto não valia: apaga o risco, devolve a cor e põe a tela onde estava. */
    private fun abandon(t: Long) {
        removeCallbacks(longPress); if (drawing) { drawing = false; ed.cancel() }; if (picking) ed.unpick(fg0, tr0)
        if (nav && finger1 && abs(ln(scale / v0s)) < .12f && (t - downT < 700 || hypot(ox - v0x, oy - v0y) < dp(80))) { ox = v0x; oy = v0y; scale = v0s; rot = v0r; upd() }
        vt?.recycle(); vt = null; nav = false; picking = false; sizing = false; drag = -1; if (polyPts.isEmpty()) shape = FloatArray(0); invalidate()
    }

    fun cursor() = if (hx == 0f && hy == 0f) floatArrayOf(mx0, my0) else floatArrayOf(hx + (tone?.shift?.x ?: 0f), hy + (tone?.shift?.y ?: 0f))
    /** Ação em curso: apertar um botão agora só vale ao terminar o traço. */
    val busy get() = drawing || drag != -1 || picking || sizing || shape.isNotEmpty() && polyPts.isEmpty()
    private var sizing = false; private var size0 = 0f; private var sizeX = 0f; private var sizeY = 0f; var onSize: () -> Unit = {}
    override fun onHoverEvent(e: MotionEvent): Boolean { if (isPen(e, 0)) ed.penKeys.motion(PenSig.of(e), e.eventTime, busy); if (isPen(e, 0) && e.getToolType(0) != MotionEvent.TOOL_TYPE_MOUSE) guard.hover(e.actionMasked != MotionEvent.ACTION_HOVER_EXIT, e.eventTime); when (e.actionMasked) { MotionEvent.ACTION_HOVER_EXIT -> hovering = false; else -> { hovering = true; hx = e.x; hy = e.y } }; invalidate(); return true }
    override fun onGenericMotionEvent(e: MotionEvent): Boolean { if (e.actionMasked == MotionEvent.ACTION_BUTTON_PRESS || e.actionMasked == MotionEvent.ACTION_BUTTON_RELEASE) { if (isPen(e, 0)) ed.penKeys.motion(PenSig.of(e), e.eventTime, busy); return true }; if (e.actionMasked == MotionEvent.ACTION_SCROLL) { val s = e.getAxisValue(MotionEvent.AXIS_VSCROLL); val k = if (s > 0) 1.15f else 1 / 1.15f; scale = (scale * k).coerceIn(low, top); ox = e.x + (ox - e.x) * k; oy = e.y + (oy - e.y) * k; upd(); return true }; return super.onGenericMotionEvent(e) }

    @Suppress("ClickableViewAccessibility")
    /* Toque com 2, 3 ou 4 dedos ao mesmo tempo: conta o quanto cada dedo saiu do lugar, sem somar o tremor, e devolve a vista à posição de antes. */
    private val tap0 = FloatArray(20); private var tapSpread = 0f; private var v0x = 0f; private var v0y = 0f; private var v0s = 1f; private var v0r = 0f
    /* A tela só anda depois que um dedo arrasta de verdade. Antes disso, o escorregão de um toque não mexe em nada. */
    private var moving = false; private var hold = 0f
    /* Quanto a distância entre os dois primeiros dedos mudou: isso é pinça, não toque. */
    private var pinch = 0f; private var pin0 = 0f; private var pinA = -1; private var pinB = -1
    private fun squeeze(e: MotionEvent) { if (e.pointerCount < 2) return; val a = e.getPointerId(0); val b = e.getPointerId(1); val d = hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0)); if (pinA < 0) { pinA = a; pinB = b; pin0 = d } else if (a == pinA && b == pinB) pinch = maxOf(pinch, abs(d - pin0)) }
    private fun anchor() { tap0.fill(Float.NaN); hold = 0f; moving = false }
    private fun isTap(ms: Long) = maxN > 1 && !bad && pinch < dp(16) && (ms < 500 && tapSpread < dp(18) || ms < 280 && tapSpread < dp(30))
    private fun spread(e: MotionEvent) { squeeze(e); for (i in 0 until e.pointerCount) { val k = e.getPointerId(i) * 2; if (k > 18) continue; if (tap0[k].isNaN()) { tap0[k] = e.getX(i); tap0[k + 1] = e.getY(i) } else { val d = hypot(e.getX(i) - tap0[k], e.getY(i) - tap0[k + 1]); hold = maxOf(hold, d); tapSpread = maxOf(tapSpread, d) } } }
    /** Desenho travado: na pausa entre poses e enquanto se observa a referência. O traço em andamento termina onde está. */
    var locked = false; private set
    fun lock(on: Boolean) { if (on && !locked) { removeCallbacks(longPress); if (drawing) { drawing = false; ed.end() }; abandon(SystemClock.uptimeMillis()); pid = -1 }; locked = on }
    override fun onTouchEvent(e: MotionEvent): Boolean { if (locked) return true; if (over?.touch(e, inv, scale, !isPen(e, 0) && ed.palmGuard && (wide(e, 0) || guard.near(e.eventTime))) == true) return true
        val pen = isPen(e, e.actionIndex); val a = e.actionMasked
        if (a != MotionEvent.ACTION_DOWN) { if (e.deviceId != devId) return true }       // resto de um gesto que a caneta já substituiu
        else { if (!pen && pid >= 0 && !finger1 && e.deviceId != devId) return true; if (pid >= 0 || nav || picking) abandon(e.eventTime) }     // com a caneta riscando, a mão não interrompe
        if (pen && !ed.sawPen && e.getToolType(e.actionIndex) != MotionEvent.TOOL_TYPE_MOUSE) { ed.sawPen = true; ed.savePrefs() }
        if (pen && !finger1 || pen && a == MotionEvent.ACTION_DOWN) { ed.penKeys.motion(PenSig.of(e), e.eventTime, busy); if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) post { if (!busy) ed.penKeys.flush() } }
        when (a) {
            MotionEvent.ACTION_DOWN -> {
                guard.on = ed.palmGuard; mute = if (pen) 0 else if (wide(e, 0)) (if (guard.on) 2 else 0) else if (guard.near(e.eventTime) || guard.justLifted(e.eventTime)) 1 else 0; bad = false; pinch = 0f; pinA = -1
                if (mute == 0) onDown(); parent.requestDisallowInterceptTouchEvent(true); if (android.os.Build.VERSION.SDK_INT >= 26) requestUnbufferedDispatch(e)
                cam.stop(); fling = 0; vt?.recycle(); vt = null; dev(e); hovering = false; downT = e.eventTime; maxN = 1; navMoved = 0f; tapSpread = 0f; v0x = ox; v0y = oy; v0s = scale; v0r = rot; anchor(); moving = pen; if (!pen) spread(e); strokeLen = 0f; hx = e.x; hy = e.y; px = e.x; py = e.y; finger1 = !pen; pid = e.getPointerId(0); picking = false; nav = false
                if (pen) { penDown(e, 0); return true }; if (mute > 0) return true
                val can = ed.fingerDraw == 1 || (ed.fingerDraw == 0 && !ed.sawPen)
                if (can || !(ed.tool.brush)) down(e, false) else { nav = true; startNav(e) }
                if (ed.tool.brush || ed.tool.id == "hand") postDelayed(longPress, 480)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (!finger1 && !(pen && pid < 0)) return true     // palma enquanto a caneta desenha
                val j = e.actionIndex
                if (pen) { abandon(e.eventTime); mute = 0; finger1 = false; pid = e.getPointerId(j); strokeLen = 0f; hx = e.getX(j); hy = e.getY(j); penDown(e, j); return true }     // a palma chegou antes da caneta: quem manda é a caneta
                val pal = wide(e, j); val used = guard.recent(e.eventTime); if (guard.on && mute < 2 && pal && used) { abandon(e.eventTime); mute = 2 }; if (mute == 2 && !pal && !used) mute = 1; if (pal && guard.on) bad = true; if (mute == 2) return true     // sem caneta por perto, dois dedos são sempre gesto
                if (mute == 1) { mute = 0; onDown() }     // dois dedos com a caneta no ar: é gesto da outra mão
                removeCallbacks(longPress); maxN = maxOf(maxN, e.pointerCount)
                if (moving) { if (nav && e.eventTime - downT < 150) { ox = v0x; oy = v0y; upd() }; anchor() }; spread(e)     // o outro dedo do mesmo toque chegou um pouco depois
                if (drawing) { drawing = false; if (strokeLen < dp(40)) ed.cancel() else ed.end() }
                if (drag != -1 || shape.isNotEmpty()) { drag = -1; if (polyPts.isEmpty()) shape = FloatArray(0) }
                picking = false; nav = true; startNav(e)
            }
            MotionEvent.ACTION_MOVE -> {
                if (mute > 0) return true
                if (guard.on && finger1 && !picking && strokeLen < dp(40) && e.eventTime - downT < 500 && !(e.pointerCount > 1 && (moving || !guard.recent(e.eventTime))) && (0 until e.pointerCount).any { wide(e, it) }) { abandon(e.eventTime); mute = 2; return true }     // a palma encosta aos poucos
                if (sizing) { ed.brush[P.SIZE] = size0 * exp((e.x - sizeX - (e.y - sizeY)) / dp(110)); onSize(); invalidate(); return true }
                if (picking) { hx = e.x; hy = e.y; pickAt(e.x, e.y); invalidate(); return true }
                if (nav) { spread(e); if (moving) navMove(e) else if (pinch >= dp(10) || hold >= dp(if (maxN > 1 && e.eventTime - downT < 500) 18 else 8)) { moving = true; removeCallbacks(longPress); startNav(e) }; return true }
                val i = e.findPointerIndex(pid); if (i < 0) return true
                strokeLen += hypot(e.getX(i) - hx, e.getY(i) - hy); hx = e.getX(i); hy = e.getY(i); if (strokeLen > dp(8)) removeCallbacks(longPress); drag(e, i)
            }
            MotionEvent.ACTION_POINTER_UP -> { val no = voided(e); bad = bad || no; if (nav) { startNav(e, e.actionIndex); if (moving && finger1) anchor() } else if (e.getPointerId(e.actionIndex) == pid) { if (pen) guard.lift(e.eventTime); if (sizing) { sizing = false; hx = sizeX; hy = sizeY } else if (picking) picking = false else if (no) abandon(e.eventTime) else up(e, e.actionIndex); pid = -1 } }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPress); if (pen) guard.lift(e.eventTime)
                if (mute > 0) mute = 0 else if (voided(e)) abandon(e.eventTime) else if (sizing) { sizing = false; hx = sizeX; hy = sizeY } else if (picking) picking = false else if (nav) { nav = false; if (isTap(e.eventTime - downT)) { ox = v0x; oy = v0y; scale = v0s; rot = v0r; upd(); if (maxN == 2) ed.undo() else if (maxN == 3) ed.redo() else if (maxN == 4) fit() } else if (moving) vt?.let { it.computeCurrentVelocity(1000); fvx = it.xVelocity; fvy = it.yVelocity; if (hypot(fvx, fvy) > dp(160) && e.eventTime - downT < 4000) { fling = 1; ft = 0L; Choreographer.getInstance().postFrameCallback(flinger) } } } else if (pid >= 0) up(e, 0)
                pid = -1; invalidate()
            }
            MotionEvent.ACTION_CANCEL -> { if (!finger1) guard.lift(e.eventTime); if (sizing) { ed.brush[P.SIZE] = size0; onSize() }; abandon(e.eventTime); mute = 0; pid = -1 }
        }
        return true
    }
    private fun startNav(e: MotionEvent, skip: Int = -1) { var x = 0f; var y = 0f; var n = 0; val ix = ArrayList<Int>(); for (i in 0 until e.pointerCount) if (i != skip) { x += e.getX(i); y += e.getY(i); n++; ix.add(i) }; if (n == 0) return; px = x / n; py = y / n; navN = n; if (n >= 2) { val a = ix[0]; val b = ix[1]; pd = hypot(e.getX(b) - e.getX(a), e.getY(b) - e.getY(a)); pa = atan2(e.getY(b) - e.getY(a), e.getX(b) - e.getX(a)) }; rotAcc = 0f; rotOn = false }
    private fun navMove(e: MotionEvent) {
        val n = e.pointerCount; if (n != navN) { startNav(e); return }; var x = 0f; var y = 0f; for (i in 0 until n) { x += e.getX(i); y += e.getY(i) }; x /= n; y /= n; navMoved += hypot(x - px, y - py); if (navMoved > dp(8)) removeCallbacks(longPress)
        ox += x - px; oy += y - py; val v0 = vt ?: VelocityTracker.obtain().also { vt = it }; val ev = MotionEvent.obtain(e.downTime, e.eventTime, MotionEvent.ACTION_MOVE, x, y, 0); v0.addMovement(ev); ev.recycle()
        if (n >= 2) { val d = hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0)); val a = atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0)); if (pd > 1) { val k = (d / pd).coerceIn(.5f, 2f); navMoved += abs(d - pd); val s = (scale * k).coerceIn(low, top); val kk = s / scale; scale = s; ox = x + (ox - x) * kk; oy = y + (oy - y) * kk }
            var da = ((a - pa) * 180 / PI).toFloat(); if (da > 180) da -= 360; if (da < -180) da += 360; rotAcc += da; if (abs(rotAcc) > 12 && !rotOn) rotOn = true; if (rotOn) turn(da, x, y); pd = d; pa = a }
        px = x; py = y; upd()
    }
    private fun turn(da: Float, x: Float, y: Float) { rot = (rot + da) % 360f; val r = da * PI.toFloat() / 180; val dx = ox - x; val dy = oy - y; ox = x + dx * cos(r) - dy * sin(r); oy = y + dx * sin(r) + dy * cos(r) }

    private fun rotH(): FloatArray { val q = ed.quad; val mx = (q[0] + q[2]) / 2; val my = (q[1] + q[3]) / 2; val cx = (q[0] + q[4]) / 2; val cy = (q[1] + q[5]) / 2; val l = maxOf(.01f, hypot(mx - cx, my - cy)); val k = d2(dp(36).toFloat()); return floatArrayOf(mx + (mx - cx) / l * k, my + (my - cy) / l * k) }
    private fun cropH(r: FloatArray, i: Int): FloatArray { val cx = (r[0] + r[2]) / 2; val cy = (r[1] + r[3]) / 2; return when (i) { 0 -> floatArrayOf(r[0], r[1]); 1 -> floatArrayOf(r[2], r[1]); 2 -> floatArrayOf(r[2], r[3]); 3 -> floatArrayOf(r[0], r[3]); 4 -> floatArrayOf(cx, r[1]); 5 -> floatArrayOf(r[2], cy); 6 -> floatArrayOf(cx, r[3]); else -> floatArrayOf(r[0], cy) } }
    private fun near(x: Float, y: Float, a: Float, b: Float) = hypot(x - a, y - b) < d2(dp(24).toFloat())
    private fun inQuad(x: Float, y: Float): Boolean { val q = ed.quad; var c = false; var j = 3; for (i in 0..3) { if ((q[i * 2 + 1] > y) != (q[j * 2 + 1] > y) && x < (q[j * 2] - q[i * 2]) * (y - q[i * 2 + 1]) / (q[j * 2 + 1] - q[i * 2 + 1]) + q[i * 2]) c = !c; j = i }; return c }

    /** Direção da caneta no desenho, descontando giro e espelho da tela. */
    private fun penDir(o: Float) = (o - rot * PI.toFloat() / 180).let { if (mirror) -it else it }
    private fun penDown(e: MotionEvent, i: Int) { ed.penKeys.stroke(); if (ed.penKeys.holding(PenKeys.SIZE)) { sizing = true; size0 = ed.brush[P.SIZE]; sizeX = e.getX(i); sizeY = e.getY(i); invalidate() } else down(e, false, i) }
    private fun down(e: MotionEvent, erase: Boolean, i: Int = 0) {
        val d = doc(e.getX(i), e.getY(i)); val x = d[0]; val y = d[1]; sx = x; sy = y; lx = x; ly = y; drag = -1
        if (ed.sym.on && near(x, y, ed.sym.cx, ed.sym.cy) && (ed.tool.id == "ruler" || ed.tool.id == "hand")) { drag = 90; return }
        if (ed.tool.brush) {
            val pen = isPen(e, i); val mouse = e.getToolType(i) == MotionEvent.TOOL_TYPE_MOUSE; val r = guideOrRuler; if (r != null && r.on) r.begin(x, y)
            val p0 = e.getPressure(i); val tl = e.getAxisValue(MotionEvent.AXIS_TILT, i); val o = e.getOrientation(i); steady.level = ed.steady; steady.start(e.getX(i) * mm, e.getY(i) * mm, p0, tl, o, e.eventTime); keep(e.getX(i), e.getY(i), p0, tl, o, e.eventTime)
            val pr = press(p0, pen, mouse); onPressure(p0 / devMax, pr); drawing = true; ed.begin(x, y, pr, tl, erase, penDir(o), e.eventTime); Choreographer.getInstance().postFrameCallback(ticker); return
        }
        when (ed.tool.id) {
            "move" -> if (ed.flo == null) { val s = ed.subOf(); ed.lift { val f = ed.flo!!; ed.quad = floatArrayOf(f.x.toFloat(), f.y.toFloat(), (f.x + f.w).toFloat(), f.y.toFloat(), (f.x + f.w).toFloat(), (f.y + f.h).toFloat(), f.x.toFloat(), (f.y + f.h).toFloat()); if (s == 3) makeMesh(); q0 = ed.quad.clone(); if (s == 0) { drag = 50; moveQuad(lx - sx, ly - sy); if (pid == -1) { drag = -1; ed.commitFloat() } }; invalidate() } } else grab(x, y)
            "crop" -> { val r = crop ?: floatArrayOf(0f, 0f, ed.w.toFloat(), ed.h.toFloat()).also { crop = it; onCrop() }; drag = (0..7).firstOrNull { val h = cropH(r, it); near(x, y, h[0], h[1]) } ?: if (x > r[0] && x < r[2] && y > r[1] && y < r[3]) 20 else -1 }
            "ruler" -> { val r = ed.ruler; if (r != null) drag = (r.p.indices step 2).firstOrNull { near(x, y, r.p[it], r.p[it + 1]) } ?: -1 }
            "pick" -> { fg0 = ed.fg; tr0 = ed.transparent; picking = true; pickAt(e.getX(i), e.getY(i)) }
            "hand" -> { px = e.getX(i); py = e.getY(i); if (ed.subOf() == 0) { nav = true; startNav(e) } }
        }
        invalidate()
    }
    fun makeMesh() { val n = ed.meshN; val q = ed.quad; ed.mesh = FloatArray(n * n * 2) { val i = it / 2; val u = (i % n) / (n - 1f); val v = (i / n) / (n - 1f); val k = it % 2; (q[k] * (1 - u) + q[2 + k] * u) * (1 - v) + (q[6 + k] * (1 - u) + q[4 + k] * u) * v } }
    private fun grab(x: Float, y: Float) {
        q0 = (ed.mesh ?: ed.quad).clone(); val ms = ed.mesh
        if (ms != null) { drag = (0 until ed.meshN * ed.meshN).firstOrNull { near(x, y, ms[it * 2], ms[it * 2 + 1]) } ?: 50; return }
        val q = ed.quad; val s = ed.subOf()
        if (s > 0) { for (i in 0..3) if (near(x, y, q[i * 2], q[i * 2 + 1])) { drag = i; return }; if (s == 1) { for (i in 0..3) { val j = (i + 1) % 4; if (near(x, y, (q[i * 2] + q[j * 2]) / 2, (q[i * 2 + 1] + q[j * 2 + 1]) / 2)) { drag = 4 + i; return } }; val h = rotH(); if (near(x, y, h[0], h[1])) { drag = 8; return } } }
        drag = if (s == 1 && !inQuad(x, y)) 8 else 50
    }
    private fun moveQuad(dx: Float, dy: Float) { val t = ed.mesh ?: ed.quad; for (i in t.indices) t[i] = q0[i] + round(if (i % 2 == 0) dx else dy) }

    private fun keep(x: Float, y: Float, p: Float, t: Float, o: Float, tm: Long) { raw[0] = x; raw[1] = y; raw[2] = p; raw[3] = t; raw[4] = o; rawT = tm }
    /** Leva uma amostra (em pontos da tela) ao pincel, passando pela régua. */
    private fun paint(x: Float, y: Float, p: Float, t: Float, o: Float, tm: Long, pen: Boolean, mouse: Boolean) { val r = guideOrRuler; val d = doc(x, y); var a = d[0]; var b = d[1]; if (r != null && r.on) { val q = r.snap(a, b) ?: return; a = q[0]; b = q[1] }; ed.move(a, b, press(p, pen, mouse), t, penDir(o), tm) }
    private fun drag(e: MotionEvent, i: Int) {
        if (drawing) {
            // todas as amostras intermediárias da caneta, na ordem, com a pressão de cada uma
            val pen = isPen(e, i); val mouse = e.getToolType(i) == MotionEvent.TOOL_TYPE_MOUSE
            fun s(x: Float, y: Float, p: Float, t: Float, o: Float, tm: Long) { keep(x, y, p, t, o, tm); steady.add(x * mm, y * mm, p, t, o, tm); paint(steady.x / mm, steady.y / mm, steady.p, steady.tilt, steady.ori, tm, pen, mouse) }
            for (k in 0 until e.historySize) s(e.getHistoricalX(i, k), e.getHistoricalY(i, k), e.getHistoricalPressure(i, k), e.getHistoricalAxisValue(MotionEvent.AXIS_TILT, i, k), e.getHistoricalOrientation(i, k), e.getHistoricalEventTime(k))
            s(e.getX(i), e.getY(i), e.getPressure(i), e.getAxisValue(MotionEvent.AXIS_TILT, i), e.getOrientation(i), e.eventTime); onPressure(e.getPressure(i) / devMax, press(e.getPressure(i), pen, mouse)); ed.pump(); return
        }
        val d = doc(e.getX(i), e.getY(i)); val x = d[0]; val y = d[1]
        if (drag == 90) { ed.sym.cx = x; ed.sym.cy = y; invalidate(); return }
        when (ed.tool.id) {
            "move" -> if (ed.flo != null) {
                val q = ed.quad; val ms = ed.mesh
                if (ms != null && drag in 0..49) { ms[drag * 2] = x; ms[drag * 2 + 1] = y }
                else if (drag == 50) moveQuad(x - sx, y - sy)
                else if (ed.subOf() == 2 && drag in 0..3) { q[drag * 2] = x; q[drag * 2 + 1] = y }
                else if (drag == 8) { val cx = (q0[0] + q0[4]) / 2; val cy = (q0[1] + q0[5]) / 2; var a = atan2(y - cy, x - cx) - atan2(sy - cy, sx - cx); val st = (PI / 12).toFloat(); if (abs(a - round(a / st) * st) < .02f) a = round(a / st) * st; for (k in 0..3) { val ux = q0[k * 2] - cx; val uy = q0[k * 2 + 1] - cy; q[k * 2] = cx + ux * cos(a) - uy * sin(a); q[k * 2 + 1] = cy + ux * sin(a) + uy * cos(a) } }
                else if (drag in 0..3) { val o = (drag + 2) % 4; val ax = q0[o * 2]; val ay = q0[o * 2 + 1]; val vx = q0[drag * 2] - ax; val vy = q0[drag * 2 + 1] - ay; val k = ((x - ax) * vx + (y - ay) * vy) / maxOf(.01f, vx * vx + vy * vy); for (j in 0..3) { q[j * 2] = ax + (q0[j * 2] - ax) * k; q[j * 2 + 1] = ay + (q0[j * 2 + 1] - ay) * k } }
                else if (drag in 4..7) { val s = drag - 4; val t = (s + 1) % 4; val nx = q0[s * 2] - q0[((s + 3) % 4) * 2]; val ny = q0[s * 2 + 1] - q0[((s + 3) % 4) * 2 + 1]; val l = maxOf(.01f, nx * nx + ny * ny); val k = ((x - sx) * nx + (y - sy) * ny) / l; for (j in listOf(s, t)) { q[j * 2] = q0[j * 2] + nx * k; q[j * 2 + 1] = q0[j * 2 + 1] + ny * k } }
            }
            "crop" -> crop?.let { r -> if (drag == 20) { r[0] += x - lx; r[2] += x - lx; r[1] += y - ly; r[3] += y - ly } else { if (drag == 0 || drag == 3 || drag == 7) r[0] = minOf(x, r[2] - 4); if (drag == 1 || drag == 2 || drag == 5) r[2] = maxOf(x, r[0] + 4); if (drag == 0 || drag == 1 || drag == 4) r[1] = minOf(y, r[3] - 4); if (drag == 2 || drag == 3 || drag == 6) r[3] = maxOf(y, r[1] + 4) }; onCrop() }
            "ruler" -> ed.ruler?.let { if (drag >= 0) { it.p[drag] = x; it.p[drag + 1] = y } }
            "hand" -> { val cx = width / 2f; val cy = height / 2f; if (ed.subOf() == 1) turn(((atan2(e.getY(i) - cy, e.getX(i) - cx) - atan2(py - cy, px - cx)) * 180 / PI).toFloat(), cx, cy) else { val k = exp((py - e.getY(i)) / dp(160)); val s = (scale * k).coerceIn(low, top); ox = cx + (ox - cx) * s / scale; oy = cy + (oy - cy) * s / scale; scale = s }; px = e.getX(i); py = e.getY(i); upd() }
            "select" -> when (ed.subOf()) { 0 -> rectS(x, y); 1 -> ellS(x, y); 2 -> free(x, y) }
            "fill" -> if (ed.subOf() > 0) free(x, y)
            "grad" -> { shape = floatArrayOf(sx, sy, x, y); shapeClosed = false }
            "fig" -> fig(x, y)
            "balloon" -> if (ed.subOf() == 4) free(x, y) else rectS(x, y)
            "panel" -> if (ed.subOf() == 0) rectS(x, y)
            "vector" -> if (ed.subOf() < 2 && hypot(x - lx, y - ly) > ed.px("r")) { ed.vector(x, y); lx = x; ly = y; return }
        }
        if (ed.tool.id != "vector") { lx = x; ly = y }; invalidate()
    }
    private fun eq(x: Float, y: Float): FloatArray { if (ed.tool.id == "fig" && ed.opt("eq") == 1) { val s = maxOf(abs(x - sx), abs(y - sy)); return floatArrayOf(sx + s * sign(x - sx), sy + s * sign(y - sy)) }; return floatArrayOf(x, y) }
    private fun rectS(x: Float, y: Float) { val q = eq(x, y); shape = Raster.rect(sx, sy, q[0], q[1]); shapeClosed = true }
    private fun ellS(x: Float, y: Float) { val q = eq(x, y); shape = Raster.ellipse((sx + q[0]) / 2, (sy + q[1]) / 2, abs(q[0] - sx) / 2, abs(q[1] - sy) / 2); shapeClosed = true }
    private fun free(x: Float, y: Float) { shape = if (shape.isEmpty()) floatArrayOf(sx, sy, x, y) else shape + floatArrayOf(x, y); shapeClosed = true }
    private var bend: FloatArray? = null
    private fun fig(x: Float, y: Float) { when (ed.subOf()) { 0 -> { var ex = x; var ey = y; if (ed.opt("eq") == 1) { val st = (PI / 12).toFloat(); val a = round(atan2(y - sy, x - sx) / st) * st; val l = hypot(x - sx, y - sy); ex = sx + cos(a) * l; ey = sy + sin(a) * l }; shape = floatArrayOf(sx, sy, ex, ey); shapeClosed = false }
        1 -> { val b = bend; if (b == null) shape = floatArrayOf(sx, sy, x, y) else shape = curve(b, x, y); shapeClosed = false }
        2 -> rectS(x, y); 3 -> { val q = eq(x, y); shape = Raster.roundRect(sx, sy, q[0], q[1], ed.px("round").toFloat()); shapeClosed = true }; 4 -> ellS(x, y)
        5 -> { shape = Raster.ngon(sx, sy, hypot(x - sx, y - sy), ed.opt("n"), atan2(y - sy, x - sx)); shapeClosed = true }; 6 -> { shape = Raster.ngon(sx, sy, hypot(x - sx, y - sy), ed.opt("n"), atan2(y - sy, x - sx), .45f); shapeClosed = true } } }
    private fun curve(b: FloatArray, x: Float, y: Float): FloatArray { val cx = 2 * x - (b[0] + b[2]) / 2; val cy = 2 * y - (b[1] + b[3]) / 2; return FloatArray(82) { val t = it / 2 / 40f; val u = 1 - t; if (it % 2 == 0) u * u * b[0] + 2 * u * t * cx + t * t * b[2] else u * u * b[1] + 2 * u * t * cy + t * t * b[3] } }

    private fun up(e: MotionEvent, i: Int) {
        if (drawing) { drawing = false; if (steady.level > 0) paint(raw[0], raw[1], raw[2], raw[3], raw[4], rawT, isPen(e, i), e.getToolType(i) == MotionEvent.TOOL_TYPE_MOUSE)     // a linha termina exatamente onde a caneta saiu
            if (e.actionMasked != MotionEvent.ACTION_CANCEL) ed.end(); invalidate(); return }
        val s = shape; shape = FloatArray(0); val d = doc(e.getX(i), e.getY(i)); val x = d[0]; val y = d[1]; val tap = hypot(x - sx, y - sy) < d2(dp(5).toFloat())
        val big = s.size >= 4 && !tap
        when (ed.tool.id) {
            "move" -> { drag = -1; pid = -1; if (ed.flo != null && ed.subOf() == 0) ed.commitFloat() }
            "select" -> if (ed.subOf() == 3) poly(x, y, s) else if (big) ed.selPoly(s) else if (tap && ed.hasSel && ed.opt("op") == 0) ed.op("Desfazer seleção") { it.sel = null }
            "wand" -> ed.wand(x.toInt(), y.toInt())
            "fill" -> if (ed.subOf() == 0) ed.fillAt(x.toInt(), y.toInt()) else if (big || s.size > 8) ed.fillLasso(s, ed.subOf() == 1)
            "grad" -> if (big) ed.gradient(s[0], s[1], s[2], s[3])
            "fig" -> when (ed.subOf()) { 7 -> poly(x, y, s); 1 -> if (bend == null) { if (big) { bend = s; shape = s; ed.onMsg("Arraste para curvar") } } else { ed.figure(if (s.size > 4) s else bend!!, false, 0); bend = null }; else -> if (big) ed.figure(s, ed.subOf() > 1, ed.opt("fill")) }
            "text" -> onText(x, y)
            "balloon" -> if (big || s.size > 12) makeBalloon(s)
            "panel" -> if (ed.subOf() == 1) poly(x, y, s) else if (big) ed.panel(s, ed.px("th"))
            "vector" -> if (tap) ed.vector(x, y)
        }
        drag = -1; invalidate()
    }
    /** Polígonos por toques: fecha ao tocar no primeiro ponto. */
    private fun poly(x: Float, y: Float, keep: FloatArray) {
        val open = ed.tool.id == "fig"
        if (polyPts.size >= 4) { val n = polyPts.size; val first = near(x, y, polyPts[0], polyPts[1]) && n >= 6; val lastP = near(x, y, polyPts[n - 2], polyPts[n - 1])
            if (first || lastP) { val a = polyPts.toFloatArray(); polyPts.clear(); shape = FloatArray(0); when (ed.tool.id) { "select" -> if (n >= 6) ed.selPoly(a); "panel" -> if (n >= 6) ed.panel(a, ed.px("th")); else -> ed.figure(a, first, ed.opt("fill")) }; return } }
        polyPts.add(x); polyPts.add(y); shape = polyPts.toFloatArray(); shapeClosed = !open; if (polyPts.size == 2) ed.onMsg("Toque os pontos; toque no último para terminar" + if (open) " ou no primeiro para fechar" else "")
    }
    fun resetShape() { polyPts.clear(); shape = FloatArray(0); bend = null; crop = null; if (ed.tool.id == "crop") crop = floatArrayOf(0f, 0f, ed.w.toFloat(), ed.h.toFloat()); invalidate() }
    private fun makeBalloon(s: FloatArray) {
        var x0 = 1e9f; var y0 = 1e9f; var x1 = -1e9f; var y1 = -1e9f; for (i in s.indices step 2) { x0 = minOf(x0, s[i]); x1 = maxOf(x1, s[i]); y0 = minOf(y0, s[i + 1]); y1 = maxOf(y1, s[i + 1]) }
        val cx = (x0 + x1) / 2; val cy = (y0 + y1) / 2; val rx = (x1 - x0) / 2; val ry = (y1 - y0) / 2; val o = ArrayList<FloatArray>(); val k = ed.subOf()
        when (k) { 0 -> o.add(Raster.ellipse(cx, cy, rx, ry)); 1 -> o.add(Raster.roundRect(x0, y0, x1, y1, minOf(rx, ry) * .5f)); 2 -> { o.add(Raster.ellipse(cx, cy, rx * .8f, ry * .8f)); val n = 11; for (i in 0 until n) { val a = i * 2 * PI.toFloat() / n; o.add(Raster.ellipse(cx + cos(a) * rx * .72f, cy + sin(a) * ry * .72f, rx * .28f, ry * .3f)) } }
            3 -> { val n = 18; o.add(FloatArray(n * 4) { val i = it / 2; val a = i * PI.toFloat() / n; val q = if (i % 2 == 0) 1f + (i * 7 % 5) * .05f else .72f; if (it % 2 == 0) cx + cos(a) * rx * q else cy + sin(a) * ry * q }) }; else -> o.add(s) }
        if (ed.opt("tail") == 1) { if (k == 2) { o.add(Raster.ellipse(cx - rx * .5f, y1 + ry * .18f, rx * .11f, ry * .13f)); o.add(Raster.ellipse(cx - rx * .68f, y1 + ry * .42f, rx * .06f, ry * .07f)) } else o.add(floatArrayOf(cx - rx * .35f, cy + ry * .55f, cx - rx * .02f, cy + ry * .6f, cx - rx * .55f, y1 + ry * .55f)) }
        ed.balloon(o, ed.px("th").toFloat())
    }
}
