package app.nanquim.ui

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.InputType
import android.view.*
import android.widget.*
import kotlin.math.*

/** Tema: cinco paletas verdes trocáveis nas preferências. */
class Pal(val name: String, val bg: Int, val panel: Int, val raised: Int, val line: Int, val text: Int, val muted: Int, val accent: Int, val onAccent: Int, val light: Boolean, ink: Int = 0) {
    /** O destaque em letras: no Matchá o verde dos botões é claro demais para ler. */
    val ink = if (ink != 0) ink else accent
    /** Cinza neutro em volta do desenho, para não enganar o olho na escolha das cores. */
    val mat = if (light) 0xffbdbdbd.toInt() else 0xff3a3a3a.toInt()
}

object Th {
    private fun c(s: String) = Color.parseColor(s)
    val all = listOf(
        Pal("Jade", c("#121614"), c("#1B211E"), c("#27302B"), c("#36413B"), c("#E6EEE9"), c("#93A39A"), c("#35C58A"), c("#06170F"), false),
        Pal("Musgo", c("#15170F"), c("#1F2217"), c("#2C3021"), c("#3E4430"), c("#ECEEDF"), c("#A1A68C"), c("#A9BF4C"), c("#141703"), false),
        Pal("Esmeralda", c("#0B1714"), c("#10231E"), c("#17322B"), c("#23483E"), c("#E2F2EC"), c("#86AA9D"), c("#1CC796"), c("#03170F"), false),
        Pal("Sálvia", c("#DDE5DC"), c("#F1F5EF"), c("#FFFFFF"), c("#C3CFC2"), c("#1F2B22"), c("#5F7064"), c("#3F7D52"), c("#FFFFFF"), true),
        Pal("Matchá", c("#EEF3DC"), c("#F2F2F2"), c("#FFFFFF"), c("#CFCFCF"), c("#24381C"), c("#4F6F35"), c("#8DAD55"), c("#24381C"), true, c("#4F6F35"))
    )
    var p = all[4]
    fun load(x: Context) { p = all[x.getSharedPreferences("nq", 0).getInt("theme", 4).coerceIn(0, all.size - 1)] }
    fun soft(a: Int = 48) = (p.accent and 0xffffff) or (a shl 24)
}

val Context.den get() = resources.displayMetrics.density
fun Context.dp(v: Float) = (v * den).roundToInt()
fun Context.dp(v: Int) = (v * den).roundToInt()
fun View.dp(v: Int) = context.dp(v)

fun rect(fill: Int, r: Float = 0f, stroke: Int = 0, sw: Int = 1) = GradientDrawable().apply { setColor(fill); cornerRadius = r; if (stroke != 0) setStroke(sw, stroke) }
fun Context.pressable(base: Int = 0, r: Float = 6 * den): StateListDrawable = StateListDrawable().apply {
    addState(intArrayOf(android.R.attr.state_pressed), rect(Th.soft(90), r)); addState(intArrayOf(android.R.attr.state_focused), rect(base, r, Th.p.accent, dp(2)))
    addState(intArrayOf(android.R.attr.state_hovered), rect(Th.soft(36), r)); addState(intArrayOf(), rect(base, r))
}

fun lp(w: Int, h: Int, wt: Float = 0f, m: Int = 0) = LinearLayout.LayoutParams(w, h, wt).apply { setMargins(m, m, m, m) }
const val MP = ViewGroup.LayoutParams.MATCH_PARENT
const val WC = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.col(f: LinearLayout.() -> Unit = {}) = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; f() }
fun Context.row(f: LinearLayout.() -> Unit = {}) = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; f() }
fun Context.label(s: String, size: Float = 13f, color: Int = Th.p.text, bold: Boolean = false) = TextView(this).apply {
    text = s; textSize = size; setTextColor(color); if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); includeFontPadding = true
}
fun Context.head(s: String) = label(s, 13f, Th.p.muted, true).apply { setPadding(dp(10), dp(12), dp(10), dp(4)) }
fun Context.btn(s: String, primary: Boolean = false, f: () -> Unit) = label(s, 14f, if (primary) Th.p.onAccent else Th.p.text, true).apply {
    gravity = Gravity.CENTER; minHeight = dp(44); setPadding(dp(14), dp(6), dp(14), dp(6)); isClickable = true; isFocusable = true
    background = if (primary) StateListDrawable().apply { addState(intArrayOf(android.R.attr.state_pressed), rect(Th.p.muted, 6 * den)); addState(intArrayOf(), rect(Th.p.accent, 6 * den)) } else pressable(Th.p.raised)
    setOnClickListener { f() }
}
/** Item de menu/lista. */
fun Context.item(s: String, sub: String? = null, on: Boolean = false, icon: String? = null, f: () -> Unit) = row {
    isClickable = true; isFocusable = true; background = pressable(if (on) Th.soft() else 0, 4 * den); minimumHeight = dp(44); setPadding(dp(10), dp(4), dp(10), dp(4))
    if (icon != null) addView(ImageView(context).apply { setImageDrawable(Icon(icon, Th.p.text)); layoutParams = lp(dp(22), dp(22)).apply { rightMargin = dp(10) } })
    addView(col { addView(label(s, 14f)); if (sub != null) addView(label(sub, 12f, Th.p.muted)) }, lp(0, WC, 1f))
    if (on) addView(ImageView(context).apply { setImageDrawable(Icon("check", Th.p.accent)) }, lp(dp(18), dp(18)))
    setOnClickListener { f() }
}
fun Context.icon(name: String, desc: String, on: Boolean = false, size: Int = 44, f: (View) -> Unit) = IconBtn(this, name, desc, size).apply { isSelected = on; setOnClickListener { f(it) } }

class IconBtn(x: Context, name: String, desc: String, size: Int) : View(x) {
    private var ic = Icon(name, Th.p.text)
    private val pt = Paint(1)
    init { contentDescription = desc; isClickable = true; isFocusable = true; tooltipText = desc; layoutParams = lp(dp(size), dp(size)); background = x.pressable(); springy(.88f) }
    fun set(name: String) { ic = Icon(name, Th.p.text); invalidate() }
    override fun setSelected(s: Boolean) { super.setSelected(s); invalidate() }
    override fun setEnabled(e: Boolean) { super.setEnabled(e); alpha = if (e) 1f else .5f }
    override fun onDraw(c: Canvas) {
        if (isSelected) { pt.color = Th.p.accent; val m = dp(3).toFloat(); c.drawRoundRect(m, m, width - m, height - m, dp(6).toFloat(), dp(6).toFloat(), pt) }
        ic.color = if (isSelected) Th.p.onAccent else Th.p.text
        val s = dp(22); val l = (width - s) / 2; val t = (height - s) / 2; ic.setBounds(l, t, l + s, t + s); ic.draw(c)
    }
}

/** Slider preenchido à moda do Krita: rótulo e valor dentro da barra; toque longo digita o número. */
class Fill(x: Context, private val name: String, private val min: Float, private val max: Float, v: Float, private val unit: String = "", private val curve: Float = 1f, private val dec: Int = 0, private val done: ((Float) -> Unit)? = null, private val f: (Float) -> Unit) : View(x) {
    var value = v
        set(q) { field = q.coerceIn(min, max); invalidate() }
    private val p = Paint(1); private val t = Paint(1).apply { textSize = 13 * resources.displayMetrics.scaledDensity }
    private var moved = false; private var dx = 0f; private var dy = 0f; private var long = false; private var claimed = false
    private val lp = Runnable { if (!moved) { long = true; type() } }
    init { minimumHeight = dp(36); isFocusable = true; contentDescription = name; layoutParams = lp(MP, dp(36)).apply { setMargins(dp(8), dp(3), dp(8), dp(3)) } }
    private fun frac() = ((value - min) / (max - min)).coerceIn(0f, 1f).pow(1 / curve)
    private fun txt() = (if (dec == 0) value.roundToInt().toString() else String.format("%.${dec}f", value)) + unit
    override fun onMeasure(a: Int, b: Int) { setMeasuredDimension(getDefaultSize(dp(150), a), resolveSize(dp(36), b)) }
    override fun onDraw(c: Canvas) {
        val r = dp(5).toFloat(); val w = width.toFloat(); val h = height.toFloat()
        p.style = Paint.Style.FILL; p.color = Th.p.raised; c.drawRoundRect(0f, 0f, w, h, r, r, p)
        c.save(); c.clipRect(0f, 0f, w * frac(), h); p.color = Th.soft(120); c.drawRoundRect(0f, 0f, w, h, r, r, p); c.restore()
        p.color = Th.p.accent; val fx = (w * frac()).coerceIn(dp(2).toFloat(), w - dp(1)); c.drawRect(fx - dp(2), dp(4).toFloat(), fx, h - dp(4), p)
        if (isFocused) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(2).toFloat(); c.drawRoundRect(1f, 1f, w - 1, h - 1, r, r, p) }
        val y = h / 2 - (t.ascent() + t.descent()) / 2; t.color = Th.p.text; val vs = txt(); val vw = t.measureText(vs); c.drawText(vs, w - vw - dp(8), y, t)
        var n = name; val room = w - vw - dp(24); if (t.measureText(n) > room) { while (n.length > 2 && t.measureText("$n…") > room) n = n.dropLast(1); n = n.trimEnd() + "…" }; c.drawText(n, dp(8).toFloat(), y, t)
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { dx = e.x; dy = e.y; moved = false; long = false; claimed = false; postDelayed(lp, 450) }
            MotionEvent.ACTION_MOVE -> {
                if (!moved && abs(e.y - dy) > dp(10) && abs(e.y - dy) > abs(e.x - dx)) removeCallbacks(lp)
                if (!moved && abs(e.x - dx) > dp(6)) { moved = true; removeCallbacks(lp); parent.requestDisallowInterceptTouchEvent(true) }
                if (moved && !long) at(e.x)
            }
            MotionEvent.ACTION_UP -> { removeCallbacks(lp); if (!long) { at(e.x); done?.invoke(value); performClick() } }
            MotionEvent.ACTION_CANCEL -> { removeCallbacks(lp); if (moved) done?.invoke(value) }
        }
        return true
    }
    override fun onKeyDown(k: Int, e: KeyEvent): Boolean { val d = when (k) { KeyEvent.KEYCODE_DPAD_LEFT -> -1; KeyEvent.KEYCODE_DPAD_RIGHT -> 1; else -> return super.onKeyDown(k, e) }; value += d * (if (dec > 0) .1f else 1f); f(value); done?.invoke(value); return true }
    private fun at(x: Float) { var v = min + (max - min) * (x / width).coerceIn(0f, 1f).pow(curve); if (dec == 0) v = v.roundToInt().toFloat(); if (v != value) { value = v; f(v) } }
    private fun type() { context.askText(name, txt().removeSuffix(unit), true) { s -> s.replace(',', '.').toFloatOrNull()?.let { value = it; f(value); done?.invoke(value) } } }
}

fun Context.toggle(s: String, v: Boolean, f: (Boolean) -> Unit) = row {
    var on = v; isClickable = true; isFocusable = true; background = pressable(); minimumHeight = dp(44); setPadding(dp(10), 0, dp(10), 0)
    val sw = object : View(context) { val p = Paint(1); override fun onDraw(c: Canvas) { val h = height.toFloat(); p.color = if (on) Th.p.accent else Th.p.line; c.drawRoundRect(0f, 0f, width.toFloat(), h, h / 2, h / 2, p); p.color = if (on) Th.p.onAccent else Th.p.text; c.drawCircle(if (on) width - h / 2 else h / 2, h / 2, h / 2 - dp(3), p) } }
    addView(label(s, 14f), lp(0, WC, 1f)); addView(sw, lp(dp(38), dp(22))); setOnClickListener { on = !on; sw.invalidate(); f(on) }
}
/** Escolha única compacta: abre lista. */
fun Context.choice(name: String, opts: List<String>, sel: Int, f: (Int) -> Unit): View {
    var cur = sel; val v = label(opts.getOrElse(cur) { "—" }, 13f).apply { ellipsize = android.text.TextUtils.TruncateAt.END; maxLines = 1; gravity = Gravity.END }
    return row {
        isClickable = true; isFocusable = true; background = pressable(Th.p.raised, 5 * den); minimumHeight = dp(40); setPadding(dp(8), 0, dp(8), 0); layoutParams = lp(MP, WC).apply { setMargins(dp(8), dp(3), dp(8), dp(3)) }
        addView(label(name, 13f, Th.p.muted)); addView(v, lp(0, WC, 1f).apply { leftMargin = dp(8) }); addView(ImageView(context).apply { setImageDrawable(Icon("down", Th.p.muted)) }, lp(dp(16), dp(16)).apply { leftMargin = dp(4) })
        setOnClickListener { context.pick(name, opts, cur) { i -> cur = i; v.text = opts[i]; f(i) } }
    }
}

/** Janela própria do app. */
fun Context.sheet(title: String, wide: Boolean = false, dim: Boolean = true, f: LinearLayout.(Dialog) -> Unit): Dialog {
    val d = Dialog(this); d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val body = col { setPadding(0, 0, 0, dp(8)) }
    val root = col {
        background = rect(Th.p.panel, 10 * den, Th.p.line); clipToOutline = true
        addView(row { setPadding(dp(14), 0, dp(4), 0); addView(label(title, 16f, bold = true), lp(0, WC, 1f)); addView(icon("close", "Fechar") { d.dismiss() }) }, lp(MP, WC))
        addView(ScrollView(context).apply { addView(body, ViewGroup.LayoutParams(MP, WC)) }, lp(MP, WC))
    }
    body.f(d); d.setContentView(TutBox(this, root)); d.window?.let { w -> w.setBackgroundDrawable(ColorDrawable(0)); if (!dim) w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND); val sw = resources.displayMetrics.widthPixels; w.setLayout(minOf(sw - dp(24), dp(if (wide) 620 else 400)), WC) }
    if (!(this is Activity && isFinishing)) { d.show(); root.appear() }; return d
}
fun Context.pick(title: String, opts: List<String>, sel: Int = -1, f: (Int) -> Unit) = sheet(title) { d -> opts.forEachIndexed { i, s -> addView(item(s, on = i == sel) { d.dismiss(); f(i) }, lp(MP, WC)) } }
fun Context.confirm(title: String, msg: String, yes: String, f: () -> Unit) = sheet(title) { d -> addView(label(msg, 14f).apply { setPadding(dp(14), 0, dp(14), dp(12)) }); addView(row { gravity = Gravity.END; setPadding(dp(10), 0, dp(10), 0); addView(btn("Cancelar") { d.dismiss() }, lp(WC, WC, 0f, dp(4))); addView(btn(yes, true) { d.dismiss(); f() }, lp(WC, WC, 0f, dp(4))) }, lp(MP, WC)) }
fun Context.edit(v: String, num: Boolean = false) = EditText(this).apply { setText(v); setTextColor(Th.p.text); setHintTextColor(Th.p.muted); textSize = 15f; background = rect(Th.p.raised, 5 * den, Th.p.line); setPadding(dp(10), dp(10), dp(10), dp(10)); if (num) inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED; layoutParams = lp(MP, WC).apply { setMargins(dp(12), dp(4), dp(12), dp(8)) } }
fun Context.askText(title: String, v: String, num: Boolean = false, f: (String) -> Unit) = sheet(title) { d -> val e = edit(v, num); addView(e); e.setSelectAllOnFocus(true); e.requestFocus(); d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE); addView(row { gravity = Gravity.END; setPadding(0, 0, dp(8), 0); addView(btn("Cancelar") { d.dismiss() }, lp(WC, WC, 0f, dp(4))); addView(btn("OK", true) { d.dismiss(); f(e.text.toString()) }, lp(WC, WC, 0f, dp(4))) }, lp(MP, WC)) }
fun Context.toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

/** Quebra os filhos em linhas. */
class Flow(x: Context, private val gap: Int = 0) : ViewGroup(x) {
    override fun onMeasure(ws: Int, hs: Int) { val w = MeasureSpec.getSize(ws); val h = run(w - paddingLeft - paddingRight, false); setMeasuredDimension(w, h + paddingTop + paddingBottom) }
    private fun run(w: Int, place: Boolean): Int { var x = 0; var y = 0; var rh = 0; for (i in 0 until childCount) { val c = getChildAt(i); if (!place) measureChild(c, MeasureSpec.makeMeasureSpec(w, MeasureSpec.AT_MOST), 0); if (x + c.measuredWidth > w && x > 0) { x = 0; y += rh + gap; rh = 0 }; if (place) c.layout(paddingLeft + x, paddingTop + y, paddingLeft + x + c.measuredWidth, paddingTop + y + c.measuredHeight); x += c.measuredWidth + gap; rh = maxOf(rh, c.measuredHeight) }; return y + rh }
    override fun onLayout(ch: Boolean, l: Int, t: Int, r: Int, b: Int) { run(r - l - paddingLeft - paddingRight, true) }
}
