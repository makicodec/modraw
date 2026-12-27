package app.nanquim.ui

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.os.Bundle
import android.view.*
import android.widget.*
import app.nanquim.engine.*
import kotlin.math.*

/** Comparação do desenho terminado com a referência. Trabalha com cópias: não abre o projeto nem toca nas camadas. */
class CompareActivity : StudyPage() {
    override fun content() {}
    companion object { val MODES = listOf("Sobrepor", "Alternar", "Divisória", "Medir"); private val NAMES = listOf("Topo da cabeça", "Olhos", "Nariz", "Boca", "Queixo", "Orelha", "Pescoço", "Ombro", "Cotovelo", "Mão", "Quadril", "Joelho", "Pé") }
    private lateinit var st: Study; var cmp: Compare? = null; private set; lateinit var view: CompareView; private set; private lateinit var side: LinearLayout; private var auto = false; private var pace = .8f
    override fun onCreate(b: Bundle?) { super.onCreate(b); Th.load(this); window.statusBarColor = Th.p.bg; window.navigationBarColor = Th.p.bg; window.decorView.systemUiVisibility = if (Th.p.light) View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0
        val s = Studies.open(StudyDesk.root(this), intent.getStringExtra("study") ?: ""); if (s == null || s.open || !s.ref.exists() || !s.final.exists() || s.group in Studies.hidden(Studies.list(StudyDesk.root(this)))) { toast("A comparação abre depois que você termina o desenho"); finish(); return }     // nunca antes de terminar
        st = s; view = CompareView(this); view.mode = b?.getInt("mode") ?: s.more["modo"]?.toIntOrNull()?.coerceIn(0, 3) ?: 0; build()
        io.execute { val d = Refs.load(s.final); val r = Refs.load(s.ref); runOnUiThread { if (isDestroyed) return@runOnUiThread; if (d == null || r == null) { toast("Não consegui abrir as imagens deste estudo"); finish(); return@runOnUiThread }; val c = Compare(d.width, d.height, r.width, r.height); c.read(s.more); cmp = c; view.set(d, r, c); panel() } } }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); if (::view.isInitialized) o.putInt("mode", view.mode) }
    override fun onPause() { super.onPause(); play(false); val c = cmp ?: return; c.write(st.more); st.more["modo"] = "${view.mode}"; try { st.save() } catch (e: java.io.IOException) { toast("Não consegui guardar os pontos") } }
    private fun build() { val m = resources.displayMetrics; val land = m.widthPixels > m.heightPixels; view.land = land; side = col { setPadding(dp(8), dp(8), dp(8), dp(24)) }; view.onMarks = { panel() }; view.onAlign = { info() }
        setContentView(col { setBackgroundColor(Th.p.bg)
            addView(HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; addView(row { setPadding(dp(6), dp(6), dp(12), dp(6)); addView(icon("left", "Voltar") { finish() }); for ((i, n) in MODES.withIndex()) addView(btn(n, i == view.mode) { if (view.mode != i) { play(false); view.mode = i; build(); panel() } }.apply { isSelected = i == view.mode }, lp(WC, WC, 0f, dp(3))); addView(tutorial()) }) }, lp(MP, WC))
            (view.parent as? ViewGroup)?.removeView(view); val sc = ScrollView(context).apply { setBackgroundColor(Th.p.panel); addView(side) }
            addView(if (land) row { addView(view, lp(0, MP, 1f)); addView(sc, lp(dp(300), MP)) } else col { addView(view, lp(MP, 0, 1.5f)); addView(sc, lp(MP, 0, 1f)) }, lp(MP, 0, 1f)) }) }
    private var tAlign: TextView? = null
    private fun info() { val c = cmp ?: return; tAlign?.text = "Giro ${"%.1f".format(c.rot)}°, tamanho ${(c.scale / minOf(c.dw / c.rw.toDouble(), c.dh / c.rh.toDouble()) * 100).roundToInt()}%" }
    private fun note(s: String) = label(s, 13f, Th.p.muted).apply { setPadding(dp(6), dp(4), dp(6), dp(8)) }
    fun panel() { side.removeAllViews(); val c = cmp ?: return; val v = view; tAlign = null; side.apply {
        when (v.mode) {
            0 -> addView(Fill(context, "Opacidade da referência", 0f, 100f, v.alpha2 * 100, "%") { v.alpha2 = it / 100; v.invalidate() })
            1 -> { addView(btn(if (v.second) "Vendo a referência" else "Vendo o desenho", true) { v.second = !v.second; panel(); v.invalidate() }, lp(MP, WC, 0f, dp(4))); addView(toggle("Alternar sozinho", auto) { play(it) }); addView(Fill(context, "Tempo de cada imagem", .4f, 3f, pace, " s", 1f, 1) { pace = it }); addView(note("Toque na imagem para trocar.")) }
            2 -> { addView(choice("Divisória", listOf("Em pé", "Deitada"), if (v.across) 1 else 0) { v.across = it == 1; v.invalidate() }); addView(note("Arraste a linha para revelar um lado ou outro.")) }
            3 -> measures(c)
        }
        if (v.mode != 3) { addView(head("Encaixar a referência")); addView(toggle("Mover com os dedos", v.moving) { v.moving = it; panel() }); addView(note(if (v.moving) "Um dedo move. Dois dedos giram e mudam o tamanho, sempre em proporção." else "Os dedos movem e aproximam a vista. Ligue para mover a referência."))
            addView(Flow(context, dp(4)).apply { fun b(ic: String, d: String, f: () -> Unit) = addView(icon(ic, d) { f(); v.invalidate(); info() })
                b("rotl", "Girar 0,5° para a esquerda") { c.turn(-.5, 1.0) }; b("rotr", "Girar 0,5° para a direita") { c.turn(.5, 1.0) }; b("minus", "Diminuir 1%") { c.turn(0.0, 1 / 1.01) }; b("plus", "Aumentar 1%") { c.turn(0.0, 1.01) }; b("flip", "Espelhar a referência") { c.flip = !c.flip } }, lp(MP, WC))
            tAlign = note("").also { addView(it) }; info() }
        addView(Flow(context, dp(6)).apply { if (c.marks.size >= 2) addView(btn("Encaixar pelos pontos") { if (c.fit()) { v.invalidate(); panel(); toast("Referência encaixada pelos pontos") } else toast("Marque os pontos mais separados") }); addView(btn("Voltar ao encaixe inicial") { c.reset(); v.invalidate(); panel() }); if (v.mode == 3 && c.marks.isNotEmpty()) addView(btn("Apagar pontos") { confirm("Apagar pontos", "Os pontos marcados nas duas imagens serão apagados. As imagens continuam.", "Apagar") { c.marks.clear(); v.half = null; v.focus = null; panel(); v.invalidate() } }) }, lp(MP, WC))
    } }
    private fun LinearLayout.measures(c: Compare) { val v = view
        addView(label(if (v.half != null) "Agora toque no mesmo lugar da outra imagem" else if (c.marks.size < 2) "Toque num lugar do desenho e depois no mesmo lugar da referência" else "Toque para marcar mais pontos. Arraste um ponto para acertar", 14f, Th.p.text, true).apply { setPadding(dp(6), dp(4), dp(6), dp(8)) })
        val ds = c.diffs(); if (ds.isNotEmpty()) { val top = ds.filter { it.big }.take(3); addView(head("Maiores diferenças"))
            if (top.isEmpty()) addView(note("Nenhuma acima de ${Compare.PCT.toInt()}% ou ${Compare.DEG.toInt()}°. Proporção e ângulos batem com a referência."))
            for (d in top) for (s in d.text()) addView(label(s, 15f).apply { setPadding(dp(12), dp(9), dp(10), dp(9)); background = pressable(Th.p.raised, dp(6).toFloat()); isClickable = true; isFocusable = true; setOnClickListener { v.focus = if (v.focus?.let { it.first === d.a && it.second === d.b } == true) null else d.a to d.b; v.invalidate() } }, lp(MP, WC).apply { setMargins(dp(4), dp(2), dp(4), dp(4)) }) }
        if (c.marks.isNotEmpty()) { addView(head("Pontos")); addView(Flow(context, dp(4)).apply { for (m in c.marks) addView(btn(m.name) { edit(c, m) }.apply { contentDescription = "Ponto ${m.name}" }) }, lp(MP, WC)) }
        if (ds.isNotEmpty()) { addView(head("Todas as medidas")); for (d in ds) addView(row { setPadding(dp(8), dp(3), dp(8), dp(3)); addView(label("${d.a.name} – ${d.b.name}", 13f, Th.p.muted), lp(0, WC, 1f)); addView(label(sign(d.pct) + "%", 13f).apply { minWidth = dp(52); gravity = Gravity.END }); addView(label(sign(d.deg) + "°", 13f).apply { minWidth = dp(48); gravity = Gravity.END }) }); addView(note("Medido com o encaixe atual. + é maior que na referência, ou girado no sentido horário.")) } }
    private fun sign(v: Double): String { val n = Diff.num(v); return if (n == "-0" || n == "0") "0" else if (v > 0) "+$n" else n }
    private fun edit(c: Compare, m: Mark) = sheet(m.name) { d -> fun done() { d.dismiss(); view.invalidate(); panel() }; addView(item("Remover este ponto", icon = "trash") { c.marks.remove(m); view.focus = null; done() }); addView(head("Dar um nome")); addView(item("Escrever outro nome…", icon = "pencil") { d.dismiss(); askText("Nome do ponto", m.name) { s -> if (s.isNotBlank()) { m.name = s.trim().take(30); view.invalidate(); panel() } } }); for (n in NAMES) addView(item(n, on = n == m.name) { m.name = n; done() }) }
    private val flick = object : Runnable { override fun run() { view.second = !view.second; view.invalidate(); view.postDelayed(this, (pace * 1000).toLong()) } }
    /** Alternância automática; nunca mais rápida que 0,4 s por imagem, para não virar pisca-pisca. */
    private fun play(on: Boolean) { val was = auto; auto = on; if (::view.isInitialized) { view.removeCallbacks(flick); if (on) view.postDelayed(flick, (pace * 1000).toLong()) else if (was && view.mode == 1) panel() } }
}

/** Mostra as duas imagens. O encaixe só muda onde a referência aparece. */
class CompareView(x: Context) : View(x) {
    private class Cam { var k = 1f; var x = 0f; var y = 0f; var auto = true }
    var mode = 0; var land = true; var alpha2 = .5f; var second = false; var across = false; var moving = false; private var cut = .5f
    /** Metade de um par: marcado em uma imagem, falta a outra. */
    var half: Half? = null; class Half(val inRef: Boolean, var x: Double, var y: Double)
    var focus: Pair<Mark, Mark>? = null; var onMarks: () -> Unit = {}; var onAlign: () -> Unit = {}
    private var d: Bitmap? = null; private var r: Bitmap? = null; private var c: Compare? = null; private val cams = arrayOf(Cam(), Cam(), Cam()); private val p = Paint(Paint.FILTER_BITMAP_FLAG or 1); private val q = Paint(1); private val t = Paint(1).apply { textSize = 13 * x.den; typeface = Typeface.DEFAULT_BOLD }
    init { contentDescription = "Desenho e referência"; isClickable = true }
    fun set(a: Bitmap, b: Bitmap, k: Compare) { d = a; r = b; c = k; invalidate() }
    override fun onSizeChanged(w: Int, h: Int, a: Int, b: Int) { cams.forEach { it.auto = true } }
    /** Área de cada imagem: juntas nos três primeiros modos, separadas em Medir. */
    private fun area(i: Int): RectF { val g = dp(1).toFloat(); return if (i == 0) RectF(0f, 0f, width.toFloat(), height.toFloat()) else if (land) RectF(if (i == 1) 0f else width / 2f + g, 0f, if (i == 1) width / 2f - g else width.toFloat(), height.toFloat()) else RectF(0f, if (i == 1) 0f else height / 2f + g, width.toFloat(), if (i == 1) height / 2f - g else height.toFloat()) }
    /** Imagem → tela. i: 0 as duas juntas, 1 desenho, 2 referência (com o giro e o espelho do encaixe). */
    private fun mat(i: Int): Matrix { val k = c!!; val a = area(i); val m = cams[i]; val turn = i == 2; val g = Math.toRadians(k.rot); val iw = if (turn) k.rw else k.dw; val ih = if (turn) k.rh else k.dh; val bw = if (turn) abs(cos(g)) * iw + abs(sin(g)) * ih else iw.toDouble(); val bh = if (turn) abs(sin(g)) * iw + abs(cos(g)) * ih else ih.toDouble()
        if (m.auto) { m.k = minOf(a.width() / bw, a.height() / bh).toFloat() * .94f; m.x = 0f; m.y = 0f }; val o = Matrix(); o.postTranslate(-iw / 2f, -ih / 2f); if (turn) { o.postScale(if (k.flip) -1f else 1f, 1f); o.postRotate(k.rot.toFloat()) }; o.postScale(m.k, m.k); o.postTranslate(a.centerX() + m.x, a.centerY() + m.y); return o }
    private fun refMat(): Matrix { val k = c!!; val o = Matrix(); o.postTranslate(-k.rw / 2f, -k.rh / 2f); o.postScale((if (k.flip) -k.scale else k.scale).toFloat(), k.scale.toFloat()); o.postRotate(k.rot.toFloat()); o.postTranslate((k.dw / 2.0 + k.tx).toFloat(), (k.dh / 2.0 + k.ty).toFloat()); o.postConcat(mat(0)); return o }
    override fun onDraw(cv: Canvas) { cv.drawColor(Th.p.mat); val a = d ?: return; val b = r!!; c!!; p.alpha = 255
        when (mode) {
            0 -> { cv.drawBitmap(a, mat(0), p); p.alpha = (alpha2 * 255).roundToInt(); cv.drawBitmap(b, refMat(), p) }
            1 -> { if (second) cv.drawBitmap(b, refMat(), p) else cv.drawBitmap(a, mat(0), p); tag(cv, if (second) "Referência" else "Desenho", area(0)) }
            2 -> { val w = width.toFloat(); val h = height.toFloat(); cv.drawBitmap(a, mat(0), p); cv.save(); if (across) cv.clipRect(0f, h * cut, w, h) else cv.clipRect(w * cut, 0f, w, h); cv.drawColor(Th.p.mat); cv.drawBitmap(b, refMat(), p); cv.restore()
                q.style = Paint.Style.FILL; q.color = Th.p.accent; val s = dp(1).toFloat(); if (across) cv.drawRect(0f, h * cut - s, w, h * cut + s, q) else cv.drawRect(w * cut - s, 0f, w * cut + s, h, q); cv.drawCircle(if (across) w / 2 else w * cut, if (across) h * cut else h / 2, dp(12).toFloat(), q)
                tag(cv, "Desenho", RectF(0f, 0f, w, h)); tag(cv, "Referência", if (across) RectF(0f, h * cut, w, h) else RectF(w * cut, 0f, w, h)) }
            3 -> for (i in 1..2) { val e = area(i); cv.save(); cv.clipRect(e); cv.drawColor(Th.p.mat); val m = mat(i); cv.drawBitmap(if (i == 1) a else b, m, p); marks(cv, i, m); tag(cv, if (i == 1) "Desenho" else "Referência", e); cv.restore() }
        } }
    private fun tag(cv: Canvas, s: String, a: RectF) { val h = dp(26).toFloat(); val g = dp(8).toFloat(); q.style = Paint.Style.FILL; q.color = Th.p.panel; cv.drawRoundRect(a.left + g, a.top + g, a.left + g * 3 + t.measureText(s), a.top + g + h, h / 2, h / 2, q); t.color = Th.p.text; cv.drawText(s, a.left + g * 2, a.top + g + h * .68f, t) }
    private val WARN = 0xffc8501e.toInt()
    private fun at(m: Matrix, i: Int, k: Mark): FloatArray { val o = if (i == 1) floatArrayOf(k.dx.toFloat(), k.dy.toFloat()) else floatArrayOf(k.rx.toFloat(), k.ry.toFloat()); m.mapPoints(o); return o }
    private fun marks(cv: Canvas, i: Int, m: Matrix) { val k = c!!; val ds = k.diffs(); q.strokeCap = Paint.Cap.ROUND; val top = focus?.let { f -> ds.filter { it.a === f.first && it.b === f.second } } ?: ds.filter { it.big }.take(3)
        for (z in top) { val a = at(m, i, z.a); val b = at(m, i, z.b); q.color = -1; q.strokeWidth = dp(4).toFloat(); cv.drawLine(a[0], a[1], b[0], b[1], q); q.color = if (z.big) WARN else Th.p.accent; q.strokeWidth = dp(2).toFloat(); cv.drawLine(a[0], a[1], b[0], b[1], q) }
        val used = ArrayList<RectF>(); for (n in k.marks) at(m, i, n).let { used.add(RectF(it[0] - dp(8), it[1] - dp(8), it[0] + dp(8), it[1] + dp(8))) }; val e = area(i)
        // o nome fica à direita; se cobrir outro ponto ou nome, tenta à esquerda, em cima e embaixo
        fun spot(x: Float, y: Float, w: Float): RectF { val h = dp(10).toFloat(); val g = dp(12).toFloat(); val l = listOf(RectF(x + g, y - h, x + g + w, y + h), RectF(x - g - w, y - h, x - g, y + h), RectF(x - w / 2, y - g - 2 * h, x + w / 2, y - g), RectF(x - w / 2, y + g, x + w / 2, y + g + 2 * h)); return (l.firstOrNull { z -> e.contains(z) && used.none { RectF.intersects(it, z) } } ?: l[0]).also { used.add(it) } }
        fun dot(x: Float, y: Float, s: String) { q.style = Paint.Style.FILL; q.color = -1; cv.drawCircle(x, y, dp(8).toFloat(), q); q.color = Th.p.ink; cv.drawCircle(x, y, dp(6).toFloat(), q); q.color = -1; cv.drawCircle(x, y, dp(2).toFloat(), q); q.color = Th.p.panel; if (s.isNotEmpty()) { val z = spot(x, y, t.measureText(s) + dp(10)); cv.drawRoundRect(z, dp(5).toFloat(), dp(5).toFloat(), q); t.color = Th.p.text; cv.drawText(s, z.left + dp(5), z.top + dp(15), t) } }
        for (n in k.marks) at(m, i, n).let { dot(it[0], it[1], n.name) }; half?.let { h -> if (h.inRef == (i == 2)) { val o = floatArrayOf(h.x.toFloat(), h.y.toFloat()); m.mapPoints(o); dot(o[0], o[1], "") } } }

    /* ---------- toque, caneta e mouse ---------- */
    private var pane = 0; private var lx = 0f; private var ly = 0f; private var ld = 0f; private var la = 0f; private var sx = 0f; private var sy = 0f; private var tap = false; private var held: Any? = null
    private fun anchor(e: MotionEvent, skip: Int = -1) { var n = 0; lx = 0f; ly = 0f; val g = ArrayList<Int>(); for (i in 0 until e.pointerCount) if (i != skip) { lx += e.getX(i); ly += e.getY(i); n++; g.add(i) }; lx /= maxOf(1, n); ly /= maxOf(1, n); if (n >= 2) { val i = g[0]; val j = g[1]; ld = hypot(e.getX(j) - e.getX(i), e.getY(j) - e.getY(i)); la = atan2(e.getY(j) - e.getY(i), e.getX(j) - e.getX(i)) } else ld = 0f }
    private fun inv(i: Int, x: Float, y: Float): FloatArray { val m = Matrix(); mat(i).invert(m); val o = floatArrayOf(x, y); m.mapPoints(o); return o }
    private fun zoom(i: Int, f: Float, x: Float, y: Float) { val m = cams[i]; mat(i); m.auto = false; val a = area(i); val n = (m.k * f).coerceIn(.02f, 40f); val g = n / m.k; m.k = n; val u = x - a.centerX(); val v = y - a.centerY(); m.x = u + (m.x - u) * g; m.y = v + (m.y - v) * g }
    override fun performClick(): Boolean { super.performClick(); return true }
    override fun onTouchEvent(e: MotionEvent): Boolean { val k = c ?: return true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { sx = e.x; sy = e.y; tap = true; held = null; anchor(e); parent.requestDisallowInterceptTouchEvent(true); pane = if (mode != 3) 0 else if (area(1).contains(e.x, e.y)) 1 else 2
                if (mode == 2 && abs(if (across) e.y - height * cut else e.x - width * cut) < dp(24)) held = "corte"
                if (mode == 3) { val m = mat(pane); var best = dp(26).toFloat(); for (n in k.marks) { val o = at(m, pane, n); val z = hypot(o[0] - e.x, o[1] - e.y); if (z < best) { best = z; held = n } }; half?.let { h -> if (h.inRef == (pane == 2)) { val o = floatArrayOf(h.x.toFloat(), h.y.toFloat()); m.mapPoints(o); if (hypot(o[0] - e.x, o[1] - e.y) < best) held = h } } } }
            MotionEvent.ACTION_POINTER_DOWN -> { tap = false; held = null; anchor(e) }
            MotionEvent.ACTION_POINTER_UP -> anchor(e, e.actionIndex)
            MotionEvent.ACTION_MOVE -> { if (tap && hypot(e.x - sx, e.y - sy) < dp(6)) return true; tap = false; val px = lx; val py = ly; val pd = ld; val pa = la; anchor(e); val dx = lx - px; val dy = ly - py; val h = held
                if (h == "corte") cut = (if (across) e.y / height else e.x / width).coerceIn(.02f, .98f)
                else if (h is Mark || h is Half) { val o = inv(pane, px, py); val n = inv(pane, lx, ly); val u = (n[0] - o[0]).toDouble(); val v = (n[1] - o[1]).toDouble(); if (h is Half) { h.x += u; h.y += v } else if (h is Mark) if (pane == 1) { h.dx += u; h.dy += v } else { h.rx += u; h.ry += v } }
                else if (moving && mode != 3) { mat(0); val z = cams[0].k; k.move((dx / z).toDouble(), (dy / z).toDouble()); if (e.pointerCount >= 2 && pd > 0) { val o = inv(0, lx, ly); k.turn(Compare.wrap(Math.toDegrees((la - pa).toDouble())), (ld / pd).toDouble(), o[0].toDouble(), o[1].toDouble()) }; onAlign() }
                else { mat(pane); val m = cams[pane]; m.auto = false; m.x += dx; m.y += dy; if (e.pointerCount >= 2 && pd > 0) zoom(pane, ld / pd, lx, ly) }; invalidate() }
            MotionEvent.ACTION_UP -> { if (tap) { performClick(); if (mode == 1) { second = !second; onMarks() } else if (mode == 3 && held == null) add(k, e.x, e.y) } else if (held is Mark) onMarks(); held = null; invalidate() }
            MotionEvent.ACTION_CANCEL -> held = null
        }; return true }
    private fun add(k: Compare, x: Float, y: Float) { val o = inv(pane, x, y); val w = if (pane == 1) k.dw else k.rw; val h = if (pane == 1) k.dh else k.rh; if (o[0] < 0 || o[1] < 0 || o[0] > w || o[1] > h) return; val f = half; val ref = pane == 2
        if (f == null || f.inRef == ref) half = Half(ref, o[0].toDouble(), o[1].toDouble()) else { var n = 1; while (k.marks.any { it.name == "Ponto $n" }) n++; k.marks.add(if (ref) Mark("Ponto $n", f.x, f.y, o[0].toDouble(), o[1].toDouble()) else Mark("Ponto $n", o[0].toDouble(), o[1].toDouble(), f.x, f.y)); half = null; focus = null }; onMarks() }
    override fun onGenericMotionEvent(e: MotionEvent): Boolean { if (e.actionMasked != MotionEvent.ACTION_SCROLL || c == null) return super.onGenericMotionEvent(e); val v = e.getAxisValue(MotionEvent.AXIS_VSCROLL); if (moving && mode != 3) { val o = inv(0, e.x, e.y); if (e.metaState and KeyEvent.META_CTRL_ON != 0) c!!.turn(v * 1.0, 1.0, o[0].toDouble(), o[1].toDouble()) else c!!.turn(0.0, 1.03.pow(v.toDouble()), o[0].toDouble(), o[1].toDouble()); onAlign() } else zoom(if (mode != 3) 0 else if (area(1).contains(e.x, e.y)) 1 else 2, 1.15f.pow(v), e.x, e.y); invalidate(); return true }
    /** Para os testes: onde um ponto da imagem está na tela. */
    fun spot(ref: Boolean, x: Float, y: Float): FloatArray { val o = floatArrayOf(x, y); mat(if (ref) 2 else 1).mapPoints(o); return o }
}
