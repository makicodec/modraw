package app.nanquim.ui

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import app.nanquim.engine.*
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import kotlin.math.*

class Opt(val key: String, val label: String, val min: Int, val max: Int, val def: Int, val names: List<String>? = null, val unit: String = "")
class Tool(val id: String, val name: String, val icon: String, val subs: List<String> = listOf(), val opts: List<Opt> = listOf(), val brush: Boolean = false)

object Tools {
    private val ref = Opt("ref", "Referência", 0, 2, 1, listOf("Camada atual", "Todas as camadas", "Camadas de referência"))
    private val selOp = Opt("op", "Modo", 0, 3, 0, listOf("Nova seleção", "Somar", "Subtrair", "Interseção"))
    val all = listOf(
        Tool("Caneta", "Caneta", "pen", brush = true), Tool("Lápis", "Lápis", "pencil", brush = true), Tool("Pincel", "Pincel", "brush", brush = true), Tool("Aerógrafo", "Aerógrafo", "air", brush = true),
        Tool("Decoração", "Decoração", "deco", brush = true), Tool("Borracha", "Borracha", "eraser", brush = true), Tool("Misturar", "Misturar", "blend", brush = true), Tool("Liquefazer", "Liquefazer", "liquify", brush = true), Tool("Krita", "Pincéis do Krita", "krita", brush = true), Tool("Importados", "Pincéis importados", "sut", brush = true),
        Tool("move", "Mover e transformar", "move", listOf("Mover camada", "Escala e rotação", "Distorcer (perspectiva)", "Malha")),
        Tool("select", "Seleção", "select", listOf("Retângulo", "Elipse", "Laço", "Polígono"), listOf(selOp, Opt("feather", "Difusão da borda", 0, 100, 0, unit = " px"))),
        Tool("wand", "Seleção automática", "wand", listOf("Área contígua", "Cor em toda a tela"), listOf(selOp, ref, Opt("tol", "Tolerância", 0, 255, 32), Opt("gap", "Fechar vãos", 0, 20, 0, unit = " px"), Opt("grow", "Expandir", -10, 20, 0, unit = " px"))),
        Tool("fill", "Preencher", "bucket", listOf("Balde", "Envolver e preencher", "Laço"), listOf(ref, Opt("tol", "Tolerância", 0, 255, 48), Opt("gap", "Fechar vãos", 0, 20, 2, unit = " px"), Opt("grow", "Expandir sob a linha", 0, 20, 1, unit = " px"), Opt("op", "Opacidade", 1, 100, 100, unit = "%"))),
        Tool("grad", "Gradiente", "gradient", listOf("Linear", "Radial", "Cônico", "Refletido", "Espiral", "Quadrado"), listOf(Opt("rep", "Repetir", 0, 1, 0, listOf("Não", "Sim")), Opt("op", "Opacidade", 1, 100, 100, unit = "%"))),
        Tool("fig", "Figura", "shape", listOf("Linha", "Curva", "Retângulo", "Retângulo arredondado", "Elipse", "Polígono regular", "Estrela", "Polilinha"), listOf(Opt("fill", "Desenhar", 0, 2, 0, listOf("Contorno (pincel atual)", "Preenchimento", "Contorno e preenchimento")), Opt("n", "Lados / pontas", 3, 16, 5), Opt("round", "Canto", 0, 200, 24, unit = " px"), Opt("eq", "Proporção", 0, 1, 0, listOf("Livre", "1:1")))),
        Tool("text", "Texto", "text"),
        Tool("balloon", "Balão", "balloon", listOf("Elipse", "Arredondado", "Pensamento", "Grito", "Laço"), listOf(Opt("th", "Espessura", 1, 20, 4, unit = " px"), Opt("tail", "Rabicho", 0, 1, 1, listOf("Sem", "Com")))),
        Tool("panel", "Quadros de mangá", "panel", listOf("Quadro retangular", "Quadro livre"), listOf(Opt("th", "Espessura", 1, 30, 6, unit = " px"))),
        Tool("ruler", "Réguas", "ruler", Ruler.names),
        Tool("vector", "Editar vetor", "vector", listOf("Apagar até o cruzamento", "Apagar traço inteiro", "Engrossar traço", "Afinar traço", "Recolorir traço", "Simplificar traço"), listOf(Opt("r", "Raio de toque", 1, 60, 10, unit = " px"))),
        Tool("crop", "Cortar", "crop"),
        Tool("pick", "Conta-gotas", "pick", listOf("Cor visível", "Camada atual")),
        Tool("hand", "Navegar", "hand", listOf("Mover tela", "Girar tela", "Lupa"))
    )
    fun of(id: String) = all.first { it.id == id }
}

/** Grupos da barra lateral: um botão por grupo, os demais ficam no submenu. */
val GROUPS = listOf(listOf("Caneta", "Lápis"), listOf("Pincel", "Aerógrafo", "Decoração"), listOf("Krita", "Importados"), listOf("Borracha"), listOf("Misturar", "Liquefazer"), listOf("move", "crop"), listOf("select", "wand"), listOf("fill", "grad"), listOf("fig", "ruler"), listOf("text", "balloon", "panel"), listOf("vector"), listOf("pick", "hand"))

class Row(val id: Int, val depth: Int, val name: String, val kind: Kind, val visible: Boolean, val opacity: Int, val mode: Mode, val clip: Boolean, val lockAlpha: Boolean, val locked: Boolean, val reference: Boolean, val draft: Boolean, val mask: Boolean, val maskOn: Boolean, val open: Boolean, val anim: Boolean, val tint: Boolean, val tone: Int, val border: Int, val thumb: Bitmap?)

/** Conteúdo destacado durante mover/transformar. */
class Float0(val px: IntArray, val w: Int, val h: Int, val x: Int, val y: Int, val bmp: Bitmap, val layer: Int, val before: Snap) {
    private var gray: Bitmap? = null; private var by: Values? = null
    /** O que aparece na tela: a própria imagem ou a versão em cinza. */
    fun shown(v: Values?): Bitmap { if (v == null) return bmp; if (by !== v) { gray = tint(bmp, v); by = v }; return gray!! }
}
fun tint(b: Bitmap, v: Values): Bitmap { val w = b.width; val o = Bitmap.createBitmap(w, b.height, Bitmap.Config.ARGB_8888); val n = 64; val p = IntArray(w * n); var y = 0; while (y < b.height) { val h = minOf(n, b.height - y); b.getPixels(p, 0, w, 0, y, w, h); v.apply(p); o.setPixels(p, 0, w, 0, y, w, h); y += h }; return o }

class Ed(val x: Context, val file: File, var title: String) {
    private val ex = Executors.newSingleThreadExecutor { r -> Thread(r, "nq-work").apply { priority = 8 } }
    private val ui = Handler(Looper.getMainLooper())
    val prefs = x.getSharedPreferences("nq", 0)

    lateinit var doc: Doc                         // só o thread de trabalho altera
    lateinit var hist: History
    @Volatile var w = 1; @Volatile var h = 1; /** Qualidade do desenho aberto (veja Fine). */ @Volatile var fine = 1f; private set
    var tiles: Array<Bitmap> = arrayOf(); var bw = 0; var bh = 0
    var rows: List<Row> = listOf(); var active = 0; var canUndo = false; var canRedo = false; var hasSel = false; var frames = 0; var frame = 0; var fps = 8; var onion = true; var paper = 0
    var selPath: android.graphics.Path? = null
    @Volatile var dirty = false; private var busy = 0
    // ouvintes da interface
    var onDoc: () -> Unit = {}; var onFrame: () -> Unit = {}; var onTool: () -> Unit = {}; var onColor: () -> Unit = {}; var onBusy: (Boolean) -> Unit = {}; var onFloat: () -> Unit = {}; var onMsg: (String) -> Unit = {}

    // ferramentas
    var tool = Tools.all[0]; private var last = "Caneta"
    val sub = HashMap<String, Int>()
    val brushes = ArrayList<Brush>(); private val byCat = HashMap<String, Int>()
    var fg = 0xff1f2b22.toInt(); var bg = -1; var transparent = false
    val recent = ArrayList<Int>(); val palette = ArrayList<Int>()
    val grads = ArrayList<Grad>(); var gradSel = prefs.getInt("gradSel", 0); var pickShape = prefs.getInt("pickShape", 0); var palSel = prefs.getInt("palSel", 0)
    /** 0 = principal → secundária, 1 = principal → transparente, demais = gradientes editáveis. */
    fun gradNow(): Grad = when (gradSel) { 0 -> Grad("Principal → secundária", arrayListOf(0f to fg, 1f to bg)); 1 -> Grad("Principal → transparente", arrayListOf(0f to fg, 1f to (fg and 0xffffff))); else -> grads.getOrNull(gradSel - 2) ?: Grad("", arrayListOf(0f to fg, 1f to bg)) }
    fun addColor(c: Int) { val v = c or -0x1000000; if (v !in palette) palette.add(0, v); savePrefs() }
    val sym = Sym(); var symKind = 0; var wrap = false; var ruler: Ruler? = null
    var editMask = false; var eraserMode = false
    var pen = PenCurve.decode(prefs.getString("pen", null))
    var fingerDraw = prefs.getInt("finger", 0)     // 0 automático 1 sempre 2 nunca
    /** Firmeza do sensor (0 desligada a 3 forte) e proteção contra a palma da mão. */
    var steady = prefs.getInt("steady", 1); var palmGuard = prefs.getBoolean("palm", true)
    var sawPen = prefs.getBoolean("sawPen", false)
    private class ToolState(val tool: Tool, val last: String, val brush: Int, val erase: Boolean, val transp: Boolean)
    /** Funções de uma vez só (menus, painéis, desfazer…) ficam com a tela, que conhece os menus. */
    var onAction: (String) -> Unit = {}
    val penKeys = PenKeys(object : PenKeys.Host {
        override fun state(): Any = ToolState(tool, last, byCat[tool.id] ?: 0, eraserMode, transparent)
        override fun restore(s: Any) { s as ToolState; if (flo != null) commitFloat(); tool = s.tool; last = s.last; byCat[tool.id] = s.brush; eraserMode = s.erase; transparent = s.transp; onTool(); onMsg(if (tool.brush) brush.name else tool.name) }
        override fun matches(a: String) = when { a == PenKeys.ERASE_WITH -> eraserMode; a.startsWith("t:") -> tool.id == a.drop(2); a.startsWith("b:") -> tool.brush && brush.name == a.drop(2); else -> false }
        override fun apply(a: String) { if (a == PenKeys.ERASE_WITH) { eraserMode = true; if (!tool.brush) select(Tools.of(last)) else onTool(); onMsg("Apagando com ${brush.name}") } else if (a.startsWith("b:")) brushes.firstOrNull { it.name == a.drop(2) }?.let { selectBrush(it); onMsg(it.name) } else Tools.all.firstOrNull { it.id == a.drop(2) }?.let { select(it); onMsg(it.name) } }
        override fun home() = "t:" + if (last == "Borracha") "Caneta" else last
        override fun once(a: String) = onAction(a)
    }).also { k -> prefs.getString("penkeys", null)?.let { k.decode(it) } }
    var cloneFrom: FloatArray? = null
    var flo: Float0? = null

    init {
        Kr.dir = File(x.filesDir, "pinceis")
        File(x.filesDir, "tips").listFiles()?.sortedBy { it.name }?.forEach { f -> if (f.length() == 16384L && f.name.substring(5).removeSuffix(".bin") !in Tips.names) Tips.addCustom(f.name.substring(5).removeSuffix(".bin"), f.readBytes()) }
        val s = prefs.getString("brushes", null)
        if (s != null) s.split('\n').filter { it.isNotBlank() }.mapTo(brushes) { Brush.decode(it) } else brushes.addAll(Presets.all())
        if (brushes.isEmpty()) brushes.addAll(Presets.all())
        if (prefs.getInt("krita", 0) < 1) { val have = brushes.map { it.cat + it.name }.toSet(); brushes.addAll(Presets.krita().filter { it.cat + it.name !in have }); prefs.edit().putInt("krita", 1).apply(); savePrefs() }
        // lápis novos chegam também a quem já tinha o app; o que foi renomeado ou excluído depois não volta
        if (prefs.getInt("lapis", 0) < 1) { val have = brushes.map { it.cat + it.name }.toSet(); brushes.addAll(brushes.indexOfLast { it.cat == "Lápis" } + 1, Presets.pencils().filter { it.cat + it.name !in have }); prefs.edit().putInt("lapis", 1).apply(); savePrefs() }
        (prefs.getString("palette", null)?.split(',')?.mapNotNull { it.toIntOrNull() } ?: listOf()).let { palette.addAll(it) }
        (prefs.getString("grads", null)?.split('\n')?.mapNotNull { Grad.decode(it) } ?: Grad.defaults()).let { grads.addAll(it) }
        fg = prefs.getInt("fg", fg); bg = prefs.getInt("bg", bg)
    }
    fun savePrefs() { prefs.edit().putString("brushes", brushes.joinToString("\n") { it.encode() }).putString("palette", palette.joinToString(",")).putString("pen", pen.encode()).putString("grads", grads.joinToString("\n") { it.encode() }).putInt("gradSel", gradSel).putInt("pickShape", pickShape).putInt("palSel", palSel).putInt("fg", fg).putInt("bg", bg).putInt("finger", fingerDraw).putBoolean("sawPen", sawPen).putInt("steady", steady).putBoolean("palm", palmGuard).putString("penkeys", penKeys.encode()).apply() }

    /** Traz pincéis .sut do Clip Studio; importar de novo o mesmo arquivo só o atualiza. */
    fun importSut(files: List<() -> ByteArray>, then: (List<Brush>, List<String>) -> Unit) = work(true, {
        val l = ArrayList<Brush>(); val notes = LinkedHashSet<String>(); var err: Exception? = null
        for (f in files) try { val r = Sut.import(f(), Kr.dir!!) { b -> android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size)?.let { m -> val p = IntArray(m.width * m.height); m.getPixels(p, 0, m.width, 0, 0, m.width, m.height); SutImg(m.width, m.height, ByteArray(p.size) { i -> val c = p[i]; Sut.ink(c ushr 24, c shr 16 and 255, c shr 8 and 255, c and 255).toByte() }) } }; l.addAll(r.brushes); notes.addAll(r.notes) } catch (e: Exception) { err = e }
        for (b in l) File(Kr.dir, b.kr + ".ini").writeText(b.encode())
        err?.let { if (l.isEmpty()) throw it; notes.add("Um arquivo ficou de fora: ${it.message}") }; l to notes.toList()
    }) { (l, notes) -> for (b in l) { val k = brushes.indexOfFirst { it.kr == b.kr }; if (k >= 0) brushes[k] = b else brushes.add(b) }; savePrefs(); selectBrush(l[0]); then(l, notes) }
    /** Categoria aberta nos pincéis do Krita (letra do nome original). */
    var krCat = prefs.getString("krCat", "b")!!; set(v) { field = v; prefs.edit().putString("krCat", v).apply() }
    private fun krOf(b: Brush) = b.kr?.take(1) ?: "b"
    fun krList(c: String) = brushes.filter { it.cat == "Krita" && krOf(it) == c }
    val brushList get() = if (tool.id == "Krita") krList(krCat) else brushes.filter { it.cat == tool.id }
    val brush: Brush get() { val c = if (tool.brush) tool.id else last; val l = brushes.filter { it.cat == c }; return l.getOrNull(byCat[c] ?: 0) ?: l.firstOrNull() ?: brushes[0] }
    fun brushIndex() = byCat[tool.id] ?: 0
    fun selectBrush(b: Brush) { tool = Tools.all.firstOrNull { it.id == b.cat } ?: Tools.all[0]; last = tool.id; if (b.cat == "Krita") krCat = krOf(b); byCat[tool.id] = brushes.filter { it.cat == b.cat }.indexOf(b); eraserMode = false; onTool() }
    fun select(t: Tool) { if (flo != null) commitFloat(); tool = t; if (t.brush) last = t.id; onTool() }
    fun subOf(t: Tool = tool) = sub[t.id] ?: 0
    fun opt(k: String, t: Tool = tool): Int = prefs.getInt("o_${t.id}_$k", t.opts.first { it.key == k }.def)
    /** Medida de uma ferramenta em pontos de verdade. */
    fun px(k: String): Int = Math.round(opt(k) * fine)
    fun setOpt(k: String, v: Int) { prefs.edit().putInt("o_${tool.id}_$k", v).apply() }
    fun color(c: Int) { fg = c or -0x1000000; transparent = false; onColor() }
    private fun usedColor() { val c = fg; ui.post { recent.remove(c); recent.add(0, c); while (recent.size > 24) recent.removeAt(recent.size - 1); onColor() } }

    /* ---------- execução ---------- */
    fun <T> work(slow: Boolean = false, f: () -> T, then: (T) -> Unit = {}) {
        if (slow) { busy++; onBusy(true) }
        ex.execute {
            var r: Result<T>
            try { r = Result.success(f()) } catch (e: OutOfMemoryError) { hist.clear(); r = Result.failure(e); say("Faltou memória e o último passo não foi feito. O desenho está guardado. Junte camadas ou diminua a qualidade no menu Tela.") } catch (e: Exception) { android.util.Log.e("nanquim", "falha", e); r = Result.failure(e); say("Não deu certo: ${e.message ?: e.javaClass.simpleName}") }
            ui.post { if (slow) { busy--; if (busy == 0) onBusy(false) }; r.onSuccess { then(it) } }
        }
    }
    private fun say(s: String) { ui.post { onMsg(s) } }
    /** Altera o documento com desfazer e atualiza tudo. */
    fun op(label: String, slow: Boolean = false, f: (Doc) -> Unit) = work(slow, {
        val s = doc.snap(label); val o = Triple(doc.paper, doc.frame, doc.onion)
        try { try { f(doc) } catch (e: OutOfMemoryError) { doc.restore(s); hist.clear(); f(doc) } } catch (e: Throwable) { doc.restore(s); refresh(); throw e }     // faltou memória: solta o histórico e tenta de novo
        doc.tidy(s.root); hist.push(s, doc); heavy(); dirty = true; refresh(if (o == Triple(doc.paper, doc.frame, doc.onion)) part(s.root, s.w, s.h) else null)
    })
    /** Recusa a operação quando a camada (ou a pasta dela) está bloqueada. */
    fun free(d: Doc, l: Layer?) { if (l != null && d.isLocked(l)) throw IllegalStateException("A camada está bloqueada. Toque no cadeado para liberar") }
    fun prop(f: (Layer) -> Unit) = op("Propriedade") { d -> d.cur?.let(f) }
    /** Ajuste contínuo (slider): sem entrar no histórico a cada passo. */
    private var propSnap: Snap? = null
    fun propLive(f: (Layer) -> Unit) = work(false, { if (propSnap == null) propSnap = doc.snap("Propriedade"); doc.cur?.let(f); dirty = true; compose(IRect(0, 0, w, h)) })
    private var warned = false
    /** Avisa uma vez, antes de a memória acabar. */
    private fun heavy() { val m = Runtime.getRuntime().maxMemory(); if (hist.used < m * .5) warned = false else if (!warned && hist.used > m * .6) { warned = true; say("Este desenho está usando muita memória. Junte camadas prontas ou diminua a qualidade no menu Tela.") } }
    fun propDone() = work(false, { propSnap?.let { hist.push(it, doc) }; propSnap = null; model() })
    fun undo() { if (flo != null) { cancelFloat(); return }; work(false, { val o = doc.root; val a = doc.w; val b = doc.h; hist.undo(doc)?.let { dirty = true; refresh(part(o, a, b)); it } }) { it?.let { l -> onMsg("Desfeito: $l") } } }
    fun redo() { if (flo != null) return; work(false, { val o = doc.root; val a = doc.w; val b = doc.h; hist.redo(doc)?.let { dirty = true; refresh(part(o, a, b)); it } }) { it?.let { l -> onMsg("Refeito: $l") } } }

    fun open(mk: () -> Doc, fail: () -> Unit = {}, then: () -> Unit) = work(true, { val d = try { mk() } catch (e: Throwable) { ui.post { fail() }; throw e }; doc = d; val mm = Runtime.getRuntime().maxMemory(); hist = History(mm / 4, mm * 7 / 10); warned = false; if (d.cur == null) d.active = d.root.lastOrNull()?.id ?: 0; sym.cx = d.w / 2f; sym.cy = d.h / 2f; refresh() }) { then() }

    /* ---------- exibição ---------- */
    private val B = 4 * TS
    /** Sobreposição entre blocos vizinhos: com zoom reduzido, 1 px deixava aparecer uma linha fraca na emenda. */
    private val LAP = 8
    /** Checagem de valores: vale só para os blocos exibidos. O documento, o arquivo e a exportação nunca passam por aqui. */
    @Volatile var values: Values? = null; private set
    private val vseq = java.util.concurrent.atomic.AtomicInteger()
    fun view(v: Values?) { values = v; val k = vseq.incrementAndGet(); work(false, { if (k == vseq.get()) compose(IRect(0, 0, w, h)) }); onFrame() }
    /** Só o pedaço que mudou desde "o"; nulo = tudo. */
    private fun part(o: List<Layer>, a: Int, b: Int): IRect? { if (a != doc.w || b != doc.h) return null; val r = IRect(); return if (changed(o, doc.root, r)) r.also { it.clip(doc.w, doc.h) } else null }
    fun refresh(r: IRect? = null) {   // thread de trabalho
        var all = r == null; if (w != doc.w || h != doc.h || tiles.isEmpty()) {
            val nw = (doc.w + B - 1) / B; val nh = (doc.h + B - 1) / B
            val t = Array(nw * nh) { i -> Bitmap.createBitmap(minOf(B + LAP, doc.w - i % nw * B), minOf(B + LAP, doc.h - i / nw * B), Bitmap.Config.ARGB_8888).apply { setHasAlpha(false); setHasMipMap(true) } }
            all = true; val dw = doc.w; val dh = doc.h; tiles = arrayOf(); fine = doc.fine; w = dw; h = dh; bw = nw; bh = nh; tiles = t; sym.cx = dw / 2f; sym.cy = dh / 2f
        }
        fine = doc.fine; compose(if (all) IRect(0, 0, w, h) else r!!); selOutline(); model()
    }
    /** Blocos em tons da tela dividida e miniatura do guia de luz. */
    val twin = Twin()
    fun compose(r0: IRect) {
        if (r0.empty) return; val r = twin.open(tiles, w, h, values, r0); val two = twin.gray; val mini = twin.mini
        val x0 = r.x0 / TS; val y0 = r.y0 / TS; val nx = (r.x1 - 1) / TS - x0 + 1; val ny = (r.y1 - 1) / TS - y0 + 1; val tl = tiles; val stride = bw; val vl = values
        Par.each(nx * ny) { i ->
            val tx = x0 + i % nx; val ty = y0 + i / nx; val p = doc.renderTile(tx, ty); val cw = minOf(TS, w - tx * TS); val ch = minOf(TS, h - ty * TS); mini?.put(p, tx, ty)
            if (doc.paper == 0) for (y in 0 until ch) for (x in 0 until cw) { val k = y * TS + x; val c = p[k]; if (c ushr 24 != 255) p[k] = over(if ((x / 16 + y / 16) % 2 == 0) 0xffffffff.toInt() else 0xffd9ddd2.toInt(), c) }
            val bi = ty / 4 * stride + tx / 4; fun put(tl: Array<Bitmap>) {
            tl[bi].setPixels(p, 0, TS, tx % 4 * TS, ty % 4 * TS, cw, ch)
            // a borda repetida no vizinho de cima e da esquerda evita emendas visíveis
            val lx = tx % 4 == 0 && tx > 0; val ly = ty % 4 == 0 && ty > 0
            if (lx) tl[bi - 1].setPixels(p, 0, TS, 4 * TS, ty % 4 * TS, minOf(LAP, cw), ch); if (ly) tl[bi - stride].setPixels(p, 0, TS, tx % 4 * TS, 4 * TS, cw, minOf(LAP, ch)); if (lx && ly) tl[bi - stride - 1].setPixels(p, 0, TS, 4 * TS, 4 * TS, minOf(LAP, cw), minOf(LAP, ch)) }
            if (two != null) put(tl); vl?.apply(p); put(two ?: tl)
        }
        twin.close(); ui.post { onFrame() }
    }
    private fun selOutline() {
        val s = doc.sel; val p: android.graphics.Path?
        if (s == null) p = null else {
            p = android.graphics.Path(); fun on(x: Int, y: Int) = x in 0 until w && y in 0 until h && (s[y * w + x].toInt() and 255) >= 128
 var n = 0
            for (y in 0..h) { var a = -1; for (x in 0..w) { val e = x < w && on(x, y) != on(x, y - 1); if (e && a < 0) a = x; if (!e && a >= 0) { p.moveTo(a.toFloat(), y.toFloat()); p.lineTo(x.toFloat(), y.toFloat()); a = -1; n++ } } }
            for (x in 0..w) { var a = -1; for (y in 0..h) { val e = y < h && on(x, y) != on(x - 1, y); if (e && a < 0) a = y; if (!e && a >= 0) { p.moveTo(x.toFloat(), a.toFloat()); p.lineTo(x.toFloat(), y.toFloat()); a = -1; n++ } } }
        }
        ui.post { selPath = p; hasSel = p != null; onFrame() }
    }
    private val thumbs = HashMap<Int, Pair<Any?, Bitmap>>()
    private fun thumb(l: Layer): Bitmap? {
        if (l.kind == Kind.GROUP || l.kind == Kind.ADJUST) return null
        val k = 64f / maxOf(w, h); val tw = maxOf(1, (w * k).toInt()); val th = maxOf(1, (h * k).toInt()); val key = if (l.kind == Kind.FILL) l.fill else java.util.Arrays.asList(*l.px.t.map { System.identityHashCode(it) }.toTypedArray()).hashCode()
        thumbs[l.id]?.let { if (it.first == key) return it.second }
        val b = Bitmap.createBitmap(IntArray(tw * th) { i -> val c = if (l.kind == Kind.FILL) premul(l.fill) else l.px.get(((i % tw + .5f) / k).toInt(), ((i / tw + .5f) / k).toInt()); over(-1, c) }, tw, th, Bitmap.Config.ARGB_8888); thumbs[l.id] = key to b; return b
    }
    private fun model() {
        val o = ArrayList<Row>()
        fun go(ls: List<Layer>, dep: Int) { for (l in ls.reversed()) { o.add(Row(l.id, dep, l.name, l.kind, l.visible, l.opacity, l.mode, l.clip, l.lockAlpha, l.locked, l.reference, l.draft, l.mask != null, l.maskOn, l.open, l.anim, l.tint, l.tone, l.border, thumb(l))); if (l.kind == Kind.GROUP && l.open) go(l.children!!, dep + 1) } }
        go(doc.root, 0); val a = doc.active; val u = hist.canUndo; val r = hist.canRedo; val g = doc.animGroup(); val n = g?.children?.size ?: 0; val fr = if (n > 0) ((doc.frame % n) + n) % n else 0; val f = doc.fps; val on = doc.onion; val pp = doc.paper; val hasMask = doc.cur?.mask != null
        ui.post { rows = o; active = a; canUndo = u; canRedo = r; frames = n; frame = fr; fps = f; onion = on; paper = pp; if (!hasMask) editMask = false; onDoc() }
    }

    /* ---------- traço ---------- */
    private class Smp(val x: Float, val y: Float, val p: Float, val tilt: Float, val kind: Int, val ori: Float = 0f, val t: Float = 0f)   // 0 início 1 ponto 2 fim 3 cancelar 4 tique
    private val q = ConcurrentLinkedQueue<Smp>(); private val pumping = java.util.concurrent.atomic.AtomicBoolean(false)
    private var st: Stroker? = null; private var stSnap: Snap? = null; private var stBrush: Brush? = null; private var stLayer: Layer? = null; private var stSeed = 0L; private var stColor = 0
    @Volatile var rope: FloatArray? = null; @Volatile var needTick = false
    private var ctx: (() -> Unit)? = null
    fun begin(x: Float, y: Float, p: Float, tilt: Float, forceErase: Boolean = false, ori: Float = 0f, t: Long = android.os.SystemClock.uptimeMillis()) {
        t0 = t
        val b = brush.copy(); b.fine = fine; val c = fg; val s2 = bg; val er = forceErase || transparent || eraserMode; val sy = Sym(sym.n, sym.mirror, sym.cx, sym.cy, sym.angle); val wr = wrap; val em = editMask; val cl = cloneFrom
        ctx = null; val seed = System.nanoTime(); q.add(Smp(x, y, p, tilt, 0, ori)); val start = {
            val l = doc.cur
            if (l == null || doc.isLocked(l)) { say(if (l == null) "Selecione uma camada" else "A camada está bloqueada. Toque no cadeado para liberar"); st = null }
            else if (!em && l.kind != Kind.PAINT && l.kind != Kind.VECTOR) { say("Pinte em uma camada de pintura ou vetorial (esta é ${l.kind.label.lowercase()})"); st = null }
            else if (!em && l.kind == Kind.VECTOR && (b.reads || er || b.erase || b.eng == Eng.CLONE)) { say("Em camada vetorial use canetas; para apagar, use “Editar vetor”"); st = null }
            else if (!l.visible) { say("A camada está oculta"); st = null }
            else {
                stSnap = doc.snap(b.name); stBrush = b; stLayer = l; stSeed = seed; stColor = c
                val mk = em && l.mask != null; val t = if (mk) l.mask!! else l.px
                // na máscara, pintar revela e apagar esconde
                val o = StrokeOpts(doc.sel, l.lockAlpha && !mk, sy, wr, if (mk) !(er || b.erase) else er, s2, if (cl != null) (cl[0] - x).toInt() else 0, if (cl != null) (cl[1] - y).toInt() else 0, if (b.eng == Eng.CLONE) l.px.copy() else null)
                val bb = if (mk) b.copy().apply { erase = false; mode = Mode.NORMAL } else b
                st = Stroker(Writer(t), bb, c, seed, o)
            }
        }
        starts.add(start); pump()
    }
    private val starts = ConcurrentLinkedQueue<() -> Unit>()
    private var t0 = 0L
    fun move(x: Float, y: Float, p: Float, tilt: Float, ori: Float = 0f, t: Long = android.os.SystemClock.uptimeMillis()) { q.add(Smp(x, y, p, tilt, 1, ori, (t - t0).toFloat())) }
    fun end() { q.add(Smp(0f, 0f, 0f, 0f, 2)); pump() }
    fun cancel() { q.add(Smp(0f, 0f, 0f, 0f, 3)); pump() }
    fun tick() { q.add(Smp(0f, 0f, 0f, 0f, 4, 0f, (android.os.SystemClock.uptimeMillis() - t0).toFloat())); pump() }
    /** Sem memória, larga este traço de uma vez, sem insistir a cada ponto. */
    fun pump() { if (pumping.compareAndSet(false, true)) work(false, { pumping.set(false); try { drain() } catch (e: OutOfMemoryError) { q.clear(); starts.clear(); if (st != null) { st = null; hist.clear(); doc.restore(stSnap!!); refresh() }; throw e } }) }
    private fun drain() {
        val r = IRect(); var fin = false
        while (true) {
            val s = q.poll() ?: break
            when (s.kind) {
                0 -> { starts.poll()?.invoke(); st?.add(s.x, s.y, s.p, s.tilt, s.ori, s.t) }
                1 -> st?.add(s.x, s.y, s.p, s.tilt, s.ori, s.t)
                4 -> st?.tick(s.t)
                2 -> st?.let { k ->
                    r.add(k.finish()); val l = stLayer!!
                    if (l.kind == Kind.VECTOR && doc.cur === l && l.px === l.px) { val sy = k.points; if (sy.size >= 3) l.strokes = l.strokes + VStroke(Vec.simplify(sy, .15f), stBrush!!, stColor, stSeed) }
                    doc.tidy(stSnap!!.root); hist.push(stSnap!!, doc); heavy(); dirty = true; st = null; fin = true; usedColor()
                }
                3 -> st?.let { k -> r.add(k.flush()); r.add(k.dirty); doc.restore(stSnap!!); st = null; fin = true }
            }
        }
        st?.let { r.add(it.flush()) }
        val k = st; rope = if (k != null && hypot(k.tipX - k.penX, k.tipY - k.penY) > 3) floatArrayOf(k.tipX, k.tipY, k.penX, k.penY) else null; needTick = k?.needsTick == true
        val bd = doc.cur?.border ?: 0; if (bd > 0 && !r.empty) { r.x0 -= bd + 1; r.y0 -= bd + 1; r.x1 += bd + 1; r.y1 += bd + 1 }
        r.clip(w, h); compose(r); if (fin) model()
    }

    /* ---------- ferramentas não-pincel ---------- */
    private fun target(d: Doc): Tiles? { val l = d.cur; if (l == null || d.isLocked(l)) { say(if (l == null) "Selecione uma camada" else "A camada está bloqueada. Toque no cadeado para liberar"); return null }; if (editMask && l.mask != null) return l.mask; if (l.kind != Kind.PAINT) { say("Use uma camada de pintura (esta é ${l.kind.label.lowercase()})"); return null }; return l.px }
    private fun refImg(d: Doc, m: Int): IntArray = when (m) { 0 -> d.cur?.let { d.flattenLayer(it) } ?: IntArray(w * h); 2 -> if (d.all().any { it.reference }) d.flatten(false, only = { it.reference }) else d.flatten(false); else -> d.flatten(false) }
    private fun ofRef(l: Layer) = l.lockAlpha

    fun setSel(m: ByteArray?, op0: Int, feather: Int = 0) = op("Seleção", true) { d -> var s = m ?: return@op; if (feather > 0) s = Raster.feather(s, w, h, feather); d.sel = Raster.combine(d.sel, s, op0) }
    fun selPoly(p: FloatArray, aa: Boolean = true) { val o = opt("op"); val f = px("feather"); op("Seleção", true) { d -> var s = Raster.poly(listOf(p), w, h, aa); if (f > 0) s = Raster.feather(s, w, h, f); d.sel = Raster.combine(d.sel, s, o) } }
    fun wand(x: Int, y: Int) { val o = opt("op"); val rf = opt("ref"); val tl = opt("tol"); val g = px("gap"); val gr = px("grow"); val c = subOf() == 0; op("Seleção automática", true) { d -> Raster.flood(refImg(d, rf), w, h, x, y, tl, g, gr, c)?.let { d.sel = Raster.combine(d.sel, it, o) } } }
    fun fillAt(x: Int, y: Int) { val rf = opt("ref"); val tl = opt("tol"); val g = px("gap"); val gr = px("grow"); val a = opt("op") * 255 / 100; val c = fg; val er = transparent; op("Preencher", true) { d -> val t = target(d) ?: return@op; Raster.flood(refImg(d, rf), w, h, x, y, tl, g, gr, true)?.let { Raster.fill(Writer(t), it, d.sel, d.cur!!.lockAlpha, if (er) Mode.ERASE else Mode.NORMAL, a) { _, _ -> c } } }; usedColor() }
    fun fillLasso(p: FloatArray, enclose: Boolean) { val rf = opt("ref"); val tl = opt("tol"); val g = px("gap"); val gr = px("grow"); val a = opt("op") * 255 / 100; val c = fg; val er = transparent; op("Preencher", true) { d -> val t = target(d) ?: return@op; val m = Raster.poly(listOf(p), w, h); val k = if (enclose) Raster.enclose(refImg(d, rf), w, h, m, tl, g, gr) else m; if (k == null) say("Nenhuma área fechada dentro do laço") else Raster.fill(Writer(t), k, d.sel, d.cur!!.lockAlpha, if (er) Mode.ERASE else Mode.NORMAL, a) { _, _ -> c } }; usedColor() }
    fun fillAll() { val c = fg; op("Preencher", true) { d -> val t = target(d) ?: return@op; Raster.fill(Writer(t), ByteArray(w * h) { -1 }, d.sel, d.cur!!.lockAlpha) { _, _ -> c } } }
    fun gradient(x0: Float, y0: Float, x1: Float, y1: Float) {
        val s = gradNow().sorted()
        val ty = subOf(); val rep = opt("rep") == 1; val a = opt("op") * 255 / 100
        op("Gradiente", true) { d -> val t = target(d) ?: return@op; Raster.fill(Writer(t), ByteArray(w * h) { -1 }, d.sel, d.cur!!.lockAlpha, Mode.NORMAL, a, Raster.gradient(ty, x0, y0, x1, y1, s, rep)) }
    }
    /** Figura: contorno usa o pincel atual, com simetria. */
    fun figure(p: FloatArray, closed: Boolean, fill: Int) {
        val b = brush.copy().apply { this[P.STAB] = 0f; fine = this@Ed.fine }; val c = fg; val c2 = bg; val er = transparent; val sy = Sym(sym.n, sym.mirror, sym.cx, sym.cy, sym.angle)
        op("Figura", true) { d ->
            val l = d.cur ?: return@op; val dense = ArrayList<Float>(); val n = p.size / 2
            for (i in 0 until (if (closed) n else n - 1)) { val j = (i + 1) % n; val ln = hypot(p[j * 2] - p[i * 2], p[j * 2 + 1] - p[i * 2 + 1]); val k = maxOf(1, (ln / 6).toInt()); for (q in 0 until k) { dense.add(p[i * 2] + (p[j * 2] - p[i * 2]) * q / k); dense.add(p[i * 2 + 1] + (p[j * 2 + 1] - p[i * 2 + 1]) * q / k); dense.add(1f) } }
            val e = if (closed) 0 else n - 1; dense.add(p[e * 2]); dense.add(p[e * 2 + 1]); dense.add(1f)
            if (l.kind == Kind.VECTOR && !d.isLocked(l)) { l.strokes = l.strokes + VStroke(dense.toFloatArray(), b, c, 1); Vec.render(l, w, h); return@op }
            val t = target(d) ?: return@op; val wr = Writer(t)
            if (fill > 0 && closed) Raster.fill(wr, Raster.poly(sy.list().map { tr -> FloatArray(p.size) { i -> val k = i / 2 * 2; if (i % 2 == 0) tr.x(p[k], p[k + 1]) else tr.y(p[k], p[k + 1]) } }.take(1), w, h), d.sel, l.lockAlpha, if (er) Mode.ERASE else Mode.NORMAL) { _, _ -> if (fill == 2) c2 else c }
            if (fill != 1 || !closed) Stroker(Writer(t), b, c, 1, StrokeOpts(d.sel, l.lockAlpha, sy, false, er, c2)).replay(dense.toFloatArray())
        }
        usedColor()
    }
    fun balloon(shapes: List<FloatArray>, th: Float) { val c = 0xff111111.toInt(); op("Balão", true) { d -> val l = d.newLayer(Kind.PAINT, d.uniqueName("Balão")); Ops.balloon(d, Writer(l.px), shapes, th, c, -1); d.insertAbove(l) } }
    fun panel(p: FloatArray, th: Int) = op("Quadro", true) { d -> val n = d.all().count { it.name.startsWith("Quadro ") } + 1; Ops.panel(d, p, n); val a = d.active; val b = d.root.firstOrNull { it.name == "Bordas dos quadros" } ?: d.newLayer(Kind.PAINT, "Bordas dos quadros"); d.root.remove(b); d.root.add(b); Ops.border(d, Writer(b.px), p, th); d.active = a }
    fun text(bmp: IntArray, bw0: Int, bh0: Int, x: Int, y: Int, name: String) = op("Texto", true) { d -> val l = d.newLayer(Kind.PAINT, "Texto: " + name.take(18).replace('\n', ' ')); val wr = Writer(l.px); for (j in 0 until bh0) for (i in 0 until bw0) { val c = bmp[j * bw0 + i]; if (c != 0) wr.set(x + i, y + j, c) }; d.insertAbove(l) }
    fun vector(x: Float, y: Float) { val s = subOf(); val r = px("r").toFloat(); val c = fg; op("Editar vetor") { d ->
        val l = d.cur ?: return@op; if (l.kind != Kind.VECTOR) { say("Selecione uma camada vetorial"); return@op }
        free(d, l); when (s) { 0 -> Vec.eraseToCross(l, x, y, r); 1 -> Vec.eraseWhole(l, x, y, r); else -> { val i = Vec.hit(l, x, y, r); if (i < 0) return@op; val k = l.strokes[i]; val nk = when (s) { 2 -> k.with(width = k.width * 1.25f); 3 -> k.with(width = k.width * .8f); 4 -> k.with(color = c); else -> k.with(pts = Vec.simplify(k.pts, 2f)) }; l.strokes = l.strokes.toMutableList().also { it[i] = nk } } }
        Vec.render(l, w, h) } }
    /** Devolve a cor de antes; entra na fila para valer depois de um conta-gotas ainda em andamento. */
    fun unpick(c: Int, t: Boolean) = work(false, {}) { fg = c; transparent = t; onColor() }
    fun pick(x: Int, y: Int, cur: Boolean) { if (x < 0 || y < 0 || x >= w || y >= h) return; work(false, { if (cur) doc.cur?.px?.get(x, y) ?: 0 else doc.renderTile(x / TS, y / TS)[y % TS * TS + x % TS] }) { c -> if (c ushr 24 > 0) color(unpremul(c)) } }

    /* ---------- mover / transformar ---------- */
    fun lift(then: () -> Unit) {
        if (flo != null) return
        work(true, {
            val l = doc.cur; if (l == null || doc.isLocked(l) || (l.kind != Kind.PAINT && l.kind != Kind.VECTOR)) { say("Escolha uma camada de pintura desbloqueada"); null } else {
                val s = doc.snap("Transformar"); if (l.kind == Kind.VECTOR) { l.kind = Kind.PAINT; l.strokes = emptyList(); say("A camada vetorial foi convertida em pintura") }
                val f = Ops.lift(doc, l.px, true); val r = Ops.boundsOf(f, w, h)
                if (r.empty) { doc.restore(s); say("Não há nada para mover aqui"); null } else { val p = Ops.cropPx(f, w, r); val b = Bitmap.createBitmap(IntArray(p.size) { unpremul(p[it]) }, r.w, r.h, Bitmap.Config.ARGB_8888); compose(IRect(0, 0, w, h)); Float0(p, r.w, r.h, r.x0, r.y0, b, l.id, s) }
            }
        }) { if (it != null) { flo = it; then(); onFloat() } }
    }
    var quad = FloatArray(8); var mesh: FloatArray? = null; val meshN = 4
    private fun land(f: Float0, q0: FloatArray, m: FloatArray?, keepSel: Boolean) { val l = doc.find(f.layer) ?: return; val o = if (m != null) Raster.warpMesh(f.px, f.w, f.h, m, meshN, meshN, w, h) else Raster.warpQuad(f.px, f.w, f.h, q0, w, h); Ops.drop(l.px, o, w, h); if (!keepSel && f.before.sel != null) doc.sel = ByteArray(o.size) { (o[it] ushr 24).toByte() }.takeIf { a -> a.any { it.toInt() != 0 } }; doc.tidy(f.before.root); hist.push(f.before, doc); dirty = true; refresh() }
    fun commitFloat() { val f = flo ?: return; val q0 = quad.clone(); val m = mesh?.clone(); flo = null; mesh = null; onFloat(); work(true, { land(f, q0, m, false) }) }
    fun cancelFloat() { val f = flo ?: return; flo = null; mesh = null; onFloat(); work(false, { doc.restore(f.before); refresh() }) }

    /* ---------- filtros ---------- */
    private var filt: Snap? = null; private val fseq = java.util.concurrent.atomic.AtomicInteger()
    fun filterPreview(f: Filter, p: IntArray) { val k = fseq.incrementAndGet(); val a = fg; val b = bg; work(true, { if (k == fseq.get()) { val s = filt ?: doc.snap("Filtro: ${f.name}").also { filt = it }; val a0 = doc.active; doc.restore(s); doc.active = a0; val t = target(doc); if (t != null) { val l = doc.cur!!; val n = Ops.filter(doc, t, f, f.real(p, doc.fine), a, b); if (t === l.mask) l.mask = n else l.px = n; compose(IRect(0, 0, w, h)) } } }) }
    fun filterEnd(ok: Boolean) = work(false, { fseq.incrementAndGet(); val s = filt; filt = null; if (s != null) { if (ok) { doc.tidy(s.root); hist.push(s, doc); heavy(); dirty = true } else doc.restore(s); refresh() } })

    /* ---------- camadas ---------- */
    fun activate(id: Int) = work(false, { doc.active = id; model() })
    fun addLayer(k: Kind, adj: Adjust? = null) { val c = fg; op("Nova camada") { d -> val l = d.newLayer(k, d.uniqueName(when (k) { Kind.PAINT -> "Camada"; Kind.VECTOR -> "Vetor"; Kind.GROUP -> "Pasta"; Kind.FILL -> "Cor sólida"; Kind.ADJUST -> adj!!.label })); if (k == Kind.FILL) l.fill = c; if (adj != null) { l.adj = adj; l.adjP = adj.def.toIntArray() }; d.insertAbove(l) } }
    fun moveLayer(up: Boolean) = op("Ordem das camadas") { d ->
        val l = d.cur ?: return@op; val p = d.parentOf(l.id)!!; val i = p.indexOf(l); val j = if (up) i + 1 else i - 1; val g = d.groupOf(l.id)
        if (j !in p.indices) { if (g != null) { val pp = d.parentOf(g.id)!!; p.remove(l); val gi = pp.indexOf(g); pp.add(if (up) gi + 1 else gi, l) }; return@op }
        val o = p[j]; p.remove(l); if (o.kind == Kind.GROUP && o.open) { if (up) o.children!!.add(0, l) else o.children!!.add(l) } else p.add(j, l)
    }
    /** Arrastar na lista: coloca a camada acima (na tela) da linha alvo. */
    fun dropLayer(id: Int, target: Int, into: Boolean) = op("Ordem das camadas") { d -> if (id == target) return@op; val l = d.find(id) ?: return@op; val t = d.find(target) ?: return@op; fun inside(a: Layer): Boolean = a.children?.any { it === t || inside(it) } == true
        if (inside(l)) return@op; d.parentOf(id)!!.remove(l); if (into && t.kind == Kind.GROUP) t.children!!.add(l) else { val p = d.parentOf(target)!!; p.add(p.indexOf(t) + 1, l) } }
    fun deleteLayer() = op("Excluir camada") { d -> if (d.all().size <= 1) { say("O desenho precisa de ao menos uma camada"); return@op }; val l = d.cur ?: return@op; free(d, l); val p = d.parentOf(l.id)!!; val i = p.indexOf(l); p.removeAt(i); d.active = (p.getOrNull(i - 1) ?: p.getOrNull(i) ?: d.groupOf(l.id) ?: d.root.lastOrNull())?.id ?: 0; if (d.root.isEmpty()) { val n = d.newLayer(Kind.PAINT, "Camada 1"); d.root.add(n); d.active = n.id }; if (d.cur == null) d.active = d.root.last().id }
    fun dupLayer() = op("Duplicar camada") { d -> val l = d.cur ?: return@op; fun re(a: Layer): Layer { val c = a.copy(d.freshId()); c.children = a.children?.map { re(it) }?.toMutableList(); return c }; val c = re(l); c.name = l.name + " cópia"; val p = d.parentOf(l.id)!!; p.add(p.indexOf(l) + 1, c); d.active = c.id }
    fun toVector() = op("Pasta") { d -> val l = d.cur ?: return@op; val p = d.parentOf(l.id)!!; val i = p.indexOf(l); val g = d.newLayer(Kind.GROUP, d.uniqueName("Pasta")); p[i] = g; g.children!!.add(l) }

    /* ---------- área de transferência ---------- */
    fun copy(cut: Boolean) { work(true, { val l = doc.cur ?: return@work false; val t = if (l.kind == Kind.PAINT) l.px else Tiles(w, h).also { it.setFlat(doc.flattenLayer(l)) }; val s = if (cut && l.kind == Kind.PAINT) doc.snap("Recortar") else null; val f = Ops.lift(doc, t, s != null); val r = Ops.boundsOf(f, w, h); if (r.empty) return@work false; clip = Triple(Ops.cropPx(f, w, r), r.w, r.h); clipX = r.x0; clipY = r.y0; clipK = fine; if (s != null) { hist.push(s, doc); dirty = true; refresh() }; true }) { onMsg(if (it) (if (cut) "Recortado" else "Copiado") else "Nada para copiar") } }
    fun paste() { val c0 = clip; if (c0 == null) { onMsg("A área de transferência está vazia"); return }; op("Colar", true) { d -> val k = fine / clipK; val c = if (k == 1f) c0 else { val a = Fine.side(c0.second, k); val b = Fine.side(c0.third, k); Triple(Raster.resize(c0.first, c0.second, c0.third, a, b), a, b) }; val clipX = Math.round(clipX * k); val clipY = Math.round(clipY * k); val l = d.newLayer(Kind.PAINT, d.uniqueName("Colada")); val wr = Writer(l.px); val fits = clipX + c.second <= w && clipY + c.third <= h; val ox = if (fits) clipX else (w - c.second) / 2; val oy = if (fits) clipY else (h - c.third) / 2; for (y in 0 until c.third) for (x in 0 until c.second) { val v = c.first[y * c.second + x]; if (v != 0) wr.set(x + ox, y + oy, v) }; d.insertAbove(l) } }
    fun importImage(px: IntArray, iw: Int, ih: Int, name: String) = op("Importar imagem", true) { d -> var p = px; var a = iw; var b = ih; val k = minOf(fine, w / iw.toFloat(), h / ih.toFloat()); if (k != 1f) { a = maxOf(1, (iw * k).toInt()); b = maxOf(1, (ih * k).toInt()); p = Raster.resize(px, iw, ih, a, b) }; val l = d.newLayer(Kind.PAINT, name); val wr = Writer(l.px); for (y in 0 until b) for (x in 0 until a) { val v = p[y * a + x]; if (v != 0) wr.set(x + (w - a) / 2, y + (h - b) / 2, v) }; d.insertAbove(l) }

    /** Transforma a seleção (ou a camada) em ponta de pincel. */
    fun tipFromLayer(name: String, then: (Int) -> Unit) = work(true, { val l = doc.cur ?: throw IllegalStateException("sem camada"); val f = Ops.lift(doc, Tiles(w, h).also { it.setFlat(doc.flattenLayer(l)) }, false); val r = Ops.boundsOf(f, w, h); if (r.empty) throw IllegalStateException("a camada está vazia"); val s = maxOf(r.w, r.h); val sq = IntArray(s * s); for (y in 0 until r.h) for (x in 0 until r.w) { val c = f[(y + r.y0) * w + x + r.x0]; val a = c ushr 24; sq[(y + (s - r.h) / 2) * s + x + (s - r.w) / 2] = (a * (255 - lum(unpremul(c)) / 2) / 255) shl 24 }
        val t = Raster.resize(sq, s, s, 128, 128); var mx = 1; for (c in t) mx = maxOf(mx, c ushr 24); val b = ByteArray(16384) { ((t[it] ushr 24) * 255 / mx).toByte() }; val dir = File(x.filesDir, "tips"); dir.mkdirs(); File(dir, "%04d_%s.bin".format(dir.list()?.size ?: 0, name.replace(Regex("[^\\p{L}\\p{N} _-]"), ""))).writeBytes(b); Tips.addCustom(name, b) }, then)

    /* ---------- salvar ---------- */
    fun save(then: () -> Unit = {}) = work(false, {
        val t = File(file.path + ".tmp"); t.outputStream().use { Files.save(doc, it) }; if (!t.renameTo(file)) { file.delete(); t.renameTo(file) }
        val k = minOf(1f, 480f / maxOf(w, h)); val a = maxOf(1, (w * k).toInt()); val b = maxOf(1, (h * k).toInt()); val op0 = doc.paper; val f = doc.small(a, b); if (op0 == 0) for (i in f.indices) f[i] = over(-1, f[i]); File(file.path.removeSuffix(".nqm") + ".png").outputStream().buffered().use { Files.png(f, a, b, it) }
        File(file.path.removeSuffix(".nqm") + ".txt").writeText(title); dirty = false
    }) { then() }
    /** Guarda o estado atual num estudo: imagem final, e o projeto quando o desenho mora na galeria. Não muda o desenho nem o arquivo aberto. */
    fun keep(s: Study, ref: File?, then: () -> Unit) = work(true, { s.dir.mkdirs(); if (file.path != s.art.path) s.art.outputStream().use { Files.save(doc, it) }
        for ((f, m) in listOf(s.final to 2048f, s.thumb to 480f)) { val k = minOf(1f, m / maxOf(w, h)); val a = maxOf(1, (w * k).toInt()); val b = maxOf(1, (h * k).toInt()); val q = doc.small(a, b); for (i in q.indices) q[i] = over(-1, q[i]); f.outputStream().buffered().use { Files.png(q, a, b, it) } }
        if (ref != null && ref.path != s.ref.path) ref.copyTo(s.ref, true) }) { then() }
    fun close() { ex.shutdown() }
    companion object { var clip: Triple<IntArray, Int, Int>? = null; var clipX = 0; var clipY = 0; var clipK = 1f }
}
