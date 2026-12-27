import android.app.Activity
import android.content.Intent
import android.graphics.*
import android.os.*
import android.view.*
import app.nanquim.engine.*
import app.nanquim.ui.*
import org.junit.*
import org.junit.runner.*
import org.junit.rules.TestName
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*
import org.robolectric.annotation.Config
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowChoreographer
import java.io.File
import java.time.Duration
import kotlin.math.*

/** Fotografa o app de verdade (mesmas classes do APK), com toques e caneta simulados. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = [35], qualifiers = "w1080dp-h720dp-land-320dpi")
class Shots {
    @get:Rule val nm = TestName(); val out = File(System.getProperty("shots")!!)
    @Before fun prep() { ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(Duration.ofMillis(16)) }
    fun idle(ms: Long = 700) { val l = shadowOf(Looper.getMainLooper()); var t = 0L; while (t < ms) { l.idleFor(Duration.ofMillis(16)); t += 16; if (t % 64 < 16) Thread.sleep(4) } }
    fun wins(): List<View> { val g = Class.forName("android.view.WindowManagerGlobal"); val i = g.getMethod("getInstance").invoke(null); val f = g.getDeclaredField("mViews"); f.isAccessible = true; @Suppress("UNCHECKED_CAST") return (f.get(i) as List<View>).toList() }
    fun shot(a: Activity, n: String) { if (a is EditorActivity) sync(a); idle(300); val d = a.window.decorView; val b = Bitmap.createBitmap(d.width, d.height, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        for (v in wins()) { if (v !== d && (v.layoutParams as? WindowManager.LayoutParams)?.type == WindowManager.LayoutParams.TYPE_BASE_APPLICATION) continue; if (v.width == 0 || v.visibility != View.VISIBLE) continue; val p = v.layoutParams as? WindowManager.LayoutParams; c.save(); if (v !== d && p != null) { if (p.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) c.drawColor(((p.dimAmount * 255).toInt()) shl 24); val o = Rect(); Gravity.apply(if (p.gravity == 0) Gravity.CENTER else p.gravity, v.width, v.height, Rect(0, 0, d.width, d.height), p.x, p.y, o); c.translate(o.left.toFloat(), o.top.toFloat()) }; v.draw(c); c.restore() }
        out.mkdirs(); File(out, "$n.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; println("foto $n ${b.width}x${b.height}") }
    fun all(v: View): List<View> = listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { all(g.getChildAt(it)) } } ?: listOf())
    fun find(s: String): View { for (w in wins().reversed()) { val l = all(w).filter { it.isShown }; (l.firstOrNull { it.contentDescription?.toString() == s } ?: l.firstOrNull { (it as? android.widget.TextView)?.text?.toString() == s })?.let { return it } }; throw AssertionError("não achei '$s'") }
    fun click(s: String) { var v: View? = find(s); while (v != null && !v.hasOnClickListeners()) v = v.parent as? View; v!!.performClick(); idle(500) }
    fun ev(act: Int, x: Float, y: Float, p: Float, btn: Int = 0, tool: Int = MotionEvent.TOOL_TYPE_STYLUS, t0: Long = down): MotionEvent { val pp = MotionEvent.PointerProperties(); pp.id = 0; pp.toolType = tool; val c = MotionEvent.PointerCoords(); c.x = x; c.y = y; c.pressure = p; c.size = .1f; return MotionEvent.obtain(t0, SystemClock.uptimeMillis(), act, 1, arrayOf(pp), arrayOf(c), 0, btn, 1f, 1f, 0, 0, if (tool == MotionEvent.TOOL_TYPE_FINGER) InputDevice.SOURCE_TOUCHSCREEN else InputDevice.SOURCE_STYLUS or InputDevice.SOURCE_TOUCHSCREEN, 0) }
    var down = 0L
    fun edit(w: Int = 2160, h: Int = 1440, tpl: String = ""): ActivityController<EditorActivity> { val f = File(File(RuntimeEnvironment.getApplication().filesDir, "projetos").apply { mkdirs() }, "t.nqm"); val i = Intent().putExtra("file", f.path).putExtra("title", "Chá da tarde").putExtra("w", w).putExtra("h", h).putExtra("tpl", tpl)
        val c = Robolectric.buildActivity(EditorActivity::class.java, i).create().start().resume().visible(); idle(900); return c }
    fun ed(a: Activity) = EditorActivity::class.java.getDeclaredField("ed").let { it.isAccessible = true; it.get(a) as Ed }
    fun cv(a: Activity) = EditorActivity::class.java.getDeclaredField("cv").let { it.isAccessible = true; it.get(a) as CanvasView }
    /** Traço com a caneta em coordenadas do desenho; pts = x,y,pressão. */
    fun pen(a: Activity, pts: List<FloatArray>, btn: Int = 0) { val v = cv(a); val m = CanvasView::class.java.getDeclaredField("m").let { it.isAccessible = true; it.get(v) as Matrix }; val o = IntArray(2); v.getLocationInWindow(o); fun s(q: FloatArray): FloatArray { val r = floatArrayOf(q[0], q[1]); m.mapPoints(r); return floatArrayOf(r[0] + o[0], r[1] + o[1], q[2]) }
        val d = a.window.decorView; down = SystemClock.uptimeMillis(); var q = s(pts[0]); d.dispatchTouchEvent(ev(MotionEvent.ACTION_DOWN, q[0], q[1], q[2], btn)); for (i in 1 until pts.size) { q = s(pts[i]); d.dispatchTouchEvent(ev(MotionEvent.ACTION_MOVE, q[0], q[1], q[2], btn)); if (i % 6 == 0) shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(8)) }; d.dispatchTouchEvent(ev(MotionEvent.ACTION_UP, q[0], q[1], 0f, btn)); idle(60); sync(a) }
    fun hover(a: Activity, btn: Int) { val v = cv(a); v.dispatchGenericMotionEvent(ev(MotionEvent.ACTION_HOVER_MOVE, 900f, 500f, 0f, btn)); idle(32) }
    fun line(vararg p: Float, n: Int = 40, pr: (Float) -> Float = { sin(it * PI.toFloat()).coerceAtLeast(.05f) }): List<FloatArray> { val k = p.size / 2; return (0..n).map { val t = it / n.toFloat(); val u = t * (k - 1); val i = u.toInt().coerceAtMost(k - 2); val f = u - i; fun g(j: Int, c: Int): Float { return p[j.coerceIn(0, k - 1) * 2 + c] }; fun cr(c: Int): Float { val a = g(i - 1, c); val b = g(i, c); val d = g(i + 1, c); val e = g(i + 2, c); return .5f * (2 * b + (d - a) * f + (2 * a - 5 * b + 4 * d - e) * f * f + (3 * b - a - 3 * d + e) * f * f * f) }; floatArrayOf(cr(0), cr(1), pr(t)) } }
    fun brush(a: Activity, n: String, size: Float, c: Int, f: (Brush) -> Unit = {}) { val e = ed(a); val b = e.brushes.first { it.name == n }; b[P.SIZE] = size; f(b); e.selectBrush(b); e.color(c); idle(32) }
    fun paint(a: Activity) { val e = ed(a); val all = P.SIZE
        brush(a, e.brushes.first { it.cat == "Pincel" }.name, 260f, 0xffdfe8c0.toInt()); pen(a, line(200f, 400f, 900f, 250f, 1950f, 420f) { .8f }); pen(a, line(1950f, 640f, 1100f, 560f, 220f, 700f) { .8f })
        brush(a, e.brushes.first { it.cat == "Pincel" }.name, 120f, 0xff7fa23b.toInt()); pen(a, line(700f, 760f, 1080f, 830f, 1460f, 760f) { .9f })
        brush(a, e.brushes.first { it.cat == "Caneta" }.name, 22f, 0xff24301a.toInt()); pen(a, line(560f, 720f, 1080f, 620f, 1600f, 720f, 1080f, 840f, 560f, 720f, n = 90) { .4f + .4f * sin(it * 9) .absoluteValue }); pen(a, line(560f, 720f, 640f, 1000f, 860f, 1180f, 1080f, 1200f, 1300f, 1180f, 1520f, 1000f, 1600f, 720f, n = 90)); for (k in 0..2) pen(a, line(860f + k * 220, 560f, 800f + k * 220, 470f, 900f + k * 220, 380f, 840f + k * 220, 280f)) }

    val t get() = System.getProperty("tag") ?: ""
    fun start(): Activity { RuntimeEnvironment.setQualifiers(System.getProperty("qual") ?: "+land"); return edit().get() }
    fun tap(d: String) = click(d)
    @Test fun a() { val a = start(); paint(a); shot(a, "$t-1-desenho"); click("Cores"); shot(a, "$t-2-cor"); click("Camadas"); shot(a, "$t-3-camadas"); click("Pincéis e propriedades"); shot(a, "$t-4-pincel") }
    @Test fun b() { val a = start(); paint(a); hover(a, MotionEvent.BUTTON_STYLUS_PRIMARY); hover(a, 0); shot(a, "$t-5-botao-borracha"); Assert.assertEquals("Borracha", ed(a).tool.id); pen(a, line(500f, 300f, 1500f, 900f) { .9f }); hover(a, 32); hover(a, 0); Assert.assertEquals("Caneta", ed(a).tool.id); EditorActivity::class.java.getDeclaredMethod("penKeysDialog").let { it.isAccessible = true; it.invoke(a) }; shot(a, "$t-6-botoes") }
    @Test fun c() { val a = start(); paint(a); ed(a).select(Tools.of("Pincel")); idle(); click("Pincel"); shot(a, "$t-7-submenu"); wins(); ed(a).select(Tools.of("grad")); idle(); EditorActivity::class.java.getDeclaredMethod("showL", Boolean::class.java).let { it.isAccessible = true; it.invoke(a, true) }; shot(a, "$t-8-degrade") }
    fun call(a: Activity, n: String, vararg x: Any?) { val m = EditorActivity::class.java.declaredMethods.first { it.name == n && it.parameterCount == x.size }; m.isAccessible = true; m.invoke(a, *x); idle(500) }
    /** Espera a fila de pintura terminar em tempo real. */
    fun sync(a: Activity) { val x = Ed::class.java.getDeclaredField("ex").let { it.isAccessible = true; it.get(ed(a)) as java.util.concurrent.ExecutorService }; x.submit {}.get(); idle(60) }
    fun shut() { idle(100); wins().drop(1); org.robolectric.shadows.ShadowDialog.getLatestDialog()?.dismiss(); idle(200) }
    @Test fun d() { val a = start(); val e = ed(a); paint(a); click("Cores"); click("Roda com triângulo"); shot(a, "$t-10-triangulo"); click("Retângulo"); shot(a, "$t-11-retangulo"); click("Círculo"); shot(a, "$t-12-circulo"); click("Barras"); shot(a, "$t-13-barras"); click("Paletas"); e.palSel = 1; click("Paletas"); shot(a, "$t-14-paletas") }
    @Test fun f() { val a = start(); val e = ed(a); paint(a); e.gradSel = 3; e.select(Tools.of("grad")); idle(); call(a, "showL", true); shot(a, "$t-15-degrade"); pen(a, line(1500f, 1400f, 1500f, 100f, n = 10) { .8f }); idle(600); shot(a, "$t-16-degrade-aplicado") }
    @Test fun g() { val a = start(); paint(a); call(a, "stabDialog"); shot(a, "$t-17-estabilizador"); shut(); call(a, "penDialog"); shot(a, "$t-18-pressao"); shut(); call(a, "exportDialog"); shot(a, "$t-19-exportar"); shut(); call(a, "symDialog"); shot(a, "$t-20-simetria") }
    @Test fun h() { val a = start(); val e = ed(a); paint(a); val l = e.brushes.filter { it.cat == "Liquefazer" }; println(l.map { it.name }); l[0][P.SIZE] = 400f; e.selectBrush(l[0]); idle(); pen(a, line(1080f, 1180f, 1080f, 900f) { .9f }); shot(a, "$t-21-liquefazer"); e.select(Tools.of("crop")); idle(); pen(a, line(20f, 20f, 300f, 200f, n = 10) { .8f }); shot(a, "$t-22-cortar"); e.select(Tools.of("Caneta")); idle(); call(a, "palette", 1100f, 760f); shot(a, "$t-23-paleta-popup") }
    @Test fun i() { val c = Robolectric.buildActivity(GalleryActivity::class.java).setup(); idle(); shot(c.get(), "$t-24-galeria-vazia"); wins(); val a = start(); paint(a); var ok = false; ed(a).save { ok = true }; var k = 0; while (!ok && k++ < 40) sync(a); println("salvo $ok");  c.resume(); idle(); shot(c.get(), "$t-25-galeria"); c.get(); click("Novo desenho"); shot(c.get(), "$t-26-novo") }
    /** Gira o tablet com um desenho aberto: nada se perde e o painel se reorganiza. */
    @Test fun j() { RuntimeEnvironment.setQualifiers(System.getProperty("qual")!!); val c = edit(); val a = c.get(); paint(a); val u = ed(a).canUndo; RuntimeEnvironment.setQualifiers("+w720dp-h1080dp-port"); c.configurationChange(a.resources.configuration.also { it.orientation = 1 }); idle(); println("u=$u depois=${ed(a).canUndo} tool=${ed(a).tool.id} mesma=${c.get() === a}"); shot(c.get(), "$t-27-girado"); Assert.assertTrue(u && ed(a).canUndo && c.get() === a); shot(a, "$t-27-girado"); click("Camada"); shot(a, "$t-28-menu") }
    @Test fun k() { val a = start(); paint(a); val f = app.nanquim.engine.Filters.list.first { it.name == "Redemoinho" }; call(a, "filterPanel", f); idle(900); shot(a, "$t-29-filtro") }
    fun winTap(root: View, v: View) { val xy = IntArray(2); v.getLocationInWindow(xy); val r = IntArray(2); root.getLocationInWindow(r); val x = xy[0] - r[0] + v.width / 2f; val y = xy[1] - r[1] + v.height / 2f; val t = SystemClock.uptimeMillis(); for (k in intArrayOf(0, 1)) { val e = MotionEvent.obtain(t, t + k * 60, k, x, y, 0); root.dispatchTouchEvent(e); e.recycle(); idle(80) }; idle(400) }
    fun seek(n: String): Pair<View, View> { for (w in wins().reversed()) for (v in all(w)) if ((v.isClickable || v.isFocusable) && v.isShown && Tut.name(v) == n) return w to v; error("não achei $n") }
    fun hitN(n: String) { val (w, v) = seek(n); winTap(w, v) }
    @Test fun l() { val a = start(); val e = ed(a); val t0 = e.tool.name; hitN("Tutorial"); Assert.assertTrue(Tut.on); shot(a, "tutorial-ligado")
        hitN("Preencher"); Assert.assertEquals(t0, e.tool.name); Assert.assertFalse(Tut.on); shot(a, "tutorial-explica"); hitN("Explicar outro"); Assert.assertTrue(Tut.on); hitN("Camada"); hitN("Abrir"); idle(500); hitN("Nova camada vetorial"); shot(a, "tutorial-item"); val n = e.rows.size; hitN("Entendi"); Assert.assertEquals(n, e.rows.size)
        Tut.set(true); hitN("Sair"); Assert.assertFalse(Tut.on); hitN("Borracha"); Assert.assertEquals("Borracha", e.tool.name) }
    @Test fun m() { val a = start(); val e = ed(a); call(a, "showR", true, 1); val nm = e.rows.first { it.id == e.active }.name; hitN("Bloquear $nm"); sync(a); Assert.assertTrue(e.rows.first { it.id == e.active }.locked); shot(a, "cadeado")
        val h0 = e.doc.cur!!.px.copy(); e.fillAll(); sync(a); Assert.assertTrue(same(h0, e.doc.cur!!.px)); e.deleteLayer(); sync(a); Assert.assertNotNull(e.rows.firstOrNull { it.name == nm }); hitN("Desbloquear $nm"); sync(a); e.fillAll(); sync(a); Assert.assertFalse(same(h0, e.doc.cur!!.px)) }
    fun same(a: Tiles, b: Tiles): Boolean { val r = IRect(0, 0, a.w, a.h); val x = a.toFlat(); val y = b.toFlat(); return x.contentEquals(y) }
    @Test fun n() { val a = start(); val e = ed(a); val n = e.rows.size; val im = IntArray(300 * 200) { val x = it % 300; val y = it / 300; if (hypot(x - 150f, y - 100f) < 90) 0xffd98c3f.toInt() else if ((x / 20 + y / 20) % 2 == 0) 0xff9dbb7a.toInt() else 0xffdfe8cf.toInt() }
        (a as EditorActivity).placeImage(im, 300, 200, "foto do gato"); sync(a); idle(600); Assert.assertEquals(n + 1, e.rows.size); Assert.assertNotNull(e.flo); shot(a, "imagem"); hitN("Aplicar"); sync(a); Assert.assertNull(e.flo); call(a, "showR", true, 1); shot(a, "imagem-camadas") }
    fun multi(a: Activity, n: Int, ms: Long, jit: Float) { val cv = all(a.window.decorView).first { it is CanvasView }; val t = SystemClock.uptimeMillis(); val r = java.util.Random(3)
        fun ev(act: Int, c: Int, dt: Long) { val pp = Array(c) { MotionEvent.PointerProperties().apply { id = it; toolType = MotionEvent.TOOL_TYPE_FINGER } }; val pc = Array(c) { MotionEvent.PointerCoords().apply { x = 700f + it * 180 + r.nextFloat() * jit; y = 600f + it * 40 + r.nextFloat() * jit; pressure = .5f; size = .1f } }; val e = MotionEvent.obtain(t, t + dt, act, c, pp, pc, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0); cv.dispatchTouchEvent(e); e.recycle() }
        ev(0, 1, 0); for (k in 1 until n) ev(MotionEvent.ACTION_POINTER_DOWN or (k shl 8), k + 1, 12L * k); for (k in 1..12) ev(2, n, 40 + (ms - 60) * k / 12); for (k in n - 1 downTo 1) ev(MotionEvent.ACTION_POINTER_UP or (k shl 8), k + 1, ms - 5); ev(1, 1, ms); idle(400) }
    /** Dois dedos ao mesmo tempo desfazem, mesmo com tremor, desenhando ou não com o dedo. */
    @Test fun o() { val a = start(); val e = ed(a); val z = e.doc.cur!!.px.copy(); val cv = all(a.window.decorView).first { it is CanvasView } as CanvasView
        for (m in 0..2) { e.fingerDraw = m; e.fg = 0xff000000.toInt() + 1000 * (m + 1); e.fillAll(); sync(a); val f = e.doc.cur!!.px.copy(); Assert.assertFalse(same(z, f)); val s0 = cv.scale; multi(a, 2, 330, 14f); sync(a); Assert.assertTrue("modo $m", same(z, e.doc.cur!!.px)); Assert.assertEquals(s0, cv.scale, 1e-6f); multi(a, 3, 300, 14f); sync(a); Assert.assertTrue("refaz $m", same(f, e.doc.cur!!.px)); multi(a, 2, 200, 4f); sync(a); Assert.assertTrue(same(z, e.doc.cur!!.px)) } }
    /** Atualização: acha a versão nova, baixa, confere o arquivo e recusa um arquivo estragado. */
    @Test fun p() { val a = start() as EditorActivity; val apk = ByteArray(300000) { (it * 7).toByte() }; val ok = java.security.MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }; var sha = ok; var code = 9
        val s = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0); fun put(p: String, b: () -> ByteArray) { s.createContext(p) { h -> val r = b(); h.sendResponseHeaders(200, r.size.toLong()); h.responseBody.use { it.write(r) } } }
        put("/versao.json") { """{"codigo":$code,"versao":"0.9","arquivo":"n.apk","sha256":"$sha","novidades":["Pincéis do Krita","Importar pincéis .sut"]}""".toByteArray() }; put("/n.apk") { apk }; s.start(); Update.fake = "http://127.0.0.1:${s.address.port}/versao.json"
        fun texts() = wins().flatMap { all(it) }.filterIsInstance<android.widget.TextView>().filter { it.isShown }.map { it.text.toString() }
        fun until(t: String) { for (k in 0..60) { if (texts().any { it.contains(t) }) return; Thread.sleep(50); idle(60) }; error("sem '$t': " + texts().takeLast(6)) }
        Update.open(a); until("Versão 0.9 disponível"); shot(a, "atualizar"); hitN("Atualizar"); until("Falta uma permissão"); shot(a, "atualizar-permissao"); shut()
        org.robolectric.Shadows.shadowOf(a.packageManager).setCanRequestPackageInstalls(true); Update.open(a); until("Versão 0.9"); hitN("Atualizar"); for (k in 0..60) { Thread.sleep(50); idle(60) }; println(texts().takeLast(4)); val f = java.io.File(a.cacheDir, "novo.apk"); Assert.assertTrue(f.readBytes().contentEquals(apk)); println("sessões: " + a.packageManager.packageInstaller.mySessions.size); shut()
        sha = ok.reversed(); Update.open(a); until("Versão 0.9"); hitN("Atualizar"); until("incompleto"); shut(); code = 1; Update.open(a); until("está atualizado"); shut(); s.stop(0); Update.fake = "http://127.0.0.1:1/v"; Update.open(a); until("Confira a internet"); shut() }
    /** Nenhum botão pode ficar sem explicação. */
    /** Pincéis do Krita: um traço de cada em uma folha, lista por categoria e submenu. */
    @Test fun q() { val a = start(); val e = ed(a); val n = listOf("b) Basic-5 Size", "c) Pencil-6 Quick Shade", "d) Ink-8 Sumi-e", "f) Dry Bristles", "f) Dry Bristles Eroded", "g) Dry Textured Creases", "h) Chalk Grainy", "j) WaterC Flat Decay", "j) WaterC Special Splats", "y) Texture Reptiles", "y) Texture Leaves", "z) Stamp Grass", "z) Stamp Hearts", "t) Shapes Fill", "z) Stamp Sparkles", "i) Wet Smear"); val cs = intArrayOf(0xff24301a.toInt(), 0xff4d6b2a.toInt(), 0xffb0562f.toInt(), 0xff2f6f8f.toInt(), 0xff8a4b7a.toInt())
        Assert.assertEquals(113, e.brushes.count { it.cat == "Krita" })
        for ((i, x) in n.withIndex()) { val b = e.brushes.first { it.name == x && it.cat == "Krita" }; e.selectBrush(b); Assert.assertEquals("Krita", e.tool.id); e.color(cs[i % 5]); val ox = 60f + i % 2 * 1050f; val oy = 120f + i / 2 * 165f; pen(a, line(ox + 60, oy, ox + 330, oy + 60, ox + 640, oy - 60, ox + 930, oy)); Assert.assertTrue(x, e.canUndo) }
        idle(300); call(a, "showL", true); Thread.sleep(1500); idle(); shot(a, "$t-krita"); click("Pincéis do Krita"); Thread.sleep(2500); idle(); shot(a, "$t-krita-menu"); val b = e.brushes.first { it.name.startsWith("x) Filter Blur") }; e.selectBrush(b); val r = Brush.decode(b.encode()); Assert.assertEquals(b.kr, r.kr); Assert.assertEquals("x", e.krCat) }
    /** Importa .sut pelo menu, desenha, troca de pincel e restaura. */
    @Test fun r() { val a = start(); val e = ed(a); e.select(Tools.of("Importados")); idle(); call(a, "showL", true); shot(a, "$t-sut-vazio"); val dir = File(System.getProperty("sut")!!); val fs = dir.listFiles()!!.filter { it.extension == "sut" }.sortedBy { it.name.substringBefore(' ').toInt() }
        val us = fs.map { android.net.Uri.fromFile(it) }; val cr = shadowOf(a.contentResolver); fs.forEachIndexed { i, f -> cr.registerInputStream(us[i], f.inputStream()) }
        if (System.getProperty("tag") == "F") call(a, "importSut") else { click("Arquivo"); click("Importar pincéis…") }; val it0 = shadowOf(a).nextStartedActivityForResult; Assert.assertEquals(android.content.Intent.ACTION_OPEN_DOCUMENT, it0.intent.action); val cd = android.content.ClipData.newRawUri("", us[0]); us.drop(1).forEach { cd.addItem(android.content.ClipData.Item(it)) }
        shadowOf(a).receiveResult(it0.intent, Activity.RESULT_OK, Intent().apply { clipData = cd }); for (k in 0..8) sync(a); shot(a, "$t-sut-notas"); click("Entendi"); val l = e.brushes.filter { it.cat == "Importados" }; Assert.assertEquals(fs.size, l.size); Assert.assertEquals("Importados", e.tool.id)
        val cs = intArrayOf(0xff24301a.toInt(), 0xff4d6b2a.toInt(), 0xffb0562f.toInt(), 0xff2f6f8f.toInt(), 0xff8a4b7a.toInt())
        call(a, "showL", false); for ((i, b) in l.withIndex()) { if (b.erase) continue; e.selectBrush(b); e.color(cs[i % 5]); val ox = 60f + i % 2 * 1050f; val oy = 120f + i / 2 * 165f; pen(a, line(ox + 60, oy, ox + 330, oy + 60, ox + 640, oy - 60, ox + 930, oy)); Assert.assertTrue(b.name, e.canUndo) }
        call(a, "showL", true); idle(300); Thread.sleep(1500); idle(); shot(a, "$t-sut"); val b = e.brush; b[P.SIZE] = 300f; call(a, "brushMenu", b); click("Restaurar o original"); Assert.assertNotEquals(300f, e.brush[P.SIZE]); Assert.assertEquals(Brush.decode(e.brush.encode()).krita!!.m, e.brush.krita!!.m)
        cr.registerInputStream(us[1], fs[1].inputStream()); e.importSut(listOf({ fs[1].readBytes() })) { _, _ -> }; sync(a); idle(); Assert.assertEquals(fs.size, e.brushes.count { it.cat == "Importados" }); e.importSut(listOf({ ByteArray(900) { 5 } })) { _, _ -> Assert.fail() }; sync(a); idle(); Assert.assertEquals(fs.size, e.brushes.count { it.cat == "Importados" }) }
    @Test fun cobre() { val a = start(); val e = ed(a); val falta = LinkedHashSet<String>(); var ok = 0; fun chk() { idle(60); for (w in wins()) for (v in all(w)) if (v.isClickable && v.isShown) { val n = Tut.name(v) ?: continue; if (Tut.tip(v) == null) falta.add(n) else ok++ } }
        for (t in Tools.all) { e.select(t); idle(150); call(a, "showL", true); chk(); @Suppress("UNCHECKED_CAST") (EditorActivity::class.java.getDeclaredField("groupsOpen").let { it.isAccessible = true; it.get(a) as MutableSet<String> }).addAll(P.values().map { it.group }); if (t.brush) { call(a, "sub"); chk() } }
        for (k in 0..2) { EditorActivity::class.java.getDeclaredField("colorTab").let { it.isAccessible = true; it.setInt(a, k) }; call(a, "color"); chk() }; call(a, "showR", true, 1); chk()
        @Suppress("UNCHECKED_CAST") val m = EditorActivity::class.java.getDeclaredMethod("getMenus").let { it.isAccessible = true; it.invoke(a) as List<Pair<String, () -> List<Triple<String, String?, () -> Unit>>>> }; for ((n, l) in m) if (n != "Filtro") for (t in l()) if (Help.find(t.first, n) == null) falta.add("$n/${t.first}") else ok++ else println("filtros: " + l().map { it.first })
        println("explicados=$ok sem explicação=$falta") }

    /* ---------- caneta e palma da mão ---------- */
    class Pt(val id: Int, val x: Float, val y: Float, val tool: Int = MotionEvent.TOOL_TYPE_FINGER, val major: Float = 40f, val p: Float = .5f)
    /** Evento com vários contatos; t em ms desde o começo do teste. */
    fun put(v: View, act: Int, idx: Int, dt: Long, dev: Int, vararg q: Pt, flags: Int = 0) { val pp = Array(q.size) { MotionEvent.PointerProperties().apply { id = q[it].id; toolType = q[it].tool } }; val pc = Array(q.size) { MotionEvent.PointerCoords().apply { x = q[it].x; y = q[it].y; pressure = q[it].p; size = .1f; touchMajor = q[it].major } }
        val src = InputDevice.SOURCE_TOUCHSCREEN or InputDevice.SOURCE_STYLUS     // como nas telas que juntam dedo e caneta
        val e = MotionEvent.obtain(down, down + dt, act or (idx shl 8), q.size, pp, pc, 0, 0, 1f, 1f, dev, 0, src, flags); if (act == MotionEvent.ACTION_HOVER_MOVE || act == MotionEvent.ACTION_HOVER_EXIT) v.dispatchGenericMotionEvent(e) else v.dispatchTouchEvent(e); e.recycle() }
    private val PEN = MotionEvent.TOOL_TYPE_STYLUS
    private fun view(v: CanvasView) = listOf("ox", "oy", "scale", "rot").map { n -> CanvasView::class.java.getDeclaredField(n).let { it.isAccessible = true; it.getFloat(v) } }
    private fun near(a: List<Float>, b: List<Float>) = a.zip(b).all { abs(it.first - it.second) < .01f }
    private fun stroke(v: View, t0: Long, dev: Int = 7, n: Int = 20) { put(v, 0, 0, t0, dev, Pt(0, 700f, 500f, PEN)); for (k in 1..n) put(v, 2, 0, t0 + k * 8, dev, Pt(0, 700f + k * 12, 500f, PEN)); put(v, 1, 0, t0 + n * 8 + 8, dev, Pt(0, 700f + n * 12, 500f, PEN)) }
    private fun px(a: Activity) = ed(a).doc.cur!!.px.copy()
    private fun scene(f: (Activity, Ed, CanvasView) -> Unit) { val a = start(); val e = ed(a); e.sawPen = true; e.selectBrush(e.brushes.first { it.name == "Nanquim técnico" }); idle(); down = SystemClock.uptimeMillis(); f(a, e, cv(a)) }
    @Test fun palmaAntesDaCaneta() = scene { a, e, v -> val z = px(a); val w0 = view(v); val c = e.fg
        put(v, 0, 0, 0, 3, Pt(0, 900f, 900f)); for (k in 1..6) put(v, 2, 0, k * 10L, 3, Pt(0, 900f + k * 6, 900f)); Assert.assertFalse("a tela anda com um dedo", near(w0, view(v)))
        put(v, 3, 0, 70, 3, Pt(0, 936f, 900f)); Assert.assertTrue("cancelar devolve a tela", near(w0, view(v))); stroke(v, 80); sync(a); Assert.assertFalse(same(z, px(a))); Assert.assertEquals(c, e.fg) }
    @Test fun palmaNoMeioDoTraco() = scene { a, e, v -> val z = px(a); val w0 = view(v)
        put(v, 0, 0, 0, 7, Pt(0, 700f, 500f, PEN)); for (k in 1..5) put(v, 2, 0, k * 8L, 7, Pt(0, 700f + k * 12, 500f, PEN)); put(v, 0, 0, 44, 3, Pt(0, 1000f, 900f)); put(v, 2, 0, 46, 3, Pt(0, 1040f, 900f)); for (k in 6..20) put(v, 2, 0, k * 8L, 7, Pt(0, 700f + k * 12, 500f, PEN)); put(v, 1, 0, 170, 3, Pt(0, 1040f, 900f)); put(v, 1, 0, 176, 7, Pt(0, 940f, 500f, PEN)); sync(a)
        Assert.assertTrue(near(w0, view(v))); val um = px(a); Assert.assertFalse(same(z, um)); e.undo(); sync(a); Assert.assertTrue("um traço só", same(z, px(a))) }
    /** Tela que entrega caneta e mão no mesmo gesto: antes a caneta era ignorada. */
    @Test fun canetaEntraNoGestoDaPalma() = scene { a, e, v -> val z = px(a); val w0 = view(v); val m = Pt(0, 900f, 900f)
        put(v, 0, 0, 0, 3, m); put(v, 5, 1, 30, 3, m, Pt(1, 700f, 500f, PEN)); for (k in 1..15) put(v, 2, 0, 30 + k * 8L, 3, m, Pt(1, 700f + k * 12, 500f, PEN)); put(v, 6, 1, 160, 3, m, Pt(1, 880f, 500f, PEN)); sync(a); val um = px(a); Assert.assertFalse("a caneta risca", same(z, um)); Assert.assertTrue(near(w0, view(v)))
        put(v, 2, 0, 170, 3, Pt(0, 960f, 950f)); put(v, 1, 0, 400, 3, Pt(0, 960f, 950f)); sync(a); Assert.assertTrue("a palma que ficou não faz nada", same(um, px(a)) && near(w0, view(v))) }
    @Test fun maoComCanetaPerto() = scene { a, e, v -> stroke(v, 0); sync(a); val um = px(a); val w0 = view(v); val c = e.fg
        put(v, 0, 0, 200, 3, Pt(0, 900f, 900f), Pt(1, 990f, 940f)); put(v, 2, 0, 230, 3, Pt(0, 930f, 900f), Pt(1, 1020f, 940f)); put(v, 1, 0, 260, 3, Pt(0, 930f, 900f)); sync(a); Assert.assertTrue("logo após o traço", same(um, px(a)) && near(w0, view(v)))
        put(v, MotionEvent.ACTION_HOVER_MOVE, 0, 900, 7, Pt(0, 800f, 500f, PEN)); put(v, 0, 0, 950, 3, Pt(0, 900f, 900f)); for (k in 1..5) put(v, 2, 0, 950 + k * 10L, 3, Pt(0, 900f + k * 9, 900f)); idle(700); put(v, 1, 0, 1700, 3, Pt(0, 945f, 900f)); sync(a); Assert.assertTrue("um dedo com a caneta no ar", near(w0, view(v))); Assert.assertEquals("não pega cor", c, e.fg)
        put(v, MotionEvent.ACTION_HOVER_MOVE, 0, 1800, 7, Pt(0, 800f, 500f, PEN)); put(v, 0, 0, 1900, 3, Pt(0, 600f, 600f)); put(v, 5, 1, 1915, 3, Pt(0, 600f, 600f), Pt(1, 800f, 620f)); put(v, 6, 1, 2000, 3, Pt(0, 600f, 600f), Pt(1, 800f, 620f)); put(v, 1, 0, 2010, 3, Pt(0, 600f, 600f)); sync(a); Assert.assertFalse("dois dedos da outra mão ainda desfazem", same(um, px(a))) }
    @Test fun palmaLargaECancelada() = scene { a, e, v -> stroke(v, 0); sync(a); val um = px(a); val w0 = view(v); fun two(t: Long, mj: Float, fl: Int) { put(v, 0, 0, t, 3, Pt(0, 600f, 600f)); put(v, 5, 1, t + 12, 3, Pt(0, 600f, 600f), Pt(1, 800f, 620f, major = mj)); put(v, 6, 1, t + 90, 3, Pt(0, 600f, 600f), Pt(1, 800f, 620f, major = mj), flags = fl); put(v, 1, 0, t + 100, 3, Pt(0, 600f, 600f)); sync(a) }
        two(1000, 900f, 0); Assert.assertTrue("palma larga não desfaz", same(um, px(a)) && near(w0, view(v))); two(2000, 40f, MotionEvent.FLAG_CANCELED); Assert.assertTrue("toque anulado pelo Android não desfaz", same(um, px(a)))
        e.palmGuard = false; two(3000, 900f, 0); Assert.assertFalse("sem proteção, vale", same(um, px(a))) }
    /** Dois dedos para desfazer, escorregando para baixo: a tela não pode sair do lugar em nenhum momento. */
    @Test fun desfazerSemArrastar() = scene { a, e, v -> val z = px(a); val w0 = view(v); val d = a.resources.displayMetrics.density; var t = 0L
        fun two(slip: Float, ms: Long, first: Float = 0f, still: Boolean = true) { t += 1000; stroke(v, t); sync(a); Assert.assertFalse(same(z, px(a))); t += 1000; put(v, 0, 0, t, 3, Pt(0, 700f, 600f)); if (first > 0) put(v, 2, 0, t + 20, 3, Pt(0, 700f, 600f + first * d)); put(v, 5, 1, t + 30, 3, Pt(0, 700f, 600f + first * d), Pt(1, 900f, 620f))
            for (k in 1..8) { val y = first * d + slip * d * k / 8; put(v, 2, 0, t + 30 + (ms - 40) * k / 8, 3, Pt(0, 700f, 600f + y), Pt(1, 900f, 620f + slip * d * k / 8)); if (still) Assert.assertTrue("parada com escorregão de $slip dp", near(w0, view(v))) }
            put(v, 6, 1, t + ms - 4, 3, Pt(0, 700f, 600f + (first + slip) * d), Pt(1, 900f, 620f + slip * d)); put(v, 1, 0, t + ms, 3, Pt(0, 700f, 600f + (first + slip) * d)); idle(500); sync(a); Assert.assertTrue("desfez ($slip dp, $ms ms)", same(z, px(a))); Assert.assertTrue("no lugar", near(w0, view(v))) }
        two(6f, 150L); two(16f, 300L); two(-16f, 460L); two(26f, 220L, still = false); two(3f, 200L, first = 10f)
        // arrastar de verdade continua funcionando, sem salto no começo e sem desfazer
        t += 1000; stroke(v, t); sync(a); val um = px(a); t += 1000; put(v, 0, 0, t, 3, Pt(0, 700f, 600f)); put(v, 5, 1, t + 10, 3, Pt(0, 700f, 600f), Pt(1, 900f, 620f)); var y0 = view(v)[1]; var salto = 0f
        for (k in 1..40) { put(v, 2, 0, t + 10 + k * 16L, 3, Pt(0, 700f, 600f + k * 8), Pt(1, 900f, 620f + k * 8)); val y = view(v)[1]; salto = maxOf(salto, abs(y - y0)); y0 = y }; val andou = y0 - w0[1]; put(v, 6, 1, t + 900, 3, Pt(0, 700f, 920f), Pt(1, 900f, 940f)); put(v, 2, 0, t + 910, 3, Pt(0, 700f, 926f)); put(v, 1, 0, t + 920, 3, Pt(0, 700f, 926f)); sync(a)
        println("arrasto de 320 px: a tela andou $andou px, maior salto $salto px"); Assert.assertTrue(andou in 260f..320f && salto < 9f); Assert.assertTrue(same(um, px(a))) }
    /** Quem já tinha o app recebe os lápis novos, sem perder os seus e sem trazer de volta o que excluiu. */
    @Test fun lapisNovos() { val app = RuntimeEnvironment.getApplication(); val nomes = Presets.pencils().map { it.name }; val a = start(); val e = ed(a); Assert.assertTrue(e.brushes.map { it.name }.containsAll(nomes))
        e.brushes.removeAll { it.name in nomes }; val hb = e.brushes.first { it.name == "Lápis HB" }; hb[P.SIZE] = 33f; val meu = Brush("Meu lápis", "Lápis"); e.brushes.add(meu); e.savePrefs(); fun prefs() = Ed::class.java.getDeclaredField("prefs").let { it.isAccessible = true; it.get(e) as android.content.SharedPreferences }
        prefs().edit().remove("lapis").commit()
        fun novo() = Ed(app, File(app.filesDir, "x.nqm"), "x")
        val e2 = novo(); val l = e2.brushes.filter { it.cat == "Lápis" }; Assert.assertEquals(nomes.size + 7, l.size); Assert.assertEquals(33f, l.first { it.name == "Lápis HB" }[P.SIZE]); Assert.assertTrue(l.any { it.name == "Meu lápis" }); e2.brushes.removeAll { it.name == "Lápis 4H" }; e2.savePrefs(); Assert.assertFalse(novo().brushes.any { it.name == "Lápis 4H" }) }
    @Test fun fotoLapis() { val a = start(); val e = ed(a); val l = e.brushes.filter { it.cat == "Lápis" }; for ((i, b) in l.withIndex()) { e.selectBrush(b); e.color(if (b.name.contains("cor") || b.name.contains("aqua")) 0xffb0562f.toInt() else 0xff24301a.toInt()); val ox = 60f + i % 3 * 700f; val oy = 110f + i / 3 * 165f; pen(a, line(ox + 20, oy, ox + 200, oy + 50, ox + 400, oy - 50, ox + 600, oy, n = 60)) }
        e.selectBrush(l.first { it.name == "Lápis 2B" }); call(a, "showL", true); Thread.sleep(1500); idle(); shot(a, "lapis"); (a as EditorActivity).let { call(it, "menu", 7.coerceAtMost(menusN(it) - 1), null) }; shot(a, "menu-caneta") }
    private fun menusN(a: Activity) = (EditorActivity::class.java.getDeclaredMethod("getMenus").let { it.isAccessible = true; it.invoke(a) as List<*> }).size
}
