package app.nanquim.ui

import android.content.Context
import android.graphics.*
import android.view.*
import app.nanquim.engine.*
import kotlin.math.*

/** Os pontos por cima do corpo 3D. Tocar perto de um ponto escolhe e arrasta; tocar fora passa para o modelo, que gira. Ficam numa camada separada, por isso não saem na imagem de referência. */
class Grips(x: Context, private val eye: () -> Cam3.View?) : View(x) {
    var frame: Doll.Frame? = null; set(v) { field = v; invalidate() }
    var sel: Grip? = null; set(v) { field = v; invalidate() }
    /** O ponto foi escolhido; arrastou até to a partir da pose do começo; soltou. */
    var pick: (Grip) -> Unit = {}; var drag: (Grip, Stance, FloatArray) -> Unit = { _, _, _ -> }; var end: () -> Unit = {}
    private val p = Paint(1); private val t = Paint(1).apply { textSize = 13 * resources.displayMetrics.scaledDensity; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    private var id = -1; private var start: Stance? = null; private var ox = 0f; private var oy = 0f; private var deep = 0f; private var dx = 0f; private var dy = 0f; private var far = false; private var view: Cam3.View? = null
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    /** Onde cada ponto aparece, em px, e a distância até a câmera. */
    private fun spots(v: Cam3.View): List<Pair<Grip, FloatArray>> { val k = frame?.fk ?: return listOf(); return Grip.values().map { g -> val s = v.screen(g.at(k)); g to floatArrayOf(s[0] * width, s[1] * height, s[2]) } }
    override fun onDraw(c: Canvas) { val v = eye() ?: return; val a = spots(v); if (a.isEmpty()) return; val mid = a.first { it.first == Grip.PEITO }.second[2]; val r = dp(8).toFloat()
        for ((g, s) in a.sortedByDescending { it.second[2] }) { val on = g == sel; val q = if (on) r * 1.45f else r; val back = s[2] > mid + .12f && !on
            p.style = Paint.Style.FILL; p.color = if (on) Th.p.accent else Color.WHITE; p.alpha = if (back) 90 else if (on) 255 else 215; c.drawCircle(s[0], s[1], q, p); p.style = Paint.Style.STROKE; p.strokeWidth = dp(2).toFloat(); p.color = if (on) Color.WHITE else 0xff24381c.toInt(); p.alpha = if (back) 110 else 255; c.drawCircle(s[0], s[1], q, p); if (!on) { p.style = Paint.Style.FILL; c.drawCircle(s[0], s[1], q * .3f, p) } }
        val s = a.firstOrNull { it.first == sel }?.second ?: return; val n = sel!!.label; val w = t.measureText(n); val h = dp(26); val left = (if (s[0] + dp(22) + w + dp(16) > width) s[0] - dp(22) - w - dp(16) else s[0] + dp(22)); val top = (s[1] - h / 2).coerceIn(0f, max(0f, height - h.toFloat()))
        p.style = Paint.Style.FILL; p.color = Th.p.panel; p.alpha = 235; c.drawRoundRect(left, top, left + w + dp(16), top + h, dp(6).toFloat(), dp(6).toFloat(), p); t.color = Th.p.text; c.drawText(n, left + dp(8), top + h / 2 - (t.ascent() + t.descent()) / 2, t) }
    override fun onTouchEvent(e: MotionEvent): Boolean { when (e.actionMasked) {
        MotionEvent.ACTION_DOWN -> { val f = frame; val v = eye(); if (f == null || v == null || e.buttonState and MotionEvent.BUTTON_PRIMARY.inv() != 0) return false; val near = dp(if (e.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER) 28 else 18).toFloat(); fun d(s: FloatArray) = hypot(s[0] - e.x, s[1] - e.y)
            // o escolhido tem preferência; entre dois juntos, vale o mais perto do toque, com vantagem para o da frente
            val b = spots(v).filter { d(it.second) < near }.minByOrNull { (g, s) -> d(s) + s[2] * dp(12) - (if (g == sel) dp(6) else 0) } ?: return false; parent.requestDisallowInterceptTouchEvent(true); id = e.getPointerId(0); start = f.stance; view = v; far = false; dx = e.x; dy = e.y; ox = b.second[0] - e.x; oy = b.second[1] - e.y; deep = b.second[2]; sel = b.first; pick(b.first) }
        MotionEvent.ACTION_MOVE -> { val i = e.findPointerIndex(id); val g = sel; val s = start; val v = view; if (i >= 0 && g != null && s != null && v != null) { val x = e.getX(i); val y = e.getY(i); if (far || hypot(x - dx, y - dy) > dp(5)) { far = true; drag(g, s, v.world((x + ox) / width, (y + oy) / height, deep)) } } }
        MotionEvent.ACTION_POINTER_UP -> if (e.getPointerId(e.actionIndex) == id) stop()
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> stop() }
        return true }
    private fun stop() { if (id >= 0 && far) end(); id = -1; start = null; view = null }
}
