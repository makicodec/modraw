package app.nanquim.ui

import android.content.Context
import android.graphics.*
import android.view.*
import app.nanquim.engine.*
import kotlin.math.*

/** Os nomes dos músculos à vista, em duas colunas, com uma linha até cada um. Some enquanto o modelo se move. */
class Names(x: Context) : View(x) {
    /** Um nome na tela: o músculo e o lugar dele (de 0 a 1). */
    class Tag(val mus: Int, val text: String, val x: Float, val y: Float, val near: Float)
    var tags: List<Tag> = listOf(); set(v) { field = v; place(); invalidate() }
    var sel = -1; set(v) { field = v; invalidate() }; var pick: (Int) -> Unit = {}
    private class Put(val t: Tag, val r: RectF, val left: Boolean); private var put = listOf<Put>(); private val p = Paint(1); private val d = resources.displayMetrics
    private val font = Paint(1).apply { textSize = 12.5f * d.scaledDensity; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }; private val row get() = font.textSize * 1.5f
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onSizeChanged(a: Int, b: Int, c: Int, e: Int) = place()
    /** Cada nome vai para o lado mais perto, na altura do músculo; os que se encostam se afastam. */
    private fun place() { val w = width; val h = height; if (w == 0 || tags.isEmpty()) { put = listOf(); return }; val top = dp(8).toFloat(); val low = h - dp(68).toFloat(); val most = max(1, ((low - top) / row).toInt()); val sides = listOf(ArrayList<Tag>(), ArrayList()); val mid = tags.map { it.x }.sorted()[tags.size / 2]
        for (t in tags) sides[if (t.x < mid) 0 else 1].add(t); while (sides[0].size > sides[1].size + 1) sides[1].add(sides[0].maxByOrNull { it.x }!!.also { sides[0].remove(it) }); while (sides[1].size > sides[0].size + 1) sides[0].add(sides[1].minByOrNull { it.x }!!.also { sides[1].remove(it) })
        put = sides.flatMapIndexed { s, all -> val a = all.sortedByDescending { it.near }.take(most).sortedBy { it.y }; val y = FloatArray(a.size) { a[it].y * h - row / 2 }; var last = top - row; for (i in y.indices) { y[i] = max(y[i], last + row); last = y[i] }; last = low; for (i in y.indices.reversed()) { y[i] = min(y[i], last - row); last = y[i] }
            a.mapIndexed { i, t -> val n = font.measureText(t.text) + dp(12); Put(t, if (s == 0) RectF(dp(6).toFloat(), y[i], dp(6) + n, y[i] + row) else RectF(w - dp(6) - n, y[i], w - dp(6).toFloat(), y[i] + row), s == 0) } } }
    override fun onDraw(c: Canvas) { val ink = Th.p.text; val back = Th.p.panel
        for (q in put) { val on = q.t.mus == sel; val x = q.t.x * width; val y = q.t.y * height; val a = if (q.left) q.r.right else q.r.left; val m = q.r.centerY(); val b = a + (if (q.left) dp(10) else -dp(10)); for (z in 0..1) { p.style = Paint.Style.STROKE; p.strokeWidth = if (z == 0) dp(3).toFloat() else dp(1) * (if (on) 2f else 1.1f); p.color = if (z == 0) back else if (on) Th.p.accent else ink; p.alpha = if (z == 0) 150 else 230; c.drawLine(a, m, b, m, p); c.drawLine(b, m, x, y, p) }; p.style = Paint.Style.FILL; p.color = if (on) Th.p.accent else ink; c.drawCircle(x, y, dp(3).toFloat(), p) }
        for (q in put) { val on = q.t.mus == sel; p.style = Paint.Style.FILL; p.color = if (on) Th.p.accent else back; p.alpha = if (on) 255 else 225; c.drawRoundRect(q.r.left, q.r.top + 1, q.r.right, q.r.bottom - 1, dp(5).toFloat(), dp(5).toFloat(), p); font.color = if (on) Th.p.onAccent else ink; c.drawText(q.t.text, q.r.left + dp(6), q.r.centerY() - (font.ascent() + font.descent()) / 2, font) } }
    private var down: Put? = null
    override fun onTouchEvent(e: MotionEvent): Boolean { when (e.actionMasked) { MotionEvent.ACTION_DOWN -> { down = put.firstOrNull { it.r.contains(e.x, e.y) }; return down != null }; MotionEvent.ACTION_UP -> { down?.let { if (it.r.contains(e.x, e.y)) pick(it.t.mus) }; down = null } }; return true }
    companion object {
        /** Quais músculos aparecem de verdade nesta vista: virados para a câmera, dentro da tela e sem nada na frente. Demora um pouco; chame fora da linha da tela. */
        fun find(k: MuscleKit, m: Mesh3, v: Cam3.View, asp: Float): List<Tag> { val r = HashMap<Int, Tag>(); val eye = v.world(.5f, .5f, 0f); for (s in k.spots) { val g = s.at * 3; val q = floatArrayOf(m.pos[g], m.pos[g + 1], m.pos[g + 2]); val z = v.screen(q); if (z[0] < .03f || z[0] > .97f || z[1] < .02f || z[1] > .98f) continue; val to = V3.sub(eye, q); val far = V3.len(to); val d = V3.norm(to); val f = m.nor[g] * d[0] + m.nor[g + 1] * d[1] + m.nor[g + 2] * d[2]; if (f < .22f) continue
                val near = f / far; val was = r[s.mus]; if (was != null && was.near >= near) continue; val o = floatArrayOf(q[0] + m.nor[g] * .002f, q[1] + m.nor[g + 1] * .002f, q[2] + m.nor[g + 2] * .002f); if (Ray3.hit(m, o, d, far, true) >= 0) continue; r[s.mus] = Tag(s.mus, k.list[s.mus].name, z[0], z[1], near) }; return r.values.toList() }
    }
}
