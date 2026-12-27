package app.nanquim.engine

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.DeflaterOutputStream
import java.util.zip.Inflater
import java.util.zip.ZipInputStream
import kotlin.math.*

/** Leitor mínimo de banco SQLite, só para tabelas comuns. O .sut do Clip Studio é um banco desses. */
class Lite(private val b: ByteArray) {
    private fun u8(p: Int) = b[p].toInt() and 255; private fun u16(p: Int) = (u8(p) shl 8) or u8(p + 1); private fun u32(p: Int) = (u16(p) shl 16) or u16(p + 2)
    private val ps: Int; private val us: Int; private val cs: java.nio.charset.Charset
    init { if (b.size < 512 || String(b, 0, 15, Charsets.ISO_8859_1) != "SQLite format 3") throw IllegalArgumentException("o arquivo não é um pincel do Clip Studio"); ps = u16(16).let { if (it == 1) 65536 else it }; us = ps - u8(20); cs = when (u32(56)) { 2 -> Charsets.UTF_16LE; 3 -> Charsets.UTF_16BE; else -> Charsets.UTF_8 } }
    private class V(var v: Long, var p: Int)
    private fun vi(a: ByteArray, p0: Int): V { var r = 0L; var p = p0; for (i in 0..8) { val x = a[p++].toInt() and 255; if (i == 8) return V((r shl 8) or x.toLong(), p); r = (r shl 7) or (x and 127).toLong(); if (x < 128) break }; return V(r, p) }
    private fun rows(page: Int, deep: Int, f: (Long, ByteArray) -> Unit) {
        val o = (page - 1) * ps; if (page < 1 || o + ps > b.size || deep > 40) return; val h = if (page == 1) o + 100 else o; val n = u16(h + 3)
        if (u8(h) == 5) { for (i in 0 until n) rows(u32(o + u16(h + 12 + 2 * i)), deep + 1, f); rows(u32(h + 8), deep + 1, f) }
        else if (u8(h) == 13) for (i in 0 until n) { val a = vi(b, o + u16(h + 8 + 2 * i)); val id = vi(b, a.p); f(id.v, payload(b, id.p, a.v, ps, us) ?: continue) } }
    fun table(name: String): List<Map<String, Any?>> {
        var root = 0; var cols = listOf<String>(); var pk = -1
        rows(1, 0) { _, r -> val v = rec(r); if (v.getOrNull(0) == "table" && (v.getOrNull(1) as? String).equals(name, true)) { root = (v[3] as Number).toInt(); val c = split(v[4] as String); cols = c.map { it.trim().split(' ', '\t', '\n').first().trim('"', '[', ']', '`') }; pk = c.indexOfFirst { it.contains("INTEGER PRIMARY KEY", true) } } }
        val out = ArrayList<Map<String, Any?>>(); if (root > 0) rows(root, 0) { id, r -> val v = rec(r); val m = HashMap<String, Any?>(); for ((i, c) in cols.withIndex()) m[c] = if (i == pk) id else v.getOrNull(i); out.add(m) }; return out }
    private fun split(sql: String): List<String> { val s = sql.substring(sql.indexOf('(') + 1, sql.lastIndexOf(')')); val o = ArrayList<String>(); var d = 0; var a = 0; for ((i, c) in s.withIndex()) if (c == '(') d++ else if (c == ')') d-- else if (c == ',' && d == 0) { o.add(s.substring(a, i)); a = i + 1 }; o.add(s.substring(a)); return o }
    private fun rec(r: ByteArray): List<Any?> { val h = vi(r, 0); val ty = ArrayList<Long>(); var p = h.p; while (p < h.v) { val q = vi(r, p); ty.add(q.v); p = q.p }; var d = h.v.toInt()
        fun int(n: Int): Long { var x = r[d].toLong(); for (i in 1 until n) x = (x shl 8) or (r[d + i].toLong() and 255); d += n; return x }
        return ty.map { t -> when (t) { 0L -> null; 1L -> int(1); 2L -> int(2); 3L -> int(3); 4L -> int(4); 5L -> int(6); 6L -> int(8); 7L -> Double.fromBits(int(8)); 8L -> 0L; 9L -> 1L; else -> { val n = ((t - 12) / 2).toInt(); val a = r.copyOfRange(d, d + n); d += n; if (t % 2 == 0L) a else String(a, cs) } } } }
    companion object {
        /** Conteúdo de uma célula, seguindo as páginas de continuação. */
        fun payload(b: ByteArray, at: Int, size: Long, ps: Int, us: Int): ByteArray? { if (size < 0 || size > b.size) return null; val n = size.toInt(); val x = us - 35; val mn = (us - 12) * 32 / 255 - 23; val k = mn + (n - mn) % (us - 4); var l = if (n <= x) n else if (k <= x) k else mn
            if (at + l > b.size) return null; val o = ByteArray(n); System.arraycopy(b, at, o, 0, l); if (n == l) return o
            fun i(p: Int) = ((b[p].toInt() and 255) shl 24) or ((b[p + 1].toInt() and 255) shl 16) or ((b[p + 2].toInt() and 255) shl 8) or (b[p + 3].toInt() and 255)
            if (at + l + 4 > b.size) return null; var nx = i(at + l)
            while (l < n) { if (nx < 1 || nx > b.size / ps) return null; val e = (nx - 1) * ps; val c = minOf(us - 4, n - l); System.arraycopy(b, e + 4, o, l, c); l += c; nx = i(e) }
            return o }
    }
}

/** Imagem de ponta ou de papel: a = quanto pinta (0..255). */
class SutImg(val w: Int, val h: Int, val a: ByteArray, val color: Boolean = false)

/**
 * Pincéis .sut do Clip Studio Paint. O formato não tem documentação oficial; os campos seguem o que projetos abertos
 * (brush-bridge, Brush-Ferry) descobriram. Nada é decifrado: a parte cifrada do material é ignorada, e a imagem da ponta
 * fica depois dela, sem cifra.
 */
object Sut {
    class Result(val brushes: List<Brush>, val notes: List<String>)

    /** Lê um .sut (ou um .zip com vários), grava pontas e texturas em dir e devolve os pincéis prontos. */
    fun import(data: ByteArray, dir: File, png: (ByteArray) -> SutImg?): Result {
        val out = ArrayList<Brush>(); val notes = LinkedHashSet<String>(); var bad: Exception? = null
        fun one(d: ByteArray) { try { read(d, dir, png, out, notes) } catch (e: Exception) { bad = e } }
        if (data.size > 4 && data[0] == 'P'.code.toByte() && data[1] == 'K'.code.toByte()) ZipInputStream(ByteArrayInputStream(data)).use { z -> while (true) { val e = z.nextEntry ?: break; val n = e.name.lowercase(); if (!e.isDirectory && (n.endsWith(".sut") || n.endsWith(".sutg"))) one(z.readBytes()) }; if (out.isEmpty() && bad == null) throw IllegalArgumentException("não há pincel .sut dentro desse .zip") } else one(data)
        if (out.isEmpty()) throw IllegalArgumentException(bad?.let { if (it is IllegalArgumentException) it.message else "o arquivo está incompleto ou é de uma versão desconhecida" } ?: "não há pincel nesse arquivo")
        if (bad != null) notes.add("Um dos arquivos não pôde ser lido")
        return Result(out, notes.toList()) }

    private fun read(d: ByteArray, dir: File, png: (ByteArray) -> SutImg?, out: MutableList<Brush>, notes: MutableSet<String>) {
        val db = Lite(d); val vars = db.table("Variant").associateBy { (it["VariantID"] as? Number)?.toLong() ?: -1L }; val mats = Mats(db.table("MaterialFile"), png)
        val h = java.security.MessageDigest.getInstance("SHA-1").digest(d).take(5).joinToString("") { "%02x".format(it) }; dir.mkdirs(); var i = 0
        for (n in db.table("Node")) { val id = (n["NodeVariantID"] as? Number)?.toLong() ?: continue; val v = vars[id] ?: continue; if (v["BrushSize"] !is Number) continue
            val name = ((n["NodeName"] as? String)?.trim().orEmpty()).replace(Regex("[;=\\n\\t]"), " ").ifBlank { "Pincel importado" }
            out.add(Conv(v, n, mats, dir, "sut-$h-${i++}", name, notes).brush()) } }

    /* ---------- imagens ---------- */
    private class Mat(val path: String, val uuid: String, val paper: Boolean, val img: () -> SutImg?)
    private class Mats(rows: List<Map<String, Any?>>, png: (ByteArray) -> SutImg?) {
        private val used = HashSet<Mat>()
        val l = rows.mapNotNull { r -> val f = tar(r["FileData"] as? ByteArray ?: return@mapNotNull null); val x = f.entries.firstOrNull { it.key.endsWith("layerData.xml") }?.value?.let { String(it) } ?: ""
            Mat((r["OriginalPath"] as? String).orEmpty(), Regex("uuid=\"([^\"]+)\"").find(x)?.groupValues?.get(1).orEmpty(), "PaperTexture" in x) { f.entries.firstOrNull { it.key.endsWith(".layer") }?.let { layer(it.value) } ?: f.entries.firstOrNull { it.key.endsWith("thumbnail.png") }?.let { png(it.value) } } }
        private val cache = HashMap<Mat, SutImg?>()
        /** Pelo caminho; em arquivos antigos, sem caminho, pela ordem e pelo tipo. */
        fun get(ref: String, paper: Boolean): SutImg? { val id = ref.split(':').firstOrNull { it.count { c -> c == '-' } == 4 }
            val m = l.firstOrNull { it.path.isNotEmpty() && it.path == ref } ?: id?.let { l.firstOrNull { m -> m.path.contains(id) || m.uuid == id } } ?: l.firstOrNull { it.path.isEmpty() && it.paper == paper && it !in used } ?: return null
            used.add(m); return cache.getOrPut(m) { try { m.img() } catch (e: Exception) { null } } }
    }
    private fun tar(b: ByteArray): Map<String, ByteArray> { val o = LinkedHashMap<String, ByteArray>(); var p = 0
        while (p + 512 <= b.size) { val name = String(b, p, 100).substringBefore('\u0000'); if (name.isEmpty()) break; val n = String(b, p + 124, 12).trim('\u0000', ' ').toIntOrNull(8) ?: break; if (n < 0 || p + 512 + n > b.size) break; val t = b[p + 156].toInt().toChar(); if (t == '0' || t == '\u0000') o[name] = b.copyOfRange(p + 512, p + 512 + n); p += 512 + (n + 511) / 512 * 512 }
        return o }
    private val BEGIN = "BlockDataBeginChunk".toByteArray(Charsets.UTF_16BE); private val PARAM = "Parameter".toByteArray(Charsets.UTF_16BE)
    private fun find(a: ByteArray, k: ByteArray, from: Int): Int { var i = from; while (i <= a.size - k.size) { var j = 0; while (j < k.size && a[i + j] == k[j]) j++; if (j == k.size) return i; i++ }; return -1 }
    private fun be(a: ByteArray, p: Int) = ((a[p].toInt() and 255) shl 24) or ((a[p + 1].toInt() and 255) shl 16) or ((a[p + 2].toInt() and 255) shl 8) or (a[p + 3].toInt() and 255)
    /** Imagem em tamanho original dentro do material (.layer). Os blocos cifrados viram zeros e nunca são lidos. */
    fun layer(d: ByteArray): SutImg? {
        if (d.size < 24 || String(d, 1, 3, Charsets.ISO_8859_1) != "C2F") return null; val db = ByteArrayOutputStream(d.size); var p = 8
        while (p + 8 <= d.size) { val n = Integer.reverseBytes(be(d, p)); if (n < 0 || p + 8 + n > d.size) break; if (d[p + 4] == 'd'.code.toByte() && n >= 2) { if (d[p + 8].toInt() != 0) db.write(ByteArray(maxOf(0, n - 10))) else db.write(d, p + 10, n - 2) }; p += 12 + n }
        val b = db.toByteArray(); var best: SutImg? = null
        for (ps in intArrayOf(4096, 1024, 2048, 8192, 16384, 512, 32768)) { for (pg in 0 until b.size / ps) { val o = pg * ps; if (b[o].toInt() != 13) continue; val nc = ((b[o + 3].toInt() and 255) shl 8) or (b[o + 4].toInt() and 255); if (nc > ps / 6) continue
                for (i in 0 until nc) { val z = ((b[o + 8 + 2 * i].toInt() and 255) shl 8) or (b[o + 9 + 2 * i].toInt() and 255); if (z < 8 || z > ps - 4) continue; var q = o + z; var size = 0L; while (q < b.size) { val x = b[q++].toInt() and 255; size = (size shl 7) or (x and 127).toLong(); if (x < 128) break }; if (size < 200 || size > b.size) continue; while (q < b.size && b[q++] < 0) { }
                    val r = Lite.payload(b, q, size, ps, ps) ?: continue; try { pixels(r)?.let { if (best == null || it.w * it.h > best!!.w * best!!.h) best = it } } catch (e: Exception) { } } }
            if (best != null) return best }
        return null }
    private fun pixels(r: ByteArray): SutImg? { var s = find(r, BEGIN, 0); if (s < 0) return null; val at = find(r, PARAM, 0); if (at < 0) return null; val q = at + PARAM.size; val w = be(r, q); val h = be(r, q + 4); val bx = be(r, q + 8); if (w !in 1..20000 || h !in 1..20000 || bx < 1) return null
        val a = ByteArray(w * h); var any = false; var col = false
        while (s >= 0) { s += BEGIN.size; val i = be(r, s); val raw = be(r, s + 4); val tw = be(r, s + 8); val th = be(r, s + 12)
            if (be(r, s + 16) != 0) { val n = Integer.reverseBytes(be(r, s + 24)); val t = ByteArray(raw); val z = Inflater(); z.setInput(r, s + 28, n); var k = 0; while (k < raw) { val c = z.inflate(t, k, raw - k); if (c <= 0) break; k += c }; z.end(); val N = tw * th; val ch = raw / N
                for (y in 0 until th) { val yy = i / bx * th + y; if (yy >= h) break; for (x in 0 until tw) { val xx = i % bx * tw + x; if (xx >= w) break; val j = y * tw + x; val al = t[j].toInt() and 255; if (al == 0) continue
                    val v = if (ch < 4) al else { val c = N + j * 4; val b0 = t[c].toInt() and 255; val g0 = t[c + 1].toInt() and 255; val r0 = t[c + 2].toInt() and 255; if (maxOf(b0, g0, r0) - minOf(b0, g0, r0) > 24) col = true; ink(al, r0, g0, b0) }; a[yy * w + xx] = v.toByte(); if (v > 0) any = true } } }
            s = find(r, BEGIN, s) }
        return if (any) SutImg(w, h, a, col) else null }
    /** Preto pinta com a cor principal; branco é a cor secundária e não pinta. */
    fun ink(al: Int, r: Int, g: Int, b: Int) = al * (255 - (r * 77 + g * 150 + b * 29 shr 8)) / 255

    /* ---------- ajustes ---------- */
    private class Eff(val on: Int, val min: IntArray, val max: Int, val pc: List<FloatArray>, val tc: List<FloatArray>)
    private fun eff(x: Any?): Eff? { val b = x as? ByteArray ?: return null; if (b.size < 40) return null; val h = be(b, 0); if (h !in 40..b.size) return null
        fun cv(o: Int, n: Int): List<FloatArray> { if (n < 12 || o + n > b.size) return listOf(); val c = be(b, o + 4); val st = be(b, o + 8); if (st < 16 || c !in 0..64 || o + 12 + c * st > b.size) return listOf(); fun dd(p: Int) = Double.fromBits((be(b, p).toLong() shl 32) or (be(b, p + 4).toLong() and 0xffffffffL)).toFloat()
 return List(c) { floatArrayOf(dd(o + 12 + it * st), dd(o + 20 + it * st)) } }
        val a = be(b, 32); return Eff(be(b, 8), IntArray(4) { be(b, 12 + 4 * it) }, if (h >= 44) be(b, 40) else 100, cv(h, a), cv(h + maxOf(0, a), be(b, 36))) }
    private fun n(x: Float) = "%.4f".format(java.util.Locale.ROOT, x)
    private fun curve(p: List<FloatArray>, lo: Float, hi: Float, div: Float): String { val q = p.filter { it.all { v -> v.isFinite() } }.map { floatArrayOf(it[0].coerceIn(0f, 1f), it[1].coerceIn(0f, 1f)) }.sortedBy { it[0] }; val o = ArrayList<FloatArray>(); for (c in q) if (o.isEmpty() || c[0] - o.last()[0] > .002f) o.add(c)
        return (if (o.size < 2) listOf(floatArrayOf(0f, 0f), floatArrayOf(1f, 1f)) else o).joinToString(" ") { n(it[0]) + "," + n((lo + (hi - lo) * it[1]) / div) } }
    /** Vira uma opção do motor: valor × (mínimo + resto × curva) de cada entrada ligada. */
    private fun opt(e: Eff?, v: Float): String { if (e == null || e.on and 0xf0 == 0) return "${n(v)},0:"; val s = ArrayList<String>(); var k = 1f; fun lo(i: Int) = (e.min[i] / 100f).coerceIn(0f, 1f)
        if (e.on and 0x10 != 0) s.add("pressure@" + curve(e.pc, lo(0), 1f, 1f) + "~30~0~0~0")
        if (e.on and 0x20 != 0) { k = maxOf(1f, e.max / 100f); s.add("declination@" + curve(e.tc, (e.min[1] / 100f).coerceIn(0f, k), k, k) + "~30~0~0~0") }
        if (e.on and 0x40 != 0) s.add("speed@0,${n(lo(2))} 1,1~30~0~0~0"); if (e.on and 0x80 != 0) s.add("rand@0,${n(lo(3))} 1,1~30~0~0~0")
        return "${n(v * k)},0:" + s.joinToString("+") }

    private val PX = floatArrayOf(1f, 350 / 2.54f, 350 / 25.4f, 350f, 350 / 72f)
    private val MODES = arrayOf(Mode.NORMAL, Mode.DARKEN, Mode.MULTIPLY, Mode.BURN, Mode.LINEAR_BURN, Mode.SUBTRACT, Mode.LIGHTEN, Mode.SCREEN, Mode.DODGE, Mode.GLOW_DODGE, Mode.ADD, Mode.ADD_GLOW, Mode.OVERLAY, Mode.SOFT, Mode.HARD, Mode.DIFF, Mode.VIVID, Mode.LINEAR, Mode.PIN, Mode.HARDMIX, Mode.EXCLUSION, Mode.DARKER, Mode.LIGHTER, Mode.DIVIDE, Mode.HUE, Mode.SAT, Mode.COLOR)

    private class Conv(val v: Map<String, Any?>, val node: Map<String, Any?>, val mats: Mats, val dir: File, val key: String, val name: String, val notes: MutableSet<String>) {
        private val o = LinkedHashMap<String, String>()
        private fun f(k: String, d: Float = 0f) = (v[k] as? Number)?.toFloat() ?: d
        private fun i(k: String, d: Int = 0) = (v[k] as? Number)?.toInt() ?: d
        private fun px(k: String, u: String, d: Float = 0f) = f(k, d) * PX.getOrElse(i(u)) { 1f }
        private fun refs(k: String): List<String> { val b = v[k] as? ByteArray ?: return listOf(); val r = ArrayList<String>(); try { var p = be(b, 0); repeat(be(b, 4).coerceIn(0, 255)) { val s = be(b, p); val n = be(b, p + 4); r.add(String(b, p + 8, n, Charsets.UTF_16LE).trim('\u0000')); if (s <= 0) return r; p += s } } catch (e: IndexOutOfBoundsException) { }; return r }
        private fun file(n: String, w: (DataOutputStream) -> Unit) = DataOutputStream(DeflaterOutputStream(File(dir, n).outputStream().buffered())).use(w)
        private fun small(m: SutImg, max: Int): SutImg { var c = m; while (maxOf(c.w, c.h) > max) { val w = (c.w + 1) / 2; val h = (c.h + 1) / 2; val s = c; c = SutImg(w, h, ByteArray(w * h) { k -> val x = k % w * 2; val y = k / w * 2; val x1 = minOf(s.w - 1, x + 1); val y1 = minOf(s.h - 1, y + 1); fun g(a: Int, b: Int) = s.a[b * s.w + a].toInt() and 255
((g(x, y) + g(x1, y) + g(x, y1) + g(x1, y1) + 2) / 4).toByte() }, s.color) }; return c }
        private fun turned(m: SutImg) = SutImg(m.h, m.w, ByteArray(m.a.size) { k -> val x = k % m.h; val y = k / m.h; m.a[(m.h - 1 - x) * m.w + y] }, m.color)

        /** Uma metade do pincel: a principal (a = "Brush", pre = "") ou a dupla (a = "Dual", pre = "M."). Devolve o diâmetro. */
        private fun half(a: String, pre: String, size: Float): Float {
            fun put(k: String, s: String) { o[pre + k] = s }; fun oe(k: String) = eff(v[a + k])
 val spray = i(a + "UseSpray") == 1
            val part = if (!spray) size else (if (i(a + "SpraySizeSyncBrushSize") == 1) size * f(a + "SpraySize", 100f) / 100 else px(a + "SpraySize", a + "SpraySizeUnit", size)).coerceAtLeast(.5f)
            val vert = i(a + "VerticalThicknes") == 1; val thin = (f(a + "Thickness", 100f) / 100).coerceIn(.01f, 1f)
            val rf = if (i(a + "UsePatternImage") == 1) refs(a + "PatternImageArray") else listOf(); val im = rf.mapNotNull { mats.get(it, false) }.take(255); if (im.size < rf.size) notes.add("Uma ponta não veio dentro do arquivo e virou redonda"); if (im.any { it.color }) notes.add("Ponta colorida passa a pintar com a cor escolhida")
            if (im.isNotEmpty()) { val fr = im.map { small(it, if (im.size > 8) 512 else 1024) }.map { if (vert) turned(it) else it }; val nm = key + (if (pre.isEmpty()) "" else "m"); file("$nm.tip") { d -> d.writeByte(0); d.writeByte(fr.size); d.writeByte(1); d.writeByte(fr.size); d.writeByte(if (fr.size == 1) 0 else if (i(a + "PatternOrderType") == 3) 3 else 1); for (x in fr) { d.writeShort(x.w); d.writeShort(x.h); d.write(x.a) } }
                put("file", nm); put("scale", "%.6f".format(java.util.Locale.ROOT, part / maxOf(fr[0].w, fr[0].h))) }
            else { val hd = (f(a + "Hardness", 100f) / 100).coerceIn(0f, 1f); put("auto", "circle,gauss,${n(part)},1,${n(hd)},${n(hd)},2"); put("aa", "1") }
            if (i(a + "PatternReverseHorizontal") > 0) { put("mh", "1"); put("O.Mirror", if (i(a + "PatternReverseHorizontal") > 1) "1,0:rand@~30~0~0~0" else "1,0:") }; if (i(a + "PatternReverseVertical") > 0) { put("mv", "1"); put("O.Mirror", if (i(a + "PatternReverseVertical") > 1) "1,0:rand@~30~0~0~0" else "1,0:") }
            put("O.Size", opt(oe("SizeEffector"), 1f)); put("smax", "10"); put("O.Flow", opt(oe("FlowEffector"), if (pre.isEmpty()) 1f else f(a + "Flow", 100f) / 100)); put("O.Opacity", if (pre.isEmpty()) opt(oe("OpacityEffector"), 1f) else "1,0:")
            val te = oe("ThicknessEffector"); if (thin < 1 || te != null && te.on and 0xf0 != 0) put("O.Ratio", opt(te, thin))
            // giro: direção da linha, caneta, pressão e sorteio
            var fl = i(a + "RotationEffector", 1); var rnd = f(a + "RotationRandomScale", 100f) / 100; var an = f(a + "Rotation"); if (spray) { val s = i(a + "RotationEffectorInSpray", 1); fl = (fl and 2) or s; rnd = f(a + "RotationRandomInSpray", 100f) / 100; an = f(a + "RotationInSpray") }
            val rib = i(a + "Ribbon") == 1 && !spray; if (rib) { fl = 2; an = 0f; notes.add("Fita é repetida ao longo do traço, sem entortar a imagem") }
            put("ang", n((an + (if (vert) 90 else 0)) * PI.toFloat() / 180)); val rs = ArrayList<String>(); if (fl and 2 != 0) rs.add("drawingangle"); if (fl and 0x20 != 0) rs.add("ascension"); if (fl and 0x10 != 0) rs.add("pressure"); if (fl and 0x80 != 0) rs.add("fuzzy"); if (rs.isNotEmpty()) put("O.Rotation", n(if (fl and 0x80 != 0) rnd else 1f) + ",0:" + rs.joinToString("+") { "$it@~30~0~0~0" })
            // intervalo em relação ao tamanho; o automático do Clip Studio vira um valor parecido
            val au = i(a + "AutoIntervalType"); val sp = if (rib) .97f else if (au in 1..3) floatArrayOf(.05f, .1f, .25f)[au - 1] * maxOf(.3f, thin) else f(a + "Interval", 10f) / 100; put("sp", n(sp.coerceIn(.01f, 5f))); val se = oe("IntervalEffector"); if (se != null && se.on and 0xf0 != 0) put("O.Spacing", opt(se, 1f)); if (i(a + "AdjustFlowByInterval") == 1) put("adj", "1")
            put("dia", n(size)); if (spray) { put("cnt", n(f(a + "SprayDensity", 1f).coerceIn(1f, 200f))); put("O.Count", opt(oe("SprayDensityEffector"), 1f)); put("O.Part", opt(oe("SpraySizeEffector"), 1f)); if (i(a + "SpraySizeSyncBrushSize") == 1) put("psync", "1"); put("bias", n(f(a + "SprayBias") / 100)) }
            if (i(a + "BlendPatternByDarken") == 1 || i(a + "BlendPatternByDarken2") == 1) put("mx", "1"); return size }
        private fun tex(a: String): Boolean { val r = refs(a + "Image").firstOrNull() ?: return false; val m = mats.get(r, true) ?: run { notes.add("Uma textura não veio dentro do arquivo"); return false }; val t = small(m, 2048); val nm = key + "t"; file("$nm.pat") { d -> d.writeShort(t.w); d.writeShort(t.h); d.write(ByteArray(t.a.size) { (255 - (t.a[it].toInt() and 255)).toByte() }) }
            val sc = (f(a + "Scale2", f(a + "Scale", 100f)) / 100 * m.w / t.w).coerceIn(.02f, minOf(8f, 3000f / maxOf(t.w, t.h)).coerceAtLeast(.02f)); val c = f(a + "Contrast") / 100; o["tex"] = nm; o["tx"] = "${n(sc)},${n(-f(a + "Brightness") / 100)},${n(if (c >= 0) 1 + c * 3 else 1 + c)},${if (i(a + "ReverseDensity") == 1) 1 else 0},0,0,255,${if (i(a + "CompositeMode") == 1) 1 else 0},0,0,0,0"
            if (i(a + "CompositeMode") > 1) notes.add("O modo de mesclagem da textura foi trocado por Multiplicar"); o["txr"] = n(f(a + "Rotate")); if (i(a + "ForPlot") != 1) o["txs"] = "1"; o["O.TS"] = opt(eff(v[a + "DensityEffector"]), f(a + "Density", 100f) / 100); return true }

        fun brush(): Brush {
            val size = px("BrushSize", "BrushSizeUnit", 20f).coerceIn(1f, 1000f); val cm = i("CompositeMode"); val erase = cm == 27 || (node["NodeInputOp"] as? Number)?.toInt() == 12
            o["sut"] = "1"; half("Brush", "", size); tex("Texture"); o["wash"] = "1"; o["x.OpacityValue"] = n(f("Opacity", 100f) / 100); o["x.FlowValue"] = n(f("BrushFlow", 100f) / 100); if (erase) o["comp"] = "erase"
            val am = f("BrushMixColor", 100f) / 100; val den = f("BrushMixAlpha", 100f) / 100; val dual = i("UseDualBrush") == 1; val mix = i("BrushUseWaterColor") == 1 && !erase && !(am > .97f && den > .97f) && !(dual && am > .7f)
            o["op"] = if (mix) "colorsmudge" else "paintbrush"
            if (mix) { o["mix"] = "${n(am)},${n(den)},${n((f("BrushMixColorExtension") / 100).coerceIn(0f, 1f))}"; o["O.MA"] = opt(eff(v["BrushMixColorEffector"]), am); o["O.MD"] = opt(eff(v["BrushMixAlphaEffector"]), den) }
            if (dual) if (mix) notes.add("Pincel duplo junto com mistura de cor: ficou só a mistura") else { val ds = (if (i("SyncDualBrushSize") == 1) size * f("DualSize", 100f) / 100 else px("DualSize", "DualSizeUnit", size)).coerceAtLeast(1f); half("Dual", "M.", ds); o["mk"] = when (i("DualBrushCompositeMode")) { 1 -> "darken"; 3 -> "burn"; 4 -> "linear_burn"; 5 -> "subtract"; 8, 9 -> "dodge"; 10, 11 -> "linear_dodge"; 12 -> "overlay"; else -> "multiply" } + "," + n(ds / size) }
            // variação de cor por carimbo e por traço
            if (i("BrushChangePatternColor") == 1) { val c = arrayOf("BrushHueChange" to 180f, "BrushSaturationChange" to 100f, "BrushValueChange" to 100f, "BrushSubColor" to 100f); val e = c.map { eff(v[it.first + "Effector"]) }; val a = c.map { (f(it.first) / it.second).coerceIn(-1f, 1f) }
                if (a.any { it != 0f }) { o["jc"] = a.joinToString(",") { n(it) } + "," + e.joinToString(",") { if (it != null && it.on and 0x80 != 0) n(it.min[3] / 100f) else "2" }; for ((k, x) in e.withIndex()) if (x != null && x.on and 0x70 != 0) o["O.J$k"] = opt(Eff(x.on and 0x70, x.min, 100, x.pc, x.tc), 1f) } }
            if (i("BrushChangeStrokeColor") == 1) o["js"] = listOf(f("BrushStrokeHueChange") / 180, f("BrushStrokeSaturationChange") / 100, f("BrushStrokeValueChange") / 100, f("BrushStrokeSubColor") / 100).joinToString(",") { n(it) }
            if (i("AntiAlias", 1) == 0) o["thr"] = "1"
            File(dir, "$key.txt").writeText(o.entries.joinToString("\t") { "${it.key}=${it.value}" }); val p = Kr.user(key) ?: throw IllegalStateException("pincel vazio")
            val b = Brush(name, "Importados"); b.kr = key; b.eng = Eng.KRITA; b[P.SIZE] = size; b[P.SPACING] = Presets.krSpacing(p); b[P.OPACITY] = f("Opacity", 100f); b[P.FLOW] = f("BrushFlow", 100f); b.erase = erase; b.mode = if (erase) Mode.NORMAL else MODES.getOrElse(cm) { Mode.NORMAL }
            if (i("BrushUseRevision") == 1) b[P.STAB] = f("BrushRevision"); b[P.STAB] = maxOf(b[P.STAB], f("Stickness"))
            val pc = i("BrushInOutType") == 1; if (i("BrushUseIn") == 1) b[P.TIN] = if (pc) size * f("BrushInLength") / 100 * 4 else px("BrushInLength", "BrushInLengthUnit"); if (i("BrushUseOut") == 1) b[P.TOUT] = if (pc) size * f("BrushOutLength") / 100 * 4 else px("BrushOutLength", "BrushOutLengthUnit")
            if (i("BrushUseWaterEdge") == 1 && !mix) b[P.EDGE] = (f("BrushWaterEdgeAlphaPower", 20f) + f("BrushWaterEdgeValuePower")).coerceIn(0f, 100f); return b }
    }
}
