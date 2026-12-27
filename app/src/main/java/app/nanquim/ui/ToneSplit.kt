package app.nanquim.ui

import android.app.Dialog
import android.graphics.*
import android.view.*
import android.widget.*
import app.nanquim.engine.*
import java.io.File
import kotlin.math.*

/** Blocos em tons da tela dividida e a miniatura para ler a luz. Preenchidos junto com os blocos coloridos, pelo thread de trabalho. */
class Twin {
    @Volatile var duo = false; @Volatile var spots = false; @Volatile var rev = 0; private set
    /** O que a tela pode mostrar: só aparece depois de preenchido por inteiro. */
    @Volatile var shown: Array<Bitmap>? = null; private set
    var gray: Array<Bitmap>? = null; private set; @Volatile var mini: Mini? = null; private set
    private var of: Array<Bitmap>? = null; var onFail: () -> Unit = {}
    /** Prepara para uma composição de r; devolve a tela inteira quando algo acabou de ser criado. */
    fun open(tl: Array<Bitmap>, w: Int, h: Int, v: Values?, r: IRect): IRect { var q = r
        if (v == null || !duo) { gray = null; shown = null; of = null }
        else if (of !== tl) { shown = null; gray = try { Array(tl.size) { Bitmap.createBitmap(tl[it].width, tl[it].height, Bitmap.Config.ARGB_8888).apply { setHasAlpha(false); setHasMipMap(true) } } } catch (e: OutOfMemoryError) { duo = false; onFail(); null }; of = if (gray == null) null else tl; q = IRect(0, 0, w, h) }
        if (v == null || !spots) mini = null else if (mini.let { it == null || it.dw != w || it.dh != h }) { mini = Mini(w, h); q = IRect(0, 0, w, h) }
        return q }
    fun close() { shown = gray; rev++ }
}

/** Tela dividida em cor e tons, com o guia de luz por cima. É só exibição: nada aqui chega às camadas, ao arquivo nem à exportação. */
class ToneSplit(private val a: EditorActivity, private val ed: Ed, private val cv: CanvasView, private val desk: StudyDesk) {
    companion object { const val WHOLE = 0; const val SPLIT = 1; const val SIDE = 2; val MODES = listOf("Tela toda", "Dividir a tela", "Lado a lado"); private const val AMBER = 0xffffc43d.toInt(); private const val INK = 0xff1d2613.toInt() }
    private val pr = ed.prefs; private fun dp(v: Int) = a.dp(v)
    var mode = pr.getInt("valView", SPLIT); private set
    /** flat = linha deitada; swap = tons primeiro. */
    private var flat = pr.getBoolean("valFlat", false); private var swap = pr.getBoolean("valSwap", false); private var cut = pr.getFloat("valCut", .5f); private var hold = pr.getFloat("valHold", .84f)
    private val dots get() = pr.getBoolean("valDots", mode != WHOLE); private val both get() = pr.getBoolean("valBoth", false)
    private var on = false
    init { ed.twin.onFail = { cv.post { mode = WHOLE; place(); a.hint("Falta memória para dividir a tela neste desenho. Mostrando a tela toda em tons") } }; cv.tone = this; cv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> place() } }

    /* ---------- divisão da tela ---------- */
    private val fx0 get() = cv.insL; private val fy0 get() = cv.insT; private val fw get() = maxOf(2f, cv.width - cv.insL - cv.insR); private val fh get() = maxOf(2f, cv.height - cv.insT - cv.insB)
    private val side get() = on && mode == SIDE && ed.values != null
    /** No lado a lado, metade da área livre fica para a segunda cópia. */
    val padX get() = if (side && !flat) fw / 2 else 0f; val padY get() = if (side && flat) fh / 2 else 0f
    private val one = RectF(); private val two = RectF()
    private fun split() { val w = cv.width.toFloat(); val h = cv.height.toFloat(); val k = if (mode == SIDE) .5f else cut; if (flat) { val y = round(fy0 + fh * k); one.set(0f, 0f, w, y); two.set(0f, y, w, h) } else { val x = round(fx0 + fw * k); one.set(0f, 0f, x, h); two.set(x, 0f, w, h) } }
    /** Ligar e desligar junto com a checagem de valores, antes de recompor. */
    fun arm(o: Boolean) { val was = on; on = o; ed.twin.duo = o && mode != WHOLE; ed.twin.spots = o && dots; if (!o) stopEdit(); if (was != o && mode == SIDE) cv.post { cv.fit() }; place() }
    fun said() = when { !on -> null; mode == SPLIT -> "Tela dividida: cores de um lado, tons do outro"; mode == SIDE -> "O mesmo desenho em cores e em tons"; else -> null }
    /** Desenha a tela inteira quando há tons à mostra. */
    fun draw(c: Canvas, t: Array<Bitmap>, v: Values) { watch(); val g = ed.twin.shown?.takeIf { it.size == t.size }
        if (mode == WHOLE || !on || g == null && !ed.twin.duo) { cv.page(c, t, v); cv.overlay(c); one.set(0f, 0f, cv.width.toFloat(), cv.height.toFloat()); guide(c, one); return }
        split(); val gray = if (swap) one else two
        for (r in listOf(one, two)) { val k = c.save(); c.clipRect(r); if (mode == SIDE && r === two) c.translate(padX, padY); if (r === gray) cv.page(c, g ?: t, v) else cv.page(c, t, null); if (mode == SIDE) cv.overlay(c); c.restoreToCount(k) }
        if (mode == SPLIT) cv.overlay(c)
        for (r in listOf(one, two)) if (r === gray || both || edit) { val k = c.save(); c.clipRect(r); if (mode == SIDE && r === two) { c.translate(padX, padY); box.set(r); box.offset(-padX, -padY) } else box.set(r); guide(c, box, r === gray || both, r === gray); c.restoreToCount(k) }
        p.style = Paint.Style.STROKE; for ((w, k) in listOf(dp(3) to INK, dp(1) + 1 to -1)) { p.strokeWidth = w.toFloat(); p.color = k; if (flat) c.drawLine(0f, two.top, cv.width.toFloat(), two.top, p) else c.drawLine(two.left, 0f, two.left, cv.height.toFloat(), p) } }
    private val box = RectF(); private val p = Paint(1)

    /* ---------- toque ---------- */
    private val off = android.util.SparseArray<PointF>(2)
    /** No lado a lado, o toque na segunda cópia vale como se fosse na primeira. A cópia é escolhida ao encostar e vale até soltar. */
    fun touch(e: MotionEvent, go: (MotionEvent) -> Boolean): Boolean { val hov = e.actionMasked == MotionEvent.ACTION_HOVER_MOVE || e.actionMasked == MotionEvent.ACTION_HOVER_ENTER || e.actionMasked == MotionEvent.ACTION_HOVER_EXIT || e.actionMasked == MotionEvent.ACTION_SCROLL
        if (e.actionMasked == MotionEvent.ACTION_DOWN || hov) { val o = if (!side) null else { split(); if (two.contains(e.x, e.y)) PointF(padX, padY) else null }; if (o == null) off.remove(e.deviceId) else off.put(e.deviceId, o); if (!hov) last = o }
        val o = off.get(e.deviceId); if (o != null) e.offsetLocation(-o.x, -o.y); try { return !hov && lamp(e) || go(e) } finally { if (o != null) e.offsetLocation(o.x, o.y) } }
    /** Onde o último toque aconteceu de verdade, para abrir a paleta no lugar certo. */
    private var last: PointF? = null; val shift: PointF? get() = if (side) last else null

    /* ---------- alça e barra das luzes ---------- */
    private var root: FrameLayout? = null; private var grip: View? = null; private var bar: LinearLayout? = null
    fun attach(r: FrameLayout) { root = r; grip = Grip().also { r.addView(it, r.indexOfChild(cv) + 1, FrameLayout.LayoutParams(dp(56), dp(56))) }; bar = null; if (edit) bars(); place() }
    fun place() { val g = grip ?: return; g.visibility = if (on && mode == SPLIT) View.VISIBLE else View.GONE; if (cv.width == 0) return; val s = dp(56).toFloat(); val x = fx0 + fw * (if (flat) hold else cut); val y = fy0 + fh * (if (flat) cut else hold); g.translationX = (x - s / 2).coerceIn(fx0, maxOf(fx0, fx0 + fw - s)); g.translationY = (y - s / 2).coerceIn(fy0, maxOf(fy0, fy0 + fh - s - if (edit) dp(low) else 0)); cv.invalidate() }
    /** Altura ocupada embaixo pela barra das luzes. */
    private val low get() = if (cv.crop != null || ed.flo != null || ed.frames > 0) 156 else 96
    private inner class Grip : View(a) { private var gx = 0f; private var gy = 0f; private var c0 = 0f; private var h0 = 0f; private var moved = false
        init { contentDescription = "Arrastar a divisória"; isClickable = true; isFocusable = true; elevation = dp(3).toFloat(); setOnClickListener { desk.valuesDialog() } }
        override fun onDraw(c: Canvas) { val m = width / 2f; val q = Paint(1); val r = dp(20).toFloat(); q.color = if (isPressed) Th.p.accent else Th.p.panel; c.drawCircle(m, m, r, q); q.style = Paint.Style.STROKE; q.strokeWidth = dp(1) * 1.5f; q.color = Th.p.ink; c.drawCircle(m, m, r, q); q.strokeWidth = dp(2).toFloat(); q.strokeCap = Paint.Cap.ROUND; q.strokeJoin = Paint.Join.ROUND; q.color = Th.p.text; c.save(); if (flat) c.rotate(90f, m, m)
            for (s in intArrayOf(-1, 1)) { val t = Path(); t.moveTo(m + s * dp(6), m - dp(5)); t.lineTo(m + s * dp(11), m); t.lineTo(m + s * dp(6), m + dp(5)); c.drawPath(t, q) }; c.drawLine(m, m - dp(7), m, m + dp(7), q); c.restore() }
        override fun onTouchEvent(e: MotionEvent): Boolean { when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { gx = e.rawX; gy = e.rawY; c0 = cut; h0 = hold; moved = false; isPressed = true; invalidate(); parent.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_MOVE -> { val dx = e.rawX - gx; val dy = e.rawY - gy; if (!moved && hypot(dx, dy) > dp(6)) moved = true; if (moved) { val mx = dp(28) / fw; val my = dp(28) / fh; val u = dx / fw; val w = dy / fh; if (flat) { cut = (c0 + w).coerceIn(my, 1 - my); hold = (h0 + u).coerceIn(mx, 1 - mx) } else { cut = (c0 + u).coerceIn(mx, 1 - mx); hold = (h0 + w).coerceIn(my, 1 - my) }; place() } }
            MotionEvent.ACTION_UP -> { isPressed = false; invalidate(); if (moved) pr.edit().putFloat("valCut", cut).putFloat("valHold", hold).apply() else performClick() }
            MotionEvent.ACTION_CANCEL -> { isPressed = false; invalidate() } }; return true } }

    /* ---------- luzes da pessoa ---------- */
    private val file = File(ed.file.path.removeSuffix(".nqm") + ".luz")
    val lamps = ArrayList<Glow>().apply { try { if (file.exists()) addAll(LightMap.parse(file.readText())) } catch (e: java.io.IOException) { } }
    var edit = false; private set; private var armed = false; private var sel: Glow? = null; private var part = 0; private var mine = -1; private var gx = 0f; private var gy = 0f
    private val balls = HashMap<Glow, Pair<List<Any?>, Bitmap>>()
    private fun keep() { try { if (lamps.isEmpty()) file.delete() else { file.parentFile?.mkdirs(); file.writeText(LightMap.write(lamps)) } } catch (e: java.io.IOException) { a.hint("Não consegui guardar as luzes") } }
    /** new = o próximo toque no desenho põe uma luz. Fora dela, só as luzes respondem ao toque; o resto da tela continua desenhando. */
    fun startEdit(new: Boolean) { if (new && lamps.size >= LightMap.MAX) return a.hint("São no máximo ${LightMap.MAX} luzes"); if (!on) desk.setValues(true); if (!dots) { pr.edit().putBoolean("valDots", true).apply(); desk.setValues(true) }; edit = true; armed = new; if (sel == null) sel = lamps.lastOrNull(); bars(); place() }
    fun stopEdit() { if (!edit) return; edit = false; armed = false; sel = null; mine = -1; bars(); place() }
    fun clear() { lamps.clear(); balls.clear(); sel = null; keep(); stopEdit(); cv.invalidate() }
    private fun bars() { val r = root ?: return; bar?.let { r.removeView(it) }; bar = null; if (!edit) return
        bar = a.col { background = rect(Th.p.panel, dp(12).toFloat(), Th.p.line); elevation = dp(6).toFloat(); isClickable = true; setPadding(dp(6), dp(4), dp(6), dp(4)); contentDescription = "Barra das luzes"
            addView(a.label(if (armed) "Toque no desenho, no lugar da luz" else "Arraste a luz ou a esfera", 13f, Th.p.muted).apply { gravity = Gravity.CENTER; setPadding(dp(8), dp(4), dp(8), 0) }, lp(MP, WC))
            addView(HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false; addView(a.row { fun b(s: String, d: String, m: Boolean = false, f: () -> Unit) = addView(a.btn(s, m, f).apply { contentDescription = d }, lp(WC, WC, 0f, dp(3)))
                if (!armed) { if (lamps.size < LightMap.MAX) b("Pôr outra", "Pôr uma luz") { startEdit(true) }; sel?.let { q -> b(listOf("Luz atrás", "Luz de lado", "Luz na frente")[q.z + 1], "Frente, lado ou trás") { q.z = if (q.z > 0) 0 else if (q.z == 0) -1 else 1; keep(); bars(); cv.invalidate() }; b("Apagar", "Apagar esta luz") { lamps.remove(q); balls.remove(q); sel = lamps.lastOrNull(); keep(); bars(); cv.invalidate() } } }
                b("Pronto", "Pronto (luzes)", true) { stopEdit() } }) }, lp(WC, WC)) }
        r.addView(bar, FrameLayout.LayoutParams(WC, WC, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { leftMargin = cv.insL.toInt() + dp(8); rightMargin = cv.insR.toInt() + dp(8); bottomMargin = dp(if (cv.crop != null || ed.flo != null || ed.frames > 0) 72 else 12) }) }
    /** Verdadeiro quando o gesto é de uma luz e não deve chegar ao desenho. */
    private fun lamp(e: MotionEvent): Boolean { val act = e.actionMasked
        if (act == MotionEvent.ACTION_DOWN && edit && !cv.busy && !cv.locked) { mine = -1; if (armed) { val c = cv.doc(e.x, e.y); val x = c[0] / ed.w; val y = c[1] / ed.h; if (x !in 0f..1f || y !in 0f..1f) { a.hint("Toque dentro do desenho"); return true.also { mine = e.deviceId; part = 0 } }
                // a esfera nasce entre a luz e o meio da figura, a uma distância fixa na tela
                val r = read; val t = cv.scr((r?.cx ?: .5f) * ed.w, (r?.cy ?: .5f) * ed.h); val l = hypot(t[0] - e.x, t[1] - e.y); val k = dp(104); val b = if (l < 1) cv.doc(e.x + k, e.y).clone() else cv.doc(e.x + (t[0] - e.x) / l * k, e.y + (t[1] - e.y) / l * k).clone()
                val q = Glow(x, y, b[0] / ed.w, b[1] / ed.h); lamps.add(q); sel = q; part = 1; armed = false; mine = e.deviceId; gx = 0f; gy = 0f; keep(); bars(); cv.invalidate(); return true }
            var best = dp(30).toFloat(); for (q in lamps) for (k in 1..2) { val s = cv.scr((if (k == 1) q.x else q.bx) * ed.w, (if (k == 1) q.y else q.by) * ed.h); val d = hypot(s[0] - e.x, s[1] - e.y); if (d < best) { best = d; part = k; mine = e.deviceId; gx = s[0] - e.x; gy = s[1] - e.y; if (sel !== q) { sel = q; bars() } } }
            if (mine != -1) cv.invalidate(); return mine != -1 }
        if (mine != e.deviceId || mine == -1) return false
        if (act == MotionEvent.ACTION_MOVE && part > 0) sel?.let { q -> val c = cv.doc(e.x + gx, e.y + gy); val x = (c[0] / ed.w).coerceIn(-.3f, 1.3f); val y = (c[1] / ed.h).coerceIn(-.3f, 1.3f); if (part == 1) { q.x = x; q.y = y } else { q.bx = x; q.by = y }; cv.invalidate() }
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) { mine = -1; part = 0; keep() }; return true }

    /* ---------- leitura da luz ---------- */
    var read: LightRead? = null; private set; var refRead: LightRead? = null; private set
    private var seen = -1; private var refOf: Bitmap? = null; private var seq = 0
    private val calc = object : Runnable { override fun run() { if (cv.busy) { cv.postDelayed(this, 300); return }; if (!on || !dots) return; val k = ++seq; val rb = desk.ref.bmp; val fresh = rb !== refOf
        ed.work(false, { ed.twin.mini?.let { m -> m to m.px.clone() } to ed.doc.paper }) { (m, paper) -> if (m == null || k != seq) return@work
            Thread({ val r = LightMap.read(m.second, m.first.w, m.first.h, paper); val q = if (fresh && rb != null) small(rb) else null; cv.post { if (k == seq) { read = r; if (fresh) { refOf = rb; refRead = q }; cv.invalidate(); desk.panel?.view?.invalidate(); onRead() } } }, "nq-luz").apply { priority = 3; isDaemon = true }.start() } } }
    private var onRead: () -> Unit = {}
    private fun small(b: Bitmap): LightRead? = try { val k = minOf(1f, 200f / maxOf(b.width, b.height)); var s = b; while (s.width * .5f > b.width * k * 1.01f) s = Bitmap.createScaledBitmap(s, maxOf(1, s.width / 2), maxOf(1, s.height / 2), true); val m = Bitmap.createScaledBitmap(s, maxOf(1, (b.width * k).roundToInt()), maxOf(1, (b.height * k).roundToInt()), true); val q = IntArray(m.width * m.height); m.getPixels(q, 0, m.width, 0, 0, m.width, m.height); LightMap.read(q, m.width, m.height) } catch (e: RuntimeException) { null }
    /** O cálculo espera 300 ms sem mudança: enquanto a caneta risca, ele só é adiado. */
    private fun watch() { if (on && dots && ed.twin.rev != seen) { seen = ed.twin.rev; look() } }
    fun look() { desk.ref.over = if (on && dots) ({ c, m -> onRef(c, m) }) else null; cv.removeCallbacks(calc); if (on && dots) cv.postDelayed(calc, 300) }

    /* ---------- desenho do guia ---------- */
    private val tp = Paint(1).apply { textSize = 12 * a.resources.displayMetrics.scaledDensity; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }; private val tags = ArrayList<RectF>(); private var roof = 0f; private val path = Path()
    /** Etiqueta curta ao lado do ponto, no primeiro lado que couber sem cobrir outra. */
    private fun tag(c: Canvas, s: String, x: Float, y: Float, r: RectF, gap: Float) { val w = tp.measureText(s) + dp(10); val h = dp(18).toFloat(); val t = RectF(); val at = listOf(x + gap to y - h / 2, x - gap - w to y - h / 2, x - w / 2 to y + gap, x - w / 2 to y - gap - h)
        val (l, u) = at.firstOrNull { (a, b) -> t.set(a, b, a + w, b + h); t.left >= r.left + 2 && t.right <= r.right - 2 && t.top >= maxOf(r.top, roof) && t.bottom <= r.bottom && tags.none { RectF.intersects(it, t) } } ?: at[0]; t.set(l, u, l + w, u + h); tags.add(RectF(t))
        p.style = Paint.Style.FILL; p.color = 0xf0ffffff.toInt(); c.drawRoundRect(t, h / 2, h / 2, p); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1).toFloat(); p.color = INK; c.drawRoundRect(t, h / 2, h / 2, p); tp.color = INK; c.drawText(s, l + dp(5), u + h / 2 - (tp.ascent() + tp.descent()) / 2, tp) }
    private fun disc(c: Canvas, x: Float, y: Float, r: Float, fill: Int) { p.style = Paint.Style.FILL; p.color = INK; c.drawCircle(x, y, r + dp(1) * 1.5f, p); p.color = fill; c.drawCircle(x, y, r, p) }
    /** Cada ponto tem uma forma própria, legível sobre claro e escuro. */
    private fun mark(c: Canvas, k: Spot, x: Float, y: Float) { val r = dp(9).toFloat(); disc(c, x, y, r, -1); p.color = INK; when (k) { Spot.LUZ -> sun(c, x, y, r); Spot.SOMBRA -> c.drawCircle(x, y, r * .62f, p); Spot.MEIO -> { p.color = 0xff8a8a8a.toInt(); c.drawCircle(x, y, r * .68f, p) }; Spot.OLHO -> c.drawArc(x - r * .72f, y - r * .72f, x + r * .72f, y + r * .72f, -90f, 180f, true, p) } }
    private fun sun(c: Canvas, x: Float, y: Float, r: Float) { p.style = Paint.Style.FILL; p.color = INK; c.drawCircle(x, y, r * .34f, p); p.style = Paint.Style.STROKE; p.strokeWidth = r * .15f; p.strokeCap = Paint.Cap.ROUND; for (i in 0 until 8) { val q = i * PI.toFloat() / 4; c.drawLine(x + cos(q) * r * .55f, y + sin(q) * r * .55f, x + cos(q) * r * .8f, y + sin(q) * r * .8f, p) }; p.strokeCap = Paint.Cap.BUTT }
    /** De onde a luz chega a um ponto; a etiqueta desvia dela. */
    private fun ray(c: Canvas, x: Float, y: Float, u: Float, v: Float) { val a = dp(48); val b = dp(15); tags.add(RectF(minOf(x + u * a, x + u * b), minOf(y + v * a, y + v * b), maxOf(x + u * a, x + u * b), maxOf(y + v * a, y + v * b)).apply { inset(-dp(3).toFloat(), -dp(3).toFloat()) }); arrow(c, x + u * a, y + v * a, x + u * b, y + v * b, -1) }
    private fun arrow(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, col: Int) { val l = hypot(x1 - x0, y1 - y0); if (l < dp(8)) return; val u = (x1 - x0) / l; val v = (y1 - y0) / l; val k = dp(6).toFloat(); path.rewind(); path.moveTo(x0, y0); path.lineTo(x1, y1); path.moveTo(x1 - u * k - v * k * .7f, y1 - v * k + u * k * .7f); path.lineTo(x1, y1); path.lineTo(x1 - u * k + v * k * .7f, y1 - v * k - u * k * .7f)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.strokeWidth = dp(2) * 2.2f; p.color = INK; c.drawPath(path, p); p.strokeWidth = dp(2).toFloat(); p.color = col; c.drawPath(path, p); p.strokeCap = Paint.Cap.BUTT }
    private fun ball(q: Glow, v: Values?): Bitmap { val d = LightMap.dir(q, ed.w, ed.h); val s = screen(d[0], d[1]); val key = listOf((s[0] * 50).roundToInt(), (s[1] * 50).roundToInt(), q.z, v); balls[q]?.let { if (it.first == key) return it.second }
        val n = dp(44); return Bitmap.createBitmap(LightMap.ball(n, s[0], s[1], d[2], v).also { unmul(it) }, n, n, Bitmap.Config.ARGB_8888).also { balls[q] = key to it } }
    private fun unmul(b: IntArray) { for (i in b.indices) b[i] = unpremul(b[i]) }
    /** Direção no desenho levada para a tela, com giro e espelho. */
    private fun screen(x: Float, y: Float): FloatArray { val o = cv.scr(0f, 0f); val q = cv.scr(x, y); return floatArrayOf((q[0] - o[0]) / cv.scale, (q[1] - o[1]) / cv.scale) }
    private var chip: Pair<List<Any?>, Bitmap>? = null

    /** r = parte visível; auto = pontos achados; talk = leitura da luz no canto. */
    private fun guide(c: Canvas, r: RectF, auto: Boolean = true, talk: Boolean = true) { if (!dots) return; tags.clear(); roof = fy0; val v = ed.values
        for ((i, q) in lamps.withIndex()) { val s = cv.scr(q.x * ed.w, q.y * ed.h); val b = cv.scr(q.bx * ed.w, q.by * ed.h); val me = edit && q === sel; val l = maxOf(1f, hypot(b[0] - s[0], b[1] - s[1])); val u = (b[0] - s[0]) / l; val w = (b[1] - s[1]) / l; val R = dp(22).toFloat()
            p.style = Paint.Style.FILL; for (k in 3 downTo 1) { p.color = (AMBER and 0xffffff) or (44 shl 24); c.drawCircle(s[0], s[1], dp(9) + dp(5) * k.toFloat(), p) }
            arrow(c, s[0] + u * dp(16), s[1] + w * dp(16), b[0] - u * (R + dp(5)), b[1] - w * (R + dp(5)), AMBER); disc(c, s[0], s[1], dp(11).toFloat(), AMBER); sun(c, s[0], s[1], dp(11).toFloat()); disc(c, b[0], b[1], R, -1); c.drawBitmap(ball(q, if (talk) v else null), b[0] - R, b[1] - R, null)
            if (me) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(2).toFloat(); p.color = Th.p.accent; c.drawCircle(s[0], s[1], dp(15).toFloat(), p); c.drawCircle(b[0], b[1], R + dp(4), p) }
            tags.add(RectF(b[0] - R, b[1] - R, b[0] + R, b[1] + R)); if (r.contains(s[0], s[1])) tag(c, "Luz ${i + 1}", s[0], s[1], r, dp(20).toFloat()) }
        val z = read ?: return; if (!auto) return
        val at = z.spots.map { it to cv.scr(it.x * ed.w, it.y * ed.h) }.filter { r.contains(it.second[0], it.second[1]) }; for ((_, s) in at) tags.add(RectF(s[0] - dp(10), s[1] - dp(10), s[0] + dp(10), s[1] + dp(10)))
        for ((q, s) in at) { if (q.kind == Spot.LUZ && z.aimed) { val d = screen(z.dx, z.dy); ray(c, s[0], s[1], d[0], d[1]) }; mark(c, q.kind, s[0], s[1]); tag(c, q.kind.label, s[0], s[1], r, dp(14).toFloat()) }
        if (talk) talk(c, r, z, if (mode == SPLIT && !both) z.spots.filter { (it.kind == Spot.LUZ || it.kind == Spot.SOMBRA) && at.none { q -> q.first === it } && cv.scr(it.x * ed.w, it.y * ed.h).let { s -> s[0] in fx0..fx0 + fw && s[1] in fy0..fy0 + fh } }.map { it.kind.label } else listOf()) }
    /** As frases do guia: o que foi achado, ou por que não há pontos, e a comparação com a referência. */
    fun lines(): List<String> { val z = read ?: return listOf("Lendo a luz…"); val o = ArrayList<String>(); when { z.state == LightRead.State.VAZIO -> o.add("Pinte áreas claras e escuras para ver os pontos"); z.state == LightRead.State.LISO -> o.add("Quase sem diferença entre claro e escuro"); z.words() != null -> o.add("Luz ${z.words()}"); else -> o.add("Sem direção clara de luz") }
        val q = refRead; if (desk.ref.bmp != null && desk.ref.open && refOf === desk.ref.bmp && q != null) { val w = q.words(); val same = z.front && q.front || z.aimed && q.aimed && LightMap.gap(z.dx, z.dy, q.dx * (if (desk.ref.flip) -1 else 1), q.dy) < 35; if (w != null) o.add(if (same) "Na referência: igual" else "Na referência: ${if (desk.ref.flip && q.aimed) LightMap.words(-q.dx, q.dy) else w}") else if (z.words() != null) o.add("Na referência: sem direção clara") }; return o }
    private fun talk(c: Canvas, r: RectF, z: LightRead, out: List<String>) { val l = if (out.isEmpty()) lines() else lines() + "${out.joinToString(" e ").lowercase().replaceFirstChar { it.uppercase() }} do outro lado da linha"; val n = dp(28); val ballOn = z.aimed || z.front; val g = dp(8).toFloat(); val lh = dp(17).toFloat(); val w = l.maxOf { tp.measureText(it) } + g * 2 + if (ballOn) n + g else 0f; val h = maxOf(l.size * lh + g * 1.4f, if (ballOn) n + g else 0f); var x = maxOf(r.left, fx0) + g; var y = minOf(r.bottom, fy0 + fh) - h - g; if (edit) y -= dp(low)
        grip?.let { q -> if (q.visibility == View.VISIBLE && q.translationX < x + w && q.translationX + q.width > x && q.translationY < y + h && q.translationY + q.height > y) x = minOf(q.translationX + q.width, maxOf(x, fx0 + fw - w - g)) }
        p.style = Paint.Style.FILL; p.color = 0xf0ffffff.toInt(); c.drawRoundRect(x, y, x + w, y + h, g, g, p); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1).toFloat(); p.color = INK; c.drawRoundRect(x, y, x + w, y + h, g, g, p); var tx = x + g
        if (ballOn) { val d = if (z.front) floatArrayOf(0f, 0f) else screen(z.dx, z.dy); val key = listOf((d[0] * 50).roundToInt(), (d[1] * 50).roundToInt(), z.front); val b = chip?.takeIf { it.first == key }?.second ?: Bitmap.createBitmap(LightMap.ball(n, d[0], d[1], if (z.front) 1f else .5f).also { unmul(it) }, n, n, Bitmap.Config.ARGB_8888).also { chip = key to it }; c.drawBitmap(b, x + g, y + (h - n) / 2, null); tx += n + g }
        tp.color = INK; for ((i, s) in l.withIndex()) c.drawText(s, tx, y + h / 2 + (i - (l.size - 1) / 2f) * lh - (tp.ascent() + tp.descent()) / 2, tp) }
    /** Os mesmos símbolos sobre a referência ao lado. */
    private fun onRef(c: Canvas, m: Matrix) { val z = refRead ?: return; val b = desk.ref.bmp ?: return; if (refOf !== b) return; tags.clear(); roof = 0f; val w = desk.panel?.view ?: return; val r = RectF(0f, 0f, w.width.toFloat(), w.height.toFloat()); val q = FloatArray(2)
        for (s in z.spots) { q[0] = s.x * b.width; q[1] = s.y * b.height; m.mapPoints(q); if (s.kind == Spot.LUZ && z.aimed) { val d = floatArrayOf(z.dx, z.dy); m.mapVectors(d); val l = maxOf(1e-4f, hypot(d[0], d[1])); ray(c, q[0], q[1], d[0] / l, d[1] / l) }; mark(c, s.kind, q[0], q[1]); tag(c, s.kind.label, q[0], q[1], r, dp(14).toFloat()) } }

    /* ---------- painel ---------- */
    /** Opções dentro do painel “Checagem de valores”. redo recompõe com os ajustes novos. */
    fun form(l: LinearLayout, d: Dialog, redo: () -> Unit) { val x = l.context; val body = x.col(); fun set(f: android.content.SharedPreferences.Editor.() -> Unit) { val e = pr.edit(); e.f(); e.apply() }
        fun pair(vararg b: Pair<String, () -> Unit>) = body.addView(Flow(x, dp(6)).apply { setPadding(dp(8), dp(3), dp(8), dp(3)); for ((s, f) in b) addView(x.btn(s) { f() }) }, lp(MP, WC))
        fun fill() { body.removeAllViews(); if (mode != WHOLE) pair((if (flat) "Linha em pé" else "Linha deitada") to { flat = !flat; set { putBoolean("valFlat", flat) }; place(); if (mode == SIDE) cv.fit(); fill() }, "Trocar os lados" to { swap = !swap; set { putBoolean("valSwap", swap) }; cv.invalidate() })
            body.addView(x.toggle("Pontos de luz", dots) { o -> set { putBoolean("valDots", o) }; if (!o) stopEdit(); redo(); fill() }); if (!dots) return
            val say = x.label(lines().joinToString(". "), 13f, Th.p.muted).apply { setPadding(dp(10), 0, dp(10), dp(4)) }; body.addView(say); onRead = { say.text = lines().joinToString(". ") }
            if (mode != WHOLE) body.addView(x.toggle("Pontos nos dois lados", both) { o -> set { putBoolean("valBoth", o) }; cv.invalidate() })
            val b = arrayListOf<Pair<String, () -> Unit>>("Pôr uma luz" to { d.dismiss(); startEdit(true) }); if (lamps.isNotEmpty()) { b.add("Mexer nas luzes" to { d.dismiss(); startEdit(false) }); b.add("Apagar as luzes" to { clear(); fill() }) }; pair(*b.toTypedArray()) }
        l.addView(x.choice("Mostrar", MODES, mode) { m -> val was = mode; mode = m; set { putInt("valView", m) }; redo(); place(); if (was == SIDE || m == SIDE) cv.fit(); fill() }.apply { minimumHeight = dp(44) }); l.addView(body); d.setOnDismissListener { onRead = {} }; fill() }
}

/** Textos do Tutorial para estas opções. */
object ToneHelp { const val T = """
Mostrar|Escolhe se os tons ocupam a tela toda ou só uma parte.|Toque e escolha. Dividindo, o desenho em cores continua à vista.
Tela toda|O desenho inteiro aparece em tons.|Toque uma vez.
Dividir a tela|De um lado o desenho em cores, do outro em tons.|Arraste a linha pela alça redonda. Dá para desenhar dos dois lados.
Lado a lado|O mesmo pedaço do desenho aparece duas vezes, em cores e em tons.|Desenhe em qualquer um dos dois: o traço aparece nos dois.
Arrastar a divisória|Move a linha entre cores e tons.|Arraste para mudar o lugar. Toque uma vez para abrir os ajustes.
Linha deitada|Põe a divisão na horizontal: um lado em cima e o outro embaixo.|Toque uma vez. Toque de novo para voltar.
Linha em pé|Põe a divisão na vertical: um lado à esquerda e o outro à direita.|Toque uma vez.
Trocar os lados|Inverte onde ficam as cores e os tons.|Toque uma vez.
Pontos de luz|Marca a luz mais forte, a sombra mais escura, o meio-tom principal, o maior contraste e de onde vem a luz.|Toque para ligar ou desligar. São só um guia: não saem na imagem.
Pontos nos dois lados|Mostra os pontos também sobre as cores.|Toque para ligar ou desligar.
Pôr uma luz|Coloca uma luz sua, com uma esfera que mostra onde vai o claro e o escuro.|Toque no botão e depois no desenho. Arraste a luz ou a esfera para mudar a direção.
Mexer nas luzes|Deixa arrastar, mudar e apagar as luzes que você pôs.|Arraste a luz ou a esfera e toque em Pronto no fim.
Apagar as luzes|Tira todas as luzes que você pôs.|Toque uma vez. O desenho não muda.
Frente, lado ou trás|Diz se a luz está na frente do desenho, de lado ou atrás dele.|Toque para trocar e veja a esfera mudar.
Apagar esta luz|Tira a luz escolhida.|Toque na luz e depois aqui.
Pronto (luzes)|Termina de mexer nas luzes.|Toque uma vez. Elas ficam guardadas com este desenho.
Barra das luzes|Botões para mexer nas luzes que você pôs.|Escolha uma luz tocando nela.
""" }
