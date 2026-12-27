package app.nanquim.ui

import android.graphics.*
import android.view.*
import android.widget.*
import app.nanquim.engine.*
import java.io.File
import kotlin.math.*

/** Algo desenhado por cima da tela de pintura, fora das camadas, que pode pegar o toque e prender o traço. */
interface Over {
    fun draw(c: Canvas, m: Matrix, scale: Float)
    /** Verdadeiro quando o gesto é da guia e não do desenho. palm = toque de mão apoiada. */
    fun touch(e: MotionEvent, inv: Matrix, scale: Float, palm: Boolean): Boolean
    val snap: Ruler?
}

/** Cores dos pontos de fuga, iguais nas lições e na guia: PF1, PF2, PF3 e horizonte. */
object VpInk { val c = intArrayOf(0xffc4513a.toInt(), 0xff2f6fb0.toInt(), 0xff8a55b5.toInt()); val hor = 0xff3c7a2e.toInt(); fun a(c: Int, k: Float) = (c and 0xffffff) or ((k.coerceIn(0f, 1f) * 255).roundToInt() shl 24) }

/** Guia de perspectiva do desenho aberto. Mora num arquivo ao lado do desenho (.guia), nunca nas camadas nem na exportação. */
class GuideDesk(private val a: EditorActivity, private val ed: Ed, private val cv: CanvasView) : Over {
    companion object { fun file(art: File) = File(art.path.removeSuffix(".nqm") + ".guia")
        fun read(f: File): Guide? = try { if (f.exists()) Guide.decode(f.readText()) else null } catch (e: java.io.IOException) { null }
        /** Grava ao lado e troca no fim. */
        fun write(f: File, g: Guide?) { if (g == null) { f.delete(); return }; val t = File(f.path + ".tmp"); t.writeText(g.encode()); if (!t.renameTo(f)) { f.delete(); t.renameTo(f) } } }
    var g: Guide? = null; private set
    private val f = file(ed.file); private var root: FrameLayout? = null; private var pill: LinearLayout? = null; private var drag = -1; private var grabbed = false; private var gx = 0f; private var gy = 0f; private var rul: Ruler? = null; private var key = ""
    private var rays: Array<List<FloatArray>> = arrayOf(); private val p = Paint(1); private val q = FloatArray(2)
    init { cv.over = this }

    /** O desenho abriu: a guia guardada volta. */
    fun ready() { g = read(f); if (g != null) { changed(false); views() } }
    /** Usa esta guia no desenho, no lugar da que houver. */
    fun take(n: Guide) { val o = g; g = (if (n.w == ed.w && n.h == ed.h) n.copy() else n.into(ed.w, ed.h)).also { it.on = true; it.lock = false; if (o != null) { it.dens = o.dens; it.alpha = o.alpha; it.snap = o.snap } }; changed(); views() }
    fun remove() { g = null; changed(); views() }
    private fun changed(save: Boolean = true) { rul = g?.ruler(); key = ""; cv.invalidate(); if (save) try { write(f, g) } catch (e: java.io.IOException) { a.hint("Não consegui guardar a guia") } }
    override val snap get() = rul?.takeIf { g?.let { it.on && it.snap } == true }

    /* ---------- desenho da guia ---------- */
    private fun size() { val o = g ?: return; if (o.w != ed.w || o.h != ed.h) { g = o.resized(ed.w, ed.h); changed() } }
    /** Lugar da alça do horizonte: longe dos pontos de fuga, dentro da folha. */
    private fun grip(o: Guide): FloatArray { val m = o.w * .36f; val base = -(o.hx - o.w / 2f); val t = floatArrayOf(base, base + m, base - m).maxByOrNull { x -> var d = o.w * .3f; for (i in 1..min(o.n, 2)) d = min(d, abs(x - if (i == 1) o.a else o.b)); d }!!; return o.onLine(t) }
    private fun spot(o: Guide, i: Int) = if (i == 0) grip(o) else o.vp(i)
    private fun spots(o: Guide) = (0..o.n).filter { it == 0 || !o.far(it) }
    override fun draw(c: Canvas, m: Matrix, scale: Float) { size(); val o = g ?: return; if (!o.on) return; val d = a.den; val w = o.w.toFloat(); val h = o.h.toFloat()
        val k = "${o.encode()} ${o.lock}"; if (k != key) { key = k; rays = Array(3) { i -> if (i < o.n) o.rays(i + 1, 0f, 0f, w, h) else if (o.n == 1 && i == 1) listOf() else o.rays(i + 1, 0f, 0f, w, h, max(3, o.dens / 2)) } }
        c.save(); c.concat(m); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.BUTT
        for (i in rays.indices) { p.color = VpInk.a(VpInk.c[i], o.alpha * if (i < o.n) .9f else .5f); p.strokeWidth = d * 1.1f / scale; for (l in rays[i]) c.drawLine(l[0], l[1], l[2], l[3], p) }
        // com a guia solta, as linhas seguem até o ponto de fuga fora da folha
        if (!o.lock) for (i in 1..o.n) if (!o.far(i)) { val v = o.vp(i); if (v[0] in 0f..w && v[1] in 0f..h) continue; p.color = VpInk.a(VpInk.c[i - 1], o.alpha * .35f); for (l in rays[i - 1]) c.drawLine(v[0], v[1], l[0], l[1], p) }
        o.line(if (o.lock) 0f else -w * 3, if (o.lock) 0f else -h * 3, if (o.lock) w else w * 4, if (o.lock) h else h * 4)?.let { p.color = VpInk.a(VpInk.hor, max(.55f, o.alpha)); p.strokeWidth = d * 2f / scale; c.drawLine(it[0], it[1], it[2], it[3], p) }
        c.restore(); if (o.lock) return
        for (i in spots(o)) { val s = at(m, spot(o, i)); if (inView(s)) knob(c, s[0], s[1], i, drag == i) else edge(s).let { e -> arrow(c, e, i) } } }
    private fun at(m: Matrix, v: FloatArray): FloatArray { q[0] = v[0]; q[1] = v[1]; m.mapPoints(q); return q.copyOf() }
    private fun inView(s: FloatArray) = s[0] > cv.insL && s[0] < cv.width - cv.insR && s[1] > cv.insT && s[1] < cv.height - cv.insB
    private fun ink(i: Int) = if (i == 0) VpInk.hor else VpInk.c[i - 1]
    private fun knob(c: Canvas, x: Float, y: Float, i: Int, on: Boolean) = knob(c, p, a.den, x, y, ink(i), if (i == 0) "↕" else "$i", on)
    /** Ponto fora da vista: marca na beirada, com o número. Tocar nela mostra os pontos. */
    private fun edge(s: FloatArray): FloatArray { val m = 22 * a.den; val y = s[1].coerceIn(cv.insT + m, cv.height - cv.insB - m); val b = pill?.takeIf { y > it.top - m }?.let { it.right - cv.insL } ?: 0f; return floatArrayOf(s[0].coerceIn(cv.insL + m + b, cv.width - cv.insR - m), y, s[0], s[1]) }
    private fun arrow(c: Canvas, e: FloatArray, i: Int) { val d = a.den; val t = atan2(e[3] - e[1], e[2] - e[0]); p.style = Paint.Style.FILL; p.color = ink(i); val r = 12 * d; c.drawCircle(e[0], e[1], r, p); val h = Path(); h.moveTo(e[0] + cos(t) * (r + 8 * d), e[1] + sin(t) * (r + 8 * d)); h.lineTo(e[0] + cos(t + .6f) * r, e[1] + sin(t + .6f) * r); h.lineTo(e[0] + cos(t - .6f) * r, e[1] + sin(t - .6f) * r); h.close(); c.drawPath(h, p); word(c, p, d, e[0], e[1], if (i == 0) "↕" else "$i", -1) }

    /* ---------- toque ---------- */
    private var held = false; private var m0: String? = null
    override fun touch(e: MotionEvent, inv: Matrix, scale: Float, palm: Boolean): Boolean { val o = g
        if (e.actionMasked == MotionEvent.ACTION_DOWN) { held = false; drag = -1; if (o == null || !o.on || o.lock || palm) return false; val m = Matrix(); inv.invert(m); val r = 24 * a.den; var best = r; var out = false
            for (i in spots(o)) { var s = at(m, spot(o, i)); val far = !inView(s); if (far) s = edge(s); val d = hypot(s[0] - e.x, s[1] - e.y); if (d < best) { best = d; drag = i; out = far } }
            if (drag < 0) return false; held = true; if (out) { drag = -1; reveal(); return true }; q[0] = e.x; q[1] = e.y; inv.mapPoints(q); val s = spot(o, drag); gx = s[0] - q[0]; gy = s[1] - q[1]; m0 = o.encode(); cv.invalidate(); return true }
        if (!held) return false
        when (e.actionMasked) { MotionEvent.ACTION_MOVE -> if (drag >= 0 && o != null) { q[0] = e.x; q[1] = e.y; inv.mapPoints(q); o.move(drag, q[0] + gx, q[1] + gy); rul = o.ruler(); cv.invalidate(); onMove() }
            MotionEvent.ACTION_CANCEL -> { if (drag >= 0) m0?.let { Guide.decode(it) }?.let { g = it }; drag = -1; changed() }
            MotionEvent.ACTION_UP -> { if (drag >= 0) changed(); drag = -1 } }
        return true }
    private var onMove: () -> Unit = {}
    /** Afasta a vista até os pontos de fuga aparecerem. */
    fun reveal() { val o = g ?: return; var x0 = 0f; var y0 = 0f; var x1 = o.w.toFloat(); var y1 = o.h.toFloat(); for (i in spots(o)) { val v = spot(o, i); x0 = min(x0, v[0]); x1 = max(x1, v[0]); y0 = min(y0, v[1]); y1 = max(y1, v[1]) }; cv.frame(x0, y0, x1, y1); wide = true }
    /** Travou a guia depois de ver os pontos: a folha volta a encher a tela. */
    private fun back() { if (g?.lock == true && wide) { wide = false; cv.fit() } }
    private var wide = false

    /* ---------- botões sobre a tela ---------- */
    fun attach(r: FrameLayout) { root = r; views() }
    private fun views() { val r = root ?: return; pill?.let { r.removeView(it) }; pill = null; val o = g ?: return
        pill = a.col { background = rect(Th.p.panel, a.dp(24).toFloat(), Th.p.line); elevation = a.dp(4).toFloat(); setPadding(a.dp(2), a.dp(4), a.dp(2), a.dp(4)); isClickable = true
            addView(a.icon("persp", "Mostrar a guia", o.on) { flip { it.on = !it.on }; a.hint(if (g!!.on) "Guia ligada" else "Guia escondida") })
            if (o.on) { addView(a.icon("snap", "Traço segue a perspectiva", o.snap) { flip { it.snap = !it.snap }; a.hint(if (g!!.snap) "O traço vai para o ponto de fuga mais próximo da direção da sua mão" else "Traço livre") }); addView(a.icon(if (o.lock) "lock" else "unlock", "Travar a guia", o.lock) { flip { it.lock = !it.lock }; back(); a.hint(if (g!!.lock) "Guia travada" else "Arraste os pontos coloridos") }) }
            addView(a.icon("tune", "Ajustar a guia") { dialog() }) }
        r.addView(pill, r.indexOfChild(cv) + 1, FrameLayout.LayoutParams(WC, WC, Gravity.BOTTOM or Gravity.START)); place() }
    private fun flip(k: (Guide) -> Unit) { g?.let(k); changed(); views() }
    fun place() { val v = pill ?: return; val q = v.layoutParams as FrameLayout.LayoutParams; q.setMargins(cv.insL.toInt() + a.dp(8), 0, 0, a.dp(8)); v.layoutParams = q }

    /* ---------- janela ---------- */
    fun dialog() { if (g == null) take(Guide.ready(Guide.Ready.QUARTO, ed.w, ed.h)); if (!g!!.on) flip { it.on = true }; val d = a.sheet("Guia de perspectiva", dim = false) { d -> val bars = ArrayList<() -> Unit>(); fun o() = g!!
            fun sync() { for (b in bars) b() }
            fun all() { changed(); views(); sync() }
            addView(context.head("Começar por um pronto")); addView(Flow(context, context.dp(6)).apply { setPadding(context.dp(8), 0, context.dp(8), context.dp(4)); for (r in Guide.Ready.values()) addView(context.btn(r.label) { take(Guide.ready(r, ed.w, ed.h)); sync() }) }, lp(MP, WC))
            addView(context.head("Pontos de fuga")); addView(context.segs(listOf("1 ponto", "2 pontos", "3 pontos"), { o().n - 1 }, bars) { o().points(it + 1); all() })
            addView(context.toggle("Traço segue a perspectiva", o().snap) { o().snap = it; all() }); addView(context.toggle("Travar a guia", o().lock) { o().lock = it; all(); back() })
            fun bar(n: String, lo: Float, hi: Float, u: String, get: () -> Float, set: (Float) -> Unit) { val f = Fill(context, n, lo, hi, get(), u, done = { changed() }) { set(it); key = ""; rul = g?.ruler(); cv.invalidate() }; bars.add { f.value = get() }; addView(f) }
            bar("Altura do horizonte", -50f, 150f, "%", { (1 - o().hy / o().h) * 100 }) { v -> val l = o(); val x = l.hx; l.move(0, x, l.h * (1 - v / 100)) }; bar("Linhas", 4f, 60f, "", { o().dens.toFloat() }) { o().dens = it.roundToInt() }; bar("Opacidade", 5f, 100f, "%", { o().alpha * 100 }) { o().alpha = it / 100 }; bar("Inclinação", -45f, 45f, "°", { o().roll }) { o().tilt(it) }
            addView(context.item("Mostrar os pontos de fuga", "Afasta a vista até eles aparecerem", icon = "fit") { d.dismiss(); reveal() }, lp(MP, WC)); addView(context.item("Lições de perspectiva", "Aprenda e traga a guia da lição para cá", icon = "persp") { d.dismiss(); a.openLessons() }, lp(MP, WC)); addView(context.item("Remover a guia", "O desenho não muda", icon = "trash") { d.dismiss(); remove() }, lp(MP, WC)); onMove = { sync() } }
        d.setOnDismissListener { onMove = {} }; d.window?.setGravity(Gravity.BOTTOM or Gravity.END) }
    val state get() = g.let { if (it == null) "1, 2 ou 3 pontos de fuga sobre o desenho" else if (it.on) "Ligada, ${it.n} ${if (it.n == 1) "ponto" else "pontos"} de fuga" else "Escondida" }
}

/** Alça redonda com número. */
fun knob(c: Canvas, p: Paint, d: Float, x: Float, y: Float, ink: Int, t: String, on: Boolean) { val r = (if (on) 15 else 12) * d; p.style = Paint.Style.FILL; p.color = -1; c.drawCircle(x, y, r + 2 * d, p); p.color = ink; c.drawCircle(x, y, r, p); word(c, p, d, x, y, t, -1) }
fun word(c: Canvas, p: Paint, d: Float, x: Float, y: Float, t: String, ink: Int, size: Float = 13f) { p.style = Paint.Style.FILL; p.color = ink; p.textSize = size * d; p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = true; c.drawText(t, x, y - (p.ascent() + p.descent()) / 2, p); p.textAlign = Paint.Align.LEFT; p.isFakeBoldText = false }
/** Escolha única em botões lado a lado. */
fun android.content.Context.segs(names: List<String>, get: () -> Int, marks: MutableList<() -> Unit>, set: (Int) -> Unit) = row { background = rect(Th.p.raised, dp(8).toFloat(), Th.p.line); setPadding(dp(3), dp(3), dp(3), dp(3)); layoutParams = lp(MP, WC).apply { setMargins(dp(8), dp(3), dp(8), dp(5)) }
    val bs = names.mapIndexed { i, n -> label(n, 14f, bold = true).apply { gravity = Gravity.CENTER; isClickable = true; isFocusable = true; contentDescription = n; maxLines = 1; setOnClickListener { if (get() != i) set(i); for (m in marks) m() } }.also { addView(it, lp(0, dp(44), 1f)) } }
    val m = { for ((i, b) in bs.withIndex()) { val on = get() == i; b.isSelected = on; b.background = if (on) rect(Th.p.accent, dp(6).toFloat()) else pressable(); b.setTextColor(if (on) Th.p.onAccent else Th.p.text) } }; marks.add(m); m() }
