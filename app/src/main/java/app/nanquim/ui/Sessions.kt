package app.nanquim.ui

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.view.*
import app.nanquim.engine.*
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.*

/** Imagens da pasta escolhida pela pessoa. Só leitura: nada é copiado, movido nem enviado. */
object Folder {
    class Img(val uri: String, val name: String)
    const val MAX = 5000
    fun list(x: Context, tree: Uri): List<Img> { val o = ArrayList<Img>(); val todo = ArrayDeque<String>(); todo.add(DocumentsContract.getTreeDocumentId(tree)); val seen = HashSet<String>(); val cols = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        while (todo.isNotEmpty() && o.size < MAX) { val d = todo.removeFirst(); if (!seen.add(d)) continue; x.contentResolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, d), cols, null, null, null)?.use { c -> while (c.moveToNext() && o.size < MAX) { val id = c.getString(0) ?: continue; val t = c.getString(1) ?: ""; if (t == DocumentsContract.Document.MIME_TYPE_DIR) todo.add(id) else if (t.startsWith("image/") && !t.contains("svg")) o.add(Img(DocumentsContract.buildDocumentUriUsingTree(tree, id).toString(), c.getString(2) ?: "Imagem")) } } }
        return o.sortedBy { it.name.lowercase() } }
}

/** Prepara e abre as poses. A próxima referência é lida enquanto a atual está sendo desenhada, para a troca não demorar. */
object PoseRun {
    private val io = Executors.newSingleThreadExecutor(); private val ui = Handler(Looper.getMainLooper())
    private fun stash(root: File, s: Session, i: Int) = File(root, "${s.id}-$i.prox")
    /** Lê a imagem da pose; se ela sumiu ou não abre, usa outra da mesma sessão. */
    private fun fetch(x: Context, root: File, s: Session, i: Int): Boolean { val f = stash(root, s, i); if (f.exists()) return true; val p = s.poses[i]
        for (u in (listOf(p.uri) + s.poses.map { it.uri }.distinct().shuffled()).distinct()) try { Refs.take(x, Uri.parse(u), f, p.flip); p.uri = u; return true } catch (e: Exception) { } catch (e: OutOfMemoryError) { }
        return false }
    fun ahead(x: Context, root: File, s: Session, i: Int) { if (i < s.poses.size) io.execute { fetch(x.applicationContext, root, s, i) } }
    /** Entrega a tela da pose atual, ou nada quando nenhuma imagem abre. Uma pose interrompida continua no mesmo desenho. */
    fun next(x: Context, root: File, s: Session, then: (Intent?) -> Unit) = io.execute { val app = x.applicationContext; var out: Intent? = null
        try { val l = s.studies(Studies.list(root)); l.filter { !it.open }.maxOfOrNull { it.pose + 1 }?.let { if (it > s.idx) { s.idx = it; s.save() } }
            var st = l.firstOrNull { it.open }; if (st == null && s.idx < s.poses.size && fetch(app, root, s, s.idx)) { val p = s.poses[s.idx]; st = Studies.create(root, Ex.POSES, System.currentTimeMillis()); val f = stash(root, s, s.idx); if (!f.renameTo(st.ref)) { f.copyTo(st.ref, true); f.delete() }
                st.refName = Import.name(app, Uri.parse(p.uri))?.substringBeforeLast('.') ?: "Pose ${s.idx + 1}"; st.title = "Pose ${s.idx + 1}"; st.more["sessao"] = s.id; st.more["ordem"] = "${s.idx}"; st.more["tempo"] = "${p.ms}"; st.more["w"] = "${s.w}"; st.more["h"] = "${s.h}"; if (p.flip) st.more["espelho"] = "1"; st.seal(); st.save(); s.save() }
            if (st != null) out = edit(app, st) } catch (e: java.io.IOException) { }
        ui.post { then(out) } }
    fun edit(x: Context, s: Study, plan: LongArray? = null) = Intent(x, EditorActivity::class.java).putExtra("file", s.art.path).putExtra("title", s.title).putExtra("study", s.dir.name).putExtra("w", s.more["w"]?.toIntOrNull() ?: 2048).putExtra("h", s.more["h"]?.toIntOrNull() ?: 2048).putExtra("plan", plan)
    /** Apaga imagens preparadas que não serão mais usadas. */
    fun clean(root: File, s: Session) = io.execute { root.listFiles { f -> f.name.startsWith(s.id + "-") && f.name.endsWith(".prox") }?.forEach { it.delete() } }
}

/** A referência inteira sobre a área de desenho, só no tempo de observar. */
class LookView(x: Context, private val b: Bitmap) : View(x) {
    private val p = Paint(Paint.FILTER_BITMAP_FLAG or 1); private val m = Matrix()
    init { contentDescription = "Observe a referência"; isClickable = true }
    override fun onDraw(c: Canvas) { c.drawColor(Th.p.mat); val t = dp(60); val k = minOf(width / b.width.toFloat(), (height - t) / b.height.toFloat()) * .97f; m.reset(); m.postScale(k, k); m.postTranslate((width - b.width * k) / 2, t + (height - t - b.height * k) / 2); c.drawBitmap(b, m, p) }
}
