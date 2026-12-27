package app.nanquim.ui

import android.content.Context
import android.graphics.*
import android.view.*
import app.nanquim.engine.*

/** Traduz eventos do Android nos sinais dos botões da caneta. */
object PenSig {
    fun of(e: MotionEvent): Set<String> { val b = e.buttonState; val s = HashSet<String>()
        if (b and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_SECONDARY) != 0) s.add("B1")
        if (b and (MotionEvent.BUTTON_STYLUS_SECONDARY or MotionEvent.BUTTON_TERTIARY) != 0) s.add("B2")
        if (b and MotionEvent.BUTTON_BACK != 0) s.add("B4"); if (b and MotionEvent.BUTTON_FORWARD != 0) s.add("B5")
        if (e.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER) s.add("E"); return s }
    /** Alguns fabricantes mandam o botão como tecla; o nome do aparelho entra no sinal para não capturar um teclado comum. */
    fun of(e: KeyEvent): String? { val k = e.keyCode; if (k in 308..311) return "K$k"; if (KeyEvent.isModifierKey(k) || k == 0) return null
        return "K$k" + (if (e.isCtrlPressed) "c" else "") + (if (e.isShiftPressed) "s" else "") + (if (e.isAltPressed) "a" else "") + "@" + (e.device?.name ?: "") }
}

/** Desenho da caneta com os dois botões; o que estiver apertado acende. */
class PenButtonsView(x: Context, private val keys: PenKeys, private val on: (String) -> Unit) : View(x) {
    private val p = Paint(1); private var now = setOf<String>(); private val kd = HashSet<String>()
    init { contentDescription = "Área de teste dos botões da caneta"; background = rect(Th.p.raised, dp(8).toFloat()) }
    override fun onMeasure(a: Int, b: Int) = setMeasuredDimension(MeasureSpec.getSize(a), dp(132))
    fun key(e: KeyEvent): Boolean { val s = PenSig.of(e) ?: return false; if (e.keyCode == KeyEvent.KEYCODE_BACK && !keys.has(s) && !grab) return false; if (e.action == KeyEvent.ACTION_DOWN) { if (kd.add(s)) on(s) } else kd.remove(s); invalidate(); return true }
    var grab = false
    private fun see(e: MotionEvent): Boolean { val t = e.getToolType(0); if (t == MotionEvent.TOOL_TYPE_FINGER) return false; val n = PenSig.of(e); for (s in n) if (s !in now) on(s); now = n; invalidate(); return true }
    override fun onHoverEvent(e: MotionEvent) = see(e)
    override fun onGenericMotionEvent(e: MotionEvent) = see(e) || super.onGenericMotionEvent(e)
    @Suppress("ClickableViewAccessibility") override fun onTouchEvent(e: MotionEvent): Boolean { parent.requestDisallowInterceptTouchEvent(true); see(e); return true }
    private fun lit(i: Int) = keys.keys[i].signals.any { it in now || it in kd }
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val y = dp(46).toFloat(); val h = dp(13).toFloat(); val l = w * .1f; val r = w * .92f; val tip = dp(44); val rr = dp(4).toFloat()
        p.style = Paint.Style.FILL; p.color = Th.p.text; val q = Path(); q.moveTo(l, y); q.lineTo(l + tip, y - h); q.lineTo(r - h, y - h); q.arcTo(RectF(r - 2 * h, y - h, r, y + h), -90f, 180f); q.lineTo(l + tip, y + h); q.close(); c.drawPath(q, p)
        p.color = Th.p.raised; c.drawRect(l + tip, y - h, l + tip + dp(2), y + h, p)
        val bw = (w * .15f).coerceAtMost(dp(76).toFloat()); val x0 = l + tip + dp(18)
        for (i in 0..1) { val a = x0 + i * (bw + dp(6)); val o = lit(i); p.style = Paint.Style.FILL; p.color = if (o) Th.p.accent else Th.p.panel; if (o) { p.color = Th.soft(90); c.drawCircle(a + bw / 2, y, bw * .62f, p); p.color = Th.p.accent }; c.drawRoundRect(a, y - dp(6), a + bw, y + dp(6), rr, rr, p)
            p.color = if (o) Th.p.accent else Th.p.muted; p.strokeWidth = dp(1).toFloat(); val tx = if (i == 0) a + bw * .3f else a + bw * .7f; c.drawLine(tx, y + dp(9), tx, y + dp(36), p); p.textSize = 13 * resources.displayMetrics.scaledDensity; p.textAlign = if (i == 0) Paint.Align.RIGHT else Paint.Align.LEFT; p.color = Th.p.text; c.drawText(if (i == 0) "de baixo" else "de cima", if (i == 0) tx + dp(14) else tx - dp(14), y + dp(54), p) }
        p.textAlign = Paint.Align.LEFT
    }
}
