package app.nanquim.ui

import android.app.ActivityManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.*
import android.os.Bundle
import android.view.*
import android.widget.*
import app.nanquim.engine.*
import java.io.File
import kotlin.math.*

/** Modelo 3D com luz ajustável. Devolve uma imagem para usar como referência: não toca no desenho. Os modelos só são lidos quando esta tela abre. */
class ModelActivity : StudyPage() {
    companion object { const val ASK = 7; const val FILE = "arquivo"; const val NAME = "nome" }
    private lateinit var s: Scene3; private var gl: View3? = null; private var seq = 0; private var busy = false; private val marks = ArrayList<() -> Unit>(); private val bars = ArrayList<() -> Unit>(); private var wait: TextView? = null; private val prefs get() = getSharedPreferences("nq", 0)
    override fun onCreate(b: Bundle?) { super.onCreate(b); s = Scene3.read(prefs.getString("m3d", null)) }
    override fun content() { if (gl == null) build() }
    override fun onResume() { super.onResume(); gl?.onResume() }
    override fun onPause() { super.onPause(); gl?.onPause(); prefs.edit().putString("m3d", s.write()).apply() }
    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); build() }
    private fun build() { marks.clear(); bars.clear(); val m = resources.displayMetrics; val land = m.widthPixels > m.heightPixels
        if ((getSystemService(ACTIVITY_SERVICE) as ActivityManager).deviceConfigurationInfo.reqGlEsVersion < 0x30000) return page("Modelo 3D") { addView(label("Este aparelho não tem o recurso de vídeo que o modelo 3D precisa (OpenGL ES 3).", 15f)) }
        val old = gl; val v = old ?: View3(this, s) { e -> android.util.Log.e("Modraw", e); say("Não consegui mostrar o modelo 3D neste aparelho.") }.also { gl = it }; (v.parent as? ViewGroup)?.removeView(v)
        val area = FrameLayout(this).apply { setBackgroundColor(Th.p.mat); addView(v, FrameLayout.LayoutParams(MP, MP)); addView(label("", 15f).apply { gravity = Gravity.CENTER; background = rect(Th.p.panel, dp(8).toFloat()); setPadding(dp(16), dp(10), dp(16), dp(10)); visibility = View.GONE }.also { wait = it }, FrameLayout.LayoutParams(WC, WC, Gravity.CENTER))
            addView(row { background = rect(Th.p.panel, dp(24).toFloat(), Th.p.line); setPadding(dp(6), 0, dp(6), 0); val turn = icon("rotr", "Girar o modelo", !v.pan) { v.pan = false; mark() }; val move = icon("move", "Deslocar o modelo", v.pan) { v.pan = true; mark() }; marks.add { turn.isSelected = !v.pan; move.isSelected = v.pan }; addView(turn); addView(move); addView(icon("minus", "Afastar o modelo") { v.zoom(1 / 1.25f) }); addView(icon("plus", "Aproximar o modelo") { v.zoom(1.25f) }); addView(icon("fit", "Enquadrar o modelo") { v.center() }) }, FrameLayout.LayoutParams(WC, dp(48), Gravity.BOTTOM or Gravity.START).apply { setMargins(dp(12), 0, 0, dp(12)) }) }
        val panel = ScrollView(this).apply { setBackgroundColor(Th.p.panel); isFillViewport = true; addView(col { setPadding(dp(8), dp(4), dp(8), dp(24)); controls(v) }) }
        setContentView(col { setBackgroundColor(Th.p.bg); addView(row { setPadding(dp(8), dp(4), dp(12), dp(4)); addView(icon("left", "Voltar") { finish() }); addView(label("Modelo 3D", 20f, bold = true).apply { setPadding(dp(8), 0, 0, 0); maxLines = 1 }, lp(0, WC, 1f)); addView(tutorial(), lp(WC, WC).apply { rightMargin = dp(8) }); addView(btn("Usar como referência", true) { use() }) }, lp(MP, WC))
            addView(if (land) row { gravity = Gravity.FILL; addView(area, lp(0, MP, 1f)); addView(panel, lp(dp(320), MP)) } else col { addView(area, lp(MP, 0, 1f)); addView(panel, lp(MP, (m.heightPixels * .4f).roundToInt())) }, lp(MP, 0, 1f)) })
        mark(); if (old == null) load(true) }
    private fun mark() { for (f in marks) f() }
    private fun LinearLayout.seg(names: List<String>, get: () -> Int, set: (Int) -> Unit) = addView(row { background = rect(Th.p.raised, dp(8).toFloat(), Th.p.line); setPadding(dp(3), dp(3), dp(3), dp(3)); for ((i, n) in names.withIndex()) { val b = label(n, 14f, bold = true).apply { gravity = Gravity.CENTER; isClickable = true; isFocusable = true; contentDescription = n; maxLines = 1; setOnClickListener { if (get() != i) { set(i); mark() } } }; marks.add { val on = get() == i; b.isSelected = on; b.background = if (on) rect(Th.p.accent, dp(6).toFloat()) else pressable(); b.setTextColor(if (on) Th.p.onAccent else Th.p.text) }; addView(b, lp(0, dp(40), 1f)) } }, lp(MP, WC).apply { setMargins(dp(8), dp(3), dp(8), dp(5)) })
    private fun LinearLayout.controls(v: View3) { val l = s.lamp
        addView(head("Modelo")); seg(Body.values().map { it.label }, { s.body.ordinal }) { s.body = Body.values()[it]; s.cam.yaw = s.body.start; s.cam.pitch = 0f; load(true) }
        addView(head("Aparência")); seg(Skin.values().map { it.label }, { s.skin.ordinal }) { val was = s.skin; s.skin = Skin.values()[it]; load(was == Skin.PLANOS || s.skin == Skin.PLANOS || s.skin == Skin.MUSCULOS || was == Skin.MUSCULOS) }
        addView(head("Luzes prontas")); addView(row { gravity = Gravity.TOP; setPadding(dp(6), 0, dp(6), dp(2)); for (r in Lamp.Ready.values()) { val b = col { gravity = Gravity.CENTER_HORIZONTAL; isClickable = true; isFocusable = true; contentDescription = "Luz " + r.label.lowercase(); setPadding(0, dp(6), 0, dp(4)); addView(ImageView(context).apply { setImageBitmap(ball(r, dp(38))) }, lp(dp(38), dp(38))); addView(label(r.label, 12f).apply { maxLines = 1; gravity = Gravity.CENTER; setPadding(0, dp(3), 0, 0) }); setOnClickListener { l.set(r); for (f in bars) f(); v.moved(); mark() } }
            marks.add { val on = l.az == r.az && l.alt == r.alt && l.power == r.power && l.hard == r.hard && l.soft == r.soft; b.isSelected = on; b.background = if (on) rect(Th.soft(70), dp(8).toFloat(), Th.p.accent, dp(2)) else pressable(0, dp(8).toFloat()) }; addView(b, lp(0, WC, 1f, dp(1))) } }, lp(MP, WC))
        fun bar(n: String, a: Float, b: Float, u: String, curve: Float, get: () -> Float, set: (Float) -> Unit) { val f = Fill(context, n, a, b, get(), u, curve) { set(it); v.moved(); mark() }; bars.add { f.value = get() }; addView(f) }
        addView(head("Luz")); bar("Direção", -180f, 180f, "°", 1f, { l.az }) { l.az = it }; bar("Altura", -90f, 90f, "°", 1f, { l.alt }) { l.alt = it }; bar("Intensidade", 0f, 200f, "%", 1f, { l.power * 100 }) { l.power = it / 100 }; bar("Dureza", 0f, 100f, "%", 1f, { l.hard * 100 }) { l.hard = it / 100 }
        bar("Luz ambiente", 0f, 100f, "%", 1f, { l.soft * 100 }) { l.soft = it / 100 }
        addView(head("Câmera")); bar("Distância focal", Cam3.NEAR, Cam3.FAR, " mm", 2f, { s.cam.focal }) { s.cam.focal = it }
        addView(Flow(context, dp(6)).apply { setPadding(dp(8), dp(4), dp(8), 0); for ((n, y, p) in listOf(Triple("Frente", 0f, 0f), Triple("Três quartos", 35f, 0f), Triple("Perfil", 90f, 0f), Triple("Costas", 180f, 0f), Triple("De cima", 25f, 40f), Triple("Por baixo", 25f, -40f))) addView(btn(n) { s.cam.yaw = if (y == 180f) -180f else y; s.cam.pitch = p; v.moved() }.apply { textSize = 13f; minHeight = dp(40); contentDescription = "Vista: ${n.lowercase()}" }) }, lp(MP, WC))
        addView(item("Créditos dos modelos", "Quem fez e com qual licença") { credits() }, lp(MP, WC).apply { topMargin = dp(12) }) }
    /** Esfera com a luz pronta, para escolher pela aparência e não pelo nome. */
    private fun ball(r: Lamp.Ready, n: Int): Bitmap { val d = Lamp().apply { set(r) }.dir(); val p = IntArray(n * n); val q = n / 2f; for (y in 0 until n) for (x in 0 until n) { val a = (x + .5f - q) / q; val b = -(y + .5f - q) / q; val z2 = 1 - a * a - b * b; if (z2 > -.06f) { val z = sqrt(max(0f, z2)); val g = (.6f * (r.soft + r.power * max(0f, a * d[0] + b * d[1] + z * d[2]))).coerceIn(0f, 1f).pow(1 / 2.2f); val k = (g * 255).roundToInt(); p[y * n + x] = Color.argb(((z2 + .06f) / .06f * 255).coerceIn(0f, 255f).roundToInt(), k, k, k) } }; return Bitmap.createBitmap(p, n, n, Bitmap.Config.ARGB_8888) }
    private fun say(t: String) { wait?.let { it.text = t; it.visibility = if (t.isEmpty()) View.GONE else View.VISIBLE } }
    private fun load(center: Boolean) { val k = ++seq; val f = s.file; val flat = s.skin == Skin.PLANOS; val v = gl ?: return; val late = Runnable { if (k == seq) say("Abrindo o modelo…") }; v.postDelayed(late, 250)
        io.execute { val m = if (k != seq) null else try { assets.open(f).use { Mesh3.read(it, flat) } } catch (e: java.io.IOException) { null } catch (e: RuntimeException) { null } catch (e: OutOfMemoryError) { null }; runOnUiThread { v.removeCallbacks(late); if (k != seq || isDestroyed) return@runOnUiThread; if (m == null) say("Não consegui abrir este modelo.") else { say(""); v.show(m, center) } } } }
    private fun use() { val v = gl ?: return; if (busy) return; busy = true; v.photo(Refs.MAX) { b -> if (b == null) { busy = false; toast("Não consegui tirar a imagem do modelo"); return@photo }; val f = File(cacheDir, "modelo.jpg"); io.execute { val ok = try { Refs.write(trim(b), f); true } catch (e: java.io.IOException) { false }; runOnUiThread { busy = false; if (ok) { setResult(RESULT_OK, Intent().putExtra(FILE, f.path).putExtra(NAME, s.name)); finish() } else toast("Não consegui guardar a imagem. Confira o espaço livre no aparelho.") } } } }
    /** Tira a sobra lisa em volta do modelo e deixa uma margem, para ele aparecer grande no painel de referência. */
    private fun trim(b: Bitmap): Bitmap { val w = b.width; val h = b.height; val p = IntArray(w * h); b.getPixels(p, 0, w, 0, 0, w, h); val g = Th.p.mat; fun far(c: Int) = abs((c shr 8 and 255) - (g shr 8 and 255)) + abs((c and 255) - (g and 255)) + abs((c shr 16 and 255) - (g shr 16 and 255)) > 6
        var x0 = w; var x1 = -1; var y0 = h; var y1 = -1
        for (y in 0 until h) for (x in 0 until w) if (far(p[y * w + x])) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }; if (x1 < 0) return b; val m = (max(x1 - x0, y1 - y0) * .07f).roundToInt() + 8; x0 = max(0, x0 - m); y0 = max(0, y0 - m); x1 = min(w - 1, x1 + m); y1 = min(h - 1, y1 + m); return Bitmap.createBitmap(b, x0, y0, x1 - x0 + 1, y1 - y0 + 1) }
    private fun credits() = sheet("Créditos dos modelos") { val t = try { assets.open("modelos/creditos.txt").bufferedReader().readText() } catch (e: java.io.IOException) { "" }; addView(label(t, 14f).apply { setPadding(dp(14), 0, dp(14), dp(12)); setTextIsSelectable(true) }) }
}
