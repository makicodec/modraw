package app.nanquim.engine

import java.io.*
import java.util.zip.*

object Files {
    /* ---------- projeto .nqm ---------- */
    fun save(d: Doc, out: OutputStream) {
        val o = DataOutputStream(BufferedOutputStream(FastGzip(out), 1 shl 16))
        o.writeInt(0x4e514d31); o.writeInt(3); o.writeInt(d.w); o.writeInt(d.h); o.writeInt(d.active); o.writeInt(d.fps); o.writeInt(d.dpi); o.writeInt(d.paper); o.writeInt(d.frame)
        o.writeInt(d.root.size); for (l in d.root) wl(o, l); o.finish2()
    }
    private fun DataOutputStream.finish2() { flush(); close() }
    private fun wt(o: DataOutputStream, t: Tiles) {
        val b = ByteArray(TN * 4)
        for (a in t.t) { if (a == null) { o.writeByte(0); continue }; o.writeByte(1); var i = 0; for (c in a) { b[i] = (c ushr 24).toByte(); b[i + TN] = (c shr 16).toByte(); b[i + 2 * TN] = (c shr 8).toByte(); b[i + 3 * TN] = c.toByte(); i++ }; o.write(b) }
    }
    /** Camadas duplicadas dividem os mesmos blocos na memória. "seen" refaz isso ao abrir; sem ele, um desenho que cabia aberto não caberia ao reabrir. */
    private fun rt(i: DataInputStream, w: Int, h: Int, seen: HashMap<Long, IntArray>): Tiles { val t = Tiles(w, h); val b = ByteArray(TN * 4); for (k in t.t.indices) if (i.readByte().toInt() == 1) { i.readFully(b); val a = Flat.of(IntArray(TN) { ((b[it].toInt() and 255) shl 24) or ((b[it + TN].toInt() and 255) shl 16) or ((b[it + 2 * TN].toInt() and 255) shl 8) or (b[it + 3 * TN].toInt() and 255) }); if (a != null) { val o = seen.getOrPut(CRC32().apply { update(b) }.value) { a }; t.t[k] = if (o.contentEquals(a)) o else a } }; return t }
    private fun wl(o: DataOutputStream, l: Layer) {
        o.writeInt(l.id); o.writeUTF(l.kind.name); o.writeUTF(l.name)
        for (f in listOf(l.maskOn, l.visible, l.clip, l.lockAlpha, l.locked, l.reference, l.draft, l.tint, l.open, l.anim, l.through)) o.writeBoolean(f)
        o.writeUTF(l.mode.name); for (v in listOf(l.opacity, l.tag, l.tintA, l.tintB, l.tone, l.toneAngle, l.toneShape, l.border, l.borderColor, l.fill)) o.writeInt(v)
        o.writeUTF(l.adj.name); o.writeInt(l.adjP.size); l.adjP.forEach { o.writeInt(it) }
        wt(o, l.px); o.writeBoolean(l.mask != null); l.mask?.let { wt(o, it) }
        o.writeInt(l.strokes.size); for (s in l.strokes) { o.writeUTF(s.brush.encode()); o.writeInt(s.color); o.writeLong(s.seed); o.writeFloat(s.width); o.writeInt(s.pts.size); s.pts.forEach { o.writeFloat(it) } }
        val c = l.children; o.writeInt(c?.size ?: -1); c?.forEach { wl(o, it) }
    }
    fun load(inp: InputStream): Doc {
        val i = DataInputStream(BufferedInputStream(GZIPInputStream(inp, 1 shl 16)))
        if (i.readInt() != 0x4e514d31) throw IOException("Não é um projeto Modraw"); if (i.readInt() > 3) throw IOException("Projeto criado por uma versão mais nova")
        val w = i.readInt(); val h = i.readInt(); if (w !in 1..20000 || h !in 1..20000) throw IOException("Tamanho inválido")
        val d = Doc(w, h); val act = i.readInt(); d.fps = i.readInt(); d.dpi = i.readInt(); d.paper = i.readInt(); d.frame = i.readInt()
        val seen = HashMap<Long, IntArray>(); repeat(i.readInt()) { d.root.add(rl(i, w, h, seen)) }; d.active = act
        d.restore(d.snap("")); i.close(); return d
    }
    private fun rl(i: DataInputStream, w: Int, h: Int, seen: HashMap<Long, IntArray>): Layer {
        val l = Layer(i.readInt(), Kind.valueOf(i.readUTF()), i.readUTF(), 1, 1)
        l.maskOn = i.readBoolean(); l.visible = i.readBoolean(); l.clip = i.readBoolean(); l.lockAlpha = i.readBoolean(); l.locked = i.readBoolean(); l.reference = i.readBoolean(); l.draft = i.readBoolean(); l.tint = i.readBoolean(); l.open = i.readBoolean(); l.anim = i.readBoolean(); l.through = i.readBoolean()
        l.mode = Mode.valueOf(i.readUTF()); l.opacity = i.readInt(); l.tag = i.readInt(); l.tintA = i.readInt(); l.tintB = i.readInt(); l.tone = i.readInt(); l.toneAngle = i.readInt(); l.toneShape = i.readInt(); l.border = i.readInt(); l.borderColor = i.readInt(); l.fill = i.readInt()
        l.adj = Adjust.valueOf(i.readUTF()); l.adjP = IntArray(i.readInt()) { _ -> i.readInt() }
        l.px = rt(i, w, h, seen); if (i.readBoolean()) l.mask = rt(i, w, h, seen)
        l.strokes = List(i.readInt()) { val b = Brush.decode(i.readUTF()); val c = i.readInt(); val s = i.readLong(); val wd = i.readFloat(); VStroke(FloatArray(i.readInt()) { i.readFloat() }, b, c, s, wd) }
        val n = i.readInt(); if (n >= 0) l.children = MutableList(n) { rl(i, w, h, seen) }
        return l
    }

    /* ---------- PNG ---------- */
    fun png(px: IntArray, w: Int, h: Int, out: OutputStream, dpi: Int = 0) {
        val o = DataOutputStream(out); o.write(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10))
        fun chunk(t: String, b: ByteArray, n: Int = b.size) { o.writeInt(n); val tb = t.toByteArray(); o.write(tb); o.write(b, 0, n); val c = CRC32(); c.update(tb); c.update(b, 0, n); o.writeInt(c.value.toInt()) }
        fun b(f: (DataOutputStream) -> Unit) = ByteArrayOutputStream().also { f(DataOutputStream(it)) }.toByteArray()
        chunk("IHDR", b { it.writeInt(w); it.writeInt(h); it.write(byteArrayOf(8, 6, 0, 0, 0)) }); chunk("sRGB", byteArrayOf(0))
        if (dpi > 0) chunk("pHYs", b { val m = (dpi / .0254).toInt(); it.writeInt(m); it.writeInt(m); it.writeByte(1) })
        val z = ByteArrayOutputStream(); DeflaterOutputStream(z, Deflater(6), 1 shl 16).use { d -> val r = ByteArray(w * 4 + 1); val prev = ByteArray(w * 4); val cur = ByteArray(w * 4)
            for (y in 0 until h) { for (x in 0 until w) { val c = unpremul(px[y * w + x]); cur[x * 4] = (c shr 16).toByte(); cur[x * 4 + 1] = (c shr 8).toByte(); cur[x * 4 + 2] = c.toByte(); cur[x * 4 + 3] = (c ushr 24).toByte() }; r[0] = 2; for (k in cur.indices) r[k + 1] = (cur[k] - prev[k]).toByte(); d.write(r); System.arraycopy(cur, 0, prev, 0, cur.size) } }
        chunk("IDAT", z.toByteArray()); chunk("IEND", ByteArray(0)); o.flush()
    }

    /* ---------- PSD ---------- */
    private fun packBits(s: ByteArray, off: Int, n: Int, o: ByteArrayOutputStream) {
        var i = 0
        while (i < n) { var r = 1; while (i + r < n && r < 128 && s[off + i + r] == s[off + i]) r++
            if (r >= 3) { o.write(1 - r); o.write(s[off + i].toInt()); i += r } else { val a = i; while (i < n && i - a < 128 && !(i + 2 < n && s[off + i] == s[off + i + 1] && s[off + i] == s[off + i + 2])) i++; o.write(i - a - 1); o.write(s, off + a, i - a) } }
    }
    private fun rle(p: ByteArray, w: Int, h: Int): Pair<ShortArray, ByteArray> { val o = ByteArrayOutputStream(); val c = ShortArray(h); for (y in 0 until h) { val a = o.size(); packBits(p, y * w, w, o); c[y] = (o.size() - a).toShort() }; return c to o.toByteArray() }
    private class PL(val name: String, val r: IRect, val ch: List<Pair<Int, ByteArray>>, val op: Int, val mode: String, val clip: Boolean, val vis: Boolean, val lockA: Boolean, val sect: Int, val mr: IRect?)

    fun psd(d: Doc, out: OutputStream) {
        val o = DataOutputStream(BufferedOutputStream(out)); val w = d.w; val h = d.h
        o.writeBytes("8BPS"); o.writeShort(1); o.write(ByteArray(6)); o.writeShort(4); o.writeInt(h); o.writeInt(w); o.writeShort(8); o.writeShort(3); o.writeInt(0)
        val res = ByteArrayOutputStream(); DataOutputStream(res).apply { writeBytes("8BIM"); writeShort(1005); writeShort(0); writeInt(16); repeat(2) { writeInt(d.dpi shl 16); writeShort(1); writeShort(1) } }
        o.writeInt(res.size()); res.writeTo(o)
        fun planes(f: IntArray, r: IRect): List<Pair<Int, ByteArray>> { val n = r.w * r.h; val a = Array(4) { ByteArray(n) }; for (y in 0 until r.h) for (x in 0 until r.w) { val c = unpremul(f[(y + r.y0) * w + x + r.x0]); val i = y * r.w + x; a[0][i] = (c ushr 24).toByte(); a[1][i] = (c shr 16).toByte(); a[2][i] = (c shr 8).toByte(); a[3][i] = c.toByte() }
            return (0..3).map { k -> (k - 1) to enc(a[k], r.w, r.h) } }
        val ls = ArrayList<PL>(); val none = listOf(-1, 0, 1, 2).map { it to byteArrayOf(0, 0) }
        fun go(l: Layer) {
            if (l.kind == Kind.ADJUST) return     // sem equivalente direto: entra na imagem composta
            if (l.kind == Kind.GROUP) { ls.add(PL("</Layer group>", IRect(), none, 255, "norm", false, true, false, 3, null)); l.children!!.forEach { go(it) }
                ls.add(PL(l.name, IRect(), none, l.opacity, l.mode.psd, l.clip, l.visible, false, if (l.open) 1 else 2, null)); return }
            val mk = l.mask; l.mask = null; val f = d.flattenLayer(l); l.mask = mk
            val r = IRect(); for (y in 0 until h) { var a = -1; var b = -1; for (x in 0 until w) if (f[y * w + x] != 0) { if (a < 0) a = x; b = x }; if (a >= 0) r.add(a, y, b + 1, y + 1) }
            var ch = if (r.empty) none else planes(f, r)
            if (mk != null) { val m = mk.toFlat(); ch = ch + (-2 to enc(ByteArray(w * h) { (255 - (m[it] ushr 24)).toByte() }, w, h)) }
            ls.add(PL(l.name, r, ch, l.opacity, l.mode.psd, l.clip, l.visible, l.lockAlpha, 0, if (mk != null) IRect(0, 0, w, h) else null))
        }
        d.root.forEach { go(it) }
        val li = ByteArrayOutputStream(); val q = DataOutputStream(li); q.writeShort(ls.size)
        for (l in ls) {
            q.writeInt(l.r.y0); q.writeInt(l.r.x0); q.writeInt(l.r.y1); q.writeInt(l.r.x1); q.writeShort(l.ch.size); for ((id, b) in l.ch) { q.writeShort(id); q.writeInt(b.size) }
            q.writeBytes("8BIM"); q.writeBytes(l.mode); q.writeByte(l.op); q.writeByte(if (l.clip) 1 else 0); q.writeByte((if (l.lockA) 1 else 0) or (if (l.vis) 0 else 2)); q.writeByte(0)
            val ex = ByteArrayOutputStream(); val e = DataOutputStream(ex)
            if (l.mr != null) { e.writeInt(20); e.writeInt(0); e.writeInt(0); e.writeInt(h); e.writeInt(w); e.writeByte(255); e.writeByte(0); e.writeShort(0) } else e.writeInt(0)
            e.writeInt(0); val nm = l.name.toByteArray(Charsets.ISO_8859_1).let { it.copyOf(minOf(255, it.size)) }; e.writeByte(nm.size); e.write(nm); var t = nm.size + 1; while (t % 4 != 0) { e.writeByte(0); t++ }
            e.writeBytes("8BIMluni"); val pad = l.name.length % 2; e.writeInt(4 + (l.name.length + pad) * 2); e.writeInt(l.name.length); e.writeChars(l.name); if (pad == 1) e.writeShort(0)
            if (l.sect != 0) { e.writeBytes("8BIMlsct"); e.writeInt(12); e.writeInt(l.sect); e.writeBytes("8BIM"); e.writeBytes(l.mode) }
            q.writeInt(ex.size()); ex.writeTo(q)
        }
        for (l in ls) for ((_, b) in l.ch) q.write(b)
        if (li.size() % 2 == 1) q.writeByte(0)
        o.writeInt(li.size() + 8); o.writeInt(li.size()); li.writeTo(o); o.writeInt(0)
        val f = d.flatten(); val pl = Array(4) { k -> ByteArray(w * h) { val c = unpremul(f[it]); when (k) { 0 -> c shr 16; 1 -> c shr 8; 2 -> c; else -> c ushr 24 }.toByte() } }
        o.writeShort(1); val rs = pl.map { rle(it, w, h) }; for (r in rs) for (s in r.first) o.writeShort(s.toInt()); for (r in rs) o.write(r.second); o.flush()
    }
    private fun enc(p: ByteArray, w: Int, h: Int): ByteArray { val (c, b) = rle(p, w, h); val o = ByteArrayOutputStream(); val d = DataOutputStream(o); d.writeShort(1); for (s in c) d.writeShort(s.toInt()); d.write(b); return o.toByteArray() }

    fun readPsd(inp: InputStream): Doc {
        val b = java.nio.ByteBuffer.wrap(inp.readBytes()); fun str(n: Int): String { val a = ByteArray(n); b.get(a); return String(a, Charsets.ISO_8859_1) }; fun u16() = b.short.toInt() and 0xffff
  fun skip(n: Int) { b.position(b.position() + n) }
        if (str(4) != "8BPS" || u16() != 1) throw IOException("PSD inválido"); skip(6); val nch = u16(); val h = b.int; val w = b.int; val depth = u16(); val cm = u16()
        if (depth != 8 || cm != 3) throw IOException("Só PSD RGB de 8 bits é aceito"); if (w !in 1..12000 || h !in 1..12000) throw IOException("Tamanho inválido")
        skip(b.int); skip(b.int); val d = Doc(w, h)
        fun plane(comp: Int, pw: Int, ph: Int, cnt: IntArray?): ByteArray { val o = ByteArray(pw * ph); if (comp == 0) { b.get(o); return o }; if (comp != 1) throw IOException("Compressão ZIP não aceita"); val c = cnt ?: IntArray(ph) { u16() }
            for (y in 0 until ph) { val end = b.position() + c[y]; var x = y * pw; val lim = x + pw; while (b.position() < end) { val n = b.get().toInt(); if (n >= 0) { var k = 0; while (k <= n) { val v = b.get(); if (x < lim) o[x++] = v; k++ } } else if (n != -128) { val v = b.get(); var k = 0; while (k < 1 - n) { if (x < lim) o[x++] = v; k++ } } }; b.position(end) }; return o }
        val lmLen = b.int; val lmEnd = b.position() + lmLen; var made = 0
        if (lmLen > 4 && b.int > 0) {
            class R(val y0: Int, val x0: Int, val y1: Int, val x1: Int) { var ch = listOf<Pair<Int, Int>>(); var mode = "norm"; var op = 255; var clip = false; var fl = 0; var name = ""; var sect = 0; var m: R? = null; var def = 0 }
            val n = kotlin.math.abs(b.short.toInt()); val rs = List(n) { val r = R(b.int, b.int, b.int, b.int); r.ch = List(u16()) { b.short.toInt() to b.int }; skip(4); r.mode = str(4); r.op = b.get().toInt() and 255; r.clip = b.get().toInt() == 1; r.fl = b.get().toInt(); skip(1)
                val xl = b.int; val end = b.position() + xl; val ml = b.int; val me = b.position() + ml; if (ml >= 18) { r.m = R(b.int, b.int, b.int, b.int); r.m!!.def = b.get().toInt() and 255 }; b.position(me); skip(b.int); val nl = b.get().toInt() and 255; r.name = str(nl); skip((4 - (nl + 1) % 4) % 4)
                while (b.position() + 12 <= end) { skip(4); val k = str(4); val l = b.int; val e = b.position() + l; if (k == "luni") { val c = b.int; r.name = String(CharArray(c) { b.char }).trimEnd('\u0000') } else if (k == "lsct") r.sect = b.int; b.position(minOf(end, e)) }; b.position(end); r }
            val stack = ArrayDeque<MutableList<Layer>>(); stack.addLast(d.root)
            for (r in rs) {
                val ps = HashMap<Int, ByteArray>(); for ((id, len) in r.ch) { val end = b.position() + len; val g = if (id == -2) r.m else r; if (g != null && len > 2) { val pw = g.x1 - g.x0; val ph = g.y1 - g.y0; if (pw > 0 && ph > 0 && pw.toLong() * ph < 200_000_000) ps[id] = plane(u16(), pw, ph, null) }; b.position(end) }
                if (r.sect == 3) { stack.addLast(mutableListOf()); continue }
                val grp = r.sect == 1 || r.sect == 2; val l = d.newLayer(if (grp) Kind.GROUP else Kind.PAINT, r.name); made++
                l.opacity = r.op; l.clip = r.clip; l.visible = r.fl and 2 == 0; l.lockAlpha = r.fl and 1 != 0; if (r.mode == "pass") l.through = true else l.mode = Mode.values().firstOrNull { it.psd == r.mode } ?: Mode.NORMAL
                if (grp) { l.open = r.sect == 1; l.children = if (stack.size > 1) stack.removeLast() else mutableListOf() }
                else if (ps[0] != null) { val pw = r.x1 - r.x0; val f = Writer(l.px); val a = ps[-1]; for (y in maxOf(0, r.y0) until minOf(h, r.y1)) for (x in maxOf(0, r.x0) until minOf(w, r.x1)) { val i = (y - r.y0) * pw + x - r.x0; val c = argb(if (a == null) 255 else a[i].toInt() and 255, ps[0]!![i].toInt() and 255, (ps[1] ?: ps[0])!![i].toInt() and 255, (ps[2] ?: ps[0])!![i].toInt() and 255); if (c ushr 24 != 0) f.set(x, y, premul(c)) } }
                val m = r.m; val mp = ps[-2]; if (m != null && mp != null) { val f = IntArray(w * h) { (255 - m.def) shl 24 }; for (y in maxOf(0, m.y0) until minOf(h, m.y1)) for (x in maxOf(0, m.x0) until minOf(w, m.x1)) f[y * w + x] = (255 - (mp[(y - m.y0) * (m.x1 - m.x0) + x - m.x0].toInt() and 255)) shl 24; l.mask = Tiles(w, h).also { it.setFlat(f) } }
                stack.last().add(l)
            }
            while (stack.size > 1) { val x = stack.removeLast(); stack.last().addAll(x) }
        }
        if (made == 0) { b.position(lmEnd); val comp = u16(); val cnt = if (comp == 1) IntArray(h * nch) { u16() } else null; val ps = List(minOf(nch, 4)) { k -> plane(comp, w, h, cnt?.copyOfRange(k * h, k * h + h)) }; val l = d.newLayer(Kind.PAINT, "Fundo"); l.px.setFlat(IntArray(w * h) { fun g(k: Int) = ps[minOf(k, ps.size - 1)][it].toInt() and 255
 premul(argb(if (ps.size > 3) g(3) else 255, g(0), g(1), g(2))) }); d.root.add(l) }
        d.active = d.root.last().id; return d
    }

    /* ---------- OpenRaster (Krita, GIMP, MyPaint) ---------- */
    fun ora(d: Doc, out: OutputStream) {
        val z = ZipOutputStream(out); fun stored(n: String, b: ByteArray) { val e = ZipEntry(n); e.method = ZipEntry.STORED; e.size = b.size.toLong(); e.compressedSize = e.size; e.crc = CRC32().also { it.update(b) }.value; z.putNextEntry(e); z.write(b); z.closeEntry() }
        fun pn(f: IntArray, w: Int = d.w, h: Int = d.h) = ByteArrayOutputStream().also { png(f, w, h, it) }.toByteArray()
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;")
        stored("mimetype", "image/openraster".toByteArray()); val x = StringBuilder("<?xml version='1.0' encoding='UTF-8'?>\n<image version=\"0.0.3\" w=\"${d.w}\" h=\"${d.h}\"><stack>"); var n = 0
        fun go(ls: List<Layer>) { for (l in ls.reversed()) { if (l.kind == Kind.ADJUST) continue; val at = "name=\"${esc(l.name)}\" opacity=\"${l.opacity / 255f}\" visibility=\"${if (l.visible) "visible" else "hidden"}\" composite-op=\"${l.mode.ora}\""
            if (l.kind == Kind.GROUP) { x.append("<stack $at>"); go(l.children!!); x.append("</stack>") } else { val f = "data/layer${n++}.png"; stored(f, pn(d.flattenLayer(l))); x.append("<layer src=\"$f\" x=\"0\" y=\"0\" $at/>") } } }
        go(d.root); x.append("</stack></image>"); stored("stack.xml", x.toString().toByteArray()); val m = d.flatten(); stored("mergedimage.png", pn(m))
        val k = minOf(1f, 256f / maxOf(d.w, d.h)); val tw = maxOf(1, (d.w * k).toInt()); val th = maxOf(1, (d.h * k).toInt()); stored("Thumbnails/thumbnail.png", pn(Raster.resize(m, d.w, d.h, tw, th), tw, th)); z.finish(); z.flush()
    }

    /* ---------- GIF animado ---------- */
    class Gif(private val o: OutputStream, private val w: Int, private val h: Int, private val delayCs: Int) {
        private fun s(v: Int) { o.write(v and 255); o.write(v shr 8 and 255) }
        init { o.write("GIF89a".toByteArray()); s(w); s(h); o.write(0x70); o.write(0); o.write(0); o.write(byteArrayOf(0x21, -1, 11)); o.write("NETSCAPE2.0".toByteArray()); o.write(byteArrayOf(3, 1, 0, 0, 0)) }
        fun frame(px: IntArray) {
            val pal = palette(px); val tr = 255; o.write(byteArrayOf(0x21, -7, 4, (2 shl 2 or 1).toByte())); s(delayCs); o.write(tr); o.write(0); o.write(0x2c); s(0); s(0); s(w); s(h); o.write(0x87); for (i in 0 until 256) { val c = pal.getOrElse(i) { 0 }; o.write(c shr 16 and 255); o.write(c shr 8 and 255); o.write(c and 255) }
            val cache = IntArray(32768) { -1 }; val idx = ByteArray(w * h) { val c = px[it]; if (c ushr 24 < 128) tr.toByte() else { val u = unpremul(c); val k = (u shr 9 and 0x7c00) or (u shr 6 and 0x3e0) or (u shr 3 and 31); if (cache[k] < 0) { var b = 0; var bd = Int.MAX_VALUE; for (i in pal.indices) { val r = (pal[i] shr 16 and 255) - (u shr 16 and 255); val g = (pal[i] shr 8 and 255) - (u shr 8 and 255); val q = (pal[i] and 255) - (u and 255); val d = 3 * r * r + 5 * g * g + 2 * q * q; if (d < bd) { bd = d; b = i } }; cache[k] = b }; cache[k].toByte() } }
            lzw(idx)
        }
        private fun palette(px: IntArray): IntArray { val m = HashMap<Int, Int>(); for (c in px) if (c ushr 24 >= 128) { val u = unpremul(c) and 0xf8f8f8; m[u] = (m[u] ?: 0) + 1 }; if (m.isEmpty()) return intArrayOf(0)
            val boxes = ArrayList<List<Int>>(); boxes.add(m.keys.toList()); fun rng(b: List<Int>, s: Int): Int { var a = 255; var z = 0; for (c in b) { val v = c shr s and 255; if (v < a) a = v; if (v > z) z = v }; return z - a }
            while (boxes.size < 255) { var bi = -1; var bv = 0; var bs = 0; for ((i, b) in boxes.withIndex()) if (b.size > 1) for (s in intArrayOf(16, 8, 0)) { val r = rng(b, s) * (if (s == 8) 2 else 1); if (r > bv) { bv = r; bi = i; bs = s } }; if (bi < 0) break; val b = boxes.removeAt(bi).sortedBy { it shr bs and 255 }; boxes.add(b.subList(0, b.size / 2)); boxes.add(b.subList(b.size / 2, b.size)) }
            return IntArray(boxes.size) { var r = 0L; var g = 0L; var b = 0L; var n = 0L; for (c in boxes[it]) { val k = m[c]!!.toLong(); r += (c shr 16 and 255) * k; g += (c shr 8 and 255) * k; b += (c and 255) * k; n += k }; fun f(v: Long) = (v / n).toInt().let { q -> q or (q shr 5) }
 argb(0, f(r), f(g), f(b)) } }
        private fun lzw(d: ByteArray) { o.write(8); val blk = ByteArray(255); var bn = 0; var acc = 0; var bits = 0
            fun byte(v: Int) { blk[bn++] = v.toByte(); if (bn == 255) { o.write(255); o.write(blk); bn = 0 } }; fun code(c: Int, sz: Int) { acc = acc or (c shl bits); bits += sz; while (bits >= 8) { byte(acc and 255); acc = acc ushr 8; bits -= 8 } }
            var sz = 9; var next = 258; var m = HashMap<Int, Int>(); code(256, sz); var cur = d[0].toInt() and 255
            for (i in 1 until d.size) { val k = d[i].toInt() and 255; val key = (cur shl 8) or k; val e = m[key]; if (e != null) cur = e else { code(cur, sz); if (next < 4096) { m[key] = next++; if (next - 1 == (1 shl sz) && sz < 12) sz++ } else { code(256, sz); m = HashMap(); sz = 9; next = 258 }; cur = k } }
            code(cur, sz); code(257, sz); if (bits > 0) byte(acc and 255); if (bn > 0) { o.write(bn); o.write(blk, 0, bn) }; o.write(0) }
        fun end() { o.write(0x3b); o.flush() }
    }
}
