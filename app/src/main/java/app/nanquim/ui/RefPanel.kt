package app.nanquim.ui

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.view.*
import android.widget.*
import java.io.File
import kotlin.math.*

/** Imagens de referência: cópia própria do app, já de pé e em tamanho de tela. */
object Refs {
    const val MAX = 2048
    /** Lê a imagem escolhida e guarda em out. O original não é alterado nem precisa continuar existindo. */
    fun take(x: Context, u: Uri, out: File, flip: Boolean = false) { val b = x.contentResolver.openInputStream(u)!!.use { it.readBytes() }; val m = decode(b, MAX) ?: throw IllegalStateException("formato de imagem não reconhecido"); write(if (flip) Bitmap.createBitmap(m, 0, 0, m.width, m.height, Matrix().apply { postScale(-1f, 1f) }, true) else m, out) }
    fun write(m: Bitmap, out: File) { out.parentFile?.mkdirs(); val t = File(out.path + ".tmp"); t.outputStream().buffered().use { m.compress(Bitmap.CompressFormat.JPEG, 93, it) }; if (!t.renameTo(out)) { out.delete(); t.renameTo(out) } }
    fun load(f: File): Bitmap? = if (f.exists()) BitmapFactory.decodeFile(f.path) else null
    fun decode(b: ByteArray, max: Int): Bitmap? {
        val o = BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(b, 0, b.size, o); val big = maxOf(o.outWidth, o.outHeight); if (big <= 0) return null
        val q = BitmapFactory.Options(); q.inSampleSize = 1; while (big / (q.inSampleSize * 2) >= max) q.inSampleSize *= 2; val s = BitmapFactory.decodeByteArray(b, 0, b.size, q) ?: return null
        val g = try { android.media.ExifInterface(b.inputStream()).getAttributeInt("Orientation", 1) } catch (e: Exception) { 1 }
        val m = Matrix(); val k = minOf(1f, max / maxOf(s.width, s.height).toFloat()); m.postScale(if (g == 2 || g == 4 || g == 5 || g == 7) -k else k, k); m.postRotate(when (g) { 3, 4 -> 180f; 5, 8 -> 270f; 6, 7 -> 90f; else -> 0f })
        val r = RectF(0f, 0f, s.width.toFloat(), s.height.toFloat()); m.mapRect(r); m.postTranslate(-r.left, -r.top)
        val d = Bitmap.createBitmap(maxOf(1, r.width().roundToInt()), maxOf(1, r.height().roundToInt()), Bitmap.Config.ARGB_8888); val c = Canvas(d); c.drawColor(-1); c.drawBitmap(s, m, Paint(Paint.FILTER_BITMAP_FLAG)); s.recycle(); return d
    }
}

/** O que precisa sobreviver quando a tela é remontada (giro do tablet, troca de tema). Medidas da janela solta em dp. */
class RefState {
    var bmp: Bitmap? = null; var name = ""
    /** Versão em cinza para a checagem de valores; vazia quando a referência aparece em cores. */
    var gray: Bitmap? = null
    /** Guia de luz desenhado por cima da imagem. */
    var over: ((Canvas, Matrix) -> Unit)? = null
    var scale = 1f; var rot = 0f; var flip = false; var ox = 0f; var oy = 0f
    /** Enquadramento automático, até a pessoa mexer no zoom ou na posição. */
    var auto = true
    var open = false; var dock = true; var frac = .4f; var x = -1f; var y = 8f; var w = 300f; var h = 380f
    fun fit() { auto = true; rot = 0f }
}

/** A imagem: um dedo, caneta ou mouse arrasta; dois dedos aproximam e giram; a roda do mouse aproxima. */
class RefView(x: Context, private val s: RefState, private val deaf: () -> Boolean, private val pick: () -> Unit) : View(x) {
    private val m = Matrix(); private val p = Paint(Paint.FILTER_BITMAP_FLAG or 1); private var lx = 0f; private var ly = 0f; private var ld = 0f; private var la = 0f; private var turned = 0f
    private var tap = false; private var tapAt = 0L; private var ignore = false; private var dx0 = 0f; private var dy0 = 0f; private var lw = 0
    init { contentDescription = "Imagem de referência"; isClickable = true; isFocusable = true }
    private fun box(k: Float): FloatArray { val b = s.bmp!!; val a = s.rot * PI.toFloat() / 180; return floatArrayOf((abs(cos(a)) * b.width + abs(sin(a)) * b.height) * k, (abs(sin(a)) * b.width + abs(cos(a)) * b.height) * k) }
    fun upd() { val b = s.bmp; if (b == null || width == 0) { invalidate(); return }
        if (s.auto) { val q = box(1f); s.scale = minOf(width / q[0], height / q[1]) * .97f; s.ox = 0f; s.oy = 0f }
        val q = box(s.scale); val k = dp(48); val mx = maxOf(0f, (q[0] + width) / 2 - k); val my = maxOf(0f, (q[1] + height) / 2 - k); s.ox = s.ox.coerceIn(-mx, mx); s.oy = s.oy.coerceIn(-my, my)     // nunca some da janela
        m.reset(); m.postTranslate(-b.width / 2f, -b.height / 2f); m.postScale(if (s.flip) -s.scale else s.scale, s.scale); m.postRotate(s.rot); m.postTranslate(width / 2f + s.ox, height / 2f + s.oy); invalidate() }
    override fun onSizeChanged(w: Int, h: Int, a: Int, b: Int) { if (!s.auto && lw > 0 && w > 0) { val k = w / lw.toFloat(); s.scale *= k; s.ox *= k; s.oy *= k }; lw = w; upd() }
    fun zoom(k: Float, x: Float = width / 2f, y: Float = height / 2f) { if (s.bmp == null) return; s.auto = false; val n = (s.scale * k).coerceIn(.02f, 40f); val q = n / s.scale; s.scale = n; val fx = x - width / 2f; val fy = y - height / 2f; s.ox = fx + (s.ox - fx) * q; s.oy = fy + (s.oy - fy) * q; upd() }
    fun turn(d: Float, x: Float = width / 2f, y: Float = height / 2f) { s.rot = (s.rot + d) % 360f; if (!s.auto) { val a = d * PI.toFloat() / 180; val fx = x - width / 2f; val fy = y - height / 2f; val u = s.ox - fx; val v = s.oy - fy; s.ox = fx + u * cos(a) - v * sin(a); s.oy = fy + u * sin(a) + v * cos(a) }; upd() }
    fun mirror() { s.flip = !s.flip; s.rot = -s.rot; s.ox = -s.ox; upd() }
    fun fit() { s.fit(); upd() }
    override fun onDraw(c: Canvas) { c.drawColor(Th.p.mat); (s.gray ?: s.bmp)?.let { c.drawBitmap(it, m, p); s.over?.invoke(c, m) } }
    override fun performClick(): Boolean { super.performClick(); if (s.bmp == null) pick(); return true }
    private fun anchor(e: MotionEvent, skip: Int = -1) { var n = 0; lx = 0f; ly = 0f; for (i in 0 until e.pointerCount) if (i != skip) { lx += e.getX(i); ly += e.getY(i); n++ }; lx /= maxOf(1, n); ly /= maxOf(1, n); if (n >= 2) { val i = if (skip == 0) 1 else 0; val j = if (skip == i + 1) i + 2 else i + 1; ld = hypot(e.getX(j) - e.getX(i), e.getY(j) - e.getY(i)); la = atan2(e.getY(j) - e.getY(i), e.getX(j) - e.getX(i)) } }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { ignore = e.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER && deaf(); tap = true; turned = 0f; dx0 = e.x; dy0 = e.y; anchor(e); parent.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_POINTER_DOWN -> { tap = false; anchor(e) }
            MotionEvent.ACTION_POINTER_UP -> anchor(e, e.actionIndex)
            MotionEvent.ACTION_MOVE -> if (!ignore) { if (tap && hypot(e.x - dx0, e.y - dy0) < dp(8)) return true; tap = false; if (s.bmp == null) return true
                val px = lx; val py = ly; val pd = ld; val pa = la; anchor(e); if (abs(lx - px) + abs(ly - py) > 0) { s.auto = false; s.ox += lx - px; s.oy += ly - py }
                if (e.pointerCount >= 2 && pd > 0) { zoom(ld / pd, lx, ly); var d = (la - pa) * 180 / PI.toFloat(); if (d > 180) d -= 360 else if (d < -180) d += 360; val was = turned; turned += d; if (abs(was) >= 6f || abs(turned) >= 6f) turn(d, lx, ly) } else upd() }
            MotionEvent.ACTION_UP -> if (tap && !ignore) { performClick(); if (e.eventTime - tapAt < 320) { fit(); tapAt = 0 } else tapAt = e.eventTime }
        }
        return true
    }
    override fun onGenericMotionEvent(e: MotionEvent): Boolean { if (e.actionMasked != MotionEvent.ACTION_SCROLL || s.bmp == null) return super.onGenericMotionEvent(e); val v = e.getAxisValue(MotionEvent.AXIS_VSCROLL); if (e.metaState and KeyEvent.META_CTRL_ON != 0) turn(v * 5f, e.x, e.y) else zoom(1.15f.pow(v), e.x, e.y); return true }
}

/** Janela da referência: solta sobre a tela ou presa ao lado do desenho. É só exibição: nada aqui chega às camadas nem à imagem exportada. */
class RefPanel(x: Context, val s: RefState, deaf: () -> Boolean, pick: () -> Unit, private val moved: (Int) -> Unit, close: () -> Unit) : FrameLayout(x) {
    /** O que mudou: arrastando, soltou, ou trocou entre solta e presa. */
    companion object { const val MOVE = 0; const val DONE = 1; const val REDO = 2 }
    val view = RefView(x, s, deaf, pick); private val title = x.label("", 13f, Th.p.muted); private var gx = 0f; private var gy = 0f
    init {
        background = rect(Th.p.panel, if (s.dock) 0f else dp(12).toFloat(), Th.p.line); clipToOutline = true; elevation = if (s.dock) 0f else dp(6).toFloat(); isClickable = true
        addView(x.col {
            addView(x.row { setPadding(dp(10), 0, dp(2), 0); addView(title.apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.MIDDLE; gravity = Gravity.CENTER_VERTICAL; if (!s.dock) { contentDescription = "Mover a janela da referência"; setOnTouchListener { v, e -> drag(e) { dx, dy -> s.x += dx; s.y += dy }; if (e.actionMasked == MotionEvent.ACTION_UP) v.performClick(); true } } }, lp(0, MP, 1f))
                addView(x.icon("pin", if (s.dock) "Soltar referência" else "Fixar referência ao lado", s.dock, 40) { s.dock = !s.dock; moved(REDO) }); addView(x.icon("close", "Fechar referência", false, 40) { close() }) }, lp(MP, dp(40)))
            addView(view, lp(MP, 0, 1f))
            addView(HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; addView(x.row {
                fun b(ic: String, d: String, f: () -> Unit) = x.icon(ic, d, false, 40) { f() }.also { addView(it) }
                b("image", "Abrir imagem de referência") { pick() }; b("minus", "Afastar referência") { view.zoom(.8f) }; b("plus", "Aproximar referência") { view.zoom(1.25f) }
                for ((ic, d, g) in listOf(Triple("rotl", "Girar referência para a esquerda", -1f), Triple("rotr", "Girar referência para a direita", 1f))) b(ic, d) { view.turn(15 * g) }.setOnLongClickListener { view.turn(90 * g); true }
                addView(x.icon("flip", "Espelhar referência", s.flip, 40) { view.mirror(); it.isSelected = s.flip }); b("fit", "Enquadrar referência") { view.fit() } }) }, lp(MP, dp(40)))
        }, LayoutParams(MP, MP))
        // alça de tamanho: na borda quando presa, no canto quando solta
        val land = resources.displayMetrics.let { it.widthPixels > it.heightPixels }
        addView(object : View(x) { private val p = Paint(1); init { contentDescription = "Tamanho da referência" }
            override fun onDraw(c: Canvas) { p.color = Th.p.muted; p.strokeWidth = dp(2).toFloat(); p.strokeCap = Paint.Cap.ROUND; val w = width.toFloat(); val h = height.toFloat(); val q = dp(5).toFloat(); if (s.dock) { val l = dp(14); if (land) c.drawLine(q, h / 2 - l, q, h / 2 + l, p) else c.drawLine(w / 2 - l, h - q, w / 2 + l, h - q, p) } else for (k in 1..2) c.drawLine(w - q * (k + 1), h - q, w - q, h - q * (k + 1), p) }
            override fun onTouchEvent(e: MotionEvent): Boolean { val d = resources.displayMetrics; drag(e) { dx, dy -> if (s.dock) s.frac = (s.frac + if (land) -dx * den / d.widthPixels else dy * den / d.heightPixels).coerceIn(.18f, .6f) else { s.w = maxOf(290f, s.w + dx); s.h = maxOf(200f, s.h + dy) } }; return true }
        }, if (!s.dock) LayoutParams(dp(30), dp(30), Gravity.BOTTOM or Gravity.END) else if (land) LayoutParams(dp(16), dp(96), Gravity.CENTER_VERTICAL or Gravity.START) else LayoutParams(dp(96), dp(16), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        sync()
    }
    private val den get() = resources.displayMetrics.density
    private fun drag(e: MotionEvent, f: (Float, Float) -> Unit) { when (e.actionMasked) { MotionEvent.ACTION_DOWN -> { gx = e.rawX; gy = e.rawY; parent.requestDisallowInterceptTouchEvent(true) }; MotionEvent.ACTION_MOVE -> { f((e.rawX - gx) / den, (e.rawY - gy) / den); gx = e.rawX; gy = e.rawY; moved(MOVE) }; MotionEvent.ACTION_UP -> moved(DONE) } }
    fun sync() { title.text = if (s.bmp == null) "Toque em imagem para escolher" else s.name.ifBlank { "Referência" }; view.upd() }
}
