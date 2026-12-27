package app.nanquim.ui

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.*
import android.os.Bundle
import android.view.*
import android.widget.*
import app.nanquim.engine.*
import java.io.File
import java.io.IOException
import kotlin.math.*

/** Virar desenho: a vista do modelo 3D vira linhas, sombras, profundidade e perspectiva, cada uma numa camada. */
class ArtActivity : StudyPage() {
    companion object { const val ASK = 8; private const val VIEW = "vista"; private const val NAME = "nome"
        /** Tira a vista que está na tela e abre esta página. A resposta chega em onActivityResult(ASK), igual à do ModelActivity: FILE e NAME quando a pessoa quis só a imagem de referência. done(false): não deu certo. */
        fun open(a: Activity, v: View3, s: Scene3, name: String = s.name, meshes: List<Mesh3>? = null, cuts: List<Cut> = emptyList(), done: (Boolean) -> Unit = {}) = Art3.take(v, s, 1600, meshes, cuts) { q -> if (q == null) return@take done(false)
            Thread { val f = File(a.cacheDir, "vista.v3"); val ok = try { q.write(f); true } catch (e: IOException) { false }; a.runOnUiThread { if (ok && !a.isFinishing && !a.isDestroyed) a.startActivityForResult(intent(a, f, name), ASK); done(ok) } }.start() }
        fun intent(a: android.content.Context, f: File, name: String) = Intent(a, ArtActivity::class.java).putExtra(VIEW, f.path).putExtra(NAME, name) }

    private var look = Look.Ready.ANIME.look(); private var ready = Look.Ready.ANIME; private var art: ArtDoc? = null; private val hidden = HashSet<Art2D.Part>(); private val pic = RefState(); private var view: RefView? = null; private var wait: TextView? = null; private var box: LinearLayout? = null
    @Volatile private var seq = 0; private var busy = false; private var built = false; private val prefs get() = getSharedPreferences("nq", 0); private val called get() = intent.getStringExtra(NAME) ?: "Modelo 3D"
    override fun onCreate(b: Bundle?) { super.onCreate(b); val t = prefs.getString("arte", null)?.split(' '); try { if (t != null && t.size == 10) { ready = Look.Ready.valueOf(t[0]); val f = t.drop(1).map { it.toFloat() }; if (f.all { it.isFinite() }) look = ready.look().also { it.detail = f[0].coerceIn(0f, 100f); it.width = f[1].coerceIn(40f, 250f); it.tones = f[2].toInt().coerceIn(1, 4); it.shade = f[3].coerceIn(0f, 100f); it.depth = f[4].coerceIn(0f, 100f); it.horizon = f[5] > 0; it.grid = f[6] > 0; it.box = f[7] > 0; it.rings = f[8] > 0 } } } catch (e: IllegalArgumentException) { }
        load() }
    override fun onPause() { super.onPause(); val l = look; fun n(b: Boolean) = if (b) 1 else 0
        prefs.edit().putString("arte", "${ready.name} ${l.detail} ${l.width} ${l.tones} ${l.shade} ${l.depth} ${n(l.horizon)} ${n(l.grid)} ${n(l.box)} ${n(l.rings)}").apply() }
    override fun content() { if (!built) build() }
    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); build() }

    private fun build() { built = true; val m = resources.displayMetrics; val land = m.widthPixels > m.heightPixels
        val v = RefView(this, pic, { false }) { }.apply { contentDescription = "Prévia do desenho" }; view = v
        val area = FrameLayout(this).apply { setBackgroundColor(Th.p.mat); addView(v, FrameLayout.LayoutParams(MP, MP)); addView(label("", 15f).apply { gravity = Gravity.CENTER; background = rect(Th.p.panel, dp(8).toFloat()); setPadding(dp(16), dp(10), dp(16), dp(10)); visibility = View.GONE }.also { wait = it }, FrameLayout.LayoutParams(WC, WC, Gravity.CENTER))
            addView(row { background = rect(Th.p.panel, dp(24).toFloat(), Th.p.line); setPadding(dp(6), 0, dp(6), 0); addView(icon("minus", "Afastar a prévia") { v.zoom(1 / 1.25f) }); addView(icon("plus", "Aproximar a prévia") { v.zoom(1.25f) }); addView(icon("fit", "Enquadrar a prévia") { v.fit() }) }, FrameLayout.LayoutParams(WC, dp(48), Gravity.BOTTOM or Gravity.START).apply { setMargins(dp(12), 0, 0, dp(12)) }) }
        val panel = ScrollView(this).apply { addView(col { setPadding(dp(8), dp(4), dp(8), dp(16)); box = this; controls() }) }
        val foot = col { setPadding(dp(16), dp(8), dp(16), dp(12)); addView(btn("Criar desenho novo com estas camadas", true) { create() }, lp(MP, WC)); addView(btn("Só copiar como imagem de referência") { copy() }, lp(MP, WC).apply { topMargin = dp(6) }) }
        val side = col { setBackgroundColor(Th.p.panel); addView(panel, lp(MP, 0, 1f)); addView(View(context).apply { setBackgroundColor(Th.p.line) }, lp(MP, 1)); addView(foot, lp(MP, WC)) }
        setContentView(col { setBackgroundColor(Th.p.bg); addView(row { setPadding(dp(8), dp(4), dp(12), dp(4)); addView(icon("left", "Voltar") { finish() }); addView(label("Virar desenho", 20f, bold = true).apply { setPadding(dp(8), 0, 0, 0); maxLines = 1 }, lp(0, WC, 1f)); addView(tutorial()) }, lp(MP, WC))
            addView(if (land) row { gravity = Gravity.FILL; addView(area, lp(0, MP, 1f)); addView(side, lp(dp(330), MP)) } else col { addView(area, lp(MP, 0, 1f)); addView(side, lp(MP, (m.heightPixels * .47f).roundToInt())) }, lp(MP, 0, 1f)) })
        if (pic.bmp == null && art == null) say("Desenhando…") }
    private fun say(t: String) { wait?.let { it.text = t; it.visibility = if (t.isEmpty()) View.GONE else View.VISIBLE } }

    /* ---------- ajustes ---------- */
    /** Uma opção de um grupo: a escolhida fica com a cor do botão principal. */
    private fun chip(n: String, tip: String, on: Boolean, f: () -> Unit) = label(n, 14f, if (on) Th.p.onAccent else Th.p.text, true).apply { gravity = Gravity.CENTER; minHeight = dp(44); setPadding(dp(12), dp(6), dp(12), dp(6)); isClickable = true; isFocusable = true; contentDescription = tip; isSelected = on; background = if (on) rect(Th.p.accent, dp(6).toFloat()) else pressable(Th.p.raised, dp(6).toFloat()); setOnClickListener { f() } }
    private fun again() { box?.let { it.removeAllViews(); it.controls() }; redo() }
    private fun LinearLayout.controls() { val l = look
        addView(head("Estilo")); addView(Flow(context, dp(6)).apply { setPadding(dp(8), 0, dp(8), 0); for (r in Look.Ready.values()) addView(chip(r.label, r.label, r == ready) { ready = r; val was = look; look = r.look().also { it.horizon = was.horizon; it.grid = was.grid; it.box = was.box; it.rings = was.rings }; again() }) }, lp(MP, WC))
        fun bar(n: String, a: Float, b: Float, u: String, v: Float, set: (Float) -> Unit) = addView(Fill(context, n, a, b, v, u) { set(it); redo() }.apply { minimumHeight = dp(44) }, lp(MP, dp(44)).apply { setMargins(dp(8), dp(3), dp(8), dp(3)) })
        addView(head("Linhas")); bar("Detalhe das linhas", 0f, 100f, "", l.detail) { l.detail = it }; bar("Espessura", 40f, 250f, "%", l.width) { l.width = it }
        addView(head("Sombras")); addView(row { setPadding(dp(8), 0, dp(8), dp(3)); for ((i, n) in listOf("Suave", "2 tons", "3 tons", "4 tons").withIndex()) addView(chip(n, "Sombra: ${n.lowercase()}", l.tones == i + 1) { l.tones = i + 1; if (l.shade == 0f) l.shade = 70f; again() }.apply { setPadding(0, 0, 0, 0) }, lp(0, dp(44), 1f).apply { if (i > 0) leftMargin = dp(4) }) }, lp(MP, WC)); bar("Força da sombra", 0f, 100f, "%", l.shade) { l.shade = it }
        addView(head("Profundidade")); bar("Clarear o que está longe", 0f, 100f, "%", l.depth) { l.depth = it }
        addView(head("Perspectiva")); addView(toggle("Horizonte e pontos de fuga", l.horizon) { l.horizon = it; redo() }); addView(toggle("Grade do chão", l.grid) { l.grid = it; redo() }); addView(toggle("Caixa em volta", l.box) { l.box = it; redo() }); addView(toggle("Seções do corpo", l.rings) { l.rings = it; redo() })
        addView(head("Camadas")); for (p in Art2D.Part.values().reversed()) addView(row { minimumHeight = dp(44); val t = label(p.label, 14f); fun look() { t.alpha = if (p in hidden) .5f else 1f }; look()
            fun eye() = icon(if (p in hidden) "eyeoff" else "eye", (if (p in hidden) "Mostrar " else "Ocultar ") + p.label) { }.apply { setOnClickListener { if (!hidden.remove(p)) hidden.add(p); again() } }
            addView(eye()); addView(t.apply { setPadding(dp(6), 0, 0, 0) }, lp(0, WC, 1f)) }, lp(MP, WC)) }

    /* ---------- desenho ---------- */
    private fun load() { val f = File(intent.getStringExtra(VIEW) ?: ""); io.execute { val a = try { ArtDoc(Art2D(Shot2.read(f))) } catch (e: IOException) { null } catch (e: OutOfMemoryError) { null } catch (e: RuntimeException) { null }; runOnUiThread { if (isDestroyed) return@runOnUiThread; if (a == null) say("Não consegui ler a vista. Volte e tente de novo.") else { art = a; redo() } } } }
    /** Refaz só o que mudou. Enquanto a pessoa arrasta, vale o pedido mais novo. */
    private fun redo() { val a = art ?: return; val k = ++seq; val l = look.copy(); val off = hidden.toSet(); if (io.isShutdown) return; val late = Runnable { if (k == seq) say("Desenhando…") }; view?.postDelayed(late, 400)
        io.execute { if (k != seq) return@execute; val b = try { a.set(l); a.hidden.clear(); a.hidden.addAll(off); image(a) } catch (e: OutOfMemoryError) { null }; runOnUiThread { view?.removeCallbacks(late); if (k != seq || isDestroyed) return@runOnUiThread; if (b == null) say("Faltou memória para desenhar esta vista.") else { say(""); pic.bmp = b; view?.upd() } } } }
    private fun image(a: ArtDoc): Bitmap { val d = a.doc(false); return Bitmap.createBitmap(d.flatten(), d.w, d.h, Bitmap.Config.ARGB_8888) }

    /* ---------- saídas ---------- */
    private fun out(f: (ArtDoc) -> (() -> Unit)) { val a = art ?: return; if (busy) return; busy = true; seq++; val l = look.copy(); val off = hidden.toSet(); say("Guardando…"); io.execute { val then = try { a.set(l); a.hidden.clear(); a.hidden.addAll(off); f(a) } catch (e: IOException) { null } catch (e: OutOfMemoryError) { null }; runOnUiThread { busy = false; if (isDestroyed) return@runOnUiThread; say(""); if (then == null) { toast("Não consegui guardar. Confira o espaço livre no aparelho."); redo() } else then() } } }
    /** Documento comum na galeria, com os mesmos três arquivos que o editor grava: projeto, miniatura e nome. */
    private fun create() = out { a -> val d = a.doc(true); val dir = File(filesDir, "projetos").apply { mkdirs() }; val base = File(dir, "${System.currentTimeMillis()}").path; val f = File("$base.nqm"); val t = File("$base.nqm.tmp"); try { t.outputStream().use { Files.save(d, it) }; if (!t.renameTo(f)) throw IOException("não gravou") } finally { t.delete() }
        val k = min(1f, 480f / max(d.w, d.h)); val w = max(1, (d.w * k).toInt()); val h = max(1, (d.h * k).toInt()); File("$base.png").outputStream().buffered().use { Files.png(Raster.resize(d.flatten(), d.w, d.h, w, h), w, h, it) }; val name = "Desenho de $called"; File("$base.txt").writeText(name); val g = guide(a, d.w, d.h); if (g != null) GuideDesk.write(GuideDesk.file(f), g); { if (g != null) toast("A guia de perspectiva desta vista está no menu Estudo"); startActivity(Intent(this, EditorActivity::class.java).putExtra("file", f.path).putExtra("title", name)); finish() } }
    /** Os pontos de fuga da câmera do modelo viram a guia do desenho novo. Começa desligada, porque as linhas já vão numa camada. */
    private fun guide(a: ArtDoc, w: Int, h: Int) = a.art.s.view.let { v -> Guide.fromMatrix(w, h, M4.mul(v.p, v.v)) }.also { it.on = false }.takeIf { g -> g.encode().let { t -> "NaN" !in t && "Infinity" !in t } }
    private fun copy() = out { a -> val f = File(cacheDir, "modelo.jpg"); Refs.write(image(a), f); { setResult(RESULT_OK, Intent().putExtra(ModelActivity.FILE, f.path).putExtra(ModelActivity.NAME, called)); finish() } }
}
