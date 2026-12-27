package app.nanquim.ui

import android.app.Activity
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.util.LruCache
import android.view.*
import android.widget.*
import app.nanquim.R
import app.nanquim.engine.*
import java.io.File
import java.util.*
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/** Sessão de poses. Sem extras: escolha da sessão. Com "sessao": galeria dos desenhos. Com "etiquetas": marcação das imagens. */
class PosesActivity : StudyPage() {
    private val prefs get() = getSharedPreferences("nq", 0); private var imgs: List<Folder.Img>? = null; private var asked: String? = null; private var tags: Tags? = null; private var want = 0; private var mark = -1; private var sel = 0; private var starting = false
    private val tagFile get() = File(root, "etiquetas.txt")
    override fun onCreate(b: Bundle?) { super.onCreate(b); want = b?.getInt("want") ?: prefs.getInt("poseWant", 0); sel = b?.getInt("sel") ?: prefs.getInt("poseSel", 0); mark = b?.getInt("mark") ?: -1 }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putInt("want", want); o.putInt("sel", sel); o.putInt("mark", mark) }
    override fun onPause() { super.onPause(); prefs.edit().putInt("poseWant", want).putInt("poseSel", sel).apply(); saveTags() }
    private fun saveTags() { val t = tags ?: return; if (intent.hasExtra("etiquetas")) try { t.save() } catch (e: java.io.IOException) { toast("Não consegui guardar as etiquetas") } }
    override fun content() { starting = false; if (tags == null || !intent.hasExtra("etiquetas")) tags = Tags(tagFile); val id = intent.getStringExtra("sessao"); if (id != null) { val s = Session.open(root, id); if (s == null) finish() else gallery(s) } else { scan(); if (intent.hasExtra("etiquetas")) label() else setup() } }

    /* ---------- pasta ---------- */
    private fun scan() { val f = prefs.getString("poseDir", null); if (f == null) { imgs = null; asked = null; return }; if (asked == f && imgs != null) return; asked = f; io.execute { val l = try { Folder.list(this, Uri.parse(f)) } catch (e: Exception) { android.util.Log.w("Modraw", "pasta de poses", e); null }; runOnUiThread { if (isDestroyed || asked != f) return@runOnUiThread; imgs = l ?: listOf(); if (l == null) toast("Não consegui abrir a pasta. Escolha de novo."); content() } } }
    private fun choose() { got = { u -> try { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (e: SecurityException) { }; prefs.edit().putString("poseDir", u.toString()).apply(); imgs = null; asked = null; content() }
        try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 1) } catch (e: Exception) { toast("O aparelho não tem um seletor de pastas") } }
    private fun chips(on: (Int) -> Boolean, f: (Int) -> Unit) = Flow(this, dp(6)).apply { for ((i, t) in Poses.TAGS.withIndex()) { val n = imgs?.count { tags!!.of(it.uri) and (1 shl i) != 0 } ?: 0; addView(btn("$t ($n)", on(i)) { f(i) }.apply { isSelected = on(i); contentDescription = t }) } }
    private fun pool() = imgs?.filter { tags!!.pass(it.uri, want) } ?: listOf()
    private fun sets() = PoseSet.decode(prefs.getString("poseSets", null))
    private fun keep(l: List<PoseSet>) = prefs.edit().putString("poseSets", PoseSet.encode(l)).apply()

    /* ---------- escolha da sessão ---------- */
    private fun setup() = page("Sessão de poses") {
        addView(cat(R.drawable.gato_preto, "Várias poses, tempo contado", "Cada pose abre uma tela nova. Os desenhos se guardam sozinhos."), lp(MP, WC)); val l = Studies.list(root)
        Session.list(root).firstOrNull { !it.over && it.idx < it.poses.size }?.let { s -> addView(row { background = rect(Th.p.raised, dp(10).toFloat(), Th.p.accent, dp(2)); setPadding(dp(14), dp(10), dp(10), dp(10)); addView(col { addView(label("Sessão interrompida: ${s.name}", 15f, bold = true)); addView(label("Pose ${s.idx + 1} de ${s.poses.size}. ${s.studies(l).count { !it.open }.let { if (it == 1) "1 desenho guardado" else "$it desenhos guardados" }}.", 13f, Th.p.muted)) }, lp(0, WC, 1f)); addView(btn("Encerrar") { io.execute { s.studies(Studies.list(root)).filter { it.open }.forEach { it.open = false; if (it.art.exists()) it.save() else it.delete() }; s.over = true; s.save(); PoseRun.clean(root, s); runOnUiThread { content() } } }, lp(WC, WC, 0f, dp(4))); addView(btn("Continuar", true) { go(s) }, lp(WC, WC, 0f, dp(4))) }, lp(MP, WC).apply { bottomMargin = dp(12) }) }
        val dir = prefs.getString("poseDir", null); val n = imgs?.size
        addView(head2("Imagens")); addView(row { addView(label(if (dir == null) "Escolha uma pasta sua com fotos ou desenhos de poses. O app só lê as imagens." else if (n == null) "Lendo a pasta…" else if (n == 0) "Nenhuma imagem nesta pasta." else "$n ${if (n == 1) "imagem" else "imagens"} na pasta", 14f), lp(0, WC, 1f)); addView(btn(if (dir == null) "Escolher pasta" else "Trocar pasta", dir == null) { choose() }, lp(WC, WC, 0f, dp(4))); if ((n ?: 0) > 0) addView(btn("Etiquetas") { startActivity(Intent(context, PosesActivity::class.java).putExtra("etiquetas", true)) }, lp(WC, WC, 0f, dp(4))) }, lp(MP, WC))
        if ((n ?: 0) > 0) { addView(label("Usar só estas etiquetas. Sem nenhuma, entram todas.", 13f, Th.p.muted).apply { setPadding(dp(4), dp(6), 0, dp(6)) }); addView(chips({ want and (1 shl it) != 0 }) { want = want xor (1 shl it); content() }, lp(MP, WC)) }
        val all = sets(); sel = sel.coerceIn(0, all.size - 1); addView(head2("Sessão")); val cw = width(260)
        addView(Flow(context, dp(12)).apply { for ((i, s) in all.withIndex()) addView(row { layoutParams = ViewGroup.LayoutParams(cw, WC); minimumHeight = dp(76); setPadding(dp(14), dp(8), dp(4), dp(8)); background = if (i == sel) rect(Th.p.raised, dp(10).toFloat(), Th.p.accent, dp(2)) else pressable(Th.p.raised, dp(10).toFloat()); isClickable = true; isFocusable = true; isSelected = i == sel; contentDescription = s.name
            own[s.name] = "Um conjunto de poses com tempos: ${s.text()}. O lápis ao lado muda os tempos."; addView(col { addView(label(s.name, 15f, bold = true)); addView(label(s.text() + ". " + Studies.dur(s.total), 13f, Th.p.muted)) }, lp(0, WC, 1f)); addView(icon("pencil", "Editar ${s.name}") { edit(all, i) }); setOnClickListener { sel = i; content() } }); addView(btn("Nova sessão") { val k = all + PoseSet("Minha sessão", intArrayOf(0, 5, 0, 0, 0)); edit(ArrayList(k), k.size - 1) }); val miss = PoseSet.starters().filter { q -> all.none { it.name == q.name } }; if (miss.isNotEmpty()) addView(btn("Trazer sessões prontas") { keep(all + miss); content() }) }, lp(MP, WC))
        addView(head2("Opções")); val p = prefs; addView(toggle("Espelhar ao acaso", p.getBoolean("poseMirror", false)) { p.edit().putBoolean("poseMirror", it).apply() }); val rests = listOf(0L, 5000L, 10_000L, 30_000L, 60_000L)
        addView(choice("Pausa entre as poses", listOf("Sem pausa", "5 s", "10 s", "30 s", "1 min"), rests.indexOf(p.getLong("poseRest", 5000)).coerceAtLeast(0)) { p.edit().putLong("poseRest", rests[it]).apply() }); addView(choice("Tela", listOf("Do tamanho do aparelho", "Quadrada", "A4 retrato"), p.getInt("poseSize", 0)) { p.edit().putInt("poseSize", it).apply() })
        addView(toggle("Som do cronômetro", p.getBoolean("studySound", true)) { p.edit().putBoolean("studySound", it).apply() })
        val s = all[sel]; val q = pool().size; if (q in 1 until s.count) addView(label("São ${s.count} poses e $q ${if (q == 1) "imagem" else "imagens"}: as imagens vão repetir.", 13f, Th.p.muted).apply { setPadding(dp(10), dp(8), dp(10), 0) })
        addView(btn("Começar: ${s.count} ${if (s.count == 1) "pose" else "poses"}, ${Studies.dur(s.total)}", true) { begin(s) }.apply { minHeight = dp(48); contentDescription = "Começar sessão" }, lp(MP, WC).apply { setMargins(dp(8), dp(16), dp(8), 0) })
        val done = Session.list(root).filter { it.over }; if (done.isNotEmpty()) { addView(head2("Sessões anteriores")); for (x in done.take(20)) addView(item(x.name, "${day.format(Date(x.at))}. ${x.studies(l).size} desenhos") { startActivity(Intent(context, PosesActivity::class.java).putExtra("sessao", x.id)) }, lp(MP, WC)) }
    }
    private fun head2(s: String) = label(s, 18f, bold = true).apply { setPadding(dp(4), dp(20), 0, dp(8)) }
    private fun edit(all: ArrayList<PoseSet>, i: Int) = sheet("Editar sessão") { d -> val s = PoseSet(all[i].name, all[i].n.clone()); val nm = edit(s.name); addView(nm, lp(MP, WC).apply { setMargins(dp(8), 0, dp(8), dp(8)) }); val sum = label("", 14f, Th.p.muted).apply { setPadding(dp(14), dp(6), dp(14), dp(6)) }; fun say() { sum.text = "${s.count} poses, ${Studies.dur(s.total)}" }
        for (k in s.n.indices) addView(Fill(context, "Poses de ${Studies.dur(PoseSet.TIMES[k])}", 0f, 30f, s.n[k].toFloat()) { s.n[k] = it.roundToInt(); say() }); addView(sum); say(); val st = PoseSet.starters().firstOrNull { it.name == all[i].name }
        addView(Flow(context, dp(6)).apply { setPadding(dp(8), 0, dp(8), 0); addView(btn("Salvar", true) { if (s.count == 0) toast("Coloque pelo menos uma pose") else { s.name = nm.text.toString().trim().take(40).ifEmpty { "Minha sessão" }; all[i] = s; keep(all); sel = i; d.dismiss(); content() } }); if (st != null) addView(btn("Voltar ao original") { all[i] = st; keep(all); d.dismiss(); content() }); if (all.size > 1) addView(btn("Excluir sessão") { all.removeAt(i); keep(all); d.dismiss(); content() }) }, lp(MP, WC)) }
    private fun begin(s: PoseSet) { if (starting) return; val l = pool(); if (l.isEmpty()) return toast(if (prefs.getString("poseDir", null) == null) "Escolha a pasta de imagens primeiro" else if (want != 0) "Nenhuma imagem com essas etiquetas" else "A pasta não tem imagens"); if (s.count == 0) return toast("Coloque pelo menos uma pose"); starting = true
        val now = System.currentTimeMillis(); val r = Session(File(root, "$now.sessao")); r.at = now; r.name = s.name; r.rest = prefs.getLong("poseRest", 5000); r.poses.addAll(Poses.plan(l.map { it.uri }, s, prefs.getBoolean("poseMirror", false), Random())); val z = canvas(prefs.getInt("poseSize", 0)); r.w = z.first; r.h = z.second; try { r.save(); go(r) } catch (e: java.io.IOException) { starting = false; toast("Não consegui criar a sessão. Confira o espaço livre no aparelho.") } }
    private fun go(s: Session) { starting = true; PoseRun.next(this, root, s) { i -> starting = false; if (isDestroyed) return@next; if (i == null) toast("Não consegui abrir as imagens desta sessão") else { if (intent.hasExtra("sessao")) finish(); startActivity(i) } } }

    /* ---------- etiquetas ---------- */
    private val thumbs = object : LruCache<String, Bitmap>(24 * 1024) { override fun sizeOf(k: String, b: Bitmap) = b.byteCount / 1024 }; private val pics = Executors.newFixedThreadPool(2)
    override fun onDestroy() { super.onDestroy(); pics.shutdownNow() }
    private fun thumb(u: String, v: ImageView) { v.tag = u; val c = thumbs.get(u); v.setImageBitmap(c); if (c != null || pics.isShutdown) return; pics.execute { if (v.tag != u) return@execute; val b = try { val o = BitmapFactory.Options(); o.inJustDecodeBounds = true; val q = Uri.parse(u); contentResolver.openInputStream(q)!!.use { BitmapFactory.decodeStream(it, null, o) }; o.inSampleSize = 1; while (maxOf(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= 260) o.inSampleSize *= 2; o.inJustDecodeBounds = false; contentResolver.openInputStream(q)!!.use { BitmapFactory.decodeStream(it, null, o) } } catch (e: Exception) { null } catch (e: OutOfMemoryError) { null }; if (b != null) runOnUiThread { thumbs.put(u, b); if (v.tag == u) v.setImageBitmap(b) } } }
    private fun label() { val l = imgs ?: listOf(); val t = tags!!; val bar = col(); lateinit var grid: GridView
        fun top() { bar.removeAllViews(); bar.addView(label(if (mark < 0) "Escolha uma etiqueta" else "Toque nas imagens de “${Poses.TAGS[mark]}”", 14f, Th.p.muted).apply { setPadding(dp(4), 0, 0, dp(8)) }); bar.addView(chips({ it == mark }) { mark = if (mark == it) -1 else it; top(); (grid.adapter as BaseAdapter).notifyDataSetChanged() }) }
        grid = GridView(this).apply { columnWidth = dp(120); numColumns = GridView.AUTO_FIT; stretchMode = GridView.STRETCH_COLUMN_WIDTH; verticalSpacing = dp(8); horizontalSpacing = dp(8); selector = android.graphics.drawable.ColorDrawable(0); setPadding(dp(16), 0, dp(16), dp(24)); clipToPadding = false
            adapter = object : BaseAdapter() { override fun getCount() = l.size; override fun getItem(i: Int) = l[i]; override fun getItemId(i: Int) = i.toLong()
                override fun getView(i: Int, old: View?, p: ViewGroup): View { val v = old as? LinearLayout ?: col { addView(ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Th.p.mat) }, lp(MP, dp(120))); addView(label("", 12f, Th.p.muted).apply { maxLines = 2; minLines = 2 }); setPadding(dp(4), dp(4), dp(4), dp(4)) }
                    val g = l[i]; val m = t.of(g.uri); thumb(g.uri, v.getChildAt(0) as ImageView); (v.getChildAt(1) as TextView).text = Poses.TAGS.filterIndexed { k, _ -> m and (1 shl k) != 0 }.joinToString(", ").ifEmpty { "Sem etiqueta" }; val on = mark >= 0 && m and (1 shl mark) != 0; v.background = rect(if (on) Th.p.raised else 0, dp(8).toFloat(), if (on) Th.p.accent else 0, dp(3)); v.contentDescription = g.name; return v } }
            setOnItemClickListener { _, _, i, _ -> if (mark < 0) toast("Escolha uma etiqueta em cima") else { t.flip(l[i].uri, mark); top(); (adapter as BaseAdapter).notifyDataSetChanged() } } }
        top(); setContentView(col { setBackgroundColor(Th.p.bg); addView(row { setPadding(dp(16), dp(12), dp(16), dp(8)); addView(icon("left", "Voltar") { finish() }); addView(label("Etiquetas", 22f, bold = true).apply { setPadding(dp(8), 0, 0, 0) }) }); addView(bar, lp(MP, WC).apply { setMargins(dp(16), 0, dp(16), dp(10)) }); addView(if (imgs == null) label("Lendo a pasta…", 14f, Th.p.muted).apply { setPadding(dp(20), dp(20), 0, 0) } else grid, lp(MP, 0, 1f)) }) }

    /* ---------- galeria da sessão ---------- */
    private fun gallery(s: Session) = page(s.name.ifBlank { "Sessão de poses" }) { val l = s.studies(Studies.list(root)).filter { it.thumb.exists() }; val ms = l.sumOf { it.ms }
        addView(cat(R.drawable.gata_tricolor, if (s.over) "Sessão guardada" else "Sessão em andamento", "${l.size} ${if (l.size == 1) "desenho" else "desenhos"} em ${Studies.dur(ms)}. À esquerda o seu, à direita a referência."), lp(MP, WC))
        if (!s.over) addView(btn("Continuar sessão", true) { go(s) }, lp(WC, WC).apply { bottomMargin = dp(12) }); val w = width(300)
        addView(Flow(context, dp(12)).apply { for (x in l) addView(col { layoutParams = ViewGroup.LayoutParams(w, WC); background = rect(Th.p.raised, dp(10).toFloat()); setPadding(dp(8), dp(8), dp(8), dp(8))
            addView(row { isClickable = true; isFocusable = true; contentDescription = "Abrir ${x.title}"; for ((k, f) in listOf(x.thumb, x.ref).withIndex()) addView(ImageView(context).apply { setBackgroundColor(Th.p.mat); show(f, w / 2) }, lp(0, MP, 1f).apply { if (k > 0) leftMargin = dp(6) }); setOnClickListener { startActivity(Intent(context, StudyActivity::class.java).putExtra("show", x.dir.name)) } }, lp(MP, (w * .56f).roundToInt()))
            addView(row { addView(label("${x.title}, ${Studies.dur(x.ms)}", 13f, Th.p.muted), lp(0, WC, 1f)); if (!x.open && x.final.exists() && x.ref.exists()) addView(btn("Comparar") { startActivity(Intent(context, CompareActivity::class.java).putExtra("study", x.dir.name)) }) }, lp(MP, WC).apply { topMargin = dp(6) }) }) }, lp(MP, WC))
        addView(btn("Excluir sessão inteira") { confirm("Excluir sessão", "Os ${l.size} desenhos desta sessão e as cópias das referências serão apagados de vez. As imagens da sua pasta continuam.", "Excluir") { var ok = true; for (x in s.studies(Studies.list(root))) if (!x.delete()) ok = false; if (ok) s.file.delete() else toast("Não consegui apagar tudo. Tente de novo."); finish() } }, lp(WC, WC).apply { topMargin = dp(20) })
    }
}
