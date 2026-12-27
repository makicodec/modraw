package app.nanquim.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.widget.*
import app.nanquim.engine.*
import java.io.File

object Fonts {
    fun list(x: Context): List<Pair<String, Typeface>> = listOf("Sem serifa" to Typeface.SANS_SERIF, "Serifada" to Typeface.SERIF, "Condensada" to Typeface.create("sans-serif-condensed", 0), "Pesada" to Typeface.create("sans-serif-black", 0), "Manuscrita" to Typeface.create("casual", 0), "Cursiva" to Typeface.create("cursive", 0), "Monoespaçada" to Typeface.MONOSPACE) + (File(x.filesDir, "fonts").listFiles()?.mapNotNull { f -> try { f.nameWithoutExtension to Typeface.createFromFile(f) } catch (e: Exception) { null } } ?: listOf())
    fun add(x: Context, u: Uri): Boolean = try { val d = File(x.filesDir, "fonts"); d.mkdirs(); val n = Import.name(x, u) ?: "fonte.ttf"; val f = File(d, n.replace('/', '_')); x.contentResolver.openInputStream(u)!!.use { i -> f.outputStream().use { i.copyTo(it) } }; if (Typeface.Builder(f).build() == null) { f.delete(); false } else true } catch (e: Exception) { false }
}

object Import {
    fun name(x: Context, u: Uri): String? = try { x.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } } catch (e: Exception) { null }
    private fun dec(b: ByteArray): Triple<IntArray, Int, Int>? {
        val o = BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(b, 0, b.size, o); if (o.outWidth <= 0) return null; var s = 1; while (o.outWidth.toLong() / s * (o.outHeight / s) > 36_000_000) s *= 2
        val q = BitmapFactory.Options(); q.inSampleSize = s; q.inPreferredConfig = Bitmap.Config.ARGB_8888; var m = BitmapFactory.decodeByteArray(b, 0, b.size, q) ?: return null
        val r = try { when (android.media.ExifInterface(b.inputStream()).getAttributeInt("Orientation", 1)) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f } } catch (e: Exception) { 0f }; if (r != 0f) m = Bitmap.createBitmap(m, 0, 0, m.width, m.height, Matrix().apply { postRotate(r) }, true)
        val p = IntArray(m.width * m.height); m.getPixels(p, 0, m.width, 0, 0, m.width, m.height); for (i in p.indices) p[i] = premul(p[i]); return Triple(p, m.width, m.height)
    }
    fun pixels(x: Context, u: Uri): Triple<IntArray, Int, Int>? = try { x.contentResolver.openInputStream(u)!!.use { dec(it.readBytes()) } } catch (e: Exception) { null }
    /** Abre .nqm, .psd, .ora/.kra (imagem composta) ou imagem comum. */
    fun doc(x: Context, u: Uri, ed: Ed): Doc {
        var b = x.contentResolver.openInputStream(u)!!.use { it.readBytes() }; name(x, u)?.let { ed.title = it.substringBeforeLast('.') }
        if (b.size > 4 && b[0] == 0x1f.toByte() && b[1] == 0x8b.toByte()) return Files.load(b.inputStream())
        if (b.size > 4 && String(b, 0, 4, Charsets.ISO_8859_1) == "8BPS") return Files.readPsd(b.inputStream()).also { it.paper = -1 }
        if (b.size > 4 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte()) { val z = java.util.zip.ZipInputStream(b.inputStream()); var f: ByteArray? = null; while (true) { val e = z.nextEntry ?: break; if (e.name == "mergedimage.png") { f = z.readBytes(); break } }; b = f ?: throw IllegalStateException("arquivo sem imagem composta") }
        val (p, w, h) = dec(b) ?: throw IllegalStateException("formato de imagem não reconhecido"); val d = Doc(w, h); d.paper = -1; val l = d.newLayer(Kind.PAINT, "Imagem"); l.px.setFlat(p); d.root.add(l); val n = d.newLayer(Kind.PAINT, "Camada 1"); d.root.add(n); d.active = n.id; return d
    }
}

class GalleryActivity : Activity() {
    private lateinit var grid: Flow; private val dir get() = File(filesDir, "projetos").apply { mkdirs() }
    override fun onCreate(b: Bundle?) { super.onCreate(b); build() }
    override fun onResume() { super.onResume(); build() }
    private fun build() {
        Th.load(this); window.statusBarColor = Th.p.bg; window.navigationBarColor = Th.p.bg; window.decorView.systemUiVisibility = if (Th.p.light) View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0
        val g = dp(16); val fs = dir.listFiles { f -> f.name.endsWith(".nqm") }?.sortedByDescending { it.lastModified() } ?: listOf(); grid = Flow(this, dp(14))
        val sw = resources.displayMetrics.widthPixels - 2 * g; val n = maxOf(2, sw / dp(220)); val cw = (sw - dp(14) * (n - 1)) / n
        for (f in fs) { val base = f.path.removeSuffix(".nqm"); val nm = File("$base.txt").let { if (it.exists()) it.readText() else "Sem título" }
            grid.addView(col { layoutParams = ViewGroup.LayoutParams(cw, WC); isClickable = true; isFocusable = true; contentDescription = nm; background = pressable(); springy(.96f); addView(ImageView(context).apply { setBackgroundColor(Th.p.raised); scaleType = ImageView.ScaleType.CENTER_INSIDE; setPadding(dp(8), dp(8), dp(8), dp(8)); BitmapFactory.decodeFile("$base.png")?.let { setImageBitmap(it) } }, lp(cw, cw)); addView(row { addView(col { addView(label(nm, 14f, bold = true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }); addView(label(android.text.format.DateUtils.getRelativeTimeSpanString(f.lastModified()).toString(), 12f, Th.p.muted)) }, lp(0, WC, 1f)); addView(icon("more", "Opções de $nm") { opts(f, nm) }) }, lp(cw, WC)); setOnClickListener { open(f, nm) { } }; setOnLongClickListener { opts(f, nm); true } }) }
        setContentView(ScrollView(this).apply { setBackgroundColor(Th.p.bg); isFillViewport = true; addView(col { setPadding(g, dp(20), g, dp(32)); addView(row { gravity = Gravity.CENTER_VERTICAL; addView(ImageView(context).apply { setImageResource(app.nanquim.R.drawable.logo); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, lp(dp(48), dp(48)).apply { rightMargin = dp(12) }); addView(label("Modraw", 26f, bold = true), lp(0, WC, 1f)); addView(btn("Estudo") { startActivity(Intent(this@GalleryActivity, StudyActivity::class.java)) }, lp(WC, WC).apply { rightMargin = dp(8) }); addView(btn("Atualizar") { Update.open(this@GalleryActivity) }, lp(WC, WC).apply { rightMargin = dp(8) }); addView(btn("Abrir arquivo") { try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1) } catch (e: Exception) { toast("O aparelho não tem um seletor de arquivos") } }, lp(WC, WC).apply { rightMargin = dp(8) }); addView(btn("Novo desenho", true) { newDialog() }) }, lp(MP, WC).apply { bottomMargin = dp(18) })
            if (fs.isEmpty()) addView(col { gravity = Gravity.CENTER; addView(ImageView(context).apply { setImageBitmap(Preview.stroke(Presets.all().first { it.name == "Sumi-ê" }, dp(240), dp(80), Th.p.accent)) }, lp(dp(240), dp(80))); addView(label("Nenhum desenho ainda", 18f, bold = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(4)) }); addView(label("Crie uma tela nova ou abra PSD, ORA, KRA, PNG ou JPG.", 14f, Th.p.muted).apply { gravity = Gravity.CENTER }) }, lp(MP, 0, 1f)) else addView(grid, lp(MP, WC)) }) })
    }
    private fun opts(f: File, nm: String) = sheet(nm) { d -> val base = f.path.removeSuffix(".nqm"); addView(item("Renomear", icon = "text") { d.dismiss(); askText("Nome do desenho", nm) { File("$base.txt").writeText(it.ifBlank { nm }); build() } }); addView(item("Duplicar", icon = "dup") { d.dismiss(); val n = File(dir, "${System.currentTimeMillis()}").path; f.copyTo(File("$n.nqm")); File("$base.png").let { if (it.exists()) it.copyTo(File("$n.png")) }; File("$base.luz").let { if (it.exists()) it.copyTo(File("$n.luz")) }; GuideDesk.file(f).let { if (it.exists()) it.copyTo(GuideDesk.file(File("$n.nqm"))) }; File("$n.txt").writeText("$nm cópia"); build() }); addView(item("Excluir", icon = "trash") { d.dismiss(); confirm("Excluir desenho", "“$nm” será apagado de vez deste aparelho.", "Excluir") { f.delete(); File("$base.png").delete(); File("$base.txt").delete(); File("$base.luz").delete(); GuideDesk.file(f).delete(); build() } }) }
    private fun open(f: File, nm: String, e: Intent.() -> Unit) = startActivity(Intent(this, EditorActivity::class.java).putExtra("file", f.path).putExtra("title", nm).apply(e))
    private fun fresh() = File(dir, "${System.currentTimeMillis()}.nqm")
    private fun newDialog() = sheet("Novo desenho") { d ->
        val m = resources.displayMetrics; val P = listOf(listOf("Quadrado", 2048, 2048, 300, ""), listOf("Tela do aparelho", maxOf(m.widthPixels, m.heightPixels), minOf(m.widthPixels, m.heightPixels), 300, ""), listOf("A4 retrato, 300 dpi", 2480, 3508, 300, ""), listOf("A5 retrato, 300 dpi", 1748, 2480, 300, ""), listOf("Post vertical 4:5", 1080, 1350, 300, ""), listOf("Full HD", 1920, 1080, 72, ""), listOf("Página de mangá com quadros", 2480, 3508, 300, "manga"), listOf("Webtoon", 1600, 6000, 72, ""), listOf("Animação quadro a quadro", 1280, 720, 72, "anim"))
        var name = "Desenho"; val e = edit(name); addView(head("Nome")); addView(e)
        val subs = ArrayList<() -> Unit>(); fun real(w: Int, h: Int, t: String): String { val k = Quality.of(this@GalleryActivity, w, h, t == "anim"); return "$w × $h px" + if (k > 1f) ", com ${Fine.side(w, k)} × ${Fine.side(h, k)} pontos" else "" }
        addView(head("Qualidade")); addView(choice("Pontos do desenho", listOf("Normal: mais leve", "Alta: nítido de perto", "Máxima: mais nítido e mais pesado"), Quality.level(this@GalleryActivity)) { Quality.set(this@GalleryActivity, it); for (f in subs) f() }); addView(head("Tamanho"))
        fun go(w: Int, h: Int, dpi: Int, t: String) { d.dismiss(); name = e.text.toString().ifBlank { "Desenho" }; open(fresh(), name) { putExtra("w", w); putExtra("h", h); putExtra("dpi", dpi); putExtra("tpl", t) } }
        for (p in P) addView(item(p[0] as String, real(p[1] as Int, p[2] as Int, p[4] as String)) { go(p[1] as Int, p[2] as Int, p[3] as Int, p[4] as String) }.also { v -> subs.add { fun go(q: View): Boolean { if (q is TextView && q.text.contains(" px")) { q.text = real(p[1] as Int, p[2] as Int, p[4] as String); return true }; if (q is ViewGroup) for (i in 0 until q.childCount) if (go(q.getChildAt(i))) return true; return false }; go(v) } }, lp(MP, WC))
        addView(item("Personalizado…", "Você define largura e altura") { sheet("Tamanho personalizado") { q -> addView(head("Largura (px)")); val a = edit("3000", true); addView(a); addView(head("Altura (px)")); val b = edit("2000", true); addView(b); addView(btn("Criar", true) { val w = a.text.toString().toIntOrNull() ?: 0; val h = b.text.toString().toIntOrNull() ?: 0; if (w !in 1..16000 || h !in 1..16000 || w.toLong() * h > 64_000_000) toast("Use até 16.000 px por lado e 64 megapixels") else { q.dismiss(); go(w, h, 300, "") } }, lp(MP, WC, 0f, dp(12))) } }, lp(MP, WC))
    }
    override fun onActivityResult(q: Int, r: Int, i: Intent?) { super.onActivityResult(q, r, i); val u = i?.data; if (r == RESULT_OK && u != null) open(fresh(), Import.name(this, u)?.substringBeforeLast('.') ?: "Importado") { putExtra("import", u.toString()); data = u; addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
}
