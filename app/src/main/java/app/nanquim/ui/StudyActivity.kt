package app.nanquim.ui

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.*
import android.widget.*
import app.nanquim.R
import app.nanquim.engine.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/** Moldura comum das telas do Estudo: cabeçalho, mascote, miniaturas e escolha de imagem. */
abstract class StudyPage : Activity() {
    protected val root get() = StudyDesk.root(this); protected val io: java.util.concurrent.ExecutorService = Executors.newSingleThreadExecutor(); protected var got: ((android.net.Uri) -> Unit)? = null
    abstract fun content()
    override fun onResume() { super.onResume(); Th.load(this); window.statusBarColor = Th.p.bg; window.navigationBarColor = Th.p.bg; window.decorView.systemUiVisibility = if (Th.p.light) View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0
        old = arrayOf(Tut.extra, Tut.changed, Tut.show); Tut.reset(); Tut.ctx = "Estudo"; Tut.extra = { _, n -> own[n]?.let { Help.Tip(n, it, "Toque uma vez.") } }; Tut.changed = { tut?.let { it.background = pressable(if (Tut.on) Th.p.accent else 0, dp(6).toFloat()); it.setTextColor(if (Tut.on) Th.p.onAccent else Th.p.ink) } }
        Tut.show = { v, t, _ -> sheet(t.name, dim = false) { d -> for (s in listOf(t.what, t.how)) addView(label(s, 15f).apply { setPadding(dp(14), 0, dp(14), dp(10)) }); addView(row { gravity = Gravity.END; setPadding(dp(8), 0, dp(10), 0); addView(btn("Explicar outro") { d.dismiss(); Tut.set(true) }, lp(WC, WC, 0f, dp(4))); addView(btn("Entendi", true) { d.dismiss() }, lp(WC, WC, 0f, dp(4))) }, lp(MP, WC)) } }
        content(); Tut.changed() }
    private var old: Array<Any>? = null; protected var tut: TextView? = null; /** Nomes dados pela pessoa e o que eles são, para o Tutorial explicar. */
    protected val own = HashMap<String, String>()
    @Suppress("UNCHECKED_CAST") override fun onPause() { super.onPause(); Tut.reset(); old?.let { Tut.extra = it[0] as (View, String) -> Help.Tip?; Tut.changed = it[1] as () -> Unit; Tut.show = it[2] as (View, Help.Tip, Boolean) -> Unit }; old = null }
    override fun dispatchTouchEvent(e: MotionEvent) = Tut.touch(window.decorView, e) || super.dispatchTouchEvent(e)
    /** O mesmo botão Tutorial do editor: o próximo toque explica em vez de acionar. */
    protected fun tutorial() = label("Tutorial", 14f, Th.p.ink, true).apply { gravity = Gravity.CENTER; minHeight = dp(44); setPadding(dp(12), 0, dp(12), 0); isClickable = true; isFocusable = true; background = pressable(); setOnClickListener { Tut.set(!Tut.on); if (Tut.on) toast("Toque num botão para ver o que ele faz") }; tut = this }
    override fun onDestroy() { super.onDestroy(); io.shutdown() }
    /** Largura e altura da tela nova. */
    protected fun canvas(k: Int): Pair<Int, Int> { val m = resources.displayMetrics; return when (k) { 1 -> 2048 to 2048; 2 -> 2480 to 3508; else -> m.widthPixels to m.heightPixels } }
    override fun onActivityResult(q: Int, r: Int, i: Intent?) { super.onActivityResult(q, r, i); val f = got; got = null; val u = i?.data; if (r == RESULT_OK && u != null) f?.invoke(u) }
    protected fun page(title: String, f: LinearLayout.() -> Unit) { val y = (window.decorView.findViewWithTag<View>("rolagem"))?.scrollY ?: 0
        val sc = ScrollView(this).apply { tag = "rolagem"; setBackgroundColor(Th.p.bg); isFillViewport = true; addView(col { setPadding(dp(16), dp(12), dp(16), dp(32)); addView(row { addView(icon("left", "Voltar") { finish() }); addView(label(title, 22f, bold = true).apply { setPadding(dp(8), 0, 0, 0); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(0, WC, 1f)); addView(tutorial()) }, lp(MP, WC).apply { bottomMargin = dp(8) }); f() }) }; setContentView(sc); if (y > 0) sc.post { sc.scrollTo(0, y) } }
    protected fun cat(id: Int, big: String, small: String) = row { setPadding(dp(8), dp(4), dp(8), dp(12)); addView(ImageView(context).apply { setImageResource(id); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, lp(dp(50), dp(80)).apply { rightMargin = dp(16) }); addView(col { addView(label(big, 18f, bold = true)); addView(label(small, 14f, Th.p.muted)) }, lp(0, WC, 1f)) }
    protected fun width(min: Int): Int { val w = resources.displayMetrics.widthPixels - 2 * dp(16); val n = maxOf(1, (w + dp(12)) / (dp(min) + dp(12))); return (w - dp(12) * (n - 1)) / n }
    /** Miniatura carregada fora da tela principal, no tamanho em que vai aparecer. */
    protected fun ImageView.show(f: File, px: Int) { scaleType = ImageView.ScaleType.FIT_CENTER; if (!io.isShutdown) io.execute { val o = BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeFile(f.path, o); o.inSampleSize = 1; while (maxOf(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= px) o.inSampleSize *= 2; o.inJustDecodeBounds = false; val m = BitmapFactory.decodeFile(f.path, o); post { setImageBitmap(m) } } }
    protected val day = SimpleDateFormat("d 'de' MMMM, HH:mm", Locale("pt", "BR"))
}

/** Tela Estudo: exercícios e histórico. Com o extra "show", mostra o resultado de um estudo. */
class StudyActivity : StudyPage() {
    private var many = 24
    private class Card(val ex: Ex, val icon: String, val text: String, val ready: Boolean)
    private val cards = listOf(
        Card(Ex.LIVRE, "pencil", "Referência ao lado, cronômetro e registro.", true), Card(Ex.COMPARAR, "onion", "Mede proporção e ângulo depois que você termina.", true), Card(Ex.VALORES, "tone", "Luz e sombra em cinza, sem a cor.", true),
        Card(Ex.POSES, "clock", "Várias poses com tempo contado.", true), Card(Ex.MEMORIA, "eyeoff", "Observe, esconda a imagem e desenhe.", true), Card(Ex.MODELO, "cube", "Cabeça, mão e corpo com luz ajustável.", true),
        Card(Ex.PERSPECTIVA, "persp", "Lições, figuras que se mexem e exercícios.", true))

    override fun onCreate(b: Bundle?) { super.onCreate(b); val id = intent.getStringExtra("show"); if (b == null && id != null && intent.getBooleanExtra("compare", false)) compare(id) }
    private fun compare(id: String) = startActivity(Intent(this, CompareActivity::class.java).putExtra("study", id))
    override fun content() {
        val id = intent.getStringExtra("show"); if (id == null) hub() else { val s = Studies.open(root, id); if (s == null) finish() else result(s) } }
    /* ---------- exercícios e histórico ---------- */
    private fun hub() = page("Estudo") {
        addView(cat(R.drawable.gato_preto, "O que vamos treinar?", "Os estudos ficam guardados aqui, separados da galeria."), lp(MP, WC))
        val cw = width(300); addView(Flow(context, dp(12)).apply { for (c in cards) addView(row { layoutParams = ViewGroup.LayoutParams(cw, WC); minimumHeight = dp(96); setPadding(dp(14), dp(10), dp(12), dp(10)); background = if (c.ready) pressable(Th.p.raised, dp(10).toFloat()) else rect(0, dp(10).toFloat(), Th.p.line); contentDescription = c.ex.label + if (c.ready) "" else ", em breve"
            addView(ImageView(context).apply { setImageDrawable(Icon(c.icon, if (c.ready) Th.p.onAccent else Th.p.muted)); background = rect(if (c.ready) Th.p.accent else 0, dp(8).toFloat(), if (c.ready) 0 else Th.p.line); setPadding(dp(9), dp(9), dp(9), dp(9)) }, lp(dp(44), dp(44)).apply { rightMargin = dp(12) })
            addView(col { addView(label(c.ex.label, 15f, bold = true)); addView(label(if (c.ready) c.text else "Em breve. " + c.text, 13f, Th.p.muted)) }, lp(0, WC, 1f))
            if (c.ready) { isClickable = true; isFocusable = true; setOnClickListener { start(c.ex) } } }) }, lp(MP, WC))
        addView(label("Histórico", 18f, bold = true).apply { setPadding(dp(4), dp(24), 0, dp(10)) }); val every = Studies.list(root); val hide = Studies.hidden(every); val ss = Session.list(root).associateBy { it.id }; val seen = HashSet<String>(); val l = every.filter { s -> val k = s.more["sessao"]; k == null || ss[k] == null || seen.add(k) }
        if (l.isEmpty()) addView(label("Quando você terminar um estudo, ele aparece aqui com o tempo e a referência usada.", 14f, Th.p.muted).apply { setPadding(dp(4), 0, 0, 0) })
        val hw = width(210); addView(Flow(context, dp(12)).apply { for (s in l.take(many)) { val run = ss[s.more["sessao"]]; val name = run?.name ?: s.title; own[name] = "Um estudo guardado. Abre o resultado, para continuar ou comparar."; addView(col { layoutParams = ViewGroup.LayoutParams(hw, WC); isClickable = true; isFocusable = true; background = pressable(); contentDescription = name
            addView(row { setBackgroundColor(Th.p.raised); setPadding(dp(6), dp(6), dp(6), dp(6)); addView(ImageView(context).apply { show(s.thumb, hw / 2) }, lp(0, MP, 1f)); if (s.ref.exists() && s.group !in hide) addView(ImageView(context).apply { show(s.ref, hw / 2) }, lp(0, MP, 1f).apply { leftMargin = dp(6) }) }, lp(MP, (hw * .62f).roundToInt()))
            addView(label(name, 14f, bold = true).apply { setPadding(dp(4), dp(6), dp(4), 0); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }); addView(label(if (run != null) { val k = run.studies(every); "Sessão de ${k.size} ${if (k.size == 1) "pose" else "poses"} · " + Studies.dur(k.sumOf { it.ms }) } else (if (s.open) "Em andamento" else s.kind.label) + " · " + Studies.dur(s.ms), 12f, if (s.open) Th.p.ink else Th.p.muted).apply { setPadding(dp(4), 0, dp(4), 0) }); addView(label(day.format(Date(s.at)), 12f, Th.p.muted).apply { setPadding(dp(4), 0, dp(4), dp(6)) })
            setOnClickListener { if (run != null) startActivity(Intent(context, PosesActivity::class.java).putExtra("sessao", run.id)) else startActivity(Intent(context, StudyActivity::class.java).putExtra("show", s.dir.name)) } }) } }, lp(MP, WC))
        if (l.size > many) addView(btn("Mostrar mais") { many += 24; content() }, lp(WC, WC).apply { topMargin = dp(12) })
    }

    /* ---------- estudo livre ---------- */
    private fun start(k: Ex) { when (k) { Ex.POSES -> startActivity(Intent(this, PosesActivity::class.java)); Ex.MODELO -> startActivityForResult(Intent(this, ModelActivity::class.java), ModelActivity.ASK); Ex.PERSPECTIVA -> startActivity(Intent(this, PerspectiveActivity::class.java)); else -> form(k) } }
    /** O modelo 3D devolveu uma imagem: ela já entra como referência do estudo novo. */
    override fun onActivityResult(q: Int, r: Int, i: Intent?) { if (q != ModelActivity.ASK) return super.onActivityResult(q, r, i); val f = i?.getStringExtra(ModelActivity.FILE); if (r == RESULT_OK && f != null) form(Ex.MODELO, File(f), i.getStringExtra(ModelActivity.NAME) ?: "Modelo 3D") }
    private fun form(kind: Ex, pre: File? = null, preName: String = "") = sheet(kind.label) { d -> val tmp = File(cacheDir, "referencia.jpg").also { it.delete() }; var name = ""; val p = Plan(); var size = 0; val m = resources.displayMetrics; val big = maxOf(m.widthPixels, m.heightPixels); val small = minOf(m.widthPixels, m.heightPixels)
        val pic = ImageView(context).apply { visibility = View.GONE; adjustViewBounds = true; maxHeight = dp(150) }; val nm = label("Referência: nenhuma", 14f).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.MIDDLE }
        addView(row { setPadding(dp(14), 0, dp(10), dp(4)); addView(nm, lp(0, WC, 1f)); addView(btn("Escolher imagem") { got = { u -> val n = Import.name(context, u)?.substringBeforeLast('.') ?: "Imagem"; io.execute { val b = try { Refs.take(context, u, tmp); Refs.load(tmp) } catch (e: Exception) { null } catch (e: OutOfMemoryError) { null }; runOnUiThread { if (b == null) toast("Não consegui abrir essa imagem") else { name = n; nm.text = "Referência: $n"; pic.setImageBitmap(b); pic.visibility = View.VISIBLE } } } }
            try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 1) } catch (e: Exception) { toast("O aparelho não tem um seletor de arquivos") } }) }, lp(MP, WC)); addView(pic, lp(MP, WC).apply { setMargins(dp(14), 0, dp(14), dp(8)) })
        if (pre != null) try { pre.copyTo(tmp, true); Refs.load(tmp)?.let { name = preName; nm.text = "Referência: $name"; pic.setImageBitmap(it); pic.visibility = View.VISIBLE } } catch (e: java.io.IOException) { toast("Não consegui abrir essa imagem") }
        var see = 30_000L; var tips = true; val looks = listOf(15_000L, 30_000L, 60_000L, 120_000L)
        if (kind == Ex.MEMORIA) { addView(choice("Tempo para observar", looks.map { Studies.dur(it) } + "Personalizado…", 1) { i -> if (i < looks.size) see = looks[i] else askText("Segundos para observar", "45", true) { t -> val v = t.replace(',', '.').toFloatOrNull(); if (v == null || v < 3 || v > 3600) toast("Use de 3 a 3600 segundos") else { see = (v * 1000).toLong(); toast("Observar por ${Studies.dur(see)}") } } })
            addView(toggle("Permitir dicas de 5 s, até 3", true) { tips = it }); addView(label("Durante a observação o desenho fica travado. Depois a imagem some até você terminar.", 13f, Th.p.muted).apply { setPadding(dp(12), dp(4), dp(12), dp(6)) }) } else planForm(p)
        addView(choice("Tela", listOf("Do tamanho do aparelho", "Quadrada", "A4 retrato", "Formato da referência"), 0) { size = it })
        addView(row { gravity = Gravity.END; setPadding(0, dp(8), dp(8), 0); addView(btn("Cancelar") { d.dismiss() }, lp(WC, WC, 0f, dp(4))); addView(btn("Começar", true) { val now = System.currentTimeMillis(); val o = BitmapFactory.Options(); o.inJustDecodeBounds = true; if (name.isNotEmpty()) BitmapFactory.decodeFile(tmp.path, o)
            val (w, h) = when { size == 1 -> 2048 to 2048; size == 2 -> 2480 to 3508; size == 3 && o.outWidth > 0 -> { val k = 2048f / maxOf(o.outWidth, o.outHeight); maxOf(1, (o.outWidth * k).roundToInt()) to maxOf(1, (o.outHeight * k).roundToInt()) }; m.widthPixels >= m.heightPixels -> big to small; else -> small to big }
            if ((kind == Ex.COMPARAR || kind == Ex.MEMORIA) && name.isEmpty()) { toast("Escolha a imagem de referência primeiro"); return@btn }
            try { val s = Studies.create(root, kind, now); if (name.isNotEmpty()) tmp.copyTo(s.ref, true); s.refName = name; s.title = "Estudo de " + SimpleDateFormat("d/MM", Locale("pt", "BR")).format(Date(now)); s.more["w"] = "$w"; s.more["h"] = "$h"; s.seal(); if (kind == Ex.MEMORIA) { s.more["ver"] = "$see"; s.more["falta"] = "$see"; s.more["dica"] = if (tips) "sim" else "nao"; pic.setImageDrawable(null); tmp.delete() }; s.save(); d.dismiss(); draw(s, p.blocks()) } catch (e: java.io.IOException) { toast("Não consegui criar o estudo. Confira o espaço livre no aparelho.") } }, lp(WC, WC, 0f, dp(4))) }, lp(MP, WC)) }
    private fun draw(s: Study, plan: LongArray?) = startActivity(PoseRun.edit(this, s, plan))

    /** Outra tentativa com a mesma imagem e o mesmo tempo de observação. */
    private fun again(o: Study) { val now = System.currentTimeMillis(); try { val s = Studies.create(root, Ex.MEMORIA, now); o.ref.copyTo(s.ref, true); s.refName = o.refName; s.title = o.title; for (k in listOf("w", "h", "ver", "dica")) o.more[k]?.let { s.more[k] = it }; s.more["falta"] = s.more["ver"] ?: "30000"; s.seal(); s.save(); draw(s, null); finish() } catch (e: java.io.IOException) { toast("Não consegui criar o estudo. Confira o espaço livre no aparelho.") } }

    /* ---------- resultado ---------- */
    private fun result(s: Study) = page(s.title.ifBlank { "Estudo" }) { val every = Studies.list(root); val hidden = s.group in Studies.hidden(every)
        if (hidden) addView(label(if (s.open) "A referência fica escondida até você terminar este desenho." else "A referência está escondida: há um desenho de memória em andamento com a mesma imagem.", 15f).apply { setPadding(dp(4), 0, dp(4), dp(8)) })
        if (!s.open) addView(cat(R.drawable.gata_tricolor, "Estudo guardado", if (s.ref.exists() && !hidden) "Compare o seu desenho com a referência." else "Tempo de estudo: ${Studies.dur(s.ms)}."), lp(MP, WC))
        val m = resources.displayMetrics; val land = m.widthPixels > m.heightPixels; val two = s.ref.exists() && !hidden; val ih = if (land || !two) (m.heightPixels * .55f).roundToInt() else (m.heightPixels * .32f).roundToInt()
        fun pic(n: String, f: File) = col { addView(label(n, 13f, Th.p.muted, true).apply { setPadding(dp(2), dp(4), 0, dp(4)) }); addView(ImageView(context).apply { setBackgroundColor(Th.p.mat); contentDescription = n; show(f, maxOf(ih, m.widthPixels / 2)) }, lp(MP, ih)) }
        val box = if (land) row() else col(); fun add(v: View, first: Boolean) = box.addView(v, if (land) lp(0, WC, 1f).apply { if (!first) leftMargin = dp(12) } else lp(MP, WC))
        add(pic("Desenho", if (s.final.exists() && !s.open) s.final else s.thumb), true); if (two) add(pic("Referência", s.ref), false); addView(box, lp(MP, WC))
        addView(Flow(context, dp(8)).apply {
            if (s.open) addView(btn("Continuar desenho", true) { draw(s, null); finish() })
            if (!s.open && two && s.final.exists()) addView(btn("Comparar com a referência", true) { compare(s.dir.name) })
            if (s.kind == Ex.MEMORIA && !s.open && !hidden && s.ref.exists()) addView(btn("Tentar de novo") { again(s) })
            if (s.art.exists()) addView(btn("Copiar para a galeria") { try { val n = File(File(filesDir, "projetos").apply { mkdirs() }, "${System.currentTimeMillis()}").path; s.art.copyTo(File("$n.nqm")); if (s.thumb.exists()) s.thumb.copyTo(File("$n.png")); File(s.dir, "desenho.luz").let { if (it.exists()) it.copyTo(File("$n.luz")) }; File("$n.txt").writeText(s.title); toast("Copiado para a galeria") } catch (e: java.io.IOException) { toast("Não consegui copiar. Confira o espaço livre no aparelho.") } })
            addView(btn("Excluir") { confirm("Excluir estudo", "“${s.title}”, com o desenho e a cópia da referência, será apagado de vez. A imagem original no aparelho continua.", "Excluir") { if (!s.delete()) toast("Não consegui apagar tudo. Tente de novo."); finish() } }) }, lp(MP, WC))
        addView(col { setPadding(dp(2), dp(14), 0, dp(10)); fun f(k: String, v: String) = addView(row { setPadding(0, dp(3), 0, dp(3)); addView(label(k, 14f, Th.p.muted), lp(dp(110), WC)); addView(label(v, 14f), lp(0, WC, 1f)) })
            f("Exercício", s.kind.label + if (s.open) " (em andamento)" else ""); f("Duração", Studies.dur(s.ms)); f("Data", day.format(Date(s.at))); f("Referência", if (two) s.refName.ifBlank { "Imagem sem nome" } else if (hidden) "Escondida" else "Nenhuma"); if (s.kind == Ex.MEMORIA) { f("Observação", Studies.dur(s.more["ver"]?.toLongOrNull() ?: 0)); f("Dicas usadas", "${s.more["dicas"] ?: 0} de ${StudyDesk.HINTS}") } })
        if (s.kind == Ex.MEMORIA && s.group != null) { val t = every.filter { it.kind == Ex.MEMORIA && !it.open && it.group == s.group && it.thumb.exists() }.sortedBy { it.at }
            if (t.size > 1) { addView(label("Tentativas com esta imagem", 18f, bold = true).apply { setPadding(dp(4), dp(18), 0, dp(8)) }); val w = width(210); addView(Flow(context, dp(12)).apply { for ((n, x) in t.withIndex()) addView(col { layoutParams = ViewGroup.LayoutParams(w, WC); setPadding(dp(6), dp(6), dp(6), dp(6)); background = if (x.dir == s.dir) rect(Th.p.raised, dp(8).toFloat(), Th.p.accent, dp(2)) else pressable(Th.p.raised, dp(8).toFloat()); isClickable = true; isFocusable = true; contentDescription = "Tentativa ${n + 1}"
                addView(ImageView(context).apply { setBackgroundColor(Th.p.mat); show(x.thumb, w) }, lp(MP, (w * .7f).roundToInt())); addView(label("Tentativa ${n + 1}", 14f, bold = true).apply { setPadding(0, dp(6), 0, 0) }); addView(label("Observou ${Studies.dur(x.more["ver"]?.toLongOrNull() ?: 0)}, ${x.more["dicas"] ?: 0} dicas", 12f, Th.p.muted)); addView(label(day.format(Date(x.at)), 12f, Th.p.muted)); setOnClickListener { if (x.dir != s.dir) startActivity(Intent(context, StudyActivity::class.java).putExtra("show", x.dir.name)) } }) }, lp(MP, WC)) } }
    }
}
