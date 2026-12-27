package app.nanquim.ui

import android.content.Context
import android.graphics.*
import android.graphics.drawable.*
import android.view.*
import android.widget.*
import kotlin.math.*

/** Modo Tutorial: o próximo toque explica o botão em vez de acioná-lo. Funciona também dentro de menus e janelas, que passam por TutBox. */
object Tut {
    var on = false
        private set
    var ctx: String? = null                      // menu aberto, para diferenciar itens de mesmo nome
    var extra: (View, String) -> Help.Tip? = { _, _ -> null }
    var changed: () -> Unit = {}
    var show: (View, Help.Tip, Boolean) -> Unit = { _, _, _ -> }
    private var hit: View? = null; private var sx = 0f; private var sy = 0f; private var ly = 0f; private var roll: View? = null; private var rolled = false; private var eat = false

    fun set(v: Boolean) { if (on == v) return; on = v; changed() }
    fun reset() { on = false; ctx = null; hit = null; eat = false }

    /** Verdadeiro quando o gesto foi consumido pelo tutorial. */
    fun touch(root: View, e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) { eat = on; if (eat) { hit = find(root, e.x, e.y); sx = e.x; sy = e.y; ly = e.y; rolled = false; roll = hit; while (roll != null && roll !is ScrollView) roll = roll!!.parent as? View; hit?.isPressed = false } }
        if (!eat) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> { if (!rolled && hypot(e.x - sx, e.y - sy) > root.dp(12)) rolled = true; if (rolled) roll?.scrollBy(0, (ly - e.y).toInt()); ly = e.y }
            MotionEvent.ACTION_UP -> { val v = hit; hit = null; if (!rolled && v != null) explain(v) }
            MotionEvent.ACTION_CANCEL -> hit = null
        }
        if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) eat = false
        return true
    }
    fun name(v: View): String? { v.contentDescription?.let { if (it.isNotBlank()) return it.toString() }; if (v is TextView) return v.text.toString().ifBlank { null }; if (v is ViewGroup) for (i in 0 until v.childCount) name(v.getChildAt(i))?.let { return it }; return null }
    fun tip(v0: View): Pair<View, Help.Tip>? { var v: View? = v0; while (v != null) { if (own(v)) name(v)?.let { n -> (Help.find(n, ctx) ?: extra(v!!, n))?.let { return v!! to it } }; v = v.parent as? View }; return null }
    private fun own(v: View) = v.isClickable || v.isFocusable || v.contentDescription != null
    private fun explain(v: View) { val t = tip(v); if (t == null) { return }; if (t.second.name == "Tutorial") { set(false); return }; set(false); glow(t.first); show(t.first, t.second, t.second.opens) }

    /** O filho mais fundo e mais à frente sob o dedo, respeitando rolagem, translação e escala. */
    private fun find(v: View, x: Float, y: Float): View? {
        if (v is ViewGroup) for (i in v.childCount - 1 downTo 0) { val c = v.getChildAt(i); if (c.visibility != View.VISIBLE || c.alpha < .05f) continue; val p = floatArrayOf(x + v.scrollX - c.left, y + v.scrollY - c.top); if (!c.matrix.isIdentity) { val m = Matrix(); c.matrix.invert(m); m.mapPoints(p) }
            if (p[0] < 0 || p[1] < 0 || p[0] >= c.width || p[1] >= c.height) continue; val f = find(c, p[0], p[1]); if (f != null) return f }
        return if (own(v)) v else null
    }
    private fun glow(v: View) { val g = GradientDrawable().apply { setColor(0); setStroke(v.dp(2), Th.p.accent); cornerRadius = v.dp(8).toFloat(); setBounds(v.scrollX, v.scrollY, v.scrollX + v.width, v.scrollY + v.height) }; v.overlay.add(g); v.postDelayed({ v.overlay.remove(g) }, 2600) }
}

/** Embrulho das janelas soltas (menus e caixas), para o tutorial alcançar os itens delas. */
class TutBox(x: Context, child: View) : FrameLayout(x) {
    init { addView(child, LayoutParams(MP, WC)) }
    override fun dispatchTouchEvent(e: MotionEvent) = Tut.touch(this, e) || super.dispatchTouchEvent(e)
}
