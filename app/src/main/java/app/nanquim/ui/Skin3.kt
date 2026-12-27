package app.nanquim.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.opengl.GLES30.*
import android.view.*
import app.nanquim.engine.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.math.*

/** A folha de desenho na placa de vídeo. Sobe só os pedaços que mudaram. Tudo aqui roda na linha da placa de vídeo. */
class SkinTex {
    private var tex = 0; private var of: Skin2D? = null; private var vbo = 0; private var uv: FloatArray? = null; private var buf: ByteBuffer? = null
    /** O Android jogou fora o que estava na placa de vídeo. */
    fun lost() { tex = 0; of = null; vbo = 0; uv = null }
    /** Liga o lugar de cada ponto na folha (atributo 3). O conjunto de atributos do modelo já está ligado. */
    fun points(m: Mesh3) { val u = m.uv; if (u == null) { glDisableVertexAttribArray(3); return }; if (vbo == 0) { val i = IntArray(1); glGenBuffers(1, i, 0); vbo = i[0] }; glBindBuffer(GL_ARRAY_BUFFER, vbo)
        if (uv !== u) { val b = ByteBuffer.allocateDirect(u.size * 4).order(ByteOrder.nativeOrder()); b.asFloatBuffer().put(u); glBufferData(GL_ARRAY_BUFFER, b.capacity(), b, GL_STATIC_DRAW); uv = u }; glEnableVertexAttribArray(3); glVertexAttribPointer(3, 2, GL_FLOAT, false, 8, 0) }
    /** Prepara o sombreador p: com s nulo, o modelo aparece como sempre. */
    fun bind(p: Int, s: Skin2D?) { glUniform1f(glGetUniformLocation(p, "uT"), if (s == null) 0f else 1f); glUniform1i(glGetUniformLocation(p, "uK"), 1); glActiveTexture(GL_TEXTURE1); if (s != null) send(s); glBindTexture(GL_TEXTURE_2D, if (s == null) 0 else tex); glActiveTexture(GL_TEXTURE0) }
    private fun send(s: Skin2D) { val fresh = of !== s; if (fresh) { if (tex != 0) glDeleteTextures(1, intArrayOf(tex), 0); val i = IntArray(1); glGenTextures(1, i, 0); tex = i[0]; glBindTexture(GL_TEXTURE_2D, tex); glTexStorage2D(GL_TEXTURE_2D, 4, GL_RGBA8, s.n, s.n); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE); of = s } else glBindTexture(GL_TEXTURE_2D, tex)
        var any = false; glPixelStorei(GL_UNPACK_ALIGNMENT, 4); s.drain(fresh) { x, y, w, h -> any = true; var r = 0; while (r < h) { val k = min(Skin2D.T, h - r); piece(s, x, y + r, w, k); r += k } }; if (any) glGenerateMipmap(GL_TEXTURE_2D) }
    private fun piece(s: Skin2D, x: Int, y: Int, w: Int, h: Int) { val b = buf ?: ByteBuffer.allocateDirect(s.n * Skin2D.T * 4).order(ByteOrder.nativeOrder()).also { buf = it }; val o = b.asIntBuffer(); val row = IntArray(w); for (r in 0 until h) { val a = (y + r) * s.n + x; for (i in 0 until w) { val c = s.px[a + i]; row[i] = (c and -0xff0100) or (c shr 16 and 255) or (c and 255 shl 16) }; o.put(row) }; b.position(0); glTexSubImage2D(GL_TEXTURE_2D, 0, x, y, w, h, GL_RGBA, GL_UNSIGNED_BYTE, b) }
}

/** Desenhar sobre o corpo: junta a tela do modelo, a folha e a caneta. A caneta risca e os dedos giram; com finger, um dedo também risca. O traço é feito numa linha separada, para a tela não travar. */
@SuppressLint("ClickableViewAccessibility")
class Skin3(private val x: Context, private val v: View3, private val s: Scene3) {
    private val prefs = x.getSharedPreferences("nq", 0); private val ex = Executors.newSingleThreadExecutor { r -> Thread(r, "nq-pele").apply { isDaemon = true } }; private val auto = Skins(File(x.filesDir, "pele/aberto")); val store = Skins(File(x.filesDir, "pele"))
    @Volatile private var map: SkinMap? = null; @Volatile private var skin: Skin2D? = null; private var body: Surface3? = null; private var posed: Mesh3? = null; private var line: Stroke3? = null; @Volatile private var saved = 0
    /** Avisa a barra quando desfazer, refazer ou outra coisa muda. */ var changed: () -> Unit = {}
    var on = false; set(q) { if (field && !q) stop(true); field = q; ring.invalidate(); changed() }
    var tip = Tip3.LAPIS; private set; private val sizes = FloatArray(Tip3.values().size) { Tip3.values()[it].size }; private val alphas = FloatArray(sizes.size) { Tip3.values()[it].alpha }; var color = 0xff2b2b2b.toInt(); private set; val recent = ArrayList<Int>()
    var mirror = false; set(q) { field = q; keep() }
    var finger = false; set(q) { field = q; keep() }
    var shown = true; set(q) { field = q; v.stage.skin = if (q) skin else null; v.moved(); changed() }
    var size get() = sizes[tip.ordinal]; set(q) { sizes[tip.ordinal] = q; keep(); ring.invalidate() }
    var alpha get() = alphas[tip.ordinal]; set(q) { alphas[tip.ordinal] = q; keep() }
    @Volatile var canUndo = false; private set; @Volatile var canRedo = false; private set
    /** O corpo desta tela aceita riscos. */ val ready get() = skin != null && v.stage.mesh?.uv != null
    init { prefs.getString("pele", null)?.split(' ')?.let { t -> try { val n = sizes.size; if (t.size == 4 + n * 2) { val z = List(n * 2) { t[4 + it].toFloat() }; if (z.all { it.isFinite() }) { tip = Tip3.valueOf(t[0]); color = t[1].toInt(); mirror = t[2] == "1"; finger = t[3] == "1"; for (i in 0 until n) { sizes[i] = z[i].coerceIn(MIN, MAX); alphas[i] = z[n + i].coerceIn(.01f, 1f) } } } } catch (e: IllegalArgumentException) { } }; recent.add(color); for (c in listOf(0xff2b2b2b, 0xffc0392b, 0xff2f6db0, 0xff4f7d35, 0xfff2efe6)) if (c.toInt() !in recent) recent.add(c.toInt()) }
    private fun keep() { prefs.edit().putString("pele", "${tip.name} $color ${if (mirror) 1 else 0} ${if (finger) 1 else 0} " + (sizes + alphas).joinToString(" ")).apply() }
    fun use(t: Tip3) { tip = t; keep(); ring.invalidate(); changed() }
    fun ink(c: Int) { color = c or -0x1000000; keep(); changed() }
    /** Põe a cor em uso na frente das recentes. */
    fun remember() { if (recent.firstOrNull() == color) return; recent.remove(color); recent.add(0, color); while (recent.size > 6) recent.removeAt(recent.size - 1); changed() }

    /** Lê a folha e o último desenho. Chame uma vez, fora da linha da tela. */
    fun load(kit: BodyKit) { if (map != null) return; val m = x.assets.open("modelos/corpo-uv.mc").use { SkinMap(it, kit) }; val k = Skin2D(m); if (auto.has(AUTO)) try { auto.open(AUTO, k) } catch (e: java.io.IOException) { } catch (e: IllegalArgumentException) { }; saved = k.version; body = Surface3(m); skin = k; map = m; v.post { if (shown) v.stage.skin = k; v.moved(); changed() } }
    /** A malha alisada do corpo, pronta para receber riscos. Antes de load, devolve a mesma malha. */
    fun wrap(m: Mesh3) = map?.wrap(m) ?: m
    /** Guarda o desenho em andamento. Chame ao sair da tela. */
    fun pause() { stop(true); val k = skin ?: return; run { if (k.version != saved) { val n = k.version; try { auto.save(AUTO, k); saved = n } catch (e: java.io.IOException) { android.util.Log.e("Modraw", "pele", e) } } } }
    fun close() { stop(false); ex.shutdown() }
    private fun run(f: () -> Unit) { if (!ex.isShutdown) ex.execute(f) }
    private fun act(f: (Skin2D) -> Unit) { val k = skin ?: return; run { f(k); tell(k) } }
    private fun tell(k: Skin2D) { val u = k.canUndo; val r = k.canRedo; v.post { canUndo = u; canRedo = r; v.moved(); changed() } }
    fun undo() { stop(true); act { it.undo() } }
    fun redo() { stop(true); act { it.redo() } }
    fun clear() { stop(false); act { it.clear() } }
    fun save(name: String, f: (Boolean) -> Unit) { val k = skin ?: return f(false); stop(true); run { val ok = try { store.save(name, k); true } catch (e: java.io.IOException) { false } catch (e: IllegalArgumentException) { false }; v.post { f(ok) } } }
    fun open(name: String, f: (Boolean) -> Unit) { val k = skin ?: return f(false); stop(false); run { val ok = try { store.open(name, k); true } catch (e: java.io.IOException) { false } catch (e: IllegalArgumentException) { false } catch (e: OutOfMemoryError) { false }; tell(k); v.post { f(ok) } } }
    /** Levar para o papel: a vista de agora só com os riscos, em fundo transparente, com o lado maior em px. */
    fun paper(px: Int, f: (Bitmap?) -> Unit) { val k = skin; val m = v.stage.mesh; if (k == null || m?.uv == null || v.width == 0) return f(null); stop(true); val z = px / max(v.width, v.height).toFloat(); val w = max(1, (v.width * z).roundToInt()); val h = max(1, (v.height * z).roundToInt()); val c = s.cam.view(m, w / h.toFloat())
        run { val b = try { val p = Flat3.draw(m, c, w, h, k); for (i in p.indices) p[i] = unpremul(p[i]); Bitmap.createBitmap(p, w, h, Bitmap.Config.ARGB_8888) } catch (e: OutOfMemoryError) { null }; v.post { f(b) } } }

    // ---- caneta e dedos ----
    private var mode = 0; private var pid = 0; private var soft = false; private var len = 0f; private var px = 0f; private var py = 0f; private var over = false     // mode: 1 = riscando, 2 = gesto ignorado até soltar
    private val steady = Steady(); private val guard = PalmGuard(); private var curve = PenCurve(); private var top = 1f; private var real = false; private val mm = x.resources.displayMetrics.let { d -> 25.4f / (if (d.xdpi > d.densityDpi * .5f && d.xdpi < d.densityDpi * 2f) d.xdpi else d.densityDpi.toFloat()) }
    private fun pen(e: MotionEvent, i: Int): Boolean { val t = e.getToolType(i); return t == MotionEvent.TOOL_TYPE_STYLUS || t == MotionEvent.TOOL_TYPE_ERASER || t == MotionEvent.TOOL_TYPE_MOUSE || e.isFromSource(InputDevice.SOURCE_STYLUS) && (t == MotionEvent.TOOL_TYPE_UNKNOWN || !e.isFromSource(InputDevice.SOURCE_TOUCHSCREEN)) }
    private fun side(e: MotionEvent) = e.buttonState and (MotionEvent.BUTTON_SECONDARY or MotionEvent.BUTTON_TERTIARY or MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY) != 0
    private fun wide(e: MotionEvent, i: Int) = guard.wide(e.getTouchMajor(i) * mm)
    init { v.setOnTouchListener { _, e -> touch(e) }; v.setOnHoverListener { _, e -> hover(e); false } }
    private fun hover(e: MotionEvent) { if (!pen(e, 0)) return; if (e.getToolType(0) != MotionEvent.TOOL_TYPE_MOUSE) guard.hover(e.actionMasked != MotionEvent.ACTION_HOVER_EXIT, e.eventTime); if (!on) return; over = e.actionMasked != MotionEvent.ACTION_HOVER_EXIT; px = e.x; py = e.y; ring.invalidate() }
    /** Verdadeiro quando o toque é do desenho. Falso: segue para a tela do modelo, que gira e aproxima. */
    fun touch(e: MotionEvent): Boolean { if (!on || !ready) { if (e.actionMasked == MotionEvent.ACTION_DOWN) mode = 0; return false }; val i = e.actionIndex; val t = e.eventTime
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { if (mode == 1) stop(true); mode = 0; guard.on = prefs.getBoolean("palm", true); if (pen(e, 0)) { if (side(e)) return false; begin(e, 0, false); return true }
                if (guard.justLifted(t) || guard.near(t) || wide(e, 0)) { mode = 2; return true }; if (finger) { begin(e, 0, true); return true }; return false }
            MotionEvent.ACTION_POINTER_DOWN -> { if (mode == 1 && !soft) return true; if (pen(e, i)) { stop(false); begin(e, i, false); return true }     // a mão chegou antes da caneta: quem manda é a caneta
                if (mode == 1) { stop(len > v.dp(24)); mode = 0; return false }; if (mode == 2 && !wide(e, i) && guard.near(t)) mode = 0; return mode == 2 }     // dois dedos: gira e aproxima
            MotionEvent.ACTION_MOVE -> { if (mode == 1) feed(e); return mode != 0 }
            MotionEvent.ACTION_POINTER_UP -> { if (mode == 1 && e.getPointerId(i) == pid) { if (!soft) guard.lift(t); stop(true); mode = 2 }; return mode != 0 }
            MotionEvent.ACTION_UP -> { if (mode == 1) { if (!soft) guard.lift(t); stop(true); mode = 0; return true }; val r = mode != 0; mode = 0; return r }
            MotionEvent.ACTION_CANCEL -> { val r = mode != 0; stop(false); mode = 0; return r } }
        return mode != 0 }
    private fun press(p: Float, mouse: Boolean): Float { if (soft) return .75f; if (mouse && !real && (p == 1f || p == 0f)) return 1f; if (p != 1f && p != 0f) real = true; return curve.map(p / top) }
    private fun begin(e: MotionEvent, i: Int, dedo: Boolean) { val m = v.stage.mesh ?: return; val k = skin ?: return; val b = body ?: return; mode = 1; soft = dedo; pid = e.getPointerId(i); len = 0f; real = false; px = e.getX(i); py = e.getY(i); curve = PenCurve.decode(prefs.getString("pen", null)); top = e.device?.getMotionRange(MotionEvent.AXIS_PRESSURE, e.source)?.max?.takeIf { it > 0f && it.isFinite() } ?: 1f; if (!dedo) v.requestUnbufferedDispatch(e)
        steady.level = prefs.getInt("steady", 1); steady.start(px * mm, py * mm, e.getPressure(i), 0f, 0f, e.eventTime); val rub = e.getToolType(i) == MotionEvent.TOOL_TYPE_ERASER; val z = if (rub) Tip3.BORRACHA else tip; val p = Pen3(z, color, sizes[z.ordinal], alphas[z.ordinal]); val w = v.width; val h = v.height; val c = s.cam.view(m, w / max(1, h).toFloat()); val both = mirror; val x0 = px; val y0 = py; val p0 = press(e.getPressure(i), e.getToolType(i) == MotionEvent.TOOL_TYPE_MOUSE)
        run { if (posed !== m) { b.pose(m); posed = m }; line = Stroke3(k, b, c, w, h, p, both).apply { add(x0, y0, p0) }; v.requestRender() }; if (!z.erase) remember(); v.moved(); ring.invalidate() }
    private fun feed(e: MotionEvent) { val i = e.findPointerIndex(pid); if (i < 0) return; val mouse = e.getToolType(i) == MotionEvent.TOOL_TYPE_MOUSE; val n = e.historySize + 1; val q = FloatArray(n * 3); for (k in 0 until n) { val now = k == n - 1; val a = if (now) e.getX(i) else e.getHistoricalX(i, k); val b = if (now) e.getY(i) else e.getHistoricalY(i, k); val p = if (now) e.getPressure(i) else e.getHistoricalPressure(i, k); len += hypot(a - px, b - py); px = a; py = b; steady.add(a * mm, b * mm, p, 0f, 0f, if (now) e.eventTime else e.getHistoricalEventTime(k)); q[k * 3] = steady.x / mm; q[k * 3 + 1] = steady.y / mm; q[k * 3 + 2] = press(steady.p, mouse) }
        run { line?.let { l -> for (k in 0 until n) l.add(q[k * 3], q[k * 3 + 1], q[k * 3 + 2]) }; v.requestRender() }; v.moved(); ring.invalidate() }
    /** Termina o traço (ok) ou desiste dele. */
    private fun stop(ok: Boolean) { if (mode != 1) return; mode = 2; val k = skin ?: return; run { line?.let { if (ok) it.end() else it.cancel() }; line = null; tell(k) }; ring.invalidate() }

    /** O tamanho do pincel em volta da caneta. Fica por cima da tela do modelo e não recebe toques. */
    val ring: View = object : View(x) { private val p = Paint(1).apply { style = Paint.Style.STROKE }; override fun onDraw(c: Canvas) { val m = v.stage.mesh; if (!on || m == null || height == 0 || !(over || mode == 1)) return; val r = (size / 2000 * height / s.cam.frame(m, width / height.toFloat())).coerceAtLeast(2f); p.strokeWidth = dp(1) * 2.2f; p.color = 0x66ffffff; c.drawCircle(px, py, r, p); p.strokeWidth = dp(1).toFloat(); p.color = 0xb0000000.toInt(); c.drawCircle(px, py, r, p) } }
    companion object { const val MIN = 1f; const val MAX = 150f; private const val AUTO = "aberto" }
}
